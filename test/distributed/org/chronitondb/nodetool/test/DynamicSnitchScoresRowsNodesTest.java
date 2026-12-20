/*
 * Copyright 2026 AxonOps Limited
 * SPDX-License-Identifier: Apache-2.0
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.chronitondb.nodetool.test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.management.JMX;
import javax.management.MBeanServer;
import javax.management.MBeanServerConnection;
import javax.management.MalformedObjectNameException;
import javax.management.ObjectName;
import javax.management.remote.JMXConnector;

import org.junit.Test;

import org.apache.cassandra.concurrent.ExecutorPlus;
import org.apache.cassandra.distributed.Cluster;
import org.apache.cassandra.distributed.api.ConsistencyLevel;
import org.apache.cassandra.distributed.api.Feature;
import org.apache.cassandra.distributed.api.IInvokableInstance;
import org.apache.cassandra.distributed.shared.ClusterUtils;
import org.apache.cassandra.distributed.shared.JMXUtil;
import org.apache.cassandra.distributed.test.TestBaseImpl;
import org.apache.cassandra.locator.DynamicEndpointSnitchMBean;
import org.apache.cassandra.locator.EndpointSnitchInfoMBean;
import org.apache.cassandra.service.StorageServiceMBean;
import org.apache.cassandra.tools.NodeProbe;
import org.apache.cassandra.tools.Output;
import org.apache.cassandra.utils.MBeanWrapper;
import org.chronitondb.nodetool.DynamicSnitchScores;

import static org.apache.cassandra.concurrent.ExecutorFactory.Global.executorFactory;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Three nodes whose dynamic snitch holds scores from real reads between them. The command class runs on a stand in
 * for the probe whose two reads go over JMX to the dynamic snitch of node 1 itself, since nodetool run through an
 * instance gets a new dynamic snitch at each run. Each run is compared with the map of node 1, read over the same
 * connection before and after the run. The runs at the same time run inside node 1 and read it through its own
 * MBean server.
 */
public class DynamicSnitchScoresRowsNodesTest extends TestBaseImpl
{
    private static final String OFF_LINE = "The dynamic snitch is not enabled on this node";
    private static final String NO_SCORES_LINE = "The dynamic snitch on this node does not hold any scores";
    private static final long WAIT_NANOS = TimeUnit.SECONDS.toNanos(60);
    private static final int ONE_HOUR_MILLIS = 3_600_000;
    private static final int ROWS = 20;
    private static final int RUNS_AT_ONCE = 8;

    /** The command as nodetool runs it with the option {@code -pp}. */
    private static class WithPort extends DynamicSnitchScores
    {
        WithPort()
        {
            printPort = true;
        }
    }

    /** Three nodes whose samples are not reset during a test, with a table at replication factor 3. */
    private static Cluster startCluster() throws IOException
    {
        Cluster cluster = Cluster.build(3)
                                 .withConfig(config -> config.with(Feature.JMX, Feature.NETWORK, Feature.GOSSIP)
                                                             .set("dynamic_snitch_reset_interval", "1h"))
                                 .start();
        cluster.schemaChange("CREATE KEYSPACE " + KEYSPACE + " WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 3}");
        cluster.schemaChange("CREATE TABLE " + KEYSPACE + ".tbl (pk int PRIMARY KEY, v int)");
        for (int pk = 0; pk < ROWS; pk++)
            cluster.coordinator(1).execute("INSERT INTO " + KEYSPACE + ".tbl (pk, v) VALUES (?, ?)", ConsistencyLevel.ALL, pk, pk);
        return cluster;
    }

    private static ObjectName name(String name)
    {
        try
        {
            return new ObjectName(name);
        }
        catch (MalformedObjectNameException e)
        {
            throw new AssertionError(e);
        }
    }

    private static DynamicEndpointSnitchMBean dynamicSnitch(MBeanServerConnection connection)
    {
        return JMX.newMBeanProxy(connection, name("org.apache.cassandra.db:type=DynamicEndpointSnitch"), DynamicEndpointSnitchMBean.class);
    }

    private static EndpointSnitchInfoMBean snitchInfo(MBeanServerConnection connection)
    {
        return JMX.newMBeanProxy(connection, name("org.apache.cassandra.db:type=EndpointSnitchInfo"), EndpointSnitchInfoMBean.class);
    }

    private static StorageServiceMBean storageService(MBeanServerConnection connection)
    {
        return JMX.newMBeanProxy(connection, name("org.apache.cassandra.db:type=StorageService"), StorageServiceMBean.class);
    }

    /** The text with which the node writes its own address into the map, after the mark {@code /}. */
    private static String keyEnd(IInvokableInstance node)
    {
        InetSocketAddress address = node.config().broadcastAddress();
        return '/' + address.getAddress().getHostAddress() + ':' + address.getPort();
    }

    /** Reads through node 1 at the consistency level ALL until the map of node 1 holds an entry for each node. */
    private static Map<String, Double> readUntilEachNodeHasAScore(Cluster cluster, MBeanServerConnection connection) throws InterruptedException
    {
        long deadline = System.nanoTime() + WAIT_NANOS;
        while (true)
        {
            for (int pk = 0; pk < ROWS; pk++)
                cluster.coordinator(1).execute("SELECT v FROM " + KEYSPACE + ".tbl WHERE pk = ?", ConsistencyLevel.ALL, pk);
            Map<String, Double> scores = dynamicSnitch(connection).getScoresWithPort();
            if (scores.size() == 3 && hasAKeyForEachNode(cluster, scores))
                return scores;
            if (System.nanoTime() > deadline)
                fail("node 1 holds no score for each of the three nodes after 60 seconds: %s", scores);
            Thread.sleep(200);
        }
    }

    private static boolean hasAKeyForEachNode(Cluster cluster, Map<String, Double> scores)
    {
        for (IInvokableInstance node : cluster)
        {
            if (scores.keySet().stream().noneMatch(key -> key.endsWith(keyEnd(node))))
                return false;
        }
        return true;
    }

    /** Runs the command class on a stand in whose two reads go over the connection, and returns its lines. */
    private static List<String> run(MBeanServerConnection connection, boolean withPort)
    {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        NodeProbe probe = standIn(connection, bytes);
        (withPort ? new WithPort() : new DynamicSnitchScores()).execute(probe);
        return lines(bytes);
    }

    private static NodeProbe standIn(MBeanServerConnection connection, ByteArrayOutputStream bytes)
    {
        PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        NodeProbe probe = mock(NodeProbe.class);
        when(probe.output()).thenReturn(new Output(out, out));
        when(probe.getEndpointSnitchInfoProxy()).thenReturn(snitchInfo(connection));
        when(probe.getDynamicEndpointSnitchInfoProxy()).thenReturn(dynamicSnitch(connection));
        return probe;
    }

    /** The lines printed, each without the spaces at its end. */
    private static List<String> lines(ByteArrayOutputStream bytes)
    {
        List<String> lines = new ArrayList<>();
        String text = bytes.toString(StandardCharsets.UTF_8);
        if (text.isEmpty())
            return lines;
        for (String line : text.split("\\R"))
            lines.add(line.stripTrailing());
        return lines;
    }

    /**
     * What a map asks of the output: the no scores line for an empty map, else a header and one row for each entry,
     * by score and then by key, each column as wide as its widest value and the two joined by one space.
     */
    static List<String> expected(Map<String, Double> scores, boolean withPort)
    {
        List<String> lines = new ArrayList<>();
        if (scores.isEmpty())
        {
            lines.add(NO_SCORES_LINE);
            return lines;
        }
        List<Map.Entry<String, Double>> entries = new ArrayList<>(scores.entrySet());
        entries.sort(Comparator.comparing((Map.Entry<String, Double> entry) -> entry.getValue(), Double::compare)
                               .thenComparing(Map.Entry::getKey));
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{ "Endpoint", "Score" });
        for (Map.Entry<String, Double> entry : entries)
            rows.add(new String[]{ address(entry.getKey(), withPort), String.format(Locale.ROOT, "%.8f", entry.getValue()) });
        int width = 0;
        for (String[] row : rows)
            width = Math.max(width, row[0].length());
        for (String[] row : rows)
            lines.add((row[0] + " ".repeat(width - row[0].length()) + ' ' + row[1]).stripTrailing());
        return lines;
    }

    /** The address of a key such as {@code /127.0.0.2:7012}, without or with its port. */
    static String address(String key, boolean withPort)
    {
        String addressAndPort = key.substring(key.lastIndexOf('/') + 1);
        int colon = addressAndPort.lastIndexOf(':');
        String host = addressAndPort.substring(0, colon);
        if (host.startsWith("["))
            host = host.substring(1, host.length() - 1);
        if (!withPort)
            return host;
        return (host.contains(":") ? '[' + host + ']' : host) + addressAndPort.substring(colon);
    }

    /**
     * Runs the command until the map of the node is the same before and after a run, then asserts that the run
     * printed what that map asks.
     */
    private static void assertRunPrintsTheMap(MBeanServerConnection connection, boolean withPort) throws InterruptedException
    {
        long deadline = System.nanoTime() + WAIT_NANOS;
        while (true)
        {
            Map<String, Double> before = dynamicSnitch(connection).getScoresWithPort();
            List<String> printed = run(connection, withPort);
            Map<String, Double> after = dynamicSnitch(connection).getScoresWithPort();
            if (before.equals(after))
            {
                assertThat(printed).as("the output with -pp %s for the map %s", withPort, before)
                                   .containsExactlyElementsOf(expected(before, withPort));
                return;
            }
            if (System.nanoTime() > deadline)
                fail("the map of node 1 changed during every run for 60 seconds");
            Thread.sleep(200);
        }
    }

    @Test
    public void testRowsOfANodeThatReadFromItsPeers() throws Exception
    {
        try (Cluster cluster = startCluster();
             JMXConnector jmx = JMXUtil.getJmxConnector(cluster.get(1).config()))
        {
            MBeanServerConnection connection = jmx.getMBeanServerConnection();
            readUntilEachNodeHasAScore(cluster, connection);
            assertRunPrintsTheMap(connection, false);
            assertRunPrintsTheMap(connection, true);
        }
    }

    @Test
    public void testSnitchTurnedOffAndOnAgainOverJmx() throws Exception
    {
        try (Cluster cluster = startCluster();
             JMXConnector jmx = JMXUtil.getJmxConnector(cluster.get(1).config()))
        {
            MBeanServerConnection connection = jmx.getMBeanServerConnection();
            readUntilEachNodeHasAScore(cluster, connection);
            String snitchClass = (String) cluster.get(1).config().get("endpoint_snitch");

            storageService(connection).updateSnitch(snitchClass, false, null, ONE_HOUR_MILLIS, null);
            assertThat(run(connection, false)).as("the output with the dynamic snitch off").containsExactly(OFF_LINE);

            storageService(connection).updateSnitch(snitchClass, true, null, ONE_HOUR_MILLIS, null);
            assertThat(run(connection, false)).as("the output with the dynamic snitch on again").doesNotContain(OFF_LINE);
            assertRunPrintsTheMap(connection, false);
        }
    }

    @Test
    public void testRowsOfARestartedNode() throws Exception
    {
        try (Cluster cluster = startCluster())
        {
            IInvokableInstance node = cluster.get(1);
            ClusterUtils.stopUnchecked(node);
            ClusterUtils.start(node, properties -> {});
            ClusterUtils.awaitRingStatus(node, cluster.get(2), "Up");
            ClusterUtils.awaitRingStatus(node, cluster.get(3), "Up");
            try (JMXConnector jmx = JMXUtil.getJmxConnector(node.config()))
            {
                MBeanServerConnection connection = jmx.getMBeanServerConnection();
                readUntilEachNodeHasAScore(cluster, connection);
                assertRunPrintsTheMap(connection, false);
            }
        }
    }

    @Test
    public void testRowsWithAPeerDown() throws Exception
    {
        try (Cluster cluster = startCluster();
             JMXConnector jmx = JMXUtil.getJmxConnector(cluster.get(1).config()))
        {
            MBeanServerConnection connection = jmx.getMBeanServerConnection();
            readUntilEachNodeHasAScore(cluster, connection);
            ClusterUtils.stopUnchecked(cluster.get(3));
            ClusterUtils.awaitRingStatus(cluster.get(1), cluster.get(3), "Down");
            assertRunPrintsTheMap(connection, false);
        }
    }

    @Test
    public void testRunsAtTheSameTime() throws Exception
    {
        try (Cluster cluster = startCluster();
             JMXConnector jmx = JMXUtil.getJmxConnector(cluster.get(1).config()))
        {
            readUntilEachNodeHasAScore(cluster, jmx.getMBeanServerConnection());
            long deadline = System.nanoTime() + WAIT_NANOS;
            while (true)
            {
                Object[] round = cluster.get(1).callOnInstance(DynamicSnitchScoresRowsNodesTest::runAtOnceOnTheNode);
                @SuppressWarnings("unchecked")
                Map<String, Double> before = (Map<String, Double>) round[0];
                @SuppressWarnings("unchecked")
                Map<String, Double> after = (Map<String, Double>) round[1];
                @SuppressWarnings("unchecked")
                List<List<String>> printed = (List<List<String>>) round[2];
                if (before.equals(after))
                {
                    assertThat(printed).as("the outputs of the runs").hasSize(RUNS_AT_ONCE);
                    for (int i = 0; i < RUNS_AT_ONCE; i++)
                        assertThat(printed.get(i)).as("run %s of %s for the map %s", i + 1, RUNS_AT_ONCE, before)
                                                  .containsExactlyElementsOf(expected(before, false));
                    return;
                }
                if (System.nanoTime() > deadline)
                    fail("the map of node 1 changed during every round of runs for 60 seconds");
                Thread.sleep(200);
            }
        }
    }

    /**
     * A stand in for the probe, inside a node, whose two reads go to the MBeans of that node through its own MBean
     * server, with no remote connection.
     */
    private static class ProbeInsideTheNode extends NodeProbe
    {
        private final MBeanServer server;

        ProbeInsideTheNode(MBeanServer server, ByteArrayOutputStream bytes)
        {
            this.server = server;
            PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
            this.output = new Output(out, out);
        }

        @Override
        public EndpointSnitchInfoMBean getEndpointSnitchInfoProxy()
        {
            return snitchInfo(server);
        }

        @Override
        public DynamicEndpointSnitchMBean getDynamicEndpointSnitchInfoProxy()
        {
            return dynamicSnitch(server);
        }
    }

    /**
     * Runs inside node 1. Starts the runs together, each on a stand in and an output of its own, between one read
     * of the map before the first run and one after the last. The runs read the node through its own MBean server,
     * since runs over one remote connection share one socket factory of the test library, whose list of sockets is
     * not safe for threads that open sockets at the same time. Returns the map before, the map after and the lines
     * of each run. A run that throws fails the test with what it threw.
     */
    private static Object[] runAtOnceOnTheNode()
    {
        try
        {
            return runAtOnce(MBeanWrapper.instance.getMBeanServer());
        }
        catch (Exception e)
        {
            throw new AssertionError("a round of runs at the same time failed", e);
        }
    }

    private static Object[] runAtOnce(MBeanServer server) throws Exception
    {
        ExecutorPlus pool = executorFactory().pooled("DynamicSnitchScoresRuns", RUNS_AT_ONCE);
        try
        {
            CountDownLatch start = new CountDownLatch(1);
            List<ByteArrayOutputStream> outputs = new ArrayList<>();
            List<Future<?>> runs = new ArrayList<>();
            for (int i = 0; i < RUNS_AT_ONCE; i++)
            {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                NodeProbe probe = new ProbeInsideTheNode(server, bytes);
                outputs.add(bytes);
                runs.add(pool.submit(() -> {
                    start.await();
                    new DynamicSnitchScores().execute(probe);
                    return null;
                }));
            }
            Map<String, Double> before = new HashMap<>(dynamicSnitch(server).getScoresWithPort());
            start.countDown();
            List<List<String>> printed = new ArrayList<>();
            for (int i = 0; i < RUNS_AT_ONCE; i++)
            {
                runs.get(i).get(WAIT_NANOS, TimeUnit.NANOSECONDS);
                printed.add(lines(outputs.get(i)));
            }
            Map<String, Double> after = new HashMap<>(dynamicSnitch(server).getScoresWithPort());
            return new Object[]{ before, after, printed };
        }
        finally
        {
            pool.shutdownNow();
            if (!pool.awaitTermination(1, TimeUnit.MINUTES))
                throw new AssertionError("the runs did not end within one minute");
        }
    }
}

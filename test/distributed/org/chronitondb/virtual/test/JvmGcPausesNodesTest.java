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

package org.chronitondb.virtual.test;

import java.io.IOException;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import javax.management.JMException;
import javax.management.MBeanServer;
import javax.management.Notification;
import javax.management.NotificationListener;
import javax.management.ObjectName;
import javax.management.openmbean.CompositeData;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import com.datastax.driver.core.ColumnMetadata;
import com.datastax.driver.core.PreparedStatement;
import com.datastax.driver.core.ResultSet;
import com.datastax.driver.core.Row;
import com.datastax.driver.core.Session;
import com.datastax.driver.core.SimpleStatement;
import com.datastax.driver.core.TableMetadata;
import com.datastax.driver.core.exceptions.InvalidQueryException;
import com.google.common.util.concurrent.Uninterruptibles;
import com.sun.management.GarbageCollectionNotificationInfo;
import com.sun.management.GcInfo;
import org.apache.cassandra.concurrent.ExecutorPlus;
import org.apache.cassandra.distributed.Cluster;
import org.apache.cassandra.distributed.api.IInvokableInstance;
import org.apache.cassandra.distributed.test.TestBaseImpl;
import org.apache.cassandra.distributed.util.SingleHostLoadBalancingPolicy;
import org.apache.cassandra.service.GCInspector;
import org.apache.cassandra.utils.MBeanWrapper;
import org.chronitondb.virtual.GcPauseInterval;
import org.chronitondb.virtual.JvmGcPausesTable;

import static org.apache.cassandra.concurrent.ExecutorFactory.Global.executorFactory;
import static org.apache.cassandra.distributed.api.Feature.GOSSIP;
import static org.apache.cassandra.distributed.api.Feature.NATIVE_PROTOCOL;
import static org.apache.cassandra.distributed.api.Feature.NETWORK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.withSession;

/**
 * The garbage collection pauses table on a cluster of two nodes, read through the native protocol with the Java
 * driver, each session bound to one node. Each node answers from its own interval, which only the reads of that node
 * end, and inside a node the real listener feeds the row from real collections.
 */
public class JvmGcPausesNodesTest extends TestBaseImpl
{
    private static final String TABLE = "system_views." + JvmGcPausesTable.TABLE_NAME;
    private static final String READ_LOCAL = "SELECT * FROM " + TABLE + " WHERE key = 'local'";
    private static final String MODIFICATION_REFUSED = "Modification is not supported by table " + TABLE;
    private static final String TRUNCATION_REFUSED = "Truncation is not supported by table " + TABLE;
    private static final String OLD_GENERATION = "G1 Old Generation";
    private static final String YOUNG_GENERATION = "G1 Young Generation";
    /** How long a node may take to collect, and a collection to reach a listener, once the test asks for it. */
    private static final long COLLECTION_TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(60);
    private static final int ADDITIONS = 100000;
    private static final int READERS = 4;
    private static Cluster cluster;

    @BeforeClass
    public static void startCluster() throws IOException
    {
        cluster = Cluster.build(2).withConfig(config -> config.with(GOSSIP, NETWORK, NATIVE_PROTOCOL)).start();
    }

    @AfterClass
    public static void closeCluster()
    {
        if (cluster != null)
            cluster.close();
    }

    @Test
    public void testEachNodeAnswersThroughTheDriver()
    {
        Set<String> definitions = new HashSet<>();
        for (IInvokableInstance node : cluster)
        {
            withSession(node, session -> {
                assertOneLocalRow(session.execute("SELECT * FROM " + TABLE).all(), "a simple read of node " + node.config().num());

                PreparedStatement all = session.prepare("SELECT * FROM " + TABLE);
                assertOneLocalRow(session.execute(all.bind()).all(), "a prepared read of node " + node.config().num());
                PreparedStatement byKey = session.prepare("SELECT * FROM " + TABLE + " WHERE key = ?");
                assertOneLocalRow(session.execute(byKey.bind("local")).all(), "a prepared read by key of node " + node.config().num());

                SimpleStatement paged = new SimpleStatement("SELECT * FROM " + TABLE);
                paged.setFetchSize(1);
                assertOneLocalRow(session.execute(paged).all(), "a read in pages of one row of node " + node.config().num());

                StringBuilder described = new StringBuilder();
                for (Row row : session.execute("DESCRIBE TABLE " + TABLE))
                    described.append(row.getString("create_statement")).append('\n');
                assertThat(described.toString().trim())
                    .isEqualTo("/*\n" +
                               "Warning: Table " + TABLE + " is a virtual table and cannot be recreated with CQL.\n" +
                               "Structure, for reference:\n" +
                               "VIRTUAL TABLE " + TABLE + " (\n" +
                               "    key text PRIMARY KEY,\n" +
                               "    interval_millis bigint,\n" +
                               "    max_pause_millis bigint,\n" +
                               "    pause_count bigint,\n" +
                               "    total_pause_millis bigint\n" +
                               ") WITH comment = ''" + ';' + "\n" +
                               "*/");

                TableMetadata table = session.getCluster().getMetadata().getKeyspace("system_views").getTable(JvmGcPausesTable.TABLE_NAME);
                assertThat(table).as("the driver's metadata of the table").isNotNull();
                Map<String, String> columns = new HashMap<>();
                for (ColumnMetadata column : table.getColumns())
                    columns.put(column.getName(), column.getType().toString());
                assertThat(columns).containsOnly(Map.entry("key", "text"),
                                                 Map.entry("interval_millis", "bigint"),
                                                 Map.entry("pause_count", "bigint"),
                                                 Map.entry("total_pause_millis", "bigint"),
                                                 Map.entry("max_pause_millis", "bigint"));
                assertThat(table.getPartitionKey()).extracting(ColumnMetadata::getName).containsExactly("key");
                assertThat(table.getClusteringColumns()).isEmpty();

                definitions.add(described + " " + new TreeMap<>(columns));
            });
        }
        assertThat(definitions).as("the definitions the nodes give").hasSize(1);
    }

    @Test
    public void testDurationsGivenToOneNodeShowOnThatNodeOnly()
    {
        IInvokableInstance first = cluster.get(1);
        IInvokableInstance second = cluster.get(2);
        withSession(first, one -> withSession(second, two -> {
            long beforeFirstRead = System.nanoTime();
            readLocal(one, "the read of node 1 that starts the interval");
            long afterFirstRead = System.nanoTime();
            readLocal(two, "the read of node 2 that starts the interval");

            add(first, 3, 0, 5, 2);

            long beforeSecondRead = System.nanoTime();
            long[] rowOfFirst = readLocal(one, "the second read of node 1");
            long afterSecondRead = System.nanoTime();
            long[] rowOfSecond = readLocal(two, "the second read of node 2");

            assertPauses(rowOfFirst, 4, 10, 5, "the row of node 1");
            assertThat(rowOfFirst[0]).as("interval_millis of node 1")
                                     .isBetween(TimeUnit.NANOSECONDS.toMillis(beforeSecondRead - afterFirstRead),
                                                TimeUnit.NANOSECONDS.toMillis(afterSecondRead - beforeFirstRead));
            assertPauses(rowOfSecond, 0, 0, 0, "the row of node 2");
        }));
    }

    @Test
    public void testPagedReadOnANodeEndsTheIntervalOnce()
    {
        for (IInvokableInstance node : cluster)
        {
            withSession(node, session -> {
                readLocal(session, "the read that starts the interval");
                add(node, 3, 4);

                SimpleStatement all = new SimpleStatement("SELECT * FROM " + TABLE);
                all.setFetchSize(1);
                assertPauses(readPaged(session, all, true), 2, 7, 4, "a read of all rows in pages of one row");

                add(node, 5);

                // The pager ends a read by key at its first row where the table has no clustering column, so this
                // statement has one page and no paging state.
                SimpleStatement byKey = new SimpleStatement(READ_LOCAL);
                byKey.setFetchSize(1);
                assertPauses(readPaged(session, byKey, false), 1, 5, 5, "a read of the key local in pages of one row");

                add(node, 6, 1);
                assertPauses(readLocal(session, "the read after the paged reads"), 2, 7, 6, "the read after the paged reads");
            });
        }
    }

    @Test
    public void testARealCollectionReachesTheRow()
    {
        IInvokableInstance first = cluster.get(1);
        IInvokableInstance second = cluster.get(2);
        withSession(first, one -> withSession(second, two -> {
            readLocal(two, "the read of node 2 that starts the interval");
            try
            {
                first.runOnInstance(() -> listenOnTheJvm(OLD_GENERATION, YOUNG_GENERATION));
                readLocal(one, "the read of node 1 that starts the interval");
                first.runOnInstance(() -> InNode.inspector.getAndResetStats());

                first.runOnInstance(JvmGcPausesNodesTest::collectUntilACountGrows);

                long inTheTable = 0;
                long inTheListener = 0;
                long deadline = System.nanoTime() + COLLECTION_TIMEOUT_NANOS;
                while ((inTheTable == 0 || inTheListener == 0) && System.nanoTime() < deadline)
                {
                    inTheTable += readLocal(one, "a read of node 1 after the collection")[1];
                    inTheListener += first.callOnInstance(() -> (long) InNode.inspector.getAndResetStats()[5]);
                    if (inTheTable == 0 || inTheListener == 0)
                        Uninterruptibles.sleepUninterruptibly(100, TimeUnit.MILLISECONDS);
                }
                assertThat(inTheTable).as("the collections the table of node 1 counted").isGreaterThan(0);
                assertThat(inTheListener).as("the collections the listener on node 1 counted").isGreaterThan(0);
            }
            finally
            {
                first.runOnInstance(JvmGcPausesNodesTest::stopListening);
            }
            assertThat(readLocal(two, "the read of node 2 after the collection")[1]).as("pause_count of node 2, which has no listener").isEqualTo(0);
        }));
    }

    @Test
    public void testConcurrentReadersSplitTheDurationsExactly() throws Exception
    {
        IInvokableInstance node = cluster.get(1);
        List<com.datastax.driver.core.Cluster> clients = new ArrayList<>();
        ExecutorPlus executor = executorFactory().pooled("JvmGcPausesReaders", READERS);
        try
        {
            List<Session> sessions = new ArrayList<>();
            for (int c = 0; c < READERS; c++)
            {
                com.datastax.driver.core.Cluster client = clientOf(node);
                clients.add(client);
                sessions.add(client.connect());
            }
            readLocal(sessions.get(0), "the read that starts the interval");

            Future<?> adding = node.asyncRunsOnInstance(() -> {
                for (int i = 0; i < ADDITIONS; i++)
                    GcPauseInterval.instance.add(1);
            }).call();
            List<Future<long[]>> reads = new ArrayList<>();
            for (Session session : sessions)
            {
                reads.add(executor.submit(() -> {
                    long[] sums = new long[2];
                    while (!adding.isDone())
                    {
                        long[] row = readLocal(session, "a read while the durations are added");
                        sums[0] += row[1];
                        sums[1] += row[2];
                    }
                    return sums;
                }));
            }
            adding.get(5, TimeUnit.MINUTES);
            long count = 0;
            long total = 0;
            for (Future<long[]> read : reads)
            {
                long[] sums = read.get(5, TimeUnit.MINUTES);
                count += sums[0];
                total += sums[1];
            }
            long[] last = readLocal(sessions.get(0), "the read after the durations were added");
            count += last[1];
            total += last[2];

            assertThat(count).as("pause_count over every read").isEqualTo(ADDITIONS);
            assertThat(total).as("total_pause_millis over every read").isEqualTo(ADDITIONS);
        }
        finally
        {
            executor.shutdownNow();
            assertThat(executor.awaitTermination(1, TimeUnit.MINUTES)).isTrue();
            for (com.datastax.driver.core.Cluster client : clients)
                client.close();
        }
    }

    @Test
    public void testRefusalsAndReadsThatLeaveTheRowOutOnEachNode()
    {
        for (IInvokableInstance node : cluster)
        {
            withSession(node, session -> {
                String[][] refused = { { "INSERT INTO " + TABLE + " (key, pause_count) VALUES ('local', 1)", MODIFICATION_REFUSED },
                                       { "UPDATE " + TABLE + " SET pause_count = 1 WHERE key = 'local'", MODIFICATION_REFUSED },
                                       { "DELETE FROM " + TABLE + " WHERE key = 'local'", MODIFICATION_REFUSED },
                                       { "TRUNCATE " + TABLE, TRUNCATION_REFUSED } };
                for (String[] statement : refused)
                {
                    assertThatThrownBy(() -> session.execute(statement[0])).as(statement[0])
                                                                           .isInstanceOf(InvalidQueryException.class)
                                                                           .hasMessage(statement[1]);
                    assertThatThrownBy(() -> session.execute(session.prepare(statement[0]).bind())).as("prepared " + statement[0])
                                                                                                   .isInstanceOf(InvalidQueryException.class)
                                                                                                   .hasMessage(statement[1]);
                }

                readLocal(session, "the read that starts the interval");
                add(node, 3, 8, 1);
                assertThat(session.execute("SELECT * FROM " + TABLE + " WHERE key = 'other'").all()).as("a read of another key").isEmpty();
                assertThat(session.execute("SELECT * FROM " + TABLE + " WHERE token(key) > token('local')").all()).as("a read of the tokens above local").isEmpty();
                assertThat(session.execute("SELECT * FROM " + TABLE + " WHERE token(key) < token('local')").all()).as("a read of the tokens below local").isEmpty();
                assertPauses(readLocal(session, "the read after the reads that leave the row out"), 3, 12, 8,
                             "the read after the reads that leave the row out");

                // The reads that show no count still end the interval, after a control read.
                add(node, 2, 5);
                assertPauses(readLocal(session, "the control read"), 2, 7, 5, "the control read");

                add(node, 4);
                assertThat(session.execute("SELECT COUNT(*) FROM " + TABLE).one().getLong(0)).as("SELECT COUNT(*)").isEqualTo(1);
                assertPauses(readLocal(session, "the read after SELECT COUNT(*)"), 0, 0, 0, "the read after SELECT COUNT(*)");

                add(node, 4);
                assertThat(session.execute("SELECT key FROM " + TABLE).all()).extracting(row -> row.getString("key")).as("SELECT key").containsExactly("local");
                assertPauses(readLocal(session, "the read after SELECT key"), 0, 0, 0, "the read after SELECT key");

                add(node, 4);
                assertThat(session.execute("SELECT * FROM " + TABLE + " WHERE key > 'm'").all()).as("a key slice that leaves out local").isEmpty();
                assertPauses(readLocal(session, "the read after the key slice"), 0, 0, 0, "the read after the key slice");
            });
        }
    }

    @Test
    public void testANodeDownLeavesTheOtherNodeAnswering() throws Exception
    {
        IInvokableInstance first = cluster.get(1);
        IInvokableInstance down = cluster.get(2);
        withSession(first, session -> readLocal(session, "the read of node 1 that starts the interval"));
        add(first, 6, 2);
        withSession(down, session -> readLocal(session, "the read of node 2 that starts the interval"));
        add(down, 4);

        down.shutdown().get();
        try
        {
            withSession(first, session -> assertPauses(readLocal(session, "the read of node 1 while node 2 is down"), 2, 8, 6,
                                                       "the read of node 1 while node 2 is down"));
        }
        finally
        {
            down.startup();
        }
        withSession(down, session -> {
            List<Row> rows = session.execute("SELECT * FROM " + TABLE).all();
            assertOneLocalRow(rows, "the first read of node 2 after it starts again");
            assertThat(rows.get(0).getLong("pause_count")).as("pause_count of the first read of node 2 after it starts again").isEqualTo(0);
        });
    }

    @Test
    public void testAListenerOnSomeCollectorsCountsOnlyTheirCollections()
    {
        IInvokableInstance first = cluster.get(1);
        withSession(first, session -> {
            try
            {
                first.runOnInstance(() -> listenOnTheJvm(OLD_GENERATION));
                first.runOnInstance(JvmGcPausesNodesTest::watchTheYoungGeneration);

                long oldAtTheFirstRead = first.callOnInstance(() -> collectorOf(OLD_GENERATION).getCollectionCount());
                readLocal(session, "the read that starts the interval");

                first.runOnInstance(JvmGcPausesNodesTest::collectOldThenYoung);

                long counted = 0;
                long deadline = System.nanoTime() + COLLECTION_TIMEOUT_NANOS;
                while (counted == 0 && System.nanoTime() < deadline)
                {
                    counted += readLocal(session, "a read after the collections")[1];
                    if (counted == 0)
                        Uninterruptibles.sleepUninterruptibly(100, TimeUnit.MILLISECONDS);
                }
                long oldGrowth = first.callOnInstance(() -> collectorOf(OLD_GENERATION).getCollectionCount()) - oldAtTheFirstRead;

                assertThat(counted).as("the collections the table counted").isGreaterThan(0);
                assertThat(counted).as("the collections the table counted, against those of %s since the first read", OLD_GENERATION)
                                   .isLessThanOrEqualTo(oldGrowth);
            }
            finally
            {
                first.runOnInstance(JvmGcPausesNodesTest::stopListening);
            }
        });
    }

    @Test
    public void testMBeanRegistrationOffCountsNothing()
    {
        IInvokableInstance second = cluster.get(2);
        long mark = second.logs().mark();
        assertThat(second.callOnInstance(() -> ((MBeanWrapper.DelegatingMbeanWrapper) MBeanWrapper.instance).getDelegate().getClass().getName()))
            .as("the wrapper of node 2")
            .isEqualTo(MBeanWrapper.NoOpMBeanWrapper.class.getName());
        withSession(second, session -> {
            try
            {
                second.runOnInstance(() -> InNode.inspector = new GCInspector());
                readLocal(session, "the read that starts the interval");

                String thrown = second.callOnInstance(JvmGcPausesNodesTest::handAYoungCollection);
                assertThat(thrown).as("what the listener with no collector throws").isEqualTo(NullPointerException.class.getName());
                assertPauses(readLocal(session, "the read after the notification"), 0, 0, 0, "the read after the notification");
            }
            finally
            {
                second.runOnInstance(() -> InNode.inspector = null);
            }
        });
        assertThat(second.logs().grep(mark, "GCInspector").getResult()).as("the lines of node 2 that name GCInspector").isEmpty();
    }

    private static void add(IInvokableInstance node, long... durations)
    {
        node.runOnInstance(() -> {
            for (long duration : durations)
                GcPauseInterval.instance.add(duration);
        });
    }

    /** Reads the key local and returns its interval_millis, pause_count, total_pause_millis and max_pause_millis. */
    private static long[] readLocal(Session session, String what)
    {
        List<Row> rows = session.execute(READ_LOCAL).all();
        assertOneLocalRow(rows, what);
        return pausesOf(rows.get(0));
    }

    /**
     * Reads a statement of page size 1, checks whether its first page came with a paging state, and walks it to its
     * end, so that a statement with a paging state makes the node read a second page.
     */
    private static long[] readPaged(Session session, SimpleStatement statement, boolean morePages)
    {
        ResultSet read = session.execute(statement);
        assertThat(read.getExecutionInfo().getPagingState() != null).as("a paging state with the first page of %s", statement).isEqualTo(morePages);
        List<Row> rows = read.all();
        assertOneLocalRow(rows, statement.toString());
        return pausesOf(rows.get(0));
    }

    private static void assertOneLocalRow(List<Row> rows, String what)
    {
        assertThat(rows).as(what).extracting(row -> row.getString("key")).containsExactly("local");
    }

    private static long[] pausesOf(Row row)
    {
        return new long[]{ row.getLong("interval_millis"), row.getLong("pause_count"), row.getLong("total_pause_millis"), row.getLong("max_pause_millis") };
    }

    private static void assertPauses(long[] row, long count, long total, long max, String what)
    {
        assertThat(row[1]).as("pause_count of %s", what).isEqualTo(count);
        assertThat(row[2]).as("total_pause_millis of %s", what).isEqualTo(total);
        assertThat(row[3]).as("max_pause_millis of %s", what).isEqualTo(max);
    }

    private static com.datastax.driver.core.Cluster clientOf(IInvokableInstance node)
    {
        InetAddress address = node.broadcastAddress().getAddress();
        return com.datastax.driver.core.Cluster.builder()
                                               .addContactPoints(address)
                                               .withLoadBalancingPolicy(new SingleHostLoadBalancingPolicy(address))
                                               .build();
    }

    // What follows runs inside a node. Each node loads this class in a class loader of its own, so the fields of
    // InNode belong to the node that runs the code.

    private static final class InNode
    {
        /** The listener the test builds on the node. */
        private static GCInspector inspector;
        /** The wrapper the node started with, which the test sets back. */
        private static MBeanWrapper replaced;
        /** Whether the test registered the listener's MBean, so that it unregisters only its own. */
        private static boolean registered;
        private static final List<ObjectName> listenedTo = new ArrayList<>();
        /** The listener of the test on the young generation, and the highest collection id it received. */
        private static NotificationListener youngWatcher;
        private static final AtomicLong youngId = new AtomicLong(-1);
        private static volatile Object allocated;
    }

    /**
     * Gives the node the platform MBean server, builds the listener on it and adds the listener to the named
     * collectors of the JVM.
     */
    private static void listenOnTheJvm(String... collectors)
    {
        try
        {
            listenOnTheJvmOrThrow(collectors);
        }
        catch (JMException e)
        {
            throw new RuntimeException(e);
        }
    }

    private static void listenOnTheJvmOrThrow(String... collectors) throws JMException
    {
        MBeanServer server = ManagementFactory.getPlatformMBeanServer();
        ObjectName me = new ObjectName(GCInspector.MBEAN_NAME);
        MBeanWrapper.DelegatingMbeanWrapper wrapper = (MBeanWrapper.DelegatingMbeanWrapper) MBeanWrapper.instance;
        InNode.replaced = wrapper.getDelegate();
        wrapper.setDelegate(new MBeanWrapper.PlatformMBeanWrapper());
        boolean before = server.isRegistered(me);
        InNode.inspector = new GCInspector();
        InNode.registered = !before && server.isRegistered(me);
        for (String collector : collectors)
        {
            ObjectName name = nameOf(collector);
            server.addNotificationListener(name, InNode.inspector, null, null);
            InNode.listenedTo.add(name);
        }
    }

    /** Adds a listener of the test to the young generation alone, which keeps the highest collection id it gets. */
    private static void watchTheYoungGeneration()
    {
        try
        {
            watchTheYoungGenerationOrThrow();
        }
        catch (JMException e)
        {
            throw new RuntimeException(e);
        }
    }

    private static void watchTheYoungGenerationOrThrow() throws JMException
    {
        InNode.youngId.set(-1);
        InNode.youngWatcher = (Notification notification, Object handback) -> {
            if (GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION.equals(notification.getType()))
            {
                long id = GarbageCollectionNotificationInfo.from((CompositeData) notification.getUserData()).getGcInfo().getId();
                InNode.youngId.accumulateAndGet(id, Math::max);
            }
        };
        ManagementFactory.getPlatformMBeanServer().addNotificationListener(nameOf(YOUNG_GENERATION), InNode.youngWatcher, null, null);
    }

    /** Removes every listener the test added, the listener's MBean, and sets back the wrapper the node started with. */
    private static void stopListening()
    {
        try
        {
            stopListeningOrThrow();
        }
        catch (JMException e)
        {
            throw new RuntimeException(e);
        }
    }

    private static void stopListeningOrThrow() throws JMException
    {
        MBeanServer server = ManagementFactory.getPlatformMBeanServer();
        try
        {
            for (ObjectName name : InNode.listenedTo)
                server.removeNotificationListener(name, InNode.inspector);
            if (InNode.youngWatcher != null)
            {
                server.removeNotificationListener(nameOf(YOUNG_GENERATION), InNode.youngWatcher);
                InNode.youngWatcher = null;
            }
            if (InNode.registered)
            {
                server.unregisterMBean(new ObjectName(GCInspector.MBEAN_NAME));
                InNode.registered = false;
            }
        }
        finally
        {
            InNode.listenedTo.clear();
            InNode.inspector = null;
            if (InNode.replaced != null)
            {
                ((MBeanWrapper.DelegatingMbeanWrapper) MBeanWrapper.instance).setDelegate(InNode.replaced);
                InNode.replaced = null;
            }
        }
    }

    /** Asks the JVM for a garbage collection until the count of a collector grows. */
    private static void collectUntilACountGrows()
    {
        long before = totalCount();
        long deadline = System.nanoTime() + COLLECTION_TIMEOUT_NANOS;
        while (totalCount() <= before)
        {
            if (System.nanoTime() > deadline)
                throw new AssertionError("no garbage collector ran within " + TimeUnit.NANOSECONDS.toSeconds(COLLECTION_TIMEOUT_NANOS) + " seconds");
            System.gc();
        }
    }

    /**
     * Collects the old generation, then allocates until the young generation collects, and waits until the listener
     * of the test has the young collection. Notifications come in order, so the old one has reached its listener too.
     */
    private static void collectOldThenYoung()
    {
        long deadline = System.nanoTime() + COLLECTION_TIMEOUT_NANOS;
        GarbageCollectorMXBean old = collectorOf(OLD_GENERATION);
        long oldBefore = old.getCollectionCount();
        while (old.getCollectionCount() <= oldBefore)
        {
            if (System.nanoTime() > deadline)
                throw new AssertionError(OLD_GENERATION + " did not collect within the time");
            System.gc();
        }

        GarbageCollectorMXBean young = collectorOf(YOUNG_GENERATION);
        long youngBefore = young.getCollectionCount();
        allocateUntilTheCountGrows(young, youngBefore, deadline);
        while (InNode.youngId.get() <= youngBefore)
        {
            if (System.nanoTime() > deadline)
                throw new AssertionError("the listener of the test got no notification of " + YOUNG_GENERATION + " above collection " + youngBefore);
            Uninterruptibles.sleepUninterruptibly(10, TimeUnit.MILLISECONDS);
        }
    }

    /**
     * Hands the listener a notification built from the last collection of the young generation, and returns the
     * name of the class it throws, or an empty text where it throws nothing.
     */
    private static String handAYoungCollection()
    {
        com.sun.management.GarbageCollectorMXBean young = (com.sun.management.GarbageCollectorMXBean) collectorOf(YOUNG_GENERATION);
        GcInfo last = young.getLastGcInfo();
        if (last == null)
        {
            allocateUntilTheCountGrows(young, young.getCollectionCount(), System.nanoTime() + COLLECTION_TIMEOUT_NANOS);
            last = young.getLastGcInfo();
        }
        CompositeData data = new GarbageCollectionNotificationInfo(YOUNG_GENERATION, "end of minor GC", "G1 Evacuation Pause", last).toCompositeData(null);
        Notification notification = new Notification(GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION, young.getObjectName(), 1);
        notification.setUserData(data);
        try
        {
            InNode.inspector.handleNotification(notification, null);
            return "";
        }
        catch (Throwable t)
        {
            return t.getClass().getName();
        }
    }

    private static void allocateUntilTheCountGrows(GarbageCollectorMXBean collector, long before, long deadline)
    {
        while (collector.getCollectionCount() <= before)
        {
            if (System.nanoTime() > deadline)
                throw new AssertionError(collector.getName() + " did not collect within the time");
            for (int i = 0; i < 64; i++)
                InNode.allocated = new byte[64 * 1024];
        }
    }

    private static GarbageCollectorMXBean collectorOf(String name)
    {
        for (GarbageCollectorMXBean collector : ManagementFactory.getGarbageCollectorMXBeans())
        {
            if (collector.getName().equals(name))
                return collector;
        }
        throw new AssertionError("the JVM has no collector " + name);
    }

    private static ObjectName nameOf(String collector) throws JMException
    {
        return new ObjectName(ManagementFactory.GARBAGE_COLLECTOR_MXBEAN_DOMAIN_TYPE + ",name=" + collector);
    }

    private static long totalCount()
    {
        long total = 0;
        for (GarbageCollectorMXBean collector : ManagementFactory.getGarbageCollectorMXBeans())
            total += Math.max(0, collector.getCollectionCount());
        return total;
    }
}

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


package org.chronitondb.metrics.test;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import javax.management.MBeanServerConnection;
import javax.management.ObjectName;
import javax.management.remote.JMXConnector;

import com.codahale.metrics.Metric;
import com.codahale.metrics.Timer;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import org.apache.cassandra.db.ColumnFamilyStore;
import org.apache.cassandra.db.Keyspace;
import org.apache.cassandra.db.compaction.ActiveCompactionsTracker;
import org.apache.cassandra.db.compaction.CompactionInfo;
import org.apache.cassandra.db.compaction.CompactionManager;
import org.apache.cassandra.db.compaction.CompactionTask;
import org.apache.cassandra.db.compaction.OperationType;
import org.apache.cassandra.db.lifecycle.LifecycleTransaction;
import org.apache.cassandra.distributed.Cluster;
import org.apache.cassandra.distributed.api.ConsistencyLevel;
import org.apache.cassandra.distributed.api.IInvokableInstance;
import org.apache.cassandra.distributed.shared.JMXUtil;
import org.apache.cassandra.distributed.test.TestBaseImpl;
import org.apache.cassandra.io.sstable.Component;
import org.apache.cassandra.io.sstable.Descriptor;
import org.apache.cassandra.io.sstable.format.SSTableReader;
import org.apache.cassandra.io.sstable.format.TOCComponent;
import org.apache.cassandra.io.util.File;
import org.apache.cassandra.metrics.DecayingEstimatedHistogramReservoir;

import static org.apache.cassandra.concurrent.ExecutorFactory.Global.executorFactory;
import static org.apache.cassandra.distributed.api.Feature.GOSSIP;
import static org.apache.cassandra.distributed.api.Feature.JMX;
import static org.apache.cassandra.distributed.api.Feature.NATIVE_PROTOCOL;
import static org.apache.cassandra.distributed.api.Feature.NETWORK;
import static org.apache.cassandra.metrics.CassandraMetricsRegistry.Metrics;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The compaction time metrics on two nodes, each with three data directories, each node read over its own JMX
 * connection. Each node times its own compactions only.
 */
public class CompactionTimingNodesTest extends TestBaseImpl
{
    private static final String KS = "compaction_timing_nodes";
    private static final String NODE_TIMER = "org.chronitondb.metrics:type=CompactionTiming,name=CompactionTime";
    private static final String NODE_COUNTER = "org.chronitondb.metrics:type=CompactionTiming,name=CompactionTotalTime";
    private static final String TIMER_PREFIX = "org.chronitondb.metrics.";
    private static final String TABLE_TIMER_PREFIX = TIMER_PREFIX + "CompactionTiming.CompactionTime.";
    private static final String NODE_TIMER_REGISTRY_NAME = TABLE_TIMER_PREFIX + "all";
    private static final String DISABLED = " WITH compaction = {'class': 'SizeTieredCompactionStrategy', 'enabled': 'false'}";
    private static final long HUNDRED_DAYS_MICROS = TimeUnit.DAYS.toMicros(100);

    private static Cluster cluster;

    @BeforeClass
    public static void startCluster() throws IOException
    {
        cluster = Cluster.build(2)
                         .withDataDirCount(3)
                         .withConfig(config -> config.with(GOSSIP, NETWORK, NATIVE_PROTOCOL, JMX))
                         .start();
        cluster.schemaChange("CREATE KEYSPACE " + KS + " WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 2}");
    }

    @AfterClass
    public static void closeCluster()
    {
        if (cluster != null)
            cluster.close();
    }

    @Test
    public void testEachNodeTimesItsOwnCompactions() throws Exception
    {
        cluster.schemaChange("CREATE TABLE " + KS + ".owned (k int PRIMARY KEY, v int)" + DISABLED);
        cluster.schemaChange("CREATE INDEX owned_v ON " + KS + ".owned (v) USING 'legacy_local_table'");
        for (IInvokableInstance node : cluster)
        {
            withJmx(node, jmx -> {
                for (String name : new String[]{ NODE_TIMER, NODE_COUNTER, tableMBean("owned", "CompactionTime"), tableMBean("owned", "CompactionTotalTime"),
                                                 indexMBean("owned", "owned_v", "CompactionTime"), indexMBean("owned", "owned_v", "CompactionTotalTime") })
                    assertThat(jmx.isRegistered(new ObjectName(name))).as("node %s holds %s", node.config().num(), name).isTrue();
            });
        }

        long nodeBefore = count(cluster.get(1), NODE_TIMER);
        long tableBefore = count(cluster.get(1), tableMBean("owned", "CompactionTime"));
        long otherBefore = count(cluster.get(2), tableMBean("owned", "CompactionTime"));
        long nodeTotalBefore = count(cluster.get(1), NODE_COUNTER);
        long tableTotalBefore = count(cluster.get(1), tableMBean("owned", "CompactionTotalTime"));
        long otherTotalBefore = count(cluster.get(2), tableMBean("owned", "CompactionTotalTime"));
        for (int flush = 0; flush < 2; flush++)
        {
            for (int k = 0; k < 10; k++)
                cluster.coordinator(1).execute("INSERT INTO " + KS + ".owned (k, v) VALUES (?, ?)", ConsistencyLevel.ALL, k + flush * 10, k);
            cluster.get(1).flush(KS);
        }
        assertThat(cluster.get(1).nodetoolResult("compact", KS, "owned").getRc()).as("the exit status of the compaction on node 1").isZero();

        assertThat(count(cluster.get(1), NODE_TIMER)).as("the count of node 1").isGreaterThan(nodeBefore);
        assertThat(count(cluster.get(1), tableMBean("owned", "CompactionTime"))).as("the count of the table on node 1").isGreaterThan(tableBefore);
        assertThat(count(cluster.get(2), tableMBean("owned", "CompactionTime"))).as("the count of the table on node 2").isEqualTo(otherBefore);
        assertThat(count(cluster.get(1), NODE_COUNTER)).as("the counter of node 1").isGreaterThan(nodeTotalBefore);
        assertThat(count(cluster.get(1), tableMBean("owned", "CompactionTotalTime"))).as("the counter of the table on node 1").isGreaterThan(tableTotalBefore);
        assertThat(count(cluster.get(2), tableMBean("owned", "CompactionTotalTime"))).as("the counter of the table on node 2").isEqualTo(otherTotalBefore);
    }

    @Test
    public void testRelocationOfAMisplacedSSTableIsTimed() throws Exception
    {
        IInvokableInstance node = cluster.get(1);
        cluster.schemaChange("CREATE TABLE " + KS + ".moved (k text PRIMARY KEY, v text)" + DISABLED);
        for (int file = 0; file < 5; file++)
        {
            for (int k = file * 100; k < (file + 1) * 100; k++)
                node.executeInternal("INSERT INTO " + KS + ".moved (k, v) VALUES (?, 'value')", Integer.toString(k));
            node.flush(KS);
        }
        node.runOnInstance(() -> misplaceOneSSTable(KS, "moved"));
        assertThat(node.callOnInstance(() -> Keyspace.open(KS).getColumnFamilyStore("moved").hasMisplacedSSTables()))
            .as("the table holds a misplaced sstable").isTrue();

        long rows = historyRows(node, "moved");
        long tableBefore = count(node, tableMBean("moved", "CompactionTime"));
        long nodeBefore = count(node, NODE_TIMER);
        assertThat(node.nodetoolResult("relocatesstables", KS, "moved").getRc()).as("the exit status of relocatesstables").isZero();

        long newRows = historyRows(node, "moved") - rows;
        assertThat(newRows).as("rows the relocation added to the compaction history").isPositive();
        assertThat(count(node, tableMBean("moved", "CompactionTime")) - tableBefore).as("the rise of the count of the table").isEqualTo(newRows);
        assertThat(count(node, NODE_TIMER) - nodeBefore).as("the rise of the count of the node").isGreaterThanOrEqualTo(newRows);
        assertThat(node.callOnInstance(() -> Keyspace.open(KS).getColumnFamilyStore("moved").hasMisplacedSSTables()))
            .as("the table holds a misplaced sstable after the relocation").isFalse();
    }

    @Test
    public void testConcurrentCompactionsAllCount()
    {
        IInvokableInstance node = cluster.get(1);
        String[] tables = { "together_1", "together_2", "together_3", "together_4" };
        for (String table : tables)
        {
            cluster.schemaChange("CREATE TABLE " + KS + '.' + table + " (k int PRIMARY KEY, v int)" + DISABLED);
            for (int flush = 0; flush < 2; flush++)
            {
                for (int k = 0; k < 10; k++)
                    node.executeInternal("INSERT INTO " + KS + '.' + table + " (k, v) VALUES (?, ?)", k + flush * 10, k);
                node.flush(KS);
            }
        }

        long[] result = node.callOnInstance(() -> compactTogether(KS, tables));
        assertThat(result[0]).as("the four begins were seen before the first finish").isEqualTo(1);
        assertThat(result[1]).as("the rise of the count of the node").isEqualTo(4);
        assertThat(result[2]).as("the sum of the rises of the counts of every table store").isEqualTo(result[1]);
        for (int i = 0; i < tables.length; i++)
            assertThat(result[3 + i]).as("the rise of the count of %s", tables[i]).isEqualTo(1);
    }

    @Test
    public void testDropRemovesTheMetricsOnEachNode() throws Exception
    {
        cluster.schemaChange("CREATE TABLE " + KS + ".dropped (k int PRIMARY KEY, v int)" + DISABLED);
        String[] names = { tableMBean("dropped", "CompactionTime"), tableMBean("dropped", "CompactionTotalTime") };
        for (IInvokableInstance node : cluster)
            withJmx(node, jmx -> {
                for (String name : names)
                    assertThat(jmx.isRegistered(new ObjectName(name))).as("node %s holds %s", node.config().num(), name).isTrue();
            });
        cluster.schemaChange("DROP TABLE " + KS + ".dropped");
        for (IInvokableInstance node : cluster)
            withJmx(node, jmx -> {
                for (String name : names)
                    assertThat(jmx.isRegistered(new ObjectName(name))).as("node %s holds %s after the drop", node.config().num(), name).isFalse();
            });
    }

    @Test
    public void testRestartStartsTheMetricsAtZero() throws Exception
    {
        IInvokableInstance node = cluster.get(1);
        cluster.schemaChange("CREATE TABLE " + KS + ".restarted (k int PRIMARY KEY, v int)" + DISABLED);
        cluster.schemaChange("CREATE INDEX restarted_v ON " + KS + ".restarted (v) USING 'legacy_local_table'");
        for (int flush = 0; flush < 2; flush++)
        {
            for (int k = 0; k < 10; k++)
                node.executeInternal("INSERT INTO " + KS + ".restarted (k, v) VALUES (?, ?)", k + flush * 10, k);
            node.flush(KS);
        }
        assertThat(node.nodetoolResult("compact", KS, "restarted").getRc()).as("the exit status of the compaction").isZero();
        node.runOnInstance(() -> {
            ColumnFamilyStore base = Keyspace.open(KS).getColumnFamilyStore("restarted");
            base.indexManager.getAllIndexColumnFamilyStores().iterator().next().metric.compactionTiming.record(TimeUnit.MILLISECONDS.toNanos(5));
            base.metric.compactionTiming.record(TimeUnit.DAYS.toNanos(100));
        });

        String[] tableNames = { tableMBean("restarted", "CompactionTime"), tableMBean("restarted", "CompactionTotalTime"),
                                indexMBean("restarted", "restarted_v", "CompactionTime"), indexMBean("restarted", "restarted_v", "CompactionTotalTime") };
        int bucket = DecayingEstimatedHistogramReservoir.findIndex(DecayingEstimatedHistogramReservoir.DEFAULT_WITHOUT_ZERO_BUCKET_OFFSETS, HUNDRED_DAYS_MICROS);
        withJmx(node, jmx -> {
            assertThat(attributeCount(jmx, tableNames[0])).as("the count of the table before the restart").isPositive();
            assertThat(attributeCount(jmx, tableNames[2])).as("the count of the index table before the restart").isPositive();
            assertThat(attributeCount(jmx, NODE_COUNTER)).as("the counter of the node before the restart").isGreaterThanOrEqualTo(HUNDRED_DAYS_MICROS);
            assertThat(values(jmx, NODE_TIMER)[bucket]).as("the bucket of 100 days of the timer of the node before the restart").isPositive();
        });

        node.shutdown().get();
        node.startup();

        withJmx(node, jmx -> {
            for (String name : tableNames)
                assertThat(attributeCount(jmx, name)).as("%s after the restart", name).isZero();
            assertThat(attributeCount(jmx, NODE_COUNTER)).as("the counter of the node after the restart").isLessThan(HUNDRED_DAYS_MICROS);
            assertThat(values(jmx, NODE_TIMER)[bucket]).as("the bucket of 100 days of the timer of the node after the restart").isZero();
        });
    }

    // How the test reaches the nodes and reads them.

    @FunctionalInterface
    private interface JmxCheck
    {
        void check(MBeanServerConnection jmx) throws Exception;
    }

    private static void withJmx(IInvokableInstance node, JmxCheck check) throws Exception
    {
        try (JMXConnector connector = JMXUtil.getJmxConnector(node.config()))
        {
            check.check(connector.getMBeanServerConnection());
        }
    }

    private static long count(IInvokableInstance node, String mbean) throws Exception
    {
        long[] count = new long[1];
        withJmx(node, jmx -> count[0] = attributeCount(jmx, mbean));
        return count[0];
    }

    private static long attributeCount(MBeanServerConnection jmx, String mbean) throws Exception
    {
        return (Long) jmx.getAttribute(new ObjectName(mbean), "Count");
    }

    private static long[] values(MBeanServerConnection jmx, String mbean) throws Exception
    {
        return (long[]) jmx.invoke(new ObjectName(mbean), "values", null, null);
    }

    private static String tableMBean(String table, String metric)
    {
        return String.format("org.chronitondb.metrics:type=CompactionTiming,keyspace=%s,scope=%s,name=%s", KS, table, metric);
    }

    private static String indexMBean(String table, String index, String metric)
    {
        return String.format("org.chronitondb.metrics:type=IndexCompactionTiming,keyspace=%s,scope=%s.%s,name=%s", KS, table, index, metric);
    }

    private static long historyRows(IInvokableInstance node, String table)
    {
        long rows = 0;
        for (Object[] row : node.executeInternal("SELECT keyspace_name, columnfamily_name FROM system.compaction_history"))
        {
            if (KS.equals(row[0]) && table.equals(row[1]))
                rows++;
        }
        return rows;
    }

    // What runs inside a node.

    /**
     * Copies one sstable of the table into another data directory of the node under a new name and loads the copy,
     * as the multiple data directory test of Apache Cassandra does, so the table holds an sstable out of its place.
     */
    public static void misplaceOneSSTable(String keyspace, String table)
    {
        ColumnFamilyStore store = Keyspace.open(keyspace).getColumnFamilyStore(table);
        Iterator<SSTableReader> sstables = store.getLiveSSTables().iterator();
        Descriptor first = sstables.next().descriptor;
        Descriptor second = null;
        while (sstables.hasNext() && second == null)
        {
            second = sstables.next().descriptor;
            if (first.directory.equals(second.directory))
                second = null;
        }
        assertThat(second).as("an sstable in a second data directory").isNotNull();
        Descriptor copy = store.newSSTableDescriptor(second.directory);
        for (Component component : TOCComponent.loadOrCreate(first))
        {
            File file = first.fileFor(component);
            if (!file.exists())
                continue;
            try
            {
                Files.copy(file.toPath(), copy.fileFor(component).toPath());
            }
            catch (IOException e)
            {
                throw new RuntimeException(e);
            }
        }
        ColumnFamilyStore.loadNewSSTables(keyspace, table);
    }

    /**
     * Runs one compaction task for each table on a thread of its own, all held at their begin until the last has
     * begun, while background compaction is off for every table store of the node. Returns whether the four begins
     * came before the first finish, the rise of the count of the node, the sum of the rises of every table store and
     * the rise of each table.
     */
    public static long[] compactTogether(String keyspace, String[] tables)
    {
        try
        {
            return compactTogetherOnTheNode(keyspace, tables);
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }

    private static long[] compactTogetherOnTheNode(String keyspace, String[] tables) throws InterruptedException
    {
        List<ColumnFamilyStore> turnedOff = new ArrayList<>();
        for (Keyspace each : Keyspace.all())
        {
            for (ColumnFamilyStore store : each.getColumnFamilyStores())
            {
                if (!store.isAutoCompactionDisabled())
                {
                    store.disableAutoCompaction();
                    turnedOff.add(store);
                }
            }
        }
        try
        {
            long deadline = System.nanoTime() + TimeUnit.MINUTES.toNanos(2);
            while (CompactionManager.instance.hasOngoingOrPendingTasks())
            {
                if (System.nanoTime() > deadline)
                    throw new AssertionError("a compaction still runs after two minutes");
                Thread.sleep(50);
            }

            Map<String, Long> before = timerCounts();
            MeetingTracker tracker = new MeetingTracker(tables.length);
            List<Thread> threads = new ArrayList<>();
            List<Throwable> failures = new ArrayList<>();
            for (String table : tables)
            {
                ColumnFamilyStore store = Keyspace.open(keyspace).getColumnFamilyStore(table);
                Thread thread = executorFactory().startThread("compaction-timing-" + table, () -> {
                    try (LifecycleTransaction txn = store.getTracker().tryModify(store.getLiveSSTables(), OperationType.COMPACTION))
                    {
                        new CompactionTask(store, txn, 0).execute(tracker);
                    }
                    catch (Throwable t)
                    {
                        synchronized (failures)
                        {
                            failures.add(t);
                        }
                    }
                });
                threads.add(thread);
            }
            for (Thread thread : threads)
            {
                thread.join(TimeUnit.MINUTES.toMillis(2));
                if (thread.isAlive())
                    throw new AssertionError("the compaction task on " + thread.getName() + " still runs after two minutes");
            }
            synchronized (failures)
            {
                if (!failures.isEmpty())
                    throw new AssertionError("a compaction task failed", failures.get(0));
            }
            Map<String, Long> after = timerCounts();

            long[] result = new long[3 + tables.length];
            result[0] = tracker.allBegunBeforeFirstFinish.get() ? 1 : 0;
            result[1] = after.get(NODE_TIMER_REGISTRY_NAME) - before.get(NODE_TIMER_REGISTRY_NAME);
            for (Map.Entry<String, Long> count : after.entrySet())
            {
                if (!count.getKey().equals(NODE_TIMER_REGISTRY_NAME))
                    result[2] += count.getValue() - before.getOrDefault(count.getKey(), 0L);
            }
            for (int i = 0; i < tables.length; i++)
            {
                String name = TABLE_TIMER_PREFIX + keyspace + '.' + tables[i];
                result[3 + i] = after.get(name) - before.get(name);
            }
            return result;
        }
        finally
        {
            for (ColumnFamilyStore store : turnedOff)
                store.enableAutoCompaction();
        }
    }

    /** The count of every timer of the feature in the registry of the node, by its registry name. */
    private static Map<String, Long> timerCounts()
    {
        Map<String, Long> counts = new HashMap<>();
        for (Map.Entry<String, Metric> metric : Metrics.getMetrics().entrySet())
        {
            if (metric.getKey().startsWith(TIMER_PREFIX) && metric.getValue() instanceof Timer)
                counts.put(metric.getKey(), ((Timer) metric.getValue()).getCount());
        }
        return counts;
    }

    /** A tracker that holds each task at its begin until every task has begun, and notes what came first. */
    public static class MeetingTracker implements ActiveCompactionsTracker
    {
        private final CountDownLatch allBegun;
        private final int tasks;
        private final AtomicInteger begins = new AtomicInteger();
        private final AtomicBoolean finishSeen = new AtomicBoolean();
        final AtomicBoolean allBegunBeforeFirstFinish = new AtomicBoolean();

        MeetingTracker(int tasks)
        {
            this.tasks = tasks;
            this.allBegun = new CountDownLatch(tasks);
        }

        @Override
        public void beginCompaction(CompactionInfo.Holder ci)
        {
            begins.incrementAndGet();
            allBegun.countDown();
            try
            {
                allBegun.await(2, TimeUnit.MINUTES);
            }
            catch (InterruptedException e)
            {
                Thread.currentThread().interrupt();
            }
        }

        @Override
        public void finishCompaction(CompactionInfo.Holder ci)
        {
            if (finishSeen.compareAndSet(false, true))
                allBegunBeforeFirstFinish.set(begins.get() == tasks);
        }
    }
}

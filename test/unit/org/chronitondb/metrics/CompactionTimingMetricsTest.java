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


package org.chronitondb.metrics;

import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import javax.management.MBeanAttributeInfo;
import javax.management.MBeanInfo;
import javax.management.MBeanOperationInfo;
import javax.management.ObjectName;

import org.junit.BeforeClass;
import org.junit.Test;

import com.codahale.metrics.Counter;
import com.codahale.metrics.Metric;
import com.codahale.metrics.Reservoir;
import com.codahale.metrics.Timer;

import org.apache.cassandra.Util;
import org.apache.cassandra.concurrent.ScheduledExecutors;
import org.apache.cassandra.config.DatabaseDescriptor;
import org.apache.cassandra.cql3.CQLTester;
import org.apache.cassandra.db.ColumnFamilyStore;
import org.apache.cassandra.db.Keyspace;
import org.apache.cassandra.db.compaction.ActiveCompactionsTracker;
import org.apache.cassandra.db.compaction.CompactionInfo;
import org.apache.cassandra.db.compaction.CompactionManager;
import org.apache.cassandra.db.compaction.CompactionTask;
import org.apache.cassandra.db.compaction.OperationType;
import org.apache.cassandra.db.lifecycle.LifecycleTransaction;
import org.apache.cassandra.io.sstable.format.SSTableReader;
import org.apache.cassandra.metrics.CassandraMetricsRegistry;
import org.apache.cassandra.metrics.CassandraMetricsRegistry.MetricName;
import org.apache.cassandra.metrics.DecayingEstimatedHistogramReservoir;
import org.apache.cassandra.metrics.ScalingReservoir;
import org.apache.cassandra.metrics.SnapshottingReservoir;
import org.apache.cassandra.metrics.SnapshottingTimer;
import org.apache.cassandra.utils.MBeanWrapper;

import static org.apache.cassandra.concurrent.ExecutorFactory.Global.executorFactory;
import static org.apache.cassandra.metrics.CassandraMetricsRegistry.Metrics;
import static org.apache.cassandra.utils.Clock.Global.nanoTime;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The compaction time metrics on a node of {@code CQLTester}, read over JMX and in the registry. Background
 * compaction is off for every table store, so the only compactions are those a test starts, and each test judges
 * the rise of a value of the node metrics between its own readings.
 */
public class CompactionTimingMetricsTest extends CQLTester
{
    public static final String NODE_TIMER_REGISTRY_NAME = "org.chronitondb.metrics.CompactionTiming.CompactionTime.all";
    public static final String NODE_COUNTER_REGISTRY_NAME = "org.chronitondb.metrics.CompactionTiming.CompactionTotalTime.all";
    public static final String NODE_TIMER_MBEAN = "org.chronitondb.metrics:type=CompactionTiming,name=CompactionTime";
    public static final String NODE_COUNTER_MBEAN = "org.chronitondb.metrics:type=CompactionTiming,name=CompactionTotalTime";
    public static final String FEATURE_PREFIX = "org.chronitondb.metrics.";
    public static final long HIGHEST_EDGE_MICROS = 18_165_375_903_306L;
    public static final long[] OFFSETS = DecayingEstimatedHistogramReservoir.DEFAULT_WITHOUT_ZERO_BUCKET_OFFSETS;
    public static final String LEGACY_INDEX = "USING 'legacy_local_table'";

    @BeforeClass
    public static void setUpJmxAndStopBackgroundCompaction() throws Exception
    {
        DatabaseDescriptor.setMaterializedViewsEnabled(true);
        startJMXServer();
        createMBeanServerConnection();
        stopBackgroundCompaction();
    }

    /** Turns background compaction off for every table store of the node and waits until no compaction runs. */
    public static void stopBackgroundCompaction() throws InterruptedException
    {
        for (Keyspace keyspace : Keyspace.all())
            for (ColumnFamilyStore store : keyspace.getColumnFamilyStores())
                store.disableAutoCompaction();
        waitForNoCompaction();
    }

    public static void waitForNoCompaction() throws InterruptedException
    {
        long deadline = System.nanoTime() + TimeUnit.MINUTES.toNanos(2);
        while (CompactionManager.instance.hasOngoingOrPendingTasks())
        {
            assertThat(System.nanoTime()).as("a compaction still runs after two minutes").isLessThan(deadline);
            Thread.sleep(50);
        }
    }

    // The names and the readings that the tests of the feature share.

    public static ObjectName tableMBean(String keyspace, String table, String metric) throws Exception
    {
        return new ObjectName(String.format("org.chronitondb.metrics:type=CompactionTiming,keyspace=%s,scope=%s,name=%s", keyspace, table, metric));
    }

    public static ObjectName indexMBean(String keyspace, String table, String index, String metric) throws Exception
    {
        return new ObjectName(String.format("org.chronitondb.metrics:type=IndexCompactionTiming,keyspace=%s,scope=%s.%s,name=%s", keyspace, table, index, metric));
    }

    public static String tableRegistryName(String keyspace, String table, String metric)
    {
        return "org.chronitondb.metrics.CompactionTiming." + metric + '.' + keyspace + '.' + table;
    }

    public static String indexRegistryName(String keyspace, String table, String index, String metric)
    {
        return "org.chronitondb.metrics.IndexCompactionTiming." + metric + '.' + keyspace + '.' + table + '.' + index;
    }

    public static Metric metric(String registryName)
    {
        return Metrics.getMetrics().get(registryName);
    }

    public static long timerCount(String registryName)
    {
        return ((Timer) metric(registryName)).getCount();
    }

    public static long counterValue(String registryName)
    {
        return ((Counter) metric(registryName)).getCount();
    }

    public static long[] timerValues(String registryName)
    {
        return ((Timer) metric(registryName)).getSnapshot().getValues();
    }

    public static long nodeCount()
    {
        return timerCount(NODE_TIMER_REGISTRY_NAME);
    }

    public static long nodeTotal()
    {
        return counterValue(NODE_COUNTER_REGISTRY_NAME);
    }

    /**
     * Every metric of the feature in the registry by its registry name, a timer by its count, a counter by its value.
     * It first waits for the tables that earlier tests left to be dropped, so that no drop removes a metric between
     * two readings of one test.
     */
    public static Map<String, Long> featureReadings()
    {
        waitForEarlierDrops();
        Map<String, Long> readings = new HashMap<>();
        for (Map.Entry<String, Metric> entry : Metrics.getMetrics().entrySet())
        {
            if (!entry.getKey().startsWith(FEATURE_PREFIX))
                continue;
            Metric metric = entry.getValue();
            if (metric instanceof Timer)
                readings.put(entry.getKey(), ((Timer) metric).getCount());
            else if (metric instanceof Counter)
                readings.put(entry.getKey(), ((Counter) metric).getCount());
        }
        return readings;
    }

    /**
     * The base class drops the tables of a test after it ends, in a task on the one thread of the optional tasks.
     * A task put on that thread now runs after each such drop, so its end means the drops are done.
     */
    public static void waitForEarlierDrops()
    {
        try
        {
            ScheduledExecutors.optionalTasks.submit(() -> {}).get(2, TimeUnit.MINUTES);
        }
        catch (Exception e)
        {
            throw new AssertionError("the drops of the tables of earlier tests did not end within two minutes", e);
        }
    }

    public static Set<String> featureNames()
    {
        return featureReadings().keySet();
    }

    public static long[] rise(long[] before, long[] after)
    {
        long[] rise = new long[after.length];
        for (int i = 0; i < after.length; i++)
            rise[i] = after[i] - before[i];
        return rise;
    }

    /** The bucket of a timer of the feature that holds a number of whole microseconds. */
    public static int bucketOf(long micros)
    {
        return DecayingEstimatedHistogramReservoir.findIndex(OFFSETS, micros);
    }

    /** A tracker that reads the clock of the node when the task reports its begin and its finish. */
    public static class ClockTracker implements ActiveCompactionsTracker
    {
        public final AtomicLong begun = new AtomicLong(-1);
        public final AtomicLong finished = new AtomicLong(-1);

        @Override
        public void beginCompaction(CompactionInfo.Holder ci)
        {
            begun.set(nanoTime());
        }

        @Override
        public void finishCompaction(CompactionInfo.Holder ci)
        {
            finished.set(nanoTime());
        }
    }

    /** Builds one compaction task over every live sstable of the store and runs it with the tracker given. */
    public static void runTask(ColumnFamilyStore store, ActiveCompactionsTracker tracker)
    {
        Set<SSTableReader> sstables = store.getLiveSSTables();
        try (LifecycleTransaction txn = store.getTracker().tryModify(sstables, OperationType.COMPACTION))
        {
            assertThat(txn).as("the sstables of %s could be marked as compacting", store.name).isNotNull();
            new CompactionTask(store, txn, 0).execute(tracker);
        }
    }

    private String table(String definition)
    {
        String table = createTable(definition);
        disableCompaction(KEYSPACE, table);
        return table;
    }

    private ColumnFamilyStore storeWithTwoSSTables(String table) throws Throwable
    {
        execute("INSERT INTO %s (k, v) VALUES (1, 1)");
        execute("INSERT INTO %s (k, v) VALUES (2, 2)");
        flush();
        execute("INSERT INTO %s (k, v) VALUES (3, 3)");
        execute("INSERT INTO %s (k, v) VALUES (4, 4)");
        flush();
        ColumnFamilyStore store = getColumnFamilyStore(KEYSPACE, table);
        assertThat(store.getLiveSSTables()).hasSize(2);
        return store;
    }

    private static Object attribute(ObjectName name, String attribute) throws Exception
    {
        return jmxConnection.getAttribute(name, attribute);
    }

    private static long[] jmxValues(ObjectName name) throws Exception
    {
        return (long[]) jmxConnection.invoke(name, "values", null, null);
    }

    @Test
    public void testNodeHoldsItsTimerAndItsCounter() throws Exception
    {
        for (String mbean : new String[]{ NODE_TIMER_MBEAN, NODE_COUNTER_MBEAN })
        {
            ObjectName name = new ObjectName(mbean);
            assertThat(jmxConnection.isRegistered(name)).as("JMX holds %s", mbean).isTrue();
            assertThat(attribute(name, "Count")).as("the Count of %s", mbean).isInstanceOf(Long.class);
        }
        assertThat(metric(NODE_TIMER_REGISTRY_NAME)).isInstanceOf(Timer.class);
        assertThat(metric(NODE_COUNTER_REGISTRY_NAME)).isInstanceOf(Counter.class);
    }

    @Test
    public void testEveryAttributeOfAnEmptyTimerReads() throws Exception
    {
        String table = table("CREATE TABLE %s (k int PRIMARY KEY, v int)");
        ObjectName timer = tableMBean(KEYSPACE, table, "CompactionTime");
        ObjectName anticompaction = new ObjectName(String.format("org.apache.cassandra.metrics:type=Table,keyspace=%s,scope=%s,name=AnticompactionTime", KEYSPACE, table));

        assertThat(attribute(timer, "Count")).isEqualTo(0L);
        assertThat(jmxValues(timer)).hasSize(165).containsOnly(0L);
        MBeanInfo info = jmxConnection.getMBeanInfo(timer);
        for (MBeanAttributeInfo attributeInfo : info.getAttributes())
        {
            String name = attributeInfo.getName();
            Object ours = attribute(timer, name);
            if (ours instanceof long[])
            {
                assertThat((long[]) ours).as("the attribute %s", name).hasSize(165).containsOnly(0L);
                continue;
            }
            Object stock = attribute(anticompaction, name);
            if (ours instanceof Number)
                assertThat(Double.compare(((Number) ours).doubleValue(), ((Number) stock).doubleValue()))
                    .as("the attribute %s reads %s where the empty AnticompactionTime reads %s", name, ours, stock).isZero();
            else
                assertThat(ours).as("the attribute %s", name).isEqualTo(stock);
        }
    }

    @Test
    public void testTableHoldsItsTimerAndItsCounter() throws Throwable
    {
        String table = table("CREATE TABLE %s (k int PRIMARY KEY, v int)");
        String view = createViewAsync("CREATE MATERIALIZED VIEW %s AS SELECT k, v FROM %s WHERE k IS NOT NULL AND v IS NOT NULL PRIMARY KEY (v, k)");
        String otherKeyspace = createKeyspace("CREATE KEYSPACE %s WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 1}");
        createTable(otherKeyspace, "CREATE TABLE %s (k int PRIMARY KEY, v int)", table);

        String[][] stores = { { KEYSPACE, table }, { KEYSPACE, view }, { otherKeyspace, table }, { "system", "local" } };
        for (String[] store : stores)
        {
            for (String metric : new String[]{ "CompactionTime", "CompactionTotalTime" })
            {
                assertThat(jmxConnection.isRegistered(tableMBean(store[0], store[1], metric)))
                    .as("JMX holds %s of %s.%s", metric, store[0], store[1]).isTrue();
                assertThat(metric(tableRegistryName(store[0], store[1], metric)))
                    .as("the registry holds %s of %s.%s", metric, store[0], store[1]).isNotNull();
            }
        }
    }

    @Test
    public void testIndexTableHoldsItsTimerAndItsCounterUnderTheIndexType() throws Throwable
    {
        String table = table("CREATE TABLE %s (k int PRIMARY KEY, v int)");
        String index = createIndex("CREATE INDEX ON %s (v) " + LEGACY_INDEX);
        for (String metric : new String[]{ "CompactionTime", "CompactionTotalTime" })
        {
            assertThat(jmxConnection.isRegistered(indexMBean(KEYSPACE, table, index, metric))).as("JMX holds %s of the index table", metric).isTrue();
            assertThat(jmxConnection.queryNames(new ObjectName(String.format("org.chronitondb.metrics:type=CompactionTiming,keyspace=%s,scope=%s.%s,*", KEYSPACE, table, index)), null))
                .as("no MBean of the index table under the type CompactionTiming").isEmpty();
            assertThat(metric(indexRegistryName(KEYSPACE, table, index, metric))).as("the registry holds %s of the index table", metric).isNotNull();
        }
    }

    @Test
    public void testCompactionRaisesTheFourMetricsOnce() throws Throwable
    {
        String table = table("CREATE TABLE %s (k int PRIMARY KEY, v int)");
        ColumnFamilyStore store = storeWithTwoSSTables(table);
        String tableTimer = tableRegistryName(KEYSPACE, table, "CompactionTime");
        String tableCounter = tableRegistryName(KEYSPACE, table, "CompactionTotalTime");

        Map<String, Long> before = featureReadings();
        long[] tableValuesBefore = timerValues(tableTimer);
        long[] nodeValuesBefore = timerValues(NODE_TIMER_REGISTRY_NAME);
        ClockTracker tracker = new ClockTracker();
        long outerStart = nanoTime();
        runTask(store, tracker);
        long outerEnd = nanoTime();
        Map<String, Long> after = featureReadings();

        assertThat(after.get(tableTimer) - before.get(tableTimer)).as("the count of the table rises by one").isEqualTo(1);
        assertThat(after.get(NODE_TIMER_REGISTRY_NAME) - before.get(NODE_TIMER_REGISTRY_NAME)).as("the count of the node rises by one").isEqualTo(1);
        long tableRise = after.get(tableCounter) - before.get(tableCounter);
        long nodeRise = after.get(NODE_COUNTER_REGISTRY_NAME) - before.get(NODE_COUNTER_REGISTRY_NAME);
        assertThat(tracker.begun.get()).as("the task reported its begin").isPositive();
        assertThat(tracker.finished.get()).as("the task reported its finish").isPositive();
        long lower = TimeUnit.NANOSECONDS.toMicros(tracker.finished.get() - tracker.begun.get());
        long upper = TimeUnit.NANOSECONDS.toMicros(outerEnd - outerStart);
        assertThat(tableRise).as("the counter of the table").isBetween(lower, upper);
        assertThat(nodeRise).as("the counter of the node").isEqualTo(tableRise);

        long[] expected = new long[165];
        expected[bucketOf(tableRise)] = 1;
        assertThat(rise(tableValuesBefore, timerValues(tableTimer))).as("the buckets of the table timer").containsExactly(expected);
        assertThat(rise(nodeValuesBefore, timerValues(NODE_TIMER_REGISTRY_NAME))).as("the buckets of the node timer").containsExactly(expected);

        for (Map.Entry<String, Long> reading : before.entrySet())
        {
            String name = reading.getKey();
            if (name.equals(tableTimer) || name.equals(tableCounter) || name.equals(NODE_TIMER_REGISTRY_NAME) || name.equals(NODE_COUNTER_REGISTRY_NAME))
                continue;
            assertThat(after.get(name)).as("the metric %s of another store", name).isEqualTo(reading.getValue());
        }
    }

    @Test
    public void testIndexTableCompactionCountsForTheIndexTableAndTheNode() throws Throwable
    {
        String table = table("CREATE TABLE %s (k int PRIMARY KEY, v int)");
        String index = createIndex("CREATE INDEX ON %s (v) " + LEGACY_INDEX);
        ColumnFamilyStore base = storeWithTwoSSTables(table);
        ColumnFamilyStore indexStore = base.indexManager.getAllIndexColumnFamilyStores().iterator().next();
        indexStore.disableAutoCompaction();
        assertThat(indexStore.getLiveSSTables()).hasSize(2);

        String indexTimer = indexRegistryName(KEYSPACE, table, index, "CompactionTime");
        String indexCounter = indexRegistryName(KEYSPACE, table, index, "CompactionTotalTime");
        String baseTimer = tableRegistryName(KEYSPACE, table, "CompactionTime");
        String baseCounter = tableRegistryName(KEYSPACE, table, "CompactionTotalTime");
        Map<String, Long> before = featureReadings();
        runTask(indexStore, ActiveCompactionsTracker.NOOP);
        Map<String, Long> after = featureReadings();

        assertThat(after.get(baseTimer)).as("the count of the base table").isEqualTo(before.get(baseTimer));
        assertThat(after.get(baseCounter)).as("the counter of the base table").isEqualTo(before.get(baseCounter));
        assertThat(after.get(indexTimer) - before.get(indexTimer)).as("the count of the index table").isEqualTo(1);
        assertThat(after.get(NODE_TIMER_REGISTRY_NAME) - before.get(NODE_TIMER_REGISTRY_NAME)).as("the count of the node").isEqualTo(1);
        assertThat(after.get(NODE_COUNTER_REGISTRY_NAME) - before.get(NODE_COUNTER_REGISTRY_NAME))
            .as("the counter of the node").isEqualTo(after.get(indexCounter) - before.get(indexCounter));
    }

    @Test
    public void testRecordStoresWholeMicroseconds() throws Throwable
    {
        String table = table("CREATE TABLE %s (k int PRIMARY KEY, v int)");
        CompactionTimingMetrics metrics = getColumnFamilyStore(KEYSPACE, table).metric.compactionTiming;
        String timer = tableRegistryName(KEYSPACE, table, "CompactionTime");
        String counter = tableRegistryName(KEYSPACE, table, "CompactionTotalTime");

        long counterBefore = counterValue(counter);
        long[] valuesBefore = timerValues(timer);
        metrics.record(12_400_000_999L);
        assertThat(counterValue(counter) - counterBefore).isEqualTo(12_400_000L);
        long[] expected = new long[165];
        expected[bucketOf(12_400_000L)] = 1;
        assertThat(rise(valuesBefore, timerValues(timer))).containsExactly(expected);

        counterBefore = counterValue(counter);
        metrics.record(999L);
        assertThat(counterValue(counter) - counterBefore).isEqualTo(0L);

        int edgeIndex = 100;
        long edgeMicros = OFFSETS[edgeIndex];
        valuesBefore = timerValues(timer);
        metrics.record(TimeUnit.MICROSECONDS.toNanos(edgeMicros) + 999);
        expected = new long[165];
        expected[edgeIndex] = 1;
        assertThat(rise(valuesBefore, timerValues(timer))).as("the last nanosecond cut to the edge").containsExactly(expected);

        valuesBefore = timerValues(timer);
        metrics.record(TimeUnit.MICROSECONDS.toNanos(edgeMicros) + 1000);
        expected = new long[165];
        expected[edgeIndex + 1] = 1;
        assertThat(rise(valuesBefore, timerValues(timer))).as("the first nanosecond after the edge").containsExactly(expected);
    }

    @Test
    public void testTimerReportsMicroseconds() throws Throwable
    {
        String table = table("CREATE TABLE %s (k int PRIMARY KEY, v int)");
        assertThat(attribute(tableMBean(KEYSPACE, table, "CompactionTime"), "DurationUnit")).isEqualTo("microseconds");
        assertThat(attribute(new ObjectName(NODE_TIMER_MBEAN), "DurationUnit")).isEqualTo("microseconds");
    }

    @Test
    public void testTimerHasTheHistogramOf164Buckets() throws Throwable
    {
        String table = table("CREATE TABLE %s (k int PRIMARY KEY, v int)");
        ObjectName timer = tableMBean(KEYSPACE, table, "CompactionTime");
        assertThat(jmxValues(timer)).hasSize(165);
        getColumnFamilyStore(KEYSPACE, table).metric.compactionTiming.record(TimeUnit.DAYS.toNanos(200));
        assertThat((Double) attribute(timer, "Max")).isLessThan((double) Long.MAX_VALUE);
        assertThat(attribute(timer, "Mean")).isInstanceOf(Double.class);
    }

    @Test
    public void testMeasuredTimeOutsideTheRangeIsBroughtIntoRange() throws Throwable
    {
        String table = table("CREATE TABLE %s (k int PRIMARY KEY, v int)");
        CompactionTimingMetrics metrics = getColumnFamilyStore(KEYSPACE, table).metric.compactionTiming;
        ObjectName timerMBean = tableMBean(KEYSPACE, table, "CompactionTime");
        String timer = tableRegistryName(KEYSPACE, table, "CompactionTime");
        String counter = tableRegistryName(KEYSPACE, table, "CompactionTotalTime");

        long[] tableBefore = timerValues(timer);
        long[] nodeBefore = timerValues(NODE_TIMER_REGISTRY_NAME);
        long counterBefore = counterValue(counter);
        long nodeTotalBefore = nodeTotal();
        metrics.record(-1L);
        metrics.record(Long.MIN_VALUE);
        long[] expected = new long[165];
        expected[0] = 2;
        assertThat(rise(tableBefore, timerValues(timer))).as("the table timer below zero").containsExactly(expected);
        assertThat(rise(nodeBefore, timerValues(NODE_TIMER_REGISTRY_NAME))).as("the node timer below zero").containsExactly(expected);
        assertThat((Double) attribute(timerMBean, "Min")).isEqualTo(0d);
        assertThat((Double) attribute(timerMBean, "Max")).isEqualTo(1d);
        assertThat(counterValue(counter)).isEqualTo(counterBefore);
        assertThat(nodeTotal()).isEqualTo(nodeTotalBefore);

        long edgeNanos = TimeUnit.MICROSECONDS.toNanos(HIGHEST_EDGE_MICROS);
        long[] values = { 0L, edgeNanos, edgeNanos + 1000, Long.MAX_VALUE };
        long wholeMicros = 0;
        for (long value : values)
            wholeMicros += value / 1000;
        tableBefore = timerValues(timer);
        nodeBefore = timerValues(NODE_TIMER_REGISTRY_NAME);
        counterBefore = counterValue(counter);
        nodeTotalBefore = nodeTotal();
        for (long value : values)
            metrics.record(value);
        expected = new long[165];
        expected[0] = 1;
        expected[163] = 3;
        assertThat(rise(tableBefore, timerValues(timer))).as("the table timer at the top").containsExactly(expected);
        assertThat(rise(nodeBefore, timerValues(NODE_TIMER_REGISTRY_NAME))).as("the node timer at the top").containsExactly(expected);
        assertThat(counterValue(counter) - counterBefore).isEqualTo(wholeMicros);
        assertThat(nodeTotal() - nodeTotalBefore).isEqualTo(wholeMicros);
        assertThat((Double) attribute(timerMBean, "Max")).isEqualTo((double) HIGHEST_EDGE_MICROS);
        assertThat(attribute(timerMBean, "Mean")).isInstanceOf(Double.class);
    }

    @Test
    public void testNamesLikeAMetricHoldTheirMetrics() throws Throwable
    {
        String[] keyspaces = { "\"CompactionTime\"", "\"CompactionTotalTime\"" };
        String longest = "t" + "x".repeat(221);
        String[][] stores = { { "CompactionTime", "CompactionTime" }, { "CompactionTime", "CompactionTotalTime" },
                              { "CompactionTotalTime", longest }, { "CompactionTotalTime", "Quoted_Capital_Name" } };
        for (String keyspace : keyspaces)
            schemaChange("CREATE KEYSPACE " + keyspace + " WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 1}");
        try
        {
            for (String[] store : stores)
            {
                schemaChange(String.format("CREATE TABLE \"%s\".\"%s\" (k int PRIMARY KEY, v int)", store[0], store[1]));
                getColumnFamilyStore(store[0], store[1]).disableAutoCompaction();
            }
            schemaChange("CREATE INDEX \"CompactionTime\" ON \"CompactionTime\".\"CompactionTime\" (v) " + LEGACY_INDEX);
            getColumnFamilyStore("CompactionTime", "CompactionTime").indexManager.getAllIndexColumnFamilyStores().forEach(ColumnFamilyStore::disableAutoCompaction);
            for (String[] store : stores)
                compactAndCheck(store[0], store[1], null);
            compactAndCheck("CompactionTime", "CompactionTime", "CompactionTime");
        }
        finally
        {
            for (String keyspace : keyspaces)
                schemaChange("DROP KEYSPACE IF EXISTS " + keyspace);
        }
        assertNoMetricLeft("CompactionTime");
        assertNoMetricLeft("CompactionTotalTime");

        schemaChange("CREATE KEYSPACE all WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 1}");
        try
        {
            schemaChange("CREATE TABLE all.t (k int PRIMARY KEY, v int)");
            getColumnFamilyStore("all", "t").disableAutoCompaction();
            compactAndCheck("all", "t", null);
        }
        finally
        {
            schemaChange("DROP KEYSPACE IF EXISTS all");
        }
        assertThat(jmxConnection.queryNames(new ObjectName("org.chronitondb.metrics:keyspace=all,*"), null)).as("MBeans of the keyspace all").isEmpty();
        for (String name : featureNames())
            assertThat(name).as("a registry name under the name of a node metric").doesNotStartWith(NODE_TIMER_REGISTRY_NAME + '.').doesNotStartWith(NODE_COUNTER_REGISTRY_NAME + '.');

        String other = table("CREATE TABLE %s (k int PRIMARY KEY, v int)");
        assertThat(jmxConnection.isRegistered(new ObjectName(NODE_TIMER_MBEAN))).isTrue();
        assertThat(jmxConnection.isRegistered(new ObjectName(NODE_COUNTER_MBEAN))).isTrue();
        assertThat(metric(NODE_TIMER_REGISTRY_NAME)).isNotNull();
        assertThat(metric(NODE_COUNTER_REGISTRY_NAME)).isNotNull();
        long nodeBefore = nodeCount();
        runTask(storeWithTwoSSTables(other), ActiveCompactionsTracker.NOOP);
        assertThat(nodeCount()).as("the count of the node after the keyspace all is dropped").isEqualTo(nodeBefore + 1);
    }

    /** Writes two sstables to the store, or to the index table of the store when an index is given, and compacts them. */
    private void compactAndCheck(String keyspace, String table, String index) throws Throwable
    {
        String quoted = String.format("\"%s\".\"%s\"", keyspace, table);
        for (int i = 0; i < 2; i++)
        {
            executeFormattedQuery(String.format("INSERT INTO %s (k, v) VALUES (%d, %d)", quoted, i, i));
            Util.flush(getColumnFamilyStore(keyspace, table));
        }
        ColumnFamilyStore base = getColumnFamilyStore(keyspace, table);
        ColumnFamilyStore store = index == null ? base : base.indexManager.getAllIndexColumnFamilyStores().iterator().next();
        String timer = index == null ? tableRegistryName(keyspace, table, "CompactionTime") : indexRegistryName(keyspace, table, index, "CompactionTime");
        String counter = index == null ? tableRegistryName(keyspace, table, "CompactionTotalTime") : indexRegistryName(keyspace, table, index, "CompactionTotalTime");
        ObjectName timerMBean = index == null ? tableMBean(keyspace, table, "CompactionTime") : indexMBean(keyspace, table, index, "CompactionTime");
        ObjectName counterMBean = index == null ? tableMBean(keyspace, table, "CompactionTotalTime") : indexMBean(keyspace, table, index, "CompactionTotalTime");
        assertThat(jmxConnection.isRegistered(timerMBean)).as("JMX holds %s", timerMBean).isTrue();
        assertThat(jmxConnection.isRegistered(counterMBean)).as("JMX holds %s", counterMBean).isTrue();
        assertThat(metric(timer)).as("the registry holds %s", timer).isNotNull();
        assertThat(metric(counter)).as("the registry holds %s", counter).isNotNull();

        long before = timerCount(timer);
        long nodeBefore = nodeCount();
        runTask(store, ActiveCompactionsTracker.NOOP);
        assertThat(timerCount(timer)).as("the count of %s", timer).isEqualTo(before + 1);
        assertThat(nodeCount()).as("the count of the node").isEqualTo(nodeBefore + 1);
    }

    /** No metric of the feature for a store of the keyspace stays in the registry or in JMX. */
    private static void assertNoMetricLeft(String keyspace) throws Exception
    {
        for (String name : featureNames())
        {
            // A registry name is the domain, the type and the metric, then the keyspace and the store.
            String store = name.split("\\.", 6)[5];
            assertThat(store).as("the store part of %s, after the keyspace %s is dropped", name, keyspace).doesNotStartWith(keyspace + '.');
        }
        assertThat(jmxConnection.queryNames(new ObjectName(String.format("org.chronitondb.metrics:keyspace=%s,*", keyspace)), null))
            .as("MBeans of the dropped keyspace %s", keyspace).isEmpty();
    }

    @Test
    public void testNoMetricOfTheFeatureInTheDomainOfApacheCassandra() throws Exception
    {
        for (ObjectName name : jmxConnection.queryNames(new ObjectName("org.apache.cassandra.metrics:*"), null))
        {
            assertThat(name.getKeyProperty("type")).as("the type of %s", name).isNotIn("CompactionTiming", "IndexCompactionTiming");
            assertThat(name.getKeyProperty("name")).as("the name of %s", name).isNotIn("CompactionTime", "CompactionTotalTime");
        }
    }

    @Test
    public void testMBeansAreReadOnly() throws Throwable
    {
        String table = table("CREATE TABLE %s (k int PRIMARY KEY, v int)");
        String index = createIndex("CREATE INDEX ON %s (v) " + LEGACY_INDEX);
        List<ObjectName> mbeans = new ArrayList<>();
        mbeans.add(new ObjectName(NODE_TIMER_MBEAN));
        mbeans.add(new ObjectName(NODE_COUNTER_MBEAN));
        for (String metric : new String[]{ "CompactionTime", "CompactionTotalTime" })
        {
            mbeans.add(tableMBean(KEYSPACE, table, metric));
            mbeans.add(indexMBean(KEYSPACE, table, index, metric));
        }
        for (ObjectName mbean : mbeans)
        {
            MBeanInfo info = jmxConnection.getMBeanInfo(mbean);
            for (MBeanAttributeInfo attributeInfo : info.getAttributes())
                assertThat(attributeInfo.isWritable()).as("the attribute %s of %s is writable", attributeInfo.getName(), mbean).isFalse();
            for (MBeanOperationInfo operation : info.getOperations())
                assertThat(operation.getName()).as("an operation of %s", mbean).isIn("values", "objectName");
        }
    }

    @Test
    public void testRecordingAllocatesLessThanOneByteForEachCall() throws Throwable
    {
        String table = table("CREATE TABLE %s (k int PRIMARY KEY, v int)");
        CompactionTimingMetrics metrics = getColumnFamilyStore(KEYSPACE, table).metric.compactionTiming;
        com.sun.management.ThreadMXBean threads = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long thread = Thread.currentThread().getId();
        for (int i = 0; i < 200_000; i++)
            metrics.record(1_000_000L + i);
        long before = threads.getThreadAllocatedBytes(thread);
        for (int i = 0; i < 1_000_000; i++)
            metrics.record(1_000_000L + i);
        long allocated = threads.getThreadAllocatedBytes(thread) - before;
        assertThat(allocated).as("bytes allocated by one million calls").isLessThan(1_000_000L);
    }

    @Test
    public void testConcurrentRecordingLosesNoCount() throws Throwable
    {
        String table = table("CREATE TABLE %s (k int PRIMARY KEY, v int)");
        CompactionTimingMetrics metrics = getColumnFamilyStore(KEYSPACE, table).metric.compactionTiming;
        String timer = tableRegistryName(KEYSPACE, table, "CompactionTime");
        String counter = tableRegistryName(KEYSPACE, table, "CompactionTotalTime");
        int threads = 8;
        int calls = 50_000;
        long nodeCountBefore = nodeCount();
        long nodeTotalBefore = nodeTotal();
        CountDownLatch start = new CountDownLatch(1);
        List<Thread> workers = new ArrayList<>();
        for (int t = 0; t < threads; t++)
        {
            Thread worker = executorFactory().startThread("compaction-timing-recorder-" + t, () -> {
                try
                {
                    start.await();
                }
                catch (InterruptedException e)
                {
                    throw new AssertionError(e);
                }
                for (int i = 0; i < calls; i++)
                    metrics.record(1000L);
            });
            workers.add(worker);
        }
        start.countDown();
        for (Thread worker : workers)
            worker.join();
        long sum = (long) threads * calls;
        assertThat(timerCount(timer)).isEqualTo(sum);
        assertThat(counterValue(counter)).isEqualTo(sum);
        assertThat(nodeCount() - nodeCountBefore).isGreaterThanOrEqualTo(sum);
        assertThat(nodeTotal() - nodeTotalBefore).isGreaterThanOrEqualTo(sum);
    }

    /** For each bucket edge a long of nanoseconds reaches, the last nanosecond cut to the edge and the first after it. */
    public static List<Long> edgeNumbers(TimeUnit unit, long[] offsets)
    {
        List<Long> numbers = new ArrayList<>();
        numbers.add(0L);
        numbers.add(Long.MAX_VALUE);
        long unitNanos = unit.toNanos(1);
        for (long edge : offsets)
        {
            if (edge >= Long.MAX_VALUE / unitNanos)
                break;
            numbers.add(unit.toNanos(edge) + unitNanos - 1);
            numbers.add(unit.toNanos(edge + 1));
        }
        return numbers;
    }

    public static long[] offsetsFor(TimeUnit unit)
    {
        return unit == TimeUnit.NANOSECONDS ? DecayingEstimatedHistogramReservoir.DEFAULT_WITHOUT_ZERO_BUCKET_OFFSETS
                                            : org.apache.cassandra.utils.EstimatedHistogram.newOffsets(DecayingEstimatedHistogramReservoir.LOW_BUCKET_COUNT, false);
    }

    private static int stripes(Reservoir reservoir) throws Exception
    {
        if (reservoir instanceof ScalingReservoir)
        {
            Field delegate = ScalingReservoir.class.getDeclaredField("delegate");
            delegate.setAccessible(true);
            return ((DecayingEstimatedHistogramReservoir) delegate.get(reservoir)).stripeCount();
        }
        return ((DecayingEstimatedHistogramReservoir) reservoir).stripeCount();
    }

    private static Reservoir baseReservoir(TimeUnit unit)
    {
        if (unit == TimeUnit.NANOSECONDS)
            return new DecayingEstimatedHistogramReservoir();
        return new DecayingEstimatedHistogramReservoir(DecayingEstimatedHistogramReservoir.DEFAULT_ZERO_CONSIDERATION,
                                                       DecayingEstimatedHistogramReservoir.LOW_BUCKET_COUNT,
                                                       DecayingEstimatedHistogramReservoir.DEFAULT_STRIPE_COUNT);
    }

    @Test
    public void testCreateReservoirOfApacheCassandraIsUnchanged() throws Exception
    {
        for (TimeUnit unit : TimeUnit.values())
        {
            SnapshottingReservoir reservoir = CassandraMetricsRegistry.createReservoir(unit);
            Reservoir base = baseReservoir(unit);
            assertThat(reservoir).as("the class of the reservoir for %s", unit)
                                 .isExactlyInstanceOf(unit == TimeUnit.NANOSECONDS ? DecayingEstimatedHistogramReservoir.class : ScalingReservoir.class);
            assertThat(reservoir.size()).as("the size for %s", unit).isEqualTo(base.size());
            assertThat(stripes(reservoir)).as("the stripes for %s", unit).isEqualTo(stripes(base));
            for (long nanos : edgeNumbers(unit, offsetsFor(unit)))
            {
                reservoir.update(nanos);
                base.update(unit.convert(nanos, TimeUnit.NANOSECONDS));
            }
            assertThat(reservoir.getSnapshot().getValues()).as("the buckets for %s", unit).containsExactly(base.getSnapshot().getValues());
        }
    }

    @Test
    public void testTimerOfApacheCassandraRegistersAMissingMBeanAgain() throws Exception
    {
        Field reservoirField = SnapshottingTimer.class.getDeclaredField("reservoir");
        reservoirField.setAccessible(true);
        List<MetricName> names = new ArrayList<>();
        try
        {
            for (TimeUnit unit : TimeUnit.values())
            {
                MetricName name = new MetricName("org.chronitondb.metrics.test", "CompactionTimingTest", "Timer" + unit.name());
                names.add(name);
                SnapshottingTimer timer = Metrics.timer(name, unit);
                Reservoir ofTimer = (Reservoir) reservoirField.get(timer);
                SnapshottingReservoir expected = CassandraMetricsRegistry.createReservoir(unit);
                assertThat(ofTimer.getClass()).as("the class of the reservoir for %s", unit).isEqualTo(expected.getClass());
                assertThat(ofTimer.size()).as("the size for %s", unit).isEqualTo(expected.size());
                assertThat(stripes(ofTimer)).as("the stripes for %s", unit).isEqualTo(stripes(expected));
                for (long nanos : edgeNumbers(unit, offsetsFor(unit)))
                {
                    ofTimer.update(nanos);
                    expected.update(nanos);
                }
                assertThat(ofTimer.getSnapshot().getValues()).as("the buckets for %s", unit).containsExactly(expected.getSnapshot().getValues());
            }

            MetricName micros = names.get(TimeUnit.MICROSECONDS.ordinal());
            SnapshottingTimer timer = Metrics.timer(micros, TimeUnit.MICROSECONDS);
            long countBefore = timer.getCount();
            timer.update(5, TimeUnit.MILLISECONDS);
            MBeanWrapper.instance.unregisterMBean(micros.getMBeanName());
            assertThat(jmxConnection.isRegistered(micros.getMBeanName())).as("the MBean is gone").isFalse();
            Metrics.timer(micros, TimeUnit.MICROSECONDS);
            assertThat(jmxConnection.isRegistered(micros.getMBeanName())).as("the MBean is there again").isTrue();
            assertThat(jmxConnection.getAttribute(micros.getMBeanName(), "Count")).isEqualTo(countBefore + 1);
        }
        finally
        {
            for (MetricName name : names)
                Metrics.remove(name);
        }
    }
}

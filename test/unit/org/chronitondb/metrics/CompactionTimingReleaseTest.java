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

import java.util.Set;
import javax.management.InstanceNotFoundException;
import javax.management.ObjectName;

import org.junit.BeforeClass;
import org.junit.Test;

import org.apache.cassandra.Util;
import org.apache.cassandra.config.DatabaseDescriptor;
import org.apache.cassandra.cql3.CQLTester;
import org.apache.cassandra.db.ColumnFamilyStore;

import static org.apache.cassandra.metrics.CassandraMetricsRegistry.Metrics;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.chronitondb.metrics.CompactionTimingMetricsTest.indexMBean;
import static org.chronitondb.metrics.CompactionTimingMetricsTest.featureNames;
import static org.chronitondb.metrics.CompactionTimingMetricsTest.indexRegistryName;
import static org.chronitondb.metrics.CompactionTimingMetricsTest.nodeCount;
import static org.chronitondb.metrics.CompactionTimingMetricsTest.tableMBean;
import static org.chronitondb.metrics.CompactionTimingMetricsTest.tableRegistryName;
import static org.chronitondb.metrics.CompactionTimingMetricsTest.timerCount;

/**
 * The release of the table metrics of the feature with the metrics of Apache Cassandra for the same store, on a node
 * of {@code CQLTester} with its JMX server.
 */
public class CompactionTimingReleaseTest extends CQLTester
{
    private static final String TIMER = "CompactionTime";
    private static final String COUNTER = "CompactionTotalTime";
    private static final String[] METRICS = { TIMER, COUNTER };

    @BeforeClass
    public static void setUpJmx() throws Exception
    {
        DatabaseDescriptor.setMaterializedViewsEnabled(true);
        // The drop of a view writes to the distributed system keyspace, which the node creates when it joins its network.
        requireNetwork();
        startJMXServer();
        createMBeanServerConnection();
        CompactionTimingMetricsTest.stopBackgroundCompaction();
    }

    private static void assertGone(ObjectName mbean)
    {
        assertThatThrownBy(() -> jmxConnection.getAttribute(mbean, "Count")).as("JMX still finds %s", mbean)
                                                                             .isInstanceOf(InstanceNotFoundException.class);
    }

    private static void assertNoTableMetric(String keyspace, String table) throws Exception
    {
        for (String metric : METRICS)
        {
            assertThat(Metrics.getMetrics()).as("the registry").doesNotContainKey(tableRegistryName(keyspace, table, metric));
            assertGone(tableMBean(keyspace, table, metric));
        }
        String part = '.' + keyspace + '.' + table;
        for (String name : featureNames())
            assertThat(name).as("a registry name of the dropped %s.%s", keyspace, table).doesNotContain(part);
    }

    @Test
    public void testDropRemovesTheTableMetrics() throws Throwable
    {
        String table = createTable("CREATE TABLE %s (k int PRIMARY KEY, v int)");
        String index = createIndex("CREATE INDEX ON %s (v) " + CompactionTimingMetricsTest.LEGACY_INDEX);
        String view = createViewAsync("CREATE MATERIALIZED VIEW %s AS SELECT k, v FROM %s WHERE k IS NOT NULL AND v IS NOT NULL PRIMARY KEY (v, k)");
        for (String metric : METRICS)
        {
            assertThat(Metrics.getMetrics()).containsKey(indexRegistryName(KEYSPACE, table, index, metric));
            assertThat(Metrics.getMetrics()).containsKey(tableRegistryName(KEYSPACE, view, metric));
            assertThat(Metrics.getMetrics()).containsKey(tableRegistryName(KEYSPACE, table, metric));
        }

        schemaChange(String.format("DROP INDEX %s.%s", KEYSPACE, index));
        for (String metric : METRICS)
        {
            assertThat(Metrics.getMetrics()).doesNotContainKey(indexRegistryName(KEYSPACE, table, index, metric));
            assertGone(indexMBean(KEYSPACE, table, index, metric));
        }

        schemaChange(String.format("DROP MATERIALIZED VIEW %s.%s", KEYSPACE, view));
        assertNoTableMetric(KEYSPACE, view);

        schemaChange(String.format("DROP TABLE %s.%s", KEYSPACE, table));
        assertNoTableMetric(KEYSPACE, table);

        String keyspace = createKeyspace("CREATE KEYSPACE %s WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 1}");
        String inKeyspace = createTable(keyspace, "CREATE TABLE %s (k int PRIMARY KEY, v int)");
        assertThat(Metrics.getMetrics()).containsKey(tableRegistryName(keyspace, inKeyspace, TIMER));
        schemaChange("DROP KEYSPACE " + keyspace);
        assertNoTableMetric(keyspace, inKeyspace);
    }

    @Test
    public void testCompactionThatEndsAfterTheDropRegistersNothing() throws Throwable
    {
        String table = createTable("CREATE TABLE %s (k int PRIMARY KEY, v int)");
        ColumnFamilyStore store = getColumnFamilyStore(KEYSPACE, table);
        schemaChange(String.format("DROP TABLE %s.%s", KEYSPACE, table));
        assertNoTableMetric(KEYSPACE, table);

        long nodeBefore = nodeCount();
        store.metric.compactionTiming.record(1_000_000L);
        assertNoTableMetric(KEYSPACE, table);
        assertThat(nodeCount()).as("the count of the node").isEqualTo(nodeBefore + 1);
    }

    @Test
    public void testTableCreatedAgainStartsAtZero() throws Throwable
    {
        String table = createTable("CREATE TABLE %s (k int PRIMARY KEY, v int)");
        getColumnFamilyStore(KEYSPACE, table).metric.compactionTiming.record(1_000_000L);
        assertThat(timerCount(tableRegistryName(KEYSPACE, table, TIMER))).isEqualTo(1);
        schemaChange(String.format("DROP TABLE %s.%s", KEYSPACE, table));

        schemaChange(String.format("CREATE TABLE %s.%s (k int PRIMARY KEY, v int)", KEYSPACE, table));
        assertThat(timerCount(tableRegistryName(KEYSPACE, table, TIMER))).as("the count of the table created again").isZero();
        assertThat(jmxConnection.getAttribute(tableMBean(KEYSPACE, table, COUNTER), "Count")).isEqualTo(0L);
    }

    @Test
    public void testManyTablesCreatedAndDroppedLeaveNothing() throws Throwable
    {
        Set<String> before = featureNames();
        for (int i = 0; i < 200; i++)
        {
            String table = createTable("CREATE TABLE %s (k int PRIMARY KEY, v int)");
            schemaChange(String.format("DROP TABLE %s.%s", KEYSPACE, table));
        }
        assertThat(featureNames()).as("the names of the feature in the registry").hasSizeLessThanOrEqualTo(before.size());
    }

    @Test
    public void testSecondStoreOfOneTableSharesItsMetrics() throws Throwable
    {
        String table = createTable("CREATE TABLE %s (k int PRIMARY KEY, v int)");
        ColumnFamilyStore first = getColumnFamilyStore(KEYSPACE, table);
        ColumnFamilyStore second = new ColumnFamilyStore(first.keyspace, first.getTableName(), Util.newSeqGen(), first.metadata,
                                                         first.getDirectories(), false, false, true);
        ObjectName timer = tableMBean(KEYSPACE, table, TIMER);
        long before = (Long) jmxConnection.getAttribute(timer, "Count");
        second.metric.compactionTiming.record(1_000_000L);
        assertThat(jmxConnection.getAttribute(timer, "Count")).as("the count of the table after a recording on the second store").isEqualTo(before + 1);
        assertThat(jmxConnection.getAttribute(tableMBean(KEYSPACE, table, COUNTER), "Count")).isEqualTo(1000L);

        second.metric.release();
        assertNoTableMetric(KEYSPACE, table);
        long nodeBefore = nodeCount();
        first.metric.compactionTiming.record(1_000_000L);
        assertNoTableMetric(KEYSPACE, table);
        assertThat(nodeCount()).as("the count of the node").isEqualTo(nodeBefore + 1);
    }

    @Test
    public void testReleaseCompletesWhenTheNamesAreGone() throws Throwable
    {
        String table = createTable("CREATE TABLE %s (k int PRIMARY KEY, v int)");
        for (String metric : METRICS)
        {
            Metrics.remove(tableRegistryName(KEYSPACE, table, metric));
            assertThat(jmxConnection.isRegistered(tableMBean(KEYSPACE, table, metric))).as("the MBean stays when its name goes").isTrue();
        }
        schemaChange(String.format("DROP TABLE %s.%s", KEYSPACE, table));
        assertNoTableMetric(KEYSPACE, table);
    }
}

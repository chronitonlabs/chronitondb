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
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.management.MemoryUsage;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import com.datastax.driver.core.ColumnMetadata;
import com.datastax.driver.core.DataType;
import com.datastax.driver.core.KeyspaceMetadata;
import com.datastax.driver.core.PreparedStatement;
import com.datastax.driver.core.Row;
import com.datastax.driver.core.Session;
import com.datastax.driver.core.SimpleStatement;
import com.datastax.driver.core.TableMetadata;
import com.datastax.driver.core.exceptions.InvalidQueryException;
import com.datastax.driver.core.exceptions.SyntaxError;
import com.datastax.driver.core.exceptions.UnauthorizedException;
import org.apache.cassandra.concurrent.ExecutorPlus;
import org.apache.cassandra.distributed.Cluster;
import org.apache.cassandra.distributed.api.IInvokableInstance;
import org.apache.cassandra.distributed.test.TestBaseImpl;
import org.apache.cassandra.distributed.util.SingleHostLoadBalancingPolicy;
import org.chronitondb.virtual.DataDirectoriesTable;
import org.chronitondb.virtual.JvmGarbageCollectorsTable;
import org.chronitondb.virtual.JvmGcPausesTable;
import org.chronitondb.virtual.JvmMemoryPoolsTable;
import org.chronitondb.virtual.JvmMemoryPoolsTableTest;

import static org.apache.cassandra.concurrent.ExecutorFactory.Global.executorFactory;
import static org.apache.cassandra.distributed.api.Feature.GOSSIP;
import static org.apache.cassandra.distributed.api.Feature.NATIVE_PROTOCOL;
import static org.apache.cassandra.distributed.api.Feature.NETWORK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;

/**
 * Both views on a cluster of three nodes, read through the native protocol with the Java driver, each statement
 * sent to one chosen node, against the real beans of the JVM. The nodes of an in-JVM cluster share one JVM, so each
 * node's rows are checked against the beans as that node reads them.
 */
public class JvmViewsDriverTest extends TestBaseImpl
{
    public static final String POOLS = "system_views." + JvmMemoryPoolsTable.TABLE_NAME;
    public static final String COLLECTORS = "system_views." + JvmGarbageCollectorsTable.TABLE_NAME;
    private static final int NODES = 3;
    /** The character that ends a CQL statement in the text that DESCRIBE prints. */
    private static final char CQL_TERMINATOR = ';';
    private static Cluster cluster;

    @BeforeClass
    public static void startCluster() throws IOException
    {
        cluster = Cluster.build(NODES).withConfig(config -> config.with(GOSSIP, NETWORK, NATIVE_PROTOCOL)).start();
    }

    @AfterClass
    public static void closeCluster()
    {
        if (cluster != null)
            cluster.close();
    }

    @Test
    public void testEachNodeShowsThePoolsOfItsJvm()
    {
        for (IInvokableInstance node : cluster)
            withSession(node, session -> assertPoolsOfTheJvm(node, session));
    }

    @Test
    public void testEachNodeShowsTheCollectorsOfItsJvm()
    {
        for (IInvokableInstance node : cluster)
            withSession(node, session -> assertCollectorsOfTheJvm(node, session));
    }

    @Test
    public void testPagedAndPreparedReadsGiveEveryRowOnce()
    {
        for (IInvokableInstance node : cluster)
        {
            withSession(node, session -> {
                for (String view : new String[]{ POOLS, COLLECTORS })
                {
                    Set<String> expected = namesOfTheJvm(node, view);

                    SimpleStatement paged = new SimpleStatement("SELECT name FROM " + view);
                    paged.setFetchSize(1);
                    List<String> names = new ArrayList<>();
                    for (Row row : session.execute(paged))
                        names.add(row.getString("name"));
                    assertThat(names).as("a read of %s in pages of one row", view).containsExactlyInAnyOrderElementsOf(expected);

                    PreparedStatement byName = session.prepare("SELECT name FROM " + view + " WHERE name = ?");
                    for (String name : expected)
                        assertThat(session.execute(byName.bind(name)).all()).extracting(row -> row.getString("name")).containsExactly(name);
                    assertThat(session.execute(byName.bind("No Such Name")).all()).isEmpty();

                    PreparedStatement inNames = session.prepare("SELECT name FROM " + view + " WHERE name IN ?");
                    assertThat(session.execute(inNames.bind(new ArrayList<>(expected))).all())
                        .extracting(row -> row.getString("name"))
                        .containsExactlyInAnyOrderElementsOf(expected);
                }
            });
        }
    }

    @Test
    public void testEveryRefusalAClientSees()
    {
        withSession(cluster.get(1), session -> {
            assertRefused(session, "INSERT INTO " + POOLS + " (name, type) VALUES ('x', 'HEAP')", "Modification is not supported by table " + POOLS);
            assertRefused(session, "UPDATE " + POOLS + " SET type = 'HEAP' WHERE name = 'x'", "Modification is not supported by table " + POOLS);
            assertRefused(session, "DELETE FROM " + POOLS + " WHERE name = 'x'", "Modification is not supported by table " + POOLS);
            assertRefused(session, "TRUNCATE " + POOLS, "Truncation is not supported by table " + POOLS);
            assertRefused(session, "INSERT INTO " + COLLECTORS + " (name, collection_count) VALUES ('x', 1)", "Modification is not supported by table " + COLLECTORS);
            assertRefused(session, "UPDATE " + COLLECTORS + " SET collection_count = 1 WHERE name = 'x'", "Modification is not supported by table " + COLLECTORS);
            assertRefused(session, "DELETE FROM " + COLLECTORS + " WHERE name = 'x'", "Modification is not supported by table " + COLLECTORS);
            assertRefused(session, "TRUNCATE " + COLLECTORS, "Truncation is not supported by table " + COLLECTORS);

            assertRefused(session, "SELECT no_such_column FROM " + POOLS, "Undefined column name no_such_column");
            assertRefused(session, "SELECT no_such_column FROM " + COLLECTORS, "Undefined column name no_such_column");
            assertRefused(session, "SELECT * FROM system_views.jvm_memory_pool", "table jvm_memory_pool does not exist");
            assertRefused(session, "SELECT * FROM system_views.jvm_garbage_collector", "table jvm_garbage_collector does not exist");
            for (String schemaChange : new String[]{ "CREATE INDEX ON " + POOLS + " (type)",
                                                     "ALTER TABLE " + POOLS + " ADD extra int",
                                                     "DROP TABLE " + POOLS,
                                                     "CREATE INDEX ON " + COLLECTORS + " (collection_count)",
                                                     "ALTER TABLE " + COLLECTORS + " ADD extra int",
                                                     "DROP TABLE " + COLLECTORS })
            {
                assertThatThrownBy(() -> session.execute(schemaChange)).as(schemaChange)
                                                                       .isInstanceOf(UnauthorizedException.class)
                                                                       .hasMessage("system_views keyspace is not user-modifiable.");
            }
            assertThatThrownBy(() -> session.execute("SELECT * FROM " + POOLS + " WHERE"))
                .isInstanceOf(SyntaxError.class);

            // After every refusal both views still answer.
            assertThat(session.execute("SELECT * FROM " + POOLS).all()).isNotEmpty();
            assertThat(session.execute("SELECT * FROM " + COLLECTORS).all()).isNotEmpty();
        });
    }

    @Test
    public void testFilteringReadsGiveTheMatchingRows()
    {
        withSession(cluster.get(2), session -> {
            Set<String> heapPools = cluster.get(2).callOnInstance(() -> {
                Set<String> names = new HashSet<>();
                for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans())
                {
                    if (pool.getType() == MemoryType.HEAP)
                        names.add(pool.getName());
                }
                return names;
            });
            Set<String> collectors = namesOfTheJvm(cluster.get(2), COLLECTORS);
            // A virtual table filters with or without ALLOW FILTERING, as Apache Cassandra has it.
            for (String allow : new String[]{ "", " ALLOW FILTERING" })
            {
                Set<String> heap = new HashSet<>();
                for (Row row : session.execute("SELECT name FROM " + POOLS + " WHERE type = 'HEAP'" + allow))
                    heap.add(row.getString("name"));
                assertThat(heap).as("pools of type HEAP").isNotEmpty().containsExactlyInAnyOrderElementsOf(heapPools);
                assertThat(session.execute("SELECT name FROM " + POOLS + " WHERE type = 'NO_SUCH_TYPE'" + allow).all()).isEmpty();

                Set<String> counted = new HashSet<>();
                for (Row row : session.execute("SELECT name FROM " + COLLECTORS + " WHERE collection_count >= -1" + allow))
                    counted.add(row.getString("name"));
                assertThat(counted).as("every collector").containsExactlyInAnyOrderElementsOf(collectors);
                assertThat(session.execute("SELECT name FROM " + COLLECTORS + " WHERE collection_count < -1" + allow).all()).isEmpty();
            }
        });
    }

    @Test
    public void testDriverMetadataDescribeAndTheSchemaTablesShowBothViews()
    {
        withSession(cluster.get(1), session -> {
            KeyspaceMetadata keyspace = session.getCluster().getMetadata().getKeyspace("system_views");
            assertThat(keyspace.isVirtual()).isTrue();
            assertColumns(keyspace.getTable(JvmMemoryPoolsTable.TABLE_NAME), "name",
                          column("name", DataType.text()), column("type", DataType.text()), column("used_bytes", DataType.bigint()),
                          column("committed_bytes", DataType.bigint()), column("max_bytes", DataType.bigint()));
            assertColumns(keyspace.getTable(JvmGarbageCollectorsTable.TABLE_NAME), "name",
                          column("name", DataType.text()), column("collection_count", DataType.bigint()),
                          column("collection_time_millis", DataType.bigint()));
            assertThat(session.getCluster().getMetadata().checkSchemaAgreement()).isTrue();
        });

        for (IInvokableInstance node : cluster)
        {
            withSession(node, session -> {
                assertThat(describe(session, "DESCRIBE TABLE " + POOLS))
                    .isEqualTo("/*\n" +
                               "Warning: Table system_views.jvm_memory_pools is a virtual table and cannot be recreated with CQL.\n" +
                               "Structure, for reference:\n" +
                               "VIRTUAL TABLE system_views.jvm_memory_pools (\n" +
                               "    name text PRIMARY KEY,\n" +
                               "    committed_bytes bigint,\n" +
                               "    max_bytes bigint,\n" +
                               "    type text,\n" +
                               "    used_bytes bigint\n" +
                               ") WITH comment = ''" + CQL_TERMINATOR + "\n" +
                               "*/");
                assertThat(describe(session, "DESCRIBE TABLE " + COLLECTORS))
                    .isEqualTo("/*\n" +
                               "Warning: Table system_views.jvm_garbage_collectors is a virtual table and cannot be recreated with CQL.\n" +
                               "Structure, for reference:\n" +
                               "VIRTUAL TABLE system_views.jvm_garbage_collectors (\n" +
                               "    name text PRIMARY KEY,\n" +
                               "    collection_count bigint,\n" +
                               "    collection_time_millis bigint\n" +
                               ") WITH comment = ''" + CQL_TERMINATOR + "\n" +
                               "*/");

                String keyspaceText = describe(session, "DESCRIBE KEYSPACE system_views");
                assertThat(keyspaceText).contains("VIRTUAL TABLE system_views.jvm_memory_pools (")
                                        .contains("VIRTUAL TABLE system_views.jvm_garbage_collectors (");
                Set<String> described = new HashSet<>();
                for (Row row : session.execute("DESCRIBE TABLES"))
                {
                    if ("system_views".equals(row.getString("keyspace_name")))
                        described.add(row.getString("name"));
                }
                assertThat(described).containsExactlyInAnyOrderElementsOf(expectedSystemViews());

                Map<String, String> columns = new HashMap<>();
                for (Row row : session.execute("SELECT table_name, column_name, kind, type FROM system_virtual_schema.columns WHERE keyspace_name = 'system_views'"))
                {
                    String table = row.getString("table_name");
                    if (table.equals(JvmMemoryPoolsTable.TABLE_NAME) || table.equals(JvmGarbageCollectorsTable.TABLE_NAME))
                        columns.put(table + '.' + row.getString("column_name"), row.getString("kind") + ' ' + row.getString("type"));
                }
                assertThat(columns).containsOnly(entry("jvm_memory_pools.name", "partition_key text"),
                                                 entry("jvm_memory_pools.type", "regular text"),
                                                 entry("jvm_memory_pools.used_bytes", "regular bigint"),
                                                 entry("jvm_memory_pools.committed_bytes", "regular bigint"),
                                                 entry("jvm_memory_pools.max_bytes", "regular bigint"),
                                                 entry("jvm_garbage_collectors.name", "partition_key text"),
                                                 entry("jvm_garbage_collectors.collection_count", "regular bigint"),
                                                 entry("jvm_garbage_collectors.collection_time_millis", "regular bigint"));
            });
        }

        // The views are local to each node and outside the schema that nodes agree on.
        Set<Object> versions = new HashSet<>();
        for (IInvokableInstance node : cluster)
            versions.add(node.schemaVersion());
        assertThat(versions).hasSize(1);
    }

    @Test
    public void testEveryOtherTableOfSystemViewsIsListedAndAnswers()
    {
        for (IInvokableInstance node : cluster)
        {
            withSession(node, session -> {
                Set<String> listed = new HashSet<>();
                for (Row row : session.execute("SELECT table_name FROM system_virtual_schema.tables WHERE keyspace_name = 'system_views'"))
                    listed.add(row.getString("table_name"));
                assertThat(listed).containsExactlyInAnyOrderElementsOf(expectedSystemViews());

                for (String table : JvmMemoryPoolsTableTest.STOCK_SYSTEM_VIEWS)
                    session.execute("SELECT * FROM system_views." + table + " LIMIT 1");
            });
        }
    }

    @Test
    public void testConcurrentClientsEachReadEveryRow() throws Exception
    {
        int clients = 8;
        int readsEach = 25;
        Set<String> pools = namesOfTheJvm(cluster.get(1), POOLS);
        Set<String> collectors = namesOfTheJvm(cluster.get(1), COLLECTORS);
        try (com.datastax.driver.core.Cluster client = com.datastax.driver.core.Cluster.builder()
                                                                                       .addContactPoint(cluster.get(1).broadcastAddress().getAddress().getHostAddress())
                                                                                       .build();
             Session session = client.connect())
        {
            ExecutorPlus executor = executorFactory().pooled("JvmViewsClients", clients);
            try
            {
                List<Future<?>> done = new ArrayList<>();
                for (int c = 0; c < clients; c++)
                {
                    done.add(executor.submit(() -> {
                        for (int read = 0; read < readsEach; read++)
                        {
                            Set<String> poolNames = new HashSet<>();
                            for (Row row : session.execute("SELECT name, type FROM " + POOLS))
                                assertThat(poolNames.add(row.getString("name"))).isTrue();
                            assertThat(poolNames).isEqualTo(pools);
                            Set<String> collectorNames = new HashSet<>();
                            for (Row row : session.execute("SELECT name, collection_count FROM " + COLLECTORS))
                                assertThat(collectorNames.add(row.getString("name"))).isTrue();
                            assertThat(collectorNames).isEqualTo(collectors);
                        }
                        return null;
                    }));
                }
                for (Future<?> future : done)
                    future.get(5, TimeUnit.MINUTES);
            }
            finally
            {
                executor.shutdownNow();
                assertThat(executor.awaitTermination(1, TimeUnit.MINUTES)).isTrue();
            }
        }
    }

    /** The tables of system_views a node of the line holds: the stock tables and the two views. */
    public static Set<String> expectedSystemViews()
    {
        Set<String> expected = new HashSet<>(JvmMemoryPoolsTableTest.STOCK_SYSTEM_VIEWS);
        expected.add(JvmMemoryPoolsTable.TABLE_NAME);
        expected.add(JvmGarbageCollectorsTable.TABLE_NAME);
        expected.add(DataDirectoriesTable.TABLE_NAME);
        expected.add(JvmGcPausesTable.TABLE_NAME);
        return expected;
    }

    /** Runs {@code body} with a session whose every statement goes to {@code node}. */
    public static void withSession(IInvokableInstance node, Consumer<Session> body)
    {
        withSession(node, null, null, body);
    }

    /** Runs {@code body} with a session of the role {@code user}, or of no role when it is null, on {@code node}. */
    public static void withSession(IInvokableInstance node, String user, String password, Consumer<Session> body)
    {
        InetAddress address = node.broadcastAddress().getAddress();
        com.datastax.driver.core.Cluster.Builder builder = com.datastax.driver.core.Cluster.builder()
                                                                                           .addContactPoints(address)
                                                                                           .withLoadBalancingPolicy(new SingleHostLoadBalancingPolicy(address));
        if (user != null)
            builder.withCredentials(user, password);
        try (com.datastax.driver.core.Cluster client = builder.build();
             Session session = client.connect())
        {
            body.accept(session);
        }
    }

    /** The names of the pools or the collectors that the JVM lists, as the node reads them. */
    private static Set<String> namesOfTheJvm(IInvokableInstance node, String view)
    {
        boolean pools = view.equals(POOLS);
        return node.callOnInstance(() -> {
            Set<String> names = new HashSet<>();
            if (pools)
            {
                for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans())
                    names.add(pool.getName());
            }
            else
            {
                for (GarbageCollectorMXBean collector : ManagementFactory.getGarbageCollectorMXBeans())
                    names.add(collector.getName());
            }
            return names;
        });
    }

    /**
     * Every row of the pools view matches a pool of the JVM: its type, and its sizes where the pool has a usage. A
     * maximum stays as it was set at startup, and used lies between 0 and committed.
     */
    public static void assertPoolsOfTheJvm(IInvokableInstance node, Session session)
    {
        Map<String, Object[]> pools = node.callOnInstance(() -> {
            Map<String, Object[]> read = new HashMap<>();
            for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans())
            {
                MemoryUsage usage = pool.getUsage();
                read.put(pool.getName(), new Object[]{ pool.getType() == MemoryType.HEAP ? "HEAP" : "NON_HEAP",
                                                       usage == null ? null : usage.getMax() });
            }
            return read;
        });
        List<String> names = new ArrayList<>();
        for (Row row : session.execute("SELECT * FROM " + POOLS))
        {
            String name = row.getString("name");
            names.add(name);
            assertThat(pools).as("the pools of the JVM").containsKey(name);
            assertThat(row.getString("type")).as("type of %s", name).isEqualTo(pools.get(name)[0]);
            if (pools.get(name)[1] == null)
            {
                assertThat(row.isNull("used_bytes") && row.isNull("committed_bytes") && row.isNull("max_bytes")).as("sizes of %s", name).isTrue();
            }
            else
            {
                assertThat(row.getLong("max_bytes")).as("max_bytes of %s", name).isEqualTo(pools.get(name)[1]);
                assertThat(row.getLong("used_bytes")).as("used_bytes of %s", name).isBetween(0L, row.getLong("committed_bytes"));
            }
        }
        assertThat(names).containsExactlyInAnyOrderElementsOf(pools.keySet());
        assertThat(pools.values()).extracting(value -> value[0]).contains("HEAP", "NON_HEAP");
    }

    /**
     * Every row of the collectors view matches a collector of the JVM. The count and the time of a collector only
     * grow, so a row read between two readings of the bean lies between them, and -1 shows at both readings.
     */
    public static void assertCollectorsOfTheJvm(IInvokableInstance node, Session session)
    {
        Map<String, long[]> before = readCollectors(node);
        List<Row> rows = session.execute("SELECT * FROM " + COLLECTORS).all();
        Map<String, long[]> after = readCollectors(node);
        List<String> names = new ArrayList<>();
        for (Row row : rows)
        {
            String name = row.getString("name");
            names.add(name);
            assertThat(before).as("the collectors of the JVM").containsKey(name);
            assertThat(row.getLong("collection_count")).as("collection_count of %s", name).isBetween(before.get(name)[0], after.get(name)[0]);
            assertThat(row.getLong("collection_time_millis")).as("collection_time_millis of %s", name).isBetween(before.get(name)[1], after.get(name)[1]);
        }
        assertThat(names).isNotEmpty().containsExactlyInAnyOrderElementsOf(before.keySet());
    }

    private static Map<String, long[]> readCollectors(IInvokableInstance node)
    {
        return node.callOnInstance(() -> {
            Map<String, long[]> read = new HashMap<>();
            for (GarbageCollectorMXBean collector : ManagementFactory.getGarbageCollectorMXBeans())
                read.put(collector.getName(), new long[]{ collector.getCollectionCount(), collector.getCollectionTime() });
            return read;
        });
    }

    private static void assertRefused(Session session, String statement, String message)
    {
        assertThatThrownBy(() -> session.execute(statement)).as(statement)
                                                            .isInstanceOf(InvalidQueryException.class)
                                                            .hasMessageContaining(message);
    }

    private static String describe(Session session, String statement)
    {
        StringBuilder text = new StringBuilder();
        for (Row row : session.execute(statement))
            text.append(row.getString("create_statement")).append('\n');
        return text.toString().trim();
    }

    private static String[] column(String name, DataType type)
    {
        return new String[]{ name, type.toString() };
    }

    private static void assertColumns(TableMetadata table, String partitionKey, String[]... columns)
    {
        assertThat(table).as("the driver's metadata of the view").isNotNull();
        assertThat(table.getPartitionKey()).extracting(ColumnMetadata::getName).containsExactly(partitionKey);
        assertThat(table.getClusteringColumns()).isEmpty();
        Map<String, String> found = new HashMap<>();
        for (ColumnMetadata column : table.getColumns())
            found.put(column.getName(), column.getType().toString());
        Map<String, String> expected = new HashMap<>();
        for (String[] column : columns)
            expected.put(column[0], column[1]);
        assertThat(found).isEqualTo(expected);
    }
}

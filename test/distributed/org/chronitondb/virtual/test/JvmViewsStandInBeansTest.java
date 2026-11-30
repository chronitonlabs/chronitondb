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
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.management.MemoryUsage;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

import com.google.common.collect.ImmutableList;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import com.datastax.driver.core.PreparedStatement;
import com.datastax.driver.core.Row;
import com.datastax.driver.core.Session;
import com.datastax.driver.core.SimpleStatement;
import com.datastax.driver.core.exceptions.NoHostAvailableException;
import org.apache.cassandra.db.virtual.SystemViewsKeyspace;
import org.apache.cassandra.db.virtual.VirtualKeyspace;
import org.apache.cassandra.db.virtual.VirtualKeyspaceRegistry;
import org.apache.cassandra.db.virtual.VirtualTable;
import org.apache.cassandra.distributed.Cluster;
import org.apache.cassandra.distributed.api.IInvokableInstance;
import org.apache.cassandra.distributed.test.TestBaseImpl;
import org.chronitondb.virtual.JvmGarbageCollectorsTable;
import org.chronitondb.virtual.JvmMemoryPoolsTable;

import static org.apache.cassandra.distributed.api.Feature.GOSSIP;
import static org.apache.cassandra.distributed.api.Feature.NATIVE_PROTOCOL;
import static org.apache.cassandra.distributed.api.Feature.NETWORK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.chronitondb.virtual.JvmGarbageCollectorsRowsTest.TestCollectors.collector;
import static org.chronitondb.virtual.JvmMemoryPoolsTableTest.TestPools.pool;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.COLLECTORS;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.POOLS;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.assertCollectorsOfTheJvm;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.assertPoolsOfTheJvm;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.expectedSystemViews;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.withSession;

/**
 * Both views on a cluster of two nodes, read through the native protocol with the Java driver, where node 1 builds
 * them on beans of the test's own. The real JVM cannot give a pool with no usage, an undefined count, no pools at
 * all, thousands of pools, two pools of one name, a bean that throws, exact values or the names a test chooses, so
 * each test gives them to the views of node 1 and reads them as a client does. Node 2 keeps the real beans and shows that what node 1 meets stays on
 * node 1. These tests add to the tests on the real beans in the other classes of this package.
 */
public class JvmViewsStandInBeansTest extends TestBaseImpl
{
    /** The number of rows of each view in the test of a large view, many times any page size the test uses. */
    private static final int MANY = 2000;
    /**
     * Names that are hard to write in a CQL statement: single quotes as in the code cache pools of HotSpot, a double
     * quote, a backslash, a tab, two spaces and letters outside ASCII.
     */
    private static final List<String> QUOTED_NAMES = ImmutableList.of("CodeHeap 'non-nmethods'", "It's", "Say \"hi\"",
                                                                      "Back\\slash", "Tab\tin name", "Two  spaces",
                                                                      "M\u00e9moire \u00e9t\u00e9");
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

    /** Gives node 1 its views on the real beans back, so no test depends on the one before it. */
    @After
    public void restoreTheRealViews()
    {
        cluster.get(1).runOnInstance(() -> VirtualKeyspaceRegistry.instance.register(SystemViewsKeyspace.instance));
        withSession(cluster.get(1), session -> {
            assertPoolsOfTheJvm(cluster.get(1), session);
            assertCollectorsOfTheJvm(cluster.get(1), session);
        });
    }

    @Test
    public void testMissingAndUndefinedValuesReachTheClientAsTheBeansGiveThem()
    {
        cluster.get(1).runOnInstance(JvmViewsStandInBeansTest::useMissingAndUndefinedValues);

        withSession(cluster.get(1), session -> {
            Row noUsage = session.execute("SELECT * FROM " + POOLS + " WHERE name = 'No Usage'").one();
            assertThat(noUsage).as("the row of a pool with no usage").isNotNull();
            assertThat(noUsage.getString("type")).isEqualTo("NON_HEAP");
            assertThat(noUsage.isNull("used_bytes")).as("used_bytes of a pool with no usage").isTrue();
            assertThat(noUsage.isNull("committed_bytes")).as("committed_bytes of a pool with no usage").isTrue();
            assertThat(noUsage.isNull("max_bytes")).as("max_bytes of a pool with no usage").isTrue();

            Row noMaximum = session.execute("SELECT * FROM " + POOLS + " WHERE name = 'No Maximum'").one();
            assertThat(noMaximum.getString("type")).isEqualTo("HEAP");
            assertThat(noMaximum.getLong("used_bytes")).isEqualTo(5L);
            assertThat(noMaximum.getLong("committed_bytes")).isEqualTo(7L);
            assertThat(noMaximum.getLong("max_bytes")).as("a maximum the JVM leaves undefined").isEqualTo(-1L);

            // Used, committed and maximum differ, so each column shows the value of its own field of the usage.
            Row sizes = session.execute("SELECT * FROM " + POOLS + " WHERE name = 'Distinct Sizes'").one();
            assertThat(sizes.getLong("used_bytes")).as("used_bytes of a pool").isEqualTo(2L);
            assertThat(sizes.getLong("committed_bytes")).as("committed_bytes of a pool").isEqualTo(3L);
            assertThat(sizes.getLong("max_bytes")).as("max_bytes of a pool").isEqualTo(4L);

            Row undefined = session.execute("SELECT * FROM " + COLLECTORS + " WHERE name = 'Undefined'").one();
            assertThat(undefined.getLong("collection_count")).as("a count the JVM leaves undefined").isEqualTo(-1L);
            assertThat(undefined.getLong("collection_time_millis")).as("a time the JVM leaves undefined").isEqualTo(-1L);

            Row largest = session.execute("SELECT * FROM " + COLLECTORS + " WHERE name = 'Largest'").one();
            assertThat(largest.getLong("collection_count")).isEqualTo(Long.MAX_VALUE);
            assertThat(largest.getLong("collection_time_millis")).isEqualTo(Long.MAX_VALUE);

            // Count and time differ, so each column shows the value of its own method of the bean.
            Row distinct = session.execute("SELECT * FROM " + COLLECTORS + " WHERE name = 'Distinct Values'").one();
            assertThat(distinct.getLong("collection_count")).as("collection_count of a collector").isEqualTo(11L);
            assertThat(distinct.getLong("collection_time_millis")).as("collection_time_millis of a collector").isEqualTo(13L);

            // A filter on a column that is null for one pool leaves that pool out.
            assertThat(names(session, "SELECT name FROM " + POOLS + " WHERE max_bytes = -1")).containsExactly("No Maximum");
            assertThat(names(session, "SELECT name FROM " + POOLS + " WHERE type = 'NON_HEAP'")).containsExactly("No Usage");
            assertThat(names(session, "SELECT name FROM " + POOLS + " WHERE committed_bytes = 3")).containsExactly("Distinct Sizes");
        });
        assertTheRealViewsOnNodeTwo();
    }

    @Test
    public void testViewsWithNoRowsAnswerEveryReadWithNoRows()
    {
        cluster.get(1).runOnInstance(() -> useBeans(ImmutableList::of, ImmutableList::of));

        withSession(cluster.get(1), session -> {
            for (String view : new String[]{ POOLS, COLLECTORS })
            {
                assertThat(session.execute("SELECT * FROM " + view).all()).as("a read of %s", view).isEmpty();
                SimpleStatement paged = new SimpleStatement("SELECT * FROM " + view);
                paged.setFetchSize(1);
                assertThat(session.execute(paged).all()).as("a paged read of %s", view).isEmpty();
                assertThat(session.execute("SELECT * FROM " + view + " WHERE name = 'Any'").all()).isEmpty();
                assertThat(session.execute("SELECT * FROM " + view + " WHERE name IN ('Any', 'Other')").all()).isEmpty();
                assertThat(session.execute("SELECT COUNT(*) FROM " + view).one().getLong(0)).isEqualTo(0L);
            }
            // The tables of system_views stay listed while a view has no rows.
            assertThat(names(session, "SELECT table_name FROM system_virtual_schema.tables WHERE keyspace_name = 'system_views'"))
                .containsExactlyInAnyOrderElementsOf(expectedSystemViews());
        });
        assertTheRealViewsOnNodeTwo();
    }

    @Test
    public void testLargeViewsGiveEveryRowOnceInEveryPageSizeAndLimit()
    {
        cluster.get(1).runOnInstance(() -> useBeans(JvmViewsStandInBeansTest::manyPools, JvmViewsStandInBeansTest::manyCollectors));

        withSession(cluster.get(1), session -> {
            for (String view : new String[]{ POOLS, COLLECTORS })
            {
                Set<String> expected = new HashSet<>();
                for (int i = 0; i < MANY; i++)
                    expected.add(nameOf(i));

                for (int fetchSize : new int[]{ 1, 7, MANY - 1, MANY, MANY + 1 })
                {
                    SimpleStatement paged = new SimpleStatement("SELECT name FROM " + view);
                    paged.setFetchSize(fetchSize);
                    List<String> names = new ArrayList<>();
                    for (Row row : session.execute(paged))
                        names.add(row.getString("name"));
                    assertThat(names).as("a read of %s in pages of %s rows", view, fetchSize)
                                     .hasSize(MANY)
                                     .containsExactlyInAnyOrderElementsOf(expected);
                }

                for (int limit : new int[]{ 1, 10, MANY, MANY + 1 })
                {
                    SimpleStatement limited = new SimpleStatement("SELECT name FROM " + view + " LIMIT " + limit);
                    limited.setFetchSize(3);
                    List<String> names = new ArrayList<>();
                    for (Row row : session.execute(limited))
                        names.add(row.getString("name"));
                    assertThat(names).as("a read of %s with LIMIT %s", view, limit)
                                     .hasSize(Math.min(limit, MANY))
                                     .doesNotHaveDuplicates();
                    assertThat(expected).containsAll(names);
                }

                assertThat(session.execute("SELECT COUNT(*) FROM " + view).one().getLong(0)).isEqualTo((long) MANY);
                String last = nameOf(MANY - 1);
                assertThat(names(session, "SELECT name FROM " + view + " WHERE name = '" + last + '\'')).containsExactly(last);
            }

            // The last row of each view shows the values of its own bean.
            Row pool = session.execute("SELECT * FROM " + POOLS + " WHERE name = '" + nameOf(MANY - 1) + '\'').one();
            assertThat(pool.getLong("used_bytes")).isEqualTo(MANY - 1L);
            assertThat(pool.getLong("committed_bytes")).isEqualTo((long) MANY);
            assertThat(pool.getLong("max_bytes")).isEqualTo(MANY + 1L);
            Row collector = session.execute("SELECT * FROM " + COLLECTORS + " WHERE name = '" + nameOf(MANY - 1) + '\'').one();
            assertThat(collector.getLong("collection_count")).isEqualTo(MANY - 1L);
            assertThat(collector.getLong("collection_time_millis")).isEqualTo((long) MANY);
        });
        assertTheRealViewsOnNodeTwo();
    }

    @Test
    public void testTwoBeansOfOneNameFailTheReadOfThatViewOnly()
    {
        cluster.get(1).runOnInstance(JvmViewsStandInBeansTest::useRepeatedNames);

        assertReadFails(POOLS, "the JVM lists more than one memory pool named Twice");
        assertReadFails(POOLS + " WHERE name = 'Once'", "the JVM lists more than one memory pool named Twice");
        assertReadFails(COLLECTORS, "the JVM lists more than one garbage collector named Twice");
        assertReadFails(COLLECTORS + " WHERE name = 'Once'", "the JVM lists more than one garbage collector named Twice");

        // The other tables of system_views on node 1, and both views on node 2, still answer.
        withSession(cluster.get(1), session -> assertThat(session.execute("SELECT * FROM system_views.settings LIMIT 1").all()).hasSize(1));
        assertTheRealViewsOnNodeTwo();
    }

    @Test
    public void testBeanThatThrowsFailsTheReadAndTheNextReadAnswers()
    {
        cluster.get(1).runOnInstance(JvmViewsStandInBeansTest::useBeansThatThrowOnce);

        assertReadFails(POOLS, "the pool failed");
        assertReadFails(COLLECTORS, "the collector failed");

        // The views keep nothing between reads, so the read after a failure answers from the beans as they are then.
        withSession(cluster.get(1), session -> {
            assertThat(names(session, "SELECT name FROM " + POOLS)).containsExactly("Recovers");
            assertThat(names(session, "SELECT name FROM " + COLLECTORS)).containsExactly("Recovers");
        });
        assertTheRealViewsOnNodeTwo();
    }

    @Test
    public void testEachReadShowsTheValuesOfTheBeansAtThatRead()
    {
        cluster.get(1).runOnInstance(JvmViewsStandInBeansTest::useGrowingBeans);

        withSession(cluster.get(1), session -> {
            long previousUsed = -1;
            long previousCount = -1;
            for (int read = 0; read < 3; read++)
            {
                Row pool = session.execute("SELECT used_bytes, committed_bytes FROM " + POOLS + " WHERE name = 'Growing'").one();
                long used = pool.getLong("used_bytes");
                assertThat(pool.getLong("committed_bytes")).as("committed_bytes at read %s", read).isEqualTo(2 * used);
                long count = session.execute("SELECT collection_count FROM " + COLLECTORS + " WHERE name = 'Growing'").one().getLong(0);
                assertThat(used).as("used_bytes at read %s", read).isGreaterThan(previousUsed);
                assertThat(count).as("collection_count at read %s", read).isGreaterThan(previousCount);
                previousUsed = used;
                previousCount = count;
            }
        });
    }

    @Test
    public void testNamesThatNeedQuotingAreReadBackByName()
    {
        cluster.get(1).runOnInstance(JvmViewsStandInBeansTest::useNamesThatNeedQuoting);

        withSession(cluster.get(1), session -> {
            for (String view : new String[]{ POOLS, COLLECTORS })
            {
                assertThat(names(session, "SELECT name FROM " + view)).as("the names of %s", view)
                                                                     .containsExactlyInAnyOrderElementsOf(QUOTED_NAMES);
                PreparedStatement byName = session.prepare("SELECT name FROM " + view + " WHERE name = ?");
                for (String name : QUOTED_NAMES)
                {
                    String literal = '\'' + name.replace("'", "''") + '\'';
                    assertThat(names(session, "SELECT name FROM " + view + " WHERE name = " + literal)).as("%s by a literal", name)
                                                                                                    .containsExactly(name);
                    assertThat(session.execute(byName.bind(name)).all()).as("%s by a bound value", name)
                                                                        .extracting(row -> row.getString("name"))
                                                                        .containsExactly(name);
                }
                // A name with its quotes left out, or with doubled quotes kept, is another name, so no row has it.
                assertThat(session.execute(byName.bind("CodeHeap non-nmethods")).all()).isEmpty();
                assertThat(session.execute(byName.bind("CodeHeap ''non-nmethods''")).all()).isEmpty();
                assertThat(names(session, "SELECT name FROM " + view + " WHERE name IN ('It''s', 'Tab\tin name')"))
                    .containsExactlyInAnyOrder("It's", "Tab\tin name");
            }
        });
        assertTheRealViewsOnNodeTwo();
    }

    /** Node 2 keeps the views on the real beans of the JVM, whatever node 1 was given. */
    private static void assertTheRealViewsOnNodeTwo()
    {
        IInvokableInstance node = cluster.get(2);
        withSession(node, session -> {
            assertPoolsOfTheJvm(node, session);
            assertCollectorsOfTheJvm(node, session);
        });
    }

    /**
     * A read of {@code from} through node 1 fails, and the client is told the reason the view gave. The driver
     * closes its connection to a node after a server error, so each read uses a client of its own.
     */
    private static void assertReadFails(String from, String reason)
    {
        Throwable failure = catchThrowable(() -> withSession(cluster.get(1), session -> session.execute("SELECT * FROM " + from)));
        assertThat(failure).as("the failure of a read of %s", from).isNotNull();
        assertThat(describeFailure(failure)).as("the failure of a read of %s", from).contains(reason);
    }

    /** The messages of a failure and its causes, and of the error each node gave where no node could answer. */
    private static String describeFailure(Throwable failure)
    {
        StringBuilder text = new StringBuilder();
        for (Throwable t = failure; t != null; t = t.getCause())
        {
            text.append(t).append('\n');
            if (t instanceof NoHostAvailableException)
            {
                for (Throwable error : ((NoHostAvailableException) t).getErrors().values())
                    text.append(describeFailure(error));
            }
        }
        return text.toString();
    }

    private static List<String> names(Session session, String query)
    {
        List<String> names = new ArrayList<>();
        for (Row row : session.execute(query))
            names.add(row.getString(0));
        return names;
    }

    private static String nameOf(int i)
    {
        return String.format("Bean %05d", i);
    }

    // What follows runs inside node 1.

    private static void useBeans(Supplier<List<MemoryPoolMXBean>> pools, Supplier<List<GarbageCollectorMXBean>> collectors)
    {
        String keyspace = SystemViewsKeyspace.instance.name();
        List<VirtualTable> tables = new ArrayList<>();
        for (VirtualTable table : SystemViewsKeyspace.instance.tables())
        {
            String name = table.metadata().name;
            if (!name.equals(JvmMemoryPoolsTable.TABLE_NAME) && !name.equals(JvmGarbageCollectorsTable.TABLE_NAME))
                tables.add(table);
        }
        tables.add(new JvmMemoryPoolsTable(keyspace, pools));
        tables.add(new JvmGarbageCollectorsTable(keyspace, collectors));
        VirtualKeyspaceRegistry.instance.register(new VirtualKeyspace(keyspace, tables));
    }

    private static void useMissingAndUndefinedValues()
    {
        List<MemoryPoolMXBean> pools = ImmutableList.of(pool("No Usage", MemoryType.NON_HEAP, (MemoryUsage) null),
                                                        pool("No Maximum", MemoryType.HEAP, new MemoryUsage(-1, 5, 7, -1)),
                                                        pool("Distinct Sizes", MemoryType.HEAP, new MemoryUsage(1, 2, 3, 4)));
        List<GarbageCollectorMXBean> collectors = ImmutableList.of(collector("Undefined", -1, -1),
                                                                   collector("Largest", Long.MAX_VALUE, Long.MAX_VALUE),
                                                                   collector("Distinct Values", 11, 13));
        useBeans(() -> pools, () -> collectors);
    }

    private static List<MemoryPoolMXBean> manyPools()
    {
        List<MemoryPoolMXBean> pools = new ArrayList<>();
        for (int i = 0; i < MANY; i++)
            pools.add(pool(nameOf(i), i % 2 == 0 ? MemoryType.HEAP : MemoryType.NON_HEAP, new MemoryUsage(0, i, i + 1L, i + 2L)));
        return pools;
    }

    private static List<GarbageCollectorMXBean> manyCollectors()
    {
        List<GarbageCollectorMXBean> collectors = new ArrayList<>();
        for (int i = 0; i < MANY; i++)
            collectors.add(collector(nameOf(i), i, i + 1L));
        return collectors;
    }

    private static void useRepeatedNames()
    {
        MemoryUsage usage = new MemoryUsage(0, 1, 2, 3);
        List<MemoryPoolMXBean> pools = ImmutableList.of(pool("Twice", MemoryType.HEAP, usage),
                                                        pool("Once", MemoryType.HEAP, usage),
                                                        pool("Twice", MemoryType.NON_HEAP, usage));
        List<GarbageCollectorMXBean> collectors = ImmutableList.of(collector("Twice", 1, 1),
                                                                   collector("Once", 1, 1),
                                                                   collector("Twice", 2, 2));
        useBeans(() -> pools, () -> collectors);
    }

    private static void useBeansThatThrowOnce()
    {
        AtomicLong poolReads = new AtomicLong();
        AtomicLong collectorReads = new AtomicLong();
        List<MemoryPoolMXBean> pools = ImmutableList.of(pool("Recovers", MemoryType.HEAP, () -> {
            if (poolReads.getAndIncrement() == 0)
                throw new IllegalStateException("the pool failed");
            return new MemoryUsage(0, 1, 2, 3);
        }));
        List<GarbageCollectorMXBean> collectors = ImmutableList.of(collector("Recovers", () -> {
            if (collectorReads.getAndIncrement() == 0)
                throw new IllegalStateException("the collector failed");
            return 1;
        }, () -> 1));
        useBeans(() -> pools, () -> collectors);
    }

    private static void useNamesThatNeedQuoting()
    {
        List<MemoryPoolMXBean> pools = new ArrayList<>();
        List<GarbageCollectorMXBean> collectors = new ArrayList<>();
        for (String name : QUOTED_NAMES)
        {
            pools.add(pool(name, MemoryType.NON_HEAP, new MemoryUsage(0, 1, 2, 3)));
            collectors.add(collector(name, 1, 2));
        }
        useBeans(() -> pools, () -> collectors);
    }

    private static void useGrowingBeans()
    {
        AtomicLong used = new AtomicLong();
        AtomicLong count = new AtomicLong();
        List<MemoryPoolMXBean> pools = ImmutableList.of(pool("Growing", MemoryType.HEAP, () -> {
            long now = used.incrementAndGet();
            return new MemoryUsage(0, now, 2 * now, -1);
        }));
        List<GarbageCollectorMXBean> collectors = ImmutableList.of(collector("Growing", count::incrementAndGet, () -> 0));
        useBeans(() -> pools, () -> collectors);
    }
}

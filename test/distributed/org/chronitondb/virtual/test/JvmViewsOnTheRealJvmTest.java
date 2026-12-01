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
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import com.datastax.driver.core.ResultSet;
import com.datastax.driver.core.Row;
import com.datastax.driver.core.Session;
import org.apache.cassandra.distributed.Cluster;
import org.apache.cassandra.distributed.api.IInvokableInstance;
import org.apache.cassandra.distributed.test.TestBaseImpl;
import org.chronitondb.virtual.JvmMemoryPoolsTableTest;

import static org.apache.cassandra.distributed.api.Feature.GOSSIP;
import static org.apache.cassandra.distributed.api.Feature.NATIVE_PROTOCOL;
import static org.apache.cassandra.distributed.api.Feature.NETWORK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.COLLECTORS;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.withSession;

/**
 * Both views on a cluster of two nodes, read through the native protocol with the Java driver, against the real
 * beans of the JVM. A garbage collection that runs inside a node shows in the next read of the collectors view, and
 * the tables of system_views that need the CIDR authorizer answer beside both views.
 */
public class JvmViewsOnTheRealJvmTest extends TestBaseImpl
{
    /** How long a node may take to run a garbage collection that the test asks for. */
    private static final long COLLECTION_TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(60);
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
    public void testACollectionInsideTheNodeShowsInTheNextRead()
    {
        IInvokableInstance node = cluster.get(1);
        withSession(node, session -> {
            Map<String, long[]> before = rowsOf(session);
            Map<String, long[]> beans = node.callOnInstance(JvmViewsOnTheRealJvmTest::collectUntilACountGrows);
            Map<String, long[]> after = rowsOf(session);

            assertThat(after.keySet()).as("the collectors after the collection").isEqualTo(before.keySet());
            assertThat(beans.keySet()).as("the collectors of the JVM").isEqualTo(before.keySet());
            long countBefore = 0;
            long countAfter = 0;
            for (String name : before.keySet())
            {
                // A count and a time only grow, so the row read after the collection holds at least what the bean
                // gave just after it, and that is at least what the row before the collection held.
                assertThat(beans.get(name)[0]).as("collection_count of %s at the collection", name).isGreaterThanOrEqualTo(before.get(name)[0]);
                assertThat(after.get(name)[0]).as("collection_count of %s after the collection", name).isGreaterThanOrEqualTo(beans.get(name)[0]);
                assertThat(beans.get(name)[1]).as("collection_time_millis of %s at the collection", name).isGreaterThanOrEqualTo(before.get(name)[1]);
                assertThat(after.get(name)[1]).as("collection_time_millis of %s after the collection", name).isGreaterThanOrEqualTo(beans.get(name)[1]);
                countBefore += before.get(name)[0];
                countAfter += after.get(name)[0];
            }
            assertThat(countAfter).as("the collections of every collector after one more ran").isGreaterThan(countBefore);
        });
    }

    @Test
    public void testTheTablesThatNeedTheCidrAuthorizerAnswerBesideBothViews()
    {
        for (IInvokableInstance node : cluster)
        {
            withSession(node, session -> {
                // A node started by the harness sets up its CIDR authorizer, the stock AllowAllCIDRAuthorizer, with
                // its other authentication classes, so both tables answer.
                for (String table : JvmMemoryPoolsTableTest.NEEDS_CIDR_AUTHORIZER)
                {
                    ResultSet read = session.execute("SELECT * FROM system_views." + table);
                    assertThat(read.getColumnDefinitions().contains("name")).as("the columns of a read of %s", table).isTrue();
                    for (Row row : read)
                        assertThat(row.getString("name")).as("a row of %s", table).isNotEmpty();
                }
                assertThat(session.execute("SELECT * FROM " + COLLECTORS).all()).isNotEmpty();
                assertThat(session.execute("SELECT * FROM " + JvmViewsDriverTest.POOLS).all()).isNotEmpty();
            });
        }
    }

    /** The count and the time of each row of the collectors view, by the name of the collector. */
    private static Map<String, long[]> rowsOf(Session session)
    {
        Map<String, long[]> rows = new HashMap<>();
        for (Row row : session.execute("SELECT * FROM " + COLLECTORS))
            rows.put(row.getString("name"), new long[]{ row.getLong("collection_count"), row.getLong("collection_time_millis") });
        return rows;
    }

    // What follows runs inside node 1.

    /**
     * Asks the JVM for a garbage collection until the count of a collector grows, and returns the count and the time
     * of each collector just after. A collection that the JVM leaves out, or runs later, is asked for again.
     */
    private static Map<String, long[]> collectUntilACountGrows()
    {
        long before = totalCount();
        long deadline = System.nanoTime() + COLLECTION_TIMEOUT_NANOS;
        while (totalCount() <= before)
        {
            if (System.nanoTime() > deadline)
                throw new AssertionError("no garbage collector ran within " + TimeUnit.NANOSECONDS.toSeconds(COLLECTION_TIMEOUT_NANOS) + " seconds");
            System.gc();
        }
        Map<String, long[]> read = new HashMap<>();
        for (GarbageCollectorMXBean collector : ManagementFactory.getGarbageCollectorMXBeans())
            read.put(collector.getName(), new long[]{ collector.getCollectionCount(), collector.getCollectionTime() });
        return read;
    }

    private static long totalCount()
    {
        long total = 0;
        for (GarbageCollectorMXBean collector : ManagementFactory.getGarbageCollectorMXBeans())
            total += Math.max(0, collector.getCollectionCount());
        return total;
    }
}

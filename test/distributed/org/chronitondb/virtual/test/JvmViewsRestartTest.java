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

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import com.datastax.driver.core.exceptions.NoHostAvailableException;
import org.apache.cassandra.distributed.Cluster;
import org.apache.cassandra.distributed.api.IInvokableInstance;
import org.apache.cassandra.distributed.test.TestBaseImpl;

import static org.apache.cassandra.distributed.api.Feature.GOSSIP;
import static org.apache.cassandra.distributed.api.Feature.NATIVE_PROTOCOL;
import static org.apache.cassandra.distributed.api.Feature.NETWORK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.POOLS;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.assertCollectorsOfTheJvm;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.assertPoolsOfTheJvm;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.expectedSystemViews;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.withSession;

/**
 * Both views on a cluster of three nodes while a node is down and after nodes restart, read through the native
 * protocol with the Java driver. Each view is local to its node, so a node that is down takes nothing from the
 * others, and a node that starts again holds both views from its start.
 */
public class JvmViewsRestartTest extends TestBaseImpl
{
    private static Cluster cluster;

    @BeforeClass
    public static void startCluster() throws IOException
    {
        cluster = init(Cluster.build(3).withConfig(config -> config.with(GOSSIP, NETWORK, NATIVE_PROTOCOL)).start());
    }

    @AfterClass
    public static void closeCluster()
    {
        if (cluster != null)
            cluster.close();
    }

    @Test
    public void testNodeDownLeavesTheOtherNodesAnswering() throws Exception
    {
        IInvokableInstance down = cluster.get(3);
        down.shutdown().get();
        try
        {
            for (int n = 1; n <= 2; n++)
                assertBothViews(cluster.get(n));
            assertThatThrownBy(() -> withSession(down, session -> session.execute("SELECT * FROM " + POOLS)))
                .isInstanceOf(NoHostAvailableException.class);
        }
        finally
        {
            down.startup();
        }
        assertBothViews(down);
    }

    @Test
    public void testEveryNodeHoldsBothViewsAfterItRestarts() throws Exception
    {
        // A rolling restart, one node at a time, and the views of every node after each step.
        for (IInvokableInstance node : cluster)
        {
            node.shutdown().get();
            node.startup();
            for (IInvokableInstance each : cluster)
                assertBothViews(each);
        }

        // Every node down, then every node up again.
        for (IInvokableInstance node : cluster)
            node.shutdown().get();
        for (IInvokableInstance node : cluster)
            node.startup();
        for (IInvokableInstance node : cluster)
            assertBothViews(node);
    }

    private static void assertBothViews(IInvokableInstance node)
    {
        withSession(node, session -> {
            assertPoolsOfTheJvm(node, session);
            assertCollectorsOfTheJvm(node, session);
            assertThat(session.execute("SELECT table_name FROM system_virtual_schema.tables WHERE keyspace_name = 'system_views'").all())
                .extracting(row -> row.getString("table_name"))
                .containsExactlyInAnyOrderElementsOf(expectedSystemViews());
        });
    }
}

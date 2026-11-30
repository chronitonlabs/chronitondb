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

package org.chronitondb.virtual.upgrade;

import com.vdurmont.semver4j.Semver;
import com.vdurmont.semver4j.Semver.SemverType;
import org.junit.Test;

import com.datastax.driver.core.ConsistencyLevel;
import com.datastax.driver.core.Row;
import com.datastax.driver.core.SimpleStatement;
import com.datastax.driver.core.exceptions.InvalidQueryException;
import org.apache.cassandra.distributed.UpgradeableCluster;
import org.apache.cassandra.distributed.api.IInvokableInstance;
import org.apache.cassandra.distributed.api.IUpgradeableInstance;
import org.apache.cassandra.distributed.impl.AbstractCluster;
import org.apache.cassandra.distributed.shared.Versions;
import org.apache.cassandra.distributed.upgrade.UpgradeTestBase;
import org.chronitondb.virtual.JvmGarbageCollectorsTable;
import org.chronitondb.virtual.JvmMemoryPoolsTable;

import static org.apache.cassandra.distributed.api.Feature.GOSSIP;
import static org.apache.cassandra.distributed.api.Feature.NATIVE_PROTOCOL;
import static org.apache.cassandra.distributed.api.Feature.NETWORK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.COLLECTORS;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.POOLS;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.assertCollectorsOfTheJvm;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.assertPoolsOfTheJvm;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.withSession;

/**
 * Both views through the line's upgrade path and back, read through the native protocol with the Java driver. A
 * cluster of Apache Cassandra 5.0.9 moves to the line one node at a time and then back. A node of
 * the line answers a read of each view from its start, a node of the release answers that the table does not exist,
 * and the cluster serves writes and reads through a node of each version and reads every row back after it returns
 * to the release. The release is read from {@code build/dtest-5.0.9.jar}, as for {@code ApacheReleaseUpgradeTest}.
 */
public class JvmViewsUpgradeTest extends UpgradeTestBase
{
    /** The Apache Cassandra release this test starts from, the one {@code ApacheReleaseUpgradeTest} starts from. */
    private static final Semver APACHE_RELEASE = new Semver("5.0.9", SemverType.STRICT);

    @Test
    public void testViewsOnEachNodeOfTheLineThroughUpgradeAndRollback() throws Throwable
    {
        Versions.Version release = Versions.find().get(APACHE_RELEASE);
        Versions.Version line = AbstractCluster.CURRENT_VERSION;

        try (UpgradeableCluster cluster = init(UpgradeableCluster.create(2, release, config -> config.with(GOSSIP, NETWORK, NATIVE_PROTOCOL))))
        {
            cluster.schemaChange(withKeyspace("CREATE TABLE %s.tbl (pk int PRIMARY KEY, v int)"));
            int rows = 0;
            rows = write(cluster, 1, rows);
            assertNoViews(cluster.get(1));
            assertNoViews(cluster.get(2));

            // One node of the line beside one of the release.
            restartOn(cluster.get(1), line);
            assertViews(cluster.get(1));
            assertNoViews(cluster.get(2));
            rows = write(cluster, 1, rows);
            rows = write(cluster, 2, rows);
            readEveryRow(cluster, rows);

            // Every node of the line.
            restartOn(cluster.get(2), line);
            assertViews(cluster.get(1));
            assertViews(cluster.get(2));
            rows = write(cluster, 2, rows);
            readEveryRow(cluster, rows);
            cluster.get(1).flush(KEYSPACE);
            cluster.get(2).flush(KEYSPACE);

            // Back to the release, one node at a time.
            restartOn(cluster.get(1), release);
            assertNoViews(cluster.get(1));
            assertViews(cluster.get(2));
            rows = write(cluster, 1, rows);
            readEveryRow(cluster, rows);

            restartOn(cluster.get(2), release);
            assertNoViews(cluster.get(1));
            assertNoViews(cluster.get(2));
            readEveryRow(cluster, rows);
        }
    }

    private static void restartOn(IUpgradeableInstance instance, Versions.Version version) throws Exception
    {
        instance.shutdown().get();
        instance.setVersion(version);
        instance.startup();
    }

    /** A node of the line holds both views, with the rows of the pools and the collectors of its JVM. */
    private static void assertViews(IUpgradeableInstance upgradeable)
    {
        // Every instance of an in-JVM cluster runs code on itself, as Apache Cassandra's own upgrade tests use it.
        IInvokableInstance node = (IInvokableInstance) upgradeable;
        withSession(node, session -> {
            assertPoolsOfTheJvm(node, session);
            assertCollectorsOfTheJvm(node, session);
        });
    }

    /** A node of the release answers a read of either view with the error of a table it does not have. */
    private static void assertNoViews(IUpgradeableInstance node)
    {
        withSession((IInvokableInstance) node, session -> {
            assertThatThrownBy(() -> session.execute("SELECT * FROM " + POOLS))
                .isInstanceOf(InvalidQueryException.class)
                .hasMessage("table " + JvmMemoryPoolsTable.TABLE_NAME + " does not exist");
            assertThatThrownBy(() -> session.execute("SELECT * FROM " + COLLECTORS))
                .isInstanceOf(InvalidQueryException.class)
                .hasMessage("table " + JvmGarbageCollectorsTable.TABLE_NAME + " does not exist");
            assertThat(session.execute("SELECT table_name FROM system_virtual_schema.tables WHERE keyspace_name = 'system_views'").all())
                .extracting(row -> row.getString("table_name"))
                .isNotEmpty()
                .doesNotContain(JvmMemoryPoolsTable.TABLE_NAME, JvmGarbageCollectorsTable.TABLE_NAME);
        });
    }

    /** Writes the next two rows through the node {@code coordinator}, on both replicas, and returns the rows so far. */
    private static int write(UpgradeableCluster cluster, int coordinator, int rows)
    {
        withSession((IInvokableInstance) cluster.get(coordinator), session -> {
            for (int pk = rows + 1; pk <= rows + 2; pk++)
                session.execute(statement(withKeyspace("INSERT INTO %s.tbl (pk, v) VALUES (?, ?)"), pk, pk));
        });
        return rows + 2;
    }

    /** Reads the rows 1 to {@code rows} through each node, from both replicas. */
    private static void readEveryRow(UpgradeableCluster cluster, int rows)
    {
        for (int coordinator = 1; coordinator <= cluster.size(); coordinator++)
        {
            withSession((IInvokableInstance) cluster.get(coordinator), session -> {
                for (int pk = 1; pk <= rows; pk++)
                {
                    Row row = session.execute(statement(withKeyspace("SELECT v FROM %s.tbl WHERE pk = ?"), pk)).one();
                    assertThat(row).as("row %s", pk).isNotNull();
                    assertThat(row.getInt("v")).isEqualTo(pk);
                }
            });
        }
    }

    private static SimpleStatement statement(String query, Object... values)
    {
        SimpleStatement statement = new SimpleStatement(query, values);
        statement.setConsistencyLevel(ConsistencyLevel.ALL);
        return statement;
    }
}

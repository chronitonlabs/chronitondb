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

import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import com.vdurmont.semver4j.Semver;
import com.vdurmont.semver4j.Semver.SemverType;
import org.junit.Test;

import com.datastax.driver.core.ConsistencyLevel;
import com.datastax.driver.core.Row;
import com.datastax.driver.core.Session;
import com.datastax.driver.core.SimpleStatement;
import com.datastax.driver.core.exceptions.InvalidQueryException;
import org.apache.cassandra.config.DatabaseDescriptor;
import org.apache.cassandra.cql3.QueryProcessor;
import org.apache.cassandra.db.virtual.SystemViewsKeyspace;
import org.apache.cassandra.db.virtual.VirtualKeyspace;
import org.apache.cassandra.db.virtual.VirtualKeyspaceRegistry;
import org.apache.cassandra.db.virtual.VirtualTable;
import org.apache.cassandra.distributed.UpgradeableCluster;
import org.apache.cassandra.distributed.api.IInvokableInstance;
import org.apache.cassandra.distributed.api.IUpgradeableInstance;
import org.apache.cassandra.distributed.impl.AbstractCluster;
import org.apache.cassandra.distributed.shared.Versions;
import org.apache.cassandra.distributed.upgrade.UpgradeTestBase;
import org.apache.cassandra.distributed.util.Auth;
import org.chronitondb.virtual.DataDirectoriesTable;

import static org.apache.cassandra.auth.CassandraRoleManager.DEFAULT_SUPERUSER_NAME;
import static org.apache.cassandra.auth.CassandraRoleManager.DEFAULT_SUPERUSER_PASSWORD;
import static org.apache.cassandra.distributed.api.Feature.GOSSIP;
import static org.apache.cassandra.distributed.api.Feature.NATIVE_PROTOCOL;
import static org.apache.cassandra.distributed.api.Feature.NETWORK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.withSession;

/**
 * The data directories table through the line's upgrade path and back, on two nodes with PasswordAuthenticator and
 * CassandraAuthorizer on, read through the Java driver. The release is Apache Cassandra 5.0.9, read from
 * {@code build/dtest-5.0.9.jar} as for {@code JvmViewsUpgradeTest}. A node of the release answers that the table
 * does not exist, a grant left on the table applies again once a node has the table again, and the preload of
 * prepared statements removes a statement on the table where system_views lacks it.
 */
public class DataDirectoriesUpgradeTest extends UpgradeTestBase
{
    /** The Apache Cassandra release this test starts from, the one {@code JvmViewsUpgradeTest} starts from. */
    private static final Semver APACHE_RELEASE = new Semver("5.0.9", SemverType.STRICT);
    private static final String TABLE = "system_views." + DataDirectoriesTable.TABLE_NAME;
    private static final String NO_TABLE = "table " + DataDirectoriesTable.TABLE_NAME + " does not exist";
    private static final String NO_RESOURCE = "Resource <table " + TABLE + "> doesn't exist";
    private static final String RECREATION_WARN = "Prepared statement recreation error, removing statement";
    private static final String PASSWORD = "secret";

    @Test
    public void testTableOnEachNodeThroughUpgradeAndRollback() throws Throwable
    {
        Versions.Version release = Versions.find().get(APACHE_RELEASE);
        Versions.Version line = AbstractCluster.CURRENT_VERSION;

        try (UpgradeableCluster cluster = start(release))
        {
            asSuperuser(cluster, 1, session -> session.execute(withKeyspace("CREATE TABLE %s.tbl (pk int PRIMARY KEY, v int)")));
            int rows = write(cluster, 1, 0);
            assertNoTable(cluster.get(1));
            assertNoTable(cluster.get(2));

            // One node of the change beside one of the release.
            restartOn(cluster.get(1), line);
            assertTable(cluster.get(1));
            assertNoTable(cluster.get(2));
            rows = write(cluster, 1, rows);
            rows = write(cluster, 2, rows);
            readEveryRow(cluster, rows);

            // Every node of the change.
            restartOn(cluster.get(2), line);
            assertTable(cluster.get(1));
            assertTable(cluster.get(2));
            rows = write(cluster, 2, rows);
            readEveryRow(cluster, rows);
            cluster.get(1).flush(KEYSPACE);
            cluster.get(2).flush(KEYSPACE);

            // Back to the release, one node at a time.
            restartOn(cluster.get(1), release);
            assertNoTable(cluster.get(1));
            assertTable(cluster.get(2));
            rows = write(cluster, 1, rows);
            readEveryRow(cluster, rows);

            restartOn(cluster.get(2), release);
            assertNoTable(cluster.get(1));
            assertNoTable(cluster.get(2));
            readEveryRow(cluster, rows);
        }
    }

    @Test
    public void testGrantLeftOnTheTableAfterMovingBack() throws Throwable
    {
        Versions.Version release = Versions.find().get(APACHE_RELEASE);
        Versions.Version line = AbstractCluster.CURRENT_VERSION;

        try (UpgradeableCluster cluster = start(line))
        {
            asSuperuser(cluster, 1, session -> {
                session.execute(withKeyspace("CREATE TABLE %s.tbl (pk int PRIMARY KEY, v int)"));
                session.execute(statement(withKeyspace("INSERT INTO %s.tbl (pk, v) VALUES (1, 1)")));
                session.execute("CREATE ROLE left_behind WITH LOGIN = true AND PASSWORD = '" + PASSWORD + '\'');
                session.execute("GRANT SELECT ON " + TABLE + " TO left_behind");
                session.execute(withKeyspace("GRANT SELECT ON TABLE %s.tbl TO left_behind"));
            });
            withSession(invokable(cluster.get(1)), "left_behind", PASSWORD, session -> assertThat(session.execute("SELECT * FROM " + TABLE).all()).isNotEmpty());

            // Every node moves back with the grant in place.
            restartOn(cluster.get(1), release);
            restartOn(cluster.get(2), release);
            for (int node = 1; node <= 2; node++)
            {
                withSession(invokable(cluster.get(node)), "left_behind", PASSWORD, session -> {
                    Row row = session.execute(withKeyspace("SELECT v FROM %s.tbl WHERE pk = 1")).one();
                    assertThat(row).as("the row of the user table").isNotNull();
                    assertThat(row.getInt("v")).isEqualTo(1);
                });
                asSuperuser(cluster, node, session -> {
                    List<String> listed = new ArrayList<>();
                    for (Row row : session.execute("LIST ALL PERMISSIONS OF left_behind NORECURSIVE"))
                        listed.add(row.getString("resource") + ' ' + row.getString("permission"));
                    assertThat(listed).contains("<table " + TABLE + "> SELECT");
                    assertThatThrownBy(() -> session.execute("REVOKE ALL PERMISSIONS ON " + TABLE + " FROM left_behind"))
                        .isInstanceOf(InvalidQueryException.class)
                        .hasMessage(NO_RESOURCE);
                });
            }

            // A node runs the change again: the grant left behind applies, with no new grant.
            restartOn(cluster.get(1), line);
            withSession(invokable(cluster.get(1)), "left_behind", PASSWORD, session -> assertThat(session.execute("SELECT * FROM " + TABLE).all()).isNotEmpty());

            asSuperuser(cluster, 1, session -> {
                session.execute("DROP ROLE left_behind");
                assertThat(session.execute("SELECT * FROM system_auth.role_permissions WHERE role = 'left_behind'").all())
                    .as("the rows of the role after DROP ROLE").isEmpty();
            });
        }
    }

    @Test
    public void testPreparedStatementOnTheTableAfterMovingBack() throws Throwable
    {
        Versions.Version release = Versions.find().get(APACHE_RELEASE);
        Versions.Version line = AbstractCluster.CURRENT_VERSION;
        String query = "SELECT path, free_bytes FROM " + TABLE;

        try (UpgradeableCluster cluster = start(line))
        {
            for (int node = 1; node <= 2; node++)
            {
                asSuperuser(cluster, node, session -> assertThat(session.execute(session.prepare(query).bind()).all()).isNotEmpty());
                assertThat(preparedQueries(cluster, node)).contains(query);
            }

            // An in-JVM node does not preload its prepared statements when it starts, and no code of this test runs on
            // a node of the release, whose class loader holds the release alone. So node 2 runs the preload of its start
            // on a system_views without the table. The preload and the check of the table are the code of the release.
            long mark = cluster.get(2).logs().mark();
            invokable(cluster.get(2)).runOnInstance(() -> {
                List<VirtualTable> tables = new ArrayList<>();
                for (VirtualTable table : SystemViewsKeyspace.instance.tables())
                {
                    if (!table.metadata().name.equals(DataDirectoriesTable.TABLE_NAME))
                        tables.add(table);
                }
                VirtualKeyspaceRegistry.instance.register(new VirtualKeyspace(SystemViewsKeyspace.instance.name(), tables));
                QueryProcessor.instance.preloadPreparedStatements();
            });
            List<String> warnings = cluster.get(2).logs().grep(mark, RECREATION_WARN).getResult();
            assertThat(warnings).as("the log of node 2").anyMatch(entry -> entry.contains("WARN") && entry.contains(query));
            assertThat(preparedQueries(cluster, 2)).doesNotContain(query);

            // A node of the release starts with the statement on the table in its own table of prepared statements.
            restartOn(cluster.get(1), release);
            assertNoTable(cluster.get(1));
            assertThat(preparedQueries(cluster, 1)).contains(query);
        }
    }

    private static UpgradeableCluster start(Versions.Version version) throws Throwable
    {
        UpgradeableCluster cluster = init(UpgradeableCluster.create(2, version, config -> config.with(GOSSIP, NETWORK, NATIVE_PROTOCOL)
                                                                                                .set("authenticator", "PasswordAuthenticator")
                                                                                                .set("authorizer", "CassandraAuthorizer")
                                                                                                .set("permissions_validity", "0ms")
                                                                                                .set("roles_validity", "0ms")));
        for (int node = 1; node <= cluster.size(); node++)
            Auth.waitForExistingRoles(invokable(cluster.get(node)));
        return cluster;
    }

    private static void restartOn(IUpgradeableInstance instance, Versions.Version version) throws Exception
    {
        instance.shutdown().get();
        instance.setVersion(version);
        instance.startup();
        Auth.waitForExistingRoles(invokable(instance));
    }

    /** Every instance of an in-JVM cluster runs code on itself, as Apache Cassandra's own upgrade tests use it. */
    private static IInvokableInstance invokable(IUpgradeableInstance instance)
    {
        return (IInvokableInstance) instance;
    }

    private static void asSuperuser(UpgradeableCluster cluster, int node, Consumer<Session> body)
    {
        withSession(invokable(cluster.get(node)), DEFAULT_SUPERUSER_NAME, DEFAULT_SUPERUSER_PASSWORD, body);
    }

    /** A node of the change holds the table, with a row for each data directory of its configuration. */
    private static void assertTable(IUpgradeableInstance upgradeable)
    {
        IInvokableInstance node = invokable(upgradeable);
        String[] locations = node.callOnInstance(() -> DatabaseDescriptor.getAllDataFileLocations());
        Set<String> expected = new LinkedHashSet<>();
        for (String location : locations)
            expected.add(Paths.get(location).toString());
        withSession(node, DEFAULT_SUPERUSER_NAME, DEFAULT_SUPERUSER_PASSWORD, session -> {
            List<String> paths = new ArrayList<>();
            for (Row row : session.execute("SELECT path FROM " + TABLE))
                paths.add(row.getString("path"));
            assertThat(paths).containsExactlyInAnyOrderElementsOf(expected);
        });
    }

    /** A node of the release answers a read of the table, sent as text and sent to be prepared, as a table it does not have. */
    private static void assertNoTable(IUpgradeableInstance node)
    {
        withSession(invokable(node), DEFAULT_SUPERUSER_NAME, DEFAULT_SUPERUSER_PASSWORD, session -> {
            assertThatThrownBy(() -> session.execute("SELECT * FROM " + TABLE))
                .isInstanceOf(InvalidQueryException.class)
                .hasMessage(NO_TABLE);
            assertThatThrownBy(() -> session.prepare("SELECT * FROM " + TABLE))
                .isInstanceOf(InvalidQueryException.class)
                .hasMessage(NO_TABLE);
        });
    }

    private static List<String> preparedQueries(UpgradeableCluster cluster, int node)
    {
        List<String> queries = new ArrayList<>();
        asSuperuser(cluster, node, session -> {
            for (Row row : session.execute("SELECT query_string FROM system.prepared_statements"))
                queries.add(row.getString("query_string"));
        });
        return queries;
    }

    /** Writes the next two rows through the node {@code coordinator}, on both replicas, and returns the rows so far. */
    private static int write(UpgradeableCluster cluster, int coordinator, int rows)
    {
        asSuperuser(cluster, coordinator, session -> {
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
            asSuperuser(cluster, coordinator, session -> {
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

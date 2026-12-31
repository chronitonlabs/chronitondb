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
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import com.datastax.driver.core.Row;
import com.datastax.driver.core.Session;
import com.datastax.driver.core.exceptions.UnauthorizedException;
import org.apache.cassandra.distributed.Cluster;
import org.apache.cassandra.distributed.api.IInvokableInstance;
import org.apache.cassandra.distributed.test.TestBaseImpl;
import org.apache.cassandra.distributed.util.Auth;
import org.chronitondb.virtual.JvmGcPausesTable;

import static org.apache.cassandra.auth.CassandraRoleManager.DEFAULT_SUPERUSER_NAME;
import static org.apache.cassandra.auth.CassandraRoleManager.DEFAULT_SUPERUSER_PASSWORD;
import static org.apache.cassandra.distributed.api.Feature.GOSSIP;
import static org.apache.cassandra.distributed.api.Feature.NATIVE_PROTOCOL;
import static org.apache.cassandra.distributed.api.Feature.NETWORK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.withSession;

/**
 * The GC pauses table on a cluster of two nodes with PasswordAuthenticator and CassandraAuthorizer on, read
 * through the Java driver: who may read it on each node, grants on it by name, and the step for moving back.
 */
public class JvmGcPausesAuthTest extends TestBaseImpl
{
    private static final String TABLE = "system_views." + JvmGcPausesTable.TABLE_NAME;
    private static final String RESOURCE = "<table " + TABLE + '>';
    private static final String PASSWORD = "secret";
    private static Cluster cluster;

    @BeforeClass
    public static void startCluster() throws IOException
    {
        cluster = init(Cluster.build(2)
                              .withConfig(config -> config.with(GOSSIP, NETWORK, NATIVE_PROTOCOL)
                                                          .set("authenticator", "PasswordAuthenticator")
                                                          .set("authorizer", "CassandraAuthorizer")
                                                          .set("permissions_validity", "0ms")
                                                          .set("roles_validity", "0ms"))
                              .start());
        for (IInvokableInstance node : cluster)
            Auth.waitForExistingRoles(node);
    }

    @AfterClass
    public static void closeCluster()
    {
        if (cluster != null)
            cluster.close();
    }

    @Test
    public void testGrantsAndRefusalsOnEachNode()
    {
        asSuperuser(session -> {
            createLoginRole(session, "on_table");
            session.execute("GRANT SELECT ON " + TABLE + " TO on_table");
            createLoginRole(session, "on_all_tables");
            session.execute("GRANT SELECT ON ALL TABLES IN KEYSPACE system_views TO on_all_tables");
            createLoginRole(session, "on_keyspace");
            session.execute("GRANT SELECT ON KEYSPACE system_views TO on_keyspace");
            createLoginRole(session, "on_all_keyspaces");
            session.execute("GRANT SELECT ON ALL KEYSPACES TO on_all_keyspaces");
            createLoginRole(session, "on_other_table");
            session.execute("GRANT SELECT ON system_views.settings TO on_other_table");
            createLoginRole(session, "no_grant");
        });

        for (IInvokableInstance node : cluster)
        {
            withSession(node, DEFAULT_SUPERUSER_NAME, DEFAULT_SUPERUSER_PASSWORD, JvmGcPausesAuthTest::assertReads);
            for (String role : new String[]{ "on_table", "on_all_tables", "on_keyspace" })
                withSession(node, role, PASSWORD, JvmGcPausesAuthTest::assertReads);
            for (String role : new String[]{ "on_all_keyspaces", "on_other_table", "no_grant" })
                withSession(node, role, PASSWORD, session -> assertRefused(session, role));
        }

        asSuperuser(session -> {
            createLoginRole(session, "granted_by_name");
            session.execute("GRANT SELECT ON " + TABLE + " TO granted_by_name");
            assertThat(permissionsOf(session, "granted_by_name")).containsExactly(RESOURCE + " SELECT");
        });
        for (IInvokableInstance node : cluster)
            withSession(node, "granted_by_name", PASSWORD, JvmGcPausesAuthTest::assertReads);

        asSuperuser(session -> {
            session.execute("REVOKE SELECT ON " + TABLE + " FROM granted_by_name");
            assertThat(permissionsOf(session, "granted_by_name")).isEmpty();
        });
        for (IInvokableInstance node : cluster)
            withSession(node, "granted_by_name", PASSWORD, session -> assertRefused(session, "granted_by_name"));
    }

    @Test
    public void testTheStepForMovingBackRemovesEveryGrantOnTheTable()
    {
        asSuperuser(session -> {
            createLoginRole(session, "before_moving_back");
            session.execute("GRANT SELECT ON " + TABLE + " TO before_moving_back");
        });

        // The two statements of the step, sent as a superuser to a node that has the table.
        withSession(cluster.get(2), DEFAULT_SUPERUSER_NAME, DEFAULT_SUPERUSER_PASSWORD, session -> {
            List<String> listed = new ArrayList<>();
            for (Row row : session.execute("LIST ALL PERMISSIONS ON " + TABLE + " NORECURSIVE"))
                listed.add(row.getString("role"));
            assertThat(listed).as("the roles the listing shows before the revoke").contains("before_moving_back");

            for (String role : listed)
                session.execute("REVOKE ALL PERMISSIONS ON " + TABLE + " FROM " + role);

            assertThat(session.execute("LIST ALL PERMISSIONS ON " + TABLE + " NORECURSIVE").all())
                .as("the listing after the revoke").isEmpty();
        });
    }

    private static void createLoginRole(Session session, String role)
    {
        session.execute("CREATE ROLE " + role + " WITH LOGIN = true AND PASSWORD = '" + PASSWORD + '\'');
    }

    private static void asSuperuser(Consumer<Session> body)
    {
        withSession(cluster.get(1), DEFAULT_SUPERUSER_NAME, DEFAULT_SUPERUSER_PASSWORD, body);
    }

    /** The read returns the one row of the node, keyed local. */
    private static void assertReads(Session session)
    {
        List<Row> rows = session.execute("SELECT key FROM " + TABLE).all();
        assertThat(rows).as("the rows of %s", TABLE).hasSize(1);
        assertThat(rows.get(0).getString("key")).isEqualTo("local");
    }

    private static void assertRefused(Session session, String role)
    {
        assertThatThrownBy(() -> session.execute("SELECT * FROM " + TABLE))
            .as("a read of %s by %s", TABLE, role)
            .isInstanceOf(UnauthorizedException.class)
            .hasMessageContaining("User " + role + " has no SELECT permission on " + RESOURCE + " or any of its parents");
    }

    private static List<String> permissionsOf(Session session, String role)
    {
        List<String> permissions = new ArrayList<>();
        for (Row row : session.execute("LIST ALL PERMISSIONS ON " + TABLE + " NORECURSIVE"))
        {
            if (role.equals(row.getString("role")))
                permissions.add(row.getString("resource") + ' ' + row.getString("permission"));
        }
        return permissions;
    }
}

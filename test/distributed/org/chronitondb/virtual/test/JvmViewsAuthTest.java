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
import com.datastax.driver.core.exceptions.AuthenticationException;
import com.datastax.driver.core.exceptions.NoHostAvailableException;
import com.datastax.driver.core.exceptions.UnauthorizedException;
import org.apache.cassandra.distributed.Cluster;
import org.apache.cassandra.distributed.api.IInvokableInstance;
import org.apache.cassandra.distributed.test.TestBaseImpl;
import org.apache.cassandra.distributed.util.Auth;

import static org.apache.cassandra.auth.CassandraRoleManager.DEFAULT_SUPERUSER_NAME;
import static org.apache.cassandra.auth.CassandraRoleManager.DEFAULT_SUPERUSER_PASSWORD;
import static org.apache.cassandra.distributed.api.Feature.GOSSIP;
import static org.apache.cassandra.distributed.api.Feature.NATIVE_PROTOCOL;
import static org.apache.cassandra.distributed.api.Feature.NETWORK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.COLLECTORS;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.POOLS;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.withSession;

/**
 * Both views on a cluster of two nodes with PasswordAuthenticator and CassandraAuthorizer on, read through the native
 * protocol with the Java driver. A role reads a view with the grants of a table of system_views and with no other,
 * on each node, and a grant or a revoke that names a view acts as it does on any table of system_views.
 */
public class JvmViewsAuthTest extends TestBaseImpl
{
    private static final String PASSWORD = "secret";
    private static final String[] VIEWS = { POOLS, COLLECTORS };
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
    public void testReadNeedsTheGrantsOfATableOfSystemViews()
    {
        asSuperuser(session -> {
            session.execute("CREATE ROLE on_pools WITH LOGIN = true AND PASSWORD = '" + PASSWORD + '\'');
            session.execute("GRANT SELECT ON " + POOLS + " TO on_pools");
            session.execute("CREATE ROLE on_collectors WITH LOGIN = true AND PASSWORD = '" + PASSWORD + '\'');
            session.execute("GRANT SELECT ON " + COLLECTORS + " TO on_collectors");
            session.execute("CREATE ROLE on_keyspace WITH LOGIN = true AND PASSWORD = '" + PASSWORD + '\'');
            session.execute("GRANT SELECT ON KEYSPACE system_views TO on_keyspace");
            session.execute("CREATE ROLE on_all_keyspaces WITH LOGIN = true AND PASSWORD = '" + PASSWORD + '\'');
            session.execute("GRANT SELECT ON ALL KEYSPACES TO on_all_keyspaces");
            session.execute("CREATE ROLE no_grant WITH LOGIN = true AND PASSWORD = '" + PASSWORD + '\'');
            session.execute("CREATE ROLE inherits WITH LOGIN = true AND PASSWORD = '" + PASSWORD + '\'');
            session.execute("GRANT on_pools TO inherits");
        });

        for (IInvokableInstance node : cluster)
        {
            withSession(node, DEFAULT_SUPERUSER_NAME, DEFAULT_SUPERUSER_PASSWORD, session -> {
                assertReads(session, POOLS);
                assertReads(session, COLLECTORS);
            });
            withSession(node, "on_pools", PASSWORD, session -> {
                assertReads(session, POOLS);
                assertRefused(session, "on_pools", COLLECTORS);
            });
            withSession(node, "inherits", PASSWORD, session -> {
                assertReads(session, POOLS);
                assertRefused(session, "inherits", COLLECTORS);
            });
            withSession(node, "on_collectors", PASSWORD, session -> {
                assertReads(session, COLLECTORS);
                assertRefused(session, "on_collectors", POOLS);
            });
            withSession(node, "on_keyspace", PASSWORD, session -> {
                assertReads(session, POOLS);
                assertReads(session, COLLECTORS);
            });
            withSession(node, "on_all_keyspaces", PASSWORD, session -> {
                assertRefused(session, "on_all_keyspaces", POOLS);
                assertRefused(session, "on_all_keyspaces", COLLECTORS);
            });
            withSession(node, "no_grant", PASSWORD, session -> {
                assertRefused(session, "no_grant", POOLS);
                assertRefused(session, "no_grant", COLLECTORS);
            });
        }

        // A client with no credentials, or with a wrong password, reaches no view.
        assertThatThrownBy(() -> withSession(cluster.get(1), session -> session.execute("SELECT * FROM " + POOLS)))
            .isInstanceOfAny(AuthenticationException.class, NoHostAvailableException.class);
        assertThatThrownBy(() -> withSession(cluster.get(2), "on_pools", "wrong", session -> session.execute("SELECT * FROM " + POOLS)))
            .isInstanceOf(AuthenticationException.class);
    }

    @Test
    public void testGrantAndRevokeOnEachViewByName()
    {
        asSuperuser(session -> session.execute("CREATE ROLE granted WITH LOGIN = true AND PASSWORD = '" + PASSWORD + '\''));
        for (String view : VIEWS)
        {
            String resource = "<table " + view + '>';
            asSuperuser(session -> {
                session.execute("GRANT SELECT ON " + view + " TO granted");
                session.execute("GRANT AUTHORIZE ON " + view + " TO granted");
                assertThat(permissionsOf(session, "granted", "LIST ALL PERMISSIONS ON " + view + " NORECURSIVE"))
                    .containsExactlyInAnyOrder(resource + " SELECT", resource + " AUTHORIZE");
            });
            for (IInvokableInstance node : cluster)
                withSession(node, "granted", PASSWORD, session -> assertReads(session, view));

            // A role that holds AUTHORIZE on a view grants SELECT on it to another role.
            asSuperuser(session -> session.execute("CREATE ROLE second WITH LOGIN = true AND PASSWORD = '" + PASSWORD + '\''));
            withSession(cluster.get(2), "granted", PASSWORD, session -> session.execute("GRANT SELECT ON " + view + " TO second"));
            withSession(cluster.get(1), "second", PASSWORD, session -> assertReads(session, view));

            asSuperuser(session -> {
                session.execute("REVOKE ALL PERMISSIONS ON " + view + " FROM granted");
                session.execute("DROP ROLE second");
                assertThat(permissionsOf(session, "granted", "LIST ALL PERMISSIONS ON " + view + " NORECURSIVE")).isEmpty();
            });
            for (IInvokableInstance node : cluster)
                withSession(node, "granted", PASSWORD, session -> assertRefused(session, "granted", view));
        }
    }

    @Test
    public void testGrantOnAViewOutlivesARestartOfTheNode() throws Exception
    {
        asSuperuser(session -> {
            session.execute("CREATE ROLE kept WITH LOGIN = true AND PASSWORD = '" + PASSWORD + '\'');
            session.execute("GRANT SELECT ON " + POOLS + " TO kept");
            session.execute("GRANT SELECT ON " + COLLECTORS + " TO kept");
            session.execute("CREATE ROLE unkept WITH LOGIN = true AND PASSWORD = '" + PASSWORD + '\'');
        });

        IInvokableInstance node = cluster.get(2);
        node.shutdown().get();
        node.startup();
        Auth.waitForExistingRoles(node);

        withSession(node, "kept", PASSWORD, session -> {
            assertReads(session, POOLS);
            assertReads(session, COLLECTORS);
        });
        withSession(node, "unkept", PASSWORD, session -> {
            assertRefused(session, "unkept", POOLS);
            assertRefused(session, "unkept", COLLECTORS);
        });
    }

    private static void asSuperuser(Consumer<Session> body)
    {
        withSession(cluster.get(1), DEFAULT_SUPERUSER_NAME, DEFAULT_SUPERUSER_PASSWORD, body);
    }

    private static void assertReads(Session session, String view)
    {
        assertThat(session.execute("SELECT * FROM " + view).all()).as("the rows of %s", view).isNotEmpty();
    }

    private static void assertRefused(Session session, String role, String view)
    {
        assertThatThrownBy(() -> session.execute("SELECT * FROM " + view))
            .as("a read of %s by %s", view, role)
            .isInstanceOf(UnauthorizedException.class)
            .hasMessageContaining("User " + role + " has no SELECT permission on <table " + view + "> or any of its parents");
    }

    private static List<String> permissionsOf(Session session, String role, String listing)
    {
        List<String> permissions = new ArrayList<>();
        for (Row row : session.execute(listing))
        {
            if (role.equals(row.getString("role")))
                permissions.add(row.getString("resource") + ' ' + row.getString("permission"));
        }
        return permissions;
    }
}

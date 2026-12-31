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


package org.chronitondb.virtual;

import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

import com.datastax.driver.core.exceptions.UnauthorizedException;
import org.apache.cassandra.ServerTestUtils;
import org.apache.cassandra.config.DatabaseDescriptor;
import org.apache.cassandra.cql3.CQLTester;
import org.apache.cassandra.service.CassandraDaemon;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Who may read the garbage collection pauses table on a node whose authorizer requires authorization.
 */
public class JvmGcPausesPermissionsTest extends CQLTester
{
    private static final String TABLE = "system_views." + JvmGcPausesTable.TABLE_NAME;
    private static final String TABLE_RESOURCE = "<table " + TABLE + '>';
    private static final String PASSWORD = "secret";
    private static final String[] ROLES = { "on_table", "on_all_tables", "on_keyspace", "on_all_keyspaces", "on_other_table", "no_grant" };

    @BeforeClass
    public static void setUpClass()
    {
        ServerTestUtils.daemonInitialization();
        DatabaseDescriptor.setPermissionsValidity(0);
        DatabaseDescriptor.setRolesValidity(0);
        CQLTester.setUpClass();
        requireAuthentication();
        requireNetwork();
        CassandraDaemon.getInstanceForTesting().setupVirtualKeyspaces();
    }

    @After
    public void dropRoles()
    {
        useSuperUser();
        for (String role : ROLES)
            executeNet("DROP ROLE IF EXISTS " + role);
    }

    @Test
    public void testReadNeedsTheGrantsOfATableOfSystemViews()
    {
        useSuperUser();
        assertThat(executeNet("SELECT * FROM " + TABLE).all()).hasSize(1);

        createRole("on_table");
        executeNet("GRANT SELECT ON " + TABLE + " TO on_table");
        createRole("on_all_tables");
        executeNet("GRANT SELECT ON ALL TABLES IN KEYSPACE system_views TO on_all_tables");
        createRole("on_keyspace");
        executeNet("GRANT SELECT ON KEYSPACE system_views TO on_keyspace");
        createRole("on_all_keyspaces");
        executeNet("GRANT SELECT ON ALL KEYSPACES TO on_all_keyspaces");
        createRole("on_other_table");
        executeNet("GRANT SELECT ON system_views.settings TO on_other_table");
        createRole("no_grant");

        for (String role : new String[]{ "on_table", "on_all_tables", "on_keyspace" })
        {
            useUser(role, PASSWORD);
            assertThat(executeNet("SELECT * FROM " + TABLE).all()).as("the rows that %s reads", role).hasSize(1);
        }
        for (String role : new String[]{ "on_all_keyspaces", "on_other_table", "no_grant" })
        {
            useUser(role, PASSWORD);
            assertThatThrownBy(() -> executeNet("SELECT * FROM " + TABLE))
                .as("the read of %s", role)
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("User " + role + " has no SELECT permission on " + TABLE_RESOURCE);
        }
    }

    private void createRole(String role)
    {
        executeNet("CREATE ROLE " + role + " WITH LOGIN = true AND PASSWORD = '" + PASSWORD + '\'');
    }
}

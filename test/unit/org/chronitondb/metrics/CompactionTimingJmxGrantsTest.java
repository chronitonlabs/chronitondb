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

import java.nio.file.Paths;
import java.rmi.server.RMISocketFactory;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import javax.management.MBeanServerConnection;
import javax.management.ObjectName;
import javax.management.remote.JMXConnector;
import javax.management.remote.JMXConnectorFactory;

import org.junit.BeforeClass;
import org.junit.Test;

import com.datastax.driver.core.Row;

import org.apache.cassandra.auth.AuthKeyspace;
import org.apache.cassandra.auth.AuthTestUtils;
import org.apache.cassandra.auth.jmx.AuthorizationProxy;
import org.apache.cassandra.config.DatabaseDescriptor;
import org.apache.cassandra.cql3.CQLTester;
import org.apache.cassandra.cql3.QueryProcessor;
import org.apache.cassandra.schema.SchemaTestUtil;
import org.apache.cassandra.service.StorageService;

import static org.apache.cassandra.config.CassandraRelevantProperties.CASSANDRA_JMX_AUTHORIZER;
import static org.apache.cassandra.config.CassandraRelevantProperties.CASSANDRA_JMX_REMOTE_LOGIN_CONFIG;
import static org.apache.cassandra.config.CassandraRelevantProperties.COM_SUN_MANAGEMENT_JMXREMOTE_AUTHENTICATE;
import static org.apache.cassandra.config.CassandraRelevantProperties.JAVA_SECURITY_AUTH_LOGIN_CONFIG;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.chronitondb.metrics.CompactionTimingMetricsTest.indexMBean;
import static org.chronitondb.metrics.CompactionTimingMetricsTest.tableMBean;

/**
 * Which grant a role that is no superuser needs to query the MBeans of a keyspace by a pattern, on a node where the
 * JMX authorisation of Apache Cassandra is on and every grant is a statement of CQL.
 */
public class CompactionTimingJmxGrantsTest extends CQLTester
{
    /** Worked out at each run, so no password is written in the test. */
    private static final String PASSWORD = UUID.randomUUID().toString();
    private static final String ROLE = "compaction_timing_reader";
    private static final String ACCESS_DENIED = "Access Denied";
    /** The pattern of the grant in the upgrade step of the news file, and the resource a listing shows for it. */
    private static final String DOMAIN_PATTERN = "org.chronitondb.metrics:*";
    /** A pattern with a wildcard in its domain that matches only the MBeans of the project, as the news file names it. */
    private static final String WILDCARD_DOMAIN_PATTERN = "org.chronitondb.*:*";
    private static final String CREATE_KEYSPACE = "CREATE KEYSPACE %s WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 1}";
    private static final String INDEX = "by_v";
    private static final String VIEW = "by_v_view";

    /** The role manager of {@code CQLTester.requireAuthentication}, whose setup writes the default superuser. */
    private static class RoleManager extends AuthTestUtils.LocalCassandraRoleManager
    {
        @Override
        public void setup()
        {
            loadRoleStatement();
            loadIdentityStatement();
            QueryProcessor.executeInternal(createDefaultRoleQuery());
        }
    }

    /**
     * Sets up password login and the authorisers, then starts the storage service, the native protocol and a JMX
     * server that logs in and authorises as a node with password login on JMX does.
     */
    @BeforeClass
    public static void setUpPasswordLoginAndRoleGrants() throws Exception
    {
        DatabaseDescriptor.setMaterializedViewsEnabled(true);
        DatabaseDescriptor.setAuthenticator(new AuthTestUtils.LocalPasswordAuthenticator());
        DatabaseDescriptor.setAuthorizer(new AuthTestUtils.LocalCassandraAuthorizer());
        DatabaseDescriptor.setNetworkAuthorizer(new AuthTestUtils.LocalCassandraNetworkAuthorizer());
        DatabaseDescriptor.setCIDRAuthorizer(new AuthTestUtils.LocalCassandraCIDRAuthorizer());
        // The role manager reads which options the authenticator supports, so it is built after it.
        DatabaseDescriptor.setRoleManager(new RoleManager());
        SchemaTestUtil.addOrUpdateKeyspace(AuthKeyspace.metadata(), true);
        StorageService.instance.doAuthSetup(false);
        assertThat(StorageService.instance.isAuthSetupComplete()).as("the auth setup is complete").isTrue();

        requireNetwork();

        // The authorisation then reads the grants of the role at each call, so a grant counts from the next call on.
        DatabaseDescriptor.setPermissionsValidity(0);
        COM_SUN_MANAGEMENT_JMXREMOTE_AUTHENTICATE.setBoolean(true);
        JAVA_SECURITY_AUTH_LOGIN_CONFIG.setString(Paths.get("conf", "cassandra-jaas.config").toAbsolutePath().toString());
        CASSANDRA_JMX_REMOTE_LOGIN_CONFIG.setString("CassandraLogin");
        CASSANDRA_JMX_AUTHORIZER.setString(AuthorizationProxy.class.getName());
        startJMXServer();
        CompactionTimingMetricsTest.stopBackgroundCompaction();
    }

    @Test
    public void testPatternQueryNeedsAGrantOnTheNewDomain() throws Throwable
    {
        useSuperUser();
        String keyspace = createKeyspace(CREATE_KEYSPACE);
        executeNet(String.format("CREATE ROLE %s WITH PASSWORD = '%s' AND LOGIN = true AND SUPERUSER = false", ROLE, PASSWORD));
        try (JMXConnector connector = connect(ROLE))
        {
            executeNet(String.format("GRANT DESCRIBE ON MBEAN 'org.apache.cassandra.*:*' TO %s", ROLE));
            MBeanServerConnection connection = connector.getMBeanServerConnection();
            ObjectName pattern = new ObjectName("*:keyspace=" + keyspace + ",*");

            assertThat(connection.queryNames(pattern, null)).as("names of the keyspace without a table").isNotEmpty();
            String keyspaceGrant = String.format("GRANT DESCRIBE ON MBEAN 'org.chronitondb.metrics:keyspace=%s,*' TO %s", keyspace, ROLE);
            assertThatThrownBy(() -> executeNet(keyspaceGrant)).as("the grant on the keyspace pattern without a table")
                                                              .hasMessageContaining("doesn't exist");

            String table = createTable(keyspace, "CREATE TABLE %s (k int PRIMARY KEY, v int)");
            assertThatThrownBy(() -> connection.queryNames(pattern, null)).as("the query after the table is created")
                                                                         .isInstanceOf(SecurityException.class)
                                                                         .hasMessage(ACCESS_DENIED);

            executeNet(String.format("GRANT DESCRIBE ON MBEAN '%s' TO %s", DOMAIN_PATTERN, ROLE));
            Set<ObjectName> names = connection.queryNames(pattern, null);
            assertThat(names).as("names of the keyspace after the grant on the domain of the project")
                             .contains(tableMBean(keyspace, table, "CompactionTime"), tableMBean(keyspace, table, "CompactionTotalTime"));

            executeNet(keyspaceGrant);
        }
        finally
        {
            useSuperUser();
            executeNet("DROP ROLE IF EXISTS " + ROLE);
        }
    }

    /**
     * The statements that the upgrade step and the moving back step of the news file give, run in their forms: the
     * grant on the pattern of the domain with {@code ON MBEANS}, the listing that shows it as a row, and the revoke
     * of that row with {@code ON MBEAN}, after which the node refuses the query by a pattern again.
     */
    @Test
    public void testGrantListAndRevokeOfTheNewsFileRunOnTheNewDomain() throws Throwable
    {
        assertGrantListAndRevokeOfTheNewsFile(DOMAIN_PATTERN);
    }

    /**
     * The same statements for a pattern with a wildcard in its domain that matches only the MBeans of the project,
     * which the moving back step of the news file names beside the pattern of the domain.
     */
    @Test
    public void testGrantListAndRevokeOfTheNewsFileRunOnAWildcardDomain() throws Throwable
    {
        assertGrantListAndRevokeOfTheNewsFile(WILDCARD_DOMAIN_PATTERN);
    }

    /**
     * The grant on the name of the MBean of a table, as the moving back step of the news file and the reference page
     * describe it: a drop of the table leaves the grant in place, its revoke is refused while no MBean has the name,
     * and the grant covers a table created again under the same name.
     */
    @Test
    public void testGrantOnTheMBeanOfATableOutlivesItsDrop() throws Throwable
    {
        useSuperUser();
        String keyspace = createKeyspace(CREATE_KEYSPACE);
        String table = createTable(keyspace, "CREATE TABLE %s (k int PRIMARY KEY, v int)");
        assertGrantOutlivesTheDrop("table",
                                   tableMBean(keyspace, table, "CompactionTime"),
                                   tableMBean(keyspace, table, "CompactionTime"),
                                   String.format("DROP TABLE %s.%s", keyspace, table),
                                   String.format("CREATE TABLE %s.%s (k int PRIMARY KEY, v int)", keyspace, table));
    }

    /** The same for the name of the MBean of the table of an index. */
    @Test
    public void testGrantOnTheMBeanOfAnIndexOutlivesItsDrop() throws Throwable
    {
        useSuperUser();
        String keyspace = createKeyspace(CREATE_KEYSPACE);
        String table = createTable(keyspace, "CREATE TABLE %s (k int PRIMARY KEY, v int)");
        String createIndex = String.format("CREATE INDEX %s ON %s.%s (v) %s", INDEX, keyspace, table, CompactionTimingMetricsTest.LEGACY_INDEX);
        schemaChange(createIndex);
        assertGrantOutlivesTheDrop("index",
                                   indexMBean(keyspace, table, INDEX, "CompactionTime"),
                                   indexMBean(keyspace, table, INDEX, "CompactionTime"),
                                   String.format("DROP INDEX %s.%s", keyspace, INDEX),
                                   createIndex);
    }

    /** The same for the name of the MBean of a materialized view. */
    @Test
    public void testGrantOnTheMBeanOfAViewOutlivesItsDrop() throws Throwable
    {
        useSuperUser();
        String keyspace = createKeyspace(CREATE_KEYSPACE);
        String table = createTable(keyspace, "CREATE TABLE %s (k int PRIMARY KEY, v int)");
        String createView = String.format("CREATE MATERIALIZED VIEW %s.%s AS SELECT k, v FROM %s.%s WHERE k IS NOT NULL AND v IS NOT NULL PRIMARY KEY (v, k)",
                                          keyspace, VIEW, keyspace, table);
        schemaChange(createView);
        assertGrantOutlivesTheDrop("materialized view",
                                   tableMBean(keyspace, VIEW, "CompactionTime"),
                                   tableMBean(keyspace, VIEW, "CompactionTime"),
                                   String.format("DROP MATERIALIZED VIEW %s.%s", keyspace, VIEW),
                                   createView);
    }

    /** The same for the pattern of the MBeans of a keyspace, which covers a keyspace created again with a table. */
    @Test
    public void testGrantOnTheMBeansOfAKeyspaceOutlivesItsDrop() throws Throwable
    {
        useSuperUser();
        String keyspace = createKeyspace(CREATE_KEYSPACE);
        String table = createTable(keyspace, "CREATE TABLE %s (k int PRIMARY KEY, v int)");
        assertGrantOutlivesTheDrop("keyspace",
                                   new ObjectName("org.chronitondb.metrics:keyspace=" + keyspace + ",*"),
                                   tableMBean(keyspace, table, "CompactionTime"),
                                   "DROP KEYSPACE " + keyspace,
                                   String.format(CREATE_KEYSPACE, keyspace),
                                   String.format("CREATE TABLE %s.%s (k int PRIMARY KEY, v int)", keyspace, table));
    }

    /**
     * Runs the statements of the news file on the pattern: the grant with {@code ON MBEANS}, the listing that shows
     * it as a row, and the revoke of that row with {@code ON MBEAN}, after which the node refuses the query by a
     * pattern again.
     */
    private void assertGrantListAndRevokeOfTheNewsFile(String granted) throws Throwable
    {
        String resource = "<mbean " + granted + '>';
        useSuperUser();
        String keyspace = createKeyspace(CREATE_KEYSPACE);
        String table = createTable(keyspace, "CREATE TABLE %s (k int PRIMARY KEY, v int)");
        executeNet(String.format("CREATE ROLE %s WITH PASSWORD = '%s' AND LOGIN = true AND SUPERUSER = false", ROLE, PASSWORD));
        try (JMXConnector connector = connect(ROLE))
        {
            executeNet(String.format("GRANT DESCRIBE ON MBEAN 'org.apache.cassandra.*:*' TO %s", ROLE));
            MBeanServerConnection connection = connector.getMBeanServerConnection();
            ObjectName pattern = new ObjectName("*:keyspace=" + keyspace + ",*");
            assertThatThrownBy(() -> connection.queryNames(pattern, null)).as("the query before the grant on %s", granted)
                                                                         .isInstanceOf(SecurityException.class)
                                                                         .hasMessage(ACCESS_DENIED);

            executeNet(String.format("GRANT DESCRIBE ON MBEANS '%s' TO %s", granted, ROLE));
            assertThat(connection.queryNames(pattern, null)).as("names of the keyspace after the grant on %s", granted)
                                                            .contains(tableMBean(keyspace, table, "CompactionTime"),
                                                                      tableMBean(keyspace, table, "CompactionTotalTime"));
            assertThat(rowsOfTheRole()).as("rows of the role in the listing after the grant on %s", granted)
                                       .anySatisfy(row -> {
                                           assertThat(row.getString("resource")).isEqualTo(resource);
                                           assertThat(row.getString("permission")).isEqualTo("DESCRIBE");
                                       });

            executeNet(String.format("REVOKE DESCRIBE ON MBEAN '%s' FROM %s", granted, ROLE));
            assertThat(rowsOfTheRole()).as("rows of the role in the listing after the revoke on %s", granted)
                                       .noneSatisfy(row -> assertThat(row.getString("resource")).isEqualTo(resource));
            assertThatThrownBy(() -> connection.queryNames(pattern, null)).as("the query after the revoke on %s", granted)
                                                                         .isInstanceOf(SecurityException.class)
                                                                         .hasMessage(ACCESS_DENIED);
        }
        finally
        {
            useSuperUser();
            executeNet("DROP ROLE IF EXISTS " + ROLE);
        }
    }

    /**
     * Grants {@code SELECT} on the name or the pattern and reads the count of the timer as the role, then runs the
     * drop. The listing keeps the row of the grant and its revoke is refused while no MBean matches it. After the
     * statements that create the object again under the same names, the role reads the count of the new timer.
     */
    private void assertGrantOutlivesTheDrop(String object, ObjectName granted, ObjectName timer, String drop, String... createAgain) throws Throwable
    {
        // The listing shows a name in its canonical form, whose keys are in alphabetical order.
        String grantedName = granted.getCanonicalName();
        String resource = "<mbean " + grantedName + '>';
        executeNet(String.format("CREATE ROLE %s WITH PASSWORD = '%s' AND LOGIN = true AND SUPERUSER = false", ROLE, PASSWORD));
        try (JMXConnector connector = connect(ROLE))
        {
            MBeanServerConnection connection = connector.getMBeanServerConnection();
            executeNet(String.format("GRANT SELECT ON MBEAN '%s' TO %s", grantedName, ROLE));
            assertThat(connection.getAttribute(timer, "Count")).as("the count of the timer of the %s after the grant", object)
                                                              .isEqualTo(0L);

            schemaChange(drop);
            assertThat(rowsOfTheRole()).as("rows of the role in the listing after the drop of the %s", object)
                                       .anySatisfy(row -> {
                                           assertThat(row.getString("resource")).isEqualTo(resource);
                                           assertThat(row.getString("permission")).isEqualTo("SELECT");
                                       });
            String revoke = String.format("REVOKE SELECT ON MBEAN '%s' FROM %s", grantedName, ROLE);
            assertThatThrownBy(() -> executeNet(revoke)).as("the revoke after the drop of the %s", object)
                                                        .hasMessageContaining("doesn't exist");

            for (String statement : createAgain)
                schemaChange(statement);
            assertThat(connection.getAttribute(timer, "Count")).as("the count of the timer of the %s created again", object)
                                                              .isEqualTo(0L);
        }
        finally
        {
            useSuperUser();
            executeNet("DROP ROLE IF EXISTS " + ROLE);
        }
    }

    /** The rows of the role in the listing {@code LIST ALL PERMISSIONS}, run as a superuser. */
    private List<Row> rowsOfTheRole() throws Throwable
    {
        useSuperUser();
        return executeNet("LIST ALL PERMISSIONS").all().stream()
                                                 .filter(row -> ROLE.equals(row.getString("role")))
                                                 .collect(Collectors.toList());
    }

    private static JMXConnector connect(String role) throws Exception
    {
        Map<String, Object> env = new HashMap<>();
        env.put("com.sun.jndi.rmi.factory.socket", RMISocketFactory.getDefaultSocketFactory());
        env.put(JMXConnector.CREDENTIALS, new String[]{ role, PASSWORD });
        return JMXConnectorFactory.connect(getJMXServiceURL(), env);
    }
}

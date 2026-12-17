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

package org.chronitondb.nodetool;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import org.apache.cassandra.auth.AuthKeyspace;
import org.apache.cassandra.auth.AuthTestUtils;
import org.apache.cassandra.auth.jmx.AuthorizationProxy;
import org.apache.cassandra.config.DatabaseDescriptor;
import org.apache.cassandra.cql3.CQLTester;
import org.apache.cassandra.cql3.QueryProcessor;
import org.apache.cassandra.locator.DynamicEndpointSnitch;
import org.apache.cassandra.locator.IEndpointSnitch;
import org.apache.cassandra.locator.InetAddressAndPort;
import org.apache.cassandra.schema.SchemaTestUtil;
import org.apache.cassandra.service.StorageService;
import org.apache.cassandra.tools.NodeProbe;
import org.apache.cassandra.tools.Output;

import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static org.apache.cassandra.config.CassandraRelevantProperties.CASSANDRA_JMX_AUTHORIZER;
import static org.apache.cassandra.config.CassandraRelevantProperties.CASSANDRA_JMX_REMOTE_LOGIN_CONFIG;
import static org.apache.cassandra.config.CassandraRelevantProperties.COM_SUN_MANAGEMENT_JMXREMOTE_AUTHENTICATE;
import static org.apache.cassandra.config.CassandraRelevantProperties.JAVA_SECURITY_AUTH_LOGIN_CONFIG;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The command run through a real {@code NodeProbe} as roles made and granted in CQL, on a node with password login
 * and the authoriser that reads the grants of a role, behind the JMX login module and the authorisation proxy of
 * Apache Cassandra. The four permissions are those of {@link DynamicSnitchScoresJmxGrantsTest#FOUR}.
 */
public class DynamicSnitchScoresRoleGrantsTest extends CQLTester
{
    /** Worked out at each run, so no password is written in the test. */
    private static final String PASSWORD = UUID.randomUUID().toString();
    private static final String ALL_FOUR = "snitch_scores_all_four";
    private static final String ACCESS_DENIED = "Access Denied";

    private static IEndpointSnitch snitchBefore;
    private static int updateIntervalBefore;
    private static int resetIntervalBefore;
    private static double badnessThresholdBefore;

    private final List<String> rolesMade = new ArrayList<>();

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
     * Sets up password login and the authorisers once, through the call with which a node completes its auth setup,
     * then starts the storage service, the native protocol and a JMX server that logs in and authorises as a node
     * with password login on JMX does.
     */
    @BeforeClass
    public static void setUpPasswordLoginAndRoleGrants() throws Exception
    {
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
        snitchBefore = DatabaseDescriptor.getEndpointSnitch();
        updateIntervalBefore = DatabaseDescriptor.getDynamicUpdateInterval();
        resetIntervalBefore = DatabaseDescriptor.getDynamicResetInterval();
        badnessThresholdBefore = DatabaseDescriptor.getDynamicBadnessThreshold();

        COM_SUN_MANAGEMENT_JMXREMOTE_AUTHENTICATE.setBoolean(true);
        JAVA_SECURITY_AUTH_LOGIN_CONFIG.setString(Paths.get("conf", "cassandra-jaas.config").toAbsolutePath().toString());
        CASSANDRA_JMX_REMOTE_LOGIN_CONFIG.setString("CassandraLogin");
        CASSANDRA_JMX_AUTHORIZER.setString(AuthorizationProxy.class.getName());
        startJMXServer();
    }

    @AfterClass
    public static void putTheSnitchBack()
    {
        DynamicSnitchScoresTest.putTheSnitchBack(snitchBefore, updateIntervalBefore, resetIntervalBefore, badnessThresholdBefore);
    }

    /** Builds the dynamic snitch, so its MBean is registered before the first grant on it, and gives it one sample. */
    @Before
    public void dynamicSnitchWithOneSample() throws Exception
    {
        DynamicSnitchScoresTest.newDynamicSnitch();
        DynamicEndpointSnitch snitch = DynamicSnitchScoresTest.snitch();
        snitch.receiveTiming(InetAddressAndPort.getByNameOverrideDefaults("127.0.0.2", 7000), 20, MILLISECONDS);
        snitch.updateScores();
        assertThat(snitch.getScoresWithPort()).containsKey("/127.0.0.2:7000");
    }

    @After
    public void dropTheRolesMade() throws Throwable
    {
        useSuperUser();
        for (String role : rolesMade)
            executeNet("DROP ROLE IF EXISTS " + role);
    }

    /** Makes a role that can log in and is no superuser, and grants it each of the pairs given, all as the superuser. */
    private void makeRole(String role, List<String[]> grants) throws Throwable
    {
        useSuperUser();
        executeNet(String.format("CREATE ROLE %s WITH PASSWORD = '%s' AND LOGIN = true AND SUPERUSER = false", role, PASSWORD));
        rolesMade.add(role);
        for (String[] grant : grants)
            executeNet(String.format("GRANT %s ON MBEAN '%s' TO %s", grant[0], grant[1], role));
    }

    private static NodeProbe connect(String role) throws Exception
    {
        return new NodeProbe(jmxHost, jmxPort, role, PASSWORD);
    }

    private static void run(NodeProbe probe, ByteArrayOutputStream bytes)
    {
        PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        probe.setOutput(new Output(out, out));
        new DynamicSnitchScores().execute(probe);
    }

    /** The name of the role that has every pair but the one left out. */
    private static String roleWithout(String[] left)
    {
        return ("snitch_scores_without_" + left[0] + '_' + left[1].replaceAll("[^A-Za-z]", "_")).toLowerCase();
    }

    @Test
    public void testRoleWithTheFourPermissionsGrantedInCqlRunsTheCommand() throws Throwable
    {
        makeRole(ALL_FOUR, DynamicSnitchScoresJmxGrantsTest.FOUR);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (NodeProbe probe = connect(ALL_FOUR))
        {
            run(probe, bytes);
        }
        List<String> lines = new ArrayList<>();
        for (String line : bytes.toString(StandardCharsets.UTF_8).split("\\R"))
            lines.add(line.stripTrailing());
        assertThat(lines).hasSize(2);
        assertThat(lines.get(0).split(" +")).containsExactly("Endpoint", "Score");
        assertThat(lines.get(1)).matches("127\\.0\\.0\\.2 +[0-9]+\\.[0-9]{8}");
    }

    @Test
    public void testRoleThatLacksOneOfTheFourGrantsIsRefused() throws Throwable
    {
        for (String[] left : DynamicSnitchScoresJmxGrantsTest.FOUR)
        {
            List<String[]> grants = new ArrayList<>(DynamicSnitchScoresJmxGrantsTest.FOUR);
            grants.remove(left);
            makeRole(roleWithout(left), grants);
        }

        for (String[] left : DynamicSnitchScoresJmxGrantsTest.FOUR)
        {
            String role = roleWithout(left);
            // NodeProbe.connect reads the two MBeans of the JVM, so a role without DESCRIBE on either is refused
            // when it connects. A role without SELECT on a snitch MBean connects and is refused in its run.
            boolean refusedAtConnection = "DESCRIBE".equals(left[0]);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            NodeProbe probe = null;
            Throwable connectionRefused = null;
            try
            {
                probe = connect(role);
            }
            catch (Throwable t)
            {
                connectionRefused = t;
            }

            if (refusedAtConnection)
            {
                assertThat(connectionRefused).as("the connection of %s", role).isInstanceOf(SecurityException.class)
                                             .hasMessage(ACCESS_DENIED);
                continue;
            }

            assertThat(connectionRefused).as("the connection of %s", role).isNull();
            Throwable runRefused = null;
            try (NodeProbe connected = probe)
            {
                run(connected, bytes);
            }
            catch (Throwable t)
            {
                runRefused = t;
            }
            assertThat(runRefused).as("the run of %s", role).isInstanceOf(SecurityException.class)
                                  .hasMessage(ACCESS_DENIED);
            assertThat(bytes.size()).as("what the run of %s printed", role).isZero();
        }
    }
}

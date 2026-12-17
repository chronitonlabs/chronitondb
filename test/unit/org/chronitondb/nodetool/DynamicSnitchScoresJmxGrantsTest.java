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
import java.lang.reflect.Field;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import javax.management.remote.JMXConnectorServer;

import com.google.common.collect.ImmutableSet;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import org.apache.cassandra.auth.AuthenticatedUser;
import org.apache.cassandra.auth.IAuthorizer;
import org.apache.cassandra.auth.JMXResource;
import org.apache.cassandra.auth.Permission;
import org.apache.cassandra.auth.RoleResource;
import org.apache.cassandra.auth.StubAuthorizer;
import org.apache.cassandra.auth.jmx.JMXAuthTest;
import org.apache.cassandra.config.DatabaseDescriptor;
import org.apache.cassandra.cql3.CQLTester;
import org.apache.cassandra.locator.DynamicEndpointSnitch;
import org.apache.cassandra.locator.IEndpointSnitch;
import org.apache.cassandra.locator.InetAddressAndPort;
import org.apache.cassandra.tools.NodeProbe;
import org.apache.cassandra.tools.Output;
import org.apache.cassandra.utils.JMXServerUtils;

import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static org.apache.cassandra.config.CassandraRelevantProperties.CASSANDRA_JMX_AUTHORIZER;
import static org.apache.cassandra.config.CassandraRelevantProperties.CASSANDRA_JMX_REMOTE_LOGIN_CONFIG;
import static org.apache.cassandra.config.CassandraRelevantProperties.COM_SUN_MANAGEMENT_JMXREMOTE_AUTHENTICATE;
import static org.apache.cassandra.config.CassandraRelevantProperties.JAVA_SECURITY_AUTH_LOGIN_CONFIG;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The command run through a real {@code NodeProbe} on a JMX server that asks for a login and authorises each call by
 * the permissions of a role that is no superuser, set up as {@code JMXAuthTest} sets up its server.
 */
public class DynamicSnitchScoresJmxGrantsTest extends CQLTester
{
    /** The four pairs of a permission and an MBean a role needs to run the command, as the reference page names them. */
    static final List<String[]> FOUR = Arrays.asList(new String[]{ "DESCRIBE", "java.lang:type=Memory" },
                                                     new String[]{ "DESCRIBE", "java.lang:type=Runtime" },
                                                     new String[]{ "SELECT", "org.apache.cassandra.db:type=EndpointSnitchInfo" },
                                                     new String[]{ "SELECT", "org.apache.cassandra.db:type=DynamicEndpointSnitch" });

    /** The role that the login configuration of the test logs every user in as. */
    private static final RoleResource ROLE = RoleResource.role("test_role");

    private static JMXConnectorServer jmxServer;
    private static int port;

    private static IEndpointSnitch snitchBefore;

    @BeforeClass
    public static void setUpAuthorisedJmx() throws Exception
    {
        // The dynamic snitch works out scores only on a node whose storage service has started.
        requireNetwork();
        snitchBefore = DatabaseDescriptor.getEndpointSnitch();
        IAuthorizer authorizer = new StubAuthorizer();
        Field authorizerField = DatabaseDescriptor.class.getDeclaredField("authorizer");
        authorizerField.setAccessible(true);
        authorizerField.set(null, authorizer);
        DatabaseDescriptor.setPermissionsValidity(0);

        String config = Paths.get(ClassLoader.getSystemResource("auth/cassandra-test-jaas.conf").toURI()).toString();
        COM_SUN_MANAGEMENT_JMXREMOTE_AUTHENTICATE.setBoolean(true);
        JAVA_SECURITY_AUTH_LOGIN_CONFIG.setString(config);
        CASSANDRA_JMX_REMOTE_LOGIN_CONFIG.setString("TestLogin");
        CASSANDRA_JMX_AUTHORIZER.setString(JMXAuthTest.NoSuperUserAuthorizationProxy.class.getName());
        try (ServerSocket free = new ServerSocket(0))
        {
            port = free.getLocalPort();
        }
        jmxServer = JMXServerUtils.createJMXServer(port, "localhost", true);
        jmxServer.start();
    }

    @AfterClass
    public static void stopAuthorisedJmx() throws Exception
    {
        if (jmxServer != null)
            jmxServer.stop();
        DynamicSnitchScoresTest.putTheSnitchBack(snitchBefore, DatabaseDescriptor.getDynamicUpdateInterval(),
                                                 DatabaseDescriptor.getDynamicResetInterval(), DatabaseDescriptor.getDynamicBadnessThreshold());
    }

    @Before
    public void oneSample() throws Exception
    {
        ((StubAuthorizer) DatabaseDescriptor.getAuthorizer()).clear();
        DynamicSnitchScoresTest.newDynamicSnitch();
        DynamicEndpointSnitch snitch = DynamicSnitchScoresTest.snitch();
        snitch.receiveTiming(InetAddressAndPort.getByNameOverrideDefaults("127.0.0.2", 7000), 20, MILLISECONDS);
        snitch.updateScores();
        assertThat(snitch.getScoresWithPort()).containsKey("/127.0.0.2:7000");
    }

    private static void grant(String[] grant)
    {
        DatabaseDescriptor.getAuthorizer().grant(AuthenticatedUser.SYSTEM_USER,
                                                 ImmutableSet.of(Permission.valueOf(grant[0])),
                                                 JMXResource.mbean(grant[1]),
                                                 ROLE);
    }

    /** Connects as the role and runs the command, which prints into the bytes. */
    private static void run(ByteArrayOutputStream bytes) throws Exception
    {
        PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        try (NodeProbe probe = new NodeProbe("localhost", port, "test_role", "any"))
        {
            probe.setOutput(new Output(out, out));
            new DynamicSnitchScores().execute(probe);
        }
    }

    @Test
    public void testRoleWithTheFourPermissionsRunsTheCommand() throws Exception
    {
        for (String[] grant : FOUR)
            grant(grant);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        run(bytes);
        assertThat(bytes.toString(StandardCharsets.UTF_8)).containsPattern("(?m)^127\\.0\\.0\\.2 +[0-9]\\.[0-9]{8} *$");
    }

    @Test
    public void testRoleThatLacksOneOfTheFourIsRefused()
    {
        for (String[] left : FOUR)
        {
            ((StubAuthorizer) DatabaseDescriptor.getAuthorizer()).clear();
            for (String[] grant : FOUR)
            {
                if (grant != left)
                    grant(grant);
            }

            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            Throwable refused = null;
            try
            {
                run(bytes);
            }
            catch (Throwable t)
            {
                refused = t;
            }
            assertThat(refused).as("the run without %s on %s", left[0], left[1]).isInstanceOf(SecurityException.class);
            assertThat(bytes.toString(StandardCharsets.UTF_8)).as("what the run without %s on %s printed", left[0], left[1])
                                                              .doesNotContain("127.0.0.2");
        }
    }
}

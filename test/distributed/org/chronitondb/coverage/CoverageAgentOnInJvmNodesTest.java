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

package org.chronitondb.coverage;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Member;
import java.util.concurrent.ExecutionException;
import java.util.stream.Stream;

import org.junit.Test;

import org.apache.cassandra.cql3.statements.SelectStatement;
import org.apache.cassandra.distributed.Cluster;
import org.apache.cassandra.distributed.api.IInvokableInstance;
import org.apache.cassandra.distributed.test.TestBaseImpl;
import org.apache.cassandra.service.StorageService;

import static org.apache.cassandra.distributed.api.ConsistencyLevel.QUORUM;
import static org.apache.cassandra.distributed.shared.AssertUtils.assertRows;
import static org.apache.cassandra.distributed.shared.AssertUtils.row;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Two in-JVM nodes start, load their classes at the same time, serve writes and reads, and
 * one node restarts. When ant jacoco-run puts the coverage agent on the test JVM, the agent
 * rewrites the classes each node loads in its own class loader, the restarted node's new class
 * loader included, and each such class carries the agent's synthetic members, whose names
 * start with $jacoco. With no agent no class carries them, and the nodes behave the same.
 */
public class CoverageAgentOnInJvmNodesTest extends TestBaseImpl
{
    private static final String AGENT_JAR = "jacocoagent.jar";
    private static final String AGENT_MEMBER = "$jacoco";

    @Test
    public void testNodesServeReadsAndWritesWithTheirClassesInstrumented() throws IOException
    {
        boolean agentOn = coverageAgentOnThisJvm();
        try (Cluster cluster = init(Cluster.build(2).start()))
        {
            cluster.schemaChange(withKeyspace("CREATE TABLE %s.t (k int PRIMARY KEY, v int)"));
            cluster.coordinator(1).execute(withKeyspace("INSERT INTO %s.t (k, v) VALUES (1, 10)"), QUORUM);
            assertRows(cluster.coordinator(2).execute(withKeyspace("SELECT k, v FROM %s.t WHERE k = 1"), QUORUM),
                       row(1, 10));
            for (IInvokableInstance node : cluster)
                assertInstrumented(node, agentOn);

            IInvokableInstance restarted = cluster.get(2);
            restarted.shutdown().get();
            restarted.startup();
            cluster.coordinator(2).execute(withKeyspace("INSERT INTO %s.t (k, v) VALUES (2, 20)"), QUORUM);
            assertRows(cluster.coordinator(1).execute(withKeyspace("SELECT k, v FROM %s.t WHERE k IN (1, 2)"), QUORUM),
                       row(1, 10), row(2, 20));
            assertInstrumented(restarted, agentOn);
        }
        catch (InterruptedException | ExecutionException e)
        {
            throw new AssertionError("node 2 did not shut down", e);
        }
    }

    private static void assertInstrumented(IInvokableInstance node, boolean agentOn)
    {
        int num = node.config().num();
        assertThat(node.callOnInstance(() -> carriesAgentMembers(StorageService.class)))
            .as("node %d, StorageService instrumented, coverage agent on the JVM: %s", num, agentOn)
            .isEqualTo(agentOn);
        assertThat(node.callOnInstance(() -> carriesAgentMembers(SelectStatement.class)))
            .as("node %d, SelectStatement instrumented, coverage agent on the JVM: %s", num, agentOn)
            .isEqualTo(agentOn);
    }

    private static boolean coverageAgentOnThisJvm()
    {
        return ManagementFactory.getRuntimeMXBean()
                                .getInputArguments()
                                .stream()
                                .anyMatch(argument -> argument.startsWith("-javaagent:") && argument.contains(AGENT_JAR));
    }

    private static boolean carriesAgentMembers(Class<?> type)
    {
        return Stream.concat(Stream.of(type.getDeclaredFields()), Stream.of(type.getDeclaredMethods()))
                     .map(Member.class::cast)
                     .anyMatch(member -> member.isSynthetic() && member.getName().startsWith(AGENT_MEMBER));
    }
}

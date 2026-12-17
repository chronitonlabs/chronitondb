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

package org.chronitondb.nodetool.test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import org.apache.cassandra.distributed.Cluster;
import org.apache.cassandra.distributed.api.IInvokableInstance;
import org.apache.cassandra.distributed.api.NodeToolResult;
import org.apache.cassandra.distributed.test.TestBaseImpl;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Two nodes, the first with the dynamic snitch on as the in-JVM tests configure a node, the second started with
 * {@code dynamic_snitch: false}, each asked through its own nodetool.
 */
public class DynamicSnitchScoresNodesTest extends TestBaseImpl
{
    private static final String OFF_LINE = "The dynamic snitch is not enabled on this node";

    private static Cluster cluster;

    @BeforeClass
    public static void startCluster() throws IOException
    {
        cluster = Cluster.build(2)
                         .withConfig(config -> {
                             if (config.num() == 2)
                                 config.set("dynamic_snitch", false);
                         })
                         .start();
    }

    @AfterClass
    public static void closeCluster()
    {
        if (cluster != null)
            cluster.close();
    }

    /** The lines of the standard output, each without the spaces round it. */
    private static List<String> lines(NodeToolResult result)
    {
        List<String> lines = new ArrayList<>();
        for (String line : result.getStdout().split("\\R"))
        {
            if (!line.trim().isEmpty())
                lines.add(line.trim());
        }
        return lines;
    }

    private static NodeToolResult run(IInvokableInstance node, String... args)
    {
        NodeToolResult result = node.nodetoolResult(args);
        assertThat(result.getRc()).as("the exit status of %s on node %s", String.join(" ", args), node.config().num()).isZero();
        return result;
    }

    /**
     * What {@code nodetool help} of the node prints. The help of nodetool writes to the standard output of the JVM and
     * not to the output that a result of an instance holds, so the standard output is read for the run.
     */
    private static String help(IInvokableInstance node)
    {
        PrintStream before = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try
        {
            run(node, "help");
        }
        finally
        {
            System.setOut(before);
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }

    @Test
    public void testEachNodeHasTheCommand()
    {
        for (IInvokableInstance node : cluster)
        {
            boolean listed = false;
            for (String line : help(node).split("\\R"))
                listed |= line.startsWith("    dynamicsnitchscores ");
            assertThat(listed).as("help of node %s lists the command", node.config().num()).isTrue();
            assertThat(lines(run(node, "dynamicsnitchscores"))).as("the output of node %s", node.config().num()).isNotEmpty();
        }
    }

    @Test
    public void testNodeWithTheSnitchOffInItsFilePrintsTheOffLine()
    {
        assertThat(lines(run(cluster.get(2), "dynamicsnitchscores"))).containsExactly(OFF_LINE);
        assertThat(lines(run(cluster.get(2), "describecluster"))).contains("DynamicEndPointSnitch: disabled");
    }

    @Test
    public void testNodeWithTheSnitchOnDoesNotPrintTheOffLine()
    {
        assertThat(lines(run(cluster.get(1), "dynamicsnitchscores"))).doesNotContain(OFF_LINE);
        assertThat(lines(run(cluster.get(1), "describecluster"))).contains("DynamicEndPointSnitch: enabled");
    }
}

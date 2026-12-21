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
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import io.airlift.airline.Command;
import org.apache.cassandra.config.DatabaseDescriptor;
import org.apache.cassandra.cql3.CQLTester;
import org.apache.cassandra.locator.DynamicEndpointSnitch;
import org.apache.cassandra.locator.DynamicEndpointSnitchMBean;
import org.apache.cassandra.locator.EndpointSnitchInfoMBean;
import org.apache.cassandra.locator.IEndpointSnitch;
import org.apache.cassandra.tools.NodeProbe;
import org.apache.cassandra.tools.Output;
import org.apache.cassandra.tools.ToolRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The reference page, the entry in NEWS-chronitondb.txt and the delta entry, each held to what the command prints,
 * on a test node and on a stand in for the probe.
 */
public class DynamicSnitchScoresPageTest extends CQLTester
{
    private static final Path PAGE = Paths.get("docs", "reference", "nodetool", "dynamicsnitchscores.md");
    private static final Path NEWS = Paths.get("NEWS-chronitondb.txt");
    private static final Path DELTA = Paths.get("docs", "delta", "dynamic-snitch-scores-command.md");
    private static final Pattern COLUMN_ROW = Pattern.compile("^\\| `([A-Za-z]+)` \\| (.*) \\|$", Pattern.MULTILINE);

    private static IEndpointSnitch snitchBefore;

    @BeforeClass
    public static void setUpNodetool() throws Exception
    {
        requireNetwork();
        startJMXServer();
        snitchBefore = DatabaseDescriptor.getEndpointSnitch();
    }

    @AfterClass
    public static void putTheSnitchBack()
    {
        DynamicSnitchScoresTest.putTheSnitchBack(snitchBefore, DatabaseDescriptor.getDynamicUpdateInterval(),
                                                 DatabaseDescriptor.getDynamicResetInterval(), DatabaseDescriptor.getDynamicBadnessThreshold());
    }

    private static String read(Path path) throws IOException
    {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    /** The part of the page under a heading, up to the next heading of the same level. */
    private static String section(String heading) throws IOException
    {
        String page = read(PAGE);
        int start = page.indexOf("\n" + heading + "\n");
        assertThat(start).as("the heading %s", heading).isNotNegative();
        int end = page.indexOf("\n## ", start + heading.length() + 2);
        return end < 0 ? page.substring(start) : page.substring(start, end);
    }

    /** The lines the command class prints on a stand in for the probe that holds the entries, in the order given. */
    private static List<String> printed(DynamicSnitchScores command, Object... keysAndScores)
    {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        command.execute(standIn(bytes, keysAndScores));
        List<String> lines = new ArrayList<>();
        for (String line : bytes.toString(StandardCharsets.UTF_8).split("\\R"))
            lines.add(line.stripTrailing());
        return lines;
    }

    private static NodeProbe standIn(ByteArrayOutputStream bytes, Object... keysAndScores)
    {
        Map<String, Double> scores = new LinkedHashMap<>();
        for (int i = 0; i < keysAndScores.length; i += 2)
            scores.put((String) keysAndScores[i], (Double) keysAndScores[i + 1]);
        NodeProbe probe = mock(NodeProbe.class);
        EndpointSnitchInfoMBean snitchInfo = mock(EndpointSnitchInfoMBean.class);
        DynamicEndpointSnitchMBean dynamic = mock(DynamicEndpointSnitchMBean.class);
        PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        when(probe.output()).thenReturn(new Output(out, out));
        when(probe.getEndpointSnitchInfoProxy()).thenReturn(snitchInfo);
        when(probe.getDynamicEndpointSnitchInfoProxy()).thenReturn(dynamic);
        when(snitchInfo.getSnitchName()).thenReturn(DynamicEndpointSnitch.class.getName());
        when(dynamic.getScoresWithPort()).thenReturn(scores);
        return probe;
    }

    @Test
    public void testPageNamesTheCommandAndEachColumnWithItsMeaning() throws IOException
    {
        assertThat(read(PAGE)).startsWith("---\ntitle: nodetool dynamicsnitchscores\n")
                              .contains("\n# nodetool dynamicsnitchscores\n")
                              .contains("`nodetool dynamicsnitchscores`");

        List<String> header = new ArrayList<>();
        for (String column : printed(new DynamicSnitchScores(), "/10.0.0.2:7000", 0.25).get(0).split(" +"))
            header.add(column);

        List<String> onPage = new ArrayList<>();
        Matcher row = COLUMN_ROW.matcher(section("## Columns"));
        while (row.find())
        {
            assertThat(row.group(2).trim()).as("the meaning of the column %s", row.group(1)).hasSizeGreaterThan(20);
            onPage.add(row.group(1));
        }
        assertThat(onPage).isEqualTo(header);
    }

    @Test
    public void testPageGivesBothOneLineAnswers() throws Exception
    {
        DynamicSnitchScoresTest.newDynamicSnitch();
        ToolRunner.ToolResult noScores = DynamicSnitchScoresTest.nodetool("dynamicsnitchscores");
        assertThat(noScores.getExitCode()).isZero();
        List<String> noScoresLines = DynamicSnitchScoresTest.lines(noScores);
        assertThat(noScoresLines).hasSize(1);

        DynamicSnitchScoresTest.turnTheDynamicSnitchOff();
        ToolRunner.ToolResult off = DynamicSnitchScoresTest.nodetool("dynamicsnitchscores");
        assertThat(off.getExitCode()).isZero();
        List<String> offLines = DynamicSnitchScoresTest.lines(off);
        assertThat(offLines).hasSize(1);

        String answers = section("## Answers and errors");
        assertThat(answers).contains("`" + noScoresLines.get(0) + "`")
                           .contains("`" + offLines.get(0) + "`");
    }

    @Test
    public void testPageNamesTheFourPermissions() throws IOException
    {
        String who = section("## Who may run the command");
        assertThat(DynamicSnitchScoresJmxGrantsTest.FOUR).hasSize(4);
        for (String[] grant : DynamicSnitchScoresJmxGrantsTest.FOUR)
            assertThat(who).contains("| `" + grant[0] + "` | `" + grant[1] + "` |");
    }

    @Test
    public void testPageGivesTheMessageForAKeyThatCannotBeSplit() throws IOException
    {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        Throwable thrown = catchThrowable(() -> new DynamicSnitchScores().execute(standIn(bytes, "/10.0.0.4", 0.5)));
        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
        String message = thrown.getMessage().replace("/10.0.0.4", "<key>");
        assertThat(message).contains("<key>");
        assertThat(section("## Answers and errors")).contains("`nodetool: " + message + "`");
    }

    @Test
    public void testPageGivesTheHelpDescription() throws IOException
    {
        String description = DynamicSnitchScores.class.getDeclaredAnnotation(Command.class).description();
        assertThat(description).isNotEmpty();
        assertThat(section("## Usage")).contains("`" + description + "`");
    }

    @Test
    public void testPageExampleIsWhatTheCommandPrints() throws IOException
    {
        String example = section("## Example");
        int open = example.indexOf("```\n");
        int close = example.indexOf("\n```", open + 4);
        assertThat(open).as("the block of the example").isNotNegative();
        assertThat(close).as("the end of the block of the example").isGreaterThan(open);

        List<List<String>> runs = new ArrayList<>();
        List<String> commands = new ArrayList<>();
        for (String line : example.substring(open + 4, close).split("\n"))
        {
            if (line.startsWith("$ "))
            {
                commands.add(line);
                runs.add(new ArrayList<>());
            }
            else
            {
                assertThat(runs).as("a line before the first command").isNotEmpty();
                runs.get(runs.size() - 1).add(line.stripTrailing());
            }
        }
        assertThat(commands).containsExactly("$ nodetool dynamicsnitchscores", "$ nodetool -pp dynamicsnitchscores");

        Object[] entries = { "/10.0.0.2:7000", 0.25, "/10.0.0.3:7000", 1.0 };
        assertThat(runs.get(0)).isEqualTo(printed(new DynamicSnitchScores(), entries));
        assertThat(runs.get(1)).isEqualTo(printed(new DynamicSnitchScoresOutputTest.WithPort(), entries));
    }

    @Test
    public void testNewsNamesTheCommand() throws IOException
    {
        String news = read(NEWS);
        int start = news.indexOf("\nNew features\n------------\n");
        int end = news.indexOf("\nUpgrading\n---------\n", start);
        assertThat(start).as("the section of new features").isNotNegative();
        assertThat(end).as("the end of the section of new features").isGreaterThan(start);
        assertThat(news.substring(start, end)).contains("nodetool dynamicsnitchscores");
    }

    @Test
    public void testDeltaEntryStatesEachEdit() throws IOException
    {
        assertThat(read(DELTA)).contains("NodeTool.java")
                               .contains("DynamicSnitchScores")
                               .contains("list of commands")
                               .contains("DescribeCluster.java")
                               .contains("isDynamicSnitch");
    }

    @Test
    public void testDeltaEntryStatesTheHelpEntry() throws IOException
    {
        boolean stated = false;
        for (String line : read(DELTA).split("\n"))
            stated |= line.contains("nodetool help") && line.contains("dynamicsnitchscores");
        assertThat(stated).as("a line of the delta entry on nodetool help and dynamicsnitchscores").isTrue();
    }
}

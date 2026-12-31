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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.BeforeClass;
import org.junit.Test;

import com.datastax.driver.core.ColumnDefinitions;
import com.datastax.driver.core.Row;
import org.apache.cassandra.cql3.CQLTester;
import org.apache.cassandra.service.CassandraDaemon;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The reference page of the GC pauses table against a test node, and the statements that the page, the news file
 * and the delta entry must make.
 */
public class JvmGcPausesPageTest extends CQLTester
{
    private static final Path PAGE = Paths.get("docs", "reference", "virtual-tables", "jvm-gc-pauses.md");
    private static final Path NEWS = Paths.get("NEWS-chronitondb.txt");
    private static final Path DELTA = Paths.get("docs", "delta", "gc-pauses-view.md");
    private static final Pattern COLUMN_ROW = Pattern.compile("^\\| `([a-z_]+)` \\| `([a-z]+)` \\| ([a-z ]+) \\| (.*) \\|$", Pattern.MULTILINE);
    private static final String LIST_STATEMENT = "LIST ALL PERMISSIONS ON system_views.jvm_gc_pauses NORECURSIVE";
    private static final String REVOKE_STATEMENT = "REVOKE ALL PERMISSIONS ON system_views.jvm_gc_pauses FROM";
    private static final String LISTENER_WARN = "Unable to start GCInspector (currently only supported on the Sun JVM)";
    private static final String MBEAN_PROPERTY = "org.apache.cassandra.disable_mbean_registration";

    @BeforeClass
    public static void setUpClass()
    {
        CQLTester.setUpClass();
        requireNetwork();
        CassandraDaemon.getInstanceForTesting().setupVirtualKeyspaces();
    }

    @Test
    public void testPageNamesTheTableAndEachColumnWithItsTypeAndMeaning() throws IOException
    {
        assertThat(page()).as("the head of the page")
                          .startsWith("---\ntitle: ").contains("\ndescription: ").contains("\n---\n<!--")
                          .contains("# system_views.jvm_gc_pauses\n");

        Map<String, String> onPage = new HashMap<>();
        Matcher row = COLUMN_ROW.matcher(section("## Columns"));
        while (row.find())
        {
            assertThat(row.group(4).trim()).as("the meaning of column %s", row.group(1)).isNotEmpty();
            onPage.put(row.group(1), row.group(2) + ' ' + row.group(3).replace(' ', '_'));
        }

        Map<String, String> onNode = new HashMap<>();
        for (Row column : executeNet("SELECT column_name, type, kind FROM system_virtual_schema.columns " +
                                     "WHERE keyspace_name = 'system_views' AND table_name = ?", JvmGcPausesTable.TABLE_NAME))
            onNode.put(column.getString("column_name"), column.getString("type") + ' ' + column.getString("kind"));

        assertThat(onNode).as("the columns of the table on the node").hasSize(5);
        assertThat(onPage).as("the columns the page names, each with its type and kind").isEqualTo(onNode);
    }

    @Test
    public void testExampleStatementsRunAndTheSampleShowsTheColumnsInTheirOrder() throws IOException
    {
        String example = section("## Example");
        assertThat(example).contains("A sample of a read");

        List<String> statements = new ArrayList<>();
        for (String line : example.split("\n"))
        {
            String statement = line.startsWith("cqlsh> ") ? line.substring("cqlsh> ".length()) : line;
            if (statement.startsWith("SELECT "))
                statements.add(statement);
        }
        assertThat(statements).as("the statements of the example").hasSize(1);
        for (String statement : statements)
            executeNet(statement);

        List<String> columns = new ArrayList<>();
        for (ColumnDefinitions.Definition column : executeNet("SELECT * FROM system_views.jvm_gc_pauses").getColumnDefinitions())
            columns.add(column.getName());
        Matcher header = Pattern.compile("^ key +\\|.*$", Pattern.MULTILINE).matcher(example);
        assertThat(header.find()).as("the header of the sample").isTrue();
        List<String> shown = new ArrayList<>();
        for (String name : header.group().split("\\|"))
            shown.add(name.trim());
        assertThat(shown).as("the columns of the sample in their order").isEqualTo(columns);
    }

    @Test
    public void testPageSaysEveryReaderSharesTheInterval() throws IOException
    {
        String interval = section("## The interval");
        assertThat(sentence(interval, "Every reader of the table"))
            .as("the sentence that every reader shares the interval")
            .contains("shares one interval");
        assertThat(sentence(interval, "Two tools that read the table"))
            .as("the sentence that two readers split the pauses")
            .contains("on the same node")
            .contains("only the pauses since the other's last read");
    }

    @Test
    public void testPageSaysAFilteredReadEndsTheInterval() throws IOException
    {
        assertThat(sentence(section("## The interval"), "A read whose filter on a column"))
            .as("the sentence that a filtered read ends the interval")
            .contains("leaves the row out")
            .contains("still ends the interval");
    }

    @Test
    public void testPageSaysTheTableCountsWhatGcstatsCounts() throws IOException
    {
        assertThat(sentence(page(), "The table counts the collections that"))
            .as("the sentence that the table counts what nodetool gcstats counts")
            .contains("`nodetool gcstats` counts")
            .contains("with the same durations");
        assertThat(sentence(page(), "Each keeps its own interval"))
            .as("the sentence that each keeps its own interval")
            .contains("a read of the table does not end the interval of `nodetool gcstats`")
            .contains("a run of `nodetool gcstats` does not end the interval of the table");
        assertThat(sentence(section("## What counts as a pause"), "counts concurrent cycles as pauses"))
            .as("the sentence that the table counts the cycles of ZGC and Shenandoah")
            .contains("ZGC and Shenandoah")
            .contains("as `nodetool gcstats` does");
    }

    @Test
    public void testPageSaysWhichReadsShowNoCountAndEndTheInterval() throws IOException
    {
        assertThat(sentence(section("## The interval"), "Three more reads end the interval"))
            .as("the sentence that starts with Three more reads end the interval")
            .contains("show none of its counts")
            .contains("SELECT COUNT(*)")
            .contains("SELECT key")
            .contains("WHERE key > 'm'");
    }

    @Test
    public void testPageSaysWhatANodeWithoutTheTableAnswers() throws IOException
    {
        assertThat(section("## Nodes without the table"))
            .as("the section on nodes without the table")
            .contains("`table jvm_gc_pauses does not exist`");
    }

    @Test
    public void testPageSaysWhatTheTableShowsWhereTheListenerDidNotStart() throws IOException
    {
        String pause = section("## What counts as a pause");
        assertThat(sentence(pause, "could not start its garbage collection listener"))
            .as("the sentence that names the WARN line of a listener that did not start")
            .contains(LISTENER_WARN)
            .contains("at WARN");
        assertThat(sentence(pause, "may have been added to some collectors"))
            .as("the sentence that the table counts only the collectors the listener was added to")
            .contains("before the failure")
            .contains("the table then counts the collections of those collectors only");
        assertThat(sentence(pause, "Where it was added to none"))
            .as("the sentence on a listener added to no collector")
            .contains("0 pauses for every interval");
    }

    @Test
    public void testPageSaysZgcAndShenandoahCountTheStoppedTimeTwice() throws IOException
    {
        String pause = section("## What counts as a pause");
        assertThat(sentence(pause, "reports two collectors"))
            .as("the sentence that names the two collectors of ZGC")
            .contains("`ZGC Cycles`")
            .contains("`ZGC Pauses`")
            .contains("the listener counts both");
        assertThat(sentence(pause, "stopped inside a cycle"))
            .as("the sentence that the stopped time inside a cycle is counted twice")
            .contains("is counted twice")
            .contains("once in the cycle")
            .contains("once as a pause");
    }

    @Test
    public void testPageSaysWhatTheTableShowsWithMBeanRegistrationOff() throws IOException
    {
        String pause = section("## What counts as a pause");
        assertThat(sentence(pause, MBEAN_PROPERTY))
            .as("the sentence on a node with MBean registration off")
            .contains("set to true")
            .contains("shows 0 pauses for every interval")
            .contains("logs no WARN line at its start");
        assertThat(sentence(pause, "A node started without the system property `cassandra-foreground`"))
            .as("the sentence on a node started without cassandra-foreground")
            .contains("`bin/cassandra -f` sets")
            .contains("closes its standard error at the end of its start")
            .contains("no stack trace shows on its standard error");
        assertThat(sentence(pause, "On a node started with that property set"))
            .as("the sentence on a node started with cassandra-foreground")
            .contains("the JVM writes the stack trace")
            .contains("`java.lang.NullPointerException`")
            .contains("GCInspector.handleNotification")
            .contains("to the standard error")
            .contains("when it notifies a collection");
    }

    @Test
    public void testPageSaysTheFirstIntervalLeavesOutCollectionsBeforeTheListener() throws IOException
    {
        assertThat(sentence(section("## The interval"), "So the first row after a start"))
            .as("the sentence that the first interval leaves out the collections before the listener")
            .contains("leaves out the collections")
            .contains("before it registered the listener");
    }

    @Test
    public void testPageSaysTheFirstCollectionOfAPartlyConcurrentCollectorCanShowItsWholeTime() throws IOException
    {
        String interval = section("## The interval");
        assertThat(sentence(interval, "the first collection of each collector"))
            .as("the sentence that the first collection of a partly concurrent collector can show its whole time")
            .contains("After a start")
            .contains("partly concurrent")
            .contains("can show as one pause")
            .contains("whole collection time since the JVM started");
        assertThat(sentence(interval, "That collection can fall in any interval"))
            .as("the sentence that such a collection can fall in any interval")
            .contains("not only the first");
    }

    @Test
    public void testPageSaysARestartStartsANewInterval() throws IOException
    {
        assertThat(sentence(section("## The interval"), "A restart of the node"))
            .as("the sentence that a restart starts a new interval")
            .contains("discards the interval that was open")
            .contains("starts a new one");
    }

    @Test
    public void testPageSaysALaterPageEndsNothing() throws IOException
    {
        String interval = section("## The interval");
        assertThat(sentence(interval, "A read that does not reach the row"))
            .as("the sentence that a later page ends nothing")
            .contains("ends nothing")
            .contains("the later pages of a statement")
            .contains("more than one page");
        assertThat(sentence(interval, "So a statement returns the row once"))
            .as("the sentence that a statement ends the interval once at any page size")
            .contains("ends the interval once")
            .contains("at any page size");
    }

    @Test
    public void testPageSaysALostAnswerEndsTheInterval() throws IOException
    {
        String interval = section("## The interval");
        assertThat(sentence(interval, "The interval ends when the node builds the row"))
            .as("the sentence that the interval ends when the node builds the row")
            .contains("not when the client receives it");
        assertThat(sentence(interval, "Where the answer does not reach the client"))
            .as("the sentence that the interval of a lost answer is gone")
            .contains("a timeout of the client")
            .contains("a closed connection")
            .contains("the interval it showed is gone");
    }

    @Test
    public void testPageNamesTheStepForMovingBack() throws IOException
    {
        assertThat(section("## Moving back"))
            .as("the section Moving back of the page")
            .contains("**The step.**")
            .contains(LIST_STATEMENT)
            .contains(REVOKE_STATEMENT);
    }

    @Test
    public void testNewsNamesTheStepForMovingBack() throws IOException
    {
        assertThat(news().replaceAll("\\s+", " "))
            .as("the news file")
            .contains(LIST_STATEMENT)
            .contains(REVOKE_STATEMENT);
    }

    @Test
    public void testDeltaEntryNamesTheHooksAndTheListing() throws IOException
    {
        assertThat(read(DELTA)).as("the delta entry")
                               .contains("GCInspector.java")
                               .contains("SystemViewsKeyspace.java")
                               .contains("GcPauseInterval")
                               .contains("JvmGcPausesTable")
                               .contains("GCInspector.State")
                               .contains("GCInspector.addToState")
                               .contains("GCInspector.swapState")
                               .contains("system_virtual_schema.tables")
                               .contains("system_virtual_schema.columns");
    }

    // Helpers.

    private static String page() throws IOException
    {
        return read(PAGE);
    }

    private static String news() throws IOException
    {
        return read(NEWS);
    }

    private static String read(Path file) throws IOException
    {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    /**
     * The sentence of the text that holds the phrase. A sentence ends at a full stop followed by a space or at the
     * end of its line, so a sentence never spans two lines.
     */
    private static String sentence(String text, String phrase)
    {
        for (String line : text.split("\n"))
        {
            int at = line.indexOf(phrase);
            if (at < 0)
                continue;
            int start = line.lastIndexOf(". ", at);
            start = start < 0 ? 0 : start + 2;
            int end = line.indexOf(". ", at + phrase.length());
            end = end < 0 ? line.length() : end + 1;
            return line.substring(start, end).trim();
        }
        throw new AssertionError("no sentence holds " + phrase);
    }

    /**
     * The part of the page under a heading, up to the next heading of the same level.
     */
    private static String section(String heading) throws IOException
    {
        int start = page().indexOf("\n" + heading + "\n");
        assertThat(start).as("the heading %s", heading).isNotNegative();
        int end = page().indexOf("\n## ", start + heading.length() + 2);
        return end < 0 ? page().substring(start) : page().substring(start, end);
    }
}

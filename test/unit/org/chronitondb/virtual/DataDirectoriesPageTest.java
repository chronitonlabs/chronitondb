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
 * The reference page of the data directories table against a test node, and the statements that the page,
 * the news file and the delta entry must make.
 */
public class DataDirectoriesPageTest extends CQLTester
{
    private static final Path PAGE = Paths.get("docs", "reference", "virtual-tables", "data-directories.md");
    private static final Path NEWS = Paths.get("NEWS-chronitondb.txt");
    private static final Path DELTA = Paths.get("docs", "delta", "data-directories-view.md");
    private static final Pattern COLUMN_ROW = Pattern.compile("^\\| `([a-z_]+)` \\| `([a-z]+)` \\| ([a-z ]+) \\| (.*) \\|$", Pattern.MULTILINE);
    private static final String LIST_STATEMENT = "LIST ALL PERMISSIONS ON system_views.data_directories NORECURSIVE";
    private static final String REVOKE_STATEMENT = "REVOKE ALL PERMISSIONS ON system_views.data_directories FROM";
    private static final String GRANT_APPLIES_AGAIN = "gives its role its permissions on the table again once a node has the table again";
    private static final String RECREATION_WARN = "Prepared statement recreation error, removing statement";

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
        assertThat(page()).startsWith("---\ntitle: ").contains("\ndescription: ").contains("\n---\n<!--")
                          .contains("# system_views.data_directories\n");

        Map<String, String> onPage = new HashMap<>();
        Matcher row = COLUMN_ROW.matcher(page());
        while (row.find())
        {
            assertThat(row.group(4).trim()).as("the meaning of column %s", row.group(1)).isNotEmpty();
            onPage.put(row.group(1), row.group(2) + ' ' + row.group(3).replace(' ', '_'));
        }

        Map<String, String> onNode = new HashMap<>();
        for (Row column : executeNet("SELECT column_name, type, kind FROM system_virtual_schema.columns " +
                                     "WHERE keyspace_name = 'system_views' AND table_name = ?", DataDirectoriesTable.TABLE_NAME))
            onNode.put(column.getString("column_name"), column.getString("type") + ' ' + column.getString("kind"));

        assertThat(onNode).hasSize(3);
        assertThat(onPage).isEqualTo(onNode);
    }

    @Test
    public void testExampleStatementsRunAndTheSampleShowsTheColumnsInTheirOrder() throws IOException
    {
        String example = section("## Example");

        List<String> statements = new ArrayList<>();
        for (String line : example.split("\n"))
        {
            String statement = line.startsWith("cqlsh> ") ? line.substring("cqlsh> ".length()) : line;
            if (statement.startsWith("SELECT "))
                statements.add(statement);
        }
        assertThat(statements).hasSize(2);
        for (String statement : statements)
            executeNet(statement);

        List<String> columns = new ArrayList<>();
        for (ColumnDefinitions.Definition column : executeNet("SELECT * FROM system_views.data_directories").getColumnDefinitions())
            columns.add(column.getName());
        Matcher header = Pattern.compile("^ path +\\|.*$", Pattern.MULTILINE).matcher(example);
        assertThat(header.find()).as("the header of the sample").isTrue();
        List<String> shown = new ArrayList<>();
        for (String name : header.group().split("\\|"))
            shown.add(name.trim());
        assertThat(shown).isEqualTo(columns);
    }

    @Test
    public void testPageSaysThatDirectoriesOnOneFileSystemShowTheSameValues() throws IOException
    {
        assertThat(page()).contains("on one file system show the same values");
    }

    @Test
    public void testPageSaysThatTheReserveIsNotTakenOff() throws IOException
    {
        assertLineHolds(page(), "min_free_space_per_drive", "is not taken off");
    }

    @Test
    public void testPageGivesTheTextOfAFailedRead() throws IOException
    {
        assertThat(page()).contains("Cannot read the space of data directory");
    }

    @Test
    public void testPageGivesTheTextOfARefusedRead() throws IOException
    {
        assertThat(page()).contains("an earlier read of the table still runs");
    }

    @Test
    public void testPageSaysThatAReadThatWaitsRefusesEveryOtherRead() throws IOException
    {
        assertLineHolds(page(), "waits on a file system that does not answer", "refuses every read of the table");
    }

    @Test
    public void testPageNamesTheErrorOfARefusedRead() throws IOException
    {
        assertLineHolds(page(), "the overloaded error of Apache Cassandra", "an earlier read of the table still runs");
    }

    @Test
    public void testPageSaysThatRefusedReadsAreNotCounted() throws IOException
    {
        assertThat(page()).contains("keeps no count of the reads of the table that it refuses");
    }

    @Test
    public void testPageSaysThatADriverCanSendARefusedReadToAnotherNode() throws IOException
    {
        assertLineHolds(page(), "by sending the statement to another node", "the rows of that other node");
    }

    @Test
    public void testPageSaysThatAKeyOfNoDataDirectoryAsksNoFileSystem() throws IOException
    {
        assertLineHolds(page(), "is the path of no data directory", "asks no file system");
    }

    @Test
    public void testPageSaysWhatANodeWithoutTheTableAnswers() throws IOException
    {
        assertThat(page()).contains("table data_directories does not exist");
    }

    @Test
    public void testPageNamesTheStepForMovingBack() throws IOException
    {
        assertThat(page()).contains(LIST_STATEMENT).contains(REVOKE_STATEMENT);
    }

    @Test
    public void testNewsNamesTheStepForMovingBack() throws IOException
    {
        assertThat(news()).contains(LIST_STATEMENT).contains(REVOKE_STATEMENT);
    }

    @Test
    public void testPageSaysAsWhomTheStepIsSent() throws IOException
    {
        assertThat(lineStartingWith(page(), "**The step.**")).contains("MUST").contains("as a superuser");
    }

    @Test
    public void testPageSaysWhereTheStepIsSent() throws IOException
    {
        assertThat(lineStartingWith(page(), "**The step.**")).contains("MUST").contains("to a node that has the table");
    }

    @Test
    public void testNewsSaysAsWhomTheStepIsSent() throws IOException
    {
        assertThat(newsEntryOfTheStep()).contains("as a superuser");
    }

    @Test
    public void testNewsSaysWhereTheStepIsSent() throws IOException
    {
        assertThat(newsEntryOfTheStep()).contains("to a node that has the table");
    }

    @Test
    public void testPageSaysWhatANodeWithoutTheTableDoesWithAPreparedStatement() throws IOException
    {
        assertThat(page()).contains(RECREATION_WARN);
    }

    @Test
    public void testNewsNamesTheWarnForAPreparedStatement() throws IOException
    {
        assertThat(news().replaceAll("\\s+", " ")).contains(RECREATION_WARN);
    }

    @Test
    public void testPageGivesTheRefusalOfARevokeOnANodeWithoutTheTable() throws IOException
    {
        assertLineHolds(page(), "Resource <table system_views.data_directories> doesn't exist", "that a superuser sends", "names a role that exists");
    }

    @Test
    public void testPageSaysThatAGrantLeftBehindAppliesAgain() throws IOException
    {
        assertThat(lineStartingWith(page(), "**A grant left behind.**")).contains(GRANT_APPLIES_AGAIN);
    }

    @Test
    public void testNewsSaysThatAGrantLeftBehindAppliesAgain() throws IOException
    {
        assertThat(newsEntryOfTheStep()).contains(GRANT_APPLIES_AGAIN);
    }

    @Test
    public void testDeltaEntryStatesTheEdit() throws IOException
    {
        assertThat(read(DELTA)).contains("SystemViewsKeyspace.java")
                               .contains("import org.chronitondb.virtual.DataDirectoriesTable" + ';')
                               .contains(".add(new DataDirectoriesTable(VIRTUAL_VIEWS))");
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
     * Fails unless one line of the text holds every one of the parts.
     */
    private static void assertLineHolds(String text, String... parts)
    {
        for (String line : text.split("\n"))
        {
            boolean all = true;
            for (String part : parts)
                all &= line.contains(part);
            if (all)
                return;
        }
        throw new AssertionError("no line holds all of " + String.join(" | ", parts));
    }

    private static String lineStartingWith(String text, String start)
    {
        for (String line : text.split("\n"))
        {
            if (line.startsWith(start))
                return line;
        }
        throw new AssertionError("no line starts with " + start);
    }

    /**
     * The entry of the section Moving back of the news file that names the step for this table,
     * with each run of white space as one space, since the file breaks its lines.
     */
    private static String newsEntryOfTheStep() throws IOException
    {
        String news = news();
        int section = news.indexOf("\nMoving back\n");
        assertThat(section).as("the section Moving back of the news file").isNotNegative();
        int next = news.indexOf("\n\n", section + 1);
        String movingBack = next < 0 ? news.substring(section) : news.substring(section, next);
        for (String entry : movingBack.split("\n - "))
        {
            String joined = entry.replaceAll("\\s+", " ");
            if (joined.contains(REVOKE_STATEMENT))
                return joined;
        }
        throw new AssertionError("no entry of the section Moving back names " + REVOKE_STATEMENT);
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

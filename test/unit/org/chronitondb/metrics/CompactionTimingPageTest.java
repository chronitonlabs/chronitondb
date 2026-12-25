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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.management.MBeanAttributeInfo;
import javax.management.MBeanInfo;
import javax.management.MBeanOperationInfo;
import javax.management.ObjectName;

import com.codahale.metrics.Timer;
import org.junit.BeforeClass;
import org.junit.Test;

import org.apache.cassandra.cql3.CQLTester;

import static org.assertj.core.api.Assertions.assertThat;
import static org.chronitondb.metrics.CompactionTimingMetricsTest.LEGACY_INDEX;
import static org.chronitondb.metrics.CompactionTimingMetricsTest.NODE_TIMER_REGISTRY_NAME;
import static org.chronitondb.metrics.CompactionTimingMetricsTest.metric;
import static org.chronitondb.metrics.CompactionTimingMetricsTest.tableMBean;

/**
 * The reference page, the news file and the delta entry of the compaction time metrics, held to the node and to the
 * code they describe.
 */
public class CompactionTimingPageTest extends CQLTester
{
    private static final String PAGE = "docs/reference/compaction-timing.md";
    private static final String NEWS = "NEWS-chronitondb.txt";
    private static final String DELTA = "docs/delta/compaction-timing.md";
    private static final String TABLE_METRICS = "src/java/org/apache/cassandra/metrics/TableMetrics.java";
    private static final String COMPACTION_TASK = "src/java/org/apache/cassandra/db/compaction/CompactionTask.java";
    private static final String REGISTRY = "src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java";

    /**
     * The lines of the two hooks: in {@code TableMetrics} the import, the field, the line that builds the metrics and
     * the line that adds them to the metrics the store releases, and in {@code CompactionTask} the line that records.
     */
    private static final int HOOK_LINES = 5;

    /** The line that closes a method of the registry, as the file indents it. */
    private static final String METHOD_END = "    }";

    /** The four methods of the registry that the refactor touches, by their first line. */
    private static final String[] REGISTRY_METHODS = { "public SnapshottingTimer timer(MetricName name, TimeUnit durationUnit)",
                                                       "public SnapshottingTimer timer(MetricName name, SnapshottingReservoir reservoir)",
                                                       "public static SnapshottingReservoir createReservoir(TimeUnit durationUnit)",
                                                       "public static SnapshottingReservoir createReservoir(TimeUnit durationUnit, int bucketCount)" };

    @BeforeClass
    public static void setUpJmx() throws Exception
    {
        startJMXServer();
        createMBeanServerConnection();
        CompactionTimingMetricsTest.stopBackgroundCompaction();
    }

    @Test
    public void testPageGivesEachNameWithItsKindUnitAndCount() throws Throwable
    {
        String table = createTable("CREATE TABLE %s (k int PRIMARY KEY, v int)");
        createIndex("CREATE INDEX ON %s (v) " + LEGACY_INDEX);

        Map<String, String[]> rows = new HashMap<>();
        for (String line : section(read(PAGE), "## The metrics"))
        {
            if (!line.startsWith("| `org.chronitondb.metrics:"))
                continue;
            String[] cells = cells(line);
            rows.put(cells[0].replace("`", ""), cells);
        }

        Set<String> held = new HashSet<>();
        for (ObjectName name : jmxConnection.queryNames(new ObjectName("org.chronitondb.metrics:*"), null))
        {
            String pattern = pattern(name);
            held.add(pattern);
            String[] row = rows.get(pattern);
            assertThat(row).as("the row of the page for %s, as %s", name, pattern).isNotNull();
            MBeanInfo info = jmxConnection.getMBeanInfo(name);
            boolean timer = hasAttribute(info, "DurationUnit");
            assertThat(row[1]).as("the kind of %s", pattern).isEqualTo(timer ? "timer" : "counter");
            if (timer)
                assertThat(row[2]).as("the unit of %s", pattern).isEqualTo(jmxConnection.getAttribute(name, "DurationUnit"));
            else
                assertThat(row[2]).as("the unit of %s", pattern).isEqualTo("microseconds");
            assertThat(row[3]).as("what one count of %s is", pattern).isEqualTo(whatOneCountIs(name, timer));
        }
        assertThat(held).as("the names the node holds, with a table %s and its index table", table).containsExactlyInAnyOrderElementsOf(rows.keySet());
    }

    @Test
    public void testPageGivesEachAttributeAndOperationOfATimer() throws Throwable
    {
        String table = createTable("CREATE TABLE %s (k int PRIMARY KEY, v int)");
        ObjectName timer = tableMBean(KEYSPACE, table, "CompactionTime");
        MBeanInfo info = jmxConnection.getMBeanInfo(timer);
        Set<String> names = new HashSet<>();
        for (MBeanAttributeInfo attribute : info.getAttributes())
            names.add(attribute.getName());
        for (MBeanOperationInfo operation : info.getOperations())
            names.add(operation.getName());

        Map<String, String> shows = new HashMap<>();
        for (String line : section(read(PAGE), "## Reading a timer"))
        {
            if (!line.startsWith("| `"))
                continue;
            String[] cells = cells(line);
            Matcher name = Pattern.compile("`([^`]+)`").matcher(cells[0]);
            while (name.find())
                shows.put(name.group(1), cells[1]);
        }
        assertThat(shows.keySet()).as("the first column of the table of the attributes of a timer").containsExactlyInAnyOrderElementsOf(names);

        Map<String, String> meaning = whatEachAttributeShows(timer);
        for (String name : names)
            assertThat(shows.get(name)).as("what the page says %s shows", name).contains(meaning.get(name));
    }

    /** A part of what the page says each attribute and each operation of a timer shows, by its name. */
    private static Map<String, String> whatEachAttributeShows(ObjectName timer) throws Exception
    {
        Map<String, String> meaning = new HashMap<>();
        meaning.put("Count", "The number of timed compactions since the node started");
        for (String recent : new String[]{ "Min", "Max", "Mean", "StdDev", "50thPercentile", "75thPercentile", "95thPercentile", "98thPercentile",
                                           "99thPercentile", "999thPercentile" })
            meaning.put(recent, "The durations of the compactions of the last minutes only, in microseconds.");
        meaning.put("DurationUnit", "`" + jmxConnection.getAttribute(timer, "DurationUnit") + "`.");
        for (String rate : new String[]{ "MeanRate", "OneMinuteRate", "FiveMinuteRate", "FifteenMinuteRate" })
            meaning.put(rate, "Timed compactions for each second.");
        meaning.put("RateUnit", "`" + jmxConnection.getAttribute(timer, "RateUnit") + "`, the unit of the four rates.");
        meaning.put("values", "The number of timed compactions in each bucket of the histogram since the node started");
        meaning.put("RecentValues", "The number of timed compactions in each bucket of the histogram since the last read of this attribute");
        meaning.put("objectName", "The name of the MBean.");
        return meaning;
    }

    @Test
    public void testPageSaysWhichWorkIsTimed() throws IOException
    {
        List<String> section = section(read(PAGE), "## What is timed");
        int split = section.indexOf("These kinds of work are not timed:");
        assertThat(split).as("the line that opens the list of the work that is not timed").isPositive();
        String timed = String.join("\n", section.subList(0, split));
        String notTimed = String.join("\n", section.subList(split, section.size()));
        for (String kind : new String[]{ "A background compaction", "A tombstone compaction of one sstable", "`automatic_sstable_upgrade`",
                                         "A major compaction", "token range", "given partitions", "A user defined compaction",
                                         "`nodetool upgradesstables`", "`nodetool recompress_sstables`", "`nodetool garbagecollect`",
                                         "`nodetool relocatesstables`" })
            assertThat(timed).as("the list of the work that is timed").contains(kind);
        for (String kind : new String[]{ "Cleanup.", "Scrub.", "Verify.", "Validation for repair.", "Anticompaction.", "An index build.",
                                         "A view build.", "The move of one sstable to another level", "The move of sstables out of a finished repair",
                                         "A compaction that fails or is stopped before it completes." })
            assertThat(notTimed).as("the list of the work that is not timed").contains(kind);
    }

    @Test
    public void testPageSaysTheValuesOfATimerAreRecent() throws IOException
    {
        assertPageHolds("The minimum, the maximum, the mean and the percentiles describe the compactions of the last minutes only.");
    }

    @Test
    public void testPageSaysHowTheMeanIsWorkedOut() throws IOException
    {
        assertPageHolds("The rise of `CompactionTotalTime` over the period, divided by the rise of `Count` over the same period, is the mean duration in microseconds.");
    }

    @Test
    public void testPageGivesTheRangeOfTheHistogram() throws Throwable
    {
        String table = createTable("CREATE TABLE %s (k int PRIMARY KEY, v int)");
        getColumnFamilyStore(KEYSPACE, table).metric.compactionTiming.record(Long.MAX_VALUE);
        long highest = ((Timer) metric(NODE_TIMER_REGISTRY_NAME)).getSnapshot().getMax();
        String edge = String.format("%,d", highest);
        assertPageHolds(String.format("A timer shows a compaction longer than %s microseconds as a compaction of %s microseconds:", edge, edge));
        assertPageHolds(String.format("Its highest bucket ends at %s microseconds, which is %d days.", edge, TimeUnit.MICROSECONDS.toDays(highest)));
    }

    @Test
    public void testPageSaysWhatANodeWithoutTheFeatureHolds() throws IOException
    {
        assertPageHolds("A node that runs Apache Cassandra, or a release without these metrics, holds none of the MBeans of this page.");
    }

    @Test
    public void testPageSaysTheMetricsStartAtZeroAtEachStart() throws IOException
    {
        assertPageHolds("They are kept in memory only, so every one of them starts at zero at each start of a node.");
    }

    @Test
    public void testPageSaysACounterAddsTheWholeDuration() throws IOException
    {
        assertPageHolds("A counter adds the whole duration of a compaction longer than 18,165,375,903,306 microseconds.");
    }

    @Test
    public void testPageSaysATimeBelowZeroCountsAsZero() throws IOException
    {
        assertPageHolds("A timed compaction whose measured time is below zero counts once in the lowest bucket of a timer and adds nothing to a counter.");
    }

    @Test
    public void testPageSaysTheHistoryTableIsTimed() throws IOException
    {
        assertPageHolds("The node times a compaction of the table `system.compaction_history` itself like that of every other table, and writes no row to that table for it.");
    }

    @Test
    public void testPageNamesTheLimitOnTheStripeCount() throws IOException
    {
        assertPageHolds("Where the system property `cassandra.dehr_stripe_count` of Apache Cassandra sets a stripe count below 1, or one so high that the histograms of Apache Cassandra do not update, a compaction can end with an error from the recording of these metrics.");
    }

    @Test
    public void testPageSaysWhichGrantsCoverTheMBeans() throws IOException
    {
        assertPageHolds("Where the JMX authorisation of Apache Cassandra is on, a superuser reads these MBeans with no grant. " +
                        "Any other role reads one of them only with a grant that covers the MBean and gives the permission that the read needs. " +
                        "A read of an attribute needs `SELECT`, a call of an operation such as `values` needs `EXECUTE`, and a query of names, a read of the description of an MBean, or a question whether an MBean is registered or is an instance of a class needs `DESCRIBE`. " +
                        "A query that names no MBean and no pattern, such as a count of the MBeans or a list of the domains, needs `DESCRIBE` on all MBeans. " +
                        "A grant covers an MBean when it is a grant on all MBeans, or a grant on a name or a pattern that matches the name of the MBean. " +
                        "Such a role is refused a query of the names that match a pattern unless its grants cover every MBean that the pattern matches. " +
                        "A grant on a pattern in the domain `org.apache.cassandra.metrics` covers none of these MBeans. " +
                        "So a role whose grants cover the domains of Apache Cassandra only is refused, with the error `Access Denied`, a query of the names that match a pattern with a wildcard in its domain, such as `*:keyspace=<keyspace>,*`, once the pattern matches one of these MBeans. " +
                        "A grant of `DESCRIBE` on the MBeans `org.chronitondb.metrics:*` lets such a role make that query again, and a grant of `SELECT` on them lets it also read their values. " +
                        "A grant on the pattern `org.chronitondb.metrics:keyspace=<keyspace>,*` covers the metrics of the tables, the materialized views and the index tables of one keyspace.");
    }

    @Test
    public void testNewsNamesTheMetrics() throws IOException
    {
        String news = read(NEWS);
        for (String name : new String[]{ "org.chronitondb.metrics", "CompactionTiming", "IndexCompactionTiming", "CompactionTime", "CompactionTotalTime",
                                         PAGE, "DESCRIBE", "org.chronitondb.metrics:*" })
            assertHoldsName(news, "the news file", name);
    }

    @Test
    public void testDeltaEntryNamesTheHooks() throws IOException
    {
        String delta = read(DELTA);
        for (String name : new String[]{ TABLE_METRICS, COMPACTION_TASK, REGISTRY, "CompactionTimingMetrics", "CompactionTiming", "IndexCompactionTiming",
                                         "compactionTiming", "createReservoir", "timer", "org.chronitondb.metrics:*", "Access Denied" })
            assertHoldsName(delta, "the delta entry", name);
    }

    /** The text holds the name as a word of its own: no letter, no digit and no `_` stands just before or after it. */
    private static void assertHoldsName(String text, String what, String name)
    {
        Pattern word = Pattern.compile("(?<![A-Za-z0-9_])" + Pattern.quote(name) + "(?![A-Za-z0-9_])");
        assertThat(word.matcher(text).find()).as("%s names %s as a word of its own", what, name).isTrue();
    }

    @Test
    public void testDeltaEntryHoldsEachHookLine() throws IOException
    {
        Set<String> entry = new HashSet<>();
        for (String line : read(DELTA).split("\n"))
            entry.add(line.strip());

        List<String> hookLines = new ArrayList<>();
        for (String file : new String[]{ TABLE_METRICS, COMPACTION_TASK })
        {
            for (String line : read(file).split("\n"))
            {
                if (line.contains("CompactionTimingMetrics") || line.contains("compactionTiming"))
                    hookLines.add(line.strip());
            }
        }
        assertThat(hookLines).as("the lines of the two hooks").hasSize(HOOK_LINES);

        List<String> registry = List.of(read(REGISTRY).split("\n"));
        for (String first : REGISTRY_METHODS)
        {
            int start = registry.stream().map(String::strip).collect(Collectors.toList()).indexOf(first);
            assertThat(start).as("the line %s in the registry", first).isNotNegative();
            int end = registry.subList(start, registry.size()).indexOf(METHOD_END);
            assertThat(end).as("the closing brace of %s in the registry", first).isNotNegative();
            for (String line : registry.subList(start, start + end + 1))
                hookLines.add(line.strip());
        }

        for (String line : hookLines)
        {
            if (!line.isEmpty())
                assertThat(entry).as("the lines of the delta entry").contains(line);
        }
    }

    // How the test reads the files and the names.

    private static String read(String path) throws IOException
    {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    /** The lines of a section of a page, from its heading to the next heading of the same level. */
    private static List<String> section(String page, String heading)
    {
        List<String> lines = new ArrayList<>();
        boolean in = false;
        for (String line : page.split("\n"))
        {
            if (line.equals(heading))
                in = true;
            else if (in && line.startsWith("## "))
                break;
            else if (in)
                lines.add(line);
        }
        assertThat(lines).as("the section %s of the page", heading).isNotEmpty();
        return lines;
    }

    private static String[] cells(String row)
    {
        String inner = row.substring(1, row.length() - 1);
        String[] cells = inner.split("\\|");
        for (int i = 0; i < cells.length; i++)
            cells[i] = cells[i].strip();
        return cells;
    }

    /** The name of an MBean of the feature as the page writes it, with the names of the schema in angle brackets. */
    private static String pattern(ObjectName name)
    {
        String type = name.getKeyProperty("type");
        StringBuilder pattern = new StringBuilder(name.getDomain()).append(":type=").append(type);
        if (name.getKeyProperty("keyspace") != null)
        {
            pattern.append(",keyspace=<keyspace>,scope=")
                   .append("IndexCompactionTiming".equals(type) ? "<table>.<index>" : "<table>");
        }
        return pattern.append(",name=").append(name.getKeyProperty("name")).toString();
    }

    /**
     * What one count of a metric is: a timed compaction for a timer, a microsecond of one for a counter, of any table
     * of the node, of the table or of the index table that the name of the MBean gives.
     */
    private static String whatOneCountIs(ObjectName name, boolean timer)
    {
        String of;
        if (name.getKeyProperty("keyspace") == null)
            of = "any table of the node";
        else if ("IndexCompactionTiming".equals(name.getKeyProperty("type")))
            of = "the index table";
        else
            of = "the table";
        return (timer ? "One timed compaction of " : "One microsecond of a timed compaction of ") + of;
    }

    private static boolean hasAttribute(MBeanInfo info, String attribute)
    {
        for (MBeanAttributeInfo each : info.getAttributes())
        {
            if (each.getName().equals(attribute))
                return true;
        }
        return false;
    }

    /**
     * The page holds the text word for word, at the start of a line or after the space that follows the sentence
     * before it, with a space, the end of a line or the end of the page after it.
     */
    private static void assertPageHolds(String text) throws IOException
    {
        Pattern sentence = Pattern.compile("(?m)(^|(?<=[.:] ))" + Pattern.quote(text) + "( |$)");
        assertThat(sentence.matcher(read(PAGE)).find()).as("the page holds: %s", text).isTrue();
    }
}

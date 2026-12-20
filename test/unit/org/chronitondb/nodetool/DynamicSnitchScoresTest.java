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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import org.apache.cassandra.config.DatabaseDescriptor;
import org.apache.cassandra.cql3.CQLTester;
import org.apache.cassandra.db.Keyspace;
import org.apache.cassandra.locator.DynamicEndpointSnitch;
import org.apache.cassandra.locator.IEndpointSnitch;
import org.apache.cassandra.locator.InetAddressAndPort;
import org.apache.cassandra.locator.SimpleSnitch;
import org.apache.cassandra.schema.Schema;
import org.apache.cassandra.service.StorageService;
import org.apache.cassandra.tools.ToolRunner;
import org.apache.cassandra.utils.MBeanWrapper;

import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The command run through the real nodetool, as a process of its own, against the JMX server of a test node, so it
 * reads the real MBeans of the node. Each test builds a new dynamic snitch for the node that holds only the samples
 * the test gives it.
 */
public class DynamicSnitchScoresTest extends CQLTester
{
    /**
     * The commands that {@code nodetool help} lists without this command. A test checks that the help still lists
     * each of them, so adding the command to nodetool takes no other command away.
     */
    static final List<String> EARLIER_COMMANDS = Arrays.asList(
        "assassinate", "autorepairstatus", "bootstrap", "checktokenmetadata", "cidrfilteringstats",
        "cleanup", "clearsnapshot", "clientstats", "compact", "compactionhistory", "compactionstats",
        "datapaths", "decommission", "describecluster", "describering", "disableauditlog",
        "disableautocompaction", "disablebackup", "disablebinary", "disablefullquerylog", "disablegossip",
        "disablehandoff", "disablehintsfordc", "disableoldprotocolversions", "drain", "dropcidrgroup",
        "enableauditlog", "enableautocompaction", "enablebackup", "enablebinary", "enablefullquerylog",
        "enablegossip", "enablehandoff", "enablehintsfordc", "enableoldprotocolversions",
        "failuredetector", "flush", "forcecompact", "garbagecollect", "gcstats", "getauditlog",
        "getauthcacheconfig", "getautorepairconfig", "getbatchlogreplaythrottle", "getcidrgroupsofip",
        "getcolumnindexsize", "getcompactionthreshold", "getcompactionthroughput", "getconcurrency",
        "getconcurrentcompactors", "getconcurrentviewbuilders", "getdefaultrf", "getendpoints",
        "getfullquerylog", "getguardrailsconfig", "getinterdcstreamthroughput", "getlogginglevels",
        "getmaxhintwindow", "getseeds", "getsnapshotthrottle", "getsstables", "getstreamthroughput",
        "gettimeout", "gettraceprobability", "gossipinfo", "help", "import", "info",
        "invalidatecidrpermissionscache", "invalidatecountercache", "invalidatecredentialscache",
        "invalidatejmxpermissionscache", "invalidatekeycache", "invalidatenetworkpermissionscache",
        "invalidatepermissionscache", "invalidaterolescache", "invalidaterowcache", "join",
        "listcidrgroups", "listpendinghints", "listsnapshots", "move", "netstats", "pausehandoff",
        "profileload", "proxyhistograms", "rangekeysample", "rebuild", "rebuild_index",
        "recompress_sstables", "refresh", "refreshsizeestimates", "reloadcidrgroupscache",
        "reloadlocalschema", "reloadseeds", "reloadssl", "reloadtriggers", "relocatesstables",
        "removenode", "repair", "repair_admin", "replaybatchlog", "resetfullquerylog", "resetlocalschema",
        "resumehandoff", "ring", "scrub", "setauthcacheconfig", "setautorepairconfig",
        "setbatchlogreplaythrottle", "setcachecapacity", "setcachekeystosave", "setcolumnindexsize",
        "setcompactionthreshold", "setcompactionthroughput", "setconcurrency", "setconcurrentcompactors",
        "setconcurrentviewbuilders", "setdefaultrf", "setguardrailsconfig", "sethintedhandoffthrottlekb",
        "setinterdcstreamthroughput", "setlogginglevel", "setmaxhintwindow", "setsnapshotthrottle",
        "setstreamthroughput", "settimeout", "settraceprobability", "sjk", "snapshot",
        "sstablerepairedset", "status", "statusautocompaction", "statusbackup", "statusbinary",
        "statusgossip", "statushandoff", "stop", "stopdaemon", "tablehistograms", "tablestats",
        "toppartitions", "tpstats", "truncatehints", "updatecidrgroup", "upgradesstables", "verify",
        "version", "viewbuildstatus"
    );

    /** A reset interval no test run reaches, so the samples of a test stay for the whole test. */
    private static final int ONE_HOUR_MILLIS = 3_600_000;
    private static final String SNITCH_MBEAN = "org.apache.cassandra.db:type=DynamicEndpointSnitch";

    private static IEndpointSnitch snitchBefore;
    private static int updateIntervalBefore;
    private static int resetIntervalBefore;
    private static double badnessThresholdBefore;

    @BeforeClass
    public static void setUpNodetool() throws Exception
    {
        requireNetwork();
        startJMXServer();
        snitchBefore = DatabaseDescriptor.getEndpointSnitch();
        updateIntervalBefore = DatabaseDescriptor.getDynamicUpdateInterval();
        resetIntervalBefore = DatabaseDescriptor.getDynamicResetInterval();
        badnessThresholdBefore = DatabaseDescriptor.getDynamicBadnessThreshold();
    }

    @AfterClass
    public static void putTheSnitchBack() throws Exception
    {
        putTheSnitchBack(snitchBefore, updateIntervalBefore, resetIntervalBefore, badnessThresholdBefore);
    }

    /**
     * Gives the node back the snitch it had before the class ran. That snitch is the one the test servers set up,
     * a class with no name that a call of {@code updateSnitch} cannot build again, so it is put back as an object.
     */
    static void putTheSnitchBack(IEndpointSnitch snitch, int updateInterval, int resetInterval, double badnessThreshold)
    {
        if (DatabaseDescriptor.getEndpointSnitch() instanceof DynamicEndpointSnitch)
            ((DynamicEndpointSnitch) DatabaseDescriptor.getEndpointSnitch()).close();
        DatabaseDescriptor.setDynamicUpdateInterval(updateInterval);
        DatabaseDescriptor.setDynamicResetInterval(resetInterval);
        DatabaseDescriptor.setDynamicBadnessThreshold(badnessThreshold);
        DatabaseDescriptor.setEndpointSnitch(snitch);
        for (String keyspace : Schema.instance.getKeyspaces())
            Keyspace.open(keyspace).getReplicationStrategy().snitch = snitch;
    }

    @Before
    public void newSnitch() throws Exception
    {
        newDynamicSnitch();
    }

    /**
     * Gives the node a new dynamic snitch with no sample, whose samples are not reset during a test. The test servers
     * replace the snitch that the node built at its start with one of their own and leave the MBean of the dynamic
     * snitch of that start registered. That MBean is taken away first, so the new dynamic snitch can register its own.
     */
    static void newDynamicSnitch() throws Exception
    {
        if (!(DatabaseDescriptor.getEndpointSnitch() instanceof DynamicEndpointSnitch) && MBeanWrapper.instance.isRegistered(SNITCH_MBEAN))
            MBeanWrapper.instance.unregisterMBean(SNITCH_MBEAN);
        StorageService.instance.updateSnitch(SimpleSnitch.class.getName(), true, null, ONE_HOUR_MILLIS, null);
        assertThat(DatabaseDescriptor.getEndpointSnitch()).isInstanceOf(DynamicEndpointSnitch.class);
    }

    /** Turns the dynamic snitch of the node off, as an operator can over JMX. */
    static void turnTheDynamicSnitchOff() throws Exception
    {
        StorageService.instance.updateSnitch(SimpleSnitch.class.getName(), false, null, null, null);
        assertThat(DatabaseDescriptor.getEndpointSnitch()).isInstanceOf(SimpleSnitch.class);
    }

    static DynamicEndpointSnitch snitch()
    {
        return (DynamicEndpointSnitch) DatabaseDescriptor.getEndpointSnitch();
    }

    /** Gives the snitch one sample for each address, then works the scores out from them. */
    static void sample(Map<String, Integer> millisByAddress) throws Exception
    {
        for (Map.Entry<String, Integer> sample : millisByAddress.entrySet())
            snitch().receiveTiming(InetAddressAndPort.getByNameOverrideDefaults(sample.getKey(), 7000), sample.getValue(), MILLISECONDS);
        snitch().updateScores();
    }

    /** Runs nodetool with the arguments and returns its result. */
    static ToolRunner.ToolResult nodetool(String... args)
    {
        return ToolRunner.invokeNodetool(args);
    }

    /** The lines of the standard output, each without the spaces at its end. */
    static List<String> lines(ToolRunner.ToolResult result)
    {
        List<String> lines = new ArrayList<>();
        for (String line : result.getStdout().split("\\R"))
            lines.add(line.stripTrailing());
        return lines;
    }

    /** The names of the commands in the output of {@code nodetool help}. */
    private static List<String> helpCommands()
    {
        ToolRunner.ToolResult help = nodetool("help");
        assertThat(help.getExitCode()).as("the exit status of help").isZero();
        List<String> names = new ArrayList<>();
        for (String line : help.getStdout().split("\\R"))
        {
            if (line.matches("^    [a-z_]+ .*$"))
                names.add(line.trim().split(" ")[0]);
        }
        return names;
    }

    @Test
    public void testHelpListsTheCommand()
    {
        assertThat(helpCommands()).containsOnlyOnce("dynamicsnitchscores");
    }

    @Test
    public void testHelpStillListsEveryEarlierCommand()
    {
        assertThat(EARLIER_COMMANDS).hasSize(149).doesNotHaveDuplicates();
        assertThat(helpCommands()).containsAll(EARLIER_COMMANDS);
    }

    @Test
    public void testOneRowForEachEntryOfTheMap() throws Exception
    {
        Map<String, Integer> samples = new HashMap<>();
        samples.put("127.0.0.4", 100);
        samples.put("127.0.0.2", 25);
        samples.put("127.0.0.3", 50);
        sample(samples);
        Map<String, Double> map = snitch().getScoresWithPort();
        assertThat(map).hasSize(3);

        ToolRunner.ToolResult result = nodetool("dynamicsnitchscores");
        assertThat(result.getExitCode()).as("the exit status").isZero();
        List<String> lines = lines(result);
        assertThat(lines).hasSize(1 + map.size());
        assertThat(lines.get(0)).isEqualTo("Endpoint  Score");
        assertThat(lines.subList(1, lines.size())).containsExactly("127.0.0.2 0.25000000",
                                                                    "127.0.0.3 0.50000000",
                                                                    "127.0.0.4 1.00000000");
        for (String key : map.keySet())
            assertThat(lines).filteredOn(line -> line.startsWith(key.substring(1, key.indexOf(':')) + ' ')).hasSize(1);
    }

    @Test
    public void testRowsWithEqualScoresAreOrderedByKey() throws Exception
    {
        Map<String, Integer> samples = new HashMap<>();
        samples.put("127.0.0.2", 40);
        samples.put("127.0.0.20", 40);
        samples.put("127.0.0.3", 40);
        sample(samples);

        ToolRunner.ToolResult result = nodetool("dynamicsnitchscores");
        assertThat(result.getExitCode()).isZero();
        List<String> lines = lines(result);
        assertThat(lines).containsExactly("Endpoint   Score",
                                          "127.0.0.20 1.00000000",
                                          "127.0.0.2  1.00000000",
                                          "127.0.0.3  1.00000000");
    }

    @Test
    public void testAddressWithoutAndWithThePort() throws Exception
    {
        Map<String, Integer> samples = new HashMap<>();
        samples.put("127.0.0.2", 10);
        samples.put("0:0:0:0:0:0:0:1", 20);
        sample(samples);
        assertThat(snitch().getScoresWithPort()).containsOnlyKeys("/127.0.0.2:7000", "/[0:0:0:0:0:0:0:1]:7000");

        ToolRunner.ToolResult without = nodetool("dynamicsnitchscores");
        assertThat(without.getExitCode()).isZero();
        assertThat(lines(without)).containsExactly("Endpoint        Score",
                                                   "127.0.0.2       0.50000000",
                                                   "0:0:0:0:0:0:0:1 1.00000000");

        ToolRunner.ToolResult with = nodetool("-pp", "dynamicsnitchscores");
        assertThat(with.getExitCode()).isZero();
        assertThat(lines(with)).containsExactly("Endpoint               Score",
                                                "127.0.0.2:7000         0.50000000",
                                                "[0:0:0:0:0:0:0:1]:7000 1.00000000");
    }

    @Test
    public void testSnitchWithNoScorePrintsTheNoScoresLine()
    {
        ToolRunner.ToolResult result = nodetool("dynamicsnitchscores");
        assertThat(result.getExitCode()).isZero();
        assertThat(lines(result)).containsExactly("The dynamic snitch on this node does not hold any scores");
    }

    @Test
    public void testSnitchOffPrintsTheOffLine() throws Exception
    {
        turnTheDynamicSnitchOff();
        ToolRunner.ToolResult result = nodetool("dynamicsnitchscores");
        assertThat(result.getExitCode()).isZero();
        assertThat(lines(result)).containsExactly("The dynamic snitch is not enabled on this node");
        assertThat(result.getStdout() + result.getStderr()).doesNotContain("Server is not initialized yet");
    }

    @Test
    public void testMBeanOfTheSnitchGonePrintsTheOffLine() throws Exception
    {
        DynamicEndpointSnitch snitch = snitch();
        MBeanWrapper.instance.unregisterMBean(SNITCH_MBEAN);
        try
        {
            ToolRunner.ToolResult result = nodetool("dynamicsnitchscores");
            assertThat(result.getExitCode()).isZero();
            assertThat(lines(result)).containsExactly("The dynamic snitch is not enabled on this node");
            assertThat(result.getStdout() + result.getStderr()).doesNotContain("Server is not initialized yet");
            assertThat(DatabaseDescriptor.getEndpointSnitch()).isSameAs(snitch);
        }
        finally
        {
            MBeanWrapper.instance.registerMBean(snitch, SNITCH_MBEAN);
        }
    }

    @Test
    public void testAgreesWithDescribeCluster() throws Exception
    {
        assertThat(describeClusterSnitchLine()).isEqualTo("DynamicEndPointSnitch: enabled");
        assertThat(lines(nodetool("dynamicsnitchscores"))).doesNotContain("The dynamic snitch is not enabled on this node");

        turnTheDynamicSnitchOff();
        assertThat(describeClusterSnitchLine()).isEqualTo("DynamicEndPointSnitch: disabled");
        assertThat(lines(nodetool("dynamicsnitchscores"))).containsExactly("The dynamic snitch is not enabled on this node");
    }

    @Test
    public void testDescribeClusterPrintsItsSnitchLinesAsBefore() throws Exception
    {
        List<String> on = describeCluster();
        assertThat(on).contains("Snitch: org.apache.cassandra.locator.SimpleSnitch", "DynamicEndPointSnitch: enabled");

        turnTheDynamicSnitchOff();
        List<String> off = describeCluster();
        assertThat(off).contains("Snitch: org.apache.cassandra.locator.SimpleSnitch", "DynamicEndPointSnitch: disabled");
    }

    @Test
    public void testNodeIsUnchangedByARun() throws Exception
    {
        Map<String, Integer> samples = new HashMap<>();
        samples.put("127.0.0.2", 30);
        samples.put("127.0.0.3", 60);
        sample(samples);
        DynamicEndpointSnitch snitch = snitch();
        Map<String, Double> scores = snitch.getScoresWithPort();
        double severity = snitch.getSeverity();
        int update = snitch.getUpdateInterval();
        int reset = snitch.getResetInterval();
        double badness = snitch.getBadnessThreshold();

        assertThat(nodetool("dynamicsnitchscores").getExitCode()).isZero();

        assertThat(DatabaseDescriptor.getEndpointSnitch()).isSameAs(snitch);
        snitch.updateScores();
        assertThat(snitch.getScoresWithPort()).isEqualTo(scores);
        assertThat(snitch.getSeverity()).isEqualTo(severity);
        assertThat(snitch.getUpdateInterval()).isEqualTo(update);
        assertThat(snitch.getResetInterval()).isEqualTo(reset);
        assertThat(snitch.getBadnessThreshold()).isEqualTo(badness);
    }

    /** The lines of {@code nodetool describecluster}, each without the spaces round it. */
    private static List<String> describeCluster()
    {
        ToolRunner.ToolResult result = nodetool("describecluster");
        assertThat(result.getExitCode()).as("the exit status of describecluster").isZero();
        List<String> lines = new ArrayList<>();
        for (String line : result.getStdout().split("\\R"))
            lines.add(line.trim());
        return lines;
    }

    private static String describeClusterSnitchLine()
    {
        for (String line : describeCluster())
        {
            if (line.startsWith("DynamicEndPointSnitch: "))
                return line;
        }
        throw new AssertionError("describecluster printed no line on the dynamic snitch");
    }
}

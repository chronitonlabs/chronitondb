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


package org.chronitondb.metrics.upgrade;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.Set;

import com.vdurmont.semver4j.Semver;
import com.vdurmont.semver4j.Semver.SemverType;
import org.junit.Test;

import org.apache.cassandra.distributed.UpgradeableCluster;
import org.apache.cassandra.distributed.api.ConsistencyLevel;
import org.apache.cassandra.distributed.api.IInvokableInstance;
import org.apache.cassandra.distributed.api.IUpgradeableInstance;
import org.apache.cassandra.distributed.impl.AbstractCluster;
import org.apache.cassandra.distributed.shared.Versions;
import org.apache.cassandra.distributed.upgrade.UpgradeTestBase;
import org.apache.cassandra.metrics.CassandraMetricsRegistry;

import static org.apache.cassandra.distributed.api.Feature.GOSSIP;
import static org.apache.cassandra.distributed.api.Feature.NETWORK;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The compaction time metrics through the line's upgrade path and back. Two nodes of the pinned release of Apache
 * Cassandra, one of which moves to the line and then back, while the other stays as the node without the metrics.
 */
public class CompactionTimingUpgradeTest extends UpgradeTestBase
{
    private static final String KS = "compaction_timing_upgrade";
    private static final String TABLE = KS + ".tbl";
    private static final String FEATURE_PREFIX = "org.chronitondb.";
    private static final String TIMER_PREFIX = FEATURE_PREFIX + "metrics.CompactionTiming.CompactionTime.";
    private static final String NODE_TIMER = TIMER_PREFIX + "all";
    private static final String TABLE_TIMER = TIMER_PREFIX + TABLE;

    @Test
    public void testMetricsOnEachNodeThroughUpgradeAndRollback() throws Throwable
    {
        Versions.Version release = Versions.find().get(pinnedRelease());
        Versions.Version line = AbstractCluster.CURRENT_VERSION;

        try (UpgradeableCluster cluster = UpgradeableCluster.create(2, release, config -> config.with(GOSSIP, NETWORK)))
        {
            cluster.schemaChange("CREATE KEYSPACE " + KS + " WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 2}");
            cluster.schemaChange("CREATE TABLE " + TABLE + " (pk int PRIMARY KEY, v int)");
            assertNoFeatureName(cluster.get(1));
            assertNoFeatureName(cluster.get(2));
            int rows = write(cluster, 1, 0);

            // One node of the line beside one of the pinned release.
            restartOn(cluster.get(1), line);
            assertThat(featureNames(cluster.get(1))).as("names of the feature on the node of the line").contains(NODE_TIMER, TABLE_TIMER);
            assertNoFeatureName(cluster.get(2));
            rows = write(cluster, 1, rows);
            rows = write(cluster, 2, rows);
            readEveryRow(cluster, rows);

            long nodeBefore = timerCount(cluster.get(1), NODE_TIMER);
            long tableBefore = timerCount(cluster.get(1), TABLE_TIMER);
            for (int n = 1; n <= 2; n++)
            {
                cluster.get(n).flush(KS);
                rows = write(cluster, n, rows);
                cluster.get(n).flush(KS);
                assertThat(cluster.get(n).nodetoolResult("compact", KS, "tbl").getRc()).as("the exit status of the compaction on node %s", n).isZero();
            }
            assertThat(timerCount(cluster.get(1), NODE_TIMER)).as("the count of the node of the line").isGreaterThan(nodeBefore);
            assertThat(timerCount(cluster.get(1), TABLE_TIMER)).as("the count of the table on the node of the line").isGreaterThan(tableBefore);
            readEveryRow(cluster, rows);

            // Back to the pinned release, then a read that only the sstables of node 1 serve.
            cluster.get(1).flush(KS);
            restartOn(cluster.get(1), release);
            assertNoFeatureName(cluster.get(1));
            Object[][] local = cluster.get(1).executeInternal("SELECT pk, v FROM " + TABLE);
            Set<Integer> keys = new HashSet<>();
            for (Object[] row : local)
                keys.add((Integer) row[0]);
            assertThat(keys).as("rows that node 1 reads locally after the move back").hasSize(rows);
        }
    }

    /** The release that the line's upgrade source file pins, the one every upgrade test of the line starts from. */
    private static Semver pinnedRelease() throws IOException
    {
        for (String line : Files.readAllLines(Paths.get("tools", "chronitondb", "upgrade-source.txt"), StandardCharsets.UTF_8))
        {
            if (line.startsWith("version="))
                return new Semver(line.substring("version=".length()).trim(), SemverType.STRICT);
        }
        throw new AssertionError("tools/chronitondb/upgrade-source.txt has no line version=");
    }

    private static void restartOn(IUpgradeableInstance instance, Versions.Version version) throws Exception
    {
        instance.shutdown().get();
        instance.setVersion(version);
        instance.startup();
    }

    /** The names of the feature in the registry of the node, read by name inside it, which works on either release. */
    private static Set<String> featureNames(IUpgradeableInstance node)
    {
        Set<String> names = new HashSet<>();
        for (String name : node.metrics().getNames())
        {
            if (name.startsWith(FEATURE_PREFIX))
                names.add(name);
        }
        return names;
    }

    private static void assertNoFeatureName(IUpgradeableInstance node)
    {
        assertThat(featureNames(node)).as("names of the feature on node %s of the pinned release", node.config().num()).isEmpty();
    }

    /**
     * The count of a timer, read from the registry inside a node of the line, since the metrics reader of the test
     * cluster gives no count of a timer. The lambda is a class of the line, so a node of the pinned release cannot run it.
     */
    private static long timerCount(IUpgradeableInstance node, String name)
    {
        return ((IInvokableInstance) node).callOnInstance(() -> CassandraMetricsRegistry.Metrics.getTimers().get(name).getCount());
    }

    /** Writes the next two rows through the node {@code coordinator}, on both replicas, and returns the rows so far. */
    private static int write(UpgradeableCluster cluster, int coordinator, int rows)
    {
        for (int pk = rows + 1; pk <= rows + 2; pk++)
            cluster.coordinator(coordinator).execute("INSERT INTO " + TABLE + " (pk, v) VALUES (?, ?)", ConsistencyLevel.ALL, pk, pk);
        return rows + 2;
    }

    /** Reads the rows 1 to {@code rows} through each node, from both replicas. */
    private static void readEveryRow(UpgradeableCluster cluster, int rows)
    {
        for (int coordinator = 1; coordinator <= cluster.size(); coordinator++)
        {
            for (int pk = 1; pk <= rows; pk++)
            {
                Object[][] row = cluster.coordinator(coordinator).execute("SELECT v FROM " + TABLE + " WHERE pk = ?", ConsistencyLevel.ALL, pk);
                assertThat(row).as("row %s through node %s", pk, coordinator).hasDimensions(1, 1);
                assertThat(row[0][0]).isEqualTo(pk);
            }
        }
    }
}

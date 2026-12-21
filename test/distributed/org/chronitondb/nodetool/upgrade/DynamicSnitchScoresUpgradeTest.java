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

package org.chronitondb.nodetool.upgrade;

import com.vdurmont.semver4j.Semver;
import com.vdurmont.semver4j.Semver.SemverType;
import org.junit.Test;

import org.apache.cassandra.distributed.UpgradeableCluster;
import org.apache.cassandra.distributed.api.ConsistencyLevel;
import org.apache.cassandra.distributed.api.IUpgradeableInstance;
import org.apache.cassandra.distributed.impl.AbstractCluster;
import org.apache.cassandra.distributed.shared.Versions;
import org.apache.cassandra.distributed.upgrade.UpgradeTestBase;

import static org.apache.cassandra.distributed.api.Feature.GOSSIP;
import static org.apache.cassandra.distributed.api.Feature.NETWORK;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The command through the line's upgrade path and back. A cluster of Apache Cassandra 5.0.9 moves to the line one
 * node at a time and then back. The nodetool of a node of the line has the command, the one of a node of the release
 * ends with exit status 1 for it, and the cluster serves writes and reads through a node of each version and reads
 * every row back after it returns to the release.
 */
public class DynamicSnitchScoresUpgradeTest extends UpgradeTestBase
{
    /** The Apache Cassandra release this test starts from, the one {@code ApacheReleaseUpgradeTest} starts from. */
    private static final Semver APACHE_RELEASE = new Semver("5.0.9", SemverType.STRICT);

    @Test
    public void testCommandOnEachNodeThroughUpgradeAndRollback() throws Throwable
    {
        Versions.Version release = Versions.find().get(APACHE_RELEASE);
        Versions.Version line = AbstractCluster.CURRENT_VERSION;

        try (UpgradeableCluster cluster = init(UpgradeableCluster.create(2, release, config -> config.with(GOSSIP, NETWORK))))
        {
            cluster.schemaChange(withKeyspace("CREATE TABLE %s.tbl (pk int PRIMARY KEY, v int)"));
            int rows = 0;
            rows = write(cluster, 1, rows);
            assertNoCommand(cluster.get(1));
            assertNoCommand(cluster.get(2));

            // One node of the line beside one of the release.
            restartOn(cluster.get(1), line);
            assertCommand(cluster.get(1));
            assertNoCommand(cluster.get(2));
            rows = write(cluster, 1, rows);
            rows = write(cluster, 2, rows);
            readEveryRow(cluster, rows);
            assertCommand(cluster.get(1));

            // Every node of the line.
            restartOn(cluster.get(2), line);
            assertCommand(cluster.get(1));
            assertCommand(cluster.get(2));
            rows = write(cluster, 2, rows);
            readEveryRow(cluster, rows);
            cluster.get(1).flush(KEYSPACE);
            cluster.get(2).flush(KEYSPACE);

            // Back to the release, one node at a time.
            restartOn(cluster.get(1), release);
            assertNoCommand(cluster.get(1));
            assertCommand(cluster.get(2));
            rows = write(cluster, 1, rows);
            readEveryRow(cluster, rows);

            restartOn(cluster.get(2), release);
            assertNoCommand(cluster.get(1));
            assertNoCommand(cluster.get(2));
            readEveryRow(cluster, rows);
        }
    }

    private static void restartOn(IUpgradeableInstance instance, Versions.Version version) throws Exception
    {
        instance.shutdown().get();
        instance.setVersion(version);
        instance.startup();
    }

    /** The nodetool of a node of the line runs the command and ends with exit status 0. */
    private static void assertCommand(IUpgradeableInstance node)
    {
        assertThat(node.nodetoolResult("dynamicsnitchscores").getRc()).as("the exit status on node %s of the line", node.config().num()).isZero();
    }

    /** The nodetool of a node of the release does not know the command and ends with exit status 1. */
    private static void assertNoCommand(IUpgradeableInstance node)
    {
        assertThat(node.nodetoolResult("dynamicsnitchscores").getRc()).as("the exit status on node %s of the release", node.config().num()).isEqualTo(1);
    }

    /** Writes the next two rows through the node {@code coordinator}, on both replicas, and returns the rows so far. */
    private static int write(UpgradeableCluster cluster, int coordinator, int rows)
    {
        for (int pk = rows + 1; pk <= rows + 2; pk++)
            cluster.coordinator(coordinator).execute(withKeyspace("INSERT INTO %s.tbl (pk, v) VALUES (?, ?)"), ConsistencyLevel.ALL, pk, pk);
        return rows + 2;
    }

    /** Reads the rows 1 to {@code rows} through each node, from both replicas. */
    private static void readEveryRow(UpgradeableCluster cluster, int rows)
    {
        for (int coordinator = 1; coordinator <= cluster.size(); coordinator++)
        {
            for (int pk = 1; pk <= rows; pk++)
            {
                Object[][] row = cluster.coordinator(coordinator).execute(withKeyspace("SELECT v FROM %s.tbl WHERE pk = ?"), ConsistencyLevel.ALL, pk);
                assertThat(row).as("row %s through node %s", pk, coordinator).hasDimensions(1, 1);
                assertThat(row[0][0]).isEqualTo(pk);
            }
        }
    }
}

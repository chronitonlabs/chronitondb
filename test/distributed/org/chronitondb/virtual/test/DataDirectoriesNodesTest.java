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


package org.chronitondb.virtual.test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import com.datastax.driver.core.ColumnMetadata;
import com.datastax.driver.core.PreparedStatement;
import com.datastax.driver.core.Row;
import com.datastax.driver.core.SimpleStatement;
import com.datastax.driver.core.TableMetadata;
import org.apache.cassandra.config.DatabaseDescriptor;
import org.apache.cassandra.distributed.Cluster;
import org.apache.cassandra.distributed.api.IInvokableInstance;
import org.apache.cassandra.distributed.test.TestBaseImpl;
import org.chronitondb.virtual.DataDirectoriesTable;

import static org.apache.cassandra.distributed.api.Feature.GOSSIP;
import static org.apache.cassandra.distributed.api.Feature.NATIVE_PROTOCOL;
import static org.apache.cassandra.distributed.api.Feature.NETWORK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.withSession;

/**
 * Each node of a cluster answers a read of the data directories table through the driver from its own directories.
 */
public class DataDirectoriesNodesTest extends TestBaseImpl
{
    private static final String TABLE = "system_views." + DataDirectoriesTable.TABLE_NAME;
    private static Cluster cluster;

    @BeforeClass
    public static void startCluster() throws IOException
    {
        cluster = Cluster.build(2).withConfig(config -> config.with(GOSSIP, NETWORK, NATIVE_PROTOCOL)).start();
    }

    @AfterClass
    public static void closeCluster()
    {
        if (cluster != null)
            cluster.close();
    }

    @Test
    public void testEachNodeAnswersThroughTheDriver()
    {
        Set<String> definitions = new HashSet<>();
        for (IInvokableInstance node : cluster)
        {
            Set<String> expected = directoriesOf(node);
            withSession(node, session -> {
                assertThat(pathsOf(session.execute("SELECT * FROM " + TABLE))).as("a simple read").containsExactlyInAnyOrderElementsOf(expected);

                PreparedStatement prepared = session.prepare("SELECT path, total_bytes, free_bytes FROM " + TABLE);
                assertThat(pathsOf(session.execute(prepared.bind()))).as("a prepared read").containsExactlyInAnyOrderElementsOf(expected);

                SimpleStatement paged = new SimpleStatement("SELECT path FROM " + TABLE);
                paged.setFetchSize(1);
                assertThat(pathsOf(session.execute(paged))).as("a read in pages of one row").containsExactlyInAnyOrderElementsOf(expected);

                StringBuilder described = new StringBuilder();
                for (Row row : session.execute("DESCRIBE TABLE " + TABLE))
                    described.append(row.getString("create_statement")).append('\n');
                assertThat(described.toString()).contains("VIRTUAL TABLE " + TABLE + " (")
                                                .contains("path text PRIMARY KEY")
                                                .contains("free_bytes bigint")
                                                .contains("total_bytes bigint");

                TableMetadata table = session.getCluster().getMetadata().getKeyspace("system_views").getTable(DataDirectoriesTable.TABLE_NAME);
                assertThat(table).as("the driver's metadata of the table").isNotNull();
                Map<String, String> columns = new HashMap<>();
                for (ColumnMetadata column : table.getColumns())
                    columns.put(column.getName(), column.getType().toString());
                assertThat(columns).containsOnlyKeys("path", "total_bytes", "free_bytes");
                assertThat(table.getPartitionKey()).extracting(ColumnMetadata::getName).containsExactly("path");

                definitions.add(described + " " + new TreeMap<>(columns));
            });
        }
        assertThat(definitions).as("the definitions the nodes give").hasSize(1);
    }

    @Test
    public void testEachNodeShowsItsOwnDirectories()
    {
        Map<Integer, Set<String>> byNode = new HashMap<>();
        for (IInvokableInstance node : cluster)
            byNode.put(node.config().num(), directoriesOf(node));
        assertThat(byNode.get(1)).doesNotContainAnyElementsOf(byNode.get(2));

        for (IInvokableInstance node : cluster)
        {
            Set<String> own = byNode.get(node.config().num());
            withSession(node, session -> {
                List<String> paths = new ArrayList<>();
                for (Row row : session.execute("SELECT * FROM " + TABLE))
                {
                    String path = row.getString("path");
                    paths.add(path);
                    try
                    {
                        long total = Files.getFileStore(Paths.get(path)).getTotalSpace();
                        assertThat(row.getLong("total_bytes")).as("total_bytes of %s", path).isEqualTo(total);
                    }
                    catch (IOException e)
                    {
                        throw new AssertionError("the file store of " + path + " cannot be read", e);
                    }
                }
                assertThat(paths).containsExactlyInAnyOrderElementsOf(own);
            });
        }
    }

    /**
     * The data directories of the node's configuration, each as the text of the path object the node holds for it.
     */
    private static Set<String> directoriesOf(IInvokableInstance node)
    {
        String[] locations = node.callOnInstance(() -> DatabaseDescriptor.getAllDataFileLocations());
        Set<String> paths = new LinkedHashSet<>();
        for (String location : locations)
            paths.add(Paths.get(location).toString());
        assertThat(paths).as("the data directories of node %s", node.config().num()).isNotEmpty();
        return paths;
    }

    private static List<String> pathsOf(Iterable<Row> rows)
    {
        List<String> paths = new ArrayList<>();
        for (Row row : rows)
            paths.add(row.getString("path"));
        return paths;
    }
}

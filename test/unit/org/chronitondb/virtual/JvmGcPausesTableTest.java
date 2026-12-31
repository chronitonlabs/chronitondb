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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.common.collect.ImmutableMap;
import org.junit.BeforeClass;
import org.junit.Test;

import com.datastax.driver.core.ResultSet;
import com.datastax.driver.core.Row;
import org.apache.cassandra.cql3.CQLTester;
import org.apache.cassandra.service.CassandraDaemon;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The garbage collection pauses table on a test node with the native protocol: its definition, its one row, and
 * which reads end the interval. No garbage collection listener runs on a test node, so the only durations the
 * interval of the node holds are those this test adds.
 * The table is named here by its text and not by the constant of the table class.
 */
public class JvmGcPausesTableTest extends CQLTester
{
    private static final String TABLE = "system_views.jvm_gc_pauses";
    private static final String READ_LOCAL = "SELECT * FROM " + TABLE + " WHERE key = 'local'";

    @BeforeClass
    public static void setUpClass()
    {
        CQLTester.setUpClass();
        requireNetwork();
        CassandraDaemon.getInstanceForTesting().setupVirtualKeyspaces();
    }

    @Test
    public void testNodeHoldsTheTableAndAnswersARead()
    {
        readLocal();
        assertThat(executeNet("SELECT table_name FROM system_virtual_schema.tables " +
                              "WHERE keyspace_name = 'system_views' AND table_name = 'jvm_gc_pauses'").all()).hasSize(1);
        assertThat(executeNet("SELECT * FROM " + TABLE).all()).isNotEmpty();
    }

    @Test
    public void testTableHasTheKeyAndTheFourColumns()
    {
        readLocal();
        ResultSet columns = executeNet("SELECT column_name, kind, type FROM system_virtual_schema.columns " +
                                       "WHERE keyspace_name = 'system_views' AND table_name = 'jvm_gc_pauses'");
        Map<String, String> kinds = new HashMap<>();
        Map<String, String> types = new HashMap<>();
        for (Row row : columns)
        {
            kinds.put(row.getString("column_name"), row.getString("kind"));
            types.put(row.getString("column_name"), row.getString("type"));
        }
        assertThat(kinds).isEqualTo(ImmutableMap.of("key", "partition_key",
                                                     "interval_millis", "regular",
                                                     "pause_count", "regular",
                                                     "total_pause_millis", "regular",
                                                     "max_pause_millis", "regular"));
        assertThat(types).isEqualTo(ImmutableMap.of("key", "text",
                                                    "interval_millis", "bigint",
                                                    "pause_count", "bigint",
                                                    "total_pause_millis", "bigint",
                                                    "max_pause_millis", "bigint"));
    }

    @Test
    public void testReadGivesOneRowWithTheKeyLocal()
    {
        readLocal();
        assertThat(executeNet("SELECT * FROM " + TABLE).all()).as("the rows of a read of all rows")
                                                              .extracting(row -> row.getString("key"))
                                                              .containsExactly("local");
        assertThat(executeNet(READ_LOCAL).all()).as("the rows of a read of the key local")
                                                .extracting(row -> row.getString("key"))
                                                .containsExactly("local");
    }

    @Test
    public void testReadOfAnotherKeyGivesNoRowAndEndsNothing()
    {
        readLocal();
        add(3, 4);
        assertThat(executeNet("SELECT * FROM " + TABLE + " WHERE key = 'other'").all()).as("the rows of the key other").isEmpty();
        assertPauses(readLocal(), 2, 7, 4);

        add(2, 9);
        List<Row> rows = executeNetWithPaging("SELECT * FROM " + TABLE + " WHERE key IN ('local', 'other')", 1).all();
        assertThat(rows).as("the rows of a paged read of local and another key")
                        .extracting(row -> row.getString("key"))
                        .containsExactly("local");
        assertPauses(rows.get(0), 2, 11, 9);
    }

    @Test
    public void testTokenRangeThatLeavesOutLocalEndsNothing()
    {
        readLocal();
        add(5, 1, 6);
        assertThat(executeNet("SELECT * FROM " + TABLE + " WHERE token(key) > token('local')").all())
            .as("the rows after the token of local").isEmpty();
        assertThat(executeNet("SELECT * FROM " + TABLE + " WHERE token(key) < token('local')").all())
            .as("the rows before the token of local").isEmpty();
        assertPauses(readLocal(), 3, 12, 6);
    }

    @Test
    public void testPagedReadEndsTheIntervalOnce()
    {
        readLocal();

        // Durations added between the first page and the end of a paged statement must reach the next statement,
        // so a later page that ended the interval would lose them.
        add(3, 5);
        ResultSet all = executeNetWithPaging("SELECT * FROM " + TABLE, 1);
        assertFirstPageHasOneRowAndAPagingState(all, "a read of all rows");
        assertPauses(all.one(), 2, 8, 5);
        add(6);
        assertThat(all.all()).as("the rows of the later pages of a read of all rows").isEmpty();
        assertThat(all.isFullyFetched()).isTrue();

        // A read of one partition of a table with no clustering column is done after its one row, so the node
        // sends no paging state for it and the client asks for no second page.
        add(1);
        ResultSet local = executeNetWithPaging(READ_LOCAL, 1);
        assertThat(local.getExecutionInfo().getPagingState()).as("the paging state of a read of the key local").isNull();
        assertThat(local.getAvailableWithoutFetching()).as("the rows of the first page of a read of the key local").isEqualTo(1);
        assertPauses(local.one(), 2, 7, 6);
        add(4);
        assertThat(local.all()).as("the rows of the later pages of a read of the key local").isEmpty();
        assertThat(local.isFullyFetched()).isTrue();

        add(2);
        assertPauses(readLocal(), 2, 6, 4);
    }

    @Test
    public void testFilterThatLeavesTheRowOutStillEndsTheInterval()
    {
        readLocal();
        add(2, 8, 3);
        assertThat(executeNet("SELECT * FROM " + TABLE + " WHERE pause_count > 10").all())
            .as("the rows of a read whose filter leaves the row out").isEmpty();
        assertPauses(readLocal(), 0, 0, 0);
    }

    @Test
    public void testReadsThatShowNoCountStillEndTheInterval()
    {
        readLocal();
        add(4, 6);
        assertPauses(readLocal(), 2, 10, 6);

        add(2, 3);
        assertThat(executeNet("SELECT COUNT(*) FROM " + TABLE).one().getLong(0)).as("the count of rows").isEqualTo(1L);
        assertPauses(readLocal(), 0, 0, 0);

        add(5);
        List<Row> keys = executeNet("SELECT key FROM " + TABLE).all();
        assertThat(keys).as("the rows of a read of the key column").extracting(row -> row.getString("key")).containsExactly("local");
        assertThat(keys.get(0).getColumnDefinitions().size()).as("the columns of a read of the key column").isEqualTo(1);
        assertPauses(readLocal(), 0, 0, 0);

        add(7);
        assertThat(executeNet("SELECT * FROM " + TABLE + " WHERE key > 'm'").all()).as("the rows of a key slice").isEmpty();
        assertPauses(readLocal(), 0, 0, 0);
    }

    @Test
    public void testWritesAndTruncationAreRefused()
    {
        readLocal();
        assertThatThrownBy(() -> executeNet("INSERT INTO " + TABLE + " (key, pause_count) VALUES ('local', 1)"))
            .hasMessageContaining("Modification is not supported by table " + TABLE);
        assertThatThrownBy(() -> executeNet("UPDATE " + TABLE + " SET pause_count = 1 WHERE key = 'local'"))
            .hasMessageContaining("Modification is not supported by table " + TABLE);
        assertThatThrownBy(() -> executeNet("DELETE FROM " + TABLE + " WHERE key = 'local'"))
            .hasMessageContaining("Modification is not supported by table " + TABLE);
        assertThatThrownBy(() -> executeNet("TRUNCATE " + TABLE))
            .hasMessageContaining("Truncation is not supported by table " + TABLE);
    }

    /**
     * Reads the key local, which ends the interval that is open, and returns its one row.
     */
    private Row readLocal()
    {
        List<Row> rows = executeNet(READ_LOCAL).all();
        assertThat(rows).as("the rows of a read of the key local").hasSize(1);
        return rows.get(0);
    }

    /**
     * Adds each duration to the interval of the node, as its garbage collection listener does.
     */
    private static void add(long... durations)
    {
        for (long duration : durations)
            GcPauseInterval.instance.add(duration);
    }

    private static void assertFirstPageHasOneRowAndAPagingState(ResultSet result, String read)
    {
        assertThat(result.getExecutionInfo().getPagingState()).as("the paging state of the first page of %s", read).isNotNull();
        assertThat(result.getAvailableWithoutFetching()).as("the rows of the first page of %s", read).isEqualTo(1);
    }

    private static void assertPauses(Row row, long count, long total, long max)
    {
        assertThat(row.getString("key")).isEqualTo("local");
        assertThat(row.getLong("pause_count")).as("pause_count").isEqualTo(count);
        assertThat(row.getLong("total_pause_millis")).as("total_pause_millis").isEqualTo(total);
        assertThat(row.getLong("max_pause_millis")).as("max_pause_millis").isEqualTo(max);
        assertThat(row.getLong("interval_millis")).as("interval_millis").isNotNegative();
    }
}

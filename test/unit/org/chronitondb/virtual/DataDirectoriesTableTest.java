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
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.core.AppenderBase;
import com.datastax.driver.core.ResultSet;
import com.datastax.driver.core.Row;
import org.apache.cassandra.concurrent.ExecutorFactory;
import org.apache.cassandra.config.DatabaseDescriptor;
import org.apache.cassandra.cql3.CQLTester;
import org.apache.cassandra.db.ConsistencyLevel;
import org.apache.cassandra.db.Directories;
import org.apache.cassandra.db.virtual.VirtualKeyspace;
import org.apache.cassandra.db.virtual.VirtualKeyspaceRegistry;
import org.apache.cassandra.exceptions.OverloadedException;
import org.apache.cassandra.io.util.File;
import org.apache.cassandra.service.CassandraDaemon;
import org.apache.cassandra.transport.ProtocolVersion;
import org.apache.cassandra.transport.SimpleClient;
import org.apache.cassandra.transport.messages.ResultMessage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * The data directories table on a test node with the native protocol: its definition, its rows against the data
 * directories and the file systems of the node, reads by keys, and a refused read as a client sees it.
 */
public class DataDirectoriesTableTest extends CQLTester
{
    private static final String TABLE = "system_views." + DataDirectoriesTable.TABLE_NAME;
    private static final String TEST_KEYSPACE = "chronitondb_test_directories_net";
    private static final String TEST_TABLE = TEST_KEYSPACE + '.' + DataDirectoriesTable.TABLE_NAME;
    // The text a client reads is written out here and not taken from the table class, so a change of the text
    // fails this test, as the reference page and the design record give it.
    // The widest change of the usable space between the two readings of one attempt that the free space test takes. The
    // reserve of a node, 50 MiB by default, is far wider, so a value less the reserve lies outside the readings.
    private static final long WIDEST_CHANGE = 4L << 20;
    private static final String REFUSED = "Cannot read system_views.data_directories: an earlier read of the table still runs on this node";

    private static Path root;

    @BeforeClass
    public static void setUpClass()
    {
        CQLTester.setUpClass();
        requireNetwork();
        CassandraDaemon.getInstanceForTesting().setupVirtualKeyspaces();
    }

    @BeforeClass
    public static void makeRoot() throws IOException
    {
        root = Files.createTempDirectory("data-directories-table").toRealPath();
    }

    @AfterClass
    public static void removeRoot()
    {
        new File(root).deleteRecursive();
    }

    @Test
    public void testNodeHoldsTheTableAndAnswersARead()
    {
        assertThat(executeNet("SELECT * FROM " + TABLE).all()).isNotEmpty();
    }

    @Test
    public void testTableHasTheKeyAndTheTwoColumns()
    {
        ResultSet columns = executeNet("SELECT column_name, kind, type FROM system_virtual_schema.columns " +
                                       "WHERE keyspace_name = 'system_views' AND table_name = ?", DataDirectoriesTable.TABLE_NAME);
        Map<String, String> kinds = new HashMap<>();
        Map<String, String> types = new HashMap<>();
        for (Row row : columns)
        {
            kinds.put(row.getString("column_name"), row.getString("kind"));
            types.put(row.getString("column_name"), row.getString("type"));
        }
        assertThat(kinds).isEqualTo(ImmutableMap.of("path", "partition_key",
                                                     "total_bytes", "regular",
                                                     "free_bytes", "regular"));
        assertThat(types).isEqualTo(ImmutableMap.of("path", "text",
                                                    "total_bytes", "bigint",
                                                    "free_bytes", "bigint"));
    }

    @Test
    public void testReadGivesOneRowForEachDataDirectoryOfTheNode()
    {
        Set<String> expected = new LinkedHashSet<>();
        for (String location : DatabaseDescriptor.getAllDataFileLocations())
            expected.add(Paths.get(location).toString());

        List<String> paths = new ArrayList<>();
        for (Row row : executeNet("SELECT path FROM " + TABLE))
            paths.add(row.getString("path"));
        assertThat(paths).containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    public void testReadByKeysGivesTheRowsNamed() throws IOException
    {
        List<Directories.DataDirectory> directories = directories("keys-1", "keys-2", "keys-3");
        register(new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, path -> fixedStore()));
        String first = directories.get(0).location.path();
        String second = directories.get(1).location.path();
        String none = root + "/no-such-directory";

        assertThat(pathsOf(executeNet("SELECT path FROM " + TEST_TABLE + " WHERE path = ?", first))).containsExactly(first);
        assertThat(pathsOf(executeNet("SELECT path FROM " + TEST_TABLE + " WHERE path = ?", none))).isEmpty();
        assertThat(pathsOf(executeNet("SELECT path FROM " + TEST_TABLE + " WHERE path IN ?", ImmutableList.of(first, first, second, none))))
            .containsExactlyInAnyOrder(first, second);
    }

    @Test
    public void testAStatementWithManyKeysAsksOnlyForTheKeysThatNameADirectory() throws IOException
    {
        List<Directories.DataDirectory> directories = directories("many-1", "many-2", "many-3");
        AtomicInteger calls = new AtomicInteger();
        register(new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, path -> { calls.incrementAndGet(); return fixedStore(); }));

        List<String> keys = new ArrayList<>();
        for (int i = 0; i < 1000; i++)
            keys.add(root + "/no-directory-" + i);
        assertThat(pathsOf(executeNet("SELECT path FROM " + TEST_TABLE + " WHERE path IN ?", keys))).isEmpty();
        assertThat(calls.get()).as("calls of the look up for keys of no data directory").isZero();

        List<String> withDirectories = new ArrayList<>(keys);
        for (Directories.DataDirectory directory : directories)
            withDirectories.add(directory.location.path());
        List<String> paths = pathsOf(executeNet("SELECT path FROM " + TEST_TABLE + " WHERE path IN ?", withDirectories));
        assertThat(paths).containsExactlyInAnyOrder(directories.get(0).location.path(),
                                                    directories.get(1).location.path(),
                                                    directories.get(2).location.path());
        assertThat(calls.get()).as("calls of the look up, three for each of three reads").isLessThanOrEqualTo(9);
    }

    @Test
    public void testTotalIsTheSizeOfTheFileSystem() throws IOException
    {
        List<Row> rows = executeNet("SELECT * FROM " + TABLE).all();
        assertThat(rows).isNotEmpty();
        for (Row row : rows)
        {
            String path = row.getString("path");
            long total = Files.getFileStore(Paths.get(path)).getTotalSpace();
            assertThat(row.getLong("total_bytes")).as("total_bytes of %s", path).isEqualTo(total);
        }
    }

    @Test
    public void testFreeIsTheUsableSpaceOfTheFileSystem() throws IOException
    {
        Set<String> paths = new LinkedHashSet<>(pathsOf(executeNet("SELECT path FROM " + TABLE)));
        assertThat(paths).isNotEmpty();
        for (String path : paths)
        {
            FileStore store = Files.getFileStore(Paths.get(path));
            // Other processes write to a shared disk, so the usable space can change between two readings, and on a
            // busy disk it changes in every attempt. An attempt counts when the two readings differ by at most 4 MiB
            // and the table's value lies between the usable space before the read and the usable space after it, both
            // included. A table that reports some other value, such as the usable space less the reserve of the node,
            // 50 MiB by default, lies outside them.
            List<String> seen = new ArrayList<>();
            boolean matched = false;
            for (int attempt = 0; attempt < 50 && !matched; attempt++)
            {
                long before = store.getUsableSpace();
                long free = executeNet("SELECT free_bytes FROM " + TABLE + " WHERE path = ?", path).one().getLong("free_bytes");
                long after = store.getUsableSpace();
                matched = Math.abs(before - after) <= WIDEST_CHANGE && Math.min(before, after) <= free && free <= Math.max(before, after);
                seen.add(before + " " + free + " " + after);
            }
            assertThat(matched).as("free_bytes of %s between the usable space read before and after it, at most 4 MiB apart, readings %s", path, seen).isTrue();
        }
    }

    @Test
    public void testWritesAndTruncationAreRefused()
    {
        assertThatThrownBy(() -> executeNet("INSERT INTO " + TABLE + " (path, total_bytes) VALUES ('x', 1)"))
            .hasMessageContaining("Modification is not supported by table " + TABLE);
        assertThatThrownBy(() -> executeNet("UPDATE " + TABLE + " SET total_bytes = 1 WHERE path = 'x'"))
            .hasMessageContaining("Modification is not supported by table " + TABLE);
        assertThatThrownBy(() -> executeNet("DELETE FROM " + TABLE + " WHERE path = 'x'"))
            .hasMessageContaining("Modification is not supported by table " + TABLE);
        assertThatThrownBy(() -> executeNet("TRUNCATE " + TABLE))
            .hasMessageContaining("Truncation is not supported by table " + TABLE);
    }

    @Test
    public void testARefusedReadReachesTheClientAsTheOverloadedErrorAndIsNotLogged() throws Exception
    {
        List<Directories.DataDirectory> directories = directories("refused-1");
        CountDownLatch called = new CountDownLatch(1);
        CountDownLatch released = new CountDownLatch(1);
        AtomicInteger calls = new AtomicInteger();
        register(new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, path -> {
            if (calls.incrementAndGet() == 1)
            {
                called.countDown();
                try
                {
                    released.await(60, TimeUnit.SECONDS);
                }
                catch (InterruptedException e)
                {
                    throw new IOException(e);
                }
            }
            return fixedStore();
        }));

        ProtocolVersion version = ProtocolVersion.CURRENT;
        AtomicReference<Object> firstAnswer = new AtomicReference<>();
        try (SimpleClient firstClient = newSimpleClient(version); SimpleClient secondClient = newSimpleClient(version))
        {
            Thread first = ExecutorFactory.Global.executorFactory().startThread("data directories first read", () -> {
                try
                {
                    firstAnswer.set(firstClient.execute("SELECT * FROM " + TEST_TABLE, ConsistencyLevel.ONE));
                }
                catch (Throwable t)
                {
                    firstAnswer.set(t);
                }
            });
            assertThat(called.await(10, TimeUnit.SECONDS)).as("the first read called the look up").isTrue();

            ResultMessage.Prepared prepared = secondClient.prepare("SELECT * FROM " + TEST_TABLE);
            Events events = new Events();
            ch.qos.logback.classic.Logger rootLogger = (ch.qos.logback.classic.Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
            rootLogger.addAppender(events);
            try
            {
                assertRefused(catchThrowable(() -> secondClient.execute("SELECT * FROM " + TEST_TABLE, ConsistencyLevel.ONE)));
                assertRefused(catchThrowable(() -> secondClient.executePrepared(prepared, ImmutableList.of(), ConsistencyLevel.ONE)));
            }
            finally
            {
                rootLogger.detachAppender(events);
            }
            assertThat(events.found).as("log events at WARN or ERROR of the refused reads").isEmpty();

            released.countDown();
            first.join(TimeUnit.SECONDS.toMillis(10));
            assertThat(firstAnswer.get()).as("the answer of the first read").isInstanceOf(ResultMessage.Rows.class);
            assertThat(((ResultMessage.Rows) firstAnswer.get()).result.size()).isEqualTo(1);
        }
        finally
        {
            released.countDown();
        }
    }

    /**
     * The node answered with an error, which the client of Apache Cassandra's tests gives as the cause of what it throws.
     */
    private static void assertRefused(Throwable thrown)
    {
        assertThat(thrown).as("what the second read threw").isNotNull();
        assertThat(thrown.getCause()).as("the error the node answered").isExactlyInstanceOf(OverloadedException.class).hasMessage(REFUSED);
    }

    /**
     * Collects the log events of every thread at WARN or at ERROR that name the test table or the text of a refusal.
     */
    private static final class Events extends AppenderBase<ILoggingEvent>
    {
        final List<String> found = new CopyOnWriteArrayList<>();

        Events()
        {
            start();
        }

        @Override
        protected void append(ILoggingEvent event)
        {
            if (!event.getLevel().isGreaterOrEqual(Level.WARN))
                return;
            StringBuilder text = new StringBuilder(String.valueOf(event.getFormattedMessage()));
            for (IThrowableProxy proxy = event.getThrowableProxy(); proxy != null; proxy = proxy.getCause())
                text.append(' ').append(proxy.getClassName()).append(' ').append(proxy.getMessage());
            String all = text.toString();
            if (all.contains(TEST_KEYSPACE) || all.contains(DataDirectoriesTable.TABLE_NAME) || all.contains("an earlier read of the table still runs"))
                found.add(event.getLevel() + " " + event.getThreadName() + " " + all);
        }
    }

    /**
     * A file store whose sizes are fixed.
     */
    private static FileStore fixedStore()
    {
        return new DataDirectoriesRowsTest.TestStore(1000, 400, 500);
    }

    private static List<Directories.DataDirectory> directories(String... names) throws IOException
    {
        List<Directories.DataDirectory> directories = new ArrayList<>();
        for (String name : names)
            directories.add(new Directories.DataDirectory(new File(Files.createDirectories(root.resolve(name)))));
        return directories;
    }

    private static void register(DataDirectoriesTable table)
    {
        VirtualKeyspaceRegistry.instance.register(new VirtualKeyspace(TEST_KEYSPACE, ImmutableList.of(table)));
    }

    private static List<String> pathsOf(ResultSet rows)
    {
        List<String> paths = new ArrayList<>();
        for (Row row : rows)
            paths.add(row.getString("path"));
        return paths;
    }
}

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
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileStore;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.FileAttributeView;
import java.nio.file.attribute.FileStoreAttributeView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import com.google.common.collect.ImmutableList;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import org.apache.cassandra.concurrent.ExecutorFactory;
import org.apache.cassandra.config.Config;
import org.apache.cassandra.config.DatabaseDescriptor;
import org.apache.cassandra.cql3.CQLTester;
import org.apache.cassandra.cql3.QueryProcessor;
import org.apache.cassandra.cql3.UntypedResultSet;
import org.apache.cassandra.db.DecoratedKey;
import org.apache.cassandra.db.Directories;
import org.apache.cassandra.db.marshal.UTF8Type;
import org.apache.cassandra.db.virtual.AbstractVirtualTable;
import org.apache.cassandra.db.virtual.VirtualKeyspace;
import org.apache.cassandra.db.virtual.VirtualKeyspaceRegistry;
import org.apache.cassandra.exceptions.OverloadedException;
import org.apache.cassandra.io.util.File;
import org.apache.cassandra.service.CassandraDaemon;
import org.apache.cassandra.utils.FBUtilities;
import org.apache.cassandra.utils.JVMStabilityInspector;
import org.apache.cassandra.utils.KillerForTests;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Type;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * The rows of the data directories table for directories and file stores of the test's own, what a read does
 * where a file system cannot be read, the limit of one read at a time, and what the table class holds and names.
 */
public class DataDirectoriesRowsTest extends CQLTester
{
    private static final String TEST_KEYSPACE = "chronitondb_test_directories";
    private static final String TEST_TABLE = TEST_KEYSPACE + '.' + DataDirectoriesTable.TABLE_NAME;
    // The texts a client reads are written out here and not taken from the table class, so a change of either
    // text fails this test, as the reference page and the design record give them.
    private static final String REFUSED = "Cannot read system_views.data_directories: an earlier read of the table still runs on this node";
    private static final String FAILED = "Cannot read the space of data directory ";
    private static final long WAIT_SECONDS = 10;

    private static Path root;

    @BeforeClass
    public static void setUpClass()
    {
        CQLTester.setUpClass();
        CassandraDaemon.getInstanceForTesting().setupVirtualKeyspaces();
    }

    @BeforeClass
    public static void makeRoot() throws IOException
    {
        root = Files.createTempDirectory("data-directories-rows").toRealPath();
    }

    @AfterClass
    public static void removeRoot() throws IOException
    {
        new File(root).deleteRecursive();
    }

    // The columns and the paths of the rows.

    @Test
    public void testEachColumnHoldsWhatTheFileStoreGives() throws IOException
    {
        List<Directories.DataDirectory> directories = directories("each-1", "each-2", "each-3");
        Map<Path, FileStore> stores = new HashMap<>();
        stores.put(directories.get(0).location.toPath(), new TestStore(1000, 600, 700));
        stores.put(directories.get(1).location.toPath(), new TestStore(2000, 1200, 1300));
        stores.put(directories.get(2).location.toPath(), new TestStore(3000, 1800, 1900));

        register(new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, stores::get));

        Map<String, long[]> rows = readRows();
        assertThat(rows.keySet()).containsExactly(paths(directories));
        assertRow(rows, directories.get(0), 1000, 600);
        assertRow(rows, directories.get(1), 2000, 1200);
        assertRow(rows, directories.get(2), 3000, 1800);
    }

    @Test
    public void testTheLookUpIsMadeForTheDirectoryItself() throws IOException
    {
        List<Directories.DataDirectory> directories = directories("self-1", "self-2", "self-3");
        List<Path> asked = new CopyOnWriteArrayList<>();
        DataDirectoriesTable table = new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, path -> { asked.add(path); return new TestStore(10, 5, 6); });

        table.data();

        List<Path> expected = new ArrayList<>();
        for (Directories.DataDirectory directory : directories)
            expected.add(directory.location.toPath());
        assertThat(asked).containsExactlyElementsOf(expected);
    }

    @Test
    public void testNegativeSizeShowsAsTheLargestValue() throws IOException
    {
        List<Directories.DataDirectory> directories = directories("negative-total", "negative-free");
        Map<Path, FileStore> stores = new HashMap<>();
        stores.put(directories.get(0).location.toPath(), new TestStore(-1, 40, 50));
        stores.put(directories.get(1).location.toPath(), new TestStore(80, -1, 50));
        register(new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, stores::get));

        Map<String, long[]> rows = readRows();
        assertRow(rows, directories.get(0), Long.MAX_VALUE, 40);
        assertRow(rows, directories.get(1), 80, Long.MAX_VALUE);
    }

    @Test
    public void testZeroIsShownWhereTheFileSystemGivesZero() throws IOException
    {
        List<Directories.DataDirectory> directories = directories("zero");
        register(new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, path -> new TestStore(0, 0, 0)));

        assertRow(readRows(), directories.get(0), 0, 0);
    }

    @Test
    public void testDirectoryThatDoesNotExistFailsTheRead() throws IOException
    {
        List<Directories.DataDirectory> directories = new ArrayList<>(directories("present"));
        Path missing = root.resolve("parent-of-missing");
        Files.createDirectories(missing);
        directories.add(new Directories.DataDirectory(new File(missing.resolve("missing"))));
        DataDirectoriesTable table = new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, Files::getFileStore);

        Throwable failure = catchThrowable(table::data);
        assertThat(failure).isInstanceOf(RuntimeException.class)
                           .hasMessageStartingWith(FAILED + missing.resolve("missing") + ": ");
    }

    @Test
    public void testLinkAndParentPartAreFollowedAsTheOperatingSystemFollowsThem() throws IOException
    {
        Path base = Files.createDirectories(root.resolve("link-base"));
        Path deep = Files.createDirectories(base.resolve("down-1").resolve("down-2"));
        Files.createSymbolicLink(base.resolve("link"), deep);
        // The operating system takes link/.. to down-1, so the location reaches down-1/name.
        Files.createDirectories(base.resolve("down-1").resolve("name"));
        assertThat(base.resolve("name")).doesNotExist();

        String location = base + "/link/../name";
        List<Directories.DataDirectory> directories = ImmutableList.of(new Directories.DataDirectory(location));
        register(new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, Files::getFileStore));

        Map<String, long[]> rows = readRows();
        assertThat(rows.keySet()).containsExactly(location);
        assertThat(rows.get(location)[0]).isPositive();
    }

    @Test
    public void testTwoDirectoriesOnOneFileSystemShowTheSameValues() throws IOException
    {
        List<Directories.DataDirectory> directories = directories("shared-1", "shared-2");
        FileStore store = new TestStore(5000, 2500, 2600);
        register(new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, path -> store));

        Map<String, long[]> rows = readRows();
        assertThat(rows).hasSize(2);
        assertRow(rows, directories.get(0), 5000, 2500);
        assertRow(rows, directories.get(1), 5000, 2500);
    }

    @Test
    public void testRelativeDirectoryShowsItsPathAsItIsGiven()
    {
        List<Directories.DataDirectory> directories = ImmutableList.of(new Directories.DataDirectory("relative/data"));
        register(new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, path -> new TestStore(10, 5, 6)));

        assertThat(readRows().keySet()).containsExactly("relative/data");
    }

    @Test
    public void testPathIsTheLocationAsTheNodeHoldsIt()
    {
        List<Directories.DataDirectory> directories = ImmutableList.of(new Directories.DataDirectory(root + "/" + "/held/data/"));
        register(new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, path -> new TestStore(10, 5, 6)));

        assertThat(readRows().keySet()).containsExactly(root + "/held/data");
    }

    @Test
    public void testADirectoryNamedByTwoLocationsHasARowForEach()
    {
        String relative = "named-twice/data";
        String absolute = Paths.get("").toAbsolutePath() + "/" + relative;
        List<Directories.DataDirectory> directories = ImmutableList.of(new Directories.DataDirectory(relative),
                                                                       new Directories.DataDirectory(absolute));
        FileStore store = new TestStore(900, 300, 400);
        register(new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, path -> store));

        Map<String, long[]> rows = readRows();
        assertThat(rows.keySet()).containsExactlyInAnyOrder(relative, absolute);
        assertRow(rows, directories.get(0), 900, 300);
        assertRow(rows, directories.get(1), 900, 300);
    }

    // A file system that cannot be read fails the read, and the node does not act on the error.

    @Test
    public void testReadFailsAndNamesTheDirectoryWhenAFileSystemCannotBeRead() throws IOException
    {
        for (Map.Entry<IOException, DataDirectoriesTable> failing : failingTables().entrySet())
        {
            IOException cause = failing.getKey();
            DataDirectoriesTable table = failing.getValue();
            String expected = FAILED + failingDirectory().location.path() + ": " + cause;

            assertThat(catchThrowable(table::data)).as("a read of all rows for %s", cause).hasMessage(expected);
            DecoratedKey first = key(table, directories("fail-1").get(0).location.path());
            assertThat(catchThrowable(() -> table.data(first))).as("a read by key for %s", cause).hasMessage(expected);
        }
    }

    @Test
    public void testFailedReadMakesTheNodeDoNothing() throws IOException
    {
        List<Throwable> errors = new ArrayList<>();
        for (DataDirectoriesTable table : failingTables().values())
            errors.add(catchThrowable(table::data));
        IOException tooMany = new FileSystemException(failingDirectory().location.path(), null, "Too many open files");
        errors.add(catchThrowable(failingTable(tooMany, null, null)::data));

        for (Throwable error : errors)
        {
            assertThat(error).isNotNull();
            assertThat(error.getClass()).as("the class of %s", error).isEqualTo(RuntimeException.class);
            assertThat(error.getCause()).as("the cause of %s", error).isNull();
        }
        assertThat(errors.get(errors.size() - 1)).hasMessageContaining("Too many open files");

        Config.DiskFailurePolicy policy = DatabaseDescriptor.getDiskFailurePolicy();
        KillerForTests killer = new KillerForTests();
        JVMStabilityInspector.Killer original = JVMStabilityInspector.replaceKiller(killer);
        try
        {
            DatabaseDescriptor.setDiskFailurePolicy(Config.DiskFailurePolicy.die);
            for (Throwable error : errors)
            {
                JVMStabilityInspector.inspectThrowable(error);
                assertThat(killer.wasKilled()).as("the node acted on %s", error).isFalse();
            }
        }
        finally
        {
            JVMStabilityInspector.replaceKiller(original);
            DatabaseDescriptor.setDiskFailurePolicy(policy);
        }
    }

    // Nothing is kept from one read to the next, and only the data directories are asked.

    @Test
    public void testSecondReadTakesTheValuesOfTheSecondRead() throws IOException
    {
        List<Directories.DataDirectory> directories = directories("changing");
        TestStore store = new TestStore(100, 40, 50);
        register(new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, path -> store));

        assertRow(readRows(), directories.get(0), 100, 40);
        store.total = () -> 200;
        store.usable = () -> 70;
        assertRow(readRows(), directories.get(0), 200, 70);
    }

    @Test
    public void testOnlyTheDataDirectoriesAreAsked() throws IOException
    {
        List<Directories.DataDirectory> directories = directories("asked-1", "asked-2");
        List<Path> allowed = new ArrayList<>();
        for (Directories.DataDirectory directory : directories)
            allowed.add(directory.location.toPath());
        AtomicReference<List<Directories.DataDirectory>> given = new AtomicReference<>(directories);
        List<Path> asked = new CopyOnWriteArrayList<>();
        DataDirectoriesTable table = new DataDirectoriesTable(TEST_KEYSPACE, given::get, path -> { asked.add(path); return new TestStore(10, 5, 6); });

        assertThat(table.data().isEmpty()).isFalse();
        assertThat(asked).containsExactlyElementsOf(allowed);

        asked.clear();
        DecoratedKey first = key(table, directories.get(0).location.path());
        assertThat(table.data(first).getPartition(first)).isNotNull();
        assertThat(asked).containsExactlyElementsOf(allowed);

        asked.clear();
        for (String other : new String[]{ "/", root.toString() })
        {
            DecoratedKey key = key(table, other);
            assertThat(table.data(key).getPartition(key)).as("the row of %s", other).isNull();
        }
        assertThat(asked).isEmpty();

        given.set(ImmutableList.of());
        assertThat(table.data().isEmpty()).isTrue();
        assertThat(table.data(first).getPartition(first)).isNull();
        assertThat(asked).isEmpty();
    }

    @Test
    public void testAKeyThatNamesNoDataDirectoryAsksNoFileSystem() throws IOException
    {
        List<Directories.DataDirectory> directories = directories("nokey-1", "nokey-2", "nokey-3");
        AtomicInteger calls = new AtomicInteger();
        AtomicReference<Path> broken = new AtomicReference<>();
        DataDirectoriesTable table = new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, path -> {
            calls.incrementAndGet();
            if (path.equals(broken.get()))
                throw new IOException("injected failure");
            return new TestStore(10, 5, 6);
        });

        String second = directories.get(1).location.path();
        String[] keys = { "/", root.toString(), second + '/', second.replace("nokey-2", "Nokey-2") };
        for (int round = 0; round < 2; round++)
        {
            for (String text : keys)
            {
                DecoratedKey key = key(table, text);
                AbstractVirtualTable.DataSet rows = table.data(key);
                assertThat(rows.isEmpty()).as("the rows for %s", text).isTrue();
            }
            assertThat(calls.get()).as("calls of the look up").isZero();
            broken.set(directories.get(1).location.toPath());
        }
    }

    // One read builds the rows at a time.

    @Test
    public void testAReadIsRefusedWhileAnEarlierReadBuildsItsRows() throws Exception
    {
        List<Directories.DataDirectory> directories = directories("busy-1", "busy-2");
        AtomicInteger supplied = new AtomicInteger();
        Waiting waiting = new Waiting();
        DataDirectoriesTable table = new DataDirectoriesTable(TEST_KEYSPACE, () -> { supplied.incrementAndGet(); return directories; }, waiting::lookUp);

        Thread first = start(table::data, waiting.firstResult);
        try
        {
            waiting.awaitCalled();
            assertThat(supplied.get()).isEqualTo(1);

            Throwable refused = callElsewhere(table::data);
            assertThat(refused).isExactlyInstanceOf(OverloadedException.class).hasMessage(REFUSED);
            assertThat(waiting.calls.get()).as("calls of the look up").isEqualTo(1);
            assertThat(supplied.get()).as("calls of the supplier").isEqualTo(1);

            DecoratedKey key = key(table, directories.get(0).location.path());
            refused = callElsewhere(() -> table.data(key));
            assertThat(refused).isExactlyInstanceOf(OverloadedException.class).hasMessage(REFUSED);
            assertThat(waiting.calls.get()).as("calls of the look up").isEqualTo(1);
            assertThat(supplied.get()).as("calls of the supplier, one for the key").isEqualTo(2);
        }
        finally
        {
            waiting.release();
        }
        first.join(TimeUnit.SECONDS.toMillis(WAIT_SECONDS));
        assertThat(first.isAlive()).isFalse();
        assertThat(waiting.firstResult.get()).isInstanceOf(AbstractVirtualTable.DataSet.class);
        assertThat(((AbstractVirtualTable.DataSet) waiting.firstResult.get()).isEmpty()).isFalse();
    }

    @Test
    public void testAKeyThatNamesNoDataDirectoryIsAnsweredWhileAReadBuildsItsRows() throws Exception
    {
        List<Directories.DataDirectory> directories = directories("answered-1", "answered-2");
        Waiting waiting = new Waiting();
        DataDirectoriesTable table = new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, waiting::lookUp);

        Thread first = start(table::data, waiting.firstResult);
        try
        {
            waiting.awaitCalled();

            DecoratedKey key = key(table, root.toString());
            AtomicReference<Object> answer = new AtomicReference<>();
            Thread second = start(() -> table.data(key), answer);
            second.join(TimeUnit.SECONDS.toMillis(WAIT_SECONDS));
            assertThat(second.isAlive()).as("the read by a key of no data directory has ended").isFalse();
            assertThat(answer.get()).isInstanceOf(AbstractVirtualTable.DataSet.class);
            assertThat(((AbstractVirtualTable.DataSet) answer.get()).isEmpty()).isTrue();
            assertThat(waiting.calls.get()).as("calls of the look up").isEqualTo(1);
        }
        finally
        {
            waiting.release();
        }
        first.join(TimeUnit.SECONDS.toMillis(WAIT_SECONDS));
        assertThat(waiting.firstResult.get()).isInstanceOf(AbstractVirtualTable.DataSet.class);
        assertThat(((AbstractVirtualTable.DataSet) waiting.firstResult.get()).isEmpty()).isFalse();
    }

    @Test
    public void testTheNextReadAfterAReadThatEndedBuildsItsRows() throws Exception
    {
        List<Directories.DataDirectory> directories = directories("next-1");
        AtomicReference<Throwable> toThrow = new AtomicReference<>();
        DataDirectoriesTable table = new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, path -> {
            Throwable t = toThrow.get();
            if (t instanceof IOException)
                throw (IOException) t;
            if (t != null)
                throw sneaky(t);
            return new TestStore(10, 5, 6);
        });

        assertThat(table.data().isEmpty()).isFalse();
        assertThat(table.data().isEmpty()).as("the read after a read with rows").isFalse();

        for (Throwable thrown : new Throwable[]{ new IOException("injected"), new IllegalStateException("injected"), new StackOverflowError("injected") })
        {
            toThrow.set(thrown);
            assertThat(catchThrowable(table::data)).isNotNull();
            toThrow.set(null);
            assertThat(table.data().isEmpty()).as("the read after %s", thrown).isFalse();
        }

        Waiting waiting = new Waiting();
        DataDirectoriesTable waitingTable = new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, waiting::lookUp);
        Thread first = start(waitingTable::data, waiting.firstResult);
        try
        {
            waiting.awaitCalled();
            assertThat(callElsewhere(waitingTable::data)).isInstanceOf(OverloadedException.class);
        }
        finally
        {
            waiting.release();
        }
        first.join(TimeUnit.SECONDS.toMillis(WAIT_SECONDS));
        assertThat(first.isAlive()).isFalse();
        assertThat(waitingTable.data().isEmpty()).as("the read after a refused read").isFalse();
    }

    // What a call throws, the log, and the work the table does while nobody reads it.

    @Test
    public void testReadWritesNoLogLine() throws IOException
    {
        List<Directories.DataDirectory> directories = directories("quiet-1", "quiet-2");
        DataDirectoriesTable fine = new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, Files::getFileStore);
        DataDirectoriesTable failing = failingTable(new IOException("injected"), null, null);

        ch.qos.logback.classic.Logger rootLogger = (ch.qos.logback.classic.Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
        Events events = new Events(Thread.currentThread());
        rootLogger.addAppender(events);
        try
        {
            assertThat(fine.data().isEmpty()).isFalse();
            assertThat(catchThrowable(failing::data)).isNotNull();
        }
        finally
        {
            rootLogger.detachAppender(events);
        }
        assertThat(events.messages).isEmpty();
    }

    @Test
    public void testReadPassesOnWhatACallThrows() throws IOException
    {
        List<Directories.DataDirectory> directories = directories("pass-1", "pass-2");
        DecoratedKey key = key(new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, path -> null), directories.get(0).location.path());

        IllegalStateException fromSupplier = new IllegalStateException("the supplier");
        DataDirectoriesTable table = new DataDirectoriesTable(TEST_KEYSPACE, () -> { throw fromSupplier; }, path -> new TestStore(10, 5, 6));
        assertThat(catchThrowable(table::data)).isSameAs(fromSupplier);
        assertThat(catchThrowable(() -> table.data(key))).isSameAs(fromSupplier);

        IllegalArgumentException fromLookUp = new IllegalArgumentException("the look up");
        DataDirectoriesTable lookUp = new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, path -> { throw fromLookUp; });
        assertThat(catchThrowable(lookUp::data)).isSameAs(fromLookUp);
        assertThat(catchThrowable(() -> lookUp.data(key))).isSameAs(fromLookUp);

        IllegalStateException fromSize = new IllegalStateException("a size");
        TestStore store = new TestStore(10, 5, 6);
        store.total = () -> { throw fromSize; };
        DataDirectoriesTable size = new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, path -> store);
        assertThat(catchThrowable(size::data)).isSameAs(fromSize);
        assertThat(catchThrowable(() -> size.data(key))).isSameAs(fromSize);
    }

    @Test
    public void testBuildingTheTableAsksForNothing()
    {
        AtomicInteger calls = new AtomicInteger();
        DataDirectoriesTable table = new DataDirectoriesTable(TEST_KEYSPACE,
                                                              () -> { calls.incrementAndGet(); throw new AssertionError("a call for the data directories"); },
                                                              path -> { calls.incrementAndGet(); throw new AssertionError("a look up of a file store"); });
        assertThat(table.metadata().name).isEqualTo(DataDirectoriesTable.TABLE_NAME);
        assertThat(calls.get()).isZero();
    }

    @Test
    public void testConstructorsReadNoFieldOfDirectories() throws IOException
    {
        List<String> found = new ArrayList<>();
        AtomicInteger visited = new AtomicInteger();
        String[] owners = { "org/apache/cassandra/db/Directories", "org/apache/cassandra/config/DatabaseDescriptor" };
        new ClassReader(classFile(DataDirectoriesTable.class.getName())).accept(new ClassVisitor(FBUtilities.ASM_BYTECODE_VERSION)
        {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions)
            {
                if (!"<init>".equals(name) && !"<clinit>".equals(name))
                    return null;
                visited.incrementAndGet();
                return new MethodVisitor(FBUtilities.ASM_BYTECODE_VERSION)
                {
                    @Override
                    public void visitFieldInsn(int opcode, String owner, String field, String fieldDescriptor)
                    {
                        if (isOneOf(owner, owners))
                            found.add(name + " reads " + owner + '.' + field);
                    }

                    @Override
                    public void visitMethodInsn(int opcode, String owner, String method, String methodDescriptor, boolean isInterface)
                    {
                        if (isOneOf(owner, owners))
                            found.add(name + " calls " + owner + '.' + method);
                    }

                    @Override
                    public void visitInvokeDynamicInsn(String method, String methodDescriptor, Handle bootstrap, Object... arguments)
                    {
                        for (Object argument : arguments)
                        {
                            if (argument instanceof Handle && isOneOf(((Handle) argument).getOwner(), owners))
                                found.add(name + " refers to " + ((Handle) argument).getOwner() + '.' + ((Handle) argument).getName());
                        }
                    }
                };
            }
        }, 0);

        assertThat(visited.get()).as("constructors and initialisers visited").isGreaterThanOrEqualTo(2);
        assertThat(found).isEmpty();
    }

    @Test
    public void testNoThreadAndNoTaskWhileNoReadRuns() throws Exception
    {
        assertNoThreadOfTheTable();
        assertTableNamesNoThreadOrTask();

        List<Directories.DataDirectory> directories = directories("threads-1", "threads-2");
        DataDirectoriesTable table = new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, Files::getFileStore);
        register(table);
        ThreadGroup group = new ThreadGroup("data directories table reads");
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread reader = new ExecutorFactory.Default(null, group, null).startThread("data directories table reader", () -> {
            try
            {
                for (int i = 0; i < 3; i++)
                {
                    table.data();
                    QueryProcessor.executeInternal("SELECT * FROM " + TEST_TABLE);
                    QueryProcessor.executeInternal("SELECT * FROM system_views." + DataDirectoriesTable.TABLE_NAME);
                }
            }
            catch (Throwable t)
            {
                failure.set(t);
            }
        });
        reader.join();
        assertThat(failure.get()).as("a failure of the reads").isNull();
        Thread[] left = new Thread[8];
        assertThat(group.enumerate(left, true)).as("threads left in the group of the reads").isZero();
        assertNoThreadOfTheTable();
    }

    @Test
    public void testTheTableClassNamesNoMetricNoBeanAndNoProperty() throws IOException
    {
        Names names = new Names();
        List<String> classes = new ArrayList<>();
        classes.add(DataDirectoriesTable.class.getName().replace('.', '/'));
        for (int i = 0; i < classes.size(); i++)
        {
            String visiting = classes.get(i);
            new ClassReader(classFile(visiting.replace('/', '.'))).accept(names, 0);
            for (String nested : names.nested)
            {
                if (!classes.contains(nested))
                    classes.add(nested);
            }
        }

        assertThat(names.classes).as("the classes the table class names").contains("org/apache/cassandra/db/Directories");
        for (String name : names.classes)
        {
            for (String forbidden : new String[]{ "org/apache/cassandra/metrics/", "com/codahale/metrics/", "javax/management/",
                                                  "java/lang/management/", "org/apache/cassandra/config/" })
                assertThat(name).as("a class the table class names").doesNotStartWith(forbidden);
            assertThat(name).as("a class the table class names").isNotEqualTo("org/apache/cassandra/utils/MBeanWrapper");
        }
        // Each method that reads a system property or the environment, as its owner and its name.
        String[][] reads = { { "java/lang/System", "getProperty" }, { "java/lang/System", "getProperties" },
                             { "java/lang/System", "getenv" }, { "java/lang/Integer", "getInteger" },
                             { "java/lang/Long", "getLong" }, { "java/lang/Boolean", "getBoolean" } };
        for (String[] read : reads)
            assertThat(names.calls).as("the methods the table class calls").doesNotContain(read[0] + '.' + read[1]);
    }

    // Helpers.

    /**
     * A file store of the test's own, whose sizes the test sets, or which throws what the test sets.
     */
    static final class TestStore extends FileStore
    {
        volatile SizeSupplier total;
        volatile SizeSupplier usable;
        volatile SizeSupplier unallocated;

        TestStore(long total, long usable, long unallocated)
        {
            this.total = () -> total;
            this.usable = () -> usable;
            this.unallocated = () -> unallocated;
        }

        @Override
        public long getTotalSpace() throws IOException
        {
            return total.get();
        }

        @Override
        public long getUsableSpace() throws IOException
        {
            return usable.get();
        }

        @Override
        public long getUnallocatedSpace() throws IOException
        {
            return unallocated.get();
        }

        @Override
        public String name()
        {
            return "test store";
        }

        @Override
        public String type()
        {
            return "test";
        }

        @Override
        public boolean isReadOnly()
        {
            return false;
        }

        @Override
        public boolean supportsFileAttributeView(Class<? extends FileAttributeView> type)
        {
            return false;
        }

        @Override
        public boolean supportsFileAttributeView(String name)
        {
            return false;
        }

        @Override
        public <V extends FileStoreAttributeView> V getFileStoreAttributeView(Class<V> type)
        {
            return null;
        }

        @Override
        public Object getAttribute(String attribute)
        {
            throw new UnsupportedOperationException(attribute);
        }
    }

    interface SizeSupplier
    {
        long get() throws IOException;
    }

    /**
     * A look up whose first call waits until the test releases it, so a read stays in the middle of building its rows.
     */
    private static final class Waiting
    {
        final AtomicInteger calls = new AtomicInteger();
        final AtomicReference<Object> firstResult = new AtomicReference<>();
        private final CountDownLatch called = new CountDownLatch(1);
        private final CountDownLatch released = new CountDownLatch(1);

        FileStore lookUp(Path path) throws IOException
        {
            if (calls.incrementAndGet() == 1)
            {
                called.countDown();
                try
                {
                    if (!released.await(WAIT_SECONDS * 6, TimeUnit.SECONDS))
                        throw new IOException("the test did not release the look up");
                }
                catch (InterruptedException e)
                {
                    throw new IOException(e);
                }
            }
            return new TestStore(10, 5, 6);
        }

        void awaitCalled() throws InterruptedException
        {
            assertThat(called.await(WAIT_SECONDS, TimeUnit.SECONDS)).as("the first read called the look up").isTrue();
        }

        void release()
        {
            released.countDown();
        }
    }

    /**
     * Collects the messages of the log events of one thread.
     */
    private static final class Events extends AppenderBase<ILoggingEvent>
    {
        final List<String> messages = new CopyOnWriteArrayList<>();
        private final Thread thread;

        Events(Thread thread)
        {
            this.thread = thread;
            start();
        }

        @Override
        protected void append(ILoggingEvent event)
        {
            if (thread.getName().equals(event.getThreadName()))
                messages.add(event.getLevel() + " " + event.getLoggerName() + " " + event.getFormattedMessage());
        }
    }

    /**
     * Every class that a field, a method or an instruction of the visited classes names, every method an instruction
     * calls, and the classes nested in the visited classes.
     */
    private static final class Names extends ClassVisitor
    {
        final List<String> classes = new ArrayList<>();
        final List<String> calls = new ArrayList<>();
        final List<String> nested = new ArrayList<>();
        private String visiting;

        Names()
        {
            super(FBUtilities.ASM_BYTECODE_VERSION);
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName, String[] interfaces)
        {
            visiting = name;
            classes.add(superName);
            for (String type : interfaces)
                classes.add(type);
        }

        @Override
        public void visitInnerClass(String name, String outerName, String innerName, int access)
        {
            if (name.startsWith(visiting + '$'))
                nested.add(name);
        }

        @Override
        public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value)
        {
            type(Type.getType(descriptor));
            return null;
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions)
        {
            type(Type.getMethodType(descriptor));
            return new MethodVisitor(FBUtilities.ASM_BYTECODE_VERSION)
            {
                @Override
                public void visitTypeInsn(int opcode, String type)
                {
                    type(Type.getObjectType(type));
                }

                @Override
                public void visitFieldInsn(int opcode, String owner, String field, String fieldDescriptor)
                {
                    classes.add(owner);
                    type(Type.getType(fieldDescriptor));
                }

                @Override
                public void visitMethodInsn(int opcode, String owner, String method, String methodDescriptor, boolean isInterface)
                {
                    classes.add(owner);
                    calls.add(owner + '.' + method);
                    type(Type.getMethodType(methodDescriptor));
                }

                @Override
                public void visitInvokeDynamicInsn(String method, String methodDescriptor, Handle bootstrap, Object... arguments)
                {
                    type(Type.getMethodType(methodDescriptor));
                    for (Object argument : arguments)
                    {
                        if (argument instanceof Handle)
                        {
                            Handle handle = (Handle) argument;
                            classes.add(handle.getOwner());
                            calls.add(handle.getOwner() + '.' + handle.getName());
                        }
                        else if (argument instanceof Type)
                        {
                            type((Type) argument);
                        }
                    }
                }

                @Override
                public void visitLdcInsn(Object value)
                {
                    if (value instanceof Type)
                        type((Type) value);
                }
            };
        }

        private void type(Type type)
        {
            if (type.getSort() == Type.METHOD)
            {
                type(type.getReturnType());
                for (Type argument : type.getArgumentTypes())
                    type(argument);
            }
            else if (type.getSort() == Type.ARRAY)
            {
                type(type.getElementType());
            }
            else if (type.getSort() == Type.OBJECT)
            {
                classes.add(type.getInternalName());
            }
        }
    }

    private static boolean isOneOf(String owner, String[] owners)
    {
        for (String candidate : owners)
        {
            if (owner.equals(candidate))
                return true;
        }
        return false;
    }

    private static byte[] classFile(String className) throws IOException
    {
        String resource = className.replace('.', '/') + ".class";
        try (InputStream in = DataDirectoriesTable.class.getClassLoader().getResourceAsStream(resource))
        {
            assertThat(in).as("the class file of %s", className).isNotNull();
            return in.readAllBytes();
        }
    }

    /**
     * No thread but the test's own runs code of the table.
     */
    private static void assertNoThreadOfTheTable()
    {
        Thread current = Thread.currentThread();
        for (Map.Entry<Thread, StackTraceElement[]> thread : Thread.getAllStackTraces().entrySet())
        {
            if (thread.getKey() == current)
                continue;
            for (StackTraceElement frame : thread.getValue())
                assertThat(frame.getClassName()).as("a frame of thread %s", thread.getKey().getName())
                                                .doesNotStartWith(DataDirectoriesTable.class.getName());
        }
    }

    /**
     * The table class names no class that starts a thread or schedules a task. The atomic flag of the table is allowed.
     */
    private static void assertTableNamesNoThreadOrTask() throws IOException
    {
        String text = new String(classFile(DataDirectoriesTable.class.getName()), StandardCharsets.ISO_8859_1);
        for (String name : new String[]{ "java/lang/Thread", "java/util/Timer", "java/util/concurrent/Executor",
                                         "java/util/concurrent/ScheduledExecutorService", "java/util/concurrent/ThreadPoolExecutor",
                                         "java/util/concurrent/ScheduledThreadPoolExecutor", "java/util/concurrent/ForkJoinPool",
                                         "java/util/concurrent/CompletableFuture", "org/apache/cassandra/concurrent/" })
            assertThat(text).as("the table class names %s", name).doesNotContain(name);
    }

    private static Map<IOException, DataDirectoriesTable> failingTables() throws IOException
    {
        Map<IOException, DataDirectoriesTable> tables = new HashMap<>();
        IOException ofLookUp = new IOException("injected failure of the look up");
        IOException ofTotal = new IOException("injected failure of the total space");
        IOException ofUsable = new IOException("injected failure of the usable space");
        tables.put(ofLookUp, failingTable(ofLookUp, null, null));
        tables.put(ofTotal, failingTable(null, ofTotal, null));
        tables.put(ofUsable, failingTable(null, null, ofUsable));
        return tables;
    }

    private static Directories.DataDirectory failingDirectory() throws IOException
    {
        return directories("fail-2").get(0);
    }

    /**
     * Three directories, of which the second fails where the test asks: in its look up, its total or its usable space.
     */
    private static DataDirectoriesTable failingTable(IOException ofLookUp, IOException ofTotal, IOException ofUsable) throws IOException
    {
        List<Directories.DataDirectory> directories = directories("fail-1", "fail-2", "fail-3");
        Path failing = directories.get(1).location.toPath();
        return new DataDirectoriesTable(TEST_KEYSPACE, () -> directories, path -> {
            if (!path.equals(failing))
                return new TestStore(10, 5, 6);
            if (ofLookUp != null)
                throw ofLookUp;
            TestStore store = new TestStore(10, 5, 6);
            if (ofTotal != null)
                store.total = () -> { throw ofTotal; };
            if (ofUsable != null)
                store.usable = () -> { throw ofUsable; };
            return store;
        });
    }

    private static List<Directories.DataDirectory> directories(String... names) throws IOException
    {
        List<Directories.DataDirectory> directories = new ArrayList<>();
        for (String name : names)
            directories.add(new Directories.DataDirectory(new File(Files.createDirectories(root.resolve(name)))));
        return directories;
    }

    private static String[] paths(List<Directories.DataDirectory> directories)
    {
        String[] paths = new String[directories.size()];
        for (int i = 0; i < paths.length; i++)
            paths[i] = directories.get(i).location.path();
        return paths;
    }

    private static void register(DataDirectoriesTable table)
    {
        VirtualKeyspaceRegistry.instance.register(new VirtualKeyspace(TEST_KEYSPACE, ImmutableList.of(table)));
    }

    /**
     * The rows of the registered table by path, each with its total and its free bytes, in the order of the read.
     */
    private static Map<String, long[]> readRows()
    {
        Map<String, long[]> rows = new LinkedHashMap<>();
        for (UntypedResultSet.Row row : QueryProcessor.executeInternal("SELECT * FROM " + TEST_TABLE))
            rows.put(row.getString("path"), new long[]{ row.getLong("total_bytes"), row.getLong("free_bytes") });
        return rows;
    }

    private static void assertRow(Map<String, long[]> rows, Directories.DataDirectory directory, long total, long free)
    {
        String path = directory.location.path();
        assertThat(rows).as("the rows").containsKey(path);
        assertThat(rows.get(path)[0]).as("total_bytes of %s", path).isEqualTo(total);
        assertThat(rows.get(path)[1]).as("free_bytes of %s", path).isEqualTo(free);
    }

    private static DecoratedKey key(DataDirectoriesTable table, String path)
    {
        return table.metadata().partitioner.decorateKey(UTF8Type.instance.decompose(path));
    }

    /**
     * Starts a thread that makes one call and keeps what it returned or threw.
     */
    private static Thread start(Supplier<?> call, AtomicReference<Object> result)
    {
        return ExecutorFactory.Global.executorFactory().startThread("data directories test read", () -> {
            try
            {
                result.set(call.get());
            }
            catch (Throwable t)
            {
                result.set(t);
            }
        });
    }

    /**
     * Makes one call on another thread and returns what it threw, failing the test where it returns or has not ended in time.
     */
    private static Throwable callElsewhere(Supplier<?> call) throws InterruptedException
    {
        AtomicReference<Object> result = new AtomicReference<>();
        Thread thread = start(call, result);
        thread.join(TimeUnit.SECONDS.toMillis(WAIT_SECONDS));
        assertThat(thread.isAlive()).as("the second read has ended").isFalse();
        assertThat(result.get()).as("what the second read gave").isInstanceOf(Throwable.class);
        return (Throwable) result.get();
    }

    private static RuntimeException sneaky(Throwable thrown)
    {
        if (thrown instanceof RuntimeException)
            throw (RuntimeException) thrown;
        throw (Error) thrown;
    }
}

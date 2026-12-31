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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.BeforeClass;
import org.junit.Test;

import org.apache.cassandra.concurrent.ExecutorFactory;
import org.apache.cassandra.config.DatabaseDescriptor;
import org.apache.cassandra.db.DecoratedKey;
import org.apache.cassandra.db.Slices;
import org.apache.cassandra.db.filter.ClusteringIndexSliceFilter;
import org.apache.cassandra.db.filter.ColumnFilter;
import org.apache.cassandra.db.marshal.LongType;
import org.apache.cassandra.db.marshal.UTF8Type;
import org.apache.cassandra.db.rows.Cell;
import org.apache.cassandra.db.rows.Row;
import org.apache.cassandra.db.rows.Unfiltered;
import org.apache.cassandra.db.rows.UnfilteredRowIterator;
import org.apache.cassandra.schema.TableMetadata;
import org.apache.cassandra.utils.ByteBufferUtil;
import org.apache.cassandra.utils.Clock;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The row of the garbage collection pauses table built on an interval of the test's own, with no node: what the row
 * shows, how intervals meet, how durations added from many threads are counted, and what the two classes do and name
 * while nobody reads the table.
 */
public class JvmGcPausesRowsTest
{
    private static final String TEST_KEYSPACE = "chronitondb_test_pauses";
    private static final int ADDERS = 8;
    private static final int ADDS_PER_ADDER = 100000;
    private static final long SLEEP_MILLIS = 50;
    private static final long WAIT_SECONDS = 60;

    /**
     * The classes of the table and the interval, nested classes included, whose class files the tests read.
     */
    private static final Class<?>[] CLASSES = { GcPauseInterval.class, JvmGcPausesTable.class };

    @BeforeClass
    public static void setUpClass()
    {
        DatabaseDescriptor.daemonInitialization();
    }

    // What the row shows.

    @Test
    public void testRowShowsTheDurationsAdded()
    {
        GcPauseInterval interval = new GcPauseInterval();
        JvmGcPausesTable table = new JvmGcPausesTable(TEST_KEYSPACE, interval);
        for (long duration : new long[]{ 3, 0, 5, 2 })
            interval.add(duration);

        long[] row = read(table);
        assertThat(row[1]).as("pause_count").isEqualTo(4L);
        assertThat(row[2]).as("total_pause_millis").isEqualTo(10L);
        assertThat(row[3]).as("max_pause_millis").isEqualTo(5L);
    }

    @Test
    public void testIntervalWithNoPauseShowsZero()
    {
        GcPauseInterval interval = new GcPauseInterval();
        JvmGcPausesTable table = new JvmGcPausesTable(TEST_KEYSPACE, interval);
        interval.add(7);

        long[] first = read(table);
        assertThat(first[1]).as("pause_count of the first read").isEqualTo(1L);
        long[] second = read(table);
        assertThat(second[1]).as("pause_count of the second read").isZero();
        assertThat(second[2]).as("total_pause_millis of the second read").isZero();
        assertThat(second[3]).as("max_pause_millis of the second read").isZero();
    }

    @Test
    public void testIntervalMillisAndTheNextIntervalMeet() throws InterruptedException
    {
        GcPauseInterval own = new GcPauseInterval();
        GcPauseInterval.Ended first = own.take();
        GcPauseInterval.Ended second = own.take();
        GcPauseInterval.Ended third = own.take();
        assertThat(second.startNanos()).as("the start of the second interval").isEqualTo(first.endNanos());
        assertThat(third.startNanos()).as("the start of the third interval").isEqualTo(second.endNanos());

        JvmGcPausesTable table = new JvmGcPausesTable(TEST_KEYSPACE, new GcPauseInterval());
        long beforeFirst = System.nanoTime();
        read(table);
        long afterFirst = System.nanoTime();
        Thread.sleep(SLEEP_MILLIS);
        long beforeSecond = System.nanoTime();
        long[] row = read(table);
        long afterSecond = System.nanoTime();

        // The interval the second read shows starts inside the first read and ends inside the second.
        assertThat(row[0]).as("interval_millis")
                          .isLessThanOrEqualTo(TimeUnit.NANOSECONDS.toMillis(afterSecond - beforeFirst))
                          .isGreaterThanOrEqualTo(TimeUnit.NANOSECONDS.toMillis(beforeSecond - afterFirst));
    }

    @Test
    public void testEachDurationLandsInExactlyOneInterval() throws InterruptedException
    {
        GcPauseInterval interval = new GcPauseInterval();
        JvmGcPausesTable table = new JvmGcPausesTable(TEST_KEYSPACE, interval);
        CountDownLatch start = new CountDownLatch(1);
        AtomicBoolean addsEnded = new AtomicBoolean();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        AtomicLong counts = new AtomicLong();
        AtomicLong totals = new AtomicLong();
        AtomicLong reads = new AtomicLong();

        Thread reader = ExecutorFactory.Global.executorFactory().startThread("pauses table reader", () -> {
            try
            {
                start.await();
                while (!addsEnded.get())
                {
                    long[] row = read(table);
                    counts.addAndGet(row[1]);
                    totals.addAndGet(row[2]);
                    reads.incrementAndGet();
                }
            }
            catch (Throwable t)
            {
                failure.compareAndSet(null, t);
            }
        });
        List<Thread> adders = new ArrayList<>();
        for (int i = 0; i < ADDERS; i++)
        {
            adders.add(ExecutorFactory.Global.executorFactory().startThread("pauses adder " + i, () -> {
                try
                {
                    start.await();
                    for (int j = 0; j < ADDS_PER_ADDER; j++)
                        interval.add(1);
                }
                catch (Throwable t)
                {
                    failure.compareAndSet(null, t);
                }
            }));
        }

        start.countDown();
        for (Thread adder : adders)
        {
            adder.join(TimeUnit.SECONDS.toMillis(WAIT_SECONDS));
            assertThat(adder.isAlive()).as("adder %s has ended", adder.getName()).isFalse();
        }
        addsEnded.set(true);
        reader.join(TimeUnit.SECONDS.toMillis(WAIT_SECONDS));
        assertThat(reader.isAlive()).as("the reader has ended").isFalse();
        assertThat(failure.get()).as("a failure of a thread").isNull();

        long[] last = read(table);
        long expected = (long) ADDERS * ADDS_PER_ADDER;
        assertThat(reads.get()).as("reads made while the adders ran").isPositive();
        assertThat(counts.get() + last[1]).as("the sum of pause_count of all reads").isEqualTo(expected);
        assertThat(totals.get() + last[2]).as("the sum of total_pause_millis of all reads").isEqualTo(expected);
    }

    // What the classes do and name while nobody reads the table.

    @Test
    public void testNoThreadAndNoTaskWhileNoReadRuns() throws Exception
    {
        assertNoThreadOfTheClasses();
        assertClassesNameNoThreadOrTask();

        GcPauseInterval interval = new GcPauseInterval();
        JvmGcPausesTable table = new JvmGcPausesTable(TEST_KEYSPACE, interval);
        ThreadGroup group = new ThreadGroup("pauses table reads");
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread reader = new ExecutorFactory.Default(null, group, null).startThread("pauses table reader", () -> {
            try
            {
                for (int i = 0; i < 3; i++)
                {
                    interval.add(i);
                    table.data();
                    read(table);
                    interval.take();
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
        assertNoThreadOfTheClasses();
    }

    @Test
    public void testBuildingTheTableTakesNothing()
    {
        GcPauseInterval interval = new GcPauseInterval();
        interval.add(4);
        interval.add(6);
        JvmGcPausesTable table = new JvmGcPausesTable(TEST_KEYSPACE, interval);
        assertThat(table.metadata().name).isEqualTo(JvmGcPausesTable.TABLE_NAME);

        GcPauseInterval.Ended ended = interval.take();
        assertThat(ended.pauseCount()).as("the pauses left in the interval").isEqualTo(2L);
        assertThat(ended.totalPauseMillis()).as("the total left in the interval").isEqualTo(10L);
        assertThat(ended.maxPauseMillis()).as("the largest left in the interval").isEqualTo(6L);
    }

    @Test
    public void testClassesReadNoSettingAndRegisterNoMBean() throws IOException
    {
        // Each class of the list, and each method of the list as its owner and its name. A class file names a method
        // by its owner class and by its name.
        String[] classes = { "org/apache/cassandra/config/DatabaseDescriptor",
                             "org/apache/cassandra/config/CassandraRelevantProperties",
                             "org/apache/cassandra/utils/MBeanWrapper" };
        String[][] methods = { { "java/lang/System", "getProperty" },
                               { "java/lang/Integer", "getInteger" },
                               { "java/lang/Long", "getLong" },
                               { "java/lang/Boolean", "getBoolean" },
                               { "java/lang/management/ManagementFactory", "getPlatformMBeanServer" } };
        for (Map.Entry<String, String> classFile : classFiles())
        {
            for (String name : classes)
                assertThat(classFile.getValue()).as("the class file of %s names %s", classFile.getKey(), name).doesNotContain(name);
            for (String[] method : methods)
            {
                boolean names = classFile.getValue().contains(method[0]) && classFile.getValue().contains(method[1]);
                assertThat(names).as("the class file of %s names %s.%s", classFile.getKey(), method[0], method[1]).isFalse();
            }
        }
    }

    // Helpers.

    /**
     * Reads the row of the table through the partition, as a read of the node does, and returns interval_millis,
     * pause_count, total_pause_millis and max_pause_millis in that order.
     */
    private static long[] read(JvmGcPausesTable table)
    {
        TableMetadata metadata = table.metadata();
        DecoratedKey key = metadata.partitioner.decorateKey(UTF8Type.instance.decompose("local"));
        ClusteringIndexSliceFilter filter = new ClusteringIndexSliceFilter(Slices.ALL, false);
        try (UnfilteredRowIterator rows = table.data().getPartition(key).toRowIterator(metadata, filter, ColumnFilter.all(metadata),
                                                                                       Clock.Global.currentTimeMillis()))
        {
            assertThat(UTF8Type.instance.compose(rows.partitionKey().getKey())).as("the key of the row").isEqualTo("local");
            assertThat(rows.hasNext()).as("the row of the partition").isTrue();
            Unfiltered unfiltered = rows.next();
            assertThat(unfiltered.isRow()).isTrue();
            Row row = (Row) unfiltered;
            assertThat(rows.hasNext()).as("a second row").isFalse();
            return new long[]{ column(metadata, row, "interval_millis"),
                               column(metadata, row, "pause_count"),
                               column(metadata, row, "total_pause_millis"),
                               column(metadata, row, "max_pause_millis") };
        }
    }

    private static long column(TableMetadata metadata, Row row, String name)
    {
        Cell<?> cell = row.getCell(metadata.getColumn(ByteBufferUtil.bytes(name)));
        assertThat(cell).as("the cell of %s", name).isNotNull();
        return LongType.instance.compose(cell.buffer());
    }

    /**
     * The text of the class file of each class of the table and the interval, nested classes included, by class name.
     */
    private static List<Map.Entry<String, String>> classFiles() throws IOException
    {
        List<Class<?>> all = new ArrayList<>();
        for (Class<?> type : CLASSES)
        {
            all.add(type);
            for (Class<?> nested : type.getDeclaredClasses())
                all.add(nested);
        }
        List<String> names = new ArrayList<>();
        for (Class<?> type : all)
            names.add(type.getName());
        assertThat(names).as("the classes whose class files are read")
                         .contains(GcPauseInterval.class.getName() + "$Ended",
                                   JvmGcPausesTable.class.getName() + "$LocalPartition",
                                   JvmGcPausesTable.class.getName() + "$LocalDataSet");

        List<Map.Entry<String, String>> files = new ArrayList<>();
        for (String name : names)
            files.add(Map.entry(name, new String(classFile(name), StandardCharsets.ISO_8859_1)));
        return files;
    }

    private static byte[] classFile(String className) throws IOException
    {
        String resource = className.replace('.', '/') + ".class";
        try (InputStream in = JvmGcPausesTable.class.getClassLoader().getResourceAsStream(resource))
        {
            assertThat(in).as("the class file of %s", className).isNotNull();
            return in.readAllBytes();
        }
    }

    /**
     * No thread but the test's own runs code of the table or the interval.
     */
    private static void assertNoThreadOfTheClasses()
    {
        Thread current = Thread.currentThread();
        for (Map.Entry<Thread, StackTraceElement[]> thread : Thread.getAllStackTraces().entrySet())
        {
            if (thread.getKey() == current)
                continue;
            for (StackTraceElement frame : thread.getValue())
            {
                for (Class<?> type : CLASSES)
                    assertThat(frame.getClassName()).as("a frame of thread %s", thread.getKey().getName())
                                                    .doesNotStartWith(type.getName());
            }
        }
    }

    /**
     * The classes name no class that starts a thread or schedules a task. The atomic classes start no thread and
     * the interval uses one, so the list leaves them out.
     */
    private static void assertClassesNameNoThreadOrTask() throws IOException
    {
        for (Map.Entry<String, String> classFile : classFiles())
        {
            for (String name : new String[]{ "java/lang/Thread", "java/util/Timer", "java/util/concurrent/Executor",
                                             "java/util/concurrent/ExecutorService", "java/util/concurrent/ScheduledExecutorService",
                                             "java/util/concurrent/Executors", "java/util/concurrent/ForkJoinPool",
                                             "java/util/concurrent/CompletableFuture", "org/apache/cassandra/concurrent/" })
                assertThat(classFile.getValue()).as("the class file of %s names %s", classFile.getKey(), name).doesNotContain(name);
        }
    }
}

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


package org.chronitondb.metrics.microbench;

import java.util.concurrent.TimeUnit;

import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Threads;
import org.openjdk.jmh.annotations.Warmup;

import org.apache.cassandra.cql3.CQLTester;
import org.apache.cassandra.db.Keyspace;
import org.chronitondb.metrics.CompactionTimingMetrics;

/**
 * The time of one recording of a compaction time, on one thread and on one thread for each processor, every thread
 * recording into the same two timers and the same two counters of one table store.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 1, timeUnit = TimeUnit.SECONDS)
@Measurement(iterations = 5, time = 2, timeUnit = TimeUnit.SECONDS)
@Fork(value = 1)
@State(Scope.Benchmark)
public class CompactionTimingBench extends CQLTester
{
    /** One second, a measured time inside the range of the timers. */
    private static final long MEASURED_NANOS = TimeUnit.SECONDS.toNanos(1);

    private CompactionTimingMetrics metrics;

    @Setup(Level.Trial)
    public void setup() throws Throwable
    {
        CQLTester.setUpClass();
        String keyspace = createKeyspace("CREATE KEYSPACE %s WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 1} AND durable_writes = false");
        String table = createTable(keyspace, "CREATE TABLE %s (k int PRIMARY KEY, v int)");
        Keyspace.system().forEach(each -> each.getColumnFamilyStores().forEach(store -> store.disableAutoCompaction()));
        metrics = Keyspace.open(keyspace).getColumnFamilyStore(table).metric.compactionTiming;
    }

    @TearDown(Level.Trial)
    public void teardown()
    {
        CQLTester.cleanup();
    }

    @Benchmark
    @Threads(1)
    public void recordOnOneThread()
    {
        metrics.record(MEASURED_NANOS);
    }

    @Benchmark
    @Threads(Threads.MAX)
    public void recordOnSeveralThreads()
    {
        metrics.record(MEASURED_NANOS);
    }
}

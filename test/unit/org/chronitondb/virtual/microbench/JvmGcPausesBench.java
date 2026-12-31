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


package org.chronitondb.virtual.microbench;

import java.lang.management.ManagementFactory;
import java.util.concurrent.TimeUnit;

import javax.management.Notification;
import javax.management.openmbean.CompositeData;

import com.sun.management.GarbageCollectionNotificationInfo;
import com.sun.management.GarbageCollectorMXBean;
import com.sun.management.GcInfo;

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
import org.apache.cassandra.cql3.UntypedResultSet;
import org.apache.cassandra.service.CassandraDaemon;
import org.apache.cassandra.service.GCInspector;
import org.chronitondb.virtual.GcPauseInterval;

/**
 * What the hook of the GC pauses table adds to the listener's work for one collection, and what a read of the table
 * costs beside a read of one row of a stock virtual table. Each method gives the average time of one call.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 1, timeUnit = TimeUnit.SECONDS)
@Measurement(iterations = 5, time = 2, timeUnit = TimeUnit.SECONDS)
@Fork(value = 1)
@Threads(1)
@State(Scope.Benchmark)
public class JvmGcPausesBench extends CQLTester
{
    /** The collector that the listener does not treat as partly concurrent. */
    private static final String YOUNG = "G1 Young Generation";

    /** How many tries the setup makes to see a young collection before it gives up. */
    private static final int ALLOCATION_ROUNDS = 1_000_000;

    private GCInspector listener;
    private Notification notification;
    private GcPauseInterval ownInterval;
    private long duration;

    /** Keeps the arrays of the setup reachable, so the JVM cannot drop the allocations. */
    private byte[] sink;

    @Setup(Level.Trial)
    public void setup() throws Throwable
    {
        CQLTester.setUpClass();
        CassandraDaemon.getInstanceForTesting().setupVirtualKeyspaces();

        GcInfo gcInfo = lastYoungCollection();
        duration = gcInfo.getDuration();
        CompositeData userData = new GarbageCollectionNotificationInfo(YOUNG, "end of minor GC", "G1 Evacuation Pause", gcInfo).toCompositeData(null);
        notification = new Notification(GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION, YOUNG, 1);
        notification.setUserData(userData);

        listener = new GCInspector();
        ownInterval = new GcPauseInterval();
    }

    @TearDown(Level.Trial)
    public void teardown()
    {
        CQLTester.cleanup();
    }

    @Benchmark
    public void listenerWithTheHook()
    {
        listener.handleNotification(notification, null);
    }

    @Benchmark
    public void hookAlone()
    {
        ownInterval.add(duration);
    }

    @Benchmark
    public UntypedResultSet readTheTable()
    {
        return execute("SELECT * FROM system_views.jvm_gc_pauses");
    }

    @Benchmark
    public UntypedResultSet readAStockTable()
    {
        return execute("SELECT * FROM system_views.settings WHERE name = 'cluster_name'");
    }

    /**
     * The last collection of the young generation collector, after one more that the setup makes by allocating until
     * the collector's count grows.
     */
    private GcInfo lastYoungCollection()
    {
        GarbageCollectorMXBean young = null;
        for (GarbageCollectorMXBean bean : ManagementFactory.getPlatformMXBeans(GarbageCollectorMXBean.class))
        {
            if (bean.getName().equals(YOUNG))
                young = bean;
        }
        if (young == null)
            throw new IllegalStateException("the JVM has no collector named " + YOUNG);

        long before = young.getCollectionCount();
        for (int round = 0; round < ALLOCATION_ROUNDS && young.getCollectionCount() == before; round++)
            sink = new byte[64 * 1024];

        GcInfo last = young.getLastGcInfo();
        if (young.getCollectionCount() == before || last == null)
            throw new IllegalStateException("the collector " + YOUNG + " made no collection during the setup");
        return last;
    }
}

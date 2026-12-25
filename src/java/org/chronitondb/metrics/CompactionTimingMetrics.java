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


package org.chronitondb.metrics;

import java.util.concurrent.TimeUnit;

import com.codahale.metrics.Counter;
import com.codahale.metrics.Timer;

import org.apache.cassandra.db.ColumnFamilyStore;
import org.apache.cassandra.metrics.CassandraMetricsRegistry;
import org.apache.cassandra.metrics.CassandraMetricsRegistry.MetricName;
import org.apache.cassandra.metrics.DecayingEstimatedHistogramReservoir;
import org.apache.cassandra.metrics.TableMetrics;

import static org.apache.cassandra.metrics.CassandraMetricsRegistry.Metrics;

/**
 * How long the compactions of a table store take, and of the whole node.
 * <p>
 * Each store has a timer and a counter of its own, and the class holds the timer and the counter of the node.
 * A compaction task that completes records its measured time once, into the metrics of its store and into those
 * of the node. The timers keep their values in microseconds in a histogram of 164 buckets, so that a compaction
 * of up to 210 days fits, and the counters add the whole microseconds of each duration.
 * <p>
 * Any compaction thread calls {@link #record} with no lock, at the same time as other compaction threads. Each of the
 * four metrics adds a value by atomic operations of its own, so the count of a timer and the counters lose no value.
 * A value that a timer records while another thread rescales its histogram can be missing from the minimum, the
 * maximum, the mean and the percentiles, as for every timer of Apache Cassandra. A reader may see one value in one
 * metric before it is in the others.
 */
public final class CompactionTimingMetrics implements TableMetrics.ReleasableMetric
{
    /** The JMX domain of the metrics, the type of a table store or of the node, and the names of the two metrics. */
    private static final String GROUP = "org.chronitondb.metrics";
    private static final String TYPE = "CompactionTiming";
    private static final String INDEX_TYPE = "IndexCompactionTiming";
    private static final String TIMER_NAME = "CompactionTime";
    private static final String COUNTER_NAME = "CompactionTotalTime";

    /** The scope of the node metrics in the registry, as Apache Cassandra holds the total of a table metric. */
    private static final String NODE_SCOPE = "all";

    /** The number of buckets of a timer, which ends at 210 days in microseconds. */
    private static final int BUCKET_COUNT = DecayingEstimatedHistogramReservoir.DEFAULT_BUCKET_COUNT;

    /** The upper edge of the highest bucket of a timer in nanoseconds. A longer duration counts as this value. */
    private static final long HIGHEST_TIMER_VALUE_NANOS = TimeUnit.MICROSECONDS.toNanos(
        DecayingEstimatedHistogramReservoir.DEFAULT_WITHOUT_ZERO_BUCKET_OFFSETS[DecayingEstimatedHistogramReservoir.DEFAULT_WITHOUT_ZERO_BUCKET_OFFSETS.length - 1]);

    private static final MetricName NODE_TIMER_NAME = new MetricName(GROUP, TYPE, TIMER_NAME, NODE_SCOPE, mbeanName(TYPE, null, null, TIMER_NAME));
    private static final MetricName NODE_COUNTER_NAME = new MetricName(GROUP, TYPE, COUNTER_NAME, NODE_SCOPE, mbeanName(TYPE, null, null, COUNTER_NAME));

    private static final Timer nodeTimer = createTimer(NODE_TIMER_NAME);
    private static final Counter nodeCounter = Metrics.counter(NODE_COUNTER_NAME);

    private final MetricName timerName;
    private final MetricName counterName;
    private final Timer timer;
    private final Counter counter;

    /**
     * Makes and registers the timer and the counter of the store. Where the registry holds a metric under a name
     * already, the store records into that metric.
     */
    public CompactionTimingMetrics(ColumnFamilyStore cfs)
    {
        String type = cfs.isIndex() ? INDEX_TYPE : TYPE;
        String keyspace = cfs.getKeyspaceName();
        String table = cfs.name;
        timerName = tableMetricName(type, keyspace, table, TIMER_NAME);
        counterName = tableMetricName(type, keyspace, table, COUNTER_NAME);
        timer = createTimer(timerName);
        counter = Metrics.counter(counterName);
    }

    /**
     * Records the measured time of a compaction task that completed. A time below zero counts as zero, and the
     * timers take a time beyond their highest bucket as the upper edge of that bucket. Any compaction thread calls it
     * with no lock, as the class comment says.
     */
    public void record(long measuredNanos)
    {
        long durationNanos = Math.max(measuredNanos, 0L);
        long timerNanos = Math.min(durationNanos, HIGHEST_TIMER_VALUE_NANOS);
        long durationMicros = TimeUnit.NANOSECONDS.toMicros(durationNanos);

        timer.update(timerNanos, TimeUnit.NANOSECONDS);
        counter.inc(durationMicros);
        nodeTimer.update(timerNanos, TimeUnit.NANOSECONDS);
        nodeCounter.inc(durationMicros);
    }

    /**
     * Takes the two metrics of the store out of the registry and out of JMX. A name that is gone already is skipped.
     */
    @Override
    public void release()
    {
        Metrics.remove(timerName);
        Metrics.remove(counterName);
    }

    /** The registry name and the MBean name of one metric of a table store or an index table. */
    private static MetricName tableMetricName(String type, String keyspace, String table, String metric)
    {
        String name = metric + '.' + keyspace + '.' + table;
        return new MetricName(GROUP, type, name, null, mbeanName(type, keyspace, table, metric));
    }

    private static String mbeanName(String type, String keyspace, String table, String metric)
    {
        StringBuilder mbeanName = new StringBuilder(GROUP).append(":type=").append(type);
        if (keyspace != null)
            mbeanName.append(",keyspace=").append(keyspace).append(",scope=").append(table);
        return mbeanName.append(",name=").append(metric).toString();
    }

    private static Timer createTimer(MetricName name)
    {
        return Metrics.timer(name, CassandraMetricsRegistry.createReservoir(TimeUnit.MICROSECONDS, BUCKET_COUNT));
    }
}

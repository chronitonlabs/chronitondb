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

import java.util.TreeMap;

import com.google.common.annotations.VisibleForTesting;

import org.apache.cassandra.db.Clustering;
import org.apache.cassandra.db.DecoratedKey;
import org.apache.cassandra.db.EmptyIterators;
import org.apache.cassandra.db.filter.ClusteringIndexFilter;
import org.apache.cassandra.db.filter.ColumnFilter;
import org.apache.cassandra.db.marshal.LongType;
import org.apache.cassandra.db.marshal.UTF8Type;
import org.apache.cassandra.db.rows.UnfilteredRowIterator;
import org.apache.cassandra.db.virtual.AbstractVirtualTable;
import org.apache.cassandra.db.virtual.SimpleDataSet;
import org.apache.cassandra.dht.LocalPartitioner;
import org.apache.cassandra.schema.TableMetadata;

/**
 * The garbage collection pauses of this node since the last read of the table, in one row keyed {@code local}.
 * A read that builds the row ends the interval it shows and starts the next one. A read whose key, token range or
 * clustering filter leaves the row out takes nothing, so a later page of a paged read leaves the interval open.
 */
public final class JvmGcPausesTable extends AbstractVirtualTable
{
    public static final String TABLE_NAME = "jvm_gc_pauses";

    private static final String KEY = "key";
    private static final String LOCAL = "local";
    private static final String INTERVAL_MILLIS = "interval_millis";
    private static final String PAUSE_COUNT = "pause_count";
    private static final String TOTAL_PAUSE_MILLIS = "total_pause_millis";
    private static final String MAX_PAUSE_MILLIS = "max_pause_millis";

    private final GcPauseInterval interval;
    private final DecoratedKey localKey;

    public JvmGcPausesTable(String keyspace)
    {
        this(keyspace, GcPauseInterval.instance);
    }

    /**
     * Builds the table on an interval that a test supplies. Only test code calls this.
     */
    @VisibleForTesting
    public JvmGcPausesTable(String keyspace, GcPauseInterval interval)
    {
        super(TableMetadata.builder(keyspace, TABLE_NAME)
                           .kind(TableMetadata.Kind.VIRTUAL)
                           .partitioner(new LocalPartitioner(UTF8Type.instance))
                           .addPartitionKeyColumn(KEY, UTF8Type.instance)
                           .addRegularColumn(INTERVAL_MILLIS, LongType.instance)
                           .addRegularColumn(PAUSE_COUNT, LongType.instance)
                           .addRegularColumn(TOTAL_PAUSE_MILLIS, LongType.instance)
                           .addRegularColumn(MAX_PAUSE_MILLIS, LongType.instance)
                           .build());
        this.interval = interval;
        this.localKey = metadata().partitioner.decorateKey(UTF8Type.instance.decompose(LOCAL));
    }

    /**
     * Returns the one partition without taking the interval. Only a read that selects the row takes it.
     */
    @Override
    public DataSet data()
    {
        TreeMap<DecoratedKey, Partition> partitions = new TreeMap<>(DecoratedKey.comparator);
        partitions.put(localKey, new LocalPartition());
        return new LocalDataSet(partitions);
    }

    private static final class LocalDataSet extends AbstractDataSet
    {
        private LocalDataSet(TreeMap<DecoratedKey, Partition> partitions)
        {
            super(partitions);
        }
    }

    private final class LocalPartition implements Partition
    {
        @Override
        public DecoratedKey key()
        {
            return localKey;
        }

        @Override
        public UnfilteredRowIterator toRowIterator(TableMetadata metadata,
                                                   ClusteringIndexFilter clusteringIndexFilter,
                                                   ColumnFilter columnFilter,
                                                   long now)
        {
            // The table has no clustering column, so its one row has the empty clustering. A later page asks
            // for rows after that one and so selects none, and such a read leaves the interval open.
            if (!clusteringIndexFilter.selects(Clustering.EMPTY))
                return EmptyIterators.unfilteredRow(metadata, localKey, clusteringIndexFilter.isReversed());

            GcPauseInterval.Ended ended = interval.take();
            SimpleDataSet result = new SimpleDataSet(metadata);
            result.row(LOCAL)
                  .column(INTERVAL_MILLIS, ended.intervalMillis())
                  .column(PAUSE_COUNT, ended.pauseCount())
                  .column(TOTAL_PAUSE_MILLIS, ended.totalPauseMillis())
                  .column(MAX_PAUSE_MILLIS, ended.maxPauseMillis());
            return result.getPartition(localKey).toRowIterator(metadata, clusteringIndexFilter, columnFilter, now);
        }
    }
}

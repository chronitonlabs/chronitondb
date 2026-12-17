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
import java.nio.ByteBuffer;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.google.common.annotations.VisibleForTesting;

import org.apache.cassandra.db.DecoratedKey;
import org.apache.cassandra.db.Directories;
import org.apache.cassandra.db.marshal.LongType;
import org.apache.cassandra.db.marshal.UTF8Type;
import org.apache.cassandra.db.virtual.AbstractVirtualTable;
import org.apache.cassandra.db.virtual.SimpleDataSet;
import org.apache.cassandra.dht.LocalPartitioner;
import org.apache.cassandra.exceptions.OverloadedException;
import org.apache.cassandra.io.util.CheckedFunction;
import org.apache.cassandra.io.util.FileStoreUtils;
import org.apache.cassandra.schema.TableMetadata;

/**
 * The data directories of this node, one row for each, with the total and the usable space of the file system
 * of each directory, asked afresh at each read. The table keeps nothing between reads but one flag, which lets
 * one read build the rows at a time, so a file system that does not answer holds one request thread at most.
 */
public final class DataDirectoriesTable extends AbstractVirtualTable
{
    public static final String TABLE_NAME = "data_directories";

    private static final String PATH = "path";
    private static final String TOTAL_BYTES = "total_bytes";
    private static final String FREE_BYTES = "free_bytes";

    private static final String FAILED_READ = "Cannot read the space of data directory ";
    private static final String REFUSED_READ = "Cannot read system_views.data_directories: an earlier read of the table still runs on this node";

    private final Supplier<? extends Iterable<Directories.DataDirectory>> directories;
    private final CheckedFunction<Path, FileStore, IOException> fileStores;
    private final AtomicBoolean reading = new AtomicBoolean();

    public DataDirectoriesTable(String keyspace)
    {
        // A lambda and no method reference, so the data directories are read at a read and not when the table is built.
        this(keyspace, () -> Directories.dataDirectories.getAllDirectories(), Files::getFileStore);
    }

    /**
     * Builds the table on data directories and a look up of file stores that a test supplies. Only test code calls this.
     */
    @VisibleForTesting
    public DataDirectoriesTable(String keyspace,
                                Supplier<? extends Iterable<Directories.DataDirectory>> directories,
                                CheckedFunction<Path, FileStore, IOException> fileStores)
    {
        super(TableMetadata.builder(keyspace, TABLE_NAME)
                           .kind(TableMetadata.Kind.VIRTUAL)
                           .partitioner(new LocalPartitioner(UTF8Type.instance))
                           .addPartitionKeyColumn(PATH, UTF8Type.instance)
                           .addRegularColumn(TOTAL_BYTES, LongType.instance)
                           .addRegularColumn(FREE_BYTES, LongType.instance)
                           .build());
        this.directories = directories;
        this.fileStores = fileStores;
    }

    /**
     * Builds the row of every data directory. A read that starts while an earlier read still builds its rows
     * is refused before it asks for anything.
     */
    @Override
    public DataSet data()
    {
        if (!reading.compareAndSet(false, true))
            throw new OverloadedException(REFUSED_READ);
        try
        {
            SimpleDataSet result = new SimpleDataSet(metadata());
            for (Directories.DataDirectory directory : directories.get())
            {
                String path = directory.location.path();
                FileStore store = fileStore(directory.location.toPath(), path);
                Consumer<IOException> fail = e -> { throw failedRead(path, e); };
                result.row(path)
                      .column(TOTAL_BYTES, FileStoreUtils.tryGetSpace(store, FileStore::getTotalSpace, fail))
                      .column(FREE_BYTES, FileStoreUtils.tryGetSpace(store, FileStore::getUsableSpace, fail));
            }
            return result;
        }
        finally
        {
            reading.set(false);
        }
    }

    /**
     * Builds every row for a key that is the path of a data directory, and no row for any other key.
     * The key is compared in memory and never given to a file system, and a key of no data directory starts no read.
     */
    @Override
    public DataSet data(DecoratedKey partitionKey)
    {
        ByteBuffer key = partitionKey.getKey();
        for (Directories.DataDirectory directory : directories.get())
        {
            if (UTF8Type.instance.decompose(directory.location.path()).equals(key))
                return data();
        }
        return new SimpleDataSet(metadata());
    }

    private FileStore fileStore(Path location, String path)
    {
        try
        {
            return fileStores.apply(location);
        }
        catch (IOException e)
        {
            throw failedRead(path, e);
        }
    }

    /**
     * The error of a file system that cannot be read. It carries the text of the exception of the JVM in its message
     * and has no cause, so no rule by which the node acts on an error or on its causes finds anything in it.
     */
    private static RuntimeException failedRead(String path, IOException e)
    {
        return new RuntimeException(FAILED_READ + path + ": " + e, null);
    }
}

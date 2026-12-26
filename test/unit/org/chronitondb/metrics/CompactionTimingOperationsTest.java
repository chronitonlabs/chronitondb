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

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Lists;
import org.junit.BeforeClass;
import org.junit.Test;

import net.bytebuddy.ByteBuddy;
import net.bytebuddy.agent.ByteBuddyAgent;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.dynamic.ClassFileLocator;
import net.bytebuddy.dynamic.loading.ClassReloadingStrategy;

import org.apache.cassandra.ServerTestUtils;
import org.apache.cassandra.Util;
import org.apache.cassandra.config.CassandraRelevantProperties;
import org.apache.cassandra.config.DatabaseDescriptor;
import org.apache.cassandra.cql3.CQLTester;
import org.apache.cassandra.cql3.QueryProcessor;
import org.apache.cassandra.cql3.UntypedResultSet;
import org.apache.cassandra.db.ColumnFamilyStore;
import org.apache.cassandra.db.Keyspace;
import org.apache.cassandra.db.SystemKeyspace;
import org.apache.cassandra.db.compaction.AbstractCompactionTask;
import org.apache.cassandra.db.compaction.ActiveCompactionsTracker;
import org.apache.cassandra.db.compaction.CompactionInterruptedException;
import org.apache.cassandra.db.compaction.CompactionManager;
import org.apache.cassandra.db.compaction.CompactionStrategyManager;
import org.apache.cassandra.db.compaction.CompactionTask;
import org.apache.cassandra.db.compaction.OperationType;
import org.apache.cassandra.db.compaction.SingleSSTableLCSTask;
import org.apache.cassandra.db.lifecycle.LifecycleTransaction;
import org.apache.cassandra.dht.ByteOrderedPartitioner.BytesToken;
import org.apache.cassandra.dht.Range;
import org.apache.cassandra.dht.Token;
import org.apache.cassandra.io.sstable.IScrubber;
import org.apache.cassandra.io.sstable.IVerifier;
import org.apache.cassandra.io.sstable.LegacySSTableTest;
import org.apache.cassandra.io.sstable.format.SSTableFormat.Components;
import org.apache.cassandra.io.sstable.format.SSTableReader;
import org.apache.cassandra.locator.InetAddressAndPort;
import org.apache.cassandra.locator.RangesAtEndpoint;
import org.apache.cassandra.locator.Replica;
import org.apache.cassandra.locator.TokenMetadata;
import org.apache.cassandra.net.MessagingService;
import org.apache.cassandra.notifications.SSTableRepairStatusChanged;
import org.apache.cassandra.repair.RepairJobDesc;
import org.apache.cassandra.repair.ValidationManager;
import org.apache.cassandra.repair.Validator;
import org.apache.cassandra.repair.consistent.LocalSessionAccessor;
import org.apache.cassandra.repair.state.ValidationState;
import org.apache.cassandra.schema.CompactionParams;
import org.apache.cassandra.schema.SchemaConstants;
import org.apache.cassandra.service.ActiveRepairService;
import org.apache.cassandra.service.StorageService;
import org.apache.cassandra.streaming.PreviewKind;
import org.apache.cassandra.utils.ByteBufferUtil;
import org.apache.cassandra.utils.Clock;
import org.apache.cassandra.utils.FBUtilities;
import org.apache.cassandra.utils.TimeUUID;
import org.apache.cassandra.utils.concurrent.Refs;
import org.chronitondb.metrics.CompactionTimingMetricsTest.ClockTracker;

import static net.bytebuddy.matcher.ElementMatchers.named;
import static org.apache.cassandra.db.compaction.AbstractPendingRepairTest.mutateRepaired;
import static org.apache.cassandra.utils.TimeUUID.Generator.nextTimeUUID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.chronitondb.metrics.CompactionTimingMetricsTest.counterValue;
import static org.chronitondb.metrics.CompactionTimingMetricsTest.featureReadings;
import static org.chronitondb.metrics.CompactionTimingMetricsTest.nodeCount;
import static org.chronitondb.metrics.CompactionTimingMetricsTest.nodeTotal;
import static org.chronitondb.metrics.CompactionTimingMetricsTest.runTask;
import static org.chronitondb.metrics.CompactionTimingMetricsTest.stopBackgroundCompaction;
import static org.chronitondb.metrics.CompactionTimingMetricsTest.tableRegistryName;
import static org.chronitondb.metrics.CompactionTimingMetricsTest.timerCount;
import static org.chronitondb.metrics.CompactionTimingMetricsTest.waitForNoCompaction;

/**
 * Which work of a node the metrics of compaction timing count, and which work they leave out.
 */
public class CompactionTimingOperationsTest extends CQLTester
{
    private static final String TIMER = "CompactionTime";
    private static final String COUNTER = "CompactionTotalTime";
    private static final long BOUND_NANOS = TimeUnit.MINUTES.toNanos(2);

    private static final String[] STRATEGIES = { "SizeTieredCompactionStrategy",
                                                 "LeveledCompactionStrategy",
                                                 "TimeWindowCompactionStrategy",
                                                 "UnifiedCompactionStrategy" };

    // The unified strategy has no compaction of one sstable for its tombstones.
    private static final String[] TOMBSTONE_STRATEGIES = { "SizeTieredCompactionStrategy",
                                                           "LeveledCompactionStrategy",
                                                           "TimeWindowCompactionStrategy" };

    /**
     * Takes the place of the set up of the base class, so that the node keeps the partitioner of the unit test
     * configuration, the one that wrote the sstables of an older version the class loads.
     */
    @BeforeClass
    public static void setUpClass()
    {
        CassandraRelevantProperties.SUPERUSER_SETUP_DELAY_MS.setLong(0);
        ServerTestUtils.daemonInitialization();
        prepareServer();
        LegacySSTableTest.defineSchema();
        DatabaseDescriptor.setMaterializedViewsEnabled(true);
        LocalSessionAccessor.startup();
        // A node on its own has no peer to answer, so the messages of a repair go nowhere.
        MessagingService.instance().outboundSink.add((message, to) -> false);
        HistoryWriteFault.install();
        try
        {
            stopBackgroundCompaction();
        }
        catch (InterruptedException e)
        {
            throw new AssertionError(e);
        }
    }

    @Test
    public void testEachKindOfCompactionIsTimed() throws Throwable
    {
        assertEachKindOfEachStrategyIsTimed();
        assertTombstoneCompactionIsTimed();
        assertAutomaticUpgradeIsTimed();
    }

    /** The first phase of the test: each kind of work, under each compaction strategy. */
    private void assertEachKindOfEachStrategyIsTimed() throws Throwable
    {
        for (String strategy : STRATEGIES)
        {
            String table = strategyTable(strategy, "");
            ColumnFamilyStore store = getColumnFamilyStore(KEYSPACE, table);

            writeSSTables(store, 4);
            assertKindIsTimed("a background compaction", store, () -> runBackgroundUntil(store, () -> historyRows(store) > 0));

            writeSSTables(store, 2);
            assertKindIsTimed("a major compaction", store, () -> store.forceMajorCompaction());

            writeSSTables(store, 2);
            assertKindIsTimed("a compaction of a token range", store, () -> CompactionManager.instance.forceCompactionForTokenRange(store, Collections.singletonList(wholeRing(store))));

            writeSSTables(store, 2);
            assertKindIsTimed("a compaction of one partition", store, () -> CompactionManager.instance.forceCompactionForKey(store, store.decorateKey(ByteBufferUtil.bytes(1))));

            writeSSTables(store, 2);
            assertKindIsTimed("a user defined compaction", store, () -> CompactionManager.instance.forceUserDefinedCompaction(dataFiles(store)));

            writeSSTables(store, 2);
            assertKindIsTimed("upgradesstables", store, () -> StorageService.instance.upgradeSSTables(KEYSPACE, false, Long.MAX_VALUE, 0, table));

            writeSSTables(store, 2);
            schemaChange(String.format("ALTER TABLE %s.%s WITH compression = {'class': 'DeflateCompressor'}", KEYSPACE, table));
            assertKindIsTimed("recompress_sstables", store, () -> StorageService.instance.recompressSSTables(KEYSPACE, 0, table));

            writeSSTables(store, 2);
            assertKindIsTimed("garbagecollect", store, () -> CompactionManager.instance.performGarbageCollection(store, CompactionParams.TombstoneOption.ROW, 1));
        }
    }

    /** The second phase of the test: a tombstone compaction of one sstable, under each strategy that runs one. */
    private void assertTombstoneCompactionIsTimed() throws Throwable
    {
        for (String strategy : TOMBSTONE_STRATEGIES)
        {
            String options = ", 'tombstone_threshold': '0.01', 'tombstone_compaction_interval': '1', 'unchecked_tombstone_compaction': 'true'";
            String table = strategyTable(strategy, options);
            ColumnFamilyStore store = getColumnFamilyStore(KEYSPACE, table);
            for (int k = 1; k <= 8; k++)
                executeFormattedQuery(String.format("INSERT INTO %s.%s (k, v) VALUES (?, ?)", KEYSPACE, table), k, k);
            for (int k = 1; k <= 7; k++)
                executeFormattedQuery(String.format("DELETE FROM %s.%s WHERE k = ?", KEYSPACE, table), k);
            Util.flush(store);
            // The tombstones can be dropped, and the sstable is old enough, once the second after them has passed.
            Thread.sleep(2000);
            assertKindIsTimed("a tombstone compaction", store, () -> runBackgroundUntil(store, () -> historyRows(store) > 0));
        }
    }

    /** The third phase of the test: the upgrade of an sstable that the node starts by itself. */
    private static void assertAutomaticUpgradeIsTimed() throws Throwable
    {
        String version = LegacySSTableTest.legacyVersions[LegacySSTableTest.legacyVersions.length - 1];
        LegacySSTableTest.truncateLegacyTables(version);
        LegacySSTableTest.loadLegacyTables(version);
        stopBackgroundCompaction();
        ColumnFamilyStore legacy = Keyspace.open("legacy_tables").getColumnFamilyStore("legacy_" + version + "_simple");
        assertThat(holdsOlderVersion(legacy)).as("the loaded table holds an sstable of an older version").isTrue();
        assertKindIsTimed("the automatic upgrade of an sstable", legacy, () -> {
            DatabaseDescriptor.setAutomaticSSTableUpgradeEnabled(true);
            try
            {
                runBackgroundUntil(legacy, () -> !holdsOlderVersion(legacy));
            }
            finally
            {
                DatabaseDescriptor.setAutomaticSSTableUpgradeEnabled(false);
            }
        });
    }

    @Test
    public void testCompactionOfTheHistoryTableIsTimed() throws Throwable
    {
        ColumnFamilyStore history = Keyspace.open(SchemaConstants.SYSTEM_KEYSPACE_NAME).getColumnFamilyStore(SystemKeyspace.COMPACTION_HISTORY);
        Util.flush(history);
        Set<SSTableReader> earlier = new HashSet<>(history.getLiveSSTables());
        for (int i = 0; i < 2; i++)
        {
            ColumnFamilyStore other = filledTable();
            runTask(other, ActiveCompactionsTracker.NOOP);
            Util.flush(history);
        }
        Set<SSTableReader> written = new HashSet<>(history.getLiveSSTables());
        written.removeAll(earlier);
        assertThat(written).as("sstables of the history table the two compactions wrote").hasSize(2);

        String timer = tableRegistryName(SchemaConstants.SYSTEM_KEYSPACE_NAME, SystemKeyspace.COMPACTION_HISTORY, TIMER);
        String counter = tableRegistryName(SchemaConstants.SYSTEM_KEYSPACE_NAME, SystemKeyspace.COMPACTION_HISTORY, COUNTER);
        long tableCount = timerCount(timer);
        long tableTotal = counterValue(counter);
        long count = nodeCount();
        long total = nodeTotal();

        try (LifecycleTransaction txn = history.getTracker().tryModify(written, OperationType.COMPACTION))
        {
            assertThat(txn).as("the two sstables of the history table could be marked as compacting").isNotNull();
            new CompactionTask(history, txn, 0).execute(ActiveCompactionsTracker.NOOP);
        }

        assertThat(timerCount(timer) - tableCount).as("rise of the count of the history table").isEqualTo(1);
        assertThat(nodeCount() - count).as("rise of the count of the node").isEqualTo(1);
        assertThat(nodeTotal() - total).as("rise of the counter of the node against the rise of the counter of the history table")
                                       .isEqualTo(counterValue(counter) - tableTotal);
    }

    @Test
    public void testOtherWorkOnTheCompactionThreadsIsNotTimed() throws Throwable
    {
        ColumnFamilyStore cleaned = filledTable();
        long rowsBefore = rows(cleaned);
        TokenMetadata ring = StorageService.instance.getTokenMetadata();
        InetAddressAndPort local = FBUtilities.getBroadcastAddressAndPort();
        Collection<Token> localTokens = ring.getTokens(local);
        assertNothingTimed("a cleanup", () -> {
            ring.clearUnsafe();
            try
            {
                ring.updateNormalToken(new BytesToken(new byte[]{ 2 }), local);
                ring.updateNormalToken(new BytesToken(new byte[]{ 1 }), InetAddressAndPort.getByName("127.0.0.2"));
                CompactionManager.instance.performCleanup(cleaned, 1);
            }
            finally
            {
                ring.clearUnsafe();
                ring.updateNormalTokens(localTokens, local);
            }
        });
        assertThat(rows(cleaned)).as("rows after the cleanup").isLessThan(rowsBefore);

        ColumnFamilyStore scrubbed = filledTable();
        assertNothingTimed("a scrub", () -> assertWorkFinished(() -> CompactionManager.instance.performScrub(scrubbed, IScrubber.options().build(), 1)));

        ColumnFamilyStore verified = filledTable();
        assertNothingTimed("a verify", () -> assertWorkFinished(() -> CompactionManager.instance.performVerify(verified, IVerifier.options().build())));

        ColumnFamilyStore validated = filledTable();
        assertNothingTimed("a validation", () -> assertWorkFinished(() -> validate(validated)));

        ColumnFamilyStore anticompacted = filledTable(1);
        int sstablesBefore = anticompacted.getLiveSSTables().size();
        assertNothingTimed("an anticompaction", () -> anticompact(anticompacted));
        assertThat(anticompacted.getLiveSSTables()).as("sstables after the anticompaction").hasSize(sstablesBefore + 1);

        ColumnFamilyStore indexed = filledTable();
        // The storage attached index does not take the partitioner this class keeps, so the index is of the legacy kind.
        assertNothingTimed("an index build", () -> createIndex("CREATE INDEX ON %s (v) " + CompactionTimingMetricsTest.LEGACY_INDEX));
        assertThat(executeFormattedQuery(String.format("SELECT k FROM %s.%s WHERE v = 2", KEYSPACE, indexed.name))).as("rows the index returns").isNotEmpty();

        ColumnFamilyStore viewed = filledTable();
        String[] view = new String[1];
        assertNothingTimed("a view build", () -> view[0] = createView("CREATE MATERIALIZED VIEW %s AS SELECT * FROM %s WHERE k IS NOT NULL AND v IS NOT NULL PRIMARY KEY (v, k)"));
        assertThat(executeFormattedQuery(String.format("SELECT k FROM %s.%s", KEYSPACE, view[0]))).as("rows the view returns").hasSize((int) rows(viewed));

        String leveled = strategyTable("LeveledCompactionStrategy", ", 'single_sstable_uplevel': true");
        ColumnFamilyStore uplevelled = getColumnFamilyStore(KEYSPACE, leveled);
        writeSSTables(uplevelled, 1);
        SSTableReader moved = uplevelled.getLiveSSTables().iterator().next();
        assertNothingTimed("a move of one sstable to another level", () -> {
            try (LifecycleTransaction txn = uplevelled.getTracker().tryModify(moved, OperationType.COMPACTION))
            {
                assertThat(txn).as("the sstable could be marked as compacting").isNotNull();
                new SingleSSTableLCSTask(uplevelled, txn, 2).execute(ActiveCompactionsTracker.NOOP);
            }
        });
        assertThat(uplevelled.getLiveSSTables()).as("sstables after the move").hasSize(1);
        assertThat(uplevelled.getLiveSSTables().iterator().next().getSSTableLevel()).as("level after the move").isEqualTo(2);

        ColumnFamilyStore repaired = filledTable(1);
        SSTableReader pending = repaired.getLiveSSTables().iterator().next();
        pendInAFinishedRepair(repaired, pending);
        assertNothingTimed("a move of sstables out of a finished repair", () -> {
            CompactionStrategyManager strategies = repaired.getCompactionStrategyManager();
            strategies.enable();
            try
            {
                AbstractCompactionTask task = strategies.getNextBackgroundTask(FBUtilities.nowInSeconds());
                assertThat(task).as("the task of the finished repair").isNotNull();
                assertThat(task.getClass().getSimpleName()).as("the kind of the task of the finished repair").isEqualTo("RepairFinishedCompactionTask");
                task.execute(ActiveCompactionsTracker.NOOP);
            }
            finally
            {
                strategies.disable();
            }
        });
        assertThat(pending.isPendingRepair()).as("the sstable is pending repair after the move").isFalse();
    }

    @Test
    public void testRunThatDoesNotCompleteIsNotTimed() throws Throwable
    {
        ColumnFamilyStore empty = filledTable();
        ClockTracker emptyTracker = new ClockTracker();
        assertNothingTimed("a task over no sstable", () -> {
            try (LifecycleTransaction txn = empty.getTracker().tryModify(Collections.emptyList(), OperationType.COMPACTION))
            {
                assertThat(txn).as("a transaction over no sstable").isNotNull();
                new CompactionTask(empty, txn, 0).execute(emptyTracker);
            }
        });
        assertThat(emptyTracker.begun.get()).as("the clock when the task over no sstable reported its begin").isEqualTo(-1);

        ColumnFamilyStore paused = filledTable();
        ClockTracker pausedTracker = new ClockTracker();
        assertNothingTimed("a stopped task", () -> {
            LifecycleTransaction txn = paused.getTracker().tryModify(paused.getLiveSSTables(), OperationType.COMPACTION);
            assertThat(txn).as("the sstables could be marked as compacting").isNotNull();
            CompactionTask task = new CompactionTask(paused, txn, 0);
            paused.getCompactionStrategyManager().pause();
            try
            {
                assertThatThrownBy(() -> task.execute(pausedTracker)).isInstanceOf(CompactionInterruptedException.class);
            }
            finally
            {
                paused.getCompactionStrategyManager().resume();
            }
        });
        assertThat(pausedTracker.begun.get()).as("the clock when the stopped task reported its begin").isNotEqualTo(-1);

        ColumnFamilyStore failed = filledTable();
        assertNothingTimed("a task whose history write fails", () -> {
            HistoryWriteFault.ARMED.set(true);
            try
            {
                Throwable thrown = catchThrowable(() -> runTask(failed, ActiveCompactionsTracker.NOOP));
                assertThat(causes(thrown)).as("the failure and its causes").hasAtLeastOneElementOfType(InjectedHistoryWriteFailure.class);
            }
            finally
            {
                HistoryWriteFault.ARMED.set(false);
            }
        });

        ColumnFamilyStore offline = filledTable();
        Set<SSTableReader> originals = offline.getLiveSSTables();
        assertNothingTimed("a task that runs offline", () -> {
            Set<SSTableReader> written = new HashSet<>();
            try (LifecycleTransaction txn = LifecycleTransaction.offline(OperationType.COMPACTION, originals))
            {
                new CompactionTask(offline, txn, 0).execute(ActiveCompactionsTracker.NOOP);
                written.addAll(txn.tracker.getView().liveSSTables());
                assertThat(written).as("live sstables of the offline transaction").hasSize(1).doesNotContainAnyElementsOf(originals);
            }
            finally
            {
                // The node did not see the offline compaction, so the test takes the replaced sstables out itself.
                // The commit of the transaction released their references. The new sstable belongs to no table
                // store of the node, so the test releases the reference that the transaction left on it.
                offline.getTracker().removeUnsafe(originals);
                for (SSTableReader reader : written)
                {
                    if (!originals.contains(reader))
                        reader.selfRef().release();
                }
            }
        });
    }

    // How the test runs each kind of work and checks it.

    @FunctionalInterface
    private interface Work
    {
        void run() throws Throwable;
    }

    @FunctionalInterface
    private interface Condition
    {
        boolean holds() throws Throwable;
    }

    private static void assertKindIsTimed(String kind, ColumnFamilyStore store, Work work) throws Throwable
    {
        String keyspace = store.getKeyspaceName();
        long rows = historyRows(store);
        long tableCount = timerCount(tableRegistryName(keyspace, store.name, TIMER));
        long count = nodeCount();
        try
        {
            work.run();
        }
        catch (Throwable t)
        {
            throw new AssertionError(String.format("%s on %s failed", kind, store.name), t);
        }
        waitForNoCompaction();
        long newRows = historyRows(store) - rows;
        assertThat(newRows).as("rows %s added to the compaction history of %s", kind, store.name).isPositive();
        assertThat(timerCount(tableRegistryName(keyspace, store.name, TIMER)) - tableCount).as("rise of the count of %s after %s", store.name, kind).isEqualTo(newRows);
        assertThat(nodeCount() - count).as("rise of the count of the node after %s on %s", kind, store.name).isEqualTo(newRows);
    }

    private static void assertNothingTimed(String kind, Work work) throws Throwable
    {
        waitForNoCompaction();
        Map<String, Long> before = featureReadings();
        work.run();
        waitForNoCompaction();
        Map<String, Long> after = featureReadings();
        for (Map.Entry<String, Long> reading : after.entrySet())
            assertThat(reading.getValue()).as("%s after %s", reading.getKey(), kind).isEqualTo(before.getOrDefault(reading.getKey(), 0L));
        assertThat(after.keySet()).as("metrics after %s", kind).containsAll(before.keySet());
    }

    /** Runs work that ends on the compaction threads and checks that it reported its finish there. */
    private static void assertWorkFinished(Work work) throws Throwable
    {
        long finished = CompactionManager.instance.getMetrics().totalCompactionsCompleted.getCount();
        work.run();
        waitForNoCompaction();
        assertThat(CompactionManager.instance.getMetrics().totalCompactionsCompleted.getCount()).as("work that finished on the compaction threads").isGreaterThan(finished);
    }

    private static void runBackgroundUntil(ColumnFamilyStore store, Condition done) throws Throwable
    {
        long deadline = System.nanoTime() + BOUND_NANOS;
        store.enableAutoCompaction();
        try
        {
            while (!done.holds())
            {
                assertThat(System.nanoTime()).as("background compaction of %s did its work within two minutes", store.name).isLessThan(deadline);
                FBUtilities.waitOnFutures(CompactionManager.instance.submitBackground(store));
                Thread.sleep(50);
            }
        }
        finally
        {
            store.disableAutoCompaction();
        }
    }

    private String strategyTable(String strategy, String options)
    {
        String table = createTable(String.format("CREATE TABLE %%s (k int PRIMARY KEY, v int) WITH gc_grace_seconds = 0 AND compaction = {'class': '%s'%s}", strategy, options));
        getColumnFamilyStore(KEYSPACE, table).disableAutoCompaction();
        return table;
    }

    /** A table of the default strategy, with background compaction off, that holds its rows in two sstables. */
    private ColumnFamilyStore filledTable() throws Throwable
    {
        return filledTable(2);
    }

    private ColumnFamilyStore filledTable(int sstables) throws Throwable
    {
        String table = createTable("CREATE TABLE %s (k int PRIMARY KEY, v int)");
        ColumnFamilyStore store = getColumnFamilyStore(KEYSPACE, table);
        store.disableAutoCompaction();
        writeSSTables(store, sstables);
        return store;
    }

    private void writeSSTables(ColumnFamilyStore store, int count) throws Throwable
    {
        for (int sstable = 0; sstable < count; sstable++)
        {
            for (int k = 1; k <= 4; k++)
                executeFormattedQuery(String.format("INSERT INTO %s.%s (k, v) VALUES (?, ?)", store.getKeyspaceName(), store.name), k, k + sstable);
            Util.flush(store);
        }
    }

    private long rows(ColumnFamilyStore store) throws Throwable
    {
        return executeFormattedQuery(String.format("SELECT k FROM %s.%s", store.getKeyspaceName(), store.name)).size();
    }

    private static long historyRows(ColumnFamilyStore store)
    {
        long rows = 0;
        for (UntypedResultSet.Row row : QueryProcessor.executeInternal("SELECT keyspace_name, columnfamily_name FROM system.compaction_history"))
        {
            if (store.getKeyspaceName().equals(row.getString("keyspace_name")) && store.name.equals(row.getString("columnfamily_name")))
                rows++;
        }
        return rows;
    }

    private static boolean holdsOlderVersion(ColumnFamilyStore store)
    {
        return store.getLiveSSTables().stream().anyMatch(sstable -> !sstable.descriptor.version.isLatestVersion());
    }

    /** A range from the lowest token to the token of the highest key the tests write, so it covers every row. */
    private static Range<Token> wholeRing(ColumnFamilyStore store)
    {
        return new Range<>(store.getPartitioner().getMinimumToken(), store.decorateKey(ByteBufferUtil.bytes(Integer.MAX_VALUE)).getToken());
    }

    private static String dataFiles(ColumnFamilyStore store)
    {
        return store.getLiveSSTables().stream()
                    .map(sstable -> sstable.descriptor.fileFor(Components.DATA).absolutePath())
                    .collect(Collectors.joining(","));
    }

    private static void validate(ColumnFamilyStore store) throws Exception
    {
        TimeUUID parent = nextTimeUUID();
        RepairJobDesc desc = new RepairJobDesc(parent, nextTimeUUID(), store.getKeyspaceName(), store.name, Collections.singletonList(wholeRing(store)));
        InetAddressAndPort initiator = InetAddressAndPort.getByName("127.0.0.2");
        ActiveRepairService.instance().registerParentRepairSession(parent, initiator, Lists.newArrayList(store), desc.ranges,
                                                                   false, ActiveRepairService.UNREPAIRED_SSTABLE, false, PreviewKind.NONE);
        Validator validator = new Validator(new ValidationState(Clock.Global.clock(), desc, initiator), 0, PreviewKind.NONE);
        ValidationManager.instance.submitValidation(store, validator).get(2, TimeUnit.MINUTES);
    }

    /** Anticompacts the sstables of a store over a repaired range that covers the lower half of its rows only. */
    private static void anticompact(ColumnFamilyStore store) throws Exception
    {
        TimeUUID session = nextTimeUUID();
        InetAddressAndPort local = FBUtilities.getBroadcastAddressAndPort();
        Range<Token> half = new Range<>(store.getPartitioner().getMinimumToken(), store.decorateKey(ByteBufferUtil.bytes(2)).getToken());
        RangesAtEndpoint ranges = RangesAtEndpoint.builder(local).add(new Replica(local, half, true)).build();
        Set<SSTableReader> sstables = new HashSet<>(store.getLiveSSTables());
        ActiveRepairService.instance().registerParentRepairSession(session, InetAddressAndPort.getByName("10.0.0.1"), Lists.newArrayList(store),
                                                                   ImmutableSet.of(half), true, FBUtilities.nowInSeconds(), true, PreviewKind.NONE);
        try (LifecycleTransaction txn = store.getTracker().tryModify(sstables, OperationType.ANTICOMPACTION);
             Refs<SSTableReader> refs = Refs.ref(sstables))
        {
            assertThat(txn).as("the sstables could be marked for anticompaction").isNotNull();
            CompactionManager.instance.performAnticompaction(store, ranges, refs, txn, session, () -> false);
        }
    }

    /** Makes one sstable of the store pending in a repair session that has finished. */
    private static void pendInAFinishedRepair(ColumnFamilyStore store, SSTableReader sstable) throws Exception
    {
        TimeUUID session = nextTimeUUID();
        InetAddressAndPort coordinator = InetAddressAndPort.getByName("10.0.0.1");
        ActiveRepairService.instance().registerParentRepairSession(session, coordinator, Lists.newArrayList(store), ImmutableSet.of(wholeRing(store)),
                                                                   true, System.currentTimeMillis(), true, PreviewKind.NONE);
        LocalSessionAccessor.prepareUnsafe(session, coordinator, ImmutableSet.of(coordinator, FBUtilities.getBroadcastAddressAndPort()));
        mutateRepaired(sstable, session, false);
        store.getCompactionStrategyManager().handleNotification(new SSTableRepairStatusChanged(Collections.singleton(sstable)), store.getTracker());
        LocalSessionAccessor.finalizeUnsafe(session);
        assertThat(sstable.isPendingRepair()).as("the sstable is pending repair").isTrue();
    }

    private static List<Throwable> causes(Throwable thrown)
    {
        List<Throwable> causes = Lists.newArrayList();
        for (Throwable cause = thrown; cause != null && !causes.contains(cause); cause = cause.getCause())
            causes.add(cause);
        return causes;
    }

    /** The failure the class injects into the write of a row of the compaction history. */
    public static class InjectedHistoryWriteFailure extends RuntimeException
    {
        public InjectedHistoryWriteFailure()
        {
            super("injected failure of the write of the compaction history");
        }
    }

    /**
     * Makes {@link SystemKeyspace#updateCompactionHistory} throw while armed. Unarmed, the method of Apache Cassandra
     * runs as it is, so every other case and test of the class sees the node as it ships.
     */
    public static class HistoryWriteFault
    {
        public static final AtomicBoolean ARMED = new AtomicBoolean();

        static void install()
        {
            ByteBuddyAgent.install();
            // Read the class as the JVM holds it, so a method that a coverage agent added stays in the new version.
            ClassFileLocator loaded = ClassFileLocator.ForInstrumentation.fromInstalledAgent(SystemKeyspace.class.getClassLoader());
            new ByteBuddy().redefine(SystemKeyspace.class, loaded)
                           .visit(Advice.to(HistoryWriteFault.class).on(named("updateCompactionHistory")))
                           .make()
                           .load(SystemKeyspace.class.getClassLoader(), ClassReloadingStrategy.fromInstalledAgent());
        }

        @Advice.OnMethodEnter
        public static void enter()
        {
            if (ARMED.get())
                throw new InjectedHistoryWriteFailure();
        }
    }
}

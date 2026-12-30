<!--
Copyright 2026 AxonOps Limited
SPDX-License-Identifier: Apache-2.0

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
-->

# Design: #237 Let operators see a node's garbage collection pauses from CQL

| Field | Value |
|---|---|
| Title | Let operators see a node's garbage collection pauses from CQL |
| Document type | Specification and description at item level (ISO/IEC/IEEE 15289) |
| Status | Draft |
| Version | 1 |
| Author | Designer: chronitondb-agent |
| Approver | The maintainer who merges the pull request |
| References | Issue #237. Line `chronitondb-sandbox`. Apache base commit `76550e931481e965ae3283d8cf4a59c320d74c55` (Apache Cassandra `cassandra-5.0`). No feature spec and no plan: the one-item path. Decision records [DEC-PAUSE-0001](decisions/DEC-PAUSE-0001-the-table-keeps-its-own-interval-fed-by-the-stock-garbage-collection-listener.md), [DEC-PAUSE-0002](decisions/DEC-PAUSE-0002-the-table-is-named-jvm-gc-pauses.md), [DEC-PAUSE-0003](decisions/DEC-PAUSE-0003-the-gc-pauses-table-stays-at-normal-risk.md) and [DEC-PAUSE-0004](decisions/DEC-PAUSE-0004-the-reference-page-names-the-cases-the-table-cannot-count.md). The coverage file [ac-coverage.md](ac-coverage.md) and the page skeleton [page-jvm-gc-pauses.md](page-jvm-gc-pauses.md). |
| Areas | observability |
| Risk | Normal: kept by decision record [DEC-PAUSE-0003](decisions/DEC-PAUSE-0003-the-gc-pauses-table-stays-at-normal-risk.md), as a departure from the class table for this table only. The worst Bug Categories are Correctness, a wrong value in the table, and Availability, a node that does not start because of the table or of the hook. The class table of [classification.md](../../process/classification.md#risk) rates both Critical. Problems 1 to 3 of [Where problems could occur](#where-problems-could-occur) name them with their tests. The floor of [classification.md](../../process/classification.md#the-floor), which keeps a change to a public interface at Normal risk at least, applies, because the feature adds a virtual table. No area of the Critical floor is touched: the change reads no data file and takes no part in flush, compaction, streaming, repair or consensus. The issue carries `risk:normal`. |
| Size | Normal: two classes of the project, a hook line in each of two files of Apache Cassandra and a refactor of one of them that keeps its behaviour, one benchmark, names that are kept for the line once shipped, a state that two threads share, and tests at four levels with three merged tests of the project whose expected list gains one line. |
| Reach | One area: virtual tables, for observability. Fork code in the package `org.chronitondb.virtual`, with one hook in `org.apache.cassandra.db.virtual` and one in `org.apache.cassandra.service`. |
| Touches | public interface (virtual tables), new input or privilege (the key a client supplies in a read of the table, and a table that a grant can name), shared state (the interval that the garbage collection listener and the reads of the table share), new feature or switch |
| Exceptions | PRINCIPLE-003, PRINCIPLE-051, PRINCIPLE-089 |

Revision history, one row for each version:

| Version | Date | Change | Decision record |
|---|---|---|---|
| 1 | 2026-12-29 | First version | DEC-PAUSE-0001, DEC-PAUSE-0002, DEC-PAUSE-0003, DEC-PAUSE-0004 |

Full history in git: [commits of this file](https://github.com/chronitonlabs/chronitondb/commits/chronitondb-sandbox/docs/design/PAUSE-gc-pauses-view/design-record.md)

Location: `docs/design/PAUSE-gc-pauses-view/`, the directory of the fork feature with the key `PAUSE`, which this record proposes and the merge of its pull request reserves ([feature keys](../../process/additive.md#feature-keys-and-requirement-ids)), with the coverage file `ac-coverage.md` next to it. Every section is filled, or says "does not apply, because" with the reason.

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

A rule of the project is cited by its id from [principles.md](../../process/principles.md), as a link to its entry. This document cites nothing that a reader of the repository cannot open.

The Risk, Size and Reach rows are the item's class, as [classification.md](../../process/classification.md) defines it, and match the issue's `risk:normal`, `size:normal` and `reach:one-area` labels. The issue also carries `kind:additive`, so the item is a fork feature that fits one item. It has no feature spec and no plan. Its requirements carry the ids `REQ-PAUSE-nnn`, and [section 3](#3-apache-cassandra-behaviour-preservation) states the feature class.

The Exceptions row names three principles this record departs from. [Section 2](#2-decisions-implemented) states each exception: what this record does in place of the principle, and the reason. The maintainers decide the exception by merging this record.

In this record "the table" is `system_views.jvm_gc_pauses`, "the listener" is the garbage collection listener of Apache Cassandra, `GCInspector`, "the interval" is the interval the table keeps, "problem n" is item n of [Where problems could occur](#where-problems-could-occur), and "the reference page" is `docs/reference/virtual-tables/jvm-gc-pauses.md` of [section 13](#13-documentation). Every claim about the code of the line was read in ChronitonDB chronitondb-sandbox at `f32d07feeee9`.

## Contents

- [1. Problem, acceptance criteria and requirements](#1-problem-acceptance-criteria-and-requirements)
  - [Requirements](#requirements)
- [2. Decisions implemented](#2-decisions-implemented)
- [3. Apache Cassandra behaviour preservation](#3-apache-cassandra-behaviour-preservation)
  - [Apache Cassandra hook points](#apache-cassandra-hook-points)
- [4. Prior art reviewed](#4-prior-art-reviewed)
- [5. Idiom and consistency](#5-idiom-and-consistency)
- [6. Quality requirements](#6-quality-requirements)
- [7. Performance](#7-performance)
  - [Hot path statement](#hot-path-statement)
  - [Expected cost](#expected-cost)
  - [Isolation levers](#isolation-levers)
  - [Benchmarks that prove it](#benchmarks-that-prove-it)
  - [Regression gate](#regression-gate)
  - [Apache Cassandra guard](#apache-cassandra-guard)
  - [What was not measured](#what-was-not-measured)
- [8. Observability](#8-observability)
- [9. Compatibility](#9-compatibility)
- [10. Threat model and security](#10-threat-model-and-security)
- [11. Dependencies](#11-dependencies)
- [12. Compliance impact](#12-compliance-impact)
- [13. Documentation](#13-documentation)
- [14. Testing](#14-testing)
  - [Tests for this change](#tests-for-this-change)
  - [Existing suites at risk](#existing-suites-at-risk)
  - [Apache Cassandra suites run unchanged](#apache-cassandra-suites-run-unchanged)
  - [Tracing test](#tracing-test)
  - [Formats and configurations](#formats-and-configurations)
- [15. Not covered and follow-ups](#15-not-covered-and-follow-ups)
- [New terms](#new-terms)
- [Where problems could occur](#where-problems-could-occur)
  - [Test plan](#test-plan)
- [Planned file list](#planned-file-list)
  - [Shared with open items](#shared-with-open-items)
  - [Waivers](#waivers)
- [Requirement quality checklist (ISO/IEC/IEEE 29148)](#requirement-quality-checklist-isoiecieee-29148)

## 1. Problem, acceptance criteria and requirements

An operator cannot see from CQL how long a node has paused for garbage collection. Today the operator runs `nodetool gcstats` on each node, which needs JMX access, or reads the JVM metrics of each node. An operator who checks nodes with `cqlsh` or a driver, and has no JMX access, cannot see whether a node pauses often or for long.

The acceptance criteria of the issue:

1. An operator sees from CQL the garbage collection pauses of a node since it was last asked.
2. The operator sees their count.
3. The operator sees their total time.
4. The operator sees their longest time.

The maintainers decided on 2026-12-29 how they are met ([section 2](#2-decisions-implemented)). The node gains the read only virtual table `system_views.jvm_gc_pauses`. It has one row, keyed `local`. The row shows the pauses of one interval: how long the interval lasted, how many pauses it held, their total time and the longest of them. A read that builds the row ends the interval it shows and starts the next one. The table counts the same pauses, with the same durations, as `nodetool gcstats`, and keeps an interval of its own, so a read of the table and a run of `nodetool gcstats` do not end each other's interval. The table has no switch.

```
cqlsh> SELECT * FROM system_views.jvm_gc_pauses;

 key   | interval_millis | max_pause_millis | pause_count | total_pause_millis
-------+-----------------+------------------+-------------+--------------------
 local |           60012 |               41 |           7 |                118
```

**How the listener counts a pause.** `GCInspector.handleNotification`, `src/java/org/apache/cassandra/service/GCInspector.java:229`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, receives one notification of the JVM for each collection. It takes the duration of the collection in milliseconds from the notification at line 240. For a collector that it treats as partly concurrent, it takes in place of that the growth of the collector's `getCollectionTime` since the last notification, at lines 248 to 254. It then adds the duration to its one state by a compare and set loop at lines 276 to 281, and that state is what `nodetool gcstats` shows ([section 4](#4-prior-art-reviewed)). The total it remembers for each collector, `GCInspector.GCState.lastGcTotalDuration` at line 115, starts at 0, so the first notification of each partly concurrent collector after the listener is registered gives as its duration that collector's whole collection time since the JVM started. That notification comes at that collector's first collection after the start, which can be in any interval: `G1 Old Generation` may first collect long after the start. The table takes that duration as the listener does, and the reference page says so (DEC-PAUSE-0004, REQ-PAUSE-033).

**The refactor.** The interval keeps the listener's own state class and is changed by the listener's own loop, so no logic of the listener is copied ([PRINCIPLE-010](../../process/principles.md#principle-010)). A refactor of `GCInspector.java` that keeps its behaviour makes both usable from the project's package:

1. `GCInspector.State`, at line 83, becomes public, and so do its constructor with no argument and its fields `maxRealTimeElapsed`, `totalRealTimeElapsed`, `count` and `startNanos`. Its other fields, its other constructor and its code stay as they are.
2. The compare and set loop of `handleNotification` at lines 276 to 281 moves, unchanged, into a new public static method `GCInspector.addToState(AtomicReference<State> state, double extraElapsed, double extraBytes)`, and `handleNotification` calls `addToState(state, duration, bytes)` in its place. So the listener's state gets the same values by the same loop.
3. The swap of `GCInspector.getTotalSinceLastCheck` at line 301 moves into a new public static method `GCInspector.swapState(AtomicReference<State> state, State next)`, which returns `state.getAndSet(next)`, and `getTotalSinceLastCheck` returns `swapState(state, new State())`. So the reset of `nodetool gcstats` is the same swap.

**The hook.** One line is added to `GCInspector.handleNotification`, as the last statement of its branch for a notification of a collection, after the call of `LifecycleTransaction.rescheduleFailedDeletions` at line 295: `GcPauseInterval.instance.add(duration);`, with its import. It passes to the table's interval the same value of `duration` that the call of `addToState` added to the listener's state. Nothing else in the listener changes: its state, its reset, its MBean, its log lines, its status log and its rescheduled deletions stay as they are and run before the hook, so nothing of the listener follows the hook and a throw of the hook skips nothing of Apache Cassandra's. If a statement of the listener before the hook throws, the handling of that collection stops there as in Apache Cassandra, and the hook does not run for it. On a node the table, and with it `GcPauseInterval`, is built at line 291 of `CassandraDaemon.setup`, before the listener is registered at line 331, so the hook is never the first use of the class there.

**The interval.** The class `GcPauseInterval` in the package `org.chronitondb.virtual` keeps the interval. It holds one `AtomicReference<GCInspector.State>`, which starts with `new GCInspector.State()`. Its field `instance` holds the one interval of the node. Its constructor is public, as the constructor for tests of `JvmGarbageCollectorsTable` is at line 60 of its file, so that a test or the benchmark in another package can build an interval of its own. No code of the server calls it but the field.

1. `add(long durationMillis)` calls `GCInspector.addToState(reference, durationMillis, 0)`, the listener's loop on the interval's own state. It reads no clock, takes no lock, logs nothing and calls nothing else. The bytes reclaimed and the sum of squares that the state also keeps are not shown.
2. `take()` builds one `new GCInspector.State()`, which reads the clock once, by `Clock.Global.nanoTime`, as the listener's reset does, swaps it in by `GCInspector.swapState`, and returns the old state with the start of the new one as its end. So the interval a read ends and the next one meet at the same instant, and each duration added lands in exactly one interval: an `add` whose compare and set lost to a `take` repeats on the new state, as the listener's loop does.
3. The row shows the state's `count`, `totalRealTimeElapsed` and `maxRealTimeElapsed` as `long` values, and `interval_millis` as the nanoseconds from the old state's `startNanos` to the new one's, in whole milliseconds rounded down. The state holds `double` values, which are exact for whole numbers below 2 to the power 53, and the durations added are whole milliseconds.
4. The first interval starts when the class is first used on the node, which is when the node builds the table, at line 291 of `CassandraDaemon.setup`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:229`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`. The node registers the listener later, at line 331, and the listener's own state starts there, when `GCInspector.register` builds the listener. So the first row after a start leaves out the collections the node made between those two steps, while its `interval_millis` includes that time. The table shows what the listener reports, and the reference page says so (DEC-PAUSE-0004, REQ-PAUSE-032).

**The table.** The class `JvmGcPausesTable` in the package `org.chronitondb.virtual` extends `AbstractVirtualTable`, as the other tables of the line do, for example `JvmGarbageCollectorsTable`, `src/java/org/chronitondb/virtual/JvmGarbageCollectorsTable.java:41`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`. It is added to `system_views` by one line in the constructor of `SystemViewsKeyspace`, after the line of the data directories table: `SystemViewsKeyspace.SystemViewsKeyspace`, `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java:33`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, that line at 63. It declares the constant `TABLE_NAME`, which holds `jvm_gc_pauses`, as `JvmGarbageCollectorsTable.TABLE_NAME` does at line 43 of its file. Its constructor takes the keyspace and passes `GcPauseInterval.instance` to a second constructor, which a test may call with an interval of its own. It is public, as the same constructor of the garbage collectors table is at line 60 of its file, because the tests that use it lie in other packages. No code of the server calls it.

**A read takes the interval only when it reaches the row.** Apache Cassandra asks a virtual table for its data at every read, also at a read that cannot return the row. A range read calls `data()` with no regard to its range: `AbstractVirtualTable.select`, `src/java/org/apache/cassandra/db/virtual/AbstractVirtualTable.java:91`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, at line 93. A read by key calls `data(DecoratedKey)` at line 80 of the same file, in the method of the same name at line 78. Both methods are final. So a table that took the interval in `data()` would end it at the second page of a paged read, which returns nothing, and lose the pauses of the first page's interval. The table so takes the interval at the last step a read makes before it has the row. Its method `data()` takes nothing. It returns a data set of the class's own that extends `AbstractVirtualTable.AbstractDataSet`, at line 160 of the same file, with a map that holds one partition of the class's own under the key `local`. So the data set's methods are Apache Cassandra's own, and none of them takes the interval:

1. `isEmpty` answers false, since the map holds one partition.
2. `getPartition(key)` returns the partition for the key `local`, and `null` for any other key, which `select` at line 82 answers with no row.
3. `getPartitions(range)` returns the partition where the range of the read holds the key `local`, and no partition otherwise.
4. The partition's `toRowIterator(metadata, clusteringIndexFilter, columnFilter, now)` asks `ClusteringIndexFilter.selects`, `src/java/org/apache/cassandra/db/filter/ClusteringIndexFilter.java:113`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, for the one row's clustering, `Clustering.EMPTY`, since the table has no clustering column. Where it is not selected, the partition returns an iterator with no row and takes nothing. Where it is selected, the partition calls `take()`, builds the row in a `SimpleDataSet` and returns that row's iterator. `select` calls `toRowIterator` once for each partition of a read, at line 86 for a read by key and line 108 for a range read.

A paged read by key reads the key `local` again for its next page, with a clustering filter that starts after the last row returned: `SinglePartitionPager.nextPageReadQuery`, `src/java/org/apache/cassandra/service/pager/SinglePartitionPager.java:86`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, builds it from that row at lines 88 to 93. Such a filter does not select the one row, so that read takes nothing. A paged range read whose last page ended inside the partition `local` reads that key again for its next page, from the key returned, with a clustering filter built for paging from the last row returned: `PartitionRangeQueryPager.nextPageReadQuery`, `src/java/org/apache/cassandra/service/pager/PartitionRangeQueryPager.java:77`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, at lines 95 to 101. The range then holds `local`, so `getPartitions` returns the partition, and what keeps that read from ending the interval is the check of item 4: the filter for paging of a table with no clustering column, `ClusteringIndexNamesFilter.forPaging`, `src/java/org/apache/cassandra/db/filter/ClusteringIndexNamesFilter.java:84`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, selects no row after the one returned. REQ-PAUSE-012 states the result and a test proves it at a page size of 1, both by key and by range.

One kind of read still takes the interval and returns no row: a read whose filter on a regular column leaves the row out, such as `WHERE pause_count > 10`. A virtual table adds `ALLOW FILTERING` to such a read by itself: `VirtualTable.allowFilteringImplicitly`, `src/java/org/apache/cassandra/db/virtual/VirtualTable.java:86`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`. The filter is applied to what the table returns, after the row is built: `SinglePartitionReadCommand.VirtualTableSinglePartitionReadCommand.executeLocally`, `src/java/org/apache/cassandra/db/SinglePartitionReadCommand.java:1413`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, at lines 1416 and 1417, and the range read at lines 556 and 557 of `PartitionRangeReadCommand.java`. The table cannot see that filter, so such a read ends the interval and its pauses are shown to no reader. The maintainers accepted this case (DEC-PAUSE-0004), and the reference page states it (REQ-PAUSE-022).

The base of the line, Apache Cassandra cassandra-5.0 at `76550e931481`, and Apache Cassandra cassandra-5.0 at `22adc0f21c31` hold `GCInspector.java`, `AbstractVirtualTable.java`, `SimpleDataSet.java`, `VirtualTable.java`, `SinglePartitionReadCommand.java`, `PartitionRangeReadCommand.java`, `SinglePartitionPager.java`, `PartitionRangeQueryPager.java`, `ClusteringIndexFilter.java` and `ClusteringIndexNamesFilter.java` with no line changed from our line.

### Requirements

REQ-PAUSE-001 (ubiquitous): The node MUST hold the virtual table `system_views.jvm_gc_pauses` from its startup. Source: acceptance criterion 1, DEC-PAUSE-0001 and DEC-PAUSE-0002.

REQ-PAUSE-002 (ubiquitous): The table MUST have the partition key `key` of type `text`, the regular columns `interval_millis`, `pause_count`, `total_pause_millis` and `max_pause_millis`, each of type `bigint`, and no other column. Source: DEC-PAUSE-0002.

REQ-PAUSE-003 (event driven): When a statement with no condition on a regular column reads all rows of the table or the key `local`, the node MUST return exactly one row, whose `key` is the text `local`. Source: DEC-PAUSE-0002.

REQ-PAUSE-004 (event driven): When a read builds the row, the `pause_count` column MUST hold the number of durations added to the interval that the read ends. Source: acceptance criterion 2.

REQ-PAUSE-005 (event driven): When a read builds the row, the `total_pause_millis` column MUST hold the sum of the durations added to the interval that the read ends. Source: acceptance criterion 3.

REQ-PAUSE-006 (event driven): When a read builds the row, the `max_pause_millis` column MUST hold the largest duration added to the interval that the read ends, or 0 where no duration was added. Source: acceptance criterion 4.

REQ-PAUSE-007 (event driven): When a read builds the row, the `interval_millis` column MUST hold the time from the start of the interval that the read ends to the instant at which the read ends it, in whole milliseconds rounded down. Source: acceptance criterion 1.

REQ-PAUSE-008 (event driven): When a read builds the row, the table MUST start the next interval at the instant at which it ends the interval the row shows. Source: acceptance criterion 1 and DEC-PAUSE-0001.

REQ-PAUSE-009 (event driven): When the listener adds a duration to the state that `nodetool gcstats` reads, the listener MUST add the same duration to the interval. Source: DEC-PAUSE-0001.

REQ-PAUSE-010 (ubiquitous): The class `GcPauseInterval` MUST count each duration added to it in exactly one interval, either one that a read ends or the one still open. Source: acceptance criteria 1 to 4 and DEC-PAUSE-0001.

REQ-PAUSE-011 (unwanted behaviour): If a read names a key other than `local`, then the node MUST return no row for that key. Source: DEC-PAUSE-0002.

REQ-PAUSE-012 (unwanted behaviour): If the key, the range or the clustering filter of a read leaves the row out, then the table MUST NOT end the interval. Source: acceptance criterion 1 and problem 4.

REQ-PAUSE-013 (ubiquitous): The table MUST NOT read or end the state that `nodetool gcstats` reads. Source: DEC-PAUSE-0001.

REQ-PAUSE-014 (ubiquitous): The node MUST answer a read of the table from the interval of its own listener. Source: acceptance criterion 1, which asks for the pauses of the node that is read.

REQ-PAUSE-015 (ubiquitous): The table and the interval MUST NOT start a thread or schedule a task. Source: [PRINCIPLE-051](../../process/principles.md#principle-051), as section 7 says.

REQ-PAUSE-016 (ubiquitous): The node MUST apply to a statement on the table the permission check that Apache Cassandra applies to a table of `system_views`, with no check of the table's own. Source: [PRINCIPLE-045](../../process/principles.md#principle-045).

REQ-PAUSE-017 (event driven): When a statement writes to the table or truncates it, the node MUST refuse it, with the error that Apache Cassandra gives that statement on a read only virtual table. Source: DEC-PAUSE-0002, which names a read only table.

REQ-PAUSE-018 (ubiquitous): The node MUST still hold every table that `system_views` held before the change. Source: [PRINCIPLE-001](../../process/principles.md#principle-001) and [PRINCIPLE-002](../../process/principles.md#principle-002).

REQ-PAUSE-019 (event driven): When a role that may read it reads a table that `system_views` held before the change, on a node that went through the startup of the server, the node MUST answer the read with no error. Source: [PRINCIPLE-001](../../process/principles.md#principle-001) and [PRINCIPLE-002](../../process/principles.md#principle-002).

REQ-PAUSE-020 (ubiquitous): The reference page `docs/reference/virtual-tables/jvm-gc-pauses.md` MUST name the table and each of its columns, each column with its type and its meaning. Source: [PRINCIPLE-077](../../process/principles.md#principle-077).

REQ-PAUSE-021 (ubiquitous): The reference page MUST say that every reader of the table shares its one interval. Source: problem 5.

REQ-PAUSE-022 (ubiquitous): The reference page MUST say that a read whose filter on a column leaves the row out still ends the interval. Source: problem 5 and DEC-PAUSE-0004.

REQ-PAUSE-023 (ubiquitous): The reference page MUST say that the table counts the collections that `nodetool gcstats` counts, with the same durations. Source: DEC-PAUSE-0001 and problem 6.

REQ-PAUSE-024 (ubiquitous): The reference page MUST say that a node without the table refuses a read of it with `table jvm_gc_pauses does not exist`. Source: problem 8, which the exception of section 2 brings about by holding the table back from no node.

REQ-PAUSE-025 (ubiquitous): The reference page MUST name the step for moving back to a release without the table. Source: [PRINCIPLE-003](../../process/principles.md#principle-003), in its rule that moving back needs documented steps, which the exception of section 2 leaves in force.

REQ-PAUSE-026 (ubiquitous): The file `NEWS-chronitondb.txt` MUST name the step for moving back to a release without the table. Source: [PRINCIPLE-003](../../process/principles.md#principle-003), in the same rule.

REQ-PAUSE-027 (ubiquitous): The code of the classes `GcPauseInterval` and `JvmGcPausesTable` MUST NOT call a class or method of the fixed list of section 14 that reads a setting or a system property or registers a JMX MBean. Source: DEC-PAUSE-0003, which keeps the table at Normal risk as a read only view with no setting, and [PRINCIPLE-002](../../process/principles.md#principle-002).

REQ-PAUSE-028 (ubiquitous): The delta entry `docs/delta/gc-pauses-view.md` MUST name the files `GCInspector.java` and `SystemViewsKeyspace.java`, the classes `GcPauseInterval` and `JvmGcPausesTable`, the members `GCInspector.State`, `GCInspector.addToState` and `GCInspector.swapState` that the refactor makes public or adds, and the tables `system_virtual_schema.tables` and `system_virtual_schema.columns`. Source: [PRINCIPLE-011](../../process/principles.md#principle-011).

REQ-PAUSE-029 (event driven): When the listener handles a notification of a collection, the listener MUST add to the state that `nodetool gcstats` reads what the listener of Apache Cassandra adds for the same notification. Source: [PRINCIPLE-002](../../process/principles.md#principle-002), for the refactor of `GCInspector.java`.

REQ-PAUSE-030 (event driven): When the listener handles a notification of a collection, the listener MUST write the log line that the listener of Apache Cassandra writes for the same notification, at the same level. Source: [PRINCIPLE-002](../../process/principles.md#principle-002) and problem 2, for the hook and the refactor of `GCInspector.java`.

REQ-PAUSE-031 (ubiquitous): The reference page MUST say that the table shows 0 pauses for every interval on a node that logged `Unable to start GCInspector (currently only supported on the Sun JVM)` at its start. Source: DEC-PAUSE-0004.

REQ-PAUSE-032 (ubiquitous): The reference page MUST say that the first interval after a node starts leaves out the collections the node made before it registered its garbage collection listener. Source: DEC-PAUSE-0004.

REQ-PAUSE-033 (ubiquitous): The reference page MUST say that after a node starts, the first collection of each collector that the listener treats as partly concurrent can show as one pause that collector's whole collection time since the JVM started, in whichever interval that collection falls. Source: DEC-PAUSE-0004.

REQ-PAUSE-034 (ubiquitous): The reference page MUST say that a restart of the node discards the interval that was open and starts a new one. Source: DEC-PAUSE-0004.

REQ-PAUSE-035 (ubiquitous): The reference page MUST say that a later page of a statement fetched over more than one page does not end the interval. Source: problem 4.

REQ-PAUSE-036 (ubiquitous): The reference page MUST say that an interval ended by a read whose answer does not reach the client is gone. Source: problem 5.

REQ-PAUSE-037 (event driven): When the listener handles a notification of a collection for which the listener of Apache Cassandra triggers the status log, the listener MUST trigger the status log. Source: [PRINCIPLE-002](../../process/principles.md#principle-002) and problem 2, for the hook and the refactor of `GCInspector.java`.

REQ-PAUSE-038 (event driven): When the listener handles a notification of a collection for which the listener of Apache Cassandra reschedules the failed deletions, the listener MUST reschedule the failed deletions. Source: [PRINCIPLE-002](../../process/principles.md#principle-002) and problem 2, for the hook and the refactor of `GCInspector.java`.

A node that went through the startup of the server is named in REQ-PAUSE-019, which on an in-JVM node is the harness's `Instance.startup` that section 14 names and which runs `DatabaseDescriptor.daemonInitialization`, because two tables of Apache Cassandra in `system_views`, `cidr_filtering_metrics_counts` and `cidr_filtering_metrics_latencies`, answer only where the node set up its CIDR authorizer, as the [design record of the JVM runtime table](../JVMRT-jvm-runtime-view/design-record.md#requirements) shows in the code. [Section 14](#14-testing) says which test reads which table.

## 2. Decisions implemented

The maintainers answered the two visible choices of the change and the question of its risk on 2026-12-29, and three cases the first answers left open on 2026-12-30. Each answer is a decision record of this feature.

1. [DEC-PAUSE-0001](decisions/DEC-PAUSE-0001-the-table-keeps-its-own-interval-fed-by-the-stock-garbage-collection-listener.md), 2026-12-29: the table keeps an interval of its own, fed by one added line in the listener, and counts what `nodetool gcstats` counts. Sharing the interval of `nodetool gcstats`, and an interval without the concurrent cycles of ZGC and Shenandoah, were the other options.
2. [DEC-PAUSE-0002](decisions/DEC-PAUSE-0002-the-table-is-named-jvm-gc-pauses.md), 2026-12-29: the table is `system_views.jvm_gc_pauses`, with the columns `key`, `interval_millis`, `pause_count`, `total_pause_millis` and `max_pause_millis`. `gc_stats` was the other name.
3. [DEC-PAUSE-0003](decisions/DEC-PAUSE-0003-the-gc-pauses-table-stays-at-normal-risk.md), 2026-12-29: the work stays at Normal risk, with the faults that the class table rates Critical named in the Risk row and in problems 1 to 3, each with its test. Critical risk was the other option.
4. [DEC-PAUSE-0004](decisions/DEC-PAUSE-0004-the-reference-page-names-the-cases-the-table-cannot-count.md), 2026-12-30: a read whose filter on a regular column leaves the row out still ends the interval, a node whose listener did not start shows 0 pauses, and the first row after a start shows what the listener reports. The reference page names each case. A table that learns of the filter, empty counts and a first interval that starts at the listener were the other options.

One record of the whole project binds the change: [DEC-GOV-0001](../../decisions/DEC-GOV-0001-what-stays-as-apache-cassandra-has-it.md), on what stays as Apache Cassandra has it.

The exceptions the Exceptions row names:

1. **[PRINCIPLE-003](../../process/principles.md#principle-003) and the edge of [PRINCIPLE-089](../../process/principles.md#principle-089).** Both let only a feature that is held back until every node has it add a definition to a keyspace that Apache Cassandra defines in code, and `system_views` is such a keyspace. In their place the table is present on every node of a release that has it, from startup, with no switch and no hold back, for this table only. The reason: the table keeps a few numbers in the memory of its node, writes nothing to disk, and nodes share nothing of it. A hold back protects a node from state it cannot read, and the table gives no node such state. The memory pools, garbage collectors, JVM runtime and data directories tables of the line took the same exception for the same reason, each for its own table only ([DEC-JVMEM-0001](../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0001-jvm-memory-pools-view-has-no-switch.md), [DEC-JVMRT-0003](../JVMRT-jvm-runtime-view/decisions/DEC-JVMRT-0003-the-jvm-runtime-table-has-no-switch.md) and [DEC-DIRSP-0002](../DIRSP-directory-space-view/decisions/DEC-DIRSP-0002-the-data-directories-table-has-no-switch.md)).
2. **[PRINCIPLE-051](../../process/principles.md#principle-051), in four of its points.** The principle asks that an operator can set each bound of a feature that adds work to a shared path, that each bound is visible in a metric, that an operator can turn the work off, and that work which runs inside a pool of Apache Cassandra is shown by a benchmark against the other work of that pool. In their place the bounds of [Isolation levers](#isolation-levers) are fixed, no metric shows them, nothing turns the hook off, and the benchmark of section 7 measures one collection and one read, not a loaded pool. The reasons: the work is a fixed amount for each collection and for each read that grows with neither the data, the requests nor the time, the hook does one call of the listener's own loop beside the listener's own work for the same collection, and a setting would need the project's own configuration file, which no line has yet ([PRINCIPLE-026](../../process/principles.md#principle-026)). The data directories table took an exception to the same principle for its own table only.

## 3. Apache Cassandra behaviour preservation

This statement follows the form of [section 2.8 of the feature spec template](../../process/templates/feature-spec.md#28-feature-class-and-switches), because a fork feature that fits one item has no feature spec.

Feature class: purely additive, because the feature is reachable only through a virtual table that Apache Cassandra does not have, and the hook is the last statement of the listener's branch, so it changes nothing that the listener shows or does. The refactor of section 1 makes `GCInspector.State`, its constructor with no argument and four of its fields public and adds `GCInspector.addToState` and `GCInspector.swapState`. That widens what Java code can call and changes no behaviour, so it is no departure in this table, and the delta entry names it (REQ-PAUSE-028).

Not applicable: the feature has no switch, because nothing needs it turned off ([PRINCIPLE-016](../../process/principles.md#principle-016)). A read of the table does a fixed amount of work, the interval holds one state of six numbers, and nodes share nothing of it. The hook is work on a shared path, the listener, at every collection, and that load is the named risk of PRINCIPLE-016 that applies. It needs no switch, and the two risks this record names on that path, problems 2 and 3, need none either. The hook is one call of the listener's own compare and set loop beside the same loop the listener runs for the same collection, and it does no more as the data, the requests or the time grow. Problem 2 is held by the tests of REQ-PAUSE-029, REQ-PAUSE-030, REQ-PAUSE-037 and REQ-PAUSE-038, which run the real listener with the hook in place, and by the hook being the last statement of the branch. Problem 3 is held by the tests of its test plan. The cost of the hook is shown by the ratio of `hookAlone` to `listenerWithTheHook` of section 7, which never blocks a pull request ([PRINCIPLE-053](../../process/principles.md#principle-053)): a slowdown it shows goes to the maintainers with its numbers and its cause, and they accept it, have it fixed or put it behind a switch ([PRINCIPLE-052](../../process/principles.md#principle-052)). The one rule of these pages that asks for a way to turn off such work is [PRINCIPLE-051](../../process/principles.md#principle-051), and exception 2 of section 2 departs from that point of it for this hook, so no rule asks for a switch beyond it.

No departures from stock.

What an application sees from Apache Cassandra is unchanged. A statement on `system_views.jvm_gc_pauses` is one that Apache Cassandra refuses only because it does not have the table ([PRINCIPLE-005](../../process/principles.md#principle-005)). The surfaces of Apache Cassandra that list the tables a node holds show one more table of `system_views`: the tables `system_virtual_schema.tables` and `system_virtual_schema.columns`, `DESCRIBE`, and the schema metadata a driver reads from those tables. The edge of [PRINCIPLE-002](../../process/principles.md#principle-002) says that such a surface shows what the project adds and that this is no difference to record. The delta entry of the hook still names it, as the entries of the earlier tables do.

What operators see from Apache Cassandra is unchanged too. The hook adds to the table's interval the value the listener has already added to its own state, and touches neither that state nor anything else of the listener, all of which runs before it: `nodetool gcstats`, the MBean `org.apache.cassandra.service:type=GCInspector`, the listener's log lines at TRACE, INFO and WARN, the status log it triggers and the deletions it reschedules stay as they are (REQ-PAUSE-013, REQ-PAUSE-027, REQ-PAUSE-029, REQ-PAUSE-030, REQ-PAUSE-037, REQ-PAUSE-038). Section 1, The hook, says what happens if the hook throws.

Fork code and the logic of Apache Cassandra ([PRINCIPLE-010](../../process/principles.md#principle-010)). The interval shares the listener's logic and copies none of it. It keeps its numbers in the listener's state class, `GCInspector.State`, `src/java/org/apache/cassandra/service/GCInspector.java:83`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, changes them by the listener's own compare and set loop, which the refactor of section 1 moves into `GCInspector.addToState`, and ends an interval by the listener's own swap, which the refactor moves into `GCInspector.swapState`. Before the refactor that class, its constructors and its fields are package private, and its one public way in, `getTotalSinceLastCheck`, is the reset of `nodetool gcstats`, so the project's package could not use it. The interval takes the duration the listener computed, so the part of the logic that decides what a pause is and how long it lasted is not copied either. The table's data set extends Apache Cassandra's `AbstractVirtualTable.AbstractDataSet` and builds its row in a `SimpleDataSet`, so it keeps no lookup of keys or ranges of its own. The refactor imports no code of the project. The stock test of the listener, `GCInspectorTest`, does not call `handleNotification`, so the tests of REQ-PAUSE-029, REQ-PAUSE-030, REQ-PAUSE-037 and REQ-PAUSE-038 prove that the refactor and the hook leave what the listener adds to its state, what it logs and what it triggers as they were.

No code default of a class of Apache Cassandra changes. No setting is added. The feature is present from the first release of the line that holds it. It adds nothing nodes share, so the edge of [PRINCIPLE-018](../../process/principles.md#principle-018) does not turn it off on a line whose first release is already out. A feature with no switch counts as off when nothing uses it ([PRINCIPLE-020](../../process/principles.md#principle-020)). This one does one thing while nobody reads the table: the hook adds each duration to the interval, which holds one state of six numbers. The feature is built in this one item, so the item that adds the hooks delivers the table whole, with its tests and its documentation.

### Apache Cassandra hook points

There is no feature spec for a one-item feature, so the two hook points are listed here with their delta entry, `docs/delta/gc-pauses-view.md`, and its row in the index of `docs/delta/README.md`.

1. `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java`: one import of `org.chronitondb.virtual.JvmGcPausesTable`, and one line in the list of the constructor, `.add(new JvmGcPausesTable(VIRTUAL_VIEWS))`, after the line of the data directories table at line 63. A table is in `system_views` only when it is in that list, so the table needs this hook. Every table of Apache Cassandra stays in the list as it was. The delta entry states the import and the added line, and that the list of the tables of `system_views`, which `system_virtual_schema.tables` and `DESCRIBE` show, holds one more table.
2. `src/java/org/apache/cassandra/service/GCInspector.java`: one import of `org.chronitondb.virtual.GcPauseInterval`, and one line in `GCInspector.handleNotification`, `GcPauseInterval.instance.add(duration);`, as the last statement of the branch for a notification of a collection, after the call of `LifecycleTransaction.rescheduleFailedDeletions` at line 295. The listener is the one place where each duration is known, so the interval needs this hook (DEC-PAUSE-0001). The same file carries the refactor of section 1, which keeps its behaviour: `GCInspector.State`, its constructor with no argument and four of its fields become public, the loop moves into the public static method `GCInspector.addToState`, and the swap of the reset into the public static method `GCInspector.swapState`. The refactor itself imports no code of the project. The delta entry states the import, the added line, the refactor and that the listener's state, its reset and its output stay as they are.

## 4. Prior art reviewed

The three sources are kept apart. Our line is ChronitonDB chronitondb-sandbox at `f32d07feeee9`. Its base is Apache Cassandra cassandra-5.0 at `76550e931481`. Apache Cassandra now is cassandra-5.0 at `22adc0f21c31`, cassandra-6.0 at `031eb061bd74` and trunk at `afbf83d68d22`, the heads of those branches on 2026-12-29.

1. **How Apache Cassandra counts garbage collection pauses.**
   - Our line. `GCInspector.handleNotification`, `src/java/org/apache/cassandra/service/GCInspector.java:229`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, adds each collection to one immutable `GCInspector.State`, at line 83 of the same file, by a compare and set at line 279. The state holds the count, the total, the longest and the sum of squares of the durations in milliseconds, the bytes reclaimed and the time the state started. For a collector that `GCInspector.assumeGCIsPartiallyConcurrent`, `src/java/org/apache/cassandra/service/GCInspector.java:179`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, names as partly concurrent (`G1 Old Generation`, `ConcurrentMarkSweep` and every name it does not know, such as `ZGC Cycles` and `Shenandoah Cycles`), the duration is the growth of the collector's `getCollectionTime` since its last notification. `GCInspector.getTotalSinceLastCheck`, `src/java/org/apache/cassandra/service/GCInspector.java:299`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, swaps in a new state and returns the old one, and `GCInspector.getAndResetStats`, `src/java/org/apache/cassandra/service/GCInspector.java:304`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, returns its values as an array over JMX. Its one caller is `NodeProbe.getAndResetGCStats`, `src/java/org/apache/cassandra/tools/NodeProbe.java:791`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, which `GcStats.execute`, `src/java/org/apache/cassandra/tools/nodetool/GcStats.java:29`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, prints as `nodetool gcstats`, with the headers `Interval (ms)`, `Max GC Elapsed (ms)`, `Total GC Elapsed (ms)` and `Collections` at line 34. So each run of `nodetool gcstats` shows the collections since the run before it and starts a new interval. `GCInspector.register`, `src/java/org/apache/cassandra/service/GCInspector.java:161`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, builds the listener, registers it as an MBean and as the listener of each collector, and keeps no reference to it. `CassandraDaemon.setup`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:229`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, calls it at line 331, and where it throws logs `Unable to start GCInspector (currently only supported on the Sun JVM)` at WARN at line 336 and goes on. It is right for this problem in what it counts and wrong in the surface: it needs JMX access to each node, and its one interval is shared by every caller.
   - Apache base. `GCInspector.java`, `NodeProbe.java` and `GcStats.java` at Apache Cassandra cassandra-5.0 at `76550e931481` are the same files as on our line, line for line. `CassandraDaemon.java` is the same file too. The delta register lists no change to any of them.
   - Apache now. Apache Cassandra cassandra-5.0 at `22adc0f21c31` holds the same `GCInspector.java`, and calls `GCInspector.register` at line 343 of `CassandraDaemon.setup`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:241`, Apache Cassandra cassandra-5.0 at `22adc0f21c31`. `GCInspector.getTotalSinceLastCheck`, `src/java/org/apache/cassandra/service/GCInspector.java:377`, Apache Cassandra cassandra-6.0 at `031eb061bd74`, and the method of the same name at the same line in Apache Cassandra trunk at `afbf83d68d22`, keep the same state and reset. `GCInspector.isConcurrentPhase`, `src/java/org/apache/cassandra/service/GCInspector.java:359`, Apache Cassandra trunk at `afbf83d68d22`, recognises the concurrent phases of CMS, of G1 on Java 20 and later, and of ZGC and Shenandoah, and `GCInspector.handleNotification`, `src/java/org/apache/cassandra/service/GCInspector.java:269`, Apache Cassandra trunk at `afbf83d68d22`, uses it only to pick other log thresholds, at line 328: it still adds those phases to the state at line 324. Apache Cassandra cassandra-6.0 at `031eb061bd74` has both at the same lines. Both branches also changed what the listener counts on ZGC: `GCInspector.assumeGCIsPartiallyConcurrent`, `src/java/org/apache/cassandra/service/GCInspector.java:204`, Apache Cassandra trunk at `afbf83d68d22`, treats `ZGC Pauses`, `ZGC Minor Pauses` and `ZGC Major Pauses` as stopping the application, so their durations come from the notification, and `GCInspector.assumeGCIsOldGen`, at line 241 of the same file, treats the ZGC cycles and major pauses as old generation collections. cassandra-6.0 at `031eb061bd74` has the same at the same lines. The hook passes on whatever duration the listener computes, so after such an import the table would still count what `nodetool gcstats` counts.
2. **No garbage collection table in CQL.** No branch of Apache Cassandra has a virtual table of garbage collection: the directory `src/java/org/apache/cassandra/db/virtual` holds none at the base or at the head of cassandra-5.0, cassandra-6.0 or trunk.
3. **What the project already shows.** The table `system_views.jvm_garbage_collectors` shows for each collector the count and the time since the JVM started, as the beans report them: `JvmGarbageCollectorsTable.data`, `src/java/org/chronitondb/virtual/JvmGarbageCollectorsTable.java:77`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`. It is code of the project, so the base and Apache Cassandra now cannot hold it. An operator can subtract two reads of it to get a count and a time over an interval, but it shows no longest pause, and its time for a partly concurrent collector is the collector's whole time, not the stopped time that `nodetool gcstats` estimates.
4. **A virtual table that answers a read of its data lazily.** `AbstractVirtualTable.DataSet`, `src/java/org/apache/cassandra/db/virtual/AbstractVirtualTable.java:143`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, and `AbstractVirtualTable.Partition` at line 150 of the same file are public interfaces, and `AbstractVirtualTable.AbstractDataSet` at line 160 is the one implementation in the file: it holds every partition in a map built before the read. The base and Apache Cassandra cassandra-5.0 at `22adc0f21c31` hold the same file. `AbstractVirtualTable.select`, `src/java/org/apache/cassandra/db/virtual/AbstractVirtualTable.java:93`, Apache Cassandra cassandra-6.0 at `031eb061bd74`, and the method of the same name at the same line in Apache Cassandra trunk at `afbf83d68d22`, take a row filter and limits as well, and still call `data()` at line 95. So a table of those branches would answer the same way, and a port would be read again then.
5. **Apache JIRA, read with every comment.**
   - CASSANDRA-18454, Enhance nodetool gcstats, open. A committer suggested on 2024-07-31 that such data go to CQL, for example a table such as `system_views.runtime_stats`, and on 2024-07-30 that `getAndResetStats` stay as it is for backward compatibility. Nothing was built. This record keeps `getAndResetStats` as it is, as that comment asks.
   - CASSANDRA-17751, Better Behavior for GCInspector with Low Pause Time GCs, open. With Shenandoah or ZGC the listener treats concurrent cycles as pauses. A committer answered on 2022-07-13 that the operator should decide, by the log threshold.
   - CASSANDRA-20980, GCInspector should use different thresholds on GC events for warning messages, fixed in 6.0. It added `isConcurrentPhase` for the log thresholds only.
   - CASSANDRA-19022 and CASSANDRA-19771, fixed in 6.0, change the output formats of `nodetool gcstats`, not what it counts.
   - CASSANDRA-1621, 2010, closed: the totals are already exposed by the collectors' `CollectionTime` attributes.
   - CASSANDRA-7638, 2014: the listener moved to the notifications of the JVM, which give each collection with its duration.
6. **Other systems.** No comparable database that shows garbage collection pauses through its query language was found in this work. This is unverified beyond the search made: no other project derived from Apache Cassandra was read. The JVM's own beans give totals since start and no longest pause, and an interval since the last read is the form `nodetool gcstats` gives, which the table follows.

These rules apply to every source:

1. Describe and cite behaviour, published designs, papers, public documentation and code under licences compatible with the Apache License 2.0.
2. Code or text under an incompatible licence, for example the Elastic License, SSPL, BUSL or a proprietary licence, MUST NOT be copied. The behaviour of such a system is taken only from its public documentation. Code under a compatible licence MAY be used only with credit. See [conventions.md](../../process/conventions.md#code-from-elsewhere).
3. Contributors working on the project's behalf MUST NOT search for or read patents for design work. Any patent concern goes to the maintainers.

## 5. Idiom and consistency

Each user visible choice, with what it matches ([PRINCIPLE-059](../../process/principles.md#principle-059)):

1. **A virtual table in `system_views` with an interval of its own.** Decided in DEC-PAUSE-0001. It matches Apache Cassandra, which shows the state of a node in the tables of that keyspace, and the JVM tables of the line. The interval since the last read matches `nodetool gcstats`, the stock surface for these numbers. The table's interval differs from that of `nodetool gcstats` on purpose, so that neither ends the other's ([PRINCIPLE-002](../../process/principles.md#principle-002)).
2. **What a pause is.** Decided in DEC-PAUSE-0001: what the listener counts, with its durations. It matches Apache Cassandra, also where Apache Cassandra counts the concurrent cycles of ZGC and Shenandoah.
3. **The name `jvm_gc_pauses` and its columns.** Decided in DEC-PAUSE-0002. The name matches `jvm_memory_pools`, `jvm_garbage_collectors` and `jvm_runtime`. `key` with the one value `local` matches `system.local` and `system_views.jvm_runtime`. The suffix `_millis` on a duration of type `bigint` matches `duration_millis` of `system_views.streaming`, `StreamingVirtualTable.StreamingVirtualTable`, `src/java/org/apache/cassandra/db/virtual/StreamingVirtualTable.java:44`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, and `uptime_millis` of the JVM runtime table.
4. **No switch.** Section 2. It matches the earlier tables of the line.
5. **A grant on the table after moving back.** The reference page names the step that revokes it, and the permission code of Apache Cassandra is unchanged. [PRINCIPLE-003](../../process/principles.md#principle-003) asks for documented steps for moving back, and its item 1 names the revoking of a permission among them. The pages of the earlier tables name the same step.
6. **The closest comparable system.** None was found that shows pauses through its query language (point 6 of section 4). The nearest prior art is `nodetool gcstats`, which the table follows.

Details of form that this item settled because Apache Cassandra's convention or an existing file of the line leaves little choice ([PRINCIPLE-057](../../process/principles.md#principle-057)). The maintainers' merge confirms them:

- Assumed: `max_pause_millis` shows 0 for an interval with no pause, as `nodetool gcstats` shows 0 under `Max GC Elapsed (ms)` for such an interval, since `GCInspector.State` starts its largest value at 0 at line 104 of its file.
- Assumed: the columns are whole milliseconds of type `bigint`, as the listener passes the duration as a `long` of milliseconds.
- Assumed: the class names `JvmGcPausesTable`, after `JvmMemoryPoolsTable` and `JvmGarbageCollectorsTable`, and `GcPauseInterval` for the class that keeps the interval.
- Assumed: the file name of the reference page, `jvm-gc-pauses.md`, after `jvm-memory-pools.md` and `jvm-garbage-collectors.md`.
- Assumed: the entries in `NEWS-chronitondb.txt` follow those of the earlier tables, in the sections for new features, upgrading and moving back.
- Assumed: the example on the reference page shows the columns in the order `cqlsh` prints them, the partition key first and then the other columns by name.
- Assumed: the title of the delta entry, `GC pauses view in system_views`, after the entries of the earlier tables.
- Assumed: the reference page points to the page of the memory pools table for what holds for every table alike: what a grant left behind does and what a node without the table does with a prepared statement on it.

## 6. Quality requirements

| ISO/IEC 25010 characteristic | Line | Requirements, or the reason it does not apply |
|---|---|---|
| Performance efficiency | On a request path, or a background path that competes with requests, the fastest correct design known, argued by its mechanism and proved by comparing benchmarks | Section 7: a read of the table is a request, and the hook runs on the thread that delivers the notifications of the collectors. The mechanism is in Expected cost and the benchmark in Benchmarks that prove it. |
| Performance efficiency | Memory of a feature that adds work to a shared path bounded on every node role that does the work | The interval holds one state of six numbers, replaced at each collection and each read. Section 7. |
| Reliability | A feature that adds work to a shared path cannot starve the rest of the node: threads and work per operation bounded, load shed, run time limited and a way for an operator to turn it off, each bound settable by an operator and visible in a metric, on every node role that does the work | The Isolation levers of section 7: the hook adds a fixed amount of work to each collection, on the thread of the JVM that delivers the notification, a read adds a fixed amount of work on the request thread that runs it, and REQ-PAUSE-015 keeps the feature from running a thread or a task. The bounds are fixed and nothing turns the work off, by the exception to [PRINCIPLE-051](../../process/principles.md#principle-051) of section 2. |
| Reliability | Automatic behaviour that changes results, cost or plan opt in, a fallback allowed by an option on the schema object and turned off by a node control that always wins, each use counted and logged without flooding | Does not apply, because the feature has no automatic behaviour that changes results, cost or plan, and no fallback. |
| Reliability | A TLA+ model where the maintainers asked for one, or one line on why the design needs none | The design needs none: see the line under this table. |
| Compatibility | An application behaves as it did on Apache Cassandra, a change to what it sees from a stock feature is behind a switch that is off by default, and a user can move back to Apache Cassandra by the release's steps, with everything the feature writes to shared state removable by a named step | Section 3 says why what an application sees is unchanged, and REQ-PAUSE-018 and REQ-PAUSE-019 keep the other tables of `system_views`. REQ-PAUSE-025 and REQ-PAUSE-026 for the step for moving back. The feature writes nothing to shared state. |
| Compatibility | What operators see stays as stock where that is reasonable, and each difference is recorded in the delta register and the release notes | REQ-PAUSE-013, REQ-PAUSE-027, REQ-PAUSE-029, REQ-PAUSE-030, REQ-PAUSE-037 and REQ-PAUSE-038 keep `nodetool gcstats`, its MBean and the listener's log lines as they are. The two hooks have their delta entry (REQ-PAUSE-028), and `NEWS-chronitondb.txt` names the table. |
| Compatibility | Stock behaviour unchanged with the feature off | Does not apply as written, because the feature has no switch. REQ-PAUSE-013, REQ-PAUSE-018 and REQ-PAUSE-019, and the suites of section 14 run unchanged, the listener's own test among them. |
| Compatibility | Mixed-version cluster, upgrade and rollback (see the Compatibility section) | REQ-PAUSE-024, REQ-PAUSE-025 and section 9. |
| Functional suitability | A feature adds no dependence on topology: statement validity and the rows returned for the same data at a consistency level that can be met are the same at any replication factor, data centre count and replica count, and where Apache Cassandra depends on topology the feature matches it | REQ-PAUSE-014: each node answers from its own listener and no replica takes part, so no replication factor and no data centre has a part in the answer. |
| Flexibility | Data dependent settings on the schema object that owns the data, any configured default resolved and stored when the object is created, and a lever over several objects in one of the global, include and exclude modes | Does not apply, because the feature has no setting. |
| Interaction capability | A runtime command changes the in-memory value only, the node's configuration at startup holds the starting value | Does not apply, because the feature has no command and no setting. |
| Interaction capability | A refusal on a coordinator names what the user or operator can change to lift it, where there is such a thing | REQ-PAUSE-017. The feature adds no refusal of its own: a write, a truncation and a read without a grant are refused by Apache Cassandra with its own texts. |
| Maintainability | Observability: metrics, traces and diagnostics as a gate item | Section 8. |
| Security | Threat model answered (see the Threat model section) | Section 10, REQ-PAUSE-011, REQ-PAUSE-016 and REQ-PAUSE-017. |
| Safety | Any risk of data loss or corruption named, with its mitigation | The feature reads no data file and writes nothing, so it can lose or corrupt no data. Problems 1 to 3 name what it can do wrong. |

A TLA+ model is not needed ([PRINCIPLE-068](../../process/principles.md#principle-068)): the one state that two threads share is a single atomic reference to an immutable value, which each writer replaces whole by compare and set and the reader by `getAndSet`, as the listener's own state is kept, so there is no ordering between two pieces of state, no message and nothing read back after a crash.

## 7. Performance

### Hot path statement

The change touches two paths of [PRINCIPLE-050](../../process/principles.md#principle-050).

1. A read of the table is a request. It runs only when a statement reads the table, on the request thread of the node that receives the statement, with no message to a replica: `PartitionRangeReadCommand.VirtualTablePartitionRangeReadCommand`, `src/java/org/apache/cassandra/db/PartitionRangeReadCommand.java:529`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, and `SinglePartitionReadCommand.VirtualTableSinglePartitionReadCommand`, `src/java/org/apache/cassandra/db/SinglePartitionReadCommand.java:1386`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`. Its cost grows neither with the data a node holds nor with the traffic it serves. No other request runs code of the change.
2. The hook runs once for each collection, on the thread of the JVM that delivers the notifications of the garbage collectors to the listener, which competes with requests for the processor. Its rate is the rate of collections, which the JVM decides. It adds one call of the listener's loop to work the listener already does there: the same loop on its own state, a log text built for each collection and a walk of the memory pools of the notification, at lines 256 to 281 of `GCInspector.java`.

The design is the least work each path can do and still give the row. A read that selects the row reads the clock once, swaps one reference and builds one row. A read that does not select it swaps nothing. The hook changes one reference by the loop the listener already runs for the same duration. No cache, no lock and no thread is added, and nothing is added for speed beyond this.

### Expected cost

| Path | Metric | Apache Cassandra today | Expected with the change | Why (mechanism) |
|---|---|---|---|---|
| One collection, in the listener | Atomic operations and objects allocated | One compare and set loop and one `GCInspector.State` | Those, and one more compare and set loop and one more `GCInspector.State` | `GcPauseInterval.add` calls `GCInspector.addToState`, which retries only when a read swapped the state at the same moment |
| One read that selects the row | Calls, swaps and rows built | No such table | One read of the clock, one `getAndSet` and one row | `GcPauseInterval.take` and one row in one `SimpleDataSet` |
| One read that does not select the row | Calls and rows built | No such table | No swap and no row | The look up of the key or the range in a map of one entry, or one call of `ClusteringIndexFilter.selects` (REQ-PAUSE-012) |
| Every other statement | Work added | None | None | The table code runs only in a read of the table |
| Node startup | Objects built | The tables of `system_views` | One more table object and one interval | The constructor builds the table's metadata, and the interval one state |

### Isolation levers

The level of isolation, worked out for this feature ([PRINCIPLE-051](../../process/principles.md#principle-051)). The feature adds a fixed amount of work to two shared paths: the listener, for each collection, and the request thread of a read of the table. It has no thread, no pool, no cache and no task (REQ-PAUSE-015). Its memory is one state of six numbers, whatever the node does. Its work for each collection is one compare and set loop, which a read can make repeat once at most for each swap it makes, and a client makes at most one swap for each read that selects the row. A read runs on the request thread of Apache Cassandra that runs any statement, inside the bounds Apache Cassandra gives those threads, and adds the work of the table above to it. The level is fixed work with no setting, because the work grows with neither the data, the requests nor the time. The bounds are not settable, no metric shows them and nothing turns the work off, by the exception of section 2.

### Benchmarks that prove it

| Claim | Benchmark | Command | Pairs | Compared against |
|---|---|---|---|---|
| What the hook adds to the work of the listener for one collection, as the ratio of `hookAlone` to `listenerWithTheHook` | `org.chronitondb.virtual.microbench.JvmGcPausesBench`, a new benchmark of the project. Its method `listenerWithTheHook` calls `GCInspector.handleNotification` with one notification of a collector that the listener does not treat as partly concurrent, built as `JvmGcPausesListenerTest` builds it, and its method `hookAlone` calls `GcPauseInterval.add` on an interval of its own. Each reports the average time of a call | `ant microbench -Dbenchmark.name=JvmGcPausesBench` | 5 runs of the command on one machine. Each run runs both methods once, one after the other, and its two results are one pair | `listenerWithTheHook`, the stock operation the hook stands beside |
| What a read of the table costs beside a read of one row of a stock virtual table, as the ratio of `readTheTable` to `readAStockTable` | The same class. Its method `readTheTable` runs `SELECT * FROM system_views.jvm_gc_pauses` on a node of `CQLTester`, as `CompactionBench.setup` starts one, `test/microbench/org/apache/cassandra/test/microbench/CompactionBench.java:53`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, and its method `readAStockTable` runs `SELECT * FROM system_views.settings WHERE name = 'cluster_name'` on the same node | `ant microbench -Dbenchmark.name=JvmGcPausesBench` | The same 5 runs. Each run runs both methods once, and its two results are one pair | `readAStockTable`, a read of one row of the stock table `system_views.settings` |

The benchmark runs code only the project has. The code before the change holds no table and no hook, so each method of the change is compared with the stock operation it stands beside: the listener's handling of one collection, of which `hookAlone` is the part the change adds, and the read of one row of a stock virtual table. The feature has no off state, so with the feature off is the code before the change.

### Regression gate

No benchmark gates the pull request on its timing. `JvmGcPausesBench` gates only in that it runs. Its results are reported in the pull request as the ratio of each pair, `hookAlone` to `listenerWithTheHook` and `readTheTable` to `readAStockTable`, and never block.

### Apache Cassandra guard

The operations that do not use the feature are every statement but a read of the table, and none of them runs code of the change ([PRINCIPLE-052](../../process/principles.md#principle-052)). The one stock path that runs code of the change is the listener, once for each collection: the ratio of `hookAlone` to `listenerWithTheHook` is what the change adds to it. The line in `SystemViewsKeyspace` runs once at startup. A measured slowdown is reported in the pull request with its numbers and its cause, for the maintainers to decide.

### What was not measured

The effect of many reads of the table at the same time on the other requests of a node's request threads was not measured: the exception of section 2 leaves it out, and each read is the fixed work above. No follow-up issue is planned for it.

## 8. Observability

The change adds no metric, no trace line, no log line, no setting and no command ([PRINCIPLE-033](../../process/principles.md#principle-033)). It takes no decision, has no limit, no fallback and no background task, so it has no outcome to count. The table is itself a surface for operators: it holds four numbers about the node's collections and no user data ([PRINCIPLE-039](../../process/principles.md#principle-039)). An operator sees the feature work by reading it.

No log line of the change exists, so none carries user data or a secret ([PRINCIPLE-035](../../process/principles.md#principle-035)). The stock log lines the change's input reaches: the listener's own lines for each collection, which the hook does not change, and those of a failed request.

ERROR entries for each failing request ([PRINCIPLE-036](../../process/principles.md#principle-036)). The code of the table calls no bean and nothing that names an exception: it reads the clock, swaps one reference and builds one row of five `long` and text values. So the change adds no path on which a read fails and is logged at ERROR, and no assessment of such a line is owed. A read can still fail as any read can, for example where the JVM has no memory left, and then Apache Cassandra's handling of a failed request answers and logs it as it does for any table.

One case is the operator's to watch for. Where the listener fails to register, at the start of a node, the node logs `Unable to start GCInspector (currently only supported on the Sun JVM)` at WARN and nothing adds to the interval, so the table shows 0 pauses for every interval, as the maintainers accepted (DEC-PAUSE-0004). The listener's MBean and `nodetool gcstats` are then missing too. The WARN line at the start is the signal that tells this node from one with no pause, and the reference page names it (REQ-PAUSE-031). The JVMs of the line are OpenJDK builds, which have the notifications the listener needs.

## 9. Compatibility

1. **Surfaces touched.** Virtual tables: one new table of `system_views`. No on-disk format, no message between nodes, no schema table, no gossip state, no setting, no JMX MBean, no metric and no nodetool command changes. No version number that Apache Cassandra owns is touched ([PRINCIPLE-006](../../process/principles.md#principle-006)).
2. **What the change writes to shared state.** Nothing. The definition of the table and the interval live in the memory of each node. Neither is written to the schema tables, to a data file or to the commit log, and no node sends either to another. A grant an operator gives on the table by name is a row that Apache Cassandra writes to its auth tables in its own form.
3. **Stored and sent forms.** None. The change stores no form and sends none, so no version is recorded ([PRINCIPLE-084](../../process/principles.md#principle-084)), no reader meets a value another release wrote ([PRINCIPLE-085](../../process/principles.md#principle-085)), no file is read back after a crash ([PRINCIPLE-086](../../process/principles.md#principle-086), [PRINCIPLE-087](../../process/principles.md#principle-087)), and no state is kept when a write is applied ([PRINCIPLE-088](../../process/principles.md#principle-088)). A restart of the node starts a new interval, and the pauses of the interval that was open are not kept (REQ-PAUSE-034).
4. **Mixed-version cluster.** The feature is not held back, by the exception of section 2. A node without the table refuses a read of it with `table jvm_gc_pauses does not exist`, as it refuses a read of any table it does not have: `Schema.validateTable`, `src/java/org/apache/cassandra/schema/Schema.java:429`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, throws that text at line 440. The base, Apache Cassandra cassandra-5.0 at `76550e931481`, has the same text at the same line. During a rolling upgrade a client sees the row or the refusal by the node its driver sends the statement to. No state of the table passes between nodes (REQ-PAUSE-014, REQ-PAUSE-024).
5. **Upgrade.** No step and no prerequisite. A node holds the table from the moment it runs a release with it.
6. **Rollback and moving back to Apache Cassandra.** One step, and only where a grant names the table: before the last node that has the table moves back, an operator lists the grants on the table and revokes every permission of each, as a superuser, on a node that has the table. The table leaves no file, no schema row and no setting behind. The reference page and `NEWS-chronitondb.txt` name the step (REQ-PAUSE-025, REQ-PAUSE-026). A node without the table refuses a `GRANT` or a `REVOKE` that names it with `Resource <table system_views.jvm_gc_pauses> doesn't exist`: `PermissionsManagementStatement.validate`, `src/java/org/apache/cassandra/cql3/statements/PermissionsManagementStatement.java:45`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, throws that text at line 58, and the base has the same text at the same line. A prepared statement on the table needs no step: a node without the table logs one WARN that starts with `Prepared statement recreation error, removing statement` at its start for each such statement that its preload reaches, and removes it, in `QueryProcessor.preloadPreparedStatements`, `src/java/org/apache/cassandra/cql3/QueryProcessor.java:171`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, at line 192, as the page of the memory pools table states for that table. `JvmGcPausesUpgradeTest` shows the refusal of a read on nodes of Apache Cassandra 5.0.9.
7. **Runbook entries.** The step of item 6 in `NEWS-chronitondb.txt`, under moving back, and the line on a rolling upgrade under upgrading.
8. **How the feature is removed.** It has no switch and no object that uses it. A release without the table does not have it, and the step of item 6 removes the one thing an operator may have added for it.
9. **Schema state.** The table is a definition the project adds to a keyspace that Apache Cassandra defines in code, on every node. That is the exception to [PRINCIPLE-003](../../process/principles.md#principle-003) and to the edge of [PRINCIPLE-089](../../process/principles.md#principle-089) that section 2 states.
10. **Names.** The table name and the five column names are kept for the whole line once a release ships them ([PRINCIPLE-082](../../process/principles.md#principle-082)). DEC-PAUSE-0002 fixed them with that in view.
11. **A setting that differs between nodes.** None exists, so [PRINCIPLE-024](../../process/principles.md#principle-024) has nothing to answer.
12. **The other lines.** The issue carries the one line label `chronitondb-sandbox`. No other line is changed. An import from Apache Cassandra that changes the loop of the listener at line 276 to 281 conflicts with the hook, and an import that brings a table named `jvm_gc_pauses` into `system_views` would stop a node at startup, which problem 1 names. An import that changes the branch of the listener after its loop, at lines 283 to 295, conflicts with the hook, which is its last statement. An import of the change to the ZGC collectors that point 1 of section 4 names changes the durations the hook passes on, and the table's numbers with those of `nodetool gcstats`.

## 10. Threat model and security

The one new entry point is a CQL statement on the table ([PRINCIPLE-041](../../process/principles.md#principle-041)). It is a statement of Apache Cassandra on a new table, and the change adds no syntax, no setting, no command, no file and no network listener. The hook in the listener takes input from the JVM only.

| STRIDE | Answer |
|---|---|
| Spoofing | No new identity and no new way to log in. The statement runs as the role of its connection. |
| Tampering | The table is read only. A plain write reaches `AbstractVirtualTable.apply`, `src/java/org/apache/cassandra/db/virtual/AbstractVirtualTable.java:126`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, which throws at line 128, and a truncation reaches `AbstractVirtualTable.truncate`, at line 132 of the same file, which throws at line 134. The change adds no code to these paths (REQ-PAUSE-017). A read does change one thing: it ends the interval for every reader. A role that may read the table can so cut the interval that another tool sees short, which problem 5 names. It changes no value a pause has, and touches nothing of `nodetool gcstats` (REQ-PAUSE-013). |
| Repudiation | A read of the table is a statement like any other, so the audit log of Apache Cassandra records it where an operator has turned that log on. The change adds no audit entry. |
| Information disclosure | The row holds four numbers about the node's collections. A role learns nothing about data it cannot read ([PRINCIPLE-045](../../process/principles.md#principle-045)). Who may read the row is set by the permission check of a table of `system_views`: REQ-PAUSE-016. The same numbers are already open to a role with JMX access, through `nodetool gcstats`. |
| Denial of service | A read that selects the row costs one read of the clock, one swap and one row. A read that does not select it costs one comparison and no swap (REQ-PAUSE-012). A client with a grant can send statements at the rate it can send any request, and each swap it makes can make one `add` of the listener repeat its compare and set once. |
| Elevation of privilege | The change adds no permission, no new kind of resource and no role. The table is a data resource, as every table is, and a grant can name it (section 9, items 2 and 6). |

1. **Input it parses, and its bound.** None of its own. Apache Cassandra parses the statement. The one value a client supplies for the table is a key in the `WHERE` clause, or a range of tokens. The table bounds its own work on that value before the work ([PRINCIPLE-043](../../process/principles.md#principle-043)): it compares the key or the range with `local` and builds the row only for that key (REQ-PAUSE-011, REQ-PAUSE-012). A list of keys with `IN` cannot make the table swap more than once for one page, because Apache Cassandra builds the keys of a statement as a sorted set, which holds no key twice, as the [design record of the JVM runtime table](../JVMRT-jvm-runtime-view/design-record.md#10-threat-model-and-security) shows in the code.
2. **Code loaded by a name a client supplies.** None ([PRINCIPLE-042](../../process/principles.md#principle-042)).
3. **Permissions.** A superuser may read the table. Another role needs `SELECT` on the table or on the keyspace `system_views`. A grant of `SELECT` on all keyspaces does not let a role read it. This is Apache Cassandra's check for a system keyspace: `ClientState.ensurePermission`, `src/java/org/apache/cassandra/service/ClientState.java:475`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, asks for the permission on the table or on its keyspace and leaves a grant on all keyspaces out, at line 495, for every keyspace that `SchemaConstants.isSystemKeyspace`, `src/java/org/apache/cassandra/schema/SchemaConstants.java:144`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, names, the virtual keyspaces among them. On a node whose authorizer requires none, every client reads the table, as it reads every table. That is the default, since `AuthConfig.applyAuth`, `src/java/org/apache/cassandra/auth/AuthConfig.java:41`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, takes `AllowAllAuthorizer` at line 73 where no authorizer is set. The tests of REQ-PAUSE-016 prove each grant and each refusal for this table, the refusals as negative tests. The check is Apache Cassandra's own, in the statement's authorise step ([PRINCIPLE-090](../../process/principles.md#principle-090)).
4. **Limits.** The change adds none.
5. **How errors map to client errors.** A write or a truncation: the request error that Apache Cassandra gives that statement on a read only virtual table. A read without a grant: Apache Cassandra's unauthorized error.

## 11. Dependencies

No new dependency. The interval uses `java.util.concurrent.atomic` of the JDK and Apache Cassandra's `Clock`.

## 12. Compliance impact

The table holds four numbers about the node's collections and no user data, so the change makes no copy of user data and nothing has a lifetime to state ([PRINCIPLE-047](../../process/principles.md#principle-047)). It adds no log line, no metric label and no audit event, calls no hash, cipher or random API, stores nothing, and adds no dependency. Access control is that of a table of `system_views` (section 10). Data residency, backups, snapshots, erasure, masking and retention have nothing of the change to cover, since it writes no file. For operators: the feature has no setting, and a role reads the table with `SELECT` on it or on `system_views`.

## 13. Documentation

The change adds or edits these pages, in the pull request of the code ([PRINCIPLE-077](../../process/principles.md#principle-077)):

1. `docs/reference/virtual-tables/jvm-gc-pauses.md`, new, from the skeleton [page-jvm-gc-pauses.md](page-jvm-gc-pauses.md). It names the table `system_views.jvm_gc_pauses` and the columns `key`, `interval_millis`, `pause_count`, `total_pause_millis` and `max_pause_millis` with their types and meanings (REQ-PAUSE-020). It says that a read that selects the row ends the interval and starts the next one, that every reader shares that one interval, so two tools that read it split the pauses between them (REQ-PAUSE-021), that a read whose filter on a column leaves the row out still ends the interval (REQ-PAUSE-022), and that a later page of a paged read does not end it (REQ-PAUSE-035). It says that the table counts the collections `nodetool gcstats` counts, with the same durations, so that on ZGC and Shenandoah it counts concurrent cycles too, and that each keeps its own interval (REQ-PAUSE-023). It says that the first interval after a start leaves out the collections made before the listener was registered (REQ-PAUSE-032), that the first collection of each partly concurrent collector after a start, in whichever interval it falls, can show that collector's whole time since the JVM started as one pause (REQ-PAUSE-033), that a restart starts a new interval (REQ-PAUSE-034), and that an interval ended by a read whose answer the client never received is gone (REQ-PAUSE-036). It says that the table shows 0 pauses where the listener failed to start, and names the WARN line of that case (REQ-PAUSE-031). It says who may read the table, and gives the error texts `Modification is not supported by table system_views.jvm_gc_pauses` and `Truncation is not supported by table system_views.jvm_gc_pauses` (REQ-PAUSE-017), and `table jvm_gc_pauses does not exist` (REQ-PAUSE-024). It names the step for moving back (REQ-PAUSE-025).
2. `NEWS-chronitondb.txt`, edited: one entry under new features, one under upgrading and one under moving back, which names the step (REQ-PAUSE-026).
3. `docs/delta/gc-pauses-view.md`, new, and its row in the index of `docs/delta/README.md` (REQ-PAUSE-028).

Failure behaviour, as the reference page states it: a read on a node without the table is refused, a write or a truncation is refused, and a read without a grant is refused. A node that is down answers nothing, as for any statement. A node that restarts starts a new interval, and the pauses of the interval that was open before are not shown. A read that ends the interval and whose answer is lost on the way to the client, for example by a timeout of the client or a closed connection, ends that interval all the same.

Known limitations. Each node shows its own pauses only, and the row does not name the node, so a tool sends the read to each node in turn. Every reader shares one interval. The table counts concurrent cycles of ZGC and Shenandoah as pauses, as `nodetool gcstats` does. On the line's Java 17 each of those collectors reports a collector of pauses and a collector of cycles, and the listener counts both, so the stopped time inside a cycle is counted twice, as in `nodetool gcstats`. The first row after a start leaves out the collections made before the listener was registered, the first collection of a partly concurrent collector after a start can show that collector's whole time as one pause in any interval, a read whose filter leaves the row out ends the interval, and a node whose listener did not start shows 0 pauses (DEC-PAUSE-0004).

## 14. Testing

The levels follow [testing.md](../../process/testing.md#test-depth). The change is one a client and an operator can observe, so it is proven through running nodes and, beside that, by unit tests. Every unit test class runs on the options of `test-latest`, and every in-JVM distributed test on the latest configuration, on the Java version of the line.

Nothing of the feature runs across nodes: each node answers from its own listener and no replica takes part (REQ-PAUSE-014). So a run at replication factor 1 and 3 on the same data and a run across two data centres do not apply, because the table holds no replicated data ([PRINCIPLE-061](../../process/principles.md#principle-061)). The in-JVM cluster tests run on two nodes and read the table on each.

The nodes of an in-JVM cluster and the node of `CQLTester` register no listener: only `CassandraDaemon.setup` calls `GCInspector.register` on a node, at line 331 of its file. An in-JVM node starts by the harness's own `Instance.startup`, `test/distributed/org/apache/cassandra/distributed/impl/Instance.java:581`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, which runs `DatabaseDescriptor.daemonInitialization` at line 620 and `setupVirtualKeyspaces` at line 650 and does not run `CassandraDaemon.setup`, and each instance loads the project's classes in a class loader of its own, built in `AbstractCluster`, `test/distributed/org/apache/cassandra/distributed/impl/AbstractCluster.java:303`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, so each node has its own `GcPauseInterval.instance`. So nothing adds to their intervals but the test, and each unit test class runs in a JVM of its own, as the line's build runs them. The tests on those nodes give each node's interval its durations by hand, on that node. The unit test of the hook drives the real listener, `JvmGcPausesNodesTest.testARealCollectionReachesTheRow` registers the real listener inside one in-JVM node, and the Python test reads real node processes, whose listeners the JVM feeds.

This item adds no scenario, under waiver 1 of [Waivers](#waivers). Every requirement has one row in `ac-coverage.md` that names its JUnit test or the reason it is deliberately not tested.

Merged tests of the project whose expected value changes ([PRINCIPLE-065](../../process/principles.md#principle-065)). Three merged tests pin the complete list of the tables of `system_views`. The old expectation is no longer right in each, because the node now holds one more table and each test fails on any list that differs. Each gains one line and loses none:

1. `JvmMemoryPoolsTableTest.testSystemViewsListsEveryStockTableAndTheView`, `test/unit/org/chronitondb/virtual/JvmMemoryPoolsTableTest.java:207`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, of the class `org.chronitondb.virtual.JvmMemoryPoolsTableTest`: its expected list changes from the stock tables, `jvm_memory_pools`, `jvm_garbage_collectors` and `data_directories` to those and `jvm_gc_pauses`, by the added line `expected.add(JvmGcPausesTable.TABLE_NAME)` after line 216.
2. `JvmGarbageCollectorsTableTest.testSystemViewsListsEveryEarlierTableAndTheView`, `test/unit/org/chronitondb/virtual/JvmGarbageCollectorsTableTest.java:167`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, of the class `org.chronitondb.virtual.JvmGarbageCollectorsTableTest`: its expected list changes from the tables before the garbage collectors table, that table and `data_directories` to those and `jvm_gc_pauses`, by the added line `expected.add("jvm_gc_pauses")` after line 175. That file names the later tables by their text, so the added line does too.
3. `JvmViewsDriverTest.expectedSystemViews`, `test/distributed/org/chronitondb/virtual/test/JvmViewsDriverTest.java:349`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, of the class `org.chronitondb.virtual.test.JvmViewsDriverTest`: the set it returns changes from the stock tables and the three tables of the line to those and `jvm_gc_pauses`, by the added line `expected.add(JvmGcPausesTable.TABLE_NAME)` after line 355. The assertions that compare with that set stand in the same file and in `JvmViewsStandInBeansTest` and `JvmViewsRestartTest`. No line of those two other files changes.

No other assertion, expected value or error text of a merged test changes. No pre-existing test file of Apache Cassandra changes: no test file and no test data file of Apache Cassandra pins the complete list of the tables of `system_views`, so no Pinned listing line stands here.

Merged tests prove REQ-PAUSE-018 and REQ-PAUSE-019, with the one line each of the three gains. REQ-PAUSE-018: the two unit tests pin the list on a unit test node, and `JvmViewsDriverTest.testEveryOtherTableOfSystemViewsIsListedAndAnswers` pins it through the driver on each node of a cluster. A breach is a table missing from the list. REQ-PAUSE-019: that test and `JvmViewsOnTheRealJvmTest.testTheTablesThatNeedTheCidrAuthorizerAnswerBesideBothViews` read every table of Apache Cassandra in `system_views` on each node of an in-JVM cluster whose nodes go through the startup of the server, the two CIDR tables among them. A breach is a read that fails.

What each new test reads and what a breach looks like there:

1. `org.chronitondb.virtual.JvmGcPausesTableTest`, a unit test on a node of `CQLTester` with the native protocol. `testNodeHoldsTheTableAndAnswersARead` starts the node and reads the table through the driver: a breach is a node that does not start or a read that fails (REQ-PAUSE-001, problem 1). `testTableHasTheKeyAndTheFourColumns` reads `system_virtual_schema.columns`: a breach is a column that is missing, extra, of another type or of another kind (REQ-PAUSE-002). `testReadGivesOneRowWithTheKeyLocal` reads all rows, and the key `local`, each with no condition on a regular column: a breach is no row, a second row or another key (REQ-PAUSE-003). `testReadOfAnotherKeyGivesNoRowAndEndsNothing` reads the key `local` to start an interval, adds durations to the node's interval, reads another key alone, and then reads the key `local`: a breach is a row for the other key, or a read of `local` that does not show every duration added before the read of the other key, which shows that the read of the other key ended the interval. It then adds more durations and reads a list of keys with `local` and another key, at a page size of 1 and walked to its end: a breach is anything but the one row for `local` with exactly those durations (REQ-PAUSE-011, REQ-PAUSE-012). `testPagedReadEndsTheIntervalOnce` adds durations, reads all rows and then the key `local` at a page size of 1, each as one statement, with durations added between them, and reads once more. It checks that the first page of each paged statement came with a paging state and walks each to its end, so the node reads a second page: a breach is a first page with no paging state, a statement that shows other durations than those added before it, or a last read that does not show what was added after the paged read (REQ-PAUSE-012, problem 4). `testFilterThatLeavesTheRowOutStillEndsTheInterval` reads with `WHERE pause_count > ` a number above the count: a breach is a row, or a next read that still shows the durations, since the page states that this read ends the interval (REQ-PAUSE-022, problem 5). `testWritesAndTruncationAreRefused` sends an insert, an update, a delete and a truncation: a breach is one that is accepted, or refused with another text than the two of Apache Cassandra (REQ-PAUSE-017).
2. `org.chronitondb.virtual.JvmGcPausesRowsTest`, a unit test with no node, on a table built on an interval of the test's own. `testRowShowsTheDurationsAdded` adds 3, 5 and 2 and reads: a breach is a count other than 3, a total other than 10 or a largest other than 5 (REQ-PAUSE-004, REQ-PAUSE-005, REQ-PAUSE-006, problem 2). `testIntervalWithNoPauseShowsZero` reads twice: a breach is a second row with a count, total or largest other than 0 (REQ-PAUSE-006). `testIntervalMillisAndTheNextIntervalMeet` calls `take` three times on an interval of its own, and reads the table on another interval of its own twice with a sleep of 50 milliseconds between, timing each read by `System.nanoTime`: a breach is a `take` whose returned state starts at another instant than the end the `take` before it returned, which is a gap or an overlap, or an `interval_millis` longer than the time from before the first read to after the second, rounded down to whole milliseconds, or shorter than the time from after the first read to before the second, rounded down too (REQ-PAUSE-007, REQ-PAUSE-008). `testEachDurationLandsInExactlyOneInterval` runs eight threads that each add one duration of 1 millisecond 100000 times while another thread reads the table's row without pause, through the partition's `toRowIterator`, then reads once more: a breach is a sum of the counts or of the totals of all reads other than 800000 (REQ-PAUSE-010, problem 2). `testNoThreadAndNoTaskWhileNoReadRuns` makes three checks of its own on both classes, written after those of `JvmGarbageCollectorsRowsTest.testNoThreadNoTaskAndNoKeptValue`, `test/unit/org/chronitondb/virtual/JvmGarbageCollectorsRowsTest.java:196`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, whose helpers are private to that class and name its table: a breach is a thread left after reads made in a thread group of their own, a thread of the JVM other than the test's own whose stack holds a frame of either class while no read and no `add` of the test runs, or a class file that names `java/lang/Thread`, `java/util/Timer`, `java/util/concurrent/Executor`, `java/util/concurrent/ExecutorService`, `java/util/concurrent/ScheduledExecutorService`, `java/util/concurrent/Executors`, `java/util/concurrent/ForkJoinPool`, `java/util/concurrent/CompletableFuture` or `org/apache/cassandra/concurrent/`. The list leaves out `java/util/concurrent/atomic/`, which starts no thread and which `GcPauseInterval` uses (REQ-PAUSE-015). `testBuildingTheTableTakesNothing` builds the table on an interval with durations: a breach is a constructor that ends the interval (REQ-PAUSE-001). `testClassesReadNoSettingAndRegisterNoMBean` reads the class files of `GcPauseInterval` and `JvmGcPausesTable`, as `testNoThreadAndNoTaskWhileNoReadRuns` reads them: a breach is a class file that names a member of the fixed list of REQ-PAUSE-027: `DatabaseDescriptor`, `CassandraRelevantProperties`, `System.getProperty`, `Integer.getInteger`, `Long.getLong`, `Boolean.getBoolean`, `MBeanWrapper` or `ManagementFactory.getPlatformMBeanServer` (REQ-PAUSE-027). `Clock.Global`, which `GCInspector.State` reads, is initialised on a node by the listener's own state, the field `GCInspector.state` at line 137 of its file, before the table is read.
3. `org.chronitondb.virtual.JvmGcPausesListenerTest`, a unit test with no node, on the real listener. It calls `DatabaseDescriptor.daemonInitialization()` once before its tests, which the listener needs for its thresholds and its rescheduled deletions, and builds a `GCInspector`. The line builds and tests on Java 17 only (`build.xml`, line 48), whose test JVM runs G1 (line 270) and passes neither `-XX:+DisableExplicitGC` nor `-XX:+ExplicitGCInvokesConcurrent`, so `System.gc()` runs a full collection of `G1 Old Generation`, which the listener treats as partly concurrent. `G1 Young Generation` is the collector it does not. The class runs with Byteman, `BMUnitRunner`, as stock unit tests such as `SchemaKeyspaceTest` do, with one rule that counts the calls of `StatusLogger.log` and returns from it without its work, and one that counts the calls of `LifecycleTransaction.rescheduleFailedDeletions`, so the status log of Apache Cassandra never runs in that JVM. The test makes each collect, the first by `System.gc()` and the second by allocating until its collection count grows, takes the last collection each reports, `com.sun.management.GarbageCollectorMXBean.getLastGcInfo`, and builds from it a notification in the JVM's own form, `new GarbageCollectionNotificationInfo(name, action, cause, gcInfo).toCompositeData(null)` as its user data, which it hands to `GCInspector.handleNotification`. Nothing else feeds that listener or, in that JVM, the interval. `testTableCountsWhatGcstatsCounts`: after both are reset, a breach is a count, total or largest of a read of the table that differs from what `GCInspector.getAndResetStats` returns for the same notifications (REQ-PAUSE-009, problem 2). `testReadOfTheTableLeavesGcstatsAsItIs`: after notifications, a read of the table, and more notifications, a breach is a `getAndResetStats` that does not count every notification since its own reset (REQ-PAUSE-013, problem 6). `testGcstatsLeavesTheTableAsItIs`: the same the other way round, a breach is a read of the table that does not count every notification since the last read of the table (REQ-PAUSE-013). `testGcstatsCountsEachNotificationAsBefore` hands three notifications of the collector that the listener does not treat as partly concurrent and computes, from their durations and from the memory before and after each, what the listener of Apache Cassandra adds: a breach is a `getAndResetStats` whose largest, total, sum of squares, bytes reclaimed or count differs from those values (REQ-PAUSE-029). `testListenerLogsEachCollectionAsBefore` sets the level of the listener's logger to TRACE with an appender of the test: a breach is a notification after which the appender holds no line that starts with the collector's name and ` GC in ` and the duration (REQ-PAUSE-030). With the log threshold and then the warning threshold set below the duration, by `setGcLogThresholdInMs` and `setGcWarnThresholdInMs`, it checks the line at INFO and then at WARN: a breach is a line at another level. `testListenerTriggersTheStatusLogAsBefore`: a breach is a notification of a duration above `getStatusThresholdInMs` after which the Byteman count of `StatusLogger.log` did not grow, or one of a duration at or below it after which the count grew (REQ-PAUSE-037). `testListenerReschedulesTheDeletionsAsBefore`: a breach is a notification of the old generation collector after which the count of `rescheduleFailedDeletions` did not grow, or one of the young generation collector after which it grew (REQ-PAUSE-038).
4. `org.chronitondb.virtual.JvmGcPausesPermissionsTest`, a unit test on a node with authentication and authorisation on. `testReadNeedsTheGrantsOfATableOfSystemViews`: a breach is a role that reads the table with no grant, with a grant on all keyspaces or with a grant on another table of `system_views`, or a role that cannot read it with a grant on the table or on `system_views` (REQ-PAUSE-016).
5. `org.chronitondb.virtual.JvmGcPausesPageTest`, a unit test that reads the reference page, `NEWS-chronitondb.txt` and the delta entry as text from the project root, and the columns from a node. `testPageNamesTheTableAndEachColumnWithItsTypeAndMeaning`: a breach is a column of the node that the page does not name with its type, a column of the page that the node does not have, or a column whose meaning on the page is empty (REQ-PAUSE-020, problem 7). `testExampleStatementsRunAndTheSampleShowsTheColumnsInTheirOrder` runs each `SELECT` of the page's Example section on the node and compares the sample's header with a read: a breach is a statement the node refuses, or a header with other columns or another order (problem 7). `testPageSaysEveryReaderSharesTheInterval`, `testPageSaysAFilteredReadEndsTheInterval` and `testPageSaysTheTableCountsWhatGcstatsCounts`: a breach is a page without the sentence each names in [section 13](#13-documentation), found by its fixed words in the skeleton (REQ-PAUSE-021, REQ-PAUSE-022, REQ-PAUSE-023). `testPageSaysWhatANodeWithoutTheTableAnswers`: a breach is a page without `table jvm_gc_pauses does not exist` (REQ-PAUSE-024). `testPageSaysWhatTheTableShowsWhereTheListenerDidNotStart`: a breach is a page without `Unable to start GCInspector (currently only supported on the Sun JVM)` and the sentence that the table then shows 0 pauses (REQ-PAUSE-031). `testPageSaysTheFirstIntervalLeavesOutCollectionsBeforeTheListener`, `testPageSaysTheFirstCollectionOfAPartlyConcurrentCollectorCanShowItsWholeTime`, `testPageSaysARestartStartsANewInterval`, `testPageSaysALaterPageEndsNothing` and `testPageSaysALostAnswerEndsTheInterval`: a breach is a page without the sentence each names in [section 13](#13-documentation), found by its fixed words in the skeleton (REQ-PAUSE-032, REQ-PAUSE-033, REQ-PAUSE-034, REQ-PAUSE-035, REQ-PAUSE-036). `testPageNamesTheStepForMovingBack` and `testNewsNamesTheStepForMovingBack`: a breach is a file without `LIST ALL PERMISSIONS ON system_views.jvm_gc_pauses NORECURSIVE` and `REVOKE ALL PERMISSIONS ON system_views.jvm_gc_pauses FROM` (REQ-PAUSE-025, REQ-PAUSE-026). `testDeltaEntryNamesTheHooksAndTheListing`: a breach is a delta entry without `GCInspector.java`, `SystemViewsKeyspace.java`, `GcPauseInterval`, `JvmGcPausesTable`, `GCInspector.State`, `GCInspector.addToState`, `GCInspector.swapState`, `system_virtual_schema.tables` or `system_virtual_schema.columns` (REQ-PAUSE-028).
6. `org.chronitondb.virtual.test.JvmGcPausesNodesTest`, an in-JVM distributed test on two nodes, through the Java driver, each session bound to one node. `testEachNodeAnswersThroughTheDriver` reads the table on each node as a simple and as a prepared statement and at a page size of one, and reads `DESCRIBE` and the driver's schema metadata: a breach is a node that does not answer, a second row, or a definition that differs between the nodes (REQ-PAUSE-001, REQ-PAUSE-002, REQ-PAUSE-003). `testDurationsGivenToOneNodeShowOnThatNodeOnly` adds durations to the interval of node 1 on that node and reads both: a breach is the durations on node 2, or node 1 without them (REQ-PAUSE-014). `testPagedReadOnANodeEndsTheIntervalOnce` repeats the paged case of test 1 through the driver: a breach is the same. `testARealCollectionReachesTheRow` runs the real listener on node 1 with real collections. An in-JVM node registers no listener, and its `MBeanWrapper` lists no collector of the JVM: without the JMX feature it is a `NoOpMBeanWrapper`, `MBeanWrapper.getMBeanWrapper`, `src/java/org/apache/cassandra/utils/MBeanWrapper.java:61`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, at line 73, and with it an `InstanceMBeanWrapper` on a new MBean server, at line 231. So, inside node 1, the test sets the delegate of the node's `MBeanWrapper.instance` to a `MBeanWrapper.PlatformMBeanWrapper`, as `IsolatedJmx.startJmx`, `test/distributed/org/apache/cassandra/distributed/impl/IsolatedJmx.java:72`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, sets its own wrapper at line 88, builds a `GCInspector` and adds it as the listener of each collector of the platform MBean server, as `GCInspector.register` does at lines 163 to 169 of its file, and keeps it to remove it and its MBean when the test ends. It reads the table on node 1 to start an interval and resets the listener's state by `getAndResetStats` on that `GCInspector`, then runs `System.gc()` inside node 1 until a collector's count grows, as `JvmViewsOnTheRealJvmTest.collectUntilACountGrows` does. The notifications reach the listener on a thread of the JVM, so the test then reads the table on node 1, and calls `getAndResetStats`, until the sum of what each gave holds a collection or 60 seconds pass. A breach is a table or a listener state that holds no collection within that time, which shows that a real collection did not reach the row or that the listener's state no longer counts it, or a row of node 2, whose node has no listener, with a `pause_count` other than 0 (REQ-PAUSE-009, REQ-PAUSE-014, REQ-PAUSE-029). In-JVM `nodetool gcstats` cannot show it, since the probe of an in-JVM node builds a `GCInspector` of its own that no collector feeds: `InternalNodeProbe.connect`, `test/distributed/org/apache/cassandra/distributed/mock/nodetool/InternalNodeProbe.java:61`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, at line 79. The Python test below runs `nodetool gcstats` on real nodes. `testConcurrentReadersSplitTheDurationsExactly` reads the table on node 1 to start an interval, then runs inside node 1 a thread that adds a duration of 1 millisecond to the node's interval 100000 times, while four driver clients, each with a session of its own bound to node 1, read the table without pause until that thread ends, and then reads once more. A breach is a sum of the `pause_count` of every read of every client and of the last read other than 100000, or such a sum of `total_pause_millis` other than 100000, which shows a duration lost or counted twice when reads and additions meet (REQ-PAUSE-010). `testRefusalsAndReadsThatLeaveTheRowOutOnEachNode`, on each node through a session bound to it, sends an insert, an update, a delete and a truncation, each as a simple and as a prepared statement, then reads the key `local` to start an interval, adds durations to that node's interval on that node, reads another key, and reads the key `local` again. A breach is a statement that is accepted, a refusal with another text than the two of Apache Cassandra, a row for the other key, or a last read that does not show every duration added, which shows that the read of the other key ended the interval (REQ-PAUSE-011, REQ-PAUSE-012, REQ-PAUSE-017).
7. `org.chronitondb.virtual.test.JvmGcPausesAuthTest`, an in-JVM distributed test on two nodes with `PasswordAuthenticator` and `CassandraAuthorizer`. `testGrantsAndRefusalsOnEachNode`: a breach is the same as in test 4, on either node, or a `GRANT` or a `REVOKE` on the table by name that fails (REQ-PAUSE-016). `testTheStepForMovingBackRemovesEveryGrantOnTheTable` grants a role `SELECT` on the table and runs the two statements of the step as a superuser: a breach is a listing that does not show the role before the `REVOKE`, a statement that fails, or a listing that still shows it after (REQ-PAUSE-025, problem 8).
8. `org.chronitondb.virtual.upgrade.JvmGcPausesUpgradeTest`, an in-JVM upgrade test on two nodes, from Apache Cassandra 5.0.9, the release that `JvmViewsUpgradeTest` starts from, to the change and back. `testTableOnEachNodeThroughUpgradeAndRollback`: a breach is a node of 5.0.9 that answers a read of the table with anything but `table jvm_gc_pauses does not exist`, a node of the change that does not answer, a mixed cluster that fails a read or a write of a user table, or a row of a user table that is not read back after the rollback (REQ-PAUSE-024, problem 8).
9. `test/distributed/org/chronitondb/virtual/python/jvm_gc_pauses_test.py`, a Python distributed test on two real node processes on one host, which [testing.md](../../process/testing.md#test-depth) asks for where `cqlsh`, `nodetool` and real processes are concerned. It is no class, so it stands in no list below, and the Planned file list names it. `test_cqlsh_reads_and_describes_the_table_on_each_node`: a breach is a `cqlsh` read or a `DESCRIBE` that fails on a node (REQ-PAUSE-001). `test_a_read_of_the_table_leaves_the_gcstats_interval`: it runs `nodetool gcstats`, waits ten seconds, reads the table, and runs `nodetool gcstats` again: a breach is an `Interval (ms)` of the second run below 10000 (REQ-PAUSE-013). `test_gcstats_leaves_the_interval_of_the_table`: the same the other way round, a breach is an `interval_millis` below 10000. `test_a_real_collection_reaches_the_table_and_gcstats`: on one node, whose own listener the JVM feeds, it reads the table, runs `nodetool gcstats`, writes rows to a table of the test on that node until a run of `nodetool gcstats` shows `Collections` above 0 or 120 seconds pass, and then reads the table. The interval of the table then holds that of the last `nodetool gcstats` run, which started after the first read and ended before the last one. A breach is no collection within that time, or a last read whose `pause_count`, `total_pause_millis` or `max_pause_millis` is below the `Collections`, `Total GC Elapsed (ms)` or `Max GC Elapsed (ms)` of that run (REQ-PAUSE-009, REQ-PAUSE-029). `test_a_restarted_node_starts_a_new_interval`: it notes the time before it sends the command that stops the node, and a breach is an `interval_millis` of the first read after the node starts again that is longer than the time since that note, which shows the behaviour the page states for REQ-PAUSE-034.

The code review reads what no test shows: that the hook is the one added line, the last statement of the listener's branch, and passes `duration` as it is, and that the refactor changes no statement of the listener but the visibility of `GCInspector.State` and the move of the loop and of the swap.

The parity suite does not exist on this line yet. Until it exists, the stock suites named below pass unchanged, as exit criterion 4 of [testing.md](../../process/testing.md#exit-criteria) says.

### Tests for this change

org.chronitondb.virtual.JvmGcPausesTableTest
org.chronitondb.virtual.JvmGcPausesRowsTest
org.chronitondb.virtual.JvmGcPausesListenerTest
org.chronitondb.virtual.JvmGcPausesPermissionsTest
org.chronitondb.virtual.JvmGcPausesPageTest
org.chronitondb.virtual.test.JvmGcPausesNodesTest
org.chronitondb.virtual.test.JvmGcPausesAuthTest
org.chronitondb.virtual.upgrade.JvmGcPausesUpgradeTest
org.chronitondb.virtual.JvmMemoryPoolsTableTest
org.chronitondb.virtual.JvmGarbageCollectorsTableTest
org.chronitondb.virtual.test.JvmViewsDriverTest
org.chronitondb.virtual.test.JvmViewsOnTheRealJvmTest

### Existing suites at risk

org.chronitondb.virtual.JvmMemoryPoolsTableTest
org.chronitondb.virtual.JvmGarbageCollectorsTableTest
org.chronitondb.virtual.test.JvmViewsDriverTest
org.chronitondb.virtual.test.JvmViewsStandInBeansTest
org.chronitondb.virtual.test.JvmViewsRestartTest
org.chronitondb.virtual.test.JvmViewsOnTheRealJvmTest
org.chronitondb.virtual.upgrade.JvmViewsUpgradeTest
org.apache.cassandra.service.GCInspectorTest
org.apache.cassandra.cql3.statements.DescribeStatementTest
org.apache.cassandra.auth.GrantAndRevokeTest

### Apache Cassandra suites run unchanged

org.apache.cassandra.service.GCInspectorTest
org.apache.cassandra.cql3.statements.DescribeStatementTest
org.apache.cassandra.auth.GrantAndRevokeTest
org.apache.cassandra.db.virtual.SettingsTableTest
org.apache.cassandra.db.virtual.GossipInfoTableTest
org.apache.cassandra.distributed.test.VirtualTableLogsTest

### Tracing test

does not apply, because a read of the table takes no decision and no fallback and adds no step of its own to a request, so the change adds no trace event and Apache Cassandra's tracing of the read is unchanged

### Formats and configurations

no

## 15. Not covered and follow-ups

1. **A cluster wide view.** The table shows the node that is read. One statement that lists the pauses of every node is not part of this item: DEC-PAUSE-0001 chose a table each node answers for itself.
2. **An interval for each reader.** Every reader shares one interval (DEC-PAUSE-0001). Totals since the start of the node, which each tool could subtract for its own interval, are not part of this item.
3. **Concurrent cycles of ZGC and Shenandoah.** DEC-PAUSE-0001 counts them as Apache Cassandra does. CASSANDRA-17751 is open on this in Apache Cassandra.
4. **A switch.** Section 2 gives none. A switch would need the project's own configuration file, which no line has yet ([PRINCIPLE-026](../../process/principles.md#principle-026)).
5. **The JVM runtime table.** Its record is merged and its code is not on the line yet, and no open pull request brings it, so the Shared with open items table has no row for it. Its code item adds a line to `SystemViewsKeyspace.java` and to the three merged tests of section 14 too, so whichever merges second adds its line beside the other's.

No fault and no gap in Apache Cassandra's code was met on the way.

## New terms

1. **Interval.** The time from one read of the table that selects its row to the next, or from when the node builds the table at its start to the first such read. In code `GcPauseInterval`, in CQL the column `interval_millis`, in the docs "interval".
2. **Read.** One read command that a node runs on the table: a statement by key, by a list of keys or over all rows that is fetched in one page is one read, and a statement fetched in several pages makes one read for each page. Only a read whose key, range and clustering filter select the row builds it.
3. **Pause.** One collection that the listener counts, with the duration it computes, as `nodetool gcstats` counts it. In CQL the columns `pause_count`, `total_pause_millis` and `max_pause_millis`, in the docs "pause".

## Where problems could occur

Worst case first.

1. **A node does not start.** Every node of a release with the table exits during its start if the constructor or the static initialiser of `JvmGcPausesTable` or `GcPauseInterval` throws, since the node builds the tables of `system_views` once at startup: `CassandraDaemon.setupVirtualKeyspaces`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:534`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, registers `SystemViewsKeyspace.instance` at line 537. An import from Apache Cassandra that adds a table named `jvm_gc_pauses` to `system_views` stops the start the same way, since a keyspace refuses two tables of one name.
2. **The listener stops doing its work.** If the hook threw, the rest of `handleNotification` would not run for that collection: the log line of a long pause, the status log and the rescheduled deletions after an old generation collection. It would come from a fault in `GcPauseInterval.add`.
3. **The table shows a wrong value.** An operator reads a count, a total, a largest or an interval that is not what the listener counted for that interval: a pause lost or counted twice when a read and a collection meet, the values of another node, or a value in another unit. An operator could then miss a node that pauses long, or chase one that does not. It would come from `GcPauseInterval` or from the hook.
4. **A paged read loses an interval.** A read that returns nothing still ends the interval, so the pauses of the interval it ended are shown to nobody. It would come from a table that takes the interval before it knows that the read selects the row.
5. **Readers take pauses from each other.** Two tools that read the table on one node each see only the pauses since the other's last read, and a read whose filter leaves the row out shows nothing and ends the interval. This is how the design works (DEC-PAUSE-0001, DEC-PAUSE-0004), and an operator who does not know it reads the numbers wrong.
6. **`nodetool gcstats` changes.** An operator sees shorter intervals or fewer collections in `nodetool gcstats` once a tool reads the table. It would come from a table that reads or resets the listener's state.
7. **The reference page names the table or a column wrongly.** An operator copies a statement from the page and it fails, or reads a column for something else.
8. **A read is refused during a rolling upgrade, or a grant cannot be revoked after moving back.** A tool whose driver sends the read to a node without the table sees `table jvm_gc_pauses does not exist` until every node has it, and a grant not revoked before moving back stays in the auth tables.
9. **The feature does work when nobody reads it.** An operator sees a thread or a task of the feature on a node.
10. **An operator misreads a row the table cannot count in full.** The first row after a start leaves out the collections made before the listener was registered, the interval that holds the first collection of a partly concurrent collector after a start can show that collector's whole time as one pause, and a node whose listener did not start shows 0 pauses like a node with no pause. This is how the design works (DEC-PAUSE-0004), and an operator who does not know it reads the numbers wrong.

### Test plan

1. Problem 1: `JvmGcPausesTableTest.testNodeHoldsTheTableAndAnswersARead` starts a node with the table and reads it, and `JvmGcPausesRowsTest.testBuildingTheTableTakesNothing` builds the table. Every test that starts a node catches a name that an import brings twice. These tests run in the developer's test run before each commit, in the tester's run, in the tests of the changed areas on the pull request, and in the full test suites before an import merges and before a release candidate is promoted ([testing.md](../../process/testing.md#when-each-test-runs)).
2. Problem 2: every test of `JvmGcPausesListenerTest` calls the real `handleNotification` with the hook in place. The method catches nothing, so a hook that throws fails each of those tests, and `testGcstatsCountsEachNotificationAsBefore`, `testListenerLogsEachCollectionAsBefore`, `testListenerTriggersTheStatusLogAsBefore` and `testListenerReschedulesTheDeletionsAsBefore` show the state, the log line, the status log and the rescheduled deletions of each collection as Apache Cassandra has them. The hook is the last statement of the branch, so nothing of the listener follows it. The code review reads that `add` calls nothing but `addToState`. `GCInspectorTest` runs unchanged.
3. Problem 3: `JvmGcPausesRowsTest.testRowShowsTheDurationsAdded`, `testIntervalMillisAndTheNextIntervalMeet` and `testEachDurationLandsInExactlyOneInterval`, `JvmGcPausesListenerTest.testTableCountsWhatGcstatsCounts`, and `JvmGcPausesNodesTest.testDurationsGivenToOneNodeShowOnThatNodeOnly`, `testConcurrentReadersSplitTheDurationsExactly` and `testARealCollectionReachesTheRow`.
4. Problem 4: `JvmGcPausesTableTest.testPagedReadEndsTheIntervalOnce` and `testReadOfAnotherKeyGivesNoRowAndEndsNothing`, and `JvmGcPausesNodesTest.testPagedReadOnANodeEndsTheIntervalOnce`.
5. Problem 5: no test can make an operator read the page. `JvmGcPausesPageTest` finds the sentences on the shared interval and on a filtered read, and `JvmGcPausesTableTest.testFilterThatLeavesTheRowOutStillEndsTheInterval` shows the filtered read does what the page says. The review of the page reads both sentences.
6. Problem 6: `JvmGcPausesListenerTest.testReadOfTheTableLeavesGcstatsAsItIs` and `testGcstatsLeavesTheTableAsItIs`, and the two Python tests that run `nodetool gcstats` beside the table on a real node.
7. Problem 7: `JvmGcPausesPageTest.testPageNamesTheTableAndEachColumnWithItsTypeAndMeaning` and `testExampleStatementsRunAndTheSampleShowsTheColumnsInTheirOrder`.
8. Problem 8: `JvmGcPausesUpgradeTest` shows the refusal on a node without the table, `JvmGcPausesPageTest.testPageSaysWhatANodeWithoutTheTableAnswers` shows the page states it, and `JvmGcPausesAuthTest.testTheStepForMovingBackRemovesEveryGrantOnTheTable` runs the step.
9. Problem 9: `JvmGcPausesRowsTest.testNoThreadAndNoTaskWhileNoReadRuns`, and the code review of both classes.
10. Problem 10: no test can make an operator read the page. `JvmGcPausesPageTest` finds the sentences on a listener that did not start, on the first interval and on a restart, and the Python test `test_a_restarted_node_starts_a_new_interval` shows a restart starts a new interval on a real node. The review of the page reads the sentences.

## Planned file list

```
src/java/org/chronitondb/virtual/JvmGcPausesTable.java new
src/java/org/chronitondb/virtual/GcPauseInterval.java new
src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java stock
src/java/org/apache/cassandra/service/GCInspector.java stock
test/unit/org/chronitondb/virtual/JvmGcPausesTableTest.java test
test/unit/org/chronitondb/virtual/JvmGcPausesRowsTest.java test
test/unit/org/chronitondb/virtual/JvmGcPausesListenerTest.java test
test/unit/org/chronitondb/virtual/JvmGcPausesPermissionsTest.java test
test/unit/org/chronitondb/virtual/JvmGcPausesPageTest.java test
test/distributed/org/chronitondb/virtual/test/JvmGcPausesNodesTest.java test
test/distributed/org/chronitondb/virtual/test/JvmGcPausesAuthTest.java test
test/distributed/org/chronitondb/virtual/upgrade/JvmGcPausesUpgradeTest.java test
test/distributed/org/chronitondb/virtual/python/jvm_gc_pauses_test.py test
test/unit/org/chronitondb/virtual/JvmMemoryPoolsTableTest.java test
test/unit/org/chronitondb/virtual/JvmGarbageCollectorsTableTest.java test
test/distributed/org/chronitondb/virtual/test/JvmViewsDriverTest.java test
test/unit/org/chronitondb/virtual/microbench/JvmGcPausesBench.java test
docs/reference/virtual-tables/jvm-gc-pauses.md new
docs/delta/gc-pauses-view.md new
docs/delta/README.md edit
NEWS-chronitondb.txt edit
```

The three merged test files of the project are listed for the one line each gains, which section 14 names. The benchmark of section 7 lies with the unit tests of the project, under waiver 2. The coverage file and the page skeleton next to this record are not in the list: they change only with this record.

### Shared with open items

None.

### Waivers

1. [testing.md, Scenarios](../../process/testing.md#scenarios), item 6: the designer writes the scenarios of a feature item in the design record's pull request, tagged `@wip`. Waived because nothing that runs a scenario exists on this line: [testing.md, Test levels](../../process/testing.md#test-levels) says that the scenario module `test/bdd/` and its shared step library are not built yet, and the test framework they need is a dependency that only an item of its own adds ([PRINCIPLE-049](../../process/principles.md#principle-049)). A scenario written now could not fail before the code and pass after it. Every requirement is proven instead by a JUnit test with one row in `ac-coverage.md` ([PRINCIPLE-063](../../process/principles.md#principle-063)). The maintainers approve the waiver with this record.
2. [testing.md, Test levels](../../process/testing.md#test-levels), the row Benchmarks, and [conventions.md, Where things live](../../process/conventions.md#where-things-live), the row ChronitonDB tests. The first puts benchmarks under `test/microbench/`, and the second puts the tests of the project in the same packages as the code they test. The benchmark `JvmGcPausesBench` lies under `test/unit/org/chronitondb/`, in the package `org.chronitondb.virtual.microbench`, as the benchmark of the compaction timing record lies. Waived because no place for the file meets both rows and the build: the build selects a benchmark by the word `microbench` in its package, and under `test/microbench/` the checks of the project would read the file as one of Apache Cassandra. Where the file lies, the command of section 7 builds and runs it, and no test run takes it, because the name of its class does not end in `Test`. The maintainers approve the waiver with this record.

## Requirement quality checklist (ISO/IEC/IEEE 29148)

Every requirement was checked against these seven qualities before the reviews. The reviewer judges against the same list.

1. **Necessary:** it traces to an acceptance criterion, a named risk, a decision record or a principle by its id. Removing it would lose something the issue asks for.
2. **Unambiguous:** it has one reading. No "large" without a number and a unit, and no "fast", "quickly" or "efficient" without a number or the mechanism that makes it so.
3. **Singular:** one requirement, one BCP 14 key word, one EARS shape. Two requirements joined by "and" are split into two ids.
4. **Verifiable:** a scenario, test or benchmark can prove it, and a scenario tag or `ac-coverage.md` names it. A requirement that needs tests at two levels keeps one id and names both tests.
5. **Feasible:** the mechanism exists in the tree or in this design, cited with the project, branch and commit, the symbol, and the file and line.
6. **Consistent:** it contradicts no other requirement, no decision record and no principle.
7. **Traceable:** it has an id, a source, and a scenario tag or exactly one coverage row.

A requirement that fits none of the five EARS shapes is rewritten until it fits one.

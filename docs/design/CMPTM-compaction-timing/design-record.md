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

# Design: #220 Let operators monitor how long compactions take through metrics

| Field | Value |
|---|---|
| Title | Let operators monitor how long compactions take through metrics |
| Document type | Specification and description at item level (ISO/IEC/IEEE 15289) |
| Status | Draft |
| Version | 1 |
| Author | Designer: chronitondb-agent |
| Approver | The maintainer who merges the pull request |
| References | Issue #220. Line `chronitondb-sandbox`. Apache base commit `76550e931481e965ae3283d8cf4a59c320d74c55` (Apache Cassandra `cassandra-5.0`). No feature spec and no plan: the one-item path. Decision records [DEC-CMPTM-0001](decisions/DEC-CMPTM-0001-compaction-time-is-measured-for-each-run-of-a-compaction-task-that-completes.md), [DEC-CMPTM-0002](decisions/DEC-CMPTM-0002-compaction-time-is-a-timer-in-microseconds-with-a-counter-of-total-time.md), [DEC-CMPTM-0003](decisions/DEC-CMPTM-0003-an-index-table-has-compaction-time-metrics-of-its-own.md), [DEC-CMPTM-0004](decisions/DEC-CMPTM-0004-the-compaction-time-metrics-have-no-switch-and-no-setting.md), [DEC-CMPTM-0005](decisions/DEC-CMPTM-0005-a-compaction-time-outside-the-range-of-the-metrics-is-brought-into-range.md), [DEC-CMPTM-0006](decisions/DEC-CMPTM-0006-two-stores-of-one-table-share-their-compaction-time-metrics.md) and [DEC-CMPTM-0007](decisions/DEC-CMPTM-0007-table-metrics-registered-before-a-failed-build-of-a-table-store-stay.md). The coverage file [ac-coverage.md](ac-coverage.md) and the page skeleton [page-compaction-timing.md](page-compaction-timing.md). |
| Areas | observability, storage |
| Risk | Critical: the change touches compaction, an area of the Critical floor of [classification.md](../../process/classification.md#the-critical-floor). It adds one statement to `CompactionTask.runMayThrow`, in a file under `src/java/org/apache/cassandra/db/compaction/`, a path of that floor. The worst Bug Category the change could cause if it were wrong is Availability, a node that does not start because it cannot build a table store, which the class table of [classification.md](../../process/classification.md#risk) rates Critical as well. Problems 1 and 2 of [Where problems could occur](#where-problems-could-occur) name both with their tests. The issue carries `risk:critical`. |
| Size | Normal: one class of the project, one import, one field and two statements in a file of Apache Cassandra, one statement in another, two methods split in two in a third, names that are kept for the line once shipped, and tests at three levels. |
| Reach | One area: compaction as an operator watches it. Code of the project in the new package `org.chronitondb.metrics`, one field with its two statements and two methods split in two in `org.apache.cassandra.metrics`, and one statement in `org.apache.cassandra.db.compaction`. |
| Touches | public interface (jmx mbeans (including metrics)), shared state (the timer and the counter of the node, which every compaction thread updates, and those of each table), new feature or switch, compaction |
| Exceptions | None |

Revision history, one row for each version:

| Version | Date | Change | Decision record |
|---|---|---|---|
| 1 | 2026-12-16 | First version | DEC-CMPTM-0001, DEC-CMPTM-0002, DEC-CMPTM-0003, DEC-CMPTM-0004, DEC-CMPTM-0005, DEC-CMPTM-0006, DEC-CMPTM-0007 |

Full history in git: [commits of this file](https://github.com/chronitonlabs/chronitondb/commits/chronitondb-sandbox/docs/design/CMPTM-compaction-timing/design-record.md)

Location: `docs/design/CMPTM-compaction-timing/`, the directory of the fork feature with the key `CMPTM`, which this record proposes and the merge of its pull request reserves ([feature keys](../../process/additive.md#feature-keys-and-requirement-ids)), with the coverage file `ac-coverage.md` next to it. Every section is filled, or says "does not apply, because" with the reason.

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

A rule of the project is cited by its id from [principles.md](../../process/principles.md), as a link to its entry. This document cites nothing that a reader of the repository cannot open.

The Risk, Size and Reach rows are the item's class, as [classification.md](../../process/classification.md) defines it, and match the issue's `risk:critical`, `size:normal` and `reach:one-area` labels. The issue also carries `kind:additive`, so the item is a fork feature that fits one item. It has no feature spec and no plan. Its requirements carry the ids `REQ-CMPTM-nnn`, and [section 3](#3-apache-cassandra-behaviour-preservation) states the feature class.

The words of this record:

1. "A table store" is the object of the class `ColumnFamilyStore` that a node builds for each table it holds. A materialized view and an index table have a table store each.
2. "An index table" is a table store for which `ColumnFamilyStore.isIndex` is true. It is the table in which a secondary index of the kind `legacy_local_table`, the class `CassandraIndex`, keeps its entries. A storage attached index and a SASI index have no index table. Its name is the name of the base table, a dot and the name of the index, written `<table>.<index>`.
3. "A compaction task" is a task that runs the method `CompactionTask.runMayThrow`, `src/java/org/apache/cassandra/db/compaction/CompactionTask.java:123`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. A run of it "completes" when it has run the statement at line 299 of that method, which adds the bytes the run wrote to the counter `CompactionBytesWritten` of its table and is the last statement of Apache Cassandra in the method. "A timed compaction" is a run of a compaction task that completes. [Section 1](#1-problem-acceptance-criteria-and-requirements) says which kinds of work that covers.
4. "The measured time" of a run of a compaction task is the number of nanoseconds that the task itself measures, from the moment it starts to read its sstables to the moment its new sstables are finished. "The duration" of a timed compaction is its measured time, or zero where the measured time is below zero. "The timer value" of a timed compaction is its duration, or 18,165,375,903,306 microseconds where the duration is longer than that.
5. "The node metrics" are the timer and the counter of the node. "The table metrics" of a table store are the timer and the counter of that store. "The metrics of the feature" are all of them.
6. "The registry" is the object `CassandraMetricsRegistry.Metrics`, in which Apache Cassandra keeps every metric of a node and from which a metrics reporter an operator configured reads.
7. "Problem n" is item n of [Where problems could occur](#where-problems-could-occur), and "the reference page" is `docs/reference/compaction-timing.md` of [section 13](#13-documentation).

Every claim about the code of the line was read in ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. The files of Apache Cassandra that this record cites are the same there as in the base of the line, Apache Cassandra cassandra-5.0 at `76550e931481`: the line changes none of them. [Section 4](#4-prior-art-reviewed) says what Apache Cassandra holds now.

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

An operator cannot read from the metrics of a node how long its compactions take. A compaction task measures its own duration, but the only place that shows it is the line the task logs at INFO when it ends: `CompactionTask.runMayThrow`, `src/java/org/apache/cassandra/db/compaction/CompactionTask.java:259`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, for the duration, and lines 275 to 290 of the same method for the log line. The row the task writes to `system.compaction_history` holds the time the compaction ended, the bytes read and written and the rows merged, and no duration: the columns of the table are defined in `SystemKeyspace.CompactionHistory`, `src/java/org/apache/cassandra/db/SystemKeyspace.java:321` to `331`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. So a table whose compactions grow slow shows only to an operator who reads the log one compaction at a time, and no alert can be set on it.

The acceptance criteria, from the issue: "Let operators read from each node's metrics how long its compactions take, for the whole node and for each table."

1. An operator reads from the metrics of a node how long the compactions of the whole node take.
2. An operator reads from the metrics of a node how long the compactions of each table take.

What the change does. The node keeps a timer named `CompactionTime` and a counter named `CompactionTotalTime` for itself and for each table store, in the JMX domain `org.chronitondb.metrics`. At the end of each timed compaction the node updates the timer of the node and the timer of the store that was compacted with the timer value, and raises the counter beside each of the two by the whole microseconds of the duration. No metric of another table store changes. The table metrics are made when the node builds the table store and are removed when the node releases the metrics that Apache Cassandra keeps for that store.

Which work is timed ([DEC-CMPTM-0001](decisions/DEC-CMPTM-0001-compaction-time-is-measured-for-each-run-of-a-compaction-task-that-completes.md)). Each run of the method of a compaction task, `CompactionTask.runMayThrow`, that completes is a timed compaction, whatever started the task: the second hook of [section 3](#3-apache-cassandra-behaviour-preservation) has no condition on the kind of work. In a node, eight statements run a compaction task, and each stands for one kind of work:

1. A background compaction under each compaction strategy of Apache Cassandra, the tombstone compaction of one sstable among them: `CompactionManager.BackgroundCompactionCandidate.run`, `src/java/org/apache/cassandra/db/compaction/CompactionManager.java:374`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
2. The upgrade of an sstable that a node starts by itself where the setting `automatic_sstable_upgrade` is on: `CompactionManager.BackgroundCompactionCandidate.maybeRunUpgradeTask`, `src/java/org/apache/cassandra/db/compaction/CompactionManager.java:396`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. The task is a compaction task of the strategy of the table: `CompactionStrategyManager.findUpgradeSSTableTask`, `src/java/org/apache/cassandra/db/compaction/CompactionStrategyManager.java:265`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
3. A major compaction, as `nodetool compact` starts it: `CompactionManager.submitMaximal`, `src/java/org/apache/cassandra/db/compaction/CompactionManager.java:1018`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
4. A compaction of the sstables of a token range or of given partitions, as `nodetool compact` with a token range or with `--partition` and `nodetool forcecompact` start it: `CompactionManager.forceCompaction`, `src/java/org/apache/cassandra/db/compaction/CompactionManager.java:1065`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
5. A user defined compaction, as `nodetool compact --user-defined` starts it: `CompactionManager.submitUserDefined`, `src/java/org/apache/cassandra/db/compaction/CompactionManager.java:1276`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
6. The work of `nodetool upgradesstables` and of `nodetool recompress_sstables`: `CompactionManager.performSSTableRewrite`, `src/java/org/apache/cassandra/db/compaction/CompactionManager.java:612`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. Both commands reach that method through one method of the storage service: `StorageService.rewriteSSTables`, `src/java/org/apache/cassandra/service/StorageService.java:4259`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
7. The work of `nodetool garbagecollect`: `CompactionManager.performGarbageCollection`, `src/java/org/apache/cassandra/db/compaction/CompactionManager.java:741`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
8. The work of `nodetool relocatesstables`: `CompactionManager.relocateSSTables`, `src/java/org/apache/cassandra/db/compaction/CompactionManager.java:809`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.

A run does not complete, and is no timed compaction, in three cases: the task has no sstable to compact and the method returns at lines 129 to 130, the task runs offline in a tool and the method returns at lines 255 to 256, or the run fails or is stopped and the method ends with an exception before line 299. A run that throws after its new sstables are finished, in the write of its row to the compaction history or in a later statement up to line 299, has failed and is no timed compaction either: its new sstables stay, a row it has written stays in the compaction history, and no metric of the feature counts it, because a compaction that fails is not timed (DEC-CMPTM-0001). Every other kind of work of the compaction threads runs other code, so it is not timed: for example cleanup, scrub, verify, validation for repair, anticompaction, an index build, a view build, the move of one sstable to another level by `SingleSSTableLCSTask` and the move of sstables out of a finished repair by `PendingRepairManager.RepairFinishedCompactionTask`.

The compaction history. Before a run completes, the method writes one row for it to the table `system.compaction_history`, at line 272, and logs one line at INFO, at lines 275 to 290. For a run on the table `system.compaction_history` itself Apache Cassandra writes no row, because the row would cause the next compaction of that table: `SystemKeyspace.updateCompactionHistory`, `src/java/org/apache/cassandra/db/SystemKeyspace.java:636` to `638`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. Such a run logs its line and completes as on every other table, so it is a timed compaction too: the second hook of [section 3](#3-apache-cassandra-behaviour-preservation) has no condition on the table (DEC-CMPTM-0001). So each timed compaction of any other table has written one row to the compaction history, and the node metrics count the timed compactions of the table `system.compaction_history` beside those. The reference page says so (REQ-CMPTM-040).

The duration. The task reads the clock in `CompactionTask.runMayThrow`, `src/java/org/apache/cassandra/db/compaction/CompactionTask.java:179`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, before it starts to read its sstables, and again at line 259 of the same method, after its new sstables are finished at line 245. The difference, `durationInNano`, is the measured time of this record. It is the value the log line of the task prints in milliseconds. Both readings come from the clock of the node, `Clock.Global.nanoTime`, which the file imports at `src/java/org/apache/cassandra/db/compaction/CompactionTask.java:64`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. By default that clock is the time source of the JVM for elapsed time, `Clock.Default.nanoTime`, `src/java/org/apache/cassandra/utils/Clock.java:117`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. A node started with the system property `cassandra.clock` uses the clock class that the property names, `Clock.Global`, `src/java/org/apache/cassandra/utils/Clock.java:52` to `74`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, and with such a clock a task can measure a time below zero. Time a task waits before it runs is not part of the measured time.

The range ([DEC-CMPTM-0005](decisions/DEC-CMPTM-0005-a-compaction-time-outside-the-range-of-the-metrics-is-brought-into-range.md)). The feature brings a measured time into the range of its metrics before it records it. A measured time below zero counts as a duration of zero, in the timers and in the counters (REQ-CMPTM-036). A timer counts a duration of zero in the lowest bucket of its histogram, which holds the durations of up to one microsecond. The highest bucket of the histogram of a timer ends at 18,165,375,903,306 microseconds, which is 210 days. The timer value of a longer duration is 18,165,375,903,306 microseconds, so the compaction counts in that highest bucket and no value reaches the overflow bucket of a timer of the feature (REQ-CMPTM-037). A counter adds the whole microseconds of every duration, however long it is (REQ-CMPTM-008, REQ-CMPTM-010).

The form ([DEC-CMPTM-0002](decisions/DEC-CMPTM-0002-compaction-time-is-a-timer-in-microseconds-with-a-counter-of-total-time.md), [DEC-CMPTM-0003](decisions/DEC-CMPTM-0003-an-index-table-has-compaction-time-metrics-of-its-own.md)). The six names of the metrics, where `<keyspace>`, `<table>` and `<index>` stand for the names of the schema:

| Metric | Kind | Name of the MBean |
|---|---|---|
| Timer of the node | timer, microseconds | `org.chronitondb.metrics:type=CompactionTiming,name=CompactionTime` |
| Counter of the node | counter, microseconds | `org.chronitondb.metrics:type=CompactionTiming,name=CompactionTotalTime` |
| Timer of a table | timer, microseconds | `org.chronitondb.metrics:type=CompactionTiming,keyspace=<keyspace>,scope=<table>,name=CompactionTime` |
| Counter of a table | counter, microseconds | `org.chronitondb.metrics:type=CompactionTiming,keyspace=<keyspace>,scope=<table>,name=CompactionTotalTime` |
| Timer of an index table | timer, microseconds | `org.chronitondb.metrics:type=IndexCompactionTiming,keyspace=<keyspace>,scope=<table>.<index>,name=CompactionTime` |
| Counter of an index table | counter, microseconds | `org.chronitondb.metrics:type=IndexCompactionTiming,keyspace=<keyspace>,scope=<table>.<index>,name=CompactionTotalTime` |

One count of a timer is one timed compaction. A counter holds the sum of the durations of the same compactions, each cut to whole microseconds. The node metrics count the timed compactions of every table store of the node, the stores of the system keyspaces, of materialized views and of index tables among them. A compaction of an index table counts in the table metrics of the index table and in the node metrics, and not in the table metrics of its base table.

How the timer is built. A timer of the feature is an object of `SnapshottingTimer`, `SnapshottingTimer.SnapshottingTimer`, `src/java/org/apache/cassandra/metrics/SnapshottingTimer.java:29`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, over the reservoir that one method of Apache Cassandra builds, `CassandraMetricsRegistry.createReservoir`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:134`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. For a unit other than nanoseconds that method builds, at lines 139 to 145, a `ScalingReservoir` that turns nanoseconds into the unit, over a `DecayingEstimatedHistogramReservoir` with `LOW_BUCKET_COUNT`, 127 buckets. The method takes no number of buckets, and DEC-CMPTM-0002 decides 164, so the feature cannot call it as it is. The change gives the method a second form that takes the number of buckets, by a refactor that keeps what Apache Cassandra does, the third edit of [section 3](#3-apache-cassandra-behaviour-preservation). The feature calls the second form with microseconds and `DEFAULT_BUCKET_COUNT`, 164 buckets: `DecayingEstimatedHistogramReservoir.DEFAULT_BUCKET_COUNT`, `src/java/org/apache/cassandra/metrics/DecayingEstimatedHistogramReservoir.java:94`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. So the feature holds no copy of how Apache Cassandra builds a reservoir: the zero flag, the stripes and the scaling are the ones of that method, and the number of buckets is the one thing that differs. The timer is made and registered by the method that makes the timers of Apache Cassandra, `CassandraMetricsRegistry.timer`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:120`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. That method builds a `SnapshottingTimer` over a reservoir, puts it in the registry through `CassandraMetricsRegistry.register`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:155`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, and registers its MBean. It takes a unit and no reservoir, so the same refactor gives it a second form that takes the reservoir, and the feature calls that form. The MBean of every timer reports microseconds: `CassandraMetricsRegistry.registerMBean`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:245`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. A counter of the feature comes from `CassandraMetricsRegistry.counter`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:55`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. Where the registry already holds a metric of a name, `timer` and `counter` throw nothing and return the metric the registry holds: `register`, which `timer` calls, catches the refusal of the registry and returns the metric of that name, and `counter` asks the registry for the counter of that name. The feature records into the metric that the call returns.

Two stores of one table ([DEC-CMPTM-0006](decisions/DEC-CMPTM-0006-two-stores-of-one-table-share-their-compaction-time-metrics.md)). A node builds no second store for a table it holds. It reloads the store it has: `Keyspace.initCf`, `src/java/org/apache/cassandra/db/Keyspace.java:449` to `470`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. Code that builds a table store without the bookkeeping of a node can build a second store for a table that has one in the same process, as tests of Apache Cassandra do: `DiskBoundaryManagerTest.MockCFS`, `test/unit/org/apache/cassandra/db/DiskBoundaryManagerTest.java:208` to `214`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. The two stores then share one timer and one counter, as they share the table metrics of Apache Cassandra (REQ-CMPTM-033). The release of the metrics of either store removes the shared timer and counter from the registry and from JMX, as it removes the shared table metrics of Apache Cassandra (REQ-CMPTM-016). The other store then records into a timer and a counter that the registry and JMX no longer hold, and registers nothing again (REQ-CMPTM-017). The feature keeps no count of the stores of a table.

The names. The feature builds the `MetricName` of each of its metrics itself, through the constructor with five arguments, `CassandraMetricsRegistry.MetricName`, `CassandraMetricsRegistry.java:818`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. The keyspace and the table stand in the name part of that object and in the name of the MBean, and the object has no scope. So every name the schema accepts for a keyspace, a table or an index gives its store its table metrics, a table that is named like a metric of the feature among them (REQ-CMPTM-018).

What a timer shows. The count of a timer and the value of a counter grow from the start of the node, or from the moment the table store was built. A measured time below zero adds zero to a counter, so a counter does not fall while the sum of its durations stays below the largest number a counter holds, 9,223,372,036,854,775,807 microseconds, which is about 292,000 years. The minimum, the maximum, the mean and the percentiles of a timer come from values that fade with a half life of 60 seconds, `DecayingEstimatedHistogramReservoir.HALF_TIME_IN_S`, `src/java/org/apache/cassandra/metrics/DecayingEstimatedHistogramReservoir.java:160`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, as those of every timer of Apache Cassandra do. A table may compact once in many minutes, so between two compactions these values are often empty: the maximum reads 0 and the mean is no number. The counter is there for that reason: the growth of `CompactionTotalTime` divided by the growth of the count over a period is the mean duration of that period. Each duration is cut to whole microseconds and the two metrics are read one after the other, so the result is close to the mean of the period and is not exact. The operation `values` of the timer MBean returns the count of each bucket since the start, which does not fade.

### Requirements

REQ-CMPTM-001 (event driven): When a node builds its first table store, the node MUST register the timer `org.chronitondb.metrics:type=CompactionTiming,name=CompactionTime`. Source: acceptance criterion 1 and DEC-CMPTM-0002.

REQ-CMPTM-002 (event driven): When a node builds its first table store, the node MUST register the counter `org.chronitondb.metrics:type=CompactionTiming,name=CompactionTotalTime`. Source: acceptance criterion 1 and DEC-CMPTM-0002.

REQ-CMPTM-003 (event driven): When a node builds a table store that is no index table, the node MUST register the timer `org.chronitondb.metrics:type=CompactionTiming,keyspace=<keyspace>,scope=<table>,name=CompactionTime` with the names of the keyspace and of the table of that store. Source: acceptance criterion 2 and DEC-CMPTM-0002.

REQ-CMPTM-004 (event driven): When a node builds a table store that is no index table, the node MUST register the counter `org.chronitondb.metrics:type=CompactionTiming,keyspace=<keyspace>,scope=<table>,name=CompactionTotalTime` with the names of the keyspace and of the table of that store. Source: acceptance criterion 2 and DEC-CMPTM-0002.

REQ-CMPTM-005 (event driven): When a node builds the table store of an index table, the node MUST register the timer `org.chronitondb.metrics:type=IndexCompactionTiming,keyspace=<keyspace>,scope=<table>.<index>,name=CompactionTime` with the names of the keyspace, of the base table and of the index. Source: DEC-CMPTM-0003.

REQ-CMPTM-006 (event driven): When a node builds the table store of an index table, the node MUST register the counter `org.chronitondb.metrics:type=IndexCompactionTiming,keyspace=<keyspace>,scope=<table>.<index>,name=CompactionTotalTime` with the names of the keyspace, of the base table and of the index. Source: DEC-CMPTM-0003.

REQ-CMPTM-007 (event driven): When a run of a compaction task completes, the node MUST update the timer of the node exactly once, with the timer value of that run. Source: acceptance criterion 1 and DEC-CMPTM-0001.

REQ-CMPTM-008 (event driven): When a run of a compaction task completes, the node MUST raise the counter of the node by the whole microseconds of the duration. Source: acceptance criterion 1, DEC-CMPTM-0002 and DEC-CMPTM-0005.

REQ-CMPTM-009 (event driven): When a run of a compaction task completes, the node MUST update the timer of the table store that was compacted exactly once, with the timer value of that run. Source: acceptance criterion 2 and DEC-CMPTM-0001.

REQ-CMPTM-010 (event driven): When a run of a compaction task completes, the node MUST raise the counter of the table store that was compacted by the whole microseconds of the duration. Source: acceptance criterion 2, DEC-CMPTM-0002 and DEC-CMPTM-0005.

REQ-CMPTM-011 (unwanted behaviour): If a run of a compaction task ends without completing, then the node MUST NOT update a metric of the feature for that run. Source: DEC-CMPTM-0001.

REQ-CMPTM-012 (event driven): When a node runs a cleanup, a scrub, a verify, a validation for repair, an anticompaction, an index build or a view build, the node MUST NOT update a metric of the feature for that work. Source: DEC-CMPTM-0001.

REQ-CMPTM-013 (ubiquitous): The timers of the feature MUST take each timer value as its whole microseconds. Source: DEC-CMPTM-0002.

REQ-CMPTM-014 (ubiquitous): The MBean of each timer of the feature MUST report `microseconds` as its `DurationUnit`. Source: DEC-CMPTM-0002.

REQ-CMPTM-015 (ubiquitous): The node MUST keep the values of each timer of the feature in a histogram of 164 buckets. Source: DEC-CMPTM-0002.

REQ-CMPTM-016 (event driven): When a node releases the metrics that Apache Cassandra keeps for a table store, the node MUST remove the table metrics of that store from the registry and from JMX. Source: [PRINCIPLE-037](../../process/principles.md#principle-037), DEC-CMPTM-0006 and problem 3.

REQ-CMPTM-017 (unwanted behaviour): If a run of a compaction task on a table store completes after the table metrics of that store were removed, then the node MUST NOT register a metric of that store again. Source: [PRINCIPLE-037](../../process/principles.md#principle-037), DEC-CMPTM-0006 and problem 3.

REQ-CMPTM-018 (optional feature): Where a keyspace, a table or an index carries the name `CompactionTime` or `CompactionTotalTime`, the node MUST hold the table metrics of its stores under the names that REQ-CMPTM-003 to REQ-CMPTM-006 give. Source: problem 1.

REQ-CMPTM-019 (ubiquitous): The node MUST register no metric of the feature under the JMX domain `org.apache.cassandra.metrics`. Source: [PRINCIPLE-079](../../process/principles.md#principle-079) and DEC-CMPTM-0004.

REQ-CMPTM-020 (ubiquitous): The change MUST NOT add a setting, a system property, a command or a switch. Source: DEC-CMPTM-0004.

REQ-CMPTM-021 (event driven): When a run of a compaction task completes, the recording of its duration MUST allocate less than one byte for each call, as an average over one million calls made on one thread. Source: [PRINCIPLE-050](../../process/principles.md#principle-050), [PRINCIPLE-053](../../process/principles.md#principle-053) and problem 6.

REQ-CMPTM-022 (ubiquitous): The reference page MUST give each of the six names of the metrics of the feature, each with its kind, its unit and what one count of it is. Source: [PRINCIPLE-077](../../process/principles.md#principle-077).

REQ-CMPTM-023 (ubiquitous): The reference page MUST say which kinds of work are timed and which are not, as DEC-CMPTM-0001 lists them. Source: DEC-CMPTM-0001 and [PRINCIPLE-077](../../process/principles.md#principle-077).

REQ-CMPTM-024 (ubiquitous): The reference page MUST say that the minimum, the maximum, the mean and the percentiles of a timer describe the compactions of the last minutes only. Source: DEC-CMPTM-0002 and problem 4.

REQ-CMPTM-025 (ubiquitous): The reference page MUST say how the mean duration of a period is worked out from the counter `CompactionTotalTime` and the count of the timer. Source: DEC-CMPTM-0002.

REQ-CMPTM-026 (ubiquitous): The reference page MUST say that a timer shows a compaction longer than 18,165,375,903,306 microseconds, which is 210 days, as a compaction of 18,165,375,903,306 microseconds. Source: DEC-CMPTM-0005 and problem 5.

REQ-CMPTM-027 (ubiquitous): The reference page MUST say that a node which runs Apache Cassandra, or a release of the project without the feature, holds none of the MBeans. Source: [section 9](#9-compatibility) and [PRINCIPLE-077](../../process/principles.md#principle-077).

REQ-CMPTM-028 (ubiquitous): The file `NEWS-chronitondb.txt` MUST name the metric types `CompactionTiming` and `IndexCompactionTiming` and the metric names `CompactionTime` and `CompactionTotalTime`. Source: [PRINCIPLE-002](../../process/principles.md#principle-002) and [PRINCIPLE-077](../../process/principles.md#principle-077).

REQ-CMPTM-029 (ubiquitous): The delta entry `docs/delta/compaction-timing.md` MUST name the files `TableMetrics.java`, `CompactionTask.java` and `CassandraMetricsRegistry.java`, the method `createReservoir`, the class `CompactionTimingMetrics` and the metric types `CompactionTiming` and `IndexCompactionTiming`. Source: [PRINCIPLE-011](../../process/principles.md#principle-011).

REQ-CMPTM-030 (ubiquitous): The reference page MUST say that every metric of the feature starts at zero at each start of a node. Source: [section 9](#9-compatibility) and [PRINCIPLE-077](../../process/principles.md#principle-077).

REQ-CMPTM-031 (unwanted behaviour): If a table metric of a table store is no longer in the registry when the node releases the metrics of that store, then the node MUST complete the release without an exception. Source: [PRINCIPLE-037](../../process/principles.md#principle-037) and problem 3.

REQ-CMPTM-032 (ubiquitous): The recording MUST complete without an exception for every value of a `long` as the measured time. Source: problem 2.

REQ-CMPTM-033 (unwanted behaviour): If the registry already holds a metric under the name of a table metric when a node builds a table store, then the node MUST give that store the metric the registry holds, without an exception. Source: DEC-CMPTM-0006 and problem 1.

REQ-CMPTM-034 (ubiquitous): The delta entry `docs/delta/compaction-timing.md` MUST hold, word for word, each line of the files `TableMetrics.java` and `CompactionTask.java` that names `CompactionTimingMetrics` or `compactionTiming`, and each line of the four methods of the file `CassandraMetricsRegistry.java` that the third edit of section 3 names. Source: [PRINCIPLE-011](../../process/principles.md#principle-011) and problem 8.

REQ-CMPTM-035 (ubiquitous): The method `CassandraMetricsRegistry.createReservoir` with one argument MUST return, for every time unit, a reservoir with the bucket offsets, the zero flag, the number of stripes and the scaling of the reservoir that the method returns in Apache Cassandra cassandra-5.0 at `76550e931481`. Source: [PRINCIPLE-010](../../process/principles.md#principle-010) and problem 10.

REQ-CMPTM-036 (unwanted behaviour): If the measured time of a run of a compaction task that completes is below zero, then the node MUST take zero as the duration of that run. Source: DEC-CMPTM-0005.

REQ-CMPTM-037 (unwanted behaviour): If the duration of a run of a compaction task that completes is longer than 18,165,375,903,306 microseconds, then the node MUST take 18,165,375,903,306 microseconds as the timer value of that run. Source: DEC-CMPTM-0005 and problem 5.

REQ-CMPTM-038 (ubiquitous): The reference page MUST say that a counter of the feature adds the whole duration of a compaction longer than 18,165,375,903,306 microseconds. Source: DEC-CMPTM-0005 and [PRINCIPLE-077](../../process/principles.md#principle-077).

REQ-CMPTM-039 (ubiquitous): The reference page MUST say that a compaction whose measured time is below zero counts once in the lowest bucket of a timer and adds nothing to a counter. Source: DEC-CMPTM-0005 and [PRINCIPLE-077](../../process/principles.md#principle-077).

REQ-CMPTM-040 (ubiquitous): The reference page MUST say that the node times a compaction of the table `system.compaction_history`, for which that table gains no row. Source: DEC-CMPTM-0001 and [PRINCIPLE-077](../../process/principles.md#principle-077).

REQ-CMPTM-041 (event driven): When a run of a compaction task completes, the node MUST NOT update a table metric of a table store other than the one that was compacted. Source: DEC-CMPTM-0003 and problem 4.

## 2. Decisions implemented

1. [DEC-CMPTM-0001](decisions/DEC-CMPTM-0001-compaction-time-is-measured-for-each-run-of-a-compaction-task-that-completes.md), 2026-12-16: the node times each run of a compaction task that completes, for the whole node and for each table, the table `system.compaction_history` among them. It does not time cleanup, scrub, verify, validation, anticompaction or a build, and it does not time a compaction that fails or is stopped before it completes.
2. [DEC-CMPTM-0002](decisions/DEC-CMPTM-0002-compaction-time-is-a-timer-in-microseconds-with-a-counter-of-total-time.md), 2026-12-16: the time is a timer in microseconds named `CompactionTime`, with a histogram of 164 buckets, and beside each timer a counter named `CompactionTotalTime`. The record gives the names of the node metrics and of the table metrics.
3. [DEC-CMPTM-0003](decisions/DEC-CMPTM-0003-an-index-table-has-compaction-time-metrics-of-its-own.md), 2026-12-16: an index table has a timer and a counter of its own under the type `IndexCompactionTiming`, and its compactions count for the node as well and not for its base table.
4. [DEC-CMPTM-0004](decisions/DEC-CMPTM-0004-the-compaction-time-metrics-have-no-switch-and-no-setting.md), 2026-12-16: the feature has no switch and no setting, and it adds no metric to a metric type of Apache Cassandra.
5. [DEC-CMPTM-0005](decisions/DEC-CMPTM-0005-a-compaction-time-outside-the-range-of-the-metrics-is-brought-into-range.md), 2026-12-16: a measured time below zero counts as a duration of zero, a timer takes a duration longer than its histogram as the upper edge of its highest bucket, and a counter adds the whole duration.
6. [DEC-CMPTM-0006](decisions/DEC-CMPTM-0006-two-stores-of-one-table-share-their-compaction-time-metrics.md), 2026-12-16: two table stores of one table share their timer and their counter, the release of either store removes both, and the feature keeps no count of stores.
7. [DEC-CMPTM-0007](decisions/DEC-CMPTM-0007-table-metrics-registered-before-a-failed-build-of-a-table-store-stay.md), 2026-12-17: where the build of a table store fails after table metrics are registered, those of the feature stay in the registry and in JMX as those of Apache Cassandra stay, and the change adds no release for that case.

No decision record on the tags of these seven is newer than they are: the directory is new, and the decision records of the whole project under `docs/decisions/` hold none on compaction or on the metrics of a table.

The Exceptions row says None: the record departs from no principle.

## 3. Apache Cassandra behaviour preservation

This statement follows the form of [section 2.8 of the feature spec template](../../process/templates/feature-spec.md#28-feature-class-and-switches), because a fork feature that fits one item has no feature spec.

Feature class: purely additive, because the feature is reachable only through MBeans and registry names that Apache Cassandra does not have.

Not applicable: the feature has no switch, because nothing needs it turned off. Nodes share nothing of it, it writes nothing to disk, and it starts no thread, no task, no pool and no cache (DEC-CMPTM-0004, [PRINCIPLE-016](../../process/principles.md#principle-016)).

No departures from stock.

What an application sees from Apache Cassandra is unchanged: the change adds no statement, no result, no error and no warning, and it touches no request of a client.

What an operator sees from Apache Cassandra is unchanged too. Every metric and every MBean of Apache Cassandra keeps its name, its kind and its value: the change registers nothing under a metric type or in the JMX domain of Apache Cassandra (REQ-CMPTM-019, [PRINCIPLE-079](../../process/principles.md#principle-079)). The output of every nodetool command is as before, because no command reads the new metrics. No log line of Apache Cassandra changes and the change adds none ([PRINCIPLE-008](../../process/principles.md#principle-008)): item 4 of [section 8](#8-observability) says why no read of a timer of the feature asks for the line that Apache Cassandra logs for a histogram that has overflowed. The surfaces of Apache Cassandra that list what a node holds show the metrics of the feature beside those of Apache Cassandra: the JMX server lists the new MBeans, and a metrics reporter that an operator configured exports the new registry names. The edge of [PRINCIPLE-002](../../process/principles.md#principle-002) says that such a surface shows what the project adds and that this is no difference to record. The delta entry and `NEWS-chronitondb.txt` name the new metrics all the same (REQ-CMPTM-028, REQ-CMPTM-029), so an operator who exports every metric of a node learns of them from the release notes.

No code default of a class of Apache Cassandra changes. No setting is added. The feature is present from the first release of the line that holds it: the line has no release yet, the feature does no work beyond a few updates of numbers at the end of each compaction and adds nothing nodes share, so the edge of [PRINCIPLE-018](../../process/principles.md#principle-018) does not turn it off. The feature is built in this one item, so the item that adds the two hooks delivers the metrics whole, with their tests and their documentation ([PRINCIPLE-020](../../process/principles.md#principle-020)).

### Apache Cassandra hook points

There is no feature spec for a one-item feature, so the edits to files of Apache Cassandra are listed here. Three files are edited: two by the smallest hook that calls code of the project, and one by a refactor that lets the project call two methods of Apache Cassandra and copy no statement of them ([PRINCIPLE-010](../../process/principles.md#principle-010)). One delta entry, `docs/delta/compaction-timing.md`, with its row in the index of `docs/delta/README.md`, records the three (REQ-CMPTM-029, REQ-CMPTM-034).

1. `src/java/org/apache/cassandra/metrics/TableMetrics.java`, the hook that makes and releases the table metrics. Three edits: one import of `org.chronitondb.metrics.CompactionTimingMetrics`. One field, `public final CompactionTimingMetrics compactionTiming`, after the field `compactionBytesWritten` at line 127. Two statements at the end of the constructor `TableMetrics.TableMetrics`, `src/java/org/apache/cassandra/metrics/TableMetrics.java:408`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, after its last statement at line 873, which assigns the field `formatSpecificGauges`: the first assigns to the field a new object of `CompactionTimingMetrics` for the table store, and the second adds that object to the set `all`. The two statements are the last of that constructor, so a constructor of `TableMetrics` that ends early with an exception has registered nothing of the feature. The constructor of `CompactionTimingMetrics` throws for no name that the schema accepts (REQ-CMPTM-018) and for no name that the registry already holds (REQ-CMPTM-033). Where the build of a table store fails after table metrics are registered, in the constructor of `CompactionTimingMetrics` or in a later statement of the constructor of the table store, the table metrics registered up to the failure stay in the registry and in JMX with no store to release them, those of the feature as those of Apache Cassandra ([DEC-CMPTM-0007](decisions/DEC-CMPTM-0007-table-metrics-registered-before-a-failed-build-of-a-table-store-stay.md)). The class `CompactionTimingMetrics` implements the public interface `TableMetrics.ReleasableMetric`, `src/java/org/apache/cassandra/metrics/TableMetrics.java:1326`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. `TableMetrics.release`, `src/java/org/apache/cassandra/metrics/TableMetrics.java:898`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, releases every entry of `all`, so the table metrics go when the metrics of Apache Cassandra for that store go, by the same call. Where Apache Cassandra does not make that call for a store, the table metrics of the feature stay in the registry and in JMX as the table metrics of Apache Cassandra for that store stay, and a table created again under that name is given the old metrics with their counts (DEC-CMPTM-0006). The paragraph on the callers below says when that is. The release of `CompactionTimingMetrics` calls `CassandraMetricsRegistry.remove`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:208`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, once for each of its two table metrics. That method takes the name out of the registry and unregisters the MBean, and it throws nothing when either is already gone (REQ-CMPTM-031). No other line of the file changes.
2. `src/java/org/apache/cassandra/db/compaction/CompactionTask.java`, the hook that records a duration. One statement at the end of `CompactionTask.runMayThrow`, after the statement `cfs.metric.compactionBytesWritten.inc(endsize)` at line 299: `cfs.metric.compactionTiming.record(durationInNano)`. It needs no import, because it reaches the object through the field of the first hook. It has no condition, so it runs for a run on any table, the table `system.compaction_history` among them (DEC-CMPTM-0001). It is the last statement of the method, after the row of the compaction history is written at line 272 and the line at INFO is logged. It stands at the end of the `try` block that holds the compaction controller of the task, lines 142 to 300. Only the close of that controller follows it, `CompactionController.close`, `src/java/org/apache/cassandra/db/compaction/CompactionController.java:286`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, and the `try` block runs that close whether or not the statement throws. A run whose controller fails in that close has completed, by the words of this record, and stays a timed compaction. A recording that threw would end the method with an exception that leaves `AbstractCompactionTask.execute`, `src/java/org/apache/cassandra/db/compaction/AbstractCompactionTask.java:96`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, so the statements that follow that call in the caller of the task would not run. After a background compaction the node would then not note that a compaction ran and would not submit the next one: `CompactionManager.BackgroundCompactionCandidate.run`, `src/java/org/apache/cassandra/db/compaction/CompactionManager.java:374` to `383`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. Problem 2 names that harm, and REQ-CMPTM-032 with its test holds the recording to throw for no measured time. The method `record` first brings the measured time into range by two comparisons (DEC-CMPTM-0005). The duration is the larger of the measured time and zero. The timer value is the smaller of the duration and the upper edge of the highest bucket, both in nanoseconds. The method takes that edge, a number of microseconds, from the last element of the array of bucket offsets that a reservoir of 164 buckets uses, `DecayingEstimatedHistogramReservoir.DEFAULT_WITHOUT_ZERO_BUCKET_OFFSETS`, `src/java/org/apache/cassandra/metrics/DecayingEstimatedHistogramReservoir.java:103`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, which the constructor of the reservoir assigns at line 228 of the same file. So the feature holds no copy of the number. Beyond the two comparisons the method holds no logic of Apache Cassandra: it calls `Timer.update` of the metrics library with the timer value in nanoseconds, for the timer of the table store and for that of the node, and `Counter.inc` with the whole microseconds of the duration for the two counters. The latency metrics of Apache Cassandra make the same two kinds of call in `LatencyMetrics.addNano`, `src/java/org/apache/cassandra/metrics/LatencyMetrics.java:153`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. The feature cannot use that class, because it builds its names as a prefix with `Latency` and `TotalLatency` and its timer with 127 buckets (lines 92 to 98).
3. `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java`, the refactor that lets the project build and register its timer with the code of Apache Cassandra. It adds two public methods. The first is static, `createReservoir` with two arguments, the unit and the number of buckets. It holds the statements that lines 139 to 145 of `CassandraMetricsRegistry.createReservoir`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:134`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, hold today, with the number of buckets taken from its argument. In the method of Apache Cassandra those statements become one call of the new method with `LOW_BUCKET_COUNT`, so a timer of Apache Cassandra is built by the same statements with the same values as before (REQ-CMPTM-035). The method of Apache Cassandra keeps its two callers: `CassandraMetricsRegistry.timer`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:120`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, and `LatencyMetrics.LatencyMetrics`, `src/java/org/apache/cassandra/metrics/LatencyMetrics.java:92`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. The second new method is `timer` with two arguments, the name and a reservoir. It holds the two statements that lines 122 to 123 of `CassandraMetricsRegistry.timer`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:120`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, hold today, with the reservoir taken from its argument: the call of `register` with a new `SnapshottingTimer` and the call of `registerMBean`. In the method of Apache Cassandra those statements become one call of the new method with the reservoir that `createReservoir` returns for its unit, so a timer of Apache Cassandra is made and registered by the same statements in the same order as before. This second move has no requirement and no test of its own: the suites of Apache Cassandra that read a timer made through that method prove it, and [section 14](#14-testing) names them. The two new methods name no class of the project and need no import. The edit so touches four methods, the two forms of `createReservoir` and the forms of `timer` with a unit and with a reservoir, and no other line of the file. The three sources for the method `createReservoir`. Our line and its Apache base hold it with the same statements: `CassandraMetricsRegistry.createReservoir`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:134`, Apache Cassandra cassandra-5.0 at `76550e931481`. Apache now, read at the head of each branch. `CassandraMetricsRegistry.createReservoir`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:134`, Apache Cassandra cassandra-5.0 at `8580124b50ac`, holds the same statements. `CassandraMetricsRegistry.createReservoir`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:405`, Apache Cassandra cassandra-6.0 at `0ef2b5294a12`, holds the method in another form, with the return type `CassandraReservoir`. `CassandraMetricsRegistry.createReservoir`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:405`, Apache Cassandra trunk at `3445acb75703`, holds the method in another form, with the return type `CassandraReservoir`. The three sources for the method `timer`. Our line and its Apache base hold it with the same statements: `CassandraMetricsRegistry.timer`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:120`, Apache Cassandra cassandra-5.0 at `76550e931481`. Apache now, read at the head of each branch. `CassandraMetricsRegistry.timer`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:120`, Apache Cassandra cassandra-5.0 at `8580124b50ac`, holds the same statements. `CassandraMetricsRegistry.timer`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:393`, Apache Cassandra cassandra-6.0 at `0ef2b5294a12`, is private and holds the call of `register` alone. `CassandraMetricsRegistry.timer`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:393`, Apache Cassandra trunk at `3445acb75703`, is private and holds the call of `register` alone. An item that brings the feature to another line reads the two methods of that line first.

The object lives in a field of `TableMetrics` and not in a map of the project's own. A table store reaches its table metrics by two field reads, with no lookup, and the object is garbage with the store, so no table of the project can keep a dropped store alive.

The only caller of the constructor is the constructor of the table store, `ColumnFamilyStore.ColumnFamilyStore`, `src/java/org/apache/cassandra/db/ColumnFamilyStore.java:544`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. The release is reached from `ColumnFamilyStore.unregisterMBean`, `src/java/org/apache/cassandra/db/ColumnFamilyStore.java:748`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, which `ColumnFamilyStore.invalidate` calls, `src/java/org/apache/cassandra/db/ColumnFamilyStore.java:692`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. A dropped table reaches it through `Keyspace.dropCf`, `src/java/org/apache/cassandra/db/Keyspace.java:390`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, and `Keyspace.unloadCf`, `src/java/org/apache/cassandra/db/Keyspace.java:414`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. A dropped index reaches it through `CassandraIndex.invalidate`, `src/java/org/apache/cassandra/index/internal/CassandraIndex.java:667`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, which invalidates the store of the index table. `ColumnFamilyStore.unregisterMBean` reaches the release at line 748 only after it has unregistered the MBean of the store, at lines 740 to 745, and `ColumnFamilyStore.invalidate` catches an exception of that step and goes on, at lines 697 to 709. For a store that a node builds, the step finds the MBean that the constructor registered at line 559 and unregisters it, and the release follows. A store built without the bookkeeping of a node has no name for that MBean, line 563 of the same file, so the step throws and the release is not reached. The table metrics of Apache Cassandra for such a store then stay in the registry, and those of the feature stay with them (DEC-CMPTM-0006).

## 4. Prior art reviewed

Our line, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`:

1. No metric holds the duration of a compaction. The metrics of the compaction threads count tasks and bytes: `CompactionMetrics`, `src/java/org/apache/cassandra/metrics/CompactionMetrics.java`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, registers `PendingTasks`, `CompletedTasks`, `TotalCompactionsCompleted`, `BytesCompacted`, `CompressedBytesCompacted`, `CompactionsReduced`, `SSTablesDroppedFromCompaction`, `CompactionsAborted`, `PendingTasksByTableName` and `IndexSummaryRedistributionTime`. A table has the counter `CompactionBytesWritten`, `TableMetrics.compactionBytesWritten`, `src/java/org/apache/cassandra/metrics/TableMetrics.java:127`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, which the task raises in `CompactionTask.runMayThrow`, `src/java/org/apache/cassandra/db/compaction/CompactionTask.java:299`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
2. Apache Cassandra already times other work of the compaction threads as a timer of the table: `TableMetrics.anticompactionTime`, `src/java/org/apache/cassandra/metrics/TableMetrics.java:195`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, made at line 814 of the same file. It was added with the repair metrics of CASSANDRA-13531. It is the model for a timer named after the work. It is a default timer with 127 buckets and has no counter beside it.
3. Apache Cassandra pairs a latency timer with a counter of the total in microseconds: `LatencyMetrics.addNano`, `src/java/org/apache/cassandra/metrics/LatencyMetrics.java:153`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. It is the model for the counter.
4. A table releases its metrics through the set `TableMetrics.all`, `src/java/org/apache/cassandra/metrics/TableMetrics.java:363`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, which holds entries of the public interface `TableMetrics.ReleasableMetric`. The memtable metrics of a table join the set from outside the class, at lines 413 to 416. It is the model for the first hook.
5. The project has no metric code on the line yet. The merged design records of the release version and of the commit log disk check plan counters in the domain `org.chronitondb.metrics`, each under a type of its own and with a `MetricName` from the constructor with five arguments. This record names its metrics the same way.

The Apache Cassandra release the line is based on, Apache Cassandra cassandra-5.0 at `76550e931481`: the same as our line in every file this record cites. The line changes none of them.

Apache Cassandra upstream now, read on 2026-12-16:

1. Apache Cassandra cassandra-5.0 at `8580124b50ac`: `CompactionTask.runMayThrow`, `src/java/org/apache/cassandra/db/compaction/CompactionTask.java:259`, Apache Cassandra cassandra-5.0 at `8580124b50ac`, holds the duration, with the row of the history at line 272 and the counter at line 299, as on our line. The file of `TableMetrics` has moved by 14 lines: the set `TableMetrics.all`, `src/java/org/apache/cassandra/metrics/TableMetrics.java:377`, Apache Cassandra cassandra-5.0 at `8580124b50ac`, and the constructor at line 422 of that file. No metric of the duration of a compaction exists.
2. Apache Cassandra cassandra-6.0 at `0ef2b5294a12` and Apache Cassandra trunk at `3445acb75703` show the same at the same lines in each point that follows. The class `CompactionTask`, `src/java/org/apache/cassandra/db/compaction/CompactionTask.java:337`, Apache Cassandra cassandra-6.0 at `0ef2b5294a12`, takes the duration there and raises the counter at line 384. `CompactionMetrics` has gained `BytesCompactedThroughput` and still has no metric of a duration. Two things differ for a port of this feature. The constructor `TableMetrics.TableMetrics`, `src/java/org/apache/cassandra/metrics/TableMetrics.java:452`, Apache Cassandra cassandra-6.0 at `0ef2b5294a12`, takes the table store only, and the file has no interface `ReleasableMetric`. The registry refuses a metric whose type is not on its list: `CassandraMetricsRegistry.verifyUnknownMetric`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:272`, Apache Cassandra cassandra-6.0 at `0ef2b5294a12`, with the list `metricGroups` at line 94 of that file. [Section 9](#9-compatibility) says what that means for the other line.

Apache JIRA, read on 2026-12-16 with their comments:

1. CASSANDRA-13015, resolved in 4.0: added the counts of compactions that were reduced or aborted and of sstables dropped from a compaction. It added no duration.
2. CASSANDRA-14987, open: asks for metrics of interrupted compactions and notes that an interrupted compaction counts as completed today. Its comments ask whether compactions interrupted at shutdown count. No design was agreed. This record does not time an interrupted compaction (DEC-CMPTM-0001).
3. CASSANDRA-17440, not triaged: asks that the bytes a long compaction has written are reported while it runs and not only at its end. The same holds for the duration of this record: a compaction shows in the timer when it ends.
4. A search of the project CASSANDRA for a ticket on a metric of the duration of a compaction, by the words compaction with duration, elapsed, time and metric in the summary, found none.

Other projects. The closest comparable system is Apache HBase, which is under the Apache License 2.0 and also compacts its store files in the background. Its region server metrics are believed to hold a histogram of compaction time in milliseconds. This is unverified: its documentation and code were not read for this record. No other source was used.

What each got right or wrong for this problem. The log line of the task has the right value at the right moment, and a log line cannot be added up or alerted on. The anticompaction timer shows the right form, and its 127 buckets end at 5.93 hours, which a compaction of a large table can pass. The latency metrics show how a total beside a timer gives a mean over any period where the timer's own values fade.

These rules apply to every source:

1. Describe and cite behaviour, published designs, papers, public documentation and code under licences compatible with the Apache License 2.0.
2. Code or text under an incompatible licence, for example the Elastic License, SSPL, BUSL or a proprietary licence, MUST NOT be copied. The behaviour of such a system is taken only from its public documentation. Code under a compatible licence MAY be used only with credit. See [conventions.md](../../process/conventions.md#code-from-elsewhere).
3. Contributors working on the project's behalf MUST NOT search for or read patents for design work. Any patent concern goes to the maintainers.

## 5. Idiom and consistency

Each choice an operator sees:

1. **A timer named `CompactionTime`, in microseconds.** Apache Cassandra match: the timers `AnticompactionTime`, `ValidationTime` and `RepairSyncTime` of a table are named after the work with `Time` at the end, and every timer MBean reports microseconds. Earlier decision match: DEC-CMPTM-0002. Idiom: a Dropwizard timer behind a JMX MBean. Comparable system: Apache HBase, unverified, as section 4 says.
2. **A counter named `CompactionTotalTime` beside each timer.** Apache Cassandra match: `ReadTotalLatency` beside `ReadLatency`, a counter of microseconds whose name puts `Total` before the last word. Earlier decision match: DEC-CMPTM-0002. Idiom: the same. Comparable system: none known.
3. **The types `CompactionTiming` and `IndexCompactionTiming` in the domain `org.chronitondb.metrics`.** Apache Cassandra match: the metrics of a table have the type `Table` and those of an index table the type `IndexTable`. The type is not named `Compaction`, because Apache Cassandra has a type of that name in its own domain and two types of one name in two domains would be mixed up. Earlier decision match: DEC-CMPTM-0002 and DEC-CMPTM-0003, and [conventions.md](../../process/conventions.md#names), which gives the metrics of the project types of their own. Idiom: the keys of the MBean name in the order `type`, `keyspace`, `scope`, `name`, as in the MBean names of the table metrics of Apache Cassandra.
4. **A histogram of 164 buckets.** A deliberate difference from the default timers of Apache Cassandra, which have 127. The reason is in DEC-CMPTM-0002: 127 buckets end at 5.93 hours in microseconds.
5. **No switch and no setting.** Earlier decision match: DEC-CMPTM-0004. Apache Cassandra match: no metric of Apache Cassandra has a switch.
6. **A measured time outside the range of the metrics is brought into range.** A deliberate difference from the timers and counters of Apache Cassandra, which record a value as it comes: a value below zero makes a counter of Apache Cassandra fall, and a value beyond a histogram counts in its overflow bucket. The reason is in DEC-CMPTM-0005: a monitoring system reads a counter that falls as a restart, and an overflowed timer of the feature would change when Apache Cassandra logs a line of its own. Earlier decision match: DEC-CMPTM-0002, whose histogram and counter stay as decided. Comparable system: none known.
7. **A compaction of the table `system.compaction_history` is timed.** Apache Cassandra match: its table metrics count the compactions of that table as those of every other, the counter `CompactionBytesWritten` among them. The compaction history itself holds no row for them, so the node metrics count more compactions than that table gains rows. Earlier decision match: DEC-CMPTM-0001. Comparable system: none known.
8. **Two stores of one table share their metrics, and the release of either store removes them.** Apache Cassandra match: its table metrics behave the same way. Earlier decision match: DEC-CMPTM-0006. Comparable system: none known.

The details of form this item settled because the convention of Apache Cassandra leaves little choice, as [PRINCIPLE-057](../../process/principles.md#principle-057) asks. The merge of this record confirms them.

1. The name under which the registry holds each metric, which is the name a metrics reporter exports: the group, the type, the metric name, the keyspace and the table joined by dots, as Apache Cassandra forms the registry names of its table metrics. They are `org.chronitondb.metrics.CompactionTiming.CompactionTime` for the node, `org.chronitondb.metrics.CompactionTiming.CompactionTime.<keyspace>.<table>` for a table and `org.chronitondb.metrics.IndexCompactionTiming.CompactionTime.<keyspace>.<table>.<index>` for an index table, and the same with `CompactionTotalTime` for the counters.
2. The unit of the counter is the microsecond, as that of the counter beside a latency timer of Apache Cassandra.
3. A duration is cut to whole microseconds and not rounded, as the default timers of Apache Cassandra cut it.
4. The attributes and the operation of a timer MBean are those of every timer of Apache Cassandra, `CassandraMetricsRegistry.JmxTimerMBean`: among them `Count`, `Min`, `Max`, `Mean`, the percentiles, `DurationUnit` and `values`. The MBean of a counter has the attribute `Count`.
5. A timer that has seen no compaction reads as an empty timer of Apache Cassandra reads: the count is 0, the maximum is 0 and the mean is no number.
6. A timer counts a duration of zero as every timer of Apache Cassandra counts a zero, in its lowest bucket, which holds the durations of up to one microsecond: `DecayingEstimatedHistogramReservoir.findIndex`, `src/java/org/apache/cassandra/metrics/DecayingEstimatedHistogramReservoir.java:281`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. A timer that holds such a compaction alone reads 0 as its minimum and 1 microsecond as its maximum, its mean and its percentiles.

## 6. Quality requirements

| ISO/IEC 25010 characteristic | Line | Requirements, or the reason it does not apply |
|---|---|---|
| Performance efficiency | On a request path, or a background path that competes with requests, the fastest correct design known, argued by its mechanism and proved by comparing benchmarks | Compaction is such a background path. The change adds two comparisons and four updates of numbers at the end of each compaction task and nothing for each row or each sstable. Section 7 gives the mechanism and the benchmark, and REQ-CMPTM-021 bounds the allocation. |
| Performance efficiency | Memory of a feature that adds work to a shared path bounded on every node role that does the work | The memory is one timer and one counter for each table store, about 5.5 kilobytes, which section 7 works out. It grows with the number of tables only and is freed with the table (REQ-CMPTM-016). Every node holds its own. |
| Reliability | A feature that adds work to a shared path cannot starve the rest of the node: threads and work per operation bounded, load shed, run time limited and a way for an operator to turn it off, each bound settable by an operator and visible in a metric, on every node role that does the work | The work runs inside the compaction threads of Apache Cassandra and has no bound of its own, as the edge of [PRINCIPLE-051](../../process/principles.md#principle-051) allows. Section 7, Isolation levers, names the bound it shares and what it adds to each task. |
| Reliability | Automatic behaviour that changes results, cost or plan opt in, a fallback allowed by an option on the schema object and turned off by a node control that always wins, each use counted and logged without flooding | Does not apply, because the feature changes no result, no plan and no cost of a request, and has no fallback. |
| Reliability | A TLA+ model where the maintainers asked for one, or one line on why the design needs none | The design needs none: see the line under this table. |
| Compatibility | An application behaves as it did on Apache Cassandra, a change to what it sees from a stock feature is behind a switch that is off by default, and a user can move back to Apache Cassandra by the release's steps, with everything the feature writes to shared state removable by a named step | Section 3 says why what an application sees is unchanged. The feature writes nothing to shared state, so moving back needs no step: section 9. |
| Compatibility | What operators see stays as stock where that is reasonable, and each difference is recorded in the delta register and the release notes | REQ-CMPTM-019, REQ-CMPTM-028 and REQ-CMPTM-029. Section 3 says what the listing surfaces show. |
| Compatibility | Stock behaviour unchanged with the feature off | Does not apply as written, because the feature has no switch. No metric, command or log line of Apache Cassandra changes with the feature present: REQ-CMPTM-019 and the suites of Apache Cassandra that section 14 runs unchanged. |
| Compatibility | Mixed-version cluster, upgrade and rollback (see the Compatibility section) | REQ-CMPTM-027 and section 9. Nodes share nothing of the feature. |
| Functional suitability | A feature adds no dependence on topology: statement validity and the rows returned for the same data at a consistency level that can be met are the same at any replication factor, data centre count and replica count, and where Apache Cassandra depends on topology the feature matches it | The feature adds no statement and returns no row. Each node times its own compactions, whatever the replication. Section 14 says why a run at two replication factors does not apply. |
| Flexibility | Data dependent settings on the schema object that owns the data, any configured default resolved and stored when the object is created, and a lever over several objects in one of the global, include and exclude modes | Does not apply, because the feature has no setting (REQ-CMPTM-020). |
| Interaction capability | A runtime command changes the in-memory value only, the node's configuration at startup holds the starting value | Does not apply, because the feature has no command and no setting (REQ-CMPTM-020). |
| Interaction capability | A refusal on a coordinator names what the user or operator can change to lift it, where there is such a thing | Does not apply, because the feature refuses nothing. |
| Maintainability | Observability: metrics, traces and diagnostics as a gate item | The feature is itself a set of metrics. Section 8 answers each point, and REQ-CMPTM-016 and REQ-CMPTM-017 release them with the table. |
| Security | Threat model answered (see the Threat model section) | Section 10. The MBeans are read under the JMX access of the node, as every metric MBean of Apache Cassandra is. |
| Safety | Any risk of data loss or corruption named, with its mitigation | The change reads and writes no data file. Its statement in the compaction task stands after the new sstables are finished and the row of the history is written, so a fault in it cannot lose a row of data. Problems 1 and 2 name what it could do in place of that: REQ-CMPTM-018, REQ-CMPTM-021 and REQ-CMPTM-032 with their tests. |

A TLA+ model is not needed ([PRINCIPLE-068](../../process/principles.md#principle-068)): nothing of the design crosses nodes and nothing of it is kept across a crash and a restart. Its state is numbers in the memory of one node. The one point where two threads meet, a compaction that ends while its table is dropped, is settled by REQ-CMPTM-017 and its test.

## 7. Performance

### Hot path statement

1. No request of a client touches the new code: no read, no write and no schema statement calls it, on a coordinator or on a replica.
2. Compaction: at the end of each compaction task, on the compaction thread that ran it, after the new sstables are finished and the row of the history is written, one call records the duration. Nothing is added for each row, each partition or each sstable.
3. The building of a table store, at the start of a node and at a `CREATE TABLE`, a `CREATE INDEX` or a `CREATE MATERIALIZED VIEW`: the store registers two more metrics. The drop of a table removes them.
4. A read of an MBean of the feature runs on the thread of the JMX client, as a read of any timer of Apache Cassandra does.

### Expected cost

| Path | Metric | Apache Cassandra today | Expected with the change | Why (mechanism) |
|---|---|---|---|---|
| End of a compaction task | Updates of metrics for each task | One, the counter of bytes written, beside the write of the history row and the log line | Five: two updates of a timer and two of a counter more, after two comparisons of numbers | The two comparisons bring the measured time into range (DEC-CMPTM-0005). Each timer update is one search of the 164 bucket offsets, two additions to arrays of atomic numbers and one mark of the rate of the timer, `DecayingEstimatedHistogramReservoir.update`, `src/java/org/apache/cassandra/metrics/DecayingEstimatedHistogramReservoir.java:258`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. Each counter update is one addition. No lock, no input or output and no lookup |
| End of a compaction task | Bytes allocated for each call | None for the counter | Less than one byte on average (REQ-CMPTM-021) | The updates write into arrays that exist. A timer builds a new array for its fading values at most once in 30 minutes, when its landmark is reset, `DecayingEstimatedHistogramReservoir.rescaleIfNeeded`, `src/java/org/apache/cassandra/metrics/DecayingEstimatedHistogramReservoir.java:370`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, as every timer of Apache Cassandra does |
| Building a table store | Registrations for each store | The metrics of Apache Cassandra for the table | Two more entries of the registry and two more MBeans | `CassandraMetricsRegistry.timer`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:120`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, in its second form for the timer, and `CassandraMetricsRegistry.counter` for the counter |
| Heap for each table store | Bytes held | The metrics of Apache Cassandra for the table | About 5.5 kilobytes more | A timer holds two arrays of 165 numbers for each of 2 stripes, 8 bytes each: 5,280 bytes. The constructor `DecayingEstimatedHistogramReservoir.DecayingEstimatedHistogramReservoir` makes the first array, `src/java/org/apache/cassandra/metrics/DecayingEstimatedHistogramReservoir.java:238`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, and the second at line 454 of the same file, with the stripe count of `CassandraRelevantProperties.DECAYING_ESTIMATED_HISTOGRAM_RESERVOIR_STRIPE_COUNT`. The rest is the objects of the timer, the counter and the two MBeans. A node with 1,000 table stores holds about 5.5 megabytes more |
| Read of a timer MBean | Work for each read | A copy of the buckets of the timer | The same, over 165 buckets in place of 128 | The same class answers, `CassandraMetricsRegistry.JmxTimer` |

Mechanism means the data structure and the count of operations.

### Isolation levers

The feature starts no thread and has no bound of its own. Its work runs inside the compaction threads of Apache Cassandra, at the end of a task, so it shares the bounds of those threads: their number, which an operator sets with `concurrent_compactors`, and the throughput limit `compaction_throughput`. It adds to each task the two comparisons and the four updates of the table above, whose cost does not grow with the data of the task. The memory it holds grows with the number of table stores only. The edge of [PRINCIPLE-051](../../process/principles.md#principle-051) asks for a benchmark that shows what the addition does to the work in the same pool: it is the first benchmark below. No more isolation is needed, because the feature can neither queue work nor hold a thread.

### Benchmarks that prove it

| Claim | Benchmark | Command | Pairs | Compared against |
|---|---|---|---|---|
| A compaction is not slower with the change | `org.apache.cassandra.test.microbench.CompactionBench`, the benchmark of Apache Cassandra whose method `CompactionBench.compactTest` runs a major compaction, `test/microbench/org/apache/cassandra/test/microbench/CompactionBench.java:128`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b` | `ant microbench -Dbenchmark.name=CompactionBench` | 5, the build with the change and the build before it in turn on one machine | The commit of the line before the change, which is Apache Cassandra's code for this path |
| The recording allocates nothing for each call | `org.chronitondb.metrics.CompactionTimingMetricsTest`, its method `testRecordingAllocatesLessThanOneByteForEachCall`, which counts the bytes the thread allocated over one million calls | the test runs with the tests of the change | does not apply, because the value is counted and not timed | the limit of REQ-CMPTM-021 |

The feature has no off state, so the comparison with the feature off is the comparison with the commit before the change.

### Regression gate

The counted value of REQ-CMPTM-021 gates the pull request, through its test. `CompactionBench` gates only in that it runs. Its timings are reported in the pull request as the ratio of each pair and never block.

### Apache Cassandra guard

The operations that do not use the feature are reads, writes and schema statements. None of them runs a statement of the change, so the path of a request holds no added instruction. The path the change does touch is the end of a compaction task, which Apache Cassandra has too: the runs of `CompactionBench` on the commit before the change and on the change are the guard of [PRINCIPLE-052](../../process/principles.md#principle-052). A measured slowdown is reported in the pull request with its numbers and its cause, for the maintainers to decide.

### What was not measured

Nothing was measured for this record: the code does not exist yet. No absolute timing will be given, because the project has no dedicated benchmark hardware. The cost of building and dropping a table store with two more metrics is not benchmarked, because it happens once for each table and adds two registrations to those Apache Cassandra already makes for the store. No follow-up issue is needed for either.

## 8. Observability

The feature adds signals and no other runtime behaviour. Each point of [quality-requirements.md](../../process/quality-requirements.md#observability):

1. **Counted.** The outcome of the feature is a timed compaction, and each one counts in two timers and two counters (REQ-CMPTM-007 to REQ-CMPTM-010). The feature takes no decision, has no fallback and can fail no request.
2. **Limits.** The feature has no limit an operator sets. The histogram of a timer ends at 210 days. A timer shows a longer duration as one of 210 days, in its highest bucket, and the counters add the whole duration (REQ-CMPTM-037). A counter holds up to 9,223,372,036,854,775,807 microseconds, as every counter of Apache Cassandra does, which is about 292,000 years of compaction time. The reference page gives the range of a timer and what a counter adds (REQ-CMPTM-026, REQ-CMPTM-038).
3. **Timed.** The duration of each timed compaction, which is what the feature is for.
4. **Logged.** The change adds no log line. Apache Cassandra already logs one line at INFO at the end of each compaction task, which is the edge of [PRINCIPLE-036](../../process/principles.md#principle-036) for a background task, and that line is unchanged. One log line of Apache Cassandra can carry input of the change: a failed registration of an MBean is logged with the name of the MBean, which holds the names of the keyspace and the table, as for the metrics of Apache Cassandra of the same table (`CassandraMetricsRegistry.registerMBean`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:262` to `263`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`). Another log line of Apache Cassandra stays out of reach of the change. A read of a percentile of a histogram whose overflow bucket holds a value asks for a line at WARN that starts "EstimatedHistogram overflow", and one logger writes at most one such line in five minutes for all the histograms of a node together: `DecayingEstimatedHistogramReservoir.AbstractSnapshot.getValue`, `src/java/org/apache/cassandra/metrics/DecayingEstimatedHistogramReservoir.java:488`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, with the logger at line 90 of the same file. No value reaches the overflow bucket of a timer of the feature (REQ-CMPTM-037), so no read of such a timer asks for that line or keeps back the line of a histogram of Apache Cassandra.
5. **Traced.** The change is on no traced request path and adds no trace line.
6. **Exposed.** The MBeans of section 1 and the registry names of section 5. No virtual table and no nodetool command are added.
7. **Toggled and audited.** Nothing is toggled, so no runtime change is logged, and the feature adds no audit entry.
8. **Released on drop.** REQ-CMPTM-016, REQ-CMPTM-017 and REQ-CMPTM-031, with a test that reads the registry and JMX after `DROP TABLE`, `DROP INDEX`, `DROP MATERIALIZED VIEW` and `DROP KEYSPACE`. The node metrics belong to the node and stay as long as it runs.
9. **User data.** The change adds no log line and no trace line. The names of its MBeans and of its registry entries hold the names of keyspaces, tables and indexes, as the names of the table metrics of Apache Cassandra do, and no key and no value of a row ([PRINCIPLE-035](../../process/principles.md#principle-035)).
10. **Documented and tested.** The reference page of section 13 and the tests of section 14.

No startup line and no WARN line of a degraded state are added: the feature has no switch and no degraded state. It adds no ERROR line.

## 9. Compatibility

1. **On-disk formats, schema and messages.** The change stores nothing and sends nothing. It adds no sstable component, no commit log entry, no schema object, no row of a system table and no message between nodes. So it records no version, no reader meets a value another release wrote, no file is read back after a crash, and no state is kept when a write is applied ([PRINCIPLE-084](../../process/principles.md#principle-084) to [PRINCIPLE-088](../../process/principles.md#principle-088) and [PRINCIPLE-089](../../process/principles.md#principle-089)).
2. **Surfaces touched.** JMX and the registry gain names in the domain `org.chronitondb.metrics`. No name of Apache Cassandra changes, and the suites of Apache Cassandra that section 14 names pass unchanged.
3. **A cluster whose nodes run different releases.** Each node keeps its own metrics, and no node reads those of another. A node that runs Apache Cassandra or a release without the feature has none of the MBeans, and a JMX client that asks such a node for one is told that the MBean does not exist. The reference page says so (REQ-CMPTM-027). Requests are not affected.
4. **Upgrade.** No prerequisite and no step. The metrics exist from the first start on a release with the feature, and start at zero at every start of a node, because they are kept in memory only. The reference page says so (REQ-CMPTM-030).
5. **Moving back.** No step. A node that moves back to Apache Cassandra, or to a release without the feature, has no MBean of the feature and nothing of it on disk. A dashboard or an alert that reads the metrics finds none on such a node.
6. **Settings.** None, so nodes cannot differ in one ([PRINCIPLE-024](../../process/principles.md#principle-024)).
7. **Removal.** The feature would be removed by taking its code out. Nothing stays behind on a node, because nothing is stored. The names of the metrics are kept for the line once a release has shipped them ([PRINCIPLE-082](../../process/principles.md#principle-082)).
8. **The other line.** The issue carries the line `chronitondb-sandbox` only. A later item that brings the feature to a line based on Apache Cassandra 6.0 designs its hooks again: section 4 shows that the constructor of `TableMetrics` and its release differ there, and that the registry accepts only the metric types on its list, to which the two types of the feature would be added as the edge of [PRINCIPLE-079](../../process/principles.md#principle-079) says.
9. **A later import from Apache Cassandra.** An import can meet each of the three edits. The two hooks are whole lines of their own, and the refactor is two new methods beside two methods that keep their names and their callers, so an import keeps them or reports a conflict.

## 10. Threat model and security

The change adds one kind of entry point: the MBeans of the feature, read over JMX. STRIDE for it:

1. **Spoofing and elevation of privilege.** The MBeans sit under the JMX access of the node, as every metric MBean of Apache Cassandra does. The change adds no access mode, no permission and no operation that changes anything: a timer MBean has read only attributes and the operation `values`, which returns numbers, and a counter MBean has one read only attribute.
2. **Tampering.** No input of a client reaches the metrics. A duration comes from the clock of the node, and the names come from the schema.
3. **Repudiation.** The change adds no action to audit.
4. **Information disclosure.** A JMX client that may list MBeans learns the names of keyspaces, tables and indexes from the names of the MBeans, and how long their compactions take. It learns the same names today from the table metrics of Apache Cassandra. No key and no value of a row is shown.
5. **Denial of service.** The memory of the feature grows with the number of table stores, by about 5.5 kilobytes each, beside the larger set of metrics Apache Cassandra keeps for the same store. Only a role that may create tables can add one. Where an operator has set the guardrail of Apache Cassandra on the number of tables, `tables_fail_threshold`, it bounds the metrics of the feature as it bounds those of Apache Cassandra.

The input the change handles is the names of keyspaces, tables and indexes, which the schema has already bounded to word characters: `SchemaConstants.isValidCharsName`, `src/java/org/apache/cassandra/schema/SchemaConstants.java:105`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. The checks of the names call it: `KeyspaceMetadata.validateKeyspaceName`, `src/java/org/apache/cassandra/schema/KeyspaceMetadata.java:65`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, `TableMetadata.validateTableName`, `src/java/org/apache/cassandra/schema/TableMetadata.java:514`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, and `IndexMetadata.validate`, `src/java/org/apache/cassandra/schema/IndexMetadata.java:125`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. Such a name, and the name of an index table with its one dot, is a valid value of a key of an MBean name without quoting. The change loads no code by a name a client supplies, needs no permission of its own, so it has no negative test of a permission, adds no audit entry and no limit, and maps no error to a client: it can fail no request.

## 11. Dependencies

No new dependency.

## 12. Compliance impact

The change makes no copy of user data. The metrics hold durations and counts, and their names hold the names of schema objects, which the metrics of Apache Cassandra for the same tables already hold. They are kept in the memory of the node and are gone when the node stops or the table is dropped. Nothing is written to disk, to a log, to a snapshot or to a backup, and nothing is sent to another node, so erasure, retention, masking, residency and cryptography are not affected. Access is the JMX access of the node. A metrics reporter that an operator configured exports the new names with the other metrics. The change adds no dependency, so the supply chain is unchanged, and it has no default to secure.

For operators: the feature has no setting. Who may read the metrics is set by the JMX access of the node, as for every metric of Apache Cassandra.

## 13. Documentation

1. The reference page `docs/reference/compaction-timing.md`, new, from the skeleton [page-compaction-timing.md](page-compaction-timing.md). It gives the six names of section 1, each with its kind, its unit and what one count is (REQ-CMPTM-022), the kinds of work that are timed and those that are not (REQ-CMPTM-023), that a compaction of the table `system.compaction_history` is timed (REQ-CMPTM-040), what the values of a timer mean and how a mean is worked out (REQ-CMPTM-024, REQ-CMPTM-025), what a timer and a counter show for a compaction longer than the histogram and for a measured time below zero (REQ-CMPTM-026, REQ-CMPTM-038, REQ-CMPTM-039), what a node without the feature holds (REQ-CMPTM-027) and that the metrics start at zero at each start of a node (REQ-CMPTM-030).
2. `NEWS-chronitondb.txt`, under the new features of the release that is not out yet: one entry that names the two metric types and the two metric names and points to the reference page (REQ-CMPTM-028).
3. The delta entry `docs/delta/compaction-timing.md` with its row in `docs/delta/README.md` (REQ-CMPTM-029, REQ-CMPTM-034).

Every new name, exactly: the JMX domain `org.chronitondb.metrics`, the metric types `CompactionTiming` and `IndexCompactionTiming`, the metric names `CompactionTime` and `CompactionTotalTime`, and the six MBean names of section 1. The change adds no yaml key, no option, no virtual table, no nodetool command and no error text.

Failure behaviour, as the reference page states it:

| Event | What an operator sees |
|---|---|
| A node restarts | Every metric of the feature starts at zero |
| A table, an index, a view or a keyspace is dropped | The table metrics of its stores are gone from JMX and from the registry |
| A compaction fails or is stopped before it completes | No metric of the feature changes |
| A node runs Apache Cassandra or a release without the feature | The node has none of the MBeans |
| A timed compaction ends | The timer and the counter of the table and those of the node rise |
| A table is created again under the name of a dropped table | Its metrics start at zero, as its table metrics of Apache Cassandra do |
| A compaction runs longer than 210 days | It counts once in the timer, as a compaction of 210 days, and the counter adds its whole time |
| A compaction task measures a time below zero | It counts once in the timer, in the lowest bucket of its histogram, and the counter adds nothing |
| The table `system.compaction_history` is compacted | The metrics of that table and those of the node rise, and the table gains no row for that compaction |

Known limitations, which the reference page states: the values of a timer other than its count describe the last minutes only. A compaction shows when it ends and not while it runs. Time a task waits before it runs is not part of the duration. A major compaction that Apache Cassandra splits into several tasks counts once for each task. Cleanup, scrub, verify, validation, anticompaction and builds are not timed. A tool that runs offline records nothing. No metric gives the time for each keyspace. A timer shows a compaction longer than 210 days as one of 210 days. The compaction history holds no row for a compaction of the table `system.compaction_history`, which the metrics count.

## 14. Testing

The levels follow [testing.md](../../process/testing.md#test-depth). The change is one an operator can observe, so it is proven through running nodes and, beside that, by unit tests. Every unit test class runs on the options of `test-latest`, and every in-JVM distributed test on the latest configuration, on the Java version of the line. The change touches compaction, so the tests also run with both sstable formats and in every test configuration [testing.md](../../process/testing.md#test-levels) asks for.

Nothing of the feature runs across nodes: each node times its own compactions and no replica takes part. So a run at replication factor 1 and 3 on the same data and a run across two data centres do not apply, because the feature returns no row and holds no replicated data ([PRINCIPLE-061](../../process/principles.md#principle-061)). The in-JVM cluster test runs on two nodes and reads the metrics of each.

This item adds no scenario, under waiver 1 of [Waivers](#waivers). Every requirement has one row in `ac-coverage.md` that names its JUnit test or the reason it is deliberately not tested.

The rows of the surface matrix of [testing.md](../../process/testing.md#test-depth) that apply: settings, startup and nodetool, in its part on JMX (tests 1 to 3 and 5: the MBeans over a JMX connection, on a unit test node and on each node of a cluster, with a restart), and concurrency or shared state (tests 1 and 5: several threads and several compactions at once, with the repeats of rule 7). The rows that do not apply, each with its reason. CQL and the native protocol: the change adds no statement and no result. Schema and the lists of virtual tables: it adds no schema object and no table. Data on disk: it stores nothing, and both sstable formats still run because it touches compaction. Between nodes: it sends nothing. Security: it states no grant and no refusal. Tools, real node processes and packaging: it changes no output of cqlsh, of nodetool or of a tool and nothing of a package, and the in-JVM cluster test reaches the MBeans of each node over a JMX connection, so no Python distributed test is planned.

No assertion, expected value or error text of a merged test of the project changes ([PRINCIPLE-065](../../process/principles.md#principle-065)): no merged test of the project reads the registry or the list of MBeans. No pre-existing test file of Apache Cassandra changes, and no Pinned listing line stands here: no test file and no test data file of Apache Cassandra on the line pins a complete list that the new metrics would join. Of the MBeans of a node, the stock test of the JMX getters reads only those whose domain starts with the package name of Apache Cassandra: `JMXGetterCheckTest.testAllValidGetters`, `test/distributed/org/apache/cassandra/distributed/test/jmx/JMXGetterCheckTest.java:98`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.

What each new test reads and what a breach looks like there:

1. `org.chronitondb.metrics.CompactionTimingMetricsTest`, a unit test on a node of `CQLTester` with its JMX server, `CQLTester.startJMXServer`, `test/unit/org/apache/cassandra/cql3/CQLTester.java:373`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. Background compaction is off for every table store of the node, those of the system keyspaces among them, so that the only compactions are those the test starts. Each test works on tables of its own, and reads from the node metrics only the count of the timer and the value of the counter, which only rise in these tests, so the order of the tests does not matter. `testNodeHoldsItsTimerAndItsCounter` reads the two MBeans of the node over JMX and looks up their two names in the registry: a breach is an MBean or a name that is missing, or a `Count` that cannot be read (REQ-CMPTM-001, REQ-CMPTM-002). `testEveryAttributeOfAnEmptyTimerReads` reads each attribute of the timer of a table that the test has just created, and calls `values`: a breach is a read that throws, a `Count` that is not 0, or an array, from the attribute `RecentValues` or from `values`, that is not 165 zeros. Each other attribute is compared with the same attribute of the empty timer `AnticompactionTime` that Apache Cassandra keeps for the same table, a number by `Double.compare`, under which a value that is no number equals itself: a breach is a difference (REQ-CMPTM-003). `testTableHoldsItsTimerAndItsCounter` creates a table, a materialized view and two tables of one name in two keyspaces, and reads a table of the system keyspace: a breach is a store without its two MBeans, or an MBean under another name (REQ-CMPTM-003, REQ-CMPTM-004). `testIndexTableHoldsItsTimerAndItsCounterUnderTheIndexType` creates a secondary index with an index table: a breach is a missing MBean, the type `CompactionTiming` or a scope other than `<table>.<index>` (REQ-CMPTM-005, REQ-CMPTM-006). `testCompactionRaisesTheFourMetricsOnce` flushes two sstables of a table, builds one compaction task over them and runs it, as `CompactionTaskTest.testTaskIdIsPersistedInCompactionHistory` of Apache Cassandra does, `test/unit/org/apache/cassandra/db/compaction/CompactionTaskTest.java:94`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. The test gives the task a tracker of its own, an object of the public interface `ActiveCompactionsTracker`, which reads the clock of the node when the task reports that it begins and when it reports that it has finished, at lines 213 and 249 of `CompactionTask.runMayThrow`. Both reports lie inside the measured time, so the time between them is a lower bound of the duration, and the time that the test measures round the run of the task is an upper bound. A breach is a count of the node or of the table that does not rise by exactly one, a counter of the table whose rise is below the whole microseconds of the lower bound or above those of the upper bound, node and table counters that rise by different amounts, an array from `values` of either timer in which another bucket rose than the one that holds the rise of the counter, or a table metric of another table store of the node that changed (REQ-CMPTM-007 to REQ-CMPTM-010, REQ-CMPTM-041). `testIndexTableCompactionCountsForTheIndexTableAndTheNode` compacts an index table: a breach is a count that rises for the base table, or one that does not rise for the index table or the node (REQ-CMPTM-007 to REQ-CMPTM-010, REQ-CMPTM-041). `testRecordStoresWholeMicroseconds` calls the recording with 12,400,000,999 nanoseconds and with 999 nanoseconds on a table store: a breach is a counter that does not rise by 12,400,000 and then by 0, or a timer whose bucket for 12,400,000 does not rise by one (REQ-CMPTM-008, REQ-CMPTM-010, REQ-CMPTM-013). `testTimerReportsMicroseconds` reads `DurationUnit` (REQ-CMPTM-014). `testTimerHasTheHistogramOf164Buckets` reads the length of `values`, which is 165 with the overflow bucket, and records 200 days: a breach is another length, a maximum that reads as the largest number or a mean that cannot be read (REQ-CMPTM-015). `testMeasuredTimeOutsideTheRangeIsBroughtIntoRange` calls the recording on a table store with a measured time of -1 nanosecond and of the smallest number a `long` holds: a breach is a call that throws (REQ-CMPTM-032, problem 2), a count of the timer that does not rise by one for each call, a count that rises in another bucket than the lowest, a `Min` of the timer of the table that does not read 0 or a `Max` that does not read 1 after the two calls, or a counter that changes (REQ-CMPTM-036). It then calls the recording with 0 nanoseconds, with the upper edge of the highest bucket, which is 18,165,375,903,306,000 nanoseconds, with one microsecond more than that edge and with the largest number a `long` holds: a breach is a call that throws (REQ-CMPTM-032), a counter that does not rise by the whole microseconds of each value (REQ-CMPTM-008, REQ-CMPTM-010), a highest bucket that does not rise by one for each of the last three values, a last element of the array from `values` that is not 0, a `Max` that does not read 18,165,375,903,306 or a `Mean` that cannot be read (REQ-CMPTM-013, REQ-CMPTM-037, problem 5). `testNamesLikeAMetricHoldTheirMetrics` creates a keyspace and tables named `CompactionTime` and `CompactionTotalTime`, an index of such a name, a table with the longest name the schema accepts and a quoted name with capital letters, compacts each and drops each: a breach is a statement that fails, a store without its MBeans under the names of REQ-CMPTM-003 to REQ-CMPTM-006, a count that does not rise or a metric left after the drop (REQ-CMPTM-018, problem 1). `testNoMetricOfTheFeatureInTheDomainOfApacheCassandra` lists the MBeans of the domain `org.apache.cassandra.metrics`: a breach is one whose type or name is one of the feature's (REQ-CMPTM-019). `testRecordingAllocatesLessThanOneByteForEachCall` reads the bytes the thread has allocated before and after one million calls, after a warm up: a breach is one million bytes or more (REQ-CMPTM-021). `testConcurrentRecordingLosesNoCount` records from eight threads at once: a breach is a count or a counter below the sum of the calls (REQ-CMPTM-007 to REQ-CMPTM-010, problem 7). `testCreateReservoirOfApacheCassandraIsUnchanged` calls the method `CassandraMetricsRegistry.createReservoir` with one argument for each value of `TimeUnit`. For each unit it also builds the reservoir of the base by the statements of the base: for nanoseconds a `DecayingEstimatedHistogramReservoir` from the constructor without arguments, and for every other unit one from `DEFAULT_ZERO_CONSIDERATION`, `LOW_BUCKET_COUNT` and `DEFAULT_STRIPE_COUNT`. The test updates the reservoir of the method with numbers of nanoseconds and the reservoir of the base with the same numbers as `TimeUnit.convert` gives them in the unit: zero, the largest number a `long` holds and, for each bucket edge that a `long` of nanoseconds reaches, the last nanosecond that is cut to the edge and the first nanosecond after it. A breach is a reservoir of the method that has another class than the base gives for the unit, another `size`, another number of stripes, which the test reads from the reservoir under a `ScalingReservoir` through its private field `delegate`, or an array from `getSnapshot().getValues()` that differs from that of the reservoir of the base (REQ-CMPTM-035, problem 10).
2. `org.chronitondb.metrics.CompactionTimingOperationsTest`, a unit test on a node of `CQLTester`, with background compaction off for every table store of the node, those of the system keyspaces among them, but where the test turns it on for a table of its own. `testEachKindOfCompactionIsTimed` runs a background compaction, a tombstone compaction, a major compaction, a compaction of a token range, a compaction of one partition, a user defined compaction and the work of `upgradesstables`, `recompress_sstables`, `garbagecollect` and `relocatesstables`, each on a table of each compaction strategy that can run it: a breach is a kind after which the count of the table and of the node did not rise by the number of new rows of the history (REQ-CMPTM-007 to REQ-CMPTM-010). The upgrade of an sstable that a node starts by itself needs an sstable of an older version, which a node of `CQLTester` does not write, so this test does not run it. A suite of Apache Cassandra runs that upgrade through the second hook, unchanged: `LegacySSTableTest.testAutomaticUpgrade`, `test/unit/org/apache/cassandra/io/sstable/LegacySSTableTest.java:461`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. The code review reads that the statement at line 396 of `CompactionManager.java` runs a compaction task. `testCompactionOfTheHistoryTableIsTimed` writes two sstables of the table `system.compaction_history`, each by a compaction of another table and a flush. It then reads the metrics, builds one compaction task over the two sstables and runs it, as `testCompactionRaisesTheFourMetricsOnce` does: a breach is a count of that table or of the node that does not rise by exactly one, or counters of the node and of that table that rise by different amounts (REQ-CMPTM-007 to REQ-CMPTM-010, for the table that DEC-CMPTM-0001 names). `testOtherWorkOnTheCompactionThreadsIsNotTimed` runs a cleanup, a scrub, a verify, a validation, an anticompaction, an index build, a view build and a move of one sstable to another level. The test reads every metric of the feature in the registry, those of the node and those of every table store, before and after each kind of work, while background compaction is off and no other compaction runs: a breach is a count of a timer or a value of a counter that differs (REQ-CMPTM-012). `testRunThatDoesNotCompleteIsNotTimed` covers three cases: a major compaction of a table with no sstable, a compaction stopped while it runs, and a compaction whose write of the history row fails. For each the test reads every metric of the feature in the registry before and after, while background compaction is off and no other compaction runs: a breach is a count of a timer or a value of a counter that differs (REQ-CMPTM-011). One failure is injected, with ByteBuddy, because the real component cannot be made to produce it: `SystemKeyspace.updateCompactionHistory` throws. A task that runs offline in a tool runs in no node, and no test covers it: the code review reads that the statement of the second hook stands after the return for an offline transaction at lines 255 to 256.
3. `org.chronitondb.metrics.CompactionTimingReleaseTest`, a unit test on a node of `CQLTester` with its JMX server. `testDropRemovesTheTableMetrics` drops a table, an index, a materialized view and a keyspace: a breach is a registry name that still holds the name of the dropped object, or an MBean that JMX still finds, where the test expects `InstanceNotFoundException` (REQ-CMPTM-016). `testCompactionThatEndsAfterTheDropRegistersNothing` keeps the table store, drops the table and then calls the recording on the store: a breach is a registry name or an MBean of the store, or a count of the node that did not rise (REQ-CMPTM-017, REQ-CMPTM-007). `testTableCreatedAgainStartsAtZero` drops a table that has a count and creates it again: a breach is a count that is not 0 (REQ-CMPTM-016, problem 3). `testManyTablesCreatedAndDroppedLeaveNothing` creates and drops 200 tables: a breach is a registry that holds more names of the feature after than before (REQ-CMPTM-016, problem 3). `testSecondStoreOfOneTableSharesItsMetrics` builds a second table store for a table that has one, without the bookkeeping of a node, as `DiskBoundaryManagerTest.MockCFS` of Apache Cassandra does: a breach is a constructor that throws, or a duration recorded on the second store that does not count in the MBeans of the table (REQ-CMPTM-003, REQ-CMPTM-004, REQ-CMPTM-033, problem 1). The test then releases the metrics of the second store by a call of `TableMetrics.release` and calls the recording on the first: a breach is a registry name or an MBean of the table that is left after the release (REQ-CMPTM-016), one that is there again after the recording (REQ-CMPTM-017), a recording that throws, or a count of the node that does not rise (REQ-CMPTM-007). `testReleaseCompletesWhenTheNamesAreGone` removes the two table metrics of a table from the registry by their registry names alone, as `KeyCacheCqlTest.clearCache` of Apache Cassandra removes every name, which leaves their MBeans in JMX, and then drops the table: a breach is a `DROP TABLE` that fails, a name in the registry that still holds the name of the dropped table, or an MBean of the feature for that table that JMX still finds (REQ-CMPTM-031, problem 3).
4. `org.chronitondb.metrics.CompactionTimingPageTest`, a unit test that reads the reference page, `NEWS-chronitondb.txt` and the delta entry as text from the project root, and the MBeans from a node. `testPageGivesEachNameWithItsKindUnitAndCount`: a breach is an MBean of the feature on the node whose name pattern the page does not give with its kind, its unit and its count, or a name on the page that the node does not hold (REQ-CMPTM-022). `testPageSaysWhichWorkIsTimed`: a breach is a kind of work of DEC-CMPTM-0001 that the page does not name on its side (REQ-CMPTM-023). `testPageSaysTheValuesOfATimerAreRecent` (REQ-CMPTM-024), `testPageSaysHowTheMeanIsWorkedOut` (REQ-CMPTM-025), `testPageGivesTheRangeOfTheHistogram`, which compares the number on the page with the last bucket offset of a timer of the node (REQ-CMPTM-026), `testPageSaysWhatANodeWithoutTheFeatureHolds` (REQ-CMPTM-027), `testPageSaysTheMetricsStartAtZeroAtEachStart` (REQ-CMPTM-030), `testPageSaysACounterAddsTheWholeDuration` (REQ-CMPTM-038), `testPageSaysATimeBelowZeroCountsAsZero` (REQ-CMPTM-039) and `testPageSaysTheHistoryTableIsTimed` (REQ-CMPTM-040): a breach is a page without the statement. `testNewsNamesTheMetrics` (REQ-CMPTM-028) and `testDeltaEntryNamesTheHooks` (REQ-CMPTM-029): a breach is a file without one of the names. `testDeltaEntryHoldsEachHookLine` reads the files `TableMetrics.java`, `CompactionTask.java` and `CassandraMetricsRegistry.java` as text from the project root: a breach is a line that the delta entry does not hold word for word, where the line names `CompactionTimingMetrics` or `compactionTiming` in one of the first two files, or is a line of one of the four methods of the third file that the third edit of section 3 names (REQ-CMPTM-034, problem 8).
5. `org.chronitondb.metrics.test.CompactionTimingNodesTest`, an in-JVM distributed test on two nodes, each reached over a JMX connection, as `JMXGetterCheckTest` of Apache Cassandra reaches its nodes. `testEachNodeTimesItsOwnCompactions` creates a table with an index at replication factor 2, writes through the driver, flushes and compacts on node 1 only: a breach is a node without the MBeans of the node, of the table or of the index table, a count on node 1 that did not rise, or a count of the table on node 2 that rose (REQ-CMPTM-001 to REQ-CMPTM-010). `testConcurrentCompactionsAllCount` compacts several tables at once on one node with four compaction threads: a breach is a count of the node whose rise is not the sum of the rises of the counts of every table store of that node, each read while no compaction runs (REQ-CMPTM-007, REQ-CMPTM-009, problem 7). `testDropRemovesTheMetricsOnEachNode` drops the table: a breach is an MBean of the table left on either node (REQ-CMPTM-016). `testRestartStartsTheMetricsAtZero` restarts node 1: a breach is a count of the table that is not 0 after the restart (REQ-CMPTM-030).
6. `org.chronitondb.metrics.upgrade.CompactionTimingUpgradeTest`, an in-JVM upgrade test on two nodes, from Apache Cassandra 5.0.9, the release that `tools/chronitondb/upgrade-source.txt` pins, to the change and back. `testMetricsOnEachNodeThroughUpgradeAndRollback` writes rows, upgrades node 1, reads and writes through both nodes, compacts on both, then moves node 1 back and reads every row: a breach is a registry of the 5.0.9 node that holds a name of the feature, an upgraded node whose count did not rise, a read or a write that fails while the nodes differ, a row that is missing after the move back, or a name of the feature in the registry of the node that moved back (REQ-CMPTM-027, [PRINCIPLE-062](../../process/principles.md#principle-062)). The test reads the registry by name inside each node, because a node of 5.0.9 has no class of the project.

The edge cases of the requirements, each with its test: no compaction yet (test 1), one and many compactions (tests 1, 2 and 5), the limits of a measured time, the smallest number, -1, 0, 200 days, the upper edge of the histogram, one microsecond more and the largest number (test 1), names like a metric, the longest name, a quoted name, one table name in two keyspaces and a name used again after a drop, a second store of one table with its release, and a release whose names are gone (tests 1 and 3), concurrent use (tests 1 and 5), a compaction of the table `system.compaction_history` and a failure of the write of the history row (test 2), a restart (test 5) and many tables (test 3). A node that is down times nothing and has no test of its own, because no other node reads its metrics.

The callers of what the change edits, and the tests that show them unaffected. The constructor of `TableMetrics` is called by the constructor of the table store only, so every test that starts a node builds every system table through it. `CompactionTask.runMayThrow` is run by every compaction of every strategy, and the suites of Apache Cassandra named below run them unchanged. The registry and the JMX server gain names: `TableMetricsTest.testMetricsCleanupOnDrop`, `test/unit/org/apache/cassandra/metrics/TableMetricsTest.java:388`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, fails on any registry name that holds the name of a dropped table, so it also catches a table metric of the feature that is left behind. `KeyCacheCqlTest.clearCache`, `test/unit/org/apache/cassandra/cql3/KeyCacheCqlTest.java:602`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, removes every name from the registry while the node runs, so the tests of that class build table stores and release them on a registry that has lost the metrics of the feature: such a release finds its names gone and completes all the same (REQ-CMPTM-031). `CassandraMetricsRegistry.createReservoir` is called by `CassandraMetricsRegistry.timer` and by the constructor of `LatencyMetrics`, and both take their reservoir from the method with one argument. `testCreateReservoirOfApacheCassandraIsUnchanged` compares what that method returns with the reservoir of the base for every unit, and the suites of Apache Cassandra on its metrics, named below, run unchanged. Every timer that Apache Cassandra makes through `CassandraMetricsRegistry.timer` passes the two statements that the refactor moves, and two suites of Apache Cassandra read such a timer, unchanged. `TableMetricsTest.testRegularStatementsExecuted`, `test/unit/org/apache/cassandra/metrics/TableMetricsTest.java:146`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, reads the count of the timer `CoordinatorWriteLatency` of a table after ten writes, a timer that `TableMetrics.createTableTimer`, `src/java/org/apache/cassandra/metrics/TableMetrics.java:1097`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, makes through that method. `QueryMetricsTest.testSameIndexNameAcrossKeyspaces`, `test/unit/org/apache/cassandra/index/sai/metrics/QueryMetricsTest.java:41`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, reads from its MBean over JMX the count of the timer `PostFilteringReadLatency`, which `TableQueryMetrics.TableQueryMetrics`, `src/java/org/apache/cassandra/index/sai/metrics/TableQueryMetrics.java:50`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, makes through that method.

The code review reads what no test shows: that the change adds no setting, no system property and no command (REQ-CMPTM-020), that the three files of Apache Cassandra change by the edits section 3 names and by nothing else, that the two statements of the first hook are the last of the constructor and the statement of the second hook the last of its method, that the recording holds no lock and no catch, and that the delta entry says of each edit what the diff shows.

The parity suite does not exist on this line yet. Until it exists, the stock suites named below pass unchanged, as exit criterion 4 of [testing.md](../../process/testing.md#exit-criteria) says.

### Tests for this change

org.chronitondb.metrics.CompactionTimingMetricsTest
org.chronitondb.metrics.CompactionTimingOperationsTest
org.chronitondb.metrics.CompactionTimingReleaseTest
org.chronitondb.metrics.CompactionTimingPageTest
org.chronitondb.metrics.test.CompactionTimingNodesTest
org.chronitondb.metrics.upgrade.CompactionTimingUpgradeTest

### Existing suites at risk

org.apache.cassandra.metrics.TableMetricsTest
org.apache.cassandra.metrics.KeyspaceMetricsTest
org.apache.cassandra.metrics.TrieMemtableMetricsTest
org.apache.cassandra.metrics.CassandraMetricsRegistryTest
org.apache.cassandra.metrics.DecayingEstimatedHistogramReservoirTest
org.apache.cassandra.metrics.LatencyMetricsTest
org.apache.cassandra.index.sai.metrics.QueryMetricsTest
org.apache.cassandra.cql3.KeyCacheCqlTest
org.apache.cassandra.db.compaction.CompactionTaskTest
org.apache.cassandra.db.compaction.CompactionsTest
org.apache.cassandra.db.compaction.CompactionsCQLTest
org.apache.cassandra.db.compaction.CancelCompactionsTest
org.apache.cassandra.db.compaction.SingleSSTableLCSTaskTest
org.apache.cassandra.db.SecondaryIndexTest
org.apache.cassandra.io.sstable.LegacySSTableTest
org.apache.cassandra.tools.nodetool.CompactionHistoryTest
org.apache.cassandra.tools.StandaloneSplitterTest
org.apache.cassandra.distributed.test.metric.TableMetricTest
org.apache.cassandra.distributed.test.jmx.JMXGetterCheckTest
org.apache.cassandra.distributed.test.SecondaryIndexCompactionTest
org.chronitondb.virtual.upgrade.JvmViewsUpgradeTest

### Apache Cassandra suites run unchanged

org.apache.cassandra.metrics.TableMetricsTest
org.apache.cassandra.metrics.KeyspaceMetricsTest
org.apache.cassandra.metrics.TrieMemtableMetricsTest
org.apache.cassandra.metrics.CassandraMetricsRegistryTest
org.apache.cassandra.metrics.DecayingEstimatedHistogramReservoirTest
org.apache.cassandra.metrics.LatencyMetricsTest
org.apache.cassandra.index.sai.metrics.QueryMetricsTest
org.apache.cassandra.cql3.KeyCacheCqlTest
org.apache.cassandra.db.compaction.CompactionTaskTest
org.apache.cassandra.db.compaction.CompactionsTest
org.apache.cassandra.db.compaction.CompactionsCQLTest
org.apache.cassandra.db.compaction.CancelCompactionsTest
org.apache.cassandra.db.compaction.SingleSSTableLCSTaskTest
org.apache.cassandra.db.SecondaryIndexTest
org.apache.cassandra.io.sstable.LegacySSTableTest
org.apache.cassandra.tools.nodetool.CompactionHistoryTest
org.apache.cassandra.tools.StandaloneSplitterTest
org.apache.cassandra.distributed.test.metric.TableMetricTest
org.apache.cassandra.distributed.test.jmx.JMXGetterCheckTest
org.apache.cassandra.distributed.test.SecondaryIndexCompactionTest

### Tracing test

org.chronitondb.metrics.CompactionTimingMetricsTest

### Formats and configurations

yes

## 15. Not covered and follow-ups

What stays out, each with the decision that put it out:

1. The time of cleanup, scrub, verify, validation, anticompaction, an index build and a view build: DEC-CMPTM-0001.
2. The time of a compaction that fails or is stopped: DEC-CMPTM-0001. CASSANDRA-14987 asks Apache Cassandra for counts of interrupted compactions and is open.
3. A switch or a setting: DEC-CMPTM-0004.
4. A timer for each keyspace: the issue asks for the node and for each table.
5. A virtual table or a nodetool command that shows the metrics: the issue asks for metrics.

Candidate issues for what was found on the way:

1. Bringing the feature to a line based on Apache Cassandra 6.0, with the hooks section 9 names.
2. One page that lists every metric of the project. This item documents its metrics on the page of the feature, as the merged records of the release version and of the commit log disk check do for theirs.
3. Whether the duration of a compaction is worth offering to Apache Cassandra as a metric of its own types. The maintainers decide whether to offer anything.
4. The merged design records whose code is not on the line yet also plan an edit to `docs/delta/README.md` and to `NEWS-chronitondb.txt`. Whichever change merges later keeps the lines of both.

## New terms

1. **Timed compaction**: a run of a compaction task that completes, as the words of this record define it. In the reference page "a timed compaction". It has no name in code or CQL.
2. **Compaction time**: the duration of a timed compaction as the metrics show it. In code the class `CompactionTimingMetrics`, in JMX the types `CompactionTiming` and `IndexCompactionTiming` with the names `CompactionTime` and `CompactionTotalTime`, in the docs "compaction time".

## Where problems could occur

1. **A node does not start, or a table cannot be created.** The first hook runs while the node builds a table store. If the making of the table metrics threw there, for a name of a keyspace, a table or an index or for a metric that is already registered, the store would not be built: a node would not start when the store is one of a system keyspace, and a `CREATE TABLE`, a `CREATE INDEX` or a `CREATE MATERIALIZED VIEW` would fail on that node. The table metrics that Apache Cassandra registered for that store before the hook ran would then stay in the registry and in JMX, with no store to release them. From the constructor of `CompactionTimingMetrics` and the names it builds.
2. **Every compaction of a node ends with an error.** The second hook runs at the end of each compaction task. If the recording threw, the task would end with an exception after its new sstables are in place: an error in the log for each compaction, a `nodetool compact`, `upgradesstables`, `garbagecollect` or `relocatesstables` that reports a failure, and a background compaction that is not started again at once, so that sstables pile up and reads slow down. No row of data would be lost, because the new sstables are finished before the statement. From `CompactionTimingMetrics.record`.
3. **The table metrics of a dropped table stay.** The registry and JMX would keep names of tables that no longer exist, a node on which tables are created and dropped often would hold more and more memory, and a table created again under the same name would show the counts of the old one. A release of the feature that threw would also stop the release of the metrics of Apache Cassandra for the same store, which the same loop releases. From the release of `CompactionTimingMetrics` and from a recording that comes after it.
4. **A wrong value.** A duration shown in the wrong unit, a compaction counted twice or not at all, the time of an index table added to its base table, work counted that is no timed compaction, a counter that falls after a measured time below zero, or a page that lets an operator read the fading values of a timer as a mean since the start. An operator would then alert on a wrong number or miss a slow table. From the recording, the choice of the type and the reference page.
5. **A long compaction falls out of the histogram.** With a histogram that ends too early, or with a recording that lets a value reach the overflow bucket, the maximum of a timer would read as the largest number and a read of the mean would fail after one long compaction. Each read of a percentile would also ask Apache Cassandra for its line at WARN of an overflowed histogram, which one logger limits for all the histograms of a node together. From the building of the timer and from the recording.
6. **Compaction is slower or the node holds more memory than expected.** The recording could allocate or take a lock on the compaction thread, or a table store could hold much more than the two metrics. From the recording and the building of the timer.
7. **Counts are lost when compactions end at the same time.** Several compaction threads update the node metrics, and two tasks of one table update the same table metrics. A lost update would make the count of the node differ from the sum of the tables. From the recording.
8. **A hook is lost in a later import.** If an import from Apache Cassandra dropped one of the two hooks, the metrics would stay at zero or the table metrics would be missing, with no error. From the two hooks in files of Apache Cassandra.
9. **The documentation is wrong.** A name on the reference page that the node does not hold, or a missing statement on what is not timed. An operator would look for an MBean that does not exist. From the reference page, `NEWS-chronitondb.txt` and the delta entry.
10. **A timer of Apache Cassandra changes.** The third edit moves the statements by which the method `CassandraMetricsRegistry.createReservoir` builds its reservoir for every unit but nanoseconds. The timers of `CassandraMetricsRegistry.timer` and the latency timers of Apache Cassandra take their reservoir from that method. If the move changed the bucket offsets, the zero flag, the stripes or the scaling of what the method returns, those timers would show other values or a wrong unit, with no error. The edit also moves the two statements by which `CassandraMetricsRegistry.timer` registers a timer and its MBean. If that move lost one of them, a timer of Apache Cassandra would be missing from the registry or from JMX. From the refactor of `CassandraMetricsRegistry.createReservoir` and of `CassandraMetricsRegistry.timer`.

### Test plan

1. Problem 1: `CompactionTimingMetricsTest.testNamesLikeAMetricHoldTheirMetrics`, which creates stores under the names most likely to clash and under the longest and the quoted names, `testTableHoldsItsTimerAndItsCounter` and `testIndexTableHoldsItsTimerAndItsCounterUnderTheIndexType`, and `CompactionTimingReleaseTest.testTableCreatedAgainStartsAtZero` and `testSecondStoreOfOneTableSharesItsMetrics`, which register a name a second time. Every test that starts a node builds every table store of the system keyspaces through the hook, and the upgrade test starts a node on data of Apache Cassandra 5.0.9.
2. Problem 2: `CompactionTimingMetricsTest.testMeasuredTimeOutsideTheRangeIsBroughtIntoRange` and `testRecordStoresWholeMicroseconds`, `CompactionTimingOperationsTest.testEachKindOfCompactionIsTimed`, which ends each kind of compaction through the hook, `CompactionTimingReleaseTest.testCompactionThatEndsAfterTheDropRegistersNothing`, and the compaction suites of Apache Cassandra that run unchanged.
3. Problem 3: `CompactionTimingReleaseTest.testDropRemovesTheTableMetrics`, `testCompactionThatEndsAfterTheDropRegistersNothing`, `testTableCreatedAgainStartsAtZero`, `testManyTablesCreatedAndDroppedLeaveNothing`, `testSecondStoreOfOneTableSharesItsMetrics` and `testReleaseCompletesWhenTheNamesAreGone`, `CompactionTimingNodesTest.testDropRemovesTheMetricsOnEachNode`, and `TableMetricsTest.testMetricsCleanupOnDrop` of Apache Cassandra.
4. Problem 4: `CompactionTimingMetricsTest.testRecordStoresWholeMicroseconds`, `testMeasuredTimeOutsideTheRangeIsBroughtIntoRange`, `testTimerReportsMicroseconds`, `testCompactionRaisesTheFourMetricsOnce` and `testIndexTableCompactionCountsForTheIndexTableAndTheNode`, the four tests of `CompactionTimingOperationsTest`, and `CompactionTimingPageTest.testPageSaysTheValuesOfATimerAreRecent` and `testPageSaysHowTheMeanIsWorkedOut`.
5. Problem 5: `CompactionTimingMetricsTest.testTimerHasTheHistogramOf164Buckets` and `testMeasuredTimeOutsideTheRangeIsBroughtIntoRange`, and `CompactionTimingPageTest.testPageGivesTheRangeOfTheHistogram`.
6. Problem 6: `CompactionTimingMetricsTest.testRecordingAllocatesLessThanOneByteForEachCall` and the paired runs of `CompactionBench` of section 7. The memory of a table store is not tested: the code review reads that a store makes one timer and one counter, and `CompactionTimingReleaseTest.testManyTablesCreatedAndDroppedLeaveNothing` shows that the registry does not grow.
7. Problem 7: `CompactionTimingMetricsTest.testConcurrentRecordingLosesNoCount` and `CompactionTimingNodesTest.testConcurrentCompactionsAllCount`, each repeated as rule 7 of [testing.md](../../process/testing.md#test-depth) asks.
8. Problem 8: every test of `CompactionTimingMetricsTest` that reads a count after a compaction fails when the second hook is gone, and every test that reads a table MBean fails when the first is gone. `CompactionTimingPageTest.testDeltaEntryHoldsEachHookLine` fails when a line of a hook changes and the delta entry does not. The tests run on every import, because an import runs the tests of the project.
9. Problem 9: every test of `CompactionTimingPageTest`.
10. Problem 10: `CompactionTimingMetricsTest.testCreateReservoirOfApacheCassandraIsUnchanged`, and the suites of Apache Cassandra `CassandraMetricsRegistryTest`, `DecayingEstimatedHistogramReservoirTest`, `LatencyMetricsTest` and `TableMetricsTest`, which run unchanged. For the move in `timer`: `TableMetricsTest.testRegularStatementsExecuted` and `QueryMetricsTest.testSameIndexNameAcrossKeyspaces` of Apache Cassandra, which read a timer made through that method and run unchanged.

## Planned file list

```
src/java/org/chronitondb/metrics/CompactionTimingMetrics.java new
src/java/org/apache/cassandra/metrics/TableMetrics.java stock
src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java stock
src/java/org/apache/cassandra/db/compaction/CompactionTask.java stock
test/unit/org/chronitondb/metrics/CompactionTimingMetricsTest.java test
test/unit/org/chronitondb/metrics/CompactionTimingOperationsTest.java test
test/unit/org/chronitondb/metrics/CompactionTimingReleaseTest.java test
test/unit/org/chronitondb/metrics/CompactionTimingPageTest.java test
test/distributed/org/chronitondb/metrics/test/CompactionTimingNodesTest.java test
test/distributed/org/chronitondb/metrics/upgrade/CompactionTimingUpgradeTest.java test
docs/reference/compaction-timing.md new
docs/delta/compaction-timing.md new
docs/delta/README.md edit
NEWS-chronitondb.txt edit
```

The three stock files carry the edits of section 3 and nothing else. The coverage file and the page skeleton next to this record are not in the list: they change only with this record.

### Shared with open items

| Item | Shared file | Kind |
|---|---|---|
| #221 | NEWS-chronitondb.txt | soft |
| #221 | docs/delta/README.md | soft |

Two pull requests are open on the repository, as listed on 2026-12-17: #224, the code of issue #221, and #225, a change to the design record of the same issue. #224 adds an entry of its own to the new features of `NEWS-chronitondb.txt` and a row of its own to the index of `docs/delta/README.md`, and this item adds another entry and another row. Neither item changes a line of the other, and whichever of the two merges later keeps the lines of both. #225 changes its own design directory, its review record and the generated index pages, and no file of the list above. Item 4 of the candidate issues of section 15 names the merged design records whose code is not written yet and that plan edits to files of this list.

### Waivers

1. [testing.md, Scenarios](../../process/testing.md#scenarios), item 6: the designer writes the scenarios of a feature item in the design record's pull request, tagged `@wip`. Waived because nothing that runs a scenario exists on this line: [testing.md, Test levels](../../process/testing.md#test-levels) says that the scenario module `test/bdd/` and its shared step library are not built yet, and the test framework they need is a dependency that only an item of its own adds ([PRINCIPLE-049](../../process/principles.md#principle-049)). A scenario written now could not fail before the code and pass after it. Every requirement is proven instead by a JUnit test with one row in `ac-coverage.md`, or stands there with the reason it is not tested ([PRINCIPLE-063](../../process/principles.md#principle-063)).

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

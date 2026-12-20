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

# DEC-CMPTM-0001. Compaction time is measured for each run of a compaction task that completes

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-16 |
| Deciders | The maintainers |
| References | Issue #220, the [design record](../design-record.md), [PRINCIPLE-033](../../../process/principles.md#principle-033), [PRINCIPLE-054](../../../process/principles.md#principle-054), [PRINCIPLE-057](../../../process/principles.md#principle-057) |
| Areas | observability, storage |
| Supersedes | None |

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Context and problem statement](#context-and-problem-statement)
- [Considered options](#considered-options)
- [Decision outcome](#decision-outcome)
  - [Consequences](#consequences)
- [More information](#more-information)

## Context and problem statement

Issue #220 asks that an operator can read from the metrics of a node how long its compactions take, for the whole node and for each table. Apache Cassandra® runs several kinds of work on its compaction threads, and the issue does not say which of them count as a compaction. The answer decides what one count of the new metrics is, so it is fixed before the design.

The facts were read in ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, in files that the line does not change against its base, Apache Cassandra cassandra-5.0 at `76550e931481`.

1. A compaction task measures its own duration. When it has finished its new sstables, it writes one row to the table `system.compaction_history`, logs one line at INFO and adds the bytes it wrote to the counter `CompactionBytesWritten` of the table: `CompactionTask.runMayThrow`, `src/java/org/apache/cassandra/db/compaction/CompactionTask.java:259`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, for the duration, with line 272 for the row, lines 275 to 290 for the log line and line 299 for the counter. The row holds no duration. The duration stands only in the log line.
2. The same method runs each of these kinds of work: a background compaction, the tombstone compaction of one sstable among them, the upgrade of an sstable that a node starts by itself where the setting `automatic_sstable_upgrade` is on, a major compaction, a compaction of the sstables of a token range or of given partitions, a user defined compaction, and the work of `nodetool upgradesstables`, `nodetool recompress_sstables`, `nodetool garbagecollect` and `nodetool relocatesstables`. Eight statements run a compaction task in a node: `CompactionManager.BackgroundCompactionCandidate.run`, `src/java/org/apache/cassandra/db/compaction/CompactionManager.java:374`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, `CompactionManager.BackgroundCompactionCandidate.maybeRunUpgradeTask`, `CompactionManager.java:396`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, `CompactionManager.performSSTableRewrite`, `CompactionManager.java:612`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, `CompactionManager.performGarbageCollection`, `CompactionManager.java:741`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, `CompactionManager.relocateSSTables`, `CompactionManager.java:809`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, `CompactionManager.submitMaximal`, `CompactionManager.java:1018`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, `CompactionManager.forceCompaction`, `CompactionManager.java:1065`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, and `CompactionManager.submitUserDefined`, `CompactionManager.java:1276`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
3. Cleanup, scrub, verify, validation for repair, anticompaction, an index build and a view build run on the compaction threads too. They do not run that method. Two tasks that the compaction strategies of a table hand out as background work do not run it either, and neither writes an sstable. The move of one sstable to another level under the leveled compaction strategy changes the metadata of that sstable: `SingleSSTableLCSTask.runMayThrow`, `src/java/org/apache/cassandra/db/compaction/SingleSSTableLCSTask.java:67`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. The move of sstables out of a finished repair changes the metadata of its sstables or, where they are the transient sstables of a repair that completed, marks them obsolete, at lines 519 to 531 of its method: `PendingRepairManager.RepairFinishedCompactionTask.runMayThrow`, `src/java/org/apache/cassandra/db/compaction/PendingRepairManager.java:516`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
4. For a compaction of the table `system.compaction_history` itself Apache Cassandra writes no row to that table, because the row would cause the next compaction of it: `SystemKeyspace.updateCompactionHistory`, `src/java/org/apache/cassandra/db/SystemKeyspace.java:636` to `638`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. The task logs its line and adds to the counter as it does for any other table.

In this record a run of a compaction task "completes" when it has run the statement of fact 1 that adds to the counter of the table, which is the last statement of Apache Cassandra in the method. By then it has finished its new sstables, written its row to the compaction history, where Apache Cassandra writes one, and logged its line.

## Considered options

1. Every run of a compaction task that completes, on every table.
2. Every run of a compaction task that completes, but for the runs on the table `system.compaction_history`, so that one count of the new metrics is one row of that table.
3. Every kind of work that runs on the compaction threads, cleanup, scrub, verify, validation, anticompaction and the builds among them.

## Decision outcome

Chosen option: "Every run of a compaction task that completes, on every table", because these are the runs an operator already knows as the compactions of a node, from the compaction history and from the lines the tasks log, and because the feature then has one rule for every table ([PRINCIPLE-054](../../../process/principles.md#principle-054)). The second option would repeat in the feature a condition that Apache Cassandra makes for one table, and the compaction time of that table would never show. The other kinds of work of the third option have no common end point and no record of their own to compare with, and Apache Cassandra already times anticompaction and validation in metrics of their own.

1. The node MUST time each run of a compaction task that completes, whatever started the task: a background compaction, a tombstone compaction among them, the upgrade of an sstable that a node starts by itself, a major compaction, a compaction of the sstables of a token range or of given partitions, a user defined compaction, and the work of `nodetool upgradesstables`, `nodetool recompress_sstables`, `nodetool garbagecollect` and `nodetool relocatesstables`.
2. The node MUST time such a run on the table `system.compaction_history` as on every other table.
3. The node MUST NOT time cleanup, scrub, verify, validation, anticompaction, an index build, a view build, the move of one sstable to another level or the move of sstables out of a finished repair.
4. The node MUST NOT time a run of a compaction task that fails or is stopped before it completes.
5. The time MUST be kept for the whole node and for each table.

### Consequences

- Good: for every table but `system.compaction_history`, each count of the new metrics goes with one row written to the compaction history and one line in the log.
- Good: the duration is the one the task already measures, so the metric and the log line agree.
- Good: every table shows its compaction time by one rule, with no condition on the name of a table.
- Bad: the compaction history holds no row for the compactions of the table `system.compaction_history`, which the metrics count.
- Bad: a compaction that fails or is stopped leaves no time, so the metrics do not show time spent on work that was lost.
- Bad: time a task waits before it starts is not part of its duration.
- Bad: a major compaction that Apache Cassandra splits into several tasks counts once for each task.

## More information

- The [design record](../design-record.md): section 1 for the terms and the requirements, section 13 for what the reference page says about the kinds of work that are not timed.
- [DEC-CMPTM-0002](DEC-CMPTM-0002-compaction-time-is-a-timer-in-microseconds-with-a-counter-of-total-time.md) for the form of the metrics.

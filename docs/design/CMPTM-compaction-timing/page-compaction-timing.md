---
title: Compaction time metrics
description: The timers and counters that show how long the compactions of a node and of each table take, with their names, units and limits.
---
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

# Compaction time metrics

Skeleton of the reference page `docs/reference/compaction-timing.md`. The page has no placeholder for the developer to fill, and each text in angle brackets stays as it stands: `<keyspace>`, `<table>` and `<index>` in the names of the metrics stand for the names of the schema. The developer checks each name and each number of the page against the code, keeps the block with the title and the description at the head of the file, takes this paragraph out and moves the file to that path in the code pull request. The page is a reference page: facts only, no steps and no background.

A node keeps a timer and a counter of the time its compactions take, for the whole node and for each table. An operator reads them over JMX, and a metrics reporter that the operator configured exports them with the other metrics of the node. The metrics have no setting and cannot be turned off. They are kept in memory only, so every one of them starts at zero at each start of a node.

## Contents

- [The metrics](#the-metrics)
- [What is timed](#what-is-timed)
- [Reading a timer](#reading-a-timer)
- [The mean of a period](#the-mean-of-a-period)
- [The range of a timer](#the-range-of-a-timer)
- [Names in the metrics registry](#names-in-the-metrics-registry)
- [When the metrics change](#when-the-metrics-change)
- [Nodes without the metrics](#nodes-without-the-metrics)
- [Known limitations](#known-limitations)

## The metrics

All six metrics are in the JMX domain `org.chronitondb.metrics`. In the names, `<keyspace>`, `<table>` and `<index>` stand for the names of the schema.

| Name of the MBean | Kind | Unit | What one count is |
|---|---|---|---|
| `org.chronitondb.metrics:type=CompactionTiming,name=CompactionTime` | timer | microseconds | One timed compaction of any table of the node |
| `org.chronitondb.metrics:type=CompactionTiming,name=CompactionTotalTime` | counter | microseconds | One microsecond of a timed compaction of any table of the node |
| `org.chronitondb.metrics:type=CompactionTiming,keyspace=<keyspace>,scope=<table>,name=CompactionTime` | timer | microseconds | One timed compaction of the table |
| `org.chronitondb.metrics:type=CompactionTiming,keyspace=<keyspace>,scope=<table>,name=CompactionTotalTime` | counter | microseconds | One microsecond of a timed compaction of the table |
| `org.chronitondb.metrics:type=IndexCompactionTiming,keyspace=<keyspace>,scope=<table>.<index>,name=CompactionTime` | timer | microseconds | One timed compaction of the index table |
| `org.chronitondb.metrics:type=IndexCompactionTiming,keyspace=<keyspace>,scope=<table>.<index>,name=CompactionTotalTime` | counter | microseconds | One microsecond of a timed compaction of the index table |

The metrics of the node count the timed compactions of every table of the node: the tables of the system keyspaces, the materialized views and the index tables among them.

An index table is the table in which a secondary index of the kind `legacy_local_table` keeps its entries. A storage attached index and a SASI index have no index table. Its compactions count in its own metrics and in those of the node. They do not count in the metrics of its base table. A materialized view has the metrics of a table, under its own name.

## What is timed

A timed compaction is one run of a compaction task that completes: it has finished its new sstables and logged its line `Compacted`, and it has not failed and was not stopped. These kinds of work are timed:

1. A background compaction, under each compaction strategy.
2. A major compaction, as `nodetool compact` starts it.
3. A user defined compaction.
4. A tombstone compaction of one sstable.
5. The work of `nodetool upgradesstables`.
6. The work of `nodetool garbagecollect`.
7. The work of `nodetool relocatesstables`.

These kinds of work are not timed:

1. Cleanup.
2. Scrub.
3. Verify.
4. Validation for repair.
5. Anticompaction.
6. An index build.
7. A view build.
8. A compaction that fails or is stopped before it completes.
9. A compaction task that finds no sstable to compact.
10. The work of a tool that runs offline, such as `sstablesplit`.

Each timed compaction writes one row to the table `system.compaction_history`, but for one case. The node times a compaction of the table `system.compaction_history` itself like that of every other table, and writes no row to that table for it. So the count of the node rises by more than the table `system.compaction_history` gains rows.

The duration of a timed compaction runs from the moment the task starts to read its sstables to the moment its new sstables are finished. It is the time that the line `Compacted` of the node's log gives in milliseconds. The time a task waits before it runs is not part of it. A major compaction that the node splits into several tasks counts once for each task.

## Reading a timer

A timer has the attributes of every timer of Apache Cassandra®:

| Attribute or operation | What it shows |
|---|---|
| `Count` | The number of timed compactions since the node started, or since the node built the table. It never falls. |
| `Min`, `Max`, `Mean`, `StdDev` and the percentiles | The durations of the compactions of the last minutes only, in microseconds. |
| `DurationUnit` | `microseconds`. |
| `MeanRate`, `OneMinuteRate`, `FiveMinuteRate` and `FifteenMinuteRate` | Timed compactions for each second. |
| `values` | The number of timed compactions in each bucket of the histogram since the node started, or since the node built the table. These numbers do not fade. |

The minimum, the maximum, the mean and the percentiles describe the compactions of the last minutes only. The weight of a duration in them halves every 60 seconds, as in every timer of Apache Cassandra. A table may compact once in many minutes, so between two compactions these values are often empty: the maximum reads 0 and the mean is not a number. They are not a mean since the start of the node.

A counter has the one attribute `Count`. It holds the sum of the durations of the timed compactions, each cut to whole microseconds. No compaction makes it fall: [The range of a timer](#the-range-of-a-timer) says what a counter adds at the edges and how much it holds.

## The mean of a period

The mean duration of the compactions of a period comes from two readings of the counter `CompactionTotalTime` and of the `Count` of the timer `CompactionTime`, one at the start of the period and one at its end. The rise of `CompactionTotalTime` over the period, divided by the rise of `Count` over the same period, is the mean duration in microseconds. Each duration is cut to whole microseconds and the two metrics are read one after the other, so the result is close to the mean of the period and is not exact.

Where the two readings of `Count` are equal, no compaction ended in the period and there is no mean.

## The range of a timer

A timer keeps its values in a histogram of 164 buckets. Its highest bucket ends at 18,165,375,903,306 microseconds, which is 210 days. A timer shows a compaction longer than 18,165,375,903,306 microseconds as a compaction of that length:

1. It counts once in `Count` and in the highest bucket of the histogram, which is the last number but one that `values` returns.
2. The last number that `values` returns, the overflow bucket of the histogram, stays 0.
3. `Max` reads 18,165,375,903,306 until the weight of the value has faded, and `Mean` stays readable.

A counter adds the whole duration of a compaction longer than 18,165,375,903,306 microseconds. A mean worked out from the counter is then larger than the values of the timer show. A counter holds up to 9,223,372,036,854,775,807 microseconds, which is about 292,000 years of compaction time.

A compaction whose measured time is below zero counts as a compaction of zero microseconds: it counts once in `Count` of the timer, and the counter adds nothing. A node measures the time with the JVM's time source for elapsed time. A node that was started with another clock class, through the system property `cassandra.clock`, can measure a time below zero.

## Names in the metrics registry

A metrics reporter exports each metric under its name in the metrics registry of the node:

| Metric | Name in the registry |
|---|---|
| Timer of the node | `org.chronitondb.metrics.CompactionTiming.CompactionTime` |
| Counter of the node | `org.chronitondb.metrics.CompactionTiming.CompactionTotalTime` |
| Timer of a table | `org.chronitondb.metrics.CompactionTiming.CompactionTime.<keyspace>.<table>` |
| Counter of a table | `org.chronitondb.metrics.CompactionTiming.CompactionTotalTime.<keyspace>.<table>` |
| Timer of an index table | `org.chronitondb.metrics.IndexCompactionTiming.CompactionTime.<keyspace>.<table>.<index>` |
| Counter of an index table | `org.chronitondb.metrics.IndexCompactionTiming.CompactionTotalTime.<keyspace>.<table>.<index>` |

## When the metrics change

| Event | What an operator sees |
|---|---|
| A timed compaction ends | The timer and the counter of the table and those of the node rise |
| A compaction fails or is stopped | No metric changes |
| A node restarts | Every metric starts at zero |
| A table, an index, a materialized view or a keyspace is dropped | The metrics of its tables are gone from JMX and from the metrics registry. The metrics of the node keep what they counted |
| A table is created again under the name of a dropped table | Its metrics start at zero, as its table metrics of Apache Cassandra do |
| A node runs Apache Cassandra or a release without these metrics | The node has none of the MBeans |
| A compaction runs longer than 210 days | It counts once in the timer, as a compaction of 210 days. The counter adds its whole time |
| A compaction task measures a time below zero | It counts once in the timer, as a compaction of zero microseconds. The counter adds nothing |
| The table `system.compaction_history` is compacted | The metrics of that table and those of the node rise. The table gains no row for that compaction |

## Nodes without the metrics

A node that runs Apache Cassandra, or a release without these metrics, holds none of the MBeans of this page. A JMX client that asks such a node for one is told that the MBean does not exist. In a cluster whose nodes run different releases each node shows its own compactions only, so the nodes that have the metrics show them and the others do not. Moving a node back to Apache Cassandra needs no step for these metrics: they leave nothing on disk.

## Known limitations

1. A compaction shows in the metrics when it ends, not while it runs.
2. The minimum, the maximum, the mean and the percentiles of a timer describe the last minutes only.
3. The time a task waits before it runs is not measured.
4. A major compaction that the node splits into several tasks counts once for each task.
5. Cleanup, scrub, verify, validation, anticompaction and builds are not timed.
6. A tool that runs offline records nothing.
7. No metric gives the time for each keyspace.
8. A timer shows a compaction longer than 210 days as one of 210 days.
9. The table `system.compaction_history` holds no row for its own compactions, which the metrics count.

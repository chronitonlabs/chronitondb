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

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 [RFC 2119] [RFC 8174] when, and only when, they appear in all capitals, as shown here.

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

A timed compaction is one run of a compaction task that completes: the task has finished its new sstables, logged its line `Compacted` and added the bytes it wrote to the counter `CompactionBytesWritten` of its table. Every run that completes is timed, whatever started the task. These kinds of work run a compaction task:

1. A background compaction, under each compaction strategy. A tombstone compaction of one sstable is one of them.
2. The upgrade of an sstable that the node starts by itself where the setting `automatic_sstable_upgrade` is on.
3. A major compaction, as `nodetool compact` starts it.
4. A compaction of the sstables of a token range or of given partitions, as `nodetool compact` with a token range or with `--partition` and `nodetool forcecompact` start it.
5. A user defined compaction, as `nodetool compact --user-defined` starts it.
6. The work of `nodetool upgradesstables` and of `nodetool recompress_sstables`.
7. The work of `nodetool garbagecollect`.
8. The work of `nodetool relocatesstables`.

These kinds of work are not timed:

1. Cleanup.
2. Scrub.
3. Verify.
4. Validation for repair.
5. Anticompaction.
6. An index build.
7. A view build.
8. The move of one sstable to another level under the leveled compaction strategy, which writes no sstable.
9. The move of sstables out of a finished repair, which writes no sstable.
10. A compaction that fails or is stopped before it completes.
11. A compaction task that finds no sstable to compact.
12. The work of a tool that runs offline, such as `sstablesplit`.

Each timed compaction writes one row to the table `system.compaction_history`, but for one case. The node times a compaction of the table `system.compaction_history` itself like that of every other table, and writes no row to that table for it.

The duration of a timed compaction runs from the moment the task starts to read its sstables to the moment its new sstables are finished. It is the time that the line `Compacted` of the node's log gives in milliseconds. The time a task waits before it runs is not part of it. A major compaction that the node splits into several tasks counts once for each task.

## Reading a timer

A timer has the attributes and the operations of every timer of Apache Cassandra®:

| Attribute or operation | What it shows |
|---|---|
| `Count` | The number of timed compactions since the node started, or since the node built the table. It never falls. |
| `Min`, `Max`, `Mean`, `StdDev`, `50thPercentile`, `75thPercentile`, `95thPercentile`, `98thPercentile`, `99thPercentile` and `999thPercentile` | The durations of the compactions of the last minutes only, in microseconds. |
| `DurationUnit` | `microseconds`. |
| `MeanRate`, `OneMinuteRate`, `FiveMinuteRate` and `FifteenMinuteRate` | Timed compactions for each second. |
| `RateUnit` | `events/second`, the unit of the four rates. |
| `values` | The number of timed compactions in each bucket of the histogram since the node started, or since the node built the table. These numbers do not fade. |
| `RecentValues` | The number of timed compactions in each bucket of the histogram since the last read of this attribute by any reader. The first read gives the numbers since the node started, or since the node built the table. So each read changes what the next read returns. |
| `objectName` | The name of the MBean. |

The minimum, the maximum, the mean and the percentiles describe the compactions of the last minutes only. The weight of a duration in them halves every 60 seconds, as in every timer of Apache Cassandra. A table may compact once in many minutes, so between two compactions these values are often empty: the maximum reads 0 and the mean is not a number. They are not a mean since the start of the node.

A counter has the one attribute `Count`. It holds the sum of the durations of the timed compactions, each cut to whole microseconds. It does not fall while that sum stays below the largest number a counter holds: [The range of a timer](#the-range-of-a-timer) says what a counter adds at the edges and how much it holds.

Where the JMX authorisation of Apache Cassandra is on, a superuser reads these MBeans with no grant. Any other role reads one of them only with a grant that covers the MBean and gives the permission that the read needs. A read of an attribute needs `SELECT`, a call of an operation such as `values` needs `EXECUTE`, and a query of names, a read of the description of an MBean, or a question whether an MBean is registered or is an instance of a class needs `DESCRIBE`. A query that names no MBean and no pattern, such as a count of the MBeans or a list of the domains, needs `DESCRIBE` on all MBeans. A grant covers an MBean when it is a grant on all MBeans, or a grant on a name or a pattern that matches the name of the MBean. Such a role is refused a query of the names that match a pattern unless its grants cover every MBean that the pattern matches. A grant on a pattern in the domain `org.apache.cassandra.metrics` covers none of these MBeans. So a role whose grants cover the domains of Apache Cassandra only is refused, with the error `Access Denied`, a query of the names that match a pattern with a wildcard in its domain, such as `*:keyspace=<keyspace>,*`, once the pattern matches one of these MBeans. A grant of `DESCRIBE` on the MBeans `org.chronitondb.metrics:*` lets such a role make that query again, and a grant of `SELECT` on them lets it also read their values. A grant on the pattern `org.chronitondb.metrics:keyspace=<keyspace>,*` covers the metrics of the tables, the materialized views and the index tables of one keyspace.

## The mean of a period

The mean duration of the compactions of a period comes from two readings of the counter `CompactionTotalTime` and of the `Count` of the timer `CompactionTime`, one at the start of the period and one at its end. The rise of `CompactionTotalTime` over the period, divided by the rise of `Count` over the same period, is the mean duration in microseconds. Each duration is cut to whole microseconds and the two metrics are read one after the other, so the result is close to the mean of the period and is not exact.

Where the two readings of `Count` are equal, no compaction ended in the period and there is no mean.

## The range of a timer

A timer keeps its values in a histogram of 164 buckets. Its highest bucket ends at 18,165,375,903,306 microseconds, which is 210 days. A timer shows a compaction longer than 18,165,375,903,306 microseconds as a compaction of 18,165,375,903,306 microseconds:

1. It counts once in `Count` and in the highest bucket of the histogram, which is the last number but one that `values` returns.
2. The last number that `values` returns, the overflow bucket of the histogram, stays 0.
3. `Max` reads 18,165,375,903,306 until the weight of the value has faded, and `Mean` stays readable.

A counter adds the whole duration of a compaction longer than 18,165,375,903,306 microseconds. A mean worked out from the counter is then larger than the values of the timer show. A counter holds up to 9,223,372,036,854,775,807 microseconds, which is about 292,000 years of compaction time.

A timed compaction whose measured time is below zero counts once in the lowest bucket of a timer and adds nothing to a counter. It counts once in `Count` of the timer, and the lowest bucket is the first number that `values` returns. That bucket holds the durations of 0 and of 1 whole microsecond, so until that value fades a timer that holds such a compaction alone reads 0 as `Min` and 1 as `Max`, as `Mean` and as each percentile. A node measures the time with the JVM's time source for elapsed time. A node that was started with another clock class, through the system property `cassandra.clock`, can measure a time below zero.

## Names in the metrics registry

A metrics reporter exports each metric under its name in the metrics registry of the node:

| Metric | Name in the registry |
|---|---|
| Timer of the node | `org.chronitondb.metrics.CompactionTiming.CompactionTime.all` |
| Counter of the node | `org.chronitondb.metrics.CompactionTiming.CompactionTotalTime.all` |
| Timer of a table | `org.chronitondb.metrics.CompactionTiming.CompactionTime.<keyspace>.<table>` |
| Counter of a table | `org.chronitondb.metrics.CompactionTiming.CompactionTotalTime.<keyspace>.<table>` |
| Timer of an index table | `org.chronitondb.metrics.IndexCompactionTiming.CompactionTime.<keyspace>.<table>.<index>` |
| Counter of an index table | `org.chronitondb.metrics.IndexCompactionTiming.CompactionTotalTime.<keyspace>.<table>.<index>` |

The registry names of the two metrics of the node end in `all`, as those of the totals of the table metrics of Apache Cassandra do. The names of their MBeans hold no such part.

The MBeans are in JMX where the MBeans of Apache Cassandra are. A node that was started with the system property `org.apache.cassandra.disable_mbean_registration` of Apache Cassandra registers no MBean, of Apache Cassandra or of these metrics, and holds the metrics under these registry names only. Where the MBean server of the JVM refuses the registration of one of these MBeans, the node logs the failure and holds that metric under its registry name only, as it does for a metric of Apache Cassandra.

## When the metrics change

| Event | What an operator sees |
|---|---|
| A timed compaction ends | The timers of the table and of the node count it once. The counters add its duration in whole microseconds, and nothing for a time below zero |
| A compaction fails or is stopped before it completes | No metric changes |
| A node restarts | Every metric starts at zero |
| A table, an index, a materialized view or a keyspace is dropped | The metrics of its tables are gone from JMX and from the metrics registry. The metrics of the node keep what they counted |
| A table is created again under the name of a dropped table | Its metrics start at zero, as its table metrics of Apache Cassandra do |
| The node fails to build a table after it has registered metrics for it | The metrics registered up to the failure stay in JMX and in the metrics registry with no table behind them, as the table metrics of Apache Cassandra for that table stay. A restart of the node clears them |
| A node runs Apache Cassandra or a release without these metrics | The node has none of the MBeans |
| A compaction runs longer than 210 days | It counts once in the timer, as a compaction of 210 days. The counter adds its whole time |
| The measured time of a timed compaction is below zero | It counts once in the timer, in the lowest bucket of its histogram. The counter adds nothing |
| The table `system.compaction_history` is compacted | The node times the compaction like that of every other table. The table gains no row for that compaction |

## Nodes without the metrics

A node that runs Apache Cassandra, or a release without these metrics, holds none of the MBeans of this page. A JMX client that asks such a node for one is told that the MBean does not exist. Where the JMX authorisation of Apache Cassandra is on, a role that is not a superuser and whose grants do not cover the name of the MBean gets the error `Access Denied` instead. In a cluster whose nodes run different releases each node shows its own compactions only, so the nodes that have the metrics show them and the others do not. Moving a node back to Apache Cassandra leaves nothing of these metrics on disk. A grant or a revoke on a name or a pattern in the domain `org.chronitondb.metrics` runs only on a node that holds an MBean that the name or the pattern matches. Any other node refuses it with an error that says the resource does not exist, for example a node without these metrics, or a node asked for the pattern of a keyspace that holds no table. So revoke such a grant through a node that has these metrics before the last of them moves back: after that the revoke is refused, and the grant stays in place and covers nothing. For the same reason, on an upgrade, give a role that asks for names by a pattern with a wildcard in its domain, and whose grants do not cover these MBeans, the grant of `DESCRIBE` on the MBeans `org.chronitondb.metrics:*`, and of `SELECT` on them where it reads their values, through a node that has these metrics, once the first node runs a release with them. Until the role has that grant, a node that has these metrics refuses its query once the pattern matches one of these MBeans.

## Known limitations

1. A compaction shows in the metrics when it ends, not while it runs.
2. The minimum, the maximum, the mean and the percentiles of a timer describe the last minutes only.
3. The time a task waits before it runs is not measured.
4. A major compaction that the node splits into several tasks counts once for each task.
5. Cleanup, scrub, verify, validation, anticompaction, builds and the two moves of sstables that write no sstable are not timed.
6. A tool that runs offline records nothing.
7. No metric gives the time for each keyspace.
8. A timer shows a compaction longer than 210 days as one of 210 days.
9. The table `system.compaction_history` holds no row for its own compactions, which the metrics count.
10. A timer takes the stripe count of its histogram from the node, as the timers of Apache Cassandra do, and that count is 2 by default. Where the system property `cassandra.dehr_stripe_count` of Apache Cassandra sets a stripe count below 1, or one so high that the histograms of Apache Cassandra do not update, a compaction can end with an error from the recording of these metrics.

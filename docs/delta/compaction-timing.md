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

# Delta: Compaction time metrics

| Field | Value |
|---|---|
| Title | Compaction time metrics |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Current |
| Version | 1 |
| Author | developer: chronitondb-agent |
| Approver | The maintainer who merges the pull request |
| References | The Origin, Bug, Bug-ChronitonDB and Pull requests fields below. |

Revision history, one row for each version:

| Version | Date | Change | Decision record |
|---|---|---|---|
| 1 | 2026-12-23 | First version | None |

Full history in git: [commits of this file](https://github.com/chronitonlabs/chronitondb/commits/chronitondb-sandbox/docs/delta/compaction-timing.md)

Location: `docs/delta/`. Process: [the delta register](README.md).

## Contents

- [Header](#header)
- [What](#what)
- [Why](#why)
- [Area](#area)
- [Lines](#lines)

## Header

The fields follow Debian's [DEP-3 patch header convention](https://dep-team.pages.debian.net/deps/dep3/), adapted to a change ChronitonDB carries on top of Apache Cassandra. Author is in the table above. Added, Pull requests, Status, Area and Lines are the register's own. DEP-3 has no such fields. Dates are written YYYY-MM-DD, as DEP-3 writes them.

| Field | Value |
|---|---|
| Description | `TableMetrics` makes and releases the compaction time metrics of ChronitonDB for each table store, `CompactionTask` records the duration of each compaction that completes, and `CassandraMetricsRegistry` gains two public methods that build and register a timer with the code of Apache Cassandra®. |
| Origin | ChronitonDB. |
| Bug | none |
| Bug-ChronitonDB | [#220](https://github.com/chronitonlabs/chronitondb/issues/220) |
| Forwarded | Not needed. It is a feature of ChronitonDB, and features are offered to Apache Cassandra only when the maintainers decide. |
| Added | 2026-12-23 |
| Last-Update | 2026-12-23 |
| Pull requests | `chronitondb-sandbox`: [#236](https://github.com/chronitonlabs/chronitondb/pull/236), not merged yet. |

## What

ChronitonDB keeps a timer `CompactionTime` and a counter `CompactionTotalTime` of the time compactions take, for the whole node and for each table, in the JMX domain `org.chronitondb.metrics`. The node metrics have the type `CompactionTiming`, the metrics of a table the type `CompactionTiming` with the keys `keyspace` and `scope`, and the metrics of an index table the type `IndexCompactionTiming`. Their names, units and limits are on the reference page [compaction-timing.md](../reference/compaction-timing.md). The code of the feature lives in `org.chronitondb.metrics.CompactionTimingMetrics`. Three files of Apache Cassandra carry it.

`src/java/org/apache/cassandra/metrics/TableMetrics.java` gains one import, one field with its comment after the field `compactionBytesWritten`, and two statements at the end of the constructor, after the statement that assigns `formatSpecificGauges`. The two statements make the metrics of the table store and add them to the set `all`, so `TableMetrics.release` releases them with the table metrics of Apache Cassandra. These are the lines:

```java
import org.chronitondb.metrics.CompactionTimingMetrics;
    /** How long the compactions of this table took since server [re]start, as a timer and a counter */
    public final CompactionTimingMetrics compactionTiming;
        compactionTiming = new CompactionTimingMetrics(cfs);
        all.add(compactionTiming);
```

`src/java/org/apache/cassandra/db/compaction/CompactionTask.java` gains one statement at the end of `CompactionTask.runMayThrow`, after the statement that adds the bytes written to `compactionBytesWritten`. It runs only for a run that completes, after the row of the compaction history and the line `Compacted`, for a run on any table. This is the line:

```java
            cfs.metric.compactionTiming.record(durationInNano);
```

`src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java` gains two public methods, `createReservoir` with a number of buckets and `timer` with a reservoir. The statements of the two new methods are those that `createReservoir` with one argument and `timer` with a unit held before, with the number of buckets and the reservoir taken from the arguments. The two methods of Apache Cassandra now call the new ones, with `LOW_BUCKET_COUNT` and with the reservoir that `createReservoir` returns for the unit, so a timer of Apache Cassandra is built and registered by the same statements with the same values as before. The comment of Apache Cassandra on fewer buckets stays on the statement that picks `LOW_BUCKET_COUNT`, and the comment on nanoseconds moves with the statement it explains. No other line of the file changes. These are the four methods as the file holds them:

```java
    public SnapshottingTimer timer(MetricName name, TimeUnit durationUnit)
    {
        return timer(name, CassandraMetricsRegistry.createReservoir(durationUnit));
    }

    public SnapshottingTimer timer(MetricName name, SnapshottingReservoir reservoir)
    {
        SnapshottingTimer timer = register(name, new SnapshottingTimer(reservoir));
        registerMBean(timer, name.getMBeanName());
        return timer;
    }

    public static SnapshottingReservoir createReservoir(TimeUnit durationUnit)
    {
        SnapshottingReservoir reservoir;
        if (durationUnit != TimeUnit.NANOSECONDS)
        {
            // fewer buckets should suffice if timer is not based on nanos
            reservoir = createReservoir(durationUnit, DecayingEstimatedHistogramReservoir.LOW_BUCKET_COUNT);
        }
        else
        {
            // Use more buckets if timer is created with nanos resolution.
            reservoir = new DecayingEstimatedHistogramReservoir();
        }
        return reservoir;
    }

    public static SnapshottingReservoir createReservoir(TimeUnit durationUnit, int bucketCount)
    {
        SnapshottingReservoir underlying = new DecayingEstimatedHistogramReservoir(DecayingEstimatedHistogramReservoir.DEFAULT_ZERO_CONSIDERATION,
                                                                       bucketCount,
                                                                       DecayingEstimatedHistogramReservoir.DEFAULT_STRIPE_COUNT);
        return new ScalingReservoir(underlying,
                                    // timer update values in nanos.
                                    v -> durationUnit.convert(v, TimeUnit.NANOSECONDS));
    }
```

One thing an operator sees differs. Where the JMX authorisation of Apache Cassandra is on, a role that is not a superuser and whose grants cover the domains of Apache Cassandra only is answered a query of the names that match a pattern with a wildcard in its domain, such as `*:keyspace=<keyspace>,*`, on Apache Cassandra. On ChronitonDB the node refuses that query with `Access Denied` once the keyspace holds a table, because the MBeans of these metrics match the pattern too: `AuthorizationProxy.checkPattern`, `src/java/org/apache/cassandra/auth/jmx/AuthorizationProxy.java:344` to `376`, Apache Cassandra cassandra-5.0 at `76550e931481`. A grant of `DESCRIBE` on the MBeans `org.chronitondb.metrics:*` lets the role make the query again, and a grant of `SELECT` on them lets it also read their values. Every metric and MBean of Apache Cassandra keeps its name, its kind and its value.

## Why

Apache Cassandra records how many bytes a compaction wrote but not how long it took, outside its log. The metrics of a table store have to be made and released with the table metrics of Apache Cassandra, and the duration is known only at the end of `CompactionTask.runMayThrow`, so the feature needs the two hooks. The refactor of `CassandraMetricsRegistry` lets the feature build its timer of 164 buckets with the code of Apache Cassandra and copy none of its statements. The rule for such a hook is [PRINCIPLE-010](../process/principles.md#principle-010).

## Area

Metrics and compaction: `src/java/org/apache/cassandra/metrics/TableMetrics.java`, `src/java/org/apache/cassandra/db/compaction/CompactionTask.java` and `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java`. The JMX server and the metrics registry of a node hold the new metrics beside those of Apache Cassandra.

## Lines

`chronitondb-sandbox`.

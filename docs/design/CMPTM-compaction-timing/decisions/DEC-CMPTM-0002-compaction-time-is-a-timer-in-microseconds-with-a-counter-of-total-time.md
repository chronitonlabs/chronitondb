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

# DEC-CMPTM-0002. Compaction time is a timer in microseconds with a counter of total time beside it

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-16 |
| Deciders | The maintainers |
| References | Issue #220, the [design record](../design-record.md), [DEC-CMPTM-0001](DEC-CMPTM-0001-compaction-time-is-measured-for-each-run-of-a-compaction-task-that-completes.md), [PRINCIPLE-059](../../../process/principles.md#principle-059), [PRINCIPLE-079](../../../process/principles.md#principle-079) |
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

[DEC-CMPTM-0001](DEC-CMPTM-0001-compaction-time-is-measured-for-each-run-of-a-compaction-task-that-completes.md) says which compactions are timed. This record says in what form an operator reads the time, and under which names.

The facts were read in ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, in files that the line does not change against its base, Apache Cassandra® cassandra-5.0 at `76550e931481`.

1. Apache Cassandra shows a duration as a timer whose MBean reports its values in microseconds: `CassandraMetricsRegistry.registerMBean`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:245`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
2. The timer Apache Cassandra builds by default keeps its values in a histogram of 127 buckets: `CassandraMetricsRegistry.createReservoir`, `CassandraMetricsRegistry.java:139` to `141`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, with `DecayingEstimatedHistogramReservoir.LOW_BUCKET_COUNT`, `src/java/org/apache/cassandra/metrics/DecayingEstimatedHistogramReservoir.java:95`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. In microseconds its highest bucket ends at 21,356,903,512, which is 5.93 hours. A longer value falls into the overflow bucket. The maximum then reads as the largest number a `long` holds and a read of the mean fails: `DecayingEstimatedHistogramReservoir.AbstractSnapshot.getMax`, `DecayingEstimatedHistogramReservoir.java:537`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, and `DecayingEstimatedHistogramReservoir.AbstractSnapshot.getMean`, `DecayingEstimatedHistogramReservoir.java:559`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
3. The same class has a histogram of 164 buckets, `DecayingEstimatedHistogramReservoir.DEFAULT_BUCKET_COUNT`, `DecayingEstimatedHistogramReservoir.java:94`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. In microseconds its highest bucket ends at 18,165,375,903,306, which is 210 days.
4. The minimum, the maximum, the mean and the percentiles of such a timer come from values that fade: `DecayingEstimatedHistogramReservoir.HALF_TIME_IN_S`, `DecayingEstimatedHistogramReservoir.java:160`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, is 60 seconds. A table may compact once in many minutes, so these values are often empty between two compactions.
5. Apache Cassandra pairs a latency timer with a counter of the total, in microseconds: `LatencyMetrics.addNano`, `src/java/org/apache/cassandra/metrics/LatencyMetrics.java:153` to `158`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.

## Considered options

1. A timer built as Apache Cassandra builds its default timers, with 127 buckets.
2. A timer in microseconds with the histogram of 164 buckets, and a counter of the total time in microseconds beside each timer.

## Decision outcome

Chosen option: "A timer in microseconds with the histogram of 164 buckets, and a counter of the total time beside each timer", because a compaction of a large table can run longer than 5.93 hours, and because the counter gives an average over any period, which the fading values of a timer do not.

1. The time of a compaction MUST be shown as a timer named `CompactionTime`, whose MBean reports microseconds.
2. Each timer MUST keep its values in a histogram of 164 buckets.
3. Beside each timer there MUST be a counter named `CompactionTotalTime`, which holds the sum of the durations in microseconds.
4. The metrics of the node MUST carry the names `org.chronitondb.metrics:type=CompactionTiming,name=CompactionTime` and `org.chronitondb.metrics:type=CompactionTiming,name=CompactionTotalTime`.
5. The metrics of a table MUST carry the names `org.chronitondb.metrics:type=CompactionTiming,keyspace=<keyspace>,scope=<table>,name=CompactionTime` and `org.chronitondb.metrics:type=CompactionTiming,keyspace=<keyspace>,scope=<table>,name=CompactionTotalTime`.

### Consequences

- Good: a compaction of up to 210 days has its place in the histogram, so the maximum and the mean stay readable.
- Good: the total time divided by the count is close to the mean since the node started, or for a table since its table store was built, and the growth of the two between two readings gives a value close to the mean of the period between them.
- Good: the form is the one an operator knows from the latency metrics of Apache Cassandra, a timer in microseconds with its total beside it.
- Bad: each timer holds more than a default timer of Apache Cassandra would, about 0.2 kilobytes more at the default of 2 stripes. Its two arrays of counts are 592 bytes larger for each stripe, which is 1,184 bytes at the default, and it shares the array of bucket offsets `DecayingEstimatedHistogramReservoir.DEFAULT_WITHOUT_ZERO_BUCKET_OFFSETS`, `DecayingEstimatedHistogramReservoir.java:103`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, where a default timer builds an array of 1,016 bytes of its own.
- Bad: the minimum, the maximum, the mean and the percentiles of a timer describe the compactions of the last minutes only. The reference page says so.
- Bad: the names are kept for the line once a release has shipped them ([PRINCIPLE-082](../../../process/principles.md#principle-082)).

## More information

- The [design record](../design-record.md): section 1 for the requirements, section 5 for the match with Apache Cassandra and section 7 for the memory a timer holds.
- [DEC-CMPTM-0003](DEC-CMPTM-0003-an-index-table-has-compaction-time-metrics-of-its-own.md) for the names of the metrics of an index table.
- [DEC-CMPTM-0005](DEC-CMPTM-0005-a-compaction-time-outside-the-range-of-the-metrics-is-brought-into-range.md) for a compaction time below zero or longer than the histogram.
- [DEC-CMPTM-0009](DEC-CMPTM-0009-the-node-metrics-carry-the-scope-all-in-the-metrics-registry.md) for the names under which the metrics registry holds the metrics of the node.

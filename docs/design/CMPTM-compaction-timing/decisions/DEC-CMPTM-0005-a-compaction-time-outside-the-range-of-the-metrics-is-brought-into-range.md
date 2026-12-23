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

# DEC-CMPTM-0005. A compaction time outside the range of the metrics is brought into range

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-16 |
| Deciders | The maintainers |
| References | Issue #220, the [design record](../design-record.md), [DEC-CMPTM-0002](DEC-CMPTM-0002-compaction-time-is-a-timer-in-microseconds-with-a-counter-of-total-time.md), [PRINCIPLE-008](../../../process/principles.md#principle-008), [PRINCIPLE-055](../../../process/principles.md#principle-055), [PRINCIPLE-056](../../../process/principles.md#principle-056), [PRINCIPLE-059](../../../process/principles.md#principle-059) |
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

[DEC-CMPTM-0002](DEC-CMPTM-0002-compaction-time-is-a-timer-in-microseconds-with-a-counter-of-total-time.md) gives each timer a histogram whose highest bucket ends at 18,165,375,903,306 microseconds, which is 210 days, and puts a counter of the total time beside it. A compaction task measures its time as the difference of two readings of the clock of the node. The question is what the metrics do with a measured time that this form cannot hold: one below zero, or one longer than the histogram.

The facts were read in ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, in files that the line does not change against its base, Apache Cassandra® cassandra-5.0 at `76550e931481`.

1. The clock of a node is by default the time source of the JVM for elapsed time: `Clock.Default.nanoTime`, `src/java/org/apache/cassandra/utils/Clock.java:117`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. A node started with the system property `cassandra.clock` uses the clock class that the property names: `Clock.Global`, `src/java/org/apache/cassandra/utils/Clock.java:52` to `74`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. With such a clock a task can measure a time below zero.
2. A counter of Apache Cassandra adds a value as it comes, so a value below zero makes it fall: `LatencyMetrics.addNano`, `src/java/org/apache/cassandra/metrics/LatencyMetrics.java:153` to `158`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. The timer beside that counter counts nothing for such a value, because the metrics library skips a duration below zero: `Timer.update` of the class `com.codahale.metrics.Timer` of `io.dropwizard.metrics:metrics-core` 4.2.28, the version that the build names: `metrics-core`, `.build/parent-pom-template.xml:695` to `696`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. So a latency of Apache Cassandra that is measured below zero lowers the counter and leaves the count of the timer as it was.
3. A histogram of Apache Cassandra counts a value beyond its highest bucket in an overflow bucket: `DecayingEstimatedHistogramReservoir.findIndex`, `src/java/org/apache/cassandra/metrics/DecayingEstimatedHistogramReservoir.java:281` to `301`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. While the overflow bucket holds a value that has not faded, the maximum reads as the largest number a `long` holds, a read of the mean fails and a read of a percentile asks for a line at WARN that starts "EstimatedHistogram overflow": `DecayingEstimatedHistogramReservoir.AbstractSnapshot.getMax`, `DecayingEstimatedHistogramReservoir.AbstractSnapshot.getMean` and `DecayingEstimatedHistogramReservoir.AbstractSnapshot.getValue`, lines 537, 559 and 488 of the same file.
4. That line at WARN goes through one logger that writes at most one such line in five minutes for all the histograms of the node together: the field `DecayingEstimatedHistogramReservoir.noSpamLogger`, line 90 of the same file. So a line for a timer of the feature could keep back the line for a histogram of Apache Cassandra.
5. Apache Cassandra brings a value into the range of a histogram in one place: `ColumnFamilyStore.apply`, `src/java/org/apache/cassandra/db/ColumnFamilyStore.java:1508`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, caps the value that it gives the histogram `colUpdateTimeDeltaHistogram` of a table at 18,165,375,903,306, the same upper edge.

## Considered options

1. Record the measured time as it comes, as the latency metrics of Apache Cassandra do: a counter falls by a time below zero while its timer counts nothing for it, and a timer counts a time beyond its histogram in the overflow bucket.
2. Bring the measured time into range before it is recorded: a time below zero counts as zero, and a timer takes a time longer than its histogram as the upper edge of its highest bucket.

## Decision outcome

Chosen option: "Bring the measured time into range before it is recorded", because a monitoring system reads a counter that falls as a restart, and because a log line of Apache Cassandra never changes as a side effect of a feature ([PRINCIPLE-008](../../../process/principles.md#principle-008)). The addition is two comparisons at the end of each compaction, and what needs it is those two faults ([PRINCIPLE-055](../../../process/principles.md#principle-055), [PRINCIPLE-056](../../../process/principles.md#principle-056)).

1. Where a run of a compaction task that completes has a measured time below zero, the node MUST record a duration of zero for that run, in the timers and in the counters.
2. Where the duration of a timed compaction is longer than 18,165,375,903,306 microseconds, the node MUST record 18,165,375,903,306 microseconds for it in the timers.
3. The node MUST add the whole duration of each timed compaction to the counters, however long it is.
4. The reference page MUST say what a timer and a counter show for a compaction longer than 18,165,375,903,306 microseconds, and what they show for a measured time below zero.

### Consequences

- Good: a measured time below zero cannot make a counter of the feature fall, and a run that completes with such a time still counts as one compaction.
- Good: no value reaches the overflow bucket of a timer of the feature. Its maximum and its mean stay readable, and no read of it asks for the line "EstimatedHistogram overflow".
- Bad: a timer shows a compaction longer than 210 days as one of 210 days. The counter holds the whole time, so a mean worked out from the counter is then larger than the values of the timer suggest.
- Bad: the metrics of the feature differ here from the latency metrics of Apache Cassandra, whose counter falls by a value below zero, whose timer counts nothing for such a value and whose timer counts a value beyond its histogram in the overflow bucket ([PRINCIPLE-059](../../../process/principles.md#principle-059)). Apache Cassandra caps one histogram of a table at the same upper edge, as fact 5 says.
- Bad: two comparisons are added at the end of each compaction.

## More information

- The [design record](../design-record.md): section 1 for the requirements, section 5 for the difference from Apache Cassandra, section 8 for the log line and section 13 for what the reference page says.

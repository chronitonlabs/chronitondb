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

# DEC-CMPTM-0004. The compaction time metrics have no switch and no setting

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-16 |
| Deciders | The maintainers |
| References | Issue #220, the [design record](../design-record.md), [DEC-CMPTM-0001](DEC-CMPTM-0001-compaction-time-is-measured-for-each-run-of-a-compaction-task-that-completes.md), [DEC-CMPTM-0002](DEC-CMPTM-0002-compaction-time-is-a-timer-in-microseconds-with-a-counter-of-total-time.md), [PRINCIPLE-005](../../../process/principles.md#principle-005), [PRINCIPLE-014](../../../process/principles.md#principle-014), [PRINCIPLE-016](../../../process/principles.md#principle-016), [PRINCIPLE-017](../../../process/principles.md#principle-017), [PRINCIPLE-018](../../../process/principles.md#principle-018), [PRINCIPLE-052](../../../process/principles.md#principle-052), [PRINCIPLE-053](../../../process/principles.md#principle-053), [PRINCIPLE-054](../../../process/principles.md#principle-054), [PRINCIPLE-077](../../../process/principles.md#principle-077), [PRINCIPLE-079](../../../process/principles.md#principle-079) |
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

The feature adds metrics under names of the project's own, in the JMX domain `org.chronitondb.metrics`. It changes no metric of Apache Cassandra® and nothing an application sees. [PRINCIPLE-016](../../../process/principles.md#principle-016) gives a purely additive feature a switch only when something needs it turned off, and asks its design to say why it needs none. The question is whether anything needs these metrics turned off, or tuned by a setting.

What the feature does on a node, as the design record describes it:

1. It keeps a timer and a counter for the node and for each table, in the memory of the node. It writes nothing to disk and sends nothing to another node.
2. It records the duration of a compaction once, at the end of that compaction, with the duration the compaction task has already measured. It starts no thread, no task and no pool, and it fills no cache.
3. The line `chronitondb-sandbox` has no release yet, so the feature is part of the first release of the line.

## Considered options

1. No switch and no setting. The metrics are present on every node that runs a release with the feature.
2. A node setting that turns the recording off, with a runtime command for it.
3. A fixed number of stripes for the timers of the feature, in place of the stripe count of the node.
4. A guard in the recording for a node whose stripe count is below 1.
5. A check by which a node refuses a stripe count below 1 at its start.
6. A number as the upper end of the stripe counts that the requirements of the design record cover.

## Decision outcome

Chosen option: "No switch and no setting", because nothing needs the metrics turned off. Nodes share nothing of them, so no node has to wait for another ([PRINCIPLE-016](../../../process/principles.md#principle-016)). The work is a few updates of numbers at the end of each compaction, which is neither a background task, a cache nor a pool, so the feature arrives on, as a purely additive feature does ([PRINCIPLE-017](../../../process/principles.md#principle-017), [PRINCIPLE-018](../../../process/principles.md#principle-018)).

The design record names two risks on the compaction path, which the tables of a node share: a recording that throws, its problem 2, and a compaction that is slower or a node that holds more memory than expected, its problem 6. Neither needs the metrics turned off, so the second option is not taken. A requirement with its test holds problem 2: the recording completes without an exception for every measured time (REQ-CMPTM-032). The design record names what holds each part of problem 6. A requirement with its test holds the allocation: the recording allocates less than one byte for each call (REQ-CMPTM-021). The code review reads that the recording holds no lock and that a table store makes one timer and one counter.

A timer of the feature takes the stripe count of the node as the timers of Apache Cassandra do, from the system property `cassandra.dehr_stripe_count` of Apache Cassandra, and the feature adds no setting for it: the memory that the design record gives for a table holds at the default of 2 stripes and grows with the stripe count. The third option, a fixed number of stripes for the timers of the feature, is not taken: the timers of the feature would then differ from the timers of Apache Cassandra on the same node, and the refactor by which both are built in one method would have to change.

Apache Cassandra reads that property with no check of its value. At a stripe count below 1, and at one so high that the arithmetic of a reservoir passes the range of an `int`, a timer of the feature fails as the histograms of Apache Cassandra on the same node fail, and the feature adds no check and no guard of its own for such a count: the requirements of the design record are limited to a node whose stripe count is 1 or more and is one at which the histograms of Apache Cassandra update. A timer of the feature has a reservoir of the kind those histograms have, built with the same values, so it updates at every count at which they update. The sixth option, a number as the upper end, is not taken: a number would hold for the arithmetic of one commit of Apache Cassandra, which an import can change, and the limit by the histograms of Apache Cassandra needs none ([PRINCIPLE-054](../../../process/principles.md#principle-054)). The fourth option, a guard in the recording, is not taken: it would cover the four updates of the feature on a node on which the timers of Apache Cassandra fail in the same way. The fifth option, a check by which a node refuses such a count at its start, is not taken in this feature: it is a change to the code of Apache Cassandra that the feature does not need, so the design record lists the unchecked property among its candidate issues, for an item of its own ([PRINCIPLE-014](../../../process/principles.md#principle-014)). The reference page names the limit on the stripe count among its known limitations, so that the cause of an error at such a count is documented with the metrics ([PRINCIPLE-077](../../../process/principles.md#principle-077)). The page states what the node does, and adds no check and no guard.

Paired runs of the compaction benchmark of Apache Cassandra show the time of a compaction with the change and without it. Those runs end one compaction at a time, so a benchmark of the project shows the time of the recording alone, on one thread and on several threads at once. The timings of the two benchmarks never block a pull request ([PRINCIPLE-053](../../../process/principles.md#principle-053)): a slowdown that they show goes to the maintainers with its numbers and its cause, and the maintainers accept it, have it fixed or put it behind a switch ([PRINCIPLE-052](../../../process/principles.md#principle-052)).

1. The metrics MUST be present on every node that runs a release with the feature.
2. The feature MUST NOT add a setting, a system property, a command or any other switch.
3. The feature MUST NOT add a metric to a metric type of Apache Cassandra.
4. The reference page MUST name the limit on the stripe count among its known limitations.

### Consequences

- Good: an operator has nothing to set and nothing to turn on, and the feature has no off state to build, test or document.
- Good: the project's configuration file, which the first setting of the project would have to create, is not needed for this feature.
- Bad: an operator cannot turn the recording off on a node. Each table costs the memory of one timer and one counter, which the design record gives in its section 7 for the default of 2 stripes. Where an operator has raised the stripe count of a node, the timers of the feature grow with the timers of Apache Cassandra.
- Bad: on a node whose stripe count is below 1, or is one at which the histograms of Apache Cassandra do not update, the recording of the feature can throw at the end of a compaction, as an update of a histogram of Apache Cassandra on that node can. The reference page says so.
- Bad: an operator cannot change the range of the histogram. A timer shows a compaction that runs longer than 210 days as one of 210 days ([DEC-CMPTM-0005](DEC-CMPTM-0005-a-compaction-time-outside-the-range-of-the-metrics-is-brought-into-range.md)).

## More information

- The [design record](../design-record.md): section 3 for the feature class, section 7 for the cost and section 9 for a cluster whose nodes run different releases.

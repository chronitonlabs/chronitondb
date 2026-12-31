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

# DEC-PAUSE-0001. The table keeps its own interval, fed by the stock garbage collection listener

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-29 |
| Deciders | The maintainers |
| References | Issue #237, the [design record](../design-record.md), [PRINCIPLE-002](../../../process/principles.md#principle-002), [PRINCIPLE-010](../../../process/principles.md#principle-010), [PRINCIPLE-059](../../../process/principles.md#principle-059) |
| Areas | observability |
| Supersedes | None |

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Context and problem statement](#context-and-problem-statement)
- [Considered options](#considered-options)
- [Decision outcome](#decision-outcome)
  - [Consequences](#consequences)
- [More information](#more-information)

## Context and problem statement

Issue #237 asks that an operator see from CQL the garbage collection pauses of a node since it was last asked, with their count, their total time and their longest time.

Apache Cassandra® already counts these pauses for `nodetool gcstats`. Its garbage collection listener, `GCInspector.handleNotification`, `src/java/org/apache/cassandra/service/GCInspector.java:229`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, adds each collection to one shared state, and `GCInspector.getTotalSinceLastCheck`, `src/java/org/apache/cassandra/service/GCInspector.java:299`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, returns that state and starts a new one. Each run of `nodetool gcstats` so shows the pauses since the run before it. The same file stands in the base of the line, Apache Cassandra cassandra-5.0 at `76550e931481`.

So the question was which interval a read of a new table shows and ends: an interval of its own, or the one `nodetool gcstats` uses. A third option took the table's own interval but left out the concurrent cycles of the ZGC and Shenandoah collectors, which Apache Cassandra counts as pauses.

## Considered options

1. An interval of the table's own. One line in `GCInspector.handleNotification` passes each duration that the listener adds to its state to a class of the project that keeps the table's interval. `nodetool gcstats` stays as it is.
2. The interval of `nodetool gcstats`. The table calls the stock reset, so no file of Apache Cassandra changes, but a read of the table and a run of `nodetool gcstats` each end the interval of the other.
3. An interval of the table's own, as in option 1, without the concurrent cycles of ZGC and Shenandoah. The numbers would then differ from those of `nodetool gcstats` for the same collections.

## Decision outcome

Chosen option: "An interval of the table's own", because what operators see from `nodetool gcstats` then stays as it is ([PRINCIPLE-002](../../../process/principles.md#principle-002)), and the table counts a pause as Apache Cassandra counts it ([PRINCIPLE-059](../../../process/principles.md#principle-059)).

1. The table keeps an interval of its own. A read that builds its row ends that interval and starts the next one.
2. The listener of Apache Cassandra passes each duration it adds to its own state to the table's interval as well, by one added line, which is a hook point of the project ([PRINCIPLE-010](../../../process/principles.md#principle-010)).
3. The table counts the same collections, with the same durations, as `nodetool gcstats`.
4. A read of the table does not end the interval of `nodetool gcstats`, and a run of `nodetool gcstats` does not end the interval of the table.

### Consequences

- Good: `nodetool gcstats`, its MBean and the log lines of the listener stay as Apache Cassandra has them.
- Good: the table and `nodetool gcstats` agree on what a pause is.
- Bad: one file of Apache Cassandra gains a line that calls code of the project, with its delta entry.
- Bad: every reader of the table shares its one interval, so two tools that read it split the pauses between them.
- Bad: on ZGC and Shenandoah the table counts concurrent cycles as pauses, as `nodetool gcstats` does.

## More information

- The [design record](../design-record.md), sections 1, 3 and 4.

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

# DEC-JVMRT-0004. The jvm_runtime table stays at Normal risk

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-06 |
| Deciders | The maintainers |
| References | Issue #211, the [design record](../design-record.md), [DEC-JVMRT-0001](DEC-JVMRT-0001-start-time-and-uptime-are-read-from-a-new-virtual-table.md), [DEC-JVMEM-0013](../../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0013-the-view-stays-at-normal-risk-and-the-runs-of-its-two-tests-are-named.md), [classification.md](../../../process/classification.md#risk), [testing.md](../../../process/testing.md#when-each-test-runs), [PRINCIPLE-059](../../../process/principles.md#principle-059), [PRINCIPLE-069](../../../process/principles.md#principle-069), [PRINCIPLE-072](../../../process/principles.md#principle-072) |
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

[DEC-JVMRT-0001](DEC-JVMRT-0001-start-time-and-uptime-are-read-from-a-new-virtual-table.md) adds one read only virtual table, `system_views.jvm_runtime`. Issue #211 carries the label `risk:normal`, and the [design record](../design-record.md) of the table carries Normal risk in its Risk row.

The risk of a change is the worst it could cause if it were wrong ([PRINCIPLE-069](../../../process/principles.md#principle-069)). The design record names two faults of the table that the class table of [classification.md](../../../process/classification.md#risk) rates Critical.

1. **A wrong value.** The table could show a start time or an uptime that is not what the JVM reports. The class table rates an incorrect response as a Correctness fault of Critical risk.
2. **A node that does not start.** Apache Cassandra builds the tables of `system_views` once, when a node starts: `CassandraDaemon.setupVirtualKeyspaces`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:534`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, registers `SystemViewsKeyspace.instance` at line 537. The same code stands at the same lines in the base of the line, Apache Cassandra cassandra-5.0 at `76550e931481`. Problem 1 of the design record cites it in Apache Cassandra now. The change adds its table class to that list. A table class whose constructor or static initialiser throws would stop that step on every node that runs the release. The class table rates a node that is unavailable as an Availability fault of Critical risk.

The memory pools table of the line has the same two faults. [DEC-JVMEM-0013](../../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0013-the-view-stays-at-normal-risk-and-the-runs-of-its-two-tests-are-named.md) keeps that table at Normal risk with both faults named. It does so for that table only, and says that the class of other work is decided by its own facts. So the question had to be answered again for this table: does it keep Normal risk, or is it raised to Critical risk.

## Considered options

1. Normal risk. The table keeps the class of its label, and the design record names both faults, each with the test that catches it.
2. Critical risk. The label of the issue is raised, as the class table reads for an incorrect response and for a node that is unavailable.

## Decision outcome

Chosen option: "Normal risk", because what either fault can do is bounded, both faults are named with the tests that catch them ([PRINCIPLE-072](../../../process/principles.md#principle-072)), and the class then matches the one decided for the memory pools table, which has the same two faults ([PRINCIPLE-059](../../../process/principles.md#principle-059)). The table stores nothing and sends nothing between nodes, so neither fault can damage data, and a node sends nothing of a fault to another node. Option 2 would add no test, since the design record plans both tests under either class.

1. The work on the `jvm_runtime` table stays at Normal risk. The label on the issue is not changed.
2. The design record MUST name both faults in its Risk row and in its section on where problems could occur, each with the test that catches it.
3. The design record MUST plan a test that starts a node and reads the table, and a test that compares the row with the values of the same JVM.
4. This is a departure from the Correctness and Availability rows of the class table in [classification.md](../../../process/classification.md#risk), made for this table only. It changes no rule of that page, and the class of other work is decided by its own facts.

### Consequences

- Good: the record and the code follow the Normal path, with the checks and the review of that class, which fit one read only table.
- Good: the two JVM tables of the line that share these faults carry the same class, so a reader who knows one knows the other.
- Bad: the checks that only Critical risk brings are not made: the independent checks of the record in rounds until two in a row are clean, every review checklist, and a review of each code pull request by the security engineer ([classification.md](../../../process/classification.md#what-each-class-changes)).
- Bad: no requirement can exclude a fault in the constructor of the table class. Only the tests show that it is absent on the builds they run on.
- Bad: the class of this work differs from what the class table says for an incorrect response and for a node that is unavailable, so the table cannot be read alone for this work. It is the second recorded departure of this kind on the line.

## More information

- The [design record](../design-record.md): its Risk row, and problems 1 and 2 of its section on where problems could occur. Items 1 and 2 of the test plan under that section name the tests that catch the two faults and the runs they are part of.
- [testing.md](../../../process/testing.md#when-each-test-runs): when each test runs.
- [PRINCIPLE-069](../../../process/principles.md#principle-069): a maintainer may change the class of a change at any time.

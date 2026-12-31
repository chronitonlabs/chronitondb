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

# DEC-LOGLV-0005. The logging levels view stays at Normal risk

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-31 |
| Deciders | The maintainers |
| References | Issue #239, the [feature spec](../feature-spec.md), [DEC-STCHK-0003](../../STCHK-startup-checks-view/decisions/DEC-STCHK-0003-the-startup-checks-table-stays-at-normal-risk.md), [DEC-JVMEM-0013](../../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0013-the-view-stays-at-normal-risk-and-the-runs-of-its-two-tests-are-named.md), [classification.md](../../../process/classification.md#risk), [PRINCIPLE-059](../../../process/principles.md#principle-059), [PRINCIPLE-069](../../../process/principles.md#principle-069), [PRINCIPLE-071](../../../process/principles.md#principle-071), [PRINCIPLE-072](../../../process/principles.md#principle-072) |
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

Issue #239 carries the label `risk:normal`. The risk of a change is the worst it could cause if it were wrong ([PRINCIPLE-069](../../../process/principles.md#principle-069)), and the class table of [classification.md](../../../process/classification.md#risk) rates two faults of this feature Critical.

1. **A wrong row or mark.** The table could show a level that is not the logger's, leave a logger out, or mark a level wrongly. The class table rates an incorrect response as a Correctness fault of Critical risk.
2. **A node that does not start because of the table.** Apache Cassandra builds the tables of `system_views` once, when a node starts: `CassandraDaemon.setupVirtualKeyspaces`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:534`, ChronitonDB chronitondb-sandbox at `349c4b53235b`, registers `SystemViewsKeyspace.instance` at line 537, and the base of the line, Apache Cassandra cassandra-5.0 at `76550e931481`, has the same lines. A table class whose constructor or static initialiser throws would stop that step on every node that runs the release. The class table rates a node that is unavailable as an Availability fault of Critical risk.

The tables of the line that came before it share both faults and were kept at Normal risk, each for its own table only, as [DEC-JVMEM-0013](../../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0013-the-view-stays-at-normal-risk-and-the-runs-of-its-two-tests-are-named.md) and [DEC-STCHK-0003](../../STCHK-startup-checks-view/decisions/DEC-STCHK-0003-the-startup-checks-table-stays-at-normal-risk.md) record. So the question had to be answered for this table. The work touches no area of the Critical floor ([PRINCIPLE-071](../../../process/principles.md#principle-071)): it reads levels and changes none, and audit logging, which is on the floor, is not touched.

## Considered options

1. Normal risk. The work keeps the class of its label, and the feature spec names each fault beside the test that catches it.
2. Critical risk. The label of the issue is raised, as the class table reads for an incorrect response and for a node that is unavailable.

## Decision outcome

Chosen option: "Normal risk", because each fault is named with the test that catches it ([PRINCIPLE-072](../../../process/principles.md#principle-072)), and the class then matches the one decided for the tables before it, which share both faults ([PRINCIPLE-059](../../../process/principles.md#principle-059)). A wrong mark misleads an operator about how the node logs and changes no data, no result an application sees and no other table. Option 2 would add no test, since the feature spec plans every one of these tests under either class.

1. The work on the logging levels view stays at Normal risk. The label on the issue is not changed.
2. The feature spec names both faults in its Risk row and as problems 1 and 2 of its section on where problems could occur, each with the test that catches it.
3. This is a departure from the Correctness and Availability rows of the class table, made for this work only. It changes no rule of that page.

### Consequences

- Good: the spec, the record and the code follow the Normal path, with the checks and the review of that class.
- Good: this table and the tables before it share both faults and carry the same class.
- Bad: the checks that only Critical risk brings are not made, such as the rounds of checks until two in a row are clean and a security review of each code pull request.
- Bad: the class of this work differs from what the class table says for an incorrect response and for a node that is unavailable, so the table cannot be read alone for this work.

## More information

- The [feature spec](../feature-spec.md): its Risk row, and problems 1 and 2 of section 4 with their tests in section 4.1.

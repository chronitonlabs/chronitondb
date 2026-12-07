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

# DEC-STCHK-0003. The startup checks table stays at Normal risk

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-07 |
| Deciders | The maintainers |
| References | Issue #217, the [design record](../design-record.md), [DEC-STCHK-0001](DEC-STCHK-0001-the-startup-checks-table-lists-the-checks-an-operator-can-switch.md), [DEC-JVMEM-0013](../../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0013-the-view-stays-at-normal-risk-and-the-runs-of-its-two-tests-are-named.md), [DEC-JVMRT-0004](../../JVMRT-jvm-runtime-view/decisions/DEC-JVMRT-0004-the-jvm-runtime-table-stays-at-normal-risk.md), [classification.md](../../../process/classification.md#risk), [testing.md](../../../process/testing.md#when-each-test-runs), [PRINCIPLE-059](../../../process/principles.md#principle-059), [PRINCIPLE-069](../../../process/principles.md#principle-069), [PRINCIPLE-072](../../../process/principles.md#principle-072) |
| Areas | observability, configuration |
| Supersedes | None |

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Context and problem statement](#context-and-problem-statement)
- [Considered options](#considered-options)
- [Decision outcome](#decision-outcome)
  - [Consequences](#consequences)
- [More information](#more-information)

## Context and problem statement

[DEC-STCHK-0001](DEC-STCHK-0001-the-startup-checks-table-lists-the-checks-an-operator-can-switch.md) adds one read only virtual table, `system_views.startup_checks`, and edits two files of Apache Cassandra's startup checks so that the table and each check share one decision. Issue #217 carries the label `risk:normal`, and the [design record](../design-record.md) of the table carries Normal risk in its Risk row.

The risk of a change is the worst it could cause if it were wrong ([PRINCIPLE-069](../../../process/principles.md#principle-069)). The design record names three faults that the class table of [classification.md](../../../process/classification.md#risk) rates Critical.

1. **A wrong value.** The table could show a check as enabled that the node skipped, or the other way round. The class table rates an incorrect response as a Correctness fault of Critical risk.
2. **A node that does not start because of the table.** Apache Cassandra builds the tables of `system_views` once, when a node starts: `CassandraDaemon.setupVirtualKeyspaces`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:534`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, registers `SystemViewsKeyspace.instance` at line 537. The same code stands at the same lines in the base of the line, Apache Cassandra cassandra-5.0 at `76550e931481`. A table class whose constructor or static initialiser throws would stop that step on every node that runs the release. The class table rates a node that is unavailable as an Availability fault of Critical risk.
3. **An edited check that decides wrongly.** The change moves the decision of the data centre check and of the rack check into a method each: `StartupChecks.checkDatacenter`, `src/java/org/apache/cassandra/service/StartupChecks.java:736`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, and `StartupChecks.checkRack`, `src/java/org/apache/cassandra/service/StartupChecks.java:773`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`. The base of the line has both at the same lines. A fault in that edit could make a check run where an operator turned it off, which stops the start of that node, an Availability fault. It could also make a check not run where it is on, which lets a node start in a changed data centre or rack. Such a node then counts as a replica of other data than it holds, so reads can miss rows until an operator sets the node right, a Correctness fault.

The memory pools table and the JVM runtime table have the first two faults. [DEC-JVMEM-0013](../../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0013-the-view-stays-at-normal-risk-and-the-runs-of-its-two-tests-are-named.md) and [DEC-JVMRT-0004](../../JVMRT-jvm-runtime-view/decisions/DEC-JVMRT-0004-the-jvm-runtime-table-stays-at-normal-risk.md) keep those tables at Normal risk with both faults named, each for its own table only. Neither table edits a startup check, so the third fault is new here. So the question had to be answered for this table: does it keep Normal risk, or is it raised to Critical risk.

## Considered options

1. Normal risk. The work keeps the class of its label, and the design record names each fault beside the test that catches it.
2. Critical risk. The label of the issue is raised, as the class table reads for an incorrect response and for a node that is unavailable.

## Decision outcome

Chosen option: "Normal risk", because each fault is named with the test that catches it ([PRINCIPLE-072](../../../process/principles.md#principle-072)), and the class then matches the one decided for the memory pools table and the JVM runtime table, which share the first two faults ([PRINCIPLE-059](../../../process/principles.md#principle-059)). The edit moves the three statements by which each of the two checks works out its decision into a method that the check calls. The check keeps its line at WARN under the condition it has today, so a start tests once more whether the start option is present, and no condition of a check changes. A test runs each check for every combination of the value of the file and of the start option, with a stored data centre or rack that differs, and it passes on the line before the edit and after it. Option 2 would add no test, since the design record plans every one of these tests under either class.

1. The work on the startup checks table stays at Normal risk. The label on the issue is not changed.
2. The design record names the three faults in its Risk row and in its section on where problems could occur, each with the test that catches it.
3. The design record plans a test that starts a node and reads the table, a test that compares each row with what its check does, and a test that runs the data centre check and the rack check for every combination of the value of the file and of the start option.
4. This is a departure from the Correctness and Availability rows of the class table in [classification.md](../../../process/classification.md#risk), made for this work only. It changes no rule of that page, and the class of other work is decided by its own facts.

### Consequences

- Good: the record and the code follow the Normal path, with the checks and the review of that class.
- Good: this table, the memory pools table and the JVM runtime table share the first two faults and carry the same class, so a reader who knows one knows the other.
- Bad: the checks that only Critical risk brings are not made: the independent checks of the record in rounds until two in a row are clean, every review checklist, and a review of each code pull request by the security engineer ([classification.md](../../../process/classification.md#what-each-class-changes)).
- Bad: unlike the first two faults, the third can change which data a node serves. Only the tests show that the edit keeps what the two checks do.
- Bad: the class of this work differs from what the class table says for an incorrect response and for a node that is unavailable, so the table cannot be read alone for this work. It is the third recorded departure of this kind on the line, after DEC-JVMEM-0013 and DEC-JVMRT-0004.

## More information

- The [design record](../design-record.md): its Risk row, and problems 1 to 3 of its section on where problems could occur. The test plan under that section names the tests that catch the three faults and the runs they are part of.
- [testing.md](../../../process/testing.md#when-each-test-runs): when each test runs.
- [PRINCIPLE-069](../../../process/principles.md#principle-069): a maintainer may change the class of a change at any time.

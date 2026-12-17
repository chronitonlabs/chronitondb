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

# DEC-SNTCH-0004. The snitch scores command stays at Normal risk

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-16 |
| Deciders | The maintainers |
| References | Issue #221, the [design record](../design-record.md), [DEC-SNTCH-0001](DEC-SNTCH-0001-nodetool-gains-the-command-dynamicsnitchscores.md), [DEC-JVMEM-0013](../../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0013-the-view-stays-at-normal-risk-and-the-runs-of-its-two-tests-are-named.md), [DEC-JVMRT-0004](../../JVMRT-jvm-runtime-view/decisions/DEC-JVMRT-0004-the-jvm-runtime-table-stays-at-normal-risk.md), [DEC-STCHK-0003](../../STCHK-startup-checks-view/decisions/DEC-STCHK-0003-the-startup-checks-table-stays-at-normal-risk.md), [classification.md](../../../process/classification.md#risk), [testing.md](../../../process/testing.md#when-each-test-runs), [PRINCIPLE-059](../../../process/principles.md#principle-059), [PRINCIPLE-069](../../../process/principles.md#principle-069), [PRINCIPLE-072](../../../process/principles.md#principle-072) |
| Areas | tools, observability |
| Supersedes | None |

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Context and problem statement](#context-and-problem-statement)
- [Considered options](#considered-options)
- [Decision outcome](#decision-outcome)
  - [Consequences](#consequences)
- [More information](#more-information)

## Context and problem statement

[DEC-SNTCH-0001](DEC-SNTCH-0001-nodetool-gains-the-command-dynamicsnitchscores.md) adds the read only command `nodetool dynamicsnitchscores`. Issue #221 carries the label `risk:normal`, and the [design record](../design-record.md) of the command carries Normal risk in its Risk row.

The risk of a change is the worst it could cause if it were wrong ([PRINCIPLE-069](../../../process/principles.md#principle-069)). The design record names one fault of the command that the class table of [classification.md](../../../process/classification.md#risk) rates Critical.

**A wrong row.** The command could print a score beside the wrong address, leave out a node the dynamic snitch holds a score for, print a node twice, print the rows in a wrong order, or print the scores of another node than the one asked. The class table rates an incorrect response as a Correctness fault of Critical risk. An operator who reads a wrong row could take a healthy node for a slow one, and for example give it a severity, or miss the node that is slow.

Three tables of the line that show the state of a node have the same fault, a wrong value in what an operator reads. [DEC-JVMEM-0013](../../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0013-the-view-stays-at-normal-risk-and-the-runs-of-its-two-tests-are-named.md), [DEC-JVMRT-0004](../../JVMRT-jvm-runtime-view/decisions/DEC-JVMRT-0004-the-jvm-runtime-table-stays-at-normal-risk.md) and [DEC-STCHK-0003](../../STCHK-startup-checks-view/decisions/DEC-STCHK-0003-the-startup-checks-table-stays-at-normal-risk.md) keep those tables at Normal risk with the fault named. Each does so for its own work only, and says that the class of other work is decided by its own facts. So the question had to be answered again for this command: does it keep Normal risk, or is it raised to Critical risk.

## Considered options

1. Normal risk. The command keeps the class of its label, and the design record names the fault with the tests that catch it.
2. Critical risk. The label of the issue is raised, as the class table reads for an incorrect response.

## Decision outcome

Chosen option: "Normal risk", because what the fault can do is bounded, the fault is named with the tests that catch it ([PRINCIPLE-072](../../../process/principles.md#principle-072)), and the class then matches the one decided for the three tables that share the fault ([PRINCIPLE-059](../../../process/principles.md#principle-059)). The command reads two JMX attributes of one node, stores nothing and sends nothing between nodes. So a wrong row can damage no data and can change no answer to a client, and it misleads the operator who runs the command about the node it was run on. Option 2 would add no test, since the design record plans each of these tests under either class.

1. The work on the command `nodetool dynamicsnitchscores` stays at Normal risk. The label on the issue is not changed.
2. The design record MUST name the fault in its Risk row and as problem 1 of its section on where problems could occur, with the tests that catch it.
3. The design record MUST plan tests that compare the rows of the command with the map of the snitch object and with expected values written out in the test, and a test on three real node processes that finds a row for each node on the node it reads through.
4. This is a departure from the Correctness row of the class table in [classification.md](../../../process/classification.md#risk), made for this command only. It changes no rule of that page, and the class of other work is decided by its own facts.

### Consequences

- Good: the record and the code follow the Normal path, with the checks and the review of that class.
- Good: the command and the three tables of the line that share the fault carry the same class, so a reader who knows one knows the other.
- Bad: the checks that only Critical risk brings are not made: the independent checks of the record in rounds until two in a row are clean, every review checklist, and a review of each code pull request by the security engineer ([classification.md](../../../process/classification.md#what-each-class-changes)).
- Bad: an operator can act on a wrong row, for example by giving a node a severity, which changes how the node orders its replicas for reads. Only the tests show that the rows are those of the snitch.
- Bad: the class of this work differs from what the class table says for an incorrect response, so the table cannot be read alone for this work. It is the fourth recorded departure of this kind on the line, after DEC-JVMEM-0013, DEC-JVMRT-0004 and DEC-STCHK-0003.

## More information

- The [design record](../design-record.md): its Risk row, and problem 1 of its section on where problems could occur. Item 2 of the test plan under that section names the tests that catch the fault and the runs they are part of.
- [testing.md](../../../process/testing.md#when-each-test-runs): when each test runs.
- [PRINCIPLE-069](../../../process/principles.md#principle-069): a maintainer may change the class of a change at any time.

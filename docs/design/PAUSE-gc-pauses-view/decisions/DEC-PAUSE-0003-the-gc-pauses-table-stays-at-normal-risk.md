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

# DEC-PAUSE-0003. The GC pauses table stays at Normal risk

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-29 |
| Deciders | The maintainers |
| References | Issue #237, the [design record](../design-record.md), [DEC-PAUSE-0001](DEC-PAUSE-0001-the-table-keeps-its-own-interval-fed-by-the-stock-garbage-collection-listener.md), [DEC-JVMEM-0013](../../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0013-the-view-stays-at-normal-risk-and-the-runs-of-its-two-tests-are-named.md), [DEC-JVMRT-0004](../../JVMRT-jvm-runtime-view/decisions/DEC-JVMRT-0004-the-jvm-runtime-table-stays-at-normal-risk.md), [DEC-STCHK-0003](../../STCHK-startup-checks-view/decisions/DEC-STCHK-0003-the-startup-checks-table-stays-at-normal-risk.md), [DEC-DIRSP-0003](../../DIRSP-directory-space-view/decisions/DEC-DIRSP-0003-the-data-directories-table-stays-at-normal-risk.md), [DEC-SNTCH-0004](../../SNTCH-dynamic-snitch-scores/decisions/DEC-SNTCH-0004-the-snitch-scores-command-stays-at-normal-risk.md), [classification.md](../../../process/classification.md#risk), [PRINCIPLE-059](../../../process/principles.md#principle-059), [PRINCIPLE-069](../../../process/principles.md#principle-069), [PRINCIPLE-072](../../../process/principles.md#principle-072) |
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

[DEC-PAUSE-0001](DEC-PAUSE-0001-the-table-keeps-its-own-interval-fed-by-the-stock-garbage-collection-listener.md) adds the read only virtual table `system_views.jvm_gc_pauses` and one line in the garbage collection listener of Apache Cassandra®. Issue #237 carries the label `risk:normal`.

The risk of a change is the worst it could cause if it were wrong ([PRINCIPLE-069](../../../process/principles.md#principle-069)). The design record names faults that the class table of [classification.md](../../../process/classification.md#risk) rates Critical: a wrong value in the table, which is an incorrect response, and a node that does not start because of the table, which is an unavailable node. The memory pools, JVM runtime, startup checks and data directories tables have the same two faults, and DEC-JVMEM-0013, DEC-JVMRT-0004, DEC-STCHK-0003 and DEC-DIRSP-0003 keep each of them at Normal risk, each for its own table only. DEC-SNTCH-0004 keeps the snitch scores command at Normal risk the same way, for that command only. So the question had to be answered for this table.

## Considered options

1. Normal risk. The work keeps the class of its label, and the design record names each fault beside the test that catches it.
2. Critical risk. The label of the issue is raised, as the class table reads for an incorrect response and for an unavailable node.

## Decision outcome

Chosen option: "Normal risk", because each fault is named with the test that catches it ([PRINCIPLE-072](../../../process/principles.md#principle-072)), and the class then matches the one decided for the earlier tables of the line that share these faults ([PRINCIPLE-059](../../../process/principles.md#principle-059)). The table reads no data file and writes nothing.

1. The work on the GC pauses table stays at Normal risk. The label on the issue is not changed.
2. The design record names the faults in its Risk row and in its section on where problems could occur, each with the test that catches it.
3. This is a departure from the Correctness and Availability rows of the class table, made for this work only. It changes no rule of that page.

### Consequences

- Good: the record and the code follow the Normal path, with the checks and the review of that class.
- Good: this table and the tables before it that share the faults carry the same class.
- Bad: the checks that only Critical risk brings are not made, such as rounds of independent checks until two in a row are clean, every review checklist, and a review of each code pull request by the security engineer.
- Bad: the class differs from what the class table says for these faults. It is the sixth recorded departure of this kind on the line, after those of DEC-JVMEM-0013, DEC-JVMRT-0004, DEC-STCHK-0003, DEC-DIRSP-0003 and DEC-SNTCH-0004.

## More information

- The [design record](../design-record.md): its Risk row, and the section on where problems could occur with its test plan.

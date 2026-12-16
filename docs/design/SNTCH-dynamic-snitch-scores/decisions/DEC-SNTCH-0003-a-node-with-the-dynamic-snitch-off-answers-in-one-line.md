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

# DEC-SNTCH-0003. A node with the dynamic snitch off answers in one line, with exit status 0

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-16 |
| Deciders | The maintainers |
| References | Issue #221, the [design record](../design-record.md), [DEC-SNTCH-0001](DEC-SNTCH-0001-nodetool-gains-the-command-dynamicsnitchscores.md), [PRINCIPLE-057](../../../process/principles.md#principle-057), [PRINCIPLE-059](../../../process/principles.md#principle-059) |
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

[DEC-SNTCH-0001](DEC-SNTCH-0001-nodetool-gains-the-command-dynamicsnitchscores.md) adds the command `nodetool dynamicsnitchscores`. It had to be settled what the command does on a node whose dynamic snitch is not enabled.

What follows was read in ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, in files that the line does not change against its base, Apache Cassandra® cassandra-5.0 at `76550e931481`.

1. A node with the setting `dynamic_snitch: false` has no dynamic snitch and so no MBean of one. `DatabaseDescriptor.createEndpointSnitch`, `src/java/org/apache/cassandra/config/DatabaseDescriptor.java:1685`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, wraps the configured snitch in a dynamic snitch only where the setting is true.
2. A nodetool command that reads an MBean that does not exist ends in the text `Server is not initialized yet, cannot run nodetool.`: `NodeTool.err`, `src/java/org/apache/cassandra/tools/NodeTool.java:324`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, gives it at line 328. That text would be wrong for a node whose dynamic snitch is off.
3. A command of Apache Cassandra answers for a feature that is off with one line and returns. `AutoRepairStatus.execute`, `src/java/org/apache/cassandra/tools/nodetool/AutoRepairStatus.java:45`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, prints `Auto-repair is not enabled` at line 52, and the exit status is 0.
4. A command that throws for a wrong argument ends with `nodetool: <message>` and exit status 1: `NodeTool.execute`, `src/java/org/apache/cassandra/tools/NodeTool.java:96`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, at lines 277 to 288.

The [design record](../design-record.md), section 4, says what Apache Cassandra as it is now shows for the same code.

## Considered options

1. The command prints one line that says the dynamic snitch is not enabled, on standard output, and ends with exit status 0.
2. The command fails with that line as its error, and ends with exit status 1.

## Decision outcome

Chosen option: "One line on standard output, with exit status 0", because that is how a command of Apache Cassandra beside it answers for a feature that is off, and a node whose dynamic snitch is off is in a state its operator chose, not in a fault ([PRINCIPLE-059](../../../process/principles.md#principle-059)).

1. On a node whose dynamic snitch is not enabled, the command MUST print one line that says so and nothing else (REQ-SNTCH-010). The design record gives the wording of the line.
2. The line goes to the standard output, and nodetool MUST then end with exit status 0 (REQ-SNTCH-011).
3. The command tests whether the dynamic snitch is enabled before it reads the scores, so it never ends in `Server is not initialized yet, cannot run nodetool.` for this reason.

### Consequences

- Good: an operator reads why there are no scores.
- Good: the answer matches `nodetool autorepairstatus` on a node with auto-repair off.
- Bad: a script cannot tell this answer from a list of scores by the exit status. It has to read the line.

## More information

- The [design record](../design-record.md): section 1 for the requirements and, in its step 1, for how the command tests whether the dynamic snitch is enabled, and section 3, under Apache Cassandra hook points, for the method that the command shares with `nodetool describecluster` for that test.
- [PRINCIPLE-057](../../../process/principles.md#principle-057): what an operator sees is decided by the maintainers.

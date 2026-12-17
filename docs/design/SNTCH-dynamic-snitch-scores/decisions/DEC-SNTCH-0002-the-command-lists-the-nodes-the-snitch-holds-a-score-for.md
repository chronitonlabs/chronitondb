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

# DEC-SNTCH-0002. The command lists the nodes the snitch holds a score for, lowest score first

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-16 |
| Deciders | The maintainers |
| References | Issue #221, the [design record](../design-record.md), [DEC-SNTCH-0001](DEC-SNTCH-0001-nodetool-gains-the-command-dynamicsnitchscores.md), [PRINCIPLE-030](../../../process/principles.md#principle-030), [PRINCIPLE-057](../../../process/principles.md#principle-057), [PRINCIPLE-059](../../../process/principles.md#principle-059) |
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

[DEC-SNTCH-0001](DEC-SNTCH-0001-nodetool-gains-the-command-dynamicsnitchscores.md) adds the command `nodetool dynamicsnitchscores`. It had to be settled which nodes get a row in its output, and in which order.

What follows was read in ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, in a file that the line does not change against its base, Apache Cassandra® cassandra-5.0 at `76550e931481`.

1. The dynamic snitch holds a score only for a node it holds latency samples of. `DynamicEndpointSnitch.updateScores`, `src/java/org/apache/cassandra/locator/DynamicEndpointSnitch.java:282`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, builds the map of the scores from those nodes and from no other, at lines 297 to 322, and replaces the whole map at line 323.
2. The samples are removed at each reset. `DynamicEndpointSnitch.reset`, at line 326 of the same file, removes every sample, and the snitch runs it every `dynamic_snitch_reset_interval`, 10 minutes by default. So after a reset the map is empty until the node reads again, and a node that was not read from since the last reset is not in the map.
3. A lower score is a faster node. Where the snitch orders two replicas by their scores, the one with the lower score comes first: `DynamicEndpointSnitch.compareEndpoints`, at line 237 of the same file, at lines 254 to 257. With the setting `dynamic_snitch_badness_threshold` above 0, which is the default, the snitch keeps the order of the snitch underneath until a score is worse than that order allows, at lines 193 to 226.
4. The map can hold a score for the node itself, since a read the node serves itself gives a sample for its own address.

The [design record](../design-record.md), section 4, has each of these with the code of the read path and says what Apache Cassandra as it is now shows.

## Considered options

1. One row for each node the snitch holds a score for at that moment, lowest score first. One line that says so when the snitch holds no score.
2. One row for each node of the ring. A node the snitch holds no score for shows `?` in place of a score.

## Decision outcome

Chosen option: "One row for each node the snitch holds a score for, lowest score first", because the output then shows exactly what the snitch holds, from one read of the node ([PRINCIPLE-030](../../../process/principles.md#principle-030)). Option 2 needs a second read, for the nodes of the ring, and the two answers can differ for a moment, so a row could show `?` for a node that has a score by then.

1. The command MUST print exactly one row for each node in the map of the scores that the node gives (REQ-SNTCH-002). It prints no row for any other node.
2. A row shows the address of the node and its score.
3. The rows MUST be in the order of their scores, the lowest first (REQ-SNTCH-006). The first row is the node the snitch rates as the fastest.
4. A node the snitch holds a score for gets its row whether it is a peer or the node itself.
5. Where the snitch holds no score, the command MUST print one line that says so and nothing else (REQ-SNTCH-009).

### Consequences

- Good: the rows are the content of the JMX attribute, so the command and a JMX client show the same nodes.
- Good: one read of the node, so the output is one state of the snitch and not a mix of two.
- Bad: a node that was not read from since the last reset has no row. An operator who expects every node of the ring has to know that. The reference page says so.
- Bad: on a node that coordinates few reads, the output is often the one line, or a short list.

## More information

- The [design record](../design-record.md): section 1 for the requirements, section 5 for the details of form, such as the header and the number of decimal places.
- [PRINCIPLE-057](../../../process/principles.md#principle-057): what an operator sees is decided by the maintainers. [PRINCIPLE-059](../../../process/principles.md#principle-059): a user visible choice says what it matches.
- The one line for a snitch that holds no score matches a command of Apache Cassandra that has nothing to list: `ListPendingHints.execute`, `src/java/org/apache/cassandra/tools/nodetool/ListPendingHints.java:41`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, prints `This node does not have any pending hints` at line 46 and no table.

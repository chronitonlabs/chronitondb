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

# DEC-SNTCH-0001. nodetool gains the command dynamicsnitchscores

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-16 |
| Deciders | The maintainers |
| References | Issue #221, the [design record](../design-record.md), [PRINCIPLE-054](../../../process/principles.md#principle-054), [PRINCIPLE-057](../../../process/principles.md#principle-057), [PRINCIPLE-060](../../../process/principles.md#principle-060), [PRINCIPLE-079](../../../process/principles.md#principle-079), [PRINCIPLE-082](../../../process/principles.md#principle-082) |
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

Issue #221 asks that an operator can see with nodetool, for one node, the score its dynamic snitch gives each peer. It had to be settled by which way an operator gets the scores with nodetool, and under which name.

What follows was read in ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, in files that the line does not change against its base, Apache Cassandra® cassandra-5.0 at `76550e931481`.

1. A node gives the scores as one JMX attribute. `DynamicEndpointSnitchMBean.getScoresWithPort`, `src/java/org/apache/cassandra/locator/DynamicEndpointSnitchMBean.java:27`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, returns the map of the scores, on the MBean `org.apache.cassandra.db:type=DynamicEndpointSnitch`.
2. No nodetool command prints the map. `NodeProbe.getDynamicEndpointSnitchInfoProxy`, `src/java/org/apache/cassandra/tools/NodeProbe.java:1186`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, gives nodetool the MBean, and its one caller is `DescribeCluster.execute`, `src/java/org/apache/cassandra/tools/nodetool/DescribeCluster.java:43`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, which asks it for the name of the snitch underneath.
3. nodetool wraps a general JMX command. `Sjk.execute`, `src/java/org/apache/cassandra/tools/nodetool/Sjk.java:99`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, runs the commands of the library sjk-core, among them `mx`, which reads an attribute by the name of its MBean and its own name. What that command prints for the map was not checked by a run.

The [design record](../design-record.md), section 4, says what Apache Cassandra as it is now shows for the same code.

## Considered options

1. A new read only command, `nodetool dynamicsnitchscores`.
2. The same command under the shorter name `nodetool snitchscores`.
3. No new command. A reference page gives the line of `nodetool sjk mx` that reads the attribute.

## Decision outcome

Chosen option: "A new read only command, `nodetool dynamicsnitchscores`", because the issue asks for the scores without the names of an MBean and its attribute, and the full name says what the command prints ([PRINCIPLE-079](../../../process/principles.md#principle-079)). Only the dynamic snitch has scores, so the shorter name of option 2 says less. Option 3 adds nothing to keep, but it leaves the command out of `nodetool help`, leaves the option `-pp` without effect, and gives no clear answer on a node whose dynamic snitch is off ([PRINCIPLE-054](../../../process/principles.md#principle-054), which keeps an addition that a requirement needs).

1. nodetool MUST have the command `dynamicsnitchscores` (REQ-SNTCH-001).
2. The command prints the scores that the dynamic snitch of the node it is run against holds. [DEC-SNTCH-0002](DEC-SNTCH-0002-the-command-lists-the-nodes-the-snitch-holds-a-score-for.md) and [DEC-SNTCH-0003](DEC-SNTCH-0003-a-node-with-the-dynamic-snitch-off-answers-in-one-line.md) say what it prints.
3. The command only reads. The method `execute` of the command MUST make no call to the node beside its two reads of a JMX attribute (REQ-SNTCH-013), so the command changes nothing on the node.
4. The name follows the names of nodetool's own commands, lowercase words joined with no mark between them, such as `failuredetector` ([PRINCIPLE-060](../../../process/principles.md#principle-060)).

### Consequences

- Good: an operator finds the command in `nodetool help` and needs no JMX client and no name of an MBean.
- Good: the command follows the options every nodetool command has, `-pp` among them.
- Bad: one more name to keep. Once a release ships it, the name stays for the line ([PRINCIPLE-082](../../../process/principles.md#principle-082)).
- Bad: the name is long to type.

## More information

- The [design record](../design-record.md): section 1 for the requirements, section 3 for the two edits to files of Apache Cassandra, the hook in `NodeTool.java` and the refactor in `DescribeCluster.java`, section 5 for the details of form.
- [PRINCIPLE-057](../../../process/principles.md#principle-057): what an operator sees is decided by the maintainers.

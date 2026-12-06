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

# DEC-JVMRT-0001. The start time and the uptime of a node are read from a new virtual table

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-06 |
| Deciders | The maintainers |
| References | Issue #211, the [design record](../design-record.md), [PRINCIPLE-054](../../../process/principles.md#principle-054), [PRINCIPLE-057](../../../process/principles.md#principle-057), [PRINCIPLE-078](../../../process/principles.md#principle-078), [PRINCIPLE-082](../../../process/principles.md#principle-082) |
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

Issue #211 asks that an operator can read from CQL, on any node, when that node last started and how long it has been up, so that a rolling restart can be followed without a login to each node. It had to be settled where an operator reads the two values.

Apache Cassandra shows the uptime of a node's JVM over JMX and nowhere in CQL. What follows was read in ChronitonDB chronitondb-sandbox at `8f17d144ac06`, in files that the line does not change against its base, Apache Cassandra cassandra-5.0 at `76550e931481`.

1. `Info.execute`, `src/java/org/apache/cassandra/tools/nodetool/Info.java:65`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, prints `Uptime (seconds)` from `NodeProbe.getUptime`, `src/java/org/apache/cassandra/tools/NodeProbe.java:874`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, which asks the JVM's `RuntimeMXBean` over JMX.
2. The nearest value in CQL is the gossip generation. `SystemKeyspace.incrementAndGetGeneration`, `src/java/org/apache/cassandra/db/SystemKeyspace.java:1129`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, gives the current second, or the stored value plus one when that is not smaller than the current second, and writes it to `system.local`. `StorageService.prepareToJoin` calls it when the node starts gossip, at `src/java/org/apache/cassandra/service/StorageService.java:1219`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`.
3. `StorageService.startGossiping`, at line 602 of the same file, starts gossip again on an operator's request with the current second as the generation, at line 621. So the generation of a node changes while its JVM keeps running.
4. `GossipInfoTable.data`, `src/java/org/apache/cassandra/db/virtual/GossipInfoTable.java:87`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, shows the `generation` of every endpoint on one node, at line 100.

The [design record](../design-record.md), section 4, says what Apache Cassandra as it is now shows for the same code.

## Considered options

1. A new read only virtual table. Each node shows the start time and the uptime of its own JVM in one row, and takes both from the JVM at each read.
2. No code. A documentation page names the two columns Apache Cassandra already has for the gossip generation and says what they mean, and a reader works out an uptime from the generation and its own clock.

## Decision outcome

Chosen option: "A new read only virtual table", because it gives both values the issue asks for, as the JVM itself counts them, and it is the least that does so ([PRINCIPLE-054](../../../process/principles.md#principle-054)). The gossip generation is the second at which a node started gossip, not the start of its JVM. It changes when an operator starts gossip again on a running node, so such a node would look restarted. It gives no uptime, so a reader would have to subtract it from a clock of its own.

1. A node MUST show the start time and the uptime of its own JVM in a read only virtual table of the keyspace `system_views`.
2. The node MUST take both values from its JVM at each read that returns the row. The table runs no thread, keeps no value between two reads and sends no message to another node.
3. Each node answers for itself. The feature adds no way to read the values of another node.

### Consequences

- Good: an operator reads the start time and the uptime of a node with one statement, and the uptime is the value `nodetool info` prints for that node.
- Good: a restart of gossip on a running node does not change what the table shows.
- Bad: the project has one more table to build, test and document, and its name and its column names are kept for the whole line once a release ships them ([PRINCIPLE-082](../../../process/principles.md#principle-082)).
- Bad: one statement does not list every node. A tool that follows a rolling restart reads the table on each node.
- Neutral: the gossip generation stays as it is, and an operator can still read it for every node from one node.
- Neutral: `nodetool info`, JMX and the tables that Apache Cassandra has stay as they are. The tables of Apache Cassandra that list what a node holds show the new table.

## More information

- The [design record](../design-record.md): section 1 for the requirements and section 4 for the code that was read.
- [DEC-JVMRT-0002](DEC-JVMRT-0002-the-table-is-named-jvm-runtime.md) for the name and the columns, and [DEC-JVMRT-0003](DEC-JVMRT-0003-the-jvm-runtime-table-has-no-switch.md) for the switch.

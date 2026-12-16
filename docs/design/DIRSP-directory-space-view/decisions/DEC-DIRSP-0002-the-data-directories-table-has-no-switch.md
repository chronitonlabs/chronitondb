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

# DEC-DIRSP-0002. The data directories table has no switch and is not held back

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-16 |
| Deciders | The maintainers |
| References | Issue #219, the [design record](../design-record.md), [DEC-DIRSP-0001](DEC-DIRSP-0001-the-data-directories-table-lists-the-data-directories-with-the-space-the-node-can-write.md), [DEC-JVMEM-0001](../../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0001-jvm-memory-pools-view-has-no-switch.md), [DEC-JVMRT-0003](../../JVMRT-jvm-runtime-view/decisions/DEC-JVMRT-0003-the-jvm-runtime-table-has-no-switch.md), [DEC-STCHK-0002](../../STCHK-startup-checks-view/decisions/DEC-STCHK-0002-the-startup-checks-table-has-no-switch.md), [PRINCIPLE-003](../../../process/principles.md#principle-003), [PRINCIPLE-016](../../../process/principles.md#principle-016), [PRINCIPLE-026](../../../process/principles.md#principle-026), [PRINCIPLE-059](../../../process/principles.md#principle-059), [PRINCIPLE-089](../../../process/principles.md#principle-089) |
| Areas | observability, storage |
| Supersedes | None |

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Context and problem statement](#context-and-problem-statement)
- [Considered options](#considered-options)
- [Decision outcome](#decision-outcome)
  - [Consequences](#consequences)
- [More information](#more-information)

## Context and problem statement

[DEC-DIRSP-0001](DEC-DIRSP-0001-the-data-directories-table-lists-the-data-directories-with-the-space-the-node-can-write.md) adds one read only virtual table to `system_views`, a keyspace that Apache Cassandra defines in code. Two rules of the project read differently for such a table, as they did for the four tables that the line has decided.

[PRINCIPLE-003](../../../process/principles.md#principle-003) and the edge of [PRINCIPLE-089](../../../process/principles.md#principle-089) say that a definition the project adds to a keyspace that Apache Cassandra defines in code is added only by a feature that is held back until every node has it. Read by the letter, the table would ship off behind a switch.

[PRINCIPLE-016](../../../process/principles.md#principle-016) holds a feature back when it sends, gossips, streams or commits something a node without it cannot read. It gives any other purely additive feature a switch only when something needs the feature turned off. The table does none of the four, and nothing needs it turned off.

The principle names load on a shared path as a risk that can need a switch, and the table has such a path: a read runs on a request thread of the node, which every client shares, and waits for as long as a file system takes to answer. That risk is met by a bound and needs no switch. [DEC-DIRSP-0004](DEC-DIRSP-0004-one-read-of-the-data-directories-table-builds-its-rows-at-a-time.md) lets one read of the table build its rows at a time, so the table holds one request thread at most, whatever number of clients read it. A switch could take that one thread back only by turning the whole table off, and the bound already keeps the other request threads free.

The memory pools table, the garbage collectors table, the JVM runtime table and the startup checks table each took an exception for itself only ([DEC-JVMEM-0001](../../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0001-jvm-memory-pools-view-has-no-switch.md), the [short record of the garbage collectors table](../../172-let-operators-see-a-node-s-jvm-garbage/short-record.md), [DEC-JVMRT-0003](../../JVMRT-jvm-runtime-view/decisions/DEC-JVMRT-0003-the-jvm-runtime-table-has-no-switch.md) and [DEC-STCHK-0002](../../STCHK-startup-checks-view/decisions/DEC-STCHK-0002-the-startup-checks-table-has-no-switch.md)). Each says that another definition in such a keyspace is decided by its own record. So the question had to be answered again for this table.

The facts were read in ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, in files that the line does not change against its base, Apache Cassandra cassandra-5.0 at `76550e931481`.

1. A virtual keyspace is kept in the node's own registry. `CassandraDaemon.setupVirtualKeyspaces`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:534`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, registers `SystemViewsKeyspace.instance` there at line 537, when the node starts. The definition of a virtual table is built in the memory of each node. It is not written to the schema tables, to a data file or to the commit log, and no node sends it to another.
2. A read of a virtual table is answered by the node that receives it, with no message to another node: `PartitionRangeReadCommand.VirtualTablePartitionRangeReadCommand.execute`, `src/java/org/apache/cassandra/db/PartitionRangeReadCommand.java:547`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, and for a read by key `SinglePartitionReadCommand.VirtualTableSinglePartitionReadCommand.execute`, `src/java/org/apache/cassandra/db/SinglePartitionReadCommand.java:1407`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.

## Considered options

1. No switch. The table is present on every node that runs a release with the feature, from startup.
2. Held back. The table ships off behind a node setting, a read while it is off is refused with an error that names the setting, and an operator turns it on after every node is upgraded.

## Decision outcome

Chosen option: "No switch", as an exception to [PRINCIPLE-003](../../../process/principles.md#principle-003) and to the edge of [PRINCIPLE-089](../../../process/principles.md#principle-089), because nodes share nothing of the table. A hold back protects a node from state it cannot read, and the table gives no node such state. The table also does no work until it is read and keeps no memory, and its reads hold one request thread at most, so nothing needs it turned off. The choice matches what was decided for those four tables ([PRINCIPLE-059](../../../process/principles.md#principle-059)).

Both principles apply to the table as they are written. This record does not read them as leaving a virtual table out. It departs from them for this table.

1. The table is present on every node that runs a release with the feature, from startup.
2. The feature adds no setting, no system property, no command, no JMX MBean and no other switch for the table.
3. The exception is for this table only. It changes no principle, and another definition in a keyspace that Apache Cassandra defines in code is decided by its own record.
4. The design record of the item that adds the table names PRINCIPLE-003 and PRINCIPLE-089 in the `Exceptions` row of its document control table and states the exception with its reason. The maintainers decide it by merging that record.

### Consequences

- Good: an operator has nothing to set and nothing to turn on, and the feature has no off state to build, test or document.
- Good: the table answers on each node from the moment that node runs the release, during a rolling upgrade too.
- Good: the item does not have to create the project's own configuration file and its loading, which option 2 would need for the first setting of the project ([PRINCIPLE-026](../../../process/principles.md#principle-026)).
- Bad: while some nodes do not have the table yet, a read sent to such a node is refused as a read of a table that does not exist.
- Bad: an operator cannot hide the table on one node. Who may read it is set by grants alone.
- Bad: a grant an operator gives on the table by name is a row of the auth tables that names the table. The steps for moving back name its removal.
- Bad: this is the fifth table that takes this exception, and the two principles stay as written, so the next one needs an exception of its own.

## More information

- The [design record](../design-record.md): section 2 for the exception, section 3 for the feature class and section 9 for a cluster with nodes on different releases and for moving back.
- [PRINCIPLE-017](../../../process/principles.md#principle-017): a purely additive feature is on by default.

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

# DEC-JVMRT-0002. The table is named jvm_runtime, with the columns key, started_at and uptime_millis

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-06 |
| Deciders | The maintainers |
| References | Issue #211, the [design record](../design-record.md), [DEC-JVMRT-0001](DEC-JVMRT-0001-start-time-and-uptime-are-read-from-a-new-virtual-table.md), [DEC-JVMEM-0004](../../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0004-view-is-named-jvm-memory-pools.md), [PRINCIPLE-059](../../../process/principles.md#principle-059), [PRINCIPLE-079](../../../process/principles.md#principle-079), [PRINCIPLE-082](../../../process/principles.md#principle-082) |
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

[DEC-JVMRT-0001](DEC-JVMRT-0001-start-time-and-uptime-are-read-from-a-new-virtual-table.md) gives a node a virtual table in `system_views` with the start time and the uptime of its JVM. The name of a table and the names of its columns are what an operator writes in a statement, and they are kept for the whole line once a release ships them ([PRINCIPLE-082](../../../process/principles.md#principle-082)). So the names and the types had to be settled before the table is built.

The line has two tables of the same kind, `system_views.jvm_memory_pools` and `system_views.jvm_garbage_collectors`. Each names the JVM and what the JVM reports. `nodetool info` calls the value Uptime.

What follows was read in ChronitonDB chronitondb-sandbox at `8f17d144ac06`, in files that the line does not change against its base, Apache Cassandra cassandra-5.0 at `76550e931481`.

1. `SystemKeyspace.Local`, `src/java/org/apache/cassandra/db/SystemKeyspace.java:263`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, defines `system.local`, a table with one row, with the partition key `key text` at line 267. `SystemKeyspace.readTruncationRecords` reads that row with `WHERE key = 'local'` at line 807.
2. `StreamingVirtualTable.StreamingVirtualTable`, `src/java/org/apache/cassandra/db/virtual/StreamingVirtualTable.java:44`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, names a time `last_updated_at` with the type `timestamp` and, at line 45, a duration `duration_millis` with the type `bigint`.

## Considered options

1. `system_views.jvm_runtime`, with the columns `key`, `started_at` and `uptime_millis`.
2. `system_views.uptime`, with the same three columns.

## Decision outcome

Chosen option: "`system_views.jvm_runtime`", because it reads like the two JVM tables beside it and names where the values come from, the JVM's runtime bean ([PRINCIPLE-059](../../../process/principles.md#principle-059)). The name holds neither "cassandra" nor "axon" ([PRINCIPLE-079](../../../process/principles.md#principle-079)).

1. The table MUST be named `jvm_runtime`, in the keyspace `system_views`.
2. The table MUST have the partition key `key` of type `text`. Its one row has the key `local`, as the one row of `system.local` has.
3. The table MUST have the column `started_at` of type `timestamp`, the start time of the JVM.
4. The table MUST have the column `uptime_millis` of type `bigint`, the uptime of the JVM in milliseconds.
5. The table has no other column.

### Consequences

- Good: an operator who knows one JVM table of the line finds the third under the same kind of name.
- Good: the column names follow the names Apache Cassandra gives a time and a duration in a virtual table, and the unit stands in the name of the duration.
- Bad: the name of the table does not say uptime, which is the word `nodetool info` uses and an operator may look for. The reference page and the release notes say it.
- Bad: the names are kept for the whole line once a release ships them. A better name later is added beside them and does not replace them.

## More information

- The [design record](../design-record.md): REQ-JVMRT-002 and REQ-JVMRT-003, and section 5 for what each name matches.

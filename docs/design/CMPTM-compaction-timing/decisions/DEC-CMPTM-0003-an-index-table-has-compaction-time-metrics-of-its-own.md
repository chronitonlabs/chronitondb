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

# DEC-CMPTM-0003. An index table has compaction time metrics of its own

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-16 |
| Deciders | The maintainers |
| References | Issue #220, the [design record](../design-record.md), [DEC-CMPTM-0001](DEC-CMPTM-0001-compaction-time-is-measured-for-the-compactions-the-compaction-history-lists.md), [DEC-CMPTM-0002](DEC-CMPTM-0002-compaction-time-is-a-timer-in-microseconds-with-a-counter-of-total-time.md), [PRINCIPLE-059](../../../process/principles.md#principle-059), [PRINCIPLE-079](../../../process/principles.md#principle-079) |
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

A secondary index of the kind Apache Cassandra has had since before its storage attached index keeps its entries in a table of its own, the index table. The node compacts an index table as it compacts any table, and each such compaction writes its row to the compaction history, so [DEC-CMPTM-0001](DEC-CMPTM-0001-compaction-time-is-measured-for-the-compactions-the-compaction-history-lists.md) times it. The question is under which name an operator finds that time.

The facts were read in ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, in files that the line does not change against its base, Apache Cassandra cassandra-5.0 at `76550e931481`.

1. An index table has a store of its own, whose name is the name of the base table, a dot and the name of the index: `TableMetadata.indexTableName`, `src/java/org/apache/cassandra/schema/TableMetadata.java:616`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
2. Apache Cassandra gives the metrics of such a store a type of their own, the type of a table with `Index` before it, and that name as their scope: `TableMetrics.TableMetricNameFactory`, `src/java/org/apache/cassandra/metrics/TableMetrics.java:1293` and `1302`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. The metrics of a table have the type `Table`, and those of an index table the type `IndexTable`.
3. A storage attached index has no index table, so the question does not arise for it.

## Considered options

1. An index table has a timer and a counter of its own, under a type of its own.
2. The time of the compactions of an index table is added to the metrics of its base table.
3. An index table has no metrics of its own, and its compactions show in the metrics of the node only.

## Decision outcome

Chosen option: "An index table has a timer and a counter of its own, under a type of its own", because it is how Apache Cassandra shows every other metric of an index table, and because an operator who looks into a slow index needs its compaction time apart from that of the base table.

1. The metrics of an index table MUST carry the names `org.chronitondb.metrics:type=IndexCompactionTiming,keyspace=<keyspace>,scope=<table>.<index>,name=CompactionTime` and `org.chronitondb.metrics:type=IndexCompactionTiming,keyspace=<keyspace>,scope=<table>.<index>,name=CompactionTotalTime`.
2. A compaction of an index table MUST count in the metrics of the node as well.
3. A compaction of an index table MUST NOT count in the metrics of its base table.

### Consequences

- Good: an operator finds the compaction time of an index table where the other metrics of that table are found, by keyspace and by the scope `<table>.<index>`.
- Good: the time of a base table stays the time of its own compactions.
- Bad: an operator who wants the time a table costs with all its indexes adds the values up.
- Bad: one more type name, `IndexCompactionTiming`, is kept for the line once a release has shipped it.

## More information

- The [design record](../design-record.md): section 1 for the requirements and section 5 for the match with Apache Cassandra.

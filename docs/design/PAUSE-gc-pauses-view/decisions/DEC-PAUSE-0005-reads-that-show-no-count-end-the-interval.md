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


# DEC-PAUSE-0005. Reads that show no count end the interval

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-30 |
| Deciders | The maintainers |
| References | Issue #237, the [design record](../design-record.md), [DEC-PAUSE-0001](DEC-PAUSE-0001-the-table-keeps-its-own-interval-fed-by-the-stock-garbage-collection-listener.md), [DEC-PAUSE-0004](DEC-PAUSE-0004-the-reference-page-names-the-cases-the-table-cannot-count.md), [PRINCIPLE-010](../../../process/principles.md#principle-010), [PRINCIPLE-054](../../../process/principles.md#principle-054) |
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

[DEC-PAUSE-0001](DEC-PAUSE-0001-the-table-keeps-its-own-interval-fed-by-the-stock-garbage-collection-listener.md) ends the interval of the table `system_views.jvm_gc_pauses` on each read that builds its row, and [DEC-PAUSE-0004](DEC-PAUSE-0004-the-reference-page-names-the-cases-the-table-cannot-count.md) covers a read whose filter on a regular column leaves the row out. Three more reads build the row and show none of its counts.

1. **`SELECT COUNT(*)`** returns 1 and no count of pauses.
2. **`SELECT key`** returns `local` and no count of pauses.
3. **A condition on `key` other than equality or `IN`**, such as `WHERE key > 'm'`. It needs filtering, `PartitionKeySingleRestrictionSet.needFiltering`, `src/java/org/apache/cassandra/cql3/restrictions/PartitionKeySingleRestrictionSet.java:145`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, at line 151, so the read covers every key and the condition is applied after the row is built, as for the filtered read of DEC-PAUSE-0004.

`SELECT COUNT(*)` and `SELECT key` name no key, so they are range reads. The range read of `AbstractVirtualTable.select`, `src/java/org/apache/cassandra/db/virtual/AbstractVirtualTable.java:91`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, receives the read's column list and passes it on at line 108, so a table could tell the first two reads from one that selects a count. The table never sees the condition of the third. The base of the line, Apache Cassandra® cassandra-5.0 at `76550e931481`, holds the same code at the same lines.

## Considered options

1. Any read that builds the row ends the interval, and the reference page names the three reads.
2. `SELECT COUNT(*)` and `SELECT key` leave the interval open: the table looks at the read's column list on each read and does not end the interval where it selects no count. Whether a `COUNT(*)` read passes a column list that selects no count was not established. A key slice ends the interval under this option too.

## Decision outcome

Chosen option 1: any read that builds the row ends the interval, and the reference page names `SELECT COUNT(*)`, `SELECT key` and a condition on `key` other than equality or `IN` as reads that end it and show no count. It is one rule with no exception and no added check on a read ([PRINCIPLE-054](../../../process/principles.md#principle-054)), it matches the filtered read of DEC-PAUSE-0004, and it adds nothing to the files of Apache Cassandra ([PRINCIPLE-010](../../../process/principles.md#principle-010)).

### Consequences

- Good: the rule an operator reads on the page has no exception, and the table does one thing on every read that builds the row.
- Good: no read does more work than building the row.
- Bad: a `SELECT COUNT(*)`, a `SELECT key` or a key slice loses the pauses of the interval it ends. The reader must know the page to avoid them.

## More information

- The [design record](../design-record.md), section 1, the requirement REQ-PAUSE-039 and its tests.

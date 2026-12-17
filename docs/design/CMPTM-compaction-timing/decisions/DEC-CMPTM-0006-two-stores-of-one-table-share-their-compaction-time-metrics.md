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

# DEC-CMPTM-0006. Two stores of one table share their compaction time metrics

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-16 |
| Deciders | The maintainers |
| References | Issue #220, the [design record](../design-record.md), [DEC-CMPTM-0002](DEC-CMPTM-0002-compaction-time-is-a-timer-in-microseconds-with-a-counter-of-total-time.md), [PRINCIPLE-037](../../../process/principles.md#principle-037), [PRINCIPLE-054](../../../process/principles.md#principle-054), [PRINCIPLE-055](../../../process/principles.md#principle-055) |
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

The node makes the compaction time metrics of a table when it builds the table store, and removes them when it releases the metrics that Apache Cassandra keeps for that store. A node holds one table store for each table. Code that builds a table store without the bookkeeping of a node can build a second store for a table that already has one in the same process, as tests of Apache Cassandra do. The question is what the metrics of the feature do then.

The facts were read in ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, in files that the line does not change against its base, Apache Cassandra cassandra-5.0 at `76550e931481`.

1. A node builds no second store for a table it holds. It reloads the store it has: `Keyspace.initCf`, `src/java/org/apache/cassandra/db/Keyspace.java:449` to `470`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
2. The table metrics of Apache Cassandra carry the names of the keyspace and the table, so two stores of one table ask the registry for the same names. The registry gives the second store the metric it already holds under a name: `CassandraMetricsRegistry.register`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:155` to `168`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. So the two stores share each table metric of Apache Cassandra.
3. The release of the metrics of a store removes each of them from the registry and from JMX, whatever other store shares the names: `TableMetrics.release`, `src/java/org/apache/cassandra/metrics/TableMetrics.java:898` to `904`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
4. Tests of Apache Cassandra build a second store for a table that has one, with the bookkeeping of the store off: `DiskBoundaryManagerTest.MockCFS`, `test/unit/org/apache/cassandra/db/DiskBoundaryManagerTest.java:208` to `214`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
5. When a store is dropped, Apache Cassandra releases its metrics only after it has unregistered the MBean of the store, and goes on without the release when that step throws: `ColumnFamilyStore.unregisterMBean`, `src/java/org/apache/cassandra/db/ColumnFamilyStore.java:738` to `749`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, and `ColumnFamilyStore.invalidate`, `ColumnFamilyStore.java:697` to `709`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. A store built without bookkeeping has no name for that MBean, line 563 of the same file, so the step throws for it and its metrics stay in the registry.

## Considered options

1. The metrics of the feature behave as the table metrics of Apache Cassandra do: two stores of one table share them, and the release of either store removes them.
2. The feature counts the stores of each table and removes the metrics with the last one.

## Decision outcome

Chosen option: "The metrics of the feature behave as the table metrics of Apache Cassandra do", because a node builds no second store for a table, and because a count of stores would add shared state to every build and every drop of a table for the sake of code that builds a store without the bookkeeping of a node ([PRINCIPLE-054](../../../process/principles.md#principle-054), [PRINCIPLE-055](../../../process/principles.md#principle-055)). An operator then finds the compaction time metrics of a table where and when the other metrics of that table are found.

1. Two table stores of one table in one process MUST share the timer and the counter of that table.
2. The release of the metrics of a table store MUST remove the timer and the counter of its table from the registry and from JMX, whether or not another store of the table lives.
3. The feature MUST NOT keep a count of the stores of a table.

### Consequences

- Good: the compaction time metrics of a table appear and go with its table metrics of Apache Cassandra, by the same two calls.
- Good: nothing is added to the building and the dropping of a table.
- Bad: after the release of one of two stores of a table, the other store records into a timer and a counter that the registry and JMX no longer hold. This arises only where code builds a second store without the bookkeeping of a node, as tests do.
- Bad: where Apache Cassandra does not release the metrics of a table store, as for the store of fact 5, the compaction time metrics of that table stay with them, and a table created again under that name shows the old counts in both.

## More information

- The [design record](../design-record.md): section 1 for the requirements and section 3 for the two calls.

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

# DEC-CMPTM-0007. Table metrics registered before a failed build of a table store stay

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-17 |
| Deciders | The maintainers |
| References | Issue #220, the [design record](../design-record.md), [DEC-CMPTM-0006](DEC-CMPTM-0006-two-stores-of-one-table-share-their-compaction-time-metrics.md), [PRINCIPLE-054](../../../process/principles.md#principle-054) |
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

A node registers the table metrics of a table store while it builds the store: those of Apache Cassandra® first, and those of the compaction time feature by the last statements of the constructor of `TableMetrics`. The build of the store goes on after that. When it fails part way, no store exists whose release would remove what is registered. The question is what happens to the compaction time metrics of that table then.

The facts were read in ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, in a file that the line does not change against its base, Apache Cassandra cassandra-5.0 at `76550e931481`.

1. The constructor of the table store builds the table metrics and then runs more statements, with no catch that releases the metrics when one of them throws: `ColumnFamilyStore.ColumnFamilyStore`, `src/java/org/apache/cassandra/db/ColumnFamilyStore.java:544` to `574`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. So the table metrics of Apache Cassandra for that store stay in the registry and in JMX after such a failure.
2. No way was found for a client or an operator to make those statements throw on a running node.

## Considered options

1. The compaction time metrics stay in the registry and in JMX, as the table metrics of Apache Cassandra for that store stay.
2. The feature registers its metrics only once the table store is built, by a hook at the end of the constructor of the table store, in a fourth file of Apache Cassandra.

## Decision outcome

Chosen option: "The compaction time metrics stay in the registry and in JMX, as the table metrics of Apache Cassandra for that store stay", because the metrics of Apache Cassandra for the same store stay in the same case under either option, and the second option edits a fourth file of Apache Cassandra for a failure that no client and no operator was found to cause ([PRINCIPLE-054](../../../process/principles.md#principle-054)).

1. The change adds no release and no hook for a table store whose build fails. Its edits to files of Apache Cassandra are those that section 3 of the design record names for its three files. The code review reads that those files change by these edits and by nothing else, and that the class `CompactionTimingMetrics` takes a metric out of the registry or out of JMX only in its method `release` and never calls that method itself.

### Consequences

- Good: the change edits no file of Apache Cassandra beyond the three of the design record, and adds nothing to the building of a table store.
- Bad: after such a failure the MBeans and the registry names of the feature that were registered for that table stay, beside the table metrics of Apache Cassandra for it, until the node restarts or a store of that table is built and released.

## More information

- The [design record](../design-record.md): section 3, the first hook.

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

# DEC-PAUSE-0002. The table is named jvm_gc_pauses

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-29 |
| Deciders | The maintainers |
| References | Issue #237, the [design record](../design-record.md), [DEC-PAUSE-0001](DEC-PAUSE-0001-the-table-keeps-its-own-interval-fed-by-the-stock-garbage-collection-listener.md), [DEC-JVMEM-0004](../../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0004-view-is-named-jvm-memory-pools.md), [DEC-JVMRT-0002](../../JVMRT-jvm-runtime-view/decisions/DEC-JVMRT-0002-the-table-is-named-jvm-runtime.md), [PRINCIPLE-059](../../../process/principles.md#principle-059), [PRINCIPLE-079](../../../process/principles.md#principle-079), [PRINCIPLE-082](../../../process/principles.md#principle-082) |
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

[DEC-PAUSE-0001](DEC-PAUSE-0001-the-table-keeps-its-own-interval-fed-by-the-stock-garbage-collection-listener.md) adds one read only virtual table to `system_views`. Its name is kept for the whole line once a release ships it ([PRINCIPLE-082](../../../process/principles.md#principle-082)). The question was the name. The proposed table has one row, keyed `local`, with the columns `interval_millis`, `pause_count`, `total_pause_millis` and `max_pause_millis`, each of type `bigint`.

## Considered options

1. `jvm_gc_pauses`, named like the other tables of the line that show the JVM: `jvm_memory_pools`, `jvm_garbage_collectors` and `jvm_runtime`.
2. `gc_stats`, named after the command `nodetool gcstats`.

## Decision outcome

Chosen option: "`jvm_gc_pauses`", because it follows the names of the tables beside it ([PRINCIPLE-059](../../../process/principles.md#principle-059)) and names what the row counts. It holds neither "cassandra" nor "axon" ([PRINCIPLE-079](../../../process/principles.md#principle-079)).

1. The table is `system_views.jvm_gc_pauses`.
2. Its columns are those proposed with the question: the partition key `key` of type `text`, and `interval_millis`, `pause_count`, `total_pause_millis` and `max_pause_millis`, each of type `bigint`.

### Consequences

- Good: an operator who knows the other JVM tables finds this one by its prefix.
- Bad: the name is not the word of the command an operator may know, so the reference page and the release notes name `nodetool gcstats` beside it.

## More information

- The [design record](../design-record.md), sections 1 and 5.

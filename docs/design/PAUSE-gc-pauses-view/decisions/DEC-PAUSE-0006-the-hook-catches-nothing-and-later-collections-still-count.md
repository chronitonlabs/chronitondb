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

# DEC-PAUSE-0006. The hook catches nothing, and later collections still count

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2027-01-01 |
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

[DEC-PAUSE-0001](DEC-PAUSE-0001-the-table-keeps-its-own-interval-fed-by-the-stock-garbage-collection-listener.md) feeds the interval of the table `system_views.jvm_gc_pauses` by one line in the garbage collection listener of Apache Cassandra®, `GCInspector.handleNotification`, `src/java/org/apache/cassandra/service/GCInspector.java:229`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`. That method catches nothing. A throw in it, from a fault in the hook or from a statement of the listener, goes to the code of the JVM that delivered the notification. The version 1 record left open whether the JVM then goes on delivering later collections to the listener, since that code is not in the line's tree.

A node started with MBean registration turned off has a listener that throws at line 248 of that file for every collection, before its loop and before the hook. On two real nodes started so, the Python test of the design record saw the JVM deliver the collections after the first to the listener, one stack trace on standard error for each, and no line of either node's log named an `AssertionError`: the run of `test_mbean_registration_off_on_real_nodes` in pull request #240 at `3751e5b699`.

## Considered options

1. The hook stays one line that catches nothing. A test on real nodes checks that the listener gets the collections after one for which it threw, under a requirement of its own.
2. The hook catches its own throw. That adds a block to the file of Apache Cassandra around the hook line, drops the duration of that collection from the interval, and hides the fault from every reader.

## Decision outcome

Chosen option 1: the hook catches nothing, and the design record requires that the listener gets each collection after one for which it threw, which the Python test on real nodes checks. It keeps the files of Apache Cassandra at the one line [DEC-PAUSE-0001](DEC-PAUSE-0001-the-table-keeps-its-own-interval-fed-by-the-stock-garbage-collection-listener.md) chose ([PRINCIPLE-010](../../../process/principles.md#principle-010)), adds no handling that could itself fail ([PRINCIPLE-054](../../../process/principles.md#principle-054)), and a throw stays visible where the JVM shows it.

### Consequences

- Good: no more code in the listener, and the listener's own work for a collection is done before the hook runs.
- Good: a fault in the hook loses only the durations for which it throws. Later collections still reach the listener and `nodetool gcstats`.
- Bad: that later collections still reach the listener rests on what the JVM does, which only a test on real nodes shows. A JVM that stopped doing so fails that test.

## More information

- The [design record](../design-record.md), sections 1 and 8, problem 2, the requirement REQ-PAUSE-047 and its test.

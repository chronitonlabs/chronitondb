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

# DEC-DIRSP-0007. The node keeps no count of the refused reads of the data directories table

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-16 |
| Deciders | The maintainers |
| References | Issue #219, the [design record](../design-record.md), [DEC-DIRSP-0002](DEC-DIRSP-0002-the-data-directories-table-has-no-switch.md), [DEC-DIRSP-0004](DEC-DIRSP-0004-one-read-of-the-data-directories-table-builds-its-rows-at-a-time.md), [DEC-DIRSP-0006](DEC-DIRSP-0006-a-refused-read-of-the-data-directories-table-gets-the-overloaded-error.md), [PRINCIPLE-033](../../../process/principles.md#principle-033), [PRINCIPLE-036](../../../process/principles.md#principle-036), [PRINCIPLE-039](../../../process/principles.md#principle-039), [PRINCIPLE-046](../../../process/principles.md#principle-046), [PRINCIPLE-051](../../../process/principles.md#principle-051), [PRINCIPLE-054](../../../process/principles.md#principle-054), [PRINCIPLE-057](../../../process/principles.md#principle-057), [PRINCIPLE-082](../../../process/principles.md#principle-082) |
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

One read of the table `system_views.data_directories` builds its rows at a time on a node, and a read that starts meanwhile is refused at once ([DEC-DIRSP-0004](DEC-DIRSP-0004-one-read-of-the-data-directories-table-builds-its-rows-at-a-time.md)). That is a limit that rejects work. Five rules of the project ask that such a limit is counted:

1. [PRINCIPLE-033](../../../process/principles.md#principle-033): every limit reports its limit, the amount used and the number of times it tripped.
2. [PRINCIPLE-039](../../../process/principles.md#principle-039): a limit that rejects work reaches the client and is counted.
3. [PRINCIPLE-051](../../../process/principles.md#principle-051): each bound of a feature is visible in a metric.
4. [PRINCIPLE-036](../../../process/principles.md#principle-036): an event that happens for each request is counted and not logged one by one. The principle names the refusals of a query limit as such an event.
5. [PRINCIPLE-046](../../../process/principles.md#principle-046): a limit the project adds binds every client and is counted.

Point 2 of [DEC-DIRSP-0002](DEC-DIRSP-0002-the-data-directories-table-has-no-switch.md) says that the feature adds no JMX MBean. Whether the node counts the reads it refuses is a choice that an operator sees ([PRINCIPLE-057](../../../process/principles.md#principle-057)).

The facts were read in ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. The two files of Apache Cassandra are the same in the base of the line, Apache Cassandra cassandra-5.0 at `76550e931481`. They were not read in Apache Cassandra now, which is cassandra-5.0 at `8580124b50ac`, cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703`.

1. A metric of Apache Cassandra is a JMX MBean. The registry registers one for each counter it creates: `CassandraMetricsRegistry.counter`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:55`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, at line 58.
2. The code of the project registers no metric and no MBean. The directory `src/java/org/chronitondb`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, holds the two table classes `JvmMemoryPoolsTable` and `JvmGarbageCollectorsTable`, and neither names the metrics registry or registers a bean. The Apache base cannot hold that directory, since it is code of the project.
3. Apache Cassandra counts the requests that the native transport sheds in a meter: `ClientMetrics.markRequestDiscarded`, `src/java/org/apache/cassandra/metrics/ClientMetrics.java:93`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, which `CQLMessageHandler.discardAndThrow`, `src/java/org/apache/cassandra/transport/CQLMessageHandler.java:274`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, calls at line 278 before it answers with the overloaded error.
4. The client of a refused read gets the overloaded error, whose message says that an earlier read of the table still runs ([DEC-DIRSP-0006](DEC-DIRSP-0006-a-refused-read-of-the-data-directories-table-gets-the-overloaded-error.md)).

## Considered options

1. No count. The node keeps no count of the reads of the table that it refuses. The error that the refused client gets is the one signal of the limit.
2. A counter metric. The node counts the refused reads in a metric of the project's own type, which JMX shows.

## Decision outcome

Chosen option: "No count", as an exception to [PRINCIPLE-033](../../../process/principles.md#principle-033), to [PRINCIPLE-039](../../../process/principles.md#principle-039), to the point of [PRINCIPLE-051](../../../process/principles.md#principle-051) on a metric, and to the points of [PRINCIPLE-036](../../../process/principles.md#principle-036) and [PRINCIPLE-046](../../../process/principles.md#principle-046) on a count, because the limit already reaches the one who can act on it, the client that was refused, and a count would be the first metric of the project. Its name and its type would be kept for the line once shipped ([PRINCIPLE-082](../../../process/principles.md#principle-082)), and it would register a JMX MBean, which [DEC-DIRSP-0002](DEC-DIRSP-0002-the-data-directories-table-has-no-switch.md) keeps out of the feature. The design without the count is the simplest that is sufficient ([PRINCIPLE-054](../../../process/principles.md#principle-054)).

The five principles apply to the limit as they are written. This record does not read them as leaving the table out. It departs from them for this table.

1. The node keeps no count of the reads of the table that it refuses: no metric, no column of a table and no log line holds their number.
2. The limit reaches the client, as the error of each refused read.
3. The limit is one read, the reference page states it, and no metric shows it.
4. The feature still adds no JMX MBean, as point 2 of [DEC-DIRSP-0002](DEC-DIRSP-0002-the-data-directories-table-has-no-switch.md) says.
5. The exception is for this table only. It changes no principle.
6. The design record of the item that adds the table names PRINCIPLE-033, PRINCIPLE-039 and PRINCIPLE-051 in the `Exceptions` row of its document control table and states the exception with its reason. Points 7 and 8 say the same of PRINCIPLE-036 and PRINCIPLE-046. The maintainers decide the five by merging that record.
7. No count departs from the point of PRINCIPLE-036 on a count too, since a refused read is an event of the kind that principle names. Its point on the log is met: the node logs no refused read ([DEC-DIRSP-0006](DEC-DIRSP-0006-a-refused-read-of-the-data-directories-table-gets-the-overloaded-error.md)). The design record names PRINCIPLE-036 in the same row and states that exception with the others, for the maintainers to decide by merging that record.
8. No count departs from the point of PRINCIPLE-046 on a count as well. The design record names that principle in the same row and states the exception, with the other points in which the fixed limit of one read differs from the form of a guardrail.

### Consequences

- Good: the feature adds no metric, no MBean and no name that the line has to keep.
- Good: the table still holds one flag and nothing else between reads.
- Bad: nothing on a node shows how many reads of the table it refused, or that it refused any. An operator learns of refusals from the clients that were refused.
- Bad: it differs from the native transport of Apache Cassandra, which counts the requests it sheds.
- Bad: a node on which every read of the table is refused, because one read waits on a file system that does not answer, shows that in a thread dump and to the clients, and in no metric.
- Bad: the principles stay as written, so a later limit of the project needs a count or an exception of its own.

## More information

- The [design record](../design-record.md): section 2 for the exception, section 8 for the signals of the limit, and problem 11 of its section on where problems could occur.
- Where an operator has turned the audit log of Apache Cassandra on, it records a refused read as it records every statement that fails: `AuditLogManager.queryFailure`, `src/java/org/apache/cassandra/audit/AuditLogManager.java:254`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. That is a record of each statement and no count.
- Whether Apache Kafka, the closest comparable system, counts requests for its log directories that it refuses was not read.

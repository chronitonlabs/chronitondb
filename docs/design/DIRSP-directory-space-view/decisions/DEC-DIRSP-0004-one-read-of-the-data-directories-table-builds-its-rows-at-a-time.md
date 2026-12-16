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

# DEC-DIRSP-0004. One read of the data directories table builds its rows at a time

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-16 |
| Deciders | The maintainers |
| References | Issue #219, the [design record](../design-record.md), [DEC-DIRSP-0001](DEC-DIRSP-0001-the-data-directories-table-lists-the-data-directories-with-the-space-the-node-can-write.md), [DEC-DIRSP-0002](DEC-DIRSP-0002-the-data-directories-table-has-no-switch.md), [PRINCIPLE-051](../../../process/principles.md#principle-051), [PRINCIPLE-054](../../../process/principles.md#principle-054), [PRINCIPLE-055](../../../process/principles.md#principle-055), [PRINCIPLE-056](../../../process/principles.md#principle-056), [PRINCIPLE-057](../../../process/principles.md#principle-057) |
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

A read of the table `system_views.data_directories` asks the operating system for the sizes of the file system of each data directory ([DEC-DIRSP-0001](DEC-DIRSP-0001-the-data-directories-table-lists-the-data-directories-with-the-space-the-node-can-write.md)). Such a call waits for as long as the file system takes to answer. A file system that hangs, such as a network file system whose server is gone, makes the call wait without end. What a read of the table does while an earlier read still waits is a choice that an operator sees ([PRINCIPLE-057](../../../process/principles.md#principle-057)).

The facts were read in ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, in files that the line does not change against its base, Apache Cassandra cassandra-5.0 at `76550e931481`.

1. A read of a virtual table runs on the thread of its request: `PartitionRangeReadCommand.VirtualTablePartitionRangeReadCommand.execute`, `src/java/org/apache/cassandra/db/PartitionRangeReadCommand.java:547`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
2. One pool runs the requests of every client of the native protocol: `Dispatcher.requestExecutor`, `src/java/org/apache/cassandra/transport/Dispatcher.java:58`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. It has 128 threads by default: `Config.native_transport_max_threads`, `src/java/org/apache/cassandra/config/Config.java:283`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
3. On a node whose authorizer requires no authorization, which is the default, every client may read the table: `ClientState.ensurePermission`, `src/java/org/apache/cassandra/service/ClientState.java:475`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, returns at line 478 before any check.
4. The disk usage guardrail of Apache Cassandra asks the same file stores from one scheduled task, and only while that guardrail is enabled: `DiskUsageMonitor.start`, `src/java/org/apache/cassandra/service/disk/usage/DiskUsageMonitor.java:79`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, schedules the task at line 82, and the task asks at line 93 only where the test of line 91 finds the guardrail enabled. The guardrail is enabled once an operator sets one of its two thresholds above 0, `Threshold.enabled`, `src/java/org/apache/cassandra/db/guardrails/Threshold.java:80`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, at line 85, and both are -1 by default: `Config.data_disk_usage_percentage_warn_threshold`, `src/java/org/apache/cassandra/config/Config.java:931`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, and the fail threshold at line 932. So on a node with that guardrail on, a file system that hangs holds one thread there, and on a node with the defaults nothing of Apache Cassandra asks these file stores on a schedule.

So with no limit, each read of the table that waits on a file system holds one more of the request threads that every client shares. A tool that reads the table every 10 seconds holds all 128 after about 21 minutes, and the node then serves no request of any client.

A time limit for a read was not an option. The JVM cannot end a call to the operating system that waits, so a time limit ends the wait of the client and leaves the thread held, unless the table runs its reads on threads of its own.

## Considered options

1. One read at a time. One read of the table builds its rows at a time on a node. A read that starts while an earlier read still builds its rows fails at once, with an error that says so.
2. No limit. Every read asks the file systems, however many reads already wait.

Under each option the table has no switch and no setting, as [DEC-DIRSP-0002](DEC-DIRSP-0002-the-data-directories-table-has-no-switch.md) decided.

## Decision outcome

Chosen option: "One read at a time", because it keeps one file system that does not answer from taking the request threads of every client ([PRINCIPLE-051](../../../process/principles.md#principle-051)), and it does so with one flag in memory. A needed safeguard is met by the simplest control that is adequate, and never by none ([PRINCIPLE-056](../../../process/principles.md#principle-056)). The flag is an addition that the risk of option 2 needs ([PRINCIPLE-055](../../../process/principles.md#principle-055)).

1. One read of the table builds its rows at a time on a node.
2. A read that starts while an earlier read still builds its rows fails at once, with an error that says that an earlier read of the table still runs. The node asks no data directory and no file system for it.
3. A read that waits on a file system that does not answer holds one request thread, and the node refuses every other read of the table until that read ends.
4. Once a read has ended, with rows or with an error, the next read builds its rows.
5. The table gets one flag in memory for this. It gets no thread, no timer and no lock that a read waits on.
6. The limit is one read and has no setting.
7. This record does not decide of which kind the error of point 2 is, nor whether the node counts the reads it refuses. Each is decided by a record of its own.

### Consequences

- Good: a file system that does not answer holds one request thread of the node, whatever number of clients read the table.
- Good: a refused read costs the node one step in memory and no call to the operating system.
- Good: the table still has no thread and no setting of its own.
- Bad: of two reads that a node gets at the same moment, one is refused. Two tools that read one node at once see that, and so does a tool whose reads meet those of a client that reads the table without a pause.
- Bad: while a read waits on a file system that never answers, the node refuses every read of the table, until it starts again.
- Bad: no operator can raise the limit.

## More information

- The [design record](../design-record.md): section 1 for how the flag works and for REQ-DIRSP-039 to REQ-DIRSP-043, section 7 for the level of isolation, and problems 4 and 11 of its section on where problems could occur.
- The two points that point 7 leaves open are decided by [DEC-DIRSP-0006](DEC-DIRSP-0006-a-refused-read-of-the-data-directories-table-gets-the-overloaded-error.md), on the kind of the error, and [DEC-DIRSP-0007](DEC-DIRSP-0007-the-node-keeps-no-count-of-the-refused-reads-of-the-data-directories-table.md), on the count.
- Whether Apache Kafka, the closest comparable system, limits how many requests for its log directories run at once was not read.

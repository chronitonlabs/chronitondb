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

# DEC-DIRSP-0006. A refused read of the data directories table gets the overloaded error

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-16 |
| Deciders | The maintainers |
| References | Issue #219, the [design record](../design-record.md), [DEC-DIRSP-0004](DEC-DIRSP-0004-one-read-of-the-data-directories-table-builds-its-rows-at-a-time.md), [PRINCIPLE-025](../../../process/principles.md#principle-025), [PRINCIPLE-036](../../../process/principles.md#principle-036), [PRINCIPLE-057](../../../process/principles.md#principle-057), [PRINCIPLE-059](../../../process/principles.md#principle-059) |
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

One read of the table `system_views.data_directories` builds its rows at a time on a node, and a read that starts meanwhile is refused at once ([DEC-DIRSP-0004](DEC-DIRSP-0004-one-read-of-the-data-directories-table-builds-its-rows-at-a-time.md)). That record left open of which kind the error of the refused read is. The kind sets the error code that the client gets and whether the node writes the refusal to its log, so it is a choice that a user and an operator see ([PRINCIPLE-057](../../../process/principles.md#principle-057)).

A refusal is no fault of the node. Two reads that a healthy node gets at the same moment cause one, and on a node whose authorizer requires no authorization, which is the default, every client may read the table.

The facts were read in ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, in files that the line does not change against its base, Apache Cassandra cassandra-5.0 at `76550e931481`. They were not read in Apache Cassandra now, which is cassandra-5.0 at `8580124b50ac`, cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703`.

1. The node logs an exception that escapes a statement and is no request error at ERROR, with its stack trace, and answers with a server error: `ErrorMessage.fromException`, `src/java/org/apache/cassandra/transport/messages/ErrorMessage.java:437`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, logs at line 473 and answers at line 475. For a statement that a client sends as text it logs that exception once more: `QueryMessage.execute`, `src/java/org/apache/cassandra/transport/messages/QueryMessage.java:102`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, at line 130.
2. Neither of the two logs a request error. `QueryMessage.execute` tests at line 129 that the exception is neither a `RequestValidationException` nor a `RequestExecutionException` before it logs, and `ErrorMessage.fromException` returns the answer for a `TransportException` at lines 467 and 468, before the log of line 473.
3. The overloaded error is such a request error: `OverloadedException`, `src/java/org/apache/cassandra/exceptions/OverloadedException.java:20`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, extends `RequestExecutionException`. The client gets it with the error code `OVERLOADED`, `ExceptionCode.OVERLOADED`, `src/java/org/apache/cassandra/exceptions/ExceptionCode.java:41`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, and with its message as it was written.
4. Apache Cassandra answers with that error where it sheds a request. It does so for a request over the rate limit of the native transport, over its limit of bytes in flight or too long in its queue: `CQLMessageHandler.buildOverloadedException`, `src/java/org/apache/cassandra/transport/CQLMessageHandler.java:298`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, at lines 303, 307 and 311. It does so for a request that waited longer than its timeout before it could start: `Dispatcher.processRequest`, `src/java/org/apache/cassandra/transport/Dispatcher.java:355`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, at line 367. It does so for a write where too many hints are in flight: `StorageProxy.checkHintOverload`, `src/java/org/apache/cassandra/service/StorageProxy.java:1585`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, at line 1595.

[PRINCIPLE-036](../../../process/principles.md#principle-036) lets a node log an unexpected server error for each failing request, and says of an expected failure that the design makes it an exception type that Apache Cassandra returns to the client without logging.

## Considered options

1. The overloaded error. The refused read throws the overloaded error of Apache Cassandra, which the node returns to the client and does not log.
2. A server error. The refused read throws a plain error, which the client gets as a server error and which the node logs at ERROR with its stack trace.

Under each option the message of the error says that an earlier read of the table still runs.

## Decision outcome

Chosen option: "The overloaded error", because a refusal is an expected outcome of two reads at once and no defect, and [PRINCIPLE-036](../../../process/principles.md#principle-036) keeps an expected failure out of the log. Under option 2 a client could write ERROR entries to the log of a node at the rate at which it sends reads of the table. The choice also matches what Apache Cassandra answers where it sheds a request ([PRINCIPLE-059](../../../process/principles.md#principle-059)). That match is evidence for the choice, and the reason is the log.

1. A read of the table that the node refuses because an earlier read still builds its rows fails with the overloaded error of Apache Cassandra.
2. The node writes no log entry at WARN or at ERROR for a refused read.
3. The message of the error says why the read is refused. It names no control, because the table has none ([PRINCIPLE-025](../../../process/principles.md#principle-025)).
4. A read that fails because a file system cannot be read is another case and keeps its server error, which the node logs: [DEC-DIRSP-0001](DEC-DIRSP-0001-the-data-directories-table-lists-the-data-directories-with-the-space-the-node-can-write.md).
5. This record does not decide whether the node counts the reads it refuses: [DEC-DIRSP-0007](DEC-DIRSP-0007-the-node-keeps-no-count-of-the-refused-reads-of-the-data-directories-table.md) does.

### Consequences

- Good: no client can add to the log of a node by making it refuse reads of the table. A read that fails because a file system cannot be read is still logged at ERROR, as point 4 says.
- Good: a client can tell a refusal from a fault of the node by the error code.
- Good: the error is one that Apache Cassandra already sends, so the change adds no error code and no error type.
- Bad: the error code says overloaded for a node that may be under no load. The message says what happened.
- Bad: the log of a node shows nothing of a refused read, so an operator learns of refusals from the clients that were refused.
- Bad: a driver can answer the overloaded error by sending the statement to another node, and the client then gets the rows of that node, which no row names. The Python driver that the line ships does so by default. It does the same for a server error, so option 2 would not differ in this. Section 8 of the design record says what was read of two drivers, and the reference page says how a client keeps to one node.

## More information

- The [design record](../design-record.md): section 1 for REQ-DIRSP-044 and REQ-DIRSP-045, section 8 for what the node does with the error, and problem 6 of its section on where problems could occur.
- Whether Apache Kafka, the closest comparable system, refuses a request for its log directories while another runs, and with which error, was not read.

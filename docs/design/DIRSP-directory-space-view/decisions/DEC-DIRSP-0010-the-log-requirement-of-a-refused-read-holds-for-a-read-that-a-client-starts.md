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

# DEC-DIRSP-0010. The log requirement of a refused read holds for a read that a client starts

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-18 |
| Deciders | The maintainers |
| References | Issue #219, the [design record](../design-record.md), pull request #226, [DEC-DIRSP-0006](DEC-DIRSP-0006-a-refused-read-of-the-data-directories-table-gets-the-overloaded-error.md), [DEC-DIRSP-0007](DEC-DIRSP-0007-the-node-keeps-no-count-of-the-refused-reads-of-the-data-directories-table.md), [DEC-DIRSP-0009](DEC-DIRSP-0009-the-design-record-lists-one-more-test-file.md), [PRINCIPLE-009](../../../process/principles.md#principle-009), [PRINCIPLE-036](../../../process/principles.md#principle-036), [PRINCIPLE-054](../../../process/principles.md#principle-054), [PRINCIPLE-063](../../../process/principles.md#principle-063) |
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

[DEC-DIRSP-0006](DEC-DIRSP-0006-a-refused-read-of-the-data-directories-table-gets-the-overloaded-error.md) gives a refused read of the table `system_views.data_directories` the overloaded error of Apache Cassandra. Its point 2 says that the node writes no log entry at WARN or at ERROR for a refused read. Version 1 of the [design record](../design-record.md) carries that point as REQ-DIRSP-045, for every read of the table that the node refuses.

The requirement holds for a read that a statement of a client starts. The two places where Apache Cassandra handles the error of a statement return the overloaded error to the client and do not log it, which facts 1 to 3 of DEC-DIRSP-0006 give.

It does not hold for a read of the table that another node sends as a read message. The facts were read in ChronitonDB chronitondb-sandbox at `a548e76f4a5c`, in files that the line does not change against its base, Apache Cassandra cassandra-5.0 at `76550e931481`. They were not read in Apache Cassandra now, because the question is what a node of this line logs.

1. A node runs a read of a virtual table that arrives as a read message, and no catch of the handler takes the overloaded error. `ReadCommandVerbHandler.doVerb`, `src/java/org/apache/cassandra/db/ReadCommandVerbHandler.java:50`, ChronitonDB chronitondb-sandbox at `a548e76f4a5c`, runs the read of the message at line 93 and catches only a `RejectException`, at line 97. The overloaded error is none: `OverloadedException`, `src/java/org/apache/cassandra/exceptions/OverloadedException.java:20`, ChronitonDB chronitondb-sandbox at `a548e76f4a5c`, extends `RequestExecutionException`.
2. The error leaves the handler. `InboundSink.accept`, `src/java/org/apache/cassandra/net/InboundSink.java:94`, ChronitonDB chronitondb-sandbox at `a548e76f4a5c`, answers the node that sent the read with a failure at line 102 and throws the error again at line 109.
3. The node logs it at ERROR. The thread that ran the read gives the error to `ExecutionFailure.handle`, `src/java/org/apache/cassandra/concurrent/ExecutionFailure.java:48`, ChronitonDB chronitondb-sandbox at `a548e76f4a5c`, which calls the handler of the thread for an exception that nothing caught: `JVMStabilityInspector.uncaughtException`, `src/java/org/apache/cassandra/utils/JVMStabilityInspector.java:67`, ChronitonDB chronitondb-sandbox at `a548e76f4a5c`. That method adds one to the counter `StorageMetrics.uncaughtExceptions` at line 69 and logs the exception at ERROR at line 70, with its stack trace.
4. Nothing in the product sends a read of the table as a read message. A statement of a client reads a virtual table on the node that got the statement, which point 8 of section 4 of the design record gives. The method that sends the read of a statement to another node is `QueryProcessor.executeAsync`, `src/java/org/apache/cassandra/cql3/QueryProcessor.java:484`, ChronitonDB chronitondb-sandbox at `a548e76f4a5c`, at line 513, and no code under `src` calls it. Its callers on the line are tests.

So a node writes one entry at ERROR for a refused read that arrived by message, and REQ-DIRSP-045 as version 1 states it says more than the node does. Only a test sends such a read. [PRINCIPLE-063](../../../process/principles.md#principle-063) asks that every requirement has a test that proves it, and no test can prove this one for a read by message.

Point 3 of [DEC-DIRSP-0009](DEC-DIRSP-0009-the-design-record-lists-one-more-test-file.md) says that version 2 of the design record alters no requirement and adds no other file to its Planned file list. Each way to make the requirement and the node agree changes one of the two. So the question was whether the requirement is narrowed to what the node does, or the node is changed to meet the requirement as version 1 states it.

## Considered options

1. The requirement is narrowed. REQ-DIRSP-045 holds for a refused read that a statement of a client starts, and the design record says what a node logs for a refused read that arrived by message.
2. The requirement stays for every refused read. The change adds a catch for the overloaded error where Apache Cassandra handles a read message, so that a node logs no refused read that arrived by message.

Option 2 edits `ReadCommandVerbHandler.java`, a file of Apache Cassandra that every read between nodes passes. That is a second edit to a file of Apache Cassandra, one more file in the Planned file list of the design record, and a change to the code of pull request #226.

## Decision outcome

Chosen option: "The requirement is narrowed", because the need behind the requirement is what an operator finds in the log of a node for what a client can do, and no client can send a read of this table by message. The catch of option 2 is an addition, and the burden of proof is on each addition, never on the simpler design ([PRINCIPLE-054](../../../process/principles.md#principle-054)). Nothing carries that burden for the catch: it would keep an entry out of the log for a read that no client can send. Option 2 edits a file of Apache Cassandra for a read that only tests send, and such a file changes only where the work needs it ([PRINCIPLE-009](../../../process/principles.md#principle-009)).

1. REQ-DIRSP-045 holds for a refused read of the table that a statement of a client starts. The node writes no log entry at WARN or at ERROR for such a read.
2. Point 2 of DEC-DIRSP-0006 is read the same way: it holds for a refused read that a statement of a client starts. The other points of that record stand. Point 7 of [DEC-DIRSP-0007](DEC-DIRSP-0007-the-node-keeps-no-count-of-the-refused-reads-of-the-data-directories-table.md) says that the point of PRINCIPLE-036 on the log is met, because the node logs no refused read. That sentence is read the same way too: the point is met for a refused read that a statement of a client starts. The other points of that record stand.
3. A refused read of the table that another node sends as a read message is outside the requirement. The entry at ERROR that a node writes for it, and the counter of Apache Cassandra that goes up for it, stay as Apache Cassandra has them. The change adds no catch and edits no file of Apache Cassandra for such a read.
4. The design record says what a node logs and counts for a read of the table that arrived by message, and that this was read in the code and has no test.
5. Version 2 of the design record alters this one requirement. It adds no requirement, removes none and alters no other, and it adds no file to the Planned file list beyond the one of DEC-DIRSP-0009. This takes the place of the words of point 3 of DEC-DIRSP-0009 that the change of the record alters no requirement. The other points of that record stand.
6. The design record names, with its exception to [PRINCIPLE-036](../../../process/principles.md#principle-036), that the point of that principle on the log is not met for a refused read that arrived by message, which point 7 of DEC-DIRSP-0007 is read with. That exception is for this table only.

### Consequences

- Good: the requirement says what the node does, and what it says has a test on a unit test node and on a node of a cluster.
- Good: no file of Apache Cassandra is edited beyond the one that version 1 of the design record names, and the code of pull request #226 stays as it is.
- Good: a client still cannot add to the log of a node by making it refuse reads of the table, because a client can start no read of the table by message.
- Bad: a node logs a refused read of the table at ERROR where the read arrived by message. Code that sends such a read, added later to the project or brought in from Apache Cassandra, brings that entry about, and nothing of the change guards against it.
- Bad: what a node logs for a read of the table by message was read in the code and has no test.
- Bad: point 2 of DEC-DIRSP-0006, point 7 of DEC-DIRSP-0007 and point 3 of DEC-DIRSP-0009 are each read together with this record.

## More information

- The [design record](../design-record.md): REQ-DIRSP-045 in section 1, item 3 of the exceptions in section 2, section 8 for what a node does with the error of a statement, and test 10 of section 14 for what a node logs for a read by message.
- This record supersedes none of DEC-DIRSP-0006, DEC-DIRSP-0007 and DEC-DIRSP-0009. The option that each of them chose stands with its reason, and this record narrows one point of each.
- Option 2 was put out for the reasons of the outcome. Its catch was not designed, and what it does to the class of the work was not checked.
- What Apache Kafka, the closest comparable system, logs for a request between brokers that it refuses was not read.

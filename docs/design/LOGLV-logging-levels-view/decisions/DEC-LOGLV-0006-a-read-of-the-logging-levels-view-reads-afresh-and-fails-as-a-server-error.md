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

# DEC-LOGLV-0006. A read of the logging levels view reads afresh and fails as a server error

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-31 |
| Deciders | The maintainers |
| References | Issue #239, the [feature spec](../feature-spec.md), [DEC-LOGLV-0003](DEC-LOGLV-0003-the-configured-level-is-taken-when-the-node-applies-its-logging-configuration.md), [PRINCIPLE-030](../../../process/principles.md#principle-030), [PRINCIPLE-036](../../../process/principles.md#principle-036), [PRINCIPLE-054](../../../process/principles.md#principle-054) |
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

The view lists each logger with its level and a mark, and a read gives the whole list or fails ([PRINCIPLE-030](../../../process/principles.md#principle-030)). Three questions about a read were left open by that rule.

1. Apache Cassandra builds the rows of a virtual table again for each read it makes: `AbstractVirtualTable.select`, `src/java/org/apache/cassandra/db/virtual/AbstractVirtualTable.java:91`, ChronitonDB chronitondb-sandbox at `349c4b53235b`, and `AbstractQueryPager.fetchPage`, `src/java/org/apache/cassandra/service/pager/AbstractQueryPager.java:63`, ChronitonDB chronitondb-sandbox at `349c4b53235b`, which builds a new read for each page at line 70. So a statement fetched over several pages is answered from several reads, and a level can change between them.
2. A reload of the logging configuration starts from a reset of the logger context: `LogbackLoggingSupport.setLoggingLevel`, `src/java/org/apache/cassandra/utils/logging/LogbackLoggingSupport.java:96`, ChronitonDB chronitondb-sandbox at `349c4b53235b`, resets it at line 104 before it loads the configuration again. A read during that window sees levels already cleared while the copy of the configured levels is still the old one.
3. A failed read reaches the client as an error, and which kind decides whether the node logs it. `QueryMessage.execute`, `src/java/org/apache/cassandra/transport/messages/QueryMessage.java:102`, ChronitonDB chronitondb-sandbox at `349c4b53235b`, logs at line 130 at ERROR every exception that is not a request error, and `ErrorMessage.fromException`, `src/java/org/apache/cassandra/transport/messages/ErrorMessage.java:437`, ChronitonDB chronitondb-sandbox at `349c4b53235b`, logs it again at line 473 and returns a server error, so a statement that is not prepared logs two ERROR lines. For a prepared statement `ExecuteMessage.execute`, `src/java/org/apache/cassandra/transport/messages/ExecuteMessage.java:131`, ChronitonDB chronitondb-sandbox at `349c4b53235b`, logs nothing in its catch at line 205, so only the line of `ErrorMessage.fromException` is written. The server error carries the text of the exception, its class name and message: `ServerError.ServerError`, `src/java/org/apache/cassandra/transport/ServerError.java:28`, ChronitonDB chronitondb-sandbox at `349c4b53235b`, at line 30. A request error, such as an invalid request, is returned and not logged.

The base of the line, Apache Cassandra cassandra-5.0 at `76550e931481`, has the same lines, and so has Apache Cassandra cassandra-5.0 at `22adc0f21c31` for the files of item 3.

## Considered options

For a statement answered from several reads:

1. Each read lists the levels afresh, and the documentation says the rows of such a statement can belong to different moments.
2. One moment for each statement, which keeps the rows of the first read until the statement ends.

For a read during a reload:

3. The read fails at once with the view's error.
4. The read waits until the reload ends.

For the kind of error of a failed read:

5. An invalid request error, which the node does not log.
6. A server error, which the node logs at ERROR with its stack trace, twice for a statement that is not prepared and once for a prepared one.

## Decision outcome

Chosen options: "1", "3" and "6".

Option 1, because Apache Cassandra gives a virtual table no sign of which reads belong to one statement, so option 2 would need state kept between reads with no clear end, and each read is complete in itself ([PRINCIPLE-054](../../../process/principles.md#principle-054)). The decision is the same as that of the JVM memory pools view of the line ([DEC-JVMEM-0008](../../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0008-each-page-of-a-read-is-read-afresh.md)).

Option 3, because a read during the window would compare cleared levels with the old copy and show wrong marks, and so would a read that took the old copy before the window and still runs when it starts, and waiting would hold a request thread on the logging library, whose reload can be started by its file check or by `nodetool setlogginglevel` at any time. Where the apply finishes, the window is short and comes only with a reload, and a failed read can be sent again. A reload whose apply does not finish keeps every read failing until the node finishes applying a configuration and the view has replaced its copy, as section 2.2 of the feature spec says.

Option 6, because a read of the view that fails is a fault of the node or of its logging setup, not of the client's statement, and an operator finds it in the node's log with its cause. The maintainers accept that the node logs ERROR lines with a stack trace for each read that fails, two for a statement that is not prepared and one for a prepared one, also where a monitoring tool polls a node whose logging library is not logback, which [PRINCIPLE-036](../../../process/principles.md#principle-036) would otherwise keep out of the log as an expected failure. Option 6 is therefore an exception to the edge of PRINCIPLE-036, for this view only. It fires only for a read of the view that fails as expected: on a node whose logging library is not logback, and for a read that overlaps a reload. A read that fails because of a fault of the feature's own code during an apply, as FREQ-LOGLV-017 of the feature spec describes, is a defect of the node, an unexpected server error that the edge lets be logged at ERROR, and needs no exception. The exception is bounded by the rate at which clients read the view, at one or two lines for each such read. Each line holds Apache Cassandra's text, the exception's class, the view's message and the stack trace, and no logger name, level, statement text or user data. Section 2.8 of the feature spec states the exception.

1. Each read MUST list the loggers and their levels afresh, and the documentation MUST say that the rows of a statement answered from more than one read can belong to different moments.
2. A read that overlaps at any moment, from its start to its end, a reload MUST fail with the view's error, and MUST NOT wait for the reload to end. A reload is the window from the moment the node starts to apply a logging configuration to the moment the view has replaced its copy of the configured levels, as section 2.2 of the feature spec defines it.
3. A read that fails MUST fail with an exception that Apache Cassandra returns as a server error and logs at ERROR, with a message that says the view cannot list the node's logging levels.

### Consequences

- Good: the view keeps no state between reads, and no read ever shows a mark computed against a copy that the reload is about to replace.
- Good: a failed read shows in the node's log with its cause, where an operator looks first.
- Bad: two pages of one statement can disagree on a level that changed between them.
- Bad: a client that polls during a reload, or polls a node whose logging library is not logback, gets an error and writes one or two ERROR lines with a stack trace in the node's log at each poll.
- Bad: how the view class knows that a reload has started and ended rests on notices of the logging library, which the design record reads in its code (risk R1 of the feature spec).

## More information

- The [feature spec](../feature-spec.md), section 2.2, section 2.5 item 5, FREQ-LOGLV-012, FREQ-LOGLV-013 and FREQ-LOGLV-016.

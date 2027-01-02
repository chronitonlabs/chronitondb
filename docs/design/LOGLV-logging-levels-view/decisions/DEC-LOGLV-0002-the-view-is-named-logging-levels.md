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

# DEC-LOGLV-0002. The view is named logging_levels

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-31 |
| Deciders | The maintainers |
| References | Issue #239, the [feature spec](../feature-spec.md), [DEC-LOGLV-0001](DEC-LOGLV-0001-a-read-only-view-shows-the-logging-levels-of-a-node.md), [PRINCIPLE-054](../../../process/principles.md#principle-054), [PRINCIPLE-057](../../../process/principles.md#principle-057), [PRINCIPLE-079](../../../process/principles.md#principle-079), [PRINCIPLE-082](../../../process/principles.md#principle-082) |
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

[DEC-LOGLV-0001](DEC-LOGLV-0001-a-read-only-view-shows-the-logging-levels-of-a-node.md) adds one virtual table to `system_views` with a logger, its level and a mark. An operator writes the name of the table and of each column in every statement that reads it, and a name of the project's own that a release has shipped is not renamed or removed within a line ([PRINCIPLE-082](../../../process/principles.md#principle-082)). So the names, and the form of the mark, had to be settled before the table is built.

## Considered options

1. `system_views.logging_levels` with the columns `logger`, `level` and `differs_from_configuration`, a boolean.
2. The same table with a column `configured_level` that holds the level the configuration gives, in place of the boolean, so the operator compares the two columns.
3. The same table with both the boolean and `configured_level`.
4. `system_views.log_levels` with the columns of option 1.

## Decision outcome

Chosen option: "1", because a boolean is the mark itself: an operator sees it in each row and does not compare two texts, and a read can ask for the marked rows only with `WHERE differs_from_configuration = true`, which a virtual table accepts without `ALLOW FILTERING`: `VirtualTable.allowFilteringImplicitly`, `src/java/org/apache/cassandra/db/virtual/VirtualTable.java:86`, ChronitonDB chronitondb-sandbox at `349c4b53235b`, answers true by default, and the base of the line has the same line. Option 2 shows more and marks nothing. Option 3 adds a column no requirement needs, since the file holds what it gives the logger ([PRINCIPLE-054](../../../process/principles.md#principle-054)). A later decision can add it as a new column, which renames nothing. Option 4 departs from the words Apache Cassandra uses for the same thing, `nodetool getlogginglevels` and `nodetool setlogginglevel`, which is evidence for option 1 and not its reason. The reason is that the operator who knows the commands finds the table by the same words.

1. The table MUST be named `logging_levels` and MUST stand in the keyspace `system_views`.
2. Its columns MUST be named `logger`, a text that is the partition key, `level`, a text, and `differs_from_configuration`, a boolean.
3. The view MUST NOT carry the configured level as a column.

The columns `logger` and `level` carry the names that `system_views.system_logs` gives the same two values: `LogMessagesTable.LOGGER_COLUMN_NAME`, `src/java/org/apache/cassandra/db/virtual/LogMessagesTable.java:65`, ChronitonDB chronitondb-sandbox at `349c4b53235b`, and `LogMessagesTable.LEVEL_COLUMN_NAME`, `src/java/org/apache/cassandra/db/virtual/LogMessagesTable.java:67`, ChronitonDB chronitondb-sandbox at `349c4b53235b`. The base of the line, Apache Cassandra cassandra-5.0 at `76550e931481`, has the same lines. The name of the mark says what it compares with, as [PRINCIPLE-079](../../../process/principles.md#principle-079) asks of a name.

### Consequences

- Good: the names read like the commands and the log messages table an operator already knows.
- Good: a marked row stands out without the documentation.
- Bad: the name of the mark is long to type.
- Bad: an operator who wants to set a level back reads the configured level in the file, not in the view.
- Bad: the names are kept for the whole line once a release ships them.

## More information

- The [feature spec](../feature-spec.md), section 2.2 for the table and its columns, and section 1 for the non-goal on the configured level.

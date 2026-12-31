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

# DEC-LOGLV-0001. A read only view shows the logging levels of a node

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-31 |
| Deciders | The maintainers |
| References | Issue #239, the [feature spec](../feature-spec.md), [PRINCIPLE-030](../../../process/principles.md#principle-030), [PRINCIPLE-039](../../../process/principles.md#principle-039), [PRINCIPLE-054](../../../process/principles.md#principle-054) |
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

An operator can change the level of a logger on a running node and forget it, and the node then keeps logging at that level. The only list of a node's levels today is `nodetool getlogginglevels`, which needs JMX and does not say which levels differ from the node's logging configuration. Issue #239 asked whether a CQL view of the levels is worth building, and if so in which shape: what an operator can do with it, which loggers it shows, and on which node a read shows them.

## Considered options

1. Do not build it. Operators keep nodetool and JMX.
2. Build a view an operator only reads, that shows the loggers `nodetool getlogginglevels` lists, with no mark.
3. Build a view an operator only reads, that also shows a logger cleared at runtime and marks each level that differs from the logging configuration.
4. Build a view through which an operator also changes a level.
5. Build a view that shows on any node the levels of every node.
6. Research the configured levels first, in a separate research report.

## Decision outcome

Chosen option: "3", because a forgotten level is a level that differs from the configuration, and the mark makes it stand out in one read, which is the problem the issue states. Option 2 lists the same levels but leaves the operator to compare each with the file. Option 4 adds a way to change a node through CQL, and a role allowed to write could raise a busy node to its most verbose level, while nodetool and JMX already change levels. Option 5 needs reads between nodes and has to show a node that is down, where every table of `system_views` shows its own node. Option 6 would settle nothing the facts read for the feature spec do not already settle.

1. The project MUST add one read only virtual table that lists, on the node that answers, each logger with a level of its own there and each logger that the node's logging configuration gives a level.
2. The table MUST mark each level that differs from the level the logging configuration gives the logger, a logger cleared at runtime included.
3. A read on one node MUST show nothing of another node.
4. The table MUST NOT change a level, and logging, nodetool and JMX MUST stay as they are.
5. A read MUST return every such logger or fail, never a short list ([PRINCIPLE-030](../../../process/principles.md#principle-030)).

### Consequences

- Good: an operator without JMX access finds a forgotten level in one CQL read on the node.
- Good: the state an operator would otherwise look for in the logs is exposed where it can be queried ([PRINCIPLE-039](../../../process/principles.md#principle-039)).
- Bad: one more table to maintain, with names that are kept for the line once a release ships them.
- Bad: the node keeps a copy of its configured levels, since nothing in Apache Cassandra keeps them.
- Bad: an operator reads each node with its own statement.

## More information

- The [feature spec](../feature-spec.md), sections 1 and 2.2.

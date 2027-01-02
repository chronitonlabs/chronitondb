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

# DEC-LOGLV-0004. The logging levels view has no switch and is not held back

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-31 |
| Deciders | The maintainers |
| References | Issue #239, the [feature spec](../feature-spec.md), [DEC-LOGLV-0001](DEC-LOGLV-0001-a-read-only-view-shows-the-logging-levels-of-a-node.md), [DEC-JVMEM-0001](../../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0001-jvm-memory-pools-view-has-no-switch.md), [DEC-STCHK-0002](../../STCHK-startup-checks-view/decisions/DEC-STCHK-0002-the-startup-checks-table-has-no-switch.md), [PRINCIPLE-003](../../../process/principles.md#principle-003), [PRINCIPLE-016](../../../process/principles.md#principle-016), [PRINCIPLE-018](../../../process/principles.md#principle-018), [PRINCIPLE-059](../../../process/principles.md#principle-059), [PRINCIPLE-089](../../../process/principles.md#principle-089) |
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

[DEC-LOGLV-0001](DEC-LOGLV-0001-a-read-only-view-shows-the-logging-levels-of-a-node.md) adds one read only virtual table to `system_views`, a keyspace that Apache Cassandra defines in code. [PRINCIPLE-003](../../../process/principles.md#principle-003) and the edge of [PRINCIPLE-089](../../../process/principles.md#principle-089) say that only a feature held back until every node has it adds a definition to such a keyspace. Read by the letter, the table would ship off behind a switch. [PRINCIPLE-016](../../../process/principles.md#principle-016) holds a feature back when it sends, gossips, streams or commits something a node without it cannot read, and gives any other purely additive feature a switch only when something needs it turned off. The table does none of the four. The tables of the line that came before it each took an exception for itself only, such as [DEC-JVMEM-0001](../../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0001-jvm-memory-pools-view-has-no-switch.md) and [DEC-STCHK-0002](../../STCHK-startup-checks-view/decisions/DEC-STCHK-0002-the-startup-checks-table-has-no-switch.md), and each says that another table is decided by its own record. This table differs from them in one way: it keeps a copy of the configured levels, which the logging library hands it each time the node applies its logging configuration. So the question had to be answered for this table.

## Considered options

1. No switch. The table is present on every node that runs a release with the feature, from startup.
2. Held back. The table ships off behind a node setting, a read while it is off is refused with an error that names the setting, and an operator turns it on after every node is upgraded.

## Decision outcome

Chosen option: "No switch", as an exception to [PRINCIPLE-003](../../../process/principles.md#principle-003) and to the edge of [PRINCIPLE-089](../../../process/principles.md#principle-089), because nodes share nothing of the table. A hold back protects a node from state it cannot read, and the table gives no node such state. The table starts no thread and no task, and its one copy holds an entry for each logger the logging configuration gives a level, and one for the root logger, which only a configuration applied again replaces. So nothing needs it turned off. The choice matches what was decided for the tables before it ([PRINCIPLE-059](../../../process/principles.md#principle-059)).

1. The table is present on every node that runs a release with the feature, from startup.
2. The feature adds no setting, no system property, no command, no JMX MBean and no other switch for the table.
3. The copy of the configured levels is no background work, no cache the feature fills for itself and no pool, so the edge of [PRINCIPLE-018](../../../process/principles.md#principle-018) does not turn the table off on a line whose first release is out.
4. The exception is for this table only. It changes no principle.
5. The design record of the item that adds the table names PRINCIPLE-003 and PRINCIPLE-089 in the `Exceptions` row of its document control table and states the exception with its reason. The maintainers decide it by merging that record.

### Consequences

- Good: an operator has nothing to set, and the feature has no off state to build, test or document.
- Good: the table answers on each node from the moment that node runs the release, during a rolling upgrade too.
- Bad: while some nodes do not have the table yet, a read sent to such a node is refused as a read of a table that does not exist.
- Bad: an operator cannot remove the table or its copy from a node. Who may read it is set by grants alone.
- Bad: a grant on the table by name is a row of the auth tables, and the steps for moving back name its removal.

## More information

- The [feature spec](../feature-spec.md), section 2.8 for the class and the exception, and section 7 for compatibility.

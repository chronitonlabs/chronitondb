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

# Delta: nodetool command dynamicsnitchscores

| Field | Value |
|---|---|
| Title | nodetool command dynamicsnitchscores |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Current |
| Version | 1 |
| Author | developer: chronitondb-agent |
| Approver | The maintainer who merges the pull request |
| References | The Origin, Bug, Bug-ChronitonDB and Pull requests fields below. |

Revision history, one row for each version:

| Version | Date | Change | Decision record |
|---|---|---|---|
| 1 | 2026-12-17 | First version | [DEC-SNTCH-0001](../design/SNTCH-dynamic-snitch-scores/decisions/DEC-SNTCH-0001-nodetool-gains-the-command-dynamicsnitchscores.md) |

Full history in git: [commits of this file](https://github.com/chronitonlabs/chronitondb/commits/chronitondb-sandbox/docs/delta/dynamic-snitch-scores-command.md)

Location: `docs/delta/`. Process: [the delta register](README.md).

## Contents

- [Header](#header)
- [What](#what)
- [Why](#why)
- [Area](#area)
- [Lines](#lines)

## Header

The fields follow Debian's [DEP-3 patch header convention](https://dep-team.pages.debian.net/deps/dep3/), adapted to a change ChronitonDB carries on top of Apache Cassandra. Author is in the table above. Added, Pull requests, Status, Area and Lines are the register's own. DEP-3 has no such fields. Dates are written YYYY-MM-DD, as DEP-3 writes them.

| Field | Value |
|---|---|
| Description | `NodeTool` adds the command `dynamicsnitchscores` of ChronitonDB to its list of commands, and `DescribeCluster` gives its check of the dynamic snitch a method of its own that the command calls too. |
| Origin | ChronitonDB. |
| Bug | none |
| Bug-ChronitonDB | [#221](https://github.com/chronitonlabs/chronitondb/issues/221) |
| Forwarded | Not needed. It is a feature of ChronitonDB, and features are offered to Apache Cassandra only when the maintainers decide. |
| Added | 2026-12-17 |
| Last-Update | 2026-12-17 |
| Pull requests | `chronitondb-sandbox`: the pull request that closes [#221](https://github.com/chronitonlabs/chronitondb/issues/221), not merged yet. |

## What

Two files of Apache Cassandra are edited.

1. `src/java/org/apache/cassandra/tools/NodeTool.java`. The method `NodeTool.execute` builds the fixed list of commands that nodetool knows. ChronitonDB adds one line to that list, `DynamicSnitchScores.class,`, after the line of `DropCIDRGroup.class`, and one import of `org.chronitondb.nodetool.DynamicSnitchScores`. Every command of Apache Cassandra stays in the list as it was.
2. `src/java/org/apache/cassandra/tools/nodetool/DescribeCluster.java`. ChronitonDB adds the method `public static boolean isDynamicSnitch(String snitchName)`, which holds the comparison of the snitch name with the class name of the dynamic snitch that `DescribeCluster.execute` made in its own condition, and that condition becomes a call of the method. `nodetool describecluster` prints what it printed before.

What an operator sees: `nodetool help` lists one more command, `dynamicsnitchscores`, with its description, and a documentation build from the line generates one more page from that list. Every other command prints what it printed before. The command prints the score that the dynamic snitch of a node holds for each node it has read from. Its reference page is [dynamicsnitchscores.md](../reference/nodetool/dynamicsnitchscores.md).

## Why

nodetool knows a command only when its class is in that list, so the command of ChronitonDB needs this hook. The command itself lives in the package `org.chronitondb.nodetool`. It asks whether the dynamic snitch of a node is enabled by the same check as `nodetool describecluster`, so the check stands in one place and both commands always agree. The rule for such a hook and such a refactor is [PRINCIPLE-010](../process/principles.md#principle-010). The one more entry of `nodetool help` is a difference in what an operator sees, recorded here as [PRINCIPLE-002](../process/principles.md#principle-002) asks.

## Area

Tools: `src/java/org/apache/cassandra/tools/NodeTool.java` and `src/java/org/apache/cassandra/tools/nodetool/DescribeCluster.java`. The list of commands of `nodetool help` holds one more command.

## Lines

`chronitondb-sandbox`.

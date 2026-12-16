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

# Design: #219 Let operators see each data directory's free space from CQL

| Field | Value |
|---|---|
| Title | Let operators see each data directory's free space from CQL |
| Document type | Specification and description at item level (ISO/IEC/IEEE 15289) |
| Status | Draft |
| Version | 1 |
| Author | Designer: chronitondb-agent |
| Approver | The maintainer who merges the pull request |
| References | Issue #219. Line `chronitondb-sandbox`. Apache base commit `76550e931481e965ae3283d8cf4a59c320d74c55` (Apache Cassandra `cassandra-5.0`). No feature spec and no plan: the one-item path. Decision records: none yet, see [section 2](#2-decisions-implemented). |
| Areas | observability, storage |
| Risk | Normal: the issue carries `risk:normal`. The reasons of this row wait for the maintainers' answer on the risk, see [section 2](#2-decisions-implemented). |
| Size | Normal: one table class, one hook in a file of Apache Cassandra, names that are kept for the line once shipped, and tests at more than one level. |
| Reach | One area: the space of a node's directories as an operator sees it. Fork code in the package `org.chronitondb.virtual` and one hook in `org.apache.cassandra.db.virtual`. |
| Touches | public interface (virtual tables), new input or privilege (the key a client supplies in a read of the table, and a table that a grant can name), new feature or switch |
| Exceptions | None |

Revision history, one row for each version:

| Version | Date | Change | Decision record |
|---|---|---|---|
| 1 | 2026-12-16 | First version | None |

Full history in git: [commits of this file](https://github.com/chronitonlabs/chronitondb/commits/chronitondb-sandbox/docs/design/DIRSP-directory-space-view/design-record.md)

Location: `docs/design/DIRSP-directory-space-view/`, the directory of the fork feature with the key `DIRSP`, which this record proposes and the merge of its pull request reserves ([feature keys](../../process/additive.md#feature-keys-and-requirement-ids)), with the coverage file `ac-coverage.md` next to it. Every section is filled, or says "does not apply, because" with the reason.

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

A rule of the project is cited by its id from [principles.md](../../process/principles.md), as a link to its entry. This document cites nothing that a reader of the repository cannot open.

The Risk, Size and Reach rows are the item's class, as [classification.md](../../process/classification.md) defines it, and match the issue's `risk:normal`, `size:normal` and `reach:one-area` labels. The issue also carries `kind:additive`, so the item is a fork feature that fits one item. It has no feature spec and no plan. Its requirements carry the ids `REQ-DIRSP-nnn`.

This version is a draft that is not complete. Three questions are open with the maintainers, and [section 2](#2-decisions-implemented) names them. A section that depends on an answer says so in one line and is written once the answer is recorded. [Section 1](#1-problem-acceptance-criteria-and-requirements) and [section 4](#4-prior-art-reviewed) do not depend on the answers.

Every claim about the code of the line was read in ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.

## Contents

- [1. Problem, acceptance criteria and requirements](#1-problem-acceptance-criteria-and-requirements)
  - [Requirements](#requirements)
- [2. Decisions implemented](#2-decisions-implemented)
- [3. Apache Cassandra behaviour preservation](#3-apache-cassandra-behaviour-preservation)
  - [Apache Cassandra hook points](#apache-cassandra-hook-points)
- [4. Prior art reviewed](#4-prior-art-reviewed)
- [5. Idiom and consistency](#5-idiom-and-consistency)
- [6. Quality requirements](#6-quality-requirements)
- [7. Performance](#7-performance)
  - [Hot path statement](#hot-path-statement)
  - [Expected cost](#expected-cost)
  - [Isolation levers](#isolation-levers)
  - [Benchmarks that prove it](#benchmarks-that-prove-it)
  - [Regression gate](#regression-gate)
  - [Apache Cassandra guard](#apache-cassandra-guard)
  - [What was not measured](#what-was-not-measured)
- [8. Observability](#8-observability)
- [9. Compatibility](#9-compatibility)
- [10. Threat model and security](#10-threat-model-and-security)
- [11. Dependencies](#11-dependencies)
- [12. Compliance impact](#12-compliance-impact)
- [13. Documentation](#13-documentation)
- [14. Testing](#14-testing)
  - [Tests for this change](#tests-for-this-change)
  - [Existing suites at risk](#existing-suites-at-risk)
  - [Apache Cassandra suites run unchanged](#apache-cassandra-suites-run-unchanged)
  - [Tracing test](#tracing-test)
  - [Formats and configurations](#formats-and-configurations)
- [15. Not covered and follow-ups](#15-not-covered-and-follow-ups)
- [New terms](#new-terms)
- [Where problems could occur](#where-problems-could-occur)
  - [Test plan](#test-plan)
- [Planned file list](#planned-file-list)
  - [Shared with open items](#shared-with-open-items)
  - [Waivers](#waivers)
- [Requirement quality checklist (ISO/IEC/IEEE 29148)](#requirement-quality-checklist-isoiecieee-29148)

## 1. Problem, acceptance criteria and requirements

A node keeps its data in one or more data directories. They are the directories of `data_file_directories` in `cassandra.yaml` and, where it is set, the directory of `local_system_data_file_directory`. An operator who wants to know how full each of them is has to log in to the node, or read the disk metrics that the operating system of each node gives.

CQL shows no part of this today. No table of `system_views` holds the space of a directory, and neither does a JMX attribute or a nodetool command of Apache Cassandra. [Section 4](#4-prior-art-reviewed) has the code.

The issue asks: "Let operators see from CQL each data directory a node uses, with its total and free space." The acceptance criteria are its three parts:

1. An operator can see from CQL each data directory a node uses.
2. An operator can see from CQL the total space of each of those directories.
3. An operator can see from CQL the free space of each of those directories.

### Requirements

Not written yet. The requirements depend on which directories the table lists and on which space it shows as free, and that question is open with the maintainers ([section 2](#2-decisions-implemented)).

## 2. Decisions implemented

No decision record of this feature exists yet. Three questions are open with the maintainers. Each answer becomes a decision record of this feature, in `decisions/` beside this record.

1. What the table shows: which directories have a row, and which space the table shows as free.
2. Whether the table has a switch, or is held back until every node has it. The four tables that the line has decided each took an exception to [PRINCIPLE-003](../../process/principles.md#principle-003) and to the edge of [PRINCIPLE-089](../../process/principles.md#principle-089) for itself only, the last of them in [DEC-STCHK-0002](../STCHK-startup-checks-view/decisions/DEC-STCHK-0002-the-startup-checks-table-has-no-switch.md). So the question is asked again for this table.
3. Whether the work stays at Normal risk. The class table of [classification.md](../../process/classification.md#risk) rates a wrong value in a table, and a node that does not start because of a table, as Critical. [DEC-STCHK-0003](../STCHK-startup-checks-view/decisions/DEC-STCHK-0003-the-startup-checks-table-stays-at-normal-risk.md) kept Normal risk for its own table only, as the two records before it did.

One record of the whole project binds the change: [DEC-GOV-0001](../../decisions/DEC-GOV-0001-what-stays-as-apache-cassandra-has-it.md), on what stays as Apache Cassandra has it.

## 3. Apache Cassandra behaviour preservation

Not written yet. The feature class and the switch wait for the answer to question 2 of [section 2](#2-decisions-implemented).

### Apache Cassandra hook points

Not written yet. Under every answer the change adds one line to the constructor of `SystemViewsKeyspace`, as the two JVM tables of the line do: `SystemViewsKeyspace.SystemViewsKeyspace`, `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java:32`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, the lines of those tables at 60 and 61.

## 4. Prior art reviewed

The three sources are kept apart. "Our line" is ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. "Apache base" is Apache Cassandra cassandra-5.0 at `76550e931481`, the commit the line is based on. "Apache now" is Apache Cassandra cassandra-5.0 at `8580124b50ac`, cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703`, each read on 2026-12-16.

Every file of Apache Cassandra that this section cites is the same on our line and in the Apache base, but `SystemViewsKeyspace.java`, to which the line added its two JVM tables. So a citation of our line below holds for the Apache base at the same line number, and point 1 says what differs.

1. **No table of `system_views` shows the space of a directory.**
   - Our line: `SystemViewsKeyspace.SystemViewsKeyspace`, `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java:32`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, lists the tables of the keyspace at lines 35 to 61. None of them has a row for a directory.
   - Apache base: the same list without the two JVM tables of lines 60 and 61.
   - Apache now: the directory `src/java/org/apache/cassandra/db/virtual` holds no table class for directories or for disk space on any of the three branches. The class `ClusterMetadataDirectoryTable` of cassandra-6.0 and trunk is about the directory of cluster metadata, the list of nodes, and not about a directory of the file system.
2. **JMX and nodetool give the paths and no space.** Our line: `StorageServiceMBean.getAllDataFileLocations`, `src/java/org/apache/cassandra/service/StorageServiceMBean.java:132`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, returns the paths of the data directories. The command `nodetool datapaths`, `DataPaths`, `src/java/org/apache/cassandra/tools/nodetool/DataPaths.java:33`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, prints the directories of each table. Neither gives a size. Apache now was not read for these two.
3. **The data directories of a node.** Our line: `Directories.dataDirectories`, `src/java/org/apache/cassandra/db/Directories.java:128`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, holds them, built once from `DatabaseDescriptor.getNonLocalSystemKeyspacesDataFileLocations`, `src/java/org/apache/cassandra/config/DatabaseDescriptor.java:2781`, and `DatabaseDescriptor.getLocalSystemKeyspacesDataFileLocations`, at line 2767 of the same file. `Directories.DataDirectories.getAllDirectories`, at line 865 of `Directories.java`, returns each directory once, in the order of `data_file_directories` and then the directory of the local system keyspaces where it is another one. Apache now: the same code, the field at line 128 and the method at line 869 on cassandra-5.0, and at lines 126 and 905 on cassandra-6.0 and trunk.
4. **The other directories a node writes to.** Our line: `DatabaseDescriptor.getCommitLogLocation`, `src/java/org/apache/cassandra/config/DatabaseDescriptor.java:2799`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, `DatabaseDescriptor.getSavedCachesLocation` at line 2934, `DatabaseDescriptor.getHintsDirectory` at line 3625 and `DatabaseDescriptor.getCDCLogLocation` at line 4394 of the same file. They are no data directories: `Directories.dataDirectories` does not hold them. Apache now was not read for these four.
5. **How Apache Cassandra reads the space of a directory.**
   - Our line: `PathUtils.tryGetSpace`, `src/java/org/apache/cassandra/io/util/PathUtils.java:804`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, asks the file store of the path, or of its nearest ancestor that exists, and returns `Long.MAX_VALUE` where the size overflows. Where the file store cannot be read it returns 0 and says nothing: `PathUtils.tryOnFileStore`, at line 778 of the same file. The form with a third argument, at line 809, passes the `IOException` to the caller's handler first.
   - Our line: `Directories.DataDirectory.getAvailableSpace`, `src/java/org/apache/cassandra/db/Directories.java:781`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, is what the node counts as room for new sstables. It is the usable space of the file store less `min_free_space_per_drive`, and never below 0. It uses the form of `tryGetSpace` that returns 0 on a failure.
   - Our line: the disk usage guardrail takes the total and the usable space of each file store through `DiskUsageMonitor.totalSpace`, `src/java/org/apache/cassandra/service/disk/usage/DiskUsageMonitor.java:234`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, and `DiskUsageMonitor.usableSpace`, at line 247. Both throw where the file store cannot be read. The guardrail groups the data directories by file store first, at line 203, so that two directories on one file system count once.
   - Apache now: the same code. `getAvailableSpace` stands at line 781 on cassandra-5.0 and at line 817 on cassandra-6.0 and trunk. `totalSpace` and `usableSpace` stand at lines 235 and 248 on cassandra-5.0 and at lines 236 and 249 on cassandra-6.0 and trunk. `tryGetSpace` stands at lines 804 and 809 on cassandra-5.0 and at lines 832 and 837 on cassandra-6.0 and trunk.
6. **Which errors the disk failure policy acts on.** Our line: `JVMStabilityInspector.inspectDiskError`, `src/java/org/apache/cassandra/utils/JVMStabilityInspector.java:97`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, hands an `FSError` and a `CorruptSSTableException` to the policy, and no other error. Apache now was not read for this method.
7. **How a virtual table is held and read.** Our line: `CassandraDaemon.setupVirtualKeyspaces`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:534`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, registers `SystemViewsKeyspace.instance` at line 537 when the node starts. A read of a virtual table is answered by the node that receives it: `PartitionRangeReadCommand.VirtualTablePartitionRangeReadCommand.execute`, `src/java/org/apache/cassandra/db/PartitionRangeReadCommand.java:547`, and `SinglePartitionReadCommand.VirtualTableSinglePartitionReadCommand.execute`, `src/java/org/apache/cassandra/db/SinglePartitionReadCommand.java:1407`, both ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. The table class of the line that is closest to this one is `JvmGarbageCollectorsTable`, `src/java/org/chronitondb/virtual/JvmGarbageCollectorsTable.java:41`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. The Apache base and Apache now cannot hold that class, since it is code of the project.

Apache JIRA, searched on 2026-12-16. No ticket was found that adds a virtual table, a JMX attribute or a nodetool command with the space of a directory. The searches were on the project CASSANDRA: a summary with "virtual table" and one of "disk", "directories" and "directory", a summary with "virtual table" and the text "disk space", a summary with "nodetool" and one of "free space", "disk space" and "datapaths", and a summary with "free space" and one of "expose", "metric" and "JMX". CASSANDRA-17150, "Guardrails for disk usage", is the ticket of the guardrail of point 5. Its description and comments are not read yet.

Other projects, by behaviour. Apache Kafka, under the Apache License 2.0, is the closest comparable system: its proposal [KIP-827](https://cwiki.apache.org/confluence/pages/viewpage.action?pageId=210079120), "Expose log dirs total and usable space via Kafka API", accepted, read on 2026-12-16 in its version of 2022-09-29, adds two values to the answer that describes the data directories of a broker, `TotalBytes` and `UsableBytes`, the total and the usable space of the volume each directory is on, with `Long.MAX_VALUE` where a size overflows. It lists the data directories only. What it got right for this problem: it gives the usable space, which is what the broker can write, and it names the value by what it is. What it leaves open: two directories on one volume show the same two values, and the proposal does not say so.

These rules apply to every source:

1. Describe and cite behaviour, published designs, papers, public documentation and code under licences compatible with the Apache License 2.0.
2. Code or text under an incompatible licence, for example the Elastic License, SSPL, BUSL or a proprietary licence, MUST NOT be copied. The behaviour of such a system is taken only from its public documentation. Code under a compatible licence MAY be used only with credit. See [conventions.md](../../process/conventions.md#code-from-elsewhere).
3. Contributors working on the project's behalf MUST NOT search for or read patents for design work. Any patent concern goes to the maintainers.

## 5. Idiom and consistency

Not written yet. It waits for the answer to question 1 of [section 2](#2-decisions-implemented).

## 6. Quality requirements

Not written yet. It waits for the answers to the three questions of [section 2](#2-decisions-implemented).

## 7. Performance

### Hot path statement

Not written yet. It waits for the answer to question 1 of [section 2](#2-decisions-implemented).

### Expected cost

Not written yet.

### Isolation levers

Not written yet.

### Benchmarks that prove it

Not written yet.

### Regression gate

Not written yet.

### Apache Cassandra guard

Not written yet.

### What was not measured

Not written yet.

## 8. Observability

Not written yet. It waits for the answer to question 1 of [section 2](#2-decisions-implemented).

## 9. Compatibility

Not written yet. It waits for the answer to question 2 of [section 2](#2-decisions-implemented).

## 10. Threat model and security

Not written yet. It waits for the answer to question 1 of [section 2](#2-decisions-implemented).

## 11. Dependencies

No new dependency.

## 12. Compliance impact

Not written yet. It waits for the answer to question 1 of [section 2](#2-decisions-implemented).

## 13. Documentation

Not written yet. It waits for the answer to question 1 of [section 2](#2-decisions-implemented).

## 14. Testing

Not written yet. It waits for the answers to the three questions of [section 2](#2-decisions-implemented).

### Tests for this change

none

### Existing suites at risk

none

### Apache Cassandra suites run unchanged

none

### Tracing test

Not written yet.

### Formats and configurations

no

## 15. Not covered and follow-ups

Not written yet.

## New terms

Not written yet.

## Where problems could occur

Not written yet. It waits for the answers to the three questions of [section 2](#2-decisions-implemented).

### Test plan

Not written yet.

## Planned file list

Not written yet. The list waits for the answers to the three questions of [section 2](#2-decisions-implemented).

### Shared with open items

None.

### Waivers

None.

## Requirement quality checklist (ISO/IEC/IEEE 29148)

Check every requirement against these seven qualities before asking for approval. The reviewer judges against the same list.

1. **Necessary:** it traces to an acceptance criterion, a named risk, a decision record or a principle by its id. Removing it would lose something the issue asks for.
2. **Unambiguous:** it has one reading. No "large" without a number and a unit, and no "fast", "quickly" or "efficient" without a number or the mechanism that makes it so.
3. **Singular:** one requirement, one BCP 14 key word, one EARS shape. Two requirements joined by "and" are split into two ids.
4. **Verifiable:** a scenario, test or benchmark can prove it, and a scenario tag or `ac-coverage.md` names it. A requirement that needs tests at two levels keeps one id and names both tests.
5. **Feasible:** the mechanism exists in the tree or in this design, cited with the project, branch and commit, the symbol, and the file and line.
6. **Consistent:** it contradicts no other requirement, no decision record and no principle.
7. **Traceable:** it has an id, a source, and a scenario tag or exactly one coverage row.

A requirement that fits none of the five EARS shapes is rewritten until it fits one.

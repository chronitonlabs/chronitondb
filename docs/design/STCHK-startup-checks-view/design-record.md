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

# Design: #217 Let operators see which startup checks are enabled from CQL

| Field | Value |
|---|---|
| Title | Let operators see which startup checks are enabled from CQL |
| Document type | Specification and description at item level (ISO/IEC/IEEE 15289) |
| Status | Draft |
| Version | 1 |
| Author | Designer: chronitondb-agent |
| Approver | The maintainer who merges the pull request |
| References | Issue #217. Line `chronitondb-sandbox`. Apache base commit `76550e931481e965ae3283d8cf4a59c320d74c55` (Apache Cassandra `cassandra-5.0`). No feature spec and no plan: the one-item path. Decision records: none yet. |
| Areas | observability, configuration |
| Risk | Normal: the issue's label `risk:normal`. This row is not finished: the worst Bug Category and the floor are written once the maintainers have decided the shape of the table. |
| Size | Normal: the issue's label `size:normal`. This row is not finished. |
| Reach | One area: the issue's label `reach:one-area`. This row is not finished. |
| Touches | public interface (virtual tables), new feature or switch |
| Exceptions | None |

Revision history, one row for each version:

| Version | Date | Change | Decision record |
|---|---|---|---|
| 1 | 2026-12-07 | First version | None |

Full history in git: [commits of this file](https://github.com/chronitonlabs/chronitondb/commits/chronitondb-sandbox/docs/design/STCHK-startup-checks-view/design-record.md)

Location: `docs/design/STCHK-startup-checks-view/`, the directory of the fork feature with the key `STCHK`, which this record proposes and the merge of its pull request reserves ([feature keys](../../process/additive.md#feature-keys-and-requirement-ids)), with the coverage file `ac-coverage.md` next to it. Every section is filled, or says "does not apply, because" with the reason.

This record is a draft and is not ready for review. Sections 1 and 4 are written. Every other section says that it is not written yet, because it depends on a decision of the maintainers that is still open: which checks the table lists and what its `enabled` column shows, whether the table has a switch, and the risk of the work.

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

A rule of the project is cited by its id from [principles.md](../../process/principles.md), as a link to its entry. This document cites nothing that a reader of the repository cannot open.

The Risk, Size and Reach rows are the item's class, as [classification.md](../../process/classification.md) defines it, and match the issue's `risk:normal`, `size:normal` and `reach:one-area` labels. The issue also carries `kind:additive`, so the item is a fork feature that fits one item. It has no feature spec and no plan. Its requirements will carry the ids `REQ-STCHK-nnn`.

In this record "a switchable check" is a startup check that an operator can turn on or off under `startup_checks` in `cassandra.yaml`, and "a start option" is a Java system property given to the node when it starts. Every claim about the code of the line was read in ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`.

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

A node runs a list of startup checks before it serves requests. An operator can turn four of them on or off under `startup_checks` in `cassandra.yaml`, and two of those four are off unless the file turns them on. Three of the four can also be overridden by a start option. An operator who wants to know which of these checks a running node has on has to read the `cassandra.yaml` of that node, know the default of each check, and know the start options the node was given.

CQL shows only a part of this today. The row `startup_checks` of `system_views.settings` holds the entries that `cassandra.yaml` names and nothing else. A check that the file does not name is not in the row, so its default cannot be read there, and a start option that overrides the file leaves the row as it was. [Section 4](#4-prior-art-reviewed) has the code.

The issue asks: "Let operators see from CQL which startup checks exist on a node and whether each one is enabled." The acceptance criteria are its two halves:

1. An operator can see from CQL which startup checks exist on a node.
2. An operator can see from CQL whether each of those checks is enabled.

### Requirements

Not written yet. The requirements depend on a decision of the maintainers that is still open: which checks the table lists and what its `enabled` column shows.

## 2. Decisions implemented

Not written yet. No decision record of this feature exists. One record of the whole project binds the change: [DEC-GOV-0001](../../decisions/DEC-GOV-0001-what-stays-as-apache-cassandra-has-it.md), on what stays as Apache Cassandra has it.

## 3. Apache Cassandra behaviour preservation

Not written yet. It depends on the open decisions on the shape of the table and on its switch.

### Apache Cassandra hook points

Not written yet. It depends on the open decision on what the `enabled` column shows.

## 4. Prior art reviewed

The three sources are kept apart. Our line is ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`. Its base is Apache Cassandra cassandra-5.0 at `76550e931481`. Apache Cassandra now is cassandra-5.0 at `8b14f118b152`, cassandra-6.0 at `508962bb0b72` and trunk at `51b08ca49eb8`, the heads of those branches on 2026-12-07.

Nine files of Apache Cassandra are cited for the line below: `StartupChecks.java`, `StartupCheck.java`, `StartupChecksOptions.java`, `FileSystemOwnershipCheck.java`, `DataResurrectionCheck.java`, `CassandraDaemon.java`, `DatabaseDescriptor.java`, `Config.java` and `SettingsTable.java`. Our line does not change any of them against its base: `git diff 76550e931481 b2a7c9e5d527` is empty for each. The first six and `SettingsTable.java` were also compared with Apache Cassandra cassandra-5.0 at `8b14f118b152` and are the same there, byte for byte. `DatabaseDescriptor.java` and `Config.java` were not read at that commit. So where a point gives one citation for the line, the base has the same code at the same lines, and for those seven files Apache Cassandra cassandra-5.0 now has it too. Only `SystemViewsKeyspace.java` differs between our line and its base, by the four lines of the two JVM tables of the line.

1. **The checks a node runs.** `StartupChecks.DEFAULT_TESTS`, `src/java/org/apache/cassandra/service/StartupChecks.java:135`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, lists 18 checks. `CassandraDaemon.CassandraDaemon`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:217`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, adds `FileSystemOwnershipCheck` to them at line 220, which makes 19. `StartupChecks.verify`, `src/java/org/apache/cassandra/service/StartupChecks.java:176`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, runs each of them once when the node starts. The list is a private field, and the line has no method that returns it.
2. **Which checks can be switched.** `StartupChecks.StartupCheckType`, `src/java/org/apache/cassandra/service/StartupChecks.java:106`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, has five constants: `non_configurable_check`, `check_filesystem_ownership`, `check_dc`, `check_rack` and `check_data_resurrection`. The second and the fifth are marked as off by default. `StartupCheck.getStartupCheckType`, `src/java/org/apache/cassandra/service/StartupCheck.java:54`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, returns `non_configurable_check` unless a check overrides it, and four checks override it. So four checks are switchable and 15 always run. The 15 have no name that an operator sees on this line: each is a Java field, such as `checkJemalloc`.
3. **How the file decides.** `Config.startup_checks`, `src/java/org/apache/cassandra/config/Config.java:960`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, holds what `cassandra.yaml` names under `startup_checks`, keyed by the constants of point 2. `DatabaseDescriptor.applyStartupChecks`, `src/java/org/apache/cassandra/config/DatabaseDescriptor.java:1148`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, builds the node's `StartupChecksOptions` from it. `StartupChecksOptions.apply`, `src/java/org/apache/cassandra/config/StartupChecksOptions.java:81`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, gives every constant a value for `enabled`: the value of the file where the file has one, and the default of the constant otherwise. `StartupChecksOptions.isEnabled`, `src/java/org/apache/cassandra/config/StartupChecksOptions.java:66`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, returns it.
4. **Three start options override the file.** `StartupChecks.checkDatacenter`, `src/java/org/apache/cassandra/service/StartupChecks.java:736`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, reads the value of point 3 at line 741 and replaces it at lines 742 to 747 when the start option `cassandra.ignore_dc` is present. `StartupChecks.checkRack`, `src/java/org/apache/cassandra/service/StartupChecks.java:773`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, does the same for `cassandra.ignore_rack` at lines 778 to 784. Both decisions stand inside the method that runs the check, and no other code can call them. `FileSystemOwnershipCheck.isEnabled`, `src/java/org/apache/cassandra/service/FileSystemOwnershipCheck.java:276`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, lets the start option `cassandra.enable_fs_ownership_check` replace the value of point 3. That method is public, but the two constructors of its class, at lines 100 and 109, are visible in their own package only. `DataResurrectionCheck.execute`, `src/java/org/apache/cassandra/service/DataResurrectionCheck.java:167`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, reads the value of point 3 alone.
5. **What CQL shows today.** `SettingsTable.getValue`, `src/java/org/apache/cassandra/db/virtual/SettingsTable.java:97`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, prints the field of point 3 as the value of the row `startup_checks` of `system_views.settings`. Apache Cassandra's own test shows the form: `SettingsTableTest.testStartupChecksWithEnumKeys`, `test/unit/org/apache/cassandra/db/virtual/SettingsTableTest.java:180`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, expects `{check_data_resurrection={enabled=true}}` at line 186. The row is right for what the file names. It is wrong for this problem in two ways: a check that the file does not name is not in it, and it does not change when a start option of point 4 overrides the file.
6. **No table of the startup checks.** `SystemViewsKeyspace.SystemViewsKeyspace`, `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java:32`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`: the list of the tables of `system_views` holds none for the startup checks. Nor does it in the base, `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java:30`, Apache Cassandra cassandra-5.0 at `76550e931481`, in Apache Cassandra cassandra-5.0 at `8b14f118b152`, at the same line, or in Apache Cassandra 6.0 and trunk: `SystemViewsKeyspace.SystemViewsKeyspace`, `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java:33`, Apache Cassandra cassandra-6.0 at `508962bb0b72`, and the same line in Apache Cassandra trunk at `51b08ca49eb8`. The folder `src/java/org/apache/cassandra/db/virtual` holds no file with "startup" or "check" in its name at either of those two commits.
7. **Apache Cassandra 6.0 names every check.** `StartupCheck.name`, `src/java/org/apache/cassandra/service/StartupCheck.java:44`, Apache Cassandra cassandra-6.0 at `508962bb0b72`, gives each check the name it has in `cassandra.yaml`, and `StartupChecks.getChecks`, `src/java/org/apache/cassandra/service/StartupChecks.java:136`, Apache Cassandra cassandra-6.0 at `508962bb0b72`, returns the list of the checks. Trunk has the same: `StartupCheck.name`, `src/java/org/apache/cassandra/service/StartupCheck.java:44`, Apache Cassandra trunk at `51b08ca49eb8`, and `StartupChecks.getChecks`, `src/java/org/apache/cassandra/service/StartupChecks.java:143`, Apache Cassandra trunk at `51b08ca49eb8`. The checks that always run have names there such as `jemalloc` and `data_dirs`. The enum of point 2 is gone, and so are the checks of the data centre and of the rack. So on a 6.0 line a table of the checks can ask Apache Cassandra for the list and for each name, and on this line it cannot.
8. **The tables of the line.** `JvmGarbageCollectorsTable.data`, `src/java/org/chronitondb/virtual/JvmGarbageCollectorsTable.java:77`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, builds its rows at each read, keeps nothing and catches nothing. It is one of two read only virtual tables that the line adds to `system_views`, each by one line in the list of point 6. This is code of the project, so the base and Apache Cassandra now cannot hold it.
9. **Apache JIRA.** Read on 2026-12-07. CASSANDRA-17180, with its 53 comments, added the data resurrection check: a comment of 2021-12-03 proposed the `startup_checks` section of the yaml, and a comment of 2021-12-15 says that the start options of the ownership check were kept so that an older setup still works, and that they win over the file. CASSANDRA-21093, with its 13 comments, lets an operator add checks of their own in 6.0, and a comment of 2026-01-06 says that for this the key of the configuration has to become a name in place of the enum of point 2. Two searches of the CASSANDRA project, for "startup check" in the summary and for "startup checks" with "virtual table" in the text, found no ticket that asks for the startup checks in CQL. CASSANDRA-17220, which made the checks configurable, and CASSANDRA-17736, on values that the settings table shows as the file has them, were judged by their titles: their comments were not read, so what this point says of them is unverified beyond the titles.
10. **An earlier design in this repository.** Pull request #127 proposed a design for the same problem and was closed without a merge. Nothing of it is in force.
11. **Other systems.** PostgreSQL has the view `pg_settings`, which shows each setting with the value in force and where that value came from. It is the closest comparable system: it shows the value the server acts on, not the value in the file. This is stated from its public documentation as remembered and was not fetched for this record, so it is unverified. No other project derived from Apache Cassandra was looked at.

These rules apply to every source:

1. Describe and cite behaviour, published designs, papers, public documentation and code under licences compatible with the Apache License 2.0.
2. Code or text under an incompatible licence, for example the Elastic License, SSPL, BUSL or a proprietary licence, MUST NOT be copied. The behaviour of such a system is taken only from its public documentation. Code under a compatible licence MAY be used only with credit. See [conventions.md](../../process/conventions.md#code-from-elsewhere).
3. Contributors working on the project's behalf MUST NOT search for or read patents for design work. Any patent concern goes to the maintainers.

## 5. Idiom and consistency

Not written yet. It depends on the open decision on the shape of the table.

## 6. Quality requirements

Not written yet. It depends on the open decisions on the shape of the table and on its switch.

## 7. Performance

### Hot path statement

Not written yet.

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

Not written yet.

## 9. Compatibility

Not written yet. It depends on the open decision on the switch.

## 10. Threat model and security

Not written yet.

## 11. Dependencies

No new dependency.

## 12. Compliance impact

Not written yet.

## 13. Documentation

Not written yet.

## 14. Testing

Not written yet. It depends on the open decision on what the `enabled` column shows.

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

Not written yet. It depends on the open decisions on the shape of the table and on its risk.

### Test plan

Not written yet.

## Planned file list

Not written yet. It depends on the open decision on what the `enabled` column shows.

```
docs/reference/virtual-tables/startup-checks.md new
```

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

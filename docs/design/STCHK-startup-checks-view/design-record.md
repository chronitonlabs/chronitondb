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
| References | Issue #217. Line `chronitondb-sandbox`. Apache base commit `76550e931481e965ae3283d8cf4a59c320d74c55` (Apache Cassandra `cassandra-5.0`). No feature spec and no plan: the one-item path. Decision records [DEC-STCHK-0001](decisions/DEC-STCHK-0001-the-startup-checks-table-lists-the-checks-an-operator-can-switch.md), [DEC-STCHK-0002](decisions/DEC-STCHK-0002-the-startup-checks-table-has-no-switch.md) and [DEC-STCHK-0003](decisions/DEC-STCHK-0003-the-startup-checks-table-stays-at-normal-risk.md). The coverage file [ac-coverage.md](ac-coverage.md) and the page skeleton [page-startup-checks.md](page-startup-checks.md). |
| Areas | observability, configuration |
| Risk | Normal: kept by decision record [DEC-STCHK-0003](decisions/DEC-STCHK-0003-the-startup-checks-table-stays-at-normal-risk.md), as a departure from the class table for this work only. The worst Bug Categories of the change are Correctness, an edited startup check that lets a node start in a changed data centre or rack or a wrong value in the table, and Availability, a node that does not start. The class table of [classification.md](../../process/classification.md#risk) rates both Critical. Problems 1 to 3 of [Where problems could occur](#where-problems-could-occur) name them with their tests. The floor of [classification.md](../../process/classification.md#the-floor), which keeps a change to a public interface or to stock behaviour at Normal risk at least, applies, because the feature adds a virtual table and edits two startup checks of Apache Cassandra. No file of the change lies on a path of the Critical floor of that page. The issue carries `risk:normal`. |
| Size | Normal: one table class, one hook and one refactor of two methods in files of Apache Cassandra, names that are kept for the line once shipped, and tests at four levels with three merged tests of the project whose expected list gains one line. |
| Reach | One area: the startup checks as an operator sees them. Fork code in the package `org.chronitondb.virtual`, one hook in `org.apache.cassandra.db.virtual` and the edit of two files of the startup checks in `org.apache.cassandra.service`. |
| Touches | public interface (virtual tables), stock behaviour (the data centre check and the rack check, whose decision moves into a method each, with no change of what they do), new input or privilege (the key a client supplies in a read of the table, and a table that a grant can name), new feature or switch |
| Exceptions | PRINCIPLE-003, PRINCIPLE-089 |

Revision history, one row for each version:

| Version | Date | Change | Decision record |
|---|---|---|---|
| 1 | 2026-12-07 | First version | DEC-STCHK-0001, DEC-STCHK-0002, DEC-STCHK-0003 |

Full history in git: [commits of this file](https://github.com/chronitonlabs/chronitondb/commits/chronitondb-sandbox/docs/design/STCHK-startup-checks-view/design-record.md)

Location: `docs/design/STCHK-startup-checks-view/`, the directory of the fork feature with the key `STCHK`, which this record proposes and the merge of its pull request reserves ([feature keys](../../process/additive.md#feature-keys-and-requirement-ids)), with the coverage file `ac-coverage.md` next to it. Every section is filled, or says "does not apply, because" with the reason.

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

A rule of the project is cited by its id from [principles.md](../../process/principles.md), as a link to its entry. This document cites nothing that a reader of the repository cannot open.

The Risk, Size and Reach rows are the item's class, as [classification.md](../../process/classification.md) defines it, and match the issue's `risk:normal`, `size:normal` and `reach:one-area` labels. The issue also carries `kind:additive`, so the item is a fork feature that fits one item. It has no feature spec and no plan. Its requirements carry the ids `REQ-STCHK-nnn`, and [section 3](#3-apache-cassandra-behaviour-preservation) states the feature class.

The Exceptions row names two principles this record departs from. [Section 2](#2-decisions-implemented) states each exception: what this record does in place of the principle, and the reason. The maintainers decide the exception by merging this record.

The words of this record:

1. "The table" is `system_views.startup_checks`.
2. "A switchable check" is a startup check that an operator can turn on or off under `startup_checks` in `cassandra.yaml`. Each has a constant of the enum `StartupChecks.StartupCheckType` other than `non_configurable_check`, and the name of the constant is its key in the file.
3. "A start option" is a Java system property given to the node when it starts, such as `-Dcassandra.ignore_dc=true`.
4. "The options of the node" is the object that `DatabaseDescriptor.getStartupChecksOptions` returns, which the node builds once from `startup_checks` of its `cassandra.yaml` when it loads its configuration.
5. "The decision of a check" is the value by which a switchable check decides, when it runs, whether to make its test. [Section 1](#1-problem-acceptance-criteria-and-requirements) gives it for each check.
6. "Problem n" is item n of [Where problems could occur](#where-problems-could-occur), and "the reference page" is `docs/reference/virtual-tables/startup-checks.md` of [section 13](#13-documentation).

Every claim about the code of the line was read in ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`.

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

The maintainers decided on 2026-12-07 how the two are met ([section 2](#2-decisions-implemented)). The node gains the read only virtual table `system_views.startup_checks`. It has one row for each switchable check, four today, and its column `enabled` holds the decision of that check, start options counted. The checks that always run, 15 today, have no row, and the reference page lists them: criterion 1 is met in CQL for the switchable checks and on that page for the rest (DEC-STCHK-0001). The table has no switch.

A node whose `cassandra.yaml` names no check, started with `-Dcassandra.ignore_rack=true`, answers:

```
cqlsh> SELECT * FROM system_views.startup_checks;

 name                       | enabled
----------------------------+---------
 check_data_resurrection    |   False
 check_dc                   |    True
 check_filesystem_ownership |   False
 check_rack                 |   False
```

How each check decides today. The options of the node hold one value `enabled` for each constant of `StartupChecks.StartupCheckType`: `StartupChecksOptions.apply`, `src/java/org/apache/cassandra/config/StartupChecksOptions.java:81`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, takes the value of the file where the entry of the check has the key `enabled`, false where that key has no value, and otherwise the default of the constant, which is false for the two constants marked as off by default and true for the others. `StartupChecksOptions.isEnabled`, `src/java/org/apache/cassandra/config/StartupChecksOptions.java:66`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, returns that value, read with `Boolean.parseBoolean`. "The value of the options" below is what this method returns for the check. The decision of each check:

| Row | The decision of the check | Where the check takes it today |
|---|---|---|
| `check_data_resurrection` | The value of the options. | `DataResurrectionCheck.execute`, `src/java/org/apache/cassandra/service/DataResurrectionCheck.java:167`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, at line 169, through `StartupChecksOptions.isDisabled`, the opposite of `isEnabled`. |
| `check_dc` | Where the system property `cassandra.ignore_dc` is present: true unless its value is `true` in any case of letters. Otherwise the value of the options. | `StartupChecks.checkDatacenter`, `src/java/org/apache/cassandra/service/StartupChecks.java:736`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, at lines 741 to 747, inside the method that runs the check. |
| `check_filesystem_ownership` | Where the system property `cassandra.enable_fs_ownership_check` is set: true exactly when its value is `true` in any case of letters. Otherwise the value of the options. | `FileSystemOwnershipCheck.isEnabled`, `src/java/org/apache/cassandra/service/FileSystemOwnershipCheck.java:276`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, a public method of a class whose two constructors, at lines 100 and 109, are visible in their own package only. |
| `check_rack` | Where the system property `cassandra.ignore_rack` is present: true unless its value is `true` in any case of letters. Otherwise the value of the options. | `StartupChecks.checkRack`, `src/java/org/apache/cassandra/service/StartupChecks.java:773`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, at lines 778 to 784, inside the method that runs the check. |

The three properties are read through `CassandraRelevantProperties.isPresent`, `src/java/org/apache/cassandra/config/CassandraRelevantProperties.java:1030`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, and the two methods `CassandraRelevantProperties.getBoolean`, at lines 753 and 764 of the same file, which read a value with `Boolean.parseBoolean`. So `-Dcassandra.ignore_dc` with no value is present and is not `true`, and the data centre check then runs whatever the file says.

How it works. The class `StartupChecksTable` in the package `org.chronitondb.virtual` extends `AbstractVirtualTable`, as the two JVM tables of the line do: `JvmGarbageCollectorsTable`, `src/java/org/chronitondb/virtual/JvmGarbageCollectorsTable.java:41`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`. Its method `data` builds the rows. It takes the options of the node from `DatabaseDescriptor.getStartupChecksOptions`, `src/java/org/apache/cassandra/config/DatabaseDescriptor.java:1143`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, walks the constants of `StartupChecks.StartupCheckType` other than `non_configurable_check`, and puts one row for each into a `SimpleDataSet`, with the name of the constant as `name` and the decision of its check as `enabled`. It takes each decision by a call to code of Apache Cassandra and holds no copy of it ([PRINCIPLE-010](../../process/principles.md#principle-010)):

1. `check_dc`: `StartupChecks.isDatacenterCheckEnabled`, a method that this change makes from the lines of the check, as [section 3](#3-apache-cassandra-behaviour-preservation) says.
2. `check_rack`: `StartupChecks.isRackCheckEnabled`, made the same way.
3. `check_filesystem_ownership`: `FileSystemOwnershipCheck.isEnabled`, on an object of that class that each read builds with the constructor with no argument, which this change makes public.
4. `check_data_resurrection`, and a constant that a later change adds: `StartupChecksOptions.isEnabled`.

The class holds no field beside its constants, such as the table name. Its constructor builds the metadata of the table and calls none of the four. A read of all rows calls `data`, and so does a read that names a key: `AbstractVirtualTable.data(DecoratedKey)`, `src/java/org/apache/cassandra/db/virtual/AbstractVirtualTable.java:72`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, which the class does not override, returns what `data` returns, and `AbstractVirtualTable.select`, at line 78 of the same file, takes the row of the key from it, or nothing. The table is added to `system_views` by one line in the constructor of `SystemViewsKeyspace`, after the line of the garbage collectors table: `SystemViewsKeyspace.SystemViewsKeyspace`, `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java:32`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, the line of that table at 61.

A read works the decisions out afresh, and they are those of the start of the node. The inputs of a decision are the options of the node and the three system properties. The node runs its checks on those options, in `CassandraDaemon.runStartupChecks`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:457`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, at line 461, the one place in the code of the server that asks for them. `DatabaseDescriptor.applyStartupChecks`, `src/java/org/apache/cassandra/config/DatabaseDescriptor.java:1148`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, builds the object once, and no code of the server calls one of its methods that change it, `set`, `enable` and `disable` at lines 49 to 64 of `StartupChecksOptions.java`. No code of the server sets one of the three properties either: outside the class that defines them they are named only where the three checks read them. `system_views.settings` and `system_views.system_properties` are read only on this line. So on a running node nothing an operator can do changes the inputs, and a read shows what the checks acted on when the node started. A test that changes an input between two reads sees the second read follow it (REQ-STCHK-007), which is how the table is shown to keep nothing.

### Requirements

REQ-STCHK-001 (ubiquitous): The node MUST hold the virtual table `system_views.startup_checks` from its startup. Source: acceptance criteria 1 and 2, DEC-STCHK-0001 and DEC-STCHK-0002.

REQ-STCHK-002 (ubiquitous): The table MUST have the partition key `name` of type `text`, the regular column `enabled` of type `boolean`, and no other column. Source: DEC-STCHK-0001.

REQ-STCHK-003 (event driven): When a statement reads all rows of the table, the node MUST return exactly one row for each constant of `StartupChecks.StartupCheckType` other than `non_configurable_check`, with the name of that constant as its `name`. Source: acceptance criterion 1 and DEC-STCHK-0001.

REQ-STCHK-004 (event driven): When a statement reads the table by keys, the node MUST return exactly the rows of REQ-STCHK-003 whose `name` is one of those keys. Source: acceptance criterion 1 and DEC-STCHK-0001.

REQ-STCHK-005 (event driven): When a read builds the rows, the `enabled` column of each row MUST hold the value that the decision of that row's check gives during that read. Source: acceptance criterion 2 and DEC-STCHK-0001.

REQ-STCHK-006 (ubiquitous): The node MUST answer a read of the table from its own options and from the system properties of its own JVM. Source: acceptance criteria 1 and 2, which ask for the checks of the node that is read, and DEC-STCHK-0001.

REQ-STCHK-007 (ubiquitous): The table MUST keep no value from one read to the next. Source: DEC-STCHK-0001 and DEC-STCHK-0002.

REQ-STCHK-008 (state driven): While no statement reads the table, the table MUST run no thread and no scheduled task. Source: DEC-STCHK-0002.

REQ-STCHK-009 (event driven): When a read builds the rows, the table and the code of Apache Cassandra that it calls MUST write no log line. Source: [PRINCIPLE-036](../../process/principles.md#principle-036) and problem 6.

REQ-STCHK-010 (unwanted behaviour): If a call that the table makes while a read builds the rows throws, then the table MUST NOT catch what was thrown. Source: [PRINCIPLE-030](../../process/principles.md#principle-030), which lets a read end with every row or with an error and never with a part of the rows.

REQ-STCHK-011 (ubiquitous): The node MUST apply to a statement on the table the permission check that Apache Cassandra applies to a table of `system_views`, with no check of the table's own. Source: [PRINCIPLE-045](../../process/principles.md#principle-045).

REQ-STCHK-012 (event driven): When a statement writes to the table or truncates it, the node MUST refuse it, with the error that Apache Cassandra gives that statement on a read only virtual table. Source: DEC-STCHK-0001.

REQ-STCHK-013 (ubiquitous): The node MUST still hold every table that `system_views` held before the change. Source: [PRINCIPLE-001](../../process/principles.md#principle-001) and [PRINCIPLE-002](../../process/principles.md#principle-002).

REQ-STCHK-014 (event driven): When a role that may read it reads a table that `system_views` held before the change, on a node that went through the startup of the server, the node MUST answer the read with no error. Source: [PRINCIPLE-001](../../process/principles.md#principle-001) and [PRINCIPLE-002](../../process/principles.md#principle-002).

REQ-STCHK-015 (ubiquitous): The outcome of a run of `StartupChecks.checkDatacenter` MUST be the one it has in the base of the line for the same options, system properties, stored data centre and data centre of the snitch: a `StartupException` of the same return code and the same message, or none. Source: problem 1 and [PRINCIPLE-010](../../process/principles.md#principle-010), which lets a refactor share stock logic and gives it no leave to change it.

REQ-STCHK-016 (ubiquitous): The log lines that a run of `StartupChecks.checkDatacenter` writes MUST be exactly those it writes in the base of the line for the same options and system properties. Source: [PRINCIPLE-008](../../process/principles.md#principle-008).

REQ-STCHK-017 (ubiquitous): The outcome of a run of `StartupChecks.checkRack` MUST be the one it has in the base of the line for the same options, system properties, stored rack and rack of the snitch: a `StartupException` of the same return code and the same message, or none. Source: problem 1 and [PRINCIPLE-010](../../process/principles.md#principle-010), as for REQ-STCHK-015.

REQ-STCHK-018 (ubiquitous): The log lines that a run of `StartupChecks.checkRack` writes MUST be exactly those it writes in the base of the line for the same options and system properties. Source: [PRINCIPLE-008](../../process/principles.md#principle-008).

REQ-STCHK-019 (ubiquitous): The reference page `docs/reference/virtual-tables/startup-checks.md` MUST name the table and each of its columns, each column with its type and its meaning. Source: [PRINCIPLE-077](../../process/principles.md#principle-077).

REQ-STCHK-020 (ubiquitous): The reference page MUST name each row that the table has on the line, with each start option that the decision of its check reads. Source: [PRINCIPLE-077](../../process/principles.md#principle-077) and DEC-STCHK-0001.

REQ-STCHK-021 (ubiquitous): The reference page MUST list each startup check that a node of the line runs and that has no row in the table. Source: acceptance criterion 1 and DEC-STCHK-0001.

REQ-STCHK-022 (ubiquitous): The reference page MUST say that a node without the table refuses a read of it with `table startup_checks does not exist`. Source: DEC-STCHK-0002.

REQ-STCHK-023 (ubiquitous): The reference page MUST name the step for moving back to a release without the table. Source: [PRINCIPLE-003](../../process/principles.md#principle-003), in its rule that moving back needs documented steps, which the exception of section 2 leaves in force.

REQ-STCHK-024 (ubiquitous): The file `NEWS-chronitondb.txt` MUST name the step for moving back to a release without the table. Source: [PRINCIPLE-003](../../process/principles.md#principle-003), in the same rule.

REQ-STCHK-025 (event driven): When an operator takes the step for moving back, the operator MUST send both statements of the step as a superuser, to a node that has the table. Source: problem 9 and [PRINCIPLE-003](../../process/principles.md#principle-003), in the same rule.

REQ-STCHK-026 (ubiquitous): The change MUST NOT add a setting, a system property, a command or a JMX MBean. Source: DEC-STCHK-0002.

REQ-STCHK-027 (ubiquitous): The delta entry `docs/delta/startup-checks-view.md` MUST name the files `SystemViewsKeyspace.java`, `StartupChecks.java` and `FileSystemOwnershipCheck.java`, the class `StartupChecksTable` and the table `system_virtual_schema.tables`. Source: [PRINCIPLE-011](../../process/principles.md#principle-011).

What the base of the line does, for REQ-STCHK-015 to REQ-STCHK-018. A run of the data centre check throws exactly when the decision of the check is true, a data centre is stored in `system.local` and it differs from the data centre of the snitch. It then throws a `StartupException` with the return code `StartupException.ERR_WRONG_CONFIG` and the message that starts with `Cannot start node if snitch's data center` and names both data centres, at lines 748 to 761 of `StartupChecks.java`. It writes one line at WARN where `cassandra.ignore_dc` is present, `Cassandra system property flag cassandra.ignore_dc is deprecated and you should use startup check configuration in cassandra.yaml`, at lines 744 to 746, and no other line. The rack check does the same with the rack, `cassandra.ignore_rack` and the message that starts with `Cannot start node if snitch's rack`, at lines 778 to 798. `SystemKeyspace.getDatacenter`, `src/java/org/apache/cassandra/db/SystemKeyspace.java:1312`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, and `SystemKeyspace.getRack`, at line 1297 of the same file, read the stored values.

The step of REQ-STCHK-025 is the one of item 6 of [section 9](#9-compatibility), and its two statements are the listing of the grants on the table and the `REVOKE` for each role that the listing shows. A node that has the table is named because a node without it refuses a `REVOKE` that names the table, which that item shows from the code. A superuser is named because a superuser may send both statements whatever was granted.

A node that went through the startup of the server is named in REQ-STCHK-014 because two tables of Apache Cassandra in `system_views`, `cidr_filtering_metrics_counts` and `cidr_filtering_metrics_latencies`, answer only there: they read metrics that the node creates when it sets up its CIDR authorizer at startup, and a unit test node sets that up only where the test turns authentication on. Section 1 of the [design record of the JVM runtime table](../JVMRT-jvm-runtime-view/design-record.md#requirements) cites that code. [Section 14](#14-testing) says which test reads which table.

## 2. Decisions implemented

The maintainers answered the visible choices of the change and the question of its risk on 2026-12-07. Each answer is a decision record of this feature.

1. [DEC-STCHK-0001](decisions/DEC-STCHK-0001-the-startup-checks-table-lists-the-checks-an-operator-can-switch.md), 2026-12-07: the table `system_views.startup_checks`, with the columns `name` and `enabled`, has one row for each switchable check, and `enabled` is the state the check acts on, start options counted. A row for every check, and the value of the file alone, were the other options.
2. [DEC-STCHK-0002](decisions/DEC-STCHK-0002-the-startup-checks-table-has-no-switch.md), 2026-12-07: the table has no switch and is not held back until every node has it.
3. [DEC-STCHK-0003](decisions/DEC-STCHK-0003-the-startup-checks-table-stays-at-normal-risk.md), 2026-12-07: the work stays at Normal risk, with the three faults that the class table rates Critical named in the Risk row and in problems 1 to 3, each with its test. Critical risk was the other option.

One record of the whole project binds the change: [DEC-GOV-0001](../../decisions/DEC-GOV-0001-what-stays-as-apache-cassandra-has-it.md), on what stays as Apache Cassandra has it.

The exceptions the Exceptions row names:

1. **[PRINCIPLE-003](../../process/principles.md#principle-003) and the edge of [PRINCIPLE-089](../../process/principles.md#principle-089).** Both let only a feature that is held back until every node has it add a definition to a keyspace that Apache Cassandra defines in code, and `system_views` is such a keyspace. In their place the table is present on every node of a release that has it, from startup, with no switch and no hold back, for this table only. The reason is the one of DEC-STCHK-0002: the table does no work until it is read, keeps no memory, and nodes share nothing of it. A hold back protects a node from state it cannot read, and the table gives no node such state. The memory pools table, the garbage collectors table and the JVM runtime table took the same exception for the same reason ([DEC-JVMEM-0001](../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0001-jvm-memory-pools-view-has-no-switch.md), the [short record of the garbage collectors table](../172-let-operators-see-a-node-s-jvm-garbage/short-record.md) and [DEC-JVMRT-0003](../JVMRT-jvm-runtime-view/decisions/DEC-JVMRT-0003-the-jvm-runtime-table-has-no-switch.md)), each for its own table only.

## 3. Apache Cassandra behaviour preservation

This statement follows the form of [section 2.8 of the feature spec template](../../process/templates/feature-spec.md#28-feature-class-and-switches), because a fork feature that fits one item has no feature spec.

Feature class: purely additive, because the feature is reachable only through a virtual table that Apache Cassandra does not have.

Not applicable: the feature has no switch, because nothing needs it turned off. It does no work until the table is read, it keeps no memory, and nodes share nothing of it (DEC-STCHK-0002, [PRINCIPLE-016](../../process/principles.md#principle-016)).

No departures from stock.

What an application sees from Apache Cassandra is unchanged. A statement on `system_views.startup_checks` is one that Apache Cassandra refuses only because it does not have the table ([PRINCIPLE-005](../../process/principles.md#principle-005)). The surfaces of Apache Cassandra that list the tables a node holds show one more table of `system_views`: the tables `system_virtual_schema.tables` and `system_virtual_schema.columns`, `DESCRIBE`, and the schema metadata a driver reads from those tables. The edge of [PRINCIPLE-002](../../process/principles.md#principle-002) says that such a surface shows what the project adds and that this is no difference to record. The delta entry still names it, as the entries of the two JVM tables do.

What an operator sees from the startup checks is unchanged too. The change edits two of them, as the next section says, and keeps for each what it decides, when it runs, what it refuses and what it logs (REQ-STCHK-015 to REQ-STCHK-018). No stock log line changes ([PRINCIPLE-008](../../process/principles.md#principle-008)): the line at WARN that the data centre check and the rack check write for a deprecated start option stays in the method that runs the check, so a node writes it once at its start as before, and a read of the table does not write it.

No code default of a class of Apache Cassandra changes. No setting is added. The feature is present from the first release of the line that holds it. It does no work without being asked and adds nothing nodes share, so the edge of [PRINCIPLE-018](../../process/principles.md#principle-018) does not turn it off on a line whose first release is already out. The feature is built in this one item, so the item that adds the hook delivers the table whole, with its tests and its documentation ([PRINCIPLE-020](../../process/principles.md#principle-020)).

### Apache Cassandra hook points

There is no feature spec for a one-item feature, so the edits to files of Apache Cassandra are listed here. One file imports code of the project, and two are edited so that the table can call the decision of a check in place of a copy of it ([PRINCIPLE-010](../../process/principles.md#principle-010), which asks that a refactor of stock code is named in the design record and approved with it). One delta entry, `docs/delta/startup-checks-view.md`, with its row in the index of `docs/delta/README.md`, records all three (REQ-STCHK-027).

1. `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java`, the hook: one import of `org.chronitondb.virtual.StartupChecksTable`, and one line in the list of the constructor, `.add(new StartupChecksTable(VIRTUAL_VIEWS))`, after the line of the garbage collectors table at line 61. A table is in `system_views` only when it is in that list, so the table needs this hook. Every table of Apache Cassandra stays in the list as it was.
2. `src/java/org/apache/cassandra/service/StartupChecks.java`, a refactor. Today the method `execute` of `StartupChecks.checkDatacenter` reads the value of the options at line 741 and, where `cassandra.ignore_dc` is present, writes the line at WARN at lines 744 to 746 and replaces the value at line 747. The change adds the public static method `StartupChecks.isDatacenterCheckEnabled(StartupChecksOptions)`. It holds the statements of lines 741, 742 and 747 in their order and no other, with the constant `check_dc` in the place of the call `getStartupCheckType()`, which returns that constant for this check: it reads the value of the options for `check_dc`, replaces it where the property is present, and returns it. It writes no log line. `execute` then takes its value `enabled` from that method, and keeps the line at WARN under the condition it has today, that the property is present. The rest of `execute`, lines 748 to 761, is not edited. `StartupChecks.isRackCheckEnabled(StartupChecksOptions)` is made the same way from lines 778, 779 and 784 of `StartupChecks.checkRack`, for `check_rack` and `cassandra.ignore_rack`. Needed by DEC-STCHK-0001: the two decisions stand inside the methods that run the checks, where no other code can call them, so without the two methods the table would hold a copy of each.
3. `src/java/org/apache/cassandra/service/FileSystemOwnershipCheck.java`, one word: the constructor with no argument, at line 100, becomes public. It stores a supplier of the directories of the node and calls nothing, so building an object of the class reads no file and no setting. Needed by DEC-STCHK-0001: `FileSystemOwnershipCheck.isEnabled` is a method of an object, and the table, which lies in another package, can build no object of the class today. The constructor at line 109 and every method stay as they are.

The node builds its own object of the ownership check at `CassandraDaemon.CassandraDaemon`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:217`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, at line 220, with the same constructor, and the line holds no class that extends `FileSystemOwnershipCheck` or `CassandraDaemon`. So the object a read builds decides as the node's own does.

## 4. Prior art reviewed

The three sources are kept apart. Our line is ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`. Its base is Apache Cassandra cassandra-5.0 at `76550e931481`. Apache Cassandra now is cassandra-5.0 at `8b14f118b152`, cassandra-6.0 at `508962bb0b72` and trunk at `51b08ca49eb8`, the heads of those branches on 2026-12-07.

Nine files of Apache Cassandra are cited for the line in the points below: `StartupChecks.java`, `StartupCheck.java`, `StartupChecksOptions.java`, `FileSystemOwnershipCheck.java`, `DataResurrectionCheck.java`, `CassandraDaemon.java`, `DatabaseDescriptor.java`, `Config.java` and `SettingsTable.java`. Our line does not change any of them against its base: `git diff 76550e931481 b2a7c9e5d527` is empty for each. The first six and `SettingsTable.java` were also compared with Apache Cassandra cassandra-5.0 at `8b14f118b152` and are the same there, byte for byte. `DatabaseDescriptor.java` and `Config.java` were not read at that commit. So where a point gives one citation for the line, the base has the same code at the same lines, and for those seven files Apache Cassandra cassandra-5.0 now has it too. Among the files of Apache Cassandra that this record cites, only `SystemViewsKeyspace.java` differs between our line and its base, by the four lines of the two JVM tables of the line. Where another section cites a file of Apache Cassandra, it says there what was read of Apache Cassandra now.

1. **The checks a node runs.** `StartupChecks.DEFAULT_TESTS`, `src/java/org/apache/cassandra/service/StartupChecks.java:135`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, lists 18 checks. `CassandraDaemon.CassandraDaemon`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:217`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, adds `FileSystemOwnershipCheck` to them at line 220, which makes 19. `StartupChecks.verify`, `src/java/org/apache/cassandra/service/StartupChecks.java:176`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, runs each of them once when the node starts. The list is a private field, and the line has no method that returns it.
2. **Which checks can be switched.** `StartupChecks.StartupCheckType`, `src/java/org/apache/cassandra/service/StartupChecks.java:106`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, has five constants: `non_configurable_check`, `check_filesystem_ownership`, `check_dc`, `check_rack` and `check_data_resurrection`. The second and the fifth are marked as off by default. `StartupCheck.getStartupCheckType`, `src/java/org/apache/cassandra/service/StartupCheck.java:54`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, returns `non_configurable_check` unless a check overrides it, and four checks override it. So four checks are switchable and 15 always run. The 15 have no name that an operator sees on this line: each is a Java field, such as `checkJemalloc`.
3. **How the file decides.** `Config.startup_checks`, `src/java/org/apache/cassandra/config/Config.java:960`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, holds what `cassandra.yaml` names under `startup_checks`, keyed by the constants of point 2. `DatabaseDescriptor.applyStartupChecks`, `src/java/org/apache/cassandra/config/DatabaseDescriptor.java:1148`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, builds the node's `StartupChecksOptions` from it. `StartupChecksOptions.apply`, `src/java/org/apache/cassandra/config/StartupChecksOptions.java:81`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, gives every constant a value for `enabled`: the value of the file where the file has one, and the default of the constant otherwise. `StartupChecksOptions.isEnabled`, `src/java/org/apache/cassandra/config/StartupChecksOptions.java:66`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, returns it.
4. **Three start options override the file.** `StartupChecks.checkDatacenter`, `src/java/org/apache/cassandra/service/StartupChecks.java:736`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, reads the value of point 3 at line 741 and replaces it at lines 742 to 747 when the start option `cassandra.ignore_dc` is present. `StartupChecks.checkRack`, `src/java/org/apache/cassandra/service/StartupChecks.java:773`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, does the same for `cassandra.ignore_rack` at lines 778 to 784. Both decisions stand inside the method that runs the check, and no other code can call them. `FileSystemOwnershipCheck.isEnabled`, `src/java/org/apache/cassandra/service/FileSystemOwnershipCheck.java:276`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, lets the start option `cassandra.enable_fs_ownership_check` replace the value of point 3. That method is public, but the two constructors of its class, at lines 100 and 109, are visible in their own package only. `DataResurrectionCheck.execute`, `src/java/org/apache/cassandra/service/DataResurrectionCheck.java:167`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, reads the value of point 3 alone.
5. **What CQL shows today.** `SettingsTable.getValue`, `src/java/org/apache/cassandra/db/virtual/SettingsTable.java:97`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, prints the field of point 3 as the value of the row `startup_checks` of `system_views.settings`. Apache Cassandra's own test shows the form: `SettingsTableTest.testStartupChecksWithEnumKeys`, `test/unit/org/apache/cassandra/db/virtual/SettingsTableTest.java:180`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, expects `{check_data_resurrection={enabled=true}}` at line 186. The row is right for what the file names. It is wrong for this problem in two ways: a check that the file does not name is not in it, and it does not change when a start option of point 4 overrides the file. A start option that is set shows as a row of `system_views.system_properties`: `SystemPropertiesTable.isCassandraRelevant`, `src/java/org/apache/cassandra/db/virtual/SystemPropertiesTable.java:74`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, lets through every property whose name starts with `cassandra.`. So an operator can already read the inputs of a decision from CQL in two tables, and still has to know the default of each check and how each start option replaces the file. `SystemPropertiesTable.java` is the same in the base of the line and was not read in Apache Cassandra now.
6. **No table of the startup checks.** `SystemViewsKeyspace.SystemViewsKeyspace`, `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java:32`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`: the list of the tables of `system_views` holds none for the startup checks. Nor does it in the base, `SystemViewsKeyspace.SystemViewsKeyspace`, `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java:30`, Apache Cassandra cassandra-5.0 at `76550e931481`, in Apache Cassandra 5.0 now, `SystemViewsKeyspace.SystemViewsKeyspace`, `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java:30`, Apache Cassandra cassandra-5.0 at `8b14f118b152`, or in Apache Cassandra 6.0 and trunk: `SystemViewsKeyspace.SystemViewsKeyspace`, `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java:33`, Apache Cassandra cassandra-6.0 at `508962bb0b72`, and the same line in Apache Cassandra trunk at `51b08ca49eb8`. The folder `src/java/org/apache/cassandra/db/virtual` holds no file with "startup" or "check" in its name at either of those two commits.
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

Each user visible choice, with what it matches ([PRINCIPLE-059](../../process/principles.md#principle-059)):

1. **A virtual table in `system_views`.** Decided in DEC-STCHK-0001. It matches Apache Cassandra, which shows the state of a node in the tables of that keyspace, and the JVM tables of the line. A new table was chosen because no table of the line fits a new column for these values: the row `startup_checks` of `system_views.settings` is one text value that prints the entries of the file, and a change to it would change a table of Apache Cassandra for every reader ([PRINCIPLE-054](../../process/principles.md#principle-054)).
2. **The name `startup_checks`.** Decided in DEC-STCHK-0001. It is the key under which `cassandra.yaml` holds the checks, so an operator who knows the file knows the table. The name holds neither "cassandra" nor "axon" ([PRINCIPLE-079](../../process/principles.md#principle-079)).
3. **The columns and the rows.** Decided in DEC-STCHK-0001. `name` as the partition key of type `text` matches the garbage collectors table and the memory pools table of the line. `enabled` is the key that each entry under `startup_checks` has in the file, and its type `boolean` is what that key holds. The `name` of a row is the key of the check in the file, so a row of the table and an entry of the file carry the same name.
4. **The state a check acts on, not the value of the file.** Decided in DEC-STCHK-0001. It differs on purpose from the row `startup_checks` of `system_views.settings`, which shows the file: a start option can make a node skip a check that the file turns on, and a table that showed the file would then be wrong about the node ([PRINCIPLE-030](../../process/principles.md#principle-030)). The settings row stays as it is.
5. **No switch.** Decided in DEC-STCHK-0002. It matches what was decided for the three JVM tables.
6. **A read that fails.** REQ-STCHK-010: the table catches nothing, so what a call throws goes to Apache Cassandra's own handling of a failed request, and the client gets a server error and no part of the rows. That is what [PRINCIPLE-030](../../process/principles.md#principle-030) asks of an answer, and it matches the three JVM tables ([DEC-JVMEM-0010](../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0010-the-view-catches-nothing-a-call-to-the-jvm-throws.md), which was made for the memory pools table only). No case is known in which one of the calls throws on a node: section 8 says why. The maintainers confirm this for the table by merging this record.
7. **A grant on the table after moving back.** The reference page names the step, as the pages of the JVM tables do, and the permission code of Apache Cassandra is unchanged. It matches [DEC-JVMEM-0006](../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0006-a-grant-left-on-the-view-is-documented.md), which was made for the memory pools table only. The maintainers confirm it for this table by merging this record.
8. **The closest comparable system.** PostgreSQL has the view `pg_settings`, which shows each setting with the value in force and where that value came from (point 11 of section 4, unverified). The table matches it in showing the value in force. It has no column for where the value came from, because DEC-STCHK-0001 chose two columns.

Details of form that this item settled because Apache Cassandra's convention or an existing file of the line leaves little choice ([PRINCIPLE-057](../../process/principles.md#principle-057)). The maintainers' merge confirms them:

1. The class name `StartupChecksTable`, after `JvmMemoryPoolsTable` and `JvmGarbageCollectorsTable`.
2. The file name of the reference page, `startup-checks.md`, after `jvm-memory-pools.md` and `jvm-garbage-collectors.md`.
3. The entries in `NEWS-chronitondb.txt` follow those of the two JVM tables, in the sections for new features, upgrading and moving back.
4. The example on the reference page shows the rows in the order `cqlsh` prints them, which is the order of their names.
5. The reference page points to the page of the memory pools table for what holds for both tables alike: what the node answers and logs for a failed read, and what a grant left behind does.
6. The title of the delta entry, `Startup checks view in system_views`, after the entries of the two JVM tables.
7. The reference page carries the paragraph on the key words of BCP 14 and writes the step for moving back with `MUST`, as the pages of the two JVM tables do. The line of the page that carries the key word names REQ-STCHK-025, the requirement it states.
8. The names of the two new methods in `StartupChecks.java`, `isDatacenterCheckEnabled` and `isRackCheckEnabled`, after `FileSystemOwnershipCheck.isEnabled`. No user and no operator sees them.

## 6. Quality requirements

| ISO/IEC 25010 characteristic | Line | Requirements, or the reason it does not apply |
|---|---|---|
| Performance efficiency | On a request path, or a background path that competes with requests, the fastest correct design known, argued by its mechanism and proved by comparing benchmarks | Does not apply, because the change touches no such path. Section 7 says why a read of the table is none and why the edit to the two checks is none. |
| Performance efficiency | Memory of a feature that adds work to a shared path bounded on every node role that does the work | Does not apply, because the feature adds no work to a shared path. REQ-STCHK-007 keeps the table from holding a value between reads. |
| Reliability | A feature that adds work to a shared path cannot starve the rest of the node: threads and work per operation bounded, load shed, run time limited and a way for an operator to turn it off, each bound settable by an operator and visible in a metric, on every node role that does the work | Does not apply, because the feature adds no work to a shared path: REQ-STCHK-008, and the Isolation levers of section 7. |
| Reliability | Automatic behaviour that changes results, cost or plan opt in, a fallback allowed by an option on the schema object and turned off by a node control that always wins, each use counted and logged without flooding | Does not apply, because the feature does nothing by itself and has no fallback. |
| Reliability | A TLA+ model where the maintainers asked for one, or one line on why the design needs none | The design needs none: see the line under this table. |
| Compatibility | An application behaves as it did on Apache Cassandra, a change to what it sees from a stock feature is behind a switch that is off by default, and a user can move back to Apache Cassandra by the release's steps, with everything the feature writes to shared state removable by a named step | Section 3 says why what an application sees from Apache Cassandra is unchanged, and REQ-STCHK-013 and REQ-STCHK-014 keep the other tables of `system_views`. REQ-STCHK-023, REQ-STCHK-024 and REQ-STCHK-025 for the step for moving back. The feature writes nothing to shared state. |
| Compatibility | What operators see stays as stock where that is reasonable, and each difference is recorded in the delta register and the release notes | REQ-STCHK-013, REQ-STCHK-014 and REQ-STCHK-026, and REQ-STCHK-015 to REQ-STCHK-018 for the two edited checks. The three edited files have their delta entry (REQ-STCHK-027), and `NEWS-chronitondb.txt` names the table. |
| Compatibility | Stock behaviour unchanged with the feature off | Does not apply as written, because the feature has no switch. A feature with no switch counts as off when nothing uses it ([PRINCIPLE-020](../../process/principles.md#principle-020)): REQ-STCHK-008, REQ-STCHK-013 and REQ-STCHK-014, REQ-STCHK-015 to REQ-STCHK-018 for the two edited checks, and the suites of section 14 run unchanged. |
| Compatibility | Mixed-version cluster, upgrade and rollback (see the Compatibility section) | REQ-STCHK-022, REQ-STCHK-023 and section 9. |
| Functional suitability | A feature adds no dependence on topology: statement validity and the rows returned for the same data at a consistency level that can be met are the same at any replication factor, data centre count and replica count, and where Apache Cassandra depends on topology the feature matches it | REQ-STCHK-006: each node answers from its own options and no replica takes part, so no replication factor and no data centre has a part in the answer. The data centre check and the rack check read the topology of the node as they do today, and the change adds nothing to that. |
| Flexibility | Data dependent settings on the schema object that owns the data, any configured default resolved and stored when the object is created, and a lever over several objects in one of the global, include and exclude modes | Does not apply, because the feature has no setting. |
| Interaction capability | A runtime command changes the in-memory value only, the node's configuration at startup holds the starting value | Does not apply, because the feature has no command and no setting. |
| Interaction capability | A refusal on a coordinator names what the user or operator can change to lift it, where there is such a thing | REQ-STCHK-012. The feature adds no refusal of its own: a write, a truncation and a read without a grant are refused by Apache Cassandra with its own texts. |
| Maintainability | Observability: metrics, traces and diagnostics as a gate item | Section 8. The change adds no runtime behaviour beyond a read of the table. |
| Security | Threat model answered (see the Threat model section) | Section 10, REQ-STCHK-011 and REQ-STCHK-012. |
| Safety | Any risk of data loss or corruption named, with its mitigation | The table reads no data file and writes nothing. The edit to the data centre check and the rack check could let a node start in a changed data centre or rack if it were wrong, which problem 1 names: REQ-STCHK-015 and REQ-STCHK-017 with their test. |

A TLA+ model is not needed ([PRINCIPLE-068](../../process/principles.md#principle-068)): the design has no ordering, no concurrency and no shared state of its own. Each read asks code of Apache Cassandra for four values and keeps nothing, on one node, with no file and no message.

## 7. Performance

### Hot path statement

The change touches no request path of [PRINCIPLE-050](../../process/principles.md#principle-050), and no background path that competes with requests.

1. **The table.** Its code runs only when a statement reads the table, on the node that receives the statement: `PartitionRangeReadCommand.VirtualTablePartitionRangeReadCommand.execute`, `src/java/org/apache/cassandra/db/PartitionRangeReadCommand.java:547`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, and for a read by key `SinglePartitionReadCommand.VirtualTableSinglePartitionReadCommand.execute`, `src/java/org/apache/cassandra/db/SinglePartitionReadCommand.java:1407`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`. Both answer on that node with no message to a replica. The base of the line has both at the same lines. They were not read in Apache Cassandra now.
2. **The two edited checks.** Each runs once when a node starts, before the node serves a request: `CassandraDaemon.setup`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:229`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, runs the checks at line 258. The edit adds one call of a static method and one more read of a system property to each.

The cost of a read of the table grows neither with the data a node holds nor with the traffic it serves. This is the reasoning of [DEC-JVMEM-0011](../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0011-a-read-of-the-view-is-no-request-path.md) for the memory pools table, which was made for that table only. The Touches row of this record names no request path on the same facts, and the maintainers confirm that by merging this record.

### Expected cost

| Path | Metric | Apache Cassandra today | Expected with the change | Why (mechanism) |
|---|---|---|---|---|
| One read of the table, of all rows or by a key | Rows built and values read | No such table | One row for each switchable check, four today, each from one lookup in the options of the node and at most two reads of a system property | `data` walks the constants of the enum, and each decision reads an `EnumMap` and a system property |
| Every other statement | Work added | None | None | The table code runs only in a read of the table |
| Node startup, the virtual tables | Objects built | The tables of `system_views` | One more table object | The constructor builds the table's metadata and calls no check |
| Node startup, the data centre check and the rack check | Work | One lookup in the options and one or two reads of a system property each | One call of a static method and one read of a system property more, each | `execute` reads whether the property is present for its line at WARN, and the new method reads it again |
| One statement that is fetched in pages | Reads | No such table | The reads of the statement again for each page | Each page runs the read of the statement again |

A read is one run of the code that builds the rows. One statement can be more than one read: a statement that names keys makes one read for each different key, and a statement that is fetched in pages makes its reads again for each page. `AbstractQueryPager.fetchPage`, `src/java/org/apache/cassandra/service/pager/AbstractQueryPager.java:63`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, builds the read of the next page at line 70 and runs it at line 76. So the bound of the table's work is one set of rows built for each read, and a client sets how many reads a statement is by its keys and its page size. The reference page of the memory pools table lists the cases in which one statement is more than one read, which hold for this table too, since both answer through the same class of Apache Cassandra. The file is the same in the base of the line and was not read in Apache Cassandra now.

### Isolation levers

The feature adds no work to a shared path ([PRINCIPLE-051](../../process/principles.md#principle-051)). It has no thread, no pool, no cache and no task. A read of the table runs on the thread that serves the statement and does a fixed amount of work: one row for each switchable check.

### Benchmarks that prove it

Does not apply, because the change touches no request path and no background path, so [PRINCIPLE-050](../../process/principles.md#principle-050) asks for no benchmark. The claim that the table does nothing outside a read is proven by a test and not by a timing: REQ-STCHK-008.

| Claim | Benchmark | Command | Pairs | Compared against |
|---|---|---|---|---|
| None | None | None | None | None |

### Regression gate

Does not apply, because no benchmark gates this change.

### Apache Cassandra guard

Two stock paths run code of the change, each once at startup: the one line in `SystemViewsKeyspace`, and the two edited checks ([PRINCIPLE-052](../../process/principles.md#principle-052)). No statement that does not read the table runs code of the change. So no run against stock is planned. What the two checks do is guarded by a test and not by a timing: REQ-STCHK-015 to REQ-STCHK-018.

### What was not measured

The time of one read was not measured, and nor was the time the two edited checks add to a start. Each is a few lookups in memory, and no follow-up issue is planned for either.

## 8. Observability

The change adds no runtime behaviour beyond a read of the table, so it adds no metric, no trace line, no log line, no setting and no command ([PRINCIPLE-033](../../process/principles.md#principle-033)). It has no outcome to count, no limit, no fallback and no background task. An operator sees it work by reading it, and sees it fail by the error of the read and the log entries Apache Cassandra writes for a failed request. The table is itself a surface for operators: it holds state that an operator would otherwise work out from a file, the defaults and the start options, and no user data ([PRINCIPLE-039](../../process/principles.md#principle-039)).

No log line of the change exists, so none carries user data or a secret ([PRINCIPLE-035](../../process/principles.md#principle-035)). A read of the table writes no log line (REQ-STCHK-009): the two new methods of `StartupChecks.java` hold no logging, and `FileSystemOwnershipCheck.isEnabled` holds none. The stock log lines the change's input reaches are those of a failed request, below. The two lines at WARN for a deprecated start option stay where they are and are written once at a start, as section 3 says.

ERROR entries for each failing request. REQ-STCHK-010 lets what a call throws escape to Apache Cassandra's handling of a failed request, which logs an unexpected exception at ERROR. An exception that escapes a statement is caught by the message that carries the statement: `QueryMessage.execute`, `src/java/org/apache/cassandra/transport/messages/QueryMessage.java:102`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, with the catch at line 125 and an ERROR line at 130, and `ExecuteMessage.execute`, `src/java/org/apache/cassandra/transport/messages/ExecuteMessage.java:131`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, with the catch at line 205. `ErrorMessage.fromException`, `src/java/org/apache/cassandra/transport/messages/ErrorMessage.java:437`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, logs an exception that is no request error of Apache Cassandra at ERROR at line 473 and answers with a server error at line 475. So the count of entries for one failed read depends on how the client sent the statement:

1. **A statement sent as text, as `cqlsh` sends it: two entries.** `QueryMessage.execute` logs the exception at line 130, and `ErrorMessage.fromException` logs it again at line 473.
2. **A prepared statement: one entry.** The catch of `ExecuteMessage.execute` logs nothing itself, and `ErrorMessage.fromException` logs the exception at line 473.
3. **An error of the JVM that is no out of memory error: one entry.** It passes both catches, which take exceptions only, and is caught in `Dispatcher.processRequest`, `src/java/org/apache/cassandra/transport/Dispatcher.java:429`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, at line 436. That method passes a handler of the client's channel to `ErrorMessage.fromException`: `ExceptionHandlers.getUnexpectedExceptionHandler`, `src/java/org/apache/cassandra/transport/ExceptionHandlers.java:185`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`. The handler logs the error once, at ERROR at line 271, or at DEBUG at line 191 where the address of the client lies in a subnet that the setting `client_error_reporting_exclusions` lists.

Each entry holds the stack trace. The files are the same in the base of the line and were not read in Apache Cassandra now. [DEC-JVMEM-0010](../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0010-the-view-catches-nothing-a-call-to-the-jvm-throws.md) gives the rest of that handling. [PRINCIPLE-036](../../process/principles.md#principle-036) lets a node log an unexpected server error for each failing request, and asks for this assessment:

1. **Why it is unexpected.** A read calls four methods that read a map in memory and a system property. `StartupChecksOptions.apply` gives every constant a value for `enabled` when the node loads its configuration, so the lookup finds one, and no code of the server changes the map later (section 1). No statement of a client causes a failure. The table has no expected failure that takes this path: a write, a truncation and a read without a grant are refused by Apache Cassandra with request errors that it does not log at ERROR.
2. **What bounds how often it fires.** The entries are logged for a read of a client that fails: at most two for each failed request. So the rate is at most twice the rate at which clients with a grant send reads of the table, a page of a paged statement counted as a request, while the fault lasts. The table adds no other bound, as the JVM tables add none.
3. **What the log holds if it fires on every request.** The class name of what was thrown, its message and its stack trace. They come from code that reads the options of the node and system properties, and hold no user data.

## 9. Compatibility

1. **Surfaces touched.** Virtual tables: one new table of `system_views`. Startup: two checks are edited with no change of what they do. No on-disk format, no message between nodes, no schema table, no gossip state, no setting, no JMX MBean, no metric and no nodetool command changes. No version number that Apache Cassandra owns is touched ([PRINCIPLE-006](../../process/principles.md#principle-006)).
2. **What the change writes to shared state.** Nothing. The definition of the table is built in the memory of each node at startup. It is not written to the schema tables, to a data file or to the commit log, and no node sends it to another. A grant an operator gives on the table by name is a row that Apache Cassandra writes to its auth tables in its own form.
3. **Stored and sent forms.** None. The change stores no form and sends none, so no version is recorded ([PRINCIPLE-084](../../process/principles.md#principle-084)), no reader meets a value another release wrote ([PRINCIPLE-085](../../process/principles.md#principle-085)), no file is read back after a crash ([PRINCIPLE-086](../../process/principles.md#principle-086), [PRINCIPLE-087](../../process/principles.md#principle-087)), and no state is kept when a write is applied ([PRINCIPLE-088](../../process/principles.md#principle-088)).
4. **Mixed-version cluster.** The feature is not held back, by the exception of section 2. A node without the table refuses a read of it with `table startup_checks does not exist`, as it refuses a read of any table it does not have: `Schema.validateTable`, `src/java/org/apache/cassandra/schema/Schema.java:429`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, throws that text at line 440. The base, Apache Cassandra cassandra-5.0 at `76550e931481`, has the same text at the same line, and so have Apache Cassandra 5.0 now, `Schema.validateTable`, `src/java/org/apache/cassandra/schema/Schema.java:429`, Apache Cassandra cassandra-5.0 at `8b14f118b152`, and the release Apache Cassandra 5.0.9, `Schema.validateTable`, `src/java/org/apache/cassandra/schema/Schema.java:429`, Apache Cassandra cassandra-5.0 at `b5f2a54210d5`, the commit of the release tag `cassandra-5.0.9`. The file was not read in Apache Cassandra 6.0 and trunk, and this record states the text for the code of the 5.0 line only. During a rolling upgrade a client sees the rows or the refusal by the node its driver sends the statement to. The surfaces that list the tables a node holds differ in the same way: each node lists what it holds. No state of the table passes between nodes (REQ-STCHK-006, REQ-STCHK-022). The two edited checks decide on each node as before, whatever release its neighbours run, since a check reads nothing of another node.
5. **Upgrade.** No step and no prerequisite. A node holds the table from the moment it runs a release with it. A `cassandra.yaml` and a set of start options that start a node today start it on the change with the same checks on and off (REQ-STCHK-015 and REQ-STCHK-017, [PRINCIPLE-083](../../process/principles.md#principle-083)).
6. **Rollback and moving back to Apache Cassandra.** One step, and only where a grant names the table: before the last node that has the table moves back, an operator lists the grants on the table and revokes every permission of each, as a superuser, on a node that has the table. The table leaves no file, no schema row and no setting behind. The reference page and `NEWS-chronitondb.txt` name the step (REQ-STCHK-023, REQ-STCHK-024), and REQ-STCHK-025 states as whom and to which node an operator sends its two statements. A node without the table refuses a `GRANT` or a `REVOKE` that names it with `Resource <table system_views.startup_checks> doesn't exist`: `PermissionsManagementStatement.validate`, `src/java/org/apache/cassandra/cql3/statements/PermissionsManagementStatement.java:45`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, throws that text at line 58. The base, Apache Cassandra cassandra-5.0 at `76550e931481`, has the same text at the same line, and so have Apache Cassandra 5.0 now, `PermissionsManagementStatement.validate`, `src/java/org/apache/cassandra/cql3/statements/PermissionsManagementStatement.java:45`, Apache Cassandra cassandra-5.0 at `8b14f118b152`, and the release Apache Cassandra 5.0.9, `PermissionsManagementStatement.validate`, `src/java/org/apache/cassandra/cql3/statements/PermissionsManagementStatement.java:45`, Apache Cassandra cassandra-5.0 at `b5f2a54210d5`. So a grant that was not revoked stays as a row of the auth tables until `DROP ROLE` of its role removes it. `StartupChecksUpgradeTest.testGrantLeftOnTheTableAfterMovingBack` shows on nodes of Apache Cassandra 5.0.9 what such a row does. A prepared statement on the table needs no step. A node writes each statement that a client prepares to its own table `system.prepared_statements`, in `QueryProcessor.storePreparedStatement`, `src/java/org/apache/cassandra/cql3/QueryProcessor.java:818`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, at line 833, and prepares each of them again when it starts: `CassandraDaemon.setup`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:229`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, at line 377. A node without the table cannot prepare a statement on the table again. `QueryProcessor.preloadPreparedStatements`, `src/java/org/apache/cassandra/cql3/QueryProcessor.java:171`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, catches the refusal at line 189, logs one WARN for the statement at line 192, which starts with `Prepared statement recreation error, removing statement`, and removes the statement from that table at line 193. The base, Apache Cassandra cassandra-5.0 at `76550e931481`, has the same code at the same lines, and so have Apache Cassandra 5.0 now, `QueryProcessor.preloadPreparedStatements`, `src/java/org/apache/cassandra/cql3/QueryProcessor.java:171`, Apache Cassandra cassandra-5.0 at `8b14f118b152`, and the release Apache Cassandra 5.0.9, `QueryProcessor.preloadPreparedStatements`, `src/java/org/apache/cassandra/cql3/QueryProcessor.java:171`, Apache Cassandra cassandra-5.0 at `b5f2a54210d5`. So a node that moves back logs one WARN at its start for each prepared statement on the table that the preload of that start reaches, and removes that statement. The preload does not reach every stored statement in one case: `SystemKeyspace.loadPreparedStatements`, `src/java/org/apache/cassandra/db/SystemKeyspace.java:1926`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, stops at line 1962, with a WARN of its own at line 1953, once the statements it has prepared are together larger than the threshold it tests at line 1946. A statement on the table that the preload has not reached by then gets no WARN at that start and stays in `system.prepared_statements`. That file is the same in the base of the line and was not read in Apache Cassandra now. The reference page and `NEWS-chronitondb.txt` say so. No planned test reads this.
7. **Runbook entries.** The step of item 6 in `NEWS-chronitondb.txt`, under moving back, with the WARN of item 6 for a prepared statement on the table, and the line on a rolling upgrade under upgrading.
8. **How the feature is removed.** It has no switch and no object that uses it. A release without the table does not have it, and the step of item 6 removes the one thing an operator may have added for it.
9. **Schema state.** The table is a definition the project adds to a keyspace that Apache Cassandra defines in code, on every node. That is the exception to [PRINCIPLE-003](../../process/principles.md#principle-003) and to the edge of [PRINCIPLE-089](../../process/principles.md#principle-089) that section 2 states.
10. **Names.** The table name, the two column names and the name of each row are kept for the whole line once a release ships them ([PRINCIPLE-082](../../process/principles.md#principle-082)). DEC-STCHK-0001 fixed them with that in view. The name of a row is a name of Apache Cassandra, the key of the check in `cassandra.yaml`, and follows that key.
11. **A setting that differs between nodes.** The change adds none. The `startup_checks` of `cassandra.yaml` and the start options are operator controls of Apache Cassandra that may differ from node to node, and the table shows on each node what that node has ([PRINCIPLE-024](../../process/principles.md#principle-024)).
12. **The other lines.** The issue carries the one line label `chronitondb-sandbox`. No other line is changed. An import from Apache Cassandra that brings a table named `startup_checks` into `system_views` would stop a node at startup, which problem 2 names. An import that edits lines 741 to 747 or 778 to 784 of `StartupChecks.java` conflicts with the refactor, and the maintainers decide such a conflict before the import merges ([PRINCIPLE-074](../../process/principles.md#principle-074)). Apache Cassandra 6.0 and trunk have neither the enum nor the two checks (point 7 of section 4), so a 6.0 line needs a design of its own for this table.

## 10. Threat model and security

The one new entry point is a CQL statement on the table ([PRINCIPLE-041](../../process/principles.md#principle-041)). It is a statement of Apache Cassandra on a new table, and the change adds no syntax, no setting, no command, no file and no network listener.

| STRIDE | Answer |
|---|---|
| Spoofing | No new identity and no new way to log in. The statement runs as the role of its connection. |
| Tampering | The table is read only. A plain write reaches `AbstractVirtualTable.apply`, `src/java/org/apache/cassandra/db/virtual/AbstractVirtualTable.java:126`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, which throws at line 128, and a truncation reaches `AbstractVirtualTable.truncate`, at line 132 of the same file, which throws at line 134. Apache Cassandra refuses a write with a timestamp of its own, a write with a time to live and a conditional write to a virtual table earlier, with texts of their own: `ModificationStatement.validate`, `src/java/org/apache/cassandra/cql3/statements/ModificationStatement.java:271`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, at lines 277 to 279. A role without the permission to modify the table gets the unauthorized error before any of these. The change adds no code to these paths (REQ-STCHK-012). A schema statement on the table is refused by Apache Cassandra for the whole keyspace, in `AlterSchemaStatement.execute`, `src/java/org/apache/cassandra/cql3/statements/schema/AlterSchemaStatement.java:107`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, at line 110. No read of the table changes a startup check: the table calls methods that read and set nothing. |
| Repudiation | A read of the table is a statement like any other, so the audit log of Apache Cassandra records it where an operator has turned that log on. The change adds no audit entry. |
| Information disclosure | The rows say which of the switchable checks a node acts on. A role learns nothing about data it cannot read ([PRINCIPLE-045](../../process/principles.md#principle-045)). Who may read the rows is set by the permission check of a table of `system_views`: REQ-STCHK-011. The inputs of the rows are already open to a role with the same grant on `system_views`: the entries of the file in the row `startup_checks` of `system_views.settings`, and each of the three start options that is set as a row of `system_views.system_properties`, since `SystemPropertiesTable.isCassandraRelevant`, `src/java/org/apache/cassandra/db/virtual/SystemPropertiesTable.java:74`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, shows every property whose name starts with `cassandra.`. The table shows none of the other options of a check, such as the ownership token that the settings row holds. |
| Denial of service | A read costs one row for each switchable check, whatever key it names. A statement makes one read for each different key it names and makes its reads again for each page, and each page a client fetches is a request that the client sends ([Expected cost](#expected-cost)). A client with a grant can send statements and fetch pages at the rate it can send any request. |
| Elevation of privilege | The change adds no permission, no new kind of resource and no role. The table is a data resource, as every table is, and a grant can name it (section 9, items 2 and 6). |

1. **Input it parses, and its bound.** None of its own. Apache Cassandra parses the statement. The one value a client supplies for the table is a key in the `WHERE` clause, and the table does not look at it: every read builds the same rows, and Apache Cassandra takes the row of the key from them. So no value of a client sizes the work of a read ([PRINCIPLE-043](../../process/principles.md#principle-043)). What grows with a list of keys is the number of reads, which is Apache Cassandra's own work for each key of a `SELECT` and the same for every table. Apache Cassandra builds the keys of a statement as a sorted set, which holds no key twice: `PartitionKeySingleRestrictionSet.values`, `src/java/org/apache/cassandra/cql3/restrictions/PartitionKeySingleRestrictionSet.java:88`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, takes them from `MultiCBuilder.build`, `src/java/org/apache/cassandra/db/MultiCBuilder.java:173`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, which returns a `NavigableSet`. `SelectStatement.getSliceCommands`, `src/java/org/apache/cassandra/cql3/statements/SelectStatement.java:713`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, checks the number of keys against its guardrail at line 722. That guardrail is off unless an operator sets it: its two thresholds are -1 by default, in the fields `Config.partition_keys_in_select_warn_threshold` and `Config.partition_keys_in_select_fail_threshold`, `src/java/org/apache/cassandra/config/Config.java:880` to `881`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`. The change adds four lookups in memory to each of those reads. These files are the same in the base of the line. They were not read in Apache Cassandra now.
2. **Code loaded by a name a client supplies.** None ([PRINCIPLE-042](../../process/principles.md#principle-042)).
3. **Permissions.** A superuser may read the table. Another role needs `SELECT` on the table or on the keyspace `system_views`. A grant of `SELECT` on all keyspaces does not let a role read it. This is Apache Cassandra's check for a system keyspace: `ClientState.ensurePermission`, `src/java/org/apache/cassandra/service/ClientState.java:475`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, asks at lines 495 to 498 for the permission on the table or on its keyspace and leaves a grant on all keyspaces out, for every keyspace that `SchemaConstants.isSystemKeyspace`, `src/java/org/apache/cassandra/schema/SchemaConstants.java:144`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, names, the virtual keyspaces among them. All of this holds on a node whose authorizer requires authorization. On a node whose authorizer requires none, every client reads the table, as it reads every table: the same method returns at line 477, before any check. That is the default, since `AuthConfig.applyAuth`, `src/java/org/apache/cassandra/auth/AuthConfig.java:41`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, takes `AllowAllAuthorizer` at line 73 where no authorizer is set. The files are the same in the base of the line and were not read in Apache Cassandra now. The tests of REQ-STCHK-011 prove each grant and each refusal for this table, the refusals as negative tests. The check is Apache Cassandra's own, in the statement's authorise step ([PRINCIPLE-090](../../process/principles.md#principle-090)). The change edits no file of that check.
4. **Limits.** The change adds none.
5. **How errors map to client errors.** A write or a truncation: the request error that Apache Cassandra gives that statement on a read only virtual table. A read without a grant: Apache Cassandra's unauthorized error. A call that throws while a read builds the rows: a server error, as section 8 says.

## 11. Dependencies

No new dependency.

## 12. Compliance impact

The table holds which startup checks a node acts on and no user data, so the change makes no copy of user data and nothing has a lifetime to state ([PRINCIPLE-047](../../process/principles.md#principle-047)). It adds no log line, no metric label and no audit event, calls no hash, cipher or random API, stores nothing, and adds no dependency. Access control is that of a table of `system_views` (section 10). Data residency, backups, snapshots, erasure, masking and retention have nothing of the change to cover, since it writes no file. For operators: the feature has no setting, the table shows what `startup_checks` of `cassandra.yaml` and the three start options make each check do, and a role reads the table with `SELECT` on it or on `system_views`.

## 13. Documentation

The change adds or edits these pages, in the pull request of the code ([PRINCIPLE-077](../../process/principles.md#principle-077)):

1. `docs/reference/virtual-tables/startup-checks.md`, new, from the skeleton [page-startup-checks.md](page-startup-checks.md). It names the table `system_views.startup_checks` and the columns `name` and `enabled` with their types and meanings (REQ-STCHK-019). It names the rows `check_data_resurrection`, `check_dc`, `check_filesystem_ownership` and `check_rack`, and for each how its value comes about, with the start options `cassandra.ignore_dc`, `cassandra.ignore_rack` and `cassandra.enable_fs_ownership_check` (REQ-STCHK-020). It lists the checks that always run and have no row (REQ-STCHK-021). It says that the table shows the state a check acts on and that the row `startup_checks` of `system_views.settings` shows the file. It says that an enabled check is one that makes its test, and that this does not say what the test found. It says who may read the table. It gives the error texts `Modification is not supported by table system_views.startup_checks` and `Truncation is not supported by table system_views.startup_checks` (REQ-STCHK-012), and `table startup_checks does not exist` (REQ-STCHK-022). It names the step for moving back (REQ-STCHK-023), and says what a node without the table does at its start with a prepared statement on the table.
2. `NEWS-chronitondb.txt`, edited: one entry under new features, one under upgrading and one under moving back, which names the step (REQ-STCHK-024) and the WARN that a node without the table logs at its start for each prepared statement on the table that the preload of that start reaches.
3. `docs/delta/startup-checks-view.md`, new, and its row in the index of `docs/delta/README.md` (REQ-STCHK-027). It records the hook and the two edited files of the startup checks.

Failure behaviour, as the reference page states it: a read on a node without the table is refused, a write or a truncation is refused, a read without a grant is refused, and a read during which a call throws fails with a server error and returns no row. A node that is down answers nothing, as for any statement, and a node that restarts shows the checks of its new start.

Known limitations. Each node shows its own checks only, and a row does not name the node. So a tool that compares nodes sends the read to each node in turn, and a client whose driver picks the node by itself does not know whose rows it got. The checks that always run have no row. The table shows whether a check makes its test, and not what the test found at the last start: a node that answers has passed every check that refuses a start. The other options of a check, such as the heartbeat file of the data resurrection check, are not in the table.

## 14. Testing

The levels follow [testing.md](../../process/testing.md#test-depth). The change is one a client and an operator can observe, so it is proven through running nodes and, beside that, by unit tests. Every unit test class runs on the options of `test-latest`, and every in-JVM distributed test on the latest configuration, on the Java version of the line.

Nothing of the feature runs across nodes: each node answers from its own options and no replica takes part (REQ-STCHK-006). So a run at replication factor 1 and 3 on the same data and a run across two data centres do not apply, because the table holds no replicated data ([PRINCIPLE-061](../../process/principles.md#principle-061)). The in-JVM cluster tests run on two nodes and read the table on each.

This item adds no scenario, under waiver 1 of [Waivers](#waivers). Every requirement has one row in `ac-coverage.md` that names its JUnit test.

The rows of the surface matrix of [testing.md](../../process/testing.md#test-depth) that apply: CQL through the driver (tests 6 and 7 below), the lists of virtual tables (tests 6 and 10), security (tests 4 and 7), settings and startup (tests 2, 3, 6 and 9: the file at startup, start options, and a restart, with no runtime toggle and no setting of the change's own to refuse a bad value for), and real node processes with `cqlsh` (test 9). Data on disk and messages between nodes do not apply, because the change stores and sends nothing. Concurrency does not apply, because the table shares no state between reads (REQ-STCHK-007).

Merged tests of the project whose expected value changes ([PRINCIPLE-065](../../process/principles.md#principle-065)). Three merged tests pin the complete list of the tables of `system_views`. The old expectation is no longer right in each, because the node now holds one more table and each test fails on any list that differs. Each gains one line and loses none:

1. `JvmMemoryPoolsTableTest.testSystemViewsListsEveryStockTableAndTheView`, `test/unit/org/chronitondb/virtual/JvmMemoryPoolsTableTest.java:207`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, of the class `org.chronitondb.virtual.JvmMemoryPoolsTableTest`: its expected list changes from the stock tables, `jvm_memory_pools` and `jvm_garbage_collectors` to those and `startup_checks`, by the added line `expected.add(StartupChecksTable.TABLE_NAME)` after line 215.
2. `JvmGarbageCollectorsTableTest.testSystemViewsListsEveryEarlierTableAndTheView`, `test/unit/org/chronitondb/virtual/JvmGarbageCollectorsTableTest.java:167`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, of the class `org.chronitondb.virtual.JvmGarbageCollectorsTableTest`: its expected list changes from the tables before the garbage collectors table and that table to those and `startup_checks`, by the added line `expected.add("startup_checks")` after line 174.
3. `JvmViewsDriverTest.expectedSystemViews`, `test/distributed/org/chronitondb/virtual/test/JvmViewsDriverTest.java:349`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, of the class `org.chronitondb.virtual.test.JvmViewsDriverTest`: the set it returns changes from the stock tables and the two JVM tables to those and `startup_checks`, by the added line `expected.add(StartupChecksTable.TABLE_NAME)` after line 353. The assertions that compare with that set are at lines 260 and 296 of the same file, in `JvmViewsStandInBeansTest` at line 175 and in `JvmViewsRestartTest` at line 111. No line of those two other files changes.

The merged design record of the JVM runtime table plans one line at the same three places for its own table, and its code is not on the line yet. Whichever of the two changes merges second keeps both lines, and then one of the two is named in each list after the other.

No other assertion, expected value or error text of a merged test changes. No pre-existing test file of Apache Cassandra changes: no test file and no test data file of Apache Cassandra pins the complete list of the tables of `system_views`, and the change adds no constant to the enum of the checks, so no Pinned listing line stands here.

Merged tests prove REQ-STCHK-013 and REQ-STCHK-014, with the one line each of the three gains. This item adds no further copy of the list.

1. REQ-STCHK-013, the list. `JvmMemoryPoolsTableTest.testSystemViewsListsEveryStockTableAndTheView` and `JvmGarbageCollectorsTableTest.testSystemViewsListsEveryEarlierTableAndTheView` pin the list on a unit test node, and `JvmViewsDriverTest.testEveryOtherTableOfSystemViewsIsListedAndAnswers` pins it through the driver on each node of a cluster. A breach is a table that is missing from the list.
2. REQ-STCHK-014, the reads. `JvmViewsDriverTest.testEveryOtherTableOfSystemViewsIsListedAndAnswers`, `test/distributed/org/chronitondb/virtual/test/JvmViewsDriverTest.java:288`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, reads every table of Apache Cassandra in `system_views` on each node of an in-JVM cluster, in its loop at line 298. `JvmViewsOnTheRealJvmTest.testTheTablesThatNeedTheCidrAuthorizerAnswerBesideBothViews`, `test/distributed/org/chronitondb/virtual/test/JvmViewsOnTheRealJvmTest.java:99`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, reads the two CIDR tables and both JVM tables on each node of an in-JVM cluster. The nodes of both tests go through the startup of the server. A breach is a read that fails.

What each new test reads and what a breach looks like there:

1. `org.chronitondb.virtual.StartupChecksTableTest`, a unit test on a node of `CQLTester` with the native protocol. `testNodeHoldsTheTableAndAnswersARead` starts the node and reads the table through the driver: a breach is a node that does not start or a read that fails (REQ-STCHK-001, problem 2). `testTableHasTheKeyAndTheOneColumn` reads `system_virtual_schema.columns`: a breach is a column that is missing, extra, of another type or of another kind (REQ-STCHK-002). `testReadGivesOneRowForEachSwitchableCheck` reads all rows and compares their names with the constants of the enum: a breach is a missing row, a second row for one name, a row named `non_configurable_check` or any other name (REQ-STCHK-003). `testReadByKeysGivesTheRowsNamed` reads one name, a name that no row has, the empty text, and a list with two names of rows, one of them twice, and a name that no row has: a breach is anything but the one row, no row, no row, and the two rows once each (REQ-STCHK-004). `testNodeWhoseFileNamesNoCheckShowsTheDefaults` reads the rows of the node as it starts with no entry under `startup_checks` and no start option: a breach is anything but `check_dc` and `check_rack` true and the two others false (REQ-STCHK-005). `testWritesAndTruncationAreRefused` sends an insert, an update, a delete and a truncation: a breach is one that is accepted, a write refused with another text than `Modification is not supported by table system_views.startup_checks`, or a truncation refused with another text than `Truncation is not supported by table system_views.startup_checks` (REQ-STCHK-012, problem 7).
2. `org.chronitondb.virtual.StartupChecksRowsTest`, a unit test on a node of `CQLTester`, which reads the rows from an object of the table class. It sets the inputs through code the line has: the value `enabled` of a check through `StartupChecksOptions.set` on the options of the node, and a start option as a system property. It puts each input back after each test. `testEachRowShowsTheDecisionOfItsCheck` runs, for each of the four rows, every combination of a value of the options and a value of the start option of that row. The values of the options are the booleans true and false, the texts `true`, `TRUE` and `false`, and a text that is no boolean. The values of a start option are absent, `true`, `TRUE`, `false`, the empty text and a text that is no boolean. The expected value of each combination is written out in the test from the table of section 1, and is not taken from a call of the code under test: a breach is a row that differs from it, or one of the three other rows that changes with an input of this row (REQ-STCHK-005, problem 3). `testEachRowAgreesWithWhatItsCheckDoes` runs the check itself for the same combinations and compares: the data centre check and the rack check with a stored value that differs from the snitch's, which throw exactly when the check makes its test, and the ownership check with no ownership token given, which throws exactly when it makes its test. A breach is a row that says true where the check returned without its test, or false where it threw (REQ-STCHK-005, problem 3). `testSecondReadTakesTheInputsOfTheSecondRead` changes a value of the options and a start option between two reads: a breach is a second read that shows the first values (REQ-STCHK-007). `testReadWritesNoLogLine` reads the table with all three start options present and collects every log event of the node during the reads: a breach is any event from the table class, from `StartupChecks` or from `FileSystemOwnershipCheck` (REQ-STCHK-009, problem 6). `testReadPassesOnWhatACallThrows` sets the value `enabled` of one check to null through `StartupChecksOptions.set`, which makes `StartupChecksOptions.isEnabled` throw for that check, and reads all rows and each of the three other rows by its key: a breach is a read that returns a row, or that throws another object than the one the call threw (REQ-STCHK-010). This is the one injected failure of the plan, since a node gives every check a value. `testBuildingTheTableCallsNoCheck` builds the table while that value is null: a breach is a constructor that throws (REQ-STCHK-001, problem 2). `testNoThreadAndNoTaskWhileNoReadRuns` makes the three checks that the test of the garbage collectors table makes, from `JvmGarbageCollectorsRowsTest.assertNoThreadOfTheView`, `test/unit/org/chronitondb/virtual/JvmGarbageCollectorsRowsTest.java:220`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, on: no thread of the JVM runs code of the table class, reads made in a thread group of their own leave no thread in that group, and the class file of the table names none of the classes of a fixed list that start a thread or schedule a task. A breach is any of the three (REQ-STCHK-008, problem 10). `testTheTableKnowsEveryCheckAnOperatorCanSwitch` compares the constants of `StartupChecks.StartupCheckType` with a list the test holds, the five constants of today: a breach is a constant that the list does not hold. It belongs to no requirement and guards problem 4: a change that adds a constant fails it, and the one who adds the constant then says in the test how the new check decides, and in the table where that is not the value of the options.
3. `org.chronitondb.virtual.DatacenterAndRackCheckTest`, a unit test on a node of `CQLTester`, which runs the two edited checks themselves, through `StartupChecks.checkDatacenter` and `StartupChecks.checkRack`. It calls only code the line has today, so it runs on the line before the edit as well, and the pull request of the code says that it passed there. `testDatacenterCheckEndsAsBefore` runs the check for every combination of a value of the options, true or false, a value of `cassandra.ignore_dc` from the list of test 2, and a stored data centre that is absent, the same as the snitch's or another: a breach is a run that throws where the base does not, that does not throw where the base does, or that throws a `StartupException` with another return code than `StartupException.ERR_WRONG_CONFIG` or another message than the one of the base, which section 1 gives (REQ-STCHK-015, problem 1). `testDatacenterCheckWritesTheSameLogLines` collects the log events of each of those runs: a breach is a run with the start option present that does not write the one line at WARN of section 1 exactly once, or any other line of `StartupChecks` in any run (REQ-STCHK-016). `testRackCheckEndsAsBefore` and `testRackCheckWritesTheSameLogLines` do the same for the rack, with `cassandra.ignore_rack` (REQ-STCHK-017, REQ-STCHK-018, problem 1). The test writes the stored value to `system.local` and puts it back after each test.
4. `org.chronitondb.virtual.StartupChecksPermissionsTest`, a unit test on a node with authentication and authorisation on. `testReadNeedsTheGrantsOfATableOfSystemViews`: a breach is a role that reads the table with no grant, with a grant on all keyspaces or with a grant on another table of `system_views`, or a role that cannot read it with a grant on the table or on `system_views` (REQ-STCHK-011, problem 7).
5. `org.chronitondb.virtual.StartupChecksPageTest`, a unit test that reads the reference page, `NEWS-chronitondb.txt` and the delta entry as text from the project root, and the columns and rows from a node. `testPageNamesTheTableAndEachColumnWithItsTypeAndMeaning`: a breach is a column of the node that the page does not name with its type, a column of the page that the node does not have, or a column whose meaning on the page is empty (REQ-STCHK-019, problem 8). `testPageNamesEachRowAndEachStartOption`: a breach is a row of the node that the section Rows of the page does not name, a row of the page that the node does not have, or a page without one of the texts `cassandra.ignore_dc`, `cassandra.ignore_rack` and `cassandra.enable_fs_ownership_check` (REQ-STCHK-020, problem 8). `testPageListsEachCheckThatAlwaysRuns` counts the checks of the node's default list whose type is `non_configurable_check` and the entries of the list in the page's section on the checks that always run: a breach is two counts that differ (REQ-STCHK-021, problem 5). The line has no method that returns the list of the checks, so the test builds a `StartupChecks` with its default checks and reads its private field `preFlightChecks` by reflection. `testExampleStatementsRunAndTheSampleShowsTheColumnsInTheirOrder` takes each `SELECT` statement of the page's Example section, runs it on the node, and compares the header and the row names of the sample with a read on the node: a breach is a count of statements other than two, a statement that the node refuses, or a sample with other columns, another order or other row names than the read (problem 8). `testPageSaysWhatANodeWithoutTheTableAnswers`: a breach is a page without the text `table startup_checks does not exist` (REQ-STCHK-022). `testPageNamesTheStepForMovingBack` and `testNewsNamesTheStepForMovingBack`: a breach is a file without the texts `LIST ALL PERMISSIONS ON system_views.startup_checks NORECURSIVE` and `REVOKE ALL PERMISSIONS ON system_views.startup_checks FROM` (REQ-STCHK-023, REQ-STCHK-024, problem 9). `testPageSaysAsWhomAndWhereTheStepIsSent`: a breach is a page whose line with the key word `MUST` does not hold the texts `superuser` and `a node that has the table` (REQ-STCHK-025). `testDeltaEntryNamesTheEditedFilesAndTheListing`: a breach is a delta entry without `SystemViewsKeyspace.java`, `StartupChecks.java`, `FileSystemOwnershipCheck.java`, `StartupChecksTable` or `system_virtual_schema.tables` (REQ-STCHK-027).
6. `org.chronitondb.virtual.test.StartupChecksNodesTest`, an in-JVM distributed test on two nodes, through the Java driver, each session bound to one node. Node 1 starts with no entry under `startup_checks`. Node 2 starts with `check_rack` set to `enabled: false`, `check_data_resurrection` set to `enabled: true` and an entry `check_dc` with no key `enabled`. The nodes of an in-JVM cluster run their startup checks: `Instance.startup`, `test/distributed/org/apache/cassandra/distributed/impl/Instance.java:581`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, at line 628. `testEachNodeAnswersThroughTheDriver` reads the table on each node, as a simple and as a prepared statement and with a page size of one, and reads `DESCRIBE` and the driver's schema metadata: a breach is a node that does not answer, a row that is missing or twice in the pages, or a definition that differs between the nodes (REQ-STCHK-001, REQ-STCHK-002, REQ-STCHK-003). `testEachNodeShowsTheChecksOfItsOwnFile`: a breach is a node 1 that shows anything but the defaults, or a node 2 that shows anything but `check_data_resurrection` true, `check_dc` true, `check_filesystem_ownership` false and `check_rack` false (REQ-STCHK-005, REQ-STCHK-006, problem 3). `testRestartedNodeShowsTheFileOfItsNewStart` stops node 2, takes its entry `check_rack` out and starts it again: a breach is a node 2 that still shows `check_rack` false, or a node 1 whose rows changed (REQ-STCHK-006, REQ-STCHK-007). The nodes of an in-JVM cluster share the system properties of one JVM, so this test sets none, and the Python test below proves the start options on real processes.
7. `org.chronitondb.virtual.test.StartupChecksAuthTest`, an in-JVM distributed test on two nodes with `PasswordAuthenticator` and `CassandraAuthorizer`. `testGrantsAndRefusalsOnEachNode`: a breach is the same as in test 4, on either node, or a `GRANT` or a `REVOKE` on the table by name that fails (REQ-STCHK-011, problem 7). `testTheStepForMovingBackRemovesEveryGrantOnTheTable` creates a role, grants it `SELECT` on the table and runs the two statements of the step as a superuser, the `REVOKE` with the name of that role: a breach is a listing that does not show the role before the `REVOKE`, a statement that fails, or a listing that still shows the role after it (REQ-STCHK-023, REQ-STCHK-025, problem 9).
8. `org.chronitondb.virtual.upgrade.StartupChecksUpgradeTest`, an in-JVM upgrade test on two nodes with `PasswordAuthenticator` and `CassandraAuthorizer`, from Apache Cassandra 5.0.9, the release that `tools/chronitondb/upgrade-source.txt` pins and `JvmViewsUpgradeTest` starts from, to the change and back. Node 2 keeps one `cassandra.yaml` through the test, with `check_rack` set to `enabled: false`. `testTableOnEachNodeThroughUpgradeAndRollback`: a breach is a node of 5.0.9 that answers a read of the table with anything but `table startup_checks does not exist`, a node of the change that does not start on the file it started 5.0.9 with or does not show the rows of that file, a mixed cluster that fails a read or a write of a user table, or a row of a user table that is not read back after the rollback (REQ-STCHK-022, problems 1 and 8). `testGrantLeftOnTheTableAfterMovingBack` grants a role `SELECT` on the table and on a user table while every node runs the change, and moves every node back with the grant in place: a breach is a node of 5.0.9 that does not start, a role that cannot log in or cannot read the user table, a listing of the role's permissions without the row of the table, a `REVOKE` that names the table and answers anything but `Resource <table system_views.startup_checks> doesn't exist`, or a row that `DROP ROLE` leaves behind (problem 9).
9. `test/distributed/org/chronitondb/virtual/python/startup_checks_test.py`, a Python distributed test on two real node processes on one host, which [testing.md](../../process/testing.md#test-depth) asks for where `cqlsh` and real processes are concerned. It is no class, so it stands in no list below, and the Planned file list names it. It runs with the line's other Python distributed tests, on Apache Cassandra's cassandra-dtest and ccm, in the developer's and the tester's test runs. `test_cqlsh_reads_and_describes_the_table_on_each_node`: a breach is a `cqlsh` read or a `DESCRIBE` that fails on a node. `test_each_node_process_shows_its_own_start_options` starts node 1 with `-Dcassandra.ignore_rack=true` and node 2 with `-Dcassandra.ignore_dc` with no value and with `check_dc` set to `enabled: false` in its file: a breach is a node 1 that shows `check_rack` true or `check_dc` false, or a node 2 that shows `check_dc` false or `check_rack` false (acceptance criterion 2, REQ-STCHK-005, REQ-STCHK-006, problem 3). `test_a_node_in_a_changed_rack_starts_only_where_the_table_says_the_check_is_off` stops node 1, changes the rack its snitch reports, and starts it once with `-Dcassandra.ignore_rack=true` and once without: a breach is a node that does not start with the option, a node that starts with the option and shows `check_rack` true, a node that starts without the option, or a start without the option whose log lacks the line that starts with `Cannot start node if snitch's rack` (REQ-STCHK-017, problem 1). `test_a_restarted_node_shows_the_options_of_its_new_start` restarts node 2 with no start option: a breach is a node 2 that still shows `check_dc` true (REQ-STCHK-007).
10. The three merged tests named above, with the one line each gains.

The edge cases of the requirements, each with its test: no entry in the file and an entry with no key `enabled` (tests 1 and 6), a value that is no boolean and a start option with no value (tests 2 and 9), a key that no row has, the empty key and a key named twice (test 1), a page size smaller than the number of rows (test 6), a restart (tests 6 and 9), and a failure of a call (test 2). A node that is down answers nothing and has no test of its own. A large input cannot occur, because a read takes nothing from the statement but the key that Apache Cassandra looks up. Concurrent reads share nothing (REQ-STCHK-007).

The callers of what the change edits, and the tests that show them unaffected. `StartupChecks.checkDatacenter` and `StartupChecks.checkRack` are run by `StartupChecks.verify`, `src/java/org/apache/cassandra/service/StartupChecks.java:176`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, at the start of every node, so every test that starts a node runs both, and test 3 runs each for every combination. No test of Apache Cassandra on the line runs either check with its start option. The constructor of `FileSystemOwnershipCheck` with no argument is called in the constructor of `CassandraDaemon` alone, which section 3 cites, and the tests of Apache Cassandra for that check build it with the other constructor: `org.apache.cassandra.service.SystemPropertiesBasedFileSystemOwnershipCheckTest` and `org.apache.cassandra.service.YamlBasedFileSystemOwnershipCheckTest` run unchanged. The list of the tables of `system_views` is covered by the three merged tests above.

The code review reads what no test shows: that the code which builds the rows holds no catch (REQ-STCHK-010), that no field of the table class, static or not, keeps a value of the options or of a start option (REQ-STCHK-007), that the table takes each decision by a call and holds no copy of one, that the two new methods hold exactly the statements section 3 names, that `FileSystemOwnershipCheck.java` changes by the one word, and that the class reads no setting and no system property of its own and the change adds no command and no MBean (REQ-STCHK-026).

The parity suite does not exist on this line yet. Until it exists, the stock suites named below pass unchanged, as exit criterion 4 of [testing.md](../../process/testing.md#exit-criteria) says.

### Tests for this change

org.chronitondb.virtual.StartupChecksTableTest
org.chronitondb.virtual.StartupChecksRowsTest
org.chronitondb.virtual.DatacenterAndRackCheckTest
org.chronitondb.virtual.StartupChecksPermissionsTest
org.chronitondb.virtual.StartupChecksPageTest
org.chronitondb.virtual.test.StartupChecksNodesTest
org.chronitondb.virtual.test.StartupChecksAuthTest
org.chronitondb.virtual.upgrade.StartupChecksUpgradeTest
org.chronitondb.virtual.JvmMemoryPoolsTableTest
org.chronitondb.virtual.JvmGarbageCollectorsTableTest
org.chronitondb.virtual.test.JvmViewsDriverTest
org.chronitondb.virtual.test.JvmViewsOnTheRealJvmTest

### Existing suites at risk

org.chronitondb.virtual.JvmMemoryPoolsTableTest
org.chronitondb.virtual.JvmGarbageCollectorsTableTest
org.chronitondb.virtual.test.JvmViewsDriverTest
org.chronitondb.virtual.test.JvmViewsStandInBeansTest
org.chronitondb.virtual.test.JvmViewsRestartTest
org.chronitondb.virtual.test.JvmViewsOnTheRealJvmTest
org.chronitondb.virtual.upgrade.JvmViewsUpgradeTest
org.apache.cassandra.service.StartupChecksTest
org.apache.cassandra.service.SystemPropertiesBasedFileSystemOwnershipCheckTest
org.apache.cassandra.service.YamlBasedFileSystemOwnershipCheckTest
org.apache.cassandra.config.StartupCheckOptionsTest
org.apache.cassandra.distributed.test.DataResurrectionCheckTest
org.apache.cassandra.cql3.statements.DescribeStatementTest
org.apache.cassandra.auth.GrantAndRevokeTest
org.apache.cassandra.db.virtual.SettingsTableTest

### Apache Cassandra suites run unchanged

org.apache.cassandra.service.StartupChecksTest
org.apache.cassandra.service.SystemPropertiesBasedFileSystemOwnershipCheckTest
org.apache.cassandra.service.YamlBasedFileSystemOwnershipCheckTest
org.apache.cassandra.config.StartupCheckOptionsTest
org.apache.cassandra.distributed.test.DataResurrectionCheckTest
org.apache.cassandra.cql3.statements.DescribeStatementTest
org.apache.cassandra.auth.GrantAndRevokeTest
org.apache.cassandra.db.virtual.SettingsTableTest
org.apache.cassandra.distributed.test.VirtualTableLogsTest

### Tracing test

does not apply, because a read of the table takes no decision and no fallback and adds no step of its own to a request, so the change adds no trace event and Apache Cassandra's tracing of the read is unchanged

### Formats and configurations

no

## 15. Not covered and follow-ups

1. **A row for each check that always runs.** DEC-STCHK-0001 put it out. The line gives those checks no name that an operator sees and no method that returns the list. The reference page lists them (REQ-STCHK-021).
2. **Where a value came from.** A column that says whether a row follows the file, the default or a start option is not part of this item: DEC-STCHK-0001 chose the two columns `name` and `enabled`.
3. **The other options of a check.** The token and the file name of the ownership check and the heartbeat file and the exclusions of the data resurrection check are not in the table. The row `startup_checks` of `system_views.settings` shows those that the file names.
4. **What a check found.** The table shows whether a check makes its test. The result of the test at the last start stays in the log of the node.
5. **A cluster wide view.** The table shows the node that is read. One statement that lists the checks of every node is not part of this item: DEC-STCHK-0001 chose a table each node answers for itself.
6. **A 6.0 line.** Apache Cassandra 6.0 and trunk give every check a name and a method that returns the list of the checks, and have neither the enum nor the data centre check and the rack check (point 7 of section 4). This item changes no line but `chronitondb-sandbox`. Whether a 6.0 line gets this table, and with which rows, is a later item of its own.
7. **A switch.** DEC-STCHK-0002 put it out. A switch would need the project's own configuration file, which no line has yet ([PRINCIPLE-026](../../process/principles.md#principle-026)).
8. **The commit log disk check.** The merged [design record of the commit log disk check](../CLD-commitlog-disk-check/design-record.md) plans a fifth constant of the enum, `check_commitlog_shared_disk`, and its code is not on the line yet. Its check decides by the value of the options alone, as that record says, so the table shows its row right with no edit to the table class. The change that merges second adds the constant to the list of `StartupChecksRowsTest.testTheTableKnowsEveryCheckAnOperatorCanSwitch`, to the rows of the reference page and to the expected rows of the tests that list them. Where that is the code of the commit log disk check, its record gains those files through a change to it, which the maintainers decide.
9. **The JVM runtime table.** Its merged design record plans edits at the same places of `SystemViewsKeyspace.java`, of the three merged tests of section 14, of `docs/delta/README.md` and of `NEWS-chronitondb.txt`. Its code is not on the line yet and no pull request for it is open. The change that merges second keeps the lines of both.

A gap in Apache Cassandra's code was met on the way and is left for an item of its own ([PRINCIPLE-014](../../process/principles.md#principle-014)): no test of Apache Cassandra on the line runs the data centre check or the rack check with its start option. This item adds such a test for its own edit (test 3 of section 14), as a test of the project. No fault in Apache Cassandra's code was met.

## New terms

None.

## Where problems could occur

Worst case first.

1. **An edited startup check decides wrongly.** A node starts in a changed data centre or rack although the check is on, because the check no longer makes its test. The node then counts as a replica of other data than it holds, and reads can miss rows until an operator sets it right. Or a node does not start although an operator turned the check off, with `Cannot start node if snitch's data center` or `Cannot start node if snitch's rack` in its log. It would come from the edit to `StartupChecks.checkDatacenter` or `StartupChecks.checkRack` in `StartupChecks.java`.
2. **A node does not start because of the table.** Every node of a release with the table exits during its start if the constructor or the static initialiser of `StartupChecksTable` throws, since the node builds the tables of `system_views` once at startup: `CassandraDaemon.setupVirtualKeyspaces`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:534`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, registers `SystemViewsKeyspace.instance` at line 537. An import from Apache Cassandra that adds a table named `startup_checks` to `system_views` stops the start the same way: `VirtualKeyspace.VirtualKeyspace`, `src/java/org/apache/cassandra/db/virtual/VirtualKeyspace.java:36`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, builds the tables with `Tables.of` at line 41, and `Tables.Tables`, `src/java/org/apache/cassandra/schema/Tables.java:50`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, builds a map of the tables by name that refuses a second entry for one name. The base of the line has the three at the same lines. They were not read in Apache Cassandra now.
3. **The table shows a wrong value.** An operator reads a check as enabled that the node skipped, or as off although it ran: a start option that is not counted, the default of a check taken wrongly, the values of two rows swapped, a value kept from an earlier read, or the values of another node. An operator could then believe that a node is guarded against a start in a changed data centre when it is not. It would come from `StartupChecksTable.data`.
4. **A check that is added later decides by more than the table knows.** A later change adds a constant to the enum for a check that reads a start option or another input of its own. The table gives the row of a constant it has no method for the value of the options, which is then wrong for that check.
5. **The list of the checks that always run goes stale.** An import adds or removes a check that always runs, and the reference page still lists the old ones, so an operator misses a check or looks for one that is gone.
6. **A read of the table writes to the log.** A tool that polls the table fills the log with the line at WARN for a deprecated start option, once for each read, on a node that was started with one. It would come from a decision method that still holds the logging of the check.
7. **The values reach a role that should not see them, or a client writes to the table.** It would come from a table class that is not built on Apache Cassandra's read only virtual table.
8. **A read is refused during a rolling upgrade, or the page misleads.** A tool whose driver sends the read to a node without the table sees `table startup_checks does not exist` until every node has it. An operator copies a statement from the reference page and it fails, takes an enabled check for one that passed, or takes the rows of the node that happened to answer for the rows of another node.
9. **A grant on the table cannot be revoked after moving back.** A node without the table refuses a `REVOKE` that names it, so a grant not revoked before moving back stays in the auth tables.
10. **The table does work when nobody reads it, or another table of `system_views` is missing.** An operator sees a thread or a task of the table on a node where nobody reads it, or a monitoring tool sees a table such as `system_views.settings` missing. The second would come from a wrong edit of the list in `SystemViewsKeyspace`.

### Test plan

1. Problem 1: `DatacenterAndRackCheckTest` runs each of the two checks for every combination of the value of the options, the start option and the stored value, and compares how the run ends and what it logs with the base of the line. It passes on the line before the edit and after it. `StartupChecksRowsTest.testEachRowAgreesWithWhatItsCheckDoes` runs the checks beside the rows, and the Python test starts a real node in a changed rack with the start option and without it. `StartupChecksUpgradeTest` starts a node of the change on the file it ran Apache Cassandra 5.0.9 with. These tests run in the developer's test run before each commit, in the tester's run, in the tests of the changed areas on the pull request, and in the full test suites before an import merges and before a release candidate is promoted ([testing.md](../../process/testing.md#when-each-test-runs)).
2. Problem 2: `StartupChecksTableTest.testNodeHoldsTheTableAndAnswersARead` starts a node with the table and reads it, and `StartupChecksRowsTest.testBuildingTheTableCallsNoCheck` shows that the constructor cannot fail on the options. Every test that starts a node catches a name that an import brings twice. They run in the same runs as the tests of problem 1.
3. Problem 3: `StartupChecksRowsTest.testEachRowShowsTheDecisionOfItsCheck` against expected values written out in the test, `testEachRowAgreesWithWhatItsCheckDoes` against the checks themselves, `testSecondReadTakesTheInputsOfTheSecondRead`, `StartupChecksNodesTest.testEachNodeShowsTheChecksOfItsOwnFile` on two nodes with different files, and the Python test on real processes with different start options. They run in the same runs as the tests of problem 1.
4. Problem 4: `StartupChecksRowsTest.testTheTableKnowsEveryCheckAnOperatorCanSwitch` fails on a constant it does not know, in every run that holds the new constant. Item 8 of section 15 says what this means for the commit log disk check.
5. Problem 5: `StartupChecksPageTest.testPageListsEachCheckThatAlwaysRuns` compares the number of the checks that always run with the number of entries on the page, so an import that adds or removes one fails it. A check that an import replaces by another leaves the count as it was: no test catches that, and the assessment of the import reads the list of the checks against the page.
6. Problem 6: `StartupChecksRowsTest.testReadWritesNoLogLine`.
7. Problem 7: `StartupChecksPermissionsTest`, `StartupChecksAuthTest` and `StartupChecksTableTest.testWritesAndTruncationAreRefused`.
8. Problem 8: `StartupChecksUpgradeTest` shows the refusal on a node without the table, and `StartupChecksPageTest` compares the page with the columns and rows of a node, runs the statements of its example and finds the refusal text on it. That an operator reads the meaning right no test shows: the review of the page reads the sentences on what enabled means and on which node the rows come from.
9. Problem 9: `StartupChecksPageTest.testPageNamesTheStepForMovingBack`, `testNewsNamesTheStepForMovingBack` and `testPageSaysAsWhomAndWhereTheStepIsSent` find the step in both files, `StartupChecksAuthTest.testTheStepForMovingBackRemovesEveryGrantOnTheTable` runs it on a cluster, and `StartupChecksUpgradeTest.testGrantLeftOnTheTableAfterMovingBack` shows what a grant left behind does on nodes without the table.
10. Problem 10: `StartupChecksRowsTest.testNoThreadAndNoTaskWhileNoReadRuns` and the code review of the class, and the three merged tests that pin the list of the tables of `system_views`, with `JvmViewsDriverTest.testEveryOtherTableOfSystemViewsIsListedAndAnswers` and `JvmViewsOnTheRealJvmTest.testTheTablesThatNeedTheCidrAuthorizerAnswerBesideBothViews`, which read every earlier table on the nodes of a cluster.

## Planned file list

```
src/java/org/chronitondb/virtual/StartupChecksTable.java new
src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java stock
src/java/org/apache/cassandra/service/StartupChecks.java stock
src/java/org/apache/cassandra/service/FileSystemOwnershipCheck.java stock
test/unit/org/chronitondb/virtual/StartupChecksTableTest.java test
test/unit/org/chronitondb/virtual/StartupChecksRowsTest.java test
test/unit/org/chronitondb/virtual/DatacenterAndRackCheckTest.java test
test/unit/org/chronitondb/virtual/StartupChecksPermissionsTest.java test
test/unit/org/chronitondb/virtual/StartupChecksPageTest.java test
test/distributed/org/chronitondb/virtual/test/StartupChecksNodesTest.java test
test/distributed/org/chronitondb/virtual/test/StartupChecksAuthTest.java test
test/distributed/org/chronitondb/virtual/upgrade/StartupChecksUpgradeTest.java test
test/distributed/org/chronitondb/virtual/python/startup_checks_test.py test
test/unit/org/chronitondb/virtual/JvmMemoryPoolsTableTest.java test
test/unit/org/chronitondb/virtual/JvmGarbageCollectorsTableTest.java test
test/distributed/org/chronitondb/virtual/test/JvmViewsDriverTest.java test
docs/reference/virtual-tables/startup-checks.md new
docs/delta/startup-checks-view.md new
docs/delta/README.md edit
NEWS-chronitondb.txt edit
```

The three stock files carry the edits of section 3 and nothing else. The three merged test files of the project are listed for the one line each gains, which section 14 names. The coverage file and the page skeleton next to this record are not in the list: they change only with this record.

### Shared with open items

None.

No pull request is open on the repository, as listed on 2026-12-07. Items 8 and 9 of section 15 name two merged design records whose code is not written yet and plans edits to files of this list.

### Waivers

1. [testing.md, Scenarios](../../process/testing.md#scenarios), item 6: the designer writes the scenarios of a feature item in the design record's pull request, tagged `@wip`. Waived because nothing that runs a scenario exists on this line: [testing.md, Test levels](../../process/testing.md#test-levels) says that the scenario module `test/bdd/` and its shared step library are not built yet, and the test framework they need is a dependency that only an item of its own adds ([PRINCIPLE-049](../../process/principles.md#principle-049)). A scenario written now could not fail before the code and pass after it. Every requirement is proven instead by a JUnit test with one row in `ac-coverage.md` ([PRINCIPLE-063](../../process/principles.md#principle-063)). The maintainers approve the waiver with this record.

## Requirement quality checklist (ISO/IEC/IEEE 29148)

Every requirement was checked against these seven qualities before the reviews. The reviewer judges against the same list.

1. **Necessary:** it traces to an acceptance criterion, a named risk, a decision record or a principle by its id. Removing it would lose something the issue asks for.
2. **Unambiguous:** it has one reading. No "large" without a number and a unit, and no "fast", "quickly" or "efficient" without a number or the mechanism that makes it so.
3. **Singular:** one requirement, one BCP 14 key word, one EARS shape. Two requirements joined by "and" are split into two ids.
4. **Verifiable:** a scenario, test or benchmark can prove it, and a scenario tag or `ac-coverage.md` names it. A requirement that needs tests at two levels keeps one id and names both tests.
5. **Feasible:** the mechanism exists in the tree or in this design, cited with the project, branch and commit, the symbol, and the file and line.
6. **Consistent:** it contradicts no other requirement, no decision record and no principle.
7. **Traceable:** it has an id, a source, and a scenario tag or exactly one coverage row.

A requirement that fits none of the five EARS shapes is rewritten until it fits one.

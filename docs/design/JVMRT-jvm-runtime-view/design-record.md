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

# Design: #211 Let operators see how long a node has been up from CQL

| Field | Value |
|---|---|
| Title | Let operators see how long a node has been up from CQL |
| Document type | Specification and description at item level (ISO/IEC/IEEE 15289) |
| Status | Draft |
| Version | 2 |
| Author | Designer: chronitondb-agent |
| Approver | The maintainer who merges the pull request |
| References | Issue #211. Line `chronitondb-sandbox`. Apache base commit `76550e931481e965ae3283d8cf4a59c320d74c55` (Apache Cassandra `cassandra-5.0`). No feature spec and no plan: the one-item path. Decision records [DEC-JVMRT-0001](decisions/DEC-JVMRT-0001-start-time-and-uptime-are-read-from-a-new-virtual-table.md), [DEC-JVMRT-0002](decisions/DEC-JVMRT-0002-the-table-is-named-jvm-runtime.md), [DEC-JVMRT-0003](decisions/DEC-JVMRT-0003-the-jvm-runtime-table-has-no-switch.md) and [DEC-JVMRT-0004](decisions/DEC-JVMRT-0004-the-jvm-runtime-table-stays-at-normal-risk.md). The coverage file [ac-coverage.md](ac-coverage.md) and the page skeleton [page-jvm-runtime.md](page-jvm-runtime.md). |
| Areas | observability |
| Risk | Normal: kept by decision record [DEC-JVMRT-0004](decisions/DEC-JVMRT-0004-the-jvm-runtime-table-stays-at-normal-risk.md), as a departure from the class table for this table only. The worst Bug Categories of the feature are Correctness, a wrong value in the table, and Availability, a node that does not start because of the table. The class table of [classification.md](../../process/classification.md#risk) rates both Critical. Problems 1 and 2 of [Where problems could occur](#where-problems-could-occur) name them with their tests. The floor of [classification.md](../../process/classification.md#the-floor), which keeps a change to a public interface at Normal risk at least, applies, because the feature adds a virtual table. The issue carries `risk:normal`. |
| Size | Normal: one table class, one hook in a file of Apache Cassandra, names that are kept for the line once shipped, and tests at four levels with three merged tests of the project whose expected list gains one line. |
| Reach | One area: virtual tables. Fork code in the package `org.chronitondb.virtual`, with one hook in `org.apache.cassandra.db.virtual`. |
| Touches | public interface (virtual tables), new input or privilege (the key a client supplies in a read of the table, and a table that a grant can name), new feature or switch |
| Exceptions | PRINCIPLE-003, PRINCIPLE-089 |

Revision history, one row for each version:

| Version | Date | Change | Decision record |
|---|---|---|---|
| 1 | 2026-12-06 | First version | DEC-JVMRT-0001, DEC-JVMRT-0002, DEC-JVMRT-0003, DEC-JVMRT-0004 |
| 2 | 2026-12-07 | The key word of the step for moving back belongs to a requirement, as the BCP 14 paragraph of [standards.md](../../process/standards.md) asks: REQ-JVMRT-022 is added with its coverage row and its two tests, the line of the page skeleton that carries the key word names it, and item 7 of the details of form in section 5 names the key word in code. | None |

Full history in git: [commits of this file](https://github.com/chronitonlabs/chronitondb/commits/chronitondb-sandbox/docs/design/JVMRT-jvm-runtime-view/design-record.md)

Location: `docs/design/JVMRT-jvm-runtime-view/`, the directory of the fork feature with the key `JVMRT`, which this record proposes and the merge of its pull request reserves ([feature keys](../../process/additive.md#feature-keys-and-requirement-ids)), with the coverage file `ac-coverage.md` next to it. Every section is filled, or says "does not apply, because" with the reason.

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

A rule of the project is cited by its id from [principles.md](../../process/principles.md), as a link to its entry. This document cites nothing that a reader of the repository cannot open.

The Risk, Size and Reach rows are the item's class, as [classification.md](../../process/classification.md) defines it, and match the issue's `risk:normal`, `size:normal` and `reach:one-area` labels. The issue also carries `kind:additive`, so the item is a fork feature that fits one item. It has no feature spec and no plan. Its requirements carry the ids `REQ-JVMRT-nnn`, and [section 3](#3-apache-cassandra-behaviour-preservation) states the feature class.

The Exceptions row names two principles this record departs from. [Section 2](#2-decisions-implemented) states each exception: what this record does in place of the principle, and the reason. The maintainers decide the exception by merging this record.

In this record "the table" is `system_views.jvm_runtime`, "problem n" is item n of [Where problems could occur](#where-problems-could-occur), and "the reference page" is `docs/reference/virtual-tables/jvm-runtime.md` of [section 13](#13-documentation). Every claim about the code of the line was read in ChronitonDB chronitondb-sandbox at `8f17d144ac06`.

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

An operator who restarts the nodes of a cluster one at a time cannot tell from CQL which nodes have already restarted. Apache Cassandra shows how long the JVM of a node has run in the line `Uptime (seconds)` of `nodetool info`, which is read over JMX, and shows it nowhere in CQL. An operator who works with `cqlsh` or a driver has to log in to each node or run nodetool against each one. [Section 4](#4-prior-art-reviewed) has the code and says what the nearest value in CQL, the gossip generation, does and does not tell.

The issue asks: "Let operators read from CQL, on any node, when that node last started and how long it has been up." The acceptance criteria are its two halves:

1. An operator can read from CQL, on any node, when that node last started.
2. An operator can read from CQL, on any node, how long that node has been up.

The maintainers decided on 2026-12-06 how the two are met ([section 2](#2-decisions-implemented)). The node gains the read only virtual table `system_views.jvm_runtime`. It has one row. The row holds the start time of the node's JVM and the uptime of that JVM, both asked of the JVM at each read that returns the row. The table has no switch.

```
cqlsh> SELECT * FROM system_views.jvm_runtime;

 key   | started_at                      | uptime_millis
-------+---------------------------------+---------------
 local | 2026-12-06 01:00:00.000000+0000 |        600000
```

How it works. The class `JvmRuntimeTable` in the package `org.chronitondb.virtual` extends `AbstractVirtualTable`, as the two JVM tables of the line do: `JvmGarbageCollectorsTable`, `src/java/org/chronitondb/virtual/JvmGarbageCollectorsTable.java:41`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`. Its method `data` builds the row. It asks the `java.lang.management.RuntimeMXBean` of the JVM for `getStartTime` and for `getUptime` and puts both into one row of a `SimpleDataSet` under the key `local`, the start time as a `java.util.Date`. A read of all rows calls `data`. A read that names a key calls `data(DecoratedKey)`, which the class overrides: for the key `local` it returns what `data` returns, and for any other key it returns an empty data set and makes no call to the JVM. `SystemPropertiesTable.data`, `src/java/org/apache/cassandra/db/virtual/SystemPropertiesTable.java:64`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, answers a read by key in the same way. Beside its constants, such as the table name, the class holds one instance field, a supplier of the bean, which is `ManagementFactory::getRuntimeMXBean` on a node. A second constructor takes another supplier of the bean, so that a test can give the table a bean of its own. It is public, as the same constructor of the garbage collectors table is at line 60 of its file, because the tests that use it lie in other packages. No code of the server calls it: the one line of the hook calls the constructor that takes the keyspace alone. The table is added to `system_views` by one line in the constructor of `SystemViewsKeyspace`, after the line of the garbage collectors table: `SystemViewsKeyspace.SystemViewsKeyspace`, `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java:32`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, the line of that table at 61.

The two values are the JVM's own. The Java SE documentation of `RuntimeMXBean` gives `getStartTime` as the approximate time when the Java virtual machine started, in milliseconds, and `getUptime` as the uptime of the Java virtual machine in milliseconds. `nodetool info` prints the same uptime, divided by 1000: `Info.execute`, `src/java/org/apache/cassandra/tools/nodetool/Info.java:65`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, which reads `NodeProbe.getUptime`, `src/java/org/apache/cassandra/tools/NodeProbe.java:874`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`. So the start that the table shows is the start of the JVM, which is some time before the node serves requests. The Java SE documentation does not say that the two values share a clock, so this record makes no promise that their sum is the time of the read.

### Requirements

REQ-JVMRT-001 (ubiquitous): The node MUST hold the virtual table `system_views.jvm_runtime` from its startup. Source: acceptance criteria 1 and 2, DEC-JVMRT-0001 and DEC-JVMRT-0003.

REQ-JVMRT-002 (ubiquitous): The table MUST have the partition key `key` of type `text`, the regular columns `started_at` of type `timestamp` and `uptime_millis` of type `bigint`, and no other column. Source: DEC-JVMRT-0002.

REQ-JVMRT-003 (event driven): When a statement reads all rows of the table or the key `local`, the node MUST return exactly one row, whose `key` is the text `local`. Source: DEC-JVMRT-0002.

REQ-JVMRT-004 (event driven): When a read builds the row, the `started_at` column MUST hold the instant that lies as many milliseconds after 1970-01-01T00:00:00Z as `RuntimeMXBean.getStartTime` returns during that read. Source: acceptance criterion 1.

REQ-JVMRT-005 (event driven): When a read builds the row, the `uptime_millis` column MUST hold the value that `RuntimeMXBean.getUptime` returns during that read. Source: acceptance criterion 2.

REQ-JVMRT-006 (ubiquitous): The node MUST answer a read of the table from the `RuntimeMXBean` of its own JVM. Source: acceptance criteria 1 and 2, which ask for the values of the node that is read, and DEC-JVMRT-0001.

REQ-JVMRT-007 (state driven): While no statement reads the table, the table MUST run no thread and no scheduled task. Source: DEC-JVMRT-0003.

REQ-JVMRT-008 (ubiquitous): The table MUST keep no value that it read from the JVM from one read to the next. Source: DEC-JVMRT-0001 and DEC-JVMRT-0003.

REQ-JVMRT-009 (ubiquitous): The node MUST apply to a statement on the table the permission check that Apache Cassandra applies to a table of `system_views`, with no check of the table's own. Source: [PRINCIPLE-045](../../process/principles.md#principle-045).

REQ-JVMRT-010 (event driven): When a statement writes to the table or truncates it, the node MUST refuse it, with the error that Apache Cassandra gives that statement on a read only virtual table. Source: DEC-JVMRT-0001.

REQ-JVMRT-011 (ubiquitous): The node MUST still hold every table that `system_views` held before the change. Source: [PRINCIPLE-001](../../process/principles.md#principle-001) and [PRINCIPLE-002](../../process/principles.md#principle-002).

REQ-JVMRT-012 (unwanted behaviour): If a call that the table makes to the JVM throws while a read builds the row, then the table MUST NOT catch what was thrown. Source: problem 3 and [PRINCIPLE-059](../../process/principles.md#principle-059), as [section 5](#5-idiom-and-consistency) says.

REQ-JVMRT-013 (ubiquitous): The reference page `docs/reference/virtual-tables/jvm-runtime.md` MUST name the table and each of its columns, each column with its type and its meaning. Source: [PRINCIPLE-077](../../process/principles.md#principle-077).

REQ-JVMRT-014 (ubiquitous): The reference page MUST say that a node without the table refuses a read of it with `table jvm_runtime does not exist`. Source: DEC-JVMRT-0003.

REQ-JVMRT-015 (ubiquitous): The reference page MUST name the step for moving back to a release without the table. Source: [PRINCIPLE-003](../../process/principles.md#principle-003), in its rule that moving back needs documented steps, which the exception of section 2 leaves in force.

REQ-JVMRT-016 (ubiquitous): The file `NEWS-chronitondb.txt` MUST name the step for moving back to a release without the table. Source: [PRINCIPLE-003](../../process/principles.md#principle-003), in the same rule.

REQ-JVMRT-017 (ubiquitous): The change MUST NOT add a setting, a system property, a command or a JMX MBean. Source: DEC-JVMRT-0003.

REQ-JVMRT-018 (unwanted behaviour): If a read names a key other than `local`, then the node MUST return no row for that key. Source: DEC-JVMRT-0002.

REQ-JVMRT-019 (unwanted behaviour): If a read names a key other than `local`, then the table MUST make no call to the JVM for that key. Source: [PRINCIPLE-043](../../process/principles.md#principle-043).

REQ-JVMRT-020 (ubiquitous): The delta entry `docs/delta/jvm-runtime-view.md` MUST name the file `SystemViewsKeyspace.java`, the class `JvmRuntimeTable` and the table `system_virtual_schema.tables`. Source: [PRINCIPLE-011](../../process/principles.md#principle-011).

REQ-JVMRT-021 (event driven): When a role that may read it reads a table that `system_views` held before the change, on a node that went through the startup of the server, the node MUST answer the read with no error. Source: [PRINCIPLE-001](../../process/principles.md#principle-001) and [PRINCIPLE-002](../../process/principles.md#principle-002).

A node that went through the startup of the server is named in REQ-JVMRT-021 because two tables of Apache Cassandra in `system_views`, `cidr_filtering_metrics_counts` and `cidr_filtering_metrics_latencies`, answer only there. Each reads the metrics of the node's CIDR authorizer: `CIDRFilteringMetricsTable.CIDRFilteringMetricsCountsTable.data`, `src/java/org/apache/cassandra/db/virtual/CIDRFilteringMetricsTable.java:108`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, at line 112. Those metrics exist once the authorizer is set up: `AbstractCIDRAuthorizer.commonSetup`, `src/java/org/apache/cassandra/auth/AbstractCIDRAuthorizer.java:46`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, creates them at line 53. The startup of a node runs that setup: `StorageService.doAuthSetup`, `src/java/org/apache/cassandra/service/StorageService.java:1443`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, at line 1456. A unit test node runs it only where the test turns authentication on: `CQLTester.requireAuthentication`, `test/unit/org/apache/cassandra/cql3/CQLTester.java:579`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, at line 604. The four files are the same in the base of the line and were not read in Apache Cassandra now. [Section 14](#14-testing) says which test reads which table.

REQ-JVMRT-022 (event driven): When an operator takes the step for moving back, the operator MUST send both statements of the step as a superuser, to a node that has the table. Source: problem 7 and [PRINCIPLE-003](../../process/principles.md#principle-003), in its rule that moving back needs documented steps.

The step is the one of item 6 of [section 9](#9-compatibility), and its two statements are the listing of the grants on the table and the `REVOKE` for each role that the listing shows. A node that has the table is named in REQ-JVMRT-022 because a node without it refuses a `REVOKE` that names the table, which that item shows from the code. A superuser is named because a superuser may send both statements whatever was granted. `CassandraAuthorizer.list`, `src/java/org/apache/cassandra/auth/CassandraAuthorizer.java:315`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, lists the grants of every role for a superuser, by its test at line 321. `PermissionsManagementStatement.authorize`, `src/java/org/apache/cassandra/cql3/statements/PermissionsManagementStatement.java:61`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, asks at lines 67 to 71 for `AUTHORIZE` and for each revoked permission on the table, and `CassandraAuthorizer.authorize`, `src/java/org/apache/cassandra/auth/CassandraAuthorizer.java:75`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, gives a superuser every permission that applies to a resource, at lines 79 and 80. Apache Cassandra also accepts both statements from a role that is no superuser where that role holds the grants those two checks ask for. The step names the superuser, who needs none of them. The two files are the same in the base of the line and were not read in Apache Cassandra now. [Section 14](#14-testing) says what the two tests of this requirement show, and what no planned test shows.

## 2. Decisions implemented

The maintainers answered the three visible choices of the change and the question of its risk on 2026-12-06. Each answer is a decision record of this feature.

1. [DEC-JVMRT-0001](decisions/DEC-JVMRT-0001-start-time-and-uptime-are-read-from-a-new-virtual-table.md), 2026-12-06: the start time and the uptime are read from a new read only virtual table, both taken from the JVM at each read. A documentation page on the gossip generation was the other option.
2. [DEC-JVMRT-0002](decisions/DEC-JVMRT-0002-the-table-is-named-jvm-runtime.md), 2026-12-06: the table is `system_views.jvm_runtime`, with the columns `key`, `started_at` and `uptime_millis`.
3. [DEC-JVMRT-0003](decisions/DEC-JVMRT-0003-the-jvm-runtime-table-has-no-switch.md), 2026-12-06: the table has no switch and is not held back until every node has it.
4. [DEC-JVMRT-0004](decisions/DEC-JVMRT-0004-the-jvm-runtime-table-stays-at-normal-risk.md), 2026-12-06: the work on the table stays at Normal risk, with the two faults that the class table rates Critical named in the Risk row and in problems 1 and 2, each with its test. Critical risk was the other option.

One record of the whole project binds the change: [DEC-GOV-0001](../../decisions/DEC-GOV-0001-what-stays-as-apache-cassandra-has-it.md), on what stays as Apache Cassandra has it.

The exceptions the Exceptions row names:

1. **[PRINCIPLE-003](../../process/principles.md#principle-003) and the edge of [PRINCIPLE-089](../../process/principles.md#principle-089).** Both let only a feature that is held back until every node has it add a definition to a keyspace that Apache Cassandra defines in code, and `system_views` is such a keyspace. In their place the table is present on every node of a release that has it, from startup, with no switch and no hold back, for this table only. The reason is the one of DEC-JVMRT-0003: the table does no work until it is read, keeps no memory, and nodes share nothing of it. A hold back protects a node from state it cannot read, and the table gives no node such state. The memory pools table and the garbage collectors table of the line took the same exception for the same reason ([DEC-JVMEM-0001](../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0001-jvm-memory-pools-view-has-no-switch.md) and the [short record of the garbage collectors table](../172-let-operators-see-a-node-s-jvm-garbage/short-record.md)), each for its own table only.

## 3. Apache Cassandra behaviour preservation

This statement follows the form of [section 2.8 of the feature spec template](../../process/templates/feature-spec.md#28-feature-class-and-switches), because a fork feature that fits one item has no feature spec.

Feature class: purely additive, because the feature is reachable only through a virtual table that Apache Cassandra does not have.

Not applicable: the feature has no switch, because nothing needs it turned off. It does no work until the table is read, it keeps no memory, and nodes share nothing of it (DEC-JVMRT-0003, [PRINCIPLE-016](../../process/principles.md#principle-016)).

No departures from stock.

What an application sees from Apache Cassandra is unchanged. A statement on `system_views.jvm_runtime` is one that Apache Cassandra refuses only because it does not have the table ([PRINCIPLE-005](../../process/principles.md#principle-005)). The surfaces of Apache Cassandra that list the tables a node holds show one more table of `system_views`: the tables `system_virtual_schema.tables` and `system_virtual_schema.columns`, `DESCRIBE`, and the schema metadata a driver reads from those tables. The edge of [PRINCIPLE-002](../../process/principles.md#principle-002) says that such a surface shows what the project adds and that this is no difference to record. The delta entry of the hook still names it, as the entries of the two JVM tables do.

No code default of a class of Apache Cassandra changes. No setting is added. The feature is present from the first release of the line that holds it. It does no work without being asked and adds nothing nodes share, so the edge of [PRINCIPLE-018](../../process/principles.md#principle-018) does not turn it off on a line whose first release is already out. The feature is built in this one item, so the item that adds the hook delivers the table whole, with its tests and its documentation ([PRINCIPLE-020](../../process/principles.md#principle-020)).

### Apache Cassandra hook points

There is no feature spec for a one-item feature, so the one hook point is listed here with its delta entry, `docs/delta/jvm-runtime-view.md`, and its row in the index of `docs/delta/README.md`.

1. `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java`: one import of `org.chronitondb.virtual.JvmRuntimeTable`, and one line in the list of the constructor, `.add(new JvmRuntimeTable(VIRTUAL_VIEWS))`, after the line of the garbage collectors table at line 61. A table is in `system_views` only when it is in that list, so the table needs this hook ([PRINCIPLE-010](../../process/principles.md#principle-010)). Every table of Apache Cassandra stays in the list as it was. The delta entry states the import and the added line, and that the list of the tables of `system_views`, which `system_virtual_schema.tables` and `DESCRIBE` show, holds one more table, as the entry of the garbage collectors table states it for that table (REQ-JVMRT-020).

## 4. Prior art reviewed

The three sources are kept apart. Our line is ChronitonDB chronitondb-sandbox at `8f17d144ac06`. Its base is Apache Cassandra cassandra-5.0 at `76550e931481`. Apache Cassandra now is cassandra-5.0 at `40eeff3127b9`, cassandra-6.0 at `bf3884f0d7ac` and trunk at `15820fea30cb`, the heads of those branches on 2026-12-06. Where a point below says now, the code was read at those three commits. The release Apache Cassandra 5.0.9 is the commit `b5f2a54210d5` of its tag `cassandra-5.0.9`, which lies on the branch cassandra-5.0 before the base of the line. Among the files of Apache Cassandra cited in this record, only `SystemViewsKeyspace.java` differs between our line and its base, by the four lines of the two JVM tables.

1. **The uptime in nodetool.** `Info.execute`, `src/java/org/apache/cassandra/tools/nodetool/Info.java:65`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, prints `Uptime (seconds)` from `NodeProbe.getUptime`, `src/java/org/apache/cassandra/tools/NodeProbe.java:874`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, which asks the JVM's `RuntimeMXBean` over JMX. The base, Apache Cassandra cassandra-5.0 at `76550e931481`, and Apache Cassandra cassandra-5.0 at `40eeff3127b9` have both at the same lines. Apache Cassandra 6.0 has them at `Info.execute`, `src/java/org/apache/cassandra/tools/nodetool/Info.java:61`, Apache Cassandra cassandra-6.0 at `bf3884f0d7ac`, and `NodeProbe.getUptime`, `src/java/org/apache/cassandra/tools/NodeProbe.java:921`, Apache Cassandra cassandra-6.0 at `bf3884f0d7ac`. Trunk has them at `Info.execute`, `src/java/org/apache/cassandra/tools/nodetool/Info.java:61`, Apache Cassandra trunk at `15820fea30cb`, and `NodeProbe.getUptime`, `src/java/org/apache/cassandra/tools/NodeProbe.java:942`, Apache Cassandra trunk at `15820fea30cb`. It is right for this problem in the value it shows and wrong in the surface: it needs JMX access to each node.
2. **No start time or uptime in CQL.** `SystemViewsKeyspace.SystemViewsKeyspace`, `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java:32`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`: the list of the tables of `system_views` holds none with a start time or an uptime. The base has the same list less the two JVM tables: `SystemViewsKeyspace.SystemViewsKeyspace`, `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java:30`, Apache Cassandra cassandra-5.0 at `76550e931481`. The file is the same, with no line changed, in Apache Cassandra cassandra-5.0 at `40eeff3127b9`: `SystemViewsKeyspace.SystemViewsKeyspace`, `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java:30`, Apache Cassandra cassandra-5.0 at `40eeff3127b9`. Apache Cassandra 6.0 and trunk add the table `system_views.local` to the list: `SystemViewsKeyspace.SystemViewsKeyspace`, `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java:69`, Apache Cassandra cassandra-6.0 at `bf3884f0d7ac`, and `SystemViewsKeyspace.SystemViewsKeyspace`, `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java:69`, Apache Cassandra trunk at `15820fea30cb`. That table is `LocalTable.LocalTable`, `src/java/org/apache/cassandra/db/virtual/LocalTable.java:71`, Apache Cassandra cassandra-6.0 at `bf3884f0d7ac`, and `LocalTable.LocalTable`, `src/java/org/apache/cassandra/db/virtual/LocalTable.java:71`, Apache Cassandra trunk at `15820fea30cb`. In both it has the column `gossip_generation` at line 84 and no start time or uptime. Our line, its base and Apache Cassandra cassandra-5.0 at `40eeff3127b9` hold no file at that path.
3. **The gossip generation.** It is the nearest value in CQL today. `SystemKeyspace.incrementAndGetGeneration`, `src/java/org/apache/cassandra/db/SystemKeyspace.java:1129`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, gives the current second, or the stored value plus one when that is not smaller than the current second, and writes it to `system.local`. `StorageService.prepareToJoin` calls it when the node starts gossip, at `src/java/org/apache/cassandra/service/StorageService.java:1219`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`. `StorageService.startGossiping`, `src/java/org/apache/cassandra/service/StorageService.java:602`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, starts gossip again on an operator's request with the current second as the generation, at line 621. `GossipInfoTable.data`, `src/java/org/apache/cassandra/db/virtual/GossipInfoTable.java:87`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, shows the `generation` of each endpoint at line 100. The base, Apache Cassandra cassandra-5.0 at `76550e931481`, and Apache Cassandra cassandra-5.0 at `40eeff3127b9` have all four at the same lines. In Apache Cassandra 6.0 the method is the same text: `SystemKeyspace.incrementAndGetGeneration`, `src/java/org/apache/cassandra/db/SystemKeyspace.java:1245`, Apache Cassandra cassandra-6.0 at `bf3884f0d7ac`. The start of a node calls it at lines 825 and 829 of `StorageService.initServer`, `src/java/org/apache/cassandra/service/StorageService.java:730`, Apache Cassandra cassandra-6.0 at `bf3884f0d7ac`. `StorageService.startGossiping`, `src/java/org/apache/cassandra/service/StorageService.java:558`, Apache Cassandra cassandra-6.0 at `bf3884f0d7ac`, takes the current second at line 584, and `GossipInfoTable.data`, `src/java/org/apache/cassandra/db/virtual/GossipInfoTable.java:89`, Apache Cassandra cassandra-6.0 at `bf3884f0d7ac`, shows the generation at line 102. Trunk has the same: `SystemKeyspace.incrementAndGetGeneration`, `src/java/org/apache/cassandra/db/SystemKeyspace.java:1245`, Apache Cassandra trunk at `15820fea30cb`, the calls at lines 826 and 830 of `StorageService.initServer`, `src/java/org/apache/cassandra/service/StorageService.java:731`, Apache Cassandra trunk at `15820fea30cb`, `StorageService.startGossiping`, `src/java/org/apache/cassandra/service/StorageService.java:559`, Apache Cassandra trunk at `15820fea30cb`, with the current second at line 585, and `GossipInfoTable.data`, `src/java/org/apache/cassandra/db/virtual/GossipInfoTable.java:89`, Apache Cassandra trunk at `15820fea30cb`, with the generation at line 102. The generation is right in that one node shows it for every node. It is wrong for this problem in three ways: it is taken when gossip starts and not when the JVM starts, it changes when an operator starts gossip again on a node that keeps running, and it gives no uptime.
4. **The same bean inside the server.** `MigrationCoordinator.getUptimeFn`, `src/java/org/apache/cassandra/schema/MigrationCoordinator.java:105`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, reads `ManagementFactory.getRuntimeMXBean().getUptime()` to tell a node that has just started. The base, Apache Cassandra cassandra-5.0 at `76550e931481`, and Apache Cassandra cassandra-5.0 at `40eeff3127b9` have it at the same line. Apache Cassandra cassandra-6.0 at `bf3884f0d7ac` and Apache Cassandra trunk at `15820fea30cb` hold no file at that path, and where that code went there was not looked for. It shows that the server of our line already takes the uptime from this bean.
5. **The two JVM tables of the line.** `JvmGarbageCollectorsTable.data`, `src/java/org/chronitondb/virtual/JvmGarbageCollectorsTable.java:77`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, builds its rows from the JVM's beans at each read, keeps nothing and catches nothing. This is code of the project, so the base and Apache Cassandra now cannot hold it. The table of this record is built the same way, apart from a read by a key other than `local`, which builds nothing (section 1).
6. **A one row table keyed `local`.** `SystemKeyspace.Local`, `src/java/org/apache/cassandra/db/SystemKeyspace.java:263`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, defines `system.local` with the partition key `key text` at line 267, and `SystemKeyspace.readTruncationRecords`, `src/java/org/apache/cassandra/db/SystemKeyspace.java:805`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, reads its one row with `WHERE key = 'local'` at line 807. The base, Apache Cassandra cassandra-5.0 at `76550e931481`, and Apache Cassandra cassandra-5.0 at `40eeff3127b9` have both at the same lines. Apache Cassandra 6.0 and trunk have the definition at `SystemKeyspace.Local`, `src/java/org/apache/cassandra/db/SystemKeyspace.java:310`, Apache Cassandra cassandra-6.0 at `bf3884f0d7ac`, and `SystemKeyspace.Local`, `src/java/org/apache/cassandra/db/SystemKeyspace.java:310`, Apache Cassandra trunk at `15820fea30cb`, with the key at line 314 in both, and the read at `SystemKeyspace.readTruncationRecords`, `src/java/org/apache/cassandra/db/SystemKeyspace.java:904`, Apache Cassandra cassandra-6.0 at `bf3884f0d7ac`, and `SystemKeyspace.readTruncationRecords`, `src/java/org/apache/cassandra/db/SystemKeyspace.java:904`, Apache Cassandra trunk at `15820fea30cb`, at line 906 in both.
7. **Names of a time and of a duration.** `StreamingVirtualTable.StreamingVirtualTable`, `src/java/org/apache/cassandra/db/virtual/StreamingVirtualTable.java:44`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, has the columns `last_updated_at timestamp` and, at line 45, `duration_millis bigint`. The base, Apache Cassandra cassandra-5.0 at `76550e931481`, and Apache Cassandra cassandra-5.0 at `40eeff3127b9` have both at the same lines. Apache Cassandra 6.0 and trunk have them one line later: `StreamingVirtualTable.StreamingVirtualTable`, `src/java/org/apache/cassandra/db/virtual/StreamingVirtualTable.java:45`, Apache Cassandra cassandra-6.0 at `bf3884f0d7ac`, and `StreamingVirtualTable.StreamingVirtualTable`, `src/java/org/apache/cassandra/db/virtual/StreamingVirtualTable.java:45`, Apache Cassandra trunk at `15820fea30cb`, with `duration_millis bigint` at line 46 in both.
8. **Apache JIRA.** A search of the CASSANDRA project on 2026-12-06, for uptime in the summary and for uptime with virtual table in the text, found no ticket that asks for a start time or an uptime in CQL. The hits were judged by their titles. Their comments were not read, so this point is unverified beyond the titles.
9. **Other systems.** PostgreSQL has the function `pg_postmaster_start_time()`, which returns the start time of the server, and a client works out the uptime from it. MySQL has the status variable `Uptime`, in seconds. Both are stated from their public documentation as remembered and were not fetched for this record, so they are unverified. PostgreSQL is the closest comparable system: it gives the start time as a timestamp through the query language. It leaves the uptime to the client, which then depends on the client's clock. The table gives both values, so a reader does not work out the uptime from a clock of its own. No other project derived from Apache Cassandra was looked at.

These rules apply to every source:

1. Describe and cite behaviour, published designs, papers, public documentation and code under licences compatible with the Apache License 2.0.
2. Code or text under an incompatible licence, for example the Elastic License, SSPL, BUSL or a proprietary licence, MUST NOT be copied. The behaviour of such a system is taken only from its public documentation. Code under a compatible licence MAY be used only with credit. See [conventions.md](../../process/conventions.md#code-from-elsewhere).
3. Contributors working on the project's behalf MUST NOT search for or read patents for design work. Any patent concern goes to the maintainers.

## 5. Idiom and consistency

Each user visible choice, with what it matches ([PRINCIPLE-059](../../process/principles.md#principle-059)):

1. **A virtual table in `system_views`.** Decided in DEC-JVMRT-0001. It matches Apache Cassandra, which shows the state of a node in the tables of that keyspace, and the two JVM tables of the line. A new table was chosen because no table of the line fits a new column for these values: a column in a table of Apache Cassandra would change that table for every reader, and each of the two JVM tables has one row for each pool or collector ([PRINCIPLE-054](../../process/principles.md#principle-054)).
2. **The name `jvm_runtime`.** Decided in DEC-JVMRT-0002. It matches `jvm_memory_pools` and `jvm_garbage_collectors`, which name the JVM and what it reports, and the bean the values come from, `RuntimeMXBean`. The name holds neither "cassandra" nor "axon" ([PRINCIPLE-079](../../process/principles.md#principle-079)).
3. **The columns.** Decided in DEC-JVMRT-0002. `key` with the one value `local` matches `system.local` (point 6 of section 4). `started_at` of type `timestamp` and `uptime_millis` of type `bigint` match the names Apache Cassandra gives a time and a duration in a virtual table (point 7 of section 4).
4. **No switch.** Decided in DEC-JVMRT-0003. It matches the two JVM tables of the line.
5. **A failed call to the JVM.** REQ-JVMRT-012: the table catches nothing, so what a call throws goes to Apache Cassandra's own handling of a failed request, and the client gets a server error. It matches what the maintainers decided for the memory pools table in [DEC-JVMEM-0010](../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0010-the-view-catches-nothing-a-call-to-the-jvm-throws.md), which was made for that table only, and what the garbage collectors table does. That record states what Apache Cassandra then answers and logs, and section 8 cites that code as it stands on the line now. The reason here is the same: the Java SE documentation of `RuntimeMXBean` names no exception for either call, and an error of the table's own would be one more thing to define, document and test for a failure that no JVM is known to produce. The maintainers confirm this choice for the table by merging this record.
6. **A grant on the table after moving back.** The reference page names the step, as the pages of the two JVM tables do, and the permission code of Apache Cassandra is unchanged. It matches [DEC-JVMEM-0006](../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0006-a-grant-left-on-the-view-is-documented.md), which was made for the memory pools table only. The maintainers confirm it for this table by merging this record.
7. **The closest comparable system.** PostgreSQL gives the start time through a function of the query language, with no switch, and leaves the uptime to the client (point 9 of section 4, unverified). The table differs in that it also gives the uptime, which the issue asks for.

Details of form that this item settled because Apache Cassandra's convention or an existing file of the line leaves little choice ([PRINCIPLE-057](../../process/principles.md#principle-057)). The maintainers' merge confirms them:

1. The class name `JvmRuntimeTable`, after `JvmMemoryPoolsTable` and `JvmGarbageCollectorsTable`.
2. The file name of the reference page, `jvm-runtime.md`, after `jvm-memory-pools.md` and `jvm-garbage-collectors.md`.
3. The entries in `NEWS-chronitondb.txt` follow those of the two JVM tables, in the sections for new features, upgrading and moving back.
4. The example on the reference page shows the columns in the order `cqlsh` prints them, the partition key first and then the other columns by name.
5. The reference page points to the page of the memory pools table for what holds for both tables alike: what the node answers and logs for a failed read, and what a grant left behind does.
6. The title of the delta entry, `JVM runtime view in system_views`, after the entries of the two JVM tables.
7. The reference page carries the paragraph on the key words of BCP 14 and writes the step for moving back with `MUST`, as the pages of the two JVM tables do. The line of the page that carries the key word names REQ-JVMRT-022, the requirement it states.

## 6. Quality requirements

| ISO/IEC 25010 characteristic | Line | Requirements, or the reason it does not apply |
|---|---|---|
| Performance efficiency | On a request path, or a background path that competes with requests, the fastest correct design known, argued by its mechanism and proved by comparing benchmarks | Does not apply, because the change touches no such path. Section 7 says why a read of the table is none. |
| Performance efficiency | Memory of a feature that adds work to a shared path bounded on every node role that does the work | Does not apply, because the feature adds no work to a shared path. REQ-JVMRT-008 keeps the table from holding a value between reads. |
| Reliability | A feature that adds work to a shared path cannot starve the rest of the node: threads and work per operation bounded, load shed, run time limited and a way for an operator to turn it off, each bound settable by an operator and visible in a metric, on every node role that does the work | Does not apply, because the feature adds no work to a shared path: REQ-JVMRT-007, and the Isolation levers of section 7. |
| Reliability | Automatic behaviour that changes results, cost or plan opt in, a fallback allowed by an option on the schema object and turned off by a node control that always wins, each use counted and logged without flooding | Does not apply, because the feature does nothing by itself and has no fallback. |
| Reliability | A TLA+ model where the maintainers asked for one, or one line on why the design needs none | The design needs none: see the line under this table. |
| Compatibility | An application behaves as it did on Apache Cassandra, a change to what it sees from a stock feature is behind a switch that is off by default, and a user can move back to Apache Cassandra by the release's steps, with everything the feature writes to shared state removable by a named step | Section 3 says why what an application sees from Apache Cassandra is unchanged, and REQ-JVMRT-011 and REQ-JVMRT-021 keep the other tables of `system_views`. REQ-JVMRT-015, REQ-JVMRT-016 and REQ-JVMRT-022 for the step for moving back. The feature writes nothing to shared state. |
| Compatibility | What operators see stays as stock where that is reasonable, and each difference is recorded in the delta register and the release notes | REQ-JVMRT-011, REQ-JVMRT-017 and REQ-JVMRT-021. The one hook has its delta entry (REQ-JVMRT-020), and `NEWS-chronitondb.txt` names the table. |
| Compatibility | Stock behaviour unchanged with the feature off | Does not apply as written, because the feature has no switch. A feature with no switch counts as off when nothing uses it ([PRINCIPLE-020](../../process/principles.md#principle-020)): REQ-JVMRT-007, REQ-JVMRT-008, REQ-JVMRT-011 and REQ-JVMRT-021, and the suites of section 14 run unchanged. |
| Compatibility | Mixed-version cluster, upgrade and rollback (see the Compatibility section) | REQ-JVMRT-014, REQ-JVMRT-015 and section 9. |
| Functional suitability | A feature adds no dependence on topology: statement validity and the rows returned for the same data at a consistency level that can be met are the same at any replication factor, data centre count and replica count, and where Apache Cassandra depends on topology the feature matches it | REQ-JVMRT-006: each node answers from its own JVM and no replica takes part, so no replication factor and no data centre has a part in the answer. |
| Flexibility | Data dependent settings on the schema object that owns the data, any configured default resolved and stored when the object is created, and a lever over several objects in one of the global, include and exclude modes | Does not apply, because the feature has no setting. |
| Interaction capability | A runtime command changes the in-memory value only, the node's configuration at startup holds the starting value | Does not apply, because the feature has no command and no setting. |
| Interaction capability | A refusal on a coordinator names what the user or operator can change to lift it, where there is such a thing | REQ-JVMRT-010. The feature adds no refusal of its own: a write, a truncation and a read without a grant are refused by Apache Cassandra with its own texts. |
| Maintainability | Observability: metrics, traces and diagnostics as a gate item | Section 8. The change adds no runtime behaviour beyond a read of the table. |
| Security | Threat model answered (see the Threat model section) | Section 10, REQ-JVMRT-009, REQ-JVMRT-010 and REQ-JVMRT-019. |
| Safety | Any risk of data loss or corruption named, with its mitigation | The feature reads no data file and writes nothing, so it can lose or corrupt no data. Problems 1 and 2 name what it can do wrong. |

A TLA+ model is not needed ([PRINCIPLE-068](../../process/principles.md#principle-068)): the design has no ordering, no concurrency and no shared state of its own. Each read asks the JVM for two values and keeps nothing, on one node, with no file and no message.

## 7. Performance

### Hot path statement

The change touches no request path of [PRINCIPLE-050](../../process/principles.md#principle-050), and no background path. The code of the table runs only when a statement reads the table, on the node that receives the statement: `PartitionRangeReadCommand.VirtualTablePartitionRangeReadCommand.execute`, `src/java/org/apache/cassandra/db/PartitionRangeReadCommand.java:547`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, and for a read by its key `SinglePartitionReadCommand.VirtualTableSinglePartitionReadCommand.execute`, `src/java/org/apache/cassandra/db/SinglePartitionReadCommand.java:1407`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`. Both answer on that node with no message to a replica. The base, Apache Cassandra cassandra-5.0 at `76550e931481`, and Apache Cassandra cassandra-5.0 at `40eeff3127b9` have both at the same lines. Apache Cassandra 6.0 and trunk have them at `PartitionRangeReadCommand.VirtualTablePartitionRangeReadCommand.execute`, `src/java/org/apache/cassandra/db/PartitionRangeReadCommand.java:646`, Apache Cassandra cassandra-6.0 at `bf3884f0d7ac`, and `SinglePartitionReadCommand.VirtualTableSinglePartitionReadCommand.execute`, `src/java/org/apache/cassandra/db/SinglePartitionReadCommand.java:1566`, Apache Cassandra cassandra-6.0 at `bf3884f0d7ac`, and at the same two lines in trunk: `PartitionRangeReadCommand.VirtualTablePartitionRangeReadCommand.execute`, `src/java/org/apache/cassandra/db/PartitionRangeReadCommand.java:646`, Apache Cassandra trunk at `15820fea30cb`, and `SinglePartitionReadCommand.VirtualTableSinglePartitionReadCommand.execute`, `src/java/org/apache/cassandra/db/SinglePartitionReadCommand.java:1566`, Apache Cassandra trunk at `15820fea30cb`.

The cost of a read grows neither with the data a node holds nor with the traffic it serves. A statement that names keys with `IN` makes one read for each different key its client wrote, and only the read of the key `local` calls the JVM. A statement that is fetched in pages makes its reads again for each page, as [Expected cost](#expected-cost) says. This is the reasoning of [DEC-JVMEM-0011](../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0011-a-read-of-the-view-is-no-request-path.md) for the memory pools table, which was made for that table only. The Touches row of this record names no request path on the same facts, and the maintainers confirm that by merging this record.

### Expected cost

| Path | Metric | Apache Cassandra today | Expected with the change | Why (mechanism) |
|---|---|---|---|---|
| One read of all rows of `system_views.jvm_runtime` or of the key `local` | Calls to the JVM and rows built | No such table | Two calls and one row | `getStartTime` and `getUptime` on the JVM's `RuntimeMXBean`, and one row in one `SimpleDataSet` |
| One read of another key | Calls to the JVM and rows built | No such table | No call and no row | One comparison of the key with `local` (REQ-JVMRT-019) |
| Every other statement | Work added | None | None | The table code runs only in a read of the table |
| Node startup | Objects built | The tables of `system_views` | One more table object | The constructor builds the table's metadata and makes no call to the JVM's management beans |
| One statement that is fetched in pages | Reads | No such table | The reads of the statement again for each page | Each page runs the read of the statement again, and a full page does not end the statement, as the text under this table says |

A read is one run of the code that builds the row. The rows of the table above that speak of one read hold for one read, and one statement can be more than one read.

1. **A statement with no paging.** It is one read of all rows, or one read for each different key it names. `SelectStatement.execute`, `src/java/org/apache/cassandra/cql3/statements/SelectStatement.java:280`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, runs no pager at line 338 where the statement does not aggregate and has no page size, or a limit that is not above its page size.
2. **A statement that is fetched in pages.** Each page runs the read again. `AbstractQueryPager.fetchPage`, `src/java/org/apache/cassandra/service/pager/AbstractQueryPager.java:63`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, builds the read of the next page at line 70 and runs it at line 76. Each run calls `data` again: `AbstractVirtualTable.select`, `src/java/org/apache/cassandra/db/virtual/AbstractVirtualTable.java:91`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, at line 93 for a read of all rows, and the method of the same name at line 78 of that file, at line 80, for a read by key.
3. **A full page does not end a statement.** Line 200 of `AbstractQueryPager.java` sets the end of the paging by `DataLimits.isExhausted`, `src/java/org/apache/cassandra/db/filter/DataLimits.java:139`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, which is true only for a page that holds fewer rows than its size. So `SELECT * FROM system_views.jvm_runtime` with a page size of 1 is two reads: the page that returns the row, and the page after it, which returns nothing. `PartitionRangeQueryPager.nextPageReadQuery`, `src/java/org/apache/cassandra/service/pager/PartitionRangeQueryPager.java:77`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, builds for that second page a read of the keys after the last one returned, at lines 92 to 109.

So the bound of the table's work is one row built for each page of a statement, and not one for each statement. The client sets the page size, and each page it fetches is a request of its own. The pages that the node fetches by itself for a statement that aggregates were not read in the code for this record. The reference page of the memory pools table states them for that table, which answers a read through the same class of Apache Cassandra. The five files are the same in the base of the line and were not read in Apache Cassandra now.

### Isolation levers

The feature adds no work to a shared path ([PRINCIPLE-051](../../process/principles.md#principle-051)). It has no thread, no pool, no cache and no task. A read of the table runs on the thread that serves the statement and does a fixed amount of work: at most two calls and one row.

### Benchmarks that prove it

Does not apply, because the change touches no request path and no background path, so [PRINCIPLE-050](../../process/principles.md#principle-050) asks for no benchmark. The claim that the table does nothing outside a read is proven by a test and not by a timing: REQ-JVMRT-007.

| Claim | Benchmark | Command | Pairs | Compared against |
|---|---|---|---|---|
| None | None | None | None | None |

### Regression gate

Does not apply, because no benchmark gates this change.

### Apache Cassandra guard

No stock path runs code of the change: the one line in `SystemViewsKeyspace` runs once at startup, and the table code runs only in a read of the table ([PRINCIPLE-052](../../process/principles.md#principle-052)). So no run against stock is planned.

### What was not measured

The time of one read was not measured. It is two calls to a bean of the JVM, and no follow-up issue is planned for it.

## 8. Observability

The change adds no runtime behaviour beyond a read of the table, so it adds no metric, no trace line, no log line, no setting and no command ([PRINCIPLE-033](../../process/principles.md#principle-033)). It has no outcome to count, no limit, no fallback and no background task. An operator sees it work by reading it, and sees it fail by the error of the read and the log entries Apache Cassandra writes for a failed request. The table is itself a surface for operators: it holds two values of the JVM and no user data ([PRINCIPLE-039](../../process/principles.md#principle-039)).

No log line of the change exists, so none carries user data or a secret ([PRINCIPLE-035](../../process/principles.md#principle-035)). The stock log lines the change's input reaches are those of a failed request, below.

ERROR entries for each failing request. REQ-JVMRT-012 lets what a call to the JVM throws escape to Apache Cassandra's handling of a failed request, which logs an unexpected exception at ERROR. An exception that escapes a statement is caught by the message that carries the statement: `QueryMessage.execute`, `src/java/org/apache/cassandra/transport/messages/QueryMessage.java:102`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, with the catch at line 125 and an ERROR line at 130, and `ExecuteMessage.execute`, `src/java/org/apache/cassandra/transport/messages/ExecuteMessage.java:131`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, with the catch at line 205. `ErrorMessage.fromException`, `src/java/org/apache/cassandra/transport/messages/ErrorMessage.java:437`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, logs an exception that is no request error of Apache Cassandra at ERROR at line 473 and answers with a server error at line 475. Both messages go on to it from their catch, so the count of entries for one failed read depends on how the client sent the statement:

1. **A statement sent as text, as `cqlsh` sends it: two entries.** `QueryMessage.execute` logs the exception at line 130, and `ErrorMessage.fromException` logs it again at line 473.
2. **A prepared statement: one entry.** The catch of `ExecuteMessage.execute` logs nothing itself, at lines 205 to 210, and `ErrorMessage.fromException` logs the exception at line 473.
3. **An error of the JVM that is no out of memory error: one entry.** It passes both catches, which take exceptions only, and is caught in `Dispatcher.processRequest`, `src/java/org/apache/cassandra/transport/Dispatcher.java:429`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, at line 436. That method passes a handler of the client's channel to `ErrorMessage.fromException` at lines 443 and 444: `ExceptionHandlers.getUnexpectedExceptionHandler`, `src/java/org/apache/cassandra/transport/ExceptionHandlers.java:185`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`. The handler logs the error once, at ERROR at line 271, or at DEBUG at line 191 where the address of the client lies in a subnet that the setting `client_error_reporting_exclusions` lists, and line 473 then logs nothing.

Each entry holds the stack trace. These files are the same on the line now as at `ffa1bc742d`, the commit DEC-JVMEM-0010 read them in, and as in the base of the line, and that record gives the rest of the handling. They were not read in Apache Cassandra now. [PRINCIPLE-036](../../process/principles.md#principle-036) lets a node log an unexpected server error for each failing request, and asks for this assessment:

1. **Why it is unexpected.** The Java SE documentation of `RuntimeMXBean` names no exception for `getStartTime` or for `getUptime`, no JVM is known to throw from either, and no statement of a client causes it. The table has no expected failure that takes this path: a write, a truncation and a read without a grant are refused by Apache Cassandra with request errors that it does not log at ERROR.
2. **What bounds how often it fires.** The entries are logged for a read of a client that fails: at most two for each failed request, by the count above. So the rate is at most twice the rate at which clients with a grant send reads of the table, a page of a paged statement counted as a request, while the fault lasts. The table adds no other bound, as the two JVM tables add none.
3. **What the log holds if it fires on every request.** The class name of what was thrown, its message and its stack trace. They come from the JVM's bean and hold no user data.

## 9. Compatibility

1. **Surfaces touched.** Virtual tables: one new table of `system_views`. No on-disk format, no message between nodes, no schema table, no gossip state, no setting, no JMX MBean, no metric and no nodetool command changes. No version number that Apache Cassandra owns is touched ([PRINCIPLE-006](../../process/principles.md#principle-006)).
2. **What the change writes to shared state.** Nothing. The definition of the table is built in the memory of each node at startup. It is not written to the schema tables, to a data file or to the commit log, and no node sends it to another. A grant an operator gives on the table by name is a row that Apache Cassandra writes to its auth tables in its own form.
3. **Stored and sent forms.** None. The change stores no form and sends none, so no version is recorded ([PRINCIPLE-084](../../process/principles.md#principle-084)), no reader meets a value another release wrote ([PRINCIPLE-085](../../process/principles.md#principle-085)), no file is read back after a crash ([PRINCIPLE-086](../../process/principles.md#principle-086), [PRINCIPLE-087](../../process/principles.md#principle-087)), and no state is kept when a write is applied ([PRINCIPLE-088](../../process/principles.md#principle-088)).
4. **Mixed-version cluster.** The feature is not held back, by the exception of section 2. A node without the table refuses a read of it with `table jvm_runtime does not exist`, as it refuses a read of any table it does not have: `Schema.validateTable`, `src/java/org/apache/cassandra/schema/Schema.java:429`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, throws that text at line 440. The base, Apache Cassandra cassandra-5.0 at `76550e931481`, has the same text at the same line, and so have Apache Cassandra 5.0 now, `Schema.validateTable`, `src/java/org/apache/cassandra/schema/Schema.java:429`, Apache Cassandra cassandra-5.0 at `40eeff3127b9`, and the release Apache Cassandra 5.0.9, `Schema.validateTable`, `src/java/org/apache/cassandra/schema/Schema.java:429`, Apache Cassandra cassandra-5.0 at `b5f2a54210d5`, the commit of the release tag `cassandra-5.0.9`. The file of that path in Apache Cassandra cassandra-6.0 at `bf3884f0d7ac` and in Apache Cassandra trunk at `15820fea30cb` does not hold the text, and this record states the text for the code of the 5.0 line only. During a rolling upgrade a client sees the row or the refusal by the node its driver sends the statement to. The surfaces that list the tables a node holds differ in the same way: each node lists what it holds, so a tool that reads the list from one node learns nothing about another. No state of the table passes between nodes (REQ-JVMRT-006, REQ-JVMRT-014).
5. **Upgrade.** No step and no prerequisite. A node holds the table from the moment it runs a release with it.
6. **Rollback and moving back to Apache Cassandra.** One step, and only where a grant names the table: before the last node that has the table moves back, an operator lists the grants on the table and revokes every permission of each, as a superuser, on a node that has the table. The table leaves no file, no schema row and no setting behind. The reference page and `NEWS-chronitondb.txt` name the step (REQ-JVMRT-015, REQ-JVMRT-016), and REQ-JVMRT-022 states as whom and to which node an operator sends its two statements. A node without the table refuses a `GRANT` or a `REVOKE` that names it with `Resource <table system_views.jvm_runtime> doesn't exist`: `PermissionsManagementStatement.validate`, `src/java/org/apache/cassandra/cql3/statements/PermissionsManagementStatement.java:45`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, throws that text at line 58. The base, Apache Cassandra cassandra-5.0 at `76550e931481`, has the same text at the same line, and so have Apache Cassandra 5.0 now, `PermissionsManagementStatement.validate`, `src/java/org/apache/cassandra/cql3/statements/PermissionsManagementStatement.java:45`, Apache Cassandra cassandra-5.0 at `40eeff3127b9`, and the release Apache Cassandra 5.0.9, `PermissionsManagementStatement.validate`, `src/java/org/apache/cassandra/cql3/statements/PermissionsManagementStatement.java:45`, Apache Cassandra cassandra-5.0 at `b5f2a54210d5`, the commit of the release tag `cassandra-5.0.9`. So a grant that was not revoked stays as a row of the auth tables until `DROP ROLE` of its role removes it. `JvmRuntimeUpgradeTest.testGrantLeftOnTheTableAfterMovingBack` shows on nodes of Apache Cassandra 5.0.9 what such a row does. A prepared statement on the table needs no step. A node writes each statement that a client prepares to its own table `system.prepared_statements`, in `QueryProcessor.storePreparedStatement`, `src/java/org/apache/cassandra/cql3/QueryProcessor.java:818`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, at line 833, and prepares each of them again when it starts: `CassandraDaemon.setup`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:229`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, at line 377. A node without the table cannot prepare a statement on the table again. `QueryProcessor.preloadPreparedStatements`, `src/java/org/apache/cassandra/cql3/QueryProcessor.java:171`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, catches the refusal at line 189, logs one WARN for the statement at line 192, which starts with `Prepared statement recreation error, removing statement`, and removes the statement from that table at line 193. The base, Apache Cassandra cassandra-5.0 at `76550e931481`, has the same code at the same lines, and so have Apache Cassandra 5.0 now, `QueryProcessor.preloadPreparedStatements`, `src/java/org/apache/cassandra/cql3/QueryProcessor.java:171`, Apache Cassandra cassandra-5.0 at `40eeff3127b9`, and the release Apache Cassandra 5.0.9, `QueryProcessor.preloadPreparedStatements`, `src/java/org/apache/cassandra/cql3/QueryProcessor.java:171`, Apache Cassandra cassandra-5.0 at `b5f2a54210d5`. So a node that moves back logs one WARN at its start for each prepared statement on the table that the preload of that start reaches, and removes that statement. The preload does not reach every stored statement in one case. `SystemKeyspace.loadPreparedStatements`, `src/java/org/apache/cassandra/db/SystemKeyspace.java:1926`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, stops at line 1962, with a WARN of its own at line 1953, once the statements it has prepared are together larger than 1.1 times the size of the prepared statement cache, which it tests at line 1946. A statement on the table that the preload has not reached by then gets no WARN at that start and stays in `system.prepared_statements`. The base, Apache Cassandra cassandra-5.0 at `76550e931481`, has the same code at the same lines, and so has Apache Cassandra 5.0 now, `SystemKeyspace.loadPreparedStatements`, `src/java/org/apache/cassandra/db/SystemKeyspace.java:1926`, Apache Cassandra cassandra-5.0 at `40eeff3127b9`. The release Apache Cassandra 5.0.9 has the same code 27 lines earlier in the file, `SystemKeyspace.loadPreparedStatements`, `src/java/org/apache/cassandra/db/SystemKeyspace.java:1899`, Apache Cassandra cassandra-5.0 at `b5f2a54210d5`. The reference page and `NEWS-chronitondb.txt` say so. No planned test reads this.
7. **Runbook entries.** The step of item 6 in `NEWS-chronitondb.txt`, under moving back, with the WARN of item 6 for a prepared statement on the table, and the line on a rolling upgrade under upgrading.
8. **How the feature is removed.** It has no switch and no object that uses it. A release without the table does not have it, and the step of item 6 removes the one thing an operator may have added for it.
9. **Schema state.** The table is a definition the project adds to a keyspace that Apache Cassandra defines in code, on every node. That is the exception to [PRINCIPLE-003](../../process/principles.md#principle-003) and to the edge of [PRINCIPLE-089](../../process/principles.md#principle-089) that section 2 states.
10. **Names.** The table name and the three column names are kept for the whole line once a release ships them ([PRINCIPLE-082](../../process/principles.md#principle-082)). DEC-JVMRT-0002 fixed them with that in view.
11. **A setting that differs between nodes.** None exists, so [PRINCIPLE-024](../../process/principles.md#principle-024) has nothing to answer.
12. **The other lines.** The issue carries the one line label `chronitondb-sandbox`. No other line is changed. An import from Apache Cassandra that brings a table named `jvm_runtime` into `system_views` would stop a node at startup, which problem 1 names.

## 10. Threat model and security

The one new entry point is a CQL statement on the table ([PRINCIPLE-041](../../process/principles.md#principle-041)). It is a statement of Apache Cassandra on a new table, and the change adds no syntax, no setting, no command, no file and no network listener.

| STRIDE | Answer |
|---|---|
| Spoofing | No new identity and no new way to log in. The statement runs as the role of its connection. |
| Tampering | The table is read only. A plain write reaches `AbstractVirtualTable.apply`, `src/java/org/apache/cassandra/db/virtual/AbstractVirtualTable.java:126`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, which throws at line 128, and a truncation reaches `AbstractVirtualTable.truncate`, at line 132 of the same file, which throws at line 134. Apache Cassandra refuses a write with a timestamp of its own, a write with a time to live and a conditional write to a virtual table earlier, with texts of their own: `ModificationStatement.validate`, `src/java/org/apache/cassandra/cql3/statements/ModificationStatement.java:271`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, at lines 277 to 279. A role without the permission to modify the table gets the unauthorized error before any of these. The change adds no code to these paths (REQ-JVMRT-010). A schema statement on the table is refused by Apache Cassandra for the whole keyspace, in `AlterSchemaStatement.execute`, `src/java/org/apache/cassandra/cql3/statements/schema/AlterSchemaStatement.java:107`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, at lines 110 and 114, and no code of the change takes part in that. |
| Repudiation | A read of the table is a statement like any other, so the audit log of Apache Cassandra records it where an operator has turned that log on. The change adds no audit entry. |
| Information disclosure | The row holds when the JVM started and how long it has run. A role learns nothing about data it cannot read ([PRINCIPLE-045](../../process/principles.md#principle-045)). Who may read the row is set by the permission check of a table of `system_views`: REQ-JVMRT-009. The same uptime is already open to a role with JMX access, through `nodetool info`. |
| Denial of service | A read of all rows or of the key `local` costs two calls to the JVM and one row. A read of any other key costs one comparison of keys and no call (REQ-JVMRT-019). One page of a statement builds the row at most once, whatever list of keys the statement carries, as item 1 below shows. A statement that is fetched in pages builds the row again for each page that reads all rows or the key `local`, and each page a client fetches is a request that the client sends ([Expected cost](#expected-cost)). A client with a grant can send statements and fetch pages at the rate it can send any request. |
| Elevation of privilege | The change adds no permission, no new kind of resource and no role. The table is a data resource, as every table is, and a grant can name it (section 9, items 2 and 6). |

1. **Input it parses, and its bound.** None of its own. Apache Cassandra parses the statement. The one value a client supplies for the table is a key in the `WHERE` clause. The table bounds its own work on that value before the work ([PRINCIPLE-043](../../process/principles.md#principle-043)): it compares the key with `local` and calls the JVM only for that key (REQ-JVMRT-018, REQ-JVMRT-019). A list of keys with `IN` cannot multiply that work, because Apache Cassandra builds the keys of a statement as a sorted set, which holds no key twice, before it makes the reads: `PartitionKeySingleRestrictionSet.values`, `src/java/org/apache/cassandra/cql3/restrictions/PartitionKeySingleRestrictionSet.java:88`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, takes them from `MultiCBuilder.build`, `src/java/org/apache/cassandra/db/MultiCBuilder.java:173`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, which returns a `NavigableSet`. Within one page the pager of the key `local` is asked once: `MultiPartitionPager.PagersIterator.computeNext`, `src/java/org/apache/cassandra/service/pager/MultiPartitionPager.java:191`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, asks the pager of one key at lines 213 to 217, and at lines 203 to 207 it ends the page when the page is full or goes on to the next pager that has not ended. The pager of `local` has by then filled the page or returned fewer rows than it was asked for, which ends it. What still grows with the list is Apache Cassandra's own work for each key of a `SELECT`, which is the same for every table. `SelectStatement.getSliceCommands`, `src/java/org/apache/cassandra/cql3/statements/SelectStatement.java:713`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, checks the number of keys against its guardrail at line 722. That guardrail is off unless an operator sets it: its two thresholds are -1 by default, in the fields `Config.partition_keys_in_select_warn_threshold` and `Config.partition_keys_in_select_fail_threshold`, `src/java/org/apache/cassandra/config/Config.java:880` to `881`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`. It binds an ordinary user only: `Guardrail.enabled`, `src/java/org/apache/cassandra/db/guardrails/Guardrail.java:93`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, at line 95. The change adds nothing to that work. These files are the same in the base of the line. They were not read in Apache Cassandra now.
2. **Code loaded by a name a client supplies.** None ([PRINCIPLE-042](../../process/principles.md#principle-042)).
3. **Permissions.** A superuser may read the table. Another role needs `SELECT` on the table or on the keyspace `system_views`. A grant of `SELECT` on all keyspaces does not let a role read it. This is Apache Cassandra's check for a system keyspace: `ClientState.ensurePermission`, `src/java/org/apache/cassandra/service/ClientState.java:475`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, asks at lines 495 to 498 for the permission on the table or on its keyspace and leaves a grant on all keyspaces out, for every keyspace that `SchemaConstants.isSystemKeyspace`, `src/java/org/apache/cassandra/schema/SchemaConstants.java:144`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, names, the virtual keyspaces among them. All of this holds on a node whose authorizer requires authorization. On a node whose authorizer requires none, every client reads the table, as it reads every table: the same method returns at line 477, before any check. That is the default, since `AuthConfig.applyAuth`, `src/java/org/apache/cassandra/auth/AuthConfig.java:41`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, takes `AllowAllAuthorizer` at line 73 where no authorizer is set. The files are the same in the base of the line and were not read in Apache Cassandra now. The tests of REQ-JVMRT-009 prove each grant and each refusal for this table, the refusals as negative tests. The check is Apache Cassandra's own, in the statement's authorise step ([PRINCIPLE-090](../../process/principles.md#principle-090)).
4. **Limits.** The change adds none.
5. **How errors map to client errors.** A write or a truncation: the request error that Apache Cassandra gives that statement on a read only virtual table. A read without a grant: Apache Cassandra's unauthorized error. A call to the JVM that throws: a server error, as section 8 says.

## 11. Dependencies

No new dependency. `java.lang.management` is part of the JDK of the line.

## 12. Compliance impact

The table holds two values of the JVM and no user data, so the change makes no copy of user data and nothing has a lifetime to state ([PRINCIPLE-047](../../process/principles.md#principle-047)). It adds no log line, no metric label and no audit event, calls no hash, cipher or random API, stores nothing, and adds no dependency. Access control is that of a table of `system_views` (section 10). Data residency, backups, snapshots, erasure, masking and retention have nothing of the change to cover, since it writes no file. For operators: the feature has no setting, and a role reads the table with `SELECT` on it or on `system_views`.

## 13. Documentation

The change adds or edits these pages, in the pull request of the code ([PRINCIPLE-077](../../process/principles.md#principle-077)):

1. `docs/reference/virtual-tables/jvm-runtime.md`, new, from the skeleton [page-jvm-runtime.md](page-jvm-runtime.md). It names the table `system_views.jvm_runtime` and the columns `key`, `started_at` and `uptime_millis` with their types and meanings (REQ-JVMRT-013). It says that `started_at` is the start of the JVM, which is before the node serves requests, that the two values are not promised to add up to the time of the read, and that a tool tells a restarted node by a `started_at` that differs from the one it read from the same node before. It says that a statement which is fetched in pages is read again for each page, and that such a statement still returns the row once. Its example says that the sample shows the shape of the answer and not the values of a reader's node. It says who may read the table. It gives the error texts `Modification is not supported by table system_views.jvm_runtime` and `Truncation is not supported by table system_views.jvm_runtime` (REQ-JVMRT-010), and `table jvm_runtime does not exist` (REQ-JVMRT-014). It names the step for moving back (REQ-JVMRT-015). It says that an operator sends both statements of the step as a superuser, to a node that has the table, on a line that names REQ-JVMRT-022. It says what a node without the table does at its start with a prepared statement on the table.
2. `NEWS-chronitondb.txt`, edited: one entry under new features, one under upgrading and one under moving back, which names the step (REQ-JVMRT-016) and the WARN that a node without the table logs at its start for each prepared statement on the table that the preload of that start reaches.
3. `docs/delta/jvm-runtime-view.md`, new, and its row in the index of `docs/delta/README.md` (REQ-JVMRT-020).

Failure behaviour, as the reference page states it: a read on a node without the table is refused, a write or a truncation is refused, a read without a grant is refused, and a read during which a call to the JVM throws fails with a server error. A node that is down answers nothing, as for any statement, and a node that restarts shows the start of its new JVM.

Known limitations. Each node shows its own JVM only, and the row does not name the node. So a tool that follows a rolling restart sends the read to each node in turn, and a client whose driver picks the node by itself does not know whose row it got. The table shows the start of the JVM and not the moment the node began to serve requests.

## 14. Testing

The levels follow [testing.md](../../process/testing.md#test-depth). The change is one a client and an operator can observe, so it is proven through running nodes and, beside that, by unit tests. Every unit test class runs on the options of `test-latest`, and every in-JVM distributed test on the latest configuration, on the Java version of the line.

Nothing of the feature runs across nodes: each node answers from its own JVM and no replica takes part (REQ-JVMRT-006). So a run at replication factor 1 and 3 on the same data and a run across two data centres do not apply, because the table holds no replicated data ([PRINCIPLE-061](../../process/principles.md#principle-061)). The in-JVM cluster tests run on two nodes and read the table on each.

This item adds no scenario, under waiver 1 of [Waivers](#waivers). Every requirement has one row in `ac-coverage.md` that names its JUnit test.

Merged tests of the project whose expected value changes ([PRINCIPLE-065](../../process/principles.md#principle-065)). Three merged tests pin the complete list of the tables of `system_views`. The old expectation is no longer right in each, because the node now holds one more table and each test fails on any list that differs. Each gains one line and loses none:

1. `JvmMemoryPoolsTableTest.testSystemViewsListsEveryStockTableAndTheView`, `test/unit/org/chronitondb/virtual/JvmMemoryPoolsTableTest.java:207`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, of the class `org.chronitondb.virtual.JvmMemoryPoolsTableTest`: its expected list changes from the stock tables, `jvm_memory_pools` and `jvm_garbage_collectors` to those and `jvm_runtime`, by the added line `expected.add(JvmRuntimeTable.TABLE_NAME)` after line 215.
2. `JvmGarbageCollectorsTableTest.testSystemViewsListsEveryEarlierTableAndTheView`, `test/unit/org/chronitondb/virtual/JvmGarbageCollectorsTableTest.java:167`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, of the class `org.chronitondb.virtual.JvmGarbageCollectorsTableTest`: its expected list changes from the tables before the garbage collectors table and that table to those and `jvm_runtime`, by the added line `expected.add("jvm_runtime")` after line 174. That file names each table by its text and not by the constant of a table class, so the added line does too.
3. `JvmViewsDriverTest.expectedSystemViews`, `test/distributed/org/chronitondb/virtual/test/JvmViewsDriverTest.java:349`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, of the class `org.chronitondb.virtual.test.JvmViewsDriverTest`: the set it returns changes from the stock tables and the two JVM tables to those and `jvm_runtime`, by the added line `expected.add(JvmRuntimeTable.TABLE_NAME)` after line 353. The assertions that compare with that set are at lines 260 and 296 of the same file, in `JvmViewsStandInBeansTest` at line 175 and in `JvmViewsRestartTest` at line 111. No line of those two other files changes.

No other assertion, expected value or error text of a merged test changes. No pre-existing test file of Apache Cassandra changes: no test file and no test data file of Apache Cassandra pins the complete list of the tables of `system_views`, so no Pinned listing line stands here.

Merged tests prove REQ-JVMRT-011 and REQ-JVMRT-021, with the one line each of the three gains. This item adds no further copy of the list.

1. REQ-JVMRT-011, the list. `JvmMemoryPoolsTableTest.testSystemViewsListsEveryStockTableAndTheView` and `JvmGarbageCollectorsTableTest.testSystemViewsListsEveryEarlierTableAndTheView` pin the list on a unit test node, and `JvmViewsDriverTest.testEveryOtherTableOfSystemViewsIsListedAndAnswers` pins it through the driver on each node of a cluster. A breach is a table that is missing from the list.
2. REQ-JVMRT-021, the reads. `JvmViewsDriverTest.testEveryOtherTableOfSystemViewsIsListedAndAnswers` reads every table of Apache Cassandra in `system_views` on each node of an in-JVM cluster, the two CIDR tables among them: its loop at line 298 of the file named above leaves no table out. `JvmViewsOnTheRealJvmTest.testTheTablesThatNeedTheCidrAuthorizerAnswerBesideBothViews`, `test/distributed/org/chronitondb/virtual/test/JvmViewsOnTheRealJvmTest.java:99`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, reads the two CIDR tables and both JVM tables on each node of an in-JVM cluster. The nodes of both tests go through the startup of the server. A breach is a read that fails.
3. The two unit tests of item 1 read the tables too, and leave the two CIDR tables out: their loops, at line 218 of `JvmMemoryPoolsTableTest.java` and line 177 of `JvmGarbageCollectorsTableTest.java`, skip the two names that each class holds in a constant of its own, `JvmMemoryPoolsTableTest.NEEDS_CIDR_AUTHORIZER`, `test/unit/org/chronitondb/virtual/JvmMemoryPoolsTableTest.java:93`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, and the constant of the same name at line 74 of `JvmGarbageCollectorsTableTest.java`, because their node does not set up a CIDR authorizer. So they prove REQ-JVMRT-021 for the other tables only, and the two tests of item 2 prove it for every table.

The tests of the table stand in classes of their own. The merged test classes of the two JVM tables change only by the three lines named above, so no other assertion of a merged test has to be named and reviewed as a change.

What each new test reads and what a breach looks like there:

1. `org.chronitondb.virtual.JvmRuntimeTableTest`, a unit test on a node of `CQLTester` with the native protocol, on the real JVM. `testNodeHoldsTheTableAndAnswersARead` starts the node and reads the table through the driver: a breach is a node that does not start or a read that fails (REQ-JVMRT-001, problem 1). `testTableHasTheKeyAndTheTwoColumns` reads `system_virtual_schema.columns`: a breach is a column that is missing, extra, of another type or of another kind (REQ-JVMRT-002). `testReadGivesOneRowWithTheKeyLocal` reads all rows, and the key `local`: a breach is no row, a second row or another key (REQ-JVMRT-003). `testReadOfAnotherKeyGivesNoRow` reads another key alone, and a list of many keys with `local` among them: a breach is a row for the other key, or anything but the one row for the list (REQ-JVMRT-018). `testRowShowsTheStartTimeAndTheUptimeOfTheSameJvm` reads the bean of the test JVM before and after the read: a breach is a `started_at` that is not the bean's start time, or an `uptime_millis` outside the two readings of the bean (REQ-JVMRT-004, REQ-JVMRT-005, problem 2). `testWritesAndTruncationAreRefused` sends an insert, an update, a delete and a truncation: a breach is one that is accepted, a write refused with another text than `Modification is not supported by table system_views.jvm_runtime`, or a truncation refused with another text than `Truncation is not supported by table system_views.jvm_runtime` (REQ-JVMRT-010, problem 5).
2. `org.chronitondb.virtual.JvmRuntimeRowsTest`, a unit test with no node, on a stand in bean given to the second constructor. `testRowHoldsTheGivenStartTimeAndUptime` gives the bean a start time and an uptime that differ, and in further runs 0 and the largest `bigint` for each: a breach is a column that holds the other value, a value in another unit or a changed value (REQ-JVMRT-004, REQ-JVMRT-005, problem 2). `testSecondReadTakesTheValuesOfTheSecondRead` changes the bean between two reads: a breach is a second read that shows the first values (REQ-JVMRT-008). `testReadOfAnotherKeyMakesNoCallToTheBean` counts the calls the stand in bean receives during a read of another key: a breach is any call (REQ-JVMRT-019). `testNoThreadAndNoTaskWhileNoReadRuns` makes the three checks that the test of the garbage collectors table makes, from `JvmGarbageCollectorsRowsTest.assertNoThreadOfTheView`, `test/unit/org/chronitondb/virtual/JvmGarbageCollectorsRowsTest.java:220`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, on: no thread of the JVM runs code of the table class, reads made in a thread group of their own leave no thread in that group, and the class file of the table names none of the classes of a fixed list that start a thread or schedule a task. A breach is any of the three (REQ-JVMRT-007, problem 9). `testReadPassesOnWhatACallThrows` makes the stand in bean throw from each of the two calls, once an exception and once an error of the JVM that is no out of memory error: a breach is a read that returns a row or throws another object than the one the bean threw (REQ-JVMRT-012). This is the one injected failure of the plan, since the real bean cannot be made to throw. `testBuildingTheTableMakesNoCallToTheBean` builds the table on a bean that fails every call: a breach is a constructor that throws (REQ-JVMRT-001, problem 1).
3. `org.chronitondb.virtual.JvmRuntimePermissionsTest`, a unit test on a node with authentication and authorisation on. `testReadNeedsTheGrantsOfATableOfSystemViews`: a breach is a role that reads the table with no grant, with a grant on all keyspaces or with a grant on another table of `system_views`, or a role that cannot read it with a grant on the table or on `system_views` (REQ-JVMRT-009, problem 5).
4. `org.chronitondb.virtual.JvmRuntimePageTest`, a unit test that reads the reference page, `NEWS-chronitondb.txt` and the delta entry as text from the project root, and the columns from a node. `testPageNamesTheTableAndEachColumnWithItsTypeAndMeaning`: a breach is a column of the node that the page does not name with its type, a column of the page that the node does not have, or a column whose meaning on the page is empty (REQ-JVMRT-013, problem 8). `testExampleStatementsRunAndTheSampleShowsTheColumnsInTheirOrder` takes each `SELECT` statement of the page's Example section, runs it on the node, and compares the header of the sample with the columns of a read on the node, as the test of the same name does for the pages of the two JVM tables: a breach is a count of statements other than two, a statement that the node refuses, or a header with other columns or another order than the read (problem 8). `testPageSaysWhatANodeWithoutTheTableAnswers`: a breach is a page without the text `table jvm_runtime does not exist` (REQ-JVMRT-014). `testPageNamesTheStepForMovingBack` and `testNewsNamesTheStepForMovingBack`: a breach is a file without the texts `LIST ALL PERMISSIONS ON system_views.jvm_runtime NORECURSIVE` and `REVOKE ALL PERMISSIONS ON system_views.jvm_runtime FROM` (REQ-JVMRT-015, REQ-JVMRT-016, problem 7). These two tests read text only, and test 6 runs the two statements. `testDeltaEntryNamesTheHookAndTheListing`: a breach is a delta entry without `SystemViewsKeyspace.java`, `JvmRuntimeTable` or `system_virtual_schema.tables` (REQ-JVMRT-020).
5. `org.chronitondb.virtual.test.JvmRuntimeNodesTest`, an in-JVM distributed test on two nodes, through the Java driver, each session bound to one node. `testEachNodeAnswersThroughTheDriver` reads the table on each node, as a simple and as a prepared statement and with a page size of one, and reads `DESCRIBE` and the driver's schema metadata: a breach is a node that does not answer, a second row, or a definition that differs between the nodes (REQ-JVMRT-001, REQ-JVMRT-002, REQ-JVMRT-003). `testBeanGivenToOneNodeShowsOnThatNodeOnly` puts a table on a stand in bean in the place of `system_views.jvm_runtime` on one node, the way `JvmViewsStandInBeansTest.useBeans`, `test/distributed/org/chronitondb/virtual/test/JvmViewsStandInBeansTest.java:369`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, does it for the two JVM tables: it builds the keyspace again with its other tables as they are and registers it. So the test reads `system_views.jvm_runtime` itself, and no file of Apache Cassandra gains a seam for it. A breach is the stand in values on the other node, or the real values on the node that has the stand in (REQ-JVMRT-006). The nodes of an in-JVM cluster share one JVM, so the stand in is what tells them apart. The Python test below proves the same on real processes.
6. `org.chronitondb.virtual.test.JvmRuntimeAuthTest`, an in-JVM distributed test on two nodes with `PasswordAuthenticator` and `CassandraAuthorizer`. `testGrantsAndRefusalsOnEachNode`: a breach is the same as in test 3, on either node, or a `GRANT` or a `REVOKE` on the table by name that fails (REQ-JVMRT-009, problem 5). `testTheStepForMovingBackRemovesEveryGrantOnTheTable` creates a role, grants it `SELECT` on the table and runs the two statements of the step as a superuser, the `REVOKE` with the name of that role: a breach is a listing that does not show the role before the `REVOKE`, a statement that fails, or a listing that still shows the role after it (REQ-JVMRT-015, problem 7). Both nodes of the test have the table, so the test sends the step as REQ-JVMRT-022 says. For that requirement it shows that the step works when it is sent so, and a breach is a statement of the step that fails there (REQ-JVMRT-022).
7. `org.chronitondb.virtual.upgrade.JvmRuntimeUpgradeTest`, an in-JVM upgrade test on two nodes with `PasswordAuthenticator` and `CassandraAuthorizer`, from Apache Cassandra 5.0.9, the release that `JvmViewsUpgradeTest` starts from, to the change and back. `testTableOnEachNodeThroughUpgradeAndRollback`: a breach is a node of 5.0.9 that answers a read of the table with anything but `table jvm_runtime does not exist`, a node of the change that does not answer, a mixed cluster that fails a read or a write of a user table, or a row of a user table that is not read back after the rollback (REQ-JVMRT-014, problem 6). `testGrantLeftOnTheTableAfterMovingBack` grants a role `SELECT` on the table and on a user table while every node runs the change, and moves every node back with the grant in place: a breach is a node of 5.0.9 that does not start, a role that cannot log in or cannot read the user table, a listing of the role's permissions without the row of the table, a `REVOKE` that names the table and answers anything but `Resource <table system_views.jvm_runtime> doesn't exist`, or a row that `DROP ROLE` leaves behind (problem 7). For REQ-JVMRT-022 it shows why the requirement names a node that has the table, and a breach is a node of 5.0.9 that accepts the `REVOKE` (REQ-JVMRT-022). No planned test sends the two statements of the step as a role that is no superuser, so no test shows what such a role is answered.
8. `test/distributed/org/chronitondb/virtual/python/jvm_runtime_test.py`, a Python distributed test on two real node processes on one host, which [testing.md](../../process/testing.md#test-depth) asks for where `cqlsh` and real processes are concerned. It is no class, so it stands in no list below, and the Planned file list names it. It runs with the line's other Python distributed tests, on Apache Cassandra's cassandra-dtest and ccm, in the developer's and the tester's test runs. `test_cqlsh_reads_and_describes_the_table_on_each_node`: a breach is a `cqlsh` read or a `DESCRIBE` that fails on a node. `test_each_node_process_shows_its_own_start_and_uptime` starts the two nodes ten seconds or more apart: a breach is a node whose `started_at` lies outside the time between the moment the test asked that node to start and the moment its first read returned, by the clock of the host both nodes run on. `test_a_restarted_node_shows_a_new_start_and_a_smaller_uptime` restarts one node, as in the rolling restart of the issue: a breach is a restarted node whose `started_at` is the one it showed before the restart or whose `uptime_millis` is not smaller than before, or a node that was not restarted whose `started_at` changed (acceptance criteria 1 and 2, REQ-JVMRT-006).

The code review reads what no test shows: that the code which builds the row holds no catch (REQ-JVMRT-012), that no field of the class, static or not, keeps a value of the bean (REQ-JVMRT-008), that the class reads no setting and no system property and the change adds no command and no MBean (REQ-JVMRT-017), and that no code of the server calls the constructor that takes a supplier (REQ-JVMRT-006).

The parity suite does not exist on this line yet. Until it exists, the stock suites named below pass unchanged, as exit criterion 4 of [testing.md](../../process/testing.md#exit-criteria) says.

### Tests for this change

org.chronitondb.virtual.JvmRuntimeTableTest
org.chronitondb.virtual.JvmRuntimeRowsTest
org.chronitondb.virtual.JvmRuntimePermissionsTest
org.chronitondb.virtual.JvmRuntimePageTest
org.chronitondb.virtual.test.JvmRuntimeNodesTest
org.chronitondb.virtual.test.JvmRuntimeAuthTest
org.chronitondb.virtual.upgrade.JvmRuntimeUpgradeTest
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
org.apache.cassandra.cql3.statements.DescribeStatementTest
org.apache.cassandra.auth.GrantAndRevokeTest
org.apache.cassandra.db.virtual.SettingsTableTest

### Apache Cassandra suites run unchanged

org.apache.cassandra.cql3.statements.DescribeStatementTest
org.apache.cassandra.auth.GrantAndRevokeTest
org.apache.cassandra.db.virtual.SettingsTableTest
org.apache.cassandra.db.virtual.GossipInfoTableTest
org.apache.cassandra.index.sai.virtual.IndexesSystemViewTest
org.apache.cassandra.distributed.test.VirtualTableLogsTest

### Tracing test

does not apply, because a read of the table takes no decision and no fallback and adds no step of its own to a request, so the change adds no trace event and Apache Cassandra's tracing of the read is unchanged

### Formats and configurations

no

## 15. Not covered and follow-ups

1. **A cluster wide view.** The table shows the node that is read. One statement that lists the start time of every node is not part of this item: DEC-JVMRT-0001 chose a table each node answers for itself, with no message between nodes.
2. **The moment a node began to serve requests.** The table shows the start of the JVM. A value for the moment the node was ready is not part of this item, since the issue asks for when the node last started and how long it has been up, and DEC-JVMRT-0001 took both from the JVM.
3. **The table `system_views.local` of Apache Cassandra 6.0.** It exists in Apache Cassandra cassandra-6.0 and trunk and holds no start time or uptime (point 2 of section 4). This item changes no line but `chronitondb-sandbox`. Whether a 6.0 line gets the table of this record is a later item of its own.
4. **A switch.** DEC-JVMRT-0003 put it out. A switch would need the project's own configuration file, which no line has yet ([PRINCIPLE-026](../../process/principles.md#principle-026)).

No fault and no gap in Apache Cassandra's code was met on the way.

## New terms

None.

## Where problems could occur

Worst case first.

1. **A node does not start.** Every node of a release with the table exits during its start if the constructor or the static initialiser of `JvmRuntimeTable` throws, since the node builds the tables of `system_views` once at startup: `CassandraDaemon.setupVirtualKeyspaces`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:534`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, registers `SystemViewsKeyspace.instance` at line 537. An import from Apache Cassandra that adds a table named `jvm_runtime` to `system_views` stops the start the same way: `VirtualKeyspace.VirtualKeyspace`, `src/java/org/apache/cassandra/db/virtual/VirtualKeyspace.java:36`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, builds the tables with `Tables.of` at line 41, and `Tables.Tables`, `src/java/org/apache/cassandra/schema/Tables.java:50`, ChronitonDB chronitondb-sandbox at `8f17d144ac06`, builds a map of the tables by name that refuses a second entry for one name. The base, Apache Cassandra cassandra-5.0 at `76550e931481`, and Apache Cassandra cassandra-5.0 at `40eeff3127b9` have the three at the same lines. Apache Cassandra 6.0 has them at `CassandraDaemon.setupVirtualKeyspaces`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:641`, Apache Cassandra cassandra-6.0 at `bf3884f0d7ac`, `VirtualKeyspace.VirtualKeyspace`, `src/java/org/apache/cassandra/db/virtual/VirtualKeyspace.java:39`, Apache Cassandra cassandra-6.0 at `bf3884f0d7ac`, and `Tables.Tables`, `src/java/org/apache/cassandra/schema/Tables.java:63`, Apache Cassandra cassandra-6.0 at `bf3884f0d7ac`. Trunk has them at `CassandraDaemon.setupVirtualKeyspaces`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:641`, Apache Cassandra trunk at `15820fea30cb`, `VirtualKeyspace.VirtualKeyspace`, `src/java/org/apache/cassandra/db/virtual/VirtualKeyspace.java:39`, Apache Cassandra trunk at `15820fea30cb`, and `Tables.Tables`, `src/java/org/apache/cassandra/schema/Tables.java:63`, Apache Cassandra trunk at `15820fea30cb`.
2. **The table shows a wrong value.** An operator reads a start time or an uptime that is not what the JVM reports: the two values swapped, seconds in place of milliseconds, a value kept from an earlier read, or the values of another node. An operator who follows a rolling restart could then take a node for restarted that was not, or restart one twice. It would come from `JvmRuntimeTable.data`.
3. **A read of the table fails.** An operator sees a server error in place of the row, and the node logs it at ERROR for each failing request, in one or two entries as section 8 counts them, so a tool that polls the table adds ERROR entries while the fault lasts. It would come from a fault of the table class or from a JVM that throws from one of the two calls.
4. **Another table of `system_views` is missing or fails.** A monitoring tool sees a table such as `system_views.settings` or `system_views.jvm_memory_pools` missing. It would come from a wrong edit of the list in `SystemViewsKeyspace`.
5. **The values reach a role that should not see them, or a client writes to the table.** It would come from a table class that is not built on Apache Cassandra's read only virtual table.
6. **A read is refused during a rolling upgrade.** A tool whose driver sends the read to a node without the table sees `table jvm_runtime does not exist` until every node has it. A tool that follows a rolling upgrade with the table meets exactly this.
7. **A grant on the table cannot be revoked after moving back.** A node without the table refuses a `REVOKE` that names it, so a grant not revoked before moving back stays in the auth tables.
8. **The reference page names the table or a column wrongly, or an operator misreads a value.** An operator copies a statement from the page and it fails, takes `started_at` for the moment the node began to serve requests, adds the two values and expects the time of the read, or takes the row of the node that happened to answer for the row of another node.
9. **The table does work when nobody reads it.** An operator sees a thread or a task of the table on a node where nobody reads it.

### Test plan

1. Problem 1: `JvmRuntimeTableTest.testNodeHoldsTheTableAndAnswersARead` starts a node with the table and reads it, and `JvmRuntimeRowsTest.testBuildingTheTableMakesNoCallToTheBean` shows that the constructor cannot fail on the bean. Every test that starts a node catches a name that an import brings twice. These tests run in the developer's test run before each commit, in the tester's run, in the tests of the changed areas on the pull request, and in the full test suites before an import merges and before a release candidate is promoted ([testing.md](../../process/testing.md#when-each-test-runs)).
2. Problem 2: `JvmRuntimeTableTest.testRowShowsTheStartTimeAndTheUptimeOfTheSameJvm` against the real bean, `JvmRuntimeRowsTest.testRowHoldsTheGivenStartTimeAndUptime` and `testSecondReadTakesTheValuesOfTheSecondRead` against set values, `JvmRuntimeNodesTest.testBeanGivenToOneNodeShowsOnThatNodeOnly`, and the Python test on real processes with a restart. They run in the same runs as the tests of problem 1.
3. Problem 3: `JvmRuntimeRowsTest.testReadPassesOnWhatACallThrows` shows that the table passes on what was thrown. No test makes the real JVM throw, since no way to do so is known. It is watched by the ERROR entries of the node.
4. Problem 4: the three merged tests that pin the list of the tables of `system_views`, with the one line each gains, `JvmViewsDriverTest.testEveryOtherTableOfSystemViewsIsListedAndAnswers` and `JvmViewsOnTheRealJvmTest.testTheTablesThatNeedTheCidrAuthorizerAnswerBesideBothViews`, which read every earlier table on the nodes of a cluster, and the merged tests of the two JVM tables, which read their definitions and rows unchanged.
5. Problem 5: `JvmRuntimePermissionsTest`, `JvmRuntimeAuthTest` and `JvmRuntimeTableTest.testWritesAndTruncationAreRefused`.
6. Problem 6: `JvmRuntimeUpgradeTest` shows the refusal on a node without the table, and `JvmRuntimePageTest.testPageSaysWhatANodeWithoutTheTableAnswers` shows that the page states it.
7. Problem 7: `JvmRuntimePageTest.testPageNamesTheStepForMovingBack` and `testNewsNamesTheStepForMovingBack` find the two statements of the step in both files, `JvmRuntimeAuthTest.testTheStepForMovingBackRemovesEveryGrantOnTheTable` runs them on a cluster, and `JvmRuntimeUpgradeTest.testGrantLeftOnTheTableAfterMovingBack` shows what a grant left behind does on nodes without the table.
8. Problem 8: `JvmRuntimePageTest.testPageNamesTheTableAndEachColumnWithItsTypeAndMeaning` compares the page with the columns of a node, and `testExampleStatementsRunAndTheSampleShowsTheColumnsInTheirOrder` runs the two statements of the page's example on a node. That an operator reads the meaning right no test shows: the review of the page reads the sentences on the start of the JVM, on the sum of the two values and on which node a row comes from.
9. Problem 9: `JvmRuntimeRowsTest.testNoThreadAndNoTaskWhileNoReadRuns`, and the code review of the class.

## Planned file list

```
src/java/org/chronitondb/virtual/JvmRuntimeTable.java new
src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java stock
test/unit/org/chronitondb/virtual/JvmRuntimeTableTest.java test
test/unit/org/chronitondb/virtual/JvmRuntimeRowsTest.java test
test/unit/org/chronitondb/virtual/JvmRuntimePermissionsTest.java test
test/unit/org/chronitondb/virtual/JvmRuntimePageTest.java test
test/distributed/org/chronitondb/virtual/test/JvmRuntimeNodesTest.java test
test/distributed/org/chronitondb/virtual/test/JvmRuntimeAuthTest.java test
test/distributed/org/chronitondb/virtual/upgrade/JvmRuntimeUpgradeTest.java test
test/distributed/org/chronitondb/virtual/python/jvm_runtime_test.py test
test/unit/org/chronitondb/virtual/JvmMemoryPoolsTableTest.java test
test/unit/org/chronitondb/virtual/JvmGarbageCollectorsTableTest.java test
test/distributed/org/chronitondb/virtual/test/JvmViewsDriverTest.java test
docs/reference/virtual-tables/jvm-runtime.md new
docs/delta/jvm-runtime-view.md new
docs/delta/README.md edit
NEWS-chronitondb.txt edit
```

The three merged test files of the project are listed for the one line each gains, which section 14 names. The coverage file and the page skeleton next to this record are not in the list: they change only with this record.

### Shared with open items

| Item | Shared file | Kind |
|---|---|---|
| #209 | docs/delta/README.md | soft |

The open pull request of #209 targets the line `chronitondb-6.0`. It adds a row of its own to the index of `docs/delta/README.md` on that line, and this item adds another row on `chronitondb-sandbox`.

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

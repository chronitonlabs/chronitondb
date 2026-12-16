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

# Design: #221 Let operators see a node's dynamic snitch scores with nodetool

| Field | Value |
|---|---|
| Title | Let operators see a node's dynamic snitch scores with nodetool |
| Document type | Specification and description at item level (ISO/IEC/IEEE 15289) |
| Status | Draft |
| Version | 1 |
| Author | Designer: chronitondb-agent |
| Approver | The maintainer who merges the pull request |
| References | Issue #221. Line `chronitondb-sandbox`. Apache base commit `76550e931481e965ae3283d8cf4a59c320d74c55` (Apache Cassandra `cassandra-5.0`). No feature spec and no plan: the one-item path. Decision records [DEC-SNTCH-0001](decisions/DEC-SNTCH-0001-nodetool-gains-the-command-dynamicsnitchscores.md), [DEC-SNTCH-0002](decisions/DEC-SNTCH-0002-the-command-lists-the-nodes-the-snitch-holds-a-score-for.md) and [DEC-SNTCH-0003](decisions/DEC-SNTCH-0003-a-node-with-the-dynamic-snitch-off-answers-in-one-line.md). The coverage file [ac-coverage.md](ac-coverage.md) and the page skeleton [page-dynamicsnitchscores.md](page-dynamicsnitchscores.md). |
| Areas | tools, observability |
| Risk | Normal: the label of the issue. The worst Bug Category of the change is Correctness, a wrong row in the output of the command, which an operator then acts on. The class table of [classification.md](../../process/classification.md#risk) rates an incorrect response Critical. Problem 2 of [Where problems could occur](#where-problems-could-occur) names the fault with its tests. The next worst is a nodetool that refuses every command, problem 1, which this record reads as a response crash of a tool and not as a node that is unavailable, since the node serves its clients as before. Whether the work keeps Normal risk with the first fault named is a question to the maintainers that is open in this version: [section 2](#2-decisions-implemented). The floor of [classification.md](../../process/classification.md#the-floor), which keeps a change to a public interface at Normal risk at least, applies, because the feature adds a nodetool command. No file of the change lies on a path of the Critical floor of that page, and its code takes no part in an area of that floor. |
| Size | Normal: one command class, one hook in one file of Apache Cassandra, a name that is kept for the line once shipped, and tests at five levels. |
| Reach | One area: nodetool. Fork code in the new package `org.chronitondb.nodetool`, and one hook in `org.apache.cassandra.tools`. |
| Touches | public interface (command line tools and arguments), new feature or switch |
| Exceptions | None |

Revision history, one row for each version:

| Version | Date | Change | Decision record |
|---|---|---|---|
| 1 | 2026-12-16 | First version | DEC-SNTCH-0001, DEC-SNTCH-0002, DEC-SNTCH-0003 |

Full history in git: [commits of this file](https://github.com/chronitonlabs/chronitondb/commits/chronitondb-sandbox/docs/design/SNTCH-dynamic-snitch-scores/design-record.md)

Location: `docs/design/SNTCH-dynamic-snitch-scores/`, the directory of the fork feature with the key `SNTCH`, which this record proposes and the merge of its pull request reserves ([feature keys](../../process/additive.md#feature-keys-and-requirement-ids)), with the coverage file `ac-coverage.md` next to it. Every section is filled, or says "does not apply, because" with the reason.

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

A rule of the project is cited by its id from [principles.md](../../process/principles.md), as a link to its entry. This document cites nothing that a reader of the repository cannot open.

The Risk, Size and Reach rows are the item's class, as [classification.md](../../process/classification.md) defines it, and match the issue's `risk:normal`, `size:normal` and `reach:one-area` labels. The issue also carries `kind:additive`, so the item is a fork feature that fits one item. It has no feature spec and no plan. Its requirements carry the ids `REQ-SNTCH-nnn`, and [section 3](#3-apache-cassandra-behaviour-preservation) states the feature class.

The words of this record:

1. "The command" is `nodetool dynamicsnitchscores`.
2. "The node" is the node that nodetool is connected to in a run of the command: the local node, or the one the options `-h` and `-p` name.
3. "The map" is what the JMX attribute `ScoresWithPort` of the node's MBean `org.apache.cassandra.db:type=DynamicEndpointSnitch` returns in a run of the command: one entry for each node the dynamic snitch of the node holds a score for, with the text of that node's address and port as its key and the score as its value.
4. "The dynamic snitch is enabled" on a node whose JMX attribute `SnitchName` of the MBean `org.apache.cassandra.db:type=EndpointSnitchInfo` is the class name of `DynamicEndpointSnitch`. That is the test by which `nodetool describecluster` prints `DynamicEndPointSnitch: enabled`.
5. "The off line" is the text `The dynamic snitch is not enabled on this node (dynamic_snitch in cassandra.yaml)`, and "the empty line" is the text `The dynamic snitch on this node does not hold any scores`.
6. "Problem n" is item n of [Where problems could occur](#where-problems-could-occur), and "the reference page" is `docs/reference/nodetool/dynamicsnitchscores.md` of [section 13](#13-documentation).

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

The dynamic snitch of a node keeps a score for each node it has read from. A lower score means a faster node. The scores decide which replicas the node prefers when it coordinates a read. An operator who wants to know why a node avoids a replica needs these scores.

Today a node gives the scores only as an attribute of a JMX MBean. No nodetool command prints them. An operator reads them with a JMX client, or with the general JMX command that nodetool wraps, `nodetool sjk mx`, for which the operator has to know the name of the MBean and of its attribute ([section 4](#4-prior-art-reviewed), points 3 and 4).

The acceptance criterion, quoted from issue #221:

> Let operators see with nodetool, for one node, the score its dynamic snitch gives each peer.

The maintainers decided on 2026-12-16 how it is met ([section 2](#2-decisions-implemented)). nodetool gains the read only command `dynamicsnitchscores`. It prints one row for each node the dynamic snitch of the node holds a score for, the lowest score first. Where the snitch holds no score it prints one line that says so, and on a node whose dynamic snitch is not enabled it prints one line that says that. Each of the three ends with exit status 0.

A node `10.0.0.1` of four nodes, which has read from `10.0.0.2` and `10.0.0.3` since the scores were last reset, answers:

```
$ nodetool dynamicsnitchscores
Endpoint Score
10.0.0.2 0.25000000
10.0.0.3 1.00000000
$ nodetool -pp dynamicsnitchscores
Endpoint      Score
10.0.0.2:7000 0.25000000
10.0.0.3:7000 1.00000000
```

The node `10.0.0.4` has no row, because the snitch holds no score for a node it has not read from since the last reset ([section 4](#4-prior-art-reviewed), point 5). A node can have a row for itself, because a read it serves itself gives a sample for its own address (point 2).

How it works. The class `DynamicSnitchScores` in the new package `org.chronitondb.nodetool` extends `NodeTool.NodeToolCmd`, as every command of Apache Cassandra does: `NodeTool.NodeToolCmd`, `src/java/org/apache/cassandra/tools/NodeTool.java:348`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, is a public class with the method `execute` to override, at line 442, and the field `printPort` of the option `-pp`, at line 367. The class carries the annotation `@Command` with the name `dynamicsnitchscores`. Its method `execute` runs in the process of nodetool and does these steps, in this order:

1. It asks the node whether the dynamic snitch is enabled, as `DescribeCluster.execute` does at lines 49 to 51 of its file: it reads the attribute `SnitchName` through `NodeProbe.getEndpointSnitchInfoProxy`, `src/java/org/apache/cassandra/tools/NodeProbe.java:1174`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, and compares it with the class name of `DynamicEndpointSnitch`. Where the two differ it prints the off line and returns.
2. It reads the map, once, through `NodeProbe.getDynamicEndpointSnitchInfoProxy`, at line 1186 of the same file. Where the map is empty it prints the empty line and returns.
3. It turns each key of the map into an address. A key has the form that point 12 of [section 4](#4-prior-art-reviewed) cites, such as `/10.0.0.2:7000`: a host name that can be empty, the mark `/`, the address, a colon and the port. The command takes the text after the last `/` and gives it to `InetAddressAndPort.getByName`, `src/java/org/apache/cassandra/locator/InetAddressAndPort.java:225`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. That method parses an address written as numbers with no lookup of a name. A key with no `/` is given to it whole.
4. It sorts the entries by score, the lowest first, with `Double.compare`. Entries with the same score are in the order of their addresses, as `InetAddressAndPort.compareTo`, at line 102 of that file, orders them: by the bytes of the address and then by the port.
5. It builds one table with `TableBuilder`, `src/java/org/apache/cassandra/tools/nodetool/formatter/TableBuilder.java:49`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, as `ListPendingHints.execute` does: a header row with `Endpoint` and `Score`, and one row for each entry, with the address from `InetAddressAndPort.getHostAddress`, at line 132 of its file, called with the value of `printPort`, and the score formatted with `%.8f`. It prints the table to the standard output of nodetool.

The command builds every row before it prints the first, so a key that it cannot turn into an address ends the run with no row printed. It catches nothing but the checked exception of `InetAddressAndPort.getByName`, which it throws again inside a runtime exception. What it throws goes to `NodeTool.execute`, `src/java/org/apache/cassandra/tools/NodeTool.java:96`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, which ends with exit status 1 or 2 for everything a command throws, at lines 277 to 293. The command holds no field beside the ones of `NodeTool.NodeToolCmd`, starts no thread, and calls nothing on the node but the two reads of steps 1 and 2.

Why the command reads `ScoresWithPort` in both forms of its output. Commands of Apache Cassandra pick between two attributes, one with the port and one without. For the scores the one without the port is `DynamicEndpointSnitchMBean.getScores`, which is deprecated since 4.0 and fails where two nodes share an address ([section 4](#4-prior-art-reviewed), point 13). So the command reads the one attribute that holds every node, and leaves the port out of the text it prints unless `-pp` is given. It turns the key into an address through code of Apache Cassandra and holds no parser of its own ([PRINCIPLE-010](../../process/principles.md#principle-010)).

### Requirements

REQ-SNTCH-001 (ubiquitous): The tool nodetool MUST have the command `dynamicsnitchscores`. Source: the acceptance criterion and DEC-SNTCH-0001.

REQ-SNTCH-002 (event driven): When the command runs on a node whose dynamic snitch is enabled and the map holds at least one entry, the command MUST print exactly one row for each entry of the map. Source: the acceptance criterion and DEC-SNTCH-0002.

REQ-SNTCH-003 (state driven): While the option `-pp` is not given, each row MUST show the address of its entry in the form `InetAddressAndPort.getHostAddress(false)` gives it, without the port. Source: DEC-SNTCH-0002 and [PRINCIPLE-060](../../process/principles.md#principle-060).

REQ-SNTCH-004 (optional feature): Where the option `-pp` is given, each row MUST show the address of its entry in the form `InetAddressAndPort.getHostAddress(true)` gives it, with the port. Source: DEC-SNTCH-0001, which gives the command the options of every nodetool command, and [PRINCIPLE-060](../../process/principles.md#principle-060).

REQ-SNTCH-005 (ubiquitous): The command MUST show in each row the score of its entry as `%.8f` formats it. Source: DEC-SNTCH-0002.

REQ-SNTCH-006 (ubiquitous): The rows MUST be in the order of their scores as `Double.compare` orders them, the lowest first. Source: DEC-SNTCH-0002.

REQ-SNTCH-007 (ubiquitous): The command MUST print rows with the same score in the order of their addresses as `InetAddressAndPort.compareTo` orders them. Source: problem 2, since without it two runs on the same map could print the rows in two orders.

REQ-SNTCH-008 (event driven): When the command prints rows, it MUST print before them one header row with the column names `Endpoint` and `Score`. Source: DEC-SNTCH-0002.

REQ-SNTCH-009 (event driven): When the command runs on a node whose dynamic snitch is enabled and the map is empty, the command MUST print the empty line and nothing else. Source: DEC-SNTCH-0002.

REQ-SNTCH-010 (event driven): When the command runs on a node whose dynamic snitch is not enabled, the command MUST print the off line and nothing else. Source: DEC-SNTCH-0003.

REQ-SNTCH-011 (event driven): When the command has printed rows, the empty line or the off line, nodetool MUST end with exit status 0. Source: DEC-SNTCH-0003.

REQ-SNTCH-012 (ubiquitous): The command MUST take the dynamic snitch of a node as enabled exactly when `nodetool describecluster` prints `DynamicEndPointSnitch: enabled` for that node. Source: DEC-SNTCH-0003 and [PRINCIPLE-010](../../process/principles.md#principle-010), since the command makes the comparison of `DescribeCluster.execute` itself.

REQ-SNTCH-013 (ubiquitous): The command MUST call nothing on the node but the read of the attribute `SnitchName` and the read of the attribute `ScoresWithPort`. Source: DEC-SNTCH-0001, which makes the command read only, and problem 5.

REQ-SNTCH-014 (unwanted behaviour): If the command cannot turn a key of the map into an address, then the command MUST throw before it prints a row. Source: [PRINCIPLE-030](../../process/principles.md#principle-030), which lets a listing be complete or an error and never a part.

REQ-SNTCH-015 (ubiquitous): The output of `nodetool help` MUST still list every command that it lists in the base of the line. Source: problem 1, [PRINCIPLE-001](../../process/principles.md#principle-001) and [PRINCIPLE-002](../../process/principles.md#principle-002).

REQ-SNTCH-016 (ubiquitous): The reference page `docs/reference/nodetool/dynamicsnitchscores.md` MUST name the command and each column of its output, each column with its meaning. Source: [PRINCIPLE-077](../../process/principles.md#principle-077).

REQ-SNTCH-017 (ubiquitous): The reference page MUST give the off line and the empty line, each by its exact text. Source: [PRINCIPLE-077](../../process/principles.md#principle-077).

REQ-SNTCH-018 (ubiquitous): The file `NEWS-chronitondb.txt` MUST name the command under new features. Source: [PRINCIPLE-077](../../process/principles.md#principle-077) and [PRINCIPLE-002](../../process/principles.md#principle-002).

REQ-SNTCH-019 (ubiquitous): The delta entry `docs/delta/dynamic-snitch-scores-command.md` MUST state the edit that the change makes to `NodeTool.java`: the import and the one line added to the list of commands. Source: [PRINCIPLE-011](../../process/principles.md#principle-011).

What the exit status of REQ-SNTCH-014 is. The command throws, and `NodeTool.execute` turns what a command throws into an exit status that is not 0: status 1 with the line `nodetool: ` and the message for an `IllegalArgumentException` or an `IllegalStateException`, at lines 277 to 288, and status 2 with the line `error: `, the message and the stack trace for anything else, at lines 289 to 293. `InetAddressAndPort.getByName` throws an `IllegalArgumentException` for a text that is no host and port, and an `UnknownHostException` for a host it cannot resolve, which the command wraps. So the status is 1 or 2, by which of the two the key causes. The requirement asks for the throw, and the status follows from code of Apache Cassandra that the change does not edit.

A score that lies outside 0 to 1 is inside REQ-SNTCH-005 and REQ-SNTCH-006. A severity that an operator sets is added to a score ([section 4](#4-prior-art-reviewed), point 1), so a score can be negative or above 1, and a severity can be any value of the type `double`. `%.8f` prints each, and `Double.compare` orders each, a value that is no number last. `%.8f` is the format of `String.format` with no locale named, so the decimal mark is the one of the default locale of the JVM that runs nodetool, as in the output of `nodetool failuredetector`.

## 2. Decisions implemented

The maintainers answered the three visible choices of the change on 2026-12-16. Each answer is a decision record of this feature.

1. [DEC-SNTCH-0001](decisions/DEC-SNTCH-0001-nodetool-gains-the-command-dynamicsnitchscores.md), 2026-12-16: nodetool gains the read only command `dynamicsnitchscores`. The shorter name `snitchscores`, and no new command with a reference page for `nodetool sjk mx`, were the other options.
2. [DEC-SNTCH-0002](decisions/DEC-SNTCH-0002-the-command-lists-the-nodes-the-snitch-holds-a-score-for.md), 2026-12-16: the command prints one row for each node the snitch holds a score for, the lowest score first, and one line where it holds none. A row for every node of the ring, with `?` where there is no score, was the other option.
3. [DEC-SNTCH-0003](decisions/DEC-SNTCH-0003-a-node-with-the-dynamic-snitch-off-answers-in-one-line.md), 2026-12-16: on a node whose dynamic snitch is not enabled the command prints one line that says so and ends with exit status 0. A failure with exit status 1 was the other option.

One record of the whole project binds the change: [DEC-GOV-0001](../../decisions/DEC-GOV-0001-what-stays-as-apache-cassandra-has-it.md), on what stays as Apache Cassandra has it.

One point is with the maintainers and open in this version: whether the work keeps Normal risk although the class table of [classification.md](../../process/classification.md#risk) rates a wrong row in the output, an incorrect response, as Critical. The Risk row and problem 2 name the fault. The three tables of the line that show the state of a node were kept at Normal risk with the same fault named, each by a decision for its own work only ([DEC-JVMEM-0013](../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0013-the-view-stays-at-normal-risk-and-the-runs-of-its-two-tests-are-named.md), [DEC-JVMRT-0004](../JVMRT-jvm-runtime-view/decisions/DEC-JVMRT-0004-the-jvm-runtime-table-stays-at-normal-risk.md) and [DEC-STCHK-0003](../STCHK-startup-checks-view/decisions/DEC-STCHK-0003-the-startup-checks-table-stays-at-normal-risk.md)), so none of them decides it for this command. The answer becomes the decision record DEC-SNTCH-0004 of this directory before this record is merged.

The Exceptions row names no principle. The record departs from none.

## 3. Apache Cassandra behaviour preservation

This statement follows the form of [section 2.8 of the feature spec template](../../process/templates/feature-spec.md#28-feature-class-and-switches), because a fork feature that fits one item has no feature spec.

Feature class: purely additive, because the feature is reachable only through a nodetool command that Apache Cassandra does not have.

Not applicable: the feature has no switch, because nothing needs it turned off. It runs only when an operator runs the command, in the process of nodetool, reads two JMX attributes that the node already serves, and changes nothing on the node ([PRINCIPLE-016](../../process/principles.md#principle-016)).

No departures from stock.

What an application sees from Apache Cassandra is unchanged: the change adds no code to a node and touches no statement, no result and no byte on the wire. What an operator sees from Apache Cassandra is unchanged too. Every command of nodetool prints what it printed, and `dynamicsnitchscores` is a command that nodetool of Apache Cassandra refuses only because it does not have it ([PRINCIPLE-005](../../process/principles.md#principle-005)). One surface of Apache Cassandra that lists what nodetool holds shows one more entry: the list of commands that `nodetool help` prints. The edge of [PRINCIPLE-002](../../process/principles.md#principle-002) says that such a surface shows what the project adds and that this is no difference to record. The delta entry still names it. The node serves the same MBeans with the same attributes as before. No log line changes ([PRINCIPLE-008](../../process/principles.md#principle-008)).

No code default of a class of Apache Cassandra changes. No setting is added. The feature is present from the first release of the line that holds it. It does no work without being asked and adds nothing nodes share, so the edge of [PRINCIPLE-018](../../process/principles.md#principle-018) does not turn it off on a line whose first release is already out. The feature is built in this one item, so the item that adds the hook delivers the command whole, with its tests and its documentation ([PRINCIPLE-020](../../process/principles.md#principle-020)).

### Apache Cassandra hook points

There is no feature spec for a one-item feature, so the edit to a file of Apache Cassandra is listed here. One file imports code of the project. One delta entry, `docs/delta/dynamic-snitch-scores-command.md`, with its row in the index of `docs/delta/README.md`, records it (REQ-SNTCH-019).

1. `src/java/org/apache/cassandra/tools/NodeTool.java`, the hook: one import of `org.chronitondb.nodetool.DynamicSnitchScores`, and one line in the list of commands of `NodeTool.execute`, `DynamicSnitchScores.class,`, after the line of `DropCIDRGroup.class` at line 124. nodetool knows a command only when its class is in that list, which the method gives to the parser at lines 248 to 252, so the command needs this hook. The line is added inside the list, so no line of Apache Cassandra is altered, and every class of Apache Cassandra stays in the list as it was (REQ-SNTCH-015).

No other file of Apache Cassandra is edited. `NodeProbe.java` already gives nodetool both MBeans, `DescribeCluster.java` stays as it is, and the MBeans of the node are not touched. The command makes the comparison of `DescribeCluster.execute`, lines 49 to 51, itself: one call and one comparison of two texts. Sharing it would mean a new method in `NodeProbe.java` and an edit of `DescribeCluster.java` to call it, two more files of Apache Cassandra changed for one comparison ([PRINCIPLE-009](../../process/principles.md#principle-009)). REQ-SNTCH-012 holds the two together by a test that runs both commands on the same node, so a change that makes them differ fails that test.

## 4. Prior art reviewed

The three sources are kept apart. Our line is ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. Its base is Apache Cassandra cassandra-5.0 at `76550e931481`. Apache Cassandra now is cassandra-5.0 at `8580124b50ac`, cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703`, the heads of those branches on 2026-12-16.

Our line does not change any file of Apache Cassandra that this section cites against its base: `git diff 76550e931481 df179a4e1f3b` is empty for `DynamicEndpointSnitch.java`, `DynamicEndpointSnitchMBean.java`, `InetAddressAndPort.java`, `EndpointSnitchInfo.java`, `NodeProbe.java`, `NodeTool.java`, `FailureDetector.java`, `StorageService.java`, `StorageProxy.java`, `DatabaseDescriptor.java`, `Config.java`, `AuthorizationProxy.java`, `ResponseVerbHandler.java`, `RequestCallbacks.java`, `ReadCallback.java`, every file of the folder `src/java/org/apache/cassandra/tools/nodetool`, and the test files that points 10, 16 and 17 cite. So where a point gives one citation for the line, the base has the same code at the same lines. `DynamicEndpointSnitch.java`, `DynamicEndpointSnitchMBean.java`, `NodeTool.java`, `AutoRepairStatus.java`, `DescribeCluster.java` and `Sjk.java` were also compared with Apache Cassandra cassandra-5.0 at `8580124b50ac` and are the same there, byte for byte. Each point says what was read of Apache Cassandra 6.0 and trunk. A file a point does not name for a source was not read in that source.

1. **How a score is made.** `DynamicEndpointSnitch.updateScores`, `src/java/org/apache/cassandra/locator/DynamicEndpointSnitch.java:282`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, runs every `dynamic_snitch_update_interval`, 100 milliseconds by default. For each node it holds latency samples of, it divides the median of the samples by the largest median of all nodes, at line 315, and adds the severity that node gossips, at line 319, unless the node was started with the system property that ignores severities. It then replaces the whole map of scores, at line 323. So a score lies between 0 and 1 unless a severity is set, and a lower score is a faster node. Apache Cassandra cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703` have the same method at line 267 of the same file, with the same two steps.
2. **Where the samples come from.** A node records a sample for the peer that answered a read: `ResponseVerbHandler.doVerb`, `src/java/org/apache/cassandra/net/ResponseVerbHandler.java:36`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, at line 57, for the callbacks of reads only, since `ReadCallback.trackLatencyForSnitch`, `src/java/org/apache/cassandra/service/reads/ReadCallback.java:236`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, is the one that returns true. A read that got no answer in time records its timeout as the sample: `RequestCallbacks.onExpired`, `src/java/org/apache/cassandra/net/RequestCallbacks.java:149`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, at line 151. A read the node serves itself records a sample for the node's own address: `StorageProxy.LocalReadRunnable.runMayThrow`, `src/java/org/apache/cassandra/service/StorageProxy.java:2197`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, at line 2241. So the map can hold a score for the node itself. These three files were read on the line only.
3. **The scores are on JMX and nowhere else.** `DynamicEndpointSnitchMBean.getScoresWithPort`, `src/java/org/apache/cassandra/locator/DynamicEndpointSnitchMBean.java:27`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, returns the map with each address as text with its port. `DynamicEndpointSnitchMBean.getScores`, at line 30, returns it by address alone and is deprecated since 4.0. The MBean has the name `org.apache.cassandra.db:type=DynamicEndpointSnitch`, set at line 87 of `DynamicEndpointSnitch.java` on the line. Apache Cassandra cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703` have `getScoresWithPort` at the same line of the MBean. No nodetool command reads the map. `NodeProbe.getDynamicEndpointSnitchInfoProxy`, `src/java/org/apache/cassandra/tools/NodeProbe.java:1186`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, gives nodetool the MBean, and its one caller is `DescribeCluster.execute`, `src/java/org/apache/cassandra/tools/nodetool/DescribeCluster.java:43`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, which asks at line 53 for the name of the snitch underneath. The folder `src/java/org/apache/cassandra/tools/nodetool` of Apache Cassandra cassandra-5.0 at `8580124b50ac` lists the same 151 names as the line. In cassandra-6.0 at `0ef2b5294a12` it lists 169 names and in trunk at `3445acb75703` 170, and none of them holds "snitch", "score", "proximity" or "latency". The folder `src/java/org/apache/cassandra/db/virtual` holds no table of the scores at any of the three heads. Apache Cassandra 6.0 and trunk keep the method that gives nodetool the MBean: `NodeProbe.getDynamicEndpointSnitchInfoProxy`, `src/java/org/apache/cassandra/tools/NodeProbe.java:1266`, Apache Cassandra cassandra-6.0 at `0ef2b5294a12`, and line 1287 of the same file in trunk at `3445acb75703`.
4. **nodetool already wraps a general JMX command.** `Sjk`, `src/java/org/apache/cassandra/tools/nodetool/Sjk.java:68`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, is the command `nodetool sjk`. It runs the commands of the library sjk-core, which the line ships at version 0.14 (`.build/parent-pom-template.xml`, line 1116). The jar of that version holds the command class `org/gridkit/jvmtool/cmd/MxCmd`, with the options `--bean`, `--field` and `--get`. So `nodetool sjk mx --bean org.apache.cassandra.db:type=DynamicEndpointSnitch --get --field ScoresWithPort` asks a node for the map. What that command prints for the map is not verified: it was not run. It is a way to read any attribute by the names of its MBean and attribute. It has no help text on the scores, it does not follow the option `-pp` of nodetool, and on a node with the dynamic snitch off it meets an MBean that does not exist.
5. **A node with no samples has no score.** `DynamicEndpointSnitch.updateScores` builds the new map from the nodes that have samples and from no other, at lines 297 to 322 of `DynamicEndpointSnitch.java` on the line. `DynamicEndpointSnitch.reset`, at line 326, removes every sample, and the constructor schedules it every `dynamic_snitch_reset_interval`, at line 111. The default is 10 minutes: `Config.dynamic_snitch_reset_interval`, `src/java/org/apache/cassandra/config/Config.java:428`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. So after each reset the map is empty until the node reads again, and a peer the node has not read from since the last reset is not in the map. `Config.java` was read on the line only.
6. **How the snitch ranks a node with no score.** `DynamicEndpointSnitch.compareEndpoints`, `src/java/org/apache/cassandra/locator/DynamicEndpointSnitch.java:237`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, takes for a replica with no score the value of `DynamicEndpointSnitch.defaultStore`, at line 231 of the same file: the severity the replica gossips, which is 0.0 unless an operator set one. The map itself never holds that value.
7. **With the dynamic snitch off there is no MBean.** `DatabaseDescriptor.createEndpointSnitch`, `src/java/org/apache/cassandra/config/DatabaseDescriptor.java:1685`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, wraps the configured snitch in a `DynamicEndpointSnitch` at line 1690 only where the setting `dynamic_snitch` is true, which is the default (`Config.dynamic_snitch`, `src/java/org/apache/cassandra/config/Config.java:424`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`). The constructor of the dynamic snitch registers the MBean, at line 112 of `DynamicEndpointSnitch.java`. Apache Cassandra 6.0 and trunk decide the same way: `DatabaseDescriptor.applySnitch`, `src/java/org/apache/cassandra/config/DatabaseDescriptor.java:1832`, Apache Cassandra cassandra-6.0 at `0ef2b5294a12`, and `DatabaseDescriptor.applySnitch`, `src/java/org/apache/cassandra/config/DatabaseDescriptor.java:1845`, Apache Cassandra trunk at `3445acb75703`. A nodetool command that reads an MBean that does not exist ends in the text `Server is not initialized yet, cannot run nodetool.`, which `NodeTool.err`, `src/java/org/apache/cassandra/tools/NodeTool.java:324`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, gives at line 328 for every `InstanceNotFoundException`. That text would be wrong for a node whose dynamic snitch is off. `DescribeCluster.execute` avoids it: it asks the node for the class of its snitch first, at lines 49 to 51 of `DescribeCluster.java`, and reads the MBean only where that class is the dynamic snitch.
8. **How stock commands answer for a feature that is off.** `AutoRepairStatus.execute`, `src/java/org/apache/cassandra/tools/nodetool/AutoRepairStatus.java:45`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, prints `Auto-repair is not enabled` at line 52 and returns, so the exit status is 0. Apache Cassandra cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703` have the same line 52. A command that throws an `IllegalArgumentException` or an `IllegalStateException` ends with `nodetool: <message>` and exit status 1: `NodeTool.execute`, `src/java/org/apache/cassandra/tools/NodeTool.java:96`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, at lines 277 to 288.
9. **The output of the stock commands beside it.** `FailureDetectorInfo.execute`, `src/java/org/apache/cassandra/tools/nodetool/FailureDetectorInfo.java:34`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, prints one line for each endpoint with its value to eight decimal places, under the header `Endpoint,Phi`. `ListPendingHints.execute`, `src/java/org/apache/cassandra/tools/nodetool/ListPendingHints.java:41`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, prints one sentence when it has nothing to list and a table of `TableBuilder` otherwise. The option `-pp` of every command, `NodeToolCmd.printPort`, `src/java/org/apache/cassandra/tools/NodeTool.java:366`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, makes a command print each address with its port. These files were read on the line only.
10. **The test harness for nodetool in a cluster of the tests.** `InternalNodeProbe.getDynamicEndpointSnitchInfoProxy`, `test/distributed/org/apache/cassandra/distributed/mock/nodetool/InternalNodeProbe.java:101`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, builds a new dynamic snitch at line 103 and does not return the one of the node. So nodetool as the in-JVM distributed tests run it cannot show the scores a node holds. This file was read on the line only.
11. **Apache Cassandra 6.0 and trunk build nodetool another way.** `NodeTool.java` of Apache Cassandra cassandra-6.0 at `0ef2b5294a12` and of trunk at `3445acb75703` imports `picocli.CommandLine` at line 47, where the line and Apache Cassandra 5.0 use the library airline. A command written for this line is not the same class on a 6.0 line.
12. **The form of an address in the map.** `DynamicEndpointSnitch.getScoresWithPort`, `src/java/org/apache/cassandra/locator/DynamicEndpointSnitch.java:336`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, takes each key at line 338 from `InetAddressAndPort.toString(boolean)`, which calls `InetAddressAndPort.toString(InetAddress, int)`, `src/java/org/apache/cassandra/locator/InetAddressAndPort.java:199`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. Its Javadoc, at lines 187 to 198, gives the form: the host name, the mark `/`, the address in numbers, a colon and the port, with an address of IPv6 in square brackets, and an empty host name where the name was not resolved. So a key reads `/10.0.0.2:7000`. The method looks for the last `/` of the text, at line 202, since a host name could hold one. Apache Cassandra cassandra-5.0 at `8580124b50ac` has both methods at the same lines. Apache Cassandra cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703` have `getScoresWithPort` at line 321 of its file, with the same call at line 323, and `toString(InetAddress, int)` at line 200 of its file. Two commands of Apache Cassandra print an address in two forms. `nodetool failuredetector` prints the form with the mark, such as `/10.0.0.2`: `FailureDetector.getPhiValues`, `src/java/org/apache/cassandra/gms/FailureDetector.java:213`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, takes it from `toString` at line 232. `nodetool status` prints the address alone, such as `10.0.0.2`: `StorageService.getLoadMap`, `src/java/org/apache/cassandra/service/StorageService.java:3928`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, takes it at line 3933 from `InetAddressAndPort.getHostAddress`, at line 132 of its file. `FailureDetector.java` and `StorageService.java` were read on the line only.
13. **The form of the map without the port fails where two nodes share an address.** `DynamicEndpointSnitch.getScores`, `src/java/org/apache/cassandra/locator/DynamicEndpointSnitch.java:331`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, builds its map at line 333 with `Collectors.toMap` and the address alone as the key, and gives that call no function for two entries with the same key. The Java API documentation of `Collectors.toMap` says that the call then throws an `IllegalStateException`. So on a cluster where two nodes share an address and differ in their port, a read of the attribute `Scores` fails once the snitch holds a score for both. This was read in the code and not shown by a run. The attribute is deprecated since 4.0 (point 3). Apache Cassandra cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703` have the same method at line 316 of the file.
14. **The dynamic snitch can be turned on and off on a running node.** `StorageService.updateSnitch`, `src/java/org/apache/cassandra/service/StorageService.java:6321`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, is an operation of the MBean of the storage service. Where it is given the class name of a snitch, it closes the dynamic snitch of the node at line 6340 and builds the new snitch, dynamic or not as its second argument says, at line 6345. `DynamicEndpointSnitch.close`, `src/java/org/apache/cassandra/locator/DynamicEndpointSnitch.java:150`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, removes the MBean at line 155. No nodetool command calls the operation: no file of the folder `src/java/org/apache/cassandra/tools` names it. So the dynamic snitch of a node can be off although `cassandra.yaml` turns it on, and the other way round, and a dynamic snitch that was built this way starts with no score. `StorageService.java` was read on the line only.
15. **Who may read the two attributes.** On a node whose JMX access is authorised by roles, a read of an attribute needs the permission `SELECT` on its MBean: `AuthorizationProxy.getRequiredPermission`, `src/java/org/apache/cassandra/auth/jmx/AuthorizationProxy.java:418`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, returns it for `getAttribute` at lines 422 to 424. This file was read on the line only.
16. **How nodetool knows its commands and ends.** `NodeTool.execute`, `src/java/org/apache/cassandra/tools/NodeTool.java:96`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, holds the list of the command classes at lines 98 to 246 and gives it to the parser at lines 248 to 252. `NodeTool.main`, at line 85 of the same file, ends the process with the status that `execute` returns. nodetool ends with exit status 1 for a command it does not know: `NodeToolTest.testCommands`, `test/distributed/org/apache/cassandra/distributed/test/NodeToolTest.java:56`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, a test of Apache Cassandra, asserts it at line 60. What nodetool prints with that status was not checked by a run. No file under `test/` on the line holds the complete list of the commands: the name `autorepairstatus`, which is one of the list, stands in no file under `test/`. The file `debian/nodetool-completion` lists commands for the completion of a shell and holds none of the commands that were added since 4.0, such as `datapaths`, `listpendinghints` or `sjk`. These files were read on the line only.
17. **The test harnesses that reach the MBeans of a node.** `CQLTester.startJMXServer`, `test/unit/org/apache/cassandra/cql3/CQLTester.java:373`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, starts a JMX server in the JVM of a unit test, and `ToolRunner.invokeNodetool`, `test/unit/org/apache/cassandra/tools/ToolRunner.java:184`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, runs the script `bin/nodetool` as a process of its own against that server: `CQLTester.buildNodetoolArgs`, at line 541 of its file, puts the host and the port of that server into the command line, and `ToolRunner.invoke` starts the process at line 240. The node of a unit test has a dynamic snitch, since `test/conf/cassandra.yaml` sets `dynamic_snitch: true` at line 34. So a unit test reads the real MBean of its node through the real nodetool. In a cluster of the in-JVM distributed tests, `InternalNodeProbe.getEndpointSnitchInfoProxy`, `test/distributed/org/apache/cassandra/distributed/mock/nodetool/InternalNodeProbe.java:95`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, answers from the snitch of the node, so nodetool there sees whether the dynamic snitch of a node is enabled, and point 10 says why it sees no score of the node. A test of Apache Cassandra runs a command class on a stand in for the probe: `AutoRepairStatusTest`, `test/unit/org/apache/cassandra/tools/nodetool/AutoRepairStatusTest.java:49`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. These files were read on the line only.

Apache JIRA, read on 2026-12-16. Of each ticket named, the description was read, and the comments that name the scores, JMX or nodetool:

1. CASSANDRA-1491, "Allow queries to the snitch via JMX", fixed in 0.7 beta 2, put `getScores` on JMX. Its comments discuss one MBean or two and settle on JMX as the place.
2. CASSANDRA-7544, "Allow storage port to be configurable per node", fixed in 4.0, added the form of the map with the port and the option `--print-port` of nodetool.
3. CASSANDRA-11738, "Re-think the use of Severity in the DynamicEndpointSnitch calculation", fixed in 3.10. The Javadoc of `DynamicEndpointSnitchMBean.setSeverity`, at lines 37 to 55 of `DynamicEndpointSnitchMBean.java` on the line, names this ticket as the reason the severity is no longer measured from background work, and says that the severity is what an operator sets.
4. No ticket asks for a nodetool command or a virtual table of the scores. Five searches of the CASSANDRA project found none: "dynamic snitch" with "nodetool" in the summary, "snitch scores" in the summary, `getScores` in any text, `DynamicEndpointSnitch` with "virtual table", "nodetool" or "expose" in the summary, and "dynamic snitch scores" with "nodetool" in any text. A search of the dev list for `"dynamic snitch" nodetool` over the last ten years found 8 mails in two threads, one on debug logging and one on the date of the 4.0 release, by their subjects. Their bodies were not read.

Other projects: none was read. No comparable system is named for this item, because the score is a value of Apache Cassandra's own dynamic snitch.

What this shows for the problem. Apache Cassandra got the place of the value right: one map, replaced whole, read without a lock. It left the reading to a JMX client. The gap is the last step, a command an operator finds in `nodetool help`. Two things follow for that command. The keys of the map are written for a program, so the command turns each into the address as `nodetool status` prints it (point 12). And the command can ask the node first whether it has a dynamic snitch, as `nodetool describecluster` does, so it never gives the text of point 7 for a dynamic snitch that is off.

These rules apply to every source:

1. Describe and cite behaviour, published designs, papers, public documentation and code under licences compatible with the Apache License 2.0.
2. Code or text under an incompatible licence, for example the Elastic License, SSPL, BUSL or a proprietary licence, MUST NOT be copied. The behaviour of such a system is taken only from its public documentation. Code under a compatible licence MAY be used only with credit. See [conventions.md](../../process/conventions.md#code-from-elsewhere).
3. Contributors working on the project's behalf MUST NOT search for or read patents for design work. Any patent concern goes to the maintainers.

## 5. Idiom and consistency

Each user visible choice, with what it matches ([PRINCIPLE-059](../../process/principles.md#principle-059)):

1. **A nodetool command.** Decided in DEC-SNTCH-0001. It matches Apache Cassandra, which shows the state of one node to its operator through nodetool, and it follows nodetool's own verbs and output style ([PRINCIPLE-060](../../process/principles.md#principle-060)). No earlier decision of the project is about a new command. A column in an existing output was looked at first ([PRINCIPLE-054](../../process/principles.md#principle-054)): no command of nodetool prints one row for each node the snitch holds a score for, and `nodetool status` and `nodetool ring` list the nodes of the ring, which is the second list that DEC-SNTCH-0002 chose not to join.
2. **The name `dynamicsnitchscores`.** Decided in DEC-SNTCH-0001. Lowercase words joined with no mark, as `failuredetector` and `describecluster`. The name holds neither "cassandra" nor "axon" ([PRINCIPLE-079](../../process/principles.md#principle-079)).
3. **The rows and their order.** Decided in DEC-SNTCH-0002. The rows are the entries of the JMX attribute, so the command and a JMX client show the same nodes.
4. **One line where there is nothing to list.** Decided in DEC-SNTCH-0002. It matches `nodetool listpendinghints`, which prints `This node does not have any pending hints` (point 9 of section 4).
5. **One line and exit status 0 on a node with the dynamic snitch off.** Decided in DEC-SNTCH-0003. It matches `nodetool autorepairstatus` on a node with auto-repair off (point 8 of section 4).
6. **No switch.** Section 3 gives the reason in one line. It matches the three tables of the line that show the state of a node, which have none either.
7. **A run that fails.** REQ-SNTCH-014 and the paragraph on what the command catches in section 1: what a call throws goes to nodetool's own handling, which prints the error and ends with a status that is not 0, and no part of the rows is printed. That is what [PRINCIPLE-030](../../process/principles.md#principle-030) asks of a listing. Every command of Apache Cassandra fails the same way. The maintainers confirm this for the command by merging this record.
8. **The closest comparable system.** There is none: the score is a value of Apache Cassandra's own dynamic snitch, and no other system has it.

Details of form that this item settled because Apache Cassandra's convention or an existing file of the line leaves little choice ([PRINCIPLE-057](../../process/principles.md#principle-057)). The maintainers' merge confirms them:

1. The header `Endpoint` and `Score`. `Endpoint` is the header that `nodetool failuredetector` gives the same kind of column (point 9 of section 4).
2. The address is printed alone, such as `10.0.0.2`, as `nodetool status` prints it, and not in the form `/10.0.0.2` of `nodetool failuredetector` (point 12 of section 4). The port is printed only with `-pp`, and then as `10.0.0.2:7000`, with an address of IPv6 in square brackets, which is the form `InetAddressAndPort.getHostAddress` gives every command that follows `-pp`.
3. The score has eight decimal places, as the value of `nodetool failuredetector` has, and is formatted in the default locale of the JVM that runs nodetool, as that command formats its value.
4. The table is laid out by `TableBuilder`: each column as wide as its widest value, one space between the columns.
5. Rows with the same score are in the order of their addresses.
6. The wording of the off line, `The dynamic snitch is not enabled on this node (dynamic_snitch in cassandra.yaml)`. It names the setting that turns the dynamic snitch on at the start of a node.
7. The wording of the empty line, `The dynamic snitch on this node does not hold any scores`, after `This node does not have any pending hints`.
8. The description of the command in `nodetool help`: `Print the score that the dynamic snitch of the node holds for each node it has read from`.
9. The class name `DynamicSnitchScores` and the package `org.chronitondb.nodetool`. No operator sees them.
10. The file name of the reference page, `docs/reference/nodetool/dynamicsnitchscores.md`, in a new folder beside `docs/reference/virtual-tables/`, and the title of the delta entry, `nodetool command dynamicsnitchscores`.
11. The entry in `NEWS-chronitondb.txt` stands under new features, as the entries of the two JVM tables do.

## 6. Quality requirements

| ISO/IEC 25010 characteristic | Line | Requirements, or the reason it does not apply |
|---|---|---|
| Performance efficiency | On a request path, or a background path that competes with requests, the fastest correct design known, argued by its mechanism and proved by comparing benchmarks | Does not apply, because the change touches no such path. Section 7 says why a run of the command is none. |
| Performance efficiency | Memory of a feature that adds work to a shared path bounded on every node role that does the work | Does not apply, because the feature adds no work to a shared path and no code to a node. |
| Reliability | A feature that adds work to a shared path cannot starve the rest of the node: threads and work per operation bounded, load shed, run time limited and a way for an operator to turn it off, each bound settable by an operator and visible in a metric, on every node role that does the work | Does not apply, because the feature adds no work to a shared path: the Isolation levers of section 7. |
| Reliability | Automatic behaviour that changes results, cost or plan opt in, a fallback allowed by an option on the schema object and turned off by a node control that always wins, each use counted and logged without flooding | Does not apply, because the feature does nothing by itself and has no fallback. |
| Reliability | A TLA+ model where the maintainers asked for one, or one line on why the design needs none | The design needs none: see the line under this table. |
| Compatibility | An application behaves as it did on Apache Cassandra, a change to what it sees from a stock feature is behind a switch that is off by default, and a user can move back to Apache Cassandra by the release's steps, with everything the feature writes to shared state removable by a named step | Section 3 says why what an application sees is unchanged. The feature writes nothing to shared state, so moving back needs no step of it: section 9. |
| Compatibility | What operators see stays as stock where that is reasonable, and each difference is recorded in the delta register and the release notes | REQ-SNTCH-013 and REQ-SNTCH-015. The edited file has its delta entry (REQ-SNTCH-019), and `NEWS-chronitondb.txt` names the command (REQ-SNTCH-018). |
| Compatibility | Stock behaviour unchanged with the feature off | Does not apply as written, because the feature has no switch. A feature with no switch counts as off when nothing uses it ([PRINCIPLE-020](../../process/principles.md#principle-020)): REQ-SNTCH-013 and REQ-SNTCH-015, and the suites of section 14 run unchanged. |
| Compatibility | Mixed-version cluster, upgrade and rollback (see the Compatibility section) | Section 9, and the upgrade test of section 14. |
| Functional suitability | A feature adds no dependence on topology: statement validity and the rows returned for the same data at a consistency level that can be met are the same at any replication factor, data centre count and replica count, and where Apache Cassandra depends on topology the feature matches it | The feature adds no statement and returns no rows of a table. The command prints what one node holds in memory, and no replica takes part in its answer. Which nodes a snitch holds a score for follows from the reads the node coordinated, which is Apache Cassandra's own and unchanged. |
| Flexibility | Data dependent settings on the schema object that owns the data, any configured default resolved and stored when the object is created, and a lever over several objects in one of the global, include and exclude modes | Does not apply, because the feature has no setting. |
| Interaction capability | A runtime command changes the in-memory value only, the node's configuration at startup holds the starting value | Does not apply, because the command changes no value: REQ-SNTCH-013. |
| Interaction capability | A refusal on a coordinator names what the user or operator can change to lift it, where there is such a thing | The feature adds no refusal. The off line is an answer and no refusal, and it names the setting `dynamic_snitch` (REQ-SNTCH-010). |
| Maintainability | Observability: metrics, traces and diagnostics as a gate item | Section 8. The change adds no runtime behaviour to a node. |
| Security | Threat model answered (see the Threat model section) | Section 10 and REQ-SNTCH-013. |
| Safety | Any risk of data loss or corruption named, with its mitigation | The command reads no data file and writes nothing, on the node or elsewhere, apart from the line that every nodetool command adds to the history file of the operator who runs it. REQ-SNTCH-013 keeps it from calling an operation of the node. |

A TLA+ model is not needed ([PRINCIPLE-068](../../process/principles.md#principle-068)): the design has no ordering, no concurrency and no shared state of its own. A run makes two reads of one node and prints what the second returned, with no file and no message of its own.

## 7. Performance

### Hot path statement

The change touches no request path of [PRINCIPLE-050](../../process/principles.md#principle-050), and no background path that competes with requests.

1. **The command.** Its code runs in the process of nodetool, only when an operator runs the command.
2. **The node.** The change adds no code to a node. A run makes the node answer two reads of a JMX attribute, on a thread of the node's JMX server: `EndpointSnitchInfo.getSnitchName`, `src/java/org/apache/cassandra/locator/EndpointSnitchInfo.java:52`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, which returns a class name, and `DynamicEndpointSnitch.getScoresWithPort`, which copies the map of the scores into a new map, one entry for each node the snitch holds a score for. The snitch replaces its map whole and never changes one in place (point 1 of section 4), so the copy takes no lock and holds up no read.

The cost of a run grows with the number of nodes the snitch holds a score for, which is at most the number of nodes of the cluster, and neither with the data a node holds nor with the traffic it serves.

### Expected cost

| Path | Metric | Apache Cassandra today | Expected with the change | Why (mechanism) |
|---|---|---|---|---|
| One run of the command, on the node | Reads of a JMX attribute | No such command. A JMX client that reads the scores makes one read | Two reads: one text, and one map with an entry for each node the snitch holds a score for | Step 1 reads `SnitchName` and step 2 reads `ScoresWithPort`, each once |
| One run of the command, in nodetool | Entries parsed, sorted and printed | No such command | One for each entry of the map | Each key is parsed once, the entries are sorted once and printed once |
| Every other command of nodetool | Work added | None | One more class in the list that the parser of nodetool is built from | `NodeTool.execute` builds its parser from the list at each start of nodetool |
| A node that nobody runs the command against | Work added | None | None | The change adds no code to a node |

### Isolation levers

The feature adds no work to a shared path ([PRINCIPLE-051](../../process/principles.md#principle-051)). It has no thread, no pool, no cache and no task, on a node or in nodetool. A run of the command reads one value and one map, as the principle's own example of `nodetool version` reads one value.

### Benchmarks that prove it

Does not apply, because the change touches no request path and no background path, so [PRINCIPLE-050](../../process/principles.md#principle-050) asks for no benchmark.

| Claim | Benchmark | Command | Pairs | Compared against |
|---|---|---|---|---|
| None | None | None | None | None |

### Regression gate

Does not apply, because no benchmark gates this change.

### Apache Cassandra guard

One stock path runs code of the change: the start of nodetool, whose list of commands holds one more class ([PRINCIPLE-052](../../process/principles.md#principle-052)). No statement and no request of a client runs code of the change. So no run against stock is planned. That every other command still works is guarded by tests and not by a timing: REQ-SNTCH-015 and the suites of section 14.

### What was not measured

The time of one run was not measured, and nor was the time one more class adds to a start of nodetool. No follow-up issue is planned for either.

## 8. Observability

The change adds no runtime behaviour to a node, so it adds no metric, no trace line, no log line, no setting and no MBean ([PRINCIPLE-033](../../process/principles.md#principle-033)). It has no outcome to count, no limit, no fallback and no background task. An operator sees the command work by running it, and sees it fail by the error that nodetool prints and its exit status. The command is itself a surface for operators: it shows state that an operator would otherwise read with a JMX client, and no user data ([PRINCIPLE-039](../../process/principles.md#principle-039)). The scores stay readable over JMX as before, so a collector that reads the attribute today is not affected, and the design rests on no collector.

No log line of the change exists, so none carries user data or a secret ([PRINCIPLE-035](../../process/principles.md#principle-035)), nothing is logged for each run ([PRINCIPLE-036](../../process/principles.md#principle-036)), and no ERROR line for a failing request is added, so there is nothing to assess under the edge of that principle. The stock lines the change's input reaches: one. nodetool appends the command line of every run to the history file of the operator who runs it, `NodeTool.printHistory`, `src/java/org/apache/cassandra/tools/NodeTool.java:298`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, and does so for this command as for every other. The line holds the name of the command and its options, with a password hidden, as that method does at line 305.

## 9. Compatibility

1. **Surfaces touched.** Command line tools and arguments: one new command of nodetool, with no argument and no option of its own. No on-disk format, no message between nodes, no schema table, no gossip state, no setting, no JMX MBean, no metric and no virtual table changes. No version number that Apache Cassandra owns is touched ([PRINCIPLE-006](../../process/principles.md#principle-006)).
2. **What the change writes to shared state.** Nothing. The command reads two attributes and writes nothing to a node.
3. **Stored and sent forms.** None of its own. The change stores no form and sends none, so no version is recorded ([PRINCIPLE-084](../../process/principles.md#principle-084)), no file is read back after a crash ([PRINCIPLE-086](../../process/principles.md#principle-086), [PRINCIPLE-087](../../process/principles.md#principle-087)), and no state is kept when a write is applied ([PRINCIPLE-088](../../process/principles.md#principle-088)).
4. **A value the command reads that another release wrote.** One: the key of an entry of the map, a text that the node writes in a form of Apache Cassandra (point 12 of section 4). The command reads a key it cannot turn into an address by refusing the whole run: it throws, prints no row and ends with a status that is not 0 (REQ-SNTCH-014, [PRINCIPLE-085](../../process/principles.md#principle-085)). It never prints such a key as it stands and never leaves its row out.
5. **Mixed-version cluster.** nodetool is a tool beside each node, so during a rolling upgrade an operator has the command on the hosts whose release has it. nodetool of a release without the command ends with exit status 1 for it, as for every command it does not know (point 16 of section 4). The command reads two attributes that Apache Cassandra has on each of the three heads read (points 3 and 12 of section 4), so what a node answers does not depend on the release of its neighbours. Nothing of the feature passes between nodes.
6. **Upgrade.** No step and no prerequisite. A host has the command from the moment its nodetool is of a release with it.
7. **Rollback and moving back to Apache Cassandra.** No step. The feature leaves no file, no schema row, no grant of its own and no setting behind. A script that runs the command fails with exit status 1 on a host whose nodetool no longer has it, and the reference page says so.
8. **Runbook entries.** None beyond the entry under new features in `NEWS-chronitondb.txt` (REQ-SNTCH-018).
9. **How the feature is removed.** It has no switch and no object that uses it. A release without the command does not have it, and nothing is left to remove.
10. **Schema state.** None ([PRINCIPLE-089](../../process/principles.md#principle-089)).
11. **Names.** The name of the command, the two column names and the two one line answers are kept for the whole line once a release ships them ([PRINCIPLE-082](../../process/principles.md#principle-082)). DEC-SNTCH-0001 fixed the name with that in view.
12. **A setting that differs between nodes.** The change adds none. Whether the dynamic snitch is enabled is an operator control of Apache Cassandra that may differ from node to node, and the command shows for each node what that node has ([PRINCIPLE-024](../../process/principles.md#principle-024)).
13. **A configuration file.** The change reads no key and adds none, so a file that starts a node today starts it on the change ([PRINCIPLE-083](../../process/principles.md#principle-083)).
14. **The other lines.** The issue carries the one line label `chronitondb-sandbox`. No other line is changed. An import from Apache Cassandra that brings a command named `dynamicsnitchscores` would give nodetool two commands of one name, which problem 1 names, and an import that edits the list of commands near line 124 of `NodeTool.java` conflicts with the hook. The maintainers decide such a conflict before the import merges ([PRINCIPLE-074](../../process/principles.md#principle-074)). Apache Cassandra 6.0 and trunk build nodetool with another library (point 11 of section 4), so a 6.0 line needs a design of its own for this command.

## 10. Threat model and security

The one new entry point is a command of nodetool ([PRINCIPLE-041](../../process/principles.md#principle-041)). It runs in the process of nodetool, as the operating system user who starts it, and reaches the node through the JMX connection that every nodetool command uses. The change adds no syntax, no setting, no file, no network listener, no MBean and no attribute: a node serves over JMX exactly what it served before.

| STRIDE | Answer |
|---|---|
| Spoofing | No new identity and no new way to log in. The command connects with the JMX options of nodetool, `-u`, `-pw` and `-pwf`, as every command does. |
| Tampering | The command reads two attributes and calls no operation, so a run changes nothing on the node (REQ-SNTCH-013). The MBean of the dynamic snitch also has the operation `setSeverity`, which changes how a node is rated, and the command does not call it. |
| Repudiation | nodetool appends the command line of the run to the history file of the operator who runs it, as for every command (section 8). The change adds no audit entry. A node does not audit a read of a JMX attribute, with the change as without it. |
| Information disclosure | The rows hold the addresses of nodes of the cluster, their storage ports with `-pp`, and their scores. All of it is what the attribute `ScoresWithPort` already gives every JMX client that may read it, so the command opens nothing that was closed. It shows no user data, and a role learns nothing about data it cannot read ([PRINCIPLE-045](../../process/principles.md#principle-045)). |
| Denial of service | A run makes two reads of an attribute, the second of a map with at most one entry for each node of the cluster. An operator who can run the command can run every other command of nodetool, among them ones that cost a node far more. |
| Elevation of privilege | The change adds no permission, no resource and no role. Who may run the command against a node is who may read the two attributes over JMX. |

1. **Input it parses, and its bound.** The command takes no argument and no option of its own. The one input it parses is the keys of the map, which come from the node, a peer that is trusted as Apache Cassandra trusts it ([PRINCIPLE-043](../../process/principles.md#principle-043)). The size of the map is bounded by the number of nodes the snitch has read from. A key that is no address ends the run with an error (REQ-SNTCH-014).
2. **Code loaded by a name a client supplies.** None ([PRINCIPLE-042](../../process/principles.md#principle-042)).
3. **Permissions.** The scheme is the one Apache Cassandra has for JMX, and the change adds nothing to it ([PRINCIPLE-045](../../process/principles.md#principle-045), [PRINCIPLE-090](../../process/principles.md#principle-090), whose edges leave a surface for operators to that scheme). On a node whose JMX access is authorised by roles, the role needs `SELECT` on the MBean `org.apache.cassandra.db:type=EndpointSnitchInfo` and on the MBean `org.apache.cassandra.db:type=DynamicEndpointSnitch`, or on a resource that holds them (point 15 of section 4). On a node with no JMX authorisation, everyone who reaches the JMX port runs the command, as every other. The command has no permission of its own, so there is no grant and no refusal of its own to test: a role without `SELECT` on one of the two MBeans is refused by the node, with the error Apache Cassandra gives a JMX client. The reference page names the two MBeans.
4. **Audit entries.** None added.
5. **Limits.** The change adds none.
6. **How errors map to what the operator sees.** The dynamic snitch is not enabled: the off line, exit status 0. No score: the empty line, exit status 0. A key that is no address: an error of nodetool and exit status 1 or 2 (section 1). A node that cannot be reached, a login that is refused, a read that is not permitted and a node that has not registered its MBeans yet: what nodetool prints for every command in that case, which the change does not touch.

## 11. Dependencies

No new dependency.

## 12. Compliance impact

The command prints the addresses of nodes and their scores and no user data, so the change makes no copy of user data and nothing has a lifetime to state ([PRINCIPLE-047](../../process/principles.md#principle-047)). It adds no log line, no metric label and no audit event, calls no hash, cipher or random API, stores nothing, and adds no dependency. Access control is that of JMX (section 10). Data residency, backups, snapshots, erasure, masking and retention have nothing of the change to cover, since it writes no file on a node. For operators: the feature has no setting. The command shows what the dynamic snitch of one node holds, the setting `dynamic_snitch` of `cassandra.yaml` decides at the start of a node whether it has a dynamic snitch, and on a node with JMX authorisation a role runs the command with `SELECT` on the two MBeans that section 10 names.

## 13. Documentation

The change adds or edits these pages, in the pull request of the code ([PRINCIPLE-077](../../process/principles.md#principle-077)):

1. `docs/reference/nodetool/dynamicsnitchscores.md`, new, from the skeleton [page-dynamicsnitchscores.md](page-dynamicsnitchscores.md). It names the command `nodetool dynamicsnitchscores` and the columns `Endpoint` and `Score` with their meanings (REQ-SNTCH-016). It says what a score is and that a lower score is a faster node. It says which nodes have a row: those the snitch has read from since its scores were last reset, the node itself among them, and that a node with no row has no score. It says how the rows are ordered and what `-pp` changes. It gives the off line and the empty line by their exact texts, and says that each ends with exit status 0 (REQ-SNTCH-017). It names the two MBeans a role needs `SELECT` on where JMX access is authorised by roles. It says that the scores are also the JMX attribute `ScoresWithPort`, which stays as it is.
2. `NEWS-chronitondb.txt`, edited: one entry under new features that names the command and the reference page (REQ-SNTCH-018).
3. `docs/delta/dynamic-snitch-scores-command.md`, new, and its row in the index of `docs/delta/README.md` (REQ-SNTCH-019). It states the hook: the import and the one line added to the list of commands in `NodeTool.java`.

Apache Cassandra builds its own pages of the nodetool commands from the output of `nodetool help` when its documentation is built. Those pages are no file of the line, and the change edits none.

Failure behaviour. The reference page states each case in its section Answers and errors: the dynamic snitch is not enabled, the snitch holds no score, the node cannot be reached or refuses the login or the read, which nodetool reports as for every command, and a nodetool of a release without the command, which ends with exit status 1. A node that is restarted has a new dynamic snitch with no score, and the page says so. A limit, a timeout of its own, a full disk and a missing replica do not apply, because the command has no limit, sets no timeout, writes no file and asks no replica.

Known limitations. The command shows one node, the one nodetool is connected to, and each node rates the others by its own reads, so two nodes can show different scores for the same node. A node the snitch has not read from since its scores were last reset has no row, so on a node that coordinates few reads the output is short or the empty line. The scores are those of the moment of the run: the snitch works them out again every `dynamic_snitch_update_interval`. The command shows the score and not the latencies behind it. Where an operator turns the dynamic snitch off on a running node between the two reads of one run, the run ends with the error nodetool gives for an MBean that is not there, `Server is not initialized yet, cannot run nodetool.`, and a second run prints the off line.

## 14. Testing

The levels follow [testing.md](../../process/testing.md#test-depth). The change is one an operator can observe, so it is proven through running nodes and, beside that, by unit tests. Every unit test class runs on the options of `test-latest`, and every in-JVM distributed test on the latest configuration, on the Java version of the line.

Nothing of the feature runs across nodes: the command prints what one node holds in memory and no replica takes part in its answer. So a run at replication factor 1 and 3 on the same data and a run across two data centres do not apply, because the command returns no replicated data ([PRINCIPLE-061](../../process/principles.md#principle-061)). The Python test below reads a table at replication factor 3 only to give the snitch of a node samples of its peers.

This item adds no scenario, under waiver 1 of [Waivers](#waivers). Every requirement has one row in `ac-coverage.md` that names its JUnit test.

The rows of the surface matrix of [testing.md](../../process/testing.md#test-depth) that apply: settings, startup and nodetool (tests 1, 4 and 6 below: the setting `dynamic_snitch` in the file at startup, on and off, the dynamic snitch turned off and on again on a running node through JMX, and a restart, with no setting of the change's own to refuse a bad value for), and tools and real node processes (test 6, a Python distributed test, which that page asks for where the output of nodetool is concerned). CQL and the native protocol, schema and the lists of virtual tables, data on disk and messages between nodes do not apply, because the change adds no statement, no schema object, no file and no message. Security does not apply as a row of its own, because the change adds no permission, no grant and no refusal: section 10 says whose check a run meets. Concurrency does not apply, because a run shares no state with another run.

No assertion, expected value or error text of a merged test of the project changes ([PRINCIPLE-065](../../process/principles.md#principle-065)). No pre-existing test file of Apache Cassandra changes: no test file and no test data file of Apache Cassandra on the line pins the complete list of the nodetool commands (point 16 of section 4), so no Pinned listing line stands here.

What each new test reads and what a breach looks like there:

1. `org.chronitondb.nodetool.DynamicSnitchScoresTest`, a unit test on a node of `CQLTester` with the JMX server of the test started. It runs the script `bin/nodetool` as a process against that server, so the command reads the real MBeans of a node over JMX (point 17 of section 4). It gives the dynamic snitch of the node its samples through code the line has, `DynamicEndpointSnitch.receiveTiming` and `DynamicEndpointSnitch.updateScores`, after `StorageService.unsafeInitialize`, as `DynamicEndpointSnitchTest.testSnitch`, `test/unit/org/apache/cassandra/locator/DynamicEndpointSnitchTest.java:65`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, does. It turns the dynamic snitch off and on, and gets a dynamic snitch with no score, through `StorageService.updateSnitch` (point 14 of section 4), and it sets the reset interval through the same operation to a value no test run reaches, so that no reset empties the samples in the middle of a test. It puts the snitch of the node back after each test. `testHelpListsTheCommand` runs `nodetool help`: a breach is an exit status other than 0 or an output without `dynamicsnitchscores` (REQ-SNTCH-001, problem 1). `testHelpStillListsEveryEarlierCommand` compares the output of `nodetool help` with a list the test holds, the names of the commands that `nodetool help` lists in the base of the line: a breach is a name of that list that the output does not hold (REQ-SNTCH-015, problem 1). `testOneRowForEachEntryOfTheMap` gives the snitch samples of three addresses with three different latencies, reads the map from the snitch object and runs the command: a breach is a count of rows that differs from the count of entries, an address of the map with no row or with two, a row whose score is not the value of its entry in eight decimal places, rows that are not in ascending order of score, an output whose first line is not the header with `Endpoint` and `Score`, or an exit status other than 0 (REQ-SNTCH-002, REQ-SNTCH-005, REQ-SNTCH-006, REQ-SNTCH-008, REQ-SNTCH-011, problem 2). The expected scores are written out in the test, 0.25, 0.5 and 1 for latencies of 25, 50 and 100 milliseconds, and are also compared with the map. `testRowsWithTheSameScoreAreOrderedByAddress` gives the addresses `127.0.0.10`, `127.0.0.9` and `127.0.0.2` the same latency: a breach is any order but `127.0.0.2`, `127.0.0.9`, `127.0.0.10` (REQ-SNTCH-007). `testAddressWithoutAndWithThePort` runs the command without and with `-pp`, with one address of IPv4 and one of IPv6 in the map: a breach without `-pp` is a row that holds a port, a `/` or a square bracket, and a breach with `-pp` is a row that does not end its address with the storage port, or an address of IPv6 that is not in square brackets (REQ-SNTCH-003, REQ-SNTCH-004, problem 2). `testSnitchWithNoScorePrintsTheEmptyLine`: a breach is an output that is not the empty line alone, or an exit status other than 0 (REQ-SNTCH-009, REQ-SNTCH-011). `testSnitchOffPrintsTheOffLine` turns the dynamic snitch of the node off: a breach is an output that is not the off line alone, an exit status other than 0, or the text `Server is not initialized yet` (REQ-SNTCH-010, REQ-SNTCH-011, problem 3). `testAgreesWithDescribeCluster` runs `nodetool describecluster` and the command with the dynamic snitch on and with it off: a breach is a state in which `describecluster` prints `DynamicEndPointSnitch: enabled` and the command prints the off line, or `disabled` and anything but the off line (REQ-SNTCH-012, problem 3). `testNodeIsUnchangedByARun` reads the map, the severity and the three settings of the dynamic snitch from the snitch object before and after a run: a breach is a value that differs (REQ-SNTCH-013, problem 5).
2. `org.chronitondb.nodetool.DynamicSnitchScoresOutputTest`, a unit test that runs the command class on a stand in for the probe, as `AutoRepairStatusTest` of Apache Cassandra does (point 17 of section 4), in addition to test 1 on the real MBeans. The stand in returns a map that the real snitch of a test node cannot be made to hold. `testKeyThatIsNoAddressThrowsBeforeARowIsPrinted` returns a map of two entries, one with a good key and a lower score and one with the key `/not an address:x`: a breach is a run that does not throw, or an output that holds any text (REQ-SNTCH-014, problem 4). This is the one injected failure of the plan, since a node writes every key in the form of point 12 of section 4. `testKeyWithAHostNameAndKeyWithNoMark` returns the keys `node2.example/10.0.0.2:7000` and `10.0.0.3:7000`: a breach is a row that shows anything but `10.0.0.2` and `10.0.0.3` (REQ-SNTCH-003, problem 4). `testScoresOutsideZeroToOne` returns the scores -0.5, 0.25, 1.75 and a value that is no number: a breach is any order but that one, or a row that does not show its score as `%.8f` formats it (REQ-SNTCH-005, REQ-SNTCH-006). `testCommandReadsTwoAttributesAndCallsNothingElse` records every call on the stand in and on the two MBean stand ins it returns: a breach is a call other than `getSnitchName` and `getScoresWithPort`, the two proxy getters and `output`, or one of the two reads made more than once (REQ-SNTCH-013, problem 5). `testSnitchOffReadsNoScore` returns another class name as the snitch: a breach is a call of `getDynamicEndpointSnitchInfoProxy` (REQ-SNTCH-010, problem 3).
3. `org.chronitondb.nodetool.DynamicSnitchScoresPageTest`, a unit test that reads the reference page, `NEWS-chronitondb.txt` and the delta entry as text from the project root, and the output of the command from a node as test 1 does. `testPageNamesTheCommandAndEachColumnWithItsMeaning`: a breach is a page without `nodetool dynamicsnitchscores`, a column of the header the command prints that the page's table of columns does not name, a column of that table that the header does not have, or a column whose meaning on the page is empty (REQ-SNTCH-016, problem 7). `testPageGivesBothOneLineAnswers`: a breach is a page that does not hold the off line or the empty line as the command prints it on the node (REQ-SNTCH-017, problem 7). `testNewsNamesTheCommand`: a breach is a `NEWS-chronitondb.txt` whose section of new features does not hold `nodetool dynamicsnitchscores` (REQ-SNTCH-018). `testDeltaEntryStatesTheEdit`: a breach is a delta entry without `NodeTool.java`, `DynamicSnitchScores` or the words `list of commands` (REQ-SNTCH-019).
4. `org.chronitondb.nodetool.test.DynamicSnitchScoresNodesTest`, an in-JVM distributed test on two nodes, with nodetool run through each instance. Node 1 starts with the configuration that the in-JVM distributed tests give a node, in which the dynamic snitch is on. Node 2 starts with `dynamic_snitch: false`. `testEachNodeHasTheCommand` runs `help` and the command on each node: a breach is a node whose `help` does not list the command, or an exit status other than 0 (REQ-SNTCH-001, REQ-SNTCH-011). `testNodeWithTheSnitchOffInItsFilePrintsTheOffLine`: a breach is a node 2 that prints anything but the off line, or a `describecluster` on node 2 that does not print `DynamicEndPointSnitch: disabled` (REQ-SNTCH-010, REQ-SNTCH-012, problem 3). `testNodeWithTheSnitchOnDoesNotPrintTheOffLine`: a breach is a node 1 that prints the off line, or a `describecluster` on node 1 that does not print `DynamicEndPointSnitch: enabled` (REQ-SNTCH-012). Through an instance, nodetool is given a new dynamic snitch at each run and not the one of the node (point 10 of section 4), so on node 1 the command prints the empty line whatever the node has read, and this test asserts no score. Tests 1 and 6 read the scores of a node.
5. `org.chronitondb.nodetool.upgrade.DynamicSnitchScoresUpgradeTest`, an in-JVM upgrade test on two nodes, from Apache Cassandra 5.0.9, the release that `tools/chronitondb/upgrade-source.txt` pins and `JvmViewsUpgradeTest` starts from, to the change and back. `testCommandOnEachNodeThroughUpgradeAndRollback`: a breach is a node of 5.0.9 on which the command ends with another exit status than 1, a node of the change on which it ends with another status than 0, a mixed cluster that fails a read or a write of a user table, or a row of a user table that is not read back after the rollback (REQ-SNTCH-001, problem 6).
6. `test/distributed/org/chronitondb/nodetool/python/dynamic_snitch_scores_test.py`, a Python distributed test on real node processes on one host, which [testing.md](../../process/testing.md#test-depth) asks for where the output of nodetool and real processes are concerned. It is no class, so it stands in no list below, and the Planned file list names it. It runs with the line's other Python distributed tests, on Apache Cassandra's cassandra-dtest and ccm, in the developer's and the tester's test runs. Each test builds a cluster of its own. `test_a_node_shows_a_score_for_each_node_it_read_from` starts three nodes, writes rows to a table at replication factor 3, reads them through node 1 at the consistency level `ALL`, and runs the command on node 1 until its output holds a row for each of the three addresses, with a bound on the wait: a breach is a wait that ends without the three rows, a row whose score does not parse as a number, rows that are not in ascending order of score, or an exit status other than 0 (the acceptance criterion, REQ-SNTCH-002, REQ-SNTCH-006, REQ-SNTCH-011, problem 2). `test_print_port_adds_the_storage_port` runs the command on that node with `-pp`: a breach is a row whose address does not end with the storage port of its node (REQ-SNTCH-004). `test_a_node_started_with_the_snitch_off_prints_the_off_line` starts a node with `dynamic_snitch: false` in its file: a breach is an output that is not the off line alone, or an exit status other than 0 (REQ-SNTCH-010, REQ-SNTCH-011, problem 3). `test_a_restarted_node_starts_without_the_scores_of_before` restarts node 1 after the reads and runs the command before any new read of the test: a breach is an output that still holds the three rows with the scores of before the restart (problem 2).

The edge cases of the requirements, each with its test: no entry (tests 1 and 4), one entry and many (tests 1 and 6), equal scores (test 1), a score below 0, above 1 and no number (test 2), an address of IPv6, a key with a host name and a key with no mark (tests 1 and 2), a key that is no address (test 2), the dynamic snitch off by the file and off by JMX on a running node (tests 1, 4 and 6), and a restart (test 6). A node that is down cannot be reached by nodetool, as for every command, and has no test of its own. The limit is the number of nodes of a cluster, and a large input cannot come from an operator, because the command takes no argument. Concurrent runs share nothing. The dynamic snitch turned off between the two reads of one run is a window of two JMX calls that no test can hit every time: section 13 names it as a known limitation, and no test covers it.

The callers of what the change edits, and the tests that show them unaffected. The list of commands in `NodeTool.execute` is read at each start of nodetool, so every test that runs a nodetool command runs the edited method. `NodeToolTest.testCommands` of Apache Cassandra runs `help`, a command and a name that is no command, and the unit tests of Apache Cassandra's commands under `test/unit/org/apache/cassandra/tools/nodetool/` run their commands through the same list. Test 1 compares the list of `nodetool help` with the one of the base.

The code review reads what no test shows: that the command class holds no field and no catch but the one of section 1, that it turns a key into an address through `InetAddressAndPort.getByName` and holds no parser of its own, that the hook is the import and the one line of section 3 and alters no line of `NodeTool.java`, that the delta entry says of the edit what the diff shows, and that the change adds no setting, no system property, no MBean and no log line.

The parity suite does not exist on this line yet. Until it exists, the stock suites named below pass unchanged, as exit criterion 4 of [testing.md](../../process/testing.md#exit-criteria) says.

### Tests for this change

org.chronitondb.nodetool.DynamicSnitchScoresTest
org.chronitondb.nodetool.DynamicSnitchScoresOutputTest
org.chronitondb.nodetool.DynamicSnitchScoresPageTest
org.chronitondb.nodetool.test.DynamicSnitchScoresNodesTest
org.chronitondb.nodetool.upgrade.DynamicSnitchScoresUpgradeTest

### Existing suites at risk

org.apache.cassandra.distributed.test.NodeToolTest
org.apache.cassandra.tools.nodetool.StatusTest
org.apache.cassandra.tools.nodetool.RingTest
org.apache.cassandra.tools.nodetool.GossipInfoTest
org.apache.cassandra.tools.nodetool.AutoRepairStatusTest
org.apache.cassandra.tools.nodetool.SjkTest
org.apache.cassandra.tools.nodetool.UninitializedServerTest
org.apache.cassandra.locator.DynamicEndpointSnitchTest

### Apache Cassandra suites run unchanged

org.apache.cassandra.distributed.test.NodeToolTest
org.apache.cassandra.tools.nodetool.StatusTest
org.apache.cassandra.tools.nodetool.RingTest
org.apache.cassandra.tools.nodetool.GossipInfoTest
org.apache.cassandra.tools.nodetool.AutoRepairStatusTest
org.apache.cassandra.tools.nodetool.SjkTest
org.apache.cassandra.tools.nodetool.UninitializedServerTest
org.apache.cassandra.locator.DynamicEndpointSnitchTest

### Tracing test

does not apply, because the command is no request of a client and runs no code on a traced path, so the change adds no trace event and Apache Cassandra's tracing is unchanged

### Formats and configurations

no

## 15. Not covered and follow-ups

1. **A row for every node of the ring.** DEC-SNTCH-0002 put it out. A node with no score has no row, and the reference page says so.
2. **The other values of the dynamic snitch.** The update interval, the reset interval, the badness threshold, the severity and the latencies behind a score are not in the output. Each stays readable over JMX. Whether the command shows them is a later item of its own.
3. **A cluster wide view.** The command shows the node that nodetool is connected to. One run that lists the scores of every node is not part of this item: DEC-SNTCH-0002 chose the content of one node's attribute.
4. **A virtual table of the scores.** Not part of this item: the issue asks for nodetool.
5. **A 6.0 line.** Apache Cassandra 6.0 and trunk build nodetool with another library (point 11 of section 4). This item changes no line but `chronitondb-sandbox`. Whether a 6.0 line gets this command is a later item of its own.
6. **A switch.** Section 3 says why the feature has none. A switch would also need the project's own configuration file, which no line has yet ([PRINCIPLE-026](../../process/principles.md#principle-026)).
7. **The shell completion.** `debian/nodetool-completion` is not edited. It is a file of Apache Cassandra that holds none of the commands added since 4.0 (point 16 of section 4), so the command is in the same place there as those.
8. **Items that plan edits to the same files.** The merged design records of the JVM runtime table and of the startup checks table plan edits to `docs/delta/README.md` and to `NEWS-chronitondb.txt`. Their code is not on the line yet and no pull request for it is open. The change that merges later keeps the lines of the others.

Two gaps in Apache Cassandra's code were met on the way and are left for items of their own ([PRINCIPLE-014](../../process/principles.md#principle-014)). The feature needs neither fixed.

1. The JMX attribute `Scores` fails where two nodes share an address and differ in their port (point 13 of section 4). It was read in the code and not shown by a run. The command does not read that attribute.
2. A nodetool command that reads an MBean that is not there says `Server is not initialized yet, cannot run nodetool.` whatever the reason (point 7 of section 4). The command avoids it for a dynamic snitch that is off, and meets it only in the window that section 13 names.

## New terms

None.

## Where problems could occur

Worst case first.

1. **nodetool refuses every command.** An operator who runs any nodetool command of a release with the change gets an error and no result, so the node cannot be drained, repaired or looked at with nodetool until the release is replaced. JMX and the node itself are not affected. It would come from the hook in `NodeTool.java`: a command class that the parser of nodetool cannot take, such as one without its annotation, makes `NodeTool.execute` fail when it builds its parser, before it reads which command was asked for. An import from Apache Cassandra that adds a command of the same name would give the parser two commands named `dynamicsnitchscores`. Or a line of the list is lost in the edit, and one command of Apache Cassandra is gone.
2. **The command prints a wrong row.** An operator reads a score beside the wrong address, misses a node the snitch holds a score for, sees a node twice, reads the rows in a wrong order, or sees the scores of another node than the one asked. The operator could then take a healthy node for a slow one, and for example give it a severity, or miss the node that is slow. It would come from the steps of `DynamicSnitchScores.execute` that turn keys into addresses, sort and print.
3. **The command is wrong about whether the dynamic snitch is enabled.** It prints the off line on a node whose dynamic snitch is on, so an operator believes the node does not rate its peers. Or it reads the scores on a node whose dynamic snitch is off and ends in `Server is not initialized yet, cannot run nodetool.`, which sends an operator to look for a fault in the start of the node. It would come from the comparison of step 1, or from a later change to how `describecluster` decides.
4. **A key the command cannot read.** An import changes the form in which the node writes an address into the map. The command then fails at every run on a node that holds a score. Or the new form is one that `InetAddressAndPort.getByName` reads as a host name, and the command prints the address that name resolves to.
5. **A run changes the node.** The command calls an operation of an MBean, such as `setSeverity` or `updateSnitch`, and an operator who only wanted to look has changed how the node rates its peers.
6. **A script fails after a rollback or during an upgrade.** A script that runs the command on every host gets exit status 1 on a host whose nodetool does not have it.
7. **The page misleads.** An operator takes a node with no row for a node that is down or for one with a perfect score, takes the empty line for a fault, or takes the scores of one node for those of the cluster.

### Test plan

1. Problem 1: `DynamicSnitchScoresTest.testHelpListsTheCommand` and `testHelpStillListsEveryEarlierCommand` run the real nodetool and compare its list with the one of the base, and every test of this plan and every test of Apache Cassandra that runs a nodetool command fails where the parser cannot be built. An import that brings a command of the same name fails those tests in the test run of the import. These tests run in the developer's test run before each commit, in the tester's run, in the tests of the changed areas on the pull request, and in the full test suites before an import merges and before a release candidate is promoted ([testing.md](../../process/testing.md#when-each-test-runs)).
2. Problem 2: `DynamicSnitchScoresTest.testOneRowForEachEntryOfTheMap` against expected values written out in the test and against the map of the snitch object, `testRowsWithTheSameScoreAreOrderedByAddress`, `testAddressWithoutAndWithThePort`, `DynamicSnitchScoresOutputTest.testScoresOutsideZeroToOne`, and the Python test on three real node processes, which reads through one node and finds a row for each node on that node. They run in the same runs as the tests of problem 1.
3. Problem 3: `DynamicSnitchScoresTest.testSnitchOffPrintsTheOffLine` and `testAgreesWithDescribeCluster`, `DynamicSnitchScoresNodesTest` on a node that starts with the dynamic snitch off beside one that starts with it on, and the Python test on a real process started with `dynamic_snitch: false`. A later change to `DescribeCluster.execute` that makes the two differ fails `testAgreesWithDescribeCluster`.
4. Problem 4: `DynamicSnitchScoresOutputTest.testKeyThatIsNoAddressThrowsBeforeARowIsPrinted` shows the failure, and `DynamicSnitchScoresTest.testAddressWithoutAndWithThePort` reads the keys that a real snitch writes, so an import that changes their form fails it in the test run of the import. A new form that reads as a host name which resolves is caught only where that test compares the printed address with the one it gave the snitch, which it does.
5. Problem 5: `DynamicSnitchScoresTest.testNodeIsUnchangedByARun` on the real MBeans, `DynamicSnitchScoresOutputTest.testCommandReadsTwoAttributesAndCallsNothingElse` on the stand in, and the code review of the class.
6. Problem 6: `DynamicSnitchScoresUpgradeTest` shows the exit status on a node of Apache Cassandra 5.0.9 and on a node of the change. That a script handles it no test can show: the reference page says what a nodetool without the command does.
7. Problem 7: `DynamicSnitchScoresPageTest` compares the page with the header and the two one line answers of a node. That an operator reads the meaning right no test shows: the review of the page reads the sentences on which nodes have a row, on what the empty line means and on whose scores a run shows.

## Planned file list

```
src/java/org/chronitondb/nodetool/DynamicSnitchScores.java new
src/java/org/apache/cassandra/tools/NodeTool.java stock
test/unit/org/chronitondb/nodetool/DynamicSnitchScoresTest.java test
test/unit/org/chronitondb/nodetool/DynamicSnitchScoresOutputTest.java test
test/unit/org/chronitondb/nodetool/DynamicSnitchScoresPageTest.java test
test/distributed/org/chronitondb/nodetool/test/DynamicSnitchScoresNodesTest.java test
test/distributed/org/chronitondb/nodetool/upgrade/DynamicSnitchScoresUpgradeTest.java test
test/distributed/org/chronitondb/nodetool/python/dynamic_snitch_scores_test.py test
docs/reference/nodetool/dynamicsnitchscores.md new
docs/delta/dynamic-snitch-scores-command.md new
docs/delta/README.md edit
NEWS-chronitondb.txt edit
```

The one stock file carries the hook of section 3 and nothing else. The coverage file and the page skeleton next to this record are not in the list: they change only with this record.

### Shared with open items

None.

No pull request is open on the repository, as listed on 2026-12-16. Item 8 of section 15 names two merged design records whose code is not written yet and that plan edits to files of this list.

### Waivers

1. [testing.md, Scenarios](../../process/testing.md#scenarios), item 6: the designer writes the scenarios of a feature item in the design record's pull request, tagged `@wip`. Waived because nothing that runs a scenario exists on this line: [testing.md, Test levels](../../process/testing.md#test-levels) says that the scenario module `test/bdd/` and its shared step library are not built yet, and the test framework they need is a dependency that only an item of its own adds ([PRINCIPLE-049](../../process/principles.md#principle-049)). A scenario written now could not fail before the code and pass after it. Every requirement is proven instead by a JUnit test with one row in `ac-coverage.md` ([PRINCIPLE-063](../../process/principles.md#principle-063)). The maintainers approve the waiver with this record.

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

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
| References | Issue #221. Line `chronitondb-sandbox`. Apache base commit `76550e931481e965ae3283d8cf4a59c320d74c55` (Apache Cassandra `cassandra-5.0`). No feature spec and no plan: the one-item path. Decision records [DEC-SNTCH-0001](decisions/DEC-SNTCH-0001-nodetool-gains-the-command-dynamicsnitchscores.md), [DEC-SNTCH-0002](decisions/DEC-SNTCH-0002-the-command-lists-the-nodes-the-snitch-holds-a-score-for.md), [DEC-SNTCH-0003](decisions/DEC-SNTCH-0003-a-node-with-the-dynamic-snitch-off-answers-in-one-line.md) and [DEC-SNTCH-0004](decisions/DEC-SNTCH-0004-the-snitch-scores-command-stays-at-normal-risk.md). The coverage file [ac-coverage.md](ac-coverage.md) and the page skeleton [page-dynamicsnitchscores.md](page-dynamicsnitchscores.md). |
| Areas | tools, observability |
| Risk | Normal: the label of the issue. The worst Bug Category of the change is Correctness, a wrong row in the output of the command, which an operator then acts on. The class table of [classification.md](../../process/classification.md#risk) rates an incorrect response Critical. Problem 1 of [Where problems could occur](#where-problems-could-occur) names the fault with its tests. The next worst is a nodetool that refuses every command, problem 2, which this record reads as a response crash of a tool and not as a node that is unavailable, since the node serves its clients as before. The maintainers decided that the work keeps Normal risk with the first fault named, for this command only: [DEC-SNTCH-0004](decisions/DEC-SNTCH-0004-the-snitch-scores-command-stays-at-normal-risk.md). The floor of [classification.md](../../process/classification.md#the-floor), which keeps a change to a public interface at Normal risk at least, applies, because the feature adds a nodetool command. No file of the change lies on a path of the Critical floor of that page, and its code takes no part in an area of that floor. |
| Size | Normal: one command class, a hook in one file of Apache Cassandra and a refactor of one condition in a second, a name that is kept for the line once shipped, and tests at four levels: unit, in-JVM distributed, upgrade and Python distributed. |
| Reach | One area: nodetool. Fork code in the new package `org.chronitondb.nodetool`, and two edits in `org.apache.cassandra.tools`: the hook and the refactor of [section 3](#apache-cassandra-hook-points). |
| Touches | public interface (command line tools and arguments), new input or privilege (the keys of the map, which the command splits into an address and a port, and the four JMX permissions that a role needs to run the command), new feature or switch |
| Exceptions | None |

Revision history, one row for each version:

| Version | Date | Change | Decision record |
|---|---|---|---|
| 1 | 2026-12-16 | First version | DEC-SNTCH-0001, DEC-SNTCH-0002, DEC-SNTCH-0003, DEC-SNTCH-0004 |

Full history in git: [commits of this file](https://github.com/chronitonlabs/chronitondb/commits/chronitondb-sandbox/docs/design/SNTCH-dynamic-snitch-scores/design-record.md)

Location: `docs/design/SNTCH-dynamic-snitch-scores/`, the directory of the fork feature with the key `SNTCH`, which this record proposes and the merge of its pull request reserves ([feature keys](../../process/additive.md#feature-keys-and-requirement-ids)), with the coverage file `ac-coverage.md` next to it. Every section is filled, or says "does not apply, because" with the reason.

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

A rule of the project is cited by its id from [principles.md](../../process/principles.md), as a link to its entry. This document cites nothing that a reader of the repository cannot open.

The Risk, Size and Reach rows are the item's class, as [classification.md](../../process/classification.md) defines it, and match the issue's `risk:normal`, `size:normal` and `reach:one-area` labels. The issue also carries `kind:additive`, so the item is a fork feature that fits one item. It has no feature spec and no plan. Its requirements carry the ids `REQ-SNTCH-nnn`, and [section 3](#3-apache-cassandra-behaviour-preservation) states the feature class.

The words of this record:

1. "The command" is `nodetool dynamicsnitchscores`.
2. "The node" is the node that nodetool is connected to in a run of the command: the local node, or the one the options `-h` and `-p` name.
3. "The map" is what the JMX attribute `ScoresWithPort` of the node's MBean `org.apache.cassandra.db:type=DynamicEndpointSnitch` returns in a run of the command: one entry for each node the dynamic snitch of the node holds a score for, with the text of that node's address and port as its key and the score as its value.
4. "The dynamic snitch is enabled" on a node whose JMX attribute `SnitchName` of the MBean `org.apache.cassandra.db:type=EndpointSnitchInfo` is the full class name of the dynamic snitch, `org.apache.cassandra.locator.DynamicEndpointSnitch`. That is the test by which `nodetool describecluster` prints `DynamicEndPointSnitch: enabled`.
5. "The off line" is the text `The dynamic snitch is not enabled on this node`, and "the no scores line" is the text `The dynamic snitch on this node does not hold any scores`.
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

`TableBuilder` pads every column to its widest value, the last column too, so a line of the table can end with spaces that this example does not show.

The node `10.0.0.4` has no row, because the snitch holds no score for a node it has not read from since the last reset ([section 4](#4-prior-art-reviewed), point 5). A node can have a row for itself, because a read it serves itself gives a sample for its own address (point 2).

How it works. The class `DynamicSnitchScores` in the new package `org.chronitondb.nodetool` extends `NodeTool.NodeToolCmd`, as every command of Apache Cassandra does: `NodeTool.NodeToolCmd`, `src/java/org/apache/cassandra/tools/NodeTool.java:348`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, is a public class with the method `execute` to override, at line 442, and the option `-pp` at line 366 with its field `printPort` at line 367. The class carries the annotation `@Command` with the name `dynamicsnitchscores`. Its method `execute` runs in the process of nodetool and does these steps, in this order:

1. It asks the node whether the dynamic snitch is enabled. It reads the attribute `SnitchName` through `NodeProbe.getEndpointSnitchInfoProxy`, `src/java/org/apache/cassandra/tools/NodeProbe.java:1174`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, and gives the text to the method `DescribeCluster.isDynamicSnitch`, which this change adds to `DescribeCluster.java` ([Apache Cassandra hook points](#apache-cassandra-hook-points)). The method returns whether the text equals `DynamicEndpointSnitch.class.getName()`, the comparison that `DescribeCluster.execute`, `src/java/org/apache/cassandra/tools/nodetool/DescribeCluster.java:43`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, makes at line 51 today. Where it returns false, the command prints the off line and returns.
2. It reads the map, once, through `NodeProbe.getDynamicEndpointSnitchInfoProxy`, at line 1186 of `NodeProbe.java`. If the read throws and the root cause of what it throws is an `InstanceNotFoundException`, the node has no MBean of a dynamic snitch at that moment, so the command prints the off line and returns. It throws anything else again as it caught it. `SetAutoRepairConfig.execute` of Apache Cassandra tests the root cause the same way ([section 4](#4-prior-art-reviewed), point 19). Where the map is empty, the command prints the no scores line and returns.
3. It splits each key of the map into the text of an address and a port, and keeps both as text. A key has the form that point 12 of [section 4](#4-prior-art-reviewed) cites, such as `/10.0.0.2:7000`: a host name that can be empty, the mark `/`, the address, a colon and the port, with an address of IPv6 in square brackets. The command takes the text after the last `/`, or the whole key where it holds no `/`, and gives it to `HostAndPort.fromString` of the library Guava, the call by which Apache Cassandra splits such a text (point 18 of section 4). Where the result has no port, the command throws an `IllegalArgumentException` whose message names the key. The command builds no `InetAddress` and calls nothing that asks a name service or the network interfaces of the host that runs nodetool. So it prints an address as the node wrote it, on any host, and an address of IPv6 with a scope, such as `fe80:0:0:0:0:0:0:1%eth0`, is among them.
4. It sorts the entries by score, the lowest first, with `Double.compare`. Entries whose scores are equal under `Double.compare` are in the order of their keys, as `String.compareTo` orders two texts.
5. It builds one table with `TableBuilder`, `src/java/org/apache/cassandra/tools/nodetool/formatter/TableBuilder.java:49`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, as `ListPendingHints.execute` does: a header row with `Endpoint` and `Score`, and one row for each entry. Without `-pp` the address of a row is the host of the split, which `HostAndPort.getHost` returns. With `-pp` it is what `HostAndPort.toString` returns for the split: the host, a colon and the port, with a host that holds a colon in square brackets. The score is formatted with `String.format(Locale.ROOT, "%.8f", score)`. The command prints the table to the standard output of nodetool.

The command builds every row before it prints the first, so a key that it cannot split ends the run with no row printed. Its one catch is the one of step 2. What it throws goes to `NodeTool.execute`, `src/java/org/apache/cassandra/tools/NodeTool.java:96`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. The command holds no field beside the ones of `NodeTool.NodeToolCmd` and starts no thread, and its method `execute` makes no call to the node beside the two reads of steps 1 and 2. Around `execute`, every nodetool command opens and closes a JMX connection through `NodeProbe.connect`, which is code of Apache Cassandra that the change does not edit.

Why the command reads `ScoresWithPort` in both forms of its output. Commands of Apache Cassandra pick between two attributes, one with the port and one without. For the scores the one without the port is `DynamicEndpointSnitchMBean.getScores`, which is deprecated since 4.0 and fails where two nodes share an address ([section 4](#4-prior-art-reviewed), point 13). So the command reads the one attribute that holds every node, and leaves the port out of the text it prints unless `-pp` is given.

What of step 3 is code of the command. Apache Cassandra writes the form of a key and has no method that reads it back without asking the JDK about the host: `InetAddressAndPort.getByName` does ask (point 18 of section 4), which for a host name is a request to a name service, and for an address with a scope a question to the network interfaces of the host that runs nodetool. So the cut of a key at its last `/` is code of the command, the mirror of the line that writes the mark (point 12 of section 4), and the split of the rest into host and port is Guava's, as in Apache Cassandra. There is no logic of Apache Cassandra to share for the cut ([PRINCIPLE-010](../../process/principles.md#principle-010)).

What of step 3 is not verified. What `HostAndPort.fromString`, `HostAndPort.getHost` and `HostAndPort.toString` return for each form of a key is unverified: the source of Guava 32.0.1-jre, the version the line builds with, was not read, and no run was made. Tests 1 and 2 of [section 14](#14-testing) assert the printed text for each form: an address of IPv4, of IPv6 and of IPv6 with a scope, a key with a host name, a key with no mark, a key with no port and a key whose port is no number.

### Requirements

REQ-SNTCH-001 (ubiquitous): The tool nodetool MUST have the command `dynamicsnitchscores`. Source: the acceptance criterion and DEC-SNTCH-0001.

REQ-SNTCH-002 (event driven): When the command runs on a node whose dynamic snitch is enabled and the map holds at least one entry, the command MUST print exactly one row for each entry of the map. Source: the acceptance criterion and DEC-SNTCH-0002.

REQ-SNTCH-003 (state driven): While the option `-pp` is not given, each row MUST show as its address the text of the address in the key of its entry, without the host name, the mark `/`, the square brackets and the port of that key. Source: DEC-SNTCH-0002 and [PRINCIPLE-060](../../process/principles.md#principle-060).

REQ-SNTCH-004 (optional feature): Where the option `-pp` is given, each row MUST show as its address the text of the address in the key of its entry, in square brackets where that text holds a colon, followed by a colon and the port of that key. Source: DEC-SNTCH-0001, which gives the command the options of every nodetool command, and [PRINCIPLE-060](../../process/principles.md#principle-060).

REQ-SNTCH-005 (ubiquitous): The command MUST show in each row the score of its entry as `String.format(Locale.ROOT, "%.8f", score)` returns it. Source: DEC-SNTCH-0002.

REQ-SNTCH-006 (ubiquitous): The rows MUST be in the order of their scores as `Double.compare` orders them, the lowest first. Source: DEC-SNTCH-0002.

REQ-SNTCH-007 (ubiquitous): The command MUST print rows whose scores are equal under `Double.compare` in the order of their keys as `String.compareTo` orders them. Source: problem 1, since without it two runs on the same map could print the rows in two orders.

REQ-SNTCH-008 (event driven): When the command prints rows, it MUST print before them one header row with the column names `Endpoint` and `Score`. Source: DEC-SNTCH-0002.

REQ-SNTCH-009 (event driven): When the command runs on a node whose dynamic snitch is enabled and the map is empty, the command MUST print to its standard output the no scores line and nothing else. Source: DEC-SNTCH-0002.

REQ-SNTCH-010 (event driven): When the command runs on a node whose dynamic snitch is not enabled, the command MUST print to its standard output the off line and nothing else. Source: DEC-SNTCH-0003.

REQ-SNTCH-011 (event driven): When the command has printed rows, the no scores line or the off line, nodetool MUST end with exit status 0. Source: DEC-SNTCH-0003.

REQ-SNTCH-012 (ubiquitous): The command MUST take the dynamic snitch of a node as enabled exactly when `nodetool describecluster` prints `DynamicEndPointSnitch: enabled` for that node. Source: DEC-SNTCH-0003 and [PRINCIPLE-010](../../process/principles.md#principle-010), since both commands call the one method `DescribeCluster.isDynamicSnitch`.

REQ-SNTCH-013 (ubiquitous): The method `execute` of the command MUST make no call to the node beside the read of the attribute `SnitchName` and the read of the attribute `ScoresWithPort`. Source: DEC-SNTCH-0001, which makes the command read only, and problem 5.

REQ-SNTCH-014 (unwanted behaviour): If the command cannot split a key of the map into the text of an address and a port, then the command MUST throw an `IllegalArgumentException` before it prints a row. Source: [PRINCIPLE-030](../../process/principles.md#principle-030), which lets a listing be complete or an error and never a part.

REQ-SNTCH-015 (ubiquitous): The output of `nodetool help` MUST still list every command that it lists on the line before the change. Source: problem 2, [PRINCIPLE-001](../../process/principles.md#principle-001) and [PRINCIPLE-002](../../process/principles.md#principle-002).

REQ-SNTCH-016 (ubiquitous): The reference page `docs/reference/nodetool/dynamicsnitchscores.md` MUST name the command and each column of its output, each column with its meaning. Source: [PRINCIPLE-077](../../process/principles.md#principle-077).

REQ-SNTCH-017 (ubiquitous): The reference page MUST give the off line and the no scores line, each by its exact text. Source: [PRINCIPLE-077](../../process/principles.md#principle-077).

REQ-SNTCH-018 (ubiquitous): The file `NEWS-chronitondb.txt` MUST name the command under new features. Source: [PRINCIPLE-077](../../process/principles.md#principle-077) and [PRINCIPLE-002](../../process/principles.md#principle-002).

REQ-SNTCH-019 (ubiquitous): The delta entry `docs/delta/dynamic-snitch-scores-command.md` MUST state each edit that the change makes to a file of Apache Cassandra. Source: [PRINCIPLE-011](../../process/principles.md#principle-011).

REQ-SNTCH-020 (unwanted behaviour): If the read of the attribute `ScoresWithPort` fails and the root cause of the failure is an `InstanceNotFoundException`, then the command MUST print to its standard output the off line and nothing else. Source: DEC-SNTCH-0003 and problem 3.

REQ-SNTCH-021 (ubiquitous): The command `nodetool describecluster` MUST print its lines `Snitch:` and `DynamicEndPointSnitch:` for a node as on the line before the change. Source: [PRINCIPLE-010](../../process/principles.md#principle-010), which lets a refactor of a file of Apache Cassandra keep its behaviour, [PRINCIPLE-002](../../process/principles.md#principle-002) and problem 3.

REQ-SNTCH-022 (ubiquitous): The reference page MUST name each of the four permissions that a role needs to run the command on a node whose JMX access is authorised by roles. Source: [PRINCIPLE-077](../../process/principles.md#principle-077) and problem 7.

REQ-SNTCH-023 (unwanted behaviour): If the read of the attribute `ScoresWithPort` fails and the root cause of the failure is no `InstanceNotFoundException`, then the command MUST throw what the read threw. Source: [PRINCIPLE-030](../../process/principles.md#principle-030) and problem 3, since a catch that took every failure for a dynamic snitch that is off would hide a read that the node refused.

The edits of REQ-SNTCH-019 are the two of [Apache Cassandra hook points](#apache-cassandra-hook-points): the import and the one line added to the list of commands in `NodeTool.java`, and the method `isDynamicSnitch` with the call of it in `DescribeCluster.java`. The four permissions of REQ-SNTCH-022 are those of item 3 of [section 10](#10-threat-model-and-security).

What the exit status of a failed run is. `NodeTool.execute` turns what a command throws into an exit status: status 1 with the line `nodetool: ` and the message for an `IllegalArgumentException` or an `IllegalStateException`, at lines 277 to 288, and status 2 with the line `error: `, the message and the stack trace for anything else, at lines 289 to 293. So a key that cannot be split (REQ-SNTCH-014) ends with `nodetool: `, a message that names the key, and exit status 1. One failure leaves `NodeTool.execute` another way. For a root cause that is an `InstanceNotFoundException`, `NodeTool.err`, at line 324 of the same file, throws an `IllegalArgumentException` with the text `Server is not initialized yet, cannot run nodetool.` at line 328, from inside the second catch. `NodeTool.main`, at line 85, does not catch it, so the JVM ends with the trace of that exception and a status that is not 0. The command does not end this way for the MBean of the dynamic snitch (REQ-SNTCH-010, REQ-SNTCH-020). It ends this way, as every nodetool command does, on a node that has not registered the MBean `org.apache.cassandra.db:type=EndpointSnitchInfo` yet.

A score that lies outside 0 to 1 is inside REQ-SNTCH-005 and REQ-SNTCH-006. A severity that an operator sets is added to a score ([section 4](#4-prior-art-reviewed), point 1), so a score can be negative or above 1, and a severity can be any value of the type `double`. The format prints each, and `Double.compare` orders each: a value that is no number comes last, and -0.0 comes before 0.0, so those two are not equal scores for REQ-SNTCH-007. With `Locale.ROOT` the decimal mark is a point on every host, whatever the default locale of the JVM that runs nodetool is.

## 2. Decisions implemented

The maintainers answered the three visible choices of the change and its risk class on 2026-12-16. Each answer is a decision record of this feature.

1. [DEC-SNTCH-0001](decisions/DEC-SNTCH-0001-nodetool-gains-the-command-dynamicsnitchscores.md), 2026-12-16: nodetool gains the read only command `dynamicsnitchscores`. The shorter name `snitchscores`, and no new command with a reference page for `nodetool sjk mx`, were the other options.
2. [DEC-SNTCH-0002](decisions/DEC-SNTCH-0002-the-command-lists-the-nodes-the-snitch-holds-a-score-for.md), 2026-12-16: the command prints one row for each node the snitch holds a score for, the lowest score first, and one line where it holds none. A row for every node of the ring, with `?` where there is no score, was the other option.
3. [DEC-SNTCH-0003](decisions/DEC-SNTCH-0003-a-node-with-the-dynamic-snitch-off-answers-in-one-line.md), 2026-12-16: on a node whose dynamic snitch is not enabled the command prints one line that says so and ends with exit status 0. A failure with exit status 1 was the other option.
4. [DEC-SNTCH-0004](decisions/DEC-SNTCH-0004-the-snitch-scores-command-stays-at-normal-risk.md), 2026-12-16: the work stays at Normal risk, although the class table of [classification.md](../../process/classification.md#risk) rates a wrong row in the output, an incorrect response, as Critical. The Risk row and problem 1 name the fault with the tests that catch it. Critical risk, with the label of the issue raised, was the other option.

One record of the whole project binds the change: [DEC-GOV-0001](../../decisions/DEC-GOV-0001-what-stays-as-apache-cassandra-has-it.md), on what stays as Apache Cassandra has it.

The three tables of the line that show the state of a node were kept at Normal risk with the same fault named, each by a decision for its own work only ([DEC-JVMEM-0013](../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0013-the-view-stays-at-normal-risk-and-the-runs-of-its-two-tests-are-named.md), [DEC-JVMRT-0004](../JVMRT-jvm-runtime-view/decisions/DEC-JVMRT-0004-the-jvm-runtime-table-stays-at-normal-risk.md) and [DEC-STCHK-0003](../STCHK-startup-checks-view/decisions/DEC-STCHK-0003-the-startup-checks-table-stays-at-normal-risk.md)). None of them decides the class of this command, so DEC-SNTCH-0004 decides it, and it does so for this command only.

The Exceptions row names no principle. The record departs from none.

## 3. Apache Cassandra behaviour preservation

This statement follows the form of [section 2.8 of the feature spec template](../../process/templates/feature-spec.md#28-feature-class-and-switches), because a fork feature that fits one item has no feature spec.

Feature class: purely additive, because the feature is reachable only through a nodetool command that Apache Cassandra does not have.

Not applicable: the feature has no switch, because nothing needs it turned off. It runs only when an operator runs the command, in the process of nodetool, reads two JMX attributes that the node already serves, and changes nothing on the node ([PRINCIPLE-016](../../process/principles.md#principle-016)).

No departures from stock.

What an application sees from Apache Cassandra is unchanged: the change adds no code to a node and touches no statement, no result and no byte on the wire. What an operator sees from Apache Cassandra is unchanged too. Every command of nodetool prints what it printed, `nodetool describecluster` among them (REQ-SNTCH-021), and `dynamicsnitchscores` is a command that nodetool of Apache Cassandra refuses only because it does not have it ([PRINCIPLE-005](../../process/principles.md#principle-005)). One surface of Apache Cassandra that lists what nodetool holds shows one more entry: the list of commands that `nodetool help` prints, and with it the pages that a documentation build generates from that list ([section 13](#13-documentation)). The edge of [PRINCIPLE-002](../../process/principles.md#principle-002) says that such a surface shows what the project adds and that this is no difference to record. The node serves the same MBeans with the same attributes as before. No log line changes ([PRINCIPLE-008](../../process/principles.md#principle-008)).

No code default of a class of Apache Cassandra changes. No setting is added. The feature is present from the first release of the line that holds it. It does no work without being asked and adds nothing nodes share, so the edge of [PRINCIPLE-018](../../process/principles.md#principle-018) does not turn it off on a line whose first release is already out. The feature is built in this one item, so the item that adds the hook delivers the command whole, with its tests and its documentation ([PRINCIPLE-020](../../process/principles.md#principle-020)).

### Apache Cassandra hook points

There is no feature spec for a one-item feature, so the edits to files of Apache Cassandra are listed here. Two files are edited. One delta entry, `docs/delta/dynamic-snitch-scores-command.md`, with its row in the index of `docs/delta/README.md`, records both (REQ-SNTCH-019).

1. `src/java/org/apache/cassandra/tools/NodeTool.java`, the hook: one import of `org.chronitondb.nodetool.DynamicSnitchScores`, and one line in the list of commands of `NodeTool.execute`, `DynamicSnitchScores.class,`, after the line of `DropCIDRGroup.class` at line 124. nodetool knows a command only when its class is in that list, which the method gives to the parser at lines 248 to 252, so the command needs this hook. The line is added inside the list, so no line of Apache Cassandra is altered, and every class of Apache Cassandra stays in the list as it was (REQ-SNTCH-015).
2. `src/java/org/apache/cassandra/tools/nodetool/DescribeCluster.java`, a refactor that keeps the behaviour of the file: one new method, `public static boolean isDynamicSnitch(String snitchName)`, which returns `snitchName.equals(DynamicEndpointSnitch.class.getName())`, and the condition of line 51 of `DescribeCluster.execute`, which becomes a call of that method with the text that line 49 read. The command calls the same method in its step 1. So the check whether the dynamic snitch of a node is enabled stands in one place, which [PRINCIPLE-010](../../process/principles.md#principle-010) asks of a check that code of the project needs from a class of Apache Cassandra, and an import that changes how `describecluster` decides changes the command with it. `nodetool describecluster` prints what it printed (REQ-SNTCH-021). The maintainers approve this refactor with this record.

No other file of Apache Cassandra is edited. `NodeProbe.java` already gives nodetool both MBeans, and the MBeans of the node are not touched. A method of `NodeProbe` that reads the attribute and compares it would share the check as well. It would edit a third file of Apache Cassandra, so the method stands in the file that holds the check today ([PRINCIPLE-009](../../process/principles.md#principle-009)).

## 4. Prior art reviewed

The three sources are kept apart. Our line is ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. Its base is Apache Cassandra cassandra-5.0 at `76550e931481`. Apache Cassandra now is cassandra-5.0 at `8580124b50ac`, cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703`, the heads of those branches on 2026-12-16.

Our line does not change any file of Apache Cassandra that this section cites against its base: `git diff 76550e931481 df179a4e1f3b` is empty for `DynamicEndpointSnitch.java`, `DynamicEndpointSnitchMBean.java`, `InetAddressAndPort.java`, `EndpointSnitchInfo.java`, `NodeProbe.java`, `NodeTool.java`, `FailureDetector.java`, `StorageService.java`, `StorageProxy.java`, `DatabaseDescriptor.java`, `Config.java`, `AuthorizationProxy.java`, `ResponseVerbHandler.java`, `RequestCallbacks.java`, `ReadCallback.java`, `MBeanWrapper.java`, every file of the folder `src/java/org/apache/cassandra/tools/nodetool`, the test files that points 10, 16 and 17 and tests 1 and 7 of section 14 cite, and the files `security.adoc`, `gen-nodetool-docs.py`, `.gitignore` and `.build/parent-pom-template.xml` that points 15, 18 and 20 cite. So where a point gives one citation for the line, the base has the same code at the same lines. `DynamicEndpointSnitch.java`, `DynamicEndpointSnitchMBean.java`, `NodeTool.java`, `AutoRepairStatus.java`, `DescribeCluster.java` and `Sjk.java` were also compared with Apache Cassandra cassandra-5.0 at `8580124b50ac` and are the same there, byte for byte. Each point says what was read of Apache Cassandra 6.0 and trunk. A file a point does not name for a source was not read in that source.

1. **How a score is made.** `DynamicEndpointSnitch.updateScores`, `src/java/org/apache/cassandra/locator/DynamicEndpointSnitch.java:282`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, runs every `dynamic_snitch_update_interval`, 100 milliseconds by default. For each node it holds latency samples of, it divides the median of the samples by the largest median of all nodes, at line 315, and adds the severity that node gossips, at line 319, unless the node was started with the system property that ignores severities. It then replaces the whole map of scores, at line 323. So a score lies between 0 and 1 unless a severity is set, and a lower score is a faster node. Apache Cassandra cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703` have the same method at line 267 of the same file, with the same two steps.
2. **Where the samples come from.** A node records a sample for the peer that answered a read: `ResponseVerbHandler.doVerb`, `src/java/org/apache/cassandra/net/ResponseVerbHandler.java:36`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, at line 57, for the callbacks of reads only, since `ReadCallback.trackLatencyForSnitch`, `src/java/org/apache/cassandra/service/reads/ReadCallback.java:236`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, is the one that returns true. A read that got no answer in time records its timeout as the sample: `RequestCallbacks.onExpired`, `src/java/org/apache/cassandra/net/RequestCallbacks.java:149`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, at line 151. A read the node serves itself records a sample for the node's own address: `StorageProxy.LocalReadRunnable.runMayThrow`, `src/java/org/apache/cassandra/service/StorageProxy.java:2197`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, at line 2241. So the map can hold a score for the node itself. These three files were read on the line only.
3. **The scores are on JMX and nowhere else.** `DynamicEndpointSnitchMBean.getScoresWithPort`, `src/java/org/apache/cassandra/locator/DynamicEndpointSnitchMBean.java:27`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, returns the map with each address as text with its port. `DynamicEndpointSnitchMBean.getScores`, at line 30, returns it by address alone and is deprecated since 4.0. The MBean has the name `org.apache.cassandra.db:type=DynamicEndpointSnitch`, set at line 87 of `DynamicEndpointSnitch.java` on the line. Apache Cassandra cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703` have `getScoresWithPort` at the same line of the MBean. No nodetool command reads the map. `NodeProbe.getDynamicEndpointSnitchInfoProxy`, `src/java/org/apache/cassandra/tools/NodeProbe.java:1186`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, gives nodetool the MBean, and its one caller is `DescribeCluster.execute`, `src/java/org/apache/cassandra/tools/nodetool/DescribeCluster.java:43`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, which asks at line 53 for the name of the snitch underneath. The folder `src/java/org/apache/cassandra/tools/nodetool` of Apache Cassandra cassandra-5.0 at `8580124b50ac` lists the same 151 names as the line. In cassandra-6.0 at `0ef2b5294a12` it lists 169 names and in trunk at `3445acb75703` 170, and none of them holds "snitch", "score", "proximity" or "latency". The folder `src/java/org/apache/cassandra/db/virtual` holds no table of the scores at any of the three heads. Apache Cassandra 6.0 and trunk keep the method that gives nodetool the MBean: `NodeProbe.getDynamicEndpointSnitchInfoProxy`, `src/java/org/apache/cassandra/tools/NodeProbe.java:1266`, Apache Cassandra cassandra-6.0 at `0ef2b5294a12`, and line 1287 of the same file in trunk at `3445acb75703`.
4. **nodetool already wraps a general JMX command.** `Sjk`, `src/java/org/apache/cassandra/tools/nodetool/Sjk.java:68`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, is the command `nodetool sjk`. It runs the commands of the library sjk-core, which the line ships at version 0.14 (`.build/parent-pom-template.xml`, line 1116). The jar of that version holds the command class `org/gridkit/jvmtool/cmd/MxCmd`, with the options `--bean`, `--field` and `--get`. So `nodetool sjk mx --bean org.apache.cassandra.db:type=DynamicEndpointSnitch --get --field ScoresWithPort` asks a node for the map. What that command prints for the map is not verified: it was not run. It is a way to read any attribute by the names of its MBean and attribute. It has no help text on the scores, it does not follow the option `-pp` of nodetool, and on a node with the dynamic snitch off it meets an MBean that does not exist.
5. **A node with no samples has no score.** `DynamicEndpointSnitch.updateScores` builds the new map from the nodes that have samples and from no other, at lines 297 to 322 of `DynamicEndpointSnitch.java` on the line. `DynamicEndpointSnitch.reset`, at line 326, removes every sample, and the constructor schedules it every `dynamic_snitch_reset_interval`, at line 111. The default is 10 minutes: `Config.dynamic_snitch_reset_interval`, `src/java/org/apache/cassandra/config/Config.java:428`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. So after each reset the map is empty until the node reads again, and a peer the node has not read from since the last reset is not in the map. `Config.java` was read on the line only.
6. **How the snitch ranks a node with no score.** `DynamicEndpointSnitch.compareEndpoints`, `src/java/org/apache/cassandra/locator/DynamicEndpointSnitch.java:237`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, takes for a replica with no score the value of `DynamicEndpointSnitch.defaultStore`, at line 231 of the same file: the severity the replica gossips, which is 0.0 unless an operator set one. The map itself never holds that value.
7. **With the dynamic snitch off there is no MBean.** `DatabaseDescriptor.createEndpointSnitch`, `src/java/org/apache/cassandra/config/DatabaseDescriptor.java:1685`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, wraps the configured snitch in a `DynamicEndpointSnitch` at line 1690 only where the setting `dynamic_snitch` is true, which is the default (`Config.dynamic_snitch`, `src/java/org/apache/cassandra/config/Config.java:424`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`). The constructor of the dynamic snitch registers the MBean, at line 112 of `DynamicEndpointSnitch.java`. Apache Cassandra 6.0 and trunk decide the same way: `DatabaseDescriptor.applySnitch`, `src/java/org/apache/cassandra/config/DatabaseDescriptor.java:1832`, Apache Cassandra cassandra-6.0 at `0ef2b5294a12`, and `DatabaseDescriptor.applySnitch`, `src/java/org/apache/cassandra/config/DatabaseDescriptor.java:1845`, Apache Cassandra trunk at `3445acb75703`. A nodetool command that reads an MBean that does not exist ends in the text `Server is not initialized yet, cannot run nodetool.`, which `NodeTool.err`, `src/java/org/apache/cassandra/tools/NodeTool.java:324`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, gives at line 328 for every `InstanceNotFoundException`. That text would be wrong for a node whose dynamic snitch is off. `DescribeCluster.execute` avoids it: it asks the node for the class of its snitch first, at lines 49 to 51 of `DescribeCluster.java`, and reads the MBean only where that class is the dynamic snitch.
8. **How stock commands answer for a feature that is off.** `AutoRepairStatus.execute`, `src/java/org/apache/cassandra/tools/nodetool/AutoRepairStatus.java:45`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, prints `Auto-repair is not enabled` at line 52 and returns, so the exit status is 0. Apache Cassandra cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703` have the same line 52. A command that throws an `IllegalArgumentException` or an `IllegalStateException` ends with `nodetool: <message>` and exit status 1: `NodeTool.execute`, `src/java/org/apache/cassandra/tools/NodeTool.java:96`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, at lines 277 to 288.
9. **The output of the stock commands beside it.** `FailureDetectorInfo.execute`, `src/java/org/apache/cassandra/tools/nodetool/FailureDetectorInfo.java:34`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, prints one line for each endpoint with its value to eight decimal places, under the header `Endpoint,Phi`. `ListPendingHints.execute`, `src/java/org/apache/cassandra/tools/nodetool/ListPendingHints.java:41`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, prints one sentence when it has nothing to list and a table of `TableBuilder` otherwise. The option `-pp` of every command, with its field `NodeToolCmd.printPort`, `src/java/org/apache/cassandra/tools/NodeTool.java:367`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, makes a command print each address with its port. These files were read on the line only.
10. **The test harness for nodetool in a cluster of the tests.** `InternalNodeProbe.getDynamicEndpointSnitchInfoProxy`, `test/distributed/org/apache/cassandra/distributed/mock/nodetool/InternalNodeProbe.java:101`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, builds a new dynamic snitch at line 103 and does not return the one of the node. So nodetool as the in-JVM distributed tests run it cannot show the scores a node holds. This file was read on the line only.
11. **Apache Cassandra 6.0 and trunk build nodetool another way.** `NodeTool.java` of Apache Cassandra cassandra-6.0 at `0ef2b5294a12` and of trunk at `3445acb75703` imports `picocli.CommandLine` at line 47, where the line and Apache Cassandra 5.0 use the library airline. A command written for this line is not the same class on a 6.0 line.
12. **The form of an address in the map.** `DynamicEndpointSnitch.getScoresWithPort`, `src/java/org/apache/cassandra/locator/DynamicEndpointSnitch.java:336`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, takes each key at line 338 from `InetAddressAndPort.toString(boolean)`, which calls `InetAddressAndPort.toString(InetAddress, int)`, `src/java/org/apache/cassandra/locator/InetAddressAndPort.java:199`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. Its Javadoc, at lines 187 to 198, gives the form: the host name, the mark `/`, the address in numbers, a colon and the port, with an address of IPv6 in square brackets, and an empty host name where the name was not resolved. So a key reads `/10.0.0.2:7000`. The method looks for the last `/` of the text, at line 202, since a host name could hold one. Apache Cassandra cassandra-5.0 at `8580124b50ac` has both methods at the same lines. Apache Cassandra cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703` have `getScoresWithPort` at line 321 of its file, with the same call at line 323, and `toString(InetAddress, int)` at line 200 of its file. Two commands of Apache Cassandra print an address in two forms. `nodetool failuredetector` prints the form with the mark, such as `/10.0.0.2`: `FailureDetector.getPhiValues`, `src/java/org/apache/cassandra/gms/FailureDetector.java:213`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, takes it from `toString` at line 232. `nodetool status` prints the address alone, such as `10.0.0.2`: `StorageService.getLoadMap`, `src/java/org/apache/cassandra/service/StorageService.java:3928`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, takes it at line 3933 from `InetAddressAndPort.getHostAddress`, at line 132 of its file. `FailureDetector.java` and `StorageService.java` were read on the line only.
13. **The form of the map without the port fails where two nodes share an address.** `DynamicEndpointSnitch.getScores`, `src/java/org/apache/cassandra/locator/DynamicEndpointSnitch.java:331`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, builds its map at line 333 with `Collectors.toMap` and the address alone as the key, and gives that call no function for two entries with the same key. The Java API documentation of `Collectors.toMap` says that the call then throws an `IllegalStateException`. So on a cluster where two nodes share an address and differ in their port, a read of the attribute `Scores` fails once the snitch holds a score for both. This was read in the code and not shown by a run. The attribute is deprecated since 4.0 (point 3). Apache Cassandra cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703` have the same method at line 316 of the file.
14. **The dynamic snitch can be turned on and off on a running node.** `StorageService.updateSnitch`, `src/java/org/apache/cassandra/service/StorageService.java:6321`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, is an operation of the MBean of the storage service. Where it is given the class name of a snitch, it closes the dynamic snitch of the node at line 6340 and builds the new snitch, dynamic or not as its second argument says, at line 6345. `DynamicEndpointSnitch.close`, `src/java/org/apache/cassandra/locator/DynamicEndpointSnitch.java:150`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, removes the MBean at line 155. No nodetool command calls the operation: no file of the folder `src/java/org/apache/cassandra/tools` names it. So the dynamic snitch of a node can be off although `cassandra.yaml` turns it on, and the other way round, and a dynamic snitch that was built this way starts with no score. `StorageService.java` was read on the line only.
15. **Which permissions a run needs.** On a node whose JMX access is authorised by roles, a read of an attribute needs the permission `SELECT` on its MBean: `AuthorizationProxy.getRequiredPermission`, `src/java/org/apache/cassandra/auth/jmx/AuthorizationProxy.java:418`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, returns it for `getAttribute` at lines 422 to 424, and returns `DESCRIBE` for `isInstanceOf` at lines 433 to 437. Every nodetool command connects through `NodeProbe.connect`, `src/java/org/apache/cassandra/tools/NodeProbe.java:246`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, which builds its proxies of the MBeans `java.lang:type=Memory` and `java.lang:type=Runtime` with the method `ManagementFactory.newPlatformMXBeanProxy` of the JDK, at lines 329 and 331. That method is taken here to ask the server whether each MBean is an instance of its interface, which is a call of `isInstanceOf`. This is unverified: the worker holds no source of the JDK, and no run was made. Where it holds, a role needs `DESCRIBE` on those two MBeans before any command runs. The other proxies of `NodeProbe.connect`, at lines 270 to 321, are built with `JMX.newMBeanProxy`, which is taken here to make no call to the server, unverified in the same way. Apache Cassandra's own documentation grants a role for tools in read only mode `SELECT` and `DESCRIBE` on all MBeans: `doc/modules/cassandra/pages/managing/operating/security.adoc`, lines 527 and 528, on the line. Test 7 of [section 14](#14-testing) settles the set on a JMX server with authorisation. These files were read on the line only.
16. **How nodetool knows its commands and ends.** `NodeTool.execute`, `src/java/org/apache/cassandra/tools/NodeTool.java:96`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, holds the list of the command classes at lines 98 to 246 and gives it to the parser at lines 248 to 252. `NodeTool.main`, at line 85 of the same file, ends the process with the status that `execute` returns. nodetool ends with exit status 1 for a command it does not know: `NodeToolTest.testCommands`, `test/distributed/org/apache/cassandra/distributed/test/NodeToolTest.java:56`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, a test of Apache Cassandra, asserts it at line 60. What nodetool prints with that status was not checked by a run. No file under `test/` on the line holds the complete list of the commands: the name `autorepairstatus`, which is one of the list, stands in no file under `test/`. The file `debian/nodetool-completion` lists commands for the completion of a shell and holds none of the commands that were added since 4.0, such as `datapaths`, `listpendinghints` or `sjk`. These files were read on the line only.
17. **The test harnesses that reach the MBeans of a node.** `CQLTester.startJMXServer`, `test/unit/org/apache/cassandra/cql3/CQLTester.java:373`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, starts a JMX server in the JVM of a unit test, and `ToolRunner.invokeNodetool`, `test/unit/org/apache/cassandra/tools/ToolRunner.java:184`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, runs the script `bin/nodetool` as a process of its own against that server: `CQLTester.buildNodetoolArgs`, at line 541 of its file, puts the host and the port of that server into the command line, and `ToolRunner.invoke` starts the process at line 240. The node of a unit test has a dynamic snitch, since `test/conf/cassandra.yaml` sets `dynamic_snitch: true` at line 34. So a unit test reads the real MBean of its node through the real nodetool. In a cluster of the in-JVM distributed tests, `InternalNodeProbe.getEndpointSnitchInfoProxy`, `test/distributed/org/apache/cassandra/distributed/mock/nodetool/InternalNodeProbe.java:95`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, answers from the snitch of the node, so nodetool there sees whether the dynamic snitch of a node is enabled, and point 10 says why it sees no score of the node. A test of Apache Cassandra runs a command class on a stand in for the probe: `AutoRepairStatusTest`, `test/unit/org/apache/cassandra/tools/nodetool/AutoRepairStatusTest.java:49`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. These files were read on the line only.
18. **How Apache Cassandra splits a text into a host and a port.** `InetAddressAndPort.getByNameOverrideDefaults`, `src/java/org/apache/cassandra/locator/InetAddressAndPort.java:260`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, which `InetAddressAndPort.getByName` calls at line 227, gives the text to `HostAndPort.fromString` of the library Guava at line 262 and the host of the result to `InetAddress.getByName` of the JDK at line 267. So a command that turned a key into an `InetAddressAndPort` would ask the JDK about the host of each key, in the process of nodetool. `InetAddressAndPort.hostAddress`, at line 147 of the same file, builds the text of an address with its port with `HostAndPort.fromParts` and `toString`, at line 151, for every command that follows `-pp`. The line builds with Guava 32.0.1-jre (`.build/parent-pom-template.xml`, line 309). Apache Cassandra cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703` were not read for this point.
19. **A stock command that reads an MBean which can be absent.** `SetAutoRepairConfig.execute`, `src/java/org/apache/cassandra/tools/nodetool/SetAutoRepairConfig.java:71`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, catches what its first read of the node throws and tests at line 83 whether the root cause is an `InstanceNotFoundException`. Where it is, the command prints one line and returns, and it throws anything else again, at line 90. This file was read on the line only.
20. **The pages of the nodetool commands in Apache Cassandra's documentation.** The script `doc/scripts/gen-nodetool-docs.py` on the line runs `nodetool help` at line 63, inside its function `create_help_file` at lines 60 to 83, and writes a page for each command it finds into the folder `doc/modules/cassandra/pages/managing/tools/nodetool/`, which line 37 names and line 86 of `.gitignore` keeps out of the repository. So those pages are generated when the documentation is built and are no file of the line. This file was read on the line only.

Apache JIRA, read on 2026-12-16. Of each ticket named, the description was read, and the comments that name the scores, JMX or nodetool:

1. CASSANDRA-1491, "Allow queries to the snitch via JMX", fixed in 0.7 beta 2, put `getScores` on JMX. Its comments discuss one MBean or two and settle on JMX as the place.
2. CASSANDRA-7544, "Allow storage port to be configurable per node", fixed in 4.0, added the form of the map with the port and the option `--print-port` of nodetool.
3. CASSANDRA-11738, "Re-think the use of Severity in the DynamicEndpointSnitch calculation", fixed in 3.10. The Javadoc of `DynamicEndpointSnitchMBean.setSeverity`, at lines 37 to 55 of `DynamicEndpointSnitchMBean.java` on the line, names this ticket as the reason the severity is no longer measured from background work, and says that the severity is what an operator sets.
4. No ticket asks for a nodetool command or a virtual table of the scores. Five searches of the CASSANDRA project found none: "dynamic snitch" with "nodetool" in the summary, "snitch scores" in the summary, `getScores` in any text, `DynamicEndpointSnitch` with "virtual table", "nodetool" or "expose" in the summary, and "dynamic snitch scores" with "nodetool" in any text. A search of the dev list for `"dynamic snitch" nodetool` over the last ten years found 8 mails in two threads, one on debug logging and one on the date of the 4.0 release, by their subjects. Their bodies were not read.

Other projects: none was read. No comparable system is named for this item, because the score is a value of Apache Cassandra's own dynamic snitch.

What this shows for the problem. Apache Cassandra got the place of the value right: one map, replaced whole, read without a lock. It left the reading to a JMX client. The gap is the last step, a command an operator finds in `nodetool help`. Three things follow for that command. The keys of the map are written for a program, so the command prints the address of each as `nodetool status` prints it (point 12), from the text of the key and with no question to the JDK about the host (point 18). The command can ask the node first whether it has a dynamic snitch, through the check of `nodetool describecluster`, so it does not give the text of point 7 for a dynamic snitch that is off. And a role needs more than the two reads to run it, since every nodetool command connects first (point 15).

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
7. **A run that fails.** REQ-SNTCH-014, REQ-SNTCH-023 and the paragraph on the exit status in section 1: what a call throws goes to nodetool's own handling, which prints the error and ends with a status that is not 0, and no part of the rows is printed. That is what [PRINCIPLE-030](../../process/principles.md#principle-030) asks of a listing. Every command of Apache Cassandra fails the same way. The maintainers confirm this for the command by merging this record.
8. **The closest comparable system.** There is none: the score is a value of Apache Cassandra's own dynamic snitch, and no other system has it.

Details of form that this item settled because Apache Cassandra's convention or an existing file of the line leaves little choice ([PRINCIPLE-057](../../process/principles.md#principle-057)). The maintainers' merge confirms them:

1. The header `Endpoint` and `Score`. `Endpoint` is the header that `nodetool failuredetector` gives the same kind of column (point 9 of section 4).
2. The address is printed alone, such as `10.0.0.2`, as `nodetool status` prints it, and not in the form `/10.0.0.2` of `nodetool failuredetector` (point 12 of section 4). The port is printed only with `-pp`, and then as `10.0.0.2:7000`, with an address of IPv6 in square brackets, which is the form `InetAddressAndPort.getHostAddress` gives every command that follows `-pp`. The address is the text the node wrote into the key, so an address of IPv6 with a scope keeps its scope. Two nodes that share an address and differ in their port show the same text without `-pp`, as in every command that follows that option.
3. The score has eight decimal places, as the value of `nodetool failuredetector` has. Its decimal mark is a point on every host: the command formats with `Locale.ROOT`, where `nodetool failuredetector` takes the default locale of the JVM that runs nodetool. A script that reads the column then meets one form of a number on every host.
4. The table is laid out by `TableBuilder`: each column as wide as its widest value, one space between the columns.
5. Rows whose scores are equal are in the order of their keys as text, so `127.0.0.10` stands before `127.0.0.2`.
6. The wording of the off line, `The dynamic snitch is not enabled on this node`, after `Auto-repair is not enabled`. It names no setting, because the dynamic snitch of a running node can differ from what `cassandra.yaml` says (point 14 of section 4). The reference page says what decides it.
7. The wording of the no scores line, `The dynamic snitch on this node does not hold any scores`, after `This node does not have any pending hints`.
8. The description of the command in `nodetool help`: `Print the score that the dynamic snitch of the node holds for each node it has read from`.
9. The class name `DynamicSnitchScores` and the package `org.chronitondb.nodetool`. No operator sees them.
10. The file name of the reference page, `docs/reference/nodetool/dynamicsnitchscores.md`, in a new folder beside `docs/reference/virtual-tables/`, and the title of the delta entry, `nodetool command dynamicsnitchscores`.
11. The entry in `NEWS-chronitondb.txt` stands under new features, as the entries of the two JVM tables do.
12. The command prints the off line too where the MBean of the dynamic snitch is gone at its second read (REQ-SNTCH-020). That follows DEC-SNTCH-0003 for a dynamic snitch that an operator turns off during a run. Where an operator replaces the dynamic snitch by another dynamic snitch at that moment, the off line is printed once although the node has a dynamic snitch again right after, and the reference page says so.
13. A key that cannot be split ends the run with `nodetool: `, a message that names the key, and exit status 1.

## 6. Quality requirements

| ISO/IEC 25010 characteristic | Line | Requirements, or the reason it does not apply |
|---|---|---|
| Performance efficiency | On a request path, or a background path that competes with requests, the fastest correct design known, argued by its mechanism and proved by comparing benchmarks | Does not apply, because the change touches no such path. Section 7 says why a run of the command is none. |
| Performance efficiency | Memory of a feature that adds work to a shared path bounded on every node role that does the work | Does not apply, because the feature adds no work to a shared path and no code to a node. |
| Reliability | A feature that adds work to a shared path cannot starve the rest of the node: threads and work per operation bounded, load shed, run time limited and a way for an operator to turn it off, each bound settable by an operator and visible in a metric, on every node role that does the work | Does not apply, because the feature adds no work to a shared path: the Isolation levers of section 7. |
| Reliability | Automatic behaviour that changes results, cost or plan opt in, a fallback allowed by an option on the schema object and turned off by a node control that always wins, each use counted and logged without flooding | Does not apply, because the feature does nothing by itself and has no fallback. |
| Reliability | A TLA+ model where the maintainers asked for one, or one line on why the design needs none | The design needs none: see the line under this table. |
| Compatibility | An application behaves as it did on Apache Cassandra, a change to what it sees from a stock feature is behind a switch that is off by default, and a user can move back to Apache Cassandra by the release's steps, with everything the feature writes to shared state removable by a named step | Section 3 says why what an application sees is unchanged. The feature writes nothing to shared state, so moving back needs no step of it: section 9. |
| Compatibility | What operators see stays as stock where that is reasonable, and each difference is recorded in the delta register and the release notes | REQ-SNTCH-013, REQ-SNTCH-015 and REQ-SNTCH-021. The two edited files have their delta entry (REQ-SNTCH-019), and `NEWS-chronitondb.txt` names the command (REQ-SNTCH-018). |
| Compatibility | Stock behaviour unchanged with the feature off | Does not apply as written, because the feature has no switch. A feature with no switch counts as off when nothing uses it ([PRINCIPLE-020](../../process/principles.md#principle-020)): REQ-SNTCH-013, REQ-SNTCH-015 and REQ-SNTCH-021, and the suites of section 14 run unchanged. |
| Compatibility | Mixed-version cluster, upgrade and rollback (see the Compatibility section) | Section 9, and the upgrade test of section 14. |
| Functional suitability | A feature adds no dependence on topology: statement validity and the rows returned for the same data at a consistency level that can be met are the same at any replication factor, data centre count and replica count, and where Apache Cassandra depends on topology the feature matches it | The feature adds no statement and returns no rows of a table. The command prints what one node holds in memory, and no replica takes part in its answer. Which nodes a snitch holds a score for follows from the reads the node coordinated, which is Apache Cassandra's own and unchanged. |
| Flexibility | Data dependent settings on the schema object that owns the data, any configured default resolved and stored when the object is created, and a lever over several objects in one of the global, include and exclude modes | Does not apply, because the feature has no setting. |
| Interaction capability | A runtime command changes the in-memory value only, the node's configuration at startup holds the starting value | Does not apply, because the command changes no value: REQ-SNTCH-013. |
| Interaction capability | A refusal on a coordinator names what the user or operator can change to lift it, where there is such a thing | The feature adds no refusal. The off line is an answer and no refusal (REQ-SNTCH-010). It names no setting, because two things decide whether a node has a dynamic snitch: the setting `dynamic_snitch` at its start, and after that the JMX operation of point 14 of section 4. The reference page names both. |
| Maintainability | Observability: metrics, traces and diagnostics as a gate item | Section 8. The change adds no runtime behaviour to a node. |
| Security | Threat model answered (see the Threat model section) | Section 10, REQ-SNTCH-013 and REQ-SNTCH-022. |
| Safety | Any risk of data loss or corruption named, with its mitigation | The command reads no data file and writes nothing, on the node or elsewhere, apart from the line that every nodetool command adds to the history file of the operator who runs it. REQ-SNTCH-013 keeps it from calling an operation of the node. |

A TLA+ model is not needed ([PRINCIPLE-068](../../process/principles.md#principle-068)): the design has no ordering, no concurrency and no shared state of its own. A run makes two reads of one node and prints what the second returned, with no file and no message of its own.

## 7. Performance

### Hot path statement

The change touches no request path of [PRINCIPLE-050](../../process/principles.md#principle-050), and no background path that competes with requests.

1. **The command.** Its code runs in the process of nodetool, only when an operator runs the command.
2. **The node.** The change adds no code to a node. A run makes the node answer two reads of a JMX attribute, on a thread of the node's JMX server: `EndpointSnitchInfo.getSnitchName`, `src/java/org/apache/cassandra/locator/EndpointSnitchInfo.java:52`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, which returns a class name, and `DynamicEndpointSnitch.getScoresWithPort`, which copies the map of the scores into a new map, one entry for each node the snitch holds a score for. The snitch replaces its map whole and never changes one in place (point 1 of section 4), so the copy takes no lock and holds up no read.

The cost of a run grows with the number of nodes the snitch holds a score for, which are the nodes the node has read from since the last reset of its samples, and neither with the data a node holds nor with the traffic it serves.

### Expected cost

| Path | Metric | Apache Cassandra today | Expected with the change | Why (mechanism) |
|---|---|---|---|---|
| One run of the command, on the node | Reads of a JMX attribute | No such command. A JMX client that reads the scores makes one read | Two reads: one text, and one map with an entry for each node the snitch holds a score for | Step 1 reads `SnitchName` and step 2 reads `ScoresWithPort`, each once |
| One run of the command, in nodetool | Entries split, sorted and printed | No such command | One for each entry of the map | Each key is split once, as text, and the entries are sorted once and printed once |
| Every other command of nodetool | Work added | None | One more class in the list that the parser of nodetool is built from. In `nodetool describecluster`, one call of a static method where a comparison stood | `NodeTool.execute` builds its parser from the list at each start of nodetool, and `DescribeCluster.execute` makes its comparison through the new method |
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

Two stock paths run code of the change, both in the process of nodetool: the start of nodetool, whose list of commands holds one more class, and `nodetool describecluster`, whose comparison becomes a call of a method ([PRINCIPLE-052](../../process/principles.md#principle-052)). No statement and no request of a client runs code of the change. So no run against stock is planned. That every other command still works is guarded by tests and not by a timing: REQ-SNTCH-015, REQ-SNTCH-021 and the suites of section 14.

### What was not measured

The time of one run was not measured, and nor was the time one more class adds to a start of nodetool. No follow-up issue is planned for either.

## 8. Observability

The change adds no runtime behaviour to a node, so it adds no metric, no trace line, no log line, no setting and no MBean ([PRINCIPLE-033](../../process/principles.md#principle-033)). It has no outcome to count, no limit, no fallback and no background task. An operator sees the command work by running it, and sees it fail by the error that nodetool prints and its exit status. The command is itself a surface for operators: it shows state that an operator would otherwise read with a JMX client, and no user data ([PRINCIPLE-039](../../process/principles.md#principle-039)). The scores stay readable over JMX as before, so a collector that reads the attribute today is not affected, and the design rests on no collector.

No log line of the change exists, so none carries user data or a secret ([PRINCIPLE-035](../../process/principles.md#principle-035)), nothing is logged for each run ([PRINCIPLE-036](../../process/principles.md#principle-036)), and no ERROR line for a failing request is added, so there is nothing to assess under the edge of that principle. The stock lines the change's input reaches: one. nodetool appends the command line of every run to the history file of the operator who runs it, `NodeTool.printHistory`, `src/java/org/apache/cassandra/tools/NodeTool.java:298`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, and does so for this command as for every other. The line holds the name of the command and its options, with a password hidden, as that method does at line 305.

## 9. Compatibility

1. **Surfaces touched.** Command line tools and arguments: one new command of nodetool, with no argument and no option of its own. No on-disk format, no message between nodes, no schema table, no gossip state, no setting, no JMX MBean, no metric and no virtual table changes. No version number that Apache Cassandra owns is touched ([PRINCIPLE-006](../../process/principles.md#principle-006)).
2. **What the change writes to shared state.** Nothing. The command reads two attributes and writes nothing to a node.
3. **Stored and sent forms.** None of its own. The change stores no form and sends none, so no version is recorded ([PRINCIPLE-084](../../process/principles.md#principle-084)), no file is read back after a crash ([PRINCIPLE-086](../../process/principles.md#principle-086), [PRINCIPLE-087](../../process/principles.md#principle-087)), and no state is kept when a write is applied ([PRINCIPLE-088](../../process/principles.md#principle-088)).
4. **A value the command reads that another release wrote.** One: the key of an entry of the map, a text that the node writes in a form of Apache Cassandra (point 12 of section 4). The command reads a key it cannot split into the text of an address and a port by refusing the whole run: it throws, prints no row and ends with exit status 1 (REQ-SNTCH-014, [PRINCIPLE-085](../../process/principles.md#principle-085)). It never leaves the row of such a key out. A key that splits is printed with the text of its address as the node wrote it. The command does not judge whether that text is an address, because the node is its one source.
5. **Mixed-version cluster.** nodetool is a tool beside each node, so during a rolling upgrade an operator has the command on the hosts whose release has it. nodetool of a release without the command ends with exit status 1 for it, as for every command it does not know (point 16 of section 4). The command reads two attributes that Apache Cassandra has on each of the three heads read (points 3 and 12 of section 4), so what a node answers does not depend on the release of its neighbours. Nothing of the feature passes between nodes.
6. **Upgrade.** No step and no prerequisite. A host has the command from the moment its nodetool is of a release with it.
7. **Rollback and moving back to Apache Cassandra.** No step. The feature leaves no file, no schema row, no grant of its own and no setting behind. A script that runs the command fails with exit status 1 on a host whose nodetool no longer has it, and the reference page says so.
8. **Runbook entries.** None beyond the entry under new features in `NEWS-chronitondb.txt` (REQ-SNTCH-018).
9. **How the feature is removed.** It has no switch and no object that uses it. A release without the command does not have it, and nothing is left to remove.
10. **Schema state.** None ([PRINCIPLE-089](../../process/principles.md#principle-089)).
11. **Names.** The name of the command, the two column names and the two one line answers are kept for the whole line once a release ships them ([PRINCIPLE-082](../../process/principles.md#principle-082)). DEC-SNTCH-0001 fixed the name with that in view.
12. **A setting that differs between nodes.** The change adds none. Whether the dynamic snitch is enabled is an operator control of Apache Cassandra that may differ from node to node, and the command shows for each node what that node has ([PRINCIPLE-024](../../process/principles.md#principle-024)).
13. **A configuration file.** The change reads no key and adds none, so a file that starts a node today starts it on the change ([PRINCIPLE-083](../../process/principles.md#principle-083)).
14. **The other lines.** The issue carries the one line label `chronitondb-sandbox`. No other line is changed. An import from Apache Cassandra that brings a command named `dynamicsnitchscores` would give nodetool two commands of one name, which problem 2 names, an import that edits the list of commands near line 124 of `NodeTool.java` conflicts with the hook, and an import that edits line 51 of `DescribeCluster.java` conflicts with the refactor. The maintainers decide such a conflict before the import merges ([PRINCIPLE-074](../../process/principles.md#principle-074)). Apache Cassandra 6.0 and trunk build nodetool with another library (point 11 of section 4), so a 6.0 line needs a design of its own for this command.

## 10. Threat model and security

The one new entry point is a command of nodetool ([PRINCIPLE-041](../../process/principles.md#principle-041)). It runs in the process of nodetool, as the operating system user who starts it, and reaches the node through the JMX connection that every nodetool command uses. The change adds no syntax, no setting, no file, no network listener, no MBean and no attribute: a node serves over JMX exactly what it served before.

| STRIDE | Answer |
|---|---|
| Spoofing | No new identity and no new way to log in. The command connects with the JMX options of nodetool, `-u`, `-pw` and `-pwf`, as every command does. |
| Tampering | The command reads two attributes and calls no operation, so a run changes nothing on the node (REQ-SNTCH-013). The MBean of the dynamic snitch also has the operation `setSeverity`, which changes how a node is rated, and the command does not call it. |
| Repudiation | nodetool appends the command line of the run to the history file of the operator who runs it, as for every command (section 8). The change adds no audit entry. A node does not audit a read of a JMX attribute, with the change as without it. |
| Information disclosure | The rows hold the addresses of nodes of the cluster, their storage ports with `-pp`, and their scores. All of it is what the attribute `ScoresWithPort` already gives every JMX client that may read it, so the command opens nothing that was closed. It shows no user data, and a role learns nothing about data it cannot read ([PRINCIPLE-045](../../process/principles.md#principle-045)). |
| Denial of service | A run makes two reads of an attribute, the second of a map with one entry for each node the node has read from since the last reset of its samples. An operator who can run the command can run every other command of nodetool, among them ones that cost a node far more. |
| Elevation of privilege | The change adds no permission, no resource and no role. Who may run the command against a node is who may connect with nodetool and read the two attributes over JMX. |

1. **Input it parses, and its bound.** The command takes no argument and no option of its own. The one input it parses is the keys of the map, which come from the node, a peer that is trusted as Apache Cassandra trusts it ([PRINCIPLE-043](../../process/principles.md#principle-043)). The size of the map is bounded by the number of nodes the snitch has read from. A key that cannot be split ends the run with an error (REQ-SNTCH-014). The command asks no name service and no network interface about a key, so a key cannot make nodetool send a request anywhere.
2. **Code loaded by a name a client supplies.** None ([PRINCIPLE-042](../../process/principles.md#principle-042)).
3. **Permissions.** The scheme is the one Apache Cassandra has for JMX, and the change adds nothing to it ([PRINCIPLE-045](../../process/principles.md#principle-045), [PRINCIPLE-090](../../process/principles.md#principle-090), whose edges leave a surface for operators to that scheme). On a node whose JMX access is authorised by roles, a role that is no superuser needs four permissions to run the command (point 15 of section 4). Two are for the connection that every nodetool command opens: `DESCRIBE` on the MBean `java.lang:type=Memory` and `DESCRIBE` on the MBean `java.lang:type=Runtime`. Two are for the reads of the command: `SELECT` on the MBean `org.apache.cassandra.db:type=EndpointSnitchInfo` and `SELECT` on the MBean `org.apache.cassandra.db:type=DynamicEndpointSnitch`. A permission on a resource that holds an MBean, such as all MBeans, counts as one on that MBean. The two `DESCRIBE` permissions rest on a call of the JDK that was not read (point 15), so test 7 of section 14 runs the command on a JMX server with authorisation, as a role that holds the four and as roles that each lack one. Where that test shows another set, this record changes before the page is written. The reference page names the four (REQ-SNTCH-022). On a node with no JMX authorisation, everyone who reaches the JMX port runs the command, as every other. The command has no permission of its own: the node refuses a role that lacks one of the four, with the error Apache Cassandra gives a JMX client.
4. **Audit entries.** None added.
5. **Limits.** The change adds none.
6. **How errors map to what the operator sees.** The dynamic snitch is not enabled, or its MBean is gone at the second read: the off line, exit status 0. No score: the no scores line, exit status 0. A key that cannot be split: `nodetool: `, a message that names the key, and exit status 1 (section 1). A node that cannot be reached, a login that is refused, a read that is not permitted and a node that has not registered the MBean `org.apache.cassandra.db:type=EndpointSnitchInfo` yet: what nodetool prints for every command in that case, which the change does not touch.

## 11. Dependencies

No new dependency.

## 12. Compliance impact

The command prints the addresses of nodes and their scores and no user data, so the change makes no copy of user data and nothing has a lifetime to state ([PRINCIPLE-047](../../process/principles.md#principle-047)). It adds no log line, no metric label and no audit event, calls no hash, cipher or random API, stores nothing, and adds no dependency. Access control is that of JMX (section 10). Data residency, backups, snapshots, erasure, masking and retention have nothing of the change to cover, since it writes no file on a node. For operators: the feature has no setting. The command shows what the dynamic snitch of one node holds, the setting `dynamic_snitch` of `cassandra.yaml` decides at the start of a node whether it has a dynamic snitch, and on a node with JMX authorisation a role runs the command with the four permissions that section 10 names.

## 13. Documentation

The change adds or edits these pages, in the pull request of the code ([PRINCIPLE-077](../../process/principles.md#principle-077)):

1. `docs/reference/nodetool/dynamicsnitchscores.md`, new, from the skeleton [page-dynamicsnitchscores.md](page-dynamicsnitchscores.md). It names the command `nodetool dynamicsnitchscores` and the columns `Endpoint` and `Score` with their meanings (REQ-SNTCH-016). It says what a score is and that a lower score is a faster node. It says which nodes have a row: those the snitch has read from since its scores were last reset, the node itself among them, and that a node with no row has no score. It says how the rows are ordered and what `-pp` changes. It gives the off line and the no scores line by their exact texts, and says that each ends with exit status 0 (REQ-SNTCH-017). It names the four permissions a role needs where JMX access is authorised by roles (REQ-SNTCH-022). It says that two nodes which share an address show the same text without `-pp`. It says that the scores are also the JMX attribute `ScoresWithPort`, which stays as it is.
2. `NEWS-chronitondb.txt`, edited: one entry under new features that names the command and the reference page (REQ-SNTCH-018).
3. `docs/delta/dynamic-snitch-scores-command.md`, new, and its row in the index of `docs/delta/README.md` (REQ-SNTCH-019). It states both edits: the hook in `NodeTool.java`, which is the import and the one line added to the list of commands, and the refactor in `DescribeCluster.java`, which is the method `isDynamicSnitch` and the call of it.

Apache Cassandra generates a page for each nodetool command from the output of `nodetool help` when its documentation is built (point 20 of section 4). A documentation build from the line therefore gains a page for `dynamicsnitchscores` and one more entry in its list of commands, both written from the help text of the command. Those pages are generated and are no file of the line, so the change edits none, and the edge of [PRINCIPLE-002](../../process/principles.md#principle-002) covers them as it covers the list of `nodetool help`.

Failure behaviour. The reference page states each case in its section Answers and errors: the dynamic snitch is not enabled or is taken away during the run, the snitch holds no score, the node cannot be reached or refuses the login or the read, which nodetool reports as for every command, and a nodetool of a release without the command, which ends with exit status 1. A node that is restarted has a new dynamic snitch with no score, and the page says so. A limit, a timeout of its own, a full disk and a missing replica do not apply, because the command has no limit, sets no timeout, writes no file and asks no replica.

Known limitations. The command shows one node, the one nodetool is connected to, and each node rates the others by its own reads, so two nodes can show different scores for the same node. A node the snitch has not read from since its scores were last reset has no row, so on a node that coordinates few reads the output is short or the no scores line. The scores are those of the moment of the run: the snitch works them out again every `dynamic_snitch_update_interval`. The command shows the score and not the latencies behind it. Where an operator replaces the dynamic snitch of a running node by another dynamic snitch while a run is between its two reads, the run can print the off line although the node has a dynamic snitch again a moment later, because the node takes the MBean of the old snitch away before it registers the one of the new (point 14 of section 4). The next run shows the scores of the new snitch, or the no scores line. Two nodes that share an address and differ in their port show the same text in the column `Endpoint` without `-pp`, so an operator of such a cluster runs the command with `-pp`.

## 14. Testing

The levels follow [testing.md](../../process/testing.md#test-depth). The change is one an operator can observe, so it is proven through running nodes and, beside that, by unit tests. Every unit test class runs on the options of `test-latest`, and every in-JVM distributed test on the latest configuration, on the Java version of the line.

Nothing of the feature runs across nodes: the command prints what one node holds in memory and no replica takes part in its answer. So a run at replication factor 1 and 3 on the same data and a run across two data centres do not apply, because the command returns no replicated data ([PRINCIPLE-061](../../process/principles.md#principle-061)). The Python test below reads a table at replication factor 3 only to give the snitch of a node samples of its peers.

This item adds no scenario, under waiver 1 of [Waivers](#waivers). Every requirement has one row in `ac-coverage.md` that names its JUnit test.

The rows of the surface matrix of [testing.md](../../process/testing.md#test-depth) that apply: settings, startup and nodetool (tests 1, 4 and 6 below: the setting `dynamic_snitch` in the file at startup, on and off, and the dynamic snitch turned off and on again on a running node through JMX, with no setting of the change's own to refuse a bad value for), security (test 7: the permissions of JMX that a run meets, granted and missing), and tools and real node processes (test 6, a Python distributed test, which that page asks for where the output of nodetool is concerned). CQL and the native protocol, schema and the lists of virtual tables, data on disk and messages between nodes do not apply, because the change adds no statement, no schema object, no file and no message. Concurrency does not apply, because a run shares no state with another run.

No assertion, expected value or error text of a merged test of the project changes ([PRINCIPLE-065](../../process/principles.md#principle-065)). No pre-existing test file of Apache Cassandra changes: no file under `test/` holds the complete list of the nodetool commands (point 16 of section 4), so no Pinned listing line stands here. Test 7 uses three test fixtures of Apache Cassandra as they are and edits none.

Every test that reads the output of the command compares each line without the spaces at its end, since `TableBuilder` pads the last column too.

What each new test reads and what a breach looks like there:

1. `org.chronitondb.nodetool.DynamicSnitchScoresTest`, a unit test on a node of `CQLTester` with the JMX server of the test started. It runs the script `bin/nodetool` as a process against that server, so the command reads the real MBeans of a node over JMX (point 17 of section 4). Before each test method it builds a new dynamic snitch for the node through `StorageService.updateSnitch` (point 14 of section 4), with a reset interval of one hour, which no test run reaches, and it sends no read through the node. So the map holds the addresses that the test gave the snitch and no other. It gives the snitch its samples through code the line has, `DynamicEndpointSnitch.receiveTiming` and `DynamicEndpointSnitch.updateScores`, after `StorageService.unsafeInitialize`, as `DynamicEndpointSnitchTest.testSnitch`, `test/unit/org/apache/cassandra/locator/DynamicEndpointSnitchTest.java:65`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, does. The samples do not change during a test method, so each update of the scores gives the same map. After the class it calls `StorageService.updateSnitch` once more, with the snitch class, the dynamic flag, the update interval, the reset interval and the badness threshold that the node had before the class ran. `testHelpListsTheCommand` runs `nodetool help`: a breach is an exit status other than 0 or an output without `dynamicsnitchscores` (REQ-SNTCH-001, problem 2). `testHelpStillListsEveryEarlierCommand` compares the output of `nodetool help` with a list the test holds, the names of the commands that `nodetool help` lists on the line before the change: a breach is a name of that list that the output does not hold (REQ-SNTCH-015, problem 2). `testOneRowForEachEntryOfTheMap` gives the snitch samples of three addresses with latencies of 25, 50 and 100 milliseconds, reads the map from the snitch object and runs the command: a breach is a count of rows that differs from the count of entries, an address of the map with no row or with two, a row whose score is not the text `0.25000000`, `0.50000000` or `1.00000000` that belongs to its address, rows that are not in ascending order of score, an output whose first line is not the header with `Endpoint` and `Score`, or an exit status other than 0 (REQ-SNTCH-002, REQ-SNTCH-005, REQ-SNTCH-006, REQ-SNTCH-008, REQ-SNTCH-011, problem 1). `testRowsWithEqualScoresAreOrderedByKey` gives the addresses `127.0.0.10`, `127.0.0.9` and `127.0.0.2` the same latency: a breach is any order but `127.0.0.10`, `127.0.0.2`, `127.0.0.9`, the order of their keys as text (REQ-SNTCH-007). `testAddressWithoutAndWithThePort` runs the command without and with `-pp`, with the addresses `127.0.0.2` and `0:0:0:0:0:0:0:1` in the map, each with the storage port 7000: a breach without `-pp` is a row whose address is not exactly `127.0.0.2` or `0:0:0:0:0:0:0:1`, and a breach with `-pp` is a row whose address is not exactly `127.0.0.2:7000` or `[0:0:0:0:0:0:0:1]:7000` (REQ-SNTCH-003, REQ-SNTCH-004, problem 1). `testSnitchWithNoScorePrintsTheNoScoresLine`: a breach is an output that is not the no scores line alone, or an exit status other than 0 (REQ-SNTCH-009, REQ-SNTCH-011). `testSnitchOffPrintsTheOffLine` turns the dynamic snitch of the node off through `StorageService.updateSnitch`: a breach is an output that is not the off line alone, an exit status other than 0, or the text `Server is not initialized yet` (REQ-SNTCH-010, REQ-SNTCH-011, problem 3). `testMBeanOfTheSnitchGonePrintsTheOffLine` takes the MBean of the dynamic snitch out of the MBean server of the test's JVM with `MBeanWrapper.unregisterMBean`, while the node keeps its dynamic snitch, runs the command, and puts the MBean back: a breach is an output that is not the off line alone, an exit status other than 0, or the text `Server is not initialized yet` (REQ-SNTCH-020, REQ-SNTCH-011, problem 3). This is the state of a node between the two reads of a run during which the dynamic snitch is taken away. `testAgreesWithDescribeCluster` runs `nodetool describecluster` and the command with the dynamic snitch on and with it off: a breach is a state in which `describecluster` prints `DynamicEndPointSnitch: enabled` and the command prints the off line, or `disabled` and anything but the off line (REQ-SNTCH-012, problem 3). `testDescribeClusterPrintsItsSnitchLinesAsBefore` runs `nodetool describecluster` in the same two states: a breach with the dynamic snitch on is an output without the line `Snitch: org.apache.cassandra.locator.SimpleSnitch` or without the line `DynamicEndPointSnitch: enabled`, and a breach with it off is an output without the same first line or without `DynamicEndPointSnitch: disabled`, each as the line prints it before the change (REQ-SNTCH-021, problem 3). `testNodeIsUnchangedByARun` reads the map, the severity, the update interval, the reset interval and the badness threshold from the snitch object before and after a run: a breach is a value that differs (REQ-SNTCH-013, problem 5).
2. `org.chronitondb.nodetool.DynamicSnitchScoresOutputTest`, a unit test that runs the command class on a stand in for the probe, as `AutoRepairStatusTest` of Apache Cassandra does (point 17 of section 4), in addition to test 1 on the real MBeans. The stand in returns what the real snitch of a test node cannot be made to hold. `testKeyThatCannotBeSplitThrowsBeforeARowIsPrinted` returns a map of three entries: a good key with the lowest score, the key `/not an address:x`, and the key `/10.0.0.4`, which holds no port. It runs the command once with each bad key beside the good one: a breach is a run that does not throw an `IllegalArgumentException`, or an output that holds any text (REQ-SNTCH-014, problem 4). This is an injected failure, since a node writes every key in the form of point 12 of section 4. `testKeyWithAHostNameAKeyWithNoMarkAndAKeyWithAScope` returns the keys `node2.example/10.0.0.2:7000`, `10.0.0.3:7000` and `/[fe80:0:0:0:0:0:0:1%eth9]:7000`: a breach without `-pp` is a row that shows anything but `10.0.0.2`, `10.0.0.3` and `fe80:0:0:0:0:0:0:1%eth9`, and a breach with `-pp` is a row that shows anything but `10.0.0.2:7000`, `10.0.0.3:7000` and `[fe80:0:0:0:0:0:0:1%eth9]:7000` (REQ-SNTCH-003, REQ-SNTCH-004, problem 4). The host of the test has no network interface named `eth9`, so a command that asked the host about the scope would fail here. `testScoresOutsideZeroToOne` returns the scores -0.5, 0.25, 1.75 and a value that is no number: a breach is any order but that one, or a row that does not show its score as REQ-SNTCH-005 says (REQ-SNTCH-005, REQ-SNTCH-006). `testScoreHasAPointInEveryLocale` sets the default locale of the JVM of the test to German with `Locale.setDefault`, returns the scores 0.25 and 1234.5, runs the command class and puts the locale back: a breach is a score that is not the text `0.25000000` or `1234.50000000` (REQ-SNTCH-005, problem 1). `testCommandReadsTwoAttributesAndCallsNothingElse` records every call on the stand in and on the two MBean stand ins it returns: a breach is a call other than `getSnitchName` and `getScoresWithPort`, the two proxy getters and `output`, or one of the two reads made more than once (REQ-SNTCH-013, problem 5). `testSnitchOffReadsNoScore` returns another class name as the snitch: a breach is a call of `getDynamicEndpointSnitchInfoProxy` (REQ-SNTCH-010, problem 3). `testReadThatFailsForAMissingMBeanPrintsTheOffLine` makes the read of the scores throw an `UndeclaredThrowableException` whose cause is an `InstanceNotFoundException`, a failure with the root cause of step 2 of section 1: a breach is a run that throws, or an output that is not the off line alone (REQ-SNTCH-020, problem 3). `testReadThatFailsForAnotherReasonThrowsItUnchanged` makes the same read throw an `IllegalStateException`: a breach is a run that does not throw that same object, or an output that holds any text (REQ-SNTCH-023, problem 3).
3. `org.chronitondb.nodetool.DynamicSnitchScoresPageTest`, a unit test that reads the reference page, `NEWS-chronitondb.txt` and the delta entry as text from the project root, and the output of the command from a node as test 1 does. `testPageNamesTheCommandAndEachColumnWithItsMeaning`: a breach is a page without `nodetool dynamicsnitchscores`, a column of the header the command prints that the page's table of columns does not name, a column of that table that the header does not have, or a column whose meaning on the page is empty (REQ-SNTCH-016, problem 7). `testPageGivesBothOneLineAnswers`: a breach is a page that does not hold the off line or the no scores line as the command prints it on the node (REQ-SNTCH-017, problem 7). `testPageNamesTheFourPermissions`: a breach is a page that does not hold one of the four pairs of a permission and an MBean that test 7 grants, which the test reads from a constant of that class (REQ-SNTCH-022, problem 7). `testNewsNamesTheCommand`: a breach is a `NEWS-chronitondb.txt` whose section of new features does not hold `nodetool dynamicsnitchscores` (REQ-SNTCH-018). `testDeltaEntryStatesEachEdit`: a breach is a delta entry without `NodeTool.java`, `DynamicSnitchScores`, the words `list of commands`, `DescribeCluster.java` or `isDynamicSnitch` (REQ-SNTCH-019).
4. `org.chronitondb.nodetool.test.DynamicSnitchScoresNodesTest`, an in-JVM distributed test on two nodes, with nodetool run through each instance. Node 1 starts with the configuration that the in-JVM distributed tests give a node, in which the dynamic snitch is on. Node 2 starts with `dynamic_snitch: false`. `testEachNodeHasTheCommand` runs `help` and the command on each node: a breach is a node whose `help` does not list the command, or an exit status other than 0 (REQ-SNTCH-001, REQ-SNTCH-011). `testNodeWithTheSnitchOffInItsFilePrintsTheOffLine`: a breach is a node 2 that prints anything but the off line, or a `describecluster` on node 2 that does not print `DynamicEndPointSnitch: disabled` (REQ-SNTCH-010, REQ-SNTCH-012, REQ-SNTCH-021, problem 3). `testNodeWithTheSnitchOnDoesNotPrintTheOffLine`: a breach is a node 1 that prints the off line, or a `describecluster` on node 1 that does not print `DynamicEndPointSnitch: enabled` (REQ-SNTCH-012, REQ-SNTCH-021). Through an instance, nodetool is given a new dynamic snitch at each run and not the one of the node (point 10 of section 4), so on node 1 the command prints the no scores line whatever the node has read, and this test asserts no score. Tests 1 and 6 read the scores of a node. No test of the line runs `describecluster` through an instance today, so the first run of this class also shows whether that command runs there. Where it does not, the two assertions on `describecluster` move to test 6, on real processes, with a change to this record.
5. `org.chronitondb.nodetool.upgrade.DynamicSnitchScoresUpgradeTest`, an in-JVM upgrade test on two nodes, from Apache Cassandra 5.0.9, the release that `tools/chronitondb/upgrade-source.txt` pins, to the change and back, each node moved as `JvmViewsUpgradeTest` of the line moves its nodes. `testCommandOnEachNodeThroughUpgradeAndRollback`: a breach is a node of 5.0.9 on which the command ends with another exit status than 1, a node of the change on which it ends with another status than 0, a mixed cluster that fails a read or a write of a user table, or a row of a user table that is not read back after the rollback (REQ-SNTCH-001, problem 6).
6. `test/distributed/org/chronitondb/nodetool/python/dynamic_snitch_scores_test.py`, a Python distributed test on real node processes on one host, which [testing.md](../../process/testing.md#test-depth) asks for where the output of nodetool and real processes are concerned. It is no class, so it stands in no list below, and the Planned file list names it. It runs with the line's other Python distributed tests, on Apache Cassandra's cassandra-dtest and ccm, in the developer's and the tester's test runs. Each test builds a cluster of its own. `test_a_node_shows_a_score_for_each_node_it_read_from` starts three nodes and writes rows to a table at replication factor 3. It then reads the rows through node 1 at the consistency level `ALL` and runs the command on node 1, and does both again until the output holds a row for each of the three addresses, for 60 seconds at most. Each pass reads again, so a reset of the samples between two passes does not end the wait. A breach is a wait that ends without the three rows, a row whose score is not a number with a point and eight decimal places, rows that are not in ascending order of score, or an exit status other than 0 (the acceptance criterion, REQ-SNTCH-002, REQ-SNTCH-005, REQ-SNTCH-006, REQ-SNTCH-011, problem 1). `test_print_port_adds_the_storage_port` runs the command on that node with `-pp`: a breach is a row whose address does not end with a colon and the storage port of its node (REQ-SNTCH-004). `test_a_node_started_with_the_snitch_off_prints_the_off_line` starts a node with `dynamic_snitch: false` in its file: a breach is an output that is not the off line alone, or an exit status other than 0 (REQ-SNTCH-010, REQ-SNTCH-011, problem 3).
7. `org.chronitondb.nodetool.DynamicSnitchScoresJmxGrantsTest`, a unit test on a node of `CQLTester` whose JMX server asks for a login and authorises each call by the permissions of a role. It sets that server up as `JMXAuthTest` of Apache Cassandra does, `JMXAuthTest.setupJMXServer`, `test/unit/org/apache/cassandra/auth/jmx/JMXAuthTest.java:90`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, on a free port, with three fixtures of Apache Cassandra that it uses as they are: the login configuration `test/resources/auth/cassandra-test-jaas.conf`, the class `JMXAuthTest.NoSuperUserAuthorizationProxy`, at line 274 of that file, and `StubAuthorizer`. It connects a real `NodeProbe` to that server, so the run makes the calls of `NodeProbe.connect`, and runs the command class on it. The class holds the four pairs of a permission and an MBean of section 10 as a constant. `testRoleWithTheFourPermissionsRunsTheCommand` grants the role the four and gives the snitch one sample: a breach is a run that throws, or an output without the row of that sample (REQ-SNTCH-022, problem 7). `testRoleThatLacksOneOfTheFourIsRefused` connects and runs the command four times, each time with one of the four left out: a breach is a time at which neither the connection nor the run ends in a `SecurityException`, or an output that holds a row (REQ-SNTCH-022, problem 7).

The edge cases of the requirements, each with its test: no entry (tests 1 and 4), one entry and many (tests 1, 6 and 7), equal scores (test 1), a score below 0, above 1 and no number (test 2), an address of IPv6, an address of IPv6 with a scope, a key with a host name and a key with no mark (tests 1 and 2), a key that cannot be split and a key with no port (test 2), a locale with another decimal mark (test 2), the dynamic snitch off by the file and off by JMX on a running node (tests 1, 4 and 6), the MBean of the dynamic snitch gone after the first read and a read that fails for another reason (tests 1 and 2), and a role with and without the permissions (test 7). A node that is down cannot be reached by nodetool, as for every command, and has no test of its own. A restart has no test of its own either: the command keeps nothing from one run to the next, and a node builds its dynamic snitch anew at each start (point 7 of section 4). The size of the map is bounded by the number of nodes the node has read from, and a large input cannot come from an operator, because the command takes no argument. Concurrent runs share nothing.

The callers of what the change edits, and the tests that show them unaffected. The list of commands in `NodeTool.execute` is read at each start of nodetool, so every test that runs a nodetool command runs the edited method. `NodeToolTest.testCommands` of Apache Cassandra runs `help`, a command and a name that is no command, and the unit tests of Apache Cassandra's commands under `test/unit/org/apache/cassandra/tools/nodetool/` run their commands through the same list. Test 1 compares the list of `nodetool help` with the one of the line before the change. The edited condition of `DescribeCluster.execute` has one caller, `nodetool describecluster`, and no test of Apache Cassandra on the line runs that command, so tests 1 and 4 run it in both states of the dynamic snitch.

The code review reads what no test shows: that the command class holds no field and no catch but the one of section 1, that it builds no `InetAddress` and calls no method that asks a name service, that the hook in `NodeTool.java` is the import and the one line of section 3 and alters no line of that file, that `DescribeCluster.isDynamicSnitch` holds the comparison that line 51 held and nothing else, that the delta entry says of the two edits what the diff shows, and that the change adds no setting, no system property, no MBean and no log line.

The parity suite does not exist on this line yet. Until it exists, the stock suites named below pass unchanged, as exit criterion 4 of [testing.md](../../process/testing.md#exit-criteria) says.

### Tests for this change

org.chronitondb.nodetool.DynamicSnitchScoresTest
org.chronitondb.nodetool.DynamicSnitchScoresOutputTest
org.chronitondb.nodetool.DynamicSnitchScoresPageTest
org.chronitondb.nodetool.DynamicSnitchScoresJmxGrantsTest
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
org.apache.cassandra.auth.jmx.JMXAuthTest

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
2. A nodetool command that reads an MBean that is not there says `Server is not initialized yet, cannot run nodetool.` whatever the reason (point 7 of section 4). The command does not end that way for a dynamic snitch that is off or was taken away (REQ-SNTCH-010, REQ-SNTCH-020).

## New terms

None.

## Where problems could occur

Worst case first.

1. **The command prints a wrong row.** An operator reads a score beside the wrong address, misses a node the snitch holds a score for, sees a node twice, reads the rows in a wrong order, or sees the scores of another node than the one asked. The operator could then take a healthy node for a slow one, and for example give it a severity, or miss the node that is slow. It would come from the steps of `DynamicSnitchScores.execute` that split keys, sort and print.
2. **nodetool refuses every command.** An operator who runs any nodetool command of a release with the change gets an error and no result, so the node cannot be drained, repaired or looked at with nodetool until the release is replaced. JMX and the node itself are not affected. It would come from the hook in `NodeTool.java`: a command class that the parser of nodetool cannot take, such as one without its annotation, makes `NodeTool.execute` fail when it builds its parser, before it reads which command was asked for. An import from Apache Cassandra that adds a command of the same name would give the parser two commands named `dynamicsnitchscores`. Or a line of the list is lost in the edit, and one command of Apache Cassandra is gone.
3. **The command or `describecluster` is wrong about whether the dynamic snitch is enabled.** The command prints the off line on a node whose dynamic snitch is on, so an operator believes the node does not rate its peers. Or it reads the scores on a node whose dynamic snitch is off and ends in `Server is not initialized yet, cannot run nodetool.`, which sends an operator to look for a fault in the start of the node. Or `nodetool describecluster` prints another snitch line than before. Each would come from the method `DescribeCluster.isDynamicSnitch`, from the call of it in one of the two commands, or from the catch of step 2.
4. **A key the command cannot read.** An import changes the form in which the node writes an address into the map. The command then fails at every run on a node that holds a score, or prints a text that is no address.
5. **A run changes the node.** The command calls an operation of an MBean, such as `setSeverity` or `updateSnitch`, and an operator who only wanted to look has changed how the node rates its peers.
6. **A script fails after a rollback or during an upgrade.** A script that runs the command on every host gets exit status 1 on a host whose nodetool does not have it.
7. **The page misleads.** An operator takes a node with no row for a node that is down or for one with a perfect score, takes the no scores line for a fault, takes the scores of one node for those of the cluster, or grants a role the permissions the page names and finds the role refused.

### Test plan

1. Problem 1: `DynamicSnitchScoresTest.testOneRowForEachEntryOfTheMap` against expected values written out in the test and against the map of the snitch object, `testRowsWithEqualScoresAreOrderedByKey`, `testAddressWithoutAndWithThePort`, `DynamicSnitchScoresOutputTest.testScoresOutsideZeroToOne` and `testScoreHasAPointInEveryLocale`, and the Python test on three real node processes, which reads through one node and finds a row for each node on that node. These tests run in the developer's test run before each commit, in the tester's run, in the tests of the changed areas on the pull request, and in the full test suites before an import merges and before a release candidate is promoted ([testing.md](../../process/testing.md#when-each-test-runs)).
2. Problem 2: `DynamicSnitchScoresTest.testHelpListsTheCommand` and `testHelpStillListsEveryEarlierCommand` run the real nodetool and compare its list with the one of the line before the change, and every test of this plan and every test of Apache Cassandra that runs a nodetool command fails where the parser cannot be built. An import that brings a command of the same name fails those tests in the test run of the import. They run in the same runs as the tests of problem 1.
3. Problem 3: `DynamicSnitchScoresTest.testSnitchOffPrintsTheOffLine`, `testMBeanOfTheSnitchGonePrintsTheOffLine`, `testAgreesWithDescribeCluster` and `testDescribeClusterPrintsItsSnitchLinesAsBefore`, the two tests of `DynamicSnitchScoresOutputTest` on a read that fails, `DynamicSnitchScoresNodesTest` on a node that starts with the dynamic snitch off beside one that starts with it on, and the Python test on a real process started with `dynamic_snitch: false`. An import that changes how `DescribeCluster.execute` decides changes the command with it, since both call the one method.
4. Problem 4: `DynamicSnitchScoresOutputTest.testKeyThatCannotBeSplitThrowsBeforeARowIsPrinted` shows the failure, and `DynamicSnitchScoresTest.testAddressWithoutAndWithThePort` reads the keys that a real snitch writes and compares each printed address with the exact text it expects, so an import that changes the form of a key fails it in the test run of the import.
5. Problem 5: `DynamicSnitchScoresTest.testNodeIsUnchangedByARun` on the real MBeans, `DynamicSnitchScoresOutputTest.testCommandReadsTwoAttributesAndCallsNothingElse` on the stand in, and the code review of the class.
6. Problem 6: `DynamicSnitchScoresUpgradeTest` shows the exit status on a node of Apache Cassandra 5.0.9 and on a node of the change. That a script handles it no test can show: the reference page says what a nodetool without the command does.
7. Problem 7: `DynamicSnitchScoresPageTest` compares the page with the header and the two one line answers of a node, and with the four permissions that `DynamicSnitchScoresJmxGrantsTest` grants, and that class shows that a role with the four runs the command and a role that lacks one does not. That an operator reads the meaning right no test shows: the review of the page reads the sentences on which nodes have a row, on what the no scores line means and on whose scores a run shows.

## Planned file list

```
src/java/org/chronitondb/nodetool/DynamicSnitchScores.java new
src/java/org/apache/cassandra/tools/NodeTool.java stock
src/java/org/apache/cassandra/tools/nodetool/DescribeCluster.java stock
test/unit/org/chronitondb/nodetool/DynamicSnitchScoresTest.java test
test/unit/org/chronitondb/nodetool/DynamicSnitchScoresOutputTest.java test
test/unit/org/chronitondb/nodetool/DynamicSnitchScoresPageTest.java test
test/unit/org/chronitondb/nodetool/DynamicSnitchScoresJmxGrantsTest.java test
test/distributed/org/chronitondb/nodetool/test/DynamicSnitchScoresNodesTest.java test
test/distributed/org/chronitondb/nodetool/upgrade/DynamicSnitchScoresUpgradeTest.java test
test/distributed/org/chronitondb/nodetool/python/dynamic_snitch_scores_test.py test
docs/reference/nodetool/dynamicsnitchscores.md new
docs/delta/dynamic-snitch-scores-command.md new
docs/delta/README.md edit
NEWS-chronitondb.txt edit
```

The two stock files carry the edits of section 3 and nothing else. The coverage file and the page skeleton next to this record are not in the list: they change only with this record.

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

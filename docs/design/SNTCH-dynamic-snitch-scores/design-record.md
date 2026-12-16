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
| References | Issue #221. Line `chronitondb-sandbox`. Apache base commit `76550e931481e965ae3283d8cf4a59c320d74c55` (Apache Cassandra `cassandra-5.0`). No feature spec and no plan: the one-item path. No decision record yet: [section 2](#2-decisions-implemented) lists the three points that wait for one. |
| Areas | tools, observability |
| Risk | Normal: not written yet. It waits for the decisions of [section 2](#2-decisions-implemented). |
| Size | Normal: not written yet. It waits for the decisions of [section 2](#2-decisions-implemented). |
| Reach | One area: not written yet. It waits for the decisions of [section 2](#2-decisions-implemented). |
| Touches | public interface (nodetool), new feature or switch |
| Exceptions | None |

Revision history, one row for each version:

| Version | Date | Change | Decision record |
|---|---|---|---|
| 1 | 2026-12-16 | First version | None |

Full history in git: [commits of this file](https://github.com/chronitonlabs/chronitondb/commits/chronitondb-sandbox/docs/design/SNTCH-dynamic-snitch-scores/design-record.md)

Location: `docs/design/SNTCH-dynamic-snitch-scores/`, the directory of the fork feature with the key `SNTCH`, which this record proposes and the merge of its pull request reserves ([feature keys](../../process/additive.md#feature-keys-and-requirement-ids)), with the coverage file `ac-coverage.md` next to it. Every section is filled, or says "does not apply, because" with the reason.

This version is an unfinished draft. Sections 1 and 4 are written. Every other section waits for the three decisions of [section 2](#2-decisions-implemented) and says so.

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

A rule of the project is cited by its id from [principles.md](../../process/principles.md), as a link to its entry. This document cites nothing that a reader of the repository cannot open.

The Risk, Size and Reach rows are the item's class, as [classification.md](../../process/classification.md) defines it, and match the issue's `risk:normal`, `size:normal` and `reach:one-area` labels. The issue also carries `kind:additive`, so the item is a fork feature that fits one item. It has no feature spec and no plan. Its requirements carry the ids `REQ-SNTCH-nnn`.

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

### Requirements

Not written yet. The requirements follow from the three decisions of [section 2](#2-decisions-implemented).

## 2. Decisions implemented

No decision record exists yet for this item. Three points change what an operator sees, so the maintainers decide them before this record is complete ([PRINCIPLE-057](../../process/principles.md#principle-057)). Each gets its decision record in `decisions/` once it is decided.

1. **The way in.** A new nodetool command, and its name, or no new command and a documentation page for the existing `nodetool sjk mx` ([section 4](#4-prior-art-reviewed), point 4). The names considered for a new command are `dynamicsnitchscores` and `snitchscores`.
2. **Which nodes get a row.** Only the nodes the dynamic snitch holds a score for at that moment, or every node of the ring with a mark where the snitch holds none ([section 4](#4-prior-art-reviewed), points 5 and 6).
3. **A node with the dynamic snitch off.** One line that says so with exit status 0, or a failure with exit status 1 ([section 4](#4-prior-art-reviewed), points 7 and 8).

## 3. Apache Cassandra behaviour preservation

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

### Apache Cassandra hook points

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

## 4. Prior art reviewed

The three sources are kept apart. Our line is ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. Its base is Apache Cassandra cassandra-5.0 at `76550e931481`. Apache Cassandra now is cassandra-5.0 at `8580124b50ac`, cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703`, the heads of those branches on 2026-12-16.

Our line does not change any file of Apache Cassandra that this section cites against its base: `git diff 76550e931481 df179a4e1f3b` is empty for `DynamicEndpointSnitch.java`, `DynamicEndpointSnitchMBean.java`, `NodeProbe.java`, `NodeTool.java` and every file of the folder `src/java/org/apache/cassandra/tools/nodetool`. So where a point gives one citation for the line, the base has the same code at the same lines. `DynamicEndpointSnitch.java`, `DynamicEndpointSnitchMBean.java`, `NodeTool.java`, `AutoRepairStatus.java`, `DescribeCluster.java` and `Sjk.java` were also compared with Apache Cassandra cassandra-5.0 at `8580124b50ac` and are the same there, byte for byte. Each point says what was read of Apache Cassandra 6.0 and trunk. A file a point does not name for a source was not read in that source.

1. **How a score is made.** `DynamicEndpointSnitch.updateScores`, `src/java/org/apache/cassandra/locator/DynamicEndpointSnitch.java:282`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, runs every `dynamic_snitch_update_interval`, 100 milliseconds by default. For each node it holds latency samples of, it divides the median of the samples by the largest median of all nodes, at line 315, and adds the severity that node gossips, at line 319, unless the node was started with the system property that ignores severities. It then replaces the whole map of scores, at line 323. So a score lies between 0 and 1 unless a severity is set, and a lower score is a faster node. Apache Cassandra cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703` have the same method at line 267 of the same file, with the same two steps.
2. **Where the samples come from.** A node records a sample for the peer that answered a read: `ResponseVerbHandler.doVerb`, `src/java/org/apache/cassandra/net/ResponseVerbHandler.java:36`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, at line 57, for the callbacks of reads only, since `ReadCallback.trackLatencyForSnitch`, `src/java/org/apache/cassandra/service/reads/ReadCallback.java:236`, is the one that returns true. A read that got no answer in time records its timeout as the sample: `RequestCallbacks.onExpired`, `src/java/org/apache/cassandra/net/RequestCallbacks.java:149`, at line 151. A read the node serves itself records a sample for the node's own address: `StorageProxy.LocalReadRunnable.runMayThrow`, `src/java/org/apache/cassandra/service/StorageProxy.java:2197`, at line 2241. So the map can hold a score for the node itself. These three files were read on the line only.
3. **The scores are on JMX and nowhere else.** `DynamicEndpointSnitchMBean.getScoresWithPort`, `src/java/org/apache/cassandra/locator/DynamicEndpointSnitchMBean.java:27`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, returns the map with each address as text with its port. `DynamicEndpointSnitchMBean.getScores`, at line 30, returns it by address alone and is deprecated since 4.0. The MBean has the name `org.apache.cassandra.db:type=DynamicEndpointSnitch`, set at `DynamicEndpointSnitch.java:87`. Apache Cassandra cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703` have `getScoresWithPort` at the same line of the MBean. No nodetool command reads the map. `NodeProbe.getDynamicEndpointSnitchInfoProxy`, `src/java/org/apache/cassandra/tools/NodeProbe.java:1186`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, gives nodetool the MBean, and its one caller is `DescribeCluster.execute`, `src/java/org/apache/cassandra/tools/nodetool/DescribeCluster.java:43`, which asks at line 53 for the name of the snitch underneath. The folder `src/java/org/apache/cassandra/tools/nodetool` of Apache Cassandra cassandra-5.0 at `8580124b50ac` lists the same 151 names as the line. In cassandra-6.0 at `0ef2b5294a12` it lists 169 names and in trunk at `3445acb75703` 170, and none of them holds "snitch", "score", "proximity" or "latency". The folder `src/java/org/apache/cassandra/db/virtual` holds no table of the scores at any of the three heads. Apache Cassandra 6.0 and trunk keep the method that gives nodetool the MBean: `NodeProbe.getDynamicEndpointSnitchInfoProxy`, `src/java/org/apache/cassandra/tools/NodeProbe.java:1266`, Apache Cassandra cassandra-6.0 at `0ef2b5294a12`, and line 1287 of the same file in trunk at `3445acb75703`.
4. **nodetool already wraps a general JMX command.** `Sjk`, `src/java/org/apache/cassandra/tools/nodetool/Sjk.java:68`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, is the command `nodetool sjk`. It runs the commands of the library sjk-core, which the line ships at version 0.14 (`.build/parent-pom-template.xml`, line 1116). The jar of that version holds the command class `org/gridkit/jvmtool/cmd/MxCmd`, with the options `--bean`, `--field` and `--get`. So `nodetool sjk mx --bean org.apache.cassandra.db:type=DynamicEndpointSnitch --get --field ScoresWithPort` asks a node for the map. What that command prints for the map is not verified: it was not run. It is a way to read any attribute by the names of its MBean and attribute. It has no help text on the scores, it does not follow the option `-pp` of nodetool, and on a node with the dynamic snitch off it meets an MBean that does not exist.
5. **A node with no samples has no score.** `DynamicEndpointSnitch.updateScores` builds the new map from the nodes that have samples and from no other, at lines 297 to 322 of `DynamicEndpointSnitch.java` on the line. `DynamicEndpointSnitch.reset`, at line 326, removes every sample, and the constructor schedules it every `dynamic_snitch_reset_interval`, at line 111. The default is 10 minutes: `Config.dynamic_snitch_reset_interval`, `src/java/org/apache/cassandra/config/Config.java:428`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. So after each reset the map is empty until the node reads again, and a peer the node has not read from since the last reset is not in the map. `Config.java` was read on the line only.
6. **How the snitch ranks a node with no score.** `DynamicEndpointSnitch.compareEndpoints`, `src/java/org/apache/cassandra/locator/DynamicEndpointSnitch.java:237`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, takes for a replica with no score the value of `DynamicEndpointSnitch.defaultStore`, at line 231 of the same file: the severity the replica gossips, which is 0.0 unless an operator set one. The map itself never holds that value.
7. **With the dynamic snitch off there is no MBean.** `DatabaseDescriptor.createEndpointSnitch`, `src/java/org/apache/cassandra/config/DatabaseDescriptor.java:1685`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, wraps the configured snitch in a `DynamicEndpointSnitch` at line 1690 only where the setting `dynamic_snitch` is true, which is the default (`Config.dynamic_snitch`, `src/java/org/apache/cassandra/config/Config.java:424`). The constructor of the dynamic snitch registers the MBean, at line 112 of `DynamicEndpointSnitch.java`. Apache Cassandra 6.0 and trunk decide the same way: `DatabaseDescriptor.java:1832`, Apache Cassandra cassandra-6.0 at `0ef2b5294a12`, and `DatabaseDescriptor.java:1845`, Apache Cassandra trunk at `3445acb75703`. A nodetool command that reads an MBean that does not exist ends in the text `Server is not initialized yet, cannot run nodetool.`, which `NodeTool.err`, `src/java/org/apache/cassandra/tools/NodeTool.java:324`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, gives at line 328 for every `InstanceNotFoundException`. That text would be wrong for a node whose dynamic snitch is off. `DescribeCluster.execute` avoids it: it asks the node for the class of its snitch first, at lines 49 to 51 of `DescribeCluster.java`, and reads the MBean only where that class is the dynamic snitch.
8. **How stock commands answer for a feature that is off.** `AutoRepairStatus.execute`, `src/java/org/apache/cassandra/tools/nodetool/AutoRepairStatus.java:45`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, prints `Auto-repair is not enabled` at line 52 and returns, so the exit status is 0. Apache Cassandra cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703` have the same line 52. A command that throws an `IllegalArgumentException` or an `IllegalStateException` ends with `nodetool: <message>` and exit status 1: `NodeTool.execute`, `src/java/org/apache/cassandra/tools/NodeTool.java:96`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, at lines 277 to 288.
9. **The output of the stock commands beside it.** `FailureDetectorInfo.execute`, `src/java/org/apache/cassandra/tools/nodetool/FailureDetectorInfo.java:34`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, prints one line for each endpoint with its value to eight decimal places, under the header `Endpoint,Phi`. `ListPendingHints.execute`, `src/java/org/apache/cassandra/tools/nodetool/ListPendingHints.java:41`, prints one sentence when it has nothing to list and a table of `TableBuilder` otherwise. The option `-pp` of every command, `NodeToolCmd.printPort`, `src/java/org/apache/cassandra/tools/NodeTool.java:366`, makes a command print each address with its port. These files were read on the line only.
10. **The test harness for nodetool in a cluster of the tests.** `InternalNodeProbe.getDynamicEndpointSnitchInfoProxy`, `test/distributed/org/apache/cassandra/distributed/mock/nodetool/InternalNodeProbe.java:101`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, builds a new dynamic snitch at line 103 and does not return the one of the node. So nodetool as the in-JVM distributed tests run it cannot show the scores a node holds. This file was read on the line only.
11. **Apache Cassandra 6.0 and trunk build nodetool another way.** `NodeTool.java` of Apache Cassandra cassandra-6.0 at `0ef2b5294a12` and of trunk at `3445acb75703` imports `picocli.CommandLine` at line 47, where the line and Apache Cassandra 5.0 use the library airline. A command written for this line is not the same class on a 6.0 line.

Apache JIRA, read on 2026-12-16. Of each ticket named, the description was read, and the comments that name the scores, JMX or nodetool:

1. CASSANDRA-1491, "Allow queries to the snitch via JMX", fixed in 0.7 beta 2, put `getScores` on JMX. Its comments discuss one MBean or two and settle on JMX as the place.
2. CASSANDRA-7544, "Allow storage port to be configurable per node", fixed in 4.0, added the form of the map with the port and the option `--print-port` of nodetool.
3. CASSANDRA-11738, "Re-think the use of Severity in the DynamicEndpointSnitch calculation", fixed in 3.10. The Javadoc of `DynamicEndpointSnitchMBean.setSeverity`, at lines 37 to 55 of `DynamicEndpointSnitchMBean.java` on the line, names this ticket as the reason the severity is no longer measured from background work, and says that the severity is what an operator sets.
4. No ticket asks for a nodetool command or a virtual table of the scores. Five searches of the CASSANDRA project found none: "dynamic snitch" with "nodetool" in the summary, "snitch scores" in the summary, `getScores` in any text, `DynamicEndpointSnitch` with "virtual table", "nodetool" or "expose" in the summary, and "dynamic snitch scores" with "nodetool" in any text. A search of the dev list for `"dynamic snitch" nodetool` over the last ten years found 8 mails in two threads, one on debug logging and one on the date of the 4.0 release, by their subjects. Their bodies were not read.

Other projects: none was read. No comparable system is named for this item, because the score is a value of Apache Cassandra's own dynamic snitch.

What this shows for the problem. Apache Cassandra got the place of the value right: one map, replaced whole, read without a lock. It left the reading to a JMX client. The gap is the last step, a command an operator finds in `nodetool help`.

These rules apply to every source:

1. Describe and cite behaviour, published designs, papers, public documentation and code under licences compatible with the Apache License 2.0.
2. Code or text under an incompatible licence, for example the Elastic License, SSPL, BUSL or a proprietary licence, MUST NOT be copied. The behaviour of such a system is taken only from its public documentation. Code under a compatible licence MAY be used only with credit. See [conventions.md](../../process/conventions.md#code-from-elsewhere).
3. Contributors working on the project's behalf MUST NOT search for or read patents for design work. Any patent concern goes to the maintainers.

## 5. Idiom and consistency

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

## 6. Quality requirements

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

## 7. Performance

### Hot path statement

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

### Expected cost

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

### Isolation levers

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

### Benchmarks that prove it

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

### Regression gate

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

### Apache Cassandra guard

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

### What was not measured

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

## 8. Observability

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

## 9. Compatibility

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

## 10. Threat model and security

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

## 11. Dependencies

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

## 12. Compliance impact

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

## 13. Documentation

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

## 14. Testing

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

### Tests for this change

Not written yet.

### Existing suites at risk

Not written yet.

### Apache Cassandra suites run unchanged

Not written yet.

### Tracing test

Not written yet.

### Formats and configurations

Not written yet.

## 15. Not covered and follow-ups

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

## New terms

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

## Where problems could occur

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

### Test plan

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

## Planned file list

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

### Shared with open items

Not written yet. No pull request was open on 2026-12-16.

### Waivers

Not written yet. It waits for the decisions of [section 2](#2-decisions-implemented).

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

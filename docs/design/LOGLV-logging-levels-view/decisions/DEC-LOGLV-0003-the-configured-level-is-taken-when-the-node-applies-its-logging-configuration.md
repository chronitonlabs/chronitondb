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

# DEC-LOGLV-0003. The configured level is taken when the node applies its logging configuration

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-31 |
| Deciders | The maintainers |
| References | Issue #239, the [feature spec](../feature-spec.md), [DEC-LOGLV-0001](DEC-LOGLV-0001-a-read-only-view-shows-the-logging-levels-of-a-node.md), [PRINCIPLE-054](../../../process/principles.md#principle-054), [PRINCIPLE-077](../../../process/principles.md#principle-077) |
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

The mark of [DEC-LOGLV-0001](DEC-LOGLV-0001-a-read-only-view-shows-the-logging-levels-of-a-node.md) compares each level with the level the logging configuration gives the logger. Apache Cassandra keeps no such level: `LogbackLoggingSupport.getLoggingLevels`, `src/java/org/apache/cassandra/utils/logging/LogbackLoggingSupport.java:122`, ChronitonDB chronitondb-sandbox at `349c4b53235b`, lists only the levels the loggers hold now, and so does the same method in the base of the line, Apache Cassandra cassandra-5.0 at `76550e931481`. The configuration file can also change on disk after the node loaded it. So what the mark compares with had to be defined.

## Considered options

1. The levels the logging configuration gives, as the node last applied it, kept as a copy that is replaced each time the node applies one.
2. The levels the file gives as it is on disk at the read, parsed at each read.

## Decision outcome

Chosen option: "1", because the mark is for a level someone changed after the node set it from its configuration, and an edit of the file that the node has not applied yet is no change to how the node logs. Option 2 would mark a level as changed when only the file changed, and it would have to work out what the file gives without applying it.

The planned way to take the copy is to read each logger's own level once the apply has finished. Where the apply starts from a reset of the logger context, those are the levels the configuration gives. `LogbackLoggingSupport.setLoggingLevel`, `src/java/org/apache/cassandra/utils/logging/LogbackLoggingSupport.java:96`, ChronitonDB chronitondb-sandbox at `349c4b53235b`, resets the context at line 104 before it loads the configuration again. Whether logback's own file check resets it too was not read, since logback's code is not among the sources read. The design record reads it, and where there is no reset it takes the levels the configuration gives in another way.

1. The configured level of a logger MUST be the level that the logging configuration the node last applied gives it, or none where that configuration gives it none. For the root logger, which logback holds a level for at all times, it is the level it holds once the apply has finished where the configuration gives it none.
2. The copy MUST be replaced each time the node finishes applying a logging configuration, whatever started it.
3. The first copy MUST be taken when the node builds the tables of `system_views` during its start.
4. The documentation MUST say that the mark compares with the configuration as the node last applied it, and not with the file on disk, and MUST say when the first copy is taken ([PRINCIPLE-077](../../../process/principles.md#principle-077)).

The node applies its configuration during its start, before any code of the feature runs, so item 3 takes the first copy at the first point at which the feature exists. `CassandraDaemon.setup`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:229`, ChronitonDB chronitondb-sandbox at `349c4b53235b`, builds the tables at line 291. No command of Apache Cassandra can change a level before that: the MBean behind `nodetool setlogginglevel` is registered by `StorageService.registerMBeans`, `src/java/org/apache/cassandra/service/StorageService.java:560`, ChronitonDB chronitondb-sandbox at `349c4b53235b`, which `StorageService.initServer`, `src/java/org/apache/cassandra/service/StorageService.java:967`, ChronitonDB chronitondb-sandbox at `349c4b53235b`, calls at line 1018. `CassandraDaemon.setup`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:229`, ChronitonDB chronitondb-sandbox at `349c4b53235b`, calls `initServer` at line 383, after line 291. The base of the line, Apache Cassandra cassandra-5.0 at `76550e931481`, has the same lines. Two other things can change a level before that point: a reload by logback's file check, where the file changed after the start began, and an MBean of logback's own, where the node's file adds logback's `jmxConfigurator` element. A reload under way when the first copy is taken replaces the copy when it ends. A level set through logback's own MBean before the first copy is held in the first copy as configured until the next apply, a limit the documentation states. Section 2.2 of the feature spec has the cases.

### Consequences

- Good: an edit of the file on disk marks nothing until the node applies it, and after it the marks follow what the node applied.
- Good: where the apply starts from a reset, the copy is the levels the loggers hold when it ends, so the view never has to read the configuration file itself.
- Bad: whether the file check of logback starts from a reset is not verified, so the way the copy is taken can still change in the design record.
- Bad: the view depends on a notice from the logging library that a configuration was applied, which the design record reads in the library's code.

## More information

- The [feature spec](../feature-spec.md), section 2.2, The configured levels, and risk R1 of section 9.

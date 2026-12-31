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

# Feature spec: logging levels view in CQL

| Field | Value |
|---|---|
| Title | Logging levels view in CQL |
| Document type | Specification and description (ISO/IEC/IEEE 15289) |
| Status | Draft |
| Version | 1 |
| Author | Architect: chronitondb-agent |
| Approver | The maintainer who merges the pull request |
| References | Issue #239. Line `chronitondb-sandbox`. Apache base commit `76550e931481e965ae3283d8cf4a59c320d74c55` (Apache Cassandra `cassandra-5.0`). Decision records [DEC-LOGLV-0001](decisions/DEC-LOGLV-0001-a-read-only-view-shows-the-logging-levels-of-a-node.md), [DEC-LOGLV-0002](decisions/DEC-LOGLV-0002-the-view-is-named-logging-levels.md), [DEC-LOGLV-0003](decisions/DEC-LOGLV-0003-the-configured-level-is-taken-when-the-node-applies-its-logging-configuration.md), [DEC-LOGLV-0004](decisions/DEC-LOGLV-0004-the-logging-levels-view-has-no-switch.md), [DEC-LOGLV-0005](decisions/DEC-LOGLV-0005-the-logging-levels-view-stays-at-normal-risk.md) and [DEC-LOGLV-0006](decisions/DEC-LOGLV-0006-a-read-of-the-logging-levels-view-reads-afresh-and-fails-as-a-server-error.md). |
| Areas | observability |
| Risk | Normal: by the label the worst Bug Category is Availability, a response crash, which is a read of the view that fails. The floor of [classification.md](../../process/classification.md#the-floor), which keeps a change to a public interface at Normal risk at least, applies, because the feature adds a virtual table. The class table of that page rates two faults of this feature Critical: a wrong row or mark in the view, and a node that does not start because of the view. Problems 1 and 2 of section 4 name them with their tests, and [DEC-LOGLV-0005](decisions/DEC-LOGLV-0005-the-logging-levels-view-stays-at-normal-risk.md) keeps the feature at Normal risk with both named. The Critical floor does not apply: the feature reads the levels of the node's loggers and changes none, and it takes no part in authentication, authorisation, encryption, audit logging, the decoding of bytes from the network, data on disk, repair, streaming, compaction or consensus. |
| Size | Normal: one view class and one hook in a file of Apache Cassandra, as for the views the line already has, plus a mark that follows the logging configuration each time the node applies it, which needs a notice from the logging library that no code of the line uses yet. |
| Reach | One area: virtual tables. Fork code in the package `org.chronitondb.virtual`, with one hook in `org.apache.cassandra.db.virtual`. |
| Touches | public interface (virtual tables), shared state, new feature or switch |

Revision history, one row for each version:

| Version | Date | Change | Decision record |
|---|---|---|---|
| 1 | 2026-12-31 | First version | None |

Full history in git: [commits of this file](https://github.com/chronitonlabs/chronitondb/commits/chronitondb-sandbox/docs/design/LOGLV-logging-levels-view/feature-spec.md)

Location: `docs/design/LOGLV-logging-levels-view/feature-spec.md` on the line `chronitondb-sandbox`. The feature key is `LOGLV`, a new key. See [Feature keys and requirement ids](../../process/additive.md#feature-keys-and-requirement-ids). Process: [additive.md](../../process/additive.md).

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

A rule of the project is cited by its id from [principles.md](../../process/principles.md), as a link to its entry. This document cites nothing that a reader of the repository cannot open.

The Risk, Size and Reach rows are the feature's class, as [classification.md](../../process/classification.md) defines it, and match the issue's `risk:`, `size:` and `reach:` labels.

A code fact is cited by its number, as fact 1 to fact 19. Section 12 holds each one with its symbol, file, line and the tree it was read in.

## Contents

- [1. Purpose and scope](#1-purpose-and-scope)
  - [Non-goals](#non-goals)
- [2. Architecture](#2-architecture)
  - [2.1 Context and scope](#21-context-and-scope)
  - [2.2 Building blocks](#22-building-blocks)
  - [2.3 Runtime view](#23-runtime-view)
  - [2.4 Data and formats](#24-data-and-formats)
  - [2.5 Cross cutting concepts](#25-cross-cutting-concepts)
  - [2.6 Deployment](#26-deployment)
  - [2.7 Package dependencies and hook points](#27-package-dependencies-and-hook-points)
  - [2.8 Feature class and switches](#28-feature-class-and-switches)
- [3. Feature requirements](#3-feature-requirements)
- [4. Where problems could occur](#4-where-problems-could-occur)
  - [4.1 Test plan](#41-test-plan)
- [5. Quality requirements](#5-quality-requirements)
- [6. Threat model](#6-threat-model)
- [7. Compatibility](#7-compatibility)
  - [7.1 On-disk format changes](#71-on-disk-format-changes)
  - [7.2 Mixed-version cluster](#72-mixed-version-cluster)
  - [7.3 Upgrade path and prerequisites](#73-upgrade-path-and-prerequisites)
  - [7.4 Rollback path](#74-rollback-path)
  - [7.5 Runbook entries](#75-runbook-entries)
- [8. Dependencies](#8-dependencies)
- [9. Risks](#9-risks)
- [10. Decisions](#10-decisions)
- [11. Milestones outline](#11-milestones-outline)
- [12. Prior art](#12-prior-art)
- [Glossary](#glossary)

## 1. Purpose and scope

An operator can change the level of a logger on a running node, with `nodetool setlogginglevel` or over JMX, and then forget it. The node keeps logging at that level until someone sets it back or the node restarts. Today the only list of a node's levels is `nodetool getlogginglevels`, which needs JMX, and it does not say which levels differ from the node's logging configuration (fact 1, fact 5).

This feature adds one read only virtual table to the `system_views` keyspace. A read of it on a node returns one row for each logger that has a level of its own on that node, or that the node's logging configuration gives a level. Each row holds the name of the logger, its level now, and a mark that says whether that level differs from the level the logging configuration gives it ([DEC-LOGLV-0001](decisions/DEC-LOGLV-0001-a-read-only-view-shows-the-logging-levels-of-a-node.md)).

The view is for operators who read a node's state with `cqlsh` or a driver and have no JMX access to the node. It lets them find a level that someone changed and forgot, in one CQL read on that node.

In scope:

1. The view, with its three columns.
2. The configured levels the mark compares with, as section 2.2 defines them.
3. Its documentation, which names the view and each column.

### Non-goals

1. Changing or resetting a level from CQL. The view is read only, and a level is changed with `nodetool setlogginglevel` or over JMX, as today ([DEC-LOGLV-0001](decisions/DEC-LOGLV-0001-a-read-only-view-shows-the-logging-levels-of-a-node.md)).
2. One view that shows every node. Each node reports its own levels, as every table of `system_views` reports its own node.
3. The configured level itself as a column. The view marks a level that differs, and the configuration file holds what it gives ([DEC-LOGLV-0002](decisions/DEC-LOGLV-0002-the-view-is-named-logging-levels.md)). A column is something a later decision can add.
4. The mark in `nodetool getlogginglevels` or over JMX. Their output stays as it is.
5. Who changed a level, and when. The node keeps no record of that.
6. A warning, a log line or a metric when a level differs from the configuration. The need is a view an operator reads.
7. A logging library other than the one the line ships. Apache Cassandra lists no levels under another library (fact 4), and the view does not either: a read there fails, as FREQ-LOGLV-012 says.
8. A switch for the view. Section 2.8 says why it needs none.

## 2. Architecture

The feature is one class of the project and one line in a file of Apache Cassandra. The class defines the table, keeps a copy of the configured levels, and builds its rows from the node's logging library and that copy each time the view is read. The line adds the class to the list of tables of `system_views`. Nothing is stored on disk and nothing is sent to another node.

### 2.1 Context and scope

1. **Clients.** An operator sends a `SELECT` on the view with `cqlsh` or a driver, to the node whose levels are of interest. The node that receives the statement answers it by itself, with no message to another node (fact 11).
2. **The logging library.** The line ships logback (fact 3). Apache Cassandra reaches logback for `nodetool` through `LoggingSupportFactory`, and the logback class behind it asks the rest of the code to use only SLF4J. Several classes of Apache Cassandra import logback all the same, the table `system_views.system_logs` among them (fact 13). The interface that factory gives lists neither every logger nor a logger's own level, so the view imports logback as `system_views.system_logs` does and reads each logger's level from logback's logger context. It takes the configured levels as section 2.2 says.
3. **Apache Cassandra.** The view is a virtual table like the other tables of `system_views`. Apache Cassandra's own code parses the statement, checks the permission (fact 9), filters, limits and pages the rows and lists the view in `system_virtual_schema`. The feature changes none of that code. `nodetool setlogginglevel`, `nodetool getlogginglevels` and the JMX operations behind them stay as they are (fact 2, fact 5).
4. **Not touched.** The levels themselves, the logging configuration file, the log files, the schema tables, the data files, the commit log, gossip, the messages between nodes, the settings, the permission code, nodetool and JMX.

### 2.2 Building blocks

**The view class.** A class of the project in `src/java/org/chronitondb/virtual/`, beside the views the line already has there. It extends `AbstractVirtualTable` of Apache Cassandra and fills a `SimpleDataSet` at each read, as those views do. It defines this table:

| Column | CQL type | Kind | What it holds |
|---|---|---|---|
| `logger` | `text` | partition key | The name of the logger as logback gives it, unchanged. The root logger is `ROOT`. |
| `level` | `text` | regular | The logger's own level at the read, in the text of logback's `Level.toString`, which is the text `nodetool getlogginglevels` prints (fact 1), such as `INFO` or `DEBUG`. Null where the logger has no level of its own, as for a logger whose level the configuration gives and that someone cleared at runtime. |
| `differs_from_configuration` | `boolean` | regular | True where the row's `level` differs from the logger's configured level, and false where the two are the same. A level of none and a level that is set differ. |

The table is `system_views.logging_levels`, and its name and the names of its columns are those of [DEC-LOGLV-0002](decisions/DEC-LOGLV-0002-the-view-is-named-logging-levels.md). The columns `logger` and `level` carry the names that `system_views.system_logs` gives the same two values (fact 8). The table is keyed by the name of the logger under `LocalPartitioner` over `UTF8Type`, as the line's views are, so its rows come back in the byte order of the UTF-8 text of the name. A read can ask for the marked rows only with `WHERE differs_from_configuration = true` and no `ALLOW FILTERING`, because Apache Cassandra lets a virtual table filter on a regular column without it (fact 15).

A logger's own level is the level set on that logger itself, by the configuration or at runtime, and not a level it inherits from a parent logger. The view lists own levels, as `nodetool getlogginglevels` does, so a logger that only inherits its level has no row of its own.

**The rows.** A read lists the loggers of logback's logger context. It builds one row for each logger that has a level of its own at the read, and one for each logger that has a configured level, once each where both hold. A logger that has neither has no row, whatever appenders it has. This is not the list of `nodetool getlogginglevels`, for two reasons. That list leaves out a logger that someone cleared at runtime even where the configuration gives it a level, and the view shows such a logger with its mark ([DEC-LOGLV-0001](decisions/DEC-LOGLV-0001-a-read-only-view-shows-the-logging-levels-of-a-node.md)). And it takes in a logger that has an appender and no level of its own, for which the code behind that list fails, as read in its code (fact 1). So the view does not call that code. What the two share is logback's own list of loggers and logback's text of a level, which the view calls as that code does. The filter differs, so no code of the stock method is copied and its file is not changed.

**The configured levels.** The configured level of a logger is the level that the logging configuration the node last applied gives that logger, or none where that configuration gives it none ([DEC-LOGLV-0003](decisions/DEC-LOGLV-0003-the-configured-level-is-taken-when-the-node-applies-its-logging-configuration.md)). The root logger is the one exception: logback holds a level for it at all times, and a reset of the logger context may give it a level the file does not give. So where the configuration gives `ROOT` no level, the configured level of `ROOT` is the level it holds once the apply has finished. Which level logback gives it then is logback's behaviour, not verified here (risk R1). The view class keeps one copy of those levels and replaces it each time the node finishes applying a logging configuration. The node applies one at three points that were read:

1. While the node starts, before any code of the feature runs. The view class takes its first copy when the node builds the tables of `system_views` (fact 7). No command of Apache Cassandra can change a level before that point, because the MBean behind `nodetool setlogginglevel` is registered later in the start (fact 14). Two other things can. The file check of point 2 can apply the file again before or while the first copy is taken, where the file changed after the start began. And where the node's own file adds logback's `jmxConfigurator` element, which the shipped file does not have, logback may register an MBean of its own that sets levels, reachable once the node's JMX server accepts connections, which is before the node builds the tables of `system_views` (fact 7). What that element registers is not verified here (risk R1). So the first copy is taken in three cases:
   - A reload that finished before the first copy is a configuration the node applied, and the first copy holds what it gives.
   - A reload under way when the first copy is taken is a reload as defined below. Reads fail until it ends, and its end replaces the copy (FREQ-LOGLV-006, FREQ-LOGLV-016).
   - A level set through logback's own MBean before the first copy is held in the first copy as configured, so the view marks it only from the next time the node applies its configuration. The documentation states this limit.
2. When logback finds that the configuration file changed. The shipped file asks logback to check it every 60 seconds (fact 6).
3. When an operator runs `nodetool setlogginglevel` with no logger and no level, which resets logback's logger context and makes it load the configuration again (fact 2).

This is the list of points that were read, and not the whole list: any other point at which logback applies a configuration replaces the copy too. So the mark compares with the configuration as the node last applied it, not with the file as it is on disk now.

The planned way to take the copy is to read each logger's own level once the apply has finished. That gives the levels the configuration gives where the apply starts from a reset of the logger context, as it does at point 3 (fact 2). Whether the file check of point 2 resets the context too is logback's behaviour, which is not verified here (risk R1). Where it does not, a level someone set at runtime is still held when the apply finishes, and the design record then takes the levels the configuration gives in another way, or brings the point back to this spec through change control.

The copy could not be taken where the code that takes it throws, at the start or at a later apply. The start and the apply then go on as they do on the line without the feature, and every read fails until a later apply gives a copy (FREQ-LOGLV-017), because a mark against an older copy could be wrong.

How the view class learns that logback finished applying a configuration is the design record's (section 11). Logback's code is not among the sources this spec was read in, so the notice the design uses is not verified here, and section 9 names that risk.

One read is one run of the code that builds the rows of the view. Apache Cassandra answers one statement from one read or from more, as it does for every virtual table that builds its rows at each read: a statement whose rows a client fetches over more than one page, or that names more than one logger with `IN`, is more than one read. Each read lists the loggers and their levels afresh. So the rows of one such statement can belong to different moments, and a level changed between two reads shows its new value only in the rows of the later read ([DEC-LOGLV-0006](decisions/DEC-LOGLV-0006-a-read-of-the-logging-levels-view-reads-afresh-and-fails-as-a-server-error.md)).

A reload is the window from the moment logback starts to apply a configuration, at any of the points above, to the moment the view class has replaced its copy of the configured levels. At point 3 that start is the reset of the logger context (fact 2). At point 2 it is the moment logback's file check starts to apply the changed file, before it changes any level. The notice that marks that moment in logback's code is the design record's to name (section 11). Whichever notice it names, the window covers every moment at which a level may already have changed from what the old copy holds and the new copy is not yet taken. A read during that window would compare levels that are already cleared with the old copy. So would a read that took the old copy before the window started and still lists the loggers when the reset clears their levels. So a read that overlaps a reload at any moment, from its start to its end, fails with the error of FREQ-LOGLV-012 and does not wait for the reload to end (FREQ-LOGLV-016, [DEC-LOGLV-0006](decisions/DEC-LOGLV-0006-a-read-of-the-logging-levels-view-reads-afresh-and-fails-as-a-server-error.md)). The window is short and comes only with a reload, and a client can send the read again.

For one row the view reads the logger's level once and computes the mark from that one value, so the `level` and the `differs_from_configuration` of a row always agree with each other.

A read on a node of this line with the shipped configuration file, after an operator ran `nodetool setlogginglevel org.apache.cassandra.db.compaction TRACE`, would show:

```
 logger                             | level | differs_from_configuration
------------------------------------+-------+----------------------------
 ROOT                               | INFO  |                      False
 org.apache.cassandra               | DEBUG |                      False
 org.apache.cassandra.db.compaction | TRACE |                       True
```

The shipped file gives `ROOT` the level `INFO` and `org.apache.cassandra` the level `DEBUG`. Other loggers can appear where the node's file gives them levels.

**The hook.** One line in the constructor of `SystemViewsKeyspace` adds the view to the tables of `system_views`, beside the tables of Apache Cassandra and the views the line already has (fact 7). Section 2.7 names the file.

**The documentation.** A reference page under `docs/` names the view and each column, as FREQ-LOGLV-013 and FREQ-LOGLV-014 say.

The interfaces between the blocks are those of Apache Cassandra: the hook passes the keyspace name to the constructor of the view class, and Apache Cassandra calls the view class through `AbstractVirtualTable` when a statement reads the view.

### 2.3 Runtime view

Not applicable: the section is required from Challenging size, and this feature is Normal size. A `SELECT` on the view runs on the node that receives it, in the thread that runs the statement (fact 11). Section 2.5 says what a read costs.

### 2.4 Data and formats

Not applicable: the feature stores nothing on disk, writes nothing to the schema tables and sends nothing between nodes.

### 2.5 Cross cutting concepts

1. **Isolation.** The feature adds no work to a path that Apache Cassandra already has, so it needs no pool, limit or budget of its own ([PRINCIPLE-051](../../process/principles.md#principle-051)). A read walks the loggers of logback's logger context once. Their number is that of the loggers the node's code and its configuration have made, which does not grow with data or traffic. The copy of the configured levels is taken once each time logback applies a configuration: as often as the configuration's check period asks, 60 seconds in the shipped file, and each time an operator makes the node load its configuration again. It holds one entry for each logger the configuration gives a level, and one for `ROOT`. A read runs where a read of every table of `system_views` runs.
2. **Performance.** The feature touches no request path of Apache Cassandra and no background path that competes with requests, so no benchmark is planned ([PRINCIPLE-050](../../process/principles.md#principle-050)). A read of the view is no request path in the feature's class either, so the Touches row names none: its cost grows neither with data nor with traffic, as item 1 says.
3. **Shared state.** The copy of the configured levels is the feature's one state. Logback's code replaces it when it applies a configuration, on the thread on which logback applies it, which is no thread of the feature. Every read reads it, and each read uses one copy for all its rows.
4. **Observability.** The feature adds no setting, no pool, no limit and no fallback, so it adds no metric, no trace line and no log line of its own ([PRINCIPLE-033](../../process/principles.md#principle-033)). An operator sees the view work by reading it, and sees it fail by the error of the read and by the line that Apache Cassandra logs for it (item 5).
5. **Errors.** Where the node cannot list every logger with its level and its configured level, or while a reload is under way, the read fails and returns no row (FREQ-LOGLV-012, FREQ-LOGLV-016). The cases that were read are a node whose logging library is not logback (fact 3), a copy of the configured levels that the feature could not take (FREQ-LOGLV-017) and the window of a reload (fact 2). The view fails the read with an exception that is no request error of Apache Cassandra, so Apache Cassandra returns it to the client as a server error and logs it at ERROR with its stack trace (fact 16, [DEC-LOGLV-0006](decisions/DEC-LOGLV-0006-a-read-of-the-logging-levels-view-reads-afresh-and-fails-as-a-server-error.md)). A statement that is not prepared gets two such ERROR lines, one from the code that runs the statement and one from the code that builds the error, and a prepared statement gets one, from the code that builds the error. The message the client gets is the name of the exception's class, a colon and the view's message. So each read that fails writes one or two ERROR lines, also each read of a client that polls a node whose logging library is not logback, and the documentation says so. These failures are expected and are no defect of the node, so logging them at ERROR is an exception to the edge of [PRINCIPLE-036](../../process/principles.md#principle-036), which section 2.8 states with its bound. What happens to any other error is Apache Cassandra's own handling of a failed read, which the feature does not change.
6. **Security.** Who may read the view is decided by Apache Cassandra's permission check for a table of `system_views` (fact 9). The rows hold names of loggers and their levels, which the node's code and its operators set, and no user data.
7. **What a read leaves elsewhere.** A read of the view changes nothing of the node but what Apache Cassandra does for every statement it executes, and this is the closed list of it (fact 17). The tables of `system_virtual_schema` and the output of the `DESCRIBE` statements list the view, as they list every virtual table. The statement counts of the node's CQL metrics count each statement on the view. `system_views.queries` lists a statement on the view while it runs. The audit log and the full query log record it where an operator turned them on. A read that fails writes the ERROR lines of item 5 to the node's log, and also to `system_views.system_logs` where the node's logging configuration sets up the appender of that table, which the shipped file leaves commented out.

### 2.6 Deployment

Not applicable: the section is required from Challenging size, and this feature is Normal size. The feature adds no setting, no command and no file on disk, and an operator does nothing to have the view.

### 2.7 Package dependencies and hook points

| Package of the project | MAY import |
|---|---|
| `org.chronitondb.virtual` | The JDK. Logback's `ch.qos.logback.classic` and `ch.qos.logback.core`, a library the line already ships. SLF4J's `org.slf4j`. From Apache Cassandra: `org.apache.cassandra.db.virtual`, `org.apache.cassandra.db`, `org.apache.cassandra.db.marshal`, `org.apache.cassandra.dht`, `org.apache.cassandra.exceptions` and `org.apache.cassandra.schema`. |

The package holds the views of the line, and this feature adds one class to it.

Hook points:

| File of Apache Cassandra | Why it must import code of the project | Delta entry |
|---|---|---|
| `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java` | The tables of `system_views` are one fixed list, built in the constructor of this class (fact 7). A table is in `system_views` only when it is in that list. The file already imports the views of the line from the same package of the project. | A new entry in `docs/delta/`, written by the item that adds the hook, as each view of the line has its own. |

### 2.8 Feature class and switches

Feature class: purely additive, because the feature is reachable only through a virtual table that Apache Cassandra does not have.

The feature has no switch, because nothing needs it turned off: it does no work until the view is read except to take its copy of the configured levels when logback applies a configuration, it keeps that one copy, and nodes share nothing of it ([DEC-LOGLV-0004](decisions/DEC-LOGLV-0004-the-logging-levels-view-has-no-switch.md), [PRINCIPLE-016](../../process/principles.md#principle-016)).

The feature is not held back either, and that is an exception to two principles. [PRINCIPLE-003](../../process/principles.md#principle-003) and the edge of [PRINCIPLE-089](../../process/principles.md#principle-089) let only a feature that is held back until every node has it add a definition to a keyspace that Apache Cassandra defines in code, and `system_views` is such a keyspace. Decision record DEC-LOGLV-0004 states the exception for this view only, with its reason.

A failed read is logged at ERROR, and that is an exception to a third principle. The edge of [PRINCIPLE-036](../../process/principles.md#principle-036) lets a request be logged at ERROR only for an unexpected server error, and asks that every expected failure be an exception Apache Cassandra returns without logging. The failures of FREQ-LOGLV-012 and FREQ-LOGLV-016 are expected, and the maintainers chose that they be server errors logged at ERROR ([DEC-LOGLV-0006](decisions/DEC-LOGLV-0006-a-read-of-the-logging-levels-view-reads-afresh-and-fails-as-a-server-error.md)), so that an operator finds them in the node's log with their cause.

- **When it fires.** Only for a read of the view that fails: on a node whose logging library is not logback, where the feature could not take its copy of the configured levels, and for a read that overlaps a reload. No other statement and no other path logs anything for the feature.
- **What bounds it.** One or two ERROR lines for each read of the view that fails, as section 2.5 item 5 says, so at most twice the rate at which clients read the view. Nothing else bounds that rate: on a node whose logging library is not logback every read fails, so a client that polls such a node writes lines at its own polling rate.
- **What the log holds.** Each line holds Apache Cassandra's text, the exception's class, the view's message and the stack trace. No line holds a logger's name, a level or the text of the statement, and none holds user data ([PRINCIPLE-035](../../process/principles.md#principle-035)).

The design record of the item names the three principles, PRINCIPLE-003, PRINCIPLE-089 and PRINCIPLE-036, in its `Exceptions` row, where [principles.md](../../process/principles.md#how-to-read-and-cite-a-principle) has an exception recorded.

1. **Default on each line.** The view is present on every node of the line `chronitondb-sandbox` that runs a release with the feature. The delivery plan proposes the line, and this spec names no other.
2. **A feature finished after its line's first release.** The view is present on that line too. Its copy of the configured levels is no cache that it fills for itself and no task it starts: logback's code hands it over when logback applies a configuration, and it adds nothing nodes share. So the edge of [PRINCIPLE-018](../../process/principles.md#principle-018) does not turn it off ([DEC-LOGLV-0004](decisions/DEC-LOGLV-0004-the-logging-levels-view-has-no-switch.md)).
3. **Built in one milestone.** A feature with no switch merges no item that makes unfinished work reachable ([PRINCIPLE-020](../../process/principles.md#principle-020)). So the item that adds the hook delivers the view whole, with its tests and its documentation. Section 11 has one milestone.

## 3. Feature requirements

"The node" is the node that executes the statement. "The view" is the table `system_views.logging_levels`. "A logger" is one logger of the logback logger context of the node. "A level of its own" is the level logback holds for the logger itself, not one it inherits. "The configured level" is as section 2.2 defines it. "A read" is one run of the code that builds the rows of the view. "A reload" is the window section 2.2 defines.

FREQ-LOGLV-001 (ubiquitous): The node MUST hold the view, with the columns, types and kinds of section 2.2, from its startup, whatever its settings and whatever its logging library. Source: stakeholder need, decision records [DEC-LOGLV-0002](decisions/DEC-LOGLV-0002-the-view-is-named-logging-levels.md) and [DEC-LOGLV-0004](decisions/DEC-LOGLV-0004-the-logging-levels-view-has-no-switch.md).

FREQ-LOGLV-002 (event driven): When a read runs, the view MUST hold for that read exactly one row for each logger that has a level of its own or a configured level, and no other row. Source: stakeholder need, decision record [DEC-LOGLV-0001](decisions/DEC-LOGLV-0001-a-read-only-view-shows-the-logging-levels-of-a-node.md).

FREQ-LOGLV-003 (ubiquitous): The `logger` column MUST hold the name of the logger as logback gives it, unchanged. Source: stakeholder need.

FREQ-LOGLV-004 (ubiquitous): The `level` column MUST hold the logger's own level at the read, in the text logback gives it, or null where the logger has no level of its own. Source: stakeholder need.

FREQ-LOGLV-005 (ubiquitous): The `differs_from_configuration` column MUST be true where the row's level differs from the logger's configured level, a level of none counting as a value, and false where they are the same. Source: stakeholder need, decision record [DEC-LOGLV-0001](decisions/DEC-LOGLV-0001-a-read-only-view-shows-the-logging-levels-of-a-node.md).

FREQ-LOGLV-006 (event driven): When the node finishes applying a logging configuration, the feature MUST replace the configured levels with the levels that configuration gives the loggers. Source: stakeholder need, decision record [DEC-LOGLV-0003](decisions/DEC-LOGLV-0003-the-configured-level-is-taken-when-the-node-applies-its-logging-configuration.md).

FREQ-LOGLV-007 (complex): Where the node's logging library is logback, when the node builds the tables of `system_views` during its start, the feature MUST take its first configured levels from the level of its own that each logger holds then. A reload under way at that moment replaces them when it ends, as FREQ-LOGLV-006 says. Source: decision record [DEC-LOGLV-0003](decisions/DEC-LOGLV-0003-the-configured-level-is-taken-when-the-node-applies-its-logging-configuration.md).

FREQ-LOGLV-008 (ubiquitous): The node MUST take every row from its own logback logger context and its own configured levels during the read, with no message to another node. Source: stakeholder need.

FREQ-LOGLV-009 (ubiquitous): The node MUST apply to a statement on the view the permission check that Apache Cassandra applies to a statement on a table of `system_views` (fact 9), with no check of the feature's own. Source: stakeholder need, [PRINCIPLE-039](../../process/principles.md#principle-039), [PRINCIPLE-045](../../process/principles.md#principle-045).

FREQ-LOGLV-010 (event driven): When a statement writes to the view or truncates it, the node MUST refuse the statement with the error Apache Cassandra returns for that kind of statement on a read only virtual table (fact 10). Source: stakeholder need.

FREQ-LOGLV-011 (ubiquitous): The feature MUST NOT change a level, the logging configuration, the definition or the rows of another table, a JMX MBean, a metric or the output of a nodetool command, apart from what Apache Cassandra does for every statement on a virtual table. That is the closed list of section 2.5 item 7. Source: stakeholder need, [PRINCIPLE-001](../../process/principles.md#principle-001), [PRINCIPLE-002](../../process/principles.md#principle-002).

FREQ-LOGLV-012 (unwanted behaviour): If the node cannot list every logger that FREQ-LOGLV-002 names with its level and its configured level, as when its logging library is not logback or the feature could not take its copy of the configured levels when the node last applied a logging configuration (FREQ-LOGLV-017), then the read MUST fail with an exception that Apache Cassandra returns to the client as a server error and logs at ERROR, whose message says that the view cannot list the node's logging levels, and return no row. The client sees that message after the name of the exception's class (fact 16). Source: stakeholder need, [PRINCIPLE-030](../../process/principles.md#principle-030), decision record [DEC-LOGLV-0006](decisions/DEC-LOGLV-0006-a-read-of-the-logging-levels-view-reads-afresh-and-fails-as-a-server-error.md).

FREQ-LOGLV-013 (ubiquitous): The documentation MUST name the view and each of its columns, and give for each column its type and its meaning, what a null `level` means, the statement that asks for the marked rows only, the grant a role needs to read the view, a table of each way a read of the view fails with the error the client gets for it, how the configured levels are taken at the three points of section 2.2, that a level set through logback's own MBean before the first copy counts as configured until the next apply, that the mark compares with the configuration as the node last applied it and not with the file on disk, that the rows of a statement answered from more than one read can belong to different moments, that a read during a reload fails, and the error of FREQ-LOGLV-012, with the statement that each read that fails writes one or two ERROR lines to the node's log, also each read of a client that polls the view. Source: stakeholder need, [PRINCIPLE-077](../../process/principles.md#principle-077), decision records [DEC-LOGLV-0003](decisions/DEC-LOGLV-0003-the-configured-level-is-taken-when-the-node-applies-its-logging-configuration.md) and [DEC-LOGLV-0006](decisions/DEC-LOGLV-0006-a-read-of-the-logging-levels-view-reads-afresh-and-fails-as-a-server-error.md).

FREQ-LOGLV-014 (ubiquitous): The documentation MUST say what a read of the view answers on a node that does not have the view, name the step of section 7.4 for moving back, and say the point after which that step can no longer be done. Source: [PRINCIPLE-062](../../process/principles.md#principle-062), [PRINCIPLE-003](../../process/principles.md#principle-003).

FREQ-LOGLV-015 (ubiquitous): The feature MUST NOT start a thread or a scheduled task. Source: [PRINCIPLE-051](../../process/principles.md#principle-051), decision record [DEC-LOGLV-0004](decisions/DEC-LOGLV-0004-the-logging-levels-view-has-no-switch.md).

FREQ-LOGLV-016 (unwanted behaviour): If a reload as section 2.2 defines it is under way at any moment from the start to the end of a read, then the read MUST fail with the error of FREQ-LOGLV-012, return no row and not wait for the reload to end. Source: stakeholder need, [PRINCIPLE-030](../../process/principles.md#principle-030), decision record [DEC-LOGLV-0006](decisions/DEC-LOGLV-0006-a-read-of-the-logging-levels-view-reads-afresh-and-fails-as-a-server-error.md).

FREQ-LOGLV-017 (unwanted behaviour): If the code of the feature that takes a copy of the configured levels throws, then the feature MUST let the start of the node or the apply of the logging configuration go on as it does on the line without the feature. Until a later apply gives a copy, a read fails as FREQ-LOGLV-012 says. Source: [PRINCIPLE-030](../../process/principles.md#principle-030), [PRINCIPLE-001](../../process/principles.md#principle-001).

## 4. Where problems could occur

Worst case first.

1. **A node does not start.** An operator sees a node that exits during its start. It is every node that runs the release. It comes from the hook or from the first copy of the configured levels: Apache Cassandra builds the tables of `system_views` once, during the start of the node (fact 7), and a view class whose constructor or static initialiser throws stops that step. On a node whose logging library is not logback, a view class that loads logback's classes at that point could throw too.
2. **The view shows a wrong row or a wrong mark.** An operator sees a level that is not the logger's, a logger missing or shown twice, a cleared logger left out, or a mark that says a level is as configured when someone changed it, or the other way round. The operator may then miss the forgotten level the view is for, or reset one that needs no change. It comes from the view class, or from a copy of the configured levels that was not replaced when logback applied a configuration, or was taken before logback finished.
3. **A read of the view fails.** An operator sees an error in place of the rows. It comes from a fault of the view class, such as a logger whose level is null that the view does not show as FREQ-LOGLV-004 says. Other statements are not affected. A read that fails on a node whose logging library is not logback, or during a reload, is no such fault: it is the decided behaviour of FREQ-LOGLV-012 and FREQ-LOGLV-016, with the ERROR lines Apache Cassandra logs for it.
4. **The feature disturbs logging.** An operator sees a level change, a log line go missing, or logback stop checking its file, because the feature hooked into logback in a way that changes what logback does. It comes from the way the view class learns that logback applied a configuration.
5. **Another table of `system_views` is missing or fails.** An operator or a monitoring tool sees a table such as `system_views.settings` missing, or a read of it failing. It comes from a wrong edit of the list in `SystemViewsKeyspace`, or from a later import in which Apache Cassandra adds a table of the same name.
6. **The values reach a role that should not see them, or a client changes the view.** A role with no grant reads the rows, or a write to the view is accepted. It comes from a view class that is not built on Apache Cassandra's read only virtual table, or that is added to a keyspace every role may read.
7. **A read is refused during a rolling upgrade.** A monitoring tool whose driver sends the read to a node that does not have the view yet sees `table logging_levels does not exist` (fact 10). The refusal is Apache Cassandra's own, for any table a node does not have. It ends when every node runs a release with the view.
8. **The documentation names the view or a column wrongly, or misstates the mark.** An operator copies a statement from the page and it fails, or takes a mark of false after an edit of the file on disk for proof that the node logs as the file now says.
9. **The view does work when nobody reads it, or a read costs more than section 2.5 says.** An operator sees a thread or a task of the feature, or request threads busy with reads of the view.

### 4.1 Test plan

No scenario module exists on this line. Each requirement is proven by a unit test or an in-JVM distributed test, and each item's design record names them and says how each detects a breach.

1. Problem 1: every test that starts a node fails when the view stops the start. A unit test of the feature starts a test node with the default test configuration and reads the view (FREQ-LOGLV-001), and the validation item starts a cluster in an in-JVM distributed test. A unit test builds the view where the logger factory is not logback and expects the build to pass, and a read to fail with a server error whose message holds that of FREQ-LOGLV-012. It expects two ERROR lines of Apache Cassandra in the node's log for a read that is not prepared, and one for a prepared read.
2. Problem 2: a unit test sets the levels of loggers of its own through the same code that `nodetool setlogginglevel` runs, reads the view through CQL and compares each row with what it set. It covers a logger set to a new level, a logger the configuration gives a level and the test sets to another, the same set back to its configured level, a logger the configuration gives a level and the test clears, and a logger with an appender and no level of its own, which has no row (FREQ-LOGLV-002 to FREQ-LOGLV-005). A unit test sets a level at runtime, makes the node apply its logging configuration again twice in a row, as `nodetool setlogginglevel` with no logger and no level does, and expects after each apply the marks to compare with the levels the configuration gives. A test whose logging configuration has a short check period edits that file and expects the marks to follow what the file then gives (FREQ-LOGLV-006). The same test holds logback in a reload its file check started, reads the view and expects the error of FREQ-LOGLV-012 (FREQ-LOGLV-016). A unit test checks that the first copy holds the levels the loggers held when the view was built (FREQ-LOGLV-007). A unit test holds a reload under way when the view is built, and expects a read to fail until the reload ends and then to answer with marks against the configuration that reload applied (FREQ-LOGLV-007, FREQ-LOGLV-016). A unit test makes the code that takes the copy throw when the view is built, and expects the node to start, a read to fail as FREQ-LOGLV-012 says, and a read after the next apply to answer (FREQ-LOGLV-017). A unit test holds logback in a reload, reads the view and expects the error of FREQ-LOGLV-012 at once, then lets the reload end and expects the next read to answer with marks against the new configuration (FREQ-LOGLV-016). A unit test holds a read after it took its copy and before it lists the loggers, starts a reload, lets the read go on and expects the error of FREQ-LOGLV-012 (FREQ-LOGLV-016). A test reads the view twice with a level changed in between and expects the second answer to show the new level. An in-JVM distributed test with two nodes sets one logger to a different level on each node, reads the view on each node and expects each to show its own level only (FREQ-LOGLV-008).
3. Problem 3: the unit tests of problem 2 read every row, each row by its name, and two rows by their names with `IN`, and expect no error.
4. Problem 4: a unit test changes a level, makes the node apply its configuration again, and checks that logback holds after it the levels the configuration gives, as it does on the line without the feature (FREQ-LOGLV-011). The test of problem 2 that sets levels checks that a read of the view changes no level. A unit test reads the output of `nodetool getlogginglevels`, the names of the node's JMX MBeans and the statement counts of the CQL metrics, reads the view once, and expects the first two unchanged and the counts moved as a read of `system_views.thread_pools` moves them (FREQ-LOGLV-011). A unit test makes the code that takes the copy throw, runs the same code as `nodetool setlogginglevel` with no logger and no level, and expects the command to return as it does on the line without the feature, with logback holding the levels the configuration gives (FREQ-LOGLV-017).
5. Problem 5: a test reads the names of the tables of `system_views` from `system_virtual_schema.tables` and expects every table of Apache Cassandra, every view of the line and the view, each once (FREQ-LOGLV-011). An import that brings a table of the same name can merge with no conflict in the hook file, since each table is one line of its own in the list. Apache Cassandra then refuses the keyspace at the start, because the tables of a keyspace are built into a map keyed by name that takes no name twice (fact 19), so the node does not start. Every test that starts a node fails then, the test of problem 1 among them, and the import does not pass its tests. A unit test builds a virtual keyspace with two tables of one name and expects the build to fail, so the guard itself is tested.
6. Problem 6: a test with authentication and authorization on reads the view as a superuser, as a role granted `SELECT` on the view, as a role granted `SELECT` on the keyspace `system_views`, and as a role with no grant, and expects the last to be refused (FREQ-LOGLV-009). A test sends an `INSERT`, an `UPDATE`, a `DELETE` and a `TRUNCATE` on the view and expects for each the error that the same statement gets on `system_views.thread_pools`, a read only table of Apache Cassandra (fact 10, FREQ-LOGLV-010).
7. Problem 7: no test of the feature covers it, because the answer of a node without the view is code of Apache Cassandra that the feature does not touch, and no test on this line starts a node of an earlier release. It is watched by the documentation, which states it (FREQ-LOGLV-014), and a documentation test checks that the page holds the statement.
8. Problem 8: a documentation test reads the name of the view and of each column from the page and expects each in `system_virtual_schema.columns` of a test node, and the other way round. It checks that the page holds each statement FREQ-LOGLV-013 names (FREQ-LOGLV-013).
9. Problem 9: a test starts a test node, makes it apply its logging configuration again, and expects no thread that the feature started and no task that it scheduled (FREQ-LOGLV-015). The thread on which logback applies a configuration is logback's and not the feature's, and the design record says how the test tells them apart. The cost of a read is not benchmarked, for the reason of section 2.5. It is watched by the review of the view class against that section.

## 5. Quality requirements

Not applicable: the checklist is required from Challenging size, and this feature is Normal size. The design record of its item answers the checklist in small form.

## 6. Threat model

Not applicable: the threat model is required at Normal risk only when the feature adds a new input or privilege, and this one adds neither. The view is read with the `SELECT` Apache Cassandra already has, and a value a client gives for `logger` is compared with the names of the loggers in memory and picks no code, file or other resource of the node. Who may read the view is FREQ-LOGLV-009, and that a client cannot change it is FREQ-LOGLV-010.

## 7. Compatibility

### 7.1 On-disk format changes

This feature changes no on-disk format and no protocol, and it writes nothing to the schema tables. The definition of the view is built in the memory of each node at startup (fact 7). No file is written and no message between nodes carries it. The definition is schema state on every node all the same, in the words of the edge of [PRINCIPLE-089](../../process/principles.md#principle-089), because the feature adds it to a keyspace that Apache Cassandra defines in code. The feature is not held back until every node has the view, and section 2.8 and [DEC-LOGLV-0004](decisions/DEC-LOGLV-0004-the-logging-levels-view-has-no-switch.md) state that exception.

### 7.2 Mixed-version cluster

1. **A read on a node that has the view.** It answers with its rows, also while other nodes do not have the view.
2. **A read on a node that does not have the view.** It is refused with `table logging_levels does not exist`, as Apache Cassandra refuses a read of any table it does not have (fact 10). A client sees the rows or the refusal by the node its driver sends the statement to. Until every node has the view, a client that needs it sends the read to a node that has it.
3. **A grant on the view by name.** A node that has the view accepts it, and a node that does not have it refuses it, as for every table of `system_views` that the line adds ([DEC-JVMEM-0006](../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0006-a-grant-left-on-the-view-is-documented.md)).
4. **A value another release or node wrote.** There is none: the feature stores and sends nothing, so no reader of the feature can meet a value it does not recognise.
5. **A setting that differs between nodes.** There is none. The logging configuration of each node is its own, and so are its levels and its marks.
6. **State kept when a write is applied.** No state is kept. The feature takes no part in a write.

### 7.3 Upgrade path and prerequisites

The supported paths are those of the line: from Apache Cassandra of the same major version onto the line, and from one release of the line to a later one. The feature adds no prerequisite and no setting to the line's minimum setup. Each node has the view from its first start on a release with the feature.

### 7.4 Rollback path

Moving back to an earlier release of the line or to Apache Cassandra needs one step for this feature, and only where a grant names the view: before the last node that has the view moves back, an operator lists the grants that name the view and revokes every permission of each, as a superuser and on a node that has the view. That is the step the line gives for its other views, for the reasons and with the statements of [DEC-JVMEM-0006](../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0006-a-grant-left-on-the-view-is-documented.md), with `system_views.logging_levels` as the table. Nothing else is removed: the feature leaves no file, no schema row, no setting and no change to the logging configuration or the levels.

The step has one point of no return. Once the last node that has the view has moved back, no node accepts a `REVOKE` that names the view, and a grant that was not revoked stays in the auth tables. It does no harm that the code read for [DEC-JVMEM-0006](../JVMEM-jvm-memory-pools-view/decisions/DEC-JVMEM-0006-a-grant-left-on-the-view-is-documented.md) shows, and a `DROP ROLE` of its role removes it. Nothing else of moving back has such a point.

A statement on the view that a client prepared is kept in the node's table of prepared statements, as every prepared statement is. A node that starts on a release without the view cannot prepare it again, so it logs one WARN line for each such statement and removes it from that table (fact 18). A client that needs the statement after that prepares it again on a node that has the view. The operator does nothing for it.

No schema object uses the feature, so nothing is removed when an object stops using it.

### 7.5 Runbook entries

The line has no runbook pages yet. The reference page of the view carries the entries: what a read answers on a node without the view and the step of section 7.4 (FREQ-LOGLV-014).

`NEWS-chronitondb.txt` carries three entries, as it does for the line's other views, added by the item that adds the hook:

1. Under New features: the view `system_views.logging_levels` and what it shows.
2. Under Upgrading: that a node without the view refuses a read of it with `table logging_levels does not exist` until every node runs a release with the view (section 7.2).
3. Under Moving back: the step of section 7.4, with the statements that list and revoke the grants that name the view.

## 8. Dependencies

Not applicable: the feature adds no library and changes no version. It uses logback and SLF4J, which the line already ships (fact 3), and classes Apache Cassandra already has.

## 9. Risks

| Id | Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|---|
| R1 | Logback gives no notice that it finished applying a configuration that the view class can use, or the notice does not survive the reset logback makes before it applies a configuration again, or the file check applies a configuration without that reset, so that a level set at runtime is still held when the apply finishes. What logback's `jmxConfigurator` element registers, and whether it can set a level before the first copy, is also logback's. | Not known: logback's code is not among the sources this spec was read in. | The copy of the configured levels goes stale after a reload, or holds a level the configuration does not give, and the marks are wrong (problem 2). | The design record reads the notice, the reset and the MBean of the `jmxConfigurator` element in logback's code before the build item starts. Where neither fits, the design takes the levels the configuration gives in another way, or comes back to this spec through change control. |
| R2 | Apache Cassandra later adds a table of the same name to `system_views`. | Unlikely: no Apache Cassandra branch read for this spec has a view of logging levels (fact 12). | The import can merge with no conflict in the hook file. The node then does not start, because Apache Cassandra builds the tables of a keyspace into a map that takes no name twice (fact 19), and one of the two names has to give way. | Every test that starts a node fails on such an import, the test of problem 1 among them, so the import does not pass its tests. The maintainers decide which name gives way before the import merges ([PRINCIPLE-074](../../process/principles.md#principle-074), [PRINCIPLE-082](../../process/principles.md#principle-082)). |

## 10. Decisions

1. [DEC-LOGLV-0001. A read only view shows the logging levels of a node](decisions/DEC-LOGLV-0001-a-read-only-view-shows-the-logging-levels-of-a-node.md): the decision to build the feature, read only, on each node for its own levels, with a mark on each level that differs from the logging configuration.
2. [DEC-LOGLV-0002. The view is named logging_levels](decisions/DEC-LOGLV-0002-the-view-is-named-logging-levels.md): the table and its columns `logger`, `level` and `differs_from_configuration`, with the mark as one boolean column.
3. [DEC-LOGLV-0003. The configured level is taken when the node applies its logging configuration](decisions/DEC-LOGLV-0003-the-configured-level-is-taken-when-the-node-applies-its-logging-configuration.md): the mark compares with the levels the configuration the node last applied gives, and the first copy is taken when the node builds `system_views`, before any command can change a level.
4. [DEC-LOGLV-0004. The logging levels view has no switch and is not held back](decisions/DEC-LOGLV-0004-the-logging-levels-view-has-no-switch.md): the view is on every node from startup, as an exception to PRINCIPLE-003 and the edge of PRINCIPLE-089 for this view only.
5. [DEC-LOGLV-0005. The logging levels view stays at Normal risk](decisions/DEC-LOGLV-0005-the-logging-levels-view-stays-at-normal-risk.md): a wrong row or mark and a node that does not start are named with their tests, and the class stays Normal.
6. [DEC-LOGLV-0006. A read of the logging levels view reads afresh and fails as a server error](decisions/DEC-LOGLV-0006-a-read-of-the-logging-levels-view-reads-afresh-and-fails-as-a-server-error.md): each read lists the levels afresh, a read during a reload fails at once, and a failed read is a server error that the node logs at ERROR.

## 11. Milestones outline

1. **Milestone 1: the view.** The view class, the hook with its delta entry, the unit tests, the documentation and the entries of `NEWS-chronitondb.txt` of section 7.5, in one build item, and one validation item with the end to end tests. It makes every requirement of section 3 testable. The feature has no second milestone, for the reason of section 2.8.

- For the design record: which notice of logback tells the view class that a configuration was applied, read in logback's code, and that it survives the reset before each reload (risk R1).
- For the design record: the view takes its decision that the node's logging library is logback from `LoggingSupportFactory.getLoggingSupport`, as `nodetool getlogginglevels` does, so the two agree on every node (fact 3).
- For the design record: which notices of logback mark the start and the end of a reload, so that FREQ-LOGLV-016 covers the whole window, and how a test holds logback in a reload.
- For the design record: which item holds which test of section 4.1, so that the item that adds the hook leaves no unfinished work reachable.
- For the design record: its `Exceptions` row names PRINCIPLE-003 and PRINCIPLE-089, and it states the exception of decision record DEC-LOGLV-0004 with its reason.
- For the design record: its `Exceptions` row names PRINCIPLE-036, and it states the exception of decision record DEC-LOGLV-0006 with the bound and the log content of section 2.8.

## 12. Prior art

**Apache Cassandra.** Three sources are kept apart: our line, ChronitonDB chronitondb-sandbox at `349c4b53235b`, its base, Apache Cassandra cassandra-5.0 at `76550e931481`, and Apache Cassandra now, which is cassandra-5.0 at `22adc0f21c31`, cassandra-6.0 at `031eb061bd74` and trunk at `afbf83d68d22`. Our line changes none of the files cited below against its base but `SystemViewsKeyspace.java`, to which it adds its views, so each other claim for our line holds for the base at the same line.

No source has a view of logging levels in CQL (fact 12). What Apache Cassandra shows of the levels:

1. `nodetool getlogginglevels`, over JMX, which prints each logger name and its level, with no mark and no configured level (fact 5).
2. The list behind it, which takes each logger with a level of its own or an appender, leaves out a logger someone cleared, and fails, as read in its code, on a logger with an appender and no level of its own (fact 1). That last case is a possible defect of Apache Cassandra in all three sources. It is outside this feature, which does not call that code, and it goes to the maintainers to judge ([PRINCIPLE-004](../../process/principles.md#principle-004)).
3. `nodetool setlogginglevel`, which sets or clears a level, or makes the node load its logging configuration again when given no logger and no level (fact 2).
4. `system_views.system_logs`, which holds log messages and not levels (fact 8).

What Apache Cassandra got right: a level is the logging library's own, under its own names and texts, so `nodetool getlogginglevels` and the logback configuration file read alike. What it lacks: an operator without JMX access sees no level, and nothing says which level someone changed. This feature keeps logback's names and texts and adds the CQL surface and the mark, on the model of the tables of `system_views` that Apache Cassandra already has.

**Other systems.** No other system's documentation was read for this version of the spec, so it names no comparable system.

**Code facts.**

| Fact | Claim | Our line and its base | Apache Cassandra now |
|---|---|---|---|
| 1 | The list of logging levels takes each logger that has a level of its own or an appender, and puts its level as text. For a logger with an appender and no level of its own it calls the text of a null level. It keeps no configured level. | `LogbackLoggingSupport.getLoggingLevels`, `src/java/org/apache/cassandra/utils/logging/LogbackLoggingSupport.java:122`, the put at line 129, ChronitonDB chronitondb-sandbox at `349c4b53235b`, and the same lines in Apache Cassandra cassandra-5.0 at `76550e931481` | Line 123 with the put at line 130 in cassandra-5.0 at `22adc0f21c31`. Line 126 with the put at line 133 in cassandra-6.0 at `031eb061bd74` and trunk at `afbf83d68d22` |
| 2 | Setting a level with no logger and no level resets logback's logger context and loads the configuration again. A blank level clears the logger's own level. Any other level is set on the logger. | `LogbackLoggingSupport.setLoggingLevel`, `src/java/org/apache/cassandra/utils/logging/LogbackLoggingSupport.java:96`, the reset at line 104 and the clear at line 112, ChronitonDB chronitondb-sandbox at `349c4b53235b`, and the same lines in Apache Cassandra cassandra-5.0 at `76550e931481` | Line 97, reset at 105, clear at 113 in cassandra-5.0 at `22adc0f21c31`. Line 100, reset at 108, clear at 116 in cassandra-6.0 at `031eb061bd74` and trunk at `afbf83d68d22` |
| 3 | The node uses its logback support only where SLF4J's logger factory is logback's, and otherwise a fallback. The line ships logback 1.5.18. | `LoggingSupportFactory.getLoggingSupport`, `src/java/org/apache/cassandra/utils/logging/LoggingSupportFactory.java:41`, the check at line 47 and the fallback at line 53. The version in `.build/parent-pom-template.xml`, the `logback-classic` entry. Both ChronitonDB chronitondb-sandbox at `349c4b53235b`, and the same in Apache Cassandra cassandra-5.0 at `76550e931481` | The same lines and version in cassandra-5.0 at `22adc0f21c31`. The same lines of `LoggingSupportFactory` in cassandra-6.0 at `031eb061bd74` and trunk at `afbf83d68d22`, where the version was not read |
| 4 | The fallback lists no levels: it returns an empty map. | `NoOpFallbackLoggingSupport.getLoggingLevels`, `src/java/org/apache/cassandra/utils/logging/NoOpFallbackLoggingSupport.java:43`, ChronitonDB chronitondb-sandbox at `349c4b53235b`, and the same line in Apache Cassandra cassandra-5.0 at `76550e931481` | The same line in cassandra-5.0 at `22adc0f21c31`, cassandra-6.0 at `031eb061bd74` and trunk at `afbf83d68d22` |
| 5 | `nodetool getlogginglevels` prints the map that the MBean of the storage service returns from the list of fact 1. | `GetLoggingLevels.execute`, `src/java/org/apache/cassandra/tools/nodetool/GetLoggingLevels.java:31`, the loop at line 35. `StorageService.getLoggingLevels`, `src/java/org/apache/cassandra/service/StorageService.java:5225`, the call at line 5227. Both ChronitonDB chronitondb-sandbox at `349c4b53235b`, and the same lines in Apache Cassandra cassandra-5.0 at `76550e931481` | The loop at line 35 and the method at line 5220 in cassandra-5.0 at `22adc0f21c31`. The loop at line 34 in cassandra-6.0 at `031eb061bd74` and trunk at `afbf83d68d22`, with the method at line 3481 in cassandra-6.0 and line 3509 in trunk |
| 6 | The shipped logging configuration asks logback to check the file for changes every 60 seconds. | `conf/logback.xml:25`, ChronitonDB chronitondb-sandbox at `349c4b53235b`, and the same line in Apache Cassandra cassandra-5.0 at `76550e931481` | The same line in cassandra-5.0 at `22adc0f21c31`, cassandra-6.0 at `031eb061bd74` and trunk at `afbf83d68d22` |
| 7 | The tables of `system_views` are one fixed list built in a constructor, which on our line imports and adds the line's views. No table of it holds logging levels. The node builds the list when it registers the keyspace during its start, after it starts its JMX server where one is set up. | `SystemViewsKeyspace.SystemViewsKeyspace`, `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java:33`, the imports at lines 23 to 25. `CassandraDaemon.setupVirtualKeyspaces`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:534`, the registration at line 537, called from `CassandraDaemon.setup` at line 291 after `maybeInitJmx` at line 246. All ChronitonDB chronitondb-sandbox at `349c4b53235b`. The base, Apache Cassandra cassandra-5.0 at `76550e931481`, has the same lines of `CassandraDaemon` and no import of the line | `SystemViewsKeyspace.SystemViewsKeyspace` at line 30 in cassandra-5.0 at `22adc0f21c31` and at line 33 in cassandra-6.0 at `031eb061bd74` and trunk at `afbf83d68d22`. `CassandraDaemon.setupVirtualKeyspaces` at line 550 with the registration at 553, called at line 303 after `maybeInitJmx` at 258, in cassandra-5.0 at `22adc0f21c31`. At line 663 with the registration at 666, called at line 343 after `maybeInitJmx` at 273, in cassandra-6.0 at `031eb061bd74` and trunk at `afbf83d68d22` |
| 8 | `system_views.system_logs` holds log messages, with the columns `logger` and `level` among them. | `LogMessagesTable.TABLE_NAME`, `src/java/org/apache/cassandra/db/virtual/LogMessagesTable.java:61`, `LogMessagesTable.LOGGER_COLUMN_NAME` at line 65 and `LogMessagesTable.LEVEL_COLUMN_NAME` at line 67, ChronitonDB chronitondb-sandbox at `349c4b53235b`, and the same lines in Apache Cassandra cassandra-5.0 at `76550e931481` | The same lines in cassandra-5.0 at `22adc0f21c31`. Lines 55, 59 and 61 in cassandra-6.0 at `031eb061bd74` and trunk at `afbf83d68d22` |
| 9 | A read needs no grant only on the resources of `READABLE_SYSTEM_RESOURCES`, which holds the tables of `system_virtual_schema` and no table of `system_views`. | `ClientState.READABLE_SYSTEM_RESOURCES`, `src/java/org/apache/cassandra/service/ClientState.java:72`, built up to line 93, and the check at line 463. ChronitonDB chronitondb-sandbox at `349c4b53235b`, and the same lines in Apache Cassandra cassandra-5.0 at `76550e931481` | The check at line 463 in cassandra-5.0 at `22adc0f21c31`, and at line 498 in cassandra-6.0 at `031eb061bd74` and trunk at `afbf83d68d22` |
| 10 | A statement that names a table the node does not have is refused with `table %s does not exist`. A write to a read only virtual table is refused with `Modification is not supported by table`, and a truncation with `Truncation is not supported by table`. `system_views.thread_pools` is such a read only table. | `Schema.validateTable`, `src/java/org/apache/cassandra/schema/Schema.java:440` for the text. `AbstractVirtualTable.apply`, `src/java/org/apache/cassandra/db/virtual/AbstractVirtualTable.java:128` for the text, and `AbstractVirtualTable.truncate`, line 134 for the text. `ThreadPoolsTable`, `src/java/org/apache/cassandra/db/virtual/ThreadPoolsTable.java:30`, extends `AbstractVirtualTable`. All ChronitonDB chronitondb-sandbox at `349c4b53235b`, and the same lines in Apache Cassandra cassandra-5.0 at `76550e931481` | The two texts of `AbstractVirtualTable` at lines 128 and 134 in cassandra-5.0 at `22adc0f21c31`, and at lines 130 and 136 in cassandra-6.0 at `031eb061bd74` and trunk at `afbf83d68d22`. `Schema.java` was not read there. `ThreadPoolsTable` at line 30 in cassandra-5.0 at `22adc0f21c31`, and no class of that name in `src/java/org/apache/cassandra/db/virtual/` of cassandra-6.0 at `031eb061bd74` or trunk at `afbf83d68d22` |
| 11 | A read of a virtual table is executed on the node that receives it, with no message to another node. A virtual table builds its rows at each read, for a read by key and for a read of a range. | `PartitionRangeReadCommand.VirtualTablePartitionRangeReadCommand.executeLocally`, `src/java/org/apache/cassandra/db/PartitionRangeReadCommand.java:553`. `AbstractVirtualTable.select`, `src/java/org/apache/cassandra/db/virtual/AbstractVirtualTable.java:78` for a key and line 91 for a range. All ChronitonDB chronitondb-sandbox at `349c4b53235b`, and the same lines in Apache Cassandra cassandra-5.0 at `76550e931481` | Not read in cassandra-5.0 at `22adc0f21c31`, cassandra-6.0 at `031eb061bd74` and trunk at `afbf83d68d22` |
| 12 | No virtual table holds logging levels. | The list of fact 7, ChronitonDB chronitondb-sandbox at `349c4b53235b`, and the same list without the line's views in Apache Cassandra cassandra-5.0 at `76550e931481` | In cassandra-5.0 at `22adc0f21c31`, cassandra-6.0 at `031eb061bd74` and trunk at `afbf83d68d22`, the files of `src/java/org/apache/cassandra/db/virtual/` that name logging hold log messages, exceptions, slow queries and settings, judged by a search of that folder for the word |
| 13 | The logback class of Apache Cassandra says in its class comment that the code should use only SLF4J and reach that class only through `LoggingSupportFactory`. Other classes import logback all the same, among them the table `system_views.system_logs` and the appender that feeds it. The interface of that factory gives a filtered map of levels, and no list of loggers and no own level. | The class comment of `LogbackLoggingSupport`, `src/java/org/apache/cassandra/utils/logging/LogbackLoggingSupport.java:44` to line 49. The imports of `LogMessagesTable`, `src/java/org/apache/cassandra/db/virtual/LogMessagesTable.java:31`, of `VirtualTableAppender`, `src/java/org/apache/cassandra/utils/logging/VirtualTableAppender.java:28` and line 29, of `GenerateTokens`, `src/java/org/apache/cassandra/tools/GenerateTokens.java:31` and line 32, and of `LoggingSupport`, `src/java/org/apache/cassandra/utils/logging/LoggingSupport.java:24`. `LoggingSupport.getLoggingLevels` in the same file. All ChronitonDB chronitondb-sandbox at `349c4b53235b`, and the same lines in Apache Cassandra cassandra-5.0 at `76550e931481` | The comment from line 45 and the same imports in cassandra-5.0 at `22adc0f21c31`. The comment from line 47, `LogMessagesTable` at line 35, `GenerateTokens` at lines 39 and 40 and `VirtualTableAppender` at line 28 in cassandra-6.0 at `031eb061bd74` and trunk at `afbf83d68d22` |
| 14 | The MBean of the storage service, through which `nodetool setlogginglevel` sets a level, is registered when the node starts its storage service, which comes after the node builds the tables of `system_views`. | `StorageService.registerMBeans`, `src/java/org/apache/cassandra/service/StorageService.java:560`, called at line 1018 in `StorageService.initServer` of line 967. `CassandraDaemon.setup` calls `initServer` at line 383 of `src/java/org/apache/cassandra/service/CassandraDaemon.java`, after `setupVirtualKeyspaces` at line 291 (fact 7). All ChronitonDB chronitondb-sandbox at `349c4b53235b`, and the same lines in Apache Cassandra cassandra-5.0 at `76550e931481` | `registerMBeans` at line 558, called at line 1019 in `initServer` of line 968, and the call of `initServer` at line 395 after line 303, in cassandra-5.0 at `22adc0f21c31`. In cassandra-6.0 at `031eb061bd74` and trunk at `afbf83d68d22` the call of `initServer` is at line 417 after line 343, and where `registerMBeans` is called was not read |
| 15 | A virtual table lets a read filter on a regular column without `ALLOW FILTERING`, unless the table says otherwise, which the views of the line do not. | `StatementRestrictions.requiresAllowFilteringIfNotSpecified`, `src/java/org/apache/cassandra/cql3/restrictions/StatementRestrictions.java:359`, which returns at line 366 what the table answers. `VirtualTable.allowFilteringImplicitly`, `src/java/org/apache/cassandra/db/virtual/VirtualTable.java:86`, which answers true by default. Both ChronitonDB chronitondb-sandbox at `349c4b53235b`, and the same lines in Apache Cassandra cassandra-5.0 at `76550e931481` | The same lines in cassandra-5.0 at `22adc0f21c31`. In cassandra-6.0 at `031eb061bd74` and trunk at `afbf83d68d22` the method is at line 387 with the test for a regular column at line 394, and `VirtualTable.allowFilteringImplicitly` at line 95 |
| 16 | An exception of a statement that is no request error of Apache Cassandra is returned to the client as a server error, whose message is the text of the exception, its class name followed by its message. For a statement that is not prepared it is logged at ERROR with its stack trace twice: by the code that runs the statement and by the code that builds the error. For a prepared statement it is logged once, by the code that builds the error. A request error is returned and not logged. | `QueryMessage.execute`, `src/java/org/apache/cassandra/transport/messages/QueryMessage.java:102`, the log at line 130, ChronitonDB chronitondb-sandbox at `349c4b53235b`. `ExecuteMessage.execute`, `src/java/org/apache/cassandra/transport/messages/ExecuteMessage.java:131`, the catch at line 205, which logs nothing itself, ChronitonDB chronitondb-sandbox at `349c4b53235b`. `ErrorMessage.fromException`, `src/java/org/apache/cassandra/transport/messages/ErrorMessage.java:437`, which returns a request error unlogged and logs any other exception at line 473, ChronitonDB chronitondb-sandbox at `349c4b53235b`. `ServerError.ServerError`, `src/java/org/apache/cassandra/transport/ServerError.java:28`, which takes the text of the exception at line 30, ChronitonDB chronitondb-sandbox at `349c4b53235b`. The same lines in Apache Cassandra cassandra-5.0 at `76550e931481` | The same lines of the same four files in Apache Cassandra cassandra-5.0 at `22adc0f21c31`. In Apache Cassandra cassandra-6.0 at `031eb061bd74` and trunk at `afbf83d68d22`: `QueryMessage.execute`, `src/java/org/apache/cassandra/transport/messages/QueryMessage.java:103`, the log at line 131. `ExecuteMessage.execute`, `src/java/org/apache/cassandra/transport/messages/ExecuteMessage.java:132`, the catch at line 206. `ErrorMessage.fromException`, `src/java/org/apache/cassandra/transport/messages/ErrorMessage.java:473`, the log at line 509. `ServerError.ServerError`, `src/java/org/apache/cassandra/transport/ServerError.java:28`, the text at line 30 |
| 17 | Apache Cassandra counts each statement a client runs in its CQL metrics, tells the audit log and the full query log of each statement, lists each running request in `system_views.queries`, and copies log events to `system_views.system_logs` through an appender the operator sets up in the logging configuration. The shipped file has that appender commented out. | `QueryProcessor.process`, `src/java/org/apache/cassandra/cql3/QueryProcessor.java:367`, ChronitonDB chronitondb-sandbox at `349c4b53235b`, for a statement that is not prepared. `QueryProcessor.processPrepared`, `src/java/org/apache/cassandra/cql3/QueryProcessor.java:869`, ChronitonDB chronitondb-sandbox at `349c4b53235b`, for a prepared one. `QueryMessage.execute`, `src/java/org/apache/cassandra/transport/messages/QueryMessage.java:118`, ChronitonDB chronitondb-sandbox at `349c4b53235b`, for the notice to the audit log and the full query log. `QueriesTable.data`, `src/java/org/apache/cassandra/db/virtual/QueriesTable.java:72`, ChronitonDB chronitondb-sandbox at `349c4b53235b`. `VirtualTableAppender.append`, `src/java/org/apache/cassandra/utils/logging/VirtualTableAppender.java:57`, ChronitonDB chronitondb-sandbox at `349c4b53235b`. The `CQLLOG` appender, `conf/logback.xml:114`, ChronitonDB chronitondb-sandbox at `349c4b53235b`. The same lines in Apache Cassandra cassandra-5.0 at `76550e931481` | `QueryProcessor.process`, `src/java/org/apache/cassandra/cql3/QueryProcessor.java:362`, `QueryProcessor.processPrepared` at line 864 of that file, `QueryMessage.execute`, `src/java/org/apache/cassandra/transport/messages/QueryMessage.java:118`, `QueriesTable.data`, `src/java/org/apache/cassandra/db/virtual/QueriesTable.java:72`, `VirtualTableAppender.append`, `src/java/org/apache/cassandra/utils/logging/VirtualTableAppender.java:57`, and the `CQLLOG` appender, `conf/logback.xml:114`, all Apache Cassandra cassandra-5.0 at `22adc0f21c31`. In Apache Cassandra cassandra-6.0 at `031eb061bd74` and trunk at `afbf83d68d22`: `QueryProcessor.process` at `src/java/org/apache/cassandra/cql3/QueryProcessor.java:399`, `QueryProcessor.processPrepared` at line 919 in cassandra-6.0 and line 920 in trunk, `QueryMessage.execute` at `src/java/org/apache/cassandra/transport/messages/QueryMessage.java:119`, `QueriesTable.data` at `src/java/org/apache/cassandra/db/virtual/QueriesTable.java:75`, `VirtualTableAppender.append` at `src/java/org/apache/cassandra/utils/logging/VirtualTableAppender.java:47` and the `CQLLOG` appender at `conf/logback.xml:114` |
| 18 | At its start a node prepares again each statement of its table of prepared statements. A statement it cannot prepare, such as one on a table it does not have, is logged at WARN and removed from that table. | `QueryProcessor.preloadPreparedStatements`, `src/java/org/apache/cassandra/cql3/QueryProcessor.java:171`, the WARN line at line 192 and the removal at line 193, ChronitonDB chronitondb-sandbox at `349c4b53235b`. The same lines in Apache Cassandra cassandra-5.0 at `76550e931481` | `QueryProcessor.preloadPreparedStatements`, `src/java/org/apache/cassandra/cql3/QueryProcessor.java:171`, the WARN line at line 192, Apache Cassandra cassandra-5.0 at `22adc0f21c31`. The same method at line 207 with the WARN line at line 228 in Apache Cassandra cassandra-6.0 at `031eb061bd74` and trunk at `afbf83d68d22` |
| 19 | A virtual keyspace builds the metadata of its tables into a map keyed by the table's name, which takes no name twice, so a keyspace with two tables of one name cannot be built. | `VirtualKeyspace.VirtualKeyspace`, `src/java/org/apache/cassandra/db/virtual/VirtualKeyspace.java:36`, which builds the tables at line 41, ChronitonDB chronitondb-sandbox at `349c4b53235b`. `Tables.Tables`, `src/java/org/apache/cassandra/schema/Tables.java:50`, which builds the map of Guava's `ImmutableMap.Builder` at line 52, ChronitonDB chronitondb-sandbox at `349c4b53235b`. `Tables.Builder.add`, `src/java/org/apache/cassandra/schema/Tables.java:226`, which puts each table by name at line 228, ChronitonDB chronitondb-sandbox at `349c4b53235b`. The same lines in Apache Cassandra cassandra-5.0 at `76550e931481`. That the Guava builder refuses a key given twice is Guava's behaviour, not read here, and the guard test of section 4.1 item 5 shows it | The same lines of the same files in Apache Cassandra cassandra-5.0 at `22adc0f21c31`. In Apache Cassandra cassandra-6.0 at `031eb061bd74` and trunk at `afbf83d68d22`: `VirtualKeyspace.VirtualKeyspace`, `src/java/org/apache/cassandra/db/virtual/VirtualKeyspace.java:39`, which builds the tables at line 53, `Tables.Tables`, `src/java/org/apache/cassandra/schema/Tables.java:63`, which builds the map at line 65, and `Tables.Builder.add`, `src/java/org/apache/cassandra/schema/Tables.java:239`, the put at line 241 |

These rules apply to every source:

1. Describe and cite behaviour, published designs, papers, public documentation and code under licences compatible with the Apache License 2.0.
2. Code or text under an incompatible licence, for example the Elastic License, SSPL, BUSL or a proprietary licence, MUST NOT be copied. The behaviour of such a system is taken only from its public documentation. Code under a compatible licence MAY be used only with credit. See [conventions.md](../../process/conventions.md#code-from-elsewhere).
3. Contributors working on the project's behalf MUST NOT search for or read patents for design work. Any patent concern goes to the maintainers.

## Glossary

Not applicable: the glossary is required from Challenging size, and this feature is Normal size. Section 3 defines the terms the requirements use.

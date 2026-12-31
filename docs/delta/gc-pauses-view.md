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

# Delta: GC pauses view in system_views

| Field | Value |
|---|---|
| Title | GC pauses view in system_views |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Current |
| Version | 1 |
| Author | developer: chronitondb-agent |
| Approver | The maintainer who merges the pull request |
| References | The Origin, Bug, Bug-ChronitonDB and Pull requests fields below. |

Revision history, one row for each version:

| Version | Date | Change | Decision record |
|---|---|---|---|
| 1 | 2026-12-31 | First version | None |

Full history in git: [commits of this file](https://github.com/chronitonlabs/chronitondb/commits/chronitondb-sandbox/docs/delta/gc-pauses-view.md)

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
| Description | `SystemViewsKeyspace` adds the table `system_views.jvm_gc_pauses` of ChronitonDB to the tables of `system_views`, and the garbage collection listener `GCInspector` passes the duration of each collection it counts to the interval of that table. |
| Origin | ChronitonDB. |
| Bug | none |
| Bug-ChronitonDB | [#237](https://github.com/chronitonlabs/chronitondb/issues/237) |
| Forwarded | Not needed. It is a feature of ChronitonDB, and features are offered to Apache Cassandra only when the maintainers decide. |
| Added | 2026-12-31 |
| Last-Update | 2026-12-31 |
| Pull requests | `chronitondb-sandbox`: [#240](https://github.com/chronitonlabs/chronitondb/pull/240), not merged yet. |

## What

Two files of Apache Cassandra carry the feature. The code of the feature lives in the classes `GcPauseInterval` and `JvmGcPausesTable` of the package `org.chronitondb.virtual`.

`src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java`: the constructor builds the fixed list of the tables of `system_views`. ChronitonDB adds one line to that list, `.add(new JvmGcPausesTable(VIRTUAL_VIEWS))`, after the line of the data directories view that [data-directories-view.md](data-directories-view.md) records, and one import of `org.chronitondb.virtual.JvmGcPausesTable`. Every table of Apache Cassandra stays in the list as it was.

`src/java/org/apache/cassandra/service/GCInspector.java`: ChronitonDB adds one import of `org.chronitondb.virtual.GcPauseInterval` and one statement as the last statement of the branch of `handleNotification` for a notification of a collection, after the call of `LifecycleTransaction.rescheduleFailedDeletions`:

```java
            GcPauseInterval.instance.add(duration);
```

It passes the same `duration` that the listener added to its own state. The same file carries a refactor that keeps its behaviour, so that the interval uses the listener's own state class, loop and swap:

1. The nested class `GCInspector.State` becomes public, and so do its constructor with no argument and its fields `maxRealTimeElapsed`, `totalRealTimeElapsed`, `count` and `startNanos`. Its other fields, its other constructor and its code stay as they are.
2. The compare and set loop of `handleNotification` moves, unchanged, into the new public static method `GCInspector.addToState(AtomicReference<State> state, double extraElapsed, double extraBytes)`, and `handleNotification` calls `addToState(state, duration, bytes)` in its place.
3. The swap of `getTotalSinceLastCheck` moves into the new public static method `GCInspector.swapState(AtomicReference<State> state, State next)`, which returns `state.getAndSet(next)`, and `getTotalSinceLastCheck` returns `swapState(state, new State())`.

The listener's state, its reset, its MBean, its log lines, its status log and its rescheduled deletions stay as they are and run before the added statement. So `nodetool gcstats` shows what it showed before.

The table shows the garbage collection pauses of the node since the last read of the table. Its reference page is [jvm-gc-pauses.md](../reference/virtual-tables/jvm-gc-pauses.md).

## Why

A table is in `system_views` only when it is in that list, so the table of ChronitonDB needs the first hook. The listener is the one place where the duration of each collection is known, so the interval of the table needs the second. The refactor lets the interval share the listener's logic in place of a copy of it. The rule for such a hook is [PRINCIPLE-010](../process/principles.md#principle-010).

## Area

Virtual tables: `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java`. The list of the tables of `system_views`, which `system_virtual_schema.tables`, `system_virtual_schema.columns` and `DESCRIBE` show, holds one more table.

The garbage collection listener: `src/java/org/apache/cassandra/service/GCInspector.java`. `GCInspector.State`, `GCInspector.addToState` and `GCInspector.swapState` are public, so Java code can call them. The listener does one more compare and set loop at each collection.

## Lines

`chronitondb-sandbox`.

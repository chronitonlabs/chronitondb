---
title: GC pauses view
description: The virtual table system_views.jvm_gc_pauses, its columns, the interval it shows, what counts as a pause, who may read it and the step before moving back.
---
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

# system_views.jvm_gc_pauses

Skeleton of the reference page `docs/reference/virtual-tables/jvm-gc-pauses.md`. The developer fills each placeholder in angle brackets, takes this paragraph out and moves the file to that path in the code pull request. The page is a reference page: facts only, no steps but the one for moving back, no background.

The virtual table `system_views.jvm_gc_pauses` shows the garbage collection pauses of the node that answers the read since the table was last read on that node: how long that interval lasted, how many pauses it held, their total time and the longest of them. It has one row. It is read only, and it is present on every node of a release that has it, whatever the node's configuration. It has no setting.

The table counts the collections that `nodetool gcstats` counts, with the same durations. One collection can be counted by `nodetool gcstats` and not by the table: one whose handling by the listener fails after the listener counted it for `nodetool gcstats`, such as where the status log the listener triggers fails. Each keeps its own interval: a read of the table does not end the interval of `nodetool gcstats`, and a run of `nodetool gcstats` does not end the interval of the table. A node reports its own pauses only, and sends no message to another node to answer.

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Columns](#columns)
- [Example](#example)
- [The interval](#the-interval)
- [What counts as a pause](#what-counts-as-a-pause)
- [Who may read the table](#who-may-read-the-table)
- [Failures](#failures)
- [Nodes without the table](#nodes-without-the-table)
- [Moving back](#moving-back)

## Columns

| Column | Type | Kind | Meaning |
|---|---|---|---|
| `key` | `text` | partition key | The key of the one row, which is `local`. |
| `interval_millis` | `bigint` | regular | How long the interval that the read ended lasted, in milliseconds. |
| `pause_count` | `bigint` | regular | How many pauses the interval held. |
| `total_pause_millis` | `bigint` | regular | The sum of the durations of those pauses, in milliseconds. |
| `max_pause_millis` | `bigint` | regular | The longest of those pauses, in milliseconds, or 0 where the interval held no pause. |

The three pause columns match the columns `Collections`, `Total GC Elapsed (ms)` and `Max GC Elapsed (ms)` of `nodetool gcstats` for the same collections, and `interval_millis` matches `Interval (ms)`.

A read with a key other than `local` returns no row.

## Example

A sample of a read. It shows the shape of the answer: the columns in the order `cqlsh` prints them, and the form of each value. The values differ from node to node and from read to read:

```
cqlsh> SELECT * FROM system_views.jvm_gc_pauses;

 key   | interval_millis   | max_pause_millis   | pause_count   | total_pause_millis
-------+-------------------+--------------------+---------------+--------------------
 local | <interval_millis> | <max_pause_millis> | <pause_count> | <total_pause_millis>
```

Each node shows its own pauses only, and the row does not name the node. A tool sends the read to the node it asks about. A client whose driver picks the node by itself does not know whose row it got.

## The interval

A read that returns the row ends the interval the row shows and starts the next one at the same instant. The next read that returns the row shows the pauses since then.

Every reader of the table shares one interval. Two tools that read the table on the same node each see only the pauses since the other's last read, and a person who reads it with `cqlsh` takes the pauses out of the interval of a tool that polls it. A tool that needs every pause is the one reader of the table on that node.

A read whose filter on a column leaves the row out still ends the interval. For example `SELECT * FROM system_views.jvm_gc_pauses WHERE pause_count > 10` returns no row where the interval held 10 pauses or fewer, and those pauses are shown to no reader.

Any other read that builds the row ends the interval too, also where it shows none of its counts, for example `SELECT COUNT(*) FROM system_views.jvm_gc_pauses`, `SELECT key FROM system_views.jvm_gc_pauses` and a read with a condition on `key` other than equality or `IN`, such as `SELECT * FROM system_views.jvm_gc_pauses WHERE key > 'm'`, which returns no row.

A read that does not reach the row ends nothing: a read of another key, and the later pages of a statement that a client fetches over more than one page. So a statement returns the row once, and ends the interval once, at any page size.

The interval ends when the node builds the row, and not when the client receives it. Where the answer does not reach the client, for example after a timeout of the client or a closed connection, the interval it showed is gone.

The first interval starts while the node starts, when the node builds the table, which comes before the node registers its garbage collection listener. So the first row after a start leaves out the collections the node made before it registered the listener, while `interval_millis` includes that time. For a collector that the listener treats as partly concurrent, the time of those collections is not lost: the next paragraph says how it comes back in that collector's first pause after the start, which can fall in the first row or in a later one.

After a start, the first collection of each collector that the listener treats as partly concurrent can show as one pause that collector's whole collection time since the JVM started, as `nodetool gcstats` counts it. That collection can fall in any interval, not only the first: a collector such as `G1 Old Generation` may first collect long after the start, and the interval that holds that collection shows the inflated pause.

A restart of the node discards the interval that was open and starts a new one.

## What counts as a pause

A pause is a collection that the node's garbage collection listener counts, with the duration it gives that collection. These are the collections and durations of `nodetool gcstats`:

1. For a collector that the listener treats as stopping the application for the whole collection, such as `G1 Young Generation`, the duration is that of the collection as the JVM reports it.
2. For a collector that the listener treats as partly concurrent, such as `G1 Old Generation` and every collector it does not know, among them `ZGC Cycles` and `Shenandoah Cycles`, the duration is the growth of the collector's collection time since its last collection. On ZGC and Shenandoah the table so counts concurrent cycles as pauses, as `nodetool gcstats` does.
3. On ZGC and Shenandoah the JVM of the line reports two collectors, one for the cycles and one for the pauses, such as `ZGC Cycles` and `ZGC Pauses`, and the listener counts both. So the time the application stopped inside a cycle is counted twice, once in the cycle and once as a pause, as in `nodetool gcstats`.

Where the node could not start its garbage collection listener, it logs `Unable to start GCInspector (currently only supported on the Sun JVM)` at WARN when it starts. The listener may have been added to some collectors before the failure: the table then counts the collections of those collectors only, as `nodetool gcstats` does where it answers. Where it was added to none, the table shows 0 pauses for every interval, as on a node with no pause, and that log line tells the two apart.

A node started with the system property `org.apache.cassandra.disable_mbean_registration` set to true shows 0 pauses for every interval, and it logs no WARN line that starts with `Unable to start GCInspector` at its start. A node started without the system property `cassandra-foreground`, which `bin/cassandra -f` sets, closes its standard error at the end of its start, so after that no stack trace shows on its standard error. On a node started with that property set, as `bin/cassandra -f` starts it, the JVM writes the stack trace of a `java.lang.NullPointerException` thrown in `org.apache.cassandra.service.GCInspector.handleNotification` to the standard error of the node's process for each collection the JVM notifies to the listener, which goes wherever the command that started the node sent it. Its listener knows no collector, so it counts no collection, and `nodetool gcstats` fails on such a node.

## Who may read the table

The table follows the permission check that every table of `system_views` has. On a node whose authorizer requires no authorization, which is the default, every client may read the table. On a node whose authorizer requires authorization, a superuser may read it. Another role needs `SELECT` on the table, on all tables of the keyspace `system_views` (`GRANT SELECT ON ALL TABLES IN KEYSPACE system_views TO <role>`), or on that keyspace. A grant of `SELECT` on all keyspaces does not let a role read it, and nor does a grant on another table of `system_views`. A role that may read the table can end its interval, as the section on the interval says. An `INSERT`, an `UPDATE` or a `DELETE` on the table is refused with `Modification is not supported by table system_views.jvm_gc_pauses`, and `TRUNCATE` with `Truncation is not supported by table system_views.jvm_gc_pauses`.

The row holds four numbers about the node's collections and no user data.

## Failures

Each failure, and what the table shows or the client gets. The table adds no log line of its own, so where the node logs something, it is what Apache Cassandra® logs for that case on any node.

| Failure | What the table shows or the client gets | What the node logs |
|---|---|---|
| A read on a node without the table, such as a node of an earlier release during a rolling upgrade | The refusal `table jvm_gc_pauses does not exist`, see [Nodes without the table](#nodes-without-the-table) | What it logs for a read of any table it does not have |
| An `INSERT`, an `UPDATE`, a `DELETE` or a `TRUNCATE` on the table | The refusal `Modification is not supported by table system_views.jvm_gc_pauses` or `Truncation is not supported by table system_views.jvm_gc_pauses`, see [Who may read the table](#who-may-read-the-table) | What it logs for that refusal on any read only virtual table |
| A read by a role that may not read the table | Apache Cassandra's unauthorized error, see [Who may read the table](#who-may-read-the-table) | What it logs for that refusal on any table |
| The node could not start its garbage collection listener | The collections of the collectors the listener was added to before the failure, which can be none, see [What counts as a pause](#what-counts-as-a-pause) | `Unable to start GCInspector (currently only supported on the Sun JVM)` at WARN, once, when it starts |
| The node runs with the system property `org.apache.cassandra.disable_mbean_registration` set to true | 0 pauses for every interval, see [What counts as a pause](#what-counts-as-a-pause) | No WARN line that starts with `Unable to start GCInspector` at the start. On a node started with the system property `cassandra-foreground` set, as `bin/cassandra -f` starts it, a stack trace of a `java.lang.NullPointerException` in `GCInspector.handleNotification` on standard error when a collection is notified. On a node started without it, no stack trace on standard error after its start |
| The listener's handling of a collection fails after it counted the collection for `nodetool gcstats` | A row without that collection, while `nodetool gcstats` counts it, see the top of this page | What the failing step logs |
| The answer of a read does not reach the client, such as after a timeout of the client or a closed connection | Nothing, and the interval that read ended is gone, see [The interval](#the-interval) | Nothing of the table's own |
| The node is down | Nothing, as for any statement sent to a node that is down | Nothing of the table's own |
| The node restarts | A new interval, which leaves out the pauses of the interval that was open, see [The interval](#the-interval) | Nothing of the table's own |

## Nodes without the table

A node of a release without the table, such as a node of an earlier release of the line or of Apache Cassandra 5.0, refuses a read of it with `table jvm_gc_pauses does not exist`, as it refuses a read of any table it does not have. During a rolling upgrade a client sees the row or the refusal by the node its driver sends the statement to. The tables that list what a node holds, such as `system_virtual_schema.tables`, differ in the same way.

A node without the table also refuses a `GRANT` or a `REVOKE` that names it, with `Resource <table system_views.jvm_gc_pauses> doesn't exist`.

## Moving back

Moving back to an earlier release or to Apache Cassandra needs one step for this table, and only where a grant names it. The table leaves no file, no schema row and no setting behind.

**The step.** Before the last node that has the table moves back, an operator lists the grants that name the table and, for each role the listing shows, revokes every permission on the table. The operator MUST send both statements as a superuser, to a node that has the table (REQ-PAUSE-025). A role that is not a superuser can list the grants of every role only with `DESCRIBE` on all roles, and revoke only with `AUTHORIZE` and each revoked permission on the table:

1. List the grants of every role on the table:

   ```
   LIST ALL PERMISSIONS ON system_views.jvm_gc_pauses NORECURSIVE;
   ```

2. For each role the listing shows, revoke every permission:

   ```
   REVOKE ALL PERMISSIONS ON system_views.jvm_gc_pauses FROM <role>;
   ```

3. Run the listing of step 1 again. It shows no row once every grant on the table is revoked.

Once no node has the table, no node accepts a `REVOKE` that names it. A node without the table refuses the `REVOKE` of step 2 with `Resource <table system_views.jvm_gc_pauses> doesn't exist`, and the listing of step 1 with `<table system_views.jvm_gc_pauses> doesn't exist`. So the step is done before the last node that has the table moves back. A grant on the keyspace `system_views`, on all tables of that keyspace or on all keyspaces names no table of this feature and needs no step.

**A grant left behind.** A grant that the operator did not revoke stays as a row of the auth tables. Nothing removes it by itself. Such a row does this on a node without the table:

1. It gives its role nothing. A permission check reads only the row of the resource a statement names, and no statement on such a node can name the table.
2. `LIST ALL PERMISSIONS` and `LIST ALL PERMISSIONS OF <role>` still list it.
3. The warm-up of the permissions cache at the start of a node, which runs only where the setting `auth_cache_warming_enabled` is on, reads it and goes on.
4. It gives its role its permissions on the table again when a node gets the table back.

It is removed by `DROP ROLE` of its role, which removes every grant row of the role, or by a `REVOKE` on a node that has the table.

**A prepared statement on the table.** A node without the table removes it at its start: for each such statement that the preload of prepared statements reaches, it logs one WARN line that starts with `Prepared statement recreation error, removing statement` and removes the statement.

What a grant left behind and a prepared statement do was read in the code of three commits: ChronitonDB `chronitondb-sandbox` at `f32d07feee`, its base, Apache Cassandra `cassandra-5.0` at `76550e9314`, and Apache Cassandra `cassandra-5.0` at `22adc0f21c`. None of the three commits is a release. This page says what they do for the code of those three commits, and for no other code. An operator who moves back to an earlier release of the line or to a release of Apache Cassandra has the step above and no statement on a grant left behind.

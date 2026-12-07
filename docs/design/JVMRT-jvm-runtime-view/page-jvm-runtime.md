---
title: JVM runtime view
description: The virtual table system_views.jvm_runtime, its columns, who may read it, what a failed read answers, and the step before moving back.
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

# system_views.jvm_runtime

Skeleton of the reference page `docs/reference/virtual-tables/jvm-runtime.md`. The developer writes that page from this skeleton in the code pull request, as a new file at that path: the page fills each placeholder in angle brackets and leaves this paragraph out. The skeleton stays next to the design record and changes only with that record. The page is a reference page: facts only, no steps but the one for moving back, no background. Its links to the page of the memory pools view are written from this directory, and the developer writes them from that path.

The virtual table `system_views.jvm_runtime` shows when the JVM of the node that answers the read started and how long it has run. It has one row. It is read only, and it is present on every node of a release that has it, whatever the node's configuration. It has no setting.

The table holds the values of the moment of the read. They are the values that the JVM's own MBean `java.lang:type=Runtime` shows over JMX as `StartTime` and `Uptime`, and the column `uptime_millis` holds in milliseconds the value that `nodetool info` prints in seconds as `Uptime (seconds)`. A node reports its own JVM only, and sends no message to another node to answer.

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Columns](#columns)
- [Example](#example)
- [One statement and its reads](#one-statement-and-its-reads)
- [Who may read the table](#who-may-read-the-table)
- [When a read fails](#when-a-read-fails)
- [Nodes without the table](#nodes-without-the-table)
- [Moving back](#moving-back)

## Columns

| Column | Type | Kind | Meaning |
|---|---|---|---|
| `key` | `text` | partition key | The key of the one row, which is `local`. |
| `started_at` | `timestamp` | regular | The approximate time when the JVM of the node started. |
| `uptime_millis` | `bigint` | regular | How long the JVM of the node has run, in milliseconds. |

The meanings of the two values are those that the Java SE documentation of `java.lang.management.RuntimeMXBean` gives for `getStartTime` and `getUptime`.

Three things follow from where the values come from:

1. **The start is the start of the JVM.** A node serves requests some time after its JVM starts, so `started_at` lies before the moment the node began to serve requests.
2. **A restart of the node gives a new `started_at`, and `uptime_millis` starts again from zero.** The new `started_at` is the start of the new JVM by the node's clock, so it is later than the one before only where that clock was not set back between the two starts. A restart of gossip on a running node changes neither value.
3. **The two values need not add up to the time of the read.** `started_at` is a time of the node's clock at the start of the JVM. The Java SE documentation does not say that the two values share a clock, so `started_at` plus `uptime_millis` is not promised to be the time of the read, for example after the node's clock was set while the JVM ran.

A read with a key other than `local` returns no row.

A statement can carry a condition on any column of the table, with no `ALLOW FILTERING`. It returns the row only where the row meets every condition: `SELECT * FROM system_views.jvm_runtime WHERE uptime_millis < 0` returns no row.

## Example

A sample of a read. It shows the shape of the answer: the columns in the order `cqlsh` prints them, and the form of each value. The values differ from node to node and from read to read:

```
cqlsh> SELECT * FROM system_views.jvm_runtime;

 key   | started_at                      | uptime_millis
-------+---------------------------------+---------------
 local | <started_at as cqlsh prints it> | <uptime_millis>
```

A tool that follows a rolling restart reads the table on each node before the restart and again after it. A node whose JVM has restarted shows a `started_at` that differs from the one it showed before. That is the check, and it compares no clock of the node with the clock of the tool. `uptime_millis` is no such check: it starts again from zero at a restart, so it is smaller than before only where the old JVM had run longer at the earlier read than the new JVM has run at the later one:

```
SELECT started_at, uptime_millis FROM system_views.jvm_runtime;
```

Each node shows its own JVM only, and the row does not name the node. A tool sends the read to the node it asks about. A client whose driver picks the node by itself does not know whose row it got. No statement on one node lists the start time of every node.

## One statement and its reads

A read is one run of the code that builds the row. A read of all rows or of the key `local` asks the JVM for both values afresh, and the table keeps nothing from one read to the next. It asks once for each value, also where a condition of the statement then leaves the row out. A read of another key asks the JVM nothing.

One statement can be answered from more than one read, for example a statement whose rows a client fetches over more than one page. A page that comes back full does not end a statement, so `SELECT * FROM system_views.jvm_runtime`, a statement with no `LIMIT`, is two reads where a client fetches it with a page size of 1: the page that returns the row, and the page after it, which returns nothing. The table has one row, so such a statement still returns the row once, with the values of the read that returned it. The [page of the memory pools view](../../reference/virtual-tables/jvm-memory-pools.md#one-statement-and-its-reads) lists the cases in which one statement is more than one read, which hold for this table too, since both tables answer a read through the same code of Apache Cassandra®.

## Who may read the table

The table follows the permission check that every table of `system_views` has. On a node whose authorizer requires no authorization, which is the default, every client may read the table, as it may read every table. On a node whose authorizer requires authorization, a superuser may read it. Another role needs `SELECT` on the table or on the keyspace `system_views`. A grant of `SELECT` on all keyspaces does not let a role read it, since such a grant reaches no table of a system keyspace, and nor does a grant on another table of `system_views`. An `INSERT`, an `UPDATE` or a `DELETE` on the table, sent by a role that may modify it, is refused with `Modification is not supported by table system_views.jvm_runtime`, and `TRUNCATE` with `Truncation is not supported by table system_views.jvm_runtime`. Apache Cassandra refuses the other forms of a write to a virtual table, such as a conditional write, with texts of its own.

The row holds two values of the node's JVM and no user data.

## When a read fails

The table catches nothing that a call to the JVM throws while a read builds the row. What was thrown goes to the node's own handling of a failed request, which this table does not change. No case is known in which a JVM makes one of the two calls throw.

Each failure of a read, for a statement that a client sends, where no cause of what was thrown is an out of memory error:

| Failure | What the client gets | What the node logs |
|---|---|---|
| A call to the JVM throws an exception | A server error whose message is the class name and the message of the exception, in the form that Java's `toString` gives | The exception at ERROR, each time with its stack trace: in two log entries for a statement that the client sends as text, as `cqlsh` does, and in one for a prepared statement |
| A call to the JVM throws an error of the JVM that is no out of memory error | A server error of the same form as for an exception | The error once with its stack trace, at ERROR, or at DEBUG where the address of the client lies in a subnet that the setting `client_error_reporting_exclusions` lists |

Each entry is logged for a request of a client that fails, so a tool that polls the table adds ERROR entries to the log while the fault lasts. The entries hold what was thrown and no user data.

An out of memory error during a read of the table goes to the node's own handling of an out of memory error, as on any request.

A statement that the node refuses is no failed read. [Who may read the table](#who-may-read-the-table) gives the refusals of a statement with no grant and of a write, and [Nodes without the table](#nodes-without-the-table) the refusals of a node that does not have the table.

A failed read of this table goes to the same handling of a failed request as a failed read of `system_views.jvm_memory_pools`, which the [page of the memory pools view](../../reference/virtual-tables/jvm-memory-pools.md#when-a-read-fails) gives for that table.

What the node answers and logs was read in the code of two commits: ChronitonDB™ `chronitondb-sandbox` at `8f17d144ac` and its base, Apache Cassandra `cassandra-5.0` at `76550e9314`. Neither commit is a release. This page says what the node answers and logs for the code of those two commits, and for no other code. A release is cut from another commit, so it is other code, and so is another release of Apache Cassandra.

## Nodes without the table

A node of a release without the table, such as a node of an earlier release of the line or of Apache Cassandra 5.0, refuses a read of it with `table jvm_runtime does not exist`, as it refuses a read of any table it does not have. During a rolling upgrade a client sees the row or the refusal by the node its driver sends the statement to. Until every node has the table, a client that needs it sends the read to a node that has it. The tables that list what a node holds, such as `system_virtual_schema.tables`, differ in the same way: each node lists what it holds.

A node without the table also refuses a `GRANT` or a `REVOKE` that names it, with `Resource <table system_views.jvm_runtime> doesn't exist`.

What a node without the table answers was read in the code of three commits and one release: ChronitonDB `chronitondb-sandbox` at `8f17d144ac`, its base, Apache Cassandra `cassandra-5.0` at `76550e9314`, Apache Cassandra `cassandra-5.0` at `40eeff3127`, and the release Apache Cassandra 5.0.9. The refusal of a read and the refusal of a `REVOKE` are tested on nodes of Apache Cassandra 5.0.9. The refusal of a `GRANT` is not tested there. This page says what such a node answers for that code, and for no other code. An earlier release of the line is cut from another commit, so it is other code, and so is another release of Apache Cassandra.

## Moving back

Moving back to an earlier release or to Apache Cassandra needs one step for this table, and only where a grant names it. The table leaves no file, no schema row and no setting behind.

**The step.** Before the last node that has the table moves back, an operator lists the grants that name the table and revokes every permission of each. The operator MUST send both statements as a superuser, to a node that has the table (REQ-JVMRT-022):

1. List the grants of every role on the table:

   ```
   LIST ALL PERMISSIONS ON system_views.jvm_runtime NORECURSIVE;
   ```

2. For each role the listing shows, revoke every permission:

   ```
   REVOKE ALL PERMISSIONS ON system_views.jvm_runtime FROM <role>;
   ```

3. Run the listing of step 1 again. It shows no row for a role whose permissions were revoked, and no row at all once every grant on the table is revoked.

Once no node has the table, no node accepts a `REVOKE` that names it. A grant on the keyspace `system_views` or on all keyspaces names no table of this feature and needs no step.

**A grant left behind.** A grant that the operator did not revoke stays as a row of the auth tables. On nodes of Apache Cassandra 5.0.9, the release this is tested on, a node without the table still starts, its roles still log in, and a listing of the role's permissions shows the row. This page says that for that release, and for no other code. What such a row does in the code is what the [page of the memory pools view](../../reference/virtual-tables/jvm-memory-pools.md#moving-back) says of a grant left behind on that table, for the code that page names. The row is removed by `DROP ROLE` of its role, or by a `REVOKE` on a node that has the table.

**A node whose authorizer keeps no grants.** The step cannot be taken on a node whose authorizer is `AllowAllAuthorizer`, which is the default. Such a node refuses the listing of step 1, with `LIST PERMISSIONS operation is not supported by AllowAllAuthorizer` for a client that is logged in, and it makes no grant and revokes none. A grant on the table is in the auth tables of such a cluster only where it was made while the nodes ran an authorizer that keeps grants, such as `CassandraAuthorizer`, and their authorizer was changed afterwards. That grant has no effect while `AllowAllAuthorizer` is set, and `DROP ROLE` of its role does not remove it there. It is in effect again once the nodes run the earlier authorizer again. An operator who wants it gone takes the step while a node that has the table runs that authorizer. This was read in the code of two commits: ChronitonDB `chronitondb-sandbox` at `8f17d144ac` and its base, Apache Cassandra `cassandra-5.0` at `76550e9314`. It is not tested. This page says it for that code, and for no other code.

**A prepared statement on the table.** It needs no step. A node keeps the statements that clients prepared on it and prepares each again when it starts. A node without the table cannot prepare a statement on the table again: at its start it logs one WARN for each such statement that it reaches, which starts with `Prepared statement recreation error, removing statement` and holds the text of the statement, and it keeps that statement no longer. It does not reach every statement in one case: it stops early, with one WARN that starts with `Detected prepared statement cache filling up during preload`, once the statements it has prepared again are together larger than 1.1 times the size of its prepared statement cache. A statement on the table that it has not reached by then gets no WARN at that start, and the node still keeps it. This was read in the code of three commits and one release: ChronitonDB `chronitondb-sandbox` at `8f17d144ac`, its base, Apache Cassandra `cassandra-5.0` at `76550e9314`, Apache Cassandra `cassandra-5.0` at `40eeff3127`, and the release Apache Cassandra 5.0.9. It is not tested. This page says it for that code, and for no other code.

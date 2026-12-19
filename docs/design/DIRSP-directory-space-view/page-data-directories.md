---
title: Data directories view
description: The virtual table system_views.data_directories, its rows, who may read it, what a failed read answers and logs, and the step before moving back.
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

# system_views.data_directories

Skeleton of the reference page `docs/reference/virtual-tables/data-directories.md`. The page has no placeholder for the developer to fill, and each text in angle brackets stays as it stands: `<role>` in the `REVOKE` statement of the step, which an operator replaces with the name of a role, `<path>` in the text of a failed read, which stands for the path of a data directory, and `<table system_views.data_directories>` in the text of a refusal, which is the text of Apache Cassandra. The developer keeps the block with the title and the description at the head of the file, takes the two requirement ids out of the line of the step for moving back, which a page at that path does not carry, takes this paragraph out and moves the file to that path in the code pull request. The page is a reference page: facts only, no steps but the one for moving back, no background. Its links to the page of the memory pools view are written from this directory, and the developer writes them from that path.

The virtual table `system_views.data_directories` shows the data directories of the node that answers the read, and for each the size of the file system it is on and the space of that file system that the node can write. It is read only, and it is present on every node of a release that has it, whatever the node's configuration. It has no setting.

A data directory is a directory in which a node keeps the data files of its tables. The table asks the file system of each data directory at each read and keeps nothing. A node reports its own directories only, and sends no message to another node to answer.

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Columns](#columns)
- [Rows](#rows)
- [Example](#example)
- [One statement and its reads](#one-statement-and-its-reads)
- [One read at a time](#one-read-at-a-time)
- [Who may read the table](#who-may-read-the-table)
- [When a read fails](#when-a-read-fails)
- [Nodes without the table](#nodes-without-the-table)
- [Moving back](#moving-back)
- [Known limitations](#known-limitations)

## Columns

| Column | Type | Kind | Meaning |
|---|---|---|---|
| `path` | `text` | partition key | The data directory, as the configuration of the node gives it. |
| `total_bytes` | `bigint` | regular | The size, in bytes, of the file system that the directory is on. |
| `free_bytes` | `bigint` | regular | The space, in bytes, of that file system that the node can write. |

Five things follow from what the columns mean:

1. **The values are those of the moment of the read.** The table keeps nothing between two reads. The two values of one row are read one after the other, so they are not of one instant.
2. **`free_bytes` is the space that the file system gives as usable by the node.** On Linux it is the space that `df` prints as available for the directory. It is a reading and no promise: other programs write to the same file system, and a write can still fail.
3. **The node's own count of room is lower.** The setting `min_free_space_per_drive` is not taken off `free_bytes`. The node counts as room for new sstables what `free_bytes` shows less that setting, 50 MiB by default, so a node can refuse a compaction for want of room while the table still shows that much space.
4. **The rows are not to be added up.** Two data directories on one file system show the same values, each the whole of that file system.
5. **A size above 9223372036854775807 bytes shows as 9223372036854775807.** That is the largest value of a `bigint`.

## Rows

The table has one row for each data directory of the node: each directory of `data_file_directories` in `cassandra.yaml` and, where it is set, the directory of `local_system_data_file_directory`. The rows come in the order of their paths. The directories of the commit log, the hints, the saved caches and the change data capture log have no row.

The `path` of a row is the directory as the configuration of the node gives it: the entry of `data_file_directories` or of `local_system_data_file_directory`, with one separator between two names and none at its end, so `/data1/` shows as `/data1`. A relative entry stays relative, and it is relative to the working directory of the node. No link in it is resolved, and a part `.` or `..` stays as it is written. So it can differ from the path that `nodetool datapaths` and the JMX attribute `AllDataFileLocations` show for the same directory, which are absolute and have their links resolved. A directory that the configuration names twice, such as once by a relative and once by an absolute path, has a row for each entry, and both rows show the same values.

The directories of a node do not change while it runs, so every read of a running node gives the same paths.

The node asks the file system of each directory for the directory itself. A data directory that does not exist, or that the operating system cannot reach, fails the read, as [When a read fails](#when-a-read-fails) says. The table never shows the values of another file system in its place.

A statement returns no row for a key that is the path of no data directory. The node never gives a key to a file system: it compares the key with the paths of its data directories, byte for byte, so `/data1/` is no key of the row `/data1`. The node asks no file system for a key that is the path of no data directory. Apache Cassandra® refuses the empty text as a key with `Key may not be empty`, as it does for every table.

## Example

A sample of a read, on a node with the two data directories `/data1` and `/data2`, each on a file system of its own. It shows the shape of the answer: the columns in the order `cqlsh` prints them, and the form of each value. The values differ from node to node and from read to read:

```
cqlsh> SELECT * FROM system_views.data_directories;

 path   | free_bytes   | total_bytes
--------+--------------+--------------
 /data1 | 214748364800 | 536870912000
 /data2 | 322122547200 | 536870912000
```

A read of the free space of every directory names the column:

```
SELECT path, free_bytes FROM system_views.data_directories;
```

Each node shows its own directories only, and a row does not name the node. A tool that compares the nodes of a cluster sends the read to each node in turn. A client whose driver picks the node by itself does not know whose rows it got. No statement on one node lists the directories of every node.

## One statement and its reads

A read is one run of the code that builds the rows. Every read asks the file system of every data directory afresh, a read that names one directory too.

One statement can be answered from more than one read, for example a statement that names several directories or a statement whose rows a client fetches over more than one page. Each read gives the values of its own moment, so the rows of one statement can come from different moments. The [page of the memory pools view](../../reference/virtual-tables/jvm-memory-pools.md#one-statement-and-its-reads) lists the cases in which one statement is more than one read, which hold for this table too, since both tables answer a read through the same code of Apache Cassandra.

This table differs from that page in one case. A statement that names directories by their paths makes one read for each key that is the path of a data directory, and none for another key: such a key starts no read. So the keys of one statement make at most as many reads as the node has data directories, however many keys the statement names.

## One read at a time

A node builds the rows of one read of the table at a time. A read that starts while an earlier read still builds its rows is refused at once, with the overloaded error of Apache Cassandra, whose message is `Cannot read system_views.data_directories: an earlier read of the table still runs on this node`, and the node asks no file system for it. So of two reads that a node gets at the same moment, one is refused, and a client that gets the refusal sends the read again. The reads of one statement never refuse each other, since they run one after the other.

A key that is the path of no data directory starts no read. So the node answers it with no row while another read of the table runs too, and such a key never makes the node refuse the read of another client.

The overloaded error is the error with which Apache Cassandra answers a request that it sheds. Here it says that the table is busy with one read, and not that the node is under load.

A driver can answer that error by sending the statement to another node, and the client then gets the rows of that other node, with nothing in them that says so. Version 3.29.0 of the Python driver does so by default, whatever the statement. A client that needs the rows of one node binds its statement to that node, so that its driver has no other node to send it to. `cqlsh` reads only the node it is connected to.

The node writes no entry at WARN or at ERROR to its log for a refused read of a statement that a client sends. The node keeps no count of the reads of the table that it refuses: no metric and no column of a table shows their number. The error that the refused client gets is the one signal of a refusal. Where the audit log is on, it records a refused read as it records every statement that fails.

The limit is there for a file system that does not answer. A read asks the operating system, and waits for as long as the file system takes to answer. While a read of the table waits on a file system that does not answer, such as a network file system whose server is gone, the node refuses every read of the table, and the read that waits holds one request thread of the node and no more. The limit is one read and has no setting.

## Who may read the table

The table follows the permission check that every table of `system_views` has. On a node whose authorizer requires no authorization, which is the default, every client may read the table, as it may read every table. On a node whose authorizer requires authorization, a superuser may read it. Another role needs `SELECT` on the table or on the keyspace `system_views`. A grant of `SELECT` on all keyspaces does not let a role read it, since such a grant reaches no table of a system keyspace, and nor does a grant on another table of `system_views`. The node refuses a read by a role that has neither grant with the unauthorized error of Apache Cassandra, which names the role, the permission `SELECT` and the table. An `INSERT`, an `UPDATE` or a `DELETE` on the table, sent by a role that may modify it, is refused with `Modification is not supported by table system_views.data_directories`, and `TRUNCATE` with `Truncation is not supported by table system_views.data_directories`. Apache Cassandra refuses the other forms of a write to a virtual table, such as a conditional write, with texts of its own.

The rows hold where the node keeps its data and how large and how full the file systems under it are, and no user data. A role that may read `system_views` can already read the paths, as the rows `data_file_directories` and `local_system_data_file_directory` of `system_views.settings`.

## When a read fails

A read fails where the file system of a data directory cannot be read: where the node cannot look that file system up for the directory itself, as for a directory that does not exist, or cannot get a size from it. The read then returns no row, the rows of the other directories among them, and the table never shows 0 or another value in the place of a size it could not read. A `free_bytes` of 0 is a file system that has no space left for the node. A statement that names another data directory by its path fails too, since its read asks every data directory. A key that is the path of no data directory still returns no row, since it starts no read.

Each failure of a read, for a statement that a client sends, where no cause of what was thrown is an out of memory error:

| Failure | What the client gets | What the node logs |
|---|---|---|
| The file system of a data directory cannot be read | A server error with the message `java.lang.RuntimeException: Cannot read the space of data directory <path>: <error>`, with the path of that directory and the error of the operating system as Java gives it | The exception at ERROR, each time with its stack trace: in two log entries for a statement that the client sends as text, as `cqlsh` does, and in one for a prepared statement |
| Another call that builds the rows throws an exception | A server error whose message is the class name and the message of the exception, in the form that Java's `toString` gives | The exception at ERROR, in the same number of entries |
| A call that builds the rows throws an error of the JVM that is no out of memory error | A server error of the same form as for an exception | The error once with its stack trace, at ERROR, or at DEBUG where the address of the client lies in a subnet that the setting `client_error_reporting_exclusions` lists |

Each entry is logged for a request of a client that fails, so a tool that polls the table adds ERROR entries to the log while a fault lasts. The entries hold what was thrown, with the path of the directory, and no user data.

A driver can do more with a server error than hand it to the client. Version 3.12.1 of the Java driver closes the connection that carried the statement. The other statements that the client has in flight on that connection then fail with a connection error, or go to another node where the client marked them idempotent. Where that connection was the last one that the client had open to the node, the driver takes the node for down until it has reached the node again. The driver does so for a server error of any statement on any table. So a client that reads the table with that driver reads it through a session of its own, built from a `Cluster` object of its own, and a failed read then reaches no other statement of the client. No other version of that driver was read for this.

The disk failure policy of the node does not act on a failed read of this table, whatever `disk_failure_policy` is set to. The table reads no data file, and the error of a failed read is none of the errors on which that policy acts. No other rule by which a node stops itself acts on it either: the error is a plain error of Java with no cause.

An out of memory error during a read of the table goes to the node's own handling of an out of memory error, as on any request.

What the node answers and logs was read in the code of two commits: ChronitonDB™ `chronitondb-sandbox` at `df179a4e1f` and its base, Apache Cassandra `cassandra-5.0` at `76550e9314`. Neither commit is a release. This page says what the node answers and logs for the code of those two commits, and for no other code.

A statement that the node refuses is no failed read. [One read at a time](#one-read-at-a-time) gives the refusal of a statement whose read starts while an earlier read still runs, which the node does not log, [Who may read the table](#who-may-read-the-table) gives the refusals of a statement with no grant and of a write, and [Nodes without the table](#nodes-without-the-table) the refusals of a node that does not have the table.

## Nodes without the table

A node of a release without the table refuses a read of it, as it refuses a read of any table it does not have. A node of Apache Cassandra 5.0.9 refuses it with `table data_directories does not exist`. During a rolling upgrade a client sees the rows or the refusal by the node its driver sends the statement to. A node without the table refuses to prepare a statement on it with the same text, so a statement that a driver sends to such a node to be prepared meets the refusal too. Until every node has the table, a client that needs it sends the read to a node that has it. The tables that list what a node holds, such as `system_virtual_schema.tables`, differ in the same way: each node lists what it holds.

A node without the table also refuses a `GRANT` or a `REVOKE` that names it. A node of Apache Cassandra 5.0.9 refuses a `REVOKE` that a superuser sends and that names a role that exists with `Resource <table system_views.data_directories> doesn't exist`. The node tests two things before it looks for the table. It tests first that the sender may revoke, so a sender who is no superuser and lacks the permission to revoke gets the unauthorized error of Apache Cassandra. It tests next that the role exists, so a statement that names a role that does not exist is refused for that.

What a node without the table answers was read in the code of two commits and one release: ChronitonDB `chronitondb-sandbox` at `df179a4e1f`, its base, Apache Cassandra `cassandra-5.0` at `76550e9314`, and the release Apache Cassandra 5.0.9. The refusal of a read, sent as text and sent to be prepared, and the refusal of a `REVOKE` are tested on nodes of Apache Cassandra 5.0.9. The refusal of a `GRANT` is not tested there. This page says what such a node answers for that code, and for no other code. An earlier release of the line is cut from another commit, so it is other code, and so is another release of Apache Cassandra.

## Moving back

Moving back to an earlier release or to Apache Cassandra needs one step for this table, and only where a grant names it. The table leaves no file, no schema row and no setting behind. The data directories and the settings that name them are those of Apache Cassandra and stay as they are.

**The step.** Before the last node that has the table moves back, an operator lists the grants that name the table and revokes every permission of each. The operator MUST send both statements as a superuser, to a node that has the table (REQ-DIRSP-028, REQ-DIRSP-029):

1. List the grants of every role on the table:

   ```
   LIST ALL PERMISSIONS ON system_views.data_directories NORECURSIVE;
   ```

2. For each role the listing shows, revoke every permission:

   ```
   REVOKE ALL PERMISSIONS ON system_views.data_directories FROM <role>;
   ```

3. Run the listing of step 1 again. It shows no row for a role whose permissions were revoked, and no row at all once every grant on the table is revoked.

Once no node has the table, no node accepts a `REVOKE` that names it. A grant on the keyspace `system_views` or on all keyspaces names no table of this feature and needs no step.

**A grant left behind.** A grant that the operator did not revoke stays as a row of the auth tables, and so does one given after the operator ran the listing, on a node that still had the table. On a node that has the table nothing refuses a grant on it, and nothing removes a grant by itself. On nodes of Apache Cassandra 5.0.9, the release this is tested on, a node without the table still starts, its roles still log in, and a listing of the role's permissions shows the row. A row left behind gives its role its permissions on the table again once a node has the table again, with no new grant, since a grant is stored under the name of its table. That is tested on a node that runs this release again after Apache Cassandra 5.0.9. This page says all of that for that release, and for no other code. What such a row does in the code is what the [page of the memory pools view](../../reference/virtual-tables/jvm-memory-pools.md#moving-back) says of a grant left behind on that table, for the code that page names. The row is removed by `DROP ROLE` of its role, or by a `REVOKE` on a node that has the table.

**A prepared statement on the table.** It needs no step. A node keeps the statements that clients prepared on it and prepares each again when it starts. A node without the table cannot prepare a statement on the table again: at its start a node of Apache Cassandra 5.0.9 logs one WARN for each such statement that the preload of that start reaches, which starts with `Prepared statement recreation error, removing statement` and holds the text of the statement, and it keeps that statement no longer. The WARN and the removal are tested on nodes of Apache Cassandra 5.0.9. This page says it for that code, and for no other code.

## Known limitations

1. The commit log, the hints, the saved caches and the change data capture log have no row.
2. The table shows the space of the file system, and not how much of it the node's own files take.
3. One directory whose file system cannot be read fails the read of every row, a read that names another directory by its path too.
4. One read builds the rows at a time on a node, so of two reads that a node gets at the same moment, one is refused.
5. A read waits for as long as a file system takes to answer. On a node whose data directory lies on a file system that does not answer, a read of the table does not return until it does, it holds one request thread of the node, and the node refuses every other read of the table for that time. Where the file system never answers, that lasts until the node starts again.
6. The node keeps no count of the refused reads, and its log shows nothing of a refused read of a statement that a client sends. An operator learns of refusals from the clients that were refused.
7. A driver can answer the error of a refused read by sending the statement to another node, so a client that does not bind its statement to one node can get the rows of another node in the place of a refusal ([One read at a time](#one-read-at-a-time)).

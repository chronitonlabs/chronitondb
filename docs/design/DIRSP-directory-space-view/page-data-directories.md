---
title: Data directories view
description: The virtual table system_views.data_directories, its rows and columns, who may read it, what a failed read answers and logs, and the step before moving back.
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
- [Who may read the table](#who-may-read-the-table)
- [When a read fails](#when-a-read-fails)
- [Nodes without the table](#nodes-without-the-table)
- [Moving back](#moving-back)
- [Known limitations](#known-limitations)

## Columns

| Column | Type | Kind | Meaning |
|---|---|---|---|
| `path` | `text` | partition key | The absolute path of the data directory. |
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

The `path` of a row is the path of the configuration as it stands where that path is absolute, and that path after the working directory of the node where it is relative. No link in it is resolved. So it can differ from the path that `nodetool datapaths` and the JMX attribute `AllDataFileLocations` show for the same directory, which have their links resolved. A directory that the configuration names twice, by two texts that give one absolute path, has one row.

The directories of a node do not change while it runs, so every read of a running node gives the same paths.

A data directory that does not exist shows the two values of the file system of its nearest ancestor that exists. That is the file system on which the node would create the directory again.

A read with a key that is the path of no row returns no row, and the node asks no file system for such a key. Apache Cassandra® refuses the empty text as a key with `Key may not be empty`, as it does for every table.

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

## Who may read the table

The table follows the permission check that every table of `system_views` has. On a node whose authorizer requires no authorization, which is the default, every client may read the table, as it may read every table. On a node whose authorizer requires authorization, a superuser may read it. Another role needs `SELECT` on the table or on the keyspace `system_views`. A grant of `SELECT` on all keyspaces does not let a role read it, since such a grant reaches no table of a system keyspace, and nor does a grant on another table of `system_views`. The node refuses a read by a role that has neither grant with the unauthorized error of Apache Cassandra, which names the role, the permission `SELECT` and the table. An `INSERT`, an `UPDATE` or a `DELETE` on the table, sent by a role that may modify it, is refused with `Modification is not supported by table system_views.data_directories`, and `TRUNCATE` with `Truncation is not supported by table system_views.data_directories`. Apache Cassandra refuses the other forms of a write to a virtual table, such as a conditional write, with texts of its own.

The rows hold where the node keeps its data and how large and how full the file systems under it are, and no user data. A role that may read `system_views` can already read the paths, as the rows `data_file_directories` and `local_system_data_file_directory` of `system_views.settings`.

## When a read fails

A read fails where the file system of a data directory cannot be read: where the node cannot look that file system up or cannot get a size from it. The read then returns no row, the rows of the other directories among them, and the table never shows 0 or another value in the place of a size it could not read. A `free_bytes` of 0 is a file system that has no space left for the node.

Each failure of a read, for a statement that a client sends, where no cause of what was thrown is an out of memory error:

| Failure | What the client gets | What the node logs |
|---|---|---|
| The file system of a data directory cannot be read | A server error with the message `java.io.UncheckedIOException: Cannot read the space of data directory <path>`, with the path of that directory | The exception at ERROR, each time with its stack trace and with the error of the operating system as its cause: in two log entries for a statement that the client sends as text, as `cqlsh` does, and in one for a prepared statement |
| Another call that builds the rows throws an exception | A server error whose message is the class name and the message of the exception, in the form that Java's `toString` gives | The exception at ERROR, in the same number of entries |
| A call that builds the rows throws an error of the JVM that is no out of memory error | A server error of the same form as for an exception | The error once with its stack trace, at ERROR, or at DEBUG where the address of the client lies in a subnet that the setting `client_error_reporting_exclusions` lists |

Each entry is logged for a request of a client that fails, so a tool that polls the table adds ERROR entries to the log while a fault lasts. The entries hold what was thrown, with the path of the directory, and no user data.

The disk failure policy of the node does not act on a failed read of this table, whatever `disk_failure_policy` is set to. The table reads no data file, and the error of a failed read is none of the errors on which that policy acts.

One state of the node is not the table's own: where the JVM has no file handle left, the error of the operating system can carry the text `Too many open files`, and the node then stops, as it does for any request that meets that state.

An out of memory error during a read of the table goes to the node's own handling of an out of memory error, as on any request.

What the node answers and logs was read in the code of two commits: ChronitonDB™ `chronitondb-sandbox` at `df179a4e1f` and its base, Apache Cassandra `cassandra-5.0` at `76550e9314`. Neither commit is a release. This page says what the node answers and logs for the code of those two commits, and for no other code.

A statement that the node refuses is no failed read. [Who may read the table](#who-may-read-the-table) gives the refusals of a statement with no grant and of a write, and [Nodes without the table](#nodes-without-the-table) the refusals of a node that does not have the table.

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

**A prepared statement on the table.** It needs no step. A node keeps the statements that clients prepared on it and prepares each again when it starts. A node without the table cannot prepare a statement on the table again: at its start a node of Apache Cassandra 5.0.9 logs one WARN for each such statement that it reaches, which starts with `Prepared statement recreation error, removing statement` and holds the text of the statement, and it keeps that statement no longer. It does not reach every statement in one case: it stops early, with one WARN that starts with `Detected prepared statement cache filling up during preload`, once the statements it has prepared again are together larger than 1.1 times the size of its prepared statement cache. That size is the one the setting `prepared_statements_cache_size` gives, or the one the node works out where the setting has no value. A statement on the table that it has not reached by then gets no WARN at that start, and the node still keeps it. The WARN and the removal are tested on nodes of Apache Cassandra 5.0.9. The early stop was read in the code of ChronitonDB `chronitondb-sandbox` at `df179a4e1f`, of its base, Apache Cassandra `cassandra-5.0` at `76550e9314`, and of the release Apache Cassandra 5.0.9, and is not tested. This page says it for that code, and for no other code.

## Known limitations

1. The commit log, the hints, the saved caches and the change data capture log have no row.
2. The table shows the space of the file system, and not how much of it the node's own files take.
3. One directory whose file system cannot be read fails the read of every row.
4. A read waits for as long as a file system takes to answer. On a node whose data directory lies on a file system that does not answer, such as a network file system whose server is gone, a read of the table does not return until it does, and each such read holds one request thread of the node.

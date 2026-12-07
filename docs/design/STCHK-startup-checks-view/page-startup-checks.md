---
title: Startup checks view
description: The virtual table system_views.startup_checks, its rows and columns, who may read it, what a failed read answers and logs, and the step before moving back.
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

# system_views.startup_checks

Skeleton of the reference page `docs/reference/virtual-tables/startup-checks.md`. The page has no placeholder for the developer to fill, and each text in angle brackets stays as it stands: `<role>` in the `REVOKE` statement of the step, which an operator replaces with the name of a role, and `<table system_views.startup_checks>` in the text of a refusal, which is the text of Apache Cassandra. The developer checks each line of the list of the checks that always run against the code, keeps the block with the title and the description at the head of the file, takes the two requirement ids out of the line of the step for moving back, which a page at that path does not carry, takes this paragraph out and moves the file to that path in the code pull request. The page is a reference page: facts only, no steps but the one for moving back, no background. Its links to the page of the memory pools view are written from this directory, and the developer writes them from that path.

The virtual table `system_views.startup_checks` shows the startup checks that an operator can switch on the node that answers the read, and for each whether the node acts on it. It is read only, and it is present on every node of a release that has it, whatever the node's configuration. It has no setting.

A startup check is a test that a node makes when it starts, before it serves requests. An operator switches four of them under `startup_checks` in `cassandra.yaml`, and three of those four can also be switched by a system property given to the node when it starts. The table shows the outcome of both: whether each of those checks makes its test on this node. A node reports its own checks only, and sends no message to another node to answer.

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Columns](#columns)
- [Rows](#rows)
- [Checks that always run](#checks-that-always-run)
- [Example](#example)
- [One statement and its reads](#one-statement-and-its-reads)
- [Who may read the table](#who-may-read-the-table)
- [When a read fails](#when-a-read-fails)
- [Nodes without the table](#nodes-without-the-table)
- [Moving back](#moving-back)

## Columns

| Column | Type | Kind | Meaning |
|---|---|---|---|
| `name` | `text` | partition key | The name of the check, which is its key under `startup_checks` in `cassandra.yaml`. |
| `enabled` | `boolean` | regular | Whether the check makes its test when this node starts. |

Three things follow from what `enabled` means:

1. **It is the state the node acts on, not the value of the file.** A system property that replaces the value of the file is counted, and so is the default of a check that the file does not name. The row `startup_checks` of `system_views.settings` shows an entry only for a check that the file names, and no system property changes it, so the two can differ.
2. **It says that the check makes its test, not what the test found.** A check that is enabled and finds a fault stops the start of the node, so a node that answers a read has passed every enabled check that can stop a start. The data centre check and the rack check compare only where the node has stored a value, so a node that starts for the first time passes both.
3. **It is worked out at each read.** The table keeps nothing between two reads. Nothing an operator can do on a running node changes what a check acted on, so a read shows the state of the last start of the node.

## Rows

The table has one row for each check that an operator can switch. A read with a key that is the name of no row returns no row. Apache Cassandra® refuses the empty text as a key with `Key may not be empty`, as it does for every table.

| `name` | The check | How `enabled` comes about |
|---|---|---|
| `check_data_resurrection` | Stops a start after the node was down for longer than `gc_grace_seconds` of a table. | The key `enabled` of its entry in the file. False where the file does not give it. |
| `check_dc` | Stops a start where the data centre of the node's snitch differs from the one the node stored. | Where the system property `cassandra.ignore_dc` is present: true unless its value is `true`. Otherwise the key `enabled` of its entry in the file, and true where the file does not give it. |
| `check_filesystem_ownership` | Stops a start where the ownership files in the directories of the node do not match. | Where the system property `cassandra.enable_fs_ownership_check` is present: true exactly when its value is `true`. Otherwise the key `enabled` of its entry in the file, and false where the file does not give it. |
| `check_rack` | Stops a start where the rack of the node's snitch differs from the one the node stored. | Where the system property `cassandra.ignore_rack` is present: true unless its value is `true`. Otherwise the key `enabled` of its entry in the file, and true where the file does not give it. |

A value of `true` counts in any case of letters, and any other value of a system property counts as not `true`, the empty value among them. So a node started with `-Dcassandra.ignore_dc`, with no value, makes its data centre check whatever the file says, and the table shows `check_dc` as true. A node started with `-Dcassandra.enable_fs_ownership_check`, with no value, makes no ownership check whatever the file says, and the table shows `check_filesystem_ownership` as false. An entry in the file whose key `enabled` has no value counts as false.

The table shows no other option of a check, such as the ownership token or the heartbeat file. The row `startup_checks` of `system_views.settings` shows those that the file names.

## Checks that always run

A node runs these checks at every start. They have no entry under `startup_checks`, so nothing in that section of `cassandra.yaml` turns one off, and they have no row in the table. A node of this release runs 15 of them:

1. The check for the Linux kernel bug 1057843 on the paths that the node writes with direct I/O.
2. The check that the jemalloc library is loaded.
3. The check that the native library of lz4 loads.
4. The check that the clock of the system shows 12 July 2008 (UTC) or a later time, the day that the code takes for the first open source release of Cassandra.
5. The check of the JMX ports.
6. The check for a deprecated JMX property.
7. The check of the JVM and of its options.
8. The check that the native library of the node was set up.
9. The start of the Sigar library, which reads the limits of the system.
10. The check of the setting `vm.max_map_count` of the system.
11. The check of the read ahead setting of the devices that hold the data directories.
12. The check that the directories of the node exist and can be written.
13. The check that the sstables on disk have a format that the node reads.
14. The check of the state of the system keyspace.
15. The check for auth tables of an old version.

A check that always runs can still pass over its test by a condition of its own. Three of them make their test on Linux only: the check for the kernel bug, the check of `vm.max_map_count` and the check of the read ahead setting. The check for the kernel bug also makes no test on a node that was started with the system property `cassandra.ignore_kernel_bug_1057843_check` set to `true`. The check of `vm.max_map_count` also makes no test on a node on which the access mode of the data files and the access mode of the index files are both `standard`, as on a node whose setting `disk_access_mode` is `standard`.

What each of them writes to the log or refuses is in the log of the node at its start.

## Example

A sample of a read, on a node whose `cassandra.yaml` names no check and that was started with `-Dcassandra.ignore_rack=true`. It shows the shape of the answer: the columns and the rows in the order `cqlsh` prints them, and the form of each value. The values differ from node to node:

```
cqlsh> SELECT * FROM system_views.startup_checks;

 name                       | enabled
----------------------------+---------
 check_data_resurrection    |   False
 check_dc                   |    True
 check_filesystem_ownership |   False
 check_rack                 |   False
```

A read of one check names it:

```
SELECT enabled FROM system_views.startup_checks WHERE name = 'check_dc';
```

Each node shows its own checks only, and a row does not name the node. A tool that compares the nodes of a cluster sends the read to each node in turn. A client whose driver picks the node by itself does not know whose rows it got. No statement on one node lists the checks of every node.

## One statement and its reads

A read is one run of the code that builds the rows. Every read builds the row of every check afresh, a read that names one check too.

One statement can be answered from more than one read, for example a statement that names several checks or a statement whose rows a client fetches over more than one page. The rows do not change while a node runs, so every read of one statement gives the same rows. The [page of the memory pools view](../../reference/virtual-tables/jvm-memory-pools.md#one-statement-and-its-reads) lists the cases in which one statement is more than one read, which hold for this table too, since both tables answer a read through the same code of Apache Cassandra.

## Who may read the table

The table follows the permission check that every table of `system_views` has. On a node whose authorizer requires no authorization, which is the default, every client may read the table, as it may read every table. On a node whose authorizer requires authorization, a superuser may read it. Another role needs `SELECT` on the table or on the keyspace `system_views`. A grant of `SELECT` on all keyspaces does not let a role read it, since such a grant reaches no table of a system keyspace, and nor does a grant on another table of `system_views`. The node refuses a read by a role that has neither grant with the unauthorized error of Apache Cassandra, which names the role, the permission `SELECT` and the table. An `INSERT`, an `UPDATE` or a `DELETE` on the table, sent by a role that may modify it, is refused with `Modification is not supported by table system_views.startup_checks`, and `TRUNCATE` with `Truncation is not supported by table system_views.startup_checks`. Apache Cassandra refuses the other forms of a write to a virtual table, such as a conditional write, with texts of its own.

The rows hold which checks the node acts on and no user data. A role that may read `system_views` can already read what they are worked out from: the entries of the file in `system_views.settings`, and the system properties in `system_views.system_properties`.

## When a read fails

The table catches nothing that is thrown while a read builds the rows. What was thrown goes to the node's own handling of a failed request, which this table does not change, and the read returns no row. No case is known in which a read of this table fails on a node.

Each failure of a read, for a statement that a client sends, where no cause of what was thrown is an out of memory error:

| Failure | What the client gets | What the node logs |
|---|---|---|
| A call that builds the rows throws an exception | A server error whose message is the class name and the message of the exception, in the form that Java's `toString` gives | The exception at ERROR, each time with its stack trace: in two log entries for a statement that the client sends as text, as `cqlsh` does, and in one for a prepared statement |
| A call that builds the rows throws an error of the JVM that is no out of memory error | A server error of the same form as for an exception | The error once with its stack trace, at ERROR, or at DEBUG where the address of the client lies in a subnet that the setting `client_error_reporting_exclusions` lists |

Each entry is logged for a request of a client that fails, so a tool that polls the table adds ERROR entries to the log while a fault lasts. The entries hold what was thrown and no user data.

An out of memory error during a read of the table goes to the node's own handling of an out of memory error, as on any request.

A failed read of this table goes to the same handling of a failed request as a failed read of `system_views.jvm_memory_pools`, which the [page of the memory pools view](../../reference/virtual-tables/jvm-memory-pools.md#when-a-read-fails) gives for that table.

What the node answers and logs was read in the code of two commits: ChronitonDB™ `chronitondb-sandbox` at `b2a7c9e5d5` and its base, Apache Cassandra `cassandra-5.0` at `76550e9314`. Neither commit is a release. This page says what the node answers and logs for the code of those two commits, and for no other code.

A statement that the node refuses is no failed read. [Who may read the table](#who-may-read-the-table) gives the refusals of a statement with no grant and of a write, and [Nodes without the table](#nodes-without-the-table) the refusals of a node that does not have the table.

## Nodes without the table

A node of a release without the table refuses a read of it, as it refuses a read of any table it does not have. A node of Apache Cassandra 5.0.9 refuses it with `table startup_checks does not exist`. During a rolling upgrade a client sees the rows or the refusal by the node its driver sends the statement to. A node without the table refuses to prepare a statement on it with the same text, so a statement that a driver sends to such a node to be prepared meets the refusal too. Until every node has the table, a client that needs it sends the read to a node that has it. The tables that list what a node holds, such as `system_virtual_schema.tables`, differ in the same way: each node lists what it holds.

A node without the table also refuses a `GRANT` or a `REVOKE` that names it. A node of Apache Cassandra 5.0.9 refuses a `REVOKE` that a superuser sends and that names a role that exists with `Resource <table system_views.startup_checks> doesn't exist`. The node tests two things before it looks for the table. It tests first that the sender may revoke, so a sender who is no superuser and lacks the permission to revoke gets the unauthorized error of Apache Cassandra. It tests next that the role exists, so a statement that names a role that does not exist is refused for that.

What a node without the table answers was read in the code of three commits and one release: ChronitonDB `chronitondb-sandbox` at `b2a7c9e5d5`, its base, Apache Cassandra `cassandra-5.0` at `76550e9314`, Apache Cassandra `cassandra-5.0` at `8b14f118b1`, and the release Apache Cassandra 5.0.9. The refusal of a read, sent as text and sent to be prepared, and the refusal of a `REVOKE` are tested on nodes of Apache Cassandra 5.0.9. The refusal of a `GRANT` is not tested there. The refusal to prepare a statement, and the two things a node tests before it looks for the table, were not read in Apache Cassandra `cassandra-5.0` at `8b14f118b1`. This page says what such a node answers for that code, and for no other code. An earlier release of the line is cut from another commit, so it is other code, and so is another release of Apache Cassandra.

## Moving back

Moving back to an earlier release or to Apache Cassandra needs one step for this table, and only where a grant names it. The table leaves no file, no schema row and no setting behind. The `startup_checks` of `cassandra.yaml` and the system properties are those of Apache Cassandra and stay as they are.

**The step.** Before the last node that has the table moves back, an operator lists the grants that name the table and revokes every permission of each. The operator MUST send both statements as a superuser, to a node that has the table (REQ-STCHK-025, REQ-STCHK-031):

1. List the grants of every role on the table:

   ```
   LIST ALL PERMISSIONS ON system_views.startup_checks NORECURSIVE;
   ```

2. For each role the listing shows, revoke every permission:

   ```
   REVOKE ALL PERMISSIONS ON system_views.startup_checks FROM <role>;
   ```

3. Run the listing of step 1 again. It shows no row for a role whose permissions were revoked, and no row at all once every grant on the table is revoked.

Once no node has the table, no node accepts a `REVOKE` that names it. A grant on the keyspace `system_views` or on all keyspaces names no table of this feature and needs no step.

**A grant left behind.** A grant that the operator did not revoke stays as a row of the auth tables, and so does one given after the operator ran the listing, on a node that still had the table. On a node that has the table nothing refuses a grant on it, and nothing removes a grant by itself. On nodes of Apache Cassandra 5.0.9, the release this is tested on, a node without the table still starts, its roles still log in, and a listing of the role's permissions shows the row. A row left behind gives its role its permissions on the table again once a node has the table again, with no new grant, since a grant is stored under the name of its table. That is tested on a node that runs this release again after Apache Cassandra 5.0.9. This page says all of that for that release, and for no other code. What such a row does in the code is what the [page of the memory pools view](../../reference/virtual-tables/jvm-memory-pools.md#moving-back) says of a grant left behind on that table, for the code that page names. The row is removed by `DROP ROLE` of its role, or by a `REVOKE` on a node that has the table.

**A prepared statement on the table.** It needs no step. A node keeps the statements that clients prepared on it and prepares each again when it starts. A node without the table cannot prepare a statement on the table again: at its start a node of Apache Cassandra 5.0.9 logs one WARN for each such statement that it reaches, which starts with `Prepared statement recreation error, removing statement` and holds the text of the statement, and it keeps that statement no longer. It does not reach every statement in one case: it stops early, with one WARN that starts with `Detected prepared statement cache filling up during preload`, once the statements it has prepared again are together larger than 1.1 times the size of its prepared statement cache. That size is the one the setting `prepared_statements_cache_size` gives, or the one the node works out where the setting has no value. A statement on the table that it has not reached by then gets no WARN at that start, and the node still keeps it. The WARN and the removal are tested on nodes of Apache Cassandra 5.0.9. The early stop was read in the code of ChronitonDB `chronitondb-sandbox` at `b2a7c9e5d5`, of its base, Apache Cassandra `cassandra-5.0` at `76550e9314`, and of the release Apache Cassandra 5.0.9, and is not tested. This page says it for that code, and for no other code.

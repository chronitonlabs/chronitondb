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

# DEC-DIRSP-0008. A key that names no data directory asks no file system

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-16 |
| Deciders | The maintainers |
| References | Issue #219, the [design record](../design-record.md), [DEC-DIRSP-0001](DEC-DIRSP-0001-the-data-directories-table-lists-the-data-directories-with-the-space-the-node-can-write.md), [DEC-DIRSP-0004](DEC-DIRSP-0004-one-read-of-the-data-directories-table-builds-its-rows-at-a-time.md), [DEC-DIRSP-0006](DEC-DIRSP-0006-a-refused-read-of-the-data-directories-table-gets-the-overloaded-error.md), [PRINCIPLE-042](../../../process/principles.md#principle-042), [PRINCIPLE-043](../../../process/principles.md#principle-043), [PRINCIPLE-054](../../../process/principles.md#principle-054), [PRINCIPLE-057](../../../process/principles.md#principle-057), [PRINCIPLE-059](../../../process/principles.md#principle-059) |
| Areas | observability, storage |
| Supersedes | None |

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Context and problem statement](#context-and-problem-statement)
- [Considered options](#considered-options)
- [Decision outcome](#decision-outcome)
  - [Consequences](#consequences)
- [More information](#more-information)

## Context and problem statement

The table `system_views.data_directories` has the partition key `path` ([DEC-DIRSP-0001](DEC-DIRSP-0001-the-data-directories-table-lists-the-data-directories-with-the-space-the-node-can-write.md)), so a statement can read it by keys, as `WHERE path = '/data1'` or `WHERE path IN (...)` does. A table class that only builds all its rows answers each key of a statement by building every row and taking the row of the key from them. For this table, building every row asks the file system of every data directory. So a statement with N keys would ask every file system N times, whatever the keys are, and the list of a client would size the work of the node. One read builds the rows at a time ([DEC-DIRSP-0004](DEC-DIRSP-0004-one-read-of-the-data-directories-table-builds-its-rows-at-a-time.md)), so the reads of other clients would be refused for as long as those reads run.

[PRINCIPLE-043](../../../process/principles.md#principle-043) asks that every input of a client has a bound that is checked before the expensive step it protects. What a read by key asks the file systems for changes what a client gets where a file system cannot be read, and what it gets while another read runs, so it is a choice that a client sees ([PRINCIPLE-057](../../../process/principles.md#principle-057)).

The facts were read in ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. Each file of Apache Cassandra that is named here is the same in the base of the line, Apache Cassandra cassandra-5.0 at `76550e931481`, and, but for `Config.java`, in Apache Cassandra cassandra-5.0 at `8580124b50ac`. Facts 1 to 3 say what Apache Cassandra cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703` show. The code of facts 4 to 6 was not read on those two branches.

1. A virtual table has two methods that give its rows. `AbstractVirtualTable.data`, with no argument, gives all rows. The form that takes a key, `AbstractVirtualTable.data`, `src/java/org/apache/cassandra/db/virtual/AbstractVirtualTable.java:72`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, may give the rows of that key alone, and gives all rows unless a table class overrides it. A read by key calls that form: `AbstractVirtualTable.select`, at line 78 of the same file, at line 80, and takes the row of the key from what it returns. Apache Cassandra cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703` have the same two methods, the form by key at line 74 and its call at line 82 of that file.
2. A statement that names several keys runs one command for each key, one after the other, and each command calls the form by key once: `SinglePartitionReadCommand.VirtualTableGroup.execute`, `src/java/org/apache/cassandra/db/SinglePartitionReadCommand.java:1326`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, at lines 1331 and 1332. Apache Cassandra cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703` have the same code at line 1454 of that file, at lines 1459 and 1460.
3. The settings table of Apache Cassandra overrides the form by key and builds the row of the key alone: `SettingsTable.data`, `src/java/org/apache/cassandra/db/virtual/SettingsTable.java:76`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. Apache Cassandra cassandra-6.0 at `0ef2b5294a12` and trunk at `3445acb75703` have the same override at line 77 of that file. The two tables of the line, the memory pools table and the garbage collectors table, do not override it.
4. The keys of a statement are a sorted set, which holds no key twice: `PartitionKeySingleRestrictionSet.values`, `src/java/org/apache/cassandra/cql3/restrictions/PartitionKeySingleRestrictionSet.java:88`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, takes them from `MultiCBuilder.build`, `src/java/org/apache/cassandra/db/MultiCBuilder.java:173`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, which returns a `NavigableSet`.
5. Apache Cassandra has a guardrail on the number of keys of a `SELECT`: `SelectStatement.getSliceCommands`, `src/java/org/apache/cassandra/cql3/statements/SelectStatement.java:713`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, checks it at line 722. It is off unless an operator sets it: `Config.partition_keys_in_select_fail_threshold`, `src/java/org/apache/cassandra/config/Config.java:881`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, is -1. Apache Cassandra cassandra-5.0 has the same value now: `Config.partition_keys_in_select_fail_threshold`, `src/java/org/apache/cassandra/config/Config.java:884`, Apache Cassandra cassandra-5.0 at `8580124b50ac`, is -1 too.
6. A row of the table is kept under the bytes of its `path` as text: `SimpleDataSet.row`, `src/java/org/apache/cassandra/db/virtual/SimpleDataSet.java:69`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, makes the key of a row in `SimpleDataSet.makeDecoratedKey`, at line 100 of the same file. The data directories of a node are held in memory, and listing them asks no file system.

## Considered options

1. A key that is the path of no data directory returns no row and asks no file system. A key that is the path of one builds every row, as a read of all rows does.
2. A read by key asks only the file system of the directory that the key names.
3. No change. Every key of a statement builds every row, and the design record names an exception to PRINCIPLE-043.

## Decision outcome

Chosen option: "A key that is the path of no data directory returns no row and asks no file system", because it bounds what a client's list of keys can make the node ask its file systems, before any of them is asked ([PRINCIPLE-043](../../../process/principles.md#principle-043)), with one comparison in memory, and keeps one way to build the rows ([PRINCIPLE-054](../../../process/principles.md#principle-054)).

1. The table compares each key of a statement with the paths of the data directories of the node, in memory, before anything else.
2. A key that is the path of no data directory returns no row. The table asks no file system for anything in answering it, and such a key starts no read.
3. Because such a key starts no read, it is never refused for another read: it returns no row while an earlier read of the table still builds its rows too.
4. A key that is the path of a data directory starts a read that builds every row, as a read of all rows does. So one data directory whose file system cannot be read still fails that read ([DEC-DIRSP-0001](DEC-DIRSP-0001-the-data-directories-table-lists-the-data-directories-with-the-space-the-node-can-write.md)), and that read is refused while an earlier read still builds its rows ([DEC-DIRSP-0004](DEC-DIRSP-0004-one-read-of-the-data-directories-table-builds-its-rows-at-a-time.md), [DEC-DIRSP-0006](DEC-DIRSP-0006-a-refused-read-of-the-data-directories-table-gets-the-overloaded-error.md)).
5. So the keys of one statement start at most one read for each data directory of the node, and the configuration of the node sets that number. No statement fails for the number of its keys, because the bound cannot be passed.
6. The table uses the method that Apache Cassandra gives a table class for a read by key, `AbstractVirtualTable.data` with a key, as the settings table does.
7. No key of a client is given to a file system ([PRINCIPLE-042](../../../process/principles.md#principle-042)).

### Consequences

- Good: a client's list of keys does not size the work that the node asks of its file systems. A statement with 1,000 keys that are paths of no data directory asks no file system.
- Good: such a statement holds the limit of one read for no time, so it refuses no read of another client.
- Good: every row is still built in one way, so the two sizes of a row mean the same in a read of all rows and in a read by key.
- Good: it follows a table of Apache Cassandra, the settings table, in the method it uses ([PRINCIPLE-059](../../../process/principles.md#principle-059)).
- Bad: the table class differs from the two tables of the line, which answer a key by building every row.
- Bad: a read by the key of one directory still asks the file system of every data directory, so a statement that names each of D directories asks each file system D times.
- Bad: while a file system cannot be read, a key that is the path of no data directory returns no row and a key that is the path of one fails, so what a client gets depends on its key.
- Bad: what still grows with a list of keys is work in memory: what Apache Cassandra does for each key of a `SELECT`, and one comparison of each key with each path. The guardrail of Apache Cassandra on the keys of a `SELECT`, which is off by default, is the bound of that.

## More information

- The [design record](../design-record.md): section 1 for the mechanism, section 10 for the bound, and problem 12 of its section on where problems could occur.
- Option 2 was put out because it gives the table a second way to build a row, with requirements and tests of its own, and because a directory that can be read would then stay readable by key while another fails, which changes a consequence of [DEC-DIRSP-0001](DEC-DIRSP-0001-the-data-directories-table-lists-the-data-directories-with-the-space-the-node-can-write.md).
- Option 3 was put out because the one bound of a statement's keys would then be the guardrail of Apache Cassandra, which an operator has to set.
- Whether Apache Kafka, the closest comparable system, lets a client name a directory in its request for the log directories of a broker was not read.

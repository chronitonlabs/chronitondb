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

# DEC-DIRSP-0001. The data directories table lists the data directories with the space the node can write

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-16 |
| Deciders | The maintainers |
| References | Issue #219, the [design record](../design-record.md), [PRINCIPLE-030](../../../process/principles.md#principle-030), [PRINCIPLE-054](../../../process/principles.md#principle-054), [PRINCIPLE-057](../../../process/principles.md#principle-057), [PRINCIPLE-059](../../../process/principles.md#principle-059), [PRINCIPLE-082](../../../process/principles.md#principle-082), [PRINCIPLE-087](../../../process/principles.md#principle-087) |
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

Issue #219 asks that an operator can see from CQL each data directory a node uses, with its total and free space. Apache Cassandra shows no space of a directory in CQL, over JMX or in nodetool, so the item adds a surface. Three things about it are choices that an operator sees ([PRINCIPLE-057](../../../process/principles.md#principle-057)): which directories have a row, which space counts as free, and what a read does when a file system cannot be read.

The facts were read in ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, in files that the line does not change against its base, Apache Cassandra cassandra-5.0 at `76550e931481`.

1. The data directories of a node are the directories of `data_file_directories` and, where it is set, the directory of `local_system_data_file_directory`: `Directories.DataDirectories.getAllDirectories`, `src/java/org/apache/cassandra/db/Directories.java:865`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, returns each of them once.
2. A node writes to four other directories, which are no data directories: the commit log, the hints, the saved caches and the change data capture log. `DatabaseDescriptor.getCommitLogLocation`, `src/java/org/apache/cassandra/config/DatabaseDescriptor.java:2799`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, returns the first, and `DatabaseDescriptor.getSavedCachesLocation`, `DatabaseDescriptor.getHintsDirectory` and `DatabaseDescriptor.getCDCLogLocation`, at lines 2934, 3625 and 4394 of the same file, return the others.
3. Apache Cassandra has two readings of the space that is left. The disk usage guardrail takes the usable space of the file system: `DiskUsageMonitor.usableSpace`, `src/java/org/apache/cassandra/service/disk/usage/DiskUsageMonitor.java:247`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. The node's own count of room for new sstables is that space less the setting `min_free_space_per_drive`, 50 MiB by default, and never below 0: `Directories.DataDirectory.getAvailableSpace`, `src/java/org/apache/cassandra/db/Directories.java:781`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
4. The method of fact 3 that counts room returns 0, with no error, where the file system cannot be read: it calls `PathUtils.tryGetSpace`, `src/java/org/apache/cassandra/io/util/PathUtils.java:804`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, in the form that passes the failure to nobody. The form at line 809 of the same file passes the failure to a handler of the caller.
5. The disk failure policy of a node acts on two error types and on no other: `JVMStabilityInspector.inspectDiskError`, `src/java/org/apache/cassandra/utils/JVMStabilityInspector.java:97`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, hands an `FSError` and a `CorruptSSTableException` to it.

## Considered options

1. The data directories, with the space the node can write. A table `system_views.data_directories` with one row for each data directory and the columns `path`, `total_bytes` and `free_bytes`. Free is the usable space of the file system the directory is on.
2. Every directory the node writes to. A table `system_views.storage_directories` with the rows of option 1 and one row each for the commit log, the hints, the saved caches and the change data capture log, and a column `type` that says which kind a row is.
3. The data directories, with free as the node counts room for new sstables: the usable space less `min_free_space_per_drive`, and never below 0.

Under each option the values are in bytes, each read asks the file system afresh and the table keeps nothing, and two directories on one file system show the same values. Under each option a read fails with an error that names the directory where the file system of a directory cannot be read.

## Decision outcome

Chosen option: "The data directories, with the space the node can write", because it is the simplest design that meets the issue ([PRINCIPLE-054](../../../process/principles.md#principle-054)), and its free space is the value an operator already knows: the one that the tools of the operating system show as available for the directory, and the one that the disk usage guardrail of Apache Cassandra measures ([PRINCIPLE-059](../../../process/principles.md#principle-059)). Option 2 adds four file system reads to each read of the table and a set of type names that the line would have to keep, for rows the issue does not ask for. Option 3 shows a value that differs from the operating system's by the reserve, and its sum lives in a method of Apache Cassandra that returns 0 for a file system it cannot read, so the table could not call that method as it is.

1. The node gains the read only virtual table `system_views.data_directories`.
2. The table has one row for each data directory of the node: the directories of `data_file_directories` and, where it is set, the directory of `local_system_data_file_directory`. The directories of the commit log, the hints, the saved caches and the change data capture log have no row.
3. The table has the partition key `path` of type `text`, which names the directory, and the regular columns `total_bytes` and `free_bytes` of type `bigint`. Both values are in bytes.
4. `total_bytes` is the size of the file system the directory is on. `free_bytes` is the space of that file system that the node can write. The setting `min_free_space_per_drive` is not taken off it.
5. Each read asks the file system afresh, and the table keeps no value between reads. Two directories on one file system show the same two values.
6. Where the file system of a directory cannot be read, the read fails with an error that names the directory. The table never shows 0, or any other value, in the place of a value it could not read ([PRINCIPLE-030](../../../process/principles.md#principle-030)).
7. That error is none of the error types on which the disk failure policy of the node acts. The table reads no file of a data directory, so a failed read of the table is no failure of a data file, and the policy an operator set for a failed disk does not act on it ([PRINCIPLE-087](../../../process/principles.md#principle-087), which is about the reading and writing of files).
8. The name of the table and the names of its three columns are kept for the whole line once a release ships them ([PRINCIPLE-082](../../../process/principles.md#principle-082)).

### Consequences

- Good: an operator reads the space of each data directory of a node with one statement, and can compare `free_bytes` with the available space that the operating system shows for the same directory.
- Good: a file system that cannot be read shows as a failed read, and never as a directory that looks full.
- Good: the table calls the code by which Apache Cassandra reads the space of a directory, and no file of Apache Cassandra is edited beyond the one line that adds the table to its keyspace.
- Bad: the commit log, the hints, the saved caches and the change data capture log are not in the table, so an operator still reads their space on the node.
- Bad: `free_bytes` is higher, by `min_free_space_per_drive`, than what the node itself counts as room for new sstables. A node can refuse a compaction for want of room while the table still shows that much space.
- Bad: two directories on one file system each show the whole of it, so an operator who adds up the rows counts that space twice.
- Bad: one directory whose file system cannot be read fails the read of every row, the rows of the other directories among them.

## More information

- The [design record](../design-record.md): section 1 for how the table works and its requirements, section 5 for what each choice matches, and section 15 for what is not covered.
- Apache Kafka, the closest comparable system, lists the data directories of a broker with the total and the usable space of the volume each is on, by its accepted proposal KIP-827. Section 4 of the design record gives it.

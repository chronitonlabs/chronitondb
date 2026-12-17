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

# DEC-DIRSP-0005. The path column shows the location as the configuration gives it

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-16 |
| Deciders | The maintainers |
| References | Issue #219, the [design record](../design-record.md), [DEC-DIRSP-0001](DEC-DIRSP-0001-the-data-directories-table-lists-the-data-directories-with-the-space-the-node-can-write.md), [PRINCIPLE-054](../../../process/principles.md#principle-054), [PRINCIPLE-057](../../../process/principles.md#principle-057), [PRINCIPLE-059](../../../process/principles.md#principle-059) |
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

[DEC-DIRSP-0001](DEC-DIRSP-0001-the-data-directories-table-lists-the-data-directories-with-the-space-the-node-can-write.md) gives the table `system_views.data_directories` the partition key `path`, which names the data directory of a row. A directory has more than one text that names it: the entry of the configuration, the absolute path, and the canonical path, in which every link is resolved. The three differ for a relative entry and for an entry with a link in it. Which of them a reader of CQL sees is a choice that an operator sees ([PRINCIPLE-057](../../../process/principles.md#principle-057)).

The facts were read in ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, in files that the line does not change against its base, Apache Cassandra cassandra-5.0 at `76550e931481`.

1. The node holds each data directory as the location that its configuration gives: `Directories.DataDirectory.location`, `src/java/org/apache/cassandra/db/Directories.java:764`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. The text of that location is what `File.path`, `src/java/org/apache/cassandra/io/util/File.java:679`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, returns.
2. The table `system_views.settings` shows the settings `data_file_directories` and `local_system_data_file_directory` as text, as the configuration has them: `SettingsTable.getValue`, `src/java/org/apache/cassandra/db/virtual/SettingsTable.java:97`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
3. The absolute path puts the working directory of the node before a relative entry and resolves no link: `File.absolutePath`, `src/java/org/apache/cassandra/io/util/File.java:439`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
4. JMX and nodetool show canonical paths: `StorageService.getAllDataFileLocations`, `src/java/org/apache/cassandra/service/StorageService.java:4110`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, and `ColumnFamilyStore.getDataPaths`, `src/java/org/apache/cassandra/db/ColumnFamilyStore.java:630`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
5. The method of Apache Cassandra that makes a canonical path reads the file system, and can throw an error on which the disk failure policy acts: `PathUtils.toCanonicalPath`, `src/java/org/apache/cassandra/io/util/PathUtils.java:588`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, through `PathUtils.toRealPath` at line 602 and `PathUtils.propagateUnchecked` at line 842 of the same file.

## Considered options

1. The location as the configuration gives it.
2. The absolute path, with no link resolved.
3. The canonical path, with every link resolved, as JMX and `nodetool datapaths` show it.

For a directory that the configuration names by an absolute path with no link in it, the three are the same text.

## Decision outcome

Chosen option: "The location as the configuration gives it", because it shows nothing of the node's file tree that CQL does not show already: the table `system_views.settings` shows the same entries to a role that may read the keyspace `system_views` ([PRINCIPLE-059](../../../process/principles.md#principle-059)). It also needs no read of the file system to make the text ([PRINCIPLE-054](../../../process/principles.md#principle-054)). Option 2 shows the working directory of the node for a relative entry, which no table shows today. Option 3 shows the targets of links, which only JMX and nodetool show today, and its text comes from a read of the file system that can fail.

1. The `path` of a row is the text of the location that the node holds for the data directory from its configuration.
2. A relative entry stays relative.
3. No link in the location is resolved, and a part `.` or `..` stays as it is written.
4. The text has one separator between two names and none at its end, as the node holds a location, so the entry `/data1/` shows as `/data1`.
5. The form differs on purpose from the canonical paths of JMX and nodetool, for the two reasons above.

### Consequences

- Good: a role that may read the keyspace `system_views` learns no path that it could not already read in `system_views.settings`.
- Bad: a role that is granted `SELECT` on this table alone cannot read `system_views.settings`, so it learns the paths of the data directories from this table first. The grant on the table gives it that.
- Good: an operator finds each row in the configuration of the node by its text.
- Good: the table makes the text with no read of the file system, so making it cannot fail a read.
- Bad: a relative entry shows as a relative path, so a reader has to know the working directory of the node to find the directory.
- Bad: the text differs from what `nodetool datapaths` and JMX show for the same directory where the entry is relative or has a link in it.
- Bad: a directory that the configuration names by two entries has two rows, which show the same values.

## More information

- The [design record](../design-record.md): word 3 and section 1 for the path of a row, and item 8 of section 5 for what the form matches.
- Apache Kafka, the closest comparable system, names each log directory by a path. Which form it shows was not read.

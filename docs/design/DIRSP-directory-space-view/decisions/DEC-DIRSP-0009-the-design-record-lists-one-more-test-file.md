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

# DEC-DIRSP-0009. The design record lists one more test file

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-17 |
| Deciders | The maintainers |
| References | Issue #219, the [design record](../design-record.md), pull request #226, [DEC-DIRSP-0001](DEC-DIRSP-0001-the-data-directories-table-lists-the-data-directories-with-the-space-the-node-can-write.md), [DEC-DIRSP-0004](DEC-DIRSP-0004-one-read-of-the-data-directories-table-builds-its-rows-at-a-time.md), [DEC-DIRSP-0010](DEC-DIRSP-0010-the-log-requirement-of-a-refused-read-holds-for-a-read-that-a-client-starts.md), [roles.md](../../../process/roles.md#tester), [testing.md](../../../process/testing.md#test-depth), [PRINCIPLE-067](../../../process/principles.md#principle-067) |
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

[DEC-DIRSP-0001](DEC-DIRSP-0001-the-data-directories-table-lists-the-data-directories-with-the-space-the-node-can-write.md) adds the read only virtual table `system_views.data_directories`. Version 1 of its [design record](../design-record.md) plans eleven test files, and pull request #226 holds the code of the table with those tests.

The tests of a change are held to the test depth rules of [testing.md](../../../process/testing.md#test-depth) before its review. Those rules ask that what a client sees is proven through a cluster of two or more running nodes, reached through the Java driver. Read against them, the tests of version 1 leave six gaps:

1. **The error of a refused read.** Version 1 shows the overloaded error of a refused read to a client on one unit test node only, on a table object of the test whose look up waits. No test shows it to a client of a node of a cluster.
2. **The error of a failed read.** Version 1 shows the error of a file system that cannot be read on table objects of the test only. No test shows what a client of a node of a cluster gets.
3. **Clients at the same time.** Version 1 makes two reads at once, on one unit test node and on table objects. No test lets several clients read one node of a cluster at the same time.
4. **A node that is down.** No test reads the table on a node while the other node of the cluster is down.
5. **A node that was restarted.** No test reads the table on a node that was stopped and started again on the same version. The upgrade test of version 1 stops and starts its nodes only to change their version.
6. **A read that another node sends.** A node of Apache Cassandra runs a read of a virtual table that arrives as a read message from another node. `ReadCommandVerbHandler.doVerb`, `src/java/org/apache/cassandra/db/ReadCommandVerbHandler.java:50`, ChronitonDB chronitondb-sandbox at `a548e76f4a5c`, runs the read of the message at line 93, and for a virtual table that read is `PartitionRangeReadCommand.VirtualTablePartitionRangeReadCommand.executeLocally`, `src/java/org/apache/cassandra/db/PartitionRangeReadCommand.java:553`, ChronitonDB chronitondb-sandbox at `a548e76f4a5c`, which reads the table of the node that got the message. A test of Apache Cassandra sends such a message for another virtual table, `system_views.settings`: `VirtualTableFromInternodeTest.readCommandAccessVirtualTable`, `test/distributed/org/apache/cassandra/distributed/test/VirtualTableFromInternodeTest.java:77`, ChronitonDB chronitondb-sandbox at `a548e76f4a5c`, at line 84. No test reads this table that way.

The facts of gap 6 were read in ChronitonDB chronitondb-sandbox at `a548e76f4a5c`, in files that the line does not change against its base, Apache Cassandra cassandra-5.0 at `76550e931481`. They were not read in Apache Cassandra now, because the test that closes the gap runs on the code of this line.

The node test of version 1, `DataDirectoriesNodesTest`, reads the table on two running nodes with no fault, with no node down and with no restart, and each read goes from a client to the node that answers it. So it closes none of the six.

A test that closes one of these gaps needs a new test class. A test class is added only where the Planned file list of the merged design record holds its file ([roles.md](../../../process/roles.md#tester), item 5). So the question was whether the record lists one more test file, or the tests stay as version 1 plans them.

## Considered options

1. The design record lists one more test file, in a new version of the record.
2. The design record keeps the tests of version 1, and each of the six gaps is stated for the review as an exception to the test depth rules.

Option 1 names one in-JVM distributed test class on two nodes, with one test method for each gap. Two of the six need a failure that the file system of a test host cannot be made to produce, a file system that does not answer and a file system that cannot be read. The class injects both on one node, in the method of Apache Cassandra by which the table asks a file store for a size.

## Decision outcome

Chosen option: "The design record lists one more test file", because the six gaps are gaps of depth. Every requirement that version 1 tests keeps its test. What version 1 lacks is the depth that the test depth rules of [testing.md](../../../process/testing.md#test-depth) ask for by default: each error that a client can see shown through running nodes, clients at the same time, a node down, a restart, and real messages between nodes. Each is the kind of test that proves its claim ([PRINCIPLE-067](../../../process/principles.md#principle-067)), and each gap then has a test in place of an exception to those rules.

1. The design record lists the file `test/distributed/org/chronitondb/virtual/test/DataDirectoriesFaultsTest.java` in its Planned file list, as `test`.
2. The design record names the class of that file among its tests for this change. Its Testing section says what each test method of the class reads and what a breach looks like there, and names each failure that the class injects.
3. The change of the record adds, removes and alters no requirement, and adds no other file to the Planned file list. [DEC-DIRSP-0010](DEC-DIRSP-0010-the-log-requirement-of-a-refused-read-holds-for-a-read-that-a-client-starts.md) takes the place of the words on altering no requirement: version 2 of the record alters one requirement, REQ-DIRSP-045, which that record narrows. The table, its errors and the tests of version 1 stay as that version plans them. The other text that the new version changes says what was read for the new class, which is what the Java driver does with the two errors, and which open pull requests share a file with the change.
4. The new version of the record cites this decision record in its revision history.

### Consequences

- Good: the two errors of a read, clients at the same time, a node down, a node restarted and a read that another node sends each have a test on a cluster of running nodes, which runs with the other test classes of the change.
- Good: the review reads tests in place of six exceptions.
- Bad: the code of the change waits until the new version of the record is merged, which is one more pull request and one more review.
- Bad: one more test class on two nodes runs in every test run of the change.
- Bad: three of its test methods rest on an injected failure, so they show what the node does with the failure and not that a file system of a host produces it.

## More information

- The [design record](../design-record.md): its Planned file list, the list Tests for this change, and test 10 of its Testing section.
- [DEC-DIRSP-0010](DEC-DIRSP-0010-the-log-requirement-of-a-refused-read-holds-for-a-read-that-a-client-starts.md): the one requirement that version 2 of the design record alters, which point 3 is read with.
- [roles.md](../../../process/roles.md#tester): which tests are added to a change before its review, and where.
- [additive.md](../../../process/additive.md#change-control-after-a-merge): how an approved document changes after its merge.

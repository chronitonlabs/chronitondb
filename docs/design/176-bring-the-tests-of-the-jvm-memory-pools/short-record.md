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

# Short record: #176 Bring the tests of the JVM memory pools and garbage collectors views up to the test depth rules

| Field | Value |
|---|---|
| Title | Bring the tests of the JVM memory pools and garbage collectors views up to the test depth rules |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Draft |
| Version | 1 |
| Author | chronitondb-agent |
| Approver | The maintainer who merges the pull request |
| References | Issue #176. The [short record of the memory pools view](../161-let-operators-see-a-node-s-jvm-memory/short-record.md) and the [short record of the garbage collectors view](../172-let-operators-see-a-node-s-jvm-garbage/short-record.md), whose requirements these tests prove. [Test depth](../../process/testing.md#test-depth). |
| Areas | observability, build-and-test |
| Tier | Short: no file the change touches is on the paths of the Critical floor |

Revision history, one row for each version:

| Version | Date | Change | Decision record |
|---|---|---|---|
| 1 | 2026-11-29 | First version | None |

Full history in git: [commits of this file](https://github.com/chronitonlabs/chronitondb/commits/chronitondb-sandbox/docs/design/176-bring-the-tests-of-the-jvm-memory-pools/short-record.md)

Location: `docs/design/176-bring-the-tests-of-the-jvm-memory-pools/short-record.md`. Process: [the short path](../../process/branching-and-review.md#the-short-path). The pull request that carries this record also carries the tests.

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

The Tier row records the tier the change took and why. It is the first line that `tools/chronitondb/doclint.py tier --repo . --base origin/<line>` prints for the change, copied as printed. The process document check works it out again and refuses a row that differs.

## Contents

- [1. Impact](#1-impact)
- [2. What changes](#2-what-changes)
- [3. Decisions by the maintainers](#3-decisions-by-the-maintainers)
- [4. Test plan](#4-test-plan)
- [5. Where problems could occur](#5-where-problems-could-occur)

## 1. Impact

The tables `system_views.jvm_memory_pools` and `system_views.jvm_garbage_collectors` merged with tests below the line's [Test depth](../../process/testing.md#test-depth) rules: mostly unit tests on one embedded node with stand in beans, and one in-JVM distributed test each. An operator who relies on the two tables, and a maintainer who changes code near them, lack proof that the tables work where operators meet them: on a cluster of several nodes reached through the native protocol, against the real beans of the JVM, beside the other tables of `system_views`, after a restart, with authentication on, in `cqlsh`, and through an upgrade from Apache Cassandra and back ([PRINCIPLE-063](../../process/principles.md#principle-063), [PRINCIPLE-062](../../process/principles.md#principle-062)).

This change adds those tests. It changes no source file and no behaviour of either table. It adds no runtime behaviour, so it adds no metric, trace line or log line ([PRINCIPLE-033](../../process/principles.md#principle-033)).

## 2. What changes

The change adds four in-JVM distributed test classes, one in-JVM upgrade test class and one Python distributed test, and makes two constants of a merged test of the project public. Each REQ below is a claim the new tests prove through running nodes, not a new requirement of either table. Its source is the issue and the requirements of the two merged records that it proves again at that depth. No requirement of either table changes.

- REQ-1: The node MUST answer a read of `system_views.jvm_memory_pools` through the native protocol, on a cluster of three nodes, with exactly one row for each memory pool that its own JVM lists and the type and the sizes of the real bean. Source: issue #176, REQ-1 to REQ-7 and REQ-14 of the memory pools record.
- REQ-2: The node MUST answer a read of `system_views.jvm_garbage_collectors` through the native protocol, on a cluster of three nodes, with exactly one row for each garbage collector that its own JVM lists and the count and the time of the real bean. Source: issue #176, REQ-1 to REQ-5 of the garbage collectors record.
- REQ-3: When a client reads either table in pages of one row, by a prepared statement, by name, with `IN` or with a filter, the node MUST give each matching row once. Source: issue #176, REQ-2 of both records.
- REQ-4: When a client writes to either table, truncates it, changes its schema or names a column or a table that does not exist, the node MUST refuse the statement with the error Apache Cassandra gives for a read only virtual table of `system_views`. Source: issue #176, REQ-10 of the memory pools record, REQ-8 of the garbage collectors record.
- REQ-5: The driver's schema metadata, `DESCRIBE` and `system_virtual_schema` MUST show both tables with their columns and types. Source: issue #176, REQ-1 of both records.
- REQ-6: The node MUST list every other table of `system_views` beside the two tables and answer a read of each, with one schema version on every node. Source: issue #176, REQ-11 of the memory pools record, REQ-9 of the garbage collectors record.
- REQ-7: When eight clients read both tables at once, the node MUST give each client every row once on every read. Source: issue #176, REQ-2 of both records.
- REQ-8: While `PasswordAuthenticator` and `CassandraAuthorizer` are on, the node MUST let a role read a table only with a grant on that table or on `system_views`, held directly or through a role it holds, and refuse every other role with the stock error. Source: issue #176, REQ-9 of the memory pools record, REQ-7 of the garbage collectors record.
- REQ-9: While `PasswordAuthenticator` and `CassandraAuthorizer` are on, the node MUST handle a grant or a revoke that names either table as it handles one on a table of `system_views`, after a restart of the node too. Source: issue #176, REQ-17 of the memory pools record, REQ-7 of the garbage collectors record.
- REQ-10: While a node is down, the other nodes MUST answer both tables. Source: issue #176, REQ-7 of the memory pools record, REQ-5 of the garbage collectors record.
- REQ-11: When a node restarts, alone, in a rolling restart or with the whole cluster, the node MUST hold both tables from its start. Source: issue #176, REQ-1 of both records.
- REQ-12: The `cqlsh` of the line MUST show the rows of both tables, describe and list them, and show each refusal of REQ-4 and REQ-8, against a cluster of two real node processes, a restart of one of them included. Source: issue #176.
- REQ-13: When a cluster of two nodes moves from Apache Cassandra 5.0.9 to the line one node at a time and back, each node of the line MUST answer both tables from its start. Source: issue #176, [PRINCIPLE-062](../../process/principles.md#principle-062).
- REQ-14: When a cluster of two nodes moves from Apache Cassandra 5.0.9 to the line one node at a time and back, each node of Apache Cassandra 5.0.9 MUST answer `table <name> does not exist` for either table and list neither. Source: issue #176, REQ-13 of both records.
- REQ-15: When a cluster of two nodes moves from Apache Cassandra 5.0.9 to the line one node at a time and back, the cluster MUST serve writes and reads through a node of each version and read every row back after the rollback. Source: issue #176, [PRINCIPLE-062](../../process/principles.md#principle-062).

Points of the change:

1. **A merged test of the project that changes.** `JvmMemoryPoolsTableTest.STOCK_SYSTEM_VIEWS` and `JvmMemoryPoolsTableTest.NEEDS_CIDR_AUTHORIZER` change from private to public, so the new tests check the same pinned list of the tables of `system_views`. No assertion and no value of a merged test changes ([PRINCIPLE-065](../../process/principles.md#principle-065)).
2. **No stock test changes.** No pre-existing test file of Apache Cassandra changes. The new tests use the stock test classes `TestBaseImpl`, `UpgradeTestBase`, `SingleHostLoadBalancingPolicy` and `Auth` as they are.
3. **The nodes of an in-JVM cluster share one JVM.** So the in-JVM tests check each node's rows against the beans as that node reads them, inside the node. The Python distributed test runs each node in a process of its own.
4. **Stock behaviour the tests pin, as Apache Cassandra has it.** A virtual table filters with or without `ALLOW FILTERING`: `VirtualTable.allowFilteringImplicitly`, `src/java/org/apache/cassandra/db/virtual/VirtualTable.java:86`, ChronitonDB chronitondb-sandbox at `f591768aa9`. A schema change on `system_views` is refused with `UnauthorizedException` and the message `system_views keyspace is not user-modifiable.`, by the permission check before the statement runs: `ClientState.preventSystemKSSchemaModification`, `src/java/org/apache/cassandra/service/ClientState.java:552`, ChronitonDB chronitondb-sandbox at `f591768aa9`. `DESCRIBE TABLE` of a virtual table prints the warning comment, the columns and `WITH comment = ''`.

## 3. Decisions by the maintainers

The change has no visible choice: it adds tests only, and no name, default or output that an operator sees.

## 4. Test plan

Every in-JVM test class runs on the latest configuration, on Java 17, the one JDK of the line. The upgrade test reads Apache Cassandra 5.0.9 from `build/dtest-5.0.9.jar`, as `ApacheReleaseUpgradeTest` does. The Python distributed test runs from Apache Cassandra's cassandra-dtest and ccm at the commits that the line's changed tests workflow pins.

The surface matrix, the impact analysis, the edge cases and the exceptions are the tester's parts of this section, written after the author's tests.

The tests the author wrote:

- TEST-1: `org.chronitondb.virtual.test.JvmViewsDriverTest.testEachNodeShowsThePoolsOfItsJvm`, in-JVM distributed, three nodes, proves REQ-1, written by the author.
- TEST-2: `org.chronitondb.virtual.test.JvmViewsDriverTest.testEachNodeShowsTheCollectorsOfItsJvm`, in-JVM distributed, three nodes, proves REQ-2, written by the author.
- TEST-3: `org.chronitondb.virtual.test.JvmViewsDriverTest.testPagedAndPreparedReadsGiveEveryRowOnce`, in-JVM distributed, three nodes, proves REQ-3 for pages of one row, prepared statements by name and with `IN`, and a name no row has, written by the author.
- TEST-4: `org.chronitondb.virtual.test.JvmViewsDriverTest.testFilteringReadsGiveTheMatchingRows`, in-JVM distributed, three nodes, proves REQ-3 for filters with and without `ALLOW FILTERING`, written by the author.
- TEST-5: `org.chronitondb.virtual.test.JvmViewsDriverTest.testEveryRefusalAClientSees`, in-JVM distributed, three nodes, proves REQ-4 for each write, truncation, schema change, unknown column, unknown table and syntax error, written by the author.
- TEST-6: `org.chronitondb.virtual.test.JvmViewsDriverTest.testDriverMetadataDescribeAndTheSchemaTablesShowBothViews`, in-JVM distributed, three nodes, proves REQ-5 and REQ-6 for the driver's metadata, `DESCRIBE TABLE`, `DESCRIBE KEYSPACE`, `DESCRIBE TABLES`, `system_virtual_schema.columns` and schema agreement, written by the author.
- TEST-7: `org.chronitondb.virtual.test.JvmViewsDriverTest.testEveryOtherTableOfSystemViewsIsListedAndAnswers`, in-JVM distributed, three nodes, proves REQ-6 for the list of the tables of `system_views` and a read of every stock table of it, written by the author.
- TEST-8: `org.chronitondb.virtual.test.JvmViewsDriverTest.testConcurrentClientsEachReadEveryRow`, in-JVM distributed, three nodes, eight clients, proves REQ-7, written by the author.
- TEST-9: `org.chronitondb.virtual.test.JvmViewsAuthTest.testReadNeedsTheGrantsOfATableOfSystemViews`, in-JVM distributed, two nodes with authentication and authorization on, proves REQ-8 for each grant and refusal on each node, a missing login and a wrong password, written by the author.
- TEST-10: `org.chronitondb.virtual.test.JvmViewsAuthTest.testGrantAndRevokeOnEachViewByName`, in-JVM distributed, two nodes with authentication and authorization on, proves REQ-9 for `GRANT`, `LIST ALL PERMISSIONS`, `REVOKE` and a grant by a role that holds `AUTHORIZE`, written by the author.
- TEST-11: `org.chronitondb.virtual.test.JvmViewsAuthTest.testGrantOnAViewOutlivesARestartOfTheNode`, in-JVM distributed, two nodes with authentication and authorization on, proves REQ-9 and REQ-11 for a restart, written by the author.
- TEST-12: `org.chronitondb.virtual.test.JvmViewsRestartTest.testNodeDownLeavesTheOtherNodesAnswering`, in-JVM distributed, three nodes, proves REQ-10 and REQ-11 for a node down and back, written by the author.
- TEST-13: `org.chronitondb.virtual.test.JvmViewsRestartTest.testEveryNodeHoldsBothViewsAfterItRestarts`, in-JVM distributed, three nodes, proves REQ-11 for a rolling restart and a restart of the whole cluster, written by the author.
- TEST-14: `org.chronitondb.virtual.upgrade.JvmViewsUpgradeTest.testViewsOnEachNodeOfTheLineThroughUpgradeAndRollback`, in-JVM upgrade, two nodes from Apache Cassandra 5.0.9 to the line and back, proves REQ-13, REQ-14 and REQ-15, written by the author.
- TEST-15: `test/distributed/org/chronitondb/virtual/python/jvm_views_test.py::TestJvmViews::test_cqlsh_reads_and_describes_both_views_on_each_node`, Python distributed, two node processes, proves REQ-12, written by the author.
- TEST-16: `test/distributed/org/chronitondb/virtual/python/jvm_views_test.py::TestJvmViews::test_cqlsh_shows_each_refusal_of_a_write`, Python distributed, two node processes, proves REQ-12 and REQ-4, written by the author.
- TEST-17: `test/distributed/org/chronitondb/virtual/python/jvm_views_test.py::TestJvmViews::test_both_views_after_a_node_process_restarts`, Python distributed, two node processes, proves REQ-12 and REQ-10, written by the author.
- TEST-18: `test/distributed/org/chronitondb/virtual/python/jvm_views_test.py::TestJvmViews::test_cqlsh_with_authentication_and_authorization_on`, Python distributed, two node processes, proves REQ-12 and REQ-8, written by the author.

## 5. Where problems could occur

Worst case first. The change adds tests only, so each case is a test that is wrong, and what an operator could then meet.

1. **A test passes for the wrong reason.** A test that checks too little lets a later change break a table unseen: an operator then reads wrong sizes or counts, misses a pool or a collector, or loses another table of `system_views`. It would come from an assertion that is too loose, such as a size range that any value meets.
2. **A test fails on a sound tree.** A test that depends on timing, on the garbage collector the JVM picks or on a port in use fails in CI or in the tester's repeats with no defect behind it, and holds up later pull requests. It would come from the concurrent test, the restart tests or the upgrade test.
3. **A test leaves the machine in a bad state.** A cluster or a node process that a test does not stop holds its ports, and the next test class fails to start. It would come from a test that fails before it closes its cluster.
4. **A test pins stock behaviour that Apache Cassandra later changes.** An import that changes the text of `DESCRIBE`, of a refusal or of the error for a missing table fails these tests, though the tables are right. The integrator then changes the pinned text with the import.
5. **The upgrade test reads a wrong jar.** A jar named `dtest-5.0.9.jar` that is not Apache Cassandra 5.0.9 would make the test prove another path. It would come from a build directory that holds a stale jar.

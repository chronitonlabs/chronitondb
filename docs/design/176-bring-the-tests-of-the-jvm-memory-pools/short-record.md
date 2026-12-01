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

The change adds five in-JVM distributed test classes, one in-JVM upgrade test class and two Python distributed test files, and makes two constants of a merged test of the project public. Each REQ below is a claim the new tests prove through running nodes, not a new requirement of either table. Its source is the issue and the requirements of the two merged records that it proves again at that depth. No requirement of either table changes.

- REQ-1: The node MUST answer a read of `system_views.jvm_memory_pools` through the native protocol, on a cluster of three nodes, with exactly one row for each memory pool that its own JVM lists and the type and the sizes of the real bean. Source: issue #176, REQ-1 to REQ-7 and REQ-14 of the memory pools record.
- REQ-2: The node MUST answer a read of `system_views.jvm_garbage_collectors` through the native protocol, on a cluster of three nodes, with exactly one row for each garbage collector that its own JVM lists and the count and the time of the real bean. Source: issue #176, REQ-1 to REQ-5 of the garbage collectors record.
- REQ-3: When a client reads either table in pages of one row, by a prepared statement, by name, with `IN` or with a filter, the node MUST give each matching row once. Source: issue #176, REQ-2 of both records.
- REQ-4: When a client writes to either table, truncates it, changes its schema or names a column or a table that does not exist, the node MUST refuse the statement with the error Apache Cassandra gives for a read only virtual table of `system_views`. Source: issue #176, REQ-10 of the memory pools record, REQ-8 of the garbage collectors record.
- REQ-5: The driver's schema metadata, `DESCRIBE` and `system_virtual_schema` MUST show both tables with their columns and types. Source: issue #176, REQ-1 of both records.
- REQ-6: The node MUST list every other table of `system_views` beside the two tables. Source: issue #176, REQ-11 of the memory pools record, REQ-9 of the garbage collectors record.
- REQ-7: When eight clients read both tables at once, the node MUST give each client every row once on every read. Source: issue #176, REQ-2 of both records.
- REQ-8: While `PasswordAuthenticator` and `CassandraAuthorizer` are on, the node MUST let a role read a table only with a grant on that table or on `system_views`, held directly or through a role it holds, and refuse every other role with the stock error. Source: issue #176, REQ-9 of the memory pools record, REQ-7 of the garbage collectors record.
- REQ-9: While `PasswordAuthenticator` and `CassandraAuthorizer` are on, the node MUST handle a grant or a revoke that names either table as it handles one on a table of `system_views`. Source: issue #176, REQ-17 of the memory pools record, REQ-7 of the garbage collectors record.
- REQ-10: While a node is down, the other nodes MUST answer both tables. Source: issue #176, REQ-7 of the memory pools record, REQ-5 of the garbage collectors record.
- REQ-11: When a node restarts, alone, in a rolling restart or with the whole cluster, the node MUST hold both tables from its start. Source: issue #176, REQ-1 of both records.
- REQ-12: The `cqlsh` of the line MUST show the rows of both tables, against a cluster of two real node processes. Source: issue #176.
- REQ-13: When a cluster of two nodes moves from Apache Cassandra 5.0.9 to the line one node at a time and back, each node of the line MUST answer both tables from its start. Source: issue #176, [PRINCIPLE-062](../../process/principles.md#principle-062).
- REQ-14: When a cluster of two nodes moves from Apache Cassandra 5.0.9 to the line one node at a time and back, each node of Apache Cassandra 5.0.9 MUST answer `table <name> does not exist` for either table. Source: issue #176, REQ-13 of both records.
- REQ-15: When a cluster of two nodes moves from Apache Cassandra 5.0.9 to the line one node at a time and back, the cluster MUST accept writes through a node of each version. Source: issue #176, [PRINCIPLE-062](../../process/principles.md#principle-062).
- REQ-16: The node MUST answer a read of each other table of `system_views` beside the two tables. Source: issue #176, REQ-11 of the memory pools record, REQ-9 of the garbage collectors record.
- REQ-17: The nodes of a cluster that hold both tables MUST agree on one schema version. Source: issue #176, REQ-11 of the memory pools record, REQ-9 of the garbage collectors record.
- REQ-18: While `PasswordAuthenticator` and `CassandraAuthorizer` are on, when a node restarts, the node MUST keep each grant that names either table. Source: issue #176, REQ-17 of the memory pools record, REQ-7 of the garbage collectors record.
- REQ-19: The `cqlsh` of the line MUST describe both tables with their columns and types, by table and by keyspace, against a cluster of two real node processes. Source: issue #176, REQ-1 of both records.
- REQ-20: The `cqlsh` of the line MUST list both tables among the tables of `system_views`, against a cluster of two real node processes. Source: issue #176, REQ-1 of both records.
- REQ-21: When a statement of REQ-4 is sent through the `cqlsh` of the line, `cqlsh` MUST show the node's refusal of it. Source: issue #176, REQ-10 of the memory pools record, REQ-8 of the garbage collectors record.
- REQ-22: While `PasswordAuthenticator` and `CassandraAuthorizer` are on, when a role that REQ-8 refuses reads either table through the `cqlsh` of the line, `cqlsh` MUST show the node's refusal. Source: issue #176, REQ-9 of the memory pools record, REQ-7 of the garbage collectors record.
- REQ-23: When a node process of a cluster of two restarts, the `cqlsh` of the line MUST show the rows of both tables from that node after its start. Source: issue #176, REQ-1 of both records.
- REQ-24: When a cluster of two nodes moves from Apache Cassandra 5.0.9 to the line one node at a time and back, each node of Apache Cassandra 5.0.9 MUST list neither table among the tables of `system_views`. Source: issue #176, REQ-13 of both records.
- REQ-25: When a cluster of two nodes moves from Apache Cassandra 5.0.9 to the line one node at a time and back, the cluster MUST answer reads through a node of each version. Source: issue #176, [PRINCIPLE-062](../../process/principles.md#principle-062).
- REQ-26: When a cluster of two nodes moves from Apache Cassandra 5.0.9 to the line one node at a time and back, the cluster MUST read every row back after the rollback. Source: issue #176, [PRINCIPLE-062](../../process/principles.md#principle-062).

Points of the change:

1. **A merged test of the project that changes.** `JvmMemoryPoolsTableTest.STOCK_SYSTEM_VIEWS` and `JvmMemoryPoolsTableTest.NEEDS_CIDR_AUTHORIZER` change from private to public, so the new tests check the same pinned list of the tables of `system_views`. No assertion and no value of a merged test changes ([PRINCIPLE-065](../../process/principles.md#principle-065)).
2. **No stock test changes.** No pre-existing test file of Apache Cassandra changes. The new tests use the stock test classes `TestBaseImpl`, `UpgradeTestBase`, `SingleHostLoadBalancingPolicy` and `Auth` as they are.
3. **The nodes of an in-JVM cluster share one JVM.** So the in-JVM tests check each node's rows against the beans as that node reads them, inside the node. The Python distributed tests run each node in a process of its own.
4. **Stock behaviour the tests pin, as Apache Cassandra has it.** A virtual table filters with or without `ALLOW FILTERING`: `VirtualTable.allowFilteringImplicitly`, `src/java/org/apache/cassandra/db/virtual/VirtualTable.java:86`, ChronitonDB chronitondb-sandbox at `f591768aa9`. A schema change on `system_views` is refused with `UnauthorizedException` and the message `system_views keyspace is not user-modifiable.`, by the permission check before the statement runs: `ClientState.preventSystemKSSchemaModification`, `src/java/org/apache/cassandra/service/ClientState.java:552`, ChronitonDB chronitondb-sandbox at `f591768aa9`. `DESCRIBE TABLE` of a virtual table prints the warning comment, the columns and `WITH comment = ''`.

## 3. Decisions by the maintainers

The change has no visible choice: it adds tests only, and no name, default or output that an operator sees.

## 4. Test plan

Every in-JVM test class runs on the latest configuration, on Java 17, the one JDK of the line. The upgrade test reads Apache Cassandra 5.0.9 from `build/dtest-5.0.9.jar`, as `ApacheReleaseUpgradeTest` does. The Python distributed tests run from Apache Cassandra's cassandra-dtest and ccm at the commits that the line's changed tests workflow pins.

The repeats run on the head that goes to review: 50 runs of the unit test class, 10 of each in-JVM distributed test class, 3 of the upgrade test class and 3 of each Python distributed test file. Each run keeps its junit XML and its log. No test of this change draws a random value, so no run has a seed to print ([PRINCIPLE-066](../../process/principles.md#principle-066)). The pull request's evidence sentence gives the runs asked and passed for each class.

The surface matrix, by rule 3 of [Test depth](../../process/testing.md#test-depth):

- CQL or the native protocol: applies. Each view is read with CQL through the driver on several nodes, with paging, prepared statements and every refusal a client sees. TEST-1 to TEST-8 and TEST-19 to TEST-29.
- Schema, system keyspaces or the lists of virtual tables: applies. Both views are tables of `system_views`. `DESCRIBE`, the driver's metadata, `system_virtual_schema` and schema agreement are TEST-6, TEST-7 and TEST-20. TEST-7 reads every stock table of `system_views`, the two that the CIDR authorizer feeds, `cidr_filtering_metrics_counts` and `cidr_filtering_metrics_latencies`, included. TEST-29 checks the columns and the rows of those two beside both views. No stock test pins the list of the tables of `system_views`. The two lists that pin it are the project's own, `JvmMemoryPoolsTableTest.STOCK_SYSTEM_VIEWS` and `JvmGarbageCollectorsTableTest.TABLES_BEFORE_THE_VIEW`, and both classes run in the impact analysis.
- Data on disk: does not apply. The views write nothing. Each read builds its rows from the beans of the JVM, in `JvmMemoryPoolsTable.data`, `src/java/org/chronitondb/virtual/JvmMemoryPoolsTable.java:82`, ChronitonDB chronitondb-sandbox at `f591768aa9`, and `JvmGarbageCollectorsTable.data`, `src/java/org/chronitondb/virtual/JvmGarbageCollectorsTable.java:77`, ChronitonDB chronitondb-sandbox at `f591768aa9`. So no sstable, commit log segment, hint or batchlog entry holds a row of them.
- Between nodes: does not apply. A read of a virtual table runs on the node the client reached and sends no message to another node: `SinglePartitionReadCommand.VirtualTableSinglePartitionReadCommand.execute`, `src/java/org/apache/cassandra/db/SinglePartitionReadCommand.java:1407`, ChronitonDB chronitondb-sandbox at `f591768aa9`, and `PartitionRangeReadCommand.VirtualTablePartitionRangeReadCommand.execute`, `src/java/org/apache/cassandra/db/PartitionRangeReadCommand.java:547`, ChronitonDB chronitondb-sandbox at `f591768aa9`. The views add no message, no gossip state and no replication, so replication factors and data centres do not reach them. A node down and back and a cluster of mixed versions are still tested: TEST-12, TEST-14, TEST-17 and TEST-31.
- Security: applies. Reads with `PasswordAuthenticator` and `CassandraAuthorizer` on, every grant and refusal, through the driver and cqlsh: TEST-9 to TEST-11 and TEST-18. TEST-7 and TEST-29 read the two tables of `system_views` that the CIDR authorizer feeds, with the stock `AllowAllCIDRAuthorizer` that each node sets up with its other authentication classes in `StorageService.doAuthSetup`, `src/java/org/apache/cassandra/service/StorageService.java:1443`, ChronitonDB chronitondb-sandbox at `f591768aa9`.
- Settings, startup and nodetool: does not apply. The views add no setting, no yaml key and no nodetool or JMX control. The constructor of the keyspace builds both views with the other tables of `system_views`: `SystemViewsKeyspace.SystemViewsKeyspace`, `src/java/org/apache/cassandra/db/virtual/SystemViewsKeyspace.java:32`, ChronitonDB chronitondb-sandbox at `f591768aa9`. Each node registers that keyspace at startup: `CassandraDaemon.setupVirtualKeyspaces`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:534`, ChronitonDB chronitondb-sandbox at `f591768aa9`. The restart tests prove that each node holds both views from its start: TEST-11 to TEST-13, TEST-17 and TEST-26.
- Tools, real node processes and packaging: applies, for cqlsh and node processes of their own. TEST-15 to TEST-18, TEST-25, TEST-26, TEST-30 and TEST-31. No other tool, such as nodetool or the sstable tools, reads the views, and no package changes.
- Concurrency or shared state: applies, for concurrent clients: TEST-8. No order of events matters, since a view keeps nothing between reads and builds a new data set at each read, so no simulator run is needed. TEST-24 and TEST-28 prove that each read shows the beans at that read.

The impact analysis. The change edits no source file, so no caller of a changed method exists. It reaches the code its tests read, a merged test of the project and the build of the tests.

| Area or surface reached | How the change reaches it | Proving tests | Existing or new |
|---|---|---|---|
| `observability`: the view `system_views.jvm_memory_pools` | The new tests read it on running nodes. No line of its code changes | org.chronitondb.virtual.JvmMemoryPoolsTableTest, org.chronitondb.virtual.JvmMemoryPoolsPageTest, org.chronitondb.virtual.test.JvmMemoryPoolsNodesTest, org.chronitondb.virtual.test.JvmViewsDriverTest, org.chronitondb.virtual.test.JvmViewsStandInBeansTest, org.chronitondb.virtual.test.JvmViewsOnTheRealJvmTest | Existing and new |
| `observability`: the view `system_views.jvm_garbage_collectors` | The new tests read it on running nodes. No line of its code changes | org.chronitondb.virtual.JvmGarbageCollectorsTableTest, org.chronitondb.virtual.JvmGarbageCollectorsRowsTest, org.chronitondb.virtual.JvmGarbageCollectorsPageTest, org.chronitondb.virtual.test.JvmGarbageCollectorsNodesTest, org.chronitondb.virtual.test.JvmViewsDriverTest, org.chronitondb.virtual.test.JvmViewsStandInBeansTest, org.chronitondb.virtual.test.JvmViewsOnTheRealJvmTest | Existing and new |
| `build-and-test`: the merged test class `JvmMemoryPoolsTableTest` | Two of its constants become public, and the in-JVM tests read them. The stand in tests build their pools with its merged helper `JvmMemoryPoolsTableTest.TestPools.pool`, unchanged | org.chronitondb.virtual.JvmMemoryPoolsTableTest, org.chronitondb.virtual.test.JvmViewsStandInBeansTest | Existing and new |
| `build-and-test`: the merged test class `JvmGarbageCollectorsRowsTest` | The stand in tests build their collectors with its merged helper `JvmGarbageCollectorsRowsTest.TestCollectors.collector`, unchanged | org.chronitondb.virtual.JvmGarbageCollectorsRowsTest, org.chronitondb.virtual.test.JvmViewsStandInBeansTest | Existing and new |
| `observability`: the pinned lists of the tables of `system_views` | The new tests compare the tables each node lists with the list the merged tests pin | org.chronitondb.virtual.JvmMemoryPoolsTableTest, org.chronitondb.virtual.JvmGarbageCollectorsTableTest, org.chronitondb.virtual.test.JvmViewsDriverTest, org.chronitondb.virtual.test.JvmViewsRestartTest | Existing and new |
| `observability`: the registry of `system_views` that each node fills at startup | The restart tests start nodes again, and one class gives node 1 views on beans of its own and restores them | org.chronitondb.virtual.test.JvmMemoryPoolsNodesTest, org.chronitondb.virtual.test.JvmGarbageCollectorsNodesTest, org.chronitondb.virtual.test.JvmViewsRestartTest, org.chronitondb.virtual.test.JvmViewsStandInBeansTest | Existing and new |
| `observability`: the permission check of a read of `system_views` | The new tests read both views with authentication and authorization on | org.chronitondb.virtual.JvmMemoryPoolsPermissionsTest, org.chronitondb.virtual.JvmGarbageCollectorsPermissionsTest, org.chronitondb.virtual.test.JvmViewsAuthTest | Existing and new |
| `observability`: the stock read path of a virtual table | The new tests read through it. The change leaves it as it is | org.apache.cassandra.cql3.validation.entities.VirtualTableTest | Existing |
| `observability`: the stock tables `system_views.cidr_filtering_metrics_counts` and `system_views.cidr_filtering_metrics_latencies` | The new tests read them on running nodes beside both views. The change leaves them as they are | org.chronitondb.virtual.test.JvmViewsDriverTest, org.chronitondb.virtual.test.JvmViewsOnTheRealJvmTest | New |
| `build-and-test`: the jar of Apache Cassandra 5.0.9 at `build/dtest-5.0.9.jar` | The new upgrade test reads the jar that the line's other upgrade test reads | org.chronitondb.cluster.upgrade.ApacheReleaseUpgradeTest, org.chronitondb.virtual.upgrade.JvmViewsUpgradeTest | Existing and new |
| `build-and-test`: the changed tests workflow and the Python distributed tests of the line | The workflow picks up the new in-JVM classes and the two new Python test files, `jvm_views_test.py` and `jvm_views_each_process_test.py`, the first Python distributed tests of the line | org.chronitondb.virtual.test.JvmViewsDriverTest, org.chronitondb.virtual.test.JvmViewsAuthTest, org.chronitondb.virtual.test.JvmViewsRestartTest, org.chronitondb.virtual.test.JvmViewsStandInBeansTest, org.chronitondb.virtual.test.JvmViewsOnTheRealJvmTest | New |

The edge cases:

- REQ-1 and REQ-2, no rows: a view whose JVM lists no pool or no collector answers every read with no rows, and `COUNT(*)` gives 0. TEST-20.
- REQ-1 and REQ-2, one row: a read by name gives that one row. TEST-3, TEST-23 and TEST-24.
- REQ-1, REQ-2 and REQ-3, many rows and the limit: 2,000 rows read in pages of 1, 7, 1,999, 2,000 and 2,001 rows, and with `LIMIT` 1, 10, 2,000 and 2,001. TEST-21.
- REQ-1, missing values: a pool with no usage shows null sizes. TEST-19. The real JVM gives every pool it lists a usage, so the null sizes come from a pool of the test's own.
- REQ-1 and REQ-2, undefined values: a maximum, a count and a time of -1 show as -1, and the largest value a bean gives shows as it is. TEST-19. The real JVM gives a maximum of -1 for a pool with no maximum, and TEST-1 compares it with the bean.
- REQ-1 and REQ-2, each column from its own value: a pool whose used, committed and maximum sizes differ, and a collector whose count and time differ, show each value in its own column, so two columns swapped fail. TEST-19, TEST-21 and TEST-24. The real beans give sizes that change between two readings, so TEST-1 checks them by range.
- REQ-1, REQ-2 and REQ-16, repeated names: two beans of one name fail every read of that view with the reason, and the other tables of `system_views` and the other node still answer. TEST-22. The real JVM names each pool and each collector once.
- REQ-1, REQ-2 and REQ-3, names that are hard to write in CQL: names with single quotes, as `CodeHeap 'non-nmethods'` of the code cache, a double quote, a backslash, a tab, two spaces and letters outside ASCII are each read back by a quoted literal, by a bound value and with `IN`, and the name with its quotes left out gives no row. TEST-27. Whether the real JVM lists a code cache pool depends on its options, so the names come from beans of the test's own.
- REQ-1 and REQ-2, a failure of the dependency: a bean that throws fails the read with the reason, and the next read answers from the beans as they are then. TEST-23.
- REQ-1 and REQ-2, the values of each read: each read shows the beans at that read, with nothing kept from the read before. TEST-24 on beans whose values grow at each read, and TEST-28 on the real collectors after a garbage collection that runs inside the node.
- REQ-1 and REQ-2, the JVM of each node: two node processes started with different garbage collectors each show their own collectors and heap pools, also after a node restarts with another collector. TEST-25 and TEST-26.
- REQ-7, concurrent use: eight clients read both views at once. TEST-8.
- REQ-8, REQ-9 and REQ-18, a failure of a dependency: the roles and permissions come from `system_auth` through the stock checks, which the change does not reach. A restart of a node with authentication on is TEST-11.
- REQ-4 and REQ-21, each refusal in cqlsh: an insert, a delete, a truncation and a dropped table in TEST-16, an update, an added and a dropped column, an index and an unknown column or table in TEST-30.
- REQ-16, the tables that need the CIDR authorizer: both answer beside the views on each node. TEST-7 and TEST-29.
- REQ-10, a node down: TEST-12, TEST-17 and TEST-31, the last for both views in cqlsh.
- REQ-11, REQ-18 and REQ-23, a restart: TEST-11, TEST-13, TEST-17 and TEST-26.
- REQ-13 to REQ-15 and REQ-24 to REQ-26, mixed versions: reads of both views and of a table of rows through a node of each version, and every row read back after the rollback. TEST-14.
- REQ-13 to REQ-15 and REQ-24 to REQ-26, a missing jar: without `build/dtest-5.0.9.jar` the upgrade test fails to start, and never passes without the release.
- A large input other than many rows cannot occur: a statement on a view reads at most the rows its JVM lists, and the views take no input but the statement.

The tests the author wrote:

- TEST-1: `org.chronitondb.virtual.test.JvmViewsDriverTest.testEachNodeShowsThePoolsOfItsJvm`, in-JVM distributed, three nodes, proves REQ-1, written by the author.
- TEST-2: `org.chronitondb.virtual.test.JvmViewsDriverTest.testEachNodeShowsTheCollectorsOfItsJvm`, in-JVM distributed, three nodes, proves REQ-2, written by the author.
- TEST-3: `org.chronitondb.virtual.test.JvmViewsDriverTest.testPagedAndPreparedReadsGiveEveryRowOnce`, in-JVM distributed, three nodes, proves REQ-3 for pages of one row, prepared statements by name and with `IN`, and a name no row has, written by the author.
- TEST-4: `org.chronitondb.virtual.test.JvmViewsDriverTest.testFilteringReadsGiveTheMatchingRows`, in-JVM distributed, three nodes, proves REQ-3 for filters with and without `ALLOW FILTERING`, written by the author.
- TEST-5: `org.chronitondb.virtual.test.JvmViewsDriverTest.testEveryRefusalAClientSees`, in-JVM distributed, three nodes, proves REQ-4 for each write, truncation, schema change, unknown column, unknown table and syntax error, written by the author.
- TEST-6: `org.chronitondb.virtual.test.JvmViewsDriverTest.testDriverMetadataDescribeAndTheSchemaTablesShowBothViews`, in-JVM distributed, three nodes, proves REQ-5 for the driver's metadata, `DESCRIBE TABLE`, `DESCRIBE KEYSPACE` and `system_virtual_schema.columns`, REQ-6 for `DESCRIBE TABLES` and REQ-17 for schema agreement, written by the author.
- TEST-7: `org.chronitondb.virtual.test.JvmViewsDriverTest.testEveryOtherTableOfSystemViewsIsListedAndAnswers`, in-JVM distributed, three nodes, proves REQ-6 for the list of the tables of `system_views` and REQ-16 for a read of every stock table of it, written by the author.
- TEST-8: `org.chronitondb.virtual.test.JvmViewsDriverTest.testConcurrentClientsEachReadEveryRow`, in-JVM distributed, three nodes, eight clients, proves REQ-7, written by the author.
- TEST-9: `org.chronitondb.virtual.test.JvmViewsAuthTest.testReadNeedsTheGrantsOfATableOfSystemViews`, in-JVM distributed, two nodes with authentication and authorization on, proves REQ-8 for each grant and refusal on each node, a missing login and a wrong password, written by the author.
- TEST-10: `org.chronitondb.virtual.test.JvmViewsAuthTest.testGrantAndRevokeOnEachViewByName`, in-JVM distributed, two nodes with authentication and authorization on, proves REQ-9 for `GRANT`, `LIST ALL PERMISSIONS`, `REVOKE` and a grant by a role that holds `AUTHORIZE`, written by the author.
- TEST-11: `org.chronitondb.virtual.test.JvmViewsAuthTest.testGrantOnAViewOutlivesARestartOfTheNode`, in-JVM distributed, two nodes with authentication and authorization on, proves REQ-18 and REQ-11 for a restart, written by the author.
- TEST-12: `org.chronitondb.virtual.test.JvmViewsRestartTest.testNodeDownLeavesTheOtherNodesAnswering`, in-JVM distributed, three nodes, proves REQ-10 and REQ-11 for a node down and back, written by the author.
- TEST-13: `org.chronitondb.virtual.test.JvmViewsRestartTest.testEveryNodeHoldsBothViewsAfterItRestarts`, in-JVM distributed, three nodes, proves REQ-11 for a rolling restart and a restart of the whole cluster, written by the author.
- TEST-14: `org.chronitondb.virtual.upgrade.JvmViewsUpgradeTest.testViewsOnEachNodeOfTheLineThroughUpgradeAndRollback`, in-JVM upgrade, two nodes from Apache Cassandra 5.0.9 to the line and back, proves REQ-13, REQ-14, REQ-15, REQ-24, REQ-25 and REQ-26, written by the author.
- TEST-15: `test/distributed/org/chronitondb/virtual/python/jvm_views_test.py::TestJvmViews::test_cqlsh_reads_and_describes_both_views_on_each_node`, Python distributed, two node processes, proves REQ-12, REQ-19 and REQ-20, written by the author.
- TEST-16: `test/distributed/org/chronitondb/virtual/python/jvm_views_test.py::TestJvmViews::test_cqlsh_shows_each_refusal_of_a_write`, Python distributed, two node processes, proves REQ-21 and REQ-4, written by the author.
- TEST-17: `test/distributed/org/chronitondb/virtual/python/jvm_views_test.py::TestJvmViews::test_both_views_after_a_node_process_restarts`, Python distributed, two node processes, proves REQ-23 and REQ-10, written by the author.
- TEST-18: `test/distributed/org/chronitondb/virtual/python/jvm_views_test.py::TestJvmViews::test_cqlsh_with_authentication_and_authorization_on`, Python distributed, two node processes, proves REQ-22 and REQ-8, written by the author.

The tests the tester added:

- TEST-19: `org.chronitondb.virtual.test.JvmViewsStandInBeansTest.testMissingAndUndefinedValuesReachTheClientAsTheBeansGiveThem`, in-JVM distributed, two nodes, proves REQ-1 and REQ-2 for the edge cases of missing and undefined values, written by the tester.
- TEST-20: `org.chronitondb.virtual.test.JvmViewsStandInBeansTest.testViewsWithNoRowsAnswerEveryReadWithNoRows`, in-JVM distributed, two nodes, proves REQ-1, REQ-2, REQ-3 and REQ-6 for the edge case of no rows, written by the tester.
- TEST-21: `org.chronitondb.virtual.test.JvmViewsStandInBeansTest.testLargeViewsGiveEveryRowOnceInEveryPageSizeAndLimit`, in-JVM distributed, two nodes, proves REQ-3 for the edge case of many rows and the limit, written by the tester.
- TEST-22: `org.chronitondb.virtual.test.JvmViewsStandInBeansTest.testTwoBeansOfOneNameFailTheReadOfThatViewOnly`, in-JVM distributed, two nodes, proves REQ-1, REQ-2 and REQ-16 for the edge case of repeated names, written by the tester.
- TEST-23: `org.chronitondb.virtual.test.JvmViewsStandInBeansTest.testBeanThatThrowsFailsTheReadAndTheNextReadAnswers`, in-JVM distributed, two nodes, proves REQ-1 and REQ-2 for the edge case of a failure of the dependency, written by the tester.
- TEST-24: `org.chronitondb.virtual.test.JvmViewsStandInBeansTest.testEachReadShowsTheValuesOfTheBeansAtThatRead`, in-JVM distributed, two nodes, proves REQ-1 and REQ-2 for the edge case of the values of each read, written by the tester.
- TEST-25: `test/distributed/org/chronitondb/virtual/python/jvm_views_each_process_test.py::TestJvmViewsOfEachProcess::test_each_node_process_shows_the_beans_of_its_own_jvm`, Python distributed, two node processes with different garbage collectors, proves REQ-1 and REQ-2 for the edge case of the JVM of each node, written by the tester.
- TEST-26: `test/distributed/org/chronitondb/virtual/python/jvm_views_each_process_test.py::TestJvmViewsOfEachProcess::test_a_node_restarted_with_another_collector_shows_the_new_one`, Python distributed, two node processes, proves REQ-2 and REQ-11 for the edge cases of a restart and the JVM of each node, written by the tester.
- TEST-27: `org.chronitondb.virtual.test.JvmViewsStandInBeansTest.testNamesThatNeedQuotingAreReadBackByName`, in-JVM distributed, two nodes, proves REQ-1, REQ-2 and REQ-3 for the edge case of names that are hard to write in CQL, written by the tester.
- TEST-28: `org.chronitondb.virtual.test.JvmViewsOnTheRealJvmTest.testACollectionInsideTheNodeShowsInTheNextRead`, in-JVM distributed, two nodes, proves REQ-2 for the edge case of the values of each read on the real collectors, written by the tester.
- TEST-29: `org.chronitondb.virtual.test.JvmViewsOnTheRealJvmTest.testTheTablesThatNeedTheCidrAuthorizerAnswerBesideBothViews`, in-JVM distributed, two nodes, proves REQ-16 for the columns and the rows of the two tables of `system_views` that the CIDR authorizer feeds, written by the tester.
- TEST-30: `test/distributed/org/chronitondb/virtual/python/jvm_views_each_process_test.py::TestJvmViewsRefusalsAndANodeDown::test_cqlsh_shows_the_refusal_of_an_update_a_schema_change_and_an_unknown_name`, Python distributed, two node processes, proves REQ-4 and REQ-21 for the refusals that TEST-16 does not show, written by the tester.
- TEST-31: `test/distributed/org/chronitondb/virtual/python/jvm_views_each_process_test.py::TestJvmViewsRefusalsAndANodeDown::test_both_views_answer_on_the_other_node_while_a_node_process_is_down`, Python distributed, two node processes, proves REQ-10 and REQ-12 for both views while a node process is down, written by the tester.

The exceptions under rule 9 of [Test depth](../../process/testing.md#test-depth):

- Fail before and pass after: the change adds tests of code already on the line, so each new test passes at the base of the branch as at its head. That the tests fail when the code they prove is missing is shown at ChronitonDB chronitondb-sandbox at `45f7afc7ce`, the line before either view: there every Python distributed test fails, and the in-JVM classes do not compile, since the classes they read do not exist.
- Real components: TEST-19 to TEST-24 and TEST-27 give node 1 views built on beans of the test's own, which the real JVM cannot be made to give, beside the tests on the real beans. Each is given inside the node by registering `system_views` again, as `JvmMemoryPoolsNodesTest` does, and restored after each test. The beans of the test's own are a pool with no usage, a maximum, a count and a time of -1, the largest count and time, sizes and values that differ from each other by known amounts, no pools and no collectors, 2,000 pools and 2,000 collectors, two pools and two collectors of one name, a pool and a collector that throw once, the names a test chooses, and a pool and a collector whose values grow at each read by a known step. The real collectors growing after a collection inside the node is TEST-28, on the real beans. A real pool's used bytes rise and fall with no order a test can know, so the growth of a pool's sizes at each read is proven on beans of the test's own only.
- Coverage: no production method changes, so no changed method has a line coverage, a branch coverage or a CRAP score. The coverage step of the gate runs on the head, finds no changed method and writes no report, so no coverage report is attached. Its result is in the pull request's evidence sentence.

## 5. Where problems could occur

Worst case first. The change adds tests only, so each case is a test that is wrong, and what an operator could then meet.

1. **A test passes for the wrong reason.** A test that checks too little lets a later change break a table unseen: an operator then reads wrong sizes or counts, misses a pool or a collector, or loses another table of `system_views`. It would come from an assertion that is too loose, such as a size range that any value meets.
2. **A test fails on a sound tree.** A test that depends on timing, on the garbage collector the JVM picks or on a port in use fails in CI or in the tester's repeats with no defect behind it, and holds up later pull requests. It would come from the concurrent test, the restart tests or the upgrade test.
3. **A test leaves the machine in a bad state.** A cluster or a node process that a test does not stop holds its ports, and the next test class fails to start. It would come from a test that fails before it closes its cluster.
4. **A test pins stock behaviour that Apache Cassandra later changes.** An import that changes the text of `DESCRIBE`, of a refusal or of the error for a missing table fails these tests, though the tables are right. The integrator then changes the pinned text with the import.
5. **The upgrade test reads a wrong jar.** A jar named `dtest-5.0.9.jar` that is not Apache Cassandra 5.0.9 would make the test prove another path. It would come from a build directory that holds a stale jar.

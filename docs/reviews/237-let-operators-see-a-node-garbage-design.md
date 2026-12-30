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

# Review record: design record of #237 Let operators see a node's garbage collection pauses from CQL

| Field | Value |
|---|---|
| Title | Review record: design record of #237 Let operators see a node's garbage collection pauses from CQL |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Closed |
| Work product | Design record: `docs/design/PAUSE-gc-pauses-view/design-record.md` |
| Pull request | #238 |
| Version reviewed | `e65746ae15` |
| Review type | Technical review (ISO/IEC 20246) |
| Reviewer | The project's review App |
| Author | Designer: chronitondb-agent |
| Decision maker | The maintainer who merges the pull request |
| References | Issue #237. The design record `docs/design/PAUSE-gc-pauses-view/design-record.md`, its coverage file `docs/design/PAUSE-gc-pauses-view/ac-coverage.md`, the page skeleton `docs/design/PAUSE-gc-pauses-view/page-jvm-gc-pauses.md` and the decision records DEC-PAUSE-0001 to DEC-PAUSE-0005 under `docs/design/PAUSE-gc-pauses-view/decisions/`. |

A review record has no version. Its history is the commits of this file.

Location: `docs/reviews/<work>.md`, where `<work>` is the pull request's branch without its first part, `agent/` or a username, and without the line. An import branch keeps its first part, as `import-`. Process: [branching-and-review.md](../process/branching-and-review.md#the-review-record). Structure: the review record of ISO/IEC 20246 and the review report and anomaly list of IEEE 1028. The review record of a security fix is not committed to the branch that lands: it is kept in the private advisory and stays there after disclosure, see [security.md](../process/security.md#private-until-disclosure).

Only the project's own automation keeps this record: it is the committed record of the review of a pull request the automation wrote. An outside contributor writes none, and on such a pull request the verdict's own review comment for the round carries the findings, one row for each finding. The author keeps this record current and commits it with the change: when the pull request opens, after each review round and after the last one. It states in the third person what each round found, what was done about each finding and what the maintainers decided.

## Contents

- [1. Rounds](#1-rounds)
- [2. Anomaly list](#2-anomaly-list)
- [3. Decisions](#3-decisions)
  - [D1. Do reads that build the row and show no count end the interval](#d1-do-reads-that-build-the-row-and-show-no-count-end-the-interval)
- [4. Limits](#4-limits)
- [5. Exit decision](#5-exit-decision)

## 1. Rounds

| Round | Date | Version reviewed | Scope | Verdict | Blockers | Majors | Minors | Nits |
|---|---|---|---|---|---|---|---|---|
| 1 | 2026-12-30 | `80d5f7f3be` | The whole change | Changes requested | 0 | 8 | 20 | 5 |
| 2 | 2026-12-30 | `5559600140` | The whole change | Changes requested | 0 | 1 | 12 | 2 |
| 3 | 2026-12-30 | `87b0ae5ea2` | The whole change | Changes requested | 0 | 1 | 7 | 0 |
| W3 | 2026-12-30 | `e65746ae15` | The waiver pass of the commits since `87b0ae5ea2` | Changes requested | 0 | 5 | 0 | 0 |

## 2. Anomaly list

One row per finding, in the reviewer's order. The id is `R<round>-<number>`. A finding raised again in a later round gets a new id and names the earlier one. The source says which checklist raised the finding, or that the security engineer's review did. On Critical risk work the security engineer's findings reach the record only through the reviewer, and stand here as rows like any other.

| Id | Location | Description | Source | Classification | Disposition |
|---|---|---|---|---|---|
| R1-1 | `The interval`, `docs/design/PAUSE-gc-pauses-view/page-jvm-gc-pauses.md:78` at `80d5f7f3be` | A partly concurrent collector's inflated first pause lands in its first collection's interval after the listener starts, which can be any interval, as `GCInspector.GCState.lastGcTotalDuration`, `GCInspector.java:115` and 250 to 253 at `f32d07feeee9`, shows. Fix the page, REQ-PAUSE-033, coverage row, DEC-PAUSE-0004. | correctness | Major | Fixed in `559bbc4cd5` |
| R1-2 | `Section 3, no switch`, `docs/design/PAUSE-gc-pauses-view/design-record.md:246` at `80d5f7f3be` | Says nothing needs a switch, while exception 2 says nothing turns off the hook on a stock path that runs at every collection. Address the named risk limb of PRINCIPLE-016, or name it in Exceptions. | compatibility | Major | Fixed in `a98d0e1b3f` |
| R1-3 | `Section 14`, `docs/design/PAUSE-gc-pauses-view/design-record.md:452` at `80d5f7f3be` | No planned test through running nodes shows a real collection reaching the row, or gcstats staying stock after the refactor (REQ-PAUSE-009, REQ-PAUSE-029). JvmViewsOnTheRealJvmTest shows it can be driven. | tests | Major | Fixed in `04734f2e83` |
| R1-4 | `JvmGcPausesRowsTest`, `docs/design/PAUSE-gc-pauses-view/design-record.md:469` at `80d5f7f3be` | Shared state needs concurrent clients through running nodes (testing.md rule 3 row 8). Only a unit test with no node is planned, and no exception is stated. | tests | Major | Fixed in `6107f0f1ef` |
| R1-5 | `JvmGcPausesTableTest`, `docs/design/PAUSE-gc-pauses-view/design-record.md:468` at `80d5f7f3be` | Write and truncation refusals (REQ-PAUSE-017) and another key (REQ-PAUSE-011) are planned only on one CQLTester node. Rule 3 row 1 asks for every client error on a cluster. | tests | Major | Fixed in `bea59359ff` |
| R1-6 | `REQ-PAUSE-012`, `docs/design/PAUSE-gc-pauses-view/design-record.md:172` at `80d5f7f3be` | No planned test reads a token range that leaves out `local` and checks the interval stays open (testing.md rule 5, PRINCIPLE-063). | tests | Major | Fixed in `0089f15fd8` |
| R1-7 | `JvmGcPausesListenerTest`, `docs/design/PAUSE-gc-pauses-view/design-record.md:470` at `80d5f7f3be` | The INFO, WARN and status log checks of REQ-PAUSE-030 need real collections of at least 2 or 3 ms, which the machine decides (PRINCIPLE-066). Plan a notification with a set duration. | tests | Major | Fixed in `1ba85da29b` |
| R1-8 | `Section 14`, `docs/design/PAUSE-gc-pauses-view/design-record.md:450` at `80d5f7f3be` | Testing.md rule 5 lists a node down. The plan has no such test and no stated reason it cannot occur. | tests | Major | Fixed in `988c3be673` |
| R1-9 | `REQ-PAUSE-009`, `docs/design/PAUSE-gc-pauses-view/design-record.md:166` at `80d5f7f3be` | Stated with no condition, but a throw before the hook, such as from StatusLogger.log, leaves gcstats with a duration the interval lacks. Add the condition and name the case. | correctness | Minor | Fixed in `90d30db316` |
| R1-10 | `Where problems could occur, problem 2`, `docs/design/PAUSE-gc-pauses-view/design-record.md:548` at `80d5f7f3be` | Still says a throw of the hook skips the log, status log and deletions, but the hook is now last. State what a throw from the last statement does. | correctness, docs | Minor | Fixed in `49eb078be8` |
| R1-11 | `Filtered read`, `docs/design/PAUSE-gc-pauses-view/design-record.md:144` at `80d5f7f3be` | `SELECT COUNT(*)` and `SELECT key` also end the interval and show no counts. A key slice such as `WHERE key > 'm'` likely does too, needs verification by a table test. Name them or rule them out. | correctness | Minor | Fixed in `552a6628f5` |
| R1-12 | `Listener did not start`, `docs/design/PAUSE-gc-pauses-view/page-jvm-gc-pauses.md:89` at `80d5f7f3be` | A failure part way through registration still counts some collectors and gcstats answers. With MBean registration disabled the table shows 0 with no WARN. Page and DEC-PAUSE-0004 item 2 overstate. | correctness, compatibility | Minor | Fixed in `11b2a11468` |
| R1-13 | `Moving back`, `docs/design/PAUSE-gc-pauses-view/page-jvm-gc-pauses.md:123` at `80d5f7f3be` | Leans on the memory pools page, which says its account holds for that table only, and leaves out that no node accepts the REVOKE once all moved back (PRINCIPLE-003). | compatibility | Minor | Fixed in `80150c9ff1` |
| R1-14 | `Section 3, PRINCIPLE-018 sentence`, `docs/design/PAUSE-gc-pauses-view/design-record.md:256` at `80d5f7f3be` | Answers only the shared state limb of PRINCIPLE-018, not work done without being asked. Say the line has no release yet, or which limb applies. | compatibility | Minor | Fixed in `cef51c6c5d` |
| R1-15 | `Section 10 item 3`, `docs/design/PAUSE-gc-pauses-view/design-record.md:422` at `80d5f7f3be` | Who may read the table leaves out SELECT ON ALL TABLES IN KEYSPACE system_views, which the stock check accepts. Add it to section 10, the tests of REQ-PAUSE-016 and the page. | security | Minor | Fixed in `ee51f1d3d0` |
| R1-16 | `REQ-PAUSE-030`, `docs/design/PAUSE-gc-pauses-view/design-record.md:208` at `80d5f7f3be` | Joins three behaviours, log line, status log and deletions, in one id. Split them (PRINCIPLE-063). | correctness | Minor | Fixed in `ef08fd4f97` |
| R1-17 | `What counts as a pause`, `docs/design/PAUSE-gc-pauses-view/page-jvm-gc-pauses.md:87` at `80d5f7f3be` | The page leaves out the known limit at record line 444: ZGC and Shenandoah stopped time inside a cycle is counted twice. Add it with a page requirement and test. | docs | Minor | Fixed in `b0dbed98b7` |
| R1-18 | `Top of file`, `docs/design/PAUSE-gc-pauses-view/page-jvm-gc-pauses.md:1` at `80d5f7f3be` | The skeleton has no `title` and `description` frontmatter, which the shipped sibling pages carry. | docs | Minor | Fixed in `6aab45072c` |
| R1-19 | `Whole page`, `docs/design/PAUSE-gc-pauses-view/page-jvm-gc-pauses.md:97` at `80d5f7f3be` | The six failures are spread over five sections. Add one failure table as the sibling pages have. | docs | Minor | Fixed in `d1dc4c02cd` |
| R1-20 | `Revision history`, `docs/design/PAUSE-gc-pauses-view/design-record.md:40` at `80d5f7f3be` | Version 1 is dated 2026-12-29 but names DEC-PAUSE-0004 of 2026-12-30. Fix the date or add a version. | docs | Minor | Fixed in `20ecbbe1ea` |
| R1-21 | `REQ-PAUSE-009 row`, `docs/design/PAUSE-gc-pauses-view/ac-coverage.md:48` at `80d5f7f3be` | Needs verification: the planned test may not tell the adjusted duration from the raw one on a first full collection. Settle by running full collections before the GCInspector is built. | tests | Minor | Fixed in `d53ff61e09` |
| R1-22 | `REQ-PAUSE-004 to 007 rows`, `docs/design/PAUSE-gc-pauses-view/ac-coverage.md:43` at `80d5f7f3be` | Column values map only to unit tests with no node. Let JvmGcPausesNodesTest assert exact values and name it there. | tests | Minor | Fixed in `e4619d2cea` |
| R1-23 | `Section 14`, `docs/design/PAUSE-gc-pauses-view/design-record.md:448` at `80d5f7f3be` | Testing.md rule 3 rows are not stated one by one with why each other row does not apply. | tests | Minor | Fixed in `712bbf7eb1` |
| R1-24 | `Tests for this change`, `docs/design/PAUSE-gc-pauses-view/design-record.md:495` at `80d5f7f3be` | JvmViewsOnTheRealJvmTest is listed as a test of the change though no line of it changes. Keep it under suites at risk only. | tests | Minor | Fixed in `4d6a854673` |
| R1-25 | `Section 9 item 6`, `docs/design/PAUSE-gc-pauses-view/design-record.md:399` at `80d5f7f3be` | Rollback with a grant left or a prepared statement on the table has no planned test, as DataDirectoriesUpgradeTest has. | tests | Minor | Fixed in `8bab34984f` |
| R1-26 | `JvmGcPausesListenerTest`, `docs/design/PAUSE-gc-pauses-view/design-record.md:470` at `80d5f7f3be` | StatusLogger.log is replaced by a stand in, and no reason is given why the real one cannot run (testing.md rule 2). | tests | Minor | Fixed in `a7b3f2dfe6` |
| R1-27 | `JvmGcPausesRowsTest`, `docs/design/PAUSE-gc-pauses-view/design-record.md:469` at `80d5f7f3be` | A zero duration, which the listener can pass, is never added. An add that skipped 0 would pass. | tests | Minor | Fixed in `1434d519d1` |
| R1-28 | `Touches row`, `docs/design/PAUSE-gc-pauses-view/design-record.md:33` at `80d5f7f3be` | Leaves out stock behaviour, though the record adds a hook and a refactor in GCInspector on a path that runs at every collection. | correctness | Minor | Fixed in `1f207a147c` |
| R1-29 | `References row`, `docs/design/PAUSE-gc-pauses-view/design-record.md:28` at `80d5f7f3be` | First use of Apache Cassandra has no registered mark here, on the page and in the decision records. | docs | Nit | Fixed in `f2c674df58` |
| R1-30 | `Consequences`, `docs/design/PAUSE-gc-pauses-view/decisions/DEC-PAUSE-0003-the-gc-pauses-table-stays-at-normal-risk.md:64` at `80d5f7f3be` | Calls itself the fifth such departure. It is the sixth, and DEC-SNTCH-0004 is left out. | correctness | Nit | Fixed in `ef03135c24` |
| R1-31 | `REQ-PAUSE-001 row`, `docs/design/PAUSE-gc-pauses-view/ac-coverage.md:40` at `80d5f7f3be` | testBuildingTheTableTakesNothing cannot prove REQ-PAUSE-001. Map it to its own requirement or problem 1 only. | correctness | Nit | Fixed in `e4e9a7bd51` |
| R1-32 | `Prior art point 1`, `docs/design/PAUSE-gc-pauses-view/design-record.md:272` at `80d5f7f3be` | Trunk's assumeGCIsOldGen returns false for ZGC Minor Cycles, and isConcurrentPhase also picks the status log threshold. | correctness | Nit | Fixed in `db2cd9d75c` |
| R1-33 | `StreamingVirtualTable citation`, `docs/design/PAUSE-gc-pauses-view/design-record.md:297` at `80d5f7f3be` | `duration_millis bigint` is at line 45, not 44. | correctness | Nit | Fixed in `701950f69f` |
| R2-1 | `Correctness area`, `docs/design/PAUSE-gc-pauses-view/design-record.md:1` at `5559600140` | The correctness checklist refused the round with only minor findings, R2-2, R2-3 and R2-5 to R2-7. The reviewer read its area and found no further point. Fixing those rows answers this one. | correctness | Major | Fixed in `7a9e6fe1cd`, `b8f41e8e13`, `9311b6e263`, `52c30387c1` and `7a08238010` |
| R2-2 | `REQ-PAUSE-012`, `docs/design/PAUSE-gc-pauses-view/design-record.md:174` at `5559600140` | Says a read whose key leaves the row out MUST NOT end the interval, but line 146 and REQ-PAUSE-039 say `WHERE key > 'm'` ends it. Limit it to equality, `IN`, a token range or a clustering filter (PRINCIPLE-063). | correctness | Minor | Fixed in `7a9e6fe1cd` |
| R2-3 | `REQ-PAUSE-040`, `docs/design/PAUSE-gc-pauses-view/design-record.md:230` at `5559600140` | "Logs no line" with MBean registration off is not shown: `GCInspector.handleNotification` throws at `GCInspector.java:248` at `f32d07feeee9` on each collection, which the JVM may print to standard error. Needs verification. | correctness | Minor | Fixed in `b8f41e8e13` |
| R2-4 | `Moving back`, `docs/design/PAUSE-gc-pauses-view/page-jvm-gc-pauses.md:151` at `5559600140` | The listing on a node without the table refuses with `<table system_views.jvm_gc_pauses> doesn't exist`, with no `Resource ` prefix: `ListPermissionsStatement.execute`, `ListPermissionsStatement.java:101` at `f32d07feeee9`. Name the two texts apart (PRINCIPLE-003). | compatibility | Minor | Fixed in `8607854f2a` and `dedad6c343` |
| R2-5 | `Section 2 item 4`, `docs/design/PAUSE-gc-pauses-view/design-record.md:243` at `5559600140` | Still says a node whose listener did not start shows 0 pauses and only the first row shows what the listener reports. Align it with DEC-PAUSE-0004 items 2 and 3, left over from R1-12 and R1-1. | correctness, compatibility | Minor | Fixed in `9311b6e263` |
| R2-6 | `REQ-PAUSE-039`, `docs/design/PAUSE-gc-pauses-view/design-record.md:228` at `5559600140` | Its source, DEC-PAUSE-0004, names only a filter on a regular column, not `SELECT COUNT(*)`, `SELECT key` or a key slice. Cite a source that covers them, or ask the maintainers (PRINCIPLE-057). | correctness | Minor | Fixed in `7a08238010` |
| R2-7 | `JvmGcPausesPageTest.testPageSaysWhichReadsShowNoCountAndEndTheInterval`, `docs/design/PAUSE-gc-pauses-view/design-record.md:497` at `5559600140` | The plan looks for one sentence with all three reads, but the skeleton splits them over page lines 77 and 79. Name both sentences or join them. | correctness | Minor | Fixed in `52c30387c1` |
| R2-8 | `JvmGcPausesNodesTest.testANodeDownLeavesTheOtherNodeAnswering`, `docs/design/PAUSE-gc-pauses-view/design-record.md:498` at `5559600140` | Says an in-JVM node keeps its class loader on restart. `AbstractCluster.Wrapper.shutdown` nulls the delegate, `AbstractCluster.java:446`, and startup builds a new `InstanceClassLoader`, line 303, at `f32d07feeee9`. Correct it. The test could then show REQ-PAUSE-034. | tests | Minor | Fixed in `f8f852f6e6` |
| R2-9 | `JvmGcPausesTableTest.testReadsThatShowNoCountStillEndTheInterval`, `docs/design/PAUSE-gc-pauses-view/design-record.md:493` at `5559600140` | Its breach would pass if the durations never reached the interval. Add a control read and assert `COUNT(*)` is 1, `SELECT key` is `local` and the slice returns no row, also on each node (testing.md rule 3 row 1). | tests | Minor | Fixed in `9353124120` |
| R2-10 | `REQ-PAUSE-040, REQ-PAUSE-031 and the REQ-PAUSE-009 condition`, `docs/design/PAUSE-gc-pauses-view/ac-coverage.md:79` at `5559600140` | Three listener failure cases have page tests only. Plan a behaviour test for each, such as an in-JVM node on its no-op MBean wrapper or a thrown status log, or state why it cannot run (testing.md rule 5). | tests | Minor | Fixed in `e20068f633` |
| R2-11 | `JvmGcPausesListenerTest, set durations`, `docs/design/PAUSE-gc-pauses-view/design-record.md:495` at `5559600140` | A `GcInfo` from `GcInfo.from` may carry no builder, so `toCompositeData` may throw before the listener runs. Needs verification: read the JDK 17 source or run the construction once. | tests | Minor | Fixed in `b1d127371b` |
| R2-12 | `JvmGcPausesNodesTest.testARealCollectionReachesTheRow`, `docs/design/PAUSE-gc-pauses-view/design-record.md:498` at `5559600140` | Cleanup leaves node 1's `MBeanWrapper` delegate on the platform server, `DelegatingMbeanWrapper.setDelegate`, `MBeanWrapper.java:306` at `f32d07feeee9`, where `IsolatedJmx.stopJmx` resets it at line 162. Needs verification: whether later methods or shutdown are affected. | tests | Minor | Fixed in `0437477332` |
| R2-13 | `Frontmatter description`, `docs/design/PAUSE-gc-pauses-view/page-jvm-gc-pauses.md:3` at `5559600140` | About 185 characters, over the 155 the shipped sibling pages keep. Shorten it. | docs | Minor | Fixed in `74c40a9070` |
| R2-14 | `Skeleton paragraph`, `docs/design/PAUSE-gc-pauses-view/page-jvm-gc-pauses.md:24` at `5559600140` | Still says the page links to the memory pools page, which it no longer does since R1-13. Take the sentence out. | docs | Nit | Fixed in `736b6c0809` |
| R2-15 | `First use of Apache Cassandra`, `docs/design/PAUSE-gc-pauses-view/ac-coverage.md:34` at `5559600140` | Lacks the registered mark, left over from R1-29. | docs | Nit | Fixed in `dabdea9e92` |
| R3-1 | `MBean registration off`, `docs/design/PAUSE-gc-pauses-view/design-record.md:405` at `87b0ae5ea2` | A node started in the background closes standard error after startup, `CassandraDaemon.activate`, `CassandraDaemon.java:736` to 740 at `f32d07feeee9`, so no trace shows at each collection. Only a node started with `-f` shows one. State both cases everywhere (PRINCIPLE-002). | correctness, compatibility | Major | Waived by the maintainers: fixed in `868247b0da`. |
| R3-2 | `JvmGcPausesNodesTest.testMBeanRegistrationOffCountsNothing`, `docs/design/PAUSE-gc-pauses-view/design-record.md:499` at `87b0ae5ea2` | The reason for leaving standard error out of every test holds for the in-JVM test JVM only, and the Python test runs real nodes (testing.md rule 9). Needs verification: whether the notification thread survives the `AssertionError`. | tests | Minor | Waived by the maintainers: fixed in `e97cfd6c0f`. |
| R3-3 | `JvmGcPausesNodesTest.testAListenerOnSomeCollectorsCountsOnlyTheirCollections`, `docs/design/PAUSE-gc-pauses-view/design-record.md:499` at `87b0ae5ea2` | The read loop can stop at the first old generation notification, before the forced young collection reaches any listener, so a table that counted it would pass. Wait on a test listener for that collection first. | tests | Minor | Waived by the maintainers: fixed in `ca6753d7b6`. |
| R3-4 | `Context`, `docs/design/PAUSE-gc-pauses-view/decisions/DEC-PAUSE-0005-reads-that-show-no-count-end-the-interval.md:49` at `87b0ae5ea2` | `SELECT COUNT(*)` and `SELECT key` are range reads, so they reach `AbstractVirtualTable.select` at line 91, which passes the column list at line 108, not lines 78 and 86. | correctness | Minor | Waived by the maintainers: fixed in `96960c1b39`. |
| R3-5 | `Section 13 item 1`, `docs/design/PAUSE-gc-pauses-view/design-record.md:453` at `87b0ae5ea2` | Still gives the old REQ-PAUSE-040, "0 pauses with no such line". Align it with the requirement once R3-1 is fixed. | correctness | Minor | Waived by the maintainers: fixed in `a7c21ca355`. |
| R3-6 | `Frontmatter description`, `docs/design/PAUSE-gc-pauses-view/page-jvm-gc-pauses.md:3` at `87b0ae5ea2` | Has a colon and a space in an unquoted value, which YAML does not parse. Use a comma, as the sibling pages do, and keep it under 155 characters. | docs | Minor | Waived by the maintainers: fixed in `e095abecd3`. |
| R3-7 | `NotificationEmitterSupport citation`, `docs/design/PAUSE-gc-pauses-view/design-record.md:405` at `87b0ae5ea2` | `NotificationEmitterSupport.java:157` names a JDK build but no project, branch and commit, so it does not resolve. Cite the OpenJDK source at a commit, or say the claim is unverified. | correctness | Minor | Waived by the maintainers: fixed in `90e150c38f`. |
| R3-8 | `GarbageCollectionNotifInfoCompositeData citation`, `docs/design/PAUSE-gc-pauses-view/design-record.md:496` at `87b0ae5ea2` | `GarbageCollectionNotifInfoCompositeData.java:88` has the same gap as R3-7. | correctness | Minor | Waived by the maintainers: fixed in `17993efa0f`. |
| W3-1 | `MBean registration off`, `docs/design/PAUSE-gc-pauses-view/page-jvm-gc-pauses.md:101` at `e65746ae15` | Page lines 101 and 119, record line 405 ("in neither case"), REQ-PAUSE-040 and DEC-PAUSE-0004 say a node started in the background logs or shows nothing. Line 405 leaves open the ERROR line of `JVMStabilityInspector.uncaughtException`, `JVMStabilityInspector.java:70`, installed at `CassandraDaemon.java:273` (PRINCIPLE-002). | correctness, docs, compatibility | Major | Waived by the maintainers: fixed in `cd61f6733e`. A separate automated read checked the fix for the maintainers, who decided on its result. |
| W3-2 | `test_mbean_registration_off_on_real_nodes`, `docs/design/PAUSE-gc-pauses-view/design-record.md:502` at `e65746ae15` | Node 2 breaches on no trace after the mark, but a start collection writes it before, so a notifying thread that dies fails the test on open behaviour. Section 9 is section 8. Verify the framework's log check on ERROR. | tests, correctness | Major | Waived by the maintainers: fixed in `de7fa779a3`. A separate automated read checked the fix for the maintainers, who decided on its result. |
| W3-3 | `Standard error`, `docs/design/PAUSE-gc-pauses-view/page-jvm-gc-pauses.md:101` at `e65746ae15` | `CassandraDaemon.activate`, `CassandraDaemon.java:736`, closes standard error when the system property `cassandra-foreground` is unset, not when started in the background, as node 2 of the record shows. Name the property, with `-f` as the usual way to set it. | compatibility | Major | Waived by the maintainers: fixed in `16122744f4`. A separate automated read checked the fix for the maintainers, who decided on its result. |
| W3-4 | `ccm citation`, `docs/design/PAUSE-gc-pauses-view/design-record.md:502` at `e65746ae15` | Cites `Node.start` at ccm release 3.1.6 with no commit. The runner pins `CCM_COMMIT` `18b4dcffdced`, `.github/workflows/chronitondb-changed-tests.yml:83`. Cite that commit and check the lines there, or mark the claim unverified. | correctness | Major | Waived by the maintainers: fixed in `1fd36c63fc`. A separate automated read checked the fix for the maintainers, who decided on its result. |
| W3-5 | `testPageSaysWhatTheTableShowsWithMBeanRegistrationOff`, `docs/design/PAUSE-gc-pauses-view/design-record.md:498` at `e65746ae15` | Its breach leaves out the sentence "logs no WARN line at its start" of REQ-PAUSE-040, so a page without that sentence passes. | tests | Major | Waived by the maintainers: fixed in `4530a0cc54`. A separate automated read checked the fix for the maintainers, who decided on its result. |

## 3. Decisions

### D1. Do reads that build the row and show no count end the interval

- **Raised by:** R2-6.
- **Options:** A. Yes: any read that builds the row ends the interval, and the reference page names `SELECT COUNT(*)`, `SELECT key` and a condition on `key` other than equality or `IN`. B. No for `SELECT COUNT(*)` and `SELECT key`: the table looks at the read's column list and leaves the interval open where it selects no count. A key slice ends the interval under both.
- **Chosen:** A. Yes: any read that builds the row ends the interval, and the reference page names `SELECT COUNT(*)`, `SELECT key` and a condition on `key` other than equality or `IN`.
- **Reason:** One rule with no exception and no added check on a read, which matches the filtered read of DEC-PAUSE-0004 and adds nothing to the files of Apache Cassandra.
- **Decided by:** a maintainer, `millerjp`, 2026-12-30, `DEC-PAUSE-0005` in `docs/design/PAUSE-gc-pauses-view/decisions/`.

## 4. Limits

None.

## 5. Exit decision

Accept: the waiver pass of round 3 on `e65746ae15` was not clean, and the maintainers waived its findings. A separate automated read checked the fixes for the maintainers, who decided on its result. The maintainers decide by merging.

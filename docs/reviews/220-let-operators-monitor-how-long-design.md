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

# Review record: design record of #220 Let operators monitor how long compactions take through metrics

| Field | Value |
|---|---|
| Title | Review record: design record of #220 Let operators monitor how long compactions take through metrics |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Open |
| Work product | Design record: `docs/design/CMPTM-compaction-timing/design-record.md` |
| Pull request | #232 |
| Version reviewed | `a2530881c3` |
| Review type | Technical review (ISO/IEC 20246) |
| Reviewer | The project's review App |
| Author | Designer: chronitondb-agent |
| Decision maker | The maintainer who merges the pull request |
| References | Issue #220. The design record `docs/design/CMPTM-compaction-timing/design-record.md`, its coverage file `docs/design/CMPTM-compaction-timing/ac-coverage.md`, the page skeleton `docs/design/CMPTM-compaction-timing/page-compaction-timing.md` and the decision records DEC-CMPTM-0001 to DEC-CMPTM-0009 under `docs/design/CMPTM-compaction-timing/decisions/`. |

A review record has no version. Its history is the commits of this file.

Location: `docs/reviews/<work>.md`, where `<work>` is the pull request's branch without its first part, `agent/` or a username, and without the line. An import branch keeps its first part, as `import-`. Process: [branching-and-review.md](../process/branching-and-review.md#the-review-record). Structure: the review record of ISO/IEC 20246 and the review report and anomaly list of IEEE 1028. The review record of a security fix is not committed to the branch that lands: it is kept in the private advisory and stays there after disclosure, see [security.md](../process/security.md#private-until-disclosure).

Only the project's own automation keeps this record: it is the committed record of the review of a pull request the automation wrote. An outside contributor writes none, and on such a pull request the verdict's own review comment for the round carries the findings, one row for each finding. The author keeps this record current and commits it with the change: when the pull request opens, after each review round and after the last one. It states in the third person what each round found, what was done about each finding and what the maintainers decided.

## Contents

- [1. Rounds](#1-rounds)
- [2. Anomaly list](#2-anomaly-list)
- [3. Decisions](#3-decisions)
  - [D1. Which registry name do the node metrics get?](#d1-which-registry-name-do-the-node-metrics-get)
  - [D2. Where does the stripe count that the requirements cover end?](#d2-where-does-the-stripe-count-that-the-requirements-cover-end)
  - [D3. Does the reference page name the limit on the stripe count?](#d3-does-the-reference-page-name-the-limit-on-the-stripe-count)
  - [D4. How does the design record go on after its third review round?](#d4-how-does-the-design-record-go-on-after-its-third-review-round)
  - [D5. How does the design record go on after the read of its round 3 fixes?](#d5-how-does-the-design-record-go-on-after-the-read-of-its-round-3-fixes)
  - [D6. Does the refused JMX query by a pattern stay with no switch, named with its remedy?](#d6-does-the-refused-jmx-query-by-a-pattern-stay-with-no-switch-named-with-its-remedy)
- [4. Limits](#4-limits)
- [5. Exit decision](#5-exit-decision)

## 1. Rounds

| Round | Date | Version reviewed | Scope | Verdict | Blockers | Majors | Minors | Nits |
|---|---|---|---|---|---|---|---|---|
| 1 | 2026-12-19 | `cc58a48f9c` | The whole change | Changes requested | 0 | 4 | 23 | 2 |
| 2 | 2026-12-20 | `0ae060682b` | The whole change | Changes requested | 0 | 1 | 9 | 0 |
| 3 | 2026-12-20 | `f5211f8db0` | The whole change | Changes requested | 0 | 1 | 7 | 3 |
| W3 | 2026-12-22 | `a2530881c3` | The waiver pass of the commits since `f5211f8db0`, read with no verdict posted | Changes requested | 0 | 3 | 8 | 1 |

## 2. Anomaly list

One row per finding, in the reviewer's order. The id is `R<round>-<number>`. A finding raised again in a later round gets a new id and names the earlier one. The source says which checklist raised the finding, or that the security engineer's review did. On Critical risk work the security engineer's findings reach the record only through the reviewer, and stand here as rows like any other.

| Id | Location | Description | Source | Classification | Disposition |
|---|---|---|---|---|---|
| R1-1 | Section 14, `CompactionTimingOperationsTest.testEachKindOfCompactionIsTimed`, `docs/design/CMPTM-compaction-timing/design-record.md:509` at `cc58a48f9c` | The breach lets a kind that ran no task pass. On a fresh test node `upgradesstables`, `recompress_sstables` and `relocatesstables` skip every sstable. Each kind needs at least one new history row (PRINCIPLE-063). | tests, correctness | Major | Fixed in `a9c8cc3191` and `bd9c6b1ec8` |
| R1-2 | Section 14, `CompactionTimingOperationsTest.testRunThatDoesNotCompleteIsNotTimed`, `docs/design/CMPTM-compaction-timing/design-record.md:509` at `cc58a48f9c` | A major compaction of a table with no sstable builds no task, and no breach shows that the stopped task had begun. The reason given for no offline case does not hold (PRINCIPLE-063, PRINCIPLE-066). | tests, correctness | Major | Fixed in `db675e42eb` |
| R1-3 | Section 14, `CompactionTimingOperationsTest.testOtherWorkOnTheCompactionThreadsIsNotTimed`, `docs/design/CMPTM-compaction-timing/design-record.md:509` at `cc58a48f9c` | The only breach is a metric that changed, and nothing shows that each kind of work ran. A cleanup on a node that owns every range skips every sstable (PRINCIPLE-063). | tests, correctness | Major | Fixed in `0eb3a8a127` |
| R1-4 | Details of form, item 1, in `5. Idiom and consistency`, `docs/design/CMPTM-compaction-timing/design-record.md:338` at `cc58a48f9c`, and `Names in the metrics registry`, `docs/design/CMPTM-compaction-timing/page-compaction-timing.md:127` at `cc58a48f9c` | The registry name of a node metric is the start of the name of each table metric. Apache Cassandra® gives a total the scope `all`. The maintainers choose before a release ships the name (PRINCIPLE-057, PRINCIPLE-082). | docs, correctness | Major | Fixed in `1ff935db23` |
| R1-5 | Choice 6 in `5. Idiom and consistency`, `docs/design/CMPTM-compaction-timing/design-record.md:332` at `cc58a48f9c`, and DEC-CMPTM-0005, `Considered options`, `docs/design/CMPTM-compaction-timing/decisions/DEC-CMPTM-0005-a-compaction-time-outside-the-range-of-the-metrics-is-brought-into-range.md:53` at `cc58a48f9c` | The record says a timer of Apache Cassandra records a value below zero as it comes. `Timer.update` of the metrics library skips it, and `ColumnFamilyStore.apply` caps one histogram at the same upper edge (PRINCIPLE-059, PRINCIPLE-078). | correctness | Minor | Fixed in `67ce7f70ec` and `d88cefc1e8` |
| R1-6 | The paragraph on the commit read in the opening part of `Design: #220 Let operators monitor how long compactions take through metrics`, `docs/design/CMPTM-compaction-timing/design-record.md:62` at `cc58a48f9c` | The sentence that the line changes none of the cited files is not true for `build.xml`. Section 4 says the same (PRINCIPLE-078). | reviewer | Minor | Fixed in `ce59dcadaf` |
| R1-7 | Rule 3 of `DEC-CMPTM-0001`, `docs/design/CMPTM-compaction-timing/decisions/DEC-CMPTM-0001-compaction-time-is-measured-for-each-run-of-a-compaction-task-that-completes.md:47` at `cc58a48f9c`, and `REQ-CMPTM-012`, `docs/design/CMPTM-compaction-timing/design-record.md:180` at `cc58a48f9c` | The move of one sstable to another level and the move of sstables out of a finished repair are untimed background work that the decision, the requirement and the list of the page do not name. | correctness, tests | Minor | Fixed in `ca2f718584` |
| R1-8 | The first hook in `Apache Cassandra hook points`, `docs/design/CMPTM-compaction-timing/design-record.md:279` at `cc58a48f9c`, and `REQ-CMPTM-001`, `docs/design/CMPTM-compaction-timing/design-record.md:158` at `cc58a48f9c` | No sentence says whether the feature makes the node metrics once and holds them, or asks the registry at each build of a table store. After a wipe of the registry the two differ. | correctness | Minor | Fixed in `7eb25bdeb7` |
| R1-9 | The opening sentence of `Requirements`, `docs/design/CMPTM-compaction-timing/design-record.md:156` at `cc58a48f9c` | The limit to a stripe count of 1 or more names no upper end, and the same unchecked arithmetic fails at very high counts. The maintainers say the upper end. | correctness, tests | Minor | Fixed in `a06b25893e` |
| R1-10 | `REQ-CMPTM-001` to `REQ-CMPTM-006`, `docs/design/CMPTM-compaction-timing/design-record.md:158` at `cc58a48f9c` | The requirements register an MBean with no condition. With the system property of Apache Cassandra that disables MBean registration a node registers none. The page does not say where the MBeans are. | correctness, docs | Minor | Fixed in `5dc130fce6` |
| R1-11 | The rows of REQ-CMPTM-008, REQ-CMPTM-010 and REQ-CMPTM-041 in `Coverage`, `docs/design/CMPTM-compaction-timing/ac-coverage.md:47` at `cc58a48f9c` | The index table test reads counts only, and the two counter rows do not name it. No planned test reads the counter of a base table after its index table compacts (PRINCIPLE-063). | tests, correctness, docs | Minor | Fixed in `5ab4d78680` |
| R1-12 | The rows of REQ-CMPTM-027 and REQ-CMPTM-030 in `Coverage`, `docs/design/CMPTM-compaction-timing/ac-coverage.md:66` at `cc58a48f9c` | The restart test and the upgrade test prove what a node does, under requirements on what the page says. The upgrade test upgrades one node only and gives no reason (PRINCIPLE-063). | correctness, tests, compatibility, docs | Minor | Fixed in `bb460ce473` |
| R1-13 | Section 14, `CompactionTimingMetricsTest.testRecordStoresWholeMicroseconds`, `docs/design/CMPTM-compaction-timing/design-record.md:508` at `cc58a48f9c` | Neither value lies at a bucket edge, so the test cannot tell a timer that cuts from one that rounds (REQ-CMPTM-013). | tests | Minor | Fixed in `3d7bb11eb5` |
| R1-14 | The edge cases in `14. Testing`, `docs/design/CMPTM-compaction-timing/design-record.md:515` at `cc58a48f9c` | A failed registration of an MBean of the feature while a table store is built has no test and no stated reason. | tests | Minor | Fixed in `7c41bf3433` |
| R1-15 | `When the metrics change`, `docs/design/CMPTM-compaction-timing/page-compaction-timing.md:141` at `cc58a48f9c`, and the failure table in `13. Documentation`, `docs/design/CMPTM-compaction-timing/design-record.md:483` at `cc58a48f9c` | The rows on a dropped table and on a table created again name no case in which metrics stay. DEC-CMPTM-0007 lets them stay after a failed build of a table store (PRINCIPLE-077). | docs | Minor | Fixed in `e65039c569` |
| R1-16 | `Known limitations`, `docs/design/CMPTM-compaction-timing/page-compaction-timing.md:152` at `cc58a48f9c` | A stripe count below 1, at which the recording can throw at the end of a compaction, is on no row of the failure table and in no known limitation (PRINCIPLE-077). | docs | Minor | Fixed in `238fd87a54` |
| R1-17 | Section 14, `Existing suites at risk`, `docs/design/CMPTM-compaction-timing/design-record.md:532` at `cc58a48f9c` | `JMXCompatibilityTest`, which compares every MBean of a node with the dumps of earlier releases, is in neither list of suites. It fails when the refactor loses an MBean. | compatibility | Minor | Fixed in `961d14d5c7` |
| R1-18 | DEC-CMPTM-0008, rule 3 in `Decision outcome`, `docs/design/CMPTM-compaction-timing/decisions/DEC-CMPTM-0008-the-refactor-of-the-timer-method-is-proved-by-the-suites-of-apache-cassandra-and-by-one-new-test.md:65` at `cc58a48f9c` | The rule asks for each bucket edge in every time unit. For seconds and coarser units the edges pass the largest `long` of nanoseconds. | correctness | Minor | Fixed in `2c074a8275` |
| R1-19 | Section 14, `CompactionTimingOperationsTest.testEachKindOfCompactionIsTimed`, the automatic upgrade, `docs/design/CMPTM-compaction-timing/design-record.md:509` at `cc58a48f9c` | The reason given for no test of the automatic sstable upgrade does not hold: `LegacySSTableTest.loadLegacyTable` loads older sstables into a running test node. | tests | Minor | Fixed in `7c1c9d1f48` |
| R1-20 | Section 14, `CompactionTimingNodesTest.testConcurrentCompactionsAllCount`, `docs/design/CMPTM-compaction-timing/design-record.md:512` at `cc58a48f9c` | Compactions that ran one after another pass. No breach covers a run in which no two compactions were active at the same time. | tests | Minor | Fixed in `77e6c057fd` |
| R1-21 | Section 14, `CompactionTimingNodesTest.testRestartStartsTheMetricsAtZero`, `docs/design/CMPTM-compaction-timing/design-record.md:512` at `cc58a48f9c` | No reading of a count above zero stands before the restart, so the test cannot fail as described. It does not say that background compaction is off after the restart (PRINCIPLE-066). | tests | Minor | Fixed in `767c9d58c0` |
| R1-22 | Section 14, `CompactionTimingPageTest`, `docs/design/CMPTM-compaction-timing/design-record.md:511` at `cc58a48f9c` | For seven requirements of the page the breach is a page without the statement, and no text is named. A search for a word passes a page that says the opposite. | tests | Minor | Fixed in `539c1a28d1` |
| R1-23 | Item 1 in `10. Threat model and security`, `docs/design/CMPTM-compaction-timing/design-record.md:452` at `cc58a48f9c` | The threat model does not say that a role needs a grant of its own on the new JMX domain, or that the keyspace key lets a grant cover one keyspace. The page does not say it (PRINCIPLE-041). | security | Minor | Fixed in `f92838243e` |
| R1-24 | Item 5 in `10. Threat model and security`, `docs/design/CMPTM-compaction-timing/design-record.md:456` at `cc58a48f9c` | The line on denial of service names only a role that may create tables. An index and a materialized view add a table store too, with ALTER on the base table, under guardrails of their own. | security | Minor | Fixed in `67ec2a08ea` |
| R1-25 | `10. Threat model and security`, `docs/design/CMPTM-compaction-timing/design-record.md:450` at `cc58a48f9c` | The mitigation that the MBeans are read only has no requirement and no test (PRINCIPLE-041). | security | Minor | Fixed in `5f696643bd` and `51a2098e55` |
| R1-26 | The opening part of the page skeleton, `Compaction time metrics`, `docs/design/CMPTM-compaction-timing/page-compaction-timing.md:22` at `cc58a48f9c` | The reference page is normative and has no BCP 14 sentence. The other page skeletons and reference pages of the project carry it once. | docs | Minor | Fixed in `37ab893024` |
| R1-27 | DEC-CMPTM-0004, `Decision outcome`, `docs/design/CMPTM-compaction-timing/decisions/DEC-CMPTM-0004-the-compaction-time-metrics-have-no-switch-and-no-setting.md:57` at `cc58a48f9c` | The outcome is one paragraph of about 600 words, and it names three options that the list of considered options does not hold. | docs | Minor | Fixed in `be7c6ee5cd` |
| R1-28 | The References row of `Design: #220 Let operators monitor how long compactions take through metrics`, `docs/design/CMPTM-compaction-timing/design-record.md:28` at `cc58a48f9c` | The first use of Apache Cassandra carries no registered mark in the record, the coverage file and the decision records. The page skeleton has it. | docs | Nit | Fixed in `48e505166f` |
| R1-29 | The paragraph under the list in `Planned file list`, `docs/design/CMPTM-compaction-timing/design-record.md:658` at `cc58a48f9c` | The points of wording that the pull request text lists stand in the documents unchanged, for example the five test lists this paragraph names. | reviewer | Nit | Fixed in `adf59e04c5` and `be7c6ee5cd` |
| R2-1 | The edge cases of the requirements in `14. Testing`, `docs/design/CMPTM-compaction-timing/design-record.md:549` at `0ae060682b`, and `Consequences` of DEC-CMPTM-0009, `docs/design/CMPTM-compaction-timing/decisions/DEC-CMPTM-0009-the-node-metrics-carry-the-scope-all-in-the-metrics-registry.md:70` at `0ae060682b` | No planned test creates a keyspace named `all`, whose table metrics start with the name of a node metric. Add it to `testNamesLikeAMetricHoldTheirMetrics` with a breach after its drop, or state why it cannot occur. | tests | Major | Fixed in `e691ed5d31` |
| R2-2 | `REQ-CMPTM-045`, `docs/design/CMPTM-compaction-timing/design-record.md:249` at `0ae060682b` | The requirement states three behaviours and its one test reads none of them. The breaches of the upgrade test stand under no requirement. Raised before as R1-12 (PRINCIPLE-063). | tests, correctness, docs | Minor | Fixed in `b8e1ed1b1d` and `3512622be6` |
| R2-3 | Section 14, `CompactionTimingMetricsTest.testRecordStoresWholeMicroseconds`, `docs/design/CMPTM-compaction-timing/design-record.md:528` at `0ae060682b` | At the highest bucket edge the test fails on a correct build, because REQ-CMPTM-037 brings the next value back to that edge. Name an edge below the highest. | tests, correctness | Minor | Fixed in `5ddb0974ee` |
| R2-4 | Section 14, `CompactionTimingNodesTest.testRestartStartsTheMetricsAtZero`, `docs/design/CMPTM-compaction-timing/design-record.md:532` at `0ae060682b` | REQ-CMPTM-044 says every metric. After the restart the test reads neither the timer of the node nor the two metrics of an index table (PRINCIPLE-063). | tests, correctness | Minor | Fixed in `d57e0d6a45` |
| R2-5 | The paragraph on the registration of a metric in `Requirements`, `docs/design/CMPTM-compaction-timing/design-record.md:159` at `0ae060682b` | The paragraph names one case with no MBean. Section 14 accepts a second, a registration that fails, which REQ-CMPTM-001 to REQ-CMPTM-006 as written do not allow. | correctness, docs | Minor | Fixed in `be42a82bb6` |
| R2-6 | Details of form, item 1, in `5. Idiom and consistency`, `docs/design/CMPTM-compaction-timing/design-record.md:355` at `0ae060682b`, and `Names in the metrics registry`, `docs/design/CMPTM-compaction-timing/page-compaction-timing.md:135` at `0ae060682b` | The registry names of the four table metrics have no requirement and no test, where the two node names now have both (PRINCIPLE-063, PRINCIPLE-082). | correctness, docs | Minor | Fixed in `761077eef0` |
| R2-7 | Item 1 in `10. Threat model and security`, `docs/design/CMPTM-compaction-timing/design-record.md:471` at `0ae060682b`, the Security row in `14. Testing`, `docs/design/CMPTM-compaction-timing/design-record.md:522` at `0ae060682b`, and the sentences on JMX grants in `Reading a timer`, `docs/design/CMPTM-compaction-timing/page-compaction-timing.md:107` at `0ae060682b` | The three sentences on JMX grants have no requirement and no row in the page test. The page now states a grant and a refusal, so the reason for no security test no longer holds as worded. | security, docs, tests | Minor | Fixed in `697ba1119f` |
| R2-8 | Items 1 and 2 in `10. Threat model and security`, `docs/design/CMPTM-compaction-timing/design-record.md:471` at `0ae060682b` | The threat model says that nothing a reader does changes the metrics. A read of the attribute `RecentValues` changes what the next read of it returns, as for every timer of Apache Cassandra. | security, docs | Minor | Fixed in `2f82401e3d` |
| R2-9 | Fact 3 of `Context and problem statement` in DEC-CMPTM-0001, `docs/design/CMPTM-compaction-timing/decisions/DEC-CMPTM-0001-compaction-time-is-measured-for-each-run-of-a-compaction-task-that-completes.md:48` at `0ae060682b` | The move out of a finished repair does not always change the metadata of its sstables: for a transient replica the task marks them obsolete. The outcome holds (PRINCIPLE-078). | correctness | Minor | Fixed in `31ee31f959` |
| R2-10 | Section 14, the test of the automatic sstable upgrade, `CompactionTimingOperationsTest.testEachKindOfCompactionIsTimed`, `docs/design/CMPTM-compaction-timing/design-record.md:529` at `0ae060682b`, and the test of the relocation, `CompactionTimingNodesTest.testRelocationOfAMisplacedSSTableIsTimed`, `docs/design/CMPTM-compaction-timing/design-record.md:532` at `0ae060682b` | Two planned tests repeat the steps of private methods of tests of Apache Cassandra. `LegacySSTableTest` has public methods for the first. The record gives no reason for the second (PRINCIPLE-010). | reviewer | Minor | Fixed in `66bf403aad` |
| R3-1 | `REQ-CMPTM-049`, `docs/design/CMPTM-compaction-timing/design-record.md:257` at `f5211f8db0`, item 1 in `10. Threat model and security`, `docs/design/CMPTM-compaction-timing/design-record.md:475` at `f5211f8db0`, the row of `CompactionTimingPageTest.testPageSaysWhichGrantsCoverTheMBeans` in `14. Testing`, `docs/design/CMPTM-compaction-timing/design-record.md:552` at `f5211f8db0`, and `Reading a timer`, `docs/design/CMPTM-compaction-timing/page-compaction-timing.md:107` at `f5211f8db0` | The sentence on JMX grants does not hold: a superuser reads with no grant, and a grant on a pattern with a wildcard domain covers the MBeans too (PRINCIPLE-041, PRINCIPLE-077). | correctness, security, docs, compliance | Major | Waived by the maintainers: fixed in `847ddd093a`. A separate automated read checked the fix for the maintainers, who decided on its result. |
| R3-2 | The Security row in `14. Testing`, `docs/design/CMPTM-compaction-timing/design-record.md:526` at `f5211f8db0` | The reason for no security test does not make the row empty: the page states grants and a refusal, and the cited tests use no superuser and no wildcard domain. Raised before as R2-7. | tests | Minor | Waived by the maintainers: fixed in `2280f3eeee` and `aed018d5ff`, the second for a wrong citation that the read of the fixes found. A separate automated read checked the fixes for the maintainers, who decided on its result. |
| R3-3 | Section 14, `CompactionTimingOperationsTest.testEachKindOfCompactionIsTimed`, `docs/design/CMPTM-compaction-timing/design-record.md:533` at `f5211f8db0` | The automatic upgrade loop cannot end: background compaction stays off for the legacy table, so no upgrade task is handed out, and the loop has no bound (PRINCIPLE-066). | tests, correctness | Minor | Waived by the maintainers: fixed in `ef7e037be1`. A separate automated read checked the fix for the maintainers, who decided on its result. |
| R3-4 | Section 14, `CompactionTimingUpgradeTest.testMetricsOnEachNodeThroughUpgradeAndRollback`, `docs/design/CMPTM-compaction-timing/design-record.md:537` at `f5211f8db0` | No replication factor or consistency level is named, so mixed requests and the read after the move back can pass without the data of node 1 itself (PRINCIPLE-062). | tests, correctness, compatibility | Minor | Waived by the maintainers: fixed in `3c636561fd`. A separate automated read checked the fix for the maintainers, who decided on its result. |
| R3-5 | Section 14, `CompactionTimingNodesTest.testConcurrentCompactionsAllCount`, `docs/design/CMPTM-compaction-timing/design-record.md:536` at `f5211f8db0` | No step stops the system tables compacting between readings, so the count of the node can differ from the sum of the tables on a correct build (PRINCIPLE-066). | tests, correctness | Minor | Waived by the maintainers: fixed in `10447b1cb3`. A separate automated read checked the fix for the maintainers, who decided on its result. |
| R3-6 | `REQ-CMPTM-045`, `docs/design/CMPTM-compaction-timing/design-record.md:249` at `f5211f8db0`, and `REQ-CMPTM-048`, `docs/design/CMPTM-compaction-timing/design-record.md:255` at `f5211f8db0`, with the row of `REQ-CMPTM-045` in `Coverage`, `docs/design/CMPTM-compaction-timing/ac-coverage.md:84` at `f5211f8db0`, and the row of `REQ-CMPTM-048` in `Coverage`, `docs/design/CMPTM-compaction-timing/ac-coverage.md:87` at `f5211f8db0` | They name Apache Cassandra 5.0.9, where the testing page names the release that `tools/chronitondb/upgrade-source.txt` pins. A moved pin makes them disagree. | compatibility | Minor | Waived by the maintainers: fixed in `76c0dc89f1`. A separate automated read checked the fix for the maintainers, who decided on its result. |
| R3-7 | The table of timer attributes in `Reading a timer`, `docs/design/CMPTM-compaction-timing/page-compaction-timing.md:95` at `f5211f8db0` | The table leaves out `RecentValues` and `RateUnit`, and a read of `RecentValues` changes what the next read returns (PRINCIPLE-077). | docs | Minor | Waived by the maintainers: fixed in `1fa8f9edb3`. A separate automated read checked the fix for the maintainers, who decided on its result. |
| R3-8 | The relocation case, `CompactionTimingNodesTest.testRelocationOfAMisplacedSSTableIsTimed`, `docs/design/CMPTM-compaction-timing/design-record.md:536` at `f5211f8db0` | The record says the test copies no logic of Apache Cassandra, yet it repeats the selection and copy loops of the private stock method. It does not say what it repeats, for the maintainers (PRINCIPLE-010). | correctness, reviewer | Minor | Waived by the maintainers: fixed in `06d4001c09`. A separate automated read checked the fix for the maintainers, who decided on its result. The maintainers confirm the two repeated loops at the merge. |
| R3-9 | The sentences on JMX grants in `Reading a timer`, `docs/design/CMPTM-compaction-timing/page-compaction-timing.md:107` at `f5211f8db0` | They name no permission: a read needs `SELECT`, `values` needs `EXECUTE`, and a listing needs `DESCRIBE`. | docs | Nit | Waived by the maintainers: fixed in `bfcaa888ff`. A separate automated read checked the fix for the maintainers, who decided on its result. |
| R3-10 | The rows of `REQ-CMPTM-005` and `REQ-CMPTM-006` in `Coverage`, `docs/design/CMPTM-compaction-timing/ac-coverage.md:44` at `f5211f8db0` | Test 1 checks an index named like a metric, but these rows do not list `testNamesLikeAMetricHoldTheirMetrics`. | docs | Nit | Waived by the maintainers: fixed in `d03af104d9`. A separate automated read checked the fix for the maintainers, who decided on its result. |
| R3-11 | `Names in the metrics registry`, `docs/design/CMPTM-compaction-timing/page-compaction-timing.md:142` at `f5211f8db0` | The page names one case of a metric with no MBean, a disabled registration. The record names a second, a refused registration. | docs | Nit | Waived by the maintainers: fixed in `e8affc41d0`. A separate automated read checked the fix for the maintainers, who decided on its result. |
| W3-1 | The paragraph on what an operator sees in `3. Apache Cassandra behaviour preservation`, `docs/design/CMPTM-compaction-timing/design-record.md:287` at `a2530881c3`, and the Security row of `14. Testing`, `docs/design/CMPTM-compaction-timing/design-record.md:526` at `a2530881c3` | Once the new MBeans exist, a role whose grants cover only Apache Cassandra domains is refused a JMX query by a wildcard domain pattern. The record says operators see no change and plans no delta or NEWS line (PRINCIPLE-002). | compatibility, correctness, docs, security, compliance | Major | Fixed in `a2e13dc720` and `1cdd4d06ca` and `c48eeab2de` |
| W3-2 | The Security row of `14. Testing`, `docs/design/CMPTM-compaction-timing/design-record.md:526` at `a2530881c3` | No planned test runs the pattern query with and without the new MBeans, or a GRANT on the keyspace pattern of the page before and after the keyspace holds a table. The cited stock tests stub the MBean server (PRINCIPLE-067). | tests | Major | Fixed in `11286d5f40` and `f5c50fc8c6` and `eeb2536f7b` |
| W3-3 | The `Exceptions` row, `docs/design/CMPTM-compaction-timing/design-record.md:34` at `a2530881c3`, and the last paragraph of `2. Decisions implemented`, `docs/design/CMPTM-compaction-timing/design-record.md:273` at `a2530881c3`, against test 5 of `14. Testing`, `docs/design/CMPTM-compaction-timing/design-record.md:536` at `a2530881c3` | Section 14 says the relocation test repeats two loops of a private stock test method against PRINCIPLE-010. The Exceptions row says None and section 2 says the record departs from no principle, so the index does not list it. | correctness, docs, reviewer | Major | Fixed in `377d23b778` |
| W3-4 | Item 5 of `9. Compatibility`, `docs/design/CMPTM-compaction-timing/design-record.md:465` at `a2530881c3`, and `Nodes without the metrics`, `docs/design/CMPTM-compaction-timing/page-compaction-timing.md:163` at `a2530881c3` | Moving back is said to need no step. A GRANT on the keyspace pattern is refused on a node without the feature or for a keyspace with no table, and its REVOKE is refused after a move back. | compatibility, correctness, docs, security, compliance | Minor | Fixed in `7efbc45f28` |
| W3-5 | Item 3 of `9. Compatibility`, `docs/design/CMPTM-compaction-timing/design-record.md:463` at `a2530881c3`, and `Nodes without the metrics`, `docs/design/CMPTM-compaction-timing/page-compaction-timing.md:163` at `a2530881c3` | With the JMX authorisation on, a node without the feature answers Access Denied to a role whose grants do not cover the name. The record and the page say the client is told the MBean does not exist. | compatibility, correctness, docs, security, compliance | Minor | Fixed in `8a28dc896c` |
| W3-6 | The grants paragraph of `Reading a timer`, `docs/design/CMPTM-compaction-timing/page-compaction-timing.md:109` at `a2530881c3`, and item 1 of `10. Threat model and security`, `docs/design/CMPTM-compaction-timing/design-record.md:475` at `a2530881c3` | DESCRIBE is named for a query of names only. It is needed for `getMBeanInfo`, `isRegistered`, `getInstanceOf` and `isInstanceOf` too, and a query with no name needs it on all MBeans (PRINCIPLE-077). | correctness, docs, security, compliance | Minor | Fixed in `bf40796fd2` |
| W3-7 | Test 5, `CompactionTimingNodesTest.testConcurrentCompactionsAllCount`, `docs/design/CMPTM-compaction-timing/design-record.md:536` at `a2530881c3` | After the wait that the fix of R3-5 added, more than the four tasks can change a count. A background task handed out before compaction is turned off, but not yet begun, passes the wait (PRINCIPLE-066). | correctness | Minor | Fixed in `6479907689` and `b4f82da4cd` and `42cf41ae1c` |
| W3-8 | Test 2, `CompactionTimingOperationsTest.testRunThatDoesNotCompleteIsNotTimed`, `docs/design/CMPTM-compaction-timing/design-record.md:533` at `a2530881c3` | The injected throw of the history write is not limited to the third case and undone after it, so two other methods of the class can fail on a correct build by run order (PRINCIPLE-066). | tests, correctness | Minor | Fixed in `9d2c45d744` |
| W3-9 | The text before the table of page texts in `14. Testing`, `docs/design/CMPTM-compaction-timing/design-record.md:539` at `a2530881c3`, and `testPageGivesTheRangeOfTheHistogram`, `docs/design/CMPTM-compaction-timing/design-record.md:545` at `a2530881c3` | No rule says where a matched text ends. That text ends in a colon on the page, before a list, so one matcher fails the planned page and another misses the breach. | tests, docs | Minor | Fixed in `afa2541b28` |
| W3-10 | The rows `RecentValues` and `RateUnit` of the timer table, `docs/design/CMPTM-compaction-timing/page-compaction-timing.md:103` at `a2530881c3` | The rows that the fix of R3-7 added have no requirement, no page test row and no coverage row, so the page can drop them with every test passing (PRINCIPLE-077). | docs | Minor | Fixed in `e173740b2b` |
| W3-11 | Item 4 of `9. Compatibility`, `docs/design/CMPTM-compaction-timing/design-record.md:464` at `a2530881c3` | It cites REQ-CMPTM-044 for keeping the metrics in memory only, and that requirement says only that they start at zero. | docs, compliance | Minor | Fixed in `5b5767d121` |
| W3-12 | Test 6, `CompactionTimingUpgradeTest`, `docs/design/CMPTM-compaction-timing/design-record.md:537` at `a2530881c3` | The setup and the breaches spell out 5.0.9, where REQ-CMPTM-045 and REQ-CMPTM-048 name the release that the pin file gives. | correctness, compatibility, docs | Nit | Fixed in `1f54b27df2` |

1. **Fixed in `<hash>`**: the commit that fixes the finding, a commit of the pull request's branch. Several commits are joined with "and". A finding on the pull request's title or body is "Fixed in the pull request title" or "body".
2. **Accepted: `<reason>`**: the work product stays as it is, for the reason given. The reviewer judges the reason in the next round.
3. **Waived by `<the maintainers>`: `<reason>`**: the maintainers decided the finding needs no change, as "the maintainers" or "a maintainer, `<GitHub username>`". A waiver counts only as a maintainer's line in the set form on the pull request, such as `Waived: R1-3`: see [branching-and-review.md](../process/branching-and-review.md#the-review-record), item 4. Until then the disposition is Open.
4. **Open: `<what settles it>`**: no disposition yet, while the maintainers decide. A clean review leaves none open from an earlier round.

## 3. Decisions

### D1. Which registry name do the node metrics get?

- **Raised by:** R1-4.
- **Options:** A. The name as written, with no scope. B. The name with the scope `all` at its end.
- **Chosen:** B. The name with the scope `all` at its end.
- **Reason:** It is the form in which Apache Cassandra holds the total of a table metric over all tables (PRINCIPLE-060), and a release that ships the names fixes them for the line (PRINCIPLE-082).
- **Decided by:** the maintainers, 2026-12-19, `DEC-CMPTM-0009` in `docs/design/CMPTM-compaction-timing/decisions/`.

### D2. Where does the stripe count that the requirements cover end?

- **Raised by:** R1-9.
- **Options:** A. Where the histograms of Apache Cassandra still update. B. At a number, 453,168.
- **Chosen:** A. Where the histograms of Apache Cassandra still update.
- **Reason:** A timer of the feature has a reservoir of the kind those histograms have, so the limit holds with no number. A number would follow from arithmetic of Apache Cassandra that an import can change (PRINCIPLE-054).
- **Decided by:** the maintainers, 2026-12-19, `DEC-CMPTM-0004` in `docs/design/CMPTM-compaction-timing/decisions/`.

### D3. Does the reference page name the limit on the stripe count?

- **Raised by:** R1-16.
- **Options:** A. Yes, as one known limitation, with a requirement of the page and its test. B. No, the design record alone says it.
- **Chosen:** A. Yes, as one known limitation, with a requirement of the page and its test.
- **Reason:** The page then documents the cause of an error at the end of a compaction with the metrics (PRINCIPLE-077). The sentence adds no check and no guard.
- **Decided by:** the maintainers, 2026-12-19, `DEC-CMPTM-0004` in `docs/design/CMPTM-compaction-timing/decisions/`.

### D4. How does the design record go on after its third review round?

- **Raised by:** R3-1 to R3-11, the findings of the third review round, the last round the cap of three allows.
- **Options:** A. Fix all eleven findings, and a maintainer reads the fixes. B. Fix the major only, and waive the ten others. C. Waive all eleven, and merge the record as it stands.
- **Chosen:** A. Fix all eleven findings, and a maintainer reads the fixes.
- **Reason:** Each finding is a small change of text, and without it a requirement that is false about access, or a planned test that cannot end, would reach the code (PRINCIPLE-041, PRINCIPLE-077, PRINCIPLE-066). No review round is left after the third, so the fixes get a separate read in place of a fourth.
- **Decided by:** the maintainers, 2026-12-22.

### D5. How does the design record go on after the read of its round 3 fixes?

- **Raised by:** W3-1 to W3-12, the findings of the read of the fixes of R3-1 to R3-11, after the last review round that the cap of three allows.
- **Options:** A. Fix all twelve findings, each in its own commit, and a maintainer reads the fixes before their waiver is asked. B. Fix the three majors, and waive the nine others. C. Waive all twelve, and merge the record as it stands.
- **Chosen:** A. Fix all twelve findings, each in its own commit, and a maintainer reads the fixes before their waiver is asked.
- **Reason:** Without the fixes the record would say that operators see no change where the node refuses a JMX query, and planned tests could fail on a correct build or miss a breach (PRINCIPLE-002, PRINCIPLE-066, PRINCIPLE-067). No review round is left after the third.
- **Decided by:** the maintainers, 2026-12-22.

### D6. Does the refused JMX query by a pattern stay with no switch, named with its remedy?

- **Raised by:** W3-1.
- **Options:** A. Keep the refusal with no switch, and name it with its remedy in the record, the reference page, the delta entry and the NEWS entry. B. Keep the refusal with no switch, name nothing, and confirm it at the merge.
- **Chosen:** A. Keep the refusal with no switch, and name it with its remedy in the record, the reference page, the delta entry and the NEWS entry.
- **Reason:** The refusal is a difference in what an operator sees over JMX, which the release notes record and which needs no switch, and an operator who meets `Access Denied` finds its cause and the grant that ends it on the reference page (PRINCIPLE-002, PRINCIPLE-077). The feature keeps no switch and no setting, as `DEC-CMPTM-0004` decides.
- **Decided by:** the maintainers, 2026-12-22.

## 4. Limits

Round 2 did not read how the merge of the line into the branch resolved two generated index pages, and it did not read the signatures of the commits: the review's read access to the repository showed neither. The check of the generated index pages passed at `0ae060682b`.

## 5. Exit decision

Open.

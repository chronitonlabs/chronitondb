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
| Status | Open |
| Work product | Design record: `docs/design/PAUSE-gc-pauses-view/design-record.md` |
| Pull request | #238 |
| Version reviewed | `80d5f7f3be` |
| Review type | Technical review (ISO/IEC 20246) |
| Reviewer | The project's review App |
| Author | Designer: chronitondb-agent |
| Decision maker | The maintainer who merges the pull request |
| References | Issue #237. The design record `docs/design/PAUSE-gc-pauses-view/design-record.md`, its coverage file `docs/design/PAUSE-gc-pauses-view/ac-coverage.md`, the page skeleton `docs/design/PAUSE-gc-pauses-view/page-jvm-gc-pauses.md` and the decision records DEC-PAUSE-0001 to DEC-PAUSE-0004 under `docs/design/PAUSE-gc-pauses-view/decisions/`. |

A review record has no version. Its history is the commits of this file.

Location: `docs/reviews/<work>.md`, where `<work>` is the pull request's branch without its first part, `agent/` or a username, and without the line. An import branch keeps its first part, as `import-`. Process: [branching-and-review.md](../process/branching-and-review.md#the-review-record). Structure: the review record of ISO/IEC 20246 and the review report and anomaly list of IEEE 1028. The review record of a security fix is not committed to the branch that lands: it is kept in the private advisory and stays there after disclosure, see [security.md](../process/security.md#private-until-disclosure).

Only the project's own automation keeps this record: it is the committed record of the review of a pull request the automation wrote. An outside contributor writes none, and on such a pull request the verdict's own review comment for the round carries the findings, one row for each finding. The author keeps this record current and commits it with the change: when the pull request opens, after each review round and after the last one. It states in the third person what each round found, what was done about each finding and what the maintainers decided.

## Contents

- [1. Rounds](#1-rounds)
- [2. Anomaly list](#2-anomaly-list)
- [3. Decisions](#3-decisions)
- [4. Limits](#4-limits)
- [5. Exit decision](#5-exit-decision)

## 1. Rounds

| Round | Date | Version reviewed | Scope | Verdict | Blockers | Majors | Minors | Nits |
|---|---|---|---|---|---|---|---|---|
| 1 | 2026-12-30 | `80d5f7f3be` | The whole change | Changes requested | 0 | 8 | 20 | 5 |

## 2. Anomaly list

One row per finding, in the reviewer's order. The id is `R<round>-<number>`. A finding raised again in a later round gets a new id and names the earlier one. The source says which checklist raised the finding, or that the security engineer's review did. On Critical risk work the security engineer's findings reach the record only through the reviewer, and stand here as rows like any other.

| Id | Location | Description | Source | Classification | Disposition |
|---|---|---|---|---|---|
| R1-1 | `The interval`, `docs/design/PAUSE-gc-pauses-view/page-jvm-gc-pauses.md:78` at `80d5f7f3be` | A partly concurrent collector's inflated first pause lands in its first collection's interval after the listener starts, which can be any interval, as `GCInspector.GCState.lastGcTotalDuration`, `GCInspector.java:115` and 250 to 253 at `f32d07feeee9`, shows. Fix the page, REQ-PAUSE-033, coverage row, DEC-PAUSE-0004. | correctness | Major | Open: to fix in this round |
| R1-2 | `Section 3, no switch`, `docs/design/PAUSE-gc-pauses-view/design-record.md:246` at `80d5f7f3be` | Says nothing needs a switch, while exception 2 says nothing turns off the hook on a stock path that runs at every collection. Address the named risk limb of PRINCIPLE-016, or name it in Exceptions. | compatibility | Major | Open: to fix in this round |
| R1-3 | `Section 14`, `docs/design/PAUSE-gc-pauses-view/design-record.md:452` at `80d5f7f3be` | No planned test through running nodes shows a real collection reaching the row, or gcstats staying stock after the refactor (REQ-PAUSE-009, REQ-PAUSE-029). JvmViewsOnTheRealJvmTest shows it can be driven. | tests | Major | Open: to fix in this round |
| R1-4 | `JvmGcPausesRowsTest`, `docs/design/PAUSE-gc-pauses-view/design-record.md:469` at `80d5f7f3be` | Shared state needs concurrent clients through running nodes (testing.md rule 3 row 8). Only a unit test with no node is planned, and no exception is stated. | tests | Major | Open: to fix in this round |
| R1-5 | `JvmGcPausesTableTest`, `docs/design/PAUSE-gc-pauses-view/design-record.md:468` at `80d5f7f3be` | Write and truncation refusals (REQ-PAUSE-017) and another key (REQ-PAUSE-011) are planned only on one CQLTester node. Rule 3 row 1 asks for every client error on a cluster. | tests | Major | Open: to fix in this round |
| R1-6 | `REQ-PAUSE-012`, `docs/design/PAUSE-gc-pauses-view/design-record.md:172` at `80d5f7f3be` | No planned test reads a token range that leaves out `local` and checks the interval stays open (testing.md rule 5, PRINCIPLE-063). | tests | Major | Open: to fix in this round |
| R1-7 | `JvmGcPausesListenerTest`, `docs/design/PAUSE-gc-pauses-view/design-record.md:470` at `80d5f7f3be` | The INFO, WARN and status log checks of REQ-PAUSE-030 need real collections of at least 2 or 3 ms, which the machine decides (PRINCIPLE-066). Plan a notification with a set duration. | tests | Major | Open: to fix in this round |
| R1-8 | `Section 14`, `docs/design/PAUSE-gc-pauses-view/design-record.md:450` at `80d5f7f3be` | Testing.md rule 5 lists a node down. The plan has no such test and no stated reason it cannot occur. | tests | Major | Open: to fix in this round |
| R1-9 | `REQ-PAUSE-009`, `docs/design/PAUSE-gc-pauses-view/design-record.md:166` at `80d5f7f3be` | Stated with no condition, but a throw before the hook, such as from StatusLogger.log, leaves gcstats with a duration the interval lacks. Add the condition and name the case. | correctness | Minor | Open: to fix in this round |
| R1-10 | `Where problems could occur, problem 2`, `docs/design/PAUSE-gc-pauses-view/design-record.md:548` at `80d5f7f3be` | Still says a throw of the hook skips the log, status log and deletions, but the hook is now last. State what a throw from the last statement does. | correctness, docs | Minor | Open: to fix in this round |
| R1-11 | `Filtered read`, `docs/design/PAUSE-gc-pauses-view/design-record.md:144` at `80d5f7f3be` | `SELECT COUNT(*)` and `SELECT key` also end the interval and show no counts. A key slice such as `WHERE key > 'm'` likely does too, needs verification by a table test. Name them or rule them out. | correctness | Minor | Open: to fix in this round |
| R1-12 | `Listener did not start`, `docs/design/PAUSE-gc-pauses-view/page-jvm-gc-pauses.md:89` at `80d5f7f3be` | A failure part way through registration still counts some collectors and gcstats answers. With MBean registration disabled the table shows 0 with no WARN. Page and DEC-PAUSE-0004 item 2 overstate. | correctness, compatibility | Minor | Open: to fix in this round |
| R1-13 | `Moving back`, `docs/design/PAUSE-gc-pauses-view/page-jvm-gc-pauses.md:123` at `80d5f7f3be` | Leans on the memory pools page, which says its account holds for that table only, and leaves out that no node accepts the REVOKE once all moved back (PRINCIPLE-003). | compatibility | Minor | Open: to fix in this round |
| R1-14 | `Section 3, PRINCIPLE-018 sentence`, `docs/design/PAUSE-gc-pauses-view/design-record.md:256` at `80d5f7f3be` | Answers only the shared state limb of PRINCIPLE-018, not work done without being asked. Say the line has no release yet, or which limb applies. | compatibility | Minor | Open: to fix in this round |
| R1-15 | `Section 10 item 3`, `docs/design/PAUSE-gc-pauses-view/design-record.md:422` at `80d5f7f3be` | Who may read the table leaves out SELECT ON ALL TABLES IN KEYSPACE system_views, which the stock check accepts. Add it to section 10, the tests of REQ-PAUSE-016 and the page. | security | Minor | Open: to fix in this round |
| R1-16 | `REQ-PAUSE-030`, `docs/design/PAUSE-gc-pauses-view/design-record.md:208` at `80d5f7f3be` | Joins three behaviours, log line, status log and deletions, in one id. Split them (PRINCIPLE-063). | correctness | Minor | Open: to fix in this round |
| R1-17 | `What counts as a pause`, `docs/design/PAUSE-gc-pauses-view/page-jvm-gc-pauses.md:87` at `80d5f7f3be` | The page leaves out the known limit at record line 444: ZGC and Shenandoah stopped time inside a cycle is counted twice. Add it with a page requirement and test. | docs | Minor | Open: to fix in this round |
| R1-18 | `Top of file`, `docs/design/PAUSE-gc-pauses-view/page-jvm-gc-pauses.md:1` at `80d5f7f3be` | The skeleton has no `title` and `description` frontmatter, which the shipped sibling pages carry. | docs | Minor | Open: to fix in this round |
| R1-19 | `Whole page`, `docs/design/PAUSE-gc-pauses-view/page-jvm-gc-pauses.md:97` at `80d5f7f3be` | The six failures are spread over five sections. Add one failure table as the sibling pages have. | docs | Minor | Open: to fix in this round |
| R1-20 | `Revision history`, `docs/design/PAUSE-gc-pauses-view/design-record.md:40` at `80d5f7f3be` | Version 1 is dated 2026-12-29 but names DEC-PAUSE-0004 of 2026-12-30. Fix the date or add a version. | docs | Minor | Open: to fix in this round |
| R1-21 | `REQ-PAUSE-009 row`, `docs/design/PAUSE-gc-pauses-view/ac-coverage.md:48` at `80d5f7f3be` | Needs verification: the planned test may not tell the adjusted duration from the raw one on a first full collection. Settle by running full collections before the GCInspector is built. | tests | Minor | Open: to fix in this round |
| R1-22 | `REQ-PAUSE-004 to 007 rows`, `docs/design/PAUSE-gc-pauses-view/ac-coverage.md:43` at `80d5f7f3be` | Column values map only to unit tests with no node. Let JvmGcPausesNodesTest assert exact values and name it there. | tests | Minor | Open: to fix in this round |
| R1-23 | `Section 14`, `docs/design/PAUSE-gc-pauses-view/design-record.md:448` at `80d5f7f3be` | Testing.md rule 3 rows are not stated one by one with why each other row does not apply. | tests | Minor | Open: to fix in this round |
| R1-24 | `Tests for this change`, `docs/design/PAUSE-gc-pauses-view/design-record.md:495` at `80d5f7f3be` | JvmViewsOnTheRealJvmTest is listed as a test of the change though no line of it changes. Keep it under suites at risk only. | tests | Minor | Open: to fix in this round |
| R1-25 | `Section 9 item 6`, `docs/design/PAUSE-gc-pauses-view/design-record.md:399` at `80d5f7f3be` | Rollback with a grant left or a prepared statement on the table has no planned test, as DataDirectoriesUpgradeTest has. | tests | Minor | Open: to fix in this round |
| R1-26 | `JvmGcPausesListenerTest`, `docs/design/PAUSE-gc-pauses-view/design-record.md:470` at `80d5f7f3be` | StatusLogger.log is replaced by a stand in, and no reason is given why the real one cannot run (testing.md rule 2). | tests | Minor | Open: to fix in this round |
| R1-27 | `JvmGcPausesRowsTest`, `docs/design/PAUSE-gc-pauses-view/design-record.md:469` at `80d5f7f3be` | A zero duration, which the listener can pass, is never added. An add that skipped 0 would pass. | tests | Minor | Open: to fix in this round |
| R1-28 | `Touches row`, `docs/design/PAUSE-gc-pauses-view/design-record.md:33` at `80d5f7f3be` | Leaves out stock behaviour, though the record adds a hook and a refactor in GCInspector on a path that runs at every collection. | correctness | Minor | Open: to fix in this round |
| R1-29 | `References row`, `docs/design/PAUSE-gc-pauses-view/design-record.md:28` at `80d5f7f3be` | First use of Apache Cassandra has no registered mark here, on the page and in the decision records. | docs | Nit | Open: to fix in this round |
| R1-30 | `Consequences`, `docs/design/PAUSE-gc-pauses-view/decisions/DEC-PAUSE-0003-the-gc-pauses-table-stays-at-normal-risk.md:64` at `80d5f7f3be` | Calls itself the fifth such departure. It is the sixth, and DEC-SNTCH-0004 is left out. | correctness | Nit | Open: to fix in this round |
| R1-31 | `REQ-PAUSE-001 row`, `docs/design/PAUSE-gc-pauses-view/ac-coverage.md:40` at `80d5f7f3be` | testBuildingTheTableTakesNothing cannot prove REQ-PAUSE-001. Map it to its own requirement or problem 1 only. | correctness | Nit | Open: to fix in this round |
| R1-32 | `Prior art point 1`, `docs/design/PAUSE-gc-pauses-view/design-record.md:272` at `80d5f7f3be` | Trunk's assumeGCIsOldGen returns false for ZGC Minor Cycles, and isConcurrentPhase also picks the status log threshold. | correctness | Nit | Open: to fix in this round |
| R1-33 | `StreamingVirtualTable citation`, `docs/design/PAUSE-gc-pauses-view/design-record.md:297` at `80d5f7f3be` | `duration_millis bigint` is at line 45, not 44. | correctness | Nit | Open: to fix in this round |

## 3. Decisions

No decisions.

## 4. Limits

None.

## 5. Exit decision

Open.

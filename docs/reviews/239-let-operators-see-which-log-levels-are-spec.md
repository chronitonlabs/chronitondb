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

# Review record: feature spec of #239 Let operators see which log levels are active on a node from CQL

| Field | Value |
|---|---|
| Title | Review record: feature spec of #239 Let operators see which log levels are active on a node from CQL |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Closed |
| Work product | Feature spec: `docs/design/LOGLV-logging-levels-view/feature-spec.md` |
| Pull request | #241 |
| Version reviewed | `8edb27abb3` |
| Review type | Technical review (ISO/IEC 20246) |
| Reviewer | The project's review App |
| Author | Architect: chronitondb-agent |
| Decision maker | The maintainer who merges the pull request |
| References | Issue #239. The feature spec `docs/design/LOGLV-logging-levels-view/feature-spec.md` and its decision records `DEC-LOGLV-0001` to `DEC-LOGLV-0006` under `docs/design/LOGLV-logging-levels-view/decisions/`. |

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
| 1 | 2026-12-31 | `93d7fa0a88` | The whole change | Changes requested | 0 | 4 | 11 | 0 |
| 2 | 2026-12-31 | `534c39a31a` | The whole change | Clean | 0 | 0 | 13 | 1 |
| 3 | 2027-01-01 | `ef99209a11` | The whole change | Changes requested | 0 | 1 | 1 | 0 |
| W3 | 2027-01-01 | `8edb27abb3` | The waiver pass of the commits since `ef99209a11` | Changes requested | 0 | 0 | 1 | 0 |

## 2. Anomaly list

One row per finding, in the reviewer's order. The id is `R<round>-<number>`. A finding of a waiver pass has the id `W<round>-<number>`, and the Round cell of its row in the rounds is `W<round>`. A finding raised again in a later round gets a new id and names the earlier one. The source says which checklist raised the finding, or that the security engineer's review did. On Critical risk work the security engineer's findings reach the record only through the reviewer, and stand here as rows like any other.

| Id | Location | Description | Source | Classification | Disposition |
|---|---|---|---|---|---|
| R1-1 | FREQ-LOGLV-011 of `3. Feature requirements`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:243` at `93d7fa0a88` | The closed list of exceptions cannot hold: each read counts in the statement metrics and the queries view, and an enabled log table appender stores the ERROR line. Name them, and add tests. | correctness, compatibility | Minor | Fixed in `696f51afc5` |
| R1-2 | Problem 4 of `4.1 Test plan`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:276` at `93d7fa0a88` | No test shows that `nodetool setlogginglevel` with no arguments returns as before when the view cannot take its copy during that reload. | compatibility | Minor | Fixed in `21d99720bf` |
| R1-3 | FREQ-LOGLV-016 of `3. Feature requirements`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:253` at `93d7fa0a88` | A read that took the old copy and still runs when the reset starts marks cleared levels wrongly. The spec must say that a read overlapping the window fails, with a test. | correctness | Major | Fixed in `c0c1ab862d` |
| R1-4 | FREQ-LOGLV-007 of `3. Feature requirements`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:138` at `93d7fa0a88` | The file check can reload before or during the first copy, and a jmxConfigurator element can set levels earlier. The spec must say what the first copy does then, and correct point 1. | correctness | Major | Fixed in `1c3e97946c` |
| R1-5 | The configured levels of `2.2 Building blocks`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:136` at `93d7fa0a88` | A reset of the logger context may give ROOT a level the file does not give. DEC-LOGLV-0004 line 51 and section 2.5 item 1 disagree on what the copy holds. | correctness | Minor | Fixed in `7acd647f38` |
| R1-6 | FREQ-LOGLV-012 of `3. Feature requirements`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:245` at `93d7fa0a88` | "First copy could not be taken" has no defined trigger and no test, and nothing requires that it leaves the start running. | correctness | Minor | Fixed in `91d3b5acfe` and `50d48ca31a` |
| R1-7 | The reload of `2.2 Building blocks`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:150` at `93d7fa0a88` | The start of the window is defined only for the reload by nodetool, so FREQ-LOGLV-016 cannot be checked for the file check. Bound it, or leave it to the design record. | correctness | Minor | Fixed in `0ca6ddf0cf` |
| R1-8 | Option 6 of `Considered options`, `docs/design/LOGLV-logging-levels-view/decisions/DEC-LOGLV-0006-a-read-of-the-logging-levels-view-reads-afresh-and-fails-as-a-server-error.md:75` at `93d7fa0a88` | Expected failures logged at ERROR on each read depart from the edge of PRINCIPLE-036. State the exception with its bound and log content in sections 2.8 and 11 and the description. Section 2.5 item 5 calls them unexpected. | correctness, docs | Major | Fixed in `a5802824a1` |
| R1-9 | Item 5 of `2.5 Cross cutting concepts`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:186` at `93d7fa0a88` | A failed unprepared read logs two ERROR lines, from `QueryMessage.execute` and `ErrorMessage.fromException`, and a prepared one logs one. The client message starts with the class name. Fix 2.5, 4.1, fact 16 and DEC-LOGLV-0006. | correctness | Major | Fixed in `50184bae59` |
| R1-10 | FREQ-LOGLV-013 of `3. Feature requirements`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:247` at `93d7fa0a88` | The page need not say that each failed read writes ERROR lines, also for a polling client, though section 2.5 item 5 says it will. | docs | Minor | Fixed in `11553c517e` |
| R1-11 | FREQ-LOGLV-013 and FREQ-LOGLV-014 of `3. Feature requirements`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:247` at `93d7fa0a88` | The page requirements lack a table of each failure with its error, the grant a reader needs, and whether rollback has a point of no return. | docs | Minor | Fixed in `69c84ba42e` |
| R1-12 | `7.4 Rollback path`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:312` at `93d7fa0a88` | Rollback omits that a node without the view warns at start for each prepared statement on it and removes it, `QueryProcessor.preloadPreparedStatements`. | compatibility | Minor | Fixed in `247b658dab` |
| R1-13 | Risk R2 of `9. Risks`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:329` at `93d7fa0a88` | A table of the same name from Apache Cassandra can merge with no git conflict. The duplicate name check in `Tables.Builder.add` stops the start instead. Name that guard and its test. | compatibility | Minor | Fixed in `24c49de53a` |
| R1-14 | `7.5 Runbook entries`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:318` at `93d7fa0a88` | The New features, Upgrading and Moving back entries in `NEWS-chronitondb.txt` that earlier views have are not planned. | compatibility | Minor | Fixed in `3dedc145e9` |
| R1-15 | Code facts of `12. Prior art`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:381` at `93d7fa0a88` | Citations: imports cited by class name, two symbols on one line in DEC-LOGLV-0002, commits apart from file and line in facts 1 to 16 and two decision records, no symbol for `conf/logback.xml:25`, no files in the column of newer branches. | correctness | Minor | Fixed in `d6a41c1c95` |
| R2-1 | FREQ-LOGLV-017 of `3. Feature requirements`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:269` at `534c39a31a` | Covers only the code that takes the copy. Feature code at the start of the reload window also runs inside the stock reset. Needs verification: widen it to every hook on the apply of logback. | compatibility | Minor | Fixed in `1ad53cd399` |
| R2-2 | Problem 4 of `4.1 Test plan`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:292` at `534c39a31a` | No test that a copy which throws during a reload by the file check leaves the file check working. Needs verification: whether logback survives a listener that throws. | compatibility | Minor | Fixed in `a7f4fe3352` |
| R2-3 | Item 7 of `2.5 Cross cutting concepts` and FREQ-LOGLV-011, `docs/design/LOGLV-logging-levels-view/feature-spec.md:193` at `534c39a31a` | The closed list misses the row a prepared statement writes to `system.prepared_statements` and the session of a traced statement in `system_traces`. Item 7 cites fact 17 for DESCRIBE, which it lacks. Gap of R1-1. | correctness | Minor | Fixed in `4492cd7789` |
| R2-4 | Item 2 of `Decision outcome`, `docs/design/LOGLV-logging-levels-view/decisions/DEC-LOGLV-0006-a-read-of-the-logging-levels-view-reads-afresh-and-fails-as-a-server-error.md:78` at `534c39a31a` | The decision ends the window when the apply ends. The spec ends it when the copy is replaced. Use the definition of the spec. | correctness | Minor | Fixed in `5795ab133b` |
| R2-5 | FREQ-LOGLV-006 of `3. Feature requirements`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:247` at `534c39a31a` | Still says the copy takes the levels the configuration gives, so read literally ROOT is always marked. Point it at the configured level of section 2.2. Gap of R1-5. | correctness | Minor | Fixed in `0a4b90b804` |
| R2-6 | Problem 2 of `4.1 Test plan`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:290` at `534c39a31a` | The overlap test passes a build that only checks for a reload under way at listing time. Add a reload that starts and ends while the read is held. Gap of R1-3. | correctness | Minor | Fixed in `f9e7cfef30` |
| R2-7 | FREQ-LOGLV-017 and problem 4 of `4.1 Test plan`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:292` at `534c39a31a` | No test that a read fails, rather than marks against the old copy, after a later apply could not take its copy. Gap of R1-6. | correctness | Minor | Fixed in `312954b083` |
| R2-8 | The reload of `2.2 Building blocks`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:155` at `534c39a31a` | A reload that starts and never finishes, as from a broken file, leaves every read failing. Not stated, tested or in the failure table. Needs verification of the behaviour of logback. | correctness | Minor | Fixed in `455edfd9ab` |
| R2-9 | When it fires of `2.8 Feature class and switches` and item 5 of `2.5 Cross cutting concepts`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:223` at `534c39a31a` | Calls a copy that throws an expected failure, though it is a defect of the node. Only the two other cases need the exception to PRINCIPLE-036. | docs | Minor | Fixed in `e971a83128` |
| R2-10 | FREQ-LOGLV-014 of `3. Feature requirements`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:263` at `534c39a31a` | The page and the Moving back note leave out the WARN lines a node writes at start for prepared statements on the view, and that a grant left behind applies again if a node gets the view back. | docs | Minor | Fixed in `b0a00e99f1` |
| R2-11 | The configured levels of `2.2 Building blocks`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:136` at `534c39a31a` | The ROOT rule cites risk R1, which does not name it. Section 11 and FREQ-LOGLV-013 leave it out, so the page never states it. | docs | Minor | Fixed in `563233bd2f` |
| R2-12 | Code facts of `12. Prior art`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:404` at `534c39a31a` | Fact 9 cites the check with no symbol, which is `ClientState.ensurePermission`. Fact 5 gives trunk with no project. The cells of facts 13, 15, 16, 17 and 19 for cassandra-6.0 and trunk put the tree first. Gap of R1-15. | correctness | Minor | Fixed in `570a9f574c` |
| R2-13 | Fact 14 of `12. Prior art`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:409` at `534c39a31a` | For cassandra-6.0 and trunk, `StorageService.registerMBeans` is public with no caller in its file, so registration after the views are built is not shown. Limit the claim to the line and cassandra-5.0. | correctness | Minor | Fixed in `c6432e7d2e` |
| R2-14 | FREQ-LOGLV-007 and FREQ-LOGLV-017 of `3. Feature requirements`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:249` at `534c39a31a` | Each second sentence repeats another requirement, so each id states two behaviours (PRINCIPLE-063). Point to the other id. | correctness | Nit | Fixed in `c2b0400d82` |
| R3-1 | Problem 2 of `4.1 Test plan`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:290` at `ef99209a11` | The test of a start hook that throws sets no runtime level first, so it passes a build whose throw stops the apply. Problem 4 runs the nodetool and file check paths only for the copy code. | compatibility | Major | Waived by the maintainers: fixed in `3dcc591d14`. |
| R3-2 | A copy that could not be taken of `2.2 Building blocks`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:149` at `ef99209a11` | A read still running during an apply whose start hook threw can end before that apply ends and mark against the old copy, against FREQ-LOGLV-016 and DEC-LOGLV-0006. | correctness | Minor | Waived by the maintainers: fixed in `0c03e436de`. |
| W3-1 | Problem 2 of `4.1 Test plan`, `docs/design/LOGLV-logging-levels-view/feature-spec.md:290` at `8edb27abb3` | The two new tests of a start hook that throws say only "the next apply", yet expect a reset. Name the apply, as `nodetool setlogginglevel` with no logger and no level makes it, as problem 4 does. | correctness | Minor | Waived by the maintainers: fixed in `e5f41200f7`. A separate automated read checked the fix for the maintainers, who decided on its result. |

## 3. Decisions

No decisions.

## 4. Limits

Round 1 did not read the claims on the newer Apache Cassandra branches or the claims of the same lines at the base: those trees were not readable in the review tree. Round 2 read them, and read the whole change.

## 5. Exit decision

Accept: the waiver pass of round 3 on `8edb27abb3` was not clean, and the maintainers waived its findings. A separate automated read checked the fixes for the maintainers, who decided on its result. The maintainers decide by merging.

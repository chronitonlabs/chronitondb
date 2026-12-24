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

# Review record: code change of #219 Let operators see each data directory's free space from CQL

| Field | Value |
|---|---|
| Title | Review record: code change of #219 Let operators see each data directory's free space from CQL |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Closed |
| Work product | Code change: `agent/219-let-operators-see-each-data-directory-s/chronitondb-sandbox` |
| Pull request | #226 |
| Version reviewed | `9967eaabc7` |
| Review type | Technical review (ISO/IEC 20246) |
| Reviewer | The project's review App |
| Author | Developer: chronitondb-agent |
| Decision maker | The maintainer who merges the pull request |
| References | Issue #219. The design record `docs/design/DIRSP-directory-space-view/design-record.md`, its coverage file `docs/design/DIRSP-directory-space-view/ac-coverage.md` and the decision records DEC-DIRSP-0001 to DEC-DIRSP-0010 under `docs/design/DIRSP-directory-space-view/decisions/`. |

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
| 1 | 2026-12-21 | `b09ee64b58` | The whole change | Changes requested | 0 | 2 | 11 | 6 |
| 2 | 2026-12-23 | `9967eaabc7` | The changes since `b09ee64b58` | Clean | 0 | 0 | 3 | 1 |

## 2. Anomaly list

One row per finding, in the reviewer's order. The id is `R<round>-<number>`. A finding raised again in a later round gets a new id and names the earlier one. The source says which checklist raised the finding, or that the security engineer's review did. On Critical risk work the security engineer's findings reach the record only through the reviewer, and stand here as rows like any other.

| Id | Location | Description | Source | Classification | Disposition |
|---|---|---|---|---|---|
| R1-1 | `One read at a time`, `docs/reference/virtual-tables/data-directories.md:110` at `b09ee64b58`, `When a read fails`, `docs/reference/virtual-tables/data-directories.md:140` at `b09ee64b58` and `Known limitations`, `docs/reference/virtual-tables/data-directories.md:183` at `b09ee64b58` | The page keeps version 1 text. The skeleton narrows each section to a client's statement (DEC-DIRSP-0010) and has a Java driver paragraph the page lacks. Take the three sections from the skeleton. | correctness, docs | Major | Fixed in `a20969c7c0` |
| R1-2 | `DataDirectoriesUpgradeTest.testPreparedStatementOnTheTableAfterMovingBack`, `test/distributed/org/chronitondb/virtual/upgrade/DataDirectoriesUpgradeTest.java:191` at `b09ee64b58` | Needs verification: REQ-DIRSP-032 is proven only by the line's preload standing in for 5.0.9, with no exception in the test plan. Settle by a 5.0.9 process test, or a stated exception with a check (PRINCIPLE-063). | tests | Major | Fixed in the pull request body |
| R1-3 | `A prepared statement on the table`, `docs/reference/virtual-tables/data-directories.md:174` at `b09ee64b58` | Says the WARN and the removal are tested on 5.0.9 nodes. The test runs the line's preload on a line node. Say what the test does. | compatibility | Minor | Fixed in `cea8f2197f` |
| R1-4 | `When a read fails`, `docs/reference/virtual-tables/data-directories.md:138` at `b09ee64b58` and `Nodes without the table`, `docs/reference/virtual-tables/data-directories.md:148` at `b09ee64b58` | Needs verification: the behaviour is pinned to `df179a4e1f`, which lacks the table class. Pin it to a commit that holds `DataDirectoriesTable`, read again there. | docs | Minor | Fixed in `8269b300c6` |
| R1-5 | `DataDirectoriesRowsTest.testAReadIsRefusedWhileAnEarlierReadBuildsItsRows`, `test/unit/org/chronitondb/virtual/DataDirectoriesRowsTest.java:404` at `b09ee64b58`, and the two tests at lines 430 and 466 of that file | `waiting.release()` runs only on success. A failed assertion leaves a reader parked and fails a later test too. Release in a finally block, as TEST-9 does. | concurrency | Minor | Fixed in `16da60a06f` |
| R1-6 | `DataDirectoriesTableTest.testTotalIsTheSizeOfTheFileSystem`, `test/unit/org/chronitondb/virtual/DataDirectoriesTableTest.java:182` at `b09ee64b58` | Asserts inside a loop over rows only, so it passes on an empty table. Assert the rows are not empty, as line 194 does. | tests | Minor | Fixed in `0e87052ad2` |
| R1-7 | Row on the list of system_views of the impact analysis, the pull request body at `b09ee64b58` | `JvmMemoryPoolsNodesTest` and `JvmGarbageCollectorsNodesTest` read the keyspace's tables and are not named or run. Name them with a run, or say why they are unaffected. | tests | Minor | Fixed in the pull request body |
| R1-8 | Verification, the pull request body at `b09ee64b58` | The evidence sentence lists 11 classes and 96 tests and leaves out `DataDirectoriesFaultsTest`, 7 tests. Write it from the junit XML. | tests | Minor | Fixed in the pull request body |
| R1-9 | `Index`, `docs/delta/README.md:72` at `b09ee64b58` | The new Virtual tables row sits before the Tools row at line 73. The index is ordered by area, then by name. | docs, correctness | Minor | Fixed in `4bad51331c` |
| R1-10 | `References`, `docs/reviews/219-let-operators-see-each-data-directory-s.md:32` at `b09ee64b58` | Names DEC-DIRSP-0001 to 0008. The merged record runs to DEC-DIRSP-0010. | correctness | Minor | Fixed in `cbedf5b8c1` |
| R1-11 | `Touches`, `docs/design/DIRSP-directory-space-view/design-record.md:33` at `b09ee64b58` and `Hot path statement`, `docs/design/DIRSP-directory-space-view/design-record.md:444` at `b09ee64b58` | The code has shared state, the read flag, and a request path, a read on a request thread. The row names neither, and line 444 says no request path. A record change, or an accepted reason. | performance | Minor | Accepted: the merged design record is the designer's. Its section 7 gives why no request path is named, which the maintainers approved with the merges of #223 and #227. Rewording the row is a follow-up for a record revision. |
| R1-12 | `DataDirectoriesFaultsTest.directoriesOf`, `test/distributed/org/chronitondb/virtual/test/DataDirectoriesFaultsTest.java:620` at `b09ee64b58` | The same expected paths helper is in four test classes, with `pathsOf` in three. Hold the in-JVM ones in one helper. | maintainability | Minor | Accepted: one shared helper needs a new test file, which the merged Planned file list does not name, so it needs a change of the design record. The tester accepted the same finding for the faults test. |
| R1-13 | `DataDirectoriesTableTest.fixedStore`, `test/unit/org/chronitondb/virtual/DataDirectoriesTableTest.java:333` at `b09ee64b58` | Builds the nested `DataDirectoriesRowsTest.TestStore`. Make the store a class of its own in the package. | maintainability | Minor | Accepted: a class of its own is a new test file, and the merged Planned file list names none, so a new file is a change of the design record and not of this pull request. |
| R1-14 | `DataDirectoriesRowsTest`, `test/unit/org/chronitondb/virtual/DataDirectoriesRowsTest.java:82` at `b09ee64b58` | 1,070 lines, over the test file warning of 1,000. The class file scans could be a class of their own. | maintainability | Nit | Accepted: the class file scans in a class of their own need a new test file, and the merged Planned file list names none. The line count is a warning, and the style check passes. |
| R1-15 | `DataDirectoriesRowsTest.testNegativeSizeShowsAsTheLargestValue`, `test/unit/org/chronitondb/virtual/DataDirectoriesRowsTest.java:158` at `b09ee64b58` | Ends with a constant compared with its own literal, which checks nothing. Also an inline `java.util.LinkedHashMap` at line 1015. | maintainability | Nit | Fixed in `4ef91a47ca` |
| R1-16 | `DataDirectoriesFaultsTest`, `test/distributed/org/chronitondb/virtual/test/DataDirectoriesFaultsTest.java:93` at `b09ee64b58`, its message constants | The refusal and failure texts are copied in three test classes. Say in a comment that they are pinned on purpose. | maintainability | Nit | Fixed in `fd6d73792b` and `ce6e7b0f1e` |
| R1-17 | `DataDirectoriesTable`, `src/java/org/chronitondb/virtual/DataDirectoriesTable.java:17` at `b09ee64b58`, its file header | Two blank lines before `package`. Its sibling tables have one. | maintainability | Nit | Fixed in `63b9ccad13` |
| R1-18 | `JvmViewsDriverTest`, `test/distributed/org/chronitondb/virtual/test/JvmViewsDriverTest.java:354` at `b09ee64b58` | Names the table class in full where the file imports its siblings. | maintainability | Nit | Fixed in `14a921857b` |
| R1-19 | What, the pull request body at `b09ee64b58` | Names neither the review record file nor the free space test change of `f14fe7f985`. | docs | Nit | Fixed in the pull request body |
| R2-1 | `TestDataDirectoriesOfEachProcess.test_each_node_process_shows_its_own_directories_as_df_shows_them`, `test/distributed/org/chronitondb/virtual/python/data_directories_test.py:94` at `9967eaabc7`, and `DataDirectoriesTableTest.testFreeIsTheUsableSpaceOfTheFileSystem`, `test/unit/org/chronitondb/virtual/DataDirectoriesTableTest.java:213` at `9967eaabc7` | The band between the two readings has no bound, so a free value less the 50 MiB reserve passes when the disk moves that much in one attempt. Bound the band, or narrow the comments and the body. | correctness, tests | Minor | Fixed in `74816d92b8` |
| R2-2 | `When a read fails`, `docs/reference/virtual-tables/data-directories.md:140` at `9967eaabc7` | Pins the behaviour to `b09ee64b58`, a branch commit that the squash merge leaves off the line. Name pull request #226 with it, or the release that carries the table. | correctness | Minor | Fixed in `93aecc2081` |
| R2-3 | `A prepared statement on the table`, `docs/reference/virtual-tables/data-directories.md:176` at `9967eaabc7` | "starts with the statement still in its table" reads as surviving a real 5.0.9 start. Say that the in-JVM start runs no preload. | correctness | Minor | Fixed in `4963241b01` |
| R2-4 | `Departure from the design record`, the pull request body at `9967eaabc7` | Gives the drift as 64 KB up to 1.7 MB, where commit `54f601bdcb` says tens of kilobytes up to 1.5 MB. Name the run, or give one figure. | docs | Nit | Fixed in the pull request body |

1. **Fixed in `<hash>`**: the commit that fixes the finding, a commit of the pull request's branch. Several commits are joined with "and". A finding on the pull request's title or body is "Fixed in the pull request title" or "body".
2. **Accepted: `<reason>`**: the work product stays as it is, for the reason given. The reviewer judges the reason in the next round.
3. **Waived by `<the maintainers>`: `<reason>`**: the maintainers decided the finding needs no change, as "the maintainers" or "a maintainer, `<GitHub username>`". A waiver counts only as a maintainer's line in the set form on the pull request, such as `Waived: R1-3`: see [branching-and-review.md](../process/branching-and-review.md#the-review-record), item 4. Until then the disposition is Open.
4. **Open: `<what settles it>`**: no disposition yet, while the maintainers decide. A clean review leaves none open from an earlier round.

## 3. Decisions

No decisions.

## 4. Limits

None.

## 5. Exit decision

Accept: round 2 on `9967eaabc7` found no blocker and no major, and every finding has a disposition.

Confirmation: the commits after `9967eaabc7` fix R2-1, R2-2 and R2-3 and close this record.

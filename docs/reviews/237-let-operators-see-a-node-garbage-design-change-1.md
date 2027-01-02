<!--
Copyright 2027 AxonOps Limited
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

# Review record: design record change 1 of #237 Let operators see a node's garbage collection pauses from CQL

| Field | Value |
|---|---|
| Title | Review record: design record change 1 of #237 Let operators see a node's garbage collection pauses from CQL |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Closed |
| Work product | Design record: `docs/design/PAUSE-gc-pauses-view/design-record.md` |
| Pull request | #242 |
| Version reviewed | `326e711616` |
| Review type | Technical review (ISO/IEC 20246) |
| Reviewer | The project's review App |
| Author | Designer: chronitondb-agent |
| Decision maker | The maintainer who merges the pull request |
| References | Issue #237. Version 2 of the design record `docs/design/PAUSE-gc-pauses-view/design-record.md`, its coverage file `docs/design/PAUSE-gc-pauses-view/ac-coverage.md` and the decision records DEC-PAUSE-0006 and DEC-PAUSE-0007 under `docs/design/PAUSE-gc-pauses-view/decisions/`. The review record of version 1, `docs/reviews/237-let-operators-see-a-node-garbage-design.md`, stays as merged. |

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
| 1 | 2027-01-01 | `0fc8286a63` | The whole change | Changes requested | 0 | 2 | 10 | 0 |
| 2 | 2027-01-01 | `f4cadc12d5` | The whole change | Clean | 0 | 0 | 6 | 0 |
| 3 | 2027-01-01 | `4488963f30` | The whole change | Changes requested | 0 | 1 | 5 | 0 |
| W3 | 2027-01-01 | `326e711616` | The waiver pass of the commits since `4488963f30` | Changes requested | 0 | 2 | 0 | 0 |

## 2. Anomaly list

One row per finding, in the reviewer's order. The id is `R<round>-<number>`. A finding raised again in a later round gets a new id and names the earlier one. The source says which checklist raised the finding, or that the security engineer's review did. On Critical risk work the security engineer's findings reach the record only through the reviewer, and stand here as rows like any other.

| Id | Location | Description | Source | Classification | Disposition |
|---|---|---|---|---|---|
| R1-1 | `REQ-PAUSE-032`, `docs/design/PAUSE-gc-pauses-view/design-record.md:218` at `0fc8286a63` | The added "only their count" is false when a partly concurrent collector first pauses after the first interval: its time lands later (REQ-PAUSE-033, `GCInspector.handleNotification`, GCInspector.java:248 to 253 at 349c4b53235b). Fix page line 85, record line 474, ac-coverage.md:71 too. | correctness | Major | Fixed in `9dd6fa62d3` |
| R1-2 | `REQ-PAUSE-003`, `docs/design/PAUSE-gc-pauses-view/design-record.md:158` at `0fc8286a63` | `WHERE key IN ()` meets "every key is `local`", but `SelectStatement.getSliceCommands`, SelectStatement.java:717 at 0fc8286a63, reads nothing. Limit it to a list that is not empty, and plan an `IN ()` read with a control read (testing.md rule 5). | tests | Major | Fixed in `34c60c2afc` |
| R1-3 | `REQ-PAUSE-047 row`, `docs/design/PAUSE-gc-pauses-view/ac-coverage.md:86` at `0fc8286a63` | The row names the Python test, while lines 30 and 32, record line 501 and section 14 item 9 at line 523 say that test stands in no row. Bring them in line, or state the one exception. | docs, correctness, tests | Minor | Fixed in `e4a9b76863` |
| R1-4 | `REQ-PAUSE-047`, `docs/design/PAUSE-gc-pauses-view/design-record.md:248` at `0fc8286a63` | REQ-PAUSE-046, REQ-PAUSE-047 and DEC-PAUSE-0006 say "each" later collection, but the planned check at line 523 shows one later delivery. Compare the traces after the mark with the growth of `collection_count`, or narrow the wording. | docs, tests, correctness | Minor | Fixed in `d9db7ce42c` |
| R1-5 | `test_mbean_registration_off_on_real_nodes`, `docs/design/PAUSE-gc-pauses-view/design-record.md:523` at `0fc8286a63` | Needs verification: the JVM prints the trace when it delivers the notification, after `collection_count` grows, and the check names no wait for it. Add a bounded wait on the trace count (PRINCIPLE-066). | tests | Minor | Fixed in `3711cb44f0` |
| R1-6 | `REQ-PAUSE-044 row`, `docs/design/PAUSE-gc-pauses-view/ac-coverage.md:83` at `0fc8286a63` | Names an in-JVM check of a WARN line that record line 520 says no test node can log. Name the Python test's `Unable to start GCInspector` check, which can fail. | tests | Minor | Fixed in `3e0453ba9d` |
| R1-7 | `REQ-PAUSE-003`, `docs/design/PAUSE-gc-pauses-view/design-record.md:158` at `0fc8286a63` | "Selection holds the column `key`" also fits `SELECT count(key)`, which returns the count 1 and no `local`. Say a plain column, or leave out aggregates and functions. | correctness | Minor | Fixed in `030b8a4d0a` |
| R1-8 | `Revision history`, `docs/design/PAUSE-gc-pauses-view/design-record.md:41` at `0fc8286a63` | Version 2 is dated 2026-12-31, but it names DEC-PAUSE-0006 and DEC-PAUSE-0007, both of 2027-01-01. | correctness, docs | Minor | Fixed in `3a35237a79` |
| R1-9 | `check_logs_for_errors`, `docs/design/PAUSE-gc-pauses-view/design-record.md:523` at `0fc8286a63` | `conftest.py:244` does not resolve: it gives no branch, and its project and commit come only after the next citation. Write apache/cassandra-dtest trunk at `7d8aaaace311`. | correctness | Minor | Fixed in `1ef4cd561b` |
| R1-10 | `fixture_dtest_setup`, `docs/design/PAUSE-gc-pauses-view/design-record.md:523` at `0fc8286a63` | `conftest.py:368` does not resolve: it names no branch. | correctness | Minor | Fixed in `23399bda40` |
| R1-11 | `_filter_errors`, `docs/design/PAUSE-gc-pauses-view/design-record.md:523` at `0fc8286a63` | `conftest.py:233` does not resolve: it names no branch, and its commit follows a second range. | correctness | Minor | Fixed in `17986299a8` |
| R1-12 | `_grep_log_for_errors`, `docs/design/PAUSE-gc-pauses-view/design-record.md:523` at `0fc8286a63` | `ccmlib/node.py:2373` does not resolve: it names no branch. `Node.start` on the same line also has no line after its file. Write apache/cassandra-ccm trunk at `18b4dcffdced`. | correctness | Minor | Fixed in `6f5785314e` |
| R2-1 | `REQ-PAUSE-039`, `docs/design/PAUSE-gc-pauses-view/page-jvm-gc-pauses.md:79` at `f4cadc12d5` | Record line 160 names `SELECT count(key)` as ending the interval. The page's "Three more reads", REQ-PAUSE-039 at record line 232 and the page test at line 516 keep a closed list of three. Widen them or make them examples (PRINCIPLE-058). | correctness | Minor | Fixed in `56a83dd021` |
| R2-2 | `test_mbean_registration_off_on_real_nodes`, `docs/design/PAUSE-gc-pauses-view/design-record.md:523` at `f4cadc12d5` | Traces are counted from the mark to the wait's end, growth from the base read to the last read. An extra trace can offset a missed delivery. Bound both ends, or narrow "each" in REQ-PAUSE-047, DEC-PAUSE-0006 (PRINCIPLE-063), from R1-4. | correctness, tests | Minor | Fixed in `05d91df6d0` |
| R2-3 | `REQ-PAUSE-044 row`, `docs/design/PAUSE-gc-pauses-view/ac-coverage.md:83` at `f4cadc12d5` | Requirement and page line 101 say no WARN line at start, but the Python check finds only `Unable to start GCInspector`. Narrow the wording to that line, or compare with a node started without the property. Left from R1-6. | tests | Minor | Fixed in `9eeaa6f39c` |
| R2-4 | `Consequences`, `docs/design/PAUSE-gc-pauses-view/decisions/DEC-PAUSE-0004-the-reference-page-names-the-cases-the-table-cannot-count.md:70` at `f4cadc12d5` | Still says the first row misleads only in its count. Since R1-1 the record and page say it also leaves out time, so total and longest pause too. Sibling of R1-1. | docs | Minor | Accepted: `62e4cb66b8`, the fix of R3-1, reverted `c83da8460f` to keep the merged decision record as merged. Section 2 item 4 of the design record states the point instead, as `246f55ccb5` words it (REQ-PAUSE-032). |
| R2-5 | `JvmGcPausesPageTest.testPageSaysTheFirstIntervalLeavesOutCollectionsBeforeTheListener`, `docs/design/PAUSE-gc-pauses-view/design-record.md:519` at `f4cadc12d5` | Needs verification: names the sentence by its opening, which the false text of R1-1 shared. Settled if the test matches the whole sentence or names "which can fall in the first row or in a later one". | tests | Minor | Fixed in `8d4df69360` |
| R2-6 | `Citations`, `docs/design/PAUSE-gc-pauses-view/design-record.md:160` at `f4cadc12d5` | The citation check lists `SelectStatement.java:716` and five ccm and dtest citations as bare, those five also unresolved. A second read found each complete at the pinned commits. Use the form the check reads, or accept with that reason. | correctness | Minor | Accepted: `17cdf48ceb` writes the citation of `SelectStatement.java:716` in the form the citation check reads, and round 2 read the five ccm and dtest citations of item 9 of section 14 at `18b4dcffdced` and `7d8aaaace311` and found each complete. |
| R3-1 | `Context item 2, Decision outcome item 2 and Consequences`, `docs/design/PAUSE-gc-pauses-view/decisions/DEC-PAUSE-0004-the-reference-page-names-the-cases-the-table-cannot-count.md:45` at `4488963f30` | `9eeaa6f39c` and `c83da8460f` edit lines 45, 61 and 70 of this merged, Accepted record, where docs/decisions/README.md rules 2 and 6 allow only a status change (PRINCIPLE-057). Restore the merged text, keep the narrower wording in the versioned record. | correctness, docs | Major | Waived by the maintainers: fixed in `62e4cb66b8`. |
| R3-2 | `test_mbean_registration_off_on_real_nodes`, `docs/design/PAUSE-gc-pauses-view/design-record.md:523` at `4488963f30` | The base notes the standard error size before its 5 second wait, so the stated reason fails. A late base trace can fail a healthy run or offset a missed delivery. Note it after the wait (PRINCIPLE-066), from R2-2. | tests, correctness | Minor | Waived by the maintainers: fixed in `68b0f31db8`. |
| R3-3 | `test_mbean_registration_off_on_real_nodes, settled end`, `docs/design/PAUSE-gc-pauses-view/design-record.md:523` at `4488963f30` | Needs verification: node 1 closes standard error, so each try at its end waits the full 30 seconds for traces that cannot come and needs 30 quiet seconds. Settle node 1 as its base, or show it settles (PRINCIPLE-066). | correctness | Minor | Waived by the maintainers: fixed in `a59c8dce9e`. |
| R3-4 | `Failures table`, `docs/design/PAUSE-gc-pauses-view/page-jvm-gc-pauses.md:119` at `4488963f30` | Still says "No WARN line at the start", wider than REQ-PAUSE-044 and page line 101, which no planned test can fail on (PRINCIPLE-063). Left from R2-3. | tests | Minor | Waived by the maintainers: fixed in `5afe6a88eb`. |
| R3-5 | `Verification`, the pull request body at `4488963f30` | Says no copy of the dtest and ccm repositories could be read, while round 2 checked those lines. It also names no change to DEC-PAUSE-0004, which the commits carry. | docs | Minor | Waived by the maintainers: fixed in the pull request body. |
| R3-6 | `R2-6 row`, `docs/reviews/237-let-operators-see-a-node-garbage-design-change-1.md:78` at `4488963f30` | Says Fixed, but `17cdf48ceb` changed one of six citations. Record the five ccm and dtest citations as accepted, round 2 having read each at its pinned commit. | correctness | Minor | Waived by the maintainers: fixed in `7601525ba7`. |
| W3-1 | `Anomaly list row R2-4`, `docs/reviews/237-let-operators-see-a-node-garbage-design-change-1.md:77` at `326e711616` | Says `Fixed in c83da8460f`, but `62e4cb66b8`, the R3-1 fix, reverted that change: DEC-PAUSE-0004 line 70 matches the merged line again. Give R2-4 a disposition that holds, as R3-6 did for R2-6. | correctness | Major | Waived by the maintainers: fixed in `4c14e2ba2e`. A separate automated read checked the fix for the maintainers, who decided on its result. |
| W3-2 | `Decisions item 4`, `docs/design/PAUSE-gc-pauses-view/design-record.md:261` at `326e711616` | Says the record states two points "more narrowly" than DEC-PAUSE-0004. The second, total and longest pause as well as count (REQ-PAUSE-032), says more, not less. Also in the pull request body. | correctness | Major | Waived by the maintainers: fixed in `246f55ccb5` and in the pull request body. A separate automated read checked the fix for the maintainers, who decided on its result. |

## 3. Decisions

No decisions.

## 4. Limits

Round 1 did not check the lines of the citations of apache/cassandra-dtest and apache/cassandra-ccm in item 9 of section 14 of the design record: no copy of either repository could be read, so those lines are unchecked.

Round 2 checked those lines on copies of apache/cassandra-ccm at `18b4dcffdced` and apache/cassandra-dtest at `7d8aaaace311`, and each holds. Round 2 left nothing unreviewed.

## 5. Exit decision

Accept: the waiver pass of round 3 on `326e711616` was not clean, and the maintainers waived its findings. A separate automated read checked the fixes for the maintainers, who decided on its result. The maintainers decide by merging.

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

# Review record: version 2 of the design record of #219 Let operators see each data directory's free space from CQL

| Field | Value |
|---|---|
| Title | Review record: version 2 of the design record of #219 Let operators see each data directory's free space from CQL |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Closed |
| Work product | Design record: `docs/design/DIRSP-directory-space-view/design-record.md` |
| Pull request | #227 |
| Version reviewed | `1beffeb131` |
| Review type | Technical review (ISO/IEC 20246) |
| Reviewer | The project's review App |
| Author | Designer: chronitondb-agent |
| Decision maker | The maintainer who merges the pull request |
| References | Issue #219. Version 2 of the design record `docs/design/DIRSP-directory-space-view/design-record.md`, its coverage file `docs/design/DIRSP-directory-space-view/ac-coverage.md` and the decision records DEC-DIRSP-0009 and DEC-DIRSP-0010 under `docs/design/DIRSP-directory-space-view/decisions/`. Version 1 of the record was reviewed in `docs/reviews/219-let-operators-see-each-data-directory-s-design.md`. |

A review record has no version. Its history is the commits of this file.

Location: `docs/reviews/<work>.md`, where `<work>` is the pull request's branch without its first part, `agent/` or a username, and without the line. An import branch keeps its first part, as `import-`. Process: [branching-and-review.md](../process/branching-and-review.md#the-review-record). Structure: the review record of ISO/IEC 20246 and the review report and anomaly list of IEEE 1028. The review record of a security fix is not committed to the branch that lands: it is kept in the private advisory and stays there after disclosure, see [security.md](../process/security.md#private-until-disclosure).

Only the project's own automation keeps this record: it is the committed record of the review of a pull request the automation wrote. An outside contributor writes none, and on such a pull request the verdict's own review comment for the round carries the findings, one row for each finding. The author keeps this record current and commits it with the change: when the pull request opens, after each review round and after the last one. It states in the third person what each round found, what was done about each finding and what the maintainers decided.

## Contents

- [1. Rounds](#1-rounds)
- [2. Anomaly list](#2-anomaly-list)
- [3. Decisions](#3-decisions)
  - [D1. What does the log requirement say of a refused read sent between nodes](#d1-what-does-the-log-requirement-say-of-a-refused-read-sent-between-nodes)
- [4. Limits](#4-limits)
- [5. Exit decision](#5-exit-decision)

## 1. Rounds

| Round | Date | Version reviewed | Scope | Verdict | Blockers | Majors | Minors | Nits |
|---|---|---|---|---|---|---|---|---|
| 1 | 2026-12-18 | `1a959aec3e` | The whole change | Changes requested | 0 | 1 | 5 | 1 |
| 2 | 2026-12-18 | `d69dc5f292` | The changes since `1a959aec3e` | Changes requested | 0 | 1 | 3 | 1 |
| 3 | 2026-12-18 | `180aff81eb` | The changes since `d69dc5f292`, and the whole change for the tests checklist | Changes requested | 0 | 1 | 6 | 2 |
| 4 | 2026-12-19 | `1beffeb131` | The changes since `180aff81eb` | Clean | 0 | 0 | 4 | 3 |

## 2. Anomaly list

One row per finding, in the reviewer's order. The id is `R<round>-<number>`. A finding raised again in a later round gets a new id and names the earlier one. The source says which checklist raised the finding, or that the security engineer's review did. On Critical risk work the security engineer's findings reach the record only through the reviewer, and stand here as rows like any other.

| Id | Location | Description | Source | Classification | Disposition |
|---|---|---|---|---|---|
| R1-1 | Items 3 and 4 of `Test plan`, `docs/design/DIRSP-directory-space-view/design-record.md:739` at `1a959aec3e` | The line break before item 4 is lost, so problem 4 shows inside item 3 and the later items get other numbers. The break is to be restored. | docs, correctness | Major | Fixed in `9763f335da` |
| R1-2 | The paragraph on what test 10 leaves out, in `14. Testing`, `docs/design/DIRSP-directory-space-view/design-record.md:641` at `1a959aec3e` | Needs verification: a refused read that arrives by message is likely logged at ERROR, so REQ-DIRSP-045 does not hold there. The record is to state it, and why it is accepted. | correctness | Minor | Fixed in `2d27f8e7f0` |
| R1-3 | The sentence on the closed connection, in `8. Observability`, `docs/design/DIRSP-directory-space-view/design-record.md:504` at `1a959aec3e` | Needs verification: a connection that the Java driver 3.x closes may fail the other statements on it or mark the node down. It is to be read and stated. | compatibility | Minor | Fixed in `c4f9a5b810` |
| R1-4 | The method of a failed read of test 10, in `14. Testing`, `docs/design/DIRSP-directory-space-view/design-record.md:631` at `1a959aec3e`, and the method of a node that is down of test 10, in `14. Testing`, `docs/design/DIRSP-directory-space-view/design-record.md:635` at `1a959aec3e` | The reads after a lost connection name no new session, so a session with a closed connection could fail the test falsely. | correctness | Minor | Fixed in `c7615c99f7` |
| R1-5 | The method of a refused read of test 10, in `14. Testing`, `docs/design/DIRSP-directory-space-view/design-record.md:629` at `1a959aec3e` | The log check passes where the read of the log finds no entry at all. A breach is to prove that the log of that time was read. | correctness | Minor | Fixed in `6fe4b3bfc2` |
| R1-6 | `PathUtils.tryOnFileStore` in point 5 of `4. Prior art reviewed`, `docs/design/DIRSP-directory-space-view/design-record.md:349` at `1a959aec3e` | Line 778 is the form that calls the handler. The form that says nothing is at line 773 of `PathUtils.java` at `df179a4e1f3b`, and is to be cited. | correctness | Minor | Fixed in `f9394e18ae` |
| R1-7 | The paragraph on where the claims were read, before `Contents`, `docs/design/DIRSP-directory-space-view/design-record.md:68` at `1a959aec3e`, test 10 of `14. Testing`, `docs/design/DIRSP-directory-space-view/design-record.md:619` at `1a959aec3e`, the note under `Planned file list`, `docs/design/DIRSP-directory-space-view/design-record.md:772` at `1a959aec3e`, and the note on test 10 under `Coverage`, `docs/design/DIRSP-directory-space-view/ac-coverage.md:36` at `1a959aec3e` | Sentences tell what version 2 added. The record is to state the design as it is and leave the history to the revision row. | docs | Nit | Fixed in `28d74a7b66` |
| R2-1 | REQ-DIRSP-045 in `Requirements`, `docs/design/DIRSP-directory-space-view/design-record.md:255` at `d69dc5f292` | Raises R1-2 again. The requirement covers every refused read, and the record says that one sent by message is logged at ERROR. Its coverage row is Covered for a client's read only. The requirement is to be scoped. | correctness, docs, security | Major | Fixed in `7fd9008a18` |
| R2-2 | `JVMStabilityInspector.uncaughtException` in test 10 of `14. Testing`, `docs/design/DIRSP-directory-space-view/design-record.md:643` at `d69dc5f292` | Line 69 of that method at `a548e76f4a5c` also adds one to `StorageMetrics.uncaughtExceptions`. Item 3 of the exceptions in `2. Decisions implemented` still says that no metric holds the number. Both places are to state it. | correctness | Minor | Fixed in `fcf9ffc866` |
| R2-3 | The paragraph on failure behaviour in `13. Documentation`, `docs/design/DIRSP-directory-space-view/design-record.md:579` at `d69dc5f292` | Section 8 says that the Java driver 3.x closes the connection on a server error, which fails other statements and may mark the node down. The plan of the page omits it. | compatibility | Minor | Fixed in `9e5b7b0c02` |
| R2-4 | The row of version 2 in the revision history, before `Contents`, `docs/design/DIRSP-directory-space-view/design-record.md:41` at `d69dc5f292` | The row omits what a node logs for a read by message, the rules of test 10 on a new session and on the proof of the log, and the corrected line of `PathUtils.tryOnFileStore`. | docs | Minor | Fixed in `47721183ca` |
| R2-5 | The Verification part of the pull request body | Needs verification: the body counts 148 code citations, and the check of round 2 counts 151. The number is to be counted again on the head and written, if it is the same measure. | docs | Nit | Fixed in the pull request body |
| R3-1 | The method of a failed read of test 10, in `14. Testing`, `docs/design/DIRSP-directory-space-view/design-record.md:632` at `180aff81eb` | The method sets no disk failure policy, so it passes under `ignore`. Problem 3 rests on a unit test with a stand in for the killer. An in-JVM cluster can set the policy, so the exception is refused. | tests | Major | Waived by the maintainers: the finding is fixed in `27c0c03628` and `a8ef0d4fd3`, and the waiver lets one more review read the fix after the last of the three rounds. |
| R3-2 | `Known limitations` in `13. Documentation`, `docs/design/DIRSP-directory-space-view/design-record.md:582` at `180aff81eb`, and item 6 of `Known limitations`, `docs/design/DIRSP-directory-space-view/page-data-directories.md:187` at `180aff81eb` | Both still say that the log shows nothing of the refused reads. They are to be held to a read that a client starts. | correctness | Minor | Fixed in `cd23bc13dc` |
| R3-3 | Point 7 of `Decision outcome`, `docs/design/DIRSP-directory-space-view/decisions/DEC-DIRSP-0007-the-node-keeps-no-count-of-the-refused-reads-of-the-data-directories-table.md:76` at `180aff81eb`, and points 2 and 6 of `Decision outcome`, `docs/design/DIRSP-directory-space-view/decisions/DEC-DIRSP-0010-the-log-requirement-of-a-refused-read-holds-for-a-read-that-a-client-starts.md:69` at `180aff81eb` | DEC-DIRSP-0007 says that the point of PRINCIPLE-036 on the log is met. DEC-DIRSP-0010 names only DEC-DIRSP-0006 and DEC-DIRSP-0009 as read with it, and is to name point 7 of DEC-DIRSP-0007 too. | correctness | Minor | Fixed in `11688e9bd4` |
| R3-4 | Point 3 of `Decision outcome`, `docs/design/DIRSP-directory-space-view/decisions/DEC-DIRSP-0009-the-design-record-lists-one-more-test-file.md:72` at `180aff81eb` | The point still says that version 2 alters no requirement and does not point to DEC-DIRSP-0010. The record is not merged yet, so it is to point there, in the point and in its references. | docs | Minor | Fixed in `c3c4e8c041` |
| R3-5 | The method of a node that is down of test 10, in `14. Testing`, `docs/design/DIRSP-directory-space-view/design-record.md:636` at `180aff81eb` | No breach asserts that node 2 is down, so a stop that did nothing still passes. One is to be added, as `JvmViewsRestartTest.testNodeDownLeavesTheOtherNodesAnswering` has it. | tests | Minor | Fixed in `a8e990455f` |
| R3-6 | `testWritesAndTruncationAreRefused` of test 1, in `14. Testing`, `docs/design/DIRSP-directory-space-view/design-record.md:611` at `180aff81eb` | The test depth rules ask for every error a client sees through the driver on a cluster. The refusals of REQ-DIRSP-018 run on one node only. They are to be added to a cluster test, or an exception stated. | tests | Minor | Fixed in `3714ba2fab` |
| R3-7 | The paragraph on the edge cases, in `14. Testing`, `docs/design/DIRSP-directory-space-view/design-record.md:650` at `180aff81eb` | Needs verification: the test depth rules name empty and missing values. The list gives no test and no reason for an empty list of keys or for a null key. A sentence for each settles it. | tests | Minor | Fixed in `11a7958b1e` |
| R3-8 | Item 3 of the exceptions in `2. Decisions implemented`, `docs/design/DIRSP-directory-space-view/design-record.md:304` at `180aff81eb` | Line 69 of `JVMStabilityInspector.uncaughtException` is named there with no file and no commit. It is to be cited in full, or the sentence is to point to test 10. | correctness | Nit | Fixed in `e5dab593ad` |
| R3-9 | The reason of `Decision outcome`, `docs/design/DIRSP-directory-space-view/decisions/DEC-DIRSP-0010-the-log-requirement-of-a-refused-read-holds-for-a-read-that-a-client-starts.md:66` at `180aff81eb` | The paraphrase gives PRINCIPLE-054 a rule that it does not state in its words. It is to be restated as the burden of proof on the catch of option 2. | correctness | Nit | Waived by the maintainers: the finding is fixed in `8cde55e859`, and the waiver lets one more review read the fix after the last of the three rounds. |
| R4-1 | The method of a failed read of test 10, in `14. Testing`, `docs/design/DIRSP-directory-space-view/design-record.md:632` at `1beffeb131`, and item 3 of `Test plan`, `docs/design/DIRSP-directory-space-view/design-record.md:746` at `1beffeb131` | Under `stop` a node stops nothing for the error of a corrupt sstable, so such an error passes the method. Node 1 is to run under `stop_paranoid`, or the record is to say that test 2 covers it. | correctness | Minor | Fixed in `47b906a21e` |
| R4-2 | `Consequences`, `docs/design/DIRSP-directory-space-view/decisions/DEC-DIRSP-0009-the-design-record-lists-one-more-test-file.md:81` at `1beffeb131` | The consequence says that two test methods rest on an injected failure. Three do: the refused read, the failed read and the clients at the same time. The count is to be corrected. | docs, correctness | Minor | Fixed in `f9b10183a5` |
| R4-3 | Point 3 of `Decision outcome`, `docs/design/DIRSP-directory-space-view/decisions/DEC-DIRSP-0009-the-design-record-lists-one-more-test-file.md:72` at `1beffeb131` | The point opens with the words that no requirement is altered, then takes them back. It is to state the outcome as it is. | docs | Nit | Accepted: point 3 keeps the words that the decision chose, and point 5 of DEC-DIRSP-0010 names them as the words it replaces. A point that states the outcome only leaves DEC-DIRSP-0010 no words to replace. |
| R4-4 | The row of version 2 in the revision history, before `Contents`, `docs/design/DIRSP-directory-space-view/design-record.md:41` at `1beffeb131` | The row leaves out that DEC-DIRSP-0010 also narrows a sentence of point 7 of DEC-DIRSP-0007. | docs | Nit | Fixed in `c4c0c4e8ec` |
| R4-5 | The method of a failed read of test 10, in `14. Testing`, `docs/design/DIRSP-directory-space-view/design-record.md:632` at `1beffeb131` | The method names lines 112 and 145 of the test of Apache Cassandra. After the fault that test reads the gossip at line 137. Lines 112, 137 and 145 are to be cited. | correctness | Nit | Fixed in `5004c6c512` |
| R4-6 | The second paragraph of `4. Limits`, `docs/reviews/219-let-operators-see-each-data-directory-s-design-change-1.md:104` at `1beffeb131` | The paragraph says that the maintainers waived the findings of round 3, then that two rows carry the waiver, with no reason for the split. It is to say why R3-2 to R3-8 keep their fix commits only. | correctness, docs | Minor | Fixed in `2cce565e88` |
| R4-7 | The `Waived` line of the pull request body | The line says that nothing new is waived, while the list of the maintainers' decisions gives R3-1 and R3-9 as waived. The line is to agree with the list. | correctness | Minor | Fixed in the pull request body |

1. **Fixed in `<hash>`**: the commit that fixes the finding, a commit of the pull request's branch. Several commits are joined with "and". A finding on the pull request's title or body is "Fixed in the pull request title" or "body".
2. **Accepted: `<reason>`**: the work product stays as it is, for the reason given. The reviewer judges the reason in the next round.
3. **Waived by `<the maintainers>`: `<reason>`**: the maintainers decided the finding needs no change, as "the maintainers" or "a maintainer, `<GitHub username>`". A waiver counts only as a maintainer's line in the set form on the pull request, such as `Waived: R1-3`: see [branching-and-review.md](../process/branching-and-review.md#the-review-record), item 4. Until then the disposition is Open.
4. **Open: `<what settles it>`**: no disposition yet, while the maintainers decide. A clean review leaves none open from an earlier round.

## 3. Decisions

### D1. What does the log requirement say of a refused read sent between nodes

- **Raised by:** R2-1.
- **Options:** A. REQ-DIRSP-045 holds for a refused read that a statement of a client starts, and the record says what a node logs for a read that another node sends by message. B. REQ-DIRSP-045 stays for every refused read, and the change adds a catch for the overloaded error where Apache Cassandra handles a read message.
- **Chosen:** A. REQ-DIRSP-045 holds for a refused read that a statement of a client starts, and the record says what a node logs for a read that another node sends by message.
- **Reason:** The need behind the requirement is what an operator finds in the log of a node, and no client can send a read of the table by message. Option B edits a second file of Apache Cassandra for a read that only tests send.
- **Decided by:** the maintainers, 2026-12-18, `DEC-DIRSP-0010` in `docs/design/DIRSP-directory-space-view/decisions/`.

## 4. Limits

Round 1 did not check the claims on single lines inside ten citations that the change leaves as they were, at `docs/design/DIRSP-directory-space-view/design-record.md` lines 385, 395, 459, 551, 595, 596, 597, 606, 610 and 723 at `1a959aec3e`. The correctness checklist did not reach them in round 1. Round 2 read them, and each holds. Round 2 left nothing unread. Round 3 left nothing unread.

Round 3 was the last of the three rounds, and it was not clean. On 2026-12-19 the maintainers asked that its nine findings be fixed before the merge, each with the smallest change that closes it. On the same day the maintainers waived the findings of round 3, each already fixed, so that one more review reads the commits that fix them after the last of the three rounds. The waiver was asked for the nine findings as the range from R3-1 to R3-9. The check that holds this record to the maintainers' answers reads a waiver for a finding that is named by its id, which that range does for R3-1 and R3-9 only. So the rows of R3-1 and R3-9 carry the waiver. Each of R3-2 to R3-8 is fixed, and its row keeps the commit that fixes it, a disposition that needs no waiver.

Round 4 is that review. It read the changes since `180aff81eb`, the commits that fix the findings of round 3 among them, and left nothing unread.

## 5. Exit decision

Accept: round 4 on `1beffeb131` found no blocker and no major, and every finding has a disposition. The maintainers decide by merging.

Confirmation: the commits after `1beffeb131` fix R4-1, R4-2, R4-4, R4-5 and R4-6 and close this record.

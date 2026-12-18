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
| Status | Open |
| Work product | Design record: `docs/design/DIRSP-directory-space-view/design-record.md` |
| Pull request | #227 |
| Version reviewed | `d69dc5f292` |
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

Round 1 did not check the claims on single lines inside ten citations that the change leaves as they were, at `docs/design/DIRSP-directory-space-view/design-record.md` lines 385, 395, 459, 551, 595, 596, 597, 606, 610 and 723 at `1a959aec3e`. The correctness checklist did not reach them in round 1. Round 2 read them, and each holds. Round 2 left nothing unread.

## 5. Exit decision

Open.

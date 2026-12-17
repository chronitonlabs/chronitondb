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

# Review record: design record of #219 Let operators see each data directory's free space from CQL

| Field | Value |
|---|---|
| Title | Review record: design record of #219 Let operators see each data directory's free space from CQL |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Closed |
| Work product | Design record: `docs/design/DIRSP-directory-space-view/design-record.md` |
| Pull request | #223 |
| Version reviewed | `a35f30ce8e` |
| Review type | Technical review (ISO/IEC 20246) |
| Reviewer | The project's review App |
| Author | Designer: chronitondb-agent |
| Decision maker | The maintainer who merges the pull request |
| References | Issue #219. The design record `docs/design/DIRSP-directory-space-view/design-record.md`, its coverage file `docs/design/DIRSP-directory-space-view/ac-coverage.md`, the page skeleton `docs/design/DIRSP-directory-space-view/page-data-directories.md` and the decision records DEC-DIRSP-0001 to DEC-DIRSP-0008 under `docs/design/DIRSP-directory-space-view/decisions/`. |

A review record has no version. Its history is the commits of this file.

Location: `docs/reviews/<work>.md`, where `<work>` is the pull request's branch without its first part, `agent/` or a username, and without the line. An import branch keeps its first part, as `import-`. Process: [branching-and-review.md](../process/branching-and-review.md#the-review-record). Structure: the review record of ISO/IEC 20246 and the review report and anomaly list of IEEE 1028. The review record of a security fix is not committed to the branch that lands: it is kept in the private advisory and stays there after disclosure, see [security.md](../process/security.md#private-until-disclosure).

Only the project's own automation keeps this record: it is the committed record of the review of a pull request the automation wrote. An outside contributor writes none, and on such a pull request the verdict's own review comment for the round carries the findings, one row for each finding. The author keeps this record current and commits it with the change: when the pull request opens, after each review round and after the last one. It states in the third person what each round found, what was done about each finding and what the maintainers decided.

## Contents

- [1. Rounds](#1-rounds)
- [2. Anomaly list](#2-anomaly-list)
- [3. Decisions](#3-decisions)
  - [D1. What does a read by key ask the file systems for](#d1-what-does-a-read-by-key-ask-the-file-systems-for)
- [4. Limits](#4-limits)
- [5. Exit decision](#5-exit-decision)

## 1. Rounds

| Round | Date | Version reviewed | Scope | Verdict | Blockers | Majors | Minors | Nits |
|---|---|---|---|---|---|---|---|---|
| 1 | 2026-12-16 | `0f9a106d4e` | The whole change | Changes requested | 0 | 3 | 10 | 3 |
| 2 | 2026-12-17 | `fb8d2f50e5` | The whole change | Clean | 0 | 0 | 8 | 2 |
| 3 | 2026-12-17 | `a35f30ce8e` | The changes since `a4e7d75d1c` | Clean | 0 | 0 | 1 | 0 |

The confirmation pass of round 2, on `a4e7d75d1c`, found a fault in the fix of R2-4 and one in the fix of R2-8. A pass is no round and has no row. A maintainer then requested changes on the pull request, 2026-12-17: fact 5 of DEC-DIRSP-0008 names cassandra-5.0, and the part of REQ-DIRSP-037 on a command becomes a requirement of its own, Excluded with its reason. Commit `1ccdd708f8` makes the first change and commit `bd64610b4f` the second. The request opens round 3.

## 2. Anomaly list

One row per finding, in the reviewer's order. The id is `R<round>-<number>`. A finding raised again in a later round gets a new id and names the earlier one. The source says which checklist raised the finding, or that the security engineer's review did. On Critical risk work the security engineer's findings reach the record only through the reviewer, and stand here as rows like any other.

| Id | Location | Description | Source | Classification | Disposition |
|---|---|---|---|---|---|
| R1-1 | `8. Observability`, `docs/design/DIRSP-directory-space-view/design-record.md:460` at `0f9a106d4e`, and `Context and problem statement`, `docs/design/DIRSP-directory-space-view/decisions/DEC-DIRSP-0007-the-node-keeps-no-count-of-the-refused-reads-of-the-data-directories-table.md:42` at `0f9a106d4e` | PRINCIPLE-036 names the refusals of a limit as events to count. No count departs from it, yet the record says it is met. The exception is to be named. | correctness | Major | Fixed in `3af7a4460a` |
| R1-2 | The `Exceptions` row of the control table, `docs/design/DIRSP-directory-space-view/design-record.md:34` at `0f9a106d4e` | PRINCIPLE-046 asks every limit for warn and fail values, the message form of a guardrail, values set at runtime and a count. The fixed limit of one read departs from it and is not named. | security | Major | Fixed in `a09a1fe3d8` |
| R1-3 | Item 1 of `10. Threat model and security`, `docs/design/DIRSP-directory-space-view/design-record.md:511` at `0f9a106d4e` | `data(DecoratedKey)` is not overridden, so N different keys make N times the file system calls of one read, with no bound of its own (PRINCIPLE-043). Needs verification: settled by an override or a measurement. | security | Major | Fixed in `4f7c132025` |
| R1-4 | `8. Observability`, `docs/design/DIRSP-directory-space-view/design-record.md:460` at `0f9a106d4e` | A driver may retry the overloaded error on another node and return the rows of that node unmarked. Needs verification: the default retry policies of the Java and the Python driver are to be read. | compatibility | Minor | Fixed in `b24f90248b` |
| R1-5 | The row `REQ-DIRSP-037` of `Coverage`, `docs/design/DIRSP-directory-space-view/ac-coverage.md:76` at `0f9a106d4e` | The reason for no test does not hold: the class file scan that the record plans can prove that the table class names no metric, MBean or property. | correctness | Minor | Fixed in `82784f8499` |
| R1-6 | `Waivers`, `docs/design/DIRSP-directory-space-view/design-record.md:707` at `0f9a106d4e` | The pull request body names two waivers and the record one. The waiver of REQ-DIRSP-037 is to be added to the record or taken out of the body. | docs | Minor | Fixed in the pull request body |
| R1-7 | `Consequences`, `docs/design/DIRSP-directory-space-view/decisions/DEC-DIRSP-0006-a-refused-read-of-the-data-directories-table-gets-the-overloaded-error.md:74` at `0f9a106d4e` | "No client can add to the log" contradicts point 4: a read that fails on a file system is logged at ERROR. The claim is to be limited to refused reads. | correctness | Minor | Fixed in `31e3849df7` |
| R1-8 | `Consequences`, `docs/design/DIRSP-directory-space-view/decisions/DEC-DIRSP-0005-the-path-column-shows-the-location-as-the-configuration-gives-it.md:72` at `0f9a106d4e` | A role granted `SELECT` on this table alone cannot read the settings table, so it learns the paths here first. The claim is to be narrowed as the page does. | correctness | Minor | Fixed in `1327e4e0fb` |
| R1-9 | Fact 4 of `Context and problem statement`, `docs/design/DIRSP-directory-space-view/decisions/DEC-DIRSP-0004-one-read-of-the-data-directories-table-builds-its-rows-at-a-time.md:49` at `0f9a106d4e`, and point 9 of `4. Prior art reviewed`, `docs/design/DIRSP-directory-space-view/design-record.md:326` at `0f9a106d4e` | The disk usage monitor asks the file stores only while its guardrail is enabled, which is off by default. The condition is to be stated. | correctness | Minor | Fixed in `1018f2cf63` |
| R1-10 | `Context and problem statement`, `docs/design/DIRSP-directory-space-view/decisions/DEC-DIRSP-0002-the-data-directories-table-has-no-switch.md:46` at `0f9a106d4e` | PRINCIPLE-016 gives an additive feature a switch for a named risk. The record is to say why the bound of one thread makes one unneeded. | correctness | Minor | Fixed in `8b5393f924` |
| R1-11 | The section `Rows`, `docs/design/DIRSP-directory-space-view/page-data-directories.md:71` at `0f9a106d4e` | "Asks no file system for such a key" reads as if no file system were asked. It is to say that the key is never given to one. | correctness | Minor | Fixed in `41b29f11cc` |
| R1-12 | `description` at the head of the file, `docs/design/DIRSP-directory-space-view/page-data-directories.md:3` at `0f9a106d4e` | The description has 157 characters, over the limit of 155. | docs | Minor | Fixed in `0c99635952` |
| R1-13 | Point 3 of `4. Prior art reviewed`, `docs/design/DIRSP-directory-space-view/design-record.md:316` at `0f9a106d4e`, and point 5 of `4. Prior art reviewed`, `docs/design/DIRSP-directory-space-view/design-record.md:322` at `0f9a106d4e` | The line numbers of Apache Cassandra now are prose with no full citation, so the citation check could not read them. Each is to be cited in full. | correctness | Minor | Fixed in `6fefa3b220` |
| R1-14 | The message of commit `5bf1ec4091` | The commit has a subject and no body. | docs | Nit | Accepted: a commit of the branch is not rewritten, since the branch is never force pushed. The pull request is squash merged, so its title and body become the message on the line |
| R1-15 | `1. Problem, acceptance criteria and requirements`, `docs/design/DIRSP-directory-space-view/design-record.md:111` at `0f9a106d4e`, and the decision records | The first use of Apache Cassandra and of ChronitonDB carries no mark, as the reference pages do. | docs | Nit | Accepted: no design record and no decision record merged on the line carries a mark, and the pages for readers under `docs/reference/` and their skeletons carry it. The record follows the merged records |
| R1-16 | `Context and problem statement`, `docs/design/DIRSP-directory-space-view/decisions/DEC-DIRSP-0006-a-refused-read-of-the-data-directories-table-gets-the-overloaded-error.md:46` at `0f9a106d4e`, and `Context and problem statement`, `docs/design/DIRSP-directory-space-view/decisions/DEC-DIRSP-0007-the-node-keeps-no-count-of-the-refused-reads-of-the-data-directories-table.md:50` at `0f9a106d4e` | "Apache Cassandra now was not read" leaves the tree unclear. The commit is to be named, as the other records do. | docs | Nit | Fixed in `e871f545ca` |
| R2-1 | Item 4 of `Test plan`, `docs/design/DIRSP-directory-space-view/design-record.md:712` at `fb8d2f50e5` | Item 4 says that the refused second read makes no call of the supplier. Test 2 of `14. Testing` allows one call, for the comparison of the key. The two are to agree. | correctness | Minor | Fixed in `512ecd0f55` |
| R2-2 | `Decision outcome`, `docs/design/DIRSP-directory-space-view/decisions/DEC-DIRSP-0007-the-node-keeps-no-count-of-the-refused-reads-of-the-data-directories-table.md:66` at `fb8d2f50e5` | The chosen option, the sentence on "the three principles" and point 6 name PRINCIPLE-033, PRINCIPLE-039 and PRINCIPLE-051 only. Points 7 and 8 and the design record add PRINCIPLE-036 and PRINCIPLE-046. | correctness, docs | Minor | Fixed in `2dac153a43` |
| R2-3 | Item 12 of `9. Compatibility`, `docs/design/DIRSP-directory-space-view/design-record.md:538` at `fb8d2f50e5` | The item says that `AbstractVirtualTable` was not read on cassandra-6.0 and trunk. Point 12 of `4. Prior art reviewed` cites it on both. The item is to say which parts were read. | correctness | Minor | Fixed in `9bf1739245` |
| R2-4 | The row `REQ-DIRSP-037` of `Coverage`, `docs/design/DIRSP-directory-space-view/ac-coverage.md:76` at `fb8d2f50e5`, and the note of `Coverage`, `docs/design/DIRSP-directory-space-view/ac-coverage.md:36` at `fb8d2f50e5` | The row says Covered, but its test does not cover the part on a command. That part is to be split out, or the row is to give its reason (PRINCIPLE-063). | correctness | Minor | Fixed in `785d6682bf` and `bd64610b4f` |
| R2-5 | `ResponseFuture._set_result` in `8. Observability`, `docs/design/DIRSP-directory-space-view/design-record.md:500` at `fb8d2f50e5` | The cited file lies inside the archive of the Python driver and no commit follows it, so the citation could not be read. The path in the archive, the archive and the commit are to be cited. | correctness | Minor | Fixed in `bdc06306e8` |
| R2-6 | `RetryPolicy.on_request_error` in `8. Observability`, `docs/design/DIRSP-directory-space-view/design-record.md:500` at `fb8d2f50e5` | The same defect as R2-5 for the file of the retry policy, so the claim about its line 873 was not checked. | correctness | Minor | Fixed in `9d924bc3b4` |
| R2-7 | `DefaultRetryPolicy.onRequestError` in `8. Observability`, `docs/design/DIRSP-directory-space-view/design-record.md:500` at `fb8d2f50e5` | The citation of the Java driver 3.12.1 gives no jar path, no commit, and no line for the second method. Needs verification: the jar and the commit are to be named, or the line numbers dropped. | correctness | Minor | Fixed in `a5e88b925e` |
| R2-8 | Fact 5 of `Context and problem statement`, `docs/design/DIRSP-directory-space-view/decisions/DEC-DIRSP-0008-a-key-that-names-no-data-directory-asks-no-file-system.md:52` at `fb8d2f50e5` | The line 884 at `8580124b50ac` is prose with no full citation, the same kind as R1-13. It is to be cited in full. | correctness | Minor | Fixed in `dd0aee01a6` and `1ccdd708f8` |
| R2-9 | Point 7 of `Decision outcome`, `docs/design/DIRSP-directory-space-view/decisions/DEC-DIRSP-0008-a-key-that-names-no-data-directory-asks-no-file-system.md:71` at `fb8d2f50e5`, `Consequences`, `docs/design/DIRSP-directory-space-view/decisions/DEC-DIRSP-0008-a-key-that-names-no-data-directory-asks-no-file-system.md:75` at `fb8d2f50e5`, `10. Threat model and security`, `docs/design/DIRSP-directory-space-view/design-record.md:550` at `fb8d2f50e5`, and `14. Testing`, `docs/design/DIRSP-directory-space-view/design-record.md:589` at `fb8d2f50e5` | "As before" and "no longer" tell the history of the change. The design is to be stated as it is. | docs | Nit | Fixed in `39de220daa` |
| R2-10 | `Known limitations`, `docs/design/DIRSP-directory-space-view/page-data-directories.md:178` at `fb8d2f50e5` | The Known limitations of the record name the driver case, and the list of the page does not. The row is to be added to the page or taken out of the record. | docs | Nit | Fixed in `0b37f7c790` |
| R3-1 | The paragraph on what the code review reads in `14. Testing`, `docs/design/DIRSP-directory-space-view/design-record.md:624` at `a35f30ce8e` | The paragraph still traces "the change adds no command" to REQ-DIRSP-037, which covers no command since the split. REQ-DIRSP-052 is to be named for it, as the paragraph on what has no test does (PRINCIPLE-063). | correctness, docs, compatibility | Minor | Fixed in `344be8214e` |

1. **Fixed in `<hash>`**: the commit that fixes the finding, a commit of the pull request's branch. Several commits are joined with "and". A finding on the pull request's title or body is "Fixed in the pull request title" or "body".
2. **Accepted: `<reason>`**: the work product stays as it is, for the reason given. The reviewer judges the reason in the next round.
3. **Waived by `<the maintainers>`: `<reason>`**: the maintainers decided the finding needs no change, as "the maintainers" or "a maintainer, `<GitHub username>`". A waiver counts only as a maintainer's line in the set form on the pull request, such as `Waived: R1-3`: see [branching-and-review.md](../process/branching-and-review.md#the-review-record), item 4. Until then the disposition is Open.
4. **Open: `<what settles it>`**: no disposition yet, while the maintainers decide. A clean review leaves none open from an earlier round.

## 3. Decisions

### D1. What does a read by key ask the file systems for

- **Raised by:** R1-3.
- **Options:** A. A key that is the path of no data directory returns no row and asks no file system, and a key that is the path of one builds every row. B. A read by key asks only the directory that the key names. C. No change, with a named exception to PRINCIPLE-043.
- **Chosen:** A. A key that is the path of no data directory returns no row and asks no file system, and a key that is the path of one builds every row.
- **Reason:** It bounds what a list of keys can make the node ask its file systems, before any is asked, with one comparison in memory. The rows are still built in one way.
- **Decided by:** the maintainers, 2026-12-16, `DEC-DIRSP-0008` in `docs/design/DIRSP-directory-space-view/decisions/`.

## 4. Limits

Round 1 did not check the line numbers of Apache Cassandra now in points 3 and 5 of `4. Prior art reviewed` of the design record: they stood in prose with no full citation. Commit `6fefa3b220` cites each of them in full.

Round 2 left nothing not reviewed. It checked those line numbers, and they match the cited copies.

Round 3 left nothing not reviewed.

## 5. Exit decision

Accept: round 3 on `a35f30ce8e` found no blocker and no major, and every finding has a disposition. The maintainers decide by merging.

Confirmation: the commits after `a35f30ce8e` fix R3-1 and close this record.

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

# Review record: design record of #217 Let operators see which startup checks are enabled from CQL

| Field | Value |
|---|---|
| Title | Review record: design record of #217 Let operators see which startup checks are enabled from CQL |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Closed |
| Work product | Design record: `docs/design/STCHK-startup-checks-view/design-record.md` |
| Pull request | #218 |
| Version reviewed | `ce86812e3f` |
| Review type | Technical review (ISO/IEC 20246) |
| Reviewer | The project's review App |
| Author | Designer: chronitondb-agent |
| Decision maker | The maintainer who merges the pull request |
| References | Issue #217. The design record `docs/design/STCHK-startup-checks-view/design-record.md`, its coverage file `docs/design/STCHK-startup-checks-view/ac-coverage.md`, the page skeleton `docs/design/STCHK-startup-checks-view/page-startup-checks.md` and the decision records DEC-STCHK-0001 to DEC-STCHK-0003 under `docs/design/STCHK-startup-checks-view/decisions/`. |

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
| 1 | 2026-12-07 | `700b2e25aa` | The whole change | Changes requested | 0 | 2 | 12 | 3 |
| 2 | 2026-12-07 | `d588ec8d4f` | The changes since `700b2e25aa` | Changes requested | 0 | 1 | 5 | 1 |
| 3 | 2026-12-07 | `ce86812e3f` | The changes since `d588ec8d4f` | Clean | 0 | 0 | 1 | 1 |

## 2. Anomaly list

One row per finding, in the reviewer's order. The id is `R<round>-<number>`. A finding raised again in a later round gets a new id and names the earlier one. The source says which checklist raised the finding, or that the security engineer's review did. On Critical risk work the security engineer's findings reach the record only through the reviewer, and stand here as rows like any other.

| Id | Location | Description | Source | Classification | Disposition |
|---|---|---|---|---|---|
| R1-1 | The section `Checks that always run`, `docs/design/STCHK-startup-checks-view/page-startup-checks.md:70` at `700b2e25aa` | Says no setting turns one off. `cassandra.ignore_kernel_bug_1057843_check` skips the kernel bug check, and three checks skip off Linux. The record's term "always run" needs the same edge. | correctness, docs | Major | Fixed in `2a0a2898e2` |
| R1-2 | The head of the file, before `# system_views.startup_checks`, `docs/design/STCHK-startup-checks-view/page-startup-checks.md:1` at `700b2e25aa` | The skeleton has no `title` and `description` block, as the sibling skeletons and the shipped pages have, and its note does not ask for one. | docs | Major | Fixed in `a2bb42c970` |
| R1-3 | `A grant left behind` in the section `Moving back`, `docs/design/STCHK-startup-checks-view/page-startup-checks.md:176` at `700b2e25aa` | Leaves out that a grant left behind applies again once a node has the table, and that a grant given after the listing is left too. Section 9 item 6 of the record likewise. | compatibility, security | Minor | Fixed in `ec8cb5b230` |
| R1-4 | Item 4 of `9. Compatibility`, `docs/design/STCHK-startup-checks-view/design-record.md:403` at `700b2e25aa` | Does not say what a client meets when a statement prepared on an upgraded node is prepared again on a 5.0.9 node during the rolling upgrade. | compatibility | Minor | Fixed in `049f819e10` and `bc52bd2623` |
| R1-5 | Item 6 of `9. Compatibility`, `docs/design/STCHK-startup-checks-view/design-record.md:405` at `700b2e25aa` | Says the page and NEWS state the early stop of the preload, but REQ-STCHK-028 and 029, section 13 item 2 and the page tests hold only the recreation WARN. | docs | Minor | Fixed in `4146164844` |
| R1-6 | `A prepared statement on the table` in the section `Moving back`, `docs/design/STCHK-startup-checks-view/page-startup-checks.md:178` at `700b2e25aa` | "A share of" the cache is wrong: `SystemKeyspace.loadPreparedStatements` stops past 1.1 times `prepared_statements_cache_size`. | correctness | Minor | Fixed in `2fb73715f8` |
| R1-7 | The row `check_filesystem_ownership` of the section `Rows`, `docs/design/STCHK-startup-checks-view/page-startup-checks.md:61` at `700b2e25aa` | "Is set" leaves the empty value open. A property with no value gives false whatever the file says. Write "present", as the other rows do. | correctness | Minor | Fixed in `b967b1e6e1` |
| R1-8 | The note of the skeleton under `# system_views.startup_checks`, `docs/design/STCHK-startup-checks-view/page-startup-checks.md:20` at `700b2e25aa` | Asks to fill placeholders in angle brackets, but every bracket on the page is literal, among them the REVOKE refusal that REQ-STCHK-030 requires word for word. | correctness, docs | Minor | Fixed in `07490483df` |
| R1-9 | The section `Nodes without the table`, `docs/design/STCHK-startup-checks-view/page-startup-checks.md:150` at `700b2e25aa` | States the REVOKE refusal with no condition. The role must exist and the sender needs AUTHORIZE first, in `PermissionsManagementStatement.validate` and `authorize`. | docs | Minor | Fixed in `938f187ed1` and `bc52bd2623` |
| R1-10 | Failure behaviour in `13. Documentation`, `docs/design/STCHK-startup-checks-view/design-record.md:448` at `700b2e25aa` | Lists four failures "as the reference page states it", but the page has no table of them and no text for a read without a grant. | docs | Minor | Fixed in `1a09c49af7` |
| R1-11 | Known limitations in `13. Documentation`, `docs/design/STCHK-startup-checks-view/design-record.md:450` at `700b2e25aa` | "Has passed every check that refuses a start" overstates. A check that is off makes no test. The page says "every enabled check". | docs | Minor | Fixed in `0dcea7c2ae` |
| R1-12 | Item 4 of the section `Checks that always run`, `docs/design/STCHK-startup-checks-view/page-startup-checks.md:75` at `700b2e25aa` | `StartupChecks.checkValidLaunchDate` compares with 12 July 2008, the first open source release of Cassandra, not a release of Apache Cassandra. | correctness | Minor | Fixed in `a4ea1bda86` |
| R1-13 | `REQ-STCHK-025`, `docs/design/STCHK-startup-checks-view/design-record.md:202` at `700b2e25aa` | States an operator duty, not a system response, and joins two constraints. Restate it as what the page must state, and match its row of the coverage file. | correctness | Minor | Fixed in `7945db1ebb` |
| R1-14 | `1. Problem, acceptance criteria and requirements`, `docs/design/STCHK-startup-checks-view/design-record.md:139` at `700b2e25aa` | Says all three properties go through `isPresent`. The ownership property goes through `getBoolean(boolean)`, which tests for null. The row of the table above it is right. | correctness | Minor | Fixed in `155b046653` |
| R1-15 | Item 3 of `10. Threat model and security`, `docs/design/STCHK-startup-checks-view/design-record.md:428` at `700b2e25aa` | `ClientState.ensurePermission` tests at line 477 and returns at line 478. Cite 477 to 478. | correctness | Nit | Fixed in `b4429b3ad9` |
| R1-16 | `The step` in the section `Moving back`, `docs/design/STCHK-startup-checks-view/page-startup-checks.md:158` at `700b2e25aa` | The operator page carries the id REQ-STCHK-025. No shipped page of the virtual tables cites a requirement id. | docs | Nit | Accepted: `docs/process/standards.md` asks that a key word in a page of a design directory names its requirement. The note of the skeleton now has the developer take the ids out when the page moves, in `7945db1ebb` |
| R1-17 | The What list, the pull request body | Leaves out the generated index pages that the commits carry. Only item 40 of the checklist names them. | docs | Nit | Fixed in the pull request body |
| R2-1 | Items 4 and 6 of `9. Compatibility`, `docs/design/STCHK-startup-checks-view/design-record.md:406` at `d588ec8d4f` | The correctness check refused without a must-fix finding, over claims on Apache Cassandra 5.0.9 that it could not read. The reviewer read them at `b5f2a54210d5`: they hold. R2-7 makes them checkable. | correctness | Major | Fixed in `8eaa6b16ed` |
| R2-2 | The section `Checks that always run`, `docs/design/STCHK-startup-checks-view/page-startup-checks.md:92` at `d588ec8d4f` | Leaves out that `StartupChecks.checkMaxMapCount` returns where both disk access modes are standard. Term 7, point 2 of section 4 and item 1 of section 13 of the record likewise. | correctness | Minor | Fixed in `48024a58b3` |
| R2-3 | `REQ-STCHK-030`, `docs/design/STCHK-startup-checks-view/design-record.md:213` at `d588ec8d4f` | Gained "sent by a superuser for a role that exists", but `testPageGivesTheRefusalOfARevokeOnANodeWithoutTheTable` reads only the text. A page without the condition passes. | correctness | Minor | Fixed in `88909c785d` |
| R2-4 | Item 4 of `9. Compatibility`, `docs/design/STCHK-startup-checks-view/design-record.md:406` at `d588ec8d4f` | States as fact that a driver prepares the statement again on the older node, then says what a driver does was not read. It is to be written as a condition. | compatibility | Minor | Fixed in `6e723c1a0f` |
| R2-5 | Item 2 of `13. Documentation`, `docs/design/STCHK-startup-checks-view/design-record.md:448` at `d588ec8d4f` | The NEWS entry names the step but not that it is sent as a superuser to a node that has the table. REQ-STCHK-025 and REQ-STCHK-031 bind the page only. | docs | Minor | Fixed in `7c6ccad9fd` and `569600dde8` |
| R2-6 | `A grant left behind` in the section `Moving back`, `docs/design/STCHK-startup-checks-view/page-startup-checks.md:182` at `d588ec8d4f` | That a grant left behind applies again once a node has the table has no requirement, page test or NEWS line, and item 6 of section 9 of the record does not say so. | security | Minor | Fixed in `a985f50403` |
| R2-7 | Item 6 of `9. Compatibility`, `docs/design/STCHK-startup-checks-view/design-record.md:408` at `d588ec8d4f` | The claims on Apache Cassandra 5.0.9 for `SystemKeyspace.loadPreparedStatements`, `CassandraAuthorizer.java`, `ExecuteMessage.java` and `SelectStatement.java`, also in item 4, give no symbol, path and line at `b5f2a54210d5`. They hold. | correctness, compatibility | Nit | Fixed in `8eaa6b16ed` |
| R3-1 | Item 4 of `9. Compatibility`, `docs/design/STCHK-startup-checks-view/design-record.md:414` at `ce86812e3f`, and item 6 of `9. Compatibility`, `docs/design/STCHK-startup-checks-view/design-record.md:416` at `ce86812e3f` | Says `QueryProcessor.java` was not read in Apache Cassandra now, yet item 6 cites `QueryProcessor.preloadPreparedStatements` at `8b14f118b152`. The unread methods, `prepare` and `processStatement`, are to be named, as the page does. | correctness | Minor | Fixed in `5af9581168` |
| R3-2 | Item 6 of `9. Compatibility`, `docs/design/STCHK-startup-checks-view/design-record.md:416` at `ce86812e3f` | One sentence names the reference page twice: "The reference page says both, and the reference page and NEWS ... say". It is to be joined into one plain sentence. | docs | Nit | Fixed in `1129891b1c` |

1. **Fixed in `<hash>`**: the commit that fixes the finding, a commit of the pull request's branch. Several commits are joined with "and". A finding on the pull request's title or body is "Fixed in the pull request title" or "body".
2. **Accepted: `<reason>`**: the work product stays as it is, for the reason given. The reviewer judges the reason in the next round.
3. **Waived by `<the maintainers>`: `<reason>`**: the maintainers decided the finding needs no change, as "the maintainers" or "a maintainer, `<GitHub username>`". A waiver counts only as a maintainer's line in the set form on the pull request, such as `Waived: R1-3`: see [branching-and-review.md](../process/branching-and-review.md#the-review-record), item 4. Until then the disposition is Open.
4. **Open: `<what settles it>`**: no disposition yet, while the maintainers decide. A clean review leaves none open from an earlier round.

## 3. Decisions

No decisions.

## 4. Limits

None.

## 5. Exit decision

Accept: round 3 on `ce86812e3f` found no blocker and no major, and every finding has a disposition. The maintainers decide by merging.

Confirmation: the commits after `ce86812e3f` fix R3-1 and R3-2 and close this record.

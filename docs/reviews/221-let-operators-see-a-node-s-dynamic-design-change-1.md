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

# Review record: version 2 of the design record of #221 Let operators see a node's dynamic snitch scores with nodetool

| Field | Value |
|---|---|
| Title | Review record: version 2 of the design record of #221 Let operators see a node's dynamic snitch scores with nodetool |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Closed |
| Work product | Design record: `docs/design/SNTCH-dynamic-snitch-scores/design-record.md` |
| Pull request | #225 |
| Version reviewed | `8d548fd5d4` |
| Review type | Technical review (ISO/IEC 20246) |
| Reviewer | The project's review App |
| Author | Designer: chronitondb-agent |
| Decision maker | The maintainer who merges the pull request |
| References | Issue #221. Version 2 of the design record `docs/design/SNTCH-dynamic-snitch-scores/design-record.md`, its coverage file `docs/design/SNTCH-dynamic-snitch-scores/ac-coverage.md` and the decision record DEC-SNTCH-0005 under `docs/design/SNTCH-dynamic-snitch-scores/decisions/`. Version 1 of the record was reviewed in `docs/reviews/221-let-operators-see-a-node-s-dynamic-design.md`. |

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
| 1 | 2026-12-17 | `78d2f810c0` | The whole change | Changes requested | 0 | 1 | 2 | 2 |
| 2 | 2026-12-17 | `8d548fd5d4` | The changes since `78d2f810c0` | Clean | 0 | 0 | 1 | 0 |

## 2. Anomaly list

One row per finding, in the reviewer's order. The id is `R<round>-<number>`. A finding raised again in a later round gets a new id and names the earlier one. The source says which checklist raised the finding, or that the security engineer's review did. On Critical risk work the security engineer's findings reach the record only through the reviewer, and stand here as rows like any other.

| Id | Location | Description | Source | Classification | Disposition |
|---|---|---|---|---|---|
| R1-1 | The part `The node` of test 10 in `14. Testing`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:498` at `78d2f810c0` | `doAuthSetup(false)` after `requireAuthentication` sets up the CIDR authoriser a second time. Its new cache registers an MBean name that is taken and throws, so the setup never completes. | correctness | Major | Fixed in `ce3ac476e7` |
| R1-2 | Test 10 of section 14, `testRoleThatLacksOneOfTheFourGrantsIsRefused`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:504` at `78d2f810c0` | Any `SecurityException` passes, so a failed login passes as a missing grant. The step and the error of the proxy are not stated for each role. | Security review | Minor | Fixed in `115ab5fb0c` |
| R1-3 | The part `The roles` of test 10 in `14. Testing`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:502` at `78d2f810c0` | Needs verification: says that CQL makes the roles and not by which path. `CREATE ROLE` reads the user of its client, which a run inside the node does not have. | correctness | Minor | Fixed in `114ced5812` |
| R1-4 | `Decision outcome` of DEC-SNTCH-0005, `docs/design/SNTCH-dynamic-snitch-scores/decisions/DEC-SNTCH-0005-the-design-record-lists-three-more-test-files.md:61` at `78d2f810c0`, and its `References` row at line 26 | PRINCIPLE-063 does not fit: every requirement already had a test. The gaps are gaps of depth, which PRINCIPLE-067 and the testing page cover. | docs | Nit | Fixed in `634a5b78cb` |
| R1-5 | The edge cases of `14. Testing`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:506` at `78d2f810c0` | "a node that was restarted and runs at the same time" reads as one case. The restarted node and the runs at the same time are two. | docs | Nit | Fixed in `b5ee3c730e` |
| R2-1 | The part `How the statements run` of test 10 in `14. Testing`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:506` at `8d548fd5d4` | The part `One setup` puts the setup before the class, and `useSuperUser` and `executeNet` are instance methods of `CQLTester`. The method that makes the roles and the grants once for both test methods is not named. | correctness | Minor | Fixed in `eca1815853` |

1. **Fixed in `<hash>`**: the commit that fixes the finding, a commit of the pull request's branch. Several commits are joined with "and". A finding on the pull request's title or body is "Fixed in the pull request title" or "body".
2. **Accepted: `<reason>`**: the work product stays as it is, for the reason given. The reviewer judges the reason in the next round.
3. **Waived by `<the maintainers>`: `<reason>`**: the maintainers decided the finding needs no change, as "the maintainers" or "a maintainer, `<GitHub username>`". A waiver counts only as a maintainer's line in the set form on the pull request, such as `Waived: R1-3`: see [branching-and-review.md](../process/branching-and-review.md#the-review-record), item 4. Until then the disposition is Open.
4. **Open: `<what settles it>`**: no disposition yet, while the maintainers decide. A clean review leaves none open from an earlier round.

## 3. Decisions

No decisions.

## 4. Limits

None.

## 5. Exit decision

Accept: round 2 on `8d548fd5d4` found no blocker and no major, and every finding has a disposition. The maintainers decide by merging.

Confirmation: the commits after `8d548fd5d4` fix R2-1 and close this record.

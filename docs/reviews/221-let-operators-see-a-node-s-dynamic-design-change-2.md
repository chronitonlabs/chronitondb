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

# Review record: version 3 of the design record of #221 Let operators see a node's dynamic snitch scores with nodetool

| Field | Value |
|---|---|
| Title | Review record: version 3 of the design record of #221 Let operators see a node's dynamic snitch scores with nodetool |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Closed |
| Work product | Design record: `docs/design/SNTCH-dynamic-snitch-scores/design-record.md` |
| Pull request | #228 |
| Version reviewed | `6ba5178cf0` |
| Review type | Technical review (ISO/IEC 20246) |
| Reviewer | The project's review App |
| Author | Designer: chronitondb-agent |
| Decision maker | The maintainer who merges the pull request |
| References | Issue #221. Version 3 of the design record `docs/design/SNTCH-dynamic-snitch-scores/design-record.md`, its coverage file `docs/design/SNTCH-dynamic-snitch-scores/ac-coverage.md` and the decision record DEC-SNTCH-0006 under `docs/design/SNTCH-dynamic-snitch-scores/decisions/`. Version 1 of the record was reviewed in `docs/reviews/221-let-operators-see-a-node-s-dynamic-design.md` and version 2 in `docs/reviews/221-let-operators-see-a-node-s-dynamic-design-change-1.md`. |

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
| 1 | 2026-12-18 | `fdfb1f05ee` | The whole change | Clean | 0 | 0 | 4 | 1 |
| 2 | 2026-12-18 | `6ba5178cf0` | The changes since `1846445337` | Clean | 0 | 0 | 3 | 0 |

After round 1 a maintainer asked, 2026-12-18, for one requirement that states the behaviour of the four JMX permissions, traced by test 11 and recorded in DEC-SNTCH-0006, with REQ-SNTCH-022 kept as merged. Commit `57fedef0a7` adds it as REQ-SNTCH-031. The confirmation pass of round 1, on `1846445337`, found one major, three minors and one nit: four of them in that commit and one in the fix of R1-2. A pass is no round and has no row. A maintainer then requested changes on the pull request, 2026-12-18: test 7 or the sentence on how it is built is corrected, and the minors and the nit are settled. Five changes answer the request. The text on REQ-SNTCH-031 says how test 7 is built, and test 7 names its one role and its cache setting: commits `08bd084512` and `dea1cd3de5`. That text names the tests behind a grant on a wider resource: commit `a3f1d5b88f`. DEC-SNTCH-0006 lists the options of its second question: commit `8f5a8904ec`. Test 11 cites line 1046 of `ccmlib/common.py`: commit `12e7a818fb`. DEC-SNTCH-0006 carries the day of its newest decision: commits `20b91c34a0` and `7462a15b3b`. The request opens round 2.

## 2. Anomaly list

One row per finding, in the reviewer's order. The id is `R<round>-<number>`. A finding raised again in a later round gets a new id and names the earlier one. The source says which checklist raised the finding, or that the security engineer's review did. On Critical risk work the security engineer's findings reach the record only through the reviewer, and stand here as rows like any other.

| Id | Location | Description | Source | Classification | Disposition |
|---|---|---|---|---|---|
| R1-1 | Test 11 of section 14, `test_a_role_with_the_four_permissions_sees_the_scores`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:523` at `fdfb1f05ee` | The function never shows on its own cluster that JMX login is on: `replaces_in_file` of ccm matches nothing without a report. No run tries a wrong login. A failed login prints `Provided username`, not `Authentication error`. | Security review | Minor | Fixed in `349b30c392` |
| R1-2 | The part `The nodes` of test 11 in `14. Testing`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:517` at `fdfb1f05ee` | The wait for `Created default superuser` with `Cluster.wait_for_any_log` names no bound. `TestAuth.prepare` gives 25 seconds. The record does not say that its expiry is a breach. | correctness | Minor | Fixed in `76b02ef22e` and `12e7a818fb` |
| R1-3 | The part `The nodes` of test 11 in `14. Testing`, the comparison with `TestJMXAuth.prepare`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:517` at `fdfb1f05ee` | Says "the same two settings". `TestJMXAuth.prepare` also sets `permissions_validity_in_ms` to 0. The record neither names it nor says why test 11 leaves it out. | correctness | Minor | Fixed in `9abbd1bb6a` |
| R1-4 | `Shared with open items`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:654` at `fdfb1f05ee` | Says that two pull requests change the index pages under `docs/index/`. #224 and #226 change them too, so four do. | correctness | Minor | Fixed in `cdc39319fe` |
| R1-5 | Item 4 of `Decision outcome` of DEC-SNTCH-0006, `docs/design/SNTCH-dynamic-snitch-scores/decisions/DEC-SNTCH-0006-the-design-record-lists-a-python-test-of-the-four-jmx-permissions.md:64` at `fdfb1f05ee` | A binding item with no key word of BCP 14, unlike items 1 to 3. | docs | Nit | Fixed in `7e9c181936` |
| R2-1 | Item 4 of `Decision outcome` of DEC-SNTCH-0006, `docs/design/SNTCH-dynamic-snitch-scores/decisions/DEC-SNTCH-0006-the-design-record-lists-a-python-test-of-the-four-jmx-permissions.md:72` at `6ba5178cf0`, and the row of version 3 in `Revision history`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:42` at `6ba5178cf0` | Item 4 allows one change to test 7 and names its role and its cache setting. Test 7 also gains `StubAuthorizer.clear` before each run. Neither item 4 nor the row names that step. | correctness | Minor | Fixed in `d492906e59` |
| R2-2 | The paragraph `What REQ-SNTCH-031 binds` of `Requirements`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:215` at `6ba5178cf0` | Rests the rule for a grant on a wider resource on `AuthorizationProxyTest`. The list of suites of Apache Cassandra run unchanged, at lines 566 to 576, lacks that class. | tests | Minor | Fixed in `adcf075c3c` |
| R2-3 | Test 7 of `14. Testing`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:491` at `6ba5178cf0` | The claim that `cassandra-test-jaas.conf` names `test_role` at its line 3 cites no project, branch or commit. The claim itself is right. | correctness | Minor | Fixed in `d89c832409` |

1. **Fixed in `<hash>`**: the commit that fixes the finding, a commit of the pull request's branch. Several commits are joined with "and". A finding on the pull request's title or body is "Fixed in the pull request title" or "body".
2. **Accepted: `<reason>`**: the work product stays as it is, for the reason given. The reviewer judges the reason in the next round.
3. **Waived by `<the maintainers>`: `<reason>`**: the maintainers decided the finding needs no change, as "the maintainers" or "a maintainer, `<GitHub username>`". A waiver counts only as a maintainer's line in the set form on the pull request, such as `Waived: R1-3`: see [branching-and-review.md](../process/branching-and-review.md#the-review-record), item 4. Until then the disposition is Open.
4. **Open: `<what settles it>`**: no disposition yet, while the maintainers decide. A clean review leaves none open from an earlier round.

## 3. Decisions

No decisions.

## 4. Limits

None.

## 5. Exit decision

Accept: round 2 on `6ba5178cf0` found no blocker and no major, and every finding has a disposition. The maintainers decide by merging.

Confirmation: the commits after `6ba5178cf0` fix R2-1, R2-2 and R2-3 and close this record.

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

# Review record: design record of #221 Let operators see a node's dynamic snitch scores with nodetool

| Field | Value |
|---|---|
| Title | Review record: design record of #221 Let operators see a node's dynamic snitch scores with nodetool |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Closed |
| Work product | Design record: `docs/design/SNTCH-dynamic-snitch-scores/design-record.md` |
| Pull request | #222 |
| Version reviewed | `84c2b2b34b` |
| Review type | Technical review (ISO/IEC 20246) |
| Reviewer | The project's review App |
| Author | Designer: chronitondb-agent |
| Decision maker | The maintainer who merges the pull request |
| References | Issue #221. The design record `docs/design/SNTCH-dynamic-snitch-scores/design-record.md`, its coverage file `docs/design/SNTCH-dynamic-snitch-scores/ac-coverage.md`, the page skeleton `docs/design/SNTCH-dynamic-snitch-scores/page-dynamicsnitchscores.md` and the decision records DEC-SNTCH-0001 to DEC-SNTCH-0004 under `docs/design/SNTCH-dynamic-snitch-scores/decisions/`. |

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
| 1 | 2026-12-16 | `0fe9a7f77c` | The whole change | Changes requested | 0 | 2 | 16 | 3 |
| 2 | 2026-12-16 | `84c2b2b34b` | The changes since `0fe9a7f77c` | Clean | 0 | 0 | 7 | 2 |

## 2. Anomaly list

One row per finding, in the reviewer's order. The id is `R<round>-<number>`. A finding raised again in a later round gets a new id and names the earlier one. The source says which checklist raised the finding, or that the security engineer's review did. On Critical risk work the security engineer's findings reach the record only through the reviewer, and stand here as rows like any other.

| Id | Location | Description | Source | Classification | Disposition |
|---|---|---|---|---|---|
| R1-1 | The `Touches` row of the control table, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:33` at `0fe9a7f77c` | Omits new input or privilege. Section 10 names a new entry point that parses keys and needs four JMX permissions. | correctness, security | Major | Fixed in `24aaa9058e` |
| R1-2 | The head of the file, before `# nodetool dynamicsnitchscores`, `docs/design/SNTCH-dynamic-snitch-scores/page-dynamicsnitchscores.md:18` at `0fe9a7f77c` | The skeleton has no block with a title and a description and no BCP 14 sentence, which the four sibling skeletons carry. | docs | Major | Fixed in `20c78261f3` |
| R1-3 | Step 3 of `1. Problem, acceptance criteria and requirements` and `REQ-SNTCH-014`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:135` at `0fe9a7f77c` | The error text for a key that cannot be split is not fixed. The exception of the library names only the text after the last slash, not the key. | correctness, docs | Minor | Fixed in `94c4078db4` and `39e7c0b295` |
| R1-4 | The section `Answers and errors`, `docs/design/SNTCH-dynamic-snitch-scores/page-dynamicsnitchscores.md:85` at `0fe9a7f77c` | The table lacks the snitch removed during a run, the nodetool without the command, the MBean that is not registered yet, and the help pointer line that follows the error. | correctness | Minor | Fixed in `1375b91a2f` |
| R1-5 | Detail 8 of `5. Idiom and consistency`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:305` at `0fe9a7f77c` | The help description that an operator sees has no row on the page and no test. | docs | Minor | Fixed in `7ebe45453d` |
| R1-6 | `3. Apache Cassandra behaviour preservation`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:226` at `0fe9a7f77c` | Puts the extra entry of `nodetool help` under the edge of PRINCIPLE-002, which covers what a node holds. The delta entry has to record it. | compatibility | Minor | Fixed in `0b3361583c` |
| R1-7 | Item 5 of `9. Compatibility`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:391` at `0fe9a7f77c`, and the section `A nodetool without the command`, `docs/design/SNTCH-dynamic-snitch-scores/page-dynamicsnitchscores.md:114` at `0fe9a7f77c` | No statement of the new command run against a node of Apache Cassandra 5.0.9 or older. | compatibility | Minor | Fixed in `415d942d1f` and `f8b9489e8c` and `5fb173b939` |
| R1-8 | `More information`, `docs/design/SNTCH-dynamic-snitch-scores/decisions/DEC-SNTCH-0001-nodetool-gains-the-command-dynamicsnitchscores.md:76` at `0fe9a7f77c` | Says one edit to a file of Apache Cassandra. The design plans two, in `NodeTool.java` and `DescribeCluster.java`. | compatibility, correctness | Minor | Fixed in `a5d0afd661` |
| R1-9 | The section `Columns`, `docs/design/SNTCH-dynamic-snitch-scores/page-dynamicsnitchscores.md:52` at `0fe9a7f77c` | Orders equal scores by address. `REQ-SNTCH-007` orders them by key, and `/10.0.0.10:7000` sorts before `/10.0.0.1:7000`. | correctness | Minor | Fixed in `62a7859a4f` |
| R1-10 | The row `REQ-SNTCH-007`, `docs/design/SNTCH-dynamic-snitch-scores/ac-coverage.md:46` at `0fe9a7f77c` | The data of the tie test sorts the same by key and by address, so the test cannot fail for the wrong order. | correctness | Minor | Fixed in `db53fee11b` |
| R1-11 | `More information`, `docs/design/SNTCH-dynamic-snitch-scores/decisions/DEC-SNTCH-0003-a-node-with-the-dynamic-snitch-off-answers-in-one-line.md:74` at `0fe9a7f77c` | Points to section 5 for the check whether the dynamic snitch is enabled. It is in step 1 of section 1 and in section 3. | correctness | Minor | Fixed in `de728d10fb` |
| R1-12 | `Decision outcome` of DEC-SNTCH-0001 to DEC-SNTCH-0004, `docs/design/SNTCH-dynamic-snitch-scores/decisions/DEC-SNTCH-0001-nodetool-gains-the-command-dynamicsnitchscores.md:59` at `0fe9a7f77c` and the same section of the other three | The normative outcomes use no BCP 14 key word, as rule 4 of `docs/decisions/README.md` asks. | docs, correctness | Minor | Fixed in `0c348a5bd2` |
| R1-13 | `More information`, `docs/design/SNTCH-dynamic-snitch-scores/decisions/DEC-SNTCH-0002-the-command-lists-the-nodes-the-snitch-holds-a-score-for.md:78` at `0fe9a7f77c` | The claim on `nodetool listpendinghints` cites no code and reads as if PRINCIPLE-059 said it. | docs | Minor | Fixed in `81fda7ff1a` |
| R1-14 | The rows `REQ-SNTCH-016` and `REQ-SNTCH-017`, `docs/design/SNTCH-dynamic-snitch-scores/ac-coverage.md:55` at `0fe9a7f77c` | No test checks the example block of the page: the header, the decimal places, the widths and the form with `-pp`. | docs | Minor | Fixed in `5efd3eee24` |
| R1-15 | Problem 7 of `Where problems could occur`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:546` at `0fe9a7f77c` | A node with no row ranks as best, as `DynamicEndpointSnitch.compareEndpoints` does. The record calls that reading a mistake. | correctness | Minor | Fixed in `69ee0213d0` |
| R1-16 | `Where problems could occur`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:538` at `0fe9a7f77c` | The order, worst first, differs from the Risk row: problem 2 is the worst and problem 1 comes first. | correctness | Minor | Fixed in `0209b38875` |
| R1-17 | Item 1 of `Test plan`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:550` at `0fe9a7f77c` | Needs verification: the help tests catch a second command of the same name only if the command line library refuses one. | correctness | Minor | Fixed in `f4c4d84a6b` and `39e7c0b295` |
| R1-18 | Item 1 of `10. Threat model and security`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:415` at `0fe9a7f77c` | The mitigation that no key is looked up has no requirement id and no row in the coverage file. | correctness, security | Minor | Fixed in `fe2f6961a8` and `39e7c0b295` |
| R1-19 | Points 10 and 17 of `4. Prior art reviewed`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:254` at `0fe9a7f77c` | The titles use a word that the prose check warns on. | docs | Nit | Fixed in `da735b124e` |
| R1-20 | The first use of Apache Cassandra, in the `References` row, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:28` at `0fe9a7f77c`, and the first use in the decision records | No registered mark on the first use of the name. | docs | Nit | Fixed in `3179ef585b` |
| R1-21 | The rows `REQ-SNTCH-009`, `REQ-SNTCH-011` and `REQ-SNTCH-017`, `docs/design/SNTCH-dynamic-snitch-scores/ac-coverage.md:48` at `0fe9a7f77c` | "The empty line" reads as a blank line. The term has to name the text. | docs | Nit | Fixed in `c340241efc` |
| R2-1 | Item 5 of `9. Compatibility`, the citation of `DynamicEndpointSnitchMBean.getScoresWithPort`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:408` at `84c2b2b34b` | The citation does not resolve: `cassandra-5.0.9` is a release tag and no branch. | correctness | Minor | Fixed in `6dca58a8b0` |
| R2-2 | Item 5 of `9. Compatibility`, the citation of `EndpointSnitchInfoMBean.getSnitchName`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:408` at `84c2b2b34b` | The citation does not resolve, for the cause of R2-1. The cited line itself is right. | correctness | Minor | Fixed in `6dca58a8b0` |
| R2-3 | Item 5 of `9. Compatibility`, the citation of `InetAddressAndPort.toString(InetAddress, int)`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:408` at `84c2b2b34b` | The citation does not resolve, for the cause of R2-1. The cited line itself is right. | correctness | Minor | Fixed in `6dca58a8b0` |
| R2-4 | The section `A node of another release`, `docs/design/SNTCH-dynamic-snitch-scores/page-dynamicsnitchscores.md:130` at `84c2b2b34b` | States as a fact that the attribute exists since 4.0, which the record says was not read. Says nothing of a node without the attribute, though the record says the page covers it. | correctness, docs, compatibility | Minor | Fixed in `4c8cc915b4` |
| R2-5 | The section `Which nodes have a row`, `docs/design/SNTCH-dynamic-snitch-scores/page-dynamicsnitchscores.md:73` at `84c2b2b34b` | Says that a replica with no row ranks as one with the score 0. `DynamicEndpointSnitch.defaultStore` returns its severity, as problem 7 of the record says. | correctness | Minor | Fixed in `506474ca73` |
| R2-6 | Item 3 of `Decision outcome`, `docs/design/SNTCH-dynamic-snitch-scores/decisions/DEC-SNTCH-0001-nodetool-gains-the-command-dynamicsnitchscores.md:64` at `84c2b2b34b` | The MUST says no call beside the two reads. `REQ-SNTCH-013` limits that to the method `execute`, and `NodeProbe.connect` makes more calls. | correctness | Minor | Fixed in `dd8d8ba594` |
| R2-7 | The switch cell of the help row in the table of `3. Apache Cassandra behaviour preservation`, `docs/design/SNTCH-dynamic-snitch-scores/design-record.md:240` at `84c2b2b34b` | The cell gives no accepted reason for a departure without a switch. The text below the table names it a difference in what operators see, with PRINCIPLE-002. | compatibility | Minor | Fixed in `921b0d2172` |
| R2-8 | The Summary of the pull request body, bullet 2 | Says that the two edits to files of Apache Cassandra change no behaviour. The record names one departure, the one more entry of `nodetool help`. | docs | Nit | Fixed in the pull request body |
| R2-9 | The first use of Apache Cassandra, in the row `REQ-SNTCH-019`, `docs/design/SNTCH-dynamic-snitch-scores/ac-coverage.md:58` at `84c2b2b34b`, and the pull request body | No registered mark on the first use of the name, unlike the record and the decision records. | docs | Nit | Fixed in `29c9a156b3` |

1. **Fixed in `<hash>`**: the commit that fixes the finding, a commit of the pull request's branch. Several commits are joined with "and". A finding on the pull request's title or body is "Fixed in the pull request title" or "body".
2. **Accepted: `<reason>`**: the work product stays as it is, for the reason given. The reviewer judges the reason in the next round.
3. **Waived by `<the maintainers>`: `<reason>`**: the maintainers decided the finding needs no change, as "the maintainers" or "a maintainer, `<GitHub username>`". A waiver counts only as a maintainer's line in the set form on the pull request, such as `Waived: R1-3`: see [branching-and-review.md](../process/branching-and-review.md#the-review-record), item 4. Until then the disposition is Open.
4. **Open: `<what settles it>`**: no disposition yet, while the maintainers decide. A clean review leaves none open from an earlier round.

## 3. Decisions

No decisions.

## 4. Limits

None.

## 5. Exit decision

Accept: round 2 on `84c2b2b34b` found no blocker and no major, and every finding has a disposition. The maintainers decide by merging.

Confirmation: the commits after `84c2b2b34b` fix R2-1, R2-2, R2-3, R2-4, R2-5, R2-6, R2-7 and R2-9 and close this record.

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

# Review record: code change of #221 Let operators see a node's dynamic snitch scores with nodetool

| Field | Value |
|---|---|
| Title | Review record: code change of #221 Let operators see a node's dynamic snitch scores with nodetool |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Closed |
| Work product | Code change: `agent/221-let-operators-see-a-node-s-dynamic/chronitondb-sandbox` |
| Pull request | #224 |
| Version reviewed | `b22193eeb4` |
| Review type | Technical review (ISO/IEC 20246) |
| Reviewer | The project's review App |
| Author | Developer: chronitondb-agent |
| Decision maker | The maintainer who merges the pull request |
| References | Issue #221. The design record `docs/design/SNTCH-dynamic-snitch-scores/design-record.md` and its coverage file `docs/design/SNTCH-dynamic-snitch-scores/ac-coverage.md`. |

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
| 1 | 2026-12-17 | `fbfc887369` | The whole change | Changes requested | 1 | 1 | 4 | 2 |
| 2 | 2026-12-21 | `f7c82f366e` | The commits after `fbfc887369` | Changes requested | 0 | 1 | 3 | 0 |
| 3 | 2026-12-21 | `b22193eeb4` | The commits after `f7c82f366e` | Clean | 0 | 0 | 0 | 0 |

## 2. Anomaly list

One row per finding, in the reviewer's order. The id is `R<round>-<number>`. A finding raised again in a later round gets a new id and names the earlier one. The source says which checklist raised the finding, or that the security engineer's review did. On Critical risk work the security engineer's findings reach the record only through the reviewer, and stand here as rows like any other.

| Id | Location | Description | Source | Classification | Disposition |
|---|---|---|---|---|---|
| R1-1 | Exceptions, item 1, the pull request body at `fbfc887369` | The four JMX grants are proven on one unit test node only, not on running nodes. The reason rules out the in-JVM nodes, not the Python test. Add that test or name the limit (PRINCIPLE-067). | tests | Blocker | Fixed in `3be177ae41` |
| R1-2 | Verification, and items 1 and 7 of the Evidence checklist, the pull request body at `fbfc887369` | Gives six classes, 37 tests, the Python test not run and base `d51cbb7592`, where the evidence gives nine classes, 46 tests, the Python test run and base `a548e76f4a5c`. | docs, tests | Major | Fixed in the pull request body |
| R1-3 | `Columns`, `docs/reference/nodetool/dynamicsnitchscores.md:63` at `fbfc887369`, and `Which nodes have a row`, `docs/reference/nodetool/dynamicsnitchscores.md:71` at `fbfc887369` | Says the severity is always added and always ranks a node with no row. Not so with `cassandra.ignore_dynamic_snitch_severity` set, per `DynamicEndpointSnitch.USE_SEVERITY`. | correctness | Minor | Fixed in `4d5495d4e3` |
| R1-4 | What, the pull request body at `fbfc887369` | Does not name the review record, the three test classes the tester added or the fix of the Python test that the commits carry. | docs | Minor | Fixed in the pull request body |
| R1-5 | `DynamicSnitchScores.execute`, `src/java/org/chronitondb/nodetool/DynamicSnitchScores.java:52` at `fbfc887369` | Does four jobs: the check that the snitch is on, the read with its catch, the sort and the table. Small private methods would read better. | maintainability | Minor | Fixed in `0177d26e18` |
| R1-6 | `DynamicSnitchScores.OFF_LINE`, `NO_SCORES_LINE`, `ENDPOINT` and `SCORE`, `src/java/org/chronitondb/nodetool/DynamicSnitchScores.java:46` at `fbfc887369` | Public, yet the distributed tests repeat the same text in constants of their own. Use them in the tests or narrow them. | maintainability | Minor | Fixed in `7c94bf8075` |
| R1-7 | `DynamicSnitchScores.execute`, `src/java/org/chronitondb/nodetool/DynamicSnitchScores.java:95` at `fbfc887369` | The format `%.8f` is a design decision with no name. | maintainability | Nit | Fixed in `02bddfd02c` |
| R1-8 | `DynamicSnitchScoresTest.EARLIER_COMMANDS`, `test/unit/org/chronitondb/nodetool/DynamicSnitchScoresTest.java:53` at `fbfc887369` | The Javadoc tells when the list was taken, not what it is for. | docs | Nit | Fixed in `73bc65ce7e` |
| R2-1 | `TestDynamicSnitchScoresJmxGrants.prepare`, `test/distributed/org/chronitondb/nodetool/python/dynamic_snitch_scores_jmx_grants_test.py:90` at `f7c82f366e` | In repeat run 1 the four grants function timed out at cluster start and passed only on a retry. The body says 3 of 3 with no cause. Explain it, or rerun with no retry (PRINCIPLE-066). | tests | Major | Fixed in `53cfc62323` |
| R2-2 | `DynamicSnitchScoresRowsNodesTest.testRunsAtTheSameTime`, `test/distributed/org/chronitondb/nodetool/test/DynamicSnitchScoresRowsNodesTest.java:335` at `f7c82f366e` | The eight runs now read node 1 inside the node through its own MBean server. Test 8 of the design record says each run and each map read goes over JMX. Record the departure and why. | tests | Minor | Fixed in the pull request body |
| R2-3 | Which tests prove which claim, and Impact analysis, the pull request body at `f7c82f366e` | Still names `a548e76f4a5c` for citations and base `d51cbb7592` for the impact analysis. The base is `6ec65dabf282`. Name the commit that was read. | docs, tests | Minor | Fixed in the pull request body |
| R2-4 | `DynamicSnitchScores.split`, `src/java/org/chronitondb/nodetool/DynamicSnitchScores.java:127` at `f7c82f366e`, and `DynamicSnitchScores.NAME` and `DESCRIPTION`, `src/java/org/chronitondb/nodetool/DynamicSnitchScores.java:45` at `f7c82f366e` | `split` is package private and `NAME` and `DESCRIPTION` are public, yet only the class itself uses them. Narrow them, as R1-6 did for the other four. | maintainability | Minor | Fixed in `abcc583d9e` |

## 3. Decisions

No decisions.

## 4. Limits

None.

## 5. Exit decision

Accept: round 3 on `b22193eeb4` found no blocker and no major, and every finding has a disposition. The maintainers decide by merging.

Confirmation: the commits after `b22193eeb4` close this record.

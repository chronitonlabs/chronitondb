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

# Review record: design record of #211 Let operators see how long a node has been up from CQL

| Field | Value |
|---|---|
| Title | Review record: design record of #211 Let operators see how long a node has been up from CQL |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Closed |
| Work product | Design record: `docs/design/JVMRT-jvm-runtime-view/design-record.md` |
| Pull request | #212 |
| Version reviewed | `9287c18dfe` |
| Review type | Technical review (ISO/IEC 20246) |
| Reviewer | The project's review App |
| Author | Designer: chronitondb-agent |
| Decision maker | The maintainer who merges the pull request |
| References | Issue #211. The design record `docs/design/JVMRT-jvm-runtime-view/design-record.md`, its coverage file `docs/design/JVMRT-jvm-runtime-view/ac-coverage.md`, the page skeleton `docs/design/JVMRT-jvm-runtime-view/page-jvm-runtime.md` and the decision records DEC-JVMRT-0001 to DEC-JVMRT-0004 under `docs/design/JVMRT-jvm-runtime-view/decisions/`. |

A review record has no version. Its history is the commits of this file.

Location: `docs/reviews/<work>.md`, where `<work>` is the pull request's branch without its first part, `agent/` or a username, and without the line. An import branch keeps its first part, as `import-`. Process: [branching-and-review.md](../process/branching-and-review.md#the-review-record). Structure: the review record of ISO/IEC 20246 and the review report and anomaly list of IEEE 1028. The review record of a security fix is not committed to the branch that lands: it is kept in the private advisory and stays there after disclosure, see [security.md](../process/security.md#private-until-disclosure).

Only the project's own automation keeps this record: it is the committed record of the review of a pull request the automation wrote. An outside contributor writes none, and on such a pull request the verdict's own review comment for the round carries the findings, one row for each finding. The author keeps this record current and commits it with the change: when the pull request opens, after each review round and after the last one. It states in the third person what each round found, what was done about each finding and what the maintainers decided.

## Contents

- [1. Rounds](#1-rounds)
- [2. Anomaly list](#2-anomaly-list)
- [3. Decisions](#3-decisions)
  - [D1. Which risk does the JVM runtime table carry](#d1-which-risk-does-the-jvm-runtime-table-carry)
- [4. Limits](#4-limits)
- [5. Exit decision](#5-exit-decision)

## 1. Rounds

| Round | Date | Version reviewed | Scope | Verdict | Blockers | Majors | Minors | Nits |
|---|---|---|---|---|---|---|---|---|
| 1 | 2026-12-06 | `49c20d9cd6` | The whole change | Changes requested | 0 | 2 | 8 | 2 |
| 2 | 2026-12-06 | `1f38ba294d` | The document lint only | Changes requested | 1 | 0 | 0 | 0 |
| 3 | 2026-12-06 | `9287c18dfe` | The whole change | Clean | 0 | 0 | 10 | 2 |

## 2. Anomaly list

One row per finding, in the reviewer's order. The id is `R<round>-<number>`. A finding raised again in a later round gets a new id and names the earlier one. The source says which checklist raised the finding, or that the security engineer's review did. On Critical risk work the security engineer's findings reach the record only through the reviewer, and stand here as rows like any other.

| Id | Location | Description | Source | Classification | Disposition |
|---|---|---|---|---|---|
| R1-1 | The Risk row of `Design: #211 Let operators see how long a node has been up from CQL`, `docs/design/JVMRT-jvm-runtime-view/design-record.md:30` at `49c20d9cd6` | The row gives a response crash as the worst category and also names a wrong value and a node that does not start, both Critical by PRINCIPLE-069. DEC-JVMEM-0013 kept Normal risk for the memory pools view only. | correctness | Major | Fixed in `6068eb894b` |
| R1-2 | The Touches row of `Design: #211 Let operators see how long a node has been up from CQL`, `docs/design/JVMRT-jvm-runtime-view/design-record.md:33` at `49c20d9cd6` | Section 10 names a new entry point under PRINCIPLE-041 and bounds a key of a client under PRINCIPLE-043, and a grant can name the table. The row leaves out new input or privilege. | security | Major | Fixed in `899be389e8` |
| R1-3 | REQ-JVMRT-011 of `Requirements`, `docs/design/JVMRT-jvm-runtime-view/design-record.md:140` at `49c20d9cd6` | The requirement says that every earlier table answers a read. The two CIDR tables need the CIDR authorizer, and the named unit tests skip them. Two behaviours stand in one requirement (PRINCIPLE-063). | correctness | Minor | Fixed in `0414e1e86c` |
| R1-4 | `Expected cost`, `docs/design/JVMRT-jvm-runtime-view/design-record.md:270` at `49c20d9cd6`, the Denial of service row of `10. Threat model and security`, line 336, and `Columns`, `docs/design/JVMRT-jvm-runtime-view/page-jvm-runtime.md:55` at `49c20d9cd6` | A paged read builds the rows again for each page, so that the row is built at most once holds for one page and not for one statement. The page does not say so. | correctness, docs | Minor | Fixed in `361bbeac72` |
| R1-5 | `8. Observability`, `docs/design/JVMRT-jvm-runtime-view/design-record.md:305` at `49c20d9cd6` | The assessment under PRINCIPLE-036 counts one ERROR entry for each failing request. A statement sent as text is logged twice, in `QueryMessage.execute` and in `ErrorMessage.fromException`. | observability | Minor | Fixed in `3c26d063ff` |
| R1-6 | Item 1 of `10. Threat model and security`, `docs/design/JVMRT-jvm-runtime-view/design-record.md:339` at `49c20d9cd6` | The cited lines of `Guardrail.enabled` do not show that the guardrail is off by default. The two threshold fields of `Config.java`, both -1, show it. | correctness | Minor | Fixed in `b74bb015c4` |
| R1-7 | The introduction of `system_views.jvm_runtime`, `docs/design/JVMRT-jvm-runtime-view/page-jvm-runtime.md:28` at `49c20d9cd6` | The skeleton has no BCP 14 paragraph, which the page of the memory pools table carries (PRINCIPLE-059). | docs | Minor | Fixed in `1d156d624c` |
| R1-8 | `When a read fails`, `docs/design/JVMRT-jvm-runtime-view/page-jvm-runtime.md:87` at `49c20d9cd6` | The failures stand as prose, not as a table of the failure, the client's answer and the log, as the page of the memory pools table has. The statement on the log is simpler than on that page. | docs | Minor | Fixed in `4cabaf77ae` |
| R1-9 | `Nodes without the table` and the grant left behind of `Moving back`, `docs/design/JVMRT-jvm-runtime-view/page-jvm-runtime.md:115` at `49c20d9cd6` | What a node without the table does is stated with no word on the commits it was read in and the release it is tested on, which the record has and the page of the memory pools table keeps. | docs | Minor | Fixed in `8abd8ee4d6` |
| R1-10 | `Example`, `docs/design/JVMRT-jvm-runtime-view/page-jvm-runtime.md:66` at `49c20d9cd6` | No planned test runs the two `SELECT` examples of the page on a node, and the page does not say that the sample shows a shape (PRINCIPLE-077). | docs | Minor | Fixed in `94fdf8a1e7` |
| R1-11 | `Moving back`, `docs/design/JVMRT-jvm-runtime-view/page-jvm-runtime.md:113` at `49c20d9cd6` | The step has no check that it worked, such as the listing run again with no row for the role. | docs | Nit | Fixed in `2179300562` |
| R1-12 | `4. Prior art reviewed`, `docs/design/JVMRT-jvm-runtime-view/design-record.md:198` at `49c20d9cd6`, to problem 1 of `Where problems could occur`, line 459, with sections 7 and 9 | Line numbers in Apache Cassandra now and in the release 5.0.9 stand with no full citation, so they cannot be opened from the record. One that was sampled holds. | correctness | Nit | Fixed in `3d8efffe3d` |
| R2-1 | REQ-JVMRT-021 of `Requirements`, `docs/design/JVMRT-jvm-runtime-view/design-record.md:160` at `1f38ba294d`, and line 162 | The document lint fails on the head: REQ-JVMRT-021 is defined at both lines, and each id is defined once. The review read no prose after this. | correctness | Blocker | Fixed in `e012ca2239` |
| R3-1 | The Risk row of `Design: #211 Let operators see how long a node has been up from CQL`, `docs/design/JVMRT-jvm-runtime-view/design-record.md:30` at `9287c18dfe` | The row opens with a response crash as the worst Bug Category, while the row and DEC-JVMRT-0004 name a wrong value and a node that does not start (PRINCIPLE-069). | correctness | Minor | Fixed in `b694f01304` |
| R3-2 | The revision history of `Design: #211 Let operators see how long a node has been up from CQL`, `docs/design/JVMRT-jvm-runtime-view/design-record.md:40` at `9287c18dfe` | The row of version 1 names DEC-JVMRT-0001 to DEC-JVMRT-0003 and not DEC-JVMRT-0004, so the generated graph of the documents does not link the record to that decision record. | correctness, docs | Minor | Fixed in `f146a44493` |
| R3-3 | Item 2 of `Expected cost`, `docs/design/JVMRT-jvm-runtime-view/design-record.md:285` at `9287c18dfe` | The item says that `AbstractQueryPager.fetchPage` runs the read of a page at line 75. The call that runs it, `readQuery.execute`, is one line further down. | correctness | Minor | Fixed in `7467191348` |
| R3-4 | The Elevation of privilege row of `10. Threat model and security`, `docs/design/JVMRT-jvm-runtime-view/design-record.md:358` at `9287c18dfe` | The row says that the change adds no resource, while the Touches row and section 9 treat the table as a data resource that a grant names. | correctness | Minor | Fixed in `7e6e483b00` |
| R3-5 | Item 3 of `10. Threat model and security`, `docs/design/JVMRT-jvm-runtime-view/design-record.md:362` at `9287c18dfe`, and `Who may read the table`, `docs/design/JVMRT-jvm-runtime-view/page-jvm-runtime.md:88` at `9287c18dfe` | Both leave out a node whose authorizer requires no authorization, which is the default. There every client reads the table, since `ClientState.ensurePermission` returns before any check. | security | Minor | Fixed in `cb404d094f` |
| R3-6 | Item 6 of `9. Compatibility`, `docs/design/JVMRT-jvm-runtime-view/design-record.md:339` at `9287c18dfe`, and `Moving back`, `docs/design/JVMRT-jvm-runtime-view/page-jvm-runtime.md:123` at `9287c18dfe` | Moving back says nothing of a prepared statement on the table. A node without the table logs one WARN for each at its start and removes it, in `QueryProcessor.preloadPreparedStatements`. Neither document says so, nor the planned NEWS entry. | compatibility | Minor | Fixed in `2273fb820d` |
| R3-7 | `Example`, `docs/design/JVMRT-jvm-runtime-view/page-jvm-runtime.md:72` at `9287c18dfe` | The example promises that `uptime_millis` is smaller after a restart, which fails where the earlier read came early in the life of the old JVM. A changed `started_at` is the check. | docs | Minor | Fixed in `d9f412ac9a` |
| R3-8 | `Nodes without the table`, `docs/design/JVMRT-jvm-runtime-view/page-jvm-runtime.md:119` at `9287c18dfe` | The page says that both refusals are tested on Apache Cassandra 5.0.9, and no planned test sends a `GRANT` to a node of that release. | correctness | Minor | Fixed in `c5f37fde55` |
| R3-9 | `One statement and its reads`, `docs/design/JVMRT-jvm-runtime-view/page-jvm-runtime.md:84` at `9287c18dfe` | That a read with a page size of 1 is two reads does not hold for a statement with `LIMIT 1`: `SelectStatement.execute` runs such a statement with no pager. | correctness | Minor | Fixed in `5b90edc618` |
| R3-10 | The rows of REQ-JVMRT-001 and REQ-JVMRT-011 of `Coverage`, `docs/design/JVMRT-jvm-runtime-view/ac-coverage.md:40` at `9287c18dfe`, and line 50 | The rows leave out two tests that section 14 of the record names: `JvmRuntimeRowsTest.testBuildingTheTableMakesNoCallToTheBean` and `JvmGarbageCollectorsTableTest.testSystemViewsListsEveryEarlierTableAndTheView`. | correctness | Minor | Fixed in `cb2663d72b` |
| R3-11 | `Consequences`, `docs/design/JVMRT-jvm-runtime-view/decisions/DEC-JVMRT-0004-the-jvm-runtime-table-stays-at-normal-risk.md:71` at `9287c18dfe` | The decision record calls its departure from the class table the second of this kind. The garbage collectors table of #172 has the same faults at Normal risk with no recorded departure. | correctness | Nit | Fixed in `551e3f73b6` |
| R3-12 | `Coverage`, `docs/design/JVMRT-jvm-runtime-view/ac-coverage.md:34` at `9287c18dfe` | The words "by those of REQ-JVMRT-014" name one requirement, so the finding asks for "that of". | docs | Nit | Accepted: "those" stands for the tests of the requirement. The row of REQ-JVMRT-014 names two tests, and the sentence writes "that of" only where a requirement has one test. |

1. **Fixed in `<hash>`**: the commit that fixes the finding, a commit of the pull request's branch. Several commits are joined with "and". A finding on the pull request's title or body is "Fixed in the pull request title" or "body".
2. **Accepted: `<reason>`**: the work product stays as it is, for the reason given. The reviewer judges the reason in the next round.
3. **Waived by `<the maintainers>`: `<reason>`**: the maintainers decided the finding needs no change, as "the maintainers" or "a maintainer, `<GitHub username>`". A waiver counts only as a maintainer's line in the set form on the pull request, such as `Waived: R1-3`: see [branching-and-review.md](../process/branching-and-review.md#the-review-record), item 4. Until then the disposition is Open.
4. **Open: `<what settles it>`**: no disposition yet, while the maintainers decide. A clean review leaves none open from an earlier round.

## 3. Decisions

### D1. Which risk does the JVM runtime table carry

- **Raised by:** R1-1.
- **Options:** A. Keep Normal risk. The Risk row names both faults, each with its test, as a departure from the class table for this table only. B. Raise to Critical risk, as the class table reads for a wrong value and for a node that does not start.
- **Chosen:** A. Keep Normal risk. The Risk row names both faults, each with its test, as a departure from the class table for this table only.
- **Reason:** The table stores nothing and sends nothing between nodes, so neither fault can damage data, and both faults are named with the tests that catch them. The class then matches the one decided for the memory pools table, which has the same two faults.
- **Decided by:** the maintainers, 2026-12-06, `DEC-JVMRT-0004` in `docs/design/JVMRT-jvm-runtime-view/decisions/`.

## 4. Limits

Round 2 stopped at the failed document lint. No checklist read a file of the change in that round, and the round did not check the dispositions of round 1 or decision D1.

## 5. Exit decision

Accept: round 3 on `9287c18dfe` found no blocker and no major, and every finding has a disposition. The maintainers decide by merging.

Confirmation: the commits after `9287c18dfe` fix R3-1, R3-2, R3-3, R3-4, R3-5, R3-6, R3-7, R3-8, R3-9, R3-10 and R3-11 and close this record.

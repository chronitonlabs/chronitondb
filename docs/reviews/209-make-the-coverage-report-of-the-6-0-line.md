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

# Review record: dependency update of #209 Make the coverage report of the 6.0 line work on JDK 21

| Field | Value |
|---|---|
| Title | Review record: dependency update of #209 Make the coverage report of the 6.0 line work on JDK 21 |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Closed |
| Work product | Dependency update: `agent/209-make-the-coverage-report-of-the-6-0-line/chronitondb-6.0` |
| Pull request | #210 |
| Version reviewed | `3b3a38739f` |
| Review type | Technical review (ISO/IEC 20246) |
| Reviewer | The project's review App |
| Author | Developer: chronitondb-agent |
| Decision maker | The maintainer who merges the pull request |
| References | Issue #209. The JaCoCo version pin `jacoco.version` in `build.xml` and the delta entry `docs/delta/jacoco-version-for-java-21.md`. |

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
| 1 | 2026-12-05 | `842ed6eaa0` | Every changed file: the version pin, the two new test classes, the delta entry, the review record and the description | Changes requested | 0 | 2 | 8 | 3 |
| 2 | 2026-12-05 | `321fc4ed5e` | Every changed file: the round 1 fixes, the two test classes and their helper, the delta entry, the review record and the description | Changes requested | 0 | 1 | 0 | 3 |
| 3 | 2026-12-05 | `3dff89a373` | Every changed file: the round 2 answers, the two test classes and their helper, the delta entry, the review record and the description | Changes requested | 0 | 0 | 0 | 0 |
| 4 | 2026-12-05 | `3b3a38739f` | The changes since `3dff89a373`: the review record's round 3 row and the two waived findings, and the description's list of waivers | Clean | 0 | 0 | 0 | 0 |

## 2. Anomaly list

One row per finding, in the reviewer's order. The id is `R<round>-<number>`. A finding raised again in a later round gets a new id and names the earlier one. The source says which checklist raised the finding, or that the security engineer's review did. On Critical risk work the security engineer's findings reach the record only through the reviewer, and stand here as rows like any other.

| Id | Location | Description | Source | Classification | Disposition |
|---|---|---|---|---|---|
| R1-1 | Pull request #210 description, sections Evidence checklist and What | The checklist says no test was added or changed and the diff holds only the version, entry and record. The What section omits the two new test classes. | correctness, docs | Major | Fixed in the pull request body |
| R1-2 | `CoverageAgentInstrumentsLineClassesTest.testProductionClassesCarryProbesOnlyUnderTheAgent`, `test/unit/org/chronitondb/coverage/CoverageAgentInstrumentsLineClassesTest.java:125` at `842ed6eaa0`, and `CoverageAgentOnInJvmNodesTest`, :52 | Every sealed run is without the agent, where both assertions hold at base and head alike. Agent proof is one CI run on the head, none at the base (PRINCIPLE-067). | tests | Major | Accepted: no test can start the coverage agent, as the maintainers' automation refuses a test that starts a JVM or loads classes by name. Under the agent on the head, TEST-6, TEST-8 and TEST-9 fail at 0.8.8 and pass at 0.8.16 |
| R1-3 | Target `dtest-jar`, `build.xml:2037` at `842ed6eaa0` | The exception says the target copies the agent by name. It unzips every jar of build/lib/jars, so 0.8.16 enters the dtest jar. Exception refused as written. | tests, correctness | Minor | Fixed in the pull request body |
| R1-4 | `coverage`, `tools/chronitondb/testplan.py:249` at `842ed6eaa0` | The report reader row names the CI run, which returns before reading any method of a 0.8.16 report. Add a fixture from that report or restate the row. | tests | Minor | Fixed in the pull request body |
| R1-5 | `coverageAgentOnThisJvm`, `test/distributed/org/chronitondb/coverage/CoverageAgentOnInJvmNodesTest.java:89` at `842ed6eaa0`, and the unit class :178 | The expected value comes from the same JVM probe, so a coverage run that lost its agent still passes. Needs verification of a fix that needs no stock change. | tests | Minor | Accepted: the build gives the test JVM no sign of a coverage run but its `-javaagent:` argument. A sign of its own needs a change to `build.xml` or the workflow, outside this library update |
| R1-6 | `CoverageAgentOnInJvmNodesTest` class comment, `test/distributed/org/chronitondb/coverage/CoverageAgentOnInJvmNodesTest.java:40` at `842ed6eaa0` | The comment and the concurrent use edge case say the nodes load classes at the same time. Cluster startup starts them one after the other. | correctness | Minor | Fixed in `8f21fa9318` |
| R1-7 | `testLineBuildsClassFilesOfItsJava`, `test/unit/org/chronitondb/coverage/CoverageAgentInstrumentsLineClassesTest.java:79` at `842ed6eaa0` | The plan says this proves every class file is Java 21. The test reads one class. State that build.xml java.supported carries the claim, or check more classes. | correctness | Minor | Fixed in `8f21fa9318` |
| R1-8 | Delta entry section `Why`, `docs/delta/jacoco-version-for-java-21.md:67` at `842ed6eaa0`, and commit `4c9eef1934` message | The entry names no source for the ASM faults. The commit says 0.8.16 is the first release reading Java 21, which is false. Correct it in the merge text. | correctness, docs | Minor | Fixed in `7e3b590b8e` |
| R1-9 | `CoverageAgentOnInJvmNodesTest`, `test/distributed/org/chronitondb/coverage/CoverageAgentOnInJvmNodesTest.java:18` at `842ed6eaa0` | The project's conventions page, item 8, puts distributed tests under the area's test package. This one sits in org.chronitondb.coverage. | maintainability | Minor | Fixed in `8f21fa9318` |
| R1-10 | Pull request #210 description, sections Evidence checklist and Which tests prove which claim | Uses checklist numbers no project page defines and names internal roles. Use plain words or the project page's own names. | docs | Minor | Fixed in the pull request body |
| R1-11 | `coverageAgentOnThisJvm` and `carriesAgentMembers`, both new test classes, `test/unit/org/chronitondb/coverage/CoverageAgentInstrumentsLineClassesTest.java:178` at `842ed6eaa0` | The same agent detection helpers and constants are written twice. | maintainability | Nit | Fixed in `8f21fa9318` |
| R1-12 | `majorVersion`, `test/unit/org/chronitondb/coverage/CoverageAgentInstrumentsLineClassesTest.java:158` at `842ed6eaa0` | Byte offsets 6 and 7 carry no name or comment. | maintainability | Nit | Fixed in `8f21fa9318` |
| R1-13 | Delta entry section `What`, `docs/delta/jacoco-version-for-java-21.md:63` at `842ed6eaa0` | The entry does not say Cql_Parser loads with no probes under the agent. | docs | Nit | Fixed in `a1d388582e` |
| R2-1 | `CoverageAgentInstrumentsLineClassesTest.testProductionClassesCarryProbesOnlyUnderTheAgent`, `test/unit/org/chronitondb/coverage/CoverageAgentInstrumentsLineClassesTest.java:145` at `321fc4ed5e`, `CoverageAgentOnInJvmNodesTest`, `test/distributed/org/chronitondb/coverage/test/CoverageAgentOnInJvmNodesTest.java:49` at `321fc4ed5e`, and pull request #210 description, Exceptions and Evidence | R1-2 reopened. No sealed run of this head has the agent, so TEST-8 and TEST-9 compare false with false. The agent runs the description cites are unreadable (PRINCIPLE-067). Seal them, or cite this head's CI run and call 0.8.8 unproven. | tests, correctness | Major | Fixed in the pull request body |
| R2-2 | `CoverageAgentInstrumentsLineClassesTest` class comment, `test/unit/org/chronitondb/coverage/CoverageAgentInstrumentsLineClassesTest.java:58` at `321fc4ed5e`, commit `8f21fa9318` message, and the description's edge case on older class files | The major version 49 package-info classes are Ant's stubs of 132 to 147 bytes, not javac output, and the agent never loads them. Say the report and TEST-7 read them. | correctness | Nit | Waived by the maintainers: the class comment changes no test or build behaviour, and the description and the merge text state that Ant writes these stubs, 2026-12-05 |
| R2-3 | `CoverageAgent.JAR`, `test/unit/org/chronitondb/coverage/CoverageAgent.java:36` at `321fc4ed5e` | Public, yet only CoverageAgent itself reads it. Make it private like MEMBER_PREFIX. | maintainability | Nit | Waived by the maintainers: the access of a test helper constant changes no test or build behaviour, 2026-12-05 |
| R2-4 | Pull request #210 description, section Why | "ASM 9.11.1 has no known vulnerability" says more than the delta entry, which says only that it is outside the two NVD entries' range. | docs | Nit | Fixed in the pull request body |

1. **Fixed in `<hash>`**: the commit that fixes the finding, a commit of the pull request's branch. Several commits are joined with "and". A finding on the pull request's title or body is "Fixed in the pull request title" or "body".
2. **Accepted: `<reason>`**: the work product stays as it is, for the reason given. The reviewer judges the reason in the next round.
3. **Waived by `<the maintainers>`: `<reason>`**: the maintainers decided the finding needs no change, as "the maintainers" or "a maintainer, `<GitHub username>`". A waiver counts only as a maintainer's line in the set form on the pull request, such as `Waived: R1-3`: see [branching-and-review.md](../process/branching-and-review.md#the-review-record), item 4. Until then the disposition is Open.
4. **Open: `<what settles it>`**: no disposition yet, while the maintainers decide. A clean review leaves none open from an earlier round.

## 3. Decisions

No decisions.

## 4. Limits

None.

## 5. Exit decision

Accept: round 4 on `3b3a38739f` found no blocker and no major, and every finding has a disposition. The maintainers decide by merging.

Confirmation: the commits after `3b3a38739f` close this record.

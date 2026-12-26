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

# Review record: code change of #220 Let operators monitor how long compactions take through metrics

| Field | Value |
|---|---|
| Title | Review record: code change of #220 Let operators monitor how long compactions take through metrics |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Closed |
| Work product | Code change: `agent/220-let-operators-monitor-how-long/chronitondb-sandbox` |
| Pull request | #236 |
| Version reviewed | `8021b211f4` |
| Review type | Technical review (ISO/IEC 20246) |
| Reviewer | The project's review App |
| Author | Developer: chronitondb-agent |
| Decision maker | The maintainer who merges the pull request |
| References | Issue #220. The design record `docs/design/CMPTM-compaction-timing/design-record.md` and its coverage file `docs/design/CMPTM-compaction-timing/ac-coverage.md`. |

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
| 1 | 2026-12-25 | `295685fe17` | The whole change | Changes requested | 0 | 5 | 13 | 9 |
| 2 | 2026-12-25 | `9ca0378557` | The whole change | Changes requested | 0 | 2 | 4 | 1 |
| 3 | 2026-12-26 | `8021b211f4` | The whole change | Clean | 0 | 0 | 2 | 2 |

## 2. Anomaly list

One row per finding, in the reviewer's order. The id is `R<round>-<number>`. A finding raised again in a later round gets a new id and names the earlier one. The source says which checklist raised the finding, or that the security engineer's review did. On Critical risk work the security engineer's findings reach the record only through the reviewer, and stand here as rows like any other.

| Id | Location | Description | Source | Classification | Disposition |
|---|---|---|---|---|---|
| R1-1 | `Moving back`, `NEWS-chronitondb.txt:71` at `295685fe17` | No entry revokes the grants on `org.chronitondb.metrics` before the last node with the metrics moves back. After that a node refuses the revoke. | compatibility, docs | Major | Fixed in `6ea25347cd` and `d90281b5aa` |
| R1-2 | `CompactionTimingNodesTest.testEachNodeTimesItsOwnCompactions`, `test/distributed/org/chronitondb/metrics/test/CompactionTimingNodesTest.java:128` at `295685fe17` | No test through running nodes reads a rise of `CompactionTotalTime` that a compaction caused, as the test plan claims for REQ-CMPTM-008 and REQ-CMPTM-010. | tests | Major | Fixed in `746ff53b66` |
| R1-3 | `CompactionTimingPageTest.testPageGivesEachNameWithItsKindUnitAndCount`, `test/unit/org/chronitondb/metrics/CompactionTimingPageTest.java:106` at `295685fe17` | What one count of each metric is, REQ-CMPTM-022, is checked only as not blank, so swapped cells pass. | tests | Major | Fixed in `aa26366047` |
| R1-4 | `CompactionTimingOperationsTest.testRunThatDoesNotCompleteIsNotTimed`, `test/unit/org/chronitondb/metrics/CompactionTimingOperationsTest.java:388` at `295685fe17` | The offline case never releases the reader it writes, and the repeat logs show a leak for its table. | concurrency | Major | Fixed in `143e29c753` |
| R1-5 | `CompactionTimingBench`, `test/unit/org/chronitondb/metrics/microbench/CompactionTimingBench.java:51` at `295685fe17`, and the Performance part of the pull request body | No sealed evidence holds a run of either benchmark. The ratios give no direction, JDK or collector. | performance, tests | Major | Fixed in the pull request body |
| R1-6 | `CompactionTimingMetrics.timerName` and `counterName`, `src/java/org/chronitondb/metrics/CompactionTimingMetrics.java:112` at `295685fe17` | Two public methods that nothing calls, at 0% coverage. | maintainability, performance, tests | Minor | Fixed in `e1ee38927c` |
| R1-7 | `CompactionTimingMetrics.GROUP` to `HIGHEST_TIMER_VALUE_NANOS`, `src/java/org/chronitondb/metrics/CompactionTimingMetrics.java:44` at `295685fe17`, and `CompactionTimingMetrics.tableMetricName`, `src/java/org/chronitondb/metrics/CompactionTimingMetrics.java:122` at `295685fe17` | Public, with no Javadoc, and used only inside the class. | maintainability | Minor | Fixed in `e1ee38927c` |
| R1-8 | `CassandraMetricsRegistry.createReservoir(TimeUnit, int)`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:159` at `295685fe17` | The moved stock comment on fewer buckets stands where the count is a parameter, and the call site that picks the count lost it (PRINCIPLE-009). | maintainability | Minor | Fixed in `edcbbda5fd` |
| R1-9 | `CompactionTimingMetrics.record`, `src/java/org/chronitondb/metrics/CompactionTimingMetrics.java:90` at `295685fe17` | The class does not say that any compaction thread calls it at once with no lock. Only the pull request body says so. | concurrency | Minor | Fixed in `b59cf55012` |
| R1-10 | `CompactionTimingNodesTest.compactTogetherOnTheNode`, `test/distributed/org/chronitondb/metrics/test/CompactionTimingNodesTest.java:400` at `295685fe17` | The timed join is not checked, so a stuck task outlives the test, and the failures list is read outside its lock. | concurrency | Minor | Fixed in `202fb01898` |
| R1-11 | `CompactionTimingMetricsTest`, `test/unit/org/chronitondb/metrics/CompactionTimingMetricsTest.java:87` at `295685fe17` | About 20 public static helpers of this test class serve four other test classes. | maintainability | Minor | Accepted: a helper class of its own is a new file outside the Planned file list of the merged design record. The helpers stay where they are until a change of that record plans such a file. |
| R1-12 | `CompactionTimingPageTest.testPageGivesEachAttributeAndOperationOfATimer`, `test/unit/org/chronitondb/metrics/CompactionTimingPageTest.java:131` at `295685fe17` | Only the names are compared, so what each attribute shows, REQ-CMPTM-051, is not held. | tests | Minor | Fixed in `58f699d5f7` |
| R1-13 | `CompactionTimingPageTest.testDeltaEntryNamesTheHooks`, `test/unit/org/chronitondb/metrics/CompactionTimingPageTest.java:239` at `295685fe17`, and `testNewsNamesTheMetrics`, `test/unit/org/chronitondb/metrics/CompactionTimingPageTest.java:230` at `295685fe17` | `IndexCompactionTiming` is not checked in the delta entry, and `CompactionTiming` and `timer` pass as parts of longer words (REQ-CMPTM-028, REQ-CMPTM-029). | tests | Minor | Fixed in `e146a84f0e` |
| R1-14 | `CompactionTimingPageTest.testPageGivesTheRangeOfTheHistogram`, `test/unit/org/chronitondb/metrics/CompactionTimingPageTest.java:172` at `295685fe17` | The day count that REQ-CMPTM-026 asks for is in no matched sentence. | tests | Minor | Fixed in `6eadf809b9` |
| R1-15 | `Upgrading`, `NEWS-chronitondb.txt:64` at `295685fe17` | The upgrade step describes the grant in words and gives no CQL statement, where the entries beside it give theirs. | compatibility | Minor | Fixed in `3bdf6fbfc5` |
| R1-16 | Section Verification of the pull request body | It names the gate on `33252a2d6f`, base `fe671581c1` and 29 methods. The sealed gate ran on `295685fe17`, base `318fada33f`, 19 methods. | tests | Minor | Fixed in the pull request body |
| R1-17 | `Touches` row, `docs/design/CMPTM-compaction-timing/design-record.md:33` at `295685fe17` | The change alters one answer of the stock JMX authorisation, as DEC-CMPTM-0004 decided, and the row does not name stock behaviour. | reviewer | Minor | Accepted: the merged design record is outside this change. Its section 3, DEC-CMPTM-0004, the delta entry and NEWS name the changed answer. A change of the record can correct the row. |
| R1-18 | `Nodes without the metrics`, `docs/reference/compaction-timing.md:162` at `295685fe17`, and `Upgrading`, `NEWS-chronitondb.txt:64` at `295685fe17` | The upgrade step names only a grant on the whole domain, wider than a keyspace pattern needs (PRINCIPLE-041). | Security review | Minor | Waived by the maintainers: the upgrade step keeps the grant on the whole domain as the design record has it. |
| R1-19 | `Reading a timer`, `docs/reference/compaction-timing.md:108` at `295685fe17` | The words "read their values" can be read as the operation `values`, which needs `EXECUTE` (PRINCIPLE-077). | Security review | Nit | Waived by the maintainers: the page keeps the sentence on grants as the design record words it. |
| R1-20 | `TableMetrics.compactionTiming`, `src/java/org/apache/cassandra/metrics/TableMetrics.java:129` at `295685fe17` | The new field has no comment where its neighbours have one. | maintainability | Nit | Fixed in `7d8bd04d37` |
| R1-21 | `Header`, `docs/delta/compaction-timing.md:54` at `295685fe17` | The first use of Apache Cassandra carries no registered mark, as the reference page does. | docs | Nit | Fixed in `b99d8a9d31` |
| R1-22 | `Nodes without the metrics`, `docs/reference/compaction-timing.md:162` at `295685fe17` | One paragraph of about 330 words holds the failure, the rollback and the upgrade rules. | docs | Nit | Fixed in `b4cbf02f05` |
| R1-23 | Section What of the pull request body | No line names the review record that the commits carry. | docs | Nit | Fixed in the pull request body |
| R1-24 | `CompactionTimingJmxGrantsTest.RoleManager`, `test/unit/org/chronitondb/metrics/CompactionTimingJmxGrantsTest.java:64` at `295685fe17` | It repeats three lines of `CQLTester.requireAuthentication`, with its reason stated. | maintainability | Nit | Accepted: that role manager is an anonymous class of a stock test file this change may not edit (PRINCIPLE-013), and `requireAuthentication` skips `StorageService.doAuthSetup`, which the JMX login needs. |
| R1-25 | `CompactionTimingNodesTest`, `test/distributed/org/chronitondb/metrics/test/CompactionTimingNodesTest.java:415` at `295685fe17`, `CompactionTimingUpgradeTest`, `test/distributed/org/chronitondb/metrics/upgrade/CompactionTimingUpgradeTest.java:55` at `295685fe17`, and `CompactionTimingReleaseTest`, `test/unit/org/chronitondb/metrics/CompactionTimingReleaseTest.java:109` at `295685fe17` | A registry prefix, a table name and a metric name are spelled out where constants of the class hold them. | maintainability | Nit | Fixed in `71c0434d3e` |
| R1-26 | `CompactionTimingPageTest.testDeltaEntryHoldsEachHookLine`, `test/unit/org/chronitondb/metrics/CompactionTimingPageTest.java:260` at `295685fe17` | The count 5 has no name, and the copy loop is hard to read. | maintainability | Nit | Fixed in `e65148539f` |
| R1-27 | `CompactionTimingOperationsTest.testEachKindOfCompactionIsTimed`, `test/unit/org/chronitondb/metrics/CompactionTimingOperationsTest.java:154` at `295685fe17` | One method holds three phases, so a failure does not name its phase. | maintainability | Nit | Fixed in `13bdf742f5` |
| R2-1 | Header table, field `Last-Update`, `docs/delta/compaction-timing.md:60` at `9ca0378557`, and its index row `Compaction time metrics`, `docs/delta/README.md:72` at `9ca0378557` | `Last-Update` and the index row read 2026-12-23, but `7d8bd04d37` changed the entry on 2026-12-25 (PRINCIPLE-011). | docs | Major | Fixed in `08d599d8af` |
| R2-2 | Section `4. Limits`, `docs/reviews/220-let-operators-monitor-how-long.md:94` at `9ca0378557` | It says the benchmark runs at the final head go with the evidence of the tester. They ran at `2c77d637dc`, are in the pull request body, and no sealed evidence holds them. | reviewer | Major | Fixed in `da03e7570a` |
| R2-3 | `Moving back`, `NEWS-chronitondb.txt:101` at `9ca0378557`, and `Nodes without the metrics`, `docs/reference/compaction-timing.md:164` at `9ca0378557` | They say a grant left behind covers nothing. `AuthorizationProxy.checkExact` applies it again once a node has the MBeans (PRINCIPLE-003). | security | Minor | Fixed in `ca8f0f63a3` |
| R2-4 | `Moving back`, `NEWS-chronitondb.txt:95` at `9ca0378557` | It does not say that the revoke of a row for the MBean of a dropped table, or for the pattern of a keyspace with no table, is refused on every node, so its grant stays. | correctness, compatibility | Minor | Fixed in `6037958a06` |
| R2-5 | `Upgrading`, `NEWS-chronitondb.txt:67` at `9ca0378557`, and `Moving back`, `NEWS-chronitondb.txt:99` at `9ca0378557` | No test runs the grant with `ON MBEANS`, the listed row, or the revoke with `ON MBEAN` and a pattern. | tests | Minor | Fixed in `5d9509fb4f` |
| R2-6 | Class comment of `CompactionTimingMetrics`, `src/java/org/chronitondb/metrics/CompactionTimingMetrics.java:43` at `9ca0378557` | It says no value is lost. `DecayingEstimatedHistogramReservoir.rescaleIfNeeded` can drop a value recorded during a rescale from the recent percentiles. The count and the counters lose none. | concurrency | Minor | Fixed in `8e28088de8` |
| R2-7 | Section Which tests prove which claim of the pull request body, first paragraph | It tells the history of the rounds, where it should state the final claims and the head they hold at. | docs | Nit | Fixed in the pull request body |
| R3-1 | `Moving back`, `NEWS-chronitondb.txt:101` at `8021b211f4`, and `Nodes without the metrics`, `docs/reference/compaction-timing.md:164` at `8021b211f4` | They say the grant on the MBean of a dropped table stays, but not that it then covers a table created again under that name, nor to revoke it before the drop (PRINCIPLE-003). | security | Minor | Fixed in `208446cbdd` |
| R3-2 | Exception 2 of Which tests prove which claim of the pull request body, against `14. Testing`, `docs/design/CMPTM-compaction-timing/design-record.md:534` at `8021b211f4` | Its reason, a stock test for each case, does not hold for the revoke refused where no MBean matches, which the news file states: section 14 names none. | tests | Minor | Fixed in `33df0437e0` |
| R3-3 | `Nodes without the metrics`, `docs/reference/compaction-timing.md:164` at `8021b211f4` | The page says a grant left behind applies again, where the merged page skeleton says it covers nothing, and nothing says the page departs from it on purpose. | docs | Nit | Fixed in the pull request body |
| R3-4 | `CompactionTimingJmxGrantsTest.testPatternQueryNeedsAGrantOnTheNewDomain`, `test/unit/org/chronitondb/metrics/CompactionTimingJmxGrantsTest.java:133` at `8021b211f4` | The grant spells out `org.chronitondb.metrics:*`, which the constant `DOMAIN_PATTERN` holds. | maintainability | Nit | Fixed in `4d599866a3` |

## 3. Decisions

No decisions.

## 4. Limits

Round 1 ran neither benchmark of the change: no sealed evidence of that head held a run of either (R1-5). The tester ran both at `2c77d637dc`, and the pull request body gives their results. The later commits change no code that either benchmark runs. No gate step runs a benchmark, so no sealed evidence holds these runs.

## 5. Exit decision

Accept: round 3 on `8021b211f4` found no blocker and no major, and every finding has a disposition. The maintainers decide by merging.

Confirmation: the commits after `8021b211f4` fix R3-1, R3-2 and R3-4 and close this record.

Requested change: name the drop of an index, a materialized view or a keyspace beside the drop of a table, and a pattern with a wildcard in its domain that matches only these MBeans, in the grant steps of the release notes and the reference page, 2026-12-26. Fixed in `771b5a6996`.

Requested change: add tests of the grant steps for a dropped index, a dropped materialized view, a dropped keyspace and a pattern with a wildcard in its domain, 2026-12-26. Fixed in `7f79243992`.

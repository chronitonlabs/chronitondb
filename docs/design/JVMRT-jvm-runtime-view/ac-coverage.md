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

# Acceptance coverage for #211

Location: next to its design record, in `docs/design/JVMRT-jvm-runtime-view/`, the directory of the fork feature with the key `JVMRT`. Process: [testing.md](../../process/testing.md).

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Coverage](#coverage)

## Coverage

This item is a fork feature that fits one item, with the key `JVMRT`. It adds no scenario, under waiver 1 of the design record's Waivers, so every requirement has one row that names its JUnit test or the reason it is deliberately not tested. A requirement proven at two levels names both tests. Section 14 of the design record says what each test reads and what a breach looks like there. "Problem n" is item n of the record's Where problems could occur.

The acceptance criteria of the issue. Criterion 1, when the node last started, is covered by REQ-JVMRT-001 to REQ-JVMRT-004 and REQ-JVMRT-006. Criterion 2, how long it has been up, is covered by REQ-JVMRT-001 to REQ-JVMRT-003, REQ-JVMRT-005 and REQ-JVMRT-006. Criterion 1 is also proven on real node processes, with a restart of one node, by the Python distributed test `test/distributed/org/chronitondb/virtual/python/jvm_runtime_test.py`, which is no class and so stands in no row. That test reads `uptime_millis` on those processes and checks no value of it, since a correct node can show a larger value after a restart than before.

The problems of the record. Problem 1 is covered by the tests of REQ-JVMRT-001, problem 2 by those of REQ-JVMRT-004, REQ-JVMRT-005, REQ-JVMRT-006 and REQ-JVMRT-008, problem 3 by that of REQ-JVMRT-012, problem 4 by those of REQ-JVMRT-011 and REQ-JVMRT-021, problem 5 by those of REQ-JVMRT-009 and REQ-JVMRT-010, problem 6 by those of REQ-JVMRT-014, problem 7 by those of REQ-JVMRT-015, REQ-JVMRT-016 and REQ-JVMRT-022, problem 8 by that of REQ-JVMRT-013 and problem 9 by that of REQ-JVMRT-007. Problem 7 has one test more, which belongs to no requirement because no code of the change takes part in what it reads: `org.chronitondb.virtual.upgrade.JvmRuntimeUpgradeTest.testGrantLeftOnTheTableAfterMovingBack`. Problem 8 has one test more, which belongs to no requirement because it reads the example of the reference page and no column or step that a requirement names: `org.chronitondb.virtual.JvmRuntimePageTest.testExampleStatementsRunAndTheSampleShowsTheColumnsInTheirOrder`.

One requirement is deliberately not tested, REQ-JVMRT-017, for the reason its row gives. The maintainers approve that with the record ([PRINCIPLE-063](../../process/principles.md#principle-063)).

| Id | Source | Requirement | Covering scenario | Test | Status |
|---|---|---|---|---|---|
| REQ-JVMRT-001 | acceptance criteria 1 and 2, DEC-JVMRT-0001 and DEC-JVMRT-0003 | The node MUST hold the virtual table `system_views.jvm_runtime` from its startup. | none | `org.chronitondb.virtual.JvmRuntimeTableTest.testNodeHoldsTheTableAndAnswersARead`, `org.chronitondb.virtual.JvmRuntimeRowsTest.testBuildingTheTableMakesNoCallToTheBean`, `org.chronitondb.virtual.test.JvmRuntimeNodesTest.testEachNodeAnswersThroughTheDriver` | Covered |
| REQ-JVMRT-002 | DEC-JVMRT-0002 | The table MUST have the partition key `key` of type `text`, the regular columns `started_at` of type `timestamp` and `uptime_millis` of type `bigint`, and no other column. | none | `org.chronitondb.virtual.JvmRuntimeTableTest.testTableHasTheKeyAndTheTwoColumns`, `org.chronitondb.virtual.test.JvmRuntimeNodesTest.testEachNodeAnswersThroughTheDriver` | Covered |
| REQ-JVMRT-003 | DEC-JVMRT-0002 | When a read of all rows or a read of the key `local` asks the table for its rows, the table MUST give that read exactly one row, whose `key` is the text `local`. | none | `org.chronitondb.virtual.JvmRuntimeTableTest.testReadGivesOneRowWithTheKeyLocal`, `org.chronitondb.virtual.JvmRuntimeTableTest.testStatementReturnsTheRowOnlyWhereItMeetsTheConditions`, `org.chronitondb.virtual.test.JvmRuntimeNodesTest.testEachNodeAnswersThroughTheDriver` | Covered |
| REQ-JVMRT-004 | acceptance criterion 1 | When a read builds the row, the `started_at` column MUST hold the instant that lies as many milliseconds after 1970-01-01T00:00:00Z as `RuntimeMXBean.getStartTime` returns during that read. | none | `org.chronitondb.virtual.JvmRuntimeTableTest.testRowShowsTheStartTimeAndTheUptimeOfTheSameJvm`, `org.chronitondb.virtual.JvmRuntimeRowsTest.testRowHoldsTheGivenStartTimeAndUptime` | Covered |
| REQ-JVMRT-005 | acceptance criterion 2 | When a read builds the row, the `uptime_millis` column MUST hold the value that `RuntimeMXBean.getUptime` returns during that read. | none | `org.chronitondb.virtual.JvmRuntimeTableTest.testRowShowsTheStartTimeAndTheUptimeOfTheSameJvm`, `org.chronitondb.virtual.JvmRuntimeRowsTest.testRowHoldsTheGivenStartTimeAndUptime` | Covered |
| REQ-JVMRT-006 | acceptance criteria 1 and 2, which ask for the values of the node that is read, and DEC-JVMRT-0001 | The node MUST answer a read of the table from the `RuntimeMXBean` of its own JVM. | none | `org.chronitondb.virtual.test.JvmRuntimeNodesTest.testBeanGivenToOneNodeShowsOnThatNodeOnly` | Covered |
| REQ-JVMRT-007 | DEC-JVMRT-0003 | While no statement reads the table, the table MUST run no thread and no scheduled task. | none | `org.chronitondb.virtual.JvmRuntimeRowsTest.testNoThreadAndNoTaskWhileNoReadRuns` | Covered |
| REQ-JVMRT-008 | DEC-JVMRT-0001 and DEC-JVMRT-0003 | The table MUST keep no value that it read from the JVM from one read to the next. | none | `org.chronitondb.virtual.JvmRuntimeRowsTest.testSecondReadTakesTheValuesOfTheSecondRead` | Covered |
| REQ-JVMRT-009 | PRINCIPLE-045 | The node MUST apply to a statement on the table the permission check that Apache Cassandra applies to a table of `system_views`, with no check of the table's own. | none | `org.chronitondb.virtual.JvmRuntimePermissionsTest.testReadNeedsTheGrantsOfATableOfSystemViews`, `org.chronitondb.virtual.test.JvmRuntimeAuthTest.testGrantsAndRefusalsOnEachNode` | Covered |
| REQ-JVMRT-010 | DEC-JVMRT-0001 | When a statement writes to the table or truncates it, the node MUST refuse it, with the error that Apache Cassandra gives that statement on a read only virtual table. | none | `org.chronitondb.virtual.JvmRuntimeTableTest.testWritesAndTruncationAreRefused` | Covered |
| REQ-JVMRT-011 | PRINCIPLE-001 and PRINCIPLE-002 | The node MUST still hold every table that `system_views` held before the change. | none | `org.chronitondb.virtual.JvmMemoryPoolsTableTest.testSystemViewsListsEveryStockTableAndTheView`, `org.chronitondb.virtual.JvmGarbageCollectorsTableTest.testSystemViewsListsEveryEarlierTableAndTheView`, `org.chronitondb.virtual.test.JvmViewsDriverTest.testEveryOtherTableOfSystemViewsIsListedAndAnswers` | Covered |
| REQ-JVMRT-012 | problem 3 and PRINCIPLE-059, as section 5 says | If a call that the table makes to the JVM throws while a read builds the row, then the table MUST NOT catch what was thrown. | none | `org.chronitondb.virtual.JvmRuntimeRowsTest.testReadPassesOnWhatACallThrows` | Covered |
| REQ-JVMRT-013 | PRINCIPLE-077 | The reference page `docs/reference/virtual-tables/jvm-runtime.md` MUST name the table and each of its columns, each column with its type and its meaning. | none | `org.chronitondb.virtual.JvmRuntimePageTest.testPageNamesTheTableAndEachColumnWithItsTypeAndMeaning` | Covered |
| REQ-JVMRT-014 | DEC-JVMRT-0003 | The reference page MUST say that a node without the table refuses a read of it with `table jvm_runtime does not exist`. | none | `org.chronitondb.virtual.JvmRuntimePageTest.testPageSaysWhatANodeWithoutTheTableAnswers`, `org.chronitondb.virtual.upgrade.JvmRuntimeUpgradeTest.testTableOnEachNodeThroughUpgradeAndRollback` | Covered |
| REQ-JVMRT-015 | PRINCIPLE-003, in its rule that moving back needs documented steps, which the exception of section 2 leaves in force | The reference page MUST name the step for moving back to a release without the table. | none | `org.chronitondb.virtual.JvmRuntimePageTest.testPageNamesTheStepForMovingBack`, `org.chronitondb.virtual.test.JvmRuntimeAuthTest.testTheStepForMovingBackRemovesEveryGrantOnTheTable` | Covered |
| REQ-JVMRT-016 | PRINCIPLE-003, in the same rule | The file `NEWS-chronitondb.txt` MUST name the step for moving back to a release without the table. | none | `org.chronitondb.virtual.JvmRuntimePageTest.testNewsNamesTheStepForMovingBack` | Covered |
| REQ-JVMRT-017 | DEC-JVMRT-0003 | The change MUST NOT add a setting, a system property, a command or a JMX MBean. | none | none | Excluded: no test can show that nothing of this kind was added. The Planned file list names no configuration class, no command and no MBean, the developer edits only the files of that list, and the code review reads that the table class reads no setting and no system property |
| REQ-JVMRT-018 | DEC-JVMRT-0002 | If a read names a key other than `local`, then the node MUST return no row for that key. | none | `org.chronitondb.virtual.JvmRuntimeTableTest.testReadOfAnotherKeyGivesNoRow` | Covered |
| REQ-JVMRT-019 | PRINCIPLE-043 | If a read names a key other than `local`, then the table MUST make no call to the JVM for that key. | none | `org.chronitondb.virtual.JvmRuntimeRowsTest.testReadOfAnotherKeyMakesNoCallToTheBean` | Covered |
| REQ-JVMRT-020 | PRINCIPLE-011 | The delta entry `docs/delta/jvm-runtime-view.md` MUST name the file `SystemViewsKeyspace.java`, the class `JvmRuntimeTable` and the table `system_virtual_schema.tables`. | none | `org.chronitondb.virtual.JvmRuntimePageTest.testDeltaEntryNamesTheHookAndTheListing` | Covered |
| REQ-JVMRT-021 | PRINCIPLE-001 and PRINCIPLE-002 | When a role that may read it reads a table that `system_views` held before the change, on a node that went through the startup of the server, the node MUST answer the read with no error. | none | `org.chronitondb.virtual.test.JvmViewsDriverTest.testEveryOtherTableOfSystemViewsIsListedAndAnswers`, `org.chronitondb.virtual.test.JvmViewsOnTheRealJvmTest.testTheTablesThatNeedTheCidrAuthorizerAnswerBesideBothViews` | Covered |
| REQ-JVMRT-022 | problem 7 and PRINCIPLE-003, in its rule that moving back needs documented steps | The reference page MUST say that an operator sends both statements of the step for moving back as a superuser, to a node that has the table. | none | `org.chronitondb.virtual.JvmRuntimePageTest.testPageSaysAsWhomAndToWhichNodeTheStepIsSent` | Covered |
| REQ-JVMRT-023 | PRINCIPLE-043 | When a read asks the table for its rows, the table MUST make at most two calls to the JVM for that read. | none | `org.chronitondb.virtual.JvmRuntimeRowsTest.testOneReadMakesAtMostTwoCallsToTheBean` | Covered |

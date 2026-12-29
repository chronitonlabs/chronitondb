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

# Acceptance coverage for #237

Location: next to its design record, in `docs/design/PAUSE-gc-pauses-view/`, the directory of the fork feature with the key `PAUSE`. Process: [testing.md](../../process/testing.md).

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Coverage](#coverage)

## Coverage

This item is a fork feature that fits one item, with the key `PAUSE`. It adds no scenario, under waiver 1 of the design record's Waivers, so every requirement has one row that names its JUnit test or the reason it is deliberately not tested. A requirement proven at two levels names both tests. Section 14 of the design record says what each test reads and what a breach looks like there. "Problem n" is item n of the record's Where problems could occur.

The acceptance criteria of the issue. Criterion 1, the pauses of a node since it was last asked, is covered by REQ-PAUSE-001, REQ-PAUSE-003, REQ-PAUSE-007, REQ-PAUSE-008, REQ-PAUSE-010, REQ-PAUSE-012 and REQ-PAUSE-014. Criterion 2, their count, by REQ-PAUSE-004. Criterion 3, their total time, by REQ-PAUSE-005. Criterion 4, their longest time, by REQ-PAUSE-006. That the table counts what `nodetool gcstats` counts is REQ-PAUSE-009. The intervals of the table and of `nodetool gcstats` are also shown apart on real node processes by the Python distributed test `test/distributed/org/chronitondb/virtual/python/jvm_gc_pauses_test.py`, which is no class and so stands in no row.

The problems of the record. Problem 1 is covered by the tests of REQ-PAUSE-001, problem 2 by those of REQ-PAUSE-009, REQ-PAUSE-013 and REQ-PAUSE-029, which call the listener with the hook in place, problem 3 by those of REQ-PAUSE-004 to REQ-PAUSE-010 and REQ-PAUSE-014, problem 4 by those of REQ-PAUSE-012, problem 5 by those of REQ-PAUSE-021 and REQ-PAUSE-022, problem 6 by those of REQ-PAUSE-013, problem 7 by that of REQ-PAUSE-020, problem 8 by those of REQ-PAUSE-024 and REQ-PAUSE-025, and problem 9 by that of REQ-PAUSE-015. Problem 7 has one test more, which belongs to no requirement because it reads the example of the reference page and no column that a requirement names: `org.chronitondb.virtual.JvmGcPausesPageTest.testExampleStatementsRunAndTheSampleShowsTheColumnsInTheirOrder`.

Every requirement is tested ([PRINCIPLE-063](../../process/principles.md#principle-063)).

| Id | Source | Requirement | Covering scenario | Test | Status |
|---|---|---|---|---|---|
| REQ-PAUSE-001 | acceptance criterion 1, DEC-PAUSE-0001 and DEC-PAUSE-0002 | The node MUST hold the virtual table `system_views.jvm_gc_pauses` from its startup. | none | `org.chronitondb.virtual.JvmGcPausesTableTest.testNodeHoldsTheTableAndAnswersARead`, `org.chronitondb.virtual.JvmGcPausesRowsTest.testBuildingTheTableTakesNothing`, `org.chronitondb.virtual.test.JvmGcPausesNodesTest.testEachNodeAnswersThroughTheDriver` | Covered |
| REQ-PAUSE-002 | DEC-PAUSE-0002 | The table MUST have the partition key `key` of type `text`, the regular columns `interval_millis`, `pause_count`, `total_pause_millis` and `max_pause_millis`, each of type `bigint`, and no other column. | none | `org.chronitondb.virtual.JvmGcPausesTableTest.testTableHasTheKeyAndTheFourColumns`, `org.chronitondb.virtual.test.JvmGcPausesNodesTest.testEachNodeAnswersThroughTheDriver` | Covered |
| REQ-PAUSE-003 | DEC-PAUSE-0002 | When a statement with no condition on a regular column reads all rows of the table or the key `local`, the node MUST return exactly one row, whose `key` is the text `local`. | none | `org.chronitondb.virtual.JvmGcPausesTableTest.testReadGivesOneRowWithTheKeyLocal`, `org.chronitondb.virtual.test.JvmGcPausesNodesTest.testEachNodeAnswersThroughTheDriver` | Covered |
| REQ-PAUSE-004 | acceptance criterion 2 | When a read builds the row, the `pause_count` column MUST hold the number of durations added to the interval that the read ends. | none | `org.chronitondb.virtual.JvmGcPausesRowsTest.testRowShowsTheDurationsAdded` | Covered |
| REQ-PAUSE-005 | acceptance criterion 3 | When a read builds the row, the `total_pause_millis` column MUST hold the sum of the durations added to the interval that the read ends. | none | `org.chronitondb.virtual.JvmGcPausesRowsTest.testRowShowsTheDurationsAdded` | Covered |
| REQ-PAUSE-006 | acceptance criterion 4 | When a read builds the row, the `max_pause_millis` column MUST hold the largest duration added to the interval that the read ends, or 0 where no duration was added. | none | `org.chronitondb.virtual.JvmGcPausesRowsTest.testRowShowsTheDurationsAdded`, `org.chronitondb.virtual.JvmGcPausesRowsTest.testIntervalWithNoPauseShowsZero` | Covered |
| REQ-PAUSE-007 | acceptance criterion 1 | When a read builds the row, the `interval_millis` column MUST hold the milliseconds from the start of the interval that the read ends to the instant at which the read ends it. | none | `org.chronitondb.virtual.JvmGcPausesRowsTest.testIntervalMillisAndTheNextIntervalMeet` | Covered |
| REQ-PAUSE-008 | acceptance criterion 1 and DEC-PAUSE-0001 | When a read builds the row, the table MUST start the next interval at the instant at which it ends the interval the row shows. | none | `org.chronitondb.virtual.JvmGcPausesRowsTest.testIntervalMillisAndTheNextIntervalMeet` | Covered |
| REQ-PAUSE-009 | DEC-PAUSE-0001 | When the listener adds a duration to the state that `nodetool gcstats` reads, the listener MUST add the same duration to the interval. | none | `org.chronitondb.virtual.JvmGcPausesListenerTest.testTableCountsWhatGcstatsCounts` | Covered |
| REQ-PAUSE-010 | acceptance criteria 1 to 4 and DEC-PAUSE-0001 | The interval MUST hold each duration added to it in exactly one interval that a read ends or in the interval still open. | none | `org.chronitondb.virtual.JvmGcPausesRowsTest.testEachDurationLandsInExactlyOneInterval` | Covered |
| REQ-PAUSE-011 | DEC-PAUSE-0002 | If a read names a key other than `local`, then the node MUST return no row for that key. | none | `org.chronitondb.virtual.JvmGcPausesTableTest.testReadOfAnotherKeyGivesNoRowAndEndsNothing` | Covered |
| REQ-PAUSE-012 | acceptance criterion 1 and problem 4 | If a read does not select the row by its key, its range or its clustering filter, then the table MUST NOT end the interval. | none | `org.chronitondb.virtual.JvmGcPausesTableTest.testPagedReadEndsTheIntervalOnce`, `org.chronitondb.virtual.JvmGcPausesTableTest.testReadOfAnotherKeyGivesNoRowAndEndsNothing`, `org.chronitondb.virtual.test.JvmGcPausesNodesTest.testPagedReadOnANodeEndsTheIntervalOnce` | Covered |
| REQ-PAUSE-013 | DEC-PAUSE-0001 | The table MUST NOT read or end the state that `nodetool gcstats` reads. | none | `org.chronitondb.virtual.JvmGcPausesListenerTest.testReadOfTheTableLeavesGcstatsAsItIs`, `org.chronitondb.virtual.JvmGcPausesListenerTest.testGcstatsLeavesTheTableAsItIs` | Covered |
| REQ-PAUSE-014 | acceptance criterion 1, which asks for the pauses of the node that is read | The node MUST answer a read of the table from the interval of its own listener. | none | `org.chronitondb.virtual.test.JvmGcPausesNodesTest.testDurationsGivenToOneNodeShowOnThatNodeOnly` | Covered |
| REQ-PAUSE-015 | PRINCIPLE-051, as section 7 says | While no statement reads the table, the table and the interval MUST run no thread and no scheduled task. | none | `org.chronitondb.virtual.JvmGcPausesRowsTest.testNoThreadAndNoTaskWhileNoReadRuns` | Covered |
| REQ-PAUSE-016 | PRINCIPLE-045 | The node MUST apply to a statement on the table the permission check that Apache Cassandra applies to a table of `system_views`, with no check of the table's own. | none | `org.chronitondb.virtual.JvmGcPausesPermissionsTest.testReadNeedsTheGrantsOfATableOfSystemViews`, `org.chronitondb.virtual.test.JvmGcPausesAuthTest.testGrantsAndRefusalsOnEachNode` | Covered |
| REQ-PAUSE-017 | DEC-PAUSE-0002, which names a read only table | When a statement writes to the table or truncates it, the node MUST refuse it, with the error that Apache Cassandra gives that statement on a read only virtual table. | none | `org.chronitondb.virtual.JvmGcPausesTableTest.testWritesAndTruncationAreRefused` | Covered |
| REQ-PAUSE-018 | PRINCIPLE-001 and PRINCIPLE-002 | The node MUST still hold every table that `system_views` held before the change. | none | `org.chronitondb.virtual.JvmMemoryPoolsTableTest.testSystemViewsListsEveryStockTableAndTheView`, `org.chronitondb.virtual.JvmGarbageCollectorsTableTest.testSystemViewsListsEveryEarlierTableAndTheView`, `org.chronitondb.virtual.test.JvmViewsDriverTest.testEveryOtherTableOfSystemViewsIsListedAndAnswers` | Covered |
| REQ-PAUSE-019 | PRINCIPLE-001 and PRINCIPLE-002 | When a role that may read it reads a table that `system_views` held before the change, on a node that went through the startup of the server, the node MUST answer the read with no error. | none | `org.chronitondb.virtual.test.JvmViewsDriverTest.testEveryOtherTableOfSystemViewsIsListedAndAnswers`, `org.chronitondb.virtual.test.JvmViewsOnTheRealJvmTest.testTheTablesThatNeedTheCidrAuthorizerAnswerBesideBothViews` | Covered |
| REQ-PAUSE-020 | PRINCIPLE-077 | The reference page `docs/reference/virtual-tables/jvm-gc-pauses.md` MUST name the table and each of its columns, each column with its type and its meaning. | none | `org.chronitondb.virtual.JvmGcPausesPageTest.testPageNamesTheTableAndEachColumnWithItsTypeAndMeaning` | Covered |
| REQ-PAUSE-021 | problem 5 | The reference page MUST say that every reader of the table shares its one interval. | none | `org.chronitondb.virtual.JvmGcPausesPageTest.testPageSaysEveryReaderSharesTheInterval` | Covered |
| REQ-PAUSE-022 | problem 5 | The reference page MUST say that a read whose filter on a column leaves the row out still ends the interval. | none | `org.chronitondb.virtual.JvmGcPausesPageTest.testPageSaysAFilteredReadEndsTheInterval`, `org.chronitondb.virtual.JvmGcPausesTableTest.testFilterThatLeavesTheRowOutStillEndsTheInterval` | Covered |
| REQ-PAUSE-023 | DEC-PAUSE-0001 and problem 6 | The reference page MUST say that the table counts the collections that `nodetool gcstats` counts, with the same durations. | none | `org.chronitondb.virtual.JvmGcPausesPageTest.testPageSaysTheTableCountsWhatGcstatsCounts` | Covered |
| REQ-PAUSE-024 | section 2, which holds the table back from no node | The reference page MUST say that a node without the table refuses a read of it with `table jvm_gc_pauses does not exist`. | none | `org.chronitondb.virtual.JvmGcPausesPageTest.testPageSaysWhatANodeWithoutTheTableAnswers`, `org.chronitondb.virtual.upgrade.JvmGcPausesUpgradeTest.testTableOnEachNodeThroughUpgradeAndRollback` | Covered |
| REQ-PAUSE-025 | PRINCIPLE-003, in its rule that moving back needs documented steps, which the exception of section 2 leaves in force | The reference page MUST name the step for moving back to a release without the table. | none | `org.chronitondb.virtual.JvmGcPausesPageTest.testPageNamesTheStepForMovingBack`, `org.chronitondb.virtual.test.JvmGcPausesAuthTest.testTheStepForMovingBackRemovesEveryGrantOnTheTable` | Covered |
| REQ-PAUSE-026 | PRINCIPLE-003, in the same rule | The file `NEWS-chronitondb.txt` MUST name the step for moving back to a release without the table. | none | `org.chronitondb.virtual.JvmGcPausesPageTest.testNewsNamesTheStepForMovingBack` | Covered |
| REQ-PAUSE-027 | section 2, which gives the table no switch, and PRINCIPLE-002 | The classes `GcPauseInterval` and `JvmGcPausesTable` MUST NOT read a setting or a system property, or register a JMX MBean. | none | `org.chronitondb.virtual.JvmGcPausesRowsTest.testClassesReadNoSettingAndRegisterNoMBean` | Covered |
| REQ-PAUSE-028 | PRINCIPLE-011 | The delta entry `docs/delta/gc-pauses-view.md` MUST name the files `GCInspector.java` and `SystemViewsKeyspace.java`, the classes `GcPauseInterval` and `JvmGcPausesTable` and the table `system_virtual_schema.tables`. | none | `org.chronitondb.virtual.JvmGcPausesPageTest.testDeltaEntryNamesTheHooksAndTheListing` | Covered |
| REQ-PAUSE-029 | PRINCIPLE-002, for the hook and the refactor of `GCInspector.java` | When the listener handles a notification of a collection, the listener MUST add to the state that `nodetool gcstats` reads, and log, as the listener of Apache Cassandra does for the same notification. | none | `org.chronitondb.virtual.JvmGcPausesListenerTest.testGcstatsCountsEachNotificationAsBefore`, `org.chronitondb.virtual.JvmGcPausesListenerTest.testListenerLogsEachCollectionAsBefore` | Covered |

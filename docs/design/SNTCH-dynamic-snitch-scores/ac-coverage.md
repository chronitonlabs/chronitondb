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

# Acceptance coverage for #221

Location: next to its design record, in `docs/design/SNTCH-dynamic-snitch-scores/`, the directory of the fork feature with the key `SNTCH`. Process: [testing.md](../../process/testing.md).

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Coverage](#coverage)

## Coverage

This item is a fork feature that fits one item, with the key `SNTCH`. It adds no scenario, under waiver 1 of the design record's Waivers, so every requirement has one row that names its JUnit test. A requirement proven at two levels names both tests. Section 14 of the design record says what each test reads and what a breach looks like there. "Problem n" is item n of the record's Where problems could occur.

The acceptance criterion of the issue, that an operator sees with nodetool, for one node, the score its dynamic snitch gives each peer, is covered by REQ-SNTCH-001 to REQ-SNTCH-008, on the real MBeans of a node through the real nodetool. It is also proven on real node processes that have read from each other by the Python distributed test `test/distributed/org/chronitondb/nodetool/python/dynamic_snitch_scores_test.py`, which is no class and so stands in no row. That test is the one that shows scores that come from reads between nodes, a node started with the dynamic snitch off in its file as a real process, and a restart.

The problems of the record. Problem 1 is covered by the tests of REQ-SNTCH-001 and REQ-SNTCH-015, problem 2 by those of REQ-SNTCH-002 to REQ-SNTCH-008, problem 3 by those of REQ-SNTCH-010 and REQ-SNTCH-012, problem 4 by those of REQ-SNTCH-003 and REQ-SNTCH-014, problem 5 by those of REQ-SNTCH-013, problem 6 by the upgrade test of REQ-SNTCH-001, and problem 7 by those of REQ-SNTCH-016 and REQ-SNTCH-017.

No requirement is excluded.

| Id | Source | Requirement | Covering scenario | Test | Status |
|---|---|---|---|---|---|
| REQ-SNTCH-001 | the acceptance criterion and DEC-SNTCH-0001 | The tool nodetool MUST have the command `dynamicsnitchscores`. | none | `org.chronitondb.nodetool.DynamicSnitchScoresTest.testHelpListsTheCommand`, `org.chronitondb.nodetool.test.DynamicSnitchScoresNodesTest.testEachNodeHasTheCommand`, `org.chronitondb.nodetool.upgrade.DynamicSnitchScoresUpgradeTest.testCommandOnEachNodeThroughUpgradeAndRollback` | Covered |
| REQ-SNTCH-002 | the acceptance criterion and DEC-SNTCH-0002 | When the command runs on a node whose dynamic snitch is enabled and the map holds at least one entry, the command MUST print exactly one row for each entry of the map. | none | `org.chronitondb.nodetool.DynamicSnitchScoresTest.testOneRowForEachEntryOfTheMap` | Covered |
| REQ-SNTCH-003 | DEC-SNTCH-0002 and PRINCIPLE-060 | While the option `-pp` is not given, each row MUST show the address of its entry in the form `InetAddressAndPort.getHostAddress(false)` gives it, without the port. | none | `org.chronitondb.nodetool.DynamicSnitchScoresTest.testAddressWithoutAndWithThePort`, `org.chronitondb.nodetool.DynamicSnitchScoresOutputTest.testKeyWithAHostNameAndKeyWithNoMark` | Covered |
| REQ-SNTCH-004 | DEC-SNTCH-0001, which gives the command the options of every nodetool command, and PRINCIPLE-060 | Where the option `-pp` is given, each row MUST show the address of its entry in the form `InetAddressAndPort.getHostAddress(true)` gives it, with the port. | none | `org.chronitondb.nodetool.DynamicSnitchScoresTest.testAddressWithoutAndWithThePort` | Covered |
| REQ-SNTCH-005 | DEC-SNTCH-0002 | The command MUST show in each row the score of its entry as `%.8f` formats it. | none | `org.chronitondb.nodetool.DynamicSnitchScoresTest.testOneRowForEachEntryOfTheMap`, `org.chronitondb.nodetool.DynamicSnitchScoresOutputTest.testScoresOutsideZeroToOne` | Covered |
| REQ-SNTCH-006 | DEC-SNTCH-0002 | The rows MUST be in the order of their scores as `Double.compare` orders them, the lowest first. | none | `org.chronitondb.nodetool.DynamicSnitchScoresTest.testOneRowForEachEntryOfTheMap`, `org.chronitondb.nodetool.DynamicSnitchScoresOutputTest.testScoresOutsideZeroToOne` | Covered |
| REQ-SNTCH-007 | problem 2, since without it two runs on the same map could print the rows in two orders | The command MUST print rows with the same score in the order of their addresses as `InetAddressAndPort.compareTo` orders them. | none | `org.chronitondb.nodetool.DynamicSnitchScoresTest.testRowsWithTheSameScoreAreOrderedByAddress` | Covered |
| REQ-SNTCH-008 | DEC-SNTCH-0002 | When the command prints rows, it MUST print before them one header row with the column names `Endpoint` and `Score`. | none | `org.chronitondb.nodetool.DynamicSnitchScoresTest.testOneRowForEachEntryOfTheMap` | Covered |
| REQ-SNTCH-009 | DEC-SNTCH-0002 | When the command runs on a node whose dynamic snitch is enabled and the map is empty, the command MUST print the empty line and nothing else. | none | `org.chronitondb.nodetool.DynamicSnitchScoresTest.testSnitchWithNoScorePrintsTheEmptyLine` | Covered |
| REQ-SNTCH-010 | DEC-SNTCH-0003 | When the command runs on a node whose dynamic snitch is not enabled, the command MUST print the off line and nothing else. | none | `org.chronitondb.nodetool.DynamicSnitchScoresTest.testSnitchOffPrintsTheOffLine`, `org.chronitondb.nodetool.DynamicSnitchScoresOutputTest.testSnitchOffReadsNoScore`, `org.chronitondb.nodetool.test.DynamicSnitchScoresNodesTest.testNodeWithTheSnitchOffInItsFilePrintsTheOffLine` | Covered |
| REQ-SNTCH-011 | DEC-SNTCH-0003 | When the command has printed rows, the empty line or the off line, nodetool MUST end with exit status 0. | none | `org.chronitondb.nodetool.DynamicSnitchScoresTest.testOneRowForEachEntryOfTheMap`, `org.chronitondb.nodetool.DynamicSnitchScoresTest.testSnitchWithNoScorePrintsTheEmptyLine`, `org.chronitondb.nodetool.DynamicSnitchScoresTest.testSnitchOffPrintsTheOffLine`, `org.chronitondb.nodetool.test.DynamicSnitchScoresNodesTest.testEachNodeHasTheCommand` | Covered |
| REQ-SNTCH-012 | DEC-SNTCH-0003 and PRINCIPLE-010, since the command makes the comparison of `DescribeCluster.execute` itself | The command MUST take the dynamic snitch of a node as enabled exactly when `nodetool describecluster` prints `DynamicEndPointSnitch: enabled` for that node. | none | `org.chronitondb.nodetool.DynamicSnitchScoresTest.testAgreesWithDescribeCluster`, `org.chronitondb.nodetool.test.DynamicSnitchScoresNodesTest.testNodeWithTheSnitchOffInItsFilePrintsTheOffLine`, `org.chronitondb.nodetool.test.DynamicSnitchScoresNodesTest.testNodeWithTheSnitchOnDoesNotPrintTheOffLine` | Covered |
| REQ-SNTCH-013 | DEC-SNTCH-0001, which makes the command read only, and problem 5 | The command MUST call nothing on the node but the read of the attribute `SnitchName` and the read of the attribute `ScoresWithPort`. | none | `org.chronitondb.nodetool.DynamicSnitchScoresTest.testNodeIsUnchangedByARun`, `org.chronitondb.nodetool.DynamicSnitchScoresOutputTest.testCommandReadsTwoAttributesAndCallsNothingElse` | Covered |
| REQ-SNTCH-014 | PRINCIPLE-030, which lets a listing be complete or an error and never a part | If the command cannot turn a key of the map into an address, then the command MUST throw before it prints a row. | none | `org.chronitondb.nodetool.DynamicSnitchScoresOutputTest.testKeyThatIsNoAddressThrowsBeforeARowIsPrinted` | Covered |
| REQ-SNTCH-015 | problem 1, PRINCIPLE-001 and PRINCIPLE-002 | The output of `nodetool help` MUST still list every command that it lists in the base of the line. | none | `org.chronitondb.nodetool.DynamicSnitchScoresTest.testHelpStillListsEveryEarlierCommand` | Covered |
| REQ-SNTCH-016 | PRINCIPLE-077 | The reference page `docs/reference/nodetool/dynamicsnitchscores.md` MUST name the command and each column of its output, each column with its meaning. | none | `org.chronitondb.nodetool.DynamicSnitchScoresPageTest.testPageNamesTheCommandAndEachColumnWithItsMeaning` | Covered |
| REQ-SNTCH-017 | PRINCIPLE-077 | The reference page MUST give the off line and the empty line, each by its exact text. | none | `org.chronitondb.nodetool.DynamicSnitchScoresPageTest.testPageGivesBothOneLineAnswers` | Covered |
| REQ-SNTCH-018 | PRINCIPLE-077 and PRINCIPLE-002 | The file `NEWS-chronitondb.txt` MUST name the command under new features. | none | `org.chronitondb.nodetool.DynamicSnitchScoresPageTest.testNewsNamesTheCommand` | Covered |
| REQ-SNTCH-019 | PRINCIPLE-011 | The delta entry `docs/delta/dynamic-snitch-scores-command.md` MUST state the edit that the change makes to `NodeTool.java`: the import and the one line added to the list of commands. | none | `org.chronitondb.nodetool.DynamicSnitchScoresPageTest.testDeltaEntryStatesTheEdit` | Covered |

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

# DEC-SNTCH-0005. The design record lists three more test files

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-17 |
| Deciders | The maintainers |
| References | Issue #221, the [design record](../design-record.md), pull request #224, [DEC-SNTCH-0001](DEC-SNTCH-0001-nodetool-gains-the-command-dynamicsnitchscores.md), [roles.md](../../../process/roles.md#tester), [testing.md](../../../process/testing.md#test-depth), [PRINCIPLE-067](../../../process/principles.md#principle-067) |
| Areas | tools, observability |
| Supersedes | None |

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Context and problem statement](#context-and-problem-statement)
- [Considered options](#considered-options)
- [Decision outcome](#decision-outcome)
  - [Consequences](#consequences)
- [More information](#more-information)

## Context and problem statement

[DEC-SNTCH-0001](DEC-SNTCH-0001-nodetool-gains-the-command-dynamicsnitchscores.md) adds the read only command `nodetool dynamicsnitchscores`. Version 1 of its [design record](../design-record.md) plans seven test files, and pull request #224 holds the code of the command with those tests.

The tests of a change are held to the test depth rules of [testing.md](../../../process/testing.md#test-depth) before its review. Read against those rules, the tests of version 1 leave three gaps:

1. **Rows from reads between running nodes.** No test class of version 1 shows a row whose score comes from reads between running nodes. The in-JVM distributed test of version 1 sees only the line for a snitch that holds no score, because nodetool as those tests run it is given a new dynamic snitch and not the one of the node. The Python distributed test shows such rows on real node processes, and it is no class of the test lists.
2. **The size of the map.** The tests of version 1 give the command four entries at most. A map of one entry is shown only inside the test of the permissions, and no test gives the command many entries of which many have the same score.
3. **Permissions granted in CQL.** The test of the four JMX permissions in version 1 runs on a login and an authoriser that stand in for those of Apache Cassandra®. No test grants the permissions with CQL statements on a node with password login and the authoriser that reads the grants of a role.

A test that closes one of these gaps needs a new test class. A test class is added only where the Planned file list of the merged design record holds its file ([roles.md](../../../process/roles.md#tester), item 5). So the question was whether the record lists three more test files, or the tests stay as version 1 plans them.

## Considered options

1. The design record lists three more test files, in a new version of the record.
2. The design record keeps the tests of version 1, and each of the three gaps is stated for the review as an exception to the test depth rules.

Option 1 names one test class for each gap. The class of the first gap runs on three running nodes, and it also shows the command while the dynamic snitch of a running node is turned off and on over JMX, after a restart of a node, with a peer of the node down, and in runs at the same time.

## Decision outcome

Chosen option: "The design record lists three more test files", because the three gaps are gaps of depth. Every requirement has a test in version 1. What version 1 lacks is the depth that the test depth rules of [testing.md](../../../process/testing.md#test-depth) ask for by default: a test through running nodes, the edge cases of one entry and of many, and a test of grants made on a node with password login and the authoriser that reads the grants of a role. Each is the kind of test that proves its claim ([PRINCIPLE-067](../../../process/principles.md#principle-067)), and each gap then has a test in place of an exception to those rules.

1. The design record MUST list these three files in its Planned file list, each as `test`: `test/distributed/org/chronitondb/nodetool/test/DynamicSnitchScoresRowsNodesTest.java`, `test/unit/org/chronitondb/nodetool/DynamicSnitchScoresManyEntriesTest.java` and `test/unit/org/chronitondb/nodetool/DynamicSnitchScoresRoleGrantsTest.java`.
2. The design record MUST name the class of each of the three files among its tests for this change, and say in its Testing section what each class reads and what a breach looks like there.
3. The change of the record MUST NOT add, remove or alter a requirement, and MUST NOT add a file that is no test to the Planned file list. The command, its output and the tests of version 1 stay as that version plans them.
4. The new version of the record cites this decision record in its revision history.

### Consequences

- Good: rows that come from reads between running nodes, a map of one entry and of 1,000 entries, and permissions granted in CQL each have a test that runs with the other test classes of the change.
- Good: the review reads tests in place of three exceptions.
- Bad: the code of the change waits until the new version of the record is merged, which is one more pull request and one more review.
- Bad: three more test classes run in every test run of the change, one of them on three nodes.

## More information

- The [design record](../design-record.md): its Planned file list, the list Tests for this change, and tests 8, 9 and 10 of its Testing section.
- [roles.md](../../../process/roles.md#tester): which tests are added to a change before its review, and where.
- [additive.md](../../../process/additive.md#change-control-after-a-merge): how an approved document changes after its merge.

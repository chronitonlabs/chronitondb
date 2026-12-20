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

# DEC-SNTCH-0006. The design record lists a Python test of the four JMX permissions

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-18 |
| Deciders | The maintainers |
| References | Issue #221, the [design record](../design-record.md), pull request #224, [DEC-SNTCH-0001](DEC-SNTCH-0001-nodetool-gains-the-command-dynamicsnitchscores.md), [DEC-SNTCH-0005](DEC-SNTCH-0005-the-design-record-lists-three-more-test-files.md), [roles.md](../../../process/roles.md#tester), [testing.md](../../../process/testing.md#test-depth), [quality-requirements.md](../../../process/quality-requirements.md#the-checklist), [PRINCIPLE-041](../../../process/principles.md#principle-041), [PRINCIPLE-067](../../../process/principles.md#principle-067) |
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

[DEC-SNTCH-0001](DEC-SNTCH-0001-nodetool-gains-the-command-dynamicsnitchscores.md) adds the read only command `nodetool dynamicsnitchscores`. On a node whose JMX access is authorised by roles, a role that is no superuser needs four permissions to run it, which section 10 of the [design record](../design-record.md) names. The permissions decide who may run the command, so they are a security control of the change.

Version 2 of the record plans two test classes for the four permissions, its tests 7 and 10. Both run on one unit test node. Test 10, which [DEC-SNTCH-0005](DEC-SNTCH-0005-the-design-record-lists-three-more-test-files.md) added, makes its roles and grants in CQL on a node with password login and the authoriser that reads the grants of a role. Pull request #224 holds the code of the command with those tests.

The tests of a change are held to the test depth rules of [testing.md](../../../process/testing.md#test-depth) before its review. Rule 1 asks that a change an operator can observe is proven through running nodes. Row 5 of rule 3 asks, for a change that touches permissions, for a cluster with `PasswordAuthenticator` and `CassandraAuthorizer` on, and for every grant and refusal that the change states. Read against them, the tests of version 2 leave one gap: no test shows the four permissions on running nodes.

The in-JVM distributed tests cannot close the gap. The JMX server of a node of those tests asks for no login and authorises no call: `IsolatedJmx.startJmx`, `test/distributed/org/apache/cassandra/distributed/impl/IsolatedJmx.java:72`, ChronitonDB chronitondb-sandbox at `a548e76f4a5c`, builds the server at line 128 with the three settings it puts at lines 92, 95 and 111, the two socket factories and the daemon mark, and none of them is a login or an authoriser. The file is one that the line does not change against its base, Apache Cassandra® cassandra-5.0 at `76550e931481`, and it was not read in Apache Cassandra now, because the test that closes the gap runs on the code of this line. Row 7 of rule 3 names the Python distributed tests for what the in-JVM distributed tests cannot reach, and the Python distributed tests of Apache Cassandra can start real node processes whose JMX server asks for a login and authorises by roles, as the record says in test 11 of its section 14.

A test that closes the gap needs a new test file. A test file is added only where the Planned file list of the merged design record holds it ([roles.md](../../../process/roles.md#tester), item 5). So the question was whether the record lists one more test file, or the tests stay as version 2 plans them.

The requirements of version 2 leave a second point open. REQ-SNTCH-022 of the record binds the text of the reference page, which names the four permissions. No requirement of version 2 states what the tests of the permissions prove: that a role needs exactly the four to run the command. The four permissions decide who may use the one new entry point of the change, and each mitigation of the threat model of an entry point is a requirement ([PRINCIPLE-041](../../../process/principles.md#principle-041)). [quality-requirements.md](../../../process/quality-requirements.md#the-checklist) asks that each line of its checklist has requirements that meet it, or a stated reason why it does not apply, and its line on security is the one that this point falls under. So the second question was whether the new version of the record also gains that requirement, or the requirements stay as version 2 has them.

## Considered options

Options 1 and 2 answer the first question, on the test file. Options 3 and 4 answer the second question, on the requirement.

1. The design record lists one more test file, a Python distributed test of the four permissions on real node processes with login on JMX, in a new version of the record.
2. The design record keeps the tests of version 2, and the gap is stated for the review as an exception to the test depth rules.
3. The new version of the record gains one requirement, which states the JMX permissions that a role needs to run the command.
4. The requirements stay as version 2 has them, and the tests of the permissions name REQ-SNTCH-022, the requirement on the text of the reference page.

## Decision outcome

On the first question, chosen option: "The design record lists one more test file", which the maintainers decided on 2026-12-17, because the four permissions are a security control and the test depth rules of [testing.md](../../../process/testing.md#test-depth) ask that such a control is proven on a cluster with login on. A test on running nodes is the kind of test that proves that claim ([PRINCIPLE-067](../../../process/principles.md#principle-067)). With option 2 the permissions would stay unproven on running nodes. [DEC-SNTCH-0005](DEC-SNTCH-0005-the-design-record-lists-three-more-test-files.md) made the same choice for three earlier gaps of depth.

On the second question, chosen option: "The new version of the record gains one requirement", which the maintainers decided on 2026-12-18. The requirement states the behaviour of the four permissions, and the new test proves it on running nodes. The permissions are a security control, so the line on security of the quality checklist is met by a requirement that states them, and not only by the requirement on the text of the page. With option 4 the tests of the permissions would trace to a requirement on a page. The change adds that one requirement and nothing else to the requirements.

1. The design record MUST list the file `test/distributed/org/chronitondb/nodetool/python/dynamic_snitch_scores_jmx_grants_test.py` in its Planned file list, as `test`.
2. The design record MUST say in its Testing section what the test of that file reads and what a breach looks like there.
3. The change of the record MUST add one requirement, REQ-SNTCH-031: on a node whose JMX access is authorised by roles, the JMX permissions that a role that is no superuser needs to run the command are exactly the four of section 10 of the record. The test of item 1 MUST be among the tests that prove it.
4. Beyond that one requirement, the change of the record MUST NOT add, remove or alter a requirement, and MUST NOT add another file to the Planned file list. REQ-SNTCH-022 stays as version 2 has it. The command, its output, the four permissions and the tests of versions 1 and 2 stay as those versions plan them, but for one point: the text of test 7 MUST name its one role, the setting with which it keeps no permission in a cache and the step with which it takes every grant of that role away before each run, because REQ-SNTCH-031 rests on that test too.
5. The new version of the record MUST cite this decision record in its revision history.

### Consequences

- Good: the four permissions, each one granted and each one missing, have a test on a cluster of real node processes with login on JMX, in which the node that nodetool reaches logs the role in and reads its grants. It runs with the other Python distributed test of the change.
- Good: the review reads a test in place of an exception.
- Good: the behaviour of the four permissions is a requirement of the record with its tests, so the line on security of the quality checklist is met by a requirement that states it.
- Bad: the code of the change waits until the new version of the record is merged, which is one more pull request and one more review.
- Bad: one more Python distributed test, on three node processes, runs in every test run of the change.

## More information

- The [design record](../design-record.md): its Planned file list, test 11 of its Testing section and REQ-SNTCH-031 of its Requirements.
- [roles.md](../../../process/roles.md#tester): which tests are added to a change before its review, and where.
- [additive.md](../../../process/additive.md#change-control-after-a-merge): how an approved document changes after its merge.

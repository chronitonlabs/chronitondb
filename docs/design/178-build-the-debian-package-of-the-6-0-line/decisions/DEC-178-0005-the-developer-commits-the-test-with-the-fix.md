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

# DEC-178-0005. The developer commits the test with the fix

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-01 |
| Deciders | The maintainers |
| References | Issue #178, the [fix record](../fix-record.md), [DEC-178-0002](DEC-178-0002-the-test-compares-the-jdk-clause-with-the-decided-text.md), [PRINCIPLE-064](../../../process/principles.md#principle-064), [maintenance.md](../../../process/maintenance.md#corrective-fixing-a-fault) |
| Areas | build-and-test |
| Supersedes | None |

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Context and problem statement](#context-and-problem-statement)
- [Considered options](#considered-options)
- [Decision outcome](#decision-outcome)
  - [Consequences](#consequences)
- [More information](#more-information)

## Context and problem statement

[maintenance.md](../../../process/maintenance.md#corrective-fixing-a-fault) has the designer commit the reproducing test of a fix to the item's code branch, where it fails, before the developer starts on the fix. On issue #178 the work began as a change with no fix record, so the fix and a first form of its test were written together before a fix record was asked for.

The question was who commits the test, and when.

## Considered options

1. The designer commits the test to the code branch first, where it fails, and the developer then adds the fix.
2. The developer commits the test together with the fix, after the fix record is merged.

## Decision outcome

Chosen option: "The developer commits the test together with the fix", because the fix and its test already exist as one piece of work, and the fix record then plans both before either is committed.

1. The developer MUST bring the test to the form the fix record gives before the commit.
2. The description of the code pull request MUST give the result of the test without the fix and with it.

### Consequences

- Good: the work that exists is used, and nothing is committed before the fix record is merged.
- Bad: no commit of the code branch holds the test without the fix, so that the test fails without the fix is shown by the description of the code pull request and not by the history of the branch.
- Bad: the item departs from the order of maintenance.md, and the fix record names [PRINCIPLE-064](../../../process/principles.md#principle-064) in its Exceptions row for it.

## More information

- The [fix record](../fix-record.md), section 4 for the exception and section 6 for the test.

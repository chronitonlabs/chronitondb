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

# DEC-PAUSE-0007. The switch question waits for the project configuration file

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2027-01-01 |
| Deciders | The maintainers |
| References | Issue #237, the [design record](../design-record.md), [PRINCIPLE-018](../../../process/principles.md#principle-018), [PRINCIPLE-020](../../../process/principles.md#principle-020), [PRINCIPLE-026](../../../process/principles.md#principle-026) |
| Areas | observability |
| Supersedes | None |

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Context and problem statement](#context-and-problem-statement)
- [Considered options](#considered-options)
- [Decision outcome](#decision-outcome)
  - [Consequences](#consequences)
- [More information](#more-information)

## Context and problem statement

The table `system_views.jvm_gc_pauses` has no switch. Its hook does work without being asked: it adds each duration to the interval while nobody reads the table. The edge of [PRINCIPLE-018](../../../process/principles.md#principle-018) ships such a feature off on its line when it is finished after the line's first release. The line `chronitondb-sandbox` has no release yet, so the feature comes in its first release and that edge asks nothing of it. The version 1 record said that were the line's first release out before the code merges, the record would change to give the feature a switch first, and it named nobody who checks for such a release.

A switch needs a setting, and a setting needs the project's own configuration file, which no line has yet ([PRINCIPLE-026](../../../process/principles.md#principle-026)).

## Considered options

1. The review of the code checks for a release tag of the line before it passes, and a release found sends the record back for a switch.
2. No release of the line until the code merges.
3. The question is set aside until the project's own configuration file exists, with no check and no hold in the meantime.

## Decision outcome

Chosen option 3: whether the feature gets a switch is taken up once the project's own configuration file exists ([PRINCIPLE-026](../../../process/principles.md#principle-026)). Until then the review of the code makes no check for a release of the line, and no release of the line waits for this item.

### Consequences

- Good: no check and no hold is added to the review or the release of the line for one item.
- Bad: should a release of the line come before the code merges, the feature arrives in a later release of the line with no switch, where the edge of [PRINCIPLE-018](../../../process/principles.md#principle-018) asks that it ship off. The design record names that case as an exception.

## More information

- The [design record](../design-record.md), sections 2 and 3.

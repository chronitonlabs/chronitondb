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

# DEC-178-0004. The 5.0 copy of the delta entry waits for a documentation change

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-01 |
| Deciders | The maintainers |
| References | Issue #178, the [fix record](../fix-record.md), the delta entry [One Java version per line](../../../delta/java-version-per-line.md), [PRINCIPLE-011](../../../process/principles.md#principle-011) |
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

The delta entry [One Java version per line](../../../delta/java-version-per-line.md) stands on the `chronitondb-5.0` line and on the `chronitondb-6.0` line with the same text, and it describes both lines. The fix of issue #178 changes `debian/control` on the 6.0 line only, and it updates the entry there, as [PRINCIPLE-011](../../../process/principles.md#principle-011) asks. The copy on the 5.0 line then still says of both lines that the Debian package files depend on the line's Java version. For the build dependencies of the 6.0 line that is no longer the whole of it.

The question was whether this item also changes the copy on the 5.0 line.

## Considered options

1. This item changes the entry on the 6.0 line only. A documentation change of its own, which the maintainers open, brings the copy on the 5.0 line into line.
2. The item also takes the 5.0 line, with a second pull request that changes only the entry there.

## Decision outcome

Chosen option: "This item changes the entry on the 6.0 line only", because the fault and its fix are on the 6.0 line alone, and the item then stays one pull request on that line.

1. The fix of issue #178 MUST NOT change a file on the `chronitondb-5.0` line.

### Consequences

- Good: the item has one pull request, on the line that has the fault.
- Bad: the two copies of the entry differ until the documentation change is made. A reader of the 5.0 copy is told less than the 6.0 line does.

## More information

- The [fix record](../fix-record.md), section 4, Documentation.

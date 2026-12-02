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

# DEC-178-0015. The fix record names no place that sets the Java version

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-02 |
| Deciders | The maintainers |
| References | Issue #178, the [fix record](../fix-record.md), [DEC-178-0009](DEC-178-0009-the-test-reads-build-xml-only.md), [DEC-178-0010](DEC-178-0010-the-two-accepted-costs-hold-as-general-rules.md), [PRINCIPLE-054](../../../process/principles.md#principle-054) |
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

`build.xml` sets the property `java.supported` to `21`, `build.xml:48`, ChronitonDB chronitondb-6.0 at `07170ccfdb`, and ant keeps the first value a property gets. So a build has that value only where nothing gave the property a value before that line. [DEC-178-0010](DEC-178-0010-the-two-accepted-costs-hold-as-general-rules.md) decides, in its rule 2, that the fix of issue #178 holds the value in `build.xml` and in no other place, and, in its rule 3, that the fix record gives no list of such places as complete.

After that decision section 2 of the fix record still named places as examples: the property files that `build.xml` reads first, the command line of ant and the environment of its caller. Examples raise the question of each place they leave out, and of each place that looks like one and is none, such as a property file that the package build writes again.

The question was whether the fix record names any place that can give the property a value.

## Considered options

1. No place. The fix record gives the rule that the first value wins, and names no place that can give one.
2. Examples, with the places that are no such way named beside them.

## Decision outcome

Chosen option: "No place", because nothing that is not named can be wrong or missing, which is the least to keep right, as [PRINCIPLE-054](../../../process/principles.md#principle-054) asks. It follows rule 3 of [DEC-178-0010](DEC-178-0010-the-two-accepted-costs-hold-as-general-rules.md). The fix is the same under both options.

1. The fix record MUST say that ant keeps the first value a property gets, and that a build has the value of `build.xml` only where nothing gave the property a value before.
2. The fix record MUST NOT name a place that can give `java.supported` a value, other than `build.xml` itself.

### Consequences

- Good: the fix record has no example that a later change of the build makes wrong.
- Bad: a reader of the fix record sees no example of how a build could get another value.

## More information

- The [fix record](../fix-record.md), section 2, item 5 and section 4, item 4.
- [DEC-178-0010](DEC-178-0010-the-two-accepted-costs-hold-as-general-rules.md), whose rules 2 and 3 this record follows. [DEC-178-0009](DEC-178-0009-the-test-reads-build-xml-only.md) names one file as the case its question was about. This record changes neither.

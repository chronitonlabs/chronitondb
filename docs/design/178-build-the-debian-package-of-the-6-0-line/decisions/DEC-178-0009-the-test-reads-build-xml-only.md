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

# DEC-178-0009. The test of the build's Java version reads build.xml only

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-02 |
| Deciders | The maintainers |
| References | Issue #178, the [fix record](../fix-record.md), [DEC-178-0001](DEC-178-0001-debian-build-dependencies-follow-apache-cassandra.md), [DEC-178-0002](DEC-178-0002-the-test-compares-the-jdk-clause-with-the-decided-text.md), [PRINCIPLE-054](../../../process/principles.md#principle-054) |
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

After the fix of issue #178 the dependency check of the package build passes on a host that has only a Java 17 or Java 11 package, and ant's check of `java.supported` is what stops a build on such a host. The fix record holds that value by a requirement, REQ-4, and a test that reads the `property` element of `build.xml`, `build.xml:48`, ChronitonDB chronitondb-6.0 at `07170ccfdb`. Ant reads the tracked file `build.properties.default` before that line, `build.xml:31`, the same tree, and keeps the first value a property gets. The file sets no `java.supported` today. A later commit that set it there would widen the build's Java version, and the test would still pass.

The question was whether the test also holds `build.properties.default`.

## Considered options

1. The test reads `build.xml` only.
2. The test reads both files, and fails where `build.properties.default` sets `java.supported`.

## Decision outcome

Chosen option: "The test reads `build.xml` only", because it is the least to keep right, as [PRINCIPLE-054](../../../process/principles.md#principle-054) asks, and the test then pins no second file of Apache Cassandra.

1. The fix record MUST NOT add a requirement on `build.properties.default`.

### Consequences

- Good: a later import that changes `build.properties.default` needs no change of the test.
- Bad: no test fails where a later commit sets `java.supported` in `build.properties.default`. Such a commit is held by its own review only, and a package could then be compiled on another Java version than the line runs on.

## More information

- The [fix record](../fix-record.md), section 2, item 5 for the rule by which the property gets its value, section 5 for REQ-4, and item 5 of the test plan.

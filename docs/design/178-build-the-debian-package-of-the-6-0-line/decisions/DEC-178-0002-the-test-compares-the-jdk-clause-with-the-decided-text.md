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

# DEC-178-0002. The test compares the JDK clause with the decided text

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-01 |
| Deciders | The maintainers |
| References | Issue #178, the [fix record](../fix-record.md), [DEC-178-0001](DEC-178-0001-debian-build-dependencies-follow-apache-cassandra.md), [PRINCIPLE-054](../../../process/principles.md#principle-054) |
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

[DEC-178-0001](DEC-178-0001-debian-build-dependencies-follow-apache-cassandra.md) decides the text of the Java part of the `Build-Depends` field of `debian/control` on the `chronitondb-6.0` line. The fix record calls that part the JDK clause. The fault it repairs shows only inside the build image, where dpkg checks the clause against the installed packages. A JUnit class reads files of the tree and runs no dpkg.

The question was what the JUnit class of the fix holds the JDK clause to.

## Considered options

1. The test works out which JDK packages the build image holds from the text of the image file, `.build/docker/debian-build.docker`, and from the relations of Debian's JDK packages. It requires that one alternative of the clause is among them, that `openjdk-21-jdk-headless` is the first alternative and that `java21-sdk` is an alternative.
2. The test compares the JDK clause with the text that DEC-178-0001 decides.

## Decision outcome

Chosen option: "The test compares the JDK clause with the text that DEC-178-0001 decides", because it has no reading of the image file that a later change of that file could mislead, and because it holds the whole decision. For example a later change that narrows the clause to the Java 21 and Java 17 packages passes option 1, since a Java 17 package of the image still meets the clause, and fails option 2. Of the two it is the design with less to understand and to keep right, as [PRINCIPLE-054](../../../process/principles.md#principle-054) asks.

1. The test of the fix MUST compare the JDK clause of the `Build-Depends` field of `debian/control` with the text that DEC-178-0001 gives.
2. The test of the fix MUST NOT read the image file.

### Consequences

- Good: the test has no model of the image or of dpkg that can be wrong.
- Good: every change of the clause fails the test wherever the test runs. The fix record, section 6, says where that is.
- Bad: the test does not show why the fault happened, which is that the image holds no Java 21 package.
- Bad: the test does not notice a later change of the image file that leaves the clause unmet. That shows at the next package build.
- Bad: an import in which Apache Cassandra changes the clause fails the test until the test follows.

## More information

- The [fix record](../fix-record.md), section 5 for the requirement and section 6 for the test.

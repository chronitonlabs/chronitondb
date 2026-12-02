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

# DEC-178-0007. The JDK clause keeps Apache Cassandra's order

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-02 |
| Deciders | The maintainers |
| References | Issue #178, the [fix record](../fix-record.md), [DEC-178-0001](DEC-178-0001-debian-build-dependencies-follow-apache-cassandra.md), [PRINCIPLE-009](../../../process/principles.md#principle-009) |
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

[DEC-178-0001](DEC-178-0001-debian-build-dependencies-follow-apache-cassandra.md) puts the Java part of the `Build-Depends` field of `debian/control` back to the text Apache Cassandra 6.0 has. That text names the Java 17 and Java 11 packages of Debian before the name `java21-sdk`, which a Java 21 package of another vendor provides. In the project's build image the order makes no difference. Outside it, a tool that installs the build dependencies of the source package, such as `apt-get build-dep`, then does something else than before the fix on two kinds of host, and on both the build ends in ant's refusal of the Java version. The [fix record](../fix-record.md) describes the two in section 4, item 3 of what a person who builds outside the build image sees.

The question was whether the clause keeps Apache Cassandra's order with these two costs, or gets another order that takes one of them away.

## Considered options

1. Apache Cassandra's order: `openjdk-21-jdk-headless | openjdk-17-jdk-headless | openjdk-11-jdk-headless | java21-sdk | java17-sdk | java11-sdk`.
2. Both Java 21 names first: `openjdk-21-jdk-headless | java21-sdk | openjdk-17-jdk-headless | openjdk-11-jdk-headless | java17-sdk | java11-sdk`.

## Decision outcome

Chosen option: "Apache Cassandra's order", because line 6 of `debian/control` is then the same as Apache Cassandra's, which is the smallest change to that file, as [PRINCIPLE-009](../../../process/principles.md#principle-009) asks. The build in the project's build image is the same under both options.

1. The Java part of the `Build-Depends` field of `debian/control` on the `chronitondb-6.0` line MUST have its alternatives in the order option 1 gives, which is the text [DEC-178-0001](DEC-178-0001-debian-build-dependencies-follow-apache-cassandra.md) decides.

### Consequences

- Good: the line does not differ from Apache Cassandra's in the order of the alternatives, so a later import of the file has nothing to settle there.
- Bad: on a host that has no JDK package, whose package sources offer no package named `openjdk-21-jdk-headless` and do offer `openjdk-17-jdk-headless` or `openjdk-11-jdk-headless`, a tool that installs the build dependencies installs that Java 17 or Java 11 package, even where the sources offer a Java 21 package of another vendor. The build then stops in ant. Option 2 would have kept the other vendor's Java 21 package for that host.
- Bad: on a host that already has a Java 17 or Java 11 JDK package, such a tool installs no Java 21 package, and the build stops in ant. Option 2 would not have changed that.

## More information

- The [fix record](../fix-record.md), section 4, for what a person who builds outside the build image sees.
- [DEC-178-0001](DEC-178-0001-debian-build-dependencies-follow-apache-cassandra.md), whose Consequences list every cost of the decided text, these two among them.

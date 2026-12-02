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

# DEC-178-0010. The two accepted costs hold as general rules

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-02 |
| Deciders | The maintainers |
| References | Issue #178, the [fix record](../fix-record.md), [DEC-178-0001](DEC-178-0001-debian-build-dependencies-follow-apache-cassandra.md), [DEC-178-0007](DEC-178-0007-the-jdk-clause-keeps-apache-cassandras-order.md), [DEC-178-0009](DEC-178-0009-the-test-reads-build-xml-only.md), [PRINCIPLE-054](../../../process/principles.md#principle-054) |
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

The fix of issue #178 puts the Java part of the `Build-Depends` field of `debian/control` back to the text Apache Cassandra 6.0 has. The maintainers accepted two costs with it. The first is for builds outside the project's build image: [DEC-178-0001](DEC-178-0001-debian-build-dependencies-follow-apache-cassandra.md) and [DEC-178-0007](DEC-178-0007-the-jdk-clause-keeps-apache-cassandras-order.md) name kinds of host on which a build then ends at ant's refusal of the Java version. The second is for the value of `java.supported`: [DEC-178-0009](DEC-178-0009-the-test-reads-build-xml-only.md) names the file `build.properties.default` as a place where a later commit could give the property another value with no test failing.

Each list of cases turned out to have more cases. A host whose only Java source is a Java 17 repository of another vendor is a host of the first kind that no record names. A later commit that sets the property on the ant call of `debian/rules` is a case of the second kind that no record names.

The question was whether the two costs are accepted for the named cases only, or in general.

## Considered options

1. In general, as two rules. The records and the fix record carry no list of cases.
2. For the named cases only. Each further case is a new question.

## Decision outcome

Chosen option: "In general, as two rules", because a rule has no list in which a case can be missing, which is the least to keep right, as [PRINCIPLE-054](../../../process/principles.md#principle-054) asks. The fix and the build in the project's build image are the same under both options.

1. The maintainers accept that, outside the build image, a build of the package can end at ant's refusal of the Java version where before the fix the dependency check or a tool that installs the build dependencies stopped it, or where such a tool installed a Java 21 package. This holds for every host, named in a record or not.
2. The fix holds the value of `java.supported` in `build.xml` and in no other place. A later commit that gives the property a value in another place of the tree is held by its own review only, and no test of this fix fails on it. This holds for every such place, named in a record or not.
3. The fix record MUST NOT give a list of the hosts of rule 1 or of the places of rule 2 as complete.

### Consequences

- Good: the fix record states each cost once, and a case that nobody named needs no new decision.
- Bad: the rules cover cases that nobody has looked at. On a host outside the build image the first sign of a wrong Java version is ant's refusal, late in the build.
- Bad: a later commit that widens the build's Java version outside `build.xml` passes every test of this fix. A package could then be compiled on another Java version than the line runs on.

## More information

- The [fix record](../fix-record.md), section 2, item 5 for how the property gets its value, section 4 for what a person who builds outside the build image sees, and item 5 of the test plan.
- The cases that [DEC-178-0001](DEC-178-0001-debian-build-dependencies-follow-apache-cassandra.md), [DEC-178-0007](DEC-178-0007-the-jdk-clause-keeps-apache-cassandras-order.md) and [DEC-178-0009](DEC-178-0009-the-test-reads-build-xml-only.md) name are cases of these two rules. They are no complete list.

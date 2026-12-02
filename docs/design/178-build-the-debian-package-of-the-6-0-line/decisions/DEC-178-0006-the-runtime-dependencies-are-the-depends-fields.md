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

# DEC-178-0006. The runtime dependencies are the Depends fields

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-02 |
| Deciders | The maintainers |
| References | Issue #178, the [fix record](../fix-record.md), [DEC-178-0001](DEC-178-0001-debian-build-dependencies-follow-apache-cassandra.md) |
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

Issue #178 asks that the runtime dependencies of the installed package stay as they are. `debian/control` gives the `cassandra` package a `Depends` field and four more relation fields, `Recommends`, `Suggests`, `Conflicts` and `Replaces`, `debian/control:14` to `:18`, ChronitonDB chronitondb-6.0 at `07170ccfdb`. It gives the `cassandra-tools` package a `Depends` field, `debian/control:25`, the same tree. The fix changes none of these fields: it changes the JDK part of `Build-Depends`, as [DEC-178-0001](DEC-178-0001-debian-build-dependencies-follow-apache-cassandra.md) decides.

The question was which of these fields the fix record holds by a requirement and a test.

## Considered options

1. The `Depends` field of each of the two packages.
2. Every relation field of both packages, so `Recommends`, `Suggests`, `Conflicts` and `Replaces` of the `cassandra` package too.
3. Option 2, and the run of the package build also reads the fields of the two built packages.

## Decision outcome

Chosen option: "The `Depends` field of each of the two packages", because those fields are what dpkg requires before it configures a package, and the fix changes one clause of another field. The reviewed diff of the fix shows the other fields untouched.

1. The fix record MUST hold the whole `Depends` field of the `cassandra` package and of the `cassandra-tools` package by a requirement, each with a test.
2. The fix record MUST NOT add a requirement on the `Recommends`, `Suggests`, `Conflicts` or `Replaces` field.

### Consequences

- Good: the test pins two fields of Apache Cassandra's file and no more, so a later import that changes another field needs no change of the test.
- Bad: no test fails where a later change alters `Recommends`, `Suggests`, `Conflicts` or `Replaces`. Such a change shows in its own diff only.
- Bad: no step reads the fields of the built packages. The test reads the source file.

## More information

- The [fix record](../fix-record.md), section 5 for the two requirements and how the criteria are read.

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

# DEC-178-0001. The Debian build dependencies of the 6.0 line follow Apache Cassandra

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-01 |
| Deciders | The maintainers |
| References | Issue #178, the [fix record](../fix-record.md), the delta entry [One Java version per line](../../../delta/java-version-per-line.md), [PRINCIPLE-009](../../../process/principles.md#principle-009) |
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

The Debian package of the `chronitondb-6.0` line does not build in the project's build image. The `Build-Depends` field of `debian/control` names only Java 21 packages, `openjdk-21-jdk-headless | java21-sdk`, `debian/control:6`, ChronitonDB chronitondb-6.0 at `07170ccfdb`. The image installs Java 11 and Java 17 as Debian packages and Java 21 from a tarball, `.build/docker/debian-build.docker:44` and `:49` to `:59`, the same tree. dpkg does not see the tarball, so its check of the build dependencies stops the build.

The line builds, packages and installs on Java 21 only. The question was how the dependency check is made to pass in the build image while that stays true, and what the fix may change in Apache Cassandra's packaging files.

## Considered options

1. Put the Java part of `Build-Depends` back to the text Apache Cassandra 6.0 has, which also names the Java 17 and Java 11 packages. The run time dependencies stay Java 21 only.
2. Install Java 21 as a Debian package in the build image, from another base image or another package source.
3. Skip the dependency check of the package build.
4. Register a placeholder package for Java 21 in the build image.

## Decision outcome

Chosen option: "Put the Java part of `Build-Depends` back to the text Apache Cassandra 6.0 has", because it changes one line of one Apache Cassandra file, makes that line the same as Apache Cassandra's again, and leaves the build image and the build scripts as Apache Cassandra has them. That is the smallest change that does the job, as [PRINCIPLE-009](../../../process/principles.md#principle-009) asks. The build still compiles on Java 21 only, since ant refuses any Java version that `java.supported` in `build.xml` does not name.

1. The Java part of the `Build-Depends` field of `debian/control` on the `chronitondb-6.0` line MUST be `openjdk-21-jdk-headless | openjdk-17-jdk-headless | openjdk-11-jdk-headless | java21-sdk | java17-sdk | java11-sdk`.
2. The `Depends` fields of the packages in `debian/control` MUST NOT change with this fix.

### Consequences

- Good: the package build passes its dependency check in the build image.
- Good: the line differs from Apache Cassandra in one line less, so a later import of that file has less to settle.
- Bad: `Build-Depends` now names Java versions the line does not build on. A host with a Java 17 or Java 11 JDK package and no Java 21 package passes the dependency check of `dpkg-buildpackage`, and the build then stops in ant with "Unsupported JDK version used". Before, the dependency check stopped it. A person who uses the project's script `.build/docker/_build-debian.sh` sees no change, since that script runs ant first.
- Bad: the `.buildinfo` file that `dpkg-buildpackage` writes beside the packages lists the installed packages that met the build dependencies. For a build in the build image it names the Java 17 and Java 11 packages and not the Java 21 that compiled.
- Bad: a tool that installs the build dependencies installs a Java 17 or Java 11 package on a host that has no JDK package and whose package sources offer no package named `openjdk-21-jdk-headless` and do offer one of those two. Before, it installed a package of another name that provides `java21-sdk`, such as a Java 21 package of another vendor, where the sources offered one, and refused where they offered none. The build then stops in ant as above.
- Bad: on a host that already has a Java 17 or Java 11 JDK package, a tool that installs the build dependencies installs no Java 21 package, since the clause is already met. Before, it installed one where the package sources offered it. The build then stops in ant as above.
- Bad: the dependency check no longer stands in the way of a person who has set `java.supported` to another version on the build host. On a host with no Java 21 package, ant's check was the second of two checks. It is now the only one.

## More information

- The [fix record](../fix-record.md), section 2 for the cause, section 4 for the fix, the alternatives and what a person who builds outside the build image sees, and section 5 for the requirements.

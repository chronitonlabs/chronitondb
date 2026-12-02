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

# Short record: #178 Build the Debian package of the 6.0 line in the project's build image

| Field | Value |
|---|---|
| Title | Build the Debian package of the 6.0 line in the project's build image |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Draft |
| Version | 1 |
| Author | chronitondb-agent |
| Approver | The maintainer who merges the pull request |
| References | Issue #178. |
| Areas | build-and-test |
| Tier | Short: no file the change touches is on the paths of the Critical floor |

Revision history, one row for each version:

| Version | Date | Change | Decision record |
|---|---|---|---|
| 1 | 2026-12-02 | First version | None |

Full history in git: [commits of this file](https://github.com/chronitonlabs/chronitondb/commits/chronitondb-6.0/docs/design/178-build-the-debian-package-of-the-6-0-line/short-record.md)

Location: `docs/design/<issue>-<slug>/short-record.md`. Process: [the short path](../../process/branching-and-review.md#the-short-path). The pull request that carries this record also carries the code and the tests.

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

The Tier row records the tier the change took and why. It is the first line that `tools/chronitondb/doclint.py tier --repo . --base origin/<line>` prints for the change, copied as printed. The process document check works it out again and refuses a row that differs.

## Contents

- [1. Impact](#1-impact)
- [2. What changes](#2-what-changes)
- [3. Decisions by the maintainers](#3-decisions-by-the-maintainers)
- [4. Test plan](#4-test-plan)
- [5. Where problems could occur](#5-where-problems-could-occur)

## 1. Impact

The Debian package of the `chronitondb-6.0` line cannot be built in the project's own Debian build image, `.build/docker/debian-build.docker`. A maintainer who builds the release packages, and any CI job that builds them, gets "Unmet build dependencies" from `dpkg-checkbuilddeps` and no `.deb` files.

The cause is an earlier change of the line, recorded in the delta entry [One Java version per line](../../delta/java-version-per-line.md). It narrowed the JDK clause of `Build-Depends` in `debian/control` to `openjdk-21-jdk-headless | java21-sdk`. The build image installs Java 11 and 17 as Debian packages and Java 21 from the OpenJDK tarball, which dpkg does not see. So no alternative of the clause is an installed package. Apache Cassandra 6.0's own `debian/control` lists Java 21, 17 and 11, which is why the same build passes there.

The change puts the JDK clause back to Apache Cassandra 6.0's text. The build still runs on Java 21 only, since ant refuses any JDK that `java.supported` in `build.xml` does not name. The runtime dependencies of the installed packages stay on Java 21 only.

## 2. What changes

- REQ-1: The JDK clause of the `Build-Depends` field of `debian/control` on the `chronitondb-6.0` line MUST be `openjdk-21-jdk-headless | openjdk-17-jdk-headless | openjdk-11-jdk-headless | java21-sdk | java17-sdk | java11-sdk`, in that order, which is the text of Apache Cassandra 6.0. Source: issue #178 and decision 1 of section 3.
- REQ-2: The `Depends` field of the `cassandra` package in `debian/control` MUST stay `openjdk-21-jre-headless | java21-runtime, adduser, python3 (>= 3.6), procps, ${misc:Depends}`. Source: issue #178 and decision 3 of section 3.
- REQ-3: The `Depends` field of the `cassandra-tools` package in `debian/control` MUST stay `cassandra (= ${binary:Version}), ${misc:Depends}`. Source: issue #178 and decision 3 of section 3.
- REQ-4: The `java.supported` property in `build.xml` MUST stay `21`, so that ant refuses a build on any other JDK. Source: issue #178.
- REQ-5: When `.build/docker/build-debian.sh` runs on the line in the Debian build image built from `.build/docker/debian-build.docker`, the build MUST write the 2 `.deb` files of the `cassandra` and `cassandra-tools` packages. Source: issue #178.

No setting, metric, log line, CQL surface, wire format or file on disk changes. The change adds no runtime behaviour. Its delta entry is [One Java version per line](../../delta/java-version-per-line.md), version 4.

## 3. Decisions by the maintainers

1. The JDK clause of `Build-Depends` goes back to Apache Cassandra 6.0's text, Java 21, 17 or 11, and the runtime `Depends` fields stay as they are. Answered on 2026-12-01.
2. The clause keeps Apache Cassandra's order of the alternatives. The maintainers accept that a build outside the project's image, on a host with a Java 17 or Java 11 JDK package and no Java 21 package, can now stop at ant's Java version check where the dependency check stopped it before. Answered on 2026-12-02.
3. "The runtime dependencies stay as they are" means the whole `Depends` field of the `cassandra` package and of the `cassandra-tools` package. Answered on 2026-12-02.
4. The test compares the JDK clause with the decided text and does not read the build image file. It reads the Java version of the build from `build.xml` only. Answered on 2026-12-01 and 2026-12-02.
5. The `Pull requests` field of the delta entry names this fix as "this pull request". After the merge the maintainers name the pull request and its commit there, and bring the copy of the entry on `chronitondb-5.0` into line, each in a documentation change of its own. This fix changes no file on `chronitondb-5.0`. Answered on 2026-12-01 and 2026-12-02.

## 4. Test plan

The surface matrix, the impact analysis and the edge cases are written by the tester.

- TEST-1: `org.chronitondb.packaging.DebianControlTest.testBuildDependsJdkClauseIsApacheCassandras`, unit, proves REQ-1, written by the author. Fails on the line before the fix and passes with it.
- TEST-2: `org.chronitondb.packaging.DebianControlTest.testCassandraDependsStayOnTheLineJdkOnly`, unit, proves REQ-2, written by the author.
- TEST-3: `org.chronitondb.packaging.DebianControlTest.testCassandraToolsDependsStayAsTheyAre`, unit, proves REQ-3, written by the author.
- TEST-4: `org.chronitondb.packaging.DebianControlTest.testBuildRunsOnTheLineJdkOnly`, unit, proves REQ-4, written by the author.
- TEST-5: `org.chronitondb.packaging.DebianControlTest.testFieldReadsAFoldedValueAndRefusesAMissingOne` and `testBinaryParagraphFindsTheNamedPackageOnly`, unit, prove that the readers behind REQ-1, REQ-2 and REQ-3 read a folded field and refuse a missing field, clause or package, written by the author.
- TEST-6: one run of `.build/docker/build-debian.sh` in a new checkout of the commit offered for review, with the build image built new from that commit's `.build/docker/debian-build.docker`, manual, proves REQ-5, written by the author. The pull request description gives its result.

The exceptions under rule 9 of Test depth are written by the tester.

## 5. Where problems could occur

- A build of the package outside the project's image, on a host that has a Java 17 or Java 11 JDK package and no Java 21 package, now passes the dependency check and stops later, at ant's check of the Java version, with "Unsupported JDK version used". The person building sees a later and less direct error than before. The cause is the wider JDK clause of `debian/control`.
- A tool that installs the build dependencies, such as `mk-build-deps` or `apt-get build-dep`, can install a Java 17 or Java 11 package in place of a Java 21 one, since the first alternative it can meet wins. The build then stops at ant's check as above.
- The `.buildinfo` file that `dpkg-buildpackage` writes beside the packages lists the Java 17 and Java 11 packages that met the clause, not the Java 21 that compiled the code. A person who reads that file to learn the build's JDK is misled.
- If the clause were wrong in a way the test does not see, the package build would stop again with "Unmet build dependencies", and the release would have no Debian packages. TEST-1 holds the exact text.
- The installed packages are unchanged: their `Depends` fields are the same, so a user who installs the package sees no difference.

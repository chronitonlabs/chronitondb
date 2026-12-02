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

Code is cited on ChronitonDB `chronitondb-6.0` at `b040ffa943`, which this branch does not change outside `debian/control`.

**Surface matrix** (rule 3 of Test depth).

- Row 7, tools, real node processes and packaging: touched, in the build of the Debian package only. The `Build-Depends` field is read by the dependency check that `dpkg-buildpackage` runs, in `.build/docker/_build-debian.sh` line 124. The installed packages are not touched: their relation fields are held by TEST-2, TEST-3, TEST-10 and TEST-12. What row 7 asks for is under the exceptions.
- Row 1, CQL or the native protocol: does not apply. No node reads `debian/control`. The jar that `ant jar` builds holds only the compiled classes, `build.xml` lines 975 to 977, and `debian/rules` line 44 builds it with the same command as before.
- Row 2, schema, system keyspaces or the lists of virtual tables: does not apply, for the same reason. No schema or listing reads the file.
- Row 3, data on disk, sstable or commit log formats: does not apply. Nothing that writes or reads data reads the file.
- Row 4, between nodes: does not apply. No message, gossip or cluster metadata reads the file, and the jar every node runs is built without it.
- Row 5, security: does not apply. No authentication or authorisation code reads the file.
- Row 6, settings, startup and nodetool: does not apply. No yaml key, startup check or nodetool command reads the file.
- Row 8, concurrency or shared state: does not apply. The file is read once by the dependency check at package build time, by one process.

**Impact analysis** (rule 4). No stock method changes, and the change adds to no stock listing or registry. Each reader and path below was found by a search of the tree for `debian/control`, `Build-Depends`, `dpkg-checkbuilddeps`, `dpkg-buildpackage`, `mk-build-deps` and `build-dep`.

| Area or surface reached | How the change reaches it | Proving tests | Existing or new |
|---|---|---|---|
| build-and-test: the dependency check of the package build | `dpkg-buildpackage` in `.build/docker/_build-debian.sh` line 124 runs with no `-d`, so it checks the build relation fields of the source paragraph against the installed packages. The build image installs Java 11 and 17 as packages, `.build/docker/debian-build.docker` line 44, and Java 21 from a tarball, lines 52 to 63, which dpkg does not list | `org.chronitondb.packaging.DebianControlTest`, `org.chronitondb.packaging.DebianControlRelationsTest`. The dependency check itself was run against the JDK packages of the image, with its result under the exceptions | New |
| build-and-test: the JDK that compiles the package | `debian/rules` line 44 runs ant, and `build.xml` lines 228 to 229 refuse any JDK that `java.supported`, line 48, does not name. `.build/docker/_set_java.sh` lines 59 to 60 point java and javac at the Java 21 tarball before the build. No package that meets the clause is used to compile | `org.chronitondb.packaging.DebianControlTest` | New |
| build-and-test: the metadata of the binary packages | `dh_gencontrol`, `debian/rules` line 89, writes the fields of the binary paragraphs into each package. `Build-Depends` is a field of the source paragraph, and the binary paragraphs do not change | `org.chronitondb.packaging.DebianControlTest`, `org.chronitondb.packaging.DebianControlRelationsTest` | New |
| build-and-test: the `.dsc` and `.buildinfo` files beside the packages, and the source tarball of `ant artifacts` | `dpkg-source` copies the field into the `.dsc`. The `.buildinfo` lists the installed packages that met it. The source tarball, `build.xml` lines 1182 to 1209, holds the file as text. Section 5 states the `.buildinfo` effect | `org.chronitondb.packaging.DebianControlTest`, `org.chronitondb.packaging.DebianControlRelationsTest`, which hold the text these files copy | New |
| build-and-test: the `debian` step of the Jenkins pipeline | `.jenkins/Jenkinsfile` line 200 runs `build-debian.sh` in the `packaging`, `pre-commit` and `post-commit` profiles, lines 166 to 170, and so reaches the dependency check above | None runs on a worker. It is the package build under the exceptions, not run | Existing, not run |
| project: the delta register and the review of stock files | `debian/` is a stock path, so the change needs its delta entry, which it carries. The check reads the path only, never the content. `.build/build-rat.xml` line 99 leaves the file out of the licence check | `OwnPaths.test_apache_files_are_stock` in `tools/chronitondb/test/doclint/test_delta.py`, run once by hand | Existing |
| Not reached: running nodes, cqlsh, nodetool, the in-JVM test framework, ccm and the installed package | No file under `src/`, `bin/`, `conf/`, `pylib/` or `test/distributed/` reads `debian/control` or the package. `redhat/cassandra.spec` reads only `debian/patches`. The installed package's relation fields do not change | None, nothing reaches them | Not reached |

**Edge cases** (rule 5).

- REQ-1, a version, architecture or profile mark on a JDK alternative, which the dependency check honours: TEST-7, which holds the clause as written.
- REQ-1, the JDK clause empty or missing: TEST-1 and TEST-7.
- REQ-1, a second clause that names a JDK, such as a Java 21 package repeated on its own: TEST-7 and TEST-8.
- REQ-1 and REQ-5, a JDK named in `Build-Depends-Indep` or `Build-Depends-Arch`, which the dependency check also reads: TEST-8.
- REQ-1 and REQ-5, a JDK named in a build conflict field, which would refuse the Java 11 or 17 package that meets the clause: TEST-9.
- REQ-1, the field folded over several lines, a comment line, a line of white space between paragraphs: TEST-5 and TEST-13.
- REQ-1 to REQ-3, a field repeated in its paragraph, where a reader takes the first value and dpkg refuses the file: TEST-10.
- REQ-2, a runtime relation field other than `Depends` that names a JDK other than Java 21: TEST-12.
- REQ-1, REQ-2 and REQ-5, a JDK named with no version, such as `java-sdk` or `java-runtime-headless`, in any relation field: TEST-14, with TEST-8, TEST-9 and TEST-12.
- REQ-2 and REQ-3, a binary package missing: TEST-5 and TEST-11.
- REQ-4, `java.supported` missing or naming more than one version: TEST-4.
- REQ-5, no binary package, one, or more than the two packages: TEST-11.
- REQ-5, another build dependency that the image does not meet, a failure of a dependency: the package build under the exceptions, not run. The dependency check run there takes every build dependency other than the JDK as met.
- Concurrent use, a node down, a restart and a large input: cannot occur. The file is a short text read once by the dependency check at package build time, and no node reads it.

**Tests** (the author's first, then the tester's).

- TEST-1: `org.chronitondb.packaging.DebianControlTest.testBuildDependsJdkClauseIsApacheCassandras`, unit, proves REQ-1, written by the author. Fails on the line before the fix and passes with it.
- TEST-2: `org.chronitondb.packaging.DebianControlTest.testCassandraDependsStayOnTheLineJdkOnly`, unit, proves REQ-2, written by the author.
- TEST-3: `org.chronitondb.packaging.DebianControlTest.testCassandraToolsDependsStayAsTheyAre`, unit, proves REQ-3, written by the author.
- TEST-4: `org.chronitondb.packaging.DebianControlTest.testBuildRunsOnTheLineJdkOnly`, unit, proves REQ-4, written by the author.
- TEST-5: `org.chronitondb.packaging.DebianControlTest.testFieldReadsAFoldedValueAndRefusesAMissingOne` and `testBinaryParagraphFindsTheNamedPackageOnly`, unit, prove that the readers behind REQ-1, REQ-2 and REQ-3 read a folded field and refuse a missing field, clause or package, written by the author.

- TEST-7: `org.chronitondb.packaging.DebianControlRelationsTest.testBuildDependsHasOneJdkClauseWithNoMark`, unit, proves the first three edge cases of REQ-1: one clause names a JDK, and none of its alternatives carries a mark, written by the tester. It passes on the line before the fix too, since the clause there has no mark either. TEST-1 holds the text of the clause and fails before the fix.
- TEST-8: `org.chronitondb.packaging.DebianControlRelationsTest.testOnlyBuildDependsNamesAJdkAmongTheBuildRelations`, unit, proves REQ-1 and REQ-5 for the edge case of the other build relation fields, written by the tester.
- TEST-9: `org.chronitondb.packaging.DebianControlRelationsTest.testNoBuildConflictNamesAJdk`, unit, proves REQ-1 and REQ-5 for the edge case of the build conflict fields, written by the tester.
- TEST-10: `org.chronitondb.packaging.DebianControlRelationsTest.testEveryFieldAppearsOnceInItsParagraph`, unit, proves REQ-1, REQ-2 and REQ-3 for the edge case of a repeated field, written by the tester.
- TEST-11: `org.chronitondb.packaging.DebianControlRelationsTest.testSourceMakesTheTwoBinaryPackages`, unit, proves the part of REQ-5 that the control file decides, the two packages, written by the tester.
- TEST-12: `org.chronitondb.packaging.DebianControlRelationsTest.testNoRuntimeRelationNamesAnotherJdk`, unit, proves REQ-2 for the edge case of the other runtime relation fields, written by the tester.
- TEST-13: `org.chronitondb.packaging.DebianControlRelationsTest.testParserReadsFoldsCommentsAndMarks`, unit, proves for REQ-1, REQ-2, REQ-3 and REQ-5 that the reader behind TEST-7 to TEST-12 reads folds, comments, marks and repeated fields, written by the tester.
- TEST-14: `org.chronitondb.packaging.DebianControlRelationsTest.testParserFindsJdkNamesWithNoVersion`, unit, proves for REQ-1, REQ-2 and REQ-5 that the reader behind TEST-7 to TEST-12 finds a JDK name with no version, such as `java-sdk` or `java-runtime-headless`, written by the tester.

The two test classes read `debian/control` each with a reader of its own. `DebianControlTest` holds the text of the fields that REQ-1 to REQ-3 decide. `DebianControlRelationsTest` reads every paragraph and every relation field, and holds none of that text, so a change of the decided text changes one test class.

Repeats (rule 7): `org.chronitondb.packaging.DebianControlTest` and `org.chronitondb.packaging.DebianControlRelationsTest`, 50 runs each. Coverage (rule 8): the gate's coverage of the changed methods, which are none, since no file under `src/java` changes.

**Exceptions** (rule 9).

- Rule 1, integration through running nodes: no client, operator or node can observe the change. No running node reads `debian/control`, and the jar and the binary package metadata are built without its `Build-Depends` field, as the impact analysis shows. The change is proven at the level where it is read, the text of the control file.
- Rule 3, row 7, a Python distributed test: cassandra-dtest and ccm run nodes from a build tree and never build or install the Debian package. What the installed package carries does not change, so such a test has nothing of this change to reach.
- Rule 6, upgrade and rollback: the in-JVM upgrade test runs the jar and classes `ant jar` builds, which do not read `debian/`. Its run on this change would run the same code as on the line, so it has nothing of this change to prove.
- Rule 8, coverage: no method under `src/java` changes, so the list of changed methods is empty.
- REQ-5, the package build: no run of `.build/docker/build-debian.sh` in the build image has passed. The image cannot be built today: its first package install fails for reasons outside this change. The reviewer and the maintainers decide whether this is accepted for the merge. TEST-8, TEST-9 and TEST-11 hold the parts of REQ-5 that the control file decides.
- REQ-5, the dependency check of the build, which is the step that stopped the build before the fix, `dpkg-buildpackage` in `.build/docker/_build-debian.sh` line 124: it was run on its own, as `dpkg-checkbuilddeps --admindir=<database> <control file>` with dpkg 1.23.7. The database lists as installed the four JDK packages that `.build/docker/debian-build.docker` line 44 installs, `openjdk-11-jdk`, `openjdk-11-jdk-headless`, `openjdk-17-jdk` and `openjdk-17-jdk-headless`, with `build-essential` and every other build dependency of the source paragraph at Debian 11's versions, and no Java 21 package. On the line's `debian/control` at `b040ffa943` the check refuses with "unmet build dependencies: openjdk-21-jdk-headless | java21-sdk". On this branch's `debian/control` it passes. Two other databases show that the result comes from the JDK packages: with no JDK package the check refuses both files, and with `openjdk-21-jdk-headless` alone it passes both. This is no test level, so it is listed here.

## 5. Where problems could occur

- A build of the package outside the project's image, on a host that has a Java 17 or Java 11 JDK package and no Java 21 package, now passes the dependency check and stops later, at ant's check of the Java version, with "Unsupported JDK version used". The person building sees a later and less direct error than before. The cause is the wider JDK clause of `debian/control`.
- A tool that installs the build dependencies, such as `mk-build-deps` or `apt-get build-dep`, can install a Java 17 or Java 11 package in place of a Java 21 one, since the first alternative it can meet wins. The build then stops at ant's check as above.
- The `.buildinfo` file that `dpkg-buildpackage` writes beside the packages lists the Java 17 and Java 11 packages that met the clause, not the Java 21 that compiled the code. A person who reads that file to learn the build's JDK is misled.
- If the clause were wrong in a way the test does not see, the package build would stop again with "Unmet build dependencies", and the release would have no Debian packages. TEST-1 holds the exact text.
- The installed packages are unchanged: their `Depends` fields are the same, so a user who installs the package sees no difference.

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

# Fix: #178 Build the Debian package of the 6.0 line in the project's build image

| Field | Value |
|---|---|
| Title | Build the Debian package of the 6.0 line in the project's build image |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Draft |
| Version | 1 |
| Author | Designer: chronitondb-agent |
| Approver | The maintainer who merges the pull request |
| References | Issue #178. No Apache JIRA: Apache Cassandra does not have the fault. Delta entry [One Java version per line](../../delta/java-version-per-line.md). Line `chronitondb-6.0`, read at commit `07170ccfdb`. Apache base: Apache Cassandra cassandra-6.0 at `eba013ddaf`. |
| Areas | build-and-test |
| Risk | Normal: the worst Bug Category the change could cause is Packaging, a Debian package that does not build or that declares wrong dependencies, which [classification.md](../../process/classification.md#risk) rates Low. No floor applies. The maintainers set Normal, so that the one changed line of Apache Cassandra's `debian/control` is planned in a merged record before it is made. |
| Size | Low Hanging Fruit: one line of one packaging file, one new test class and an update of one delta entry, with no dependency on other work. |
| Reach | One area: the Debian packaging of the line, the file `debian/control`, with its test in the new test package `org.chronitondb.packaging`. |
| Touches | none |
| Exceptions | None |

Revision history, one row for each version:

| Version | Date | Change | Decision record |
|---|---|---|---|
| 1 | 2026-12-01 | First version | None |

Full history in git: [commits of this file](https://github.com/chronitonlabs/chronitondb/commits/chronitondb-6.0/docs/design/178-build-the-debian-package-of-the-6-0-line/fix-record.md)

Location: `docs/design/178-build-the-debian-package-of-the-6-0-line/`, with the coverage file `ac-coverage.md` next to it. Process: [maintenance.md](../../process/maintenance.md).

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

A rule of the project is cited by its id from [principles.md](../../process/principles.md), as a link to its entry. This document cites nothing that a reader of the repository cannot open.

The Risk, Size and Reach rows are the item's class, as [classification.md](../../process/classification.md) defines it, and match the issue's `risk:normal`, `size:low-hanging-fruit` and `reach:one-area` labels. Touches says none: the change touches no public interface, no stock behaviour of a running node and no path a request takes. It changes what the source package asks of a build host.

Words this record uses:

1. **The build image** is the container image built from `.build/docker/debian-build.docker`, in which `.build/docker/build-debian.sh` builds the Debian package.
2. **The JDK clause** of a dependency field of `debian/control` is the one comma separated part of the field that names Java packages. Its **alternatives** are the package names in it, separated by `|`. dpkg takes the clause as met when one alternative is installed.
3. **A JDK package of the build image** is a package name that dpkg holds as installed in the build image: a name of the form `openjdk-<n>-jdk` or `openjdk-<n>-jdk-headless` that the image file names, and for each `openjdk-<n>-jdk` also `openjdk-<n>-jdk-headless`, which it depends on, and `java<n>-sdk`, which it provides.

## Contents

- [1. Symptom](#1-symptom)
- [2. Root cause](#2-root-cause)
- [3. Affected lines and releases](#3-affected-lines-and-releases)
- [4. Fix](#4-fix)
- [5. Requirements](#5-requirements)
- [6. The reproducing test](#6-the-reproducing-test)
- [7. Compatibility impact](#7-compatibility-impact)
- [8. Upstream](#8-upstream)
- [9. Order of pull requests](#9-order-of-pull-requests)
- [10. Tests the change runs](#10-tests-the-change-runs)
  - [Tests for this change](#tests-for-this-change)
  - [Existing suites at risk](#existing-suites-at-risk)
  - [Apache Cassandra suites run unchanged](#apache-cassandra-suites-run-unchanged)
  - [Tracing test](#tracing-test)
  - [Formats and configurations](#formats-and-configurations)
- [Where problems could occur](#where-problems-could-occur)
  - [Test plan](#test-plan)
- [Planned file list](#planned-file-list)
  - [Shared with open items](#shared-with-open-items)

## 1. Symptom

On the `chronitondb-6.0` line the Debian package cannot be built in the build image. `.build/docker/build-debian.sh` stops at the check of the build dependencies with the dpkg error "Unmet build dependencies", which names `openjdk-21-jdk-headless | java21-sdk`. No package is produced.

Steps: check out `chronitondb-6.0` at `07170ccfdb` and run `.build/docker/build-debian.sh`. The repository has no release tag of the line, so no release carries the fault.

The acceptance criteria of the issue, quoted:

1. "Make the package of this line build in the project's own image."
2. "The line still runs on JDK 21 only"
3. "the installed package's runtime dependencies stay as they are"

## 2. Root cause

The JDK clause of `Build-Depends` on the line names only Java 21 packages, and the build image holds Java 21 in a form dpkg does not see.

Our line, ChronitonDB chronitondb-6.0 at `07170ccfdb`:

1. The `Build-Depends` field of the source paragraph, `debian/control:6`, has the JDK clause `openjdk-21-jdk-headless | java21-sdk`. Commit `2cffdd4d91` of the line narrowed it to Java 21 when it made Java 21 the only Java version of the line. The delta entry [One Java version per line](../../delta/java-version-per-line.md) records that change.
2. The image file installs the Debian packages `openjdk-11-jdk` and `openjdk-17-jdk` with apt, `.build/docker/debian-build.docker:44`. It puts Java 21 in place from the OpenJDK tarball, unpacked into `/usr/lib/jvm`, `.build/docker/debian-build.docker:49` to `:59`, and registers it with `update-alternatives`, `.build/docker/debian-build.docker:62` and `:63`. A tarball is no Debian package, so dpkg holds no Java 21 package as installed.
3. The package build runs `dpkg-buildpackage -rfakeroot -uc -us -tc`, `.build/docker/_build-debian.sh:124`, with no `-d` option. dpkg-buildpackage then checks the build dependencies first and stops when a clause has no installed alternative. No alternative of the JDK clause is a JDK package of the build image, so the build stops there.
4. The compile itself does not depend on which JDK package met the clause. `.build/docker/build-debian.sh:35` starts the build through `_docker_run.sh`, which reads `java.default` from `build.xml`, `.build/docker/_docker_run.sh:40`, and selects that Java in the container by sourcing `_set_java.sh`, `.build/docker/_docker_run.sh:139`. `_set_java.sh` points `java` and `javac` at `/usr/lib/jvm/java-<version>-openjdk-<architecture>` and sets `JAVA_HOME`, `.build/docker/_set_java.sh:59` to `:65`. On the line `java.default` and `java.supported` are both `21`, `build.xml:47` and `build.xml:48`, and ant stops with "Unsupported JDK version used" on any other version, `build.xml:228`.

Apache base, Apache Cassandra cassandra-6.0 at `eba013ddaf`:

1. The JDK clause of `Build-Depends`, `debian/control:6`, is `openjdk-21-jdk-headless | openjdk-17-jdk-headless | openjdk-11-jdk-headless | java21-sdk | java17-sdk | java11-sdk`. The packages `openjdk-11-jdk` and `openjdk-17-jdk` of the image meet it, so the same check passes there.
2. `java.default` is `11` and `java.supported` is `11,17,21`, `build.xml:47` and `build.xml:48`.
3. The image file and the four build scripts cited above are the same files as on our line: the line changed none of them.

Apache now, Apache Cassandra cassandra-6.0 at `1c88ab595d` and Apache Cassandra trunk at `3e40181948`: `debian/control`, the image file, `_build-debian.sh`, `_docker_run.sh`, `_set_java.sh`, `build-debian.sh` and `debian/rules` are byte for byte what the Apache base has. `build.xml` differs from the base elsewhere, and `java.default` and `java.supported` have the base's values. Apache Cassandra has no branch for a major version after 6.0, so trunk is the next one.

What dpkg-buildpackage does without `-d`, and that a tarball is not seen by dpkg, are behaviour of Debian's tools as their manual pages describe it, not code of this repository. The relations between the Debian packages in term 3 above were not read from a built image for this record: section 6 and the test plan say what rests on them.

## 3. Affected lines and releases

1. `chronitondb-6.0` carries the fault since commit `2cffdd4d91`. The repository has no release tag of the line.
2. `chronitondb-5.0` does not carry it. Its JDK clause of `Build-Depends` is `openjdk-17-jdk-headless | java17-sdk`, `debian/control:6`, ChronitonDB chronitondb-5.0 at `636d3c1fff`, and its image installs `openjdk-17-jdk` with apt, `.build/docker/bullseye-build.docker:46`, which meets the clause.
3. Apache Cassandra does not carry it, at the Apache base or now, as section 2 shows.
4. The Red Hat package of the line is not affected. Its spec names no Java package to build with: its only `BuildRequires` are `ant` and `ant-junit`, `redhat/cassandra.spec:49` and `:50`, ChronitonDB chronitondb-6.0 at `07170ccfdb`.

## 4. Fix

The JDK clause of `Build-Depends` in `debian/control` goes back to the text Apache Cassandra 6.0 has:

```
openjdk-21-jdk-headless | openjdk-17-jdk-headless | openjdk-11-jdk-headless | java21-sdk | java17-sdk | java11-sdk
```

Line 6 of the file is then the same as Apache Cassandra's line 6. Nothing else in the file changes. The JDK clause of the `Depends` field of the `cassandra` package, `debian/control:14`, stays `openjdk-21-jre-headless | java21-runtime`.

How it works. The dependency check passes in the build image, since `openjdk-17-jdk-headless` and `openjdk-11-jdk-headless` are JDK packages of the build image. The build then runs on Java 21 as before, by the mechanism of section 2, item 4: the container selects Java 21 and ant refuses any other version. The clause only says which packages let the check pass. It does not pick the JDK that compiles.

What a person who builds the package outside the build image sees. On a host that has a Java 17 or Java 11 JDK package and no Java 21 package, the dependency check passed before only with Java 21 and now passes. The build then stops in ant with "Unsupported JDK version used: 17", or 11. Before the fix the same host stopped earlier, at the dependency check. The build cannot produce a package on another Java version either way. A host that has a Java 21 package builds as before.

Why this fix over the alternatives:

1. **Install Java 21 as a Debian package in the build image.** The image is `debian:bullseye`, `.build/docker/debian-build.docker:17`, and takes Java 21 from a tarball. A Java 21 package needs another base image or another package source. That changes more lines of an Apache Cassandra file, and it changes the system that four builds of the line run on: the jars, the artifacts, the code checks and the Debian package, `.build/docker/build-jars.sh:23`, `.build/docker/build-artifacts.sh:21`, `.build/docker/check-code.sh:25` and `.build/docker/build-debian.sh:35`, ChronitonDB chronitondb-6.0 at `07170ccfdb`. The fix above returns one line to Apache Cassandra's text.
2. **Skip the dependency check**, with `-d` on the `dpkg-buildpackage` call of `.build/docker/_build-debian.sh:124`. The check then no longer runs for any build dependency, so a host that lacks `quilt` or `dh-python` fails later and less clearly. It also changes an Apache Cassandra script the line has not changed.
3. **Register a placeholder package for Java 21 in the build image.** dpkg would then hold a package as installed that owns no file, and the image file changes as in alternative 1.

The chosen fix makes the difference from Apache Cassandra smaller, which is what [PRINCIPLE-009](../../process/principles.md#principle-009) asks of a change to an Apache Cassandra file. `debian/` is Apache Cassandra's folder and the project's own packaging under `packaging/` does not exist yet, so the build uses `debian/control`: [release.md](../../process/release.md#packaging).

Exceptions to a principle: none.

Waiver of a shape limit: none applies, since the change adds no production code.

Benchmarks against Apache Cassandra: none applies, since the change touches no path that a running node takes.

Documentation: the delta entry [One Java version per line](../../delta/java-version-per-line.md) changes with the fix, as [PRINCIPLE-011](../../process/principles.md#principle-011) asks. Its What section says today that the Debian package files depend on the line's Java version. After the fix it says that they depend on it at run time, and that on the 6.0 line the Debian build dependencies are as Apache Cassandra has them. The entry goes to version 4 with its revision history, its Last-Update moves, its Pull requests field gains the pull request of this fix, and its row in `docs/delta/README.md` gets the new date. No page for users or operators changes, since nothing a user or an operator of a node sees changes.

TLA+ model: the fix needs none. It changes one line of text in a packaging file, and nothing in it depends on ordering, concurrency or shared state.

## 5. Requirements

REQ-1 (ubiquitous): The JDK clause of the `Build-Depends` field of `debian/control` MUST have at least one alternative that is a JDK package of the build image. Source: acceptance criterion 1 of the issue.

REQ-2 (ubiquitous): The JDK clause of the `Build-Depends` field of `debian/control` MUST have `openjdk-21-jdk-headless` as its first alternative. Source: problem 3 of [Where problems could occur](#where-problems-could-occur).

REQ-3 (ubiquitous): The JDK clause of the `Build-Depends` field of `debian/control` MUST have `java21-sdk` among its alternatives. Source: problem 3 of [Where problems could occur](#where-problems-could-occur).

REQ-4 (ubiquitous): The JDK clause of the `Depends` field of the `cassandra` package in `debian/control` MUST have exactly the alternatives `openjdk-21-jre-headless` and `java21-runtime`, in that order. Source: acceptance criterion 3 of the issue.

REQ-5 (ubiquitous): The `java.supported` property of `build.xml` MUST have the value `21`. Source: acceptance criterion 2 of the issue.

How each test detects a breach:

| Requirement | What the test reads | What a breach looks like |
|---|---|---|
| REQ-1 | The JDK clause of `Build-Depends` in `debian/control`, and the JDK packages of the build image worked out from the text of `.build/docker/debian-build.docker` | No alternative of the clause is among the JDK packages of the build image, and the assertion fails with both lists in its message |
| REQ-2 | The JDK clause of `Build-Depends` in `debian/control` | The first alternative is another package name |
| REQ-3 | The JDK clause of `Build-Depends` in `debian/control` | `java21-sdk` is not among the alternatives |
| REQ-4 | The JDK clause of `Depends` in the paragraph `Package: cassandra` of `debian/control` | The list of alternatives differs from the two names, by a name added, removed or moved |
| REQ-5 | The first `java.supported` property in `build.xml` | The property is missing, or its value is not `21` |

## 6. The reproducing test

The test is the JUnit class `org.chronitondb.packaging.DebianControlTest`, a new file of the project's own under `test/unit/org/chronitondb/packaging/`. It reads `debian/control`, `.build/docker/debian-build.docker` and `build.xml` from the working directory of the test run, which is the root of the tree. It starts no node and no container.

The reproducing method is `testBuildDependsAcceptsAJdkPackageOfTheBuildImage`. Before the fix, on ChronitonDB chronitondb-6.0 at `07170ccfdb`, it fails: the alternatives are `openjdk-21-jdk-headless` and `java21-sdk`, and the JDK packages of the build image are `openjdk-11-jdk`, `openjdk-11-jdk-headless`, `java11-sdk`, `openjdk-17-jdk`, `openjdk-17-jdk-headless` and `java17-sdk`. The two lists share no name. After the fix the lists share `openjdk-17-jdk-headless`, `openjdk-11-jdk-headless`, `java17-sdk` and `java11-sdk`, and the method passes. The class has six test methods. Before the fix five pass and this one fails. After the fix all six pass.

The other methods:

1. `testBuildDependsStillAcceptsTheLineJdkPackage` proves REQ-2 and REQ-3.
2. `testRuntimeDependsStayOnTheLineJdkOnly` proves REQ-4.
3. `testBuildRunsOnTheLineJdkOnly` proves REQ-5.
4. `testJdkPackagesOfAnImageCountTheHeadlessPackageAndTheSdk` and `testFieldReadsAFoldedValueAndRefusesAMissingOne` test the class's own reading of an image file and of a control field, on text given in the test. They show that the reading finds nothing in a text with no JDK package, and fails where a field or a JDK clause is missing, so the other methods cannot pass on an empty reading.

The test was written together with the fix, and both are committed on the item's code branch, `agent/178-build-the-debian-package-of-the-6-0-line/chronitondb-6.0`, after this record is merged. The code pull request shows the class failing on the line and passing with the fix, and the test and the fix merge together, as [PRINCIPLE-064](../../process/principles.md#principle-064) asks. The change is to a packaging file of Apache Cassandra and repairs a change the project made, so the test is the project's own and sits in the project's test package.

What the test cannot show. It works out the JDK packages of the build image from the text of the image file and from the package relations of term 3. It does not build the image and does not run dpkg. The test plan names the run that does.

## 7. Compatibility impact

On-disk formats, the wire, the schema, settings and client visible behaviour: does not apply, because the fix changes no code and no file that a node reads or runs.

The Debian packages: the `Depends` fields of the `cassandra` and `cassandra-tools` packages do not change, so the built packages install on the same hosts as before and pull in the same Java runtime. `Build-Depends` is a field of the source package. It changes what a build host needs for the dependency check to pass, as section 4 says.

Mixed-version behaviour during a rolling upgrade: does not apply, because nothing a node does changes.

Moving between Apache Cassandra and the project: no step is added or changed.

## 8. Upstream

ChronitonDB code only. The fault is in a change the project made to `debian/control`, and Apache Cassandra does not have it, at the Apache base or now, as section 2 shows. So this is no fix to a defect in Apache Cassandra: there is no Apache JIRA, and nothing is offered to Apache Cassandra. The fix takes back one part of the project's own change, and the planned file list names `debian/control` with the word `stock` because the file is Apache Cassandra's.

The delta entry [One Java version per line](../../delta/java-version-per-line.md) is updated as section 4 says. Its Bug field stays none and its Forwarded field stays Not needed.

## 9. Order of pull requests

One pull request, on `chronitondb-6.0`. No other line carries the fault.

## 10. Tests the change runs

The fix has no scenarios, so this section has no scenario lines. It changes no existing test and extends no pinned listing.

### Tests for this change

org.chronitondb.packaging.DebianControlTest

### Existing suites at risk

none

### Apache Cassandra suites run unchanged

none

### Tracing test

does not apply, because the fix changes nothing a node does, so no request, metric or log line shows it.

### Formats and configurations

no

## Where problems could occur

1. **The package still does not build in the build image.** The person or the job that runs `.build/docker/build-debian.sh` sees the dpkg error "Unmet build dependencies" again, or a later error of the package build, and gets no package. This happens if the package relations of term 3 do not hold in the image, for example if `openjdk-17-jdk` did not bring `openjdk-17-jdk-headless`. It also happens if another build dependency is unmet, or if the image itself can no longer be built from Debian's package mirrors. The last two are outside the changed line.
2. **The test passes while dpkg would refuse.** The test finds the JDK packages by their names anywhere in the text of the image file. A package name in a comment or in a path of that file would count as installed. The line would then carry a green test and a package build that stops as in problem 1.
3. **The fix loses or moves a Java 21 alternative of the build dependencies.** A tool that installs the build dependencies of the source package, such as `apt-get build-dep`, tries the alternatives of a clause from the left. With another package first it installs a Java version on which ant then stops with "Unsupported JDK version used". Without `java21-sdk`, a host whose Java 21 comes from a package of another vendor that provides that name no longer passes the dependency check.
4. **The runtime dependencies change with the edit.** If the edit also widened the `Depends` field of the `cassandra` package, the package would install on a host that has only Java 17 or Java 11. The node would then be started on a Java version the line does not support.
5. **The build accepts another Java version later.** The widened clause lets the dependency check pass on a host with only a Java 17 or Java 11 package. Today ant stops such a build. If `java.supported` in `build.xml` were widened, the package could be compiled on another Java version than the line runs on.
6. **The delta entry says something the files do not.** A reader of the register would then be misled about what the line changes in Apache Cassandra's packaging.

### Test plan

1. Problem 1: no test the commit gate runs can catch it, since the gate runs JUnit classes and the proof needs Docker and Debian's package mirrors. It is checked by one run of `.build/docker/build-debian.sh` on the code branch, before the code pull request is ready for review. The run passes when the build gets past the dependency check and leaves the `.deb` files in the output directory. Its result goes in the description of the code pull request. A run that stops before the dependency check, for example while the image is built, proves nothing about the fix and is reported as such. `DebianControlTest.testBuildDependsAcceptsAJdkPackageOfTheBuildImage` covers the part of the problem that is in the changed line.
2. Problem 2: `DebianControlTest.testJdkPackagesOfAnImageCountTheHeadlessPackageAndTheSdk` checks the reading on two given texts, one with JDK packages and one without. It does not cover a package name in a comment. That case is watched in review: the image file is Apache Cassandra's and changes on the line only by an import or by a change a record plans, and the run of problem 1 is repeated when it changes.
3. Problem 3: `DebianControlTest.testBuildDependsStillAcceptsTheLineJdkPackage` checks that the first alternative is `openjdk-21-jdk-headless` and that `java21-sdk` is among the alternatives.
4. Problem 4: `DebianControlTest.testRuntimeDependsStayOnTheLineJdkOnly` checks that the JDK clause of `Depends` of the `cassandra` package is exactly `openjdk-21-jre-headless | java21-runtime`.
5. Problem 5: `DebianControlTest.testBuildRunsOnTheLineJdkOnly` checks that `java.supported` in `build.xml` is `21`. A later change that lets the line build on another Java version fails this test, and its record then says what the build dependencies become.
6. Problem 6: no test reads the meaning of the entry. The `delta-register` check holds its form, its new Last-Update and its index row, and the reviewer reads its text against the diff of `debian/control`.

## Planned file list

`debian/` is Apache Cassandra's folder. `debian/control` is planned because the fault is in line 6 of that file and the project has no packaging of its own yet, as section 4 says. The edit is that one line.

```
debian/control stock
docs/delta/java-version-per-line.md edit
docs/delta/README.md edit
test/unit/org/chronitondb/packaging/DebianControlTest.java test
```

### Shared with open items

None.

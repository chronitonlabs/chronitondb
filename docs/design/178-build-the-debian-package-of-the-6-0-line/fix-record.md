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
| References | Issue #178. No Apache JIRA: Apache Cassandra does not have the fault. Delta entry [One Java version per line](../../delta/java-version-per-line.md). Decision record [DEC-178-0001](decisions/DEC-178-0001-debian-build-dependencies-follow-apache-cassandra.md). Line `chronitondb-6.0`, read at commit `07170ccfdb`. Apache base: Apache Cassandra cassandra-6.0 at `eba013ddaf`. |
| Areas | build-and-test |
| Risk | Normal: the worst Bug Category the change could cause is Packaging, a Debian package that does not build or that declares wrong dependencies, which [classification.md](../../process/classification.md#risk) rates Low. No floor applies. The maintainers set Normal, so that the one changed line of Apache Cassandra's `debian/control` is planned in a merged record before it is made. |
| Size | Low Hanging Fruit: one line of one packaging file, one new test class, and an update of one delta entry with its index row, with no dependency on other work. |
| Reach | One area: the Debian packaging of the line, the file `debian/control`, with its test in the new test package `org.chronitondb.packaging`. |
| Touches | none |
| Exceptions | PRINCIPLE-064 |

Revision history, one row for each version:

| Version | Date | Change | Decision record |
|---|---|---|---|
| 1 | 2026-12-01 | First version | DEC-178-0001 |

Full history in git: [commits of this file](https://github.com/chronitonlabs/chronitondb/commits/chronitondb-6.0/docs/design/178-build-the-debian-package-of-the-6-0-line/fix-record.md)

Location: `docs/design/178-build-the-debian-package-of-the-6-0-line/`, with the coverage file `ac-coverage.md` next to it. Process: [maintenance.md](../../process/maintenance.md).

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

A rule of the project is cited by its id from [principles.md](../../process/principles.md), as a link to its entry. This document cites nothing that a reader of the repository cannot open.

The Risk, Size and Reach rows are the item's class, as [classification.md](../../process/classification.md) defines it, and match the issue's `risk:normal`, `size:low-hanging-fruit` and `reach:one-area` labels. Touches says none: the change touches no public interface, no stock behaviour of a running node and no path a request takes. It changes what the source package asks of a build host.

The Exceptions row names [PRINCIPLE-064](../../process/principles.md#principle-064). Section 4 states the exception.

Words this record uses:

1. **The build image** is the container image in which `.build/docker/build-debian.sh` builds the Debian package. `_docker_run.sh` names it `apache/cassandra-debian-build`, with the md5 sum of `.build/docker/debian-build.docker` as its tag. It uses a local image of that name, or pulls one, and only where neither exists builds the image from that file: `.build/docker/_docker_run.sh:102` to `:114`, ChronitonDB chronitondb-6.0 at `07170ccfdb`. This record calls `.build/docker/debian-build.docker` the image file.
2. **The JDK clause** of a dependency field of `debian/control` is the one comma separated part of the field that names a JDK package or a Java runtime package: a name that starts with `openjdk-`, or a name of the form `java<n>-sdk` or `java<n>-runtime`. Its **alternatives** are the package names in it, separated by `|`. dpkg takes the clause as met when one alternative is installed, or is a name that an installed package provides.
3. **A JDK package of the build image** is a name the test works out from the text of the image file, in two steps. First, each name of the form `openjdk-<n>-jdk` or `openjdk-<n>-jdk-headless` that is an argument of an `apt-get install` command of the image file. Second, for each `openjdk-<n>-jdk` of the first step, also `openjdk-<n>-jdk-headless` and `java<n>-sdk`. The second step stands for what Debian's packages bring: `openjdk-<n>-jdk` depends on `openjdk-<n>-jdk-headless` and provides `java<n>-sdk`. The term is the test's model of the image. It is not read from a built image, and section 6 says what rests on it.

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
3. The package build runs `dpkg-buildpackage -rfakeroot -uc -us -tc`, `.build/docker/_build-debian.sh:124`, with no `-d` option. dpkg-buildpackage then checks the build dependencies first and stops when a clause is not met. No alternative of the JDK clause is a JDK package of the build image, so the build stops there.
4. The compile itself does not depend on which JDK package met the clause. `.build/docker/build-debian.sh:35` starts the build through `_docker_run.sh`, which reads `java.default` from `build.xml`, `.build/docker/_docker_run.sh:40`, and selects that Java in the container by sourcing `_set_java.sh`, `.build/docker/_docker_run.sh:139`. `_set_java.sh` points `java` and `javac` at `/usr/lib/jvm/java-<version>-openjdk-<architecture>` and sets `JAVA_HOME`, `.build/docker/_set_java.sh:59` to `:65`. On the line `java.default` and `java.supported` are both `21`, `build.xml:47` and `build.xml:48`, and ant stops with "Unsupported JDK version used" on any version that `java.supported` does not name, `build.xml:228`.
5. `build.xml` reads three property files before it sets `java.supported`, the last of them `${user.home}/.ant/build.properties`, `build.xml:30` to `:32`. Ant keeps the first value a property gets. So a person who sets `java.supported` in one of those files, or with `-D` on ant's command line, replaces the value of `build.xml:48` on that host.

Apache base, Apache Cassandra cassandra-6.0 at `eba013ddaf`:

1. The JDK clause of `Build-Depends`, `debian/control:6`, is `openjdk-21-jdk-headless | openjdk-17-jdk-headless | openjdk-11-jdk-headless | java21-sdk | java17-sdk | java11-sdk`. Its alternatives `openjdk-17-jdk-headless`, `openjdk-11-jdk-headless`, `java17-sdk` and `java11-sdk` are JDK packages of the build image, so the same check passes there.
2. The rest of `debian/control:6` is the same text as on our line. The two lines differ in the JDK clause and nowhere else.
3. `java.default` is `11` and `java.supported` is `11,17,21`, `build.xml:47` and `build.xml:48`.
4. The image file and the four build scripts cited above are the same files as on our line: the line changed none of them.

Apache now, Apache Cassandra cassandra-6.0 at `1c88ab595d` and Apache Cassandra trunk at `3e40181948`: `debian/control`, the image file, `_build-debian.sh`, `_docker_run.sh`, `_set_java.sh`, `build-debian.sh` and `debian/rules` are byte for byte what the Apache base has. `build.xml` differs from the base elsewhere, and `java.default` and `java.supported` have the base's values. Apache Cassandra has no branch for a major version after 6.0, so trunk is the next one.

What dpkg-buildpackage does without `-d`, that dpkg does not see a tarball, that ant keeps the first value of a property, and which alternative of a clause apt installs, are behaviour of those tools as their manuals describe it, not code of this repository.

## 3. Affected lines and releases

1. `chronitondb-6.0` carries the fault since commit `2cffdd4d91`. The repository has no release tag of the line.
2. `chronitondb-5.0` does not carry it. Its JDK clause of `Build-Depends` is `openjdk-17-jdk-headless | java17-sdk`, `debian/control:6`, ChronitonDB chronitondb-5.0 at `636d3c1fff`, and its image installs `openjdk-17-jdk` with apt, `.build/docker/bullseye-build.docker:46`, which meets the clause.
3. `chronitondb-sandbox` does not carry it either. It has the same clause and the same image line as the 5.0 line: `debian/control:6` and `.build/docker/bullseye-build.docker:46`, ChronitonDB chronitondb-sandbox at `9958102c6a`.
4. Apache Cassandra does not carry it, at the Apache base or now, as section 2 shows.
5. The Red Hat package of the line is not affected. Its spec names no Java package to build with: its only `BuildRequires` are `ant` and `ant-junit`, `redhat/cassandra.spec:49` and `:50`, ChronitonDB chronitondb-6.0 at `07170ccfdb`.

## 4. Fix

The JDK clause of `Build-Depends` in `debian/control` goes back to the text Apache Cassandra 6.0 has:

```
openjdk-21-jdk-headless | openjdk-17-jdk-headless | openjdk-11-jdk-headless | java21-sdk | java17-sdk | java11-sdk
```

Only the JDK clause changes. Line 6 of the file is then the same as Apache Cassandra's line 6, since the rest of the line already is, as section 2 shows. No other line of the file changes. The maintainers decided this fix: [DEC-178-0001](decisions/DEC-178-0001-debian-build-dependencies-follow-apache-cassandra.md).

How it works. The dependency check passes in the build image, since `openjdk-17-jdk-headless` and `openjdk-11-jdk-headless` are JDK packages of the build image. The build then runs on Java 21 as before, by the mechanism of section 2, item 4: the container selects Java 21, and ant stops on any version that `java.supported` does not name. The clause only says which packages let the dependency check pass. It does not pick the JDK that compiles.

What a person who builds the package outside the build image sees. The decision record lists these as the cost of the fix.

1. A host that has a Java 21 package builds as before.
2. A host that has a Java 17 or Java 11 JDK package and no Java 21 package stopped at the dependency check before the fix. After the fix it passes that check, and the build stops in ant with "Unsupported JDK version used: 17", or 11.
3. A tool that installs the build dependencies of the source package, such as `apt-get build-dep`, installs the first alternative of a clause that the host's package sources offer. Where they offer a Java 21 package it installs that one, as before. Where they offer none it refused before the fix. After the fix it installs `openjdk-17-jdk-headless`, and the build then stops in ant as in item 2.
4. A person who has set `java.supported` to another version on the build host, as section 2, item 5 describes, is not stopped by ant. Before the fix the dependency check still stopped that build on a host with no Java 21 package. After the fix nothing stops it there, and the package then holds classes compiled for that Java version, since the compiler target is the version ant runs on, `build.xml:768`, ChronitonDB chronitondb-6.0 at `07170ccfdb`. The value of `java.supported` in the tree stays `21`, and REQ-6 holds it.

Why this fix over the alternatives:

1. **Install Java 21 as a Debian package in the build image.** The image file starts from `debian:bullseye`, `.build/docker/debian-build.docker:17`, and takes Java 21 from a tarball. A Java 21 package needs another base image or another package source. That changes more lines of an Apache Cassandra file, and it changes the system that four builds of the line run on: the jars, the artifacts, the code checks and the Debian package, `.build/docker/build-jars.sh:23`, `.build/docker/build-artifacts.sh:21`, `.build/docker/check-code.sh:25` and `.build/docker/build-debian.sh:35`, ChronitonDB chronitondb-6.0 at `07170ccfdb`. The fix above returns one line to Apache Cassandra's text.
2. **Skip the dependency check**, with `-d` on the `dpkg-buildpackage` call of `.build/docker/_build-debian.sh:124`. The check then no longer runs for any build dependency, so a host that lacks `quilt` or `dh-python` fails later and less clearly. It also changes an Apache Cassandra script the line has not changed.
3. **Register a placeholder package for Java 21 in the build image.** dpkg would then hold a package as installed that owns no file, and the image file changes as in alternative 1.

The chosen fix makes the difference from Apache Cassandra smaller, which is what [PRINCIPLE-009](../../process/principles.md#principle-009) asks of a change to an Apache Cassandra file. The line builds its Debian package from `debian/`: the project's own packaging under `packaging/` is not built yet, and until it exists the line uses Apache Cassandra's own files, as the opening of [release.md, Packaging](../../process/release.md#packaging) says. Item 5 of that section, that Apache Cassandra's `debian/` folder stays untouched, describes the state once `packaging/` exists. Today the line carries a change in `debian/control`, which the delta entry records, and this fix makes that change smaller.

Exception to [PRINCIPLE-064](../../process/principles.md#principle-064). The fault is that dpkg refuses the build dependencies inside the build image. No test that runs on a commit can reproduce that, because it needs Docker and the build image, and the commit gate runs JUnit classes on the tree. In its place this fix has two checks. The JUnit method of section 6 reproduces the cause as the files of the tree show it: it fails before the fix and passes after it, on the model of term 3. The fault itself is shown by the run of REQ-7: before the fix that run is the symptom of section 1, and after the fix it has to produce the packages. The maintainers decide this exception by merging this record.

Waiver of a shape limit: none applies, since the change adds no production code.

Benchmarks against Apache Cassandra: none applies, since the change touches no path that a running node takes.

Documentation: the delta entry [One Java version per line](../../delta/java-version-per-line.md) changes with the fix, as [PRINCIPLE-011](../../process/principles.md#principle-011) asks. Its What section says today that the Debian package files depend on the line's Java version. After the fix it says that they depend on it at run time, and that on the 6.0 line the Debian build dependencies are as Apache Cassandra has them. The entry goes from version 3 to version 4 with its revision history, its Last-Update takes the date of the change, its Pull requests field gains the pull request of this fix, and its row in `docs/delta/README.md` gets the same date. Its Bug-ChronitonDB field and the Issue column of its row stay none: the field names the issue the carried change came from, which had none, and the pull request of this fix links issue #178. The copy of the entry on `chronitondb-5.0` is not changed by this item, which works on `chronitondb-6.0` only. Its sentence stays true of the run time dependencies on both lines and says nothing of the build dependencies. No page for users or operators changes, since nothing a user or an operator of a node sees changes.

TLA+ model: the fix needs none. It changes one line of text in a packaging file, and nothing in it depends on ordering, concurrency or shared state.

## 5. Requirements

REQ-1 (ubiquitous): The JDK clause of the `Build-Depends` field of `debian/control` MUST have at least one alternative that is a JDK package of the build image. Source: acceptance criterion 1 of the issue.

REQ-2 (ubiquitous): The JDK clause of the `Build-Depends` field of `debian/control` MUST have `openjdk-21-jdk-headless` as its first alternative. Source: problem 3 of [Where problems could occur](#where-problems-could-occur).

REQ-3 (ubiquitous): The JDK clause of the `Build-Depends` field of `debian/control` MUST have `java21-sdk` among its alternatives. Source: problem 3 of [Where problems could occur](#where-problems-could-occur).

REQ-4 (ubiquitous): The `Depends` field of the `cassandra` package in `debian/control` MUST have the value `openjdk-21-jre-headless | java21-runtime, adduser, python3 (>= 3.6), procps, ${misc:Depends}`. Source: acceptance criteria 2 and 3 of the issue.

REQ-5 (ubiquitous): The `Depends` field of the `cassandra-tools` package in `debian/control` MUST have the value `cassandra (= ${binary:Version}), ${misc:Depends}`. Source: acceptance criterion 3 of the issue.

REQ-6 (ubiquitous): The `java.supported` property that `build.xml` sets MUST have the value `21`. Source: acceptance criterion 2 of the issue.

REQ-7 (event driven): When `.build/docker/build-debian.sh` runs on a checkout of the line, the package build MUST leave the `.deb` files of the `cassandra` and `cassandra-tools` packages in the build output directory. Source: acceptance criterion 1 of the issue.

How the criteria are read. Criterion 2, "The line still runs on JDK 21 only", has two sides, and this fix changes neither. The installed package asks for a Java 21 runtime, which REQ-4 holds. The build compiles on Java 21 only, which REQ-6 holds. Criterion 3, "the installed package's runtime dependencies", is read as the `Depends` fields of the two packages the build produces, which are the dependencies dpkg requires before it configures a package. REQ-4 and REQ-5 hold each whole field. The version list of the start script, `java_versions_supported` at `bin/cassandra.in.sh:117`, ChronitonDB chronitondb-6.0 at `07170ccfdb`, is Apache Cassandra's and names 11, 17 and 21. This fix does not touch it, and no requirement here is about it. REQ-7 is about a host that has the build image or can pull or build it. Problem 1 and item 1 of the test plan say what happens where the host cannot.

How each test detects a breach:

| Requirement | What the test reads | What a breach looks like |
|---|---|---|
| REQ-1 | The JDK clause of `Build-Depends` in `debian/control`, and the JDK packages of the build image worked out from the text of the image file | No alternative of the clause is among the JDK packages of the build image, and the assertion fails with both lists in its message |
| REQ-2 | The JDK clause of `Build-Depends` in `debian/control` | The first alternative is another package name |
| REQ-3 | The JDK clause of `Build-Depends` in `debian/control` | `java21-sdk` is not among the alternatives |
| REQ-4 | The `Depends` field of the paragraph `Package: cassandra` of `debian/control` | The value of the field differs from the required text in any clause |
| REQ-5 | The `Depends` field of the paragraph `Package: cassandra-tools` of `debian/control` | The value of the field differs from the required text in any clause |
| REQ-6 | The `java.supported` property in `build.xml`, which the file sets once | The property is missing, or its value is not `21` |
| REQ-7 | No test class reads it. One run of the script shows it, as item 1 of the test plan says | The run ends with an error, or leaves no `.deb` file of one of the two packages |

## 6. The reproducing test

The test is the JUnit class `org.chronitondb.packaging.DebianControlTest`, a new file of the project's own under `test/unit/org/chronitondb/packaging/`. It reads `debian/control`, `.build/docker/debian-build.docker` and `build.xml` by paths relative to the working directory of the test run. It starts no node and no container.

The reproducing method is `testBuildDependsAcceptsAJdkPackageOfTheBuildImage`. Before the fix, on ChronitonDB chronitondb-6.0 at `07170ccfdb`, it fails: the alternatives are `openjdk-21-jdk-headless` and `java21-sdk`, and the JDK packages of the build image are `openjdk-11-jdk`, `openjdk-11-jdk-headless`, `java11-sdk`, `openjdk-17-jdk`, `openjdk-17-jdk-headless` and `java17-sdk`. The two lists share no name. After the fix the lists share `openjdk-17-jdk-headless`, `openjdk-11-jdk-headless`, `java17-sdk` and `java11-sdk`, and the method passes. The class has seven test methods. Before the fix this one fails and the other six pass. After the fix all seven pass.

The other methods:

1. `testBuildDependsStillAcceptsTheLineJdkPackage` proves REQ-2 and REQ-3.
2. `testDependsOfTheCassandraPackageStaysAsItIs` proves REQ-4.
3. `testDependsOfTheToolsPackageStaysAsItIs` proves REQ-5.
4. `testBuildRunsOnTheLineJdkOnly` proves REQ-6.
5. `testJdkPackagesOfAnImageCountOnlyWhatAptInstalls` tests the class's own reading of an image file, on texts given in the test. It shows that the reading follows term 3: it counts a JDK package that is an argument of an `apt-get install` command, with the headless package and the `java<n>-sdk` name of an `openjdk-<n>-jdk`. It counts nothing for a name in a comment, in a path, or in another command, and nothing in a text with no JDK package.
6. `testFieldReadsAFoldedValueAndRefusesAMissingOne` tests the class's own reading of a control field, on text given in the test. It shows that the reading fails where a field or a JDK clause is missing, so the other methods cannot pass on an empty reading. It also shows that the reading joins a field that continues on following lines. The control file format lets a field continue on lines that start with a space, so a later change that only folds one of the two long fields must not make the test fail on a correct file.

How the reading of the image file works. A line whose first character that is not a blank is `#` is a comment and is not read. A line that ends in `\` continues on the next line. A name counts only as an argument of an `apt-get install` command: in the text after the words `apt-get install`, up to the end of that command, which is the next `&&`, `||` or `;`, or the end of the instruction. Options may stand between the two words, as in `apt-get -y install`, and the command is read the same way.

A file that is missing or cannot be read makes the method fail with the I/O error. No method skips, and none passes on a file it could not read. The test targets of `build.xml` run the test JVM from the root of the tree, where Apache Cassandra's own tests read files by relative path too, for example `UnitConfigOverride.setConfigType`, `test/unit/org/apache/cassandra/config/UnitConfigOverride.java:65`, ChronitonDB chronitondb-6.0 at `07170ccfdb`, the same at the Apache base.

Why a JUnit class. The line also has a set of shell test cases for its build scripts under `.build/sh/test/`. Its workflow runs only for changes under `.build/` and `.github/workflows/`, `.github/workflows/build-scripts.yaml:29` to `:37`, ChronitonDB chronitondb-6.0 at `07170ccfdb`, so a change to `debian/control` alone would not start it, and the commit gate does not run it. A JUnit class under `test/unit/org/chronitondb/` is the project's place for its own tests and runs on every commit of the fix: [conventions.md, Where things live](../../process/conventions.md#where-things-live).

The test was written together with the fix, and both are committed on the item's code branch, `agent/178-build-the-debian-package-of-the-6-0-line/chronitondb-6.0`, after this record is merged. The code pull request shows the class failing on the line and passing with the fix, and the test and the fix merge together. The change is to a packaging file of Apache Cassandra and repairs a change the project made, so the test is the project's own and sits in the project's test package.

What the test cannot show. It works out the JDK packages of the build image from the text of the image file and from the package relations of term 3. It does not build the image and does not run dpkg. The run of REQ-7 does.

## 7. Compatibility impact

On-disk formats, the wire, the schema, settings and client visible behaviour: does not apply, because the fix changes no code and no file that a node reads or runs.

The Debian packages: the `Depends` fields of the `cassandra` and `cassandra-tools` packages do not change, which REQ-4 and REQ-5 hold, so the built packages install on the same hosts as before and pull in the same Java runtime. `Build-Depends` is a field of the source package. It changes what a build host needs for the dependency check to pass, as section 4 says.

Mixed-version behaviour during a rolling upgrade: does not apply, because nothing a node does changes.

Moving between Apache Cassandra and the project: no step is added or changed.

## 8. Upstream

ChronitonDB code only. The fault is in a change the project made to `debian/control`, and Apache Cassandra does not have it, at the Apache base or now, as section 2 shows. So this is no fix to a defect in Apache Cassandra: there is no Apache JIRA, and nothing is offered to Apache Cassandra. The fix takes back one part of the project's own change, and the planned file list names `debian/control` with the word `stock` because the file is Apache Cassandra's.

The delta entry [One Java version per line](../../delta/java-version-per-line.md) is updated as section 4 says. Its Bug field stays none and its Forwarded field stays Not needed.

## 9. Order of pull requests

One pull request, on `chronitondb-6.0`. No other line carries the fault, as section 3 shows.

## 10. Tests the change runs

The fix has no scenarios, so this section has no scenario lines. It changes no existing test and extends no pinned listing. No existing test reads the content of `debian/control`, so no existing suite is at risk and none of Apache Cassandra's suites is named.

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

1. **The package still does not build in the build image.** The person or the job that runs `.build/docker/build-debian.sh` sees the dpkg error "Unmet build dependencies" again, or a later error of the package build, and gets no package. This happens if the package relations of term 3 do not hold in the image, for example if `openjdk-17-jdk` did not bring `openjdk-17-jdk-headless`. It also happens if another build dependency is unmet. A third case is outside the changed line: the build image can be neither pulled nor built. `_docker_run.sh` then retries the image build without limit, `.build/docker/_docker_run.sh:111` to `:114`, ChronitonDB chronitondb-6.0 at `07170ccfdb`, so that run does not end by itself.
2. **The test passes while dpkg would refuse.** The test works on a model of the image, term 3. It would count a JDK package that a later command of the image file removes again, and it trusts the two package relations of term 3. The line would then carry a green test and a package build that stops as in problem 1.
3. **The fix loses or moves a Java 21 alternative of the build dependencies.** A tool that installs the build dependencies, such as `apt-get build-dep`, installs the first alternative that the host's package sources offer. With another package first it installs another Java version even where a Java 21 package is on offer, and ant then stops with "Unsupported JDK version used". Without `java21-sdk`, a host whose Java 21 comes from a package of another vendor that provides that name no longer passes the dependency check.
4. **The runtime dependencies change with the edit.** If the edit also changed a `Depends` field, the built package would install on other hosts than today. With a widened JDK clause it would install on a host that has only Java 17 or Java 11, and the node would then be started on a Java version the line does not support.
5. **The build accepts another Java version.** The widened clause lets the dependency check pass on a host with only a Java 17 or Java 11 package. Ant stops such a build while `java.supported` is `21`. If `java.supported` in `build.xml` were widened, the package could be compiled on another Java version than the line runs on. A person who sets the property on the build host gets the same result, as section 4 says.
6. **The delta entry says something the files do not.** A reader of the register would then be misled about what the line changes in Apache Cassandra's packaging.

### Test plan

1. Problem 1: no test that runs on a commit can catch it, since the commit gate runs JUnit classes and the proof needs Docker and the build image. It is checked by the run of REQ-7: the developer runs `.build/docker/build-debian.sh` once on the code branch, with the fix, and writes its result in the description of the code pull request. The code pull request is not ready for review before that run has left the `.deb` files of both packages in the build output directory, which is `build/` unless the script is told otherwise. Where the run cannot get that far for a cause outside the changed line, such as an image that can be neither pulled nor built, the developer stops the run, the pull request stays not ready, and the developer reports the cause to the maintainers, who decide how the criterion is shown. `DebianControlTest.testBuildDependsAcceptsAJdkPackageOfTheBuildImage` covers the part of the problem that is in the changed line.
2. Problem 2: `DebianControlTest.testJdkPackagesOfAnImageCountOnlyWhatAptInstalls` checks that the reading follows term 3 and counts no name outside an `apt-get install` command. The two limits of the model that problem 2 names have no test. The run of item 1 shows that the model fits the image at the time of the fix. After that a wrong model shows where problem 1 shows: as the dpkg error at the next package build.
3. Problem 3: `DebianControlTest.testBuildDependsStillAcceptsTheLineJdkPackage` checks that the first alternative is `openjdk-21-jdk-headless` and that `java21-sdk` is among the alternatives.
4. Problem 4: `DebianControlTest.testDependsOfTheCassandraPackageStaysAsItIs` and `DebianControlTest.testDependsOfTheToolsPackageStaysAsItIs` check that each `Depends` field has the text REQ-4 and REQ-5 give.
5. Problem 5: `DebianControlTest.testBuildRunsOnTheLineJdkOnly` checks that `java.supported` in `build.xml` is `21`. A later change that lets the line build on another Java version fails this test, and its record then says what the build dependencies become. No test covers a property that a person sets on the build host: that is outside the tree.
6. Problem 6: no test reads the meaning of the entry. The `delta-register` check holds its form, its new Last-Update and its index row, and the reviewer reads its text against the diff of `debian/control`.

## Planned file list

`debian/` is Apache Cassandra's folder. `debian/control` is planned because the fault is in line 6 of that file and the line builds its package from it, as section 4 says. The edit is the JDK clause of that one line.

```
debian/control stock
docs/delta/java-version-per-line.md edit
docs/delta/README.md edit
test/unit/org/chronitondb/packaging/DebianControlTest.java test
```

### Shared with open items

None.

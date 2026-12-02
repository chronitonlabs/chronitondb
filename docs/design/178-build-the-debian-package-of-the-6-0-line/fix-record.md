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
| References | Issue #178. No Apache JIRA: Apache Cassandra does not have the fault. Delta entry [One Java version per line](../../delta/java-version-per-line.md). Decision records [DEC-178-0001](decisions/DEC-178-0001-debian-build-dependencies-follow-apache-cassandra.md), the build dependencies follow Apache Cassandra, [DEC-178-0002](decisions/DEC-178-0002-the-test-compares-the-jdk-clause-with-the-decided-text.md), the test compares the clause with the decided text, [DEC-178-0003](decisions/DEC-178-0003-one-run-shows-the-package-build.md), one run shows the package build, [DEC-178-0004](decisions/DEC-178-0004-the-5-0-copy-of-the-delta-entry-waits.md), the 5.0 copy of the delta entry waits, [DEC-178-0005](decisions/DEC-178-0005-the-developer-commits-the-test-with-the-fix.md), the developer commits the test with the fix, [DEC-178-0006](decisions/DEC-178-0006-the-runtime-dependencies-are-the-depends-fields.md), the runtime dependencies are the `Depends` fields, [DEC-178-0007](decisions/DEC-178-0007-the-jdk-clause-keeps-apache-cassandras-order.md), the JDK clause keeps Apache Cassandra's order, [DEC-178-0009](decisions/DEC-178-0009-the-test-reads-build-xml-only.md), the test of the build's Java version reads `build.xml` only, [DEC-178-0010](decisions/DEC-178-0010-the-two-accepted-costs-hold-as-general-rules.md), the two accepted costs hold as general rules, [DEC-178-0011](decisions/DEC-178-0011-a-documentation-change-on-each-line-follows-the-fix.md), a documentation change on each line follows the fix, [DEC-178-0012](decisions/DEC-178-0012-the-run-of-the-package-build-is-pinned-by-its-aim.md), the run of the package build is pinned by its aim, [DEC-178-0013](decisions/DEC-178-0013-the-build-image-of-the-run-is-built-new.md), the build image of the run is built new, [DEC-178-0014](decisions/DEC-178-0014-the-run-may-use-the-maven-repository-of-the-host.md), the run may use the maven repository of the host, and [DEC-178-0015](decisions/DEC-178-0015-the-fix-record-names-no-place-that-sets-the-java-version.md), the fix record names no place that sets the Java version. Line `chronitondb-6.0`, read at commit `07170ccfdb`. Apache base: Apache Cassandra cassandra-6.0 at `eba013ddaf`. |
| Areas | build-and-test |
| Risk | Normal: the worst Bug Category the change could cause is Packaging, a Debian package that does not build or that declares wrong dependencies, which [classification.md](../../process/classification.md#risk) rates Low. No floor applies. The maintainers set Normal, so that the one changed line of Apache Cassandra's `debian/control` is planned in a merged record before it is made. |
| Size | Low Hanging Fruit: one line of one packaging file, one new test class, and an update of one delta entry with its row in `docs/delta/README.md` and the three generated index pages that list it, with no dependency on other work. |
| Reach | One area: the Debian packaging of the line, the file `debian/control`, with its test in the new test package `org.chronitondb.packaging`. |
| Touches | none |
| Exceptions | PRINCIPLE-064 |

Revision history, one row for each version:

| Version | Date | Change | Decision record |
|---|---|---|---|
| 1 | 2026-12-01 | First version | DEC-178-0001, DEC-178-0002, DEC-178-0003, DEC-178-0004, DEC-178-0005, DEC-178-0006, DEC-178-0007, DEC-178-0009, DEC-178-0010, DEC-178-0011, DEC-178-0012, DEC-178-0013, DEC-178-0014, DEC-178-0015 |

Full history in git: [commits of this file](https://github.com/chronitonlabs/chronitondb/commits/chronitondb-6.0/docs/design/178-build-the-debian-package-of-the-6-0-line/fix-record.md)

Location: `docs/design/178-build-the-debian-package-of-the-6-0-line/`, with the coverage file `ac-coverage.md` next to it. Process: [maintenance.md](../../process/maintenance.md).

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

A rule of the project is cited by its id from [principles.md](../../process/principles.md), as a link to its entry. This document cites nothing that a reader of the repository cannot open.

The Risk, Size and Reach rows are the item's class, as [classification.md](../../process/classification.md) defines it, and match the issue's `risk:normal`, `size:low-hanging-fruit` and `reach:one-area` labels. Touches says none: the change touches no public interface, no stock behaviour of a running node and no path a request takes. It changes what the source package asks of a build host.

The Exceptions row names [PRINCIPLE-064](../../process/principles.md#principle-064). Section 4 states the exception.

Words this record uses:

1. **The build image** is the container image in which `.build/docker/build-debian.sh` builds the Debian package. `_docker_run.sh` names it `apache/cassandra-debian-build`, with the md5 sum of `.build/docker/debian-build.docker` as its tag. It uses a local image of that name, or pulls one, and only where neither exists builds the image from that file: `.build/docker/_docker_run.sh:102` to `:114`, ChronitonDB chronitondb-6.0 at `07170ccfdb`. This record calls `.build/docker/debian-build.docker` the image file.
2. **A JDK clause** of the `Build-Depends` field of `debian/control` is a comma separated part of the field in which a package name starts with `openjdk-` or has the form `java<n>-sdk`, where `<n>` is a number. Its **alternatives** are the package names in it, separated by `|`. dpkg takes a clause as met when one alternative is installed, or is a name that an installed package provides. The file has one JDK clause in that field, on our line and in Apache Cassandra, and this record calls it the JDK clause.
3. **The decided text** is the JDK clause that [DEC-178-0001](decisions/DEC-178-0001-debian-build-dependencies-follow-apache-cassandra.md) decides, which is the clause Apache Cassandra 6.0 has: `openjdk-21-jdk-headless | openjdk-17-jdk-headless | openjdk-11-jdk-headless | java21-sdk | java17-sdk | java11-sdk`.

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
3. The package build runs `dpkg-buildpackage -rfakeroot -uc -us -tc --source-option=--tar-ignore=.git`, `.build/docker/_build-debian.sh:124`, with no `-d` option. dpkg-buildpackage then checks the build dependencies first and stops when a clause is not met. The image holds no package named `openjdk-21-jdk-headless` and none that provides `java21-sdk`, so the JDK clause is not met and the build stops there.
4. The compile itself does not depend on which JDK package met the clause. `.build/docker/build-debian.sh:35` starts the build through `_docker_run.sh`, which reads `java.default` from `build.xml`, `.build/docker/_docker_run.sh:40`, and selects that Java in the container by sourcing `_set_java.sh`, `.build/docker/_docker_run.sh:139`. `_set_java.sh` points `java` and `javac` at `/usr/lib/jvm/java-<version>-openjdk-<architecture>` and sets `JAVA_HOME`, `.build/docker/_set_java.sh:59` to `:65`. On the line `java.default` and `java.supported` are both `21`, `build.xml:47` and `build.xml:48`, and ant stops with "Unsupported JDK version used" on any version that `java.supported` does not name, `build.xml:228`.
5. `build.xml` sets `java.supported` at `build.xml:48`, and ant keeps the first value a property gets. So a build has the value of `build.xml` only where nothing gave the property a value before that line. This record names no place that can give the property a value, as the maintainers decided: [DEC-178-0015](decisions/DEC-178-0015-the-fix-record-names-no-place-that-sets-the-java-version.md). They also decided, as a general rule, that the fix holds the value in `build.xml` and in no other place: [DEC-178-0010](decisions/DEC-178-0010-the-two-accepted-costs-hold-as-general-rules.md).

Apache base, Apache Cassandra cassandra-6.0 at `eba013ddaf`:

1. The JDK clause of `Build-Depends`, `debian/control:6`, is the decided text, `openjdk-21-jdk-headless | openjdk-17-jdk-headless | openjdk-11-jdk-headless | java21-sdk | java17-sdk | java11-sdk`. The image installs `openjdk-17-jdk` and `openjdk-11-jdk`. In Debian the package `openjdk-<n>-jdk` depends on `openjdk-<n>-jdk-headless` and provides `java<n>-sdk`, so the alternatives for Java 17 and Java 11 are met in the image and the same check passes there. That relation is part of Debian's packages, not code of this repository, and it is unverified here: this record did not read it in a built image. The run of REQ-5 shows it.
2. The rest of `debian/control:6` is the same text as on our line. The two lines differ in the JDK clause and nowhere else.
3. `java.default` is `11` and `java.supported` is `11,17,21`, `build.xml:47` and `build.xml:48`.
4. The image file and the four build scripts cited above are the same files as on our line: the line changed none of them.

Apache now, Apache Cassandra cassandra-6.0 at `1c88ab595d` and Apache Cassandra trunk at `3e40181948`: `debian/control`, the image file, `_build-debian.sh`, `_docker_run.sh`, `_set_java.sh`, `build-debian.sh` and `debian/rules` are byte for byte what the Apache base has. `build.xml` differs from the base elsewhere, and `java.default` and `java.supported` have the base's values. Apache Cassandra has no branch for a major version after 6.0, so trunk is the next one.

What dpkg-buildpackage does without `-d`, that dpkg does not see a tarball, that ant keeps the first value of a property, and which package apt installs for a clause, are behaviour of those tools as their manuals describe it, not code of this repository.

## 3. Affected lines and releases

1. `chronitondb-6.0` carries the fault since commit `2cffdd4d91`. The repository has no release tag of the line.
2. `chronitondb-5.0` does not carry it. Its JDK clause of `Build-Depends` is `openjdk-17-jdk-headless | java17-sdk`, `debian/control:6`, ChronitonDB chronitondb-5.0 at `636d3c1fff`, and its image installs `openjdk-17-jdk` with apt, `.build/docker/bullseye-build.docker:46`, which meets the clause.
3. `chronitondb-sandbox` does not carry it either. It has the same clause and the same image line as the 5.0 line: `debian/control:6` and `.build/docker/bullseye-build.docker:46`, ChronitonDB chronitondb-sandbox at `9958102c6a`.
4. Apache Cassandra does not carry it, at the Apache base or now, as section 2 shows.
5. The Red Hat package of the line is not affected. Its spec names no Java package to build with: its only `BuildRequires` are `ant` and `ant-junit`, `redhat/cassandra.spec:49` and `:50`, ChronitonDB chronitondb-6.0 at `07170ccfdb`.

## 4. Fix

The JDK clause of `Build-Depends` in `debian/control` goes back to the text Apache Cassandra 6.0 has, the decided text:

```
openjdk-21-jdk-headless | openjdk-17-jdk-headless | openjdk-11-jdk-headless | java21-sdk | java17-sdk | java11-sdk
```

Only the JDK clause changes. Line 6 of the file is then the same as Apache Cassandra's line 6, since the rest of the line already is, as section 2 shows. No other line of the file changes. The maintainers decided this fix: [DEC-178-0001](decisions/DEC-178-0001-debian-build-dependencies-follow-apache-cassandra.md).

How it works. The dependency check passes in the build image, since the Java 17 and Java 11 packages the image installs meet the clause, as section 2 says of the Apache base. The build then compiles on Java 21, by the mechanism of section 2, item 4: the container selects Java 21, and ant stops on any version that `java.supported` does not name. The clause only says which packages let the dependency check pass. It does not pick the JDK that compiles.

What a person who builds the package outside the build image sees. Outside the build image a build of the package can end at ant's refusal, "Unsupported JDK version used", where before the fix the dependency check or a tool that installs the build dependencies stopped it, or where such a tool installed a Java 21 package. The maintainers accepted that cost as a general rule, and not only for the hosts this record names: [DEC-178-0010](decisions/DEC-178-0010-the-two-accepted-costs-hold-as-general-rules.md). Items 2 and 3 show how it comes about. They are no list of the hosts it reaches. [DEC-178-0001](decisions/DEC-178-0001-debian-build-dependencies-follow-apache-cassandra.md) names items 2 to 5 as costs of the fix, and [DEC-178-0007](decisions/DEC-178-0007-the-jdk-clause-keeps-apache-cassandras-order.md) keeps Apache Cassandra's order of the alternatives with the cost of item 3.

1. A host on which an installed package met the clause before the fix still passes the dependency check, since the decided text holds both names of the old clause.
2. On a host that has a Java 17 or Java 11 JDK package and no Java 21 package, a person who runs `dpkg-buildpackage` was stopped at the dependency check before the fix. After the fix that check passes, and the build stops in ant with "Unsupported JDK version used: 17", or 11, unless ant runs there on a Java 21 that is no package, as it does in the build image. A person who uses the project's script `.build/docker/_build-debian.sh` on a host where ant runs on Java 17 or Java 11 sees no change: the script runs ant before `dpkg-buildpackage`, `.build/docker/_build-debian.sh:123` and `:124`, ChronitonDB chronitondb-6.0 at `07170ccfdb`, so ant stops that build before the fix and after it.
3. A tool that installs the build dependencies of the source package, such as `apt-get build-dep`, installs a package only for a clause that no installed package meets, and then the first alternative of the clause that the host's package sources offer. With the decided text that alternative can be a Java 17 or Java 11 package, and on a host that already has such a package the tool installs none. Before the fix, on a host with no Java 21 package, the tool installed one or refused. After the fix, where the tool installs a Java 17 or Java 11 package, or installs none because the host has one, the build stops in ant as in item 2, with the same exception.
4. Where `java.supported` has got a value in a build that names another Java version than 21, which the rule of section 2, item 5 allows, ant does not stop that build on that version. Before the fix the dependency check still stopped it on a host with no Java 21 package. After the fix nothing stops it there, and the package then holds classes compiled for that Java version, since the compiler target is the version ant runs on, `build.xml:768`, ChronitonDB chronitondb-6.0 at `07170ccfdb`. REQ-4 holds the value in `build.xml` and in no other place, as the maintainers decided: [DEC-178-0009](decisions/DEC-178-0009-the-test-reads-build-xml-only.md) and [DEC-178-0010](decisions/DEC-178-0010-the-two-accepted-costs-hold-as-general-rules.md).
5. `dpkg-buildpackage` writes a build record beside the packages, the `.buildinfo` file, which lists the installed packages that met the build dependencies. For a build in the build image that list names the Java 17 and Java 11 packages and has no entry for the Java 21 that compiled, since that Java is no package. The script moves the file to the build output directory with the packages, `.build/docker/_build-debian.sh:128`, ChronitonDB chronitondb-6.0 at `07170ccfdb`. What the file lists is behaviour of dpkg as its manual describes it, and it is unverified here: this record did not read a `.buildinfo` file of the line.

Why this fix over the alternatives:

1. **Install Java 21 as a Debian package in the build image.** The image file starts from `debian:bullseye`, `.build/docker/debian-build.docker:17`, and takes Java 21 from a tarball. A Java 21 package needs another base image or another package source. That changes more lines of an Apache Cassandra file, and it changes the system that four builds of the line run on: the jars, the artifacts, the code checks and the Debian package, `.build/docker/build-jars.sh:23`, `.build/docker/build-artifacts.sh:21`, `.build/docker/check-code.sh:25` and `.build/docker/build-debian.sh:35`, ChronitonDB chronitondb-6.0 at `07170ccfdb`. The fix above returns one line to Apache Cassandra's text.
2. **Skip the dependency check**, with `-d` on the `dpkg-buildpackage` call of `.build/docker/_build-debian.sh:124`. The check then no longer runs for any build dependency, so a host that lacks `quilt` or `dh-python` fails later and less clearly. It also changes an Apache Cassandra script the line has not changed.
3. **Register a placeholder package for Java 21 in the build image.** dpkg would then hold a package as installed that owns no file, and the image file changes as in alternative 1.

The chosen fix makes the difference from Apache Cassandra smaller, which is what [PRINCIPLE-009](../../process/principles.md#principle-009) asks of a change to an Apache Cassandra file. The line builds its Debian package from `debian/`: the project's own packaging under `packaging/` is not built yet, and until it exists the line uses Apache Cassandra's own files, as the opening of [release.md, Packaging](../../process/release.md#packaging) says. Item 5 of that section, that Apache Cassandra's `debian/` folder stays untouched, describes the state once `packaging/` exists. Today the line carries a change in `debian/control`, which the delta entry records, and this fix makes that change smaller.

Exception to [PRINCIPLE-064](../../process/principles.md#principle-064). The fault is that dpkg refuses the build dependencies inside the build image. The test of this fix does not reproduce that fault. It is a JUnit class that reads `debian/control` and compares the JDK clause with the decided text: it fails before the fix and passes after it, but it runs no dpkg and no build image, so it shows the cause in the file and not the refusal. A test that reproduces the fault itself has to build the package inside the build image. That is possible: the required check `ant-check` already runs Docker with the build image on every pull request, `.github/workflows/code-check.yaml:28` and `.build/docker/check-code.sh:25`, ChronitonDB chronitondb-6.0 at `07170ccfdb`. So this is not the exception that PRINCIPLE-064 itself names, which is for a fault that no test can reproduce. It is an exception the principle does not name. Item 5 of [How to read and cite a principle](../../process/principles.md#how-to-read-and-cite-a-principle) leaves such an exception to the maintainers, who decide it by merging this record.

The exception has two parts.

1. No test reproduces the fault itself. No required check and no workflow of the line builds the package, and one that does is a new workflow, which is work of its own. The tree also carries Apache Cassandra's Jenkins pipeline, whose `debian` step runs `build-debian.sh`, `.jenkins/Jenkinsfile:200`, ChronitonDB chronitondb-6.0 at `07170ccfdb`. The process pages name no run of that pipeline for a pull request, so this record does not count on it. The maintainers decided that this fix adds no workflow and that one run of the package build with the fix shows the result: [DEC-178-0003](decisions/DEC-178-0003-one-run-shows-the-package-build.md). That run is the run of REQ-5, and item 1 of the test plan says what it must be. This item does not run the package build before the fix: the refusal before the fix is the symptom the issue reports and section 1 describes.
2. The test is not committed before the fix. [maintenance.md](../../process/maintenance.md#corrective-fixing-a-fault) has the designer commit the reproducing test to the code branch, where it fails, before the developer starts. On this item the developer commits the test together with the fix, as the maintainers decided: [DEC-178-0005](decisions/DEC-178-0005-the-developer-commits-the-test-with-the-fix.md). Section 6 says how the code pull request shows the test failing without the fix.

Waiver of a shape limit: none applies, since the change adds no production code.

Benchmarks against Apache Cassandra: none applies, since the change touches no path that a running node takes.

Documentation: the delta entry [One Java version per line](../../delta/java-version-per-line.md) changes with the fix, as [PRINCIPLE-011](../../process/principles.md#principle-011) asks. The entry changes in these ways:

1. Its What section has the sentence "The Debian and Red Hat package files depend on that version." That sentence becomes "The Debian and Red Hat package files depend on that version, with one exception: on the 6.0 line the Java part of the `Build-Depends` field of `debian/control` is as Apache Cassandra 6.0 has it, and names Java 21, 17 and 11." No other sentence of the section changes, so what the entry says of the 5.0 line stays as it is.
2. Its Version goes from 3 to 4. The entry was merged before its template had a revision history table, and has the line "Change history: the git history of this file" in its place. With the new version the developer runs the history tool on the entry, with the command that item 3 of [conventions.md, Versions and revision history](../../process/conventions.md#versions-and-revision-history) gives, as items 3 and 4 there ask. The tool puts the template's table in place of that line, with a row for version 4, and the line that links the history in git. The developer then writes two cells of that row: the Change, which says that the Java part of the Debian build dependencies on the 6.0 line is Apache Cassandra's again, and the decision record, DEC-178-0001. The check of the documents does not ask for a row of an earlier version: `doclint.held_to_revision`, `tools/chronitondb/doclint.py:2768`, and `doclint.check_revision_table`, `tools/chronitondb/doclint.py:2788`, ChronitonDB chronitondb-6.0 at `07170ccfdb`.
3. Its `Last-Update` field takes the date of the change, and its row in `docs/delta/README.md` gets the same date.
4. Its `Pull requests` field gains one sentence for the 6.0 line, which says that this pull request puts the JDK clause of `Build-Depends` back to Apache Cassandra's text. The number of the pull request and its commit on the line do not exist when the entry is written, so the sentence says "this pull request". After the merge the maintainers open a documentation change on the `chronitondb-6.0` line that names both, as they decided: [DEC-178-0011](decisions/DEC-178-0011-a-documentation-change-on-each-line-follows-the-fix.md). Commit `2349bbe864` of the line completed the entry `docs/delta/checkstyle-import-order-suppression.md` in the same way.
5. Its `Bug-ChronitonDB` field and the Issue column of its row stay none: the field names the issue the carried change came from, which had none, and the pull request of this fix links issue #178.
6. The generated pages `docs/index/documents.md`, `docs/index/areas.md` and `docs/index/graph.json` list the entry with its version. The developer regenerates them and commits them with the change, as item 5 of [conventions.md, Generated indexes](../../process/conventions.md#generated-indexes) asks.

The copy of the entry on `chronitondb-5.0` is not changed by this item, which works on `chronitondb-6.0` only. The two copies have the same text today, and after the fix they differ: the 5.0 copy still says of both lines that the Debian package files depend on the line's Java version, which is then no longer whole for the build dependencies of the 6.0 line. The maintainers decided that this item leaves the 5.0 copy as it is and that a documentation change of its own on the `chronitondb-5.0` line, which they open, brings it into line: [DEC-178-0004](decisions/DEC-178-0004-the-5-0-copy-of-the-delta-entry-waits.md) and [DEC-178-0011](decisions/DEC-178-0011-a-documentation-change-on-each-line-follows-the-fix.md). So two documentation changes follow the fix, one on each line, and neither is part of this item. No page for users or operators changes, since nothing a user or an operator of a node sees changes.

TLA+ model: the fix needs none. It changes one line of text in a packaging file, and nothing in it depends on ordering, concurrency or shared state.

## 5. Requirements

REQ-1 (ubiquitous): The `Build-Depends` field of `debian/control` MUST have exactly one JDK clause, the decided text `openjdk-21-jdk-headless | openjdk-17-jdk-headless | openjdk-11-jdk-headless | java21-sdk | java17-sdk | java11-sdk`. Source: acceptance criterion 1 of the issue, as [DEC-178-0001](decisions/DEC-178-0001-debian-build-dependencies-follow-apache-cassandra.md) and [DEC-178-0002](decisions/DEC-178-0002-the-test-compares-the-jdk-clause-with-the-decided-text.md) decide it.

REQ-2 (ubiquitous): The `Depends` field of the `cassandra` package in `debian/control` MUST have the value `openjdk-21-jre-headless | java21-runtime, adduser, python3 (>= 3.6), procps, ${misc:Depends}`. Source: acceptance criteria 2 and 3 of the issue.

REQ-3 (ubiquitous): The `Depends` field of the `cassandra-tools` package in `debian/control` MUST have the value `cassandra (= ${binary:Version}), ${misc:Depends}`. Source: acceptance criterion 3 of the issue.

The two values are the text the file has today: `debian/control:14` and `debian/control:25`, ChronitonDB chronitondb-6.0 at `07170ccfdb`.

REQ-4 (ubiquitous): The `property` element of `build.xml` whose `name` is `java.supported` MUST have the `value` `21`. Source: acceptance criterion 2 of the issue.

REQ-5 (event driven): When `.build/docker/build-debian.sh` runs in a checkout of a commit that holds the fix, with a build image built from the image file of that commit, the script MUST end with exit status 0 and leave exactly one `.deb` file of the `cassandra` package and exactly one of the `cassandra-tools` package in the `build` directory of that checkout. Source: acceptance criterion 1 of the issue.

How the criteria are read. Criterion 1, the package builds in the project's own image, is REQ-5 for the build itself and REQ-1 for the changed line. REQ-1 names the decided text and not what the image holds: the maintainers decided that the test compares the clause with that text and does not work out the packages of the image from the image file, [DEC-178-0002](decisions/DEC-178-0002-the-test-compares-the-jdk-clause-with-the-decided-text.md). Criterion 2, "The line still runs on JDK 21 only", has two sides. The installed package asks for a Java 21 runtime, which REQ-2 holds. Where `java.supported` has the value that `build.xml` gives it, the build compiles on Java 21 and on no other version, and REQ-4 holds that value in `build.xml`. A node that runs a package built that way cannot start on Java 17 or Java 11: the compiler writes classes for the Java version ant runs on, `build.xml:768`, ChronitonDB chronitondb-6.0 at `07170ccfdb`, which is 21, and an older Java refuses to load such classes. That refusal is behaviour of the Java runtime, not code of this repository. REQ-4 covers no other place that gives the property a value, in the tree or on a build host: section 2, item 5 and section 4, item 4 describe that case, and the maintainers accepted it as a general rule, [DEC-178-0010](decisions/DEC-178-0010-the-two-accepted-costs-hold-as-general-rules.md). Criterion 3, "the installed package's runtime dependencies", is read as the `Depends` fields of the two packages the build produces, which are the dependencies dpkg requires before it configures a package. The maintainers decided this reading, and that the `Recommends`, `Suggests`, `Conflicts` and `Replaces` fields of the `cassandra` package get no requirement: [DEC-178-0006](decisions/DEC-178-0006-the-runtime-dependencies-are-the-depends-fields.md). REQ-2 and REQ-3 hold each whole field. The version list of the start script, `java_versions_supported` at `bin/cassandra.in.sh:117`, ChronitonDB chronitondb-6.0 at `07170ccfdb`, is Apache Cassandra's and names 11, 17 and 21. This fix does not touch it, and no requirement here is about it. The `build` directory of REQ-5 is where the script leaves its output unless it is told otherwise: `_docker_run.sh` takes `<checkout>/build` and gives it to the container as `/dist`, `.build/docker/_docker_run.sh:33` and `:145`, and the image sets `DIST_DIR` to `/dist`, `.build/docker/debian-build.docker:22`, ChronitonDB chronitondb-6.0 at `07170ccfdb`. Problem 1 and item 1 of the test plan say what happens on a host that cannot get the build image.

How each test detects a breach:

| Requirement | What the test reads | What a breach looks like |
|---|---|---|
| REQ-1 | The JDK clauses of the `Build-Depends` field of the first paragraph of `debian/control` | The field has no JDK clause, or more than one, or its one JDK clause differs from the decided text in any character. The assertion fails with the clauses it found in its message |
| REQ-2 | The `Depends` field of the paragraph `Package: cassandra` of `debian/control` | The field is missing, or its value differs from the required text in any character |
| REQ-3 | The `Depends` field of the paragraph `Package: cassandra-tools` of `debian/control` | The field is missing, or its value differs from the required text in any character |
| REQ-4 | The `value` of the `property` element of `build.xml` whose `name` is `java.supported` | The file has no such element, or more than one, or the value is not `21` |
| REQ-5 | No test class reads it. One run of the script shows it, as item 1 of the test plan says | The script ends with another exit status than 0, or the `build` directory, which did not exist before the run, does not hold after it exactly one file named `cassandra_<version>_all.deb` and exactly one named `cassandra-tools_<version>_all.deb` |

## 6. The reproducing test

The test is the JUnit class `org.chronitondb.packaging.DebianControlTest`, a new file of the project's own under `test/unit/org/chronitondb/packaging/`. It reads `debian/control` and `build.xml` by paths relative to the working directory of the test run. It reads no other file, and it starts no node and no container.

The reproducing method is `testBuildDependsHasTheDecidedJdkClause`. Before the fix, on ChronitonDB chronitondb-6.0 at `07170ccfdb`, it fails: the one JDK clause of `Build-Depends` is `openjdk-21-jdk-headless | java21-sdk`, which is not the decided text. After the fix the clause is the decided text and the method passes. The class has four test methods. Before the fix this one fails and the other three pass. After the fix all four pass.

The other methods:

1. `testDependsOfTheCassandraPackageStaysAsItIs` proves REQ-2.
2. `testDependsOfTheToolsPackageStaysAsItIs` proves REQ-3.
3. `testBuildRunsOnTheLineJdkOnly` proves REQ-4.

How the test reads `debian/control`. The file is a list of paragraphs, separated by empty lines. The `Build-Depends` field is read from the first paragraph. A `Depends` field is read from the paragraph that has the line `Package: cassandra` or `Package: cassandra-tools`. The value of a field is the text after the field's name and its colon on the line that starts with them, together with each continuation line that follows it. A continuation line is a line that starts with a space or a tab, as the control file format has it. The test removes the spaces and tabs at the two ends of each of these pieces, leaves out a piece that is then empty, and joins the others with one space.

How the test compares. For REQ-1 it splits the value of `Build-Depends` at each comma, removes the spaces and tabs at the two ends of each part, and keeps the parts that are JDK clauses by term 2. It passes only where exactly one part is kept and that part is equal to the decided text, character for character. For REQ-2 and REQ-3 it compares the whole value of the field with the required text, character for character. For REQ-4 it reads `build.xml` as XML and compares the `value` of the one `property` element whose `name` is `java.supported` with `21`.

Every comparison is with a text that is not empty, so a field, a clause or a property that the test cannot find fails its method and cannot pass it. A file that is missing or cannot be read makes the method fail with the I/O error. No method skips. The test targets of `build.xml` run the test JVM from the root of the tree, where Apache Cassandra's own tests read files by relative path too, for example `UnitConfigOverride.setConfigType`, `test/unit/org/apache/cassandra/config/UnitConfigOverride.java:65`, ChronitonDB chronitondb-6.0 at `07170ccfdb`, the same at the Apache base.

Why a JUnit class. The line also has a set of shell test cases for its build scripts under `.build/sh/test/`. Its workflow runs only for changes under `.build/` and `.github/workflows/`, `.github/workflows/build-scripts.yaml:29` to `:37`, ChronitonDB chronitondb-6.0 at `07170ccfdb`, so a change to `debian/control` alone would not start it. A JUnit class under `test/unit/org/chronitondb/` is the project's place for its own tests: [conventions.md, Where things live](../../process/conventions.md#where-things-live). That row puts a test in the package of the code it tests. This test reads packaging files and tests no Java code, so no such package exists, and this record names the package `org.chronitondb.packaging` for it.

Where the test runs. It runs in the developer's pre-commit test run of the fix, which runs the tests the item adds: [testing.md, When each test runs](../../process/testing.md#when-each-test-runs). After the fix it runs in every run of the line's unit tests, since `ant test` takes every class under `test/unit` whose name ends in `Test`, `build.xml:1952` with `build.xml:74`, ChronitonDB chronitondb-6.0 at `07170ccfdb`. No required check of a pull request runs JUnit classes, as the list in [branching-and-review.md, Required checks](../../process/branching-and-review.md#required-checks) shows, and no workflow of the line runs them. testing.md, When each test runs, names a run of the tests of the changed areas for every pull request, and the line has no such run. So a later change to `debian/control` or `build.xml` meets this test before its merge only where its author runs the class. This fix adds no workflow, as [DEC-178-0003](decisions/DEC-178-0003-one-run-shows-the-package-build.md) decides.

Who commits the test. The developer commits the test in the form this section gives, together with the fix, on the item's code branch, `agent/178-build-the-debian-package-of-the-6-0-line/chronitondb-6.0`, after this record is merged. That is the second part of the exception section 4 states, and the maintainers decided it: [DEC-178-0005](decisions/DEC-178-0005-the-developer-commits-the-test-with-the-fix.md). No commit of the branch holds the test without the fix. So the developer runs the class twice before the commit, once with `debian/control` as the line has it and once with the fix, and gives both results in the description of the code pull request: four tests run and one failed, then four run and none failed. The test and the fix merge together, as [PRINCIPLE-064](../../process/principles.md#principle-064) asks. The change is to a packaging file of Apache Cassandra and repairs a change the project made, so the test is the project's own and sits in the project's test package.

What the test cannot show. It does not show that the decided text is met in the build image: it reads no image file, builds no image and runs no dpkg. The run of REQ-5 shows that, once.

## 7. Compatibility impact

On-disk formats, the wire, the schema, settings and client visible behaviour: does not apply, because the fix changes no code and no file that a node reads or runs.

The Debian packages: the `Depends` fields of the `cassandra` and `cassandra-tools` packages do not change, which REQ-2 and REQ-3 hold, so the built packages install on the same hosts as before and pull in the same Java runtime. `Build-Depends` is a field of the source package. It changes what a build host needs for the dependency check to pass, as section 4 says.

Mixed-version behaviour during a rolling upgrade: does not apply, because nothing a node does changes.

Moving between Apache Cassandra and the project: no step is added or changed.

## 8. Upstream

ChronitonDB code only. The fault is in a change the project made to `debian/control`, and Apache Cassandra does not have it, at the Apache base or now, as section 2 shows. So this is no fix to a defect in Apache Cassandra: there is no Apache JIRA, and nothing is offered to Apache Cassandra. The fix takes back one part of the project's own change, and the planned file list names `debian/control` with the word `stock` because the file is Apache Cassandra's.

The delta entry [One Java version per line](../../delta/java-version-per-line.md) is updated as section 4 says. Its `Bug` field stays none and its `Forwarded` field stays Not needed.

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

1. **The package still does not build in the build image.** The person or the job that runs `.build/docker/build-debian.sh` sees the dpkg error "Unmet build dependencies" again, or a later error of the package build, and gets no package. This happens if the decided text is not met in the image, for example if `openjdk-17-jdk` did not bring `openjdk-17-jdk-headless` there. It also happens if another build dependency is unmet. A third case is outside the changed line: the build image can be neither pulled nor built. `_docker_run.sh` then retries the image build without limit, `.build/docker/_docker_run.sh:111` to `:114`, ChronitonDB chronitondb-6.0 at `07170ccfdb`, so that run does not end by itself. The image file retries its two apt steps without limit as well, `.build/docker/debian-build.docker:39` to `:46`, the same tree, so a build of the image from that file can also fail to end.
2. **The test passes while dpkg would refuse.** The test holds the clause to the decided text and knows nothing of the image. A later change of the image file, such as one that no longer installs the Java 17 and Java 11 packages, leaves the test green while the package build stops as in problem 1.
3. **The clause on the line is not the decided text.** The edit could lose or move an alternative, or a later change could. A tool that installs the build dependencies, such as `apt-get build-dep`, installs the first alternative that the host's package sources offer. With another package first it installs another Java version even where a Java 21 package is on offer, and ant then stops with "Unsupported JDK version used". Without `java21-sdk`, a host whose Java 21 comes from a package of another vendor that provides that name no longer passes the dependency check. Without the Java 17 and Java 11 alternatives the package build stops as in problem 1.
4. **The runtime dependencies change with the edit.** If the edit also changed a `Depends` field, the built package would install on other hosts than today. With a widened JDK clause it would install on a host that has only Java 17 or Java 11, and the node would then be started on a Java version the line does not support.
5. **The build accepts another Java version.** The widened clause lets the dependency check pass on a host with only a Java 17 or Java 11 package. Ant stops such a build while `java.supported` is `21`. If `java.supported` got another value, in `build.xml` or in another place that gives the property a value before `build.xml:48`, the package could be compiled on another Java version than the line runs on, as section 4, item 4 says.
6. **The delta entry says something the files do not.** A reader of the register would then be misled about what the line changes in Apache Cassandra's packaging.

### Test plan

1. Problem 1: no required check and no workflow of the line catches it, since none builds the package. It is checked by the run of REQ-5, as the maintainers decided in [DEC-178-0003](decisions/DEC-178-0003-one-run-shows-the-package-build.md). This record pins that run by its aim and gives no list of steps, and the reviewer judges the evidence, as the maintainers decided: [DEC-178-0012](decisions/DEC-178-0012-the-run-of-the-package-build-is-pinned-by-its-aim.md). A run of `.build/docker/build-debian.sh` counts only where all four of these hold:
   1. The commit. The run builds the commit offered for review. That is the head commit of the code branch each time the developer marks the pull request ready for review or hands it back to the reviewer. Each such commit needs its own run, as [DEC-178-0003](decisions/DEC-178-0003-one-run-shows-the-package-build.md) asks, a merge of the line into the branch included.
   2. The checkout. The run is made in a new checkout of that commit, so that no file an earlier build left in a checkout can stand in for a file of this one. The maven repository of condition 4 is outside the checkout, and this condition does not reach it.
   3. The image. The build image of the run is built for the run from the image file of that commit. Its build reuses no layer of an earlier image build and fetches the base image again, as the maintainers decided: [DEC-178-0013](decisions/DEC-178-0013-the-build-image-of-the-run-is-built-new.md). It is not a build image that an earlier build left on the host, and not a build image that was pulled. The script uses a local image of the name and tag of term 1 where one exists, so an image built that way under that name and tag is the one the run takes.
   4. The shell. The shell of the run has no variable of the build scripts set. Those are the variables that the scripts read from the shell of their caller, apart from `HOME`. `cassandra_dir`, `build_dir` and `m2_dir` are three of them, `.build/docker/_docker_run.sh:32`, `:33` and `:36`, ChronitonDB chronitondb-6.0 at `07170ccfdb`. With `m2_dir` not set the script gives the container the maven repository under the home directory of its caller, `.build/docker/_docker_run.sh:36` and `:145`, ChronitonDB chronitondb-6.0 at `07170ccfdb`, and the run may use it, as the maintainers decided: [DEC-178-0014](decisions/DEC-178-0014-the-run-may-use-the-maven-repository-of-the-host.md). So the run does not show that every dependency of the build can still be downloaded.

   The description of the code pull request gives the commit, the exit status of the script and the names of the `.deb` files in `build`, and says for each of the four how the run met it. The reviewer judges whether that shows them. The pull request is not ready for review before a run that counts by these four has met REQ-5.

   A run that fails. The developer does not change the JDK clause to make a run pass: the decided text changes only by a new decision of the maintainers and a change of this record. Where a run fails or does not end, for a cause in the changed line or outside it, such as a build of the image that fails or keeps retrying, the developer stops it, the pull request stays not ready, and the developer reports the cause to the maintainers with the output of the run. When to stop a run that does not end is the developer's call. The maintainers decide what follows.

   After the fix a later break shows at the next package build. One place is a run of the `debian` step of the Jenkins pipeline that the tree carries, `.jenkins/Jenkinsfile:200`, ChronitonDB chronitondb-6.0 at `07170ccfdb`, where the maintainers run that pipeline.
2. Problem 2: no test catches it, as [DEC-178-0002](decisions/DEC-178-0002-the-test-compares-the-jdk-clause-with-the-decided-text.md) accepts. The run of item 1 shows that the decided text is met in the image at the time of the fix. A later change of the image file that breaks this shows where problem 1 shows: as the dpkg error at the next package build.
3. Problem 3: `DebianControlTest.testBuildDependsHasTheDecidedJdkClause` checks that the one JDK clause of `Build-Depends` is the decided text, with every alternative in its place.
4. Problem 4: `DebianControlTest.testDependsOfTheCassandraPackageStaysAsItIs` and `DebianControlTest.testDependsOfTheToolsPackageStaysAsItIs` check that each `Depends` field has the text REQ-2 and REQ-3 give.
5. Problem 5: `DebianControlTest.testBuildRunsOnTheLineJdkOnly` checks that `java.supported` in `build.xml` is `21`. A later change of that value fails this test, and its record then says what the build dependencies become. The test reads no other place that gives the property a value. So it catches no later commit that sets the property elsewhere in the tree, which only the review of that commit holds, and no value a person sets on a build host. The maintainers decided that the test reads `build.xml` only, [DEC-178-0009](decisions/DEC-178-0009-the-test-reads-build-xml-only.md), and that this holds for every other place, [DEC-178-0010](decisions/DEC-178-0010-the-two-accepted-costs-hold-as-general-rules.md).
6. Problem 6: no test reads the meaning of the entry. The `delta-register` check holds its form, its new Last-Update and its index row, and the reviewer reads its text against the diff of `debian/control`.

## Planned file list

`debian/` is Apache Cassandra's folder. `debian/control` is planned because the fault is in line 6 of that file and the line builds its package from it, as section 4 says. The edit is the JDK clause of that one line. The three files under `docs/index/` are generated pages that list the delta entry with its version. The list does not name the review record of the code pull request, `docs/reviews/178-build-the-debian-package-of-the-6-0-line.md`: [branching-and-review.md, The review record](../../process/branching-and-review.md#the-review-record) asks that file of every pull request of this kind, apart from the planned change, and the generated pages gain its row too.

```
debian/control stock
docs/delta/java-version-per-line.md edit
docs/delta/README.md edit
docs/index/documents.md edit
docs/index/areas.md edit
docs/index/graph.json edit
test/unit/org/chronitondb/packaging/DebianControlTest.java test
```

### Shared with open items

None.

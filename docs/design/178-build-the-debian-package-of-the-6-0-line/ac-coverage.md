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

# Acceptance coverage for #178

Location: next to its fix record, in `docs/design/178-build-the-debian-package-of-the-6-0-line/`. Process: [testing.md](../../process/testing.md).

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Coverage](#coverage)

## Coverage

The fix has no scenarios, so every requirement of the [fix record](fix-record.md) has one row. The terms JDK clause, alternative and JDK package of the build image are defined at the top of the fix record. "Problem n" is item n of the record's Where problems could occur.

The acceptance criteria of the issue. Criterion 1, the package builds in the project's own image, is covered by REQ-7 for the whole build and by REQ-1 for the changed line. Criterion 2, the line still runs on JDK 21 only, is covered by REQ-4 for the installed package and by REQ-6 for the build. Criterion 3, the runtime dependencies stay as they are, is covered by REQ-4 and REQ-5. Problem 1 is covered by REQ-7 and REQ-1, problem 3 by REQ-2 and REQ-3, problem 4 by REQ-4 and REQ-5, and problem 5 by REQ-6. Problems 2 and 6 have no test of their own, for the reasons items 2 and 6 of the record's test plan give.

REQ-7 has no test class. No test that runs on a commit can build the image and run dpkg in it, so REQ-7 is shown by one run of the package build, as item 1 of the record's test plan says. Its row says Excluded for that reason, which the maintainers approve with the record, as [PRINCIPLE-063](../../process/principles.md#principle-063) allows.

| Id | Source | Requirement | Covering scenario | Test | Status |
|---|---|---|---|---|---|
| REQ-1 | acceptance criterion 1 of the issue | The JDK clause of the `Build-Depends` field of `debian/control` MUST have at least one alternative that is a JDK package of the build image. | none | `org.chronitondb.packaging.DebianControlTest.testBuildDependsAcceptsAJdkPackageOfTheBuildImage` | Covered |
| REQ-2 | problem 3 | The JDK clause of the `Build-Depends` field of `debian/control` MUST have `openjdk-21-jdk-headless` as its first alternative. | none | `org.chronitondb.packaging.DebianControlTest.testBuildDependsStillAcceptsTheLineJdkPackage` | Covered |
| REQ-3 | problem 3 | The JDK clause of the `Build-Depends` field of `debian/control` MUST have `java21-sdk` among its alternatives. | none | `org.chronitondb.packaging.DebianControlTest.testBuildDependsStillAcceptsTheLineJdkPackage` | Covered |
| REQ-4 | acceptance criteria 2 and 3 of the issue | The `Depends` field of the `cassandra` package in `debian/control` MUST have the value `openjdk-21-jre-headless \| java21-runtime, adduser, python3 (>= 3.6), procps, ${misc:Depends}`. | none | `org.chronitondb.packaging.DebianControlTest.testDependsOfTheCassandraPackageStaysAsItIs` | Covered |
| REQ-5 | acceptance criterion 3 of the issue | The `Depends` field of the `cassandra-tools` package in `debian/control` MUST have the value `cassandra (= ${binary:Version}), ${misc:Depends}`. | none | `org.chronitondb.packaging.DebianControlTest.testDependsOfTheToolsPackageStaysAsItIs` | Covered |
| REQ-6 | acceptance criterion 2 of the issue | The `java.supported` property that `build.xml` sets MUST have the value `21`. | none | `org.chronitondb.packaging.DebianControlTest.testBuildRunsOnTheLineJdkOnly` | Covered |
| REQ-7 | acceptance criterion 1 of the issue | When `.build/docker/build-debian.sh` runs on a checkout of the line, the package build MUST leave the `.deb` files of the `cassandra` and `cassandra-tools` packages in the build output directory. | none | none | Excluded: no test that runs on a commit can build the image and run dpkg in it. One run of `.build/docker/build-debian.sh` on the code branch shows it, with its result in the code pull request. |

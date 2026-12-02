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

The fix has no scenarios, so every requirement of the [fix record](fix-record.md) has one row. The terms JDK clause and decided text are defined at the top of the fix record. "Problem n" is item n of the record's Where problems could occur.

The acceptance criteria of the issue. Criterion 1, the package builds in the project's own image, is covered by REQ-5 for the build itself and by REQ-1 for the changed line. Criterion 2, the line still runs on JDK 21 only, is covered by REQ-2 for the installed package and by REQ-4 for the value of `java.supported` in `build.xml`. REQ-4 covers no other place that gives the property a value, which the maintainers accepted: [DEC-178-0009](decisions/DEC-178-0009-the-test-reads-build-xml-only.md) and [DEC-178-0010](decisions/DEC-178-0010-the-two-accepted-costs-hold-as-general-rules.md). Criterion 3, the runtime dependencies stay as they are, is covered by REQ-2 and REQ-3. Problem 1 is covered by REQ-5, problem 3 by REQ-1, problem 4 by REQ-2 and REQ-3, and problem 5 by REQ-4 for the value in `build.xml` only, as item 5 of the record's test plan says. Problems 2 and 6 have no test of their own, for the reasons items 2 and 6 of the record's test plan give.

REQ-5 has no test class. No required check and no workflow of the line builds the package, and the maintainers decided that this fix adds none: [DEC-178-0003](decisions/DEC-178-0003-one-run-shows-the-package-build.md). So REQ-5 is shown by one run of the package build, as item 1 of the record's test plan says. Its row says Excluded for that reason, which the maintainers approve with the record, as [PRINCIPLE-063](../../process/principles.md#principle-063) allows.

| Id | Source | Requirement | Covering scenario | Test | Status |
|---|---|---|---|---|---|
| REQ-1 | acceptance criterion 1 of the issue | The `Build-Depends` field of `debian/control` MUST have exactly one JDK clause, the decided text `openjdk-21-jdk-headless \| openjdk-17-jdk-headless \| openjdk-11-jdk-headless \| java21-sdk \| java17-sdk \| java11-sdk`. | none | `org.chronitondb.packaging.DebianControlTest.testBuildDependsHasTheDecidedJdkClause` | Covered |
| REQ-2 | acceptance criteria 2 and 3 of the issue | The `Depends` field of the `cassandra` package in `debian/control` MUST have the value `openjdk-21-jre-headless \| java21-runtime, adduser, python3 (>= 3.6), procps, ${misc:Depends}`. | none | `org.chronitondb.packaging.DebianControlTest.testDependsOfTheCassandraPackageStaysAsItIs` | Covered |
| REQ-3 | acceptance criterion 3 of the issue | The `Depends` field of the `cassandra-tools` package in `debian/control` MUST have the value `cassandra (= ${binary:Version}), ${misc:Depends}`. | none | `org.chronitondb.packaging.DebianControlTest.testDependsOfTheToolsPackageStaysAsItIs` | Covered |
| REQ-4 | acceptance criterion 2 of the issue | The `property` element of `build.xml` whose `name` is `java.supported` MUST have the `value` `21`. | none | `org.chronitondb.packaging.DebianControlTest.testBuildRunsOnTheLineJdkOnly` | Covered |
| REQ-5 | acceptance criterion 1 of the issue | When `.build/docker/build-debian.sh` runs in a checkout of a commit that holds the fix, with a build image built from the image file of that commit, the script MUST end with exit status 0 and leave exactly one `.deb` file of the `cassandra` package and exactly one of the `cassandra-tools` package in the `build` directory of that checkout. | none | none | Excluded: no required check and no workflow of the line builds the package, and this fix adds none. One run of `.build/docker/build-debian.sh` on the commit offered for review shows it, with its result in the code pull request. |

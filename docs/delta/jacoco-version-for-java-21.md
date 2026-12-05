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

# Delta: JaCoCo version that reads Java 21 class files

| Field | Value |
|---|---|
| Title | JaCoCo version that reads Java 21 class files |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Current |
| Version | 1 |
| Author | Developer: chronitondb-agent |
| Approver | The maintainer who merges the pull request |
| References | The Origin, Bug, Bug-ChronitonDB and Pull requests fields below. |

Revision history, one row for each version:

| Version | Date | Change | Decision record |
|---|---|---|---|
| 1 | 2026-12-05 | First version | None |

Full history in git: [commits of this file](https://github.com/chronitonlabs/chronitondb/commits/chronitondb-6.0/docs/delta/jacoco-version-for-java-21.md)

## Contents

- [Header](#header)
- [What](#what)
- [Why](#why)
- [Area](#area)
- [Lines](#lines)

## Header

The fields follow Debian's [DEP-3 patch header convention](https://dep-team.pages.debian.net/deps/dep3/). See [the delta register](README.md#fields).

| Field | Value |
|---|---|
| Description | The 6.0 line builds its coverage report with JaCoCo 0.8.16 in place of 0.8.8. |
| Origin | ChronitonDB. |
| Bug | none |
| Bug-ChronitonDB | [#209](https://github.com/chronitonlabs/chronitondb/issues/209) |
| Forwarded | Not needed. This line builds on Java 21 only, and the library versions of Apache Cassandra's own build are Apache's choice. |
| Added | 2026-12-05 |
| Last-Update | 2026-12-05 |
| Pull requests | `chronitondb-6.0`: this pull request. |

## What

The property `jacoco.version` in `build.xml` is 0.8.16, where Apache Cassandra has 0.8.8. The build resolves the JaCoCo agent and the JaCoCo Ant tasks at that version. JaCoCo is a test tool: no file the line ships changes.

Under the agent at 0.8.16 one class loads with no coverage probes: the generated CQL parser `org.apache.cassandra.cql3.Cql_Parser`. Its static initialiser grows past the JVM's limit on method size once probes are added, so JaCoCo reports `MethodTooLargeException` and leaves the class as it is. The class still loads and parses CQL, and the coverage report shows it as not covered.

## Why

The 6.0 line compiles to Java 21 class files, major version 65. JaCoCo 0.8.8 cannot read them, so `ant jacoco-report` stops with "Unsupported class file major version 65" and the coverage report of a pull request is never written.

JaCoCo reads Java 21 class files from 0.8.11 on, as [CASSANDRA-20041](https://issues.apache.org/jira/browse/CASSANDRA-20041) states for JDK 21. Each JaCoCo release carries its own copy of OW2 ASM, set by the property `asm.version` of its build pom `org.jacoco:org.jacoco.build` on Maven Central: 9.2 in 0.8.8, 9.6 to 9.10.1 in 0.8.11 to 0.8.15, and 9.11.1 in 0.8.16. The National Vulnerability Database lists two faults in the asm-commons classes `AdviceAdapter` and `JSRInlinerAdapter` of OW2 ASM before 9.11, [CVE-2026-110262](https://nvd.nist.gov/vuln/detail/CVE-2026-110262) and [CVE-2026-110270](https://nvd.nist.gov/vuln/detail/CVE-2026-110270), both published 2026-10-14. 0.8.16 is the first JaCoCo release that reads Java 21 and carries an ASM outside that range.

## Area

Build: the JaCoCo version pin in `build.xml`. The coverage agent the tests run with `-Dusejacoco=yes` and the `jacoco-report` target use that version.

## Lines

`chronitondb-6.0`. The 5.0 line builds on Java 17, which JaCoCo 0.8.8 reads, and keeps 0.8.8.

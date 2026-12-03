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

# Delta: JaCoCo that reads Java 21 classes

| Field | Value |
|---|---|
| Title | JaCoCo that reads Java 21 classes |
| Document type | Record (ISO/IEC/IEEE 15289) |
| Status | Current |
| Version | 1 |
| Author | The maintainers |
| Approver | The maintainer who merges the pull request |
| References | The Origin, Bug, Bug-ChronitonDB and Pull requests fields below. |

Revision history, one row for each version:

| Version | Date | Change | Decision record |
|---|---|---|---|
| 1 | 2026-12-02 | First version | None |

Full history in git: [commits of this file](https://github.com/chronitonlabs/chronitondb/commits/chronitondb-6.0/docs/delta/jacoco-for-java-21.md)

Location: `docs/delta/`. Process: [the delta register](README.md).

## Contents

- [Header](#header)
- [What](#what)
- [Why](#why)
- [Area](#area)
- [Lines](#lines)

## Header

The fields follow Debian's [DEP-3 patch header convention](https://dep-team.pages.debian.net/deps/dep3/), adapted to a change ChronitonDB carries on top of Apache Cassandra. Author is in the table above. Added, Pull requests, Status, Area and Lines are the register's own. DEP-3 has no such fields. Dates are written YYYY-MM-DD, as DEP-3 writes them.

| Field | Value |
|---|---|
| Description | The 6.0 line pins JaCoCo 0.8.11, which reads Java 21 class files, so the coverage report works. |
| Origin | ChronitonDB. |
| Bug | none |
| Bug-ChronitonDB | [#190](https://github.com/chronitonlabs/chronitondb/issues/190) |
| Forwarded | Not needed. Apache Cassandra builds the 6.0 branch on Java 11 by default, whose class files JaCoCo 0.8.8 reads. |
| Added | 2026-12-02 |
| Last-Update | 2026-12-02 |
| Pull requests | `chronitondb-6.0`: this pull request. |

## What

The `jacoco.version` property in `build.xml` is 0.8.11 on the 6.0 line, where Apache Cassandra has 0.8.8. The build resolves the JaCoCo agent and Ant tasks from that property. JaCoCo 0.8.11 brings ASM 9.6 for its own use, where 0.8.8 brought ASM 9.2. JaCoCo is a test tool and is not part of any package.

## Why

The 6.0 line builds on Java 21 only, see [One Java version per line](java-version-per-line.md). Java 21 writes class files of major version 65. JaCoCo 0.8.8 uses ASM 9.2, which reads class files up to major version 62, so it cannot instrument the classes and `ant jacoco-report` fails with `Error while creating report`. JaCoCo 0.8.11 reads Java 21 class files. Apache Cassandra pins JaCoCo 0.8.8 in `jacoco.version`, `build.xml:157`, Apache Cassandra cassandra-6.0 at `4a591db44c` and Apache Cassandra trunk at `59b0fcf78c`. Both build on Java 11 by default.

## Area

Build: the `jacoco.version` property in `build.xml`. The entry drops when an import brings an Apache Cassandra JaCoCo that reads Java 21 class files.

## Lines

`chronitondb-6.0` only. The 5.0 line builds on Java 17, whose class files JaCoCo 0.8.8 reads.

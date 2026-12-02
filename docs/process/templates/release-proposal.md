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

# Release: {version}

| Field | Value |
|---|---|
| Title | ChronitonDB {version} |
| Document type | Plan (ISO/IEC/IEEE 15289), release plan, with the verification report the promotion adds |
| Status | Draft, Approved or Superseded |
| Version | {n} |
| Author | Release engineer: {GitHub username} |
| Approver | The maintainer who merges the pull request, once for the proposal and once for the promotion |
| References | {line, the previous release, milestone reports, published security advisories by their CVE} |

Revision history, one row for each version:

| Version | Date | Change | Decision record |
|---|---|---|---|
| 1 | {RFC 3339 date} | First version | {the id of the decision record behind this version, or None} |

Full history in git: [commits of this file]({the address `tools/chronitondb/doclint.py history --write` puts here})

Location: `docs/releases/<version>.md`. Process: [release.md](../release.md).

## Contents

- [1. Version](#1-version)
- [2. Commit](#2-commit)
- [3. What goes in](#3-what-goes-in)
- [4. Defaults](#4-defaults)
- [5. Milestone gates passed](#5-milestone-gates-passed)
- [6. Security fixes due](#6-security-fixes-due)
- [7. Verification results](#7-verification-results)

## 1. Version

{The version, in the form of [release.md](../release.md#version-numbers), for example `edl-cassandra-5.0-3`, and the line it ships on. For a line's first release also its support, `Support: LTS` or `Support: standard` as the maintainers designated it, with the end date for an LTS line. See [release.md](../release.md#support-lifetime).}

## 2. Commit

{The full hash of the commit on the line the candidate is built from. The release candidate tag is signed at this commit, so anything merged later stays out.}

## 3. What goes in

{First the Apache content, as [release.md](../release.md#what-a-release-contains) says, one list item each: `- Apache release: <version>`, the newest Apache Cassandra release the line fully contains, `- Apache commit: <full hash>`, the last Apache commit merged when the line carries Apache branch commits after that release, for each change cherry-picked on top of that release `- CASSANDRA-<n> <full Apache commit hash> <Apache subject>`, and for each commit taken unchanged from another project `- <owner>/<repo> <full commit hash> <original subject>`. Then the commits on the line since the previous release, grouped as features, fixes, performance, security and imports. One line each, with its pull request. Last the way in and the way back, one list item each: `- Way in: <the Apache Cassandra release a cluster moves onto this release from, or none yet>` and `- Way back: <the Apache Cassandra release, or releases, a cluster on this release can move back to, or none yet and the cause>`. There is no way back yet only while the line writes a stored or sent form that no Apache Cassandra release reads yet, and that form came with Apache Cassandra code no Apache Cassandra release has yet. A line whose major version Apache Cassandra has not released yet has no way in from Apache Cassandra, see [PRINCIPLE-003](../principles.md#principle-003). See [release.md](../release.md#moving-back-to-apache-cassandra).}

## 4. Defaults

{Every default that changed since the previous release: a value of the shipped configuration file, a default in the code, or the default of a schema option. One line each, with the fix, security fix or import that changed it. A feature's default does not change within a line, see [PRINCIPLE-018](../principles.md#principle-018). Or "None".}

## 5. Milestone gates passed

{The features whose final milestone gate passed and become switchable in this release, each with its milestone report. Or "None".}

## 6. Security fixes due

{The security fixes this release ships. A public library vulnerability by its CVE and its VEX statement. A fix to ChronitonDB's own code is never named before disclosure: write only that the release carries security fixes, published with their advisories on the release date. Or "None".}

## 7. Verification results

Not verified yet. After the soak the promotion pull request replaces this line with the results: signatures, installs, upgrade and rollback from the previous ChronitonDB release and from Apache Cassandra, the parity suite, and the release outputs (SBOM, OpenVEX statements, release notes and provenance), each with its result and evidence in the table, and the problems reported during the soak with what was done about each.

| Check | Result | Evidence |
|---|---|---|

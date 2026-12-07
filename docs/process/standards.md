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

# Standards

ChronitonDB uses published standards in place of house rules wherever one fits. This page lists each standard and what it governs here. Where a page in this folder and a standard differ, the page says why. The rule is [PRINCIPLE-081](principles.md#principle-081).

## Process and roles

**ISO/IEC/IEEE 12207 (software life cycle processes).** Our roles follow its technical processes. The maintainers decide stakeholder needs, scope and priority. The requirements analyst elicits the requirements of new work from them and writes the requirements brief they confirm. System requirements and architecture definition belong to the architect. Design definition belongs to the designer. Implementation belongs to the developer. Verification belongs to the tester, who makes the tests of a change sufficient and runs them, and to the reviewer. Integration of Apache Cassandra changes belongs to the integrator. Transition, the making of releases, belongs to the release engineer. Validation is done by validation items in each milestone. Project planning is the delivery plan. See [roles.md](roles.md) and [release.md](release.md).

**ISO/IEC/IEEE 14764:2022 (software maintenance).** Every change to released software has one of its five maintenance categories: corrective, preventive, adaptive, perfective or additive. Urgent corrective maintenance has its own path, called emergency here. See [maintenance.md](maintenance.md) and [additive.md](additive.md).

**ISO/IEC/IEEE 16326 (project management plans).** The delivery plan of a feature follows it: milestones, the reason for their order, exit criteria, the release and line each milestone ships in, the limit on parallel work and what triggers a re-plan. See [additive.md](additive.md).

**ISO/IEC/IEEE 15289 (content of life cycle information items).** Every template is based on its 15289 document type and carries the common header: title, document type, status, version, author, approver and references. Each document that can change carries a revision history, one row for each version with the decision record behind it, and a link to its commits in git. See [conventions.md](conventions.md#versions-and-revision-history). The merge that approves a document records its approver. Each template and each document written from it also carries a Contents index of its headings, see [conventions.md](conventions.md#contents-index-of-process-documents). See [templates/](templates/).

## Requirements and architecture

**ISO/IEC/IEEE 29148 (requirements engineering).** Stakeholder requirements come first. The requirements analyst elicits them from the maintainers in rounds of up to three questions and writes them in a requirements brief that a maintainer confirms. Requirements are then written at three levels: feature requirements in the feature spec, acceptance criteria in the plan, and item requirements in the design record. Each requirement is checked against seven qualities: necessary, unambiguous, singular, verifiable, feasible, consistent and traceable. See [roles.md](roles.md#requirements-analyst) and [templates/design-record.md](templates/design-record.md).

**EARS (Easy Approach to Requirements Syntax).** Every requirement uses one of five shapes: ubiquitous, event driven (When), state driven (While), optional feature (Where) and unwanted behaviour (If, then). A requirement that fits none of them is rewritten until it fits one.

**BCP 14 (RFC 2119 and RFC 8174).** Normative text uses the BCP 14 key words in capitals. Each requirement carries exactly one key word. Explanations and examples use plain prose. In a design record or a fix record, and in the other pages of its design directory, every key word that requires something, `MUST`, `SHALL`, `SHOULD`, `REQUIRED` or `RECOMMENDED`, with `NOT` or without, belongs to a requirement of the record that has its row in the coverage file `ac-coverage.md` and a test. The key word stands on that requirement's own line, or on a line that names the requirement by its id, as the prerequisite of a reference page does. The fixed text a record copies from its template, and a key word that is only named, in quotes or in code, state no requirement.

**ISO/IEC/IEEE 42010 and arc42 (architecture description).** The architecture section of a feature spec follows arc42 headings in short form, which give a 42010 conforming description: context and scope, building blocks, runtime behaviour, deployment, cross cutting concepts and decisions. See [templates/feature-spec.md](templates/feature-spec.md).

**ISO/IEC 25010 (product quality model).** The quality requirements of every feature spec and design record are organised by its quality characteristics. Our standing project rules sit under those characteristics as a checklist. See [quality-requirements.md](quality-requirements.md).

**MADR (Markdown Architectural Decision Records).** Decision records are written in MADR format. When one is written is in [the decision records](../decisions/README.md#when-a-record-is-written).

**STRIDE (threat modelling).** Every new entry point in a feature (syntax, settings, commands, files, network) is checked against spoofing, tampering, repudiation, information disclosure, denial of service and elevation of privilege. Each mitigation becomes a feature requirement.

## Testing and review

**ISO/IEC/IEEE 29119 (software testing).** Our test policy and strategy, test plans, test design, test logs and test completion reports use its names and required contents. See [testing.md](testing.md).

**ISO/IEC 20246 (work product reviews).** Code pull requests get an inspection. Design records, fix records, feature specs, plans, delivery plans and milestone reports get a technical review. The review record of a pull request the project's own automation wrote is a file that pull request commits, `docs/reviews/<work>.md`, from [templates/review-record.md](templates/review-record.md), and the reviewer posts one short review per round on the pull request. On any other pull request the verdict's own review comment for the round carries the findings, one row for each finding, and no committed review record is kept. See [branching-and-review.md](branching-and-review.md#the-review-record).

## Security

**ISO/IEC 29147 (vulnerability disclosure) and ISO/IEC 30111 (vulnerability handling).** They govern how we receive a report, verify it, fix it, release the fix and disclose it. See [security.md](security.md).

**CVSS (Common Vulnerability Scoring System).** It gives the severity of each vulnerability. The CVSS version is not defined yet.

**OpenVEX.** Each release states, for each known vulnerability in a shipped component, whether the release is affected, not affected with the reason, fixed, or under investigation.

**SLSA and OpenSSF Scorecard.** With the release pipeline, release artefacts will carry SLSA Build Level 3 provenance through GitHub artifact attestations, and the repository will run OpenSSF Scorecard weekly with public results.

## Open source compliance

**ISO/IEC 5230 (OpenChain licence compliance) and ISO/IEC 18974 (OpenChain security assurance).** Together they form our compliance programme. See [compliance.md](compliance.md).

**ISO/IEC 5962 (SPDX) and ECMA-424 (CycloneDX).** Each release ships its software bill of materials in both formats.

**REUSE.** The FSFE's REUSE specification records the copyright and licence of every file in the repository, checked by `reuse lint`. It is adopted before the first release. See [compliance.md](compliance.md).

**The ASF licence categories.** Every third party dependency is checked against the Apache Software Foundation categories A, B and X before use. They say which licences a work under the Apache License 2.0 may include.

## Code and history

**Conventional Commits.** Every commit subject and pull request title uses its form `type(scope): description`. See [conventions.md](conventions.md).

**Trunk-based development.** Work merges into the lines in small, short lived branches. Unfinished features stay off behind their switch. See [branching-and-review.md](branching-and-review.md).

**Apache Cassandra's code style.** ChronitonDB Java code follows it on each line, as Apache Cassandra's own code does. See [conventions.md](conventions.md#code-style).

**Debian and Red Hat version ordering.** A ChronitonDB release version is the release name, the series and the release number on it, `edl-cassandra-<series>-<n>`, for example `edl-cassandra-5.0-3`. Its package version is `<series>-<n>`, with `~rc<k>` in the package version of a release candidate and `-rc<k>` in its git tag. It is written so that the version comparison of the [Debian Policy Manual](https://www.debian.org/doc/debian-policy/ch-controlfields.html#version) and of rpm orders every release and release candidate correctly. It is not Semantic Versioning. See [release.md](release.md#version-numbers).

**RFC 3339.** Timestamps in our records, evidence, documentation and release notes use RFC 3339. Apache Cassandra's own log format is unchanged.

**Diátaxis.** User and operator documentation is split into tutorials, how-to guides, reference and explanation, one kind per page.

## Community

**Contributor Covenant 2.1.** The code of conduct for every Chroniton Labs project. See [contributing.md](contributing.md#code-of-conduct).

## The relationship with Apache Cassandra

**The Debian and Ubuntu model.** ChronitonDB relates to Apache Cassandra as Ubuntu relates to Debian. Each line takes every Apache Cassandra patch release of its major version in whole. Single fixes can be taken ahead of an Apache release. Every change we carry on top is listed in the delta register, with a header in Debian's DEP-3 patch header format that says whether it went upstream. Fixes to stock code are offered to Apache Cassandra. Security issues that affect Apache Cassandra are coordinated with its security team by the norms Linux distributions use. See [upstream.md](upstream.md).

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

# Releases

This page says when ChronitonDB releases, what a release may contain, how long each line is supported, how a release is tested before it ships, and how versions are numbered. It follows the transition process of ISO/IEC/IEEE 12207 and the release model Ubuntu uses.

The release engineer proposes each release and verifies its candidate. A maintainer approves every release and starts each candidate run. See [roles.md](roles.md#release-engineer).

## Cadence

Each line releases on its own rhythm:

1. A release follows each Apache Cassandra patch release of the line's major version, once it is imported and tested. See [upstream.md](upstream.md).
2. Otherwise, a release ships monthly when our own changes are waiting.
3. Security fixes and urgent fixes are released whenever they are ready, outside both rhythms.

The release engineer's daily check finds each release that is due on a line under these rules. It then opens the release's public issue itself and writes the proposal. The maintainers still decide by merging the proposal and by starting the candidate run.

## Support lifetime

1. The maintainers designate a line as long-term support (LTS) when its first release ships, in the line's plan file (see [Freezes](#freezes)). An LTS line is supported for 5 years from its first ChronitonDB release, whatever Apache Cassandra does with its major version. This follows the default support period of the EU Cyber Resilience Act.
2. A line that is not designated LTS is supported until 12 months after the next line's first release.
3. The support period of each line, whether it is LTS, and for an LTS line its end date, are published with its first release. A line's first release also states the end date of each earlier standard line it ends.
4. After Apache's own end of life for a major version, security fixes and critical fixes are carried back to a supported line from newer Apache Cassandra versions.

Supported versions are listed in the README of the repository.

## What a release may contain

The rules on what is on or off by default are [PRINCIPLE-017](principles.md#principle-017) and [PRINCIPLE-018](principles.md#principle-018).

1. Any release MAY ship changes of every maintenance category but additive: fixes, security fixes, imports from Apache Cassandra, and preventive, adaptive and perfective changes.
2. A release MAY ship a finished feature. Where the feature has a feature switch, the operator sets it as the feature's design says.
3. Within a line, a feature's default MUST NOT change. An upgrade within a line changes what a running cluster does only through a fix, a security fix or an import from Apache Cassandra, each named in the release notes. The rule is [PRINCIPLE-018](principles.md#principle-018).
4. A purely additive feature is on by default: its switch, where it has one, ships on, and an operator turns off what they do not want. The default of a switch is its default in the code and the shipped file states the same value, so an additive feature is on for a cluster the moment it switches from Apache Cassandra, and the release notes say so: [PRINCIPLE-017](principles.md#principle-017). A behaviour-changing feature's default MUST be off on every line. `nodetool version` showing the release version and the git SHA is a difference in what operators see, not a change to what an application sees: it is on by default and is recorded in the delta register and the release notes, see [What nodetool version shows](#what-nodetool-version-shows). That feature ships before each line's first release, `edl-cassandra-5.0-1` and `edl-cassandra-6.0-1`: it blocks a line's first release until it is in. So it is in every release of a line from the first, and no release within a line changes the form of what `nodetool version` shows.
5. A purely additive feature is on by default on every line, also when it is finished after a line's first release. One edge: a feature finished after its line's first release ships off by default on that line when it does work without being asked, such as a background task, a cache it fills or a pool it starts, or when it adds anything nodes share, such as a schema object, a message between nodes or a file that is streamed. Its design says which it is. It is on by default from the next new line.

A feature becomes switchable at its final milestone gate. Before that, its switch refuses to turn on, whatever its default. See [additive.md](additive.md#milestone-gates) and [branching-and-review.md](branching-and-review.md#feature-switches-and-defaults).

## How a release is made

Every release takes two maintainer approvals, and each one is the merge of a pull request, like every approval in this project: the release proposal, before the candidate is built, and the promotion, after the soak and verification. The reviewer reviews both pull requests first.

1. **Proposal.** When a release is due, the release engineer opens its issue and a release proposal pull request that adds `docs/releases/<version>.md` from [the release proposal template](templates/release-proposal.md): the version, the exact commit on the line it is built from, what goes in, from the commits on the line, with the way in and the way back, the defaults that changed, the milestone gates passed and the security fixes due.
2. **First approval.** A maintainer merges the proposal pull request. Nothing is built, tagged or published before that merge.
3. **Release candidate.** A maintainer starts the release workflow by hand when the candidate is wanted, giving the version. Building and testing a candidate is expensive, so a maintainer chooses the moment. The workflow refuses to run unless that version's proposal is merged. The candidate tag is signed at the commit the proposal names, so anything merged later stays out. The pipeline then builds, tests and publishes the release candidate: a GitHub pre-release, and packages in a separate proposed package repository for Debian and Red Hat.
4. **Verification.** The release engineer verifies the candidate: signatures, installs, upgrade and rollback from the previous ChronitonDB release and from Apache Cassandra, the parity suite, and that the release outputs are present and signed: the SBOM in SPDX and CycloneDX, the OpenVEX statements, the release notes and the provenance.
5. **Soak.** The candidate stays in the proposed channel for 7 days.
6. **Second approval and promotion.** If the verification passed and no problem is reported during the soak, the release engineer opens a promotion pull request that fills the verification results section of `docs/releases/<version>.md`. A maintainer merges it, and the candidate is then promoted unchanged to the official release.

The release workflow and the pipeline it starts are not built yet. Steps 3 and 4 say what they MUST do once built.

### Security releases

A security release is prepared in private, after the practice Debian and Ubuntu follow for embargoed security updates:

1. Its proposal names the commit in the security advisory's private fork, not a commit on the public line. The proposal stays private until disclosure. Its review stays private, in the advisory, after disclosure too.
2. Its release candidate is built and verified in private.
3. It skips the soak once it is verified.
4. Its packages publish at the moment of disclosure, together with the advisory, on the date the maintainers set. The fix and its fix record reach the public line at the same time, by a maintainer's merge of the advisory: [security.md](security.md#private-until-disclosure).

Every other release names one commit on the public line. See [security.md](security.md).

## Freezes

1. There is no freeze on a line for its patch releases. The signed release candidate tag is the freeze.
2. A problem found during the soak is fixed on the line. A new candidate is then cut, and the soak starts again.
3. A feature freeze starts 4 weeks before the first release of a new line. After it, only fixes and imports go into that line until its first release.

Each line has a plan file, `docs/releases/<line>-plan.md`, from [the line plan template](templates/line-plan.md). It holds the line's planned first release date, the date its feature freeze starts and whether the maintainers designated it LTS. It changes only by a pull request a maintainer merges. The release engineer and the reviewers read it: the release engineer for the releases that are due and the freeze, the reviewers to hold a feature pull request back during the freeze.

## Version numbers

A ChronitonDB release version is the product's release name, the series and the release number on that series: `edl-cassandra-<series>-<n>`. The series is the major and minor version of the `base.version` that the line's `build.xml` sets, read the same way on every line: `5.0` on `chronitondb-5.0` and `6.0` on `chronitondb-6.0`. `n` starts at 1 on each series, goes up by one with each release on it and is never used twice.

A release version never carries an Apache patch number. A line leads Apache: it can carry Apache fixes taken early and Apache branch commits that no Apache release holds yet. A version such as `edl-cassandra-5.0.10-1` would claim Apache Cassandra 5.0.10 where the release carries more or less than that. The form `edl-cassandra-<series>-<n>` cannot be mistaken for an Apache version.

| Form | Example | Meaning |
|---|---|---|
| `edl-cassandra-<series>-<n>` | `edl-cassandra-5.0-1` | The first ChronitonDB release on the 5.0 series |
| The same, `n` raised by one | `edl-cassandra-5.0-2` | The next release on the 5.0 series |
| Another series, `n` from 1 | `edl-cassandra-6.0-1` | The first ChronitonDB release on the 6.0 series |
| `<series>-<n>` | `5.0-3` | The package version of `edl-cassandra-5.0-3` |
| `<series>-<n>~rc<k>` | `5.0-3~rc1` | The package version of the first release candidate of `edl-cassandra-5.0-3` |
| `<version>-rc<k>` | `edl-cassandra-5.0-3-rc1` | The git tag of that release candidate |

1. `n` goes up by one for every release, whatever it carries: an Apache release import, fixes taken early, security fixes or our own changes.
2. A release candidate cut again after a problem in the soak keeps its version and raises `k`, for example the package version `5.0-3~rc2`.
3. A line taken from Apache's branch before Apache's first release of that major version is numbered the same way. The 6.0 line's first release is `edl-cassandra-6.0-1`, even while Apache's own build file says a development version such as `6.0-alpha3`. The series is the major and minor version of that string. Apache's development version never appears in a ChronitonDB release version.
4. The git tag of a release is the version itself, for example `edl-cassandra-5.0-3`. It cannot clash with Apache's own tags, which start with `cassandra-`. The git tag of a release candidate uses `-rc<k>` in place of `~rc<k>`, since git does not allow `~` in a tag name.
5. Release and release candidate tags are signed with the dedicated ChronitonDB release key, not with a person's key. Its public key is published so users can verify the tags.
6. These versions are not Semantic Versioning, which needs three numbers and reads a hyphen as a pre-release. Package tools and git do not need it.
7. The package version is the release version without its leading `edl-cassandra-`: `<series>-<n>`, and `<series>-<n>~rc<k>` for a release candidate. Debian refuses a package version that does not start with a digit, and a Red Hat Version allows no hyphen.

### How package tools order the versions

Debian and Red Hat package tools order every release and release candidate of a line correctly:

1. Both split the package version at its hyphen. Debian reads `5.0` as the upstream version and `3` as the Debian revision. Red Hat reads `5.0` as the Version and `3` as the Release, since a Red Hat Version allows no hyphen.
2. Both compare runs of digits as numbers, so `5.0-9` comes before `5.0-10`.
3. Both sort `~` before anything, even the end of the version. So `5.0-3~rc1` comes before `5.0-3~rc2`, and both come before `5.0-3`.
4. The release candidate of the next release comes after the current release: `5.0-2` comes before `5.0-3~rc1`.
5. A series' versions come before the next series': `5.0-99` comes before `6.0-1`.

Each of these orders was checked with `dpkg --compare-versions` of dpkg 1.22 on Debian 13 and with rpm's version comparison in rpm 6.0. Red Hat tools sort `~` this way from rpm 4.10. `dpkg-deb` refuses `edl-cassandra-5.0-3` itself as a package version, since it does not start with a digit.

### What a release contains

The release version does not say which Apache content a release carries, so its release notes and its release proposal state it:

1. The newest Apache Cassandra release the line fully contains, for example Apache Cassandra 5.0.9. On a line before Apache's first release of its major version, the newest Apache pre-release of that major version the line contains, for example Apache Cassandra 6.0-alpha2.
2. When the line carries Apache branch commits after that release, the last Apache commit merged, by its full hash.
3. Every change cherry-picked on top of that release: an Apache fix by its Apache JIRA and full Apache commit hash, a change from another project by its source repository and full commit hash, found by the `import(<owner>/<repo>@<12 character hash>)` subject of its import merge commit.
4. Our own changes, from the commits on the line and `NEWS-chronitondb.txt`.

The release engineer takes the first three from the line's git history: the Apache release tags it contains, Apache's branch, and its import commits. See [upstream.md](upstream.md) and [conventions.md](conventions.md#change-logs-and-release-notes).

The release notes and the release proposal also state which Apache Cassandra release, or releases, a cluster on the release can move back to, or that there is none yet and the cause. See [Moving back to Apache Cassandra](#moving-back-to-apache-cassandra). On a line before Apache Cassandra's first release of its major version, the release notes say that the line has no entry point from Apache Cassandra yet, and no path from the previous line.

### The version a running node reports

A running node reports a different string from its release version to other nodes and to drivers, in gossip, `system.local`, `system.peers_v2` and the drivers. This is the node version: `<Apache version>+chronitondb.<feature level>`, for example `5.0.10+chronitondb.1`.

1. Its Apache part is the version in the line's build file, the string stock Apache Cassandra reports for a release build of the same code: `5.0.10` on the 5.0 line today, `6.0-alpha3` on the 6.0 line. The version checks in Apache's code are written against that version. It can differ from the Apache release the release notes name.
2. It exists so that Apache Cassandra and its drivers compare a ChronitonDB node correctly. They read the part after `+` as build information, so `5.0.10+chronitondb.1` compares just after Apache Cassandra 5.0.10 and before 5.0.11. They cannot read the release version `edl-cassandra-5.0-3` as a version at all, since it does not start with a number.
3. It is never shown as the release version. Packages, tags, release notes and our documentation name a release by its release version only.
4. The feature level is a number in the code, raised only when a release changes how nodes work together. A feature that is held back by an automatic gate turns on once every node reports its level, so it needs the ChronitonDB form on every node. The ordinary way to hold a feature back is the operator's switch: [PRINCIPLE-016](principles.md#principle-016).
5. The ChronitonDB form is a behaviour-changing feature with its own switch, off by default. With it off, a node reports the build file's version as stock does, for example `5.0.10`, and the features that need a feature level stay off. Its feature spec sets the switch's name and the driver tests that prove each setting.
6. The switch never changes `nodetool version`. Until the feature of [What nodetool version shows](#what-nodetool-version-shows) ships, `nodetool version` prints Apache's own string, and the node version MUST NOT appear there.
7. This is what a node does once the node version is built. It is not built yet on either line. Until it is, a node reports the build file's version, as stock Apache Cassandra does.

### What nodetool version shows

`nodetool version` shows what is installed: the release version, for example `edl-cassandra-5.0-3`, and the git SHA of the build. It shows no Apache release line.

1. It is a difference in what operators see, where staying as stock is not reasonable: a ChronitonDB node is a different database and binary, and an operator needs to know which release is installed. The difference is recorded in the delta register and the release notes, as [quality-requirements.md](quality-requirements.md#compatibility-with-apache-cassandra) says. See also [What a release may contain](#what-a-release-may-contain).
2. It has a switch, and it is on by default.
3. It is required for a line's first release and blocks that release until it is in. The version and the git SHA it shows are read from the build, never written into the code, and its tests prove both on a built package.
4. The feature is not built yet. Until it is, `nodetool version` prints Apache's output, and the release version of an installed node is `edl-cassandra-` followed by the version of its `chronitondb` package, for example `edl-cassandra-5.0-3` for the package version `5.0-3`.
5. `bin/cassandra -v`, the startup log line `Cassandra version:` and the cqlsh banner stay as they are today. Any change to them is decided in their own feature spec.

## Packaging

ChronitonDB is a fork, so it has its own packaging and its own names, separate from Apache's.

This section says what the package and the node MUST do once built. None of it is built yet on either line: the packaging under `packaging/`, the configuration file `conf/cassandra_chronitondb.yaml`, the project's logging configuration and the start check of the minimum setup. Until they exist, a node runs with Apache Cassandra's own files.

1. The Debian and Red Hat packaging lives in `packaging/debian/` and `packaging/redhat/`, with the tarball script in `packaging/`. The release pipeline builds from them. `packaging/` is a sensitive path: a change to it requests a review from the code owners. The pull request that creates it adds it to `.github/CODEOWNERS`.
2. The package and its service are named `chronitondb`. Its versions follow [Version numbers](#version-numbers), for example `5.0-1`, the package version of `edl-cassandra-5.0-1`.
3. A new install uses the configuration directory `/etc/chronitondb`, the data directory `/var/lib/chronitondb` and the system user `chronitondb`.
4. The package is declared as replacing Apache's `cassandra` package.
5. Apache's `debian/` and `redhat/` folders stay untouched, as the upstream reference.

### The configuration file

1. ChronitonDB ships its own configuration file, `conf/cassandra_chronitondb.yaml`. It starts from Apache's `conf/cassandra_latest.yaml` and carries ChronitonDB's own settings and values. For the settings of the entry condition it ships the values of that file. The rule is [PRINCIPLE-026](principles.md#principle-026).
2. A fresh install gets it as its `cassandra.yaml`, in `/etc/chronitondb`.
3. Apache's `conf/cassandra.yaml` and `conf/cassandra_latest.yaml` stay untouched, as the upstream reference.
4. A node switched from Apache Cassandra keeps the operator's own file.
5. Each line's upgrade runbook states the minimum setup an existing Apache Cassandra cluster MUST reach before it switches. The list is published with the line's first release. The minimum setup is the entry condition of [PRINCIPLE-003](principles.md#principle-003): the latest Apache Cassandra release of the line's major version, with all of that version's own options on, which are the values of Apache's `conf/cassandra_latest.yaml`. A cluster on an older version, or in a compatibility mode for one, reaches that setup on Apache Cassandra first. No older version and no compatibility mode for one is supported. A line whose major version Apache Cassandra has not released yet, such as a 6.0 line before Apache Cassandra 6.0, has no entry point from Apache Cassandra, and its release notes say so. The project owns no path from one major version to the next ahead of Apache Cassandra.
6. A node MUST check the minimum setup at every start. It refuses to start when the setup is not met, and names each unmet setting and the runbook step that sets it.
7. The package also ships its own logging configuration beside Apache's. It names the project's own package at DEBUG, which Apache's file does not. The pull request that adds the file names its path in [Where things live](conventions.md#where-things-live), so that the delta check reads it as a file of the project. The runbook has a step for a node that keeps the operator's file.

Our file MUST hold every setting of Apache's two files, active or commented, or leave one out on a line `# Left out: <setting>: <reason>`. A setting Apache removes is removed from our file too, or flagged on a line `# Apache removed: <setting>`. `tools/chronitondb/doclint.py settings` checks both. No workflow runs it yet. It becomes a check of every pull request once the file exists.

How Apache's configuration changes reach our file is in [upstream.md](upstream.md#configuration-changes). A configuration file that works on one release of a line starts every later release of that line: [PRINCIPLE-083](principles.md#principle-083).

### Switching a node from Apache's package

1. The operator drains and stops the node first, as in any rolling upgrade.
2. On a node with Apache's `cassandra` installation, the `chronitondb` package's install scripts detect it.
3. They copy the configuration to `/etc/chronitondb`.
4. They reuse the existing data directory in place. No data is copied or moved.
5. They report what else on the machine still refers to `cassandra`.

A runbook covers the minimum setup to reach first, the order of nodes, the checks before and after each node, and the rollback to Apache's package.

### Moving back to Apache Cassandra

The rule is [PRINCIPLE-003](principles.md#principle-003).

1. Each release states, in its release notes, which Apache Cassandra release, or releases, a cluster on it can move back to. It says so when there is none yet, and names the cause. There is none yet only while the line writes a stored or sent form that no Apache Cassandra release reads yet, and that form came with Apache Cassandra code no Apache Cassandra release has yet, such as an on-disk version that came with an early import. Nothing the project adds is a reason for none.
2. Moving back follows the steps the release gives. It does not have to be a swap of binaries on untouched files.
3. The steps say what is removed first. For example the project's own keys are removed from the configuration file, since Apache Cassandra refuses to start on a key it does not know.
4. The target is an Apache Cassandra set up as the entry condition says.
5. A step of Apache Cassandra's own that has no way back is named as a prerequisite.
6. The Java version of the line is a prerequisite in both directions: Java 17 on the 5.0 line and Java 21 on the 6.0 line. See [conventions.md](conventions.md#code-style).

## Release outputs

Once it is built, the release pipeline produces, for every release:

1. A git tag signed with the ChronitonDB release key.
2. The binary tarball.
3. Debian and Red Hat packages.
4. The software bill of materials in SPDX and in CycloneDX, published with the release.
5. The OpenVEX file, taken from [chronitonlabs/chronitondb-security-tracker](https://github.com/chronitonlabs/chronitondb-security-tracker) and published with the release. See [security.md](security.md#vex-statements).
6. Release notes, generated from the commits and `NEWS-chronitondb.txt`, naming the Apache content as [What a release contains](#what-a-release-contains) says. See [conventions.md](conventions.md#change-logs-and-release-notes).
7. SLSA Build Level 3 provenance for every artefact, through GitHub artifact attestations, once the release pipeline is built.
8. A verification pass: signatures, installs and upgrade tests.

Anything that installs or releases from a tag verifies its signature first.

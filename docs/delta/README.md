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

# The delta register

This register lists every change ChronitonDB carries on top of Apache Cassandra on its lines: features, fixes to stock code, and build and packaging changes. It works the way Ubuntu tracks its changes against Debian. Anyone can read here what ChronitonDB changes, why, and whether the change has been offered to Apache Cassandra. The rule is [PRINCIPLE-011](../process/principles.md#principle-011).

## Entries

1. Each entry is one Markdown file in this folder, written from [the delta entry template](../process/templates/delta-entry.md).
2. The file name is a short descriptive name. It is the entry's id and does not change. Entries are not numbered.
3. Each entry has a header that follows Debian's [DEP-3 patch header convention](https://dep-team.pages.debian.net/deps/dep3/), adapted to a change ChronitonDB carries on top of Apache Cassandra. Most fields keep their DEP-3 names. Added, Pull requests, Status, Area and Lines are the register's own.

### Fields

1. **Description**: one line saying what we carry. The What and Why sections of the entry are the long description.
2. **Origin**: where the change came from. ChronitonDB, an Apache commit taken whole, a backport of part of an Apache commit, or another fork, with a link to the commit.
3. **Bug**: the Apache JIRA, `CASSANDRA-<n>`, as a link, or none.
4. **Bug-ChronitonDB**: our GitHub issue in this repository, or none. This is the Bug-Vendor field of DEP-3.
5. **Forwarded**: whether the change has gone to Apache Cassandra. Offered, with the Apache JIRA. Declined, with the Apache JIRA and a one line reason. Not needed, with the reason. Offered and Declined both mean DEP-3's forwarded. Not needed is DEP-3's `not-needed`.
6. **Author**: who wrote the entry, and the change when its Origin is ChronitonDB. A change from Apache or another fork keeps its author in its Origin commit. Author sits in the document control table.
7. **Last-Update**: the date of the last change to the entry, written YYYY-MM-DD.
8. **Added**: the date ChronitonDB first carried the change on a line, written YYYY-MM-DD. Ours, not in DEP-3.
9. **Pull requests**: the pull requests that carry the change on each line, with their commits. Ours, not in DEP-3.
10. **Status**: Current or Dropped. It sits in the document control table. Ours, not in DEP-3.
11. **Area**: the part of the tree and the behaviour the change touches. Ours, not in DEP-3.
12. **Lines**: the lines that carry the change. Ours, not in DEP-3.

## Keeping it current

1. Every pull request that changes stock code or stock behaviour adds or updates its entry, with a new Last-Update and its row in the index below. The `delta-register` check enforces it on every pull request, with the checker and the rules taken from the line, and the reviewer reads the entry. The check:
    1. Finds the stock files the pull request adds, changes, deletes or renames: every file outside the paths of [Where things live](../process/conventions.md#where-things-live).
    2. Fails when a stock file changes and no entry is added or updated. An import of a whole Apache release or of Apache's branch, from an `import/cassandra-<...>` branch, brings Apache Cassandra's own code and needs no entry. The branch name counts only for a branch of this repository. The author of a pull request from a fork chooses its branch name, so an import that starts on a fork is pushed to an import branch of this repository by a maintainer, and its pull request is opened from there. A single Apache fix or a commit from another project does need an entry.
    3. Passes without an entry when the pull request description has a line `No delta entry: <reason>`, with a reason of three words or more. The line is for a feature's change that touches only stock log lines and the switch check round them, as item 4 says. The check reads only that the line is there. The reviewer judges it against the change: the change touches nothing of Apache Cassandra's but those log lines and the switch check round them. Any other use of the line is a decision of the maintainers at review, and the reviewer reports it to them as a finding.
    4. Checks every entry the pull request adds or changes: each field of the template in its form, a link to the Origin commit unless the Origin is ChronitonDB, a Last-Update later than on the line, and one row in the index below with the same Area, Lines, Forwarded, Added, Last update and Issue. An entry is never renamed or deleted. A change no longer carried keeps its entry with Status Dropped.
    5. Does not see a change to stock behaviour made only in ChronitonDB's own files. The reviewer looks for it.
2. Every fix to stock code is offered to Apache Cassandra, with an Apache JIRA the maintainers file, or for a security fix through the Apache Cassandra security team until disclosure. Its entry records the offer in Bug and Forwarded. See [upstream.md](../process/upstream.md#offering-changes-upstream).
3. Features are offered to Apache Cassandra only when the maintainers decide, case by case.
4. A log line that differs from stock is not a compatibility concern and is never a finding by itself. A log line that ChronitonDB code adds gets no delta entry. A log line that Apache Cassandra writes changes in two ways only: in an approved fix to a defect in stock, or by a feature whose purpose is to change what Apache Cassandra logs, behind a switch that is off by default. It never changes as a side effect of other work. An approved fix that changes a stock log line has its delta entry as any fix to stock does. It is the only change to a stock log line that gets an entry. A feature's change that touches only stock log lines and the switch check round them gets no entry: the feature's own record tracks it and git shows it, and its pull request description carries the line `No delta entry: <reason>`, with its reason after the colon. Nothing more is asked for the log lines themselves: no list for each line. The rule is [PRINCIPLE-008](../process/principles.md#principle-008).
5. The integrator keeps the register current. Its upstream radar flags entries that Apache Cassandra has since fixed. Those entries are dropped at the next import, and its import record in `docs/imports/` lists them.

See [upstream.md](../process/upstream.md) for how imports and upstreaming work.

## Index

Ordered by area, then by name.

| Entry | Area | Lines | Forwarded | Added | Last update | Issue |
|---|---|---|---|---|---|---|
| [Import order check suppressed for ChronitonDB code](checkstyle-import-order-suppression.md) | Build | 6.0 | Not needed | 2026-10-30 | 2026-11-19 | none |
| [One Java version per line](java-version-per-line.md) | Build and packaging | 5.0, 6.0 | Not needed | 2026-10-30 | 2026-11-04 | none |
| [run-ci accepts this repository](run-ci-accepts-chronitondb.md) | Build scripts | 5.0, 6.0 | Not needed | 2026-10-30 | 2026-11-04 | none |
| [run-ci routes 6.0 versions on the 5.0 line](run-ci-6.0-version-routing.md) | Build scripts | 5.0 | Not needed, Apache has it on 6.0 | 2026-10-30 | 2026-11-04 | none |
| [Upgrade tests run on Java 17](upgrade-tests-on-java-17.md) | Build scripts | sandbox | Not needed | 2026-11-28 | 2026-11-28 | none |
| [Apache GitHub checks run on pull requests to the lines](github-checks-on-pull-requests.md) | Continuous integration | 5.0, 6.0 | Not needed | 2026-10-31 | 2026-11-15 | none |
| [Apache workflow actions pinned to commits](github-actions-pinned.md) | Continuous integration | 5.0, 6.0 | Not needed | 2026-10-30 | 2026-11-04 | none |
| [Apache's pull request template removed](github-pull-request-template-removed.md) | GitHub | 5.0, 6.0 | Not needed | 2026-10-27 | 2026-11-15 | none |
| [Compaction time metrics](compaction-timing.md) | Metrics and compaction | sandbox | Not needed | 2026-12-23 | 2026-12-25 | [#220](https://github.com/chronitonlabs/chronitondb/issues/220) |
| [nodetool command dynamicsnitchscores](dynamic-snitch-scores-command.md) | Tools | sandbox | Not needed | 2026-12-17 | 2026-12-17 | [#221](https://github.com/chronitonlabs/chronitondb/issues/221) |
| [Data directories view in system_views](data-directories-view.md) | Virtual tables | sandbox | Not needed | 2026-12-17 | 2026-12-17 | [#219](https://github.com/chronitonlabs/chronitondb/issues/219) |
| [GC pauses view in system_views](gc-pauses-view.md) | Virtual tables | sandbox | Not needed | 2026-12-31 | 2026-12-31 | [#237](https://github.com/chronitonlabs/chronitondb/issues/237) |
| [JVM garbage collectors view in system_views](jvm-garbage-collectors-view.md) | Virtual tables | sandbox | Not needed | 2026-11-27 | 2026-11-27 | [#172](https://github.com/chronitonlabs/chronitondb/issues/172) |
| [JVM memory pools view in system_views](jvm-memory-pools-view.md) | Virtual tables | sandbox | Not needed | 2026-11-25 | 2026-11-25 | [#161](https://github.com/chronitonlabs/chronitondb/issues/161) |

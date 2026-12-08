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

# DEC-STCHK-0001. The startup checks table lists the checks an operator can switch, each with the state it acts on

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-07 |
| Deciders | The maintainers |
| References | Issue #217, the [design record](../design-record.md), [PRINCIPLE-010](../../../process/principles.md#principle-010), [PRINCIPLE-030](../../../process/principles.md#principle-030), [PRINCIPLE-054](../../../process/principles.md#principle-054), [PRINCIPLE-057](../../../process/principles.md#principle-057), [PRINCIPLE-078](../../../process/principles.md#principle-078), [PRINCIPLE-082](../../../process/principles.md#principle-082) |
| Areas | observability, configuration |
| Supersedes | None |

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Context and problem statement](#context-and-problem-statement)
- [Considered options](#considered-options)
- [Decision outcome](#decision-outcome)
  - [Consequences](#consequences)
- [More information](#more-information)

## Context and problem statement

Issue #217 asks that an operator can see from CQL which startup checks exist on a node and whether each one is enabled. It had to be settled which checks a table of the startup checks lists, and what it shows for each.

What follows was read in ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, in files that the line does not change against its base, Apache Cassandra cassandra-5.0 at `76550e931481`.

1. A node runs 19 startup checks. `StartupChecks.DEFAULT_TESTS`, `src/java/org/apache/cassandra/service/StartupChecks.java:135`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, lists 18, and `CassandraDaemon.CassandraDaemon`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:217`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, adds the file system ownership check at line 220.
2. An operator can switch four of them under `startup_checks` in `cassandra.yaml`. `StartupChecks.StartupCheckType`, `src/java/org/apache/cassandra/service/StartupChecks.java:106`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, names them: `check_filesystem_ownership`, `check_dc`, `check_rack` and `check_data_resurrection`. The other 15 always run, and the line gives them no name that an operator sees.
3. Three start options override the file. `StartupChecks.checkDatacenter`, `src/java/org/apache/cassandra/service/StartupChecks.java:736`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, replaces the value of the file at lines 742 to 747 when the system property `cassandra.ignore_dc` is present. `StartupChecks.checkRack`, `src/java/org/apache/cassandra/service/StartupChecks.java:773`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, does the same for `cassandra.ignore_rack` at lines 779 to 784. `FileSystemOwnershipCheck.isEnabled`, `src/java/org/apache/cassandra/service/FileSystemOwnershipCheck.java:276`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, lets `cassandra.enable_fs_ownership_check` replace it.
4. CQL shows an entry only for a check that the file names. `SettingsTable.getValue`, `src/java/org/apache/cassandra/db/virtual/SettingsTable.java:97`, ChronitonDB chronitondb-sandbox at `b2a7c9e5d527`, prints them as the row `startup_checks` of `system_views.settings`. A check that the file does not name is not in that row, and a start option leaves the row as it was.

The [design record](../design-record.md), section 4, says what Apache Cassandra as it is now shows for the same code.

## Considered options

1. One row for each check that an operator can switch, four today. The column `enabled` shows the state the check acts on, start options counted.
2. One row for every check the node runs, 19 today, the 15 that always run shown as enabled. The column `enabled` as in option 1.
3. The rows of option 1. The column `enabled` shows the value of the file, or the default where the file names none. Start options are not counted.

## Decision outcome

Chosen option: "One row for each check that an operator can switch, with the state the check acts on", because it is the least that never shows a value the node does not act on ([PRINCIPLE-030](../../../process/principles.md#principle-030), [PRINCIPLE-054](../../../process/principles.md#principle-054)). Option 3 shows a check as enabled on a node that skipped it because of a start option. Option 2 needs a name for each of the 15 checks that always run and a way to read the node's list of checks, and the line has neither.

1. The node shows its startup checks in the read only virtual table `system_views.startup_checks`.
2. The table has the partition key `name` of type `text` and the regular column `enabled` of type `boolean`.
3. The table has one row for each check that an operator can switch under `startup_checks` in `cassandra.yaml`. The `name` of a row is the key the check has there: `check_data_resurrection`, `check_dc`, `check_filesystem_ownership` and `check_rack` today.
4. The `enabled` column of a row says whether the check of that row runs its test on the node: the value of the file, or the default of the check where the file gives none, replaced by a start option where the check lets one replace it.
5. The node works the value out at each read and keeps nothing. It asks the code by which the check itself decides, so the table and the check cannot differ ([PRINCIPLE-010](../../../process/principles.md#principle-010)). Two files of the checks are edited for that, with no change to what a check does or logs.
6. A check that always runs has no row. The reference page of the table lists those checks.
7. Each node answers for itself. The feature adds no way to read the checks of another node.

### Consequences

- Good: an operator reads with one statement which of the switchable checks a node acts on, without the node's `cassandra.yaml`, the defaults and the start options.
- Good: a start option that overrides the file shows in the table, so the table never shows a check as enabled that the node skipped.
- Bad: the 15 checks that always run have no row, so the table alone does not answer which checks exist. The reference page lists them.
- Bad: two files of Apache Cassandra's startup checks are edited. A fault in that edit could let a node start in a changed data centre or rack, or stop a start. The design record names the tests that catch it.
- Bad: the project has one more table to build, test and document, and its name and its column names are kept for the whole line once a release ships them ([PRINCIPLE-082](../../../process/principles.md#principle-082)).
- Neutral: the row `startup_checks` of `system_views.settings` stays as it is and still shows the entries of the checks that the file names, with the options of a check that this table does not show.
- Neutral: which checks run, their order and what they log stay as they are.

## More information

- The [design record](../design-record.md): section 1 for the requirements and for how each check decides, section 3 for the edits to the files of Apache Cassandra and section 4 for the code that was read.
- [DEC-STCHK-0002](DEC-STCHK-0002-the-startup-checks-table-has-no-switch.md) for the switch and [DEC-STCHK-0003](DEC-STCHK-0003-the-startup-checks-table-stays-at-normal-risk.md) for the risk.

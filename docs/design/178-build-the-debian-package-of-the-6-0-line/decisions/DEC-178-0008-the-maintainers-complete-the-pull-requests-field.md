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

# DEC-178-0008. The maintainers complete the Pull requests field of the delta entry

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Superseded by DEC-178-0011 |
| Date | 2026-12-02 |
| Deciders | The maintainers |
| References | Issue #178, the [fix record](../fix-record.md), the delta entry [One Java version per line](../../../delta/java-version-per-line.md), [DEC-178-0004](DEC-178-0004-the-5-0-copy-of-the-delta-entry-waits.md), [PRINCIPLE-011](../../../process/principles.md#principle-011) |
| Areas | build-and-test |
| Supersedes | None |

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Context and problem statement](#context-and-problem-statement)
- [Considered options](#considered-options)
- [Decision outcome](#decision-outcome)
  - [Consequences](#consequences)
- [More information](#more-information)

## Context and problem statement

The fix of issue #178 updates the delta entry [One Java version per line](../../../delta/java-version-per-line.md) on the `chronitondb-6.0` line, as [PRINCIPLE-011](../../../process/principles.md#principle-011) asks. The `Pull requests` field of an entry names the pull requests that carry the change, each with its commit on the line, as the template of an entry has it, `docs/process/templates/delta-entry.md:61`, ChronitonDB chronitondb-6.0 at `07170ccfdb`. The pull request of the fix cannot name its own commit on the line, which does not exist before the merge. So the sentence the fix adds to the field says "this pull request".

The question was who puts the number of the pull request and its commit into the field after the merge.

## Considered options

1. The maintainers, in the documentation change they open for the copy of the entry on the `chronitondb-5.0` line, which [DEC-178-0004](DEC-178-0004-the-5-0-copy-of-the-delta-entry-waits.md) names.
2. Nobody. The field keeps the sentence as the fix wrote it.
3. The developer writes the number of the pull request into the field once the draft pull request exists, with no commit.

## Decision outcome

Chosen option: "The maintainers, in the documentation change they open for the copy of the entry on the `chronitondb-5.0` line", because that change is already theirs to open, and one piece of follow-up work then brings the entry into its form on both lines. The line completed an entry the same way before, in commit `2349bbe864` for `docs/delta/checkstyle-import-order-suppression.md`.

1. The fix of issue #178 MUST write the sentence of the `Pull requests` field with the words "this pull request", and MUST NOT name a number or a commit there.

### Consequences

- Good: the item needs no step after its merge, and no second commit to name its own number.
- Bad: from the merge of the fix until the documentation change, the field on the 6.0 line says "this pull request", which names no pull request and no commit to a reader of the file. The field is short of the template's form for that time.

## More information

- The [fix record](../fix-record.md), section 4, Documentation, item 4.
- [DEC-178-0004](DEC-178-0004-the-5-0-copy-of-the-delta-entry-waits.md), the documentation change for the copy on the 5.0 line.

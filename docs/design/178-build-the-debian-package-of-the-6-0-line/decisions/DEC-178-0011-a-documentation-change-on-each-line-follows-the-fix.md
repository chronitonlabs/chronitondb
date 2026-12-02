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

# DEC-178-0011. A documentation change on each line follows the fix

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-02 |
| Deciders | The maintainers |
| References | Issue #178, the [fix record](../fix-record.md), the delta entry [One Java version per line](../../../delta/java-version-per-line.md), [DEC-178-0004](DEC-178-0004-the-5-0-copy-of-the-delta-entry-waits.md), [DEC-178-0008](DEC-178-0008-the-maintainers-complete-the-pull-requests-field.md), [PRINCIPLE-011](../../../process/principles.md#principle-011) |
| Areas | build-and-test |
| Supersedes | DEC-178-0008 |

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Context and problem statement](#context-and-problem-statement)
- [Considered options](#considered-options)
- [Decision outcome](#decision-outcome)
  - [Consequences](#consequences)
- [More information](#more-information)

## Context and problem statement

The fix of issue #178 updates the delta entry [One Java version per line](../../../delta/java-version-per-line.md) on the `chronitondb-6.0` line. The pull request of the fix cannot name its own commit on the line, so the sentence it adds to the `Pull requests` field of the entry says "this pull request". [DEC-178-0008](DEC-178-0008-the-maintainers-complete-the-pull-requests-field.md) decided that the maintainers put the number and the commit into the field, in the documentation change they open for the copy of the entry on the `chronitondb-5.0` line, which [DEC-178-0004](DEC-178-0004-the-5-0-copy-of-the-delta-entry-waits.md) names.

One branch carries one line. A change on the `chronitondb-5.0` line cannot edit the copy of the entry on the `chronitondb-6.0` line, so the change DEC-178-0008 names cannot complete the field of the 6.0 copy.

The question was which lines the documentation change of the maintainers covers.

## Considered options

1. Both lines, with one pull request on each. The one on the 6.0 line names the pull request of the fix and its commit. The one on the 5.0 line brings that copy into line.
2. The 5.0 line only. The field of the 6.0 copy keeps the words "this pull request".

## Decision outcome

Chosen option: "Both lines, with one pull request on each", because only a change on the 6.0 line can complete the entry there, as [PRINCIPLE-011](../../../process/principles.md#principle-011) asks of a delta entry. This record takes the place of DEC-178-0008. It keeps what that record asks of the fix, and it names the line on which the field is completed.

1. The fix of issue #178 MUST write the sentence of the `Pull requests` field with the words "this pull request", and MUST NOT name a number or a commit there.
2. After the merge of the fix, the maintainers open a documentation change on the `chronitondb-6.0` line that names the pull request of the fix and its commit on the line in that field.
3. The maintainers open a documentation change on the `chronitondb-5.0` line that brings the copy of the entry there into line, as [DEC-178-0004](DEC-178-0004-the-5-0-copy-of-the-delta-entry-waits.md) decides.
4. Neither documentation change is part of the fix of issue #178.

### Consequences

- Good: the field of the 6.0 copy reaches the form the entry template gives it.
- Good: the item needs no step after its merge, and no second commit to name its own number.
- Bad: two pull requests follow the fix, one on each line.
- Bad: from the merge of the fix until the documentation change on the 6.0 line, the field there says "this pull request", which names no pull request and no commit to a reader of the file.

## More information

- The [fix record](../fix-record.md), section 4, Documentation, item 4 and the paragraph on the copy of the 5.0 line.
- The line completed an entry the same way before, in commit `2349bbe864` for `docs/delta/checkstyle-import-order-suppression.md`.

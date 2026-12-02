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

# DEC-178-0014. The run may use the maven repository of the host

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-02 |
| Deciders | The maintainers |
| References | Issue #178, the [fix record](../fix-record.md), [DEC-178-0003](DEC-178-0003-one-run-shows-the-package-build.md), [DEC-178-0012](DEC-178-0012-the-run-of-the-package-build-is-pinned-by-its-aim.md), [PRINCIPLE-054](../../../process/principles.md#principle-054) |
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

[DEC-178-0012](DEC-178-0012-the-run-of-the-package-build-is-pinned-by-its-aim.md) decides that the developer's run of the package build is made in a new checkout, rule 2, and in a shell with no variable set by which the build scripts take a tree, a directory or an option from their caller, rule 4.

`_docker_run.sh` gives the container a maven repository of the host. It takes the directory from the variable `m2_dir`, and where that variable is not set it takes `.m2/repository` under the home directory of its caller, `.build/docker/_docker_run.sh:36` and `:145`, ChronitonDB chronitondb-6.0 at `07170ccfdb`. That directory is outside the checkout, so a new checkout does not empty it. It holds the files that earlier builds downloaded.

The question was whether the run may use that repository, and how far rule 4 reaches.

## Considered options

1. Yes. The run uses the maven repository the script takes by default. Rule 4 covers the variables that the build scripts read from the shell of their caller, and not `HOME`.
2. No. The run points the script at an empty maven repository, and rule 4 excepts that one variable.

## Decision outcome

Chosen option: "Yes", because the fix changes the dependency check of dpkg only, and a run that downloads every dependency again can fail for a cause outside the fix. It is the least to keep right, as [PRINCIPLE-054](../../../process/principles.md#principle-054) asks. The fix is the same under both options.

1. The run MAY use the maven repository that `_docker_run.sh` takes where `m2_dir` is not set.
2. Rule 4 of [DEC-178-0012](DEC-178-0012-the-run-of-the-package-build-is-pinned-by-its-aim.md) covers the variables that the build scripts read from the shell of their caller, apart from `HOME`. `m2_dir` is one of them and stays unset.
3. Rule 2 of [DEC-178-0012](DEC-178-0012-the-run-of-the-package-build-is-pinned-by-its-aim.md) is about the files of the checkout. The maven repository of rule 1 is outside it.

### Consequences

- Good: the run tests the fix and not the downloads of the build.
- Bad: the run does not show that every dependency of the build can still be downloaded. A dependency that is gone from its source goes unseen where the repository of the host still holds it.

## More information

- The [fix record](../fix-record.md), item 1 of the test plan, conditions 2 and 4.
- [DEC-178-0012](DEC-178-0012-the-run-of-the-package-build-is-pinned-by-its-aim.md), whose rules 2 and 4 this record reads.

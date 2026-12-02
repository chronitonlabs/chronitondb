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

# DEC-178-0012. The run of the package build is pinned by its aim

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-02 |
| Deciders | The maintainers |
| References | Issue #178, the [fix record](../fix-record.md), [DEC-178-0003](DEC-178-0003-one-run-shows-the-package-build.md), [PRINCIPLE-054](../../../process/principles.md#principle-054) |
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

[DEC-178-0003](DEC-178-0003-one-run-shows-the-package-build.md) decides that one run of `.build/docker/build-debian.sh` by the developer shows that the package builds with the fix of issue #178. The fix record has to say what makes such a run count. A run can pass for a reason other than the fix: files of an earlier build stand in for this one's, the script uses a build image that an earlier build left or that it pulled, or a variable of the developer's shell changes what the script builds. `_docker_run.sh` takes the tree, the output directory and options for ant from its caller's shell where they are set, `.build/docker/_docker_run.sh:32`, `:33` and `:138`, ChronitonDB chronitondb-6.0 at `07170ccfdb`.

A list of steps for the run cannot name every such way.

The question was how the fix record pins the run.

## Considered options

1. By its aim. The record says what the run must be, the pull request says how each point was met, and the reviewer judges that evidence.
2. By a full list of steps that the developer follows.

## Decision outcome

Chosen option: "By its aim", because the aim has no list of steps in which one can be missing, which is the least to keep right, as [PRINCIPLE-054](../../../process/principles.md#principle-054) asks. The fix and the build in the project's build image are the same under both options.

1. The run MUST build the commit offered for review.
2. The run MUST be made in a new checkout of that commit.
3. The build image of the run MUST be built from the image file of that commit.
4. The shell of the run MUST NOT have a variable set by which the build scripts take a tree, a directory or an option from their caller.
5. The description of the code pull request MUST say how the run met each of the four.
6. The fix record MUST NOT give a list of steps for the run.

### Consequences

- Good: the record has no step list that a later change of the build scripts makes wrong.
- Bad: whether a run counts rests on the reviewer's judgement of what the pull request says, more than under a list of steps.

## More information

- The [fix record](../fix-record.md), item 1 of the test plan.
- [DEC-178-0003](DEC-178-0003-one-run-shows-the-package-build.md), which decides that one run shows the package build.

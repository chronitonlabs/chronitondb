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

# DEC-178-0013. The build image of the run is built new

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-02 |
| Deciders | The maintainers |
| References | Issue #178, the [fix record](../fix-record.md), [DEC-178-0003](DEC-178-0003-one-run-shows-the-package-build.md), [DEC-178-0012](DEC-178-0012-the-run-of-the-package-build-is-pinned-by-its-aim.md) |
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

[DEC-178-0012](DEC-178-0012-the-run-of-the-package-build-is-pinned-by-its-aim.md) decides, in its rule 3, that the build image of the developer's run of the package build is built from the image file of the commit offered for review. Those words leave one thing open. An image build can take layers that an earlier build left on the host, and a base image the host already holds. The Java 17 and Java 11 packages of such an image are then the ones Debian offered on an earlier day, and the run does not show that the packages Debian offers on the day of the run meet the JDK clause.

`_docker_run.sh` uses a local image of the expected name where one exists, then tries to pull one, and builds one only where both fail, `.build/docker/_docker_run.sh:106` to `:111`, ChronitonDB chronitondb-6.0 at `07170ccfdb`.

The question was what the build image of the run must be.

## Considered options

1. Built new for the run from the image file of the commit: no layer of an earlier build is reused, and the base image is fetched again.
2. Built from the image file of the commit, where the build may reuse layers of an earlier build.
3. Whatever image the script takes: a local one, a pulled one, or one it builds.

## Decision outcome

Chosen option: "Built new for the run", because only that run shows that the packages Debian offers on the day of the run meet the JDK clause, and because its words read one way. It keeps rule 3 of [DEC-178-0012](DEC-178-0012-the-run-of-the-package-build-is-pinned-by-its-aim.md) and adds to it. Option 3 departs from that rule. The fix is the same under every option.

1. The build image of the run MUST be built for the run from the image file of the commit offered for review.
2. The build of that image MUST NOT reuse a layer of an earlier image build.
3. The build of that image MUST fetch the base image again.
4. Where the build of that image fails or does not end, the pull request of the fix stays not ready for review, and the maintainers decide what follows.

### Consequences

- Good: the run shows the build in an image whose packages are those of the day of the run.
- Bad: a failed image build holds the pull request for a cause outside the changed line, such as an error of a package mirror.
- Bad: the run takes longer than one that reuses layers.

## More information

- The [fix record](../fix-record.md), item 1 of the test plan, condition 3.
- [DEC-178-0012](DEC-178-0012-the-run-of-the-package-build-is-pinned-by-its-aim.md), whose rule 3 this record adds to.

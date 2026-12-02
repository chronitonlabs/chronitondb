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

# DEC-178-0003. One run shows the package build

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-01 |
| Deciders | The maintainers |
| References | Issue #178, the [fix record](../fix-record.md), [DEC-178-0002](DEC-178-0002-the-test-compares-the-jdk-clause-with-the-decided-text.md), [PRINCIPLE-064](../../../process/principles.md#principle-064) |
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

The fault of issue #178 is that the Debian package of the `chronitondb-6.0` line does not build in the build image. The JUnit class of the fix reads `debian/control` and runs no package build, as [DEC-178-0002](DEC-178-0002-the-test-compares-the-jdk-clause-with-the-decided-text.md) decides. No required check and no workflow of the line builds the package. The tree carries Apache Cassandra's Jenkins pipeline, whose `debian` step runs `build-debian.sh`, `.jenkins/Jenkinsfile:200`, ChronitonDB chronitondb-6.0 at `07170ccfdb`. The process pages name no run of that pipeline for a pull request.

The question was how the fix shows that the package builds.

## Considered options

1. The developer runs `.build/docker/build-debian.sh` once on the code branch, with the fix, and writes the result in the description of the code pull request.
2. A new workflow builds the package on every pull request that changes a file under `debian/` or `.build/docker/`.
3. A run of the `debian` step of the Jenkins pipeline on the code branch shows the build.

## Decision outcome

Chosen option: "The developer runs `.build/docker/build-debian.sh` once on the code branch", because it shows the package build inside this item, which changes one line of one file. A workflow that builds the package is work of its own and is not part of this fix. A run of the Jenkins pipeline needs a Jenkins that runs it for the line, which the tree does not show.

1. The code pull request of the fix MUST NOT be marked ready for review before a run of `.build/docker/build-debian.sh` on the commit offered for review has built the `.deb` files of the `cassandra` and `cassandra-tools` packages.
2. The description of the code pull request MUST give the result of that run.
3. The fix MUST NOT add or change a workflow.

### Consequences

- Good: the fix stays one line of one file, with its test and its delta entry.
- Bad: the package build is shown for the commit that is reviewed and not again by this item. A later break shows at the next package build, for example in a run of the Jenkins pipeline where the maintainers run it.
- Bad: no test reproduces the fault itself, so the fix record carries an exception to [PRINCIPLE-064](../../../process/principles.md#principle-064).

## More information

- The [fix record](../fix-record.md), section 4 for the exception, section 5 for the requirement and the test plan for what the developer does where the run cannot finish.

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
| References | Issue #178, the [fix record](../fix-record.md), [DEC-178-0003](DEC-178-0003-one-run-shows-the-package-build.md), [DEC-178-0012](DEC-178-0012-the-run-of-the-package-build-is-pinned-by-its-aim.md), [DEC-178-0013](DEC-178-0013-the-build-image-of-the-run-is-built-new.md), [PRINCIPLE-054](../../../process/principles.md#principle-054) |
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

The build of the image downloads too. The image file runs `_prepopulate_maven_deps.sh`, `.build/docker/debian-build.docker:102`. That script clones Apache Cassandra, `.build/docker/_prepopulate_maven_deps.sh:58`, and downloads the dependencies of each of its branches from 5.0 on into a maven repository inside the image, `.build/docker/_prepopulate_maven_deps.sh:51`. At each run `_docker_run.sh` calls `_create_user.sh` in the container, `.build/docker/_docker_run.sh:151`, and that script copies the repository of the image into the one the container got from the host, `.build/docker/_create_user.sh:56`. All four are read in ChronitonDB chronitondb-6.0 at `07170ccfdb`. The Apache base, Apache Cassandra cassandra-6.0 at `eba013ddaf`, has the same four files, and so has Apache now, Apache Cassandra cassandra-6.0 at `37fe850cec` and Apache Cassandra trunk at `4f9c25b384`.

So a run in an image that is built new, as [DEC-178-0013](DEC-178-0013-the-build-image-of-the-run-is-built-new.md) decides, depends on downloads under both options below: the clone of Apache Cassandra and the dependencies of its branches, at the build of the image. The options differ in what the build of the package downloads after that.

The question was whether the run may use that repository, and how far rule 4 reaches.

## Considered options

1. Yes. The run uses the maven repository the script takes by default, with the repository of the image copied into it. Rule 4 covers the variables that the build scripts read from the shell of their caller, and not `HOME`.
2. No. The run points the script at an empty maven repository, and rule 4 excepts that one variable. The repository of the image is copied into it, and the build of the package downloads what is then still missing.

## Decision outcome

Chosen option: "Yes", because the fix changes the dependency check of dpkg only, and an empty repository adds downloads of the build of the package to the downloads of the build of the image, each of which can fail for a cause outside the fix. It is the least to keep right, as [PRINCIPLE-054](../../../process/principles.md#principle-054) asks. The fix is the same under both options. The maintainers kept this choice with the downloads of the build of the image known.

1. The run MAY use the maven repository that `_docker_run.sh` takes where `m2_dir` is not set.
2. Rule 4 of [DEC-178-0012](DEC-178-0012-the-run-of-the-package-build-is-pinned-by-its-aim.md) covers the variables that the build scripts read from the shell of their caller, apart from `HOME`. `m2_dir` is one of them and stays unset.
3. Rule 2 of [DEC-178-0012](DEC-178-0012-the-run-of-the-package-build-is-pinned-by-its-aim.md) is about the files of the checkout. The maven repository of rule 1 is outside it.

### Consequences

- Good: the run adds no download of the build of the package to the downloads of the build of the image. The gain is smaller than it would be with an image that downloads nothing.
- Bad: the run does not show that every dependency of the build can still be downloaded. A dependency that is gone from its source goes unseen where the repository of the host still holds it.

## More information

- The [fix record](../fix-record.md), item 1 of the test plan, conditions 2 and 4.
- [DEC-178-0012](DEC-178-0012-the-run-of-the-package-build-is-pinned-by-its-aim.md), whose rules 2 and 4 this record reads.
- [DEC-178-0013](DEC-178-0013-the-build-image-of-the-run-is-built-new.md), by which the image of the run is built new, so that its build downloads at each run.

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

# Classification of work

Every change is classified on two axes, risk and size, and the approach to it follows the class: how deep its documents go, which sections they fill in full, which checks and reviews it gets, and which approval steps it passes. The maintenance category, the kind label of [README.md](README.md#pick-the-path-for-a-change), stays a separate third axis. A corrective fix and a new feature can each be of any class.

The words come from Apache Cassandra's own JIRA fields, so a finding here maps onto an Apache ticket in the same terms. The ideas of a risk section and of a release critical finding come from Ubuntu and Debian, the model this project follows as a downstream distribution.

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Risk

The risk of a change is the worst Bug Category it could cause if it were wrong, recorded with a Severity, as Apache Cassandra's JIRA records a bug. The rule is [PRINCIPLE-069](principles.md#principle-069).

| Bug Category | What it covers | Risk |
|---|---|---|
| Correctness | Unrecoverable corruption or loss, recoverable corruption or loss, a transient incorrect response, a consistency fault, a fault in an API or its semantics or implementation | Critical |
| Correctness | A test failure, where only a test is wrong | Low |
| Availability | A cluster crash, a process crash, a node or service unavailable | Critical |
| Availability | A response crash | Normal |
| Degradation | Performance, resource management, a slow use case, another exception with no other effect | Normal |
| Security | Remote code execution, privilege escalation, information leakage, denial of service | Critical |
| Packaging | How the software is built, packaged and installed, the source or the package distribution | Low |
| Documentation | What the documentation says | Low |
| Code | A bug whose impact is unclear | Critical until the author names the category the change could cause, as anything unknown counts as its strictest value |

The table gives each category the level it takes by the definitions below. The worst row the change could cause decides. The three levels are Cassandra's Severity values:

| Risk | When | Label |
|---|---|---|
| Critical | The change could cause corruption or loss, wrong results, an inconsistency, a cluster or process crash, a node or service unavailable, or a security breach, a denial of service included | `risk:critical` |
| Normal | The change could cause a degradation or a response crash, or it changes a public interface or stock behaviour | `risk:normal` |
| Low | The worst the change could cause is a wrong document, a wrong package or a failing test, and nothing a running node does can change. This is usually documentation, packaging or tests only. A change to source that claims no behaviour change is Low only when its tests show the behaviour is the same | `risk:low` |

### The floor

A change that touches a public interface or stock behaviour is at least Normal, whatever its worst Bug Category: [PRINCIPLE-070](principles.md#principle-070). The public interfaces are the areas of compatibility that Apache Cassandra's [Cassandra Enhancement Proposals](https://cwiki.apache.org/confluence/spaces/CASSANDRA/pages/95652201/Cassandra+Enhancement+Proposals+CEP) page lists under Compatibility Concerns, quoted as the page writes them:

1. native protocol (and CQL)
2. gossip and the messaging service
3. pluggable components (SPIs) like authorisation, triggers, …
4. commitlog, hintlog, cache files
5. sstables components
6. configuration
7. jmx mbeans (including metrics)
8. monitoring
9. client tool classes
10. command line tools and arguments
11. operational routines

ChronitonDB adds one area the page does not name: virtual tables. The page's list ends with an ellipsis, so it is open, but ChronitonDB's list is closed: a new area is a change to this page.

The Touches row names a public interface with its area in brackets, such as public interface (configuration) or public interface (gossip). Stock behaviour is anything stock Apache Cassandra already does that an application or an operator sees. For an application that is results, errors, warnings and the bytes on the wire, the list that defines a behaviour-changing feature in [branching-and-review.md](branching-and-review.md#feature-switches-and-defaults). The performance of existing operations is not on that list and has its own rule: [PRINCIPLE-052](principles.md#principle-052). For an operator it is metrics, nodetool output, JMX and the log lines Apache Cassandra itself writes. A change to what an operator sees does not by itself make a feature behaviour-changing: it stays as stock where that is reasonable, and a difference is recorded in the delta register and the release notes, as [quality-requirements.md](quality-requirements.md#compatibility-with-apache-cassandra) says. A metric is also a public interface, area 7 of the list above. A log line that differs from stock is not a compatibility concern and is never a finding by itself. A log line that ChronitonDB code adds touches neither a public interface nor stock behaviour, and gets no delta entry. A log line that Apache Cassandra writes changes in two ways only: in an approved fix to a defect in stock, or by a feature whose purpose is to change what Apache Cassandra logs, behind a switch that is off by default. It never changes as a side effect of other work. An approved fix that changes a stock log line has its delta entry as any fix to stock does. It is the only change to a stock log line that gets an entry. A feature's change that touches only stock log lines and the switch check round them gets no entry: the feature's own record tracks it and git shows it, and its pull request description carries the line `No delta entry: <reason>`, with its reason after the colon. Nothing more is asked for the log lines themselves. The rule on log lines is [PRINCIPLE-008](principles.md#principle-008).

A change to a file that guards the process is never Low either: it is at least Normal. These files are the CI workflows and scripts (`.github/`, `.build/`, `.circleci/`, `.jenkins/`), the build file `build.xml`, the test configuration under `test/conf/`, the project's checkers under `tools/chronitondb/`, the process pages and templates under `docs/process/`, and the instructions for contributors' tools: `.claude/`, `.mcp.json` and any `AGENTS.md`, `CLAUDE.md`, `CLAUDE.local.md` or `GEMINI.md`, at any depth and in any case of letters. The `instruction-files` check refuses such a file anywhere in the tree, so the only change to one on a line is its removal.

### The Critical floor

Work that touches one of these areas is risk Critical, whatever else its class would be:

1. Authentication, authorisation, encryption and audit logging.
2. The decoding of bytes from the network.
3. The node's data on disk, as [PRINCIPLE-071](principles.md#principle-071) lists it.
4. Repair.
5. Streaming, as [PRINCIPLE-071](principles.md#principle-071) says what it covers.
6. Compaction.
7. Consensus and transaction correctness, as [PRINCIPLE-071](principles.md#principle-071) says what it covers.

The list is closed: a new area is a change to this page and to [PRINCIPLE-071](principles.md#principle-071), which the maintainers decide.

The Critical floor is about what code does, not who wrote it or where it lives. A ChronitonDB class that reads or writes the node's data files, or takes part in flush, compaction, streaming, repair or consensus, or in any other area of this floor, is on the floor as a change to the Apache Cassandra code of that area is. The Touches row says so with the phrases on-disk files, flush, compaction, streaming, repair and consensus, and the reviewer checks the row against what the code does.

The maintainers MAY say that a given change is not Critical: in answer to the class and scope question before drafting, or, when the floor first fires on a pull request, in answer to the floor question there. The floor fires when a pull request whose risk is below Critical is found to touch an area of this floor, and the floor question asks the maintainers whether to raise the risk or keep it. Where the Touches row names an area of this floor and the risk is lower, the reason in the Risk row names that answer of the maintainers. See [Stages and approvals](#stages-and-approvals). The rule of this floor, with its edge for an import from Apache Cassandra, is [PRINCIPLE-071](principles.md#principle-071).

### The paths of the floor

The tier of a change is read from this table: a change that touches a file on these paths takes the full path. See [branching-and-review.md](branching-and-review.md#two-tiers). The table is the same on every line. A path that is not on a line, such as a directory that only a later major version of Apache Cassandra has, matches no file there. A path that ends in `/` is a directory and covers every file under it. A path with `*` is a pattern, and `*` matches any characters, `/` among them. Any other path is one file. A submodule is one path, such as `modules/accord`, and a change to the commit it points to touches that path. The table does not narrow the floor, which is about what code does. Code of the project that takes part in an area of the floor outside these paths is on the floor all the same. The program cannot see that, so the reviewer reports it and a maintainer raises the change to the full path. A change to this table is a change to this page, which the maintainers decide.

| Path | Area of the floor |
|---|---|
| `src/java/org/apache/cassandra/auth/` | Authentication and authorisation |
| `src/java/org/apache/cassandra/service/ClientState.java` | Authentication and authorisation |
| `src/java/org/apache/cassandra/security/` | Encryption |
| `src/java/org/apache/cassandra/audit/` | Audit logging |
| `src/java/org/apache/cassandra/transport/` | Decoding of bytes from the network |
| `src/java/org/apache/cassandra/net/` | Decoding of bytes from the network |
| `src/java/org/apache/cassandra/gms/` | Decoding of bytes from the network |
| `src/java/org/apache/cassandra/io/` | Data on disk |
| `src/java/org/apache/cassandra/db/commitlog/` | Data on disk |
| `src/java/org/apache/cassandra/db/lifecycle/` | Data on disk |
| `src/java/org/apache/cassandra/db/memtable/` | Data on disk |
| `src/java/org/apache/cassandra/db/rows/` | Data on disk |
| `src/java/org/apache/cassandra/hints/` | Data on disk |
| `src/java/org/apache/cassandra/cache/` | Data on disk |
| `src/java/org/apache/cassandra/index/sai/disk/` | Data on disk |
| `src/java/org/apache/cassandra/index/sasi/disk/` | Data on disk |
| `src/java/org/apache/cassandra/repair/` | Repair |
| `src/java/org/apache/cassandra/db/repair/` | Repair |
| `src/java/org/apache/cassandra/service/ActiveRepairService.java` | Repair |
| `src/java/org/apache/cassandra/streaming/` | Streaming |
| `src/java/org/apache/cassandra/db/streaming/` | Streaming |
| `src/java/org/apache/cassandra/db/compaction/` | Compaction |
| `src/java/org/chronitondb/auth/` | Authentication and authorisation |
| `src/java/org/chronitondb/*/auth/*` | Authentication and authorisation |
| `src/java/org/chronitondb/net/` | Decoding of bytes from the network |
| `src/java/org/chronitondb/*/net/*` | Decoding of bytes from the network |
| `src/java/org/apache/cassandra/cql3/statements/Auth*Statement.java` | Authentication and authorisation |
| `src/java/org/apache/cassandra/cql3/statements/*Role*Statement.java` | Authentication and authorisation |
| `src/java/org/apache/cassandra/cql3/statements/*Permission*Statement.java` | Authentication and authorisation |
| `src/java/org/apache/cassandra/cql3/statements/*Identity*Statement.java` | Authentication and authorisation |
| `src/java/org/apache/cassandra/cql3/statements/ListUsersStatement.java` | Authentication and authorisation |
| `src/java/org/apache/cassandra/cql3/functions/UDFByteCodeVerifier.java` | Authentication and authorisation |
| `src/java/org/apache/cassandra/cql3/functions/UDFunction.java` | Authentication and authorisation |
| `src/java/org/apache/cassandra/cql3/functions/JavaBasedUDFunction.java` | Authentication and authorisation |
| `src/java/org/apache/cassandra/cql3/functions/UDFExecutorService.java` | Authentication and authorisation |
| `src/java/org/apache/cassandra/config/EncryptionOptions.java` | Encryption |
| `src/java/org/apache/cassandra/utils/binlog/` | Audit logging |
| `src/java/org/apache/cassandra/db/Mutation.java` | Decoding of bytes from the network |
| `src/java/org/apache/cassandra/db/partitions/` | Data on disk |
| `src/java/org/apache/cassandra/db/SerializationHeader.java` | Data on disk |
| `src/java/org/apache/cassandra/service/CacheService.java` | Data on disk |
| `src/java/org/apache/cassandra/utils/BloomFilterSerializer.java` | Data on disk |
| `src/java/org/apache/cassandra/utils/obs/` | Data on disk |
| `src/java/org/apache/cassandra/utils/MerkleTree.java` | Repair |
| `src/java/org/apache/cassandra/utils/MerkleTrees.java` | Repair |
| `src/java/org/apache/cassandra/service/paxos/cleanup/` | Repair |
| `src/java/org/apache/cassandra/dht/RangeStreamer.java` | Streaming |
| `src/java/org/apache/cassandra/dht/BootStrapper.java` | Streaming |
| `src/java/org/apache/cassandra/tcm/` | Decoding of bytes from the network |
| `src/java/org/apache/cassandra/service/accord/` | Decoding of bytes from the network |
| `src/java/org/apache/cassandra/journal/` | Data on disk |
| `src/java/org/apache/cassandra/index/accord/` | Data on disk |
| `src/java/org/apache/cassandra/db/compression/` | Data on disk |
| `src/java/org/apache/cassandra/service/consensus/migration/` | Repair |
| `modules/accord` | Consensus and transaction correctness |
| `src/java/org/apache/cassandra/service/paxos/` | Consensus and transaction correctness |
| `src/java/org/apache/cassandra/service/CASRequest.java` | Consensus and transaction correctness |
| `src/java/org/apache/cassandra/cql3/statements/CQL3CasRequest.java` | Consensus and transaction correctness |

### Where problems could occur

Every feature spec, fix record, short record, design record that is not covered by its feature spec, and pull request body of Low risk work carries a section "Where problems could occur" with its test plan, after the section of the same name in Ubuntu's stable release update template. It says where the change could go wrong if a part of it is wrong, worst case first: what a user or operator would see, on which request path, and from which part of the change. It is never "None" or "Low", and never an argument that the change is safe. The test plan names, for each problem, the test that would catch it, or why no test can and how it is watched instead. The rule is [PRINCIPLE-072](principles.md#principle-072).

### Release critical findings

A review finding at the top severity, a blocker, blocks the merge of its pull request and any release that would carry the change, until it is fixed. This is Debian's release critical idea: severities critical, grave and serious keep a package out of a release until fixed.

## Size

The size of a change is Cassandra's JIRA Complexity, plus its reach.

| Complexity | When | Label |
|---|---|---|
| Low Hanging Fruit | Trivial, no dependencies, local, open to new contributors | `size:low-hanging-fruit` |
| Normal | Unremarkable, the default | `size:normal` |
| Challenging | Local, but it needs careful analysis to understand | `size:challenging` |
| Byzantine | It affects many components and needs careful analysis to understand | `size:byzantine` |

| Reach | When | Label |
|---|---|---|
| One area | The change stays in one area of the code, one package group or one stock subsystem | `reach:one-area` |
| Cross-cutting | The change spans several areas and needs coordination between them | `reach:cross-cutting` |

Reach follows Debian, which separates a single upload from a transition that moves many packages together, and Fedora, which separates a Self-Contained change from a System-Wide one. Complexity sets the depth of the documents. Reach sets the plan and the coordination. The plan's list of packages touched is checked against the reach.

## What each class changes

This section describes the full path. A change on the short path takes [the short path](branching-and-review.md#the-short-path) in its place.

### The sections of a feature spec

One template serves every class, [templates/feature-spec.md](templates/feature-spec.md). Each section says which class requires it. A required section holds its content. Any other section holds its content or the one line `Not applicable: <reason>`, and a section that says Not applicable covers its subsections, which are then left out. The process document check refuses a required section that says Not applicable, in any wording: "Not applicable" with any punctuation, "because", "here" or "for this feature" after it, or "N/A". Only text that applies the section to something named, such as "Not applicable to clusters without the index", counts as content. The reviewer checks the claimed class.

| Class | Sections required in full |
|---|---|
| Every class | Purpose and scope with non-goals, the short architecture section, Feature class and switches, Feature requirements, Where problems could occur with its test plan, Decisions, Prior art (one line is enough at Low Hanging Fruit) |
| Normal size adds | Context and scope, Building blocks, Package dependencies and hook points, Milestones outline |
| Challenging and Byzantine size | Every section, the Glossary included |
| Cross-cutting reach adds | Dependencies, Risks, Milestones outline |
| Critical risk adds | Threat model and Compatibility, in full, and Dependencies when it touches a new dependency or a version change of one |
| Normal risk adds | Threat model when the change adds new input or privilege, Compatibility when it touches a public interface or stock behaviour, Dependencies when it touches a new dependency or a version change of one |

Compatibility in full means its parts: the statement that the feature changes no format, schema or protocol may stand in for the on-disk format changes only, and the mixed-version cluster, upgrade, rollback and runbook parts are still written. Non-goals are part of Purpose and scope and never say Not applicable.

The control table of the spec carries the class: rows Risk, Size and Reach, each with the level and its reason, and a row Touches naming what the change touches: a public interface with its area from the floor's list, stock behaviour, new input or privilege, a new dependency or a version change of one, shared state (threads, pools, caches or other state several requests share), a request path (any path whose cost grows with data or traffic), a new feature or switch, what the code does on [the Critical floor](#the-critical-floor) (on-disk files, flush, compaction, streaming, repair, consensus), or none. The plan and the milestone reports repeat the spec's class. A design record and a fix record carry the class of their item.

### Checks and review

Before a document goes to review, its author runs independent checks on it: a comprehension check, an ambiguity check and a simplicity and reuse check. At Critical risk the checks of a feature spec, a design record or a fix record run in rounds: a round is clean when it finds nothing new that blocks, and the loop ends after two clean rounds in a row or at the cap of 10 rounds. Below Critical the checks read a feature spec, a design record or a fix record once. The author settles each finding of that read that blocks in one of three ways: by a change to the document, by quoting what already answers it, or by the maintainers' answer to a question. Then the document goes to review, where the reviewer reads it as at any risk.

A plan and a milestone report are checked in rounds at every risk, up to the round cap below. One round is enough when the author settles each finding of the round that blocks, by quoting the change to the document that fixes it or what already answers it. For a milestone report that change may be its Deviations entry for a cancelled item. The cap is set by the higher of size and risk.

| Class | Independent checks | Review checklists | Threat model and compatibility |
|---|---|---|---|
| Critical risk | All three | Every review checklist, and every citation checked | In full |
| Normal risk | All three | For a document: correctness and documentation always, compatibility when a public interface or stock behaviour is touched, security for new input or privilege and for a new dependency or a version change of one, compliance for a new dependency or a version change of one. For code: correctness, tests, documentation, maintainability and the known bug patterns always, and by what the change touches compatibility, security and compliance as for a document, concurrency for shared state, performance for a request path, observability for a new feature or switch. Every citation checked | Compatibility in full when the floor applies, the threat model in full for new input or privilege, else Not applicable with the reason |
| Low risk | Comprehension and ambiguity | Correctness and documentation, and security and compliance for a new dependency or a version change of one | Not applicable |

| Higher of size and risk | Round cap of a plan or a milestone report |
|---|---|
| Low Hanging Fruit size or Low risk | 3 |
| Normal size or Normal risk | 5 |
| Challenging size | 8 |
| Byzantine size or Critical risk | 10 |

The author of the spec names what the change touches in the Touches row, and the reviewer checks it against the change. Work whose Touches row names on-disk files, flush, compaction, streaming, repair or consensus gets every review checklist, as Critical work does. Where the maintainers said it is not Critical, it gets the checklists of its risk and the security checklist.

### Stages and approvals

| Risk | Stages |
|---|---|
| Critical | Before drafting, the author asks the maintainers one question that confirms the class and the scope, unless the work came with a requirements brief the maintainers confirmed, whose confirmation is the class and scope answer. Then the spec, the plan and the code, each merged by a maintainer. The security engineer reviews every code pull request. A release that carries the change needs the full upgrade and mixed-version tests |
| Normal | The spec, the plan and the code, each merged by a maintainer. The maintainer confirms the class when merging the spec |
| Low | No spec or plan stage. The work goes straight to a pull request whose body carries Where problems could occur and its test plan. The tester takes it before its review when it changes code or tests. A maintainer merges it |

A one-item change takes the same stages with its design record or fix record in place of the spec and plan. A change to documentation only needs no design record at any risk level. The review and the maintainer's merge still apply, and a change to a process page or template is still at least Normal risk, so it takes the checks of Normal risk. See [maintenance.md](maintenance.md#documentation-only-changes). Only maintainers and committers merge, each within their rights, at every level. See [governance.md](governance.md).

## Labels

The class is three label families on the issue, mirrored on each of its pull requests: one `risk:` label, one `size:` label and one `reach:` label.

1. For new work, the requirements analyst proposes the class in plain words in its requirements brief, and a maintainer sets the three labels when confirming the brief. The requirements analyst sets no label. Corrective work that a maintainer assigns straight to the designer is classified by the designer. Other work is classified by the first contributor or role to pick up the issue, for a Low risk fix the developer. On the full path, the reasons for the class stand in the Risk, Size and Reach rows of the work's spec or record: the worst Bug Category, the floor if it applied, and why that size and reach. Where a maintainer set labels that differ from the proposal, the author of the spec or record asks the maintainer for the reasons.
2. The reviewer checks the labels at every review, against the change and the reasons.
3. A maintainer confirms the class: on the short path at the pull request merge, and on the full path through the class and scope answer for Critical work, at the spec merge for Normal work, at the pull request merge for Low work. A maintainer may change any label at any time, and the change takes effect from the next step of the work.
4. Work that carries no class yet, or a family with no label or with two, is treated as the strictest value of that family: Critical, Byzantine and Cross-cutting.
5. The required `class-label` check refuses a pull request that does not carry exactly one label of each family, as the kind label check does for the maintenance category. A release proposal or promotion pull request, which changes only `docs/releases/`, has no class, as it has no kind.
6. The class is not the only label an issue carries. Its areas are `area:<name>` labels and how the change came in is one `source:<name>` label, both from the closed lists of [areas.md](areas.md). They change no rule of the class. They are proposed and set as the class is, and they let work be filtered by any mix of kind, class, line, area and source.

## Sources

1. Apache Cassandra, [JIRA Workflow Proposals](https://cwiki.apache.org/confluence/spaces/CASSANDRA/pages/97551605/JIRA+Workflow+Proposals): the Bug Category, Severity and Complexity fields, as used on the [CASSANDRA project in JIRA](https://issues.apache.org/jira/projects/CASSANDRA).
2. Apache Cassandra, [Cassandra Enhancement Proposals](https://cwiki.apache.org/confluence/spaces/CASSANDRA/pages/95652201/Cassandra+Enhancement+Proposals+CEP), its Compatibility Concerns: the areas of compatibility that make a public interface.
3. Ubuntu, [Stable Release Updates, the bug template](https://ubuntu.com/project/docs/SRU/reference/bug-template/): its Test Plan and Where problems could occur sections.
4. Debian, [bug severity levels](https://www.debian.org/Bugs/Developer#severities) and the [release critical bug policy](https://release.debian.org/testing/rc_policy.txt).
5. Debian, [transitions](https://wiki.debian.org/Teams/ReleaseTeam/Transitions), and Fedora, [the Changes policy](https://docs.fedoraproject.org/en-US/program_management/changes_policy/) with its Self-Contained and System-Wide changes.

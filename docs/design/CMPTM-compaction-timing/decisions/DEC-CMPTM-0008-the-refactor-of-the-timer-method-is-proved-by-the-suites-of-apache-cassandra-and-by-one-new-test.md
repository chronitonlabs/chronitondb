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

# DEC-CMPTM-0008. The refactor of the timer method is proved by the suites of Apache Cassandra and by one new test

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-17 |
| Deciders | The maintainers |
| References | Issue #220, the [design record](../design-record.md), [PRINCIPLE-010](../../../process/principles.md#principle-010), [PRINCIPLE-063](../../../process/principles.md#principle-063) |
| Areas | observability, storage |
| Supersedes | None |

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Context and problem statement](#context-and-problem-statement)
- [Considered options](#considered-options)
- [Decision outcome](#decision-outcome)
  - [Consequences](#consequences)
- [More information](#more-information)

## Context and problem statement

The compaction time feature makes its timer by the method that makes the timers of Apache Cassandra, `CassandraMetricsRegistry.timer`. That method takes a unit and no reservoir, so the change moves its two statements into a second form that takes a reservoir, and the method of Apache Cassandra calls that form. The refactor has to keep what the method of Apache Cassandra does ([PRINCIPLE-010](../../../process/principles.md#principle-010)). The question is what proves, for each of the two moved statements, that the refactor keeps it.

The facts were read in ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, in files that the line does not change against its base, Apache Cassandra cassandra-5.0 at `76550e931481`.

1. The first statement puts a new timer in the registry by a call of `register`: `CassandraMetricsRegistry.timer`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:122`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. For a name that is new to the registry, `CassandraMetricsRegistry.register`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:155`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, also registers the MBean, at line 160. For a name that the registry holds, it returns the metric that the registry holds and registers no MBean, at lines 163 to 167.
2. The second statement is a call of `registerMBean`, at line 123 of the same method. `CassandraMetricsRegistry.registerMBean`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:234`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, registers an MBean only where JMX holds none under the name, at lines 262 to 263. So the second statement acts in one case only: the registry holds the name and JMX holds no MBean under it.
3. A method that lost the call of `register` would fail every suite that builds a table store. The constructor of `TableMetrics` makes timers with an alias, `TableMetrics.createTableTimer`, `src/java/org/apache/cassandra/metrics/TableMetrics.java:1097`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, and `CassandraMetricsRegistry.registerAlias`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:271`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, throws for a name that the registry does not hold.
4. No test of Apache Cassandra was found that brings about the case of fact 2. The search read the unit tests of the metrics and of the tables, and not every suite.

## Considered options

1. The review of the diff proves the second statement, and the change adds no requirement and no test for the refactor of the method.
2. One new test method proves the second statement, under a requirement of the design record.

## Decision outcome

Chosen option: "One new test method proves the second statement, under a requirement of the design record", because a refactor of code of Apache Cassandra has to keep its behaviour, the proof that a moved statement is kept is a test that fails when the statement is lost, and no test of Apache Cassandra was found that fails when the second statement is lost.

1. The suites of Apache Cassandra that build a table store are the proof of the first statement. It has no requirement and no test of its own.
2. One test method of the project is the proof of the second statement. It makes a timer by the method, removes the MBean of the timer from JMX, calls the method again with the same name and finds the MBean in JMX.
3. The test stands under a requirement of its own, REQ-CMPTM-042 of the design record, because the one other requirement on the refactor, REQ-CMPTM-035, is about the reservoir that the method `createReservoir` returns ([PRINCIPLE-063](../../../process/principles.md#principle-063)).

### Consequences

- Good: a refactor that loses either of the two statements fails a test.
- Bad: the refactor of the method has one requirement and one test method, where the suites of Apache Cassandra alone were to prove it.

## More information

- The [design record](../design-record.md): section 3, the third edit, REQ-CMPTM-042, and section 14, the paragraph on the callers.

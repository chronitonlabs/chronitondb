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
| Date | 2026-12-18 |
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

The compaction time feature makes its timer by the method that makes the timers of Apache Cassandra, `CassandraMetricsRegistry.timer`. That method takes a unit and no reservoir, so the change moves its two statements into a second form that takes a reservoir, and the method of Apache Cassandra calls that form with the reservoir of its unit. The refactor has to keep what the method of Apache Cassandra does ([PRINCIPLE-010](../../../process/principles.md#principle-010)). The question is what proves that the refactor keeps each of the two moved statements, and the reservoir that the method gives its timer.

The facts were read in ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, in files that the line does not change against its base, Apache Cassandra cassandra-5.0 at `76550e931481`.

1. The first statement puts a new timer in the registry by a call of `register`: `CassandraMetricsRegistry.timer`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:122`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. For a name that is new to the registry, `CassandraMetricsRegistry.register`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:155`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, also registers the MBean, at line 160. For a name that the registry holds, it returns the metric that the registry holds and registers no MBean, at lines 163 to 167.
2. The second statement is a call of `registerMBean`, at line 123 of the same method. `CassandraMetricsRegistry.registerMBean`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:234`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, asks the MBean wrapper of the node for an MBean only where JMX holds none under the name, at lines 262 to 263. A call of the method comes to that under two conditions. Under the first the registry held the name before the call, so that `register` registered no MBean. Under the second the name is new to the registry and the registration of fact 1 has put no MBean in JMX, as after a registration that failed. Apache Cassandra logs such a failure and throws nothing: `MBeanWrapper.PlatformMBeanWrapper.registerMBean`, `src/java/org/apache/cassandra/utils/MBeanWrapper.java:176`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, hands it to the handler `LOG` of `MBeanWrapper.OnException`, at line 366 of the same file. The second statement then asks a second time.
3. A method that lost the call of `register` would fail every suite that builds a table store. The constructor of `TableMetrics` makes timers with an alias, `TableMetrics.createTableTimer`, `src/java/org/apache/cassandra/metrics/TableMetrics.java:1097`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, and `CassandraMetricsRegistry.registerAlias`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:271`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, throws for a name that the registry does not hold.
4. No test of Apache Cassandra was found that brings about either condition of fact 2. The search read the unit tests of the metrics and of the tables, and not every suite. A test brings the first condition about when it removes the MBean of a timer from JMX. The second needs a registration that fails.
5. The method builds its timer over the reservoir that `CassandraMetricsRegistry.createReservoir`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:134`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, returns for its unit, at line 122 of the same file. A refactored method that passed another reservoir to the second form would still call `register`, so the suites of fact 3 would pass, and every timer that Apache Cassandra makes through the method would show other values or a wrong unit.
6. No test of Apache Cassandra was found that reads the reservoir of a timer that the method makes. `CassandraMetricsRegistryTest.testTimer`, `test/unit/org/apache/cassandra/metrics/CassandraMetricsRegistryTest.java:119`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, builds its timer on `createReservoir` at line 122 and not through the method. A search of the tests for `createReservoir`, `ScalingReservoir` and `LOW_BUCKET_COUNT` found no other use, and did not read every suite.

## Considered options

1. The review of the diff proves what no suite of Apache Cassandra proves, and the change adds no requirement and no test for the refactor of the method.
2. One new test method proves what no suite of Apache Cassandra proves, under requirements of the design record.
3. The second option, with a failure injected into the MBean wrapper of Apache Cassandra, so that the new test method also proves the second statement for a new timer whose first registration failed.

## Decision outcome

Chosen option: "One new test method proves what no suite of Apache Cassandra proves, under requirements of the design record", because a refactor of code of Apache Cassandra has to keep its behaviour, the proof that a refactor keeps a statement is a test that fails when the statement is lost, and no test of Apache Cassandra was found that fails when the second statement is lost or when the timer is given another reservoir. The third option is not taken. The second statement is one statement of Apache Cassandra, a single call, and the new test method fails when that call is lost, so the statement has the one test that a moved statement needs. A call of the method for a new timer whose first registration failed runs the same call, and the code review holds that case, as rule 5 says.

1. The suites of Apache Cassandra that build a table store are the proof of the first statement. It has no requirement and no test of its own.
2. One test method of the project is the proof of the second statement. It makes a timer by the method, removes the MBean of the timer from JMX, calls the method again with the same name and finds the MBean in JMX.
3. The same test method is the proof of the reservoir. For each time unit it makes a timer by the method and compares the reservoir of that timer with a reservoir from `createReservoir` for the same unit: their class, their size, their number of stripes, and the count in each bucket after both took the same numbers of nanoseconds, among them the last nanosecond that is cut to each bucket edge of the reservoir of that unit and the first nanosecond after it.
4. The test stands under two requirements of the design record, REQ-CMPTM-042 for the second statement and REQ-CMPTM-043 for the reservoir, because a requirement states one behaviour and the one other requirement on the refactor, REQ-CMPTM-035, is about the reservoir that the method `createReservoir` returns ([PRINCIPLE-063](../../../process/principles.md#principle-063)).
5. The code review holds the second statement under the second condition of fact 2, a new timer whose first registration failed. It reads that the form of the method with a reservoir calls `registerMBean` after `register` with no condition of its own. That condition has no requirement and no test of its own, and the change injects no failure into the MBean wrapper.

### Consequences

- Good: a refactor that loses one of the two statements fails a suite of Apache Cassandra or the new test, and one that builds the timer over a reservoir that differs from the one of `createReservoir` in its class, its size, its number of stripes or the bucket in which it counts one of the numbers of rule 3 fails the new test.
- Bad: a refactor that keeps the second statement only for a name that the registry held before the call passes every test, and only the code review finds it.
- Bad: the refactor of the method has two requirements and one test method, where the suites of Apache Cassandra alone were to prove it.

## More information

- The [design record](../design-record.md): section 3, the third edit, REQ-CMPTM-042, REQ-CMPTM-043, and section 14, the paragraph on the callers.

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

# DEC-CMPTM-0009. The node metrics carry the scope all in the metrics registry

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-19 |
| Deciders | The maintainers |
| References | Issue #220, the [design record](../design-record.md), [DEC-CMPTM-0002](DEC-CMPTM-0002-compaction-time-is-a-timer-in-microseconds-with-a-counter-of-total-time.md), [PRINCIPLE-057](../../../process/principles.md#principle-057), [PRINCIPLE-060](../../../process/principles.md#principle-060), [PRINCIPLE-082](../../../process/principles.md#principle-082) |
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

[DEC-CMPTM-0002](DEC-CMPTM-0002-compaction-time-is-a-timer-in-microseconds-with-a-counter-of-total-time.md) gives the names of the MBeans of the timer and the counter of the node. A metrics reporter that an operator configured exports a metric under another name, the name under which the metrics registry of the node holds it. The question is under which registry names the node holds its timer and its counter. A name is kept for the line once a release has shipped it ([PRINCIPLE-082](../../../process/principles.md#principle-082)), so the two names are chosen before the first release of the line.

The facts were read in ChronitonDB chronitondb-sandbox at `df179a4e1f3b`, in files that the line does not change against its base, Apache Cassandra® cassandra-5.0 at `76550e931481`.

1. The registry name of a metric is its group, its type, its name and its scope, joined by dots: `CassandraMetricsRegistry.MetricName.getMetricName`, `src/java/org/apache/cassandra/metrics/CassandraMetricsRegistry.java:872`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
2. Apache Cassandra gives a metric of one table the keyspace, a dot and the table as its scope: `TableMetrics.TableMetricNameFactory.createMetricName`, `src/java/org/apache/cassandra/metrics/TableMetrics.java:1290`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`.
3. Apache Cassandra gives the total of a table metric over all tables the scope `all`, and an MBean name that holds no key `scope`: `TableMetrics.AllTableMetricNameFactory.createMetricName`, `src/java/org/apache/cassandra/metrics/TableMetrics.java:1314`, ChronitonDB chronitondb-sandbox at `df179a4e1f3b`. So the registry holds such a total under a name that ends in `all`.
4. Apache Cassandra upstream now, read on 2026-12-19, gives a total the same scope: `TableMetrics.AllTableMetricNameFactory.createMetricName`, `src/java/org/apache/cassandra/metrics/TableMetrics.java:1363`, Apache Cassandra cassandra-5.0 at `8580124b50ac`, and `TableMetrics.AllTableMetricNameFactory.createMetricName`, `src/java/org/apache/cassandra/metrics/TableMetrics.java:1394`, Apache Cassandra cassandra-6.0 at `0ef2b5294a12`, with the same file in Apache Cassandra trunk at `3445acb75703`.
5. The registry holds a table metric of the feature under its group, its type, the name of the metric, the keyspace and the table, joined by dots, as the design record gives it in its section 5: `org.chronitondb.metrics.CompactionTiming.CompactionTime.<keyspace>.<table>` for the timer of a table. A node metric under a name with no scope, `org.chronitondb.metrics.CompactionTiming.CompactionTime`, would have a name that is the start of the name of every table metric of the same kind.

## Considered options

1. The name with no scope: `org.chronitondb.metrics.CompactionTiming.CompactionTime` for the timer and `org.chronitondb.metrics.CompactionTiming.CompactionTotalTime` for the counter.
2. The name with the scope `all`: `org.chronitondb.metrics.CompactionTiming.CompactionTime.all` for the timer and `org.chronitondb.metrics.CompactionTiming.CompactionTotalTime.all` for the counter.

## Decision outcome

Chosen option: "The name with the scope `all`", because it is the form in which Apache Cassandra holds the total of a table metric over all tables, so the node metrics follow an idiom that an operator knows ([PRINCIPLE-060](../../../process/principles.md#principle-060)). The names are chosen now, because a release that ships them fixes them for the line ([PRINCIPLE-082](../../../process/principles.md#principle-082)).

The names of the MBeans of the two node metrics stay as DEC-CMPTM-0002 gives them. Apache Cassandra gives the MBean of a total no key `scope` either.

1. The registry MUST hold the timer of the node under the name `org.chronitondb.metrics.CompactionTiming.CompactionTime.all`.
2. The registry MUST hold the counter of the node under the name `org.chronitondb.metrics.CompactionTiming.CompactionTotalTime.all`.

### Consequences

- Good: a metrics reporter exports the node metrics under names of the form that an operator knows from the totals of the table metrics of Apache Cassandra.
- Good: the name of a node metric is not the start of the name of every table metric of the same kind.
- Bad: the registry names of the table metrics of a keyspace named `all` start with the name of a node metric and a dot, as the names of the table metrics of such a keyspace do for the totals of Apache Cassandra.
- Bad: the two names are kept for the line once a release has shipped them ([PRINCIPLE-082](../../../process/principles.md#principle-082)).

## More information

- The [design record](../design-record.md): section 1 for the requirements and section 5 for the match with Apache Cassandra.
- [DEC-CMPTM-0002](DEC-CMPTM-0002-compaction-time-is-a-timer-in-microseconds-with-a-counter-of-total-time.md) for the names of the MBeans.

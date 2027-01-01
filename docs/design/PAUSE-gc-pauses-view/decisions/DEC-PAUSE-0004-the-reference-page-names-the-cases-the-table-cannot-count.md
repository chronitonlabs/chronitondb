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

# DEC-PAUSE-0004. The reference page names the cases the table cannot count

| Field | Value |
|---|---|
| Document type | Record (ISO/IEC/IEEE 15289), MADR |
| Status | Accepted |
| Date | 2026-12-30 |
| Deciders | The maintainers |
| References | Issue #237, the [design record](../design-record.md), [DEC-PAUSE-0001](DEC-PAUSE-0001-the-table-keeps-its-own-interval-fed-by-the-stock-garbage-collection-listener.md), [PRINCIPLE-002](../../../process/principles.md#principle-002), [PRINCIPLE-010](../../../process/principles.md#principle-010) |
| Areas | observability |
| Supersedes | None |

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Context and problem statement](#context-and-problem-statement)
- [Considered options](#considered-options)
- [Decision outcome](#decision-outcome)
  - [Consequences](#consequences)
- [More information](#more-information)

## Context and problem statement

[DEC-PAUSE-0001](DEC-PAUSE-0001-the-table-keeps-its-own-interval-fed-by-the-stock-garbage-collection-listener.md) gave the table `system_views.jvm_gc_pauses` an interval of its own, fed by the garbage collection listener of Apache Cassandra®, `GCInspector`, and ended by each read that builds the row. Three cases were left that it did not cover. In each the table shows numbers that are not every pause of the interval.

1. **A read whose filter on a regular column leaves the row out**, such as `SELECT * FROM system_views.jvm_gc_pauses WHERE pause_count > 10`. A virtual table adds `ALLOW FILTERING` to such a read by itself, `VirtualTable.allowFilteringImplicitly`, `src/java/org/apache/cassandra/db/virtual/VirtualTable.java:86`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, and the filter is applied after the table built the row, so the read ends the interval and returns nothing.
2. **A node whose listener did not start.** `CassandraDaemon.setup`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:229`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, logs `Unable to start GCInspector (currently only supported on the Sun JVM)` at WARN at line 336 where the registration throws, and goes on. Where the registration fails part way, the collectors it reached stay counted, and where it fails before any, nothing adds to the interval. A node started with MBean registration turned off, by the system property `org.apache.cassandra.disable_mbean_registration`, has a listener that knows no collector and counts nothing, and logs no WARN line that starts with `Unable to start GCInspector`. Each notification throws in the listener, and the JDK writes that stack trace to the standard error of the process, not to the node's log files. A node started without the system property `cassandra-foreground`, which `bin/cassandra -f` sets, closes its standard error at the end of its start, `CassandraDaemon.activate`, `src/java/org/apache/cassandra/service/CassandraDaemon.java:718`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, at lines 736 to 740, so only a node started with that property set, as `bin/cassandra -f` starts it, shows that stack trace for a collection after its start.
3. **The first row after a node starts, and the first collection of each partly concurrent collector.** The node builds the table, and with it the interval, at line 291 of `CassandraDaemon.setup`, before it registers the listener at line 331, so the collections between the two are not counted. And `GCInspector.GCState.lastGcTotalDuration`, `src/java/org/apache/cassandra/service/GCInspector.java:115`, ChronitonDB chronitondb-sandbox at `f32d07feeee9`, starts at 0, so the first collection of each collector that the listener treats as partly concurrent gives as its duration the collector's whole collection time since the JVM started, at lines 250 to 253 of the same file. That collection is the collector's first after the start, so it can fall in any interval: `G1 Old Generation` may first collect long after the start. `nodetool gcstats` counts that duration the same way.

The base of the line, Apache Cassandra cassandra-5.0 at `76550e931481`, holds the same code at the same lines.

## Considered options

1. For the filtered read: the read still ends the interval and the reference page says so, or the table learns of the filter, which changes how every virtual table of the line is read.
2. For a listener that did not start: the table shows 0 pauses and the reference page names the startup warning, or the table shows empty counts, which needs one more hook in a file of Apache Cassandra to know that the listener registered.
3. For the first row and the first collection of each partly concurrent collector: the table shows what the listener reports and the reference page names the gaps, or the interval starts when the listener registers and leaves out the first duration of each collector, which needs a second hook in the listener and makes the first row differ from `nodetool gcstats`.

## Decision outcome

Chosen option in each case: the table behaves as the listener and the read path of Apache Cassandra make it behave, and the reference page names the case, because that keeps the files of Apache Cassandra at the one hook [DEC-PAUSE-0001](DEC-PAUSE-0001-the-table-keeps-its-own-interval-fed-by-the-stock-garbage-collection-listener.md) chose ([PRINCIPLE-010](../../../process/principles.md#principle-010)), and the table keeps counting what `nodetool gcstats` counts ([PRINCIPLE-002](../../../process/principles.md#principle-002)).

1. A read whose filter on a regular column leaves the row out ends the interval, and the pauses of that interval are shown to no reader. The reference page says so.
2. Where the listener did not start, or started for some collectors only, the table counts what the listener counts, which can be 0 pauses for every interval. The reference page says so and names the WARN line the node logs at its start, and the case of MBean registration turned off, where the node logs no WARN line that starts with `Unable to start GCInspector` at its start, a node started with the system property `cassandra-foreground` set, as `bin/cassandra -f` starts it, writes a stack trace to standard error when a collection is notified, and a node started without it writes none there after its start, since it closes its standard error at the end of its start. What the node's log shows for those collections is not stated.
3. The table shows what the listener reported, in the first row after a start and later. The reference page says that the first row leaves out the collections made before the listener registered, that the first collection of each partly concurrent collector after a start, in whichever interval it falls, can show that collector's whole time since the JVM started as one pause, and that a restart starts a new interval and does not keep the one that was open.

### Consequences

- Good: no read path of Apache Cassandra and no further line of the listener changes.
- Good: the first row counts the same durations as the first run of `nodetool gcstats` after a start.
- Bad: a filtered read that returns no row loses the pauses of the interval it ends.
- Bad: on a node whose listener did not start, the row looks like that of a node with no pause. The startup log tells them apart, except on a node with MBean registration turned off, where a failing `nodetool gcstats` does, and on a node started with the system property `cassandra-foreground` set, as `bin/cassandra -f` starts it, the stack traces on standard error too.
- Bad: the first row after a start can mislead in its count, its total and its longest pause, since it leaves out the collections made before the listener registered, and the row of the interval that holds a partly concurrent collector's first collection after a start can mislead in its total and its longest pause. The reader must know the page to read them right.

## More information

- The [design record](../design-record.md), sections 1, 8 and 13.

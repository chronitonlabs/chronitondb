---
title: nodetool dynamicsnitchscores
description: The nodetool command dynamicsnitchscores, its columns, which nodes have a row, its answers and errors, who may run it, and what a nodetool without it does.
---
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

# nodetool dynamicsnitchscores

Skeleton of the reference page `docs/reference/nodetool/dynamicsnitchscores.md`. The page has no placeholder for the developer to fill. The developer checks the example against the output of the built command, keeps the two one line answers letter for letter as the command prints them, keeps the block with the title and the description at the head of the file, takes the requirement id out of the line on the four permissions, which a page at that path does not carry, takes this paragraph out and moves the file to that path in the code pull request. The page is a reference page: facts only, no steps and no background beyond what a score is.

The command `nodetool dynamicsnitchscores` prints the score that the dynamic snitch of a node holds for each node it has read from. It shows the node that nodetool is connected to: the local node, or the one that the options `-h` and `-p` name. It is read only and changes nothing on the node. It has no setting and no option of its own.

The dynamic snitch is the part of Apache Cassandra® that rates the nodes by how fast they answered the reads this node sent them. A node starts with one unless `dynamic_snitch` is `false` in its `cassandra.yaml`, and the JMX operation `updateSnitch` of the MBean `org.apache.cassandra.db:type=StorageService` can turn it off or on while the node runs. The scores are also the JMX attribute `ScoresWithPort` of the MBean `org.apache.cassandra.db:type=DynamicEndpointSnitch`, which stays as it is.

The key words "MUST", "MUST NOT", "REQUIRED", "SHALL", "SHALL NOT", "SHOULD", "SHOULD NOT", "RECOMMENDED", "NOT RECOMMENDED", "MAY", and "OPTIONAL" in this document are to be interpreted as described in BCP 14 (RFC 2119, RFC 8174) when, and only when, they appear in all capitals, as shown here.

## Contents

- [Usage](#usage)
- [Columns](#columns)
- [Which nodes have a row](#which-nodes-have-a-row)
- [Example](#example)
- [Answers and errors](#answers-and-errors)
- [Who may run the command](#who-may-run-the-command)
- [A nodetool without the command](#a-nodetool-without-the-command)
- [A node of another release](#a-node-of-another-release)
- [Limits of what the output says](#limits-of-what-the-output-says)

## Usage

```
nodetool [options of nodetool] dynamicsnitchscores
```

`nodetool help` lists the command with the description `Print the score that the dynamic snitch of the node holds for each node it has read from`.

The command takes no argument. The options are those of every nodetool command, among them `-h` and `-p` for the node, `-u`, `-pw` and `-pwf` for the JMX login, and `-pp` or `--print-port`, which adds the storage port to each address.

## Columns

| Column | Meaning |
|---|---|
| `Endpoint` | The address of the node that the score is for, as the node holds it. With `-pp` the address is followed by a colon and the storage port of that node, and an address of IPv6 stands in square brackets. |
| `Score` | The score that the dynamic snitch of this node holds for that node, with eight decimal places. The decimal mark is a point on every host. A lower score is a faster node. |

The rows are in the order of their scores, the lowest first. Rows with the same score are in the order of the texts that the JMX attribute `ScoresWithPort` holds for their nodes, such as `/10.0.0.2:7000`, compared character by character. That text holds the storage port after the address. So the row of `10.0.0.20` stands before the row of `10.0.0.2`, because the `0` that follows `10.0.0.2` in the first text sorts before the colon that follows it in the second, and both stand before the row of `10.0.0.3`.

Two nodes that share an address and differ in their storage port show the same text in the column `Endpoint`. Run the command with `-pp` on such a cluster to tell them apart.

How a score comes about. The node keeps the latencies of the reads it sent each node, in whole milliseconds. Every `dynamic_snitch_update_interval` it takes the median of those latencies for each node and divides it by the largest median of all nodes, or by 1 where every median is below 1. It then adds the severity of that node, a value that an operator can set on a node over JMX and that is 0 otherwise. So a score lies between 0 and 1 unless a severity is set. Nodes that answer in less than a millisecond all have the score `0.00000000`.

What the node does with the scores. When the node coordinates a read, it puts the replicas in the order of its configured snitch. It changes to the order of the scores only where a replica in that order has a score that is higher than the score at the same place of the order by scores, by more than the share that `dynamic_snitch_badness_threshold` sets, which is 1.0 in the file that ships. With a threshold of 0 it always takes the order of the scores.

## Which nodes have a row

A node has a row where the dynamic snitch of this node holds a score for it. That is a node this node has sent a read to since the scores were last reset. The node itself can have a row, because a read that it serves itself counts as well.

A node with no row has no score. That does not say that the node is down. When this node orders the replicas of a read, its dynamic snitch takes for a replica with no score the severity of that replica, which is 0 unless an operator set one. So it ranks a replica with no row as it ranks one whose score is that severity. With no severity set, that is the score `0.00000000`, and no score that comes from latencies is below that. The dynamic snitch forgets every latency each `dynamic_snitch_reset_interval`, 10 minutes in the file that ships, and a node that is restarted starts with none. So the output is short, or the one line of [Answers and errors](#answers-and-errors), on a node that has coordinated few reads since.

## Example

A node `10.0.0.1` of four nodes, which has read from `10.0.0.2` and `10.0.0.3` since the scores were last reset:

```
$ nodetool dynamicsnitchscores
Endpoint Score
10.0.0.2 0.25000000
10.0.0.3 1.00000000
$ nodetool -pp dynamicsnitchscores
Endpoint      Score
10.0.0.2:7000 0.25000000
10.0.0.3:7000 1.00000000
```

The node `10.0.0.4` has no row, because the snitch holds no score for it. Each column is as wide as its widest value, so a line can end with spaces.

## Answers and errors

| Case | What the command prints | Exit status |
|---|---|---|
| The dynamic snitch holds at least one score | The header and one row for each score | 0 |
| The dynamic snitch holds no score | `The dynamic snitch on this node does not hold any scores` | 0 |
| The dynamic snitch is not enabled on the node | `The dynamic snitch is not enabled on this node` | 0 |
| The dynamic snitch of the node is taken away while the command runs | `The dynamic snitch is not enabled on this node` | 0 |
| The node gives an address that the command cannot split into an address and a port | `nodetool: Cannot split '<key>' into an address and a port`, with what the node gave in place of `<key>`, then the line `See 'nodetool help' or 'nodetool help <command>'.`, and no row | 1 |
| The node is still starting and does not answer yet for its snitch | The trace of an error that holds `Server is not initialized yet, cannot run nodetool.`, as for every nodetool command on such a node | Not 0 |
| The node cannot be reached, refuses the login or refuses the read | What nodetool prints for every command in that case | Not 0 |
| The nodetool is of a release without the command | `nodetool: ` and what that nodetool says of a command it does not know, then the line `See 'nodetool help' or 'nodetool help <command>'.` | 1 |

The command takes the dynamic snitch of a node as enabled exactly when `nodetool describecluster` prints `DynamicEndPointSnitch: enabled` for that node.

The command prints every row or none. The first four answers and the two lines of the fifth go to the standard output of nodetool.

## Who may run the command

The command connects to the node as every nodetool command does and reads two attributes over JMX. On a node whose JMX access is authorised by roles, a role that is no superuser MUST hold these four permissions to run it (REQ-SNTCH-022):

| Permission | MBean | What it is for |
|---|---|---|
| `DESCRIBE` | `java.lang:type=Memory` | The connection of every nodetool command |
| `DESCRIBE` | `java.lang:type=Runtime` | The connection of every nodetool command |
| `SELECT` | `org.apache.cassandra.db:type=EndpointSnitchInfo` | The read that says whether the dynamic snitch is enabled |
| `SELECT` | `org.apache.cassandra.db:type=DynamicEndpointSnitch` | The read of the scores |

A permission on a resource that holds an MBean, such as all MBeans, counts as one on that MBean. The node refuses a role that lacks one of the four, with the error it gives any JMX client. The command has no permission of its own.

The output holds addresses of nodes, their storage ports with `-pp`, and their scores. It holds no user data.

## A nodetool without the command

The command belongs to nodetool and not to the node. A nodetool of a release without it, such as an earlier release or Apache Cassandra, ends with exit status 1 for `dynamicsnitchscores`, as for every command it does not know. During a rolling upgrade, and after moving back, a script that runs the command on every host meets that status on the hosts whose nodetool does not have it. Moving back needs no step for this command: it leaves no file, no schema row, no grant and no setting behind.

## A node of another release

A nodetool that has the command can be pointed at a node of another release with `-h` and `-p`, for example during a rolling upgrade, from a host that is already upgraded. A node of Apache Cassandra 5.0.9 answers as a node of this release does, because it gives the same two JMX attributes in the same form. No other release of Apache Cassandra was checked. A node that does not give the JMX attribute of the scores cannot answer the command with scores, and how a run against such a node ends was not checked.

## Limits of what the output says

1. **One node.** The output is that of the node nodetool is connected to. Each node rates the others by its own reads, so two nodes can show different scores for the same node.
2. **One moment.** The scores are those of the moment of the run. The node works them out again every `dynamic_snitch_update_interval`.
3. **The score, not the latencies.** The command does not show the latencies behind a score, the severity of a node, or the three settings of the dynamic snitch.
4. **The dynamic snitch replaced during a run.** The dynamic snitch of a running node can be turned off, or replaced by a new one, over JMX. Where it is turned off in the middle of a run, the run prints the line for a dynamic snitch that is not enabled. Where it is replaced by a new dynamic snitch at that moment, the run can print that line too, although the node has a dynamic snitch again right after. The next run shows the scores of the new snitch, or the line for a snitch that holds no score.

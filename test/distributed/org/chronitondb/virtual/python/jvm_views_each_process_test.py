# Copyright 2026 AxonOps Limited
# SPDX-License-Identifier: Apache-2.0
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#     http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

import os

from dtest import Tester

POOLS = "system_views.jvm_memory_pools"
COLLECTORS = "system_views.jvm_garbage_collectors"

# The collectors and the heap pools of HotSpot on Java 17 for each collector the test starts a node with.
G1_COLLECTORS = {"G1 Young Generation", "G1 Old Generation"}
G1_HEAP_POOLS = {"G1 Eden Space", "G1 Survivor Space", "G1 Old Gen"}
PARALLEL_COLLECTORS = {"PS Scavenge", "PS MarkSweep"}
PARALLEL_HEAP_POOLS = {"PS Eden Space", "PS Survivor Space", "PS Old Gen"}


def rows_of(output):
    """The rows of the one table cqlsh printed, each a dict of its cells by column name."""
    lines = output.splitlines()
    start = next(i for i, line in enumerate(lines) if line.strip().startswith("name") and "|" in line)
    header = [cell.strip() for cell in lines[start].split("|")]
    rows = []
    for line in lines[start + 2:]:
        if not line.strip():
            break
        rows.append(dict(zip(header, [cell.strip() for cell in line.split("|")])))
    return rows


def use_parallel_collector(node):
    """Starts the node's JVM with the parallel collector in place of G1, by its own copy of the JVM options."""
    path = os.path.join(node.get_conf_dir(), "jvm17-server.options")
    with open(path) as options:
        lines = options.read().splitlines()
    assert "-XX:+UseG1GC" in lines, "the G1 option of %s" % path
    with open(path, "w") as options:
        options.write("\n".join("-XX:+UseParallelGC" if line == "-XX:+UseG1GC" else line for line in lines) + "\n")


class TestJvmViewsOfEachProcess(Tester):
    """Both views on two real node processes, each started with another garbage collector."""

    def test_each_node_process_shows_the_beans_of_its_own_jvm(self):
        self.cluster.populate(2)
        g1, parallel = self.cluster.nodelist()
        use_parallel_collector(parallel)
        self.cluster.start()

        for node, collectors, heap_pools, other_heap_pools in [(g1, G1_COLLECTORS, G1_HEAP_POOLS, PARALLEL_HEAP_POOLS),
                                                               (parallel, PARALLEL_COLLECTORS, PARALLEL_HEAP_POOLS, G1_HEAP_POOLS)]:
            pools = rows_of(node.run_cqlsh(cmds="SELECT * FROM " + POOLS).stdout)
            heap = {row["name"] for row in pools if row["type"] == "HEAP"}
            assert heap == heap_pools, "the heap pools of %s: %r" % (node.name, heap)
            assert not heap & other_heap_pools, "pools of the other collector on %s: %r" % (node.name, heap)
            non_heap = {row["name"] for row in pools if row["type"] == "NON_HEAP"}
            assert "Metaspace" in non_heap, "the pools outside the heap of %s: %r" % (node.name, non_heap)

            # The collectors of a node are those of its own JVM. Java 17 updates may add a collector of their own,
            # so only the collectors the test names must be there. The in-JVM tests check the values of each row.
            rows = rows_of(node.run_cqlsh(cmds="SELECT * FROM " + COLLECTORS).stdout)
            names = {row["name"] for row in rows}
            assert collectors <= names, "the collectors of %s: %r" % (node.name, names)
            other = PARALLEL_COLLECTORS if collectors == G1_COLLECTORS else G1_COLLECTORS
            assert not names & other, "collectors of the other collector on %s: %r" % (node.name, names)
            for row in rows:
                assert int(row["collection_count"]) >= 0 and int(row["collection_time_millis"]) >= 0, \
                    "the values of %r on %s" % (row, node.name)

    def test_a_node_restarted_with_another_collector_shows_the_new_one(self):
        self.cluster.populate(2).start()
        node = self.cluster.nodelist()[1]
        names = {row["name"] for row in rows_of(node.run_cqlsh(cmds="SELECT * FROM " + COLLECTORS).stdout)}
        assert G1_COLLECTORS <= names, "the collectors before the restart: %r" % names

        node.stop(wait_other_notice=True)
        use_parallel_collector(node)
        node.start(wait_for_binary_proto=True)

        names = {row["name"] for row in rows_of(node.run_cqlsh(cmds="SELECT * FROM " + COLLECTORS).stdout)}
        assert names == PARALLEL_COLLECTORS, "the collectors after the restart: %r" % names
        heap = {row["name"] for row in rows_of(node.run_cqlsh(cmds="SELECT * FROM " + POOLS).stdout) if row["type"] == "HEAP"}
        assert heap == PARALLEL_HEAP_POOLS, "the heap pools after the restart: %r" % heap
        # The other node keeps the collectors of its own JVM.
        other = self.cluster.nodelist()[0]
        names = {row["name"] for row in rows_of(other.run_cqlsh(cmds="SELECT * FROM " + COLLECTORS).stdout)}
        assert G1_COLLECTORS <= names and not names & PARALLEL_COLLECTORS, "the collectors of the other node: %r" % names

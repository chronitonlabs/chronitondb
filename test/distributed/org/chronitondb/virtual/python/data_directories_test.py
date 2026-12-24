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
import subprocess

from dtest import Tester

TABLE = "system_views.data_directories"

# The widest change of the free space between the two df readings of one attempt that the free space test takes. The
# reserve of a node, 50 MiB by default, is far wider, so a value less the reserve lies outside the readings.
WIDEST_CHANGE = 4 << 20


# The line's runner copies only the test files that a change adds or changes into cassandra-dtest, each on its own,
# so this file holds its own parser of the table that cqlsh prints.


def rows_of(output):
    """The rows of the one table cqlsh printed, each a dict of its cells by column name."""
    lines = output.splitlines()
    start = next(i for i, line in enumerate(lines) if line.strip().startswith("path") and "|" in line)
    header = [cell.strip() for cell in lines[start].split("|")]
    assert set(lines[start + 1].strip()) <= {"-", "+"}, "the line under the header of %r" % output
    rows = []
    for line in lines[start + 2:]:
        if not line.strip():
            break
        rows.append(dict(zip(header, [cell.strip() for cell in line.split("|")])))
    count = next(line for line in lines[start + 2:] if line.strip().startswith("(") and line.strip().endswith(" rows)"))
    assert count.strip() == "(%d rows)" % len(rows), "the row count of %r" % output
    return rows


def table_rows(node):
    """The rows of the data directories table that the node gives cqlsh, by path."""
    return {row["path"]: row for row in rows_of(node.run_cqlsh(cmds="SELECT * FROM " + TABLE).stdout)}


def df(path):
    """The size and the available space in bytes that df prints for the file system of the path."""
    output = subprocess.run(["df", "-B1", "--output=size,avail", path], check=True, capture_output=True, text=True).stdout
    size, avail = output.splitlines()[1].split()
    return int(size), int(avail)


def configured_directories(node):
    """The data directories of the node's configuration, each an absolute path, as ccm writes them."""
    return {os.path.normpath(path) for path in node.data_directories()}


class TestDataDirectoriesOfEachProcess(Tester):
    """The data directories table on two real node processes on one host."""

    def test_cqlsh_reads_and_describes_the_table_on_each_node(self):
        self.cluster.populate(2).start()
        for node in self.cluster.nodelist():
            assert table_rows(node), "the rows of %s" % node.name
            described = node.run_cqlsh(cmds="DESCRIBE TABLE " + TABLE).stdout
            assert "VIRTUAL TABLE %s (" % TABLE in described, "the description on %s: %r" % (node.name, described)
            assert "path text PRIMARY KEY" in described, "the description on %s: %r" % (node.name, described)

    def test_each_node_process_shows_its_own_directories_as_df_shows_them(self):
        self.cluster.populate(2).start()
        first, second = self.cluster.nodelist()
        directories = {node.name: configured_directories(node) for node in (first, second)}
        assert not directories[first.name] & directories[second.name], "directories shared by the nodes: %r" % directories

        for node, other in ((first, second), (second, first)):
            rows = table_rows(node)
            assert set(rows) == directories[node.name], "the paths of %s: %r" % (node.name, sorted(rows))
            assert not set(rows) & directories[other.name], "paths of %s on %s" % (other.name, node.name)
            for path, row in rows.items():
                # Other processes write to a shared disk, so the free space can change between df and the read of
                # the table, which runs cqlsh and takes about a second. An attempt counts when the two df readings
                # differ by at most 4 MiB and the table's value lies between df before the read and df after it, both
                # included. A table that reports some other value, such as the free space less the reserve of the
                # node, 50 MiB by default, lies outside them.
                seen = []
                matched = False
                for _ in range(50):
                    size, before = df(path)
                    free = int(table_rows(node)[path]["free_bytes"])
                    _, after = df(path)
                    seen.append((before, free, after))
                    if abs(before - after) <= WIDEST_CHANGE and min(before, after) <= free <= max(before, after):
                        matched = True
                        break
                assert matched, "free_bytes of %s on %s never between df before and after it, at most 4 MiB apart: %r" % (path, node.name, seen)
                assert int(row["total_bytes"]) == size, "total_bytes of %s on %s: %s, df: %d" % (path, node.name, row["total_bytes"], size)

    def test_a_node_with_a_local_system_data_directory_shows_it_as_a_row(self):
        self.cluster.populate(1)
        node = self.cluster.nodelist()[0]
        local = os.path.join(node.get_path(), "local_system_data")
        os.makedirs(local, exist_ok=True)
        node.set_configuration_options(values={"local_system_data_file_directory": local})
        self.cluster.start()

        rows = table_rows(node)
        assert os.path.normpath(local) in rows, "no row for %s on %s: %r" % (local, node.name, sorted(rows))
        data = configured_directories(node)
        assert data & set(rows), "no row for a directory of data_file_directories on %s: %r" % (node.name, sorted(rows))

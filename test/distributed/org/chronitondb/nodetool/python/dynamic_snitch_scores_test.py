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

import re
import time

from cassandra import ConsistencyLevel
from cassandra.query import SimpleStatement

from dtest import Tester

OFF_LINE = "The dynamic snitch is not enabled on this node"
SCORE = re.compile(r"^-?[0-9]+\.[0-9]{8}$")


def rows_of(stdout):
    """The rows the command printed under its header, each a pair of the address and the score."""
    lines = [line.rstrip() for line in stdout.splitlines() if line.strip()]
    assert lines, "the output %r" % stdout
    assert lines[0].split() == ["Endpoint", "Score"], "the header of %r" % stdout
    rows = []
    for line in lines[1:]:
        address, score = line.split()
        assert SCORE.match(score), "the score of %r" % line
        rows.append((address, score))
    scores = [float(score) for _, score in rows]
    assert scores == sorted(scores), "the order of %r" % rows
    return rows


class TestDynamicSnitchScores(Tester):
    """The command on real node processes of one host."""

    def read_until_every_node_has_a_row(self, cluster):
        node1 = cluster.nodelist()[0]
        session = self.patient_cql_connection(node1)
        session.execute("CREATE KEYSPACE ks WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 3}")
        session.execute("CREATE TABLE ks.t (pk int PRIMARY KEY, v int)")
        for pk in range(20):
            session.execute(SimpleStatement("INSERT INTO ks.t (pk, v) VALUES (%d, %d)" % (pk, pk),
                                            consistency_level=ConsistencyLevel.ALL))
        addresses = sorted(node.address() for node in cluster.nodelist())
        deadline = time.time() + 60
        while True:
            for pk in range(20):
                session.execute(SimpleStatement("SELECT v FROM ks.t WHERE pk = %d" % pk,
                                                consistency_level=ConsistencyLevel.ALL))
            stdout = node1.nodetool("dynamicsnitchscores").stdout
            if not stdout.startswith("The dynamic snitch on this node does not hold any scores"):
                rows = rows_of(stdout)
                if sorted(address for address, _ in rows) == addresses:
                    return node1
            assert time.time() < deadline, "no row for each node in %r" % stdout
            time.sleep(1)

    def test_a_node_shows_a_score_for_each_node_it_read_from(self):
        self.cluster.populate(3).start()
        self.read_until_every_node_has_a_row(self.cluster)

    def test_print_port_adds_the_storage_port(self):
        self.cluster.populate(3).start()
        node1 = self.read_until_every_node_has_a_row(self.cluster)
        ports = {node.network_interfaces["storage"][0]: node.network_interfaces["storage"][1] for node in self.cluster.nodelist()}
        stdout = node1.nodetool("-pp dynamicsnitchscores").stdout
        rows = rows_of(stdout)
        assert len(rows) == len(ports), "the rows of %r" % stdout
        for address, _ in rows:
            host, port = address.rsplit(":", 1)
            assert host in ports and int(port) == ports[host], "the address %r" % address

    def test_a_node_started_with_the_snitch_off_prints_the_off_line(self):
        self.cluster.set_configuration_options(values={"dynamic_snitch": False})
        self.cluster.populate(1).start()
        stdout = self.cluster.nodelist()[0].nodetool("dynamicsnitchscores").stdout
        assert [line.rstrip() for line in stdout.splitlines() if line.strip()] == [OFF_LINE]

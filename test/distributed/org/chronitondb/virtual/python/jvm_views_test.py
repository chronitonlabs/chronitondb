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

import time

import pytest
from ccmlib.node import ToolError

from dtest import Tester

POOLS = "system_views.jvm_memory_pools"
COLLECTORS = "system_views.jvm_garbage_collectors"
POOL_COLUMNS = ["name", "committed_bytes", "max_bytes", "type", "used_bytes"]
COLLECTOR_COLUMNS = ["name", "collection_count", "collection_time_millis"]


def table_of(output):
    """The header and the rows of the one table cqlsh printed, each a list of its cells."""
    lines = output.splitlines()
    start = next(i for i, line in enumerate(lines) if line.strip().startswith("name") and "|" in line)
    header = [cell.strip() for cell in lines[start].split("|")]
    assert set(lines[start + 1].strip()) <= {"-", "+"}, "the line under the header of %r" % output
    rows = []
    for line in lines[start + 2:]:
        if not line.strip():
            break
        rows.append([cell.strip() for cell in line.split("|")])
    count = next(line for line in lines[start + 2:] if line.strip().startswith("(") and line.strip().endswith(" rows)"))
    assert count.strip() == "(%d rows)" % len(rows), "the row count of %r" % output
    return header, rows


def assert_pools(output):
    header, rows = table_of(output)
    assert header == POOL_COLUMNS
    assert rows, "the pools of the node"
    names = [row[0] for row in rows]
    assert len(names) == len(set(names)), "each pool once in %r" % names
    types = {row[3] for row in rows}
    assert types == {"HEAP", "NON_HEAP"}, "the types of the pools %r" % types
    for name, committed, maximum, kind, used in rows:
        if used == "null":
            assert committed == "null" and maximum == "null", "the sizes of %s" % name
        else:
            assert 0 <= int(used) <= int(committed), "used and committed of %s" % name
            assert int(maximum) >= -1, "max_bytes of %s" % name
    return names


def assert_collectors(output):
    header, rows = table_of(output)
    assert header == COLLECTOR_COLUMNS
    assert rows, "the collectors of the node"
    names = [row[0] for row in rows]
    assert len(names) == len(set(names)), "each collector once in %r" % names
    for name, count, millis in rows:
        assert int(count) >= -1 and int(millis) >= -1, "the values of %s" % name
    return names


def refusal(node, statement, options=None):
    """What cqlsh prints on its error stream for a statement the node refuses."""
    with pytest.raises(ToolError) as refused:
        node.run_cqlsh(cmds=statement, cqlsh_options=options)
    return refused.value.stderr


def wait_for_login(node, options, timeout=60):
    """Waits until the node accepts a login with options, as it does once it has set up its roles."""
    deadline = time.time() + timeout
    while True:
        try:
            node.run_cqlsh(cmds="SELECT key FROM system.local", cqlsh_options=options)
            return
        except ToolError:
            if time.time() > deadline:
                raise
            time.sleep(1)


class TestJvmViews(Tester):
    """Both views of a node read with cqlsh on a cluster of two real node processes."""

    def test_cqlsh_reads_and_describes_both_views_on_each_node(self):
        self.cluster.populate(2).start()
        for node in self.cluster.nodelist():
            assert_pools(node.run_cqlsh(cmds="SELECT * FROM " + POOLS).stdout)
            assert_collectors(node.run_cqlsh(cmds="SELECT * FROM " + COLLECTORS).stdout)

            described = node.run_cqlsh(cmds="DESCRIBE TABLE " + POOLS).stdout
            assert "VIRTUAL TABLE system_views.jvm_memory_pools (" in described
            assert "name text PRIMARY KEY," in described
            for column in ["committed_bytes bigint", "max_bytes bigint", "type text", "used_bytes bigint"]:
                assert column in described
            described = node.run_cqlsh(cmds="DESCRIBE TABLE " + COLLECTORS).stdout
            assert "VIRTUAL TABLE system_views.jvm_garbage_collectors (" in described
            for column in ["name text PRIMARY KEY,", "collection_count bigint", "collection_time_millis bigint"]:
                assert column in described

            keyspace = node.run_cqlsh(cmds="DESCRIBE KEYSPACE system_views").stdout
            assert "VIRTUAL TABLE system_views.jvm_memory_pools (" in keyspace
            assert "VIRTUAL TABLE system_views.jvm_garbage_collectors (" in keyspace
            assert "VIRTUAL TABLE system_views.settings (" in keyspace
            tables = node.run_cqlsh(cmds="USE system_views; DESCRIBE TABLES").stdout.split()
            assert "jvm_memory_pools" in tables and "jvm_garbage_collectors" in tables and "settings" in tables

            # One row by its name.
            name = assert_collectors(node.run_cqlsh(cmds="SELECT * FROM " + COLLECTORS).stdout)[0]
            assert [row[0] for row in table_of(node.run_cqlsh(cmds="SELECT * FROM %s WHERE name = '%s'" % (COLLECTORS, name)).stdout)[1]] == [name]

    def test_cqlsh_shows_each_refusal_of_a_write(self):
        self.cluster.populate(2).start()
        node = self.cluster.nodelist()[1]
        for view, insert in [(POOLS, "(name, type) VALUES ('x', 'HEAP')"), (COLLECTORS, "(name, collection_count) VALUES ('x', 1)")]:
            assert "Modification is not supported by table " + view in refusal(node, "INSERT INTO %s %s" % (view, insert))
            assert "Modification is not supported by table " + view in refusal(node, "DELETE FROM %s WHERE name = 'x'" % view)
            assert "Truncation is not supported by table " + view in refusal(node, "TRUNCATE " + view)
            assert "system_views keyspace is not user-modifiable" in refusal(node, "DROP TABLE " + view)
        assert_pools(node.run_cqlsh(cmds="SELECT * FROM " + POOLS).stdout)

    def test_both_views_after_a_node_process_restarts(self):
        self.cluster.populate(2).start()
        node = self.cluster.nodelist()[0]
        before = sorted(assert_pools(node.run_cqlsh(cmds="SELECT * FROM " + POOLS).stdout))
        node.stop(wait_other_notice=True)
        assert_pools(self.cluster.nodelist()[1].run_cqlsh(cmds="SELECT * FROM " + POOLS).stdout)
        node.start(wait_for_binary_proto=True)
        # The same JVM options give the same pools after the restart.
        assert sorted(assert_pools(node.run_cqlsh(cmds="SELECT * FROM " + POOLS).stdout)) == before
        assert_collectors(node.run_cqlsh(cmds="SELECT * FROM " + COLLECTORS).stdout)

    def test_cqlsh_with_authentication_and_authorization_on(self):
        self.cluster.set_configuration_options(values={"authenticator": "PasswordAuthenticator",
                                                       "authorizer": "CassandraAuthorizer",
                                                       "permissions_validity": "0ms",
                                                       "roles_validity": "0ms"})
        self.cluster.populate(2).start()
        node = self.cluster.nodelist()[0]
        # The default superuser of a new cluster, as Apache Cassandra creates it.
        superuser = ["-u", "cassandra", "-p", "cassandra"]
        wait_for_login(node, superuser)
        node.run_cqlsh(cmds="CREATE ROLE reader WITH LOGIN = true AND PASSWORD = 'secret'; "
                            "GRANT SELECT ON " + POOLS + " TO reader; "
                            "CREATE ROLE nobody WITH LOGIN = true AND PASSWORD = 'secret'",
                       cqlsh_options=superuser)

        for each in self.cluster.nodelist():
            assert_pools(each.run_cqlsh(cmds="SELECT * FROM " + POOLS, cqlsh_options=superuser).stdout)
            assert_collectors(each.run_cqlsh(cmds="SELECT * FROM " + COLLECTORS, cqlsh_options=superuser).stdout)
            reader = ["-u", "reader", "-p", "secret"]
            assert_pools(each.run_cqlsh(cmds="SELECT * FROM " + POOLS, cqlsh_options=reader).stdout)
            assert "User reader has no SELECT permission on <table %s> or any of its parents" % COLLECTORS \
                in refusal(each, "SELECT * FROM " + COLLECTORS, reader)
            nobody = ["-u", "nobody", "-p", "secret"]
            for view in [POOLS, COLLECTORS]:
                assert "User nobody has no SELECT permission on <table %s> or any of its parents" % view \
                    in refusal(each, "SELECT * FROM " + view, nobody)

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
import uuid

from cassandra import ConsistencyLevel
from cassandra.query import SimpleStatement
from ccmlib.node import ToolError
from flaky import flaky

from dtest import Tester
from tools.jmxutils import apply_jmx_authentication

COMMAND = "dynamicsnitchscores"
NO_SCORES_LINE = "The dynamic snitch on this node does not hold any scores"
SCORE = re.compile(r"^-?[0-9]+\.[0-9]{8}$")

# The four pairs of a permission and an MBean that a role needs to run the command. They are the pairs of
# DynamicSnitchScoresJmxGrantsTest.FOUR, written here again because a Python file cannot read a Java constant.
# Where those four change, these change with them.
FOUR = [("DESCRIBE", "java.lang:type=Memory"),
        ("DESCRIBE", "java.lang:type=Runtime"),
        ("SELECT", "org.apache.cassandra.db:type=EndpointSnitchInfo"),
        ("SELECT", "org.apache.cassandra.db:type=DynamicEndpointSnitch")]

ALL_FOUR = "snitch_scores_all_four"

# Worked out at each run, so no password is written in the test.
PASSWORD = uuid.uuid4().hex


def lines_of(text):
    return [line.rstrip() for line in (text or "").splitlines() if line.strip()]


def rows_of(stdout):
    """The rows the command printed under its header, each a pair of the address and the score."""
    lines = lines_of(stdout)
    assert lines, "the output %r" % stdout
    assert lines[0].split() == ["Endpoint", "Score"], "the header of %r" % stdout
    rows = []
    for line in lines[1:]:
        address, score = line.split()
        assert SCORE.match(score), "the score of %r" % line
        rows.append((address, score))
    return rows


def assert_no_scores_printed(stdout, role):
    """A refused run prints neither the header nor a row on its standard output."""
    for line in lines_of(stdout):
        assert line.split()[:1] != ["Endpoint"], "the header in what the run of %s printed: %r" % (role, stdout)
        assert not SCORE.match(line.split()[-1]), "a row in what the run of %s printed: %r" % (role, stdout)


def role_without(left):
    """The name of the role that has every pair of the four but the one left out."""
    return ("snitch_scores_without_%s_%s" % (left[0], re.sub("[^A-Za-z]", "_", left[1]))).lower()


class TestDynamicSnitchScoresJmxGrants(Tester):
    """
    The command run by roles that log in over JMX with a password, on node 1 of three real node processes.

    Each test function runs once. Tester of cassandra-dtest runs a function a second time when the first run ends
    in a timeout of ccm or of the driver, so a slow start would pass unseen. Here such a timeout fails the test.
    """

    def prepare(self):
        """
        Three nodes with password login and the authoriser that reads the grants of a role, each with login and
        authorisation on JMX. Returns node 1 and a session as the default superuser that sends every statement
        to node 1.
        """
        self.cluster.set_configuration_options(values={
            "authenticator": "org.apache.cassandra.auth.PasswordAuthenticator",
            "authorizer": "org.apache.cassandra.auth.CassandraAuthorizer"})
        self.cluster.populate(3)
        # No configuration is set after this point, since that would put the env file of the line back.
        for node in self.cluster.nodelist():
            apply_jmx_authentication(node)
        self.cluster.start()
        # A TimeoutError here fails the test before any login.
        self.cluster.wait_for_any_log("Created default superuser", 25)
        node1 = self.cluster.nodelist()[0]
        session = self.patient_exclusive_cql_connection(node1, user="cassandra", password="cassandra")
        return node1, session

    @staticmethod
    def make_role(session, role, grants):
        """Makes a role that can log in and is no superuser, and grants it each of the pairs given."""
        session.execute("CREATE ROLE %s WITH PASSWORD = '%s' AND LOGIN = true AND SUPERUSER = false" % (role, PASSWORD))
        for permission, mbean in grants:
            session.execute("GRANT %s ON MBEAN '%s' TO %s" % (permission, mbean, role))

    @staticmethod
    def run_as(node, role, password):
        """Runs the command on the node as the role. Returns the exit status, the standard output and the standard error."""
        try:
            result = node.nodetool("-u %s -pw %s %s" % (role, password, COMMAND))
            return result.rc, result.stdout, result.stderr
        except ToolError as e:
            return e.exit_status, e.stdout, e.stderr

    @flaky(max_runs=1)
    def test_a_role_with_the_four_permissions_sees_the_scores(self):
        node1, session = self.prepare()
        self.make_role(session, ALL_FOUR, FOUR)

        # A node whose env file was not rewritten would take any password. This run shows that login is on.
        wrong = uuid.uuid4().hex
        status, stdout, stderr = self.run_as(node1, ALL_FOUR, wrong)
        assert status == 1, "the exit status %r of a run with a wrong password, stderr %r" % (status, stderr)
        assert "Provided username %s and/or password are incorrect" % ALL_FOUR in (stderr or ""), \
            "the standard error %r of a run with a wrong password" % stderr
        assert_no_scores_printed(stdout, ALL_FOUR)

        session.execute("CREATE KEYSPACE ks WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 3}")
        session.execute("CREATE TABLE ks.t (pk int PRIMARY KEY, v int)")
        for pk in range(20):
            session.execute(SimpleStatement("INSERT INTO ks.t (pk, v) VALUES (%d, %d)" % (pk, pk),
                                            consistency_level=ConsistencyLevel.ALL))
        addresses = sorted(node.address() for node in self.cluster.nodelist())
        deadline = time.time() + 60
        while True:
            for pk in range(20):
                session.execute(SimpleStatement("SELECT v FROM ks.t WHERE pk = %d" % pk,
                                                consistency_level=ConsistencyLevel.ALL))
            status, stdout, stderr = self.run_as(node1, ALL_FOUR, PASSWORD)
            assert status == 0, "the exit status %r of a run of %s, stderr %r" % (status, ALL_FOUR, stderr)
            if lines_of(stdout) != [NO_SCORES_LINE]:
                rows = rows_of(stdout)
                if sorted(address for address, _ in rows) == addresses:
                    return
            assert time.time() < deadline, "no row for each node in %r" % stdout
            time.sleep(1)

    @flaky(max_runs=1)
    def test_a_role_that_lacks_one_of_the_four_is_refused(self):
        node1, session = self.prepare()
        for left in FOUR:
            self.make_role(session, role_without(left), [pair for pair in FOUR if pair != left])

        for left in FOUR:
            role = role_without(left)
            status, stdout, stderr = self.run_as(node1, role, PASSWORD)
            stderr_lines = lines_of(stderr)
            if left[0] == "DESCRIBE":
                # nodetool reads the two MBeans of the JVM when it connects, so the role is refused there.
                assert status == 1, "the exit status %r of the run of %s, stderr %r" % (status, role, stderr)
                assert any(line.startswith("nodetool: Failed to connect to")
                           and "SecurityException: 'Access Denied'" in line for line in stderr_lines), \
                    "the standard error %r of the run of %s" % (stderr, role)
            else:
                # The role connects and is refused when the command reads a snitch MBean.
                assert status == 2, "the exit status %r of the run of %s, stderr %r" % (status, role, stderr)
                assert "error: Access Denied" in stderr_lines, "the standard error %r of the run of %s" % (stderr, role)
            assert_no_scores_printed(stdout, role)

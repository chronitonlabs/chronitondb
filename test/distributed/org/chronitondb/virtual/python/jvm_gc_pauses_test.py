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

import glob
import logging
import os
import re
import time

import pytest
from cassandra.concurrent import execute_concurrent_with_args
from ccmlib.node import ToolError

from dtest import Tester

logger = logging.getLogger(__name__)

TABLE = "system_views.jvm_gc_pauses"
COLLECTORS = "system_views.jvm_garbage_collectors"
PAUSE_COLUMNS = ["interval_millis", "pause_count", "total_pause_millis", "max_pause_millis"]

# The columns that nodetool gcstats prints, in the order it prints them.
GCSTATS_COLUMNS = ["Interval (ms)", "Max GC Elapsed (ms)", "Total GC Elapsed (ms)", "Stdev GC Elapsed (ms)",
                   "GC Reclaimed (MB)", "Collections", "Direct Memory Bytes"]

# How long a test writes rows to make the JVM of a node collect, and the rows of one round of writes.
COLLECTION_WAIT_SECONDS = 120
ROWS_PER_ROUND = 200
VALUE_BYTES = 128 << 10

DISABLE_MBEAN_REGISTRATION = "-Dorg.apache.cassandra.disable_mbean_registration=true"
FOREGROUND = "-Dcassandra-foreground=yes"

# The first line of the stack trace the JDK writes for a NullPointerException, and the first frame below it when
# the listener threw it.
NULL_POINTER = re.compile(r"(^|\s)java\.lang\.NullPointerException(:|$)")
HANDLE_NOTIFICATION_FRAME = "at org.apache.cassandra.service.GCInspector.handleNotification("


# The line's runner copies only the test files that a change adds or changes into cassandra-dtest, each on its own,
# so this file holds its own parser of the table that cqlsh prints.


def rows_of(output, first_column):
    """The rows of the one table cqlsh printed, each a dict of its cells by column name."""
    lines = output.splitlines()
    start = next(i for i, line in enumerate(lines) if line.strip().startswith(first_column) and "|" in line)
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


def read_pauses(node):
    """Reads the table on the node with cqlsh. Returns the four values of its one row, by column name."""
    rows = rows_of(node.run_cqlsh(cmds="SELECT * FROM " + TABLE).stdout, "key")
    assert len(rows) == 1, "the rows of %s: %r" % (node.name, rows)
    row = rows[0]
    assert row["key"] == "local", "the key of the row of %s: %r" % (node.name, row)
    values = {column: int(row[column]) for column in PAUSE_COLUMNS}
    for column, value in values.items():
        assert value >= 0, "%s of %s: %r" % (column, node.name, values)
    assert values["max_pause_millis"] <= values["total_pause_millis"], "the values of %s: %r" % (node.name, values)
    if values["pause_count"] == 0:
        assert values["total_pause_millis"] == 0 and values["max_pause_millis"] == 0, \
            "the values of %s with no pause: %r" % (node.name, values)
    return values


def gcstats(node):
    """Runs nodetool gcstats on the node. Returns each value it printed, by the name of its column."""
    stdout = node.nodetool("gcstats").stdout
    lines = [line for line in stdout.splitlines() if line.strip()]
    start = next(i for i, line in enumerate(lines) if "Interval (ms)" in line)
    for column in GCSTATS_COLUMNS:
        assert column in lines[start], "the header of %r" % stdout
    values = lines[start + 1].split()
    assert len(values) == len(GCSTATS_COLUMNS), "the values of %r" % stdout
    # The deviation is NaN where the interval held no collection, which float reads.
    return dict(zip(GCSTATS_COLUMNS, [float(value) for value in values]))


def collection_count(node):
    """The sum of collection_count over the collectors of the node, as the collectors view gives it to cqlsh."""
    rows = rows_of(node.run_cqlsh(cmds="SELECT * FROM " + COLLECTORS).stdout, "name")
    assert rows, "the collectors of %s" % node.name
    return sum(int(row["collection_count"]) for row in rows if int(row["collection_count"]) >= 0)


def garbage_table(session):
    """Makes the table of the test that each node holds, and returns the prepared statement that writes to it."""
    session.execute("CREATE KEYSPACE IF NOT EXISTS ks WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 2}")
    session.execute("CREATE TABLE IF NOT EXISTS ks.garbage (pk int PRIMARY KEY, v blob)")
    return session.prepare("INSERT INTO ks.garbage (pk, v) VALUES (?, ?)")


def write_round(session, insert):
    """Writes one round of rows through the session. Each round writes over the keys of the last one."""
    execute_concurrent_with_args(session, insert, [(pk, os.urandom(VALUE_BYTES)) for pk in range(ROWS_PER_ROUND)],
                                 concurrency=16)


def newest_stderr_file(node):
    """The file to which ccm wrote the standard error of the last process it started for the node."""
    files = glob.glob(os.path.join(node.log_directory(), "startup-*-stderr.log"))
    assert files, "no standard error file in %s" % node.log_directory()
    return max(files, key=lambda path: float(os.path.basename(path)[len("startup-"):-len("-stderr.log")]))


def handle_notification_traces(path, offset=0):
    """How many stack traces of a NullPointerException thrown in GCInspector.handleNotification the file holds after offset."""
    with open(path, "rb") as f:
        f.seek(offset)
        lines = f.read().decode("utf-8", "replace").splitlines()
    count = 0
    for i, line in enumerate(lines):
        if NULL_POINTER.search(line) and not line.strip().startswith("at ") and i + 1 < len(lines) \
                and lines[i + 1].strip().startswith(HANDLE_NOTIFICATION_FRAME):
            count += 1
    return count


class TestJvmGcPauses(Tester):
    """The garbage collection pauses table on two real node processes on one host."""

    def test_cqlsh_reads_and_describes_the_table_on_each_node(self):
        self.cluster.populate(2).start()
        for node in self.cluster.nodelist():
            read_pauses(node)
            described = node.run_cqlsh(cmds="DESCRIBE TABLE " + TABLE).stdout
            assert "VIRTUAL TABLE %s (" % TABLE in described, "the description on %s: %r" % (node.name, described)
            for column in ["key text PRIMARY KEY,"] + ["%s bigint" % column for column in PAUSE_COLUMNS]:
                assert column in described, "%s in the description on %s: %r" % (column, node.name, described)
            keyspace = node.run_cqlsh(cmds="DESCRIBE KEYSPACE system_views").stdout
            assert "VIRTUAL TABLE %s (" % TABLE in keyspace, "the keyspace on %s: %r" % (node.name, keyspace)

    def test_a_read_of_the_table_leaves_the_gcstats_interval(self):
        self.cluster.populate(2).start()
        node = self.cluster.nodelist()[0]
        gcstats(node)
        time.sleep(10)
        read_pauses(node)
        stats = gcstats(node)
        assert stats["Interval (ms)"] >= 10000, "the interval of gcstats after a read of the table: %r" % stats

    def test_gcstats_leaves_the_interval_of_the_table(self):
        self.cluster.populate(2).start()
        node = self.cluster.nodelist()[0]
        read_pauses(node)
        time.sleep(10)
        gcstats(node)
        values = read_pauses(node)
        assert values["interval_millis"] >= 10000, "the interval of the table after a run of gcstats: %r" % values

    def test_a_real_collection_reaches_the_table_and_gcstats(self):
        self.cluster.populate(2).start()
        node = self.cluster.nodelist()[0]
        session = self.patient_exclusive_cql_connection(node)
        insert = garbage_table(session)

        read_pauses(node)
        # This run ends the interval of gcstats that started before the first read of the table.
        gcstats(node)
        deadline = time.monotonic() + COLLECTION_WAIT_SECONDS
        while True:
            write_round(session, insert)
            stats = gcstats(node)
            if stats["Collections"] > 0:
                break
            assert time.monotonic() < deadline, "no collection on %s within %d seconds: %r" % (node.name, COLLECTION_WAIT_SECONDS, stats)
        # The interval of the table started before the last run of gcstats started and ends after it ended.
        values = read_pauses(node)
        assert values["pause_count"] >= stats["Collections"], "the table %r and gcstats %r" % (values, stats)
        assert values["total_pause_millis"] >= stats["Total GC Elapsed (ms)"], "the table %r and gcstats %r" % (values, stats)
        assert values["max_pause_millis"] >= stats["Max GC Elapsed (ms)"], "the table %r and gcstats %r" % (values, stats)

    def test_a_restarted_node_starts_a_new_interval(self):
        self.cluster.populate(2).start()
        node = self.cluster.nodelist()[0]
        noted = time.monotonic()
        node.stop(wait_other_notice=True)
        node.start(wait_for_binary_proto=True)
        values = read_pauses(node)
        since_note = (time.monotonic() - noted) * 1000
        assert values["interval_millis"] <= since_note, \
            "the interval of the first read after the restart %r, %d ms since the stop" % (values, since_note)

    def test_mbean_registration_off_on_real_nodes(self):
        # Where the JVM tells the thread that notifies a collection of an AssertionError, the node may log it.
        self.fixture_dtest_setup.ignore_log_patterns = ["AssertionError"]
        self.cluster.populate(2)
        node1, node2 = self.cluster.nodelist()
        node1.start(jvm_args=[DISABLE_MBEAN_REGISTRATION], wait_for_binary_proto=True)
        node2.start(jvm_args=[DISABLE_MBEAN_REGISTRATION, FOREGROUND], wait_for_binary_proto=True)

        # A session bound to each node, and the statement that writes to the table of the test on it.
        sessions = {node.name: self.patient_exclusive_cql_connection(node) for node in (node1, node2)}
        garbage_table(sessions[node1.name])
        inserts = {name: session.prepare("INSERT INTO ks.garbage (pk, v) VALUES (?, ?)") for name, session in sessions.items()}

        stderr_files = {}
        stderr_marks = {}
        log_marks = {}
        reads = {}
        collections = {}
        for node in (node1, node2):
            session = sessions[node.name]
            insert = inserts[node.name]
            stderr_files[node.name] = newest_stderr_file(node)
            stderr_marks[node.name] = os.path.getsize(stderr_files[node.name])
            log_marks[node.name] = node.mark_log()

            first = read_pauses(node)
            before = collection_count(node)
            deadline = time.monotonic() + COLLECTION_WAIT_SECONDS
            while True:
                write_round(session, insert)
                collections[node.name] = collection_count(node) - before
                if collections[node.name] >= 2 or time.monotonic() > deadline:
                    break
            reads[node.name] = [first, read_pauses(node)]

        # What a real node shows of the two points the listener leaves open. These are reported and fail nothing.
        after_mark = handle_notification_traces(stderr_files[node2.name], stderr_marks[node2.name])
        logger.info("%s wrote %d stack traces of a NullPointerException in GCInspector.handleNotification after the mark",
                    node2.name, after_mark)
        for node in (node1, node2):
            lines = [line.rstrip() for line, _ in node.grep_log("AssertionError")]
            later = [line.rstrip() for line, _ in node.grep_log("AssertionError", from_mark=log_marks[node.name])]
            logger.info("%s has %d log lines that name an AssertionError, %d of them after the mark: %r",
                        node.name, len(lines), len(later), lines)

        for node in (node1, node2):
            assert collections[node.name] >= 2, "%d collections on %s within %d seconds" % (collections[node.name], node.name, COLLECTION_WAIT_SECONDS)
            for values in reads[node.name]:
                assert values["pause_count"] == 0, "a read on %s: %r" % (node.name, values)
            with pytest.raises(ToolError):
                node.nodetool("gcstats")
            assert not node.grep_log("Unable to start GCInspector"), "the WARN line of a listener that did not start on %s" % node.name

        grown = os.path.getsize(stderr_files[node1.name])
        assert grown == stderr_marks[node1.name], \
            "the standard error file of %s grew after the mark from %d to %d bytes" % (node1.name, stderr_marks[node1.name], grown)
        assert handle_notification_traces(stderr_files[node2.name]) >= 1, \
            "no stack trace of a NullPointerException in GCInspector.handleNotification in %s" % stderr_files[node2.name]

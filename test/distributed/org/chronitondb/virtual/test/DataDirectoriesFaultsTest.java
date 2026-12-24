/*
 * Copyright 2026 AxonOps Limited
 * SPDX-License-Identifier: Apache-2.0
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */


package org.chronitondb.virtual.test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import com.datastax.driver.core.PreparedStatement;
import com.datastax.driver.core.ResultSetFuture;
import com.datastax.driver.core.Row;
import com.datastax.driver.core.Session;
import com.datastax.driver.core.SimpleStatement;
import com.datastax.driver.core.Statement;
import com.datastax.driver.core.exceptions.InvalidQueryException;
import com.datastax.driver.core.exceptions.NoHostAvailableException;
import com.datastax.driver.core.exceptions.OverloadedException;
import com.datastax.driver.core.exceptions.ServerError;
import net.bytebuddy.ByteBuddy;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.dynamic.loading.ClassLoadingStrategy;
import org.apache.cassandra.concurrent.ExecutorPlus;
import org.apache.cassandra.config.DatabaseDescriptor;
import org.apache.cassandra.cql3.QueryProcessor;
import org.apache.cassandra.cql3.UntypedResultSet;
import org.apache.cassandra.distributed.Cluster;
import org.apache.cassandra.distributed.api.IInvokableInstance;
import org.apache.cassandra.distributed.test.TestBaseImpl;
import org.apache.cassandra.distributed.util.SingleHostLoadBalancingPolicy;
import org.apache.cassandra.gms.Gossiper;
import org.apache.cassandra.io.util.FileStoreUtils;
import org.apache.cassandra.io.util.PathUtils;
import org.apache.cassandra.locator.InetAddressAndPort;
import org.apache.cassandra.service.StorageService;
import org.chronitondb.virtual.DataDirectoriesTable;
import org.slf4j.LoggerFactory;

import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.takesArguments;
import static org.apache.cassandra.concurrent.ExecutorFactory.Global.executorFactory;
import static org.apache.cassandra.distributed.api.Feature.GOSSIP;
import static org.apache.cassandra.distributed.api.Feature.NATIVE_PROTOCOL;
import static org.apache.cassandra.distributed.api.Feature.NETWORK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.fail;
import static org.chronitondb.virtual.test.JvmViewsDriverTest.withSession;

/**
 * The errors of a read of the data directories table, two reads at once, a node that is down or restarted, and a
 * read that another node sends, each shown to the clients of a node of a cluster of two through the Java driver.
 * A stand in on node 1 holds or fails the calls by which the table asks a file store for a size, since the file
 * system of a test host cannot be made to stop answering or to refuse a size. Node 1 runs under the disk failure
 * policy {@code stop_paranoid}, so a failed read that made the node act on it would stop its transports.
 */
public class DataDirectoriesFaultsTest extends TestBaseImpl
{
    private static final String TABLE = "system_views." + DataDirectoriesTable.TABLE_NAME;
    private static final String READ_ALL = "SELECT * FROM " + TABLE;
    // The two texts a client reads are written out here and not taken from the table class, so a change of either
    // text fails this test, as the reference page and the design record give them.
    private static final String REFUSED = "Cannot read system_views.data_directories: an earlier read of the table still runs on this node";
    private static final String FAILED = "Cannot read the space of data directory ";
    private static final String FAULT = "the stand in of the test refuses this size";
    private static final String LOGGER = "org.chronitondb.virtual.test.DataDirectoriesFaultsTest";
    private static final Pattern ENTRY = Pattern.compile("^(TRACE|DEBUG|INFO|WARN|ERROR)\\s");
    private static final long WAIT_SECONDS = 10;
    private static final int HELD_READ_TIMEOUT_MILLIS = 300_000;

    private static Cluster cluster;

    @BeforeClass
    public static void startCluster() throws IOException
    {
        cluster = Cluster.build(2)
                         .withConfig(config -> {
                             config.with(GOSSIP, NETWORK, NATIVE_PROTOCOL);
                             if (config.num() == 1)
                                 config.set("disk_failure_policy", "stop_paranoid");
                         })
                         .withInstanceInitializer(StandIn::install)
                         .start();
    }

    @AfterClass
    public static void closeCluster()
    {
        if (cluster != null)
            cluster.close();
    }

    @Test
    public void testARefusedReadReachesTheClientOfANodeAsTheOverloadedErrorAndIsNotLogged() throws Exception
    {
        IInvokableInstance node1 = cluster.get(1);
        Set<String> rowsOfNode1 = directoriesOf(node1);
        Set<String> rowsOfNode2 = directoriesOf(cluster.get(2));
        String before = "The test marks the log before the refused reads " + System.nanoTime();
        String after = "The test marks the log after the refused reads " + System.nanoTime();
        try (Client first = new Client(node1);
             Client second = new Client(node1);
             Client third = new Client(cluster.get(2)))
        {
            PreparedStatement prepared = second.session.prepare(READ_ALL);
            setState(StandIn.WAIT);
            ResultSetFuture held = first.session.executeAsync(heldRead());
            assertThat(callWaits()).as("a call of the first read waits at the stand in").isTrue();

            long mark = node1.logs().mark();
            writeEntry(before);
            assertRefused(() -> read(second.session, new SimpleStatement(READ_ALL)));
            assertRefused(() -> read(second.session, prepared.bind()));
            writeEntry(after);

            List<String> log = node1.logs().grep(mark, "^").getResult();
            int start = indexOf(log, before);
            int end = indexOf(log, after);
            assertThat(start).as("the entry the test wrote before the refused reads, in the log of node 1").isGreaterThanOrEqualTo(0);
            assertThat(end).as("the entry the test wrote after the refused reads, after the first one").isGreaterThan(start);
            for (String line : log.subList(start + 1, end))
                assertThat(line).as("an entry of node 1 while it refused two reads").doesNotStartWith("WARN").doesNotStartWith("ERROR");

            assertThat(pathsOf(read(third.session, new SimpleStatement(READ_ALL)))).as("the rows of node 2 while node 1 holds a read")
                                                                                 .containsExactlyInAnyOrderElementsOf(rowsOfNode2);
            signal();
            assertThat(pathsOf(held.getUninterruptibly(WAIT_SECONDS, TimeUnit.SECONDS))).as("the rows of the read that waited")
                                                                                       .containsExactlyInAnyOrderElementsOf(rowsOfNode1);
        }
        finally
        {
            setState(StandIn.FIRST);
        }
    }

    @Test
    public void testAFailedReadReachesTheClientOfANodeAsAnErrorThatNamesTheDirectory() throws Exception
    {
        IInvokableInstance node1 = cluster.get(1);
        Set<String> rowsOfNode1 = directoriesOf(node1);
        Set<String> rowsOfNode2 = directoriesOf(cluster.get(2));
        String oneDirectory = rowsOfNode1.iterator().next();
        assertThat(node1.callOnInstance(() -> DatabaseDescriptor.getDiskFailurePolicy().name())).as("the disk failure policy of node 1")
                                                                                               .isEqualTo("stop_paranoid");
        assertTransportsRun(node1, "before the failed reads");
        try (Client simple = new Client(node1);
             Client prepared = new Client(node1);
             Client byKey = new Client(node1);
             Client other = new Client(cluster.get(2)))
        {
            PreparedStatement statement = prepared.session.prepare(READ_ALL);
            setState(StandIn.FAIL);
            assertFailed(() -> read(simple.session, new SimpleStatement(READ_ALL)), rowsOfNode1);
            assertFailed(() -> read(prepared.session, statement.bind()), rowsOfNode1);
            assertFailed(() -> read(byKey.session, new SimpleStatement(READ_ALL + " WHERE path = ?", oneDirectory)), rowsOfNode1);
            assertTransportsRun(node1, "after the failed reads, under the policy stop_paranoid");

            assertThat(pathsOf(read(other.session, new SimpleStatement(READ_ALL)))).as("the rows of node 2 while node 1 cannot read a size")
                                                                                 .containsExactlyInAnyOrderElementsOf(rowsOfNode2);
        }
        finally
        {
            setState(StandIn.FIRST);
        }
        try (Client after = new Client(node1))
        {
            assertThat(pathsOf(read(after.session, new SimpleStatement(READ_ALL)))).as("the rows of node 1 after the failed reads")
                                                                                 .containsExactlyInAnyOrderElementsOf(rowsOfNode1);
        }
    }

    @Test
    public void testClientsThatReadANodeAtTheSameTimeGetTheRowsOrTheOverloadedError() throws Exception
    {
        int clients = 8;
        int readsEach = 50;
        IInvokableInstance node1 = cluster.get(1);
        Set<String> rowsOfNode1 = directoriesOf(node1);
        List<Client> eight = new ArrayList<>();
        ExecutorPlus executor = executorFactory().pooled("DataDirectoriesClients", clients);
        try (Client ninth = new Client(node1))
        {
            for (int c = 0; c < clients; c++)
                eight.add(new Client(node1));

            setState(StandIn.WAIT);
            ResultSetFuture held = ninth.session.executeAsync(heldRead());
            assertThat(callWaits()).as("a call of the ninth read waits at the stand in").isTrue();
            CyclicBarrier together = new CyclicBarrier(clients);
            List<Future<Throwable>> refused = new ArrayList<>();
            for (Client client : eight)
            {
                refused.add(executor.submit(() -> {
                    together.await(WAIT_SECONDS, TimeUnit.SECONDS);
                    try
                    {
                        read(client.session, new SimpleStatement(READ_ALL));
                        return null;
                    }
                    catch (Throwable t)
                    {
                        return t;
                    }
                }));
            }
            for (Future<Throwable> each : refused)
                assertIsRefused(each.get(WAIT_SECONDS, TimeUnit.SECONDS));
            assertThat(node1.callOnInstance(() -> StandIn.calls.get())).as("the calls of the table at the stand in before the signal").isEqualTo(1);
            signal();
            assertThat(pathsOf(held.getUninterruptibly(WAIT_SECONDS, TimeUnit.SECONDS))).as("the rows of the ninth read")
                                                                                       .containsExactlyInAnyOrderElementsOf(rowsOfNode1);

            setState(StandIn.FIRST);
            CyclicBarrier again = new CyclicBarrier(clients);
            List<Future<Object>> done = new ArrayList<>();
            for (Client client : eight)
            {
                done.add(executor.submit(() -> {
                    again.await(WAIT_SECONDS, TimeUnit.SECONDS);
                    for (int r = 0; r < readsEach; r++)
                    {
                        try
                        {
                            assertThat(pathsOf(read(client.session, new SimpleStatement(READ_ALL)))).as("the rows of a read of node 1")
                                                                                                  .containsExactlyInAnyOrderElementsOf(rowsOfNode1);
                        }
                        catch (OverloadedException e)
                        {
                            assertIsRefused(e);
                        }
                    }
                    return null;
                }));
            }
            for (Future<Object> each : done)
                each.get(5, TimeUnit.MINUTES);

            assertThat(pathsOf(read(ninth.session, new SimpleStatement(READ_ALL)))).as("the rows of a read after the clients ended")
                                                                                 .containsExactlyInAnyOrderElementsOf(rowsOfNode1);
        }
        finally
        {
            setState(StandIn.FIRST);
            for (Client client : eight)
                client.close();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(1, TimeUnit.MINUTES)).isTrue();
        }
    }

    @Test
    public void testANodeAnswersWhileTheOtherNodeIsDown() throws Exception
    {
        IInvokableInstance node1 = cluster.get(1);
        IInvokableInstance node2 = cluster.get(2);
        Set<String> rowsOfNode1 = directoriesOf(node1);
        Set<String> rowsOfNode2 = directoriesOf(node2);
        node2.shutdown().get(2, TimeUnit.MINUTES);
        boolean stopped = true;
        try
        {
            assertThatThrownBy(() -> withSession(node2, session -> session.execute(READ_ALL))).as("a read of node 2 while it is stopped")
                                                                                            .isInstanceOf(NoHostAvailableException.class);
            try (Client client = new Client(node1))
            {
                List<Row> rows = read(client.session, new SimpleStatement(READ_ALL)).all();
                assertThat(pathsOf(rows)).as("the rows of node 1 while node 2 is down").containsExactlyInAnyOrderElementsOf(rowsOfNode1);
                assertTotalsOfTheJdk(rows);
            }
            node2.startup();
            stopped = false;
        }
        finally
        {
            if (stopped)
                node2.startup();
        }
        try (Client client = new Client(node2))
        {
            assertThat(pathsOf(read(client.session, new SimpleStatement(READ_ALL)))).as("the rows of node 2 after it started again")
                                                                                  .containsExactlyInAnyOrderElementsOf(rowsOfNode2);
        }
    }

    @Test
    public void testANodeAnswersAfterItsRestart() throws Exception
    {
        IInvokableInstance node2 = cluster.get(2);
        Set<String> rowsOfNode2 = directoriesOf(node2);
        List<String> before;
        try (Client client = new Client(node2))
        {
            before = pathsOf(read(client.session, new SimpleStatement(READ_ALL)));
        }
        assertThat(before).as("the rows of node 2 before its restart").containsExactlyInAnyOrderElementsOf(rowsOfNode2);

        node2.shutdown().get(2, TimeUnit.MINUTES);
        node2.startup();

        try (Client client = new Client(node2))
        {
            List<Row> rows = read(client.session, new SimpleStatement(READ_ALL)).all();
            assertThat(pathsOf(rows)).as("the rows of node 2 after its restart").containsExactlyInAnyOrderElementsOf(before);
            assertTotalsOfTheJdk(rows);

            String key = before.get(0);
            assertThat(pathsOf(read(client.session, new SimpleStatement(READ_ALL + " WHERE path = ?", key)))).as("a read by the key %s after the restart", key)
                                                                                                           .containsExactly(key);
        }
    }

    @Test
    public void testANodeAnswersAReadThatAnotherNodeSendsFromItsOwnDirectories() throws Exception
    {
        Set<String> rowsOfNode1 = directoriesOf(cluster.get(1));
        Set<String> rowsOfNode2 = directoriesOf(cluster.get(2));
        assertThat(rowsOfNode2).doesNotContainAnyElementsOf(rowsOfNode1);
        InetSocketAddress node2 = cluster.get(2).broadcastAddress();
        InetAddress host = node2.getAddress();
        int port = node2.getPort();
        long waitSeconds = WAIT_SECONDS;
        String query = READ_ALL;
        List<String> paths = cluster.get(1).callOnInstance(() -> {
            InetAddressAndPort to = InetAddressAndPort.getByAddressOverrideDefaults(host, port);
            org.apache.cassandra.utils.concurrent.Future<UntypedResultSet> answer = QueryProcessor.executeAsync(to, query);
            if (!answer.awaitUninterruptibly(waitSeconds, TimeUnit.SECONDS))
                throw new AssertionError("node 2 did not answer the read message within " + waitSeconds + " seconds");
            UntypedResultSet rows = answer.syncUninterruptibly().getNow();
            List<String> read = new ArrayList<>();
            for (UntypedResultSet.Row row : rows)
                read.add(row.getString("path"));
            return read;
        });
        assertThat(paths).as("the rows that node 2 answers to a read message of node 1").containsExactlyInAnyOrderElementsOf(rowsOfNode2);
    }

    @Test
    public void testWritesAndATruncationAreRefusedOnEachNodeOfTheCluster() throws Exception
    {
        String modification = "Modification is not supported by table " + TABLE;
        String truncation = "Truncation is not supported by table " + TABLE;
        for (IInvokableInstance node : cluster)
        {
            Set<String> rows = directoriesOf(node);
            try (Client client = new Client(node))
            {
                Session session = client.session;
                assertThatThrownBy(() -> read(session, new SimpleStatement("INSERT INTO " + TABLE + " (path, total_bytes, free_bytes) VALUES ('/x', 1, 1)")))
                    .as("an insert on node %s", node.config().num()).isInstanceOf(InvalidQueryException.class).hasMessageContaining(modification);
                assertThatThrownBy(() -> read(session, new SimpleStatement("UPDATE " + TABLE + " SET total_bytes = 1 WHERE path = '/x'")))
                    .as("an update on node %s", node.config().num()).isInstanceOf(InvalidQueryException.class).hasMessageContaining(modification);
                assertThatThrownBy(() -> read(session, new SimpleStatement("DELETE FROM " + TABLE + " WHERE path = '/x'")))
                    .as("a delete on node %s", node.config().num()).isInstanceOf(InvalidQueryException.class).hasMessageContaining(modification);
                assertThatThrownBy(() -> read(session, new SimpleStatement("TRUNCATE " + TABLE)))
                    .as("a truncation on node %s", node.config().num()).isInstanceOf(InvalidQueryException.class).hasMessageContaining(truncation);
                assertThat(pathsOf(read(session, new SimpleStatement(READ_ALL)))).as("the rows of node %s after the refused statements", node.config().num())
                                                                               .containsExactlyInAnyOrderElementsOf(rows);
            }
        }
    }

    /**
     * Holds or fails the calls by which the table asks a file store for a size, on the node it is installed on. A call
     * that the table class did not make goes to the method of Apache Cassandra unchanged in every state.
     */
    public static class StandIn
    {
        public static final int FIRST = 0;
        public static final int WAIT = 1;
        public static final int FAIL = 2;

        private static final String TABLE_CLASS = DataDirectoriesTable.class.getName();

        public static final AtomicInteger calls = new AtomicInteger();
        private static volatile int state = FIRST;
        private static volatile CountDownLatch waiting = new CountDownLatch(1);
        private static volatile CountDownLatch signal = new CountDownLatch(1);

        public static void install(ClassLoader loader, Integer node)
        {
            if (node != 1)
                return;
            new ByteBuddy().redefine(FileStoreUtils.class)
                           .visit(Advice.to(Enter.class).on(named("tryGetSpace").and(takesArguments(3))))
                           .make()
                           .load(loader, ClassLoadingStrategy.Default.INJECTION);
        }

        /** Sets a state, after it lets every call that waits go on, and counts the calls of the table from 0. */
        public static void set(int next)
        {
            signal.countDown();
            waiting = new CountDownLatch(1);
            signal = new CountDownLatch(1);
            calls.set(0);
            state = next;
        }

        /** Lets every call that waits go on, and every later call in this state too. */
        public static void signal()
        {
            signal.countDown();
        }

        /** Whether a call of the table waits, or starts to wait within {@code seconds}. */
        public static boolean awaitCall(long seconds)
        {
            try
            {
                return waiting.await(seconds, TimeUnit.SECONDS);
            }
            catch (InterruptedException e)
            {
                Thread.currentThread().interrupt();
                return false;
            }
        }

        /** The function that the method of Apache Cassandra applies to the file store, for the state the test set. */
        public static PathUtils.IOToLongFunction<FileStore> onCall(PathUtils.IOToLongFunction<FileStore> getSpace)
        {
            if (!fromTheTable())
                return getSpace;
            calls.incrementAndGet();
            if (state == FAIL)
                return store -> { throw new IOException(FAULT); };
            if (state == WAIT)
            {
                CountDownLatch go = signal;
                waiting.countDown();
                try
                {
                    go.await(5, TimeUnit.MINUTES);
                }
                catch (InterruptedException e)
                {
                    Thread.currentThread().interrupt();
                }
            }
            return getSpace;
        }

        private static boolean fromTheTable()
        {
            return StackWalker.getInstance().walk(frames -> frames.anyMatch(frame -> frame.getClassName().equals(TABLE_CLASS)
                                                                                    || frame.getClassName().startsWith(TABLE_CLASS + '$')));
        }

        public static class Enter
        {
            @Advice.OnMethodEnter
            public static void enter(@Advice.Argument(value = 1, readOnly = false) PathUtils.IOToLongFunction<FileStore> getSpace)
            {
                getSpace = StandIn.onCall(getSpace);
            }
        }
    }

    /** A driver session of its own, whose every statement goes to one node. */
    private static final class Client implements AutoCloseable
    {
        private final com.datastax.driver.core.Cluster driver;
        private final Session session;

        private Client(IInvokableInstance node)
        {
            InetAddress address = node.broadcastAddress().getAddress();
            driver = com.datastax.driver.core.Cluster.builder()
                                                     .addContactPoints(address)
                                                     .withLoadBalancingPolicy(new SingleHostLoadBalancingPolicy(address))
                                                     .build();
            try
            {
                session = driver.connect();
            }
            catch (RuntimeException e)
            {
                driver.close();
                throw e;
            }
        }

        @Override
        public void close()
        {
            driver.close();
        }
    }

    private static void setState(int state)
    {
        cluster.get(1).runOnInstance(() -> StandIn.set(state));
    }

    private static void signal()
    {
        cluster.get(1).runOnInstance(() -> StandIn.signal());
    }

    private static boolean callWaits()
    {
        long seconds = WAIT_SECONDS;
        return cluster.get(1).callOnInstance(() -> StandIn.awaitCall(seconds));
    }

    private static void writeEntry(String text)
    {
        cluster.get(1).runOnInstance(() -> LoggerFactory.getLogger(LOGGER).info(text));
    }

    /** A read of all rows whose answer may take as long as the other clients of its test method take. */
    private static Statement heldRead()
    {
        return new SimpleStatement(READ_ALL).setReadTimeoutMillis(HELD_READ_TIMEOUT_MILLIS);
    }

    /** Sends a statement and waits ten seconds at most for its answer. */
    private static com.datastax.driver.core.ResultSet read(Session session, Statement statement) throws Exception
    {
        return session.executeAsync(statement).getUninterruptibly(WAIT_SECONDS, TimeUnit.SECONDS);
    }

    private interface Read
    {
        void run() throws Exception;
    }

    private static void assertRefused(Read read)
    {
        try
        {
            read.run();
        }
        catch (Throwable t)
        {
            assertIsRefused(t);
            return;
        }
        fail("node 1 answered a read with rows while an earlier read waited");
    }

    private static void assertIsRefused(Throwable t)
    {
        assertThat(t).as("the error of a refused read").isInstanceOf(OverloadedException.class).hasMessageContaining(REFUSED);
    }

    private static void assertFailed(Read read, Set<String> directories)
    {
        try
        {
            read.run();
        }
        catch (Throwable t)
        {
            assertThat(t).as("the error of a failed read").isInstanceOf(ServerError.class);
            String message = t.getMessage();
            assertThat(directories).as("the data directory that the message %s names", message)
                                   .anyMatch(path -> message.contains(FAILED + path + ": " + IOException.class.getName() + ": " + FAULT));
            return;
        }
        fail("node 1 answered a read with rows while it could not read a size");
    }

    private static void assertTransportsRun(IInvokableInstance node, String when)
    {
        assertThat(node.callOnInstance(() -> StorageService.instance.isNativeTransportRunning())).as("the native transport of node 1 %s", when).isTrue();
        assertThat(node.callOnInstance(() -> Gossiper.instance.isEnabled())).as("the gossip of node 1 %s", when).isTrue();
    }

    private static void assertTotalsOfTheJdk(List<Row> rows) throws IOException
    {
        for (Row row : rows)
        {
            String path = row.getString("path");
            assertThat(row.getLong("total_bytes")).as("total_bytes of %s", path).isEqualTo(Files.getFileStore(Paths.get(path)).getTotalSpace());
        }
    }

    private static int indexOf(List<String> log, String text)
    {
        for (int i = 0; i < log.size(); i++)
        {
            if (ENTRY.matcher(log.get(i)).find() && log.get(i).contains(text))
                return i;
        }
        return -1;
    }

    /** The data directories of the configuration of a node, each as the text of the path the node holds for it. */
    private static Set<String> directoriesOf(IInvokableInstance node)
    {
        String[] locations = node.callOnInstance(() -> DatabaseDescriptor.getAllDataFileLocations());
        Set<String> paths = new LinkedHashSet<>();
        for (String location : locations)
            paths.add(Paths.get(location).toString());
        assertThat(paths).as("the data directories of node %s", node.config().num()).isNotEmpty();
        return paths;
    }

    private static List<String> pathsOf(Iterable<Row> rows)
    {
        List<String> paths = new ArrayList<>();
        for (Row row : rows)
            paths.add(row.getString("path"));
        return paths;
    }
}

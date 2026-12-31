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


package org.chronitondb.virtual;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import javax.management.Notification;
import javax.management.openmbean.CompositeData;
import javax.management.openmbean.CompositeDataSupport;
import javax.management.openmbean.CompositeType;
import javax.management.openmbean.OpenDataException;

import com.datastax.driver.core.Row;
import com.sun.management.GarbageCollectionNotificationInfo;
import com.sun.management.GarbageCollectorMXBean;
import com.sun.management.GcInfo;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.slf4j.LoggerFactory;

import org.apache.cassandra.cql3.CQLTester;
import org.apache.cassandra.service.CassandraDaemon;
import org.apache.cassandra.service.GCInspector;
import org.apache.cassandra.utils.StatusLogger;
import org.jboss.byteman.contrib.bmunit.BMRule;
import org.jboss.byteman.contrib.bmunit.BMUnitRunner;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The garbage collection listener of the node against the pauses view, on a test node started with the default
 * configuration. The test builds a listener of its own and hands it notifications it builds, never registering it
 * with the collectors, so only these notifications reach the listener and the interval the table reads.
 * Some notifications come from real collections of the JVM. Others carry a duration the test sets, so the tests of
 * the log line and the status log do not depend on how long the machine takes to collect.
 */
@RunWith(BMUnitRunner.class)
@BMRule(name = "Count the calls of rescheduleFailedDeletions",
        targetClass = "org.apache.cassandra.db.lifecycle.LifecycleTransaction",
        targetMethod = "rescheduleFailedDeletions",
        targetLocation = "AT ENTRY",
        action = "org.chronitondb.virtual.JvmGcPausesListenerTest.RESCHEDULES.incrementAndGet()")
public class JvmGcPausesListenerTest extends CQLTester
{
    private static final String VIEW = "system_views.jvm_gc_pauses";
    private static final String OLD = "G1 Old Generation";
    private static final String YOUNG = "G1 Young Generation";
    private static final String THROWN = "status log refused by the test";

    /**
     * The calls of LifecycleTransaction.rescheduleFailedDeletions, counted by the rule of the class.
     */
    public static final AtomicInteger RESCHEDULES = new AtomicInteger();

    private static final AtomicLong SEQUENCE = new AtomicLong();

    /**
     * Holds what the test allocates to make the young generation collect, so the allocation is not removed.
     */
    private static volatile Object sink;

    private GCInspector inspector;
    private Logger listenerLogger;
    private Logger statusLogger;
    private ListAppender<ILoggingEvent> appender;

    @BeforeClass
    public static void setUpClass()
    {
        CQLTester.setUpClass();
        requireNetwork();
        CassandraDaemon.getInstanceForTesting().setupVirtualKeyspaces();
    }

    @Before
    public void buildTheListener()
    {
        GarbageCollectorMXBean old = collector(OLD);
        for (int i = 0; i < 100 && old.getCollectionTime() <= 0; i++)
            System.gc();
        assertThat(old.getCollectionTime()).as("collection time of " + OLD).isGreaterThan(0);

        inspector = new GCInspector();
        assertThat(inspector.getGcLogThresholdInMs()).as("log threshold").isEqualTo(200);
        assertThat(inspector.getGcWarnThresholdInMs()).as("warn threshold").isEqualTo(1000);
        assertThat(inspector.getStatusThresholdInMs()).as("status log threshold").isEqualTo(1000);

        readTable();
        inspector.getAndResetStats();
    }

    @After
    public void detachTheAppender()
    {
        if (listenerLogger != null)
        {
            listenerLogger.detachAppender(appender);
            listenerLogger.setLevel(null);
            listenerLogger = null;
        }
        if (statusLogger != null)
        {
            statusLogger.detachAppender(appender);
            statusLogger = null;
        }
    }

    @Test
    public void testTableCountsWhatGcstatsCounts() throws Exception
    {
        Collected old = collectOld();
        inspector.handleNotification(old.notification, null);
        long oldTimeAfter = collector(OLD).getCollectionTime();
        // The listener takes the growth of the collection time since it was built, which starts at 0
        assertThat(old.gcInfo.getDuration()).as("duration in the notification of " + OLD).isLessThan(oldTimeAfter);

        inspector.handleNotification(collectYoung().notification, null);

        Row row = readTable();
        double[] stats = inspector.getAndResetStats();
        assertThat(row.getLong("pause_count")).as("pause_count").isEqualTo(2);
        assertSameAsGcstats(row, stats);
    }

    @Test
    public void testReadOfTheTableLeavesGcstatsAsItIs() throws Exception
    {
        inspector.handleNotification(notificationOfDuration(4).notification, null);
        inspector.handleNotification(notificationOfDuration(6).notification, null);
        assertRow(readTable(), 2, 10, 6);

        inspector.handleNotification(notificationOfDuration(8).notification, null);
        double[] stats = inspector.getAndResetStats();
        assertThat(stats[5]).as("count of gcstats").isEqualTo(3.0);
        assertThat(stats[2]).as("total of gcstats").isEqualTo(18.0);
        assertThat(stats[1]).as("largest of gcstats").isEqualTo(8.0);
    }

    @Test
    public void testGcstatsLeavesTheTableAsItIs() throws Exception
    {
        inspector.handleNotification(notificationOfDuration(4).notification, null);
        inspector.handleNotification(notificationOfDuration(6).notification, null);
        double[] stats = inspector.getAndResetStats();
        assertThat(stats[5]).as("count of gcstats").isEqualTo(2.0);
        assertThat(stats[2]).as("total of gcstats").isEqualTo(10.0);

        inspector.handleNotification(notificationOfDuration(8).notification, null);
        assertRow(readTable(), 3, 18, 8);
    }

    @Test
    public void testGcstatsCountsEachNotificationAsBefore() throws Exception
    {
        long[] durations = { 3, 0, 7 };
        double max = 0;
        double total = 0;
        double squares = 0;
        double bytes = 0;
        for (long duration : durations)
        {
            Collected collected = notificationOfDuration(duration);
            inspector.handleNotification(collected.notification, null);
            max = Math.max(max, duration);
            total += duration;
            squares += duration * duration;
            bytes += reclaimed(collected.gcInfo);
        }

        double[] stats = inspector.getAndResetStats();
        assertThat(stats[1]).as("largest").isEqualTo(max);
        assertThat(stats[2]).as("total").isEqualTo(total);
        assertThat(stats[3]).as("sum of squares").isEqualTo(squares);
        assertThat(stats[4]).as("bytes reclaimed").isEqualTo(bytes);
        assertThat(stats[5]).as("count").isEqualTo((double) durations.length);
    }

    @Test
    public void testListenerLogsEachCollectionAsBefore() throws Exception
    {
        listenerLogger = (Logger) LoggerFactory.getLogger(GCInspector.class);
        listenerLogger.setLevel(Level.TRACE);
        appender = startAppender(listenerLogger);

        assertLoggedAt(5, Level.TRACE);
        assertLoggedAt(250, Level.INFO);
        assertLoggedAt(1050, Level.WARN);
    }

    @Test
    public void testListenerTriggersTheStatusLogAsBefore() throws Exception
    {
        statusLogger = (Logger) LoggerFactory.getLogger(StatusLogger.class);
        appender = startAppender(statusLogger);

        inspector.handleNotification(notificationOfDuration(1050).notification, null);
        List<ILoggingEvent> events = new ArrayList<>(appender.list);
        assertThat(events).as("status log after 1050 ms").isNotEmpty();
        assertThat(events.get(0).getFormattedMessage()).as("first line of the status log").startsWith("Pool Name");

        appender.list.clear();
        inspector.handleNotification(notificationOfDuration(1000).notification, null);
        assertThat(new ArrayList<>(appender.list))
            .as("status log after 1000 ms")
            .noneMatch(event -> event.getFormattedMessage().startsWith("Pool Name"));
    }

    @Test
    public void testListenerReschedulesTheDeletionsAsBefore() throws Exception
    {
        int before = RESCHEDULES.get();
        inspector.handleNotification(collectOld().notification, null);
        assertThat(RESCHEDULES.get()).as("calls of rescheduleFailedDeletions after " + OLD).isGreaterThan(before);

        Collected young = collectYoung();
        int beforeYoung = RESCHEDULES.get();
        inspector.handleNotification(young.notification, null);
        assertThat(RESCHEDULES.get()).as("calls of rescheduleFailedDeletions after " + YOUNG).isEqualTo(beforeYoung);
    }

    @Test
    @BMRule(name = "Throw at the entry of the status log",
            targetClass = "org.apache.cassandra.utils.StatusLogger",
            targetMethod = "log",
            targetLocation = "AT ENTRY",
            action = "throw new java.lang.RuntimeException(\"" + THROWN + "\")")
    public void testAThrowBeforeTheHookLeavesTheDurationOutOfTheTable() throws Exception
    {
        inspector.handleNotification(notificationOfDuration(3).notification, null);

        Notification overThreshold = notificationOfDuration(1050).notification;
        assertThatThrownBy(() -> inspector.handleNotification(overThreshold, null))
            .isInstanceOf(RuntimeException.class)
            .hasMessage(THROWN);

        double[] stats = inspector.getAndResetStats();
        assertThat(stats[5]).as("count of gcstats").isEqualTo(2.0);
        assertThat(stats[2]).as("total of gcstats").isEqualTo(1053.0);
        assertThat(stats[1]).as("largest of gcstats").isEqualTo(1050.0);
        assertRow(readTable(), 1, 3, 3);
    }

    private void assertLoggedAt(long duration, Level level) throws OpenDataException
    {
        appender.list.clear();
        inspector.handleNotification(notificationOfDuration(duration).notification, null);
        String start = YOUNG + " GC in " + duration + "ms.";
        List<ILoggingEvent> lines = new ArrayList<>();
        for (ILoggingEvent event : new ArrayList<>(appender.list))
            if (event.getFormattedMessage().startsWith(start))
                lines.add(event);
        assertThat(lines).as("log lines of " + duration + " ms").hasSize(1);
        assertThat(lines.get(0).getLevel()).as("level of the line of " + duration + " ms").isEqualTo(level);
    }

    private static ListAppender<ILoggingEvent> startAppender(Logger logger)
    {
        ListAppender<ILoggingEvent> listAppender = new ListAppender<>();
        listAppender.start();
        logger.addAppender(listAppender);
        return listAppender;
    }

    private Row readTable()
    {
        List<Row> rows = executeNet("SELECT * FROM " + VIEW).all();
        assertThat(rows).as("rows of " + VIEW).hasSize(1);
        return rows.get(0);
    }

    private static void assertRow(Row row, long count, long total, long max)
    {
        assertThat(row.getLong("pause_count")).as("pause_count").isEqualTo(count);
        assertThat(row.getLong("total_pause_millis")).as("total_pause_millis").isEqualTo(total);
        assertThat(row.getLong("max_pause_millis")).as("max_pause_millis").isEqualTo(max);
    }

    private static void assertSameAsGcstats(Row row, double[] stats)
    {
        assertThat(row.getLong("pause_count")).as("pause_count against gcstats").isEqualTo((long) stats[5]);
        assertThat(row.getLong("total_pause_millis")).as("total_pause_millis against gcstats").isEqualTo((long) stats[2]);
        assertThat(row.getLong("max_pause_millis")).as("max_pause_millis against gcstats").isEqualTo((long) stats[1]);
    }

    /**
     * The bytes the listener counts for a collection: what each pool used before less what it used after.
     */
    private static double reclaimed(GcInfo gcInfo)
    {
        Map<String, MemoryUsage> before = gcInfo.getMemoryUsageBeforeGc();
        Map<String, MemoryUsage> after = gcInfo.getMemoryUsageAfterGc();
        long bytes = 0;
        for (Map.Entry<String, MemoryUsage> pool : before.entrySet())
        {
            MemoryUsage afterPool = after.get(pool.getKey());
            if (afterPool != null)
                bytes += pool.getValue().getUsed() - afterPool.getUsed();
        }
        return bytes;
    }

    private static GarbageCollectorMXBean collector(String name)
    {
        for (GarbageCollectorMXBean bean : ManagementFactory.getPlatformMXBeans(GarbageCollectorMXBean.class))
            if (bean.getName().equals(name))
                return bean;
        throw new AssertionError("The JVM has no collector named " + name);
    }

    /**
     * Runs a full collection by System.gc() and builds the notification of it.
     */
    private static Collected collectOld()
    {
        GarbageCollectorMXBean bean = collector(OLD);
        long lastId = lastId(bean);
        GcInfo last = null;
        for (int i = 0; i < 100 && (last == null || last.getId() == lastId); i++)
        {
            System.gc();
            last = bean.getLastGcInfo();
        }
        assertThat(last).as("a new collection of " + OLD).isNotNull();
        assertThat(last.getId()).as("id of the new collection of " + OLD).isNotEqualTo(lastId);
        return new Collected(bean, last, "end of major GC", "System.gc()");
    }

    /**
     * Allocates until the young generation collects and builds the notification of that collection.
     */
    private static Collected collectYoung()
    {
        GarbageCollectorMXBean bean = collector(YOUNG);
        long lastId = lastId(bean);
        long count = bean.getCollectionCount();
        GcInfo last = bean.getLastGcInfo();
        while (bean.getCollectionCount() == count || last == null || last.getId() == lastId)
        {
            sink = new byte[64 * 1024];
            last = bean.getLastGcInfo();
        }
        return new Collected(bean, last, "end of minor GC", "G1 Evacuation Pause");
    }

    private static long lastId(GarbageCollectorMXBean bean)
    {
        GcInfo last = bean.getLastGcInfo();
        return last == null ? -1 : last.getId();
    }

    /**
     * Builds a notification of a real collection of the young generation with the duration set to the given one.
     * The user data is built item by item and not through GcInfo.from, whose GcInfo has no builder, so that
     * GarbageCollectionNotificationInfo.toCompositeData cannot build its type.
     */
    private static Collected notificationOfDuration(long durationMillis) throws OpenDataException
    {
        Collected real = collectYoung();

        CompositeData realInfo = real.gcInfo.toCompositeData(null);
        CompositeType infoType = realInfo.getCompositeType();
        Map<String, Object> infoItems = new HashMap<>();
        for (String key : infoType.keySet())
            infoItems.put(key, realInfo.get(key));
        // A GcInfo read back from composite data gives as its duration the end time less the start time,
        // so the end time moves with the duration
        infoItems.put("duration", durationMillis);
        infoItems.put("endTime", (Long) realInfo.get("startTime") + durationMillis);
        CompositeData info = new CompositeDataSupport(infoType, infoItems);

        CompositeData realUserData = (CompositeData) real.notification.getUserData();
        CompositeType userDataType = realUserData.getCompositeType();
        Map<String, Object> userItems = new HashMap<>();
        userItems.put("gcName", realUserData.get("gcName"));
        userItems.put("gcAction", realUserData.get("gcAction"));
        userItems.put("gcCause", realUserData.get("gcCause"));
        userItems.put("gcInfo", info);
        CompositeData userData = new CompositeDataSupport(userDataType, userItems);

        return new Collected(notification(real.notification.getSource(), userData), real.gcInfo);
    }

    private static Notification notification(Object source, CompositeData userData)
    {
        Notification notification = new Notification(GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION,
                                                     source,
                                                     SEQUENCE.incrementAndGet());
        notification.setUserData(userData);
        return notification;
    }

    /**
     * A notification the test built and the real collection it was built from.
     */
    private static final class Collected
    {
        final Notification notification;
        final GcInfo gcInfo;

        Collected(GarbageCollectorMXBean bean, GcInfo gcInfo, String action, String cause)
        {
            this(notification(bean.getObjectName(),
                              new GarbageCollectionNotificationInfo(bean.getName(), action, cause, gcInfo).toCompositeData(null)),
                 gcInfo);
        }

        Collected(Notification notification, GcInfo gcInfo)
        {
            this.notification = notification;
            this.gcInfo = gcInfo;
        }
    }
}

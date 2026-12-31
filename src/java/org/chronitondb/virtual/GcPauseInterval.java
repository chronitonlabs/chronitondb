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

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import com.google.common.annotations.VisibleForTesting;

import org.apache.cassandra.service.GCInspector;

/**
 * The interval of garbage collection pauses that the table {@code system_views.jvm_gc_pauses} shows. The garbage
 * collection listener adds each duration it counts, and a read of the table ends the interval and starts the next.
 * The interval keeps its numbers in the listener's own state class and changes them by the listener's own loop and
 * swap, so it counts each duration as {@code nodetool gcstats} does while keeping an interval apart from it.
 */
public final class GcPauseInterval
{
    /**
     * The one interval of the node, which the listener feeds and the table reads.
     */
    public static final GcPauseInterval instance = new GcPauseInterval();

    private final AtomicReference<GCInspector.State> state = new AtomicReference<>(new GCInspector.State());

    /**
     * Builds an interval of its own. The server uses only {@link #instance}, so only tests and benchmarks call this.
     */
    @VisibleForTesting
    public GcPauseInterval()
    {
    }

    /**
     * Adds one pause to the interval that is open. It reads no clock, takes no lock and logs nothing.
     *
     * @param durationMillis the duration the listener computed for one collection, in milliseconds
     */
    public void add(long durationMillis)
    {
        GCInspector.addToState(state, durationMillis, 0);
    }

    /**
     * Ends the interval that is open and starts the next one at the same instant.
     *
     * @return the pauses of the interval that ended, with the instant it ended
     */
    public Ended take()
    {
        GCInspector.State next = new GCInspector.State();
        GCInspector.State ended = GCInspector.swapState(state, next);
        return new Ended(ended, next.startNanos);
    }

    /**
     * The pauses of one interval that a call of {@link #take()} ended.
     */
    public static final class Ended
    {
        private final GCInspector.State state;
        private final long endNanos;

        private Ended(GCInspector.State state, long endNanos)
        {
            this.state = state;
            this.endNanos = endNanos;
        }

        public long startNanos()
        {
            return state.startNanos;
        }

        public long endNanos()
        {
            return endNanos;
        }

        /**
         * The length of the interval in whole milliseconds, rounded down.
         */
        public long intervalMillis()
        {
            return TimeUnit.NANOSECONDS.toMillis(endNanos - state.startNanos);
        }

        public long pauseCount()
        {
            return (long) state.count;
        }

        public long totalPauseMillis()
        {
            return (long) state.totalRealTimeElapsed;
        }

        /**
         * The longest pause of the interval, or 0 where it held none.
         */
        public long maxPauseMillis()
        {
            return (long) state.maxRealTimeElapsed;
        }
    }
}

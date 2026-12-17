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

package org.chronitondb.nodetool;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

import org.apache.cassandra.locator.DynamicEndpointSnitch;
import org.apache.cassandra.locator.DynamicEndpointSnitchMBean;
import org.apache.cassandra.locator.EndpointSnitchInfoMBean;
import org.apache.cassandra.tools.NodeProbe;
import org.apache.cassandra.tools.Output;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The command class run on a stand in for the probe that holds a map of one entry, and a map of 1,000 entries with
 * ten scores of 100 keys each, to show that the count and the order of the rows hold at that size.
 */
public class DynamicSnitchScoresManyEntriesTest
{
    /** Ten scores, in an order that is neither ascending nor descending. */
    private static final double[] SCORES = { 0.7, 0.1, 0.9, 0.3, 0.05, 1.5, 0.5, 0.0, 0.25, 0.8 };

    private NodeProbe probe;
    private DynamicEndpointSnitchMBean dynamic;
    private ByteArrayOutputStream printed;

    @Before
    public void standIns()
    {
        probe = mock(NodeProbe.class);
        EndpointSnitchInfoMBean snitchInfo = mock(EndpointSnitchInfoMBean.class);
        dynamic = mock(DynamicEndpointSnitchMBean.class);
        printed = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(printed, true, StandardCharsets.UTF_8);
        when(probe.output()).thenReturn(new Output(out, out));
        when(probe.getEndpointSnitchInfoProxy()).thenReturn(snitchInfo);
        when(probe.getDynamicEndpointSnitchInfoProxy()).thenReturn(dynamic);
        when(snitchInfo.getSnitchName()).thenReturn(DynamicEndpointSnitch.class.getName());
    }

    /** The lines printed, each without the spaces at its end. */
    private List<String> lines()
    {
        List<String> lines = new ArrayList<>();
        for (String line : printed.toString(StandardCharsets.UTF_8).split("\\R"))
            lines.add(line.stripTrailing());
        return lines;
    }

    @Test
    public void testMapOfOneEntry()
    {
        when(dynamic.getScoresWithPort()).thenReturn(Collections.singletonMap("/10.0.0.2:7000", 0.25));
        new DynamicSnitchScores().execute(probe);
        assertThat(lines()).containsExactly("Endpoint Score",
                                            "10.0.0.2 0.25000000");
    }

    @Test
    public void testMapOfAThousandEntriesWithEqualScores()
    {
        // The keys 10.0.a.b, a from 0 to 9 and b from 1 to 100. All keys of one a share one score, so 10.0.0.2
        // and 10.0.0.20 share one, and their order as texts is not their order as numbers.
        Map<String, Double> scores = new HashMap<>();
        for (int b = 100; b >= 1; b--)
        {
            for (int a = 9; a >= 0; a--)
                scores.put("/10.0." + a + '.' + b + ":7000", SCORES[a]);
        }
        assertThat(scores).hasSize(1000);
        when(dynamic.getScoresWithPort()).thenReturn(scores);

        new DynamicSnitchScores().execute(probe);
        List<String> lines = lines();

        assertThat(lines).hasSize(1001);
        assertThat(lines.get(0).split(" +")).containsExactly("Endpoint", "Score");
        List<String> rows = lines.subList(1, lines.size());

        // The order expected, worked out from the map: by score with Double.compare, then by key as text.
        List<Map.Entry<String, Double>> entries = new ArrayList<>(scores.entrySet());
        entries.sort((x, y) -> {
            int byScore = Double.compare(x.getValue(), y.getValue());
            return byScore != 0 ? byScore : x.getKey().compareTo(y.getKey());
        });
        List<String> addresses = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++)
        {
            String[] cells = rows.get(i).split(" +");
            assertThat(cells).as("row %s", i + 1).hasSize(2);
            String key = entries.get(i).getKey();
            assertThat(cells[0]).as("the address of row %s", i + 1).isEqualTo(key.substring(1, key.indexOf(':')));
            assertThat(cells[1]).as("the score of row %s", i + 1).isEqualTo(String.format(Locale.ROOT, "%.8f", entries.get(i).getValue()));
            addresses.add(cells[0]);
        }
        assertThat(addresses).as("one row for each key").doesNotHaveDuplicates().hasSize(1000);
        assertThat(addresses.indexOf("10.0.0.20")).as("10.0.0.20 stands before 10.0.0.2, as their keys do as texts")
                                                 .isLessThan(addresses.indexOf("10.0.0.2"));
        assertThat(addresses.get(0)).as("the first row has the lowest score and the lowest key of that score").isEqualTo("10.0.7.100");
        assertThat(addresses.get(999)).as("the last row has the highest score and the highest key of that score").isEqualTo("10.0.5.9");
    }
}

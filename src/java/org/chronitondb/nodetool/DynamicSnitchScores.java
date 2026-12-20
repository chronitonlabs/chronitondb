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

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import javax.management.InstanceNotFoundException;

import com.google.common.base.Throwables;
import com.google.common.net.HostAndPort;

import io.airlift.airline.Command;
import org.apache.cassandra.tools.NodeProbe;
import org.apache.cassandra.tools.NodeTool;
import org.apache.cassandra.tools.nodetool.DescribeCluster;
import org.apache.cassandra.tools.nodetool.formatter.TableBuilder;

/**
 * The nodetool command that prints the score the dynamic snitch of a node holds for each node it has read from,
 * the lowest score first. It reads two JMX attributes of the node and changes nothing there. It builds every row
 * before it prints the first, so a key it cannot split ends the run with no row printed.
 */
@Command(name = DynamicSnitchScores.NAME, description = DynamicSnitchScores.DESCRIPTION)
public class DynamicSnitchScores extends NodeTool.NodeToolCmd
{
    public static final String NAME = "dynamicsnitchscores";
    public static final String DESCRIPTION = "Print the score that the dynamic snitch of the node holds for each node it has read from";
    private static final String OFF_LINE = "The dynamic snitch is not enabled on this node";
    private static final String NO_SCORES_LINE = "The dynamic snitch on this node does not hold any scores";
    private static final String ENDPOINT = "Endpoint";
    private static final String SCORE = "Score";

    /**
     * The form of a score in the table: eight decimal places, as {@code nodetool failuredetector} prints its values.
     * The table applies it with {@link Locale#ROOT}, so the decimal mark is a point on every host.
     */
    private static final String SCORE_FORMAT = "%.8f";

    @Override
    public void execute(NodeProbe probe)
    {
        PrintStream out = probe.output().out;
        Optional<Map<String, Double>> scores = readScores(probe);
        if (!scores.isPresent())
            out.println(OFF_LINE);
        else if (scores.get().isEmpty())
            out.println(NO_SCORES_LINE);
        else
            table(sorted(scores.get())).printTo(out);
    }

    /**
     * Reads the scores that the dynamic snitch of the node holds. Returns nothing when the node has no dynamic
     * snitch.
     */
    private static Optional<Map<String, Double>> readScores(NodeProbe probe)
    {
        if (!DescribeCluster.isDynamicSnitch(probe.getEndpointSnitchInfoProxy().getSnitchName()))
            return Optional.empty();

        try
        {
            return Optional.of(probe.getDynamicEndpointSnitchInfoProxy().getScoresWithPort());
        }
        catch (RuntimeException e)
        {
            // The node takes the MBean away when its dynamic snitch is turned off after the first read.
            if (Throwables.getRootCause(e) instanceof InstanceNotFoundException)
                return Optional.empty();
            throw e;
        }
    }

    /**
     * Puts the scores in order, the lowest score first, and equal scores in the order of their keys.
     */
    private static List<Map.Entry<String, Double>> sorted(Map<String, Double> scores)
    {
        List<Map.Entry<String, Double>> entries = new ArrayList<>(scores.entrySet());
        entries.sort((a, b) -> {
            int byScore = Double.compare(a.getValue(), b.getValue());
            return byScore != 0 ? byScore : a.getKey().compareTo(b.getKey());
        });
        return entries;
    }

    /**
     * Builds the whole table, the header and one row for each score, before any of it is printed.
     */
    private TableBuilder table(List<Map.Entry<String, Double>> entries)
    {
        TableBuilder table = new TableBuilder();
        table.add(ENDPOINT, SCORE);
        for (Map.Entry<String, Double> entry : entries)
        {
            HostAndPort address = split(entry.getKey());
            table.add(printPort ? address.toString() : address.getHost(),
                      String.format(Locale.ROOT, SCORE_FORMAT, entry.getValue()));
        }
        return table;
    }

    /**
     * Splits a key of the map, such as {@code /10.0.0.2:7000}, into the text of its address and its port. The key
     * holds a host name that can be empty, the mark {@code /}, then the address and the port, as the node writes
     * them. Nothing here asks a name service or the network interfaces of this host about the address.
     */
    static HostAndPort split(String key)
    {
        String addressAndPort = key.substring(key.lastIndexOf('/') + 1);
        HostAndPort address;
        try
        {
            address = HostAndPort.fromString(addressAndPort);
        }
        catch (IllegalArgumentException e)
        {
            throw new IllegalArgumentException(cannotSplit(key), e);
        }
        if (!address.hasPort())
            throw new IllegalArgumentException(cannotSplit(key));
        return address;
    }

    private static String cannotSplit(String key)
    {
        return "Cannot split '" + key + "' into an address and a port";
    }
}

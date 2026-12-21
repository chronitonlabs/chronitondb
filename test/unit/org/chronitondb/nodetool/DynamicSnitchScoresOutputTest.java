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
import java.lang.reflect.UndeclaredThrowableException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.management.InstanceNotFoundException;

import org.junit.Before;
import org.junit.Test;

import io.airlift.airline.Command;
import org.apache.cassandra.locator.DynamicEndpointSnitch;
import org.apache.cassandra.locator.DynamicEndpointSnitchMBean;
import org.apache.cassandra.locator.EndpointSnitchInfoMBean;
import org.apache.cassandra.locator.SimpleSnitch;
import org.apache.cassandra.tools.NodeProbe;
import org.apache.cassandra.tools.Output;
import org.reflections.Reflections;
import org.reflections.util.ConfigurationBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * The command class run on a stand in for the probe, which returns what the real snitch of a test node cannot be
 * made to hold: keys of every form, keys that cannot be split, scores outside 0 to 1 and failed reads.
 */
public class DynamicSnitchScoresOutputTest
{
    private NodeProbe probe;
    private EndpointSnitchInfoMBean snitchInfo;
    private DynamicEndpointSnitchMBean dynamic;
    private ByteArrayOutputStream printed;

    /** The command as nodetool runs it with the option {@code -pp}. */
    static class WithPort extends DynamicSnitchScores
    {
        WithPort()
        {
            printPort = true;
        }
    }

    @Before
    public void standIns()
    {
        probe = mock(NodeProbe.class);
        snitchInfo = mock(EndpointSnitchInfoMBean.class);
        dynamic = mock(DynamicEndpointSnitchMBean.class);
        printed = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(printed, true, StandardCharsets.UTF_8);
        when(probe.output()).thenReturn(new Output(out, out));
        when(probe.getEndpointSnitchInfoProxy()).thenReturn(snitchInfo);
        when(probe.getDynamicEndpointSnitchInfoProxy()).thenReturn(dynamic);
        when(snitchInfo.getSnitchName()).thenReturn(DynamicEndpointSnitch.class.getName());
    }

    /** Makes the stand in hold the entries, in the order given. */
    private void holds(Object... keysAndScores)
    {
        Map<String, Double> scores = new LinkedHashMap<>();
        for (int i = 0; i < keysAndScores.length; i += 2)
            scores.put((String) keysAndScores[i], (Double) keysAndScores[i + 1]);
        when(dynamic.getScoresWithPort()).thenReturn(scores);
    }

    /** The lines printed, each without the spaces at its end. */
    private List<String> lines()
    {
        List<String> lines = new ArrayList<>();
        String text = printed.toString(StandardCharsets.UTF_8);
        if (text.isEmpty())
            return lines;
        for (String line : text.split("\\R"))
            lines.add(line.stripTrailing());
        return lines;
    }

    @Test
    public void testKeyThatCannotBeSplitThrowsBeforeARowIsPrinted()
    {
        for (String bad : Arrays.asList("/not an address:x", "/10.0.0.4"))
        {
            standIns();
            holds("/10.0.0.2:7000", 0.1, bad, 0.5);
            assertThatThrownBy(() -> new DynamicSnitchScores().execute(probe)).isInstanceOf(IllegalArgumentException.class);
            assertThat(printed.size()).as("what was printed for %s", bad).isZero();
        }
    }

    @Test
    public void testKeyThatCannotBeSplitIsNamedInTheMessage()
    {
        holds("/10.0.0.2:7000", 0.1, "/not an address:x", 0.5);
        assertThatThrownBy(() -> new DynamicSnitchScores().execute(probe))
            .hasMessage("Cannot split '/not an address:x' into an address and a port");

        standIns();
        holds("/10.0.0.2:7000", 0.1, "/10.0.0.4", 0.5);
        assertThatThrownBy(() -> new DynamicSnitchScores().execute(probe))
            .hasMessage("Cannot split '/10.0.0.4' into an address and a port");
    }

    @Test
    public void testKeyWithAHostNameAKeyWithNoMarkAndAKeyWithAScope()
    {
        holds("node2.example/10.0.0.2:7000", 0.1, "10.0.0.3:7000", 0.2, "/[fe80:0:0:0:0:0:0:1%eth9]:7000", 0.3);
        new DynamicSnitchScores().execute(probe);
        assertThat(lines()).containsExactly("Endpoint                Score",
                                            "10.0.0.2                0.10000000",
                                            "10.0.0.3                0.20000000",
                                            "fe80:0:0:0:0:0:0:1%eth9 0.30000000");

        standIns();
        holds("node2.example/10.0.0.2:7000", 0.1, "10.0.0.3:7000", 0.2, "/[fe80:0:0:0:0:0:0:1%eth9]:7000", 0.3);
        new WithPort().execute(probe);
        assertThat(lines()).containsExactly("Endpoint                       Score",
                                            "10.0.0.2:7000                  0.10000000",
                                            "10.0.0.3:7000                  0.20000000",
                                            "[fe80:0:0:0:0:0:0:1%eth9]:7000 0.30000000");
    }

    @Test
    public void testNoKeyIsLookedUp()
    {
        holds("/[fe80:0:0:0:0:0:0:1%eth9]:7000", 0.25, "/name.invalid:7000", 0.75);
        new DynamicSnitchScores().execute(probe);
        assertThat(lines()).containsExactly("Endpoint                Score",
                                            "fe80:0:0:0:0:0:0:1%eth9 0.25000000",
                                            "name.invalid            0.75000000");
    }

    @Test
    public void testScoresOutsideZeroToOne()
    {
        holds("/10.0.0.4:7000", Double.NaN, "/10.0.0.3:7000", 1.75, "/10.0.0.2:7000", 0.25, "/10.0.0.1:7000", -0.5);
        new DynamicSnitchScores().execute(probe);
        assertThat(lines()).containsExactly("Endpoint Score",
                                            "10.0.0.1 -0.50000000",
                                            "10.0.0.2 0.25000000",
                                            "10.0.0.3 1.75000000",
                                            "10.0.0.4 NaN");
    }

    @Test
    public void testScoreHasAPointInEveryLocale()
    {
        Locale before = Locale.getDefault();
        Locale.setDefault(Locale.GERMANY);
        try
        {
            holds("/10.0.0.3:7000", 1234.5, "/10.0.0.2:7000", 0.25);
            new DynamicSnitchScores().execute(probe);
        }
        finally
        {
            Locale.setDefault(before);
        }
        assertThat(lines()).containsExactly("Endpoint Score",
                                            "10.0.0.2 0.25000000",
                                            "10.0.0.3 1234.50000000");
    }

    @Test
    public void testCommandReadsTwoAttributesAndCallsNothingElse()
    {
        holds("/10.0.0.2:7000", 0.25);
        new DynamicSnitchScores().execute(probe);

        verify(probe).output();
        verify(probe).getEndpointSnitchInfoProxy();
        verify(probe).getDynamicEndpointSnitchInfoProxy();
        verify(snitchInfo, times(1)).getSnitchName();
        verify(dynamic, times(1)).getScoresWithPort();
        verifyNoMoreInteractions(probe, snitchInfo, dynamic);
    }

    @Test
    public void testNoOtherCommandClassHasTheNameOfTheCommand()
    {
        Reflections reflections = new Reflections(ConfigurationBuilder.build("org.apache.cassandra.tools", "org.chronitondb.nodetool")
                                                                      .setExpandSuperTypes(false));
        Set<Class<?>> commands = reflections.getTypesAnnotatedWith(Command.class, true);
        assertThat(commands).as("the command classes found").hasSizeGreaterThan(100);

        List<Class<?>> named = new ArrayList<>();
        for (Class<?> command : commands)
        {
            Command annotation = command.getDeclaredAnnotation(Command.class);
            if (annotation != null && annotation.name().equals("dynamicsnitchscores"))
                named.add(command);
        }
        assertThat(named).containsExactly(DynamicSnitchScores.class);
    }

    @Test
    public void testSnitchOffReadsNoScore()
    {
        when(snitchInfo.getSnitchName()).thenReturn(SimpleSnitch.class.getName());
        new DynamicSnitchScores().execute(probe);
        assertThat(lines()).containsExactly("The dynamic snitch is not enabled on this node");
        verify(probe, never()).getDynamicEndpointSnitchInfoProxy();
    }

    @Test
    public void testReadThatFailsForAMissingMBeanPrintsTheOffLine()
    {
        when(dynamic.getScoresWithPort()).thenThrow(new UndeclaredThrowableException(new InstanceNotFoundException("org.apache.cassandra.db:type=DynamicEndpointSnitch")));
        new DynamicSnitchScores().execute(probe);
        assertThat(lines()).containsExactly("The dynamic snitch is not enabled on this node");
    }

    @Test
    public void testReadThatFailsForAnotherReasonThrowsItUnchanged()
    {
        IllegalStateException refused = new IllegalStateException("the read was refused");
        when(dynamic.getScoresWithPort()).thenThrow(refused);
        assertThatThrownBy(() -> new DynamicSnitchScores().execute(probe)).isSameAs(refused);
        assertThat(printed.size()).isZero();
    }
}

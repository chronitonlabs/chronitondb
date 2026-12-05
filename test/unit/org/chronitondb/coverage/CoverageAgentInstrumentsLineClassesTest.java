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

package org.chronitondb.coverage;

import java.io.IOException;
import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Member;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Opcodes;

import org.apache.cassandra.cql3.statements.SelectStatement;
import org.apache.cassandra.service.StorageService;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The coverage agent that the build unpacks into build/lib/jars/jacocoagent.jar is the one
 * that ant jacoco-run puts on every test JVM. When a class loads, the agent rewrites its class
 * file to add the coverage probes, reading it with the copy of ASM it carries in a package of
 * its own. That ASM refuses a class file whose version its Opcodes interface does not name,
 * and the agent then loads the class with no probes, so the class gets no coverage.
 *
 * The line compiles its classes with the JDK that runs the build, and java.supported in
 * build.xml allows only java.default. So the agent's ASM must name that Java version. The
 * first tests read the agent jar as data and load nothing from it. The last test checks the
 * classes of this JVM: when ant jacoco-run started it with the agent, the production classes
 * it loaded carry the agent's probes.
 */
public class CoverageAgentInstrumentsLineClassesTest
{
    private static final Path AGENT = Paths.get("build", "lib", "jars", "jacocoagent.jar");
    private static final Path BUILD_XML = Paths.get("build.xml");

    /** The Opcodes interface of the ASM inside the agent, in a package the agent release names. */
    private static final Pattern AGENT_OPCODES = Pattern.compile("org/jacoco/agent/rt/internal_[0-9a-f]+/asm/Opcodes\\.class");

    /** A class file of Java N has the major version N plus this. */
    private static final int CLASS_FILE_OFFSET = 44;

    private static final String AGENT_JAR = "jacocoagent.jar";

    /** The agent adds synthetic members whose names start with this to a class it rewrites. */
    private static final String AGENT_MEMBER = "$jacoco";

    @Test
    public void testLineBuildsClassFilesOfItsJava() throws IOException
    {
        int javaDefault = Integer.parseInt(buildProperty("java.default"));
        assertThat(majorVersion(StorageService.class))
            .as("class file version of a production class, java.default %d", javaDefault)
            .isEqualTo(javaDefault + CLASS_FILE_OFFSET);
    }

    @Test
    public void testAgentIsTheVersionTheBuildPins() throws IOException
    {
        String pinned = buildProperty("jacoco.version");
        try (JarFile agent = agent())
        {
            assertThat(agent.getManifest().getMainAttributes().getValue("Implementation-Version"))
                .as("version of %s", AGENT)
                .isEqualTo(pinned);
        }
    }

    @Test
    public void testAgentReadsTheClassFileVersionOfTheLine() throws IOException
    {
        String lineVersion = "V" + buildProperty("java.default");
        try (JarFile agent = agent())
        {
            List<JarEntry> found = new ArrayList<>();
            for (JarEntry entry : (Iterable<JarEntry>) agent.stream()::iterator)
            {
                if (AGENT_OPCODES.matcher(entry.getName()).matches())
                    found.add(entry);
            }
            assertThat(found).as("the Opcodes interface of the ASM inside %s", AGENT).hasSize(1);

            byte[] opcodes;
            try (InputStream in = agent.getInputStream(found.get(0)))
            {
                opcodes = in.readAllBytes();
            }
            Set<String> fields = fieldNames(opcodes);
            assertThat(fields).as("fields of %s", found.get(0).getName()).contains("V1_8");
            assertThat(fields).as("class file versions the agent's ASM reads").contains(lineVersion);
        }
    }

    @Test
    public void testProductionClassesCarryProbesOnlyUnderTheAgent()
    {
        boolean agentOn = coverageAgentOnThisJvm();
        assertThat(carriesAgentMembers(StorageService.class))
            .as("StorageService instrumented, coverage agent on the JVM: %s", agentOn)
            .isEqualTo(agentOn);
        assertThat(carriesAgentMembers(SelectStatement.class))
            .as("SelectStatement instrumented, coverage agent on the JVM: %s", agentOn)
            .isEqualTo(agentOn);
    }

    private static JarFile agent() throws IOException
    {
        assertThat(AGENT).as("the coverage agent that the build unpacks").isRegularFile();
        return new JarFile(AGENT.toFile());
    }

    /** The value of a property that build.xml sets with a literal value. */
    private static String buildProperty(String name) throws IOException
    {
        Pattern pattern = Pattern.compile("<property name=\"" + Pattern.quote(name) + "\" value=\"([^\"]+)\"");
        Matcher matcher = pattern.matcher(new String(Files.readAllBytes(BUILD_XML), StandardCharsets.UTF_8));
        assertThat(matcher.find()).as("%s in %s", name, BUILD_XML).isTrue();
        return matcher.group(1);
    }

    private static int majorVersion(Class<?> type) throws IOException
    {
        String resource = '/' + type.getName().replace('.', '/') + ".class";
        try (InputStream in = type.getResourceAsStream(resource))
        {
            assertThat(in).as("class file %s", resource).isNotNull();
            byte[] classFile = in.readAllBytes();
            return ((classFile[6] & 0xff) << 8) | (classFile[7] & 0xff);
        }
    }

    /** The names of the fields a class file declares, in their order, as ASM reads them. */
    private static Set<String> fieldNames(byte[] classFile)
    {
        Set<String> names = new LinkedHashSet<>();
        new ClassReader(classFile).accept(new ClassVisitor(Opcodes.ASM9)
        {
            @Override
            public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value)
            {
                names.add(name);
                return null;
            }
        }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return names;
    }

    private static boolean coverageAgentOnThisJvm()
    {
        return ManagementFactory.getRuntimeMXBean()
                                .getInputArguments()
                                .stream()
                                .anyMatch(argument -> argument.startsWith("-javaagent:") && argument.contains(AGENT_JAR));
    }

    private static boolean carriesAgentMembers(Class<?> type)
    {
        return Stream.concat(Stream.of(type.getDeclaredFields()), Stream.of(type.getDeclaredMethods()))
                     .map(Member.class::cast)
                     .anyMatch(member -> member.isSynthetic() && member.getName().startsWith(AGENT_MEMBER));
    }
}

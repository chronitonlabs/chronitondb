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

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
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

import org.junit.Test;

import org.apache.cassandra.config.CassandraRelevantProperties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The coverage agent that the build resolves, build/lib/jars/jacocoagent.jar, is the one
 * that ant jacoco-run puts on every test JVM. It reads each class file with its own copy of
 * ASM, which it keeps in a package of its own. That ASM refuses a class file whose version
 * it does not name in its Opcodes interface, and the agent then logs Error while
 * instrumenting and loads the class without coverage. The line builds its classes for the
 * Java version that java.default in build.xml sets, so the agent's ASM must name it.
 *
 * The tests read the jar as data. They load no class from it and start no process.
 */
public class CoverageAgentJava21Test
{
    private static final Path AGENT = Paths.get("build", "lib", "jars", "jacocoagent.jar");
    private static final Path BUILD_XML = Paths.get("build.xml");

    private static final Pattern JAVA_DEFAULT = Pattern.compile("<property name=\"java.default\" value=\"([0-9]+)\"");
    private static final Pattern JACOCO_VERSION = Pattern.compile("<property name=\"jacoco.version\" value=\"([^\"]+)\"");
    private static final Pattern AGENT_OPCODES = Pattern.compile("org/jacoco/agent/rt/internal_[0-9a-f]+/asm/Opcodes\\.class");

    /** A class file of Java N has the major version N plus this. */
    private static final int CLASS_FILE_OFFSET = 44;

    @Test
    public void testAgentFollowsTheVersionPin() throws IOException
    {
        String pinned = property(JACOCO_VERSION, "jacoco.version");
        try (JarFile agent = agent())
        {
            assertThat(agent.getManifest().getMainAttributes().getValue("Implementation-Version"))
                .as("version of %s", AGENT)
                .isEqualTo(pinned);
        }
    }

    @Test
    public void testProductionClassesAreBuiltForTheLineJava() throws IOException
    {
        int javaDefault = Integer.parseInt(property(JAVA_DEFAULT, "java.default"));
        assertThat(majorVersion(CassandraRelevantProperties.class))
            .as("class file version of a production class")
            .isEqualTo(javaDefault + CLASS_FILE_OFFSET);
    }

    @Test
    public void testAgentReadsTheClassFilesTheLineBuilds() throws IOException
    {
        String lineVersion = "V" + property(JAVA_DEFAULT, "java.default");
        try (JarFile agent = agent())
        {
            List<String> found = new ArrayList<>();
            for (JarEntry entry : (Iterable<JarEntry>) agent.stream()::iterator)
            {
                if (AGENT_OPCODES.matcher(entry.getName()).matches())
                    found.add(entry.getName());
            }
            assertThat(found).as("the Opcodes interface of the ASM inside %s", AGENT).hasSize(1);

            byte[] opcodes;
            try (InputStream in = agent.getInputStream(agent.getJarEntry(found.get(0))))
            {
                opcodes = in.readAllBytes();
            }
            Set<String> fields = fieldNames(opcodes);
            assertThat(fields).as("fields of %s", found.get(0)).contains("V1_8");
            assertThat(fields).as("class file versions the agent's ASM can read").contains(lineVersion);
        }
    }

    @Test
    public void testFieldNamesReadsEveryFieldOfAClassFile() throws IOException
    {
        assertThat(fieldNames(classBytes(NoFields.class))).isEmpty();
        assertThat(fieldNames(classBytes(OneField.class))).containsExactly("V1");
        assertThat(fieldNames(classBytes(ManyFields.class))).containsExactly("V1", "V2", "BIG", "WIDE", "NAME");
        assertThatThrownBy(() -> fieldNames("not a class file".getBytes(StandardCharsets.US_ASCII)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("magic");
    }

    private static JarFile agent() throws IOException
    {
        assertThat(AGENT).as("the coverage agent that the build resolves").isRegularFile();
        return new JarFile(AGENT.toFile());
    }

    private static String property(Pattern pattern, String name) throws IOException
    {
        Matcher matcher = pattern.matcher(new String(Files.readAllBytes(BUILD_XML), StandardCharsets.UTF_8));
        assertThat(matcher.find()).as("%s in %s", name, BUILD_XML).isTrue();
        return matcher.group(1);
    }

    private static byte[] classBytes(Class<?> type) throws IOException
    {
        String resource = '/' + type.getName().replace('.', '/') + ".class";
        try (InputStream in = type.getResourceAsStream(resource))
        {
            assertThat(in).as("class file %s", resource).isNotNull();
            return in.readAllBytes();
        }
    }

    private static int majorVersion(Class<?> type) throws IOException
    {
        byte[] bytes = classBytes(type);
        return ((bytes[6] & 0xff) << 8) | (bytes[7] & 0xff);
    }

    /**
     * The names of the fields a class file declares, in their order, read from its constant
     * pool and its field table as the JVM specification lays them out.
     */
    static Set<String> fieldNames(byte[] classFile) throws IOException
    {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(classFile));
        assertThat(in.readInt()).as("magic number of a class file").isEqualTo(0xCAFEBABE);
        in.readUnsignedShort();
        in.readUnsignedShort();

        int poolSize = in.readUnsignedShort();
        String[] utf8 = new String[poolSize];
        for (int i = 1; i < poolSize; i++)
        {
            int tag = in.readUnsignedByte();
            switch (tag)
            {
                case 1:
                    utf8[i] = in.readUTF();
                    break;
                case 7: case 8: case 16: case 19: case 20:
                    in.skipBytes(2);
                    break;
                case 15:
                    in.skipBytes(3);
                    break;
                case 3: case 4: case 9: case 10: case 11: case 12: case 17: case 18:
                    in.skipBytes(4);
                    break;
                case 5: case 6:
                    in.skipBytes(8);
                    i++;
                    break;
                default:
                    throw new AssertionError("constant pool tag " + tag + " at entry " + i);
            }
        }

        in.skipBytes(6);
        int interfaces = in.readUnsignedShort();
        in.skipBytes(2 * interfaces);

        Set<String> names = new LinkedHashSet<>();
        int fields = in.readUnsignedShort();
        for (int f = 0; f < fields; f++)
        {
            in.skipBytes(2);
            names.add(utf8[in.readUnsignedShort()]);
            in.skipBytes(2);
            int attributes = in.readUnsignedShort();
            for (int a = 0; a < attributes; a++)
            {
                in.skipBytes(2);
                in.skipBytes(in.readInt());
            }
        }
        return names;
    }

    interface NoFields
    {
    }

    interface OneField
    {
        int V1 = 1;
    }

    interface ManyFields
    {
        int V1 = 1;
        int V2 = 2;
        long BIG = Long.MAX_VALUE;
        double WIDE = Double.MAX_VALUE;
        String NAME = "name";
    }
}

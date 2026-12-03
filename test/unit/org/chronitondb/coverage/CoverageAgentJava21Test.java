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
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Opcodes;

import org.apache.cassandra.config.CassandraRelevantProperties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The coverage agent that the build resolves, build/lib/jars/jacocoagent.jar, is the one
 * that ant jacoco-run puts on every test JVM. It reads each class file with its own copy of
 * ASM, which it keeps in a package of its own. That ASM refuses a class file whose version
 * it does not name in its Opcodes interface, and the agent then logs Error while
 * instrumenting and loads the class without coverage.
 *
 * The _build_java target of build.xml compiles with javac's source and target set to the
 * JDK that runs the build, and java.supported in build.xml allows only the JDK that
 * java.default names. So the line's class files are of that Java version, and the agent's
 * ASM must name it.
 *
 * The tests read the jar as data. They load no class from it and start no process.
 */
public class CoverageAgentJava21Test
{
    private static final Path AGENT = Paths.get("build", "lib", "jars", "jacocoagent.jar");
    private static final Path BUILD_XML = Paths.get("build.xml");

    private static final Pattern AGENT_OPCODES = Pattern.compile("org/jacoco/agent/rt/internal_[0-9a-f]+/asm/Opcodes\\.class");

    /** A class file of Java N has the major version N plus this. */
    private static final int CLASS_FILE_OFFSET = 44;

    @Test
    public void testAgentFollowsTheVersionPin() throws IOException
    {
        String pinned = property("jacoco.version");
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
        int javaDefault = Integer.parseInt(property("java.default"));
        assertThat(majorVersion(CassandraRelevantProperties.class))
            .as("class file version of a production class")
            .isEqualTo(javaDefault + CLASS_FILE_OFFSET);
    }

    @Test
    public void testAgentReadsTheClassFilesTheLineBuilds() throws IOException
    {
        String lineVersion = "V" + property("java.default");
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

    private static JarFile agent() throws IOException
    {
        assertThat(AGENT).as("the coverage agent that the build resolves").isRegularFile();
        return new JarFile(AGENT.toFile());
    }

    /** The value of a property that build.xml sets with a literal value. */
    private static String property(String name) throws IOException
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
            return new ClassReader(in).readUnsignedShort(6);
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
}

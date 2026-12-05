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
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import org.apache.cassandra.service.StorageService;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The coverage agent that the build unpacks into build/lib/jars/jacocoagent.jar is the one
 * that ant jacoco-run puts on every test JVM. When a class loads, the agent rewrites its class
 * file to add the coverage probes, with the Instrumenter class and the copy of ASM it carries
 * in a package of its own. When that ASM does not know the version of a class file, the
 * Instrumenter throws, and the agent loads the class with no probes, so the class gets no
 * coverage and ant jacoco-report fails on the same class files.
 *
 * The line compiles its classes with the JDK that runs the build, and java.supported in
 * build.xml allows only java.default. These tests load the Instrumenter from the agent jar in
 * a class loader of its own and give it the line's own class files, as the agent does. They
 * start no process and change no class of this JVM.
 */
public class CoverageAgentInstrumentsLineClassesTest
{
    private static final Path AGENT = Paths.get("build", "lib", "jars", "jacocoagent.jar");
    private static final Path MAIN_CLASSES = Paths.get("build", "classes", "main");
    private static final Path BUILD_XML = Paths.get("build.xml");

    /** The Instrumenter inside the agent, whose package name the agent release sets. */
    private static final Pattern INSTRUMENTER = Pattern.compile("(org/jacoco/agent/rt/internal_[0-9a-f]+)/core/instr/Instrumenter\\.class");

    /** A class file of Java N has the major version N plus this. */
    private static final int CLASS_FILE_OFFSET = 44;

    /** The method the agent adds to a class that has code, which hands it its probes. */
    private static final String PROBE_METHOD = "$jacocoInit";

    /** The opcode ACONST_NULL, which the stand in data accessor below pushes. */
    private static final int ACONST_NULL = 1;

    private static URLClassLoader agentLoader;
    private static Object instrumenter;
    private static Method instrument;

    @BeforeClass
    public static void loadAgentInstrumenter() throws Exception
    {
        assertThat(AGENT).as("the coverage agent that the build unpacks").isRegularFile();
        String agentPackage = agentPackage();
        agentLoader = new URLClassLoader(new URL[]{ AGENT.toUri().toURL() }, null);

        Class<?> generator = agentLoader.loadClass(agentPackage + ".core.runtime.IExecutionDataAccessorGenerator");
        Method visitInsn = agentLoader.loadClass(agentPackage + ".asm.MethodVisitor").getMethod("visitInsn", int.class);
        // The agent's own accessor reaches the probes of a loaded class. These tests load no
        // instrumented class, so the accessor only has to leave a value on the stack.
        Object accessor = Proxy.newProxyInstance(agentLoader, new Class<?>[]{ generator }, (proxy, method, args) -> {
            if (!"generateDataAccessor".equals(method.getName()))
                throw new UnsupportedOperationException(method.getName());
            visitInsn.invoke(args[3], ACONST_NULL);
            return 1;
        });

        Class<?> instrumenterClass = agentLoader.loadClass(agentPackage + ".core.instr.Instrumenter");
        instrumenter = instrumenterClass.getConstructor(generator).newInstance(accessor);
        instrument = instrumenterClass.getMethod("instrument", byte[].class, String.class);
    }

    @AfterClass
    public static void closeAgentLoader() throws IOException
    {
        if (agentLoader != null)
            agentLoader.close();
    }

    @Test
    public void testLineBuildsClassFilesOfItsJava() throws IOException
    {
        int javaDefault = Integer.parseInt(buildProperty("java.default"));
        assertThat(majorVersion(classFile(StorageService.class)))
            .as("class file version of a production class, java.default %d", javaDefault)
            .isEqualTo(javaDefault + CLASS_FILE_OFFSET);
    }

    @Test
    public void testAgentInstrumentsAProductionClass() throws Exception
    {
        byte[] original = classFile(StorageService.class);
        byte[] instrumented = instrument(original, StorageService.class.getName());
        assertThat(contains(instrumented, PROBE_METHOD))
            .as("StorageService carries %s after the agent rewrote it", PROBE_METHOD)
            .isTrue();
        assertThat(contains(original, PROBE_METHOD)).as("StorageService as the build wrote it").isFalse();
    }

    /**
     * Every class file the coverage report reads. A class the agent cannot rewrite because a
     * method or the class would go over the JVM's size limits once the probes are added, such
     * as the generated CQL parser, is loaded as it is and is allowed here. Any other failure is
     * not.
     */
    @Test
    public void testAgentInstrumentsEveryProductionClassWithinTheSizeLimits() throws Exception
    {
        assertThat(MAIN_CLASSES).as("the production classes the build wrote").isDirectory();
        List<Path> classFiles;
        try (Stream<Path> paths = Files.walk(MAIN_CLASSES))
        {
            classFiles = paths.filter(path -> path.toString().endsWith(".class")).sorted().collect(Collectors.toList());
        }

        int instrumented = 0;
        List<String> tooLarge = new ArrayList<>();
        List<String> failed = new ArrayList<>();
        for (Path classFile : classFiles)
        {
            String name = MAIN_CLASSES.relativize(classFile).toString();
            try
            {
                instrument(Files.readAllBytes(classFile), name);
                instrumented++;
            }
            catch (IOException e)
            {
                if (overSizeLimit(e))
                    tooLarge.add(name);
                else
                    failed.add(name + ": " + rootCause(e));
            }
        }

        System.out.printf("%d class files, %d instrumented, %d over the size limits %s%n",
                          classFiles.size(), instrumented, tooLarge.size(), tooLarge);
        assertThat(failed).as("class files the agent could not rewrite, of %d", classFiles.size()).isEmpty();
        assertThat(instrumented).as("class files the agent rewrote").isEqualTo(classFiles.size() - tooLarge.size());
        assertThat(tooLarge.size()).as("class files over the size limits %s", tooLarge).isLessThan(classFiles.size() / 100);
    }

    private static byte[] instrument(byte[] classFile, String name) throws Exception
    {
        try
        {
            return (byte[]) instrument.invoke(instrumenter, classFile, name);
        }
        catch (InvocationTargetException e)
        {
            if (e.getCause() instanceof Exception)
                throw (Exception) e.getCause();
            throw e;
        }
    }

    /** The agent's ASM names its size errors MethodTooLargeException and ClassTooLargeException. */
    private static boolean overSizeLimit(Throwable failure)
    {
        for (Throwable cause = failure; cause != null; cause = cause.getCause())
        {
            if (cause.getClass().getSimpleName().endsWith("TooLargeException"))
                return true;
        }
        return false;
    }

    private static String rootCause(Throwable failure)
    {
        Throwable cause = failure;
        while (cause.getCause() != null)
            cause = cause.getCause();
        return cause.toString();
    }

    private static String agentPackage() throws IOException
    {
        try (JarFile agent = new JarFile(AGENT.toFile()))
        {
            List<String> found = new ArrayList<>();
            for (JarEntry entry : (Iterable<JarEntry>) agent.stream()::iterator)
            {
                Matcher matcher = INSTRUMENTER.matcher(entry.getName());
                if (matcher.matches())
                    found.add(matcher.group(1).replace('/', '.'));
            }
            assertThat(found).as("the Instrumenter inside %s", AGENT).hasSize(1);
            return found.get(0);
        }
    }

    /** The value of a property that build.xml sets with a literal value. */
    private static String buildProperty(String name) throws IOException
    {
        Pattern pattern = Pattern.compile("<property name=\"" + Pattern.quote(name) + "\" value=\"([^\"]+)\"");
        Matcher matcher = pattern.matcher(new String(Files.readAllBytes(BUILD_XML), StandardCharsets.UTF_8));
        assertThat(matcher.find()).as("%s in %s", name, BUILD_XML).isTrue();
        return matcher.group(1);
    }

    private static byte[] classFile(Class<?> type) throws IOException
    {
        String resource = '/' + type.getName().replace('.', '/') + ".class";
        try (InputStream in = type.getResourceAsStream(resource))
        {
            assertThat(in).as("class file %s", resource).isNotNull();
            return in.readAllBytes();
        }
    }

    private static int majorVersion(byte[] classFile)
    {
        return ((classFile[6] & 0xff) << 8) | (classFile[7] & 0xff);
    }

    private static boolean contains(byte[] classFile, String text)
    {
        return new String(classFile, StandardCharsets.ISO_8859_1).contains(text);
    }
}

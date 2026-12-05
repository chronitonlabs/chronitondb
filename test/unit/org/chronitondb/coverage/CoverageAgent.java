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

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Member;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.stream.Stream;

/**
 * What the coverage tests share: where the build puts the coverage agent, whether this JVM
 * was started with it, whether a class carries its probes, and the version of a class file.
 */
public final class CoverageAgent
{
    /** The file name of the coverage agent that the build unpacks. */
    public static final String JAR = "jacocoagent.jar";

    /** The coverage agent that ant jacoco-run puts on every test JVM. */
    public static final Path PATH = Paths.get("build", "lib", "jars", JAR);

    /** The agent adds synthetic members whose names start with this to a class it rewrites. */
    private static final String MEMBER_PREFIX = "$jacoco";

    /** A class file of Java N has the major version N plus this. */
    public static final int CLASS_FILE_VERSION_OFFSET = 44;

    private CoverageAgent()
    {
    }

    /**
     * True when this JVM was started with the coverage agent, as ant jacoco-run starts a test
     * JVM. It reads the JVM's own arguments, never the classes the agent rewrote.
     */
    public static boolean onThisJvm()
    {
        return ManagementFactory.getRuntimeMXBean()
                                .getInputArguments()
                                .stream()
                                .anyMatch(argument -> argument.startsWith("-javaagent:") && argument.contains(JAR));
    }

    /** True when the agent rewrote the class as it loaded, so the class carries its probes. */
    public static boolean carriesProbes(Class<?> type)
    {
        return Stream.concat(Stream.of(type.getDeclaredFields()), Stream.of(type.getDeclaredMethods()))
                     .map(Member.class::cast)
                     .anyMatch(member -> member.isSynthetic() && member.getName().startsWith(MEMBER_PREFIX));
    }

    /**
     * The major version of a class file. The file starts with the magic number, four bytes,
     * then the minor version and the major version, two bytes each, high byte first.
     */
    public static int majorVersion(InputStream classFile) throws IOException
    {
        DataInputStream in = new DataInputStream(classFile);
        int magic = in.readInt();
        if (magic != 0xCAFEBABE)
            throw new IOException(String.format("not a class file, it starts with %08x", magic));
        in.readUnsignedShort(); // the minor version
        return in.readUnsignedShort();
    }
}

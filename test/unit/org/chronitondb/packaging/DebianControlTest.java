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

package org.chronitondb.packaging;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The Debian package files of the line. The JDK clause of Build-Depends is the one
 * Apache Cassandra 6.0 has, so the package builds in the project's Debian build image,
 * which installs JDK 11 and 17 as Debian packages and JDK 21 from a tarball that dpkg
 * does not see. The build still runs on JDK 21 only, since build.xml checks it, and the
 * installed packages still depend on JDK 21 only.
 */
public class DebianControlTest
{
    private static final Path CONTROL = Paths.get("debian", "control");
    private static final Path BUILD_XML = Paths.get("build.xml");

    private static final String LINE_JAVA = "21";
    private static final Pattern JAVA_SUPPORTED = Pattern.compile("<property name=\"java.supported\" value=\"([^\"]*)\"");

    @Test
    public void testBuildDependsJdkClauseIsApacheCassandras() throws IOException
    {
        assertThat(jdkClause(field(sourceParagraph(), "Build-Depends")))
            .containsExactly("openjdk-21-jdk-headless", "openjdk-17-jdk-headless", "openjdk-11-jdk-headless",
                             "java21-sdk", "java17-sdk", "java11-sdk");
    }

    @Test
    public void testCassandraDependsStayOnTheLineJdkOnly() throws IOException
    {
        assertThat(field(binaryParagraph("cassandra"), "Depends"))
            .isEqualTo("openjdk-21-jre-headless | java21-runtime, adduser, python3 (>= 3.6), procps, ${misc:Depends}");
    }

    @Test
    public void testCassandraToolsDependsStayAsTheyAre() throws IOException
    {
        assertThat(field(binaryParagraph("cassandra-tools"), "Depends"))
            .isEqualTo("cassandra (= ${binary:Version}), ${misc:Depends}");
    }

    @Test
    public void testBuildRunsOnTheLineJdkOnly() throws IOException
    {
        Matcher supported = JAVA_SUPPORTED.matcher(read(BUILD_XML));
        assertThat(supported.find()).as("java.supported in %s", BUILD_XML).isTrue();
        assertThat(supported.group(1)).isEqualTo(LINE_JAVA);
    }

    @Test
    public void testFieldReadsAFoldedValueAndRefusesAMissingOne()
    {
        String paragraph = "Source: cassandra\nBuild-Depends: debhelper (>= 11),\n openjdk-21-jdk-headless | java21-sdk,\n ant\nHomepage: x\n";
        assertThat(field(paragraph, "Build-Depends")).isEqualTo("debhelper (>= 11), openjdk-21-jdk-headless | java21-sdk, ant");
        assertThat(jdkClause(field(paragraph, "Build-Depends"))).containsExactly("openjdk-21-jdk-headless", "java21-sdk");
        assertThatThrownBy(() -> field(paragraph, "Depends")).isInstanceOf(AssertionError.class).hasMessageContaining("Depends");
        assertThatThrownBy(() -> jdkClause("debhelper, ant")).isInstanceOf(AssertionError.class).hasMessageContaining("no JDK clause");
    }

    @Test
    public void testBinaryParagraphFindsTheNamedPackageOnly() throws IOException
    {
        assertThat(binaryParagraph("cassandra")).startsWith("Package: cassandra\n");
        assertThat(binaryParagraph("cassandra-tools")).startsWith("Package: cassandra-tools\n");
        assertThatThrownBy(() -> binaryParagraph("cassandra-missing")).isInstanceOf(AssertionError.class)
                                                                      .hasMessageContaining("cassandra-missing");
    }

    private static String read(Path path) throws IOException
    {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private static String sourceParagraph() throws IOException
    {
        return read(CONTROL).split("\n\n")[0];
    }

    private static String binaryParagraph(String name) throws IOException
    {
        for (String paragraph : read(CONTROL).split("\n\n"))
        {
            if (paragraph.startsWith("Package: " + name + "\n"))
                return paragraph;
        }
        throw new AssertionError("no paragraph for package " + name + " in " + CONTROL);
    }

    /**
     * The value of a field of a paragraph, with its folded lines joined by one space.
     */
    static String field(String paragraph, String name)
    {
        StringBuilder value = null;
        for (String line : paragraph.split("\n"))
        {
            if (value != null && line.startsWith(" "))
                value.append(' ').append(line.trim());
            else if (value != null)
                break;
            else if (line.startsWith(name + ":"))
                value = new StringBuilder(line.substring(name.length() + 1).trim());
        }
        if (value == null)
            throw new AssertionError("no field " + name + " in the paragraph");
        return value.toString();
    }

    /**
     * The alternatives of the one clause of a relation field that names a JDK, each without a version.
     */
    static List<String> jdkClause(String relations)
    {
        for (String clause : relations.split(","))
        {
            if (!clause.contains("openjdk-") && !clause.contains("-sdk") && !clause.contains("-runtime"))
                continue;
            List<String> alternatives = new ArrayList<>();
            for (String alternative : clause.split("\\|"))
                alternatives.add(alternative.replaceAll("\\(.*\\)", "").trim());
            return alternatives;
        }
        throw new AssertionError("no JDK clause in " + relations);
    }
}

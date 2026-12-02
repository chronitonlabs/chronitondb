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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The relation fields of the line's debian/control as the package build's dependency check
 * reads them. The JDK clause of Build-Depends is the decided text as written, with no version,
 * architecture or profile mark on any alternative. It is the one clause that names a JDK in the
 * build relation fields, and no build conflict names a JDK. Every field appears once in its
 * paragraph. The source makes two binary packages, and no runtime relation names a JDK other
 * than the line's. The control file is read with a parser of its own, so these cases do not
 * rest on the reader of the other test of this package.
 */
public class DebianControlRelationsTest
{
    private static final Path CONTROL = Paths.get("debian", "control");

    private static final String JDK_CLAUSE = "openjdk-21-jdk-headless | openjdk-17-jdk-headless | openjdk-11-jdk-headless | java21-sdk | java17-sdk | java11-sdk";
    private static final String LINE_JAVA = "21";

    private static final String[] BUILD_DEPENDS = { "build-depends", "build-depends-indep", "build-depends-arch" };
    private static final String[] BUILD_CONFLICTS = { "build-conflicts", "build-conflicts-indep", "build-conflicts-arch" };
    private static final String[] RUNTIME_RELATIONS = { "pre-depends", "depends", "recommends", "suggests" };

    private static final Pattern JDK_PACKAGE = Pattern.compile("(openjdk-\\d+-(jdk|jre)|java\\d*-(sdk|runtime)|default-(jdk|jre))(-headless)?");
    private static final Pattern JAVA_VERSION = Pattern.compile("\\D*(\\d+)\\D.*");

    @Test
    public void testBuildDependsJdkClauseIsTheDecidedTextAsWritten() throws IOException
    {
        List<String> clauses = jdkClauses(source(), BUILD_DEPENDS);
        assertThat(clauses).as("clauses of the build relation fields that name a JDK").hasSize(1);
        assertThat(clauses.get(0)).as("JDK clause of Build-Depends, marks and versions included").isEqualTo(JDK_CLAUSE);
    }

    @Test
    public void testOnlyBuildDependsNamesAJdkAmongTheBuildRelations() throws IOException
    {
        Map<String, List<String>> source = source();
        assertThat(jdkClauses(source, "build-depends")).as("JDK clauses of Build-Depends").hasSize(1);
        assertThat(jdkClauses(source, "build-depends-indep", "build-depends-arch")).as("JDK clauses of Build-Depends-Indep and Build-Depends-Arch").isEmpty();
    }

    @Test
    public void testNoBuildConflictNamesAJdk() throws IOException
    {
        assertThat(jdkClauses(source(), BUILD_CONFLICTS)).as("JDK clauses of the build conflict fields").isEmpty();
    }

    @Test
    public void testEveryFieldAppearsOnceInItsParagraph() throws IOException
    {
        for (List<String[]> paragraph : paragraphs(read(CONTROL)))
        {
            List<String> names = new ArrayList<>();
            for (String[] field : paragraph)
                names.add(field[0]);
            assertThat(names).as("field names of the paragraph that starts with %s", paragraph.get(0)[1]).doesNotHaveDuplicates();
        }
    }

    @Test
    public void testSourceMakesTheTwoBinaryPackages() throws IOException
    {
        List<List<String[]>> paragraphs = paragraphs(read(CONTROL));
        List<String> packages = new ArrayList<>();
        for (List<String[]> paragraph : paragraphs.subList(1, paragraphs.size()))
        {
            Map<String, List<String>> fields = fields(paragraph);
            packages.add(only(fields, "package"));
            assertThat(only(fields, "architecture")).as("Architecture of package %s", only(fields, "package")).isEqualTo("all");
        }
        assertThat(only(fields(paragraphs.get(0)), "source")).isEqualTo("cassandra");
        assertThat(packages).containsExactly("cassandra", "cassandra-tools");
    }

    @Test
    public void testNoRuntimeRelationNamesAnotherJdk() throws IOException
    {
        List<List<String[]>> paragraphs = paragraphs(read(CONTROL));
        Map<String, String> jdks = new LinkedHashMap<>();
        for (List<String[]> paragraph : paragraphs.subList(1, paragraphs.size()))
        {
            Map<String, List<String>> fields = fields(paragraph);
            for (String clause : jdkClauses(fields, RUNTIME_RELATIONS))
            {
                for (String alternative : alternatives(clause))
                    jdks.put(alternative, only(fields, "package"));
            }
        }
        assertThat(jdks).as("JDK names of the runtime relation fields of the binary packages").isNotEmpty();
        for (Map.Entry<String, String> jdk : jdks.entrySet())
            assertThat(javaVersion(jdk.getKey())).as("Java version of %s in package %s", jdk.getKey(), jdk.getValue()).isEqualTo(LINE_JAVA);
    }

    @Test
    public void testParserReadsFoldsCommentsAndMarks()
    {
        String text = "# a comment line\nSource: cassandra\nBuild-Depends: debhelper (>= 11),\n openjdk-21-jdk-headless [amd64] | java21-sdk <!nocheck>,\n\tant\n\n \nPackage: cassandra\nDepends: x\nDEPENDS: y\n";
        List<List<String[]>> paragraphs = paragraphs(text);
        assertThat(paragraphs).hasSize(2);
        Map<String, List<String>> source = fields(paragraphs.get(0));
        assertThat(only(source, "build-depends")).isEqualTo("debhelper (>= 11), openjdk-21-jdk-headless [amd64] | java21-sdk <!nocheck>, ant");
        assertThat(jdkClauses(source, BUILD_DEPENDS)).containsExactly("openjdk-21-jdk-headless [amd64] | java21-sdk <!nocheck>");
        assertThat(alternatives("openjdk-21-jdk-headless [amd64] | java21-sdk (>= 1) <!nocheck>")).containsExactly("openjdk-21-jdk-headless", "java21-sdk");
        assertThat(fields(paragraphs.get(1)).get("depends")).containsExactly("x", "y");
        assertThatThrownBy(() -> only(fields(paragraphs.get(1)), "depends")).isInstanceOf(AssertionError.class).hasMessageContaining("depends");
        assertThatThrownBy(() -> only(source, "homepage")).isInstanceOf(AssertionError.class).hasMessageContaining("homepage");
        assertThat(JDK_PACKAGE.matcher("openjdk-17-jre").matches()).isTrue();
        assertThat(JDK_PACKAGE.matcher("default-jdk-headless").matches()).isTrue();
        assertThat(JDK_PACKAGE.matcher("ant-optional").matches()).isFalse();
        assertThat(javaVersion("java11-runtime")).isEqualTo("11");
    }

    @Test
    public void testParserFindsJdkNamesWithNoVersion()
    {
        assertThat(JDK_PACKAGE.matcher("java-sdk").matches()).isTrue();
        assertThat(JDK_PACKAGE.matcher("java-sdk-headless").matches()).isTrue();
        assertThat(JDK_PACKAGE.matcher("java-runtime").matches()).isTrue();
        assertThat(JDK_PACKAGE.matcher("java-runtime-headless").matches()).isTrue();
        assertThat(JDK_PACKAGE.matcher("java-common").matches()).isFalse();
        String text = "Source: cassandra\nBuild-Depends: debhelper, java-sdk-headless\nBuild-Depends-Indep: ant\nBuild-Conflicts: ant, java-runtime-headless | default-jre\n";
        Map<String, List<String>> source = fields(paragraphs(text).get(0));
        assertThat(jdkClauses(source, BUILD_DEPENDS)).containsExactly("java-sdk-headless");
        assertThat(jdkClauses(source, BUILD_CONFLICTS)).containsExactly("java-runtime-headless | default-jre");
        assertThatThrownBy(() -> javaVersion("java-runtime")).isInstanceOf(AssertionError.class).hasMessageContaining("java-runtime");
    }

    private static String read(Path path) throws IOException
    {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private static Map<String, List<String>> source() throws IOException
    {
        return fields(paragraphs(read(CONTROL)).get(0));
    }

    /**
     * The paragraphs of a control file, each a list of name and value pairs in file order.
     * A line of white space alone ends a paragraph, a line that starts with a hash is a comment,
     * and a line that starts with a space or a tab folds into the field above it. Names are in
     * lower case, since the names of control fields do not depend on case.
     */
    static List<List<String[]>> paragraphs(String text)
    {
        List<List<String[]>> paragraphs = new ArrayList<>();
        List<String[]> current = new ArrayList<>();
        for (String line : text.split("\n", -1))
        {
            if (line.trim().isEmpty())
            {
                if (!current.isEmpty())
                    paragraphs.add(current);
                current = new ArrayList<>();
            }
            else if (line.startsWith("#"))
            {
                continue;
            }
            else if (line.startsWith(" ") || line.startsWith("\t"))
            {
                assertThat(current).as("a folded line with no field above it: %s", line).isNotEmpty();
                String[] last = current.get(current.size() - 1);
                last[1] = (last[1] + ' ' + line.trim()).trim();
            }
            else
            {
                int colon = line.indexOf(':');
                assertThat(colon).as("a field line with no colon: %s", line).isPositive();
                current.add(new String[]{ line.substring(0, colon).trim().toLowerCase(Locale.ROOT), line.substring(colon + 1).trim() });
            }
        }
        if (!current.isEmpty())
            paragraphs.add(current);
        return paragraphs;
    }

    static Map<String, List<String>> fields(List<String[]> paragraph)
    {
        Map<String, List<String>> fields = new LinkedHashMap<>();
        for (String[] field : paragraph)
            fields.computeIfAbsent(field[0], name -> new ArrayList<>()).add(field[1]);
        return fields;
    }

    static String only(Map<String, List<String>> fields, String name)
    {
        List<String> values = fields.get(name);
        if (values == null || values.size() != 1)
            throw new AssertionError("expected one field " + name + " but found " + (values == null ? 0 : values.size()));
        return values.get(0);
    }

    /**
     * The clauses of the named relation fields that name a JDK package in any alternative,
     * each as written with its white space made single.
     */
    static List<String> jdkClauses(Map<String, List<String>> fields, String... names)
    {
        List<String> clauses = new ArrayList<>();
        for (String name : names)
        {
            for (String value : fields.getOrDefault(name, new ArrayList<>()))
            {
                for (String clause : value.split(","))
                {
                    for (String alternative : alternatives(clause))
                    {
                        if (JDK_PACKAGE.matcher(alternative).matches())
                        {
                            clauses.add(clause.trim().replaceAll("\\s+", " "));
                            break;
                        }
                    }
                }
            }
        }
        return clauses;
    }

    /**
     * The package names of the alternatives of one clause, without version, architecture,
     * profile or multiarch marks.
     */
    static List<String> alternatives(String clause)
    {
        List<String> names = new ArrayList<>();
        for (String alternative : clause.split("\\|"))
        {
            String name = alternative.trim().split("[\\s(\\[<]", 2)[0];
            int qualifier = name.indexOf(':');
            names.add(qualifier < 0 ? name : name.substring(0, qualifier));
        }
        return names;
    }

    static String javaVersion(String jdkPackage)
    {
        Matcher version = JAVA_VERSION.matcher(jdkPackage);
        assertThat(version.matches()).as("a Java version in the package name %s", jdkPackage).isTrue();
        return version.group(1);
    }
}

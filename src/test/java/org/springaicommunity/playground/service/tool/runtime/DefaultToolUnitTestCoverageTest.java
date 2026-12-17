/*
 * Copyright © 2025 Jemin Huh (hjm1980@gmail.com)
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
package org.springaicommunity.playground.service.tool.runtime;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultToolUnitTestCoverageTest {

    private static final Path TEST_SOURCES = Path.of("src", "test", "java");
    private static final Set<String> CATALOG_WIDE_TESTS = Set.of(
            "DefaultToolCatalogSmokeTest.java", "DefaultToolSpecFixtures.java", "DefaultToolSpecFixturesTest.java",
            "DefaultToolUnitTestCoverageTest.java", "DefaultToolsStudioBrowserlessTest.java",
            "DefaultToolTagConsistencyTest.java", "DefaultToolSpecMcpExposureTest.java");
    private static final Pattern NAME_ONLY_LISTS = Pattern.compile(
            "(?:Set|List)\\.of\\((?:[^()]|\\([^()]*\\))*\\)|@ValueSource\\([^)]*\\)", Pattern.DOTALL);
    private static final Pattern STRING_LITERAL = Pattern.compile("\"([A-Za-z][A-Za-z0-9]*)\"");

    @Test
    void everyDefaultToolHasADedicatedUnitTest() throws IOException {
        Map<String, Integer> mentions = new HashMap<>();
        try (Stream<Path> files = Files.walk(TEST_SOURCES)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (CATALOG_WIDE_TESTS.contains(file.getFileName().toString())) continue;
                String source = NAME_ONLY_LISTS.matcher(Files.readString(file)).replaceAll("");
                Matcher literal = STRING_LITERAL.matcher(source);
                while (literal.find()) mentions.merge(literal.group(1), 1, Integer::sum);
            }
        }
        List<String> uncovered = new ArrayList<>();
        for (Map<String, Object> spec : DefaultToolSpecFixtures.allSpecs()) {
            String name = (String) spec.get("name");
            if (!mentions.containsKey(name)) uncovered.add(name);
        }
        assertThat(uncovered.stream().sorted().toList())
                .as("default tools without a dedicated unit test (name the tool in a test that asserts its output)")
                .isEmpty();
    }
}

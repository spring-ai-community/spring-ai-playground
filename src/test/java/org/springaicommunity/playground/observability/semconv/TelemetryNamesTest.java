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
package org.springaicommunity.playground.observability.semconv;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class TelemetryNamesTest {

    private static final Path CONVENTIONS_PAGE = Path.of("docs/features/observability/telemetry-conventions.md");
    private static final Path OBSERVABILITY_UI = Path.of(
            "src/main/java/org/springaicommunity/playground/webui/observability");
    private static final String STANDARD_SECTION = "## Standard metrics";
    private static final String PLAYGROUND_SECTION = "## Spring AI Playground extensions";
    private static final String SPANS_SECTION = "## Spans";
    private static final Pattern CODE = Pattern.compile("`([^`]+)`");
    private static final Pattern STRING_LITERAL = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern NAME_IN_TEXT = Pattern.compile(
            "(?<![\\w.])((?:gen_ai|jvm|http|db|tomcat|saip|mcp|process|logback|application"
                    + "|spring\\.ai\\.(?!playground\\.)[a-z_]+)\\.[a-zA-Z0-9_.]*[a-zA-Z0-9_])");
    private static final Set<String> MEASUREMENT_SUFFIXES = Set.of(".count", ".sum", ".max", ".totalTime");

    private record Row(List<String> names, List<String> attributes) {}

    @Test
    void theStandardMetricTablesListExactlyTheStandardConventions() throws IOException {
        Map<String, Row> documented = metricRows(section(STANDARD_SECTION, PLAYGROUND_SECTION));

        assertThat(documented.keySet()).containsExactlyInAnyOrderElementsOf(namesOf(SemanticConventions.METRICS));
    }

    @Test
    void thePlaygroundMetricTableListsExactlyThePlaygroundConventions() throws IOException {
        Map<String, Row> documented = metricRows(firstTable(section(PLAYGROUND_SECTION, SPANS_SECTION)));

        assertThat(documented.keySet()).containsExactlyInAnyOrderElementsOf(namesOf(PlaygroundConventions.METRICS));
    }

    @Test
    void everyAttributeARowNamesIsSentWithThatMetric() throws IOException {
        Map<String, Row> rows = new LinkedHashMap<>(metricRows(section(STANDARD_SECTION, PLAYGROUND_SECTION)));
        rows.putAll(metricRows(firstTable(section(PLAYGROUND_SECTION, SPANS_SECTION))));
        Map<String, MetricConvention> conventions = conventionsByName();
        List<String> problems = new ArrayList<>();
        rows.forEach((metric, row) -> {
            for (String attribute : row.attributes()) {
                if (!conventions.get(metric).attributes().contains(attribute)) {
                    problems.add(metric + " does not send " + attribute);
                }
            }
        });

        assertThat(problems).isEmpty();
    }

    @Test
    void everyStandardAttributeTheAppSendsIsDocumented() throws IOException {
        Set<String> documented = new TreeSet<>();
        metricRows(section(STANDARD_SECTION, PLAYGROUND_SECTION)).values()
                .forEach(row -> documented.addAll(row.attributes()));
        Set<String> sent = SemanticConventions.METRICS.stream().flatMap(metric -> metric.attributes().stream())
                .filter(attribute -> !attribute.startsWith("saip."))
                .collect(Collectors.toCollection(TreeSet::new));

        assertThat(documented).containsAll(sent);
    }

    @Test
    void thePlaygroundAttributeTableMatchesWhereEachAttributeIsSent() throws IOException {
        String table = lastTable(section(PLAYGROUND_SECTION, SPANS_SECTION));
        Map<String, MetricConvention> conventions = conventionsByName();
        Set<String> documented = new TreeSet<>();
        List<String> problems = new ArrayList<>();
        for (String line : table.lines().filter(line -> line.startsWith("| `")).toList()) {
            String[] cells = line.split("\\|");
            List<String> attributes = codesIn(cells[1]);
            documented.addAll(attributes);
            for (String metric : codesIn(cells[2])) {
                MetricConvention convention = conventions.get(metric);
                if (convention == null) {
                    problems.add(metric + " is not a metric");
                    continue;
                }
                attributes.stream().filter(attribute -> !convention.attributes().contains(attribute))
                        .forEach(attribute -> problems.add(metric + " does not send " + attribute));
            }
        }
        Set<String> onStandardMetrics = SemanticConventions.METRICS.stream()
                .flatMap(metric -> metric.attributes().stream()).filter(attribute -> attribute.startsWith("saip."))
                .collect(Collectors.toCollection(TreeSet::new));

        assertThat(problems).isEmpty();
        assertThat(documented).containsAll(onStandardMetrics).containsAll(PlaygroundConventions.RESOURCE_ATTRIBUTES);
    }

    @Test
    void everyTelemetryNameInTheObservabilityScreensIsAConventionConstant() throws IOException {
        Set<String> known = constantValues();
        List<String> unknown = new ArrayList<>();
        try (Stream<Path> files = Files.walk(OBSERVABILITY_UI)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                Matcher literal = STRING_LITERAL.matcher(Files.readString(file));
                while (literal.find()) {
                    Matcher name = NAME_IN_TEXT.matcher(literal.group(1));
                    while (name.find()) {
                        if (!isKnown(name.group(1), known)) unknown.add(file.getFileName() + ": " + name.group(1));
                    }
                }
            }
        }

        assertThat(unknown).isEmpty();
    }

    private static boolean isKnown(String name, Set<String> known) {
        if (known.contains(name)) return true;
        for (String suffix : MEASUREMENT_SUFFIXES) {
            if (name.endsWith(suffix) && known.contains(name.substring(0, name.length() - suffix.length()))) {
                return true;
            }
        }
        return known.stream().anyMatch(constant -> constant.startsWith(name + "."));
    }

    private static Set<String> constantValues() {
        Set<String> values = new TreeSet<>();
        for (Class<?> holder : List.of(SemanticConventions.class, PlaygroundConventions.class,
                SpringObservationNames.class)) {
            for (Field field : holder.getDeclaredFields()) {
                int modifiers = field.getModifiers();
                if (Modifier.isStatic(modifiers) && Modifier.isPublic(modifiers) && field.getType() == String.class) {
                    try {
                        values.add((String) field.get(null));
                    } catch (IllegalAccessException exception) {
                        throw new IllegalStateException(exception);
                    }
                }
            }
        }
        return values;
    }

    private static Map<String, MetricConvention> conventionsByName() {
        return Stream.concat(SemanticConventions.METRICS.stream(), PlaygroundConventions.METRICS.stream())
                .collect(Collectors.toMap(MetricConvention::name, metric -> metric));
    }

    private static List<String> namesOf(List<MetricConvention> metrics) {
        return metrics.stream().map(MetricConvention::name).toList();
    }

    private static String section(String start, String end) throws IOException {
        String page = Files.readString(CONVENTIONS_PAGE);
        int from = page.indexOf(start);
        int to = page.indexOf(end, from);
        assertThat(from).as(start).isNotNegative();
        assertThat(to).as(end).isGreaterThan(from);
        return page.substring(from, to);
    }

    private static String firstTable(String section) {
        return tables(section).getFirst();
    }

    private static String lastTable(String section) {
        return tables(section).getLast();
    }

    private static List<String> tables(String section) {
        List<String> tables = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String line : section.lines().toList()) {
            if (line.startsWith("|")) {
                current.append(line).append('\n');
            } else if (!current.isEmpty()) {
                tables.add(current.toString());
                current.setLength(0);
            }
        }
        if (!current.isEmpty()) tables.add(current.toString());
        assertThat(tables).isNotEmpty();
        return tables;
    }

    private static Map<String, Row> metricRows(String markdown) {
        Map<String, Row> rows = new LinkedHashMap<>();
        for (String line : markdown.lines().filter(line -> line.startsWith("| `")).toList()) {
            String[] cells = line.split("\\|");
            List<String> names = expand(codesIn(cells[1]));
            String description = String.join("|", List.of(cells).subList(2, cells.length));
            int without = description.indexOf("without");
            List<String> attributes = codesIn(without < 0 ? description : description.substring(0, without))
                    .stream().filter(code -> code.contains(".") && !code.startsWith(".")).toList();
            Row row = new Row(names, attributes);
            names.forEach(name -> rows.put(name, row));
        }
        assertThat(rows).isNotEmpty();
        return rows;
    }

    private static List<String> expand(List<String> codes) {
        List<String> names = new ArrayList<>();
        String base = null;
        for (String code : codes) {
            if (code.startsWith(".") && base != null) {
                names.add(base.substring(0, base.lastIndexOf('.')) + code);
            } else {
                base = code;
                names.add(code);
            }
        }
        return names;
    }

    private static List<String> codesIn(String text) {
        List<String> codes = new ArrayList<>();
        Matcher matcher = CODE.matcher(text);
        while (matcher.find()) codes.add(matcher.group(1));
        return codes;
    }
}

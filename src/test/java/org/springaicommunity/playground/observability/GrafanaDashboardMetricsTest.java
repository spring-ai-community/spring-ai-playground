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
package org.springaicommunity.playground.observability;

import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.observability.semconv.MetricConvention;
import org.springaicommunity.playground.observability.semconv.MetricConvention.Instrument;
import org.springaicommunity.playground.observability.semconv.MetricConvention.Unit;
import org.springaicommunity.playground.observability.semconv.PlaygroundConventions;
import org.springaicommunity.playground.observability.semconv.SemanticConventions;
import org.springaicommunity.playground.observability.semconv.SpringObservationNames;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class GrafanaDashboardMetricsTest {

    private static final Path DASHBOARDS = Path.of("grafana/dashboards");
    private static final String COLLECTOR_METRICS = "otelcol_";
    private static final Set<String> IDENTITY_LABELS = Set.of("job", "instance", "le",
            label(PlaygroundConventions.SOURCE_KIND), label(PlaygroundConventions.SHIPYARD_TARGET));

    private static final MetricConvention OLDER_TOKEN_USAGE = new MetricConvention(SpringObservationNames.TOKEN_USAGE,
            Instrument.HISTOGRAM, Unit.NONE, union(SemanticConventions.INFERENCE_ATTRIBUTES,
                    List.of("gen_ai.token.type", SemanticConventions.SERVER_ADDRESS)));
    private static final MetricConvention PROCESS_START_TIME = new MetricConvention(
            SpringObservationNames.PROCESS_START_TIME, Instrument.GAUGE, Unit.SECONDS, List.of());
    private static final MetricConvention RESOURCE = new MetricConvention("target_info", Instrument.GAUGE, Unit.NONE,
            PlaygroundConventions.RESOURCE_ATTRIBUTES);

    private static final Map<String, MetricConvention> CATALOGUE = Stream.of(SemanticConventions.METRICS.stream(),
                    PlaygroundConventions.METRICS.stream(), Stream.of(OLDER_TOKEN_USAGE, PROCESS_START_TIME, RESOURCE))
            .flatMap(metrics -> metrics)
            .collect(Collectors.toMap(MetricConvention::prometheusName, metric -> metric));

    private static final Pattern SELECTED_METRIC = Pattern.compile("([a-z_][a-z0-9_]*)\\{");
    private static final Pattern NAME_MATCHER = Pattern.compile("__name__=~\"([a-z0-9_]+)");
    private static final Pattern MATCHED_LABEL = Pattern.compile("[{,]\\s*([a-z_][a-z0-9_]*)\\s*(?:=~|!~|!=|=)");
    private static final Pattern GROUPING = Pattern.compile("\\b(?:by|on) \\(([^)]*)\\)");
    private static final Pattern LEGEND_LABEL = Pattern.compile("\\{\\{\\s*([a-z_][a-z0-9_]*)\\s*}}");
    private static final Pattern HISTOGRAM_PART = Pattern.compile("_(bucket|count|sum)$");
    private static final Pattern EXPERIMENTAL_FUNCTION = Pattern.compile(
            "\\b(first_over_time|ts_of_[a-z_]+_over_time|mad_over_time|sort_by_label|sort_by_label_desc|info|"
                    + "limitk|limit_ratio|double_exponential_smoothing)\\s*\\(");
    private static final Pattern PLAYGROUND_NAME = Pattern.compile("saip[_.][a-z]");
    private static final Pattern OLLAMA_NAME = Pattern.compile("ollama[_.][a-z]");

    private static final Pattern QUOTED_REGEX_VARIABLE = Pattern.compile("\"\\$\\{[a-z_]+:regex}\"");
    private static final Pattern RAW_REGEX_VARIABLE = Pattern.compile("`\\$\\{[a-z_]+:regex}`");

    private record Query(String dashboard, String panel, String expression, String legend) {}

    @Test
    void everyQueriedMetricAndLabelIsInTheConventionCatalogue() throws IOException {
        List<String> problems = new ArrayList<>();
        for (Query query : prometheusQueries()) {
            Set<String> metrics = metricsOf(query.expression());
            Set<String> allowed = new LinkedHashSet<>(IDENTITY_LABELS);
            for (String metric : metrics) {
                if (COLLECTOR_METRICS.equals(metric)) continue;
                MetricConvention convention = CATALOGUE.get(metric);
                if (convention == null) {
                    problems.add(query.dashboard() + " / " + query.panel() + ": unknown metric " + metric);
                } else {
                    convention.attributes().forEach(attribute -> allowed.add(label(attribute)));
                }
            }
            for (String label : labelsOf(query)) {
                if (!allowed.contains(label)) {
                    problems.add(query.dashboard() + " / " + query.panel() + ": label " + label
                            + " is not sent with " + metrics);
                }
            }
        }

        assertThat(problems).isEmpty();
    }

    @Test
    void everyConventionMetricHasItsOwnPrometheusName() {
        long declared = SemanticConventions.METRICS.size() + PlaygroundConventions.METRICS.size();

        assertThat(Stream.concat(SemanticConventions.METRICS.stream(), PlaygroundConventions.METRICS.stream())
                .map(MetricConvention::prometheusName).distinct().count()).isEqualTo(declared);
    }

    @Test
    void theStandardSetNeedsNoPlaygroundOrOllamaMetric() throws IOException {
        for (Path file : dashboardFiles()) {
            String name = file.getFileName().toString();
            String json = Files.readString(file);
            if (name.startsWith("genai-")) {
                assertThat(PLAYGROUND_NAME.matcher(json).find()).as(name).isFalse();
                assertThat(OLLAMA_NAME.matcher(json).find()).as(name).isFalse();
            } else {
                assertThat(name).startsWith("saip-");
            }
        }
    }

    @Test
    void noQueryNeedsAnExperimentalPromqlFunction() throws IOException {
        assertThat(prometheusQueries()).noneMatch(query -> EXPERIMENTAL_FUNCTION.matcher(query.expression()).find());
    }

    @Test
    void regexVariablesInTraceqlAndLogqlAreRawStrings() throws IOException {
        List<Query> queries = queriesOf(Set.of("tempo", "loki"));

        assertThat(queries).noneMatch(query -> QUOTED_REGEX_VARIABLE.matcher(query.expression()).find());
        assertThat(queries).filteredOn(query -> RAW_REGEX_VARIABLE.matcher(query.expression()).find())
                .extracting(Query::dashboard).contains("genai-traces.json", "genai-logs.json");
    }

    @Test
    void everyTraceTableAsksForTheMostRecentTraces() throws IOException {
        assertThat(queriesOf(Set.of("tempo"))).isNotEmpty()
                .allMatch(query -> query.expression().endsWith(" with (most_recent=true)"));
    }

    private static String label(String attribute) {
        return attribute.replace('.', '_');
    }

    private static List<String> union(List<String> first, List<String> second) {
        List<String> result = new ArrayList<>(first);
        result.addAll(second);
        return result;
    }

    private static List<Path> dashboardFiles() throws IOException {
        try (Stream<Path> files = Files.list(DASHBOARDS)) {
            return files.filter(path -> path.toString().endsWith(".json")).sorted().toList();
        }
    }

    private static List<Query> prometheusQueries() throws IOException {
        return queriesOf(Set.of("prometheus"));
    }

    private static List<Query> queriesOf(Set<String> datasourceTypes) throws IOException {
        List<Query> queries = new ArrayList<>();
        ObjectMapper mapper = new ObjectMapper();
        for (Path file : dashboardFiles()) {
            JsonNode dashboard = mapper.readTree(Files.readString(file));
            for (JsonNode panel : dashboard.path("panels")) {
                for (JsonNode target : panel.path("targets")) {
                    if (datasourceTypes.contains(target.path("datasource").path("type").asString(""))) {
                        String expression = target.has("expr") ? target.path("expr").asString("")
                                : target.path("query").asString("");
                        queries.add(new Query(file.getFileName().toString(), panel.path("title").asString(""),
                                expression, target.path("legendFormat").asString("")));
                    }
                }
            }
            if (datasourceTypes.contains("prometheus")) {
                for (JsonNode variable : dashboard.path("templating").path("list")) {
                    if ("query".equals(variable.path("type").asString(""))) {
                        queries.add(new Query(file.getFileName().toString(), "variable " + variable.path("name")
                                .asString(""), variable.path("definition").asString(""), ""));
                    }
                }
            }
        }
        assertThat(queries).isNotEmpty();
        return queries;
    }

    private static Set<String> metricsOf(String expression) {
        Set<String> metrics = new TreeSet<>();
        Stream.of(SELECTED_METRIC, NAME_MATCHER).forEach(pattern -> {
            Matcher matcher = pattern.matcher(expression);
            while (matcher.find()) {
                String name = matcher.group(1);
                metrics.add(CATALOGUE.containsKey(name) ? name : HISTOGRAM_PART.matcher(name).replaceFirst(""));
            }
        });
        metrics.remove("label_values");
        return metrics;
    }

    private static Set<String> labelsOf(Query query) {
        Set<String> labels = new TreeSet<>();
        Matcher matched = MATCHED_LABEL.matcher(query.expression());
        while (matched.find()) labels.add(matched.group(1));
        Matcher grouping = GROUPING.matcher(query.expression());
        while (grouping.find()) {
            for (String label : grouping.group(1).split(",")) {
                if (!label.isBlank()) labels.add(label.trim());
            }
        }
        Matcher legend = LEGEND_LABEL.matcher(query.legend());
        while (legend.find()) labels.add(legend.group(1));
        labels.remove("__name__");
        return labels;
    }
}

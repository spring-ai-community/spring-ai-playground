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
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class GrafanaDashboardMetricsTest {

    private static final Path DASHBOARDS = Path.of("grafana/dashboards");
    private static final Path SOURCES = Path.of("src/main/java");
    private static final Set<String> IDENTITY_LABELS = Set.of("service_name", "service_instance_id",
            "saip_source_kind", "saip_shipyard_target", "le");
    private static final Map<String, String> APP_METERS = Map.ofEntries(
            Map.entry("saip_mcp_primitive_seconds", "saip.mcp.primitive"),
            Map.entry("saip_mcp_server_lifecycle_total", "saip.mcp.server.lifecycle"),
            Map.entry("saip_mcp_server_handler_total", "saip.mcp.server.handler"),
            Map.entry("saip_mcp_oauth_authorized_total", "saip.mcp.oauth.authorized"),
            Map.entry("saip_mcp_hitl_decision_total", "saip.mcp.hitl.decision"),
            Map.entry("saip_mcp_proxied_call_seconds", "saip.mcp.proxied.call"),
            Map.entry("saip_sandbox_guard_blocked_total", "saip.sandbox.guard.blocked"),
            Map.entry("saip_chat_user_choice_total", "saip.chat.user.choice"),
            Map.entry("saip_mgmt_call_total", "saip.mgmt.call"),
            Map.entry("saip_chat_tool_loop_total", "saip.chat.tool.loop"),
            Map.entry("saip_tool_risk_total", "saip.tool.risk"),
            Map.entry("saip_risk_signal_total", "saip.risk.signal"),
            Map.entry("saip_ollama_up", "saip.ollama.up"),
            Map.entry("saip_ollama_models_running", "saip.ollama.models.running"),
            Map.entry("saip_ollama_models_installed", "saip.ollama.models.installed"),
            Map.entry("saip_ollama_vram_bytes", "saip.ollama.vram.bytes"));
    private static final Map<String, Set<String>> FRAMEWORK_METERS = Map.ofEntries(
            Map.entry("gen_ai_client_operation_seconds",
                    Set.of("gen_ai_request_model", "gen_ai_system", "gen_ai_operation_name", "error")),
            Map.entry("gen_ai_client_token_usage_total",
                    Set.of("gen_ai_token_type", "gen_ai_request_model", "gen_ai_system")),
            Map.entry("spring_ai_chat_client_seconds", Set.of("error")),
            Map.entry("spring_ai_tool_seconds", Set.of("error")),
            Map.entry("db_vector_client_operation_seconds", Set.of("db_operation_name", "db_system", "error")),
            Map.entry("http_server_requests_seconds", Set.of("status", "uri")),
            Map.entry("process_uptime_seconds", Set.of()),
            Map.entry("process_start_time_seconds", Set.of()),
            Map.entry("process_cpu_usage", Set.of()),
            Map.entry("system_cpu_usage", Set.of()),
            Map.entry("jvm_memory_used_bytes", Set.of("area")),
            Map.entry("jvm_memory_max_bytes", Set.of("area")),
            Map.entry("jvm_gc_pause_seconds", Set.of()),
            Map.entry("jvm_threads_live", Set.of()),
            Map.entry("tomcat_sessions_active_current", Set.of()),
            Map.entry("disk_free_bytes", Set.of()));

    private static final Pattern SELECTED_METRIC = Pattern.compile("([a-z_][a-z0-9_]*)\\{");
    private static final Pattern NAME_MATCHER = Pattern.compile("__name__=~\"([a-z0-9_]+)");
    private static final Pattern MATCHED_LABEL = Pattern.compile("[{,]\\s*([a-z_][a-z0-9_]*)\\s*(?:=~|!~|!=|=)");
    private static final Pattern GROUPING = Pattern.compile("\\bby \\(([^)]*)\\)");
    private static final Pattern LEGEND_LABEL = Pattern.compile("\\{\\{\\s*([a-z_][a-z0-9_]*)\\s*}}");
    private static final Pattern STRING_LITERAL = Pattern.compile("\"([A-Za-z_][A-Za-z0-9_.]*)\"");
    private static final Pattern HISTOGRAM_PART = Pattern.compile("_(bucket|count|sum)$");
    private static final Pattern EXPERIMENTAL_FUNCTION = Pattern.compile(
            "\\b(first_over_time|ts_of_[a-z_]+_over_time|mad_over_time|sort_by_label|sort_by_label_desc|info|"
                    + "limitk|limit_ratio|double_exponential_smoothing)\\s*\\(");

    private static final Pattern QUOTED_REGEX_VARIABLE = Pattern.compile("\"\\$\\{[a-z_]+:regex}\"");
    private static final Pattern RAW_REGEX_VARIABLE = Pattern.compile("`\\$\\{[a-z_]+:regex}`");

    private record Query(String dashboard, String panel, String expression, String legend) {}

    @Test
    void everyQueriedMetricAndLabelIsOneTheAppEmits() throws IOException {
        List<String> problems = new ArrayList<>();
        for (Query query : prometheusQueries()) {
            Set<String> metrics = metricsOf(query.expression());
            Set<String> allowed = new LinkedHashSet<>(IDENTITY_LABELS);
            for (String metric : metrics) {
                if (APP_METERS.containsKey(metric)) {
                    allowed.addAll(labelsDeclaredWith(APP_METERS.get(metric)));
                } else if (FRAMEWORK_METERS.containsKey(metric)) {
                    allowed.addAll(FRAMEWORK_METERS.get(metric));
                } else {
                    problems.add(query.dashboard() + " / " + query.panel() + ": unknown metric " + metric);
                }
            }
            for (String label : labelsOf(query)) {
                if (!allowed.contains(label)) {
                    problems.add(query.dashboard() + " / " + query.panel() + ": label " + label
                            + " is not emitted with " + metrics);
                }
            }
        }

        assertThat(problems).isEmpty();
    }

    @Test
    void everyAppMeterInTheCatalogueExistsInTheSources() throws IOException {
        for (String meter : APP_METERS.values()) {
            assertThat(labelsDeclaredWith(meter)).as(meter).isNotEmpty();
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
                .extracting(Query::dashboard).contains("saip-traces.json", "saip-logs.json");
    }

    @Test
    void everyTraceTableAsksForTheMostRecentTraces() throws IOException {
        assertThat(queriesOf(Set.of("tempo"))).isNotEmpty()
                .allMatch(query -> query.expression().endsWith(" with (most_recent=true)"));
    }

    private static List<Query> prometheusQueries() throws IOException {
        return queriesOf(Set.of("prometheus"));
    }

    private static List<Query> queriesOf(Set<String> datasourceTypes) throws IOException {
        List<Query> queries = new ArrayList<>();
        ObjectMapper mapper = new ObjectMapper();
        try (Stream<Path> files = Files.list(DASHBOARDS)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".json")).sorted().toList()) {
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
                metrics.add(HISTOGRAM_PART.matcher(matcher.group(1)).replaceFirst(""));
            }
        });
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

    private static Set<String> labelsDeclaredWith(String meter) throws IOException {
        Set<String> labels = new TreeSet<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String source = Files.readString(file);
                if (!source.contains("\"" + meter + "\"")) continue;
                Matcher literal = STRING_LITERAL.matcher(source);
                while (literal.find()) labels.add(literal.group(1).replace('.', '_'));
            }
        }
        return labels;
    }
}

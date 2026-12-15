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
package org.springaicommunity.playground.webui.observability;

import com.vaadin.browserless.SpringBrowserlessTest;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.VaadinIcon;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.observability.McpRiskEventRingBuffer;
import org.springaicommunity.playground.observability.ObservabilityRingBuffer;
import org.springaicommunity.playground.observability.SpanRecord;
import org.springaicommunity.playground.observability.TraceRecord;
import org.springaicommunity.playground.observability.semconv.PlaygroundConventions;
import org.springaicommunity.playground.observability.semconv.SemanticConventions;
import org.springaicommunity.playground.webui.observability.components.ChartCanvas;
import org.springaicommunity.playground.webui.observability.components.KpiCard;
import org.springaicommunity.playground.webui.observability.ObservabilityDashboardSidebar.DashboardEntry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springaicommunity.playground.service.management.ManagementAuditLog;
import org.springaicommunity.playground.service.management.ManagementToolRegistrar;
import org.springaicommunity.playground.service.management.ManagementOutcome;
import org.springaicommunity.playground.service.management.ApprovalLevel;
import org.springaicommunity.playground.observability.system.SystemMetricsSnapshot;
import org.springaicommunity.playground.observability.Window;
import com.vaadin.flow.component.UI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringBootTest
class ObservabilityDataSweepTest extends SpringBrowserlessTest {

    private static final List<DashboardEntry> ALL_DASHBOARDS = List.of(
            new DashboardEntry("overview", "Overview", VaadinIcon.DASHBOARD),
            new DashboardEntry("agentic-chat", "Agentic Chat", VaadinIcon.CHAT),
            new DashboardEntry("tokens", "Tokens & Cost", VaadinIcon.MONEY),
            new DashboardEntry("llm", "AI Models", VaadinIcon.CUBES),
            new DashboardEntry("tools", "Tool Studio", VaadinIcon.TOOLS),
            new DashboardEntry("mcp", "MCP Servers", VaadinIcon.TOOLBOX),
            new DashboardEntry("mcp-primitives", "MCP Inspector", VaadinIcon.SEARCH),
            new DashboardEntry("safety", "Safety", VaadinIcon.SHIELD),
            new DashboardEntry("vector", "Vector Database", VaadinIcon.SEARCH_PLUS),
            new DashboardEntry("host", "Host", VaadinIcon.SERVER),
            new DashboardEntry("ollama", "Ollama", VaadinIcon.HARDDRIVE),
            new DashboardEntry("web-application", "Web Application", VaadinIcon.GLOBE_WIRE),
            new DashboardEntry("logs", "Logs", VaadinIcon.FILE_TEXT_O),
            new DashboardEntry("traces", "Traces", VaadinIcon.SITEMAP));

    @Autowired
    private ObservabilityRingBuffer buffer;

    @Autowired
    private McpRiskEventRingBuffer riskEventBuffer;

    @Autowired
    private MeterRegistry meterRegistry;

    @Test
    void dashboardsRenderSeededTrafficAndTraceDetailOpens() {
        seedTraffic();

        ObservabilityView view = navigate(ObservabilityView.class);
        ObservabilityDashboardSidebar sidebar = $(ObservabilityDashboardSidebar.class, view).first();
        for (DashboardEntry entry : ALL_DASHBOARDS) {
            sidebar.select(entry);
            roundTrip();
        }

        sidebar.select(new DashboardEntry("traces", "Traces", VaadinIcon.SITEMAP));
        roundTrip();

        String detail = openTraceDetail(view, "qwen-seed");
        assertThat(detail).contains("qwen-seed:1b").contains("getWeather").contains("weather-server");
    }

    @Test
    void seededTracesAndRiskEventsSurfaceOnTheirOwnDashboards() {
        seedTraffic();

        ObservabilityView view = navigate(ObservabilityView.class);
        ObservabilityDashboardSidebar sidebar = $(ObservabilityDashboardSidebar.class, view).first();

        sidebar.select(new DashboardEntry("traces", "Traces", VaadinIcon.SITEMAP));
        roundTrip();
        assertThat($(TracesTab.class, view).first().getElement().getTextRecursively())
                .contains("qwen-seed:1b").contains("conv-seed");

        sidebar.select(new DashboardEntry("safety", "Safety", VaadinIcon.SHIELD));
        roundTrip();
        assertThat($(SafetyTab.class, view).first().getElement().getTextRecursively())
                .contains("tool-poisoning").contains("seeded risk event");
    }

    @Test
    void stoppedTraceShowsDashesForUnrecordedTokensAndStoppedAsFinishReason() {
        long now = System.currentTimeMillis();
        TraceRecord stopped = new TraceRecord("seed-trace-stopped", "conv-stopped", "msg-stopped", "ollama",
                "qwen-stopped:1b", now - 5_000L, 800L, TraceRecord.STATUS_CANCELLED, null, null, null, null,
                false, 0, false, "user-seed", "session-seed", Set.of(), Set.of(), List.of(), Map.of());
        this.buffer.add(stopped);

        ObservabilityView view = navigate(ObservabilityView.class);
        ObservabilityDashboardSidebar sidebar = $(ObservabilityDashboardSidebar.class, view).first();
        sidebar.select(new DashboardEntry("traces", "Traces", VaadinIcon.SITEMAP));
        roundTrip();
        assertThat(traceCard(view, "qwen-stopped").getElement().getTextRecursively())
                .contains("—/— tok").doesNotContain("0/0 tok");

        String detail = openTraceDetail(view, "qwen-stopped");
        assertThat(detail).contains("In tokens—").contains("Out tokens—").contains("Finish reasonstopped")
                .doesNotContain("In tokens0").doesNotContain("Out tokens0");
    }

    @Test
    void seededMcpSandboxAndHitlMetersSurfaceOnTheirDashboards() {
        seedMeters();

        ObservabilityView view = navigate(ObservabilityView.class);
        ObservabilityDashboardSidebar sidebar = $(ObservabilityDashboardSidebar.class, view).first();

        sidebar.select(new DashboardEntry("mcp-primitives", "MCP Inspector", VaadinIcon.SEARCH));
        roundTrip();
        McpPrimitivesTab primitivesTab = $(McpPrimitivesTab.class, view).first();
        assertThat(primitivesTab.getElement().getTextRecursively()).contains("Error rate")
                .doesNotContain("Error rate0.0%").doesNotContain("Sampling / Elicitation0");
        assertThat(chartOptionsOf(primitivesTab)).contains("seed/primitive").contains("seed-primitive-server")
                .contains("seed/handler / success");

        sidebar.select(new DashboardEntry("safety", "Safety", VaadinIcon.SHIELD));
        roundTrip();
        SafetyTab safetyTab = $(SafetyTab.class, view).first();
        assertThat(safetyTab.getElement().getTextRecursively()).contains("HITL decisions")
                .doesNotContain("· 0 HITL decisions").doesNotContain("Sandbox guard blocks0");
        assertThat(chartOptionsOf(safetyTab)).contains("seed-side / seed-hitl-outcome")
                .contains("seed-category / seed-reason");

        sidebar.select(new DashboardEntry("tools", "Tool Studio", VaadinIcon.TOOLS));
        roundTrip();
        assertThat(chartOptionsOf($(ToolsTab.class, view).first())).contains("seed-category / seed-reason");

        sidebar.select(new DashboardEntry("mcp", "MCP Servers", VaadinIcon.TOOLBOX));
        roundTrip();
        assertThat(chartOptionsOf($(McpTab.class, view).first())).contains("seed-lifecycle-outcome");
    }

    @Test
    void theHostDashboardShowsTheLiveJvmMeters() {
        System.gc();

        ObservabilityView view = navigate(ObservabilityView.class);
        $(ObservabilityDashboardSidebar.class, view).first()
                .select(new DashboardEntry("host", "Host", VaadinIcon.SERVER));
        roundTrip();
        Map<String, String> kpis = kpiValues($(HostRuntimeTab.class, view).first());

        for (String label : List.of("Heap used", "Process CPU", "Threads (live)", "Classes loaded", "Disk free",
                "GC count (lifetime)", "Process CPU time (cum.)")) {
            assertThat(kpis).as("KPI %s in %s", label, kpis).containsKey(label);
            assertThat(kpis.get(label)).as("KPI %s", label).isNotBlank().isNotEqualTo("—")
                    .doesNotStartWith("0 ").isNotEqualTo("0");
        }
    }

    private Map<String, String> kpiValues(Component tab) {
        Map<String, String> values = new LinkedHashMap<>();
        for (KpiCard card : $(KpiCard.class, tab).all()) {
            List<Component> parts = card.getChildren().toList();
            values.put(parts.get(0).getElement().getText(), parts.get(1).getElement().getText());
        }
        return values;
    }

    private void seedMeters() {
        Timer.builder(SemanticConventions.MCP_CLIENT_OPERATION_DURATION)
                .tags(SemanticConventions.MCP_METHOD_NAME, "seed/primitive",
                        SemanticConventions.ERROR_TYPE, "java.io.IOException",
                        PlaygroundConventions.MCP_SERVER, "seed-primitive-server")
                .register(this.meterRegistry).record(Duration.ofMillis(40));
        Timer.builder(SemanticConventions.MCP_SERVER_OPERATION_DURATION)
                .tags(SemanticConventions.MCP_METHOD_NAME, "seed/handler", SemanticConventions.ERROR_TYPE, "")
                .register(this.meterRegistry).record(Duration.ofMillis(20));
        this.meterRegistry.counter(PlaygroundConventions.MCP_CONNECTION,
                PlaygroundConventions.MCP_CONNECTION_OUTCOME, "seed-lifecycle-outcome",
                PlaygroundConventions.MCP_SERVER, "seed-lifecycle-server",
                SemanticConventions.NETWORK_TRANSPORT, "tcp").increment();
        this.meterRegistry.counter(PlaygroundConventions.SANDBOX_BLOCKED, PlaygroundConventions.SANDBOX_CATEGORY,
                "seed-category", PlaygroundConventions.SANDBOX_REASON, "seed-reason").increment();
        this.meterRegistry.counter(PlaygroundConventions.HITL_DECISION, PlaygroundConventions.HITL_OUTCOME,
                "seed-hitl-outcome", PlaygroundConventions.HITL_SIDE, "seed-side").increment();
    }

    private String chartOptionsOf(Component tab) {
        return $(ChartCanvas.class, tab).all().stream()
                .map(chart -> chart.getElement().getProperty("chartOption", ""))
                .collect(Collectors.joining("\n"));
    }

    private Div traceCard(ObservabilityView view, String marker) {
        return $(Div.class, view)
                .withCondition(div -> "pointer".equals(div.getStyle().get("cursor"))
                        && div.getElement().getTextRecursively().contains(marker))
                .first();
    }

    private String openTraceDetail(ObservabilityView view, String marker) {
        for (int click = 0; click < 2; click++) {
            Div card = traceCard(view, marker);
            ComponentUtil.fireEvent(card, new ClickEvent<>(card));
            roundTrip();
            var dialogs = $(TraceDetailDialog.class).withCondition(dialog ->
                    dialog.getElement().getTextRecursively().contains(marker)).all();
            if (!dialogs.isEmpty()) return dialogs.getFirst().getElement().getTextRecursively();
        }
        throw new AssertionError("trace detail did not open for " + marker);
    }

    private void seedTraffic() {
        long now = System.currentTimeMillis();
        this.buffer.add(chatTrace("seed-trace-ok", now - 60_000L, "OK", "stop"));
        this.buffer.add(chatTrace("seed-trace-error", now - 30_000L, "ERROR", "error"));
        this.riskEventBuffer.record(new McpRiskEventRingBuffer.RiskEvent(now - 10_000L,
                "tool-poisoning", "HIGH", "seeded risk event"));
    }

    private static TraceRecord chatTrace(String traceId, long startEpochMs, String status, String finishReason) {
        List<SpanRecord> spans = List.of(
                new SpanRecord("root-" + traceId, null, "spring.ai.chat.client", startEpochMs, 1200L, status,
                        Map.of("conversation.id", "conv-seed")),
                new SpanRecord("model-" + traceId, "root-" + traceId, "gen_ai.client.operation",
                        startEpochMs + 5L, 900L, status,
                        Map.of("gen_ai.system", "ollama",
                                "gen_ai.request.model", "qwen-seed:1b",
                                "gen_ai.usage.input_tokens", "120",
                                "gen_ai.usage.output_tokens", "340",
                                "gen_ai.response.finish_reasons", finishReason)),
                new SpanRecord("tool-" + traceId, "root-" + traceId, "spring.ai.tool",
                        startEpochMs + 20L, 50L, status,
                        Map.of("spring.ai.tool.definition.name", "getWeather",
                                "saip.mcp.server", "weather-server")),
                new SpanRecord("vector-" + traceId, "root-" + traceId, "db.vector.client.operation",
                        startEpochMs + 40L, 30L, status, Map.of()));
        return new TraceRecord(traceId, "conv-seed", "msg-" + traceId, "ollama", "qwen-seed:1b",
                startEpochMs, 1234L, status, 120L, 340L, 460L, finishReason, true, 1, true,
                "user-seed", "session-seed", Set.of("getWeather"), Set.of("weather-server"), spans, Map.of());
    }

    @Autowired
    private ManagementAuditLog auditLog;

    @Autowired
    private SystemMetricsSnapshot systemMetrics;

    @Autowired
    private ManagementToolRegistrar managementRegistrar;

    private Div auditRowTitled(SafetyTab safetyTab, String title) {
        return $(Div.class, safetyTab)
                .withCondition(row -> title.equals(row.getElement().getAttribute("title"))).first();
    }

    @Test
    void aChangeAPersonMadeIsListedWithItsSummaryAndAToolCallWithItsDuration() {
        this.auditLog.recordPersonChange("app:mcp.delete", ApprovalLevel.DESTRUCTIVE,
                "Deleted MCP server 'seed-desk'.");
        this.auditLog.record(new ManagementAuditLog.Entry(System.currentTimeMillis(), "Seed Client 1.0",
                "saip_seed_tool", ApprovalLevel.READ, ManagementOutcome.OK, "listed the seeds", 42L));

        ObservabilityView view = navigate(ObservabilityView.class);
        $(ObservabilityDashboardSidebar.class, view).first()
                .select(new DashboardEntry("safety", "Safety", VaadinIcon.SHIELD));
        roundTrip();
        SafetyTab safetyTab = $(SafetyTab.class, view).first();

        assertThat(auditRowTitled(safetyTab, "Deleted MCP server 'seed-desk'.").getElement().getTextRecursively())
                .contains("app:mcp.delete (destructive)")
                .contains(ManagementAuditLog.PERSON + " · Deleted MCP server 'seed-desk'.")
                .doesNotContain(" ms");
        assertThat(auditRowTitled(safetyTab, "listed the seeds").getElement().getTextRecursively())
                .contains("saip_seed_tool (read)").contains("Seed Client 1.0 · 42 ms");
    }

    @Test
    void anEmptyManagementLogSaysWhatWillBeRecorded() {
        ManagementAuditLog emptyLog = mock(ManagementAuditLog.class);
        when(emptyLog.snapshot()).thenReturn(List.of());
        SafetyTab safetyTab = new SafetyTab(this.systemMetrics, this.riskEventBuffer, emptyLog,
                this.managementRegistrar);
        UI.getCurrent().add(safetyTab);

        safetyTab.refresh(Window.LAST_5M);

        assertThat(safetyTab.getElement().getTextRecursively()).contains("No management tool calls or MCP changes "
                + "yet. Every saip_ tool call an AI client makes, and every MCP server, exposure or access change "
                + "a person makes in the app, is recorded here and kept across restarts.");
    }
}

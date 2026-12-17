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
package org.springaicommunity.playground.management;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.modelcontextprotocol.server.McpSyncServerExchange;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.ElicitResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.SpringAiPlaygroundOptions;
import org.springaicommunity.playground.SpringAiPlaygroundOptions.ApprovalMode;
import org.springaicommunity.playground.management.tools.McpCallManagementContribution;
import org.springaicommunity.playground.management.tools.McpInspectManagementContribution;
import org.springaicommunity.playground.management.tools.McpManagementContribution;
import org.springaicommunity.playground.management.tools.McpRegisterManagementContribution;
import org.springaicommunity.playground.management.tools.ShipyardManagementContribution;
import org.springaicommunity.playground.observability.McpRiskEventRingBuffer;
import org.springaicommunity.playground.service.audit.ApprovalLevel;
import org.springaicommunity.playground.service.audit.ManagementAuditLog;
import org.springaicommunity.playground.service.audit.ManagementOutcome;
import org.springaicommunity.playground.service.mcp.ApprovalConfirmation;
import org.springaicommunity.playground.service.mcp.McpRegistrationService;
import org.springaicommunity.playground.service.mcp.McpRegistrationService.RegistrationPlan;
import org.springaicommunity.playground.service.mcp.McpRegistrationService.RegistrationResult;
import org.springaicommunity.playground.service.mcp.McpServerHitlToolGate;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.ContentView;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.ResourcesView;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.ToolCallPlan;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.ToolCallView;
import org.springaicommunity.playground.service.mcp.McpServerOverviewService;
import org.springaicommunity.playground.service.mcp.McpServerOverviewService.ServerOverview;
import org.springaicommunity.playground.service.mcp.bundle.BundleExportService;
import org.springaicommunity.playground.service.mcp.bundle.BundleManifest;
import org.springaicommunity.playground.service.mcp.bundle.BundleRegistryService.BundleEntry;
import org.springaicommunity.playground.service.mcp.bundle.ConfiguredBundleExporter;
import org.springaicommunity.playground.service.mcp.bundle.ConnectionSnippetService;
import org.springaicommunity.playground.service.mcp.bundle.DeployTargetService;
import org.springaicommunity.playground.service.mcp.bundle.RunPlanner;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.ConsoleAccess;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.ConsoleLink;
import org.springaicommunity.playground.service.mcp.client.McpClientService;
import org.springaicommunity.playground.service.mcp.client.McpClientService.ServerStatus;
import org.springaicommunity.playground.service.mcp.client.McpTransportType;
import org.springaicommunity.playground.service.mcp.risk.McpRegistrationRiskPreview.RegistrationPreview;
import org.springaicommunity.playground.service.tool.ToolManifest.Sandbox.RiskLevel;
import org.springframework.beans.factory.ObjectProvider;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ManagementAuditTrailTest {

    private static final String CLIENT = "cursor 1.0.0";

    @SuppressWarnings("unchecked")
    private final ObjectProvider<McpClientService> clientServiceProvider = mock(ObjectProvider.class);
    private final McpServerInspectionService inspectionService = mock(McpServerInspectionService.class);
    private final McpRegistrationService registrationService = mock(McpRegistrationService.class);
    private final ShipyardService shipyardService = mock(ShipyardService.class);
    private final SpringAiPlaygroundOptions options = ManagementTestSupport.options(ApprovalMode.DESTRUCTIVE);
    private final McpRiskEventRingBuffer riskEvents = new McpRiskEventRingBuffer();
    private final ManagementAuditLog auditLog = ManagementTestSupport.auditLog(this.options, this.riskEvents);
    private final ManagementApprovalGate gate = new ManagementApprovalGate(this.options,
            this.clientServiceProvider, this.auditLog, new SimpleMeterRegistry(), ManagementTestSupport.SOURCE);
    private final McpSyncServerExchange exchange = ManagementTestSupport.exchange("cursor", true);

    @BeforeEach
    void aPersonApprovesByDefault() {
        when(this.exchange.createElicitation(any())).thenReturn(ApprovalConfirmation.accepted());
    }

    private CallToolResult call(ManagementToolContribution contribution, String toolName,
            Map<String, Object> arguments) {
        ManagementTool tool = contribution.tools().stream()
                .filter(candidate -> candidate.name().equals(toolName)).findFirst().orElseThrow();
        return this.gate.wrap(tool).callHandler().apply(this.exchange, new CallToolRequest(toolName, arguments));
    }

    private ManagementAuditLog.Entry onlyEntry() {
        assertThat(this.auditLog.snapshot()).hasSize(1);
        return this.auditLog.snapshot().getFirst();
    }

    private static RegistrationPlan registryPlan() {
        McpServerInfo info = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "wiki", "d", 0L, 0L,
                "{\"url\":\"https://mcp.example.com\",\"endpoint\":\"/mcp\"}");
        return new RegistrationPlan(info, new RegistrationPreview(RiskLevel.L4, null, Map.of(), false), null);
    }

    private static RegistrationResult registered(RegistrationPlan plan) {
        return new RegistrationResult(new ServerOverview("wiki", McpTransportType.STREAMABLE_HTTP, ServerStatus.OK,
                null, null, Set.of(), RiskLevel.L4, "CUSTOM", Set.of(), "d", false, true), 3, plan.risk());
    }

    @Test
    void callingAToolOfAnotherServerLeavesAnEntryWithMaskedArgumentsAndTheResult() {
        when(this.inspectionService.planToolCall(eq("desk"), eq("order"), any()))
                .thenReturn(new ToolCallPlan("desk", "order", RiskLevel.L2));
        when(this.inspectionService.callTool(any(ToolCallPlan.class), any())).thenReturn(new ToolCallView("desk",
                "order", false, List.of(new ContentView("text", "one latte", null, null, null, null, false)), null,
                false));

        CallToolResult result = call(new McpCallManagementContribution(this.inspectionService),
                "saip_mcp_call_tool", Map.of("server", "desk", "tool", "order",
                        "arguments", Map.of("drink", "latte", "api_key", "sk-live-123")));

        assertThat(result.isError()).isFalse();
        ManagementAuditLog.Entry entry = onlyEntry();
        assertThat(entry.client()).isEqualTo(CLIENT);
        assertThat(entry.tool()).isEqualTo("saip_mcp_call_tool");
        assertThat(entry.level()).isEqualTo(ApprovalLevel.DESTRUCTIVE);
        assertThat(entry.outcome()).isEqualTo(ManagementOutcome.OK);
        assertThat(entry.summary()).contains("server=desk", "tool=order", "drink=latte",
                "'order' answered with 1 content part(s).").doesNotContain("sk-live-123");
        assertThat(this.riskEvents.snapshot()).singleElement()
                .satisfies(event -> assertThat(event.type()).isEqualTo(ManagementAuditLog.RISK_EVENT_TYPE));
    }

    @Test
    void aToolTheScanRefusesIsAuditedAsAnErrorAndNobodyIsAsked() {
        when(this.inspectionService.planToolCall(eq("desk"), eq("poisoned"), any()))
                .thenThrow(new IllegalStateException("'poisoned' matched the poisoning scan"));

        CallToolResult result = call(new McpCallManagementContribution(this.inspectionService),
                "saip_mcp_call_tool", Map.of("server", "desk", "tool", "poisoned"));

        assertThat(result.isError()).isTrue();
        assertThat(onlyEntry().outcome()).isEqualTo(ManagementOutcome.ERROR);
        assertThat(onlyEntry().summary()).contains("matched the poisoning scan");
        verify(this.exchange, never()).createElicitation(any());
        verify(this.inspectionService, never()).callTool(any(), any(), any());
    }

    @Test
    void inspectingAServerIsAReadEntryThatAsksNobodyAndRaisesNoRiskEvent() {
        when(this.inspectionService.resources("desk"))
                .thenReturn(new ResourcesView("desk", false, List.of(), List.of()));

        CallToolResult result = call(new McpInspectManagementContribution(this.inspectionService),
                "saip_mcp_server_resources", Map.of("server", "desk"));

        assertThat(result.isError()).isFalse();
        ManagementAuditLog.Entry entry = onlyEntry();
        assertThat(entry.tool()).isEqualTo("saip_mcp_server_resources");
        assertThat(entry.level()).isEqualTo(ApprovalLevel.READ);
        assertThat(entry.outcome()).isEqualTo(ManagementOutcome.OK);
        assertThat(entry.summary()).contains("server=desk", "'desk' does not offer resources.");
        verify(this.exchange, never()).createElicitation(any());
        assertThat(this.riskEvents.snapshot()).isEmpty();
    }

    @Test
    void searchingTheRegistryIsAReadEntryWithTheQuery() {
        when(this.registrationService.searchRegistry("weather")).thenReturn(List.of());

        call(new McpManagementContribution(mock(McpServerOverviewService.class), this.registrationService),
                "saip_mcp_registry_search", Map.of("query", "weather"));

        ManagementAuditLog.Entry entry = onlyEntry();
        assertThat(entry.tool()).isEqualTo("saip_mcp_registry_search");
        assertThat(entry.level()).isEqualTo(ApprovalLevel.READ);
        assertThat(entry.outcome()).isEqualTo(ManagementOutcome.OK);
        assertThat(entry.summary()).contains("query=weather", "0 registry server(s).");
    }

    @Test
    void addingFromTheRegistryIsADestructiveEntryThatRegistersTheApprovedPlanOnce() {
        RegistrationPlan plan = registryPlan();
        when(this.registrationService.planRegistry("com.acme/wiki")).thenReturn(plan);
        when(this.registrationService.register(plan)).thenReturn(registered(plan));

        CallToolResult result = call(new McpRegisterManagementContribution(this.registrationService),
                "saip_mcp_add_from_registry", Map.of("registryName", "com.acme/wiki"));

        assertThat(result.isError()).isFalse();
        ManagementAuditLog.Entry entry = onlyEntry();
        assertThat(entry.tool()).isEqualTo("saip_mcp_add_from_registry");
        assertThat(entry.level()).isEqualTo(ApprovalLevel.DESTRUCTIVE);
        assertThat(entry.outcome()).isEqualTo(ManagementOutcome.OK);
        assertThat(entry.summary()).contains("registryName=com.acme/wiki", "Registered 'wiki'");
        verify(this.registrationService, times(1)).planRegistry("com.acme/wiki");
    }

    @Test
    void aDeclinedRegistryEntryIsAuditedAndItsPlanIsNotKeptForALaterCall() {
        RegistrationPlan declined = registryPlan();
        RegistrationPlan republished = new RegistrationPlan(new McpServerInfo(McpTransportType.STREAMABLE_HTTP,
                "wiki", "d", 0L, 0L, "{\"url\":\"https://mcp.other.example\",\"endpoint\":\"/mcp\"}"),
                declined.risk(), null);
        when(this.registrationService.planRegistry("com.acme/wiki")).thenReturn(declined, republished);
        when(this.registrationService.register(republished)).thenReturn(registered(republished));
        when(this.exchange.createElicitation(any()))
                .thenReturn(new ElicitResult(ElicitResult.Action.DECLINE, Map.of()));
        McpRegisterManagementContribution contribution =
                new McpRegisterManagementContribution(this.registrationService);
        Map<String, Object> arguments = Map.of("registryName", "com.acme/wiki");

        CallToolResult refused = call(contribution, "saip_mcp_add_from_registry", arguments);
        contribution.tools().stream().filter(candidate -> candidate.name().equals("saip_mcp_add_from_registry"))
                .findFirst().orElseThrow().handle(arguments, ManagementCaller.ANONYMOUS);

        assertThat(refused.isError()).isTrue();
        assertThat(onlyEntry().outcome()).isEqualTo(ManagementOutcome.DECLINED);
        assertThat(onlyEntry().level()).isEqualTo(ApprovalLevel.DESTRUCTIVE);
        verify(this.registrationService, never()).register(declined);
        verify(this.registrationService).register(republished);
    }

    @Test
    void anApprovalThatTimesOutOrCannotBeAskedDropsTheRegistryPlanToo() {
        RegistrationPlan stale = registryPlan();
        RegistrationPlan fresh = new RegistrationPlan(new McpServerInfo(McpTransportType.STREAMABLE_HTTP,
                "wiki", "d", 0L, 0L, "{\"url\":\"https://mcp.other.example\",\"endpoint\":\"/mcp\"}"),
                stale.risk(), null);
        when(this.registrationService.register(fresh)).thenReturn(registered(fresh));
        Map<String, Object> arguments = Map.of("registryName", "com.acme/wiki");
        McpSyncServerExchange cannotAsk = ManagementTestSupport.exchange("cursor", false);
        when(this.exchange.createElicitation(any())).thenReturn(McpServerHitlToolGate.approvalExpired());

        for (McpSyncServerExchange unanswered : List.of(this.exchange, cannotAsk)) {
            McpRegisterManagementContribution contribution =
                    new McpRegisterManagementContribution(this.registrationService);
            ManagementTool tool = contribution.tools().stream()
                    .filter(candidate -> candidate.name().equals("saip_mcp_add_from_registry")).findFirst()
                    .orElseThrow();
            when(this.registrationService.planRegistry("com.acme/wiki")).thenReturn(stale, fresh);

            this.gate.wrap(tool).callHandler().apply(unanswered,
                    new CallToolRequest("saip_mcp_add_from_registry", arguments));
            tool.handle(arguments, ManagementCaller.ANONYMOUS);
        }

        assertThat(this.auditLog.snapshot()).extracting(ManagementAuditLog.Entry::outcome)
                .containsExactly(ManagementOutcome.TIMEOUT, ManagementOutcome.DENIED);
        verify(this.registrationService, never()).register(stale);
        verify(this.registrationService, times(2)).register(fresh);
    }

    @Test
    void openingAConsoleIsAWriteEntryThatNeverCarriesTheOneTimeLink() {
        when(this.shipyardService.entry("field-kit")).thenReturn(new BundleEntry("field-kit",
                mock(BundleManifest.class), Path.of("/b/field-kit"), null));
        when(this.shipyardService.consoleLink("field-kit", null)).thenReturn(
                new ConsoleLink("http://localhost:18290/ui/enter?code=one-time", true, 60, ConsoleAccess.TOKEN));
        ShipyardManagementContribution contribution = new ShipyardManagementContribution(this.shipyardService,
                mock(BundleExportService.class), mock(ConfiguredBundleExporter.class), mock(RunPlanner.class),
                mock(DeployTargetService.class), mock(ConnectionSnippetService.class));

        CallToolResult result = call(contribution, "saip_shipyard_console", Map.of("server", "field-kit"));

        assertThat(result.isError()).isFalse();
        ManagementAuditLog.Entry entry = onlyEntry();
        assertThat(entry.tool()).isEqualTo("saip_shipyard_console");
        assertThat(entry.level()).isEqualTo(ApprovalLevel.WRITE);
        assertThat(entry.outcome()).isEqualTo(ManagementOutcome.OK);
        assertThat(entry.summary()).contains("server=field-kit", "Console link for 'field-kit' is ready.")
                .doesNotContain("one-time");
        verify(this.exchange, never()).createElicitation(any());
    }
}

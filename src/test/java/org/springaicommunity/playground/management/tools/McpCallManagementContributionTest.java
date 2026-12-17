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
package org.springaicommunity.playground.management.tools;

import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.SpringAiPlaygroundOptions.Management;
import org.springaicommunity.playground.management.ManagementApproval;
import org.springaicommunity.playground.management.ManagementCaller;
import org.springaicommunity.playground.management.ManagementResult;
import org.springaicommunity.playground.management.ManagementTool;
import org.springaicommunity.playground.service.audit.ApprovalLevel;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.ContentView;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.ToolCallPlan;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.ToolCallView;
import org.springaicommunity.playground.service.tool.ToolManifest.Sandbox.RiskLevel;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class McpCallManagementContributionTest {

    private final McpServerInspectionService inspectionService = mock(McpServerInspectionService.class);
    private final ManagementTool callTool = new McpCallManagementContribution(this.inspectionService).tools()
            .getFirst();

    @Test
    void theCallIsOptInAndAlwaysAsksAPerson() {
        assertThat(this.callTool.name()).isEqualTo("saip_mcp_call_tool");
        assertThat(this.callTool.level()).isEqualTo(ApprovalLevel.DESTRUCTIVE);
        assertThat(new Management(null, null, null, null, null).categoryEnabled("mcp-call")).isFalse();
        assertThat(new Management(null, Set.of("mcp-call"), null, null, null).categoryEnabled("mcp-call"))
                .isTrue();
    }

    @Test
    void theQuestionNamesTheToolItsRiskAndMaskedArgumentsAndMarksHighRisk() {
        when(this.inspectionService.planToolCall(eq("desk"), eq("order"), any()))
                .thenReturn(new ToolCallPlan("desk", "order", RiskLevel.L2));
        when(this.inspectionService.planToolCall(eq("desk"), eq("pay"), any()))
                .thenReturn(new ToolCallPlan("desk", "pay", RiskLevel.L4));

        ManagementApproval order = this.callTool.approvalFor(Map.of("server", "desk", "tool", "order",
                "arguments", Map.of("drink", "latte", "api_key", "sk-live-123")));
        ManagementApproval pay = this.callTool.approvalFor(Map.of("server", "desk", "tool", "pay"));

        assertThat(order.level()).isEqualTo(ApprovalLevel.DESTRUCTIVE);
        assertThat(order.summary()).contains("'order'", "'desk'", "risk L2", "drink=latte")
                .doesNotContain("sk-live-123");
        assertThat(order.highRisk()).isFalse();
        assertThat(pay.summary()).contains("no arguments");
        assertThat(pay.highRisk()).isTrue();
    }

    @Test
    void aRefusedToolIsRefusedBeforeAnyoneIsAsked() {
        when(this.inspectionService.planToolCall(eq("desk"), eq("poisoned"), any()))
                .thenThrow(new IllegalStateException("matched the poisoning scan"));

        assertThatThrownBy(() -> this.callTool.approvalFor(Map.of("server", "desk", "tool", "poisoned")))
                .hasMessageContaining("poisoning");
        verify(this.inspectionService, never()).callTool(anyString(), anyString(), any());
    }

    @Test
    void aToolErrorComesBackAsAFailureWithTheContent() {
        when(this.inspectionService.callTool("desk", "order", Map.of("drink", "latte"))).thenReturn(new ToolCallView(
                "desk", "order", true, List.of(new ContentView("text", "sold out", null, null, null, null, false)),
                null, false));

        ManagementResult result = this.callTool.handle(Map.of("server", "desk", "tool", "order",
                "arguments", Map.of("drink", "latte")), ManagementCaller.ANONYMOUS);

        assertThat(result.ok()).isFalse();
        assertThat(result.message()).contains("reported an error");
        assertThat(((ToolCallView) result.data()).content().getFirst().text()).isEqualTo("sold out");
    }

    @Test
    void anAnsweredCallComesBackOkWithTheNumberOfContentParts() {
        ToolCallView view = new ToolCallView("desk", "order", false,
                List.of(new ContentView("text", "one latte", null, null, null, null, false),
                        new ContentView("text", "ready in 3 min", null, null, null, null, false)), null, false);
        when(this.inspectionService.callTool("desk", "order", null)).thenReturn(view);

        ManagementResult result = this.callTool.handle(Map.of("server", "desk", "tool", "order"),
                ManagementCaller.ANONYMOUS);

        assertThat(result.ok()).isTrue();
        assertThat(result.message()).isEqualTo("'order' answered with 2 content part(s).");
        assertThat(result.data()).isSameAs(view);
    }

    @Test
    void aLongArgumentListIsCutInTheQuestionAndAShortOneIsShownWhole() {
        when(this.inspectionService.planToolCall(eq("desk"), eq("order"), any()))
                .thenReturn(new ToolCallPlan("desk", "order", RiskLevel.L2));
        String atTheLimit = "{note=" + "n".repeat(193) + "}";

        ManagementApproval cut = this.callTool.approvalFor(Map.of("server", "desk", "tool", "order",
                "arguments", Map.of("note", "n".repeat(194))));
        ManagementApproval whole = this.callTool.approvalFor(Map.of("server", "desk", "tool", "order",
                "arguments", Map.of("note", "n".repeat(193))));

        assertThat(atTheLimit).hasSize(200);
        assertThat(cut.summary()).endsWith("with {note=" + "n".repeat(194) + "...");
        assertThat(whole.summary()).endsWith("with " + atTheLimit);
    }
}

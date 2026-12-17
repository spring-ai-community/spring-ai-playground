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
import org.springaicommunity.playground.management.ManagementCaller;
import org.springaicommunity.playground.management.ManagementResult;
import org.springaicommunity.playground.management.ManagementTool;
import org.springaicommunity.playground.service.audit.ApprovalLevel;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.ContentView;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.PromptArgumentView;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.PromptMessageView;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.PromptResultView;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.PromptView;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.PromptsView;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.ResourceReadView;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.ResourceTemplateView;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.ResourceView;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.ResourcesView;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class McpInspectManagementContributionTest {

    private final McpServerInspectionService inspectionService = mock(McpServerInspectionService.class);
    private final McpInspectManagementContribution contribution =
            new McpInspectManagementContribution(this.inspectionService);

    private ManagementTool tool(String name) {
        return this.contribution.tools().stream().filter(candidate -> candidate.name().equals(name)).findFirst()
                .orElseThrow();
    }

    @Test
    void theInspectToolsAreReadOnlyAndBelongToTheMcpCategory() {
        assertThat(this.contribution.category()).isEqualTo(McpManagementContribution.CATEGORY);
        assertThat(this.contribution.tools()).extracting(ManagementTool::name).containsExactly(
                "saip_mcp_server_resources", "saip_mcp_read_resource", "saip_mcp_server_prompts",
                "saip_mcp_get_prompt");
        assertThat(this.contribution.tools()).allSatisfy(inspectTool -> {
            assertThat(inspectTool.level()).isEqualTo(ApprovalLevel.READ);
            assertThat(inspectTool.idempotent()).isTrue();
            assertThat(inspectTool.openWorld()).isTrue();
            assertThat(inspectTool.category()).isEqualTo(McpManagementContribution.CATEGORY);
        });
    }

    @Test
    void serverResourcesCountsResourcesAndTemplates() {
        ResourcesView view = new ResourcesView("desk", true,
                List.of(new ResourceView("menu://today", "menu", null, null, "text/plain", 120L),
                        new ResourceView("menu://week", "week", null, null, "text/plain", null)),
                List.of(new ResourceTemplateView("order://{id}", "order", null, null, null)));
        when(this.inspectionService.resources("desk")).thenReturn(view);

        ManagementResult result = tool("saip_mcp_server_resources").handle(Map.of("server", "desk"),
                ManagementCaller.ANONYMOUS);

        assertThat(result.ok()).isTrue();
        assertThat(result.message()).isEqualTo("2 resource(s) and 1 template(s) on 'desk'.");
        assertThat(result.data()).isSameAs(view);
    }

    @Test
    void aServerWithoutResourcesSaysSoInsteadOfCountingZero() {
        when(this.inspectionService.resources("desk"))
                .thenReturn(new ResourcesView("desk", false, List.of(), List.of()));

        ManagementResult result = tool("saip_mcp_server_resources").handle(Map.of("server", "desk"),
                ManagementCaller.ANONYMOUS);

        assertThat(result.ok()).isTrue();
        assertThat(result.message()).isEqualTo("'desk' does not offer resources.");
        assertThat(((ResourcesView) result.data()).offered()).isFalse();
    }

    @Test
    void readResourcePassesTheUriAndCountsTheContentParts() {
        ResourceReadView view = new ResourceReadView("desk", "menu://today",
                List.of(new ContentView("text", "latte", "text/plain", "menu://today", null, null, false),
                        new ContentView("blob", null, "image/png", "menu://today", null, 2048L, false)));
        when(this.inspectionService.readResource("desk", "menu://today")).thenReturn(view);

        ManagementResult result = tool("saip_mcp_read_resource").handle(
                Map.of("server", "desk", "uri", "menu://today"), ManagementCaller.ANONYMOUS);

        assertThat(result.ok()).isTrue();
        assertThat(result.message()).isEqualTo("2 content part(s) from menu://today.");
        assertThat(result.data()).isSameAs(view);
    }

    @Test
    void serverPromptsCountsThePrompts() {
        PromptsView view = new PromptsView("desk", true, List.of(new PromptView("greet", null, "Greets a guest",
                List.of(new PromptArgumentView("guest", null, true)))));
        when(this.inspectionService.prompts("desk")).thenReturn(view);

        ManagementResult result = tool("saip_mcp_server_prompts").handle(Map.of("server", "desk"),
                ManagementCaller.ANONYMOUS);

        assertThat(result.message()).isEqualTo("1 prompt(s) on 'desk'.");
        assertThat(result.data()).isSameAs(view);
    }

    @Test
    void aServerWithoutPromptsSaysSoInsteadOfCountingZero() {
        when(this.inspectionService.prompts("desk")).thenReturn(new PromptsView("desk", false, List.of()));

        ManagementResult result = tool("saip_mcp_server_prompts").handle(Map.of("server", "desk"),
                ManagementCaller.ANONYMOUS);

        assertThat(result.ok()).isTrue();
        assertThat(result.message()).isEqualTo("'desk' does not offer prompts.");
    }

    @Test
    void getPromptPassesTheArgumentsAndCountsTheMessages() {
        PromptResultView view = new PromptResultView("desk", "greet", null, List.of(new PromptMessageView("user",
                new ContentView("text", "Hello Mina", null, null, null, null, false))));
        when(this.inspectionService.getPrompt("desk", "greet", Map.of("guest", "Mina"))).thenReturn(view);

        ManagementResult result = tool("saip_mcp_get_prompt").handle(
                Map.of("server", "desk", "prompt", "greet", "arguments", Map.of("guest", "Mina")),
                ManagementCaller.ANONYMOUS);

        assertThat(result.message()).isEqualTo("1 message(s) from prompt 'greet'.");
        assertThat(result.data()).isSameAs(view);
    }

    @Test
    void aPromptWithoutArgumentsIsFilledInWithNone() {
        when(this.inspectionService.getPrompt("desk", "greet", null))
                .thenReturn(new PromptResultView("desk", "greet", null, List.of()));

        tool("saip_mcp_get_prompt").handle(Map.of("server", "desk", "prompt", "greet"),
                ManagementCaller.ANONYMOUS);

        verify(this.inspectionService).getPrompt("desk", "greet", null);
    }

    @Test
    void anUnknownArgumentIsRefusedAndAServerFailureReachesTheCaller() {
        when(this.inspectionService.resources("gone"))
                .thenThrow(new IllegalStateException("MCP server 'gone' is not connected"));

        assertThatThrownBy(() -> tool("saip_mcp_read_resource").handle(
                Map.of("server", "desk", "url", "menu://today"), ManagementCaller.ANONYMOUS))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("saip_mcp_read_resource");
        assertThatThrownBy(() -> tool("saip_mcp_server_resources").handle(Map.of("server", "gone"),
                ManagementCaller.ANONYMOUS)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not connected");
    }
}

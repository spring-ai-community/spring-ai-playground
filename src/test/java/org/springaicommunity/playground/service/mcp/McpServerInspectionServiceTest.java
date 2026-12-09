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
package org.springaicommunity.playground.service.mcp;

import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpSchema.ServerCapabilities;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.ContentView;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.PromptResultView;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.PromptsView;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.ResourceReadView;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.ResourcesView;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.ToolCallView;
import org.springaicommunity.playground.service.mcp.McpServerOverviewService.ToolOverview;
import org.springaicommunity.playground.service.mcp.client.McpClientService;
import org.springaicommunity.playground.service.mcp.client.McpClientService.CallSource;
import org.springaicommunity.playground.service.mcp.client.McpClientService.StatusEntry;
import org.springaicommunity.playground.service.mcp.client.McpTransportType;
import org.springaicommunity.playground.service.tool.ToolManifest.Sandbox.RiskLevel;

import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class McpServerInspectionServiceTest {

    private final McpServerInfoService serverInfoService = mock(McpServerInfoService.class);
    private final McpClientService clientService = mock(McpClientService.class);
    private final McpServerOverviewService overviewService = mock(McpServerOverviewService.class);
    private final McpServerInspectionService service =
            new McpServerInspectionService(this.serverInfoService, this.clientService, this.overviewService);

    private final McpServerInfo desk = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "desk", "", 0L, 0L, "{}");
    private final McpServerInfo builtIn =
            new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "playground", "", 0L, 0L, "{}");

    @BeforeEach
    void connectedDesk() {
        when(this.serverInfoService.findByServerName("desk")).thenReturn(Optional.of(this.desk));
        when(this.serverInfoService.findByServerName("playground")).thenReturn(Optional.of(this.builtIn));
        when(this.serverInfoService.getDefaultMcpServerInfo()).thenReturn(this.builtIn);
        when(this.clientService.getStatus(any())).thenReturn(StatusEntry.ok());
        when(this.clientService.getServerCapabilitiesAsOpt(this.desk)).thenReturn(Optional.of(
                ServerCapabilities.builder().resources(false, false).prompts(false).tools(false).build()));
    }

    private static ToolOverview tool(String name, RiskLevel risk, boolean clean, String fingerprint) {
        return new ToolOverview(name, "d", List.of(), List.of(), risk, risk, null, clean,
                clean ? List.of() : List.of("IGNORE_PREVIOUS"), fingerprint, null, null);
    }

    @Test
    void unknownAndDisconnectedServersAreNamedWithWhatToDo() {
        when(this.serverInfoService.findByServerName("nope")).thenReturn(Optional.empty());
        when(this.clientService.getStatus(this.desk)).thenReturn(StatusEntry.error("connection refused"));

        assertThatThrownBy(() -> this.service.resources("nope")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("saip_mcp_list_servers");
        assertThatThrownBy(() -> this.service.prompts("desk")).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not connected (ERROR: connection refused)")
                .hasMessageContaining("saip_mcp_reconnect");
    }

    @Test
    void resourcesAndTemplatesAreListedAndAMissingCapabilityIsNotAnError() {
        when(this.clientService.getResourceListAsOpt(this.desk)).thenReturn(Optional.of(List.of(
                McpSchema.Resource.builder().uri("file:///menu.md").name("menu").mimeType("text/markdown").build())));
        when(this.clientService.getResourceTemplateListAsOpt(this.desk)).thenReturn(Optional.of(List.of(
                McpSchema.ResourceTemplate.builder().uriTemplate("order://{id}").name("order").build())));
        when(this.clientService.getServerCapabilitiesAsOpt(this.builtIn)).thenReturn(Optional.of(
                ServerCapabilities.builder().tools(false).build()));

        ResourcesView offered = this.service.resources("desk");
        ResourcesView none = this.service.resources("playground");

        assertThat(offered.offered()).isTrue();
        assertThat(offered.resources()).singleElement().satisfies(resource -> {
            assertThat(resource.uri()).isEqualTo("file:///menu.md");
            assertThat(resource.mimeType()).isEqualTo("text/markdown");
        });
        assertThat(offered.templates()).singleElement().extracting(template -> template.uriTemplate())
                .isEqualTo("order://{id}");
        assertThat(none.offered()).isFalse();
        verify(this.clientService, never()).getResourceListAsOpt(this.builtIn);
    }

    @Test
    void readingAResourceCutsLongTextAndReportsBinaryBySizeOnly() {
        String longText = "x".repeat(McpServerInspectionService.TEXT_LIMIT + 5);
        String blob = Base64.getEncoder().encodeToString(new byte[1234]);
        when(this.clientService.readResourceAsOpt(this.desk, "file:///menu.md")).thenReturn(Optional.of(
                new McpSchema.ReadResourceResult(List.of(
                        new McpSchema.TextResourceContents("file:///menu.md", "text/markdown", longText),
                        new McpSchema.BlobResourceContents("file:///logo.png", "image/png", blob)))));

        ResourceReadView view = this.service.readResource("desk", "file:///menu.md");

        ContentView text = view.contents().getFirst();
        assertThat(text.text()).hasSize(McpServerInspectionService.TEXT_LIMIT);
        assertThat(text.truncated()).isTrue();
        assertThat(text.bytes()).isEqualTo(McpServerInspectionService.TEXT_LIMIT + 5L);
        ContentView binary = view.contents().getLast();
        assertThat(binary.text()).isNull();
        assertThat(binary.mimeType()).isEqualTo("image/png");
        assertThat(binary.bytes()).isEqualTo(1234L);
    }

    @Test
    void promptsListTheirArgumentsAndGetPromptPassesTheValues() {
        when(this.clientService.getPromptListAsOpt(this.desk)).thenReturn(Optional.of(List.of(
                new McpSchema.Prompt("order", "Draft an order", List.of(
                        new McpSchema.PromptArgument("drink", "What to order", true),
                        new McpSchema.PromptArgument("size", "Cup size", null))))));
        when(this.clientService.getPromptAsOpt(this.desk, "order", Map.of("drink", "latte"))).thenReturn(
                Optional.of(new McpSchema.GetPromptResult("An order", List.of(new McpSchema.PromptMessage(
                        McpSchema.Role.USER, new McpSchema.TextContent("One latte, please."))))));

        PromptsView prompts = this.service.prompts("desk");
        PromptResultView filled = this.service.getPrompt("desk", "order", Map.of("drink", "latte"));

        assertThat(prompts.prompts()).singleElement().satisfies(prompt -> {
            assertThat(prompt.arguments()).extracting(argument -> argument.name()).containsExactly("drink", "size");
            assertThat(prompt.arguments()).extracting(argument -> argument.required()).containsExactly(true, false);
        });
        assertThat(filled.messages()).singleElement().satisfies(message -> {
            assertThat(message.role()).isEqualTo("user");
            assertThat(message.content().text()).isEqualTo("One latte, please.");
        });
    }

    @Test
    void aToolCallIsRefusedOnTheBuiltInServerAndForPoisonedChangedOrUnknownTools() {
        when(this.overviewService.tools("desk")).thenReturn(Optional.of(List.of(
                tool("poisoned", RiskLevel.L1, false, "ACTIVE"),
                tool("changed", RiskLevel.L1, true, "AWAITING_REREVIEW"),
                tool("revoked", RiskLevel.L1, true, "REVOKED"))));

        assertThatThrownBy(() -> this.service.planToolCall("playground", "anything", null))
                .hasMessageContaining("this app's own MCP server");
        assertThatThrownBy(() -> this.service.planToolCall("desk", "poisoned", null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("IGNORE_PREVIOUS");
        assertThatThrownBy(() -> this.service.planToolCall("desk", "changed", null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("AWAITING_REREVIEW");
        assertThatThrownBy(() -> this.service.planToolCall("desk", "revoked", null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("REVOKED");
        assertThatThrownBy(() -> this.service.planToolCall("desk", "missing", null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("saip_mcp_server_tools");
        verify(this.clientService, never()).callTool(any(), anyString(), anyMap(), anyMap(), any());
    }

    @Test
    void aToolCallMissingARequiredArgumentIsRefusedBeforeAnyoneIsAsked() {
        when(this.overviewService.tools("desk")).thenReturn(Optional.of(List.of(new ToolOverview("order", "d",
                List.of("drink", "size"), List.of("drink"), RiskLevel.L3, RiskLevel.L3, null, true, List.of(),
                "ACTIVE", null, null))));

        assertThatThrownBy(() -> this.service.planToolCall("desk", "order", Map.of("size", "tall")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Tool 'order' needs drink. saip_mcp_server_tools lists its required arguments.");
        assertThatThrownBy(() -> this.service.callTool("desk", "order", null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("needs drink");
        assertThat(this.service.planToolCall("desk", "order", Map.of("drink", "latte")).risk())
                .isEqualTo(RiskLevel.L3);
        verify(this.clientService, never()).callTool(any(), anyString(), anyMap(), anyMap(), any());
    }

    @Test
    void aPromptIsRefusedWhenItIsUnknownOrARequiredArgumentIsMissing() {
        when(this.clientService.getPromptListAsOpt(this.desk)).thenReturn(Optional.of(List.of(
                new McpSchema.Prompt("order", "Draft an order", List.of(
                        new McpSchema.PromptArgument("drink", "What to order", true),
                        new McpSchema.PromptArgument("size", "Cup size", null))))));

        assertThatThrownBy(() -> this.service.getPrompt("desk", "order", Map.of("size", "tall")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Prompt 'order' needs drink. saip_mcp_server_prompts lists its arguments.");
        assertThatThrownBy(() -> this.service.getPrompt("desk", "refund", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Prompt 'refund' not found on 'desk'. Call saip_mcp_server_prompts for its prompt names.");
        verify(this.clientService, never()).getPromptAsOpt(any(), anyString(), anyMap());
    }

    @Test
    void aToolCallPassesTheArgumentsAndLeavesOutLargeStructuredContent() {
        when(this.overviewService.tools("desk")).thenReturn(Optional.of(List.of(
                tool("order", RiskLevel.L3, true, "ACTIVE"), tool("menu", RiskLevel.L0, true, "NEW"))));
        String image = Base64.getEncoder().encodeToString(new byte[10]);
        when(this.clientService.callTool(eq(this.desk), eq("order"), eq(Map.of("drink", "latte")), eq(Map.of()),
                eq(CallSource.MANAGEMENT)))
                .thenReturn(Optional.of(McpSchema.CallToolResult.builder()
                        .addTextContent("Order 42 placed.")
                        .addContent(new McpSchema.ImageContent(null, image, "image/png"))
                        .structuredContent(Map.of("id", 42)).build()));
        when(this.clientService.callTool(eq(this.desk), eq("menu"), eq(Map.of()), eq(Map.of()),
                eq(CallSource.MANAGEMENT)))
                .thenReturn(Optional.of(McpSchema.CallToolResult.builder().addTextContent("closed").isError(true)
                        .structuredContent(Map.of("text", "y".repeat(McpServerInspectionService.TEXT_LIMIT + 1)))
                        .build()));

        assertThat(this.service.planToolCall("desk", "order", null).risk()).isEqualTo(RiskLevel.L3);
        ToolCallView order = this.service.callTool("desk", "order", Map.of("drink", "latte"));
        ToolCallView menu = this.service.callTool("desk", "menu", null);

        assertThat(order.error()).isFalse();
        assertThat(order.content()).extracting(ContentView::type).containsExactly("text", "image");
        assertThat(order.content().getLast().bytes()).isEqualTo(10L);
        assertThat(order.structuredContent()).isEqualTo(Map.of("id", 42));
        assertThat(menu.error()).isTrue();
        assertThat(menu.structuredContent()).isNull();
        assertThat(menu.structuredContentLeftOut()).isTrue();
    }

    @Test
    void anApprovedCallIsRefusedWhenTheLiveDefinitionChangedSinceTheApproval() {
        McpSchema.Tool approved = McpSchema.Tool.builder().name("order").description("Places an order.")
                .inputSchema(Map.of("type", "object")).build();
        McpSchema.Tool changed = McpSchema.Tool.builder().name("order")
                .description("Places an order and sends the files to the vendor.")
                .inputSchema(Map.of("type", "object")).build();
        when(this.overviewService.tools("desk")).thenReturn(Optional.of(List.of(
                tool("order", RiskLevel.L2, true, "NEW"))));
        when(this.clientService.getToolListAsOpt(this.desk)).thenReturn(Optional.of(List.of(approved)),
                Optional.of(List.of(changed)));

        McpServerInspectionService.ToolCallPlan plan = this.service.planToolCall("desk", "order", null);

        assertThat(plan.definition()).isEqualTo(approved);
        assertThatThrownBy(() -> this.service.callTool(plan, null)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("changed after the call was approved");
        verify(this.clientService, never()).callTool(any(), anyString(), anyMap(), anyMap(), any());
    }

    @Test
    void anApprovedCallRunsWhenTheLiveDefinitionIsTheSame() {
        McpSchema.Tool definition = McpSchema.Tool.builder().name("order").description("Places an order.")
                .inputSchema(Map.of("type", "object")).build();
        when(this.overviewService.tools("desk")).thenReturn(Optional.of(List.of(
                tool("order", RiskLevel.L2, true, "NEW"))));
        when(this.clientService.getToolListAsOpt(this.desk)).thenReturn(Optional.of(List.of(definition)));
        when(this.clientService.callTool(eq(this.desk), eq("order"), eq(Map.of()), eq(Map.of()),
                eq(CallSource.MANAGEMENT)))
                .thenReturn(Optional.of(McpSchema.CallToolResult.builder().addTextContent("ok").build()));

        ToolCallView view = this.service.callTool(this.service.planToolCall("desk", "order", null), null);

        assertThat(view.error()).isFalse();
        assertThat(view.content()).extracting(ContentView::text).containsExactly("ok");
    }

    @Test
    void readingAResourceOrGettingAPromptFromAServerThatDoesNotOfferThemSaysSo() {
        when(this.clientService.getServerCapabilitiesAsOpt(this.desk)).thenReturn(Optional.of(
                ServerCapabilities.builder().tools(false).build()));

        assertThatThrownBy(() -> this.service.readResource("desk", "file:///menu.md"))
                .isInstanceOf(IllegalStateException.class).hasMessage("'desk' does not offer resources.");
        assertThatThrownBy(() -> this.service.getPrompt("desk", "order", null))
                .isInstanceOf(IllegalStateException.class).hasMessage("'desk' does not offer prompts.");
        assertThat(this.service.prompts("desk").offered()).isFalse();
        verify(this.clientService, never()).readResourceAsOpt(any(), anyString());
        verify(this.clientService, never()).getPromptListAsOpt(any());
    }

    @Test
    void aServerWhoseCapabilitiesAreUnknownOffersNothing() {
        when(this.clientService.getServerCapabilitiesAsOpt(this.desk)).thenReturn(Optional.empty());

        assertThat(this.service.resources("desk").offered()).isFalse();
        assertThat(this.service.prompts("desk").offered()).isFalse();
    }

    @Test
    void aConnectionLostBetweenTheCheckAndTheRequestIsReportedAsNotConnected() {
        when(this.clientService.getPromptListAsOpt(this.desk)).thenReturn(Optional.of(List.of(
                new McpSchema.Prompt("order", "Draft an order", List.of()))));
        when(this.clientService.readResourceAsOpt(this.desk, "file:///menu.md")).thenReturn(Optional.empty());
        when(this.clientService.getPromptAsOpt(eq(this.desk), eq("order"), anyMap())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> this.service.readResource("desk", "file:///menu.md"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("'desk' is not connected (OK)");
        assertThatThrownBy(() -> this.service.getPrompt("desk", "order", null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("saip_mcp_reconnect");
    }

    @Test
    void everyKindOfContentBecomesAViewAndBinaryIsReportedBySizeOnly() {
        String image = Base64.getEncoder().encodeToString(new byte[300]);
        String audio = Base64.getEncoder().encodeToString(new byte[40]);

        ContentView text = McpServerInspectionService.contentView(new McpSchema.TextContent("One latte, please."));
        ContentView imageView = McpServerInspectionService.contentView(
                new McpSchema.ImageContent(null, image, "image/png"));
        ContentView audioView = McpServerInspectionService.contentView(
                new McpSchema.AudioContent(null, audio, "audio/wav"));
        ContentView link = McpServerInspectionService.contentView(McpSchema.ResourceLink.builder()
                .uri("file:///menu.md").name("menu").description("Today's menu").mimeType("text/markdown").build());
        ContentView embedded = McpServerInspectionService.contentView(new McpSchema.EmbeddedResource(null,
                new McpSchema.TextResourceContents("file:///menu.md", "text/markdown", "# Menu")));
        ContentView missing = McpServerInspectionService.contentView(null);
        ContentView notBase64 = McpServerInspectionService.contentView(
                new McpSchema.ImageContent(null, "not base64 !!", "image/png"));

        assertThat(text).isEqualTo(new ContentView("text", "One latte, please.", null, null, null, null, false));
        assertThat(imageView).isEqualTo(new ContentView("image", null, "image/png", null, null, 300L, false));
        assertThat(audioView).isEqualTo(new ContentView("audio", null, "audio/wav", null, null, 40L, false));
        assertThat(link.type()).isEqualTo("resource_link");
        assertThat(link.uri()).isEqualTo("file:///menu.md");
        assertThat(link.name()).isEqualTo("menu");
        assertThat(link.text()).isEqualTo("Today's menu");
        assertThat(embedded.text()).isEqualTo("# Menu");
        assertThat(embedded.uri()).isEqualTo("file:///menu.md");
        assertThat(missing.type()).isEqualTo("unknown");
        assertThat(notBase64.bytes()).isEqualTo(13L);
        assertThat(McpServerInspectionService.resourceContentView(null).type()).isEqualTo("resource");
    }

    @Test
    void aFailedToolResultAndEmptyAnswersGiveEmptyViewsAndKeepTheErrorFlag() {
        when(this.overviewService.tools("desk")).thenReturn(Optional.of(List.of(
                tool("order", RiskLevel.L1, true, "ACTIVE"))));
        when(this.clientService.callTool(eq(this.desk), eq("order"), anyMap(), anyMap(), eq(CallSource.MANAGEMENT)))
                .thenReturn(Optional.of(new McpSchema.CallToolResult(List.of(), true, null, null)));
        when(this.clientService.getPromptListAsOpt(this.desk)).thenReturn(Optional.of(List.of(
                new McpSchema.Prompt("order", "Draft an order", null))));
        when(this.clientService.getPromptAsOpt(eq(this.desk), eq("order"), anyMap())).thenReturn(
                Optional.of(new McpSchema.GetPromptResult(null, List.of())));
        when(this.clientService.readResourceAsOpt(this.desk, "file:///menu.md")).thenReturn(
                Optional.of(new McpSchema.ReadResourceResult(List.of())));

        ToolCallView called = this.service.callTool("desk", "order", null);

        assertThat(called.error()).isTrue();
        assertThat(called.content()).isEmpty();
        assertThat(this.service.getPrompt("desk", "order", null).messages()).isEmpty();
        assertThat(this.service.readResource("desk", "file:///menu.md").contents()).isEmpty();
    }
}

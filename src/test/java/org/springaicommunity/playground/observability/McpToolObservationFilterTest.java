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

import io.micrometer.common.KeyValue;
import io.micrometer.observation.Observation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springaicommunity.playground.observability.semconv.PlaygroundConventions;
import org.springaicommunity.playground.observability.semconv.SemanticConventions;
import org.springaicommunity.playground.service.mcp.client.McpClientService;
import org.springaicommunity.playground.service.mcp.client.McpClientService.McpToolSource;
import org.springaicommunity.playground.service.mcp.risk.McpToolRiskComposer;
import org.springaicommunity.playground.service.mcp.risk.WrappedExternalToolCallback;
import org.springaicommunity.playground.service.tool.ToolManifest.Sandbox.RiskLevel;
import org.springaicommunity.playground.service.tool.ToolSpecService;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.DefaultToolDefinition;
import org.springframework.ai.tool.observation.ToolCallingObservationContext;
import org.springframework.beans.factory.ObjectProvider;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class McpToolObservationFilterTest {

    @SuppressWarnings("unchecked")
    private final ObjectProvider<ToolSpecService> toolSpecServiceProvider = mock(ObjectProvider.class);
    private final ToolSpecService toolSpecService = mock(ToolSpecService.class);

    @BeforeEach
    void setUp() {
        when(toolSpecServiceProvider.getIfAvailable()).thenReturn(toolSpecService);
        when(toolSpecService.proxiedToolCallback(anyString())).thenReturn(Optional.empty());
    }

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void addsMcpAttributesWhenToolIsMcpSourced() {
        McpClientService mcpClientService = mock(McpClientService.class);
        when(mcpClientService.lookupToolSource("weather"))
                .thenReturn(Optional.of(new McpToolSource("weather-server", "STDIO", null)));

        McpToolObservationFilter filter = new McpToolObservationFilter(mcpClientService, toolSpecServiceProvider);
        ToolCallingObservationContext ctx = ctx("weather");

        filter.map(ctx);

        Map<String, String> attrs = highCardMap(ctx);
        assertThat(attrs)
                .containsEntry(SemanticConventions.MCP_METHOD_NAME, "tools/call")
                .containsEntry(SemanticConventions.NETWORK_TRANSPORT, "pipe")
                .doesNotContainKey(SemanticConventions.NETWORK_PROTOCOL_NAME)
                .containsEntry(PlaygroundConventions.MCP_SERVER, "weather-server");
    }

    @Test
    void mcpSourcedToolCarriesItsRiskLevel() {
        McpClientService mcpClientService = mock(McpClientService.class);
        when(mcpClientService.lookupToolSource("weather"))
                .thenReturn(Optional.of(new McpToolSource("weather-server", "STDIO", "L4")));

        McpToolObservationFilter filter = new McpToolObservationFilter(mcpClientService, toolSpecServiceProvider);
        ToolCallingObservationContext ctx = ctx("weather");
        filter.map(ctx);

        assertThat(highCardMap(ctx)).containsEntry(PlaygroundConventions.RISK_FINAL, "L4");
    }

    @Test
    void deniedCallKeepsItsServerTag() {
        McpClientService mcpClientService = mock(McpClientService.class);
        when(mcpClientService.lookupToolSource("weather"))
                .thenReturn(Optional.of(new McpToolSource("weather-server", "STDIO", "L4")));
        ToolCallingObservationContext ctx = ctx("weather");
        ctx.addHighCardinalityKeyValue(KeyValue.of(PlaygroundConventions.HITL_OUTCOME, "declined"));

        new McpToolObservationFilter(mcpClientService, toolSpecServiceProvider).map(ctx);

        assertThat(highCardMap(ctx)).containsEntry(PlaygroundConventions.MCP_SERVER, "weather-server")
                .containsEntry(PlaygroundConventions.HITL_OUTCOME, "declined");
    }

    @Test
    void tagsInProcessWhenToolIsNotMcpSourced() {
        McpClientService mcpClientService = mock(McpClientService.class);
        when(mcpClientService.lookupToolSource(anyString())).thenReturn(Optional.empty());

        McpToolObservationFilter filter = new McpToolObservationFilter(mcpClientService, toolSpecServiceProvider);
        ToolCallingObservationContext ctx = ctx("local-tool");

        filter.map(ctx);

        Map<String, String> attrs = highCardMap(ctx);
        assertThat(attrs)
                .doesNotContainKey(SemanticConventions.MCP_METHOD_NAME)
                .doesNotContainKey(SemanticConventions.NETWORK_TRANSPORT)
                .doesNotContainKey(PlaygroundConventions.MCP_SERVER);
    }

    @Test
    void wrappedExternalOriginUsesMdcDimensionsWithoutClientLookup() {
        McpClientService mcpClientService = mock(McpClientService.class);
        MDC.put(PlaygroundConventions.TOOL_ORIGIN, PlaygroundConventions.ORIGIN_WRAPPED_EXTERNAL);
        MDC.put(PlaygroundConventions.UPSTREAM_SERVER, "GitHub");
        MDC.put(PlaygroundConventions.UPSTREAM_TRANSPORT, "streamable_http");
        MDC.put(PlaygroundConventions.COMPOSITION_ID, "comp-1");
        MDC.put(PlaygroundConventions.COMPOSITION_NAME, "dev-toolbox");
        MDC.put(PlaygroundConventions.TOOL_EXPOSED_ALIAS, "github__create_issue");
        MDC.put(PlaygroundConventions.RISK_FINAL, "L3");
        MDC.put(PlaygroundConventions.RISK_SERVER, "L1");
        MDC.put(PlaygroundConventions.RISK_PUBLISH, "L2");

        McpToolObservationFilter filter = new McpToolObservationFilter(mcpClientService, toolSpecServiceProvider);
        ToolCallingObservationContext ctx = ctx("github__create_issue");

        filter.map(ctx);

        Map<String, String> attrs = highCardMap(ctx);
        assertThat(attrs)
                .containsEntry(SemanticConventions.MCP_METHOD_NAME, "tools/call")
                .containsEntry(PlaygroundConventions.TOOL_ORIGIN, PlaygroundConventions.ORIGIN_WRAPPED_EXTERNAL)
                .containsEntry(SemanticConventions.NETWORK_TRANSPORT, "tcp")
                .containsEntry(SemanticConventions.NETWORK_PROTOCOL_NAME, "http")
                .containsEntry(PlaygroundConventions.MCP_SERVER, "GitHub")
                .containsEntry(PlaygroundConventions.COMPOSITION_ID, "comp-1")
                .containsEntry(PlaygroundConventions.COMPOSITION_NAME, "dev-toolbox")
                .containsEntry(PlaygroundConventions.TOOL_EXPOSED_ALIAS, "github__create_issue")
                .containsEntry(PlaygroundConventions.RISK_FINAL, "L3")
                .containsEntry(PlaygroundConventions.RISK_SERVER, "L1")
                .containsEntry(PlaygroundConventions.RISK_PUBLISH, "L2")
                .doesNotContainKey(PlaygroundConventions.RISK_FLOOR_TRIGGER);
        verifyNoInteractions(mcpClientService);
    }

    @Test
    void internalJsOriginTagsRiskDimensionsFromMdc() {
        McpClientService mcpClientService = mock(McpClientService.class);
        when(mcpClientService.lookupToolSource(anyString())).thenReturn(Optional.empty());
        MDC.put(PlaygroundConventions.TOOL_ORIGIN, PlaygroundConventions.ORIGIN_INTERNAL_JS);
        MDC.put(PlaygroundConventions.RISK_FINAL, "L0");

        McpToolObservationFilter filter = new McpToolObservationFilter(mcpClientService, toolSpecServiceProvider);
        ToolCallingObservationContext ctx = ctx("add_numbers");

        filter.map(ctx);

        Map<String, String> attrs = highCardMap(ctx);
        assertThat(attrs)
                .doesNotContainKey(SemanticConventions.MCP_METHOD_NAME)
                .containsEntry(PlaygroundConventions.TOOL_ORIGIN, PlaygroundConventions.ORIGIN_INTERNAL_JS)
                .containsEntry(PlaygroundConventions.RISK_FINAL, "L0");
    }

    @Test
    void inProcessToolWithoutMdcRiskGetsTheRiskLevelOfItsDefinition() {
        McpClientService mcpClientService = mock(McpClientService.class);
        when(mcpClientService.lookupToolSource(anyString())).thenReturn(Optional.empty());
        when(toolSpecService.gatingRiskLevel("writeTextFile")).thenReturn(RiskLevel.L4);
        ToolCallingObservationContext ctx = ctx("writeTextFile");

        new McpToolObservationFilter(mcpClientService, toolSpecServiceProvider).map(ctx);

        assertThat(highCardMap(ctx)).containsEntry(PlaygroundConventions.RISK_FINAL, "L4");
    }

    @Test
    void inProcessToolKeepsTheMdcRiskOverItsDefinition() {
        McpClientService mcpClientService = mock(McpClientService.class);
        when(mcpClientService.lookupToolSource(anyString())).thenReturn(Optional.empty());
        when(toolSpecService.gatingRiskLevel("add_numbers")).thenReturn(RiskLevel.L4);
        MDC.put(PlaygroundConventions.RISK_FINAL, "L0");
        ToolCallingObservationContext ctx = ctx("add_numbers");

        new McpToolObservationFilter(mcpClientService, toolSpecServiceProvider).map(ctx);

        assertThat(highCardMap(ctx)).containsEntry(PlaygroundConventions.RISK_FINAL, "L0");
    }

    @Test
    void inProcessToolWithoutADefinitionGetsNoRiskLevel() {
        McpClientService mcpClientService = mock(McpClientService.class);
        when(mcpClientService.lookupToolSource(anyString())).thenReturn(Optional.empty());
        ToolCallingObservationContext ctx = ctx("askUserChoice");

        new McpToolObservationFilter(mcpClientService, toolSpecServiceProvider).map(ctx);

        assertThat(highCardMap(ctx)).doesNotContainKey(PlaygroundConventions.RISK_FINAL);
    }

    @Test
    void floorTriggerEmitsWhenPresent() {
        McpClientService mcpClientService = mock(McpClientService.class);
        MDC.put(PlaygroundConventions.TOOL_ORIGIN, PlaygroundConventions.ORIGIN_WRAPPED_EXTERNAL);
        MDC.put(PlaygroundConventions.UPSTREAM_SERVER, "Unknown");
        MDC.put(PlaygroundConventions.RISK_FINAL, "L5");
        MDC.put(PlaygroundConventions.RISK_SERVER, "L5");
        MDC.put(PlaygroundConventions.RISK_PUBLISH, "L1");
        MDC.put(PlaygroundConventions.RISK_FLOOR_TRIGGER, "non_loopback_no_auth_write_capability");

        McpToolObservationFilter filter = new McpToolObservationFilter(mcpClientService, toolSpecServiceProvider);
        ToolCallingObservationContext ctx = ctx("write_anything");

        filter.map(ctx);

        Map<String, String> attrs = highCardMap(ctx);
        assertThat(attrs)
                .containsEntry(PlaygroundConventions.RISK_FLOOR_TRIGGER,
                        "non_loopback_no_auth_write_capability");
    }

    @Test
    void ignoresNonToolCallingContexts() {
        McpClientService mcpClientService = mock(McpClientService.class);
        McpToolObservationFilter filter = new McpToolObservationFilter(mcpClientService, toolSpecServiceProvider);

        Observation.Context other = new Observation.Context();
        other.setName("some.other.observation");

        Observation.Context result = filter.map(other);

        assertThat(result).isSameAs(other);
        assertThat(result.getHighCardinalityKeyValues()).isEmpty();
        verifyNoInteractions(mcpClientService);
    }

    @Test
    void proxiedAliasIsTaggedWithItsUpstreamServerWithoutMdc() {
        McpClientService mcpClientService = mock(McpClientService.class);
        ToolCallback upstream = mock(ToolCallback.class);
        when(upstream.getToolDefinition()).thenReturn(ctx("get-sum").getToolDefinition());
        WrappedExternalToolCallback proxied = new WrappedExternalToolCallback(upstream, "comp-1", "Exposed Tools",
                "team_sum", "MCP-Everything", "STDIO",
                new McpToolRiskComposer.Composed(RiskLevel.L1, RiskLevel.L1, RiskLevel.L2, null), Set.of());
        when(toolSpecService.proxiedToolCallback("team_sum")).thenReturn(Optional.of(proxied));

        McpToolObservationFilter filter = new McpToolObservationFilter(mcpClientService, toolSpecServiceProvider);
        ToolCallingObservationContext ctx = ctx("team_sum");

        filter.map(ctx);

        assertThat(highCardMap(ctx))
                .containsEntry(SemanticConventions.MCP_METHOD_NAME, "tools/call")
                .containsEntry(PlaygroundConventions.TOOL_ORIGIN, PlaygroundConventions.ORIGIN_WRAPPED_EXTERNAL)
                .containsEntry(SemanticConventions.NETWORK_TRANSPORT, "pipe")
                .containsEntry(PlaygroundConventions.MCP_SERVER, "MCP-Everything")
                .containsEntry(PlaygroundConventions.UPSTREAM_TOOL, "get-sum")
                .containsEntry(PlaygroundConventions.TOOL_EXPOSED_ALIAS, "team_sum")
                .containsEntry(PlaygroundConventions.COMPOSITION_NAME, "Exposed Tools")
                .containsEntry(PlaygroundConventions.RISK_FINAL, "L1")
                .containsEntry(PlaygroundConventions.RISK_PUBLISH, "L2");
        verifyNoInteractions(mcpClientService);
    }

    @Test
    void toolSourceLookupStillAppliesWhenTheToolSpecServiceIsNotAvailable() {
        McpClientService mcpClientService = mock(McpClientService.class);
        when(mcpClientService.lookupToolSource("weather"))
                .thenReturn(Optional.of(new McpToolSource("weather-server", "STDIO", null)));
        when(toolSpecServiceProvider.getIfAvailable()).thenReturn(null);

        McpToolObservationFilter filter = new McpToolObservationFilter(mcpClientService, toolSpecServiceProvider);
        ToolCallingObservationContext ctx = ctx("weather");

        filter.map(ctx);

        assertThat(highCardMap(ctx)).containsEntry(PlaygroundConventions.MCP_SERVER, "weather-server")
                .doesNotContainKey(PlaygroundConventions.UPSTREAM_TOOL);
    }

    private static ToolCallingObservationContext ctx(String toolName) {
        return ToolCallingObservationContext.builder()
                .toolDefinition(DefaultToolDefinition.builder()
                        .name(toolName)
                        .description("")
                        .inputSchema("{\"type\":\"object\"}")
                        .build())
                .build();
    }

    private static Map<String, String> highCardMap(Observation.Context ctx) {
        Map<String, String> out = new HashMap<>();
        for (KeyValue kv : ctx.getHighCardinalityKeyValues()) {
            out.put(kv.getKey(), kv.getValue());
        }
        return out;
    }
}

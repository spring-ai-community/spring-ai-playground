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
import io.micrometer.observation.ObservationFilter;
import org.slf4j.MDC;
import org.springaicommunity.playground.observability.semconv.PlaygroundConventions;
import org.springaicommunity.playground.observability.semconv.SemanticConventions;
import org.springaicommunity.playground.service.mcp.client.McpClientService;
import org.springaicommunity.playground.service.mcp.client.McpClientService.McpToolSource;
import org.springaicommunity.playground.service.mcp.risk.WrappedExternalToolCallback;
import org.springaicommunity.playground.service.tool.ToolManifest.Sandbox.RiskLevel;
import org.springaicommunity.playground.service.tool.ToolSpecService;
import org.springframework.ai.tool.observation.ToolCallingObservationContext;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;

@Component
public class McpToolObservationFilter implements ObservationFilter {

    static final String TOOLS_CALL_METHOD = "tools/call";

    private final McpClientService mcpClientService;
    private final ObjectProvider<ToolSpecService> toolSpecServiceProvider;

    public McpToolObservationFilter(McpClientService mcpClientService,
            ObjectProvider<ToolSpecService> toolSpecServiceProvider) {
        this.mcpClientService = mcpClientService;
        this.toolSpecServiceProvider = toolSpecServiceProvider;
    }

    @Override
    public Observation.Context map(Observation.Context context) {
        if (!(context instanceof ToolCallingObservationContext toolContext)) {
            return context;
        }
        String toolName = toolContext.getToolDefinition() == null
                ? null : toolContext.getToolDefinition().name();
        if (toolName == null || toolName.isBlank()) {
            return context;
        }

        String origin = MDC.get(PlaygroundConventions.TOOL_ORIGIN);
        if (PlaygroundConventions.ORIGIN_WRAPPED_EXTERNAL.equals(origin)) {
            tagWrappedExternal(context, MDC::get);
            return context;
        }
        Optional<Map<String, String>> proxied = proxiedUpstreamDimensions(toolName);
        if (proxied.isPresent()) {
            tagWrappedExternal(context, proxied.get()::get);
            return context;
        }

        Optional<McpToolSource> source = mcpClientService.lookupToolSource(toolName);
        if (source.isEmpty()) {
            context.addHighCardinalityKeyValue(KeyValue.of(PlaygroundConventions.TOOL_ORIGIN,
                    origin == null || origin.isBlank() ? PlaygroundConventions.ORIGIN_INTERNAL_JS : origin));
            addCompositionAndRiskDimensions(context, MDC::get);
            if (context.getHighCardinalityKeyValue(PlaygroundConventions.RISK_FINAL) == null) {
                addNonBlank(context, PlaygroundConventions.RISK_FINAL, localToolRiskLevel(toolName));
            }
            return context;
        }
        McpToolSource s = source.get();
        context.addHighCardinalityKeyValue(KeyValue.of(SemanticConventions.MCP_METHOD_NAME, TOOLS_CALL_METHOD));
        addTransport(context, s.transport());
        context.addHighCardinalityKeyValue(KeyValue.of(PlaygroundConventions.MCP_SERVER, s.serverName()));
        if (origin != null && !origin.isBlank()) {
            context.addHighCardinalityKeyValue(KeyValue.of(PlaygroundConventions.TOOL_ORIGIN, origin));
        }
        String rf = TraceRecord.firstNonBlank(MDC.get(PlaygroundConventions.RISK_FINAL), s.riskFinal());
        addNonBlank(context, PlaygroundConventions.RISK_FINAL, rf);
        addCompositionAndRiskDimensions(context, MDC::get);
        return context;
    }

    private Optional<Map<String, String>> proxiedUpstreamDimensions(String toolName) {
        ToolSpecService toolSpecService = this.toolSpecServiceProvider.getIfAvailable();
        if (toolSpecService == null) return Optional.empty();
        return toolSpecService.proxiedToolCallback(toolName).map(WrappedExternalToolCallback::upstreamDimensions);
    }

    private String localToolRiskLevel(String toolName) {
        ToolSpecService toolSpecService = this.toolSpecServiceProvider.getIfAvailable();
        if (toolSpecService == null) return null;
        RiskLevel level = toolSpecService.gatingRiskLevel(toolName);
        return level == null ? null : level.name();
    }

    private void tagWrappedExternal(Observation.Context context, UnaryOperator<String> dimension) {
        context.addHighCardinalityKeyValue(KeyValue.of(SemanticConventions.MCP_METHOD_NAME, TOOLS_CALL_METHOD));
        context.addHighCardinalityKeyValue(KeyValue.of(PlaygroundConventions.TOOL_ORIGIN,
                PlaygroundConventions.ORIGIN_WRAPPED_EXTERNAL));
        addTransport(context, dimension.apply(PlaygroundConventions.UPSTREAM_TRANSPORT));
        addNonBlank(context, PlaygroundConventions.MCP_SERVER, dimension.apply(PlaygroundConventions.UPSTREAM_SERVER));
        addNonBlank(context, PlaygroundConventions.UPSTREAM_TOOL, dimension.apply(PlaygroundConventions.UPSTREAM_TOOL));
        addCompositionAndRiskDimensions(context, dimension);
    }

    private static void addCompositionAndRiskDimensions(Observation.Context context,
            UnaryOperator<String> dimension) {
        addNonBlank(context, PlaygroundConventions.COMPOSITION_ID,
                dimension.apply(PlaygroundConventions.COMPOSITION_ID));
        addNonBlank(context, PlaygroundConventions.COMPOSITION_NAME,
                dimension.apply(PlaygroundConventions.COMPOSITION_NAME));
        addNonBlank(context, PlaygroundConventions.TOOL_EXPOSED_ALIAS,
                dimension.apply(PlaygroundConventions.TOOL_EXPOSED_ALIAS));
        addNonBlank(context, PlaygroundConventions.RISK_FINAL, dimension.apply(PlaygroundConventions.RISK_FINAL));
        addNonBlank(context, PlaygroundConventions.RISK_SERVER, dimension.apply(PlaygroundConventions.RISK_SERVER));
        addNonBlank(context, PlaygroundConventions.RISK_PUBLISH, dimension.apply(PlaygroundConventions.RISK_PUBLISH));
        addNonBlank(context, PlaygroundConventions.RISK_FLOOR_TRIGGER,
                dimension.apply(PlaygroundConventions.RISK_FLOOR_TRIGGER));
    }

    private static void addNonBlank(Observation.Context context, String key, String value) {
        if (value == null || value.isBlank()) return;
        context.addHighCardinalityKeyValue(KeyValue.of(key, value));
    }

    private static void addTransport(Observation.Context context, String rawTransport) {
        if (rawTransport == null || rawTransport.isBlank()) return;
        String normalized = rawTransport.trim().toLowerCase().replace('-', '_');
        switch (normalized) {
            case "stdio" -> context.addHighCardinalityKeyValue(
                    KeyValue.of(SemanticConventions.NETWORK_TRANSPORT, "pipe"));
            case "streamable_http", "sse" -> {
                context.addHighCardinalityKeyValue(KeyValue.of(SemanticConventions.NETWORK_TRANSPORT, "tcp"));
                context.addHighCardinalityKeyValue(KeyValue.of(SemanticConventions.NETWORK_PROTOCOL_NAME, "http"));
            }
            default -> context.addHighCardinalityKeyValue(
                    KeyValue.of(SemanticConventions.NETWORK_TRANSPORT, normalized));
        }
    }
}

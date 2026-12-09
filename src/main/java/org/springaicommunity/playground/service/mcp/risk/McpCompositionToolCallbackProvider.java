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
package org.springaicommunity.playground.service.mcp.risk;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.McpServerInfoService;
import org.springaicommunity.playground.service.mcp.client.McpClientService;
import org.springaicommunity.playground.service.tool.ToolManifest.Sandbox.RiskLevel;
import org.springaicommunity.playground.service.util.SecretMasking;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Component
public class McpCompositionToolCallbackProvider implements ToolCallbackProvider {

    private static final Logger logger = LoggerFactory.getLogger(McpCompositionToolCallbackProvider.class);

    private final McpCompositionService compositionService;
    private final McpServerInfoService serverInfoService;
    private final McpClientService mcpClientService;
    private final ObjectProvider<McpToolRiskEvaluator> riskEvaluatorProvider;
    private final McpToolHashLedger hashLedger;
    private final ObjectMapper objectMapper;
    private final MeterRegistry meterRegistry;

    public McpCompositionToolCallbackProvider(McpCompositionService compositionService,
            McpServerInfoService serverInfoService, McpClientService mcpClientService,
            ObjectProvider<McpToolRiskEvaluator> riskEvaluatorProvider, McpToolHashLedger hashLedger,
            ObjectMapper objectMapper,
            MeterRegistry meterRegistry) {
        this.compositionService = compositionService;
        this.serverInfoService = serverInfoService;
        this.mcpClientService = mcpClientService;
        this.riskEvaluatorProvider = riskEvaluatorProvider;
        this.hashLedger = hashLedger;
        this.objectMapper = objectMapper;
        this.meterRegistry = meterRegistry;
    }

    @Override
    public ToolCallback[] getToolCallbacks() {
        return wrapMembers(this.compositionService.getEnabled());
    }

    public ToolCallback[] getToolCallbacksFor(McpComposition composition) {
        return wrapMembers(List.of(composition));
    }

    private ToolCallback[] wrapMembers(List<McpComposition> compositions) {
        Map<McpServerInfo, List<ToolCallback>> upstreamToolsByServer = new HashMap<>();
        List<ToolCallback> wrapped = new ArrayList<>();
        for (McpComposition composition : compositions) {
            for (McpComposition.Member member : composition.members()) {
                wrapMember(composition, member, upstreamToolsByServer).ifPresent(wrapped::add);
            }
        }
        return wrapped.toArray(new ToolCallback[0]);
    }

    private Optional<ToolCallback> wrapMember(McpComposition composition, McpComposition.Member member,
            Map<McpServerInfo, List<ToolCallback>> upstreamToolsByServer) {
        Optional<McpServerInfo> serverInfo = findServerByName(member.serverId());
        if (serverInfo.isEmpty()) {
            logger.debug("Composition {} member {} skipped — server not registered",
                    composition.id(), member.serverId());
            return Optional.empty();
        }
        if (!this.mcpClientService.isConnecting(serverInfo.get())) {
            logger.debug("Composition {} member {} skipped — upstream not connected",
                    composition.id(), member.serverId());
            return Optional.empty();
        }
        Optional<ToolCallback> upstream = findUpstreamCallback(serverInfo.get(), member.toolName(),
                upstreamToolsByServer);
        if (upstream.isEmpty()) {
            logger.debug("Composition {} member {} skipped — tool {} not present upstream",
                    composition.id(), member.serverId(), member.toolName());
            return Optional.empty();
        }

        if (!integrityVerified(member.serverId(), member.toolName(), upstream.get())) {
            return Optional.empty();
        }

        RiskLevel inherent = inherentLevel(serverInfo.get(), member, upstream.get());
        if (inherent.ordinal() > composition.maxRiskLevel().ordinal()) {
            logger.warn("Composition {} member {}::{} withheld - inherent risk {} is above the cap {}",
                    composition.id(), member.serverId(), member.toolName(), inherent, composition.maxRiskLevel());
            return Optional.empty();
        }
        McpToolRiskComposer.Composed risk = computeRisk(serverInfo.get(), member, upstream.get());
        Set<String> secrets = SecretMasking.collectFromTemplate(serverInfo.get().connectionAsJson());
        String transport = serverInfo.get().mcpTransportType() == null
                ? "" : serverInfo.get().mcpTransportType().name();

        return Optional.of(new WrappedExternalToolCallback(upstream.get(),
                composition.id(), composition.name(), member.exposedAlias(), member.descriptionOverride(),
                member.serverId(), transport, risk, secrets, this.meterRegistry));
    }

    private Optional<McpServerInfo> findServerByName(String serverName) {
        if (serverName == null) return Optional.empty();
        return this.serverInfoService.read().stream()
                .filter(info -> serverName.equalsIgnoreCase(info.serverName()))
                .findFirst();
    }

    private Optional<ToolCallback> findUpstreamCallback(McpServerInfo serverInfo, String toolName,
            Map<McpServerInfo, List<ToolCallback>> upstreamToolsByServer) {
        if (toolName == null) return Optional.empty();
        return upstreamToolsByServer.computeIfAbsent(serverInfo, this::upstreamTools).stream()
                .filter(callback -> callback.getToolDefinition() != null
                        && toolName.equals(callback.getToolDefinition().name()))
                .findFirst();
    }

    private List<ToolCallback> upstreamTools(McpServerInfo serverInfo) {
        return this.mcpClientService.buildToolCallbackProviders(serverInfo).stream()
                .flatMap(provider -> Arrays.stream(provider.getToolCallbacks()))
                .toList();
    }

    @SuppressWarnings("unchecked")
    private RiskLevel inherentLevel(McpServerInfo serverInfo, McpComposition.Member member, ToolCallback upstream) {
        ToolDefinition definition = upstream.getToolDefinition();
        JsonNode schema = parseSchema(definition == null ? null : definition.inputSchema());
        Map<String, Object> inputSchema = schema == null || !schema.isObject() ? Map.of()
                : this.objectMapper.convertValue(schema, Map.class);
        return this.riskEvaluatorProvider.getObject().evaluateTool(serverInfo, member.toolName(),
                definition == null ? "" : definition.description(),
                McpToolRiskEvaluator.propertySchemas(inputSchema)).inherentLevel();
    }

    private McpToolRiskComposer.Composed computeRisk(McpServerInfo serverInfo, McpComposition.Member member,
            ToolCallback upstream) {
        ToolDefinition definition = upstream.getToolDefinition();
        String description = definition == null ? "" : definition.description();
        JsonNode schema = parseSchema(definition == null ? null : definition.inputSchema());
        return this.riskEvaluatorProvider.getObject().composedRisk(serverInfo, member.toolName(), description, schema);
    }

    // TOFU: a re-published tool whose definition changed is withheld (AWAITING_REREVIEW) until explicit re-review.
    private boolean integrityVerified(String serverId, String toolName, ToolCallback upstream) {
        ToolDefinition def = upstream.getToolDefinition();
        JsonNode schema = parseSchema(def == null ? null : def.inputSchema());
        CanonicalHasher.ContentDigest digest = this.hashLedger.computeDigest(def == null ? null : def.name(),
                def == null ? null : def.description(), schema, null);
        this.hashLedger.checkAndRecord(serverId, toolName, digest);
        McpToolHashLedger.Fingerprint.LifecycleStatus status = this.hashLedger.get(serverId, toolName)
                .map(McpToolHashLedger.Fingerprint::status)
                .orElse(McpToolHashLedger.Fingerprint.LifecycleStatus.ACTIVE);
        if (status != McpToolHashLedger.Fingerprint.LifecycleStatus.ACTIVE) {
            logger.warn("Exposed tool withheld — definition changed since approved (awaiting re-review): "
                    + "server={} tool={}", serverId, toolName);
            return false;
        }
        return true;
    }

    private JsonNode parseSchema(String inputSchema) {
        if (inputSchema == null || inputSchema.isBlank()) return null;
        try {
            return this.objectMapper.readTree(inputSchema);
        } catch (JacksonException e) {
            logger.debug("Failed to parse upstream tool inputSchema for hashing; treating as empty", e);
            return null;
        }
    }
}

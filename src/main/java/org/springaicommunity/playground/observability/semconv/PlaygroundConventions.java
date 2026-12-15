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
package org.springaicommunity.playground.observability.semconv;

import org.springaicommunity.playground.observability.semconv.MetricConvention.Instrument;
import org.springaicommunity.playground.observability.semconv.MetricConvention.Unit;

import java.util.List;

public final class PlaygroundConventions {

    public static final String HITL_DECISION = "saip.hitl.decision";
    public static final String AGENT_TOOL_LOOP = "saip.agent.tool_loop";
    public static final String AGENT_USER_CHOICE = "saip.agent.user_choice";
    public static final String MANAGEMENT_CALL = "saip.management.call";
    public static final String SANDBOX_BLOCKED = "saip.tool_studio.sandbox.blocked";
    public static final String RISK_SIGNAL = "saip.risk.signal";
    public static final String MCP_CONNECTION = "saip.mcp.connection";
    public static final String MCP_OAUTH_AUTHORIZATION = "saip.mcp.oauth.authorization";
    public static final String OLLAMA_UP = "saip.ollama.up";
    public static final String OLLAMA_MODELS_LOADED = "saip.ollama.models.loaded";
    public static final String OLLAMA_MODELS_INSTALLED = "saip.ollama.models.installed";
    public static final String OLLAMA_VRAM_USAGE = "saip.ollama.vram.usage";

    public static final String HITL_OUTCOME = "saip.hitl.outcome";
    public static final String HITL_SIDE = "saip.hitl.side";
    public static final String AGENT_TOOL_LOOP_OUTCOME = "saip.agent.tool_loop.outcome";
    public static final String AGENT_USER_CHOICE_OUTCOME = "saip.agent.user_choice.outcome";
    public static final String MANAGEMENT_TOOL = "saip.management.tool";
    public static final String MANAGEMENT_OUTCOME = "saip.management.outcome";
    public static final String SANDBOX_CATEGORY = "saip.sandbox.category";
    public static final String SANDBOX_REASON = "saip.sandbox.reason";
    public static final String RISK_SIGNAL_TYPE = "saip.risk.signal.type";
    public static final String MCP_CONNECTION_OUTCOME = "saip.mcp.connection.outcome";
    public static final String MCP_SERVER = "saip.mcp.server";
    public static final String MCP_CLIENT = "saip.mcp.client";
    public static final String TOOL_RISK_LEVEL = "saip.tool.risk.level";
    public static final String TOOL_EXPOSED_ALIAS = "saip.tool.exposed_alias";
    public static final String TOOL_ORIGIN = "saip.tool.origin";
    public static final String VECTOR_STORE_ROLE = "saip.vector.store.role";
    public static final String SOURCE_KIND = "saip.source.kind";
    public static final String SHIPYARD_SERVER = "saip.shipyard.server";
    public static final String SHIPYARD_TARGET = "saip.shipyard.target";

    public static final String CALL_ID = "saip.cid";
    public static final String VIA = "saip.via";
    public static final String COMPOSITION_ID = "saip.composition.id";
    public static final String COMPOSITION_NAME = "saip.composition.name";
    public static final String UPSTREAM_SERVER = "saip.upstream.server";
    public static final String UPSTREAM_TOOL = "saip.upstream.tool";
    public static final String UPSTREAM_TRANSPORT = "saip.upstream.transport";
    public static final String RISK_FINAL = "saip.risk.final";
    public static final String RISK_SERVER = "saip.risk.server";
    public static final String RISK_PUBLISH = "saip.risk.publish";
    public static final String RISK_FLOOR_TRIGGER = "saip.risk.floor_trigger";

    public static final String VIA_CHAT = "chat";
    public static final String VIA_INSPECTOR = "inspector";
    public static final String VIA_MCP_SERVER = "mcp-server";
    public static final String ORIGIN_INTERNAL_JS = "internal_js";
    public static final String ORIGIN_WRAPPED_EXTERNAL = "wrapped_external";

    public static final List<String> OLLAMA_ATTRIBUTES = List.of(SemanticConventions.SERVER_ADDRESS,
            SemanticConventions.SERVER_PORT);

    public static final List<MetricConvention> METRICS = List.of(
            counter(HITL_DECISION, HITL_OUTCOME, HITL_SIDE),
            counter(RISK_SIGNAL, RISK_SIGNAL_TYPE),
            counter(AGENT_TOOL_LOOP, AGENT_TOOL_LOOP_OUTCOME),
            counter(AGENT_USER_CHOICE, AGENT_USER_CHOICE_OUTCOME),
            counter(MANAGEMENT_CALL, MANAGEMENT_TOOL, MANAGEMENT_OUTCOME),
            counter(SANDBOX_BLOCKED, SANDBOX_CATEGORY, SANDBOX_REASON),
            counter(MCP_CONNECTION, MCP_CONNECTION_OUTCOME, MCP_SERVER, SemanticConventions.NETWORK_TRANSPORT),
            counter(MCP_OAUTH_AUTHORIZATION, MCP_SERVER),
            new MetricConvention(OLLAMA_UP, Instrument.GAUGE, Unit.NONE, OLLAMA_ATTRIBUTES),
            new MetricConvention(OLLAMA_MODELS_LOADED, Instrument.GAUGE, Unit.NONE, OLLAMA_ATTRIBUTES),
            new MetricConvention(OLLAMA_MODELS_INSTALLED, Instrument.GAUGE, Unit.NONE, OLLAMA_ATTRIBUTES),
            new MetricConvention(OLLAMA_VRAM_USAGE, Instrument.GAUGE, Unit.BYTES, OLLAMA_ATTRIBUTES));

    public static final List<String> RESOURCE_ATTRIBUTES = List.of(SOURCE_KIND, SHIPYARD_SERVER, SHIPYARD_TARGET);

    private PlaygroundConventions() {}

    private static MetricConvention counter(String name, String... attributes) {
        return new MetricConvention(name, Instrument.COUNTER, Unit.NONE, List.of(attributes));
    }
}

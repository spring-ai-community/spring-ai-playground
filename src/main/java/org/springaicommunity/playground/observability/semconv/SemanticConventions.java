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

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SemanticConventions {

    public static final String GEN_AI_INFERENCE_DURATION = "gen_ai.client.inference.duration";
    public static final String GEN_AI_EMBEDDINGS_DURATION = "gen_ai.client.embeddings.duration";
    public static final String GEN_AI_OPERATION_DURATION = "gen_ai.client.operation.duration";
    public static final String GEN_AI_INPUT_TOKENS = "gen_ai.client.inference.usage.input_tokens";
    public static final String GEN_AI_OUTPUT_TOKENS = "gen_ai.client.inference.usage.output_tokens";
    public static final String GEN_AI_OPERATION_INPUT_TOKENS = "gen_ai.client.inference.operation.input_tokens";
    public static final String GEN_AI_OPERATION_OUTPUT_TOKENS = "gen_ai.client.inference.operation.output_tokens";
    public static final String GEN_AI_EMBEDDINGS_INPUT_TOKENS = "gen_ai.client.embeddings.operation.input_tokens";
    public static final String GEN_AI_TIME_TO_FIRST_CHUNK = "gen_ai.client.inference.time_to_first_chunk";
    public static final String GEN_AI_TIME_PER_OUTPUT_CHUNK = "gen_ai.client.inference.time_per_output_chunk";
    public static final String GEN_AI_EXECUTE_TOOL_DURATION = "gen_ai.execute_tool.duration";
    public static final String GEN_AI_INVOKE_AGENT_DURATION = "gen_ai.invoke_agent.duration";
    public static final String GEN_AI_INVOKE_AGENT_INFERENCE_CALLS = "gen_ai.invoke_agent.inference_calls";
    public static final String GEN_AI_INVOKE_AGENT_TOOL_CALLS = "gen_ai.invoke_agent.tool_calls";
    public static final String DB_CLIENT_OPERATION_DURATION = "db.client.operation.duration";
    public static final String MCP_CLIENT_OPERATION_DURATION = "mcp.client.operation.duration";
    public static final String MCP_SERVER_OPERATION_DURATION = "mcp.server.operation.duration";
    public static final String MCP_CLIENT_SESSION_DURATION = "mcp.client.session.duration";
    public static final String JVM_GC_DURATION = "jvm.gc.duration";
    public static final String HTTP_SERVER_REQUEST_DURATION = "http.server.request.duration";
    public static final String HTTP_CLIENT_REQUEST_DURATION = "http.client.request.duration";
    public static final String SYSTEM_FILESYSTEM_USAGE = "system.filesystem.usage";
    public static final String SYSTEM_FILESYSTEM_LIMIT = "system.filesystem.limit";
    public static final String JVM_SYSTEM_CPU_UTILIZATION = "jvm.system.cpu.utilization";
    public static final String JVM_SYSTEM_CPU_LOAD_1M = "jvm.system.cpu.load_1m";
    public static final String JVM_MEMORY_USED = "jvm.memory.used";
    public static final String JVM_MEMORY_COMMITTED = "jvm.memory.committed";
    public static final String JVM_MEMORY_LIMIT = "jvm.memory.limit";
    public static final String JVM_MEMORY_USED_AFTER_LAST_GC = "jvm.memory.used_after_last_gc";
    public static final String JVM_THREAD_COUNT = "jvm.thread.count";
    public static final String JVM_CLASS_COUNT = "jvm.class.count";
    public static final String JVM_CPU_RECENT_UTILIZATION = "jvm.cpu.recent_utilization";

    public static final String GEN_AI_OPERATION_NAME = "gen_ai.operation.name";
    public static final String GEN_AI_PROVIDER_NAME = "gen_ai.provider.name";
    public static final String GEN_AI_REQUEST_MODEL = "gen_ai.request.model";
    public static final String GEN_AI_RESPONSE_MODEL = "gen_ai.response.model";
    public static final String GEN_AI_TOKEN_MODALITY = "gen_ai.token.modality";
    public static final String GEN_AI_TOOL_NAME = "gen_ai.tool.name";
    public static final String GEN_AI_TOOL_TYPE = "gen_ai.tool.type";
    public static final String GEN_AI_AGENT_INVOCATION_ROOT = "gen_ai.agent.invocation.root";
    public static final String ERROR_TYPE = "error.type";
    public static final String DB_SYSTEM_NAME = "db.system.name";
    public static final String DB_OPERATION_NAME = "db.operation.name";
    public static final String DB_COLLECTION_NAME = "db.collection.name";
    public static final String MCP_METHOD_NAME = "mcp.method.name";
    public static final String NETWORK_TRANSPORT = "network.transport";
    public static final String NETWORK_PROTOCOL_NAME = "network.protocol.name";
    public static final String SERVER_ADDRESS = "server.address";
    public static final String SERVER_PORT = "server.port";
    public static final String HTTP_REQUEST_METHOD = "http.request.method";
    public static final String HTTP_RESPONSE_STATUS_CODE = "http.response.status_code";
    public static final String URL_TEMPLATE = "url.template";
    public static final String JVM_GC_ACTION = "jvm.gc.action";
    public static final String JVM_GC_NAME = "jvm.gc.name";
    public static final String FILESYSTEM_STATE = "system.filesystem.state";
    public static final String FILESYSTEM_MOUNTPOINT = "system.filesystem.mountpoint";
    public static final String HTTP_ROUTE = "http.route";
    public static final String URL_SCHEME = "url.scheme";
    public static final String JVM_MEMORY_TYPE = "jvm.memory.type";
    public static final String JVM_MEMORY_POOL_NAME = "jvm.memory.pool.name";
    public static final String JVM_THREAD_STATE = "jvm.thread.state";
    public static final String JVM_THREAD_DAEMON = "jvm.thread.daemon";

    public static final String GEN_AI_USAGE_INPUT_TOKENS = "gen_ai.usage.input_tokens";
    public static final String GEN_AI_USAGE_OUTPUT_TOKENS = "gen_ai.usage.output_tokens";
    public static final String GEN_AI_RESPONSE_FINISH_REASONS = "gen_ai.response.finish_reasons";
    public static final String GEN_AI_TOOL_CALL_ID = "gen_ai.tool.call.id";
    public static final String GEN_AI_TOOL_ARGUMENTS = "gen_ai.tool.arguments";
    public static final String GEN_AI_PROMPT_PREFIX = "gen_ai.prompt.";
    public static final String GEN_AI_PROMPT_COUNT = GEN_AI_PROMPT_PREFIX + "count";
    public static final String GEN_AI_PROMPT_TRUNCATED_MESSAGES = GEN_AI_PROMPT_PREFIX + "truncated_messages";
    public static final String GEN_AI_COMPLETION_PREFIX = "gen_ai.completion.";
    public static final String GEN_AI_COMPLETION_ROLE = GEN_AI_COMPLETION_PREFIX + "0.role";
    public static final String GEN_AI_COMPLETION_CONTENT = GEN_AI_COMPLETION_PREFIX + "0.content";
    public static final String GEN_AI_COMPLETION_TOOL_CALLS = GEN_AI_COMPLETION_PREFIX + "0.tool_calls";
    public static final String ERROR_MESSAGE = "error.message";

    public static final String SERVICE_NAMESPACE = "service.namespace";
    public static final String SERVICE_NAME = "service.name";
    public static final String SERVICE_INSTANCE_ID = "service.instance.id";
    public static final String SERVICE_VERSION = "service.version";
    public static final String DEPLOYMENT_ENVIRONMENT_NAME = "deployment.environment.name";

    public static final String OPERATION_CHAT = "chat";
    public static final String OPERATION_EMBEDDINGS = "embeddings";
    public static final String OPERATION_EXECUTE_TOOL = "execute_tool";
    public static final String OPERATION_INVOKE_AGENT = "invoke_agent";
    public static final String MODALITY_TEXT = "text";
    public static final String TOOL_TYPE_FUNCTION = "function";
    public static final String METHOD_TOOLS_CALL = "tools/call";
    public static final String METHOD_SAMPLING = "sampling/createMessage";
    public static final String METHOD_ELICITATION = "elicitation/create";
    public static final String OTHER_ERROR = "_OTHER";

    public static final List<String> INFERENCE_ATTRIBUTES = List.of(GEN_AI_OPERATION_NAME, GEN_AI_PROVIDER_NAME,
            GEN_AI_REQUEST_MODEL, GEN_AI_RESPONSE_MODEL, ERROR_TYPE);
    public static final List<String> TOKEN_USAGE_ATTRIBUTES = List.of(GEN_AI_OPERATION_NAME, GEN_AI_PROVIDER_NAME,
            GEN_AI_REQUEST_MODEL, GEN_AI_RESPONSE_MODEL, GEN_AI_TOKEN_MODALITY);
    public static final List<String> MODEL_ATTRIBUTES = List.of(GEN_AI_OPERATION_NAME, GEN_AI_PROVIDER_NAME,
            GEN_AI_REQUEST_MODEL, GEN_AI_RESPONSE_MODEL);
    public static final List<String> TOOL_ATTRIBUTES = List.of(GEN_AI_TOOL_NAME, GEN_AI_TOOL_TYPE, ERROR_TYPE,
            PlaygroundConventions.TOOL_RISK_LEVEL, PlaygroundConventions.HITL_OUTCOME);
    public static final List<String> AGENT_ATTRIBUTES = List.of(GEN_AI_OPERATION_NAME, ERROR_TYPE,
            GEN_AI_AGENT_INVOCATION_ROOT);
    public static final List<String> AGENT_CALL_ATTRIBUTES = List.of(GEN_AI_OPERATION_NAME);
    public static final List<String> DB_ATTRIBUTES = List.of(DB_SYSTEM_NAME, DB_OPERATION_NAME, DB_COLLECTION_NAME,
            ERROR_TYPE);
    public static final List<String> MCP_CLIENT_ATTRIBUTES = List.of(MCP_METHOD_NAME, GEN_AI_OPERATION_NAME,
            GEN_AI_TOOL_NAME, NETWORK_TRANSPORT, NETWORK_PROTOCOL_NAME, ERROR_TYPE, PlaygroundConventions.MCP_SERVER,
            PlaygroundConventions.TOOL_EXPOSED_ALIAS);
    public static final List<String> MCP_SERVER_ATTRIBUTES = List.of(MCP_METHOD_NAME, GEN_AI_OPERATION_NAME,
            GEN_AI_TOOL_NAME, ERROR_TYPE, PlaygroundConventions.MCP_SERVER);
    public static final List<String> MCP_SESSION_ATTRIBUTES = List.of(NETWORK_TRANSPORT, NETWORK_PROTOCOL_NAME,
            ERROR_TYPE, PlaygroundConventions.MCP_SERVER);
    public static final List<String> HTTP_SERVER_ATTRIBUTES = List.of(HTTP_REQUEST_METHOD, HTTP_RESPONSE_STATUS_CODE,
            HTTP_ROUTE, URL_SCHEME, ERROR_TYPE);
    public static final List<String> HTTP_CLIENT_ATTRIBUTES = List.of(HTTP_REQUEST_METHOD, HTTP_RESPONSE_STATUS_CODE,
            SERVER_ADDRESS, URL_TEMPLATE, ERROR_TYPE);
    public static final List<String> JVM_MEMORY_ATTRIBUTES = List.of(JVM_MEMORY_TYPE, JVM_MEMORY_POOL_NAME);

    public static final List<MetricConvention> METRICS = List.of(
            histogram(GEN_AI_INFERENCE_DURATION, Unit.SECONDS, INFERENCE_ATTRIBUTES),
            histogram(GEN_AI_TIME_TO_FIRST_CHUNK, Unit.SECONDS, MODEL_ATTRIBUTES),
            histogram(GEN_AI_TIME_PER_OUTPUT_CHUNK, Unit.SECONDS, MODEL_ATTRIBUTES),
            counter(GEN_AI_INPUT_TOKENS, TOKEN_USAGE_ATTRIBUTES),
            counter(GEN_AI_OUTPUT_TOKENS, TOKEN_USAGE_ATTRIBUTES),
            histogram(GEN_AI_OPERATION_INPUT_TOKENS, Unit.NONE, MODEL_ATTRIBUTES),
            histogram(GEN_AI_OPERATION_OUTPUT_TOKENS, Unit.NONE, MODEL_ATTRIBUTES),
            histogram(GEN_AI_EMBEDDINGS_DURATION, Unit.SECONDS, INFERENCE_ATTRIBUTES),
            histogram(GEN_AI_EMBEDDINGS_INPUT_TOKENS, Unit.NONE, MODEL_ATTRIBUTES),
            histogram(GEN_AI_OPERATION_DURATION, Unit.SECONDS, INFERENCE_ATTRIBUTES),
            histogram(GEN_AI_INVOKE_AGENT_DURATION, Unit.SECONDS, AGENT_ATTRIBUTES),
            histogram(GEN_AI_INVOKE_AGENT_INFERENCE_CALLS, Unit.NONE, AGENT_CALL_ATTRIBUTES),
            histogram(GEN_AI_INVOKE_AGENT_TOOL_CALLS, Unit.NONE, AGENT_CALL_ATTRIBUTES),
            histogram(GEN_AI_EXECUTE_TOOL_DURATION, Unit.SECONDS, TOOL_ATTRIBUTES),
            histogram(MCP_CLIENT_OPERATION_DURATION, Unit.SECONDS, MCP_CLIENT_ATTRIBUTES),
            histogram(MCP_SERVER_OPERATION_DURATION, Unit.SECONDS, MCP_SERVER_ATTRIBUTES),
            histogram(MCP_CLIENT_SESSION_DURATION, Unit.SECONDS, MCP_SESSION_ATTRIBUTES),
            histogram(DB_CLIENT_OPERATION_DURATION, Unit.SECONDS, DB_ATTRIBUTES),
            histogram(HTTP_SERVER_REQUEST_DURATION, Unit.SECONDS, HTTP_SERVER_ATTRIBUTES),
            histogram(HTTP_CLIENT_REQUEST_DURATION, Unit.SECONDS, HTTP_CLIENT_ATTRIBUTES),
            gauge(JVM_MEMORY_USED, Unit.BYTES, JVM_MEMORY_ATTRIBUTES),
            gauge(JVM_MEMORY_COMMITTED, Unit.BYTES, JVM_MEMORY_ATTRIBUTES),
            gauge(JVM_MEMORY_LIMIT, Unit.BYTES, JVM_MEMORY_ATTRIBUTES),
            gauge(JVM_MEMORY_USED_AFTER_LAST_GC, Unit.BYTES, JVM_MEMORY_ATTRIBUTES),
            histogram(JVM_GC_DURATION, Unit.SECONDS, List.of(JVM_GC_NAME, JVM_GC_ACTION)),
            gauge(JVM_THREAD_COUNT, Unit.NONE, List.of(JVM_THREAD_STATE, JVM_THREAD_DAEMON)),
            gauge(JVM_CLASS_COUNT, Unit.NONE, List.of()),
            gauge(JVM_CPU_RECENT_UTILIZATION, Unit.NONE, List.of()),
            gauge(JVM_SYSTEM_CPU_UTILIZATION, Unit.NONE, List.of()),
            gauge(SYSTEM_FILESYSTEM_USAGE, Unit.BYTES, List.of(FILESYSTEM_STATE, FILESYSTEM_MOUNTPOINT)));

    public static final List<String> RESOURCE_ATTRIBUTES = List.of(SERVICE_NAMESPACE, SERVICE_NAME,
            SERVICE_INSTANCE_ID, SERVICE_VERSION, DEPLOYMENT_ENVIRONMENT_NAME);

    static final Duration[] OPERATION_BUCKETS = seconds(0.01, 0.025, 0.05, 0.1, 0.25, 0.5, 1, 2.5, 5, 10, 30, 60);
    static final Duration[] AGENT_BUCKETS = seconds(0.1, 0.25, 0.5, 1, 2.5, 5, 10, 30, 60, 120, 300, 600, 1800,
            3600, 7200, 21600, 43200, 86400);
    static final Duration[] MCP_BUCKETS = seconds(0.01, 0.025, 0.05, 0.1, 0.25, 0.5, 1, 2.5, 5, 10, 30, 60, 120,
            300);
    static final Duration[] SESSION_BUCKETS = seconds(1, 10, 60, 300, 900, 1800, 3600, 7200, 14400, 28800, 86400);
    static final Duration[] DB_BUCKETS = seconds(0.001, 0.005, 0.01, 0.05, 0.1, 0.5, 1, 5, 10);
    static final Duration[] HTTP_BUCKETS = seconds(0.005, 0.01, 0.025, 0.05, 0.075, 0.1, 0.25, 0.5, 0.75, 1, 2.5,
            5, 7.5, 10);
    static final Duration[] GC_BUCKETS = seconds(0.01, 0.1, 1, 10);
    static final double[] TOKEN_BUCKETS = {1, 4, 16, 64, 256, 1024, 4096, 16384, 65536, 262144, 1048576, 4194304,
            16777216, 67108864};
    static final double[] CALL_COUNT_BUCKETS = {1, 2, 4, 8, 16, 32, 64, 128};

    private static final Map<String, String> PROVIDERS = Map.of(
            "bedrock_converse", "aws.bedrock",
            "google_genai", "gcp.gen_ai",
            "vertex_ai", "gcp.vertex_ai",
            "mistral_ai", "mistral");

    private static final Map<String, String> OPERATIONS = Map.of("embedding", OPERATION_EMBEDDINGS);

    private static final Map<String, String> DATABASE_SYSTEMS = Map.of(
            "pg_vector", "postgresql",
            "oracle", "oracle.db");

    private static final Map<String, String> MCP_METHODS = Map.ofEntries(
            Map.entry("ping", "ping"),
            Map.entry("capabilities", "initialize"),
            Map.entry("tools.list", "tools/list"),
            Map.entry("tools.call", "tools/call"),
            Map.entry("resources.list", "resources/list"),
            Map.entry("resources.read", "resources/read"),
            Map.entry("resources.templates", "resources/templates/list"),
            Map.entry("prompts.list", "prompts/list"),
            Map.entry("prompts.get", "prompts/get"),
            Map.entry("logging.set_level", "logging/setLevel"),
            Map.entry("roots.add", "notifications/roots/list_changed"),
            Map.entry("roots.remove", "notifications/roots/list_changed"));

    private SemanticConventions() {}

    public static String providerName(String springAiProvider) {
        if (springAiProvider == null || springAiProvider.isBlank()) return OTHER_ERROR;
        return PROVIDERS.getOrDefault(springAiProvider, springAiProvider);
    }

    public static String responseModel(String model) {
        if (model == null || model.length() < 2) return model;
        int period = (model + model).indexOf(model, 1);
        return period < model.length() ? model.substring(0, period) : model;
    }

    public static String operationName(String springAiOperation) {
        if (springAiOperation == null || springAiOperation.isBlank()) return OPERATION_CHAT;
        return OPERATIONS.getOrDefault(springAiOperation, springAiOperation);
    }

    public static String databaseSystem(String springAiProvider) {
        if (springAiProvider == null || springAiProvider.isBlank()) return "other";
        return DATABASE_SYSTEMS.getOrDefault(springAiProvider, springAiProvider);
    }

    public static String mcpMethod(String primitiveKind) {
        return MCP_METHODS.getOrDefault(primitiveKind, primitiveKind);
    }

    public static String networkTransport(String mcpTransportType) {
        if (mcpTransportType == null || mcpTransportType.isBlank()) return null;
        String normalized = mcpTransportType.trim().toLowerCase(Locale.ROOT).replace('-', '_');
        return switch (normalized) {
            case "stdio" -> "pipe";
            case "streamable_http", "sse", "http" -> "tcp";
            default -> normalized;
        };
    }

    public static String networkProtocol(String mcpTransportType) {
        return "tcp".equals(networkTransport(mcpTransportType)) ? "http" : null;
    }

    public static String errorType(Throwable error) {
        return error == null ? null : error.getClass().getName();
    }

    private static MetricConvention histogram(String name, Unit unit, List<String> attributes) {
        return new MetricConvention(name, Instrument.HISTOGRAM, unit, attributes);
    }

    private static MetricConvention counter(String name, List<String> attributes) {
        return new MetricConvention(name, Instrument.COUNTER, Unit.NONE, attributes);
    }

    private static MetricConvention gauge(String name, Unit unit, List<String> attributes) {
        return new MetricConvention(name, Instrument.GAUGE, unit, attributes);
    }

    private static Duration[] seconds(double... boundaries) {
        return Arrays.stream(boundaries).mapToObj(boundary -> Duration.ofNanos(Math.round(boundary * 1e9)))
                .toArray(Duration[]::new);
    }
}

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

import io.micrometer.common.KeyValue;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tag;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import io.micrometer.observation.ObservationView;
import org.springaicommunity.playground.observability.semconv.SemanticConventionMeters.Attributes;
import org.springaicommunity.playground.observability.semconv.StreamingChunkAdvisor.ChunkClock;
import org.springframework.ai.chat.client.observation.ChatClientObservationContext;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.observation.ChatModelObservationContext;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.embedding.observation.EmbeddingModelObservationContext;
import org.springframework.ai.model.observation.ModelObservationContext;
import org.springframework.ai.observation.AiOperationMetadata;
import org.springframework.ai.tool.observation.ToolCallingObservationContext;
import org.springframework.ai.vectorstore.observation.VectorStoreObservationContext;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

public class SemanticConventionMetricsHandler implements ObservationHandler<Observation.Context> {

    private final MeterRegistry registry;

    public SemanticConventionMetricsHandler(MeterRegistry registry) {
        this.registry = registry;
    }

    @Override
    public boolean supportsContext(Observation.Context context) {
        return context instanceof ModelObservationContext<?, ?> || context instanceof ToolCallingObservationContext
                || context instanceof ChatClientObservationContext
                || context instanceof VectorStoreObservationContext;
    }

    @Override
    public void onStart(Observation.Context context) {
        context.put(Started.class, new Started(System.nanoTime()));
        if (context instanceof ChatClientObservationContext) {
            context.put(AgentCalls.class, new AgentCalls());
        } else if (context instanceof ChatModelObservationContext) {
            countAgentCall(context, AgentCalls::inference);
        }
    }

    @Override
    public void onStop(Observation.Context context) {
        Started started = context.get(Started.class);
        if (started == null) return;
        long durationNanos = System.nanoTime() - started.nanos();
        switch (context) {
            case ChatModelObservationContext chat -> recordChat(chat, durationNanos);
            case EmbeddingModelObservationContext embedding -> recordEmbedding(embedding, durationNanos);
            case ModelObservationContext<?, ?> model -> recordOtherModel(model, durationNanos);
            case ToolCallingObservationContext tool -> recordTool(tool, durationNanos);
            case ChatClientObservationContext agent -> recordAgent(agent, durationNanos);
            case VectorStoreObservationContext vector -> recordVector(vector, durationNanos);
            default -> {
            }
        }
    }

    private void recordChat(ChatModelObservationContext context, long durationNanos) {
        Attributes attributes = modelAttributes(context.getOperationMetadata(), requestModel(context),
                responseModel(context.getResponse()));
        String operation = SemanticConventions.operationName(context.getOperationMetadata().operationType());
        boolean inference = SemanticConventions.OPERATION_CHAT.equals(operation) || "text_completion".equals(operation);
        String durationMetric = inference
                ? SemanticConventions.GEN_AI_INFERENCE_DURATION : SemanticConventions.GEN_AI_OPERATION_DURATION;
        SemanticConventionMeters.duration(this.registry, durationMetric, SemanticConventions.OPERATION_BUCKETS,
                withError(attributes, context).tags(SemanticConventions.INFERENCE_ATTRIBUTES), durationNanos);
        recordChunks(context, attributes);
        Usage usage = usage(context.getResponse());
        if (usage != null) {
            long input = tokens(usage.getPromptTokens());
            long output = tokens(usage.getCompletionTokens());
            attributes.with(SemanticConventions.GEN_AI_TOKEN_MODALITY, SemanticConventions.MODALITY_TEXT);
            SemanticConventionMeters.tokens(this.registry, SemanticConventions.GEN_AI_INPUT_TOKENS,
                    attributes.tags(SemanticConventions.TOKEN_USAGE_ATTRIBUTES), input);
            SemanticConventionMeters.tokens(this.registry, SemanticConventions.GEN_AI_OUTPUT_TOKENS,
                    attributes.tags(SemanticConventions.TOKEN_USAGE_ATTRIBUTES), output);
            SemanticConventionMeters.distribution(this.registry, SemanticConventions.GEN_AI_OPERATION_INPUT_TOKENS,
                    SemanticConventions.TOKEN_BUCKETS, attributes.tags(SemanticConventions.MODEL_ATTRIBUTES),
                    input);
            SemanticConventionMeters.distribution(this.registry, SemanticConventions.GEN_AI_OPERATION_OUTPUT_TOKENS,
                    SemanticConventions.TOKEN_BUCKETS, attributes.tags(SemanticConventions.MODEL_ATTRIBUTES),
                    output);
        }
    }

    private void recordChunks(ChatModelObservationContext context, Attributes attributes) {
        Started started = context.get(Started.class);
        ChunkClock clock = enclosingChunkClock(context);
        if (started == null || clock == null) return;
        List<Long> chunks = clock.since(started.nanos());
        if (chunks.isEmpty()) return;
        List<Tag> tags = attributes.tags(SemanticConventions.MODEL_ATTRIBUTES);
        SemanticConventionMeters.duration(this.registry, SemanticConventions.GEN_AI_TIME_TO_FIRST_CHUNK,
                SemanticConventions.OPERATION_BUCKETS, tags, chunks.getFirst() - started.nanos());
        for (int index = 1; index < chunks.size(); index++) {
            SemanticConventionMeters.duration(this.registry, SemanticConventions.GEN_AI_TIME_PER_OUTPUT_CHUNK,
                    SemanticConventions.OPERATION_BUCKETS, tags, chunks.get(index) - chunks.get(index - 1));
        }
    }

    private static ChunkClock enclosingChunkClock(Observation.ContextView context) {
        ObservationView parent = context.getParentObservation();
        while (parent != null) {
            Observation.ContextView view = parent.getContextView();
            ChunkClock clock = view.get(ChunkClock.class);
            if (clock != null) return clock;
            parent = view.getParentObservation();
        }
        return null;
    }

    private void recordEmbedding(EmbeddingModelObservationContext context, long durationNanos) {
        String requestModel = context.getRequest() == null || context.getRequest().getOptions() == null ? null
                : context.getRequest().getOptions().getModel();
        EmbeddingResponse response = context.getResponse();
        String responseModel = response == null || response.getMetadata() == null ? null
                : response.getMetadata().getModel();
        Attributes attributes = modelAttributes(context.getOperationMetadata(), requestModel, responseModel)
                .with(SemanticConventions.GEN_AI_OPERATION_NAME, SemanticConventions.OPERATION_EMBEDDINGS);
        SemanticConventionMeters.duration(this.registry, SemanticConventions.GEN_AI_EMBEDDINGS_DURATION,
                SemanticConventions.OPERATION_BUCKETS,
                withError(attributes, context).tags(SemanticConventions.INFERENCE_ATTRIBUTES), durationNanos);
        Usage usage = response == null || response.getMetadata() == null ? null : response.getMetadata().getUsage();
        if (usage != null) {
            SemanticConventionMeters.distribution(this.registry, SemanticConventions.GEN_AI_EMBEDDINGS_INPUT_TOKENS,
                    SemanticConventions.TOKEN_BUCKETS, attributes.tags(SemanticConventions.MODEL_ATTRIBUTES),
                    tokens(usage.getPromptTokens()));
        }
    }

    private void recordOtherModel(ModelObservationContext<?, ?> context, long durationNanos) {
        Attributes attributes = modelAttributes(context.getOperationMetadata(), null, null);
        SemanticConventionMeters.duration(this.registry, SemanticConventions.GEN_AI_OPERATION_DURATION,
                SemanticConventions.OPERATION_BUCKETS,
                withError(attributes, context).tags(SemanticConventions.INFERENCE_ATTRIBUTES), durationNanos);
    }

    private void recordTool(ToolCallingObservationContext context, long durationNanos) {
        String toolName = context.getToolDefinition() == null ? null : context.getToolDefinition().name();
        String hitlOutcome = value(context, PlaygroundConventions.HITL_OUTCOME);
        String errorType = context.getError() != null ? SemanticConventions.errorType(context.getError())
                : hitlOutcome;
        Attributes toolAttributes = SemanticConventionMeters.attributes()
                .with(SemanticConventions.GEN_AI_TOOL_NAME, toolName)
                .with(SemanticConventions.GEN_AI_TOOL_TYPE, SemanticConventions.TOOL_TYPE_FUNCTION)
                .with(SemanticConventions.ERROR_TYPE, errorType)
                .with(PlaygroundConventions.TOOL_RISK_LEVEL, value(context, PlaygroundConventions.RISK_FINAL))
                .with(PlaygroundConventions.HITL_OUTCOME, hitlOutcome);
        SemanticConventionMeters.duration(this.registry, SemanticConventions.GEN_AI_EXECUTE_TOOL_DURATION,
                SemanticConventions.OPERATION_BUCKETS, toolAttributes.tags(SemanticConventions.TOOL_ATTRIBUTES),
                durationNanos);
        if (hitlOutcome == null) countAgentCall(context, AgentCalls::tools);

        if (PlaygroundConventions.VIA_MCP_SERVER.equals(value(context, PlaygroundConventions.VIA))) {
            SemanticConventionMeters.mcpServerOperation(this.registry, SemanticConventionMeters.attributes()
                    .with(SemanticConventions.MCP_METHOD_NAME, SemanticConventions.METHOD_TOOLS_CALL)
                    .with(SemanticConventions.GEN_AI_OPERATION_NAME, SemanticConventions.OPERATION_EXECUTE_TOOL)
                    .with(SemanticConventions.GEN_AI_TOOL_NAME, toolName)
                    .with(SemanticConventions.ERROR_TYPE, errorType), durationNanos);
            return;
        }
        if (!SemanticConventions.METHOD_TOOLS_CALL.equals(value(context, SemanticConventions.MCP_METHOD_NAME))
                || PlaygroundConventions.ORIGIN_WRAPPED_EXTERNAL.equals(value(context,
                PlaygroundConventions.TOOL_ORIGIN))
                || hitlOutcome != null) {
            return;
        }
        String upstreamTool = value(context, PlaygroundConventions.UPSTREAM_TOOL);
        SemanticConventionMeters.mcpClientOperation(this.registry, SemanticConventionMeters.attributes()
                .with(SemanticConventions.MCP_METHOD_NAME, SemanticConventions.METHOD_TOOLS_CALL)
                .with(SemanticConventions.GEN_AI_OPERATION_NAME, SemanticConventions.OPERATION_EXECUTE_TOOL)
                .with(SemanticConventions.GEN_AI_TOOL_NAME, upstreamTool == null ? toolName : upstreamTool)
                .with(SemanticConventions.NETWORK_TRANSPORT, value(context, SemanticConventions.NETWORK_TRANSPORT))
                .with(SemanticConventions.NETWORK_PROTOCOL_NAME,
                        value(context, SemanticConventions.NETWORK_PROTOCOL_NAME))
                .with(SemanticConventions.ERROR_TYPE, errorType)
                .with(PlaygroundConventions.MCP_SERVER, value(context, PlaygroundConventions.MCP_SERVER)),
                durationNanos);
    }

    private void recordAgent(ChatClientObservationContext context, long durationNanos) {
        boolean root = enclosingAgent(context) == null;
        Attributes attributes = SemanticConventionMeters.attributes()
                .with(SemanticConventions.GEN_AI_OPERATION_NAME, SemanticConventions.OPERATION_INVOKE_AGENT)
                .with(SemanticConventions.ERROR_TYPE, SemanticConventions.errorType(context.getError()))
                .with(SemanticConventions.GEN_AI_AGENT_INVOCATION_ROOT, root ? "true" : null);
        SemanticConventionMeters.duration(this.registry, SemanticConventions.GEN_AI_INVOKE_AGENT_DURATION,
                SemanticConventions.AGENT_BUCKETS, attributes.tags(SemanticConventions.AGENT_ATTRIBUTES),
                durationNanos);
        AgentCalls calls = context.get(AgentCalls.class);
        if (calls == null) return;
        Attributes callAttributes = SemanticConventionMeters.attributes()
                .with(SemanticConventions.GEN_AI_OPERATION_NAME, SemanticConventions.OPERATION_INVOKE_AGENT);
        SemanticConventionMeters.distribution(this.registry, SemanticConventions.GEN_AI_INVOKE_AGENT_INFERENCE_CALLS,
                SemanticConventions.CALL_COUNT_BUCKETS,
                callAttributes.tags(SemanticConventions.AGENT_CALL_ATTRIBUTES), calls.inference().get());
        SemanticConventionMeters.distribution(this.registry, SemanticConventions.GEN_AI_INVOKE_AGENT_TOOL_CALLS,
                SemanticConventions.CALL_COUNT_BUCKETS,
                callAttributes.tags(SemanticConventions.AGENT_CALL_ATTRIBUTES), calls.tools().get());
    }

    private void recordVector(VectorStoreObservationContext context, long durationNanos) {
        Attributes attributes = SemanticConventionMeters.attributes()
                .with(SemanticConventions.DB_SYSTEM_NAME,
                        SemanticConventions.databaseSystem(context.getDatabaseSystem()))
                .with(SemanticConventions.DB_OPERATION_NAME, context.getOperationName())
                .with(SemanticConventions.DB_COLLECTION_NAME, context.getCollectionName())
                .with(SemanticConventions.ERROR_TYPE, SemanticConventions.errorType(context.getError()));
        SemanticConventionMeters.duration(this.registry, SemanticConventions.DB_CLIENT_OPERATION_DURATION,
                SemanticConventions.DB_BUCKETS, attributes.tags(SemanticConventions.DB_ATTRIBUTES), durationNanos);
    }

    private static Attributes modelAttributes(AiOperationMetadata metadata, String requestModel,
            String responseModel) {
        return SemanticConventionMeters.attributes()
                .with(SemanticConventions.GEN_AI_OPERATION_NAME,
                        SemanticConventions.operationName(metadata.operationType()))
                .with(SemanticConventions.GEN_AI_PROVIDER_NAME, SemanticConventions.providerName(metadata.provider()))
                .with(SemanticConventions.GEN_AI_REQUEST_MODEL, requestModel)
                .with(SemanticConventions.GEN_AI_RESPONSE_MODEL, SemanticConventions.responseModel(responseModel));
    }

    private static Attributes withError(Attributes attributes, Observation.Context context) {
        return attributes.with(SemanticConventions.ERROR_TYPE, SemanticConventions.errorType(context.getError()));
    }

    private static String requestModel(ChatModelObservationContext context) {
        ChatOptions options = context.getRequest() == null ? null : context.getRequest().getOptions();
        return options == null ? null : options.getModel();
    }

    private static String responseModel(ChatResponse response) {
        return response == null || response.getMetadata() == null ? null : response.getMetadata().getModel();
    }

    private static Usage usage(ChatResponse response) {
        return response == null || response.getMetadata() == null ? null : response.getMetadata().getUsage();
    }

    private static long tokens(Integer count) {
        return count == null ? 0 : count;
    }

    private static String value(Observation.Context context, String key) {
        KeyValue high = context.getHighCardinalityKeyValue(key);
        if (high != null && !KeyValue.NONE_VALUE.equals(high.getValue())) return high.getValue();
        KeyValue low = context.getLowCardinalityKeyValue(key);
        return low == null || KeyValue.NONE_VALUE.equals(low.getValue()) ? null : low.getValue();
    }

    private static void countAgentCall(Observation.Context context,
            Function<AgentCalls, AtomicInteger> counter) {
        ChatClientObservationContext agent = enclosingAgent(context);
        if (agent == null) return;
        AgentCalls calls = agent.get(AgentCalls.class);
        if (calls != null) counter.apply(calls).incrementAndGet();
    }

    private static ChatClientObservationContext enclosingAgent(Observation.ContextView context) {
        ObservationView parent = context.getParentObservation();
        while (parent != null) {
            Observation.ContextView view = parent.getContextView();
            if (view instanceof ChatClientObservationContext agent) return agent;
            parent = view.getParentObservation();
        }
        return null;
    }

    private record Started(long nanos) {}

    private record AgentCalls(AtomicInteger inference, AtomicInteger tools) {
        AgentCalls() {
            this(new AtomicInteger(), new AtomicInteger());
        }
    }
}

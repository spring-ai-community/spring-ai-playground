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
package org.springaicommunity.playground.service.mcp.client;

import io.micrometer.tracing.Link;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import io.modelcontextprotocol.client.transport.customizer.McpSyncHttpClientRequestCustomizer;
import io.modelcontextprotocol.common.McpTransportContext;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springaicommunity.playground.observability.semconv.SemanticConventions;
import reactor.core.publisher.Mono;

import java.net.http.HttpRequest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

@Component
public class McpTracePropagation {

    public static final String TRACEPARENT = "traceparent";
    static final String BAGGAGE = "baggage";
    static final String MCP_METHOD_NAME = SemanticConventions.MCP_METHOD_NAME;
    static final String GEN_AI_OPERATION_NAME = SemanticConventions.GEN_AI_OPERATION_NAME;
    static final String GEN_AI_TOOL_NAME = SemanticConventions.GEN_AI_TOOL_NAME;
    static final String ERROR_TYPE = SemanticConventions.ERROR_TYPE;
    static final String EXECUTE_TOOL_OPERATION = "execute_tool";
    private static final int TRACE_ID_PART = 1;
    private static final int TRACEPARENT_PARTS = 4;

    private final ObjectProvider<Tracer> tracerProvider;
    private final ObjectProvider<Propagator> propagatorProvider;

    public McpTracePropagation(ObjectProvider<Tracer> tracerProvider, ObjectProvider<Propagator> propagatorProvider) {
        this.tracerProvider = tracerProvider;
        this.propagatorProvider = propagatorProvider;
    }

    public Map<String, Object> snapshot() {
        Tracer tracer = this.tracerProvider.getIfAvailable();
        Propagator propagator = this.propagatorProvider.getIfAvailable();
        if (tracer == null || propagator == null) return Map.of();
        Span current = tracer.currentSpan();
        if (current == null) return Map.of();
        Map<String, Object> fields = new LinkedHashMap<>();
        propagator.inject(current.context(), fields, Map::put);
        return fields;
    }

    public Map<String, Object> requestMeta(boolean ownServer, Map<String, Object> callerMeta) {
        Map<String, Object> meta = new LinkedHashMap<>();
        snapshot().forEach((field, value) -> {
            if (forwarded(field, ownServer)) meta.put(field, value);
        });
        if (callerMeta != null) meta.putAll(callerMeta);
        return meta;
    }

    public McpSyncHttpClientRequestCustomizer headerCustomizer(boolean ownServer) {
        return (builder, method, endpoint, body, context) -> {
            for (String field : fields()) {
                if (forwarded(field, ownServer)) header(builder, context, field);
            }
        };
    }

    public Runnable inCurrentTrace(Runnable task) {
        Tracer tracer = this.tracerProvider.getIfAvailable();
        Span caller = tracer == null ? null : tracer.currentSpan();
        if (caller == null) return task;
        return () -> {
            try (Tracer.SpanInScope scope = tracer.withSpan(caller)) {
                task.run();
            }
        };
    }

    public <T> T inServerSpan(Map<String, Object> requestMeta, String method, String target,
            Function<T, String> errorTypeOf, Supplier<T> call) {
        Tracer tracer = this.tracerProvider.getIfAvailable();
        Propagator propagator = this.propagatorProvider.getIfAvailable();
        if (tracer == null || propagator == null) return call.get();
        Span server = startServerSpan(tracer, propagator, requestMeta, method, target);
        try (Tracer.SpanInScope scope = tracer.withSpan(server)) {
            T result = call.get();
            tagErrorType(server, errorTypeOf.apply(result));
            return result;
        } catch (RuntimeException e) {
            failed(server, e);
            throw e;
        } finally {
            server.end();
        }
    }

    public <T> Mono<T> inServerSpanAsync(Map<String, Object> requestMeta, String method, String target,
            Function<T, String> errorTypeOf, Supplier<Mono<T>> call) {
        return Mono.defer(() -> {
            Tracer tracer = this.tracerProvider.getIfAvailable();
            Propagator propagator = this.propagatorProvider.getIfAvailable();
            if (tracer == null || propagator == null) return call.get();
            Span server = startServerSpan(tracer, propagator, requestMeta, method, target);
            Mono<T> started;
            try (Tracer.SpanInScope scope = tracer.withSpan(server)) {
                started = call.get();
            } catch (RuntimeException e) {
                failed(server, e);
                server.end();
                throw e;
            }
            return started.doOnNext(result -> tagErrorType(server, errorTypeOf.apply(result)))
                    .doOnError(error -> failed(server, error))
                    .doFinally(signal -> server.end());
        });
    }

    private static Span startServerSpan(Tracer tracer, Propagator propagator, Map<String, Object> requestMeta,
            String method, String target) {
        Span ambient = tracer.currentSpan();
        Span.Builder builder;
        if (traceIdOf(requestMeta) != null) {
            builder = propagator.extract(requestMeta, McpTracePropagation::textValue);
            if (ambient != null) builder.addLink(new Link(ambient.context()));
        } else {
            builder = ambient == null ? tracer.spanBuilder().setNoParent()
                    : tracer.spanBuilder().setParent(ambient.context());
        }
        return builder.name(method + " " + target).kind(Span.Kind.SERVER)
                .tag(MCP_METHOD_NAME, method)
                .tag(GEN_AI_OPERATION_NAME, EXECUTE_TOOL_OPERATION)
                .tag(GEN_AI_TOOL_NAME, target)
                .start();
    }

    private static void failed(Span server, Throwable error) {
        server.error(error);
        tagErrorType(server, error.getClass().getName());
    }

    private static void tagErrorType(Span server, String errorType) {
        if (errorType != null && !errorType.isBlank()) server.tag(ERROR_TYPE, errorType);
    }

    private static String traceIdOf(Map<String, Object> requestMeta) {
        String traceparent = textValue(requestMeta, TRACEPARENT);
        if (traceparent == null) return null;
        String[] parts = traceparent.trim().split("-");
        return parts.length == TRACEPARENT_PARTS ? parts[TRACE_ID_PART] : null;
    }

    private static String textValue(Map<String, Object> carrier, String key) {
        return carrier != null && carrier.get(key) instanceof String value && !value.isBlank() ? value : null;
    }

    private static boolean forwarded(String field, boolean ownServer) {
        return ownServer || !BAGGAGE.equalsIgnoreCase(field);
    }

    private List<String> fields() {
        Propagator propagator = this.propagatorProvider.getIfAvailable();
        return propagator == null ? List.of() : propagator.fields();
    }

    private static void header(HttpRequest.Builder builder, McpTransportContext context, String name) {
        if (context.get(name) instanceof String value && !value.isBlank()) builder.header(name, value);
    }
}

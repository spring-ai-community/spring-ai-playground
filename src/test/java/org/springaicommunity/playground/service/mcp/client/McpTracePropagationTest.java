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

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.otel.bridge.OtelCurrentTraceContext;
import io.micrometer.tracing.otel.bridge.OtelPropagator;
import io.micrometer.tracing.otel.bridge.OtelTracer;
import io.micrometer.tracing.propagation.Propagator;
import io.modelcontextprotocol.common.McpTransportContext;
import io.opentelemetry.api.baggage.Baggage;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.baggage.propagation.W3CBaggagePropagator;
import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.Scope;
import io.opentelemetry.context.propagation.ContextPropagators;
import io.opentelemetry.context.propagation.TextMapPropagator;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.common.CompletableResultCode;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import io.opentelemetry.sdk.trace.export.SpanExporter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.net.http.HttpRequest;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class McpTracePropagationTest {

    private static final URI ENDPOINT = URI.create("http://127.0.0.1/mcp");
    private static final String CALLER_TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";
    private static final String CALLER_SPAN_ID = "00f067aa0ba902b7";
    private static final String CALLER_TRACEPARENT = "00-" + CALLER_TRACE_ID + "-" + CALLER_SPAN_ID + "-01";

    private final List<SpanData> exported = new CopyOnWriteArrayList<>();
    private final OpenTelemetrySdk openTelemetry = OpenTelemetrySdk.builder()
            .setTracerProvider(SdkTracerProvider.builder()
                    .addSpanProcessor(SimpleSpanProcessor.create(new CollectingExporter(this.exported))).build())
            .setPropagators(ContextPropagators.create(TextMapPropagator.composite(
                    W3CTraceContextPropagator.getInstance(), W3CBaggagePropagator.getInstance())))
            .build();
    private final io.opentelemetry.api.trace.Tracer sdkTracer = this.openTelemetry.getTracer("test");
    private final Tracer tracer = new OtelTracer(this.sdkTracer, new OtelCurrentTraceContext(), event -> { });
    private final Propagator propagator = new OtelPropagator(this.openTelemetry.getPropagators(), this.sdkTracer);
    private final McpTracePropagation propagation = new McpTracePropagation(present(this.tracer),
            present(this.propagator));

    @Test
    void nothingIsPropagatedWithoutTracingOrWithoutACurrentSpan() {
        McpTracePropagation untraced = new McpTracePropagation(absent(), absent());

        assertThat(untraced.snapshot()).isEmpty();
        assertThat(untraced.requestMeta(true, Map.of("k", "v"))).containsExactly(Map.entry("k", "v"));
        assertThat(this.propagation.snapshot()).isEmpty();
        assertThat(headersAfter(untraced, true, McpTransportContext.EMPTY)).isEmpty();
    }

    @Test
    void theCurrentSpanIsCarriedAsW3cTraceparent() {
        Span span = this.tracer.nextSpan().name("caller").start();
        try (Tracer.SpanInScope scope = this.tracer.withSpan(span)) {
            assertThat(this.propagation.snapshot().get(McpTracePropagation.TRACEPARENT)).asString()
                    .startsWith("00-" + span.context().traceId() + "-" + span.context().spanId() + "-");
        } finally {
            span.end();
        }
    }

    @Test
    void baggageGoesToTheAppsOwnServerOnlyAndCallerMetaWinsOverTraceFields() {
        Span span = this.tracer.nextSpan().name("caller").start();
        try (Tracer.SpanInScope scope = this.tracer.withSpan(span);
                Scope baggage = Baggage.current().toBuilder().put("tenant", "acme").build().makeCurrent()) {
            Map<String, Object> own = this.propagation.requestMeta(true, null);
            Map<String, Object> external = this.propagation.requestMeta(false, Map.of("progressToken", "p1"));

            assertThat(own).containsKeys(McpTracePropagation.TRACEPARENT, McpTracePropagation.BAGGAGE);
            assertThat(external).containsKey(McpTracePropagation.TRACEPARENT)
                    .containsEntry("progressToken", "p1").doesNotContainKey(McpTracePropagation.BAGGAGE);
            assertThat(headersAfter(this.propagation, false, McpTransportContexts.of(own)))
                    .containsKey(McpTracePropagation.TRACEPARENT).doesNotContainKey(McpTracePropagation.BAGGAGE);
            assertThat(headersAfter(this.propagation, true, McpTransportContexts.of(own)))
                    .containsKeys(McpTracePropagation.TRACEPARENT, McpTracePropagation.BAGGAGE);
        } finally {
            span.end();
        }
    }

    @Test
    void onlyPropagatorFieldsAreReplayedAsHeaders() {
        Map<String, Object> context = new HashMap<>();
        context.put(McpTracePropagation.TRACEPARENT, CALLER_TRACEPARENT);
        context.put("X-Injected", "nope");

        assertThat(headersAfter(this.propagation, true, McpTransportContexts.of(context)))
                .containsOnlyKeys(McpTracePropagation.TRACEPARENT);
    }

    @Test
    void aWorkerThreadStartedThroughInCurrentTraceContinuesTheCallersTrace() throws InterruptedException {
        Span span = this.tracer.nextSpan().name("ui-request").start();
        AtomicReference<Object> seenOnWorker = new AtomicReference<>();
        Thread worker;
        try (Tracer.SpanInScope scope = this.tracer.withSpan(span)) {
            worker = Thread.ofVirtual().unstarted(this.propagation.inCurrentTrace(
                    () -> seenOnWorker.set(this.propagation.snapshot().get(McpTracePropagation.TRACEPARENT))));
        } finally {
            span.end();
        }
        worker.start();
        worker.join();

        assertThat(seenOnWorker.get()).asString()
                .startsWith("00-" + span.context().traceId() + "-" + span.context().spanId() + "-");
        assertThat(this.tracer.currentSpan()).isNull();
    }

    @Test
    void aCallCarryingTraceContextInMetaRunsAsAServerSpanOfThatTraceLinkedToTheHttpSpan() {
        Span ambient = this.tracer.nextSpan().name("http post /mcp").start();
        AtomicReference<Span> during = new AtomicReference<>();
        String result;
        try (Tracer.SpanInScope scope = this.tracer.withSpan(ambient)) {
            result = this.propagation.inServerSpan(Map.of(McpTracePropagation.TRACEPARENT, CALLER_TRACEPARENT),
                    "tools/call", "diffText", value -> null, () -> {
                        during.set(this.tracer.currentSpan());
                        return "ran";
                    });
        } finally {
            ambient.end();
        }

        SpanData server = serverSpan();
        assertThat(result).isEqualTo("ran");
        assertThat(during.get().context().spanId()).isEqualTo(server.getSpanId());
        assertThat(server.getName()).isEqualTo("tools/call diffText");
        assertThat(server.getKind()).isEqualTo(SpanKind.SERVER);
        assertThat(server.getTraceId()).isEqualTo(CALLER_TRACE_ID);
        assertThat(server.getParentSpanId()).isEqualTo(CALLER_SPAN_ID);
        assertThat(server.getLinks()).singleElement()
                .satisfies(link -> assertThat(link.getSpanContext().getSpanId())
                        .isEqualTo(ambient.context().spanId()));
        assertThat(server.getAttributes().get(AttributeKey.stringKey(McpTracePropagation.MCP_METHOD_NAME)))
                .isEqualTo("tools/call");
        assertThat(server.getAttributes().get(AttributeKey.stringKey(McpTracePropagation.GEN_AI_TOOL_NAME)))
                .isEqualTo("diffText");
        assertThat(server.getAttributes().get(AttributeKey.stringKey(McpTracePropagation.GEN_AI_OPERATION_NAME)))
                .isEqualTo(McpTracePropagation.EXECUTE_TOOL_OPERATION);
        assertThat(this.tracer.currentSpan()).isNull();
    }

    @Test
    void aCallInsideTheCallersHttpTraceStillGetsItsOwnServerSpan() {
        Span ambient = this.propagator.extract(Map.<String, Object>of(McpTracePropagation.TRACEPARENT,
                CALLER_TRACEPARENT), (carrier, key) -> (String) carrier.get(key)).name("http post /mcp").start();
        try (Tracer.SpanInScope scope = this.tracer.withSpan(ambient)) {
            this.propagation.inServerSpan(Map.of(McpTracePropagation.TRACEPARENT, CALLER_TRACEPARENT),
                    "tools/call", "diffText", value -> null, () -> null);
        } finally {
            ambient.end();
        }

        SpanData server = serverSpan();
        assertThat(server.getTraceId()).isEqualTo(CALLER_TRACE_ID);
        assertThat(server.getParentSpanId()).isEqualTo(CALLER_SPAN_ID);
        assertThat(server.getLinks()).singleElement()
                .satisfies(link -> assertThat(link.getSpanContext().getSpanId())
                        .isEqualTo(ambient.context().spanId()));
    }

    @Test
    void aCallWithoutMetaContextRunsAsAServerSpanUnderTheHttpSpan() {
        Span ambient = this.tracer.nextSpan().name("http post /mcp").start();
        try (Tracer.SpanInScope scope = this.tracer.withSpan(ambient)) {
            this.propagation.inServerSpan(null, "tools/call", "diffText", value -> null, () -> null);
        } finally {
            ambient.end();
        }

        SpanData server = serverSpan();
        assertThat(server.getTraceId()).isEqualTo(ambient.context().traceId());
        assertThat(server.getParentSpanId()).isEqualTo(ambient.context().spanId());
        assertThat(server.getLinks()).isEmpty();
    }

    @Test
    void anErrorResultAndAThrownCallAreTaggedWithTheirErrorType() {
        this.propagation.inServerSpan(null, "tools/call", "failing", value -> "tool_error", () -> "error result");
        assertThatThrownBy(() -> this.propagation.inServerSpan(null, "tools/call", "throwing", value -> null,
                () -> {
                    throw new IllegalStateException("boom");
                })).isInstanceOf(IllegalStateException.class);

        assertThat(this.exported).extracting(span -> span.getAttributes()
                        .get(AttributeKey.stringKey(McpTracePropagation.ERROR_TYPE)))
                .containsExactly("tool_error", IllegalStateException.class.getName());
        assertThat(this.exported.getLast().getStatus().getStatusCode()).isEqualTo(StatusCode.ERROR);
    }

    @Test
    void anAsyncCallRunsItsWorkInsideTheServerSpanAndEndsItWhenTheResultArrives() {
        AtomicReference<Span> during = new AtomicReference<>();

        Mono<String> call = this.propagation.inServerSpanAsync(
                Map.of(McpTracePropagation.TRACEPARENT, CALLER_TRACEPARENT), "tools/call", "diffText",
                value -> "tool_error", () -> {
                    during.set(this.tracer.currentSpan());
                    return Mono.just("error result");
                });
        assertThat(this.exported).isEmpty();

        assertThat(call.block()).isEqualTo("error result");
        SpanData server = serverSpan();
        assertThat(during.get().context().spanId()).isEqualTo(server.getSpanId());
        assertThat(server.getParentSpanId()).isEqualTo(CALLER_SPAN_ID);
        assertThat(server.getAttributes().get(AttributeKey.stringKey(McpTracePropagation.ERROR_TYPE)))
                .isEqualTo("tool_error");
        assertThat(this.tracer.currentSpan()).isNull();
    }

    @Test
    void aMalformedTraceparentFallsBackToTheAmbientParent() {
        Span ambient = this.tracer.nextSpan().name("http post /mcp").start();
        try (Tracer.SpanInScope scope = this.tracer.withSpan(ambient)) {
            this.propagation.inServerSpan(Map.of(McpTracePropagation.TRACEPARENT, "00-" + CALLER_TRACE_ID + "-01"),
                    "tools/call", "diffText", value -> null, () -> null);
        } finally {
            ambient.end();
        }

        SpanData server = serverSpan();
        assertThat(server.getTraceId()).isEqualTo(ambient.context().traceId());
        assertThat(server.getParentSpanId()).isEqualTo(ambient.context().spanId());
        assertThat(server.getLinks()).isEmpty();
    }

    @Test
    void anAsyncErrorSignalMarksTheServerSpanFailedWithItsErrorType() {
        Mono<String> call = this.propagation.inServerSpanAsync(null, "tools/call", "failing", value -> null,
                () -> Mono.error(new IllegalArgumentException("bad input")));

        assertThatThrownBy(call::block).isInstanceOf(IllegalArgumentException.class);
        SpanData server = serverSpan();
        assertThat(server.getStatus().getStatusCode()).isEqualTo(StatusCode.ERROR);
        assertThat(server.getAttributes().get(AttributeKey.stringKey(McpTracePropagation.ERROR_TYPE)))
                .isEqualTo(IllegalArgumentException.class.getName());
    }

    @Test
    void anAsyncSupplierThatThrowsEndsTheServerSpanAsFailed() {
        Mono<String> call = this.propagation.inServerSpanAsync(null, "tools/call", "throwing", value -> null,
                () -> {
                    throw new IllegalStateException("boom");
                });

        assertThatThrownBy(call::block).isInstanceOf(IllegalStateException.class);
        SpanData server = serverSpan();
        assertThat(server.getStatus().getStatusCode()).isEqualTo(StatusCode.ERROR);
        assertThat(server.getAttributes().get(AttributeKey.stringKey(McpTracePropagation.ERROR_TYPE)))
                .isEqualTo(IllegalStateException.class.getName());
        assertThat(this.tracer.currentSpan()).isNull();
    }

    @Test
    void noHeaderIsReplayedWithoutAPropagator() {
        McpTracePropagation withoutPropagator = new McpTracePropagation(present(this.tracer), absent());

        assertThat(headersAfter(withoutPropagator, true, McpTransportContexts.of(
                Map.<String, Object>of(McpTracePropagation.TRACEPARENT, CALLER_TRACEPARENT)))).isEmpty();
    }

    private SpanData serverSpan() {
        return this.exported.stream().filter(span -> span.getKind() == SpanKind.SERVER).reduce((first, second) -> {
            throw new AssertionError("more than one server span: " + this.exported);
        }).orElseThrow();
    }

    private static Map<String, List<String>> headersAfter(McpTracePropagation propagation, boolean ownServer,
            McpTransportContext context) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(ENDPOINT);
        propagation.headerCustomizer(ownServer).customize(builder, "POST", ENDPOINT, "{}", context);
        return builder.build().headers().map();
    }

    private record CollectingExporter(List<SpanData> spans) implements SpanExporter {

        @Override
        public CompletableResultCode export(Collection<SpanData> batch) {
            this.spans.addAll(batch);
            return CompletableResultCode.ofSuccess();
        }

        @Override
        public CompletableResultCode flush() {
            return CompletableResultCode.ofSuccess();
        }

        @Override
        public CompletableResultCode shutdown() {
            return CompletableResultCode.ofSuccess();
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> ObjectProvider<T> present(T bean) {
        ObjectProvider<T> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(bean);
        return provider;
    }

    @SuppressWarnings("unchecked")
    private static <T> ObjectProvider<T> absent() {
        return mock(ObjectProvider.class);
    }
}

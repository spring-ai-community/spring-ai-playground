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

import com.sun.net.httpserver.HttpServer;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.tracing.Tracer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(properties = { "vaadin.productionMode=true",
        "spring.ai.playground.user-home=${java.io.tmpdir}/saip-otlp-export-test" })
@DirtiesContext
class OtlpExportIntegrationTest {

    private static final Queue<String> receivedPaths = new ConcurrentLinkedQueue<>();
    private static final Map<String, StringBuilder> receivedBodies = new ConcurrentHashMap<>();
    private static HttpServer collector;

    @Autowired
    private ObservationRegistry observationRegistry;

    @Autowired
    private Tracer tracer;

    @Autowired
    private ObservabilityRingBuffer ringBuffer;

    @DynamicPropertySource
    static void pointEveryOtlpExporterAtTheFakeCollector(DynamicPropertyRegistry registry) throws IOException {
        collector = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        collector.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            receivedPaths.add(path);
            receivedBodies.computeIfAbsent(path, ignored -> new StringBuilder())
                    .append(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.ISO_8859_1));
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        collector.start();
        String baseUrl = "http://127.0.0.1:" + collector.getAddress().getPort();
        registry.add("management.tracing.sampling.probability", () -> "1.0");
        registry.add("management.opentelemetry.tracing.export.otlp.endpoint", () -> baseUrl + "/v1/traces");
        registry.add("management.opentelemetry.tracing.export.schedule-delay", () -> "100ms");
        registry.add("management.otlp.metrics.export.enabled", () -> "true");
        registry.add("management.otlp.metrics.export.url", () -> baseUrl + "/v1/metrics");
        registry.add("management.otlp.metrics.export.step", () -> "1s");
        registry.add("management.opentelemetry.logging.export.otlp.endpoint", () -> baseUrl + "/v1/logs");
    }

    @AfterAll
    static void stopCollector() {
        if (collector != null) collector.stop(0);
    }

    @Test
    void exportsTracesMetricsAndLogsToTheConfiguredCollector() {
        observeChatTurn();
        LoggerFactory.getLogger(getClass()).info("otlp export probe");

        await().atMost(Duration.ofSeconds(30))
                .until(() -> receivedPaths.containsAll(List.of("/v1/traces", "/v1/metrics", "/v1/logs")));
    }

    @Test
    void everyExportedSignalCarriesTheSourceIdentityAsResourceAttributes() {
        observeChatTurn();
        LoggerFactory.getLogger(getClass()).info("otlp source probe");

        await().atMost(Duration.ofSeconds(30))
                .until(() -> receivedPaths.containsAll(List.of("/v1/traces", "/v1/metrics", "/v1/logs")));
        for (String path : List.of("/v1/traces", "/v1/metrics", "/v1/logs")) {
            assertThat(receivedBodies.get(path).toString()).as(path)
                    .contains("service.name").contains("spring-ai-playground-test")
                    .contains("service.namespace").contains("saip.source.kind").contains("local")
                    .contains("service.instance.id").doesNotContain("deployment.environment.name");
        }
    }

    @Test
    void dashboardTraceCarriesTheExportedTraceId() {
        String exportedTraceId = observeChatTurn();

        assertThat(exportedTraceId).matches("[0-9a-f]{32}");
        Optional<TraceRecord> recorded = ringBuffer.snapshot().stream()
                .filter(trace -> exportedTraceId.equals(trace.traceId()))
                .findFirst();
        assertThat(recorded).isPresent();
        List<SpanRecord> spans = recorded.get().spans();
        assertThat(spans).hasSize(2);
        assertThat(spans).extracting(SpanRecord::spanId).doesNotHaveDuplicates();
        assertThat(spans).extracting(SpanRecord::spanId).allMatch(spanId -> spanId.matches("[0-9a-f]{16}"));
        SpanRecord root = spanNamed(spans, "spring.ai.chat.client");
        SpanRecord child = spanNamed(spans, "gen_ai.client.operation");
        assertThat(child.parentSpanId()).isEqualTo(root.spanId());
    }

    private static SpanRecord spanNamed(List<SpanRecord> spans, String name) {
        return spans.stream().filter(span -> name.equals(span.name())).findFirst().orElseThrow();
    }

    private String observeChatTurn() {
        AtomicReference<String> traceId = new AtomicReference<>();
        Observation.createNotStarted("spring.ai.chat.client", observationRegistry).observe(() -> {
            traceId.set(tracer.currentSpan().context().traceId());
            Observation.createNotStarted("gen_ai.client.operation", observationRegistry).observe(() -> { });
        });
        return traceId.get();
    }
}

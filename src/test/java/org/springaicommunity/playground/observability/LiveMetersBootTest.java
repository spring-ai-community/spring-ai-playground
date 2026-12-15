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

import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.composite.CompositeMeterRegistry;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema.Implementation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springaicommunity.playground.observability.semconv.SemanticConventions;
import org.springaicommunity.playground.observability.semconv.SpringObservationNames;
import org.springaicommunity.playground.observability.system.SystemMetricsSnapshot;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.McpServerInfoService;
import org.springaicommunity.playground.service.mcp.McpServerInfoService.McpServerRegistration;
import org.springaicommunity.playground.service.mcp.client.McpClientService;
import org.springaicommunity.playground.service.mcp.client.McpTransportType;
import org.springaicommunity.playground.service.mcp.client.TestStdioMcpServer;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.observation.ChatModelObservationContext;
import org.springframework.ai.chat.observation.ChatModelObservationDocumentation;
import org.springframework.ai.chat.observation.DefaultChatModelObservationConvention;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingOptions;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.embedding.EmbeddingResponseMetadata;
import org.springframework.ai.embedding.observation.DefaultEmbeddingModelObservationConvention;
import org.springframework.ai.embedding.observation.EmbeddingModelObservationContext;
import org.springframework.ai.embedding.observation.EmbeddingModelObservationDocumentation;
import org.springframework.ai.tool.definition.DefaultToolDefinition;
import org.springframework.ai.tool.observation.DefaultToolCallingObservationConvention;
import org.springframework.ai.tool.observation.ToolCallingObservationContext;
import org.springframework.ai.tool.observation.ToolCallingObservationDocumentation;
import org.springframework.ai.vectorstore.observation.DefaultVectorStoreObservationConvention;
import org.springframework.ai.vectorstore.observation.VectorStoreObservationContext;
import org.springframework.ai.vectorstore.observation.VectorStoreObservationDocumentation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatusCode;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.address=127.0.0.1",
        "vaadin.productionMode=true",
        "management.otlp.metrics.export.enabled=true",
        "management.otlp.metrics.export.url=http://127.0.0.1:9/v1/metrics",
        "management.otlp.metrics.export.step=1h"})
class LiveMetersBootTest {

    private static final String UPSTREAM = "live-upstream";

    private static final long THREAD_DRIFT = 5L;

    @TempDir
    static Path homeDir;

    @DynamicPropertySource
    static void isolatedHome(DynamicPropertyRegistry registry) {
        registry.add("spring.ai.playground.user-home", () -> homeDir.toString());
    }

    @LocalServerPort
    private int port;

    @Autowired
    private MeterRegistry meterRegistry;

    @Autowired
    private ObservationRegistry observationRegistry;

    @Autowired
    private SystemMetricsSnapshot systemMetrics;

    @Autowired
    private RestClient.Builder restClientBuilder;

    @Autowired
    private McpServerInfoService serverInfoService;

    @Autowired
    private McpClientService clientService;

    private Set<String> meterNames() {
        Set<String> names = new TreeSet<>();
        for (Meter meter : this.meterRegistry.getMeters()) {
            names.add(meter.getId().getName());
        }
        return names;
    }

    @Test
    void jvmMetersFillTheHostRuntimeSnapshot() {
        System.gc();
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(
                this.systemMetrics.capture().gcPauseCount).as("gc count by collector").isNotEmpty());

        SystemMetricsSnapshot.Snapshot snapshot = this.systemMetrics.capture();

        assertThat(snapshot.jvmHeapUsedBytes).as("heap used").isPositive();
        assertThat(snapshot.jvmHeapMaxBytes).as("heap max").isPositive();
        assertThat(snapshot.jvmHeapCommittedBytes).as("heap committed").isPositive();
        assertThat(snapshot.jvmNonHeapUsedBytes).as("non-heap used").isPositive();
        assertThat(snapshot.jvmHeapPoolUsed).as("heap pools").isNotEmpty();
        assertThat(snapshot.jvmThreadsLive).as("live threads").isPositive();
        assertThat(snapshot.jvmThreadsDaemon).as("daemon threads").isPositive()
                .isLessThanOrEqualTo(snapshot.jvmThreadsLive + THREAD_DRIFT);
        assertThat(snapshot.jvmThreadsByState).as("threads by state").containsKey("runnable")
                .allSatisfy((state, count) -> assertThat(count).as(state).isNotNegative());
        assertThat(snapshot.jvmThreadsByState.get("runnable")).as("runnable threads").isPositive();
        assertThat(snapshot.gcPauseCount).as("gc count by collector, %s", meterNames()).isNotEmpty();
        assertThat(snapshot.jvmClassesLoaded).as("classes loaded").isPositive();
        assertThat(snapshot.processCpuTimeNs).as("process cpu time").isPositive();
        assertThat(snapshot.systemCpuCount).as("cpu count").isPositive();
        assertThat(snapshot.diskTotalBytes).as("disk total").isPositive();
        assertThat(snapshot.diskFreeBytes).as("disk free").isPositive();
        assertThat(meterNames()).as("renamed meters the Host tab reads").contains(
                SemanticConventions.JVM_SYSTEM_CPU_UTILIZATION, SemanticConventions.JVM_SYSTEM_CPU_LOAD_1M);
    }

    @Test
    void theAppReadsTheSameNamesItExports() {
        assertThat(this.meterRegistry).as("Prometheus and OTLP share one composite")
                .isInstanceOf(CompositeMeterRegistry.class);
        assertThat(meterNames()).doesNotContain("disk.free", "disk.total", "system.cpu.usage",
                "system.load.average.1m", "jvm.gc.pause", "http.client.requests");
    }

    @Test
    void httpServerAndClientMetersFillTheWebApplicationSnapshot() {
        RestClient client = this.restClientBuilder.baseUrl("http://127.0.0.1:" + this.port).build();
        client.get().uri("/actuator/health").retrieve().toBodilessEntity();
        HttpStatusCode refused = client.delete().uri("/mcp").retrieve()
                .onStatus(HttpStatusCode::isError, (request, response) -> { })
                .toBodilessEntity().getStatusCode();
        assertThat(refused.is4xxClientError()).as("session delete without a session: %s", refused).isTrue();

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(
                this.systemMetrics.capture().httpRequestsByStatus.keySet()).anyMatch(key -> key.endsWith("_ERROR)")));
        SystemMetricsSnapshot.Snapshot snapshot = this.systemMetrics.capture();

        assertThat(snapshot.httpRequestsTotal).as("http requests, %s", meterNames()).isGreaterThanOrEqualTo(2);
        assertThat(snapshot.httpRequestsByStatus).as("requests by status").containsKey("200 (SUCCESS)");
        assertThat(snapshot.httpClientByHost).as("outbound calls by host, %s", meterNames()).containsKey("127.0.0.1");
        assertThat(snapshot.httpClientByHost.get("127.0.0.1").count).isGreaterThanOrEqualTo(2);
        assertThat(meterNames()).as("in-flight timers the Web Application tab reads").contains(
                SemanticConventions.HTTP_SERVER_REQUEST_DURATION + ".active",
                SemanticConventions.HTTP_CLIENT_REQUEST_DURATION + ".active");
    }

    @Test
    void runningOperationsAreCountedAsActive() {
        Observation chat = chatObservation("active-model");
        Observation vector = vectorObservation();
        chat.start();
        vector.start();
        try {
            SystemMetricsSnapshot.Snapshot snapshot = this.systemMetrics.capture();
            assertThat(snapshot.activeChatModel).as("running chat model calls, %s", meterNames()).isEqualTo(1);
            assertThat(snapshot.activeVector).as("running vector queries").isEqualTo(1);
            assertThat(meterNames()).as("in-flight timers stay out of the export").doesNotContain(
                    SpringObservationNames.MODEL_OPERATION_ACTIVE, SpringObservationNames.VECTOR_STORE_OPERATION_ACTIVE,
                    SpringObservationNames.CHAT_CLIENT_ACTIVE, SpringObservationNames.TOOL_ACTIVE,
                    SpringObservationNames.ADVISOR_ACTIVE, SpringObservationNames.ADVISOR);
        } finally {
            vector.stop();
            chat.stop();
        }
        assertThat(this.systemMetrics.capture().activeChatModel).isZero();
        assertThat(this.systemMetrics.capture().activeVector).isZero();
    }

    @Test
    void aiObservationsAreRecordedUnderTheOpenTelemetryNames() {
        Observation chat = chatObservation("boot-model");
        chat.start();
        ((ChatModelObservationContext) chat.getContext()).setResponse(new ChatResponse(
                List.of(new Generation(new AssistantMessage("ok"))),
                ChatResponseMetadata.builder().model("boot-model").usage(new DefaultUsage(12, 34)).build()));
        chat.stop();

        EmbeddingModelObservationContext embeddingContext = EmbeddingModelObservationContext.builder()
                .embeddingRequest(new EmbeddingRequest(List.of("text"),
                        EmbeddingOptions.builder().model("boot-embedding").build()))
                .provider("ollama")
                .build();
        Observation embedding = EmbeddingModelObservationDocumentation.EMBEDDING_MODEL_OPERATION.observation(null,
                new DefaultEmbeddingModelObservationConvention(), () -> embeddingContext, this.observationRegistry);
        embedding.start();
        embeddingContext.setResponse(new EmbeddingResponse(List.of(new Embedding(new float[] {1f}, 0)),
                new EmbeddingResponseMetadata("boot-embedding", new DefaultUsage(5, 0))));
        embedding.stop();

        ToolCallingObservationContext toolContext = ToolCallingObservationContext.builder()
                .toolDefinition(DefaultToolDefinition.builder().name("bootTool").description("")
                        .inputSchema("{\"type\":\"object\"}").build())
                .toolCallArguments("{}")
                .build();
        ToolCallingObservationDocumentation.TOOL_CALL.observation(null, new DefaultToolCallingObservationConvention(),
                () -> toolContext, this.observationRegistry).observe(() -> { });

        vectorObservation().observe(() -> { });

        assertThat(this.meterRegistry.find(SemanticConventions.GEN_AI_INFERENCE_DURATION)
                .tag(SemanticConventions.GEN_AI_REQUEST_MODEL, "boot-model")
                .tag(SemanticConventions.GEN_AI_RESPONSE_MODEL, "boot-model").timer())
                .as("inference duration, %s", meterNames()).isNotNull();
        assertThat(this.meterRegistry.find(SemanticConventions.GEN_AI_INPUT_TOKENS)
                .tag(SemanticConventions.GEN_AI_REQUEST_MODEL, "boot-model").counter().count()).isEqualTo(12.0);
        assertThat(this.meterRegistry.find(SemanticConventions.GEN_AI_OUTPUT_TOKENS)
                .tag(SemanticConventions.GEN_AI_REQUEST_MODEL, "boot-model").counter().count()).isEqualTo(34.0);
        assertThat(this.meterRegistry.find(SemanticConventions.GEN_AI_EXECUTE_TOOL_DURATION)
                .tag(SemanticConventions.GEN_AI_TOOL_NAME, "bootTool").timer()).isNotNull();
        assertThat(this.meterRegistry.find(SemanticConventions.DB_CLIENT_OPERATION_DURATION)
                .tag(SemanticConventions.DB_COLLECTION_NAME, "boot-collection").timer()).isNotNull();
        assertThat(meterNames()).doesNotContain("gen_ai.client.operation", "gen_ai.client.token.usage",
                "spring.ai.tool", "db.vector.client.operation");

        SystemMetricsSnapshot.Snapshot snapshot = this.systemMetrics.capture();
        assertThat(snapshot.genAiEmbeddingDuration.count).as("embedding timer on the AI Models tab").isPositive();
    }

    @Test
    void mcpTrafficFillsTheMcpSnapshot() throws Exception {
        String javaBin = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String connection = new ObjectMapper().writeValueAsString(Map.of("command", javaBin,
                "args", List.of("-cp", System.getProperty("java.class.path"), TestStdioMcpServer.class.getName())));
        McpServerInfo upstream = this.serverInfoService.saveAndConnect(new McpServerRegistration(null, null,
                McpTransportType.STDIO, UPSTREAM, "live meters upstream", null, null, connection));
        McpSyncClient client = McpClient.sync(HttpClientStreamableHttpTransport
                        .builder("http://127.0.0.1:" + this.port).endpoint("/mcp").build())
                .clientInfo(new Implementation("live-meters-client", "1.0"))
                .build();
        try {
            client.initialize();
            client.listTools();
            assertThat(this.clientService.getToolListAsOpt(upstream)).isPresent();

            SystemMetricsSnapshot.Snapshot snapshot = this.systemMetrics.capture();

            assertThat(snapshot.mcpLifecycleByServer.keySet()).as("connections by server, %s", meterNames())
                    .anyMatch(key -> key.contains(UPSTREAM));
            assertThat(snapshot.mcpLifecycleByOutcome).as("connections by outcome").isNotEmpty();
            assertThat(snapshot.mcpPrimitiveCountByServer).as("upstream calls by server, %s", meterNames())
                    .containsKey(UPSTREAM);
            assertThat(snapshot.mcpPrimitiveCountByKind).as("upstream calls by method").containsKey("tools/list");
        } finally {
            client.close();
            this.serverInfoService.findByServerName(UPSTREAM)
                    .ifPresent(info -> this.serverInfoService.delete(UPSTREAM));
        }
    }

    private Observation chatObservation(String model) {
        ChatModelObservationContext context = ChatModelObservationContext.builder()
                .prompt(new Prompt("hello", ChatOptions.builder().model(model).build()))
                .provider("ollama")
                .build();
        return ChatModelObservationDocumentation.CHAT_MODEL_OPERATION.observation(null,
                new DefaultChatModelObservationConvention(), () -> context, this.observationRegistry);
    }

    private Observation vectorObservation() {
        VectorStoreObservationContext context = VectorStoreObservationContext
                .builder("simple", VectorStoreObservationContext.Operation.QUERY)
                .collectionName("boot-collection")
                .build();
        return VectorStoreObservationDocumentation.AI_VECTOR_STORE.observation(null,
                new DefaultVectorStoreObservationConvention(), () -> context, this.observationRegistry);
    }

}

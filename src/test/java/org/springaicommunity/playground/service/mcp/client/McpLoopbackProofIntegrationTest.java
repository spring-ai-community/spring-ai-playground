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
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.McpServerInfoService;
import org.springframework.ai.mcp.client.common.autoconfigure.properties.McpStreamableHttpClientProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = { "server.address=127.0.0.1", "vaadin.productionMode=true", "spring.ai.model.chat=none",
                "spring.ai.model.embedding=none" })
@Import(McpLoopbackProofIntegrationTest.VerdictFixture.class)
class McpLoopbackProofIntegrationTest {

    private static final String VERDICT_URI = "test://loopback/verdict";
    private static final String FORGED_PROOF = "0".repeat(64);
    private static final String VERDICT_TOOL = "loopback_verdict";

    @TestConfiguration(proxyBeanMethods = false)
    static class VerdictFixture {

        @Bean
        List<McpServerFeatures.SyncResourceSpecification> loopbackVerdictResource(
                ObjectProvider<McpClientService> mcpClientService) {
            McpSchema.Resource resource = McpSchema.Resource.builder().uri(VERDICT_URI).name("loopback-verdict")
                    .mimeType("text/plain").build();
            return List.of(new McpServerFeatures.SyncResourceSpecification(resource,
                    (exchange, request) -> new McpSchema.ReadResourceResult(List.of(new McpSchema.TextResourceContents(
                            VERDICT_URI, "text/plain",
                            String.valueOf(mcpClientService.getObject().isSelfLoopbackCall()))))));
        }
    }

    @LocalServerPort
    private int port;

    @Autowired
    private McpClientService mcpClientService;

    @Autowired
    private McpServerInfoService mcpServerInfoService;

    @Autowired
    private Tracer tracer;

    @Autowired
    private McpSyncServer mcpSyncServer;

    private McpServerInfo started;

    @AfterEach
    void stopClient() {
        if (this.started != null) this.mcpClientService.stopMcpClient(this.started);
    }

    @Test
    void theAppsOwnClientOfItsBuiltInServerIsTheLoopback() {
        McpServerInfo builtIn = this.mcpServerInfoService.getDefaultMcpServerInfo();
        this.started = builtIn;
        this.mcpClientService.startMcpClient(builtIn);

        assertThat(verdictSeenBy(builtIn)).isEqualTo("true");
        assertThat(this.mcpClientService.clientInfoFor(builtIn).name()).doesNotContain("#");
    }

    @Test
    void anotherRegistrationOfTheSameEndpointIsNotTheLoopback() throws Exception {
        McpServerInfo sameEndpoint = McpLoopbackClientTestSupport.newServerInfo(McpTransportType.STREAMABLE_HTTP,
                "same-endpoint-other-name",
                new McpStreamableHttpClientProperties.ConnectionParameters(baseUrl(), null));
        this.started = sameEndpoint;
        this.mcpClientService.startMcpClient(sameEndpoint);

        assertThat(verdictSeenBy(sameEndpoint)).isEqualTo("false");
    }

    @Test
    void aClientForgingTheNameAndAProofHeaderIsNotTheLoopback() {
        McpServerInfo builtIn = this.mcpServerInfoService.getDefaultMcpServerInfo();
        HttpClientStreamableHttpTransport transport = HttpClientStreamableHttpTransport.builder(baseUrl())
                .httpRequestCustomizer((builder, method, endpoint, body, context) ->
                        builder.header(McpLoopbackProof.HEADER, FORGED_PROOF))
                .build();
        try (McpSyncClient forged = McpClient.sync(transport)
                .clientInfo(this.mcpClientService.clientInfoFor(builtIn)).build()) {
            forged.initialize();

            McpSchema.ReadResourceResult result = forged.readResource(new McpSchema.ReadResourceRequest(VERDICT_URI));

            assertThat(textOf(result)).isEqualTo("false");
        }
    }

    @Test
    void aOneOffToolCallToTheBuiltInServerIsNotTheLoopbackAndCarriesTheCallersTrace() {
        McpSchema.Tool tool = McpSchema.Tool.builder().name(VERDICT_TOOL)
                .inputSchema(new McpSchema.JsonSchema("object", Map.of(), List.of(), null, null, null)).build();
        this.mcpSyncServer.addTool(McpServerFeatures.SyncToolSpecification.builder().tool(tool)
                .callHandler((exchange, request) -> McpSchema.CallToolResult.builder()
                        .addTextContent(this.mcpClientService.isSelfLoopbackCall() + " "
                                + request.meta().get(McpTracePropagation.TRACEPARENT))
                        .build())
                .build());
        McpServerInfo builtIn = this.mcpServerInfoService.getDefaultMcpServerInfo();
        Span caller = this.tracer.nextSpan().name("caller").start();
        McpSchema.CallToolResult result;
        try (Tracer.SpanInScope scope = this.tracer.withSpan(caller)) {
            result = this.mcpClientService.callToolOnce(builtIn, VERDICT_TOOL, Map.of());
        } finally {
            caller.end();
            this.mcpSyncServer.removeTool(VERDICT_TOOL);
        }

        assertThat(((McpSchema.TextContent) result.content().getFirst()).text())
                .startsWith("false 00-" + caller.context().traceId() + "-" + caller.context().spanId() + "-");
    }

    private String verdictSeenBy(McpServerInfo serverInfo) {
        return textOf(this.mcpClientService.readResourceAsOpt(serverInfo, VERDICT_URI).orElseThrow());
    }

    private static String textOf(McpSchema.ReadResourceResult result) {
        return ((McpSchema.TextResourceContents) result.contents().getFirst()).text();
    }

    private String baseUrl() {
        return "http://127.0.0.1:" + this.port;
    }
}

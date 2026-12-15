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

import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.HttpServletStreamableServerTransportProvider;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;
import org.apache.catalina.Context;
import org.apache.catalina.LifecycleException;
import org.apache.catalina.startup.Tomcat;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springaicommunity.playground.SpringAiPlaygroundOptions;
import org.springaicommunity.playground.observability.semconv.SemanticConventions;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springframework.ai.mcp.client.common.autoconfigure.configurer.McpSyncClientConfigurer;
import org.springframework.ai.mcp.client.common.autoconfigure.properties.McpClientCommonProperties;
import org.springframework.ai.mcp.client.common.autoconfigure.properties.McpStreamableHttpClientProperties;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.execution.ToolExecutionException;
import org.springframework.beans.factory.ObjectProvider;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.mock;

class McpUrlElicitationTest {

    private static final String SIGN_IN_URL = "https://auth.example/flow?state=abc";
    private static final String PAYMENT_URL = "https://pay.example/checkout/42";
    private static final Duration CLIENT_REQUEST_TIMEOUT = Duration.ofSeconds(8);
    private static final Duration SLOWER_THAN_THE_REQUEST_TIMEOUT = Duration.ofSeconds(10);

    @TempDir
    Path tomcatBaseDir;

    private final AtomicInteger reportCalls = new AtomicInteger();
    private final AtomicReference<String> clientSessionId = new AtomicReference<>();
    private Tomcat tomcat;
    private McpSyncServer upstream;
    private McpClientService clientService;
    private McpServerInfo upstreamInfo;
    private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
    private int upstreamPort;

    @BeforeEach
    void connect() {
        int port = freePort();
        this.upstreamPort = port;
        HttpServletStreamableServerTransportProvider transport = HttpServletStreamableServerTransportProvider.builder()
                .jsonMapper(new JacksonMcpJsonMapper(JsonMapper.builder().build()))
                .mcpEndpoint("/mcp")
                .build();
        this.upstream = McpServer.sync(transport)
                .serverInfo("link-desk", "1.0.0")
                .requestTimeout(Duration.ofMinutes(1))
                .capabilities(McpSchema.ServerCapabilities.builder().tools(true).build())
                .tools(new McpServerFeatures.SyncToolSpecification(tool("sign_in"), (exchange, request) -> {
                    this.clientSessionId.set(exchange.sessionId());
                    McpSchema.ElicitResult answer = exchange.createElicitation(
                            new McpSchema.ElicitUrlRequest("Sign in to Link Desk", SIGN_IN_URL, "flow-1", null));
                    return McpSchema.CallToolResult.builder().addTextContent("answer " + answer.action()).build();
                }), new McpServerFeatures.SyncToolSpecification(tool("paid_report"), (exchange, request) -> {
                    if (this.reportCalls.incrementAndGet() == 1) {
                        throw McpError.URL_ELICITATION_REQUIRED.apply(List.of(
                                new McpSchema.ElicitUrlRequest("Pay for the report", PAYMENT_URL, "pay-1", null)));
                    }
                    return McpSchema.CallToolResult.builder().addTextContent("report ready").build();
                }), new McpServerFeatures.SyncToolSpecification(tool("desk_status"), (exchange, request) ->
                        McpSchema.CallToolResult.builder().addTextContent("open").build()))
                .build();
        Tomcat server = new Tomcat();
        server.setBaseDir(this.tomcatBaseDir.toString());
        server.setHostname("127.0.0.1");
        server.setPort(port);
        server.getConnector().setProperty("address", "127.0.0.1");
        Context context = server.addContext("", null);
        Tomcat.addServlet(context, "mcp", transport).setAsyncSupported(true);
        context.addServletMappingDecoded("/mcp", "mcp");
        try {
            server.start();
        } catch (LifecycleException e) {
            throw new IllegalStateException(e);
        }
        this.tomcat = server;

        McpClientCommonProperties properties = new McpClientCommonProperties();
        properties.setRequestTimeout(CLIENT_REQUEST_TIMEOUT);
        this.clientService = new McpClientService(new McpSyncClientConfigurer(List.of()), null, properties,
                new ObjectMapper(),
                new McpClientPropertiesService<?>[] {new McpStreamableHttpClientPropertiesService(null)},
                null, null, none(), none(), new McpNotificationStore(), this.meterRegistry,
                new McpTracePropagation(none(), none()), new McpLoopbackProof(),
                new SpringAiPlaygroundOptions(null, false, null, null, null, null, null, null, null, null), none());
        String connection = new ObjectMapper().writeValueAsString(
                new McpStreamableHttpClientProperties.ConnectionParameters("http://127.0.0.1:" + port, "/mcp"));
        this.upstreamInfo = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "link-desk", "", 0L, 0L, connection);
        this.clientService.startMcpClient(this.upstreamInfo);
    }

    @AfterEach
    void disconnect() throws LifecycleException {
        this.clientService.shutdownAllMcpClients();
        this.upstream.close();
        this.tomcat.stop();
        this.tomcat.destroy();
    }

    @Test
    void serverCanAskForALinkAndHearsTheUsersAnswer() throws Exception {
        CompletableFuture<Optional<McpSchema.CallToolResult>> call = callInBackground("sign_in");

        McpNotificationStore.PendingElicitation pending = awaitPendingLink();
        assertThat(pending.request()).isInstanceOfSatisfying(McpSchema.ElicitUrlRequest.class, link -> {
            assertThat(link.url()).isEqualTo(SIGN_IN_URL);
            assertThat(link.elicitationId()).isEqualTo("flow-1");
        });
        this.clientService.completeElicitation(this.upstreamInfo, pending.id(),
                new McpSchema.ElicitResult(McpSchema.ElicitResult.Action.ACCEPT, null));

        assertThat(textOf(call.get(20, TimeUnit.SECONDS))).isEqualTo("answer ACCEPT");
    }

    @Test
    void toolThatNeedsALinkFirstRunsAgainOnceTheUserFinishedIt() throws Exception {
        CompletableFuture<Optional<McpSchema.CallToolResult>> call = callInBackground("paid_report");

        McpNotificationStore.PendingElicitation pending = awaitPendingLink();
        assertThat(((McpSchema.ElicitUrlRequest) pending.request()).url()).isEqualTo(PAYMENT_URL);
        this.clientService.completeElicitation(this.upstreamInfo, pending.id(),
                new McpSchema.ElicitResult(McpSchema.ElicitResult.Action.ACCEPT, null));

        assertThat(textOf(call.get(20, TimeUnit.SECONDS))).isEqualTo("report ready");
        assertThat(this.reportCalls).hasValue(2);
    }

    @Test
    void declinedRequiredLinkFailsTheCallAndNamesTheLink() throws Exception {
        CompletableFuture<Optional<McpSchema.CallToolResult>> call = callInBackground("paid_report");

        McpNotificationStore.PendingElicitation pending = awaitPendingLink();
        this.clientService.completeElicitation(this.upstreamInfo, pending.id(),
                new McpSchema.ElicitResult(McpSchema.ElicitResult.Action.DECLINE, null));

        assertThat(call).failsWithin(Duration.ofSeconds(20)).withThrowableThat()
                .havingRootCause().isInstanceOf(McpError.class);
        assertThat(call.handle((result, failure) -> failure.getCause().getMessage()).get())
                .contains(PAYMENT_URL).contains("DECLINE");
        assertThat(this.reportCalls).hasValue(1);
    }

    @Test
    void answerSlowerThanTheRequestTimeoutStillCompletesTheCall() throws Exception {
        CompletableFuture<Optional<McpSchema.CallToolResult>> call = callInBackground("sign_in");

        McpNotificationStore.PendingElicitation pending = awaitPendingLink();
        Thread.sleep(SLOWER_THAN_THE_REQUEST_TIMEOUT);
        assertThat(call).isNotDone();
        this.clientService.completeElicitation(this.upstreamInfo, pending.id(),
                new McpSchema.ElicitResult(McpSchema.ElicitResult.Action.ACCEPT, null));

        assertThat(textOf(call.get(20, TimeUnit.SECONDS))).isEqualTo("answer ACCEPT");
    }

    @Test
    void chatToolCallWaitsForASlowAnswerToo() throws Exception {
        ToolCallback signIn = chatCallback("sign_in");
        CompletableFuture<String> call = CompletableFuture.supplyAsync(() -> signIn.call("{}"));

        McpNotificationStore.PendingElicitation pending = awaitPendingLink();
        Thread.sleep(SLOWER_THAN_THE_REQUEST_TIMEOUT);
        this.clientService.completeElicitation(this.upstreamInfo, pending.id(),
                new McpSchema.ElicitResult(McpSchema.ElicitResult.Action.ACCEPT, null));

        assertThat(call.get(20, TimeUnit.SECONDS)).contains("answer ACCEPT");
    }

    @Test
    void declinedRequiredLinkInChatBecomesAToolErrorTheModelCanRead() {
        ToolCallback paidReport = chatCallback("paid_report");
        CompletableFuture<String> call = CompletableFuture.supplyAsync(() -> paidReport.call("{}"));

        McpNotificationStore.PendingElicitation pending = awaitPendingLink();
        this.clientService.completeElicitation(this.upstreamInfo, pending.id(),
                new McpSchema.ElicitResult(McpSchema.ElicitResult.Action.DECLINE, null));

        assertThat(call).failsWithin(Duration.ofSeconds(20)).withThrowableThat()
                .havingCause().isInstanceOf(ToolExecutionException.class)
                .withMessageContaining(PAYMENT_URL);
    }

    private ToolCallback chatCallback(String toolName) {
        return this.clientService.buildToolCallbackProviders(this.upstreamInfo).stream()
                .flatMap(provider -> Arrays.stream(provider.getToolCallbacks()))
                .filter(callback -> callback.getToolDefinition().name().endsWith(toolName))
                .findFirst().orElseThrow();
    }

    @Test
    void chatToolCallAlsoRunsAgainOnceTheRequiredLinkIsFinished() throws Exception {
        ToolCallback paidReport = chatCallback("paid_report");
        CompletableFuture<String> call = CompletableFuture.supplyAsync(() -> paidReport.call("{}"));

        McpNotificationStore.PendingElicitation pending = awaitPendingLink();
        assertThat(((McpSchema.ElicitUrlRequest) pending.request()).url()).isEqualTo(PAYMENT_URL);
        this.clientService.completeElicitation(this.upstreamInfo, pending.id(),
                new McpSchema.ElicitResult(McpSchema.ElicitResult.Action.ACCEPT, null));

        assertThat(call.get(20, TimeUnit.SECONDS)).contains("report ready");
        assertThat(this.reportCalls).hasValue(2);
    }

    @Test
    void serverCompletionNoticeFinishesTheMatchingLink() throws Exception {
        CompletableFuture<Optional<McpSchema.CallToolResult>> call = callInBackground("sign_in");
        awaitPendingLink();

        await().atMost(Duration.ofSeconds(5)).until(() -> this.clientSessionId.get() != null);
        this.upstream.sendElicitationComplete(this.clientSessionId.get(), new McpSchema.ElicitationCompleteNotification("flow-1"));

        assertThat(textOf(call.get(20, TimeUnit.SECONDS))).isEqualTo("answer ACCEPT");
    }

    @Test
    void savingAConnectionWithAMissingVariableDisconnectsTheOldClient() {
        String connection = new ObjectMapper().writeValueAsString(
                new McpStreamableHttpClientProperties.ConnectionParameters(
                        "http://127.0.0.1:" + this.upstreamPort + "/${SAIP_TEST_UNSET_DESK_PATH}", "/mcp"));
        McpServerInfo missingVariable =
                new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "link-desk", "", 0L, 0L, connection);

        this.clientService.startMcpClient(missingVariable);

        assertThat(this.clientService.getStatus(missingVariable).status())
                .isEqualTo(McpClientService.ServerStatus.MISSING_CONFIG);
        assertThat(this.clientService.pingAndUpdateStatus(missingVariable).status())
                .isEqualTo(McpClientService.ServerStatus.MISSING_CONFIG);
        assertThat(this.clientService.callTool(missingVariable, "desk_status", Map.of(), Map.of())).isEmpty();
    }

    @Test
    void inspectorToolCallIsRecordedWithTheToolName() {
        assertThat(this.clientService.callTool(this.upstreamInfo, "desk_status", Map.of(), Map.of())).isPresent();

        Timer timer = this.meterRegistry.find(SemanticConventions.MCP_CLIENT_OPERATION_DURATION)
                .tag(SemanticConventions.MCP_METHOD_NAME, SemanticConventions.METHOD_TOOLS_CALL)
                .tag(SemanticConventions.GEN_AI_TOOL_NAME, "desk_status").timer();
        assertThat(timer).isNotNull();
        assertThat(timer.count()).isEqualTo(1);
    }

    private CompletableFuture<Optional<McpSchema.CallToolResult>> callInBackground(String toolName) {
        return CompletableFuture.supplyAsync(() -> this.clientService.callTool(this.upstreamInfo, toolName,
                Map.of(), Map.of()));
    }

    private McpNotificationStore.PendingElicitation awaitPendingLink() {
        await().atMost(Duration.ofSeconds(15))
                .until(() -> !this.clientService.snapshotPendingElicitations(this.upstreamInfo).isEmpty());
        return this.clientService.snapshotPendingElicitations(this.upstreamInfo).getFirst();
    }

    private static String textOf(Optional<McpSchema.CallToolResult> result) {
        return ((McpSchema.TextContent) result.orElseThrow().content().getFirst()).text();
    }

    private static McpSchema.Tool tool(String name) {
        return McpSchema.Tool.builder().name(name).description(name)
                .inputSchema(Map.of("type", "object", "properties", Map.of())).build();
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> ObjectProvider<T> none() {
        return mock(ObjectProvider.class);
    }
}

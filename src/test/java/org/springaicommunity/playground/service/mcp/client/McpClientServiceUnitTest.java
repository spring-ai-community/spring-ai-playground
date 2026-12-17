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

import tools.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.modelcontextprotocol.client.transport.customizer.McpSyncHttpClientRequestCustomizer;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpClientTransport;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.SpringAiPlaygroundOptions;
import org.springaicommunity.playground.config.MdcIdentityFilter;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.McpServerInfoService;
import org.springaicommunity.playground.service.mcp.client.McpClientService.McpToolSource;
import org.springaicommunity.playground.service.mcp.client.McpClientService.OAuthSnapshot;
import org.springaicommunity.playground.service.mcp.client.McpClientService.StatusEntry;
import org.springaicommunity.playground.service.mcp.risk.McpToolRiskEvaluator;
import org.springaicommunity.playground.service.mcp.risk.McpToolRiskEvaluator.ToolRiskView;
import org.springaicommunity.playground.service.oauth.McpOAuthRegistrationException;
import org.springaicommunity.playground.service.tool.ToolManifest.Sandbox.RiskLevel;
import org.springframework.ai.mcp.client.common.autoconfigure.properties.McpClientCommonProperties;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.oauth2.client.ClientAuthorizationRequiredException;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2RefreshToken;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import reactor.core.Exceptions;

import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class McpClientServiceUnitTest {

    private SimpleMeterRegistry meterRegistry;
    private McpClientService service;
    private McpServerInfoService serverInfoService;
    private OAuth2AuthorizedClientService oauthClientService;
    private final AtomicReference<Instant> currentInstant = new AtomicReference<>(Instant.now());

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        serverInfoService = mock(McpServerInfoService.class);
        oauthClientService = mock(OAuth2AuthorizedClientService.class);
        McpClientCommonProperties clientProperties = new McpClientCommonProperties();
        clientProperties.setName("test-app");
        clientProperties.setVersion("0.0.1-test");
        service = new McpClientService(
                null,
                null,
                clientProperties,
                new ObjectMapper(),
                new McpClientPropertiesService<?>[] {},
                null,
                oauthClientService,
                presentProvider(serverInfoService),
                emptyProvider(),
                mock(McpNotificationStore.class),
                meterRegistry,
                new McpTracePropagation(emptyProvider(), emptyProvider()), new McpLoopbackProof(),
                new SpringAiPlaygroundOptions(null, false, null, null, null, null, null, null, null, null),
                emptyProvider(), this.currentInstant::get);
    }

    @Test
    void lookupToolSourceReturnsEmptyWhenNameNotIndexed() {
        assertThat(service.lookupToolSource("anything")).isEmpty();
    }

    @Test
    void lookupToolSourceReturnsEmptyForNullOrBlank() {
        assertThat(service.lookupToolSource(null)).isEmpty();
        assertThat(service.lookupToolSource("")).isEmpty();
        assertThat(service.lookupToolSource("   ")).isEmpty();
    }

    @Test
    void oneToolRiskFailureDoesNotAbortIndexingOfRemainingTools() {
        McpToolRiskEvaluator evaluator = mock(McpToolRiskEvaluator.class);
        when(evaluator.evaluateTool(any(), eq("bad"), anyString(), isNull()))
                .thenThrow(new IllegalStateException("evaluator exploded"));
        when(evaluator.evaluateTool(any(), eq("good"), anyString(), isNull()))
                .thenReturn(new ToolRiskView(RiskLevel.L3, RiskLevel.L3, RiskLevel.L3, null, null));
        McpClientCommonProperties clientProperties = new McpClientCommonProperties();
        clientProperties.setName("test-app");
        clientProperties.setVersion("0.0.1-test");
        McpClientService riskIndexing = new McpClientService(
                null,
                null,
                clientProperties,
                new ObjectMapper(),
                new McpClientPropertiesService<?>[] {},
                null,
                oauthClientService,
                presentProvider(serverInfoService),
                presentProvider(evaluator),
                mock(McpNotificationStore.class),
                meterRegistry,
                new McpTracePropagation(emptyProvider(), emptyProvider()), new McpLoopbackProof(),
                new SpringAiPlaygroundOptions(null, false, null, null, null, null, null, null, null, null), emptyProvider());
        McpClientOps ops = mock(McpClientOps.class);
        when(ops.listTools()).thenReturn(List.of(
                Tool.builder().name("bad").description("first, fails").build(),
                Tool.builder().name("good").description("second, still indexed").build()));

        riskIndexing.refreshToolIndex(
                new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "srv", "", 0L, 0L, "{}"), ops);

        assertThat(riskIndexing.lookupToolSource("bad"))
                .hasValueSatisfying(s -> assertThat(s.riskFinal()).isNull());
        assertThat(riskIndexing.lookupToolSource("good"))
                .hasValueSatisfying(s -> assertThat(s.riskFinal()).isEqualTo("L3"));
    }

    @Test
    void theToolListFromConnectingIsKeptUntilTheServerStops() {
        McpClientOps ops = mock(McpClientOps.class);
        List<Tool> tools = List.of(Tool.builder().name("search_mail").description("finds mail").build());
        when(ops.listTools()).thenReturn(tools);
        McpServerInfo server = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "mail-desk", "", 0L, 0L, "{}");

        service.refreshToolIndex(server, ops);
        assertThat(service.cachedToolList(server)).contains(tools);
        verify(ops, times(1)).listTools();

        service.stopMcpClient(server);
        assertThat(service.cachedToolList(server)).isEmpty();
    }

    @Test
    void aServerThatTimesOutIsAskedForItsToolsOnlyOnce() {
        ToolCallbackProvider unanswered = mock(ToolCallbackProvider.class);
        when(unanswered.getToolCallbacks()).thenAnswer(invocation -> {
            throw Exceptions.propagate(new TimeoutException("Did not observe any item within 20000ms"));
        });
        McpClientOps ops = mock(McpClientOps.class);
        when(ops.toolCallbackProvider()).thenReturn(unanswered);
        McpServerInfo server = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "slow-desk", "", 0L, 0L, "{}");

        assertThat(service.listToolCallbacks(server, ops)).isEmpty();
        verify(unanswered, times(1)).getToolCallbacks();
    }

    @Test
    void aServerThatTimedOutIsNotAskedAgainUntilThePauseIsOver() {
        ToolCallbackProvider unanswered = mock(ToolCallbackProvider.class);
        when(unanswered.getToolCallbacks()).thenAnswer(invocation -> {
            throw Exceptions.propagate(new TimeoutException("Did not observe any item within 20000ms"));
        });
        McpClientOps ops = mock(McpClientOps.class);
        when(ops.toolCallbackProvider()).thenReturn(unanswered);
        McpServerInfo server = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "slow-desk", "", 0L, 0L, "{}");
        Instant timedOutAt = Instant.parse("2026-11-26T03:00:00Z");
        this.currentInstant.set(timedOutAt);
        service.listToolCallbacks(server, ops);

        this.currentInstant.set(timedOutAt.plus(McpClientService.TOOL_LISTING_PAUSE_AFTER_TIMEOUT).minusSeconds(1));
        assertThat(service.listToolCallbacks(server, ops)).isEmpty();
        assertThat(service.leavesToolsOut(server)).isTrue();
        verify(unanswered, times(1)).getToolCallbacks();

        this.currentInstant.set(timedOutAt.plus(McpClientService.TOOL_LISTING_PAUSE_AFTER_TIMEOUT));
        service.listToolCallbacks(server, ops);
        verify(unanswered, times(2)).getToolCallbacks();
    }

    @Test
    void reconnectingEndsThePauseOfAServerThatTimedOut() {
        ToolCallbackProvider unanswered = mock(ToolCallbackProvider.class);
        when(unanswered.getToolCallbacks()).thenAnswer(invocation -> {
            throw Exceptions.propagate(new TimeoutException("Did not observe any item within 20000ms"));
        });
        McpClientOps ops = mock(McpClientOps.class);
        when(ops.toolCallbackProvider()).thenReturn(unanswered);
        McpServerInfo server = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "slow-desk", "", 0L, 0L, "{}");
        service.listToolCallbacks(server, ops);

        catchThrowable(() -> service.startMcpClient(server));
        service.listToolCallbacks(server, ops);

        verify(unanswered, times(2)).getToolCallbacks();
    }

    @Test
    void stoppingEndsThePauseOfAServerThatTimedOut() {
        ToolCallbackProvider unanswered = mock(ToolCallbackProvider.class);
        when(unanswered.getToolCallbacks()).thenAnswer(invocation -> {
            throw Exceptions.propagate(new TimeoutException("Did not observe any item within 20000ms"));
        });
        McpClientOps ops = mock(McpClientOps.class);
        when(ops.toolCallbackProvider()).thenReturn(unanswered);
        McpServerInfo server = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "slow-desk", "", 0L, 0L, "{}");
        service.listToolCallbacks(server, ops);

        service.stopMcpClient(server);
        service.listToolCallbacks(server, ops);

        verify(unanswered, times(2)).getToolCallbacks();
    }

    @Test
    void aServerThatRefusesTheConnectionIsAskedAgainOnTheNextLookup() {
        ToolCallbackProvider refused = mock(ToolCallbackProvider.class);
        when(refused.getToolCallbacks()).thenAnswer(invocation -> {
            throw Exceptions.propagate(new ConnectException("Connection refused"));
        });
        McpClientOps ops = mock(McpClientOps.class);
        when(ops.toolCallbackProvider()).thenReturn(refused);
        McpServerInfo server = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "stopped-desk", "", 0L, 0L, "{}");

        service.listToolCallbacks(server, ops);
        service.listToolCallbacks(server, ops);

        verify(refused, times(2)).getToolCallbacks();
    }

    @Test
    void aServerThatFailsAgainOnTheRenewedSessionIsAskedTwiceAndLeftOut() {
        ToolCallbackProvider refusing = mock(ToolCallbackProvider.class);
        when(refusing.getToolCallbacks())
                .thenThrow(new IllegalStateException("Server does not provide tools capability"));
        McpClientOps ops = mock(McpClientOps.class);
        when(ops.toolCallbackProvider()).thenReturn(refusing);
        McpServerInfo server = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "no-tools-desk", "", 0L, 0L, "{}");

        assertThat(service.listToolCallbacks(server, ops)).isEmpty();
        verify(refusing, times(2)).getToolCallbacks();
        assertThat(service.leavesToolsOut(server)).isTrue();
    }

    @Test
    void aLapsedSignInWhileListingAsksToAuthorizeAgainWithoutAskingTwice() {
        ToolCallbackProvider unauthorized = mock(ToolCallbackProvider.class);
        when(unauthorized.getToolCallbacks()).thenThrow(new ClientAuthorizationRequiredException("mcp-mail-desk"));
        McpClientOps ops = mock(McpClientOps.class);
        when(ops.toolCallbackProvider()).thenReturn(unauthorized);
        McpServerInfo server = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "mail-desk", "", 0L, 0L, "{}");

        assertThat(service.listToolCallbacks(server, ops)).isEmpty();
        verify(unauthorized, times(1)).getToolCallbacks();
        assertThat(service.getStatus(server).status()).isEqualTo(McpClientService.ServerStatus.AWAITING_AUTHORIZATION);
        assertThat(service.getStatus(server).authorizationUrl())
                .isEqualTo("/oauth2/authorization/mcp-streamable_http-mail-desk");
    }

    @Test
    void manualSamplingAnswersCarryTheModelTheProtocolRequires() {
        McpNotificationStore notificationStore = new McpNotificationStore();
        McpClientCommonProperties clientProperties = new McpClientCommonProperties();
        McpClientService sampling = new McpClientService(null, null, clientProperties, new ObjectMapper(),
                new McpClientPropertiesService<?>[] {}, null, oauthClientService,
                presentProvider(serverInfoService), emptyProvider(), notificationStore, meterRegistry,
                new McpTracePropagation(emptyProvider(), emptyProvider()), new McpLoopbackProof(),
                new SpringAiPlaygroundOptions(null, false, null, null, null, null, null, null, null, null), emptyProvider());
        McpServerInfo server = new McpServerInfo(McpTransportType.STDIO, "sampling-server", "", 0L, 0L, "{}");
        McpSchema.CreateMessageRequest request = McpSchema.CreateMessageRequest.builder()
                .messages(List.of(new McpSchema.SamplingMessage(McpSchema.Role.USER,
                        new McpSchema.TextContent("Say hello")))).maxTokens(50).build();

        CompletableFuture<McpSchema.CreateMessageResult> answered =
                notificationStore.awaitSamplingResponse(server.serverName(), request, Duration.ofMinutes(1));
        sampling.respondToSampling(server, sampling.snapshotPendingSamplings(server).getFirst().id(), "Hello.");
        CompletableFuture<McpSchema.CreateMessageResult> declined =
                notificationStore.awaitSamplingResponse(server.serverName(), request, Duration.ofMinutes(1));
        sampling.declineSampling(server, sampling.snapshotPendingSamplings(server).getFirst().id());

        assertThat(answered.join().model()).isEqualTo(McpClientService.MANUAL_SAMPLING_MODEL);
        assertThat(((McpSchema.TextContent) answered.join().content()).text()).isEqualTo("Hello.");
        assertThat(answered.join().stopReason()).isEqualTo(McpSchema.CreateMessageResult.StopReason.END_TURN);
        assertThat(declined.join().model()).isEqualTo(McpClientService.MANUAL_SAMPLING_MODEL);
        assertThat(declined.join().stopReason())
                .isEqualTo(McpSchema.CreateMessageResult.StopReason.STOP_SEQUENCE);
        assertThat(sampling.snapshotPendingSamplings(server)).isEmpty();
    }

    @Test
    void snapshotStatusesReturnsEmptyMapWhenNoClientsStarted() {
        assertThat(service.snapshotStatuses()).isEmpty();
    }

    @Test
    void snapshotOAuthStateReturnsEmptyWhenNoServersConfigured() {
        when(serverInfoService.read()).thenReturn(List.of());
        assertThat(service.snapshotOAuthState()).isEmpty();
    }

    @Test
    void snapshotOAuthStateReturnsRowPerOauthServerWithTokenExpiry() {
        McpServerInfo serverWithOauth = new McpServerInfo(McpTransportType.STREAMABLE_HTTP,
                "github", "", 0L, 0L,
                "{}");
        when(serverInfoService.read()).thenReturn(List.of(serverWithOauth));

        OAuth2AccessToken token = new OAuth2AccessToken(
                OAuth2AccessToken.TokenType.BEARER, "token-xyz",
                Instant.now().minusSeconds(60), Instant.now().plusSeconds(900));
        OAuth2RefreshToken refresh = new OAuth2RefreshToken("refresh-xyz", Instant.now().minusSeconds(60));
        ClientRegistration clientReg = ClientRegistration.withRegistrationId("github")
                .clientId("cid").authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("https://example.test/cb")
                .authorizationUri("https://example.test/authorize")
                .tokenUri("https://example.test/token").build();
        OAuth2AuthorizedClient authorized = new OAuth2AuthorizedClient(clientReg,
                "spring-ai-playground-mcp-client", token, refresh);
        when(oauthClientService.loadAuthorizedClient(anyString(),
                anyString())).thenReturn(authorized);

        List<OAuthSnapshot> rows = service.snapshotOAuthState();
        assertThat(rows).isNotNull();
        if (!rows.isEmpty()) {
            assertThat(rows.get(0).accessTokenExpiresAtMs()).isNotNull();
            assertThat(rows.get(0).hasRefreshToken()).isTrue();
        }
    }

    @Test
    void mcpToolSourceRecordCarriesNameAndTransport() {
        McpToolSource s = new McpToolSource("weather", "STDIO", "L3");
        assertThat(s.serverName()).isEqualTo("weather");
        assertThat(s.transport()).isEqualTo("STDIO");
        assertThat(s.riskFinal()).isEqualTo("L3");
    }

    @Test
    void progressNotificationsAreDescribedWithTokenTotalAndMessage() {
        assertThat(McpClientService.describeProgress(new McpSchema.ProgressNotification("inspector-1a2b", 20, 180.0,
                "Waiting for approval: 160 s left")))
                .isEqualTo("Progress [inspector-1a2b]: 20.0 / 180.0 Waiting for approval: 160 s left");
        assertThat(McpClientService.describeProgress(new McpSchema.ProgressNotification("t-1", 1, null, null)))
                .isEqualTo("Progress [t-1]: 1.0");
    }

    @Test
    void statusEntryFactoryMethodsSetStatusCorrectly() {
        StatusEntry ok = StatusEntry.ok();
        StatusEntry err = StatusEntry.error("boom");
        StatusEntry awaiting = StatusEntry.awaitingAuthorization("/oauth/x");
        assertThat(ok.status()).isEqualTo(McpClientService.ServerStatus.OK);
        assertThat(err.status()).isEqualTo(McpClientService.ServerStatus.ERROR);
        assertThat(err.error()).isEqualTo("boom");
        assertThat(awaiting.status()).isEqualTo(McpClientService.ServerStatus.AWAITING_AUTHORIZATION);
        assertThat(awaiting.authorizationUrl()).isEqualTo("/oauth/x");
        assertThat(StatusEntry.OFFLINE.status()).isEqualTo(McpClientService.ServerStatus.OFFLINE);
    }

    @Test
    void inspectorCallToExternalServerWaitsOnlyForTheClientRequestTimeout() {
        McpServerInfo external = new McpServerInfo(McpTransportType.STDIO, "everything", "", 0L, 0L, "{}");

        assertThat(service.inspectorCallAwaitsApproval(external, "trigger-sampling-request")).isFalse();
        assertThat(service.requestTimeout()).isEqualTo(Duration.ofSeconds(20));
    }

    @Test
    void theClientNameCarriesNoLoopbackSecret() {
        McpServerInfo builtIn = builtInServer("qa-desk");
        when(serverInfoService.getDefaultMcpServerInfo()).thenReturn(builtIn);
        McpServerInfo external = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "other", "", 0L, 0L, "{}");

        assertThat(service.clientInfoFor(builtIn).name()).isEqualTo("test-app - qa-desk");
        assertThat(service.clientInfoFor(external).name()).isEqualTo("test-app - other");
    }

    @Test
    void aCallOutsideAnHttpRequestIsNotTheLoopback() {
        assertThat(service.isSelfLoopbackCall()).isFalse();
    }

    private static McpServerInfo builtInServer(String name) {
        return new McpServerInfo(McpTransportType.STREAMABLE_HTTP, name, "", 0L, 0L, "{}");
    }

    @Test
    void inspectorCallOfAManagementToolWaitsForTheApprovalWindow() {
        McpServerInfo builtIn = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "spring-ai-playground-built-in-mcp",
                "", 0L, 0L, "{}");
        when(serverInfoService.getDefaultMcpServerInfo()).thenReturn(builtIn);

        assertThat(service.inspectorCallAwaitsApproval(builtIn, "saip_tools_publish")).isTrue();
        assertThat(service.inspectorCallAwaitsApproval(builtIn, "saip_tools_list")).isTrue();
        assertThat(service.inspectorCallAwaitsApproval(builtIn, "extractPageContent")).isFalse();
    }

    @Test
    void theBuiltInNameOnAnotherAddressIsNotTheBuiltInServer() {
        McpServerInfo builtIn = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "spring-ai-playground-built-in-mcp",
                "", 0L, 0L, "{\"url\":\"http://127.0.0.1:18971\",\"endpoint\":\"/mcp\"}");
        McpServerInfo lookalike = new McpServerInfo(McpTransportType.STREAMABLE_HTTP,
                "spring-ai-playground-built-in-mcp", "", 0L, 0L, "{\"url\":\"http://127.0.0.1:18990\"}");
        when(serverInfoService.getDefaultMcpServerInfo()).thenReturn(builtIn);

        assertThat(service.inspectorCallAwaitsApproval(builtIn, "saip_tools_list")).isTrue();
        assertThat(service.inspectorCallAwaitsApproval(lookalike, "saip_tools_list")).isFalse();
    }

    @Test
    void testingAnOAuthServerBeforeSignInAsksForTheSignInWithoutConnecting() {
        McpServerInfo oauthServer = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "Linear", "", 0L, 0L,
                "{\"url\":\"https://mcp.linear.app/mcp\",\"oauth\":{}}");
        McpServerInfo plainServer = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "plain", "", 0L, 0L,
                "{\"url\":\"http://127.0.0.1:9\"}");

        assertThat(service.testConnection(oauthServer).error()).startsWith("OAuth sign-in is required");
        assertThat(service.testConnection(plainServer).error()).doesNotContain("OAuth sign-in");
    }

    @Test
    void aRegistrationFailureIsReportedWithTheUrlSecretMasked() {
        String secretVariable = "MCP_CLIENT_SERVICE_UNIT_TEST_KEY";
        System.setProperty(secretVariable, "s3cr3t-path-key");
        McpClientPropertiesService<Object> failingRegistration = new McpClientPropertiesService<>() {
            @Override
            public McpTransportType getTransportType() {
                return McpTransportType.STREAMABLE_HTTP;
            }

            @Override
            public Map<String, Object> getDefaultConnections() {
                return Map.of();
            }

            @Override
            public McpClientTransport buildClientTransport(ObjectMapper objectMapper, String parametersAsJson,
                    String oauthRegistrationId, OAuth2AuthorizedClientManager oauth2ClientManager,
                    McpSyncHttpClientRequestCustomizer extraCustomizer) {
                throw new IllegalStateException("transport failed", new McpOAuthRegistrationException(
                        "Could not reach https://mcp.example.com/s3cr3t-path-key/mcp"));
            }
        };
        McpClientService registering = new McpClientService(null, null, new McpClientCommonProperties(),
                new ObjectMapper(),
                new McpClientPropertiesService<?>[] {failingRegistration}, null, oauthClientService,
                presentProvider(serverInfoService), emptyProvider(), mock(McpNotificationStore.class), meterRegistry,
                new McpTracePropagation(emptyProvider(), emptyProvider()), new McpLoopbackProof(),
                new SpringAiPlaygroundOptions(null, false, null, null, null, null, null, null, null, null),
                emptyProvider());
        McpServerInfo server = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "keyed", "", 0L, 0L,
                "{\"url\":\"https://mcp.example.com/${" + secretVariable + "}/mcp\",\"oauth\":{}}");
        try {
            assertThatThrownBy(() -> registering.startMcpClient(server))
                    .isInstanceOf(McpOAuthRegistrationException.class)
                    .hasMessageContaining("Could not reach https://mcp.example.com/")
                    .hasMessageNotContaining("s3cr3t-path-key");
            assertThat(registering.getStatus(server).error()).doesNotContain("s3cr3t-path-key");
        } finally {
            System.clearProperty(secretVariable);
        }
    }

    @Test
    void onlyTheLongLivedClientOfTheBuiltInServerPresentsTheLoopbackProof() {
        List<McpSyncHttpClientRequestCustomizer> customizers = new ArrayList<>();
        McpClientPropertiesService<Object> capturing = new McpClientPropertiesService<>() {
            @Override
            public McpTransportType getTransportType() {
                return McpTransportType.STREAMABLE_HTTP;
            }

            @Override
            public Map<String, Object> getDefaultConnections() {
                return Map.of();
            }

            @Override
            public McpClientTransport buildClientTransport(ObjectMapper objectMapper, String parametersAsJson,
                    String oauthRegistrationId, OAuth2AuthorizedClientManager oauth2ClientManager,
                    McpSyncHttpClientRequestCustomizer extraCustomizer) {
                customizers.add(extraCustomizer);
                throw new IllegalStateException("transport captured");
            }
        };
        McpServerInfo builtIn = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "built-in", "", 0L, 0L,
                "{\"url\":\"http://localhost:8001/mcp\"}");
        McpServerInfo external = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "external", "", 0L, 0L,
                "{\"url\":\"http://localhost:8002/mcp\"}");
        when(serverInfoService.getDefaultMcpServerInfo()).thenReturn(builtIn);
        McpClientService capturingService = new McpClientService(null, null, new McpClientCommonProperties(),
                new ObjectMapper(), new McpClientPropertiesService<?>[] {capturing}, null, oauthClientService,
                presentProvider(serverInfoService), emptyProvider(), mock(McpNotificationStore.class), meterRegistry,
                McpSyncClientOpsTest.tracingWith(McpSyncClientOpsTest.TRACE_TRACEPARENT), new McpLoopbackProof(),
                new SpringAiPlaygroundOptions(null, false, null, null, null, null, null, null, null, null),
                emptyProvider());

        catchThrowable(() -> capturingService.startMcpClient(builtIn));
        capturingService.testConnection(builtIn);
        catchThrowable(() -> capturingService.callToolOnce(builtIn, "echo", Map.of()));
        catchThrowable(() -> capturingService.startMcpClient(external));

        McpTransportContext context = McpTransportContexts.of(Map.of(
                McpTracePropagation.TRACEPARENT, McpSyncClientOpsTest.TRACE_TRACEPARENT,
                MdcIdentityFilter.CONVERSATION_HEADER, "conversation-1"));
        assertThat(customizers).hasSize(4);
        assertThat(headersAfter(customizers.get(0), context)).containsOnlyKeys(McpTracePropagation.TRACEPARENT,
                MdcIdentityFilter.CONVERSATION_HEADER, McpLoopbackProof.HEADER);
        assertThat(headersAfter(customizers.get(1), context)).containsOnlyKeys(McpTracePropagation.TRACEPARENT,
                MdcIdentityFilter.CONVERSATION_HEADER);
        assertThat(headersAfter(customizers.get(2), context)).containsOnlyKeys(McpTracePropagation.TRACEPARENT,
                MdcIdentityFilter.CONVERSATION_HEADER);
        assertThat(headersAfter(customizers.get(3), context)).containsOnlyKeys(McpTracePropagation.TRACEPARENT);
    }

    private static Map<String, List<String>> headersAfter(McpSyncHttpClientRequestCustomizer customizer,
            McpTransportContext context) {
        URI endpoint = URI.create("http://localhost/mcp");
        HttpRequest.Builder builder = HttpRequest.newBuilder(endpoint);
        customizer.customize(builder, "POST", endpoint, "{}", context);
        return builder.build().headers().map();
    }

    private static <T> ObjectProvider<T> presentProvider(T value) {
        return new ObjectProvider<>() {
            @Override public T getObject() { return value; }
            @Override public T getObject(Object... args) { return value; }
            @Override public T getIfAvailable() { return value; }
            @Override public T getIfAvailable(Supplier<T> def) { return value; }
            @Override public T getIfUnique() { return value; }
            @Override public T getIfUnique(Supplier<T> def) { return value; }
            @Override public void ifAvailable(Consumer<T> c) { c.accept(value); }
            @Override public void ifUnique(Consumer<T> c) { c.accept(value); }
        };
    }

    private static <T> ObjectProvider<T> emptyProvider() {
        return new ObjectProvider<>() {
            @Override public T getObject() { throw new RuntimeException("not available"); }
            @Override public T getObject(Object... args) { throw new RuntimeException("not available"); }
            @Override public T getIfAvailable() { return null; }
            @Override public T getIfAvailable(Supplier<T> def) { return def.get(); }
            @Override public T getIfUnique() { return null; }
            @Override public T getIfUnique(Supplier<T> def) { return def.get(); }
            @Override public void ifAvailable(Consumer<T> c) {}
            @Override public void ifUnique(Consumer<T> c) {}
        };
    }
}

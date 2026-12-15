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
import io.micrometer.core.instrument.MeterRegistry;
import io.modelcontextprotocol.client.McpAsyncClient;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.customizer.McpSyncHttpClientRequestCustomizer;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpSchema.Implementation;
import io.modelcontextprotocol.spec.McpSchema.ServerCapabilities;
import jakarta.annotation.Nullable;
import org.springaicommunity.playground.SpringAiPlaygroundOptions;
import org.springaicommunity.playground.observability.semconv.PlaygroundConventions;
import org.springaicommunity.playground.observability.semconv.SemanticConventionMeters;
import org.springaicommunity.playground.observability.semconv.SemanticConventions;
import org.springaicommunity.playground.service.mcp.ManagementToolNames;
import org.springaicommunity.playground.service.mcp.McpServerHitlToolGate;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.McpServerInfoService;
import org.springaicommunity.playground.service.mcp.risk.McpToolRiskEvaluator;
import org.springaicommunity.playground.service.oauth.McpOAuth2AuthorizationCodeRequestCustomizer;
import org.springaicommunity.playground.service.oauth.McpOAuthAuthorizedEvent;
import org.springaicommunity.playground.service.oauth.McpOAuthRegistrationException;
import org.springaicommunity.playground.service.tool.ToolManifest.Sandbox.RiskLevel;
import org.springaicommunity.playground.service.tool.ToolSpecService;
import org.springaicommunity.playground.service.oauth.OAuthClientRegistrations;
import org.springaicommunity.playground.service.util.SecretMasking;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.client.common.autoconfigure.NamedClientMcpTransport;
import org.springframework.ai.mcp.client.common.autoconfigure.configurer.McpAsyncClientConfigurer;
import org.springframework.ai.mcp.client.common.autoconfigure.configurer.McpSyncClientConfigurer;
import org.springframework.ai.mcp.client.common.autoconfigure.properties.McpClientCommonProperties;
import org.springframework.ai.mcp.client.common.autoconfigure.properties.McpClientCommonProperties.ClientType;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.oauth2.client.ClientAuthorizationRequiredException;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

import io.modelcontextprotocol.spec.McpClientTransport;

@Service
public class McpClientService {

    private static final Logger logger = LoggerFactory.getLogger(McpClientService.class);

    private static final String OAUTH_SIGN_IN_REQUIRED =
            "OAuth sign-in is required before this server can be tested: Save & Connect, then Authorize.";

    public enum ServerStatus { OK, OFFLINE, ERROR, AWAITING_AUTHORIZATION, MISSING_CONFIG }

    public record StatusEntry(ServerStatus status, String error, String authorizationUrl,
                              Set<String> missingKeys) {
        public StatusEntry {
            missingKeys = missingKeys == null ? Set.of() : Set.copyOf(missingKeys);
        }
        public StatusEntry(ServerStatus status, String error, String authorizationUrl) {
            this(status, error, authorizationUrl, Set.of());
        }
        public static final StatusEntry OFFLINE = new StatusEntry(ServerStatus.OFFLINE, null, null);
        public static StatusEntry ok() { return new StatusEntry(ServerStatus.OK, null, null); }
        public static StatusEntry error(String error) { return new StatusEntry(ServerStatus.ERROR, error, null); }
        public static StatusEntry awaitingAuthorization(String authorizationUrl) {
            return new StatusEntry(ServerStatus.AWAITING_AUTHORIZATION, null, authorizationUrl);
        }
        public static StatusEntry missingConfig(Set<String> missingKeys) {
            String summary = missingKeys == null || missingKeys.isEmpty() ? "Missing required config"
                    : "Missing: " + String.join(", ", missingKeys);
            return new StatusEntry(ServerStatus.MISSING_CONFIG, summary, null, missingKeys);
        }
    }

    public record TestConnectionResult(boolean ok, String error, int toolCount) {
        public static TestConnectionResult success(int toolCount) {
            return new TestConnectionResult(true, null, toolCount);
        }
        public static TestConnectionResult failure(String error) {
            return new TestConnectionResult(false, error, 0);
        }
    }

    public record McpToolSource(String serverName, String transport, String riskFinal) {}

    public static final String TEST_CLIENT_INFIX = " - test - ";
    static final Duration TOOL_LISTING_PAUSE_AFTER_TIMEOUT = Duration.ofSeconds(60);
    public static final String MANUAL_SAMPLING_MODEL = "manual-inspector-response";

    private static final McpSchema.ClientCapabilities INTERACTIVE_CLIENT_CAPABILITIES =
            McpSchema.ClientCapabilities.builder().roots(true).sampling().elicitation(true, true).build();

    private final McpSyncClientConfigurer mcpSyncClientConfigurer;
    private final McpAsyncClientConfigurer mcpAsyncClientConfigurer;
    private final McpClientCommonProperties mcpClientCommonProperties;
    private final ObjectMapper objectMapper;
    @Nullable private final OAuth2AuthorizedClientManager oauth2ClientManager;
    @Nullable private final OAuth2AuthorizedClientService oauth2AuthorizedClientService;
    private final ObjectProvider<McpServerInfoService> mcpServerInfoServiceProvider;
    private final ObjectProvider<McpToolRiskEvaluator> riskEvaluatorProvider;
    private final McpNotificationStore notificationStore;
    private final MeterRegistry meterRegistry;
    private final McpTracePropagation tracePropagation;
    private final McpLoopbackProof loopbackProof;
    private final Map<String, List<McpSchema.Root>> rootsByServer = new ConcurrentHashMap<>();

    private final Map<McpTransportType, McpClientPropertiesService<?>> typeMcpClientPropertiesServiceMap;
    private final Map<String, McpClientOps> connectingMcpClientOpsMap;
    private final Map<String, Long> sessionStartNanos = new ConcurrentHashMap<>();
    private final Map<String, ApprovalAwareClient> approvalAwareClientOpsMap = new ConcurrentHashMap<>();
    private final SpringAiPlaygroundOptions.Hitl hitl;
    private final ObjectProvider<ToolSpecService> toolSpecServiceProvider;

    private final Map<String, StatusEntry> statusCache;

    private final Map<String, McpToolSource> toolNameToSource = new ConcurrentHashMap<>();
    private final Map<String, List<McpSchema.Tool>> cachedToolLists = new ConcurrentHashMap<>();
    private final Set<String> serversWithToolsLeftOut = ConcurrentHashMap.newKeySet();
    private final Map<String, Instant> toolListingPausedUntil = new ConcurrentHashMap<>();
    private final InstantSource clock;

    @Autowired
    public McpClientService(@Nullable McpSyncClientConfigurer mcpSyncClientConfigurer,
            @Nullable McpAsyncClientConfigurer mcpAsyncClientConfigurer,
            McpClientCommonProperties mcpClientCommonProperties, ObjectMapper objectMapper,
            McpClientPropertiesService<?>[] mcpClientPropertiesServices,
            @Nullable OAuth2AuthorizedClientManager oauth2ClientManager,
            @Nullable OAuth2AuthorizedClientService oauth2AuthorizedClientService,
            ObjectProvider<McpServerInfoService> mcpServerInfoServiceProvider,
            ObjectProvider<McpToolRiskEvaluator> riskEvaluatorProvider,
            McpNotificationStore notificationStore,
            MeterRegistry meterRegistry,
            McpTracePropagation tracePropagation, McpLoopbackProof loopbackProof,
            SpringAiPlaygroundOptions playgroundOptions,
            ObjectProvider<ToolSpecService> toolSpecServiceProvider) {
        this(mcpSyncClientConfigurer, mcpAsyncClientConfigurer, mcpClientCommonProperties, objectMapper,
                mcpClientPropertiesServices, oauth2ClientManager, oauth2AuthorizedClientService,
                mcpServerInfoServiceProvider, riskEvaluatorProvider, notificationStore, meterRegistry,
                tracePropagation, loopbackProof, playgroundOptions, toolSpecServiceProvider,
                InstantSource.system());
    }

    McpClientService(@Nullable McpSyncClientConfigurer mcpSyncClientConfigurer,
            @Nullable McpAsyncClientConfigurer mcpAsyncClientConfigurer,
            McpClientCommonProperties mcpClientCommonProperties, ObjectMapper objectMapper,
            McpClientPropertiesService<?>[] mcpClientPropertiesServices,
            @Nullable OAuth2AuthorizedClientManager oauth2ClientManager,
            @Nullable OAuth2AuthorizedClientService oauth2AuthorizedClientService,
            ObjectProvider<McpServerInfoService> mcpServerInfoServiceProvider,
            ObjectProvider<McpToolRiskEvaluator> riskEvaluatorProvider,
            McpNotificationStore notificationStore,
            MeterRegistry meterRegistry,
            McpTracePropagation tracePropagation, McpLoopbackProof loopbackProof,
            SpringAiPlaygroundOptions playgroundOptions,
            ObjectProvider<ToolSpecService> toolSpecServiceProvider, InstantSource clock) {
        this.mcpSyncClientConfigurer = mcpSyncClientConfigurer;
        this.mcpAsyncClientConfigurer = mcpAsyncClientConfigurer;
        this.mcpClientCommonProperties = mcpClientCommonProperties;
        this.objectMapper = objectMapper;
        this.oauth2ClientManager = oauth2ClientManager;
        this.oauth2AuthorizedClientService = oauth2AuthorizedClientService;
        this.mcpServerInfoServiceProvider = mcpServerInfoServiceProvider;
        this.riskEvaluatorProvider = riskEvaluatorProvider;
        this.notificationStore = notificationStore;
        this.meterRegistry = meterRegistry;
        this.tracePropagation = tracePropagation;
        this.loopbackProof = loopbackProof;
        this.typeMcpClientPropertiesServiceMap = Arrays.stream(mcpClientPropertiesServices)
                .collect(Collectors.toMap(McpClientPropertiesService::getTransportType, Function.identity()));
        this.hitl = playgroundOptions.hitl();
        this.toolSpecServiceProvider = toolSpecServiceProvider;
        this.connectingMcpClientOpsMap = new ConcurrentHashMap<>();
        this.statusCache = new ConcurrentHashMap<>();
        this.clock = clock;
    }

    public String selfLoopbackServerName() {
        McpServerInfoService infoService = this.mcpServerInfoServiceProvider.getIfAvailable();
        McpServerInfo defaultInfo = infoService == null ? null : infoService.getDefaultMcpServerInfo();
        return defaultInfo == null ? null : defaultInfo.serverName();
    }

    public boolean isSelfLoopback(String serverName) {
        String self = selfLoopbackServerName();
        return self != null && self.equalsIgnoreCase(serverName);
    }

    public boolean isSelfLoopbackCall() {
        return this.loopbackProof.presentedByCurrentRequest();
    }

    Implementation clientInfoFor(McpServerInfo mcpServerInfo) {
        return new Implementation(mcpClientCommonProperties.getName() + " - " + mcpServerInfo.serverName(),
                mcpClientCommonProperties.getVersion());
    }

    public Duration approvalWait() {
        return this.hitl.approvalWait();
    }

    public Duration requestTimeout() {
        return this.mcpClientCommonProperties.getRequestTimeout();
    }

    public boolean inspectorCallAwaitsApproval(McpServerInfo mcpServerInfo, String toolName) {
        return awaitsHumanApproval(mcpServerInfo, toolName,
                Map.of(McpServerHitlToolGate.INTERACTIVE_HITL_META_KEY, true));
    }

    private McpClientOps newClientOps(McpServerInfo mcpServerInfo, Implementation info, Duration requestTimeout) {
        NamedClientMcpTransport namedClientMcpTransport = buildMcpClientTransport(mcpServerInfo);
        UnaryOperator<Map<String, Object>> requestMeta = requestMetaFor(mcpServerInfo);
        return this.mcpClientCommonProperties.getType() == ClientType.SYNC
                ? newSync(namedClientMcpTransport, info, requestTimeout, requestMeta)
                : newAsync(namedClientMcpTransport, info, requestTimeout, requestMeta);
    }

    private QuestionAwareDeadline questionAwareDeadline(String serverKey) {
        return new QuestionAwareDeadline(serverKey, requestTimeout(), this.notificationStore,
                this.tracePropagation::inCurrentTrace);
    }

    private UnaryOperator<Map<String, Object>> requestMetaFor(McpServerInfo mcpServerInfo) {
        boolean ownServer = isBuiltInServer(mcpServerInfo);
        return callerMeta -> this.tracePropagation.requestMeta(ownServer, callerMeta);
    }

    public Runnable inCallerTrace(Runnable task) {
        return this.tracePropagation.inCurrentTrace(task);
    }

    private McpSyncClientOps newSync(NamedClientMcpTransport namedClientMcpTransport, Implementation info,
            Duration requestTimeout, UnaryOperator<Map<String, Object>> requestMeta) {
        logger.info("Creating SYNC MCP client: name={}, transport={}",
                namedClientMcpTransport.name(), namedClientMcpTransport.transport().getClass().getSimpleName());
        String serverKey = namedClientMcpTransport.name();
        McpClient.SyncSpec syncSpec = McpClient.sync(namedClientMcpTransport.transport())
                .clientInfo(info)
                .transportContextProvider(this::snapshotTransportContext)
                .requestTimeout(requestTimeout)
                .loggingConsumer(notification -> notificationStore.record(serverKey,
                        McpNotificationStore.Event.of(McpNotificationStore.Kind.LOGGING,
                                describeLogging(notification), notification)))
                .progressConsumer(notification -> notificationStore.record(serverKey,
                        McpNotificationStore.Event.of(McpNotificationStore.Kind.PROGRESS,
                                describeProgress(notification), notification)))
                .toolsChangeConsumer(tools -> notificationStore.record(serverKey,
                        McpNotificationStore.Event.of(McpNotificationStore.Kind.TOOLS_CHANGED,
                                "Tools list changed (" + tools.size() + ")", tools)))
                .resourcesChangeConsumer(resources -> notificationStore.record(serverKey,
                        McpNotificationStore.Event.of(McpNotificationStore.Kind.RESOURCES_CHANGED,
                                "Resources list changed (" + resources.size() + ")", resources)))
                .promptsChangeConsumer(prompts -> notificationStore.record(serverKey,
                        McpNotificationStore.Event.of(McpNotificationStore.Kind.PROMPTS_CHANGED,
                                "Prompts list changed (" + prompts.size() + ")", prompts)))
                .sampling(request -> awaitSampling(serverKey, request))
                .elicitation(request -> awaitElicitation(serverKey, request))
                .urlElicitation(request -> awaitElicitation(serverKey, request))
                .elicitationCompleteConsumer(notification ->
                        notificationStore.completeUrlElicitation(serverKey, notification.elicitationId()));
        List<McpSchema.Root> roots = rootsByServer.getOrDefault(serverKey, List.of());
        syncSpec = syncSpec.capabilities(INTERACTIVE_CLIENT_CAPABILITIES).roots(roots);
        syncSpec = mcpSyncClientConfigurer.configure(namedClientMcpTransport.name(), syncSpec);
        McpSyncClient mcpSyncClient = syncSpec.requestTimeout(requestTimeout)
                .initializationTimeout(requestTimeout()).build();
        mcpSyncClient.initialize();
        return new McpSyncClientOps(mcpSyncClient, requestMeta);
    }

    private McpAsyncClientOps newAsync(NamedClientMcpTransport namedClientMcpTransport, Implementation implementation,
            Duration requestTimeout, UnaryOperator<Map<String, Object>> requestMeta) {
        logger.info("Creating ASYNC MCP client: name={}, transport={}",
                namedClientMcpTransport.name(), namedClientMcpTransport.transport().getClass().getSimpleName());
        String serverKey = namedClientMcpTransport.name();
        McpClient.AsyncSpec asyncSpec = McpClient.async(namedClientMcpTransport.transport())
                .clientInfo(implementation).requestTimeout(requestTimeout)
                .loggingConsumer(notification -> {
                    notificationStore.record(serverKey, McpNotificationStore.Event.of(
                            McpNotificationStore.Kind.LOGGING, describeLogging(notification), notification));
                    return Mono.empty();
                })
                .progressConsumer(notification -> {
                    notificationStore.record(serverKey, McpNotificationStore.Event.of(
                            McpNotificationStore.Kind.PROGRESS, describeProgress(notification), notification));
                    return Mono.empty();
                })
                .toolsChangeConsumer(tools -> {
                    notificationStore.record(serverKey, McpNotificationStore.Event.of(
                            McpNotificationStore.Kind.TOOLS_CHANGED,
                            "Tools list changed (" + tools.size() + ")", tools));
                    return Mono.empty();
                })
                .resourcesChangeConsumer(resources -> {
                    notificationStore.record(serverKey, McpNotificationStore.Event.of(
                            McpNotificationStore.Kind.RESOURCES_CHANGED,
                            "Resources list changed (" + resources.size() + ")", resources));
                    return Mono.empty();
                })
                .promptsChangeConsumer(prompts -> {
                    notificationStore.record(serverKey, McpNotificationStore.Event.of(
                            McpNotificationStore.Kind.PROMPTS_CHANGED,
                            "Prompts list changed (" + prompts.size() + ")", prompts));
                    return Mono.empty();
                })
                .sampling(request -> Mono.fromCallable(() -> awaitSampling(serverKey, request))
                        .subscribeOn(Schedulers.boundedElastic()))
                .elicitation(request -> Mono.fromCallable(() -> awaitElicitation(serverKey, request))
                        .subscribeOn(Schedulers.boundedElastic()))
                .urlElicitation(request -> Mono.fromCallable(() -> awaitElicitation(serverKey, request))
                        .subscribeOn(Schedulers.boundedElastic()))
                .elicitationCompleteConsumer(notification -> Mono.fromRunnable(() ->
                        notificationStore.completeUrlElicitation(serverKey, notification.elicitationId())));
        List<McpSchema.Root> roots = rootsByServer.getOrDefault(serverKey, List.of());
        asyncSpec = asyncSpec.capabilities(INTERACTIVE_CLIENT_CAPABILITIES).roots(roots);
        asyncSpec = mcpAsyncClientConfigurer.configure(namedClientMcpTransport.name(), asyncSpec);
        McpAsyncClient mcpAsyncClient = asyncSpec.requestTimeout(requestTimeout)
                .initializationTimeout(requestTimeout()).build();
        mcpAsyncClient.initialize().block();
        return new McpAsyncClientOps(mcpAsyncClient, requestMeta);
    }

    private static String describeLogging(McpSchema.LoggingMessageNotification n) {
        StringBuilder sb = new StringBuilder();
        if (n.level() != null) sb.append(n.level()).append(": ");
        if (n.logger() != null) sb.append("[").append(n.logger()).append("] ");
        sb.append(String.valueOf(n.data()));
        String s = sb.toString();
        return s.length() > 240 ? s.substring(0, 240) + "…" : s;
    }

    static String describeProgress(McpSchema.ProgressNotification notification) {
        StringBuilder sb = new StringBuilder("Progress");
        if (notification.progressToken() != null) sb.append(" [").append(notification.progressToken()).append("]");
        sb.append(": ").append(notification.progress());
        if (notification.total() != null) sb.append(" / ").append(notification.total());
        if (notification.message() != null && !notification.message().isBlank()) {
            sb.append(" ").append(notification.message());
        }
        return sb.toString();
    }

    private McpSchema.CreateMessageResult awaitSampling(String serverKey,
            McpSchema.CreateMessageRequest request) {
        long startNanos = System.nanoTime();
        CompletableFuture<McpSchema.CreateMessageResult> future =
                notificationStore.awaitSamplingResponse(serverKey, request, this.hitl.approvalWait());
        try {
            McpSchema.CreateMessageResult result = future.get(this.hitl.approvalWaitSeconds(), TimeUnit.SECONDS);
            recordServerHandler(SemanticConventions.METHOD_SAMPLING, serverKey, null, startNanos);
            return result;
        } catch (TimeoutException e) {
            recordServerHandler(SemanticConventions.METHOD_SAMPLING, serverKey, SemanticConventions.errorType(e),
                    startNanos);
            return settle(future, McpSchema.CreateMessageResult.builder()
                    .role(McpSchema.Role.ASSISTANT)
                    .content(new McpSchema.TextContent(
                            "No user response within " + this.hitl.approvalWaitSeconds() + " s."))
                    .model(MANUAL_SAMPLING_MODEL)
                    .stopReason(McpSchema.CreateMessageResult.StopReason.END_TURN)
                    .build());
        } catch (Exception e) {
            recordServerHandler(SemanticConventions.METHOD_SAMPLING, serverKey, SemanticConventions.errorType(e),
                    startNanos);
            return settle(future, McpSchema.CreateMessageResult.builder()
                    .role(McpSchema.Role.ASSISTANT)
                    .content(new McpSchema.TextContent("Error: " + e.getMessage()))
                    .model(MANUAL_SAMPLING_MODEL)
                    .stopReason(McpSchema.CreateMessageResult.StopReason.END_TURN)
                    .build());
        }
    }

    private McpSchema.ElicitResult awaitElicitation(String serverKey, McpSchema.ElicitRequest request) {
        long startNanos = System.nanoTime();
        CompletableFuture<McpSchema.ElicitResult> future =
                notificationStore.awaitElicitationResponse(serverKey, request, this.hitl.approvalWait());
        try {
            McpSchema.ElicitResult result = future.get(this.hitl.approvalWaitSeconds(), TimeUnit.SECONDS);
            recordServerHandler(SemanticConventions.METHOD_ELICITATION, serverKey, null, startNanos);
            return result;
        } catch (TimeoutException e) {
            recordServerHandler(SemanticConventions.METHOD_ELICITATION, serverKey, SemanticConventions.errorType(e),
                    startNanos);
            return settle(future, McpServerHitlToolGate.approvalExpired());
        } catch (Exception e) {
            recordServerHandler(SemanticConventions.METHOD_ELICITATION, serverKey, SemanticConventions.errorType(e),
                    startNanos);
            return settle(future, new McpSchema.ElicitResult(McpSchema.ElicitResult.Action.CANCEL, Map.of()));
        }
    }

    private static <T> T settle(CompletableFuture<T> future, T result) {
        future.complete(result);
        return result;
    }

    private void recordServerHandler(String method, String serverName, String errorType, long startNanos) {
        SemanticConventionMeters.mcpServerOperation(meterRegistry, SemanticConventionMeters.attributes()
                .with(SemanticConventions.MCP_METHOD_NAME, method)
                .with(SemanticConventions.ERROR_TYPE, errorType)
                .with(PlaygroundConventions.MCP_SERVER, serverName), System.nanoTime() - startNanos);
    }

    public void startMcpClient(McpServerInfo mcpServerInfo) {
        logger.info("Starting MCP client connection: serverName={}, transportType={}", mcpServerInfo.serverName(),
                mcpServerInfo.mcpTransportType());
        String key = clientKey(mcpServerInfo);
        toolListingPausedUntil.remove(key);

        Set<String> missing = findMissingEnv(mcpServerInfo);
        if (!missing.isEmpty()) {
            logger.info("MCP client gated by missing config: serverName={}, missing={}",
                    mcpServerInfo.serverName(), missing);
            statusCache.put(key, StatusEntry.missingConfig(missing));
            closePreviousClient(mcpServerInfo, key);
            return;
        }

        Implementation info = clientInfoFor(mcpServerInfo);
        try {
            McpClientOps mcpClientOps = new QuestionAwareClientOps(
                    newClientOps(mcpServerInfo, info, requestTimeout().plus(this.hitl.transportTimeout())),
                    questionAwareDeadline(mcpServerInfo.serverName()));
            McpClientOps previous = connectingMcpClientOpsMap.put(key, mcpClientOps);
            closeApprovalAwareClient(key);
            statusCache.put(key, StatusEntry.ok());
            refreshToolIndex(mcpServerInfo, mcpClientOps);
            recordLifecycle("connect", mcpServerInfo);
            sessionStarted(key);
            McpServerInfoService infoService = mcpServerInfoServiceProvider.getIfAvailable();
            if (infoService != null) infoService.markUsed(mcpServerInfo);
            if (previous != null) {
                logger.info("Replacing existing MCP client; closing previous: serverName={}",
                        mcpServerInfo.serverName());
                try {
                    previous.close();
                } catch (RuntimeException e) {
                    logger.error("Failed to close previous MCP client: serverName={}",
                            mcpServerInfo.serverName(), e);
                }
            }
        } catch (RuntimeException e) {
            if (isAuthorizationRequired(e)) {
                String authorizationUrl = authorizationUrlOf(mcpServerInfo);
                logger.info("MCP client awaiting OAuth authorization: serverName={}, authorizationUrl={}",
                        mcpServerInfo.serverName(), authorizationUrl);
                statusCache.put(key, StatusEntry.awaitingAuthorization(authorizationUrl));
                closePreviousClient(mcpServerInfo, key);
                recordLifecycle("awaiting_auth", mcpServerInfo);
                return;
            }
            Optional<McpOAuthRegistrationException> registrationFailure = oauthRegistrationFailure(e)
                    .map(failure -> new McpOAuthRegistrationException(safeErrorMessage(mcpServerInfo, failure),
                            failure));
            statusCache.put(key, StatusEntry.error(registrationFailure.map(Throwable::getMessage)
                    .orElseGet(() -> safeErrorMessage(mcpServerInfo, e))));
            recordLifecycle("error", mcpServerInfo);
            if (registrationFailure.isPresent()) throw registrationFailure.get();
            throw e;
        }
    }

    private static String authorizationUrlOf(McpServerInfo mcpServerInfo) {
        return "/oauth2/authorization/" + OAuthClientRegistrations.registrationId(mcpServerInfo);
    }

    private void closePreviousClient(McpServerInfo mcpServerInfo, String key) {
        McpClientOps previous = connectingMcpClientOpsMap.remove(key);
        if (previous == null) return;
        logger.info("Closing the previous MCP client: serverName={}",
                mcpServerInfo.serverName());
        evictToolIndex(mcpServerInfo);
        closeApprovalAwareClient(key);
        sessionEnded(key);
        try {
            previous.close();
        } catch (RuntimeException e) {
            logger.error("Failed to close previous MCP client: serverName={}", mcpServerInfo.serverName(), e);
        }
    }

    private static Optional<McpOAuthRegistrationException> oauthRegistrationFailure(Throwable error) {
        return CauseChain.first(error, McpOAuthRegistrationException.class);
    }

    private static String safeErrorMessage(McpServerInfo info, Throwable t) {
        String msg = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
        if (info == null) return msg;
        return SecretMasking.mask(msg, SecretMasking.collectFromTemplate(info.connectionAsJson()));
    }

    public StatusEntry catalogStatus(McpServerInfo mcpServerInfo) {
        Set<String> missing = findMissingEnv(mcpServerInfo);
        return missing.isEmpty() ? StatusEntry.OFFLINE : StatusEntry.missingConfig(missing);
    }

    public Set<String> findMissingEnv(McpServerInfo mcpServerInfo) {
        McpClientPropertiesService<?> propertiesService =
                this.typeMcpClientPropertiesServiceMap.get(mcpServerInfo.mcpTransportType());
        if (propertiesService == null) return Set.of();
        return propertiesService.findMissingEnv(this.objectMapper, mcpServerInfo.connectionAsJson());
    }

    private void recordLifecycle(String outcome, McpServerInfo mcpServerInfo) {
        meterRegistry.counter(PlaygroundConventions.MCP_CONNECTION,
                PlaygroundConventions.MCP_CONNECTION_OUTCOME, outcome,
                PlaygroundConventions.MCP_SERVER, mcpServerInfo.serverName(),
                SemanticConventions.NETWORK_TRANSPORT, transportOf(mcpServerInfo)).increment();
    }

    private void sessionStarted(String key) {
        Long previous = sessionStartNanos.put(key, System.nanoTime());
        if (previous != null) recordSession(key, previous);
    }

    private void sessionEnded(String key) {
        Long started = sessionStartNanos.remove(key);
        if (started != null) recordSession(key, started);
    }

    private void recordSession(String key, long startedNanos) {
        int separator = key.indexOf(':');
        String transport = separator < 0 ? null : key.substring(0, separator);
        SemanticConventionMeters.mcpClientSession(meterRegistry, SemanticConventionMeters.attributes()
                .with(SemanticConventions.NETWORK_TRANSPORT, SemanticConventions.networkTransport(transport))
                .with(SemanticConventions.NETWORK_PROTOCOL_NAME, SemanticConventions.networkProtocol(transport))
                .with(PlaygroundConventions.MCP_SERVER, separator < 0 ? key : key.substring(separator + 1)),
                System.nanoTime() - startedNanos);
    }

    private static String transportOf(McpServerInfo mcpServerInfo) {
        String transport = SemanticConventions.networkTransport(String.valueOf(mcpServerInfo.mcpTransportType()));
        return transport == null ? "" : transport;
    }

    private <T> T timePrimitive(String kind, McpServerInfo mcpServerInfo, Supplier<T> action) {
        return timePrimitive(kind, mcpServerInfo, null, action);
    }

    private <T> T timePrimitive(String kind, McpServerInfo mcpServerInfo, String toolName, Supplier<T> action) {
        long startNanos = System.nanoTime();
        String errorType = null;
        try {
            return action.get();
        } catch (RuntimeException e) {
            errorType = SemanticConventions.errorType(e);
            throw e;
        } finally {
            String transport = String.valueOf(mcpServerInfo.mcpTransportType());
            SemanticConventionMeters.mcpClientOperation(meterRegistry, SemanticConventionMeters.attributes()
                    .with(SemanticConventions.MCP_METHOD_NAME, SemanticConventions.mcpMethod(kind))
                    .with(SemanticConventions.GEN_AI_TOOL_NAME, toolName)
                    .with(SemanticConventions.NETWORK_TRANSPORT, SemanticConventions.networkTransport(transport))
                    .with(SemanticConventions.NETWORK_PROTOCOL_NAME, SemanticConventions.networkProtocol(transport))
                    .with(SemanticConventions.ERROR_TYPE, errorType)
                    .with(PlaygroundConventions.MCP_SERVER, mcpServerInfo.serverName()),
                    System.nanoTime() - startNanos);
        }
    }

    private static boolean isAuthorizationRequired(Throwable error) {
        return CauseChain.first(error, McpClientService::namesAuthorizationRequired).isPresent();
    }

    private static boolean namesAuthorizationRequired(Throwable failure) {
        String requiredName = ClientAuthorizationRequiredException.class.getSimpleName();
        return failure instanceof ClientAuthorizationRequiredException
                || failure.getClass().getName().endsWith(requiredName)
                || (failure.getMessage() != null && failure.getMessage().contains(requiredName));
    }

    public TestConnectionResult testConnection(McpServerInfo mcpServerInfo) {
        logger.info("Testing MCP client connection: serverName={}, transportType={}",
                mcpServerInfo.serverName(), mcpServerInfo.mcpTransportType());
        if (awaitsOAuthSignIn(mcpServerInfo)) return TestConnectionResult.failure(OAUTH_SIGN_IN_REQUIRED);
        McpSyncClient transientClient = null;
        try {
            McpClientTransport transport = buildMcpClientTransport(mcpServerInfo, false).transport();
            Implementation info =
                    new Implementation(mcpClientCommonProperties.getName() + TEST_CLIENT_INFIX
                            + mcpServerInfo.serverName(), mcpClientCommonProperties.getVersion());
            transientClient = McpClient.sync(transport).clientInfo(info)
                    .transportContextProvider(this::snapshotTransportContext)
                    .requestTimeout(mcpClientCommonProperties.getRequestTimeout()).build();
            transientClient.initialize();
            int toolCount = transientClient.listTools().tools().size();
            return TestConnectionResult.success(toolCount);
        } catch (Exception e) {
            String msg = safeErrorMessage(mcpServerInfo, e);
            logger.warn("Test connection failed: serverName={}, error={}", mcpServerInfo.serverName(), msg);
            return TestConnectionResult.failure(msg);
        } finally {
            if (transientClient != null) {
                try {
                    transientClient.close();
                } catch (RuntimeException ignore) {
                }
            }
        }
    }

    private boolean awaitsOAuthSignIn(McpServerInfo mcpServerInfo) {
        if (this.oauth2AuthorizedClientService == null
                || mcpServerInfo.mcpTransportType() == McpTransportType.STDIO) return false;
        McpConnectionSpec spec = McpConnectionSpec.from(mcpServerInfo.mcpTransportType(),
                mcpServerInfo.connectionAsJson());
        if (spec.oauth() == null) return false;
        return this.oauth2AuthorizedClientService.loadAuthorizedClient(
                OAuthClientRegistrations.registrationId(mcpServerInfo),
                McpOAuth2AuthorizationCodeRequestCustomizer.PRINCIPAL_NAME) == null;
    }

    public McpSchema.CallToolResult callToolOnce(McpServerInfo mcpServerInfo, String toolName,
            Map<String, Object> arguments) {
        McpSyncClient transientClient = null;
        try {
            McpClientTransport transport = buildMcpClientTransport(mcpServerInfo, false).transport();
            Implementation info = new Implementation(mcpClientCommonProperties.getName() + TEST_CLIENT_INFIX
                    + mcpServerInfo.serverName(), mcpClientCommonProperties.getVersion());
            transientClient = McpClient.sync(transport).clientInfo(info)
                    .transportContextProvider(this::snapshotTransportContext)
                    .requestTimeout(mcpClientCommonProperties.getRequestTimeout()).build();
            transientClient.initialize();
            return transientClient.callTool(McpSchema.CallToolRequest.builder().name(toolName)
                    .arguments(arguments == null ? Map.of() : arguments)
                    .meta(requestMetaFor(mcpServerInfo).apply(null)).build());
        } catch (RuntimeException e) {
            throw new IllegalStateException(safeErrorMessage(mcpServerInfo, e), e);
        } finally {
            if (transientClient != null) {
                try {
                    transientClient.close();
                } catch (RuntimeException ignore) {
                }
            }
        }
    }

    public StatusEntry getStatus(McpServerInfo mcpServerInfo) {
        return statusCache.getOrDefault(clientKey(mcpServerInfo), StatusEntry.OFFLINE);
    }

    public Map<String, StatusEntry> snapshotStatuses() {
        return Map.copyOf(statusCache);
    }

    public StatusEntry pingAndUpdateStatus(McpServerInfo mcpServerInfo) {
        String key = clientKey(mcpServerInfo);
        McpClientOps ops = connectingMcpClientOpsMap.get(key);
        if (ops == null) {
            StatusEntry existing = statusCache.get(key);
            if (existing != null && existing.status() != ServerStatus.OK
                    && existing.status() != ServerStatus.OFFLINE) {
                return existing;
            }
            statusCache.remove(key);
            return StatusEntry.OFFLINE;
        }
        return timePrimitive("ping", mcpServerInfo, () -> {
            try {
                ops.ping();
                StatusEntry ok = StatusEntry.ok();
                statusCache.put(key, ok);
                return ok;
            } catch (RuntimeException e) {
                String msg = safeErrorMessage(mcpServerInfo, e);
                StatusEntry err = StatusEntry.error(msg);
                statusCache.put(key, err);
                return err;
            }
        });
    }

    public Object pingMcpClient(McpServerInfo mcpServerInfo) {
        logger.info("Pinging MCP client: serverName={}", mcpServerInfo.serverName());
        return timePrimitive("ping", mcpServerInfo, () ->
                Optional.ofNullable(connectingMcpClientOpsMap.get(clientKey(mcpServerInfo)))
                        .map(McpClientOps::ping)
                        .orElseThrow());
    }

    public void stopMcpClient(McpServerInfo mcpServerInfo) {
        String key = clientKey(mcpServerInfo);
        McpClientOps mcpClientOps = connectingMcpClientOpsMap.get(key);
        logger.info("Stopping MCP client: serverName={}, mcpClientOps={}", mcpServerInfo.serverName(), mcpClientOps);
        statusCache.put(key, StatusEntry.OFFLINE);
        serversWithToolsLeftOut.remove(key);
        toolListingPausedUntil.remove(key);
        evictToolIndex(mcpServerInfo);
        closeApprovalAwareClient(key);
        if (Objects.nonNull(mcpClientOps)) {
            mcpClientOps.close();
            recordLifecycle("disconnect", mcpServerInfo);
            sessionEnded(key);
        }
    }

    public void disconnectMcpClient(McpServerInfo mcpServerInfo) {
        stopMcpClient(mcpServerInfo);
        this.connectingMcpClientOpsMap.remove(clientKey(mcpServerInfo));
    }

    private void closeApprovalAwareClient(String key) {
        ApprovalAwareClient approvalAware = this.approvalAwareClientOpsMap.remove(key);
        if (approvalAware == null) return;
        try {
            approvalAware.retire();
        } catch (RuntimeException e) {
            logger.warn("Failed to close approval-aware MCP client: key={}", key, e);
        }
    }

    static final class ApprovalAwareClient {

        private final McpClientOps ops;
        private int inFlight;
        private boolean retired;

        ApprovalAwareClient(McpClientOps ops) {
            this.ops = ops;
        }

        McpClientOps ops() {
            return this.ops;
        }

        synchronized boolean acquire() {
            if (this.retired) return false;
            this.inFlight++;
            return true;
        }

        synchronized void release() {
            this.inFlight--;
            closeWhenRetiredAndIdle();
        }

        synchronized void retire() {
            this.retired = true;
            closeWhenRetiredAndIdle();
        }

        private void closeWhenRetiredAndIdle() {
            if (this.retired && this.inFlight == 0) this.ops.close();
        }

    }

    private Optional<McpSchema.CallToolResult> callThroughApprovalAwareClient(McpServerInfo mcpServerInfo,
            String toolName, Map<String, Object> args, Map<String, Object> meta) {
        ApprovalAwareClient client = approvalAwareClientOps(mcpServerInfo);
        while (!client.acquire()) {
            client = approvalAwareClientOps(mcpServerInfo);
        }
        try {
            return Optional.ofNullable(client.ops().callTool(toolName, args, meta));
        } finally {
            client.release();
        }
    }

    private boolean awaitsHumanApproval(McpServerInfo mcpServerInfo, String toolName, Map<String, Object> meta) {
        if (meta == null || !Boolean.TRUE.equals(meta.get(McpServerHitlToolGate.INTERACTIVE_HITL_META_KEY))) {
            return false;
        }
        if (!isBuiltInServer(mcpServerInfo)) return false;
        if (ManagementToolNames.isReserved(toolName)) return true;
        ToolSpecService toolSpecService = this.toolSpecServiceProvider.getIfAvailable();
        return toolSpecService != null && toolSpecService.requiresApproval(toolName);
    }

    private ApprovalAwareClient approvalAwareClientOps(McpServerInfo mcpServerInfo) {
        return this.approvalAwareClientOpsMap.computeIfAbsent(clientKey(mcpServerInfo), key -> {
            McpServerInfo current = currentBuiltInServerInfo(mcpServerInfo);
            Implementation info = clientInfoFor(current);
            logger.info("Creating approval-aware MCP client: serverName={}, requestTimeout={}",
                    current.serverName(), this.hitl.transportTimeout());
            return new ApprovalAwareClient(
                    newClientOps(current, info, this.hitl.transportTimeout()));
        });
    }

    private McpServerInfo currentBuiltInServerInfo(McpServerInfo requested) {
        McpServerInfoService infoService = this.mcpServerInfoServiceProvider.getIfAvailable();
        McpServerInfo builtIn = infoService == null ? null : infoService.getDefaultMcpServerInfo();
        return builtIn == null ? requested : builtIn;
    }

    public Optional<McpToolSource> lookupToolSource(String toolName) {
        if (toolName == null || toolName.isBlank()) return Optional.empty();
        return Optional.ofNullable(toolNameToSource.get(toolName));
    }

    void refreshToolIndex(McpServerInfo mcpServerInfo, McpClientOps ops) {
        String serverName = mcpServerInfo.serverName();
        String transport = String.valueOf(mcpServerInfo.mcpTransportType());
        try {
            List<McpSchema.Tool> tools = ops.listTools();
            if (tools == null) return;
            evictToolIndex(mcpServerInfo);
            cachedToolLists.put(clientKey(mcpServerInfo), tools);
            McpToolRiskEvaluator riskEvaluator = this.riskEvaluatorProvider.getIfAvailable();
            for (McpSchema.Tool tool : tools) {
                if (tool.name() == null || tool.name().isBlank()) continue;
                McpToolSource source = new McpToolSource(serverName, transport,
                        evaluateRiskQuietly(riskEvaluator, mcpServerInfo, tool));
                McpToolSource previous = toolNameToSource.put(tool.name(), source);
                if (previous != null && !previous.serverName().equals(serverName)) {
                    logger.warn("MCP tool name collision: tool={} previousServer={} newServer={}",
                            tool.name(), previous.serverName(), serverName);
                }
            }
        } catch (RuntimeException e) {
            logger.warn("Failed to index MCP tools for observability: serverName={}, error={}",
                    serverName, e.getMessage());
        }
    }

    private String evaluateRiskQuietly(McpToolRiskEvaluator riskEvaluator,
            McpServerInfo mcpServerInfo, McpSchema.Tool tool) {
        if (riskEvaluator == null) return null;
        try {
            return levelName(riskEvaluator.evaluateTool(mcpServerInfo, tool.name(),
                    tool.description(), null).finalLevel());
        } catch (RuntimeException e) {
            logger.warn("Tool risk evaluation failed: serverName={}, tool={}, error={}",
                    mcpServerInfo.serverName(), tool.name(), e.getMessage());
            return null;
        }
    }

    private static String levelName(RiskLevel level) {
        return level == null ? null : level.name();
    }

    private void evictToolIndex(McpServerInfo mcpServerInfo) {
        String serverName = mcpServerInfo.serverName();
        toolNameToSource.entrySet().removeIf(e -> serverName.equals(e.getValue().serverName()));
        cachedToolLists.remove(clientKey(mcpServerInfo));
    }

    public Optional<List<McpSchema.Tool>> cachedToolList(McpServerInfo mcpServerInfo) {
        return Optional.ofNullable(cachedToolLists.get(clientKey(mcpServerInfo)));
    }

    public Optional<ServerCapabilities> getServerCapabilitiesAsOpt(McpServerInfo mcpServerInfo) {
        return timePrimitive("capabilities", mcpServerInfo, () ->
                Optional.ofNullable(connectingMcpClientOpsMap.get(clientKey(mcpServerInfo)))
                        .map(McpClientOps::capabilities));
    }

    public Optional<List<McpSchema.Tool>> getToolListAsOpt(McpServerInfo mcpServerInfo) {
        return timePrimitive("tools.list", mcpServerInfo, () -> {
            String key = clientKey(mcpServerInfo);
            Optional<List<McpSchema.Tool>> tools = Optional.ofNullable(connectingMcpClientOpsMap.get(key))
                    .map(McpClientOps::listTools);
            tools.ifPresent(list -> cachedToolLists.put(key, list));
            return tools;
        });
    }

    public Optional<List<McpSchema.Resource>> getResourceListAsOpt(McpServerInfo mcpServerInfo) {
        return timePrimitive("resources.list", mcpServerInfo, () ->
                Optional.ofNullable(connectingMcpClientOpsMap.get(clientKey(mcpServerInfo)))
                        .map(McpClientOps::listResources));
    }

    public Optional<McpSchema.ReadResourceResult> readResourceAsOpt(McpServerInfo mcpServerInfo, String uri) {
        logger.info("Reading MCP resource: serverName={}, uri={}", mcpServerInfo.serverName(), uri);
        return timePrimitive("resources.read", mcpServerInfo, () ->
                Optional.ofNullable(connectingMcpClientOpsMap.get(clientKey(mcpServerInfo)))
                        .map(ops -> ops.readResource(uri)));
    }

    public Optional<List<McpSchema.ResourceTemplate>> getResourceTemplateListAsOpt(McpServerInfo mcpServerInfo) {
        return timePrimitive("resources.templates", mcpServerInfo, () ->
                Optional.ofNullable(connectingMcpClientOpsMap.get(clientKey(mcpServerInfo)))
                        .map(McpClientOps::listResourceTemplates));
    }

    public Optional<List<McpSchema.Prompt>> getPromptListAsOpt(McpServerInfo mcpServerInfo) {
        return timePrimitive("prompts.list", mcpServerInfo, () ->
                Optional.ofNullable(connectingMcpClientOpsMap.get(clientKey(mcpServerInfo)))
                        .map(McpClientOps::listPrompts));
    }

    public Optional<McpSchema.GetPromptResult> getPromptAsOpt(McpServerInfo mcpServerInfo, String name,
            Map<String, Object> args) {
        logger.info("Getting MCP prompt: serverName={}, name={}", mcpServerInfo.serverName(), name);
        return timePrimitive("prompts.get", mcpServerInfo, () ->
                Optional.ofNullable(connectingMcpClientOpsMap.get(clientKey(mcpServerInfo)))
                        .map(ops -> ops.getPrompt(name, args)));
    }

    public boolean setLoggingLevel(McpServerInfo mcpServerInfo, McpSchema.LoggingLevel level) {
        return timePrimitive("logging.set_level", mcpServerInfo, () -> {
            McpClientOps ops = connectingMcpClientOpsMap.get(clientKey(mcpServerInfo));
            if (ops == null) return false;
            ops.setLoggingLevel(level);
            return true;
        });
    }

    public List<McpSchema.Root> getRoots(McpServerInfo mcpServerInfo) {
        return new ArrayList<>(rootsByServer.getOrDefault(mcpServerInfo.serverName(), List.of()));
    }

    public void addRoot(McpServerInfo mcpServerInfo, McpSchema.Root root) {
        timePrimitive("roots.add", mcpServerInfo, () -> {
            List<McpSchema.Root> roots = rootsByServer.computeIfAbsent(mcpServerInfo.serverName(),
                    serverName -> new CopyOnWriteArrayList<>());
            if (roots.stream().anyMatch(existing -> existing.uri().equals(root.uri()))) {
                throw new IllegalArgumentException("A root with this URI is already configured: " + root.uri());
            }
            McpClientOps ops = connectingMcpClientOpsMap.get(clientKey(mcpServerInfo));
            if (ops != null) {
                ops.addRoot(root);
            }
            roots.add(root);
            return null;
        });
    }

    public void removeRoot(McpServerInfo mcpServerInfo, String rootUri) {
        timePrimitive("roots.remove", mcpServerInfo, () -> {
            McpClientOps ops = connectingMcpClientOpsMap.get(clientKey(mcpServerInfo));
            if (ops != null) {
                ops.removeRoot(rootUri);
            }
            List<McpSchema.Root> roots = rootsByServer.get(mcpServerInfo.serverName());
            if (roots != null) roots.removeIf(root -> rootUri.equals(root.uri()));
            return null;
        });
    }

    public List<McpNotificationStore.Event> snapshotEvents(McpServerInfo mcpServerInfo) {
        return notificationStore.snapshot(mcpServerInfo.serverName());
    }

    public Runnable subscribeNotifications(McpServerInfo mcpServerInfo,
            Consumer<McpNotificationStore.Event> listener) {
        return notificationStore.subscribe(mcpServerInfo.serverName(), listener);
    }

    public Runnable subscribePendingChange(McpServerInfo mcpServerInfo, Runnable listener) {
        return notificationStore.subscribePendingChange(mcpServerInfo.serverName(), listener);
    }

    public void clearEvents(McpServerInfo mcpServerInfo) {
        notificationStore.clear(mcpServerInfo.serverName());
    }

    public List<McpNotificationStore.PendingSampling> snapshotPendingSamplings(McpServerInfo mcpServerInfo) {
        return notificationStore.snapshotPendingSamplings(mcpServerInfo.serverName());
    }

    public List<McpNotificationStore.PendingElicitation> snapshotPendingElicitations(McpServerInfo mcpServerInfo) {
        return notificationStore.snapshotPendingElicitations(mcpServerInfo.serverName());
    }

    public void completeSampling(McpServerInfo mcpServerInfo, String pendingId,
            McpSchema.CreateMessageResult result) {
        notificationStore.completeSampling(mcpServerInfo.serverName(), pendingId, result);
    }

    public void respondToSampling(McpServerInfo mcpServerInfo, String pendingId, String responseText) {
        completeSampling(mcpServerInfo, pendingId, manualSamplingResult(responseText == null ? "" : responseText,
                McpSchema.CreateMessageResult.StopReason.END_TURN));
    }

    public void declineSampling(McpServerInfo mcpServerInfo, String pendingId) {
        completeSampling(mcpServerInfo, pendingId, manualSamplingResult("User declined.",
                McpSchema.CreateMessageResult.StopReason.STOP_SEQUENCE));
    }

    private static McpSchema.CreateMessageResult manualSamplingResult(String text,
            McpSchema.CreateMessageResult.StopReason stopReason) {
        return McpSchema.CreateMessageResult.builder()
                .role(McpSchema.Role.ASSISTANT)
                .content(new McpSchema.TextContent(text))
                .model(MANUAL_SAMPLING_MODEL)
                .stopReason(stopReason)
                .build();
    }

    public void completeElicitation(McpServerInfo mcpServerInfo, String pendingId,
            McpSchema.ElicitResult result) {
        notificationStore.completeElicitation(mcpServerInfo.serverName(), pendingId, result);
    }

    public enum CallSource {
        INSPECTOR, MANAGEMENT;

        public String tag() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public Optional<McpSchema.CallToolResult> callTool(McpServerInfo mcpServerInfo, String toolName,
            Map<String, Object> args, Map<String, Object> meta) {
        return callTool(mcpServerInfo, toolName, args, meta, CallSource.INSPECTOR);
    }

    public Optional<McpSchema.CallToolResult> callTool(McpServerInfo mcpServerInfo, String toolName,
            Map<String, Object> args, Map<String, Object> meta, CallSource source) {
        String sourceTag = source.tag();
        return timePrimitive("tools.call", mcpServerInfo, toolName, () -> {
            String cid = UUID.randomUUID().toString().substring(0, 8);
            Set<String> secrets = SecretMasking.collectFromTemplate(mcpServerInfo.connectionAsJson());
            logger.info("mcp.tool.start cid={} server={} tool={} via={}",
                    cid, mcpServerInfo.serverName(), toolName, sourceTag);
            long startNs = System.nanoTime();
            McpClientOps connected = connectingMcpClientOpsMap.get(clientKey(mcpServerInfo));
            boolean approvalCall = connected != null && awaitsHumanApproval(mcpServerInfo, toolName, meta);
            Duration callTimeout = approvalCall ? this.hitl.transportTimeout() : requestTimeout();
            Supplier<Optional<McpSchema.CallToolResult>> invocation = () -> approvalCall
                    ? callThroughApprovalAwareClient(mcpServerInfo, toolName, args, meta)
                    : Optional.ofNullable(connected).map(mcpClientOps -> mcpClientOps.callTool(toolName, args, meta));
            try {
                Optional<McpSchema.CallToolResult> result = UrlElicitationRequired.callAfterRequiredLinks(invocation,
                        requiredLink -> awaitElicitation(mcpServerInfo.serverName(), requiredLink));
                long durMs = (System.nanoTime() - startNs) / 1_000_000L;
                boolean ok = result.map(r -> !Boolean.TRUE.equals(r.isError())).orElse(false);
                logger.info("mcp.tool.done cid={} server={} tool={} durationMs={} ok={} via={}",
                        cid, mcpServerInfo.serverName(), toolName, durMs, ok, sourceTag);
                McpServerInfoService infoService = mcpServerInfoServiceProvider.getIfAvailable();
                if (infoService != null) infoService.markUsed(mcpServerInfo);
                return result;
            } catch (RuntimeException e) {
                long durMs = (System.nanoTime() - startNs) / 1_000_000L;
                String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                logger.warn("mcp.tool.crash cid={} server={} tool={} durationMs={} via={} error={}",
                        cid, mcpServerInfo.serverName(), toolName, durMs, sourceTag,
                        SecretMasking.mask(msg, secrets));
                if (isTimeout(e)) {
                    throw new IllegalStateException("No response from the server within "
                            + callTimeout.toSeconds() + " s (MCP client request timeout).", e);
                }
                throw e;
            }
        });
    }

    public List<ToolCallbackProvider> buildToolCallbackProviders(McpServerInfo... mcpServerInfos) {
        return Arrays.stream(mcpServerInfos)
                .flatMap(info -> Optional.ofNullable(connectingMcpClientOpsMap.get(clientKey(info)))
                        .flatMap(ops -> listToolCallbacks(info, ops)).stream())
                .map(wrapped -> (ToolCallbackProvider) () -> wrapped)
                .toList();
    }

    Optional<ToolCallback[]> listToolCallbacks(McpServerInfo info, McpClientOps ops) {
        if (toolListingIsPaused(info)) return Optional.empty();
        try {
            return toolsListed(info, wrapToolCallbacks(info, ops));
        } catch (RuntimeException e) {
            if (isAuthorizationRequired(e)) return awaitAuthorization(info, e);
            if (isUnreachable(e)) return leaveToolsOut(info, e);
            return listToolCallbacksOnTheRenewedSession(info, ops);
        }
    }

    private Optional<ToolCallback[]> awaitAuthorization(McpServerInfo info, RuntimeException failure) {
        StatusEntry previous = this.statusCache.put(clientKey(info),
                StatusEntry.awaitingAuthorization(authorizationUrlOf(info)));
        if (previous == null || previous.status() != ServerStatus.AWAITING_AUTHORIZATION) {
            recordLifecycle("awaiting_auth", info);
        }
        return leaveToolsOut(info, failure);
    }

    private Optional<ToolCallback[]> listToolCallbacksOnTheRenewedSession(McpServerInfo info, McpClientOps ops) {
        try {
            return toolsListed(info, wrapToolCallbacks(info, ops));
        } catch (RuntimeException e) {
            return leaveToolsOut(info, e);
        }
    }

    private Optional<ToolCallback[]> toolsListed(McpServerInfo info, ToolCallback[] callbacks) {
        this.toolListingPausedUntil.remove(clientKey(info));
        if (this.serversWithToolsLeftOut.remove(clientKey(info))) {
            logger.info("MCP server {} lists its tools again", info.serverName());
        }
        return Optional.of(callbacks);
    }

    private boolean toolListingIsPaused(McpServerInfo info) {
        Instant pausedUntil = this.toolListingPausedUntil.get(clientKey(info));
        return pausedUntil != null && this.clock.instant().isBefore(pausedUntil);
    }

    private Optional<ToolCallback[]> leaveToolsOut(McpServerInfo info, RuntimeException failure) {
        if (isTimeout(failure)) {
            this.toolListingPausedUntil.put(clientKey(info),
                    this.clock.instant().plus(TOOL_LISTING_PAUSE_AFTER_TIMEOUT));
        }
        if (this.serversWithToolsLeftOut.add(clientKey(info))) {
            logger.warn("Leaving out the tools of MCP server {} until it lists them again: {}", info.serverName(),
                    safeErrorMessage(info, failure));
        }
        return Optional.empty();
    }

    private ToolCallback[] wrapToolCallbacks(McpServerInfo info, McpClientOps ops) {
        Set<String> secrets = SecretMasking.collectFromTemplate(info.connectionAsJson());
        boolean selfLoopback = isSelfLoopback(info.serverName());
        QuestionAwareDeadline deadline = ops instanceof QuestionAwareClientOps questionAware
                ? questionAware.deadline() : questionAwareDeadline(info.serverName());
        return Arrays.stream(ops.toolCallbackProvider().getToolCallbacks())
                .filter(callback -> !selfLoopback
                        || !ManagementToolNames.isReserved(callback.getToolDefinition().name()))
                .map(callback -> (ToolCallback) new LoggingMcpToolCallback(callback, info.serverName(), secrets,
                        riskFinalOf(callback), requiredLink -> awaitElicitation(info.serverName(), requiredLink),
                        deadline))
                .toArray(ToolCallback[]::new);
    }

    private String riskFinalOf(ToolCallback cb) {
        if (cb.getToolDefinition() == null) return null;
        McpToolSource source = toolNameToSource.get(cb.getToolDefinition().name());
        return source == null ? null : source.riskFinal();
    }

    public void deleteConnectingMcpServer(McpServerInfo mcpServerInfo) {
        logger.info("Deleting MCP client connection: serverName={}", mcpServerInfo.serverName());
        stopMcpClient(mcpServerInfo);
        String key = clientKey(mcpServerInfo);
        this.connectingMcpClientOpsMap.remove(key);
        this.statusCache.remove(key);
        this.rootsByServer.remove(mcpServerInfo.serverName());
        this.notificationStore.removeServer(mcpServerInfo.serverName());
        if (this.oauth2AuthorizedClientService != null) {
            this.oauth2AuthorizedClientService.removeAuthorizedClient(
                    OAuthClientRegistrations.registrationId(mcpServerInfo),
                    McpOAuth2AuthorizationCodeRequestCustomizer.PRINCIPAL_NAME);
        }
    }

    public boolean isConnecting(McpServerInfo mcpServerInfo) {
        return this.connectingMcpClientOpsMap.containsKey(clientKey(mcpServerInfo));
    }

    public boolean leavesToolsOut(McpServerInfo mcpServerInfo) {
        return this.serversWithToolsLeftOut.contains(clientKey(mcpServerInfo));
    }

    private String clientKey(McpServerInfo mcpServerInfo) {
        return mcpServerInfo.mcpTransportType() + ":" + mcpServerInfo.serverName();
    }

    private NamedClientMcpTransport buildMcpClientTransport(McpServerInfo mcpServerInfo) {
        return buildMcpClientTransport(mcpServerInfo, true);
    }

    private NamedClientMcpTransport buildMcpClientTransport(McpServerInfo mcpServerInfo,
            boolean presentsLoopbackProof) {
        String registrationId = OAuthClientRegistrations.registrationId(mcpServerInfo);
        return new NamedClientMcpTransport(mcpServerInfo.serverName(),
                this.typeMcpClientPropertiesServiceMap.get(mcpServerInfo.mcpTransportType())
                        .buildClientTransport(this.objectMapper, mcpServerInfo.connectionAsJson(),
                                registrationId, this.oauth2ClientManager,
                                requestCustomizer(mcpServerInfo, presentsLoopbackProof)));
    }

    private McpTransportContext snapshotTransportContext() {
        Map<String, Object> metadata = new LinkedHashMap<>(McpLoopbackIdentity.mdcMetadata());
        metadata.putAll(this.tracePropagation.snapshot());
        return McpTransportContexts.of(metadata);
    }

    private McpSyncHttpClientRequestCustomizer requestCustomizer(McpServerInfo mcpServerInfo,
            boolean presentsLoopbackProof) {
        boolean ownServer = isBuiltInServer(mcpServerInfo);
        McpSyncHttpClientRequestCustomizer trace = this.tracePropagation.headerCustomizer(ownServer);
        if (!ownServer) return trace;
        McpSyncHttpClientRequestCustomizer identity = McpLoopbackIdentity.headerCustomizer();
        McpSyncHttpClientRequestCustomizer proof = this.loopbackProof.headerCustomizer();
        return (request, method, uri, body, context) -> {
            trace.customize(request, method, uri, body, context);
            identity.customize(request, method, uri, body, context);
            if (presentsLoopbackProof) proof.customize(request, method, uri, body, context);
        };
    }

    private static boolean isTimeout(Throwable error) {
        return CauseChain.holds(error, TimeoutException.class);
    }

    private static boolean isUnreachable(Throwable error) {
        return CauseChain.holds(error, IOException.class) || isTimeout(error);
    }

    private boolean isBuiltInServer(McpServerInfo mcpServerInfo) {
        McpServerInfoService infoService = this.mcpServerInfoServiceProvider.getIfAvailable();
        if (infoService == null) return false;
        McpServerInfo builtIn = infoService.getDefaultMcpServerInfo();
        return builtIn != null && builtIn.serverName().equals(mcpServerInfo.serverName())
                && builtIn.mcpTransportType() == mcpServerInfo.mcpTransportType()
                && sameAddress(builtIn, mcpServerInfo);
    }

    private static boolean sameAddress(McpServerInfo builtIn, McpServerInfo candidate) {
        if (Objects.equals(builtIn.connectionAsJson(), candidate.connectionAsJson())) return true;
        String builtInAddress = addressOf(builtIn);
        return builtInAddress != null && builtInAddress.equals(addressOf(candidate));
    }

    private static String addressOf(McpServerInfo info) {
        try {
            McpConnectionSpec spec = McpConnectionSpec.from(info.mcpTransportType(), info.connectionAsJson());
            String address = McpEndpointPath.address(spec.url(), spec.endpoint());
            if (address == null || address.isBlank()) return null;
            String trimmed = address.trim().toLowerCase(Locale.ROOT);
            return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
        } catch (RuntimeException e) {
            return null;
        }
    }

    @EventListener
    public void onOAuthAuthorized(McpOAuthAuthorizedEvent event) {
        String regId = event.getRegistrationId();
        McpServerInfoService infoService = mcpServerInfoServiceProvider.getIfAvailable();
        if (infoService == null) return;
        infoService.read().stream()
                .filter(server -> regId.equals(OAuthClientRegistrations.registrationId(server)))
                .findFirst()
                .ifPresent(server -> {
                    meterRegistry.counter(PlaygroundConventions.MCP_OAUTH_AUTHORIZATION,
                            PlaygroundConventions.MCP_SERVER, server.serverName()).increment();
                    StatusEntry currentStatus = getStatus(server);
                    if (currentStatus.status() != ServerStatus.AWAITING_AUTHORIZATION) return;
                    logger.info("OAuth authorized for serverName={}; restarting MCP client",
                            server.serverName());
                    try {
                        startMcpClient(server);
                    } catch (RuntimeException e) {
                        logger.warn("Restart after OAuth authorization failed for {}: {}",
                                server.serverName(), e.getMessage());
                    }
                });
    }

    public List<OAuthSnapshot> snapshotOAuthState() {
        McpServerInfoService infoService = mcpServerInfoServiceProvider.getIfAvailable();
        if (infoService == null) return List.of();
        List<OAuthSnapshot> out = new ArrayList<>();
        for (McpServerInfo server : infoService.read()) {
            String regId = OAuthClientRegistrations.registrationId(server);
            if (regId == null) continue;
            StatusEntry status = getStatus(server);
            Long expiresAtMs = null;
            boolean hasRefresh = false;
            if (oauth2AuthorizedClientService != null) {
                OAuth2AuthorizedClient client =
                        oauth2AuthorizedClientService.loadAuthorizedClient(
                                regId, McpOAuth2AuthorizationCodeRequestCustomizer.PRINCIPAL_NAME);
                if (client != null) {
                    if (client.getAccessToken() != null && client.getAccessToken().getExpiresAt() != null) {
                        expiresAtMs = client.getAccessToken().getExpiresAt().toEpochMilli();
                    }
                    hasRefresh = client.getRefreshToken() != null;
                }
            }
            out.add(new OAuthSnapshot(server.serverName(),
                    String.valueOf(server.mcpTransportType()),
                    status.status().name(),
                    status.authorizationUrl(),
                    expiresAtMs, hasRefresh));
        }
        return out;
    }

    public record OAuthSnapshot(String serverName, String transport, String status,
                                String authorizationUrl, Long accessTokenExpiresAtMs,
                                boolean hasRefreshToken) {}

    @EventListener(ContextClosedEvent.class)
    public void shutdownAllMcpClients() {
        logger.info("Shutting down all MCP clients. currentActiveClientCount={}", connectingMcpClientOpsMap.size());
        this.connectingMcpClientOpsMap.forEach((key, mcpClientOps) -> {
            closeApprovalAwareClient(key);
            try {
                mcpClientOps.close();
            } catch (RuntimeException e) {
                logger.error("Error closing MCP client: key={}", key, e);
            }
        });
    }

}

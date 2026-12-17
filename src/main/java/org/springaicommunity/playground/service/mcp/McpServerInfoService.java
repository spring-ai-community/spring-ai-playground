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
package org.springaicommunity.playground.service.mcp;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springaicommunity.playground.SpringAiPlaygroundOptions;
import org.springaicommunity.playground.service.SharedDataReader;
import org.springaicommunity.playground.service.mcp.McpServerAuthTokenService.AccessMode;
import org.springaicommunity.playground.service.mcp.McpServerAuthTokenService.AuthTokenChangedEvent;
import org.springaicommunity.playground.service.mcp.McpServerAuthTokenService.AuthTokenChangingEvent;
import org.springaicommunity.playground.service.mcp.catalog.McpCatalogEntry;
import org.springaicommunity.playground.service.mcp.catalog.McpCatalogService;
import org.springaicommunity.playground.service.mcp.client.HttpConnectionParametersWithExtras;
import org.springaicommunity.playground.service.mcp.client.McpClientPropertiesService;
import org.springaicommunity.playground.service.mcp.client.McpClientService;
import org.springaicommunity.playground.service.mcp.client.McpConnectionSpec;
import org.springaicommunity.playground.service.mcp.client.McpEndpointPath;
import org.springaicommunity.playground.service.mcp.client.McpStreamableEndpoint;
import org.springaicommunity.playground.service.mcp.client.McpTransportType;
import org.springaicommunity.playground.service.oauth.McpClientRegistrationRepository;
import org.springaicommunity.playground.service.oauth.McpOAuthAutomaticClient;
import org.springaicommunity.playground.service.oauth.McpOAuthAutomaticRegistrationService;
import org.springaicommunity.playground.service.oauth.OAuthClientRegistrations;
import org.springaicommunity.playground.service.util.EnvVarResolver;
import org.springaicommunity.playground.service.util.SecretMasking;
import org.springframework.ai.mcp.client.common.autoconfigure.properties.McpStreamableHttpClientProperties;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.web.server.context.WebServerInitializedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class McpServerInfoService implements SharedDataReader<List<McpServerInfo>>,
        ApplicationListener<WebServerInitializedEvent> {

    private static final Logger logger = LoggerFactory.getLogger(McpServerInfoService.class);

    private static final Pattern PATH_SAFE_SERVER_NAME_PATTERN = Pattern.compile("[A-Za-z0-9._-]+");

    private final ObjectMapper objectMapper;
    private final Map<McpTransportType, Map<String, McpServerInfo>> typeMcpServerInfosMap;
    private final McpClientService mcpClientService;
    private final McpCatalogService mcpCatalogService;
    private final ObjectProvider<McpServerInfoPersistenceService> mcpServerInfoPersistenceServiceProvider;
    private final McpClientRegistrationRepository mcpClientRegistrationRepository;
    private final McpOAuthAutomaticRegistrationService automaticOAuthRegistration;
    private final String defaultMcpServerName;
    private final String builtInServerDescription;
    private final McpServerAuthTokenService authTokenService;
    private final boolean stdioServerMode;
    private final ThreadLocal<Boolean> skipPersist = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private volatile boolean applicationReady = false;
    private volatile int serverPort;
    private McpServerInfo defaultMcpServerInfo;

    public McpServerInfoService(ObjectMapper objectMapper, McpClientPropertiesService<?>[] mcpClientPropertiesServices,
            McpClientService mcpClientService, McpCatalogService mcpCatalogService,
            ObjectProvider<McpServerInfoPersistenceService> mcpServerInfoPersistenceServiceProvider,
            McpClientRegistrationRepository mcpClientRegistrationRepository,
            McpOAuthAutomaticRegistrationService automaticOAuthRegistration,
            @Value("${server.port:8282}") int serverPort, McpServerProperties mcpServerProperties,
            SpringAiPlaygroundOptions playgroundOptions, McpServerAuthTokenService authTokenService) {
        this.objectMapper = objectMapper;
        this.mcpClientService = mcpClientService;
        this.mcpCatalogService = mcpCatalogService;
        this.mcpServerInfoPersistenceServiceProvider = mcpServerInfoPersistenceServiceProvider;
        this.mcpClientRegistrationRepository = mcpClientRegistrationRepository;
        this.automaticOAuthRegistration = automaticOAuthRegistration;
        this.defaultMcpServerName = playgroundOptions.builtInMcpServer().name();
        this.builtInServerDescription = playgroundOptions.builtInMcpServer().description();
        this.authTokenService = authTokenService;
        // Stdio transport has no HTTP /mcp to self-introspect; the loopback client must no-op (else boot crashes).
        this.stdioServerMode = mcpServerProperties.isStdio();
        if (authTokenService.accessMode() == AccessMode.NONE && !this.stdioServerMode
                && mcpServerProperties.isEnabled())
            logger.warn("Built-in MCP server accepts unauthenticated requests on /mcp: "
                    + "set " + McpServerAuthTokenService.PROPERTY_NAME + " or pick Bearer token in the "
                    + "MCP Server settings drawer to require a bearer token.");
        this.typeMcpServerInfosMap = Arrays.stream(mcpClientPropertiesServices)
                .collect(Collectors.toMap(McpClientPropertiesService::getTransportType,
                        mcpClientPropertiesService -> mcpClientPropertiesService.getDefaultConnections().entrySet()
                                .stream().map(entry -> Map.entry(entry.getKey(),
                                        buildMcpServerInfo(mcpClientPropertiesService.getTransportType(),
                                                entry.getKey(), entry.getValue())))
                                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue))));
        this.serverPort = serverPort;
        this.defaultMcpServerInfo = buildDefaultMcpServerInfo(serverPort);
    }

    @Override
    public void onApplicationEvent(WebServerInitializedEvent event) {
        if (Objects.nonNull(this.defaultMcpServerInfo)) {
            this.serverPort = event.getWebServer().getPort();
            this.defaultMcpServerInfo = buildDefaultMcpServerInfo(this.serverPort);
            updateMcpServerInfo(defaultMcpServerInfo.mcpTransportType(), defaultMcpServerInfo.serverName(),
                    defaultMcpServerInfo);
        }
    }

    @EventListener
    public void onAuthTokenChanging(AuthTokenChangingEvent event) {
        if (this.stdioServerMode || Objects.isNull(this.defaultMcpServerInfo)) return;
        this.mcpClientService.disconnectMcpClient(this.defaultMcpServerInfo);
    }

    @EventListener
    @Order(Ordered.HIGHEST_PRECEDENCE)
    public void onAuthTokenChanged(AuthTokenChangedEvent event) {
        if (this.stdioServerMode || Objects.isNull(this.defaultMcpServerInfo)) return;
        this.defaultMcpServerInfo = buildDefaultMcpServerInfo(this.serverPort);
        updateMcpServerInfo(this.defaultMcpServerInfo.mcpTransportType(), this.defaultMcpServerInfo.serverName(),
                this.defaultMcpServerInfo);
    }

    @EventListener
    @Order(Ordered.LOWEST_PRECEDENCE)
    public void onAuthTokenSettled(AuthTokenChangedEvent event) {
        if (this.stdioServerMode || Objects.isNull(this.defaultMcpServerInfo)
                || this.mcpClientService.isConnecting(this.defaultMcpServerInfo)) return;
        updateDefaultMcpTool();
    }

    @EventListener
    @Order(Ordered.LOWEST_PRECEDENCE - 2)
    public void onApplicationReady(ApplicationReadyEvent event) {
        this.applicationReady = true;
        updateDefaultMcpTool();
        autoStartConfiguredMcpClients();
    }

    private void autoStartConfiguredMcpClients() {
        this.typeMcpServerInfosMap.values().forEach(byName -> byName.values().forEach(info -> {
            if (info.equals(this.defaultMcpServerInfo) || this.mcpClientService.isConnecting(info)) return;
            try {
                this.mcpClientService.startMcpClient(info);
            } catch (RuntimeException e) {
                logger.warn("Failed to auto-start configured MCP client: serverName={}, error={}",
                        info.serverName(), e.getMessage());
            }
        }));
    }

    public boolean builtInServerTokenRequired() {
        return this.authTokenService.accessMode() == AccessMode.BEARER_TOKEN;
    }

    public record ExternalServerSummary(int total, long awaitingAuthorization, long connected) {}

    public ExternalServerSummary externalServerSummary() {
        McpServerInfo defaultInfo = getDefaultMcpServerInfo();
        List<McpServerInfo> external = getMcpServerInfos().values().stream()
                .flatMap(List::stream)
                .filter(info -> !Objects.equals(info, defaultInfo))
                .toList();
        long awaiting = external.stream()
                .filter(info -> this.mcpClientService.getStatus(info).status()
                        == McpClientService.ServerStatus.AWAITING_AUTHORIZATION)
                .count();
        long connected = external.stream()
                .filter(info -> this.mcpClientService.getStatus(info).status() == McpClientService.ServerStatus.OK)
                .count();
        return new ExternalServerSummary(external.size(), awaiting, connected);
    }

    public McpServerAuthTokenService.ExposurePosture exposurePosture(String serverAddress) {
        return this.authTokenService.exposurePosture(serverAddress);
    }

    public McpServerInfo getDefaultMcpServerInfo() {
        return defaultMcpServerInfo;
    }

    private McpServerInfo buildDefaultMcpServerInfo(int serverPort) {
        String baseUrl = "http://127.0.0.1:" + serverPort;
        Object connection = this.authTokenService.currentToken()
                .<Object>map(token -> new HttpConnectionParametersWithExtras.StreamableHttp(baseUrl, "/mcp",
                        Map.of("Authorization", "Bearer " + token), null, null))
                .orElseGet(() -> new McpStreamableHttpClientProperties.ConnectionParameters(baseUrl, "/mcp"));
        return buildMcpServerInfo(McpTransportType.STREAMABLE_HTTP, this.defaultMcpServerName, connection,
                this.builtInServerDescription);
    }

    private McpServerInfo buildMcpServerInfo(McpTransportType transportType, String serverName, Object connection) {
        return buildMcpServerInfo(transportType, serverName, connection, null);
    }

    private McpServerInfo buildMcpServerInfo(McpTransportType transportType, String serverName, Object connection,
            String descriptionOverride) {
        try {
            long timestamp = System.currentTimeMillis();
            Optional<McpCatalogEntry> entry = this.mcpCatalogService.findByServerName(serverName);
            String description;
            if (descriptionOverride != null && !descriptionOverride.isBlank()) {
                description = descriptionOverride;
            } else {
                description = entry.map(McpCatalogEntry::description)
                        .filter(d -> d != null && !d.isBlank())
                        .orElse("[Default Connection] " + serverName);
            }
            String category = entry.map(McpCatalogEntry::category).orElse(McpServerInfo.DEFAULT_CATEGORY);
            Set<String> tags = entry.<Set<String>>map(McpCatalogEntry::tags).orElseGet(Set::of);
            return new McpServerInfo(transportType, serverName, description,
                    timestamp, timestamp, transformAsJson(connection), category, tags);
        } catch (JacksonException e) {
            throw new IllegalStateException(
                    "Failed to serialize default MCP server connection for " + serverName, e);
        }
    }

    private String transformAsJson(Object value) throws JacksonException {
        return this.objectMapper.writeValueAsString(value);
    }

    public Map<McpTransportType, List<McpServerInfo>> getMcpServerInfos() {
        return this.typeMcpServerInfosMap.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                entry -> entry.getValue().entrySet().stream().sorted(Map.Entry.comparingByKey())
                        .map(Map.Entry::getValue).toList()));
    }

    public McpServerInfo createBlankMcpServerInfo() {
        String defaultDescription = "Please edit the description of the MCP Server.";
        long timestamp = System.currentTimeMillis();
        return new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "New MCP Server", defaultDescription, timestamp,
                timestamp, null);
    }

    public record McpServerRegistration(
            McpTransportType originalTransport,
            String originalServerName,
            McpTransportType transport,
            String serverName,
            String description,
            String category,
            Set<String> tags,
            String connectionJson) {

        public McpServerRegistration {
            if (transport == null) throw new IllegalArgumentException("transport must not be null");
            Set<String> cleaned = new LinkedHashSet<>();
            if (tags != null) tags.stream().filter(tag -> tag != null && !tag.isBlank()).map(String::trim)
                    .forEach(cleaned::add);
            tags = Set.copyOf(cleaned);
        }

        boolean sameKeyAsOriginal() {
            return this.originalTransport == this.transport
                    && Objects.equals(this.originalServerName, this.serverName);
        }
    }

    public McpServerInfo saveAndConnect(McpServerRegistration registration) {
        validateRegistration(registration);
        requireFreeName(registration);
        McpTransportType originalTransport = registration.originalTransport() == null
                ? registration.transport() : registration.originalTransport();
        String originalServerName = registration.originalServerName() == null
                ? registration.serverName() : registration.originalServerName();
        McpServerInfo existing = this.typeMcpServerInfosMap.getOrDefault(originalTransport, Map.of())
                .get(originalServerName);
        long now = System.currentTimeMillis();
        McpServerInfo info = new McpServerInfo(registration.transport(), registration.serverName(),
                registration.description(), existing == null ? now : existing.createTimestamp(), now,
                registration.connectionJson(), registration.category(), registration.tags(),
                existing == null ? null : existing.lastUsedAtEpochMs());
        prepareOAuthRegistration(info);
        try {
            this.mcpClientService.startMcpClient(info);
        } catch (RuntimeException e) {
            restoreOAuthRegistration(info);
            String raw = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            throw new IllegalStateException("Failed to connect : "
                    + SecretMasking.mask(raw, SecretMasking.collectFromTemplate(info.connectionAsJson())), e);
        }
        return updateMcpServerInfo(originalTransport, originalServerName, info);
    }

    public void validateRegistration(McpServerRegistration registration) {
        serverNameError(registration.serverName()).ifPresent(error -> {
            throw new IllegalArgumentException(error);
        });
        McpConnectionSpec spec = McpConnectionSpec.from(registration.transport(), registration.connectionJson());
        if (spec.isHttp() && !spec.hasUrl()) throw new IllegalArgumentException("URL is required for HTTP/SSE transport");
        if (spec.isHttp()) {
            McpEndpointPath.error(spec.endpoint()).ifPresent(error -> {
                throw new IllegalArgumentException(error);
            });
        }
        if (spec.isHttp() && pointsAtThisApp(spec)) {
            throw new IllegalArgumentException("This URL is this app's own MCP endpoint; registering it as an "
                    + "upstream server would loop the app back onto itself.");
        }
        if (spec.oauth() != null) {
            Map<String, String> oauthErrors = spec.oauth().validationErrors();
            if (!oauthErrors.isEmpty()) throw new IllegalArgumentException(String.join(" ", oauthErrors.values()));
        }
    }

    public void requireFreeName(McpServerRegistration registration) {
        Map<String, McpServerInfo> sameTransport = this.typeMcpServerInfosMap.get(registration.transport());
        if (!registration.sameKeyAsOriginal() && sameTransport != null
                && sameTransport.containsKey(registration.serverName())) {
            throw new IllegalStateException("Failed to save : MCP connection already exists with name "
                    + registration.serverName());
        }
    }

    private boolean pointsAtThisApp(McpConnectionSpec spec) {
        try {
            URI uri = URI.create(McpEndpointPath.address(spec.url(), spec.endpoint()).trim());
            String host = uri.getHost();
            int port = uri.getPort() >= 0 ? uri.getPort() : ("https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80);
            boolean loopback = host != null && (host.equalsIgnoreCase("localhost") || host.equals("127.0.0.1")
                    || host.equals("::1") || host.equals("[::1]") || host.equals("0.0.0.0"));
            String path = uri.getPath() == null ? "" : uri.getPath();
            return loopback && port == this.serverPort && (path.isEmpty() || path.startsWith("/mcp")
                    || path.startsWith("/sse"));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public List<McpServerInfo> uninstalledCatalogServers() {
        Set<String> installed = read().stream().map(McpServerInfo::serverName).collect(Collectors.toSet());
        List<McpServerInfo> ghosts = new ArrayList<>();
        for (McpCatalogEntry entry : this.mcpCatalogService.getCatalog()) {
            if (installed.contains(McpCatalogService.stripOsSuffix(entry.id()))) continue;
            try {
                ghosts.add(this.mcpCatalogService.instantiate(entry, null, Map.of()));
            } catch (RuntimeException ignore) {
            }
        }
        return ghosts;
    }

    public static Optional<String> serverNameError(String serverName) {
        if (serverName == null || serverName.isBlank()) return Optional.of("Server name cannot be empty");
        if (serverName.contains(" ")) return Optional.of("Server name cannot contain spaces");
        if (!PATH_SAFE_SERVER_NAME_PATTERN.matcher(serverName).matches()) {
            return Optional.of("Server name may only contain letters, digits, '.', '_', '-'");
        }
        return Optional.empty();
    }

    public Optional<McpServerInfo> findByServerName(String serverName) {
        if (serverName == null) return Optional.empty();
        return read().stream().filter(info -> serverName.equals(info.serverName())).findFirst();
    }

    public Optional<McpServerInfo> findBySameConnection(McpServerInfo candidate) {
        Optional<String> key = connectionKey(candidate);
        if (key.isEmpty()) return Optional.empty();
        return read().stream().filter(server -> key.equals(connectionKey(server))).findFirst();
    }

    private static Optional<String> connectionKey(McpServerInfo server) {
        McpTransportType transport = server.mcpTransportType();
        if (transport == null) return Optional.empty();
        McpConnectionSpec spec = McpConnectionSpec.from(transport, server.connectionAsJson());
        if (transport == McpTransportType.STDIO) {
            if (spec.command() == null || spec.command().isBlank()) return Optional.empty();
            return Optional.of(transport + " " + spec.command().strip() + " " + String.join(" ", spec.args()));
        }
        String address = McpEndpointPath.address(spec.url(), spec.endpoint());
        if (address == null || address.isBlank()) return Optional.empty();
        return Optional.of(transport + " " + address.strip().toLowerCase(Locale.ROOT).replaceAll("/+$", ""));
    }

    public Optional<String> deleteBlocker(String serverName) {
        if (this.defaultMcpServerInfo != null && this.defaultMcpServerInfo.serverName().equals(serverName)) {
            return Optional.of("Built-in MCP server cannot be deleted.");
        }
        if (findByServerName(serverName).isEmpty()) {
            return Optional.of(this.mcpCatalogService.findByServerName(serverName).isPresent()
                    ? "Inactive (catalog) MCP servers cannot be deleted."
                    : "MCP server not found: " + serverName);
        }
        return Optional.empty();
    }

    public McpServerInfo delete(String serverName) {
        deleteBlocker(serverName).ifPresent(blocker -> {
            throw new IllegalStateException(blocker);
        });
        McpServerInfo target = findByServerName(serverName).orElseThrow();
        this.mcpClientService.deleteConnectingMcpServer(target);
        deleteMcpServerInfo(target.mcpTransportType(), target.serverName());
        this.automaticOAuthRegistration.forget(OAuthClientRegistrations.registrationId(target));
        return target;
    }

    public Optional<McpOAuthAutomaticClient> automaticOAuthClient(McpServerInfo server) {
        return this.automaticOAuthRegistration.registeredClient(OAuthClientRegistrations.registrationId(server));
    }

    public List<String> oauthRedirectUris(String registrationId) {
        return this.automaticOAuthRegistration.redirectUris(registrationId);
    }

    public Optional<McpOAuthAutomaticClient> registerOAuthClientAgain(McpServerInfo server) {
        this.automaticOAuthRegistration.forget(OAuthClientRegistrations.registrationId(server));
        syncOAuthRegistration(server);
        this.mcpClientService.startMcpClient(server);
        return automaticOAuthClient(server);
    }

    public void deleteMcpServerInfo(McpTransportType transportType, String serverName) {
        McpServerInfo mcpServerInfo = this.typeMcpServerInfosMap.get(transportType).remove(serverName);
        if (mcpServerInfo != null) {
            this.mcpClientRegistrationRepository.unregister(OAuthClientRegistrations.registrationId(mcpServerInfo));
            this.mcpServerInfoPersistenceServiceProvider.getObject().deleteAsync(mcpServerInfo);
        }
    }

    public void loadAll(Runnable loadAction) {
        this.skipPersist.set(Boolean.TRUE);
        try {
            loadAction.run();
        } finally {
            this.skipPersist.remove();
        }
    }

    public McpServerInfo markUsed(McpServerInfo info) {
        if (info == null || info.mcpTransportType() == null || info.serverName() == null) return info;
        Map<String, McpServerInfo> infos = this.typeMcpServerInfosMap.get(info.mcpTransportType());
        if (infos == null) return info;
        McpServerInfo current = infos.get(info.serverName());
        if (current == null) return info;
        long now = System.currentTimeMillis();
        if (current.lastUsedAtEpochMs() != null && now - current.lastUsedAtEpochMs() < 60_000L) {
            return current;
        }
        McpServerInfo stamped = current.withLastUsedAt(now);
        infos.put(info.serverName(), stamped);
        if (!Boolean.TRUE.equals(this.skipPersist.get()) && !stamped.equals(this.defaultMcpServerInfo)) {
            this.mcpServerInfoPersistenceServiceProvider.getObject().saveAsync(stamped);
        }
        return stamped;
    }

    public McpServerInfo updateMcpServerInfo(McpTransportType transportType, String serverName,
            McpServerInfo updateMcpServerInfo) {
        if (!Boolean.TRUE.equals(this.skipPersist.get())) {
            serverNameError(updateMcpServerInfo.serverName()).ifPresent(error -> {
                throw new IllegalArgumentException(error);
            });
        }
        boolean sameKey = transportType.equals(updateMcpServerInfo.mcpTransportType()) &&
                serverName.equals(updateMcpServerInfo.serverName());
        if (!sameKey && this.typeMcpServerInfosMap.get(updateMcpServerInfo.mcpTransportType())
                .containsKey(updateMcpServerInfo.serverName()))
            throw new IllegalStateException(
                    "MCP Server already exists with name " + updateMcpServerInfo.serverName());
        if (sameKey)
            deleteMcpServerInfo(transportType, serverName);
        this.typeMcpServerInfosMap.get(updateMcpServerInfo.mcpTransportType())
                .put(updateMcpServerInfo.serverName(), updateMcpServerInfo);
        syncOAuthRegistration(updateMcpServerInfo);
        if (!Boolean.TRUE.equals(this.skipPersist.get()) &&
                !updateMcpServerInfo.equals(this.defaultMcpServerInfo))
            this.mcpServerInfoPersistenceServiceProvider.getObject().saveAsync(updateMcpServerInfo);
        return updateMcpServerInfo;
    }

    private void restoreOAuthRegistration(McpServerInfo attempted) {
        McpServerInfo saved = this.typeMcpServerInfosMap.getOrDefault(attempted.mcpTransportType(), Map.of())
                .get(attempted.serverName());
        if (saved != null) {
            syncOAuthRegistration(saved);
            return;
        }
        String registrationId = OAuthClientRegistrations.registrationId(attempted);
        this.mcpClientRegistrationRepository.unregister(registrationId);
        this.automaticOAuthRegistration.forget(registrationId);
    }

    private void prepareOAuthRegistration(McpServerInfo attempted) {
        applyOAuthRegistration(attempted, false);
    }

    private void syncOAuthRegistration(McpServerInfo saved) {
        applyOAuthRegistration(saved, true);
    }

    private void applyOAuthRegistration(McpServerInfo server, boolean forgetUnusedAutomaticClient) {
        if (server.equals(this.defaultMcpServerInfo)) return;
        String regId = OAuthClientRegistrations.registrationId(server);
        try {
            OAuthTarget target = parseOAuthTarget(server);
            HttpConnectionParametersWithExtras.OAuth oauth = target == null ? null : target.oauth();
            if (oauth != null && oauth.registersClientAutomatically()) {
                syncAutomaticOAuthRegistration(regId, target);
                return;
            }
            if (forgetUnusedAutomaticClient) this.automaticOAuthRegistration.forget(regId);
            ClientRegistration registration = OAuthClientRegistrations.toClientRegistration(server, oauth);
            if (registration != null) {
                this.mcpClientRegistrationRepository.register(registration);
            } else {
                this.mcpClientRegistrationRepository.unregister(regId);
            }
        } catch (Exception e) {
            logger.warn("OAuth registration sync failed for {}: {}", server.serverName(), e.getMessage());
            this.mcpClientRegistrationRepository.unregister(regId);
        }
    }

    private void syncAutomaticOAuthRegistration(String registrationId, OAuthTarget target) {
        Optional<ClientRegistration> stored = this.automaticOAuthRegistration.storedRegistration(registrationId,
                target.resourceUrl(), target.oauth());
        if (stored.isPresent()) {
            this.mcpClientRegistrationRepository.register(stored.get());
        } else {
            this.mcpClientRegistrationRepository.registerOnDemand(registrationId, () ->
                    this.automaticOAuthRegistration.ensureRegistered(registrationId, target.resourceUrl(),
                            target.oauth()));
        }
    }

    private record OAuthTarget(HttpConnectionParametersWithExtras.OAuth oauth, String resourceUrl) {}

    private OAuthTarget parseOAuthTarget(McpServerInfo server) throws JacksonException {
        if (server.connectionAsJson() == null || server.connectionAsJson().isBlank()) return null;
        return switch (server.mcpTransportType()) {
            case STREAMABLE_HTTP -> {
                HttpConnectionParametersWithExtras.StreamableHttp params = objectMapper.readValue(
                        server.connectionAsJson(), HttpConnectionParametersWithExtras.StreamableHttp.class);
                yield params.oauth() == null ? null : new OAuthTarget(params.oauth(), McpStreamableEndpoint.of(
                        EnvVarResolver.substitute(params.url()), EnvVarResolver.substitute(params.endpoint()))
                        .resolved().toString());
            }
            case SSE -> {
                HttpConnectionParametersWithExtras.Sse params = objectMapper.readValue(
                        server.connectionAsJson(), HttpConnectionParametersWithExtras.Sse.class);
                yield params.oauth() == null ? null
                        : new OAuthTarget(params.oauth(), EnvVarResolver.substitute(params.url()));
            }
            case STDIO -> null;
        };
    }

    @Override
    public List<McpServerInfo> read() {
        return getMcpServerInfos().values().stream().flatMap(List::stream).toList();
    }

    public void updateDefaultMcpTool() {
        if (this.stdioServerMode || this.defaultMcpServerInfo == null) {
            return;
        }
        if (!this.applicationReady) return;
        try {
            this.mcpClientService.startMcpClient(this.defaultMcpServerInfo);
        } catch (RuntimeException e) {
            logger.error("Failed to start default loopback MCP client (serverName={}): {}",
                    this.defaultMcpServerInfo.serverName(), e.getMessage(), e);
        }
    }
}

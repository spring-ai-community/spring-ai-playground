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
package org.springaicommunity.playground.service.oauth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springaicommunity.playground.service.mcp.client.HttpConnectionParametersWithExtras;
import org.springaicommunity.playground.service.oauth.McpOAuthServerDiscovery.AuthorizationServer;
import org.springaicommunity.playground.service.oauth.McpOAuthServerDiscovery.BearerChallenge;
import org.springaicommunity.playground.service.oauth.McpOAuthServerDiscovery.ClientRegistrationRequest;
import org.springaicommunity.playground.service.oauth.McpOAuthServerDiscovery.ProtectedResource;
import org.springaicommunity.playground.service.oauth.McpOAuthServerDiscovery.RegisteredClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.server.context.WebServerInitializedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Stream;

@Service
public class McpOAuthAutomaticRegistrationService implements ApplicationListener<WebServerInitializedEvent> {

    public static final String CLIENT_NAME = "Spring AI Playground";
    private static final Duration DISCOVERY_TIMEOUT = Duration.ofSeconds(10);
    private static final List<String> LOOPBACK_REDIRECT_HOSTS = List.of("localhost", "127.0.0.1");
    private static final Set<String> WILDCARD_ADDRESSES = Set.of("0.0.0.0", "::", "[::]", "0:0:0:0:0:0:0:0");
    private static final List<String> SECRET_AUTH_METHODS = List.of(
            ClientAuthenticationMethod.CLIENT_SECRET_BASIC.getValue(),
            ClientAuthenticationMethod.CLIENT_SECRET_POST.getValue());

    private static final Logger logger = LoggerFactory.getLogger(McpOAuthAutomaticRegistrationService.class);

    private final McpOAuthAutomaticClientStore store;
    private final McpOAuthServerDiscovery discovery;
    private final ObjectProvider<OAuth2AuthorizedClientService> authorizedClientServiceProvider;
    private final String serverAddress;
    private final ConcurrentHashMap<String, Object> registrationLocks = new ConcurrentHashMap<>();
    private volatile int serverPort;

    @Autowired
    public McpOAuthAutomaticRegistrationService(McpOAuthAutomaticClientStore store,
            ObjectProvider<OAuth2AuthorizedClientService> authorizedClientServiceProvider,
            @Value("${server.port:8282}") int serverPort, @Value("${server.address:}") String serverAddress) {
        this(store, new McpOAuthServerDiscovery(DISCOVERY_TIMEOUT), authorizedClientServiceProvider, serverPort,
                serverAddress);
    }

    McpOAuthAutomaticRegistrationService(McpOAuthAutomaticClientStore store, McpOAuthServerDiscovery discovery,
            ObjectProvider<OAuth2AuthorizedClientService> authorizedClientServiceProvider, int serverPort,
            String serverAddress) {
        this.store = store;
        this.discovery = discovery;
        this.authorizedClientServiceProvider = authorizedClientServiceProvider;
        this.serverPort = serverPort;
        this.serverAddress = serverAddress == null ? "" : serverAddress.trim();
    }

    @Override
    public void onApplicationEvent(WebServerInitializedEvent event) {
        if (event.getApplicationContext().getServerNamespace() != null) return;
        this.serverPort = event.getWebServer().getPort();
    }

    public ClientRegistration ensureRegistered(String registrationId, String resourceUrl,
            HttpConnectionParametersWithExtras.OAuth oauth) {
        return whileHoldingTheRegistrationLock(registrationId,
                lock -> currentClient(registrationId, resourceUrl, oauth)
                        .map(McpOAuthAutomaticRegistrationService::toClientRegistration)
                        .orElseGet(() -> register(registrationId, resourceUrl, oauth)));
    }

    private <T> T whileHoldingTheRegistrationLock(String registrationId, Function<Object, T> action) {
        while (true) {
            Object lock = this.registrationLocks.computeIfAbsent(registrationId, id -> new Object());
            synchronized (lock) {
                if (this.registrationLocks.get(registrationId) == lock) return action.apply(lock);
            }
        }
    }

    private ClientRegistration register(String registrationId, String resourceUrl,
            HttpConnectionParametersWithExtras.OAuth oauth) {
        Optional<BearerChallenge> challenge = this.discovery.bearerChallenge(resourceUrl);
        Optional<ProtectedResource> protectedResource = this.discovery.protectedResource(resourceUrl,
                challenge.map(BearerChallenge::resourceMetadata).orElse(null));
        String issuer = StringUtils.hasText(oauth.issuerUri())
                ? OAuthClientRegistrations.resolve(oauth.issuerUri().trim())
                : protectedResource.map(resource -> resource.authorizationServers().getFirst())
                        .orElseThrow(() -> new McpOAuthRegistrationException("The MCP server at " + resourceUrl
                                + " does not publish which OAuth server it uses. Enter its Issuer URI, or a Client "
                                + "ID from an OAuth app you registered with the vendor."));
        boolean issuerNamedByServer = !StringUtils.hasText(oauth.issuerUri());
        if (issuerNamedByServer) refuseLocalEndpointsOfRemoteServer(resourceUrl, issuer);
        AuthorizationServer authorizationServer = this.discovery.authorizationServer(issuer);
        if (issuerNamedByServer) {
            refuseLocalEndpointsOfRemoteServer(resourceUrl, authorizationServer.authorizationEndpoint(),
                    authorizationServer.tokenEndpoint(), authorizationServer.registrationEndpoint());
        }
        if (authorizationServer.registrationEndpoint() == null) {
            throw new McpOAuthRegistrationException(issuer + " does not support automatic client registration. "
                    + "Register an OAuth app with the vendor and enter its Client ID.");
        }
        List<String> scopes = !oauth.scopes().isEmpty() ? oauth.scopes()
                : challenge.map(BearerChallenge::scopes).orElse(List.of());
        List<String> redirectUris = redirectUris(registrationId);
        String requestedMethod = requestedAuthenticationMethod(authorizationServer);
        RegisteredClient registered = this.discovery.register(authorizationServer.registrationEndpoint(),
                new ClientRegistrationRequest(CLIENT_NAME, redirectUris, scopes, requestedMethod));
        String resource = protectedResource.map(ProtectedResource::resource)
                .filter(StringUtils::hasText)
                .orElse(resourceUrl);
        McpOAuthAutomaticClient client = new McpOAuthAutomaticClient(registrationId,
                fingerprint(resourceUrl, oauth), resource, authorizationServer.issuer(),
                configuredOr(oauth.authorizationUri(), authorizationServer.authorizationEndpoint()),
                configuredOr(oauth.tokenUri(), authorizationServer.tokenEndpoint()),
                redirectUris, registered.clientId(), registered.clientSecret(),
                authenticationMethod(registered, requestedMethod),
                scopes, System.currentTimeMillis());
        removeAuthorizedClient(registrationId);
        this.store.save(client);
        logger.info("Registered OAuth client automatically: registrationId={}, issuer={}", registrationId,
                client.issuer());
        return toClientRegistration(client);
    }

    private static void refuseLocalEndpointsOfRemoteServer(String resourceUrl, String... endpoints) {
        if (McpOAuthServerDiscovery.isLoopback(resourceUrl)) return;
        Stream.of(endpoints).filter(McpOAuthServerDiscovery::isLoopback).findFirst().ifPresent(endpoint -> {
            throw new McpOAuthRegistrationException("The MCP server at " + resourceUrl
                    + " names an OAuth endpoint on this machine (" + endpoint
                    + "). Enter the Issuer URI yourself to allow it.");
        });
    }

    public Optional<ClientRegistration> storedRegistration(String registrationId, String resourceUrl,
            HttpConnectionParametersWithExtras.OAuth oauth) {
        return currentClient(registrationId, resourceUrl, oauth)
                .map(McpOAuthAutomaticRegistrationService::toClientRegistration);
    }

    public Optional<McpOAuthAutomaticClient> registeredClient(String registrationId) {
        return this.store.find(registrationId);
    }

    public Optional<String> resourceIndicator(String registrationId) {
        return this.store.find(registrationId).map(McpOAuthAutomaticClient::resource);
    }

    public void forget(String registrationId) {
        whileHoldingTheRegistrationLock(registrationId, lock -> {
            try {
                if (this.store.find(registrationId).isEmpty()) return false;
                this.store.remove(registrationId);
                removeAuthorizedClient(registrationId);
                return true;
            } finally {
                this.registrationLocks.remove(registrationId, lock);
            }
        });
    }

    int registrationLockCount() {
        return this.registrationLocks.size();
    }

    public List<String> redirectUris(String registrationId) {
        List<String> hosts = new ArrayList<>(LOOPBACK_REDIRECT_HOSTS);
        if (StringUtils.hasText(this.serverAddress) && !WILDCARD_ADDRESSES.contains(this.serverAddress)
                && !hosts.contains(this.serverAddress)) {
            hosts.add(this.serverAddress.contains(":") ? "[" + this.serverAddress + "]" : this.serverAddress);
        }
        return hosts.stream()
                .map(host -> "http://" + host + ":" + this.serverPort + "/login/oauth2/code/" + registrationId)
                .toList();
    }

    static String fingerprint(String resourceUrl, HttpConnectionParametersWithExtras.OAuth oauth) {
        return String.join("\n", resourceUrl, nullToBlank(oauth.issuerUri()), nullToBlank(oauth.authorizationUri()),
                nullToBlank(oauth.tokenUri()), String.join(" ", oauth.scopes()));
    }

    private Optional<McpOAuthAutomaticClient> currentClient(String registrationId, String resourceUrl,
            HttpConnectionParametersWithExtras.OAuth oauth) {
        String fingerprint = fingerprint(resourceUrl, oauth);
        List<String> redirectUris = redirectUris(registrationId);
        return this.store.find(registrationId)
                .filter(client -> client.configFingerprint().equals(fingerprint))
                .filter(client -> client.redirectUris().equals(redirectUris));
    }

    private void removeAuthorizedClient(String registrationId) {
        OAuth2AuthorizedClientService authorizedClientService = this.authorizedClientServiceProvider.getIfAvailable();
        if (authorizedClientService != null) {
            authorizedClientService.removeAuthorizedClient(registrationId,
                    McpOAuth2AuthorizationCodeRequestCustomizer.PRINCIPAL_NAME);
        }
    }

    static ClientRegistration toClientRegistration(McpOAuthAutomaticClient client) {
        ClientRegistration.Builder builder = ClientRegistration.withRegistrationId(client.registrationId())
                .clientName(CLIENT_NAME)
                .clientId(client.clientId())
                .clientSecret(client.clientSecret())
                .clientAuthenticationMethod(new ClientAuthenticationMethod(client.clientAuthenticationMethod()))
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri(OAuthClientRegistrations.REDIRECT_URI_TEMPLATE)
                .authorizationUri(client.authorizationUri())
                .tokenUri(client.tokenUri())
                .issuerUri(client.issuer())
                .clientSettings(ClientRegistration.ClientSettings.builder().requireProofKey(true).build());
        if (!client.scopes().isEmpty()) builder.scope(client.scopes());
        return builder.build();
    }

    static String requestedAuthenticationMethod(AuthorizationServer authorizationServer) {
        List<String> supported = authorizationServer.tokenEndpointAuthMethods();
        String none = ClientAuthenticationMethod.NONE.getValue();
        if (supported.isEmpty() || supported.contains(none)) return none;
        return SECRET_AUTH_METHODS.stream().filter(supported::contains).findFirst().orElse(none);
    }

    static String authenticationMethod(RegisteredClient registered, String requestedMethod) {
        if (!StringUtils.hasText(registered.clientSecret())) return ClientAuthenticationMethod.NONE.getValue();
        String declared = registered.tokenEndpointAuthMethod();
        if (declared == null) {
            return SECRET_AUTH_METHODS.contains(requestedMethod) ? requestedMethod
                    : ClientAuthenticationMethod.CLIENT_SECRET_BASIC.getValue();
        }
        return SECRET_AUTH_METHODS.contains(declared) ? declared : ClientAuthenticationMethod.NONE.getValue();
    }

    private static String configuredOr(String configured, String discovered) {
        return StringUtils.hasText(configured) ? OAuthClientRegistrations.resolve(configured.trim()) : discovered;
    }

    private static String nullToBlank(String value) {
        return value == null ? "" : value.trim();
    }
}

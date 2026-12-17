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

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;
import org.springaicommunity.playground.service.mcp.client.HttpConnectionParametersWithExtras.OAuth;
import org.springaicommunity.playground.service.oauth.McpOAuthServerDiscovery.ProtectedResource;
import org.springaicommunity.playground.service.oauth.McpOAuthServerDiscovery.RegisteredClient;
import org.springaicommunity.playground.service.secret.SecretEncryptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.web.server.WebServer;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.boot.web.server.context.WebServerInitializedEvent;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class McpOAuthAutomaticRegistrationServiceTest {

    private static final String REGISTRATION_ID = "mcp-streamable_http-Linear";
    private static final OAuth AUTOMATIC = new OAuth(null, null, null, null, null, List.of(), null);
    private static final String PRINCIPAL = McpOAuth2AuthorizationCodeRequestCustomizer.PRINCIPAL_NAME;

    @TempDir
    Path homeDir;

    private FakeOAuthServer oauthServer;
    private OAuth2AuthorizedClientService authorizedClientService;
    private McpOAuthAutomaticClientStore store;

    @BeforeEach
    void setUp() throws Exception {
        this.oauthServer = new FakeOAuthServer();
        this.authorizedClientService = mock(OAuth2AuthorizedClientService.class);
        this.store = new McpOAuthAutomaticClientStore(this.homeDir, new SecretEncryptor(this.homeDir));
    }

    @AfterEach
    void tearDown() {
        this.oauthServer.close();
    }

    private McpOAuthAutomaticRegistrationService service(int port) {
        @SuppressWarnings("unchecked")
        ObjectProvider<OAuth2AuthorizedClientService> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(this.authorizedClientService);
        return new McpOAuthAutomaticRegistrationService(this.store, new McpOAuthServerDiscovery(Duration.ofSeconds(5)),
                provider, port, "");
    }

    private static JsonNode json(String body) {
        return JsonMapper.builder().build().readTree(body);
    }

    @Test
    void registersThroughTheServersProtectedResourceMetadata() {
        McpOAuthAutomaticRegistrationService service = service(8282);

        ClientRegistration registration = service.ensureRegistered(REGISTRATION_ID, this.oauthServer.resourceUrl(),
                AUTOMATIC);

        assertThat(registration.getClientId()).isEqualTo("client-1");
        assertThat(registration.getClientAuthenticationMethod()).isEqualTo(ClientAuthenticationMethod.NONE);
        assertThat(registration.getProviderDetails().getAuthorizationUri()).isEqualTo(this.oauthServer.issuer()
                + "/authorize");
        assertThat(registration.getProviderDetails().getTokenUri()).isEqualTo(this.oauthServer.issuer() + "/token");
        assertThat(registration.getScopes()).containsExactlyInAnyOrder("read", "write");
        assertThat(registration.getRedirectUri()).isEqualTo(OAuthClientRegistrations.REDIRECT_URI_TEMPLATE);
        assertThat(registration.getClientSettings().isRequireProofKey()).isTrue();

        JsonNode request = json(this.oauthServer.registrationBodies.getFirst());
        assertThat(request.get("client_name").asString()).isEqualTo(McpOAuthAutomaticRegistrationService.CLIENT_NAME);
        assertThat(request.get("redirect_uris").values()).extracting(JsonNode::asString).containsExactly(
                "http://localhost:8282/login/oauth2/code/" + REGISTRATION_ID,
                "http://127.0.0.1:8282/login/oauth2/code/" + REGISTRATION_ID);
        assertThat(request.get("token_endpoint_auth_method").asString()).isEqualTo("none");
        assertThat(request.get("grant_types").values()).extracting(JsonNode::asString)
                .containsExactly("authorization_code", "refresh_token");
        assertThat(request.get("scope").asString()).isEqualTo("read write");

        assertThat(service.resourceIndicator(REGISTRATION_ID)).contains(this.oauthServer.resourceUrl());
        assertThat(service.registeredClient(REGISTRATION_ID)).get()
                .extracting(McpOAuthAutomaticClient::issuer).isEqualTo(this.oauthServer.issuer());
    }

    @Test
    void reusesTheStoredClientUntilTheRedirectPortChanges() throws Exception {
        service(8282).ensureRegistered(REGISTRATION_ID, this.oauthServer.resourceUrl(), AUTOMATIC);
        McpOAuthAutomaticClientStore reloaded = new McpOAuthAutomaticClientStore(this.homeDir,
                new SecretEncryptor(this.homeDir));
        assertThat(reloaded.find(REGISTRATION_ID)).get()
                .extracting(McpOAuthAutomaticClient::clientId).isEqualTo("client-1");

        ClientRegistration again = service(8282).ensureRegistered(REGISTRATION_ID, this.oauthServer.resourceUrl(),
                AUTOMATIC);
        assertThat(again.getClientId()).isEqualTo("client-1");
        assertThat(this.oauthServer.registrationBodies).hasSize(1);
        assertThat(service(8282).storedRegistration(REGISTRATION_ID, this.oauthServer.resourceUrl(), AUTOMATIC))
                .isPresent();

        assertThat(service(9191).storedRegistration(REGISTRATION_ID, this.oauthServer.resourceUrl(), AUTOMATIC))
                .isEmpty();
        ClientRegistration moved = service(9191).ensureRegistered(REGISTRATION_ID, this.oauthServer.resourceUrl(),
                AUTOMATIC);
        assertThat(moved.getClientId()).isEqualTo("client-2");
        assertThat(this.oauthServer.registrationBodies).hasSize(2);
        verify(this.authorizedClientService, times(2))
                .removeAuthorizedClient(REGISTRATION_ID, PRINCIPAL);
    }

    @Test
    void changingTheOAuthConfigRegistersAgain() {
        McpOAuthAutomaticRegistrationService service = service(8282);
        service.ensureRegistered(REGISTRATION_ID, this.oauthServer.resourceUrl(), AUTOMATIC);

        OAuth narrowed = new OAuth(null, null, null, null, null, List.of("read"), null);
        ClientRegistration registration = service.ensureRegistered(REGISTRATION_ID, this.oauthServer.resourceUrl(),
                narrowed);

        assertThat(registration.getClientId()).isEqualTo("client-2");
        assertThat(registration.getScopes()).containsExactly("read");
        assertThat(json(this.oauthServer.registrationBodies.get(1)).get("scope").asString()).isEqualTo("read");
    }

    @Test
    void configuredIssuerWorksWithoutProtectedResourceMetadata() {
        this.oauthServer.publishesProtectedResource = false;
        this.oauthServer.sendsChallenge = false;
        OAuth withIssuer = new OAuth(this.oauthServer.issuer(), null, null, " ", null, List.of(), null);

        ClientRegistration registration = service(8282).ensureRegistered(REGISTRATION_ID,
                this.oauthServer.resourceUrl(), withIssuer);

        assertThat(registration.getClientId()).isEqualTo("client-1");
        assertThat(registration.getScopes()).isEmpty();
        assertThat(json(this.oauthServer.registrationBodies.getFirst()).has("scope")).isFalse();
        assertThat(service(8282).resourceIndicator(REGISTRATION_ID)).contains(this.oauthServer.resourceUrl());
    }

    @Test
    void withoutAChallengeScopeNoScopeIsRequested() {
        this.oauthServer.challengeScope = null;

        ClientRegistration registration = service(8282).ensureRegistered(REGISTRATION_ID,
                this.oauthServer.resourceUrl(), AUTOMATIC);

        assertThat(registration.getScopes()).isEmpty();
        assertThat(json(this.oauthServer.registrationBodies.getFirst()).has("scope")).isFalse();
    }

    @Test
    void resourceMetadataNamedInTheChallengeIsUsed() {
        this.oauthServer.publishesAtCustomPathOnly = true;

        ClientRegistration registration = service(8282).ensureRegistered(REGISTRATION_ID,
                this.oauthServer.resourceUrl(), AUTOMATIC);

        assertThat(registration.getClientId()).isEqualTo("client-1");
    }

    @Test
    void metadataForAnotherResourceIsRejected() {
        this.oauthServer.advertisedResource = "https://other.example.com/mcp";

        assertThatThrownBy(() -> service(8282).ensureRegistered(REGISTRATION_ID, this.oauthServer.resourceUrl(),
                AUTOMATIC))
                .isInstanceOf(McpOAuthRegistrationException.class)
                .hasMessageContaining("is for https://other.example.com/mcp");
        assertThat(this.oauthServer.registrationBodies).isEmpty();
    }

    @Test
    void secretOnlyServerGetsAConfidentialClientThatStillUsesPkce() {
        this.oauthServer.tokenEndpointAuthMethods = "[\"client_secret_post\",\"client_secret_basic\"]";
        this.oauthServer.issuedSecret = "issued-secret";
        this.oauthServer.issuedAuthMethod = null;

        ClientRegistration registration = service(8282).ensureRegistered(REGISTRATION_ID,
                this.oauthServer.resourceUrl(), AUTOMATIC);

        assertThat(json(this.oauthServer.registrationBodies.getFirst()).get("token_endpoint_auth_method").asString())
                .isEqualTo("client_secret_basic");
        assertThat(registration.getClientSecret()).isEqualTo("issued-secret");
        assertThat(registration.getClientAuthenticationMethod())
                .isEqualTo(ClientAuthenticationMethod.CLIENT_SECRET_BASIC);
        assertThat(registration.getClientSettings().isRequireProofKey()).isTrue();
    }

    @Test
    void serverWithoutProtectedResourceOrIssuerIsReported() {
        this.oauthServer.publishesProtectedResource = false;

        assertThatThrownBy(() -> service(8282).ensureRegistered(REGISTRATION_ID, this.oauthServer.resourceUrl(),
                AUTOMATIC))
                .isInstanceOf(McpOAuthRegistrationException.class)
                .hasMessageContaining("does not publish which OAuth server it uses");
    }

    @Test
    void serverWithoutRegistrationEndpointAsksForAClientId() {
        this.oauthServer.offersRegistration = false;

        assertThatThrownBy(() -> service(8282).ensureRegistered(REGISTRATION_ID, this.oauthServer.resourceUrl(),
                AUTOMATIC))
                .isInstanceOf(McpOAuthRegistrationException.class)
                .hasMessage(this.oauthServer.issuer() + " does not support automatic client registration. "
                        + "Register an OAuth app with the vendor and enter its Client ID.");
        assertThat(this.store.find(REGISTRATION_ID)).isEmpty();
    }

    @Test
    void rejectedRegistrationCarriesTheServersError() {
        this.oauthServer.registrationStatus = 400;
        this.oauthServer.registrationErrorBody =
                "{\"error\":\"invalid_redirect_uri\",\"error_description\":\"loopback not allowed\"}";

        assertThatThrownBy(() -> service(8282).ensureRegistered(REGISTRATION_ID, this.oauthServer.resourceUrl(),
                AUTOMATIC))
                .isInstanceOf(McpOAuthRegistrationException.class)
                .hasMessageContaining("(HTTP 400): invalid_redirect_uri - loopback not allowed");
    }

    @Test
    void metadataNamingAnotherIssuerIsRejected() {
        this.oauthServer.advertisedIssuer = "https://elsewhere.example.com";

        assertThatThrownBy(() -> service(8282).ensureRegistered(REGISTRATION_ID, this.oauthServer.resourceUrl(),
                AUTOMATIC))
                .isInstanceOf(McpOAuthRegistrationException.class)
                .hasMessageContaining("names issuer https://elsewhere.example.com");
    }

    @Test
    void aRemoteServerNamingAnOAuthServerOnThisMachineIsRefusedBeforeItIsCalled() {
        McpOAuthServerDiscovery discovery = mock(McpOAuthServerDiscovery.class);
        when(discovery.bearerChallenge(any())).thenReturn(Optional.empty());
        when(discovery.protectedResource(any(), any())).thenReturn(Optional.of(new ProtectedResource(
                "https://mcp.example.com/mcp", List.of("http://127.0.0.1:9000"))));
        @SuppressWarnings("unchecked")
        ObjectProvider<OAuth2AuthorizedClientService> provider = mock(ObjectProvider.class);
        McpOAuthAutomaticRegistrationService remote = new McpOAuthAutomaticRegistrationService(this.store, discovery,
                provider, 8282, "");

        assertThatThrownBy(() -> remote.ensureRegistered(REGISTRATION_ID, "https://mcp.example.com/mcp", AUTOMATIC))
                .isInstanceOf(McpOAuthRegistrationException.class)
                .hasMessageContaining("names an OAuth endpoint on this machine (http://127.0.0.1:9000)");
        verify(discovery, never()).authorizationServer(any());
    }

    @Test
    void issuedSecretKeepsTheServersAuthenticationMethod() {
        this.oauthServer.issuedSecret = "issued-secret";
        this.oauthServer.issuedAuthMethod = "client_secret_post";

        ClientRegistration registration = service(8282).ensureRegistered(REGISTRATION_ID,
                this.oauthServer.resourceUrl(), AUTOMATIC);

        assertThat(registration.getClientSecret()).isEqualTo("issued-secret");
        assertThat(registration.getClientAuthenticationMethod())
                .isEqualTo(ClientAuthenticationMethod.CLIENT_SECRET_POST);
    }

    @Test
    void forgetDropsTheClientAndItsTokens() {
        McpOAuthAutomaticRegistrationService service = service(8282);
        service.ensureRegistered(REGISTRATION_ID, this.oauthServer.resourceUrl(), AUTOMATIC);

        service.forget(REGISTRATION_ID);

        assertThat(service.registeredClient(REGISTRATION_ID)).isEmpty();
        assertThat(service.resourceIndicator(REGISTRATION_ID)).isEmpty();
        verify(this.authorizedClientService, times(2))
                .removeAuthorizedClient(REGISTRATION_ID, PRINCIPAL);
    }

    @Test
    void forgetWithoutARegisteredClientLeavesTokensAlone() {
        service(8282).forget(REGISTRATION_ID);

        verify(this.authorizedClientService, never()).removeAuthorizedClient(REGISTRATION_ID, PRINCIPAL);
    }

    @Test
    void specificServerAddressIsAddedToTheRedirectUris() {
        @SuppressWarnings("unchecked")
        ObjectProvider<OAuth2AuthorizedClientService> provider = mock(ObjectProvider.class);
        McpOAuthAutomaticRegistrationService service = new McpOAuthAutomaticRegistrationService(this.store,
                new McpOAuthServerDiscovery(Duration.ofSeconds(5)), provider, 8282, "192.168.0.10");

        assertThat(service.redirectUris("id")).containsExactly(
                "http://localhost:8282/login/oauth2/code/id",
                "http://127.0.0.1:8282/login/oauth2/code/id",
                "http://192.168.0.10:8282/login/oauth2/code/id");
        McpOAuthAutomaticRegistrationService wildcard = new McpOAuthAutomaticRegistrationService(this.store,
                new McpOAuthServerDiscovery(Duration.ofSeconds(5)), provider, 8282, "0.0.0.0");
        assertThat(wildcard.redirectUris("id")).hasSize(2);
    }

    @Test
    void theRedirectPortFollowsTheMainWebServerOnceItHasStarted() {
        McpOAuthAutomaticRegistrationService service = service(0);

        service.onApplicationEvent(webServerStarted(51234, null));
        service.onApplicationEvent(webServerStarted(9090, "management"));

        assertThat(service.redirectUris("id")).containsExactly(
                "http://localhost:51234/login/oauth2/code/id",
                "http://127.0.0.1:51234/login/oauth2/code/id");
    }

    private static WebServerInitializedEvent webServerStarted(int port, String namespace) {
        WebServerInitializedEvent event = mock(WebServerInitializedEvent.class);
        WebServerApplicationContext context = mock(WebServerApplicationContext.class);
        WebServer webServer = mock(WebServer.class);
        when(event.getApplicationContext()).thenReturn(context);
        when(context.getServerNamespace()).thenReturn(namespace);
        when(event.getWebServer()).thenReturn(webServer);
        when(webServer.getPort()).thenReturn(port);
        return event;
    }

    @Test
    void anIpv6ServerAddressIsBracketedInTheRedirectUri() {
        @SuppressWarnings("unchecked")
        ObjectProvider<OAuth2AuthorizedClientService> provider = mock(ObjectProvider.class);
        McpOAuthAutomaticRegistrationService service = new McpOAuthAutomaticRegistrationService(this.store,
                new McpOAuthServerDiscovery(Duration.ofSeconds(5)), provider, 8282, "2001:db8::5");
        McpOAuthAutomaticRegistrationService wildcard = new McpOAuthAutomaticRegistrationService(this.store,
                new McpOAuthServerDiscovery(Duration.ofSeconds(5)), provider, 8282, "::");

        assertThat(service.redirectUris("id")).last().isEqualTo("http://[2001:db8::5]:8282/login/oauth2/code/id");
        assertThat(wildcard.redirectUris("id")).hasSize(2);
    }

    @Test
    void anIssuedSecretWithAnAuthenticationMethodThisAppCannotUseFallsBackToNone() {
        assertThat(McpOAuthAutomaticRegistrationService.authenticationMethod(
                new RegisteredClient("client-1", "issued-secret", "private_key_jwt"), "client_secret_basic"))
                .isEqualTo(ClientAuthenticationMethod.NONE.getValue());
        assertThat(McpOAuthAutomaticRegistrationService.authenticationMethod(
                new RegisteredClient("client-1", "issued-secret", "client_secret_post"), "none"))
                .isEqualTo(ClientAuthenticationMethod.CLIENT_SECRET_POST.getValue());

        this.oauthServer.issuedSecret = "issued-secret";
        this.oauthServer.issuedAuthMethod = "private_key_jwt";
        ClientRegistration registration = service(8282).ensureRegistered(REGISTRATION_ID,
                this.oauthServer.resourceUrl(), AUTOMATIC);

        assertThat(registration.getClientAuthenticationMethod()).isEqualTo(ClientAuthenticationMethod.NONE);
    }

    @Test
    void theStoredClientIsCiphertextOnDiskAndTheIssuedSecretNeverReachesTheLog() throws Exception {
        String issuedSecret = "issued-secret-9f61e73d22436abd9";
        this.oauthServer.issuedSecret = issuedSecret;
        this.oauthServer.issuedAuthMethod = "client_secret_post";
        Logger oauthLogger = (Logger) LoggerFactory.getLogger(
                McpOAuthAutomaticRegistrationService.class.getPackageName());
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        oauthLogger.addAppender(appender);
        try {
            service(8282).ensureRegistered(REGISTRATION_ID, this.oauthServer.resourceUrl(), AUTOMATIC);
            Path clientFile = this.homeDir.resolve("mcp").resolve("oauth-clients").resolve(REGISTRATION_ID + ".enc");
            String onDisk = Files.readString(clientFile, StandardCharsets.UTF_8);
            new EncryptedFileDirectory(clientFile.getParent(), new SecretEncryptor(this.homeDir))
                    .write("mcp-streamable_http-Broken", "{\"clientSecret\":\"" + issuedSecret + "\", broken");
            new McpOAuthAutomaticClientStore(this.homeDir, new SecretEncryptor(this.homeDir));
            service(8282).forget(REGISTRATION_ID);

            assertThat(onDisk).doesNotContain(issuedSecret, "client-1", this.oauthServer.issuer());
            assertThat(appender.list).isNotEmpty().allSatisfy(event -> {
                assertThat(event.getFormattedMessage()).doesNotContain(issuedSecret);
                assertThat(String.valueOf(ThrowableProxyUtil.asString(event.getThrowableProxy())))
                        .doesNotContain(issuedSecret);
            });
        } finally {
            oauthLogger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    void forgettingAClientDeletesItsFileAndKeepsNoLockForIt() {
        McpOAuthAutomaticRegistrationService service = service(8282);
        service.ensureRegistered(REGISTRATION_ID, this.oauthServer.resourceUrl(), AUTOMATIC);
        assertThat(service.registrationLockCount()).isEqualTo(1);

        service.forget(REGISTRATION_ID);
        service.forget("mcp-streamable_http-NeverRegistered");

        assertThat(this.homeDir.resolve("mcp").resolve("oauth-clients")).isEmptyDirectory();
        assertThat(service.registrationLockCount()).isZero();
    }

    @Test
    void forgettingKeepsTheLockUntilTheClientIsGone() throws Exception {
        AtomicReference<McpOAuthAutomaticRegistrationService> holder = new AtomicReference<>();
        AtomicInteger locksWhileRemoving = new AtomicInteger(-1);
        this.store = new McpOAuthAutomaticClientStore(this.homeDir, new SecretEncryptor(this.homeDir)) {
            @Override
            public void remove(String registrationId) {
                locksWhileRemoving.set(holder.get().registrationLockCount());
                super.remove(registrationId);
            }
        };
        McpOAuthAutomaticRegistrationService service = service(8282);
        holder.set(service);
        service.ensureRegistered(REGISTRATION_ID, this.oauthServer.resourceUrl(), AUTOMATIC);

        service.forget(REGISTRATION_ID);

        assertThat(locksWhileRemoving).hasValue(1);
        assertThat(service.registrationLockCount()).isZero();
        assertThat(service.registeredClient(REGISTRATION_ID)).isEmpty();
    }

    @Test
    void severalConnectionsOfOneServerAtOnceRegisterASingleClient() throws Exception {
        McpOAuthAutomaticRegistrationService service = service(8282);
        int callers = 6;
        ExecutorService pool = Executors.newFixedThreadPool(callers);
        try {
            List<Future<ClientRegistration>> registrations = new ArrayList<>();
            for (int i = 0; i < callers; i++) {
                registrations.add(pool.submit(() -> service.ensureRegistered(REGISTRATION_ID,
                        this.oauthServer.resourceUrl(), AUTOMATIC)));
            }
            for (Future<ClientRegistration> registration : registrations) {
                assertThat(registration.get(30, TimeUnit.SECONDS).getClientId()).isEqualTo("client-1");
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(this.oauthServer.registrationBodies).hasSize(1);
    }
}

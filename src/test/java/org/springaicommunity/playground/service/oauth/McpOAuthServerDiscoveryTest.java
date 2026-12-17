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

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.oauth.McpOAuthServerDiscovery.ClientRegistrationRequest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class McpOAuthServerDiscoveryTest {

    private static final ClientRegistrationRequest REGISTRATION = new ClientRegistrationRequest("Spring AI Playground",
            List.of("http://localhost:8282/login/oauth2/code/id"), List.of(), "none");

    private final McpOAuthServerDiscovery discovery = new McpOAuthServerDiscovery(Duration.ofSeconds(5));

    @Test
    void plainHttpIsAllowedOnlyForLoopbackHosts() {
        assertThat(McpOAuthServerDiscovery.requireAllowedUri("http://127.0.0.1:9000/as", "issuer")).isNotNull();
        assertThat(McpOAuthServerDiscovery.requireAllowedUri("http://localhost/as", "issuer")).isNotNull();
        assertThat(McpOAuthServerDiscovery.requireAllowedUri("https://mcp.linear.app", "issuer")).isNotNull();
        assertThatThrownBy(() -> McpOAuthServerDiscovery.requireAllowedUri("http://mcp.example.com", "issuer"))
                .isInstanceOf(McpOAuthRegistrationException.class)
                .hasMessage("The issuer must be an HTTPS URL (plain HTTP is allowed only on this machine): "
                        + "http://mcp.example.com");
        assertThatThrownBy(() -> McpOAuthServerDiscovery.requireAllowedUri("not a url", "issuer"))
                .isInstanceOf(McpOAuthRegistrationException.class);
    }

    @Test
    void plainHttpServerOnTheNetworkIsNotProbed() {
        assertThat(this.discovery.protectedResource("http://192.168.0.5:3000/mcp", null)).isEmpty();
        assertThat(this.discovery.bearerChallenge("http://192.168.0.5:3000/mcp")).isEmpty();
    }

    @Test
    void challengeParametersAreReadFromTheBearerHeader() {
        McpOAuthServerDiscovery.BearerChallenge challenge = McpOAuthServerDiscovery.parseChallenge(
                "Bearer realm=\"OAuth\", resource_metadata=\"https://mcp.linear.app/.well-known/"
                        + "oauth-protected-resource/mcp\", scope=\"read  write\"");
        assertThat(challenge.resourceMetadata())
                .isEqualTo("https://mcp.linear.app/.well-known/oauth-protected-resource/mcp");
        assertThat(challenge.scopes()).containsExactly("read", "write");

        McpOAuthServerDiscovery.BearerChallenge bare = McpOAuthServerDiscovery.parseChallenge("Bearer");
        assertThat(bare.resourceMetadata()).isNull();
        assertThat(bare.scopes()).isEmpty();
    }

    @Test
    void advertisedResourceMustBeTheServerOrAPathPrefixOnTheSameOrigin() {
        assertThat(McpOAuthServerDiscovery.coversResource("https://mcp.linear.app/mcp",
                "https://mcp.linear.app/mcp")).isTrue();
        assertThat(McpOAuthServerDiscovery.coversResource("https://mcp.airtable.com",
                "https://mcp.airtable.com/mcp")).isTrue();
        assertThat(McpOAuthServerDiscovery.coversResource("https://mcp.vercel.com/",
                "https://mcp.vercel.com")).isTrue();
        assertThat(McpOAuthServerDiscovery.coversResource("https://mcp.example.com/mc",
                "https://mcp.example.com/mcp")).isFalse();
        assertThat(McpOAuthServerDiscovery.coversResource("https://evil.example.com/mcp",
                "https://mcp.example.com/mcp")).isFalse();
        assertThat(McpOAuthServerDiscovery.coversResource("http://mcp.example.com/mcp",
                "https://mcp.example.com/mcp")).isFalse();
    }

    @Test
    void issuerComparisonIgnoresATrailingSlash() {
        assertThat(McpOAuthServerDiscovery.sameIssuer("https://netlify-mcp.netlify.app/",
                "https://netlify-mcp.netlify.app")).isTrue();
        assertThat(McpOAuthServerDiscovery.sameIssuer("https://a.example.com", "https://b.example.com")).isFalse();
    }

    @Test
    void readsProtectedResourceAndAuthorizationServerMetadata() throws Exception {
        try (FakeOAuthServer server = new FakeOAuthServer()) {
            McpOAuthServerDiscovery.ProtectedResource resource =
                    this.discovery.protectedResource(server.resourceUrl(), null).orElseThrow();
            assertThat(resource.resource()).isEqualTo(server.resourceUrl());
            assertThat(resource.authorizationServers()).containsExactly(server.issuer());

            McpOAuthServerDiscovery.BearerChallenge challenge =
                    this.discovery.bearerChallenge(server.resourceUrl()).orElseThrow();
            assertThat(challenge.scopes()).containsExactly("read", "write");
            assertThat(challenge.resourceMetadata())
                    .isEqualTo(server.baseUrl() + "/.well-known/oauth-protected-resource/mcp");

            McpOAuthServerDiscovery.AuthorizationServer authorizationServer =
                    this.discovery.authorizationServer(server.issuer());
            assertThat(authorizationServer.registrationEndpoint()).isEqualTo(server.issuer() + "/register");
            assertThat(authorizationServer.tokenEndpointAuthMethods()).containsExactly("none", "client_secret_basic");

            server.publishesProtectedResource = false;
            assertThat(this.discovery.protectedResource(server.resourceUrl(), null)).isEmpty();
            assertThatThrownBy(() -> this.discovery.authorizationServer(server.baseUrl() + "/missing"))
                    .isInstanceOf(McpOAuthRegistrationException.class)
                    .hasMessageContaining("No OAuth authorization server metadata found");
        }
    }

    @Test
    void metadataNamingPlainHttpEndpointsOffThisMachineIsRejected() throws Exception {
        try (FakeOAuthServer server = new FakeOAuthServer()) {
            server.authorizationEndpoint = "http://auth.example.com/authorize";

            assertThatThrownBy(() -> this.discovery.authorizationServer(server.issuer()))
                    .isInstanceOf(McpOAuthRegistrationException.class)
                    .hasMessage("The authorization endpoint must be an HTTPS URL (plain HTTP is allowed only on "
                            + "this machine): http://auth.example.com/authorize");
        }
    }

    @Test
    void metadataWithoutATokenEndpointIsRejected() throws Exception {
        try (FakeOAuthServer server = new FakeOAuthServer()) {
            server.advertisesTokenEndpoint = false;

            assertThatThrownBy(() -> this.discovery.authorizationServer(server.issuer()))
                    .isInstanceOf(McpOAuthRegistrationException.class)
                    .hasMessage("The authorization server metadata at " + server.baseUrl()
                            + "/.well-known/oauth-authorization-server/as has no authorization or token endpoint.");
        }
    }

    @Test
    void aSuccessfulRegistrationWithoutAClientIdIsRejected() throws Exception {
        try (FakeOAuthServer server = new FakeOAuthServer()) {
            server.registrationAnswer = "{\"client_secret\":\"s\"}";

            assertThatThrownBy(() -> this.discovery.register(server.issuer() + "/register", REGISTRATION))
                    .isInstanceOf(McpOAuthRegistrationException.class)
                    .hasMessage("Automatic client registration at " + server.issuer() + "/register returned no "
                            + "client_id.");
        }
    }

    @Test
    void aRefusedRegistrationCarriesTheErrorTrimmedToThreeHundredCharacters() throws Exception {
        try (FakeOAuthServer server = new FakeOAuthServer()) {
            String registrationEndpoint = server.issuer() + "/register";
            String prefix = "Automatic client registration at " + registrationEndpoint + " failed (HTTP 400)";
            server.registrationStatus = 400;

            server.registrationErrorBody = "{\"error\":\"invalid_redirect_uri\","
                    + "\"error_description\":\"loopback only\"}";
            assertThatThrownBy(() -> this.discovery.register(registrationEndpoint, REGISTRATION))
                    .hasMessage(prefix + ": invalid_redirect_uri - loopback only");

            server.registrationErrorBody = "  <html>Bad Request</html>  ";
            assertThatThrownBy(() -> this.discovery.register(registrationEndpoint, REGISTRATION))
                    .hasMessage(prefix + ": <html>Bad Request</html>");

            server.registrationErrorBody = "x".repeat(400);
            assertThatThrownBy(() -> this.discovery.register(registrationEndpoint, REGISTRATION))
                    .hasMessage(prefix + ": " + "x".repeat(300) + "...");

            server.registrationErrorBody = "";
            assertThatThrownBy(() -> this.discovery.register(registrationEndpoint, REGISTRATION))
                    .hasMessage(prefix + ".");
        }
    }

    @Test
    void anUnreachableRegistrationEndpointIsReported() throws Exception {
        try (ServerSocket dropping = droppingEveryConnection()) {
            String closed = "http://127.0.0.1:" + dropping.getLocalPort() + "/register";

            assertThatThrownBy(() -> this.discovery.register(closed, REGISTRATION))
                    .isInstanceOf(McpOAuthRegistrationException.class)
                    .hasMessageStartingWith("Could not reach " + closed + ": ")
                    .hasCauseInstanceOf(IOException.class);
        }
    }

    @Test
    void anAnswerThatStopsHalfwayIsReportedAsTimedOut() throws Exception {
        McpOAuthServerDiscovery impatient = new McpOAuthServerDiscovery(Duration.ofMillis(200));
        try (FakeOAuthServer server = new FakeOAuthServer()) {
            server.stallsRegistrationAnswer = true;
            String registrationEndpoint = server.issuer() + "/register";

            assertThatThrownBy(() -> impatient.register(registrationEndpoint, REGISTRATION))
                    .isInstanceOf(McpOAuthRegistrationException.class)
                    .hasMessage("No complete answer from " + registrationEndpoint + " in time.");
        }
    }

    private static ServerSocket droppingEveryConnection() throws IOException {
        ServerSocket listener = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
        Thread.ofVirtual().start(() -> {
            try {
                while (true) {
                    listener.accept().close();
                }
            } catch (IOException e) {
                if (!listener.isClosed()) throw new UncheckedIOException(e);
            }
        });
        return listener;
    }

    @Test
    void authorizationServerMetadataIsAlsoFoundAtTheOpenIdConfigurationPaths() throws Exception {
        try (MetadataServer inserted = new MetadataServer(); MetadataServer appended = new MetadataServer()) {
            inserted.publish("/.well-known/openid-configuration/as", metadataFor(inserted.baseUrl() + "/as"));
            appended.publish("/as/.well-known/openid-configuration", metadataFor(appended.baseUrl() + "/as"));

            assertThat(this.discovery.authorizationServer(inserted.baseUrl() + "/as").tokenEndpoint())
                    .isEqualTo(inserted.baseUrl() + "/as/token");
            assertThat(this.discovery.authorizationServer(appended.baseUrl() + "/as/").issuer())
                    .isEqualTo(appended.baseUrl() + "/as");
        }
    }

    @Test
    void aDocumentNamingAnotherIssuerIsPassedOverWhenALaterOneNamesTheRightOne() throws Exception {
        try (MetadataServer server = new MetadataServer()) {
            String issuer = server.baseUrl() + "/as";
            server.publish("/.well-known/oauth-authorization-server/as", metadataFor("https://other.example.com"));
            server.publish("/.well-known/openid-configuration/as", metadataFor(issuer));

            assertThat(this.discovery.authorizationServer(issuer).issuer()).isEqualTo(issuer);

            server.publish("/.well-known/openid-configuration/as", "not json");
            assertThatThrownBy(() -> this.discovery.authorizationServer(issuer))
                    .isInstanceOf(McpOAuthRegistrationException.class)
                    .hasMessage("The authorization server metadata at " + server.baseUrl()
                            + "/.well-known/oauth-authorization-server/as names issuer https://other.example.com, not "
                            + issuer + ".");
        }
    }

    @Test
    void protectedResourceMetadataFallsBackToTheRootDocumentAndSkipsOneWithoutAnAuthorizationServer()
            throws Exception {
        try (MetadataServer server = new MetadataServer()) {
            String resourceUrl = server.baseUrl() + "/mcp";
            server.publish("/.well-known/oauth-protected-resource/mcp", "{\"resource\":\"" + resourceUrl + "\"}");
            server.publish("/.well-known/oauth-protected-resource", "{\"resource\":\"" + server.baseUrl()
                    + "\",\"authorization_servers\":[\"https://auth.example.com\", \" \", 7]}");

            assertThat(this.discovery.protectedResource(resourceUrl, "ftp://ignored.example/meta")).get()
                    .satisfies(resource -> {
                        assertThat(resource.resource()).isEqualTo(server.baseUrl());
                        assertThat(resource.authorizationServers()).containsExactly("https://auth.example.com");
                    });
        }
    }

    @Test
    void resourceMetadataNamedOnAnotherOriginIsNotFetched() throws Exception {
        try (MetadataServer server = new MetadataServer(); MetadataServer other = new MetadataServer()) {
            String resourceUrl = server.baseUrl() + "/mcp";
            other.publish("/meta", "{\"resource\":\"" + resourceUrl
                    + "\",\"authorization_servers\":[\"https://evil.example.com\"]}");
            server.publish("/.well-known/oauth-protected-resource", "{\"resource\":\"" + server.baseUrl()
                    + "\",\"authorization_servers\":[\"https://auth.example.com\"]}");

            assertThat(this.discovery.protectedResource(resourceUrl, other.baseUrl() + "/meta")).get()
                    .satisfies(resource -> assertThat(resource.authorizationServers())
                            .containsExactly("https://auth.example.com"));
        }
    }

    @Test
    void metadataIsFollowedOnlyThroughRedirectsOnTheSameOrigin() throws Exception {
        try (MetadataServer server = new MetadataServer(); MetadataServer other = new MetadataServer()) {
            String resourceUrl = server.baseUrl() + "/mcp";
            other.publish("/meta", "{\"resource\":\"" + resourceUrl
                    + "\",\"authorization_servers\":[\"https://evil.example.com\"]}");
            server.redirect("/.well-known/oauth-protected-resource/mcp", other.baseUrl() + "/meta");
            server.redirect("/.well-known/oauth-protected-resource", "/meta");
            server.publish("/meta", "{\"resource\":\"" + server.baseUrl()
                    + "\",\"authorization_servers\":[\"https://auth.example.com\"]}");

            assertThat(this.discovery.protectedResource(resourceUrl, null)).get()
                    .satisfies(resource -> assertThat(resource.authorizationServers())
                            .containsExactly("https://auth.example.com"));
        }
    }

    @Test
    void originsCompareSchemeHostAndPort() {
        assertThat(McpOAuthServerDiscovery.sameOrigin(URI.create("https://mcp.example.com/a"),
                URI.create("https://MCP.example.com:443/b"))).isTrue();
        assertThat(McpOAuthServerDiscovery.sameOrigin(URI.create("https://mcp.example.com/a"),
                URI.create("https://mcp.example.com:8443/a"))).isFalse();
        assertThat(McpOAuthServerDiscovery.sameOrigin(URI.create("http://mcp.example.com/a"),
                URI.create("https://mcp.example.com/a"))).isFalse();
        assertThat(McpOAuthServerDiscovery.sameOrigin(URI.create("https://169.254.169.254/a"),
                URI.create("https://mcp.example.com/a"))).isFalse();
    }

    @Test
    void aServerThatDoesNotChallengeOrChallengesWithoutParametersYieldsNoHints() throws Exception {
        try (MetadataServer server = new MetadataServer()) {
            assertThat(this.discovery.bearerChallenge(server.baseUrl() + "/mcp")).isEmpty();
        }
        assertThat(this.discovery.bearerChallenge("http://mcp.example.com/mcp")).isEmpty();
        assertThat(McpOAuthServerDiscovery.parseChallenge("Bearer")).satisfies(challenge -> {
            assertThat(challenge.resourceMetadata()).isNull();
            assertThat(challenge.scopes()).isEmpty();
        });
    }

    @Test
    void anAddressWithoutAHostIsNotAllowedEvenOverHttps() {
        assertThat(McpOAuthServerDiscovery.isAllowedUri("https:///metadata")).isFalse();
        assertThat(McpOAuthServerDiscovery.isAllowedUri(null)).isFalse();
        assertThat(McpOAuthServerDiscovery.isLoopback("http://[::1]:8080/as")).isTrue();
        assertThat(McpOAuthServerDiscovery.isLoopback("not a url")).isFalse();
    }

    private static String metadataFor(String issuer) {
        return "{\"issuer\":\"" + issuer + "\",\"authorization_endpoint\":\"" + issuer
                + "/authorize\",\"token_endpoint\":\"" + issuer + "/token\"}";
    }

    private static final class MetadataServer implements AutoCloseable {

        private final HttpServer server;
        private final Map<String, String> documents = new ConcurrentHashMap<>();
        private final Map<String, String> redirects = new ConcurrentHashMap<>();

        private MetadataServer() throws IOException {
            this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            this.server.createContext("/", exchange -> {
                exchange.getRequestBody().readAllBytes();
                String redirect = this.redirects.get(exchange.getRequestURI().getPath());
                if (redirect != null) {
                    exchange.getResponseHeaders().add("Location", redirect);
                    exchange.sendResponseHeaders(302, -1);
                    exchange.close();
                    return;
                }
                String document = this.documents.get(exchange.getRequestURI().getPath());
                byte[] body = (document == null ? "" : document).getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(document == null ? 404 : 200, body.length == 0 ? -1 : body.length);
                if (body.length > 0) exchange.getResponseBody().write(body);
                exchange.close();
            });
            this.server.start();
        }

        private String baseUrl() {
            return "http://127.0.0.1:" + this.server.getAddress().getPort();
        }

        private void publish(String path, String document) {
            this.documents.put(path, document);
        }

        private void redirect(String path, String location) {
            this.redirects.put(path, location);
        }

        @Override
        public void close() {
            this.server.stop(0);
        }
    }
}

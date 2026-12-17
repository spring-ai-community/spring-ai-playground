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

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

final class FakeOAuthServer implements AutoCloseable {

    private final HttpServer server;
    final List<String> registrationBodies = new CopyOnWriteArrayList<>();
    final List<String> tokenBodies = new CopyOnWriteArrayList<>();
    private final AtomicInteger issuedClients = new AtomicInteger();
    volatile boolean publishesProtectedResource = true;
    volatile boolean publishesAtCustomPathOnly = false;
    volatile boolean sendsChallenge = true;
    volatile String challengeScope = "read write";
    volatile String advertisedResource;
    volatile String tokenEndpointAuthMethods = "[\"none\",\"client_secret_basic\"]";
    volatile boolean offersRegistration = true;
    volatile String advertisedIssuer;
    volatile int registrationStatus = 201;
    volatile String registrationErrorBody = "";
    volatile String issuedSecret;
    volatile String issuedAuthMethod = "none";
    volatile String authorizationEndpoint;
    volatile boolean advertisesTokenEndpoint = true;
    volatile String registrationAnswer;
    volatile boolean stallsRegistrationAnswer = false;

    FakeOAuthServer() throws IOException {
        this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        this.server.createContext("/", this::handle);
        this.server.start();
    }

    String baseUrl() {
        return "http://127.0.0.1:" + this.server.getAddress().getPort();
    }

    String resourceUrl() {
        return baseUrl() + "/mcp";
    }

    String issuer() {
        return baseUrl() + "/as";
    }

    private void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        switch (path) {
            case "/mcp" -> {
                if (!this.sendsChallenge) {
                    respond(exchange, 401, "");
                    return;
                }
                String metadata = this.publishesAtCustomPathOnly ? baseUrl() + "/meta/resource"
                        : baseUrl() + "/.well-known/oauth-protected-resource/mcp";
                String scope = this.challengeScope == null ? "" : ", scope=\"" + this.challengeScope + "\"";
                exchange.getResponseHeaders().add("WWW-Authenticate",
                        "Bearer realm=\"OAuth\", resource_metadata=\"" + metadata + "\"" + scope);
                respond(exchange, 401, "");
            }
            case "/.well-known/oauth-protected-resource/mcp", "/meta/resource" -> {
                boolean customPath = "/meta/resource".equals(path);
                if (!this.publishesProtectedResource || customPath != this.publishesAtCustomPathOnly) {
                    respond(exchange, 404, "");
                    return;
                }
                String resource = this.advertisedResource == null ? resourceUrl() : this.advertisedResource;
                respond(exchange, 200, "{\"resource\":\"" + resource + "\",\"authorization_servers\":[\""
                        + issuer() + "\"],\"scopes_supported\":[\"read\",\"write\",\"admin\"]}");
            }
            case "/.well-known/oauth-authorization-server/as" -> {
                String issuer = this.advertisedIssuer == null ? issuer() : this.advertisedIssuer;
                String registration = this.offersRegistration
                        ? ",\"registration_endpoint\":\"" + issuer() + "/register\"" : "";
                String authorization = this.authorizationEndpoint == null ? issuer() + "/authorize"
                        : this.authorizationEndpoint;
                String token = this.advertisesTokenEndpoint ? ",\"token_endpoint\":\"" + issuer() + "/token\"" : "";
                respond(exchange, 200, "{\"issuer\":\"" + issuer + "\",\"authorization_endpoint\":\""
                        + authorization + "\"" + token + registration
                        + ",\"token_endpoint_auth_methods_supported\":" + this.tokenEndpointAuthMethods + "}");
            }
            case "/as/register" -> {
                this.registrationBodies.add(body);
                if (this.stallsRegistrationAnswer) {
                    stall(exchange);
                    return;
                }
                if (this.registrationAnswer != null) {
                    respond(exchange, this.registrationStatus, this.registrationAnswer);
                    return;
                }
                if (this.registrationStatus / 100 != 2) {
                    respond(exchange, this.registrationStatus, this.registrationErrorBody);
                    return;
                }
                String secret = this.issuedSecret == null ? "" : ",\"client_secret\":\"" + this.issuedSecret + "\"";
                String method = this.issuedAuthMethod == null ? ""
                        : ",\"token_endpoint_auth_method\":\"" + this.issuedAuthMethod + "\"";
                respond(exchange, this.registrationStatus, "{\"client_id\":\"client-"
                        + this.issuedClients.incrementAndGet() + "\"" + method + secret + "}");
            }
            case "/as/token" -> {
                this.tokenBodies.add(body);
                respond(exchange, 200, "{\"access_token\":\"access-1\",\"token_type\":\"Bearer\","
                        + "\"expires_in\":3600,\"refresh_token\":\"refresh-1\"}");
            }
            default -> respond(exchange, 404, "");
        }
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        if (bytes.length > 0) {
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        }
        exchange.close();
    }

    private static void stall(HttpExchange exchange) throws IOException {
        exchange.sendResponseHeaders(201, 64);
        OutputStream out = exchange.getResponseBody();
        out.write('{');
        out.flush();
        try {
            Thread.sleep(2_000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        exchange.close();
    }

    @Override
    public void close() {
        this.server.stop(0);
    }
}

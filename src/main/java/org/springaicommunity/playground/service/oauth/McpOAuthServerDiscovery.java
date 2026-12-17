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

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class McpOAuthServerDiscovery {

    static final String PROTECTED_RESOURCE_PATH = "/.well-known/oauth-protected-resource";
    static final String AUTHORIZATION_SERVER_PATH = "/.well-known/oauth-authorization-server";
    static final String OPENID_CONFIGURATION_PATH = "/.well-known/openid-configuration";
    private static final int MAX_ERROR_DETAIL_CHARS = 300;
    private static final int MAX_REDIRECTS = 3;
    private static final Set<String> LOOPBACK_HOSTS = Set.of("localhost", "127.0.0.1", "[::1]", "::1");
    private static final Pattern CHALLENGE_PARAMETER = Pattern.compile("([A-Za-z_]+)\\s*=\\s*\"([^\"]*)\"");
    private static final String INITIALIZE_REQUEST = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\","
            + "\"params\":{\"protocolVersion\":\"2025-06-18\",\"capabilities\":{},"
            + "\"clientInfo\":{\"name\":\"spring-ai-playground\",\"version\":\"1\"}}}";

    public record BearerChallenge(String resourceMetadata, List<String> scopes) {}

    public record ProtectedResource(String resource, List<String> authorizationServers) {}

    public record AuthorizationServer(String issuer, String authorizationEndpoint, String tokenEndpoint,
            String registrationEndpoint, List<String> tokenEndpointAuthMethods) {}

    public record ClientRegistrationRequest(String clientName, List<String> redirectUris, List<String> scopes,
            String tokenEndpointAuthMethod) {}

    public record RegisteredClient(String clientId, String clientSecret, String tokenEndpointAuthMethod) {}

    private final HttpClient httpClient;
    private final Duration requestTimeout;
    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    public McpOAuthServerDiscovery(Duration requestTimeout) {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(requestTimeout)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        this.requestTimeout = requestTimeout;
    }

    public Optional<BearerChallenge> bearerChallenge(String resourceUrl) {
        if (!isAllowedUri(resourceUrl)) return Optional.empty();
        HttpRequest request = HttpRequest.newBuilder(URI.create(resourceUrl.trim()))
                .timeout(this.requestTimeout)
                .header("Accept", "application/json, text/event-stream")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(INITIALIZE_REQUEST))
                .build();
        HttpResponse<Void> response = send(request, HttpResponse.BodyHandlers.discarding());
        if (response.statusCode() != 401) return Optional.empty();
        return response.headers().allValues("WWW-Authenticate").stream()
                .filter(value -> value.regionMatches(true, 0, "Bearer", 0, "Bearer".length()))
                .findFirst()
                .map(McpOAuthServerDiscovery::parseChallenge);
    }

    static BearerChallenge parseChallenge(String header) {
        Map<String, String> parameters = new HashMap<>();
        Matcher matcher = CHALLENGE_PARAMETER.matcher(header);
        while (matcher.find()) parameters.putIfAbsent(matcher.group(1).toLowerCase(Locale.ROOT), matcher.group(2));
        String scope = parameters.getOrDefault("scope", "").strip();
        List<String> scopes = scope.isEmpty() ? List.of() : List.of(scope.split("\\s+"));
        String resourceMetadata = parameters.get("resource_metadata");
        return new BearerChallenge(resourceMetadata == null || resourceMetadata.isBlank() ? null
                : resourceMetadata.strip(), scopes);
    }

    public Optional<ProtectedResource> protectedResource(String resourceUrl, String resourceMetadataUrl) {
        if (!isAllowedUri(resourceUrl)) return Optional.empty();
        URI resource = URI.create(resourceUrl.trim());
        String path = trimTrailingSlash(resource.getRawPath());
        List<URI> candidates = new ArrayList<>();
        if (resourceMetadataUrl != null && isAllowedUri(resourceMetadataUrl)) {
            URI advertised = URI.create(resourceMetadataUrl.trim());
            if (sameOrigin(advertised, resource)) candidates.add(advertised);
        }
        if (!path.isEmpty()) candidates.add(origin(resource).resolve(PROTECTED_RESOURCE_PATH + path));
        candidates.add(origin(resource).resolve(PROTECTED_RESOURCE_PATH));
        for (URI candidate : candidates) {
            Optional<JsonNode> document = fetchJson(candidate);
            if (document.isEmpty()) continue;
            JsonNode node = document.get();
            List<String> servers = textList(node.get("authorization_servers"));
            String advertisedResource = text(node, "resource");
            if (servers.isEmpty() || advertisedResource == null) continue;
            if (!coversResource(advertisedResource, resourceUrl)) {
                throw new McpOAuthRegistrationException("The protected resource metadata at " + candidate
                        + " is for " + advertisedResource + ", not " + resourceUrl + ".");
            }
            return Optional.of(new ProtectedResource(advertisedResource, servers));
        }
        return Optional.empty();
    }

    static boolean coversResource(String advertised, String resourceUrl) {
        URI advertisedUri;
        URI resourceUri;
        try {
            advertisedUri = URI.create(advertised.trim());
            resourceUri = URI.create(resourceUrl.trim());
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (advertisedUri.getScheme() == null || advertisedUri.getRawAuthority() == null) return false;
        if (!advertisedUri.getScheme().equalsIgnoreCase(resourceUri.getScheme())
                || !advertisedUri.getRawAuthority().equalsIgnoreCase(resourceUri.getRawAuthority())) {
            return false;
        }
        String advertisedPath = trimTrailingSlash(advertisedUri.getRawPath());
        String resourcePath = trimTrailingSlash(resourceUri.getRawPath());
        return advertisedPath.isEmpty() || resourcePath.equals(advertisedPath)
                || resourcePath.startsWith(advertisedPath + "/");
    }

    public AuthorizationServer authorizationServer(String issuer) {
        URI issuerUri = requireAllowedUri(issuer, "authorization server");
        String path = trimTrailingSlash(issuerUri.getRawPath());
        URI origin = origin(issuerUri);
        List<URI> candidates = new ArrayList<>();
        candidates.add(origin.resolve(AUTHORIZATION_SERVER_PATH + path));
        candidates.add(origin.resolve(OPENID_CONFIGURATION_PATH + path));
        if (!path.isEmpty()) candidates.add(URI.create(trimTrailingSlash(issuer) + OPENID_CONFIGURATION_PATH));
        McpOAuthRegistrationException issuerMismatch = null;
        for (URI candidate : candidates) {
            Optional<JsonNode> document = fetchJson(candidate);
            if (document.isEmpty()) continue;
            JsonNode node = document.get();
            String advertisedIssuer = text(node, "issuer");
            if (advertisedIssuer == null || !sameIssuer(advertisedIssuer, issuer)) {
                if (issuerMismatch == null) {
                    issuerMismatch = new McpOAuthRegistrationException("The authorization server metadata at "
                            + candidate + " names issuer " + advertisedIssuer + ", not " + issuer + ".");
                }
                continue;
            }
            String authorizationEndpoint = text(node, "authorization_endpoint");
            String tokenEndpoint = text(node, "token_endpoint");
            if (authorizationEndpoint == null || tokenEndpoint == null) {
                throw new McpOAuthRegistrationException("The authorization server metadata at " + candidate
                        + " has no authorization or token endpoint.");
            }
            String registrationEndpoint = text(node, "registration_endpoint");
            requireAllowedUri(authorizationEndpoint, "authorization endpoint");
            requireAllowedUri(tokenEndpoint, "token endpoint");
            if (registrationEndpoint != null) requireAllowedUri(registrationEndpoint, "registration endpoint");
            return new AuthorizationServer(advertisedIssuer, authorizationEndpoint, tokenEndpoint,
                    registrationEndpoint, textList(node.get("token_endpoint_auth_methods_supported")));
        }
        if (issuerMismatch != null) throw issuerMismatch;
        throw new McpOAuthRegistrationException("No OAuth authorization server metadata found for " + issuer + ".");
    }

    public RegisteredClient register(String registrationEndpoint, ClientRegistrationRequest request) {
        ObjectNode body = this.objectMapper.createObjectNode();
        body.put("client_name", request.clientName());
        body.set("redirect_uris", this.objectMapper.valueToTree(request.redirectUris()));
        body.set("grant_types", this.objectMapper.valueToTree(List.of("authorization_code", "refresh_token")));
        body.set("response_types", this.objectMapper.valueToTree(List.of("code")));
        body.put("token_endpoint_auth_method", request.tokenEndpointAuthMethod());
        if (!request.scopes().isEmpty()) body.put("scope", String.join(" ", request.scopes()));
        HttpRequest httpRequest = HttpRequest.newBuilder(requireAllowedUri(registrationEndpoint,
                        "registration endpoint"))
                .timeout(this.requestTimeout)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        HttpResponse<String> response = send(httpRequest, HttpResponse.BodyHandlers.ofString());
        JsonNode node = parseJson(response.body()).orElse(null);
        if (response.statusCode() / 100 != 2) {
            throw new McpOAuthRegistrationException("Automatic client registration at " + registrationEndpoint
                    + " failed (HTTP " + response.statusCode() + ")" + errorDetail(node, response.body()));
        }
        String clientId = node == null ? null : text(node, "client_id");
        if (clientId == null) {
            throw new McpOAuthRegistrationException("Automatic client registration at " + registrationEndpoint
                    + " returned no client_id.");
        }
        return new RegisteredClient(clientId, text(node, "client_secret"), text(node, "token_endpoint_auth_method"));
    }

    static boolean sameIssuer(String advertised, String expected) {
        return trimTrailingSlash(advertised).equals(trimTrailingSlash(expected));
    }

    private Optional<JsonNode> fetchJson(URI uri) {
        URI current = uri;
        for (int redirects = 0; redirects <= MAX_REDIRECTS; redirects++) {
            HttpRequest request = HttpRequest.newBuilder(current)
                    .timeout(this.requestTimeout)
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> response = send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 3) {
                if (response.statusCode() != 200) return Optional.empty();
                return parseJson(response.body()).filter(JsonNode::isObject);
            }
            Optional<URI> next = redirectTarget(current, response);
            if (next.isEmpty()) return Optional.empty();
            current = next.get();
        }
        return Optional.empty();
    }

    private static Optional<URI> redirectTarget(URI current, HttpResponse<?> response) {
        Optional<String> location = response.headers().firstValue("Location");
        if (location.isEmpty()) return Optional.empty();
        try {
            URI target = current.resolve(location.get().trim());
            return sameOrigin(target, current) ? Optional.of(target) : Optional.empty();
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    static boolean sameOrigin(URI first, URI second) {
        if (first.getScheme() == null || second.getScheme() == null) return false;
        return first.getScheme().equalsIgnoreCase(second.getScheme()) && !host(first).isEmpty()
                && host(first).equals(host(second)) && effectivePort(first) == effectivePort(second);
    }

    private static int effectivePort(URI uri) {
        if (uri.getPort() != -1) return uri.getPort();
        return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
    }

    private <T> HttpResponse<T> send(HttpRequest request, HttpResponse.BodyHandler<T> bodyHandler) {
        CompletableFuture<HttpResponse<T>> exchange = this.httpClient.sendAsync(request, bodyHandler);
        try {
            return exchange.get(this.requestTimeout.multipliedBy(2).toMillis(), TimeUnit.MILLISECONDS);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            throw new McpOAuthRegistrationException("Could not reach " + request.uri() + ": " + cause.getMessage(),
                    cause);
        } catch (TimeoutException e) {
            exchange.cancel(true);
            throw new McpOAuthRegistrationException("No complete answer from " + request.uri() + " in time.", e);
        } catch (InterruptedException e) {
            exchange.cancel(true);
            Thread.currentThread().interrupt();
            throw new McpOAuthRegistrationException("Interrupted while calling " + request.uri() + ".", e);
        }
    }

    private Optional<JsonNode> parseJson(String body) {
        if (body == null || body.isBlank()) return Optional.empty();
        try {
            return Optional.of(this.objectMapper.readTree(body));
        } catch (JacksonException e) {
            return Optional.empty();
        }
    }

    private static String errorDetail(JsonNode node, String body) {
        String detail;
        if (node != null && text(node, "error") != null) {
            String description = text(node, "error_description");
            detail = text(node, "error") + (description == null ? "" : " - " + description);
        } else {
            detail = body == null ? "" : body.strip();
        }
        if (detail.isEmpty()) return ".";
        if (detail.length() > MAX_ERROR_DETAIL_CHARS) detail = detail.substring(0, MAX_ERROR_DETAIL_CHARS) + "...";
        return ": " + detail;
    }

    static URI requireAllowedUri(String value, String role) {
        URI uri;
        try {
            uri = URI.create(value.trim());
        } catch (IllegalArgumentException e) {
            throw new McpOAuthRegistrationException("The " + role + " is not a valid URL: " + value, e);
        }
        if (!isAllowedUri(uri)) {
            throw new McpOAuthRegistrationException("The " + role + " must be an HTTPS URL (plain HTTP is allowed "
                    + "only on this machine): " + value);
        }
        return uri;
    }

    static boolean isAllowedUri(String value) {
        try {
            return value != null && isAllowedUri(URI.create(value.trim()));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static boolean isAllowedUri(URI uri) {
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (host(uri).isEmpty()) return false;
        return "https".equals(scheme) || ("http".equals(scheme) && LOOPBACK_HOSTS.contains(host(uri)));
    }

    static boolean isLoopback(String value) {
        try {
            return value != null && LOOPBACK_HOSTS.contains(host(URI.create(value.trim())));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static String host(URI uri) {
        return uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
    }

    private static URI origin(URI uri) {
        return URI.create(uri.getScheme() + "://" + uri.getRawAuthority());
    }

    private static String trimTrailingSlash(String value) {
        if (value == null) return "";
        String trimmed = value.strip();
        while (trimmed.endsWith("/")) trimmed = trimmed.substring(0, trimmed.length() - 1);
        return trimmed;
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || !value.isString()) return null;
        String text = value.asString().strip();
        return text.isEmpty() ? null : text;
    }

    private static List<String> textList(JsonNode node) {
        List<String> values = new ArrayList<>();
        if (node == null || !node.isArray()) return values;
        for (JsonNode element : node) {
            if (element.isString() && !element.asString().isBlank()) values.add(element.asString().strip());
        }
        return values;
    }
}

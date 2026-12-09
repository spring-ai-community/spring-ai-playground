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
package org.springaicommunity.playground.service.mcp.registry;

import org.springaicommunity.playground.service.mcp.registry.McpRegistryServer.Argument;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryServer.Input;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryServer.Package;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryServer.Remote;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

@Component
public class McpRegistryClient {

    public static final int MINIMUM_QUERY_LENGTH = 3;
    static final int SEARCH_LIMIT = 40;
    static final int NOT_FOUND = 404;

    private static final String OFFICIAL_META = "io.modelcontextprotocol.registry/official";
    private static final String ACTIVE = "active";
    private static final String BOOLEAN_FORMAT = "boolean";
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final String USER_AGENT = "spring-ai-playground";

    public record Response(int status, String body) {}

    private final McpRegistryProperties properties;
    private final ObjectMapper objectMapper;
    private final Function<URI, Response> transport;

    @Autowired
    public McpRegistryClient(McpRegistryProperties properties, ObjectMapper objectMapper) {
        this(properties, objectMapper, McpRegistryClient::get);
    }

    McpRegistryClient(McpRegistryProperties properties, ObjectMapper objectMapper,
            Function<URI, Response> transport) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.transport = transport;
    }

    public List<McpRegistryServer> search(String query) {
        String needle = query == null ? "" : query.trim();
        if (needle.length() < MINIMUM_QUERY_LENGTH) {
            throw new IllegalArgumentException("Type at least " + MINIMUM_QUERY_LENGTH + " characters to search.");
        }
        JsonNode root = parse(send(URI.create(this.properties.baseUrl() + "?version=latest&limit=" + SEARCH_LIMIT
                + "&search=" + URLEncoder.encode(needle, StandardCharsets.UTF_8))));
        List<McpRegistryServer> servers = new ArrayList<>();
        for (JsonNode entry : root.path("servers")) {
            if (active(entry)) serverOf(serverNodeOf(entry)).ifPresent(servers::add);
        }
        return servers;
    }

    public Optional<McpRegistryServer> find(String registryName) {
        if (registryName == null || registryName.isBlank()) return Optional.empty();
        URI uri = URI.create(this.properties.baseUrl() + "/"
                + URLEncoder.encode(registryName.trim(), StandardCharsets.UTF_8) + "/versions/latest");
        Response response = send(uri);
        if (response.status() == NOT_FOUND) return Optional.empty();
        JsonNode entry = parse(response);
        if (!active(entry)) return Optional.empty();
        return serverOf(serverNodeOf(entry));
    }

    private static JsonNode serverNodeOf(JsonNode entry) {
        return entry.has("server") ? entry.get("server") : entry;
    }

    private Response send(URI uri) {
        if (!this.properties.searchEnabled()) {
            throw new McpRegistryException("MCP Registry search is turned off ("
                    + McpRegistryProperties.ENABLED_PROPERTY + "=false).");
        }
        try {
            return this.transport.apply(uri);
        } catch (McpRegistryException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new McpRegistryException("The MCP Registry did not answer. Check the network connection.", e);
        }
    }

    private JsonNode parse(Response response) {
        if (response.status() < 200 || response.status() >= 300) {
            throw new McpRegistryException("The MCP Registry answered with HTTP " + response.status() + ".");
        }
        try {
            return this.objectMapper.readTree(response.body());
        } catch (JacksonException e) {
            throw new McpRegistryException("The MCP Registry sent an answer that could not be read.", e);
        }
    }

    private static boolean active(JsonNode entry) {
        String status = entry.path("_meta").path(OFFICIAL_META).path("status").asString("");
        return status.isEmpty() || ACTIVE.equals(status);
    }

    private static Optional<McpRegistryServer> serverOf(JsonNode server) {
        String name = text(server, "name");
        if (name == null) return Optional.empty();
        List<Remote> remotes = new ArrayList<>();
        for (JsonNode remote : server.path("remotes")) {
            if (text(remote, "url") == null) continue;
            remotes.add(new Remote(text(remote, "type"), text(remote, "url"), inputsOf(remote.path("headers")),
                    variablesOf(remote.path("variables"))));
        }
        List<Package> packages = new ArrayList<>();
        for (JsonNode pack : server.path("packages")) {
            if (text(pack, "identifier") == null) continue;
            packages.add(new Package(text(pack, "registryType"), text(pack, "identifier"), text(pack, "version"),
                    text(pack.path("transport"), "type"), argumentsOf(pack.path("runtimeArguments")),
                    argumentsOf(pack.path("packageArguments")), inputsOf(pack.path("environmentVariables"))));
        }
        return Optional.of(new McpRegistryServer(name, text(server, "title"), text(server, "description"),
                text(server, "version"), remotes, packages));
    }

    private static List<Input> inputsOf(JsonNode inputs) {
        List<Input> parsed = new ArrayList<>();
        for (JsonNode input : inputs) {
            if (text(input, "name") != null) parsed.add(inputOf(text(input, "name"), input));
        }
        return parsed;
    }

    private static List<Input> variablesOf(JsonNode variables) {
        List<Input> parsed = new ArrayList<>();
        variables.properties().forEach(variable -> parsed.add(inputOf(variable.getKey(), variable.getValue())));
        return parsed;
    }

    private static Input inputOf(String name, JsonNode input) {
        return new Input(name, text(input, "value"), text(input, "default"),
                input.path("isRequired").asBoolean(false), input.path("isSecret").asBoolean(false));
    }

    private static List<Argument> argumentsOf(JsonNode arguments) {
        List<Argument> parsed = new ArrayList<>();
        for (JsonNode argument : arguments) {
            parsed.add(new Argument("named".equals(text(argument, "type")), text(argument, "name"),
                    text(argument, "value"), text(argument, "default"),
                    argument.path("isRequired").asBoolean(false), takesValue(argument)));
        }
        return parsed;
    }

    private static boolean takesValue(JsonNode argument) {
        String format = text(argument, "format");
        if (BOOLEAN_FORMAT.equals(format)) return false;
        return format != null || text(argument, "valueHint") != null || text(argument, "placeholder") != null
                || !argument.path("choices").isEmpty();
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (!value.isString()) return null;
        String text = value.asString();
        return text.isBlank() ? null : text;
    }

    private static Response get(URI uri) {
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(TIMEOUT)
                .header("Accept", "application/json").header("User-Agent", USER_AGENT).GET().build();
        try (HttpClient client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build()) {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            return new Response(response.statusCode(), response.body());
        } catch (IOException e) {
            throw new McpRegistryException("The MCP Registry could not be reached.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new McpRegistryException("The MCP Registry request was interrupted.", e);
        }
    }
}

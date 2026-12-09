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
package org.springaicommunity.playground.service.tool.runtime;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class ToolHttpFixtures {

    public static final String LOCATION = "tool-fixtures/http/";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private ToolHttpFixtures() {}

    public record Route(Pattern pattern, int status, String contentType, byte[] body, Map<String, String> headers) {

        public boolean matches(String url) {
            return this.pattern.matcher(url).find();
        }

        public String bodyText() {
            return new String(this.body, StandardCharsets.UTF_8);
        }
    }

    public static boolean exists(String toolName) {
        return ToolHttpFixtures.class.getClassLoader().getResource(LOCATION + toolName + ".json") != null;
    }

    public static List<Route> routes(String toolName) {
        try (InputStream in = ToolHttpFixtures.class.getClassLoader().getResourceAsStream(LOCATION + toolName + ".json")) {
            if (in == null) throw new IllegalStateException("no HTTP fixture for tool " + toolName + " at " + LOCATION);
            List<Route> routes = new ArrayList<>();
            for (JsonNode route : MAPPER.readTree(in).path("routes")) {
                routes.add(new Route(Pattern.compile(route.path("pattern").asText()), route.path("status").asInt(200),
                        route.path("contentType").asText("application/json"), body(route), headers(route)));
            }
            if (routes.isEmpty()) throw new IllegalStateException("HTTP fixture for tool " + toolName + " has no routes");
            return routes;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Map<String, String> headers(JsonNode route) {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("content-type", route.path("contentType").asText("application/json"));
        for (Map.Entry<String, JsonNode> header : route.path("headers").properties()) {
            headers.put(header.getKey().toLowerCase(Locale.ROOT), header.getValue().asText());
        }
        return Map.copyOf(headers);
    }

    private static byte[] body(JsonNode route) {
        if (route.has("json")) return MAPPER.writeValueAsString(route.get("json")).getBytes(StandardCharsets.UTF_8);
        if (route.has("bodyBase64")) return Base64.getDecoder().decode(route.get("bodyBase64").asText());
        return route.path("body").asText("").getBytes(StandardCharsets.UTF_8);
    }
}

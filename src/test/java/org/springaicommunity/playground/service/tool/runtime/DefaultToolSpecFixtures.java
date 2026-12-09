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

import org.springaicommunity.playground.SpringAiPlaygroundOptions.JsSandbox;
import org.springaicommunity.playground.service.tool.policy.EffectivePolicyResolver.EffectivePolicy;
import org.springaicommunity.playground.service.tool.runtime.JsToolExecutor.JsExecutionParams;
import org.springaicommunity.playground.service.tool.runtime.JsToolExecutor.JsExecutionResult;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class DefaultToolSpecFixtures {

    public static final String SPEC_LOCATION = "classpath*:tool/default-tool-specs*.json";

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final List<Map<String, Object>> SPECS = loadAll();
    private static final JsToolExecutor EXECUTOR = new JsToolExecutor(30L,
            new JsSandbox(true, true, false, false, 5_000_000L,
                    Set.of("java.lang.System", "java.lang.Runtime", "java.lang.ProcessBuilder",
                            "java.lang.Process", "java.lang.Class", "java.lang.invoke.*",
                            "java.lang.reflect.*"),
                    Set.of("java.lang.*", "java.math.*", "java.time.*", "java.util.*", "java.text.*"),
                    Map.of()),
            Path.of(System.getProperty("java.io.tmpdir")));

    private DefaultToolSpecFixtures() {}

    public static List<Map<String, Object>> allSpecs() {
        return SPECS;
    }

    public static List<String> shippedFileNames() {
        return Arrays.stream(resources()).map(Resource::getFilename).sorted().toList();
    }

    public static Map<String, Object> spec(String name) {
        return SPECS.stream().filter(spec -> name.equals(spec.get("name"))).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("no default tool named " + name));
    }

    public static JsExecutionResult runWithTestValues(String name, Path workspace) {
        Map<String, Object> spec = spec(name);
        return run(spec, testValueArguments(spec), workspace, null);
    }

    public static JsExecutionResult run(String name, Map<String, Object> arguments, Path workspace) {
        return run(spec(name), arguments, workspace, null);
    }

    public static JsExecutionResult runWithFetch(String name, Map<String, Object> arguments, FetchStub fetchStub) {
        return run(spec(name), arguments, null, fetchStub);
    }

    public static JsExecutionResult runWithFetch(String name, Map<String, Object> arguments, Path workspace,
                                                 FetchStub fetchStub) {
        return run(spec(name), arguments, workspace, fetchStub);
    }

    public static Map<String, Object> testValueArguments(String name) {
        return testValueArguments(spec(name));
    }

    public static Map<String, Object> testValueArguments(Map<String, Object> spec) {
        Map<String, Object> arguments = new LinkedHashMap<>();
        for (Map<String, Object> param : params(spec)) {
            arguments.put((String) param.get("name"),
                    coerce((String) param.get("testValue"), (String) param.get("type")));
        }
        return arguments;
    }

    public static Object coerce(String raw, String type) {
        boolean blank = raw == null || raw.isBlank();
        if (type == null) return raw;
        return switch (type.toUpperCase(Locale.ROOT)) {
            case "STRING" -> raw == null ? "" : raw;
            case "NUMBER" -> blank ? null : Double.parseDouble(raw);
            case "INTEGER" -> blank ? null : Long.parseLong(raw);
            case "BOOLEAN" -> blank ? null : Boolean.parseBoolean(raw);
            case "ARRAY" -> blank ? List.of() : MAPPER.readValue(raw, new TypeReference<List<Object>>() {});
            case "OBJECT" -> blank ? Map.of() : MAPPER.readValue(raw, new TypeReference<Map<String, Object>>() {});
            default -> raw;
        };
    }

    public static boolean isFsBacked(Map<String, Object> spec) {
        Map<?, ?> sandbox = (Map<?, ?>) spec.get("sandboxOverrides");
        if (sandbox == null) return false;
        return Boolean.TRUE.equals(sandbox.get("fileRead")) || Boolean.TRUE.equals(sandbox.get("fileWrite"));
    }

    public static boolean isNetwork(Map<String, Object> spec) {
        Map<?, ?> sandbox = (Map<?, ?>) spec.get("sandboxOverrides");
        if (sandbox == null || sandbox.get("networkMode") == null) return false;
        return !"blocked".equalsIgnoreCase(sandbox.get("networkMode").toString());
    }

    private static JsExecutionResult run(Map<String, Object> spec, Map<String, Object> arguments, Path workspace,
                                         FetchStub fetchStub) {
        Map<String, Object> merged = new LinkedHashMap<>(arguments);
        LinkedHashSet<String> declaredNames = new LinkedHashSet<>();
        LinkedHashSet<String> staticVariableNames = new LinkedHashSet<>();
        params(spec).forEach(param -> declaredNames.add((String) param.get("name")));
        Object staticVariables = spec.get("staticVariables");
        if (staticVariables instanceof List<?> entries) {
            for (Object item : entries) {
                if (!(item instanceof Map<?, ?> entry)) continue;
                entry.forEach((key, value) -> {
                    declaredNames.add((String) key);
                    staticVariableNames.add((String) key);
                    merged.putIfAbsent((String) key, value);
                });
            }
        }
        String code = (String) spec.get("code");
        if (fetchStub != null) code = fetchStub.prelude() + code;
        boolean fileAccess = workspace != null && isFsBacked(spec);
        EffectivePolicy policy = new EffectivePolicy(Set.of(), Set.of(), false, fileAccess, fileAccess, false, false,
                5_000_000L, 30L, true, null, null, null);
        return EXECUTOR.execute(new JsExecutionParams(merged, code, declaredNames, staticVariableNames), policy,
                fileAccess ? workspace : null);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> params(Map<String, Object> spec) {
        return (List<Map<String, Object>>) spec.getOrDefault("params", List.of());
    }

    private static Resource[] resources() {
        try {
            Resource[] found = new PathMatchingResourcePatternResolver().getResources(SPEC_LOCATION);
            Arrays.sort(found, Comparator.comparing(Resource::getFilename));
            return found;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<Map<String, Object>> loadAll() {
        List<Map<String, Object>> loaded = new ArrayList<>();
        for (Resource resource : resources()) {
            try (InputStream in = resource.getInputStream()) {
                loaded.addAll(MAPPER.readValue(in, new TypeReference<List<Map<String, Object>>>() {}));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return List.copyOf(loaded);
    }

    public static final class FetchStub {

        private final List<Map<String, Object>> routes = new ArrayList<>();

        public static FetchStub create() {
            return new FetchStub();
        }

        public static FetchStub fromFixture(String toolName) {
            FetchStub stub = new FetchStub();
            for (ToolHttpFixtures.Route route : ToolHttpFixtures.routes(toolName)) {
                stub.respond(route.pattern().pattern(), route.status(), route.bodyText(), route.contentType());
                stub.routes.getLast().put("headers", route.headers());
            }
            return stub;
        }

        public FetchStub json(String urlPattern, String body) {
            return respond(urlPattern, 200, body, "application/json");
        }

        public FetchStub text(String urlPattern, String body, String contentType) {
            return respond(urlPattern, 200, body, contentType);
        }

        public FetchStub status(String urlPattern, int status, String body) {
            return respond(urlPattern, status, body, "application/json");
        }

        public FetchStub respond(String urlPattern, int status, String body, String contentType) {
            Map<String, Object> route = new LinkedHashMap<>();
            route.put("pattern", urlPattern);
            route.put("status", status);
            route.put("body", body);
            route.put("contentType", contentType);
            this.routes.add(route);
            return this;
        }

        String prelude() {
            String routesJson = MAPPER.writeValueAsString(this.routes);
            return "const __fetchRoutes = " + routesJson + ";\n"
                    + "const fetch = (target, options) => {\n"
                    + "  const url = String(target);\n"
                    + "  const route = __fetchRoutes.find(candidate => new RegExp(candidate.pattern).test(url));\n"
                    + "  if (!route) throw new Error('unexpected fetch: ' + url);\n"
                    + "  const headerMap = Object.assign({ 'content-type': route.contentType }, route.headers || {});\n"
                    + "  return {\n"
                    + "    ok: route.status >= 200 && route.status < 300,\n"
                    + "    status: route.status,\n"
                    + "    statusText: String(route.status),\n"
                    + "    url,\n"
                    + "    headers: { get: name => headerMap[String(name).toLowerCase()] ?? null },\n"
                    + "    text: () => route.body,\n"
                    + "    json: () => JSON.parse(route.body),\n"
                    + "    arrayBuffer: () => new TextEncoder().encode(route.body).buffer,\n"
                    + "  };\n"
                    + "};\n";
        }
    }
}

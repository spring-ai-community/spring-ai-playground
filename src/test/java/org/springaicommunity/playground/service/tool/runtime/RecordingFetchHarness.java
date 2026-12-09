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
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class RecordingFetchHarness {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final JsToolExecutor EXECUTOR = new JsToolExecutor(30L,
            new JsSandbox(true, true, false, false, 5_000_000L,
                    Set.of("java.lang.System", "java.lang.Runtime", "java.lang.ProcessBuilder",
                            "java.lang.Process", "java.lang.Class", "java.lang.invoke.*",
                            "java.lang.reflect.*"),
                    Set.of("java.lang.*", "java.math.*", "java.time.*", "java.util.*", "java.text.*"),
                    Map.of()),
            Path.of(System.getProperty("java.io.tmpdir")));

    private static final String FETCH_PRELUDE = """
            const __requests = [];
            const fetch = (target, options) => {
              const url = String(target);
              const init = options || {};
              __requests.push({
                url,
                method: String(init.method || 'GET').toUpperCase(),
                headers: JSON.parse(JSON.stringify(init.headers || {})),
                body: init.body == null ? null : String(init.body),
              });
              const route = __routes.find(candidate => new RegExp(candidate.pattern).test(url));
              if (!route) throw new Error('unexpected fetch: ' + url);
              const headerMap = {};
              for (const [name, value] of Object.entries(route.headers)) headerMap[name.toLowerCase()] = value;
              return {
                ok: route.status >= 200 && route.status < 300,
                status: route.status,
                statusText: String(route.status),
                url: route.finalUrl ?? url,
                contentType: headerMap['content-type'] ?? null,
                headers: { get: name => headerMap[String(name).toLowerCase()] ?? null },
                text: () => route.body,
                json: () => JSON.parse(route.body),
              };
            };
            """;

    private final List<Map<String, Object>> routes = new ArrayList<>();

    private RecordingFetchHarness() {}

    static RecordingFetchHarness create() {
        return new RecordingFetchHarness();
    }

    RecordingFetchHarness json(String urlPattern, String body) {
        return respond(urlPattern, 200, body, Map.of("Content-Type", "application/json"), null);
    }

    RecordingFetchHarness text(String urlPattern, String body, String contentType) {
        return respond(urlPattern, 200, body, Map.of("Content-Type", contentType), null);
    }

    RecordingFetchHarness status(String urlPattern, int status, String body) {
        return respond(urlPattern, status, body, Map.of("Content-Type", "application/json"), null);
    }

    RecordingFetchHarness respond(String urlPattern, int status, String body, Map<String, String> headers,
                                  String finalUrl) {
        Map<String, Object> route = new LinkedHashMap<>();
        route.put("pattern", urlPattern);
        route.put("status", status);
        route.put("body", body);
        route.put("headers", headers);
        route.put("finalUrl", finalUrl);
        this.routes.add(route);
        return this;
    }

    Outcome run(String toolName, Map<String, Object> arguments) {
        Map<String, Object> spec = DefaultToolSpecFixtures.spec(toolName);
        Map<String, Object> merged = new LinkedHashMap<>(arguments);
        LinkedHashSet<String> declaredNames = new LinkedHashSet<>();
        paramsOf(spec).forEach(param -> declaredNames.add((String) param.get("name")));
        if (spec.get("staticVariables") instanceof List<?> entries) {
            for (Object item : entries) {
                if (!(item instanceof Map<?, ?> entry)) continue;
                entry.forEach((key, value) -> {
                    declaredNames.add((String) key);
                    merged.putIfAbsent((String) key, value);
                });
            }
        }
        String code = "const __routes = " + MAPPER.writeValueAsString(this.routes) + ";\n" + FETCH_PRELUDE
                + "const __toolResult = await (async () => {\n" + spec.get("code") + "\n})();\n"
                + "return { result: __toolResult, requests: __requests };\n";
        EffectivePolicy policy = new EffectivePolicy(Set.of(), Set.of(), false, false, false, false, false,
                5_000_000L, 30L, true, null, null, null);
        return new Outcome(EXECUTOR.execute(new JsExecutionParams(merged, code, declaredNames), policy, null));
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> paramsOf(Map<String, Object> spec) {
        return (List<Map<String, Object>>) spec.getOrDefault("params", List.of());
    }

    record Outcome(JsExecutionResult execution) {

        boolean ok() {
            return this.execution.isOk();
        }

        String error() {
            return this.execution.error();
        }

        Object result() {
            return envelope().get("result");
        }

        @SuppressWarnings("unchecked")
        Map<String, Object> resultMap() {
            return (Map<String, Object>) result();
        }

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> resultList() {
            return (List<Map<String, Object>>) result();
        }

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> requests() {
            return (List<Map<String, Object>>) envelope().get("requests");
        }

        Map<String, Object> request(int index) {
            return requests().get(index);
        }

        @SuppressWarnings("unchecked")
        Map<String, Object> requestHeaders(int index) {
            return (Map<String, Object>) request(index).get("headers");
        }

        Map<String, Object> requestBody(int index) {
            return MAPPER.readValue((String) request(index).get("body"), new TypeReference<Map<String, Object>>() {});
        }

        @SuppressWarnings("unchecked")
        private Map<String, Object> envelope() {
            if (!this.execution.isOk()) {
                throw new IllegalStateException("tool failed: " + this.execution.error());
            }
            return (Map<String, Object>) this.execution.result();
        }
    }
}

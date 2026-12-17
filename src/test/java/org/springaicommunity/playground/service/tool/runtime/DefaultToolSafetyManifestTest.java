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

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultToolSafetyManifestTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Pattern BLOCK_COMMENT = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);
    private static final Pattern LINE_COMMENT = Pattern.compile("(?m)^\\s*//.*$");
    private static final Map<String, Pattern> HELPER_USAGE = helperUsage();

    @TestFactory
    Stream<DynamicTest> toolSafetyMatchesTheSandboxOverridesAndTheHelpersTheCodeUses() {
        return DefaultToolSpecFixtures.allSpecs().stream()
                .map(spec -> DynamicTest.dynamicTest((String) spec.get("name"), () -> {
                    Map<String, Object> expected = expectedToolSafety(spec);
                    assertThat(spec.get("toolSafety"))
                            .as("toolSafety of %s should be %s", spec.get("name"), MAPPER.writeValueAsString(expected))
                            .isEqualTo(expected);
                }));
    }

    private static Map<String, Object> expectedToolSafety(Map<String, Object> spec) {
        Map<?, ?> sandbox = spec.get("sandboxOverrides") instanceof Map<?, ?> overrides ? overrides : Map.of();

        Map<String, Object> runtime = new LinkedHashMap<>();
        runtime.put("id", "spring-ai-playground/polyglot-js");
        runtime.put("minVersion", "0.2.0");
        runtime.put("ecmaVersion", "2024");
        runtime.put("javaInterop", false);
        runtime.put("helpers", helpersUsedBy((String) spec.get("code")));
        runtime.put("console", true);

        Map<String, Object> category = new LinkedHashMap<>();
        category.put("source", "builtin");
        category.put("id", spec.get("category"));

        Map<String, Object> network = new LinkedHashMap<>();
        network.put("mode", sandbox.get("networkMode") == null ? "blocked" : sandbox.get("networkMode"));
        network.put("hosts", sandbox.get("hostsAllow") instanceof List<?> hosts ? hosts : List.of());

        Map<String, Object> capabilities = new LinkedHashMap<>();
        capabilities.put("network", network);
        capabilities.put("fileRead", Boolean.TRUE.equals(sandbox.get("fileRead")));
        capabilities.put("fileWrite", Boolean.TRUE.equals(sandbox.get("fileWrite")));
        if (Boolean.TRUE.equals(sandbox.get("destructive"))) capabilities.put("destructive", true);

        Map<String, Object> toolSafety = new LinkedHashMap<>();
        toolSafety.put("version", "1.0");
        toolSafety.put("runtime", runtime);
        toolSafety.put("category", category);
        toolSafety.put("capabilities", capabilities);
        return toolSafety;
    }

    private static List<String> helpersUsedBy(String code) {
        String withoutComments = LINE_COMMENT.matcher(BLOCK_COMMENT.matcher(code).replaceAll("")).replaceAll("");
        List<String> helpers = new ArrayList<>();
        HELPER_USAGE.forEach((helper, usage) -> {
            if (usage.matcher(withoutComments).find()) helpers.add(helper);
        });
        return helpers;
    }

    private static Map<String, Pattern> helperUsage() {
        Map<String, Pattern> usage = new LinkedHashMap<>();
        usage.put("safety.http/v1", Pattern.compile("\\bfetch\\s*\\("));
        usage.put("safety.fs/v1", Pattern.compile("safety\\.fs\\."));
        usage.put("safety.parser/v1", Pattern.compile("safety\\.parser\\."));
        usage.put("tool-safety-helpers/v1#crypto", Pattern.compile("\\bcrypto\\.(subtle|getRandomValues|randomUUID)"));
        usage.put("tool-safety-helpers/v1#encoding",
                Pattern.compile("\\b(atob|btoa)\\s*\\(|\\bTextEncoder\\b|\\bTextDecoder\\b"));
        for (String namespace : List.of("text", "json", "jwt", "math", "crypto", "doc", "image", "archive")) {
            usage.put("safety." + namespace + "/v1", Pattern.compile("safety\\." + namespace + "\\."));
        }
        return usage;
    }
}

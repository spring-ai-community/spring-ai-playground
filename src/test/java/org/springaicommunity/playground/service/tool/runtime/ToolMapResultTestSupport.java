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

import org.springaicommunity.playground.service.tool.runtime.DefaultToolSpecFixtures.FetchStub;
import org.springaicommunity.playground.service.tool.runtime.JsToolExecutor.JsExecutionResult;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

abstract class ToolMapResultTestSupport {

    static Map<String, Object> ok(String tool, Map<String, Object> arguments) {
        JsExecutionResult result = DefaultToolSpecFixtures.run(tool, arguments, null);
        assertThat(result.isOk()).as("%s failed: %s", tool, result.error()).isTrue();
        assertThat(result.result()).isInstanceOf(Map.class);
        @SuppressWarnings("unchecked")
        Map<String, Object> map = (Map<String, Object>) result.result();
        return map;
    }

    static String fail(String tool, Map<String, Object> arguments) {
        JsExecutionResult result = DefaultToolSpecFixtures.run(tool, arguments, null);
        assertThat(result.isOk()).as("%s should fail but returned %s", tool, result.result()).isFalse();
        return result.error();
    }

    static double number(Object value) {
        return ((Number) value).doubleValue();
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> child(Map<String, Object> map, String key) {
        return (Map<String, Object>) map.get(key);
    }

    @SuppressWarnings("unchecked")
    static List<Object> list(Map<String, Object> map, String key) {
        return (List<Object>) map.get(key);
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> element(List<Object> items, int index) {
        return (Map<String, Object>) items.get(index);
    }

    static Map<String, Object> args(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) map.put((String) pairs[i], pairs[i + 1]);
        return map;
    }

    static Map<String, Object> fetched(String tool, Map<String, Object> arguments, FetchStub stub) {
        JsExecutionResult result = DefaultToolSpecFixtures.runWithFetch(tool, arguments, stub);
        assertThat(result.isOk()).as("%s failed: %s", tool, result.error()).isTrue();
        @SuppressWarnings("unchecked")
        Map<String, Object> map = (Map<String, Object>) result.result();
        return map;
    }

}

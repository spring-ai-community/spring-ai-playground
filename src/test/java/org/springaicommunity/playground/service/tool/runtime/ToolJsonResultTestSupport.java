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

import org.springaicommunity.playground.service.tool.runtime.JsToolExecutor.JsExecutionResult;
import tools.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

abstract class ToolJsonResultTestSupport {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    static Object runTestValues(String tool) {
        JsExecutionResult result = DefaultToolSpecFixtures.runWithTestValues(tool, null);
        assertThat(result.isOk()).as("%s error: %s", tool, result.error()).isTrue();
        return result.result();
    }

    static Object runOk(String tool, Map<String, Object> arguments) {
        JsExecutionResult result = DefaultToolSpecFixtures.run(tool, arguments, null);
        assertThat(result.isOk()).as("%s error: %s", tool, result.error()).isTrue();
        return result.result();
    }

    static String runError(String tool, Map<String, Object> arguments) {
        JsExecutionResult result = DefaultToolSpecFixtures.run(tool, arguments, null);
        assertThat(result.isOk()).as("%s unexpectedly succeeded: %s", tool, result.result()).isFalse();
        return result.error();
    }

    static String json(Object value) {
        return MAPPER.writeValueAsString(integralNumbersAsLongs(value));
    }

    private static Object integralNumbersAsLongs(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<Object, Object> copy = new LinkedHashMap<>();
            map.forEach((key, item) -> copy.put(key, integralNumbersAsLongs(item)));
            return copy;
        }
        if (value instanceof List<?> list) return list.stream().map(ToolJsonResultTestSupport::integralNumbersAsLongs).toList();
        if (value instanceof Double number && number == Math.rint(number) && Math.abs(number) < 1e15) {
            return number.longValue();
        }
        return value;
    }

}

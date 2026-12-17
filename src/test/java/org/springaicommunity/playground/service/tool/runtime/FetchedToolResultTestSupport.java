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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

abstract class FetchedToolResultTestSupport {

    static Map<String, Object> args(Object... keyValues) {
        Map<String, Object> arguments = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) arguments.put((String) keyValues[i], keyValues[i + 1]);
        return arguments;
    }

    static Map<?, ?> ok(JsExecutionResult result) {
        assertThat(result.isOk()).as("%s", result.error()).isTrue();
        assertThat(result.result()).isInstanceOf(Map.class);
        return (Map<?, ?>) result.result();
    }

    static void fails(JsExecutionResult result, String messageFragment) {
        assertThat(result.isOk()).as("expected failure, got %s", result.result()).isFalse();
        assertThat(result.error()).contains(messageFragment);
    }

    static Map<?, ?> first(Object list) {
        assertThat(list).isInstanceOf(List.class);
        assertThat((List<?>) list).isNotEmpty();
        return (Map<?, ?>) ((List<?>) list).getFirst();
    }

}

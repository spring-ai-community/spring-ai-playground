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

import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.tool.runtime.JsToolExecutor.JsExecutionResult;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class ChatUiToolsTest {

    private static final Pattern ACTION = Pattern.compile("```saip-action\\n(.*)\\n```", Pattern.DOTALL);

    @Test
    void askUserChoiceOutsideTheChatValidatesAndReportsUnavailable() {
        JsExecutionResult result = DefaultToolSpecFixtures.runWithTestValues("askUserChoice", null);

        assertThat(result.isOk()).as("%s", result.error()).isTrue();
        Map<?, ?> answer = (Map<?, ?>) result.result();
        assertThat(answer.get("answered")).isEqualTo(false);
        assertThat(answer.get("reason")).isEqualTo("unavailable");
        assertThat((String) answer.get("message"))
                .contains("\"Which chart type should I use for the quarterly sales report?\" with 3 options");
    }

    @Test
    void askUserChoiceRejectsOptionsOutsideTheContract() {
        assertRejected(Map.of("options", "[\"A\",\"B\"]"), "options must be a JSON array");
        assertRejected(Map.of("options", List.of("Only")), "2 to 6 entries, got 1");
        assertRejected(Map.of("options", List.of("A", "B", "C", "D", "E", "F", "G")), "2 to 6 entries, got 7");
        assertRejected(Map.of("options", List.of("Yes", "yes")), "option labels must be unique");
        assertRejected(Map.of("options", List.of("A", Map.of("title", "B"))), "options[2] has unknown key 'title'");
        assertRejected(Map.of("options", List.of("A", 7)), "options[2] must be a label string");
        assertRejected(Map.of("question", "  "), "question is required");
        assertRejected(Map.of("multiSelect", "yes"), "multiSelect must be true or false");
    }

    private static void assertRejected(Map<String, Object> overrides, String expectedError) {
        Map<String, Object> arguments = new LinkedHashMap<>(DefaultToolSpecFixtures.testValueArguments("askUserChoice"));
        arguments.putAll(overrides);
        JsExecutionResult result = DefaultToolSpecFixtures.run("askUserChoice", arguments, null);
        assertThat(result.isOk()).as("expected rejection for %s", overrides).isFalse();
        assertThat(result.error()).contains(expectedError);
    }
}

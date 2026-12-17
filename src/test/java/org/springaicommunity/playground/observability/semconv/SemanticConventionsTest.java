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
package org.springaicommunity.playground.observability.semconv;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SemanticConventionsTest {

    @Test
    void aResponseModelThatRepeatsItselfCollapsesToOneCopy() {
        assertThat(SemanticConventions.responseModel("qwen3.5:4b-mlxqwen3.5:4b-mlx")).isEqualTo("qwen3.5:4b-mlx");
        assertThat(SemanticConventions.responseModel("gpt-4ogpt-4ogpt-4o")).isEqualTo("gpt-4o");
    }

    @Test
    void anOrdinaryResponseModelIsKept() {
        assertThat(SemanticConventions.responseModel("qwen3.5:4b-mlx")).isEqualTo("qwen3.5:4b-mlx");
        assertThat(SemanticConventions.responseModel("llama3.2")).isEqualTo("llama3.2");
        assertThat(SemanticConventions.responseModel("")).isEmpty();
        assertThat(SemanticConventions.responseModel(null)).isNull();
    }

    @Test
    void everyPrimitiveTheClientTimesGetsItsMcpMethodName() {
        assertThat(SemanticConventions.mcpMethod("tools.call")).isEqualTo("tools/call");
        assertThat(SemanticConventions.mcpMethod("tools.list")).isEqualTo("tools/list");
        assertThat(SemanticConventions.mcpMethod("capabilities")).isEqualTo("initialize");
        assertThat(SemanticConventions.mcpMethod("roots.add")).isEqualTo("notifications/roots/list_changed");
        assertThat(SemanticConventions.mcpMethod("roots.remove")).isEqualTo("notifications/roots/list_changed");
    }

}

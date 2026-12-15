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

import io.micrometer.common.KeyValue;
import io.micrometer.observation.Observation;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.observation.ChatClientObservationContext;
import org.springframework.ai.chat.observation.ChatModelObservationContext;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.embedding.EmbeddingOptions;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.observation.EmbeddingModelObservationContext;
import org.springframework.ai.tool.definition.DefaultToolDefinition;
import org.springframework.ai.tool.observation.ToolCallingObservationContext;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SemanticConventionObservationFilterTest {

    private final SemanticConventionObservationFilter filter = new SemanticConventionObservationFilter();

    @Test
    void aChatClientCallIsAnAgentInvocation() {
        ChatClientObservationContext context = ChatClientObservationContext.builder()
                .request(ChatClientRequest.builder().prompt(new Prompt("hello")).build())
                .advisors(List.of())
                .build();
        context.addLowCardinalityKeyValue(KeyValue.of(SemanticConventions.GEN_AI_OPERATION_NAME, "framework"));

        this.filter.map(context);

        assertThat(valueOf(context, SemanticConventions.GEN_AI_OPERATION_NAME))
                .isEqualTo(SemanticConventions.OPERATION_INVOKE_AGENT);
    }

    @Test
    void aToolCallNamesItsToolAndType() {
        ToolCallingObservationContext context = ToolCallingObservationContext.builder()
                .toolDefinition(DefaultToolDefinition.builder().name("writeTextFile").description("")
                        .inputSchema("{\"type\":\"object\"}").build())
                .toolCallArguments("{}")
                .build();

        this.filter.map(context);

        assertThat(valueOf(context, SemanticConventions.GEN_AI_TOOL_NAME)).isEqualTo("writeTextFile");
        assertThat(valueOf(context, SemanticConventions.GEN_AI_TOOL_TYPE))
                .isEqualTo(SemanticConventions.TOOL_TYPE_FUNCTION);
    }

    @Test
    void anEmbeddingCallUsesTheStandardOperationAndProviderNames() {
        EmbeddingModelObservationContext context = EmbeddingModelObservationContext.builder()
                .embeddingRequest(new EmbeddingRequest(List.of("text"),
                        EmbeddingOptions.builder().model("qwen3-embedding").build()))
                .provider("ollama")
                .build();
        context.addLowCardinalityKeyValue(KeyValue.of(SemanticConventions.GEN_AI_OPERATION_NAME, "embedding"));

        this.filter.map(context);

        assertThat(valueOf(context, SemanticConventions.GEN_AI_OPERATION_NAME))
                .isEqualTo(SemanticConventions.OPERATION_EMBEDDINGS);
        assertThat(valueOf(context, SemanticConventions.GEN_AI_PROVIDER_NAME)).isEqualTo("ollama");
    }

    @Test
    void aChatCallKeepsChatAndGetsTheMappedProviderName() {
        ChatModelObservationContext context = ChatModelObservationContext.builder()
                .prompt(new Prompt("hello", ChatOptions.builder().model("gemini").build()))
                .provider("vertex_ai")
                .build();

        this.filter.map(context);

        assertThat(valueOf(context, SemanticConventions.GEN_AI_OPERATION_NAME))
                .isEqualTo(SemanticConventions.OPERATION_CHAT);
        assertThat(valueOf(context, SemanticConventions.GEN_AI_PROVIDER_NAME)).isEqualTo("gcp.vertex_ai");
    }

    @Test
    void otherObservationsKeepTheirOperationName() {
        Observation.Context context = new Observation.Context();
        context.addLowCardinalityKeyValue(KeyValue.of(SemanticConventions.GEN_AI_OPERATION_NAME, "framework"));

        this.filter.map(context);

        assertThat(valueOf(context, SemanticConventions.GEN_AI_OPERATION_NAME)).isEqualTo("framework");
        assertThat(context.getLowCardinalityKeyValue(SemanticConventions.GEN_AI_PROVIDER_NAME)).isNull();
    }

    private static String valueOf(Observation.Context context, String key) {
        return context.getLowCardinalityKeyValue(key).getValue();
    }
}

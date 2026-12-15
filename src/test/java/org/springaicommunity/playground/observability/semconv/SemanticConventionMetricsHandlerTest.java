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

import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.observation.ChatClientObservationContext;
import org.springframework.ai.chat.observation.ChatModelObservationContext;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;

import static org.assertj.core.api.Assertions.assertThat;

class SemanticConventionMetricsHandlerTest {

    private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
    private final ObservationRegistry observationRegistry = ObservationRegistry.create();

    SemanticConventionMetricsHandlerTest() {
        this.observationRegistry.observationConfig()
                .observationHandler(new SemanticConventionMetricsHandler(this.meterRegistry));
    }

    @Test
    void aModelCallThatEndsAfterItsChatIsStillCountedForTheAgent() {
        Observation chat = Observation.createNotStarted("chat", this::clientContext, this.observationRegistry).start();
        Observation model = Observation.createNotStarted("model", this::modelContext, this.observationRegistry)
                .parentObservation(chat).start();

        chat.stop();
        model.stop();

        DistributionSummary calls = this.meterRegistry
                .find(SemanticConventions.GEN_AI_INVOKE_AGENT_INFERENCE_CALLS).summary();
        assertThat(calls).isNotNull();
        assertThat(calls.totalAmount()).isEqualTo(1);
    }

    private ChatClientObservationContext clientContext() {
        return ChatClientObservationContext.builder()
                .request(ChatClientRequest.builder().prompt(prompt()).build())
                .build();
    }

    private ChatModelObservationContext modelContext() {
        return ChatModelObservationContext.builder().prompt(prompt()).provider("ollama").build();
    }

    private static Prompt prompt() {
        return new Prompt("hello", ChatOptions.builder().model("qwen").build());
    }
}

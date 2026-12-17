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

import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.observability.semconv.StreamingChunkAdvisor.ChunkClock;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.part.ReasoningPart;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.observation.ChatModelObservationContext;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class StreamingChunkAdvisorTest {

    private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
    private final ObservationRegistry observationRegistry = ObservationRegistry.create();

    StreamingChunkAdvisorTest() {
        this.observationRegistry.observationConfig()
                .observationHandler(new SemanticConventionMetricsHandler(this.meterRegistry));
    }

    @Test
    void aStreamedCallRecordsTimeToFirstChunkOnceAndEveryLaterChunkGap() {
        ChunkClock clock = new ChunkClock();
        Observation advisor = Observation.start("advisor", this.observationRegistry);
        advisor.getContext().put(ChunkClock.class, clock);
        Observation model = Observation.createNotStarted("model", this::chatContext, this.observationRegistry)
                .parentObservation(advisor).start();

        clock.mark(System.nanoTime());
        clock.mark(System.nanoTime());
        clock.mark(System.nanoTime());
        model.stop();
        advisor.stop();

        Timer firstChunk = this.meterRegistry.find(SemanticConventions.GEN_AI_TIME_TO_FIRST_CHUNK).timer();
        Timer perChunk = this.meterRegistry.find(SemanticConventions.GEN_AI_TIME_PER_OUTPUT_CHUNK).timer();
        assertThat(firstChunk).isNotNull();
        assertThat(firstChunk.count()).isEqualTo(1);
        assertThat(firstChunk.getId().getTag(SemanticConventions.GEN_AI_REQUEST_MODEL)).isEqualTo("qwen");
        assertThat(firstChunk.getId().getTag(SemanticConventions.GEN_AI_PROVIDER_NAME)).isEqualTo("ollama");
        assertThat(perChunk).isNotNull();
        assertThat(perChunk.count()).isEqualTo(2);
    }

    @Test
    void aCallWithoutChunksOrWithoutTheAdvisorRecordsNoChunkTiming() {
        Observation advisor = Observation.start("advisor", this.observationRegistry);
        advisor.getContext().put(ChunkClock.class, new ChunkClock());
        Observation.createNotStarted("model", this::chatContext, this.observationRegistry)
                .parentObservation(advisor).start().stop();
        Observation.createNotStarted("model", this::chatContext, this.observationRegistry).start().stop();
        advisor.stop();

        assertThat(this.meterRegistry.find(SemanticConventions.GEN_AI_TIME_TO_FIRST_CHUNK).timer()).isNull();
        assertThat(this.meterRegistry.find(SemanticConventions.GEN_AI_TIME_PER_OUTPUT_CHUNK).timer()).isNull();
        assertThat(this.meterRegistry.find(SemanticConventions.GEN_AI_INFERENCE_DURATION).timer().count())
                .isEqualTo(2);
    }

    @Test
    void onlyChunksWithTextReasoningOrToolCallsCount() {
        assertThat(StreamingChunkAdvisor.carriesOutput(response(new AssistantMessage("")))).isFalse();
        assertThat(StreamingChunkAdvisor.carriesOutput(response(new AssistantMessage(" ")))).isTrue();
        assertThat(StreamingChunkAdvisor.carriesOutput(response(AssistantMessage.builder()
                .reasoning(ReasoningPart.of("thinking")).build()))).isTrue();
        assertThat(StreamingChunkAdvisor.carriesOutput(response(AssistantMessage.builder()
                .toolCalls(List.of(new AssistantMessage.ToolCall("1", "function", "getTime", "{}"))).build())))
                .isTrue();
        assertThat(StreamingChunkAdvisor.carriesOutput(ChatClientResponse.builder().build())).isFalse();
    }

    @Test
    void runsInsideTheToolLoopRightBeforeTheModelCall() {
        int toolCallingOrder = ToolCallingAdvisor.builder().build().getOrder();

        assertThat(new StreamingChunkAdvisor().getOrder()).isGreaterThan(toolCallingOrder)
                .isLessThan(Integer.MAX_VALUE);
    }

    private ChatModelObservationContext chatContext() {
        return ChatModelObservationContext.builder()
                .prompt(new Prompt("hello", ChatOptions.builder().model("qwen").build()))
                .provider("ollama")
                .streaming(true)
                .build();
    }

    private static ChatClientResponse response(AssistantMessage message) {
        return ChatClientResponse.builder()
                .chatResponse(new ChatResponse(List.of(new Generation(message))))
                .build();
    }
}

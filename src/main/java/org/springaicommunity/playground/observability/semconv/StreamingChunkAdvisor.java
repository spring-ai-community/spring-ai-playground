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

import io.micrometer.observation.Observation;
import io.micrometer.observation.contextpropagation.ObservationThreadLocalAccessor;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.part.ReasoningPart;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.core.Ordered;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;

public class StreamingChunkAdvisor implements StreamAdvisor {

    static final int ORDER = Ordered.LOWEST_PRECEDENCE - 1;

    private static final List<String> REASONING_METADATA_KEYS = List.of("reasoningContent", "thinking");

    @Override
    public String getName() {
        return "StreamingChunkAdvisor";
    }

    @Override
    public int getOrder() {
        return ORDER;
    }

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
        return Flux.deferContextual(view -> {
            ChunkClock clock = new ChunkClock();
            Observation observation = view.getOrDefault(ObservationThreadLocalAccessor.KEY, null);
            if (observation != null) observation.getContext().put(ChunkClock.class, clock);
            return chain.nextStream(request).doOnNext(response -> {
                if (carriesOutput(response)) clock.mark(System.nanoTime());
            });
        });
    }

    static boolean carriesOutput(ChatClientResponse response) {
        ChatResponse chatResponse = response == null ? null : response.chatResponse();
        if (chatResponse == null) return false;
        for (Generation generation : chatResponse.getResults()) {
            if (carriesOutput(generation)) return true;
        }
        return false;
    }

    private static boolean carriesOutput(Generation generation) {
        AssistantMessage message = generation == null ? null : generation.getOutput();
        if (message == null) return false;
        if (StringUtils.hasLength(message.getText()) || message.hasToolCalls()) return true;
        for (ReasoningPart reasoning : message.getReasoning()) {
            if (StringUtils.hasLength(reasoning.text()) || StringUtils.hasLength(reasoning.summary())
                    || reasoning.payload() != null) {
                return true;
            }
        }
        for (String key : REASONING_METADATA_KEYS) {
            if (hasText(message.getMetadata().get(key)) || hasText(generation.getMetadata().get(key))) return true;
        }
        return false;
    }

    private static boolean hasText(Object value) {
        return value != null && StringUtils.hasLength(value.toString());
    }

    public static final class ChunkClock {

        private final List<Long> marks = new ArrayList<>();

        synchronized void mark(long nanos) {
            this.marks.add(nanos);
        }

        synchronized List<Long> since(long startNanos) {
            return this.marks.stream().filter(mark -> mark >= startNanos).toList();
        }
    }
}

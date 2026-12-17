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
package org.springaicommunity.playground.service.chat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springaicommunity.playground.config.MdcIdentityFilter;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class ChatServiceMdcTest {

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void subscribingThreadSeesTheTurnIdsOnlyWhileSubscribing() {
        AtomicReference<String> seenWhileSubscribing = new AtomicReference<>();
        Flux<String> source = Flux.defer(() -> {
            seenWhileSubscribing.set(MDC.get(ChatService.MDC_USER_MESSAGE_ID));
            return Flux.just("answer").delayElements(Duration.ofMillis(20), Schedulers.boundedElastic());
        });

        Flux<String> turn = ChatService.withSubscriberMdc(source,
                Map.of(ChatService.MDC_USER_MESSAGE_ID, "message-1", ChatService.MDC_CONVERSATION_ID, "Chat-1"));
        turn.subscribe();

        assertThat(seenWhileSubscribing.get()).isEqualTo("message-1");
        assertThat(MDC.get(ChatService.MDC_USER_MESSAGE_ID)).isNull();
        assertThat(MDC.get(ChatService.MDC_CONVERSATION_ID)).isNull();
        assertThat(turn.blockLast(Duration.ofSeconds(5))).isEqualTo("answer");
        assertThat(MDC.get(ChatService.MDC_USER_MESSAGE_ID)).isNull();
    }

    @Test
    void subscribingThreadKeepsItsOwnEntries() {
        MDC.put("userId", "person-1");

        ChatService.withSubscriberMdc(Flux.just("answer"), Map.of(ChatService.MDC_USER_MESSAGE_ID, "message-2"))
                .blockLast(Duration.ofSeconds(5));

        assertThat(MDC.get("userId")).isEqualTo("person-1");
        assertThat(MDC.get(ChatService.MDC_USER_MESSAGE_ID)).isNull();
    }

    @Test
    void stoppingFromARequestThreadKeepsItsIdentity() {
        MDC.put(MdcIdentityFilter.USER_ID, "person-1");
        MDC.put(MdcIdentityFilter.SESSION_ID, "session-1");
        Map<String, String> callerMdc = ChatService.turnMdcSnapshot();
        MDC.put(ChatService.MDC_CONVERSATION_ID, "Chat-1");

        ChatService.releaseTurnMdc(callerMdc, true, true);

        assertThat(MDC.get(MdcIdentityFilter.USER_ID)).isEqualTo("person-1");
        assertThat(MDC.get(MdcIdentityFilter.SESSION_ID)).isEqualTo("session-1");
        assertThat(MDC.get(ChatService.MDC_CONVERSATION_ID)).isNull();
    }

    @Test
    void finishingOnAWorkerThreadClearsTheTurnIdentity() {
        MDC.put(MdcIdentityFilter.USER_ID, "person-1");
        MDC.put(ChatService.MDC_CONVERSATION_ID, "Chat-1");

        ChatService.releaseTurnMdc(null, true, false);

        assertThat(MDC.get(MdcIdentityFilter.USER_ID)).isNull();
        assertThat(MDC.get(ChatService.MDC_CONVERSATION_ID)).isNull();
    }
}

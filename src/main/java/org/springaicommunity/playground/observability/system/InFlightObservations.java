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
package org.springaicommunity.playground.observability.system;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import org.springaicommunity.playground.observability.semconv.SpringObservationNames;
import org.springframework.ai.chat.client.observation.ChatClientObservationContext;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class InFlightObservations implements ObservationHandler<Observation.Context> {

    private static final String COUNTED = InFlightObservations.class.getName() + ".counted";
    private static final String STREAMING = InFlightObservations.class.getName() + ".streaming";
    private static final String SPRING_AI_PACKAGE = "org.springframework.ai.";

    private final Map<String, AtomicLong> running = new ConcurrentHashMap<>();
    private final AtomicLong streamingChatClients = new AtomicLong();

    @Override
    public boolean supportsContext(Observation.Context context) {
        if (context == null) return false;
        String name = context.getName();
        return name == null ? context.getClass().getName().startsWith(SPRING_AI_PACKAGE)
                : SpringObservationNames.OBSERVATIONS.contains(name);
    }

    @Override
    public void onStart(Observation.Context context) {
        String name = context.getName();
        if (name == null || !SpringObservationNames.OBSERVATIONS.contains(name)) return;
        this.running.computeIfAbsent(name, key -> new AtomicLong()).incrementAndGet();
        context.put(COUNTED, name);
        if (context instanceof ChatClientObservationContext chatClient && chatClient.isStream()) {
            this.streamingChatClients.incrementAndGet();
            context.put(STREAMING, Boolean.TRUE);
        }
    }

    @Override
    public void onStop(Observation.Context context) {
        String name = context.get(COUNTED);
        if (name == null) return;
        context.remove(COUNTED);
        this.running.get(name).decrementAndGet();
        if (context.remove(STREAMING) != null) this.streamingChatClients.decrementAndGet();
    }

    public long running(String observation) {
        AtomicLong count = this.running.get(observation);
        return count == null ? 0 : Math.max(0, count.get());
    }

    public long streamingChatClients() {
        return Math.max(0, this.streamingChatClients.get());
    }
}

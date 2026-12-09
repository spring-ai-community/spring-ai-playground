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
package org.springaicommunity.playground.observability.ollama;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springaicommunity.playground.service.chat.OllamaMonitorService;
import org.springaicommunity.playground.service.chat.OllamaMonitorService.OllamaStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class OllamaMetricsCollector {

    public static final String UP = "saip.ollama.up";
    public static final String RUNNING_MODELS = "saip.ollama.models.running";
    public static final String INSTALLED_MODELS = "saip.ollama.models.installed";
    public static final String VRAM_BYTES = "saip.ollama.vram.bytes";

    private static final Logger logger = LoggerFactory.getLogger(OllamaMetricsCollector.class);

    private final OllamaMonitorService monitor;
    private final OllamaMetricsRingBuffer buffer;
    private final MeterRegistry meterRegistry;
    private final AtomicBoolean gaugesRegistered = new AtomicBoolean();
    private final AtomicLong up = new AtomicLong();
    private final AtomicLong runningModels = new AtomicLong();
    private final AtomicLong installedModels = new AtomicLong();
    private final AtomicLong vramBytes = new AtomicLong();

    public OllamaMetricsCollector(OllamaMonitorService monitor, OllamaMetricsRingBuffer buffer,
            MeterRegistry meterRegistry) {
        this.monitor = monitor;
        this.buffer = buffer;
        this.meterRegistry = meterRegistry;
    }

    @Scheduled(fixedDelayString = "${spring.ai.playground.observability.ollama-metrics-sample-ms:5000}",
            initialDelayString = "${spring.ai.playground.observability.ollama-metrics-initial-delay-ms:5000}")
    public void sample() {
        try {
            OllamaStatus status = monitor.snapshot();
            if (!status.active() && !this.gaugesRegistered.get()) return;
            registerGauges();
            publish(status);
            if (!status.active()) return;
            buffer.record(status.reachable(), status.runningModels().size(),
                    status.totalVramBytes(), status.installedModels().size());
        } catch (RuntimeException e) {
            logger.warn("Ollama metrics capture failed: {}", e.getMessage());
        }
    }

    private void registerGauges() {
        if (!this.gaugesRegistered.compareAndSet(false, true)) return;
        Gauge.builder(UP, this.up, AtomicLong::get)
                .description("1 when the configured Ollama runtime answers, 0 otherwise")
                .register(this.meterRegistry);
        Gauge.builder(RUNNING_MODELS, this.runningModels, AtomicLong::get)
                .description("Models currently loaded in the Ollama runtime")
                .register(this.meterRegistry);
        Gauge.builder(INSTALLED_MODELS, this.installedModels, AtomicLong::get)
                .description("Models installed in the Ollama runtime")
                .register(this.meterRegistry);
        Gauge.builder(VRAM_BYTES, this.vramBytes, AtomicLong::get)
                .baseUnit("bytes")
                .description("VRAM held by the models loaded in the Ollama runtime")
                .register(this.meterRegistry);
    }

    private void publish(OllamaStatus status) {
        this.up.set(status.active() && status.reachable() ? 1 : 0);
        this.runningModels.set(status.runningModels().size());
        this.installedModels.set(status.installedModels().size());
        this.vramBytes.set(status.totalVramBytes());
    }
}

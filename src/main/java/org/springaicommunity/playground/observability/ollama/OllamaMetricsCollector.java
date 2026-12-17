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
import io.micrometer.core.instrument.Tags;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springaicommunity.playground.observability.semconv.PlaygroundConventions;
import org.springaicommunity.playground.observability.semconv.SemanticConventions;
import org.springaicommunity.playground.service.chat.OllamaMonitorService;
import org.springaicommunity.playground.service.chat.OllamaMonitorService.OllamaStatus;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class OllamaMetricsCollector {

    static final String BASE_URL_PROPERTY = "spring.ai.ollama.base-url";

    private static final Logger logger = LoggerFactory.getLogger(OllamaMetricsCollector.class);

    private final OllamaMonitorService monitor;
    private final OllamaMetricsRingBuffer buffer;
    private final MeterRegistry meterRegistry;
    private final Environment environment;
    private final AtomicBoolean gaugesRegistered = new AtomicBoolean();
    private final AtomicLong up = new AtomicLong();
    private final AtomicLong runningModels = new AtomicLong();
    private final AtomicLong installedModels = new AtomicLong();
    private final AtomicLong vramBytes = new AtomicLong();

    public OllamaMetricsCollector(OllamaMonitorService monitor, OllamaMetricsRingBuffer buffer,
            MeterRegistry meterRegistry, Environment environment) {
        this.monitor = monitor;
        this.buffer = buffer;
        this.meterRegistry = meterRegistry;
        this.environment = environment;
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
        Tags server = serverTags(
                this.environment.getProperty(BASE_URL_PROPERTY, OllamaMonitorService.DEFAULT_BASE_URL));
        Gauge.builder(PlaygroundConventions.OLLAMA_UP, this.up, AtomicLong::get)
                .tags(server)
                .description("1 when the configured Ollama runtime answers, 0 otherwise")
                .register(this.meterRegistry);
        Gauge.builder(PlaygroundConventions.OLLAMA_MODELS_LOADED, this.runningModels, AtomicLong::get)
                .tags(server)
                .description("Models currently loaded in the Ollama runtime")
                .register(this.meterRegistry);
        Gauge.builder(PlaygroundConventions.OLLAMA_MODELS_INSTALLED, this.installedModels, AtomicLong::get)
                .tags(server)
                .description("Models installed in the Ollama runtime")
                .register(this.meterRegistry);
        Gauge.builder(PlaygroundConventions.OLLAMA_VRAM_USAGE, this.vramBytes, AtomicLong::get)
                .tags(server)
                .baseUnit("bytes")
                .description("VRAM held by the models loaded in the Ollama runtime")
                .register(this.meterRegistry);
    }

    static Tags serverTags(String baseUrl) {
        URI uri;
        try {
            uri = URI.create(baseUrl.trim());
        } catch (IllegalArgumentException e) {
            return Tags.of(SemanticConventions.SERVER_ADDRESS, "", SemanticConventions.SERVER_PORT, "");
        }
        String host = uri.getHost() == null ? "" : uri.getHost();
        int port = uri.getPort() >= 0 ? uri.getPort() : "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
        return Tags.of(SemanticConventions.SERVER_ADDRESS, host, SemanticConventions.SERVER_PORT,
                host.isEmpty() ? "" : String.valueOf(port));
    }

    private void publish(OllamaStatus status) {
        this.up.set(status.active() && status.reachable() ? 1 : 0);
        this.runningModels.set(status.runningModels().size());
        this.installedModels.set(status.installedModels().size());
        this.vramBytes.set(status.totalVramBytes());
    }
}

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

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class SemanticConventionMeterFilterTest {

    private final SimpleMeterRegistry registry = newRegistry();

    private static SimpleMeterRegistry newRegistry() {
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        meterRegistry.config().commonTags("application", "playground");
        meterRegistry.config().meterFilter(new SemanticConventionMeterFilter());
        return meterRegistry;
    }

    @Test
    void springAiMetersAreDenied() {
        registry.timer("gen_ai.client.operation").record(1, TimeUnit.SECONDS);
        registry.timer("spring.ai.tool").record(1, TimeUnit.SECONDS);
        registry.timer("spring.ai.chat.client").record(1, TimeUnit.SECONDS);
        registry.timer("db.vector.client.operation").record(1, TimeUnit.SECONDS);
        registry.counter("gen_ai.client.token.usage").increment();

        assertThat(registry.getMeters()).isEmpty();
    }

    @Test
    void springAiInFlightTimersAndTheAdvisorTimerAreDenied() {
        registry.more().longTaskTimer("gen_ai.client.operation.active").start();
        registry.more().longTaskTimer("spring.ai.chat.client.active").start();
        registry.more().longTaskTimer("spring.ai.tool.active").start();
        registry.more().longTaskTimer("spring.ai.advisor.active").start();
        registry.more().longTaskTimer("db.vector.client.operation.active").start();
        registry.timer("spring.ai.advisor").record(1, TimeUnit.SECONDS);
        registry.more().longTaskTimer("http.server.request.duration.active").start();

        assertThat(registry.getMeters()).extracting(meter -> meter.getId().getName())
                .containsExactly("http.server.request.duration.active");
    }

    @Test
    void theGcPauseTimerBecomesJvmGcDurationWithTheCommonTagsKept() {
        registry.timer("jvm.gc.pause", "action", "end of minor GC", "gc", "G1 Young Generation", "cause",
                "G1 Evacuation Pause").record(5, TimeUnit.MILLISECONDS);

        Meter.Id id = registry.get(SemanticConventions.JVM_GC_DURATION).timer().getId();
        assertThat(id.getTags()).containsExactlyInAnyOrder(Tag.of("application", "playground"),
                Tag.of(SemanticConventions.JVM_GC_ACTION, "end of minor GC"),
                Tag.of(SemanticConventions.JVM_GC_NAME, "G1 Young Generation"));
    }

    @Test
    void theHttpClientTimerUsesTheOpenTelemetryNameAndKeys() {
        registry.timer("http.client.requests", "method", "GET", "status", "200", "client.name", "localhost", "uri",
                "/api/tags", "exception", "none", "outcome", "SUCCESS", "error", "none")
                .record(20, TimeUnit.MILLISECONDS);

        Timer timer = registry.get(SemanticConventions.HTTP_CLIENT_REQUEST_DURATION).timer();
        assertThat(timer.getId().getTags()).containsExactlyInAnyOrder(Tag.of("application", "playground"),
                Tag.of(SemanticConventions.HTTP_REQUEST_METHOD, "GET"),
                Tag.of(SemanticConventions.HTTP_RESPONSE_STATUS_CODE, "200"),
                Tag.of(SemanticConventions.SERVER_ADDRESS, "localhost"),
                Tag.of(SemanticConventions.URL_TEMPLATE, "/api/tags"), Tag.of(SemanticConventions.ERROR_TYPE, ""));
    }

    @Test
    void theHttpServerTimerLosesTheMicrometerOnlyTags() {
        registry.timer(SemanticConventions.HTTP_SERVER_REQUEST_DURATION, "http.request.method", "GET", "error.type",
                "none", "outcome", "SUCCESS", "error", "none").record(20, TimeUnit.MILLISECONDS);

        Meter.Id id = registry.get(SemanticConventions.HTTP_SERVER_REQUEST_DURATION).timer().getId();
        assertThat(id.getTags()).containsExactlyInAnyOrder(Tag.of("application", "playground"),
                Tag.of("http.request.method", "GET"), Tag.of(SemanticConventions.ERROR_TYPE, ""));
    }

    @Test
    void diskGaugesBecomeFilesystemUsageAndLimit() {
        Gauge.builder("disk.free", () -> 10.0).tag("path", "/data").strongReference(true).register(registry);
        Gauge.builder("disk.total", () -> 100.0).tag("path", "/data").strongReference(true).register(registry);

        assertThat(registry.get(SemanticConventions.SYSTEM_FILESYSTEM_USAGE)
                .tag(SemanticConventions.FILESYSTEM_MOUNTPOINT, "/data")
                .tag(SemanticConventions.FILESYSTEM_STATE, "free").gauge().value()).isEqualTo(10.0);
        assertThat(registry.get(SemanticConventions.SYSTEM_FILESYSTEM_LIMIT)
                .tag(SemanticConventions.FILESYSTEM_MOUNTPOINT, "/data").gauge().value()).isEqualTo(100.0);
    }

    @Test
    void otherMetersPassThroughUnchanged() {
        registry.counter("saip.hitl.decision", "saip.hitl.outcome", "approved").increment();

        assertThat(registry.get("saip.hitl.decision").tag("saip.hitl.outcome", "approved").counter().count())
                .isEqualTo(1.0);
    }

}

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

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.Timer;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public final class SemanticConventionMeters {


    private SemanticConventionMeters() {}

    public static Attributes attributes() {
        return new Attributes();
    }

    public static void mcpClientOperation(MeterRegistry registry, Attributes attributes, long durationNanos) {
        duration(registry, SemanticConventions.MCP_CLIENT_OPERATION_DURATION, SemanticConventions.MCP_BUCKETS,
                attributes.tags(SemanticConventions.MCP_CLIENT_ATTRIBUTES), durationNanos);
    }

    public static void mcpServerOperation(MeterRegistry registry, Attributes attributes, long durationNanos) {
        duration(registry, SemanticConventions.MCP_SERVER_OPERATION_DURATION, SemanticConventions.MCP_BUCKETS,
                attributes.tags(SemanticConventions.MCP_SERVER_ATTRIBUTES), durationNanos);
    }

    public static void mcpClientSession(MeterRegistry registry, Attributes attributes, long durationNanos) {
        duration(registry, SemanticConventions.MCP_CLIENT_SESSION_DURATION, SemanticConventions.SESSION_BUCKETS,
                attributes.tags(SemanticConventions.MCP_SESSION_ATTRIBUTES), durationNanos);
    }

    static void duration(MeterRegistry registry, String name, Duration[] buckets, List<Tag> tags,
            long durationNanos) {
        if (registry == null) return;
        Timer.builder(name)
                .tags(tags)
                .serviceLevelObjectives(buckets)
                .register(registry)
                .record(durationNanos, TimeUnit.NANOSECONDS);
    }

    static void tokens(MeterRegistry registry, String name, List<Tag> tags, long tokens) {
        if (registry == null || tokens <= 0) return;
        Counter.builder(name).tags(tags).register(registry).increment(tokens);
    }

    static void distribution(MeterRegistry registry, String name, double[] buckets, List<Tag> tags, long value) {
        if (registry == null || value < 0) return;
        DistributionSummary.builder(name)
                .tags(tags)
                .serviceLevelObjectives(buckets)
                .register(registry)
                .record(value);
    }

    public static final class Attributes {

        private final Map<String, String> values = new HashMap<>();

        private Attributes() {}

        public Attributes with(String key, String value) {
            if (value != null && !value.isBlank()) this.values.put(key, value);
            return this;
        }

        List<Tag> tags(List<String> keys) {
            return keys.stream().map(key -> Tag.of(key, this.values.getOrDefault(key, ""))).toList();
        }
    }
}

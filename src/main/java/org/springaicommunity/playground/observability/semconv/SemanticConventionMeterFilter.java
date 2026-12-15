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

import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.config.MeterFilter;
import io.micrometer.core.instrument.config.MeterFilterReply;
import io.micrometer.core.instrument.distribution.DistributionStatisticConfig;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class SemanticConventionMeterFilter implements MeterFilter {

    static final Set<String> REPLACED_METERS = Set.of(SpringObservationNames.MODEL_OPERATION,
            SpringObservationNames.TOKEN_USAGE, SpringObservationNames.TOOL, SpringObservationNames.CHAT_CLIENT,
            SpringObservationNames.VECTOR_STORE_OPERATION);

    static final Set<String> DROPPED_METERS = Set.of(SpringObservationNames.ADVISOR,
            SpringObservationNames.CHAT_CLIENT_ACTIVE, SpringObservationNames.ADVISOR_ACTIVE,
            SpringObservationNames.TOOL_ACTIVE, SpringObservationNames.MODEL_OPERATION_ACTIVE,
            SpringObservationNames.VECTOR_STORE_OPERATION_ACTIVE);

    private static final String NONE = "none";

    private static final Map<String, String> HTTP_CLIENT_KEYS = Map.of(
            "method", SemanticConventions.HTTP_REQUEST_METHOD,
            "status", SemanticConventions.HTTP_RESPONSE_STATUS_CODE,
            "client.name", SemanticConventions.SERVER_ADDRESS,
            "uri", SemanticConventions.URL_TEMPLATE,
            "exception", SemanticConventions.ERROR_TYPE);

    private static final Map<String, Renamed> RENAMED_METERS = Map.of(
            SpringObservationNames.JVM_GC_PAUSE, new Renamed(SemanticConventions.JVM_GC_DURATION,
                    Map.of("action", SemanticConventions.JVM_GC_ACTION, "gc", SemanticConventions.JVM_GC_NAME),
                    Set.of("cause"), Map.of()),
            SpringObservationNames.DISK_FREE, new Renamed(SemanticConventions.SYSTEM_FILESYSTEM_USAGE,
                    Map.of("path", SemanticConventions.FILESYSTEM_MOUNTPOINT), Set.of(),
                    Map.of(SemanticConventions.FILESYSTEM_STATE, "free")),
            SpringObservationNames.DISK_TOTAL, new Renamed(SemanticConventions.SYSTEM_FILESYSTEM_LIMIT,
                    Map.of("path", SemanticConventions.FILESYSTEM_MOUNTPOINT), Set.of(), Map.of()),
            SpringObservationNames.SYSTEM_CPU_USAGE, new Renamed(SemanticConventions.JVM_SYSTEM_CPU_UTILIZATION,
                    Map.of(), Set.of(), Map.of()),
            SpringObservationNames.SYSTEM_LOAD_AVERAGE_1M, new Renamed(SemanticConventions.JVM_SYSTEM_CPU_LOAD_1M,
                    Map.of(), Set.of(), Map.of()),
            SpringObservationNames.HTTP_CLIENT_REQUESTS, new Renamed(SemanticConventions.HTTP_CLIENT_REQUEST_DURATION,
                    HTTP_CLIENT_KEYS, Set.of("outcome", "error"), Map.of()),
            SpringObservationNames.HTTP_CLIENT_REQUESTS_ACTIVE, new Renamed(
                    SpringObservationNames.HTTP_CLIENT_REQUEST_DURATION_ACTIVE, HTTP_CLIENT_KEYS,
                    Set.of("outcome", "error"), Map.of()),
            SemanticConventions.HTTP_SERVER_REQUEST_DURATION, new Renamed(
                    SemanticConventions.HTTP_SERVER_REQUEST_DURATION, Map.of(), Set.of("outcome", "error"), Map.of()));

    @Override
    public MeterFilterReply accept(Meter.Id id) {
        String name = id.getName();
        boolean denied = REPLACED_METERS.contains(name) || DROPPED_METERS.contains(name);
        return denied ? MeterFilterReply.DENY : MeterFilterReply.NEUTRAL;
    }

    @Override
    public Meter.Id map(Meter.Id id) {
        Renamed renamed = RENAMED_METERS.get(id.getName());
        if (renamed == null) return id;
        List<Tag> tags = new ArrayList<>();
        for (Tag tag : id.getTagsAsIterable()) {
            if (renamed.droppedKeys().contains(tag.getKey())) continue;
            String key = renamed.tagKeys().getOrDefault(tag.getKey(), tag.getKey());
            boolean noError = SemanticConventions.ERROR_TYPE.equals(key) && NONE.equals(tag.getValue());
            tags.add(Tag.of(key, noError ? "" : tag.getValue()));
        }
        renamed.addedTags().forEach((key, value) -> tags.add(Tag.of(key, value)));
        return id.withName(renamed.name()).replaceTags(tags);
    }

    @Override
    public DistributionStatisticConfig configure(Meter.Id id, DistributionStatisticConfig config) {
        if (SemanticConventions.JVM_GC_DURATION.equals(id.getName())) {
            return withBuckets(config, SemanticConventions.GC_BUCKETS);
        }
        if (SemanticConventions.HTTP_SERVER_REQUEST_DURATION.equals(id.getName())
                || SemanticConventions.HTTP_CLIENT_REQUEST_DURATION.equals(id.getName())) {
            return withBuckets(config, SemanticConventions.HTTP_BUCKETS);
        }
        return config;
    }

    private static DistributionStatisticConfig withBuckets(DistributionStatisticConfig config,
            Duration[] buckets) {
        double[] nanos = new double[buckets.length];
        for (int index = 0; index < buckets.length; index++) {
            nanos[index] = buckets[index].toNanos();
        }
        return DistributionStatisticConfig.builder().serviceLevelObjectives(nanos).build().merge(config);
    }

    private record Renamed(String name, Map<String, String> tagKeys, Set<String> droppedKeys,
            Map<String, String> addedTags) {}
}

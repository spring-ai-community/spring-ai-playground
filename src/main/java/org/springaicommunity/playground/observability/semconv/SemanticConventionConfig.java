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

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.composite.CompositeMeterRegistry;
import org.springframework.boot.micrometer.metrics.autoconfigure.MeterRegistryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class SemanticConventionConfig {

    @Bean
    SemanticConventionMeterFilter semanticConventionMeterFilter() {
        return new SemanticConventionMeterFilter();
    }

    @Bean
    MeterRegistryCustomizer<CompositeMeterRegistry> semanticConventionCompositeCustomizer(
            SemanticConventionMeterFilter filter) {
        return registry -> registry.config().meterFilter(filter);
    }

    @Bean
    SemanticConventionMetricsHandler semanticConventionMetricsHandler(MeterRegistry meterRegistry) {
        return new SemanticConventionMetricsHandler(meterRegistry);
    }

    @Bean
    SemanticConventionObservationFilter semanticConventionObservationFilter() {
        return new SemanticConventionObservationFilter();
    }

    @Bean
    StreamingChunkAdvisor streamingChunkAdvisor() {
        return new StreamingChunkAdvisor();
    }
}

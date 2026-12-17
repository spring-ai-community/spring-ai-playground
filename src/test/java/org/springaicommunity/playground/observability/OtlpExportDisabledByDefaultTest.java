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
package org.springaicommunity.playground.observability;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.tracing.Tracer;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.sdk.logs.export.LogRecordExporter;
import io.opentelemetry.sdk.trace.export.SpanExporter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "management.opentelemetry.map-environment-variables=false")
class OtlpExportDisabledByDefaultTest {

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void tracerIsPresentWithoutAnyExporter() {
        assertThat(applicationContext.getBeanNamesForType(Tracer.class)).isNotEmpty();
        assertThat(applicationContext.getBeanNamesForType(OpenTelemetry.class)).isNotEmpty();
        assertThat(applicationContext.getBeanNamesForType(SpanExporter.class)).isEmpty();
        assertThat(applicationContext.getBeanNamesForType(LogRecordExporter.class)).isEmpty();
        assertThat(applicationContext.getBeanNamesForType(OtlpLogAppenderInstaller.class)).isEmpty();
        assertThat(applicationContext.getBeansOfType(MeterRegistry.class).values())
                .noneMatch(registry -> registry.getClass().getSimpleName().equals("OtlpMeterRegistry"));
    }

    @Test
    void metricsPushIsOffUntilACollectorIsConfigured() {
        assertThat(applicationContext.getEnvironment()
                .getProperty("management.otlp.metrics.export.enabled", Boolean.class)).isFalse();
    }
}

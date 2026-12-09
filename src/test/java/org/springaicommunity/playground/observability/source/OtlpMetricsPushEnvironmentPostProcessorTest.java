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
package org.springaicommunity.playground.observability.source;

import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.identity.DeviceIdProvider;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.FileSystemResource;
import org.springframework.mock.env.MockEnvironment;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class OtlpMetricsPushEnvironmentPostProcessorTest {

    private static final String ENABLED = "management.otlp.metrics.export.enabled";

    private static OtlpMetricsPushEnvironmentPostProcessor processor(Map<String, String> systemEnvironment) {
        return new OtlpMetricsPushEnvironmentPostProcessor(systemEnvironment::get);
    }

    @Test
    void metricsPushStaysOffWithoutACollector() {
        MockEnvironment environment = new MockEnvironment();

        processor(Map.of()).postProcessEnvironment(environment, null);

        assertThat(environment.getProperty(ENABLED)).isEqualTo("false");
    }

    @Test
    void theStandardEndpointVariableTurnsMetricsPushOn() {
        MockEnvironment generic = new MockEnvironment();
        MockEnvironment metricsOnly = new MockEnvironment();

        processor(Map.of("OTEL_EXPORTER_OTLP_ENDPOINT", "http://collector:4318")).postProcessEnvironment(generic, null);
        processor(Map.of("OTEL_EXPORTER_OTLP_METRICS_ENDPOINT", "http://collector:4318/v1/metrics"))
                .postProcessEnvironment(metricsOnly, null);

        assertThat(generic.getProperty(ENABLED)).isEqualTo("true");
        assertThat(metricsOnly.getProperty(ENABLED)).isEqualTo("true");
    }

    @Test
    void aMetricsUrlPropertyTurnsMetricsPushOn() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("management.otlp.metrics.export.url", "http://collector:4318/v1/metrics");

        processor(Map.of()).postProcessEnvironment(environment, null);

        assertThat(environment.getProperty(ENABLED)).isEqualTo("true");
    }

    @Test
    void anExplicitSwitchInAnyConfigurationWinsOverTheDefault() {
        MockEnvironment environment = new MockEnvironment().withProperty(ENABLED, "false");

        processor(Map.of("OTEL_EXPORTER_OTLP_ENDPOINT", "http://collector:4318"))
                .postProcessEnvironment(environment, null);

        assertThat(environment.getProperty(ENABLED)).isEqualTo("false");
    }

    @Test
    void aDisabledSdkOrIgnoredEnvironmentVariablesKeepMetricsPushOff() {
        MockEnvironment sdkDisabled = new MockEnvironment();
        MockEnvironment variablesIgnored = new MockEnvironment()
                .withProperty("management.opentelemetry.map-environment-variables", "false");
        MockEnvironment openTelemetryOff = new MockEnvironment()
                .withProperty("management.opentelemetry.enabled", "false")
                .withProperty("management.otlp.metrics.export.url", "http://collector:4318/v1/metrics");

        processor(Map.of("OTEL_EXPORTER_OTLP_ENDPOINT", "http://collector:4318", "OTEL_SDK_DISABLED", "true"))
                .postProcessEnvironment(sdkDisabled, null);
        processor(Map.of("OTEL_EXPORTER_OTLP_ENDPOINT", "http://collector:4318"))
                .postProcessEnvironment(variablesIgnored, null);
        processor(Map.of()).postProcessEnvironment(openTelemetryOff, null);

        assertThat(sdkDisabled.getProperty(ENABLED)).isEqualTo("false");
        assertThat(variablesIgnored.getProperty(ENABLED)).isEqualTo("false");
        assertThat(openTelemetryOff.getProperty(ENABLED)).isEqualTo("false");
    }

    @Test
    void theBundledConfigurationLeavesTheSwitchAndTheSourceDefaultsToTheStandardVariables() throws IOException {
        StandardEnvironment environment = new StandardEnvironment();
        List<PropertySource<?>> bundled = new YamlPropertySourceLoader().load("bundled",
                new FileSystemResource("src/main/resources/application.yaml"));
        bundled.forEach(environment.getPropertySources()::addLast);

        assertThat(bundled).isNotEmpty();
        assertThat(environment.containsProperty(ENABLED)).isFalse();
        assertThat(environment.containsProperty(SourceIdentity.ENVIRONMENT_PROPERTY)).isFalse();
        assertThat(environment.containsProperty(SourceIdentity.KIND_PROPERTY)).isFalse();

        SourceIdentity identity = SourceIdentity.resolve(environment,
                Map.of("OTEL_RESOURCE_ATTRIBUTES", "deployment.environment.name=prod%20eu")::get,
                new DeviceIdProvider());

        assertThat(identity.environment()).isEqualTo("prod eu");
    }
}

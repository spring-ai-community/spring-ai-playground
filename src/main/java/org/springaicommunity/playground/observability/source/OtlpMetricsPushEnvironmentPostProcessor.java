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

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.Environment;
import org.springframework.core.env.MapPropertySource;

import java.util.Map;
import java.util.function.Function;

public class OtlpMetricsPushEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    static final String PROPERTY_SOURCE_NAME = "saipOtlpMetricsPush";

    private final Function<String, String> systemEnvironment;

    public OtlpMetricsPushEnvironmentPostProcessor() {
        this(System::getenv);
    }

    OtlpMetricsPushEnvironmentPostProcessor(Function<String, String> systemEnvironment) {
        this.systemEnvironment = systemEnvironment;
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME,
                Map.of(OtlpCollector.METRICS_ENABLED_PROPERTY,
                        String.valueOf(metricsCollectorConfigured(environment)))));
    }

    private boolean metricsCollectorConfigured(Environment environment) {
        if (!environment.getProperty(OtlpCollector.OPENTELEMETRY_ENABLED_PROPERTY, Boolean.class, true)) return false;
        if (hasText(environment.getProperty(OtlpCollector.METRICS_PROPERTY))) return true;
        if (!environment.getProperty(OtlpCollector.MAP_ENVIRONMENT_VARIABLES_PROPERTY, Boolean.class, true)) {
            return false;
        }
        if (Boolean.parseBoolean(this.systemEnvironment.apply(OtlpCollector.SDK_DISABLED_ENV))) return false;
        return hasText(this.systemEnvironment.apply(OtlpCollector.METRICS_ENDPOINT_ENV))
                || hasText(this.systemEnvironment.apply(OtlpCollector.ENDPOINT_ENV));
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE - 1;
    }

}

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

import org.springaicommunity.playground.observability.semconv.SemanticConventions;
import org.springaicommunity.playground.service.identity.DeviceIdProvider;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.function.Function;

public class SourceAttributesEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    static final String PROPERTY_SOURCE_NAME = "saipSourceAttributes";
    static final String RESOURCE_ATTRIBUTES_PREFIX = "management.opentelemetry.resource-attributes.";
    static final String METRICS_TAGS_PREFIX = "management.metrics.tags.";
    private static final String BUILD_INFO = "META-INF/build-info.properties";
    private static final String BUILD_VERSION = "build.version";

    private final Function<String, String> systemEnvironment;

    public SourceAttributesEnvironmentPostProcessor() {
        this(System::getenv);
    }

    SourceAttributesEnvironmentPostProcessor(Function<String, String> systemEnvironment) {
        this.systemEnvironment = systemEnvironment;
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        SourceIdentity identity = SourceIdentity.resolve(environment, this.systemEnvironment, new DeviceIdProvider());
        Map<String, Object> properties = new LinkedHashMap<>();
        identity.attributes().forEach((key, value) -> {
            properties.put(RESOURCE_ATTRIBUTES_PREFIX + key, value);
            properties.put(METRICS_TAGS_PREFIX + key, value);
        });
        if (!SourceIdentity.otelResourceAttributes(this.systemEnvironment)
                .containsKey(SemanticConventions.SERVICE_VERSION)) {
            buildVersion().ifPresent(version -> properties.put(
                    RESOURCE_ATTRIBUTES_PREFIX + SemanticConventions.SERVICE_VERSION, version));
        }
        properties.put(SourceIdentity.INSTANCE_ID_PROPERTY, identity.instanceId());
        properties.put(SourceIdentity.NAME_PROPERTY, identity.name());
        if (identity.environment() != null) properties.put(SourceIdentity.ENVIRONMENT_PROPERTY, identity.environment());
        environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, properties));
    }

    static Optional<String> buildVersion() {
        try (InputStream buildInfo = SourceAttributesEnvironmentPostProcessor.class.getClassLoader()
                .getResourceAsStream(BUILD_INFO)) {
            if (buildInfo == null) return Optional.empty();
            Properties build = new Properties();
            build.load(buildInfo);
            return Optional.ofNullable(build.getProperty(BUILD_VERSION)).filter(version -> !version.isBlank());
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

}

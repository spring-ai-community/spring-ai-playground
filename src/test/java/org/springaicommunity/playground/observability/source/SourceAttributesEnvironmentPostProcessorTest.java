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
import org.springframework.mock.env.MockEnvironment;
import org.springaicommunity.playground.observability.semconv.SemanticConventions;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SourceAttributesEnvironmentPostProcessorTest {

    private final SourceAttributesEnvironmentPostProcessor postProcessor = new SourceAttributesEnvironmentPostProcessor();

    @Test
    void everyAttributeBecomesAResourceAttributeAndAMetricsTagWithTheSameValue() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.application.name", "spring-ai-playground")
                .withProperty(SourceIdentity.KIND_PROPERTY, "shipyard")
                .withProperty(SourceIdentity.NAME_PROPERTY, "cafe-desk")
                .withProperty(SourceIdentity.INSTANCE_ID_PROPERTY, "cafe-desk@local")
                .withProperty(SourceIdentity.SHIPYARD_SERVER_PROPERTY, "cafe-desk")
                .withProperty(SourceIdentity.SHIPYARD_TARGET_PROPERTY, "local")
                .withProperty(SourceIdentity.ENVIRONMENT_PROPERTY, "lab");

        this.postProcessor.postProcessEnvironment(environment, null);

        for (String key : new String[] { "service.namespace", "service.name", "service.instance.id",
                "saip.source.kind", "deployment.environment.name", "saip.shipyard.server", "saip.shipyard.target" }) {
            assertThat(environment.getProperty("management.opentelemetry.resource-attributes." + key))
                    .as(key).isNotBlank()
                    .isEqualTo(environment.getProperty("management.metrics.tags." + key));
        }
        assertThat(environment.getProperty("management.opentelemetry.resource-attributes.service.name"))
                .isEqualTo("cafe-desk");
        assertThat(environment.getProperty("management.metrics.tags.saip.source.kind")).isEqualTo("shipyard");
        assertThat(environment.getProperty(SourceIdentity.INSTANCE_ID_PROPERTY)).isEqualTo("cafe-desk@local");
    }

    @Test
    void anUnnamedEnvironmentLeavesTheAttributeOut() {
        MockEnvironment environment = new MockEnvironment().withProperty("spring.application.name", "app");

        this.postProcessor.postProcessEnvironment(environment, null);

        assertThat(environment.containsProperty(
                "management.opentelemetry.resource-attributes."
                        + SemanticConventions.DEPLOYMENT_ENVIRONMENT_NAME)).isFalse();
        assertThat(environment.containsProperty("management.metrics.tags."
                + SemanticConventions.DEPLOYMENT_ENVIRONMENT_NAME))
                .isFalse();
        assertThat(environment.containsProperty(SourceIdentity.ENVIRONMENT_PROPERTY)).isFalse();
    }

    @Test
    void anExplicitManagementPropertyWinsOverTheDerivedOne() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.application.name", "spring-ai-playground")
                .withProperty(SourceIdentity.INSTANCE_ID_PROPERTY, "device")
                .withProperty("management.opentelemetry.resource-attributes.service.name", "renamed");

        this.postProcessor.postProcessEnvironment(environment, null);

        assertThat(environment.getProperty("management.opentelemetry.resource-attributes.service.name"))
                .isEqualTo("renamed");
        assertThat(environment.getProperty("management.metrics.tags.service.name")).isEqualTo("spring-ai-playground");
        assertThat(environment.getPropertySources().stream().toList().getLast().getName())
                .isEqualTo(SourceAttributesEnvironmentPostProcessor.PROPERTY_SOURCE_NAME);
    }

    @Test
    void theBuildVersionBecomesTheServiceVersionResourceAttributeWhenTheBuildRecordedOne() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.application.name", "spring-ai-playground")
                .withProperty(SourceIdentity.INSTANCE_ID_PROPERTY, "device");

        this.postProcessor.postProcessEnvironment(environment, null);

        assertThat(environment.getProperty("management.opentelemetry.resource-attributes.service.version"))
                .isEqualTo(SourceAttributesEnvironmentPostProcessor.buildVersion().orElse(null));
        assertThat(environment.containsProperty("management.metrics.tags.service.version")).isFalse();
    }

    @Test
    void aServiceVersionFromOtelResourceAttributesSuppressesTheBuildVersion() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.application.name", "spring-ai-playground")
                .withProperty(SourceIdentity.INSTANCE_ID_PROPERTY, "device");
        SourceAttributesEnvironmentPostProcessor withOperatorVersion = new SourceAttributesEnvironmentPostProcessor(
                Map.of(SourceIdentity.OTEL_RESOURCE_ATTRIBUTES, "service.version=9.9.9")::get);

        withOperatorVersion.postProcessEnvironment(environment, null);

        assertThat(environment.containsProperty("management.opentelemetry.resource-attributes.service.version"))
                .isFalse();
    }
}

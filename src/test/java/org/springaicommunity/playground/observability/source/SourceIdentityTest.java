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
import org.junit.jupiter.api.io.TempDir;
import org.springaicommunity.playground.observability.semconv.SemanticConventions;
import org.springaicommunity.playground.service.identity.DeviceIdProvider;
import org.springaicommunity.playground.service.mcp.bundle.BundleHome;
import org.springframework.mock.env.MockEnvironment;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SourceIdentityTest {

    @TempDir
    Path home;

    private static DeviceIdProvider device(String id) {
        return new DeviceIdProvider() {
            @Override
            public Optional<String> resolve() {
                return Optional.ofNullable(id);
            }
        };
    }

    private MockEnvironment environment() {
        return new MockEnvironment().withProperty("spring.application.name", "spring-ai-playground")
                .withProperty("spring.ai.playground.user-home", this.home.toString());
    }

    @Test
    void aLocalAppIsNamedAfterTheApplicationAndItsInstallationDeviceId() throws IOException {
        Path identity = this.home.resolve("spring-ai-playground/identity");
        Files.createDirectories(identity);
        Files.writeString(identity.resolve("installation.json"),
                "{\"deviceId\":\"0f8e-device\",\"source\":\"machine-id\",\"createdAtEpochMs\":1}");

        SourceIdentity source = SourceIdentity.resolve(environment(), name -> null, device("probe-should-not-run"));

        assertThat(source.kind()).isEqualTo(SourceIdentity.Kind.LOCAL);
        assertThat(source.name()).isEqualTo("spring-ai-playground");
        assertThat(source.instanceId()).isEqualTo("0f8e-device");
        assertThat(source.environment()).isNull();
        assertThat(source.attributes()).containsExactly(
                Map.entry("service.namespace", "spring-ai-playground"),
                Map.entry("service.name", "spring-ai-playground"),
                Map.entry("service.instance.id", "0f8e-device"),
                Map.entry("saip.source.kind", "local"));
    }

    @Test
    void aFirstRunProbesTheMachineIdSoTheInstanceIdMatchesWhatTheIdentityServiceWillStore() {
        SourceIdentity source = SourceIdentity.resolve(environment(), name -> null, device("machine-derived"));

        assertThat(source.instanceId()).isEqualTo("machine-derived");
    }

    @Test
    void aCorruptInstallationFileFallsBackToTheMachineProbe() throws IOException {
        Path identity = this.home.resolve("spring-ai-playground/identity");
        Files.createDirectories(identity);
        Files.writeString(identity.resolve("installation.json"), "{\"deviceId\":");

        SourceIdentity source = SourceIdentity.resolve(environment(), name -> null, device("machine-derived"));

        assertThat(source.instanceId()).isEqualTo("machine-derived");
    }

    @Test
    void aBundleContainerNeverUsesADeviceIdAndFallsBackToTheHostName() {
        MockEnvironment environment = environment().withProperty(BundleHome.SOURCE_PROPERTY, "/opt/saip-bundle");

        SourceIdentity source = SourceIdentity.resolve(environment, name -> null, device("host-device"));

        assertThat(source.instanceId()).isNotEqualTo("host-device").isNotBlank();
    }

    @Test
    void explicitPropertiesWinAndShipyardKeysAppearOnlyWhenSet() {
        MockEnvironment environment = environment()
                .withProperty(SourceIdentity.KIND_PROPERTY, "shipyard")
                .withProperty(SourceIdentity.NAME_PROPERTY, "cafe-desk")
                .withProperty(SourceIdentity.INSTANCE_ID_PROPERTY, "cafe-desk@build-box")
                .withProperty(SourceIdentity.ENVIRONMENT_PROPERTY, "staging")
                .withProperty(SourceIdentity.SHIPYARD_SERVER_PROPERTY, "cafe-desk")
                .withProperty(SourceIdentity.SHIPYARD_TARGET_PROPERTY, "build-box");

        SourceIdentity source = SourceIdentity.resolve(environment, name -> null, device("ignored"));

        assertThat(source.attributes()).containsEntry("saip.source.kind", "shipyard")
                .containsEntry("service.name", "cafe-desk")
                .containsEntry("service.instance.id", "cafe-desk@build-box")
                .containsEntry("deployment.environment.name", "staging")
                .containsEntry("saip.shipyard.server", "cafe-desk")
                .containsEntry("saip.shipyard.target", "build-box");
        assertThat(source.summary()).isEqualTo(new SourceIdentity.Summary("shipyard", "spring-ai-playground",
                "cafe-desk", "cafe-desk@build-box", "cafe-desk", "build-box", "staging"));
    }

    @Test
    void standardOtelEnvironmentVariablesSupplyDefaultsButNotOverrides() {
        Map<String, String> env = Map.of(SourceIdentity.OTEL_SERVICE_NAME, "from-otel",
                SourceIdentity.OTEL_RESOURCE_ATTRIBUTES,
                "service.namespace=acme, deployment.environment.name=prod,service.instance.id=i-1");

        SourceIdentity defaults = SourceIdentity.resolve(environment(), env::get, device("d"));
        SourceIdentity explicit = SourceIdentity.resolve(environment()
                .withProperty(SourceIdentity.NAME_PROPERTY, "explicit"), env::get, device("d"));

        assertThat(defaults.name()).isEqualTo("from-otel");
        assertThat(defaults.namespace()).isEqualTo("acme");
        assertThat(defaults.environment()).isEqualTo("prod");
        assertThat(defaults.instanceId()).isEqualTo("i-1");
        assertThat(explicit.name()).isEqualTo("explicit");
    }

    @Test
    void aShippedServerIsIdentifiedByServerAndTargetAndHandsTheSameValuesToCompose() {
        SourceIdentity shipped = SourceIdentity.forShippedServer("cafe-desk", "build-box", "staging");

        assertThat(shipped.kind()).isEqualTo(SourceIdentity.Kind.SHIPYARD);
        assertThat(shipped.name()).isEqualTo("cafe-desk");
        assertThat(shipped.instanceId()).isEqualTo("cafe-desk@build-box");
        assertThat(shipped.runEnvironment()).containsExactly(
                Map.entry(SourceIdentity.SHIPYARD_TARGET_ENV, "build-box"),
                Map.entry(SourceIdentity.INSTANCE_ID_ENV, "cafe-desk@build-box"),
                Map.entry(SourceIdentity.ENVIRONMENT_ENV, "staging"));
        SourceIdentity unnamed = SourceIdentity.forShippedServer("cafe-desk", "local", null);
        assertThat(unnamed.environment()).isNull();
        assertThat(unnamed.attributes()).doesNotContainKey(SemanticConventions.DEPLOYMENT_ENVIRONMENT_NAME);
    }

    @Test
    void aServerRunByAnAppCarriesThatAppsMarkSoTwoAppsShippingTheSameNameStayApart() {
        SourceIdentity first = SourceIdentity.forShippedServer("cafe-desk", "local", "lab", "device-one");
        SourceIdentity second = SourceIdentity.forShippedServer("cafe-desk", "local", "lab", "device-two");
        SourceIdentity byHand = SourceIdentity.forShippedServer("cafe-desk", "local", "lab");

        assertThat(first.instanceId()).matches("cafe-desk@local\\.[0-9a-f]{8}").isNotEqualTo(second.instanceId());
        assertThat(first.instanceId())
                .isEqualTo(SourceIdentity.forShippedServer("cafe-desk", "local", "lab", "device-one").instanceId());
        assertThat(byHand.instanceId()).isEqualTo("cafe-desk@local");
        assertThat(first.shipyardTarget()).isEqualTo("local");
    }

    @Test
    void anUnknownKindIsRejectedWithTheAllowedValues() {
        MockEnvironment environment = environment().withProperty(SourceIdentity.KIND_PROPERTY, "docker");

        assertThatThrownBy(() -> SourceIdentity.resolve(environment, name -> null, device("d")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("'local' or 'shipyard'");
    }
}

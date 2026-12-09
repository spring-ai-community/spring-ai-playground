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

import org.springaicommunity.playground.service.PersistenceServiceInterface;
import org.springaicommunity.playground.service.identity.DeviceIdProvider;
import org.springaicommunity.playground.service.mcp.bundle.BundleHome;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

public record SourceIdentity(String namespace, String name, String instanceId, Kind kind, String environment,
        String shipyardServer, String shipyardTarget) {

    public static final String NAMESPACE = "spring-ai-playground";
    public static final String PROPERTY_PREFIX = "spring.ai.playground.observability.source";
    public static final String KIND_PROPERTY = PROPERTY_PREFIX + ".kind";
    public static final String NAME_PROPERTY = PROPERTY_PREFIX + ".name";
    public static final String INSTANCE_ID_PROPERTY = PROPERTY_PREFIX + ".instance-id";
    public static final String ENVIRONMENT_PROPERTY = PROPERTY_PREFIX + ".environment";
    public static final String SHIPYARD_SERVER_PROPERTY = PROPERTY_PREFIX + ".shipyard-server";
    public static final String SHIPYARD_TARGET_PROPERTY = PROPERTY_PREFIX + ".shipyard-target";

    public static final String SERVICE_NAMESPACE = "service.namespace";
    public static final String SERVICE_NAME = "service.name";
    public static final String SERVICE_INSTANCE_ID = "service.instance.id";
    public static final String SERVICE_VERSION = "service.version";
    public static final String SOURCE_KIND = "saip.source.kind";
    public static final String DEPLOYMENT_ENVIRONMENT = "deployment.environment.name";
    public static final String SHIPYARD_SERVER = "saip.shipyard.server";
    public static final String SHIPYARD_TARGET = "saip.shipyard.target";

    public static final String SHIPYARD_TARGET_ENV = "SAIP_SHIPYARD_TARGET";
    public static final String INSTANCE_ID_ENV = "SAIP_SOURCE_INSTANCE_ID";
    public static final String ENVIRONMENT_ENV = "SAIP_SOURCE_ENVIRONMENT";

    static final String OTEL_SERVICE_NAME = "OTEL_SERVICE_NAME";
    static final String OTEL_RESOURCE_ATTRIBUTES = "OTEL_RESOURCE_ATTRIBUTES";

    private static final int DEPLOYER_SUFFIX_BYTES = 4;
    private static final String INSTALLATION_FILE = "identity/installation.json";

    public enum Kind {
        LOCAL, SHIPYARD;

        public String label() {
            return name().toLowerCase(Locale.ROOT);
        }

        static Kind parse(String value) {
            if (value == null || value.isBlank()) return LOCAL;
            for (Kind kind : values()) {
                if (kind.label().equalsIgnoreCase(value.trim())) return kind;
            }
            throw new IllegalArgumentException(KIND_PROPERTY + " must be 'local' or 'shipyard' but was '" + value
                    + "'");
        }
    }

    public record Summary(String kind, String serviceNamespace, String serviceName, String serviceInstanceId,
            String shipyardServer, String shipyardTarget, String environment) {}

    public SourceIdentity {
        namespace = blankToNull(namespace);
        name = blankToNull(name);
        instanceId = blankToNull(instanceId);
        environment = blankToNull(environment);
        shipyardServer = blankToNull(shipyardServer);
        shipyardTarget = blankToNull(shipyardTarget);
        if (kind == null) kind = Kind.LOCAL;
    }

    public static SourceIdentity resolve(Environment environment) {
        return resolve(environment, System::getenv, new DeviceIdProvider());
    }

    static SourceIdentity resolve(Environment environment, Function<String, String> systemEnvironment,
            DeviceIdProvider deviceIdProvider) {
        Map<String, String> otelAttributes = otelResourceAttributes(systemEnvironment);
        Kind kind = Kind.parse(environment.getProperty(KIND_PROPERTY));
        String name = firstNonBlank(environment.getProperty(NAME_PROPERTY), otelAttributes.get(SERVICE_NAME),
                environment.getProperty("spring.application.name"), NAMESPACE);
        String instanceId = firstNonBlank(environment.getProperty(INSTANCE_ID_PROPERTY),
                otelAttributes.get(SERVICE_INSTANCE_ID));
        if (instanceId == null) instanceId = defaultInstanceId(environment, kind, deviceIdProvider);
        String deployment = firstNonBlank(environment.getProperty(ENVIRONMENT_PROPERTY),
                otelAttributes.get(DEPLOYMENT_ENVIRONMENT));
        return new SourceIdentity(firstNonBlank(otelAttributes.get(SERVICE_NAMESPACE), NAMESPACE), name,
                instanceId, kind, deployment, environment.getProperty(SHIPYARD_SERVER_PROPERTY),
                environment.getProperty(SHIPYARD_TARGET_PROPERTY));
    }

    public static SourceIdentity forShippedServer(String server, String target, String environment) {
        return forShippedServer(server, target, environment, null);
    }

    public static SourceIdentity forShippedServer(String server, String target, String environment,
            String deployerInstanceId) {
        String deployer = blankToNull(deployerInstanceId);
        String instanceId = server + "@" + target + (deployer == null ? "" : "." + shortForm(deployer));
        return new SourceIdentity(NAMESPACE, server, instanceId, Kind.SHIPYARD,
                environment, server, target);
    }

    static String shortForm(String instanceId) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(instanceId.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, DEPLOYER_SUFFIX_BYTES);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public Map<String, String> attributes() {
        Map<String, String> attributes = new LinkedHashMap<>();
        attributes.put(SERVICE_NAMESPACE, this.namespace);
        attributes.put(SERVICE_NAME, this.name);
        attributes.put(SERVICE_INSTANCE_ID, this.instanceId);
        attributes.put(SOURCE_KIND, this.kind.label());
        attributes.put(DEPLOYMENT_ENVIRONMENT, this.environment);
        if (this.shipyardServer != null) attributes.put(SHIPYARD_SERVER, this.shipyardServer);
        if (this.shipyardTarget != null) attributes.put(SHIPYARD_TARGET, this.shipyardTarget);
        attributes.values().removeIf(value -> value == null);
        return attributes;
    }

    public Map<String, String> runEnvironment() {
        Map<String, String> environmentVariables = new LinkedHashMap<>();
        environmentVariables.put(SHIPYARD_TARGET_ENV, this.shipyardTarget);
        environmentVariables.put(INSTANCE_ID_ENV, this.instanceId);
        environmentVariables.put(ENVIRONMENT_ENV, this.environment);
        return environmentVariables;
    }

    public Summary summary() {
        return new Summary(this.kind.label(), this.namespace, this.name, this.instanceId, this.shipyardServer,
                this.shipyardTarget, this.environment);
    }

    static Map<String, String> otelResourceAttributes(Function<String, String> systemEnvironment) {
        Map<String, String> attributes = new LinkedHashMap<>();
        String resourceAttributesValue = systemEnvironment.apply(OTEL_RESOURCE_ATTRIBUTES);
        if (resourceAttributesValue != null) {
            for (String pair : resourceAttributesValue.split(",")) {
                int separator = pair.indexOf('=');
                if (separator > 0) {
                    attributes.put(pair.substring(0, separator).trim(),
                            StringUtils.uriDecode(pair.substring(separator + 1).trim(), StandardCharsets.UTF_8));
                }
            }
        }
        String serviceName = systemEnvironment.apply(OTEL_SERVICE_NAME);
        if (serviceName != null && !serviceName.isBlank()) attributes.put(SERVICE_NAME, serviceName.trim());
        return attributes;
    }

    private static String defaultInstanceId(Environment environment, Kind kind, DeviceIdProvider deviceIdProvider) {
        if (kind == Kind.LOCAL && !environment.containsProperty(BundleHome.SOURCE_PROPERTY)) {
            Optional<String> deviceId = installedDeviceId(environment).or(deviceIdProvider::resolve);
            if (deviceId.isPresent()) return deviceId.get();
        }
        return hostName();
    }

    private static Optional<String> installedDeviceId(Environment environment) {
        String userHome = firstNonBlank(environment.getProperty("spring.ai.playground.user-home"),
                System.getProperty("user.home"));
        String applicationName = firstNonBlank(environment.getProperty("spring.application.name"), NAMESPACE);
        Path file = Path.of(userHome, applicationName, INSTALLATION_FILE);
        if (!Files.isRegularFile(file)) return Optional.empty();
        try {
            Map<String, Object> installation = PersistenceServiceInterface.OBJECT_MAPPER.readValue(
                    Files.readString(file), PersistenceServiceInterface.MAP_TYPE_REFERENCE);
            Object deviceId = installation.get("deviceId");
            return deviceId == null ? Optional.empty() : Optional.of(deviceId.toString()).filter(id -> !id.isBlank());
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
    }

    private static String hostName() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException e) {
            return "unknown";
        }
    }

    private static String firstNonBlank(String... candidates) {
        for (String candidate : candidates) {
            if (candidate != null && !candidate.isBlank()) return candidate.trim();
        }
        return null;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

}

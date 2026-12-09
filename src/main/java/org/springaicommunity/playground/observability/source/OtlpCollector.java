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

import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.Environment;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.StringJoiner;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

public record OtlpCollector(String traces, String metrics, String logs, String headers, String tracesProtocol,
                            String logsProtocol) {

    public static final OtlpCollector NONE = new OtlpCollector(null, null, null, null, null, null);

    public static final String ENDPOINT_ENV = "OTEL_EXPORTER_OTLP_ENDPOINT";
    public static final String TRACES_ENDPOINT_ENV = "OTEL_EXPORTER_OTLP_TRACES_ENDPOINT";
    public static final String METRICS_ENDPOINT_ENV = "OTEL_EXPORTER_OTLP_METRICS_ENDPOINT";
    public static final String LOGS_ENDPOINT_ENV = "OTEL_EXPORTER_OTLP_LOGS_ENDPOINT";
    public static final String HEADERS_ENV = "OTEL_EXPORTER_OTLP_HEADERS";
    public static final String PROTOCOL_ENV = "OTEL_EXPORTER_OTLP_PROTOCOL";
    public static final String TRACES_PROTOCOL_ENV = "OTEL_EXPORTER_OTLP_TRACES_PROTOCOL";
    public static final String LOGS_PROTOCOL_ENV = "OTEL_EXPORTER_OTLP_LOGS_PROTOCOL";
    public static final String SDK_DISABLED_ENV = "OTEL_SDK_DISABLED";
    public static final Set<String> FORWARDED_VARIABLES = Set.of(ENDPOINT_ENV, TRACES_ENDPOINT_ENV,
            METRICS_ENDPOINT_ENV, LOGS_ENDPOINT_ENV, HEADERS_ENV, PROTOCOL_ENV, TRACES_PROTOCOL_ENV, LOGS_PROTOCOL_ENV);
    public static final String GRPC_PROTOCOL = "grpc";
    public static final String HTTP_PROTOBUF_PROTOCOL = "http/protobuf";

    public static final String TRACES_PROPERTY = "management.opentelemetry.tracing.export.otlp.endpoint";
    public static final String METRICS_PROPERTY = "management.otlp.metrics.export.url";
    public static final String LOGS_PROPERTY = "management.opentelemetry.logging.export.otlp.endpoint";
    public static final String TRACES_TRANSPORT_PROPERTY = "management.opentelemetry.tracing.export.otlp.transport";
    public static final String LOGS_TRANSPORT_PROPERTY = "management.opentelemetry.logging.export.otlp.transport";
    static final String SHARED_HEADERS_PROPERTY = "management.opentelemetry.otlp.headers";
    static final String TRACES_HEADERS_PROPERTY = "management.opentelemetry.tracing.export.otlp.headers";
    static final String METRICS_HEADERS_PROPERTY = "management.otlp.metrics.export.headers";
    static final String LOGS_HEADERS_PROPERTY = "management.opentelemetry.logging.export.otlp.headers";
    static final String METRICS_ENABLED_PROPERTY = "management.otlp.metrics.export.enabled";
    static final String OPENTELEMETRY_ENABLED_PROPERTY = "management.opentelemetry.enabled";
    static final String MAP_ENVIRONMENT_VARIABLES_PROPERTY = "management.opentelemetry.map-environment-variables";

    public OtlpCollector {
        traces = blankToNull(traces);
        metrics = blankToNull(metrics);
        logs = blankToNull(logs);
        headers = blankToNull(headers);
        tracesProtocol = traces == null ? null : protocolOf(tracesProtocol);
        logsProtocol = logs == null ? null : protocolOf(logsProtocol);
    }

    public static OtlpCollector resolve(Environment environment) {
        boolean metricsPush = environment.getProperty(METRICS_ENABLED_PROPERTY, Boolean.class, false);
        String headers = blankToNull(environment.getProperty(HEADERS_ENV));
        return new OtlpCollector(environment.getProperty(TRACES_PROPERTY),
                metricsPush ? environment.getProperty(METRICS_PROPERTY) : null, environment.getProperty(LOGS_PROPERTY),
                headers != null ? headers : propertyHeaders(environment, metricsPush),
                environment.getProperty(TRACES_TRANSPORT_PROPERTY), environment.getProperty(LOGS_TRANSPORT_PROPERTY));
    }

    private static String propertyHeaders(Environment environment, boolean metricsPush) {
        if (!(environment instanceof ConfigurableEnvironment configurable)) return null;
        Binder binder = Binder.get(configurable);
        Map<String, String> headers = new LinkedHashMap<>();
        List<String> prefixes = metricsPush
                ? List.of(SHARED_HEADERS_PROPERTY, TRACES_HEADERS_PROPERTY, METRICS_HEADERS_PROPERTY,
                        LOGS_HEADERS_PROPERTY)
                : List.of(SHARED_HEADERS_PROPERTY, TRACES_HEADERS_PROPERTY, LOGS_HEADERS_PROPERTY);
        for (String prefix : prefixes) {
            binder.bind(prefix, Bindable.mapOf(String.class, String.class)).ifBound(headers::putAll);
        }
        if (headers.isEmpty()) return null;
        StringJoiner joined = new StringJoiner(",");
        headers.forEach((name, value) -> joined.add(name.strip() + "="
                + URLEncoder.encode(Objects.requireNonNullElse(value, ""), StandardCharsets.UTF_8)
                        .replace("+", "%20")));
        return joined.toString();
    }

    @Override
    public String toString() {
        return "OtlpCollector[traces=" + this.traces + ", metrics=" + this.metrics + ", logs=" + this.logs
                + ", headers=" + (this.headers == null ? "none" : "<redacted>") + ", tracesProtocol="
                + this.tracesProtocol + ", logsProtocol=" + this.logsProtocol + "]";
    }

    public boolean configured() {
        return this.traces != null || this.metrics != null || this.logs != null;
    }

    public OtlpCollector reachableThrough(Predicate<String> reachable, UnaryOperator<String> rewrite) {
        OtlpCollector forwarded = new OtlpCollector(forward(this.traces, reachable, rewrite),
                forward(this.metrics, reachable, rewrite), forward(this.logs, reachable, rewrite), null,
                this.tracesProtocol, this.logsProtocol);
        return forwarded.configured() ? new OtlpCollector(forwarded.traces, forwarded.metrics, forwarded.logs,
                this.headers, forwarded.tracesProtocol, forwarded.logsProtocol) : forwarded;
    }

    public Map<String, String> containerEnvironment() {
        Map<String, String> environmentVariables = new LinkedHashMap<>();
        environmentVariables.put(ENDPOINT_ENV, "");
        environmentVariables.put(TRACES_ENDPOINT_ENV, Objects.requireNonNullElse(this.traces, ""));
        environmentVariables.put(METRICS_ENDPOINT_ENV, Objects.requireNonNullElse(this.metrics, ""));
        environmentVariables.put(LOGS_ENDPOINT_ENV, Objects.requireNonNullElse(this.logs, ""));
        environmentVariables.put(HEADERS_ENV, Objects.requireNonNullElse(this.headers, ""));
        environmentVariables.put(PROTOCOL_ENV, "");
        environmentVariables.put(TRACES_PROTOCOL_ENV, Objects.requireNonNullElse(this.tracesProtocol, ""));
        environmentVariables.put(LOGS_PROTOCOL_ENV, Objects.requireNonNullElse(this.logsProtocol, ""));
        return environmentVariables;
    }

    public Set<String> origins() {
        Set<String> origins = new LinkedHashSet<>();
        Stream.of(this.traces, this.metrics, this.logs).filter(Objects::nonNull).map(OtlpCollector::origin)
                .forEach(origins::add);
        return origins;
    }

    private static String forward(String endpoint, Predicate<String> reachable, UnaryOperator<String> rewrite) {
        return endpoint == null || !reachable.test(endpoint) ? null : rewrite.apply(endpoint);
    }

    private static String origin(String endpoint) {
        try {
            URI uri = URI.create(endpoint);
            if (uri.getScheme() == null || uri.getHost() == null) return endpoint;
            return uri.getScheme() + "://" + uri.getHost() + (uri.getPort() < 0 ? "" : ":" + uri.getPort());
        } catch (IllegalArgumentException e) {
            return endpoint;
        }
    }

    private static String protocolOf(String value) {
        String transport = blankToNull(value);
        if (transport == null) return null;
        return switch (transport.toLowerCase(Locale.ROOT)) {
            case "grpc" -> GRPC_PROTOCOL;
            case "http", "http/protobuf" -> HTTP_PROTOBUF_PROTOCOL;
            default -> null;
        };
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}

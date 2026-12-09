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

import java.util.function.UnaryOperator;

import static org.assertj.core.api.Assertions.assertThat;

class OtlpCollectorTest {

    private static final String TRACES = "http://collector:4318/v1/traces";
    private static final String METRICS = "http://collector:4318/v1/metrics";
    private static final String LOGS = "http://collector:4318/v1/logs";

    @Test
    void transportNamesMapToOtlpProtocolsAndAnUnknownOneToNone() {
        assertThat(new OtlpCollector(TRACES, null, LOGS, null, " GRPC ", "http").tracesProtocol())
                .isEqualTo(OtlpCollector.GRPC_PROTOCOL);
        assertThat(new OtlpCollector(TRACES, null, LOGS, null, " GRPC ", "http").logsProtocol())
                .isEqualTo(OtlpCollector.HTTP_PROTOBUF_PROTOCOL);
        assertThat(new OtlpCollector(TRACES, null, LOGS, null, "http/json", " ").tracesProtocol()).isNull();
        assertThat(new OtlpCollector(TRACES, null, LOGS, null, "http/json", " ").logsProtocol()).isNull();
    }

    @Test
    void anEndpointWithoutASchemeAndHostOrThatIsNotAUriIsItsOwnOrigin() {
        OtlpCollector collector = new OtlpCollector(TRACES, "collector:4318", "http://bad host/v1/logs", null, null,
                null);

        assertThat(collector.origins()).containsExactly("http://collector:4318", "collector:4318",
                "http://bad host/v1/logs");
    }

    @Test
    void theCollectorIsReadFromTheExportPropertiesAndMetricsOnlyWhilePushIsOn() {
        MockEnvironment pushOn = new MockEnvironment()
                .withProperty(OtlpCollector.TRACES_PROPERTY, " " + TRACES + " ")
                .withProperty(OtlpCollector.METRICS_PROPERTY, METRICS)
                .withProperty(OtlpCollector.METRICS_ENABLED_PROPERTY, "true")
                .withProperty(OtlpCollector.LOGS_PROPERTY, LOGS)
                .withProperty(OtlpCollector.HEADERS_ENV, "Authorization=Basic abc")
                .withProperty(OtlpCollector.TRACES_TRANSPORT_PROPERTY, "grpc")
                .withProperty(OtlpCollector.LOGS_TRANSPORT_PROPERTY, "http");
        MockEnvironment pushOff = new MockEnvironment().withProperty(OtlpCollector.METRICS_PROPERTY, METRICS);

        OtlpCollector collector = OtlpCollector.resolve(pushOn);

        assertThat(collector).isEqualTo(new OtlpCollector(TRACES, METRICS, LOGS, "Authorization=Basic abc",
                OtlpCollector.GRPC_PROTOCOL, OtlpCollector.HTTP_PROTOBUF_PROTOCOL));
        assertThat(collector.configured()).isTrue();
        assertThat(OtlpCollector.resolve(pushOff)).isEqualTo(OtlpCollector.NONE);
        assertThat(OtlpCollector.resolve(new MockEnvironment()).configured()).isFalse();
    }

    @Test
    void collectorHeadersSetAsSpringPropertiesAreForwardedEncodedAndNeverPrinted() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty(OtlpCollector.TRACES_PROPERTY, TRACES)
                .withProperty(OtlpCollector.SHARED_HEADERS_PROPERTY + ".x-tenant", "cafe")
                .withProperty(OtlpCollector.TRACES_HEADERS_PROPERTY + ".authorization", "Basic abc=,d e")
                .withProperty(OtlpCollector.METRICS_HEADERS_PROPERTY + ".x-metrics-only", "skipped");

        OtlpCollector collector = OtlpCollector.resolve(environment);

        assertThat(collector.headers()).isEqualTo("x-tenant=cafe,authorization=Basic%20abc%3D%2Cd%20e");
        assertThat(collector.containerEnvironment()).containsEntry(OtlpCollector.HEADERS_ENV, collector.headers());
        assertThat(collector.toString()).doesNotContain("Basic").contains("<redacted>");
        assertThat(OtlpCollector.resolve(environment.withProperty(OtlpCollector.HEADERS_ENV, "Authorization=env"))
                .headers()).as("the standard variable wins").isEqualTo("Authorization=env");
    }

    @Test
    void aProtocolIsKeptOnlyForASignalThatHasAnEndpoint() {
        OtlpCollector tracesOnly = new OtlpCollector(TRACES, null, " ", null, "grpc", "grpc");

        assertThat(tracesOnly.tracesProtocol()).isEqualTo(OtlpCollector.GRPC_PROTOCOL);
        assertThat(tracesOnly.logs()).isNull();
        assertThat(tracesOnly.logsProtocol()).isNull();
    }

    @Test
    void onlyReachableEndpointsAreForwardedRewrittenAndTheHeadersGoWithThem() {
        OtlpCollector collector = new OtlpCollector("http://127.0.0.1:4318/v1/traces", METRICS,
                "http://127.0.0.1:4318/v1/logs", "Authorization=Basic abc", "grpc", "http");

        OtlpCollector forwarded = collector.reachableThrough(endpoint -> endpoint.contains("127.0.0.1"),
                endpoint -> endpoint.replace("127.0.0.1", "host.docker.internal"));

        assertThat(forwarded.traces()).isEqualTo("http://host.docker.internal:4318/v1/traces");
        assertThat(forwarded.metrics()).isNull();
        assertThat(forwarded.logs()).isEqualTo("http://host.docker.internal:4318/v1/logs");
        assertThat(forwarded.headers()).isEqualTo("Authorization=Basic abc");
        assertThat(forwarded.tracesProtocol()).isEqualTo(OtlpCollector.GRPC_PROTOCOL);
        assertThat(forwarded.logsProtocol()).isEqualTo(OtlpCollector.HTTP_PROTOBUF_PROTOCOL);
    }

    @Test
    void aCollectorNothingCanReachForwardsNoEndpointAndNoHeaders() {
        OtlpCollector collector = new OtlpCollector(TRACES, METRICS, LOGS, "Authorization=Basic abc", "grpc",
                "http");

        OtlpCollector forwarded = collector.reachableThrough(endpoint -> false, UnaryOperator.identity());

        assertThat(forwarded).isEqualTo(OtlpCollector.NONE);
        assertThat(forwarded.configured()).isFalse();
    }

    @Test
    void theContainerEnvironmentSetsEveryForwardedVariableAndBlanksTheOnesWithoutAValue() {
        OtlpCollector collector = new OtlpCollector(TRACES, null, null, "Authorization=Basic abc", "grpc", null);

        assertThat(collector.containerEnvironment()).containsOnlyKeys(OtlpCollector.FORWARDED_VARIABLES)
                .containsEntry(OtlpCollector.TRACES_ENDPOINT_ENV, TRACES)
                .containsEntry(OtlpCollector.TRACES_PROTOCOL_ENV, OtlpCollector.GRPC_PROTOCOL)
                .containsEntry(OtlpCollector.HEADERS_ENV, "Authorization=Basic abc")
                .containsEntry(OtlpCollector.ENDPOINT_ENV, "")
                .containsEntry(OtlpCollector.PROTOCOL_ENV, "")
                .containsEntry(OtlpCollector.METRICS_ENDPOINT_ENV, "")
                .containsEntry(OtlpCollector.LOGS_ENDPOINT_ENV, "")
                .containsEntry(OtlpCollector.LOGS_PROTOCOL_ENV, "");
    }
}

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
package org.springaicommunity.playground.service.mcp.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class McpEndpointPathTest {

    @ParameterizedTest
    @ValueSource(strings = {"//evil.example/mcp", " //evil.example/mcp", "m/mcp", "mcp", "https://evil.example/mcp",
            "\\\\evil.example\\mcp", "/\\evil.example/mcp", "?x=1", "@evil.example/mcp", ".evil.example/mcp"})
    void anEndpointThatIsNotAPathFromTheRootIsRefused(String endpoint) {
        assertThat(McpEndpointPath.error(endpoint)).as(endpoint).isPresent();
        assertThatThrownBy(() -> McpEndpointPath.require(endpoint)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("Endpoint must be a path that starts with a single '/'");
        assertThat(McpEndpointPath.address("https://mcp.notion.com", endpoint)).as(endpoint).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/mcp", "/", "/api/mcp?tenant=a", " /mcp ", "/${TENANT}/mcp"})
    void aPathFromTheRootIsAccepted(String endpoint) {
        assertThat(McpEndpointPath.error(endpoint)).as(endpoint).isEmpty();
        assertThat(McpEndpointPath.require(endpoint)).isEqualTo(endpoint.trim());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void noEndpointIsAcceptedAndLeavesTheUrlAsItIs(String endpoint) {
        assertThat(McpEndpointPath.error(endpoint)).isEmpty();
        assertThat(McpEndpointPath.address("https://mcp.example.com/v1/mcp", endpoint))
                .isEqualTo("https://mcp.example.com/v1/mcp");
    }

    @Test
    void theAddressIsWhereTheConnectionReallyGoes() {
        assertThat(McpEndpointPath.address("https://mcp.stripe.com", "/")).isEqualTo("https://mcp.stripe.com/");
        assertThat(McpEndpointPath.address("https://kosismcp2026.vercel.app", "/api/mcp"))
                .isEqualTo("https://kosismcp2026.vercel.app/api/mcp");
        assertThat(McpEndpointPath.address(" https://host.example/tenant/a?x=1 ", " /mcp "))
                .isEqualTo("https://host.example/mcp");
        assertThat(McpEndpointPath.address("https://${HOST}/base", "/mcp")).isEqualTo("https://${HOST}/mcp");
        assertThat(McpEndpointPath.address("https://host.example:8443#frag", "/mcp"))
                .isEqualTo("https://host.example:8443/mcp");
        assertThat(McpEndpointPath.address(null, "/mcp")).isNull();
    }

    @Test
    void theAddressMatchesWhatTheSdkResolves() {
        for (String url : new String[] {"https://mcp.example.com", "https://mcp.example.com/", "https://mcp.example.com/tenant/a",
                "http://127.0.0.1:3000/x?y=1"}) {
            for (String endpoint : new String[] {"/mcp", "/", "/api/mcp?tenant=a"}) {
                assertThat(McpStreamableEndpoint.of(url, endpoint).resolved())
                        .as("%s + %s", url, endpoint).hasToString(McpEndpointPath.address(url, endpoint));
            }
        }
    }
}

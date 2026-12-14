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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class McpStreamableEndpointTest {

    @Test
    void urlPathIsKeptAsTheEndpointWhenNoEndpointIsGiven() {
        McpStreamableEndpoint target = McpStreamableEndpoint.of("https://mcp.zapier.com/api/mcp/mcp", null);

        assertThat(target.baseUrl()).isEqualTo("https://mcp.zapier.com");
        assertThat(target.endpoint()).isEqualTo("/api/mcp/mcp");
        assertThat(target.resolved()).hasToString("https://mcp.zapier.com/api/mcp/mcp");
    }

    @Test
    void queryStringStaysWithTheEndpoint() {
        McpStreamableEndpoint target = McpStreamableEndpoint.of("https://example.com/v1/mcp?tenant=a", " ");

        assertThat(target.resolved()).hasToString("https://example.com/v1/mcp?tenant=a");
    }

    @Test
    void rootUrlWithoutEndpointKeepsTheMcpDefault() {
        assertThat(McpStreamableEndpoint.of("http://127.0.0.1:3000", null).resolved())
                .hasToString("http://127.0.0.1:3000/mcp");
        assertThat(McpStreamableEndpoint.of("http://127.0.0.1:3000/", "").resolved())
                .hasToString("http://127.0.0.1:3000/mcp");
    }

    @Test
    void explicitEndpointWins() {
        McpStreamableEndpoint target = McpStreamableEndpoint.of("https://kosismcp2026.vercel.app", "/api/mcp");

        assertThat(target.resolved()).hasToString("https://kosismcp2026.vercel.app/api/mcp");
        assertThat(McpStreamableEndpoint.of("https://mcp.stripe.com", "/").resolved())
                .hasToString("https://mcp.stripe.com/");
    }

    @Test
    void anEndpointThatWouldLeaveTheConfiguredHostIsRefused() {
        assertThatThrownBy(() -> McpStreamableEndpoint.of("https://mcp.notion.com", "//evil.example/mcp"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("starts with a single '/'");
        assertThatThrownBy(() -> McpStreamableEndpoint.of("https://mcp.notion.co", "m/mcp"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("starts with a single '/'");
    }

    @Test
    void doubledLeadingSlashesStayOnTheConfiguredHost() {
        assertThat(McpStreamableEndpoint.of("https://mcp.example.com//other.example.net/mcp", null).resolved())
                .hasToString("https://mcp.example.com/other.example.net/mcp");
        assertThat(McpStreamableEndpoint.of("https://mcp.example.com//", null).resolved())
                .hasToString("https://mcp.example.com/mcp");
    }

    @Test
    void unparsableUrlFallsBackToTheDefaultEndpoint() {
        McpStreamableEndpoint target = McpStreamableEndpoint.of("https://example.com/${UNSET}", null);

        assertThat(target.baseUrl()).isEqualTo("https://example.com/${UNSET}");
        assertThat(target.endpoint()).isEqualTo(McpStreamableEndpoint.DEFAULT_ENDPOINT);
    }
}

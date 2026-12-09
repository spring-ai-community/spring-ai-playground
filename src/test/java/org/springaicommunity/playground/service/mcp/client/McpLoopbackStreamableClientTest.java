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

import tools.jackson.core.JacksonException;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.client.HttpConnectionParametersWithExtras.OAuth;
import org.springaicommunity.playground.service.mcp.client.HttpConnectionParametersWithExtras.StreamableHttp;
import org.springaicommunity.playground.service.oauth.McpClientRegistrationRepository;
import org.springaicommunity.playground.service.oauth.OAuthClientRegistrations;
import org.springframework.ai.mcp.client.common.autoconfigure.properties.McpStreamableHttpClientProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = { "server.address=127.0.0.1", "vaadin.productionMode=true" })
@Import(McpLoopbackClientTestSupport.LoopbackServerFixtures.class)
class McpLoopbackStreamableClientTest extends McpLoopbackClientTestSupport {

    @Autowired
    private McpClientRegistrationRepository clientRegistrations;

    @Test
    void serverThatNowNeedsAuthorizationClosesItsPreviousConnection() throws JacksonException {
        McpServerInfo connected = newServerInfo(McpTransportType.STREAMABLE_HTTP, "reauthorized-loopback",
                new StreamableHttp(baseUrl(), null, null, null, null));
        OAuth oauth = new OAuth(null, "https://auth.example.test/authorize", "https://auth.example.test/token",
                "loopback-client", null, List.of(), null);
        McpServerInfo needsAuthorization = newServerInfo(McpTransportType.STREAMABLE_HTTP, "reauthorized-loopback",
                new StreamableHttp(baseUrl(), null, null, null, oauth));
        String registrationId = OAuthClientRegistrations.registrationId(needsAuthorization);
        try {
            this.mcpClientService.startMcpClient(connected);
            assertThat(this.mcpClientService.getServerCapabilitiesAsOpt(connected)).isPresent();

            this.clientRegistrations.register(OAuthClientRegistrations.toClientRegistration(needsAuthorization, oauth));
            this.mcpClientService.startMcpClient(needsAuthorization);

            assertThat(this.mcpClientService.getServerCapabilitiesAsOpt(needsAuthorization)).isEmpty();
            assertThat(this.mcpClientService.pingAndUpdateStatus(needsAuthorization).status())
                    .isEqualTo(McpClientService.ServerStatus.AWAITING_AUTHORIZATION);
        } finally {
            this.clientRegistrations.unregister(registrationId);
            this.mcpClientService.deleteConnectingMcpServer(needsAuthorization);
        }
    }

    @Test
    void fullCycleAgainstBuiltInMcpServer() throws Exception {
        verifyFullCycleAgainstBuiltInServer(McpTransportType.STREAMABLE_HTTP,
                new McpStreamableHttpClientProperties.ConnectionParameters(baseUrl(), null));
    }

    @Test
    void deadEndpointFailsGracefully() throws JacksonException {
        McpServerInfo dead = newServerInfo(McpTransportType.STREAMABLE_HTTP, "dead-loopback",
                new McpStreamableHttpClientProperties.ConnectionParameters("http://127.0.0.1:9", null));

        McpClientService.TestConnectionResult connectionResult = this.mcpClientService.testConnection(dead);
        assertThat(connectionResult.ok()).isFalse();
        assertThat(connectionResult.error()).isNotBlank();

        assertThatThrownBy(() -> this.mcpClientService.startMcpClient(dead))
                .isInstanceOf(RuntimeException.class);

        this.mcpClientService.deleteConnectingMcpServer(dead);
        assertThat(this.mcpClientService.getServerCapabilitiesAsOpt(dead)).isEmpty();
        assertThat(this.mcpClientService.getStatus(dead).status())
                .isEqualTo(McpClientService.ServerStatus.OFFLINE);
    }

}

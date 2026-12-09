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

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springaicommunity.playground.SpringAiPlaygroundOptions;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springframework.ai.mcp.client.common.autoconfigure.configurer.McpSyncClientConfigurer;
import org.springframework.ai.mcp.client.common.autoconfigure.properties.McpClientCommonProperties;
import org.springframework.beans.factory.ObjectProvider;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class McpUpstreamRestartTest {

    @TempDir
    Path tomcatBaseDir;

    private RestartableMcpServer upstream;
    private McpClientService clientService;
    private McpServerInfo upstreamInfo;

    @BeforeEach
    void connectToARunningUpstream() {
        this.upstream = new RestartableMcpServer(this.tomcatBaseDir);
        this.upstream.start();
        McpClientCommonProperties properties = new McpClientCommonProperties();
        properties.setRequestTimeout(Duration.ofSeconds(5));
        this.clientService = new McpClientService(new McpSyncClientConfigurer(List.of()), null, properties,
                new ObjectMapper(),
                new McpClientPropertiesService<?>[] {new McpStreamableHttpClientPropertiesService(null)},
                null, null, none(), none(), new McpNotificationStore(), new SimpleMeterRegistry(),
                new McpTracePropagation(none(), none()), new McpLoopbackProof(),
                new SpringAiPlaygroundOptions(null, false, null, null, null, null, null, null, null, null), none());
        this.upstreamInfo = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "calc-desk", "", 0L, 0L,
                this.upstream.connectionAsJson());
        this.clientService.startMcpClient(this.upstreamInfo);
    }

    @AfterEach
    void disconnect() {
        this.clientService.shutdownAllMcpClients();
        this.upstream.close();
    }

    @Test
    void aStoppedUpstreamLeavesItsToolsOutInsteadOfFailingTheLookup() {
        assertThat(toolNames()).containsExactly(RestartableMcpServer.TOOL_NAME);

        this.upstream.stop();

        assertThat(toolNames()).isEmpty();
    }

    @Test
    void aRestartedUpstreamListsItsToolsOnTheFirstLookup() {
        this.upstream.stop();
        this.upstream.start();

        assertThat(toolNames()).containsExactly(RestartableMcpServer.TOOL_NAME);
    }

    @Test
    void anUpstreamThatStopsAnsweringMakesOnlyTheFirstLookupWait() {
        this.upstream.acceptConnectionsWithoutAnswering();
        assertThat(toolNames()).isEmpty();

        long secondLookupStartedAt = System.nanoTime();
        assertThat(toolNames()).isEmpty();

        assertThat(Duration.ofNanos(System.nanoTime() - secondLookupStartedAt)).isLessThan(Duration.ofSeconds(1));
        assertThat(this.clientService.leavesToolsOut(this.upstreamInfo)).isTrue();
    }

    private List<String> toolNames() {
        return this.clientService.buildToolCallbackProviders(this.upstreamInfo).stream()
                .flatMap(provider -> Arrays.stream(provider.getToolCallbacks()))
                .map(callback -> callback.getToolDefinition().name())
                .toList();
    }

    @SuppressWarnings("unchecked")
    private static <T> ObjectProvider<T> none() {
        return mock(ObjectProvider.class);
    }
}

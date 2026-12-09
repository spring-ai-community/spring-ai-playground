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

import io.modelcontextprotocol.client.McpAsyncClient;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.ClientCapabilities;
import io.modelcontextprotocol.spec.McpSchema.Implementation;
import io.modelcontextprotocol.spec.McpSchema.ListToolsResult;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class McpAsyncClientOpsTest {

    private final McpAsyncClient client = mock(McpAsyncClient.class);
    private final McpTracePropagation propagation =
            McpSyncClientOpsTest.tracingWith(McpSyncClientOpsTest.TRACE_TRACEPARENT);
    private final McpAsyncClientOps ops = new McpAsyncClientOps(this.client,
            callerMeta -> this.propagation.requestMeta(false, callerMeta));

    @BeforeEach
    void setUp() {
        when(this.client.getClientCapabilities()).thenReturn(ClientCapabilities.builder().build());
        when(this.client.getClientInfo()).thenReturn(new Implementation("client", "1.0"));
        when(this.client.callTool(any()))
                .thenReturn(Mono.just(CallToolResult.builder().addTextContent("ok").build()));
        when(this.client.listTools())
                .thenReturn(Mono.just(new ListToolsResult(List.of(Tool.builder().name("echo").build()), null)));
    }

    @Test
    void callToolSendsTheTraceFieldsWithCallerMetaWinning() {
        this.ops.callTool("echo", Map.of("message", "hi"), null);
        this.ops.callTool("echo", Map.of("message", "hi"), Map.of("progressToken", "p1",
                McpTracePropagation.TRACEPARENT, McpSyncClientOpsTest.CALLER_TRACEPARENT));

        List<CallToolRequest> requests = sentRequests(2);
        assertThat(requests.getFirst().name()).isEqualTo("echo");
        assertThat(requests.getFirst().arguments()).containsEntry("message", "hi");
        assertThat(requests.getFirst().meta()).containsExactly(
                Map.entry(McpTracePropagation.TRACEPARENT, McpSyncClientOpsTest.TRACE_TRACEPARENT));
        assertThat(requests.getLast().meta()).containsOnly(Map.entry("progressToken", "p1"),
                Map.entry(McpTracePropagation.TRACEPARENT, McpSyncClientOpsTest.CALLER_TRACEPARENT));
    }

    @Test
    void toolCallbacksMergeTheTraceFieldsIntoTheToolContextMeta() {
        ToolCallback callback = this.ops.toolCallbackProvider().getToolCallbacks()[0];

        callback.call("{}", new ToolContext(Map.of("progressToken", "p2")));
        callback.call("{}", new ToolContext(
                Map.of(McpTracePropagation.TRACEPARENT, McpSyncClientOpsTest.CALLER_TRACEPARENT)));

        List<CallToolRequest> requests = sentRequests(2);
        assertThat(requests.getFirst().meta()).containsOnly(Map.entry("progressToken", "p2"),
                Map.entry(McpTracePropagation.TRACEPARENT, McpSyncClientOpsTest.TRACE_TRACEPARENT));
        assertThat(requests.getLast().meta()).containsExactly(
                Map.entry(McpTracePropagation.TRACEPARENT, McpSyncClientOpsTest.CALLER_TRACEPARENT));
    }

    private List<CallToolRequest> sentRequests(int count) {
        ArgumentCaptor<CallToolRequest> captor = ArgumentCaptor.forClass(CallToolRequest.class);
        verify(this.client, times(count)).callTool(captor.capture());
        return captor.getAllValues();
    }
}

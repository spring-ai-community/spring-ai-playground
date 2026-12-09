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

import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import io.modelcontextprotocol.client.McpSyncClient;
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
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class McpSyncClientOpsTest {

    static final String TRACE_TRACEPARENT = "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01";
    static final String CALLER_TRACEPARENT = "00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01";

    private final McpSyncClient client = mock(McpSyncClient.class);
    private final McpTracePropagation propagation = tracingWith(TRACE_TRACEPARENT);
    private final McpSyncClientOps ops = new McpSyncClientOps(this.client,
            callerMeta -> this.propagation.requestMeta(false, callerMeta));

    @BeforeEach
    void setUp() {
        when(this.client.getClientCapabilities()).thenReturn(ClientCapabilities.builder().build());
        when(this.client.getClientInfo()).thenReturn(new Implementation("client", "1.0"));
        when(this.client.callTool(any())).thenReturn(CallToolResult.builder().addTextContent("ok").build());
        when(this.client.listTools())
                .thenReturn(new ListToolsResult(List.of(Tool.builder().name("echo").build()), null));
    }

    @Test
    void callToolSendsTheTraceFieldsWithCallerMetaWinning() {
        this.ops.callTool("echo", Map.of("message", "hi"), null);
        this.ops.callTool("echo", Map.of("message", "hi"),
                Map.of("progressToken", "p1", McpTracePropagation.TRACEPARENT, CALLER_TRACEPARENT));

        List<CallToolRequest> requests = sentRequests(2);
        assertThat(requests.getFirst().name()).isEqualTo("echo");
        assertThat(requests.getFirst().arguments()).containsEntry("message", "hi");
        assertThat(requests.getFirst().meta()).containsExactly(
                Map.entry(McpTracePropagation.TRACEPARENT, TRACE_TRACEPARENT));
        assertThat(requests.getLast().meta()).containsOnly(Map.entry("progressToken", "p1"),
                Map.entry(McpTracePropagation.TRACEPARENT, CALLER_TRACEPARENT));
    }

    @Test
    void toolCallbacksMergeTheTraceFieldsIntoTheToolContextMeta() {
        ToolCallback callback = this.ops.toolCallbackProvider().getToolCallbacks()[0];

        callback.call("{}", new ToolContext(Map.of("progressToken", "p2")));
        callback.call("{}", new ToolContext(Map.of(McpTracePropagation.TRACEPARENT, CALLER_TRACEPARENT)));

        List<CallToolRequest> requests = sentRequests(2);
        assertThat(requests.getFirst().meta()).containsOnly(Map.entry("progressToken", "p2"),
                Map.entry(McpTracePropagation.TRACEPARENT, TRACE_TRACEPARENT));
        assertThat(requests.getLast().meta()).containsExactly(
                Map.entry(McpTracePropagation.TRACEPARENT, CALLER_TRACEPARENT));
    }

    private List<CallToolRequest> sentRequests(int count) {
        ArgumentCaptor<CallToolRequest> captor = ArgumentCaptor.forClass(CallToolRequest.class);
        verify(this.client, times(count)).callTool(captor.capture());
        return captor.getAllValues();
    }

    @SuppressWarnings("unchecked")
    static McpTracePropagation tracingWith(String traceparent) {
        Span span = mock(Span.class);
        when(span.context()).thenReturn(mock(TraceContext.class));
        Tracer tracer = mock(Tracer.class);
        when(tracer.currentSpan()).thenReturn(span);
        Propagator propagator = mock(Propagator.class);
        when(propagator.fields()).thenReturn(List.of(McpTracePropagation.TRACEPARENT));
        doAnswer(invocation -> {
            Map<String, Object> carrier = invocation.getArgument(1);
            carrier.put(McpTracePropagation.TRACEPARENT, traceparent);
            return null;
        }).when(propagator).inject(any(), any(), any());
        ObjectProvider<Tracer> tracerProvider = mock(ObjectProvider.class);
        when(tracerProvider.getIfAvailable()).thenReturn(tracer);
        ObjectProvider<Propagator> propagatorProvider = mock(ObjectProvider.class);
        when(propagatorProvider.getIfAvailable()).thenReturn(propagator);
        return new McpTracePropagation(tracerProvider, propagatorProvider);
    }
}

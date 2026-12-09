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

import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeoutException;
import java.util.function.UnaryOperator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class QuestionAwareClientOpsTest {

    private final McpClientOps delegate = mock(McpClientOps.class);
    private final Map<String, String> threadOf = new ConcurrentHashMap<>();
    private final QuestionAwareDeadline deadline = new QuestionAwareDeadline("desk", Duration.ofSeconds(5),
            new McpNotificationStore(), UnaryOperator.identity());
    private final QuestionAwareClientOps ops = new QuestionAwareClientOps(this.delegate, this.deadline);

    private <T> T recordingTheThread(String operation, T answer) {
        this.threadOf.put(operation, Thread.currentThread().getName());
        return answer;
    }

    @Test
    void everyRequestToTheServerRunsUnderTheDeadlineAndReturnsWhatTheServerAnswered() {
        List<McpSchema.Tool> tools = List.of();
        List<McpSchema.Resource> resources = List.of();
        List<McpSchema.ResourceTemplate> templates = List.of();
        List<McpSchema.Prompt> prompts = List.of();
        McpSchema.CallToolResult called = McpSchema.CallToolResult.builder(List.of()).build();
        McpSchema.ReadResourceResult read = new McpSchema.ReadResourceResult(List.of());
        McpSchema.GetPromptResult prompt = new McpSchema.GetPromptResult("An order", List.of());
        ToolCallback[] callbacks = new ToolCallback[0];
        ToolCallbackProvider provider = () -> recordingTheThread("toolCallbacks", callbacks);
        when(this.delegate.ping()).thenAnswer(invocation -> recordingTheThread("ping", "pong"));
        when(this.delegate.listTools()).thenAnswer(invocation -> recordingTheThread("listTools", tools));
        when(this.delegate.callTool("order", Map.of("drink", "latte"), Map.of("trace", "1")))
                .thenAnswer(invocation -> recordingTheThread("callTool", called));
        when(this.delegate.listResources()).thenAnswer(invocation -> recordingTheThread("listResources", resources));
        when(this.delegate.readResource("file:///menu.md"))
                .thenAnswer(invocation -> recordingTheThread("readResource", read));
        when(this.delegate.listResourceTemplates())
                .thenAnswer(invocation -> recordingTheThread("listResourceTemplates", templates));
        when(this.delegate.listPrompts()).thenAnswer(invocation -> recordingTheThread("listPrompts", prompts));
        when(this.delegate.getPrompt("order", Map.of("drink", "latte")))
                .thenAnswer(invocation -> recordingTheThread("getPrompt", prompt));
        when(this.delegate.toolCallbackProvider()).thenReturn(provider);

        assertThat(this.ops.ping()).isEqualTo("pong");
        assertThat(this.ops.listTools()).isSameAs(tools);
        assertThat(this.ops.callTool("order", Map.of("drink", "latte"), Map.of("trace", "1"))).isSameAs(called);
        assertThat(this.ops.listResources()).isSameAs(resources);
        assertThat(this.ops.readResource("file:///menu.md")).isSameAs(read);
        assertThat(this.ops.listResourceTemplates()).isSameAs(templates);
        assertThat(this.ops.listPrompts()).isSameAs(prompts);
        assertThat(this.ops.getPrompt("order", Map.of("drink", "latte"))).isSameAs(prompt);
        assertThat(this.ops.toolCallbackProvider().getToolCallbacks()).isSameAs(callbacks);
        this.ops.setLoggingLevel(McpSchema.LoggingLevel.DEBUG);

        verify(this.delegate).setLoggingLevel(McpSchema.LoggingLevel.DEBUG);
        assertThat(this.threadOf).containsOnlyKeys("ping", "listTools", "callTool", "listResources", "readResource",
                "listResourceTemplates", "listPrompts", "getPrompt", "toolCallbacks");
        assertThat(this.threadOf.values()).allSatisfy(thread -> assertThat(thread).startsWith("mcp-client-call-"));
        assertThat(this.ops.deadline()).isSameAs(this.deadline);
    }

    @Test
    void whatNeedsNoAnswerFromTheServerGoesStraightToTheClient() {
        McpSchema.ServerCapabilities capabilities = McpSchema.ServerCapabilities.builder().tools(false).build();
        McpSchema.Root root = new McpSchema.Root("file:///workspace", "workspace");
        when(this.delegate.capabilities()).thenReturn(capabilities);

        assertThat(this.ops.capabilities()).isSameAs(capabilities);
        this.ops.addRoot(root);
        this.ops.removeRoot("file:///workspace");
        this.ops.close();

        verify(this.delegate).addRoot(root);
        verify(this.delegate).removeRoot("file:///workspace");
        verify(this.delegate).close();
    }

    @Test
    void aRequestTheServerNeverAnswersEndsAtTheDeadlineInsteadOfHanging() {
        QuestionAwareClientOps impatient = new QuestionAwareClientOps(this.delegate, new QuestionAwareDeadline(
                "desk", Duration.ofMillis(300), new McpNotificationStore(), UnaryOperator.identity()));
        when(this.delegate.callTool(any(), any(), any())).thenAnswer(invocation -> {
            Thread.sleep(Duration.ofSeconds(10));
            return null;
        });

        assertThatThrownBy(() -> impatient.callTool("order", Map.of(), Map.of()))
                .isInstanceOf(IllegalStateException.class).hasCauseInstanceOf(TimeoutException.class)
                .hasMessage("No response from MCP server desk within 0 s (MCP client request timeout).");
    }
}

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
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.ServerCapabilities;
import org.springframework.ai.tool.ToolCallbackProvider;

import java.util.List;
import java.util.Map;

public final class QuestionAwareClientOps implements McpClientOps {

    private final McpClientOps delegate;
    private final QuestionAwareDeadline deadline;

    public QuestionAwareClientOps(McpClientOps delegate, QuestionAwareDeadline deadline) {
        this.delegate = delegate;
        this.deadline = deadline;
    }

    public QuestionAwareDeadline deadline() {
        return this.deadline;
    }

    @Override
    public Object ping() {
        return this.deadline.call(this.delegate::ping);
    }

    @Override
    public void close() {
        this.delegate.close();
    }

    @Override
    public ServerCapabilities capabilities() {
        return this.delegate.capabilities();
    }

    @Override
    public List<McpSchema.Tool> listTools() {
        return this.deadline.call(this.delegate::listTools);
    }

    @Override
    public CallToolResult callTool(String name, Map<String, Object> args, Map<String, Object> meta) {
        return this.deadline.call(() -> this.delegate.callTool(name, args, meta));
    }

    @Override
    public List<McpSchema.Resource> listResources() {
        return this.deadline.call(this.delegate::listResources);
    }

    @Override
    public McpSchema.ReadResourceResult readResource(String uri) {
        return this.deadline.call(() -> this.delegate.readResource(uri));
    }

    @Override
    public List<McpSchema.ResourceTemplate> listResourceTemplates() {
        return this.deadline.call(this.delegate::listResourceTemplates);
    }

    @Override
    public List<McpSchema.Prompt> listPrompts() {
        return this.deadline.call(this.delegate::listPrompts);
    }

    @Override
    public McpSchema.GetPromptResult getPrompt(String name, Map<String, Object> args) {
        return this.deadline.call(() -> this.delegate.getPrompt(name, args));
    }

    @Override
    public void setLoggingLevel(McpSchema.LoggingLevel level) {
        this.deadline.call(() -> {
            this.delegate.setLoggingLevel(level);
            return level;
        });
    }

    @Override
    public void addRoot(McpSchema.Root root) {
        this.delegate.addRoot(root);
    }

    @Override
    public void removeRoot(String rootUri) {
        this.delegate.removeRoot(rootUri);
    }

    @Override
    public ToolCallbackProvider toolCallbackProvider() {
        ToolCallbackProvider provider = this.delegate.toolCallbackProvider();
        return () -> this.deadline.call(provider::getToolCallbacks);
    }
}

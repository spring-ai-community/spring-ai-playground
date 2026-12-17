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
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.ServerCapabilities;
import org.springframework.ai.mcp.AsyncMcpToolCallbackProvider;
import org.springframework.ai.mcp.ToolContextToMcpMetaConverter;
import org.springframework.ai.tool.ToolCallbackProvider;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

public class McpAsyncClientOps implements McpClientOps {

    private static final Duration GRACEFUL_CLOSE = Duration.ofSeconds(10);

    private final McpAsyncClient mcpAsyncClient;
    private final UnaryOperator<Map<String, Object>> requestMeta;

    public McpAsyncClientOps(McpAsyncClient mcpAsyncClient, UnaryOperator<Map<String, Object>> requestMeta) {
        this.mcpAsyncClient = mcpAsyncClient;
        this.requestMeta = requestMeta;
    }

    @Override
    public Object ping() {return mcpAsyncClient.ping();}

    @Override
    public void close() {
        try {
            mcpAsyncClient.closeGracefully().timeout(GRACEFUL_CLOSE).onErrorComplete().block();
        } finally {
            mcpAsyncClient.close();
        }
    }

    @Override
    public ServerCapabilities capabilities() {return mcpAsyncClient.getServerCapabilities();}

    @Override
    public List<McpSchema.Tool> listTools() {return mcpAsyncClient.listTools().block().tools();}

    @Override
    public CallToolResult callTool(String name, Map<String, Object> args, Map<String, Object> meta) {
        return mcpAsyncClient.callTool(McpSchema.CallToolRequest.builder().name(name).arguments(args)
                .meta(this.requestMeta.apply(meta)).build()).block();
    }

    @Override
    public List<McpSchema.Resource> listResources() {return mcpAsyncClient.listResources().block().resources();}

    @Override
    public McpSchema.ReadResourceResult readResource(String uri) {
        return mcpAsyncClient.readResource(new McpSchema.ReadResourceRequest(uri)).block();
    }

    @Override
    public List<McpSchema.ResourceTemplate> listResourceTemplates() {
        return mcpAsyncClient.listResourceTemplates().block().resourceTemplates();
    }

    @Override
    public List<McpSchema.Prompt> listPrompts() {return mcpAsyncClient.listPrompts().block().prompts();}

    @Override
    public McpSchema.GetPromptResult getPrompt(String name, Map<String, Object> args) {
        return mcpAsyncClient.getPrompt(new McpSchema.GetPromptRequest(name, args == null ? Map.of() : args)).block();
    }

    @Override
    public void setLoggingLevel(McpSchema.LoggingLevel level) {mcpAsyncClient.setLoggingLevel(level).block();}

    @Override
    public void addRoot(McpSchema.Root root) {mcpAsyncClient.addRoot(root).block();}

    @Override
    public void removeRoot(String rootUri) {mcpAsyncClient.removeRoot(rootUri).block();}

    @Override
    public ToolCallbackProvider toolCallbackProvider() {
        return AsyncMcpToolCallbackProvider.builder().mcpClients(mcpAsyncClient)
                .toolContextToMcpMetaConverter(toolContext -> this.requestMeta.apply(
                        ToolContextToMcpMetaConverter.defaultConverter().convert(toolContext)))
                .build();
    }
}
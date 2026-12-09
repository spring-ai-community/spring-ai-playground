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
package org.springaicommunity.playground.service.mcp;

import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpSchema.ServerCapabilities;
import org.springaicommunity.playground.service.mcp.McpServerOverviewService.ToolOverview;
import org.springaicommunity.playground.service.mcp.client.McpClientService;
import org.springaicommunity.playground.service.mcp.client.McpClientService.CallSource;
import org.springaicommunity.playground.service.mcp.client.McpClientService.ServerStatus;
import org.springaicommunity.playground.service.mcp.client.McpClientService.StatusEntry;
import org.springaicommunity.playground.service.tool.ToolManifest.Sandbox.RiskLevel;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

@Service
public class McpServerInspectionService {

    public static final int TEXT_LIMIT = 20_000;

    private static final Set<String> BLOCKING_FINGERPRINTS = Set.of("AWAITING_REREVIEW", "REVOKED");

    private final McpServerInfoService serverInfoService;
    private final McpClientService clientService;
    private final McpServerOverviewService overviewService;

    public McpServerInspectionService(McpServerInfoService serverInfoService, McpClientService clientService,
            McpServerOverviewService overviewService) {
        this.serverInfoService = serverInfoService;
        this.clientService = clientService;
        this.overviewService = overviewService;
    }

    public record ResourceView(String uri, String name, @Nullable String title, @Nullable String description,
                               @Nullable String mimeType, @Nullable Long size) {
    }

    public record ResourceTemplateView(String uriTemplate, String name, @Nullable String title,
                                       @Nullable String description, @Nullable String mimeType) {
    }

    public record ResourcesView(String server, boolean offered, List<ResourceView> resources,
                                List<ResourceTemplateView> templates) {
    }

    public record PromptArgumentView(String name, @Nullable String description, boolean required) {
    }

    public record PromptView(String name, @Nullable String title, @Nullable String description,
                             List<PromptArgumentView> arguments) {
    }

    public record PromptsView(String server, boolean offered, List<PromptView> prompts) {
    }

    public record ContentView(String type, @Nullable String text, @Nullable String mimeType, @Nullable String uri,
                              @Nullable String name, @Nullable Long bytes, boolean truncated) {
    }

    public record ResourceReadView(String server, String uri, List<ContentView> contents) {
    }

    public record PromptMessageView(String role, ContentView content) {
    }

    public record PromptResultView(String server, String prompt, @Nullable String description,
                                   List<PromptMessageView> messages) {
    }

    public record ToolCallView(String server, String tool, boolean error, List<ContentView> content,
                               @Nullable Object structuredContent, boolean structuredContentLeftOut) {
    }

    public record ToolCallPlan(String server, String tool, RiskLevel risk, @Nullable McpSchema.Tool definition) {

        public ToolCallPlan(String server, String tool, RiskLevel risk) {
            this(server, tool, risk, null);
        }
    }

    public ResourcesView resources(String serverName) {
        McpServerInfo server = connected(serverName);
        if (!offers(server, ServerCapabilities::resources)) {
            return new ResourcesView(serverName, false, List.of(), List.of());
        }
        List<ResourceView> resources = this.clientService.getResourceListAsOpt(server).orElse(List.of()).stream()
                .map(resource -> new ResourceView(resource.uri(), resource.name(), resource.title(),
                        resource.description(), resource.mimeType(), resource.size()))
                .toList();
        List<ResourceTemplateView> templates = this.clientService.getResourceTemplateListAsOpt(server)
                .orElse(List.of()).stream()
                .map(template -> new ResourceTemplateView(template.uriTemplate(), template.name(), template.title(),
                        template.description(), template.mimeType()))
                .toList();
        return new ResourcesView(serverName, true, resources, templates);
    }

    public ResourceReadView readResource(String serverName, String uri) {
        McpServerInfo server = connected(serverName);
        requireOffered(server, ServerCapabilities::resources, "resources");
        McpSchema.ReadResourceResult result = this.clientService.readResourceAsOpt(server, uri)
                .orElseThrow(() -> notConnected(server));
        List<ContentView> contents = result.contents() == null ? List.of()
                : result.contents().stream().map(McpServerInspectionService::resourceContentView).toList();
        return new ResourceReadView(serverName, uri, contents);
    }

    public PromptsView prompts(String serverName) {
        McpServerInfo server = connected(serverName);
        if (!offers(server, ServerCapabilities::prompts)) {
            return new PromptsView(serverName, false, List.of());
        }
        List<PromptView> prompts = this.clientService.getPromptListAsOpt(server).orElse(List.of()).stream()
                .map(prompt -> new PromptView(prompt.name(), prompt.title(), prompt.description(),
                        prompt.arguments() == null ? List.of() : prompt.arguments().stream()
                                .map(argument -> new PromptArgumentView(argument.name(), argument.description(),
                                        Boolean.TRUE.equals(argument.required())))
                                .toList()))
                .toList();
        return new PromptsView(serverName, true, prompts);
    }

    public PromptResultView getPrompt(String serverName, String promptName, @Nullable Map<String, String> arguments) {
        McpServerInfo server = connected(serverName);
        requireOffered(server, ServerCapabilities::prompts, "prompts");
        PromptView prompt = prompts(serverName).prompts().stream()
                .filter(candidate -> candidate.name().equals(promptName)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Prompt '" + promptName + "' not found on '"
                        + serverName + "'. Call saip_mcp_server_prompts for its prompt names."));
        List<String> missing = prompt.arguments().stream().filter(PromptArgumentView::required)
                .map(PromptArgumentView::name).filter(name -> isMissing(arguments, name)).toList();
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("Prompt '" + promptName + "' needs " + String.join(", ", missing)
                    + ". saip_mcp_server_prompts lists its arguments.");
        }
        Map<String, Object> promptArguments = arguments == null ? Map.of() : Map.copyOf(arguments);
        McpSchema.GetPromptResult result = this.clientService.getPromptAsOpt(server, promptName, promptArguments)
                .orElseThrow(() -> notConnected(server));
        List<PromptMessageView> messages = result.messages() == null ? List.of() : result.messages().stream()
                .map(message -> new PromptMessageView(message.role() == null ? "" : message.role().name()
                        .toLowerCase(Locale.ROOT), contentView(message.content())))
                .toList();
        return new PromptResultView(serverName, promptName, result.description(), messages);
    }

    public ToolCallPlan planToolCall(String serverName, String toolName, @Nullable Map<String, ?> arguments) {
        McpServerInfo server = connected(serverName);
        McpServerInfo builtIn = this.serverInfoService.getDefaultMcpServerInfo();
        if (builtIn != null && builtIn.serverName().equals(server.serverName())) {
            throw new IllegalArgumentException("'" + serverName + "' is this app's own MCP server. Call its tools "
                    + "directly on this connection instead.");
        }
        ToolOverview tool = this.overviewService.tools(serverName).orElse(List.of()).stream()
                .filter(candidate -> candidate.name().equals(toolName)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Tool '" + toolName + "' not found on '"
                        + serverName + "'. Call saip_mcp_server_tools for its tool names."));
        if (!tool.poisoningClean()) {
            throw new IllegalStateException("The description of '" + toolName + "' matched the poisoning scan ("
                    + String.join(", ", tool.poisoningPatterns()) + "). A person can try it in the MCP Inspector.");
        }
        if (BLOCKING_FINGERPRINTS.contains(tool.fingerprint())) {
            throw new IllegalStateException("The definition of '" + toolName + "' changed since it was approved "
                    + "and waits for a person to review it in the app (fingerprint " + tool.fingerprint() + ").");
        }
        List<String> missing = tool.required().stream().filter(name -> isMissing(arguments, name)).toList();
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("Tool '" + toolName + "' needs " + String.join(", ", missing)
                    + ". saip_mcp_server_tools lists its required arguments.");
        }
        McpSchema.Tool definition = this.clientService.getToolListAsOpt(server).orElse(List.of()).stream()
                .filter(candidate -> toolName.equals(candidate.name())).findFirst().orElse(null);
        return new ToolCallPlan(serverName, toolName, tool.finalRisk(), definition);
    }

    private static boolean isMissing(@Nullable Map<String, ?> arguments, String name) {
        return arguments == null || arguments.get(name) == null;
    }

    public ToolCallView callTool(String serverName, String toolName, @Nullable Map<String, Object> arguments) {
        return invoke(planToolCall(serverName, toolName, arguments), arguments);
    }

    public ToolCallView callTool(ToolCallPlan approved, @Nullable Map<String, Object> arguments) {
        ToolCallPlan current = planToolCall(approved.server(), approved.tool(), arguments);
        if (!Objects.equals(current.definition(), approved.definition()) || current.risk() != approved.risk()) {
            throw new IllegalStateException("The definition of '" + approved.tool() + "' changed after the call "
                    + "was approved, so it was not called. Ask again so a person sees the current definition.");
        }
        return invoke(current, arguments);
    }

    private ToolCallView invoke(ToolCallPlan plan, @Nullable Map<String, Object> arguments) {
        McpServerInfo server = connected(plan.server());
        McpSchema.CallToolResult result = this.clientService.callTool(server, plan.tool(),
                        arguments == null ? Map.of() : arguments, Map.of(), CallSource.MANAGEMENT)
                .orElseThrow(() -> notConnected(server));
        List<ContentView> content = result.content() == null ? List.of()
                : result.content().stream().map(McpServerInspectionService::contentView).toList();
        Object structured = result.structuredContent();
        boolean leftOut = structured != null && String.valueOf(structured).length() > TEXT_LIMIT;
        return new ToolCallView(plan.server(), plan.tool(), Boolean.TRUE.equals(result.isError()), content,
                leftOut ? null : structured, leftOut);
    }

    private McpServerInfo connected(String serverName) {
        McpServerInfo server = this.serverInfoService.findByServerName(serverName)
                .orElseThrow(() -> new IllegalArgumentException("MCP server not found: " + serverName
                        + ". Call saip_mcp_list_servers for the registered names."));
        if (this.clientService.getStatus(server).status() != ServerStatus.OK) {
            throw notConnected(server);
        }
        return server;
    }

    private IllegalStateException notConnected(McpServerInfo server) {
        StatusEntry status = this.clientService.getStatus(server);
        return new IllegalStateException("'" + server.serverName() + "' is not connected (" + status.status()
                + (status.error() == null ? "" : ": " + status.error()) + "). saip_mcp_list_servers says what is "
                + "missing; saip_mcp_reconnect tries again.");
    }

    private boolean offers(McpServerInfo server, Function<ServerCapabilities, Object> capability) {
        Optional<ServerCapabilities> capabilities = this.clientService.getServerCapabilitiesAsOpt(server);
        return capabilities.map(found -> capability.apply(found) != null).orElse(false);
    }

    private void requireOffered(McpServerInfo server, Function<ServerCapabilities, Object> capability,
            String primitive) {
        if (!offers(server, capability)) {
            throw new IllegalStateException("'" + server.serverName() + "' does not offer " + primitive + ".");
        }
    }

    static ContentView contentView(McpSchema.Content content) {
        if (content instanceof McpSchema.TextContent text) {
            return textView("text", text.text(), null, null, null);
        }
        if (content instanceof McpSchema.ImageContent image) {
            return binaryView("image", image.mimeType(), null, image.data());
        }
        if (content instanceof McpSchema.AudioContent audio) {
            return binaryView("audio", audio.mimeType(), null, audio.data());
        }
        if (content instanceof McpSchema.ResourceLink link) {
            return new ContentView("resource_link", link.description(), link.mimeType(), link.uri(), link.name(),
                    link.size(), false);
        }
        if (content instanceof McpSchema.EmbeddedResource embedded) {
            return resourceContentView(embedded.resource());
        }
        return new ContentView(content == null ? "unknown" : content.getClass().getSimpleName(), null, null, null, null,
                null, false);
    }

    static ContentView resourceContentView(McpSchema.ResourceContents contents) {
        if (contents instanceof McpSchema.TextResourceContents text) {
            return textView("resource", text.text(), text.mimeType(), text.uri(), null);
        }
        if (contents instanceof McpSchema.BlobResourceContents blob) {
            return binaryView("resource", blob.mimeType(), blob.uri(), blob.blob());
        }
        return new ContentView("resource", null, null, contents == null ? null : contents.uri(), null, null, false);
    }

    private static ContentView textView(String type, @Nullable String text, @Nullable String mimeType,
            @Nullable String uri, @Nullable String name) {
        if (text == null || text.length() <= TEXT_LIMIT) {
            return new ContentView(type, text, mimeType, uri, name, null, false);
        }
        return new ContentView(type, text.substring(0, TEXT_LIMIT), mimeType, uri, name,
                (long) text.getBytes(StandardCharsets.UTF_8).length, true);
    }

    private static ContentView binaryView(String type, @Nullable String mimeType, @Nullable String uri,
            @Nullable String base64) {
        return new ContentView(type, null, mimeType, uri, null, decodedLength(base64), false);
    }

    @Nullable
    private static Long decodedLength(@Nullable String base64) {
        if (base64 == null) return null;
        try {
            return (long) Base64.getDecoder().decode(base64).length;
        } catch (IllegalArgumentException e) {
            return (long) base64.length();
        }
    }
}

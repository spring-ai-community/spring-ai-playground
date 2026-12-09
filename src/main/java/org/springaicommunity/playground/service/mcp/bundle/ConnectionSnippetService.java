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
package org.springaicommunity.playground.service.mcp.bundle;

import org.springaicommunity.playground.service.mcp.connect.AddToAiProperties;
import org.springaicommunity.playground.service.mcp.connect.AddToAiTarget;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

@Service
public class ConnectionSnippetService {

    public enum ContentKind { COMMAND, JSON }

    public record Snippet(String label, String content, ContentKind kind) {}

    private final AddToAiProperties addToAiProperties;

    public ConnectionSnippetService(AddToAiProperties addToAiProperties) {
        this.addToAiProperties = addToAiProperties;
    }

    public AddToAiTarget addToAiTarget(BundleManifest manifest, DeployTarget target, int hostPort,
            Optional<String> authToken) {
        Optional<String> bearerToken = authToken.filter(token -> !token.isBlank());
        return new AddToAiTarget(manifest.server().name(), mcpUrl(target, hostPort), bearerToken,
                bearerToken.isPresent(), false, this.addToAiProperties.appIconsEnabled());
    }

    public static String mcpUrl(DeployTarget target, int hostPort) {
        return target.endpointUrl(hostPort) + "/mcp";
    }

    public String publishSteps(BundleRegistryService.BundleEntry entry, DeployTarget target) {
        return publishSteps(entry, target, isWindows(System.getProperty("os.name")));
    }

    String publishSteps(BundleRegistryService.BundleEntry entry, DeployTarget target, boolean powerShell) {
        String registryImage = BundleArtifactWriter.registryImage(entry.manifest());
        String docker = dockerCommand(target);
        return "cd " + shellQuote(entry.dir().toString(), powerShell) + "\n"
                + docker + " " + BundleArtifactWriter.registryBuildArguments(entry.manifest()) + " .\n"
                + docker + " push " + registryImage + "\n"
                + "mcp-publisher login github\n"
                + "mcp-publisher publish";
    }

    static String shellQuote(String value, boolean powerShell) {
        return powerShell
                ? "'" + value.replace("'", "''") + "'"
                : "'" + value.replace("'", "'\\''") + "'";
    }

    private static boolean isWindows(String osName) {
        return osName != null && osName.toLowerCase(Locale.ROOT).contains("win");
    }

    private static String dockerCommand(DeployTarget target) {
        return String.join(" ", Stream.concat(Stream.of("docker"), target.cliArguments().stream()).toList());
    }

    public List<Snippet> snippetsFor(BundleManifest manifest, DeployTarget target, int hostPort,
            Optional<String> authToken) {
        String name = manifest.server().name();
        String url = mcpUrl(target, hostPort);
        List<Snippet> snippets = new ArrayList<>();

        StringBuilder claudeCode = new StringBuilder("claude mcp add --transport http " + name + " " + url);
        authToken.ifPresent(token -> claudeCode.append(" --header \"Authorization: Bearer ").append(token)
                .append("\""));
        snippets.add(new Snippet("Claude Code", claudeCode.toString(), ContentKind.COMMAND));

        snippets.add(new Snippet("Claude Desktop (stdio)",
                claudeDesktopStdio(manifest, target), ContentKind.JSON));

        String headers = authToken
                .map(token -> ",\n    \"headers\": { \"Authorization\": \"Bearer " + token + "\" }")
                .orElse("");
        snippets.add(new Snippet("Generic JSON", """
                {
                  "%s": {
                    "type": "streamable-http",
                    "url": "%s"%s
                  }
                }""".formatted(name, url, headers), ContentKind.JSON));

        String authHeaderArg = authToken
                .map(token -> " -H \"Authorization: Bearer " + token + "\"")
                .orElse("");
        snippets.add(new Snippet("curl handshake",
                "curl -s -X POST" + authHeaderArg
                        + " -H \"Content-Type: application/json\" -H \"Accept: application/json, text/event-stream\""
                        + " -d '{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":"
                        + "{\"protocolVersion\":\"2025-06-18\",\"capabilities\":{},"
                        + "\"clientInfo\":{\"name\":\"curl\",\"version\":\"0\"}}}' " + url,
                ContentKind.COMMAND));
        return snippets;
    }

    private String claudeDesktopStdio(BundleManifest manifest, DeployTarget target) {
        StringBuilder args = new StringBuilder();
        target.cliArguments().forEach(argument -> args.append("\"").append(argument).append("\", "));
        args.append("\"run\", \"-i\", \"--rm\",\n");
        args.append("        \"--add-host\", \"").append(BundleArtifactWriter.HOST_GATEWAY).append("\",\n");
        args.append("        \"-e\", \"SPRING_PROFILES_INCLUDE=mcp-stdio\",\n");
        for (BundleManifest.EnvVar envVar : manifest.requires().env()) {
            args.append("        \"-e\", \"").append(envVar.name()).append("\",\n");
        }
        args.append("        \"").append(BundleArtifactWriter.localImage(manifest)).append("\"");
        return """
                {
                  "mcpServers": {
                    "%s": {
                      "command": "docker",
                      "args": [%s]
                    }
                  }
                }""".formatted(manifest.server().name(), args);
    }

}

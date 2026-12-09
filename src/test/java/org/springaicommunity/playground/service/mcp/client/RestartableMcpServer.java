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

import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.HttpServletStreamableServerTransportProvider;
import io.modelcontextprotocol.spec.McpSchema;
import org.apache.catalina.Context;
import org.apache.catalina.LifecycleException;
import org.apache.catalina.startup.Tomcat;
import org.springframework.ai.mcp.client.common.autoconfigure.properties.McpStreamableHttpClientProperties;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public final class RestartableMcpServer implements AutoCloseable {

    public static final String TOOL_NAME = "convertUnits";
    private static final String ENDPOINT = "/mcp";

    private final Path baseDir;
    private final int port;
    private Tomcat tomcat;
    private McpSyncServer mcpServer;
    private ServerSocket silentListener;

    public RestartableMcpServer(Path baseDir) {
        this.baseDir = baseDir;
        this.port = freePort();
    }

    public void start() {
        HttpServletStreamableServerTransportProvider transport = HttpServletStreamableServerTransportProvider.builder()
                .jsonMapper(new JacksonMcpJsonMapper(JsonMapper.builder().build()))
                .mcpEndpoint(ENDPOINT)
                .build();
        this.mcpServer = McpServer.sync(transport)
                .serverInfo("restartable-mcp-server", "1.0.0")
                .capabilities(McpSchema.ServerCapabilities.builder().tools(true).build())
                .tools(new McpServerFeatures.SyncToolSpecification(convertUnitsTool(),
                        (exchange, request) -> McpSchema.CallToolResult.builder()
                                .addTextContent(request.arguments().get("value") + " km is 0.62 mi").build()))
                .build();
        Tomcat server = new Tomcat();
        server.setBaseDir(this.baseDir.toString());
        server.setHostname("127.0.0.1");
        server.setPort(this.port);
        server.getConnector().setProperty("address", "127.0.0.1");
        Context context = server.addContext("", null);
        Tomcat.addServlet(context, "mcp", transport).setAsyncSupported(true);
        context.addServletMappingDecoded(ENDPOINT, "mcp");
        try {
            server.start();
        } catch (LifecycleException e) {
            throw new IllegalStateException("Test MCP server did not start on port " + this.port, e);
        }
        this.tomcat = server;
    }

    public void acceptConnectionsWithoutAnswering() {
        stop();
        try {
            this.silentListener = new ServerSocket(this.port, 50, InetAddress.getByName("127.0.0.1"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public void stop() {
        closeSilentListener();
        if (this.tomcat == null) return;
        this.mcpServer.close();
        try {
            this.tomcat.stop();
            this.tomcat.destroy();
        } catch (LifecycleException e) {
            throw new IllegalStateException("Test MCP server did not stop", e);
        } finally {
            this.tomcat = null;
        }
    }

    public String connectionAsJson() {
        return new ObjectMapper().writeValueAsString(new McpStreamableHttpClientProperties.ConnectionParameters(
                "http://127.0.0.1:" + this.port, ENDPOINT));
    }

    @Override
    public void close() {
        stop();
    }

    private void closeSilentListener() {
        if (this.silentListener == null) return;
        try {
            this.silentListener.close();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            this.silentListener = null;
        }
    }

    private static McpSchema.Tool convertUnitsTool() {
        return McpSchema.Tool.builder()
                .name(TOOL_NAME)
                .description("Converts kilometres to miles.")
                .inputSchema(Map.of(
                        "type", "object",
                        "properties", Map.of("value", Map.of("type", "number")),
                        "required", List.of("value")))
                .build();
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

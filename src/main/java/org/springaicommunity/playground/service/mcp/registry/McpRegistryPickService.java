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
package org.springaicommunity.playground.service.mcp.registry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.McpServerInfoService;
import org.springaicommunity.playground.service.mcp.catalog.McpCatalogService;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
public class McpRegistryPickService {

    private static final Logger logger = LoggerFactory.getLogger(McpRegistryPickService.class);
    private static final String FILE = "registry-picks.json";

    public enum Placement { PICKED, INACTIVE_CATALOG, ACTIVE }

    public record PickResult(McpServerInfo server, Placement placement) {}

    private final Path filePath;
    private final ObjectMapper objectMapper;
    private final McpServerInfoService serverInfoService;
    private final McpCatalogService catalogService;
    private final List<McpServerInfo> picks = new ArrayList<>();

    public McpRegistryPickService(Path springAiPlaygroundHomeDir, ObjectMapper objectMapper,
            McpServerInfoService serverInfoService, McpCatalogService catalogService) {
        this.filePath = springAiPlaygroundHomeDir.resolve("mcp").resolve(FILE);
        this.objectMapper = objectMapper.rebuild().enable(SerializationFeature.INDENT_OUTPUT).build();
        this.serverInfoService = serverInfoService;
        this.catalogService = catalogService;
        this.picks.addAll(load());
    }

    public synchronized List<McpServerInfo> pending() {
        return this.picks.stream().filter(pick -> !installed(pick.serverName())).toList();
    }

    public synchronized boolean isPending(String serverName) {
        return pending().stream().anyMatch(pick -> pick.serverName().equals(serverName));
    }

    public synchronized PickResult add(McpServerInfo draft) {
        Optional<McpServerInfo> active = this.serverInfoService.findByServerName(draft.serverName())
                .or(() -> this.serverInfoService.findBySameConnection(draft));
        if (active.isPresent()) return new PickResult(active.get(), Placement.ACTIVE);
        if (this.catalogService.findByServerName(draft.serverName()).isPresent()) {
            return new PickResult(draft, Placement.INACTIVE_CATALOG);
        }
        this.picks.removeIf(pick -> installed(pick.serverName()));
        Optional<McpServerInfo> same = this.picks.stream()
                .filter(pick -> Objects.equals(pick.connectionAsJson(), draft.connectionAsJson())
                        && pick.mcpTransportType() == draft.mcpTransportType())
                .findFirst();
        if (same.isPresent()) return new PickResult(same.get(), Placement.PICKED);
        McpServerInfo stored = withFreeName(draft);
        this.picks.add(stored);
        try {
            save();
        } catch (IOException | JacksonException exception) {
            this.picks.remove(stored);
            throw new IllegalStateException("Could not save the MCP Registry pick '" + stored.serverName() + "'.",
                    exception);
        }
        return new PickResult(stored, Placement.PICKED);
    }

    public synchronized boolean remove(String serverName) {
        boolean removed = this.picks.removeIf(pick -> pick.serverName().equals(serverName));
        if (removed) {
            try {
                save();
            } catch (IOException | JacksonException exception) {
                logger.error("Failed to save MCP Registry picks to {}", this.filePath, exception);
            }
        }
        return removed;
    }

    private McpServerInfo withFreeName(McpServerInfo draft) {
        String base = draft.serverName();
        String candidate = base;
        for (int suffix = 2; nameTaken(candidate); suffix++) {
            candidate = base + "-" + suffix;
        }
        if (candidate.equals(base)) return draft;
        return draft.mutate(draft.mcpTransportType(), candidate, draft.description(), draft.updateTimestamp(),
                draft.connectionAsJson());
    }

    private boolean nameTaken(String name) {
        return installed(name) || this.picks.stream().anyMatch(pick -> pick.serverName().equals(name));
    }

    private boolean installed(String serverName) {
        return this.serverInfoService.findByServerName(serverName).isPresent();
    }

    private List<McpServerInfo> load() {
        if (!Files.exists(this.filePath)) return List.of();
        try {
            byte[] bytes = Files.readAllBytes(this.filePath);
            if (bytes.length == 0) return List.of();
            return this.objectMapper.readValue(bytes, new TypeReference<List<McpServerInfo>>() {});
        } catch (IOException | JacksonException exception) {
            logger.warn("Failed to load MCP Registry picks from {}", this.filePath, exception);
            return List.of();
        }
    }

    private void save() throws IOException {
        Files.createDirectories(this.filePath.getParent());
        Path temporary = this.filePath.resolveSibling(FILE + ".tmp");
        Files.write(temporary, this.objectMapper.writeValueAsBytes(this.picks));
        try {
            Files.move(temporary, this.filePath, StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(temporary, this.filePath, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}

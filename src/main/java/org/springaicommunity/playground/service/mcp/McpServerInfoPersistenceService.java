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

import org.springaicommunity.playground.service.PersistenceExecutor;
import org.springaicommunity.playground.service.PersistenceServiceInterface;
import org.springaicommunity.playground.service.mcp.client.McpTransportType;
import org.springaicommunity.playground.service.secret.SecretEncryptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import tools.jackson.core.JacksonException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class McpServerInfoPersistenceService implements PersistenceServiceInterface<McpServerInfo> {

    private static final Logger logger = LoggerFactory.getLogger(McpServerInfoPersistenceService.class);
    static final String CONNECTION_FIELD = "connectionAsJson";

    private final Path saveDir;
    private final ObjectProvider<McpServerInfoService> mcpServerInfoServiceProvider;
    private final List<McpServerInfo> mcpServerInfos;
    private final PersistenceExecutor persistenceExecutor;
    private final SecretEncryptor secretEncryptor;
    private final Map<String, Map<String, String>> unreadableSecrets = new ConcurrentHashMap<>();

    public McpServerInfoPersistenceService(Path springAiPlaygroundHomeDir,
            ObjectProvider<McpServerInfoService> mcpServerInfoServiceProvider,
            PersistenceExecutor persistenceExecutor, SecretEncryptor secretEncryptor) throws IOException {
        this.saveDir = springAiPlaygroundHomeDir.resolve("mcp").resolve("save");
        Files.createDirectories(this.saveDir);
        this.mcpServerInfoServiceProvider = mcpServerInfoServiceProvider;
        this.secretEncryptor = secretEncryptor;
        this.mcpServerInfos = this.loads();
        this.persistenceExecutor = persistenceExecutor;
    }

    public void saveAsync(McpServerInfo mcpServerInfo) {
        this.persistenceExecutor.submit(() -> {
            try {
                save(mcpServerInfo);
            } catch (IOException | JacksonException e) {
                logger.error("Async save failed for MCP server info {}", mcpServerInfo.serverName(), e);
            }
        });
    }

    public void deleteAsync(McpServerInfo mcpServerInfo) {
        this.persistenceExecutor.submit(() -> delete(mcpServerInfo));
    }

    @Override
    public Path getSaveDir() {
        return this.saveDir;
    }

    @Override
    public Logger getLogger() {
        return logger;
    }

    @Override
    public String buildSaveFileName(McpServerInfo mcpServerInfo) {
        return mcpServerInfo.mcpTransportType() + "-" + mcpServerInfo.serverName();
    }

    @Override
    public void buildSaveData(McpServerInfo mcpServerInfo, Map<String, Object> saveObjectMap) {
        saveObjectMap.put(CONNECTION_FIELD, McpConnectionSecrets.seal(mcpServerInfo.connectionAsJson(),
                this.secretEncryptor, this.unreadableSecrets.getOrDefault(buildSaveFileName(mcpServerInfo),
                        new ConcurrentHashMap<>())));
    }

    @Override
    public void save(McpServerInfo mcpServerInfo) throws IOException {
        PersistenceServiceInterface.super.save(mcpServerInfo);
        SecretEncryptor.ownerOnly(getSaveDir().resolve(buildSaveFileName(mcpServerInfo) + ".json"));
    }

    @Override
    public McpServerInfo convertTo(Map<String, Object> saveObjectMap) {
        McpTransportType mcpTransportType = McpTransportType.valueOf((String) saveObjectMap.get("mcpTransportType"));
        String serverName = (String) saveObjectMap.get("serverName");
        String description = (String) saveObjectMap.get("description");
        long createTimestamp = ((Number) saveObjectMap.get("createTimestamp")).longValue();
        long updateTimestamp = ((Number) saveObjectMap.get("updateTimestamp")).longValue();
        Map<String, String> unreadable = new ConcurrentHashMap<>();
        String connectionAsJson = McpConnectionSecrets.unseal((String) saveObjectMap.get(CONNECTION_FIELD),
                this.secretEncryptor, serverName, unreadable);
        if (!unreadable.isEmpty()) {
            this.unreadableSecrets.put(mcpTransportType + "-" + serverName, unreadable);
        }
        String category = (String) saveObjectMap.get("category");
        @SuppressWarnings("unchecked")
        Collection<String> tagCol = (Collection<String>) saveObjectMap.get("tags");
        Set<String> tags = tagCol == null ? Set.of() : new LinkedHashSet<>(tagCol);
        return new McpServerInfo(mcpTransportType, serverName, description, createTimestamp, updateTimestamp,
                connectionAsJson, category, tags);
    }

    @Override
    public void onStart() {
        McpServerInfoService mcpServerInfoService = this.mcpServerInfoServiceProvider.getObject();
        mcpServerInfoService.loadAll(() -> this.mcpServerInfos.forEach(
                mcpServerInfo -> mcpServerInfoService.updateMcpServerInfo(mcpServerInfo.mcpTransportType(),
                        mcpServerInfo.serverName(), mcpServerInfo)));
    }

}

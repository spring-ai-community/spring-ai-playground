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
package org.springaicommunity.playground.service.oauth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springaicommunity.playground.service.secret.SecretEncryptor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class McpOAuthAutomaticClientStore {

    private static final Logger logger = LoggerFactory.getLogger(McpOAuthAutomaticClientStore.class);

    private final EncryptedFileDirectory clientFiles;
    private final ObjectMapper objectMapper = JsonMapper.builder().build();
    private final ConcurrentHashMap<String, McpOAuthAutomaticClient> cache = new ConcurrentHashMap<>();

    public McpOAuthAutomaticClientStore(Path springAiPlaygroundHomeDir, SecretEncryptor encryptor)
            throws IOException {
        this.clientFiles = new EncryptedFileDirectory(springAiPlaygroundHomeDir.resolve("mcp").resolve("oauth-clients"),
                encryptor);
        this.clientFiles.readAll().forEach((registrationId, json) -> {
            try {
                this.cache.put(registrationId, this.objectMapper.readValue(json, McpOAuthAutomaticClient.class));
            } catch (Exception e) {
                logger.warn("Failed to load the registered OAuth client {}; it registers again on connect",
                        registrationId, e);
            }
        });
    }

    public Optional<McpOAuthAutomaticClient> find(String registrationId) {
        return Optional.ofNullable(this.cache.get(registrationId));
    }

    public void save(McpOAuthAutomaticClient client) {
        try {
            this.clientFiles.write(client.registrationId(), this.objectMapper.writeValueAsString(client));
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to save the registered OAuth client for "
                    + client.registrationId(), e);
        }
        this.cache.put(client.registrationId(), client);
    }

    public void remove(String registrationId) {
        this.cache.remove(registrationId);
        try {
            this.clientFiles.delete(registrationId);
        } catch (IOException e) {
            logger.error("Failed to delete the registered OAuth client: registrationId={}", registrationId, e);
        }
    }
}

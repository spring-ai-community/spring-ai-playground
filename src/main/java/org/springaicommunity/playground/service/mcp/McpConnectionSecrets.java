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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springaicommunity.playground.service.PersistenceServiceInterface;
import org.springaicommunity.playground.service.secret.SecretEncryptor;
import org.springaicommunity.playground.service.secret.SecretValues;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;

final class McpConnectionSecrets {

    private static final Logger logger = LoggerFactory.getLogger(McpConnectionSecrets.class);
    static final String HEADERS_FIELD = "headers";
    static final String ENV_FIELD = "env";

    private McpConnectionSecrets() {}

    static String seal(String connectionAsJson, SecretEncryptor encryptor) {
        return seal(connectionAsJson, encryptor, new HashMap<>());
    }

    static String seal(String connectionAsJson, SecretEncryptor encryptor, Map<String, String> unreadable) {
        return rewrite(connectionAsJson, (field, name, value) -> {
            String key = keyOf(field, name);
            String kept = unreadable.get(key);
            if (kept != null) {
                if (value.isEmpty()) return kept;
                unreadable.remove(key);
            }
            return secret(field, name, value) ? encryptor.seal(value) : value;
        });
    }

    static String unseal(String connectionAsJson, SecretEncryptor encryptor, String serverName) {
        return unseal(connectionAsJson, encryptor, serverName, new HashMap<>());
    }

    static String unseal(String connectionAsJson, SecretEncryptor encryptor, String serverName,
            Map<String, String> unreadable) {
        return rewrite(connectionAsJson, (field, name, value) -> {
            if (!SecretEncryptor.sealed(value)) return value;
            try {
                return encryptor.unseal(value);
            } catch (RuntimeException e) {
                logger.warn("Cannot decrypt {} '{}' of MCP server '{}'; it was saved on another machine or home. "
                        + "Enter it again.", field, name, serverName);
                unreadable.put(keyOf(field, name), value);
                return "";
            }
        });
    }

    private static String keyOf(String field, String name) {
        return field + "/" + name;
    }

    private static boolean secret(String field, String name, String value) {
        BiPredicate<String, String> rule = HEADERS_FIELD.equals(field) ? SecretValues::literalSecretHeader
                : SecretValues::literalSecretVariable;
        return rule.test(name, value);
    }

    @FunctionalInterface
    private interface ValueRewriter {
        String rewrite(String field, String name, String value);
    }

    private static String rewrite(String connectionAsJson, ValueRewriter rewriter) {
        if (connectionAsJson == null || connectionAsJson.isBlank()) return connectionAsJson;
        JsonNode root;
        try {
            root = PersistenceServiceInterface.OBJECT_MAPPER.readTree(connectionAsJson);
        } catch (JacksonException e) {
            return connectionAsJson;
        }
        if (!(root instanceof ObjectNode connection)) return connectionAsJson;
        boolean changed = false;
        for (String field : new String[] { HEADERS_FIELD, ENV_FIELD }) {
            if (!(connection.get(field) instanceof ObjectNode values)) continue;
            for (String name : List.copyOf(values.propertyNames())) {
                JsonNode node = values.get(name);
                if (node == null || !node.isString()) continue;
                String original = node.asString();
                String rewritten = rewriter.rewrite(field, name, original);
                if (!original.equals(rewritten)) {
                    values.put(name, rewritten);
                    changed = true;
                }
            }
        }
        return changed ? PersistenceServiceInterface.OBJECT_MAPPER.writeValueAsString(connection) : connectionAsJson;
    }
}

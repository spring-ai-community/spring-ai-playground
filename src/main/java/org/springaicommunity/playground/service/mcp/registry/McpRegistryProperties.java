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

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "spring.ai.playground.mcp-registry")
public record McpRegistryProperties(Boolean enabled, String url) {

    public static final String ENABLED_PROPERTY = "spring.ai.playground.mcp-registry.enabled";
    public static final String OFFICIAL_URL = "https://registry.modelcontextprotocol.io/v0.1/servers";

    public boolean searchEnabled() {
        return this.enabled == null || this.enabled;
    }

    public String baseUrl() {
        String configured = this.url == null || this.url.isBlank() ? OFFICIAL_URL : this.url.trim();
        return configured.replaceAll("/+$", "");
    }

    public boolean official() {
        return OFFICIAL_URL.equals(baseUrl());
    }
}

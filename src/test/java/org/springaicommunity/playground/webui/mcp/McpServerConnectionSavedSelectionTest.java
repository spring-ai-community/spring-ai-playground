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
package org.springaicommunity.playground.webui.mcp;

import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.client.McpTransportType;
import org.springaicommunity.playground.webui.mcp.McpServerConnectionView.SavedSelection;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class McpServerConnectionSavedSelectionTest {

    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    @Test
    void theBrowserKeepsOnlyTheServerNameAndTransport() {
        McpServerInfo info = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "mail-desk", "", 0L, 0L,
                "{\"url\":\"https://mail.example\",\"headers\":{\"Authorization\":\"Bearer secret-token\"}}");

        String stored = this.objectMapper.writeValueAsString(SavedSelection.of(info));

        assertThat(stored).contains("mail-desk").contains("STREAMABLE_HTTP")
                .doesNotContain("secret-token").doesNotContain("connectionAsJson");
    }

    @Test
    void aSelectionSavedByAnOlderVersionStillLoads() {
        String older = "{\"mcpTransportType\":\"STDIO\",\"serverName\":\"files\",\"description\":\"\","
                + "\"connectionAsJson\":\"{\\\"command\\\":\\\"npx\\\"}\"}";

        SavedSelection loaded = this.objectMapper.readValue(older, SavedSelection.class);

        assertThat(loaded).isEqualTo(new SavedSelection(McpTransportType.STDIO, "files"));
    }
}

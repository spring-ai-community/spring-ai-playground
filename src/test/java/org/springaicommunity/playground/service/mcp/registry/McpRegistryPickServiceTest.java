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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.McpServerInfoService;
import org.springaicommunity.playground.service.mcp.catalog.McpCatalogService;
import org.springaicommunity.playground.service.mcp.client.McpTransportType;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryPickService.Placement;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class McpRegistryPickServiceTest {

    @TempDir
    Path home;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final McpCatalogService catalogService = new McpCatalogService(this.objectMapper);
    private final McpServerInfoService serverInfoService = mock(McpServerInfoService.class);
    private final Map<String, McpServerInfo> installed = new HashMap<>();

    @BeforeEach
    void installedServers() {
        when(this.serverInfoService.findByServerName(anyString()))
                .thenAnswer(call -> Optional.ofNullable(this.installed.get(call.<String>getArgument(0))));
        when(this.serverInfoService.read()).thenAnswer(call -> List.copyOf(this.installed.values()));
        when(this.serverInfoService.findBySameConnection(any())).thenCallRealMethod();
    }

    @Test
    void aPickedServerStaysInactiveAcrossARestart() {
        McpRegistryPickService picks = newService();

        McpRegistryPickService.PickResult result = picks.add(draft("weather", "https://eu.mcp.acme.com/mcp"));

        assertThat(result.placement()).isEqualTo(Placement.PICKED);
        assertThat(newService().pending()).extracting(McpServerInfo::serverName).containsExactly("weather");
    }

    @Test
    void theSameAddressIsKeptOnceAndAnotherAddressGetsItsOwnName() {
        McpRegistryPickService picks = newService();

        picks.add(draft("weather", "https://eu.mcp.acme.com/mcp"));
        picks.add(draft("weather", "https://eu.mcp.acme.com/mcp"));
        McpServerInfo other = picks.add(draft("weather", "https://us.mcp.acme.com/mcp")).server();

        assertThat(other.serverName()).isEqualTo("weather-2");
        assertThat(picks.pending()).extracting(McpServerInfo::serverName).containsExactly("weather", "weather-2");
    }

    @Test
    void aSavedServerLeavesTheInactiveListAndRemoveForgetsAPick() {
        McpRegistryPickService picks = newService();
        McpServerInfo weather = picks.add(draft("weather", "https://eu.mcp.acme.com/mcp")).server();
        picks.add(draft("files", "https://files.example/mcp"));

        this.installed.put("weather", weather);
        assertThat(picks.pending()).extracting(McpServerInfo::serverName).containsExactly("files");

        assertThat(picks.remove("files")).isTrue();
        assertThat(newService().pending()).isEmpty();
    }

    @Test
    void anActiveOrCatalogServerIsNotAddedAgain() {
        McpRegistryPickService picks = newService();
        McpServerInfo active = draft("weather", "https://eu.mcp.acme.com/mcp");
        this.installed.put("weather", active);

        assertThat(picks.add(draft("weather", "https://other.example/mcp")).placement()).isEqualTo(Placement.ACTIVE);
        assertThat(picks.add(draft("Notion", "https://mcp.notion.com/mcp")).placement())
                .isEqualTo(Placement.INACTIVE_CATALOG);
        assertThat(picks.pending()).isEmpty();
    }

    @Test
    void anEntryAlreadyActiveUnderAnotherNameIsNamedInsteadOfAddedAgain() {
        McpRegistryPickService picks = newService();
        McpServerInfo renamed = draft("qa-renamed-weather", "https://eu.mcp.acme.com/mcp/");
        this.installed.put("qa-renamed-weather", renamed);

        McpRegistryPickService.PickResult result = picks.add(draft("connect-weather", "https://EU.mcp.acme.com/mcp"));

        assertThat(result.placement()).isEqualTo(Placement.ACTIVE);
        assertThat(result.server().serverName()).isEqualTo("qa-renamed-weather");
        assertThat(picks.add(draft("connect-weather", "https://us.mcp.acme.com/mcp")).placement())
                .isEqualTo(Placement.PICKED);
    }

    @Test
    void aPickThatCannotBeSavedIsReportedAndNotKept() throws Exception {
        Path blocked = this.home.resolve("mcp").resolve("registry-picks.json");
        Files.createDirectories(blocked);
        Files.writeString(blocked.resolve("keep"), "x");
        McpRegistryPickService picks = newService();

        assertThatThrownBy(() -> picks.add(draft("weather", "https://eu.mcp.acme.com/mcp")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("weather");
        assertThat(picks.pending()).isEmpty();
    }

    private McpRegistryPickService newService() {
        return new McpRegistryPickService(this.home, this.objectMapper, this.serverInfoService, this.catalogService);
    }

    private static McpServerInfo draft(String name, String url) {
        return new McpServerInfo(McpTransportType.STREAMABLE_HTTP, name, "From the MCP Registry: " + name, 1L, 1L,
                "{\"url\":\"" + url + "\"}", McpServerInfo.DEFAULT_CATEGORY, Set.of(McpRegistryService.REGISTRY_TAG));
    }
}

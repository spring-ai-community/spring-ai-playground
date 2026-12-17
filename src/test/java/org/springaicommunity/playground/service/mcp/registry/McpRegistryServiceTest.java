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

import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.McpServerInfoService;
import org.springaicommunity.playground.service.mcp.catalog.McpCatalogService;
import org.springaicommunity.playground.service.mcp.client.McpTransportType;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryService.RegistryCard;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class McpRegistryServiceTest {

    private final McpCatalogService catalogService = new McpCatalogService(new ObjectMapper());
    private final McpServerInfoService serverInfoService = mock(McpServerInfoService.class);
    private final McpRegistryPickService pickService = mock(McpRegistryPickService.class);
    private final McpRegistryService service = new McpRegistryService(McpRegistryFixtures.searchClient(),
            new McpRegistryProperties(null, null), this.catalogService, this.serverInfoService, this.pickService);

    @Test
    void searchShowsCatalogServersFirstAndEachAddressOnce() {
        when(this.serverInfoService.findByServerName(anyString())).thenReturn(Optional.empty());

        List<RegistryCard> cards = this.service.search("notion");

        assertThat(cards).extracting(card -> card.server().name()).startsWith("com.notion/mcp")
                .contains("com.acme/weather", "io.github.someone/notion", "io.github.tools/files")
                .doesNotContain("com.acme/weather-mirror", "com.empty/nothing", "com.old/gone");
        assertThat(cards.getFirst().catalogId()).contains("Notion");
    }

    @Test
    void aServerThatOnlySharesACatalogNameIsNotTakenForTheCatalogEntry() {
        when(this.serverInfoService.findByServerName(anyString())).thenReturn(Optional.empty());
        RegistryCard impostor = card("io.github.someone/notion");

        McpServerInfo draft = this.service.draft(impostor.server(), impostor.supportedOptions().getFirst());

        assertThat(impostor.catalogId()).isEmpty();
        assertThat(impostor.servedByPublisher()).isFalse();
        assertThat(draft.serverName()).isEqualTo("someone-notion");
        assertThat(this.catalogService.findByConnection(draft)).isEmpty();
    }

    @Test
    void aCatalogServerFoundInTheRegistryIsAddedWithTheCatalogSettings() {
        RegistryCard notion = card("com.notion/mcp");

        McpServerInfo draft = this.service.draft(notion.server(), notion.supportedOptions().getFirst());

        assertThat(draft.serverName()).isEqualTo("Notion");
        assertThat(draft.category()).isEqualTo(this.catalogService.findById("Notion").orElseThrow().category());
        assertThat(draft.tags()).doesNotContain(McpRegistryService.REGISTRY_TAG);
    }

    @Test
    void aServerOnACatalogHostButAtAnotherAddressKeepsItsOwnAddress() {
        when(this.serverInfoService.findByServerName(anyString())).thenReturn(Optional.empty());

        assertKeepsItsAddress("com.microsoft/workiq-admintools", "Outlook-Mail",
                "https://agent365.svc.cloud.microsoft/agents/tenants/{tenant_id}/servers/mcp_AdminTools",
                "/servers/mcp_AdminTools");
        assertKeepsItsAddress("app.linear/linear", "Linear", "https://mcp.linear.app/mcp/readonly", "/mcp/readonly");
        assertKeepsItsAddress("com.acme/linear", "Linear", "https://mcp.linear.app/mcp?mode=readonly",
                "mode=readonly");
    }

    @Test
    void serversSharingAHostAreMatchedToTheCatalogEntryAtTheirOwnAddress() {
        RegistryCard calendar = remoteCard("com.microsoft/workiq-calendartools",
                "https://agent365.svc.cloud.microsoft/agents/tenants/{tenant_id}/servers/mcp_CalendarTools");

        assertThat(calendar.catalogId()).contains("Outlook-Calendar");
        assertThat(this.service.draft(calendar.server(), calendar.supportedOptions().getFirst()).serverName())
                .isEqualTo("Outlook-Calendar");
    }

    @Test
    void aPublisherServingFromItsOwnDomainIsMarked() {
        assertThat(card("com.acme/weather").servedByPublisher()).isTrue();
        assertThat(card("io.github.tools/files").servedByPublisher()).isFalse();
    }

    @Test
    void aDraftCarriesItsRegistryOriginAndAFreeName() {
        when(this.serverInfoService.findByServerName("files")).thenReturn(Optional.of(
                new McpServerInfo(McpTransportType.STDIO, "files", "", 0L, 0L, "{}")));
        when(this.serverInfoService.findByServerName("files-2")).thenReturn(Optional.empty());
        RegistryCard files = card("io.github.tools/files");

        McpServerInfo draft = this.service.draft(files.server(), files.supportedOptions().getFirst());

        assertThat(draft.serverName()).isEqualTo("files-2");
        assertThat(draft.mcpTransportType()).isEqualTo(McpTransportType.STDIO);
        assertThat(draft.tags()).containsExactly(McpRegistryService.REGISTRY_TAG);
        assertThat(draft.category()).isEqualTo(McpServerInfo.DEFAULT_CATEGORY);
        assertThat(draft.description()).startsWith("From the MCP Registry: io.github.tools/files 3.2.1")
                .contains("File tools");
        assertThat(McpServerInfoService.serverNameError(draft.serverName())).isEmpty();
    }

    @Test
    void anUnsupportedPackageCannotBeDrafted() {
        RegistryCard files = card("io.github.tools/files");

        assertThat(files.supportedOptions()).hasSize(3);
        assertThatThrownBy(() -> this.service.draft(files.server(), files.options().get(3)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("mcpb");
    }

    private void assertKeepsItsAddress(String registryName, String catalogName, String url, String kept) {
        RegistryCard card = remoteCard(registryName, url);
        McpServerInfo draft = this.service.draft(card.server(), card.supportedOptions().getFirst());

        assertThat(card.catalogId()).as(registryName).isEmpty();
        assertThat(draft.serverName()).isNotEqualTo(catalogName);
        assertThat(draft.connectionAsJson()).contains(kept);
        assertThat(draft.tags()).containsExactly(McpRegistryService.REGISTRY_TAG);
    }

    private RegistryCard remoteCard(String registryName, String url) {
        String body = """
                {"servers":[{"server":{"name":"%s","description":"","version":"1.0.0",
                  "remotes":[{"type":"streamable-http","url":"%s",
                    "variables":{"tenant_id":{"isRequired":true}}}]}}]}""".formatted(registryName, url);
        return this.service.cardOf(McpRegistryFixtures.client(new ArrayList<>(),
                uri -> new McpRegistryClient.Response(200, body)).search("any query").getFirst());
    }

    private RegistryCard card(String registryName) {
        return this.service.cardOf(McpRegistryFixtures.server(registryName));
    }

    @Test
    void theServiceTellsWhetherSearchIsOnAndWhetherTheOfficialRegistryIsUsed() {
        McpRegistryService internal = new McpRegistryService(McpRegistryFixtures.searchClient(),
                new McpRegistryProperties(false, "https://registry.internal.example/servers"), this.catalogService,
                this.serverInfoService, this.pickService);

        assertThat(this.service.enabled()).isTrue();
        assertThat(this.service.official()).isTrue();
        assertThat(internal.enabled()).isFalse();
        assertThat(internal.official()).isFalse();
    }

    @Test
    void oneServerIsFoundByItsRegistryNameAsACard() {
        McpRegistryClient client = McpRegistryFixtures.client(new ArrayList<>(),
                uri -> uri.toString().contains("missing") ? new McpRegistryClient.Response(404, "")
                        : new McpRegistryClient.Response(200, """
                                {"server":{"name":"com.acme/weather","description":"d","version":"1.0.0",
                                  "remotes":[{"type":"streamable-http","url":"https://mcp.acme.com/mcp"}]}}"""));
        McpRegistryService finding = new McpRegistryService(client, new McpRegistryProperties(null, null),
                this.catalogService, this.serverInfoService, this.pickService);

        assertThat(finding.find("com.acme/weather")).get().satisfies(card -> {
            assertThat(card.supportedOptions()).hasSize(1);
            assertThat(card.servedByPublisher()).isTrue();
        });
        assertThat(finding.find("com.acme/missing")).isEmpty();
    }

    @Test
    void aLongDescriptionIsCutAndAnEmptyOneLeavesOnlyTheOrigin() {
        McpRegistryServer wordy = new McpRegistryServer("com.acme/wordy", null,
                "w".repeat(McpRegistryService.MAX_DESCRIPTION_LENGTH + 50), "2.0.0", List.of(), List.of());
        McpRegistryServer silent = new McpRegistryServer("com.acme/silent", null, "  ", null, List.of(), List.of());

        assertThat(McpRegistryService.descriptionOf(wordy)).isEqualTo("From the MCP Registry: com.acme/wordy 2.0.0\n"
                + "w".repeat(McpRegistryService.MAX_DESCRIPTION_LENGTH) + "...");
        assertThat(McpRegistryService.descriptionOf(silent)).isEqualTo("From the MCP Registry: com.acme/silent");
    }

    @Test
    void aHostBelongsToAPublisherOnlyWhenTheNamespaceIsItsOwnDomain() {
        RegistryCard ownDomain = remoteCard("com.acme/desk", "https://mcp.acme.com/mcp");
        RegistryCard apex = remoteCard("com.acme/desk", "https://ACME.com/mcp");
        RegistryCard lookAlike = remoteCard("com.acme/desk", "https://notacme.com/mcp");
        RegistryCard singleLabel = remoteCard("acme/desk", "https://acme/mcp");
        RegistryCard withoutNamespace = remoteCard("desk", "https://desk.example/mcp");
        RegistryCard hostBehindAVariable = remoteCard("com.acme/desk", "https://{tenant_id}.acme.com/mcp");

        assertThat(ownDomain.servedByPublisher()).isTrue();
        assertThat(apex.servedByPublisher()).isTrue();
        assertThat(lookAlike.servedByPublisher()).isFalse();
        assertThat(singleLabel.servedByPublisher()).isFalse();
        assertThat(withoutNamespace.servedByPublisher()).isFalse();
        assertThat(hostBehindAVariable.servedByPublisher()).isFalse();
    }

    @Test
    void aNameWithNothingUsableFallsBackAndACatalogNameIsPrefixedWithItsOwner() {
        when(this.serverInfoService.findByServerName(anyString())).thenReturn(Optional.empty());
        McpRegistryServer unnamed = new McpRegistryServer("com.acme/***", null, "", null, List.of(), List.of());
        McpRegistryServer borrowsACatalogName = new McpRegistryServer("io.github.someone/linear", null, "", null,
                List.of(), List.of());

        assertThat(this.service.freeNameFor(unnamed)).isEqualTo("mcp-server");
        assertThat(this.service.freeNameFor(borrowsACatalogName)).isEqualTo("someone-linear");
    }

    @Test
    void aNameAlreadyWaitingInInactiveGetsThePublisherInFront() {
        when(this.serverInfoService.findByServerName(anyString())).thenReturn(Optional.empty());
        when(this.pickService.isPending("weather")).thenReturn(true);

        assertThat(this.service.freeNameFor(card("com.acme/weather").server())).isEqualTo("acme-weather");
    }

    @Test
    void thePublisherInFrontIsTheOrganizationNotASubdomain() {
        when(this.serverInfoService.findByServerName(anyString())).thenReturn(Optional.empty());
        when(this.pickService.isPending("weather")).thenReturn(true);

        assertThat(this.service.freeNameFor(new McpRegistryServer("ai.sidetrip.connect/weather", null, "", null,
                List.of(), List.of()))).isEqualTo("sidetrip-weather");
        assertThat(this.service.freeNameFor(new McpRegistryServer("io.github.alice/weather", null, "", null,
                List.of(), List.of()))).isEqualTo("alice-weather");
    }

    @Test
    void thePublisherSkipsTopAndSecondLevelLabels() {
        assertThat(McpRegistryService.publisherOf("ai.sidetrip.connect")).isEqualTo("sidetrip");
        assertThat(McpRegistryService.publisherOf("com.example.foo")).isEqualTo("example");
        assertThat(McpRegistryService.publisherOf("com.acme")).isEqualTo("acme");
        assertThat(McpRegistryService.publisherOf("uk.co.acme.tools")).isEqualTo("acme");
        assertThat(McpRegistryService.publisherOf("io.github.alice")).isEqualTo("alice");
        assertThat(McpRegistryService.publisherOf("io.gitlab.bob")).isEqualTo("bob");
        assertThat(McpRegistryService.publisherOf("acme")).isEqualTo("acme");
    }

    @Test
    void anUnsupportedOptionIsRefusedWithASentenceAndNotTheReasonCode() {
        RegistryCard files = card("io.github.tools/files");

        assertThatThrownBy(() -> this.service.draft(files.server(), files.options().get(4)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Cannot connect to npm @tools/files-http: This package starts its own streamable-http "
                        + "server; run it yourself and add its address.");
    }
}

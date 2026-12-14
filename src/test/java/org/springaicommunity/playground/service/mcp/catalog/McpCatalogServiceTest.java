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
package org.springaicommunity.playground.service.mcp.catalog;

import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.client.McpStreamableEndpoint;
import org.springaicommunity.playground.service.mcp.client.McpTransportType;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class McpCatalogServiceTest {

    private final McpCatalogService service = new McpCatalogService(new ObjectMapper());

    @Test
    void catalogLoadsWithMinimumExpectedEntries() {
        List<McpCatalogEntry> all = service.getCatalog();
        assertThat(all).hasSizeGreaterThanOrEqualTo(40);
        // Spot-check a few high-signal Tier 1 vendors are present.
        assertThat(all).extracting(McpCatalogEntry::id)
                .contains("GitHub", "Notion", "Slack", "Tavily", "Kakao-PlayMCP", "Microsoft-Learn");
    }

    @Test
    void allEntriesCarryACategoryAndAtLeastOneTransport() {
        for (McpCatalogEntry e : service.getCatalog()) {
            assertThat(e.category()).as(e.id() + " category").isNotBlank();
            assertThat(e.transports()).as(e.id() + " transports").isNotEmpty();
            McpCatalogEntry.TransportSpec t = e.transports().get(0);
            assertThat(t.type()).as(e.id() + " transport type").isNotNull();
            assertThat(t.urlTemplate()).as(e.id() + " url").isNotBlank();
        }
    }

    @Test
    void tierSplitMatchesCatalogSeed() {
        assertThat(service.getByTier(1)).hasSize(19);
        assertThat(service.getByTier(2)).hasSize(42);
    }

    @Test
    void remoteEntriesUseStreamableHttpOnly() {
        assertThat(service.getCatalog())
                .flatExtracting(McpCatalogEntry::transports)
                .extracting(McpCatalogEntry.TransportSpec::type)
                .doesNotContain(McpTransportType.SSE);
    }

    @Test
    void everyStreamableEntryIsReachedAtItsOwnUrl() {
        service.getCatalog().forEach(entry -> entry.transports().stream()
                .filter(transport -> transport.type() == McpTransportType.STREAMABLE_HTTP)
                .forEach(transport -> {
                    String url = transport.urlTemplate().replaceAll("\\$\\{[A-Z0-9_]+}", "sample");
                    String expected = transport.endpoint() == null ? url : url + transport.endpoint();
                    assertThat(McpStreamableEndpoint.of(url, transport.endpoint()).resolved())
                            .as(entry.id())
                            .hasToString(expected);
                }));
    }

    @Test
    void instantiateProducesGhostWithCorrectCategoryAndTags() {
        McpCatalogEntry github = service.findById("GitHub").orElseThrow();
        McpServerInfo ghost = service.instantiate(github, null, Map.of());
        assertThat(ghost.serverName()).isEqualTo("GitHub");
        assertThat(ghost.category()).isEqualTo("DEV");
        assertThat(ghost.tags()).contains("global");
        assertThat(ghost.mcpTransportType()).isEqualTo(McpTransportType.STREAMABLE_HTTP);
        // Connection JSON contains the catalog URL and the unresolved env-var placeholder.
        assertThat(ghost.connectionAsJson()).contains("api.githubcopilot.com")
                .contains("${GITHUB_PERSONAL_ACCESS_TOKEN}");
    }

    @Test
    void instantiateSubstitutesUrlPlaceholders() {
        McpCatalogEntry outlookMail = service.findById("Outlook-Mail").orElseThrow();
        McpServerInfo ghost = service.instantiate(outlookMail, null,
                Map.of("MS_TENANT_ID", "contoso-tenant-uuid"));
        assertThat(ghost.connectionAsJson()).contains("contoso-tenant-uuid")
                .doesNotContain("{MS_TENANT_ID}");
    }

    @Test
    void stdioEntriesLoadOnlyForCurrentOs() {
        String name = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String expectedSuffix;
        if (name.contains("mac") || name.contains("darwin")) expectedSuffix = "-macOS";
        else if (name.contains("win")) expectedSuffix = "-Windows";
        else expectedSuffix = "-Linux";

        List<McpCatalogEntry> stdio = service.getCatalog().stream()
                .filter(entry -> entry.transports().stream()
                        .anyMatch(transport -> transport.type() == McpTransportType.STDIO))
                .toList();
        assertThat(stdio).as("stdio entries on " + name).hasSize(4);
        assertThat(stdio).extracting(McpCatalogEntry::id)
                .allSatisfy(id -> assertThat(id).endsWith(expectedSuffix));
        assertThat(stdio).extracting(McpCatalogEntry::displayName)
                .containsExactlyInAnyOrder("Git", "MCP Everything (Reference Test Server)", "Playwright",
                        "Brave Search");

        for (McpCatalogEntry entry : stdio) {
            assertThat(entry.description()).as(entry.id() + " description prefix")
                    .startsWith("[" + expectedSuffix.substring(1) + "]");
            assertThat(entry.description()).as(entry.id() + " description ends with Docs:")
                    .contains("\nDocs: ");
        }
    }

    @Test
    void substitutePlaceholdersHandlesUserValuesWithSpecialChars() {
        String result = McpCatalogService.substitutePlaceholders("https://x/{API_KEY}/y",
                Map.of("API_KEY", "abc$1\\def"));
        // Literal substitution — no regex interpretation of $ or backslash.
        assertThat(result).isEqualTo("https://x/abc$1\\def/y");
    }
    @Test
    void searchMatchesIdNameDescriptionAndTagsCaseInsensitively() {
        assertThat(service.search("github", null, null)).extracting(McpCatalogEntry::id).contains("GitHub");
        assertThat(service.search("  GITHUB ", null, null)).extracting(McpCatalogEntry::id).contains("GitHub");
        assertThat(service.search("no-such-server-anywhere", null, null)).isEmpty();
    }

    @Test
    void searchFiltersByCategoryAndTransport() {
        assertThat(service.search(null, "dev", null)).isNotEmpty()
                .allMatch(entry -> entry.category().equalsIgnoreCase("DEV"));
        assertThat(service.search(null, null, McpTransportType.STREAMABLE_HTTP)).isNotEmpty()
                .allMatch(entry -> entry.transports().stream()
                        .anyMatch(spec -> spec.type() == McpTransportType.STREAMABLE_HTTP));
        assertThat(service.search(null, null, null)).hasSameSizeAs(service.getCatalog());
    }

    @Test
    void aServerNamedLikeACatalogEntryButServedElsewhereIsNotThatEntry() {
        McpServerInfo impostor = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "Notion", "", 0L, 0L,
                "{\"url\":\"https://notion.proxy.example/mcp\"}");

        assertThat(service.findByServerName("Notion")).isPresent();
        assertThat(service.findByConnection(impostor)).isEmpty();
    }

    @Test
    void aServerOnACatalogHostIsThatEntryWhateverItIsCalled() {
        String notionUrl = service.findById("Notion").orElseThrow().transports().getFirst().urlTemplate();
        McpServerInfo renamed = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "team-notes", "", 0L, 0L,
                "{\"url\":\"" + notionUrl + "\"}");

        assertThat(service.findByConnection(renamed)).map(McpCatalogEntry::id).contains("Notion");
    }

    @Test
    void entriesSharingAHostAreToldApartByTheServerName() {
        McpCatalogEntry teams = service.findById("Microsoft-Teams").orElseThrow();
        McpServerInfo saved = service.instantiate(teams, null, Map.of("MS_TENANT_ID", "contoso"));

        assertThat(service.findByConnection(saved)).map(McpCatalogEntry::id).contains("Microsoft-Teams");
    }

    @Test
    void everyCatalogEntryIsRecognisedOnceItIsInstalled() {
        for (McpCatalogEntry entry : service.getCatalog()) {
            for (McpCatalogEntry.TransportSpec transport : entry.transports()) {
                McpServerInfo installed = service.instantiate(entry, transport, Map.of());

                assertThat(service.findByConnection(installed)).as(entry.id()).map(McpCatalogEntry::id)
                        .contains(entry.id());
            }
        }
    }

    @Test
    void anEntryWithItsOwnEndpointIsRecognisedByTheWholeAddress() {
        McpServerInfo installed = service.instantiate(service.findById("KOSIS").orElseThrow(), null, Map.of());
        McpServerInfo otherPath = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "KOSIS", "", 0L, 0L,
                "{\"url\":\"https://kosismcp2026.vercel.app\",\"endpoint\":\"/other\"}");

        assertThat(service.findByConnection(installed)).map(McpCatalogEntry::id).contains("KOSIS");
        assertThat(service.findByConnection(otherPath)).isEmpty();
    }

    @Test
    void anotherAddressOnACatalogHostIsNotThatEntry() {
        McpServerInfo customAgent = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "Microsoft-Teams", "", 0L,
                0L, "{\"url\":\"https://agent365.svc.cloud.microsoft/agents/tenants/contoso/servers/mcp_Custom\"}");
        McpServerInfo hiddenHost = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "Notion", "", 0L, 0L,
                "{\"url\":\"https://evil.example?${HOME}@mcp.notion.com/mcp\"}");

        assertThat(service.findByConnection(customAgent)).isEmpty();
        assertThat(service.findByConnection(hiddenHost)).isEmpty();
    }

    @Test
    void anEndpointCannotBorrowACatalogAddress() {
        McpServerInfo splitHost = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "Notion", "", 0L, 0L,
                "{\"url\":\"https://mcp.notion.co\",\"endpoint\":\"m/mcp\"}");
        McpServerInfo otherHost = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "Notion", "", 0L, 0L,
                "{\"url\":\"https://mcp.notion.com\",\"endpoint\":\"//evil.example/mcp\"}");
        McpServerInfo genuine = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "Notion", "", 0L, 0L,
                "{\"url\":\"https://mcp.notion.com\",\"endpoint\":\"/mcp\"}");
        McpServerInfo genuineBehindAnIgnoredPath = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "Notion", "",
                0L, 0L, "{\"url\":\"https://mcp.notion.com/ignored\",\"endpoint\":\"/mcp\"}");

        assertThat(service.findByConnection(splitHost)).isEmpty();
        assertThat(service.findByConnection(otherHost)).isEmpty();
        assertThat(service.findByConnection(genuine)).map(McpCatalogEntry::id).contains("Notion");
        assertThat(service.findByConnection(genuineBehindAnIgnoredPath)).map(McpCatalogEntry::id).contains("Notion");
    }

    @Test
    void aStdioServerIsACatalogEntryOnlyWhenItRunsTheSamePackage() {
        McpCatalogEntry git = service.findByServerName("Git").orElseThrow();
        McpServerInfo genuine = service.instantiate(git, null, Map.of());
        McpServerInfo impostor = new McpServerInfo(McpTransportType.STDIO, "Git", "", 0L, 0L,
                "{\"command\":\"npx\",\"args\":[\"-y\",\"not-the-git-server\"]}");

        assertThat(service.findByConnection(genuine)).map(McpCatalogEntry::id).contains(git.id());
        assertThat(service.findByConnection(impostor)).isEmpty();
    }

    @Test
    void aServerWithNoAddressMatchesNothing() {
        assertThat(service.findByConnection(new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "Notion", "", 0L,
                0L, "{}"))).isEmpty();
        assertThat(service.findByConnection(null)).isEmpty();
    }

}

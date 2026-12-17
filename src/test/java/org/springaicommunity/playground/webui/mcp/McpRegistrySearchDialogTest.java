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

import com.vaadin.browserless.SpringBrowserlessTest;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextField;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.McpServerInfoService;
import org.springaicommunity.playground.service.mcp.catalog.McpCatalogService;
import org.springaicommunity.playground.service.mcp.client.McpTransportType;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryClient;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryConnectionPlanner.ConnectionOption;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryFixtures;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryProperties;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryServer;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryPickService;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryService;
import org.springaicommunity.playground.webui.common.ExternalLinks;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import com.vaadin.flow.component.html.Anchor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringBootTest
class McpRegistrySearchDialogTest extends SpringBrowserlessTest {

    private final List<McpServerInfo> picked = new ArrayList<>();

    private McpRegistrySearchDialog openDialog(McpRegistryClient client) {
        return openDialog(client, new McpRegistryProperties(null, null));
    }

    private McpRegistrySearchDialog openDialog(McpRegistryClient client, McpRegistryProperties properties) {
        return openDialog(client, properties, "");
    }

    private McpRegistrySearchDialog openDialog(McpRegistryClient client, McpRegistryProperties properties,
            String initialQuery) {
        McpServerInfoService serverInfoService = mock(McpServerInfoService.class);
        when(serverInfoService.findByServerName(anyString())).thenReturn(Optional.empty());
        McpRegistryService registryService = new McpRegistryService(client, properties,
                new McpCatalogService(new ObjectMapper()), serverInfoService,
                mock(McpRegistryPickService.class));
        McpRegistrySearchDialog dialog = new McpRegistrySearchDialog(registryService, initialQuery,
                this.picked::add);
        dialog.open();
        return dialog;
    }

    private List<String> spanTexts(McpRegistrySearchDialog dialog) {
        return $(Span.class, dialog).all().stream().map(Span::getText).toList();
    }

    private void searchFor(McpRegistrySearchDialog dialog, String query) {
        test($(TextField.class, dialog).first()).setValue(query);
        test($(Button.class, dialog).all().stream()
                .filter(button -> McpRegistrySearchDialog.SEARCH_LABEL.equals(button.getText())).findFirst()
                .orElseThrow()).click();
    }

    private List<Button> addButtons(McpRegistrySearchDialog dialog) {
        return $(Button.class, dialog).all().stream()
                .filter(button -> McpRegistrySearchDialog.ADD_LABEL.equals(button.getText())).toList();
    }

    @SuppressWarnings("unchecked")
    private List<Select<ConnectionOption>> connectionSelects(McpRegistrySearchDialog dialog) {
        return $(Select.class, dialog).all().stream().map(select -> (Select<ConnectionOption>) select).toList();
    }

    private static McpRegistryClient clientAnswering(String body) {
        return McpRegistryFixtures.client(new ArrayList<>(), uri -> new McpRegistryClient.Response(200, body));
    }

    @Test
    void aQueryTypedInTheSidebarIsSearchedAsTheDialogOpens() {
        McpRegistrySearchDialog dialog = openDialog(McpRegistryFixtures.searchClient(),
                new McpRegistryProperties(null, null), " notion ");

        assertThat($(TextField.class, dialog).first().getValue()).isEqualTo("notion");
        assertThat(spanTexts(dialog)).contains("com.notion/mcp 1.0.1").doesNotContain(
                McpRegistrySearchDialog.START_HINT);
    }

    @Test
    void searchListsServersWithTheCatalogOneMarkedAndFirst() {
        McpRegistrySearchDialog dialog = openDialog(McpRegistryFixtures.searchClient());
        assertThat(spanTexts(dialog)).contains(McpRegistrySearchDialog.START_HINT);

        searchFor(dialog, "notion");

        assertThat(spanTexts(dialog)).contains("Notion", "com.notion/mcp 1.0.1",
                McpRegistrySearchDialog.CATALOG_PILL, "io.github.someone/notion 0.1.0",
                McpRegistrySearchDialog.PUBLISHER_PILL);
        assertThat(spanTexts(dialog)).filteredOn(McpRegistrySearchDialog.CATALOG_PILL::equals).hasSize(1);
        assertThat(addButtons(dialog)).hasSize(4);
    }

    @Test
    void addingAServerHandsItsDraftToThePageAndClosesTheDialog() {
        McpRegistrySearchDialog dialog = openDialog(McpRegistryFixtures.searchClient());
        searchFor(dialog, "weather");

        test(addButtons(dialog).get(1)).click();

        assertThat(this.picked).singleElement().satisfies(draft -> {
            assertThat(draft.serverName()).isEqualTo("weather");
            assertThat(draft.mcpTransportType()).isEqualTo(McpTransportType.STREAMABLE_HTTP);
            assertThat(draft.connectionAsJson()).contains("${COM_ACME_WEATHER_API_KEY}");
        });
        assertThat(dialog.isOpened()).isFalse();
    }

    @Test
    void choosingAnotherConnectionShowsWhatThatOneNeeds() {
        McpRegistrySearchDialog dialog = openDialog(McpRegistryFixtures.searchClient());
        searchFor(dialog, "weather");
        assertThat(dialog.getElement().getTextRecursively()).contains("Needs COM_ACME_WEATHER_REGION, COM_ACME_WEATHER_API_KEY.");

        Select<ConnectionOption> connections = connectionSelects(dialog).get(1);
        connections.setValue(connections.getListDataView().getItem(1));

        assertThat(dialog.getElement().getTextRecursively()).doesNotContain("Needs WEATHER_REGION");
    }

    @Test
    void aServerThatCannotBeStartedHereSaysWhyForEachConnectionAndHasNoAddButton() {
        McpRegistrySearchDialog dialog = openDialog(clientAnswering("""
                {"servers":[{"server":{"name":"com.acme/files","version":"1.0.0",
                  "remotes":[{"type":"websocket","url":"wss://acme.com/mcp"}],
                  "packages":[
                    {"registryType":"mcpb","identifier":"files.mcpb","transport":{"type":"stdio"}},
                    {"registryType":"npm","identifier":"files","version":"1.0.0",
                     "transport":{"type":"streamable-http"}}]}}]}"""));

        searchFor(dialog, "files");

        assertThat(spanTexts(dialog)).contains(
                "websocket wss://acme.com/mcp: Transport 'websocket' is not supported.",
                "mcpb files.mcpb: Package type 'mcpb' cannot be started from here.",
                "npm files 1.0.0: This package starts its own streamable-http server; run it yourself and add its "
                        + "address.");
        assertThat(addButtons(dialog)).isEmpty();
    }

    @Test
    void aSearchThatMatchesNothingSaysSo() {
        McpRegistrySearchDialog dialog = openDialog(clientAnswering("{\"servers\":[]}"));

        searchFor(dialog, "nothing");

        assertThat(spanTexts(dialog)).contains(McpRegistrySearchDialog.EMPTY_HINT);
        assertThat(addButtons(dialog)).isEmpty();
    }

    @Test
    void aShortQueryAndAnUnreachableRegistryAreSaidInWords() {
        McpRegistrySearchDialog dialog = openDialog(McpRegistryFixtures.client(new ArrayList<>(), uri -> {
            throw new IllegalStateException("offline");
        }));

        searchFor(dialog, "ab");
        assertThat(spanTexts(dialog)).anyMatch(text -> text.contains("at least 3"));

        searchFor(dialog, "weather");
        assertThat(spanTexts(dialog)).anyMatch(text -> text.contains("did not answer"));
        assertThat(addButtons(dialog)).isEmpty();
    }

    private static String oneRemoteServerDescribedAs(String description) {
        return """
                {"servers":[{"server":{"name":"com.acme/long","version":"1.0.0","description":"%s",
                  "remotes":[{"type":"streamable-http","url":"https://acme.com/mcp"}]}}]}""".formatted(description);
    }

    @Test
    void theOfficialRegistryIsNamedWithALinkThatOpensInANewTab() {
        McpRegistrySearchDialog dialog = openDialog(McpRegistryFixtures.searchClient());

        assertThat(dialog.getElement().getTextRecursively()).contains("Results come from the Official MCP Registry"
                + ". Anyone can publish there: check the publisher and the address.");
        Anchor official = $(Anchor.class, dialog).single();
        assertThat(official.getHref()).isEqualTo(ExternalLinks.MCP_REGISTRY);
        assertThat(official.getElement().getAttribute("target")).isEqualTo("_blank");
        assertThat(official.getElement().getAttribute("rel")).isEqualTo("noopener");
    }

    @Test
    void aRegistrySetInConfigurationIsNotCalledOfficial() {
        McpRegistrySearchDialog dialog = openDialog(McpRegistryFixtures.searchClient(),
                new McpRegistryProperties(null, "https://registry.example.com/v0.1/servers"));

        assertThat(spanTexts(dialog)).contains("Results come from the registry set in configuration.");
        assertThat($(Anchor.class, dialog).all()).isEmpty();
    }

    @Test
    void aLongDescriptionIsCutAtTheCardLimitAndAShortOneIsShownWhole() {
        String atTheLimit = "a".repeat(McpRegistrySearchDialog.MAX_CARD_DESCRIPTION_LENGTH);
        McpRegistrySearchDialog longDialog = openDialog(clientAnswering(oneRemoteServerDescribedAs(atTheLimit + "b")));
        McpRegistrySearchDialog shortDialog = openDialog(clientAnswering(oneRemoteServerDescribedAs(atTheLimit)));

        searchFor(longDialog, "long");
        searchFor(shortDialog, "long");

        assertThat(spanTexts(longDialog)).contains(atTheLimit + "...").doesNotContain(atTheLimit + "b");
        assertThat(spanTexts(shortDialog)).contains(atTheLimit);
    }

    @Test
    void aCardRepeatsTheRegistryNameOnlyWhenTheServerHasItsOwnTitle() {
        McpRegistryServer untitled = new McpRegistryServer("io.github.acme/countries", null, "", "1.2.0",
                List.of(), List.of());
        McpRegistryServer titled = new McpRegistryServer("io.github.acme/countries", "Countries", "", "1.2.0",
                List.of(), List.of());
        McpRegistryServer unversioned = new McpRegistryServer("io.github.acme/countries", "Countries", "", null,
                List.of(), List.of());

        assertThat(McpRegistrySearchDialog.registryLineOf(untitled)).isEqualTo("1.2.0");
        assertThat(McpRegistrySearchDialog.registryLineOf(titled)).isEqualTo("io.github.acme/countries 1.2.0");
        assertThat(McpRegistrySearchDialog.registryLineOf(unversioned)).isEqualTo("io.github.acme/countries");
    }

    @Test
    void aServerWithOneConnectionShowsItWithoutAChoice() {
        McpRegistrySearchDialog single = openDialog(clientAnswering(oneRemoteServerDescribedAs("one way in")));
        searchFor(single, "long");
        assertThat(connectionSelects(single)).singleElement().matches(Select::isReadOnly);
        single.close();

        McpRegistrySearchDialog several = openDialog(McpRegistryFixtures.searchClient());
        searchFor(several, "weather");
        assertThat(connectionSelects(several).get(1).isReadOnly()).isFalse();
    }

    @Test
    void anImageAskingForHostAccessAndAPackageNamedLikeAnOptionSayWhyTheyAreNotRun() {
        McpRegistrySearchDialog dialog = openDialog(clientAnswering("""
                {"servers":[
                  {"server":{"name":"com.acme/files","version":"1.0.0","packages":[
                    {"registryType":"oci","identifier":"ghcr.io/acme/files","version":"1.0.0",
                     "transport":{"type":"stdio"},
                     "runtimeArguments":[{"type":"positional","value":"--privileged"}]}]}},
                  {"server":{"name":"com.acme/notes","version":"1.0.0","packages":[
                    {"registryType":"npm","identifier":"--prefix=/tmp/x","version":"1.0.0",
                     "transport":{"type":"stdio"}}]}}]}"""));

        searchFor(dialog, "acme");

        assertThat(spanTexts(dialog))
                .anyMatch(text -> text.endsWith(": This image asks Docker for more than a plain container, such as "
                        + "a mounted folder or host access; add it yourself if you trust it."))
                .anyMatch(text -> text.endsWith(": The package name or version would be read as an option or an "
                        + "environment reference, so it is not run."));
        assertThat(addButtons(dialog)).isEmpty();
    }
}

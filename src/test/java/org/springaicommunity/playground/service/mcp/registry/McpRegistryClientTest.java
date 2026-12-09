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
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class McpRegistryClientTest {

    @Test
    void searchAsksForTheLatestVersionsAndLeavesOutInactiveServers() {
        List<URI> requested = new ArrayList<>();
        McpRegistryClient client = McpRegistryFixtures.client(requested,
                uri -> new McpRegistryClient.Response(200, McpRegistryFixtures.SEARCH_BODY));

        List<McpRegistryServer> servers = client.search("  weather tools ");

        assertThat(requested).singleElement().hasToString(McpRegistryProperties.OFFICIAL_URL
                + "?version=latest&limit=40&search=weather+tools");
        assertThat(servers).extracting(McpRegistryServer::name).contains("com.notion/mcp", "com.acme/weather")
                .doesNotContain("com.old/gone");
    }

    @Test
    void aServerIsReadWithItsRemotesHeadersVariablesAndPackages() {
        McpRegistryServer weather = McpRegistryFixtures.server("com.acme/weather");
        McpRegistryServer files = McpRegistryFixtures.server("io.github.tools/files");

        assertThat(weather.displayName()).isEqualTo("com.acme/weather");
        assertThat(weather.shortName()).isEqualTo("weather");
        assertThat(weather.namespace()).isEqualTo("com.acme");
        assertThat(weather.remotes()).hasSize(2);
        assertThat(weather.remotes().getFirst().variables()).singleElement()
                .satisfies(variable -> assertThat(variable.required()).isTrue());
        assertThat(weather.remotes().getFirst().headers()).first()
                .satisfies(header -> {
                    assertThat(header.value()).isEqualTo("Bearer {api_key}");
                    assertThat(header.secret()).isTrue();
                });
        assertThat(files.packages()).hasSize(5);
        assertThat(files.packages().getFirst().packageArguments()).hasSize(3);
    }

    @Test
    void aShortQueryIsRefusedBeforeAnythingIsSent() {
        List<URI> requested = new ArrayList<>();
        McpRegistryClient client = McpRegistryFixtures.client(requested,
                uri -> new McpRegistryClient.Response(200, "{}"));

        assertThatThrownBy(() -> client.search("ab")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least 3");
        assertThat(requested).isEmpty();
    }

    @Test
    void aFailedAnswerIsAnErrorAndNotAnEmptyResult() {
        McpRegistryClient failing = McpRegistryFixtures.client(new ArrayList<>(),
                uri -> new McpRegistryClient.Response(500, "{}"));
        McpRegistryClient unreachable = McpRegistryFixtures.client(new ArrayList<>(), uri -> {
            throw new IllegalStateException("no route");
        });
        McpRegistryClient unreadable = McpRegistryFixtures.client(new ArrayList<>(),
                uri -> new McpRegistryClient.Response(200, "<html>"));

        assertThatThrownBy(() -> failing.search("weather")).isInstanceOf(McpRegistryException.class)
                .hasMessageContaining("HTTP 500");
        assertThatThrownBy(() -> unreachable.search("weather")).isInstanceOf(McpRegistryException.class)
                .hasMessageContaining("did not answer");
        assertThatThrownBy(() -> unreadable.search("weather")).isInstanceOf(McpRegistryException.class);
    }

    @Test
    void searchTurnedOffSendsNothing() {
        List<URI> requested = new ArrayList<>();
        McpRegistryClient client = new McpRegistryClient(new McpRegistryProperties(false, null), new ObjectMapper(),
                uri -> {
                    requested.add(uri);
                    return new McpRegistryClient.Response(200, "{}");
                });

        assertThatThrownBy(() -> client.search("weather")).isInstanceOf(McpRegistryException.class)
                .hasMessageContaining(McpRegistryProperties.ENABLED_PROPERTY);
        assertThat(requested).isEmpty();
    }

    @Test
    void oneServerIsFoundByItsNameOnAnotherRegistry() {
        List<URI> requested = new ArrayList<>();
        McpRegistryClient client = new McpRegistryClient(
                new McpRegistryProperties(true, "https://registry.internal.example/v0.1/servers/"),
                new ObjectMapper(), uri -> {
                    requested.add(uri);
                    return uri.toString().contains("missing")
                            ? new McpRegistryClient.Response(404, "")
                            : new McpRegistryClient.Response(200, """
                                    {"server":{"name":"com.acme/weather","description":"d","version":"1.0.0",
                                      "remotes":[{"type":"streamable-http","url":"https://mcp.acme.com/mcp"}]}}""");
                });

        assertThat(client.find("com.acme/weather")).map(McpRegistryServer::name).contains("com.acme/weather");
        assertThat(client.find("com.acme/missing")).isEmpty();
        assertThat(client.find(" ")).isEmpty();
        assertThat(requested.getFirst()).hasToString(
                "https://registry.internal.example/v0.1/servers/com.acme%2Fweather/versions/latest");
    }

    @Test
    void anAnswerOfTheWrongShapeYieldsNoServersInsteadOfFailing() {
        assertThat(answering("[]").search("weather")).isEmpty();
        assertThat(answering("{\"servers\":\"none\"}").search("weather")).isEmpty();
        assertThat(answering("{\"servers\":[{\"server\":\"text\"}, 7]}").search("weather")).isEmpty();
    }

    @Test
    void entriesWithoutANameAnAddressOrAPackageIdentifierAreLeftOut() {
        List<McpRegistryServer> servers = answering("""
                {"servers":[
                  {"server":{"description":"nameless","remotes":[{"type":"sse","url":"https://a.example/sse"}]}},
                  {"server":{"name":"com.acme/partial",
                    "remotes":[{"type":"streamable-http"},{"type":"streamable-http","url":"https://a.example/mcp",
                      "variables":["not","an","object"],"headers":[{"value":"nameless header"}]}],
                    "packages":[{"registryType":"npm","version":"1.0.0"},
                                {"registryType":"npm","identifier":"@acme/kept"}]}}]}""").search("weather");

        assertThat(servers).singleElement().satisfies(server -> {
            assertThat(server.name()).isEqualTo("com.acme/partial");
            assertThat(server.description()).isEmpty();
            assertThat(server.remotes()).singleElement().satisfies(remote -> {
                assertThat(remote.url()).isEqualTo("https://a.example/mcp");
                assertThat(remote.variables()).isEmpty();
                assertThat(remote.headers()).isEmpty();
            });
            assertThat(server.packages()).extracting(McpRegistryServer.Package::identifier)
                    .containsExactly("@acme/kept");
        });
    }

    @Test
    void aQueryThatIsMissingIsRefusedLikeAShortOne() {
        assertThatThrownBy(() -> answering("{}").search(null)).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Type at least 3 characters to search.");
    }

    @Test
    void anUnreadableAnswerSaysSo() {
        assertThatThrownBy(() -> answering("<html>").search("weather")).isInstanceOf(McpRegistryException.class)
                .hasMessage("The MCP Registry sent an answer that could not be read.");
    }

    @Test
    void aFailureTheTransportAlreadyExplainedKeepsItsOwnMessage() {
        McpRegistryClient unreachable = McpRegistryFixtures.client(new ArrayList<>(), uri -> {
            throw new McpRegistryException("The MCP Registry could not be reached.");
        });

        assertThatThrownBy(() -> unreachable.search("weather")).isInstanceOf(McpRegistryException.class)
                .hasMessage("The MCP Registry could not be reached.").hasNoCause();
        assertThatThrownBy(() -> unreachable.find("com.acme/weather")).isInstanceOf(McpRegistryException.class)
                .hasMessage("The MCP Registry could not be reached.");
    }

    @Test
    void aRegistryThatDropsTheConnectionIsReportedAsUnreachable() throws Exception {
        try (ServerSocket registry = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            Thread.ofVirtual().start(() -> {
                try {
                    while (true) {
                        registry.accept().close();
                    }
                } catch (IOException e) {
                    if (!registry.isClosed()) throw new UncheckedIOException(e);
                }
            });
            McpRegistryClient client = new McpRegistryClient(
                    new McpRegistryProperties(true, "http://127.0.0.1:" + registry.getLocalPort() + "/v0.1/servers"),
                    new ObjectMapper());

            assertThatThrownBy(() -> client.search("weather")).isInstanceOf(McpRegistryException.class)
                    .hasMessage("The MCP Registry could not be reached.");
        }
    }

    @Test
    void findingAServerThatIsNoLongerActiveYieldsNothing() {
        McpRegistryClient client = answering("""
                {"server":{"name":"com.old/gone","remotes":[{"type":"sse","url":"https://gone.example/sse"}]},
                 "_meta":{"io.modelcontextprotocol.registry/official":{"status":"deprecated"}}}""");

        assertThat(client.find("com.old/gone")).isEmpty();
    }

    @Test
    void findingReportsAFailedAnswerAndSendsNothingWhileSearchIsTurnedOff() {
        List<URI> requested = new ArrayList<>();
        McpRegistryClient failing = McpRegistryFixtures.client(new ArrayList<>(),
                uri -> new McpRegistryClient.Response(503, ""));
        McpRegistryClient turnedOff = new McpRegistryClient(new McpRegistryProperties(false, null),
                new ObjectMapper(), uri -> {
                    requested.add(uri);
                    return new McpRegistryClient.Response(200, "{}");
                });

        assertThatThrownBy(() -> failing.find("com.acme/weather")).isInstanceOf(McpRegistryException.class)
                .hasMessage("The MCP Registry answered with HTTP 503.");
        assertThatThrownBy(() -> turnedOff.find("com.acme/weather")).isInstanceOf(McpRegistryException.class)
                .hasMessageContaining(McpRegistryProperties.ENABLED_PROPERTY);
        assertThat(requested).isEmpty();
    }

    @Test
    void theRegistryAddressFallsBackToTheOfficialOneAndDropsTrailingSlashes() {
        assertThat(new McpRegistryProperties(null, " ").baseUrl()).isEqualTo(McpRegistryProperties.OFFICIAL_URL);
        assertThat(new McpRegistryProperties(null, null).official()).isTrue();
        assertThat(new McpRegistryProperties(null, null).searchEnabled()).isTrue();
        assertThat(new McpRegistryProperties(null, "https://registry.internal.example/servers//").baseUrl())
                .isEqualTo("https://registry.internal.example/servers");
        assertThat(new McpRegistryProperties(null, "https://registry.internal.example/servers").official())
                .isFalse();
    }

    private static McpRegistryClient answering(String body) {
        return McpRegistryFixtures.client(new ArrayList<>(), uri -> new McpRegistryClient.Response(200, body));
    }
}

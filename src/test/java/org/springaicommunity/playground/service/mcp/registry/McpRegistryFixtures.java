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

import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public final class McpRegistryFixtures {

    static final String SEARCH_BODY = """
            {"servers":[
             {"server":{"name":"com.notion/mcp","title":"Notion","description":"Official Notion server","version":"1.0.1",
               "remotes":[{"type":"streamable-http","url":"https://mcp.notion.com/mcp"}]},
              "_meta":{"io.modelcontextprotocol.registry/official":{"status":"active"}}},
             {"server":{"name":"com.acme/weather","description":"Weather by city","version":"2.1.0",
               "remotes":[{"type":"streamable-http","url":"https://{region}.mcp.acme.com/mcp",
                  "variables":{"region":{"isRequired":true,"choices":["eu","us"]}},
                  "headers":[{"name":"Authorization","value":"Bearer {api_key}","isRequired":true,"isSecret":true},
                             {"name":"X-Trace","value":"on"}]},
                 {"type":"sse","url":"https://sse.acme.com/v1/events?team=a"}]},
              "_meta":{"io.modelcontextprotocol.registry/official":{"status":"active"}}},
             {"server":{"name":"io.github.someone/notion","title":"Notion","description":"A proxy","version":"0.1.0",
               "remotes":[{"type":"streamable-http","url":"https://notion.proxy.example/mcp"}]},
              "_meta":{"io.modelcontextprotocol.registry/official":{"status":"active"}}},
             {"server":{"name":"com.acme/weather-mirror","description":"Same address again","version":"2.1.0",
               "remotes":[{"type":"streamable-http","url":"https://notion.proxy.example/mcp"}]}},
             {"server":{"name":"com.old/gone","description":"Deprecated","version":"1.0.0",
               "remotes":[{"type":"streamable-http","url":"https://gone.example/mcp"}]},
              "_meta":{"io.modelcontextprotocol.registry/official":{"status":"deprecated"}}},
             {"server":{"name":"com.empty/nothing","description":"No way to connect","version":"1.0.0"}},
             {"server":{"name":"io.github.tools/files","description":"File tools","version":"3.2.1",
               "packages":[
                 {"registryType":"npm","identifier":"@tools/files-mcp","version":"3.2.1","transport":{"type":"stdio"},
                  "runtimeArguments":[{"type":"named","name":"--silent","isRequired":true}],
                  "packageArguments":[{"type":"named","name":"--root","default":"/tmp","isRequired":true},
                                      {"type":"positional","name":"mode","isRequired":true},
                                      {"type":"positional","name":"extra"}],
                  "environmentVariables":[{"name":"FILES_API_KEY","isRequired":true,"isSecret":true},
                                          {"name":"FILES_REGION","default":"eu"},
                                          {"name":"FILES_DEBUG"}]},
                 {"registryType":"pypi","identifier":"files-mcp","version":"3.2.1","transport":{"type":"stdio"}},
                 {"registryType":"oci","identifier":"ghcr.io/tools/files-mcp","version":"3.2.1",
                  "transport":{"type":"stdio"},"environmentVariables":[{"name":"FILES_API_KEY","isSecret":true}]},
                 {"registryType":"mcpb","identifier":"https://example.com/files.mcpb","transport":{"type":"stdio"}},
                 {"registryType":"npm","identifier":"@tools/files-http","version":"1.0.0",
                  "transport":{"type":"streamable-http"}}]}}
            ],"metadata":{"count":7}}""";

    private McpRegistryFixtures() {
    }

    public static McpRegistryClient client(List<URI> requested, Function<URI, McpRegistryClient.Response> transport) {
        return new McpRegistryClient(new McpRegistryProperties(null, null), new ObjectMapper(), uri -> {
            requested.add(uri);
            return transport.apply(uri);
        });
    }

    public static McpRegistryClient searchClient() {
        return client(new ArrayList<>(), uri -> new McpRegistryClient.Response(200, SEARCH_BODY));
    }

    static McpRegistryServer server(String registryName) {
        return searchClient().search("any query").stream()
                .filter(server -> server.name().equals(registryName)).findFirst().orElseThrow();
    }
}

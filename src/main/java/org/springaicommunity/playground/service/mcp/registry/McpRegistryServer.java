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

import java.util.List;

public record McpRegistryServer(String name, String title, String description, String version,
        List<Remote> remotes, List<Package> packages) {

    public static final String STREAMABLE_HTTP = "streamable-http";
    public static final String SSE = "sse";
    public static final String STDIO = "stdio";

    public McpRegistryServer {
        title = blankToNull(title);
        description = description == null ? "" : description;
        version = blankToNull(version);
        remotes = remotes == null ? List.of() : List.copyOf(remotes);
        packages = packages == null ? List.of() : List.copyOf(packages);
    }

    public record Remote(String type, String url, List<Input> headers, List<Input> variables) {

        public Remote {
            headers = headers == null ? List.of() : List.copyOf(headers);
            variables = variables == null ? List.of() : List.copyOf(variables);
        }
    }

    public record Package(String registryType, String identifier, String version, String transportType,
            List<Argument> runtimeArguments, List<Argument> packageArguments, List<Input> environmentVariables) {

        public Package {
            version = blankToNull(version);
            runtimeArguments = runtimeArguments == null ? List.of() : List.copyOf(runtimeArguments);
            packageArguments = packageArguments == null ? List.of() : List.copyOf(packageArguments);
            environmentVariables = environmentVariables == null ? List.of() : List.copyOf(environmentVariables);
        }
    }

    public record Input(String name, String value, String defaultValue, boolean required, boolean secret) {

        public Input {
            value = blankToNull(value);
            defaultValue = blankToNull(defaultValue);
        }
    }

    public record Argument(boolean named, String name, String value, String defaultValue, boolean required,
            boolean takesValue) {

        public Argument {
            value = blankToNull(value);
            defaultValue = blankToNull(defaultValue);
        }
    }

    public String displayName() {
        return this.title == null ? this.name : this.title;
    }

    public String shortName() {
        int slash = this.name.lastIndexOf('/');
        return slash < 0 ? this.name : this.name.substring(slash + 1);
    }

    public String namespace() {
        int slash = this.name.lastIndexOf('/');
        return slash < 0 ? "" : this.name.substring(0, slash);
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}

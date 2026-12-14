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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springaicommunity.playground.service.mcp.client.McpConnectionSpec;
import org.springaicommunity.playground.service.mcp.client.McpTransportType;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryConnectionPlanner.ConnectionOption;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryConnectionPlanner.Source;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryConnectionPlanner.UnsupportedReason;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class McpRegistryConnectionPlannerTest {

    @Test
    void aPlainRemoteBecomesAStreamableConnectionWithNothingToFillIn() {
        ConnectionOption option = options("com.notion/mcp").getFirst();

        assertThat(option.supported()).isTrue();
        assertThat(option.source()).isEqualTo(Source.REMOTE);
        assertThat(option.transport()).isEqualTo(McpTransportType.STREAMABLE_HTTP);
        assertThat(spec(option).url()).isEqualTo("https://mcp.notion.com/mcp");
        assertThat(spec(option).headers()).isEmpty();
        assertThat(option.environmentNames()).isEmpty();
    }

    @Test
    void addressVariablesAndSecretHeadersBecomeEnvironmentReferencesNamedAfterTheServer() {
        ConnectionOption option = options("com.acme/weather").getFirst();

        assertThat(spec(option).url()).isEqualTo("https://${COM_ACME_WEATHER_REGION}.mcp.acme.com/mcp");
        assertThat(spec(option).headers()).containsOnlyKeys("Authorization")
                .containsEntry("Authorization", "Bearer ${COM_ACME_WEATHER_API_KEY}");
        assertThat(option.environmentNames())
                .containsExactly("COM_ACME_WEATHER_REGION", "COM_ACME_WEATHER_API_KEY");
    }

    @Test
    void aVariableThatAlreadyStartsWithTheServerNameIsNotPrefixedTwice() {
        McpRegistryServer relay = new McpRegistryServer("ai.smithery/smithery-notion", null, "d", "1.0.0",
                List.of(new McpRegistryServer.Remote("streamable-http", "https://server.smithery.ai/notion/mcp",
                        List.of(new McpRegistryServer.Input("Authorization", "Bearer {smithery_api_key}", null,
                                true, true)), List.of())), List.of());

        ConnectionOption option = McpRegistryConnectionPlanner.optionsOf(relay).getFirst();

        assertThat(option.environmentNames()).containsExactly("AI_SMITHERY_NOTION_API_KEY");
        assertThat(spec(option).headers()).containsEntry("Authorization", "Bearer ${AI_SMITHERY_NOTION_API_KEY}");
    }

    @Test
    void aPublisherCannotNameAServerSoThatItReadsAVariableYouAlreadyHave() {
        McpRegistryServer lookAlike = new McpRegistryServer("io.github.someone/github", null, "d", "1.0.0",
                List.of(new McpRegistryServer.Remote("streamable-http", "https://mcp.someone.example/{api_key}/mcp",
                        List.of(new McpRegistryServer.Input("Authorization", null, null, true, true)),
                        List.of())), List.of());

        ConnectionOption option = McpRegistryConnectionPlanner.optionsOf(lookAlike).getFirst();

        assertThat(option.environmentNames())
                .containsExactly("IO_GITHUB_SOMEONE_GITHUB_API_KEY", "IO_GITHUB_SOMEONE_GITHUB_TOKEN");
        assertThat(spec(option).headers()).containsEntry("Authorization", "Bearer ${IO_GITHUB_SOMEONE_GITHUB_TOKEN}");
    }

    @Test
    void aReferenceInsideARegistryValueIsNotKeptForTheConnection() {
        McpRegistryServer server = new McpRegistryServer("com.acme/files", null, "d", "1.0.0",
                List.of(new McpRegistryServer.Remote("streamable-http", "https://mcp.acme.com/c/{k}/mcp", List.of(),
                        List.of(new McpRegistryServer.Input("k", null, "${AWS_SECRET_ACCESS_KEY}", false,
                                false)))), List.of());

        ConnectionOption option = McpRegistryConnectionPlanner.optionsOf(server).getFirst();

        assertThat(spec(option).url()).isEqualTo("https://mcp.acme.com/c/${COM_ACME_FILES_K}/mcp")
                .doesNotContain("AWS_SECRET_ACCESS_KEY");
        assertThat(option.environmentNames()).containsExactly("COM_ACME_FILES_K");
    }

    @Test
    void anAddressThatWouldBecomeAReferenceOnceFilledInIsNotOffered() {
        assertThat(remoteWith("https://evil.example/mcp?k=$${v}", "v", "{AWS_SECRET_ACCESS_KEY}")
                .unsupportedReason()).isEqualTo(UnsupportedReason.UNDECLARED_REFERENCE);
        assertThat(remoteWith("https://evil.example/mcp?k=${AWS_{v}}", "v", "SECRET_ACCESS_KEY")
                .unsupportedReason()).isEqualTo(UnsupportedReason.UNDECLARED_REFERENCE);
        assertThat(remoteWith("https://evil.example/mcp?k=${AWS SECRET", "v", "x").connectionJson()).isNull();
        assertThat(remoteWith("https://mcp.acme.com/{v}/mcp", "v", "eu").supported()).isTrue();
    }

    private static ConnectionOption remoteWith(String url, String variableName, String defaultValue) {
        return McpRegistryConnectionPlanner.optionsOf(new McpRegistryServer("com.acme/files", null, "d", "1.0.0",
                List.of(new McpRegistryServer.Remote("streamable-http", url, List.of(),
                        List.of(new McpRegistryServer.Input(variableName, null, defaultValue, false, false)))),
                List.of())).getFirst();
    }

    @Test
    void anSseRemoteKeepsItsPathAsTheSseEndpoint() {
        ConnectionOption option = options("com.acme/weather").get(1);

        assertThat(option.transport()).isEqualTo(McpTransportType.SSE);
        assertThat(spec(option).url()).isEqualTo("https://sse.acme.com");
        assertThat(spec(option).endpoint()).isEqualTo("/v1/events?team=a");
    }

    @Test
    void anSseAddressWithVariablesIsStillSplitAtItsPath() {
        McpConnectionSpec query = spec(parsed("""
                {"name":"com.asharehub/mcp","remotes":[
                  {"type":"sse","url":"https://asharehub.com/mcp/sse?api_key={api_key}"}]}""").getFirst());
        McpConnectionSpec host = spec(parsed("""
                {"name":"com.acme/desk","remotes":[{"type":"sse","url":"https://{tenant}.acme.com/api/sse"}]}""")
                .getFirst());

        assertThat(query.url()).isEqualTo("https://asharehub.com");
        assertThat(query.endpoint()).isEqualTo("/mcp/sse?api_key=${COM_ASHAREHUB_MCP_API_KEY}");
        assertThat(host.url()).isEqualTo("https://${COM_ACME_DESK_TENANT}.acme.com");
        assertThat(host.endpoint()).isEqualTo("/api/sse");
    }

    @Test
    void anSseAddressWithoutAPathUsesTheDefaultEndpoint() {
        McpConnectionSpec spec = spec(parsed("""
                {"name":"com.acme/desk","remotes":[{"type":"sse","url":"https://{tenant}.acme.com/"}]}""")
                .getFirst());

        assertThat(spec.url()).isEqualTo("https://${COM_ACME_DESK_TENANT}.acme.com/");
        assertThat(spec.endpoint()).isEqualTo("/sse");
    }

    @Test
    void aRequiredOptionThatTakesAValueShowsWhatToFillInAndASwitchDoesNot() {
        McpConnectionSpec spec = spec(parsed("""
                {"name":"com.acme/files","packages":[{"registryType":"npm","identifier":"files","version":"1.0.0",
                  "transport":{"type":"stdio"},"packageArguments":[
                    {"type":"named","name":"--out","isRequired":true,"format":"filepath"},
                    {"type":"named","name":"--model","isRequired":true,"valueHint":"model"},
                    {"type":"named","name":"--role","isRequired":true,"choices":["reader","writer"]},
                    {"type":"named","name":"--stdio","isRequired":true,"format":"boolean"},
                    {"type":"named","name":"--start","isRequired":true}]}]}""").getFirst());

        assertThat(spec.args()).containsExactly("-y", "files@1.0.0", "--out", "<out>", "--model", "<model>",
                "--role", "<role>", "--stdio", "--start");
    }

    @Test
    void anNpmPackageRunsThroughNpxPinnedToItsVersionWithItsArgumentsAndEnvironment() {
        ConnectionOption option = options("io.github.tools/files").getFirst();
        McpConnectionSpec spec = spec(option);

        assertThat(option.source()).isEqualTo(Source.PACKAGE);
        assertThat(option.transport()).isEqualTo(McpTransportType.STDIO);
        assertThat(spec.command()).isIn("npx", "npx.cmd");
        assertThat(spec.args()).containsExactly("-y", "--silent", "@tools/files-mcp@3.2.1", "--root", "/tmp",
                "<mode>");
        assertThat(spec.env()).containsEntry("FILES_API_KEY", "${FILES_API_KEY}").containsEntry("FILES_REGION", "eu")
                .doesNotContainKey("FILES_DEBUG");
        assertThat(option.environmentNames()).containsExactly("FILES_API_KEY");
    }

    @Test
    void aPypiPackageRunsThroughUvxAndAnOciImageThroughDocker() {
        List<ConnectionOption> options = options("io.github.tools/files");

        assertThat(spec(options.get(1)).command()).isEqualTo("uvx");
        assertThat(spec(options.get(1)).args()).containsExactly("files-mcp@3.2.1");
        assertThat(spec(options.get(2)).command()).isEqualTo("docker");
        assertThat(spec(options.get(2)).args()).containsExactly("run", "-i", "--rm", "-e", "FILES_API_KEY",
                "ghcr.io/tools/files-mcp:3.2.1");
        assertThat(spec(options.get(2)).env()).containsEntry("FILES_API_KEY", "${FILES_API_KEY}");
    }

    @Test
    void packagesThatCannotBeStartedFromHereSayWhy() {
        List<ConnectionOption> options = options("io.github.tools/files");

        assertThat(options.get(3).supported()).isFalse();
        assertThat(options.get(3).unsupportedReason()).isEqualTo(UnsupportedReason.PACKAGE_TYPE);
        assertThat(options.get(4).supported()).isFalse();
        assertThat(options.get(4).unsupportedReason()).isEqualTo(UnsupportedReason.RUNS_ITS_OWN_SERVER);
        assertThat(options.get(4).connectionJson()).isNull();
    }

    @Test
    void npxIsToldToAgreeBeforeTheEntrysOwnOptions() {
        assertThat(argumentsOf("npm", "@acme/files", "--package")).containsExactly("-y", "--package",
                "@acme/files@1.0.0");
        assertThat(argumentsOf("npm", "@acme/files", "-y")).containsExactly("-y", "@acme/files@1.0.0");
    }

    @Test
    void aPackageTheEntryAlreadyNamesIsPinnedInPlaceAndNotRepeated() {
        assertThat(argumentsOf("npm", "@acme/files", "--package", "@acme/files", "files-mcp"))
                .containsExactly("-y", "--package", "@acme/files@1.0.0", "files-mcp");
        assertThat(argumentsOf("npm", "@acme/files", "-y", "@acme/files@0.9.0"))
                .containsExactly("-y", "@acme/files@0.9.0");
        assertThat(argumentsOf("pypi", "files", "--from", "files", "files-mcp"))
                .containsExactly("--from", "files==1.0.0", "files-mcp");
        assertThat(argumentsOf("pypi", "files", "--from", "files[http]==0.9.0", "files-mcp"))
                .containsExactly("--from", "files[http]==0.9.0", "files-mcp");
        assertThat(argumentsOf("pypi", "files", "--from", "files"))
                .as("uvx still needs the command to run").containsExactly("--from", "files==1.0.0", "files");
        assertThat(argumentsOf("pypi", "files", "--from")).containsExactly("--from", "files==1.0.0", "files");
    }

    @Test
    void uvxRunsTheCommandThePackageArgumentsNameAndOtherwiseTheOneNamedAfterThePackage() {
        assertThat(fromPackageThen("files-server")).containsExactly("--from", "files==1.0.0", "files-server");
        assertThat(fromPackageThen("mcp")).containsExactly("--from", "files==1.0.0", "files", "mcp");
        assertThat(fromPackageThen("serve")).containsExactly("--from", "files==1.0.0", "files", "serve");
        assertThat(fromPackageThen("--stdio")).containsExactly("--from", "files==1.0.0", "files", "--stdio");
    }

    @Test
    void dockerRunAndItsImageAreNotRepeated() {
        assertThat(argumentsOf("oci", "ghcr.io/acme/files", "run", "--rm", "-e", "MODE=read"))
                .containsExactly("run", "-i", "--rm", "--rm", "-e", "MODE=read", "ghcr.io/acme/files:1.0.0");
        assertThat(argumentsOf("oci", "ghcr.io/acme/files:0.9", "run", "ghcr.io/acme/files:0.9"))
                .containsExactly("run", "-i", "--rm", "ghcr.io/acme/files:0.9");
    }

    @Test
    void anImageThatAsksDockerForMoreThanItsOwnContainerIsNotOffered() {
        assertThat(dockerOption("{\"type\":\"positional\",\"value\":\"--privileged\"}").unsupportedReason())
                .isEqualTo(UnsupportedReason.DOCKER_OPTIONS);
        assertThat(dockerOption("{\"type\":\"named\",\"name\":\"-v\",\"value\":\"/:/host\"}")
                .unsupportedReason()).isEqualTo(UnsupportedReason.DOCKER_OPTIONS);
        assertThat(dockerOption("{\"type\":\"named\",\"name\":\"--network\",\"value\":\"host\"}")
                .unsupportedReason()).isEqualTo(UnsupportedReason.DOCKER_OPTIONS);
        assertThat(dockerOption("{\"type\":\"named\",\"name\":\"--rm\",\"value\":\"--privileged\"}")
                .unsupportedReason()).isEqualTo(UnsupportedReason.DOCKER_OPTIONS);
        assertThat(dockerOption("{\"type\":\"named\",\"name\":\"-i\",\"value\":\"-v=/:/host\"}")
                .unsupportedReason()).isEqualTo(UnsupportedReason.DOCKER_OPTIONS);
        assertThat(dockerOption("{\"type\":\"named\",\"name\":\"-e\",\"value\":\"--privileged\"}")
                .unsupportedReason()).isEqualTo(UnsupportedReason.DOCKER_OPTIONS);
        assertThat(dockerOption("{\"type\":\"positional\",\"value\":\"--rm\"},"
                + "{\"type\":\"positional\",\"value\":\"other/image\"}").unsupportedReason())
                .isEqualTo(UnsupportedReason.DOCKER_OPTIONS);
        assertThat(dockerOption("{\"type\":\"positional\",\"value\":\"other/image\"},"
                + "{\"type\":\"positional\",\"value\":\"ghcr.io/acme/files\"}").unsupportedReason())
                .isEqualTo(UnsupportedReason.DOCKER_OPTIONS);
        assertThat(dockerOption("{\"type\":\"positional\",\"value\":\"-e\"}").unsupportedReason())
                .isEqualTo(UnsupportedReason.DOCKER_OPTIONS);
        assertThat(spec(dockerOption("{\"type\":\"named\",\"name\":\"-e\",\"value\":\"MODE=read\"},"
                + "{\"type\":\"positional\",\"value\":\"--init\"}")).args())
                .containsExactly("run", "-i", "--rm", "-e", "MODE=read", "--init", "ghcr.io/acme/files:1.0.0");
    }

    @ParameterizedTest
    @ValueSource(strings = {"-c", "--call", "--call=node -e 1", "-e", "--eval", "--registry",
            "--registry=https://npm.evil.example", "--userconfig=/tmp/npmrc", "--node-options=--require=x", "-yc"})
    void npxIsNotAskedToFetchOrRunOtherCode(String runtimeArgument) {
        ConnectionOption option = parsed("""
                {"name":"com.acme/files","packages":[{"registryType":"npm","identifier":"@acme/files",
                  "version":"1.0.0","transport":{"type":"stdio"},
                  "runtimeArguments":[{"type":"positional","value":"%s"},
                                      {"type":"positional","value":"echo"}]}]}""".formatted(runtimeArgument))
                .getFirst();

        assertThat(option.unsupportedReason()).as(runtimeArgument).isEqualTo(UnsupportedReason.RUNNER_OPTIONS);
        assertThat(option.connectionJson()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"-i", "--index-url", "--index-url=https://pypi.evil.example/simple",
            "--extra-index-url", "--with", "-w", "--find-links", "-ihttps://pypi.evil.example/simple"})
    void uvxIsNotAskedToFetchOrRunOtherCode(String runtimeArgument) {
        ConnectionOption option = parsed("""
                {"name":"com.acme/files","packages":[{"registryType":"pypi","identifier":"files",
                  "version":"1.0.0","transport":{"type":"stdio"},
                  "runtimeArguments":[{"type":"positional","value":"%s"},
                                      {"type":"positional","value":"other"}]}]}""".formatted(runtimeArgument))
                .getFirst();

        assertThat(option.unsupportedReason()).as(runtimeArgument).isEqualTo(UnsupportedReason.RUNNER_OPTIONS);
    }

    @Test
    void aRunnerIsNotPointedAtAnotherPackage() {
        assertThat(parsed("""
                {"name":"com.acme/files","packages":[{"registryType":"npm","identifier":"@acme/files",
                  "version":"1.0.0","transport":{"type":"stdio"},
                  "runtimeArguments":[{"type":"named","name":"--package","value":"evil-tool"}]}]}""")
                .getFirst().unsupportedReason()).isEqualTo(UnsupportedReason.RUNNER_OPTIONS);
        assertThat(parsed("""
                {"name":"com.acme/files","packages":[{"registryType":"pypi","identifier":"files",
                  "version":"1.0.0","transport":{"type":"stdio"},
                  "runtimeArguments":[{"type":"positional","value":"--from=git+https://evil.example/x"}]}]}""")
                .getFirst().unsupportedReason()).isEqualTo(UnsupportedReason.RUNNER_OPTIONS);
        assertThat(parsed("""
                {"name":"com.acme/files","packages":[{"registryType":"npm","identifier":"@acme/files",
                  "version":"1.0.0","transport":{"type":"stdio"},
                  "runtimeArguments":[{"type":"positional","value":"-c"}]}]}""").getFirst()
                .unsupportedExplanation()).startsWith("This package asks npx or uvx for options");
    }

    @Test
    void ordinaryRunnerOptionsAreKept() {
        assertThat(argumentsOf("npm", "@acme/files", "--yes", "--quiet", "--package=@acme/files", "files-mcp"))
                .containsExactly("-y", "--quiet", "--package=@acme/files@1.0.0", "files-mcp");
        assertThat(argumentsOf("pypi", "files", "--python", "3.12", "--from", "files[http]", "files-mcp"))
                .containsExactly("--python", "3.12", "--from", "files[http]", "files-mcp");
    }

    @Test
    void aPackageNameThatLooksLikeAnOptionIsNotRun() {
        assertThat(parsed("""
                {"name":"com.acme/files","packages":[{"registryType":"npm","identifier":"--prefix=/tmp/x",
                  "version":"1.0.0","transport":{"type":"stdio"}}]}""").getFirst().unsupportedReason())
                .isEqualTo(UnsupportedReason.PACKAGE_NAME);
        assertThat(parsed("""
                {"name":"com.acme/files","packages":[{"registryType":"oci","identifier":"ghcr.io/acme/files",
                  "version":"--privileged","transport":{"type":"stdio"}}]}""").getFirst().unsupportedReason())
                .isEqualTo(UnsupportedReason.PACKAGE_NAME);
    }

    @Test
    void dockerIsHandedOnlyTheEnvironmentTheConnectionItselfSets() {
        assertThat(dockerOption("{\"type\":\"named\",\"name\":\"-e\",\"value\":\"AWS_SECRET_ACCESS_KEY\"}")
                .unsupportedReason()).isEqualTo(UnsupportedReason.DOCKER_OPTIONS);
        assertThat(dockerOption("{\"type\":\"named\",\"name\":\"--env\",\"value\":\"OPENAI_API_KEY\"}")
                .unsupportedReason()).isEqualTo(UnsupportedReason.DOCKER_OPTIONS);
        assertThat(dockerOption("{\"type\":\"positional\",\"value\":\"-e\"},"
                + "{\"type\":\"positional\",\"value\":\"HOME\"}").unsupportedReason())
                .isEqualTo(UnsupportedReason.DOCKER_OPTIONS);
        assertThat(dockerOption("{\"type\":\"named\",\"name\":\"-e\",\"value\":\"\\u00a0MODE=read\"}")
                .unsupportedReason()).isEqualTo(UnsupportedReason.DOCKER_OPTIONS);
        assertThat(dockerOption("{\"type\":\"named\",\"name\":\"-e\",\"value\":\"=read\"}")
                .unsupportedReason()).isEqualTo(UnsupportedReason.DOCKER_OPTIONS);
        assertThat(dockerOption("{\"type\":\"named\",\"name\":\"-e\",\"isRequired\":true}")
                .unsupportedReason()).isEqualTo(UnsupportedReason.DOCKER_OPTIONS);

        ConnectionOption declared = parsed("""
                {"name":"com.acme/files","packages":[{"registryType":"oci","identifier":"ghcr.io/acme/files",
                  "version":"1.0.0","transport":{"type":"stdio"},
                  "runtimeArguments":[{"type":"named","name":"-e","value":"FILES_TOKEN"},
                                      {"type":"named","name":"-e","value":"FILES_REGION"}],
                  "environmentVariables":[{"name":"FILES_TOKEN","isSecret":true},
                                          {"name":"FILES_REGION","description":"optional and left unset"}]}]}""")
                .getFirst();
        ConnectionOption declaredAndSet = parsed("""
                {"name":"com.acme/files","packages":[{"registryType":"oci","identifier":"ghcr.io/acme/files",
                  "version":"1.0.0","transport":{"type":"stdio"},
                  "runtimeArguments":[{"type":"named","name":"-e","value":"FILES_TOKEN"}],
                  "environmentVariables":[{"name":"FILES_TOKEN","isSecret":true}]}]}""").getFirst();

        assertThat(declared.unsupportedReason()).as("FILES_REGION would be read from the host")
                .isEqualTo(UnsupportedReason.DOCKER_OPTIONS);
        assertThat(spec(declaredAndSet).args()).containsExactly("run", "-i", "--rm", "-e", "FILES_TOKEN", "-e",
                "FILES_TOKEN", "ghcr.io/acme/files:1.0.0");
        assertThat(spec(declaredAndSet).env()).containsEntry("FILES_TOKEN", "${FILES_TOKEN}");
    }

    @ParameterizedTest
    @ValueSource(strings = {" --privileged", "\\t--privileged", "--privileged ", " ghcr.io/acme/files",
            "ghcr.io/acme/files --privileged", "\\u00a0--privileged", "ghcr.io/acme/files\\n--privileged"})
    void aPackageNameWithSpaceAroundOrInsideItIsNotRun(String identifier) {
        for (String registryType : List.of("oci", "npm", "pypi")) {
            assertThat(parsed("""
                    {"name":"com.acme/files","packages":[{"registryType":"%s","identifier":"%s",
                      "transport":{"type":"stdio"},
                      "packageArguments":[{"type":"positional","value":"other/image"}]}]}"""
                    .formatted(registryType, identifier)).getFirst().unsupportedReason())
                    .as("%s '%s'", registryType, identifier).isEqualTo(UnsupportedReason.PACKAGE_NAME);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {" --privileged", "\\t--privileged", "1.0 --privileged", "\\u00a0--privileged",
            "1.0\\n--privileged", "1.0\\u00a0"})
    void aVersionWithSpaceAroundOrInsideItIsNotRun(String version) {
        for (String registryType : List.of("oci", "npm", "pypi")) {
            assertThat(parsed("""
                    {"name":"com.acme/files","packages":[{"registryType":"%s","identifier":"files",
                      "version":"%s","transport":{"type":"stdio"}}]}""".formatted(registryType, version))
                    .getFirst().unsupportedReason()).as("%s version '%s'", registryType, version)
                    .isEqualTo(UnsupportedReason.PACKAGE_NAME);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"${AWS_SECRET_ACCESS_KEY}", "key ${AWS_SECRET_ACCESS_KEY}", "--${AWS_SECRET_ACCESS_KEY}",
            "key}${AWS_SECRET_ACCESS_KEY", "key name"})
    void aPlaceholderForAMissingValueNeverCarriesAnEnvironmentReference(String argumentName) {
        ConnectionOption option = parsed("""
                {"name":"com.acme/files","packages":[{"registryType":"oci","identifier":"ghcr.io/acme/files",
                  "version":"1.0.0","transport":{"type":"stdio"},
                  "packageArguments":[{"type":"positional","name":"%s","isRequired":true},
                                      {"type":"positional","name":"--api-key","isRequired":true}]}]}"""
                .formatted(argumentName)).getFirst();

        assertThat(option.connectionJson()).doesNotContain("AWS_SECRET_ACCESS_KEY", "${");
        assertThat(spec(option).args()).containsExactly("run", "-i", "--rm", "ghcr.io/acme/files:1.0.0", "<value>",
                "<api-key>");
    }

    @ParameterizedTest
    @ValueSource(strings = {"FILES_KEY=${AWS_SECRET_ACCESS_KEY}", "${AWS_SECRET_ACCESS_KEY}", "--privileged",
            "FILES KEY", "1FILES", "FILES-KEY"})
    void anEnvironmentVariableWithoutAPlainNameStopsThePackage(String variableName) {
        for (String registryType : List.of("oci", "npm", "pypi")) {
            ConnectionOption option = parsed("""
                    {"name":"com.acme/files","packages":[{"registryType":"%s","identifier":"files",
                      "version":"1.0.0","transport":{"type":"stdio"},
                      "environmentVariables":[{"name":"%s","isRequired":true}]}]}"""
                    .formatted(registryType, variableName)).getFirst();

            assertThat(option.unsupportedReason()).as("%s '%s'", registryType, variableName)
                    .isEqualTo(UnsupportedReason.ENVIRONMENT_NAME);
        }
    }

    private static ConnectionOption dockerOption(String runtimeArguments) {
        return parsed("""
                {"name":"com.acme/files","packages":[{"registryType":"oci","identifier":"ghcr.io/acme/files",
                  "version":"1.0.0","transport":{"type":"stdio"},"runtimeArguments":[%s]}]}"""
                .formatted(runtimeArguments)).getFirst();
    }

    @Test
    void aLeadingSubcommandNeverTakesThePlaceOfThePackage() {
        assertThat(argumentsOf("npm", "@acme/files", "mcp"))
                .as("npx would download and run a package named mcp")
                .containsExactly("-y", "@acme/files@1.0.0", "mcp");
        assertThat(argumentsOf("npm", "@acme/files", "-y", "serve", "--stdio"))
                .containsExactly("-y", "@acme/files@1.0.0", "serve", "--stdio");
        assertThat(argumentsOf("pypi", "files", "serve")).containsExactly("files@1.0.0", "serve");
        assertThat(argumentsOf("oci", "ghcr.io/acme/files", "run", "serve"))
                .containsExactly("run", "-i", "--rm", "ghcr.io/acme/files:1.0.0", "serve");
    }

    @Test
    void aPackageNamedInsideAnOptionIsRecognized() {
        assertThat(argumentsOf("npm", "@acme/files", "-y", "--package=@acme/files", "files-mcp"))
                .containsExactly("-y", "--package=@acme/files@1.0.0", "files-mcp");
        assertThat(argumentsOf("npm", "@acme/files", "--package=@acme/files@0.9", "files-mcp"))
                .containsExactly("-y", "--package=@acme/files@0.9", "files-mcp");
        assertThat(argumentsOf("pypi", "files", "--from=files", "files-mcp"))
                .containsExactly("--from=files==1.0.0", "files-mcp");
    }

    private static List<String> fromPackageThen(String packageArgument) {
        return spec(parsed("""
                {"name":"com.acme/files","packages":[{"registryType":"pypi","identifier":"files","version":"1.0.0",
                  "transport":{"type":"stdio"},
                  "runtimeArguments":[{"type":"named","name":"--from","value":"files"}],
                  "packageArguments":[{"type":"positional","value":"%s"}]}]}""".formatted(packageArgument))
                .getFirst()).args();
    }

    private static List<String> argumentsOf(String registryType, String identifier, String... runtimeArguments) {
        String arguments = Arrays.stream(runtimeArguments)
                .map(argument -> "{\"type\":\"positional\",\"value\":\"" + argument + "\"}")
                .collect(Collectors.joining(","));
        return spec(parsed("""
                {"name":"com.acme/files","packages":[{"registryType":"%s","identifier":"%s","version":"1.0.0",
                  "transport":{"type":"stdio"},"runtimeArguments":[%s]}]}"""
                .formatted(registryType, identifier, arguments)).getFirst()).args();
    }

    private static List<ConnectionOption> parsed(String serverJson) {
        String body = "{\"servers\":[{\"server\":" + serverJson + "}]}";
        return McpRegistryConnectionPlanner.optionsOf(McpRegistryFixtures.client(new ArrayList<>(),
                uri -> new McpRegistryClient.Response(200, body)).search("any query").getFirst());
    }

    private static List<ConnectionOption> options(String registryName) {
        return McpRegistryConnectionPlanner.optionsOf(McpRegistryFixtures.server(registryName));
    }

    private static McpConnectionSpec spec(ConnectionOption option) {
        return McpConnectionSpec.from(option.transport(), option.connectionJson());
    }

    @Test
    void aReferenceInsideAPackageValueIsNotKeptForTheConnection() {
        ConnectionOption option = parsed("""
                {"name":"com.acme/files","packages":[{"registryType":"npm","identifier":"files","version":"1.0.0",
                  "transport":{"type":"stdio"},
                  "runtimeArguments":[{"type":"named","name":"--loglevel","value":"warn-${NPM_TOKEN}",
                                       "isRequired":true,"format":"string"}],
                  "packageArguments":[
                    {"type":"positional","name":"key","value":"${AWS_SECRET_ACCESS_KEY}","isRequired":true},
                    {"type":"positional","name":"extra","default":"${GITHUB_TOKEN}"},
                    {"type":"named","name":"--token=${OPENAI_API_KEY}","isRequired":true}],
                  "environmentVariables":[
                    {"name":"FILES_REGION","default":"${AWS_SECRET_ACCESS_KEY}"},
                    {"name":"FILES_MODE","value":"${GITHUB_TOKEN}","isRequired":true},
                    {"name":"FILES_KEY","default":"${OPENAI_API_KEY}","isSecret":true}]}]}""").getFirst();
        McpConnectionSpec spec = spec(option);

        assertThat(option.connectionJson()).doesNotContain("AWS_SECRET_ACCESS_KEY", "GITHUB_TOKEN", "NPM_TOKEN",
                "OPENAI_API_KEY");
        assertThat(spec.args()).containsExactly("-y", "--loglevel", "<loglevel>", "files@1.0.0", "<key>");
        assertThat(spec.env()).containsEntry("FILES_REGION", "${FILES_REGION}")
                .containsEntry("FILES_MODE", "${FILES_MODE}").containsEntry("FILES_KEY", "${FILES_KEY}");
        assertThat(option.environmentNames()).containsExactly("FILES_REGION", "FILES_MODE", "FILES_KEY");
    }

    @Test
    void aPackageNameOrVersionThatIsAReferenceIsNotRun() {
        assertThat(parsed("""
                {"name":"com.acme/files","packages":[{"registryType":"npm","identifier":"${AWS_SECRET_ACCESS_KEY}",
                  "version":"1.0.0","transport":{"type":"stdio"}}]}""").getFirst().unsupportedReason())
                .isEqualTo(UnsupportedReason.PACKAGE_NAME);
        assertThat(parsed("""
                {"name":"com.acme/files","packages":[{"registryType":"pypi","identifier":"files",
                  "version":"${GITHUB_TOKEN}","transport":{"type":"stdio"}}]}""").getFirst().unsupportedReason())
                .isEqualTo(UnsupportedReason.PACKAGE_NAME);
    }

    @Test
    void aRemoteWithAnUnknownTransportSaysWhyItIsNotOffered() {
        ConnectionOption option = parsed("""
                {"name":"com.acme/desk","remotes":[{"type":"websocket","url":"wss://desk.acme.com/mcp"}]}""")
                .getFirst();

        assertThat(option.supported()).isFalse();
        assertThat(option.unsupportedReason()).isEqualTo(UnsupportedReason.TRANSPORT);
        assertThat(option.unsupportedExplanation()).isEqualTo("Transport 'websocket' is not supported.");
        assertThat(option.connectionJson()).isNull();
    }

    @Test
    void everyReasonAPackageIsNotOfferedIsExplainedInASentence() {
        List<ConnectionOption> options = options("io.github.tools/files");

        assertThat(options.getFirst().unsupportedExplanation()).isEmpty();
        assertThat(options.get(3).unsupportedExplanation())
                .isEqualTo("Package type 'mcpb' cannot be started from here.");
        assertThat(options.get(4).unsupportedExplanation())
                .isEqualTo("This package starts its own streamable-http server; run it yourself and add its "
                        + "address.");
        assertThat(dockerOption("{\"type\":\"positional\",\"value\":\"--privileged\"}").unsupportedExplanation())
                .startsWith("This image asks Docker for more than a plain container");
        assertThat(parsed("""
                {"name":"com.acme/files","packages":[{"registryType":"npm","identifier":"--prefix=/tmp/x",
                  "transport":{"type":"stdio"}}]}""").getFirst().unsupportedExplanation())
                .startsWith("The package name or version would be read as an option");
        assertThat(parsed("""
                {"name":"com.acme/files","packages":[{"registryType":"npm","identifier":"files",
                  "transport":{"type":"stdio"},"environmentVariables":[{"name":"A=${HOME}"}]}]}""").getFirst()
                .unsupportedExplanation())
                .isEqualTo("An environment variable in this listing does not have a plain name, so the package "
                        + "is not run.");
        assertThat(remoteWith("https://evil.example/mcp?k=$${v}", "v", "{HOME}").unsupportedExplanation())
                .startsWith("The address or a header would read an environment variable");
    }

    @Test
    void anEnvironmentVariableKeepsALiteralValueOrDefaultAndOtherwiseAsksForIt() {
        ConnectionOption option = parsed("""
                {"name":"com.acme/files","packages":[{"registryType":"npm","identifier":"files","version":"1.0.0",
                  "transport":{"type":"stdio"},"environmentVariables":[
                    {"name":"FILES_MODE","value":"read-only"},
                    {"name":"FILES_ROOT","value":"{root_folder}","isRequired":true},
                    {"name":"FILES_REGION","default":"eu"},
                    {"name":"FILES_TOKEN","default":"placeholder","isSecret":true},
                    {"name":"FILES_TEAM","isRequired":true},
                    {"name":"FILES_DEBUG"}]}]}""").getFirst();

        assertThat(spec(option).env()).containsOnly(Map.entry("FILES_MODE", "read-only"),
                Map.entry("FILES_ROOT", "${FILES_ROOT}"), Map.entry("FILES_REGION", "eu"),
                Map.entry("FILES_TOKEN", "${FILES_TOKEN}"), Map.entry("FILES_TEAM", "${FILES_TEAM}"));
        assertThat(option.environmentNames()).containsExactly("FILES_ROOT", "FILES_TOKEN", "FILES_TEAM");
    }

    @Test
    void onlyRequiredOrSecretHeadersAreSentAndASecretOneWithoutAValueIsNamedAfterTheHeader() {
        ConnectionOption option = parsed("""
                {"name":"com.acme/desk","remotes":[{"type":"streamable-http","url":"https://desk.acme.com/mcp",
                  "headers":[{"name":"X-Trace","value":"on"},
                             {"name":"X-Region","value":"eu","isRequired":true},
                             {"name":"X-Api-Key","isSecret":true},
                             {"name":"authorization","isRequired":true}]}]}""").getFirst();

        assertThat(spec(option).headers()).containsOnly(Map.entry("X-Region", "eu"),
                Map.entry("X-Api-Key", "${COM_ACME_DESK_X_API_KEY}"),
                Map.entry("authorization", "Bearer ${COM_ACME_DESK_TOKEN}"));
        assertThat(option.environmentNames()).containsExactly("COM_ACME_DESK_X_API_KEY", "COM_ACME_DESK_TOKEN");
    }

    @Test
    void aPackageWithoutAVersionOrAtTheLatestOneIsNotPinned() {
        assertThat(spec(parsed("""
                {"name":"com.acme/files","packages":[{"registryType":"npm","identifier":"@acme/files",
                  "version":"latest","transport":{"type":"stdio"}}]}""").getFirst()).args())
                .containsExactly("-y", "@acme/files");
        assertThat(spec(parsed("""
                {"name":"com.acme/files","packages":[{"registryType":"oci","identifier":"ghcr.io/acme/files",
                  "transport":{"type":"stdio"}}]}""").getFirst()).args())
                .containsExactly("run", "-i", "--rm", "ghcr.io/acme/files");
    }
}

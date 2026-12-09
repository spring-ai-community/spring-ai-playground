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
package org.springaicommunity.playground.service.mcp;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springaicommunity.playground.service.mcp.client.McpTransportType;
import org.springaicommunity.playground.service.secret.SecretEncryptor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class McpConnectionSecretsTest {

    private static final String TOKEN = "c0c9f459ad3246e9f61e73d22436abd9";

    @TempDir
    Path home;

    private McpServerInfoPersistenceService service() throws IOException {
        return new McpServerInfoPersistenceService(this.home, null, null, new SecretEncryptor(this.home));
    }

    private static McpServerInfo http(String name, String headersJson) {
        return new McpServerInfo(McpTransportType.STREAMABLE_HTTP, name, "", 1L, 2L,
                "{\"url\":\"http://127.0.0.1:18282\",\"endpoint\":\"/mcp\",\"headers\":" + headersJson + "}");
    }

    private String savedFile(McpServerInfo info) throws IOException {
        return Files.readString(this.home.resolve("mcp").resolve("save")
                .resolve(info.mcpTransportType() + "-" + info.serverName() + ".json"), StandardCharsets.UTF_8);
    }

    @Test
    void aLiteralBearerTokenIsEncryptedOnDiskAndReadBackAsWritten() throws IOException {
        McpServerInfo info = http("unit-desk", "{\"Authorization\":\"Bearer " + TOKEN + "\"}");

        service().save(info);

        assertThat(savedFile(info)).doesNotContain(TOKEN).contains(SecretEncryptor.SEALED_PREFIX);
        McpServerInfo loaded = service().loads().get(0);
        assertThat(loaded.connectionAsJson()).contains("Bearer " + TOKEN);
        assertThat(loaded).isEqualTo(info);
    }

    @Test
    void referencesAndHeadersThatHoldNoSecretStayReadable() throws IOException {
        McpServerInfo info = http("readable",
                "{\"Authorization\":\"Bearer ${UNIT_DESK_TOKEN}\",\"Accept\":\"application/json\"}");

        service().save(info);

        assertThat(savedFile(info)).contains("${UNIT_DESK_TOKEN}").contains("application/json")
                .doesNotContain(SecretEncryptor.SEALED_PREFIX);
    }

    @Test
    void aLiteralApiKeyInTheEnvironmentOfAStdioServerIsEncrypted() throws IOException {
        McpServerInfo info = new McpServerInfo(McpTransportType.STDIO, "github", "", 1L, 2L,
                "{\"command\":\"npx\",\"args\":[\"server-github\"],\"env\":{\"GITHUB_TOKEN\":\"ghp_" + TOKEN
                        + "\",\"LOG_LEVEL\":\"debug\"}}");

        service().save(info);

        assertThat(savedFile(info)).doesNotContain("ghp_" + TOKEN).contains("debug");
        assertThat(service().loads().get(0).connectionAsJson()).contains("ghp_" + TOKEN);
    }

    @Test
    void aConnectionFileOfAnEarlierReleaseWithAPlainTokenStillLoads() throws IOException {
        Path saveDir = Files.createDirectories(this.home.resolve("mcp").resolve("save"));
        Files.writeString(saveDir.resolve("STREAMABLE_HTTP-legacy.json"), "{\"mcpTransportType\":\"STREAMABLE_HTTP\","
                + "\"serverName\":\"legacy\",\"description\":\"\",\"createTimestamp\":1,\"updateTimestamp\":2,"
                + "\"connectionAsJson\":\"{\\\"url\\\":\\\"http://127.0.0.1:18282\\\",\\\"headers\\\":"
                + "{\\\"Authorization\\\":\\\"Bearer " + TOKEN + "\\\"}}\"}", StandardCharsets.UTF_8);

        List<McpServerInfo> loaded = service().loads();

        assertThat(loaded).singleElement().satisfies(info ->
                assertThat(info.connectionAsJson()).contains("Bearer " + TOKEN));
    }

    @Test
    void aValueSealedWithAnotherKeyLoadsAsBlankInsteadOfBeingSent() throws IOException {
        McpServerInfo info = http("moved", "{\"Authorization\":\"Bearer " + TOKEN + "\"}");
        service().save(info);
        Files.writeString(this.home.resolve(".security").resolve("oauth.salt"), "0123456789abcdef",
                StandardCharsets.UTF_8);

        String connection = service().loads().get(0).connectionAsJson();

        assertThat(connection).doesNotContain(SecretEncryptor.SEALED_PREFIX).contains("\"Authorization\":\"\"");
    }

    @Test
    void aValueThatCannotBeDecryptedIsKeptWhenTheConnectionIsSavedAgain() throws IOException {
        McpServerInfo info = http("kept", "{\"Authorization\":\"Bearer " + TOKEN + "\"}");
        service().save(info);
        Path salt = this.home.resolve(".security").resolve("oauth.salt");
        byte[] originalSalt = Files.readAllBytes(salt);
        Files.writeString(salt, "0123456789abcdef", StandardCharsets.UTF_8);
        McpServerInfoPersistenceService otherKey = service();
        McpServerInfo blank = otherKey.loads().get(0);

        otherKey.save(blank);
        Files.write(salt, originalSalt);

        assertThat(blank.connectionAsJson()).contains("\"Authorization\":\"\"");
        assertThat(service().loads().get(0).connectionAsJson()).contains("Bearer " + TOKEN);
    }

    @Test
    void aValueThatCannotBeDecryptedIsReplacedWhenANewOneIsEntered() throws IOException {
        SecretEncryptor encryptor = new SecretEncryptor(this.home);
        Map<String, String> unreadable = new HashMap<>(Map.of("headers/Authorization", "enc:old"));

        String sealed = McpConnectionSecrets.seal("{\"headers\":{\"Authorization\":\"Bearer " + TOKEN + "\"}}",
                encryptor, unreadable);

        assertThat(sealed).doesNotContain("enc:old").doesNotContain(TOKEN);
        assertThat(unreadable).isEmpty();
        assertThat(McpConnectionSecrets.unseal(sealed, encryptor, "desk")).contains("Bearer " + TOKEN);
    }

    @Test
    void theSavedFileIsReadableByItsOwnerOnly() throws IOException {
        assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
        McpServerInfo info = http("owner-only", "{\"Authorization\":\"Bearer " + TOKEN + "\"}");

        service().save(info);

        Path file = this.home.resolve("mcp").resolve("save").resolve("STREAMABLE_HTTP-owner-only.json");
        assertThat(Files.getPosixFilePermissions(file))
                .isEqualTo(Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
    }

    @Test
    void aConnectionThatIsNotAJsonObjectIsLeftExactlyAsItIs() throws IOException {
        SecretEncryptor encryptor = new SecretEncryptor(this.home);

        assertThat(McpConnectionSecrets.seal(null, encryptor)).isNull();
        assertThat(McpConnectionSecrets.seal(" ", encryptor)).isEqualTo(" ");
        assertThat(McpConnectionSecrets.seal("{not json", encryptor)).isEqualTo("{not json");
        assertThat(McpConnectionSecrets.seal("[\"Bearer " + TOKEN + "\"]", encryptor))
                .isEqualTo("[\"Bearer " + TOKEN + "\"]");
        assertThat(McpConnectionSecrets.unseal("{not json", encryptor, "desk")).isEqualTo("{not json");
    }

    @Test
    void valuesThatAreNotTextAndSectionsThatAreNotObjectsAreNotTouched() throws IOException {
        SecretEncryptor encryptor = new SecretEncryptor(this.home);
        String numericHeader = "{\"headers\":{\"X-Api-Key\":12345678901234567890,\"X-Flag\":true},\"env\":\"none\"}";
        String nothingSecret = "{\"url\":\"https://desk.example/mcp\",\"headers\":{\"Accept\":\"text/plain\"}}";

        assertThat(McpConnectionSecrets.seal(numericHeader, encryptor)).isSameAs(numericHeader);
        assertThat(McpConnectionSecrets.seal(nothingSecret, encryptor)).isSameAs(nothingSecret);
        assertThat(McpConnectionSecrets.unseal(nothingSecret, encryptor, "desk")).isSameAs(nothingSecret);
    }

    @Test
    void sealingASealedConnectionAgainKeepsOneLayerAndUnsealingGivesTheOriginalBack() throws IOException {
        SecretEncryptor encryptor = new SecretEncryptor(this.home);
        String connection = "{\"headers\":{\"Authorization\":\"Bearer " + TOKEN + "\"},\"env\":{\"API_KEY\":\"k\"}}";

        String sealed = McpConnectionSecrets.seal(connection, encryptor);

        assertThat(sealed).doesNotContain(TOKEN).contains(SecretEncryptor.SEALED_PREFIX);
        assertThat(McpConnectionSecrets.seal(sealed, encryptor)).isSameAs(sealed);
        assertThat(McpConnectionSecrets.unseal(sealed, encryptor, "desk")).isEqualTo(connection);
    }
}

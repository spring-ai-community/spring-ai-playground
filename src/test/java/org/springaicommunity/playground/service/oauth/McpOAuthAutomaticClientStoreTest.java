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
package org.springaicommunity.playground.service.oauth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class McpOAuthAutomaticClientStoreTest {

    @TempDir
    Path homeDir;

    @Test
    void aClientFileThatNoLongerParsesIsSkippedAndTheOthersStillLoad() throws Exception {
        OAuthTokenEncryptor encryptor = new OAuthTokenEncryptor(this.homeDir);
        new McpOAuthAutomaticClientStore(this.homeDir, encryptor).save(new McpOAuthAutomaticClient(
                "mcp-streamable_http-Linear", "fingerprint", "https://mcp.linear.app/mcp", "https://mcp.linear.app",
                "https://mcp.linear.app/authorize", "https://mcp.linear.app/token",
                List.of("http://localhost:8282/login/oauth2/code/mcp-streamable_http-Linear"), "client-1", null,
                "none", List.of(), 1L));
        new EncryptedFileDirectory(this.homeDir.resolve("mcp").resolve("oauth-clients"), encryptor)
                .write("mcp-streamable_http-Broken", "{not json");

        McpOAuthAutomaticClientStore reloaded = new McpOAuthAutomaticClientStore(this.homeDir, encryptor);

        assertThat(reloaded.find("mcp-streamable_http-Broken")).isEmpty();
        assertThat(reloaded.find("mcp-streamable_http-Linear")).get()
                .extracting(McpOAuthAutomaticClient::clientId).isEqualTo("client-1");
    }

}

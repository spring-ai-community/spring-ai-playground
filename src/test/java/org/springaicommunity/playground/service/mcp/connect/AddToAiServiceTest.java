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
package org.springaicommunity.playground.service.mcp.connect;

import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.console.ConsoleIdentity;
import org.springaicommunity.playground.service.mcp.McpServerAuthTokenService;
import org.springaicommunity.playground.service.mcp.McpServerAuthTokenService.AccessMode;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AddToAiServiceTest {

    private static final int SERVER_PORT = 18282;
    private static final String TOKEN = "built-in-token";

    private final McpServerAuthTokenService authTokenService = mock(McpServerAuthTokenService.class);

    @Test
    void anOpenBuiltInServerIsOfferedByItsLocalAddressWithNoToken() {
        when(this.authTokenService.accessMode()).thenReturn(AccessMode.NONE);

        AddToAiTarget target = service(new AddToAiProperties(null)).builtInServer(Optional.empty(), true);

        assertThat(target.name()).isEqualTo(AddToAiService.BUILT_IN_SERVER_NAME);
        assertThat(target.url()).isEqualTo("http://localhost:18282/mcp");
        assertThat(target.bearerToken()).isEmpty();
        assertThat(target.tokenRequired()).isFalse();
        assertThat(target.verified()).isTrue();
        assertThat(target.appIcons()).isTrue();
    }

    @Test
    void aLocalBrowserGetsTheBearerTokenOfALockedBuiltInServer() {
        when(this.authTokenService.accessMode()).thenReturn(AccessMode.BEARER_TOKEN);
        when(this.authTokenService.currentToken()).thenReturn(Optional.of(TOKEN));

        AddToAiTarget target = service(new AddToAiProperties(null)).builtInServer(Optional.empty(), true);

        assertThat(target.bearerToken()).contains(TOKEN);
        assertThat(target.tokenRequired()).isTrue();
    }

    @Test
    void aRemoteBrowserLearnsOnlyThatATokenIsNeeded() {
        when(this.authTokenService.accessMode()).thenReturn(AccessMode.BEARER_TOKEN);
        when(this.authTokenService.currentToken()).thenReturn(Optional.of(TOKEN));

        AddToAiTarget target = service(new AddToAiProperties(null)).builtInServer(Optional.empty(), false);

        assertThat(target.bearerToken()).isEmpty();
        assertThat(target.tokenRequired()).isTrue();
    }

    @Test
    void appIconsCanBeTurnedOffByConfiguration() {
        when(this.authTokenService.accessMode()).thenReturn(AccessMode.NONE);

        assertThat(service(new AddToAiProperties(false)).builtInServer(Optional.empty(), true).appIcons()).isFalse();
    }

    @Test
    void theAddressIsTheOneTheBrowserReachedTheAppAt() {
        when(this.authTokenService.accessMode()).thenReturn(AccessMode.NONE);

        AddToAiTarget target = service(new AddToAiProperties(null))
                .builtInServer(Optional.of("https://playground.example.com"), false);

        assertThat(target.url()).as("a published Docker port or a proxy differs from server.port")
                .isEqualTo("https://playground.example.com/mcp");
    }

    @Test
    void aShippedServersConsoleDoesNotOfferItselfAsThePlayground() {
        AddToAiService shipped = new AddToAiService(this.authTokenService, new AddToAiProperties(null),
                ConsoleIdentity.shipped("cafe-desk", "0.1.0", "local"), SERVER_PORT);

        assertThat(shipped.offersBuiltInServer()).isFalse();
        assertThat(service(new AddToAiProperties(null)).offersBuiltInServer()).isTrue();
    }

    private AddToAiService service(AddToAiProperties properties) {
        return new AddToAiService(this.authTokenService, properties, ConsoleIdentity.root(), SERVER_PORT);
    }
}

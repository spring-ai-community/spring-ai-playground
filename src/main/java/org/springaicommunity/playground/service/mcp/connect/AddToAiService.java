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

import org.springaicommunity.playground.service.console.ConsoleIdentity;
import org.springaicommunity.playground.service.mcp.McpServerAuthTokenService;
import org.springaicommunity.playground.service.mcp.McpServerAuthTokenService.AccessMode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class AddToAiService {

    public static final String BUILT_IN_SERVER_NAME = "spring-ai-playground";

    private final McpServerAuthTokenService authTokenService;
    private final AddToAiProperties properties;
    private final ConsoleIdentity consoleIdentity;
    private final int serverPort;

    public AddToAiService(McpServerAuthTokenService authTokenService, AddToAiProperties properties,
            ConsoleIdentity consoleIdentity, @Value("${server.port:8282}") int serverPort) {
        this.authTokenService = authTokenService;
        this.properties = properties;
        this.consoleIdentity = consoleIdentity;
        this.serverPort = serverPort;
    }

    public boolean offersBuiltInServer() {
        return !this.consoleIdentity.shipped();
    }

    public String builtInServerUrl(Optional<String> browserOrigin) {
        return browserOrigin.orElse("http://localhost:" + this.serverPort) + "/mcp";
    }

    public AddToAiTarget builtInServer(Optional<String> browserOrigin, boolean callerIsLocal) {
        boolean tokenRequired = this.authTokenService.accessMode() == AccessMode.BEARER_TOKEN;
        Optional<String> bearerToken = tokenRequired && callerIsLocal
                ? this.authTokenService.currentToken() : Optional.empty();
        return new AddToAiTarget(BUILT_IN_SERVER_NAME, builtInServerUrl(browserOrigin), bearerToken, tokenRequired,
                true, this.properties.appIconsEnabled());
    }
}

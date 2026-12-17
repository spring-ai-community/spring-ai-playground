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
package org.springaicommunity.playground.config;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.oauth.McpClientRegistrationRepository;
import org.springaicommunity.playground.service.oauth.McpOAuthAutomaticRegistrationService;
import org.springaicommunity.playground.service.oauth.OAuthClientRegistrations;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.oauth2.client.endpoint.OAuth2AuthorizationCodeGrantRequest;
import org.springframework.security.oauth2.client.endpoint.OAuth2RefreshTokenGrantRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2RefreshToken;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationExchange;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationResponse;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SecurityConfigResourceIndicatorTest {

    private static final String AUTOMATIC_ID = "mcp-streamable_http-Linear";
    private static final String MANUAL_ID = "mcp-streamable_http-Gmail";
    private static final String RESOURCE = "https://mcp.linear.app/mcp";

    private static ClientRegistration registration(String registrationId, String tokenUri) {
        return ClientRegistration.withRegistrationId(registrationId)
                .clientId("client-1")
                .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri(OAuthClientRegistrations.REDIRECT_URI_TEMPLATE)
                .authorizationUri("https://auth.example.com/authorize")
                .tokenUri(tokenUri)
                .build();
    }

    private static McpOAuthAutomaticRegistrationService automaticRegistration() {
        McpOAuthAutomaticRegistrationService automaticRegistration = mock(McpOAuthAutomaticRegistrationService.class);
        when(automaticRegistration.resourceIndicator(AUTOMATIC_ID)).thenReturn(Optional.of(RESOURCE));
        when(automaticRegistration.resourceIndicator(MANUAL_ID)).thenReturn(Optional.empty());
        return automaticRegistration;
    }

    private static OAuth2AuthorizationRequest resolve(String registrationId) {
        McpClientRegistrationRepository repository = new McpClientRegistrationRepository();
        repository.register(registration(registrationId, "https://auth.example.com/token"));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/oauth2/authorization/" + registrationId);
        request.setServletPath("/oauth2/authorization/" + registrationId);
        return SecurityConfig.authorizationRequestResolver(repository, automaticRegistration()).resolve(request);
    }

    @Test
    void automaticallyRegisteredServerGetsTheResourceOnTheAuthorizationRequest() {
        OAuth2AuthorizationRequest automatic = resolve(AUTOMATIC_ID);
        assertThat(automatic.getAdditionalParameters()).containsEntry(SecurityConfig.RESOURCE_PARAMETER, RESOURCE);
        assertThat(automatic.getAuthorizationRequestUri()).contains("resource=");

        OAuth2AuthorizationRequest manual = resolve(MANUAL_ID);
        assertThat(manual.getAdditionalParameters()).doesNotContainKey(SecurityConfig.RESOURCE_PARAMETER);
    }

    @Test
    void tokenAndRefreshRequestsCarryTheResource() throws Exception {
        List<String> tokenBodies = new CopyOnWriteArrayList<>();
        HttpServer tokenServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        tokenServer.createContext("/token", exchange -> {
            tokenBodies.add(URLDecoder.decode(new String(exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8), StandardCharsets.UTF_8));
            byte[] body = "{\"access_token\":\"a\",\"token_type\":\"Bearer\",\"expires_in\":3600}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        tokenServer.start();
        try {
            String tokenUri = "http://127.0.0.1:" + tokenServer.getAddress().getPort() + "/token";
            ClientRegistration automatic = registration(AUTOMATIC_ID, tokenUri);
            OAuth2AuthorizationRequest authorizationRequest = OAuth2AuthorizationRequest.authorizationCode()
                    .authorizationUri("https://auth.example.com/authorize")
                    .clientId("client-1")
                    .redirectUri("http://localhost:8282/login/oauth2/code/" + AUTOMATIC_ID)
                    .state("state-1")
                    .build();
            OAuth2AuthorizationResponse authorizationResponse = OAuth2AuthorizationResponse.success("code-1")
                    .redirectUri("http://localhost:8282/login/oauth2/code/" + AUTOMATIC_ID)
                    .state("state-1")
                    .build();
            SecurityConfig.authorizationCodeTokenClient(automaticRegistration()).getTokenResponse(
                    new OAuth2AuthorizationCodeGrantRequest(automatic,
                            new OAuth2AuthorizationExchange(authorizationRequest, authorizationResponse)));
            SecurityConfig.refreshTokenClient(automaticRegistration()).getTokenResponse(
                    new OAuth2RefreshTokenGrantRequest(automatic,
                            new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "old",
                                    Instant.now().minusSeconds(120), Instant.now().minusSeconds(60)),
                            new OAuth2RefreshToken("refresh-1", Instant.now().minusSeconds(120))));
            SecurityConfig.refreshTokenClient(automaticRegistration()).getTokenResponse(
                    new OAuth2RefreshTokenGrantRequest(registration(MANUAL_ID, tokenUri),
                            new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "old",
                                    Instant.now().minusSeconds(120), Instant.now().minusSeconds(60)),
                            new OAuth2RefreshToken("refresh-1", Instant.now().minusSeconds(120))));
        } finally {
            tokenServer.stop(0);
        }

        assertThat(tokenBodies).hasSize(3);
        assertThat(tokenBodies.get(0)).contains("grant_type=authorization_code").contains("resource=" + RESOURCE);
        assertThat(tokenBodies.get(1)).contains("grant_type=refresh_token").contains("resource=" + RESOURCE);
        assertThat(tokenBodies.get(2)).contains("grant_type=refresh_token").doesNotContain("resource=");
    }
}

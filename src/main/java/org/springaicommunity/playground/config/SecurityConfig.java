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

import com.vaadin.flow.spring.security.VaadinSecurityConfigurer;
import org.springaicommunity.playground.SpringAiPlaygroundOptions;
import org.springaicommunity.playground.service.console.ConsoleAccessService;
import org.springaicommunity.playground.service.mcp.McpServerAuthTokenService;
import org.springaicommunity.playground.service.mcp.bundle.BundleReadiness;
import org.springaicommunity.playground.service.oauth.McpClientRegistrationRepository;
import org.springaicommunity.playground.service.oauth.McpOAuthAutomaticRegistrationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.endpoint.AbstractOAuth2AuthorizationGrantRequest;
import org.springframework.security.oauth2.client.endpoint.RestClientAuthorizationCodeTokenResponseClient;
import org.springframework.security.oauth2.client.endpoint.RestClientRefreshTokenTokenResponseClient;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestRedirectFilter;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    static final String RESOURCE_PARAMETER = "resource";

    @Bean
    SecurityFilterChain mcpClientSecurityFilterChain(HttpSecurity http,
            McpServerAuthTokenService authTokenService, BundleReadiness bundleReadiness, UiProperties uiProperties,
            McpClientRegistrationRepository clientRegistrationRepository,
            McpOAuthAutomaticRegistrationService automaticRegistration,
            ConsoleAccessService consoleAccessService, SpringAiPlaygroundOptions playgroundOptions,
            @Value("${spring.ai.playground.desktop.shutdown-token:}") String shutdownToken,
            @Value("${server.address:}") String serverAddress) throws Exception {
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers("/mcp", "/mcp/**", "/sse", "/sse/**", "/actuator/**",
                        "/oauth2/authorization/**", "/login/oauth2/code/**",
                        "/ace-builds/**")
                .permitAll()
                .anyRequest().permitAll());

        http.csrf(csrf -> csrf.disable());

        http.addFilterBefore(new McpServerCorsFilter(playgroundOptions.mcpServer().cors(), authTokenService,
                serverAddress), OAuth2AuthorizationRequestRedirectFilter.class);
        http.addFilterBefore(new UiAccessFilter(uiProperties), AuthorizationFilter.class);
        http.addFilterBefore(new ConsoleAccessFilter(uiProperties, consoleAccessService),
                OAuth2AuthorizationRequestRedirectFilter.class);
        http.addFilterBefore(new BundleReadinessFilter(bundleReadiness), AuthorizationFilter.class);
        http.addFilterBefore(new McpServerAuthTokenFilter(authTokenService), AuthorizationFilter.class);
        http.addFilterBefore(new ShutdownRequestFilter(shutdownToken), AuthorizationFilter.class);

        http.oauth2Client(client -> client.authorizationCodeGrant(grant -> grant
                .authorizationRequestResolver(authorizationRequestResolver(clientRegistrationRepository,
                        automaticRegistration))
                .accessTokenResponseClient(authorizationCodeTokenClient(automaticRegistration))));

        http.with(VaadinSecurityConfigurer.vaadin(), configurer -> {
            configurer.enableCsrfConfiguration(false);
            configurer.enableAuthorizedRequestsConfiguration(false);
        });

        return http.build();
    }

    @Bean
    OAuth2AuthorizedClientManager mcpAuthorizedClientManager(ClientRegistrationRepository clientRegistrationRepository,
            OAuth2AuthorizedClientService authorizedClientService,
            McpOAuthAutomaticRegistrationService automaticRegistration) {
        AuthorizedClientServiceOAuth2AuthorizedClientManager manager =
                new AuthorizedClientServiceOAuth2AuthorizedClientManager(clientRegistrationRepository,
                        authorizedClientService);
        manager.setAuthorizedClientProvider(OAuth2AuthorizedClientProviderBuilder.builder()
                .authorizationCode()
                .refreshToken(refresh -> refresh.accessTokenResponseClient(refreshTokenClient(automaticRegistration)))
                .build());
        return manager;
    }

    static DefaultOAuth2AuthorizationRequestResolver authorizationRequestResolver(
            ClientRegistrationRepository clientRegistrationRepository,
            McpOAuthAutomaticRegistrationService automaticRegistration) {
        DefaultOAuth2AuthorizationRequestResolver resolver = new DefaultOAuth2AuthorizationRequestResolver(
                clientRegistrationRepository,
                OAuth2AuthorizationRequestRedirectFilter.DEFAULT_AUTHORIZATION_REQUEST_BASE_URI);
        resolver.setAuthorizationRequestCustomizer(builder -> builder.attributes(attributes -> {
            if (attributes.get(OAuth2ParameterNames.REGISTRATION_ID) instanceof String registrationId) {
                automaticRegistration.resourceIndicator(registrationId).ifPresent(resource ->
                        builder.additionalParameters(parameters -> parameters.put(RESOURCE_PARAMETER, resource)));
            }
        }));
        return resolver;
    }

    static RestClientAuthorizationCodeTokenResponseClient authorizationCodeTokenClient(
            McpOAuthAutomaticRegistrationService automaticRegistration) {
        RestClientAuthorizationCodeTokenResponseClient client = new RestClientAuthorizationCodeTokenResponseClient();
        client.addParametersConverter(grantRequest -> resourceParameters(grantRequest, automaticRegistration));
        return client;
    }

    static RestClientRefreshTokenTokenResponseClient refreshTokenClient(
            McpOAuthAutomaticRegistrationService automaticRegistration) {
        RestClientRefreshTokenTokenResponseClient client = new RestClientRefreshTokenTokenResponseClient();
        client.addParametersConverter(grantRequest -> resourceParameters(grantRequest, automaticRegistration));
        return client;
    }

    private static MultiValueMap<String, String> resourceParameters(
            AbstractOAuth2AuthorizationGrantRequest grantRequest,
            McpOAuthAutomaticRegistrationService automaticRegistration) {
        MultiValueMap<String, String> parameters = new LinkedMultiValueMap<>();
        automaticRegistration.resourceIndicator(grantRequest.getClientRegistration().getRegistrationId())
                .ifPresent(resource -> parameters.add(RESOURCE_PARAMETER, resource));
        return parameters;
    }
}

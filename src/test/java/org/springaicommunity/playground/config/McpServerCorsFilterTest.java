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

import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.SpringAiPlaygroundOptions.Cors;
import org.springaicommunity.playground.service.mcp.McpServerAuthTokenService;
import org.springaicommunity.playground.service.mcp.McpServerAuthTokenService.AccessMode;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class McpServerCorsFilterTest {

    private static final String INSPECTOR_ORIGIN = "https://aljal.kr";

    private static McpServerCorsFilter filter(Cors cors, AccessMode accessMode) {
        McpServerAuthTokenService authTokenService = mock(McpServerAuthTokenService.class);
        when(authTokenService.accessMode()).thenReturn(accessMode);
        return new McpServerCorsFilter(cors, authTokenService);
    }

    private static MockHttpServletRequest request(String method, String path, String origin) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setServerName("127.0.0.1");
        request.setServerPort(8282);
        request.addHeader(HttpHeaders.HOST, "127.0.0.1:8282");
        if (origin != null) request.addHeader(HttpHeaders.ORIGIN, origin);
        return request;
    }

    private static McpServerCorsFilter loopbackFilter(Cors cors, AccessMode accessMode) {
        McpServerAuthTokenService authTokenService = mock(McpServerAuthTokenService.class);
        when(authTokenService.accessMode()).thenReturn(accessMode);
        return new McpServerCorsFilter(cors, authTokenService, "127.0.0.1");
    }

    private static MockHttpServletRequest rebound(String method, String origin) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/mcp");
        request.setServerName("evil.example");
        request.setServerPort(8282);
        request.addHeader(HttpHeaders.HOST, "evil.example:8282");
        if (origin != null) request.addHeader(HttpHeaders.ORIGIN, origin);
        return request;
    }

    private static MockHttpServletRequest preflight(String origin) {
        MockHttpServletRequest request = request("OPTIONS", "/mcp", origin);
        request.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST");
        request.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization, content-type");
        return request;
    }

    private static MockHttpServletResponse run(McpServerCorsFilter corsFilter, MockHttpServletRequest request,
            MockFilterChain chain) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        corsFilter.doFilter(request, response, chain);
        return response;
    }

    @Test
    void tokenProtectedServerAnswersAnyOriginPreflightWithoutReachingTheTokenCheck() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = run(filter(new Cors(null, null), AccessMode.BEARER_TOKEN),
                preflight(INSPECTOR_ORIGIN), chain);

        assertThat(response.getStatus()).isEqualTo(204);
        assertThat(chain.getRequest()).isNull();
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isEqualTo(INSPECTOR_ORIGIN);
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS))
                .contains("Authorization", "Mcp-Session-Id", "Mcp-Protocol-Version", "Last-Event-ID",
                        "Mcp-Method", "Mcp-Name");
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS)).contains("POST", "DELETE");
        assertThat(response.getHeaders(HttpHeaders.VARY)).contains(HttpHeaders.ORIGIN);
    }

    @Test
    void tokenProtectedServerExposesSessionAndChallengeHeadersOnActualRequests() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = run(filter(new Cors(null, null), AccessMode.BEARER_TOKEN),
                request("POST", "/mcp", INSPECTOR_ORIGIN), chain);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isEqualTo(INSPECTOR_ORIGIN);
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS))
                .contains("Mcp-Session-Id", "WWW-Authenticate");
    }

    @Test
    void openServerRejectsCrossOriginCallsByDefault() throws Exception {
        McpServerCorsFilter corsFilter = filter(new Cors(null, null), AccessMode.NONE);

        MockFilterChain preflightChain = new MockFilterChain();
        MockHttpServletResponse preflightResponse = run(corsFilter, preflight("https://evil.example"), preflightChain);
        assertThat(preflightResponse.getStatus()).isEqualTo(403);
        assertThat(preflightChain.getRequest()).isNull();

        MockFilterChain postChain = new MockFilterChain();
        MockHttpServletResponse postResponse = run(corsFilter,
                request("POST", "/mcp", "https://evil.example"), postChain);
        assertThat(postResponse.getStatus()).isEqualTo(403);
        assertThat(postChain.getRequest()).isNull();
        assertThat(postResponse.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isNull();
    }

    @Test
    void openServerStillServesSameOriginAndOriginlessCallers() throws Exception {
        McpServerCorsFilter corsFilter = filter(new Cors(null, null), AccessMode.NONE);

        MockFilterChain sameOriginChain = new MockFilterChain();
        run(corsFilter, request("POST", "/mcp", "http://127.0.0.1:8282"), sameOriginChain);
        assertThat(sameOriginChain.getRequest()).isNotNull();

        MockFilterChain originlessChain = new MockFilterChain();
        run(corsFilter, request("POST", "/mcp", null), originlessChain);
        assertThat(originlessChain.getRequest()).isNotNull();
    }

    @Test
    void openServerRejectsADnsRebindingOriginThatMatchesTheHost() throws Exception {
        McpServerCorsFilter corsFilter = filter(new Cors(null, null), AccessMode.NONE);

        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = run(corsFilter, rebound("POST", "http://evil.example:8282"), chain);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(chain.getRequest()).isNull();
    }

    @Test
    void openServerBoundToLoopbackRejectsAForeignHostEvenWithoutAnOrigin() throws Exception {
        McpServerCorsFilter corsFilter = loopbackFilter(new Cors(null, null), AccessMode.NONE);

        MockFilterChain foreignChain = new MockFilterChain();
        MockHttpServletResponse foreign = run(corsFilter, rebound("POST", null), foreignChain);
        assertThat(foreign.getStatus()).isEqualTo(403);
        assertThat(foreignChain.getRequest()).isNull();

        MockFilterChain localChain = new MockFilterChain();
        run(corsFilter, request("POST", "/mcp", null), localChain);
        assertThat(localChain.getRequest()).isNotNull();

        MockHttpServletRequest localhost = new MockHttpServletRequest("POST", "/mcp");
        localhost.addHeader(HttpHeaders.HOST, "localhost:8282");
        localhost.addHeader(HttpHeaders.ORIGIN, "http://localhost:8282");
        MockFilterChain localhostChain = new MockFilterChain();
        run(corsFilter, localhost, localhostChain);
        assertThat(localhostChain.getRequest()).isNotNull();
    }

    @Test
    void openServerBoundToLoopbackAcceptsTheHostOfAListedOrigin() throws Exception {
        McpServerCorsFilter corsFilter = loopbackFilter(new Cors(null, List.of("http://evil.example:8282")),
                AccessMode.NONE);

        MockFilterChain chain = new MockFilterChain();
        run(corsFilter, rebound("POST", null), chain);

        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void tokenProtectedServerKeepsAcceptingForeignHostsAndOrigins() throws Exception {
        McpServerCorsFilter corsFilter = loopbackFilter(new Cors(null, null), AccessMode.BEARER_TOKEN);

        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = run(corsFilter, rebound("POST", "http://evil.example:8282"), chain);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isEqualTo("http://evil.example:8282");
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS)).isNull();
    }

    @Test
    void openServerAllowsListedOriginsOnly() throws Exception {
        McpServerCorsFilter corsFilter = filter(new Cors(null, List.of(" https://Aljal.kr/ ")), AccessMode.NONE);

        MockHttpServletResponse listed = run(corsFilter, preflight(INSPECTOR_ORIGIN), new MockFilterChain());
        assertThat(listed.getStatus()).isEqualTo(204);
        assertThat(listed.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isEqualTo(INSPECTOR_ORIGIN);

        MockHttpServletResponse unlisted = run(corsFilter, preflight("https://other.example"), new MockFilterChain());
        assertThat(unlisted.getStatus()).isEqualTo(403);
    }

    @Test
    void listedOriginsAlsoNarrowATokenProtectedServer() throws Exception {
        McpServerCorsFilter corsFilter = filter(new Cors(null, List.of(INSPECTOR_ORIGIN)), AccessMode.BEARER_TOKEN);

        assertThat(corsFilter.originAllowed(INSPECTOR_ORIGIN)).isTrue();
        assertThat(corsFilter.originAllowed("https://other.example")).isFalse();
    }

    @Test
    void wildcardEntryOpensAnOpenServerToEveryOrigin() {
        McpServerCorsFilter corsFilter = filter(new Cors(null, List.of("*")), AccessMode.NONE);

        assertThat(corsFilter.originAllowed("https://anything.example")).isTrue();
    }

    @Test
    void disabledFilterLeavesEveryRequestUntouched() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = run(filter(new Cors(false, null), AccessMode.BEARER_TOKEN),
                preflight(INSPECTOR_ORIGIN), chain);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isNull();
    }

    @Test
    void pathsOutsideTheMcpEndpointsAreIgnored() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = run(filter(new Cors(null, null), AccessMode.NONE),
                request("POST", "/agentic-chat", "https://evil.example"), chain);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void sameOriginComparesAuthorityWithTheHostHeader() {
        assertThat(McpServerCorsFilter.sameOrigin("http://127.0.0.1:8282", "127.0.0.1:8282")).isTrue();
        assertThat(McpServerCorsFilter.sameOrigin("http://LOCALHOST:8282", "localhost:8282")).isTrue();
        assertThat(McpServerCorsFilter.sameOrigin("http://127.0.0.1:9999", "127.0.0.1:8282")).isFalse();
        assertThat(McpServerCorsFilter.sameOrigin("null", "127.0.0.1:8282")).isFalse();
        assertThat(McpServerCorsFilter.sameOrigin("http://127.0.0.1:8282", null)).isFalse();
    }
}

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

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.console.ConsoleAccessService;
import org.springaicommunity.playground.service.console.ConsoleAccessService.Mode;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConsoleAccessFilterTest {

    private static final String COOKIE = "saip-ui-cafe-desk";

    private final ConsoleAccessService accessService = mock(ConsoleAccessService.class);

    private ConsoleAccessFilter filter(Mode mode) {
        when(this.accessService.mode()).thenReturn(mode);
        when(this.accessService.cookieName()).thenReturn(COOKIE);
        when(this.accessService.validSession("good")).thenReturn(true);
        return new ConsoleAccessFilter(new UiProperties(true, null), this.accessService);
    }

    @Test
    void openScreensPassStraightThrough() throws Exception {
        MockFilterChain chain = new MockFilterChain();

        filter(Mode.OPEN).doFilter(request("GET", "/tool-studio", null), new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void aLockedScreenSendsTheBrowserToTheLoginPageAndKeepsThePathAndQueryItWanted() throws Exception {
        MockHttpServletResponse plain = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter(Mode.TOKEN).doFilter(request("GET", "/observability", null), plain, chain);
        MockHttpServletResponse deepLink = new MockHttpServletResponse();
        MockHttpServletRequest chat = request("GET", "/agentic-chat", null);
        chat.setQueryString("conv=Chat-12");
        chat.setParameter("conv", "Chat-12");
        filter(Mode.TOKEN).doFilter(chat, deepLink, new MockFilterChain());

        assertThat(chain.getRequest()).isNull();
        assertThat(plain.getStatus()).isEqualTo(302);
        assertThat(plain.getRedirectedUrl()).isEqualTo("/ui/login?next=%2Fobservability");
        assertThat(plain.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        assertThat(deepLink.getRedirectedUrl()).isEqualTo("/ui/login?next=%2Fagentic-chat%3Fconv%3DChat-12");
    }

    @Test
    void aLockedFrameworkRequestAnswersUnauthorized() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockHttpServletRequest uidl = request("POST", "/", null);
        uidl.setQueryString("v-r=uidl");
        uidl.setParameter("v-r", "uidl");
        MockHttpServletResponse initResponse = new MockHttpServletResponse();
        MockHttpServletRequest init = request("GET", "/", null);
        init.setQueryString("v-r=init");
        init.setParameter("v-r", "init");

        filter(Mode.TOKEN).doFilter(uidl, response, new MockFilterChain());
        filter(Mode.TOKEN).doFilter(init, initResponse, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).isEqualTo(ConsoleAccessFilter.UNAUTHENTICATED_BODY);
        assertThat(initResponse.getStatus()).isEqualTo(401);
    }

    @Test
    void onlyThisInstancesSessionCookieOpensTheScreens() throws Exception {
        MockFilterChain good = new MockFilterChain();
        filter(Mode.TOKEN).doFilter(request("GET", "/", new Cookie(COOKIE, "good")),
                new MockHttpServletResponse(), good);
        MockFilterChain stale = new MockFilterChain();
        MockHttpServletResponse staleResponse = new MockHttpServletResponse();
        filter(Mode.TOKEN).doFilter(request("GET", "/", new Cookie(COOKIE, "stale")), staleResponse, stale);
        MockFilterChain neighbour = new MockFilterChain();
        filter(Mode.TOKEN).doFilter(request("GET", "/", new Cookie("saip-ui-bike-desk", "good")),
                new MockHttpServletResponse(), neighbour);

        assertThat(good.getRequest()).isNotNull();
        assertThat(stale.getRequest()).isNull();
        assertThat(staleResponse.getStatus()).isEqualTo(302);
        assertThat(neighbour.getRequest()).as("another instance's cookie on the same host").isNull();
    }

    @Test
    void theMcpActuatorTokenPageAndStaticPathsAreNeverLocked() throws Exception {
        for (String path : new String[] {"/mcp", "/sse", "/actuator/health", "/ui/login", "/ui/logout",
                "/ui/enter", "/ui/handoff", "/VAADIN/build/app.js", "/icons/icon.png", "/sw.js",
                "/offline.html"}) {
            MockFilterChain chain = new MockFilterChain();
            filter(Mode.TOKEN).doFilter(request("GET", path, null), new MockHttpServletResponse(), chain);
            assertThat(chain.getRequest()).as(path).isNotNull();
        }
    }

    @Test
    void theOAuthSignInOfAnMcpConnectionNeedsTheConsoleSessionOnALockedServer() throws Exception {
        for (String path : new String[] {"/oauth2/authorization/mcp-streamable_http-Linear",
                "/login/oauth2/code/mcp-streamable_http-Linear"}) {
            MockHttpServletResponse stranger = new MockHttpServletResponse();
            MockFilterChain strangerChain = new MockFilterChain();
            filter(Mode.TOKEN).doFilter(request("GET", path, null), stranger, strangerChain);

            MockHttpServletRequest signIn = request("GET", path, new Cookie(COOKIE, "good"));
            MockHttpSession authorizationRequest = new MockHttpSession();
            signIn.setSession(authorizationRequest);
            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain chain = new MockFilterChain();
            filter(Mode.TOKEN).doFilter(signIn, response, chain);

            assertThat(strangerChain.getRequest()).as(path + " without the console session").isNull();
            assertThat(stranger.getRedirectedUrl()).as(path).startsWith(ConsoleAccessService.LOGIN_PATH);
            assertThat(chain.getRequest()).as(path + " with the console session").isNotNull();
            assertThat(authorizationRequest.isInvalid()).as(path + " keeps the pending authorization request")
                    .isFalse();
        }
    }

    @Test
    void aFrameworkRequestOnAnOAuthPathIsStillLocked() throws Exception {
        MockHttpServletRequest framework = request("POST", "/login/oauth2/code/mcp-streamable_http-Linear", null);
        framework.setParameter("v-r", "uidl");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter(Mode.TOKEN).doFilter(framework, response, chain);

        assertThat(chain.getRequest()).isNull();
        assertThat(response.getStatus()).isEqualTo(401);
    }

    @Test
    void theConsoleLaunchAndUnknownUiPathsStayLocked() throws Exception {
        for (String path : new String[] {"/ui/console/cafe-desk", "/ui/anything-else", "/VAADIN/push"}) {
            MockFilterChain chain = new MockFilterChain();
            filter(Mode.TOKEN).doFilter(request("GET", path, null), new MockHttpServletResponse(), chain);
            assertThat(chain.getRequest()).as(path).isNull();
        }
    }

    @Test
    void aFrameworkRequestIsLockedOnEveryPathIncludingTheStaticAndActuatorOnes() throws Exception {
        for (String path : new String[] {"/VAADIN/build/zz", "/icons/zz", "/sw.js", "/actuator/zz",
                "/manifest.webmanifest"}) {
            for (String type : new String[] {"uidl", "heartbeat", "push", "init"}) {
                MockHttpServletRequest framework = request("POST", path, null);
                framework.setQueryString("v-r=" + type);
                framework.setParameter("v-r", type);
                MockHttpServletResponse response = new MockHttpServletResponse();
                MockFilterChain chain = new MockFilterChain();

                filter(Mode.TOKEN).doFilter(framework, response, chain);

                assertThat(chain.getRequest()).as(path + " " + type).isNull();
                assertThat(response.getStatus()).as(path + " " + type).isEqualTo(401);
            }
        }
    }

    @Test
    void anUnlockedFrameworkRequestStillPassesOnAStaticPath() throws Exception {
        MockHttpServletRequest framework = request("POST", "/VAADIN/build/zz", new Cookie(COOKIE, "good"));
        framework.setParameter("v-r", "uidl");
        MockFilterChain chain = new MockFilterChain();

        filter(Mode.TOKEN).doFilter(framework, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void aHeartbeatIsCheckedWithoutCountingAsActivity() throws Exception {
        ConsoleAccessFilter filter = filter(Mode.TOKEN);
        when(this.accessService.knownSession("good")).thenReturn(true);
        MockHttpServletRequest heartbeat = request("POST", "/", new Cookie(COOKIE, "good"));
        heartbeat.setParameter("v-r", "heartbeat");
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(heartbeat, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isNotNull();
        verify(this.accessService).knownSession("good");
        verify(this.accessService, never()).validSession("good");
    }

    @Test
    void aRequestWithoutAValidUnlockEndsTheScreenSessionItCarries() throws Exception {
        MockHttpServletRequest stale = request("POST", "/", new Cookie(COOKIE, "stale"));
        stale.setParameter("v-r", "uidl");
        MockHttpSession screens = new MockHttpSession();
        stale.setSession(screens);
        MockHttpServletRequest unlocked = request("GET", "/", new Cookie(COOKIE, "good"));
        MockHttpSession kept = new MockHttpSession();
        unlocked.setSession(kept);

        filter(Mode.TOKEN).doFilter(stale, new MockHttpServletResponse(), new MockFilterChain());
        filter(Mode.TOKEN).doFilter(unlocked, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(screens.isInvalid()).isTrue();
        assertThat(kept.isInvalid()).isFalse();
    }

    @Test
    void aHeadlessServerLeavesTheGateToTheUiAccessFilter() throws Exception {
        when(this.accessService.mode()).thenReturn(Mode.TOKEN);
        ConsoleAccessFilter headless = new ConsoleAccessFilter(new UiProperties(false, null), this.accessService);
        MockFilterChain chain = new MockFilterChain();

        headless.doFilter(request("GET", "/", null), new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isNotNull();
    }

    private static MockHttpServletRequest request(String method, String path, Cookie cookie) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setServletPath(path);
        request.setRequestURI(path);
        request.addHeader(HttpHeaders.ACCEPT, "text/html,application/xhtml+xml");
        if (cookie != null) request.setCookies(cookie);
        return request;
    }

}

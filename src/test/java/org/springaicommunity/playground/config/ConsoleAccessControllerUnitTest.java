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
import org.springaicommunity.playground.service.console.ConsoleAccessService.LoginOutcome;
import org.springaicommunity.playground.service.console.ConsoleAccessService.Mode;
import org.springaicommunity.playground.service.console.ConsoleAccessService.ReturnLink;
import org.springaicommunity.playground.service.console.ConsoleIdentity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConsoleAccessControllerUnitTest {

    private final ConsoleAccessService accessService = mock(ConsoleAccessService.class);
    private final ConsoleAccessController controller = new ConsoleAccessController(this.accessService,
            ConsoleIdentity.shipped("cafe-desk", "0.2.0", "local"));

    private MockHttpServletRequest request() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/ui/enter");
        request.addHeader(HttpHeaders.HOST, "localhost:18282");
        request.setRemoteAddr("10.0.0.7");
        return request;
    }

    private void mode(Mode mode) {
        when(this.accessService.mode()).thenReturn(mode);
        when(this.accessService.handoffAllowed()).thenReturn(true);
        when(this.accessService.cookieName()).thenReturn("saip-ui-cafe-desk");
        when(this.accessService.backCookieName()).thenReturn("saip-back-cafe-desk");
    }

    @Test
    void anOpenServerRemembersOnlyALoopbackReturnLinkAndKeepsNoServerState() {
        mode(Mode.OPEN);

        ResponseEntity<String> local = this.controller.enter(null, "http://localhost:8282", request());
        ResponseEntity<String> foreign = this.controller.enter(null, "https://evil.example/phish", request());

        assertThat(local.getHeaders().getFirst(HttpHeaders.LOCATION)).isEqualTo("/");
        assertThat(local.getHeaders().get(HttpHeaders.SET_COOKIE)).singleElement().asString()
                .startsWith("saip-back-cafe-desk=http%3A%2F%2Flocalhost%3A8282;").contains("HttpOnly")
                .doesNotContain("Max-Age");
        assertThat(foreign.getHeaders().get(HttpHeaders.SET_COOKIE)).singleElement().asString()
                .startsWith("saip-back-cafe-desk=;").contains("Max-Age=0");
        verify(this.accessService, never()).openSession(any());
        verify(this.accessService, never()).issueCode(any());
    }

    @Test
    void anOpenServerAnswersAHandoffWithAPlainEntryUrlAndNoCode() {
        mode(Mode.OPEN);

        Map<String, Object> local = this.controller.handoff(Map.of("backUrl", "http://127.0.0.1:56511"),
                request()).getBody();
        Map<String, Object> foreign = this.controller.handoff(Map.of("backUrl", "https://evil.example"),
                request()).getBody();

        assertThat(local).containsOnlyKeys(ConsoleAccessService.HANDOFF_URL);
        assertThat(local.get(ConsoleAccessService.HANDOFF_URL))
                .isEqualTo("http://localhost:18282/ui/enter?back=http%3A%2F%2F127.0.0.1%3A56511");
        assertThat(foreign.get(ConsoleAccessService.HANDOFF_URL)).isEqualTo("http://localhost:18282/ui/enter");
        verify(this.accessService, never()).issueCode(any());
    }

    @Test
    void aLockedServerIssuesACodeAndRefusesWhenNoTokenIsConfigured() {
        mode(Mode.TOKEN);
        when(this.accessService.issueCode(new ReturnLink("https://root.example.com"))).thenReturn("code-1");

        Map<String, Object> answer = this.controller.handoff(Map.of("backUrl", "https://root.example.com"),
                request()).getBody();
        when(this.accessService.handoffAllowed()).thenReturn(false);
        ResponseEntity<Map<String, Object>> refused = this.controller.handoff(Map.of(), request());

        assertThat(answer).containsEntry(ConsoleAccessService.HANDOFF_CODE, "code-1")
                .containsEntry(ConsoleAccessService.HANDOFF_URL, "http://localhost:18282/ui/enter?code=code-1")
                .containsEntry(ConsoleAccessService.HANDOFF_EXPIRES, 60L);
        assertThat(refused.getStatusCode().value()).isEqualTo(403);
    }

    @Test
    void aServerLockedWithoutATokenExplainsHowToUnlockInsteadOfAskingForOne() {
        mode(Mode.TOKEN);
        when(this.accessService.handoffAllowed()).thenReturn(false);
        when(this.accessService.login("anything", "10.0.0.7")).thenReturn(LoginOutcome.REJECTED);

        ResponseEntity<String> page = this.controller.loginPage("/");
        ResponseEntity<String> attempt = this.controller.login("anything", "/", request());

        assertThat(page.getStatusCode().value()).isEqualTo(503);
        assertThat(page.getBody()).contains("no token is configured").contains("spring.ai.playground.ui.access=open")
                .doesNotContain("<form");
        assertThat(attempt.getBody()).contains("no token is configured");
    }

    @Test
    void tooManyWrongTokensAnswerTooManyRequests() {
        mode(Mode.TOKEN);
        when(this.accessService.login("nope", "10.0.0.7")).thenReturn(LoginOutcome.REJECTED, LoginOutcome.THROTTLED);

        ResponseEntity<String> rejected = this.controller.login("nope", "/", request());
        ResponseEntity<String> throttled = this.controller.login("nope", "/", request());

        assertThat(rejected.getStatusCode().value()).isEqualTo(401);
        assertThat(rejected.getBody()).contains("That token does not match.");
        assertThat(throttled.getStatusCode().value()).isEqualTo(429);
        assertThat(throttled.getBody()).contains("Too many attempts");
        assertThat(throttled.getHeaders().get(HttpHeaders.SET_COOKIE)).isNull();
    }

    @Test
    void unlockingSetsABrowserSessionCookieAndLockingEndsTheSession() {
        mode(Mode.TOKEN);
        when(this.accessService.login("right", "10.0.0.7")).thenReturn(LoginOutcome.ACCEPTED);
        when(this.accessService.openSession(ReturnLink.NONE)).thenReturn("session-1");

        ResponseEntity<String> unlocked = this.controller.login("right", "/agentic-chat?conv=Chat-1", request());
        MockHttpServletRequest lockRequest = request();
        lockRequest.setCookies(new Cookie("saip-ui-cafe-desk", "session-1"));
        MockHttpSession screens = new MockHttpSession();
        lockRequest.setSession(screens);
        ResponseEntity<String> locked = this.controller.logout(lockRequest);

        assertThat(unlocked.getHeaders().getFirst(HttpHeaders.LOCATION)).isEqualTo("/agentic-chat?conv=Chat-1");
        assertThat(unlocked.getHeaders().get(HttpHeaders.SET_COOKIE)).singleElement().asString()
                .isEqualTo("saip-ui-cafe-desk=session-1; Path=/; HttpOnly; SameSite=Lax");
        verify(this.accessService).closeSession("session-1");
        assertThat(screens.isInvalid()).as("locking ends the screen session as well").isTrue();
        assertThat(locked.getHeaders().getFirst(HttpHeaders.LOCATION)).isEqualTo("/ui/login");
        List<String> cleared = locked.getHeaders().get(HttpHeaders.SET_COOKIE);
        assertThat(cleared).hasSize(2).allMatch(cookie -> cookie.contains("Max-Age=0"));
    }

    @Test
    void anOpenServerSkipsTheLoginPageWithoutLeavingItsOrigin() {
        mode(Mode.OPEN);

        assertThat(this.controller.loginPage("/observability").getHeaders().getFirst(HttpHeaders.LOCATION))
                .isEqualTo("/observability");
        assertThat(this.controller.loginPage("/\t/evil.example/x").getHeaders().getFirst(HttpHeaders.LOCATION))
                .isEqualTo("/");
        assertThat(this.controller.loginPage("//evil.example").getHeaders().getFirst(HttpHeaders.LOCATION))
                .isEqualTo("/");
    }

    @Test
    void anOpenServerNeverChecksATokenOnLoginAndSendsTheBrowserOnWithoutACookie() {
        mode(Mode.OPEN);

        ResponseEntity<String> login = this.controller.login("anything", "/observability", request());
        ResponseEntity<String> foreign = this.controller.login(null, "//evil.example", request());

        assertThat(login.getStatusCode().value()).isEqualTo(302);
        assertThat(login.getHeaders().getFirst(HttpHeaders.LOCATION)).isEqualTo("/observability");
        assertThat(login.getHeaders().get(HttpHeaders.SET_COOKIE)).isNull();
        assertThat(foreign.getHeaders().getFirst(HttpHeaders.LOCATION)).isEqualTo("/");
        verify(this.accessService, never()).login(any(), any());
        verify(this.accessService, never()).openSession(any());
    }

    @Test
    void anOpenServerLogoutClearsBothCookiesAndReturnsHome() {
        mode(Mode.OPEN);
        MockHttpServletRequest logoutRequest = request();
        MockHttpSession screens = new MockHttpSession();
        logoutRequest.setSession(screens);

        ResponseEntity<String> loggedOut = this.controller.logout(logoutRequest);

        assertThat(loggedOut.getHeaders().getFirst(HttpHeaders.LOCATION)).isEqualTo("/");
        assertThat(loggedOut.getHeaders().get(HttpHeaders.SET_COOKIE)).hasSize(2)
                .anyMatch(cookie -> cookie.startsWith("saip-ui-cafe-desk=;"))
                .anyMatch(cookie -> cookie.startsWith("saip-back-cafe-desk=;"))
                .allMatch(cookie -> cookie.contains("Max-Age=0"));
        assertThat(screens.isInvalid()).isTrue();
        verify(this.accessService, never()).closeSession(any());
    }

}

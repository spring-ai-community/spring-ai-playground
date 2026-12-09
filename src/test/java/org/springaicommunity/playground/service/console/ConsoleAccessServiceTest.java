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
package org.springaicommunity.playground.service.console;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.config.UiProperties;
import org.springaicommunity.playground.service.console.ConsoleAccessService.LoginOutcome;
import org.springaicommunity.playground.service.console.ConsoleAccessService.Mode;
import org.springaicommunity.playground.service.console.ConsoleAccessService.ReturnLink;
import org.springaicommunity.playground.service.mcp.McpServerAuthTokenService;
import org.springaicommunity.playground.service.mcp.McpServerAuthTokenService.AccessMode;
import org.springaicommunity.playground.service.mcp.McpServerAuthTokenService.AuthTokenChangedEvent;
import org.springframework.mock.web.MockHttpServletRequest;

import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ConsoleAccessServiceTest {

    private static final class SteppingClock extends Clock {

        private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-11-04T12:00:00Z"));

        void advance(Duration duration) {
            this.now.updateAndGet(current -> current.plus(duration));
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return this.now.get();
        }
    }

    private final SteppingClock clock = new SteppingClock();
    private final McpServerAuthTokenService tokens = mock(McpServerAuthTokenService.class);

    private ConsoleAccessService service(UiProperties.Access access, ConsoleIdentity identity, AccessMode mode) {
        when(this.tokens.accessMode()).thenReturn(mode);
        when(this.tokens.matches("right-token")).thenReturn(true);
        return new ConsoleAccessService(new UiProperties(true, access), identity, this.tokens, this.clock);
    }

    private ConsoleAccessService locked() {
        return service(UiProperties.Access.TOKEN, ConsoleIdentity.root(), AccessMode.BEARER_TOKEN);
    }

    @Test
    void aShippedServerWithATokenLocksItsScreensUnlessConfiguredOtherwise() {
        ConsoleIdentity shipped = ConsoleIdentity.shipped("cafe-desk", "0.2.0", "local");

        assertThat(service(null, shipped, AccessMode.BEARER_TOKEN).mode()).isEqualTo(Mode.TOKEN);
        assertThat(service(null, shipped, AccessMode.NONE).mode()).isEqualTo(Mode.OPEN);
        assertThat(service(null, ConsoleIdentity.root(), AccessMode.BEARER_TOKEN).mode()).isEqualTo(Mode.OPEN);
        assertThat(service(UiProperties.Access.OPEN, shipped, AccessMode.BEARER_TOKEN).mode()).isEqualTo(Mode.OPEN);
        assertThat(service(UiProperties.Access.TOKEN, ConsoleIdentity.root(), AccessMode.NONE).mode())
                .isEqualTo(Mode.TOKEN);
    }

    @Test
    void cookieNamesCarryTheServerNameSoInstancesOnOneHostDoNotCollide() {
        ConsoleAccessService cafe = service(null, ConsoleIdentity.shipped("cafe-desk", "0.2.0", null),
                AccessMode.BEARER_TOKEN);
        ConsoleAccessService bike = service(null, ConsoleIdentity.shipped("bike-desk", "0.2.0", null),
                AccessMode.BEARER_TOKEN);
        ConsoleAccessService root = service(UiProperties.Access.TOKEN, ConsoleIdentity.root(), AccessMode.NONE);

        assertThat(cafe.cookieName()).isEqualTo("saip-ui-cafe-desk");
        assertThat(bike.cookieName()).isEqualTo("saip-ui-bike-desk");
        assertThat(root.cookieName()).isEqualTo("saip-ui");
        assertThat(cafe.backCookieName()).isEqualTo("saip-back-cafe-desk");
        ConsoleAccessService backDesk = service(null, ConsoleIdentity.shipped("back-cafe-desk", "0.2.0", null),
                AccessMode.BEARER_TOKEN);
        assertThat(backDesk.cookieName()).as("a server whose name starts with back- cannot shadow a return cookie")
                .isNotEqualTo(cafe.backCookieName());
    }

    @Test
    void aHandoffIsOnlyIssuedWhenTheLockHasAToken() {
        ConsoleIdentity shipped = ConsoleIdentity.shipped("cafe-desk", "0.2.0", "local");

        assertThat(service(null, shipped, AccessMode.BEARER_TOKEN).handoffAllowed()).isTrue();
        assertThat(service(null, shipped, AccessMode.NONE).handoffAllowed()).as("open screens").isTrue();
        assertThat(service(UiProperties.Access.TOKEN, ConsoleIdentity.root(), AccessMode.NONE).handoffAllowed())
                .as("locked without a token").isFalse();
    }

    @Test
    void aHandoffCodeOpensOnceAndExpiresAfterAMinute() {
        ConsoleAccessService service = locked();

        String code = service.issueCode(new ReturnLink("http://localhost:8282"));
        assertThat(service.redeem(code)).hasValueSatisfying(link ->
                assertThat(link.url()).isEqualTo("http://localhost:8282"));
        assertThat(service.redeem(code)).as("single use").isEmpty();

        String late = service.issueCode(ReturnLink.NONE);
        this.clock.advance(ConsoleAccessService.CODE_TTL.plusSeconds(1));
        assertThat(service.redeem(late)).as("expired").isEmpty();
        assertThat(service.redeem(null)).isEmpty();
        assertThat(service.redeem("made-up")).isEmpty();
    }

    @Test
    void aSessionSlidesWhileItIsUsedEndsAfterThirtyIdleMinutesAndNeverOutlivesEightHours() {
        ConsoleAccessService service = locked();

        String idle = service.openSession(new ReturnLink("https://root.example.com"));
        this.clock.advance(Duration.ofMinutes(25));
        assertThat(service.validSession(idle)).isTrue();
        this.clock.advance(Duration.ofMinutes(25));
        assertThat(service.session(idle)).as("touched 25 minutes ago").hasValueSatisfying(link ->
                assertThat(link.url()).isEqualTo("https://root.example.com"));
        this.clock.advance(ConsoleAccessService.SESSION_IDLE.plusSeconds(1));
        assertThat(service.validSession(idle)).isFalse();

        String busy = service.openSession(ReturnLink.NONE);
        for (int i = 0; i < 17; i++) {
            this.clock.advance(Duration.ofMinutes(29));
            assertThat(service.validSession(busy)).as("minute %d", (i + 1) * 29).isEqualTo(i < 16);
        }
        assertThat(service.validSession("unknown")).isFalse();
    }

    @Test
    void aSessionThatIsOnlyCheckedDoesNotSlideSoHeartbeatsCannotKeepItAlive() {
        ConsoleAccessService service = locked();
        String watched = service.openSession(ReturnLink.NONE);

        this.clock.advance(Duration.ofMinutes(20));
        assertThat(service.knownSession(watched)).isTrue();
        this.clock.advance(Duration.ofMinutes(11));

        assertThat(service.knownSession(watched)).as("31 idle minutes with a check in between").isFalse();
        assertThat(service.validSession(watched)).isFalse();
        assertThat(service.knownSession(null)).isFalse();
    }

    @Test
    void closingASessionOrChangingTheTokenEndsIt() {
        ConsoleAccessService service = locked();
        String closed = service.openSession(ReturnLink.NONE);
        String survivor = service.openSession(ReturnLink.NONE);
        String code = service.issueCode(ReturnLink.NONE);

        service.closeSession(closed);
        assertThat(service.validSession(closed)).isFalse();
        assertThat(service.validSession(survivor)).isTrue();

        service.onAuthTokenChanged(new AuthTokenChangedEvent(AccessMode.BEARER_TOKEN));
        assertThat(service.validSession(survivor)).isFalse();
        assertThat(service.redeem(code)).isEmpty();
    }

    @Test
    void theNumberOfSessionsAndCodesIsCapped() {
        ConsoleAccessService service = locked();
        String first = service.openSession(ReturnLink.NONE);
        this.clock.advance(Duration.ofSeconds(1));
        for (int i = 0; i < ConsoleAccessService.MAX_SESSIONS; i++) {
            service.openSession(ReturnLink.NONE);
        }
        String firstCode = service.issueCode(ReturnLink.NONE);
        this.clock.advance(Duration.ofSeconds(1));
        for (int i = 0; i < ConsoleAccessService.MAX_CODES; i++) {
            service.issueCode(ReturnLink.NONE);
        }

        assertThat(service.validSession(first)).as("oldest session evicted").isFalse();
        assertThat(service.redeem(firstCode)).as("oldest code evicted").isEmpty();
    }

    @Test
    void fiveWrongTokensFromOneAddressLockItOutForAMinuteWithoutAffectingOthers() {
        ConsoleAccessService service = locked();

        for (int i = 0; i < ConsoleAccessService.LOGIN_FAILURE_LIMIT; i++) {
            assertThat(service.login("wrong", "10.0.0.7")).isEqualTo(LoginOutcome.REJECTED);
        }
        assertThat(service.login("right-token", "10.0.0.7")).isEqualTo(LoginOutcome.THROTTLED);
        assertThat(service.login("right-token", "10.0.0.8")).isEqualTo(LoginOutcome.ACCEPTED);

        this.clock.advance(ConsoleAccessService.LOGIN_LOCK.plusSeconds(1));
        assertThat(service.login("right-token", "10.0.0.7")).isEqualTo(LoginOutcome.ACCEPTED);
        assertThat(service.login(null, "10.0.0.7")).isEqualTo(LoginOutcome.REJECTED);
    }

    @Test
    void aReturnLinkOnlyKeepsHttpUrlsAndKnowsWhetherItPointsAtThisMachine() {
        assertThat(new ReturnLink("http://localhost:8282/").loopback()).isTrue();
        assertThat(new ReturnLink("http://127.0.0.1:56511").loopback()).isTrue();
        assertThat(new ReturnLink("http://[::1]:8282").loopback()).isTrue();
        assertThat(new ReturnLink("https://root.example.com").present()).isTrue();
        assertThat(new ReturnLink("https://root.example.com").loopback()).isFalse();
        assertThat(new ReturnLink("http://localhost.evil.example").loopback()).isFalse();
        assertThat(new ReturnLink("javascript:alert(1)").present()).isFalse();
        assertThat(new ReturnLink("file:///etc/passwd").present()).isFalse();
        assertThat(new ReturnLink("http://localhost:8282/\tx").present()).isFalse();
        assertThat(new ReturnLink("not a url").present()).isFalse();
        assertThat(new ReturnLink("   ").present()).isFalse();
        assertThat(ReturnLink.NONE.present()).isFalse();
        assertThat(ReturnLink.NONE.loopback()).isFalse();
    }

    @Test
    void aFullFailureTableDropsExpiredAddressesButKeepsALockedOutOneLocked() throws Exception {
        ConsoleAccessService service = locked();
        for (int i = 0; i < ConsoleAccessService.MAX_THROTTLED_ADDRESSES - 1; i++) {
            service.login("wrong", "10.1.0." + i);
        }
        this.clock.advance(ConsoleAccessService.LOGIN_LOCK.dividedBy(2));
        for (int i = 0; i < ConsoleAccessService.LOGIN_FAILURE_LIMIT; i++) {
            service.login("wrong", "10.0.0.7");
        }
        assertThat(failureTable(service)).hasSize(ConsoleAccessService.MAX_THROTTLED_ADDRESSES);
        this.clock.advance(ConsoleAccessService.LOGIN_LOCK.dividedBy(2).plusSeconds(1));

        assertThat(service.login("wrong", "10.0.0.8")).isEqualTo(LoginOutcome.REJECTED);

        assertThat(failureTable(service)).containsOnlyKeys("10.0.0.7", "10.0.0.8");
        assertThat(service.login("right-token", "10.0.0.7")).isEqualTo(LoginOutcome.THROTTLED);
    }

    @Test
    void aLockedServerReturnsTheLinkItsSessionWasOpenedWith() {
        ConsoleAccessService service = locked();
        String session = service.openSession(new ReturnLink("https://root.example.com"));
        MockHttpServletRequest unlocked = new MockHttpServletRequest();
        unlocked.setCookies(new Cookie("saip-ui", session),
                new Cookie("saip-back", "http%3A%2F%2Flocalhost%3A8282"));
        MockHttpServletRequest stale = new MockHttpServletRequest();
        stale.setCookies(new Cookie("saip-ui", "stale"), new Cookie("saip-back", "http%3A%2F%2Flocalhost%3A8282"));

        assertThat(service.returnLink(unlocked).url()).as("not limited to this machine")
                .isEqualTo("https://root.example.com");
        assertThat(service.returnLink(stale).present()).as("the back cookie is ignored when locked").isFalse();
        assertThat(service.returnLink(new MockHttpServletRequest()).present()).isFalse();
    }

    @Test
    void anOpenServerReadsTheBackCookieAndDropsAForeignOrUndecodableLink() {
        ConsoleAccessService service = service(UiProperties.Access.OPEN, ConsoleIdentity.root(), AccessMode.NONE);

        assertThat(service.returnLink(backCookie("http%3A%2F%2Flocalhost%3A8282")).url())
                .isEqualTo("http://localhost:8282");
        assertThat(service.returnLink(backCookie("http%3A%2F%2F127.0.0.1%3A56511%2F")).url())
                .isEqualTo("http://127.0.0.1:56511/");
        assertThat(service.returnLink(backCookie("https%3A%2F%2Froot.example.com")).present()).isFalse();
        assertThat(service.returnLink(backCookie("http%3A%2F%2Flocalhost%3A8282%zz")).present()).isFalse();
        assertThat(service.returnLink(new MockHttpServletRequest()).present()).isFalse();
    }

    private static MockHttpServletRequest backCookie(String value) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("saip-back", value));
        return request;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, ?> failureTable(ConsoleAccessService service) throws ReflectiveOperationException {
        Field field = ConsoleAccessService.class.getDeclaredField("failuresByAddress");
        field.setAccessible(true);
        return (Map<String, ?>) field.get(service);
    }

}

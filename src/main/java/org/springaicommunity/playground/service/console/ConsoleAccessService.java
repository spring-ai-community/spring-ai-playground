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
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springaicommunity.playground.config.UiProperties;
import org.springaicommunity.playground.service.mcp.McpServerAuthTokenService;
import org.springaicommunity.playground.service.mcp.McpServerAuthTokenService.AccessMode;
import org.springaicommunity.playground.service.mcp.McpServerAuthTokenService.AuthTokenChangedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.net.InetAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

@Service
public class ConsoleAccessService {

    public static final String COOKIE_PREFIX = "saip-ui";
    public static final String BACK_COOKIE_PREFIX = "saip-back";
    public static final String LOGIN_PATH = "/ui/login";
    public static final String LOGOUT_PATH = "/ui/logout";
    public static final String HANDOFF_PATH = "/ui/handoff";
    public static final String ENTER_PATH = "/ui/enter";
    public static final String LAUNCH_PATH = "/ui/console/";
    public static final String HANDOFF_BACK_URL = "backUrl";
    public static final String HANDOFF_CODE = "code";
    public static final String HANDOFF_URL = "url";
    public static final String HANDOFF_EXPIRES = "expiresInSeconds";
    public static final String BACK_PARAMETER = "back";
    public static final Duration CODE_TTL = Duration.ofSeconds(60);
    public static final Duration SESSION_IDLE = Duration.ofMinutes(30);
    public static final Duration SESSION_MAX = Duration.ofHours(8);
    public static final Duration LOGIN_LOCK = Duration.ofMinutes(1);
    public static final int LOGIN_FAILURE_LIMIT = 5;
    static final int MAX_SESSIONS = 256;
    static final int MAX_CODES = 256;
    static final int MAX_THROTTLED_ADDRESSES = 1024;

    private static final Logger logger = LoggerFactory.getLogger(ConsoleAccessService.class);
    private static final int ID_BYTES = 32;

    public enum Mode { OPEN, TOKEN }

    public enum LoginOutcome { ACCEPTED, REJECTED, THROTTLED }

    public record ReturnLink(String url) {

        public static final ReturnLink NONE = new ReturnLink(null);

        public ReturnLink {
            url = validUrl(url);
        }

        public boolean present() {
            return this.url != null;
        }

        public boolean loopback() {
            if (this.url == null) return false;
            String host = URI.create(this.url).getHost();
            if ("localhost".equalsIgnoreCase(host)) return true;
            try {
                return host != null && literalAddress(host) && InetAddress.getByName(host).isLoopbackAddress();
            } catch (UnknownHostException e) {
                return false;
            }
        }

        private static boolean literalAddress(String host) {
            return host.startsWith("[") || host.chars().allMatch(character -> character == '.'
                    || Character.isDigit(character));
        }
    }

    private record PendingCode(ReturnLink back, Instant expiresAt) {}

    private record Session(ReturnLink back, Instant openedAt, Instant lastSeen) {}

    private record LoginFailures(int count, Instant lastFailure) {}

    private final UiProperties uiProperties;
    private final ConsoleIdentity identity;
    private final McpServerAuthTokenService authTokenService;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, PendingCode> codes = new ConcurrentHashMap<>();
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final Map<String, LoginFailures> failuresByAddress = new ConcurrentHashMap<>();

    public ConsoleAccessService(UiProperties uiProperties, ConsoleIdentity identity,
            McpServerAuthTokenService authTokenService, Clock consoleClock) {
        this.uiProperties = uiProperties;
        this.identity = identity;
        this.authTokenService = authTokenService;
        this.clock = consoleClock;
    }

    public Mode mode() {
        if (this.uiProperties.access() != null) {
            return this.uiProperties.access() == UiProperties.Access.TOKEN ? Mode.TOKEN : Mode.OPEN;
        }
        return this.identity.shipped() && this.authTokenService.accessMode() == AccessMode.BEARER_TOKEN
                ? Mode.TOKEN : Mode.OPEN;
    }

    public String cookieName() {
        return COOKIE_PREFIX + this.identity.cookieSuffix();
    }

    public String backCookieName() {
        return BACK_COOKIE_PREFIX + this.identity.cookieSuffix();
    }

    public boolean handoffAllowed() {
        return mode() == Mode.OPEN || this.authTokenService.accessMode() == AccessMode.BEARER_TOKEN;
    }

    public synchronized LoginOutcome login(String presentedToken, String remoteAddress) {
        Instant now = this.clock.instant();
        String address = remoteAddress == null ? "unknown" : remoteAddress;
        LoginFailures failures = this.failuresByAddress.get(address);
        if (failures != null && failures.lastFailure().plus(LOGIN_LOCK).isBefore(now)) {
            this.failuresByAddress.remove(address);
            failures = null;
        }
        if (failures != null && failures.count() >= LOGIN_FAILURE_LIMIT) {
            return LoginOutcome.THROTTLED;
        }
        if (presentedToken != null && this.authTokenService.matches(presentedToken.strip())) {
            this.failuresByAddress.remove(address);
            return LoginOutcome.ACCEPTED;
        }
        if (this.failuresByAddress.size() >= MAX_THROTTLED_ADDRESSES) {
            this.failuresByAddress.entrySet().removeIf(entry ->
                    entry.getValue().lastFailure().plus(LOGIN_LOCK).isBefore(now));
        }
        int count = failures == null ? 1 : failures.count() + 1;
        this.failuresByAddress.put(address, new LoginFailures(count, now));
        logger.warn("Console token rejected for {} (attempt {} of {})", address, count, LOGIN_FAILURE_LIMIT);
        return LoginOutcome.REJECTED;
    }

    public String issueCode(ReturnLink back) {
        Instant now = this.clock.instant();
        this.codes.entrySet().removeIf(entry -> entry.getValue().expiresAt().isBefore(now));
        evictOldest(this.codes, MAX_CODES, PendingCode::expiresAt);
        String code = newId();
        this.codes.put(code, new PendingCode(back, now.plus(CODE_TTL)));
        return code;
    }

    public Optional<ReturnLink> redeem(String code) {
        if (code == null || code.isBlank()) return Optional.empty();
        PendingCode pending = this.codes.remove(code);
        if (pending == null || pending.expiresAt().isBefore(this.clock.instant())) return Optional.empty();
        return Optional.of(pending.back());
    }

    public String openSession(ReturnLink back) {
        Instant now = this.clock.instant();
        this.sessions.entrySet().removeIf(entry -> expired(entry.getValue(), now));
        evictOldest(this.sessions, MAX_SESSIONS, Session::lastSeen);
        String id = newId();
        this.sessions.put(id, new Session(back, now, now));
        return id;
    }

    public Optional<ReturnLink> session(String id) {
        if (id == null || id.isBlank()) return Optional.empty();
        Instant now = this.clock.instant();
        Session session = this.sessions.computeIfPresent(id, (key, current) ->
                expired(current, now) ? null : new Session(current.back(), current.openedAt(), now));
        return Optional.ofNullable(session).map(Session::back);
    }

    public boolean validSession(String id) {
        return session(id).isPresent();
    }

    public boolean knownSession(String id) {
        if (id == null || id.isBlank()) return false;
        Instant now = this.clock.instant();
        return this.sessions.computeIfPresent(id, (key, current) -> expired(current, now) ? null : current) != null;
    }

    public void closeSession(String id) {
        if (id != null) this.sessions.remove(id);
    }

    public ReturnLink returnLink(HttpServletRequest request) {
        if (mode() == Mode.TOKEN) {
            return cookie(request, cookieName()).flatMap(this::session).orElse(ReturnLink.NONE);
        }
        return cookie(request, backCookieName()).map(ConsoleAccessService::decodedReturnLink)
                .filter(ReturnLink::loopback).orElse(ReturnLink.NONE);
    }

    public static Optional<String> cookie(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return Optional.empty();
        return Arrays.stream(cookies)
                .filter(candidate -> name.equals(candidate.getName()))
                .map(Cookie::getValue)
                .filter(value -> value != null && !value.isBlank())
                .findFirst();
    }

    private static ReturnLink decodedReturnLink(String cookieValue) {
        try {
            return new ReturnLink(URLDecoder.decode(cookieValue, StandardCharsets.UTF_8));
        } catch (IllegalArgumentException e) {
            return ReturnLink.NONE;
        }
    }

    @EventListener
    public void onAuthTokenChanged(AuthTokenChangedEvent event) {
        this.sessions.clear();
        this.codes.clear();
    }

    private static boolean expired(Session session, Instant now) {
        return session.lastSeen().plus(SESSION_IDLE).isBefore(now)
                || session.openedAt().plus(SESSION_MAX).isBefore(now);
    }

    private static <V> void evictOldest(Map<String, V> entries, int limit, Function<V, Instant> age) {
        while (entries.size() >= limit) {
            Optional<String> oldest = entries.entrySet().stream()
                    .min(Comparator.comparing(entry -> age.apply(entry.getValue())))
                    .map(Map.Entry::getKey);
            if (oldest.isEmpty()) return;
            entries.remove(oldest.get());
        }
    }

    private String newId() {
        byte[] bytes = new byte[ID_BYTES];
        this.random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String validUrl(String url) {
        if (url == null || url.isBlank()) return null;
        String candidate = url.strip();
        if (candidate.chars().anyMatch(Character::isISOControl)) return null;
        try {
            URI uri = URI.create(candidate);
            String scheme = uri.getScheme();
            if (uri.getHost() == null || scheme == null) return null;
            return "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme) ? uri.toString() : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

}

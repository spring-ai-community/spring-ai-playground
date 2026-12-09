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

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springaicommunity.playground.service.console.ConsoleAccessService;
import org.springaicommunity.playground.service.console.ConsoleAccessService.Mode;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

public class ConsoleAccessFilter extends OncePerRequestFilter {

    static final String UNAUTHENTICATED_BODY = "This screen needs the server's bearer token; open "
            + ConsoleAccessService.LOGIN_PATH + " in a browser.";
    static final String VAADIN_REQUEST_PARAMETER = "v-r";
    static final String VAADIN_HEARTBEAT = "heartbeat";

    private static final RequestMatcher UNGATED_PATHS = new OrRequestMatcher(
            PathPatternRequestMatcher.pathPattern("/mcp/**"), PathPatternRequestMatcher.pathPattern("/sse/**"),
            PathPatternRequestMatcher.pathPattern("/actuator/**"),
            PathPatternRequestMatcher.pathPattern(ConsoleAccessService.LOGIN_PATH),
            PathPatternRequestMatcher.pathPattern(ConsoleAccessService.LOGOUT_PATH),
            PathPatternRequestMatcher.pathPattern(ConsoleAccessService.HANDOFF_PATH),
            PathPatternRequestMatcher.pathPattern(ConsoleAccessService.ENTER_PATH),
            PathPatternRequestMatcher.pathPattern("/VAADIN/static/**"),
            PathPatternRequestMatcher.pathPattern("/VAADIN/build/**"),
            PathPatternRequestMatcher.pathPattern("/VAADIN/themes/**"),
            PathPatternRequestMatcher.pathPattern("/icons/**"),
            PathPatternRequestMatcher.pathPattern("/favicon.ico"),
            PathPatternRequestMatcher.pathPattern("/sw.js"),
            PathPatternRequestMatcher.pathPattern("/offline.html"),
            PathPatternRequestMatcher.pathPattern("/manifest.webmanifest"));

    private final boolean uiEnabled;
    private final ConsoleAccessService accessService;

    public ConsoleAccessFilter(UiProperties properties, ConsoleAccessService accessService) {
        this.uiEnabled = properties.enabled() == null || properties.enabled();
        this.accessService = accessService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!this.uiEnabled || this.accessService.mode() == Mode.OPEN) return true;
        return UNGATED_PATHS.matches(request) && request.getParameter(VAADIN_REQUEST_PARAMETER) == null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        if (unlocked(request)) {
            filterChain.doFilter(request, response);
            return;
        }
        endScreenSession(request);
        if (navigatesToAScreen(request)) {
            response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
            response.sendRedirect(ConsoleAccessService.LOGIN_PATH + "?next="
                    + URLEncoder.encode(requestedLocation(request), StandardCharsets.UTF_8));
            return;
        }
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.TEXT_PLAIN_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(UNAUTHENTICATED_BODY);
    }

    private boolean unlocked(HttpServletRequest request) {
        Optional<String> session = ConsoleAccessService.cookie(request, this.accessService.cookieName());
        if (VAADIN_HEARTBEAT.equals(request.getParameter(VAADIN_REQUEST_PARAMETER))) {
            return session.filter(this.accessService::knownSession).isPresent();
        }
        return session.filter(this.accessService::validSession).isPresent();
    }

    public static void endScreenSession(HttpServletRequest request) {
        HttpSession screenSession = request.getSession(false);
        if (screenSession != null) screenSession.invalidate();
    }

    private static boolean navigatesToAScreen(HttpServletRequest request) {
        String accept = request.getHeader(HttpHeaders.ACCEPT);
        return "GET".equalsIgnoreCase(request.getMethod()) && request.getParameter(VAADIN_REQUEST_PARAMETER) == null
                && accept != null && accept.contains(MediaType.TEXT_HTML_VALUE);
    }

    private static String requestedLocation(HttpServletRequest request) {
        String path = request.getRequestURI();
        String query = request.getQueryString();
        return query == null || query.isBlank() ? path : path + "?" + query;
    }

}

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
import org.springaicommunity.playground.SpringAiPlaygroundOptions.Cors;
import org.springaicommunity.playground.service.mcp.McpServerAuthTokenService;
import org.springaicommunity.playground.service.mcp.McpServerAuthTokenService.AccessMode;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class McpServerCorsFilter extends OncePerRequestFilter {

    static final String ANY_ORIGIN = "*";
    static final String ALLOWED_METHODS = "GET, POST, DELETE, OPTIONS";
    static final String ALLOWED_HEADERS = "Content-Type, Accept, Authorization, Mcp-Session-Id, "
            + "Mcp-Protocol-Version, Last-Event-ID, Mcp-Method, Mcp-Name";
    static final String EXPOSED_HEADERS = "Mcp-Session-Id, Mcp-Protocol-Version, WWW-Authenticate";
    static final String PREFLIGHT_MAX_AGE_SECONDS = "600";
    private static final Set<String> LOOPBACK_HOSTS = Set.of("localhost", "127.0.0.1", "[::1]", "::1");
    private static final Pattern IPV4_LITERAL = Pattern.compile("\\d{1,3}(\\.\\d{1,3}){3}");
    private static final RequestMatcher MCP_PATHS = new OrRequestMatcher(
            PathPatternRequestMatcher.pathPattern("/mcp/**"), PathPatternRequestMatcher.pathPattern("/sse/**"));

    private final boolean enabled;
    private final List<String> allowedOrigins;
    private final McpServerAuthTokenService authTokenService;
    private final String serverAddress;
    private final Set<String> allowedOriginHosts;

    public McpServerCorsFilter(Cors cors, McpServerAuthTokenService authTokenService) {
        this(cors, authTokenService, null);
    }

    public McpServerCorsFilter(Cors cors, McpServerAuthTokenService authTokenService, String serverAddress) {
        this.enabled = cors.enabled();
        this.allowedOrigins = cors.allowedOrigins().stream().map(McpServerCorsFilter::normalized).toList();
        this.authTokenService = authTokenService;
        this.serverAddress = serverAddress == null || serverAddress.isBlank() ? null
                : serverAddress.strip().toLowerCase(Locale.ROOT);
        this.allowedOriginHosts = this.allowedOrigins.stream().map(McpServerCorsFilter::originHost)
                .filter(Objects::nonNull).collect(Collectors.toUnmodifiableSet());
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !this.enabled || !MCP_PATHS.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        boolean open = this.authTokenService.accessMode() != AccessMode.BEARER_TOKEN;
        String host = request.getHeader(HttpHeaders.HOST);
        if (open && boundToLoopback() && !hostAllowedWhileOpen(hostOf(host))) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return;
        }
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (origin == null) {
            filterChain.doFilter(request, response);
            return;
        }
        boolean preflight = HttpMethod.OPTIONS.matches(request.getMethod())
                && request.getHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD) != null;
        if (!originAllowed(origin)) {
            if (preflight || !sameOrigin(origin, host) || (open && !trustedWhileOpen(originHost(origin)))) {
                response.setStatus(HttpStatus.FORBIDDEN.value());
                return;
            }
            filterChain.doFilter(request, response);
            return;
        }
        response.setHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin);
        response.addHeader(HttpHeaders.VARY, HttpHeaders.ORIGIN);
        response.setHeader(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, EXPOSED_HEADERS);
        if (preflight) {
            response.setHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, ALLOWED_METHODS);
            response.setHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, ALLOWED_HEADERS);
            response.setHeader(HttpHeaders.ACCESS_CONTROL_MAX_AGE, PREFLIGHT_MAX_AGE_SECONDS);
            response.setStatus(HttpStatus.NO_CONTENT.value());
            return;
        }
        filterChain.doFilter(request, response);
    }

    boolean originAllowed(String origin) {
        if (this.allowedOrigins.isEmpty()) return this.authTokenService.accessMode() == AccessMode.BEARER_TOKEN;
        return this.allowedOrigins.contains(ANY_ORIGIN) || this.allowedOrigins.contains(normalized(origin));
    }

    boolean boundToLoopback() {
        return this.serverAddress != null && LOOPBACK_HOSTS.contains(this.serverAddress);
    }

    boolean trustedWhileOpen(String hostName) {
        return hostName != null && (LOOPBACK_HOSTS.contains(hostName) || isIpLiteral(hostName)
                || hostName.equals(this.serverAddress));
    }

    private boolean hostAllowedWhileOpen(String hostName) {
        return trustedWhileOpen(hostName) || this.allowedOrigins.contains(ANY_ORIGIN)
                || (hostName != null && this.allowedOriginHosts.contains(hostName));
    }

    private static boolean isIpLiteral(String hostName) {
        return hostName.startsWith("[") || IPV4_LITERAL.matcher(hostName).matches();
    }

    static String originHost(String origin) {
        try {
            String hostName = URI.create(origin.strip()).getHost();
            return hostName == null ? null : hostName.toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    static String hostOf(String hostHeader) {
        return hostHeader == null || hostHeader.isBlank() ? null : originHost("http://" + hostHeader.strip());
    }

    static boolean sameOrigin(String origin, String host) {
        if (host == null) return false;
        try {
            String originAuthority = URI.create(origin).getRawAuthority();
            return originAuthority != null && originAuthority.equalsIgnoreCase(host.strip());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static String normalized(String origin) {
        String stripped = origin.strip().toLowerCase(Locale.ROOT);
        return stripped.endsWith("/") ? stripped.substring(0, stripped.length() - 1) : stripped;
    }
}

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
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class ShutdownRequestFilter extends OncePerRequestFilter {

    public static final String TOKEN_HEADER = "X-Playground-Shutdown-Token";
    private static final RequestMatcher SHUTDOWN_PATH = PathPatternRequestMatcher.pathPattern("/actuator/shutdown");

    private final byte[] shutdownToken;

    public ShutdownRequestFilter(String shutdownToken) {
        this.shutdownToken = shutdownToken == null || shutdownToken.isBlank() ? null
                : shutdownToken.strip().getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !SHUTDOWN_PATH.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        if (request.getHeader(HttpHeaders.ORIGIN) == null && presentsToken(request.getHeader(TOKEN_HEADER))) {
            filterChain.doFilter(request, response);
            return;
        }
        response.setStatus(HttpStatus.FORBIDDEN.value());
    }

    private boolean presentsToken(String presented) {
        return this.shutdownToken == null || (presented != null
                && MessageDigest.isEqual(this.shutdownToken, presented.strip().getBytes(StandardCharsets.UTF_8)));
    }
}

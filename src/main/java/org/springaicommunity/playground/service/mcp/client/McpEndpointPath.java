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
package org.springaicommunity.playground.service.mcp.client;

import org.springframework.util.StringUtils;

import java.util.Optional;

public final class McpEndpointPath {

    private static final String SCHEME_SEPARATOR = "://";
    private static final String PATH_QUERY_OR_FRAGMENT_START = "/?#";

    private McpEndpointPath() {
    }

    public static Optional<String> error(String endpoint) {
        if (!StringUtils.hasText(endpoint)) return Optional.empty();
        String path = endpoint.trim();
        if (path.startsWith("/") && !path.startsWith("//") && path.indexOf('\\') < 0) return Optional.empty();
        return Optional.of("Endpoint must be a path that starts with a single '/', for example /mcp. Got: " + path);
    }

    public static String require(String endpoint) {
        error(endpoint).ifPresent(message -> {
            throw new IllegalArgumentException(message);
        });
        return endpoint == null ? null : endpoint.trim();
    }

    public static String address(String url, String endpoint) {
        if (url == null || !StringUtils.hasText(endpoint)) return url;
        if (error(endpoint).isPresent()) return null;
        String base = url.trim();
        int authorityStart = base.indexOf(SCHEME_SEPARATOR);
        if (authorityStart < 0) return base + endpoint.trim();
        int originEnd = authorityStart + SCHEME_SEPARATOR.length();
        while (originEnd < base.length() && PATH_QUERY_OR_FRAGMENT_START.indexOf(base.charAt(originEnd)) < 0) {
            originEnd++;
        }
        return base.substring(0, originEnd) + endpoint.trim();
    }
}

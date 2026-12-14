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

import io.modelcontextprotocol.util.Utils;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.util.regex.Pattern;

public record McpStreamableEndpoint(String baseUrl, String endpoint) {

    public static final String DEFAULT_ENDPOINT = "/mcp";
    private static final Pattern LEADING_SLASHES = Pattern.compile("^/{2,}");

    public static McpStreamableEndpoint of(String url, String endpoint) {
        if (StringUtils.hasText(endpoint)) return new McpStreamableEndpoint(url, McpEndpointPath.require(endpoint));
        URI uri = parse(url);
        if (uri == null || uri.getScheme() == null || uri.getRawAuthority() == null) {
            return new McpStreamableEndpoint(url, DEFAULT_ENDPOINT);
        }
        String path = uri.getRawPath() == null ? "" : LEADING_SLASHES.matcher(uri.getRawPath()).replaceFirst("/");
        if (path.isEmpty() || "/".equals(path)) return new McpStreamableEndpoint(url, DEFAULT_ENDPOINT);
        String query = uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery();
        return new McpStreamableEndpoint(uri.getScheme() + "://" + uri.getRawAuthority(), path + query);
    }

    public URI resolved() {
        return Utils.resolveUri(URI.create(this.baseUrl), this.endpoint);
    }

    private static URI parse(String url) {
        if (!StringUtils.hasText(url)) return null;
        try {
            return URI.create(url.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}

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
package org.springaicommunity.playground.service.tool.runtime;

import org.springaicommunity.playground.SpringAiPlaygroundOptions.NetworkPolicy;
import org.springaicommunity.playground.service.tool.runtime.SafeHttpFetch.FetchResponse;
import org.springaicommunity.playground.service.tool.runtime.ToolHttpFixtures.Route;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

public final class FixtureHttpTransport implements ToolHttpTransport {

    private volatile String toolName;
    private final List<String> requestedUrls = new CopyOnWriteArrayList<>();

    public void use(String toolName) {
        this.toolName = toolName;
        this.requestedUrls.clear();
    }

    public List<String> requestedUrls() {
        return List.copyOf(this.requestedUrls);
    }

    @Override
    public FetchResponse fetch(URI uri, String method, Map<String, String> headers, byte[] body,
                               NetworkPolicy policy) {
        String url = uri.toString();
        if (policy != null && "allowlist".equalsIgnoreCase(policy.egressLevel())
                && (policy.hostsAllow() == null || !policy.hostsAllow().contains(uri.getHost()))) {
            throw new IllegalStateException("[fetch] denied: host not in the tool allowlist: " + uri.getHost());
        }
        Route route = ToolHttpFixtures.routes(this.toolName).stream().filter(candidate -> candidate.matches(url))
                .findFirst().orElseThrow(() -> new IllegalStateException("unexpected fetch: " + method + " " + url));
        this.requestedUrls.add(method + " " + url);
        return new FetchResponse(route.status(), route.headers(), route.body(), url);
    }
}

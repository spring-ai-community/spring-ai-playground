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

import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.tool.runtime.DefaultToolSpecFixtures.FetchStub;
import org.springaicommunity.playground.service.tool.runtime.JsToolExecutor.JsExecutionResult;

import java.net.URI;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ToolHttpFixturesTest {

    @Test
    void fixtureHeadersReachTheToolThroughTheFetchStub() {
        JsExecutionResult result = DefaultToolSpecFixtures.runWithFetch("scanSecurityHeaders",
                DefaultToolSpecFixtures.testValueArguments("scanSecurityHeaders"),
                FetchStub.fromFixture("scanSecurityHeaders"));

        assertThat(result.isOk()).as("%s", result.error()).isTrue();
        assertThat(((Map<?, ?>) result.result()).get("grade")).isEqualTo("A");
    }

    @Test
    void fixtureHeadersReachTheToolThroughTheFixtureTransport() {
        FixtureHttpTransport transport = new FixtureHttpTransport();
        transport.use("scanSecurityHeaders");

        SafeHttpFetch.FetchResponse response = transport.fetch(URI.create("https://spring.io/"), "GET",
                Map.of(), null, null);

        assertThat(response.headers()).containsEntry("x-content-type-options", "nosniff")
                .containsEntry("content-type", "text/html; charset=utf-8");
        assertThat(transport.requestedUrls()).containsExactly("GET https://spring.io/");
    }

    @Test
    void everyFixtureRouteParses() {
        for (Map<String, Object> spec : DefaultToolSpecFixtures.allSpecs()) {
            String name = (String) spec.get("name");
            if (DefaultToolSpecFixtures.isNetwork(spec)) {
                assertThat(ToolHttpFixtures.exists(name)).as("fixture for %s", name).isTrue();
                assertThat(ToolHttpFixtures.routes(name)).as("routes for %s", name).isNotEmpty();
            }
        }
    }
}

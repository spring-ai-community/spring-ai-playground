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

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultToolSpecFixturesTest {

    @Test
    void loadsEveryShippedSpecFile() {
        assertThat(DefaultToolSpecFixtures.shippedFileNames())
                .contains("default-tool-specs.json", "default-tool-specs-network.json");
        assertThat(DefaultToolSpecFixtures.allSpecs()).hasSizeGreaterThanOrEqualTo(116);
    }

    @Test
    void fetchStubServesTheMatchingRoute() {
        JsExecutionResult result = DefaultToolSpecFixtures.runWithFetch("getCryptoPrice",
                DefaultToolSpecFixtures.testValueArguments("getCryptoPrice"),
                FetchStub.create().json("^https://api\\.coingecko\\.com/api/v3/simple/price\\?ids=bitcoin%2Cethereum",
                        "{\"bitcoin\":{\"usd\":62000}}"));

        assertThat(result.isOk()).as("%s", result.error()).isTrue();
        assertThat(result.result()).isInstanceOf(Map.class);
        assertThat(((Map<?, ?>) result.result()).containsKey("bitcoin")).isTrue();
    }

    @Test
    void fetchStubRejectsAnUnexpectedUrl() {
        JsExecutionResult result = DefaultToolSpecFixtures.runWithFetch("getCryptoPrice",
                DefaultToolSpecFixtures.testValueArguments("getCryptoPrice"),
                FetchStub.create().json("^https://example\\.com/", "{}"));

        assertThat(result.isOk()).isFalse();
        assertThat(result.error()).contains("unexpected fetch");
    }

    @Test
    void fetchStubReportsHttpErrors() {
        JsExecutionResult result = DefaultToolSpecFixtures.runWithFetch("getCryptoPrice",
                DefaultToolSpecFixtures.testValueArguments("getCryptoPrice"),
                FetchStub.create().status("coingecko", 429, "rate limited"));

        assertThat(result.isOk()).as("%s", result.error()).isTrue();
        assertThat(((Map<?, ?>) result.result()).get("status")).isEqualTo(429);
    }
}

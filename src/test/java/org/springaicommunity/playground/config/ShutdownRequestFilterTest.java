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

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class ShutdownRequestFilterTest {

    private static final String TOKEN = "launcher-shutdown-token";

    @Test
    void theLauncherWithItsTokenStopsTheServer() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletRequest request = shutdownRequest();
        request.addHeader(ShutdownRequestFilter.TOKEN_HEADER, TOKEN);

        new ShutdownRequestFilter(TOKEN).doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void aRequestWithoutTheTokenOrFromAWebPageIsRefused() throws Exception {
        ShutdownRequestFilter filter = new ShutdownRequestFilter(TOKEN);
        MockHttpServletRequest wrongToken = shutdownRequest();
        wrongToken.addHeader(ShutdownRequestFilter.TOKEN_HEADER, "guess");
        MockHttpServletRequest fromAPage = shutdownRequest();
        fromAPage.addHeader(ShutdownRequestFilter.TOKEN_HEADER, TOKEN);
        fromAPage.addHeader("Origin", "https://attacker.example");

        for (MockHttpServletRequest request : new MockHttpServletRequest[] {shutdownRequest(), wrongToken, fromAPage}) {
            MockFilterChain chain = new MockFilterChain();
            MockHttpServletResponse response = new MockHttpServletResponse();
            filter.doFilter(request, response, chain);
            assertThat(response.getStatus()).isEqualTo(403);
            assertThat(chain.getRequest()).isNull();
        }
    }

    @Test
    void withoutAConfiguredTokenOnlyWebPagesAreRefused() throws Exception {
        ShutdownRequestFilter filter = new ShutdownRequestFilter(null);
        MockFilterChain plain = new MockFilterChain();
        filter.doFilter(shutdownRequest(), new MockHttpServletResponse(), plain);
        MockHttpServletRequest fromAPage = shutdownRequest();
        fromAPage.addHeader("Origin", "https://attacker.example");
        MockFilterChain page = new MockFilterChain();
        filter.doFilter(fromAPage, new MockHttpServletResponse(), page);

        assertThat(plain.getRequest()).isNotNull();
        assertThat(page.getRequest()).isNull();
    }

    @Test
    void otherPathsAreNotTouched() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletRequest health = new MockHttpServletRequest("GET", "/actuator/health");
        health.addHeader("Origin", "https://attacker.example");

        new ShutdownRequestFilter(TOKEN).doFilter(health, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isNotNull();
    }

    private static MockHttpServletRequest shutdownRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/actuator/shutdown");
        request.setServletPath("/actuator/shutdown");
        return request;
    }
}

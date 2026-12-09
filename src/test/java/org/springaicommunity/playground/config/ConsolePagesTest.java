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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class ConsolePagesTest {

    @Test
    void aLocalPathKeepsItsQueryAndEverythingElseFallsBackToTheRoot() {
        assertThat(ConsolePages.localPath("/observability")).isEqualTo("/observability");
        assertThat(ConsolePages.localPath("/agentic-chat?conv=Chat-12")).isEqualTo("/agentic-chat?conv=Chat-12");
        assertThat(ConsolePages.localPath(null)).isEqualTo("/");
        assertThat(ConsolePages.localPath("")).isEqualTo("/");
        assertThat(ConsolePages.localPath("observability")).isEqualTo("/");
        assertThat(ConsolePages.localPath("/x//evil.example")).as("stays a path on this origin")
                .isEqualTo("/x/evil.example");
    }

    @Test
    void redirectTargetsThatLeaveThisOriginAreRefused() {
        for (String attempt : new String[] {"//evil.example/x", "/\t/evil.example/x", "/\n/evil.example",
                "/\\evil.example", "/\\/evil.example", "https://evil.example", "/..//evil.example",
                "/a/../../evil.example", "/ evil"}) {
            assertThat(ConsolePages.localPath(attempt)).as(attempt).isEqualTo("/");
        }
    }

    @Test
    void theSessionCookieIsABrowserSessionCookieAndSecureBehindATlsProxy() {
        MockHttpServletRequest plain = new MockHttpServletRequest("GET", "/ui/login");
        MockHttpServletRequest proxied = new MockHttpServletRequest("GET", "/ui/login");
        proxied.addHeader("X-Forwarded-Proto", "https");
        proxied.addHeader("Host", "console.example.com");

        ResponseCookie cookie = ConsolePages.sessionCookie("saip-ui-cafe-desk", "id", plain);
        ResponseCookie secure = ConsolePages.sessionCookie("saip-ui-cafe-desk", "id", proxied);

        assertThat(cookie.toString()).isEqualTo("saip-ui-cafe-desk=id; Path=/; HttpOnly; SameSite=Lax");
        assertThat(cookie.getMaxAge().isNegative()).as("no Max-Age: ends with the browser session").isTrue();
        assertThat(secure.isSecure()).isTrue();
        assertThat(ConsolePages.origin(proxied)).isEqualTo("https://console.example.com");
        assertThat(ConsolePages.expiredCookie("saip-ui", plain).toString()).contains("Max-Age=0");
    }

    @Test
    void aPageCarriesTheAppIconFromTheUngatedIconsPath() {
        String html = ConsolePages.page(HttpStatus.OK, "title", "heading", "<p>body</p>").getBody();

        assertThat(html).contains("<link rel=\"icon\" href=\"/icons/icon-32x32.png\" type=\"image/png\">");
    }

    @Test
    void withoutAHostHeaderTheOriginIsBuiltFromTheServerNameAndPort() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/ui/handoff");
        request.setServerName("10.1.2.3");
        request.setServerPort(18282);
        MockHttpServletRequest proxied = new MockHttpServletRequest("GET", "/ui/handoff");
        proxied.setServerName("console.internal");
        proxied.setServerPort(8080);
        proxied.addHeader("X-Forwarded-Proto", "https");

        assertThat(ConsolePages.origin(request)).isEqualTo("http://10.1.2.3:18282");
        assertThat(ConsolePages.origin(proxied)).isEqualTo("https://console.internal:8080");
    }

}

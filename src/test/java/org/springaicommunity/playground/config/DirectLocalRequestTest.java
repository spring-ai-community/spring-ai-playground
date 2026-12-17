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
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DirectLocalRequestTest {

    @Test
    void aBrowserOnThisComputerThatOpensALoopbackAddressIsDirectAndLocal() {
        assertThat(ConsolePages.directLocal(request("127.0.0.1", "localhost:8282"))).isTrue();
        assertThat(ConsolePages.directLocal(request("127.0.0.1", "127.0.0.1:18711"))).isTrue();
        assertThat(ConsolePages.directLocal(request("0:0:0:0:0:0:0:1", "[::1]:8282"))).isTrue();
    }

    @Test
    void aBrowserElsewhereIsNotLocalWhateverHostItSends() {
        assertThat(ConsolePages.directLocal(request("192.168.0.20", "localhost:8282"))).isFalse();
    }

    @Test
    void aProxyOnThisComputerDoesNotMakeItsVisitorsLocal() {
        assertThat(ConsolePages.directLocal(request("127.0.0.1", "playground.example"))).isFalse();
        assertThat(ConsolePages.directLocal(request("127.0.0.1", "127.0.0.1.playground.example"))).isFalse();
        for (String forwarded : List.of("Forwarded", "X-Forwarded-For", "X-Forwarded-Host",
                "X-Forwarded-Proto", "X-Real-IP", "Via")) {
            MockHttpServletRequest request = request("127.0.0.1", "localhost:8282");
            request.addHeader(forwarded, "value");
            assertThat(ConsolePages.directLocal(request)).as(forwarded).isFalse();
        }
    }

    @Test
    void aHostHeaderThatIsNotAnAddressIsNotLocalAndDoesNotFail() {
        assertThat(ConsolePages.directLocal(request("127.0.0.1", "local host:8282"))).isFalse();
        assertThat(ConsolePages.directLocal(request("127.0.0.1", "127.0.0.1:82 82"))).isFalse();
        assertThat(ConsolePages.directLocal(request("127.0.0.1", "[::1"))).isFalse();
    }

    private static MockHttpServletRequest request(String remoteAddress, String host) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(remoteAddress);
        request.addHeader("Host", host);
        return request;
    }
}

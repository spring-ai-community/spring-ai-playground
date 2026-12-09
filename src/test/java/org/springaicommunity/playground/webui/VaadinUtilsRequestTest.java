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
package org.springaicommunity.playground.webui;

import com.vaadin.flow.internal.CurrentInstance;
import com.vaadin.flow.server.VaadinRequest;
import com.vaadin.flow.server.VaadinServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VaadinUtilsRequestTest {

    private Map<Class<?>, CurrentInstance> previous;

    @BeforeEach
    void rememberTheCurrentRequest() {
        this.previous = CurrentInstance.getInstances();
        CurrentInstance.set(VaadinRequest.class, null);
    }

    @AfterEach
    void restoreTheCurrentRequest() {
        CurrentInstance.restoreInstances(this.previous);
    }

    private static VaadinServletRequest requestFrom(String remoteAddress, String host) {
        VaadinServletRequest request = mock(VaadinServletRequest.class);
        when(request.getRemoteAddr()).thenReturn(remoteAddress);
        when(request.getScheme()).thenReturn("http");
        when(request.getHeader("Host")).thenReturn(host);
        CurrentInstance.set(VaadinRequest.class, request);
        return request;
    }

    @Test
    void aLoopbackRequestWithoutProxyHeadersIsADirectLocalBrowser() {
        requestFrom("127.0.0.1", "localhost:8282");

        assertThat(VaadinUtils.isDirectLocalBrowser()).isTrue();
        assertThat(VaadinUtils.browserOrigin()).contains("http://localhost:8282");
    }

    @Test
    void aRequestForwardedByAProxyOrComingFromAnotherMachineIsNot() {
        when(requestFrom("127.0.0.1", "localhost:8282").getHeader("X-Forwarded-For")).thenReturn("203.0.113.7");
        assertThat(VaadinUtils.isDirectLocalBrowser()).isFalse();

        requestFrom("192.168.0.20", "desk.example.com:8282");
        assertThat(VaadinUtils.isDirectLocalBrowser()).isFalse();
        assertThat(VaadinUtils.browserOrigin()).contains("http://desk.example.com:8282");
    }

    @Test
    void aHostHeaderThatIsNotAnAddressIsNotALocalBrowser() {
        requestFrom("127.0.0.1", "not a host");

        assertThat(VaadinUtils.isDirectLocalBrowser()).isFalse();
    }

    @Test
    void withoutARequestThereIsNoLocalBrowserAndNoOrigin() {
        assertThat(VaadinUtils.isDirectLocalBrowser()).isFalse();
        assertThat(VaadinUtils.browserOrigin()).isEmpty();
    }
}

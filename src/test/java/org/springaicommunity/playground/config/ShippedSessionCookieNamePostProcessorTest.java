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
import org.springaicommunity.playground.service.console.ConsoleIdentity;
import org.springaicommunity.playground.service.mcp.bundle.BundleHome;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

class ShippedSessionCookieNamePostProcessorTest {

    private final ShippedSessionCookieNamePostProcessor postProcessor = new ShippedSessionCookieNamePostProcessor();

    @Test
    void aShippedServerNamesItsServletSessionCookieAfterItself() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty(BundleHome.SOURCE_PROPERTY, "/opt/saip-bundle")
                .withProperty(ConsoleIdentity.SERVER_NAME_PROPERTY, "cafe-desk");

        this.postProcessor.postProcessEnvironment(environment, null);

        assertThat(environment.getProperty(ShippedSessionCookieNamePostProcessor.COOKIE_NAME_PROPERTY))
                .isEqualTo("JSESSIONID-cafe-desk");
    }

    @Test
    void theRootAppKeepsTheContainerDefault() {
        MockEnvironment environment = new MockEnvironment();

        this.postProcessor.postProcessEnvironment(environment, null);

        assertThat(environment.containsProperty(ShippedSessionCookieNamePostProcessor.COOKIE_NAME_PROPERTY))
                .isFalse();
    }

    @Test
    void anExplicitCookieNameWins() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty(BundleHome.SOURCE_PROPERTY, "/opt/saip-bundle")
                .withProperty(ConsoleIdentity.SERVER_NAME_PROPERTY, "cafe-desk")
                .withProperty(ShippedSessionCookieNamePostProcessor.COOKIE_NAME_PROPERTY, "MYSESSION");

        this.postProcessor.postProcessEnvironment(environment, null);

        assertThat(environment.getProperty(ShippedSessionCookieNamePostProcessor.COOKIE_NAME_PROPERTY))
                .isEqualTo("MYSESSION");
    }

}

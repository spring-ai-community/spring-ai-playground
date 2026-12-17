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
package org.springaicommunity.playground.service.console;

import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.mcp.bundle.BundleHome;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

class ConsoleIdentityTest {

    @Test
    void withoutABundleSourceTheAppIsTheRoot() {
        ConsoleIdentity identity = ConsoleIdentity.resolve(new MockEnvironment());

        assertThat(identity.shipped()).isFalse();
        assertThat(identity.title()).isEqualTo("Spring AI Playground");
        assertThat(identity.pageTitle()).isEqualTo("Spring AI Playground");
    }

    @Test
    void aBundleSourceMakesTheAppAShippedServerNamedAfterItsBuiltInServer() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty(BundleHome.SOURCE_PROPERTY, "/opt/saip-bundle")
                .withProperty(ConsoleIdentity.SERVER_NAME_PROPERTY, "cafe-desk")
                .withProperty(ConsoleIdentity.VERSION_PROPERTY, "0.2.0")
                .withProperty(ConsoleIdentity.TARGET_PROPERTY, "build-box");

        ConsoleIdentity identity = ConsoleIdentity.resolve(environment);

        assertThat(identity.shipped()).isTrue();
        assertThat(identity.serverName()).isEqualTo("cafe-desk");
        assertThat(identity.version()).isEqualTo("0.2.0");
        assertThat(identity.target()).isEqualTo("build-box");
        assertThat(identity.title()).isEqualTo("cafe-desk");
        assertThat(identity.pageTitle()).isEqualTo("cafe-desk · Spring AI Playground");
    }

    @Test
    void anUnknownTargetIsLeftEmpty() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty(BundleHome.SOURCE_PROPERTY, "/opt/saip-bundle")
                .withProperty(ConsoleIdentity.SERVER_NAME_PROPERTY, "bike-desk");

        ConsoleIdentity identity = ConsoleIdentity.resolve(environment);

        assertThat(identity.target()).isNull();
    }

}

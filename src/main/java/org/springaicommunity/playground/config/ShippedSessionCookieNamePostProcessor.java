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

import org.springaicommunity.playground.service.console.ConsoleIdentity;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.util.Map;

public class ShippedSessionCookieNamePostProcessor implements EnvironmentPostProcessor, Ordered {

    public static final String COOKIE_NAME_PROPERTY = "server.servlet.session.cookie.name";
    static final String PROPERTY_SOURCE_NAME = "saipShippedSessionCookie";
    static final String COOKIE_PREFIX = "JSESSIONID";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        ConsoleIdentity identity = ConsoleIdentity.resolve(environment);
        if (!identity.shipped() || environment.containsProperty(COOKIE_NAME_PROPERTY)) return;
        environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME,
                Map.of(COOKIE_NAME_PROPERTY, COOKIE_PREFIX + identity.cookieSuffix())));
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

}

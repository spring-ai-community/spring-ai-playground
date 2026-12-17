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

import org.springaicommunity.playground.observability.source.SourceIdentity;
import org.springaicommunity.playground.service.mcp.bundle.BundleHome;
import org.springframework.core.env.Environment;

public record ConsoleIdentity(boolean shipped, String serverName, String version, String target) {

    public static final String APP_NAME = "Spring AI Playground";
    public static final String SERVER_NAME_PROPERTY = "spring.ai.playground.built-in-mcp-server.name";
    public static final String VERSION_PROPERTY = "spring.ai.mcp.server.version";
    public static final String TARGET_PROPERTY = SourceIdentity.SHIPYARD_TARGET_PROPERTY;

    public static ConsoleIdentity root() {
        return new ConsoleIdentity(false, null, null, null);
    }

    public static ConsoleIdentity shipped(String serverName, String version, String target) {
        return new ConsoleIdentity(true, serverName, blankToNull(version), blankToNull(target));
    }

    public static ConsoleIdentity resolve(Environment environment) {
        String bundleSource = environment.getProperty(BundleHome.SOURCE_PROPERTY, "");
        if (bundleSource.isBlank()) return root();
        return shipped(environment.getProperty(SERVER_NAME_PROPERTY, "shipped-server"),
                environment.getProperty(VERSION_PROPERTY), environment.getProperty(TARGET_PROPERTY));
    }

    public String title() {
        return this.shipped ? this.serverName : APP_NAME;
    }

    public String pageTitle() {
        return this.shipped ? this.serverName + " · " + APP_NAME : APP_NAME;
    }

    public String pageTitle(String viewTitle) {
        if (viewTitle == null || viewTitle.isBlank() || APP_NAME.equals(viewTitle)) return pageTitle();
        return this.shipped ? this.serverName + " · " + viewTitle : viewTitle;
    }

    public String cookieSuffix() {
        return this.shipped ? "-" + this.serverName : "";
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

}

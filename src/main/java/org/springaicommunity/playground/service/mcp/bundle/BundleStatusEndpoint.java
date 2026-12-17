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
package org.springaicommunity.playground.service.mcp.bundle;

import org.springaicommunity.playground.config.UiProperties;
import org.springaicommunity.playground.service.console.ConsoleAccessService;
import org.springaicommunity.playground.service.console.ConsoleAccessService.Mode;
import org.springframework.boot.actuate.endpoint.annotation.Endpoint;
import org.springframework.boot.actuate.endpoint.annotation.ReadOperation;
import org.springframework.stereotype.Component;

@Component
@Endpoint(id = BundleStatusEndpoint.ID)
public class BundleStatusEndpoint {

    public static final String ID = "bundle";

    private final BundleDependencyMonitor dependencyMonitor;
    private final UiProperties uiProperties;
    private final ConsoleAccessService consoleAccessService;

    public BundleStatusEndpoint(BundleDependencyMonitor dependencyMonitor, UiProperties uiProperties,
            ConsoleAccessService consoleAccessService) {
        this.dependencyMonitor = dependencyMonitor;
        this.uiProperties = uiProperties;
        this.consoleAccessService = consoleAccessService;
    }

    @ReadOperation
    public BundleDependencyMonitor.Status status() {
        return this.dependencyMonitor.status().withUiAccess(uiAccess());
    }

    private String uiAccess() {
        if (Boolean.FALSE.equals(this.uiProperties.enabled())) return BundleDependencyMonitor.Status.UI_OFF;
        return this.consoleAccessService.mode() == Mode.TOKEN ? BundleDependencyMonitor.Status.UI_TOKEN
                : BundleDependencyMonitor.Status.UI_OPEN;
    }

}

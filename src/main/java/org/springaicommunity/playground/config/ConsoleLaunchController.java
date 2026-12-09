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

import jakarta.servlet.http.HttpServletRequest;
import org.springaicommunity.playground.service.console.ConsoleAccessService;
import org.springaicommunity.playground.service.console.ConsoleIdentity;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.ConsoleLink;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.util.HtmlUtils;

@Controller
public class ConsoleLaunchController {

    static final String SHIPYARD_PATH = "/shipyard";

    private final ObjectProvider<ShipyardService> shipyardServiceProvider;
    private final ConsoleIdentity identity;

    public ConsoleLaunchController(ObjectProvider<ShipyardService> shipyardServiceProvider,
            ConsoleIdentity identity) {
        this.shipyardServiceProvider = shipyardServiceProvider;
        this.identity = identity;
    }

    @GetMapping(ConsoleAccessService.LAUNCH_PATH + "{serverName}")
    public ResponseEntity<String> launch(@PathVariable String serverName, HttpServletRequest request) {
        ShipyardService shipyardService = this.shipyardServiceProvider.getIfAvailable();
        if (this.identity.shipped() || shipyardService == null) {
            return failure(HttpStatus.NOT_FOUND, serverName, "A shipped server does not open other consoles.");
        }
        try {
            ConsoleLink link = shipyardService.consoleLink(serverName, ConsolePages.origin(request));
            return ConsolePages.redirect(link.url());
        } catch (IllegalArgumentException e) {
            return failure(HttpStatus.NOT_FOUND, serverName, e.getMessage());
        } catch (IllegalStateException e) {
            return failure(HttpStatus.CONFLICT, serverName, e.getMessage());
        }
    }

    private ResponseEntity<String> failure(HttpStatus status, String serverName, String reason) {
        String body = "<p>" + HtmlUtils.htmlEscape(reason == null ? "The console could not be opened." : reason)
                + "</p><p><a href=\"" + SHIPYARD_PATH + "\">Back to Shipyard</a></p>";
        return ConsolePages.page(status, serverName + " · " + ConsoleIdentity.APP_NAME,
                "Console of " + serverName, body);
    }

}

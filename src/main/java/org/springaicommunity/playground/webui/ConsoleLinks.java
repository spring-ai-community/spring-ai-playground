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

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.AnchorTarget;
import org.springaicommunity.playground.service.console.ConsoleAccessService;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.ConsoleInfo;

public final class ConsoleLinks {

    public static final String OPEN_LABEL = "Open console";
    public static final String OPEN_HINT = "Open this server's own screens (Home, Tool Studio, MCP Server, "
            + "Vector Database, Agentic Chat, Observability) in a new window";
    static final String ROUTER_IGNORE = "router-ignore";

    private ConsoleLinks() {
    }

    public static String launchPath(String serverName) {
        return ConsoleAccessService.LAUNCH_PATH + serverName;
    }

    public static Anchor launch(String serverName, Component... content) {
        Anchor anchor = new Anchor(launchPath(serverName), content);
        anchor.setTarget(AnchorTarget.BLANK);
        anchor.getElement().setAttribute("rel", "noopener");
        anchor.getElement().setAttribute(ROUTER_IGNORE, true);
        anchor.getElement().setAttribute("aria-label", OPEN_LABEL + " of " + serverName);
        anchor.getStyle().set("text-decoration", "none");
        return anchor;
    }

    public static void availability(Anchor anchor, String serverName, ConsoleInfo console) {
        if (console.available()) {
            anchor.setHref(launchPath(serverName));
            anchor.getElement().removeAttribute("aria-disabled");
            anchor.getStyle().remove("pointer-events").remove("opacity");
            anchor.setTitle(console.reason() == null ? OPEN_HINT : console.reasonText());
            return;
        }
        anchor.removeHref();
        anchor.getElement().setAttribute("aria-disabled", "true");
        anchor.getStyle().set("pointer-events", "none").set("opacity", "0.5");
        anchor.setTitle(console.reason() == null ? "" : console.reasonText());
    }


    public static Anchor back(String url, Component... content) {
        Anchor anchor = new Anchor(url, content);
        anchor.getElement().setAttribute(ROUTER_IGNORE, true);
        anchor.getElement().setAttribute("rel", "noreferrer");
        anchor.setTitle(url);
        anchor.getStyle().set("text-decoration", "none");
        return anchor;
    }

}

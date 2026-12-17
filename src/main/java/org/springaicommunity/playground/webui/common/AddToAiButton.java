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
package org.springaicommunity.playground.webui.common;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.JsModule;
import com.vaadin.flow.component.dependency.NpmPackage;
import com.vaadin.flow.component.icon.VaadinIcon;
import org.springaicommunity.playground.service.mcp.connect.AddToAiTarget;

import java.util.function.Supplier;

@JsModule("./playground/add-to-ai.js")
@NpmPackage(value = "mcp-inspector-web", version = "0.1.4")
public class AddToAiButton extends Button {

    public static final String LABEL = "Add to AI";
    public static final String TOOLTIP =
            "Add this MCP server to an AI app: one click where the app allows, or the command, file or steps to copy";

    static final String OPEN_EXPRESSION = "window.playgroundAddToAi.open($0, $1, $2, $3, $4, $5)";

    private final Supplier<AddToAiTarget> targetSupplier;

    public AddToAiButton(Supplier<AddToAiTarget> targetSupplier) {
        super(LABEL, VaadinIcon.PLUG.create());
        this.targetSupplier = targetSupplier;
        setTooltipText(TOOLTIP);
        addClickListener(event -> open());
    }

    public void open() {
        AddToAiTarget target = this.targetSupplier.get();
        getElement().executeJs(OPEN_EXPRESSION, target.name(), target.url(), target.bearerToken().orElse(null),
                target.tokenRequired(), target.verified(), target.appIcons());
    }
}

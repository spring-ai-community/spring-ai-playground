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
package org.springaicommunity.playground.webui.common.sidebar;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.theme.lumo.LumoUtility;

import java.util.List;

public final class SidebarItemLayout {

    private SidebarItemLayout() {}

    public static Div twoRow(Span dot, Span title, List<Span> pills, boolean dimmed) {
        Div row = new Div();
        row.addClassNames(LumoUtility.Display.FLEX, LumoUtility.FlexDirection.COLUMN, LumoUtility.Width.FULL);
        row.getStyle().set("gap", "0.35em");
        if (dimmed) row.getStyle().set("opacity", "0.78");

        HorizontalLayout titleRow = new HorizontalLayout();
        titleRow.setSpacing(false);
        titleRow.setAlignItems(HorizontalLayout.Alignment.CENTER);
        titleRow.addClassNames(LumoUtility.FontWeight.SEMIBOLD, LumoUtility.TextColor.BODY);
        titleRow.getStyle().set("gap", "0.4em");
        titleRow.add(dot, title);
        row.add(titleRow);

        if (pills != null && !pills.isEmpty()) {
            HorizontalLayout pillRow = new HorizontalLayout();
            pillRow.setSpacing(false);
            pillRow.addClassNames(LumoUtility.FlexWrap.WRAP);
            pillRow.getStyle().set("gap", "0.25em")
                    .set("padding-inline-start", "1em");
            for (Span pill : pills) {
                if (pill != null) pillRow.add(pill);
            }
            row.add(pillRow);
        }
        return row;
    }
}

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
package org.springaicommunity.playground.webui.tool;

import com.vaadin.flow.component.combobox.MultiSelectComboBox;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.theme.lumo.LumoUtility;
import org.springaicommunity.playground.service.tool.ToolSpec;
import org.springaicommunity.playground.webui.common.UiPalette;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

public final class ExposedToolsSelector {

    private ExposedToolsSelector() {
    }

    public static MultiSelectComboBox<ToolSpec> newCustomSelector(Function<ToolSpec, String> riskLevelFn,
            Function<ToolSpec, String> categoryFn) {
        return newCategorizedSelector("Custom tools to expose", "Tools you built in Tool Studio.",
                riskLevelFn, categoryFn);
    }

    public static MultiSelectComboBox<ToolSpec> newComposedSelector(Function<ToolSpec, String> riskLevelFn,
            Function<ToolSpec, String> categoryFn) {
        return newCategorizedSelector("Composed external tools",
                "Tools re-exposed from connected external MCP servers - risk and HITL governed.",
                riskLevelFn, categoryFn);
    }

    public static MultiSelectComboBox<ToolSpec> newBuiltinSelector(Function<ToolSpec, String> riskLevelFn,
            Function<ToolSpec, String> categoryFn) {
        return newCategorizedSelector("Built-in tools to expose",
                "Local-Passed built-in tools - tick which to expose.", riskLevelFn, categoryFn);
    }

    public static MultiSelectComboBox<ToolSpec> newCategorizedSelector(String label, String helperText,
            Function<ToolSpec, String> riskLevelFn, Function<ToolSpec, String> categoryFn) {
        MultiSelectComboBox<ToolSpec> selector = new MultiSelectComboBox<>();
        selector.setLabel(label);
        selector.setHelperText(helperText);
        selector.setItemLabelGenerator(ToolSpec::name);
        selector.setRenderer(toolSpecRenderer(riskLevelFn, categoryFn));
        selector.setWidthFull();
        selector.setClearButtonVisible(true);
        return selector;
    }

    private static ComponentRenderer<VerticalLayout, ToolSpec> toolSpecRenderer(
            Function<ToolSpec, String> riskLevelFn, Function<ToolSpec, String> categoryFn) {
        return new ComponentRenderer<>(spec -> {
            Span name = new Span(spec.name());
            name.addClassNames(LumoUtility.Flex.AUTO, LumoUtility.Overflow.HIDDEN, LumoUtility.TextOverflow.ELLIPSIS);
            HorizontalLayout row = new HorizontalLayout(name);
            if (categoryFn != null) {
                Span category = new Span(categoryFn.apply(spec));
                category.addClassNames(LumoUtility.FontSize.XXSMALL,
                        LumoUtility.TextColor.SECONDARY,
                        LumoUtility.Whitespace.NOWRAP);
                category.getStyle().set("flex", "0 0 auto");
                row.add(category);
            }
            row.add(riskBadge(riskLevelFn.apply(spec)));
            row.setAlignItems(FlexComponent.Alignment.CENTER);
            row.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
            row.setWidthFull();
            row.setSpacing(false);
            row.addClassNames(LumoUtility.Gap.SMALL);
            VerticalLayout item = new VerticalLayout(row);
            item.setPadding(false);
            item.setSpacing(false);
            item.setWidthFull();
            item.getStyle().set("gap", "0").set("padding", "var(--lumo-space-xs) 0");
            String description = spec.description();
            if (description != null && !description.isBlank()) {
                Span desc = new Span(description);
                desc.addClassNames(LumoUtility.FontSize.XSMALL,
                        LumoUtility.TextColor.SECONDARY,
                        LumoUtility.Whitespace.NOWRAP,
                        LumoUtility.Overflow.HIDDEN,
                        LumoUtility.TextOverflow.ELLIPSIS,
                        LumoUtility.Display.BLOCK);
                desc.getStyle().set("max-width", "32em");
                item.add(desc);
            }
            item.getElement().setAttribute("title",
                    description == null || description.isBlank() ? spec.name() : description);
            return item;
        });
    }

    private static Span riskBadge(String level) {
        Span badge = new Span(level == null ? "L0" : level);
        badge.addClassNames(LumoUtility.FontSize.XXSMALL, LumoUtility.BorderRadius.SMALL);
        badge.getStyle().set("font-weight", "var(--lumo-font-weight-semibold)")
                .set("padding", "1px 6px")
                .set("font-family", "'SF Mono', 'Monaco', 'Cascadia Code', 'Consolas', monospace")
                .set("flex", "0 0 auto");
        switch (level == null ? "L0" : level) {
            case "L0", "L1" -> badge.getStyle().set("background", UiPalette.RISK_BADGE_SAFE_BACKGROUND)
                    .set("color", "var(--lumo-success-text-color)");
            case "L2", "L3" -> badge.getStyle().set("background", UiPalette.RISK_BADGE_CAUTION_BACKGROUND)
                    .set("color", UiPalette.RISK_BADGE_CAUTION_TEXT);
            default -> badge.getStyle().set("background", UiPalette.RISK_BADGE_DANGER_BACKGROUND)
                    .set("color", "var(--lumo-error-text-color)");
        }
        return badge;
    }



    public static void applyEmptyState(MultiSelectComboBox<ToolSpec> selector, boolean isEmpty,
            String emptyPlaceholder, String filledPlaceholder) {
        selector.setEnabled(!isEmpty);
        selector.setPlaceholder(isEmpty ? emptyPlaceholder : filledPlaceholder);
    }


    public static Set<ToolSpec> resolveBuiltinSelection(List<ToolSpec> exposableBuiltins, Set<String> exposedToolIds) {
        LinkedHashSet<ToolSpec> result = new LinkedHashSet<>();
        for (ToolSpec spec : exposableBuiltins) {
            if (exposedToolIds.contains(spec.toolId())) result.add(spec);
        }
        return result;
    }
}

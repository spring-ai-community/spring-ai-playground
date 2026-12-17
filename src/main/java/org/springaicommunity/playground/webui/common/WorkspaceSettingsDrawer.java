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

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.ShortcutRegistration;
import com.vaadin.flow.component.Shortcuts;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.theme.lumo.LumoUtility;

import java.util.function.Supplier;

import static org.springaicommunity.playground.webui.VaadinUtils.styledIcon;

public class WorkspaceSettingsDrawer extends Div {

    private final H4 titleElement;
    private final Div bodyDiv;
    private final HorizontalLayout footerLayout;
    private final Div scrim;

    private Supplier<? extends Component> bodyFactory;
    private Runnable onOpenCallback;
    private Button applyButton;
    private Button secondaryButton;
    private Runnable currentApplyAction;
    private boolean applyAutoCloses = true;
    private boolean opened;
    private ShortcutRegistration escapeRegistration;

    public WorkspaceSettingsDrawer(String title) {
        this.scrim = buildScrim();

        addClassName("workspace-settings-drawer");
        getElement().setAttribute("inert", true);
        addClassNames(LumoUtility.BoxSizing.BORDER,
                LumoUtility.BorderRadius.LARGE,
                LumoUtility.Display.FLEX,
                LumoUtility.FlexDirection.COLUMN,
                LumoUtility.Overflow.HIDDEN);
        getStyle().set("position", "absolute")
                .set("top", "var(--lumo-space-m)")
                .set("right", "var(--lumo-space-m)")
                .set("max-height", "calc(100% - 2 * var(--lumo-space-m))")
                .set("width", "min(720px, calc(100% - 2 * var(--lumo-space-m)))")
                .set("background-color", "var(--lumo-base-color)")
                .set("border", "1px solid var(--lumo-contrast-10pct)")
                .set("box-shadow", "var(--lumo-box-shadow-xl)")
                .set("transform", "translateX(calc(100% + var(--lumo-space-m) * 2))")
                .set("transition", "transform 220ms ease-out, visibility 0s linear 220ms")
                .set("visibility", "hidden")
                .set("z-index", "21");

        this.titleElement = new H4(title);
        this.titleElement.addClassNames(LumoUtility.Margin.NONE, LumoUtility.Whitespace.NOWRAP);
        this.titleElement.getStyle().set("flex", "1");

        Button closeButton = new Button(styledIcon(VaadinIcon.CLOSE.create()), e -> close());
        closeButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        closeButton.setTooltipText("Close");

        HorizontalLayout headerRow = new HorizontalLayout(titleElement, closeButton);
        headerRow.setWidthFull();
        headerRow.setAlignItems(FlexComponent.Alignment.CENTER);
        headerRow.getStyle().set("padding", "var(--lumo-space-s) var(--lumo-space-m)")
                .set("border-bottom", "1px solid var(--lumo-contrast-10pct)")
                .set("flex", "0 0 auto");

        this.bodyDiv = new Div();
        this.bodyDiv.setWidthFull();
        this.bodyDiv.addClassNames(LumoUtility.BoxSizing.BORDER, LumoUtility.Padding.MEDIUM);
        this.bodyDiv.getStyle().set("flex", "0 1 auto")
                .set("overflow-y", "auto");

        this.footerLayout = new HorizontalLayout();
        this.footerLayout.setWidthFull();
        this.footerLayout.setJustifyContentMode(FlexComponent.JustifyContentMode.END);
        this.footerLayout.getStyle().set("padding", "var(--lumo-space-s) var(--lumo-space-m)")
                .set("border-top", "1px solid var(--lumo-contrast-10pct)")
                .set("flex", "0 0 auto");
        this.footerLayout.setVisible(false);

        add(headerRow, bodyDiv, footerLayout);
    }

    private Div buildScrim() {
        Div s = new Div();
        s.addClassName("workspace-settings-drawer-scrim");
        s.getStyle().set("position", "absolute")
                .set("inset", "0")
                .set("background-color", "transparent")
                .set("z-index", "20")
                .set("display", "none");
        s.getElement().addEventListener("click", e -> close());
        return s;
    }

    Div getScrim() {
        return scrim;
    }

    public WorkspaceSettingsDrawer setBodyFactory(Supplier<? extends Component> factory) {
        this.bodyFactory = factory;
        return this;
    }

    public WorkspaceSettingsDrawer setOnOpen(Runnable callback) {
        this.onOpenCallback = callback;
        return this;
    }

    public WorkspaceSettingsDrawer setBody(Component body) {
        bodyDiv.removeAll();
        bodyDiv.add(body);
        return this;
    }

    public WorkspaceSettingsDrawer setApplyButton(String label, Runnable applyAction) {
        return setApplyButton(label, applyAction, true);
    }

    public WorkspaceSettingsDrawer setApplyButton(String label, Runnable applyAction, boolean autoClose) {
        this.currentApplyAction = applyAction;
        this.applyAutoCloses = autoClose;
        if (applyButton == null) {
            applyButton = new Button(label);
            applyButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            applyButton.addClickListener(e -> {
                if (currentApplyAction != null) {
                    currentApplyAction.run();
                }
                if (applyAutoCloses) close();
            });
            footerLayout.add(applyButton);
        } else {
            applyButton.setText(label);
        }
        footerLayout.setVisible(true);
        return this;
    }

    public void setApplyEnabled(boolean enabled) {
        if (applyButton != null) {
            applyButton.setEnabled(enabled);
        }
    }

    public WorkspaceSettingsDrawer setSecondaryButton(String label, Runnable action) {
        if (secondaryButton == null) {
            secondaryButton = new Button(label);
            secondaryButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
            secondaryButton.addClickListener(e -> {
                if (action != null) action.run();
                close();
            });
            footerLayout.addComponentAsFirst(secondaryButton);
        } else {
            secondaryButton.setText(label);
        }
        footerLayout.setVisible(true);
        return this;
    }

    public void open() {
        if (bodyFactory != null) {
            bodyDiv.removeAll();
            bodyDiv.add(bodyFactory.get());
        }
        if (onOpenCallback != null) {
            onOpenCallback.run();
        }
        scrim.getStyle().set("display", "block");
        getElement().removeAttribute("inert");
        getStyle().set("visibility", "visible").set("transition", "transform 220ms ease-out")
                .set("transform", "translateX(0)");
        if (escapeRegistration == null) {
            escapeRegistration = Shortcuts.addShortcutListener(this, this::close, Key.ESCAPE);
        }
        opened = true;
    }

    public void close() {
        getStyle().set("transition", "transform 220ms ease-out, visibility 0s linear 220ms")
                .set("transform", "translateX(calc(100% + var(--lumo-space-m) * 2))")
                .set("visibility", "hidden");
        getElement().setAttribute("inert", true);
        scrim.getStyle().set("display", "none");
        if (escapeRegistration != null) {
            escapeRegistration.remove();
            escapeRegistration = null;
        }
        opened = false;
    }

    boolean closesOnEscape() {
        return escapeRegistration != null;
    }

    public void toggle() {
        if (opened) {
            close();
        } else {
            open();
        }
    }
}

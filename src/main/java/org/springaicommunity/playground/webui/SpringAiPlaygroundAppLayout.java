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
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.UIDetachedException;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.popover.Popover;
import com.vaadin.flow.component.popover.PopoverPosition;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.RouterLink;
import com.vaadin.flow.server.VaadinRequest;
import com.vaadin.flow.server.VaadinServletRequest;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import com.vaadin.flow.theme.lumo.LumoUtility;
import org.springaicommunity.playground.service.console.ConsoleAccessService;
import org.springaicommunity.playground.service.console.ConsoleAccessService.Mode;
import org.springaicommunity.playground.service.console.ConsoleAccessService.ReturnLink;
import org.springaicommunity.playground.service.console.ConsoleIdentity;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.ConsoleInfo;
import org.springaicommunity.playground.webui.chat.ChatView;
import org.springaicommunity.playground.webui.home.HomeView;
import org.springaicommunity.playground.webui.mcp.McpServerView;
import org.springaicommunity.playground.webui.observability.ObservabilityView;
import org.springaicommunity.playground.webui.shipyard.ShipyardView;
import org.springaicommunity.playground.webui.tool.ToolStudioView;
import org.springaicommunity.playground.webui.vectorstore.VectorStoreView;
import org.springframework.beans.factory.ObjectProvider;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@CssImport("./playground/sidebar.css")
@CssImport("./playground/input-placeholder.css")
@CssImport("./playground/disabled-combo.css")
@CssImport("./playground/console.css")
// The parent layout must allow access at least as broadly as its views, or navigation is denied.
@AnonymousAllowed
public class SpringAiPlaygroundAppLayout extends AppLayout
        implements BeforeEnterObserver, HasDynamicTitle {

    static final String SHIPPED_CLASS = "saip-shipped";
    static final String INSTANCES_LABEL = "Instances";
    static final String THIS_APP_LABEL = "This app";
    static final String BACK_LABEL = "Back to " + ConsoleIdentity.APP_NAME;
    static final String LOCK_LABEL = "Lock screens";
    static final String CHECKING_LABEL = "checking";
    static final String SHIPPED_SUBTITLE = "Shipyard server";
    private static final String LOCK_JS = "fetch($0, {method: 'POST', credentials: 'same-origin'})"
            + ".finally(() => window.location.assign($1));";

    private record InstanceRow(Anchor link, Span state) {}

    private final ConsoleIdentity identity;
    private final ObjectProvider<ShipyardService> shipyardServiceProvider;
    private final Tabs tabs;
    private final Map<Tab, Class<? extends Component>> tabToView = new LinkedHashMap<>();
    private final Map<Class<? extends Component>, Tab> viewToTab = new HashMap<>();
    private final Map<String, InstanceRow> instanceRows = new HashMap<>();
    private Button instanceSwitcher;

    public SpringAiPlaygroundAppLayout(ConsoleIdentity identity, ConsoleAccessService accessService,
            ObjectProvider<ShipyardService> shipyardServiceProvider) {
        this.identity = identity;
        this.shipyardServiceProvider = shipyardServiceProvider;
        HorizontalLayout titleLayout = new HorizontalLayout();
        titleLayout.setPadding(true);
        titleLayout.setSpacing(true);
        titleLayout.setAlignItems(FlexComponent.Alignment.CENTER);
        titleLayout.setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);
        Image springImg = new Image("icons/icon.png", ConsoleIdentity.APP_NAME);
        springImg.getStyle().set("width", "var(--lumo-icon-size-l)").set("height", "var(--lumo-icon-size-l)");
        Div springImgDiv = new Div(springImg);
        springImgDiv.addClassNames(LumoUtility.Display.FLEX, LumoUtility.AlignItems.CENTER);
        springImgDiv.getStyle().set("justify-content", "center");
        H3 title = new H3(identity.title());
        title.addClassNames(LumoUtility.Margin.NONE, LumoUtility.Whitespace.NOWRAP);
        titleLayout.add(springImgDiv, identity.shipped() ? shippedTitleBlock(title, accessService) : title);
        if (!identity.shipped()) {
            titleLayout.add(instanceSwitcher());
        }
        addToNavbar(titleLayout);
        if (identity.shipped()) {
            addClassName(SHIPPED_CLASS);
        }

        this.tabs = new Tabs();
        createTab("Home", VaadinIcon.HOME, HomeView.class);
        createTab("Tool Studio", VaadinIcon.TOOLS, ToolStudioView.class);
        createTab("MCP Server", VaadinIcon.TOOLBOX, McpServerView.class);
        createTab("Vector Database", VaadinIcon.SEARCH_PLUS, VectorStoreView.class);
        createTab("Agentic Chat", VaadinIcon.CHAT, ChatView.class);
        if (!identity.shipped()) {
            Tab shipyardTab = createTab("Shipyard", VaadinIcon.ANCHOR, ShipyardView.class);
            shipyardTab.addClassName("ops-tab-first");
        }
        Tab observabilityTab = createTab("Observability", VaadinIcon.DASHBOARD, ObservabilityView.class);
        if (identity.shipped()) {
            observabilityTab.addClassName("ops-tab-first");
        }
        this.tabs.setWidthFull();
        addToNavbar(tabs);

        this.tabs.addSelectedChangeListener(event -> {
            Class<? extends Component> targetView = this.tabToView.get(event.getSelectedTab());
            if (targetView != null) {
                UI.getCurrent().navigate(targetView);
            }
        });
    }

    @Override
    public String getPageTitle() {
        return this.identity.pageTitle(currentViewTitle());
    }

    private static String currentViewTitle() {
        Component view;
        try {
            view = UI.getCurrent().getCurrentView();
        } catch (IllegalStateException e) {
            return ConsoleIdentity.APP_NAME;
        }
        if (view instanceof HasDynamicTitle dynamicTitle) return dynamicTitle.getPageTitle();
        PageTitle pageTitle = view.getClass().getAnnotation(PageTitle.class);
        return pageTitle == null ? ConsoleIdentity.APP_NAME : pageTitle.value();
    }

    private Component shippedTitleBlock(H3 title, ConsoleAccessService accessService) {
        Span subtitle = new Span(subtitle(this.identity));
        subtitle.addClassNames(LumoUtility.FontSize.XSMALL,
                LumoUtility.TextColor.SECONDARY,
                LumoUtility.Whitespace.NOWRAP);
        Div lines = new Div(title, subtitle);
        lines.addClassNames(LumoUtility.Display.FLEX, LumoUtility.FlexDirection.COLUMN);
        lines.getStyle().set("line-height", "1.2");
        HorizontalLayout block = new HorizontalLayout(lines);
        block.setAlignItems(FlexComponent.Alignment.CENTER);
        block.setPadding(false);
        ReturnLink back = returnLink(accessService);
        if (back.present()) {
            Span backLabel = new Span(VaadinIcon.ARROW_LEFT.create(), new Span(BACK_LABEL));
            backLabel.addClassNames(LumoUtility.AlignItems.CENTER,
                    LumoUtility.Gap.XSMALL,
                    LumoUtility.FontSize.SMALL,
                    LumoUtility.Whitespace.NOWRAP);
            backLabel.getStyle().set("display", "inline-flex");
            block.add(ConsoleLinks.back(back.url(), backLabel));
        }
        if (accessService.mode() == Mode.TOKEN) {
            Button lockScreens = new Button(LOCK_LABEL, VaadinIcon.LOCK.create(), e ->
                    UI.getCurrent().getPage().executeJs(LOCK_JS, ConsoleAccessService.LOGOUT_PATH,
                            ConsoleAccessService.LOGIN_PATH));
            lockScreens.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_SMALL);
            lockScreens.setTooltipText("Lock the screens of " + this.identity.serverName() + " in this browser again");
            block.add(lockScreens);
        }
        return block;
    }

    private static ReturnLink returnLink(ConsoleAccessService accessService) {
        if (!(VaadinRequest.getCurrent() instanceof VaadinServletRequest request)) return ReturnLink.NONE;
        return accessService.returnLink(request.getHttpServletRequest());
    }

    private Component instanceSwitcher() {
        this.instanceSwitcher = new Button(INSTANCES_LABEL, VaadinIcon.CHEVRON_DOWN_SMALL.create());
        this.instanceSwitcher.setIconAfterText(true);
        this.instanceSwitcher.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        this.instanceSwitcher.setTooltipText("This app and the Shipyard servers it runs; pick one to open its "
                + "console");
        Div rows = new Div();
        rows.addClassNames(LumoUtility.Display.FLEX, LumoUtility.FlexDirection.COLUMN, LumoUtility.Gap.XSMALL);
        rows.getStyle().set("padding", "var(--lumo-space-s) var(--lumo-space-m)")
                .set("min-width", "18rem");
        Popover popover = new Popover(rows);
        popover.setTarget(this.instanceSwitcher);
        popover.setPosition(PopoverPosition.BOTTOM_START);
        popover.addOpenedChangeListener(event -> {
            if (event.isOpened()) fillInstances(rows);
        });
        HorizontalLayout holder = new HorizontalLayout(this.instanceSwitcher, popover);
        holder.setPadding(false);
        holder.setSpacing(false);
        return holder;
    }

    private void fillInstances(Div rows) {
        rows.removeAll();
        this.instanceRows.clear();
        Span thisApp = new Span(VaadinIcon.CHECK.create(), new Span(THIS_APP_LABEL + " · "
                + ConsoleIdentity.APP_NAME));
        thisApp.addClassNames(LumoUtility.AlignItems.CENTER,
                LumoUtility.Gap.XSMALL,
                LumoUtility.TextColor.SECONDARY,
                LumoUtility.FontSize.SMALL);
        thisApp.getStyle().set("display", "inline-flex");
        rows.add(thisApp);
        ShipyardService shipyardService = this.shipyardServiceProvider.getIfAvailable();
        List<String> serverNames = shipyardService == null ? List.of() : shipyardService.serverNames();
        for (String serverName : serverNames) {
            rows.add(instanceRow(serverName));
        }
        RouterLink manage = new RouterLink("Manage in Shipyard", ShipyardView.class);
        manage.addClassNames(LumoUtility.FontSize.SMALL, LumoUtility.Margin.Top.XSMALL);
        rows.add(manage);
        Optional<UI> ui = getUI();
        if (shipyardService == null || ui.isEmpty() || serverNames.isEmpty()) return;
        shipyardService.loadConsoleInfo(serverNames, (serverName, console) -> {
            try {
                ui.get().access(() -> showInstanceState(serverName, console));
            } catch (UIDetachedException e) {
                return;
            }
        });
    }

    private Component instanceRow(String serverName) {
        Span name = new Span(serverName);
        name.addClassNames(LumoUtility.FontWeight.SEMIBOLD, LumoUtility.FontSize.SMALL);
        Icon openIcon = VaadinIcon.EXTERNAL_LINK.create();
        openIcon.setSize("var(--lumo-icon-size-s)");
        Anchor link = ConsoleLinks.launch(serverName, name, openIcon);
        link.addClassNames(LumoUtility.AlignItems.CENTER, LumoUtility.Gap.XSMALL);
        link.getStyle().set("display", "inline-flex");
        Span state = new Span(CHECKING_LABEL);
        state.addClassNames(LumoUtility.FontSize.XSMALL, LumoUtility.TextColor.SECONDARY);
        this.instanceRows.put(serverName, new InstanceRow(link, state));
        HorizontalLayout row = new HorizontalLayout(link, state);
        row.setAlignItems(FlexComponent.Alignment.CENTER);
        row.setPadding(false);
        row.addClassNames(LumoUtility.Gap.SMALL);
        return row;
    }

    private void showInstanceState(String serverName, ConsoleInfo console) {
        InstanceRow row = this.instanceRows.get(serverName);
        if (row == null) return;
        ConsoleLinks.availability(row.link(), serverName, console);
        row.state().setText(instanceState(console));
    }

    static String subtitle(ConsoleIdentity identity) {
        return identity.target() == null ? SHIPPED_SUBTITLE : SHIPPED_SUBTITLE + " · " + identity.target();
    }

    static String instanceState(ConsoleInfo console) {
        if (!console.available()) {
            String reason = console.reasonText();
            return reason == null ? "unavailable" : reason;
        }
        String running = "running · " + console.url().replaceFirst("^https?://", "");
        return switch (console.access()) {
            case TOKEN -> running + " · token";
            case LEGACY -> running + " · older image";
            case UNKNOWN -> running + " · status unread";
            case OPEN, UNAVAILABLE -> running;
        };
    }

    private Tab createTab(String label, VaadinIcon icon, Class<? extends Component> viewClass) {
        Tab tab = new Tab(icon.create(), new Span(label));
        this.tabs.add(tab);
        this.tabToView.put(tab, viewClass);
        this.viewToTab.put(viewClass, tab);
        return tab;
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        Class<?> navigationTarget = event.getNavigationTarget();
        if (this.identity.shipped() && navigationTarget == ShipyardView.class) {
            event.forwardTo(HomeView.class);
            return;
        }
        if (this.instanceSwitcher != null) {
            ShipyardService shipyardService = this.shipyardServiceProvider.getIfAvailable();
            this.instanceSwitcher.setVisible(shipyardService != null && shipyardService.hasServers());
        }
        Tab tab = this.viewToTab.get(navigationTarget);
        if (tab != null) {
            this.tabs.setSelectedTab(tab);
        } else {
            this.tabs.setSelectedTab(this.viewToTab.get(HomeView.class));
        }
    }
}

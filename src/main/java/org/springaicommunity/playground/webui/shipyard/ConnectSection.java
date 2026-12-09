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
package org.springaicommunity.playground.webui.shipyard;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.component.tabs.TabsVariant;
import com.vaadin.flow.component.textfield.TextArea;
import org.springaicommunity.playground.service.mcp.bundle.BundleArtifactWriter;
import org.springaicommunity.playground.service.mcp.bundle.BundleRegistryService.BundleEntry;
import org.springaicommunity.playground.service.mcp.bundle.ConnectionSnippetService;
import org.springaicommunity.playground.service.mcp.bundle.DeployTarget;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.ConsoleInfo;
import org.springaicommunity.playground.webui.ConsoleLinks;
import org.springaicommunity.playground.webui.VaadinUtils;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class ConnectSection extends Div {

    static final String MASK = "\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022";
    static final String SHOW_LABEL = "Show token";
    static final String HIDE_LABEL = "Hide token";
    static final String COPY_TOKEN_LABEL = "Copy token";
    static final String TOKEN_ROW_LABEL = "Bearer token";

    private final TextArea snippetArea = new TextArea();
    private final Map<Tab, String> snippetByTab = new LinkedHashMap<>();
    private final Optional<String> authToken;
    private final Button revealButton = new Button(SHOW_LABEL, VaadinIcon.EYE.create());
    private final Span tokenValue = monospaceValue(MASK);
    private Tab shownTab;
    private boolean revealed;

    public ConnectSection(BundleEntry entry, DeployTarget target, int hostPort, Optional<String> authToken,
            ConsoleInfo console, ConnectionSnippetService connectionSnippetService, Runnable onAddToThisApp,
            Runnable onTestConnection, Span testResult) {
        this.authToken = authToken.filter(token -> !token.isBlank());
        String url = ConnectionSnippetService.mcpUrl(target, hostPort);

        Span heading = new Span("Connect");
        heading.getStyle().set("font-weight", "600").set("font-size", "var(--lumo-font-size-m)");

        Span endpointLabel = rowLabel("Endpoint");
        Span endpoint = monospaceValue(url);
        Button testButton = new Button("Test connection", e -> onTestConnection.run());
        testButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_SMALL);
        HorizontalLayout endpointRow = new HorizontalLayout(endpointLabel, endpoint, testButton, testResult);
        endpointRow.setAlignItems(HorizontalLayout.Alignment.CENTER);
        endpointRow.getStyle().set("gap", "var(--lumo-space-s)").set("flex-wrap", "wrap");
        HorizontalLayout consoleRow = consoleRow(entry.name(), console);
        HorizontalLayout tokenRow = tokenRow();

        HorizontalLayout oneClick = new HorizontalLayout();
        oneClick.getStyle().set("gap", "var(--lumo-space-s)").set("flex-wrap", "wrap")
                .set("margin", "var(--lumo-space-s) 0");
        Button addHere = new Button("Add to this app", VaadinIcon.BOLT.create(), e -> onAddToThisApp.run());
        addHere.addThemeVariants(ButtonVariant.LUMO_SMALL);
        oneClick.add(addHere);
        for (ConnectionSnippetService.DeepLink link : connectionSnippetService.deepLinksFor(
                entry.manifest(), target, hostPort, authToken)) {
            Anchor anchor = new Anchor();
            anchor.setUnsafeHref(link.url());
            anchor.setText("Install in " + link.client());
            anchor.getElement().getThemeList().add("badge");
            anchor.getStyle().set("padding", "var(--lumo-space-xs) var(--lumo-space-s)")
                    .set("text-decoration", "none");
            oneClick.add(anchor);
        }

        Tabs clientTabs = new Tabs();
        clientTabs.addThemeVariants(TabsVariant.LUMO_SMALL);
        for (ConnectionSnippetService.Snippet snippet : connectionSnippetService.snippetsFor(
                entry.manifest(), target, hostPort, authToken)) {
            Tab tab = new Tab(snippet.label());
            this.snippetByTab.put(tab, snippet.content());
            clientTabs.add(tab);
        }
        clientTabs.addSelectedChangeListener(e -> showSnippet(e.getSelectedTab()));

        this.snippetArea.setReadOnly(true);
        this.snippetArea.setWidthFull();
        this.snippetArea.getStyle().set("font-family", "var(--lumo-font-family-monospace, monospace)");
        Button copyButton = new Button("Copy", VaadinIcon.COPY_O.create(), e -> copySnippet());
        copyButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_SMALL);
        HorizontalLayout snippetHeader = new HorizontalLayout(clientTabs, copyButton);
        snippetHeader.setAlignItems(HorizontalLayout.Alignment.CENTER);
        snippetHeader.setWidthFull();
        snippetHeader.expand(clientTabs);

        String restart = "Restart the client after adding, then look for '" + entry.name() + "' in its MCP list. "
                + "The stdio snippet runs the image " + BundleArtifactWriter.localImage(entry.manifest())
                + " that Run builds on " + (target.isLocal() ? "this machine."
                        : "target '" + target.name() + "'; the client machine needs the same Docker access (docker "
                                + String.join(" ", target.cliArguments()) + ").");
        Span hint = new Span(authToken.isPresent()
                ? "Includes the bearer token this server requires; treat it as a secret. " + restart
                : restart);
        hint.getStyle().set("font-size", "var(--lumo-font-size-xs)")
                .set("color", "var(--lumo-secondary-text-color)").set("display", "block")
                .set("margin-top", "var(--lumo-space-xs)");

        add(heading, endpointRow, consoleRow, tokenRow, oneClick, snippetHeader, this.snippetArea, hint);
        getStyle().set("border", "1px solid var(--lumo-contrast-10pct)")
                .set("border-radius", "var(--lumo-border-radius-l)")
                .set("padding", "var(--lumo-space-m)").set("box-sizing", "border-box");
        this.snippetByTab.keySet().stream().findFirst().ifPresent(this::showSnippet);
    }

    private static Span rowLabel(String text) {
        Span label = new Span(text);
        label.getStyle().set("color", "var(--lumo-secondary-text-color)")
                .set("font-size", "var(--lumo-font-size-s)");
        return label;
    }

    private static Span monospaceValue(String text) {
        Span value = new Span(text);
        value.getStyle().set("font-family", "var(--lumo-font-family-monospace, monospace)")
                .set("font-size", "var(--lumo-font-size-s)")
                .set("background", "var(--lumo-contrast-5pct)")
                .set("padding", "2px var(--lumo-space-xs)")
                .set("border-radius", "var(--lumo-border-radius-s)");
        return value;
    }

    private HorizontalLayout tokenRow() {
        this.revealButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_SMALL);
        this.revealButton.addClickListener(e -> toggleReveal());
        Button copyTokenButton = new Button(COPY_TOKEN_LABEL, VaadinIcon.COPY_O.create(), e -> copyToken());
        copyTokenButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_SMALL);
        this.tokenValue.getStyle().set("word-break", "break-all");
        HorizontalLayout row = new HorizontalLayout(rowLabel(TOKEN_ROW_LABEL), this.tokenValue, this.revealButton,
                copyTokenButton);
        row.setAlignItems(HorizontalLayout.Alignment.CENTER);
        row.getStyle().set("gap", "var(--lumo-space-s)").set("flex-wrap", "wrap");
        row.setVisible(this.authToken.isPresent());
        return row;
    }

    private static HorizontalLayout consoleRow(String serverName, ConsoleInfo console) {
        Span consoleLabel = rowLabel("Console");
        Span consoleUrl = monospaceValue(console.url() == null ? "no HTTP port (stdio only)" : console.url());
        Button openButton = new Button(ConsoleLinks.OPEN_LABEL, VaadinIcon.EXTERNAL_LINK.create());
        openButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_SMALL);
        openButton.setEnabled(console.available());
        Anchor openConsole = ConsoleLinks.launch(serverName, openButton);
        ConsoleLinks.availability(openConsole, serverName, console);
        Span access = new Span(switch (console.access()) {
            case TOKEN -> "screens locked by the bearer token; Open console unlocks them for you";
            case OPEN -> "screens open to anyone who can reach the port";
            case LEGACY, UNKNOWN, UNAVAILABLE -> console.reasonText();
        });
        access.getStyle().set("font-size", "var(--lumo-font-size-xs)")
                .set("color", "var(--lumo-secondary-text-color)");
        HorizontalLayout row = new HorizontalLayout(consoleLabel, consoleUrl, openConsole, access);
        row.setAlignItems(HorizontalLayout.Alignment.CENTER);
        row.getStyle().set("gap", "var(--lumo-space-s)").set("flex-wrap", "wrap");
        return row;
    }

    private void showSnippet(Tab tab) {
        this.shownTab = tab;
        String snippet = this.snippetByTab.getOrDefault(tab, "");
        this.snippetArea.setValue(this.revealed ? snippet : masked(snippet, this.authToken));
    }

    private void toggleReveal() {
        this.revealed = !this.revealed;
        this.revealButton.setText(this.revealed ? HIDE_LABEL : SHOW_LABEL);
        this.revealButton.setIcon((this.revealed ? VaadinIcon.EYE_SLASH : VaadinIcon.EYE).create());
        this.tokenValue.setText(this.revealed ? this.authToken.orElse(MASK) : MASK);
        showSnippet(this.shownTab);
    }

    static String masked(String snippet, Optional<String> authToken) {
        return authToken.map(token -> snippet.replace(token, MASK)).orElse(snippet);
    }

    private void copySnippet() {
        this.snippetArea.getElement().executeJs("navigator.clipboard.writeText($0)",
                this.snippetByTab.getOrDefault(this.shownTab, ""));
        VaadinUtils.showInfoNotification("Copied to clipboard");
    }

    private void copyToken() {
        this.authToken.ifPresent(token -> {
            this.tokenValue.getElement().executeJs("navigator.clipboard.writeText($0)", token);
            VaadinUtils.showInfoNotification("Token copied to clipboard");
        });
    }

}

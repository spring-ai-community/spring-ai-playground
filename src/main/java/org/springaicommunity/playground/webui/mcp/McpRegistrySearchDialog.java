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
package org.springaicommunity.playground.webui.mcp;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.AnchorTarget;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.theme.lumo.LumoUtility;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryClient;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryConnectionPlanner.ConnectionOption;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryConnectionPlanner.Listing;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryException;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryServer;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryService;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryService.RegistryCard;
import org.springaicommunity.playground.webui.VaadinUtils;
import org.springaicommunity.playground.webui.common.ExternalLinks;
import org.springaicommunity.playground.webui.common.Pills;

import java.util.List;
import java.util.function.Consumer;

public class McpRegistrySearchDialog extends Dialog {

    public static final String TITLE = "Find in the MCP Registry";
    public static final String ADD_LABEL = "Add to this app";
    public static final String SEARCH_LABEL = "Search";
    public static final String CATALOG_PILL = "Playground catalog";
    public static final String PUBLISHER_PILL = "Served from the publisher's domain";
    public static final String START_HINT = "Search the registry by server name. A server you add goes to "
            + "Inactive MCP first; open it there to see its risk level before anything connects.";
    public static final String EMPTY_HINT = "No server in the registry matches.";

    static final int MAX_CARD_DESCRIPTION_LENGTH = 220;

    private final McpRegistryService registryService;
    private final Consumer<McpServerInfo> onPick;
    private final TextField queryField = new TextField();
    private final VerticalLayout results = new VerticalLayout();

    public McpRegistrySearchDialog(McpRegistryService registryService, String initialQuery,
            Consumer<McpServerInfo> onPick) {
        this.registryService = registryService;
        this.onPick = onPick;
        getHeader().add(VaadinUtils.buildHeaderHorizontalLayout(TITLE, event -> close()));
        setWidth("min(760px, 92vw)");
        setHeight("min(680px, 88vh)");

        this.queryField.setPlaceholder("Server name, at least " + McpRegistryClient.MINIMUM_QUERY_LENGTH
                + " characters");
        this.queryField.setClearButtonVisible(true);
        this.queryField.setWidthFull();
        this.queryField.addKeyPressListener(Key.ENTER, event -> search());
        Button searchButton = new Button(SEARCH_LABEL, VaadinIcon.SEARCH.create(), event -> search());
        searchButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        HorizontalLayout searchRow = new HorizontalLayout(this.queryField, searchButton);
        searchRow.setWidthFull();
        searchRow.setAlignItems(FlexComponent.Alignment.BASELINE);
        searchRow.setFlexGrow(1, this.queryField);

        this.results.setPadding(false);
        this.results.setSpacing(false);
        this.results.addClassNames(LumoUtility.Gap.SMALL);
        showHint(START_HINT);

        VerticalLayout body = new VerticalLayout(sourceLine(), searchRow, this.results);
        body.setPadding(false);
        body.setSizeFull();
        add(body);

        if (initialQuery != null && !initialQuery.isBlank()) {
            this.queryField.setValue(initialQuery.strip());
            search();
        }
    }

    private Div sourceLine() {
        Div source = new Div();
        source.addClassNames(LumoUtility.FontSize.SMALL, LumoUtility.TextColor.SECONDARY);
        if (this.registryService.official()) {
            Anchor official = new Anchor(ExternalLinks.MCP_REGISTRY, "the Official MCP Registry");
            official.setTarget(AnchorTarget.BLANK);
            official.getElement().setAttribute("rel", "noopener");
            source.add(new Span("Results come from "), official,
                    new Span(". Anyone can publish there: check the publisher and the address."));
        } else {
            source.add(new Span("Results come from the registry set in configuration."));
        }
        return source;
    }

    void search() {
        List<RegistryCard> cards;
        try {
            cards = this.registryService.search(this.queryField.getValue());
        } catch (IllegalArgumentException | McpRegistryException exception) {
            showHint(exception.getMessage());
            return;
        }
        this.results.removeAll();
        if (cards.isEmpty()) {
            showHint(EMPTY_HINT);
            return;
        }
        cards.forEach(card -> this.results.add(cardOf(card)));
    }

    private void showHint(String text) {
        this.results.removeAll();
        Span hint = new Span(text);
        hint.addClassNames(LumoUtility.TextColor.SECONDARY, LumoUtility.FontSize.SMALL);
        this.results.add(hint);
    }

    static String registryLineOf(McpRegistryServer server) {
        String version = server.version() == null ? "" : server.version();
        if (server.displayName().equals(server.name())) return version;
        return (server.name() + " " + version).strip();
    }

    private Div cardOf(RegistryCard card) {
        Span title = new Span(card.server().displayName());
        title.addClassNames(LumoUtility.FontWeight.SEMIBOLD);
        Span registryName = new Span(registryLineOf(card.server()));
        registryName.addClassNames(LumoUtility.FontSize.XSMALL, LumoUtility.TextColor.SECONDARY);
        registryName.getStyle().set("font-family", "var(--lumo-font-family-monospace, monospace)");
        HorizontalLayout heading = new HorizontalLayout(title, registryName);
        heading.setAlignItems(FlexComponent.Alignment.BASELINE);
        heading.addClassNames(LumoUtility.FlexWrap.WRAP, LumoUtility.Gap.SMALL);
        if (card.catalogId().isPresent()) heading.add(Pills.pill(CATALOG_PILL, "badge success"));
        else if (card.servedByPublisher()) heading.add(Pills.pill(PUBLISHER_PILL, "badge contrast"));

        Div cardBody = new Div(heading);
        String description = card.server().description();
        if (!description.isBlank()) {
            Div descriptionLine = new Div(new Span(description.length() > MAX_CARD_DESCRIPTION_LENGTH
                    ? description.substring(0, MAX_CARD_DESCRIPTION_LENGTH) + "..." : description));
            descriptionLine.addClassNames(LumoUtility.FontSize.SMALL);
            cardBody.add(descriptionLine);
        }
        List<ConnectionOption> supported = card.supportedOptions();
        if (supported.isEmpty()) {
            card.options().forEach(option -> cardBody.add(note(labelOf(option) + ": "
                    + option.unsupportedExplanation())));
        } else {
            cardBody.add(addRow(card, supported));
        }
        cardBody.addClassNames(LumoUtility.BorderRadius.MEDIUM, LumoUtility.Width.FULL, LumoUtility.BoxSizing.BORDER);
        cardBody.getStyle().set("border", "1px solid var(--lumo-contrast-10pct)")
                .set("padding", "var(--lumo-space-s) var(--lumo-space-m)");
        return cardBody;
    }

    private HorizontalLayout addRow(RegistryCard card, List<ConnectionOption> supported) {
        Select<ConnectionOption> optionSelect = new Select<>();
        optionSelect.setItems(supported);
        optionSelect.setItemLabelGenerator(McpRegistrySearchDialog::labelOf);
        optionSelect.setValue(supported.getFirst());
        optionSelect.setReadOnly(supported.size() == 1);
        optionSelect.setWidthFull();
        Div needs = note(needsOf(supported.getFirst()));
        optionSelect.addValueChangeListener(event -> needs.setText(needsOf(event.getValue())));
        Button addButton = new Button(ADD_LABEL, VaadinIcon.PLUS.create(), event -> {
            this.onPick.accept(this.registryService.draft(card.server(), optionSelect.getValue()));
            close();
        });
        addButton.addThemeVariants(ButtonVariant.LUMO_SMALL);
        VerticalLayout choice = new VerticalLayout(optionSelect, needs);
        choice.setPadding(false);
        choice.setSpacing(false);
        HorizontalLayout row = new HorizontalLayout(choice, addButton);
        row.setWidthFull();
        row.setAlignItems(FlexComponent.Alignment.START);
        row.setFlexGrow(1, choice);
        return row;
    }

    private static String labelOf(ConnectionOption option) {
        Listing listing = option.listing();
        return listing.type() + " " + listing.identifier()
                + (listing.version() == null ? "" : " " + listing.version());
    }


    private static String needsOf(ConnectionOption option) {
        if (option.environmentNames().isEmpty()) return "";
        return "Needs " + String.join(", ", option.environmentNames()) + (option.environmentNames().size() == 1
                ? ". Set it as an environment variable, or type the value in the form."
                : ". Set them as environment variables, or type the values in the form.");
    }

    private static Div note(String text) {
        Div note = new Div(new Span(text));
        note.addClassNames(LumoUtility.FontSize.XSMALL, LumoUtility.TextColor.SECONDARY);
        return note;
    }
}

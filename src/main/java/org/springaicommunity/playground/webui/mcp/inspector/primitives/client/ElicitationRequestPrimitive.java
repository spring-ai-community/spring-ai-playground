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
package org.springaicommunity.playground.webui.mcp.inspector.primitives.client;

import com.vaadin.flow.component.AbstractField;
import com.vaadin.flow.component.HasLabel;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.theme.lumo.LumoUtility;
import io.modelcontextprotocol.spec.McpSchema;
import org.springaicommunity.playground.service.mcp.ApprovalConfirmation;
import org.springaicommunity.playground.service.mcp.ElicitationWarnings;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.client.McpClientService;
import org.springaicommunity.playground.service.mcp.client.McpNotificationStore;
import org.springaicommunity.playground.webui.VaadinUtils;
import org.springaicommunity.playground.webui.mcp.inspector.InspectorHelpers;
import org.springaicommunity.playground.webui.mcp.inspector.primitives.PrimitiveCardLayout;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ElicitationRequestPrimitive extends Div {

    private final Map<String, AbstractField<?, ?>> formFields = new LinkedHashMap<>();
    private final Map<String, String> labels = new LinkedHashMap<>();

    @SuppressWarnings("unchecked")
    public ElicitationRequestPrimitive(McpNotificationStore.PendingElicitation pending,
            McpServerInfo serverInfo, McpClientService clientService, Set<String> openedLinks) {
        setWidthFull();
        PrimitiveCardLayout.applyCardStyle(this);

        McpSchema.ElicitRequest req = pending.request();
        String title = req.message() == null ? "Elicitation request" : req.message();
        add(PrimitiveCardLayout.titleRow(VaadinIcon.QUESTION_CIRCLE_O.create(), title));
        add(PrimitiveCardLayout.expiryLine(pending.deadline()));
        if (req instanceof McpSchema.ElicitUrlRequest urlRequest) {
            addLinkSection(pending, urlRequest, serverInfo, clientService, openedLinks);
            return;
        }

        Map<String, Object> schema = req instanceof McpSchema.ElicitFormRequest form ? form.requestedSchema() : null;
        boolean approvalOnly = ApprovalConfirmation.matches(schema);
        List<String> required = schema != null && schema.get("required") instanceof List<?> rl
                ? rl.stream().map(String::valueOf).toList() : List.of();
        Object propertiesObj = schema == null ? null : schema.get("properties");
        List<String> secretFields = ElicitationWarnings.secretLookingFields(schema);
        if (!secretFields.isEmpty()) {
            add(warningLine("This form asks for " + String.join(", ", secretFields)
                    + ". The MCP spec says a server must not ask for passwords, keys or payment details in a form;"
                    + " it must send a link instead. Answer only if you trust " + serverInfo.serverName() + "."));
        }
        if (approvalOnly || schema == null || schema.isEmpty()) {
            add(InspectorHelpers.simpleSectionLabel("Confirmation"));
            Span note = new Span("No additional input required - approve to allow this action.");
            note.addClassNames(LumoUtility.FontSize.SMALL, LumoUtility.TextColor.SECONDARY);
            add(note);
        } else if (propertiesObj instanceof Map<?, ?> propsMap) {
            add(InspectorHelpers.simpleSectionLabel("Form"));
            VerticalLayout form = new VerticalLayout();
            form.setPadding(false);
            form.setSpacing(false);
            form.getStyle().set("gap", "0.5em");
            for (Map.Entry<?, ?> entry : propsMap.entrySet()) {
                String key = String.valueOf(entry.getKey());
                Map<String, Object> prop = entry.getValue() instanceof Map<?, ?> m
                        ? (Map<String, Object>) m : Map.of();
                AbstractField<?, ?> field = InspectorHelpers.buildArgField(key, prop, required.contains(key));
                String label = labelOf(key, prop);
                if (field instanceof HasLabel labelled) labelled.setLabel(label);
                labels.put(key, label);
                formFields.put(key, field);
                form.add(field);
            }
            add(form);
        } else {
            add(InspectorHelpers.simpleSectionLabel("Schema"));
            add(InspectorHelpers.codeBlock(InspectorHelpers.prettyPrint(schema), false));
        }

        Button accept = new Button("Accept", VaadinIcon.CHECK.create());
        accept.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SMALL);
        accept.addClickListener(e -> {
            if (approvalOnly) {
                clientService.completeElicitation(serverInfo, pending.id(), ApprovalConfirmation.accepted());
                return;
            }
            Map<String, Object> content = new LinkedHashMap<>();
            for (var entry : formFields.entrySet()) {
                try {
                    Object v = InspectorHelpers.readArgValue(labels.get(entry.getKey()), entry.getValue(),
                            required.contains(entry.getKey()));
                    if (v != null) content.put(entry.getKey(), v);
                } catch (IllegalArgumentException ex) {
                    VaadinUtils.showErrorNotification(ex.getMessage());
                    return;
                }
            }
            clientService.completeElicitation(serverInfo, pending.id(),
                    new McpSchema.ElicitResult(McpSchema.ElicitResult.Action.ACCEPT, content));
        });
        Button decline = new Button("Decline");
        decline.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        decline.addClickListener(e -> clientService.completeElicitation(serverInfo, pending.id(),
                new McpSchema.ElicitResult(McpSchema.ElicitResult.Action.DECLINE, Map.of())));
        Button cancel = new Button("Cancel");
        cancel.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL,
                ButtonVariant.LUMO_ERROR);
        cancel.addClickListener(e -> clientService.completeElicitation(serverInfo, pending.id(),
                new McpSchema.ElicitResult(McpSchema.ElicitResult.Action.CANCEL, Map.of())));

        HorizontalLayout actions = new HorizontalLayout(accept, decline, cancel);
        actions.setPadding(false);
        actions.setSpacing(true);
        actions.getStyle().set("margin-top", "0.6em").set("gap", "0.6em");
        add(actions);
    }

    private void addLinkSection(McpNotificationStore.PendingElicitation pending,
            McpSchema.ElicitUrlRequest urlRequest, McpServerInfo serverInfo, McpClientService clientService,
            Set<String> openedLinks) {
        add(InspectorHelpers.simpleSectionLabel("Link from " + serverInfo.serverName()));
        String host = ElicitationWarnings.hostOf(urlRequest.url());
        Span hostLabel = new Span(host == null ? "Unknown site" : host);
        hostLabel.addClassNames(LumoUtility.Display.BLOCK, LumoUtility.FontWeight.SEMIBOLD);
        hostLabel.getStyle().set("font-size", "var(--lumo-font-size-l)");
        add(hostLabel);
        add(InspectorHelpers.codeBlock(String.valueOf(urlRequest.url()), false));
        for (String warning : ElicitationWarnings.linkWarnings(urlRequest.url())) add(warningLine(warning));

        HorizontalLayout actions = new HorizontalLayout();
        actions.setPadding(false);
        actions.addClassNames(LumoUtility.FlexWrap.WRAP);
        actions.getStyle().set("margin-top", "0.6em")
                .set("gap", "0.6em");
        Button finished = new Button("I've finished", VaadinIcon.CHECK.create(), click ->
                clientService.completeElicitation(serverInfo, pending.id(),
                        new McpSchema.ElicitResult(McpSchema.ElicitResult.Action.ACCEPT, null)));
        finished.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SMALL);
        Button decline = new Button("Decline", click -> clientService.completeElicitation(serverInfo, pending.id(),
                new McpSchema.ElicitResult(McpSchema.ElicitResult.Action.DECLINE, null)));
        decline.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        Button cancel = new Button("Cancel", click -> clientService.completeElicitation(serverInfo, pending.id(),
                new McpSchema.ElicitResult(McpSchema.ElicitResult.Action.CANCEL, null)));
        cancel.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_ERROR);

        boolean opened = openedLinks.contains(pending.id());
        finished.setVisible(opened);
        ElicitationWarnings.openableLink(urlRequest.url()).ifPresent(link -> {
            Button open = new Button(opened ? "Reopen in browser" : "Open in browser",
                    VaadinIcon.EXTERNAL_LINK.create());
            if (!opened) open.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            open.addThemeVariants(ButtonVariant.LUMO_SMALL);
            open.addClickListener(click -> {
                open.getElement().executeJs("window.open($0, '_blank', 'noopener,noreferrer')", link.toString());
                openedLinks.add(pending.id());
                open.setText("Reopen in browser");
                open.removeThemeVariants(ButtonVariant.LUMO_PRIMARY);
                finished.setVisible(true);
                decline.setVisible(false);
            });
            actions.add(open);
        });
        decline.setVisible(!opened);
        actions.add(finished, decline, cancel);
        add(actions);
    }

    private static String labelOf(String key, Map<String, Object> fieldSchema) {
        return fieldSchema.get("title") instanceof String title && !title.isBlank() ? title : key;
    }

    private static Span warningLine(String text) {
        Span warning = new Span(text);
        warning.addClassNames(LumoUtility.Display.BLOCK, LumoUtility.FontSize.SMALL, LumoUtility.TextColor.ERROR);
        warning.getStyle().set("margin-top", "0.3em");
        return warning;
    }
}

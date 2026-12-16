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

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.shared.Tooltip;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.theme.lumo.LumoUtility;
import io.modelcontextprotocol.spec.McpSchema;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.client.McpClientService;
import org.springaicommunity.playground.service.mcp.risk.McpComposition;
import org.springaicommunity.playground.service.mcp.risk.McpCompositionService;
import org.springaicommunity.playground.service.mcp.risk.McpExposedToolService;
import org.springaicommunity.playground.service.mcp.risk.McpToolRiskEvaluator;
import org.springaicommunity.playground.service.mcp.risk.McpToolRiskComposer;
import org.springaicommunity.playground.service.tool.ToolManifest.Sandbox.RiskLevel;
import org.springaicommunity.playground.service.tool.ToolSpecService;
import org.springaicommunity.playground.service.tool.ToolSpecService.ExposureMode;
import org.springaicommunity.playground.webui.UsageEventTracker;
import org.springaicommunity.playground.webui.VaadinUtils;
import org.springaicommunity.playground.webui.common.UiPalette;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public class McpExposedToolsPanel {

    static final String SERVER_NOT_ANSWERING = "This server is not answering right now. Tools already exposed "
            + "stay selected; expand it again once the server is back.";

    private final McpExposedToolService exposedToolService;
    private final McpCompositionService compositionService;
    private final McpClientService clientService;
    private final McpToolRiskEvaluator riskEvaluator;
    private final ToolSpecService toolSpecService;
    private final UsageEventTracker usageEventTracker;

    private final Map<String, McpComposition.Member> selected = new LinkedHashMap<>();
    private final Map<String, Checkbox> hitlChecks = new LinkedHashMap<>();
    private final Map<String, Checkbox> acceptChecks = new LinkedHashMap<>();
    private final List<Runnable> rowRefreshers = new ArrayList<>();
    private Consumer<String> applyListener = summary -> { };
    private ExposureState appliedState;
    private Select<ExposureMode> modeField;
    private Select<RiskLevel> capField;
    private Checkbox hitlAllField;
    private boolean cascadingHitl;
    private VerticalLayout exposedArea;

    public McpExposedToolsPanel(McpExposedToolService exposedToolService, McpCompositionService compositionService,
            McpClientService clientService, McpToolRiskEvaluator riskEvaluator, ToolSpecService toolSpecService,
            UsageEventTracker usageEventTracker) {
        this.exposedToolService = exposedToolService;
        this.compositionService = compositionService;
        this.clientService = clientService;
        this.riskEvaluator = riskEvaluator;
        this.toolSpecService = toolSpecService;
        this.usageEventTracker = usageEventTracker;
    }

    public Component build() {
        this.selected.clear();
        this.hitlChecks.clear();
        this.acceptChecks.clear();
        this.rowRefreshers.clear();
        Optional<McpComposition> existing = this.compositionService.getExposed();
        existing.ifPresent(composition -> composition.members().forEach(member ->
                this.selected.put(key(member.serverId(), member.toolName()), member)));
        RiskLevel cap = existing.map(McpComposition::maxRiskLevel).orElse(RiskLevel.L3);

        Span intro = new Span("Pick what the built-in MCP server exposes; compose external tools below.");
        intro.addClassNames(LumoUtility.TextColor.SECONDARY, LumoUtility.FontSize.SMALL);

        this.exposedArea = new VerticalLayout();
        this.exposedArea.setPadding(false);
        this.exposedArea.setSpacing(false);

        this.modeField = new Select<>();
        this.modeField.setLabel("What the built-in server exposes");
        this.modeField.setItems(ExposureMode.BUILTIN_ONLY, ExposureMode.COMPOSED_ONLY, ExposureMode.BOTH);
        this.modeField.setItemLabelGenerator(McpExposedToolsPanel::modeLabel);
        this.modeField.setValue(this.toolSpecService.exposureMode());
        this.modeField.setHelperText("Built-in = your default + custom tools. Composed = the external tools below.");
        this.modeField.setWidthFull();

        this.capField = new Select<>();
        this.capField.setLabel("Max risk to expose (tools above this can't be selected)");
        this.capField.setItems(RiskLevel.L1, RiskLevel.L2, RiskLevel.L3, RiskLevel.L4, RiskLevel.L5);
        this.capField.setValue(cap);
        this.capField.setWidthFull();
        this.capField.addValueChangeListener(event -> {
            this.rowRefreshers.forEach(Runnable::run);
            refreshExposedArea();
        });

        Checkbox hitlAll = new Checkbox("Mark all selected tools for human review (HITL, −1 risk band)");
        hitlAll.setValue(existing.map(McpExposedToolsPanel::everyMemberHitl).orElse(false));
        hitlAll.setTooltipText("Ticks HITL on every selected tool now and on every tool you select while this stays "
                + "ticked. Unticking HITL on one tool turns this off again.");
        hitlAll.addValueChangeListener(event -> {
            if (this.cascadingHitl) return;
            applyHitlToAllSelected(Boolean.TRUE.equals(event.getValue()));
        });
        this.hitlAllField = hitlAll;
        this.appliedState = requestedState();

        boolean managed = this.compositionService.exposedManagedByConfiguration();
        VerticalLayout root = new VerticalLayout(intro);
        if (managed) {
            Span notice = new Span("Composed tools are set by configuration ("
                    + McpExposedToolService.COMPOSED_TOOLS_PROPERTY
                    + "); edit the configuration and restart to change them.");
            notice.getStyle().set("color", "var(--lumo-secondary-text-color)")
                    .set("font-size", "var(--lumo-font-size-s)");
            root.add(notice);
            this.capField.setReadOnly(true);
            hitlAll.setEnabled(false);
        }
        root.add(this.exposedArea, this.modeField, this.capField, hitlAll);
        root.setPadding(false);
        root.setSpacing(true);
        refreshExposedArea();

        List<McpServerInfo> active = activeServers();
        if (active.isEmpty()) {
            Span empty = new Span("No connected external MCP servers. Connect a server from the Active MCP list first.");
            empty.addClassNames(LumoUtility.TextColor.SECONDARY);
            root.add(empty);
            return root;
        }

        root.add(sectionLabel("Connected MCP servers"));
        for (McpServerInfo server : active) {
            Details accordion = buildServerAccordion(server);
            accordion.setEnabled(!managed);
            root.add(accordion);
        }
        return root;
    }

    public McpExposedToolsPanel onApplied(Consumer<String> listener) {
        this.applyListener = listener;
        return this;
    }

    public boolean apply() {
        if (this.modeField == null) {
            return true;
        }
        ExposureMode mode = this.modeField.getValue();
        Set<String> acknowledged = acknowledgedChangeKeys();
        ExposureState requested = requestedState();
        boolean changed = !requested.equals(this.appliedState) || !acknowledged.isEmpty();
        if (!changed) {
            return true;
        }
        try {
            this.exposedToolService.apply(new McpExposedToolService.ExposureRequest(mode,
                    new ArrayList<>(this.selected.values()), this.capField.getValue(), acknowledged));
        } catch (IllegalArgumentException | IllegalStateException e) {
            VaadinUtils.showErrorNotification(e.getMessage());
            return false;
        }
        String composed = mode.includesComposed()
                ? this.selected.size() + " composed tool(s) exposed" : "composed tools off";
        this.appliedState = requested;
        this.applyListener.accept("Built-in server exposure " + mode.name() + ", " + composed + ", max risk "
                + this.capField.getValue().name()
                + (acknowledged.isEmpty() ? "" : ", accepted " + acknowledged.size() + " changed definition(s)")
                + ".");
        Notification.show("Built-in server exposure: " + modeLabel(mode) + " - " + composed, 3000,
                Notification.Position.BOTTOM_END);
        List<String> withheld = withheldAliases();
        if (mode.includesComposed() && !withheld.isEmpty()) {
            Notification notice = Notification.show(withheld.size() + " composed tool(s) stay withheld from the "
                    + "built-in server until you accept the new definition: " + String.join(", ", withheld),
                    8000, Notification.Position.BOTTOM_END);
            notice.addThemeVariants(NotificationVariant.LUMO_WARNING);
        }
        this.usageEventTracker.track(UI.getCurrent(), "mcp_tools_exposed", Map.of(
                "mode", mode.name(),
                "builtin_count", this.toolSpecService.getMcpToolList().size(),
                "composed_count", this.selected.size(),
                "max_risk", this.capField.getValue().name()));
        return true;
    }

    private ExposureState requestedState() {
        List<McpComposition.Member> members = this.selected.values().stream()
                .map(member -> new McpComposition.Member(member.serverId(), member.toolName(), member.exposedAlias(),
                        member.descriptionOverride(), member.hitl(), ""))
                .toList();
        return new ExposureState(this.modeField.getValue(), this.capField.getValue(), members);
    }

    private record ExposureState(ExposureMode mode, RiskLevel cap, List<McpComposition.Member> members) {
    }

    private static boolean everyMemberHitl(McpComposition composition) {
        return !composition.members().isEmpty()
                && composition.members().stream().allMatch(McpComposition.Member::hitl);
    }

    private Set<String> acknowledgedChangeKeys() {
        return this.acceptChecks.entrySet().stream()
                .filter(entry -> this.selected.containsKey(entry.getKey()))
                .filter(entry -> Boolean.TRUE.equals(entry.getValue().getValue()))
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());
    }

    private boolean awaitsAcceptance(McpComposition.Member member) {
        String rowKey = key(member.serverId(), member.toolName());
        if (!this.exposedToolService.awaitsRereview(member.serverId(), member.toolName())) return false;
        Checkbox accept = this.acceptChecks.get(rowKey);
        return accept == null || !Boolean.TRUE.equals(accept.getValue());
    }

    private List<String> withheldAliases() {
        return this.selected.values().stream()
                .filter(this::awaitsAcceptance)
                .map(McpComposition.Member::exposedAlias)
                .toList();
    }

    private static String modeLabel(ExposureMode mode) {
        return switch (mode) {
            case BUILTIN_ONLY -> "Built-in tools only";
            case COMPOSED_ONLY -> "Composed tools only";
            case BOTH -> "Both built-in and composed";
        };
    }

    private Details buildServerAccordion(McpServerInfo server) {
        McpToolRiskEvaluator.ServerRiskView serverRisk = this.riskEvaluator.evaluateServer(server);

        Span name = new Span(server.serverName());
        name.getStyle().set("font-weight", "600");
        String transport = server.mcpTransportType() == null ? "" : server.mcpTransportType().name();
        Span info = new Span(transport + " · " + exposedCountFor(server) + " exposed");
        info.addClassNames(LumoUtility.TextColor.SECONDARY, LumoUtility.FontSize.SMALL);
        HorizontalLayout summary = new HorizontalLayout(name,
                new McpRiskChip(serverRisk.level(), serverRisk.floorTrigger(), "Server"), info);
        summary.setAlignItems(FlexComponent.Alignment.CENTER);

        Details details = new Details();
        details.setSummary(summary);
        details.setOpened(false);
        details.setWidthFull();
        boolean[] built = {false};
        details.addOpenedChangeListener(event -> {
            if (!event.isOpened() || built[0]) return;
            details.removeAll();
            List<McpSchema.Tool> tools;
            try {
                tools = this.clientService.getToolListAsOpt(server).orElseGet(List::of);
            } catch (RuntimeException e) {
                details.add(new Span(SERVER_NOT_ANSWERING));
                return;
            }
            built[0] = true;
            Runnable refreshSummary = () -> info.setText(transport + " · " + tools.size() + " tools · "
                    + exposedCountFor(server) + " exposed");
            refreshSummary.run();
            details.add(buildServerContent(server, tools, refreshSummary));
        });
        return details;
    }

    private Component buildServerContent(McpServerInfo server, List<McpSchema.Tool> tools,
            Runnable refreshServerSummary) {
        VerticalLayout content = new VerticalLayout();
        content.setPadding(false);
        content.setSpacing(false);
        if (tools.isEmpty()) {
            content.add(new Span("This server exposes no tools."));
            return content;
        }
        Span count = new Span();
        List<Checkbox> rowChecks = new ArrayList<>();
        Checkbox selectAll = new Checkbox("Select all");
        selectAll.addValueChangeListener(event -> {
            boolean value = Boolean.TRUE.equals(event.getValue());
            rowChecks.forEach(check -> {
                if (check.isEnabled()) check.setValue(value);
            });
        });
        HorizontalLayout head = new HorizontalLayout(selectAll, count);
        head.setAlignItems(FlexComponent.Alignment.CENTER);
        content.add(head);

        for (McpSchema.Tool tool : tools) {
            if (tool.name() == null || tool.name().isBlank()) continue;
            content.add(buildToolRow(server, tool, count, rowChecks, tools.size(), refreshServerSummary));
        }
        updateServerCount(count, server, tools.size());
        return content;
    }

    private Component buildToolRow(McpServerInfo server, McpSchema.Tool tool, Span count, List<Checkbox> rowChecks,
            int toolTotal, Runnable refreshServerSummary) {
        String rowKey = key(server.serverName(), tool.name());
        String originalDescription = tool.description() == null ? "" : tool.description();
        McpToolRiskEvaluator.ToolRiskView risk = this.riskEvaluator.evaluateTool(server, tool);
        RiskLevel baseLevel = risk.inherentLevel();
        McpComposition.Member existing = this.selected.get(rowKey);
        boolean definitionChanged = this.exposedToolService.awaitsRereview(server.serverName(), tool.name());

        Checkbox check = new Checkbox(existing != null);
        rowChecks.add(check);
        Span name = new Span(tool.name());
        name.getStyle().set("font-weight", "500").set("cursor", "pointer");
        if (!originalDescription.isBlank()) {
            Tooltip.forComponent(name).withText(originalDescription);
        }
        Icon caret = VaadinIcon.ANGLE_RIGHT.create();
        caret.setVisible(false);
        caret.addClassNames(LumoUtility.TextColor.SECONDARY);
        caret.getStyle().set("cursor", "pointer")
                .set("transition", "transform 150ms ease-out")
                .set("width", "0.9em")
                .set("height", "0.9em");
        Checkbox hitl = new Checkbox("HITL");
        hitl.setValue(existing != null && existing.hitl());
        this.hitlChecks.put(rowKey, hitl);
        hitl.setTooltipText("Marks this tool for human review and lowers its displayed risk by one band. "
                + "Pauses the call for approval at runtime (chat approval dialog, or MCP elicitation for "
                + "external clients), and does not let the tool exceed the risk cap.");
        Checkbox accept = new Checkbox("Accept new definition");
        accept.setVisible(definitionChanged);
        accept.setTooltipText("The description or input schema of this tool changed upstream since you approved "
                + "it, so the built-in server withholds it. Tick to approve the definition shown here; Apply "
                + "publishes it again.");
        if (definitionChanged) this.acceptChecks.put(rowKey, accept);
        Div chipHolder = new Div();
        chipHolder.addClassNames(LumoUtility.AlignItems.CENTER);
        chipHolder.getStyle().set("display", "inline-flex")
                .set("gap", "0.3em");

        TextField alias = new TextField("Exposed name");
        alias.setValue(existing != null ? existing.exposedAlias()
                : McpComposition.Member.defaultAlias(server.serverName(), tool.name()));
        alias.setWidthFull();
        TextArea description = new TextArea("Description");
        description.setValue(existing != null && existing.descriptionOverride() != null
                ? existing.descriptionOverride() : originalDescription);
        description.setWidthFull();
        description.setMaxHeight("90px");
        VerticalLayout editor = new VerticalLayout(alias, description);
        editor.setPadding(false);
        editor.setSpacing(false);
        editor.getStyle().set("margin", "0 0 0.5em 2.2em");

        boolean[] expanded = {false};
        Runnable updateExpansion = () -> {
            boolean active = Boolean.TRUE.equals(check.getValue()) && check.isEnabled();
            caret.setVisible(active);
            caret.getStyle().set("transform", expanded[0] ? "rotate(90deg)" : "none");
            editor.setVisible(active && expanded[0]);
        };
        Runnable toggleExpand = () -> {
            if (!Boolean.TRUE.equals(check.getValue())) return;
            expanded[0] = !expanded[0];
            updateExpansion.run();
        };
        name.getElement().addEventListener("click", event -> toggleExpand.run());
        caret.getElement().addEventListener("click", event -> toggleExpand.run());

        Runnable rebuildMember = () -> {
            if (Boolean.TRUE.equals(check.getValue())) {
                this.selected.put(rowKey, memberOf(server, tool, alias.getValue(), description.getValue(),
                        originalDescription, hitl.getValue()));
            } else {
                this.selected.remove(rowKey);
            }
        };
        Runnable refreshRow = () -> {
            RiskLevel effective = McpToolRiskComposer.applyHitlMitigation(baseLevel, hitl.getValue());
            // base risk, not hitl-lowered: hitl has no runtime gate so it must not lift the cap
            boolean overCap = baseLevel.ordinal() > this.capField.getValue().ordinal();
            chipHolder.removeAll();
            chipHolder.add(new McpRiskChip(effective, risk.floorTrigger()));
            if (Boolean.TRUE.equals(hitl.getValue())) {
                Span badge = new Span("HITL −1");
                badge.getStyle().set("font-size", "var(--lumo-font-size-xs)")
                        .set("color", "var(--lumo-success-text-color)");
                chipHolder.add(badge);
            }
            if (definitionChanged) chipHolder.add(definitionChangedBadge());
            if (overCap && Boolean.TRUE.equals(check.getValue())) check.setValue(false);
            check.setEnabled(!overCap);
            alias.setEnabled(!overCap);
            description.setEnabled(!overCap);
            updateExpansion.run();
        };

        check.addValueChangeListener(event -> {
            if (Boolean.TRUE.equals(event.getValue())) {
                expanded[0] = true;
                if (Boolean.TRUE.equals(this.hitlAllField.getValue())) hitl.setValue(true);
            }
            rebuildMember.run();
            updateExpansion.run();
            updateServerCount(count, server, toolTotal);
            refreshServerSummary.run();
            refreshExposedArea();
        });
        hitl.addValueChangeListener(event -> {
            refreshRow.run();
            rebuildMember.run();
            if (!Boolean.TRUE.equals(event.getValue())) clearHitlAllAfterRowOptOut();
            refreshExposedArea();
        });
        accept.addValueChangeListener(event -> refreshExposedArea());
        alias.addValueChangeListener(event -> {
            rebuildMember.run();
            refreshExposedArea();
        });
        description.addValueChangeListener(event -> {
            rebuildMember.run();
            refreshExposedArea();
        });

        refreshRow.run();
        this.rowRefreshers.add(refreshRow);
        HorizontalLayout top = new HorizontalLayout(check, caret, name, chipHolder, hitl, accept);
        top.setAlignItems(FlexComponent.Alignment.CENTER);
        VerticalLayout row = new VerticalLayout(top, editor);
        row.setPadding(false);
        row.setSpacing(false);
        return row;
    }

    private McpComposition.Member memberOf(McpServerInfo server, McpSchema.Tool tool, String aliasValue,
            String descriptionValue, String originalDescription, boolean hitl) {
        return McpComposition.Member.of(server.serverName(), tool.name(), aliasValue, descriptionValue,
                originalDescription, hitl);
    }

    private void applyHitlToAllSelected(boolean hitl) {
        this.cascadingHitl = true;
        try {
            for (String rowKey : new ArrayList<>(this.selected.keySet())) {
                Checkbox rowCheck = this.hitlChecks.get(rowKey);
                if (rowCheck != null) {
                    rowCheck.setValue(hitl);
                    continue;
                }
                McpComposition.Member member = this.selected.get(rowKey);
                this.selected.put(rowKey, new McpComposition.Member(member.serverId(), member.toolName(),
                        member.exposedAlias(), member.descriptionOverride(), hitl, member.contentHash()));
            }
        } finally {
            this.cascadingHitl = false;
        }
        refreshExposedArea();
    }

    private void clearHitlAllAfterRowOptOut() {
        if (this.cascadingHitl || !Boolean.TRUE.equals(this.hitlAllField.getValue())) return;
        this.cascadingHitl = true;
        try {
            this.hitlAllField.setValue(false);
        } finally {
            this.cascadingHitl = false;
        }
    }

    private static Span definitionChangedBadge() {
        Span badge = new Span("Definition changed");
        badge.setTitle("Withheld from the built-in server until you accept the new definition");
        badge.addClassNames(LumoUtility.FontWeight.SEMIBOLD);
        badge.getStyle().set("font-size", "var(--lumo-font-size-xs)")
                .set("color", "var(--lumo-warning-text-color)");
        return badge;
    }

    private void updateServerCount(Span count, McpServerInfo server, int toolTotal) {
        long selectedHere = this.selected.keySet().stream()
                .filter(k -> k.startsWith(server.serverName() + "::")).count();
        count.setText(selectedHere + " / " + toolTotal + " selected");
        count.addClassNames(LumoUtility.TextColor.SECONDARY, LumoUtility.FontSize.SMALL);
    }

    private void refreshExposedArea() {
        if (this.exposedArea == null) return;
        this.exposedArea.removeAll();
        Div box = new Div();
        box.addClassNames(LumoUtility.Display.FLEX,
                LumoUtility.FlexWrap.WRAP,
                LumoUtility.AlignItems.CENTER,
                LumoUtility.BorderRadius.MEDIUM,
                LumoUtility.Width.FULL,
                LumoUtility.BoxSizing.BORDER);
        box.getStyle().set("gap", "5px")
                .set("padding", "var(--lumo-space-s) var(--lumo-space-m)")
                .set("background", "var(--lumo-shade-5pct)")
                .set("line-height", "1.9");
        Span label = new Span("COMPOSED TOOLS");
        label.addClassNames(LumoUtility.TextTransform.UPPERCASE);
        label.getStyle().set("font-size", "var(--lumo-font-size-xxs)")
                .set("color", "var(--lumo-secondary-text-color)")
                .set("letter-spacing", "0.08em")
                .set("margin-right", "var(--lumo-space-s)");
        Span summary = new Span(this.selected.isEmpty() ? "none" : this.selected.size() + " exposed");
        summary.addClassNames(LumoUtility.FontSize.SMALL);
        summary.getStyle().set("font-weight", "var(--lumo-font-weight-semibold)")
                .set("margin-right", "var(--lumo-space-s)");
        box.add(label, summary);
        for (McpComposition.Member member : this.selected.values()) {
            Span chip = new Span(member.exposedAlias() + (member.hitl() ? " · HITL" : "")
                    + (awaitsAcceptance(member) ? " · changed" : ""));
            chip.getStyle().set("display", "inline-block").set("padding", "2px 9px")
                    .set("background", UiPalette.TOOL_CHIP_BACKGROUND).set("color", "var(--lumo-primary-color)")
                    .set("border-radius", "999px")
                    .set("font-family", "'SF Mono', 'Monaco', 'Cascadia Code', 'Consolas', monospace")
                    .set("font-size", "var(--lumo-font-size-xxs)").set("line-height", "1.4");
            box.add(chip);
        }
        this.exposedArea.add(box);
        List<String> withheld = withheldAliases();
        if (withheld.isEmpty()) return;
        Span notice = new Span(withheld.size() + " tool(s) withheld: the definition changed upstream since you "
                + "approved it. Expand the server, check the description, then tick Accept new definition.");
        notice.addClassNames(LumoUtility.Margin.Top.XSMALL);
        notice.getStyle().set("color", "var(--lumo-warning-text-color)")
                .set("font-size", "var(--lumo-font-size-s)");
        this.exposedArea.add(notice);
    }

    private long exposedCountFor(McpServerInfo server) {
        return this.selected.keySet().stream().filter(k -> k.startsWith(server.serverName() + "::")).count();
    }

    private List<McpServerInfo> activeServers() {
        return this.exposedToolService.composableServers();
    }

    static Span sectionLabel(String text) {
        Span label = new Span(text);
        label.addClassNames(LumoUtility.FontWeight.SEMIBOLD);
        label.getStyle().set("font-size", "var(--lumo-font-size-s)")
                .set("color", "var(--lumo-secondary-text-color)")
                .set("margin-top", "0.5em");
        return label;
    }

    private static String key(String serverId, String toolName) {
        return serverId + "::" + toolName;
    }
}

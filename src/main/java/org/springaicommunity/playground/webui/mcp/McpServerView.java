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

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Hr;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import com.vaadin.flow.spring.annotation.SpringComponent;
import com.vaadin.flow.spring.annotation.UIScope;
import com.vaadin.flow.theme.lumo.LumoUtility;
import org.springaicommunity.playground.service.console.ConsoleIdentity;
import org.springaicommunity.playground.service.analytics.UsageAnalyticsService;
import org.springaicommunity.playground.service.management.ApprovalLevel;
import org.springaicommunity.playground.service.management.ManagementAuditLog;
import org.springaicommunity.playground.service.management.ManagementToolRegistrar;
import org.springaicommunity.playground.service.mcp.McpRegistrationService;
import org.springaicommunity.playground.service.mcp.McpServerAuthTokenService;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.McpServerInfoService;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService;
import org.springaicommunity.playground.service.mcp.catalog.McpCatalogService;
import org.springaicommunity.playground.service.mcp.catalog.McpCategoryService;
import org.springaicommunity.playground.service.mcp.catalog.McpTagSuggestionService;
import org.springaicommunity.playground.service.mcp.client.McpClientService;
import org.springaicommunity.playground.service.mcp.connect.AddToAiService;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryPickService;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryService;
import org.springaicommunity.playground.service.mcp.risk.McpCompositionService;
import org.springaicommunity.playground.service.mcp.risk.McpExposedToolService;
import org.springaicommunity.playground.service.mcp.risk.McpRegistrationRiskPreview;
import org.springaicommunity.playground.service.mcp.risk.McpToolRiskEvaluator;
import org.springaicommunity.playground.service.tool.ToolSpecService;
import org.springaicommunity.playground.webui.PersistentUiDataStorage;
import org.springaicommunity.playground.webui.SpringAiPlaygroundAppLayout;
import org.springaicommunity.playground.webui.UsageEventTracker;
import org.springaicommunity.playground.webui.VaadinUtils;
import org.springaicommunity.playground.webui.common.AddToAiButton;
import org.springaicommunity.playground.webui.common.ContentWorkspaceView;
import org.springaicommunity.playground.webui.common.WorkspaceSettingsDrawer;
import org.springaicommunity.playground.webui.shipyard.ShipyardView;

import java.beans.PropertyChangeSupport;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

import static org.springaicommunity.playground.webui.VaadinUtils.styledButton;

@SpringComponent
@UIScope
@AnonymousAllowed
@PageTitle("MCP Server")
@Route(value = "mcp-server", layout = SpringAiPlaygroundAppLayout.class)
public class McpServerView extends ContentWorkspaceView {

    public static final String MCP_CONNECTION_SELECT_EVENT = "MCP_CONNECTION_SELECT_EVENT";
    public static final String MCP_CONNECTION_CHANGE_EVENT = "MCP_CONNECTION_CHANGE_EVENT";
    public static final String MCP_CONNECTION_DELETE_EVENT = "MCP_CONNECTION_DELETE_EVENT";
    public static final String MCP_CONNECTION_RECONNECT_EVENT = "MCP_CONNECTION_RECONNECT_EVENT";
    public static final String MCP_CONNECTION_OAUTH_CLIENT_EVENT = "MCP_CONNECTION_OAUTH_CLIENT_EVENT";
    public static final String MCP_CONNECTION_REGISTRY_REMOVE_EVENT = "MCP_CONNECTION_REGISTRY_REMOVE_EVENT";

    private final McpServerInfoService mcpServerInfoService;
    private final McpClientService mcpClientService;
    private final McpCategoryService mcpCategoryService;
    private final McpTagSuggestionService mcpTagSuggestionService;
    private final McpToolRiskEvaluator mcpToolRiskEvaluator;
    private final McpRegistrationRiskPreview mcpRegistrationRiskPreview;
    private final McpRegistrationService mcpRegistrationService;
    private final McpExposedToolService mcpExposedToolService;
    private final McpCompositionService mcpCompositionService;
    private final ToolSpecService toolSpecService;
    private final ShipyardService shipyardService;
    private final ManagementToolRegistrar managementRegistrar;
    private final UsageAnalyticsService usageAnalyticsService;
    private final UsageEventTracker usageEventTracker;
    private final McpServerConnectionView mcpServerConnectionView;
    private final PropertyChangeSupport mcpServerInfoChangeSupport;
    private McpContentView mcpContentView;
    private McpServerInfo selectedServerInfo;

    public McpServerView(PersistentUiDataStorage persistentUiDataStorage, McpServerInfoService mcpServerInfoService,
            McpClientService mcpClientService, McpCategoryService mcpCategoryService,
            McpCatalogService mcpCatalogService, McpTagSuggestionService mcpTagSuggestionService,
            McpToolRiskEvaluator mcpToolRiskEvaluator, McpRegistrationRiskPreview mcpRegistrationRiskPreview,
            McpExposedToolService mcpExposedToolService, McpCompositionService mcpCompositionService,
            ToolSpecService toolSpecService, UsageAnalyticsService usageAnalyticsService,
            UsageEventTracker usageEventTracker, McpServerAuthTokenService mcpServerAuthTokenService,
            ShipyardService shipyardService, ManagementToolRegistrar managementRegistrar,
            McpRegistrationService mcpRegistrationService, ConsoleIdentity consoleIdentity,
            AddToAiService addToAiService, McpRegistryService mcpRegistryService,
            McpRegistryPickService mcpRegistryPickService, ManagementAuditLog managementAuditLog) {
        this.shipyardService = shipyardService;
        this.mcpRegistrationService = mcpRegistrationService;
        this.managementRegistrar = managementRegistrar;
        this.mcpServerInfoService = mcpServerInfoService;
        this.mcpClientService = mcpClientService;
        this.mcpCategoryService = mcpCategoryService;
        this.mcpTagSuggestionService = mcpTagSuggestionService;
        this.mcpToolRiskEvaluator = mcpToolRiskEvaluator;
        this.mcpRegistrationRiskPreview = mcpRegistrationRiskPreview;
        this.mcpExposedToolService = mcpExposedToolService;
        this.mcpCompositionService = mcpCompositionService;
        this.toolSpecService = toolSpecService;
        this.usageAnalyticsService = usageAnalyticsService;
        this.usageEventTracker = usageEventTracker;
        this.mcpServerInfoChangeSupport = new PropertyChangeSupport(this);

        this.mcpServerConnectionView =
                new McpServerConnectionView(persistentUiDataStorage, mcpServerInfoService,
                        mcpClientService, mcpCategoryService, mcpCatalogService, mcpRegistryService,
                        mcpRegistryPickService, mcpServerInfoChangeSupport);

        this.mcpServerInfoChangeSupport.addPropertyChangeListener(event -> {
            if (Objects.isNull(event.getNewValue()))
                return;
            McpServerInfo newMcpServerInfo = (McpServerInfo) event.getNewValue();
            switch (event.getPropertyName()) {
                case MCP_CONNECTION_SELECT_EVENT -> this.selectMcpServerInfo(newMcpServerInfo);
                case MCP_CONNECTION_CHANGE_EVENT -> {
                    if (this.mcpServerConnectionView.isRegistryPick(this.selectedServerInfo)) {
                        mcpRegistryPickService.remove(this.selectedServerInfo.serverName());
                    }
                    managementAuditLog.recordPersonChange("app:mcp.save", ApprovalLevel.WRITE,
                            savedSummary(newMcpServerInfo));
                    this.mcpServerConnectionView.updateMcpConnections();
                    this.mcpServerConnectionView.selectMcpConnectionContent(newMcpServerInfo);
                    notifySaved(newMcpServerInfo);
                    this.usageEventTracker.track(UI.getCurrent(), "mcp_server_added",
                            this.usageAnalyticsService.mcpServerAddedParams(newMcpServerInfo));
                }
                case MCP_CONNECTION_DELETE_EVENT -> {
                    managementAuditLog.recordPersonChange("app:mcp.delete", ApprovalLevel.DESTRUCTIVE,
                            "Deleted MCP server '" + newMcpServerInfo.serverName() + "'.");
                    this.mcpServerConnectionView.updateMcpConnections();
                    addNewMcpServerDetails();
                }
                case MCP_CONNECTION_REGISTRY_REMOVE_EVENT -> {
                    this.mcpServerConnectionView.updateMcpConnections();
                    addNewMcpServerDetails();
                }
                case MCP_CONNECTION_RECONNECT_EVENT -> {
                    this.mcpServerConnectionView.updateMcpConnections();
                    this.mcpServerConnectionView.selectMcpConnectionContent(newMcpServerInfo);
                }
                case MCP_CONNECTION_OAUTH_CLIENT_EVENT -> {
                    managementAuditLog.recordPersonChange("app:mcp.oauth_client", ApprovalLevel.WRITE,
                            "Registered a new OAuth client for MCP server '" + newMcpServerInfo.serverName() + "'.");
                    this.mcpServerConnectionView.updateMcpConnections();
                    this.mcpServerConnectionView.selectMcpConnectionContent(newMcpServerInfo);
                }
            }
        });

        configureSidebar(this.mcpServerConnectionView, "MCP Connections");
        setSidebarSplitterPosition(20);

        Button newMcpConnectionButton = styledButton("Add Custom Server", VaadinIcon.CONNECT.create(),
                event -> addNewMcpServerDetails());
        addHeaderAction(newMcpConnectionButton);

        Button shipServerButton = styledButton("Ship MCP Server", VaadinIcon.ANCHOR.create(),
                event -> ShipyardView.requestShipFlowWith(this.shipyardService.requestFromCurrentExposure()));
        if (!consoleIdentity.shipped()) {
            getHeaderEndMenuBar().addItem(shipServerButton);
        }

        WorkspaceSettingsDrawer builtInServerDrawer = installSettingsDrawer(VaadinIcon.COG_O,
                "Built-in MCP Server",
                "Built-in MCP server settings - who can call it, and which tools it exposes");
        McpServerAccessPanel accessPanel = new McpServerAccessPanel(mcpServerAuthTokenService)
                .onChanged(summary -> managementAuditLog.recordPersonChange("app:mcp.access",
                        ApprovalLevel.WRITE, summary));
        McpExposedToolsPanel exposeToolsPanel = new McpExposedToolsPanel(this.mcpExposedToolService,
                this.mcpCompositionService, this.mcpClientService, this.mcpToolRiskEvaluator, this.toolSpecService,
                this.usageEventTracker).onApplied(summary -> managementAuditLog.recordPersonChange("app:expose",
                        ApprovalLevel.WRITE, summary));
        builtInServerDrawer.setBodyFactory(() -> {
            VerticalLayout drawerBody = new VerticalLayout();
            if (addToAiService.offersBuiltInServer()) {
                drawerBody.add(McpExposedToolsPanel.sectionLabel("Connect an AI app"),
                        buildConnectRow(addToAiService), new Hr());
            }
            drawerBody.add(accessPanel.build(), new Hr(),
                    McpExposedToolsPanel.sectionLabel("AI management"),
                    new McpManagementStatusPanel(this.managementRegistrar).build(), new Hr(),
                    McpExposedToolsPanel.sectionLabel("Composed Tools"), exposeToolsPanel.build());
            drawerBody.setPadding(false);
            return drawerBody;
        });
        builtInServerDrawer.setApplyButton("Apply", () -> {
            if (!accessPanel.apply()) return;
            if (!exposeToolsPanel.apply()) return;
            builtInServerDrawer.close();
            reloadInspectorIfBuiltInSelected();
        }, false);

        setHeaderLabel("MCP Server Info");

        McpServerInfo initial = mcpServerInfoService.getDefaultMcpServerInfo();
        if (Objects.nonNull(initial)) {
            this.mcpServerConnectionView.selectMcpConnectionContent(initial);
            selectMcpServerInfo(initial);
        } else {
            addNewMcpServerDetails();
        }
    }

    private static HorizontalLayout buildConnectRow(AddToAiService addToAiService) {
        AddToAiButton addToAiButton = new AddToAiButton(() -> addToAiService.builtInServer(
                VaadinUtils.browserOrigin(), VaadinUtils.isDirectLocalBrowser()));
        addToAiButton.addThemeVariants(ButtonVariant.LUMO_SMALL);
        Span endpoint = new Span(addToAiService.builtInServerUrl(VaadinUtils.browserOrigin()));
        endpoint.addClassNames(LumoUtility.FontSize.SMALL);
        endpoint.getStyle().set("font-family", "var(--lumo-font-family-monospace, monospace)");
        HorizontalLayout connectRow = new HorizontalLayout(endpoint, addToAiButton);
        connectRow.setAlignItems(FlexComponent.Alignment.CENTER);
        connectRow.addClassNames(LumoUtility.FlexWrap.WRAP);
        return connectRow;
    }

    private void notifySaved(McpServerInfo saved) {
        McpClientService.StatusEntry status = this.mcpClientService.getStatus(saved);
        if (status.status() == McpClientService.ServerStatus.MISSING_CONFIG) {
            VaadinUtils.showErrorNotification("Saved, but not connected. Set "
                    + String.join(", ", status.missingKeys())
                    + " as an environment variable, restart the app, then Save & Connect again.");
            return;
        }
        VaadinUtils.showInfoNotification("MCP Connection Saved!");
    }

    private void addNewMcpServerDetails() {
        this.mcpServerConnectionView.clearSelectConnection();
        selectMcpServerInfo(this.mcpServerInfoService.createBlankMcpServerInfo());
    }

    private void reloadInspectorIfBuiltInSelected() {
        McpServerInfo builtIn = this.mcpServerInfoService.getDefaultMcpServerInfo();
        if (Objects.isNull(builtIn) || Objects.isNull(this.selectedServerInfo))
            return;
        if (builtIn.serverName().equals(this.selectedServerInfo.serverName()))
            selectMcpServerInfo(this.selectedServerInfo);
    }

    private void selectMcpServerInfo(McpServerInfo mcpServerInfo) {
        if (Objects.isNull(mcpServerInfo))
            return;
        this.selectedServerInfo = mcpServerInfo;
        this.mcpContentView =
                new McpContentView(mcpServerInfo, this.mcpServerInfoService, this.mcpClientService,
                        this.mcpCategoryService, this.mcpTagSuggestionService,
                        this.mcpToolRiskEvaluator, this.mcpRegistrationRiskPreview, this.mcpRegistrationService,
                        this.mcpServerInfoChangeSupport);

        VaadinUtils.getUi(this).access(() -> setContent(this.mcpContentView));
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        attachEvent.getUI().getPage().fetchCurrentURL(url -> {
            String serverName = queryParam(url.getQuery(), "server");
            if (serverName == null || serverName.isBlank()) return;
            this.mcpServerInfoService.getMcpServerInfos().values().stream()
                    .flatMap(List::stream)
                    .filter(info -> serverName.equals(info.serverName()))
                    .findFirst()
                    .ifPresent(info -> {
                        this.mcpServerConnectionView.selectMcpConnectionContent(info);
                        selectMcpServerInfo(info);
                    });
        });
    }

    private static String queryParam(String query, String key) {
        if (query == null) return null;
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            if (eq <= 0) continue;
            if (key.equals(pair.substring(0, eq))) {
                return URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    private static String savedSummary(McpServerInfo saved) {
        return "Saved MCP server '" + saved.serverName() + "' (" + saved.mcpTransportType() + ").";
    }
}

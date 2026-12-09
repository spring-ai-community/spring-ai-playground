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
package org.springaicommunity.playground.webui.home;

import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import com.vaadin.flow.spring.annotation.SpringComponent;
import com.vaadin.flow.spring.annotation.UIScope;
import org.springaicommunity.playground.observability.McpRiskEventRingBuffer;
import org.springaicommunity.playground.observability.ObservabilityTimeSeries;
import org.springaicommunity.playground.observability.system.SystemMetricsSnapshot;
import org.springaicommunity.playground.service.chat.ChatHistoryService;
import org.springaicommunity.playground.service.mcp.McpServerInfoService;
import org.springaicommunity.playground.service.mcp.catalog.McpCatalogService;
import org.springaicommunity.playground.service.mcp.client.McpClientService;
import org.springaicommunity.playground.service.mcp.connect.AddToAiService;
import org.springaicommunity.playground.service.chat.ProviderReadinessService;
import org.springaicommunity.playground.service.console.ConsoleIdentity;
import org.springaicommunity.playground.service.home.ReleaseCheckService;
import org.springaicommunity.playground.service.tool.ToolActivationCalculator;
import org.springaicommunity.playground.service.tool.ToolSpecPersistenceService;
import org.springaicommunity.playground.service.tool.ToolSpecService;
import org.springaicommunity.playground.service.vectorstore.OfflineEtlPipelineService;
import org.springaicommunity.playground.webui.SpringAiPlaygroundAppLayout;
import org.springaicommunity.playground.webui.common.ContentWorkspaceView;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;


@SpringComponent
@UIScope
@AnonymousAllowed
@PageTitle("Home")
@Route(value = "", layout = SpringAiPlaygroundAppLayout.class)
public class HomeView extends ContentWorkspaceView {

    public HomeView(ToolSpecService toolSpecService,
            McpServerInfoService mcpServerInfoService,
            McpClientService mcpClientService,
            McpCatalogService mcpCatalogService,
            OfflineEtlPipelineService offlineEtlPipelineService,
            ChatHistoryService chatHistoryService,
            ToolSpecPersistenceService toolSpecPersistenceService,
            ToolActivationCalculator toolActivationCalculator,
            ObjectProvider<ChatModel> chatModelProvider,
            ProviderReadinessService providerReadinessService,
            ObservabilityTimeSeries observabilityTimeSeries,
            SystemMetricsSnapshot systemMetricsSnapshot,
            McpRiskEventRingBuffer mcpRiskEventRingBuffer,
            ReleaseCheckService releaseCheckService,
            Environment environment, ConsoleIdentity identity, AddToAiService addToAiService) {
        configureSidebar(new HomeItemView(), "Links");
        setHeaderLabel("Welcome");
        setContent(new HomeInfoView(toolSpecService, mcpServerInfoService, mcpClientService, mcpCatalogService,
                offlineEtlPipelineService, chatHistoryService, toolSpecPersistenceService, toolActivationCalculator,
                chatModelProvider, providerReadinessService,
                observabilityTimeSeries, systemMetricsSnapshot, mcpRiskEventRingBuffer, releaseCheckService,
                environment, identity, addToAiService));
    }
}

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
package org.springaicommunity.playground.webui.chat;

import com.vaadin.browserless.SpringBrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.router.QueryParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springaicommunity.playground.service.chat.ChatHistory;
import org.springaicommunity.playground.service.chat.ChatHistoryService;
import org.springaicommunity.playground.service.chat.ChatService;
import org.springaicommunity.playground.service.chat.ChatToolPreferences;
import org.springaicommunity.playground.service.mcp.McpServerInfoService;
import org.springaicommunity.playground.service.mcp.McpServerInfoService.McpServerRegistration;
import org.springaicommunity.playground.service.mcp.client.McpTransportType;
import org.springaicommunity.playground.service.mcp.client.RestartableMcpServer;
import org.springaicommunity.playground.service.mcp.risk.McpComposition;
import org.springaicommunity.playground.service.mcp.risk.McpCompositionService;
import org.springaicommunity.playground.service.tool.ToolManifest.Sandbox.RiskLevel;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.DefaultChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import reactor.core.publisher.Flux;
import tools.jackson.databind.node.StringNode;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.lenient;

@SpringBootTest(properties = "spring.ai.playground.chat.tool-search.min-tools=0")
class ChatUpstreamOutageTest extends SpringBrowserlessTest {

    private static final String SERVER_NAME = "outage-desk";
    private static final String EXPOSED_ALIAS = "outage_convertUnits";

    @TempDir
    Path tomcatBaseDir;

    @MockitoBean
    private ChatModel chatModel;

    @MockitoSpyBean
    private ChatService chatService;

    @Autowired
    private ChatHistoryService chatHistoryService;

    @Autowired
    private McpServerInfoService mcpServerInfoService;

    @Autowired
    private McpCompositionService compositionService;

    private RestartableMcpServer upstream;
    private Optional<McpComposition> exposedBefore;

    @BeforeEach
    void exposeAToolOfARunningUpstream() {
        lenient().when(this.chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
        this.upstream = new RestartableMcpServer(this.tomcatBaseDir);
        this.upstream.start();
        this.mcpServerInfoService.saveAndConnect(new McpServerRegistration(null, null,
                McpTransportType.STREAMABLE_HTTP, SERVER_NAME, "", null, Set.of(), this.upstream.connectionAsJson()));
        this.exposedBefore = this.compositionService.getExposed();
        this.compositionService.upsertExposed(List.of(new McpComposition.Member(SERVER_NAME,
                RestartableMcpServer.TOOL_NAME, EXPOSED_ALIAS, "")), RiskLevel.L5);
    }

    @AfterEach
    void removeTheUpstream() {
        this.compositionService.upsertExposed(this.exposedBefore.map(McpComposition::members).orElse(List.of()),
                this.exposedBefore.map(McpComposition::maxRiskLevel).orElse(RiskLevel.L5));
        this.mcpServerInfoService.delete(SERVER_NAME);
        this.upstream.close();
    }

    @Test
    void theChatOpensAndSendsTheTurnWithoutTheToolOfAStoppedUpstream() {
        this.upstream.stop();

        ChatView view = openChat("outage-stopped-conv");

        assertThat(toolNamesSentFor(view, "convert 5 km to miles")).doesNotContain(EXPOSED_ALIAS);
    }

    @Test
    void aRestartedUpstreamOffersItsExposedToolOnTheFirstTurn() {
        ChatView view = openChat("outage-restarted-conv");

        this.upstream.stop();
        this.upstream.start();

        assertThat(toolNamesSentFor(view, "convert 5 km to miles")).contains(EXPOSED_ALIAS);
    }

    private ChatView openChat(String conversationId) {
        long now = System.currentTimeMillis();
        this.chatHistoryService.putIfAbsentChatHistory(new ChatHistory(conversationId, "Outage", now, now, "sys",
                (DefaultChatOptions) ChatOptions.builder().build(), List::of)
                .withToolPreferences(ChatToolPreferences.defaults().withDynamicTools(true)));
        UI.getCurrent().navigate(ChatView.class, QueryParameters.of("conv", conversationId));
        roundTrip();
        assertThat(getCurrentView()).isInstanceOf(ChatView.class);
        return (ChatView) getCurrentView();
    }

    @SuppressWarnings("unchecked")
    private List<String> toolNamesSentFor(ChatView view, String question) {
        ArgumentCaptor<List<ToolCallback>> toolCaptor = ArgumentCaptor.forClass(List.class);
        doReturn(Flux.empty()).when(this.chatService).stream(any(), any(), any(), any(), toolCaptor.capture(),
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
        TextArea prompt = $(TextArea.class, view)
                .withCondition(area -> "Ask Spring AI Playground".equals(area.getPlaceholder()))
                .single();
        test(prompt).setValue(question);
        Button submit = $(Button.class, view)
                .withCondition(button -> "Submit".equals(button.getTooltip().getText())).single();
        test(submit).click();
        completePendingPromptValueJs(question);
        roundTrip();
        return toolCaptor.getValue().stream().map(callback -> callback.getToolDefinition().name()).toList();
    }

    private void completePendingPromptValueJs(String typedValue) {
        UI ui = UI.getCurrent();
        ui.getInternals().getStateTree().runExecutionsBeforeClientResponse();
        ui.getInternals().dumpPendingJavaScriptInvocations().stream()
                .filter(invocation -> invocation.getInvocation().getExpression().contains("return this.value"))
                .forEach(invocation -> invocation.complete(StringNode.valueOf(typedValue)));
    }
}

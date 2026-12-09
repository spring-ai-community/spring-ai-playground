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
package org.springaicommunity.playground.webui.mcp.inspector.primitives.server;

import com.vaadin.browserless.SpringBrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.client.McpClientService;
import org.springaicommunity.playground.service.mcp.client.McpNotificationStore;
import org.springaicommunity.playground.service.mcp.client.McpTransportType;
import org.springaicommunity.playground.service.mcp.risk.McpToolPoisoningScanner;
import org.springaicommunity.playground.service.mcp.risk.McpToolRiskEvaluator;
import org.springaicommunity.playground.service.tool.ToolManifest.Sandbox.RiskLevel;
import org.springaicommunity.playground.webui.mcp.inspector.InspectorHelpers;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringBootTest
class ToolPrimitiveCallClockTest extends SpringBrowserlessTest {

    private static final McpServerInfo SERVER = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "ask-desk",
            "", 0L, 0L, "{}");

    private final McpClientService clientService = mock(McpClientService.class);

    private ToolPrimitive runningCard(boolean awaitsApproval) {
        when(this.clientService.inspectorCallAwaitsApproval(any(), anyString())).thenReturn(awaitsApproval);
        when(this.clientService.requestTimeout()).thenReturn(Duration.ofSeconds(60));
        when(this.clientService.approvalWait()).thenReturn(Duration.ofSeconds(180));
        when(this.clientService.inCallerTrace(any())).thenReturn(() -> {});
        InspectorHelpers.ToolInfo tool = new InspectorHelpers.ToolInfo(null, "connect_account", "Connects.", null,
                List.of(), Map.of());
        McpToolRiskEvaluator.ToolRiskView risk = new McpToolRiskEvaluator.ToolRiskView(RiskLevel.L1, RiskLevel.L1,
                RiskLevel.L1, null, new McpToolPoisoningScanner.ScanResult(true, List.of()));
        ToolPrimitive card = new ToolPrimitive(tool, 1, SERVER, this.clientService, risk);
        UI.getCurrent().add(card);
        test($(Button.class, card).withCondition(button -> "Run tool".equals(button.getTooltip().getText()))
                .first()).click();
        return card;
    }

    private static McpNotificationStore.PendingElicitation question() {
        McpSchema.ElicitRequest request = new McpSchema.ElicitFormRequest("Which account?",
                Map.of("type", "object", "properties", Map.of("username", Map.of("type", "string"))), null);
        return new McpNotificationStore.PendingElicitation("question-1", request, new CompletableFuture<>(),
                Instant.now().plusSeconds(180));
    }

    @Test
    void theCallClockPausesWhileAQuestionIsOpenAndResumesWhenItCloses() {
        ToolPrimitive card = runningCard(false);
        assertThat(card.isRunning()).isTrue();
        assertThat(card.getElement().getTextRecursively()).contains("left before the call times out");

        card.showApprovalRequest(question(), () -> {});
        assertThat(card.getElement().getTextRecursively())
                .contains(ToolPrimitive.CALL_CLOCK_PAUSED)
                .contains("left to answer")
                .doesNotContain("left before the call times out");

        card.clearApprovalRequest("question-1");
        assertThat(card.getElement().getTextRecursively())
                .contains("left before the call times out")
                .doesNotContain(ToolPrimitive.CALL_CLOCK_PAUSED);
    }

    @Test
    void anApprovalCallKeepsItsOneCountdownWhileTheApprovalQuestionIsOpen() {
        ToolPrimitive card = runningCard(true);
        assertThat(card.getElement().getTextRecursively()).contains("left to approve");

        card.showApprovalRequest(question(), () -> {});
        assertThat(card.getElement().getTextRecursively())
                .contains("left to approve")
                .doesNotContain(ToolPrimitive.CALL_CLOCK_PAUSED);
    }
}

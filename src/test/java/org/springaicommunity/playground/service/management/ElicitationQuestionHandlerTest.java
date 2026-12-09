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
package org.springaicommunity.playground.service.management;

import io.modelcontextprotocol.spec.McpSchema.ElicitResult;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.mcp.ApprovalConfirmation;
import org.springaicommunity.playground.service.mcp.McpServerHitlToolGate;
import org.springaicommunity.playground.service.tool.HumanQuestion;
import org.springaicommunity.playground.service.tool.HumanQuestionHandler;
import org.springaicommunity.playground.service.tool.ToolManifest.Sandbox.RiskLevel;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class ElicitationQuestionHandlerTest {

    @Test
    void theElicitationHandlerMapsEveryDecisionToTheChatAnswer() {
        HumanQuestion question = HumanQuestion.approval("c1", "Tool approval required",
                "Run getCurrentTime with {\"timeZone\":\"UTC\"}?", RiskLevel.L4);
        ManagementCaller noElicitation = new ManagementCaller("desktop", "1", false, false, false);
        ManagementCaller accepting = caller(Optional.of(ApprovalConfirmation.accepted()));
        ManagementCaller declining = caller(Optional.of(new ElicitResult(ElicitResult.Action.DECLINE, Map.of())));
        ManagementCaller bareAccept = caller(Optional.of(new ElicitResult(ElicitResult.Action.ACCEPT, Map.of())));
        ManagementCaller expired = caller(Optional.of(McpServerHitlToolGate.approvalExpired()));
        ManagementCaller failing = caller(Optional.empty());

        assertThat(new ElicitationQuestionHandler(noElicitation).ask(List.of(question))).containsEntry("c1",
                "Decline");
        assertThat(new ElicitationQuestionHandler(accepting).ask(List.of(question))).containsEntry("c1", "Approve");
        assertThat(new ElicitationQuestionHandler(declining).ask(List.of(question))).containsEntry("c1", "Decline");
        assertThat(new ElicitationQuestionHandler(bareAccept).ask(List.of(question))).containsEntry("c1", "Decline");
        assertThat(new ElicitationQuestionHandler(expired).ask(List.of(question))).containsEntry("c1",
                HumanQuestionHandler.TIMEOUT_ANSWER);
        assertThat(new ElicitationQuestionHandler(failing).ask(List.of(question))).containsEntry("c1", "Decline");
        assertThat(ElicitationQuestionHandler.message(question)).startsWith("[risk L4] ")
                .contains("getCurrentTime", question.caution());
    }

    private static ManagementCaller caller(Optional<ElicitResult> decision) {
        return new ManagementCaller("cursor", "1", false, true, false, ManagementProgress.NONE, message -> decision);
    }

}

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
package org.springaicommunity.playground.service.agent;

import io.micrometer.core.instrument.MeterRegistry;
import tools.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springaicommunity.playground.observability.semconv.PlaygroundConventions;
import org.springaicommunity.playground.service.tool.HumanQuestionHandler;
import org.springaicommunity.playground.service.tool.UserChoiceAnswer;
import org.springaicommunity.playground.service.tool.UserChoiceQuestion;
import org.springframework.ai.chat.messages.AssistantMessage.ToolCall;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class UserChoiceInterceptor implements AgentRoundInterceptor {

    static final String ASK_USER_CHOICE_TOOL = "askUserChoice";

    private static final Logger logger = LoggerFactory.getLogger(UserChoiceInterceptor.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final MeterRegistry meterRegistry;
    private final int approvalWaitSeconds;

    UserChoiceInterceptor(MeterRegistry meterRegistry, int approvalWaitSeconds) {
        this.meterRegistry = meterRegistry;
        this.approvalWaitSeconds = approvalWaitSeconds;
    }

    @Override
    public boolean answersInApp() {
        return true;
    }

    @Override
    public boolean asks(ToolCall call, Map<String, Object> toolContext) {
        return ASK_USER_CHOICE_TOOL.equals(call.name()) && toolContext != null
                && toolContext.get(HumanQuestionHandler.TOOL_CONTEXT_KEY) instanceof HumanQuestionHandler;
    }

    @Override
    public Map<String, Interception> intercept(List<ToolCall> calls, AgentTurn turn,
            Map<String, Object> toolContext) {
        HumanQuestionHandler handler = toolContext == null ? null
                : (HumanQuestionHandler) toolContext.get(HumanQuestionHandler.TOOL_CONTEXT_KEY);
        if (handler == null) return Map.of();
        Map<String, Interception> claims = new LinkedHashMap<>();
        for (ToolCall call : calls) {
            if (!ASK_USER_CHOICE_TOOL.equals(call.name())) continue;
            claims.put(call.id(), resolve(call, turn, handler));
        }
        return claims;
    }

    private Interception resolve(ToolCall call, AgentTurn turn, HumanQuestionHandler handler) {
        UserChoiceArguments.Parsed parsed = UserChoiceArguments.parse(call.arguments());
        if (!parsed.valid()) {
            logger.info("user-choice.invalid-arguments error={}", parsed.error());
            return refused("invalid-arguments", "The question was not shown: " + parsed.error()
                    + ". Fix the arguments and call '" + call.name() + "' again.");
        }
        if (!turn.tryInteract()) {
            logger.info("user-choice.deferred reason=interaction-budget");
            this.meterRegistry.counter(PlaygroundConventions.AGENT_TOOL_LOOP,
                    PlaygroundConventions.AGENT_TOOL_LOOP_OUTCOME, "interaction-budget").increment();
            return refused("interaction-budget", AgentTurnMessages.interactionBudget(call.name()));
        }
        UserChoiceAnswer answer = ask(handler, parsed.question());
        countOutcome(answer.outcome());
        if (answer.answered()) return Interception.of(answered(answer));
        String note = noteOf(answer.outcome());
        turn.markSkipped(call.name(), note);
        return refused(reasonOf(answer.outcome()), AgentTurnMessages.notCompleted(call.name(), note));
    }

    private static UserChoiceAnswer ask(HumanQuestionHandler handler, UserChoiceQuestion question) {
        try {
            UserChoiceAnswer answer = handler.askChoice(question);
            if (answer == null) return UserChoiceAnswer.of(UserChoiceAnswer.Outcome.UNAVAILABLE);
            if (answer.answered() && !isConsistent(question, answer)) {
                logger.warn("user-choice.inconsistent-answer selected={}", answer.selected());
                return UserChoiceAnswer.of(UserChoiceAnswer.Outcome.UNAVAILABLE);
            }
            return answer;
        } catch (RuntimeException e) {
            logger.warn("user-choice.ask-failed error={}", e.getMessage());
            return UserChoiceAnswer.of(UserChoiceAnswer.Outcome.UNAVAILABLE);
        }
    }

    static boolean isConsistent(UserChoiceQuestion question, UserChoiceAnswer answer) {
        boolean hasOther = answer.otherText() != null && !answer.otherText().isBlank();
        if (hasOther && (!question.allowOther()
                || answer.otherText().length() > UserChoiceQuestion.MAX_OTHER_CHARS)) return false;
        if (!answer.selected().stream().allMatch(question::hasOption)) return false;
        int picks = answer.selected().size() + (hasOther ? 1 : 0);
        if (picks == 0) return false;
        return question.multiSelect() || picks == 1;
    }

    private String noteOf(UserChoiceAnswer.Outcome outcome) {
        return switch (outcome) {
            case TIMED_OUT -> "The user did not answer the question within " + this.approvalWaitSeconds + " s.";
            case DISMISSED -> "The user dismissed the question without answering.";
            case CANCELLED -> "The user stopped this response before answering the question.";
            default -> "The question could not be shown to the user here.";
        };
    }

    private static String reasonOf(UserChoiceAnswer.Outcome outcome) {
        return switch (outcome) {
            case TIMED_OUT -> "timeout";
            case DISMISSED -> "dismissed";
            case CANCELLED -> "cancelled";
            default -> "unavailable";
        };
    }

    private static String answered(UserChoiceAnswer answer) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("answered", true);
        result.put("selected", answer.selected());
        if (answer.otherText() != null && !answer.otherText().isBlank())
            result.put("otherText", answer.otherText().strip());
        return MAPPER.writeValueAsString(result);
    }

    private static Interception refused(String reason, String message) {
        return Interception.refused(failure(reason, message), reason);
    }

    private static String failure(String reason, String message) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("answered", false);
        result.put("reason", reason);
        result.put("message", message);
        return MAPPER.writeValueAsString(result);
    }

    private void countOutcome(UserChoiceAnswer.Outcome outcome) {
        this.meterRegistry.counter(PlaygroundConventions.AGENT_USER_CHOICE,
                PlaygroundConventions.AGENT_USER_CHOICE_OUTCOME,
                outcome.name().toLowerCase(Locale.ROOT))
                .increment();
    }
}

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

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.SpringAiPlaygroundOptions;
import org.springaicommunity.playground.observability.semconv.PlaygroundConventions;
import org.springaicommunity.playground.service.mcp.DeniedToolCallRecorder;
import org.springaicommunity.playground.service.tool.HumanQuestion;
import org.springaicommunity.playground.service.tool.HumanQuestionHandler;
import org.springaicommunity.playground.service.tool.ToolSpecService;
import org.springaicommunity.playground.service.tool.UserChoiceAnswer;
import org.springaicommunity.playground.service.tool.UserChoiceQuestion;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.AssistantMessage.ToolCall;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.beans.factory.ObjectProvider;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserChoiceInterceptorTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String CHART_ARGS = """
            {"question":"Which chart?","header":"Chart type","options":[
              {"label":"Bar chart","description":"Compare quarters"},"Line chart","Table"],
             "allowOther":true}""";

    private final ToolCallingManager delegate = mock(ToolCallingManager.class);
    private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
    private final DeniedToolCallRecorder recorder = mock(DeniedToolCallRecorder.class);

    @Test
    void theAnsweredQuestionIsRecordedAsAToolCall() {
        run(CHART_ARGS, question -> UserChoiceAnswer.answered(List.of(question.options().getFirst().label()), null));

        verify(recorder).startChatAnswer("askUserChoice", "1", CHART_ARGS);
        verify(recorder).finishChatAnswer(any(), isNull());
    }

    @Test
    void aDismissedQuestionIsRecordedAsARefusal() {
        run(CHART_ARGS, question -> UserChoiceAnswer.of(UserChoiceAnswer.Outcome.DISMISSED));

        verify(recorder).startChatAnswer("askUserChoice", "1", CHART_ARGS);
        verify(recorder).finishChatAnswer(any(), eq("dismissed"));
    }

    @Test
    void answerIsReturnedAsTheSelection() {
        AtomicReference<UserChoiceQuestion> seen = new AtomicReference<>();
        JsonNode result = run(CHART_ARGS, question -> {
            seen.set(question);
            return UserChoiceAnswer.answered(List.of("Line chart"), null);
        });

        assertThat(result.get("answered").asBoolean()).isTrue();
        assertThat(result.get("selected").toString()).isEqualTo("[\"Line chart\"]");
        assertThat(result.has("otherText")).isFalse();
        assertThat(seen.get().header()).isEqualTo("Chart type");
        assertThat(seen.get().options()).containsExactly(
                new HumanQuestion.Option("Bar chart", "Compare quarters"),
                new HumanQuestion.Option("Line chart", null),
                new HumanQuestion.Option("Table", null));
        assertThat(seen.get().multiSelect()).isFalse();
        assertThat(seen.get().allowOther()).isTrue();
        verify(delegate, never()).executeToolCalls(any(), any());
        assertThat(meterRegistry.counter(PlaygroundConventions.AGENT_USER_CHOICE,
                PlaygroundConventions.AGENT_USER_CHOICE_OUTCOME, "answered").count()).isEqualTo(1.0);
    }

    @Test
    void multiSelectAnswerCarriesTheOtherText() {
        String args = """
                {"question":"Which formats?","options":["CSV","JSON","XML"],"multiSelect":true,"allowOther":true}""";
        JsonNode result = run(args, question -> UserChoiceAnswer.answered(List.of("CSV", "XML"), "  Parquet "));

        assertThat(result.get("selected").toString()).isEqualTo("[\"CSV\",\"XML\"]");
        assertThat(result.get("otherText").asText()).isEqualTo("Parquet");
    }

    @Test
    void timeoutIsAnExplicitFailureWithTheWait() {
        JsonNode result = run(CHART_ARGS, question -> UserChoiceAnswer.of(UserChoiceAnswer.Outcome.TIMED_OUT));

        assertThat(result.get("answered").asBoolean()).isFalse();
        assertThat(result.get("reason").asText()).isEqualTo("timeout");
        assertThat(result.get("message").asText())
                .contains("did not answer the question within 180 s")
                .contains("Do NOT call 'askUserChoice' again");
    }

    @Test
    void dismissalAndStopAreExplicitFailures() {
        assertThat(run(CHART_ARGS, question -> UserChoiceAnswer.of(UserChoiceAnswer.Outcome.DISMISSED))
                .get("reason").asText()).isEqualTo("dismissed");
        assertThat(run(CHART_ARGS, question -> UserChoiceAnswer.of(UserChoiceAnswer.Outcome.CANCELLED))
                .get("reason").asText()).isEqualTo("cancelled");
    }

    @Test
    void handlerWithoutChoiceSupportReportsUnavailable() {
        HumanQuestionHandler approvalsOnly = questions -> Map.of();
        JsonNode result = parse(responseOf(promptWith(approvalsOnly, null), CHART_ARGS));

        assertThat(result.get("reason").asText()).isEqualTo("unavailable");
    }

    @Test
    void failingHandlerReportsUnavailable() {
        JsonNode result = run(CHART_ARGS, question -> {
            throw new IllegalStateException("no ui");
        });

        assertThat(result.get("reason").asText()).isEqualTo("unavailable");
    }

    @Test
    void answerOutsideTheOfferedOptionsIsRejected() {
        assertThat(run(CHART_ARGS, question -> UserChoiceAnswer.answered(List.of("Pie chart"), null))
                .get("reason").asText()).isEqualTo("unavailable");
        assertThat(run(CHART_ARGS, question -> UserChoiceAnswer.answered(List.of("Table", "Line chart"), null))
                .get("reason").asText()).isEqualTo("unavailable");
        assertThat(run("{\"question\":\"Q?\",\"options\":[\"A\",\"B\"]}",
                question -> UserChoiceAnswer.answered(List.of(), "free text")).get("reason").asText())
                .isEqualTo("unavailable");
    }

    @Test
    void invalidArgumentsAreRejectedWithoutAskingTheUser() {
        List<UserChoiceQuestion> asked = new ArrayList<>();
        Function<UserChoiceQuestion, UserChoiceAnswer> recorder = question -> {
            asked.add(question);
            return UserChoiceAnswer.answered(List.of("A"), null);
        };

        assertInvalid("{\"question\":\"Q?\",\"options\":\"[\\\"A\\\",\\\"B\\\"]\"}", recorder,
                "options must be a JSON array");
        assertInvalid("{\"question\":\"Q?\",\"options\":[\"A\"]}", recorder, "2 to 6 entries, got 1");
        assertInvalid("{\"question\":\"Q?\",\"options\":[\"A\",\"B\",\"C\",\"D\",\"E\",\"F\",\"G\"]}", recorder,
                "2 to 6 entries, got 7");
        assertInvalid("{\"question\":\"Q?\",\"options\":[\"A\",\"a\"]}", recorder, "must be unique");
        assertInvalid("{\"options\":[\"A\",\"B\"]}", recorder, "question is required");
        assertInvalid("{\"question\":\"Q?\",\"options\":[\"A\",{\"title\":\"B\"}]}", recorder,
                "options[2] has unknown key 'title'");
        assertInvalid("{\"question\":\"Q?\",\"options\":[\"A\",\"B\"],\"multiSelect\":\"yes\"}", recorder,
                "multiSelect must be true or false");
        assertInvalid("{\"question\":\"Q?\",\"options\":[\"A\",\"B\"],\"choices\":[]}", recorder,
                "unknown argument 'choices'");
        assertInvalid("{\"question\":\"Q?\",\"options\":[\"A\",\"" + "x".repeat(81) + "\"]}", recorder,
                "options[2] must be at most 80 characters");
        assertInvalid("not json", recorder, "not valid JSON");
        assertThat(asked).isEmpty();
    }

    @Test
    void handlerReturningNoAnswerReportsUnavailable() {
        JsonNode result = run(CHART_ARGS, question -> null);

        assertThat(result.get("answered").asBoolean()).isFalse();
        assertThat(result.get("reason").asText()).isEqualTo("unavailable");
        assertThat(meterRegistry.counter(PlaygroundConventions.AGENT_USER_CHOICE,
                PlaygroundConventions.AGENT_USER_CHOICE_OUTCOME, "unavailable").count()).isEqualTo(1.0);
    }

    @Test
    void otherTextOverTheLimitIsRejectedAndAtTheLimitIsKept() {
        String atTheLimit = "x".repeat(UserChoiceQuestion.MAX_OTHER_CHARS);
        String overTheLimit = atTheLimit + "x";

        assertThat(run(CHART_ARGS, question -> UserChoiceAnswer.answered(List.of(), overTheLimit))
                .get("reason").asText()).isEqualTo("unavailable");
        assertThat(run(CHART_ARGS, question -> UserChoiceAnswer.answered(List.of(), atTheLimit))
                .get("otherText").asText()).isEqualTo(atTheLimit);
    }

    @Test
    void withoutAQuestionHandlerTheCallGoesToTheToolItself() {
        AssistantMessage assistant = AssistantMessage.builder().content("")
                .toolCalls(List.of(new ToolCall("1", "function", "askUserChoice", CHART_ARGS))).build();
        when(delegate.executeToolCalls(any(), any())).thenReturn(ToolExecutionResult.builder()
                .conversationHistory(List.of(new UserMessage("ask me"), assistant, ToolResponseMessage.builder()
                        .responses(List.of(new ToolResponseMessage.ToolResponse("1", "askUserChoice",
                                "tool ran"))).build()))
                .build());
        Prompt prompt = new Prompt(List.of(new UserMessage("ask me")),
                ToolCallingChatOptions.builder().toolContext(Map.of()).build());

        ToolResponseMessage responses = (ToolResponseMessage) manager()
                .executeToolCalls(prompt, new ChatResponse(List.of(new Generation(assistant))))
                .conversationHistory().getLast();

        verify(delegate).executeToolCalls(any(), any());
        assertThat(responses.getResponses().getFirst().responseData()).isEqualTo("tool ran");
        assertThat(meterRegistry.find(PlaygroundConventions.AGENT_USER_CHOICE).counters()).isEmpty();
    }

    @Test
    void missingOrNonObjectArgumentsAreRejected() {
        assertThat(UserChoiceArguments.parse(null).error()).isEqualTo("question is required");
        assertThat(UserChoiceArguments.parse("  ").error()).isEqualTo("question is required");
        assertThat(UserChoiceArguments.parse("[]").error()).isEqualTo("the arguments must be a JSON object");
        assertThat(UserChoiceArguments.parse("\"Which chart?\"").error())
                .isEqualTo("the arguments must be a JSON object");
    }

    @Test
    void textsOverTheirLimitsAndNonBooleanFlagsAreRejected() {
        List<UserChoiceQuestion> asked = new ArrayList<>();
        Function<UserChoiceQuestion, UserChoiceAnswer> recorder = question -> {
            asked.add(question);
            return UserChoiceAnswer.answered(List.of("A"), null);
        };
        String twoOptions = "\"options\":[\"A\",\"B\"]";

        assertInvalid("{\"question\":\"" + "q".repeat(UserChoiceQuestion.MAX_QUESTION_CHARS + 1) + "\","
                + twoOptions + "}", recorder, "question must be at most 500 characters");
        assertInvalid("{\"question\":\"Q?\",\"header\":\"" + "h".repeat(UserChoiceQuestion.MAX_HEADER_CHARS + 1)
                + "\"," + twoOptions + "}", recorder, "header must be at most 60 characters");
        assertInvalid("{\"question\":\"Q?\",\"options\":[\"A\",{\"label\":\"B\",\"description\":\""
                + "d".repeat(UserChoiceQuestion.MAX_DESCRIPTION_CHARS + 1) + "\"}]}", recorder,
                "options[2].description must be at most 200 characters");
        assertInvalid("{\"question\":\"Q?\"," + twoOptions + ",\"allowOther\":\"true\"}", recorder,
                "allowOther must be true or false");
        assertInvalid("{\"question\":\"Q?\"," + twoOptions + ",\"allowOther\":1}", recorder,
                "allowOther must be true or false");
        assertThat(asked).isEmpty();

        UserChoiceArguments.Parsed atTheLimits = UserChoiceArguments.parse("{\"question\":\""
                + "q".repeat(UserChoiceQuestion.MAX_QUESTION_CHARS) + "\",\"header\":\""
                + "h".repeat(UserChoiceQuestion.MAX_HEADER_CHARS) + "\"," + twoOptions + "}");
        assertThat(atTheLimits.valid()).isTrue();
    }

    @Test
    void dismissedQuestionIsSkippedOnRepeatInTheSameTurnWithoutApprovalWording() {
        AgentTurn turn = new AgentTurn(new SpringAiPlaygroundOptions.AgentLoop(16, 18, 3, 1));
        List<UserChoiceQuestion> asked = new ArrayList<>();
        Prompt prompt = promptWith(handler(question -> {
            asked.add(question);
            return UserChoiceAnswer.of(UserChoiceAnswer.Outcome.DISMISSED);
        }), turn);

        responseOf(prompt, CHART_ARGS);
        String second = responseOf(prompt, CHART_ARGS);

        assertThat(asked).hasSize(1);
        assertThat(second).contains("was already asked in this request and not completed")
                .contains("dismissed the question").doesNotContainIgnoringCase("approv");
        assertThat(turn.isDeclined("askUserChoice")).isFalse();
    }

    @Test
    void secondQuestionInOneRoundIsDeferredByTheInteractionBudget() {
        AgentTurn turn = new AgentTurn(new SpringAiPlaygroundOptions.AgentLoop(16, 18, 3, 1));
        Prompt prompt = promptWith(handler(question -> UserChoiceAnswer.answered(List.of("Table"), null)), turn);
        AssistantMessage assistant = AssistantMessage.builder().content("").toolCalls(List.of(
                new ToolCall("1", "function", "askUserChoice", CHART_ARGS),
                new ToolCall("2", "function", "askUserChoice", CHART_ARGS))).build();

        ToolResponseMessage responses = (ToolResponseMessage) manager()
                .executeToolCalls(prompt, new ChatResponse(List.of(new Generation(assistant))))
                .conversationHistory().getLast();

        assertThat(parse(responses.getResponses().get(0).responseData()).get("answered").asBoolean()).isTrue();
        JsonNode deferred = parse(responses.getResponses().get(1).responseData());
        assertThat(deferred.get("reason").asText()).isEqualTo("interaction-budget");
        assertThat(meterRegistry.counter(PlaygroundConventions.AGENT_TOOL_LOOP,
                PlaygroundConventions.AGENT_TOOL_LOOP_OUTCOME, "interaction-budget").count())
                .isEqualTo(1.0);
    }

    private void assertInvalid(String arguments, Function<UserChoiceQuestion, UserChoiceAnswer> answers,
            String expectedError) {
        JsonNode result = run(arguments, answers);
        assertThat(result.get("answered").asBoolean()).isFalse();
        assertThat(result.get("reason").asText()).isEqualTo("invalid-arguments");
        assertThat(result.get("message").asText()).contains(expectedError);
    }

    private JsonNode run(String arguments, Function<UserChoiceQuestion, UserChoiceAnswer> answers) {
        return parse(responseOf(promptWith(handler(answers), null), arguments));
    }

    private String responseOf(Prompt prompt, String arguments) {
        AssistantMessage assistant = AssistantMessage.builder().content("")
                .toolCalls(List.of(new ToolCall("1", "function", "askUserChoice", arguments))).build();
        ToolResponseMessage responses = (ToolResponseMessage) manager()
                .executeToolCalls(prompt, new ChatResponse(List.of(new Generation(assistant))))
                .conversationHistory().getLast();
        return responses.getResponses().getFirst().responseData();
    }

    private static HumanQuestionHandler handler(Function<UserChoiceQuestion, UserChoiceAnswer> answers) {
        return new HumanQuestionHandler() {
            @Override
            public Map<String, String> ask(List<HumanQuestion> questions) {
                return Map.of();
            }

            @Override
            public UserChoiceAnswer askChoice(UserChoiceQuestion question) {
                return answers.apply(question);
            }
        };
    }

    private static Prompt promptWith(HumanQuestionHandler handler, AgentTurn turn) {
        Map<String, Object> toolContext = turn == null
                ? Map.of(HumanQuestionHandler.TOOL_CONTEXT_KEY, handler)
                : Map.of(HumanQuestionHandler.TOOL_CONTEXT_KEY, handler, AgentTurn.TOOL_CONTEXT_KEY, turn);
        return new Prompt(List.of(new UserMessage("ask me")),
                ToolCallingChatOptions.builder().toolContext(toolContext).build());
    }

    @SuppressWarnings("unchecked")
    private AgentLoopManager manager() {
        ObjectProvider<ToolSpecService> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(mock(ToolSpecService.class));
        return new AgentLoopManager(delegate, provider, meterRegistry, 12_000, recorder, 180);
    }

    private static JsonNode parse(String json) {
        return MAPPER.readTree(json);
    }
}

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

import tools.jackson.databind.node.StringNode;
import com.vaadin.browserless.SpringBrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.markdown.Markdown;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.router.QueryParameters;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springaicommunity.playground.service.chat.ChatExtraOptions;
import org.springaicommunity.playground.service.chat.ChatHistory;
import org.springaicommunity.playground.service.chat.ChatHistoryService;
import org.springaicommunity.playground.service.chat.ChatToolPreferences;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.DefaultChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
class ChatViewMemoryFlowTest extends SpringBrowserlessTest {

    @MockitoBean
    private ChatModel chatModel;

    @Autowired
    private ChatHistoryService chatHistoryService;

    @BeforeEach
    void stubModelOptions() {
        lenient().when(this.chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
    }

    @Test
    void secondSubmitSendsTheFirstTurnToTheModelAndBothTurnsStayOnScreen() throws InterruptedException {
        when(this.chatModel.stream(any(Prompt.class))).thenReturn(textReply("first browserless answer"))
                .thenReturn(textReply("second browserless answer"));
        ChatView view = navigate(ChatView.class);

        submit(view, "first browserless question");
        assertThat(awaitMarkdownContaining(view, "first browserless answer")).isTrue();
        submit(view, "second browserless question");
        assertThat(awaitMarkdownContaining(view, "second browserless answer")).isTrue();

        assertThat(conversationTexts(streamedPrompts().get(1))).containsExactly("first browserless question",
                "first browserless answer", "second browserless question");
        assertThat(markdownContents(view)).anyMatch(text -> text.contains("first browserless answer"))
                .anyMatch(text -> text.contains("second browserless answer"));
    }

    @Test
    void reopenedConversationShowsItsWholeHistoryWhileOnlyTheMemoryWindowReachesTheModel()
            throws InterruptedException {
        long now = System.currentTimeMillis();
        List<Message> savedTurns = turns(6);
        this.chatHistoryService.putIfAbsentChatHistory(new ChatHistory("memory-window-conv", "Window", now, now,
                "sys", (DefaultChatOptions) ChatOptions.builder().build(),
                new ChatExtraOptions(null, null, null, 2), null, ChatToolPreferences.defaults(),
                () -> savedTurns));
        when(this.chatModel.stream(any(Prompt.class))).thenReturn(textReply("windowed answer"));

        ChatView view = openConversation("memory-window-conv");
        for (int turn = 0; turn < 6; turn++) {
            String savedAnswer = "saved answer " + turn;
            assertThat(markdownContents(view)).anyMatch(text -> text.contains(savedAnswer));
        }
        submit(view, "question after reopening");
        assertThat(awaitMarkdownContaining(view, "windowed answer")).isTrue();

        assertThat(conversationTexts(streamedPrompts().getFirst()))
                .containsExactly("saved question 5", "saved answer 5", "question after reopening");
        assertThat(this.chatHistoryService.getChatHistory("memory-window-conv").messagesSupplier().get())
                .hasSize(14).extracting(Message::getText).endsWith("question after reopening", "windowed answer");
    }

    @Test
    void stoppedAnswerStaysOnScreenAndTheNextSubmitSendsItBackToTheModel() throws InterruptedException {
        Sinks.Many<ChatResponse> interruptedReply = Sinks.many().unicast().onBackpressureBuffer();
        when(this.chatModel.stream(any(Prompt.class))).thenReturn(interruptedReply.asFlux())
                .thenReturn(textReply("answer after the stop"));
        Set<String> knownIds = knownConversationIds();
        ChatView view = navigate(ChatView.class);

        submit(view, "question that gets stopped");
        interruptedReply.tryEmitNext(new ChatResponse(List.of(new Generation(new AssistantMessage("half an ans")))));
        assertThat(awaitMarkdownContaining(view, "half an ans")).isTrue();
        test(stopButton(view)).click();
        assertThat(awaitSubmitReady(view)).isTrue();
        String conversationId = newConversationId(knownIds);
        assertThat(this.chatHistoryService.getChatHistory(conversationId).messagesSupplier().get())
                .extracting(Message::getText).containsExactly("question that gets stopped", "half an ans");

        submit(view, "continue please");
        assertThat(awaitMarkdownContaining(view, "answer after the stop")).isTrue();

        assertThat(conversationTexts(streamedPrompts().get(1)))
                .containsExactly("question that gets stopped", "half an ans", "continue please");
        assertThat(markdownContents(view)).anyMatch(text -> text.contains("half an ans"));
    }

    private void submit(ChatView view, String text) {
        test(promptArea(view)).setValue(text);
        test(submitButton(view)).click();
        completePendingPromptValueJs(text);
    }

    private ChatView openConversation(String conversationId) {
        UI.getCurrent().navigate(ChatView.class, QueryParameters.of("conv", conversationId));
        roundTrip();
        return (ChatView) getCurrentView();
    }

    private TextArea promptArea(ChatView view) {
        return $(TextArea.class, view)
                .withCondition(area -> "Ask Spring AI Playground".equals(area.getPlaceholder()))
                .single();
    }

    private Button submitButton(ChatView view) {
        return $(Button.class, view)
                .withCondition(button -> "Submit".equals(button.getTooltip().getText()))
                .single();
    }

    private Button stopButton(ChatView view) {
        return $(Button.class, view)
                .withCondition(button -> "Stop".equals(button.getTooltip().getText()))
                .single();
    }

    private Set<String> knownConversationIds() {
        return this.chatHistoryService.getChatHistoryList().stream()
                .map(ChatHistory::conversationId)
                .collect(Collectors.toSet());
    }

    private String newConversationId(Set<String> knownIds) {
        return this.chatHistoryService.getChatHistoryList().stream()
                .map(ChatHistory::conversationId)
                .filter(id -> !knownIds.contains(id))
                .findFirst().orElseThrow();
    }

    private List<Prompt> streamedPrompts() {
        ArgumentCaptor<Prompt> sentPrompts = ArgumentCaptor.forClass(Prompt.class);
        verify(this.chatModel, atLeastOnce()).stream(sentPrompts.capture());
        return sentPrompts.getAllValues();
    }

    private void completePendingPromptValueJs(String typedValue) {
        UI ui = UI.getCurrent();
        ui.getInternals().getStateTree().runExecutionsBeforeClientResponse();
        ui.getInternals().dumpPendingJavaScriptInvocations().stream()
                .filter(invocation -> invocation.getInvocation().getExpression().contains("return this.value"))
                .forEach(invocation -> invocation.complete(StringNode.valueOf(typedValue)));
    }

    private boolean awaitMarkdownContaining(ChatView view, String expected) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 10_000L;
        while (System.currentTimeMillis() < deadline) {
            roundTrip();
            if (markdownContents(view).stream().anyMatch(text -> text.contains(expected))) {
                return true;
            }
            Thread.sleep(50L);
        }
        return false;
    }

    private boolean awaitSubmitReady(ChatView view) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 10_000L;
        while (System.currentTimeMillis() < deadline) {
            roundTrip();
            boolean ready = $(Button.class, view).all().stream()
                    .anyMatch(button -> "Submit".equals(button.getTooltip().getText()) && button.isEnabled());
            if (ready && !promptArea(view).isReadOnly()) {
                return true;
            }
            Thread.sleep(50L);
        }
        return false;
    }

    private List<String> markdownContents(ChatView view) {
        return $(Markdown.class, view).all().stream()
                .map(Markdown::getContent)
                .filter(Objects::nonNull)
                .toList();
    }

    private static List<String> conversationTexts(Prompt prompt) {
        return prompt.getInstructions().stream().filter(message -> !(message instanceof SystemMessage))
                .map(Message::getText).toList();
    }

    private static List<Message> turns(int count) {
        List<Message> messages = new ArrayList<>();
        for (int turn = 0; turn < count; turn++) {
            messages.add(new UserMessage("saved question " + turn));
            messages.add(new AssistantMessage("saved answer " + turn));
        }
        return messages;
    }

    private static Flux<ChatResponse> textReply(String text) {
        return Flux.just(new ChatResponse(List.of(new Generation(new AssistantMessage(text)))));
    }
}

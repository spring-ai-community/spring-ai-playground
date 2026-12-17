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
package org.springaicommunity.playground.service.chat;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.EventFilter;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionEvent;
import org.springframework.ai.session.SessionService;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ConversationMemoryTest {

    private static final String CONV = "Chat-1";
    private static final int DEFAULT_PROMPT_WINDOW = 4;
    private static final int HISTORY_MAX_MESSAGES = 2000;

    private final SessionService sessionService = DefaultSessionService.builder()
            .sessionRepository(InMemorySessionRepository.builder().build()).allowSystemMessages(true).build();

    @Test
    void promptWindowKeepsTheNewestMessagesWhileTheHistoryKeepsEverything() {
        ConversationMemory memory = memoryWithHistoryLimit(HISTORY_MAX_MESSAGES);
        memory.restore(CONV, turns(10));

        List<Message> prompt = promptMessages(memory.promptWindow(historyWithWindow(null)));

        assertThat(memory.messages(CONV)).hasSize(20);
        assertThat(prompt).extracting(Message::getText).containsExactly("u8", "a8", "u9", "a9");
    }

    @Test
    void perChatWindowOverridesTheDefault() {
        ConversationMemory memory = memoryWithHistoryLimit(HISTORY_MAX_MESSAGES);
        memory.restore(CONV, turns(10));

        assertThat(promptMessages(memory.promptWindow(historyWithWindow(6)))).hasSize(6);
    }

    @Test
    void unknownChatOrUnsetOrNonPositiveWindowFallsBackToTheDefault() {
        ConversationMemory memory = memoryWithHistoryLimit(HISTORY_MAX_MESSAGES);
        memory.restore(CONV, turns(10));

        assertThat(promptMessages(memory.promptWindow(null))).hasSize(DEFAULT_PROMPT_WINDOW);
        assertThat(promptMessages(memory.promptWindow(historyWithWindow(null)))).hasSize(DEFAULT_PROMPT_WINDOW);
        assertThat(promptMessages(memory.promptWindow(historyWithWindow(0)))).hasSize(DEFAULT_PROMPT_WINDOW);
    }

    @Test
    void promptWindowStartsAtTheUserMessageOfItsOldestTurn() {
        ConversationMemory memory = memoryWithHistoryLimit(HISTORY_MAX_MESSAGES);
        memory.restore(CONV, turns(10));

        List<Message> prompt = promptMessages(memory.promptWindow(historyWithWindow(5)));

        assertThat(prompt).extracting(Message::getText).containsExactly("u7", "a7", "u8", "a8", "u9", "a9");
    }

    @Test
    void promptWindowReturnsEverythingWhenTheHistoryIsShorter() {
        ConversationMemory memory = memoryWithHistoryLimit(HISTORY_MAX_MESSAGES);
        memory.restore(CONV, turns(1));

        assertThat(promptMessages(memory.promptWindow(historyWithWindow(null)))).hasSize(2);
    }

    @Test
    void historyBeyondTheLimitDropsItsOldestTurns() {
        ConversationMemory memory = memoryWithHistoryLimit(4);

        memory.restore(CONV, turns(10));

        assertThat(memory.messages(CONV)).extracting(Message::getText).containsExactly("u8", "a8", "u9", "a9");
    }

    @Test
    void restoringASessionThatAlreadyHasMessagesReplacesThem() {
        ConversationMemory memory = memoryWithHistoryLimit(HISTORY_MAX_MESSAGES);
        memory.restore(CONV, turns(2));
        memory.append(CONV, new UserMessage("unsaved"));

        memory.restore(CONV, turns(2));

        assertThat(memory.messages(CONV)).extracting(Message::getText).containsExactly("u0", "a0", "u1", "a1");
    }

    @Test
    void trimmingAfterNewMessagesKeepsTheHistoryWithinTheLimit() {
        ConversationMemory memory = memoryWithHistoryLimit(4);
        memory.restore(CONV, turns(2));
        memory.append(CONV, new UserMessage("u2"));
        memory.append(CONV, new AssistantMessage("a2"));

        memory.trimToHistoryLimit(CONV);

        assertThat(memory.messages(CONV)).extracting(Message::getText).containsExactly("u1", "a1", "u2", "a2");
    }

    @Test
    void trimmingDropsTheCompactedEventsSoTheSessionStopsGrowing() {
        ConversationMemory memory = memoryWithHistoryLimit(4);
        memory.restore(CONV, turns(2));
        for (int i = 2; i < 30; i++) {
            memory.append(CONV, new UserMessage("u" + i));
            memory.append(CONV, new AssistantMessage("a" + i));
            memory.trimToHistoryLimit(CONV);
        }

        assertThat(this.sessionService.getEvents(CONV)).hasSizeLessThanOrEqualTo(4);
        assertThat(memory.messages(CONV)).extracting(Message::getText).containsExactly("u28", "a28", "u29", "a29");
    }

    @Test
    void historyLimitThatFallsInsideATurnDropsThatWholeTurn() {
        ConversationMemory memory = memoryWithHistoryLimit(5);

        memory.restore(CONV, turns(10));

        assertThat(memory.messages(CONV)).extracting(Message::getText).containsExactly("u8", "a8", "u9", "a9");
    }

    @Test
    void promptWindowNeverReachesBackPastTheHistoryLimit() {
        ConversationMemory memory = memoryWithHistoryLimit(4);
        memory.restore(CONV, turns(10));

        List<Message> prompt = promptMessages(memory.promptWindow(historyWithWindow(8)));

        assertThat(prompt).extracting(Message::getText).containsExactly("u8", "a8", "u9", "a9");
    }

    @Test
    void trimmingKeepsTheStoredInstancesOfTheMessagesThatRemain() {
        ConversationMemory memory = memoryWithHistoryLimit(2);
        UserMessage latestQuestion = new UserMessage("latest");
        memory.restore(CONV, turns(3));
        memory.append(CONV, latestQuestion);
        memory.append(CONV, new AssistantMessage("latest answer"));

        memory.trimToHistoryLimit(CONV);

        assertThat(memory.messages(CONV)).hasSize(2).first().isSameAs(latestQuestion);
    }

    @Test
    void restoredHistoryThatStartsWithAnAnswerKeepsThatAnswer() {
        ConversationMemory memory = memoryWithHistoryLimit(HISTORY_MAX_MESSAGES);
        List<Message> saved = new ArrayList<>();
        saved.add(new AssistantMessage("cut-off answer"));
        saved.addAll(turns(2));

        memory.restore(CONV, saved);

        assertThat(memory.messages(CONV)).extracting(Message::getText)
                .containsExactly("cut-off answer", "u0", "a0", "u1", "a1");
        assertThat(promptMessages(memory.promptWindow(historyWithWindow(10)))).hasSize(5);
    }

    @Test
    void restoredSystemMessagesAreKept() {
        ConversationMemory memory = memoryWithHistoryLimit(HISTORY_MAX_MESSAGES);
        List<Message> saved = new ArrayList<>(turns(1));
        saved.add(new SystemMessage("sys"));

        memory.restore(CONV, saved);

        assertThat(memory.messages(CONV)).anyMatch(SystemMessage.class::isInstance);
    }

    @Test
    void messagesKeepTheStoredInstancesSoTheirMetadataCanBeUpdatedInPlace() {
        ConversationMemory memory = memoryWithHistoryLimit(HISTORY_MAX_MESSAGES);
        UserMessage question = new UserMessage("hi");

        memory.append(CONV, question);

        assertThat(memory.messages(CONV)).first().isSameAs(question);
    }

    @Test
    void forgetRemovesTheConversation() {
        ConversationMemory memory = memoryWithHistoryLimit(HISTORY_MAX_MESSAGES);
        memory.append(CONV, new UserMessage("hi"));

        memory.forget(CONV);

        assertThat(memory.messages(CONV)).isEmpty();
    }

    @Test
    void unknownConversationHasNoMessagesAndTrimmingItDoesNothing() {
        ConversationMemory memory = memoryWithHistoryLimit(HISTORY_MAX_MESSAGES);

        memory.trimToHistoryLimit("Chat-unknown");

        assertThat(memory.messages("Chat-unknown")).isEmpty();
    }

    @Test
    void nonPositiveLimitsBehaveLikeALimitOfOne() {
        SessionService clampedSessions = DefaultSessionService.builder()
                .sessionRepository(InMemorySessionRepository.builder().build()).allowSystemMessages(true).build();
        SessionService explicitSessions = DefaultSessionService.builder()
                .sessionRepository(InMemorySessionRepository.builder().build()).allowSystemMessages(true).build();
        ConversationMemory clamped = new ConversationMemory(clampedSessions, 0, -5);
        ConversationMemory explicit = new ConversationMemory(explicitSessions, 1, 1);

        clamped.restore(CONV, turns(3));
        explicit.restore(CONV, turns(3));

        assertThat(clamped.messages(CONV)).isNotEmpty().extracting(Message::getText)
                .containsExactlyElementsOf(explicit.messages(CONV).stream().map(Message::getText).toList());
        assertThat(messagesIn(clampedSessions, clamped.promptWindow(null))).extracting(Message::getText)
                .containsExactlyElementsOf(messagesIn(explicitSessions, explicit.promptWindow(null)).stream()
                        .map(Message::getText).toList());
    }

    private static List<Message> messagesIn(SessionService sessions, EventFilter promptWindow) {
        return sessions.getEvents(CONV, promptWindow.merge(EventFilter.active())).stream()
                .map(SessionEvent::getMessage).toList();
    }

    private ConversationMemory memoryWithHistoryLimit(int historyMaxMessages) {
        return new ConversationMemory(this.sessionService, DEFAULT_PROMPT_WINDOW, historyMaxMessages);
    }

    private List<Message> promptMessages(EventFilter promptWindow) {
        return this.sessionService.getEvents(CONV, promptWindow.merge(EventFilter.active())).stream()
                .map(SessionEvent::getMessage).toList();
    }

    private static List<Message> turns(int count) {
        List<Message> messages = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            messages.add(new UserMessage("u" + i));
            messages.add(new AssistantMessage("a" + i));
        }
        return messages;
    }

    private static ChatHistory historyWithWindow(Integer window) {
        return new ChatHistory(CONV, "t", 0L, 0L, "", null, new ChatExtraOptions(null, null, null, window),
                "Ollama", ChatToolPreferences.defaults(), ArrayList::new);
    }
}

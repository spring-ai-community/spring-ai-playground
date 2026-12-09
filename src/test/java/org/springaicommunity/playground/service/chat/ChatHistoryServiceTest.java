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

import org.springaicommunity.playground.SpringAiPlaygroundOptions;
import org.springaicommunity.playground.service.PersistenceExecutor;
import org.springaicommunity.playground.webui.chat.ChatView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.DefaultChatOptions;
import org.springframework.ai.chat.prompt.DefaultChatOptionsBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeoutException;

import static java.lang.Thread.sleep;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@SpringBootTest
@TestPropertySource(properties = {"spring.ai.playground.user-home=${java.io.tmpdir}"})
public class ChatHistoryServiceTest {

    @Autowired
    private ChatHistoryService chatHistoryService;

    @Autowired
    private ChatHistoryPersistenceService chatHistoryPersistenceService;

    @Autowired
    private PersistenceExecutor persistenceExecutor;

    @Autowired
    private SpringAiPlaygroundOptions playgroundOptions;

    @Autowired
    private ConversationMemory conversationMemory;

    private ChatOptions chatOptions;

    @BeforeEach
    public void setUp() {
        this.chatOptions = new DefaultChatOptionsBuilder().build();
        this.chatHistoryPersistenceService.clear();
    }

    @Test
    public void testCreateChatHistory() {
        String systemPrompt = "Test System Prompt";

        ChatHistory chatHistory = chatHistoryService.createChatHistory(systemPrompt, chatOptions);
        assertNotNull(chatHistory);
        assertEquals(systemPrompt, chatHistory.systemPrompt());
        assertEquals(chatOptions.getModel(), chatHistory.chatOptions().getModel());
        assertEquals(chatOptions.getTemperature(), chatHistory.chatOptions().getTemperature());
        assertEquals(chatOptions.getMaxTokens(), chatHistory.chatOptions().getMaxTokens());
        assertEquals(chatOptions.getTopP(), chatHistory.chatOptions().getTopP());
        assertEquals(chatOptions.getStopSequences(), chatHistory.chatOptions().getStopSequences());
        assertTrue(chatHistory.conversationId().startsWith("Chat-"));
        assertEquals(chatHistory.createTimestamp(), chatHistory.updateTimestamp());
        assertNull(chatHistory.title());
        assertTrue(conversationMemory.messages(chatHistory.conversationId()).isEmpty());
    }

    @Test
    public void testUpdateChatHistory() {
        ChatHistory chatHistory = chatHistoryService.createChatHistory("systemPrompt", chatOptions);
        this.conversationMemory.append(chatHistory.conversationId(), new UserMessage("User Message"));
        chatHistoryService.updateChatHistory(chatHistory);
        String updatedTitle = "Updated Title";
        ChatHistory newChatHistory = chatHistory.mutate("Updated Title", chatHistory.updateTimestamp());
        try {
            sleep(1);
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
        chatHistoryService.updateChatHistory(newChatHistory);
        ChatHistory updatedChatHistory = chatHistoryService.getChatHistoryList().stream()
                .filter(h -> h.conversationId().equals(newChatHistory.conversationId())).findFirst().orElseThrow();

        assertEquals(chatHistory.conversationId(), updatedChatHistory.conversationId());
        assertEquals(chatHistory.systemPrompt(), updatedChatHistory.systemPrompt());
        assertEquals(chatHistory.chatOptions(), updatedChatHistory.chatOptions());
        assertEquals(chatHistory.messagesSupplier(), updatedChatHistory.messagesSupplier());
        assertNull(chatHistory.title());
        assertEquals(updatedChatHistory.title(), updatedTitle);
        assertEquals(updatedChatHistory.createTimestamp(), chatHistory.createTimestamp());
        assertTrue(updatedChatHistory.updateTimestamp() > chatHistory.updateTimestamp());
    }

    @Test
    void testUpdateChatHistoryKeepsIncomingToolPreferencesOnTitledConversations() {
        ChatHistory chatHistory = chatHistoryService.createChatHistory("systemPrompt", chatOptions);
        this.conversationMemory.append(chatHistory.conversationId(), new UserMessage("User Message"));
        ChatHistory titled = chatHistoryService.updateChatHistory(chatHistory.mutate("Titled", 1L));

        ChatToolPreferences changed = ChatToolPreferences.defaults().withDynamicTools(true);
        chatHistoryService.updateChatHistory(titled.withToolPreferences(changed));

        ChatHistory reloaded = chatHistoryService.getChatHistory(chatHistory.conversationId());
        assertEquals("Titled", reloaded.title());
        assertTrue(reloaded.toolPreferences().dynamicTools());
    }

    @Test
    void testUpdateChatHistoryBeforeUserMessageCommitted() {
        // A stopped stream can commit before the user turn reaches chat memory; the conversation must
        // still be registered (fallback title) instead of throwing inside the cancel path.
        ChatHistory chatHistory = chatHistoryService.createChatHistory("systemPrompt", chatOptions);
        ChatHistory updated = chatHistoryService.updateChatHistory(chatHistory);

        assertNull(updated.title());
        assertTrue(chatHistoryService.getChatHistoryList().stream()
                .anyMatch(h -> h.conversationId().equals(chatHistory.conversationId())));
    }

    @Test
    void placeholderTitleIsReplacedOnceTheFirstUserMessageArrives() {
        ChatHistory chatHistory = chatHistoryService.createChatHistory("systemPrompt", chatOptions);
        ChatHistory placeholder = chatHistoryService.updateChatHistory(chatHistory);
        assertNull(placeholder.title());

        this.conversationMemory.append(chatHistory.conversationId(), new UserMessage("Summarize the handbook"));
        ChatHistory titled = chatHistoryService.updateChatHistory(placeholder);

        assertEquals("Summarize the handbo...", titled.title());
    }

    @Test
    void aSaveAfterDeleteDoesNotBringTheChatBack() {
        ChatHistory chatHistory = chatHistoryService.createChatHistory("systemPrompt", chatOptions);
        this.conversationMemory.append(chatHistory.conversationId(), new UserMessage("User Message"));
        ChatHistory titled = chatHistoryService.updateChatHistory(chatHistory);
        chatHistoryService.deleteChatHistory(titled, true);
        this.conversationMemory.append(chatHistory.conversationId(), new UserMessage("Late answer"));

        ChatHistory recommitted = chatHistoryService.updateChatHistory(titled);

        assertEquals(titled.title(), recommitted.title());
        assertTrue(chatHistoryService.isDeleted(chatHistory.conversationId()));
        assertFalse(chatHistoryService.getChatHistoryList().stream()
                .anyMatch(h -> h.conversationId().equals(chatHistory.conversationId())));
        assertThat(conversationMemory.messages(chatHistory.conversationId())).isEmpty();
    }

    @Test
    public void testGetChatHistoryList() {
        ChatHistory chatHistory = chatHistoryService.createChatHistory("systemPrompt", chatOptions);
        assertNull(chatHistoryService.getChatHistoryList().stream().filter(h -> h.conversationId().equals(chatHistory.conversationId()))
                .findFirst().orElse(null));
        this.conversationMemory.append(chatHistory.conversationId(), new UserMessage("User Message"));
        chatHistoryService.updateChatHistory(chatHistory);
        assertEquals("User Message",
                chatHistoryService.getChatHistoryList().stream().filter(h -> h.conversationId().equals(chatHistory.conversationId()))
                        .findFirst().orElseThrow().title());
    }

    @Test
    public void testDeleteChatHistory() {
        ChatHistory chatHistory = chatHistoryService.createChatHistory("To Delete", chatOptions);
        String conversationId = chatHistory.conversationId();

        chatHistoryService.deleteChatHistory(chatHistory, true);
        List<ChatHistory> historyList = chatHistoryService.getChatHistoryList();

        assertFalse(historyList.stream().anyMatch(h -> h.conversationId().equals(conversationId)));
    }

    @Test
    void deletingAChatForgetsItsConversationMemory() {
        ChatHistory chatHistory = chatHistoryService.createChatHistory("systemPrompt", chatOptions);
        String conversationId = chatHistory.conversationId();
        conversationMemory.append(conversationId, new UserMessage("remember me"));
        chatHistoryService.updateChatHistory(chatHistory);

        chatHistoryService.deleteChatHistory(chatHistory, true);

        assertThat(conversationMemory.messages(conversationId)).isEmpty();
    }

    @Test
    void reloadingADeletedChatIdDoesNotBringBackItsOldTurns() {
        String conversationId = "Chat-" + UUID.randomUUID();
        chatHistoryService.putIfAbsentChatHistory(savedChat(conversationId, List.of(new UserMessage("old turn"))));
        chatHistoryService.deleteChatHistory(chatHistoryService.getChatHistory(conversationId), true);

        chatHistoryService.putIfAbsentChatHistory(savedChat(conversationId, List.of(new UserMessage("fresh turn"))));

        assertThat(conversationMemory.messages(conversationId)).extracting(Message::getText)
                .containsExactly("fresh turn");
    }

    @Test
    void loadingTheSameSavedChatTwiceKeepsOneCopyOfItsTurns() {
        String conversationId = "Chat-" + UUID.randomUUID();
        List<Message> savedTurns = List.of(new UserMessage("question"), new AssistantMessage("answer"));

        chatHistoryService.putIfAbsentChatHistory(savedChat(conversationId, savedTurns));
        chatHistoryService.putIfAbsentChatHistory(savedChat(conversationId, savedTurns));

        assertThat(conversationMemory.messages(conversationId)).extracting(Message::getText)
                .containsExactly("question", "answer");
        assertThat(chatHistoryService.getChatHistory(conversationId).messagesSupplier().get()).hasSize(2);
    }

    @Test
    void testChatHistoryEvents() {
        PropertyChangeListener listener = mock(PropertyChangeListener.class);
        PropertyChangeSupport chatHistoryChangeSupport = new PropertyChangeSupport(this);
        chatHistoryChangeSupport.addPropertyChangeListener(listener);

        ChatHistory chatHistory = chatHistoryService.createChatHistory("systemPrompt", chatOptions);
        String conversationId = chatHistory.conversationId();
        conversationMemory.append(conversationId, new UserMessage("User Message"));
        chatHistoryChangeSupport.firePropertyChange(ChatView.CHAT_HISTORY_CHANGE_EVENT, null, conversationId);

        chatHistoryService.updateChatHistory(chatHistory.mutate("", System.currentTimeMillis()));

        chatHistoryService.deleteChatHistory(chatHistory, true);
        chatHistoryChangeSupport.firePropertyChange(ChatView.CHAT_HISTORY_EMPTY_EVENT, null, conversationId);

        chatHistoryChangeSupport.firePropertyChange(ChatView.CHAT_HISTORY_SELECT_EVENT, null, conversationId);

        ArgumentCaptor<PropertyChangeEvent> eventCaptor = ArgumentCaptor.forClass(PropertyChangeEvent.class);
        verify(listener, times(3)).propertyChange(eventCaptor.capture());

        List<PropertyChangeEvent> events = eventCaptor.getAllValues();

        assertTrue(events.stream().anyMatch(
                e -> e.getPropertyName().equals(ChatView.CHAT_HISTORY_CHANGE_EVENT) && e.getOldValue() == null &&
                        e.getNewValue().equals(conversationId)));

        assertTrue(events.stream().anyMatch(
                e -> e.getPropertyName().equals(ChatView.CHAT_HISTORY_SELECT_EVENT) && e.getOldValue() == null &&
                        e.getNewValue().equals(conversationId)));

        assertTrue(events.stream().anyMatch(
                e -> e.getPropertyName().equals(ChatView.CHAT_HISTORY_EMPTY_EVENT) && e.getOldValue() == null &&
                        e.getNewValue().equals(conversationId)));

    }

    @Test
    void testUpdateChatHistory_persistsAsync() throws InterruptedException, TimeoutException {
        ChatHistory chatHistory = chatHistoryService.createChatHistory("systemPrompt", chatOptions);
        conversationMemory.append(chatHistory.conversationId(), new UserMessage("hi"));

        chatHistoryService.updateChatHistory(chatHistory);
        persistenceExecutor.awaitCompletion(Duration.ofSeconds(2));

        Path expected = chatHistoryPersistenceService.getSaveDir().resolve(chatHistory.conversationId() + ".json");
        assertThat(expected).exists();

        chatHistoryService.deleteChatHistory(chatHistory, true);
        persistenceExecutor.awaitCompletion(Duration.ofSeconds(2));

        assertThat(expected).doesNotExist();
    }

    @Test
    void conversationMemoryKeepsFullHistoryBeyondTheOldTenMessageCap() {
        ChatHistory chatHistory = chatHistoryService.createChatHistory("systemPrompt", chatOptions);
        String conversationId = chatHistory.conversationId();
        for (int i = 0; i < 30; i++)
            conversationMemory.append(conversationId, new UserMessage("m" + i));

        assertThat(conversationMemory.messages(conversationId)).hasSize(30);
    }

    @Test
    void perChatMemoryWindowSurvivesSaveAndReload() throws Exception {
        ChatHistory chatHistory = chatHistoryService.createChatHistory("systemPrompt", chatOptions,
                new ChatExtraOptions(null, null, null, 5));
        conversationMemory.append(chatHistory.conversationId(), new UserMessage("hi"));
        chatHistoryService.updateChatHistory(chatHistory);
        persistenceExecutor.awaitCompletion(Duration.ofSeconds(2));

        ChatHistory reloaded = chatHistoryPersistenceService.loads().stream()
                .filter(h -> h.conversationId().equals(chatHistory.conversationId())).findFirst().orElseThrow();

        assertThat(reloaded.extraOptions().memoryWindow()).isEqualTo(5);
    }

    private static ChatHistory savedChat(String conversationId, List<Message> savedTurns) {
        long now = System.currentTimeMillis();
        return new ChatHistory(conversationId, "Saved", now, now, "systemPrompt",
                (DefaultChatOptions) ChatOptions.builder().build(), () -> savedTurns);
    }
}
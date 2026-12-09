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

import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.session.CreateSessionRequest;
import org.springframework.ai.session.EventFilter;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.compaction.CompactionStrategy;
import org.springframework.ai.session.compaction.CompactionTrigger;
import org.springframework.ai.session.compaction.WindowCompactionStrategy;

import java.util.List;

public class ConversationMemory {

    private final SessionService sessionService;
    private final int defaultPromptWindow;
    private final CompactionTrigger historyLimitTrigger;
    private final CompactionStrategy newestHistoryStrategy;

    public ConversationMemory(SessionService sessionService, int defaultPromptWindow, int historyMaxMessages) {
        this.sessionService = sessionService;
        this.defaultPromptWindow = Math.max(1, defaultPromptWindow);
        int historyLimit = Math.max(1, historyMaxMessages);
        this.historyLimitTrigger = request -> request.events().size() > historyLimit;
        this.newestHistoryStrategy = WindowCompactionStrategy.builder().lastEvents(historyLimit).build();
    }

    public List<Message> messages(String conversationId) {
        return this.sessionService.getActiveMessages(conversationId);
    }

    public void restore(String conversationId, List<Message> messages) {
        forget(conversationId);
        openSession(conversationId);
        messages.forEach(message -> this.sessionService.appendMessage(conversationId, message));
        trimToHistoryLimit(conversationId);
    }

    public void append(String conversationId, Message message) {
        openSession(conversationId);
        this.sessionService.appendMessage(conversationId, message);
    }

    public void forget(String conversationId) {
        this.sessionService.delete(conversationId);
    }

    public void trimToHistoryLimit(String conversationId) {
        if (this.sessionService.findById(conversationId) == null) return;
        if (this.sessionService.compact(conversationId, this.historyLimitTrigger, this.newestHistoryStrategy)
                .isUnchanged()) return;
        dropCompactedEvents(conversationId);
    }

    private synchronized void dropCompactedEvents(String conversationId) {
        long version = this.sessionService.getEventVersion(conversationId);
        List<Message> kept = List.copyOf(messages(conversationId));
        if (this.sessionService.getEventVersion(conversationId) != version) return;
        forget(conversationId);
        openSession(conversationId);
        kept.forEach(message -> this.sessionService.appendMessage(conversationId, message));
    }

    public EventFilter promptWindow(ChatHistory chatHistory) {
        return EventFilter.lastN(promptWindowSize(chatHistory));
    }

    private int promptWindowSize(ChatHistory chatHistory) {
        if (chatHistory == null || chatHistory.extraOptions() == null) return this.defaultPromptWindow;
        Integer window = chatHistory.extraOptions().memoryWindow();
        return window == null || window <= 0 ? this.defaultPromptWindow : window;
    }

    private void openSession(String conversationId) {
        this.sessionService.findOrCreate(CreateSessionRequest.builder().id(conversationId).build());
    }
}

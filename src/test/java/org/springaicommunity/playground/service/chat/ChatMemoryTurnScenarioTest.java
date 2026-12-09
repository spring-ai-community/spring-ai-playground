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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springaicommunity.playground.service.vectorstore.OfflineEtlPipelineService;
import org.springaicommunity.playground.service.vectorstore.RagPipeline;
import org.springaicommunity.playground.service.vectorstore.RagPipelineService;
import org.springaicommunity.playground.service.vectorstore.VectorStoreDocumentInfo;
import org.springaicommunity.playground.service.vectorstore.VectorStoreService;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.DefaultChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.content.Media;
import org.springframework.ai.document.Document;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.util.MimeType;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class ChatMemoryTurnScenarioTest {

    private static final String SYSTEM_PROMPT = "System prompt";
    private static final String RETRIEVED_CHUNK = "RETRIEVED-CHUNK-MARK";

    @Autowired
    ChatService chatService;

    @Autowired
    ConversationMemory conversationMemory;

    @Autowired
    RagPipelineService ragPipelineService;

    @Autowired
    OfflineEtlPipelineService offlineEtlPipelineService;

    @MockitoBean
    ChatModel chatModel;

    @MockitoBean
    VectorStore vectorStore;

    private final List<String> conversationIds = new ArrayList<>();
    private final List<String> pipelineIds = new ArrayList<>();
    private final List<VectorStoreDocumentInfo> documents = new ArrayList<>();

    @BeforeEach
    void stubModelAndStore() {
        lenient().when(this.chatModel.getOptions()).thenReturn(ToolCallingChatOptions.builder().build());
        lenient().when(this.vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());
    }

    @AfterEach
    void cleanUp() {
        this.conversationIds.forEach(this.conversationMemory::forget);
        this.pipelineIds.forEach(this.ragPipelineService::deleteById);
        this.documents.forEach(this.offlineEtlPipelineService::deleteDocumentInfo);
    }

    @Test
    void secondTurnSendsTheFirstTurnToTheModelAndBothAreRemembered() {
        ChatHistory chat = newChat(null);
        when(this.chatModel.stream(any(Prompt.class))).thenReturn(textReply("first answer"))
                .thenReturn(textReply("second answer"));

        send(chat, "first question");
        send(chat, "second question");

        assertThat(conversationTexts(streamedPrompts().get(1)))
                .containsExactly("first question", "first answer", "second question");
        assertThat(rememberedTexts(chat))
                .containsExactly("first question", "first answer", "second question", "second answer");
    }

    @Test
    void answerStreamedInChunksIsRememberedAsOneMessage() {
        ChatHistory chat = newChat(null);
        when(this.chatModel.stream(any(Prompt.class))).thenReturn(Flux.just(chunk("Hel"), chunk("lo")));

        String answer = send(chat, "greet me");

        assertThat(answer).isEqualTo("Hello");
        assertThat(rememberedTexts(chat)).containsExactly("greet me", "Hello");
    }

    @Test
    void memoryWindowLimitsAStreamedTurnToo() {
        ChatHistory chat = newChat(2);
        this.conversationMemory.restore(chat.conversationId(), turns(6));
        when(this.chatModel.stream(any(Prompt.class))).thenReturn(textReply("answer"));

        send(chat, "new question");

        assertThat(conversationTexts(streamedPrompts().getFirst())).containsExactly("u5", "a5", "new question");
        assertThat(rememberedTexts(chat)).hasSize(14).endsWith("new question", "answer");
    }

    @Test
    void streamedToolRoundReturnsToTheModelButOnlyTheQuestionAndFinalAnswerAreRemembered() {
        ChatHistory chat = newChat(null);
        ToolCallback probe = probeCallback("memoryStreamProbe");
        when(this.chatModel.stream(any(Prompt.class))).thenReturn(Flux.just(toolCall("memoryStreamProbe")))
                .thenReturn(textReply("final answer")).thenReturn(textReply("next answer"));

        send(chat, "use the tool", List.of(probe));
        send(chat, "what next", List.of(probe));

        List<Prompt> prompts = streamedPrompts();
        assertThat(prompts).hasSize(3);
        assertThat(conversationTypes(prompts.get(1)))
                .containsExactly(MessageType.USER, MessageType.ASSISTANT, MessageType.TOOL);
        assertThat(conversationTexts(prompts.get(2))).containsExactly("use the tool", "final answer", "what next");
        assertThat(rememberedTexts(chat))
                .containsExactly("use the tool", "final answer", "what next", "next answer");
        assertThat(this.conversationMemory.messages(chat.conversationId())).extracting(Message::getMessageType)
                .containsOnly(MessageType.USER, MessageType.ASSISTANT);
    }

    @Test
    void blockingToolRoundRemembersOnlyTheQuestionAndFinalAnswer() {
        ChatHistory chat = newChat(null);
        ToolCallback probe = probeCallback("memoryCallProbe");
        when(this.chatModel.call(any(Prompt.class)))
                .thenReturn(new ChatResponse(List.of(new Generation(toolCallMessage("memoryCallProbe")))))
                .thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage("final answer")))));

        String answer = this.chatService.call(chat, "use the tool", null, List.of(probe), message -> { });

        ArgumentCaptor<Prompt> sentPrompts = ArgumentCaptor.forClass(Prompt.class);
        verify(this.chatModel, atLeastOnce()).call(sentPrompts.capture());
        assertThat(answer).isEqualTo("final answer");
        assertThat(sentPrompts.getAllValues()).hasSize(2);
        assertThat(conversationTypes(sentPrompts.getAllValues().get(1)))
                .containsExactly(MessageType.USER, MessageType.ASSISTANT, MessageType.TOOL);
        assertThat(rememberedTexts(chat)).containsExactly("use the tool", "final answer");
    }

    @Test
    void retrievalAugmentsTheModelPromptButTheQuestionIsRememberedAsTyped() {
        ChatHistory chat = newChat(null);
        RagPipeline pipeline = pipelineOverOneDocument("memory-rag");
        when(this.chatModel.stream(any(Prompt.class))).thenReturn(textReply("grounded answer"))
                .thenReturn(textReply("follow-up answer"));

        this.chatService.stream(chat, "what does the document say", pipeline.id(), null, null, null,
                message -> { }, null).toStream().collect(Collectors.joining());
        send(chat, "and then");

        List<Prompt> prompts = streamedPrompts();
        assertThat(conversationTexts(prompts.getFirst()).getLast()).contains(RETRIEVED_CHUNK)
                .contains("what does the document say");
        assertThat(conversationTexts(prompts.get(1)))
                .containsExactly("what does the document say", "grounded answer", "and then");
        assertThat(rememberedTexts(chat))
                .containsExactly("what does the document say", "grounded answer", "and then", "follow-up answer");
    }

    @Test
    void failedTurnKeepsTheQuestionAndTheNextTurnStillWorks() {
        ChatHistory chat = newChat(null);
        when(this.chatModel.stream(any(Prompt.class)))
                .thenReturn(Flux.error(new IllegalStateException("model down")))
                .thenReturn(textReply("recovered answer"));

        assertThatThrownBy(() -> send(chat, "lost question")).isInstanceOf(RuntimeException.class);
        assertThat(rememberedTexts(chat)).containsExactly("lost question");

        send(chat, "retry question");

        assertThat(conversationTexts(streamedPrompts().get(1))).containsExactly("lost question", "retry question");
        assertThat(rememberedTexts(chat)).containsExactly("lost question", "retry question", "recovered answer");
    }

    @Test
    void stoppedTurnKeepsItsPartialAnswerForTheNextTurn() {
        ChatHistory chat = newChat(null);
        when(this.chatModel.stream(any(Prompt.class))).thenReturn(Flux.concat(textReply("partial"), Flux.never()))
                .thenReturn(textReply("full answer"));

        String firstChunk = this.chatService.stream(chat, "long question", null, null, null, null, null, null)
                .blockFirst(Duration.ofSeconds(10));
        send(chat, "go on");

        assertThat(firstChunk).isEqualTo("partial");
        assertThat(conversationTexts(streamedPrompts().get(1))).containsExactly("long question", "partial", "go on");
        assertThat(rememberedTexts(chat)).containsExactly("long question", "partial", "go on", "full answer");
    }

    @Test
    void answerWithoutTextStillClosesTheTurn() {
        ChatHistory chat = newChat(null);
        when(this.chatModel.stream(any(Prompt.class))).thenReturn(textReply(""));

        send(chat, "say nothing");

        assertThat(this.conversationMemory.messages(chat.conversationId())).extracting(Message::getMessageType)
                .containsExactly(MessageType.USER, MessageType.ASSISTANT);
    }

    @Test
    void imageReferencesAndUsageLandOnTheRememberedQuestion() {
        ChatHistory chat = newChat(null);
        Media image = Media.builder().id("abc123").name("photo.jpg").mimeType(MimeType.valueOf("image/jpeg"))
                .data(new byte[] {1}).build();
        when(this.chatModel.stream(any(Prompt.class))).thenReturn(Flux.just(
                new ChatResponse(List.of(new Generation(new AssistantMessage("a photo"))),
                        ChatResponseMetadata.builder().model("probe-model").usage(new DefaultUsage(7, 5)).build())));

        this.chatService.stream(chat, "what is this", null, null, null, null, null, null, null, null, null, null,
                null, null, List.of(image)).toStream().collect(Collectors.joining());

        Map<String, Object> questionMetadata =
                this.conversationMemory.messages(chat.conversationId()).getFirst().getMetadata();
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(questionMetadata)
                .containsKeys(ChatService.USER_IMAGES, ChatService.CHAT_META));
        assertThat(((ChatService.ChatMeta) questionMetadata.get(ChatService.CHAT_META)).usage().getTotalTokens())
                .isEqualTo(12);
    }

    @Test
    void systemMessageSavedByAnOlderVersionIsSentAheadOfTheConversationAndNeverStoredAgain() {
        ChatHistory chat = newChat(null);
        List<Message> saved = new ArrayList<>();
        saved.add(new SystemMessage("legacy system"));
        saved.addAll(turns(1));
        this.conversationMemory.restore(chat.conversationId(), saved);
        when(this.chatModel.stream(any(Prompt.class))).thenReturn(textReply("answer"));

        send(chat, "new question");

        List<Message> sent = streamedPrompts().getFirst().getInstructions();
        List<String> systemTexts = sent.stream().filter(SystemMessage.class::isInstance).map(Message::getText)
                .toList();
        assertThat(systemTexts).containsExactly("legacy system", SYSTEM_PROMPT);
        assertThat(sent.subList(0, systemTexts.size())).allMatch(SystemMessage.class::isInstance);
        assertThat(conversationTexts(streamedPrompts().getFirst())).containsExactly("u0", "a0", "new question");
        assertThat(this.conversationMemory.messages(chat.conversationId()))
                .filteredOn(SystemMessage.class::isInstance).hasSize(1);
    }

    @Test
    void conversationsDoNotLeakIntoEachOther() {
        ChatHistory firstChat = newChat(null);
        ChatHistory secondChat = newChat(null);
        when(this.chatModel.stream(any(Prompt.class))).thenReturn(textReply("answer"));

        send(firstChat, "first chat question");
        send(secondChat, "second chat question");

        assertThat(conversationTexts(streamedPrompts().get(1))).containsExactly("second chat question");
        assertThat(rememberedTexts(firstChat)).containsExactly("first chat question", "answer");
        assertThat(rememberedTexts(secondChat)).containsExactly("second chat question", "answer");
    }

    private ChatHistory newChat(Integer memoryWindow) {
        String conversationId = "memory-scenario-" + UUID.randomUUID();
        this.conversationIds.add(conversationId);
        long now = System.currentTimeMillis();
        return new ChatHistory(conversationId, "Memory scenario", now, now, SYSTEM_PROMPT,
                (DefaultChatOptions) ChatOptions.builder().build(),
                new ChatExtraOptions(null, null, null, memoryWindow), "Ollama", ChatToolPreferences.defaults(),
                () -> this.conversationMemory.messages(conversationId));
    }

    private String send(ChatHistory chat, String prompt) {
        return send(chat, prompt, null);
    }

    private String send(ChatHistory chat, String prompt, List<ToolCallback> toolCallbacks) {
        return this.chatService.stream(chat, prompt, null, null, toolCallbacks, message -> { }, null, null)
                .toStream().collect(Collectors.joining());
    }

    private RagPipeline pipelineOverOneDocument(String name) {
        VectorStoreDocumentInfo document = this.offlineEtlPipelineService.loadDocument(name + ".txt", name, null,
                false, List.of(new Document(RETRIEVED_CHUNK + " body")));
        this.documents.add(document);
        RagPipeline pipeline = this.ragPipelineService.create(name, null, List.of(document.docInfoId()), null,
                new RagPipeline.RetrievalConfig(null, 3, 0.5d), null, null);
        this.pipelineIds.add(pipeline.id());
        when(this.vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(new Document(
                RETRIEVED_CHUNK + " retrieved body", Map.of(VectorStoreService.DOC_INFO_ID, document.docInfoId()))));
        return pipeline;
    }

    private List<Prompt> streamedPrompts() {
        ArgumentCaptor<Prompt> sentPrompts = ArgumentCaptor.forClass(Prompt.class);
        verify(this.chatModel, atLeastOnce()).stream(sentPrompts.capture());
        return sentPrompts.getAllValues();
    }

    private List<String> rememberedTexts(ChatHistory chat) {
        return this.conversationMemory.messages(chat.conversationId()).stream().map(Message::getText).toList();
    }

    private static List<String> conversationTexts(Prompt prompt) {
        return prompt.getInstructions().stream().filter(message -> !(message instanceof SystemMessage))
                .map(Message::getText).toList();
    }

    private static List<MessageType> conversationTypes(Prompt prompt) {
        return prompt.getInstructions().stream().filter(message -> !(message instanceof SystemMessage))
                .map(Message::getMessageType).toList();
    }

    private static List<Message> turns(int count) {
        List<Message> messages = new ArrayList<>();
        for (int turn = 0; turn < count; turn++) {
            messages.add(new UserMessage("u" + turn));
            messages.add(new AssistantMessage("a" + turn));
        }
        return messages;
    }

    private static ToolCallback probeCallback(String name) {
        ToolCallback callback = mock(ToolCallback.class);
        lenient().when(callback.getToolDefinition()).thenReturn(ToolDefinition.builder().name(name)
                .description("memory probe").inputSchema("{\"type\":\"object\",\"properties\":{}}").build());
        lenient().when(callback.getToolMetadata()).thenReturn(ToolMetadata.builder().returnDirect(false).build());
        lenient().when(callback.call(anyString(), any())).thenReturn("{\"ok\":true}");
        lenient().when(callback.call(anyString())).thenReturn("{\"ok\":true}");
        return callback;
    }

    private static Flux<ChatResponse> textReply(String text) {
        return Flux.just(chunk(text));
    }

    private static ChatResponse chunk(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }

    private static ChatResponse toolCall(String toolName) {
        return new ChatResponse(List.of(new Generation(toolCallMessage(toolName))));
    }

    private static AssistantMessage toolCallMessage(String toolName) {
        return AssistantMessage.builder().content("")
                .toolCalls(List.of(new AssistantMessage.ToolCall("call-1", "function", toolName, "{}"))).build();
    }
}

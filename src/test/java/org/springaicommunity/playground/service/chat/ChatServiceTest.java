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

import tools.jackson.databind.ObjectMapper;
import com.openai.core.JsonValue;
import com.openai.models.chat.completions.ChatCompletionChunk;
import org.mockito.ArgumentCaptor;
import org.springaicommunity.playground.SpringAiPlaygroundOptions;
import org.springaicommunity.playground.config.AbsentModelFallbackConfig;
import org.springaicommunity.playground.service.SpringAiPlaygroundRagAdvisor;
import org.springaicommunity.playground.service.tool.FileUploadHandler;
import org.springaicommunity.playground.service.tool.HumanQuestionHandler;
import org.springaicommunity.playground.service.tool.ImageReferenceHandler;
import org.springaicommunity.playground.service.vectorstore.OfflineEtlPipelineService;
import org.springaicommunity.playground.service.vectorstore.RagPipeline;
import org.springaicommunity.playground.service.vectorstore.RagPipelineService;
import org.springaicommunity.playground.service.vectorstore.VectorStoreDocumentInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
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
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "spring.ai.playground.chat.models=gpt-5-nano, gpt-5-mini"
})
class ChatServiceTest {
    @Autowired
    ChatService chatService;

    @Autowired
    RagPipelineService ragPipelineService;

    @Autowired
    OfflineEtlPipelineService offlineEtlPipelineService;

    @Autowired
    ConversationMemory conversationMemory;

    @MockitoBean
    ChatModel chatModel;

    @MockitoBean
    VectorStore vectorStore;

    @BeforeEach
    void stubModelOptions() {
        lenient().when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
        lenient().when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());
    }

    @Test
    void testStream() {
        long timestamp = System.currentTimeMillis();
        ChatHistory chatHistory = new ChatHistory("test-chat", "Test Chat", timestamp, timestamp, "System prompt",
                (DefaultChatOptions) ChatOptions.builder().build(), () -> List.of(new UserMessage("Test Chat")));
        String prompt = "Hello World";

        when(chatModel.stream(any(Prompt.class))).thenReturn(
                Flux.just(new ChatResponse(List.of(new Generation(new AssistantMessage(prompt))))));

        assertEquals(prompt, chatService.stream(chatHistory, "Test Chat", null, null, null, null, null,
                        null).toStream()
                .collect(Collectors.joining()));
        RagPipeline pipeline = this.ragPipelineService.create("test-pipeline", null, List.of("a", "b"),
                null, null, null, null);
        try {
            List<Object> ragProcessMessages = new ArrayList<>();
            assertEquals(prompt,
                    chatService.stream(chatHistory, "Test Chat", pipeline.id(), null, null, null,
                            ragProcessMessages::add, null).toStream().collect(Collectors.joining()));
            assertFalse(ragProcessMessages.isEmpty());
            String firstRagMessage = ragProcessMessages.get(0).toString();
            assertTrue(firstRagMessage.startsWith("Running RAG pipeline `test-pipeline`..."));
            assertTrue(firstRagMessage.contains("- Query: `Test Chat`"));
            assertTrue(firstRagMessage.contains("- Scope: 2 selected documents"));
            assertTrue(firstRagMessage.contains("- Stages: "));
            assertTrue(ragProcessMessages.stream().map(Object::toString)
                    .anyMatch(message -> message.startsWith("`retrieve`")));
            assertEquals(SpringAiPlaygroundRagAdvisor.RAG_SEARCH_COMPLETED_MESSAGE,
                    ragProcessMessages.get(ragProcessMessages.size() - 1));
        } finally {
            this.ragPipelineService.deleteById(pipeline.id());
        }
    }

    @Test
    void testStreamEmitsRoundUsage() {
        long timestamp = System.currentTimeMillis();
        ChatHistory chatHistory = new ChatHistory("test-chat", "Test Chat", timestamp, timestamp, "System prompt",
                (DefaultChatOptions) ChatOptions.builder().build(), () -> List.of(new UserMessage("Test Chat")));
        String prompt = "Hello World";
        ChatResponse roundEnd = new ChatResponse(List.of(new Generation(new AssistantMessage(prompt))),
                ChatResponseMetadata.builder().usage(new DefaultUsage(11, 320)).build());
        when(chatModel.stream(any(Prompt.class))).thenReturn(Flux.just(roundEnd));

        List<ChatService.RoundUsage> rounds = new ArrayList<>();
        chatService.stream(chatHistory, "Test Chat", null, null, null, null, null, null, rounds::add, null, null,
                null, null, null, List.of()).toStream().collect(Collectors.joining());

        assertEquals(1, rounds.size());
        ChatService.RoundUsage round = rounds.get(0);
        assertEquals(11, round.promptTokens());
        assertEquals(320, round.completionTokens());
        assertEquals(331, round.totalTokens());
        assertFalse(round.toolCallRound());
        assertFalse(round.thinkRound());
    }

    @Test
    void testStreamSurfacesThinkingFromReasoningContentMetadata() {
        long timestamp = System.currentTimeMillis();
        ChatHistory chatHistory = new ChatHistory("think-chat", "Think Chat", timestamp, timestamp, "System prompt",
                (DefaultChatOptions) ChatOptions.builder().build(), () -> List.of(new UserMessage("Think Chat")));
        AssistantMessage reasoned = AssistantMessage.builder().content("answer")
                .properties(Map.of("reasoningContent", "chain of thought")).build();
        ChatResponse response = new ChatResponse(List.of(new Generation(reasoned)),
                ChatResponseMetadata.builder().usage(new DefaultUsage(7, 3)).build());
        when(chatModel.stream(any(Prompt.class))).thenReturn(Flux.just(response));

        List<Object> thinking = new ArrayList<>();
        List<ChatService.RoundUsage> rounds = new ArrayList<>();
        String joined = chatService.stream(chatHistory, "Think Chat", null, null, null, null, null,
                thinking::add, rounds::add, null, null, null, null, null, List.of())
                .toStream().collect(Collectors.joining());

        assertEquals("answer", joined);
        assertEquals(List.of("chain of thought"), thinking);
        assertEquals(1, rounds.size());
        assertTrue(rounds.get(0).thinkRound());
    }

    @Test
    void testStreamExtractsThinkingFromOpenAiChunkChoice() {
        long timestamp = System.currentTimeMillis();
        ChatHistory chatHistory = new ChatHistory("chunk-chat", "Chunk Chat", timestamp, timestamp, "System prompt",
                (DefaultChatOptions) ChatOptions.builder().build(), () -> List.of(new UserMessage("Chunk Chat")));
        ChatCompletionChunk.Choice.Delta delta = ChatCompletionChunk.Choice.Delta.builder()
                .putAdditionalProperty("reasoning",
                        JsonValue.from(List.of("step one", Map.of("reasoning_content", "step two"))))
                .build();
        ChatCompletionChunk.Choice choice = ChatCompletionChunk.Choice.builder()
                .index(0L).delta(delta).finishReason(Optional.empty()).build();
        AssistantMessage viaChunk = AssistantMessage.builder().content("answer")
                .properties(Map.of("chunkChoice", choice)).build();
        when(chatModel.stream(any(Prompt.class))).thenReturn(
                Flux.just(new ChatResponse(List.of(new Generation(viaChunk)))));

        List<Object> thinking = new ArrayList<>();
        chatService.stream(chatHistory, "Chunk Chat", null, null, null, null, null,
                thinking::add, null, null, null, null, null, null, List.of())
                .toStream().collect(Collectors.joining());

        assertEquals(List.of("step one\nstep two"), thinking);
    }

    @Test
    void testCancelledStreamCommitsPartialAndCancelsPendingInteractions() {
        long timestamp = System.currentTimeMillis();
        ChatHistory chatHistory = new ChatHistory("cancel-chat", "Cancel Chat", timestamp, timestamp, "System prompt",
                (DefaultChatOptions) ChatOptions.builder().build(), () -> List.of(new UserMessage("Cancel Chat")));
        when(chatModel.stream(any(Prompt.class))).thenReturn(Flux.concat(
                Flux.just(new ChatResponse(List.of(new Generation(new AssistantMessage("partial"))))),
                Flux.never()));
        HumanQuestionHandler humanQuestionHandler = mock(HumanQuestionHandler.class);
        FileUploadHandler fileUploadHandler = mock(FileUploadHandler.class);
        ImageReferenceHandler imageReferenceHandler = mock(ImageReferenceHandler.class);

        String first = chatService.stream(chatHistory, "Cancel Chat", null, null, null, null, null, null, null,
                null, humanQuestionHandler, fileUploadHandler, imageReferenceHandler, null, List.of())
                .blockFirst(Duration.ofSeconds(10));

        assertEquals("partial", first);
        verify(humanQuestionHandler).cancelPending();
        verify(fileUploadHandler).cancelPending();
        verify(imageReferenceHandler).cancelPending();
        assertTrue(conversationMemory.messages("cancel-chat").stream()
                .anyMatch(message -> MessageType.ASSISTANT.equals(message.getMessageType())
                        && "partial".equals(message.getText())));
    }

    @Test
    void testStreamCommitsHistoryWhenBeforeHistoryCommitThrows() throws InterruptedException {
        long timestamp = System.currentTimeMillis();
        ChatHistory chatHistory = new ChatHistory("detached-chat", "Detached Chat", timestamp, timestamp,
                "System prompt", (DefaultChatOptions) ChatOptions.builder().build(),
                () -> List.of(new UserMessage("Detached Chat")));
        when(chatModel.stream(any(Prompt.class))).thenReturn(
                Flux.just(new ChatResponse(List.of(new Generation(new AssistantMessage("answer"))))));
        CountDownLatch committed = new CountDownLatch(1);

        Flux<String> stream = chatService.stream(chatHistory, "Detached Chat", null, history -> committed.countDown(),
                null, null, null, null, null, signalType -> {
                    throw new IllegalStateException("UI detached");
                }, null, null, null, null, List.of());

        assertEquals("answer", stream.collect(Collectors.joining()).block(Duration.ofSeconds(10)));
        assertTrue(committed.await(5, TimeUnit.SECONDS));
    }

    @Test
    void testApplyImageRefsToLastUserMessage() {
        long timestamp = System.currentTimeMillis();
        UserMessage userMessage = new UserMessage("look at this");
        ChatHistory chatHistory = new ChatHistory("test-chat", "Test Chat", timestamp, timestamp, "System prompt",
                (DefaultChatOptions) ChatOptions.builder().build(),
                () -> List.of(userMessage, new AssistantMessage("ok")));
        Media media = Media.builder().id("abc123").name("photo.jpg")
                .mimeType(MimeType.valueOf("image/jpeg")).data(new byte[] {1}).build();

        ChatService.applyImageRefsToLastUserMessage(chatHistory, List.of(media));

        Object refs = userMessage.getMetadata().get(ChatService.USER_IMAGES);
        assertTrue(refs instanceof List<?>);
        Map<?, ?> ref = (Map<?, ?>) ((List<?>) refs).get(0);
        assertEquals("abc123", ref.get(ChatService.USER_IMAGE_HASH));
        assertEquals("photo.jpg", ref.get(ChatService.USER_IMAGE_FILE_NAME));
        assertEquals("image/jpeg", ref.get(ChatService.USER_IMAGE_MIME_TYPE));
    }

    @Test
    void testApplyImageRefsSkipsWhenNoMedia() {
        long timestamp = System.currentTimeMillis();
        UserMessage userMessage = new UserMessage("plain text");
        ChatHistory chatHistory = new ChatHistory("test-chat", "Test Chat", timestamp, timestamp, "System prompt",
                (DefaultChatOptions) ChatOptions.builder().build(), () -> List.of(userMessage));

        ChatService.applyImageRefsToLastUserMessage(chatHistory, List.of());
        ChatService.applyImageRefsToLastUserMessage(chatHistory, null);

        assertFalse(userMessage.getMetadata().containsKey(ChatService.USER_IMAGES));
    }

    @Test
    void testCall() {
        long timestamp = System.currentTimeMillis();
        String prompt = "Hello World";
        ChatHistory chatHistory = new ChatHistory("test-chat", "Test Chat", timestamp, timestamp, "System prompt",
                (DefaultChatOptions) ChatOptions.builder().build(), () -> List.of(new UserMessage(prompt)));

        when(chatModel.call(any(Prompt.class))).thenReturn(
                new ChatResponse(List.of(new Generation(new AssistantMessage(prompt)))));

        assertEquals(prompt, chatService.call(chatHistory, prompt, null, null, null));
    }

    @Test
    void onlyTheChatsMemoryWindowOfEarlierMessagesReachesTheModelAndTheTurnIsRemembered() {
        String conversationId = "window-chat";
        long timestamp = System.currentTimeMillis();
        List<Message> earlierTurns = new ArrayList<>();
        for (int turn = 0; turn < 6; turn++) {
            earlierTurns.add(new UserMessage("u" + turn));
            earlierTurns.add(new AssistantMessage("a" + turn));
        }
        conversationMemory.restore(conversationId, earlierTurns);
        ChatHistory chatHistory = new ChatHistory(conversationId, "Window Chat", timestamp, timestamp,
                "System prompt", (DefaultChatOptions) ChatOptions.builder().build(),
                new ChatExtraOptions(null, null, null, 2), "Ollama", ChatToolPreferences.defaults(),
                () -> conversationMemory.messages(conversationId));
        when(chatModel.call(any(Prompt.class))).thenReturn(
                new ChatResponse(List.of(new Generation(new AssistantMessage("answer")))));

        chatService.call(chatHistory, "new question", null, null, null);

        ArgumentCaptor<Prompt> sentPrompt = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel).call(sentPrompt.capture());
        assertThat(sentPrompt.getValue().getInstructions())
                .filteredOn(message -> !MessageType.SYSTEM.equals(message.getMessageType()))
                .extracting(Message::getText).containsExactly("u5", "a5", "new question");
        assertThat(conversationMemory.messages(conversationId)).hasSize(14)
                .extracting(Message::getText).endsWith("new question", "answer");
    }

    @Test
    void firstSignalBudgetScalesWithTheSelectedPipelinesLlmStageCount() {
        RagPipeline staged = this.ragPipelineService.create("timeout-staged", null, List.of(),
                new RagPipeline.PreRetrievalConfig(true, null, true, null, true, "english", null,
                        true, 3, true, null, null),
                null, null, null);
        try {
            Duration oneCall = this.chatService.firstSignalTimeout(null);
            assertEquals(oneCall, this.chatService.firstSignalTimeout("doc:some-document"));
            assertEquals(oneCall, this.chatService.firstSignalTimeout("unknown-pipeline-id"));
            assertEquals(ChatService.firstSignalBudget(Duration.ofMinutes(10), 4),
                    this.chatService.firstSignalTimeout(staged.id()));
        } finally {
            this.ragPipelineService.deleteById(staged.id());
        }
    }

    @Test
    void firstSignalBudgetDerivationFloorsAndCaps() {
        Duration tenMinutes = Duration.ofMinutes(10);
        assertEquals(tenMinutes, ChatService.firstSignalBudget(tenMinutes, 0));
        assertEquals(Duration.ofMinutes(50), ChatService.firstSignalBudget(tenMinutes, 4));
        assertEquals(Duration.ofHours(1), ChatService.firstSignalBudget(tenMinutes, 100));
        assertEquals(Duration.ofSeconds(300), ChatService.firstSignalBudget(Duration.ofSeconds(10), 0),
                "a tiny read-timeout must not shrink the watchdog below the inter-signal budget");
    }

    @Test
    void slowFirstSignalBeyondTheInterSignalBudgetStillStreams() {
        long timestamp = System.currentTimeMillis();
        ChatHistory chatHistory = new ChatHistory("slow-first", "Slow first", timestamp, timestamp, "System prompt",
                (DefaultChatOptions) ChatOptions.builder().build(), () -> List.of(new UserMessage("slow")));
        when(chatModel.stream(any(Prompt.class))).thenReturn(
                Flux.just(new ChatResponse(List.of(new Generation(new AssistantMessage("late token")))))
                        .delayElements(Duration.ofMillis(300)));

        String joined = chatService.stream(chatHistory, "slow", null, null, null, null, null, null)
                .toStream().collect(Collectors.joining());

        assertEquals("late token", joined);
    }

    @Test
    void testGetDefaultOptions() {
        ChatOptions actualOptions = chatService.getDefaultOptions();
        assertEquals("gpt-4", actualOptions.getModel());
        assertEquals(0.7, actualOptions.getTemperature());
        assertEquals(1000, actualOptions.getMaxTokens());
        assertEquals(0.9, actualOptions.getTopP());
        assertEquals(0.0, actualOptions.getFrequencyPenalty());
        assertEquals(0.6, actualOptions.getPresencePenalty());
    }

    @Test
    void testGetSystemPrompt() {
        String expectedSystemPrompt = """
                systemPromptText
                you are a helpful assistant""";
        assertEquals(expectedSystemPrompt, chatService.getSystemPrompt());
    }

    @Test
    void testGetModels() {
        assertEquals("[gpt-5-nano, gpt-5-mini]", chatService.getModels().toString());
    }

    @Test
    void ragSourcesHideChatOriginDocuments() {
        VectorStoreDocumentInfo curated = this.offlineEtlPipelineService.loadDocument("curated.txt",
                List.of(new Document("curated body")), false);
        VectorStoreDocumentInfo attached = this.offlineEtlPipelineService.loadDocument("attached.txt",
                List.of(new Document("attached body")), true);

        List<String> sourceIds = this.chatService.getRagSources().stream().map(ChatService.RagSource::sourceId)
                .toList();

        assertTrue(sourceIds.contains(ChatService.RAG_DOCUMENT_SOURCE_PREFIX + curated.docInfoId()));
        assertFalse(sourceIds.contains(ChatService.RAG_DOCUMENT_SOURCE_PREFIX + attached.docInfoId()));
    }

    @Test
    void testGetChatModelProvider() {
        ChatModel chatModel = new MockLlmProviderChatModel();
        ChatClient chatClient = mock(ChatClient.class);
        SpringAiPlaygroundOptions playgroundOptions =
                new SpringAiPlaygroundOptions(null, true, "", new SpringAiPlaygroundOptions.Chat("systemPrompt",
                        List.of("MockLlmProvider"), null, null, null,
                        null, null, null, null, null), null, null, null, null, null, null);
        ConversationMemory conversationMemory = mock(ConversationMemory.class);
        ChatService service = new ChatService(chatModel, chatClient, conversationMemory, playgroundOptions,
                ragPipelineService, List::of, null, new ChatRequestOptionsFactory(new ObjectMapper(), null), null,
                null, Duration.ofMinutes(10));
        assertEquals("MockLlmProvider", service.getChatModelProvider());
        assertFalse(service.isChatModelAbsent());
    }

    @Test
    void absentChatModelIsReportedAsAbsent() {
        SpringAiPlaygroundOptions playgroundOptions =
                new SpringAiPlaygroundOptions(null, true, "", new SpringAiPlaygroundOptions.Chat("systemPrompt",
                        List.of(), null, null, null,
                        null, null, null, null, null), null, null, null, null, null, null);
        ChatService service = new ChatService(new AbsentModelFallbackConfig.AbsentChatModel(), mock(ChatClient.class),
                mock(ConversationMemory.class), playgroundOptions, ragPipelineService, List::of, null,
                new ChatRequestOptionsFactory(new ObjectMapper(), null), null, null, Duration.ofMinutes(10));

        assertTrue(service.isChatModelAbsent());
    }

    private static final class MockLlmProviderChatModel implements ChatModel {
        @Override
        public Flux<ChatResponse> stream(Prompt prompt) {
            return null;
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            return null;
        }

        @Override
        public ChatOptions getDefaultOptions() {
            return null;
        }

    }


}

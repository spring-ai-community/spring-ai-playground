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


import com.openai.core.JsonValue;
import com.openai.models.chat.completions.ChatCompletionChunk;
import org.springaicommunity.playground.SpringAiPlaygroundOptions;
import org.springaicommunity.playground.config.AbsentModelFallbackConfig;
import org.springaicommunity.playground.config.MdcIdentityFilter;
import org.springaicommunity.playground.service.SharedDataReader;
import org.springaicommunity.playground.service.agent.AgentTurn;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.tool.FileUploadHandler;
import org.springaicommunity.playground.service.tool.HumanQuestionHandler;
import org.springaicommunity.playground.service.tool.ImageReferenceHandler;
import org.springaicommunity.playground.service.tool.PendingInteraction;
import org.springaicommunity.playground.service.vectorstore.RagPipeline;
import org.springaicommunity.playground.service.vectorstore.RagPipelineService;
import org.springaicommunity.playground.service.vectorstore.VectorStoreDocumentInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.client.advisor.toolsearch.ToolSearchToolCallingAdvisor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.DefaultChatOptions;
import org.springframework.ai.content.Media;
import org.springframework.ai.document.Document;
import org.springframework.ai.session.advisor.SessionMemoryAdvisor;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.SignalType;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static org.springaicommunity.playground.service.AttachedDocumentRagAdvisor.ATTACHED_USER_PROMPT;
import static org.springaicommunity.playground.service.SpringAiPlaygroundRagAdvisor.RAG_PROCESS_MESSAGE_CONSUMER;
import static org.springaicommunity.playground.service.agent.AgentLoopHarness.MCP_PROCESS_MESSAGE_CONSUMER;
import static org.springaicommunity.playground.service.agent.AgentLoopHarness.TOOL_CONTEXT_CONVERSATION_ID;
import static org.springaicommunity.playground.service.agent.AgentLoopHarness.TOOL_CONTEXT_SESSION_ID;
import static org.springaicommunity.playground.service.agent.AgentLoopHarness.TOOL_CONTEXT_USER_ID;
import static org.springaicommunity.playground.service.agent.AgentLoopManager.DYNAMIC_TOOL_POOL;
import static org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor.DOCUMENT_CONTEXT;

@Service
public class ChatService {
    private static final Logger logger = LoggerFactory.getLogger(ChatService.class);
    private static final Set<String> REASONING_KEYS = Set.of("reasoning", "reasoning_content", "reasoningContent",
            "thinking");

    public static final String CHAT_META = "chatMeta";
    static final Duration STREAM_INTER_SIGNAL_TIMEOUT = Duration.ofSeconds(300);
    static final Duration MAX_FIRST_SIGNAL_BUDGET = Duration.ofHours(1);
    public static final String USER_IMAGES = "userImages";
    public static final String USER_IMAGE_HASH = "hash";
    public static final String USER_IMAGE_FILE_NAME = "fileName";
    public static final String USER_IMAGE_MIME_TYPE = "mimeType";
    public static final String RAG_SOURCE_ID = "ragSourceId";
    public static final String RAG_DOCUMENT_SOURCE_PREFIX = "doc:";
    public static final String MDC_CONVERSATION_ID = "conversationId";
    public static final String MDC_USER_MESSAGE_ID = "userMessageId";
    private static final List<String> TURN_MDC_KEYS = List.of(MDC_CONVERSATION_ID, MDC_USER_MESSAGE_ID,
            MdcIdentityFilter.USER_ID, MdcIdentityFilter.SESSION_ID);

    public record ChatMeta(String model, Usage usage, List<Document> retrievedDocuments) {}

    public record RagSource(String sourceId, String name, String hint, boolean pipeline) {}

    public record RoundUsage(int promptTokens, int completionTokens, int totalTokens,
            boolean toolCallRound, boolean thinkRound) {}

    private final String systemPrompt;
    private final int defaultMemoryWindow;
    private final SpringAiPlaygroundOptions.AgentLoop agentLoopPolicy;
    private final Duration llmCallTimeout;
    private final List<String> models;
    private final ChatModel chatModel;
    private final ChatOptions chatOptions;
    private final ChatClient chatClient;
    private final ConversationMemory conversationMemory;
    private final RagPipelineService ragPipelineService;
    private final SharedDataReader<List<VectorStoreDocumentInfo>> vectorStoreDocumentsReader;
    private final SharedDataReader<List<McpServerInfo>> mcpServerInfosReader;
    private final ChatRequestOptionsFactory chatRequestOptionsFactory;
    private final ToolCallingAdvisor toolCallingAdvisor;
    private final ObjectProvider<ToolSearchToolCallingAdvisor> dynamicToolCallingAdvisorProvider;

    public ChatService(ChatModel chatModel, ChatClient chatClient, ConversationMemory conversationMemory,
            SpringAiPlaygroundOptions playgroundOptions,
            RagPipelineService ragPipelineService,
            SharedDataReader<List<VectorStoreDocumentInfo>> vectorStoreDocumentsReader,
            SharedDataReader<List<McpServerInfo>> mcpServerInfosReader,
            ChatRequestOptionsFactory chatRequestOptionsFactory, ToolCallingAdvisor toolCallingAdvisor,
            ObjectProvider<ToolSearchToolCallingAdvisor> dynamicToolCallingAdvisorProvider,
            @Value("${spring.http.clients.read-timeout:10m}") Duration llmCallTimeout) {
        this.systemPrompt = playgroundOptions.chat().systemPrompt();
        this.defaultMemoryWindow = playgroundOptions.chat().memoryMaxMessages();
        this.agentLoopPolicy = playgroundOptions.chat().agentLoop();
        this.llmCallTimeout = llmCallTimeout;
        this.models = playgroundOptions.chat().models();
        this.chatModel = chatModel;
        this.chatOptions = Optional.ofNullable(playgroundOptions.chat().chatOptions())
                .map(ChatService::toChatOptions)
                .orElseGet(chatModel::getOptions);
        this.chatClient = chatClient;
        this.conversationMemory = conversationMemory;
        this.ragPipelineService = ragPipelineService;
        this.vectorStoreDocumentsReader = vectorStoreDocumentsReader;
        this.mcpServerInfosReader = mcpServerInfosReader;
        this.chatRequestOptionsFactory = chatRequestOptionsFactory;
        this.toolCallingAdvisor = toolCallingAdvisor;
        this.dynamicToolCallingAdvisorProvider = dynamicToolCallingAdvisorProvider;
    }

    public Flux<String> stream(ChatHistory chatHistory, String prompt, String ragSourceId,
            Consumer<ChatHistory> completeChatHistoryConsumer, List<ToolCallback> toolCallbacks,
            Consumer<Object> mcpToolProcessMessageConsumer, Consumer<Object> ragProcessMessageConsumer,
            Consumer<Object> thinkProcessMessageConsumer) {
        return stream(chatHistory, prompt, ragSourceId, completeChatHistoryConsumer, toolCallbacks,
                mcpToolProcessMessageConsumer, ragProcessMessageConsumer, thinkProcessMessageConsumer, null, null,
                null, null, null, null, List.of());
    }

    public Flux<String> stream(ChatHistory chatHistory, String prompt, String ragSourceId,
            Consumer<ChatHistory> completeChatHistoryConsumer, List<ToolCallback> toolCallbacks,
            Consumer<Object> mcpToolProcessMessageConsumer, Consumer<Object> ragProcessMessageConsumer,
            Consumer<Object> thinkProcessMessageConsumer, Consumer<RoundUsage> roundUsageConsumer,
            Consumer<SignalType> beforeHistoryCommit, HumanQuestionHandler humanQuestionHandler,
            FileUploadHandler fileUploadHandler, ImageReferenceHandler imageReferenceHandler,
            ReasoningEffort reasoning, List<Media> media) {
        return streamWithRaw(chatHistory, prompt, ragSourceId, toolCallbacks, mcpToolProcessMessageConsumer,
                ragProcessMessageConsumer, thinkProcessMessageConsumer, roundUsageConsumer, humanQuestionHandler,
                fileUploadHandler, imageReferenceHandler, reasoning, media).map(Generation::getOutput)
                .map(assistantMessage -> Optional.ofNullable(assistantMessage.getText()).orElse(""))
                .doFinally(signalType -> {
                    boolean finished = SignalType.ON_COMPLETE.equals(signalType)
                            || SignalType.CANCEL.equals(signalType);
                    try {
                        if (finished && Objects.nonNull(beforeHistoryCommit)) beforeHistoryCommit.accept(signalType);
                    } finally {
                        if ((finished || SignalType.ON_ERROR.equals(signalType))
                                && Objects.nonNull(completeChatHistoryConsumer))
                            completeChatHistoryConsumer.accept(chatHistory);
                    }
                });
    }

    public Flux<Generation> streamWithRaw(ChatHistory chatHistory, String prompt, String ragSourceId,
            List<ToolCallback> toolCallbacks, Consumer<Object> mcpToolProcessMessageConsumer,
            Consumer<Object> ragProcessMessageConsumer, Consumer<Object> thinkProcessMessageConsumer) {
        return streamWithRaw(chatHistory, prompt, ragSourceId, toolCallbacks, mcpToolProcessMessageConsumer,
                ragProcessMessageConsumer, thinkProcessMessageConsumer, null, null, null, null, null, List.of());
    }

    public Flux<Generation> streamWithRaw(ChatHistory chatHistory, String prompt, String ragSourceId,
            List<ToolCallback> toolCallbacks, Consumer<Object> mcpToolProcessMessageConsumer,
            Consumer<Object> ragProcessMessageConsumer, Consumer<Object> thinkProcessMessageConsumer,
            Consumer<RoundUsage> roundUsageConsumer, HumanQuestionHandler humanQuestionHandler,
            FileUploadHandler fileUploadHandler, ImageReferenceHandler imageReferenceHandler,
            ReasoningEffort reasoning, List<Media> media) {
        AtomicReference<ChatClientResponse> lastChatResponse = new AtomicReference<>();
        StringBuilder accumulatedText = new StringBuilder();
        String userMessageId = UUID.randomUUID().toString();
        String userId = MDC.get(MdcIdentityFilter.USER_ID);
        String sessionId = MDC.get(MdcIdentityFilter.SESSION_ID);
        AtomicBoolean roundHadToolCalls = new AtomicBoolean();
        AtomicBoolean roundHadThinking = new AtomicBoolean();
        AtomicBoolean imageRefsApplied = new AtomicBoolean();
        AgentTurn agentTurn = new AgentTurn(this.agentLoopPolicy);
        Map<String, String> turnMdc = new LinkedHashMap<>();
        turnMdc.put(MDC_CONVERSATION_ID, chatHistory.conversationId());
        turnMdc.put(MDC_USER_MESSAGE_ID, userMessageId);
        if (userId != null) turnMdc.put(MdcIdentityFilter.USER_ID, userId);
        if (sessionId != null) turnMdc.put(MdcIdentityFilter.SESSION_ID, sessionId);
        Flux<Generation> turn = getChatClientRequestSpec(chatHistory, prompt, ragSourceId, toolCallbacks,
                mcpToolProcessMessageConsumer, ragProcessMessageConsumer, humanQuestionHandler, fileUploadHandler,
                imageReferenceHandler, reasoning, media, agentTurn)
                .stream().chatClientResponse()
                .timeout(Mono.delay(firstSignalTimeout(ragSourceId)),
                        ignored -> Mono.delay(STREAM_INTER_SIGNAL_TIMEOUT))
                .map(chatClientResponse -> {
                    if (imageRefsApplied.compareAndSet(false, true))
                        applyImageRefsToLastUserMessage(chatHistory, media);
                    if (Objects.nonNull(thinkProcessMessageConsumer) || Objects.nonNull(roundUsageConsumer)) {
                        Generation generation = chatClientResponse.chatResponse().getResult();
                        extractThinking(generation).ifPresent(thinking -> {
                            roundHadThinking.set(true);
                            if (Objects.nonNull(thinkProcessMessageConsumer))
                                thinkProcessMessageConsumer.accept(thinking);
                        });
                        if (Objects.nonNull(generation) && !generation.getOutput().getToolCalls().isEmpty())
                            roundHadToolCalls.set(true);
                    }
                    emitRoundUsage(chatClientResponse, roundUsageConsumer, roundHadToolCalls, roundHadThinking);
                    return chatClientResponse;
                }).filter(chatClientResponse -> {
                    String text = chatClientResponse.chatResponse().getResult().getOutput().getText();
                    if (Objects.nonNull(text)) {
                        lastChatResponse.set(chatClientResponse);
                        accumulatedText.append(text);
                        return true;
                    }
                    return false;
                }).map(chatClientResponse -> chatClientResponse.chatResponse().getResult())
                .contextWrite(ctx -> {
                    ctx = ctx.put(MDC_CONVERSATION_ID, chatHistory.conversationId())
                            .put(MDC_USER_MESSAGE_ID, userMessageId);
                    if (userId != null) ctx = ctx.put(MdcIdentityFilter.USER_ID, userId);
                    if (sessionId != null) ctx = ctx.put(MdcIdentityFilter.SESSION_ID, sessionId);
                    return ctx;
                })
                .doFinally(signalType -> {
                    Map<String, String> callerMdc = SignalType.CANCEL.equals(signalType) ? turnMdcSnapshot() : null;
                    try {
                        boolean interrupted = SignalType.CANCEL.equals(signalType)
                                || SignalType.ON_ERROR.equals(signalType);
                        if (interrupted) {
                            agentTurn.cancel();
                            cancelPending(humanQuestionHandler);
                            cancelPending(fileUploadHandler);
                            cancelPending(imageReferenceHandler);
                        }
                        if ((SignalType.ON_COMPLETE.equals(signalType) || interrupted) &&
                                Objects.nonNull(lastChatResponse.get()))
                            applyChatResponseMetadataToLastUserMessage(chatHistory, lastChatResponse.get());
                        if (interrupted && accumulatedText.length() > 0)
                            commitPartialAssistantMessage(chatHistory, accumulatedText.toString());
                    } finally {
                        releaseTurnMdc(callerMdc, userId != null, sessionId != null);
                    }
                });
        return withSubscriberMdc(turn, turnMdc);
    }

    static Map<String, String> turnMdcSnapshot() {
        Map<String, String> snapshot = new LinkedHashMap<>();
        for (String key : TURN_MDC_KEYS) {
            String value = MDC.get(key);
            if (value != null) snapshot.put(key, value);
        }
        return snapshot;
    }

    static void releaseTurnMdc(Map<String, String> callerMdc, boolean hadUser, boolean hadSession) {
        if (callerMdc != null) {
            for (String key : TURN_MDC_KEYS) {
                String value = callerMdc.get(key);
                if (value == null) MDC.remove(key);
                else MDC.put(key, value);
            }
            return;
        }
        MDC.remove(MDC_CONVERSATION_ID);
        MDC.remove(MDC_USER_MESSAGE_ID);
        if (hadUser) MDC.remove(MdcIdentityFilter.USER_ID);
        if (hadSession) MDC.remove(MdcIdentityFilter.SESSION_ID);
    }

    static <T> Flux<T> withSubscriberMdc(Flux<T> source, Map<String, String> entries) {
        return Flux.from(subscriber -> {
            Map<String, String> previous = MDC.getCopyOfContextMap();
            entries.forEach(MDC::put);
            try {
                source.subscribe(subscriber);
            } finally {
                if (previous == null) MDC.clear();
                else MDC.setContextMap(previous);
            }
        });
    }

    Duration firstSignalTimeout(String ragSourceId) {
        return firstSignalBudget(this.llmCallTimeout, extraLlmStages(ragSourceId));
    }

    static Duration firstSignalBudget(Duration llmCallTimeout, int extraLlmStages) {
        Duration budget = llmCallTimeout.multipliedBy(Math.max(0, extraLlmStages) + 1L);
        if (budget.compareTo(STREAM_INTER_SIGNAL_TIMEOUT) < 0) return STREAM_INTER_SIGNAL_TIMEOUT;
        return budget.compareTo(MAX_FIRST_SIGNAL_BUDGET) > 0 ? MAX_FIRST_SIGNAL_BUDGET : budget;
    }

    private int extraLlmStages(String ragSourceId) {
        if (!StringUtils.hasText(ragSourceId) || ragSourceId.startsWith(RAG_DOCUMENT_SOURCE_PREFIX))
            return 0;
        return this.ragPipelineService.get(ragSourceId).map(RagPipeline::extraLlmCallCount).orElse(0);
    }

    private static void emitRoundUsage(ChatClientResponse chatClientResponse,
            Consumer<RoundUsage> roundUsageConsumer, AtomicBoolean roundHadToolCalls,
            AtomicBoolean roundHadThinking) {
        if (Objects.isNull(roundUsageConsumer)) return;
        Usage usage = chatClientResponse.chatResponse().getMetadata().getUsage();
        if (Objects.isNull(usage)) return;
        int totalTokens = Objects.requireNonNullElse(usage.getTotalTokens(), 0);
        if (totalTokens <= 0) return;
        roundUsageConsumer.accept(new RoundUsage(Objects.requireNonNullElse(usage.getPromptTokens(), 0),
                Objects.requireNonNullElse(usage.getCompletionTokens(), 0), totalTokens,
                roundHadToolCalls.getAndSet(false), roundHadThinking.getAndSet(false)));
    }

    private void commitPartialAssistantMessage(ChatHistory chatHistory, String text) {
        List<Message> messages = chatHistory.messagesSupplier().get();
        if (!messages.isEmpty() && MessageType.ASSISTANT.equals(messages.getLast().getMessageType()))
            return;
        this.conversationMemory.append(chatHistory.conversationId(), new AssistantMessage(text));
    }

    private static void cancelPending(PendingInteraction interaction) {
        if (interaction != null) interaction.cancelPending();
    }

    private ChatClient.ChatClientRequestSpec getChatClientRequestSpec(ChatHistory chatHistory, String prompt,
            String ragSourceId, List<ToolCallback> toolCallbacks, Consumer<Object> mcpToolProcessMessageConsumer,
            Consumer<Object> ragProcessMessageConsumer, HumanQuestionHandler humanQuestionHandler,
            FileUploadHandler fileUploadHandler, ImageReferenceHandler imageReferenceHandler,
            ReasoningEffort reasoning, List<Media> media, AgentTurn agentTurn) {
        DefaultChatOptions chatOptions = chatHistory.chatOptions();
        ChatClient.ChatClientRequestSpec chatClientRequestSpec = this.chatClient.prompt()
                .user(userSpec -> applyUserContent(userSpec, prompt, media)).options(
                        this.chatRequestOptionsFactory.build(this.chatModel, chatOptions, chatHistory.extraOptions(),
                                reasoning).mutate())
                .advisors(advisor -> {
                    advisor.param(SessionMemoryAdvisor.SESSION_ID_CONTEXT_KEY, chatHistory.conversationId());
                    advisor.param(SessionMemoryAdvisor.EVENT_FILTER_CONTEXT_KEY,
                            this.conversationMemory.promptWindow(chatHistory));
                    advisor.param(ATTACHED_USER_PROMPT, prompt == null ? "" : prompt);
                    if (Objects.nonNull(ragProcessMessageConsumer))
                        advisor.param(RAG_PROCESS_MESSAGE_CONSUMER, ragProcessMessageConsumer);
                    if (StringUtils.hasText(ragSourceId)) advisor.param(RAG_SOURCE_ID, ragSourceId);
                });
        chatClientRequestSpec = chatClientRequestSpec.advisors(toolCallingAdvisorFor(chatHistory));
        if (Objects.nonNull(mcpToolProcessMessageConsumer) && Objects.nonNull(toolCallbacks) &&
                !toolCallbacks.isEmpty()) {
            Map<String, Object> toolContext = new HashMap<>();
            toolContext.put(MCP_PROCESS_MESSAGE_CONSUMER, mcpToolProcessMessageConsumer);
            if (Objects.nonNull(agentTurn)) toolContext.put(AgentTurn.TOOL_CONTEXT_KEY, agentTurn);
            if (Objects.nonNull(humanQuestionHandler))
                toolContext.put(HumanQuestionHandler.TOOL_CONTEXT_KEY, humanQuestionHandler);
            if (Objects.nonNull(fileUploadHandler))
                toolContext.put(FileUploadHandler.TOOL_CONTEXT_KEY, fileUploadHandler);
            if (Objects.nonNull(imageReferenceHandler))
                toolContext.put(ImageReferenceHandler.TOOL_CONTEXT_KEY, imageReferenceHandler);
            putIfPresent(toolContext, TOOL_CONTEXT_USER_ID, MDC.get(MdcIdentityFilter.USER_ID));
            putIfPresent(toolContext, TOOL_CONTEXT_SESSION_ID, MDC.get(MdcIdentityFilter.SESSION_ID));
            putIfPresent(toolContext, TOOL_CONTEXT_CONVERSATION_ID, chatHistory.conversationId());
            if (chatHistory.toolPreferences().dynamicTools())
                toolContext.put(DYNAMIC_TOOL_POOL, toToolCallbackMap(toolCallbacks));
            chatClientRequestSpec.tools((Object[]) toolCallbacks.toArray(new ToolCallback[0])).toolContext(toolContext);
        }
        return Optional.ofNullable(chatHistory.systemPrompt()).filter(Predicate.not(String::isBlank))
                .map(chatClientRequestSpec::system).orElse(chatClientRequestSpec);
    }

    private static void applyUserContent(ChatClient.PromptUserSpec userSpec, String prompt, List<Media> media) {
        userSpec.text(prompt == null ? "" : prompt);
        if (Objects.nonNull(media) && !media.isEmpty())
            userSpec.media(media.toArray(new Media[0]));
    }

    private static void putIfPresent(Map<String, Object> toolContext, String key, String value) {
        if (value != null && !value.isBlank()) toolContext.put(key, value);
    }

    private static Map<String, ToolCallback> toToolCallbackMap(List<ToolCallback> toolCallbacks) {
        Map<String, ToolCallback> pool = new HashMap<>();
        for (ToolCallback callback : toolCallbacks) {
            if (callback.getToolDefinition() != null && callback.getToolDefinition().name() != null)
                pool.putIfAbsent(callback.getToolDefinition().name(), callback);
        }
        return pool;
    }

    private Advisor toolCallingAdvisorFor(ChatHistory chatHistory) {
        if (chatHistory.toolPreferences().dynamicTools()) {
            ToolSearchToolCallingAdvisor dynamic = this.dynamicToolCallingAdvisorProvider.getIfAvailable();
            if (dynamic != null) {
                return dynamic;
            }
        }
        return this.toolCallingAdvisor;
    }

    public String call(ChatHistory chatHistory, String prompt, String ragSourceId,
            List<ToolCallback> toolCallbacks, Consumer<Object> mcpToolProcessMessageConsumer) {
        return callWithRaw(chatHistory, prompt, ragSourceId, toolCallbacks,
                mcpToolProcessMessageConsumer).getOutput().getText();
    }

    public Generation callWithRaw(ChatHistory chatHistory, String prompt, String ragSourceId,
            List<ToolCallback> toolCallbacks, Consumer<Object> mcpToolProcessMessageConsumer) {
        String userMessageId = UUID.randomUUID().toString();
        MDC.put(MDC_CONVERSATION_ID, chatHistory.conversationId());
        MDC.put(MDC_USER_MESSAGE_ID, userMessageId);
        try {
            return applyChatResponseMetadataToLastUserMessage(chatHistory,
                    getChatClientRequestSpec(chatHistory, prompt, ragSourceId, toolCallbacks,
                            mcpToolProcessMessageConsumer, null, null, null, null, null, List.of(),
                            new AgentTurn(this.agentLoopPolicy)).call()
                            .chatClientResponse()).getResult();
        } finally {
            MDC.remove(MDC_CONVERSATION_ID);
            MDC.remove(MDC_USER_MESSAGE_ID);
        }
    }

    static void applyImageRefsToLastUserMessage(ChatHistory chatHistory, List<Media> media) {
        if (Objects.isNull(media) || media.isEmpty()) return;
        List<Map<String, String>> refs = media.stream().map(item -> {
            Map<String, String> ref = new LinkedHashMap<>();
            if (Objects.nonNull(item.getId())) ref.put(USER_IMAGE_HASH, item.getId());
            if (Objects.nonNull(item.getName())) ref.put(USER_IMAGE_FILE_NAME, item.getName());
            if (Objects.nonNull(item.getMimeType())) ref.put(USER_IMAGE_MIME_TYPE, item.getMimeType().toString());
            return ref;
        }).filter(ref -> !ref.isEmpty()).toList();
        if (refs.isEmpty()) return;
        chatHistory.messagesSupplier().get().reversed().stream()
                .filter(message -> MessageType.USER.equals(message.getMessageType())).findFirst()
                .map(Message::getMetadata).ifPresent(metadata -> {
                    synchronized (metadata) {
                        metadata.put(USER_IMAGES, refs);
                    }
                });
    }

    private ChatResponse applyChatResponseMetadataToLastUserMessage(ChatHistory chatHistory,
            ChatClientResponse chatClientResponse) {
        ChatResponse chatResponse = chatClientResponse.chatResponse();
        chatHistory.messagesSupplier().get().reversed().stream()
                .filter(message -> MessageType.USER.equals(message.getMessageType())).findFirst()
                .map(Message::getMetadata).ifPresentOrElse(metadata -> {
                            ChatResponseMetadata chatResponseMetadata = chatResponse.getMetadata();
                            ChatMeta chatMeta = new ChatMeta(chatResponseMetadata.getModel(),
                                    chatResponseMetadata.getUsage(),
                                    (List<Document>) chatClientResponse.context().get(DOCUMENT_CONTEXT));
                            synchronized (metadata) {
                                metadata.put(CHAT_META, chatMeta);
                            }
                        },
                        () -> logger.error("No user message found in chat history to update metadata. [conversationId={}]",
                                chatHistory.conversationId()));
        return chatResponse;
    }

    public ChatOptions getDefaultOptions() {
        return this.chatOptions;
    }

    private static ChatOptions toChatOptions(SpringAiPlaygroundOptions.ChatOptionsConfig config) {
        ChatOptions.Builder<?> builder = ChatOptions.builder();
        if (config.model() != null) builder.model(config.model());
        if (config.temperature() != null) builder.temperature(config.temperature());
        if (config.maxTokens() != null) builder.maxTokens(config.maxTokens());
        if (config.topP() != null) builder.topP(config.topP());
        if (config.topK() != null) builder.topK(config.topK());
        if (config.frequencyPenalty() != null) builder.frequencyPenalty(config.frequencyPenalty());
        if (config.presencePenalty() != null) builder.presencePenalty(config.presencePenalty());
        if (config.stopSequences() != null) builder.stopSequences(config.stopSequences());
        return builder.build();
    }

    public String getSystemPrompt() {
        return this.systemPrompt;
    }

    public int getDefaultMemoryWindow() {
        return this.defaultMemoryWindow;
    }

    public List<String> getModels() {
        return this.models;
    }

    public String getChatModelProvider() {
        return this.chatModel.getClass().getSimpleName().replace("ChatModel", "");
    }

    public boolean isChatModelAbsent() {
        return this.chatModel instanceof AbsentModelFallbackConfig.AbsentChatModel;
    }

    public ChatProvider getChatProvider() {
        return ChatProvider.from(this.chatModel);
    }

    public List<RagSource> getRagSources() {
        List<RagSource> sources = new ArrayList<>();
        for (RagPipeline pipeline : this.ragPipelineService.list()) {
            int extraLlmCalls = pipeline.extraLlmCallCount();
            sources.add(new RagSource(pipeline.id(), pipeline.name(),
                    "pipeline · stages: " + pipeline.stageLabels().size()
                            + (extraLlmCalls > 0 ? " · +" + extraLlmCalls + " LLM calls" : " · no extra LLM calls"),
                    true));
        }
        for (VectorStoreDocumentInfo documentInfo : this.vectorStoreDocumentsReader.read()) {
            if (documentInfo.chatOrigin()) continue;
            sources.add(new RagSource(RAG_DOCUMENT_SOURCE_PREFIX + documentInfo.docInfoId(), documentInfo.title(),
                    "document · retrieval only", false));
        }
        return sources;
    }

    public List<McpServerInfo> getLiveMcpServerInfos() {
        return this.mcpServerInfosReader.read();
    }

    private Optional<String> extractThinking(Generation generation) {
        return Optional.ofNullable(generation)
                .map(Generation::getOutput)
                .map(assistantMessage -> {
                    Map<String, Object> metadata = assistantMessage.getMetadata();
                    String directReasoning = Optional.ofNullable(metadata.get("reasoningContent"))
                            .map(Object::toString)
                            .filter(StringUtils::hasText)
                            .orElseGet(() -> Optional.ofNullable(generation.getMetadata().get("thinking"))
                                    .map(Object::toString)
                                    .filter(StringUtils::hasText)
                                    .orElse(null));
                    if (StringUtils.hasText(directReasoning)) {
                        return directReasoning;
                    }
                    return extractThinkingFromChunkChoice(metadata.get("chunkChoice")).orElse(null);
                })
                .filter(StringUtils::hasText);
    }

    private Optional<String> extractThinkingFromChunkChoice(Object chunkChoice) {
        if (!(chunkChoice instanceof ChatCompletionChunk.Choice choice)) {
            return Optional.empty();
        }
        return extractThinkingFromJsonMap(choice._additionalProperties())
                .or(() -> extractThinkingFromJsonMap(choice.delta()._additionalProperties()));
    }

    private Optional<String> extractThinkingFromJsonMap(Map<String, JsonValue> properties) {
        if (properties == null || properties.isEmpty()) {
            return Optional.empty();
        }
        return properties.entrySet().stream()
                .filter(entry -> REASONING_KEYS.contains(entry.getKey()))
                .map(Map.Entry::getValue)
                .map(this::extractTextFromJsonValue)
                .filter(StringUtils::hasText)
                .findFirst();
    }

    private String extractTextFromJsonValue(JsonValue jsonValue) {
        if (jsonValue == null) {
            return null;
        }
        Optional<?> rawStringValue = jsonValue.asString();
        if (rawStringValue.isPresent()) {
            String stringValue = Objects.toString(rawStringValue.get(), null);
            if (StringUtils.hasText(stringValue)) {
                return stringValue;
            }
        }

        Optional<List<JsonValue>> arrayValue = jsonValue.asArray();
        if (arrayValue.isPresent()) {
            String joined = arrayValue.get().stream()
                    .map(this::extractTextFromJsonValue)
                    .filter(StringUtils::hasText)
                    .collect(Collectors.joining("\n"));
            if (StringUtils.hasText(joined)) {
                return joined;
            }
        }

        Optional<Map<String, JsonValue>> objectValue = jsonValue.asObject();
        return objectValue.flatMap(this::extractThinkingFromJsonMap)
                .orElse(null);
    }
}

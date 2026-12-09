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
import org.springaicommunity.playground.service.mcp.DeniedToolCallRecorder;
import org.springaicommunity.playground.service.tool.ToolSpecService;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.AssistantMessage.ToolCall;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.beans.factory.ObjectProvider;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ImageCardPayloadsTest {

    @Test
    void validDataImageCardIsDetachedFromTheModelText() throws IOException {
        String block = imageBlock(ImageCardDataUrlTest.dataUrl("png", ImageCardDataUrlTest.rasterImage("png")),
                "Sales QR");
        String response = "QR code shown below.\n\n" + block + "\nDone.";

        ImageCardPayloads.Detached detached = ImageCardPayloads.detach(response);

        assertThat(detached.cardBlocks()).containsExactly(block);
        assertThat(detached.modelText())
                .startsWith("QR code shown below.\n\n[Image card shown to the user: Sales QR (image/png, ")
                .endsWith("KB). The image is already on screen: do not call another tool to display it and do not write "
                        + "out its data.]\nDone.")
                .doesNotContain("base64").doesNotContain("saip-action");
    }

    @Test
    void cardsOverTheTurnCapAreNotShown() throws IOException {
        String block = imageBlock(ImageCardDataUrlTest.dataUrl("png", ImageCardDataUrlTest.rasterImage("png")),
                "Chart");
        AgentTurn turn = AgentTurn.detached();
        List<String> shown = new ArrayList<>();
        for (int i = 0; i < AgentTurn.MAX_IMAGE_CARDS; i++) {
            shown.addAll(ImageCardPayloads.detach(block, turn::tryShowImageCard).cardBlocks());
        }

        ImageCardPayloads.Detached over = ImageCardPayloads.detach("Here.\n\n" + block, turn::tryShowImageCard);

        assertThat(shown).hasSize(AgentTurn.MAX_IMAGE_CARDS);
        assertThat(over.cardBlocks()).isEmpty();
        assertThat(over.modelText()).startsWith("Here.\n\n[Image card not shown: this response already shows ")
                .doesNotContain("base64");
    }

    @Test
    void unsafeSvgCardIsDroppedWithTheReason() {
        String svg = "<svg onload=\"alert(1)\"></svg>";
        String response = "Shown.\n\n" + imageBlock(ImageCardDataUrlTest.dataUrl("svg+xml",
                svg.getBytes(StandardCharsets.UTF_8)), "x");

        ImageCardPayloads.Detached detached = ImageCardPayloads.detach(response);

        assertThat(detached.cardBlocks()).isEmpty();
        assertThat(detached.modelText()).isEqualTo("Shown.\n\n[Image card not shown: "
                + ImageCardDataUrl.Rejection.UNSAFE_SVG.reason() + ".]");
    }

    @Test
    void nonImageDataUrlCardIsDropped() {
        String response = imageBlock("data:text/html;base64,PGI+aGk8L2I+", "page");

        ImageCardPayloads.Detached detached = ImageCardPayloads.detach(response);

        assertThat(detached.cardBlocks()).isEmpty();
        assertThat(detached.modelText()).contains(ImageCardDataUrl.Rejection.UNSUPPORTED_TYPE.reason());
    }

    @Test
    void publicUrlImagesAndOtherCardsStayInPlace() {
        String response = "A\n\n```saip-action\n{\"type\":\"image\",\"url\":\"https://example.com/a.png\"}\n```"
                + "\n\n```saip-action\n{\"type\":\"chart\",\"note\":\"data:x\"}\n```";

        ImageCardPayloads.Detached detached = ImageCardPayloads.detach(response);

        assertThat(detached.modelText()).isSameAs(response);
        assertThat(detached.cardBlocks()).isEmpty();
    }

    @Test
    void wrappedMcpContentIsUnwrappedBeforeDetaching() throws IOException {
        String block = imageBlock(ImageCardDataUrlTest.dataUrl("jpeg", ImageCardDataUrlTest.rasterImage("jpeg")),
                "photo");
        String wrapped = "[{\"type\":\"text\",\"text\":" + jsonString("Here.\n\n" + block) + "}]";

        ImageCardPayloads.Detached detached = ImageCardPayloads.detach(wrapped);

        assertThat(detached.cardBlocks()).containsExactly(block);
        assertThat(detached.modelText()).startsWith("Here.\n\n[Image card shown to the user: photo (image/jpeg");
    }

    @Test
    void agentLoopKeepsTheImageOutOfTheModelContextAndHandsTheCardToTheChat() {
        String bigSvg = "<svg xmlns=\"http://www.w3.org/2000/svg\"><path d=\"" + "M0 0h1v1h-1z".repeat(5_000)
                + "\"/></svg>";
        String block = imageBlock(ImageCardDataUrlTest.dataUrl("svg+xml", bigSvg.getBytes(StandardCharsets.UTF_8)),
                "QR code");
        List<Object> events = new ArrayList<>();
        ToolExecutionResult result = runRound("generateQrCode", "QR code shown below.\n\n" + block, events::add);

        String modelText = ((ToolResponseMessage) result.conversationHistory().getLast()).getResponses().getFirst()
                .responseData();
        assertThat(modelText).startsWith("QR code shown below.\n\n[Image card shown to the user: QR code")
                .doesNotContain("truncated");
        AgentLoopHarness.McpToolResult toolResult = events.stream()
                .filter(AgentLoopHarness.McpToolResult.class::isInstance)
                .map(AgentLoopHarness.McpToolResult.class::cast).findFirst().orElseThrow();
        assertThat(toolResult.actionCards()).containsExactly(block);
        assertThat(toolResult.responseData()).isEqualTo(modelText);
        assertThat(toolResult.toString()).doesNotContain("base64");
    }

    @Test
    void unterminatedFenceIsLeftAsIs() throws IOException {
        String response = "Shown.\n\n```saip-action\n{\"type\":\"image\",\"url\":\""
                + ImageCardDataUrlTest.dataUrl("png", ImageCardDataUrlTest.rasterImage("png")) + "\"}";

        ImageCardPayloads.Detached detached = ImageCardPayloads.detach(response);

        assertThat(detached.modelText()).isSameAs(response);
        assertThat(detached.cardBlocks()).isEmpty();
    }

    @Test
    void captionFallsBackToTheAltTextAndThenToImage() throws IOException {
        String url = ImageCardDataUrlTest.dataUrl("png", ImageCardDataUrlTest.rasterImage("png"));
        String altOnly = "```saip-action\n{\"type\":\"image\",\"url\":\"" + url + "\",\"alt\":\"Sales QR\"}\n```";
        String blankCaption = "```saip-action\n{\"type\":\"image\",\"url\":\"" + url
                + "\",\"caption\":\"  \",\"alt\":\"\"}\n```";

        assertThat(ImageCardPayloads.detach(altOnly).modelText())
                .startsWith("[Image card shown to the user: Sales QR (image/png, ");
        assertThat(ImageCardPayloads.detach(blankCaption).modelText())
                .startsWith("[Image card shown to the user: image (image/png, ");
    }

    @Test
    void severalCardsKeepTheAcceptedOnesInOrderAndNoteTheRejectedOne() throws IOException {
        String png = imageBlock(ImageCardDataUrlTest.dataUrl("png", ImageCardDataUrlTest.rasterImage("png")), "first");
        String unsafe = imageBlock(ImageCardDataUrlTest.dataUrl("svg+xml",
                "<svg onload=\"x()\"></svg>".getBytes(StandardCharsets.UTF_8)), "second");
        String jpeg = imageBlock(ImageCardDataUrlTest.dataUrl("jpeg", ImageCardDataUrlTest.rasterImage("jpeg")),
                "third");

        ImageCardPayloads.Detached detached = ImageCardPayloads.detach(png + "\n" + unsafe + "\n" + jpeg + "\nEnd.");

        assertThat(detached.cardBlocks()).containsExactly(png, jpeg);
        assertThat(detached.modelText().split("\n")).hasSize(4).satisfiesExactly(
                line -> assertThat(line).startsWith("[Image card shown to the user: first (image/png"),
                line -> assertThat(line).isEqualTo("[Image card not shown: "
                        + ImageCardDataUrl.Rejection.UNSAFE_SVG.reason() + ".]"),
                line -> assertThat(line).startsWith("[Image card shown to the user: third (image/jpeg"),
                line -> assertThat(line).isEqualTo("End."));
    }

    @Test
    void agentLoopDetachesCardsFromEveryToolResponseOfTheRound() throws IOException {
        String qrBlock = imageBlock(ImageCardDataUrlTest.dataUrl("png", ImageCardDataUrlTest.rasterImage("png")),
                "QR");
        String photoBlock = imageBlock(ImageCardDataUrlTest.dataUrl("jpeg", ImageCardDataUrlTest.rasterImage("jpeg")),
                "photo");
        List<Object> events = new ArrayList<>();

        ToolExecutionResult result = runRound(List.of(
                new ToolResponseMessage.ToolResponse("1", "generateQrCode", "QR:\n\n" + qrBlock),
                new ToolResponseMessage.ToolResponse("2", "getWeather", "sunny"),
                new ToolResponseMessage.ToolResponse("3", "takePhoto", "Photo:\n\n" + photoBlock)), events::add);

        List<ToolResponseMessage.ToolResponse> responses =
                ((ToolResponseMessage) result.conversationHistory().getLast()).getResponses();
        assertThat(responses).extracting(ToolResponseMessage.ToolResponse::id).containsExactly("1", "2", "3");
        assertThat(responses.get(0).responseData()).startsWith("QR:\n\n[Image card shown to the user: QR");
        assertThat(responses.get(1).responseData()).isEqualTo("sunny");
        assertThat(responses.get(2).responseData()).startsWith("Photo:\n\n[Image card shown to the user: photo");
        assertThat(responses).noneMatch(response -> response.responseData().contains("base64"));
        AgentLoopHarness.McpToolResult toolResult = events.stream()
                .filter(AgentLoopHarness.McpToolResult.class::isInstance)
                .map(AgentLoopHarness.McpToolResult.class::cast).findFirst().orElseThrow();
        assertThat(toolResult.actionCards()).containsExactly(qrBlock, photoBlock);
    }

    private static ToolExecutionResult runRound(String toolName, String toolOutput, Consumer<Object> events) {
        return runRound(List.of(new ToolResponseMessage.ToolResponse("1", toolName, toolOutput)), events);
    }

    private static ToolExecutionResult runRound(List<ToolResponseMessage.ToolResponse> toolResponses,
            Consumer<Object> events) {
        ToolCallingManager delegate = mock(ToolCallingManager.class);
        List<ToolCall> calls = toolResponses.stream()
                .map(response -> new ToolCall(response.id(), "function", response.name(), "{}")).toList();
        AssistantMessage assistant = AssistantMessage.builder().content("").toolCalls(calls).build();
        List<Message> history = List.of(new UserMessage("make it"), assistant, ToolResponseMessage.builder()
                .responses(toolResponses).build());
        when(delegate.executeToolCalls(any(), any()))
                .thenReturn(ToolExecutionResult.builder().conversationHistory(history).build());
        @SuppressWarnings("unchecked")
        ObjectProvider<ToolSpecService> provider = mock(ObjectProvider.class);
        AgentLoopManager manager = new AgentLoopManager(delegate, provider, new SimpleMeterRegistry(), 12_000,
                mock(DeniedToolCallRecorder.class), 180);
        Prompt prompt = new Prompt(List.of(new UserMessage("make it")), ToolCallingChatOptions.builder()
                .toolContext(Map.of(AgentLoopHarness.MCP_PROCESS_MESSAGE_CONSUMER, events)).build());
        return manager.executeToolCalls(prompt, new ChatResponse(List.of(new Generation(assistant))));
    }

    private static String imageBlock(String url, String caption) {
        return "```saip-action\n{\"type\":\"image\",\"url\":\"" + url + "\",\"caption\":\"" + caption + "\"}\n```";
    }

    private static String jsonString(String text) {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
    }
}

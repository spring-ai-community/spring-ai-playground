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
package org.springaicommunity.playground.webui.mcp.inspector.primitives.client;

import com.vaadin.browserless.SpringBrowserlessTest;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.TextField;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.client.McpClientService;
import org.springaicommunity.playground.service.mcp.client.McpNotificationStore;
import org.springaicommunity.playground.service.mcp.client.McpTransportType;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@SpringBootTest
class ElicitationRequestPrimitiveTest extends SpringBrowserlessTest {

    private static final McpServerInfo SERVER = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "link-desk",
            "", 0L, 0L, "{}");

    private final McpClientService clientService = mock(McpClientService.class);
    private final Set<String> openedLinks = new HashSet<>();

    private ElicitationRequestPrimitive show(McpSchema.ElicitRequest request) {
        McpNotificationStore.PendingElicitation pending = new McpNotificationStore.PendingElicitation("pending-1",
                request, new CompletableFuture<>(), Instant.now().plusSeconds(180));
        ElicitationRequestPrimitive card = new ElicitationRequestPrimitive(pending, SERVER, this.clientService,
                this.openedLinks);
        UI.getCurrent().add(card);
        return card;
    }

    private List<String> texts(ElicitationRequestPrimitive card) {
        return $(Span.class, card).all().stream().map(Span::getText).toList();
    }

    private Optional<Button> button(ElicitationRequestPrimitive card, String text) {
        return descendants(card).filter(Button.class::isInstance).map(Button.class::cast)
                .filter(candidate -> text.equals(candidate.getText())).findFirst();
    }

    private static Stream<Component> descendants(Component root) {
        return Stream.concat(Stream.of(root), root.getChildren().flatMap(ElicitationRequestPrimitiveTest::descendants));
    }

    private McpSchema.ElicitResult answered() {
        ArgumentCaptor<McpSchema.ElicitResult> answer = ArgumentCaptor.forClass(McpSchema.ElicitResult.class);
        verify(this.clientService).completeElicitation(eq(SERVER), eq("pending-1"), answer.capture());
        return answer.getValue();
    }

    @Test
    void linkCardShowsTheServerHostAndFullAddressBeforeAnythingOpens() {
        ElicitationRequestPrimitive card = show(new McpSchema.ElicitUrlRequest("Sign in",
                "https://auth.example/flow?state=abc", "flow-1", null));

        assertThat(texts(card)).contains("auth.example");
        assertThat(card.getElement().getOuterHTML()).contains("https://auth.example/flow?state=abc")
                .doesNotContain("href=");
        assertThat(button(card, "Open in browser")).isPresent();
        assertThat(button(card, "I've finished").orElseThrow().isVisible()).isFalse();
        verify(this.clientService, never()).completeElicitation(any(), any(), any());
    }

    @Test
    void openingTheLinkLetsTheUserSayTheyFinished() {
        ElicitationRequestPrimitive card = show(new McpSchema.ElicitUrlRequest("Pay",
                "https://pay.example/checkout/42", "pay-1", null));

        test(button(card, "Open in browser").orElseThrow()).click();

        assertThat(this.openedLinks).containsExactly("pending-1");
        assertThat(button(card, "Decline").orElseThrow().isVisible()).isFalse();
        test(button(card, "I've finished").orElseThrow()).click();
        assertThat(answered().action()).isEqualTo(McpSchema.ElicitResult.Action.ACCEPT);
        assertThat(answered().content()).isNull();
    }

    @Test
    void linkThatIsNotHttpCannotBeOpenedOnlyDeclined() {
        ElicitationRequestPrimitive card = show(new McpSchema.ElicitUrlRequest("Run",
                "javascript:alert(1)", "bad-1", null));

        assertThat(button(card, "Open in browser")).isEmpty();
        assertThat(button(card, "Reopen in browser")).isEmpty();
        assertThat(texts(card)).anyMatch(text -> text.contains("Only http and https"));
        test(button(card, "Decline").orElseThrow()).click();
        assertThat(answered().action()).isEqualTo(McpSchema.ElicitResult.Action.DECLINE);
    }

    @Test
    void formAskingForASecretCarriesTheSpecWarning() {
        ElicitationRequestPrimitive card = show(McpSchema.ElicitFormRequest.builder("Connect your account",
                Map.of("type", "object", "properties", Map.of(
                        "username", Map.of("type", "string"),
                        "apiKey", Map.of("type", "string", "title", "API key")))).build());

        assertThat(texts(card)).anyMatch(text -> text.contains("This form asks for apiKey.")
                && text.contains("must not ask for passwords"));
    }

    @Test
    void aFormFieldIsLabelledWithTheTitleTheServerGave() {
        ElicitationRequestPrimitive card = show(McpSchema.ElicitFormRequest.builder("Book a desk",
                Map.of("type", "object", "properties", Map.of(
                        "guestName", Map.of("type", "string", "title", "Guest name"),
                        "floor", Map.of("type", "string")))).build());

        assertThat($(TextField.class, card).all()).extracting(TextField::getLabel)
                .containsExactlyInAnyOrder("Guest name", "floor");
    }

    @Test
    void ordinaryFormHasNoSecretWarning() {
        ElicitationRequestPrimitive card = show(McpSchema.ElicitFormRequest.builder("Pick a city",
                Map.of("type", "object", "properties", Map.of("city", Map.of("type", "string")))).build());

        assertThat(texts(card)).noneMatch(text -> text.contains("This form asks for"));
    }

    @Test
    void cancellingALinkRequestAnswersCancelWithoutOpeningAnything() {
        ElicitationRequestPrimitive card = show(new McpSchema.ElicitUrlRequest("Sign in",
                "https://auth.example/flow", "flow-2", null));

        test(button(card, "Cancel").orElseThrow()).click();

        assertThat(answered().action()).isEqualTo(McpSchema.ElicitResult.Action.CANCEL);
        assertThat(this.openedLinks).isEmpty();
    }

    @Test
    void linkWithoutAHostIsShownAsAnUnknownSite() {
        ElicitationRequestPrimitive card = show(new McpSchema.ElicitUrlRequest("Write to us",
                "mailto:someone@example.com", "mail-1", null));

        assertThat(texts(card)).contains("Unknown site");
        assertThat(button(card, "Open in browser")).isEmpty();
    }
}

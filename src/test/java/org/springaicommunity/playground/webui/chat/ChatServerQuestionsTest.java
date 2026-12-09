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

import com.vaadin.browserless.SpringBrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.server.VaadinSession;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.client.McpClientService;
import org.springaicommunity.playground.service.mcp.client.McpNotificationStore.PendingElicitation;
import org.springaicommunity.playground.service.mcp.client.McpTransportType;
import org.springaicommunity.playground.webui.mcp.inspector.primitives.client.ElicitationRequestPrimitive;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringBootTest
class ChatServerQuestionsTest extends SpringBrowserlessTest {

    private static final McpServerInfo SERVER = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "link-desk",
            "", 0L, 0L, "{}");

    private final McpClientService clientService = mock(McpClientService.class);
    private final List<PendingElicitation> pending = new ArrayList<>();
    private final AtomicReference<Runnable> pendingListener = new AtomicReference<>();
    private final AtomicBoolean unsubscribed = new AtomicBoolean();

    private ChatServerQuestions watch() {
        when(this.clientService.snapshotPendingElicitations(eq(SERVER))).thenAnswer(call -> List.copyOf(this.pending));
        when(this.clientService.subscribePendingChange(eq(SERVER), any())).thenAnswer(call -> {
            this.pendingListener.set(call.getArgument(1));
            return (Runnable) () -> this.unsubscribed.set(true);
        });
        return ChatServerQuestions.watch(UI.getCurrent(), this.clientService, List.of(SERVER));
    }

    private static PendingElicitation linkQuestion(String id) {
        return new PendingElicitation(id, new McpSchema.ElicitUrlRequest("Sign in", "https://auth.example/flow",
                "flow-" + id, null), new CompletableFuture<>(), Instant.now().plusSeconds(180));
    }

    private static void runQueuedUiAccess() {
        VaadinSession session = VaadinSession.getCurrent();
        session.unlock();
        session.lock();
    }

    private List<Dialog> openDialogs() {
        return $(Dialog.class).all().stream().filter(Dialog::isOpened).toList();
    }

    @Test
    void questionArrivingDuringATurnOpensItsCardInADialog() {
        ChatServerQuestions questions = watch();
        assertThat(openDialogs()).isEmpty();

        this.pending.add(linkQuestion("q1"));
        this.pendingListener.get().run();
        runQueuedUiAccess();

        assertThat(questions.openQuestionIds()).containsExactly("q1");
        Dialog dialog = openDialogs().getFirst();
        assertThat(dialog.getHeaderTitle()).isEqualTo("link-desk asks");
        assertThat($(ElicitationRequestPrimitive.class, dialog).all()).hasSize(1);
        questions.close();
    }

    @Test
    void answeredQuestionClosesItsDialog() {
        this.pending.add(linkQuestion("q1"));
        ChatServerQuestions questions = watch();
        assertThat(openDialogs()).hasSize(1);

        this.pending.clear();
        this.pendingListener.get().run();
        runQueuedUiAccess();

        assertThat(questions.openQuestionIds()).isEmpty();
        assertThat(openDialogs()).isEmpty();
        questions.close();
    }

    @Test
    void endingTheTurnStopsWatchingAndClosesDialogs() {
        this.pending.add(linkQuestion("q1"));
        ChatServerQuestions questions = watch();

        questions.close();

        assertThat(this.unsubscribed).isTrue();
        assertThat(openDialogs()).isEmpty();
        this.pending.add(linkQuestion("q2"));
        questions.sync();
        assertThat(openDialogs()).isEmpty();
    }
}

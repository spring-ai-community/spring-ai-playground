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
package org.springaicommunity.playground.webui.mcp.inspector;

import com.vaadin.browserless.SpringBrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.client.McpClientService;
import org.springaicommunity.playground.service.mcp.client.McpNotificationStore.PendingElicitation;
import org.springaicommunity.playground.service.mcp.client.McpTransportType;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringBootTest
class ElicitationTabTest extends SpringBrowserlessTest {

    private static final McpServerInfo SERVER = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, "link-desk",
            "", 0L, 0L, "{}");

    private final McpClientService clientService = mock(McpClientService.class);

    private static PendingElicitation linkRequest(String pendingId) {
        return new PendingElicitation(pendingId, new McpSchema.ElicitUrlRequest("Sign in",
                "https://auth.example/flow", "flow-" + pendingId, null), new CompletableFuture<>(),
                Instant.now().plusSeconds(180));
    }

    private ElicitationTab tabShowing(PendingElicitation... pending) {
        when(this.clientService.snapshotPendingElicitations(SERVER)).thenReturn(List.of(pending));
        ElicitationTab tab = new ElicitationTab(SERVER, this.clientService);
        UI.getCurrent().add(tab);
        return tab;
    }

    private List<String> buttonTexts(ElicitationTab tab) {
        return $(Button.class, tab).all().stream().filter(Button::isVisible).map(Button::getText).toList();
    }

    @Test
    void withNothingPendingTheTabSaysRequestsArriveAsAFormOrALink() {
        ElicitationTab tab = tabShowing();

        assertThat(tab.getElement().getTextRecursively()).contains("No pending elicitation requests. When the "
                + "server asks for input it appears here as a form, or as a link to open in your browser.");
        assertThat($(Button.class, tab).all()).isEmpty();
    }

    @Test
    void anOpenedLinkStaysOpenedWhenTheTabRendersAgain() {
        ElicitationTab tab = tabShowing(linkRequest("first"));
        assertThat(buttonTexts(tab)).contains("Open in browser", "Decline").doesNotContain("I've finished");

        $(Button.class, tab).all().stream().filter(button -> "Open in browser".equals(button.getText()))
                .findFirst().orElseThrow().click();
        tab.render();

        assertThat(buttonTexts(tab)).contains("Reopen in browser", "I've finished")
                .doesNotContain("Open in browser", "Decline");
    }

    @Test
    void anAnsweredLinkIsForgottenSoTheSameIdStartsUnopenedAgain() {
        ElicitationTab tab = tabShowing(linkRequest("first"));
        $(Button.class, tab).all().stream().filter(button -> "Open in browser".equals(button.getText()))
                .findFirst().orElseThrow().click();

        when(this.clientService.snapshotPendingElicitations(SERVER)).thenReturn(List.of(linkRequest("second")));
        tab.render();
        when(this.clientService.snapshotPendingElicitations(SERVER)).thenReturn(List.of(linkRequest("first")));
        tab.render();

        assertThat(buttonTexts(tab)).contains("Open in browser").doesNotContain("Reopen in browser");
    }
}

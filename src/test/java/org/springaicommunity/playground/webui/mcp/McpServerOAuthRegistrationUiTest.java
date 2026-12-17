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
package org.springaicommunity.playground.webui.mcp;

import com.vaadin.browserless.SpringBrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.server.VaadinSession;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.mcp.McpRegistrationService;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.McpServerInfoService;
import org.springaicommunity.playground.service.mcp.catalog.McpCategoryService;
import org.springaicommunity.playground.service.mcp.catalog.McpTagSuggestionService;
import org.springaicommunity.playground.service.mcp.client.McpClientService;
import org.springaicommunity.playground.service.mcp.client.McpTransportType;
import org.springaicommunity.playground.service.mcp.risk.McpRegistrationRiskPreview;
import org.springaicommunity.playground.service.mcp.risk.McpRegistrationRiskPreview.RegistrationInput;
import org.springaicommunity.playground.service.mcp.risk.McpRegistrationRiskPreview.RegistrationPreview;
import org.springaicommunity.playground.service.oauth.McpOAuthAutomaticClient;
import org.springaicommunity.playground.service.oauth.McpOAuthRegistrationException;
import org.springaicommunity.playground.service.tool.ToolManifest.Sandbox.RiskLevel;
import org.springframework.boot.test.context.SpringBootTest;

import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeSupport;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
class McpServerOAuthRegistrationUiTest extends SpringBrowserlessTest {

    private static final String SERVER_NAME = "Linear";
    private static final String REGISTRATION_ID = "mcp-streamable_http-Linear";
    private static final McpServerInfo SAVED = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, SERVER_NAME,
            "issue tracker", 1L, 1L,
            "{\"url\":\"https://mcp.linear.app/mcp\",\"oauth\":{\"issuer-uri\":\"https://mcp.linear.app\"}}",
            McpServerInfo.DEFAULT_CATEGORY, Set.of(), 1_000L);

    private final McpServerInfoService infoService = mock(McpServerInfoService.class);
    private final PropertyChangeSupport events = new PropertyChangeSupport(this);
    private final List<PropertyChangeEvent> received = new CopyOnWriteArrayList<>();

    private static McpOAuthAutomaticClient registeredClient(String clientId) {
        return new McpOAuthAutomaticClient(REGISTRATION_ID, "fingerprint", "https://mcp.linear.app/mcp",
                "https://mcp.linear.app", "https://mcp.linear.app/authorize", "https://mcp.linear.app/token",
                List.of(), clientId, null, "none", List.of(), 0L);
    }

    private McpServerConfigView mountSavedServer() {
        when(infoService.getMcpServerInfos()).thenReturn(Map.of(McpTransportType.STREAMABLE_HTTP, List.of(SAVED)));
        when(infoService.findByServerName(SERVER_NAME)).thenReturn(Optional.of(SAVED));
        McpRegistrationRiskPreview riskPreview = mock(McpRegistrationRiskPreview.class);
        when(riskPreview.preview(any(RegistrationInput.class)))
                .thenReturn(new RegistrationPreview(RiskLevel.L1, null, Map.of(), false));
        this.events.addPropertyChangeListener(this.received::add);
        McpServerConfigView view = new McpServerConfigView(SAVED, infoService, mock(McpClientService.class),
                mock(McpCategoryService.class), mock(McpTagSuggestionService.class), riskPreview,
                mock(McpRegistrationService.class), this.events);
        UI.getCurrent().add(view);
        return view;
    }

    private List<Button> shownButtons(McpServerConfigView view, String text) {
        return $(Button.class, view).withCondition(candidate -> text.equals(candidate.getText())).all();
    }

    private Button button(McpServerConfigView view, String text) {
        return shownButtons(view, text).getFirst();
    }

    private String registrationStatus(McpServerConfigView view) {
        return $(Span.class, view).all().stream().map(Span::getText)
                .filter(text -> text != null && (text.startsWith("Registered automatically")
                        || text.startsWith("Not registered yet")))
                .findFirst().orElseThrow();
    }

    private List<PropertyChangeEvent> awaitReconnectEvent() throws InterruptedException {
        return pollUntil(() -> {
            VaadinSession session = VaadinSession.getCurrent();
            session.getService().runPendingAccessTasks(session);
            return this.received;
        }, list -> !list.isEmpty());
    }

    @Test
    void anUnregisteredServerKeepsAuthorizeDisabledUntilSaveAndConnectRegistersIt() {
        when(infoService.automaticOAuthClient(SAVED)).thenReturn(Optional.empty());

        McpServerConfigView view = mountSavedServer();

        assertThat(registrationStatus(view)).startsWith("Not registered yet");
        assertThat(button(view, "Authorize").isEnabled()).isFalse();
        assertThat(shownButtons(view, "Register again")).isEmpty();
    }

    @Test
    void registerAgainShowsTheNewClientAndRefreshesTheScreen() throws InterruptedException {
        when(infoService.automaticOAuthClient(SAVED)).thenReturn(Optional.of(registeredClient("first-client")));
        McpServerConfigView view = mountSavedServer();
        assertThat(registrationStatus(view)).contains("https://mcp.linear.app").contains("first-client");
        assertThat(button(view, "Authorize").isEnabled()).isTrue();
        when(infoService.automaticOAuthClient(SAVED)).thenReturn(Optional.of(registeredClient("second-client")));
        when(infoService.registerOAuthClientAgain(SAVED)).thenReturn(Optional.of(registeredClient("second-client")));

        test(button(view, "Register again")).click();
        List<PropertyChangeEvent> reconnects = awaitReconnectEvent();

        verify(infoService).registerOAuthClientAgain(SAVED);
        assertThat(registrationStatus(view)).contains("second-client");
        assertThat(reconnects).singleElement().satisfies(event -> assertThat(event.getPropertyName())
                .isEqualTo(McpServerView.MCP_CONNECTION_OAUTH_CLIENT_EVENT));
        assertThat($(Notification.class).all()).anyMatch(notification ->
                String.valueOf(notification.getElement().getProperty("text"))
                        .contains("Registered a new client - click Authorize to grant access."));
    }

    @Test
    void aFailedRegistrationIsReportedWithItsReason() throws InterruptedException {
        when(infoService.automaticOAuthClient(SAVED)).thenReturn(Optional.of(registeredClient("first-client")));
        McpServerConfigView view = mountSavedServer();
        doThrow(new McpOAuthRegistrationException("https://mcp.linear.app refused the registration"))
                .when(infoService).registerOAuthClientAgain(SAVED);
        when(infoService.automaticOAuthClient(SAVED)).thenReturn(Optional.empty());

        test(button(view, "Register again")).click();
        awaitReconnectEvent();

        assertThat($(Notification.class).all()).anyMatch(notification ->
                String.valueOf(notification.getElement().getProperty("text"))
                        .contains("Registering again failed: https://mcp.linear.app refused the registration"));
        assertThat(registrationStatus(view)).startsWith("Not registered yet");
        assertThat(button(view, "Authorize").isEnabled()).isFalse();
    }

    @Test
    void aRegistrationThatLeavesNoClientIsReportedAsFailed() throws InterruptedException {
        when(infoService.automaticOAuthClient(SAVED)).thenReturn(Optional.of(registeredClient("first-client")));
        McpServerConfigView view = mountSavedServer();
        when(infoService.automaticOAuthClient(SAVED)).thenReturn(Optional.empty());

        test(button(view, "Register again")).click();
        awaitReconnectEvent();

        assertThat($(Notification.class).all()).anyMatch(notification ->
                String.valueOf(notification.getElement().getProperty("text"))
                        .contains("Registering again failed: no client was registered"));
    }

    private static <T> T pollUntil(Supplier<T> supplier, Predicate<T> ready) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 10_000L;
        T value = supplier.get();
        while (!ready.test(value) && System.currentTimeMillis() < deadline) {
            Thread.sleep(50L);
            value = supplier.get();
        }
        return value;
    }

}

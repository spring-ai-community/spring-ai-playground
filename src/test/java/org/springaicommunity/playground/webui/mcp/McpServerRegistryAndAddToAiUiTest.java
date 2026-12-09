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
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.listbox.ListBox;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.internal.PendingJavaScriptInvocation;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.server.VaadinRequest;
import com.vaadin.flow.server.VaadinServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.config.ConsolePages;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.connect.AddToAiService;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryClient;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryFixtures;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryPickService;
import org.springaicommunity.playground.webui.common.AddToAiButton;
import org.springaicommunity.playground.webui.common.WorkspaceSettingsDrawer;
import org.springaicommunity.playground.webui.home.HomeView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class McpServerRegistryAndAddToAiUiTest extends SpringBrowserlessTest {

    @TestConfiguration
    static class OfflineRegistry {

        @Bean
        @Primary
        McpRegistryClient offlineRegistryClient() {
            return McpRegistryFixtures.searchClient();
        }
    }

    @Test
    void theHomeButtonOpensThePopupWithTheAddressOfTheBrowsersRequest() {
        AddToAiButton button = $(AddToAiButton.class, navigate(HomeView.class)).single();

        assertThat(popupArgumentsAfterClicking(button))
                .startsWith(AddToAiService.BUILT_IN_SERVER_NAME, requestOrigin() + "/mcp");
    }

    @Test
    void theDrawerShowsTheSameAddressItHandsToThePopup() {
        WorkspaceSettingsDrawer drawer = $(WorkspaceSettingsDrawer.class, navigate(McpServerView.class)).first();
        drawer.open();
        roundTrip();

        assertThat($(Span.class, drawer).all()).extracting(Span::getText).contains(requestOrigin() + "/mcp");
        assertThat(popupArgumentsAfterClicking($(AddToAiButton.class, drawer).single()))
                .startsWith(AddToAiService.BUILT_IN_SERVER_NAME, requestOrigin() + "/mcp");
    }

    @Autowired
    McpRegistryPickService registryPicks;

    @AfterEach
    void forgetPicks() {
        this.registryPicks.pending().forEach(pick -> this.registryPicks.remove(pick.serverName()));
    }

    @Test
    void theSidebarSearchAddsAPickedServerToInactiveAndOpensItsForm() {
        McpServerView view = navigate(McpServerView.class);
        McpServerConnectionView sidebar = $(McpServerConnectionView.class, view).single();
        assertThat(registryButtons(view)).hasSize(1).allMatch(button -> isInside(button, sidebar));

        test(registrySearchField(sidebar)).setValue("weather");
        test(registryButtons(view).getFirst()).click();
        roundTrip();
        McpRegistrySearchDialog dialog = $(McpRegistrySearchDialog.class).single();
        assertThat($(TextField.class, dialog).first().getValue()).isEqualTo("weather");

        test(buttonsNamed(McpRegistrySearchDialog.ADD_LABEL, dialog).get(1)).click();
        roundTrip();

        assertThat(this.registryPicks.pending()).extracting(McpServerInfo::serverName).containsExactly("weather");
        assertThat(sidebar.isRegistryPick(this.registryPicks.pending().getFirst())).isTrue();
        assertThat($(ListBox.class, sidebar).all()).anyMatch(box -> box.getListDataView().getItems()
                .anyMatch(item -> "weather".equals(((McpServerInfo) item).serverName())));
        McpServerConfigView form = $(McpServerConfigView.class, view).first();
        assertThat($(TextField.class, form).all()).extracting(TextField::getValue)
                .contains("weather", "Bearer ${COM_ACME_WEATHER_API_KEY}");
    }

    private TextField registrySearchField(McpServerConnectionView sidebar) {
        return $(TextField.class, sidebar).withCondition(field -> McpServerConnectionView.REGISTRY_SEARCH_LABEL
                .equals(field.getElement().getAttribute("aria-label"))).single();
    }

    private static boolean isInside(Component child, Component ancestor) {
        for (Optional<Component> parent = child.getParent(); parent.isPresent(); parent = parent.get().getParent()) {
            if (parent.get() == ancestor) return true;
        }
        return false;
    }

    private List<Object> popupArgumentsAfterClicking(AddToAiButton button) {
        UI.getCurrent().getInternals().dumpPendingJavaScriptInvocations();
        test(button).click();
        return UI.getCurrent().getInternals().dumpPendingJavaScriptInvocations().stream()
                .map(PendingJavaScriptInvocation::getInvocation)
                .filter(invocation -> invocation.getExpression().contains("window.playgroundAddToAi.open"))
                .findFirst().orElseThrow().getParameters();
    }

    private static String requestOrigin() {
        return ConsolePages.origin((VaadinServletRequest) VaadinRequest.getCurrent());
    }

    private List<Button> registryButtons(Component view) {
        return $(Button.class, view).withCondition(button -> McpServerConnectionView.REGISTRY_SEARCH_LABEL
                .equals(button.getElement().getAttribute("aria-label"))).all();
    }

    private List<Button> buttonsNamed(String text, Component parent) {
        return $(Button.class, parent).withCondition(button -> text.equals(button.getText())).all();
    }
}

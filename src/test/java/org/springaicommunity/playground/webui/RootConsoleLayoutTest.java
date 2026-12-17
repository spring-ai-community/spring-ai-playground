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
package org.springaicommunity.playground.webui;

import com.vaadin.browserless.SpringBrowserlessTest;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.popover.Popover;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.ConsoleAccess;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.ConsoleInfo;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.ConsoleReason;
import org.springaicommunity.playground.webui.common.AddToAiButton;
import org.springaicommunity.playground.webui.common.ContentWorkspaceView;
import org.springaicommunity.playground.webui.common.WorkspaceSettingsDrawer;
import org.springaicommunity.playground.webui.home.HomeView;
import org.springaicommunity.playground.webui.mcp.McpServerView;
import org.springaicommunity.playground.webui.tool.ToolStudioView;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.util.Collection;
import java.util.List;
import java.util.function.BiConsumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;

@SpringBootTest
class RootConsoleLayoutTest extends SpringBrowserlessTest {

    @MockitoSpyBean
    private ShipyardService shipyardService;

    @Test
    void theRootAppKeepsEveryViewsOwnTitleAndTheShipButtons() {
        Component home = navigate(HomeView.class);
        SpringAiPlaygroundAppLayout layout = ShippedConsoleLayoutTest.layoutOf(home);
        assertThat(UI.getCurrent().getInternals().getTitle()).isEqualTo("Home");
        assertThat(ShippedConsoleLayoutTest.tabLabels(layout)).contains("Shipyard");
        assertThat(layout.getClassNames()).doesNotContain(SpringAiPlaygroundAppLayout.SHIPPED_CLASS);

        Component toolStudio = navigate(ToolStudioView.class);
        assertThat(UI.getCurrent().getInternals().getTitle()).isEqualTo("Tool Studio");
        assertThat(shipActions(toolStudio)).containsExactly("Ship MCP Server");

        Component mcpServer = navigate(McpServerView.class);
        assertThat(UI.getCurrent().getInternals().getTitle()).isEqualTo("MCP Server");
        assertThat(shipActions(mcpServer)).containsExactly("Ship MCP Server");
    }

    @Test
    void theRootAppsHomeAndBuiltInServerDrawerOfferAddToAi() {
        assertThat($(AddToAiButton.class, navigate(HomeView.class)).all()).hasSize(1);

        WorkspaceSettingsDrawer drawer = $(WorkspaceSettingsDrawer.class, navigate(McpServerView.class)).first();
        drawer.open();
        assertThat($(AddToAiButton.class, drawer).all()).hasSize(1);
        assertThat(drawer.getElement().getTextRecursively()).contains("Connect an AI app");
    }

    @Test
    void theInstanceSwitcherIsHiddenUntilAServerHasBeenShipped() {
        doReturn(false).when(this.shipyardService).hasServers();

        SpringAiPlaygroundAppLayout layout = ShippedConsoleLayoutTest.layoutOf(navigate(HomeView.class));

        assertThat(visibleSwitchers(layout)).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void theInstanceSwitcherListsEveryServerAsALaunchLinkAndFillsInTheStateWhenItArrives() {
        doReturn(true).when(this.shipyardService).hasServers();
        doReturn(List.of("cafe-desk", "bike-desk")).when(this.shipyardService).serverNames();
        doAnswer(invocation -> {
            BiConsumer<String, ConsoleInfo> onLoaded = invocation.getArgument(1);
            Collection<String> names = invocation.getArgument(0);
            assertThat(names).containsExactly("cafe-desk", "bike-desk");
            onLoaded.accept("cafe-desk", new ConsoleInfo("http://localhost:18282", ConsoleAccess.TOKEN, null));
            onLoaded.accept("bike-desk", new ConsoleInfo("http://localhost:18283", ConsoleAccess.UNAVAILABLE,
                    ConsoleReason.NOT_RUNNING));
            return null;
        }).when(this.shipyardService).loadConsoleInfo(any(), any());
        SpringAiPlaygroundAppLayout layout = ShippedConsoleLayoutTest.layoutOf(navigate(HomeView.class));
        assertThat(visibleSwitchers(layout)).hasSize(1);

        Popover popover = $(Popover.class, layout).first();
        popover.open();
        roundTrip();

        List<Anchor> links = $(Anchor.class, popover).all().stream()
                .filter(anchor -> anchor.getElement().hasAttribute("router-ignore")).toList();
        assertThat(links).hasSize(2);
        assertThat(links.get(0).getHref()).isEqualTo("/ui/console/cafe-desk");
        assertThat(links.get(0).getElement().getAttribute("target")).isEqualTo("_blank");
        assertThat(links.get(1).getHref()).as("a stopped server has no link").isEmpty();
        assertThat(popover.getElement().getTextRecursively())
                .contains("This app · Spring AI Playground")
                .contains("running · localhost:18282 · token")
                .contains("Run the server first")
                .contains("Manage in Shipyard");
    }

    @Test
    void anInstanceRowSaysWhenTheServerIsAnOlderImageItsStatusIsUnreadOrItsLookupFailed() {
        assertThat(SpringAiPlaygroundAppLayout.instanceState(new ConsoleInfo("http://localhost:18282",
                ConsoleAccess.LEGACY, ConsoleReason.OLDER_IMAGE))).isEqualTo("running · localhost:18282 · older image");
        assertThat(SpringAiPlaygroundAppLayout.instanceState(new ConsoleInfo("https://build.example.com:18400",
                ConsoleAccess.UNKNOWN, ConsoleReason.STATUS_UNREAD)))
                .isEqualTo("running · build.example.com:18400 · status unread");
        assertThat(SpringAiPlaygroundAppLayout.instanceState(new ConsoleInfo("http://localhost:18282",
                ConsoleAccess.OPEN, null))).isEqualTo("running · localhost:18282");
        assertThat(SpringAiPlaygroundAppLayout.instanceState(new ConsoleInfo(null, ConsoleAccess.UNAVAILABLE,
                ConsoleReason.LOOKUP_FAILED, "No server named 'gone'"))).isEqualTo("No server named 'gone'");
        assertThat(SpringAiPlaygroundAppLayout.instanceState(new ConsoleInfo(null, ConsoleAccess.UNAVAILABLE,
                null))).isEqualTo("unavailable");
    }

    private List<String> shipActions(Component view) {
        return ((ContentWorkspaceView) view).getHeaderEndMenuBar().getItems().stream()
                .flatMap(item -> item.getChildren())
                .filter(Button.class::isInstance).map(button -> ((Button) button).getTooltip().getText())
                .filter(tooltip -> tooltip != null && tooltip.startsWith("Ship")).toList();
    }

    private List<Button> visibleSwitchers(SpringAiPlaygroundAppLayout layout) {
        return $(Button.class, layout).withCondition(button ->
                SpringAiPlaygroundAppLayout.INSTANCES_LABEL.equals(button.getText())).all();
    }

}

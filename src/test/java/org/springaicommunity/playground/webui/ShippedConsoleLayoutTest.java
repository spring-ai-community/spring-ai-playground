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
import com.vaadin.browserless.mocks.MockRequest;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.server.VaadinRequest;
import com.vaadin.flow.server.VaadinServletRequest;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletRequestWrapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.console.ConsoleAccessService;
import org.springaicommunity.playground.service.console.ConsoleAccessService.Mode;
import org.springaicommunity.playground.service.console.ConsoleAccessService.ReturnLink;
import org.springaicommunity.playground.service.console.ConsoleIdentity;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService;
import org.springaicommunity.playground.webui.common.AddToAiButton;
import org.springaicommunity.playground.webui.common.ContentWorkspaceView;
import org.springaicommunity.playground.webui.common.WorkspaceSettingsDrawer;
import org.springaicommunity.playground.webui.home.HomeView;
import org.springaicommunity.playground.webui.mcp.McpServerView;
import org.springaicommunity.playground.webui.shipyard.ShipyardView;
import org.springaicommunity.playground.webui.tool.ToolStudioView;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.util.List;
import org.springframework.context.ApplicationContext;
import org.springaicommunity.playground.webui.chat.ChatView;
import java.lang.reflect.Constructor;
import java.util.Arrays;
import org.springframework.ai.chat.model.ChatModel;
import org.springaicommunity.playground.webui.vectorstore.VectorStoreView;
import org.springaicommunity.playground.webui.vectorstore.VectorStorePipelineRunView;
import org.springaicommunity.playground.service.vectorstore.RagPipeline;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;

@SpringBootTest
class ShippedConsoleLayoutTest extends SpringBrowserlessTest {

    @TestConfiguration
    static class ShippedIdentity {

        @Bean
        @Primary
        ConsoleIdentity shippedConsoleIdentity() {
            return ConsoleIdentity.shipped("cafe-desk", "0.2.0", "local");
        }
    }

    @MockitoSpyBean
    private ConsoleAccessService accessService;

    @Autowired
    private ConsoleIdentity identity;

    @Autowired
    private ObjectProvider<ShipyardService> shipyardServiceProvider;

    @Test
    void aShippedServerNamesItselfInTheTitleAndHidesTheShipyardTab() {
        Component view = navigate(HomeView.class);
        SpringAiPlaygroundAppLayout layout = layoutOf(view);

        assertThat(UI.getCurrent().getInternals().getTitle()).isEqualTo("cafe-desk · Home");
        assertThat(layout.getElement().getTextRecursively())
                .contains("cafe-desk").contains("Shipyard server · local");
        assertThat(tabLabels(layout)).containsExactly("Home", "Tool Studio", "MCP Server", "Vector Database",
                "Agentic Chat", "Observability");
        assertThat($(Button.class, layout).withCondition(button ->
                SpringAiPlaygroundAppLayout.INSTANCES_LABEL.equals(button.getText())).all()).isEmpty();
        assertThat(layout.getClassNames()).contains(SpringAiPlaygroundAppLayout.SHIPPED_CLASS);
        assertThat(view.getElement().getTextRecursively())
                .contains("Shipped from Spring AI Playground as the MCP server cafe-desk, running on target local");
    }

    @Test
    void aShippedServerOffersNoWayIntoShipyard() {
        Component toolStudio = navigate(ToolStudioView.class);
        assertThat(UI.getCurrent().getInternals().getTitle()).isEqualTo("cafe-desk · Tool Studio");
        assertThat(shipActions(toolStudio)).isEmpty();

        Component mcpServer = navigate(McpServerView.class);
        assertThat(shipActions(mcpServer)).isEmpty();

        navigate(HomeView.class);
        UI.getCurrent().navigate(ShipyardView.class);
        assertThat(UI.getCurrent().getCurrentView()).isInstanceOf(HomeView.class);
    }

    @Test
    void aShippedServersScreensDoNotOfferThePlaygroundsAddToAi() {
        assertThat($(AddToAiButton.class, navigate(HomeView.class)).all()).isEmpty();

        WorkspaceSettingsDrawer drawer = $(WorkspaceSettingsDrawer.class, navigate(McpServerView.class)).first();
        drawer.open();
        assertThat($(AddToAiButton.class, drawer).all()).isEmpty();
        assertThat(drawer.getElement().getTextRecursively())
                .contains("AI management").doesNotContain("Connect an AI app");
    }

    @Test
    void aLockedServerTakesTheWayBackFromItsSessionAndOffersToLockTheScreens() {
        doReturn(Mode.TOKEN).when(this.accessService).mode();
        String session = this.accessService.openSession(new ReturnLink("https://root.example.com"));
        currentRequest().addCookie(new Cookie("saip-ui-cafe-desk", session));
        currentRequest().addCookie(new Cookie("saip-back-cafe-desk", "http%3A%2F%2Flocalhost%3A8282"));

        SpringAiPlaygroundAppLayout layout = layoutForThisRequest();

        assertThat(backLinks(layout)).singleElement().extracting(Anchor::getHref)
                .isEqualTo("https://root.example.com");
        Button lock = lockButton(layout).getFirst();
        UI.getCurrent().getInternals().dumpPendingJavaScriptInvocations();
        test(lock).click();
        assertThat(UI.getCurrent().getInternals().dumpPendingJavaScriptInvocations())
                .anySatisfy(invocation -> {
                    assertThat(invocation.getInvocation().getExpression()).contains("fetch(");
                    assertThat(invocation.getInvocation().getParameters())
                            .containsExactly(ConsoleAccessService.LOGOUT_PATH, ConsoleAccessService.LOGIN_PATH);
                });
    }

    @Test
    void anOpenServerTakesTheWayBackFromALoopbackBackCookieAndHasNoLockButton() {
        doReturn(Mode.OPEN).when(this.accessService).mode();
        currentRequest().addCookie(new Cookie("saip-back-cafe-desk", "http%3A%2F%2Flocalhost%3A8282"));

        SpringAiPlaygroundAppLayout layout = layoutForThisRequest();

        assertThat(backLinks(layout)).singleElement().extracting(Anchor::getHref)
                .isEqualTo("http://localhost:8282");
        assertThat(lockButton(layout)).isEmpty();
    }

    @Test
    void anOpenServerDropsAForeignBackCookie() {
        doReturn(Mode.OPEN).when(this.accessService).mode();
        currentRequest().addCookie(new Cookie("saip-back-cafe-desk", "https%3A%2F%2Froot.example.com"));

        assertThat(backLinks(layoutForThisRequest())).isEmpty();
    }

    @Test
    void anOpenServerDropsABackCookieThatDoesNotDecode() {
        doReturn(Mode.OPEN).when(this.accessService).mode();
        currentRequest().addCookie(new Cookie("saip-back-cafe-desk", "http%3A%2F%2Flocalhost%3A8282%zz"));

        assertThat(backLinks(layoutForThisRequest())).isEmpty();
    }

    private SpringAiPlaygroundAppLayout layoutForThisRequest() {
        SpringAiPlaygroundAppLayout layout = new SpringAiPlaygroundAppLayout(this.identity, this.accessService,
                this.shipyardServiceProvider);
        UI.getCurrent().add(layout);
        return layout;
    }

    private static MockRequest currentRequest() {
        ServletRequest request = (VaadinServletRequest) VaadinRequest.getCurrent();
        while (request instanceof ServletRequestWrapper wrapper) {
            request = wrapper.getRequest();
        }
        return (MockRequest) request;
    }

    private List<Anchor> backLinks(SpringAiPlaygroundAppLayout layout) {
        return $(Anchor.class, layout).withCondition(anchor ->
                anchor.getElement().getTextRecursively().contains(SpringAiPlaygroundAppLayout.BACK_LABEL)).all();
    }

    private List<Button> lockButton(SpringAiPlaygroundAppLayout layout) {
        return $(Button.class, layout).withCondition(button ->
                SpringAiPlaygroundAppLayout.LOCK_LABEL.equals(button.getText())).all();
    }

    private List<String> shipActions(Component view) {
        return ((ContentWorkspaceView) view).getHeaderEndMenuBar().getItems().stream()
                .flatMap(item -> item.getChildren())
                .filter(Button.class::isInstance).map(button -> ((Button) button).getTooltip().getText())
                .filter(tooltip -> tooltip != null && tooltip.startsWith("Ship")).toList();
    }

    static SpringAiPlaygroundAppLayout layoutOf(Component view) {
        Component current = view;
        while (current != null && !(current instanceof SpringAiPlaygroundAppLayout)) {
            current = current.getParent().orElse(null);
        }
        assertThat(current).as("app layout around the view").isNotNull();
        return (SpringAiPlaygroundAppLayout) current;
    }

    static List<String> tabLabels(SpringAiPlaygroundAppLayout layout) {
        Tabs tabs = layout.getChildren().filter(Tabs.class::isInstance).map(Tabs.class::cast).findFirst()
                .orElseThrow();
        return tabs.getChildren().filter(Tab.class::isInstance)
                .map(tab -> tab.getElement().getTextRecursively().trim()).toList();
    }

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void aChatOnAShippedServerCarriesTheServerNameInItsTitle() {
        navigate(ChatView.class);

        assertThat(UI.getCurrent().getInternals().getTitle()).isEqualTo("cafe-desk · Agentic Chat");
    }

    @Test
    void aShippedServerWithoutATargetNamesOnlyItselfInTheSubtitleAndTheHomeTagline() {
        ConsoleIdentity withoutTarget = ConsoleIdentity.shipped("cafe-desk", "0.2.0", null);

        HomeView home = homeViewFor(withoutTarget);
        UI.getCurrent().add(home);

        assertThat(SpringAiPlaygroundAppLayout.subtitle(withoutTarget))
                .isEqualTo(SpringAiPlaygroundAppLayout.SHIPPED_SUBTITLE);
        assertThat(home.getElement().getTextRecursively())
                .contains("Shipped from Spring AI Playground as the MCP server cafe-desk")
                .doesNotContain("running on target");
    }

    private HomeView homeViewFor(ConsoleIdentity consoleIdentity) {
        Constructor<?> constructor = HomeView.class.getConstructors()[0];
        Object[] arguments = Arrays.stream(constructor.getParameterTypes()).map(type -> {
            if (type == ConsoleIdentity.class) return consoleIdentity;
            if (type == ObjectProvider.class) return this.applicationContext.getBeanProvider(ChatModel.class);
            return this.applicationContext.getBean(type);
        }).toArray();
        try {
            return (HomeView) constructor.newInstance(arguments);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("HomeView could not be built", e);
        }
    }

    @Test
    void aPipelineOnAShippedServerHasNoShipButton() {
        VectorStoreView view = navigate(VectorStoreView.class);
        VectorStorePipelineRunView runView = (VectorStorePipelineRunView) ReflectionTestUtils.getField(view,
                "vectorStorePipelineRunView");

        runView.showPipeline(new RagPipeline("p1", "naive", null, List.of(), null, null, null,
                new RagPipeline.GenerationConfig(true, null, null, true, null), 0L, 0L));

        assertThat(buttonTextsUnder(runView)).contains("Edit").doesNotContain("Ship");
    }

    private static List<String> buttonTextsUnder(Component root) {
        return descendants(root).filter(Button.class::isInstance).map(button -> ((Button) button).getText())
                .toList();
    }

    private static Stream<Component> descendants(Component root) {
        return Stream.concat(Stream.of(root), root.getChildren().flatMap(ShippedConsoleLayoutTest::descendants));
    }
}

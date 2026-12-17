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
import com.vaadin.flow.component.textfield.TextField;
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
import org.springaicommunity.playground.service.tool.ToolManifest.Sandbox.RiskLevel;
import org.springaicommunity.playground.webui.tool.StaticVariableForm;
import org.springframework.boot.test.context.SpringBootTest;

import java.beans.PropertyChangeSupport;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import com.vaadin.flow.component.internal.PendingJavaScriptInvocation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringBootTest
class McpServerSecretHeaderUiTest extends SpringBrowserlessTest {

    private static final String SERVER_NAME = "unit-desk";
    private static final String BEARER = "Bearer c0c9f459ad3246e9f61e73d22436abd9";

    private final McpServerInfoService infoService = mock(McpServerInfoService.class);

    private McpServerConfigView mountSavedServer(String headersJson) {
        McpServerInfo saved = new McpServerInfo(McpTransportType.STREAMABLE_HTTP, SERVER_NAME, "a shipped server", 1L,
                1L, "{\"url\":\"http://127.0.0.1:18282\",\"endpoint\":\"/mcp\",\"headers\":" + headersJson + "}",
                McpServerInfo.DEFAULT_CATEGORY, Set.of(), 1_000L);
        when(this.infoService.getMcpServerInfos())
                .thenReturn(Map.of(McpTransportType.STREAMABLE_HTTP, List.of(saved)));
        when(this.infoService.findByServerName(SERVER_NAME)).thenReturn(Optional.of(saved));
        McpRegistrationRiskPreview riskPreview = mock(McpRegistrationRiskPreview.class);
        when(riskPreview.preview(any(RegistrationInput.class)))
                .thenReturn(new RegistrationPreview(RiskLevel.L5, null, Map.of(), false));
        McpServerConfigView view = new McpServerConfigView(saved, this.infoService, mock(McpClientService.class),
                mock(McpCategoryService.class), mock(McpTagSuggestionService.class), riskPreview,
                mock(McpRegistrationService.class), new PropertyChangeSupport(this));
        UI.getCurrent().add(view);
        return view;
    }

    private StaticVariableForm headerRow(McpServerConfigView view, String headerName) {
        return $(StaticVariableForm.class, view).all().stream()
                .filter(row -> headerName.equals(row.getKey())).findFirst().orElseThrow();
    }

    private Button revealButton(StaticVariableForm row) {
        return (Button) $(TextField.class, row).all().getLast().getSuffixComponent();
    }

    @Test
    void aSavedBearerHeaderOpensMaskedAndTheEyeRevealsIt() {
        McpServerConfigView view = mountSavedServer(
                "{\"Authorization\":\"" + BEARER + "\",\"Accept\":\"application/json\"}");
        StaticVariableForm authorization = headerRow(view, "Authorization");

        assertThat(authorization.masked()).isTrue();
        assertThat(authorization.getValue()).isEqualTo(BEARER);
        assertThat(headerRow(view, "Accept").masked()).isFalse();
        assertThat(revealButton(headerRow(view, "Accept")).isVisible()).isFalse();

        test(revealButton(authorization)).click();

        assertThat(authorization.masked()).isFalse();
        assertThat(authorization.getValue()).isEqualTo(BEARER);
    }

    @Test
    void aHeaderThatReadsTheTokenFromTheEnvironmentStaysVisible() {
        McpServerConfigView view = mountSavedServer("{\"Authorization\":\"Bearer ${UNIT_DESK_TOKEN}\"}");

        assertThat(headerRow(view, "Authorization").masked()).isFalse();
    }

    private List<Object> maskStylesSentAfter(Runnable action) {
        UI.getCurrent().getInternals().dumpPendingJavaScriptInvocations();
        action.run();
        roundTrip();
        return UI.getCurrent().getInternals().dumpPendingJavaScriptInvocations().stream()
                .map(PendingJavaScriptInvocation::getInvocation)
                .filter(invocation -> invocation.getExpression().contains("webkitTextSecurity"))
                .map(invocation -> invocation.getParameters().getFirst()).toList();
    }

    @Test
    void theBrowserHidesTheCharactersOfASecretHeaderUntilTheEyeIsClicked() {
        McpServerConfigView[] mounted = new McpServerConfigView[1];

        List<Object> onOpen = maskStylesSentAfter(() -> mounted[0] = mountSavedServer(
                "{\"Authorization\":\"" + BEARER + "\"}"));
        List<Object> onReveal = maskStylesSentAfter(
                () -> test(revealButton(headerRow(mounted[0], "Authorization"))).click());

        assertThat(onOpen).contains("disc");
        assertThat(onReveal).containsOnly("none");
    }
}

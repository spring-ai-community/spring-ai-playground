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
package org.springaicommunity.playground.webui.common;

import com.vaadin.browserless.SpringBrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.internal.PendingJavaScriptInvocation;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.mcp.connect.AddToAiTarget;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class AddToAiButtonTest extends SpringBrowserlessTest {

    private static final String URL = "http://localhost:18400/mcp";

    private List<Object> popupArgumentsFor(AddToAiTarget target) {
        AddToAiButton button = new AddToAiButton(() -> target);
        UI.getCurrent().add(button);
        UI.getCurrent().getInternals().dumpPendingJavaScriptInvocations();
        test(button).click();
        return UI.getCurrent().getInternals().dumpPendingJavaScriptInvocations().stream()
                .map(PendingJavaScriptInvocation::getInvocation)
                .filter(invocation -> invocation.getExpression().contains(AddToAiButton.OPEN_EXPRESSION))
                .findFirst().orElseThrow().getParameters();
    }

    @Test
    void aVerifiedServerWithATokenIsHandedOverWithTheTokenAndWithoutAppIcons() {
        assertThat(popupArgumentsFor(new AddToAiTarget("cafe-desk", URL, Optional.of("tok"), true, true, false)))
                .startsWith("cafe-desk", URL, "tok", true, true, false);
    }

    @Test
    void anOpenUnverifiedServerIsHandedOverWithoutATokenAndWithAppIcons() {
        assertThat(popupArgumentsFor(new AddToAiTarget("cafe-desk", URL, Optional.empty(), false, false, true)))
                .startsWith("cafe-desk", URL, null, false, false, true);
    }

    @Test
    void theButtonCarriesItsLabelAndSaysWhatItDoes() {
        AddToAiButton button = new AddToAiButton(
                () -> new AddToAiTarget("cafe-desk", URL, Optional.empty(), false, false, true));

        assertThat(button.getText()).isEqualTo(AddToAiButton.LABEL);
        assertThat(button.getTooltip().getText()).isEqualTo(AddToAiButton.TOOLTIP);
    }
}

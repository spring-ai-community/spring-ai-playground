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

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.TextField;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.mcp.client.HttpConnectionParametersWithExtras.OAuth;
import org.springaicommunity.playground.service.oauth.McpOAuthAutomaticClient;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class OAuth21SubFormTest {

    private static final McpOAuthAutomaticClient REGISTERED = new McpOAuthAutomaticClient(
            "mcp-streamable_http-Linear", "fingerprint", "https://mcp.linear.app/mcp", "https://mcp.linear.app",
            "https://mcp.linear.app/authorize", "https://mcp.linear.app/token", List.of(), "client-abc", null,
            "none", List.of("read"), 0L);

    private final AtomicReference<Optional<McpOAuthAutomaticClient>> registered =
            new AtomicReference<>(Optional.empty());
    private final AtomicInteger registerAgainClicks = new AtomicInteger();
    private final OAuth21SubForm form = new OAuth21SubForm(() -> { }, () -> "mcp-streamable_http-Linear",
            this.registered::get, this.registerAgainClicks::incrementAndGet,
            registrationId -> List.of("http://localhost:8282/login/oauth2/code/" + registrationId,
                    "http://127.0.0.1:8282/login/oauth2/code/" + registrationId));

    private static Stream<Component> descendants(Component root) {
        return Stream.concat(Stream.of(root), root.getChildren().flatMap(OAuth21SubFormTest::descendants));
    }

    private Span spanStartingWith(String prefix) {
        return descendants(this.form).filter(Span.class::isInstance).map(Span.class::cast)
                .filter(span -> span.getText() != null && span.getText().startsWith(prefix))
                .findFirst().orElseThrow();
    }

    private Button button(String text) {
        return descendants(this.form).filter(Button.class::isInstance).map(Button.class::cast)
                .filter(candidate -> text.equals(candidate.getText()))
                .findFirst().orElseThrow();
    }

    private TextField clientIdField() {
        return descendants(this.form).filter(TextField.class::isInstance).map(TextField.class::cast)
                .filter(field -> "Client ID".equals(field.getLabel()))
                .findFirst().orElseThrow();
    }

    @Test
    void blankClientIdShowsTheAutomaticRegistrationStatusInsteadOfTheRedirectUri() {
        this.form.populate(new OAuth(null, null, null, null, null, List.of(), null));

        Span status = spanStartingWith("Not registered yet");
        assertThat(status.getParent().orElseThrow().isVisible()).isTrue();
        assertThat(button("Register again").isVisible()).isFalse();
        assertThat(spanStartingWith("Redirect URI").isVisible()).isFalse();
        assertThat(button("Authorize").isEnabled()).isFalse();
        assertThat(this.form.validateForSave()).isTrue();
        assertThat(this.form.toRecord().registersClientAutomatically()).isTrue();
    }

    @Test
    void registeredClientIsNamedAndCanBeRegisteredAgain() {
        this.registered.set(Optional.of(REGISTERED));
        this.form.populate(new OAuth(null, null, null, null, null, List.of(), null));

        Span status = spanStartingWith("Registered automatically");
        assertThat(status.getText()).contains("https://mcp.linear.app").contains("client-abc");
        Button registerAgain = button("Register again");
        assertThat(registerAgain.isVisible()).isTrue();
        assertThat(button("Authorize").isEnabled()).isTrue();

        registerAgain.click();

        assertThat(this.registerAgainClicks).hasValue(1);
    }

    @Test
    void typingAClientIdSwitchesBackToTheManualAppFlow() {
        this.form.populate(new OAuth(null, null, null, null, null, List.of(), null));

        clientIdField().setValue("my-client");

        assertThat(spanStartingWith("Redirect URI").isVisible()).isTrue();
        assertThat(spanStartingWith("Redirect URI").getText()).isEqualTo(
                "Redirect URI: http://localhost:8282/login/oauth2/code/mcp-streamable_http-Linear"
                        + " or http://127.0.0.1:8282/login/oauth2/code/mcp-streamable_http-Linear");
        assertThat(spanStartingWith("Not registered yet").getParent().orElseThrow().isVisible()).isFalse();
        assertThat(button("Authorize").isEnabled()).isFalse();
        assertThat(this.form.validateForSave()).isFalse();
    }
}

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
package org.springaicommunity.playground.webui.tool;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.textfield.TextField;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class StaticVariableFormTest {

    private static StaticVariableForm row(String key, String value) {
        StaticVariableForm form = new StaticVariableForm(1, removed -> { }, () -> { });
        form.update(Map.entry(key, value));
        return form;
    }

    private static Button revealButton(StaticVariableForm form) {
        TextField valueField = (TextField) form.getChildren().filter(TextField.class::isInstance).skip(1)
                .findFirst().orElseThrow();
        return (Button) valueField.getSuffixComponent();
    }

    @Test
    void aLiteralBearerTokenIsMaskedUntilRevealed() {
        StaticVariableForm form = row("Authorization", "Bearer c0c9f459ad3246e9f61e73d22436abd9");

        assertThat(form.secret()).isTrue();
        assertThat(form.masked()).isTrue();
        assertThat(revealButton(form).isVisible()).isTrue();

        revealButton(form).click();

        assertThat(form.masked()).isFalse();
        assertThat(revealButton(form).getTooltip().getText()).isEqualTo(StaticVariableForm.HIDE_TOOLTIP);
        assertThat(form.getValue()).isEqualTo("Bearer c0c9f459ad3246e9f61e73d22436abd9");
    }

    @Test
    void anEnvironmentReferenceOrAnOrdinaryValueStaysVisible() {
        assertThat(row("Authorization", "Bearer ${UNIT_DESK_TOKEN}").masked()).isFalse();
        assertThat(row("Accept", "application/json").masked()).isFalse();
        assertThat(revealButton(row("Accept", "application/json")).isVisible()).isFalse();
    }

    @Test
    void anApiKeyInAToolVariableIsMaskedToo() {
        assertThat(row("openWeatherApiKey", "6f1c2d3e4a5b6c7d8e9f0a1b").masked()).isTrue();
    }

}

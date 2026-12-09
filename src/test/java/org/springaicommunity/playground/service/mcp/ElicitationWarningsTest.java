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
package org.springaicommunity.playground.service.mcp;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ElicitationWarningsTest {

    @Test
    void onlyHttpAndHttpsLinksWithAHostCanBeOpened() {
        assertThat(ElicitationWarnings.openableLink("https://auth.example/flow")).isPresent();
        assertThat(ElicitationWarnings.openableLink("http://127.0.0.1:9000/x")).isPresent();
        assertThat(ElicitationWarnings.openableLink("javascript:alert(1)")).isEmpty();
        assertThat(ElicitationWarnings.openableLink("file:///etc/passwd")).isEmpty();
        assertThat(ElicitationWarnings.openableLink("data:text/html,hi")).isEmpty();
        assertThat(ElicitationWarnings.openableLink("https:///no-host")).isEmpty();
        assertThat(ElicitationWarnings.openableLink("not a url")).isEmpty();
        assertThat(ElicitationWarnings.openableLink(null)).isEmpty();
    }

    @Test
    void plainHttpsLinkHasNoWarning() {
        assertThat(ElicitationWarnings.linkWarnings("https://auth.example/flow?state=abc")).isEmpty();
    }

    @Test
    void riskyLinksAreNamed() {
        assertThat(ElicitationWarnings.linkWarnings("http://pay.example/x"))
                .containsExactly(ElicitationWarnings.NOT_ENCRYPTED);
        assertThat(ElicitationWarnings.linkWarnings("https://xn--pypal-4ve.com/login"))
                .containsExactly(ElicitationWarnings.LOOKALIKE_HOST);
        assertThat(ElicitationWarnings.linkWarnings("https://p\u0430ypal.com/login"))
                .contains(ElicitationWarnings.LOOKALIKE_HOST);
        assertThat(ElicitationWarnings.linkWarnings("https://bank.example@evil.example/login"))
                .contains(ElicitationWarnings.HIDDEN_USER);
        assertThat(ElicitationWarnings.linkWarnings("javascript:alert(1)"))
                .containsExactly(ElicitationWarnings.NOT_OPENABLE);
    }

    @Test
    void hostIsReadEvenWhenItIsNotAscii() {
        assertThat(ElicitationWarnings.hostOf("https://auth.example:8443/x")).isEqualTo("auth.example");
        assertThat(ElicitationWarnings.hostOf("https://p\u0430ypal.com/login")).isEqualTo("p\u0430ypal.com");
        assertThat(ElicitationWarnings.hostOf("javascript:alert(1)")).isNull();
    }

    @Test
    void codesThatOpenSomethingCountAsSecretsButWordsThatContainThemDoNot() {
        Map<String, Object> schema = Map.of("type", "object", "properties", Map.of(
                "accessCode", Map.of("type", "string"),
                "pin", Map.of("type", "string"),
                "sms", Map.of("type", "string", "title", "Verification code"),
                "shipping", Map.of("type", "string", "title", "Shipping option"),
                "postcode", Map.of("type", "string")));

        assertThat(ElicitationWarnings.secretLookingFields(schema))
                .containsExactlyInAnyOrder("accessCode", "pin", "sms");
    }

    @Test
    void secretLookingFieldsAreFoundByNameTitleOrDescription() {
        Map<String, Object> schema = Map.of("type", "object", "properties", Map.of(
                "password", Map.of("type", "string"),
                "key", Map.of("type", "string", "title", "API key"),
                "code", Map.of("type", "string", "description", "The card number on the front"),
                "city", Map.of("type", "string"),
                "email", Map.of("type", "string", "format", "email")));

        assertThat(ElicitationWarnings.secretLookingFields(schema)).containsExactlyInAnyOrder("password", "key", "code");
        assertThat(ElicitationWarnings.secretLookingFields(null)).isEmpty();
        assertThat(ElicitationWarnings.secretLookingFields(Map.of("type", "object"))).isEmpty();
    }
}

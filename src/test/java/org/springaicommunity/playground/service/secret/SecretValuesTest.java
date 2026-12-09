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
package org.springaicommunity.playground.service.secret;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SecretValuesTest {

    private static final String LONG_OPAQUE_VALUE = "c0c9f459ad3246e9f61e73d22436abd9";

    @Test
    void aNameThatMentionsAKeyTokenSecretPasswordOrCredentialIsASecretName() {
        assertThat(SecretValues.secretName("OPENAI_API_KEY")).isTrue();
        assertThat(SecretValues.secretName("github_token")).isTrue();
        assertThat(SecretValues.secretName("ClientSecret")).isTrue();
        assertThat(SecretValues.secretName("DB_PASSWORD")).isTrue();
        assertThat(SecretValues.secretName("aws-credentials")).isTrue();
        assertThat(SecretValues.secretName("REGION")).isFalse();
        assertThat(SecretValues.secretName(null)).isFalse();
    }

    @Test
    void authorizationAndCookieHeadersAreSecretAndPlainOnesAreNot() {
        assertThat(SecretValues.secretHeaderName("Authorization")).isTrue();
        assertThat(SecretValues.secretHeaderName("Cookie")).isTrue();
        assertThat(SecretValues.secretHeaderName("X-Api-Key")).isTrue();
        assertThat(SecretValues.secretHeaderName("Proxy-Authorization")).isFalse();
        assertThat(SecretValues.secretHeaderName("Accept")).isFalse();
        assertThat(SecretValues.secretHeaderName(null)).isFalse();
    }

    @Test
    void aLiteralValueUnderASecretNameIsALiteralSecret() {
        assertThat(SecretValues.literalSecretVariable("API_KEY", "short")).isTrue();
        assertThat(SecretValues.literalSecretHeader("Authorization", "Bearer abc")).isTrue();
    }

    @Test
    void aLongOpaqueValueIsALiteralSecretWhateverItIsCalled() {
        assertThat(SecretValues.literalSecretVariable("REGION", LONG_OPAQUE_VALUE)).isTrue();
        assertThat(SecretValues.literalSecretHeader("X-Trace", LONG_OPAQUE_VALUE)).isTrue();
        assertThat(SecretValues.literalSecretVariable("REGION", LONG_OPAQUE_VALUE.substring(0, 19))).isFalse();
        assertThat(SecretValues.literalSecretVariable("REGION", "a sentence that is long but has spaces")).isFalse();
    }

    @Test
    void aReferenceABlankOrAMissingValueIsNeverALiteralSecret() {
        assertThat(SecretValues.literalSecretVariable("API_KEY", "${OPENAI_API_KEY}")).isFalse();
        assertThat(SecretValues.literalSecretHeader("Authorization", "Bearer ${GITHUB_TOKEN}")).isFalse();
        assertThat(SecretValues.literalSecretVariable("API_KEY", " ")).isFalse();
        assertThat(SecretValues.literalSecretHeader("Authorization", null)).isFalse();
    }
}

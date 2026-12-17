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
package org.springaicommunity.playground.service.tool.runtime;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JsPasswordHelpersTest {

    private JsHelperTestContext js;

    @BeforeEach
    void setUp() {
        js = new JsHelperTestContext();
    }

    @AfterEach
    void tearDown() {
        js.close();
    }

    @Test
    void bcryptHashesAndVerifies() {
        String hash = (String) js.eval("safety.crypto.passwordHash('correct horse', { algorithm: 'bcrypt', cost: 5 })");
        assertThat(hash).matches("^\\$2b\\$05\\$[./A-Za-z0-9]{53}$");
        js.bind("hash", hash);
        assertThat(js.eval("safety.crypto.passwordVerify('correct horse', hash)")).isEqualTo(true);
        assertThat(js.eval("safety.crypto.passwordVerify('wrong horse', hash)")).isEqualTo(false);
    }

    @Test
    void bcryptVerifiesOpenwallVector() {
        assertThat(js.eval("safety.crypto.passwordVerify('U*U', "
                + "'$2a$05$CCCCCCCCCCCCCCCCCCCCC.E5YPO9kmyuRGyh0XouQYb4YMJKvyOeW')")).isEqualTo(true);
    }

    @Test
    void argon2idHashesAndVerifies() {
        String hash = (String) js.eval("safety.crypto.passwordHash('pässwörd', { algorithm: 'argon2id', cost: 1,"
                + " memoryKiB: 8192 })");
        assertThat(hash).startsWith("$argon2id$v=19$m=8192,t=1,p=1$");
        js.bind("hash", hash);
        assertThat(js.eval("safety.crypto.passwordVerify('pässwörd', hash)")).isEqualTo(true);
        assertThat(js.eval("safety.crypto.passwordVerify('password', hash)")).isEqualTo(false);
    }

    @Test
    void argon2idVerifiesVectorFromOpenSslImplementation() {
        assertThat(js.eval("safety.crypto.passwordVerify('password', "
                + "'$argon2id$v=19$m=65536,t=2,p=4$c29tZXNhbHQ$F1jG2CV3/Nr+yRuIsPKw0J9r4s7cJHBU')")).isEqualTo(true);
    }

    @Test
    void boundsCostsAndRejectsUnknownFormats() {
        assertThat(js.error("safety.crypto.passwordHash('x', { cost: 31 })")).contains("cost must be between 4 and 15");
        assertThat(js.error("safety.crypto.passwordHash('x', { algorithm: 'argon2id', memoryKiB: 1048576 })"))
                .contains("memoryKiB must be between 8192 and 65536");
        assertThat(js.error("safety.crypto.passwordHash('x', { algorithm: 'scrypt' })"))
                .contains("algorithm must be bcrypt or argon2id");
        assertThat(js.error("safety.crypto.passwordHash('" + "a".repeat(73) + "')")).contains("at most 72 UTF-8 bytes");
        assertThat(js.error("safety.crypto.passwordVerify('x', '$2b$20$" + "a".repeat(53) + "')"))
                .contains("cost must be between 4 and 15");
        assertThat(js.error("safety.crypto.passwordVerify('x', '$argon2id$v=19$m=999999,t=2,p=1$c29tZXNhbHQ$"
                + "CTFhFdXPJO1aFaMaO6Mm5c8y7cJHAph8')")).contains("m must be between");
        assertThat(js.error("safety.crypto.passwordVerify('x', '5f4dcc3b5aa765d61d8327deb882cf99')"))
                .contains("hash must be a bcrypt");
    }

    @Test
    void hashesWithBcryptCostTenWhenNoOptionsAreGiven() {
        String hash = (String) js.eval("safety.crypto.passwordHash('default options')");
        assertThat(hash).startsWith("$2b$10$");
        js.bind("hash", hash);
        assertThat(js.eval("safety.crypto.passwordVerify('default options', hash)")).isEqualTo(true);
    }

    @Test
    void hashRejectsOversizedPasswordsAndCostsOutsideTheArgon2Range() {
        assertThat(js.error("safety.crypto.passwordHash('a'.repeat(" + (JsPasswordHelpers.MAX_PASSWORD_CHARS + 1)
                + "), { algorithm: 'argon2id' })"))
                .contains("password exceeds " + JsPasswordHelpers.MAX_PASSWORD_CHARS + " characters");
        assertThat(js.error("safety.crypto.passwordHash('x', { algorithm: 'argon2id', cost: 11 })"))
                .contains("cost must be between 1 and 10");
        assertThat(js.error("safety.crypto.passwordHash('x', { cost: 'ten' })")).contains("cost must be an integer");
        assertThat(js.error("safety.crypto.passwordHash('x', { cost: 4.5 })")).contains("cost must be an integer");
        assertThat(js.error("safety.crypto.passwordHash(42)")).contains("password must be a string");
    }

    @Test
    void verifyTreatsAPasswordTooLongForBcryptAsAMismatch() {
        assertThat(js.eval("safety.crypto.passwordVerify('" + "a".repeat(73) + "', "
                + "'$2a$05$CCCCCCCCCCCCCCCCCCCCC.E5YPO9kmyuRGyh0XouQYb4YMJKvyOeW')")).isEqualTo(false);
    }

    @Test
    void verifyBoundsEveryArgon2ParameterBeforeHashing() {
        String digest = "CTFhFdXPJO1aFaMaO6Mm5c8y7cJHAph8";
        assertThat(js.error("safety.crypto.passwordVerify('x', '$argon2id$v=19$m=8192,t=11,p=1$c29tZXNhbHQ$"
                + digest + "')")).contains("t must be between 1 and 10");
        assertThat(js.error("safety.crypto.passwordVerify('x', '$argon2id$v=19$m=8192,t=1,p=5$c29tZXNhbHQ$"
                + digest + "')")).contains("p must be between 1 and 4");
        assertThat(js.error("safety.crypto.passwordVerify('x', '$argon2id$v=19$m=4,t=1,p=1$c29tZXNhbHQ$"
                + digest + "')")).contains("m must be between 8 and 65536");
        assertThat(js.error("safety.crypto.passwordVerify('x', '$argon2id$v=19$m=8192,t=1,p=1$YWJj$"
                + digest + "')")).contains("argon2id salt or hash length is out of range");
        assertThat(js.error("safety.crypto.passwordVerify('x', '$argon2id$v=19$m=8192,t=1,p=1$c29tZXNhbHQ$YWJj')"))
                .contains("argon2id salt or hash length is out of range");
        assertThat(js.error("safety.crypto.passwordVerify('x', '$argon2id$v=19$m=8192,t=1,p=1$c29tZXNhbHQxY$"
                + digest + "')")).contains("argon2id hash is not valid base64");
        assertThat(js.error("safety.crypto.passwordVerify('x', '" + "a".repeat(JsPasswordHelpers.MAX_HASH_CHARS + 1)
                + "')")).contains("hash exceeds " + JsPasswordHelpers.MAX_HASH_CHARS + " characters");
    }
}

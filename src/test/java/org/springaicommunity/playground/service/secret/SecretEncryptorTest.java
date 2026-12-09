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
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class SecretEncryptorTest {

    @Test
    void encryptAndDecryptRoundTrip(@TempDir Path tempDir) throws IOException {
        SecretEncryptor encryptor = new SecretEncryptor(tempDir);
        String secret = "{\"refresh_token\":\"abc-123\",\"scopes\":[\"read\",\"write\"]}";
        String encrypted = encryptor.encrypt(secret);
        assertThat(encrypted).isNotEqualTo(secret);
        assertThat(encryptor.decrypt(encrypted)).isEqualTo(secret);
    }

    @Test
    void differentInstancesShareSaltOnRestart(@TempDir Path tempDir) throws IOException {
        SecretEncryptor first = new SecretEncryptor(tempDir);
        String secret = "test-payload";
        String encrypted = first.encrypt(secret);

        SecretEncryptor second = new SecretEncryptor(tempDir);
        assertThat(second.decrypt(encrypted)).isEqualTo(secret);
    }

    @Test
    void saltFileIsCreatedAtFirstRun(@TempDir Path tempDir) throws IOException {
        new SecretEncryptor(tempDir);
        Path saltPath = tempDir.resolve(".security").resolve("oauth.salt");
        assertThat(Files.exists(saltPath)).isTrue();
        String saltContent = Files.readString(saltPath, StandardCharsets.UTF_8).trim();
        assertThat(saltContent).isNotBlank();
    }

    @Test
    void encryptIsNonDeterministicForSamePlaintext(@TempDir Path tempDir) throws IOException {
        SecretEncryptor encryptor = new SecretEncryptor(tempDir);
        String secret = "the-same-secret";
        String firstCipher = encryptor.encrypt(secret);
        String secondCipher = encryptor.encrypt(secret);
        assertThat(firstCipher).isNotEqualTo(secondCipher);
        assertThat(encryptor.decrypt(firstCipher)).isEqualTo(secret);
        assertThat(encryptor.decrypt(secondCipher)).isEqualTo(secret);
    }

    @Test
    void aSealedValueCarriesThePrefixAndOpensToThePlaintext(@TempDir Path tempDir) throws IOException {
        SecretEncryptor encryptor = new SecretEncryptor(tempDir);

        String sealed = encryptor.seal("Bearer abc-123");

        assertThat(sealed).startsWith(SecretEncryptor.SEALED_PREFIX).doesNotContain("abc-123");
        assertThat(SecretEncryptor.sealed(sealed)).isTrue();
        assertThat(encryptor.unseal(sealed)).isEqualTo("Bearer abc-123");
    }

    @Test
    void sealingTwiceKeepsOneLayerAndAPlainValueOpensAsItIs(@TempDir Path tempDir) throws IOException {
        SecretEncryptor encryptor = new SecretEncryptor(tempDir);
        String sealed = encryptor.seal("token-value");

        assertThat(encryptor.seal(sealed)).isEqualTo(sealed);
        assertThat(encryptor.unseal("plain-value")).isEqualTo("plain-value");
        assertThat(encryptor.seal(null)).isNull();
        assertThat(encryptor.unseal(null)).isNull();
    }

    @Test
    void aValueSealedBeforeARestartStillOpens(@TempDir Path tempDir) throws IOException {
        String sealed = new SecretEncryptor(tempDir).seal("kept-across-restarts");

        assertThat(new SecretEncryptor(tempDir).unseal(sealed)).isEqualTo("kept-across-restarts");
    }

    @Test
    void theSaltFileKeepsTheNameEarlierReleasesWrote(@TempDir Path tempDir) throws IOException {
        Path saltPath = tempDir.resolve(SecretEncryptor.SECURITY_DIR_NAME).resolve("oauth.salt");
        Files.createDirectories(saltPath.getParent());
        Files.writeString(saltPath, "deadbeefcafebabe", StandardCharsets.UTF_8);
        String cipher = new SecretEncryptor(tempDir).encrypt("written-by-an-earlier-release");

        assertThat(Files.readString(saltPath, StandardCharsets.UTF_8)).isEqualTo("deadbeefcafebabe");
        assertThat(new SecretEncryptor(tempDir).decrypt(cipher)).isEqualTo("written-by-an-earlier-release");
    }

}

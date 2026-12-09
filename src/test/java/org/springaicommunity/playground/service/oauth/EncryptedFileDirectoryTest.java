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
package org.springaicommunity.playground.service.oauth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springaicommunity.playground.service.secret.SecretEncryptor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EncryptedFileDirectoryTest {

    private static final String PLAINTEXT = "{\"clientSecret\":\"issued-secret-value\"}";

    @TempDir
    Path homeDir;

    private Path directory;
    private EncryptedFileDirectory files;

    @BeforeEach
    void setUp() throws IOException {
        this.directory = this.homeDir.resolve("mcp").resolve("oauth-clients");
        this.files = new EncryptedFileDirectory(this.directory, new SecretEncryptor(this.homeDir));
    }

    @Test
    void whatIsWrittenIsCiphertextOnDiskAndReadsBackAsWritten() throws IOException {
        this.files.write("linear", PLAINTEXT);

        String onDisk = Files.readString(this.directory.resolve("linear.enc"), StandardCharsets.UTF_8);
        assertThat(onDisk).doesNotContain("issued-secret-value", "clientSecret");
        assertThat(this.files.readAll()).containsExactly(Map.entry("linear", PLAINTEXT));
        assertThat(this.directory.resolve("linear.enc.tmp")).doesNotExist();
    }

    @Test
    void writingAgainReplacesTheFileAndDeletingRemovesIt() throws IOException {
        this.files.write("linear", "first");
        this.files.write("linear", "second");
        assertThat(this.files.readAll()).containsExactly(Map.entry("linear", "second"));

        this.files.delete("linear");
        this.files.delete("linear");

        assertThat(this.files.readAll()).isEmpty();
    }

    @Test
    void aLeftoverStagingFileAndAFileThatCannotBeDecryptedAreSkipped() throws IOException {
        this.files.write("linear", PLAINTEXT);
        Files.writeString(this.directory.resolve("notion.enc.tmp"), "half written", StandardCharsets.UTF_8);
        Files.writeString(this.directory.resolve("broken.enc"), "not ciphertext", StandardCharsets.UTF_8);

        assertThat(this.files.readAll()).containsOnlyKeys("linear");
    }

    @Test
    void anIdThatCouldLeaveTheDirectoryIsRefusedForWritingAndDeleting() {
        assertThatThrownBy(() -> this.files.write("../escape", PLAINTEXT))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("Unsafe ID for filesystem: ../escape");
        assertThatThrownBy(() -> this.files.delete("a/b")).isInstanceOf(IllegalArgumentException.class);
        assertThat(this.homeDir.resolve("mcp").resolve("escape.enc")).doesNotExist();
    }
}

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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springaicommunity.playground.service.secret.SecretEncryptor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

final class EncryptedFileDirectory {

    private static final Logger logger = LoggerFactory.getLogger(EncryptedFileDirectory.class);
    private static final String FILE_SUFFIX = ".enc";
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9._-]+");

    private final Path directory;
    private final SecretEncryptor encryptor;

    EncryptedFileDirectory(Path directory, SecretEncryptor encryptor) throws IOException {
        Files.createDirectories(directory);
        this.directory = directory;
        this.encryptor = encryptor;
    }

    void write(String id, String plaintext) throws IOException {
        Path target = filePath(id);
        Path staging = target.resolveSibling(target.getFileName() + ".tmp");
        Files.writeString(staging, this.encryptor.encrypt(plaintext), StandardCharsets.UTF_8);
        try {
            Files.move(staging, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(staging, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    void delete(String id) throws IOException {
        Files.deleteIfExists(filePath(id));
    }

    Map<String, String> readAll() throws IOException {
        Map<String, String> contents = new LinkedHashMap<>();
        try (Stream<Path> files = Files.list(this.directory)) {
            files.filter(path -> path.getFileName().toString().endsWith(FILE_SUFFIX)).forEach(path -> {
                String name = path.getFileName().toString();
                try {
                    contents.put(name.substring(0, name.length() - FILE_SUFFIX.length()),
                            this.encryptor.decrypt(Files.readString(path, StandardCharsets.UTF_8)));
                } catch (Exception e) {
                    logger.warn("Failed to read the encrypted file {}; it is skipped", path, e);
                }
            });
        }
        return contents;
    }

    private Path filePath(String id) {
        if (!SAFE_ID.matcher(id).matches()) {
            throw new IllegalArgumentException("Unsafe ID for filesystem: " + id);
        }
        return this.directory.resolve(id + FILE_SUFFIX);
    }
}

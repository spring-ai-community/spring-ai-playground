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

import org.graalvm.polyglot.Value;
import org.graalvm.polyglot.proxy.ProxyExecutable;
import org.springaicommunity.playground.service.tool.policy.EffectivePolicyResolver.EffectivePolicy;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;

final class JsFsBinaryHelpers {

    private static final String READ_TEXT = "safety.fs.readText";
    private static final String DETECT_ENCODING = "safety.fs.detectEncoding";
    private static final String READ_BYTES = "safety.fs.readBytes";
    private static final String WRITE_BYTES = "safety.fs.writeBytes";
    private static final String MKDIRS = "safety.fs.mkdirs";
    private static final String HASH = "safety.fs.hash";
    private static final Map<String, String> HASH_ALGORITHMS = Map.of(
            "sha256", "SHA-256",
            "sha384", "SHA-384",
            "sha512", "SHA-512",
            "sha1", "SHA-1",
            "md5", "MD5");

    private JsFsBinaryHelpers() {}

    static void install(Map<String, Object> fs, EffectivePolicy policy, SafeFs.FsScope scope) {
        if (policy.fileRead()) {
            fs.put("readBytes", (ProxyExecutable) args -> readBytes(scope, args));
            fs.put("hash", (ProxyExecutable) args -> hash(scope, args));
            fs.put("detectEncoding", (ProxyExecutable) args -> detectEncoding(scope, args));
        }
        if (policy.fileWrite()) {
            fs.put("writeBytes", (ProxyExecutable) args -> writeBytes(scope, args));
            fs.put("mkdirs", (ProxyExecutable) args -> mkdirs(scope, args));
        }
    }

    static Object readText(SafeFs.FsScope scope, Value[] args) {
        String encoding = HostHelperSupport.optionalString(args, 1);
        if (encoding == null || encoding.isBlank() || isUtf8(encoding)) {
            return readUtf8(scope, HostHelperSupport.optionalString(args, 0));
        }
        String path = HostHelperSupport.requireNonBlankString(args, 0, READ_TEXT, "path");
        return BoundedHostCall.run(READ_TEXT, () -> {
            byte[] bytes = readBounded(scope, path, READ_TEXT);
            if (TextEncodings.isAuto(encoding)) {
                TextEncodings.Detected detected = TextEncodings.detect(bytes);
                return TextEncodings.decode(bytes, detected.charset(), detected.bomLength(), READ_TEXT);
            }
            return TextEncodings.decode(bytes, TextEncodings.resolve(encoding, READ_TEXT), 0, READ_TEXT);
        });
    }

    private static String readUtf8(SafeFs.FsScope scope, String path) {
        try {
            Path file = SafeFs.resolveRead(scope, path);
            if (Files.isRegularFile(file) && Files.size(file) > HostHelperLimits.MAX_INPUT_BYTES) {
                throw HostHelperSupport.tooLarge(READ_TEXT, Files.size(file), HostHelperLimits.MAX_INPUT_BYTES);
            }
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw HostHelperSupport.failure(READ_TEXT, "io", e.getMessage(), e);
        }
    }

    private static boolean isUtf8(String encoding) {
        String normalized = encoding.trim().toLowerCase(Locale.ROOT);
        return normalized.equals("utf-8") || normalized.equals("utf8");
    }

    private static Object detectEncoding(SafeFs.FsScope scope, Value[] args) {
        String path = HostHelperSupport.requireNonBlankString(args, 0, DETECT_ENCODING, "path");
        return BoundedHostCall.run(DETECT_ENCODING,
                () -> TextEncodings.detect(readBounded(scope, path, DETECT_ENCODING)).name());
    }

    private static Object readBytes(SafeFs.FsScope scope, Value[] args) {
        String path = HostHelperSupport.requireNonBlankString(args, 0, READ_BYTES, "path");
        return BoundedHostCall.run(READ_BYTES, () -> new JsBytes(readBounded(scope, path, READ_BYTES)));
    }

    private static byte[] readBounded(SafeFs.FsScope scope, String path, String helper) throws IOException {
        Path file = SafeFs.resolveRead(scope, path);
        HostHelperSupport.checkFileSize(helper, file, HostHelperLimits.MAX_INPUT_BYTES);
        return Files.readAllBytes(file);
    }

    private static Object writeBytes(SafeFs.FsScope scope, Value[] args) {
        String path = HostHelperSupport.requireNonBlankString(args, 0, WRITE_BYTES, "path");
        byte[] content = HostHelperSupport.bytes(HostHelperSupport.optionalArgument(args, 1), WRITE_BYTES,
                HostHelperLimits.MAX_INPUT_BYTES);
        return BoundedHostCall.run(WRITE_BYTES, () -> SafeFs.writeBytes(scope, path, content).toString());
    }

    private static Object mkdirs(SafeFs.FsScope scope, Value[] args) {
        String path = HostHelperSupport.requireNonBlankString(args, 0, MKDIRS, "path");
        return BoundedHostCall.run(MKDIRS, () -> {
            Path target = SafeFs.resolveWrite(scope, path);
            if (Files.exists(target) && !Files.isDirectory(target)) {
                throw HostHelperSupport.invalid(MKDIRS, "not-a-directory", "a file already exists at " + path);
            }
            Files.createDirectories(target);
            return target.toString();
        });
    }

    private static Object hash(SafeFs.FsScope scope, Value[] args) {
        String path = HostHelperSupport.requireNonBlankString(args, 0, HASH, "path");
        String algorithm = hashAlgorithm(HostHelperSupport.optionalString(args, 1), HASH);
        return BoundedHostCall.run(HASH, () -> {
            Path file = SafeFs.resolveRead(scope, path);
            HostHelperSupport.checkFileSize(HASH, file, HostHelperLimits.MAX_HASH_BYTES);
            return HexFormat.of().formatHex(digest(file, algorithm));
        });
    }

    private static String hashAlgorithm(String requested, String helper) {
        if (requested == null || requested.isBlank()) return "SHA-256";
        String key = requested.trim().toLowerCase(Locale.ROOT).replace("-", "").replace("_", "");
        String algorithm = HASH_ALGORITHMS.get(key);
        if (algorithm == null) {
            throw HostHelperSupport.invalid(helper, "unsupported-algorithm",
                    "unsupported algorithm " + requested + " (use SHA-256, SHA-384, SHA-512, SHA-1 or MD5)");
        }
        return algorithm;
    }

    private static byte[] digest(Path file, String algorithm) throws IOException, NoSuchAlgorithmException {
        MessageDigest messageDigest = MessageDigest.getInstance(algorithm);
        byte[] buffer = new byte[64 * 1024];
        try (InputStream input = Files.newInputStream(file)) {
            int read;
            while ((read = input.read(buffer)) != -1) {
                if (Thread.currentThread().isInterrupted()) {
                    throw new IOException("interrupted");
                }
                messageDigest.update(buffer, 0, read);
            }
        }
        return messageDigest.digest();
    }
}

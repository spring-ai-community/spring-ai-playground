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

import org.bouncycastle.crypto.generators.Argon2BytesGenerator;
import org.bouncycastle.crypto.generators.OpenBSDBCrypt;
import org.bouncycastle.crypto.params.Argon2Parameters;
import org.graalvm.polyglot.Value;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class JsPasswordHelpers {

    static final int MAX_PASSWORD_CHARS = 1024;
    static final int BCRYPT_MAX_PASSWORD_BYTES = 72;
    static final int BCRYPT_MIN_COST = 4;
    static final int BCRYPT_MAX_COST = 15;
    static final int BCRYPT_DEFAULT_COST = 10;
    static final int ARGON2_MIN_ITERATIONS = 1;
    static final int ARGON2_MAX_ITERATIONS = 10;
    static final int ARGON2_DEFAULT_ITERATIONS = 2;
    static final int ARGON2_MIN_MEMORY_KIB = 8_192;
    static final int ARGON2_MAX_MEMORY_KIB = 65_536;
    static final int ARGON2_DEFAULT_MEMORY_KIB = 19_456;
    static final int ARGON2_MAX_PARALLELISM = 4;
    static final int ARGON2_MIN_VERIFY_MEMORY_KIB = 8;
    static final int ARGON2_MIN_SALT_BYTES = 8;
    static final int ARGON2_MIN_HASH_BYTES = 16;
    static final int ARGON2_MAX_HASH_BYTES = 64;
    static final int MAX_HASH_CHARS = 512;

    private static final String HASH = "safety.crypto.passwordHash";
    private static final String VERIFY = "safety.crypto.passwordVerify";
    private static final int SALT_BYTES = 16;
    private static final int ARGON2_HASH_BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Base64.Encoder PHC_ENCODER = Base64.getEncoder().withoutPadding();
    private static final Base64.Decoder PHC_DECODER = Base64.getDecoder();
    private static final Pattern BCRYPT_FORMAT = Pattern.compile("^\\$2[aby]\\$(\\d{2})\\$[./A-Za-z0-9]{53}$");
    private static final Pattern ARGON2_FORMAT = Pattern.compile(
            "^\\$argon2id\\$v=19\\$m=(\\d{1,7}),t=(\\d{1,3}),p=(\\d{1,2})\\$([A-Za-z0-9+/]+)\\$([A-Za-z0-9+/]+)$");

    private JsPasswordHelpers() {}

    static Object passwordHash(Value[] args) {
        String password = HostHelperSupport.requireString(args, 0, HASH, "password", MAX_PASSWORD_CHARS);
        Value options = HostHelperSupport.options(args, 1);
        String algorithm = HostHelperSupport.optionString(options, "algorithm", "bcrypt");
        Integer cost = HostHelperSupport.optionInteger(options, "cost", HASH);
        return switch (algorithm) {
            case "bcrypt" -> bcrypt(password, HostHelperSupport.boundedInteger(cost, BCRYPT_DEFAULT_COST,
                    BCRYPT_MIN_COST, BCRYPT_MAX_COST, HASH, "cost"));
            case "argon2id" -> argon2id(password,
                    HostHelperSupport.boundedInteger(cost, ARGON2_DEFAULT_ITERATIONS, ARGON2_MIN_ITERATIONS,
                            ARGON2_MAX_ITERATIONS, HASH, "cost"),
                    HostHelperSupport.boundedInteger(HostHelperSupport.optionInteger(options, "memoryKiB", HASH),
                            ARGON2_DEFAULT_MEMORY_KIB, ARGON2_MIN_MEMORY_KIB, ARGON2_MAX_MEMORY_KIB, HASH,
                            "memoryKiB"));
            default -> throw HostHelperSupport.invalid(HASH, "unsupported-algorithm",
                    "algorithm must be bcrypt or argon2id");
        };
    }

    static Object passwordVerify(Value[] args) {
        String password = HostHelperSupport.requireString(args, 0, VERIFY, "password", MAX_PASSWORD_CHARS);
        String hash = HostHelperSupport.requireString(args, 1, VERIFY, "hash", MAX_HASH_CHARS).trim();
        Matcher bcrypt = BCRYPT_FORMAT.matcher(hash);
        if (bcrypt.matches()) {
            int cost = Integer.parseInt(bcrypt.group(1));
            HostHelperSupport.boundedInteger(cost, cost, BCRYPT_MIN_COST, BCRYPT_MAX_COST, VERIFY, "cost");
            byte[] passwordBytes = password.getBytes(StandardCharsets.UTF_8);
            if (passwordBytes.length > BCRYPT_MAX_PASSWORD_BYTES) return false;
            return OpenBSDBCrypt.checkPassword(hash, passwordBytes);
        }
        Matcher argon2 = ARGON2_FORMAT.matcher(hash);
        if (argon2.matches()) {
            return verifyArgon2id(password, argon2);
        }
        throw HostHelperSupport.invalid(VERIFY, "unsupported-hash",
                "hash must be a bcrypt ($2a$, $2b$, $2y$) or argon2id (v=19) PHC string");
    }

    private static String bcrypt(String password, int cost) {
        byte[] passwordBytes = password.getBytes(StandardCharsets.UTF_8);
        if (passwordBytes.length > BCRYPT_MAX_PASSWORD_BYTES) {
            throw HostHelperSupport.invalid(HASH, "password-too-long",
                    "bcrypt accepts at most " + BCRYPT_MAX_PASSWORD_BYTES + " UTF-8 bytes; use argon2id");
        }
        return OpenBSDBCrypt.generate("2b", passwordBytes, randomSalt(), cost);
    }

    private static String argon2id(String password, int iterations, int memoryKiB) {
        byte[] salt = randomSalt();
        byte[] digest = argon2Digest(password, salt, iterations, memoryKiB, 1, ARGON2_HASH_BYTES);
        return "$argon2id$v=19$m=" + memoryKiB + ",t=" + iterations + ",p=1$"
                + PHC_ENCODER.encodeToString(salt) + "$" + PHC_ENCODER.encodeToString(digest);
    }

    private static boolean verifyArgon2id(String password, Matcher phc) {
        int memoryKiB = Integer.parseInt(phc.group(1));
        int iterations = Integer.parseInt(phc.group(2));
        int parallelism = Integer.parseInt(phc.group(3));
        HostHelperSupport.boundedInteger(memoryKiB, memoryKiB, ARGON2_MIN_VERIFY_MEMORY_KIB, ARGON2_MAX_MEMORY_KIB,
                VERIFY, "m");
        HostHelperSupport.boundedInteger(iterations, iterations, ARGON2_MIN_ITERATIONS, ARGON2_MAX_ITERATIONS,
                VERIFY, "t");
        HostHelperSupport.boundedInteger(parallelism, parallelism, 1, ARGON2_MAX_PARALLELISM, VERIFY, "p");
        byte[] salt = decodePhc(phc.group(4));
        byte[] expected = decodePhc(phc.group(5));
        if (salt.length < ARGON2_MIN_SALT_BYTES || expected.length < ARGON2_MIN_HASH_BYTES
                || expected.length > ARGON2_MAX_HASH_BYTES) {
            throw HostHelperSupport.invalid(VERIFY, "invalid-hash", "argon2id salt or hash length is out of range");
        }
        byte[] actual = argon2Digest(password, salt, iterations, memoryKiB, parallelism, expected.length);
        return MessageDigest.isEqual(expected, actual);
    }

    private static byte[] argon2Digest(String password, byte[] salt, int iterations, int memoryKiB,
                                       int parallelism, int length) {
        Argon2Parameters parameters = new Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                .withVersion(Argon2Parameters.ARGON2_VERSION_13)
                .withIterations(iterations)
                .withMemoryAsKB(memoryKiB)
                .withParallelism(parallelism)
                .withSalt(salt)
                .build();
        Argon2BytesGenerator generator = new Argon2BytesGenerator();
        generator.init(parameters);
        byte[] digest = new byte[length];
        generator.generateBytes(password.getBytes(StandardCharsets.UTF_8), digest);
        return digest;
    }

    private static byte[] decodePhc(String encoded) {
        try {
            return PHC_DECODER.decode(encoded);
        } catch (IllegalArgumentException e) {
            throw HostHelperSupport.invalid(VERIFY, "invalid-hash", "argon2id hash is not valid base64");
        }
    }

    private static byte[] randomSalt() {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        return salt;
    }
}

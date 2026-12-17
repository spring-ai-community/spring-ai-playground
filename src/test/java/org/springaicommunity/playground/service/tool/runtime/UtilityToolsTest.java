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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springaicommunity.playground.service.tool.runtime.DefaultToolSpecFixtures.FetchStub;
import org.springaicommunity.playground.service.tool.runtime.JsToolExecutor.JsExecutionResult;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class UtilityToolsTest {

    private static final String SHA256_SEED = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZA====";
    private static final String SHA512_SEED = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"
            + "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNA=";
    private static final String SHA1_SEED = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

    private static Map<String, Object> args(Object... pairs) {
        Map<String, Object> arguments = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) arguments.put((String) pairs[i], pairs[i + 1]);
        return arguments;
    }

    private static Object ok(String tool, Map<String, Object> arguments) {
        JsExecutionResult result = DefaultToolSpecFixtures.run(tool, arguments, null);
        assertThat(result.isOk()).as("%s error: %s", tool, result.error()).isTrue();
        return result.result();
    }

    private static String error(String tool, Map<String, Object> arguments) {
        JsExecutionResult result = DefaultToolSpecFixtures.run(tool, arguments, null);
        assertThat(result.isOk()).as("%s should fail", tool).isFalse();
        return result.error();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }

    private static double number(Object value) {
        return ((Number) value).doubleValue();
    }

    @Test
    void countTokensReportsOpenAiTokenCounts() {
        assertThat(ok("countTokens", args("text", "tiktoken is great!", "encoding", "cl100k_base")))
                .isEqualTo(Map.of("encoding", "cl100k_base", "tokens", 6, "characters", 18));
        assertThat(map(ok("countTokens", args("text", "hello world", "encoding", "o200k_base"))).get("tokens"))
                .isEqualTo(2);
        assertThat(error("countTokens", args("text", "x", "encoding", "claude"))).contains("encoding must be");
    }

    @Test
    void markdownToHtmlEscapesHtmlUnlessAllowed() {
        assertThat(map(ok("markdownToHtml", args("markdown", "**bold** <i>x</i>"))).get("html"))
                .isEqualTo("<p><strong>bold</strong> &lt;i&gt;x&lt;/i&gt;</p>\n");
        assertThat(map(ok("markdownToHtml", args("markdown", "<i>x</i>", "allowHtml", true))).get("html"))
                .isEqualTo("<p><i>x</i></p>\n");
        assertThat(error("markdownToHtml", args("allowHtml", true))).contains("markdown is required");
    }

    @Test
    void validateJsonSchemaListsErrorPaths() {
        Map<?, ?> result = map(DefaultToolSpecFixtures.runWithTestValues("validateJsonSchema", null).result());
        assertThat(result.get("valid")).isEqualTo(false);
        List<?> errors = (List<?>) result.get("errors");
        assertThat(errors.stream().map(row -> (Object) map(row).get("keyword")).toList())
                .containsExactlyInAnyOrder("required", "minimum");
        assertThat(errors.stream().map(row -> (Object) map(row).get("path")).toList()).contains("/age");
        assertThat(map(ok("validateJsonSchema", args("schema", "{\"type\":\"integer\"}", "data", "3"))).get("valid"))
                .isEqualTo(true);
        assertThat(error("validateJsonSchema", args("schema", "{", "data", "1"))).contains("schema is not valid JSON");
    }

    @Test
    void jwtSignProducesTokenThatJwtVerifyAccepts() {
        Map<?, ?> signed = map(DefaultToolSpecFixtures.runWithTestValues("jwtSign", null).result());
        assertThat(map(signed.get("header"))).containsEntry("alg", "HS256").containsEntry("kid", "demo-key")
                .containsEntry("typ", "JWT");
        assertThat(map(signed.get("claims"))).containsEntry("name", "John Doe");
        Map<?, ?> verified = map(ok("jwtVerify", args("token", signed.get("token"),
                "secret", "playground-demo-secret-0123456789abcdef")));
        assertThat(verified.get("valid")).isEqualTo(true);
        assertThat(error("jwtSign", args("claims", Map.of("sub", "x"), "key", "short"))).contains("256 bits");
    }

    @Test
    void jwtSignAddsExpiryAndSignsEs256() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair keys = generator.generateKeyPair();
        Map<?, ?> signed = map(ok("jwtSign", args("claims", Map.of("sub", "svc"), "key",
                pem("PRIVATE KEY", keys.getPrivate().getEncoded()), "algorithm", "ES256", "expiresInSeconds", 600L)));
        Map<?, ?> claims = map(signed.get("claims"));
        assertThat(number(claims.get("exp")) - number(claims.get("iat"))).isEqualTo(600.0);
        Map<?, ?> verified = map(ok("jwtVerify", args("token", signed.get("token"),
                "secret", pem("PUBLIC KEY", keys.getPublic().getEncoded()))));
        assertThat(verified.get("valid")).isEqualTo(true);
        assertThat(verified.get("algorithm")).isEqualTo("ES256");
    }

    @Test
    void jwtVerifyRefusesAPublicKeyUsedAsAnHmacSecret() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        byte[] publicKey = generator.generateKeyPair().getPublic().getEncoded();
        String jwk = "{\"kty\":\"OKP\",\"crv\":\"Ed25519\",\"x\":\"11qYAYKxCrfVS_7TyWQHOg7hcvPapiMlrwIaaPcHURo\"}";
        for (String key : List.of(pem("PUBLIC KEY", publicKey), "# issuer\n" + pem("PUBLIC KEY", publicKey), jwk)) {
            assertThat(error("jwtVerify", args("token", hs256(key), "secret", key)))
                    .contains("no key matches alg HS256");
        }
        assertThat(map(ok("jwtVerify", args("token", hs256("{not a key}"), "secret", "{not a key}"))).get("valid"))
                .isEqualTo(true);
    }

    private static String hs256(String secret) throws Exception {
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        String input = encoder.encodeToString("{\"alg\":\"HS256\"}".getBytes(StandardCharsets.UTF_8)) + "."
                + encoder.encodeToString("{\"sub\":\"admin\"}".getBytes(StandardCharsets.UTF_8));
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return input + "." + encoder.encodeToString(mac.doFinal(input.getBytes(StandardCharsets.UTF_8)));
    }

    @ParameterizedTest(name = "{0} from {1}")
    @CsvSource({
            "0 0 1 11 *, 2026-12-16T00:00:00Z, 2027-11-01T00:00:00.000Z, 1",
            "30 9 * * 1, 2026-12-16T00:00:00Z, 2026-12-21T09:30:00.000Z, 52",
            "* * * * *, 2026-12-31T23:59:30Z, 2027-01-01T00:00:00.000Z, 100"
    })
    void cronNextLooksAYearAheadWithinTheStatementLimit(String expression, String from, String first, int count) {
        List<?> times = (List<?>) ok("cronNext", args("expression", expression, "from", from, "count", (long) count));
        assertThat(times).hasSize(count);
        assertThat(times.getFirst()).isEqualTo(first);
    }

    @Test
    void jwtVerifyKeepsHsBehaviorAndChecksEd25519() {
        Map<?, ?> hs = map(DefaultToolSpecFixtures.runWithTestValues("jwtVerify", null).result());
        assertThat(hs.get("valid")).isEqualTo(true);
        assertThat(hs.get("algorithm")).isEqualTo("HS256");
        Map<?, ?> eddsa = map(ok("jwtVerify", args("token", "eyJhbGciOiJFZERTQSJ9.RXhhbXBsZSBvZiBFZDI1NTE5IHNpZ25pbmc"
                + ".hgyY0il_MGCjP0JzlnLWG1PPOt7-09PGcvMg3AIbQR6dWbhijcNR4ki4iylGjg5BhVsPt9g7sVvpAr_MuM0KAg",
                "secret", "{\"kty\":\"OKP\",\"crv\":\"Ed25519\",\"x\":\"11qYAYKxCrfVS_7TyWQHOg7hcvPapiMlrwIaaPcHURo\"}")));
        assertThat(eddsa.get("valid")).isEqualTo(true);
        assertThat(eddsa.get("algorithm")).isEqualTo("EdDSA");
        assertThat(error("jwtVerify", args("token", "eyJhbGciOiJQUzI1NiJ9.e30.c2ln", "secret", "x")))
                .contains("unsupported alg: PS256");
    }

    @ParameterizedTest(name = "{0} at {1}")
    @CsvSource({
            "SHA-1, 59, 94287082", "SHA-256, 59, 46119246", "SHA-512, 59, 90693936",
            "SHA-1, 1111111109, 07081804", "SHA-256, 1111111109, 68084774", "SHA-512, 1111111109, 25091201",
            "SHA-1, 1234567890, 89005924", "SHA-1, 2000000000, 69279037", "SHA-1, 20000000000, 65353130",
            "SHA-512, 20000000000, 47863826"
    })
    void totpCodeMatchesRfc6238Vectors(String algorithm, long time, String expected) {
        String secret = switch (algorithm) {
            case "SHA-256" -> SHA256_SEED;
            case "SHA-512" -> SHA512_SEED;
            default -> SHA1_SEED;
        };
        Map<?, ?> result = map(ok("totpCode", args("secret", secret, "digits", 8L, "period", 30L,
                "algorithm", algorithm, "time", time)));
        assertThat(result.get("code")).isEqualTo(expected);
    }

    @Test
    void totpCodeDefaultsAndValidation() {
        Map<?, ?> result = map(ok("totpCode", args("secret", "jbsw y3dp ehpk 3pxp", "time", 0L)));
        assertThat((String) result.get("code")).hasSize(6);
        assertThat(number(result.get("validForSeconds"))).isEqualTo(30.0);
        assertThat(error("totpCode", args("secret", "not base32!"))).contains("not valid Base32");
        assertThat(error("totpCode", args("secret", SHA1_SEED, "digits", 9L))).contains("digits must be 6, 7 or 8");
    }

    @Test
    void passwordHashHashesAndVerifies() {
        Map<?, ?> hashed = map(ok("passwordHash", args("password", "s3cret", "algorithm", "argon2id", "cost", 1L)));
        assertThat((String) hashed.get("hash")).startsWith("$argon2id$v=19$m=19456,t=1,p=1$");
        assertThat(ok("passwordHash", args("mode", "verify", "password", "s3cret", "hash", hashed.get("hash"))))
                .isEqualTo(Map.of("mode", "verify", "match", true));
        assertThat(ok("passwordHash", args("mode", "verify", "password", "U*U",
                "hash", "$2a$05$CCCCCCCCCCCCCCCCCCCCC.E5YPO9kmyuRGyh0XouQYb4YMJKvyOeW")))
                .isEqualTo(Map.of("mode", "verify", "match", true));
        assertThat(error("passwordHash", args("mode", "verify", "password", "x"))).contains("hash is required");
        assertThat(error("passwordHash", args("password", "x", "cost", 3L))).contains("cost must be between 4 and 15");
    }

    @Test
    void linearRegressionReturnsFit() {
        Map<?, ?> fit = map(DefaultToolSpecFixtures.runWithTestValues("linearRegression", null).result());
        assertThat(number(fit.get("slope"))).isCloseTo(1.99, within(1e-9));
        assertThat(number(fit.get("intercept"))).isCloseTo(0.05, within(1e-9));
        assertThat(error("linearRegression", args("xs", List.of(1, 2), "ys", List.of(1)))).contains("same length");
    }

    @Test
    void correlationSupportsBothMethods() {
        Map<?, ?> pearson = map(ok("correlation", args("xs", List.of(1, 2, 3, 4, 5), "ys", List.of(2, 4, 5, 4, 5))));
        assertThat(number(pearson.get("coefficient"))).isCloseTo(6 / Math.sqrt(60), within(1e-12));
        Map<?, ?> spearman = map(ok("correlation", args("xs", List.of(1, 2, 3, 4, 5), "ys", List.of(5, 6, 7, 8, 7),
                "method", "spearman")));
        assertThat(number(spearman.get("coefficient"))).isCloseTo(8 / Math.sqrt(95), within(1e-12));
        assertThat(error("correlation", args("xs", List.of(1, 2, 3), "ys", List.of(1, 2, 3), "method", "kendall")))
                .contains("method must be pearson or spearman");
    }

    @Test
    void percentilesInterpolateLinearly() {
        Map<?, ?> result = map(ok("percentiles", args("values", List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10))));
        assertThat(((List<?>) result.get("percentiles")).stream().map(row -> number(map(row).get("value"))).toList())
                .containsExactly(3.25, 5.5, 7.75);
        assertThat(error("percentiles", args("values", List.of()))).contains("non-empty array");
    }

    @Test
    void tTestRunsWelchAndOneSample() {
        Map<?, ?> welch = map(ok("tTest", args(
                "sampleA", List.of(27.5, 21.0, 19.0, 23.6, 17.0, 17.9, 16.9, 20.1, 21.9, 22.6, 23.1, 19.6, 19.0, 21.7, 21.4),
                "sampleB", List.of(27.1, 22.0, 20.8, 23.4, 23.4, 23.5, 25.8, 22.0, 24.8, 20.2, 21.9, 22.1, 22.9, 20.5,
                        24.4))));
        assertThat(welch.get("test")).isEqualTo("welch");
        assertThat(number(welch.get("pValue"))).isCloseTo(0.021, within(0.001));
        Map<?, ?> oneSample = map(ok("tTest", args("sampleA", List.of(5.1, 4.9, 5.0, 5.2, 4.8), "mu", 5.0)));
        assertThat(oneSample.get("test")).isEqualTo("one-sample");
        assertThat(number(oneSample.get("mu"))).isEqualTo(5.0);
        assertThat(error("tTest", args("sampleA", List.of(1, 2, 3)))).contains("provide sampleB or mu");
    }

    @Test
    void checkPasswordBreachedSendsOnlyTheHashPrefix() {
        String body = "003D68EB55068C33ACE09247EE4C639306B:3\r\n1E4C9B93F3F0682250B6CF8331B7EE68FD8:52579\r\n"
                + "1F2B668E8AABEF1C59E9EC6F82E3F3CD786:0\r\n";
        JsExecutionResult result = DefaultToolSpecFixtures.runWithFetch("checkPasswordBreached",
                args("password", "password"),
                FetchStub.create().text("^https://api\\.pwnedpasswords\\.com/range/5BAA6$", body, "text/plain"));
        assertThat(result.isOk()).as("%s", result.error()).isTrue();
        assertThat(map(result.result())).containsEntry("breached", true).containsEntry("count", 52579)
                .containsEntry("hashPrefix", "5BAA6");

        JsExecutionResult clean = DefaultToolSpecFixtures.runWithFetch("checkPasswordBreached",
                args("password", "a-long-unlikely-passphrase-for-tests"),
                FetchStub.create().text("^https://api\\.pwnedpasswords\\.com/range/[0-9A-F]{5}$",
                        "1F2B668E8AABEF1C59E9EC6F82E3F3CD786:0\r\n", "text/plain"));
        assertThat(map(clean.result())).containsEntry("breached", false).containsEntry("count", 0);
    }

    @Test
    void checkPasswordBreachedReportsHttpFailure() {
        JsExecutionResult result = DefaultToolSpecFixtures.runWithFetch("checkPasswordBreached",
                args("password", "password"),
                FetchStub.create().status("^https://api\\.pwnedpasswords\\.com/range/5BAA6$", 503, "{}"));
        assertThat(map(result.result())).containsEntry("success", false).containsEntry("status", 503);
        assertThat(DefaultToolSpecFixtures.runWithFetch("checkPasswordBreached", args(), FetchStub.create()).error())
                .contains("password is required");
    }

    @Test
    void readFeedParsesEntries() {
        String atom = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><feed xmlns=\"http://www.w3.org/2005/Atom\">"
                + "<title>Spring Blog</title><link href=\"https://spring.io/blog\"/>"
                + "<updated>2026-11-10T00:00:00Z</updated>"
                + "<entry><title>Spring AI 2.0 GA</title><link href=\"https://spring.io/blog/2026/11/10/ga\"/>"
                + "<updated>2026-11-10T09:00:00Z</updated><summary>Released.</summary>"
                + "<author><name>Spring Team</name></author></entry>"
                + "<entry><title>Older</title><link href=\"https://spring.io/blog/old\"/>"
                + "<updated>2026-11-01T09:00:00Z</updated></entry></feed>";
        JsExecutionResult result = DefaultToolSpecFixtures.runWithFetch("readFeed",
                args("url", "https://spring.io/blog.atom", "limit", 1L),
                FetchStub.create().text("^https://spring\\.io/blog\\.atom$", atom, "application/atom+xml"));
        assertThat(result.isOk()).as("%s", result.error()).isTrue();
        Map<?, ?> feed = map(result.result());
        assertThat(feed.get("title")).isEqualTo("Spring Blog");
        assertThat(feed.get("itemCount")).isEqualTo(2);
        List<?> items = (List<?>) feed.get("items");
        assertThat(items).hasSize(1);
        assertThat(map(items.get(0))).containsEntry("title", "Spring AI 2.0 GA")
                .containsEntry("link", "https://spring.io/blog/2026/11/10/ga")
                .containsEntry("published", "2026-11-10T09:00:00Z").containsEntry("author", "Spring Team");
    }

    @Test
    void readFeedReportsHttpFailureAndBadInput() {
        JsExecutionResult notFound = DefaultToolSpecFixtures.runWithFetch("readFeed",
                args("url", "https://example.com/feed.xml"),
                FetchStub.create().status("^https://example\\.com/feed\\.xml$", 404, "missing"));
        assertThat(map(notFound.result())).containsEntry("success", false).containsEntry("status", 404);
        assertThat(DefaultToolSpecFixtures.runWithFetch("readFeed", args("url", "ftp://example.com"),
                FetchStub.create()).error()).contains("url must be an http(s) URL");
        assertThat(DefaultToolSpecFixtures.runWithFetch("readFeed", args("url", "https://example.com/page"),
                FetchStub.create().text("^https://example\\.com/page$", "<html><body>hi</body></html>", "text/html"))
                .error()).contains("not a readable RSS or Atom feed");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "SHA-1, 2aae6c35c94fcfb415dbe95f408b9ce91ee846ed",
            "MD5, 5eb63bbbe01eeed093cb22bb8f5acdc3",
            "SHA3-256, 644bcc7e564373040999aac89e7622f3ca71fba1d972fd94a31c3bfbf24e3938",
            "SHA-256, b94d27b9934d3e08a52e52d7da7dabfac484efe37a5380ee9088f7ace2efcde9"
    })
    void hashSupportsCompatibilityAlgorithms(String algorithm, String expected) {
        assertThat(ok("hash", args("text", "hello world", "algorithm", algorithm))).isEqualTo(expected);
    }

    @Test
    void hashRejectsUnknownAlgorithm() {
        assertThat(error("hash", args("text", "x", "algorithm", "SHA-224"))).contains("algorithm must be one of");
    }

    private static String pem(String type, byte[] der) {
        return "-----BEGIN " + type + "-----\n" + Base64.getMimeEncoder().encodeToString(der) + "\n-----END " + type
                + "-----\n";
    }
}

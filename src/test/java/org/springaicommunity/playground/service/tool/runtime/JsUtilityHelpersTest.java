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

import org.graalvm.polyglot.PolyglotException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class JsUtilityHelpersTest {

    private JsHelperTestContext js;

    @BeforeEach
    void setUp() {
        js = new JsHelperTestContext();
    }

    @AfterEach
    void tearDown() {
        js.close();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "SHA-1, abc, a9993e364706816aba3e25717850c26c9cd0d89d",
            "MD5, abc, 900150983cd24fb0d6963f7d28e17f72",
            "SHA3-256, abc, 3a985da74fe225b2045c172d6bd390bd855f086e3e9d525b46bfe24511431532",
            "SHA3-512, abc, b751850b1a57168a5693cd924b6b096e08f621827444f70d884f5d0240d2712e10e116e9192af3c91a7ec57647e3934057340b4cf408d5a56592f8274eec53f0",
            "SHA-1, '', da39a3ee5e6b4b0d3255bfef95601890afd80709",
            "MD5, '', d41d8cd98f00b204e9800998ecf8427e",
            "SHA-256, abc, ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    })
    void digestMatchesKnownVectors(String algorithm, String input, String expected) {
        Object hex = js.eval("toHex(crypto.subtle.digest('" + algorithm + "', new TextEncoder().encode('" + input
                + "')))");
        assertThat(hex).isEqualTo(expected);
    }

    @Test
    void digestRejectsUnknownAlgorithm() {
        assertThat(js.error("crypto.subtle.digest('SHA-224', 'abc')")).contains("unsupported algorithm: SHA-224");
    }

    @ParameterizedTest(name = "HMAC {0}")
    @CsvSource({
            "SHA-1, effcdf6ae5eb2fa2d27416d5f184df9c259a7c79",
            "SHA-256, 5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843",
            "SHA-384, af45d2e376484031617f78d2b58a6b1b9c7ef464f5a01b47e42ec3736322445e8e2240ca5e69e2c78b3239ecfab21649",
            "SHA-512, 164b7a7bfcf819e2e395fbe73b56e0a387bd64222e831fd610270cd7ea2505549758bf75c05a994a6d034f65f8f0e6fdcaeab1a34d4a6b4b636e070a38bce737"
    })
    void hmacMatchesRfc2202AndRfc4231Vectors(String hash, String expected) {
        Object hex = js.eval("toHex(crypto.subtle.sign('HMAC', crypto.subtle.importKey('raw', 'Jefe', "
                + "{ name: 'HMAC', hash: '" + hash + "' }, false, ['sign']), 'what do ya want for nothing?'))");
        assertThat(hex).isEqualTo(expected);
    }

    @Test
    void hmacRejectsMd5() {
        assertThat(js.error("crypto.subtle.importKey('raw', 'k', { name: 'HMAC', hash: 'MD5' }, false, ['sign'])"))
                .contains("unsupported hash: MD5");
    }

    @Test
    void countTokensUsesOpenAiEncodings() {
        assertThat(js.eval("safety.text.countTokens('tiktoken is great!', 'cl100k_base')"))
                .isEqualTo(Map.of("encoding", "cl100k_base", "tokens", 6, "characters", 18));
        Map<?, ?> o200k = (Map<?, ?>) js.eval("safety.text.countTokens('hello world', 'o200k_base')");
        assertThat(o200k.get("tokens")).isEqualTo(2);
        assertThat(((Map<?, ?>) js.eval("safety.text.countTokens('<|endoftext|>')")).get("tokens"))
                .isEqualTo(7);
    }

    @Test
    void countTokensRejectsUnknownEncoding() {
        assertThat(js.error("safety.text.countTokens('x', 'claude')"))
                .contains("encoding must be one of cl100k_base, o200k_base");
        assertThat(js.error("safety.text.countTokens(42)")).contains("text must be a string");
    }

    @Test
    void markdownToHtmlEscapesRawHtmlByDefault() {
        assertThat(js.eval("safety.text.markdownToHtml('# Title\\n\\n*hi* <b>x</b>')"))
                .isEqualTo("<h1>Title</h1>\n<p><em>hi</em> &lt;b&gt;x&lt;/b&gt;</p>\n");
        assertThat(js.eval("safety.text.markdownToHtml('<b>x</b>', { allowHtml: true })"))
                .isEqualTo("<p><b>x</b></p>\n");
        assertThat((String) js.eval("safety.text.markdownToHtml('[a](javascript:alert(1))', { allowHtml: true })"))
                .doesNotContain("javascript:");
    }

    @Test
    void jsonValidateReportsPathsAndMessages() {
        String schema = "{ type: 'object', required: ['name'], properties: { name: { type: 'string' },"
                + " age: { type: 'integer', minimum: 0 } } }";
        assertThat(js.eval("safety.json.validate(" + schema + ", { name: 'kim', age: 3 })"))
                .isEqualTo(Map.of("valid", true, "errorCount", 0, "errors", List.of()));
        Map<?, ?> invalid = (Map<?, ?>) js.eval("safety.json.validate(" + schema + ", { age: -1 })");
        assertThat(invalid.get("valid")).isEqualTo(false);
        assertThat(invalid.get("errorCount")).isEqualTo(2);
        List<?> errors = (List<?>) invalid.get("errors");
        assertThat(errors.stream().map(row -> (Object) ((Map<?, ?>) row).get("keyword")).toList()).containsExactlyInAnyOrder("required",
                "minimum");
        assertThat(errors.stream().map(row -> (Object) ((Map<?, ?>) row).get("path")).toList()).contains("/age");
    }

    @Test
    void jsonValidateAcceptsSchemaTextAndDraftOption() {
        Map<?, ?> result = (Map<?, ?>) js.eval("safety.json.validate('{\"type\":\"array\",\"items\":"
                + "{\"type\":\"number\"}}', [1, 'two'], { draft: '7' })");
        assertThat(result.get("valid")).isEqualTo(false);
        assertThat(js.error("safety.json.validate({}, 1, { draft: '3' })")).contains("draft must be one of");
        assertThat(js.error("safety.json.validate('{bad', 1)")).contains("schema is not valid JSON");
    }

    @Test
    void jsonValidateRefusesExternalReferences() {
        assertThat(js.error("safety.json.validate({ $ref: 'https://example.com/schema.json' }, 1)"))
                .contains("is not allowed to be loaded");
        assertThat(js.error("safety.json.validate({ $ref: 'classpath:application.yml' }, 1)"))
                .contains("is not allowed to be loaded");
        assertThat(js.eval("safety.json.validate({ $defs: { n: { type: 'number' } }, $ref: '#/$defs/n' }, 'x').valid"))
                .isEqualTo(false);
    }

    @Test
    void jsonValidateBoundsTheDepthAndNodeCountOfItsInput() {
        String nested = "(() => { let value = 0; for (let level = 0; level < %d; level++) value = [value];"
                + " return value; })()";
        assertThat(js.eval("safety.json.validate({}, " + nested.formatted(HostHelperLimits.MAX_VALUE_DEPTH) + ").valid"))
                .isEqualTo(true);
        assertThat(js.error("safety.json.validate({}, " + nested.formatted(HostHelperLimits.MAX_VALUE_DEPTH + 1) + ")"))
                .contains("value nests deeper than " + HostHelperLimits.MAX_VALUE_DEPTH + " levels");
        assertThat(js.error("safety.json.validate({}, new Array(" + HostHelperLimits.MAX_VALUE_NODES + ").fill(0))"))
                .contains("value has more than " + HostHelperLimits.MAX_VALUE_NODES + " nodes");
    }

    @Test
    void jsonValidateRejectsOversizedSchemaTextAndCapsTheErrorList() {
        assertThat(js.error("safety.json.validate('x'.repeat(" + (JsJsonHelpers.MAX_SCHEMA_CHARS + 1) + "), 1)"))
                .contains("schema exceeds " + JsJsonHelpers.MAX_SCHEMA_CHARS + " characters");
        Map<?, ?> result = (Map<?, ?>) js.eval("safety.json.validate({ type: 'array', items: { type: 'string' } }, "
                + "new Array(" + (JsJsonHelpers.MAX_ERRORS + 50) + ").fill(1))");
        assertThat(result.get("errorCount")).isEqualTo(JsJsonHelpers.MAX_ERRORS + 50);
        assertThat((List<?>) result.get("errors")).hasSize(JsJsonHelpers.MAX_ERRORS);
    }

    @Test
    void textHelpersRejectInputAboveTheirLengthLimits() {
        assertThat(js.error("safety.text.countTokens('a'.repeat(" + (JsTextHelpers.MAX_TOKEN_TEXT_CHARS + 1) + "))"))
                .contains("text exceeds " + JsTextHelpers.MAX_TOKEN_TEXT_CHARS + " characters");
        assertThat(js.error("safety.text.markdownToHtml('a'.repeat(" + (JsTextHelpers.MAX_MARKDOWN_CHARS + 1) + "))"))
                .contains("markdown exceeds " + JsTextHelpers.MAX_MARKDOWN_CHARS + " characters");
    }

    @Test
    void linearRegressionFitsLine() {
        Map<?, ?> result = (Map<?, ?>) js.eval("safety.math.linearRegression([1,2,3,4,5], [2.1,3.9,6.2,7.8,10.1])");
        assertThat(((Number) result.get("slope")).doubleValue()).isCloseTo(1.99, within(1e-9));
        assertThat(((Number) result.get("intercept")).doubleValue()).isCloseTo(0.05, within(1e-9));
        assertThat(((Number) result.get("rSquared")).doubleValue()).isGreaterThan(0.99);
        assertThat(js.error("safety.math.linearRegression([1,1,1], [1,2,3])")).contains("xs must not all be equal");
        assertThat(js.error("safety.math.linearRegression([1,2], [1])")).contains("ys must contain between 2");
    }

    @Test
    void correlationSupportsPearsonAndSpearman() {
        Map<?, ?> pearson = (Map<?, ?>) js.eval("safety.math.correlation([1,2,3,4,5], [2,4,5,4,5])");
        assertThat(((Number) pearson.get("coefficient")).doubleValue()).isCloseTo(6 / Math.sqrt(60), within(1e-12));
        Map<?, ?> spearman = (Map<?, ?>) js.eval("safety.math.correlation([1,2,3,4,5], [5,6,7,8,7], 'spearman')");
        assertThat(((Number) spearman.get("coefficient")).doubleValue()).isCloseTo(8 / Math.sqrt(95), within(1e-12));
        assertThat(js.error("safety.math.correlation([1,2,3], [1,2,3], 'kendall')"))
                .contains("method must be pearson or spearman");
    }

    @Test
    void percentilesUseLinearInterpolation() {
        Map<?, ?> result = (Map<?, ?>) js.eval("safety.math.percentiles([10,9,8,7,6,5,4,3,2,1], [0,25,50,90,100])");
        assertThat(((List<?>) result.get("percentiles")).stream()
                .map(row -> ((Number) ((Map<?, ?>) row).get("value")).doubleValue()).toList())
                .containsExactly(1.0, 3.25, 5.5, 9.1, 10.0);
        assertThat(js.error("safety.math.percentiles([1,2], [101])")).contains("ps must be between 0 and 100");
        assertThat(js.error("safety.math.percentiles([1, 'x'])")).contains("values[1] is not a finite number");
    }

    @Test
    void tTestCoversOneSampleWelchAndPaired() {
        Map<?, ?> oneSample = (Map<?, ?>) js.eval("safety.math.tTest([5.1,4.9,5.0,5.2,4.8], 5)");
        assertThat(((Number) oneSample.get("t")).doubleValue()).isCloseTo(0.0, within(1e-9));
        assertThat(((Number) oneSample.get("pValue")).doubleValue()).isCloseTo(1.0, within(1e-9));
        Map<?, ?> welch = (Map<?, ?>) js.eval("safety.math.tTest("
                + "[27.5,21.0,19.0,23.6,17.0,17.9,16.9,20.1,21.9,22.6,23.1,19.6,19.0,21.7,21.4],"
                + "[27.1,22.0,20.8,23.4,23.4,23.5,25.8,22.0,24.8,20.2,21.9,22.1,22.9,20.5,24.4])");
        assertThat(welch.get("test")).isEqualTo("welch");
        assertThat(((Number) welch.get("t")).doubleValue()).isCloseTo(-2.46, within(0.01));
        assertThat(((Number) welch.get("df")).doubleValue()).isCloseTo(24.9, within(0.1));
        assertThat(((Number) welch.get("pValue")).doubleValue()).isCloseTo(0.021, within(0.001));
        Map<?, ?> paired = (Map<?, ?>) js.eval("safety.math.tTest([1,2,3,4,5], [1.5,2.1,3.7,4.2,5.9], { paired: true })");
        assertThat(((Number) paired.get("t")).doubleValue()).isCloseTo(-3.2071, within(1e-3));
        assertThat(js.error("safety.math.tTest([1,1,1], 1)")).contains("zero variance");
    }

    @Test
    void feedParsesRssAndAtom() {
        String rss = "<rss version=\\\"2.0\\\"><channel><title>News</title><link>https://example.com/</link>"
                + "<item><title>First</title><link>https://example.com/1</link>"
                + "<pubDate>Mon, 02 Nov 2026 10:00:00 GMT</pubDate><description>Hello</description>"
                + "<author>editor@example.com</author></item></channel></rss>";
        Map<?, ?> feed = (Map<?, ?>) js.eval("safety.parser.feed(\"" + rss + "\")");
        assertThat(feed.get("title")).isEqualTo("News");
        assertThat(feed.get("link")).isEqualTo("https://example.com/");
        Map<?, ?> item = (Map<?, ?>) ((List<?>) feed.get("items")).get(0);
        assertThat(item.get("title")).isEqualTo("First");
        assertThat(item.get("link")).isEqualTo("https://example.com/1");
        assertThat(item.get("published")).isEqualTo("2026-11-02T10:00:00Z");
        assertThat(item.get("summary")).isEqualTo("Hello");
        assertThat(item.get("author")).isEqualTo("editor@example.com");

        String atom = "<feed xmlns=\\\"http://www.w3.org/2005/Atom\\\"><title>Blog</title>"
                + "<link href=\\\"https://blog.example.com/\\\"/><updated>2026-11-01T00:00:00Z</updated>"
                + "<entry><title>Post</title><link href=\\\"https://blog.example.com/p\\\"/>"
                + "<updated>2026-11-01T00:00:00Z</updated><summary>Sum</summary>"
                + "<author><name>Kim</name></author></entry></feed>";
        Map<?, ?> atomFeed = (Map<?, ?>) js.eval("safety.parser.feed(\"" + atom + "\")");
        Map<?, ?> entry = (Map<?, ?>) ((List<?>) atomFeed.get("items")).get(0);
        assertThat(atomFeed.get("title")).isEqualTo("Blog");
        assertThat(entry.get("link")).isEqualTo("https://blog.example.com/p");
        assertThat(entry.get("published")).isEqualTo("2026-11-01T00:00:00Z");
        assertThat(entry.get("author")).isEqualTo("Kim");
    }

    @Test
    void feedKeepsAtMostTheItemLimitAndMarksTheRestTruncated() {
        Map<?, ?> feed = (Map<?, ?>) js.eval("safety.parser.feed('<rss version=\"2.0\"><channel><title>Many</title>' + "
                + "[...Array(" + (JsFeedHelpers.MAX_ITEMS + 1) + ").keys()].map(index => '<item><title>' + index "
                + "+ '</title></item>').join('') + '</channel></rss>')");
        List<?> items = (List<?>) feed.get("items");
        assertThat(items).hasSize(JsFeedHelpers.MAX_ITEMS);
        assertThat(((Map<?, ?>) items.get(JsFeedHelpers.MAX_ITEMS - 1)).get("title"))
                .isEqualTo(String.valueOf(JsFeedHelpers.MAX_ITEMS - 1));
        assertThat(feed.get("truncated")).isEqualTo(true);
    }

    @Test
    void feedRejectsDoctypeAndGarbage() {
        String xxe = "<?xml version=\\\"1.0\\\"?><!DOCTYPE rss [<!ENTITY xxe SYSTEM \\\"file:///etc/passwd\\\">]>"
                + "<rss version=\\\"2.0\\\"><channel><title>&xxe;</title></channel></rss>";
        assertThat(js.error("safety.parser.feed(\"" + xxe + "\")")).contains("safety.parser.feed");
        assertThat(js.error("safety.parser.feed('not xml')")).contains("not a readable RSS or Atom feed");
    }

    @Test
    void feedNeverResolvesExternalOrInternalEntities(@TempDir Path directory) throws IOException {
        String marker = "entity-marker-4f1c9d";
        Path secret = Files.writeString(directory.resolve("secret.txt"), marker);
        js.bind("external", "<?xml version=\"1.0\"?><!DOCTYPE rss [<!ENTITY xxe SYSTEM \"" + secret.toUri() + "\">]>"
                + "<rss version=\"2.0\"><channel><title>&xxe;</title></channel></rss>");
        js.bind("internal", "<?xml version=\"1.0\"?><!DOCTYPE rss [<!ENTITY inner \"" + marker + "\">]>"
                + "<rss version=\"2.0\"><channel><title>&inner;</title></channel></rss>");
        js.bind("undeclared", "<rss version=\"2.0\"><channel><title>&xxe;</title></channel></rss>");
        assertThat(js.error("safety.parser.feed(external)")).contains("not a readable RSS or Atom feed")
                .doesNotContain(marker);
        assertThat(js.error("safety.parser.feed(internal)")).contains("not a readable RSS or Atom feed")
                .doesNotContain(marker);
        assertThat(String.valueOf(feedOrError("undeclared"))).doesNotContain(marker);
    }

    @Test
    void feedBoundsItsInputAndFallsBackToAtomContentForTheSummary() {
        js.bind("oversized", "x".repeat(JsFeedHelpers.MAX_FEED_CHARS + 1));
        assertThat(js.error("safety.parser.feed(oversized)")).contains("safety.parser.feed: xmlText");
        assertThat(js.error("safety.parser.feed()")).contains("xmlText is required");
        assertThat(js.error("safety.parser.feed({ rss: true })")).contains("safety.parser.feed: xmlText");
        js.bind("atom", "<feed xmlns=\"http://www.w3.org/2005/Atom\"><title> Blog </title>"
                + "<entry><title>Post</title><content type=\"text\"> Full body </content></entry>"
                + "<entry><title>Bare</title></entry></feed>");
        Map<?, ?> feed = (Map<?, ?>) js.eval("safety.parser.feed(atom)");
        List<?> items = (List<?>) feed.get("items");
        assertThat(feed.get("title")).isEqualTo("Blog");
        assertThat(feed.get("truncated")).isEqualTo(false);
        assertThat(((Map<?, ?>) items.get(0)).get("summary")).isEqualTo("Full body");
        assertThat(((Map<?, ?>) items.get(1)).get("summary")).isNull();
        assertThat(((Map<?, ?>) items.get(1)).get("published")).isNull();
    }

    @Test
    void jsonValidateAcceptsBooleanSchemasAndRejectsOtherSchemaShapes() {
        assertThat(js.eval("safety.json.validate(true, { any: 'thing' }).valid")).isEqualTo(true);
        assertThat(js.eval("safety.json.validate(false, 1).valid")).isEqualTo(false);
        assertThat(js.eval("safety.json.validate({ type: 'null' }).valid")).isEqualTo(true);
        assertThat(js.error("safety.json.validate(5, 1)")).contains("schema must be an object or a boolean");
        assertThat(js.error("safety.json.validate([{ type: 'string' }], 'x')"))
                .contains("schema must be an object or a boolean");
        assertThat(js.error("safety.json.validate()")).contains("schema is required");
        assertThat(js.error("safety.json.validate('{ not json', 1)")).contains("safety.json.validate");
        assertThat(js.error("safety.json.validate({ type: 'string' }, 'x', { draft: '3' })"))
                .contains("draft must be one of 2020-12, 2019-09, 7, 6, 4");
    }

    @Test
    void regressionAndCorrelationRejectMismatchedOrConstantInput() {
        assertThat(js.error("safety.math.linearRegression([1,2,3], [1,2])"))
                .contains("both arrays must have the same length");
        assertThat(js.error("safety.math.correlation([1,2,3,4], [1,2,3])"))
                .contains("both arrays must have the same length");
        assertThat(js.error("safety.math.correlation([1,1,1], [1,2,3])")).contains("xs and ys must each vary");
        assertThat(js.error("safety.math.correlation([1,2], [1,2])")).contains("xs must contain between 3");
        assertThat(js.error("safety.math.linearRegression('12', [1,2])")).contains("xs must be an array of numbers");
        assertThat(js.error("safety.math.linearRegression([1,2])")).contains("ys is required");
        assertThat(js.error("safety.math.linearRegression(new Array(" + (JsMathHelpers.MAX_SAMPLES + 1)
                + ").fill(1), [1,2])")).contains("xs must contain between 2 and " + JsMathHelpers.MAX_SAMPLES);
    }

    @Test
    void perfectFitsReportExactCoefficientsWithoutUndefinedStatistics() {
        Map<?, ?> twoPoints = (Map<?, ?>) js.eval("safety.math.linearRegression([0, 2], [1, 5])");
        assertThat(((Number) twoPoints.get("slope")).doubleValue()).isCloseTo(2.0, within(1e-12));
        assertThat(((Number) twoPoints.get("intercept")).doubleValue()).isCloseTo(1.0, within(1e-12));
        assertThat(twoPoints.get("slopePValue")).isNull();
        Map<?, ?> perfect = (Map<?, ?>) js.eval("safety.math.correlation([1,2,3,4], [2,4,6,8])");
        assertThat(((Number) perfect.get("coefficient")).doubleValue()).isCloseTo(1.0, within(1e-12));
        assertThat(((Number) perfect.get("pValue")).doubleValue()).isCloseTo(0.0, within(1e-9));
        Map<?, ?> inverse = (Map<?, ?>) js.eval("safety.math.correlation([1,2,3,4], [8,6,4,2], 'spearman')");
        assertThat(((Number) inverse.get("coefficient")).doubleValue()).isCloseTo(-1.0, within(1e-12));
    }

    @Test
    void percentilesDefaultToQuartilesAndBoundTheirArguments() {
        Map<?, ?> quartiles = (Map<?, ?>) js.eval("safety.math.percentiles([1,2,3,4,5])");
        assertThat(((List<?>) quartiles.get("percentiles")).stream().map(row -> ((Map<?, ?>) row).get("value")))
                .extracting(value -> ((Number) value).doubleValue()).containsExactly(2.0, 3.0, 4.0);
        assertThat(js.error("safety.math.percentiles([])")).contains("values must contain between 1");
        assertThat(js.error("safety.math.percentiles([1,2], [])")).contains("ps must contain between 1 and "
                + JsMathHelpers.MAX_PERCENTILES);
        assertThat(js.error("safety.math.percentiles([1,2], new Array(" + (JsMathHelpers.MAX_PERCENTILES + 1)
                + ").fill(50))")).contains("ps must contain between 1 and " + JsMathHelpers.MAX_PERCENTILES);
        assertThat(js.error("safety.math.percentiles([1,2], [-1])")).contains("ps must be between 0 and 100");
        assertThat(js.error("safety.math.percentiles([1, Infinity])")).contains("values[1] is not a finite number");
    }

    @Test
    void tTestNeedsASecondSampleOfMatchingShape() {
        assertThat(js.error("safety.math.tTest([1,2,3])")).contains("sampleBOrMu is required");
        assertThat(js.error("safety.math.tTest([1], 0)")).contains("sampleA must contain between 2");
        assertThat(js.error("safety.math.tTest([1,2,3], [1])")).contains("sampleB must contain between 2");
        assertThat(js.error("safety.math.tTest([1,2,3], 'three')")).contains("sampleB must be an array of numbers");
        assertThat(js.error("safety.math.tTest([1,2,3], [1,2], { paired: true })"))
                .contains("both arrays must have the same length");
        assertThat(js.error("safety.math.tTest([1,2,3], [2,3,4], { paired: true })")).contains("zero variance");
        assertThat(js.error("safety.math.tTest([2,2,2], [5,5,5])")).contains("zero variance");
    }

    private Object feedOrError(String binding) {
        try {
            return js.eval("safety.parser.feed(" + binding + ")");
        } catch (PolyglotException e) {
            return e.getMessage();
        }
    }
}

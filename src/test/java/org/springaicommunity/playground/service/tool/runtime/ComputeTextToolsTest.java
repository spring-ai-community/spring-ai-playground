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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ComputeTextToolsTest extends ToolJsonResultTestSupport {

    @Test
    void textStatsCountsMixedEnglishAndKorean() {
        assertThat(json(runTestValues("textStats"))).isEqualTo(
                "{\"characters\":87,\"charactersNoSpaces\":74,\"words\":13,\"sentences\":3,\"paragraphs\":2,"
                        + "\"lines\":3,\"hangulSyllables\":14,\"readingTimeMinutes\":0.1,\"readingTimeSeconds\":4}");
    }

    @Test
    void textStatsNormalizesDecomposedHangulAndCrLf() {
        Object result = runOk("textStats", Map.of("text", "한글\r\n\r\nok.",
                "wordsPerMinute", 60L));
        assertThat(json(result)).isEqualTo(
                "{\"characters\":7,\"charactersNoSpaces\":5,\"words\":2,\"sentences\":2,\"paragraphs\":2,"
                        + "\"lines\":3,\"hangulSyllables\":2,\"readingTimeMinutes\":0,\"readingTimeSeconds\":2}");
    }

    @Test
    void textStatsRejectsBadInput() {
        assertThat(runError("textStats", Map.of())).contains("text required");
        assertThat(runError("textStats", Map.of("text", "a", "wordsPerMinute", 0L)))
                .contains("wordsPerMinute must be a positive number");
    }

    @Test
    void chunkTextPacksSentencesWithWholeSentenceOverlap() {
        assertThat(json(runTestValues("chunkText"))).isEqualTo(
                "{\"mode\":\"sentences\",\"size\":70,\"overlap\":30,\"count\":2,\"chunks\":["
                        + "{\"index\":0,\"start\":0,\"end\":66,\"length\":66,"
                        + "\"text\":\"Spring AI Playground runs tools locally. Each tool is a JSON spec.\"},"
                        + "{\"index\":1,\"start\":41,\"end\":84,\"length\":43,"
                        + "\"text\":\"Each tool is a JSON spec. 도구는 샌드박스에서 실행됩니다.\"}]}");
    }

    @Test
    void chunkTextCutsCharacterWindowsWithoutSplittingSurrogatePairs() {
        Object result = runOk("chunkText", Map.of("text", "ab😀cdefgh", "size", 3L, "overlap", 1L,
                "mode", "characters"));
        assertThat(texts(result)).containsExactly("ab", "b😀", "😀c", "cde", "efg", "gh");
    }

    @Test
    void chunkTextSplitsParagraphsAndOversizedUnits() {
        Object result = runOk("chunkText", Map.of("text", "First para.\n\nSecond paragraph is long.\n\nThird.",
                "size", 12L, "mode", "paragraphs"));
        assertThat(texts(result)).containsExactly("First para.", "Second parag", "raph is long", ".", "Third.");
    }

    @Test
    void chunkTextRejectsBadOptions() {
        assertThat(runError("chunkText", Map.of("text", "abc", "size", 5L, "overlap", 5L)))
                .contains("overlap must be an integer from 0 to size - 1");
        assertThat(runError("chunkText", Map.of("text", "abc", "mode", "words")))
                .contains("mode must be characters, sentences or paragraphs");
        assertThat(runError("chunkText", Map.of("text", "abc", "size", 0L)))
                .contains("size must be a positive integer");
    }

    @Test
    void textSimilarityScoresNearDuplicates() {
        assertThat(json(runTestValues("textSimilarity"))).isEqualTo(
                "{\"levenshteinDistance\":2,\"levenshteinRatio\":0.8947,\"jaccardWords\":0.6,\"ngramCosine\":0.8235,"
                        + "\"ngramSize\":3,\"lengthA\":19,\"lengthB\":19}");
    }

    @Test
    void textSimilarityHonoursCaseAndSkipsLevenshteinForLongTexts() {
        assertThat(json(runOk("textSimilarity", Map.of("textA", "Kitten", "textB", "sitting",
                "caseSensitive", true, "ngramSize", 2L)))).isEqualTo(
                "{\"levenshteinDistance\":3,\"levenshteinRatio\":0.5714,\"jaccardWords\":0,\"ngramCosine\":0.3651,"
                        + "\"ngramSize\":2,\"lengthA\":6,\"lengthB\":7}");
        Map<?, ?> longTexts = (Map<?, ?>) runOk("textSimilarity",
                Map.of("textA", "가".repeat(400), "textB", "가".repeat(300)));
        assertThat(longTexts.get("levenshteinDistance")).isNull();
        assertThat(longTexts.get("levenshteinRatio")).isNull();
        assertThat(json(longTexts.get("ngramCosine"))).isEqualTo("1");
    }

    @Test
    void textSimilarityRejectsBadNgramSize() {
        assertThat(runError("textSimilarity", Map.of("textA", "a", "textB", "b", "ngramSize", 11L)))
                .contains("ngramSize must be an integer from 1 to 10");
        assertThat(runError("textSimilarity", Map.of("textA", "a"))).contains("textA and textB required");
    }

    @Test
    void changeCaseProducesEveryCase() {
        assertThat(json(runTestValues("changeCase"))).isEqualTo(
                "{\"input\":\"user profile_ID loader\",\"words\":[\"user\",\"profile\",\"ID\",\"loader\"],"
                        + "\"results\":{\"camel\":\"userProfileIdLoader\",\"pascal\":\"UserProfileIdLoader\","
                        + "\"snake\":\"user_profile_id_loader\",\"kebab\":\"user-profile-id-loader\","
                        + "\"constant\":\"USER_PROFILE_ID_LOADER\",\"title\":\"User Profile Id Loader\","
                        + "\"sentence\":\"User profile id loader\",\"slug\":\"user-profile-id-loader\"}}");
    }

    @Test
    void changeCaseSplitsAcronymsAndSlugsDiacriticsAndHangul() {
        assertThat(json(runOk("changeCase", Map.of("text", "XMLHttpRequest version2Update", "to", "snake"))))
                .isEqualTo("{\"input\":\"XMLHttpRequest version2Update\","
                        + "\"words\":[\"XML\",\"Http\",\"Request\",\"version2\",\"Update\"],"
                        + "\"results\":{\"snake\":\"xml_http_request_version2_update\"}}");
        Map<?, ?> slug = (Map<?, ?>) ((Map<?, ?>) runOk("changeCase",
                Map.of("text", "Café déjà-vu: 안녕 세계!", "to", "slug"))).get("results");
        assertThat(slug.get("slug")).isEqualTo("cafe-deja-vu-안녕-세계");
    }

    @Test
    void changeCaseRejectsUnknownCase() {
        assertThat(runError("changeCase", Map.of("text", "a b", "to", "dot")))
                .contains("to must be one of: all, camel, pascal");
    }

    @Test
    void escapeTextEncodesHtml() {
        assertThat(runTestValues("escapeText")).isEqualTo("&lt;a href=&quot;/x&quot;&gt;Tom &amp; Jerry&lt;/a&gt;");
    }

    @Test
    void escapeTextRoundTripsEachFormat() {
        assertThat(runOk("escapeText", Map.of("text", "&lt;b&gt; &amp;amp; &#x1F600; &#65; &bogus; &copy;",
                "format", "html", "mode", "decode"))).isEqualTo("<b> &amp; 😀 A &bogus; ©");
        assertThat(runOk("escapeText", Map.of("text", "line1\n\"q\" \\ 한", "format", "json")))
                .isEqualTo("line1\\n\\\"q\\\" \\\\ 한");
        assertThat(runOk("escapeText", Map.of("text", "tab\\there \\u00e9", "format", "json", "mode", "decode")))
                .isEqualTo("tab\there é");
        assertThat(runOk("escapeText", Map.of("text", "\"quoted\\n\"", "format", "json", "mode", "decode")))
                .isEqualTo("quoted\n");
        assertThat(runOk("escapeText", Map.of("text", "a.b*c(1)/[x]-y", "format", "regex")))
                .isEqualTo("a\\.b\\*c\\(1\\)\\/\\[x\\]\\-y");
        assertThat(runOk("escapeText", Map.of("text", "a\\.b\\*c\\(1\\)", "format", "regex", "mode", "decode")))
                .isEqualTo("a.b*c(1)");
        assertThat(runOk("escapeText", Map.of("text", "a b&c=한", "format", "url")))
                .isEqualTo("a%20b%26c%3D%ED%95%9C");
        assertThat(runOk("escapeText", Map.of("text", "a+b%20c", "format", "url", "mode", "decode")))
                .isEqualTo("a+b c");
    }

    @Test
    void escapeTextRejectsMalformedInput() {
        assertThat(runError("escapeText", Map.of("text", "%E0%A4%A", "format", "url", "mode", "decode")))
                .contains("malformed percent-encoding");
        assertThat(runError("escapeText", Map.of("text", "bad \" quote", "format", "json", "mode", "decode")))
                .contains("not a valid JSON string body");
        assertThat(runError("escapeText", Map.of("text", "x", "format", "xml")))
                .contains("format must be html, json, regex or url");
    }

    @Test
    void htmlToMarkdownConvertsTestValues() {
        assertThat(json(runTestValues("htmlToMarkdown"))).isEqualTo(
                "{\"title\":\"\",\"markdown\":\"# Release notes\\n\\nSee [the docs](https://example.com/docs) for "
                        + "**details**.\\n\\n- Faster\\n- Safer\"}");
    }

    @Test
    void htmlToMarkdownHandlesBlocksListsTablesAndCode() {
        String html = """
                <html><head><title>Guide</title><style>p{}</style></head><body>
                <h2>Install <em>now</em></h2>
                <p>Run   <code>npm i</code> then<br>restart. <b>Bold</b> and <i> spaced </i> and <del>old</del>.</p>
                <pre><code class="language-bash">echo "hi"
                  indented
                </code></pre>
                <ol start="3"><li>Three<ul><li>nested <a href="page.html" title="T">link</a></li></ul></li>\
                <li><p>Four</p></li></ol>
                <blockquote><p>Quote one</p><p>Quote two</p></blockquote>
                <table><thead><tr><th>Name</th><th>Score</th></tr></thead>
                <tbody><tr><td>alice</td><td>8|7</td></tr><tr><td>bob</td></tr></tbody></table>
                <hr><p><img src="/img/a b.png" alt="Logo"> <a href="javascript:void(0)">js</a></p>
                <script>alert(1)</script><div>Loose <span>text</span><p>inside</p>tail</div>
                </body></html>""";
        Map<?, ?> result = (Map<?, ?>) runOk("htmlToMarkdown",
                Map.of("html", html, "baseUrl", "https://docs.example.com/guide/"));
        assertThat(result.get("title")).isEqualTo("Guide");
        assertThat(result.get("markdown")).isEqualTo("""
                ## Install *now*

                Run `npm i` then\\
                restart. **Bold** and *spaced* and ~~old~~.

                ```bash
                echo "hi"
                  indented
                ```

                3. Three
                   - nested [link](https://docs.example.com/guide/page.html "T")
                4. Four

                > Quote one
                >
                > Quote two

                | Name | Score |
                | --- | --- |
                | alice | 8\\|7 |
                | bob |  |

                ---

                ![Logo](</img/a b.png>) js

                Loose text

                inside

                tail""");
    }

    @Test
    void htmlToMarkdownWidensFencesAroundBackticks() {
        Map<?, ?> result = (Map<?, ?>) runOk("htmlToMarkdown",
                Map.of("html", "<p>Use <code>a`b</code></p><pre>a ``` b</pre>"));
        assertThat(result.get("markdown")).isEqualTo("Use ``a`b``\n\n````\na ``` b\n````");
    }

    @Test
    void htmlToMarkdownRejectsBadInput() {
        assertThat(runError("htmlToMarkdown", Map.of("html", "<p>a</p>", "baseUrl", "ftp://x")))
                .contains("baseUrl must be an absolute http(s) URL");
        assertThat(runError("htmlToMarkdown", Map.of("html", "   "))).contains("html required");
    }

    @Test
    void parseUrlDecodesComponentsAndRepeatedKeys() {
        assertThat(json(runTestValues("parseUrl"))).isEqualTo(
                "{\"href\":\"https://user@example.com:8443/docs/%EA%B0%80%EC%9D%B4%EB%93%9C?q=spring+ai&tag=a&tag=b#intro\","
                        + "\"scheme\":\"https\",\"username\":\"user\",\"password\":\"\",\"hostname\":\"example.com\","
                        + "\"port\":8443,\"effectivePort\":8443,\"origin\":\"https://example.com:8443\","
                        + "\"pathname\":\"/docs/%EA%B0%80%EC%9D%B4%EB%93%9C\",\"pathSegments\":[\"docs\",\"가이드\"],"
                        + "\"query\":{\"q\":\"spring ai\",\"tag\":[\"a\",\"b\"]},"
                        + "\"queryParams\":[{\"key\":\"q\",\"value\":\"spring ai\"},{\"key\":\"tag\",\"value\":\"a\"},"
                        + "{\"key\":\"tag\",\"value\":\"b\"}],\"fragment\":\"intro\",\"isAbsolute\":true}");
    }

    @Test
    void parseUrlBuildsAnEncodedUrlFromParts() {
        Map<String, Object> arguments = DefaultToolSpecFixtures.testValueArguments("parseUrl");
        arguments.put("mode", "build");
        Map<?, ?> built = (Map<?, ?>) runOk("parseUrl", arguments);
        assertThat(built.get("href"))
                .isEqualTo("https://example.com/docs/%EA%B0%80%EC%9D%B4%EB%93%9C?q=spring%20ai&tag=a&tag=b#intro");
        Map<?, ?> withUser = (Map<?, ?>) runOk("parseUrl", Map.of("mode", "build", "parts",
                Map.of("scheme", "HTTP", "hostname", "localhost", "port", 80, "pathname", "/a b/c/",
                        "username", "u@x", "password", "p:w")));
        assertThat(withUser.get("href")).isEqualTo("http://u%40x:p%3Aw@localhost:80/a%20b/c/");
        assertThat(withUser.get("origin")).isEqualTo("http://localhost");
        assertThat(withUser.get("password")).isEqualTo("p:w");
    }

    @Test
    void parseUrlHandlesRelativeReferencesAndIpv6() {
        Map<?, ?> relative = (Map<?, ?>) runOk("parseUrl", Map.of("url", "/search?x=1&y#top"));
        assertThat(relative.get("isAbsolute")).isEqualTo(false);
        assertThat(relative.get("origin")).isNull();
        assertThat(json(relative.get("query"))).isEqualTo("{\"x\":\"1\",\"y\":\"\"}");
        Map<?, ?> ipv6 = (Map<?, ?>) runOk("parseUrl", Map.of("url", "HTTP://[::1]:8080/p"));
        assertThat(ipv6.get("hostname")).isEqualTo("[::1]");
        assertThat(json(ipv6.get("effectivePort"))).isEqualTo("8080");
    }

    @Test
    void parseUrlRejectsInvalidUrls() {
        assertThat(runError("parseUrl", Map.of("url", "http://h:99999/")))
                .contains("port must be an integer from 0 to 65535");
        assertThat(runError("parseUrl", Map.of("url", "http://h/%zz"))).contains("malformed percent-encoding in path");
        assertThat(runError("parseUrl", Map.of("url", "http://h/a b"))).contains("must not contain whitespace");
        assertThat(runError("parseUrl", Map.of("mode", "build", "parts", Map.of("hostname", "x"))))
                .contains("parts.scheme required");
        assertThat(runError("parseUrl", Map.of("mode", "parse"))).contains("url required for mode=parse");
    }

    @Test
    void semverCompareComparesNumerically() {
        assertThat(json(runTestValues("semverCompare"))).isEqualTo(
                "{\"version\":\"1.2.3\",\"other\":\"1.10.0\",\"result\":-1,\"relation\":\"less\",\"difference\":\"minor\"}");
        assertThat(json(runOk("semverCompare", Map.of("action", "compare", "version", "v2.0.0-rc.1",
                "other", "2.0.0+build.5")))).isEqualTo(
                "{\"version\":\"2.0.0-rc.1\",\"other\":\"2.0.0\",\"result\":-1,\"relation\":\"less\","
                        + "\"difference\":\"prerelease\"}");
    }

    @Test
    void semverCompareSortsByPrecedence() {
        Object result = runOk("semverCompare", Map.of("action", "sort", "versions", List.of("1.10.0", "1.2.3",
                "2.0.0-rc.1", "1.2.10", "2.0.0", "2.0.0-alpha", "2.0.0-alpha.1", "2.0.0-alpha.beta")));
        assertThat(json(result)).isEqualTo("{\"sorted\":[\"1.2.3\",\"1.2.10\",\"1.10.0\",\"2.0.0-alpha\","
                + "\"2.0.0-alpha.1\",\"2.0.0-alpha.beta\",\"2.0.0-rc.1\",\"2.0.0\"]}");
        Object descending = runOk("semverCompare", Map.of("action", "sort", "descending", true,
                "versions", List.of("0.9.0", "1.0.0", "0.10.0")));
        assertThat(json(descending)).isEqualTo("{\"sorted\":[\"1.0.0\",\"0.10.0\",\"0.9.0\"]}");
    }

    @Test
    void semverCompareChecksRanges() {
        Map<String, Object> arguments = DefaultToolSpecFixtures.testValueArguments("semverCompare");
        arguments.put("action", "satisfies");
        assertThat(json(runOk("semverCompare", arguments))).isEqualTo(
                "{\"range\":\"^1.2.0\",\"satisfies\":true,\"matching\":[\"1.2.3\",\"1.2.10\",\"1.10.0\"],"
                        + "\"minSatisfying\":\"1.2.3\",\"maxSatisfying\":\"1.10.0\"}");
        assertThat(satisfies("^1.2.0 || >=2.0.0-rc.0", "2.0.0-rc.1")).isTrue();
        assertThat(satisfies("^1.2.3", "1.3.0-beta")).isFalse();
        assertThat(satisfies(">=1.2.3-beta.1 <1.3.0", "1.2.3-beta.2")).isTrue();
        assertThat(satisfies("~1.2", "1.3.0")).isFalse();
        assertThat(satisfies("~1.2", "1.2.9")).isTrue();
        assertThat(satisfies("^0.0.3", "0.0.4")).isFalse();
        assertThat(satisfies("^0.2.3", "0.2.9")).isTrue();
        assertThat(satisfies("1.x || >=3 <3.5.0", "3.4.0")).isTrue();
        assertThat(satisfies("1.x || >=3 <3.5.0", "2.0.0")).isFalse();
        assertThat(satisfies("<=1.2", "1.2.9")).isTrue();
        assertThat(satisfies(">1.2", "1.2.9")).isFalse();
        assertThat(satisfies("*", "0.0.1")).isTrue();
    }

    @Test
    void semverCompareBumpsLikeNpm() {
        assertThat(bump("1.2.3", "minor", null)).isEqualTo("1.3.0");
        assertThat(bump("1.2.3", "patch", null)).isEqualTo("1.2.4");
        assertThat(bump("1.0.0-rc.1", "major", null)).isEqualTo("1.0.0");
        assertThat(bump("1.2.3-rc.1", "patch", null)).isEqualTo("1.2.3");
        assertThat(bump("1.2.3", "prerelease", "beta")).isEqualTo("1.2.4-beta.0");
        assertThat(bump("1.2.4-beta.1", "prerelease", "beta")).isEqualTo("1.2.4-beta.2");
        assertThat(bump("1.2.4-alpha.1", "prerelease", "beta")).isEqualTo("1.2.4-beta.0");
        assertThat(bump("1.2.3", "prerelease", null)).isEqualTo("1.2.4-0");
    }

    @Test
    void semverCompareRejectsInvalidInput() {
        assertThat(runError("semverCompare", Map.of("action", "compare", "version", "1.2", "other", "1.2.0")))
                .contains("version is not a valid semantic version: 1.2");
        assertThat(runError("semverCompare", Map.of("action", "bump", "version", "1.2.3", "release", "huge")))
                .contains("release must be one of: major, minor, patch, prerelease");
        assertThat(runError("semverCompare", Map.of("action", "satisfies", "version", "1.0.0", "range", "^1.a")))
                .contains("invalid version in range: 1.a");
        assertThat(runError("semverCompare", Map.of("action", "sort"))).contains("versions must be an array");
        assertThat(runError("semverCompare", Map.of("action", "nope")))
                .contains("action must be compare, sort, satisfies or bump");
    }

    @Test
    void urlEncodeDecodesWhenAsked() {
        assertThat(runOk("urlEncode", Map.of("text", "hello%20world%20%26%20foo%3Dbar", "mode", "decode")))
                .isEqualTo("hello world & foo=bar");
        assertThat(runOk("urlEncode", Map.of("text", "a+b c"))).isEqualTo("a%2Bb%20c");
        assertThat(runError("urlEncode", Map.of("text", "%E0%A4%A", "mode", "decode")))
                .contains("malformed percent-encoding");
        assertThat(runError("urlEncode", Map.of("text", "x", "mode", "rot13"))).contains("mode must be encode or decode");
    }

    private static boolean satisfies(String range, String version) {
        Map<?, ?> result = (Map<?, ?>) runOk("semverCompare",
                Map.of("action", "satisfies", "range", range, "version", version));
        return (Boolean) result.get("satisfies");
    }

    private static String bump(String version, String release, String preid) {
        Map<String, Object> arguments = new HashMap<>(Map.of("action", "bump", "version", version, "release", release));
        if (preid != null) arguments.put("preid", preid);
        return (String) ((Map<?, ?>) runOk("semverCompare", arguments)).get("next");
    }

    private static List<Object> texts(Object chunkResult) {
        List<?> chunks = (List<?>) ((Map<?, ?>) chunkResult).get("chunks");
        return chunks.stream().map(chunk -> ((Map<?, ?>) chunk).get("text")).map(Object.class::cast).toList();
    }
}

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
import org.springaicommunity.playground.service.tool.runtime.RecordingFetchHarness.Outcome;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RobotsTxtToolTest {

    private static final String AGENT = "userAgent";

    private static String fixture() throws IOException {
        try (InputStream in = RobotsTxtToolTest.class.getResourceAsStream("/tool-fixtures/checkRobotsTxt.txt")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void appliesTheMostSpecificGroupAndTheLongestRule() throws IOException {
        RecordingFetchHarness harness = RecordingFetchHarness.create()
                .text("^https://example\\.com/robots\\.txt$", fixture(), "text/plain");

        Outcome blocked = harness.run("checkRobotsTxt", Map.of("url", "https://example.com/private/data"));
        assertThat(blocked.ok()).as("%s", blocked.error()).isTrue();
        assertThat(blocked.resultMap()).containsEntry("allowed", false)
                .containsEntry("matchedRule", Map.of("type", "disallow", "pattern", "/private/"));
        assertThat(((Number) blocked.resultMap().get("crawlDelay")).intValue()).isEqualTo(5);
        assertThat(blocked.resultMap().get("sitemaps")).isEqualTo(List.of("https://example.com/sitemap.xml"));

        Outcome allowed = harness.run("checkRobotsTxt", Map.of("url", "https://example.com/private/public-page"));
        assertThat(allowed.resultMap()).containsEntry("allowed", true);

        Outcome namedPdf = harness.run("checkRobotsTxt", Map.of("url", "https://example.com/files/a.pdf", AGENT, "Googlebot"));
        assertThat(namedPdf.resultMap()).containsEntry("allowed", false);
        assertThat(namedPdf.resultMap().get("matchedGroup")).isEqualTo(List.of("googlebot", "bingbot"));

        Outcome namedPrivate = harness.run("checkRobotsTxt", Map.of("url", "https://example.com/private/data", AGENT, "Googlebot"));
        assertThat(namedPrivate.resultMap()).containsEntry("allowed", true);
    }

    @Test
    void followsRfc9309ForMissingAndFailingFiles() {
        Outcome missing = RecordingFetchHarness.create().status("example\\.com", 404, "")
                .run("checkRobotsTxt", Map.of("url", "https://example.com/anything"));
        assertThat(missing.resultMap()).containsEntry("allowed", true);

        Outcome failing = RecordingFetchHarness.create().status("example\\.com", 503, "")
                .run("checkRobotsTxt", Map.of("url", "https://example.com/anything"));
        assertThat(failing.resultMap()).containsEntry("allowed", false);

        assertThat(RecordingFetchHarness.create().run("checkRobotsTxt",
                Map.of("url", "https://example.com/", AGENT, "two words")).error()).contains("product token");
    }

    @Test
    void aGroupThatAllowsEverythingDoesNotJoinTheNextGroup() {
        RecordingFetchHarness harness = RecordingFetchHarness.create().text("^https://example\\.com/robots\\.txt$",
                "User-agent: *\nDisallow:\n\nUser-agent: BadBot\nDisallow: /\n", "text/plain");

        Outcome everyone = harness.run("checkRobotsTxt", Map.of("url", "https://example.com/page"));
        assertThat(everyone.ok()).as("%s", everyone.error()).isTrue();
        assertThat(everyone.resultMap()).containsEntry("allowed", true);
        assertThat(everyone.resultMap().get("matchedGroup")).isEqualTo(List.of("*"));

        Outcome blocked = harness.run("checkRobotsTxt", Map.of("url", "https://example.com/page", AGENT, "BadBot"));
        assertThat(blocked.resultMap()).containsEntry("allowed", false);
    }
}

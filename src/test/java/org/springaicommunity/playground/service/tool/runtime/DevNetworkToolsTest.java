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

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SuppressWarnings("unchecked")
class DevNetworkToolsTest {

    private static final String OSV_VULN = """
            {"vulns":[{"id":"GHSA-29mw-wpgm-hmr9","summary":"ReDoS in lodash","aliases":["CVE-2020-28500"],
            "published":"2022-01-06T20:30:46Z","modified":"2025-09-29T21:12:31Z",
            "database_specific":{"severity":"MODERATE"},
            "severity":[{"type":"CVSS_V3","score":"CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:N/I:N/A:L"}],
            "affected":[{"package":{"ecosystem":"npm","name":"lodash"},
            "ranges":[{"type":"SEMVER","events":[{"introduced":"4.0.0"},{"fixed":"4.17.21"}]}]},
            {"package":{"ecosystem":"npm","name":"lodash-es"},
            "ranges":[{"type":"SEMVER","events":[{"introduced":"0"},{"fixed":"9.9.9"}]}]}]}]}
            """;

    private static Outcome run(RecordingFetchHarness harness, String tool, Map<String, Object> arguments) {
        return harness.run(tool, arguments);
    }

    private static int number(Object value) {
        return ((Number) value).intValue();
    }

    @Test
    void checkPackageVulnsQueriesOneVersionAndSummarizesFixedVersions() {
        Outcome outcome = run(RecordingFetchHarness.create().json("^https://api\\.osv\\.dev/v1/query$", OSV_VULN),
                "checkPackageVulns", Map.of("ecosystem", "npm", "name", "lodash", "version", "4.17.15"));

        assertThat(outcome.ok()).as("%s", outcome.error()).isTrue();
        assertThat(outcome.request(0).get("method")).isEqualTo("POST");
        assertThat(outcome.requestBody(0)).isEqualTo(Map.of(
                "package", Map.of("ecosystem", "npm", "name", "lodash"), "version", "4.17.15"));
        Map<String, Object> result = outcome.resultMap();
        assertThat(result.get("mode")).isEqualTo("single");
        assertThat(number(result.get("count"))).isEqualTo(1);
        Map<?, ?> vuln = (Map<String, Object>) ((List<?>) result.get("vulns")).get(0);
        assertThat(vuln.get("id")).isEqualTo("GHSA-29mw-wpgm-hmr9");
        assertThat(vuln.get("severity")).isEqualTo("MODERATE");
        assertThat(vuln.get("fixedVersions")).isEqualTo(List.of("4.17.21"));
        assertThat(vuln.get("aliases")).isEqualTo(List.of("CVE-2020-28500"));
        assertThat(vuln.get("url")).isEqualTo("https://osv.dev/vulnerability/GHSA-29mw-wpgm-hmr9");
    }

    @Test
    void checkPackageVulnsBatchReturnsIdsPerPackage() {
        Outcome outcome = run(RecordingFetchHarness.create().json("^https://api\\.osv\\.dev/v1/querybatch$",
                        "{\"results\":[{\"vulns\":[{\"id\":\"GHSA-1\",\"modified\":\"x\"}]},{}]}"),
                "checkPackageVulns", Map.of("packages", List.of(
                        Map.of("ecosystem", "npm", "name", "lodash", "version", "4.17.15"),
                        Map.of("ecosystem", "PyPI", "name", "requests"))));

        assertThat(outcome.ok()).as("%s", outcome.error()).isTrue();
        Map<String, Object> result = outcome.resultMap();
        assertThat(result.get("mode")).isEqualTo("batch");
        assertThat(number(result.get("vulnerablePackages"))).isEqualTo(1);
        List<?> results = (List<?>) result.get("results");
        assertThat(((Map<String, Object>) results.get(0)).get("vulnerabilityIds")).isEqualTo(List.of("GHSA-1"));
        assertThat(((Map<String, Object>) results.get(1)).get("version")).isNull();
        assertThat(outcome.requestBody(0).get("queries")).asList().hasSize(2);
    }

    @Test
    void checkPackageVulnsRejectsAnUnknownEcosystemAndReportsHttpErrors() {
        Outcome invalid = run(RecordingFetchHarness.create(), "checkPackageVulns",
                Map.of("ecosystem", "pypi", "name", "requests"));
        assertThat(invalid.ok()).isFalse();
        assertThat(invalid.error()).contains("case-sensitive");

        Outcome failed = run(RecordingFetchHarness.create().status("api\\.osv\\.dev", 500, "boom"),
                "checkPackageVulns", Map.of("ecosystem", "npm", "name", "lodash"));
        assertThat(failed.ok()).isTrue();
        assertThat(failed.resultMap()).containsEntry("success", false);
        assertThat(number(failed.resultMap().get("status"))).isEqualTo(500);
    }

    @Test
    void getPackageInfoResolvesTheDefaultVersionThenReadsItsDetails() {
        Outcome outcome = run(RecordingFetchHarness.create()
                        .json("^https://api\\.deps\\.dev/v3/systems/NPM/packages/%40colors%2Fcolors/versions/1\\.6\\.0$", """
                                {"versionKey":{"system":"NPM","name":"@colors/colors","version":"1.6.0"},
                                "publishedAt":"2023-07-10T00:00:00Z","isDefault":true,"isDeprecated":false,
                                "licenses":["MIT"],"advisoryKeys":[{"id":"GHSA-xxxx-yyyy-zzzz"}],
                                "links":[{"label":"SOURCE_REPO","url":"git+https://github.com/DABH/colors.js.git"}],
                                "relatedProjects":[{"projectKey":{"id":"github.com/dabh/colors.js"}}]}
                                """)
                        .json("^https://api\\.deps\\.dev/v3/systems/NPM/packages/%40colors%2Fcolors$", """
                                {"versions":[
                                {"versionKey":{"version":"1.5.0"},"publishedAt":"2022-02-12T00:00:00Z","isDefault":false},
                                {"versionKey":{"version":"1.6.0"},"publishedAt":"2023-07-10T00:00:00Z","isDefault":true}]}
                                """),
                "getPackageInfo", Map.of("ecosystem", "npm", "name", "@colors/colors"));

        assertThat(outcome.ok()).as("%s", outcome.error()).isTrue();
        assertThat(outcome.requests()).hasSize(2);
        Map<String, Object> result = outcome.resultMap();
        assertThat(result.get("version")).isEqualTo("1.6.0");
        assertThat(result.get("licenses")).isEqualTo(List.of("MIT"));
        assertThat(result.get("defaultVersion")).isEqualTo("1.6.0");
        assertThat(number(result.get("versionCount"))).isEqualTo(2);
        assertThat(((Map<String, Object>) result.get("links")).get("SOURCE_REPO")).isEqualTo("git+https://github.com/DABH/colors.js.git");
        assertThat(((Map<String, Object>) ((List<?>) result.get("advisories")).get(0)).get("url"))
                .isEqualTo("https://osv.dev/vulnerability/GHSA-xxxx-yyyy-zzzz");
    }

    @Test
    void getPackageInfoNormalizesPypiNamesAndReportsMissingPackages() {
        Outcome outcome = run(RecordingFetchHarness.create()
                        .status("^https://api\\.deps\\.dev/v3/systems/PYPI/packages/zope-interface$", 404, "{\"error\":\"not found\"}"),
                "getPackageInfo", Map.of("ecosystem", "pypi", "name", "Zope.Interface"));
        assertThat(outcome.ok()).as("%s", outcome.error()).isTrue();
        assertThat(number(outcome.resultMap().get("status"))).isEqualTo(404);

        Outcome invalid = run(RecordingFetchHarness.create(), "getPackageInfo", Map.of("ecosystem", "NPM", "name", "react"));
        assertThat(invalid.error()).contains("ecosystem must be one of");
    }

    @Test
    void getPackageVersionsSortsCratesNewestFirstAndFlagsPrereleases() {
        Outcome outcome = run(RecordingFetchHarness.create().json("^https://crates\\.io/api/v1/crates/serde$", """
                        {"crate":{"max_stable_version":"1.0.10","max_version":"2.0.0-rc.1"},
                        "versions":[{"num":"1.0.9","created_at":"2024-01-01T00:00:00Z","yanked":false},
                        {"num":"2.0.0-rc.1","created_at":"2024-03-01T00:00:00Z","yanked":false},
                        {"num":"1.0.10","created_at":"2024-02-01T00:00:00Z","yanked":true}]}
                        """),
                "getPackageVersions", Map.of("ecosystem", "cargo", "name", "serde", "limit", 2L));

        assertThat(outcome.ok()).as("%s", outcome.error()).isTrue();
        Map<String, Object> result = outcome.resultMap();
        assertThat(result.get("latest")).isEqualTo("1.0.10");
        assertThat(number(result.get("versionCount"))).isEqualTo(3);
        List<?> versions = (List<?>) result.get("versions");
        assertThat(versions).hasSize(2);
        assertThat(((Map<String, Object>) versions.get(0))).containsEntry("version", "2.0.0-rc.1").containsEntry("prerelease", true);
        assertThat(((Map<String, Object>) versions.get(1))).containsEntry("version", "1.0.10").containsEntry("yanked", true);
    }

    @Test
    void getPackageVersionsReadsMavenMetadataAndEscapesGoModulePaths() {
        Outcome maven = run(RecordingFetchHarness.create().text(
                        "^https://repo1\\.maven\\.org/maven2/org/springframework/ai/spring-ai-model/maven-metadata\\.xml$", """
                                <metadata><groupId>org.springframework.ai</groupId><artifactId>spring-ai-model</artifactId>
                                <versioning><latest>2.1.0-RC2</latest><release>2.1.0-RC2</release>
                                <versions><version>1.0.0-M7</version><version>1.0.0</version><version>1.0.3</version>
                                <version>2.1.0-RC2</version></versions></versioning></metadata>
                                """, "application/xml"),
                "getPackageVersions", Map.of("ecosystem", "maven", "name", "org.springframework.ai:spring-ai-model",
                        "stableOnly", true));
        assertThat(maven.ok()).as("%s", maven.error()).isTrue();
        assertThat(maven.resultMap().get("latest")).isEqualTo("2.1.0-RC2");
        assertThat(((List<?>) maven.resultMap().get("versions")).stream().map(entry -> String.valueOf(((Map<String, Object>) entry).get("version"))))
                .containsExactly("1.0.3", "1.0.0");

        Outcome go = run(RecordingFetchHarness.create().text(
                        "^https://proxy\\.golang\\.org/github\\.com/!burnt!sushi/toml/@v/list$", "v1.2.0\nv1.10.0\nv1.3.0-beta\n", "text/plain"),
                "getPackageVersions", Map.of("ecosystem", "go", "name", "github.com/BurntSushi/toml"));
        assertThat(go.ok()).as("%s", go.error()).isTrue();
        assertThat(go.resultMap().get("latest")).isEqualTo("v1.10.0");
    }

    @Test
    void getPackageVersionsKeepsBuildFlavoursAndPostReleasesStable() {
        Outcome maven = run(RecordingFetchHarness.create().text(
                        "^https://repo1\\.maven\\.org/maven2/com/google/guava/guava/maven-metadata\\.xml$", """
                                <metadata><groupId>com.google.guava</groupId><artifactId>guava</artifactId>
                                <versioning><latest>33.4.0-jre</latest><release>33.4.0-jre</release>
                                <versions><version>23.0</version><version>33.4.0-android</version>
                                <version>33.4.0-jre</version><version>34.0.0-SNAPSHOT</version></versions>
                                </versioning></metadata>
                                """, "application/xml"),
                "getPackageVersions", Map.of("ecosystem", "maven", "name", "com.google.guava:guava", "stableOnly", true));
        assertThat(maven.ok()).as("%s", maven.error()).isTrue();
        assertThat(versionsOf(maven)).containsExactly("33.4.0-jre", "33.4.0-android", "23.0");

        Outcome pypi = run(RecordingFetchHarness.create().json("^https://pypi\\.org/pypi/demo/json$", """
                        {"info":{"version":"1.0.post1"},
                        "releases":{"1.0":[],"1.0.post1":[],"1.1rc1":[],"1.1.dev2":[]}}
                        """),
                "getPackageVersions", Map.of("ecosystem", "pypi", "name", "demo", "stableOnly", true));
        assertThat(pypi.ok()).as("%s", pypi.error()).isTrue();
        assertThat(versionsOf(pypi)).containsExactly("1.0.post1", "1.0");
    }

    @SuppressWarnings("unchecked")
    private static List<String> versionsOf(Outcome outcome) {
        return ((List<?>) outcome.resultMap().get("versions")).stream()
                .map(entry -> String.valueOf(((Map<String, Object>) entry).get("version"))).toList();
    }

    @Test
    void getPackageVersionsValidatesInputAndReportsHttpErrors() {
        assertThat(run(RecordingFetchHarness.create(), "getPackageVersions",
                Map.of("ecosystem", "maven", "name", "spring-core")).error()).contains("groupId:artifactId");
        assertThat(run(RecordingFetchHarness.create(), "getPackageVersions",
                Map.of("ecosystem", "pip", "name", "requests")).error()).contains("ecosystem must be one of");

        Outcome failed = run(RecordingFetchHarness.create().status("^https://pypi\\.org/pypi/nope-pkg/json$", 404, "{}"),
                "getPackageVersions", Map.of("ecosystem", "pypi", "name", "nope-pkg"));
        assertThat(failed.resultMap()).containsEntry("success", false);
    }

    @Test
    void getCveParsesMetricsWeaknessesAndKevData() {
        Outcome outcome = run(RecordingFetchHarness.create().json(
                        "^https://services\\.nvd\\.nist\\.gov/rest/json/cves/2\\.0\\?cveId=CVE-2021-44228$", """
                                {"resultsPerPage":1,"startIndex":0,"totalResults":1,"vulnerabilities":[{"cve":{
                                "id":"CVE-2021-44228","published":"2021-12-10T10:15:09.143","lastModified":"2025-10-27",
                                "vulnStatus":"Analyzed","cisaExploitAdd":"2021-12-10","cisaActionDue":"2021-12-24",
                                "cisaVulnerabilityName":"Apache Log4j2 RCE",
                                "descriptions":[{"lang":"es","value":"x"},{"lang":"en","value":"Apache Log4j2 JNDI features..."}],
                                "metrics":{"cvssMetricV31":[{"source":"other","type":"Secondary","cvssData":{"baseScore":9.0,"baseSeverity":"CRITICAL","vectorString":"v2"}},
                                {"source":"nvd","type":"Primary","cvssData":{"baseScore":10.0,"baseSeverity":"CRITICAL","vectorString":"CVSS:3.1/AV:N"}}]},
                                "weaknesses":[{"description":[{"lang":"en","value":"CWE-502"},{"lang":"en","value":"NVD-CWE-Other"}]}],
                                "references":[{"url":"https://logging.apache.org/log4j/2.x/security.html"}]}}]}
                                """),
                "getCve", Map.of("cveId", "cve-2021-44228"));

        assertThat(outcome.ok()).as("%s", outcome.error()).isTrue();
        Map<?, ?> cve = (Map<String, Object>) ((List<?>) outcome.resultMap().get("cves")).get(0);
        assertThat(cve.get("description")).isEqualTo("Apache Log4j2 JNDI features...");
        assertThat(((Map<String, Object>) cve.get("cvssV31")).get("vector")).isEqualTo("CVSS:3.1/AV:N");
        assertThat(cve.get("cvssV40")).isNull();
        assertThat(cve.get("cwes")).isEqualTo(List.of("CWE-502"));
        assertThat(((Map<String, Object>) cve.get("knownExploited")).get("dueDate")).isEqualTo("2021-12-24");
        assertThat(cve.get("url")).isEqualTo("https://nvd.nist.gov/vuln/detail/CVE-2021-44228");
    }

    @Test
    void getCveBuildsKeywordQueriesAndRejectsAmbiguousInput() {
        Outcome outcome = run(RecordingFetchHarness.create().json(
                        "^https://services\\.nvd\\.nist\\.gov/rest/json/cves/2\\.0\\?keywordSearch=log4j%20jndi&keywordExactMatch&resultsPerPage=5&startIndex=10$",
                        "{\"totalResults\":0,\"vulnerabilities\":[]}"),
                "getCve", Map.of("keyword", "log4j jndi", "exactMatch", true, "resultsPerPage", 5L, "startIndex", 10L));
        assertThat(outcome.ok()).as("%s", outcome.error()).isTrue();
        assertThat(outcome.resultMap().get("cves")).asList().isEmpty();

        assertThat(run(RecordingFetchHarness.create(), "getCve", Map.of("cveId", "CVE-2021-1", "keyword", "x")).error())
                .contains("exactly one");
        assertThat(run(RecordingFetchHarness.create(), "getCve", Map.of("cveId", "log4shell")).error())
                .contains("CVE-2021-44228");
        Outcome limited = run(RecordingFetchHarness.create().status("nvd\\.nist\\.gov", 403, "rate limited"),
                "getCve", Map.of("cveId", "CVE-2021-44228"));
        assertThat(number(limited.resultMap().get("status"))).isEqualTo(403);
    }

    @Test
    void getProductEolListsCyclesAndReadsOneCycle() {
        Outcome all = run(RecordingFetchHarness.create().json("^https://endoflife\\.date/api/v1/products/python$", """
                        {"result":{"name":"python","label":"Python","category":"lang",
                        "links":{"html":"https://endoflife.date/python","releasePolicy":"https://devguide.python.org/versions/"},
                        "releases":[{"name":"3.13","releaseDate":"2024-10-07","isLts":false,"isEol":false,"eolFrom":"2029-10-31",
                        "isMaintained":true,"latest":{"name":"3.13.9","date":"2026-10-14"}},
                        {"name":"2.7","releaseDate":"2010-07-03","isEol":true,"eolFrom":"2020-01-01","isMaintained":false}]}}
                        """),
                "getProductEol", Map.of("product", "python", "limit", 1L));
        assertThat(all.ok()).as("%s", all.error()).isTrue();
        Map<String, Object> result = all.resultMap();
        assertThat(number(result.get("releaseCount"))).isEqualTo(2);
        assertThat(number(result.get("maintainedCount"))).isEqualTo(1);
        assertThat((List<?>) result.get("releases")).hasSize(1);
        assertThat(((Map<String, Object>) ((List<?>) result.get("releases")).get(0))).containsEntry("latest", "3.13.9");

        Outcome one = run(RecordingFetchHarness.create().json("^https://endoflife\\.date/api/v1/products/python/releases/3\\.12$",
                        "{\"result\":{\"name\":\"3.12\",\"isEol\":false,\"eolFrom\":\"2028-10-31\",\"isMaintained\":true}}"),
                "getProductEol", Map.of("product", "python", "release", "3.12"));
        assertThat(((Map<String, Object>) one.resultMap().get("release")).get("eolFrom")).isEqualTo("2028-10-31");
    }

    @Test
    void getProductEolRejectsBadIdsAndReportsUnknownProducts() {
        assertThat(run(RecordingFetchHarness.create(), "getProductEol", Map.of("product", "Python 3")).error())
                .contains("endoflife.date product id");
        Outcome missing = run(RecordingFetchHarness.create().status("endoflife\\.date", 404, "Not Found"),
                "getProductEol", Map.of("product", "nope"));
        assertThat(missing.resultMap()).containsEntry("success", false);
    }

    @Test
    void listImageTagsMapsOfficialImagesToTheLibraryNamespace() {
        Outcome outcome = run(RecordingFetchHarness.create().json(
                        "^https://hub\\.docker\\.com/v2/namespaces/library/repositories/nginx/tags\\?page=2&page_size=5$", """
                                {"count":1381,"next":"https://hub.docker.com/...page=3","results":[{"name":"alpine",
                                "last_updated":"2026-11-05T21:32:15Z","full_size":26063362,"digest":"sha256:abc",
                                "images":[{"os":"linux","architecture":"amd64"},{"os":"linux","architecture":"arm","variant":"v7"}]}]}
                                """),
                "listImageTags", Map.of("image", "nginx", "pageSize", 5L, "page", 2L));

        assertThat(outcome.ok()).as("%s", outcome.error()).isTrue();
        Map<String, Object> result = outcome.resultMap();
        assertThat(result.get("image")).isEqualTo("library/nginx");
        assertThat(result.get("hasNext")).isEqualTo(true);
        Map<?, ?> tag = (Map<String, Object>) ((List<?>) result.get("tags")).get(0);
        assertThat(tag.get("platforms")).isEqualTo(List.of("linux/amd64", "linux/arm/v7"));
        assertThat(tag.get("digest")).isEqualTo("sha256:abc");
    }

    @Test
    void listImageTagsRejectsRegistryHostsAndReportsMissingRepositories() {
        assertThat(run(RecordingFetchHarness.create(), "listImageTags", Map.of("image", "ghcr.io/owner/app")).error())
                .contains("Docker Hub repository");
        Outcome missing = run(RecordingFetchHarness.create().status("hub\\.docker\\.com", 404, "{}"),
                "listImageTags", Map.of("image", "bitnami/nope"));
        assertThat(number(missing.resultMap().get("status"))).isEqualTo(404);
    }

    @Test
    void searchGithubIssuesAddsTheTypeQualifierAndSort() {
        Outcome outcome = run(RecordingFetchHarness.create().json(
                        "^https://api\\.github\\.com/search/issues\\?q=repo%3Aspring-projects%2Fspring-ai%20memory%20is%3Apr&per_page=5&page=1&sort=updated&order=desc$",
                        """
                                {"total_count":1,"incomplete_results":false,"items":[{"number":42,"title":"Fix memory",
                                "state":"open","pull_request":{},"repository_url":"https://api.github.com/repos/spring-projects/spring-ai",
                                "user":{"login":"octocat"},"labels":[{"name":"bug"}],"comments":3,"created_at":"c","updated_at":"u",
                                "closed_at":null,"html_url":"https://github.com/spring-projects/spring-ai/pull/42"}]}
                                """),
                "searchGithubIssues", Map.of("query", "repo:spring-projects/spring-ai memory", "type", "pr",
                        "sort", "updated", "perPage", 5L));

        assertThat(outcome.ok()).as("%s", outcome.error()).isTrue();
        assertThat(outcome.requestHeaders(0)).containsEntry("X-GitHub-Api-Version", "2022-11-28");
        Map<?, ?> item = (Map<String, Object>) ((List<?>) outcome.resultMap().get("items")).get(0);
        assertThat(item.get("isPullRequest")).isEqualTo(true);
        assertThat(item.get("repository")).isEqualTo("spring-projects/spring-ai");
        assertThat(item.get("labels")).isEqualTo(List.of("bug"));
    }

    @Test
    void searchGithubIssuesRejectsUnknownSortsAndReportsRateLimits() {
        assertThat(run(RecordingFetchHarness.create(), "searchGithubIssues", Map.of("query", "x", "sort", "stars")).error())
                .contains("sort must be one of");
        Outcome limited = run(RecordingFetchHarness.create().status("api\\.github\\.com", 403, "{\"message\":\"rate limit\"}"),
                "searchGithubIssues", Map.of("query", "x"));
        assertThat(number(limited.resultMap().get("status"))).isEqualTo(403);
    }

    @Test
    void listGithubCommitsAppliesFiltersAndShapesCommits() {
        Outcome outcome = run(RecordingFetchHarness.create().json(
                        "^https://api\\.github\\.com/repos/spring-projects/spring-ai/commits\\?per_page=2&page=1&path=README\\.md&since=2026-01-01T00%3A00%3A00\\.000Z$",
                        """
                                [{"sha":"abcdef1234567","html_url":"https://github.com/x/y/commit/abcdef1",
                                "author":{"login":"octocat"},
                                "commit":{"message":"Fix typo\\n\\nLonger body","author":{"name":"Octo Cat","date":"2026-02-01T00:00:00Z"}}}]
                                """),
                "listGithubCommits", Map.of("owner", "spring-projects", "repo", "spring-ai", "path", "README.md",
                        "since", "2026-01-01T00:00:00Z", "perPage", 2L));

        assertThat(outcome.ok()).as("%s", outcome.error()).isTrue();
        Map<String, Object> commit = outcome.resultList().get(0);
        assertThat(commit).containsEntry("shortSha", "abcdef1").containsEntry("title", "Fix typo")
                .containsEntry("authorLogin", "octocat");
    }

    @Test
    void listGithubCommitsRejectsPathTraversalAndBadTimestamps() {
        assertThat(run(RecordingFetchHarness.create(), "listGithubCommits", Map.of("owner", "..", "repo", "x")).error())
                .contains("owner is required");
        assertThat(run(RecordingFetchHarness.create(), "listGithubCommits",
                Map.of("owner", "a", "repo", "b", "since", "yesterday")).error()).contains("ISO 8601");
        Outcome missing = run(RecordingFetchHarness.create().status("api\\.github\\.com", 404, "{}"),
                "listGithubCommits", Map.of("owner", "a", "repo", "b"));
        assertThat(missing.resultMap()).containsEntry("success", false);
    }

    @Test
    void listGithubPullsPinsStateSortAndBase() {
        Outcome outcome = run(RecordingFetchHarness.create().json(
                        "^https://api\\.github\\.com/repos/spring-projects/spring-ai/pulls\\?state=closed&sort=updated&direction=desc&per_page=10&page=1&base=main$",
                        """
                                [{"number":7,"title":"Add tool","state":"closed","draft":false,"user":{"login":"dev"},
                                "base":{"ref":"main"},"head":{"label":"dev:feature"},"labels":[],"created_at":"c","updated_at":"u",
                                "merged_at":"2026-03-01T00:00:00Z","closed_at":"2026-03-01T00:00:00Z","html_url":"https://github.com/x/y/pull/7"}]
                                """),
                "listGithubPulls", Map.of("owner", "spring-projects", "repo", "spring-ai", "state", "closed",
                        "sort", "updated", "base", "main"));

        assertThat(outcome.ok()).as("%s", outcome.error()).isTrue();
        assertThat(outcome.resultList().get(0)).containsEntry("head", "dev:feature")
                .containsEntry("mergedAt", "2026-03-01T00:00:00Z");
        assertThat(run(RecordingFetchHarness.create(), "listGithubPulls",
                Map.of("owner", "a", "repo", "b", "state", "merged")).error()).contains("state must be one of");
    }

    @Test
    void getGithubPullFilesClipsPatchesAndTotalsChanges() {
        String longPatch = "+" + "x".repeat(2500);
        Outcome outcome = run(RecordingFetchHarness.create().json(
                        "^https://api\\.github\\.com/repos/spring-projects/spring-ai/pulls/12/files\\?per_page=30&page=1$",
                        "[{\"filename\":\"A.java\",\"status\":\"modified\",\"additions\":3,\"deletions\":1,\"changes\":4,\"patch\":\"@@ -1 +1 @@\"},"
                                + "{\"filename\":\"B.java\",\"status\":\"renamed\",\"previous_filename\":\"Old.java\",\"additions\":10,"
                                + "\"deletions\":0,\"changes\":10,\"patch\":\"" + longPatch + "\"}]"),
                "getGithubPullFiles", Map.of("owner", "spring-projects", "repo", "spring-ai", "number", 12L));

        assertThat(outcome.ok()).as("%s", outcome.error()).isTrue();
        Map<String, Object> result = outcome.resultMap();
        assertThat(number(result.get("additions"))).isEqualTo(13);
        Map<?, ?> renamed = (Map<String, Object>) ((List<?>) result.get("files")).get(1);
        assertThat(renamed.get("previousFilename")).isEqualTo("Old.java");
        assertThat((String) renamed.get("patch")).contains("[patch truncated, 2501 chars]").hasSizeLessThan(2100);

        assertThat(run(RecordingFetchHarness.create(), "getGithubPullFiles",
                Map.of("owner", "a", "repo", "b", "number", 0L)).error()).contains("pull request number");
    }

    @Test
    void listGithubAdvisoriesFiltersAndHandlesBothPatchedVersionShapes() {
        Outcome outcome = run(RecordingFetchHarness.create().json(
                        "^https://api\\.github\\.com/advisories\\?ecosystem=npm&affects=lodash&severity=high&per_page=5$", """
                                [{"ghsa_id":"GHSA-35jh-r3h4-6jhm","cve_id":"CVE-2021-23337","summary":"Command injection",
                                "severity":"high","cvss":{"score":7.2},"published_at":"p","updated_at":"u","withdrawn_at":null,
                                "html_url":"https://github.com/advisories/GHSA-35jh-r3h4-6jhm","vulnerabilities":[
                                {"package":{"ecosystem":"npm","name":"lodash"},"vulnerable_version_range":"< 4.17.21","first_patched_version":"4.17.21"},
                                {"package":{"ecosystem":"npm","name":"lodash-es"},"vulnerable_version_range":"< 4.17.21","first_patched_version":{"identifier":"4.17.21"}}]}]
                                """),
                "listGithubAdvisories", Map.of("ecosystem", "npm", "packageName", "lodash", "severity", "high", "perPage", 5L));

        assertThat(outcome.ok()).as("%s", outcome.error()).isTrue();
        Map<String, Object> advisory = outcome.resultList().get(0);
        assertThat(((Number) advisory.get("cvssScore")).doubleValue()).isEqualTo(7.2);
        List<?> vulnerabilities = (List<?>) advisory.get("vulnerabilities");
        assertThat(((Map<String, Object>) vulnerabilities.get(0)).get("firstPatchedVersion")).isEqualTo("4.17.21");
        assertThat(((Map<String, Object>) vulnerabilities.get(1)).get("firstPatchedVersion")).isEqualTo("4.17.21");

        assertThat(run(RecordingFetchHarness.create(), "listGithubAdvisories", Map.of("ecosystem", "pypi")).error())
                .contains("ecosystem must be one of");
        Outcome failed = run(RecordingFetchHarness.create().status("api\\.github\\.com", 422, "{}"),
                "listGithubAdvisories", Map.of("perPage", 5L));
        assertThat(number(failed.resultMap().get("status"))).isEqualTo(422);
    }

}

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
class WebInspectionToolsTest {

    private static final String DNS_BOOTSTRAP = """
            {"services":[[["com","net"],["https://rdap.verisign.com/com/v1/"]],
            [["co.uk"],["https://rdap.example-uk.test/"]],
            [["kg"],["http://rdap.cctld.kg/"]]]}
            """;

    private static int number(Object value) {
        return ((Number) value).intValue();
    }

    private static Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }

    private static List<Object> list(Object value) {
        return (List<Object>) value;
    }

    @Test
    void dnsLookupQueriesCloudflareAndUnquotesTxtRecords() {
        Outcome outcome = RecordingFetchHarness.create().json("^https://cloudflare-dns\\.com/dns-query\\?name=example\\.com&type=TXT$", """
                        {"Status":0,"TC":false,"AD":true,"Answer":[{"name":"example.com","type":16,"TTL":300,
                        "data":"\\"v=spf1 -all\\""},{"name":"example.com","type":16,"TTL":300,"data":"\\"part one \\" \\"part two\\""}]}
                        """)
                .run("dnsLookup", Map.of("name", "Example.COM.", "type", "TXT"));

        assertThat(outcome.ok()).as("%s", outcome.error()).isTrue();
        assertThat(outcome.requestHeaders(0)).containsEntry("Accept", "application/dns-json");
        Map<String, Object> result = outcome.resultMap();
        assertThat(result).containsEntry("status", "NOERROR").containsEntry("authenticatedData", true);
        assertThat(list(result.get("answers")).stream().map(answer -> map(answer).get("data")))
                .containsExactly("v=spf1 -all", "part one part two");
        assertThat(number(result.get("matchingAnswers"))).isEqualTo(2);
    }

    @Test
    void dnsLookupReportsNxdomainWithAuthorityFromGoogle() {
        Outcome outcome = RecordingFetchHarness.create().json("^https://dns\\.google/resolve\\?name=missing\\.example&type=A$", """
                        {"Status":3,"TC":false,"AD":false,"Authority":[{"name":"example.","type":6,"TTL":86400,
                        "data":"a.root-servers.net. nstld.verisign-grs.com. 1 1800 900 604800 86400"}]}
                        """)
                .run("dnsLookup", Map.of("name", "missing.example", "resolver", "google"));

        assertThat(outcome.ok()).as("%s", outcome.error()).isTrue();
        assertThat(outcome.resultMap()).containsEntry("status", "NXDOMAIN");
        assertThat(map(list(outcome.resultMap().get("authority")).get(0))).containsEntry("type", "SOA")
                .containsEntry("name", "example");
    }

    @Test
    void dnsLookupRejectsBadNamesTypesAndReportsHttpErrors() {
        assertThat(RecordingFetchHarness.create().run("dnsLookup", Map.of("name", "bad host")).error())
                .contains("ASCII host name");
        assertThat(RecordingFetchHarness.create().run("dnsLookup", Map.of("name", "example.com", "type", "SRV")).error())
                .contains("type must be one of");
        Outcome failed = RecordingFetchHarness.create().status("cloudflare-dns", 503, "busy")
                .run("dnsLookup", Map.of("name", "example.com"));
        assertThat(number(failed.resultMap().get("status"))).isEqualTo(503);
    }

    @Test
    void whoisLookupFindsTheRegistryThroughTheBootstrapFile() {
        Outcome outcome = RecordingFetchHarness.create()
                .json("^https://data\\.iana\\.org/rdap/dns\\.json$", DNS_BOOTSTRAP)
                .json("^https://rdap\\.verisign\\.com/com/v1/domain/example\\.com$", """
                        {"handle":"2336799_DOMAIN_COM-VRSN","ldhName":"EXAMPLE.COM","status":["client delete prohibited"],
                        "events":[{"eventAction":"registration","eventDate":"1995-08-14T04:00:00Z"},
                        {"eventAction":"expiration","eventDate":"2027-08-13T04:00:00Z"},
                        {"eventAction":"last changed","eventDate":"2026-08-14T08:01:43Z"}],
                        "entities":[{"roles":["registrar"],"publicIds":[{"type":"IANA Registrar ID","identifier":"376"}],
                        "vcardArray":["vcard",[["version",{},"text","4.0"],["fn",{},"text","RESERVED-Internet Assigned Numbers Authority"]]]}],
                        "nameservers":[{"ldhName":"A.IANA-SERVERS.NET"},{"ldhName":"B.IANA-SERVERS.NET"}],
                        "secureDNS":{"delegationSigned":true}}
                        """)
                .run("whoisLookup", Map.of("query", "Example.com"));

        assertThat(outcome.ok()).as("%s", outcome.error()).isTrue();
        Map<String, Object> result = outcome.resultMap();
        assertThat(result).containsEntry("kind", "domain").containsEntry("expiresAt", "2027-08-13T04:00:00Z")
                .containsEntry("dnssec", true).containsEntry("rdapServer", "https://rdap.verisign.com/com/v1/");
        assertThat(map(result.get("registrar"))).containsEntry("ianaId", "376");
        assertThat(result.get("nameservers")).isEqualTo(List.of("a.iana-servers.net", "b.iana-servers.net"));
    }

    @Test
    void whoisLookupMatchesTheLongestIpv4AndIpv6Prefixes() {
        String ipv4Bootstrap = """
                {"services":[[["8.0.0.0/8"],["https://rdap.arin.net/registry/"]],
                [["8.8.0.0/16"],["http://rdap.specific.test/","https://rdap.specific.test/"]]]}
                """;
        Outcome ipv4 = RecordingFetchHarness.create()
                .json("^https://data\\.iana\\.org/rdap/ipv4\\.json$", ipv4Bootstrap)
                .json("^https://rdap\\.specific\\.test/ip/8\\.8\\.8\\.8$", """
                        {"handle":"NET-8-8-8-0-2","name":"GOGL","type":"DIRECT ALLOCATION","startAddress":"8.8.8.0",
                        "endAddress":"8.8.8.255","cidr0_cidrs":[{"v4prefix":"8.8.8.0","length":24}],
                        "entities":[{"handle":"GOGL","roles":["registrant"],"vcardArray":["vcard",[["fn",{},"text","Google LLC"]]]}]}
                        """)
                .run("whoisLookup", Map.of("query", "8.8.8.8"));
        assertThat(ipv4.ok()).as("%s", ipv4.error()).isTrue();
        assertThat(ipv4.resultMap()).containsEntry("kind", "ipv4").containsEntry("name", "GOGL");
        assertThat(ipv4.resultMap().get("cidrs")).isEqualTo(List.of("8.8.8.0/24"));
        assertThat(map(list(ipv4.resultMap().get("entities")).get(0))).containsEntry("name", "Google LLC");

        Outcome ipv6 = RecordingFetchHarness.create()
                .json("^https://data\\.iana\\.org/rdap/ipv6\\.json$",
                        "{\"services\":[[[\"2001:4800::/23\"],[\"https://rdap.arin.net/registry/\"]],[[\"2001:4000::/23\"],[\"https://rdap.db.ripe.net/\"]]]}")
                .json("^https://rdap\\.arin\\.net/registry/ip/2001:4860::8888$", "{\"handle\":\"NET6-2001-4860-1\",\"name\":\"GOOGLE-IPV6\"}")
                .run("whoisLookup", Map.of("query", "2001:4860::8888"));
        assertThat(ipv6.ok()).as("%s", ipv6.error()).isTrue();
        assertThat(ipv6.resultMap()).containsEntry("kind", "ipv6").containsEntry("name", "GOOGLE-IPV6");
    }

    @Test
    void whoisLookupHandlesAsnRangesUnknownTldsAndInvalidInput() {
        Outcome asn = RecordingFetchHarness.create()
                .json("^https://data\\.iana\\.org/rdap/asn\\.json$", "{\"services\":[[[\"1-1876\",\"15000-16000\"],[\"https://rdap.arin.net/registry/\"]]]}")
                .json("^https://rdap\\.arin\\.net/registry/autnum/15169$", "{\"handle\":\"AS15169\",\"name\":\"GOOGLE\",\"startAutnum\":15169,\"endAutnum\":15169}")
                .run("whoisLookup", Map.of("query", "AS15169"));
        assertThat(asn.ok()).as("%s", asn.error()).isTrue();
        assertThat(asn.resultMap()).containsEntry("kind", "asn").containsEntry("name", "GOOGLE");

        Outcome unknown = RecordingFetchHarness.create().json("^https://data\\.iana\\.org/rdap/dns\\.json$", DNS_BOOTSTRAP)
                .run("whoisLookup", Map.of("query", "example.zz"));
        assertThat(unknown.resultMap()).containsEntry("success", false);
        assertThat(number(unknown.resultMap().get("status"))).isEqualTo(404);

        assertThat(RecordingFetchHarness.create().run("whoisLookup", Map.of("query", "not a domain")).error())
                .contains("query must be a domain");
    }

    @Test
    void getArchivedSnapshotReturnsTheClosestCaptureOverHttps() {
        Outcome outcome = RecordingFetchHarness.create().json(
                        "^https://archive\\.org/wayback/available\\?url=example\\.com&timestamp=20060101$", """
                                {"url":"example.com","archived_snapshots":{"closest":{"status":"200","available":true,
                                "url":"http://web.archive.org/web/20060101213916/http://example.com:80/","timestamp":"20060101213916"}}}
                                """)
                .run("getArchivedSnapshot", Map.of("url", "example.com", "timestamp", "20060101"));

        assertThat(outcome.ok()).as("%s", outcome.error()).isTrue();
        Map<String, Object> snapshot = map(outcome.resultMap().get("snapshot"));
        assertThat(snapshot).containsEntry("url", "https://web.archive.org/web/20060101213916/http://example.com:80/")
                .containsEntry("capturedAt", "2006-01-01T21:39:16Z");

        Outcome none = RecordingFetchHarness.create().json("archive\\.org", "{\"url\":\"x.invalid\",\"archived_snapshots\":{}}")
                .run("getArchivedSnapshot", Map.of("url", "x.invalid"));
        assertThat(none.resultMap()).containsEntry("available", false);
        assertThat(RecordingFetchHarness.create().run("getArchivedSnapshot", Map.of("url", "example.com", "timestamp", "2006-01-01")).error())
                .contains("1-14 digits");
    }

    @Test
    void listSnapshotsBuildsTheCdxQueryAndMapsRows() {
        Outcome outcome = RecordingFetchHarness.create().json(
                        "^https://web\\.archive\\.org/cdx/search/cdx\\?url=example\\.com&output=json&fl=timestamp,original,mimetype,statuscode,length&matchType=exact&limit=10&from=2010&to=2012&collapse=timestamp:6&filter=statuscode:200$",
                        """
                                [["timestamp","original","mimetype","statuscode","length"],
                                ["20100102003410","http://example.com/","text/html","200","700"],
                                ["20100204134904","http://www.example.com/","warc/revisit","-","-"]]
                                """)
                .run("listSnapshots", Map.of("url", "example.com", "from", "2010", "to", "2012", "collapse", "month",
                        "statusCode", "200", "limit", 10L));

        assertThat(outcome.ok()).as("%s", outcome.error()).isTrue();
        assertThat(number(outcome.resultMap().get("count"))).isEqualTo(2);
        Map<String, Object> first = map(list(outcome.resultMap().get("snapshots")).get(0));
        assertThat(first).containsEntry("archiveUrl", "https://web.archive.org/web/20100102003410/http://example.com/")
                .containsEntry("statusCode", "200");
        assertThat(number(first.get("length"))).isEqualTo(700);
        assertThat(map(list(outcome.resultMap().get("snapshots")).get(1)).get("statusCode")).isNull();
    }

    @Test
    void listSnapshotsHandlesEmptyResultsAndValidatesInput() {
        Outcome empty = RecordingFetchHarness.create().text("web\\.archive\\.org", "", "application/json")
                .run("listSnapshots", Map.of("url", "nothing.example"));
        assertThat(empty.ok()).as("%s", empty.error()).isTrue();
        assertThat(number(empty.resultMap().get("count"))).isZero();

        assertThat(RecordingFetchHarness.create().run("listSnapshots", Map.of("url", "example.com", "matchType", "regex")).error())
                .contains("matchType must be one of");
        Outcome failed = RecordingFetchHarness.create().status("web\\.archive\\.org", 503, "down")
                .run("listSnapshots", Map.of("url", "example.com"));
        assertThat(failed.resultMap()).containsEntry("success", false);
    }

    @Test
    void scanSecurityHeadersGradesAWellConfiguredSite() {
        Outcome outcome = RecordingFetchHarness.create().respond("^https://secure\\.example/$", 200, "<html></html>", Map.of(
                        "Content-Type", "text/html",
                        "Content-Security-Policy", "default-src 'self'; frame-ancestors 'none'",
                        "Strict-Transport-Security", "max-age=63072000; includeSubDomains",
                        "X-Content-Type-Options", "nosniff",
                        "Referrer-Policy", "strict-origin-when-cross-origin",
                        "Permissions-Policy", "camera=()",
                        "Server", "nginx"), null)
                .run("scanSecurityHeaders", Map.of("url", "https://secure.example/"));

        assertThat(outcome.ok()).as("%s", outcome.error()).isTrue();
        Map<String, Object> result = outcome.resultMap();
        assertThat(number(result.get("score"))).isEqualTo(100);
        assertThat(result).containsEntry("grade", "A");
        assertThat(result.get("failed")).asList().isEmpty();
        assertThat(map(list(result.get("disclosure")).get(0))).containsEntry("header", "Server").containsEntry("value", "nginx");
    }

    @Test
    void scanSecurityHeadersPenalizesMissingAndWeakHeaders() {
        Outcome outcome = RecordingFetchHarness.create().respond("^http://plain\\.example/$", 200, "", Map.of(
                        "Content-Type", "text/html",
                        "Content-Security-Policy", "script-src 'self' 'unsafe-inline'",
                        "X-Frame-Options", "ALLOW-FROM https://x.test"), null)
                .run("scanSecurityHeaders", Map.of("url", "http://plain.example/"));

        assertThat(outcome.ok()).as("%s", outcome.error()).isTrue();
        Map<String, Object> result = outcome.resultMap();
        assertThat(result).containsEntry("https", false).containsEntry("grade", "F");
        assertThat(number(result.get("score"))).isEqualTo(30);
        assertThat(result.get("failed")).isEqualTo(List.of("Strict-Transport-Security", "X-Content-Type-Options",
                "frame-ancestors / X-Frame-Options", "Referrer-Policy"));
        assertThat(RecordingFetchHarness.create().run("scanSecurityHeaders", Map.of("url", "ftp://example.com")).error())
                .contains("http or https");
    }

    @Test
    void fetchAsMarkdownConvertsMainContentAndPages() {
        String html = """
                <html><head><title>Guide</title><script>var x=1;</script></head><body>
                <nav><a href="/home">Home</a></nav>
                <article><h1>Getting started</h1>
                <p>Read the <a href="/docs/intro">intro</a> and <strong>install</strong> the <code>cli</code>.</p>
                <ul><li>First<ul><li>Nested</li></ul></li><li>Second</li></ul>
                <ol><li>One</li><li>Two</li></ol>
                <pre>mvn test
                ./run.sh</pre>
                <table><tr><th>Name</th><th>Value</th></tr><tr><td>a|b</td><td>1</td></tr></table>
                <blockquote><p>Quoted</p></blockquote>
                <img src="logo.png" alt="Logo"></article>
                <footer>Footer text</footer></body></html>
                """;
        Outcome outcome = RecordingFetchHarness.create()
                .respond("^https://docs\\.example/guide/$", 200, html, Map.of("Content-Type", "text/html; charset=utf-8"), null)
                .run("fetchAsMarkdown", Map.of("url", "https://docs.example/guide/"));

        assertThat(outcome.ok()).as("%s", outcome.error()).isTrue();
        Map<String, Object> result = outcome.resultMap();
        assertThat(result).containsEntry("title", "Guide").containsEntry("truncated", false);
        assertThat(result.get("nextStartIndex")).isNull();
        assertThat((String) result.get("content")).isEqualTo(String.join("\n\n",
                "# Getting started",
                "Read the [intro](https://docs.example/docs/intro) and **install** the `cli`.",
                "- First\n  - Nested\n- Second",
                "1. One\n2. Two",
                "```\nmvn test\n./run.sh\n```",
                "| Name | Value |\n| --- | --- |\n| a\\|b | 1 |",
                "> Quoted",
                "![Logo](https://docs.example/guide/logo.png)"));

        Outcome paged = RecordingFetchHarness.create()
                .respond("docs\\.example", 200, html, Map.of("Content-Type", "text/html"), null)
                .run("fetchAsMarkdown", Map.of("url", "https://docs.example/guide/", "startIndex", 2L, "maxLength", 5L));
        assertThat(paged.resultMap()).containsEntry("content", "Getti").containsEntry("truncated", true);
        assertThat(number(paged.resultMap().get("nextStartIndex"))).isEqualTo(7);
    }

    @Test
    void fetchAsMarkdownReturnsTextAsIsAndRejectsBinaryAndBadInput() {
        Outcome text = RecordingFetchHarness.create().text("^https://example\\.com/notes\\.txt$", "plain notes", "text/plain")
                .run("fetchAsMarkdown", Map.of("url", "https://example.com/notes.txt"));
        assertThat(text.resultMap()).containsEntry("content", "plain notes");

        Outcome binary = RecordingFetchHarness.create().text("example\\.com", "%PDF-1.7", "application/pdf")
                .run("fetchAsMarkdown", Map.of("url", "https://example.com/a.pdf"));
        assertThat(binary.resultMap()).containsEntry("success", false);

        Outcome missing = RecordingFetchHarness.create().status("example\\.com", 404, "gone")
                .run("fetchAsMarkdown", Map.of("url", "https://example.com/gone"));
        assertThat(number(missing.resultMap().get("status"))).isEqualTo(404);

        assertThat(RecordingFetchHarness.create().run("fetchAsMarkdown", Map.of("url", "example.com")).error())
                .contains("http or https");
        assertThat(RecordingFetchHarness.create().text("example\\.com", "short", "text/plain")
                .run("fetchAsMarkdown", Map.of("url", "https://example.com/", "startIndex", 50L)).error())
                .contains("past the end");
    }

    @Test
    void readSitemapParsesUrlsetsAndDefaultsToTheRootSitemap() {
        Outcome outcome = RecordingFetchHarness.create().text("^https://example\\.com/sitemap\\.xml$", """
                        <?xml version="1.0" encoding="UTF-8"?>
                        <urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">
                          <url><loc>https://example.com/</loc><lastmod>2026-11-01</lastmod><priority>1.0</priority></url>
                          <url><loc>https://example.com/about</loc><changefreq>monthly</changefreq></url>
                        </urlset>
                        """, "application/xml")
                .run("readSitemap", Map.of("url", "https://example.com/", "limit", 1L));

        assertThat(outcome.ok()).as("%s", outcome.error()).isTrue();
        Map<String, Object> result = outcome.resultMap();
        assertThat(result).containsEntry("type", "urlset").containsEntry("truncated", true);
        assertThat(number(result.get("total"))).isEqualTo(2);
        Map<String, Object> entry = map(list(result.get("entries")).get(0));
        assertThat(entry).containsEntry("loc", "https://example.com/").containsEntry("lastmod", "2026-11-01");
        assertThat(((Number) entry.get("priority")).doubleValue()).isEqualTo(1.0);
    }

    @Test
    void readSitemapReadsIndexesAndRejectsOtherDocuments() {
        Outcome index = RecordingFetchHarness.create().text("^https://example\\.com/sitemap_index\\.xml$", """
                        <sitemapindex xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">
                        <sitemap><loc>https://example.com/sitemap-posts.xml</loc><lastmod>2026-10-01</lastmod></sitemap></sitemapindex>
                        """, "text/xml")
                .run("readSitemap", Map.of("url", "https://example.com/sitemap_index.xml"));
        assertThat(index.resultMap()).containsEntry("type", "sitemapindex");
        assertThat(map(list(index.resultMap().get("entries")).get(0))).containsEntry("loc", "https://example.com/sitemap-posts.xml");

        assertThat(RecordingFetchHarness.create().text("example\\.com", "<rss><channel/></rss>", "application/xml")
                .run("readSitemap", Map.of("url", "https://example.com/feed.xml")).error()).contains("not a sitemap");
        assertThat(RecordingFetchHarness.create().run("readSitemap", Map.of("url", "https://example.com/sitemap.xml.gz")).error())
                .contains("gzip");
        Outcome missing = RecordingFetchHarness.create().status("example\\.com", 404, "")
                .run("readSitemap", Map.of("url", "https://example.com/sitemap.xml"));
        assertThat(missing.resultMap()).containsEntry("success", false);
    }
}

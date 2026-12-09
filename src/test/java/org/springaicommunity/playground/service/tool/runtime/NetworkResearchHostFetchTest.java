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

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.SpringAiPlaygroundOptions.JsSandbox;
import org.springaicommunity.playground.SpringAiPlaygroundOptions.NetworkPolicy;
import org.springaicommunity.playground.service.tool.policy.EffectivePolicyResolver.EffectivePolicy;
import org.springaicommunity.playground.service.tool.runtime.JsToolExecutor.JsExecutionParams;
import org.springaicommunity.playground.service.tool.runtime.JsToolExecutor.JsExecutionResult;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

class NetworkResearchHostFetchTest {

    private static final JsToolExecutor EXECUTOR = new JsToolExecutor(30L,
            new JsSandbox(true, false, false, false, 5_000_000L, Set.of(), Set.of("java.lang.*", "java.util.*"), Map.of()),
            Path.of(System.getProperty("java.io.tmpdir")));
    private static final Map<String, String> RESPONSES = new LinkedHashMap<>();
    private static final List<String> REQUESTS = new CopyOnWriteArrayList<>();
    private static HttpServer server;
    private static String baseUrl;

    @BeforeAll
    static void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", NetworkResearchHostFetchTest::respond);
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterAll
    static void stopServer() {
        if (server != null) server.stop(0);
    }

    @BeforeEach
    void reset() {
        RESPONSES.clear();
        REQUESTS.clear();
    }

    @Test
    void searchScholarlyWorksRebuildsAbstractFromHostJson() {
        RESPONSES.put("/api.openalex.org/works", """
                {"meta":{"count":1},"results":[{"id":"W1","display_name":"Paper","authorships":[{"author":{"display_name":"Ada"}}],
                 "open_access":{"is_oa":false},"abstract_inverted_index":{"world":[1],"hello":[0,2]}}]}""");
        Map<?, ?> result = (Map<?, ?>) run("searchScholarlyWorks", Map.of("query", "hello"));

        Map<?, ?> work = (Map<?, ?>) ((List<?>) result.get("results")).getFirst();
        assertThat(work.get("abstract")).isEqualTo("hello world hello");
        assertThat(work.get("authors")).isEqualTo(List.of("Ada"));
    }

    @Test
    void getAuthorProfileSortsHostArrays() {
        RESPONSES.put("/api.openalex.org/authors/A5086198262", NetworkResearchToolsTest.OPENALEX_AUTHOR);
        Map<?, ?> profile = (Map<?, ?>) run("getAuthorProfile", Map.of("author", "A5086198262"));

        List<?> years = (List<?>) profile.get("recentYears");
        assertThat(years.stream().map(entry -> ((Map<?, ?>) entry).get("year")).toList()).isEqualTo(List.of(2026, 2025, 2024));
    }

    @Test
    void getPubMedAbstractParsesHostXml() {
        RESPONSES.put("/eutils.ncbi.nlm.nih.gov/entrez/eutils/efetch.fcgi", NetworkResearchToolsTest.PUBMED_ARTICLE);
        Map<?, ?> record = (Map<?, ?>) run("getPubMedAbstract", Map.of("pmid", "33283989"));

        assertThat((String) record.get("abstract")).startsWith("BACKGROUND: Editing BCL11A");
        assertThat(record.get("doi")).isEqualTo("10.1056/NEJMoa2031054");
    }

    @Test
    void searchClinicalTrialsDeduplicatesHostCountries() {
        RESPONSES.put("/clinicaltrials.gov/api/v2/studies", NetworkResearchToolsTest.TRIALS);
        Map<?, ?> result = (Map<?, ?>) run("searchClinicalTrials", Map.of("condition", "sickle cell"));

        Map<?, ?> study = (Map<?, ?>) ((List<?>) result.get("studies")).getFirst();
        assertThat(study.get("countries")).isEqualTo(List.of("United States"));
        assertThat(study.get("phases")).isEqualTo(List.of("NA"));
    }

    @Test
    void getDrugLabelReadsHostSections() {
        RESPONSES.put("/api.fda.gov/drug/label.json", NetworkResearchToolsTest.DRUG_LABEL);
        Map<?, ?> label = (Map<?, ?>) run("getDrugLabel", Map.of("drug", "ibuprofen"));

        assertThat(((Map<?, ?>) label.get("sections")).get("purpose")).isEqualTo("Purpose Pain reliever/fever reducer");
        assertThat(label.get("route")).isEqualTo(List.of("ORAL"));
    }

    @Test
    void queryWikidataGroupsHostBindingsAndIdentifiesItself() {
        RESPONSES.put("/query.wikidata.org/sparql", NetworkSearchToolsTest.WIKIDATA_ENTITY);
        Map<?, ?> entity = (Map<?, ?>) run("queryWikidata", Map.of("entityId", "Q42"));

        assertThat(entity.get("claimCount")).isEqualTo(2);
        assertThat(REQUESTS.getFirst()).contains("User-agent=spring-ai-playground");
    }

    @Test
    void defineWordWalksHostLanguageKeys() {
        RESPONSES.put("/en.wiktionary.org/api/rest_v1/page/definition/serendipity", NetworkSearchToolsTest.WIKTIONARY);
        Map<?, ?> result = (Map<?, ?>) run("defineWord", Map.of("word", "serendipity"));

        assertThat((List<?>) result.get("entries")).hasSize(2);
    }

    @Test
    void searchCommonsImagesSortsHostPages() {
        RESPONSES.put("/commons.wikimedia.org/w/api.php", NetworkSearchToolsTest.COMMONS);
        Map<?, ?> result = (Map<?, ?>) run("searchCommonsImages", Map.of("query", "bridge"));

        Map<?, ?> top = (Map<?, ?>) ((List<?>) result.get("results")).getFirst();
        assertThat(top.get("author")).isEqualTo("Daniel Schwen");
    }

    @Test
    void findWordsReadsHostArray() {
        RESPONSES.put("/api.datamuse.com/words", NetworkSearchToolsTest.DATAMUSE);
        List<?> words = (List<?>) run("findWords", Map.of("meansLike", "ear ringing"));

        assertThat(((Map<?, ?>) words.getFirst()).get("partsOfSpeech")).isEqualTo(List.of("noun"));
    }

    @Test
    void searchPubMedChainsHostCalls() {
        RESPONSES.put("/eutils.ncbi.nlm.nih.gov/entrez/eutils/esearch.fcgi", "{\"esearchresult\":{\"count\":\"1\",\"idlist\":[\"33283989\"]}}");
        RESPONSES.put("/eutils.ncbi.nlm.nih.gov/entrez/eutils/esummary.fcgi",
                "{\"result\":{\"uids\":[\"33283989\"],\"33283989\":{\"uid\":\"33283989\",\"title\":\"T\",\"authors\":[{\"name\":\"A B\"}],"
                        + "\"articleids\":[{\"idtype\":\"doi\",\"value\":\"10.1/x\"}]}}}");
        Map<?, ?> result = (Map<?, ?>) run("searchPubMed", Map.of("query", "crispr"));

        Map<?, ?> record = (Map<?, ?>) ((List<?>) result.get("results")).getFirst();
        assertThat(record.get("doi")).isEqualTo("10.1/x");
        assertThat(REQUESTS).hasSize(2);
    }

    private static Object run(String name, Map<String, Object> arguments) {
        Map<String, Object> spec = DefaultToolSpecFixtures.spec(name);
        String code = (String) spec.get("code");
        for (Object host : (List<?>) ((Map<?, ?>) spec.get("sandboxOverrides")).get("hostsAllow")) {
            code = code.replace("https://" + host, baseUrl + "/" + host);
        }
        LinkedHashSet<String> declaredNames = new LinkedHashSet<>();
        for (Object param : (List<?>) spec.get("params")) declaredNames.add((String) ((Map<?, ?>) param).get("name"));
        for (Object entry : (List<?>) spec.get("staticVariables")) {
            ((Map<?, ?>) entry).keySet().forEach(key -> declaredNames.add((String) key));
        }
        NetworkPolicy network = new NetworkPolicy("allowlist", Set.of("127.0.0.1"), Set.of());
        EffectivePolicy policy = new EffectivePolicy(Set.of("java.lang.*", "java.util.*"), Set.of(), true, false, false,
                false, false, 5_000_000L, 30L, true, network, null, null);
        JsExecutionResult result = EXECUTOR.execute(new JsExecutionParams(arguments, code, declaredNames), policy);
        assertThat(result.isOk()).as("%s", result.error()).isTrue();
        return result.result();
    }

    private static void respond(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        List<String> headers = new ArrayList<>();
        exchange.getRequestHeaders().forEach((key, values) -> headers.add(key + "=" + String.join(",", values)));
        REQUESTS.add(exchange.getRequestMethod() + " " + exchange.getRequestURI() + " " + headers + " " + requestBody);
        String body = RESPONSES.entrySet().stream()
                .filter(entry -> path.startsWith(entry.getKey()))
                .map(Map.Entry::getValue)
                .findFirst().orElse(null);
        byte[] bytes = (body == null ? "{\"error\":\"no canned response\"}" : body).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", body != null && body.startsWith("<") ? "text/xml" : "application/json");
        exchange.sendResponseHeaders(body == null ? 404 : 200, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}

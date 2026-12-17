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
import org.springaicommunity.playground.service.tool.runtime.DefaultToolSpecFixtures.FetchStub;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class NetworkSearchToolsTest extends FetchedToolResultTestSupport {

    static final String WIKTIONARY = """
            {"en":[{"partOfSpeech":"Noun","language":"English","definitions":[
              {"definition":"The <a rel=\\"mw:WikiLink\\" href=\\"/wiki/phenomenon\\">phenomenon</a> of finding &amp; keeping luck.",
               "examples":["<i>Pure</i> serendipity.","second","third"]},
              {"definition":"<span class=\\"usage-label-sense\\"></span>"}]}],
             "fr":[{"partOfSpeech":"Noun","language":"French","definitions":[{"definition":"serendipity"}]}]}
            """;

    static final String WIKIDATA_ENTITY = """
            {"head":{"vars":["itemLabel","itemDescription","prop","propLabel","value","valueLabel"]},"results":{"bindings":[
             {"itemLabel":{"type":"literal","value":"Douglas Adams"},"itemDescription":{"type":"literal","value":"British science fiction writer"},
              "prop":{"type":"uri","value":"http://www.wikidata.org/entity/P31"},"propLabel":{"type":"literal","value":"instance of"},
              "value":{"type":"uri","value":"http://www.wikidata.org/entity/Q5"},"valueLabel":{"type":"literal","value":"human"}},
             {"itemLabel":{"type":"literal","value":"Douglas Adams"},
              "prop":{"type":"uri","value":"http://www.wikidata.org/entity/P2048"},"propLabel":{"type":"literal","value":"height"},
              "value":{"type":"literal","value":"1.96"},"valueLabel":{"type":"literal","value":"1.96"}}]}}
            """;

    static final String WIKIDATA_ROWS = """
            {"head":{"vars":["item","itemLabel"]},"results":{"bindings":[
             {"item":{"type":"uri","value":"http://www.wikidata.org/entity/Q378619"},"itemLabel":{"type":"literal","value":"CC"}},
             {"item":{"type":"uri","value":"http://www.wikidata.org/entity/Q498787"}},
             {"item":{"type":"uri","value":"http://www.wikidata.org/entity/Q677525"},"itemLabel":{"type":"literal","value":"Orangey"}}]}}
            """;

    static final String PAGEVIEWS = """
            {"items":[{"project":"en.wikipedia","article":"Albert_Einstein","granularity":"daily","timestamp":"2026110100","views":8303},
                      {"project":"en.wikipedia","article":"Albert_Einstein","granularity":"daily","timestamp":"2026110200","views":9212},
                      {"project":"en.wikipedia","article":"Albert_Einstein","granularity":"daily","timestamp":"2026110300","views":8777}]}
            """;

    static final String COMMONS = """
            {"batchcomplete":true,"query":{"pages":[
             {"pageid":2,"title":"File:Second.jpg","index":2,"imageinfo":[{"mime":"image/jpeg","width":10,"height":10,
               "url":"https://upload.wikimedia.org/second.jpg","thumburl":"https://upload.wikimedia.org/thumb/second.jpg",
               "descriptionurl":"https://commons.wikimedia.org/wiki/File:Second.jpg","extmetadata":{}}]},
             {"pageid":3,"title":"File:Clip.webm","index":3,"imageinfo":[{"mime":"video/webm","url":"https://upload.wikimedia.org/clip.webm"}]},
             {"pageid":1,"title":"File:SF Golden Gate Bridge splash CA.jpg","index":1,"imageinfo":[{"mime":"image/jpeg","width":1606,"height":3024,
               "url":"https://upload.wikimedia.org/wikipedia/commons/d/de/SF_Golden_Gate_Bridge_splash_CA.jpg?utm_source=commons.wikimedia.org&utm_campaign=imageinfo",
               "thumburl":"https://thumb.wikimedia.org/wikipedia/commons/thumb/d/de/SF.jpg/960px-SF.jpg?utm_source=commons.wikimedia.org",
               "descriptionurl":"https://commons.wikimedia.org/wiki/File:SF_Golden_Gate_Bridge_splash_CA.jpg",
               "extmetadata":{"Artist":{"value":"<a href=\\"//commons.wikimedia.org/wiki/User:Dschwen\\">Daniel Schwen</a>"},
                 "Credit":{"value":"<span class=\\"int-own-work\\">Own work</span>"},"LicenseShortName":{"value":"CC BY-SA 2.5"},
                 "LicenseUrl":{"value":"https://creativecommons.org/licenses/by-sa/2.5"},"AttributionRequired":{"value":"true"},
                 "ImageDescription":{"value":"The Golden Gate Bridge as seen from Fort Point."}}}]}]}}
            """;

    static final String OPEN_LIBRARY_SEARCH = """
            {"numFound":1106,"docs":[{"key":"/works/OL27448W","title":"The Lord of the Rings","author_name":["J.R.R. Tolkien"],
              "first_publish_year":1954,"edition_count":253,"isbn":["9780618129027","8445073753","9780061917813","5040081766"],
              "cover_i":14625765,"language":["eng","spa"],"subject":["Fiction","Middle Earth"],"number_of_pages_median":1193}]}
            """;

    static final String OPEN_LIBRARY_BOOK = """
            {"ISBN:9780140328721":{"url":"http://openlibrary.org/books/OL7353617M/Fantastic_Mr._Fox","key":"/books/OL7353617M",
              "title":"Fantastic Mr. Fox","authors":[{"url":"http://openlibrary.org/authors/OL34184A/Roald_Dahl","name":"Roald Dahl"}],
              "number_of_pages":96,"identifiers":{"isbn_10":["0140328726"],"isbn_13":["9780140328721"]},
              "publishers":[{"name":"Puffin"}],"publish_date":"October 1, 1988","subjects":[{"name":"Animals"},{"name":"Foxes"}],
              "cover":{"medium":"https://covers.openlibrary.org/b/id/8739161-M.jpg"}}}
            """;

    static final String GDELT = """
            {"articles": [ { "url": "https://example.org/climate", "url_mobile": "", "title": "Climate talks resume",
              "seendate": "20261114T210000Z", "socialimage": "https://example.org/climate.jpg", "domain": "example.org",
              "language": "English", "sourcecountry": "United Kingdom" } ] }
            """;

    static final String DATAMUSE = """
            [{"word":"tinnitus","score":10141200,"tags":["syn","n","results_type:primary_external"],"numSyllables":3,
              "defs":["n\\t(pathology) The experience of auditory sensations without an external stimulus. "]},
             {"word":"acouasm","score":10018400,"tags":["n"],"numSyllables":3}]
            """;

    static final String BRAVE = """
            {"query":{"original":"spring ai mcp","more_results_available":true},"web":{"results":[
              {"title":"<strong>Spring AI</strong> MCP","url":"https://docs.spring.io/spring-ai/reference/api/mcp/mcp-overview.html",
               "description":"Model Context Protocol support in <strong>Spring AI</strong> &amp; Boot.","age":"2 days ago"}]}}
            """;

    static final String TAVILY = """
            {"query":"spring ai mcp","answer":"Spring AI supports MCP clients and servers.","results":[
              {"title":"MCP Overview","url":"https://docs.spring.io/spring-ai/reference/api/mcp/mcp-overview.html",
               "content":"Spring AI MCP extends the MCP Java SDK.","score":0.91,"published_date":null}],
             "images":[],"response_time":1.67}
            """;

    @Test
    void defineWordFiltersLanguageAndStripsMarkup() {
        Map<?, ?> result = ok(DefaultToolSpecFixtures.runWithFetch("defineWord", args("word", "serendipity", "language", "EN"),
                FetchStub.create().json("^https://en\\.wiktionary\\.org/api/rest_v1/page/definition/serendipity$", WIKTIONARY)));

        List<?> entries = (List<?>) result.get("entries");
        assertThat(entries).hasSize(1);
        Map<?, ?> entry = (Map<?, ?>) entries.getFirst();
        assertThat(entry.get("partOfSpeech")).isEqualTo("Noun");
        Map<?, ?> sense = first(entry.get("definitions"));
        assertThat(sense.get("definition")).isEqualTo("The phenomenon of finding & keeping luck.");
        assertThat(sense.get("examples")).isEqualTo(List.of("Pure serendipity.", "second"));
        assertThat((List<?>) entry.get("definitions")).hasSize(1);
        assertThat(result.get("source")).isEqualTo("https://en.wiktionary.org/wiki/serendipity");
    }

    @Test
    void defineWordEncodesNonLatinWordsAndHandlesMissingEntries() {
        Map<?, ?> missing = ok(DefaultToolSpecFixtures.runWithFetch("defineWord", args("word", "사랑"),
                FetchStub.create().status("^https://en\\.wiktionary\\.org/api/rest_v1/page/definition/%EC%82%AC%EB%9E%91$", 404,
                        "{\"status\":404}")));
        assertThat(missing).isEqualTo(Map.of("found", false, "word", "사랑"));

        Map<?, ?> failure = ok(DefaultToolSpecFixtures.runWithFetch("defineWord", args("word", "word"),
                FetchStub.create().status("wiktionary", 503, "down")));
        assertThat(failure.get("status")).isEqualTo(503);

        fails(DefaultToolSpecFixtures.runWithFetch("defineWord", args("word", "word", "language", "english"),
                FetchStub.create()), "language must be a code");
    }

    @Test
    void queryWikidataEntityModeGroupsClaimsWithLabels() {
        Map<?, ?> entity = ok(DefaultToolSpecFixtures.runWithFetch("queryWikidata", args("entityId", "q42"),
                FetchStub.create().json("^https://query\\.wikidata\\.org/sparql\\?query=SELECT.*BIND\\(wd%3AQ42%20AS.*%22en%2Cmul%22.*LIMIT%201500$",
                        WIKIDATA_ENTITY)));

        assertThat(entity.get("label")).isEqualTo("Douglas Adams");
        assertThat(entity.get("description")).isEqualTo("British science fiction writer");
        assertThat(entity.get("url")).isEqualTo("https://www.wikidata.org/wiki/Q42");
        assertThat(entity.get("claims")).isEqualTo(List.of(
                Map.of("property", "P31", "label", "instance of", "values", List.of("human (Q5)")),
                Map.of("property", "P2048", "label", "height", "values", List.of("1.96"))));
    }

    @Test
    void queryWikidataReportsUnknownEntity() {
        String unknown = "{\"head\":{\"vars\":[\"itemLabel\"]},\"results\":{\"bindings\":[{\"itemLabel\":{\"type\":\"literal\",\"value\":\"Q999999999\"}}]}}";
        Map<?, ?> missing = ok(DefaultToolSpecFixtures.runWithFetch("queryWikidata", args("entityId", "Q999999999"),
                FetchStub.create().json("query\\.wikidata\\.org/sparql", unknown)));
        assertThat(missing).isEqualTo(Map.of("found", false, "entityId", "Q999999999"));
    }

    @Test
    void queryWikidataSparqlModeFlattensAndTruncatesRows() {
        Map<?, ?> table = ok(DefaultToolSpecFixtures.runWithFetch("queryWikidata",
                args("sparql", "SELECT ?item ?itemLabel WHERE { ?item wdt:P31 wd:Q146 }", "maxRows", 2L),
                FetchStub.create().json("^https://query\\.wikidata\\.org/sparql\\?query=SELECT%20%3Fitem%20%3FitemLabel%20WHERE", WIKIDATA_ROWS)));

        assertThat(table.get("columns")).isEqualTo(List.of("item", "itemLabel"));
        assertThat(table.get("rowCount")).isEqualTo(3);
        assertThat(table.get("truncated")).isEqualTo(true);
        List<?> rows = (List<?>) table.get("rows");
        assertThat(rows).hasSize(2);
        assertThat(((Map<?, ?>) rows.get(1)).get("itemLabel")).isNull();
    }

    @Test
    void queryWikidataRequiresExactlyOneModeAndReportsQueryErrors() {
        fails(DefaultToolSpecFixtures.runWithFetch("queryWikidata", args(), FetchStub.create()), "provide exactly one of");
        fails(DefaultToolSpecFixtures.runWithFetch("queryWikidata", args("entityId", "Q1", "sparql", "ASK {}"), FetchStub.create()),
                "provide exactly one of");
        fails(DefaultToolSpecFixtures.runWithFetch("queryWikidata", args("entityId", "Douglas Adams"), FetchStub.create()),
                "entityId must look like Q42");

        Map<?, ?> failure = ok(DefaultToolSpecFixtures.runWithFetch("queryWikidata", args("sparql", "SELEC broken"),
                FetchStub.create().status("query\\.wikidata\\.org", 400, "MalformedQueryException: Encountered \"SELEC\"")));
        assertThat(failure.get("status")).isEqualTo(400);
        assertThat((String) failure.get("message")).contains("MalformedQueryException");
    }

    @Test
    void getWikipediaPageviewsReturnsChartReadySeries() {
        Map<?, ?> series = ok(DefaultToolSpecFixtures.runWithFetch("getWikipediaPageviews",
                args("article", "Albert Einstein", "startDate", "2026-11-01", "endDate", "2026-11-03"),
                FetchStub.create().json("^https://wikimedia\\.org/api/rest_v1/metrics/pageviews/per-article/en\\.wikipedia/all-access/user/"
                        + "Albert_Einstein/daily/20261101/20261103$", PAGEVIEWS)));

        assertThat(series.get("labels")).isEqualTo(List.of("2026-11-01", "2026-11-02", "2026-11-03"));
        assertThat(series.get("views")).isEqualTo(List.of(8303, 9212, 8777));
        assertThat(series.get("total")).isEqualTo(26292);
        assertThat(series.get("average")).isEqualTo(8764);
        assertThat(series.get("peak")).isEqualTo(Map.of("label", "2026-11-02", "views", 9212));
    }

    @Test
    void getWikipediaPageviewsDerivesStartFromDaysAndHandlesMissingData() {
        Map<?, ?> missing = ok(DefaultToolSpecFixtures.runWithFetch("getWikipediaPageviews",
                args("article", "Nope", "lang", "ko", "days", 7L, "endDate", "2026-11-14"),
                FetchStub.create().status("/ko\\.wikipedia/all-access/user/Nope/daily/20261108/20261114$", 404, "{}")));
        assertThat(missing.get("found")).isEqualTo(false);
        assertThat(missing.get("startDate")).isEqualTo("2026-11-08");

        Map<?, ?> failure = ok(DefaultToolSpecFixtures.runWithFetch("getWikipediaPageviews",
                args("article", "Albert Einstein", "granularity", "monthly", "startDate", "2026-11-01", "endDate", "2026-11-14"),
                FetchStub.create().status("/monthly/20261101/20261114$", 400, "{\"detail\":\"no full months between dates\"}")));
        assertThat((String) failure.get("message")).contains("no full months");

        fails(DefaultToolSpecFixtures.runWithFetch("getWikipediaPageviews",
                args("article", "X", "startDate", "2026-11-05", "endDate", "2026-11-01"), FetchStub.create()),
                "startDate must not be after endDate");
        fails(DefaultToolSpecFixtures.runWithFetch("getWikipediaPageviews", args("article", "X", "granularity", "weekly"),
                FetchStub.create()), "granularity must be daily or monthly");
    }

    @Test
    void searchCommonsImagesOrdersByRankDropsNonImagesAndCleansCredit() {
        Map<?, ?> result = ok(DefaultToolSpecFixtures.runWithFetch("searchCommonsImages",
                args("query", "golden gate bridge", "maxResults", 3L),
                FetchStub.create().json("^https://commons\\.wikimedia\\.org/w/api\\.php\\?action=query&format=json&formatversion=2"
                        + "&generator=search&gsrsearch=golden\\+gate\\+bridge&gsrnamespace=6&gsrlimit=3&prop=imageinfo"
                        + "&iiprop=url%7Csize%7Cmime%7Cextmetadata&iiurlwidth=640&iiextmetadatafilter=LicenseShortName%7C.*$", COMMONS)));

        List<?> images = (List<?>) result.get("results");
        assertThat(images).hasSize(2);
        Map<?, ?> top = (Map<?, ?>) images.getFirst();
        assertThat(top.get("title")).isEqualTo("File:SF Golden Gate Bridge splash CA.jpg");
        assertThat(top.get("imageUrl")).isEqualTo("https://upload.wikimedia.org/wikipedia/commons/d/de/SF_Golden_Gate_Bridge_splash_CA.jpg");
        assertThat(top.get("thumbnailUrl")).isEqualTo("https://thumb.wikimedia.org/wikipedia/commons/thumb/d/de/SF.jpg/960px-SF.jpg");
        assertThat(top.get("license")).isEqualTo("CC BY-SA 2.5");
        assertThat(top.get("author")).isEqualTo("Daniel Schwen");
        assertThat(top.get("credit")).isEqualTo("Own work");
        assertThat(top.get("attributionRequired")).isEqualTo(true);
        assertThat(((Map<?, ?>) images.get(1)).get("license")).isNull();
    }

    @Test
    void searchCommonsImagesHandlesEmptyResultsAndErrors() {
        Map<?, ?> empty = ok(DefaultToolSpecFixtures.runWithFetch("searchCommonsImages", args("query", "zzqqxx"),
                FetchStub.create().json("commons", "{\"batchcomplete\":true}")));
        assertThat(empty.get("results")).isEqualTo(List.of());

        Map<?, ?> failure = ok(DefaultToolSpecFixtures.runWithFetch("searchCommonsImages", args("query", "bridge"),
                FetchStub.create().status("commons", 429, "too many")));
        assertThat(failure.get("status")).isEqualTo(429);

        fails(DefaultToolSpecFixtures.runWithFetch("searchCommonsImages", args("query", "bridge", "thumbWidth", 50L),
                FetchStub.create()), "thumbWidth must be an integer between 120 and 1920");
    }

    @Test
    void searchBooksMapsWorksWithCoverUrls() {
        Map<?, ?> result = ok(DefaultToolSpecFixtures.runWithFetch("searchBooks",
                args("query", "the lord of the rings", "author", "Tolkien", "language", "eng", "maxResults", 1L),
                FetchStub.create().json("^https://openlibrary\\.org/search\\.json\\?q=the\\+lord\\+of\\+the\\+rings&author=Tolkien"
                        + "&language=eng&limit=1&fields=key%2Ctitle%2C[^&]+$", OPEN_LIBRARY_SEARCH)));

        assertThat(result.get("total")).isEqualTo(1106);
        Map<?, ?> book = first(result.get("results"));
        assertThat(book.get("authors")).isEqualTo(List.of("J.R.R. Tolkien"));
        assertThat(book.get("isbns")).isEqualTo(List.of("9780618129027", "8445073753", "9780061917813"));
        assertThat(book.get("coverUrl")).isEqualTo("https://covers.openlibrary.org/b/id/14625765-M.jpg");
        assertThat(book.get("url")).isEqualTo("https://openlibrary.org/works/OL27448W");
    }

    @Test
    void searchBooksValidatesInputAndReportsErrors() {
        fails(DefaultToolSpecFixtures.runWithFetch("searchBooks", args(), FetchStub.create()), "query or author is required");
        fails(DefaultToolSpecFixtures.runWithFetch("searchBooks", args("query", "x", "language", "en"), FetchStub.create()),
                "language must be a 3-letter MARC code");

        Map<?, ?> failure = ok(DefaultToolSpecFixtures.runWithFetch("searchBooks", args("author", "Tolkien"),
                FetchStub.create().status("openlibrary", 503, "busy")));
        assertThat(failure.get("status")).isEqualTo(503);
    }

    @Test
    void getBookByIsbnAcceptsHyphenatedIsbnAndUpgradesUrls() {
        Map<?, ?> book = ok(DefaultToolSpecFixtures.runWithFetch("getBookByIsbn", args("isbn", "978-0-14-032872-1"),
                FetchStub.create().json("^https://openlibrary\\.org/api/books\\?format=json&jscmd=data&bibkeys=ISBN%3A9780140328721$",
                        OPEN_LIBRARY_BOOK)));

        assertThat(book.get("title")).isEqualTo("Fantastic Mr. Fox");
        assertThat(book.get("authors")).isEqualTo(List.of("Roald Dahl"));
        assertThat(book.get("publishers")).isEqualTo(List.of("Puffin"));
        assertThat(book.get("isbn10")).isEqualTo(List.of("0140328726"));
        assertThat(book.get("url")).isEqualTo("https://openlibrary.org/books/OL7353617M/Fantastic_Mr._Fox");
        assertThat(book.get("coverUrl")).isEqualTo("https://covers.openlibrary.org/b/id/8739161-M.jpg");
    }

    @Test
    void getBookByIsbnValidatesCheckDigitAndHandlesUnknownIsbn() {
        Map<?, ?> missing = ok(DefaultToolSpecFixtures.runWithFetch("getBookByIsbn", args("isbn", "0-14-032872-6"),
                FetchStub.create().json("bibkeys=ISBN%3A0140328726$", "{}")));
        assertThat(missing).isEqualTo(Map.of("found", false, "isbn", "0140328726"));

        Map<?, ?> failure = ok(DefaultToolSpecFixtures.runWithFetch("getBookByIsbn", args("isbn", "9780140328721"),
                FetchStub.create().status("openlibrary", 500, "oops")));
        assertThat(failure.get("status")).isEqualTo(500);

        fails(DefaultToolSpecFixtures.runWithFetch("getBookByIsbn", args("isbn", "9999999999999"), FetchStub.create()),
                "check digit mismatch");
    }

    @Test
    void findWordsCombinesConstraintsAndParsesDefinitions() {
        List<?> words = (List<?>) DefaultToolSpecFixtures.runWithFetch("findWords",
                args("meansLike", "ringing in the ears", "topics", "medicine", "maxResults", 2L, "includeDefinitions", true),
                FetchStub.create().json("^https://api\\.datamuse\\.com/words\\?ml=ringing\\+in\\+the\\+ears&topics=medicine&max=2&md=dps$",
                        DATAMUSE)).result();

        assertThat(words).hasSize(2);
        Map<?, ?> top = (Map<?, ?>) words.getFirst();
        assertThat(top.get("word")).isEqualTo("tinnitus");
        assertThat(top.get("partsOfSpeech")).isEqualTo(List.of("noun"));
        assertThat(top.get("syllables")).isEqualTo(3);
        assertThat(top.get("definitions")).isEqualTo(List.of("(pathology) The experience of auditory sensations without an external stimulus."));
        assertThat(((Map<?, ?>) words.get(1)).get("definitions")).isEqualTo(List.of());
    }

    @Test
    void findWordsRequiresAConstraintAndReportsErrors() {
        fails(DefaultToolSpecFixtures.runWithFetch("findWords", args("topics", "music"), FetchStub.create()),
                "provide at least one of meansLike");

        Map<?, ?> failure = ok(DefaultToolSpecFixtures.runWithFetch("findWords", args("rhymesWith", "forgetful"),
                FetchStub.create().status("^https://api\\.datamuse\\.com/words\\?rel_rhy=forgetful&max=10&md=ps$", 401, "API key required")));
        assertThat(failure.get("status")).isEqualTo(401);
    }

}

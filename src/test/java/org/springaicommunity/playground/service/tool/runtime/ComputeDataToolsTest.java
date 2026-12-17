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

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ComputeDataToolsTest extends ToolJsonResultTestSupport {

    private static final List<Map<String, Object>> SALES = List.of(
            Map.of("region", "Seoul", "product", "A", "amount", 120),
            Map.of("region", "Seoul", "product", "B", "amount", 80),
            Map.of("region", "Busan", "product", "A", "amount", 50),
            Map.of("region", "Seoul", "product", "A", "amount", 30));

    private static final String BOOKS = "{\"store\":{\"books\":["
            + "{\"title\":\"Spring in Action\",\"price\":45,\"tags\":[\"java\"]},"
            + "{\"title\":\"자바의 정석\",\"price\":30},"
            + "{\"title\":\"x/y~z\",\"price\":10,\"isbn\":\"1\"}],"
            + "\"bike\":{\"price\":200}}}";

    @Test
    void aggregateRowsPivotsTestValues() {
        assertThat(json(runTestValues("aggregateRows"))).isEqualTo(
                "{\"columns\":[\"region\",\"A\",\"B\"],\"rowCount\":4,\"groupCount\":2,"
                        + "\"rows\":[{\"region\":\"Busan\",\"A\":50,\"B\":0},{\"region\":\"Seoul\",\"A\":150,\"B\":80}]}");
    }

    @Test
    void aggregateRowsComputesEveryOpWithAliasesSortAndLimit() {
        Object result = runOk("aggregateRows", Map.of("rows", SALES, "groupBy", List.of("region"),
                "aggregations", List.of("sum:amount:total", "count", "avg:amount",
                        Map.of("op", "max", "field", "product"), "distinctCount:product", "min:amount"),
                "sortBy", "total", "sortOrder", "desc", "limit", 1L));
        assertThat(json(result)).isEqualTo(
                "{\"columns\":[\"region\",\"total\",\"count\",\"avg_amount\",\"max_product\",\"distinctCount_product\","
                        + "\"min_amount\"],\"rowCount\":4,\"groupCount\":2,\"rows\":[{\"region\":\"Seoul\",\"total\":230,"
                        + "\"count\":3,\"avg_amount\":76.6666666666667,\"max_product\":\"B\",\"distinctCount_product\":2,"
                        + "\"min_amount\":30}]}");
    }

    @Test
    void aggregateRowsAcceptsJsonTextAndNumericStrings() {
        Object result = runOk("aggregateRows", Map.of(
                "rows", "[{\"v\":\"0.1\"},{\"v\":0.2},{\"v\":\"\"},{\"v\":null}]",
                "aggregations", "sum:v, count:v, count"));
        assertThat(json(result)).isEqualTo(
                "{\"columns\":[\"sum_v\",\"count_v\",\"count\"],\"rowCount\":4,\"groupCount\":1,"
                        + "\"rows\":[{\"sum_v\":0.3,\"count_v\":2,\"count\":4}]}");
    }

    @Test
    void aggregateRowsRejectsBadInput() {
        assertThat(runError("aggregateRows", Map.of("rows", List.of(Map.of("a", "x")), "aggregations", List.of("sum:a"))))
                .contains("sum on 'a' found a non-numeric value: \"x\"");
        assertThat(runError("aggregateRows", Map.of("rows", List.of(1, 2)))).contains("rows[0] is not an object");
        assertThat(runError("aggregateRows", Map.of("rows", SALES, "aggregations", List.of("median:amount"))))
                .contains("unknown aggregation op 'median'");
        assertThat(runError("aggregateRows", Map.of("rows", SALES, "sortBy", "nope")))
                .contains("sortBy 'nope' is not a result column: count");
        assertThat(runError("aggregateRows", Map.of("rows", "[{", "groupBy", List.of("a"))))
                .contains("rows is not valid JSON");
    }

    @Test
    void queryJsonFiltersWithJsonPath() {
        assertThat(json(runTestValues("queryJson"))).isEqualTo(
                "{\"syntax\":\"jsonpath\",\"count\":1,\"paths\":[\"$.store.books[1].title\"],\"values\":[\"자바의 정석\"]}");
    }

    @Test
    void queryJsonSupportsTheDocumentedSubset() {
        assertThat(query("$..price")).isEqualTo(
                "{\"syntax\":\"jsonpath\",\"count\":4,\"paths\":[\"$.store.books[0].price\",\"$.store.books[1].price\","
                        + "\"$.store.books[2].price\",\"$.store.bike.price\"],\"values\":[45,30,10,200]}");
        assertThat(values("$.store.books[-1].title")).isEqualTo("[\"x/y~z\"]");
        assertThat(values("$.store.books[0,2].price")).isEqualTo("[45,10]");
        assertThat(values("$.store.books[*].tags[0]")).isEqualTo("[\"java\"]");
        assertThat(values("$['store']['bike'].price")).isEqualTo("[200]");
        assertThat(values("$.store.books[?(@.isbn)].title")).isEqualTo("[\"x/y~z\"]");
        assertThat(values("$.store.books[?(!@.isbn && @.price >= 30)].price")).isEqualTo("[45,30]");
        assertThat(values("$.store.books[?(@.title == '자바의 정석' || @.price > 40)].price")).isEqualTo("[45,30]");
        assertThat(values("$.store.books[?(@.tags[0] == \"java\")].title")).isEqualTo("[\"Spring in Action\"]");
        assertThat(json(((Map<?, ?>) runOk("queryJson", Map.of("json", "{\"a b\":{\"c\":1}}", "path", "$.*.c")))
                .get("paths"))).isEqualTo("[\"$['a b'].c\"]");
    }

    @Test
    void queryJsonResolvesJsonPointers() {
        assertThat(query("/store/books/2/title")).isEqualTo(
                "{\"syntax\":\"pointer\",\"count\":1,\"paths\":[\"/store/books/2/title\"],\"values\":[\"x/y~z\"]}");
        assertThat(query("/store/books/9")).isEqualTo("{\"syntax\":\"pointer\",\"count\":0,\"paths\":[],\"values\":[]}");
        assertThat(values("/a~1b/~0c", "{\"a/b\":{\"~c\":true}}")).isEqualTo("[true]");
    }

    @Test
    void queryJsonRejectsBadInput() {
        assertThat(runError("queryJson", Map.of("json", BOOKS, "path", "$.store.books[")))
                .contains("invalid JSONPath at position 13: missing ']'");
        assertThat(runError("queryJson", Map.of("json", BOOKS, "path", "store")))
                .contains("path must be a JSON Pointer");
        assertThat(runError("queryJson", Map.of("json", BOOKS, "path", "$.store.books[?(@.price ~ 3)]")))
                .contains("unsupported filter condition: @.price ~ 3");
        assertThat(runError("queryJson", Map.of("json", "{oops}", "path", "$")))
                .contains("json is not valid JSON");
    }

    @Test
    void formatJsonPrettyPrintsWithSortedKeys() {
        assertThat(json(runTestValues("formatJson"))).isEqualTo(
                "{\"valid\":true,\"output\":\"{\\n  \\\"a\\\": [\\n    1,\\n    2,\\n    {\\n      \\\"c\\\": null\\n    }\\n"
                        + "  ],\\n  \\\"b\\\": 1\\n}\"}");
    }

    @Test
    void formatJsonMinifiesWithoutTouchingNumbersOrEscapes() {
        Map<?, ?> result = (Map<?, ?>) runOk("formatJson", Map.of("json",
                "{ \"n\" : 12345678901234567890 , \"s\" : \"\\u00e9\", \"e\": [ ], \"o\": { } }", "mode", "minify"));
        assertThat(result.get("output")).isEqualTo("{\"n\":12345678901234567890,\"s\":\"\\u00e9\",\"e\":[],\"o\":{}}");
    }

    @Test
    void formatJsonReportsLineAndColumnOfSyntaxErrors() {
        assertThat(json(runOk("formatJson", Map.of("json", "{\n  \"a\": [1, 2,]\n}")))).isEqualTo(
                "{\"valid\":false,\"error\":\"trailing comma in array\",\"line\":2,\"column\":14,\"position\":15}");
        assertThat(syntaxError("{\"a\" 1}")).isEqualTo("expected ':' after property name@1:6");
        assertThat(syntaxError("[1, 01]")).isEqualTo("invalid number@1:6");
        assertThat(syntaxError("{\"a\":\"open")).isEqualTo("unterminated string@1:6");
        assertThat(syntaxError("{\"a\":\"\\q\"}")).isEqualTo("invalid escape sequence in string@1:7");
        assertThat(syntaxError("{'a':1}")).isEqualTo("expected a double-quoted property name@1:2");
        assertThat(syntaxError("[1,2")).isEqualTo("unexpected end of input@1:5");
        assertThat(syntaxError("{\"a\":1} x")).isEqualTo("unexpected data after the JSON value@1:9");
    }

    @Test
    void formatJsonRejectsBadOptions() {
        assertThat(runError("formatJson", Map.of("json", "{}", "indent", 0L)))
                .contains("indent must be an integer from 1 to 8");
        assertThat(runError("formatJson", Map.of("json", "{}", "mode", "compact")))
                .contains("mode must be pretty or minify");
    }

    @Test
    void diffJsonListsAddedRemovedAndChangedPaths() {
        assertThat(json(runTestValues("diffJson"))).isEqualTo(
                "{\"equal\":false,\"summary\":{\"added\":1,\"removed\":1,\"changed\":1},\"truncated\":false,\"changes\":["
                        + "{\"op\":\"changed\",\"path\":\"/version\",\"oldValue\":\"1.0.0\",\"newValue\":\"1.1.0\"},"
                        + "{\"op\":\"removed\",\"path\":\"/tags/1\",\"oldValue\":\"tools\"},"
                        + "{\"op\":\"added\",\"path\":\"/license\",\"newValue\":\"Apache-2.0\"}]}");
    }

    @Test
    void diffJsonEscapesPointersAndTruncates() {
        Object result = runOk("diffJson", Map.of("left", "{\"a/b\":{\"x\":1},\"t\":[1]}",
                "right", "{\"a/b\":[1],\"t\":[1,2,3]}", "maxChanges", 2L));
        assertThat(json(result)).isEqualTo(
                "{\"equal\":false,\"summary\":{\"added\":2,\"removed\":0,\"changed\":1},\"truncated\":true,\"changes\":["
                        + "{\"op\":\"changed\",\"path\":\"/a~1b\",\"oldValue\":{\"x\":1},\"newValue\":[1]},"
                        + "{\"op\":\"added\",\"path\":\"/t/1\",\"newValue\":2}]}");
        assertThat(json(runOk("diffJson", Map.of("left", "[1,{\"a\":null}]", "right", "[1,{\"a\":null}]"))))
                .isEqualTo("{\"equal\":true,\"summary\":{\"added\":0,\"removed\":0,\"changed\":0},\"truncated\":false,"
                        + "\"changes\":[]}");
    }

    @Test
    void diffJsonRejectsInvalidJson() {
        assertThat(runError("diffJson", Map.of("left", "{", "right", "1"))).contains("left is not valid JSON");
        assertThat(runError("diffJson", Map.of("left", "1"))).contains("right required");
        assertThat(runError("diffJson", Map.of("left", "1", "right", "1", "maxChanges", 0L)))
                .contains("maxChanges must be an integer from 1 to 10000");
    }

    @Test
    void convertDataFormatTurnsCsvIntoYaml() {
        assertThat(json(runTestValues("convertDataFormat"))).isEqualTo(
                "{\"from\":\"csv\",\"to\":\"yaml\",\"output\":\"- name: alice\\n  score: 87\\n- name: bob\\n  score: 93\"}");
    }

    @Test
    void convertDataFormatInfersCsvTypesConservatively() {
        assertThat(convert("name,score,zip,ok,note\nalice,87,007,true,\"a, b\"\nbob,93.5,10001,false,", "csv", "json"))
                .isEqualTo("""
                        [
                          {
                            "name": "alice",
                            "score": 87,
                            "zip": "007",
                            "ok": true,
                            "note": "a, b"
                          },
                          {
                            "name": "bob",
                            "score": 93.5,
                            "zip": 10001,
                            "ok": false,
                            "note": ""
                          }
                        ]""");
        Map<?, ?> raw = (Map<?, ?>) runOk("convertDataFormat", Map.of("input", "a;b\n1;2", "from", "csv", "to", "json",
                "csvDelimiter", ";", "csvHeader", false, "inferTypes", false, "indent", 1L));
        assertThat(raw.get("output")).isEqualTo("[\n [\n  \"a\",\n  \"b\"\n ],\n [\n  \"1\",\n  \"2\"\n ]\n]");
    }

    @Test
    void convertDataFormatReadsNullAndKeepsWordsThatNameObjectMembers() {
        assertThat(convert("name,note\nnull,constructor\ntoString,null", "csv", "json")).isEqualTo("""
                [
                  {
                    "name": null,
                    "note": "constructor"
                  },
                  {
                    "name": "toString",
                    "note": null
                  }
                ]""");
    }

    @Test
    void convertDataFormatReadsTabSeparatedInput() {
        String expected = """
                [
                  {
                    "id": 1,
                    "name": "alice"
                  }
                ]""";
        assertThat(convert("id\tname\n1\talice", "csv", "json")).isEqualTo(expected);
        Map<?, ?> named = (Map<?, ?>) runOk("convertDataFormat", Map.of("input", "id\tname\n1\talice", "from", "csv",
                "to", "json", "csvDelimiter", "tab"));
        assertThat(named.get("output")).isEqualTo(expected);
    }

    @Test
    void convertDataFormatWritesYamlWithQuotingAndNesting() {
        String input = "{\"service\":{\"name\":\"saip\",\"port\":8282,\"tags\":[\"ai\",\"tools\"],\"empty\":[],"
                + "\"meta\":{\"yes\":\"yes\",\"num\":\"1.0\",\"colon\":\"a: b\",\"multi\":\"x\\ny\",\"nil\":null,"
                + "\"date\":\"2024-01-02\"}},\"list\":[{\"a\":1,\"b\":[1,[2,3]]},[]]}";
        String yaml = """
                service:
                  name: saip
                  port: 8282
                  tags:
                    - ai
                    - tools
                  empty: []
                  meta:
                    "yes": "yes"
                    num: "1.0"
                    colon: "a: b"
                    multi: "x\\ny"
                    nil: null
                    date: "2024-01-02"
                list:
                  - a: 1
                    b:
                      - 1
                      - - 2
                        - 3
                  - []""";
        assertThat(convert(input, "json", "yaml")).isEqualTo(yaml);
        assertThat(convert(yaml, "yaml", "json")).isEqualTo(convert(input, "json", "json"));
    }

    @Test
    void convertDataFormatMapsXmlBothWays() {
        String xml = "<catalog version=\"2\"><book id=\"1\"><title>Spring &amp; AI</title><price>45</price></book>"
                + "<book id=\"2\"><title>자바</title><price>30</price></book><note>hello<b>x</b></note></catalog>";
        String json = convert(xml, "xml", "json");
        assertThat(json).isEqualTo("{\n  \"catalog\": {\n    \"@version\": 2,\n    \"book\": [\n      {\n        \"@id\": 1,\n"
                + "        \"title\": \"Spring & AI\",\n        \"price\": 45\n      },\n      {\n        \"@id\": 2,\n"
                + "        \"title\": \"자바\",\n        \"price\": 30\n      }\n    ],\n    \"note\": {\n"
                + "      \"b\": \"x\",\n      \"#text\": \"hello\"\n    }\n  }\n}");
        assertThat(convert(json, "json", "xml")).isEqualTo("""
                <?xml version="1.0" encoding="UTF-8"?>
                <catalog version="2">
                  <book id="1">
                    <title>Spring &amp; AI</title>
                    <price>45</price>
                  </book>
                  <book id="2">
                    <title>자바</title>
                    <price>30</price>
                  </book>
                  <note>
                    hello
                    <b>x</b>
                  </note>
                </catalog>""");
        assertThat(convert("[1,null]", "json", "xml", "nums")).isEqualTo(
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<nums>\n  <item>1</item>\n  <item/>\n</nums>");
        assertThat(convert("{\"1bad name\":\"v\",\"b\":1}", "json", "xml")).isEqualTo(
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<root>\n  <_1bad_name>v</_1bad_name>\n  <b>1</b>\n</root>");
    }

    @Test
    void convertDataFormatWritesCsvFromObjectsAndXmlRecords() {
        assertThat(convert("[{\"a\":1,\"b\":\"x\"},{\"a\":2,\"c\":{\"d\":1}}]", "json", "csv"))
                .isEqualTo("a,b,c\n1,x,\n2,,\"{\"\"d\"\":1}\"");
        assertThat(convert("<catalog version=\"2\"><book id=\"1\"><title>Spring</title><price>45</price></book>"
                + "<book id=\"2\"><title>Java, 2nd</title><price>30</price></book></catalog>", "xml", "csv"))
                .isEqualTo("@id,title,price\n1,Spring,45\n2,\"Java, 2nd\",30");
    }

    @Test
    void convertDataFormatRejectsBadInput() {
        assertThat(convertError("{\"a\":", "json", "yaml")).contains("input is not valid JSON");
        assertThat(convertError("<a><b>", "xml", "json")).contains("safety.parser.xml");
        assertThat(convertError("a: [1", "yaml", "json")).contains("safety.parser.yaml");
        assertThat(convertError("42", "json", "csv")).contains("CSV output needs an array of objects or an array of arrays");
        assertThat(convertError("1", "toml", "csv")).contains("from and to must each be json, yaml, csv or xml");
        assertThat(runError("convertDataFormat", Map.of("input", "[1]", "from", "json", "to", "xml", "rootName", "1x")))
                .contains("rootName must be a valid XML element name");
    }

    private static String query(String path) {
        return json(runOk("queryJson", Map.of("json", BOOKS, "path", path)));
    }

    private static String values(String path) {
        return values(path, BOOKS);
    }

    private static String values(String path, String document) {
        return json(((Map<?, ?>) runOk("queryJson", Map.of("json", document, "path", path))).get("values"));
    }

    private static String syntaxError(String text) {
        Map<?, ?> result = (Map<?, ?>) runOk("formatJson", Map.of("json", text));
        assertThat(result.get("valid")).isEqualTo(false);
        return result.get("error") + "@" + result.get("line") + ":" + result.get("column");
    }

    private static String convert(String input, String from, String to) {
        return (String) ((Map<?, ?>) runOk("convertDataFormat", Map.of("input", input, "from", from, "to", to))).get("output");
    }

    private static String convert(String input, String from, String to, String rootName) {
        return (String) ((Map<?, ?>) runOk("convertDataFormat",
                Map.of("input", input, "from", from, "to", to, "rootName", rootName))).get("output");
    }

    private static String convertError(String input, String from, String to) {
        return runError("convertDataFormat", Map.of("input", input, "from", from, "to", to));
    }
}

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
import org.junit.jupiter.api.io.TempDir;
import org.springaicommunity.playground.SpringAiPlaygroundOptions.JsSandbox;
import org.springaicommunity.playground.service.tool.policy.EffectivePolicyResolver.EffectivePolicy;
import org.springaicommunity.playground.service.tool.runtime.JsToolExecutor.JsExecutionParams;
import org.springaicommunity.playground.service.tool.runtime.JsToolExecutor.JsExecutionResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class FileToolsTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final JsToolExecutor PRODUCTION_EXECUTOR = new JsToolExecutor(30L,
            new JsSandbox(true, true, false, false, 500_000L, Set.of(), Set.of("java.lang.*", "java.util.*"),
                    Map.of()),
            Path.of(System.getProperty("java.io.tmpdir")));

    private static final String NOTEBOOK = """
            {
             "cells": [
              {"cell_type": "markdown", "id": "intro", "metadata": {}, "source": ["# Sales\\n", "Quarterly numbers"]},
              {"cell_type": "code", "execution_count": 3, "id": "load", "metadata": {"tags": ["setup"]},
               "outputs": [
                {"name": "stdout", "output_type": "stream", "text": ["loaded 120 rows\\n", "done\\n"]},
                {"data": {"image/png": "iVBORw0KGgo=", "text/plain": ["<Figure size 640x480>"]},
                 "execution_count": 3, "metadata": {}, "output_type": "execute_result"}
               ],
               "source": "import pandas as pd\\ndf = pd.read_csv('sales.csv')"},
              {"cell_type": "code", "execution_count": 4, "id": "fail", "metadata": {},
               "outputs": [{"ename": "KeyError", "evalue": "'region'", "output_type": "error", "traceback": []}],
               "source": ["df['region']"]}
             ],
             "metadata": {"kernelspec": {"language": "python", "name": "python3"}},
             "nbformat": 4,
             "nbformat_minor": 5
            }
            """;

    @TempDir
    Path workspace;

    @Test
    void readMultipleFilesReportsEachFileSeparately() throws IOException {
        write("a.txt", "alpha\n");
        write("docs/b.md", "# Bee\n");

        Object result = ok("readMultipleFiles", Map.of("paths", List.of("a.txt", "docs/b.md", "missing.txt")));

        Map<?, ?> missing = (Map<?, ?>) ((List<?>) ((Map<?, ?>) result).get("files")).get(2);
        assertThat(missing.get("ok")).isEqualTo(false);
        assertThat((String) missing.get("error")).contains("missing.txt");
        assertJson(withoutError(result, 2), """
                {"files": [
                  {"path": "a.txt", "ok": true, "content": "alpha\\n"},
                  {"path": "docs/b.md", "ok": true, "content": "# Bee\\n"},
                  {"path": "missing.txt", "ok": false}
                ], "succeeded": 2, "failed": 1}
                """);
    }

    @Test
    void readMultipleFilesTruncatesAndRejectsEscapesPerFile() throws IOException {
        write("long.txt", "abcdefghij");
        Path outside = workspace.getParent().resolve("outside-" + System.nanoTime() + ".txt");
        Files.writeString(outside, "secret");
        try {
            Map<?, ?> result = (Map<?, ?>) ok("readMultipleFiles",
                    Map.of("paths", List.of("long.txt", "../" + outside.getFileName()), "maxCharsPerFile", 4L));
            List<?> files = (List<?>) result.get("files");
            assertJson(files.get(0), """
                    {"path": "long.txt", "ok": true, "content": "abcd", "truncated": true, "totalChars": 10}
                    """);
            assertThat(((Map<?, ?>) files.get(1)).get("ok")).isEqualTo(false);
            assertThat((String) ((Map<?, ?>) files.get(1)).get("error")).contains("path escapes base");
        } finally {
            Files.deleteIfExists(outside);
        }
    }

    @Test
    void readMultipleFilesRequiresPaths() {
        assertThat(error("readMultipleFiles", Map.of("paths", List.of())))
                .contains("paths must be a non-empty array");
    }

    @Test
    void directoryTreeNestsSortedEntriesUpToTheDepthLimit() throws IOException {
        write("b.txt", "12345");
        write("a.txt", "1");
        write(".hidden", "x");
        write("docs/guide.md", "guide");
        write("docs/deep/inner.txt", "inner");

        assertJson(ok("directoryTree", Map.of("dir", ".", "maxDepth", 2L)), """
                {"path": ".", "maxDepth": 2, "entries": 5, "truncated": false, "tree": {
                  "name": ".", "type": "directory", "children": [
                    {"name": "docs", "type": "directory", "children": [
                      {"name": "deep", "type": "directory", "truncated": true},
                      {"name": "guide.md", "type": "file", "size": 5}
                    ]},
                    {"name": "a.txt", "type": "file", "size": 1},
                    {"name": "b.txt", "type": "file", "size": 5}
                  ]}}
                """);
    }

    @Test
    void directoryTreeStopsAtMaxEntriesAndShowsHiddenOnRequest() throws IOException {
        write(".env", "x");
        write("a.txt", "1");
        write("b.txt", "2");

        Map<?, ?> result = (Map<?, ?>) ok("directoryTree", Map.of("includeHidden", true, "maxEntries", 2L));
        assertThat(result.get("truncated")).isEqualTo(true);
        assertJson(((Map<?, ?>) result.get("tree")).get("children"), """
                [{"name": ".env", "type": "file", "size": 1}, {"name": "a.txt", "type": "file", "size": 1}]
                """);
    }

    @Test
    void aLinkThatCannotBeReadDoesNotFailTheWholeListing() throws IOException {
        write("a.txt", "1");
        write("docs/guide.md", "guide");
        Files.createSymbolicLink(workspace.resolve("docs/leaving"), workspace.getParent());
        Files.createSymbolicLink(workspace.resolve("broken"), workspace.resolve("missing.txt"));

        assertJson(ok("directoryTree", Map.of("dir", ".")), """
                {"path": ".", "maxDepth": 3, "entries": 5, "truncated": false, "tree": {
                  "name": ".", "type": "directory", "children": [
                    {"name": "docs", "type": "directory", "children": [
                      {"name": "guide.md", "type": "file", "size": 5},
                      {"name": "leaving", "type": "unreadable"}
                    ]},
                    {"name": "a.txt", "type": "file", "size": 1},
                    {"name": "broken", "type": "unreadable"}
                  ]}}
                """);

        Map<?, ?> listing = (Map<?, ?>) ok("listDirWithSizes", Map.of());
        assertThat(((Number) listing.get("totalFiles")).intValue()).isEqualTo(1);
        assertThat(((Number) listing.get("totalDirectories")).intValue()).isEqualTo(1);
        assertThat(((List<?>) listing.get("entries")).stream().map(entry -> String.valueOf(((Map<?, ?>) entry).get("type"))))
                .containsExactly("file", "unreadable", "directory");
    }

    @Test
    void directoryTreeRejectsFilesAndEscapes() throws IOException {
        write("a.txt", "1");
        assertThat(error("directoryTree", Map.of("dir", "a.txt"))).contains("not a directory: a.txt");
        assertThat(error("directoryTree", Map.of("dir", "../"))).contains("path escapes base");
        assertThat(error("directoryTree", Map.of("maxDepth", 11L))).contains("maxDepth must be an integer from 1 to 10");
    }

    @Test
    void listDirWithSizesSortsBySizeAndModifiedTime() throws IOException {
        write("small.txt", "1");
        write("large.txt", "1234567890");
        write("sub/inner.txt", "x");
        touch("small.txt", "2026-01-03T00:00:00Z");
        touch("large.txt", "2026-01-01T00:00:00Z");
        touch("sub", "2026-01-02T00:00:00Z");

        assertJson(ok("listDirWithSizes", Map.of("sortBy", "size")), """
                {"path": ".", "sortBy": "size", "entries": [
                  {"name": "large.txt", "type": "file", "size": 10, "modified": "2026-01-01T00:00:00.000Z"},
                  {"name": "small.txt", "type": "file", "size": 1, "modified": "2026-01-03T00:00:00.000Z"},
                  {"name": "sub", "type": "directory", "size": 0, "modified": "2026-01-02T00:00:00.000Z"}
                ], "totalFiles": 2, "totalDirectories": 1, "totalSize": 11}
                """);
        Map<?, ?> byTime = (Map<?, ?>) ok("listDirWithSizes", Map.of("sortBy", "mtime", "reverse", true));
        assertThat(names(byTime.get("entries"))).containsExactly("large.txt", "sub", "small.txt");
    }

    @Test
    void listDirWithSizesRejectsUnknownSortAndMissingDirectory() {
        assertThat(error("listDirWithSizes", Map.of("sortBy", "owner"))).contains("sortBy must be 'name', 'size' or 'mtime'");
        assertThat(error("listDirWithSizes", Map.of("dir", "nowhere"))).contains("directory not found: nowhere");
    }

    @Test
    void readNotebookSummarizesCellsAndOutputs() throws IOException {
        write("analysis.ipynb", NOTEBOOK);

        assertJson(ok("readNotebook", Map.of("path", "analysis.ipynb", "maxOutputChars", 10L)), """
                {"path": "analysis.ipynb", "nbformat": "4.5", "language": "python", "cellCount": 3, "cells": [
                  {"index": 0, "type": "markdown", "source": "# Sales\\nQuarterly numbers", "id": "intro"},
                  {"index": 1, "type": "code", "source": "import pandas as pd\\ndf = pd.read_csv('sales.csv')", "id": "load",
                   "executionCount": 3, "outputs": [
                     {"outputType": "stream", "name": "stdout", "text": "loaded 120", "truncated": true},
                     {"outputType": "execute_result", "mimeTypes": ["image/png", "text/plain"], "executionCount": 3,
                      "text": "<Figure si", "truncated": true}
                   ]},
                  {"index": 2, "type": "code", "source": "df['region']", "id": "fail", "executionCount": 4,
                   "outputs": [{"outputType": "error", "ename": "KeyError", "evalue": "'region'"}]}
                ]}
                """);
    }

    @Test
    void readNotebookRejectsNonNotebooks() throws IOException {
        write("broken.ipynb", "{not json");
        write("plain.json", "{\"a\": 1}");
        assertThat(error("readNotebook", Map.of("path", "broken.ipynb"))).contains("not a readable .ipynb notebook");
        assertThat(error("readNotebook", Map.of("path", "plain.json"))).contains("no cells array");
    }

    @Test
    void profileCsvFileInfersTypesAndCounts() throws IOException {
        write("people.csv", """
                id,name,score,active,joined,note
                1,alice,87.5,true,2026-01-05,
                2,bob,93,false,2026-02-10,NA
                3,carol,72,TRUE,2025-12-31,ok
                4,alice,,false,2026-03-01,null
                """);

        assertJson(ok("profileCsvFile", Map.of("path", "people.csv", "sampleRows", 1L)), """
                {"path": "people.csv", "rowCount": 4, "rowsProfiled": 4, "columnCount": 6, "raggedRows": 0,
                 "columns": [
                   {"name": "id", "type": "integer", "emptyCount": 0, "nullCount": 0, "distinctCount": 4, "min": 1, "max": 4},
                   {"name": "name", "type": "string", "emptyCount": 0, "nullCount": 0, "distinctCount": 3},
                   {"name": "score", "type": "number", "emptyCount": 1, "nullCount": 0, "distinctCount": 3, "min": 72, "max": 93},
                   {"name": "active", "type": "boolean", "emptyCount": 0, "nullCount": 0, "distinctCount": 3},
                   {"name": "joined", "type": "date", "emptyCount": 0, "nullCount": 0, "distinctCount": 4,
                    "min": "2025-12-31", "max": "2026-03-01"},
                   {"name": "note", "type": "string", "emptyCount": 1, "nullCount": 2, "distinctCount": 1}
                 ],
                 "sampleRows": [{"id": "1", "name": "alice", "score": "87.5", "active": "true", "joined": "2026-01-05", "note": ""}]}
                """);
    }

    @Test
    void profileCsvFileReadsTabSeparatedFiles() throws IOException {
        write("people.tsv", "id\tname\n1\talice\n2\tbob\n");

        for (Map<String, Object> arguments : List.of(Map.<String, Object>of("path", "people.tsv"),
                Map.<String, Object>of("path", "people.tsv", "delimiter", "tab"),
                Map.<String, Object>of("path", "people.tsv", "delimiter", "\t"))) {
            Map<?, ?> result = (Map<?, ?>) ok("profileCsvFile", arguments);
            assertThat(((Number) result.get("columnCount")).intValue()).as("%s", arguments).isEqualTo(2);
        }
    }

    @Test
    void profileCsvFileLimitsRowsAndValidatesOptions() throws IOException {
        write("rows.csv", "a;b\n1;x\n2\n3;z\n");
        Map<?, ?> result = (Map<?, ?>) ok("profileCsvFile",
                Map.of("path", "rows.csv", "delimiter", ";", "maxRows", 2L, "sampleRows", 0L));
        assertThat(result.get("rowCount")).isEqualTo(3);
        assertThat(result.get("rowsProfiled")).isEqualTo(2);
        assertThat(result.get("raggedRows")).isEqualTo(1);
        assertThat(error("profileCsvFile", Map.of("path", "rows.csv", "delimiter", ";;")))
                .contains("delimiter must be a single character");
        assertThat(error("profileCsvFile", Map.of("path", "../rows.csv"))).contains("path escapes base");
    }

    @Test
    void queryJsonFileResolvesDottedPathsAndPointers() throws IOException {
        write("data.json", """
                {"project": {"name": "Playground", "owners": [{"name": "alice"}, {"name": "bob"}]},
                 "a/b": {"c~d": 42}, "dotted.key": true}
                """);

        assertJson(ok("queryJsonFile", Map.of("path", "data.json", "query", "project.owners[1].name")), """
                {"path": "data.json", "query": "project.owners[1].name", "style": "path", "found": true,
                 "type": "string", "value": "bob"}
                """);
        assertJson(ok("queryJsonFile", Map.of("path", "data.json", "query", "/a~1b/c~0d")), """
                {"path": "data.json", "query": "/a~1b/c~0d", "style": "pointer", "found": true, "type": "number", "value": 42}
                """);
        assertThat(((Map<?, ?>) ok("queryJsonFile", Map.of("path", "data.json", "query", "$['dotted.key']")))
                .get("value")).isEqualTo(true);
        assertJson(ok("queryJsonFile", Map.of("path", "data.json", "query", "project.owners[5].name")), """
                {"path": "data.json", "query": "project.owners[5].name", "style": "path", "found": false,
                 "missingSegment": "5", "resolvedSegments": ["project", "owners"], "parentType": "array"}
                """);
    }

    @Test
    void queryJsonFileSummarizesLargeValues() throws IOException {
        String items = IntStream.range(0, 50).mapToObj(index -> "{\"id\": " + index + "}")
                .collect(Collectors.joining(","));
        write("big.json", "{\"items\": [" + items + "]}");

        Map<?, ?> result = (Map<?, ?>) ok("queryJsonFile", Map.of("path", "big.json", "query", "items", "maxChars", 100L));
        assertThat(result.get("truncated")).isEqualTo(true);
        assertThat(result.get("length")).isEqualTo(50);
        assertThat(result.containsKey("value")).isFalse();
        assertThat((String) result.get("preview")).hasSize(100).startsWith("[{\"id\":0}");
    }

    @Test
    void queryJsonFileRejectsBadInput() throws IOException {
        write("bad.json", "{oops");
        write("good.json", "{}");
        assertThat(error("queryJsonFile", Map.of("path", "bad.json"))).contains("not readable as JSON");
        assertThat(error("queryJsonFile", Map.of("path", "good.json", "query", "a[x]"))).contains("invalid path expression");
    }

    @Test
    void diffFilesReturnsNumberedEditScript() throws IOException {
        write("before.txt", "alpha\nbeta\ngamma\ndelta\n");
        write("after.txt", "alpha\nbeta 2\ngamma\ndelta\nepsilon\n");

        assertJson(ok("diffFiles", Map.of("left", "before.txt", "right", "after.txt")), """
                {"left": "before.txt", "right": "after.txt", "identical": false, "added": 2, "removed": 1, "diff": [
                  {"op": "=", "line": "alpha", "leftLine": 1, "rightLine": 1},
                  {"op": "-", "line": "beta", "leftLine": 2},
                  {"op": "+", "line": "beta 2", "rightLine": 2},
                  {"op": "=", "line": "gamma", "leftLine": 3, "rightLine": 3},
                  {"op": "=", "line": "delta", "leftLine": 4, "rightLine": 4},
                  {"op": "+", "line": "epsilon", "rightLine": 5}
                ]}
                """);
        Map<?, ?> changes = (Map<?, ?>) ok("diffFiles", Map.of("left", "before.txt", "right", "after.txt", "changesOnly", true));
        assertThat((List<?>) changes.get("diff")).hasSize(3);
        Map<?, ?> same = (Map<?, ?>) ok("diffFiles", Map.of("left", "before.txt", "right", "before.txt"));
        assertThat(same.get("identical")).isEqualTo(true);
    }

    @Test
    void diffFilesHandlesInterleavedChangesWithinTheStatementBudget() throws IOException {
        List<String> left = new ArrayList<>();
        List<String> right = new ArrayList<>();
        for (int i = 0; i < 3000; i++) {
            left.add("line " + i);
            right.add(i % 100 == 0 ? "changed " + i : "line " + i);
        }
        write("left.txt", String.join("\n", left) + "\n");
        write("right.txt", String.join("\n", right) + "\n");

        JsExecutionResult result = runWithProductionLimits("diffFiles",
                Map.of("left", "left.txt", "right", "right.txt", "changesOnly", true));
        assertThat(result.isOk()).as("%s", result.error()).isTrue();
        Map<?, ?> diff = (Map<?, ?>) result.result();
        assertThat(diff.get("added")).isEqualTo(30);
        assertThat(diff.get("removed")).isEqualTo(30);
    }

    @Test
    void diffFilesRejectsLargeRewritesAndRendersCards() throws IOException {
        write("one.txt", IntStream.range(0, 200).mapToObj(index -> "a" + index).collect(Collectors.joining("\n")));
        write("two.txt", IntStream.range(0, 200).mapToObj(index -> "b" + index).collect(Collectors.joining("\n")));
        JsExecutionResult rewrite = runWithProductionLimits("diffFiles", Map.of("left", "one.txt", "right", "two.txt"));
        assertThat(rewrite.isOk()).isFalse();
        assertThat(rewrite.error()).contains("differ in more than 300 lines");

        write("l.txt", "x\n");
        write("r.txt", "y\n");
        Object card = ok("diffFiles", Map.of("left", "l.txt", "right", "r.txt", "mode", "card", "title", "Config"));
        assertThat(card).isEqualTo("Diff shown below.\n\n```saip-action\n"
                + "{\"type\":\"diff\",\"left\":\"x\\n\",\"right\":\"y\\n\",\"leftLabel\":\"l.txt\",\"rightLabel\":\"r.txt\","
                + "\"title\":\"Config\"}\n```");
        assertThat(error("diffFiles", Map.of("left", "l.txt", "right", "r.txt", "mode", "html")))
                .contains("mode must be 'lines' or 'card'");
    }

    @Test
    void outlineMarkdownFileBuildsHeadingTreeWithSectionRanges() throws IOException {
        write("guide.md", """
                ---
                title: Guide
                ---
                # Guide
                Intro
                ## Install
                ```bash
                # not a heading
                ```
                ### macOS
                Setup
                =====
                ## Usage ##
                Text
                """);

        assertJson(ok("outlineMarkdownFile", Map.of("path", "guide.md")), """
                {"path": "guide.md", "totalLines": 14, "headingCount": 5, "tree": [
                  {"level": 1, "text": "Guide", "line": 4, "endLine": 10, "children": [
                    {"level": 2, "text": "Install", "line": 6, "endLine": 10, "children": [
                      {"level": 3, "text": "macOS", "line": 10, "endLine": 10, "children": []}
                    ]}
                  ]},
                  {"level": 1, "text": "Setup", "line": 11, "endLine": 14, "children": [
                    {"level": 2, "text": "Usage", "line": 13, "endLine": 14, "children": []}
                  ]}
                ]}
                """);
        Map<?, ?> shallow = (Map<?, ?>) ok("outlineMarkdownFile", Map.of("path", "guide.md", "maxLevel", 1L));
        assertThat(shallow.get("headingCount")).isEqualTo(2);
        assertThat(error("outlineMarkdownFile", Map.of("path", "guide.md", "maxLevel", 0L)))
                .contains("maxLevel must be an integer from 1 to 6");
    }

    @Test
    void insertTextAtLineInsertsAtBeginningMiddleAndEnd() throws IOException {
        write("list.md", "one\nthree\n");

        assertJson(withoutPath(ok("insertTextAtLine", Map.of("path", "list.md", "line", 1L, "text", "two\n"))), """
                {"ok": true, "insertedAfterLine": 1, "linesInserted": 1, "totalLines": 3}
                """);
        ok("insertTextAtLine", Map.of("path", "list.md", "line", 0L, "text", "zero"));
        ok("insertTextAtLine", Map.of("path", "list.md", "line", 4L, "text", "four\nfive"));
        assertThat(read("list.md")).isEqualTo("zero\none\ntwo\nthree\nfour\nfive\n");
    }

    @Test
    void insertTextAtLineKeepsCrlfAndRejectsOutOfRange() throws IOException {
        write("win.txt", "a\r\nb\r\n");
        ok("insertTextAtLine", Map.of("path", "win.txt", "line", 2L, "text", "c"));
        assertThat(read("win.txt")).isEqualTo("a\r\nb\r\nc\r\n");

        assertThat(error("insertTextAtLine", Map.of("path", "win.txt", "line", 9L, "text", "x")))
                .contains("line 9 is out of range: the file has 3 lines");
        assertThat(read("win.txt")).isEqualTo("a\r\nb\r\nc\r\n");
        assertThat(error("insertTextAtLine", Map.of("path", "nope.txt", "line", 0L, "text", "x")))
                .contains("file not found: nope.txt");
    }

    @Test
    void insertTextAtLineRefusesWritesOutsideTheWorkspace() throws IOException {
        Path outside = workspace.getParent().resolve("outside-" + System.nanoTime() + ".txt");
        Files.writeString(outside, "keep\n");
        try {
            assertThat(error("insertTextAtLine", Map.of("path", "../" + outside.getFileName(), "line", 0L, "text", "x")))
                    .containsAnyOf("path escapes base", "writes are confined to the workspace", "file not found");
            assertThat(Files.readString(outside)).isEqualTo("keep\n");
        } finally {
            Files.deleteIfExists(outside);
        }
    }

    @Test
    void multiEditTextFileAppliesEditsInOrder() throws IOException {
        write("config.yml", "name: demo\nport: 80\nhost: a\nhost: a\n");

        Object result = ok("multiEditTextFile", Map.of("path", "config.yml", "edits", List.of(
                Map.of("oldString", "port: 80", "newString", "port: 8080"),
                Map.of("oldString", "port: 8080", "newString", "port: 9090"),
                Map.of("oldString", "host: a", "newString", "host: b", "replaceAll", true))));

        assertJson(withoutPath(result), "{\"ok\": true, \"edits\": 3, \"replacements\": 4}");
        assertThat(read("config.yml")).isEqualTo("name: demo\nport: 9090\nhost: b\nhost: b\n");
    }

    @Test
    void multiEditTextFileWritesNothingWhenAnyEditFails() throws IOException {
        write("config.yml", "name: demo\nhost: a\nhost: a\n");

        assertThat(error("multiEditTextFile", Map.of("path", "config.yml", "edits", List.of(
                Map.of("oldString", "name: demo", "newString", "name: live"),
                Map.of("oldString", "missing", "newString", "x")))))
                .contains("edit 2 of 2: oldString not found");
        assertThat(error("multiEditTextFile", Map.of("path", "config.yml", "edits", List.of(
                Map.of("oldString", "host: a", "newString", "host: b")))))
                .contains("edit 1 of 1: oldString matches 2 times");
        assertThat(error("multiEditTextFile", Map.of("path", "config.yml", "edits", List.of(
                Map.of("oldString", "host", "newString", "host")))))
                .contains("oldString and newString are identical");
        assertThat(read("config.yml")).isEqualTo("name: demo\nhost: a\nhost: a\n");
        assertThat(error("multiEditTextFile", Map.of("path", "../config.yml", "edits", List.of(
                Map.of("oldString", "a", "newString", "b"))))).containsAnyOf("path escapes base", "file not found");
    }

    @Test
    void applyPatchAppliesV4aUpdatesAndAdds() throws IOException {
        write("src/app.py", """
                import os

                def greet(name):
                    return "hi " + name

                def main():
                    print(greet("x"))
                """);

        Object result = ok("applyPatch", Map.of("patch", """
                *** Begin Patch
                *** Update File: src/app.py
                @@ def greet(name):
                -    return "hi " + name
                +    return f"hello {name}"
                @@ def main():
                -    print(greet("x"))
                +    print(greet("world"))
                *** Add File: src/util/__init__.py
                +VERSION = "1.0"
                *** End Patch
                """));

        assertJson(result, """
                {"ok": true, "format": "v4a", "dryRun": false, "files": [
                  {"path": "src/app.py", "action": "update", "hunks": 2, "added": 2, "removed": 2},
                  {"path": "src/util/__init__.py", "action": "add", "hunks": 0, "added": 1, "removed": 0}
                ]}
                """);
        assertThat(read("src/app.py")).isEqualTo("""
                import os

                def greet(name):
                    return f"hello {name}"

                def main():
                    print(greet("world"))
                """);
        assertThat(read("src/util/__init__.py")).isEqualTo("VERSION = \"1.0\"\n");
    }

    @Test
    void applyPatchIsAllOrNothingAcrossFiles() throws IOException {
        write("a.txt", "one\ntwo\n");
        write("b.txt", "three\nfour\n");

        String failure = error("applyPatch", Map.of("patch", """
                *** Begin Patch
                *** Update File: a.txt
                -one
                +ONE
                *** Add File: c.txt
                +new
                *** Update File: b.txt
                @@
                -five
                +FIVE
                *** End Patch
                """));

        assertThat(failure).contains("b.txt: hunk 1 does not match the file");
        assertThat(read("a.txt")).isEqualTo("one\ntwo\n");
        assertThat(read("b.txt")).isEqualTo("three\nfour\n");
        assertThat(workspace.resolve("c.txt")).doesNotExist();
    }

    @Test
    void applyPatchRestoresWrittenFilesWhenALaterWriteFails() throws IOException {
        write("a.txt", "one\n");
        write("real.txt", "two\n");
        Files.createSymbolicLink(workspace.resolve("link.txt"), workspace.resolve("real.txt"));

        String failure = error("applyPatch", Map.of("patch", """
                *** Begin Patch
                *** Update File: a.txt
                -one
                +ONE
                *** Add File: added.txt
                +new
                *** Update File: link.txt
                -two
                +TWO
                *** End Patch
                """));

        assertThat(failure).contains("write failed, files already written were restored");
        assertThat(read("a.txt")).isEqualTo("one\n");
        assertThat(read("real.txt")).isEqualTo("two\n");
        assertThat(workspace.resolve("added.txt")).doesNotExist();
    }

    @Test
    void applyPatchRejectsDeletesMovesEscapesAndExistingAdds() throws IOException {
        write("a.txt", "one\n");
        assertThat(error("applyPatch", Map.of("patch",
                "*** Begin Patch\n*** Delete File: a.txt\n*** End Patch")))
                .contains("does not delete files; use deleteFile for a.txt");
        assertThat(error("applyPatch", Map.of("patch",
                "*** Begin Patch\n*** Update File: a.txt\n*** Move to: b.txt\n@@\n-one\n+two\n*** End Patch")))
                .contains("use moveFile");
        assertThat(error("applyPatch", Map.of("patch",
                "*** Begin Patch\n*** Add File: ../escape.txt\n+x\n*** End Patch")))
                .contains("path is outside the workspace: ../escape.txt");
        assertThat(error("applyPatch", Map.of("patch",
                "*** Begin Patch\n*** Add File: a.txt\n+x\n*** End Patch")))
                .contains("file already exists");
        assertThat(error("applyPatch", Map.of("patch", "please change a.txt")))
                .contains("unrecognized patch");
        assertThat(error("applyPatch", Map.of("patch", "*** Begin Patch\n*** Update File: a.txt\n?one\n*** End Patch")))
                .contains("invalid hunk line");
        assertThat(workspace.getParent().resolve("escape.txt")).doesNotExist();
        assertThat(read("a.txt")).isEqualTo("one\n");
    }

    @Test
    void applyPatchAnchorsEndOfFileHunksAndToleratesTrailingWhitespace() throws IOException {
        write("list.txt", "item\nend\nitem\nend\n");
        write("spaces.txt", "keep   \nold\n");

        ok("applyPatch", Map.of("patch", """
                *** Begin Patch
                *** Update File: list.txt
                @@
                 item
                -end
                +last
                *** End of File
                *** Update File: spaces.txt
                @@
                 keep
                -old
                +new
                *** End Patch
                """));

        assertThat(read("list.txt")).isEqualTo("item\nend\nitem\nlast\n");
        assertThat(read("spaces.txt")).isEqualTo("keep   \nnew\n");
    }

    @Test
    void applyPatchAppliesUnifiedDiffsAndKeepsCrlf() throws IOException {
        write("win.txt", "a\r\nb\r\nc\r\n");

        Object result = ok("applyPatch", Map.of("patch", """
                diff --git a/win.txt b/win.txt
                index 111..222 100644
                --- a/win.txt
                +++ b/win.txt
                @@ -1,3 +1,3 @@
                 a
                -b
                +B
                 c
                --- /dev/null
                +++ b/notes/new.md
                @@ -0,0 +1,2 @@
                +# New
                +text
                """));

        assertJson(result, """
                {"ok": true, "format": "unified", "dryRun": false, "files": [
                  {"path": "win.txt", "action": "update", "hunks": 1, "added": 1, "removed": 1},
                  {"path": "notes/new.md", "action": "add", "hunks": 0, "added": 2, "removed": 0}
                ]}
                """);
        assertThat(read("win.txt")).isEqualTo("a\r\nB\r\nc\r\n");
        assertThat(read("notes/new.md")).isEqualTo("# New\ntext\n");
        assertThat(error("applyPatch", Map.of("patch", "--- a/win.txt\n+++ /dev/null\n@@ -1,3 +0,0 @@\n-a\n-B\n-c\n")))
                .contains("use deleteFile for win.txt");
    }

    @Test
    void applyPatchDryRunValidatesWithoutWriting() throws IOException {
        write("a.txt", "one\n");
        Map<?, ?> result = (Map<?, ?>) ok("applyPatch", Map.of("dryRun", true, "patch",
                "*** Begin Patch\n*** Update File: a.txt\n-one\n+two\n*** End Patch"));
        assertThat(result.get("dryRun")).isEqualTo(true);
        assertThat(read("a.txt")).isEqualTo("one\n");
    }

    @Test
    void applyPatchHandlesLargeFilesWithinTheStatementBudget() throws IOException {
        String body = IntStream.range(0, 4000).mapToObj(index -> "line " + index).collect(Collectors.joining("\n"));
        write("big.txt", body + "\n");
        JsExecutionResult result = runWithProductionLimits("applyPatch", Map.of("patch",
                "*** Begin Patch\n*** Update File: big.txt\n@@\n line 3998\n-line 3999\n+last line\n*** End Patch"));
        assertThat(result.isOk()).as("%s", result.error()).isTrue();
        assertThat(read("big.txt")).endsWith("line 3998\nlast line\n");
    }

    @Test
    void editNotebookCellReplacesCodeCellAndClearsOutputs() throws IOException {
        write("analysis.ipynb", NOTEBOOK);

        assertJson(withoutPath(ok("editNotebookCell", Map.of("path", "analysis.ipynb", "cellId", "load",
                "source", "import polars as pl\ndf = pl.read_csv('sales.csv')\n"))), """
                {"ok": true, "editMode": "replace", "cellIndex": 1, "cellCount": 3, "cellId": "load"}
                """);
        JsonNode notebook = MAPPER.readTree(read("analysis.ipynb"));
        assertThat(notebook.get("cells").get(1)).isEqualTo(MAPPER.readTree("""
                {"cell_type": "code", "execution_count": null, "id": "load", "metadata": {"tags": ["setup"]},
                 "outputs": [], "source": ["import polars as pl\\n", "df = pl.read_csv('sales.csv')\\n"]}
                """));
        assertThat(notebook.get("nbformat").asInt()).isEqualTo(4);
        assertThat(read("analysis.ipynb")).startsWith("{\n \"cells\": [\n").endsWith("}\n");
    }

    @Test
    void editNotebookCellInsertsAndDeletesCells() throws IOException {
        write("analysis.ipynb", NOTEBOOK);

        Map<?, ?> inserted = (Map<?, ?>) ok("editNotebookCell", Map.of("path", "analysis.ipynb", "editMode", "insert",
                "cellId", "intro", "cellType", "markdown", "source", "## Notes"));
        assertThat(inserted.get("cellIndex")).isEqualTo(1);
        assertThat((String) inserted.get("cellId")).matches("[0-9a-f]{8}");
        JsonNode cell = MAPPER.readTree(read("analysis.ipynb")).get("cells").get(1);
        assertThat(cell.get("cell_type").asString()).isEqualTo("markdown");
        assertThat(cell.has("outputs")).isFalse();

        Map<?, ?> deleted = (Map<?, ?>) ok("editNotebookCell", Map.of("path", "analysis.ipynb", "editMode", "delete",
                "cellIndex", 0L));
        assertThat(deleted.get("cellCount")).isEqualTo(3);
        assertThat(MAPPER.readTree(read("analysis.ipynb")).get("cells").get(0).get("source").get(0).asString())
                .isEqualTo("## Notes");
    }

    @Test
    void editNotebookCellValidatesTargetsAndModes() throws IOException {
        write("analysis.ipynb", NOTEBOOK);
        write("notes.txt", "x");
        assertThat(error("editNotebookCell", Map.of("path", "analysis.ipynb", "editMode", "insert", "source", "x")))
                .contains("cellType is required for editMode 'insert'");
        assertThat(error("editNotebookCell", Map.of("path", "analysis.ipynb", "cellIndex", 7L, "source", "x")))
                .contains("cellIndex 7 is out of range (the notebook has 3 cells)");
        assertThat(error("editNotebookCell", Map.of("path", "analysis.ipynb", "cellId", "nope", "source", "x")))
                .contains("no cell with id 'nope'");
        assertThat(error("editNotebookCell", Map.of("path", "notes.txt", "cellIndex", 0L, "source", "x")))
                .contains("not an .ipynb file");
        assertThat(error("editNotebookCell", Map.of("path", "../analysis.ipynb", "cellIndex", 0L, "source", "x")))
                .contains("path escapes base");
        assertThat(read("analysis.ipynb")).isEqualTo(NOTEBOOK);
    }

    @Test
    void findFilesMatchesRecursiveGlobsRelativeToDir() throws IOException {
        write("README.md", "");
        write("docs/guide.md", "");
        write("docs/api/index.md", "");
        write("src/main/App.java", "");
        write("src/test/AppTest.java", "");
        write("src/main/app.properties", "");

        assertThat(strings(ok("findFiles", Map.of("glob", "**/*.md", "sortBy", "name"))))
                .containsExactly("README.md", "docs/api/index.md", "docs/guide.md");
        assertThat(strings(ok("findFiles", Map.of("glob", "docs/*.md")))).containsExactly("docs/guide.md");
        assertThat(strings(ok("findFiles", Map.of("dir", "src", "glob", "**/*.{java,properties}", "sortBy", "name"))))
                .containsExactly("src/main/App.java", "src/main/app.properties", "src/test/AppTest.java");
        assertThat(strings(ok("findFiles", Map.of("glob", "*.md", "sortBy", "name"))))
                .containsExactly("README.md", "docs/api/index.md", "docs/guide.md");
    }

    @Test
    void findFilesSortsByModifiedTimeAndCapsResults() throws IOException {
        write("old.md", "");
        write("new.md", "");
        write("mid.md", "");
        touch("old.md", "2026-01-01T00:00:00Z");
        touch("mid.md", "2026-01-02T00:00:00Z");
        touch("new.md", "2026-01-03T00:00:00Z");

        assertThat(strings(ok("findFiles", Map.of("glob", "*.md", "sortBy", "mtime", "maxResults", 2L))))
                .containsExactly("new.md", "mid.md");
        assertThat(error("findFiles", Map.of("sortBy", "size"))).contains("sortBy must be 'none', 'name' or 'mtime'");
        assertThat(error("findFiles", Map.of("dir", "../"))).contains("path escapes base");
    }

    @Test
    void searchInFilesListsFilesCountsAndContext() throws IOException {
        write("a.md", "intro\nTODO one\nmiddle\nTODO two\nend\n");
        write("docs/b.md", "TODO three\n");
        write("c.md", "nothing\n");

        assertThat(strings(ok("searchInFiles", Map.of("pattern", "TODO", "outputMode", "files"))))
                .containsExactlyInAnyOrder("a.md", "docs/b.md");
        assertJson(sortedByFile(ok("searchInFiles", Map.of("pattern", "TODO", "outputMode", "count"))), """
                [{"file": "a.md", "count": 2}, {"file": "docs/b.md", "count": 1}]
                """);
        assertJson(ok("searchInFiles", Map.of("pattern", "TODO", "glob", "a.md", "contextBefore", 1L, "contextAfter", 1L)), """
                [{"file": "a.md", "line": 2, "text": "TODO one", "before": ["intro"], "after": ["middle"]},
                 {"file": "a.md", "line": 4, "text": "TODO two", "before": ["middle"], "after": ["end"]}]
                """);
        assertJson(ok("searchInFiles", Map.of("pattern", "TODO", "glob", "a.md")), """
                [{"file": "a.md", "line": 2, "text": "TODO one"}, {"file": "a.md", "line": 4, "text": "TODO two"}]
                """);
        assertThat((List<?>) ok("searchInFiles", Map.of("pattern", "TODO", "outputMode", "files", "limit", 1L))).hasSize(1);
        assertThat(error("searchInFiles", Map.of("pattern", "TODO", "outputMode", "json")))
                .contains("outputMode must be 'lines', 'files' or 'count'");
        assertThat(error("searchInFiles", Map.of("pattern", "TODO", "contextAfter", 50L)))
                .contains("contextAfter must be an integer from 0 to 20");
    }

    private Object ok(String tool, Map<String, Object> arguments) {
        JsExecutionResult result = DefaultToolSpecFixtures.run(tool, arguments, workspace);
        assertThat(result.isOk()).as("%s failed: %s", tool, result.error()).isTrue();
        return result.result();
    }

    private String error(String tool, Map<String, Object> arguments) {
        JsExecutionResult result = DefaultToolSpecFixtures.run(tool, arguments, workspace);
        assertThat(result.isOk()).as("%s unexpectedly succeeded: %s", tool, result.result()).isFalse();
        return result.error();
    }

    @SuppressWarnings("unchecked")
    private JsExecutionResult runWithProductionLimits(String tool, Map<String, Object> arguments) {
        Map<String, Object> spec = DefaultToolSpecFixtures.spec(tool);
        LinkedHashSet<String> declaredNames = new LinkedHashSet<>();
        ((List<Map<String, Object>>) spec.get("params")).forEach(param -> declaredNames.add((String) param.get("name")));
        EffectivePolicy policy = new EffectivePolicy(Set.of(), Set.of(), false, true, true, false, false,
                500_000L, 30L, true, null, null, null);
        return PRODUCTION_EXECUTOR.execute(new JsExecutionParams(new LinkedHashMap<>(arguments),
                (String) spec.get("code"), declaredNames), policy, workspace);
    }

    private void assertJson(Object actual, String expectedJson) {
        assertThat(comparable(MAPPER.readTree(MAPPER.writeValueAsString(actual))))
                .isEqualTo(comparable(MAPPER.readTree(expectedJson)));
    }

    private static Object comparable(JsonNode node) {
        if (node.isObject()) {
            Map<String, Object> fields = new LinkedHashMap<>();
            node.properties().forEach(field -> fields.put(field.getKey(), comparable(field.getValue())));
            return fields;
        }
        if (node.isArray()) {
            List<Object> items = new ArrayList<>();
            node.forEach(item -> items.add(comparable(item)));
            return items;
        }
        return node.isNumber() ? node.decimalValue().stripTrailingZeros() : node;
    }

    private void write(String relative, String content) throws IOException {
        Path target = workspace.resolve(relative);
        Files.createDirectories(target.getParent());
        Files.writeString(target, content);
    }

    private String read(String relative) throws IOException {
        return Files.readString(workspace.resolve(relative));
    }

    private void touch(String relative, String instant) throws IOException {
        Files.setLastModifiedTime(workspace.resolve(relative), FileTime.from(Instant.parse(instant)));
    }

    private static List<String> strings(Object result) {
        return ((List<?>) result).stream().map(String::valueOf).toList();
    }

    private static List<String> names(Object entries) {
        return ((List<?>) entries).stream().map(entry -> (String) ((Map<?, ?>) entry).get("name")).toList();
    }

    private static List<?> sortedByFile(Object rows) {
        return ((List<?>) rows).stream()
                .sorted((left, right) -> ((String) ((Map<?, ?>) left).get("file"))
                        .compareTo((String) ((Map<?, ?>) right).get("file")))
                .toList();
    }

    private static Map<String, Object> withoutPath(Object result) {
        Map<String, Object> copy = new LinkedHashMap<>();
        ((Map<?, ?>) result).forEach((key, value) -> copy.put((String) key, value));
        copy.remove("path");
        return copy;
    }

    private static Map<String, Object> withoutError(Object result, int index) {
        Map<String, Object> copy = new LinkedHashMap<>();
        ((Map<?, ?>) result).forEach((key, value) -> copy.put((String) key, value));
        List<Object> files = new ArrayList<>((List<?>) copy.get("files"));
        Map<String, Object> entry = new LinkedHashMap<>();
        ((Map<?, ?>) files.get(index)).forEach((key, value) -> entry.put((String) key, value));
        entry.remove("error");
        files.set(index, entry);
        copy.put("files", files);
        return copy;
    }
}

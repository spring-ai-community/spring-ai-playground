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
import org.springaicommunity.playground.service.tool.runtime.JsToolExecutor.JsExecutionResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AgentToolsTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String GRAPH = "memories/knowledge-graph.json";

    @TempDir
    Path workspace;

    @Test
    void memoryViewListsAnEmptyStoreWithoutError() {
        assertJson(ok("memoryView", Map.of("path", "/memories")), """
                {"path": "/memories", "type": "directory", "entries": [],
                 "listing": "Here're the files and directories up to 2 levels deep in /memories, excluding hidden items and node_modules:\\n0B\\t/memories"}
                """);
    }

    @Test
    void memoryViewListsTwoLevelsWithHumanSizes() throws IOException {
        write("memories/notes.md", "x".repeat(1536));
        write("memories/projects/alpha.md", "abc");
        write("memories/projects/deep/beta.md", "12345");
        write("memories/.secret", "hidden");
        write("memories/node_modules/pkg.json", "{}");

        assertJson(ok("memoryView", Map.of("path", "/memories")), """
                {"path": "/memories", "type": "directory", "entries": [
                  {"path": "/memories/notes.md", "type": "file", "size": 1536},
                  {"path": "/memories/projects", "type": "directory", "size": 8},
                  {"path": "/memories/projects/alpha.md", "type": "file", "size": 3},
                  {"path": "/memories/projects/deep", "type": "directory", "size": 5}
                 ],
                 "listing": "Here're the files and directories up to 2 levels deep in /memories, excluding hidden items and node_modules:\\n1.5K\\t/memories\\n1.5K\\t/memories/notes.md\\n8B\\t/memories/projects\\n3B\\t/memories/projects/alpha.md\\n5B\\t/memories/projects/deep"}
                """);
    }

    @Test
    void memoryViewShowsNumberedFileLinesAndRanges() throws IOException {
        write("memories/todo.md", "first\nsecond\nthird\n");

        assertJson(ok("memoryView", Map.of("path", "/memories/todo.md")), """
                {"path": "/memories/todo.md", "type": "file", "totalLines": 3, "startLine": 1, "endLine": 3,
                 "content": "Here's the content of /memories/todo.md with line numbers:\\n     1\\tfirst\\n     2\\tsecond\\n     3\\tthird"}
                """);
        Map<?, ?> range = (Map<?, ?>) ok("memoryView", Map.of("path", "/memories/todo.md", "viewRange", List.of(2, -1)));
        assertThat(range.get("content"))
                .isEqualTo("Here's the content of /memories/todo.md with line numbers:\n     2\tsecond\n     3\tthird");
        assertThat(error("memoryView", Map.of("path", "/memories/todo.md", "viewRange", List.of(3, 1))))
                .contains("Invalid viewRange [3, 1]");
    }

    @Test
    void memoryViewTruncatesLongFiles() throws IOException {
        write("memories/long.md", String.join("\n", Collections.nCopies(3000, "0123456789")) + "\n");

        Map<?, ?> result = (Map<?, ?>) ok("memoryView", Map.of("path", "/memories/long.md"));
        assertThat(result.get("truncated")).isEqualTo(true);
        assertThat(result.get("totalLines")).isEqualTo(3000);
        assertThat(((Number) result.get("endLine")).intValue()).isLessThan(3000);
        assertThat((String) result.get("content")).hasSizeLessThan(16_100);
    }

    @Test
    void memoryViewCutsOneLongLineAtTheLimit() throws IOException {
        write("memories/blob.md", "x".repeat(50_000));

        Map<?, ?> result = (Map<?, ?>) ok("memoryView", Map.of("path", "/memories/blob.md"));
        assertThat(result.get("truncated")).isEqualTo(true);
        assertThat((String) result.get("content")).hasSizeLessThan(16_100);
    }

    @Test
    void memoryViewRejectsPathsOutsideTheMemoryDirectory() throws IOException {
        write("secret.env", "TOKEN=1");
        assertThat(error("memoryView", Map.of("path", "/memories/../secret.env"))).contains("must not contain \".\" or \"..\"");
        assertThat(error("memoryView", Map.of("path", "/etc/passwd"))).contains("path must be /memories or start with /memories/");
        assertThat(error("memoryView", Map.of("path", "memories/notes.md"))).contains("must be /memories or start with /memories/");
        assertThat(error("memoryView", Map.of("path", "/memories/%2e%2e/secret.env"))).contains("percent signs");
        assertThat(error("memoryView", Map.of("path", "/memories/..\\\\secret.env"))).contains("backslashes");
        assertThat(error("memoryView", Map.of("path", "/memoriesX"))).contains("must be /memories or start with /memories/");
        assertThat(error("memoryView", Map.of("path", "/memories/missing.md")))
                .contains("The path /memories/missing.md does not exist. Please provide a valid path.");
    }

    @Test
    void memoryWriteCreatesFilesOnceAndCreatesParents() throws IOException {
        assertJson(ok("memoryWrite", Map.of("command", "create", "path", "/memories/projects/alpha.md", "fileText", "# Alpha\n")), """
                {"ok": true, "command": "create", "path": "/memories/projects/alpha.md",
                 "message": "File created successfully at: /memories/projects/alpha.md"}
                """);
        assertThat(read("memories/projects/alpha.md")).isEqualTo("# Alpha\n");
        assertThat(error("memoryWrite", Map.of("command", "create", "path", "/memories/projects/alpha.md", "fileText", "x")))
                .contains("File /memories/projects/alpha.md already exists");
        assertThat(read("memories/projects/alpha.md")).isEqualTo("# Alpha\n");
    }

    @Test
    void memoryWriteReplacesUniqueTextAndReturnsASnippet() throws IOException {
        write("memories/prefs.md", "a\nb\nc\nd\nFavorite color: blue\ne\nf\ng\nh\ni\n");

        assertJson(ok("memoryWrite", Map.of("command", "str_replace", "path", "/memories/prefs.md",
                "oldStr", "Favorite color: blue", "newStr", "Favorite color: green")), """
                {"ok": true, "command": "str_replace", "path": "/memories/prefs.md",
                 "message": "The memory file has been edited.",
                 "snippet": "     1\\ta\\n     2\\tb\\n     3\\tc\\n     4\\td\\n     5\\tFavorite color: green\\n     6\\te\\n     7\\tf\\n     8\\tg\\n     9\\th"}
                """);
        assertThat(read("memories/prefs.md")).contains("Favorite color: green\n");
    }

    @Test
    void memoryWriteReportsMissingAndDuplicateText() throws IOException {
        write("memories/prefs.md", "x\ndup\ny\ndup\n");

        assertThat(error("memoryWrite", Map.of("command", "str_replace", "path", "/memories/prefs.md", "oldStr", "zzz")))
                .contains("No replacement was performed, old_str `zzz` did not appear verbatim in /memories/prefs.md.");
        assertThat(error("memoryWrite", Map.of("command", "str_replace", "path", "/memories/prefs.md", "oldStr", "dup")))
                .contains("No replacement was performed. Multiple occurrences of old_str `dup` in lines: 2, 4. Please ensure it is unique");
        assertThat(error("memoryWrite", Map.of("command", "str_replace", "path", "/memories/none.md", "oldStr", "x")))
                .contains("The path /memories/none.md does not exist. Please provide a valid path.");
        assertThat(read("memories/prefs.md")).isEqualTo("x\ndup\ny\ndup\n");
    }

    @Test
    void memoryWriteInsertsAfterALine() throws IOException {
        write("memories/todo.md", "one\ntwo\n");

        assertJson(ok("memoryWrite", Map.of("command", "insert", "path", "/memories/todo.md",
                "insertLine", 1L, "insertText", "one and a half\n")), """
                {"ok": true, "command": "insert", "path": "/memories/todo.md", "message": "The file /memories/todo.md has been edited."}
                """);
        ok("memoryWrite", Map.of("command", "insert", "path", "/memories/todo.md", "insertLine", 0L, "insertText", "zero"));
        assertThat(read("memories/todo.md")).isEqualTo("zero\none\none and a half\ntwo\n");
        assertThat(error("memoryWrite", Map.of("command", "insert", "path", "/memories/todo.md", "insertLine", 9L, "insertText", "x")))
                .contains("Invalid `insertLine` parameter: 9. It should be within the range of lines of the file: [0, 4]");
    }

    @Test
    void memoryWriteRejectsBadCommandsAndEscapes() {
        assertThat(error("memoryWrite", Map.of("command", "delete", "path", "/memories/a.md")))
                .contains("command must be 'create', 'str_replace' or 'insert'");
        assertThat(error("memoryWrite", Map.of("command", "create", "path", "/memories", "fileText", "x")))
                .contains("not the /memories directory itself");
        assertThat(error("memoryWrite", Map.of("command", "create", "path", "/memories/../escape.md", "fileText", "x")))
                .contains("must not contain \".\" or \"..\"");
        assertThat(error("memoryWrite", Map.of("command", "create", "path", "/tmp/escape.md", "fileText", "x")))
                .contains("must be /memories or start with /memories/");
        assertThat(workspace.resolve("escape.md")).doesNotExist();
    }

    @Test
    void memoryDeleteRemovesFilesAndFolders() throws IOException {
        write("memories/old.md", "x");
        write("memories/archive/a.md", "a");
        write("memories/archive/b/c.md", "c");

        assertJson(ok("memoryDelete", Map.of("path", "/memories/old.md")), """
                {"ok": true, "path": "/memories/old.md", "type": "file", "removed": 1, "message": "Successfully deleted /memories/old.md"}
                """);
        Map<?, ?> folder = (Map<?, ?>) ok("memoryDelete", Map.of("path", "/memories/archive"));
        assertThat(folder.get("type")).isEqualTo("directory");
        assertThat(((Number) folder.get("removed")).intValue()).isEqualTo(4);
        assertThat(workspace.resolve("memories/archive")).doesNotExist();
        assertThat(workspace.resolve("memories")).exists();
    }

    @Test
    void memoryDeleteRefusesTheRootMissingPathsAndEscapes() throws IOException {
        write("keep.txt", "x");
        assertThat(error("memoryDelete", Map.of("path", "/memories"))).contains("cannot be deleted");
        assertThat(error("memoryDelete", Map.of("path", "/memories/"))).contains("cannot be deleted");
        assertThat(error("memoryDelete", Map.of("path", "/memories/ghost.md"))).contains("The path /memories/ghost.md does not exist");
        assertThat(error("memoryDelete", Map.of("path", "/memories/../keep.txt"))).contains("must not contain");
        assertThat(workspace.resolve("keep.txt")).exists();
    }

    @Test
    void memoryRenameMovesWithoutOverwriting() throws IOException {
        write("memories/draft.md", "draft");
        write("memories/final.md", "final");

        assertJson(ok("memoryRename", Map.of("oldPath", "/memories/draft.md", "newPath", "/memories/archive/draft.md")), """
                {"ok": true, "oldPath": "/memories/draft.md", "newPath": "/memories/archive/draft.md",
                 "message": "Successfully renamed /memories/draft.md to /memories/archive/draft.md"}
                """);
        assertThat(read("memories/archive/draft.md")).isEqualTo("draft");
        assertThat(error("memoryRename", Map.of("oldPath", "/memories/archive/draft.md", "newPath", "/memories/final.md")))
                .contains("The destination /memories/final.md already exists");
        assertThat(read("memories/final.md")).isEqualTo("final");
    }

    @Test
    void memoryRenameRejectsRootSelfNestingAndEscapes() throws IOException {
        write("memories/folder/a.md", "a");
        assertThat(error("memoryRename", Map.of("oldPath", "/memories", "newPath", "/memories/x"))).contains("cannot be renamed");
        assertThat(error("memoryRename", Map.of("oldPath", "/memories/folder", "newPath", "/memories/folder/inner")))
                .contains("Cannot move /memories/folder into itself");
        assertThat(error("memoryRename", Map.of("oldPath", "/memories/folder/a.md", "newPath", "/memories/../a.md")))
                .contains("newPath must not contain");
        assertThat(error("memoryRename", Map.of("oldPath", "/memories/ghost.md", "newPath", "/memories/b.md")))
                .contains("The path /memories/ghost.md does not exist");
        assertThat(read("memories/folder/a.md")).isEqualTo("a");
    }

    @Test
    void knowledgeGraphMemoryRunsTheFullOperationSet() throws IOException {
        assertJson(ok("knowledgeGraphMemory", Map.of("operation", "read_graph")), "{\"entities\": [], \"relations\": []}");

        assertJson(ok("knowledgeGraphMemory", Map.of("operation", "create_entities", "entities", List.of(
                Map.of("name", "Alice", "entityType", "person", "observations", List.of("Likes tea")),
                Map.of("name", "Acme", "entityType", "company"),
                Map.of("name", "Alice", "entityType", "person")))), """
                {"operation": "create_entities", "created": [
                  {"name": "Alice", "entityType": "person", "observations": ["Likes tea"]},
                  {"name": "Acme", "entityType": "company", "observations": []}
                ], "skipped": 1}
                """);
        Map<String, Object> worksAt = Map.of("from", "Alice", "to", "Acme", "relationType", "works_at");
        assertJson(ok("knowledgeGraphMemory", Map.of("operation", "create_relations", "relations", List.of(worksAt, worksAt))), """
                {"operation": "create_relations", "created": [{"from": "Alice", "to": "Acme", "relationType": "works_at"}], "skipped": 1}
                """);
        assertJson(ok("knowledgeGraphMemory", Map.of("operation", "add_observations", "observations", List.of(
                Map.of("entityName", "Acme", "contents", List.of("Makes anvils", "Makes anvils")),
                Map.of("entityName", "Alice", "contents", List.of("Likes tea", "Speaks Korean"))))), """
                {"operation": "add_observations", "results": [
                  {"entityName": "Acme", "addedObservations": ["Makes anvils"]},
                  {"entityName": "Alice", "addedObservations": ["Speaks Korean"]}
                ]}
                """);
        assertJson(ok("knowledgeGraphMemory", Map.of("operation", "search_nodes", "query", "ANVIL")), """
                {"entities": [{"name": "Acme", "entityType": "company", "observations": ["Makes anvils"]}], "relations": []}
                """);
        assertJson(ok("knowledgeGraphMemory", Map.of("operation", "open_nodes", "names", List.of("Alice", "Acme"))), """
                {"entities": [
                  {"name": "Alice", "entityType": "person", "observations": ["Likes tea", "Speaks Korean"]},
                  {"name": "Acme", "entityType": "company", "observations": ["Makes anvils"]}
                 ], "relations": [{"from": "Alice", "to": "Acme", "relationType": "works_at"}]}
                """);
        assertJson(ok("knowledgeGraphMemory", Map.of("operation", "delete_observations", "deletions", List.of(
                Map.of("entityName", "Alice", "observations", List.of("Likes tea")),
                Map.of("entityName", "Nobody", "observations", List.of("x"))))),
                "{\"operation\": \"delete_observations\", \"deletedObservations\": 1}");
        assertJson(ok("knowledgeGraphMemory", Map.of("operation", "delete_relations", "relations", List.of(worksAt))),
                "{\"operation\": \"delete_relations\", \"deletedRelations\": 1}");
        ok("knowledgeGraphMemory", Map.of("operation", "create_relations", "relations", List.of(worksAt)));
        assertJson(ok("knowledgeGraphMemory", Map.of("operation", "delete_entities", "entityNames", List.of("Acme"))),
                "{\"operation\": \"delete_entities\", \"deletedEntities\": 1, \"deletedRelations\": 1}");

        assertThat(MAPPER.readTree(read(GRAPH))).isEqualTo(MAPPER.readTree("""
                {"entities": [{"name": "Alice", "entityType": "person", "observations": ["Speaks Korean"]}], "relations": []}
                """));
    }

    @Test
    void knowledgeGraphMemoryWritesNothingWhenAnEntityIsMissing() throws IOException {
        ok("knowledgeGraphMemory", Map.of("operation", "create_entities", "entities", List.of(
                Map.of("name", "Alice", "entityType", "person", "observations", List.of()))));
        String before = read(GRAPH);

        assertThat(error("knowledgeGraphMemory", Map.of("operation", "add_observations", "observations", List.of(
                Map.of("entityName", "Alice", "contents", List.of("New fact")),
                Map.of("entityName", "Bob", "contents", List.of("x"))))))
                .contains("Entity with name Bob not found");
        assertThat(read(GRAPH)).isEqualTo(before);
    }

    @Test
    void knowledgeGraphMemoryValidatesInput() throws IOException {
        assertThat(error("knowledgeGraphMemory", Map.of("operation", "drop_graph"))).contains("operation must be one of");
        assertThat(error("knowledgeGraphMemory", Map.of("operation", "create_entities", "entities", List.of())))
                .contains("create_entities requires entities: [{name, entityType, observations}]");
        assertThat(error("knowledgeGraphMemory", Map.of("operation", "create_entities", "entities", List.of(Map.of("name", "x")))))
                .contains("entities[0]: entityType must be a non-empty string");
        assertThat(error("knowledgeGraphMemory", Map.of("operation", "search_nodes"))).contains("search_nodes: query must be a non-empty string");
        write(GRAPH, "[1, 2]");
        assertThat(error("knowledgeGraphMemory", Map.of("operation", "read_graph")))
                .contains("must be an object with \"entities\" and \"relations\" arrays");
    }

    @Test
    void sequentialThinkingReturnsANormalizedRecord() {
        assertJson(ok("sequentialThinking", Map.of("thought", "Check the config first", "thoughtNumber", 4L,
                "totalThoughts", 3L, "nextThoughtNeeded", true)), """
                {"thought": "Check the config first", "thoughtNumber": 4, "totalThoughts": 4, "nextThoughtNeeded": true,
                 "isRevision": false, "revisesThought": null, "branchFromThought": null, "branchId": null, "needsMoreThoughts": false}
                """);
        Map<String, Object> branch = new HashMap<>(Map.of("thought", "Try the other parser", "thoughtNumber", 5L,
                "totalThoughts", 6L, "nextThoughtNeeded", false, "isRevision", true, "revisesThought", 2L,
                "branchFromThought", 3L, "branchId", "parser-b"));
        assertJson(ok("sequentialThinking", branch), """
                {"thought": "Try the other parser", "thoughtNumber": 5, "totalThoughts": 6, "nextThoughtNeeded": false,
                 "isRevision": true, "revisesThought": 2, "branchFromThought": 3, "branchId": "parser-b", "needsMoreThoughts": false}
                """);
    }

    @Test
    void sequentialThinkingRejectsInconsistentSteps() {
        assertThat(error("sequentialThinking", Map.of("thought", " ", "thoughtNumber", 1L, "totalThoughts", 1L,
                "nextThoughtNeeded", false))).contains("thought must be a non-empty string");
        assertThat(error("sequentialThinking", Map.of("thought", "x", "thoughtNumber", 0L, "totalThoughts", 1L,
                "nextThoughtNeeded", false))).contains("thoughtNumber must be an integer >= 1");
        assertThat(error("sequentialThinking", Map.of("thought", "x", "thoughtNumber", 2L, "totalThoughts", 2L,
                "nextThoughtNeeded", false, "isRevision", true))).contains("revisesThought (required when isRevision is true)");
        assertThat(error("sequentialThinking", Map.of("thought", "x", "thoughtNumber", 2L, "totalThoughts", 2L,
                "nextThoughtNeeded", false, "branchFromThought", 1L))).contains("branchId is required");
        assertThat(error("sequentialThinking", Map.of("thought", "x", "thoughtNumber", 2L, "totalThoughts", 2L,
                "nextThoughtNeeded", "yes"))).contains("nextThoughtNeeded must be true or false");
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
}

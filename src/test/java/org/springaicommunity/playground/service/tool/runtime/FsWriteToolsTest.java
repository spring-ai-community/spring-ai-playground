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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class FsWriteToolsTest {

    @TempDir
    Path workspace;

    @Test
    void appendTextFileCreatesTheFileThenAppendsAfterExistingBytes() throws IOException {
        Map<?, ?> created = ok("appendTextFile", Map.of("path", "logs/run.log", "content", "first\n"));
        Map<?, ?> appended = ok("appendTextFile", Map.of("path", "logs/run.log", "content", "café\n"));

        assertThat(read("logs/run.log")).isEqualTo("first\ncafé\n");
        assertThat(created.get("ok")).isEqualTo(true);
        assertThat(number(created.get("bytesAppended"))).isEqualTo(6L);
        assertThat(number(appended.get("bytesAppended"))).isEqualTo(6L);
        assertSamePath(appended.get("path"), "logs/run.log");
    }

    @Test
    void appendTextFileRequiresContentAndRejectsEscapes() {
        Path outside = outsidePath("append");
        assertThat(error("appendTextFile", Map.of("path", "notes.txt"))).contains("content required");
        assertThat(error("appendTextFile", Map.of("path", "../" + outside.getFileName(), "content", "x")))
                .contains("writes are confined to the workspace");
        assertThat(error("appendTextFile", Map.of("path", outside.toString(), "content", "x")))
                .contains("writes are confined to the workspace");
        assertThat(outside).doesNotExist();
        assertThat(workspace.resolve("notes.txt")).doesNotExist();
    }

    @Test
    void editTextFileReplacesTheSingleExactMatch() throws IOException {
        write("report.md", "# old title\n\nbody mentions title\n");

        Map<?, ?> result = ok("editTextFile",
                Map.of("path", "report.md", "oldString", "old title", "newString", "new title"));

        assertThat(read("report.md")).isEqualTo("# new title\n\nbody mentions title\n");
        assertThat(result.get("ok")).isEqualTo(true);
        assertThat(number(result.get("replacements"))).isEqualTo(1L);
        assertSamePath(result.get("path"), "report.md");
    }

    @Test
    void editTextFileReplaceAllCountsEveryOccurrenceAndEmptyNewStringDeletes() throws IOException {
        write("list.txt", "todo: a\ntodo: b\ntodo: c\n");

        Map<?, ?> replaced = ok("editTextFile",
                Map.of("path", "list.txt", "oldString", "todo", "newString", "done", "replaceAll", true));
        Map<?, ?> deleted = ok("editTextFile",
                Map.of("path", "list.txt", "oldString", "done: b\n", "newString", ""));

        assertThat(number(replaced.get("replacements"))).isEqualTo(3L);
        assertThat(number(deleted.get("replacements"))).isEqualTo(1L);
        assertThat(read("list.txt")).isEqualTo("done: a\ndone: c\n");
    }

    @Test
    void editTextFileRejectsAmbiguousMissingAndUnmatchedEditsWithoutTouchingTheFile() throws IOException {
        write("list.txt", "todo: a\ntodo: b\n");

        assertThat(error("editTextFile", Map.of("path", "list.txt", "oldString", "todo", "newString", "done")))
                .contains("oldString matches multiple times in list.txt");
        assertThat(error("editTextFile", Map.of("path", "list.txt", "oldString", "absent", "newString", "x")))
                .contains("oldString not found in list.txt");
        assertThat(error("editTextFile", Map.of("path", "missing.txt", "oldString", "todo", "newString", "x")))
                .contains("file not found: missing.txt");
        assertThat(error("editTextFile", Map.of("path", "list.txt", "oldString", "", "newString", "x")))
                .contains("oldString required");
        assertThat(read("list.txt")).isEqualTo("todo: a\ntodo: b\n");
    }

    @Test
    void editTextFileRejectsAFileOutsideTheWorkspace() throws IOException {
        Path outside = outsidePath("edit");
        Files.writeString(outside, "secret value");
        try {
            assertThat(error("editTextFile",
                    Map.of("path", "../" + outside.getFileName(), "oldString", "secret", "newString", "leaked")))
                    .contains("writes are confined to the workspace");
            assertThat(Files.readString(outside)).isEqualTo("secret value");
        } finally {
            Files.deleteIfExists(outside);
        }
    }

    @Test
    void copyFileCopiesIntoNewParentsOverwritesTheDestinationAndKeepsTheSource() throws IOException {
        write("uploads/data.csv", "id,name\n1,alpha\n");
        write("existing.csv", "stale\n");

        Map<?, ?> nested = ok("copyFile", Map.of("from", "uploads/data.csv", "to", "backup/2026/data.csv"));
        Map<?, ?> overwrite = ok("copyFile", Map.of("from", "uploads/data.csv", "to", "existing.csv"));

        assertThat(read("backup/2026/data.csv")).isEqualTo("id,name\n1,alpha\n");
        assertThat(read("existing.csv")).isEqualTo("id,name\n1,alpha\n");
        assertThat(read("uploads/data.csv")).isEqualTo("id,name\n1,alpha\n");
        assertThat(nested.get("ok")).isEqualTo(true);
        assertSamePath(nested.get("path"), "backup/2026/data.csv");
        assertSamePath(overwrite.get("path"), "existing.csv");
    }

    @Test
    void copyFileRejectsAMissingSourceADirectorySourceAndAnEscapingDestination() throws IOException {
        write("data.csv", "x\n");
        Files.createDirectories(workspace.resolve("folder"));
        Path outside = outsidePath("copy");

        assertThat(error("copyFile", Map.of("from", "missing.csv", "to", "copy.csv")))
                .contains("source is not a regular file: missing.csv");
        assertThat(error("copyFile", Map.of("from", "folder", "to", "copy.csv")))
                .contains("source is not a regular file: folder");
        assertThat(error("copyFile", Map.of("from", "data.csv", "to", "../" + outside.getFileName())))
                .contains("writes are confined to the workspace");
        assertThat(outside).doesNotExist();
        assertThat(workspace.resolve("copy.csv")).doesNotExist();
    }

    @Test
    void moveFileRenamesIntoNewParentsAndOverwritesTheDestination() throws IOException {
        write("draft.md", "draft body\n");
        write("final.md", "old final\n");
        write("notes.txt", "notes\n");

        Map<?, ?> renamed = ok("moveFile", Map.of("from", "draft.md", "to", "final.md"));
        Map<?, ?> nested = ok("moveFile", Map.of("from", "notes.txt", "to", "archive/notes.txt"));

        assertThat(read("final.md")).isEqualTo("draft body\n");
        assertThat(read("archive/notes.txt")).isEqualTo("notes\n");
        assertThat(workspace.resolve("draft.md")).doesNotExist();
        assertThat(workspace.resolve("notes.txt")).doesNotExist();
        assertThat(renamed.get("ok")).isEqualTo(true);
        assertSamePath(renamed.get("path"), "final.md");
        assertSamePath(nested.get("path"), "archive/notes.txt");
    }

    @Test
    void moveFileRejectsAMissingSourceAndMovesOutOfOrIntoTheOutside() throws IOException {
        write("draft.md", "draft body\n");
        Path outside = outsidePath("move");
        Files.writeString(outside, "outside body");
        Path movedOutside = outside.resolveSibling("moved-" + outside.getFileName());
        try {
            assertThat(error("moveFile", Map.of("from", "missing.md", "to", "final.md")))
                    .contains("source does not exist: missing.md");
            assertThat(error("moveFile", Map.of("from", "draft.md", "to", "../" + movedOutside.getFileName())))
                    .contains("writes are confined to the workspace");
            assertThat(error("moveFile", Map.of("from", outside.toString(), "to", "stolen.txt")))
                    .contains("writes are confined to the workspace");
            assertThat(read("draft.md")).isEqualTo("draft body\n");
            assertThat(Files.readString(outside)).isEqualTo("outside body");
            assertThat(movedOutside).doesNotExist();
            assertThat(workspace.resolve("final.md")).doesNotExist();
            assertThat(workspace.resolve("stolen.txt")).doesNotExist();
        } finally {
            Files.deleteIfExists(outside);
            Files.deleteIfExists(movedOutside);
        }
    }

    @Test
    void deleteDirRemovesTheTreeAndCountsEveryEntry() throws IOException {
        write("tmp/a.txt", "a");
        write("tmp/nested/b.txt", "b");
        write("keep.txt", "keep");

        Map<?, ?> result = ok("deleteDir", Map.of("path", "tmp"));

        assertThat(result.get("ok")).isEqualTo(true);
        assertThat(number(result.get("removed"))).isEqualTo(4L);
        assertThat(result.get("path")).isEqualTo("tmp");
        assertThat(workspace.resolve("tmp")).doesNotExist();
        assertThat(read("keep.txt")).isEqualTo("keep");
        assertThat(number(ok("deleteDir", Map.of("path", "never-existed")).get("removed"))).isEqualTo(0L);
    }

    @Test
    void deleteDirRejectsPlainFilesTheWorkspaceRootAndEscapes() throws IOException {
        write("keep.txt", "keep");
        Path outside = Files.createDirectories(outsidePath("deletedir"));
        Files.writeString(outside.resolve("inside.txt"), "outside");
        try {
            assertThat(error("deleteDir", Map.of("path", "keep.txt")))
                    .contains("path is not a directory (use delete): keep.txt");
            assertThat(error("deleteDir", Map.of("path", ".")))
                    .contains("refusing to delete the workspace root");
            assertThat(error("deleteDir", Map.of("path", "../" + outside.getFileName())))
                    .contains("writes are confined to the workspace");
            assertThat(error("deleteDir", Map.of("path", outside.toString())))
                    .contains("writes are confined to the workspace");
            assertThat(read("keep.txt")).isEqualTo("keep");
            assertThat(Files.readString(outside.resolve("inside.txt"))).isEqualTo("outside");
        } finally {
            Files.deleteIfExists(outside.resolve("inside.txt"));
            Files.deleteIfExists(outside);
        }
    }

    private Map<?, ?> ok(String tool, Map<String, Object> arguments) {
        JsExecutionResult result = DefaultToolSpecFixtures.run(tool, arguments, workspace);
        assertThat(result.isOk()).as("%s failed: %s", tool, result.error()).isTrue();
        return (Map<?, ?>) result.result();
    }

    private String error(String tool, Map<String, Object> arguments) {
        JsExecutionResult result = DefaultToolSpecFixtures.run(tool, arguments, workspace);
        assertThat(result.isOk()).as("%s unexpectedly succeeded: %s", tool, result.result()).isFalse();
        return result.error();
    }

    private static long number(Object value) {
        return ((Number) value).longValue();
    }

    private void assertSamePath(Object reported, String relative) throws IOException {
        assertThat(Path.of((String) reported).toRealPath()).isEqualTo(workspace.resolve(relative).toRealPath());
    }

    private Path outsidePath(String label) {
        return workspace.getParent().resolve("fs-write-" + label + "-" + System.nanoTime());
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

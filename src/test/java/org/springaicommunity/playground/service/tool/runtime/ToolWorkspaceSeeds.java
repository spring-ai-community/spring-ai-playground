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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ToolWorkspaceSeeds {

    private ToolWorkspaceSeeds() {}

    public static void seed(Path workspace) throws IOException {
        Files.writeString(workspace.resolve("README.md"),
                "# README\n\nSample workspace seeded by smoke test.\n\n## TODO\n- one\n- two\n\n## FIXME\nplaceholder\n\nL8\nL9\nL10\nL11\nL12\n");
        Files.writeString(workspace.resolve("data.csv"),
                "id,name,score\n1,alice,87\n2,bob,93\n3,carol,72\n");
        Files.writeString(workspace.resolve("report.md"), "# old title\n\nSample body for edit smoke test.\n");
        Files.writeString(workspace.resolve("draft.md"), "draft content\n");
        Files.createDirectories(workspace.resolve("uploads"));
        Files.writeString(workspace.resolve("uploads").resolve("data.csv"), "id,name\n1,alice\n2,bob\n");
        Files.writeString(workspace.resolve("sample.ipynb"), """
                {"cells": [
                  {"cell_type": "markdown", "id": "intro", "metadata": {}, "source": ["# Sales analysis\\n"]},
                  {"cell_type": "code", "execution_count": 1, "id": "load", "metadata": {},
                   "outputs": [{"name": "stdout", "output_type": "stream", "text": ["3 rows\\n"]}],
                   "source": ["print('3 rows')"]}
                 ],
                 "metadata": {"language_info": {"name": "python"}}, "nbformat": 4, "nbformat_minor": 5}
                """);
        Files.writeString(workspace.resolve("data.json"),
                "{\"project\": {\"name\": \"Spring AI Playground\", \"owners\": [{\"name\": \"alice\"}]}}\n");
        Files.createDirectories(workspace.resolve("memories"));
        Files.writeString(workspace.resolve("memories").resolve("notes.md"), "# Notes\n- prefers concise answers\n");
        Files.writeString(workspace.resolve("memories").resolve("old-notes.md"), "outdated\n");

        DocumentSampleFiles.seedWorkspace(workspace);
    }
}

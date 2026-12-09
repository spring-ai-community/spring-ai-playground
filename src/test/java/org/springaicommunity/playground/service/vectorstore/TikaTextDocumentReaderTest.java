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
package org.springaicommunity.playground.service.vectorstore;

import org.apache.tika.parser.CompositeParser;
import org.apache.tika.parser.Parser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TikaTextDocumentReaderTest {

    @TempDir
    Path folder;

    @Test
    void mediaProbingProgramsAreNeverPartOfTheParserSetButOcrStays() {
        List<String> parserNames = new ArrayList<>();
        collectParserNames(TikaTextDocumentReader.parser(), parserNames);

        assertThat(parserNames).doesNotContain("CompositeExternalParser", "ExternalParser");
        assertThat(parserNames).contains("PDFParser", "OOXMLParser", "TesseractOCRParser");
    }

    @Test
    void readsTheSameTextAndSourceAsTheSpringAiTikaReader() throws IOException {
        Path file = Files.writeString(this.folder.resolve("notes.html"),
                "<html><body><h1>Title</h1><p>First   paragraph.</p>\n\n\n\n<p>Second.</p></body></html>");
        FileSystemResource resource = new FileSystemResource(file);

        List<Document> expected = new TikaDocumentReader(resource).read();
        List<Document> actual = new TikaTextDocumentReader(resource).read();

        assertThat(actual).hasSize(1);
        assertThat(actual.get(0).getText()).isEqualTo(expected.get(0).getText()).contains("First");
        assertThat(actual.get(0).getMetadata()).containsEntry("source", "notes.html")
                .isEqualTo(expected.get(0).getMetadata());
    }

    @Test
    void aResourceWithoutAFileNameReportsTheSameSource() {
        ByteArrayResource resource = new ByteArrayResource("plain text".getBytes(StandardCharsets.UTF_8));

        List<Document> expected = new TikaDocumentReader(resource).read();
        List<Document> actual = new TikaTextDocumentReader(resource).read();

        assertThat(actual.get(0).getText()).isEqualTo(expected.get(0).getText()).startsWith("plain text");
        assertThat(actual.get(0).getMetadata()).isEqualTo(expected.get(0).getMetadata());
    }

    @Test
    void aResourceWithoutAFileNameOrUriNamesTheUriFailureAsItsSource() {
        ByteArrayResource resource = new ByteArrayResource("plain text".getBytes(StandardCharsets.UTF_8));

        Document document = new TikaTextDocumentReader(resource).read().get(0);

        assertThat(document.getMetadata().get(TikaDocumentReader.METADATA_SOURCE)).asString()
                .startsWith("Invalid source URI: ").contains("cannot be resolved to URL");
    }

    @Test
    void anUnreadableResourceFailsLikeTheSpringAiTikaReader() {
        FileSystemResource missing = new FileSystemResource(this.folder.resolve("missing.pdf"));

        assertThatThrownBy(() -> new TikaTextDocumentReader(missing).read()).isInstanceOf(RuntimeException.class);
    }

    @Test
    void textOverTheCharacterCapFailsWithAClearMessage() throws IOException {
        Path file = Files.writeString(this.folder.resolve("big.txt"), "x".repeat(200));
        FileSystemResource resource = new FileSystemResource(file);

        assertThatThrownBy(() -> new TikaTextDocumentReader(resource, 100).read())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("big.txt").hasMessageContaining("100 characters");
        assertThat(new TikaTextDocumentReader(resource, 1_000).read().get(0).getText()).startsWith("xxx");
    }

    private static void collectParserNames(Parser parser, List<String> names) {
        names.add(parser.getClass().getSimpleName());
        if (parser instanceof CompositeParser composite) {
            for (Parser child : composite.getAllComponentParsers()) collectParserNames(child, names);
        }
    }
}

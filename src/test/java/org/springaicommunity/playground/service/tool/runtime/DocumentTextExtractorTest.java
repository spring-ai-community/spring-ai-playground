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

import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.CompositeParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.parser.Parser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentTextExtractorTest {

    @TempDir
    Path workspace;

    @Test
    void theOcrParserIsNeverPartOfTheParserSet() {
        List<String> parserNames = new ArrayList<>();
        collectParserNames(DocumentTextExtractor.parser(), parserNames);
        assertThat(parserNames).contains("PDFParser", "RFC822Parser", "OOXMLParser")
                .doesNotContain("TesseractOCRParser");
        assertThat(DocumentTextExtractor.parser().getSupportedTypes(new ParseContext()).toString())
                .doesNotContain("image/ocr-");
    }

    @Test
    void parsersThatRunExternalProgramsAreNeverPartOfTheParserSet() {
        List<String> parserNames = new ArrayList<>();
        collectParserNames(DocumentTextExtractor.parser(), parserNames);
        assertThat(parserNames).doesNotContain("CompositeExternalParser", "ExternalParser");
    }

    @Test
    void pagingCollapsesBlankRunsAndKeepsOffsetsStableAcrossTruncation() {
        Metadata metadata = new Metadata();
        String raw = "  \n\nalpha  \n\n\n\nbeta\r\ngamma   \n";
        Map<String, Object> complete = DocumentTextExtractor.page(
                new DocumentTextExtractor.Parsed(raw, false, metadata, List.of()), 0, 100);
        assertThat(complete.get("text")).isEqualTo("alpha\n\nbeta\ngamma");
        assertThat(complete.get("truncated")).isEqualTo(false);
        Map<String, Object> partial = DocumentTextExtractor.page(
                new DocumentTextExtractor.Parsed("alpha\n\nbeta  ", true, metadata, List.of()), 0, 100);
        assertThat(partial.get("text")).isEqualTo("alpha\n\nbeta");
        assertThat(partial.get("truncated")).isEqualTo(true);
        assertThat(partial.get("nextStartChar")).isEqualTo(11);
    }

    @Test
    void bytesUseTheNameOrMimeHintForDetection() throws Exception {
        byte[] fragment = "<p>bold <b>text</b></p>".getBytes(StandardCharsets.UTF_8);
        Map<String, Object> asHtml = DocumentTextExtractor.extractText(fragment, "page.html", 0, 1000);
        assertThat(asHtml.get("contentType").toString()).startsWith("text/html");
        assertThat(asHtml.get("text")).isEqualTo("bold text");
        Map<String, Object> asMime = DocumentTextExtractor.extractText(fragment, "text/html", 0, 1000);
        assertThat(asMime.get("text")).isEqualTo("bold text");
        Map<String, Object> asText = DocumentTextExtractor.extractText(fragment, "notes.txt", 0, 1000);
        assertThat(asText.get("text")).isEqualTo("<p>bold <b>text</b></p>");
        Map<String, Object> inFolder = DocumentTextExtractor.extractText(fragment, "site/page.html", 0, 1000);
        assertThat(inFolder.get("text")).isEqualTo("bold text");
    }

    @Test
    void officeMediaTypesWithDotsAreTreatedAsContentTypes() throws Exception {
        Path docx = DocumentSampleFiles.docx(workspace.resolve("hint.bin"));
        byte[] bytes = Files.readAllBytes(docx);
        Map<String, Object> extracted = DocumentTextExtractor.extractText(bytes,
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", 0, 1000);
        assertThat(extracted.get("text").toString()).contains("Quarterly Report");
    }

    @Test
    void metadataClipsLongPropertiesAndHidesParserInternals() throws Exception {
        Path page = Files.writeString(workspace.resolve("page.html"), "<html><head><title>" + "n".repeat(2_500) + "</title>"
                + "</head><body><p>Body</p></body></html>");
        Map<String, Object> metadata = DocumentTextExtractor.metadata(page);
        Map<?, ?> properties = (Map<?, ?>) metadata.get("properties");
        assertThat(metadata.get("title").toString()).hasSize(2_500);
        assertThat(properties.get("dc:title").toString()).hasSize(1_000);
        assertThat(properties.keySet()).noneMatch(name -> name.toString().startsWith("X-TIKA:"));
        assertThat(metadata.get("pageCount")).isNull();
    }

    @Test
    void emailListsAtMostTwoHundredAttachments() throws Exception {
        StringBuilder message = new StringBuilder("From: sender@example.com\r\nTo: reader@example.com\r\n"
                + "Subject: Many files\r\nMIME-Version: 1.0\r\n"
                + "Content-Type: multipart/mixed; boundary=\"part\"\r\n\r\n"
                + "--part\r\nContent-Type: text/plain\r\n\r\nSee attached.\r\n");
        for (int index = 0; index < 205; index++) {
            message.append("--part\r\nContent-Type: text/plain; name=\"file-").append(index).append(".txt\"\r\n")
                    .append("Content-Disposition: attachment; filename=\"file-").append(index)
                    .append(".txt\"\r\n\r\ncontent ").append(index).append("\r\n");
        }
        message.append("--part--\r\n");
        Path mail = Files.writeString(workspace.resolve("many.eml"), message);
        Map<String, Object> email = DocumentTextExtractor.email(mail, 0, 1_000);
        assertThat(email.get("subject")).isEqualTo("Many files");
        assertThat((List<?>) email.get("attachments")).hasSizeBetween(1, 200);
        assertThat(email.get("body").toString()).contains("See attached.").doesNotContain("content 204");
    }

    @Test
    void extractionStopsReadingOnceTheRequestedWindowIsFilled() throws Exception {
        byte[] longText = "word ".repeat(200_000).getBytes(StandardCharsets.UTF_8);
        Map<String, Object> window = DocumentTextExtractor.extractText(longText, "long.txt", 10, 50);
        assertThat(window.get("text").toString()).hasSize(50);
        assertThat(window.get("startChar")).isEqualTo(10);
        assertThat(window.get("truncated")).isEqualTo(true);
        assertThat(window.get("nextStartChar")).isEqualTo(60);
        Map<String, Object> beyond = DocumentTextExtractor.extractText(longText, "long.txt", 5_000, 50);
        assertThat(beyond.get("startChar")).isEqualTo(5_000);
        assertThat(beyond.get("text").toString()).hasSize(50);
    }

    private static void collectParserNames(Parser parser, List<String> names) {
        names.add(parser.getClass().getSimpleName());
        if (parser instanceof CompositeParser composite) {
            for (Parser child : composite.getAllComponentParsers()) collectParserNames(child, names);
        }
    }
}

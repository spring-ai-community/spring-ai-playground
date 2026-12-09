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

import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.tika.metadata.TikaCoreProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springaicommunity.playground.service.tool.runtime.DefaultToolSpecFixtures.FetchStub;
import org.springaicommunity.playground.service.tool.runtime.JsToolExecutor.JsExecutionResult;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentToolsTest {

    @TempDir
    Path workspace;

    @BeforeEach
    void seed() throws IOException {
        DocumentSampleFiles.seedWorkspace(workspace);
        Files.writeString(workspace.resolve("README.md"), "# README\n");
    }

    @Test
    void extractDocumentTextPagesThroughAWordFile() {
        Map<?, ?> first = ok("extractDocumentText", Map.of("path", "sample.docx", "maxChars", 16L));
        assertThat(first.get("text")).isEqualTo("Quarterly Report");
        assertThat(first.get("truncated")).isEqualTo(true);
        Map<?, ?> next = ok("extractDocumentText", Map.of("path", "sample.docx", "startChar", 17L, "maxChars", 7L));
        assertThat(next.get("text")).isEqualTo("Revenue");
        assertThat(failure("extractDocumentText", Map.of("path", "sample.docx", "maxChars", 0L)))
                .contains("maxChars must be a positive integer");
        assertThat(failure("extractDocumentText", Map.of("path", "../../etc/hosts"))).contains("path escapes base");
    }

    @Test
    void readPdfPagesReturnsTheRequestedRange() {
        Map<?, ?> pages = ok("readPdfPages", Map.of("path", "sample.pdf", "startPage", 2L, "endPage", 3L));
        assertThat(pages.get("title")).isEqualTo("Sample PDF");
        assertThat(pages.get("totalPages")).isEqualTo(3);
        assertThat(pages.get("text")).isEqualTo("Page 2 of the playground sample\nPage 3 of the playground sample");
        assertThat(pages.get("nextPage")).isNull();
        assertThat(failure("readPdfPages", Map.of("path", "sample.pdf", "startPage", 0L)))
                .contains("startPage must be a positive integer");
        assertThat(failure("readPdfPages", Map.of("path", "/etc/hosts"))).contains("path escapes base");
    }

    @Test
    void readSpreadsheetReturnsRowsOrHeaderKeyedRecords() {
        Map<?, ?> records = ok("readSpreadsheet", Map.of("path", "sample.xlsx", "header", true, "maxRows", 2L));
        assertThat(records.get("sheetNames")).isEqualTo(List.of("Sales", "Notes"));
        assertThat(records.get("records")).isEqualTo(List.of(
                Map.of("region", "Seoul", "amount", 1200L, "active", true),
                Map.of("region", "Busan", "amount", 800.5, "active", false)));
        Map<?, ?> notes = ok("readSpreadsheet", Map.of("path", "sample.xlsx", "sheetIndex", 1L));
        assertThat(notes.get("rows")).isEqualTo(List.of(List.of("memo")));
        assertThat(failure("readSpreadsheet", Map.of("path", "sample.xlsx", "sheet", "Nope")))
                .contains("no sheet named 'Nope'");
        assertThat(failure("readSpreadsheet", Map.of("path", "../x.xlsx"))).contains("path escapes base");
    }

    @Test
    void getDocumentMetadataSummarisesThePdf() throws IOException {
        Map<?, ?> meta = ok("getDocumentMetadata", Map.of("path", "sample.pdf"));
        assertThat(meta.get("contentType")).isEqualTo("application/pdf");
        assertThat(meta.get("title")).isEqualTo("Sample PDF");
        assertThat(meta.get("pageCount")).isEqualTo(3);
        assertThat(((Number) meta.get("size")).longValue()).isEqualTo(Files.size(workspace.resolve("sample.pdf")));
        assertThat(failure("getDocumentMetadata", Map.of("path", "missing.pdf"))).contains("missing.pdf");
    }

    @Test
    void getDocumentMetadataReportsTheWordCountWithoutTikaInternalKeys() throws IOException {
        try (XWPFDocument document = new XWPFDocument();
             OutputStream out = Files.newOutputStream(workspace.resolve("counted.docx"))) {
            document.createParagraph().createRun().setText("one two three");
            document.getProperties().getExtendedProperties().getUnderlyingProperties().setWords(3);
            document.write(out);
        }
        Map<?, ?> meta = ok("getDocumentMetadata", Map.of("path", "counted.docx"));
        assertThat(meta.get("wordCount")).isEqualTo(3);
        Map<?, ?> properties = (Map<?, ?>) meta.get("properties");
        assertThat(properties.get("meta:word-count")).isEqualTo("3");
        assertThat(properties.keySet())
                .noneMatch(key -> key.toString().startsWith(TikaCoreProperties.TIKA_META_PREFIX));
    }

    @Test
    void readEmailFileReturnsHeadersBodyAndAttachmentNames() {
        Map<?, ?> mail = ok("readEmailFile", Map.of("path", "sample.eml"));
        assertThat(mail.get("subject")).isEqualTo("Quarterly report");
        assertThat(mail.get("from")).isEqualTo("Alice Kim <alice@example.com>");
        assertThat(mail.get("to")).isEqualTo(List.of("Bob Lee <bob@example.com>"));
        assertThat(mail.get("body")).isEqualTo("Hello Bob, the numbers are attached.");
        assertThat(mail.get("attachments")).isEqualTo(List.of(Map.of("name", "q3.csv", "contentType", "text/csv")));
        assertThat(failure("readEmailFile", Map.of("path", "sample.eml", "startChar", -5L)))
                .contains("startChar must be a non-negative integer");
    }

    @Test
    void hashFileMatchesKnownDigests() throws IOException {
        Files.writeString(workspace.resolve("abc.txt"), "abc");
        Map<?, ?> sha = ok("hashFile", Map.of("path", "abc.txt"));
        assertThat(sha).isEqualTo(Map.of("path", "abc.txt", "algorithm", "SHA-256",
                "hex", "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", "size", 3L));
        assertThat(ok("hashFile", Map.of("path", "abc.txt", "algorithm", "md5")).get("hex"))
                .isEqualTo("900150983cd24fb0d6963f7d28e17f72");
        assertThat(ok("hashFile", Map.of("path", "abc.txt", "algorithm", "sha1")).get("algorithm")).isEqualTo("SHA-1");
        assertThat(failure("hashFile", Map.of("path", "abc.txt", "algorithm", "crc32"))).contains("algorithm must be");
        assertThat(failure("hashFile", Map.of("path", "../abc.txt"))).contains("path escapes base");
    }

    @Test
    void getImageMetadataReportsSizeAndGps() throws IOException {
        DocumentSampleFiles.jpegWithGps(workspace.resolve("photo.jpg"));
        Map<?, ?> png = ok("getImageMetadata", Map.of("path", "sample.png"));
        assertThat(png.get("format")).isEqualTo("PNG");
        assertThat(png.get("width")).isEqualTo(64);
        assertThat(png.get("gps")).isNull();
        Map<?, ?> photo = ok("getImageMetadata", Map.of("path", "photo.jpg"));
        assertThat(((Map<?, ?>) photo.get("gps")).get("latitude")).isEqualTo(37.55);
        assertThat(failure("getImageMetadata", Map.of("path", "../photo.jpg"))).contains("path escapes base");
    }

    @Test
    void resizeImageWritesAThumbnail() {
        Map<?, ?> resized = ok("resizeImage", Map.of("path", "sample.png", "dest", "thumbs/a.png", "maxSide", 32L));
        assertThat(resized.get("width")).isEqualTo(32);
        assertThat(resized.get("height")).isEqualTo(16);
        assertThat(workspace.resolve("thumbs/a.png")).exists();
        assertThat(failure("resizeImage", Map.of("path", "sample.png", "dest", "a.png", "maxSide", 0L)))
                .contains("maxSide must be an integer between 1 and 8192");
        assertThat(failure("resizeImage", Map.of("path", "sample.png", "dest", "../a.png", "maxSide", 8L)))
                .contains("writes are confined to the workspace");
    }

    @Test
    void listArchiveEntriesAndExtractArchiveRoundTrip() {
        Map<?, ?> listing = ok("listArchiveEntries", Map.of("path", "sample.zip", "maxEntries", 2L));
        assertThat(listing.get("totalEntries")).isEqualTo(3);
        assertThat((List<?>) listing.get("entries")).hasSize(2);
        assertThat(listing.get("truncated")).isEqualTo(true);
        Map<?, ?> extracted = ok("extractArchive", Map.of("path", "sample.zip", "destDir", "out"));
        assertThat(extracted.get("files")).isEqualTo(2L);
        assertThat(workspace.resolve("out/data.csv")).hasContent("id,name\n1,alice");
        assertThat(failure("extractArchive", Map.of("path", "sample.zip", "destDir", "out")))
                .contains("file already exists");
        assertThat(failure("extractArchive", Map.of("path", "sample.zip", "destDir", "../out")))
                .contains("writes are confined to the workspace");
    }

    @Test
    void extractArchiveRefusesZipSlip() throws IOException {
        DocumentSampleFiles.zipWithEntry(workspace.resolve("slip.zip"), "../evil.txt", "x");
        assertThat(failure("extractArchive", Map.of("path", "slip.zip", "destDir", "safe")))
                .contains("entry escapes the destination");
        assertThat(workspace.getParent().resolve("evil.txt")).doesNotExist();
    }

    @Test
    void createZipArchiveBundlesFiles() {
        Map<?, ?> zipped = ok("createZipArchive", Map.of("paths", List.of("README.md", "sample.png"), "dest", "b.zip"));
        assertThat(zipped.get("entries")).isEqualTo(2);
        Map<?, ?> listing = ok("listArchiveEntries", Map.of("path", "b.zip"));
        assertThat(listing.get("entries").toString()).contains("README.md", "sample.png");
        assertThat(failure("createZipArchive", Map.of("paths", List.of(), "dest", "b.zip")))
                .contains("paths must be a non-empty array");
        assertThat(failure("createZipArchive", Map.of("paths", List.of("README.md"), "dest", "../b.zip")))
                .contains("writes are confined to the workspace");
    }

    @Test
    void writeSpreadsheetCreatesAWorkbook() throws IOException {
        Map<?, ?> written = ok("writeSpreadsheet", DefaultToolSpecFixtures.testValueArguments("writeSpreadsheet"));
        assertThat(written.get("sheets")).isEqualTo(List.of("Scores"));
        assertThat(written.get("rows")).isEqualTo(3);
        try (InputStream in = Files.newInputStream(workspace.resolve("scores.xlsx"));
             Workbook workbook = WorkbookFactory.create(in)) {
            assertThat(workbook.getSheet("Scores").getRow(1).getCell(0).getStringCellValue()).isEqualTo("김민수");
            assertThat(workbook.getSheet("Scores").getRow(2).getCell(1).getNumericCellValue()).isEqualTo(78.5);
        }
        assertThat(failure("writeSpreadsheet", Map.of("path", "x.xlsx", "sheets", List.of(Map.of("name", "A")))))
                .contains("each sheet needs a string name and a rows array");
        assertThat(failure("writeSpreadsheet", Map.of("path", "wrapped.xlsx", "sheets", List.of(Map.of("name", "A",
                "rows", List.of(List.of(List.of("a.pdf", 1), List.of("b.pdf", 2))))))))
                .contains("is an array or object");
        assertThat(workspace.resolve("wrapped.xlsx")).doesNotExist();
    }

    @Test
    void writeWordDocumentCreatesADocx() throws IOException {
        Map<?, ?> written = ok("writeWordDocument", DefaultToolSpecFixtures.testValueArguments("writeWordDocument"));
        assertThat(written.get("blocks")).isEqualTo(4);
        try (InputStream in = Files.newInputStream(workspace.resolve("weekly.docx"));
             XWPFDocument document = new XWPFDocument(in)) {
            assertThat(document.getParagraphs().get(0).getText()).isEqualTo("주간 보고");
            assertThat(document.getTables()).hasSize(1);
        }
        assertThat(failure("writeWordDocument", Map.of("path", "x.docx", "blocks", List.of(Map.of("type", "quote")))))
                .contains("each block needs a type of heading");
    }

    @Test
    void createDirectoryMakesNestedFolders() {
        Map<?, ?> created = ok("createDirectory", Map.of("path", "a/b"));
        assertThat(created.get("ok")).isEqualTo(true);
        assertThat(workspace.resolve("a/b")).isDirectory();
        assertThat(failure("createDirectory", Map.of("path", "../escape"))).contains("writes are confined");
    }

    @Test
    void readTextFileDecodesCp949WhenAsked() throws IOException {
        Files.write(workspace.resolve("kr.csv"), "시도,인구\n서울,9411000\n".getBytes(Charset.forName("x-windows-949")));
        assertThat(DefaultToolSpecFixtures.run("readTextFile", Map.of("path", "kr.csv", "encoding", "CP949"), workspace)
                .result()).isEqualTo("시도,인구\n서울,9411000\n");
        assertThat(DefaultToolSpecFixtures.run("readTextFile", Map.of("path", "kr.csv", "encoding", "auto"), workspace)
                .result()).isEqualTo("시도,인구\n서울,9411000\n");
        assertThat(DefaultToolSpecFixtures.run("readTextFile", Map.of("path", "README.md"), workspace).result())
                .isEqualTo("# README\n");
        assertThat(failure("readTextFile", Map.of("path", "kr.csv", "encoding", "nope"))).contains("unsupported encoding");
    }

    @Test
    void fetchDocumentTextExtractsAFetchedDocument() {
        FetchStub stub = FetchStub.create()
                .text("^https://example\\.com/annual\\.html$",
                        "<html><body><h1>Annual report</h1><p>Revenue grew.</p></body></html>", "text/html")
                .respond("^https://example\\.com/files/notes\\.html$", 200, "<p>From the file name</p>",
                        "application/octet-stream")
                .status("^https://example\\.com/missing\\.pdf$", 404, "{}");
        JsExecutionResult result = DefaultToolSpecFixtures.runWithFetch("fetchDocumentText",
                Map.of("url", "https://example.com/annual.html"), stub);
        Map<?, ?> page = (Map<?, ?>) result.result();
        assertThat(page.get("success")).isEqualTo(true);
        assertThat(page.get("text")).isEqualTo("Annual report\nRevenue grew.");
        Map<?, ?> byName = (Map<?, ?>) DefaultToolSpecFixtures.runWithFetch("fetchDocumentText",
                Map.of("url", "https://example.com/files/notes.html"), stub).result();
        assertThat(byName.get("text")).isEqualTo("From the file name");
        Map<?, ?> missing = (Map<?, ?>) DefaultToolSpecFixtures.runWithFetch("fetchDocumentText",
                Map.of("url", "https://example.com/missing.pdf"), stub).result();
        assertThat(missing).isEqualTo(Map.of("success", false, "status", 404, "message", "download failed: HTTP 404"));
        JsExecutionResult invalid = DefaultToolSpecFixtures.runWithFetch("fetchDocumentText",
                Map.of("url", "ftp://example.com/a.pdf"), stub);
        assertThat(invalid.error()).contains("url must start with http:// or https://");
    }

    private Map<?, ?> ok(String name, Map<String, Object> arguments) {
        JsExecutionResult result = DefaultToolSpecFixtures.run(name, arguments, workspace);
        assertThat(result.isOk()).as("%s failed: %s", name, result.error()).isTrue();
        return (Map<?, ?>) result.result();
    }

    private String failure(String name, Map<String, Object> arguments) {
        JsExecutionResult result = DefaultToolSpecFixtures.run(name, arguments, workspace);
        assertThat(result.isOk()).as("%s should fail but returned %s", name, result.result()).isFalse();
        return result.error();
    }
}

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

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.SpreadsheetVersion;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.assertj.core.data.Offset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;

import static org.assertj.core.api.Assertions.assertThat;

class JsDocumentHelpersTest {

    @TempDir
    Path workspace;

    @BeforeEach
    void seed() throws IOException {
        DocumentSampleFiles.seedWorkspace(workspace);
    }

    @Test
    void docBytesHelperIsAlwaysInstalledButFileHelpersNeedPermissions() {
        Object withoutFiles = HostHelperScripts.value("""
                return [typeof safety.doc.extractTextFromBytes, typeof safety.doc.extractText,
                        typeof safety.image, typeof safety.archive];
                """, HostHelperScripts.NO_FILES, null);
        assertThat(withoutFiles).isEqualTo(List.of("function", "undefined", "undefined", "undefined"));
        Object readOnly = HostHelperScripts.value("""
                return [typeof safety.doc.extractText, typeof safety.doc.writeDocx, typeof safety.image.metadata,
                        typeof safety.image.resize, typeof safety.archive.list, typeof safety.archive.extract];
                """, HostHelperScripts.READ_ONLY, workspace);
        assertThat(readOnly).isEqualTo(List.of("function", "undefined", "function", "undefined", "function",
                "undefined"));
    }

    @Test
    void callingAFileHelperWithFileAccessOffSaysWhichModeItNeeds() {
        String readError = HostHelperScripts.error("return safety.doc.pdfInfo('sample.pdf');",
                HostHelperScripts.NO_FILES, null);
        assertThat(readError).isEqualTo("safety.doc.pdfInfo needs file access: set Filesystem mode to read "
                + "or read+write in this tool's sandbox.");

        String writeError = HostHelperScripts.error("return safety.doc.writeDocx('out.docx', []);",
                HostHelperScripts.READ_ONLY, workspace);
        assertThat(writeError).isEqualTo("safety.doc.writeDocx needs file access: set Filesystem mode to "
                + "read+write in this tool's sandbox.");

        assertThat(HostHelperScripts.run("return safety.doc.pdfInfo('sample.pdf');", HostHelperScripts.NO_FILES,
                null).debugInfo()).contains("[SECURITY] sandbox: file-access-off");
        assertThat(HostHelperScripts.run("return safety.archive.zip('out.zip', []);", HostHelperScripts.READ_ONLY,
                workspace).debugInfo()).contains("[SECURITY] sandbox: file-write-off");

        String unrelated = HostHelperScripts.error("return safety.doc.noSuchHelper();",
                HostHelperScripts.READ_WRITE, workspace);
        assertThat(unrelated).contains("noSuchHelper").doesNotContain("Filesystem mode");
    }

    @Test
    void extractTextReadsPdfDocxAndXlsx() {
        Map<?, ?> pdf = map("return safety.doc.extractText('sample.pdf');");
        assertThat(pdf.get("text").toString()).contains("Page 1 of the playground sample", "Page 3");
        assertThat(pdf.get("contentType")).isEqualTo("application/pdf");
        assertThat(pdf.get("truncated")).isEqualTo(false);
        Map<?, ?> docx = map("return safety.doc.extractText('sample.docx');");
        assertThat(docx.get("text").toString()).contains("Quarterly Report", "Revenue grew 12 percent", "Seoul");
        Map<?, ?> xlsx = map("return safety.doc.extractText('sample.xlsx');");
        assertThat(xlsx.get("text").toString()).contains("Sales", "Busan", "memo");
    }

    @Test
    void extractTextPagesWithStartCharAndMaxChars() {
        Map<?, ?> full = map("return safety.doc.extractText('sample.pdf');");
        String text = full.get("text").toString();
        Map<?, ?> first = map("return safety.doc.extractText('sample.pdf', { maxChars: 10 });");
        assertThat(first.get("text")).isEqualTo(text.substring(0, 10));
        assertThat(first.get("truncated")).isEqualTo(true);
        assertThat(first.get("nextStartChar")).isEqualTo(10);
        Map<?, ?> second = map("return safety.doc.extractText('sample.pdf', { startChar: 10, maxChars: 10 });");
        assertThat(second.get("text")).isEqualTo(text.substring(10, 20));
        Map<?, ?> beyond = map("return safety.doc.extractText('sample.pdf', { startChar: 100000 });");
        assertThat(beyond.get("text")).isEqualTo("");
        assertThat(beyond.get("nextStartChar")).isNull();
        assertThat(error("return safety.doc.extractText('sample.pdf', { maxChars: 0 });"))
                .contains("maxChars must be at least 1");
        assertThat(error("return safety.doc.extractText('sample.pdf', { startChar: -1 });"))
                .contains("startChar must be between 0");
    }

    @Test
    void extractTextRejectsPathEscapesAndOversizedFiles() throws IOException {
        assertThat(error("return safety.doc.extractText('../secret.pdf');")).contains("path escapes base");
        Path big = workspace.resolve("big.pdf");
        try (var channel = FileChannel.open(big, StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE)) {
            channel.position(HostHelperLimits.MAX_INPUT_BYTES);
            channel.write(ByteBuffer.wrap(new byte[] {1}));
        }
        assertThat(error("return safety.doc.extractText('big.pdf');"))
                .contains("limit is " + HostHelperLimits.MAX_INPUT_BYTES);
    }

    @Test
    void extractTextFromBytesAcceptsReadBytesAndTypedArrays() {
        Map<?, ?> fromFile = map("return safety.doc.extractTextFromBytes(safety.fs.readBytes('sample.docx'), "
                + "'sample.docx');");
        assertThat(fromFile.get("text").toString()).contains("Quarterly Report");
        Object html = HostHelperScripts.value("""
                const bytes = new TextEncoder().encode('<html><body><h1>Title</h1><p>Body text</p></body></html>');
                return safety.doc.extractTextFromBytes(bytes, 'text/html').text;
                """, HostHelperScripts.NO_FILES, null);
        assertThat(html.toString()).contains("Title", "Body text");
        assertThat(HostHelperScripts.error("return safety.doc.extractTextFromBytes('not bytes');",
                HostHelperScripts.NO_FILES, null)).contains("bytes must be");
    }

    @Test
    void metadataReportsCoreProperties() {
        Map<?, ?> pdf = map("return safety.doc.metadata('sample.pdf');");
        assertThat(pdf.get("title")).isEqualTo("Sample PDF");
        assertThat(pdf.get("author")).isEqualTo("Playground");
        assertThat(pdf.get("pageCount")).isEqualTo(3);
        Map<?, ?> docx = map("return safety.doc.metadata('sample.docx');");
        assertThat(docx.get("title")).isEqualTo("Sample DOCX");
        assertThat((Map<?, ?>) docx.get("properties")).isNotEmpty();
    }

    @Test
    void emailSeparatesHeadersBodyAndAttachments() {
        Map<?, ?> email = map("return safety.doc.email('sample.eml');");
        assertThat(email.get("subject")).isEqualTo("Quarterly report");
        assertThat(email.get("from")).isEqualTo("Alice Kim <alice@example.com>");
        assertThat(email.get("to")).isEqualTo(List.of("Bob Lee <bob@example.com>"));
        assertThat(email.get("cc")).isEqualTo(List.of("Carol Park <carol@example.com>"));
        assertThat(email.get("date")).isEqualTo("2025-11-03T01:00:00Z");
        assertThat(email.get("body")).isEqualTo("Hello Bob, the numbers are attached.");
        assertThat(email.get("attachments")).isEqualTo(List.of(Map.of("name", "q3.csv", "contentType", "text/csv")));
    }

    @Test
    void pdfInfoAndPdfTextPageThroughTheDocument() {
        Map<?, ?> info = map("return safety.doc.pdfInfo('sample.pdf');");
        assertThat(info.get("pages")).isEqualTo(3);
        assertThat(info.get("title")).isEqualTo("Sample PDF");
        assertThat(info.get("encrypted")).isEqualTo(false);
        Map<?, ?> second = map("return safety.doc.pdfText('sample.pdf', 2, 2);");
        assertThat(second.get("text")).isEqualTo("Page 2 of the playground sample");
        assertThat(second.get("nextPage")).isEqualTo(3);
        Map<?, ?> rest = map("return safety.doc.pdfText('sample.pdf', 2);");
        assertThat(rest.get("endPage")).isEqualTo(3);
        assertThat(rest.get("nextPage")).isNull();
        assertThat(error("return safety.doc.pdfText('sample.pdf', 9);")).contains("startPage must be between 1 and 3");
        assertThat(error("return safety.doc.pdfInfo('sample.docx');")).contains("cannot read PDF");
    }

    @Test
    void spreadsheetReturnsTypedRows() {
        Map<?, ?> sales = map("return safety.doc.spreadsheet('sample.xlsx');");
        assertThat(sales.get("sheetNames")).isEqualTo(List.of("Sales", "Notes"));
        assertThat(sales.get("sheet")).isEqualTo("Sales");
        assertThat(sales.get("rows")).isEqualTo(List.of(
                List.of("region", "amount", "active"),
                List.of("Seoul", 1200L, true),
                List.of("Busan", 800.5, false),
                Arrays.asList(null, 2000.5, null)));
        Map<?, ?> limited = map("return safety.doc.spreadsheet('sample.xlsx', 'Sales', 2);");
        assertThat((List<?>) limited.get("rows")).hasSize(2);
        assertThat(limited.get("truncated")).isEqualTo(true);
        Map<?, ?> notes = map("return safety.doc.spreadsheet('sample.xlsx', 1);");
        assertThat(notes.get("rows")).isEqualTo(List.of(List.of("memo")));
        assertThat(error("return safety.doc.spreadsheet('sample.xlsx', 'Missing');"))
                .contains("no sheet named 'Missing' (sheets: Sales, Notes)");
    }

    @Test
    void writeSpreadsheetRoundTripsThroughPoi() throws IOException {
        Map<?, ?> written = map("""
                return safety.doc.writeSpreadsheet('out/report.xlsx', [
                  { name: '요약', header: true, rows: [['name', 'score', 'pass'], ['kim', 91.5, true], ['=1+1', null, false]] },
                  { name: 'Empty', rows: [] }
                ]);
                """);
        assertThat(written.get("sheets")).isEqualTo(List.of("요약", "Empty"));
        try (InputStream in = Files.newInputStream(workspace.resolve("out/report.xlsx"));
             Workbook workbook = WorkbookFactory.create(in)) {
            assertThat(workbook.getSheetAt(0).getSheetName()).isEqualTo("요약");
            assertThat(workbook.getSheetAt(0).getRow(1).getCell(1).getNumericCellValue()).isEqualTo(91.5);
            assertThat(workbook.getSheetAt(0).getRow(2).getCell(0).getStringCellValue()).isEqualTo("=1+1");
            assertThat(workbook.getFontAt(workbook.getSheetAt(0).getRow(0).getCell(0).getCellStyle().getFontIndex())
                    .getBold()).isTrue();
        }
        assertThat(error("return safety.doc.writeSpreadsheet('bad.csv', [{ name: 'A', rows: [] }]);"))
                .contains("destination must end with .xlsx");
        assertThat(error("return safety.doc.writeSpreadsheet('dup.xlsx', [{ name: 'A', rows: [] }, "
                + "{ name: 'a', rows: [] }]);")).contains("duplicate sheet name");
        assertThat(error("return safety.doc.writeSpreadsheet('../escape.xlsx', [{ name: 'A', rows: [] }]);"))
                .contains("writes are confined to the workspace");
        assertThat(error("return safety.doc.writeSpreadsheet('x.xlsx', { A: [] });")).contains("sheets must be");
        assertThat(error("return safety.doc.writeSpreadsheet('wrapped.xlsx', "
                + "[{ name: 'A', rows: [[['a', 1], ['b', 2]]] }]);"))
                .contains("sheet 'A' row 1 column 1 is an array or object");
        assertThat(error("return safety.doc.writeSpreadsheet('object.xlsx', [{ name: 'A', rows: [[{ a: 1 }]] }]);"))
                .contains("a cell must be a string, number, boolean or null");
        assertThat(workspace.resolve("wrapped.xlsx")).doesNotExist();
    }

    @Test
    void writeDocxProducesHeadingsListsAndTables() throws IOException {
        Map<?, ?> written = map("""
                return safety.doc.writeDocx('memo.docx', [
                  { type: 'heading', text: '회의록', level: 1 },
                  { type: 'paragraph', text: 'First line\\nSecond line' },
                  { type: 'bullet', items: ['alpha', 'beta'] },
                  { type: 'numbered', items: ['one'] },
                  { type: 'table', rows: [['k', 'v'], ['a', 1]] }
                ]);
                """);
        assertThat(written.get("blocks")).isEqualTo(5);
        try (InputStream in = Files.newInputStream(workspace.resolve("memo.docx"));
             XWPFDocument document = new XWPFDocument(in)) {
            List<XWPFParagraph> paragraphs = document.getParagraphs();
            assertThat(paragraphs.get(0).getText()).isEqualTo("회의록");
            assertThat(paragraphs.get(0).getStyle()).isEqualTo("Heading1");
            assertThat(paragraphs.get(1).getText()).isEqualTo("First line\nSecond line");
            assertThat(paragraphs.get(2).getNumID()).isNotNull();
            assertThat(document.getTables().get(0).getRow(1).getCell(1).getText()).isEqualTo("1");
        }
        Map<?, ?> extracted = map("return safety.doc.extractText('memo.docx');");
        assertThat(extracted.get("text").toString()).contains("회의록", "alpha", "beta");
        assertThat(error("return safety.doc.writeDocx('table.docx', [{ type: 'table', rows: [[['a', 'b']]] }]);"))
                .contains("table row 1 column 1 is an array or object");
        assertThat(error("return safety.doc.writeDocx('memo.docx', [{ type: 'quote', text: 'x' }]);"))
                .contains("unknown block type 'quote'");
        assertThat(error("return safety.doc.writeDocx('memo.txt', [{ type: 'paragraph', text: 'x' }]);"))
                .contains("destination must end with .docx");
    }

    @Test
    void writeDocxRefusesTablesAboveTheCellLimits() {
        assertThat(error("return safety.doc.writeDocx('wide.docx', "
                + "[{ type: 'table', rows: [Array(600).fill('x')] }]);"))
                .contains("a table row can have at most " + HostHelperLimits.MAX_SPREADSHEET_COLUMNS + " cells");
        assertThat(error("return safety.doc.writeDocx('long.docx', "
                + "[{ type: 'table', rows: Array.from({ length: 6000 }, () => ['x']) }]);"))
                .contains("a table can have at most " + HostHelperLimits.MAX_SPREADSHEET_ROWS + " rows");
        assertThat(error("const rows = Array.from({ length: 2000 }, () => ['x']); rows[0] = Array(200).fill('y');"
                + " return safety.doc.writeDocx('skewed.docx', [{ type: 'table', rows }]);"))
                .contains("tables can have at most " + HostHelperLimits.MAX_WRITE_CELLS + " cells in total");
        assertThat(workspace.resolve("skewed.docx")).doesNotExist();
    }

    @Test
    void imageMetadataReadsDimensionsExifAndGps() throws IOException {
        DocumentSampleFiles.jpegWithGps(workspace.resolve("photo.jpg"));
        Map<?, ?> png = map("return safety.image.metadata('sample.png');");
        assertThat(png.get("format")).isEqualTo("PNG");
        assertThat(png.get("width")).isEqualTo(64);
        assertThat(png.get("height")).isEqualTo(32);
        assertThat(png.get("gps")).isNull();
        Map<?, ?> photo = map("return safety.image.metadata('photo.jpg');");
        assertThat(photo.get("format")).isEqualTo("JPEG");
        assertThat(((Map<?, ?>) photo.get("exif")).get("make")).isEqualTo("TestCam");
        Map<?, ?> gps = (Map<?, ?>) photo.get("gps");
        assertThat((Double) gps.get("latitude")).isCloseTo(37.55, Offset.offset(1e-6));
        assertThat((Double) gps.get("longitude")).isCloseTo(126.9667, Offset.offset(1e-4));
        assertThat(error("return safety.image.metadata('README.md');")).contains("not a regular file");
        Files.writeString(workspace.resolve("notes.txt"), "plain text");
        assertThat(error("return safety.image.metadata('notes.txt');")).contains("unsupported or unreadable image");
    }

    @Test
    void imageResizeKeepsAspectRatioAndNeverUpscales() throws IOException {
        Map<?, ?> resized = map("return safety.image.resize('sample.png', 'thumbs/small.jpg', 16);");
        assertThat(resized.get("width")).isEqualTo(16);
        assertThat(resized.get("height")).isEqualTo(8);
        assertThat(resized.get("format")).isEqualTo("jpeg");
        BufferedImage written = ImageIO.read(workspace.resolve("thumbs/small.jpg").toFile());
        assertThat(written.getWidth()).isEqualTo(16);
        Map<?, ?> unchanged = map("return safety.image.resize('sample.png', 'same.png', 4000, 'png');");
        assertThat(unchanged.get("width")).isEqualTo(64);
        assertThat(error("return safety.image.resize('sample.png', 'x.tiff', 10);")).contains("output format must be");
        assertThat(error("return safety.image.resize('sample.png', 'x.png', 0);")).contains("maxSide must be between");
        assertThat(error("return safety.image.resize('sample.png', '../x.png', 10);"))
                .contains("writes are confined to the workspace");
    }

    @Test
    void archiveListExtractAndZipRoundTrip() throws IOException {
        Map<?, ?> listing = map("return safety.archive.list('sample.zip');");
        assertThat(listing.get("format")).isEqualTo("zip");
        assertThat(listing.get("totalEntries")).isEqualTo(3);
        Map<?, ?> extracted = map("return safety.archive.extract('sample.zip', 'unzipped');");
        assertThat(extracted.get("files")).isEqualTo(2L);
        assertThat(workspace.resolve("unzipped/docs/readme.txt")).hasContent("hello archive");
        assertThat(error("return safety.archive.extract('sample.zip', 'unzipped');")).contains("file already exists");
        Map<?, ?> again = map("return safety.archive.extract('sample.zip', 'unzipped', { overwrite: true });");
        assertThat(again.get("files")).isEqualTo(2L);
        Map<?, ?> zipped = map("return safety.archive.zip(['unzipped', 'sample.png'], 'bundle/out.zip');");
        assertThat(zipped.get("entries")).isEqualTo(5);
        Map<?, ?> relisted = map("return safety.archive.list('bundle/out.zip');");
        assertThat(relisted.get("entries").toString()).contains("unzipped/docs/readme.txt", "sample.png");
        assertThat(error("return safety.archive.zip(['../outside'], 'x.zip');")).contains("path escapes base");
        assertThat(error("return safety.archive.zip(['README.md'], 'x.tar');")).contains("destination must end with .zip");
    }

    @Test
    void archiveExtractBlocksZipSlipAndEscapingDestinations() throws IOException {
        DocumentSampleFiles.zipWithEntry(workspace.resolve("slip.zip"), "../../evil.txt", "owned");
        assertThat(error("return safety.archive.extract('slip.zip', 'out');")).contains("entry escapes the destination");
        assertThat(workspace.resolve("out")).doesNotExist();
        assertThat(workspace.getParent().resolve("evil.txt")).doesNotExist();
        DocumentSampleFiles.zipWithEntry(workspace.resolve("absolute.zip"), "/tmp/evil.txt", "owned");
        assertThat(error("return safety.archive.extract('absolute.zip', 'out');")).contains("absolute path");
        assertThat(error("return safety.archive.extract('sample.zip', '../outside');"))
                .contains("writes are confined to the workspace");
    }

    @Test
    void archiveExtractStopsZipBombsAndCleansUp() throws IOException {
        DocumentSampleFiles.zipBomb(workspace.resolve("bomb.zip"), 8);
        assertThat(error("return safety.archive.extract('bomb.zip', 'bomb');")).contains("compression ratio exceeds");
        assertThat(workspace.resolve("bomb")).doesNotExist();
    }

    @Test
    void imageResizeRefusesImagesThatDeclareTooManyPixels() throws IOException {
        headerOnlyPng(workspace.resolve("huge.png"), 10_000, 10_000);
        Map<?, ?> metadata = map("return safety.image.metadata('huge.png');");
        assertThat(metadata.get("width")).isEqualTo(10_000);
        assertThat(metadata.get("height")).isEqualTo(10_000);
        assertThat(error("return safety.image.resize('huge.png', 'small.png', 16);"))
                .contains("image has 100000000 pixels, limit is " + HostHelperLimits.MAX_IMAGE_PIXELS);
        assertThat(workspace.resolve("small.png")).doesNotExist();
    }

    @Test
    void writeSpreadsheetEnforcesSheetNameAndSizeLimits() {
        assertThat(error("return safety.doc.writeSpreadsheet('none.xlsx', []);"))
                .contains("at least one sheet is required");
        assertThat(error("return safety.doc.writeSpreadsheet('many.xlsx', [...Array("
                + (HostHelperLimits.MAX_WRITE_SHEETS + 1)
                + ").keys()].map(index => ({ name: 'S' + index, rows: [] })));"))
                .contains("at most " + HostHelperLimits.MAX_WRITE_SHEETS + " sheets");
        assertThat(error("return safety.doc.writeSpreadsheet('long.xlsx', [{ name: 'n'.repeat(32), rows: [] }]);"))
                .contains("must be 1-31 characters");
        assertThat(error("return safety.doc.writeSpreadsheet('slash.xlsx', [{ name: 'a/b', rows: [] }]);"))
                .contains("sheet name 'a/b' must be 1-31 characters");
        assertThat(error("return safety.doc.writeSpreadsheet('wide.xlsx', [{ name: 'Wide', rows: [new Array("
                + (SpreadsheetVersion.EXCEL2007.getMaxColumns() + 1) + ").fill(1)] }]);"))
                .contains("too many columns in sheet 'Wide'");
        assertThat(error("return safety.doc.writeSpreadsheet('cells.xlsx', [{ name: 'Cells', rows: "
                + "Array.from({ length: 401 }, () => new Array(500).fill(0)) }]);"))
                .contains("at most " + HostHelperLimits.MAX_WRITE_CELLS + " cells per workbook");
        assertThat(error("return safety.doc.writeSpreadsheet('text.xlsx', [{ name: 'Text', rows: [['t'.repeat("
                + (SpreadsheetVersion.EXCEL2007.getMaxTextLength() + 1) + ")]] }]);"))
                .contains("a cell is longer than " + SpreadsheetVersion.EXCEL2007.getMaxTextLength() + " characters");
        for (String name : List.of("none.xlsx", "many.xlsx", "long.xlsx", "slash.xlsx", "wide.xlsx", "cells.xlsx",
                "text.xlsx")) {
            assertThat(workspace.resolve(name)).doesNotExist();
        }
    }

    @Test
    void spreadsheetReadCapsTheColumnCount() throws IOException {
        int columns = HostHelperLimits.MAX_SPREADSHEET_COLUMNS + 20;
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             OutputStream out = Files.newOutputStream(workspace.resolve("wide.xlsx"))) {
            Row row = workbook.createSheet("Wide").createRow(0);
            for (int column = 0; column < columns; column++) row.createCell(column).setCellValue(column);
            workbook.write(out);
        }
        Map<?, ?> wide = map("return safety.doc.spreadsheet('wide.xlsx');");
        assertThat(wide.get("columns")).isEqualTo(HostHelperLimits.MAX_SPREADSHEET_COLUMNS);
        assertThat((List<?>) ((List<?>) wide.get("rows")).get(0)).hasSize(HostHelperLimits.MAX_SPREADSHEET_COLUMNS);
    }

    @Test
    void writeDocxNeedsBetweenOneBlockAndTheBlockLimit() {
        assertThat(error("return safety.doc.writeDocx('empty.docx', []);")).contains("at least one block is required");
        assertThat(error("return safety.doc.writeDocx('long.docx', Array.from({ length: "
                + (HostHelperLimits.MAX_DOCX_BLOCKS + 1) + " }, () => ({ type: 'paragraph', text: 'line' })));"))
                .contains("at most " + HostHelperLimits.MAX_DOCX_BLOCKS + " blocks");
        assertThat(workspace.resolve("empty.docx")).doesNotExist();
        assertThat(workspace.resolve("long.docx")).doesNotExist();
    }

    @Test
    void writeHelpersRejectInputNestedTooDeeply() {
        String nested = "let cell = 'leaf'; for (let level = 0; level < " + (HostHelperLimits.MAX_VALUE_DEPTH + 4)
                + "; level++) cell = [cell];";
        assertThat(error(nested + "return safety.doc.writeSpreadsheet('deep.xlsx', [{ name: 'A', rows: [[cell]] }]);"))
                .contains("value nests deeper than " + HostHelperLimits.MAX_VALUE_DEPTH + " levels");
        assertThat(error(nested + "return safety.doc.writeDocx('deep.docx', [{ type: 'table', rows: [[cell]] }]);"))
                .contains("value nests deeper than " + HostHelperLimits.MAX_VALUE_DEPTH + " levels");
    }

    @Test
    void pdfTextRefusesEncryptedFilesAndReversedRanges() throws IOException {
        try (PDDocument document = new PDDocument()) {
            document.addPage(new PDPage());
            StandardProtectionPolicy policy = new StandardProtectionPolicy("owner", "secret", new AccessPermission());
            policy.setEncryptionKeyLength(128);
            document.protect(policy);
            document.save(workspace.resolve("locked.pdf").toFile());
        }
        assertThat(error("return safety.doc.pdfInfo('locked.pdf');")).contains("the PDF is password protected");
        assertThat(error("return safety.doc.pdfText('locked.pdf');")).contains("the PDF is password protected");
        assertThat(error("return safety.doc.pdfText('sample.pdf', 3, 2);"))
                .contains("endPage must not be before startPage");
    }

    @Test
    void pdfTextReturnsAtMostTheMaximumPagesPerCall() throws IOException {
        int totalPages = HostHelperLimits.MAX_PDF_PAGES_PER_CALL + 5;
        DocumentSampleFiles.pdf(workspace.resolve("long.pdf"), totalPages);
        Map<?, ?> pages = map("return safety.doc.pdfText('long.pdf', 1, " + totalPages + ");");
        assertThat(pages.get("endPage")).isEqualTo(HostHelperLimits.MAX_PDF_PAGES_PER_CALL);
        assertThat(pages.get("nextPage")).isEqualTo(HostHelperLimits.MAX_PDF_PAGES_PER_CALL + 1);
        assertThat(pages.get("totalPages")).isEqualTo(totalPages);
    }

    @Test
    void imageResizeRejectsFilesThatAreNotImagesAndBadArguments() throws IOException {
        Files.writeString(workspace.resolve("notes.txt"), "plain text, not pixels");
        assertThat(error("return safety.image.resize('notes.txt', 'notes.png', 32);"))
                .contains("unsupported or unreadable image");
        assertThat(error("return safety.image.metadata('notes.txt');")).contains("safety.image.metadata");
        assertThat(error("return safety.image.resize('sample.png', 'thumb.webp', 32);"))
                .contains("output format must be png, jpeg, gif or bmp (got 'webp')");
        assertThat(error("return safety.image.resize('sample.png', 'thumb.png');"))
                .contains("maxSide must be between 1 and " + HostHelperLimits.MAX_RESIZE_SIDE);
        assertThat(error("return safety.image.resize('sample.png', 'thumb.png', "
                + (HostHelperLimits.MAX_RESIZE_SIDE + 1) + ");"))
                .contains("maxSide must be between 1 and " + HostHelperLimits.MAX_RESIZE_SIDE);
        assertThat(error("return safety.image.resize('sample.png', 'thumb.png', 12.5);"))
                .contains("maxSide must be an integer");
        assertThat(error("return safety.image.resize('sample.png', '../thumb.png', 32);"))
                .contains("writes are confined to the workspace");
        assertThat(workspace.resolve("notes.png")).doesNotExist();
        assertThat(workspace.resolve("thumb.webp")).doesNotExist();
        assertThat(workspace.resolve("thumb.png")).doesNotExist();
    }

    @Test
    void imageResizeWritesGifBmpAndAnExplicitFormat() throws IOException {
        assertThat(map("return safety.image.resize('sample.png', 'out/small.gif', 16);").get("format"))
                .isEqualTo("gif");
        assertThat(map("return safety.image.resize('sample.png', 'out/small.bmp', 16);").get("format"))
                .isEqualTo("bmp");
        Map<?, ?> explicit = map("return safety.image.resize('sample.png', 'out/small.dat', 16, 'JPG');");
        assertThat(explicit.get("format")).isEqualTo("jpeg");
        for (String name : List.of("small.gif", "small.bmp", "small.dat")) {
            BufferedImage written = ImageIO.read(workspace.resolve("out").resolve(name).toFile());
            assertThat(written.getWidth()).isEqualTo(16);
            assertThat(written.getHeight()).isEqualTo(8);
        }
    }

    @Test
    void pagingOptionsAreBoundedAndMustBeIntegers() {
        assertThat(error("return safety.doc.extractText('sample.pdf', { startChar: "
                + (HostHelperLimits.MAX_TEXT_OFFSET + 1) + " });"))
                .contains("startChar must be between 0 and " + HostHelperLimits.MAX_TEXT_OFFSET);
        assertThat(error("return safety.doc.extractText('sample.pdf', { startChar: 1.5 });"))
                .contains("startChar must be an integer");
        assertThat(error("return safety.doc.extractText('sample.pdf', { maxChars: 'many' });"))
                .contains("maxChars must be an integer");
        assertThat(error("return safety.doc.email('sample.eml', { startChar: -5 });"))
                .contains("startChar must be between 0");
        Map<?, ?> clamped = map("return safety.doc.extractText('sample.pdf', { maxChars: "
                + (HostHelperLimits.MAX_TEXT_CHARS * 10) + " });");
        assertThat(clamped.get("truncated")).isEqualTo(false);
        Map<?, ?> atLimit = map("return safety.doc.extractText('sample.pdf', { startChar: "
                + HostHelperLimits.MAX_TEXT_OFFSET + " });");
        assertThat(atLimit.get("text")).isEqualTo("");
        assertThat(error("return safety.doc.pdfText('sample.pdf', 1.5);")).contains("startPage must be an integer");
        assertThat(error("return safety.doc.spreadsheet('sample.xlsx', 0, 'all');"))
                .contains("maxRows must be an integer");
    }

    @Test
    void extractTextFromBytesNeedsBytesWithinTheInputLimit() {
        assertThat(HostHelperScripts.error("return safety.doc.extractTextFromBytes();", HostHelperScripts.NO_FILES,
                null)).contains("bytes is required");
        assertThat(HostHelperScripts.error("return safety.doc.extractTextFromBytes(new Uint8Array("
                + (HostHelperLimits.MAX_INPUT_BYTES + 1) + "));", HostHelperScripts.NO_FILES, null))
                .contains("limit is " + HostHelperLimits.MAX_INPUT_BYTES);
    }

    @Test
    void archiveZipNeedsAnArrayOfStringPathsInsideTheWorkspace() {
        assertThat(error("return safety.archive.zip('sample.pdf', 'out.zip');"))
                .contains("paths must be an array of strings");
        assertThat(error("return safety.archive.zip(['sample.pdf', 7], 'out.zip');"))
                .contains("paths must contain only strings");
        assertThat(error("return safety.archive.zip([], 'out.zip');")).contains("at least one path is required");
        assertThat(error("return safety.archive.zip(['absent.txt'], 'out.zip');")).contains("path does not exist");
        assertThat(error("return safety.archive.zip(['../outside.txt'], 'out.zip');")).contains("path escapes base");
        assertThat(error("return safety.archive.zip(['sample.pdf']);")).contains("dest is required");
        assertThat(error("return safety.archive.extract('sample.zip');")).contains("destDir is required");
        assertThat(workspace.resolve("out.zip")).doesNotExist();
    }

    @Test
    void spreadsheetReadsDatesFormulasErrorsAndLegacyWorkbooks() throws IOException {
        try (HSSFWorkbook workbook = new HSSFWorkbook();
             OutputStream fileOutput = Files.newOutputStream(workspace.resolve("legacy.xls"))) {
            Sheet sheet = workbook.createSheet("Legacy");
            CellStyle dateStyle = workbook.createCellStyle();
            dateStyle.setDataFormat(workbook.createDataFormat().getFormat("yyyy-mm-dd hh:mm"));
            Row row = sheet.createRow(2);
            Cell day = row.createCell(0);
            day.setCellValue(LocalDateTime.of(2026, 3, 4, 0, 0));
            day.setCellStyle(dateStyle);
            Cell moment = row.createCell(1);
            moment.setCellValue(LocalDateTime.of(2026, 3, 4, 9, 30));
            moment.setCellStyle(dateStyle);
            row.createCell(2).setCellFormula("1+2");
            row.createCell(3).setCellErrorValue(FormulaError.DIV0.getCode());
            row.createCell(4).setCellValue(0.25);
            workbook.getCreationHelper().createFormulaEvaluator().evaluateAll();
            workbook.write(fileOutput);
        }
        Map<?, ?> legacy = map("return safety.doc.spreadsheet('legacy.xls');");
        assertThat(legacy.get("sheet")).isEqualTo("Legacy");
        assertThat(legacy.get("startRow")).isEqualTo(3);
        assertThat(legacy.get("totalRows")).isEqualTo(1);
        assertThat(legacy.get("rows")).isEqualTo(List.of(
                List.of("2026-03-04", "2026-03-04T09:30", 3L, "#DIV/0!", 0.25)));
    }

    @Test
    void spreadsheetRejectsUnreadableFilesAndUnknownSheetSelectors() throws IOException {
        Files.writeString(workspace.resolve("notes.xlsx"), "this is not a workbook");
        assertThat(error("return safety.doc.spreadsheet('notes.xlsx');"))
                .contains("cannot read spreadsheet (xlsx or xls expected)");
        assertThat(error("return safety.doc.spreadsheet('sample.xlsx', 2);"))
                .contains("sheet index 2 out of range (0..1)");
        assertThat(error("return safety.doc.spreadsheet('sample.xlsx', -1);"))
                .contains("sheet index -1 out of range (0..1)");
        assertThat(error("return safety.doc.spreadsheet('sample.xlsx', true);"))
                .contains("sheet must be a sheet name or a 0-based index");
        Map<?, ?> clamped = map("return safety.doc.spreadsheet('sample.xlsx', 'Sales', 999999);");
        assertThat((List<?>) clamped.get("rows")).hasSize(4);
        assertThat(clamped.get("truncated")).isEqualTo(false);
    }

    @Test
    void writeSpreadsheetValidatesEachSheetEntryAndFreezesTheHeaderRow() throws IOException {
        assertThat(error("return safety.doc.writeSpreadsheet('bad.xlsx', ['Sales']);"))
                .contains("each sheet must be { name: string, rows: array of arrays, header?: boolean }");
        assertThat(error("return safety.doc.writeSpreadsheet('bad.xlsx', [{ rows: [] }]);"))
                .contains("each sheet must be");
        assertThat(error("return safety.doc.writeSpreadsheet('bad.xlsx', [{ name: 'A', rows: 'x' }]);"))
                .contains("each sheet must be");
        assertThat(error("return safety.doc.writeSpreadsheet('bad.xlsx', [{ name: 'A', rows: ['flat'] }]);"))
                .contains("each row must be an array of cell values");
        assertThat(error("return safety.doc.writeSpreadsheet('bad.xlsx');")).contains("sheets must be an array");
        assertThat(workspace.resolve("bad.xlsx")).doesNotExist();
        map("return safety.doc.writeSpreadsheet('frozen.xlsx', "
                + "[{ name: 'Frozen', header: true, rows: [['id'], [1]] }, { name: 'Loose', rows: [['id']] }]);");
        try (InputStream fileInput = Files.newInputStream(workspace.resolve("frozen.xlsx"));
             Workbook workbook = WorkbookFactory.create(fileInput)) {
            assertThat(workbook.getSheet("Frozen").getPaneInformation().getHorizontalSplitPosition())
                    .isEqualTo((short) 1);
            assertThat(workbook.getSheet("Loose").getPaneInformation()).isNull();
        }
    }

    @Test
    void writeDocxValidatesEachBlock() {
        assertThat(error("return safety.doc.writeDocx('bad.docx', { type: 'paragraph', text: 'x' });"))
                .contains("blocks must be an array");
        assertThat(error("return safety.doc.writeDocx('bad.docx', ['paragraph']);"))
                .contains("each block needs a string type");
        assertThat(error("return safety.doc.writeDocx('bad.docx', [{ text: 'x' }]);"))
                .contains("each block needs a string type");
        assertThat(error("return safety.doc.writeDocx('bad.docx', [{ type: 'heading' }]);"))
                .contains("heading block needs a string text");
        assertThat(error("return safety.doc.writeDocx('bad.docx', [{ type: 'paragraph', text: 5 }]);"))
                .contains("paragraph block needs a string text");
        assertThat(error("return safety.doc.writeDocx('bad.docx', [{ type: 'heading', text: 'x', level: 7 }]);"))
                .contains("heading level must be 1-6");
        assertThat(error("return safety.doc.writeDocx('bad.docx', [{ type: 'heading', text: 'x', level: 0 }]);"))
                .contains("heading level must be 1-6");
        assertThat(error("return safety.doc.writeDocx('bad.docx', [{ type: 'heading', text: 'x', level: 2.5 }]);"))
                .contains("heading level must be 1-6");
        assertThat(error("return safety.doc.writeDocx('bad.docx', [{ type: 'heading', text: 'x', level: '2' }]);"))
                .contains("heading level must be 1-6");
        assertThat(error("return safety.doc.writeDocx('bad.docx', [{ type: 'table' }]);"))
                .contains("table block needs rows (array of arrays)");
        assertThat(error("return safety.doc.writeDocx('bad.docx', [{ type: 'table', rows: ['flat'] }]);"))
                .contains("each table row must be an array");
        assertThat(error("return safety.doc.writeDocx('bad.docx', [{ type: 'bullet' }]);"))
                .contains("bullet block needs a string text");
        assertThat(workspace.resolve("bad.docx")).doesNotExist();
    }

    @Test
    void writeDocxDefaultsTheHeadingLevelAndAcceptsASingleListItemAsText() throws IOException {
        map("""
                return safety.doc.writeDocx('levels.docx', [
                  { type: 'heading', text: 'Top' },
                  { type: 'heading', text: 'Deep', level: 6 },
                  { type: 'bullet', text: 'only item' },
                  { type: 'numbered', items: [1, null, true] },
                  { type: 'table', header: false, rows: [['plain', null]] }
                ]);
                """);
        try (InputStream fileInput = Files.newInputStream(workspace.resolve("levels.docx"));
             XWPFDocument document = new XWPFDocument(fileInput)) {
            List<XWPFParagraph> paragraphs = document.getParagraphs();
            assertThat(paragraphs.get(0).getStyle()).isEqualTo("Heading1");
            assertThat(paragraphs.get(1).getStyle()).isEqualTo("Heading6");
            assertThat(paragraphs.get(2).getText()).isEqualTo("only item");
            assertThat(paragraphs.get(2).getNumID()).isNotNull();
            assertThat(paragraphs.subList(3, 6)).extracting(XWPFParagraph::getText)
                    .containsExactly("1", "", "true");
            assertThat(paragraphs.get(3).getNumID()).isNotEqualTo(paragraphs.get(2).getNumID());
            assertThat(document.getTables().get(0).getRow(0).getCell(1).getText()).isEmpty();
        }
    }

    @Test
    void imageMetadataReportsCameraDetailsAndAltitudeBelowSeaLevel() throws IOException {
        DocumentSampleFiles.jpegWithCameraDetailsBelowSeaLevel(workspace.resolve("dive.jpg"));
        Map<?, ?> photo = map("return safety.image.metadata('dive.jpg');");
        Map<?, ?> exif = (Map<?, ?>) photo.get("exif");
        assertThat(exif.get("make")).isEqualTo("TestCam");
        assertThat(exif.get("orientation")).isEqualTo(6);
        assertThat(exif.get("iso")).isEqualTo(200);
        assertThat(exif.get("dateTimeOriginal")).isEqualTo("2026:03:04 09:30:00");
        assertThat(exif.get("model")).isNull();
        assertThat(exif.get("lensModel")).isNull();
        Map<?, ?> gps = (Map<?, ?>) photo.get("gps");
        assertThat((Double) gps.get("altitude")).isCloseTo(-123.5, Offset.offset(1e-9));
        assertThat(gps.get("timestamp")).isNull();
        assertThat(photo.get("width")).isEqualTo(40);
        assertThat(photo.get("mimeType")).isEqualTo("image/jpeg");
    }

    private static void headerOnlyPng(Path target, int width, int height) throws IOException {
        ByteBuffer header = ByteBuffer.allocate(13).putInt(width).putInt(height).put(new byte[] {8, 2, 0, 0, 0});
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        png.write(new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'});
        pngChunk(png, "IHDR", header.array());
        pngChunk(png, "IEND", new byte[0]);
        Files.write(target, png.toByteArray());
    }

    private static void pngChunk(ByteArrayOutputStream png, String type, byte[] data) {
        byte[] typeBytes = type.getBytes(StandardCharsets.US_ASCII);
        CRC32 checksum = new CRC32();
        checksum.update(typeBytes);
        checksum.update(data);
        png.writeBytes(ByteBuffer.allocate(4).putInt(data.length).array());
        png.writeBytes(typeBytes);
        png.writeBytes(data);
        png.writeBytes(ByteBuffer.allocate(4).putInt((int) checksum.getValue()).array());
    }

    private Map<?, ?> map(String code) {
        return (Map<?, ?>) HostHelperScripts.value(code, HostHelperScripts.READ_WRITE, workspace);
    }

    private String error(String code) {
        return HostHelperScripts.error(code, HostHelperScripts.READ_WRITE, workspace);
    }
}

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
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PdfDocumentsTest {

    private static final String HELPER = "safety.doc.pdfText";
    private static final int LINES_PER_PAGE = 60;
    private static final String LINE = "0123456789".repeat(9);

    @TempDir
    Path workspace;

    @Test
    void textIsClippedAtTheCharacterLimitAndFlaggedAsTruncated() throws IOException {
        int pages = HostHelperLimits.MAX_TEXT_CHARS / (LINES_PER_PAGE * LINE.length()) + 2;
        Path dense = densePdf(workspace.resolve("dense.pdf"), pages);
        Map<String, Object> clipped = PdfDocuments.text(dense, 1, pages, HELPER);
        assertThat(clipped.get("text").toString()).hasSize(HostHelperLimits.MAX_TEXT_CHARS);
        assertThat(clipped.get("truncated")).isEqualTo(true);
        assertThat(clipped.get("endPage")).isEqualTo(pages);
        assertThat(clipped.get("nextPage")).isNull();
        Map<String, Object> onePage = PdfDocuments.text(dense, 2, 2, HELPER);
        assertThat(onePage.get("truncated")).isEqualTo(false);
        assertThat(onePage.get("nextPage")).isEqualTo(3);
        assertThat(onePage.get("text").toString()).startsWith(LINE);
    }

    @Test
    void aDocumentWithoutPagesYieldsEmptyText() throws IOException {
        Path empty = workspace.resolve("empty.pdf");
        try (PDDocument document = new PDDocument()) {
            document.save(empty.toFile());
        }
        Map<String, Object> text = PdfDocuments.text(empty, null, null, HELPER);
        assertThat(text.get("text")).isEqualTo("");
        assertThat(text.get("totalPages")).isEqualTo(0);
        assertThat(text.get("truncated")).isEqualTo(false);
        assertThat(text.get("nextPage")).isNull();
        assertThat(PdfDocuments.info(empty, HELPER).get("pages")).isEqualTo(0);
    }

    @Test
    void pageRangesOutsideTheDocumentAndUnreadableFilesAreRejected() throws IOException {
        Path sample = DocumentSampleFiles.pdf(workspace.resolve("sample.pdf"), 3);
        assertThatThrownBy(() -> PdfDocuments.text(sample, 4, null, HELPER))
                .isInstanceOfSatisfying(JsHelperException.class,
                        error -> assertThat(error.reason()).isEqualTo("invalid-start-page"))
                .hasMessageContaining("startPage must be between 1 and 3");
        assertThatThrownBy(() -> PdfDocuments.text(sample, 0, null, HELPER))
                .isInstanceOf(JsHelperException.class).hasMessageContaining("startPage must be between 1 and 3");
        assertThatThrownBy(() -> PdfDocuments.text(sample, 3, 2, HELPER))
                .isInstanceOfSatisfying(JsHelperException.class,
                        error -> assertThat(error.reason()).isEqualTo("invalid-end-page"));
        assertThat(PdfDocuments.text(sample, 2, 99, HELPER).get("endPage")).isEqualTo(3);
        Path notPdf = Files.writeString(workspace.resolve("notes.pdf"), "plain text");
        assertThatThrownBy(() -> PdfDocuments.info(notPdf, HELPER))
                .isInstanceOfSatisfying(JsHelperException.class,
                        error -> assertThat(error.reason()).isEqualTo("not-a-pdf"))
                .hasMessageContaining("cannot read PDF");
    }

    private static Path densePdf(Path target, int pages) throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.COURIER);
            for (int page = 0; page < pages; page++) {
                PDPage pdfPage = new PDPage();
                document.addPage(pdfPage);
                try (PDPageContentStream content = new PDPageContentStream(document, pdfPage)) {
                    content.beginText();
                    content.setFont(font, 6);
                    content.setLeading(12);
                    content.newLineAtOffset(30, 760);
                    for (int line = 0; line < LINES_PER_PAGE; line++) {
                        content.showText(LINE);
                        content.newLine();
                    }
                    content.endText();
                }
            }
            document.save(target.toFile());
        }
        return target;
    }
}

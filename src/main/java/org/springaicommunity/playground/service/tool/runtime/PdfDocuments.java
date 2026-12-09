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

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.Map;

final class PdfDocuments {

    private static final int DEFAULT_PAGES_PER_CALL = 20;

    private PdfDocuments() {}

    static Map<String, Object> info(Path file, String helper) throws IOException {
        try (PDDocument document = load(file, helper)) {
            PDDocumentInformation information = document.getDocumentInformation();
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("pages", document.getNumberOfPages());
            result.put("encrypted", document.isEncrypted());
            result.put("version", String.valueOf(document.getVersion()));
            result.put("title", information.getTitle());
            result.put("author", information.getAuthor());
            result.put("subject", information.getSubject());
            result.put("keywords", information.getKeywords());
            result.put("creator", information.getCreator());
            result.put("producer", information.getProducer());
            result.put("created", isoOrNull(information.getCreationDate()));
            result.put("modified", isoOrNull(information.getModificationDate()));
            return result;
        }
    }

    static Map<String, Object> text(Path file, Integer startPage, Integer endPage, String helper) throws IOException {
        try (PDDocument document = load(file, helper)) {
            int totalPages = document.getNumberOfPages();
            int first = startPage == null ? 1 : startPage;
            if (first < 1 || first > Math.max(totalPages, 1)) {
                throw HostHelperSupport.invalid(helper, "invalid-start-page",
                        "startPage must be between 1 and " + totalPages);
            }
            int requestedLast = endPage == null ? first + DEFAULT_PAGES_PER_CALL - 1 : endPage;
            if (requestedLast < first) {
                throw HostHelperSupport.invalid(helper, "invalid-end-page", "endPage must not be before startPage");
            }
            int last = Math.min(Math.min(requestedLast, first + HostHelperLimits.MAX_PDF_PAGES_PER_CALL - 1),
                    totalPages);
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            stripper.setStartPage(first);
            stripper.setEndPage(last);
            String text = totalPages == 0 ? "" : stripper.getText(document).strip();
            boolean clipped = text.length() > HostHelperLimits.MAX_TEXT_CHARS;
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("text", clipped ? text.substring(0, HostHelperLimits.MAX_TEXT_CHARS) : text);
            result.put("startPage", first);
            result.put("endPage", last);
            result.put("totalPages", totalPages);
            result.put("truncated", clipped);
            result.put("nextPage", last < totalPages ? last + 1 : null);
            return result;
        }
    }

    private static PDDocument load(Path file, String helper) throws IOException {
        HostHelperSupport.checkFileSize(helper, file, HostHelperLimits.MAX_INPUT_BYTES);
        try {
            return Loader.loadPDF(file.toFile());
        } catch (InvalidPasswordException e) {
            throw HostHelperSupport.invalid(helper, "encrypted", "the PDF is password protected");
        } catch (IOException e) {
            throw HostHelperSupport.invalid(helper, "not-a-pdf", "cannot read PDF: " + e.getMessage());
        }
    }

    private static String isoOrNull(Calendar calendar) {
        return calendar == null ? null : calendar.toInstant().toString();
    }
}

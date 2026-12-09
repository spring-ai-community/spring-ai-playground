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

import org.apache.tika.exception.TikaException;
import org.apache.tika.exception.WriteLimitReachedException;
import org.apache.tika.extractor.EmbeddedDocumentExtractor;
import org.apache.tika.io.TikaInputStream;
import org.apache.tika.metadata.HttpHeaders;
import org.apache.tika.metadata.Message;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.metadata.Office;
import org.apache.tika.metadata.PagedText;
import org.apache.tika.metadata.TikaCoreProperties;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.parser.Parser;
import org.apache.tika.parser.pdf.OcrConfig;
import org.apache.tika.parser.pdf.PDFParserConfig;
import org.apache.tika.sax.BodyContentHandler;
import org.apache.tika.sax.WriteOutContentHandler;
import org.springaicommunity.playground.service.util.TikaParsers;
import org.xml.sax.ContentHandler;
import org.xml.sax.SAXException;

import java.io.IOException;
import java.io.StringWriter;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Pattern;

final class DocumentTextExtractor {

    record Parsed(String text, boolean limitReached, Metadata metadata, List<Map<String, Object>> attachments) {}

    private static final Supplier<AutoDetectParser> PARSER_WITHOUT_EXTERNAL_PROGRAMS =
            TikaParsers.excluding(TikaParsers.OCR_PARSER);
    private static final int METADATA_TEXT_LIMIT = 100_000;
    private static final int MAX_ATTACHMENTS = 200;
    private static final int MAX_PROPERTIES = 200;
    private static final int MAX_PROPERTY_CHARS = 1_000;
    private static final Pattern TRAILING_SPACES = Pattern.compile("[ \\t\\x0B\\f\\u00A0]+\\n");
    private static final Pattern BLANK_RUNS = Pattern.compile("\\n{3,}");
    private static final Set<String> MEDIA_TOP_LEVEL_TYPES = Set.of("application", "text", "image", "audio",
            "video", "message", "multipart", "font", "model");

    private DocumentTextExtractor() {}

    static Parser parser() {
        return PARSER_WITHOUT_EXTERNAL_PROGRAMS.get();
    }

    static Map<String, Object> extractText(Path file, int startChar, int maxChars)
            throws IOException, SAXException, TikaException {
        Metadata metadata = new Metadata();
        try (TikaInputStream input = TikaInputStream.get(file, metadata)) {
            return page(parse(input, metadata, rawLimit(startChar, maxChars), true), startChar, maxChars);
        }
    }

    static Map<String, Object> extractText(byte[] bytes, String hint, int startChar, int maxChars)
            throws IOException, SAXException, TikaException {
        Metadata metadata = new Metadata();
        applyHint(metadata, hint);
        try (TikaInputStream input = TikaInputStream.get(bytes)) {
            return page(parse(input, metadata, rawLimit(startChar, maxChars), true), startChar, maxChars);
        }
    }

    static Map<String, Object> metadata(Path file) throws IOException, SAXException, TikaException {
        Metadata metadata = new Metadata();
        Parsed parsed;
        try (TikaInputStream input = TikaInputStream.get(file, metadata)) {
            parsed = parse(input, metadata, METADATA_TEXT_LIMIT, false);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("contentType", parsed.metadata().get(HttpHeaders.CONTENT_TYPE));
        result.put("title", parsed.metadata().get(TikaCoreProperties.TITLE));
        result.put("author", parsed.metadata().get(TikaCoreProperties.CREATOR));
        result.put("subject", parsed.metadata().get(TikaCoreProperties.SUBJECT));
        result.put("created", parsed.metadata().get(TikaCoreProperties.CREATED));
        result.put("modified", parsed.metadata().get(TikaCoreProperties.MODIFIED));
        result.put("language", parsed.metadata().get(TikaCoreProperties.LANGUAGE));
        result.put("pageCount", integerOrNull(parsed.metadata().get(PagedText.N_PAGES)));
        result.put("wordCount", integerOrNull(parsed.metadata().get(Office.WORD_COUNT)));
        result.put("attachments", parsed.attachments());
        result.put("properties", properties(parsed.metadata()));
        return result;
    }

    static Map<String, Object> email(Path file, int startChar, int maxChars)
            throws IOException, SAXException, TikaException {
        Metadata metadata = new Metadata();
        Parsed parsed;
        try (TikaInputStream input = TikaInputStream.get(file, metadata)) {
            parsed = parse(input, metadata, rawLimit(startChar, maxChars), false);
        }
        Metadata headers = parsed.metadata();
        Map<String, Object> result = new LinkedHashMap<>();
        String subject = headers.get(TikaCoreProperties.SUBJECT);
        result.put("subject", subject != null ? subject : headers.get(TikaCoreProperties.TITLE));
        result.put("from", headers.get(Message.MESSAGE_FROM));
        result.put("to", Arrays.asList(headers.getValues(Message.MESSAGE_TO)));
        result.put("cc", Arrays.asList(headers.getValues(Message.MESSAGE_CC)));
        result.put("bcc", Arrays.asList(headers.getValues(Message.MESSAGE_BCC)));
        result.put("date", headers.get(TikaCoreProperties.CREATED));
        result.put("contentType", headers.get(HttpHeaders.CONTENT_TYPE));
        Map<String, Object> body = page(parsed, startChar, maxChars);
        result.put("body", body.get("text"));
        result.put("startChar", body.get("startChar"));
        result.put("endChar", body.get("endChar"));
        result.put("truncated", body.get("truncated"));
        result.put("nextStartChar", body.get("nextStartChar"));
        result.put("attachments", parsed.attachments());
        return result;
    }

    private static Parsed parse(TikaInputStream input, Metadata metadata, int rawLimit, boolean parseEmbedded)
            throws IOException, SAXException, TikaException {
        StringWriter sink = new StringWriter();
        ContentHandler handler = new BodyContentHandler(new WriteOutContentHandler(sink, rawLimit));
        ParseContext context = context();
        AttachmentRecorder recorder = new AttachmentRecorder();
        if (!parseEmbedded) {
            context.set(EmbeddedDocumentExtractor.class, recorder);
        }
        boolean limitReached = false;
        try {
            parser().parse(input, handler, metadata, context);
        } catch (IOException | SAXException | TikaException | RuntimeException e) {
            if (!WriteLimitReachedException.isWriteLimitReached(e)) throw e;
            limitReached = true;
        }
        return new Parsed(sink.toString(), limitReached, metadata, recorder.attachments());
    }

    private static ParseContext context() {
        ParseContext context = new ParseContext();
        PDFParserConfig pdfConfig = new PDFParserConfig();
        OcrConfig ocrConfig = new OcrConfig();
        ocrConfig.setStrategy(OcrConfig.Strategy.NO_OCR);
        pdfConfig.setOcr(ocrConfig);
        pdfConfig.setExtractInlineImages(false);
        context.set(PDFParserConfig.class, pdfConfig);
        context.set(Parser.class, parser());
        return context;
    }

    private static int rawLimit(int startChar, int maxChars) {
        long wanted = 2L * ((long) startChar + maxChars) + 1024;
        return (int) Math.min(wanted, 2L * (HostHelperLimits.MAX_TEXT_OFFSET + HostHelperLimits.MAX_TEXT_CHARS));
    }

    static Map<String, Object> page(Parsed parsed, int startChar, int maxChars) {
        String normalized = normalize(parsed.text());
        String stable = parsed.limitReached() ? normalized.stripTrailing() : normalized.strip();
        int start = Math.min(startChar, stable.length());
        int end = Math.min(start + maxChars, stable.length());
        boolean more = end > start && (end < stable.length() || parsed.limitReached());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("text", stable.substring(start, end));
        result.put("contentType", parsed.metadata().get(HttpHeaders.CONTENT_TYPE));
        result.put("startChar", start);
        result.put("endChar", end);
        result.put("truncated", more);
        result.put("nextStartChar", more ? end : null);
        return result;
    }

    private static String normalize(String text) {
        String unified = text.replace("\r\n", "\n").replace('\r', '\n');
        String trimmedLines = TRAILING_SPACES.matcher(unified).replaceAll("\n");
        return BLANK_RUNS.matcher(trimmedLines).replaceAll("\n\n").stripLeading();
    }

    private static void applyHint(Metadata metadata, String hint) {
        if (hint == null || hint.isBlank()) return;
        String trimmed = hint.trim();
        if (isMediaType(trimmed)) {
            metadata.set(HttpHeaders.CONTENT_TYPE, trimmed);
        } else {
            metadata.set(TikaCoreProperties.RESOURCE_NAME_KEY, trimmed);
        }
    }

    private static boolean isMediaType(String hint) {
        int slash = hint.indexOf('/');
        return slash > 0 && MEDIA_TOP_LEVEL_TYPES.contains(hint.substring(0, slash).toLowerCase(Locale.ROOT));
    }

    private static Integer integerOrNull(String value) {
        if (value == null) return null;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Map<String, Object> properties(Metadata metadata) {
        Map<String, Object> result = new LinkedHashMap<>();
        String[] names = metadata.names();
        Arrays.sort(names);
        for (String name : names) {
            if (result.size() >= MAX_PROPERTIES) break;
            if (name.startsWith(TikaCoreProperties.TIKA_META_PREFIX)) continue;
            String[] values = metadata.getValues(name);
            if (values.length == 1) {
                result.put(name, clip(values[0]));
            } else {
                List<String> clipped = new ArrayList<>();
                for (String value : values) clipped.add(clip(value));
                result.put(name, clipped);
            }
        }
        return result;
    }

    private static String clip(String value) {
        return value == null || value.length() <= MAX_PROPERTY_CHARS ? value : value.substring(0, MAX_PROPERTY_CHARS);
    }

    private static final class AttachmentRecorder implements EmbeddedDocumentExtractor {

        private final List<Map<String, Object>> attachments = new ArrayList<>();

        private List<Map<String, Object>> attachments() {
            return this.attachments;
        }

        @Override
        public boolean shouldParseEmbedded(Metadata metadata, ParseContext context) {
            return true;
        }

        @Override
        public void parseEmbedded(TikaInputStream stream, ContentHandler handler, Metadata metadata,
                                  ParseContext context, boolean outputHtml) {
            if (this.attachments.size() >= MAX_ATTACHMENTS) return;
            Map<String, Object> attachment = new LinkedHashMap<>();
            attachment.put("name", metadata.get(TikaCoreProperties.RESOURCE_NAME_KEY));
            attachment.put("contentType", metadata.get(HttpHeaders.CONTENT_TYPE));
            this.attachments.add(attachment);
        }
    }
}

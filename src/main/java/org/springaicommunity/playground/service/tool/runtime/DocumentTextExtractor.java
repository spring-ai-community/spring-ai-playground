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

import org.apache.tika.exception.WriteLimitReachedException;
import org.apache.tika.extractor.EmbeddedDocumentExtractor;
import org.apache.tika.io.TikaInputStream;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.metadata.TikaCoreProperties;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.parser.Parser;
import org.apache.tika.parser.pdf.PDFParserConfig;
import org.apache.tika.sax.BodyContentHandler;
import org.apache.tika.sax.WriteOutContentHandler;
import org.springaicommunity.playground.service.util.TikaParsers;
import org.xml.sax.ContentHandler;

import java.io.IOException;
import java.io.InputStream;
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
            TikaParsers.excluding(TikaParsers.OCR_PARSER, TikaParsers.EXTERNAL_PROGRAM_PARSER);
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

    static Map<String, Object> extractText(Path file, int startChar, int maxChars) throws Exception {
        Metadata metadata = new Metadata();
        try (InputStream in = TikaInputStream.get(file, metadata)) {
            return page(parse(in, metadata, rawLimit(startChar, maxChars), true), startChar, maxChars);
        }
    }

    static Map<String, Object> extractText(byte[] bytes, String hint, int startChar, int maxChars)
            throws Exception {
        Metadata metadata = new Metadata();
        applyHint(metadata, hint);
        try (InputStream in = TikaInputStream.get(bytes)) {
            return page(parse(in, metadata, rawLimit(startChar, maxChars), true), startChar, maxChars);
        }
    }

    static Map<String, Object> metadata(Path file) throws Exception {
        Metadata metadata = new Metadata();
        Parsed parsed;
        try (InputStream in = TikaInputStream.get(file, metadata)) {
            parsed = parse(in, metadata, METADATA_TEXT_LIMIT, false);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("contentType", parsed.metadata().get(Metadata.CONTENT_TYPE));
        out.put("title", parsed.metadata().get(TikaCoreProperties.TITLE));
        out.put("author", parsed.metadata().get(TikaCoreProperties.CREATOR));
        out.put("subject", parsed.metadata().get(TikaCoreProperties.SUBJECT));
        out.put("created", parsed.metadata().get(TikaCoreProperties.CREATED));
        out.put("modified", parsed.metadata().get(TikaCoreProperties.MODIFIED));
        out.put("language", parsed.metadata().get(TikaCoreProperties.LANGUAGE));
        out.put("pageCount", integerOrNull(parsed.metadata().get("xmpTPg:NPages")));
        out.put("wordCount", integerOrNull(parsed.metadata().get("meta:word-count")));
        out.put("attachments", parsed.attachments());
        out.put("properties", properties(parsed.metadata()));
        return out;
    }

    static Map<String, Object> email(Path file, int startChar, int maxChars) throws Exception {
        Metadata metadata = new Metadata();
        Parsed parsed;
        try (InputStream in = TikaInputStream.get(file, metadata)) {
            parsed = parse(in, metadata, rawLimit(startChar, maxChars), false);
        }
        Metadata headers = parsed.metadata();
        Map<String, Object> out = new LinkedHashMap<>();
        String subject = headers.get(TikaCoreProperties.SUBJECT);
        out.put("subject", subject != null ? subject : headers.get(TikaCoreProperties.TITLE));
        out.put("from", headers.get("Message-From"));
        out.put("to", Arrays.asList(headers.getValues("Message-To")));
        out.put("cc", Arrays.asList(headers.getValues("Message-Cc")));
        out.put("bcc", Arrays.asList(headers.getValues("Message-Bcc")));
        out.put("date", headers.get(TikaCoreProperties.CREATED));
        out.put("contentType", headers.get(Metadata.CONTENT_TYPE));
        Map<String, Object> body = page(parsed, startChar, maxChars);
        out.put("body", body.get("text"));
        out.put("startChar", body.get("startChar"));
        out.put("endChar", body.get("endChar"));
        out.put("truncated", body.get("truncated"));
        out.put("nextStartChar", body.get("nextStartChar"));
        out.put("attachments", parsed.attachments());
        return out;
    }

    private static Parsed parse(InputStream in, Metadata metadata, int rawLimit, boolean parseEmbedded)
            throws Exception {
        StringWriter sink = new StringWriter();
        ContentHandler handler = new BodyContentHandler(new WriteOutContentHandler(sink, rawLimit));
        ParseContext context = context();
        AttachmentRecorder recorder = new AttachmentRecorder();
        if (!parseEmbedded) {
            context.set(EmbeddedDocumentExtractor.class, recorder);
        }
        boolean limitReached = false;
        try {
            parser().parse(in, handler, metadata, context);
        } catch (Exception e) {
            if (!WriteLimitReachedException.isWriteLimitReached(e)) throw e;
            limitReached = true;
        }
        return new Parsed(sink.toString(), limitReached, metadata, recorder.attachments);
    }

    private static ParseContext context() {
        ParseContext context = new ParseContext();
        PDFParserConfig pdfConfig = new PDFParserConfig();
        pdfConfig.setOcrStrategy(PDFParserConfig.OCR_STRATEGY.NO_OCR);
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
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("text", stable.substring(start, end));
        out.put("contentType", parsed.metadata().get(Metadata.CONTENT_TYPE));
        out.put("startChar", start);
        out.put("endChar", end);
        out.put("truncated", more);
        out.put("nextStartChar", more ? end : null);
        return out;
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
            metadata.set(Metadata.CONTENT_TYPE, trimmed);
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
        Map<String, Object> out = new LinkedHashMap<>();
        String[] names = metadata.names();
        Arrays.sort(names);
        for (String name : names) {
            if (out.size() >= MAX_PROPERTIES) break;
            if (name.startsWith("X-TIKA:")) continue;
            String[] values = metadata.getValues(name);
            if (values.length == 1) {
                out.put(name, clip(values[0]));
            } else {
                List<String> clipped = new ArrayList<>();
                for (String value : values) clipped.add(clip(value));
                out.put(name, clipped);
            }
        }
        return out;
    }

    private static String clip(String value) {
        return value == null || value.length() <= MAX_PROPERTY_CHARS ? value : value.substring(0, MAX_PROPERTY_CHARS);
    }

    private static final class AttachmentRecorder implements EmbeddedDocumentExtractor {

        private final List<Map<String, Object>> attachments = new ArrayList<>();

        @Override
        public boolean shouldParseEmbedded(Metadata metadata) {
            return true;
        }

        @Override
        public void parseEmbedded(InputStream stream, ContentHandler handler, Metadata metadata, boolean outputHtml)
                throws IOException {
            if (this.attachments.size() >= MAX_ATTACHMENTS) return;
            Map<String, Object> attachment = new LinkedHashMap<>();
            attachment.put("name", metadata.get(TikaCoreProperties.RESOURCE_NAME_KEY));
            attachment.put("contentType", metadata.get(Metadata.CONTENT_TYPE));
            this.attachments.add(attachment);
        }
    }
}

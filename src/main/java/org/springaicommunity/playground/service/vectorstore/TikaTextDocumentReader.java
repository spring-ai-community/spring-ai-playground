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

import org.apache.tika.exception.WriteLimitReachedException;
import org.apache.tika.io.TikaInputStream;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.parser.Parser;
import org.apache.tika.sax.BodyContentHandler;
import org.apache.tika.sax.WriteOutContentHandler;
import org.springaicommunity.playground.service.util.TikaParsers;
import org.springframework.ai.document.Document;
import org.springframework.ai.document.DocumentReader;
import org.springframework.ai.reader.ExtractedTextFormatter;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.core.io.Resource;
import org.springframework.util.StringUtils;
import org.xml.sax.ContentHandler;

import java.io.IOException;
import java.io.StringWriter;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

public final class TikaTextDocumentReader implements DocumentReader {

    private static final Supplier<AutoDetectParser> PARSER_SUPPLIER = TikaParsers.excluding();

    static final int MAX_TEXT_CHARS = 50_000_000;

    private final Resource resource;
    private final int maxTextChars;
    private final ExtractedTextFormatter textFormatter = ExtractedTextFormatter.defaults();

    public TikaTextDocumentReader(Resource resource) {
        this(resource, MAX_TEXT_CHARS);
    }

    TikaTextDocumentReader(Resource resource, int maxTextChars) {
        this.resource = resource;
        this.maxTextChars = maxTextChars;
    }

    static Parser parser() {
        return PARSER_SUPPLIER.get();
    }

    @Override
    public List<Document> get() {
        StringWriter sink = new StringWriter();
        try (TikaInputStream stream = TikaInputStream.get(this.resource.getInputStream())) {
            ContentHandler handler = new BodyContentHandler(new WriteOutContentHandler(sink, this.maxTextChars));
            parser().parse(stream, handler, new Metadata(), new ParseContext());
            return List.of(toDocument(sink.toString()));
        } catch (Exception e) {
            if (WriteLimitReachedException.isWriteLimitReached(e)) {
                throw new IllegalArgumentException(sourceName() + " has more than " + this.maxTextChars
                        + " characters of text; split it into smaller files", e);
            }
            throw new RuntimeException(e);
        }
    }

    private Document toDocument(String extractedText) {
        Document document = new Document(this.textFormatter.format(Objects.requireNonNullElse(extractedText, "")));
        document.getMetadata().put(TikaDocumentReader.METADATA_SOURCE, sourceName());
        return document;
    }

    private String sourceName() {
        String fileName = this.resource.getFilename();
        if (StringUtils.hasText(fileName)) return fileName;
        try {
            return this.resource.getURI().toString();
        } catch (IOException e) {
            return String.format("Invalid source URI: %s", e.getMessage());
        }
    }
}

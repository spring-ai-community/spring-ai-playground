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
package org.springaicommunity.playground.service.util;

import org.apache.tika.config.TikaConfig;
import org.apache.tika.parser.AutoDetectParser;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public final class TikaParsers {

    public static final String EXTERNAL_PROGRAM_PARSER = "org.apache.tika.parser.external.CompositeExternalParser";
    public static final String OCR_PARSER = "org.apache.tika.parser.ocr.TesseractOCRParser";

    private TikaParsers() {}

    public static Supplier<AutoDetectParser> excluding(String... parserClassNames) {
        return new RetryingParserSupplier(List.of(parserClassNames));
    }

    static AutoDetectParser build(List<String> excludedParserClassNames) {
        String exclusions = excludedParserClassNames.stream()
                .map(className -> "<parser-exclude class=\"" + className + "\"/>")
                .collect(Collectors.joining());
        String config = "<properties><parsers><parser class=\"org.apache.tika.parser.DefaultParser\">"
                + exclusions + "</parser></parsers></properties>";
        try (InputStream stream = new ByteArrayInputStream(config.getBytes(StandardCharsets.UTF_8))) {
            return new AutoDetectParser(new TikaConfig(stream));
        } catch (Exception e) {
            throw new IllegalStateException("cannot configure the document parser", e);
        }
    }

    private static final class RetryingParserSupplier implements Supplier<AutoDetectParser> {

        private final List<String> excludedParserClassNames;
        private volatile AutoDetectParser parser;

        private RetryingParserSupplier(List<String> excludedParserClassNames) {
            this.excludedParserClassNames = excludedParserClassNames;
        }

        @Override
        public AutoDetectParser get() {
            AutoDetectParser built = this.parser;
            if (built != null) return built;
            synchronized (this) {
                if (this.parser == null) this.parser = build(this.excludedParserClassNames);
                return this.parser;
            }
        }
    }
}

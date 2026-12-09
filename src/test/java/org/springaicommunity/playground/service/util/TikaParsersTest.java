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

import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.CompositeParser;
import org.apache.tika.parser.Parser;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TikaParsersTest {

    @Test
    void excludedParsersAreLeftOutAndTheRestStay() {
        List<String> parserNames = new ArrayList<>();
        collectParserNames(TikaParsers.excluding(TikaParsers.OCR_PARSER).get(), parserNames);

        assertThat(parserNames).doesNotContain("TesseractOCRParser").contains("PDFParser", "OOXMLParser");
    }

    @Test
    void noParserThatRunsExternalProgramsIsRegisteredByDefault() {
        List<String> parserNames = new ArrayList<>();
        collectParserNames(TikaParsers.excluding().get(), parserNames);

        assertThat(parserNames).doesNotContain("CompositeExternalParser", "ExternalParser")
                .contains("PDFParser", "TesseractOCRParser");
    }

    @Test
    void theSameParserIsReusedOnceItIsBuilt() {
        Supplier<AutoDetectParser> supplier = TikaParsers.excluding(TikaParsers.OCR_PARSER);

        assertThat(supplier.get()).isSameAs(supplier.get());
    }

    @Test
    void aFailedBuildIsRetriedOnTheNextCall() {
        Supplier<AutoDetectParser> supplier = TikaParsers.excluding("not a class name \" <broken");

        assertThatThrownBy(supplier::get).isInstanceOf(IllegalStateException.class)
                .hasMessage("cannot configure the document parser");
        assertThatThrownBy(supplier::get).isInstanceOf(IllegalStateException.class)
                .hasMessage("cannot configure the document parser");
    }

    @Test
    void aBuildInterruptedOnOneThreadDoesNotBreakLaterCalls() throws InterruptedException {
        Supplier<AutoDetectParser> supplier = TikaParsers.excluding(TikaParsers.OCR_PARSER);
        Thread interruptedCaller = new Thread(() -> {
            Thread.currentThread().interrupt();
            try {
                supplier.get();
            } catch (IllegalStateException expectedWhenTheBuildNoticesTheInterrupt) {
                Thread.interrupted();
            }
        });
        interruptedCaller.start();
        interruptedCaller.join();

        assertThat(supplier.get()).isNotNull();
    }

    private static void collectParserNames(Parser parser, List<String> names) {
        names.add(parser.getClass().getSimpleName());
        if (parser instanceof CompositeParser composite) {
            for (Parser child : composite.getAllComponentParsers()) collectParserNames(child, names);
        }
    }
}

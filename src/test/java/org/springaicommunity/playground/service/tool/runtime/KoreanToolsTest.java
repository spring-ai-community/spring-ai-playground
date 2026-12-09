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

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class KoreanToolsTest extends ToolMapResultTestSupport {

    @Nested
    class NumberToKoreanWords {

        @Test
        void writesFormalPlainAndMixedAmounts() {
            Map<String, Object> result = ok("numberToKoreanWords", args("number", "1230000"));
            assertThat(result.get("text")).isEqualTo("일금 일백이십삼만 원정");
            assertThat(result.get("plain")).isEqualTo("백이십삼만 원");
            assertThat(result.get("mixed")).isEqualTo("123만 원");
        }

        @Test
        void spacesPlainReadingByFourDigitGroups() {
            Map<String, Object> result = ok("numberToKoreanWords", args("number", "1,234,567,890", "style", "plain"));
            assertThat(result.get("text")).isEqualTo("십이억 삼천사백오십육만 칠천팔백구십 원");
            assertThat(result.get("formal")).isEqualTo("일금 일십이억삼천사백오십육만칠천팔백구십 원정");
            assertThat(result.get("mixed")).isEqualTo("12억 3,456만 7,890 원");
            assertThat(ok("numberToKoreanWords", args("number", "100010000", "style", "plain")).get("text"))
                    .isEqualTo("일억 만 원");
            assertThat(ok("numberToKoreanWords", args("number", "10000", "style", "plain", "unit", "none")).get("text"))
                    .isEqualTo("만");
            assertThat(ok("numberToKoreanWords", args("number", "99999999999999999999")).get("text"))
                    .isEqualTo("일금 구천구백구십구경구천구백구십구조구천구백구십구억구천구백구십구만구천구백구십구 원정");
        }

        @Test
        void rejectsFractionsOverflowAndNegativeFormalAmounts() {
            assertThat(fail("numberToKoreanWords", args("number", "12.5"))).contains("must be an integer");
            assertThat(fail("numberToKoreanWords", args("number", "100000000000000000000"))).contains("below 10^20");
            assertThat(fail("numberToKoreanWords", args("number", "-5000"))).contains("cannot be negative");
            assertThat(ok("numberToKoreanWords", args("number", "-5000", "style", "plain")).get("text"))
                    .isEqualTo("마이너스 오천 원");
        }
    }

    @Nested
    class RomanizeKorean {

        private String romanize(String text) {
            return (String) ok("romanizeKorean", args("text", text)).get("romanized");
        }

        @Test
        void appliesSoundChangeRules() {
            assertThat(romanize("한국어")).isEqualTo("hangugeo");
            assertThat(romanize("종로 신라 백마 독립문 왕십리 선릉 설날"))
                    .isEqualTo("jongno silla baengma dongnimmun wangsimni seolleung seollal");
            assertThat(romanize("같이 해돋이 굳히다")).isEqualTo("gachi haedoji guchida");
            assertThat(romanize("좋고 놓는 않아 싫어 닭이 넋이")).isEqualTo("joko nonneun ana sireo dalgi neoksi");
            assertThat(romanize("청량리 합니다 협력")).isEqualTo("cheongnyangni hamnida hyeomnyeok");
        }

        @Test
        void switchesAspirationBetweenNounsAndVerbs() {
            assertThat(romanize("묵호 집현전")).isEqualTo("mukho jiphyeonjeon");
            assertThat(ok("romanizeKorean", args("text", "잡혀 축하", "nouns", false)).get("romanized"))
                    .isEqualTo("japyeo chuka");
            assertThat(ok("romanizeKorean", args("text", "부산 (해운대)", "capitalize", true)).get("romanized"))
                    .isEqualTo("Busan (Haeundae)");
            assertThat(romanize("Hello 세계!")).isEqualTo("Hello segye!");
        }

        @Test
        void rejectsEmptyText() {
            assertThat(fail("romanizeKorean", args("text", " "))).contains("text is required");
        }
    }

    @Nested
    class DecomposeHangul {

        @Test
        void decomposesSyllables() {
            Map<String, Object> result = ok("decomposeHangul", args("text", "한글"));
            assertThat(result.get("jamo")).isEqualTo("ㅎㅏㄴㄱㅡㄹ");
            assertThat(element(list(result, "syllables"), 0)).containsEntry("initial", "ㅎ")
                    .containsEntry("medial", "ㅏ").containsEntry("final", "ㄴ");
            assertThat(ok("decomposeHangul", args("text", "닭과", "splitCompound", true)).get("jamo"))
                    .isEqualTo("ㄷㅏㄹㄱㄱㅗㅏ");
            assertThat(ok("decomposeHangul", args("text", "대한민국 2026", "mode", "initials")).get("initials"))
                    .isEqualTo("ㄷㅎㅁㄱ 2026");
        }

        @Test
        void composesJamoWithLookahead() {
            assertThat(compose("ㅎㅏㄴㄱㅡㄹ")).isEqualTo("한글");
            assertThat(compose("ㄷㅏㄹㄱㅇㅣ")).isEqualTo("닭이");
            assertThat(compose("ㄷㅏㄹㄱㅏ")).isEqualTo("달가");
            assertThat(compose("ㄷㅏㄹㄱㄱㅗㅏ ㅅㅏㄱㅗㅏ")).isEqualTo("닭과 사과");
            assertThat(compose("ㅇㅣㅆㅇㅓ")).isEqualTo("있어");
            assertThat(compose("ㅃㅃㅏ abc")).isEqualTo("ㅃ빠 abc");
        }

        @Test
        void rejectsUnknownMode() {
            assertThat(fail("decomposeHangul", args("text", "한글", "mode", "reverse"))).contains("mode must be one of");
        }

        private String compose(String jamo) {
            return (String) ok("decomposeHangul", args("text", jamo, "mode", "compose")).get("composed");
        }
    }

    @Nested
    class ValidateKrBusinessNumber {

        @Test
        void acceptsAValidNumber() {
            Map<String, Object> result = ok("validateKrBusinessNumber", args("number", "1248100998"));
            assertThat(result).containsEntry("valid", true).containsEntry("normalized", "124-81-00998")
                    .containsEntry("typeCode", "81");
            assertThat((String) result.get("typeDescription")).startsWith("for-profit corporation head office");
        }

        @Test
        void reportsTheExpectedCheckDigit() {
            assertThat(ok("validateKrBusinessNumber", args("number", "124-81-00997")))
                    .containsEntry("valid", false).containsEntry("reason", "check digit should be 8");
            assertThat(ok("validateKrBusinessNumber", args("number", "1234")))
                    .containsEntry("valid", false).containsEntry("reason", "expected 10 digits, got 4");
            assertThat(fail("validateKrBusinessNumber", args("number", "12a-45-67890"))).contains("may only contain digits");
        }
    }
}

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

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class HostHelperSupportTest {

    @ParameterizedTest
    @CsvSource({
            "invalid, startChar, invalid-start-char",
            "invalid, maxSide, invalid-max-side",
            "missing, destDir, missing-dest-dir",
            "missing, sampleBOrMu, missing-sample-b-or-mu",
            "invalid, memoryKiB, invalid-memory-kib",
            "invalid, input.header, invalid-input-header",
            "invalid, cost, invalid-cost",
            "missing, xmlText, missing-xml-text"
    })
    void reasonCodesAreKebabCaseWhateverTheArgumentNameLooksLike(String prefix, String name, String expected) {
        assertThat(HostHelperSupport.reasonCode(prefix, name)).isEqualTo(expected);
    }
}

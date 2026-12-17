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
package org.springaicommunity.playground.webui.shipyard;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class ConnectSectionTest {

    private static final String TOKEN = "c0c9f459ad3246e9f61e73d22436abd9";

    @Test
    void theTokenIsMaskedWhereverASnippetCarriesIt() {
        String snippet = "claude mcp add --transport http unit-desk http://localhost:18282/mcp --header "
                + "\"Authorization: Bearer " + TOKEN + "\" # " + TOKEN;

        String masked = ConnectSection.masked(snippet, Optional.of(TOKEN));

        assertThat(masked).doesNotContain(TOKEN).contains("Bearer " + ConnectSection.MASK)
                .contains("http://localhost:18282/mcp");
    }

    @Test
    void aSnippetWithoutATokenIsShownAsItIs() {
        String snippet = "claude mcp add --transport http unit-desk http://localhost:18282/mcp";

        assertThat(ConnectSection.masked(snippet, Optional.empty())).isEqualTo(snippet);
    }

}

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
package org.springaicommunity.playground.service.mcp.bundle;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BundleArtifactWriterTest {

    @Test
    void theRegistryDescriptionFallsBackWhenBlankAndKeepsAShortOneAsIs() {
        assertThat(BundleArtifactWriter.registryDescription(null))
                .isEqualTo("MCP tool server exported from Spring AI Playground");
        assertThat(BundleArtifactWriter.registryDescription("  ")).isEqualTo(
                "MCP tool server exported from Spring AI Playground");
        String exact = "a".repeat(BundleArtifactWriter.REGISTRY_DESCRIPTION_LIMIT);
        assertThat(BundleArtifactWriter.registryDescription(exact)).isEqualTo(exact);
    }

    @Test
    void aLongRegistryDescriptionIsCutAtAWordBoundaryWithinTheLimit() {
        String words = "Looks up cafe orders, menus and opening hours for every branch in the city ".repeat(3);

        String cut = BundleArtifactWriter.registryDescription(words);

        assertThat(cut).hasSizeLessThanOrEqualTo(BundleArtifactWriter.REGISTRY_DESCRIPTION_LIMIT).endsWith("...");
        assertThat(words).startsWith(cut.substring(0, cut.length() - 3) + " ");
    }

    @Test
    void aLongRegistryDescriptionWithoutSpacesIsCutWithoutSplittingASurrogatePair() {
        String unbroken = "a".repeat(96) + "😀" + "b".repeat(10);

        String cut = BundleArtifactWriter.registryDescription(unbroken);

        assertThat(cut).isEqualTo("a".repeat(96) + "...");
        assertThat(BundleArtifactWriter.registryDescription("x".repeat(150)))
                .isEqualTo("x".repeat(97) + "...");
    }

}

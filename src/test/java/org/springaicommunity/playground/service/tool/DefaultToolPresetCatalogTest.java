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
package org.springaicommunity.playground.service.tool;

import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.tool.DefaultToolPresetCatalog.Preset;
import org.springaicommunity.playground.service.tool.runtime.DefaultToolSpecFixtures;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DefaultToolPresetCatalogTest {

    @Test
    void loadsSevenShippedPresets() throws IOException {
        DefaultToolPresetCatalog catalog = new DefaultToolPresetCatalog();
        assertThat(catalog.presets()).hasSize(7);
        assertThat(catalog.presets()).extracting(Preset::id)
                .containsExactly("starter-5", "coding-agent", "research", "dev-essentials", "korea-toolkit",
                        "file-toolkit", "everything");
    }

    @Test
    void everyPresetToolIsAShippedDefaultTool() throws IOException {
        Set<String> shipped = DefaultToolSpecFixtures.allSpecs().stream()
                .map(spec -> (String) spec.get("name"))
                .collect(Collectors.toSet());
        Map<String, List<String>> unknownByPreset = new DefaultToolPresetCatalog().presets().stream()
                .collect(Collectors.toMap(Preset::id, preset -> preset.tools().stream()
                        .filter(tool -> !shipped.contains(tool))
                        .toList()));
        assertThat(unknownByPreset).allSatisfy((presetId, unknown) ->
                assertThat(unknown).as(presetId + " names tools that are not shipped").isEmpty());
    }

    @Test
    void codingAgentCarriesTheEditAndPatchTools() throws IOException {
        DefaultToolPresetCatalog catalog = new DefaultToolPresetCatalog();
        Preset codingAgent = catalog.findById("coding-agent").orElseThrow();
        assertThat(codingAgent.tools()).contains("readTextFile", "writeTextFile", "editTextFile",
                "multiEditTextFile", "applyPatch", "findFiles", "searchInFiles", "askUserChoice");
    }

    @Test
    void starter5IsTheDefaultPreset() throws IOException {
        DefaultToolPresetCatalog catalog = new DefaultToolPresetCatalog();
        assertThat(catalog.defaultPreset().id()).isEqualTo("starter-5");
    }

    @Test
    void findByIdReturnsPresetOrEmpty() throws IOException {
        DefaultToolPresetCatalog catalog = new DefaultToolPresetCatalog();
        assertThat(catalog.findById("korea-toolkit")).isPresent();
        assertThat(catalog.findById("nope")).isEmpty();
        assertThat(catalog.findById(null)).isEmpty();
    }

    @Test
    void starter5BundlesTheFiveStarterTools() throws IOException {
        DefaultToolPresetCatalog catalog = new DefaultToolPresetCatalog();
        Preset starter = catalog.findById("starter-5").orElseThrow();
        assertThat(starter.tools()).containsExactlyInAnyOrder(
                "getCurrentTime", "getWeather", "searchWikipedia",
                "extractPageContent", "evalExpression");
    }

    @Test
    void everythingPresetCarriesEmptyToolListAsAllMarker() throws IOException {
        DefaultToolPresetCatalog catalog = new DefaultToolPresetCatalog();
        Preset everything = catalog.findById("everything").orElseThrow();
        assertThat(everything.tools()).isEmpty();
    }

    @Test
    void emptyCatalogWithoutDefaultThrowsOnDefaultPreset() {
        DefaultToolPresetCatalog catalog = new DefaultToolPresetCatalog(
                List.of(new Preset("alt", "Alt", "—", false, List.of("foo"))));
        assertThatThrownBy(catalog::defaultPreset)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No default preset");
    }
}

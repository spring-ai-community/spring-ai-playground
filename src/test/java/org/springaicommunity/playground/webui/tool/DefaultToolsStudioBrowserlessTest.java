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
package org.springaicommunity.playground.webui.tool;

import com.vaadin.browserless.SpringBrowserlessTest;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.listbox.ListBox;
import com.vaadin.flow.component.textfield.TextArea;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.slf4j.MDC;
import org.springaicommunity.playground.config.MdcIdentityFilter;
import org.springaicommunity.playground.service.tool.ToolSpec;
import org.springaicommunity.playground.service.tool.ToolSpecPersistenceService;
import org.springaicommunity.playground.service.tool.ToolWorkspace;
import org.springaicommunity.playground.service.tool.runtime.DefaultToolSpecFixtures;
import org.springaicommunity.playground.service.tool.runtime.FixtureHttpTransport;
import org.springaicommunity.playground.service.tool.runtime.ToolHttpFixtures;
import org.springaicommunity.playground.service.tool.runtime.ToolWorkspaceSeeds;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class DefaultToolsStudioBrowserlessTest extends SpringBrowserlessTest {

    private static final String DUMMY_SECRET = "browserless-test-value";

    @Autowired
    private ToolSpecPersistenceService toolSpecPersistenceService;

    @Autowired
    private ToolWorkspace toolWorkspace;

    @Autowired
    private FixtureHttpTransport fixtureHttpTransport;

    @TestConfiguration
    static class FixtureTransportConfiguration {

        @Bean
        FixtureHttpTransport fixtureHttpTransport() {
            return new FixtureHttpTransport();
        }
    }

    @BeforeEach
    void loadDefaultToolSpecs() throws IOException {
        this.toolSpecPersistenceService.onStart();
        this.toolSpecPersistenceService.onApplicationEvent(null);
    }

    @TestFactory
    Stream<DynamicTest> everyDefaultToolPassesTestRunInToolStudio() {
        return DefaultToolSpecFixtures.allSpecs().stream()
                .map(spec -> (String) spec.get("name"))
                .sorted()
                .map(name -> DynamicTest.dynamicTest(name, () -> assertTestRunPasses(name)));
    }

    private void assertTestRunPasses(String name) throws IOException {
        MDC.remove(MdcIdentityFilter.CONVERSATION_ID);
        resetWorkspace();
        if (DefaultToolSpecFixtures.isNetwork(DefaultToolSpecFixtures.spec(name))) {
            assertThat(ToolHttpFixtures.exists(name))
                    .as("network tool %s needs an HTTP fixture at src/test/resources/%s%s.json",
                            name, ToolHttpFixtures.LOCATION, name)
                    .isTrue();
        }
        this.fixtureHttpTransport.use(name);

        ToolBuilderView builder = openTool(name);
        fillSecretsWithDummyValues(builder, name);
        Button testRun = $(Button.class, builder).withCondition(button -> "Test Run".equals(button.getText())).first();
        test(testRun).click();
        roundTrip();

        String console = consoleOf(builder);
        assertThat(console).as("Test Run console for %s", name).contains("Result:").doesNotContain("Error Details:");
        assertThat(console).as("Test Run result for %s", name)
                .doesNotContain("success=false").doesNotContain("\"success\":false");
    }

    private void resetWorkspace() throws IOException {
        Path base = this.toolWorkspace.base().toAbsolutePath().normalize();
        Path tempRoot = Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath().normalize();
        assertThat(base.startsWith(tempRoot) || base.toString().contains("spring-ai-playground-test"))
                .as("refusing to clear a workspace outside the test home: %s", base).isTrue();
        if (Files.exists(base)) {
            try (Stream<Path> paths = Files.walk(base)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    if (!path.equals(base)) Files.delete(path);
                }
            }
        }
        Files.createDirectories(base);
        ToolWorkspaceSeeds.seed(base);
    }

    @SuppressWarnings("unchecked")
    private ToolBuilderView openTool(String name) {
        navigate(ToolStudioView.class);
        ToolListView toolListView = $(ToolListView.class).first();
        toolListView.beforeEnter(null);
        roundTrip();
        List<ListBox<ToolSpec>> listBoxes = $(ListBox.class, toolListView).all().stream()
                .map(box -> (ListBox<ToolSpec>) box).toList();
        Optional<Map.Entry<ListBox<ToolSpec>, ToolSpec>> match = listBoxes.stream()
                .flatMap(box -> box.getListDataView().getItems()
                        .filter(spec -> name.equals(spec.name())).map(spec -> Map.entry(box, spec)))
                .findFirst();
        assertThat(match).as("tool %s is listed in Tool Studio", name).isPresent();
        match.get().getKey().setValue(match.get().getValue());
        roundTrip();
        return $(ToolBuilderView.class).first();
    }

    private void fillSecretsWithDummyValues(ToolBuilderView builder, String name) {
        for (StaticVariableForm form : $(StaticVariableForm.class, builder).all()) {
            String value = form.getValue();
            if (value == null || !value.matches("\\$\\{[A-Z][A-Z0-9_]*}")) continue;
            form.update(Map.entry(form.getKey(), value.endsWith("_URL}") ? dummyUrl(name) : DUMMY_SECRET));
        }
    }

    @SuppressWarnings("unchecked")
    private static String dummyUrl(String name) {
        Map<String, Object> sandbox = (Map<String, Object>) DefaultToolSpecFixtures.spec(name).get("sandboxOverrides");
        List<String> hosts = sandbox == null ? List.of() : (List<String>) sandbox.getOrDefault("hostsAllow", List.of());
        String host = hosts.isEmpty() ? "example.com" : hosts.getFirst();
        return "https://" + host + "/services/" + DUMMY_SECRET;
    }

    private String consoleOf(ToolBuilderView builder) {
        return $(TextArea.class, builder)
                .withCondition(area -> area.getPlaceholder() != null && area.getPlaceholder().startsWith("No run yet"))
                .first().getValue();
    }
}

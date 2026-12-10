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

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.textfield.TextField;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.tool.ToolSpec.SandboxOverrides;
import org.springaicommunity.playground.service.tool.policy.SandboxPostureCalculator;

import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SandboxCapabilitiesViewTest {

    private SandboxCapabilitiesView newView() {
        return new SandboxCapabilitiesView(null, new SandboxPostureCalculator(), "/tmp/saip-workspace");
    }

    private static SandboxOverrides overridesWithDestructive(Boolean destructive) {
        return new SandboxOverrides(Set.of(), Set.of(), Set.of(), Set.of(),
                "blocked", Set.of(), Boolean.TRUE, Boolean.TRUE, null, destructive);
    }

    @Test
    void destructiveSurvivesApplyThenCurrentRoundTrip() {
        SandboxCapabilitiesView view = newView();
        view.applyOverrides(overridesWithDestructive(Boolean.TRUE));
        assertEquals(Boolean.TRUE, view.currentOverrides().destructive());
    }

    @Test
    void destructiveStaysNullWhenNeverApplied() {
        SandboxCapabilitiesView view = newView();
        assertNull(view.currentOverrides().destructive());
    }

    @Test
    void reapplyingNonDestructiveOverridesClearsFlag() {
        SandboxCapabilitiesView view = newView();
        view.applyOverrides(overridesWithDestructive(Boolean.TRUE));
        view.applyOverrides(overridesWithDestructive(null));
        assertNull(view.currentOverrides().destructive());
    }

    @Test
    void postureBadgeTooltipListsTheReasonsFromTheCalculator() {
        SandboxPostureCalculator.Explanation explanation = new SandboxPostureCalculator().explain(
                new SandboxPostureCalculator.Inputs("open", Set.of(), false, false, false, Set.of(), Set.of(),
                        Set.of(), Set.of()));

        assertEquals("L4: networkMode=open - Any host can be reached.",
                SandboxCapabilitiesView.reasonsText(explanation));
    }

    @Test
    void postureBadgeTooltipSaysWhenNothingRaisesTheRisk() {
        SandboxPostureCalculator.Explanation explanation = new SandboxPostureCalculator().explain(
                new SandboxPostureCalculator.Inputs("blocked", Set.of(), false, false, false, Set.of(), Set.of(),
                        Set.of(), Set.of()));

        assertEquals("Nothing raises the risk above the sandbox baseline.",
                SandboxCapabilitiesView.reasonsText(explanation));
    }

    @Test
    void basePathButtonsUseTheSmallIconThemeAndBrowseIsPrimary() {
        SandboxCapabilitiesView view = newView();

        Button useDefault = buttonTitled(view, "Use default");
        Button browse = buttonTitled(view, "Browse for directory");

        assertTrue(useDefault.getThemeNames().containsAll(Set.of("icon", "small")));
        assertTrue(browse.getThemeNames().containsAll(Set.of("icon", "small", "primary")));
    }

    @Test
    void basePathNamesTheWorkspaceFolderToolsUseWhenNothingIsSet() {
        TextField basePath = descendants(newView()).filter(TextField.class::isInstance).map(TextField.class::cast)
                .filter(field -> "Base path".equals(field.getLabel())).findFirst().orElseThrow();

        assertEquals("/tmp/saip-workspace", basePath.getPlaceholder());
        assertTrue(basePath.getHelperText().endsWith("(default: /tmp/saip-workspace)"));
    }

    private static Button buttonTitled(Component root, String title) {
        return descendants(root).filter(Button.class::isInstance).map(Button.class::cast)
                .filter(button -> title.equals(button.getElement().getProperty("title")))
                .findFirst().orElseThrow();
    }

    private static Stream<Component> descendants(Component root) {
        return Stream.concat(Stream.of(root), root.getChildren().flatMap(SandboxCapabilitiesViewTest::descendants));
    }
}

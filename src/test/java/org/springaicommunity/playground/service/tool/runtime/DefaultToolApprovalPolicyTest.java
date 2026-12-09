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

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultToolApprovalPolicyTest {

    private static final Set<String> MEMORY_WRITERS_CONFINED_TO_THE_MEMORIES_FOLDER =
            Set.of("memoryWrite", "knowledgeGraphMemory");
    private static final Set<String> ANY_HOST_TOOLS_WITH_REGISTRY_CHOSEN_HOSTS = Set.of("whoisLookup");
    private static final Pattern REMOVES_OR_MOVES_FILES = Pattern.compile("safety\\.fs\\.(deleteDir|move)\\(");
    private static final Pattern DELETES_A_FILE = Pattern.compile("safety\\.fs\\.delete\\(");
    private static final Set<String> DELETE_ONLY_TO_ROLL_BACK_OWN_WRITES = Set.of("applyPatch");

    @Test
    void toolsThatWriteFilesAskForApproval() {
        List<String> ungated = DefaultToolSpecFixtures.allSpecs().stream()
                .filter(spec -> flag(spec, "fileWrite"))
                .filter(spec -> !requiresApproval(spec))
                .map(DefaultToolApprovalPolicyTest::name)
                .filter(name -> !MEMORY_WRITERS_CONFINED_TO_THE_MEMORIES_FOLDER.contains(name))
                .toList();
        assertThat(ungated).as("file-writing tools without an approval prompt").isEmpty();
    }

    @Test
    void destructiveToolsAskForApproval() {
        List<String> ungated = DefaultToolSpecFixtures.allSpecs().stream()
                .filter(spec -> flag(spec, "destructive"))
                .filter(spec -> !requiresApproval(spec))
                .map(DefaultToolApprovalPolicyTest::name)
                .toList();
        assertThat(ungated).as("destructive tools without an approval prompt").isEmpty();
    }

    @Test
    void toolsThatDeleteOrMoveFilesAreDeclaredDestructive() {
        List<String> undeclared = DefaultToolSpecFixtures.allSpecs().stream()
                .filter(spec -> !flag(spec, "destructive"))
                .filter(DefaultToolApprovalPolicyTest::deletesOrMoves)
                .map(DefaultToolApprovalPolicyTest::name)
                .toList();
        assertThat(undeclared).as("tools that delete or move files without the destructive flag").isEmpty();
    }

    @Test
    void toolsThatFetchACallerChosenHostAskForApproval() {
        List<String> ungated = DefaultToolSpecFixtures.allSpecs().stream()
                .filter(DefaultToolApprovalPolicyTest::reachesAnyHost)
                .filter(spec -> !requiresApproval(spec))
                .map(DefaultToolApprovalPolicyTest::name)
                .filter(name -> !ANY_HOST_TOOLS_WITH_REGISTRY_CHOSEN_HOSTS.contains(name))
                .toList();
        assertThat(ungated).as("tools that fetch any host the caller names without an approval prompt").isEmpty();
    }

    @Test
    void theApprovalExceptionsStillExistAndStillNeedTheException() {
        for (String exception : MEMORY_WRITERS_CONFINED_TO_THE_MEMORIES_FOLDER) {
            Map<String, Object> spec = DefaultToolSpecFixtures.spec(exception);
            assertThat(flag(spec, "fileWrite")).as(exception + " writes files").isTrue();
            assertThat(flag(spec, "destructive")).as(exception + " is not destructive").isFalse();
            assertThat((String) spec.get("code")).as(exception + " stays under memories/").contains("memories/");
        }
        for (String exception : ANY_HOST_TOOLS_WITH_REGISTRY_CHOSEN_HOSTS) {
            assertThat(reachesAnyHost(DefaultToolSpecFixtures.spec(exception))).as(exception).isTrue();
        }
    }

    @Test
    void noBundledToolWidensTheClassSandboxOrUsesAWildcardHost() {
        for (Map<String, Object> spec : DefaultToolSpecFixtures.allSpecs()) {
            Map<?, ?> sandbox = sandbox(spec);
            assertThat(listOf(sandbox, "addAllowClasses")).as(name(spec) + " addAllowClasses").isEmpty();
            assertThat(listOf(sandbox, "removeDenyClasses")).as(name(spec) + " removeDenyClasses").isEmpty();
            assertThat(listOf(sandbox, "hostsAllow")).as(name(spec) + " hostsAllow")
                    .noneMatch(host -> host.toString().contains("*"));
            assertThat(String.valueOf(sandbox.get("networkMode"))).as(name(spec) + " networkMode")
                    .isNotEqualTo("open");
        }
    }

    private static boolean deletesOrMoves(Map<String, Object> spec) {
        String code = (String) spec.get("code");
        if (REMOVES_OR_MOVES_FILES.matcher(code).find()) return true;
        return DELETES_A_FILE.matcher(code).find() && !DELETE_ONLY_TO_ROLL_BACK_OWN_WRITES.contains(name(spec));
    }

    private static boolean reachesAnyHost(Map<String, Object> spec) {
        return "strict".equals(sandbox(spec).get("networkMode"));
    }

    private static boolean requiresApproval(Map<String, Object> spec) {
        return spec.get("humanInTheLoop") instanceof Map<?, ?> approval && "REQUIRED".equals(approval.get("mode"));
    }

    private static boolean flag(Map<String, Object> spec, String key) {
        return Boolean.TRUE.equals(sandbox(spec).get(key));
    }

    private static List<?> listOf(Map<?, ?> sandbox, String key) {
        return sandbox.get(key) instanceof List<?> values ? values : List.of();
    }

    private static Map<?, ?> sandbox(Map<String, Object> spec) {
        return spec.get("sandboxOverrides") instanceof Map<?, ?> sandbox ? sandbox : Map.of();
    }

    private static String name(Map<String, Object> spec) {
        return (String) spec.get("name");
    }
}

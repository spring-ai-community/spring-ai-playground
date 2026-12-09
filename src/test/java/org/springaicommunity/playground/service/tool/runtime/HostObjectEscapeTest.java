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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springaicommunity.playground.SpringAiPlaygroundOptions.JsSandbox;
import org.springaicommunity.playground.service.tool.policy.EffectivePolicyResolver.EffectivePolicy;
import org.springaicommunity.playground.service.tool.runtime.JsToolExecutor.JsExecutionParams;
import org.springaicommunity.playground.service.tool.runtime.JsToolExecutor.JsExecutionResult;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class HostObjectEscapeTest {

    private static final Set<String> BASELINE_DENY = Set.of("java.lang.System", "java.lang.Runtime",
            "java.lang.ProcessBuilder", "java.lang.Process", "java.lang.Class", "java.lang.invoke.*",
            "java.lang.reflect.*", "java.lang.Thread", "java.lang.ThreadGroup", "java.lang.ClassLoader",
            "java.util.ServiceLoader", "java.util.spi.*");
    private static final Set<String> BASELINE_ALLOW =
            Set.of("java.lang.*", "java.math.*", "java.time.*", "java.util.*", "java.text.*");
    private static final JsToolExecutor EXECUTOR = new JsToolExecutor(30L,
            new JsSandbox(false, false, false, false, 5_000_000L, BASELINE_DENY, BASELINE_ALLOW, Map.of()),
            Path.of(System.getProperty("java.io.tmpdir")));

    @ParameterizedTest
    @ValueSource(strings = {
            "safety.parser.html('<p>x</p>').getClass().getClassLoader()",
            "safety.parser.html('<p>x</p>').getClass().getName()",
            "safety.parser.html('<p>x</p>').getClass().getClassLoader().loadClass('java.lang.Runtime')",
            "safety.parser.html('<p>x</p>').getClass().getMethods()",
            "safety.parser.html('<p>x</p>').getClass().getDeclaredFields()",
            "safety.parser.html('<p>x</p>').connection().url('http://127.0.0.1:1/')",
            "safety.parser.html('<p>x</p>').connection().timeout(500).execute()"
    })
    void aHostObjectGivesNoPathToReflectionOrToARawNetworkClient(String escape) {
        for (EffectivePolicy policy : new EffectivePolicy[] {policy(false), policy(true)}) {
            JsExecutionResult result = EXECUTOR.execute(new JsExecutionParams(Map.of(), "return String(" + escape
                    + ");"), policy, null);

            assertThat(result.isOk()).as("%s returned %s", escape, result.result()).isFalse();
            assertThat(result.error()).as(escape).containsAnyOf("Unknown identifier", "is not a function");
        }
    }

    @Test
    void aCaughtHostExceptionGivesNoPathToReflection() {
        String code = """
                try {
                  safety.parser.yaml('!!javax.script.ScriptEngineManager []');
                } catch (error) {
                  return String(error.getClass().getClassLoader());
                }
                return 'no error';
                """;

        JsExecutionResult result = EXECUTOR.execute(new JsExecutionParams(Map.of(), code), policy(true), null);

        assertThat(result.isOk()).as("returned %s", result.result()).isFalse();
        assertThat(result.error()).containsAnyOf("Unknown identifier", "is not a function");
    }

    @Test
    void parsedHtmlIsStillUsableThroughItsOrdinaryMethods() {
        String code = """
                const doc = safety.parser.html('<html><head><title>Hello</title></head><body><a href="/x">link</a></body></html>');
                return { title: String(doc.title()), href: String(doc.select('a').first().attr('href')),
                         text: String(doc.body().text()) };
                """;

        JsExecutionResult result = EXECUTOR.execute(new JsExecutionParams(Map.of(), code), policy(false), null);

        assertThat(result.isOk()).as(result.error()).isTrue();
        assertThat(result.result()).isEqualTo(Map.of("title", "Hello", "href", "/x", "text", "link"));
    }

    @Test
    void aToolThatExplicitlyAllowsAReflectionClassKeepsAccessToIt() {
        Set<String> denyWithoutClass = new HashSet<>(BASELINE_DENY);
        denyWithoutClass.remove("java.lang.Class");
        EffectivePolicy widened = new EffectivePolicy(BASELINE_ALLOW, denyWithoutClass, false, false, false, false,
                false, 5_000_000L, 30L, true, null, null, null);

        JsExecutionResult result = EXECUTOR.execute(new JsExecutionParams(Map.of(),
                "return String(safety.parser.html('<p>x</p>').getClass().getName());"), widened, null);

        assertThat(result.isOk()).as(result.error()).isTrue();
        assertThat(result.result()).isEqualTo("org.jsoup.nodes.Document");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Java.type('java.lang.ProcessBuilder$Redirect').DISCARD.file()",
            "Java.type('java.lang.ProcessBuilder.Redirect').DISCARD.file()",
            "Java.type('java.lang.ProcessBuilder').Redirect.DISCARD.file()",
            "Java.type('java.lang.Runtime$Version').parse('21')",
            "Java.type('java.lang.System$Logger$Level').INFO"
    })
    void aClassNestedInADeniedClassCannotBeLookedUp(String lookup) {
        JsExecutionResult result = EXECUTOR.execute(new JsExecutionParams(Map.of(), "return String(" + lookup
                + ");"), policy(true), null);

        assertThat(result.isOk()).as("%s returned %s", lookup, result.result()).isFalse();
        assertThat(result.error()).as(lookup).contains("is not allowed");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "redirect.DISCARD.file().toPath()",
            "redirect.DISCARD.file().getParentFile()",
            "redirect.DISCARD.file().toURI().toURL().openConnection()",
            "redirect.DISCARD.file().delete()"
    })
    void aFileObjectThatReachesAToolGivesNoAccessToTheFileSystem(String escape) {
        Set<String> denyWithoutProcessBuilder = new HashSet<>(BASELINE_DENY);
        denyWithoutProcessBuilder.remove("java.lang.ProcessBuilder");
        EffectivePolicy handsOutAFile = new EffectivePolicy(BASELINE_ALLOW, denyWithoutProcessBuilder, false, false,
                false, false, false, 5_000_000L, 30L, true, null, null, null);

        JsExecutionResult result = EXECUTOR.execute(new JsExecutionParams(Map.of(),
                "const redirect = Java.type('java.lang.ProcessBuilder$Redirect'); return String(" + escape + ");"),
                handsOutAFile, null);

        assertThat(result.isOk()).as("%s returned %s", escape, result.result()).isFalse();
        assertThat(result.error()).as(escape).containsAnyOf("Unknown identifier", "is not a function");
    }

    @ParameterizedTest
    @ValueSource(strings = {"pool.getParallelism()", "pool.shutdown()", "pool.execute(null)", "pool.submit(null)"})
    void anExecutorThatReachesAToolCannotRunWorkOnAnotherThread(String use) {
        Set<String> denyTheExecutorOnly = new HashSet<>(BASELINE_DENY);
        denyTheExecutorOnly.add("java.util.concurrent.Executor");
        EffectivePolicy handsOutAnExecutor = new EffectivePolicy(BASELINE_ALLOW, denyTheExecutorOnly, false, false,
                false, false, false, 5_000_000L, 30L, true, null, null, null);

        JsExecutionResult result = EXECUTOR.execute(new JsExecutionParams(Map.of(),
                "const pool = new (Java.type('java.util.concurrent.CompletableFuture'))().defaultExecutor();"
                        + " return String(" + use + ");"), handsOutAnExecutor, null);

        assertThat(result.isOk()).as("%s returned %s", use, result.result()).isFalse();
        assertThat(result.error()).as(use).containsAnyOf("Unknown identifier", "is not a function");
    }

    private static EffectivePolicy policy(boolean javaInterop) {
        return new EffectivePolicy(BASELINE_ALLOW, BASELINE_DENY, false, false, false, false, false,
                5_000_000L, 30L, javaInterop, null, null, null);
    }
}

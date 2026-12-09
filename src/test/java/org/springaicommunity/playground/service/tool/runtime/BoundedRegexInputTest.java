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
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BoundedRegexInputTest {

    private static final String CATASTROPHIC_PATTERN = "(.*a){25}";
    private static final String CATASTROPHIC_INPUT = "a".repeat(24) + "b".repeat(40);

    @TempDir
    Path workspace;

    @Test
    void aCatastrophicPatternStopsWhenItsBudgetRunsOut() {
        Pattern pattern = Pattern.compile(CATASTROPHIC_PATTERN);
        long started = System.nanoTime();

        assertThatThrownBy(() -> pattern.matcher(
                BoundedRegexInput.of(CATASTROPHIC_INPUT, "safety.fs.grep", Duration.ofMillis(200))).find())
                .isInstanceOf(JsHelperException.class)
                .hasMessageContaining("regular expression took longer than 200 ms");

        assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(5));
    }

    @Test
    void ordinaryMatchingAndSplittingBehaveLikeAPlainString() {
        BoundedRegexInput input = BoundedRegexInput.of("alpha, beta ,gamma", "safety.fs.cut");

        assertThat(Pattern.compile("\\s*,\\s*").split(input, -1)).containsExactly("alpha", "beta", "gamma");
        assertThat(Pattern.compile("b(e)ta").matcher(input).find()).isTrue();
        assertThat(input).hasToString("alpha, beta ,gamma");
        assertThat(input.subSequence(0, 5)).hasToString("alpha");
    }

    @Test
    void grepStopsWhenTheToolThreadIsInterrupted() throws Exception {
        Files.writeString(this.workspace.resolve("lines.txt"), CATASTROPHIC_INPUT + "\n");
        SafeFs.FsScope scope = SafeFs.FsScope.confined(this.workspace);

        assertThat(interruptedFailureOf(() -> SafeFs.grep(scope, "lines.txt", CATASTROPHIC_PATTERN, false, 0, false)))
                .contains("safety.fs.grep: interrupted while matching a regular expression");
    }

    @Test
    void searchInFilesAndRegexCutStopWhenTheToolThreadIsInterrupted() throws Exception {
        Files.writeString(this.workspace.resolve("lines.txt"), CATASTROPHIC_INPUT + "\n");
        SafeFs.FsScope scope = SafeFs.FsScope.confined(this.workspace);

        assertThat(interruptedFailureOf(() -> SafeFs.searchInFiles(scope, ".", "*.txt", CATASTROPHIC_PATTERN, false,
                10, 3))).contains("safety.fs.searchInFiles: interrupted");
        assertThat(interruptedFailureOf(() -> SafeFs.cut(scope, "lines.txt", CATASTROPHIC_PATTERN, List.of(1), true)))
                .contains("safety.fs.cut: interrupted");
    }

    @Test
    void jsonSchemaPatternStopsWhenTheToolThreadIsInterrupted() throws Exception {
        String script = "safety.json.validate({ type: 'string', pattern: '" + CATASTROPHIC_PATTERN + "' }, '"
                + CATASTROPHIC_INPUT + "')";

        assertThat(interruptedFailureOf(() -> {
            try (JsHelperTestContext js = new JsHelperTestContext()) {
                return js.error(script);
            }
        })).contains("safety.json.validate: interrupted while matching a regular expression");
    }

    @Test
    void jsonSchemaPatternsStillMatchWithAnchors() {
        try (JsHelperTestContext js = new JsHelperTestContext()) {
            String schema = "{ type: 'string', pattern: '^[a-z]+-\\\\d{2}$' }";
            assertThat(js.eval("safety.json.validate(" + schema + ", 'room-42').valid")).isEqualTo(true);
            assertThat(js.eval("safety.json.validate(" + schema + ", 'room-421').valid")).isEqualTo(false);
        }
    }

    private static String interruptedFailureOf(Callable<?> work) throws Exception {
        ExecutorService toolThread = Executors.newSingleThreadExecutor();
        try {
            Future<String> outcome = toolThread.submit(() -> {
                try {
                    Object returned = work.call();
                    return "returned: " + returned;
                } catch (JsHelperException | IOException e) {
                    return e.getMessage();
                }
            });
            TimeUnit.MILLISECONDS.sleep(300);
            toolThread.shutdownNow();
            return outcome.get(10, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            return String.valueOf(e.getCause());
        } finally {
            toolThread.shutdownNow();
        }
    }
}

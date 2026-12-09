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

import org.springaicommunity.playground.service.tool.policy.EffectivePolicyResolver.EffectivePolicy;
import org.springaicommunity.playground.service.tool.runtime.JsToolExecutor.JsExecutionParams;
import org.springaicommunity.playground.service.tool.runtime.JsToolExecutor.JsExecutionResult;

import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

final class HostHelperScripts {

    static final EffectivePolicy READ_WRITE = policy(true, true);
    static final EffectivePolicy READ_ONLY = policy(true, false);
    static final EffectivePolicy WRITE_ONLY = policy(false, true);
    static final EffectivePolicy NO_FILES = policy(false, false);

    private static final JsToolExecutor EXECUTOR = new JsToolExecutor(30L, null,
            Path.of(System.getProperty("java.io.tmpdir")));

    private HostHelperScripts() {}

    static JsExecutionResult run(String code, EffectivePolicy policy, Path workspace) {
        return EXECUTOR.execute(new JsExecutionParams(Map.of(), code), policy, workspace);
    }

    static Object value(String code, EffectivePolicy policy, Path workspace) {
        JsExecutionResult result = run(code, policy, workspace);
        if (!result.isOk()) throw new AssertionError("script failed: " + result.error());
        return result.result();
    }

    static String error(String code, EffectivePolicy policy, Path workspace) {
        JsExecutionResult result = run(code, policy, workspace);
        if (result.isOk()) throw new AssertionError("expected a failure but got " + result.result());
        return result.error();
    }

    private static EffectivePolicy policy(boolean read, boolean write) {
        return new EffectivePolicy(Set.of(), Set.of(), false, read, write, false, false, 5_000_000L, 30L, false,
                null, null, null);
    }
}

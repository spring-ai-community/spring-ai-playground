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
package org.springaicommunity.playground.config;

import java.util.List;
import java.util.Map;

public final class ChildProcessEnvironment {

    public static final List<String> PRIVATE_VARIABLES = List.of("SPRING_AI_PLAYGROUND_DESKTOP_SHUTDOWN_TOKEN");

    private ChildProcessEnvironment() {
    }

    public static ProcessBuilder scrub(ProcessBuilder builder) {
        scrub(builder.environment());
        return builder;
    }

    public static void scrub(Map<String, String> environment) {
        PRIVATE_VARIABLES.forEach(environment::remove);
    }
}

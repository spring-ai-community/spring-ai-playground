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
package org.springaicommunity.playground.service.mcp.client;

import java.util.Optional;
import java.util.function.Predicate;

final class CauseChain {

    static final int MAX_DEPTH = 16;

    private CauseChain() {
    }

    static Optional<Throwable> first(Throwable failure, Predicate<Throwable> matcher) {
        Throwable current = failure;
        for (int depth = 0; current != null && depth < MAX_DEPTH; depth++) {
            if (matcher.test(current)) return Optional.of(current);
            Throwable next = current.getCause();
            if (next == current) break;
            current = next;
        }
        return Optional.empty();
    }

    static <T extends Throwable> Optional<T> first(Throwable failure, Class<T> type) {
        return first(failure, type::isInstance).map(type::cast);
    }

    static boolean holds(Throwable failure, Class<? extends Throwable> type) {
        return first(failure, type).isPresent();
    }
}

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
package org.springaicommunity.playground.service.management;

import java.util.Objects;
import java.util.Optional;

final class ApprovedPlans<T> {

    private record Pinned<T>(Object input, T plan) {
    }

    private final ThreadLocal<Pinned<T>> current = new ThreadLocal<>();

    T pin(Object input, T plan) {
        this.current.set(new Pinned<>(input, plan));
        return plan;
    }

    Optional<T> take(Object input) {
        Pinned<T> pinned = this.current.get();
        this.current.remove();
        return pinned != null && Objects.equals(pinned.input(), input) ? Optional.ofNullable(pinned.plan())
                : Optional.empty();
    }

    void clear() {
        this.current.remove();
    }

}

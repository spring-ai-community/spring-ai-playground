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

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;

class CauseChainTest {

    private static Throwable wrapped(Throwable innermost, int layers) {
        Throwable current = innermost;
        for (int i = 0; i < layers; i++) {
            current = new IllegalStateException("layer " + i, current);
        }
        return current;
    }

    @Test
    void theFailureItselfAndAnyCauseBelowItAreFound() {
        TimeoutException timeout = new TimeoutException("too slow");

        assertThat(CauseChain.first(timeout, TimeoutException.class)).get().isSameAs(timeout);
        assertThat(CauseChain.first(wrapped(timeout, 3), TimeoutException.class)).get().isSameAs(timeout);
        assertThat(CauseChain.holds(wrapped(timeout, 3), IOException.class)).isFalse();
        assertThat(CauseChain.holds(null, TimeoutException.class)).isFalse();
    }

    @Test
    void theOutermostMatchWins() {
        Throwable chain = wrapped(new IllegalStateException("innermost"), 2);

        assertThat(CauseChain.first(chain, IllegalStateException.class)).get().isSameAs(chain);
    }

    @Test
    void aCauseDeeperThanTheLimitIsNotLookedAt() {
        TimeoutException timeout = new TimeoutException("too slow");

        assertThat(CauseChain.holds(wrapped(timeout, CauseChain.MAX_DEPTH - 1), TimeoutException.class)).isTrue();
        assertThat(CauseChain.holds(wrapped(timeout, CauseChain.MAX_DEPTH), TimeoutException.class)).isFalse();
    }

    @Test
    void aChainThatLoopsBackOnItselfEnds() {
        IllegalStateException outer = new IllegalStateException("outer");
        IllegalArgumentException inner = new IllegalArgumentException("inner", outer);
        outer.initCause(inner);

        assertThat(CauseChain.holds(outer, TimeoutException.class)).isFalse();
        assertThat(CauseChain.first(outer, IllegalArgumentException.class)).get().isSameAs(inner);
    }
}

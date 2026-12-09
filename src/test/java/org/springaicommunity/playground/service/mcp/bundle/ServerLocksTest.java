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
package org.springaicommunity.playground.service.mcp.bundle;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ServerLocksTest {

    @Test
    void namesThatShareABundleFolderImageOrComposeProjectShareOneKey() {
        assertThat(ServerLocks.identityKey("Cafe.Desk")).isEqualTo(ServerLocks.identityKey("cafedesk"));
        assertThat(ServerLocks.identityKey("cafe-desk")).isNotEqualTo(ServerLocks.identityKey("cafe_desk"));
    }

    @Test
    void theSameThreadMayNestButAnotherThreadIsToldTheServerIsBusy() throws Exception {
        CountDownLatch holding = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CompletableFuture<String> holder = CompletableFuture.supplyAsync(() -> ServerLocks.call("lock-desk", () -> {
            String nested = ServerLocks.call("Lock-Desk", () -> "nested");
            holding.countDown();
            try {
                release.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return nested;
        }));
        assertThat(holding.await(10, TimeUnit.SECONDS)).isTrue();

        assertThatThrownBy(() -> ServerLocks.run("LOCK-DESK", () -> { }))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("is busy");
        assertThat(ServerLocks.call("other-desk", () -> "free")).isEqualTo("free");

        release.countDown();
        assertThat(holder.get(10, TimeUnit.SECONDS)).isEqualTo("nested");
        assertThat(ServerLocks.call("lock-desk", () -> "after")).isEqualTo("after");
    }

}

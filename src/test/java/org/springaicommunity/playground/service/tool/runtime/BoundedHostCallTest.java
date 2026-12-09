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

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

class BoundedHostCallTest {

    @Test
    void returnsTheResultOfFastWork() {
        assertThat(BoundedHostCall.run("safety.test", () -> "done")).isEqualTo("done");
    }

    @Test
    void timesOutAndInterruptsSlowWork() throws InterruptedException {
        CountDownLatch interrupted = new CountDownLatch(1);
        assertThatThrownBy(() -> BoundedHostCall.run("safety.test", Duration.ofMillis(200), () -> {
            try {
                Thread.sleep(10_000);
            } catch (InterruptedException e) {
                interrupted.countDown();
            }
            return null;
        })).isInstanceOfSatisfying(JsHelperException.class, error -> {
            assertThat(error.reason()).isEqualTo("timeout");
            assertThat(error.getMessage()).isEqualTo("safety.test: timed out after 0 s");
        });
        assertThat(interrupted.await(5, TimeUnit.SECONDS)).isTrue();
    }

    @Test
    void mapsFailuresToHelperExceptions() {
        JsHelperException original = HostHelperSupport.invalid("safety.test", "bad", "bad input");
        assertThatThrownBy(() -> BoundedHostCall.run("safety.test", () -> {
            throw original;
        })).isSameAs(original);
        assertThatThrownBy(() -> BoundedHostCall.run("safety.test", () -> {
            throw new IOException("disk gone");
        })).isInstanceOfSatisfying(JsHelperException.class, error -> {
            assertThat(error.kind()).isEqualTo(JsHelperException.Kind.HELPER_RUNTIME);
            assertThat(error.reason()).isEqualTo("io");
            assertThat(error.getMessage()).isEqualTo("safety.test: disk gone");
        });
        assertThatThrownBy(() -> BoundedHostCall.run("safety.test", () -> {
            throw new IllegalStateException("broken");
        })).isInstanceOfSatisfying(JsHelperException.class, error -> assertThat(error.reason()).isEqualTo("failed"));
    }

    @Test
    void refusesWorkWhenEveryWorkerAndTheQueueAreBusy() throws InterruptedException {
        int callers = 60;
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch finished = new CountDownLatch(callers);
        List<String> reasons = new CopyOnWriteArrayList<>();
        List<String> messages = new CopyOnWriteArrayList<>();
        try (ExecutorService callerThreads = Executors.newFixedThreadPool(callers)) {
            for (int i = 0; i < callers; i++) {
                callerThreads.submit(() -> {
                    try {
                        BoundedHostCall.run("safety.test", Duration.ofSeconds(30), () -> release.await(30, TimeUnit.SECONDS));
                        reasons.add("completed");
                    } catch (JsHelperException e) {
                        reasons.add(e.reason());
                        messages.add(e.getMessage());
                    } finally {
                        finished.countDown();
                    }
                });
            }
            await().atMost(Duration.ofSeconds(20)).until(() -> reasons.contains("busy"));
            release.countDown();
            assertThat(finished.await(30, TimeUnit.SECONDS)).isTrue();
        }
        assertThat(reasons).contains("busy", "completed").containsOnly("busy", "completed");
        assertThat(messages).allMatch("safety.test: too many concurrent host helper calls"::equals);
        assertThat(BoundedHostCall.run("safety.test", () -> "free again")).isEqualTo("free again");
    }

    @Test
    void reportsAnInterruptedCallerAndKeepsItsInterruptFlag() throws InterruptedException {
        CountDownLatch workStarted = new CountDownLatch(1);
        CountDownLatch workInterrupted = new CountDownLatch(1);
        AtomicReference<JsHelperException> failure = new AtomicReference<>();
        AtomicBoolean flagKept = new AtomicBoolean();
        Thread caller = new Thread(() -> {
            try {
                BoundedHostCall.run("safety.test", () -> {
                    workStarted.countDown();
                    try {
                        Thread.sleep(30_000);
                    } catch (InterruptedException e) {
                        workInterrupted.countDown();
                    }
                    return null;
                });
            } catch (JsHelperException e) {
                failure.set(e);
                flagKept.set(Thread.currentThread().isInterrupted());
            }
        });
        caller.start();
        assertThat(workStarted.await(10, TimeUnit.SECONDS)).isTrue();
        caller.interrupt();
        caller.join(10_000);
        assertThat(failure.get()).isNotNull();
        assertThat(failure.get().reason()).isEqualTo("interrupted");
        assertThat(failure.get().getMessage()).isEqualTo("safety.test: interrupted");
        assertThat(flagKept).isTrue();
        assertThat(workInterrupted.await(10, TimeUnit.SECONDS)).isTrue();
    }

    @Test
    void reportsExhaustedMemoryAndFailuresWithoutAMessage() {
        assertThatThrownBy(() -> BoundedHostCall.run("safety.test", () -> {
            throw new OutOfMemoryError("simulated");
        })).isInstanceOfSatisfying(JsHelperException.class, error -> {
            assertThat(error.reason()).isEqualTo("out-of-memory");
            assertThat(error.getMessage()).isEqualTo("safety.test: input too large to process");
        });
        assertThatThrownBy(() -> BoundedHostCall.run("safety.test", () -> {
            throw new IllegalStateException();
        })).isInstanceOf(JsHelperException.class).hasMessage("safety.test: IllegalStateException");
    }
}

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

import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.UnaryOperator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

class QuestionAwareDeadlineTest {

    private static final Duration IDLE = Duration.ofMillis(400);

    private final McpNotificationStore store = new McpNotificationStore();
    private final QuestionAwareDeadline deadline =
            new QuestionAwareDeadline("desk", IDLE, this.store, UnaryOperator.identity());

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    private static void sleep(Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    @Test
    void quickCallReturnsItsValueAndKeepsTheCallerMdc() {
        MDC.put("conv", "Chat-1");

        String seen = this.deadline.call(() -> "conv=" + MDC.get("conv"));

        assertThat(seen).isEqualTo("conv=Chat-1");
    }

    @Test
    void failureFromTheServerComesBackUnchanged() {
        McpError required = McpError.URL_ELICITATION_REQUIRED.apply(List.of(
                new McpSchema.ElicitUrlRequest("Pay", "https://pay.example/42", "pay-1", null)));

        assertThatThrownBy(() -> this.deadline.call(() -> {
            throw required;
        })).isSameAs(required);
    }

    @Test
    void silentServerTimesOutAfterTheIdleTimeoutAndTheCallIsInterrupted() {
        AtomicBoolean interrupted = new AtomicBoolean();
        long startedAt = System.nanoTime();

        assertThatThrownBy(() -> this.deadline.call(() -> {
            try {
                Thread.sleep(Duration.ofSeconds(10));
            } catch (InterruptedException e) {
                interrupted.set(true);
            }
            return "late";
        })).isInstanceOf(IllegalStateException.class).hasCauseInstanceOf(TimeoutException.class)
                .hasMessageContaining("desk");

        assertThat(Duration.ofNanos(System.nanoTime() - startedAt)).isLessThan(Duration.ofSeconds(3));
        await().atMost(Duration.ofSeconds(2)).untilTrue(interrupted);
    }

    @Test
    void callWaitsWhileTheUserIsAnsweringAndGetsAFreshIdleWindowAfterwards() throws Exception {
        CountDownLatch questionAsked = new CountDownLatch(1);
        AtomicReference<CompletableFuture<McpSchema.ElicitResult>> answer = new AtomicReference<>();
        CompletableFuture<String> call = CompletableFuture.supplyAsync(() -> this.deadline.call(() -> {
            answer.set(this.store.awaitElicitationResponse("desk",
                    new McpSchema.ElicitUrlRequest("Sign in", "https://auth.example", "flow-1", null),
                    Duration.ofMinutes(1)));
            questionAsked.countDown();
            McpSchema.ElicitResult result = answer.get().join();
            sleep(IDLE.dividedBy(2));
            return "answered " + result.action();
        }));
        assertThat(questionAsked.await(2, TimeUnit.SECONDS)).isTrue();

        sleep(IDLE.multipliedBy(4));
        assertThat(call).isNotDone();
        String pendingId = this.store.snapshotPendingElicitations("desk").getFirst().id();
        this.store.completeElicitation("desk", pendingId,
                new McpSchema.ElicitResult(McpSchema.ElicitResult.Action.ACCEPT, null));

        assertThat(call.get(3, TimeUnit.SECONDS)).isEqualTo("answered ACCEPT");
    }

    @Test
    void questionOnAnotherServerDoesNotHoldThisCall() {
        this.store.awaitElicitationResponse("other-desk",
                McpSchema.ElicitFormRequest.builder("Pick", Map.of()).build(), Duration.ofMinutes(1));

        assertThatThrownBy(() -> this.deadline.call(() -> {
            sleep(Duration.ofSeconds(10));
            return "late";
        })).hasCauseInstanceOf(TimeoutException.class);
    }

    @Test
    void aCheckedFailureIsWrappedAndAnErrorComesBackAsItIs() {
        IOException checked = new IOException("connection reset");
        AssertionError error = new AssertionError("broken invariant");

        assertThatThrownBy(() -> this.deadline.call(() -> sneakyThrow(checked)))
                .isInstanceOf(IllegalStateException.class).hasCause(checked);
        assertThatThrownBy(() -> this.deadline.call(() -> {
            throw error;
        })).isSameAs(error);
    }

    @Test
    void aCallerThatIsInterruptedWhileWaitingStopsTheCallAndStaysInterrupted() throws Exception {
        CountDownLatch callStarted = new CountDownLatch(1);
        AtomicBoolean callInterrupted = new AtomicBoolean();
        AtomicBoolean callerStillInterrupted = new AtomicBoolean();
        AtomicReference<Throwable> thrown = new AtomicReference<>();
        Thread caller = new Thread(() -> {
            try {
                this.deadline.call(() -> {
                    callStarted.countDown();
                    try {
                        Thread.sleep(Duration.ofSeconds(10));
                    } catch (InterruptedException e) {
                        callInterrupted.set(true);
                    }
                    return "late";
                });
            } catch (RuntimeException e) {
                thrown.set(e);
                callerStillInterrupted.set(Thread.currentThread().isInterrupted());
            }
        }, "interrupted-caller");
        caller.start();
        assertThat(callStarted.await(5, TimeUnit.SECONDS)).isTrue();

        caller.interrupt();
        caller.join(Duration.ofSeconds(5).toMillis());

        assertThat(thrown.get()).isInstanceOf(IllegalStateException.class)
                .hasMessage("Interrupted while waiting for MCP server desk")
                .hasCauseInstanceOf(InterruptedException.class);
        assertThat(callerStillInterrupted).isTrue();
        await().atMost(Duration.ofSeconds(2)).untilTrue(callInterrupted);
    }

    @Test
    void theCallRunsInsideTheCallersTraceAndWithoutAnMdcWhenTheCallerHasNone() {
        AtomicBoolean traced = new AtomicBoolean();
        QuestionAwareDeadline tracing = new QuestionAwareDeadline("desk", IDLE, this.store, action -> () -> {
            traced.set(true);
            action.run();
        });

        String seen = tracing.call(() -> "conv=" + MDC.get("conv"));

        assertThat(seen).isEqualTo("conv=null");
        assertThat(traced).isTrue();
    }

    @SuppressWarnings("unchecked")
    private static <T, E extends Throwable> T sneakyThrow(Throwable failure) throws E {
        throw (E) failure;
    }
}

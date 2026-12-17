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

import org.slf4j.MDC;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

public final class QuestionAwareDeadline {

    static final Duration POLL_INTERVAL = Duration.ofMillis(250);
    private static final ExecutorService CALLS =
            Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name("mcp-client-call-", 0).factory());

    private final String serverKey;
    private final Duration idleTimeout;
    private final McpNotificationStore notificationStore;
    private final UnaryOperator<Runnable> callerTrace;

    public QuestionAwareDeadline(String serverKey, Duration idleTimeout, McpNotificationStore notificationStore,
            UnaryOperator<Runnable> callerTrace) {
        this.serverKey = serverKey;
        this.idleTimeout = idleTimeout;
        this.notificationStore = notificationStore;
        this.callerTrace = callerTrace;
    }

    public <T> T call(Supplier<T> action) {
        AtomicReference<T> result = new AtomicReference<>();
        Map<String, String> callerMdc = MDC.getCopyOfContextMap();
        Runnable traced = this.callerTrace.apply(() -> result.set(action.get()));
        Future<?> running = CALLS.submit(() -> {
            if (callerMdc != null) MDC.setContextMap(callerMdc);
            try {
                traced.run();
            } finally {
                MDC.clear();
            }
        });
        long startedAt = System.nanoTime();
        while (true) {
            long remaining = remainingNanos(startedAt);
            if (remaining <= 0) {
                running.cancel(true);
                throw timedOut();
            }
            try {
                running.get(Math.min(remaining, POLL_INTERVAL.toNanos()), TimeUnit.NANOSECONDS);
                return result.get();
            } catch (TimeoutException e) {
                continue;
            } catch (ExecutionException e) {
                throw rethrown(e.getCause());
            } catch (InterruptedException e) {
                running.cancel(true);
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while waiting for MCP server " + this.serverKey, e);
            }
        }
    }

    private long remainingNanos(long startedAt) {
        if (this.notificationStore.awaitsAnswer(this.serverKey)) return POLL_INTERVAL.toNanos();
        long quietSince = this.notificationStore.lastQuestionActivityNanos(this.serverKey)
                .filter(activity -> activity - startedAt > 0)
                .orElse(startedAt);
        return this.idleTimeout.toNanos() - (System.nanoTime() - quietSince);
    }

    private IllegalStateException timedOut() {
        String message = "No response from MCP server " + this.serverKey + " within " + this.idleTimeout.toSeconds()
                + " s (MCP client request timeout).";
        return new IllegalStateException(message, new TimeoutException(message));
    }

    private static RuntimeException rethrown(Throwable cause) {
        if (cause instanceof RuntimeException runtimeException) return runtimeException;
        if (cause instanceof Error error) throw error;
        return new IllegalStateException(cause);
    }
}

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

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

final class BoundedHostCall {

    private static final int WORKERS = 4;
    private static final int QUEUE_CAPACITY = 32;
    private static final AtomicInteger THREAD_COUNTER = new AtomicInteger();
    private static final ThreadPoolExecutor POOL = newPool();

    private BoundedHostCall() {}

    static <T> T run(String helper, Callable<T> work) {
        return run(helper, HostHelperLimits.CALL_TIMEOUT, work);
    }

    static <T> T run(String helper, Duration timeout, Callable<T> work) {
        Future<T> future;
        try {
            future = POOL.submit(work);
        } catch (RejectedExecutionException e) {
            throw new JsHelperException(JsHelperException.Kind.HELPER_RUNTIME, helper, "busy",
                    helper + ": too many concurrent host helper calls", e);
        }
        try {
            return future.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            throw new JsHelperException(JsHelperException.Kind.HELPER_RUNTIME, helper, "timeout",
                    helper + ": timed out after " + timeout.toSeconds() + " s", e);
        } catch (InterruptedException e) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            throw new JsHelperException(JsHelperException.Kind.HELPER_RUNTIME, helper, "interrupted",
                    helper + ": interrupted", e);
        } catch (ExecutionException e) {
            throw asHelperException(helper, e.getCause());
        }
    }

    private static JsHelperException asHelperException(String helper, Throwable cause) {
        if (cause instanceof JsHelperException helperException) {
            return helperException;
        }
        if (cause instanceof IOException) {
            return new JsHelperException(JsHelperException.Kind.HELPER_RUNTIME, helper, "io",
                    helper + ": " + cause.getMessage(), cause);
        }
        if (cause instanceof OutOfMemoryError) {
            return new JsHelperException(JsHelperException.Kind.HELPER_RUNTIME, helper, "out-of-memory",
                    helper + ": input too large to process", cause);
        }
        String message = cause == null || cause.getMessage() == null
                ? (cause == null ? "unknown error" : cause.getClass().getSimpleName()) : cause.getMessage();
        return new JsHelperException(JsHelperException.Kind.HELPER_RUNTIME, helper, "failed",
                helper + ": " + message, cause);
    }

    private static ThreadPoolExecutor newPool() {
        ThreadPoolExecutor pool = new ThreadPoolExecutor(WORKERS, WORKERS, 30, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(QUEUE_CAPACITY),
                runnable -> new Thread(runnable, "js-host-helper-" + THREAD_COUNTER.incrementAndGet()));
        pool.allowCoreThreadTimeOut(true);
        return pool;
    }
}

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

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

final class ServerLocks {

    private static final Map<String, ReentrantLock> LOCKS = new ConcurrentHashMap<>();

    private ServerLocks() {
    }

    static String identityKey(String serverName) {
        return serverName.toLowerCase(Locale.ROOT).replace(".", "");
    }

    static <T> T call(String serverName, Supplier<T> action) {
        if (serverName == null) return action.get();
        ReentrantLock lock = LOCKS.computeIfAbsent(identityKey(serverName), key -> new ReentrantLock());
        if (!lock.tryLock()) {
            throw new IllegalStateException("Server '" + serverName + "' is busy with another export, run, stop or "
                    + "delete; try again when it finishes");
        }
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }

    static void run(String serverName, Runnable action) {
        call(serverName, () -> {
            action.run();
            return null;
        });
    }

}

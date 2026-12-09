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

import org.graalvm.polyglot.Value;
import org.graalvm.polyglot.proxy.ProxyArray;

public final class JsBytes implements ProxyArray {

    private final byte[] bytes;

    public JsBytes(byte[] bytes) {
        this.bytes = bytes;
    }

    public byte[] bytes() {
        return this.bytes;
    }

    @Override
    public Object get(long index) {
        if (index < 0 || index >= this.bytes.length) {
            throw new ArrayIndexOutOfBoundsException("index " + index + " out of range 0.." + this.bytes.length);
        }
        return this.bytes[(int) index] & 0xFF;
    }

    @Override
    public void set(long index, Value value) {
        throw new UnsupportedOperationException("byte arrays returned by host helpers are read-only");
    }

    @Override
    public long getSize() {
        return this.bytes.length;
    }
}

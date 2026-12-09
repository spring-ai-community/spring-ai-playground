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

import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.HostAccess;
import org.graalvm.polyglot.PolyglotException;
import org.graalvm.polyglot.Value;
import tools.jackson.databind.ObjectMapper;

final class JsHelperTestContext implements AutoCloseable {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String HEX = """
            globalThis.toHex = bytes => Array.from(bytes).map(value => (value & 0xff).toString(16).padStart(2, '0')).join('');
            """;

    private final Context context;

    JsHelperTestContext() {
        this.context = Context.newBuilder("js")
                .allowExperimentalOptions(true)
                .option("js.text-encoding", "true")
                .allowHostAccess(HostAccess.newBuilder().allowPublicAccess(true).build())
                .allowHostClassLookup(className -> false)
                .build();
        Value bindings = this.context.getBindings("js");
        JsRuntimeGlobals.installCrypto(bindings);
        JsRuntimeGlobals.installSafety(bindings, null, null);
        this.context.eval("js", HEX);
    }

    Object eval(String expression) {
        Value value = this.context.eval("js", "JSON.stringify((() => { return " + expression + "; })())");
        return MAPPER.readValue(value.asString(), Object.class);
    }

    String error(String expression) {
        try {
            this.context.eval("js", expression);
        } catch (PolyglotException e) {
            return e.getMessage();
        }
        throw new AssertionError("expected an error from: " + expression);
    }

    void bind(String name, Object value) {
        this.context.getBindings("js").putMember(name, value);
    }

    @Override
    public void close() {
        this.context.close();
    }
}

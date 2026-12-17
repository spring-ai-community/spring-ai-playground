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

import org.graalvm.polyglot.proxy.ProxyExecutable;
import org.graalvm.polyglot.proxy.ProxyObject;

import java.util.LinkedHashMap;
import java.util.Map;

public final class JsUtilityHelpers {

    private JsUtilityHelpers() {}

    public static void install(Map<String, Object> safety, Map<String, Object> parser) {
        parser.put("feed", (ProxyExecutable) JsFeedHelpers::parseFeed);
        safety.put("text", JsTextHelpers.proxy());
        safety.put("json", JsJsonHelpers.proxy());
        safety.put("jwt", JsJwtHelpers.proxy());
        safety.put("math", JsMathHelpers.proxy());
        safety.put("crypto", cryptoProxy());
    }

    private static ProxyObject cryptoProxy() {
        Map<String, Object> crypto = new LinkedHashMap<>();
        crypto.put("passwordHash", (ProxyExecutable) JsPasswordHelpers::passwordHash);
        crypto.put("passwordVerify", (ProxyExecutable) JsPasswordHelpers::passwordVerify);
        return ProxyObject.fromMap(crypto);
    }
}

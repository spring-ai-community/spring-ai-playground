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

import com.knuddels.jtokkit.Encodings;
import com.knuddels.jtokkit.api.Encoding;
import com.knuddels.jtokkit.api.EncodingRegistry;
import com.knuddels.jtokkit.api.EncodingType;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.graalvm.polyglot.Value;
import org.graalvm.polyglot.proxy.ProxyExecutable;
import org.graalvm.polyglot.proxy.ProxyObject;

import java.util.LinkedHashMap;
import java.util.Map;

final class JsTextHelpers {

    static final int MAX_TOKEN_TEXT_CHARS = 2_000_000;
    static final int MAX_MARKDOWN_CHARS = 1_000_000;

    private static final String COUNT_TOKENS = "safety.text.countTokens";
    private static final String MARKDOWN_TO_HTML = "safety.text.markdownToHtml";
    private static final Map<String, EncodingType> ENCODINGS = Map.of(
            "cl100k_base", EncodingType.CL100K_BASE,
            "o200k_base", EncodingType.O200K_BASE);
    private static final Parser MARKDOWN_PARSER = Parser.builder().build();

    private JsTextHelpers() {}

    static ProxyObject proxy() {
        Map<String, Object> text = new LinkedHashMap<>();
        text.put("countTokens", (ProxyExecutable) JsTextHelpers::countTokens);
        text.put("markdownToHtml", (ProxyExecutable) JsTextHelpers::markdownToHtml);
        return ProxyObject.fromMap(text);
    }

    static Object countTokens(Value[] args) {
        String text = HostHelperSupport.requireString(args, 0, COUNT_TOKENS, "text", MAX_TOKEN_TEXT_CHARS);
        String encodingName = HostHelperSupport.present(args, 1) ? HostHelperSupport.asText(args[1]) : "cl100k_base";
        EncodingType type = ENCODINGS.get(encodingName);
        if (type == null) {
            throw HostHelperSupport.invalid(COUNT_TOKENS, "unsupported-encoding",
                    "encoding must be one of " + String.join(", ", ENCODINGS.keySet().stream().sorted().toList()));
        }
        Encoding encoding = Registry.INSTANCE.getEncoding(type);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("encoding", encodingName);
        result.put("tokens", encoding.countTokensOrdinary(text));
        result.put("characters", text.codePointCount(0, text.length()));
        return HostHelperSupport.toGuest(result);
    }

    static Object markdownToHtml(Value[] args) {
        String markdown = HostHelperSupport.requireString(args, 0, MARKDOWN_TO_HTML, "markdown", MAX_MARKDOWN_CHARS);
        boolean allowHtml = HostHelperSupport.optionBoolean(HostHelperSupport.options(args, 1), "allowHtml", false);
        HtmlRenderer renderer = HtmlRenderer.builder()
                .escapeHtml(!allowHtml)
                .sanitizeUrls(true)
                .build();
        return renderer.render(MARKDOWN_PARSER.parse(markdown));
    }

    private static final class Registry {
        private static final EncodingRegistry INSTANCE = Encodings.newLazyEncodingRegistry();
    }
}

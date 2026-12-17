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
import org.springframework.lang.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

public final class UrlElicitationRequired {

    static final String ELICITATIONS_FIELD = "elicitations";

    private UrlElicitationRequired() {
    }

    public static <T> T callAfterRequiredLinks(Supplier<T> invocation,
            Function<McpSchema.ElicitUrlRequest, McpSchema.ElicitResult> answerLink) {
        try {
            return invocation.get();
        } catch (RuntimeException e) {
            List<McpSchema.ElicitUrlRequest> requiredLinks = requestsIn(e);
            if (requiredLinks.isEmpty()) throw e;
            for (McpSchema.ElicitUrlRequest requiredLink : requiredLinks) {
                McpSchema.ElicitResult answer = answerLink.apply(requiredLink);
                if (answer.action() != McpSchema.ElicitResult.Action.ACCEPT) {
                    throw new IllegalStateException("The server needs the link " + requiredLink.url()
                            + " finished before it runs this tool, and it was not (" + answer.action() + ").", e);
                }
            }
            return invocation.get();
        }
    }

    public static List<McpSchema.ElicitUrlRequest> requestsIn(Throwable failure) {
        return CauseChain.first(failure, UrlElicitationRequired::asksForLinks)
                .map(McpError.class::cast)
                .map(mcpError -> requestsFrom(mcpError.getJsonRpcError().data()))
                .orElse(List.of());
    }

    private static boolean asksForLinks(Throwable failure) {
        return failure instanceof McpError mcpError && mcpError.getJsonRpcError() != null
                && Integer.valueOf(McpSchema.ErrorCodes.URL_ELICITATION_REQUIRED)
                .equals(mcpError.getJsonRpcError().code());
    }

    static List<McpSchema.ElicitUrlRequest> requestsFrom(Object errorData) {
        if (!(errorData instanceof Map<?, ?> dataMap)
                || !(dataMap.get(ELICITATIONS_FIELD) instanceof List<?> entries)) {
            return List.of();
        }
        List<McpSchema.ElicitUrlRequest> requests = new ArrayList<>();
        for (Object entry : entries) {
            if (entry instanceof McpSchema.ElicitUrlRequest urlRequest) {
                requests.add(urlRequest);
            } else if (entry instanceof Map<?, ?> entryMap && entryMap.get("url") instanceof String url) {
                requests.add(new McpSchema.ElicitUrlRequest(textOrNull(entryMap.get("message")), url,
                        textOrNull(entryMap.get("elicitationId")), null));
            }
        }
        return List.copyOf(requests);
    }

    @Nullable
    private static String textOrNull(Object value) {
        return value instanceof String text ? text : null;
    }
}

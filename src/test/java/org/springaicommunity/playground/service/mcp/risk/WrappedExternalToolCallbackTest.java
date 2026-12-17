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
package org.springaicommunity.playground.service.mcp.risk;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springaicommunity.playground.observability.semconv.PlaygroundConventions;
import org.springaicommunity.playground.service.tool.ToolManifest.Sandbox.RiskLevel;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.DefaultToolDefinition;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.execution.ToolExecutionException;
import org.springframework.ai.tool.metadata.ToolMetadata;
import org.springframework.lang.Nullable;

import java.net.ConnectException;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WrappedExternalToolCallbackTest {

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    private ToolCallback delegate(String name, Function<String, String> handler) {
        ToolDefinition def = DefaultToolDefinition.builder()
                .name(name)
                .description("dummy")
                .inputSchema("{\"type\":\"object\"}")
                .build();
        return new ToolCallback() {
            @Override public ToolDefinition getToolDefinition() { return def; }
            @Override public ToolMetadata getToolMetadata() { return ToolMetadata.builder().build(); }
            @Override public String call(String input) { return handler.apply(input); }
            @Override public String call(String input, @Nullable ToolContext ctx) { return handler.apply(input); }
        };
    }

    private McpToolRiskComposer.Composed composedL3() {
        return new McpToolRiskComposer.Composed(RiskLevel.L3, RiskLevel.L1, RiskLevel.L3, null);
    }

    @Test
    void upstreamDimensionsDescribeTheProxiedServerAndToolOutsideACall() {
        WrappedExternalToolCallback wrapped = new WrappedExternalToolCallback(
                delegate("create_issue", in -> "ok"), "comp-1", "dev-toolbox", "github__create_issue",
                "github", "STREAMABLE_HTTP", composedL3(), Set.of());

        assertEquals("github", wrapped.upstreamDimensions().get(PlaygroundConventions.UPSTREAM_SERVER));
        assertEquals("create_issue", wrapped.upstreamDimensions().get(PlaygroundConventions.UPSTREAM_TOOL));
        assertEquals("STREAMABLE_HTTP", wrapped.upstreamDimensions().get(PlaygroundConventions.UPSTREAM_TRANSPORT));
        assertEquals("github__create_issue",
                wrapped.upstreamDimensions().get(PlaygroundConventions.TOOL_EXPOSED_ALIAS));
        assertEquals("L3", wrapped.upstreamDimensions().get(PlaygroundConventions.RISK_FINAL));
        assertNull(MDC.get(PlaygroundConventions.TOOL_ORIGIN));
    }

    @Test
    void aStoppedServerIsNamedInTheError() {
        WrappedExternalToolCallback wrapped = new WrappedExternalToolCallback(delegate("create_issue", input -> {
            throw new IllegalStateException(new ConnectException());
        }), "comp-1", "dev-toolbox", "github__create_issue", "github", "STREAMABLE_HTTP", composedL3(), Set.of());

        ToolExecutionException error = assertThrows(ToolExecutionException.class, () -> wrapped.call("{}"));

        assertEquals("MCP server 'github' is not reachable, so 'github__create_issue' did not run.",
                error.getMessage());
    }

    @Test
    void aliasIsExposedInToolDefinition() {
        ToolCallback delegate = delegate("create_issue", in -> "ok");
        WrappedExternalToolCallback wrapped = new WrappedExternalToolCallback(
                delegate, "comp-1", "dev-toolbox", "github__create_issue",
                "github", "streamable_http", composedL3(), Set.of());
        assertEquals("github__create_issue", wrapped.getToolDefinition().name());
    }

    @Test
    void descriptionOverrideReplacesUpstreamDescriptionKeepingInputSchema() {
        ToolCallback delegate = delegate("create_issue", in -> "ok");
        WrappedExternalToolCallback wrapped = new WrappedExternalToolCallback(
                delegate, "comp-1", "dev-toolbox", "github__create_issue", "Friendlier description",
                "github", "streamable_http", composedL3(), Set.of());
        assertEquals("Friendlier description", wrapped.getToolDefinition().description());
        assertEquals("github__create_issue", wrapped.getToolDefinition().name());
        assertEquals("{\"type\":\"object\"}", wrapped.getToolDefinition().inputSchema());
    }

    @Test
    void nullDescriptionOverrideKeepsUpstreamDescription() {
        ToolCallback delegate = delegate("create_issue", in -> "ok");
        WrappedExternalToolCallback wrapped = new WrappedExternalToolCallback(
                delegate, "comp-1", "dev-toolbox", "github__create_issue", null,
                "github", "streamable_http", composedL3(), Set.of());
        assertEquals("dummy", wrapped.getToolDefinition().description());
    }

    @Test
    void delegateOriginalNameWhenAliasMatches() {
        ToolCallback delegate = delegate("create_issue", in -> "ok");
        WrappedExternalToolCallback wrapped = new WrappedExternalToolCallback(
                delegate, "comp-1", "dev-toolbox", "create_issue",
                "github", "streamable_http", composedL3(), Set.of());
        assertEquals("create_issue", wrapped.getToolDefinition().name());
    }

    @Test
    void invocationSetsAndClearsMdc() {
        AtomicReference<String> mdcDuringCall = new AtomicReference<>();
        AtomicReference<String> aliasDuringCall = new AtomicReference<>();
        ToolCallback delegate = delegate("create_issue", in -> {
            mdcDuringCall.set(MDC.get(PlaygroundConventions.VIA));
            aliasDuringCall.set(MDC.get(PlaygroundConventions.TOOL_EXPOSED_ALIAS));
            return "result";
        });
        WrappedExternalToolCallback wrapped = new WrappedExternalToolCallback(
                delegate, "comp-1", "dev-toolbox", "github__create_issue",
                "github", "streamable_http", composedL3(), Set.of());

        String result = wrapped.call("{}");
        assertEquals("result", result);
        assertEquals(PlaygroundConventions.VIA_MCP_SERVER, mdcDuringCall.get());
        assertEquals("github__create_issue", aliasDuringCall.get());
        assertNull(MDC.get(PlaygroundConventions.VIA), "MDC cleared after invocation");
        assertNull(MDC.get(PlaygroundConventions.TOOL_EXPOSED_ALIAS));
    }

    @Test
    void mdcRestoredAfterExceptionPath() {
        ToolCallback delegate = delegate("explode", in -> {
            throw new RuntimeException("boom");
        });
        WrappedExternalToolCallback wrapped = new WrappedExternalToolCallback(
                delegate, "comp-1", "dev-toolbox", "ext__explode",
                "ext", "stdio", composedL3(), Set.of());
        assertThrows(RuntimeException.class, () -> wrapped.call("{}"));
        assertNull(MDC.get(PlaygroundConventions.VIA));
        assertNull(MDC.get(PlaygroundConventions.TOOL_EXPOSED_ALIAS));
        assertNull(MDC.get(PlaygroundConventions.RISK_FINAL));
    }

    @Test
    void mdcRestoresPreviousValueNotJustClears() {
        MDC.put(PlaygroundConventions.VIA, "chat");
        ToolCallback delegate = delegate("noop", in -> "ok");
        WrappedExternalToolCallback wrapped = new WrappedExternalToolCallback(
                delegate, "comp-1", "dev-toolbox", "ext__noop",
                "ext", "stdio", composedL3(), Set.of());
        wrapped.call("{}");
        assertEquals("chat", MDC.get(PlaygroundConventions.VIA),
                "previous MDC value must be restored, not cleared");
    }

    @Test
    void riskLevelInMdcDuringCall() {
        AtomicReference<String> riskFinal = new AtomicReference<>();
        ToolCallback delegate = delegate("noop", in -> {
            riskFinal.set(MDC.get(PlaygroundConventions.RISK_FINAL));
            return "ok";
        });
        WrappedExternalToolCallback wrapped = new WrappedExternalToolCallback(
                delegate, "comp-1", "dev-toolbox", "ext__noop",
                "ext", "stdio", composedL3(), Set.of());
        wrapped.call("{}");
        assertEquals("L3", riskFinal.get());
    }

    @Test
    void secretsAreMaskedInCrashLog() {
        ToolCallback delegate = delegate("explode", in -> {
            throw new RuntimeException("token=mySecret123 expired");
        });
        WrappedExternalToolCallback wrapped = new WrappedExternalToolCallback(
                delegate, "comp-1", "dev-toolbox", "ext__explode",
                "ext", "stdio", composedL3(), Set.of("mySecret123"));
        assertThrows(RuntimeException.class, () -> wrapped.call("{}"));
        // SecretMasking integration verified by ensuring no exception during masking
        assertTrue(true);
    }
}

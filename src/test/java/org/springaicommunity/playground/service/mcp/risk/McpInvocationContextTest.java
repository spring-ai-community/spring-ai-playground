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

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class McpInvocationContextTest {

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void forWrappedExternalFillsAllDimensions() {
        McpInvocationContext context = McpInvocationContext.forWrappedExternal("cid1",
                "comp1", "Composition One", "github__list_repos",
                "GitHub", "list_repos", "streamable_http",
                RiskLevel.L3, RiskLevel.L1, RiskLevel.L2, null);

        Map<String, String> mdc = context.toMdc();
        assertEquals("cid1", mdc.get(PlaygroundConventions.CALL_ID));
        assertEquals(PlaygroundConventions.VIA_MCP_SERVER, mdc.get(PlaygroundConventions.VIA));
        assertEquals(PlaygroundConventions.ORIGIN_WRAPPED_EXTERNAL, mdc.get(PlaygroundConventions.TOOL_ORIGIN));
        assertEquals("comp1", mdc.get(PlaygroundConventions.COMPOSITION_ID));
        assertEquals("Composition One", mdc.get(PlaygroundConventions.COMPOSITION_NAME));
        assertEquals("github__list_repos", mdc.get(PlaygroundConventions.TOOL_EXPOSED_ALIAS));
        assertEquals("GitHub", mdc.get(PlaygroundConventions.UPSTREAM_SERVER));
        assertEquals("list_repos", mdc.get(PlaygroundConventions.UPSTREAM_TOOL));
        assertEquals("streamable_http", mdc.get(PlaygroundConventions.UPSTREAM_TRANSPORT));
        assertEquals("L3", mdc.get(PlaygroundConventions.RISK_FINAL));
        assertEquals("L1", mdc.get(PlaygroundConventions.RISK_SERVER));
        assertEquals("L2", mdc.get(PlaygroundConventions.RISK_PUBLISH));
        assertEquals("", mdc.get(PlaygroundConventions.RISK_FLOOR_TRIGGER));
    }

    @Test
    void forInternalJsLeavesUpstreamFieldsEmpty() {
        McpInvocationContext context = McpInvocationContext.forInternalJs("cid2", PlaygroundConventions.VIA_CHAT,
                RiskLevel.L0);

        Map<String, String> mdc = context.toMdc();
        assertEquals(PlaygroundConventions.ORIGIN_INTERNAL_JS, mdc.get(PlaygroundConventions.TOOL_ORIGIN));
        assertEquals(PlaygroundConventions.VIA_CHAT, mdc.get(PlaygroundConventions.VIA));
        assertEquals("", mdc.get(PlaygroundConventions.COMPOSITION_ID));
        assertEquals("", mdc.get(PlaygroundConventions.UPSTREAM_SERVER));
        assertEquals("L0", mdc.get(PlaygroundConventions.RISK_FINAL));
        assertEquals("L0", mdc.get(PlaygroundConventions.RISK_PUBLISH));
        assertEquals("", mdc.get(PlaygroundConventions.RISK_SERVER));
    }

    @Test
    void pushMdcSnapshotsAndPopRestoresPreviousValues() {
        MDC.put(PlaygroundConventions.CALL_ID, "previous-cid");
        MDC.put(PlaygroundConventions.VIA, "previous-via");

        McpInvocationContext context = McpInvocationContext.forWrappedExternal("inner-cid",
                "comp", "Comp", "alias", "Server", "tool", "stdio",
                RiskLevel.L1, RiskLevel.L1, RiskLevel.L1, null);

        Map<String, String> snapshot = context.pushMdc();
        assertEquals("inner-cid", MDC.get(PlaygroundConventions.CALL_ID));
        assertEquals(PlaygroundConventions.VIA_MCP_SERVER, MDC.get(PlaygroundConventions.VIA));
        assertEquals("comp", MDC.get(PlaygroundConventions.COMPOSITION_ID));

        McpInvocationContext.popMdc(snapshot);
        assertEquals("previous-cid", MDC.get(PlaygroundConventions.CALL_ID));
        assertEquals("previous-via", MDC.get(PlaygroundConventions.VIA));
        assertNull(MDC.get(PlaygroundConventions.COMPOSITION_ID));
    }

    @Test
    void floorTriggerPropagates() {
        McpInvocationContext context = McpInvocationContext.forWrappedExternal("c", null, null, "a",
                "s", "t", "stdio", RiskLevel.L5, RiskLevel.L5, RiskLevel.L1, "non_loopback_no_auth_write_capability");

        assertEquals("non_loopback_no_auth_write_capability",
                context.toMdc().get(PlaygroundConventions.RISK_FLOOR_TRIGGER));
    }
}

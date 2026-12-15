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
package org.springaicommunity.playground.observability.semconv;

public final class PlaygroundMetrics {

    public static final String HITL_DECISION = "saip.hitl.decision";
    public static final String HITL_OUTCOME = "saip.hitl.outcome";
    public static final String HITL_SIDE = "saip.hitl.side";

    public static final String AGENT_TOOL_LOOP = "saip.agent.tool_loop";
    public static final String AGENT_TOOL_LOOP_OUTCOME = "saip.agent.tool_loop.outcome";
    public static final String AGENT_USER_CHOICE = "saip.agent.user_choice";
    public static final String AGENT_USER_CHOICE_OUTCOME = "saip.agent.user_choice.outcome";

    public static final String MANAGEMENT_CALL = "saip.management.call";
    public static final String MANAGEMENT_TOOL = "saip.management.tool";
    public static final String MANAGEMENT_OUTCOME = "saip.management.outcome";

    public static final String SANDBOX_BLOCKED = "saip.tool_studio.sandbox.blocked";
    public static final String SANDBOX_CATEGORY = "saip.sandbox.category";
    public static final String SANDBOX_REASON = "saip.sandbox.reason";

    public static final String RISK_SIGNAL = "saip.risk.signal";
    public static final String RISK_SIGNAL_TYPE = "saip.risk.signal.type";

    public static final String MCP_CONNECTION = "saip.mcp.connection";
    public static final String MCP_CONNECTION_OUTCOME = "saip.mcp.connection.outcome";
    public static final String MCP_OAUTH_AUTHORIZATION = "saip.mcp.oauth.authorization";

    private PlaygroundMetrics() {}
}

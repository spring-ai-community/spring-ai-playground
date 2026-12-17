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
package org.springaicommunity.playground.management.tools;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import org.springaicommunity.playground.management.ManagementApproval;
import org.springaicommunity.playground.management.ManagementResult;
import org.springaicommunity.playground.management.ManagementSecrets;
import org.springaicommunity.playground.management.ManagementTool;
import org.springaicommunity.playground.management.ManagementToolContribution;
import org.springaicommunity.playground.service.audit.ApprovalLevel;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.ToolCallPlan;
import org.springaicommunity.playground.service.mcp.McpServerInspectionService.ToolCallView;
import org.springaicommunity.playground.service.tool.ToolManifest.Sandbox.RiskLevel;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class McpCallManagementContribution implements ManagementToolContribution {

    public static final String CATEGORY = "mcp-call";

    private static final int ARGUMENT_SUMMARY_LIMIT = 200;

    private final McpServerInspectionService inspectionService;
    private final ApprovedPlans<ToolCallPlan> approvedCalls = new ApprovedPlans<>();

    public McpCallManagementContribution(McpServerInspectionService inspectionService) {
        this.inspectionService = inspectionService;
    }

    public record CallToolInput(
            @JsonPropertyDescription("Registered MCP server name from saip_mcp_list_servers; it must be connected and "
                    + "must not be this app's own server.") String server,
            @JsonPropertyDescription("Tool name from saip_mcp_server_tools.") String tool,
            @Nullable @JsonPropertyDescription("Tool arguments as a JSON object that matches the tool's input schema. "
                    + "Leave out when it takes none.") Map<String, Object> arguments) {
    }

    @Override
    public String category() {
        return CATEGORY;
    }

    @Override
    public List<ManagementTool> tools() {
        return List.of(callTool());
    }

    private ManagementTool callTool() {
        return ManagementTool.named("saip_mcp_call_tool", CATEGORY, CallToolInput.class)
                .data(ToolCallView.class)
                .description("Call one tool of a registered MCP server once, as the Tools tab of the MCP "
                        + "Inspector does, and return its result. The tool acts on the server's side, so the user "
                        + "is asked to approve the call unless approval is turned off in this app; at risk L4 or "
                        + "higher it is refused when approval is off. Tools whose description matched the "
                        + "poisoning scan or whose definition changed are refused. If the server asks a question "
                        + "during the call, the person answers it in the app. Text is cut at "
                        + McpServerInspectionService.TEXT_LIMIT + " characters; binary content comes back as its "
                        + "MIME type and size. error is true when the tool reported a failure.")
                .openWorld()
                .approval(ApprovalLevel.DESTRUCTIVE, input -> {
                    ToolCallPlan plan = this.approvedCalls.pin(input, this.inspectionService.planToolCall(
                            input.server(), input.tool(), input.arguments()));
                    ManagementApproval approval = ManagementApproval.destructive("Call tool '" + plan.tool()
                            + "' on MCP server '" + plan.server() + "' (risk " + plan.risk() + ") with "
                            + argumentSummary(input.arguments()));
                    return plan.risk().ordinal() >= RiskLevel.L4.ordinal() ? approval.markHighRisk() : approval;
                })
                .whenNotRun(input -> this.approvedCalls.clear())
                .handle((input, caller) -> {
                    Optional<ToolCallPlan> approved = this.approvedCalls.take(input);
                    ToolCallView view = approved.isPresent()
                            ? this.inspectionService.callTool(approved.get(), input.arguments())
                            : this.inspectionService.callTool(input.server(), input.tool(), input.arguments());
                    return view.error()
                            ? ManagementResult.failure("'" + input.tool() + "' reported an error.", view)
                            : ManagementResult.ok("'" + input.tool() + "' answered with " + view.content().size()
                                    + " content part(s).", view);
                });
    }

    private static String argumentSummary(@Nullable Map<String, Object> arguments) {
        if (arguments == null || arguments.isEmpty()) return "no arguments";
        String summary = ManagementSecrets.maskArguments(arguments).toString();
        return summary.length() <= ARGUMENT_SUMMARY_LIMIT ? summary
                : summary.substring(0, ARGUMENT_SUMMARY_LIMIT) + "...";
    }
}

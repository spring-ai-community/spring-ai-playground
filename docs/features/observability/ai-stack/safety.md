videos: bonus
title: Safety
description: MCP risk-model and sandbox safety signals - L0-L5 risk distribution, tool-poisoning hits, content-hash tamper rejects, HITL approval rate, sandbox guard blocks, and the audit trail of the management tools an external AI calls, counted since the app started, with the trail kept on disk.

# Safety

![Safety dashboard - six KPI cards (Risk signals, Tamper rejects, Poisoning hits, Floor overrides, HITL approval rate, Sandbox guard blocks) above bar charts for risk signals by type and risk level distribution, with a recent risk-events timeline below](../../../assets/images/observability/safety-full.png)

**Purpose** - the security view across the MCP risk model and the JS tool sandbox. It rolls up every safety signal the runtime emits - per-call risk levels, tool-description poisoning scans, content-hash tamper detection, human-in-the-loop approvals, and sandbox guard rejections - into one dashboard, so an operator can answer *"is the agent being fed anything dangerous, and did the guards catch it?"* at a glance.

## When to look here

- *"How risky is the tool surface the agent can reach?"* - Risk level distribution (L0-L5).
- *"Did an upstream tool quietly change its definition?"* - Tamper rejects KPI (content-hash ledger, TOFU).
- *"Is any tool description trying to inject instructions?"* - Poisoning hits KPI + the risk-event timeline.
- *"Are humans actually approving the gated calls?"* - HITL approval rate.
- *"Is the sandbox blocking unsafe actions?"* - Sandbox guard blocks (SSRF / filesystem policy).

## Data source

Three sources, all counted since the app started (not windowed):

- **Counters** via `SystemMetricsSnapshot` - `saip.risk.signal` (grouped by signal type), `gen_ai.execute_tool.duration` (grouped by `saip.tool.risk.level`, `L0`-`L5`), `saip.hitl.decision` (grouped by outcome), and `saip.tool_studio.sandbox.blocked` (grouped by reason). The `saip.*` counters are emitted by `McpRiskSignalLogger` (the risk-signal sink) and `McpToolObservationFilter`.
- **Event timeline** via `McpRiskEventRingBuffer` - the most recent risk events (server/tool risk computed, floor override, hash mismatch, composition lifecycle, poisoning hit) with their type and summary.
- **Management audit log** via `ManagementAuditLog` - the trail behind the Management tool calls list: `saip_*` calls and the MCP changes a person makes on the MCP Server screen, kept in `audit/` across restarts.

See [MCP Server Safety](../../../mcp-server-safety.md) for the risk model these signals come from.

## Controls

Shares the [Observability global settings](../index.md#global-settings), but the KPI cards and bar charts **count since the app started** - the time-window preset does not scope them, and a restart sets them back to zero. Only the *Recent risk events* timeline reflects recency (most recent 50). That timeline and *Management tool calls* are read back from disk after a restart.

## KPI cards (six)

| Card | Shows | Source |
|---|---|---|
| Risk signals | Σ all `saip.risk.signal` events since start | `saip.risk.signal` counter |
| Tamper rejects | `hash-ledger-mismatch` - a default/exposed tool's content hash changed since first seen (TOFU) | `saip.risk.signal{type=hash-ledger-mismatch}` |
| Poisoning hits | `poisoning-hit` - a tool description/schema matched a prompt-injection pattern | `saip.risk.signal{type=poisoning-hit}` |
| Floor overrides | `floor-override-triggered` - a risk floor rule forced a higher level | `saip.risk.signal{type=floor-override-triggered}` |
| HITL approval rate | % approved of all human-in-the-loop decisions | `saip.hitl.decision` counter |
| Sandbox guard blocks | Σ `saip.tool_studio.sandbox.blocked` (SSRF + filesystem policy rejections) | `saip.tool_studio.sandbox.blocked` counter |

## Charts (four)

| Chart | Type | Reading |
|---|---|---|
| Risk signals by type | Horizontal bar | `saip.risk.signal` grouped by type - server-risk-computed, tool-publish-risk-computed, floor-override-triggered, hash-ledger-mismatch, hash-ledger-recanonicalized, composition-lifecycle, poisoning-hit |
| Risk level distribution | Horizontal bar, L0→L5 in order | Final composed risk level of each executed tool call, in-process or MCP (`saip.tool.risk.level` on `gen_ai.execute_tool.duration`). L0 verified · L1 safe · L2 low · L3 moderate · L4 high · L5 critical |
| HITL decisions | Horizontal bar | `saip.hitl.decision` outcomes from both gates: approved / declined / timeout from either, plus ask-failed (`side=chat`) and denied / elicit-failed (`side=server`). The approval questions of the management tools (publish, exposure change, register, run) count on the `server` side like any elicitation |
| Sandbox guard blocks | Horizontal bar | `saip.tool_studio.sandbox.blocked` by reason: host-not-in-allowlist, private-ip, too-many-redirects, body-too-large, ... |

## Tables

**Recent risk events** - a scrollable timeline of the latest events from `McpRiskEventRingBuffer`, each row showing time, a type badge (warn-tinted for failures), and a one-line summary. Populated as MCP servers and tools are registered, exposed, composed, or fail an integrity/poisoning check. A `MANAGEMENT` event marks every management tool call that changes something (write or destructive level, such as `saip_tools_publish`, `saip_expose_add_tools`, `saip_mcp_add_from_catalog`, `saip_shipyard_run`) and every call that did not end `OK`. Destructive or failed calls are warn-tinted. Each row shows the client that made the call and its outcome, so the trail an AI leaves sits next to the risk signals its actions raised.

**Management tool calls** - the audit trail of the `saip_*` [management tools](../../mcp-server/management-tools.md#seeing-what-the-ai-did): every call with its approval level (read / write / destructive), outcome (`OK`, `ERROR`, `REFUSED`, `DECLINED`, `DENIED`, `TIMEOUT`), the client name and version, and the duration. The line above the list states whether the management tools are on, how many are offered, which categories and the approval mode, all from configuration. `saip_monitor_management_log` returns the same rows to the AI, which is how an AI's own report and this dashboard end up describing the same facts ([Tutorial 19, section 7](../../../tutorials/19-knowledge-server-to-chatgpt.md#audit)). MCP changes a person makes on the MCP Server screen (saving or deleting a server, a new OAuth client, the Composed Tools exposure, the `/mcp` token) are listed too, as `person (app UI)` with a tool name starting with `app:` and the change as the row's text. The app keeps the last `spring.ai.playground.management.audit-capacity` entries (500 by default), the list shows the newest 50, and both the list and the risk events are written to `audit/` in the app home and read back when the app starts, unless `spring.ai.playground.observability.persist` is `false`.

## Cross-references

- [MCP Server Safety](../../../mcp-server-safety.md) - the L0-L5 risk model, content-hash ledger, and poisoning scanner this dashboard surfaces
- [Safety Architecture](../../../safety-architecture.md) - the JS sandbox layers behind the `Sandbox guard blocks` counter
- [Human-in-the-Loop](../../../hitl-architecture.md) - the approval gate behind the `saip.hitl.decision` counter
- [Governance Controls](../../../governance-controls.md) - every gate for people and AI in one table, who decides it and where its evidence lands
- [Management Tools](../../mcp-server/management-tools.md) - the `saip_*` tools behind the **Management tool calls** list and the `MANAGEMENT` risk events; [AI Operations Architecture](../../../ai-operations-architecture.md#audit) explains how the audit trail is written
- [Tool Studio](tool-studio.md) - sibling AI Stack tab for in-process tool execution
- [Observability Architecture](../../../observability-architecture.md) - the counter / metrics pipeline

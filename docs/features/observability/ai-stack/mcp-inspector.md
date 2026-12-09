title: MCP Inspector Observability
description: MCP primitive observability - counts and times the protocol operations beneath tool calls: tools, resources, prompts, sampling, elicitation, and roots.

# MCP Inspector

![MCP Inspector dashboard - six KPI cards (Primitive calls, Distinct kinds, Avg latency, Max latency, Error rate, Sampling/Elicitation) and charts for Calls by primitive, Avg latency by primitive, Top servers, Server-initiated handlers](../../../assets/images/observability/mcp-inspector-full.png)

*MCP Inspector - populates as soon as a `tools/list`, `resources/read`, `prompts/get`, or sampling / elicitation exchange happens with an external server (the built-in server is left out).*

**Purpose** - MCP **primitive** observability. MCP defines a small protocol surface beyond tool calls: list/read tools, list/read resources, get prompts, sampling, elicitation, roots. This tab counts and times those operations, **separately** from the tool-call traffic in the [MCP Servers](mcp-servers.md) tab.

## When to look here

- *"Is the agent re-listing tools too often?"* - Calls by primitive (high `tools/list` → wasteful).
- *"Is a server's resource read slow?"* - Avg latency by primitive.
- *"Are server-initiated sampling / elicitation requests succeeding?"* - Server-initiated handlers chart.
- *"Are primitive calls failing?"* - Error rate KPI.

## Controls

All dashboards share the [Observability global settings](../index.md#global-settings) - but only the refresh interval matters here: every number counts since the app started, so the time window has no effect. No tab-specific controls.

## KPI cards (six)

| Card | Shows | Source |
|---|---|---|
| Primitive calls | Total non-tool MCP primitive operations | MCP primitive observations |
| Distinct kinds | Number of unique primitive kinds invoked (`tools/list`, `resources/read`, ...) | `set(mcp.method.name)` size |
| Avg latency | Mean primitive operation duration | Duration distribution |
| Max latency | Slowest single primitive call | Max of durations |
| Error rate | Percentage of primitive calls that failed | `error.type` on `mcp.client.operation.duration` |
| Sampling / Elicitation | Count of server-initiated requests since start | Two specific MCP primitives |

## Charts (four)

| Chart | Type | Reading |
|---|---|---|
| Calls by primitive | Horizontal bar by primitive kind | Identifies primitives the agent uses most |
| Avg latency by primitive | Horizontal bar (ms) | Slow primitives - e.g. `resources/read` against a large resource |
| Top servers | Horizontal bar by call count | Which MCP server fields the most primitive traffic |
| Server-initiated handlers | Horizontal bar, sampling and elicitation by outcome | A request that timed out or failed counts as `error` |

## Cross-references

- [MCP Server → MCP Inspector (feature)](../../mcp-server/inspector.md) - the user-facing UI for browsing primitives (this dashboard observes that UI's traffic)
- [Tutorial 9 - MCP Everything walkthrough](../../../tutorials/9-mcp-everything.md) - hands-on tour of all eight MCP primitives
- [MCP Servers](mcp-servers.md) - sibling tab for tool-call traffic

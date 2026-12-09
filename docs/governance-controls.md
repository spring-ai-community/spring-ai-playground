---
title: Governance Controls
description: One table of every gate in Spring AI Playground - Local Pass, risk levels and caps, poisoning scan, fingerprint re-review, human approval, the management approval gate and the audit trail - with what each guards, who decides, and where the evidence lands.
---

# Governance Controls

**AI operates, people govern.** An AI client connected to `/mcp` can write tools, register MCP servers, expose their tools, build knowledge and ship servers. A person still decides what runs: every gate below holds for a tool you wrote, a tool an AI wrote, and a tool an external MCP server sends, and every gate leaves evidence. What an AI does through the management tools and the MCP changes a person makes in the app land in one audit trail.

**No pass, no run** is the rule behind all of them. For a tool authored in Tool Studio, by you or by an AI, it means a Local Pass. For a tool from an external MCP server it means the tool has been scored, scanned and fingerprinted, and a person has accepted any change to it, before an agent can call it.

```mermaid
flowchart LR
    subgraph IN["Where a tool comes from"]
        OWN["Authored in Tool Studio<br/>by a person or an AI"]
        EXT["External MCP server<br/>catalog · registry · typed"]
    end
    subgraph GATES["Gates before an agent can call it"]
        PASS["Local Pass"]
        SANDBOX["Sandbox risk level<br/>L0-L5"]
        RISK["Server and tool risk L0-L5<br/>and risk cap"]
        SCAN["Poisoning scan"]
        LEDGER["Fingerprint ledger<br/>re-review on change"]
    end
    subgraph RUN["At call time"]
        HITL["Human approval<br/>per tool"]
        MGMT["Management approval gate<br/>saip_* calls"]
    end
    AI["AI client<br/>changes the app over /mcp"]
    AUDIT["Audit trail<br/>Safety tab · saip_monitor_* · audit/*.jsonl"]
    OWN --> PASS --> SANDBOX
    EXT --> RISK --> SCAN --> LEDGER
    SANDBOX --> HITL
    LEDGER --> HITL
    AI --> MGMT
    HITL --> METRICS["Metrics and traces<br/>saip.hitl.decision"]
    MGMT --> AUDIT
```

## The control matrix { #matrix }

| Control | Guards | Who decides | Enforced on | Evidence |
|---|---|---|---|---|
| [Local Pass](features/tool-studio/index.md#local-pass-test-before-publish) | An authored tool that never ran | The tool's own test run | Tool Studio and `saip_tools_*`: a Draft is not on the built-in server and not in chat | Tool status in Tool Studio, Tool Studio dashboard |
| [Sandbox risk level](safe-tool-specification.md) | An authored tool's reach (network, files, host) | Declared capabilities, computed as L0-L5 | Sandbox at run time; the level is shown before publish | Risk chip, tool call spans |
| [Server and tool risk](mcp-server-safety.md#risk-chip) | An external server or tool you cannot see inside | Risk engine: four server axes, the tool's action, floor overrides | Connection form, Composed Tools drawer, Inspector | `ServerRiskComputed`, `ToolPublishRiskComputed` events |
| Risk cap | Exposing a tool above a level | Person in the drawer or `spring.ai.playground.mcp-server.composed-tools-max-risk`; an AI only through an approved `saip_expose_*` call | Built-in server exposure; `saip_expose_*` refuses tools above it | Exposure view, `app:expose` audit entry |
| [Poisoning scan](mcp-server-safety.md#poisoning-scan) | Instructions hidden in a tool description | Scanner, eight signatures; a ninth, the cross-server imperative, is enforced by the shadowing rules | Warning chip on exposure, and the tool loses its [HITL risk credit](mcp-server-safety.md#composed-risk); `saip_mcp_call_tool` refuses the tool | `PoisoningHit` risk event |
| [Fingerprint ledger](mcp-server-safety.md#fingerprint-ledger) | A tool redefined after it was approved | A person: **Accept new definition**, or `acknowledgeChanged` in an approved `saip_expose_*` call | The tool is withheld from the built-in server; `saip_mcp_call_tool` refuses it | `HashLedgerMismatch` event, `app:expose` entry counting the accepted changes |
| [Shadowing rules](mcp-server-safety.md#shadowing-rules) | One server's tool posing as another's | Composition rules | Exposure | `CompositionLifecycle` event |
| [Human approval](hitl-architecture.md) | A risky call made by an agent | A person, per tool, within the [approval wait](getting-started/configuration.md#hitl) | Agentic Chat, the built-in server (elicitation), the Inspector | `saip.hitl.decision`, HITL approval rate |
| [Management approval gate](ai-operations-architecture.md#gate) | A change an AI makes through `saip_*` | A person answers the question in the AI client; `spring.ai.playground.management.approval` sets which levels ask | Every `saip_*` call; a client that cannot ask is refused (`DENIED`) | Management tool calls list, `MANAGEMENT` risk events |
| [Opt-in categories](ai-operations-architecture.md#configuration) | Registering servers, calling external tools | Configuration only: `mcp-register`, `mcp-call` are off by default | `saip_mcp_add_*`, `saip_mcp_call_tool` | Tool list the AI sees |
| [Bearer token](getting-started/external-connections.md#bearer-token) | Who can reach `/mcp` and its management tools | A person in the MCP Server drawer or `spring.ai.playground.mcp-server.auth-token` | `/mcp`; no token, no management tools | `app:mcp.access` audit entry |
| [Audit trail](ai-operations-architecture.md#audit) | A story that differs between the AI and the app | Nobody: it records | Every `saip_*` call and the MCP changes a person makes in the app | Safety tab, `saip_monitor_management_log`, `audit/<date>/*.jsonl` |

## The same gate for a person and an AI { #same-gate }

The management tools call the services the screens call, so an AI gets no shortcut a person does not have. When a person and an AI make the same MCP change, the trail shows both in one list. The rows below without a recorded entry for the person are covered by the application log and traces instead (see [What is not covered yet](#gaps)):

| Action | A person in the app | An AI over MCP |
|---|---|---|
| Publish a tool | **Test & Publish** after a Local Pass | `saip_tools_publish` after a Local Pass, asks the person |
| Register an MCP server | MCP Server screen, recorded as `app:mcp.save` | `saip_mcp_add_*`, opt-in, asks the person |
| Expose external tools | Composed Tools drawer, recorded as `app:expose` | `saip_expose_*`, within the risk cap, asks the person |
| Accept a changed tool | **Accept new definition**, recorded as `app:expose` | `acknowledgeChanged`, asks the person |
| Call an external tool | MCP Inspector, logged `via=inspector` | `saip_mcp_call_tool`, opt-in, asks the person, logged `via=management` |
| Turn the token on or off | MCP Server drawer, recorded as `app:mcp.access` | Not possible |

## What is not covered yet { #gaps }

- The audit trail is a local file under the app home, not a tamper-proof record.
- Changes a person makes in Tool Studio, Shipyard (except adding a shipped server to this app) or the settings files are not in the audit trail yet; the application log and the traces keep them.
- The poisoning scan warns on exposure rather than blocking it. An AI that exposes a flagged tool needs a person's approval that names the matched patterns, and `saip_mcp_call_tool` refuses a flagged tool.
- The in-process sandbox is defense-in-depth, not adversarial isolation. See [Isolation tiers](safety-architecture.md#isolation-tiers).

## Further reading

- [Tutorial 27](tutorials/27-audit-what-the-ai-did.md) - walk these gates and read the trail yourself
- [AI Operations Architecture](ai-operations-architecture.md) - the management tools, the approval gate and the audit trail
- [MCP Server Safety](mcp-server-safety.md) - how external servers and tools are scored and watched
- [Human-in-the-Loop Approval](hitl-architecture.md) - the per-call approval
- [OWASP MCP Top 10 Coverage](mcp-owasp-top-10.md) - the same controls mapped to OWASP categories

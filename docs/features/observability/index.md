videos: bonus
title: Observability
description: Fourteen in-app dashboards surfacing what a Spring AI Playground agent did - token economics, tool and MCP behavior, RAG quality, host runtime, Ollama monitoring, and a live trace tail.

# Observability

**Where:** top navigation → **Observability**.

The observability layer is the **visibility arm** of Spring AI Playground's safety model - the user-facing surface that answers *what the agent did, in what order, against which integration, at what cost*. Where the [sandbox](../../safety-architecture.md) prevents unsafe actions at the call boundary, this layer captures every action that did happen and presents it through **fourteen dashboards** in the desktop app.

The app can be watched in two ways, and the pages under this section cover both:

- **In the app.** Fourteen dashboards read the process they run in, with no setup: [Overview](overview.md), [AI Usage](ai-usage/index.md), [AI Stack](ai-stack/index.md) and [Runtime](runtime/index.md) below. [AI Agent Observability Architecture](../../observability-architecture.md) describes the pipeline behind them.
- **In an external tool.** The same signals go out over OTLP under the OpenTelemetry standard names, so the desktop app and every shipped server show up together in a tool of your choice, which keeps the history and raises the alerts. [External Export](external-export.md) sends them, [Grafana Reference](grafana-reference.md) stands up the Grafana setup that ships in the repository, and [Telemetry Conventions](telemetry-conventions.md) lists every name. [GenAI Monitoring Reference Architecture](../../genai-monitoring-architecture.md) explains the design.

The **Home** screen carries a compact **System & Observability** panel - built-in MCP server status and bind posture, an **Environment** pill ahead of the provider status that counts unset tool keys and expands into a per-variable breakdown, tool and MCP readiness chips, last-30-minute call / token / latency KPIs, and the tool-call risk distribution - with a link that opens all fourteen dashboards. It reads the same collector as the dashboards, so the numbers always agree.

## Who uses these dashboards

The dashboards are designed around three roles, all of which can be the same person on a desktop deployment:

- **Builder** - authoring tools, iterating on a prompt, debugging why an agent picked the wrong tool. Lives in **Traces**, **Agentic Chat**, **Tool Studio**.
- **Operator** - monitoring a deployment over time: cost trends, error rates, MCP server health, system load. Lives in **Overview**, **Tokens & Cost**, **MCP Servers**, **Host**.
- **Investigator** - drilling into a specific incident from a log line back to the originating model decision. Lives in **Logs**, **Traces**, **Trace Detail dialog**.

Every dashboard is read-only and passive - opening it never alters trace data or model behavior.

## Sidebar map - fourteen dashboards in four groups

The fourteen dashboards are grouped into four sections in the left sidebar. Each group answers a different category of question:

```mermaid
flowchart TB
    OV["Overview"]
    subgraph U["AI Usage"]
        direction TB
        TC["Tokens & Cost"]
        AM["AI Models"]
    end
    subgraph S["AI Stack"]
        direction TB
        TS["Tool Studio"]
        MS["MCP Servers"]
        MI["MCP Inspector"]
        VD["Vector Database"]
        AC["Agentic Chat"]
        SF["Safety"]
    end
    subgraph R["Runtime"]
        direction TB
        HO["Host"]
        OL["Ollama"]
        WA["Web Application"]
        LG["Logs"]
        TR["Traces"]
    end
    OV --> U
    OV --> S
    OV --> R
```

The Overview tab is the landing surface - every group has its own dedicated tabs for depth, but Overview shows one panel from each so an operator can spot anomalies at a glance and drill in from there.

## Global settings

The dashboards in a browser tab share one `ObservabilityGlobalSettings` object - so picking *Last 1H* on the Tokens & Cost tab and clicking over to AI Models shows the same hour, and changing the refresh interval applies everywhere at once. Three surfaces touch this state:

- **Header time-window button** - top-right of every dashboard. It shows the current window (default `Last 30m`) and opens the settings drawer, where you pick one of six presets: `5m · 10m · 20m · 30m · 1h · 3h`.
- **Header refresh buttons** - beside the time-window button: **Refresh now**, and the current interval (default **5s**), which also opens the drawer. When the interval is **Off**, charts only update on manual refresh.
- **Cog drawer (Observability settings)** - opened by the gear icon. Three sections:

| Section | What it does |
|---|---|
| **Refresh interval** | Preset chips (`3s · 5s · 10s · 30s`) plus a numeric `Custom (s)` field, where `0` turns auto-refresh off. |
| **Time range** | Toggle between **Sliding (moving with now)**, with six presets, and **Fixed (absolute snapshot)**, with `From` and `To` pickers. A fixed range is capped at 180 minutes; a longer one is cut at the `From` end. While a fixed range is active, auto-refresh pauses. Only **Logs** filters by the exact `From` and `To`; the other windowed dashboards show the preset window closest in length, ending now. |
| **Per-tab settings** | Optional - the current dashboard injects its own panel here. Every dashboard has **Restore hidden widgets** here. |

An **Apply** button at the bottom commits staged changes; closing the drawer without Apply discards them.

Code:

- `ObservabilityGlobalSettings` - `src/main/java/.../webui/observability/components/ObservabilityGlobalSettings.java` (window enum + refresh choices + listener fan-out)
- `ObservabilitySettingsPanel` - `.../webui/observability/components/ObservabilitySettingsPanel.java` (the drawer body)
- `TimeWindowPicker` / `RefreshIntervalPicker` - header buttons
- `ObservabilityView.installSettingsDrawer(...)` - drawer mount

Some dashboards ignore the time window but still honor the refresh interval. **Web Application** reads `MeterRegistry` gauges live and counters lifetime, **MCP Inspector** and **Safety** count since the app started, and **Traces** lists the whole ring buffer. On **Host**, only the "over time" charts follow the window (from the dedicated `SystemMetricsRingBuffer`); everything else is live.

## What feeds each dashboard

Dashboards are scoped by *the kind of action that produced the data*, not by *whether a chat happened*. Each surface in the app - Agentic Chat, Tool Studio, MCP Server (Inspector), Vector Database, and the running JVM itself - emits its own observation stream, and the dashboards crop those streams differently:

```mermaid
flowchart LR
    subgraph SRC["Where data comes from"]
        direction TB
        S1["Chat turn"]
        S2["Tool Studio<br/>Run test"]
        S3["MCP Inspector<br/>browse · invoke"]
        S4["Vector Database<br/>index · search"]
        S5["JVM running"]
        S6["Any logger"]
        S7["Ollama server"]
    end
    Trace["TraceRecord"]
    VLog["Vector operation log<br/>(memory only)"]
    Prim["MCP primitive<br/>observations"]
    Met["MeterRegistry +<br/>SystemMetrics"]
    Log["Rolling app log"]
    OllamaApi["Ollama<br/>/api/ps · /api/tags"]
    S1 --> Trace
    S2 --> Trace
    S4 --> VLog
    S3 --> Prim
    S5 --> Met
    S6 --> Log
    S7 --> OllamaApi
    subgraph TDASH["Trace-fed dashboards (7)"]
        direction TB
        D1["Overview"]
        D2["Tokens & Cost"]
        D3["AI Models"]
        D4["Tool Studio"]
        D5["MCP Servers"]
        D6["Agentic Chat"]
        D7["Traces"]
    end
    Trace --> TDASH
    VLog --> VDB["Vector DB"]
    Prim --> MI["MCP Inspector"]
    Met --> RUN["Host ·<br/>Web Application"]
    OllamaApi --> OLL["Ollama"]
    Log --> LG["Logs"]
    Risk["Risk counters ·<br/>risk events ·<br/>management audit log"] --> SF["Safety"]
```

The seven streams are independent and the dashboards mix them differently:

- **`TraceRecord` stream** - every chat turn becomes exactly one `TraceRecord` - including the retrieval, tool and nested model spans that ran inside it - and so does every Tool Studio test run. That single record carries `gen_ai.*` / `spring.ai.tool` / `db.vector.client.operation` child spans and surfaces across **Overview, Tokens & Cost, AI Models, Tool Studio, MCP Servers, Agentic Chat, and Traces**. A Tool Studio test that never touches chat still populates the Tool Studio dashboard plus Overview / Traces.
- **Vector operation log** - every vector-store query, add and delete (from a pipeline, a document upload, a chat attachment, or a search on the Vector Database screen) is recorded in a memory-only log that feeds the **Vector Database** dashboard. It is not persisted and resets on restart.
- **MCP primitive observations** - when you browse or invoke through the MCP Inspector (list tools, read resources, get prompts, sampling, elicitation), separate observations fire and feed only the **MCP Inspector** dashboard. Independent of trace.
- **`MeterRegistry` + system metrics** - JVM heap, GC, threads, CPU, HTTP, Tomcat sessions, logback level counts are always live (no user action needed) and feed **Host** and **Web Application**.
- **Ollama HTTP API** - when Ollama is the active chat provider, the **Ollama** dashboard polls the local server's `/api/ps` and `/api/tags` directly (running models, VRAM, installed inventory) - independent of traces and `MeterRegistry`.
- **Application log stream** - anything any code logs is tailed live and feeds **Logs**.
- **Risk counters, risk-event buffer and management audit log** - `saip.risk.signal`, `saip.hitl.decision` and `saip.tool_studio.sandbox.blocked` counters, the `saip.tool.risk.level` of each tool call, the recent risk events, and the trail of `saip_*` management tool calls and a person's MCP changes (kept in `audit/` across restarts) feed **Safety**.

So clicking through MCP Inspector primitives, running a Tool Studio test, or uploading a document in Vector Database all generate data on their own dashboards even without sending a single chat message. Conversely, only the chat surface generates the conversation-level aggregates on Agentic Chat.

## Reference pages

<div class="grid cards" markdown>

-   :material-view-dashboard-outline:{ .lg .middle } **[Overview](overview.md)**

    ---

    Single-page summary of every other dashboard's headline number - eight KPI cards, fifteen charts across six sections, recent activity grid.

-   :material-cash-multiple:{ .lg .middle } **[AI Usage](ai-usage/index.md)**

    ---

    Tokens & Cost · AI Models - what the agent spent in tokens and money, and which models and providers it routed through.

-   :material-layers-outline:{ .lg .middle } **[AI Stack](ai-stack/index.md)**

    ---

    Tool Studio · MCP Servers · MCP Inspector · Vector Database · Agentic Chat · Safety - what the agent integrated with, split by integration kind.

-   :material-cog-outline:{ .lg .middle } **[Runtime](runtime/index.md)**

    ---

    Host · Ollama · Web Application · Logs · Traces - is the JVM process itself healthy, Ollama's runtime status, and the raw trace stream behind every aggregate.

-   :material-monitor-dashboard:{ .lg .middle } **[GenAI Monitoring](external-export.md)**

    ---

    External Export · Grafana Reference · Telemetry Conventions - the same signals in an external tool under the OpenTelemetry standard names, for the whole fleet, with the Grafana setup in the repository as the reference.

</div>

## Cross-references

- [AI Agent Observability Architecture](../../observability-architecture.md) - pipeline, storage tiers, configuration, external export
- [GenAI Monitoring Reference Architecture](../../genai-monitoring-architecture.md) - how to monitor a GenAI application with OpenTelemetry, with this app and Grafana as the working example
- [External Export](external-export.md) - OTLP export per source, to any OpenTelemetry backend
- [Grafana Reference](grafana-reference.md) - the reference stack, the eighteen dashboards and starting points for alerts
- [Telemetry Conventions](telemetry-conventions.md) - every exported metric name and attribute, standard and app-specific
- [AI Agent Tool Safety Architecture](../../safety-architecture.md) - the sandbox the observability layer makes auditable
- [Agentic Chat (feature)](../agentic-chat/index.md) - the feature that produces the traces these dashboards consume
- [Tool Studio (feature)](../tool-studio/index.md) - where in-process tools (visible in the Tool Studio dashboard) are authored
- [MCP Server (feature)](../mcp-server/index.md) - built-in and external MCP servers (visible in MCP Servers and MCP Inspector dashboards)

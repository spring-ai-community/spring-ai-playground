videos: bonus
title: Traces
description: The raw trace stream the trace-fed dashboards aggregate from, shown without rollup. Filter by model, status, conversation, session, tool, or MCP server, and open any row's Trace Detail.

# Traces

![Traces dashboard - three filters in header (Model dropdown, Status dropdown, Conv id contains text field), and per-trace rows each showing trace ID, conversation ID, timestamp, provider, model, token counts, duration, span count, with the first row expanded into an inline span timeline](../../../assets/images/observability/traces-full.png)

*Traces tab - the live raw trace stream. The first row expands inline to a span Gantt (Spring AI advisor chain → model call); clicking an expanded card opens the Trace Detail dialog with the full timeline and raw JSON.*

**Purpose** - the raw trace stream. The [trace-fed dashboards](../index.md#what-feeds-each-dashboard) aggregate from this stream; Traces shows it without rollup. The headline operator drill-down for *"give me the unfiltered evidence."*

## When to look here

- *"Show me everything that just happened"* - open the tab, watch the live stream.
- *"I have a trace ID from a log line - find it"* - click that line in the Logs tab and use **Open trace** in its dialog. The filters here match a conversation ID, not a trace ID.
- *"What's in this trace's span tree?"* - click a row to expand it, then click it again → Trace Detail dialog.
- *"Filter to a specific model"* - Model dropdown.
- *"Find every errored trace"* - Status filter → ERROR.

## Data source

Reactor `ObservabilityRingBuffer.liveStream()` (multicast `Sinks.Many.directBestEffort()`) plus `snapshot()` on attach. The Traces tab subscribes with `sample(500 ms)` so dropped frames coalesce silently into the next emission.

## Controls

- **Model** dropdown - `ALL` plus distinct model names auto-populated from the ring buffer
- **Status** dropdown - `ALL`, `OK`, `ERROR`, `CANCELLED`
- **Conv id contains** text field - substring match on conversation id
- **Session**, **Tool** and **MCP server** - narrow to one session, or to traces that used a tool or an MCP server

The [Observability global refresh interval](../index.md#global-settings) is honored, but Traces also subscribes to the live `Sinks.Many` stream so new rows appear without polling. The manual refresh button re-applies the filter to a static snapshot.

## Row structure

| Element | Source |
|---|---|
| Trace ID (short) | `TraceRecord.traceId` truncated |
| Conversation badge | `TraceRecord.conversationId` truncated (e.g. `Chat-6af5b06`) |
| Timestamp | `TraceRecord.startEpochMs` |
| Provider · model | `gen_ai.system` · `gen_ai.response.model` |
| Tokens | `inputTokens / outputTokens tok` |
| Duration | `TraceRecord.durationMs` human-formatted |
| Span count | `TraceRecord.spans.size()` |
| Status dot | Green / red / amber (OK / ERROR / CANCELLED) by `TraceRecord.status` |
| Inline span timeline (expanded row only, the top one by default) | Mini Gantt of the spans for quick triage |

## Drilldown - Trace Detail dialog

![Trace Detail dialog - header "Trace <id>", summary grid (Provider, Model, Status, Duration, In tokens, Out tokens, Tools, RAG, Conversation, Finish reason), Timeline section with horizontal Gantt of spans, Spans list with name · duration · status, footer with Open conversation thread / Show raw JSON / Close buttons](../../../assets/images/observability/trace-detail-dialog.png)

*Trace Detail dialog - the Timeline section is a Gantt of every span in the `TraceRecord`; the Spans section lists their attributes inline. "Open conversation thread" routes to the Conversation Thread dialog for the parent conversation.*

Click an expanded trace row to open it. It shows:

| Section | Contents |
|---|---|
| **Header** | `Trace <traceId-short>` |
| **Summary grid** | Provider · Model · Status · Duration · In/Out tokens · Tools count · RAG flag · Conversation (full ID) · Session · User · Finish reason |
| **Timeline** | Custom `SpanTimelineCanvas` web component rendering each span as a horizontal Gantt bar |
| **Spans list** | `<span name> · <duration ms> · status=<OK/ERROR>` plus inline attributes |
| **Open conversation thread** button | Navigates to the [Conversation Thread dialog](#drilldown-conversation-thread-dialog) for the parent conversation (sibling drilldown documented below) |
| **Server: / Tool:** buttons | One per MCP server and tool the turn used; each jumps to that server's page or that tool in Tool Studio |
| **Show raw JSON** button | Opens a sub-dialog with the full `TraceRecord` JSON for the selected trace |
| **Close** button | Dismiss |

## Drilldown - Conversation Thread dialog

![Conversation Thread dialog - header "Conversation Chat-...", summary strip (Messages, Conv span, Tokens in/out, Tools), chronological message thread alternating USER / ASSISTANT with per-message footer (date · model · token count · duration), and Continue in chat / Close buttons](../../../assets/images/observability/conversation-thread-dialog.png)

*Conversation Thread dialog - `ConversationMessageExtractor` deserializes the trace's prompt and completion content attributes into a structured chronological view. Tool calls (when present) render as inline cards between turns.*

A sibling drilldown to Trace Detail. Reached from two entry points:

- The **Conversations grid** on the [Agentic Chat](../ai-stack/agentic-chat.md) dashboard - click any conversation row.
- The **Open conversation thread** button on the [Trace Detail dialog](#drilldown-trace-detail-dialog) above - drilling from a specific turn back out to the whole conversation it belongs to.

Where Trace Detail is per-turn (one `TraceRecord`), Conversation Thread is per-conversation (all `TraceRecord`s sharing the same `conversationId`, reassembled into a chronological user / assistant / tool thread).

**Contents**

| Section | Contents |
|---|---|
| **Header** | `Conversation <conversationId-short>` |
| **Summary strip** | `Messages · Conv span · Tokens (in/out) · Tools` |
| **Message thread** | Chronological user / assistant / tool messages with per-message footer (`date · model · token count`). Tool calls render as inline cards between turns. |
| **Continue in chat** button | Navigates to Agentic Chat with the same conversation loaded |
| **Close** button | Dismiss |

**Content capture caveat** - message bodies are present only if `spring.ai.playground.observability.capture-prompt-content=true` (the default). When that property is `false`, the thread shows roles and counts only - bodies do not flow into the trace stream. See [Observability Architecture → Configuration surface](../../../observability-architecture.md#configuration-surface) for the property reference.

## Cross-references

- [Logs](logs.md) - drill from a log line to the trace it came from
- [Agentic Chat](../ai-stack/agentic-chat.md) - aggregated per-conversation view (one row per conversation, not per trace)
- [Observability Architecture → Storage tiers](../../../observability-architecture.md#storage-tiers) - `ObservabilityRingBuffer` design + the JSON persistence shape used by *Show raw JSON*
- [Observability Architecture → Live stream](../../../observability-architecture.md#live-stream) - the Reactor `Sinks.Many` and 500 ms sampling

title: Agentic Chat Observability
description: Conversation-level observability - TraceRecords grouped by conversationId via ConversationAggregator. Multi-turn rate, loop depth, total cost per session, outcomes.

# Agentic Chat

![Agentic Chat dashboard - eight KPI cards (Conversations, Avg messages / conv, Avg cost / conv, Avg duration, Multi-turn rate, Tool-using rate, RAG-using rate, Max loop depth p95) and the Messages over time stacked-by-loop-class chart](../../../assets/images/observability/agentic-chat-full.png)

*Agentic Chat - `ConversationAggregator` groups `TraceRecord`s by `conversationId` to surface behavioral metrics that only make sense across multiple turns. Multi-turn rate identifies whether the window's traffic is a sustained session or a series of one-shot questions.*

**Purpose** - conversation-level observability. The trace stream produces one `TraceRecord` per turn; this tab groups those by `conversationId` (via `ConversationAggregator`) and surfaces *behavioral* metrics that only make sense across multiple turns - multi-turn rate, loop depth, total cost per session.

## When to look here

- *"Are users running long, multi-turn sessions or one-shot questions?"* - Multi-turn rate KPI + Conversation duration chart.
- *"Is the agent looping?"* - Max loop depth (p95) KPI + Agentic loop depth chart. A loop depth above 5 in steady-state is usually a misconfigured agent.
- *"Which conversations cost the most?"* - Cost per conversation chart + the conversations grid (most recent first).
- *"Are agents actually invoking tools end-to-end?"* - Tool-using rate KPI.
- *"Are conversations completing or timing out?"* - Conversation outcomes chart.
- *"Which models dominate inside conversations (vs per-turn)?"* - Models used in conversations.

## Source

`ConversationAggregator` walks `ObservabilityRingBuffer.snapshot()` and groups by `conversationId`. Computes per-conversation totals (token sums, cost via `ModelPricingService`, tool call counts, RAG flags, distinct models / providers, error counts, loop depth, duration).

## Controls

All dashboards share the [Observability global settings](../index.md#global-settings) - time window, refresh interval, custom range. Agentic Chat has no tab-specific controls beyond those.

## KPI cards (eight)

| Card | Shows | Source |
|---|---|---|
| Conversations | Number of distinct conversation IDs in the window | `ConversationAggregator` group count |
| Avg messages / conv | Mean message count per conversation | Aggregated |
| Avg cost / conv | Mean cost per conversation, always in USD | Aggregated (uses `ModelPricingService`) |
| Avg duration | Mean wall-clock duration from first to last turn | First-turn timestamp to last-turn timestamp |
| Multi-turn rate | Percentage of conversations with more than one user message | Boolean per conversation |
| Tool-using rate | Percentage of conversations that called at least one tool | Boolean per conversation |
| RAG-using rate | Percentage of conversations that triggered a vector query | Boolean per conversation |
| Max loop depth (p95) | 95th percentile, across conversations, of the most tool calls in one turn | Heuristic for agentic looping |

## Charts (eight)

| Chart | Type | Reading |
|---|---|---|
| Messages over time | Stacked bar by tool calls per message (0 / 1-2 / 3+) | Tall bars → busy chat workload; more 3+ → deeper agent loops |
| New conversations / minute | Line | Spike = wave of new sessions; flat = warm steady state |
| Agentic loop depth | Histogram of tool calls per message (0, 1, 2, 3-5, 6+) | Tail with depth >5 → agent loops |
| Conversation duration | Histogram, from `< 5s` to `10m+` | Short vs long-session split |
| Tools used in conversations | Horizontal bar, conversations that used each tool (top 8) | Conversation-level tool palette |
| Models used in conversations | Horizontal bar | Should match the configured model unless the agent is provider-switching |
| Cost per conversation | Horizontal bar, the 10 most expensive conversations, always in US dollars | One bar far longer than the rest = a runaway conversation |
| Conversation outcomes | Donut by worst status (`OK` / `ERROR` / `CANCELLED`) | If `ERROR` grows, something is wrong end-to-end |

## Tables

**Conversations grid** - `Started · Conv ID · Msgs · Duration · Tools · RAG · Tokens · Cost · Models · Status` - click a row to open the [Conversation Thread dialog](../runtime/traces.md#drilldown-conversation-thread-dialog) (documented alongside Trace Detail on the Traces page).

## Cross-references

- [Agentic Chat (feature)](../../agentic-chat/index.md) - the chat UI that produces these traces
- [Traces](../runtime/traces.md) - raw per-turn view; Agentic Chat is the aggregated view
- [Observability Architecture → Conversation-level views](../../../observability-architecture.md#trace-assembly) - `ConversationAggregator` and `ConversationMessageExtractor` design

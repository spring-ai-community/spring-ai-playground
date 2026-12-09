title: Web Application
description: Servlet container, HTTP traffic, log-level counts, and live Spring AI in-flight operations - direct MeterRegistry reads of operational traffic signals.

# Web Application

![Web Application dashboard - thirteen KPI cards (HTTP in-flight server, HTTP in-flight client, Active LLM ops, Active sessions, Longest session alive, Sessions created lifetime, Sessions expired, Sessions rejected, HTTP requests lifetime, Logback events lifetime, Error events, Warn events, Error/Warn rate) and four charts (HTTP requests by status, Outbound HTTP latency by host, Logback events by level, Active LLM operations)](../../../assets/images/observability/web-application-full.png)

*Web Application - direct `MeterRegistry` read (no historization through `SystemMetricsCollector`). The Active LLM ops gauge tracks in-flight model and vector store calls as the agent runs.*

**Purpose** - Servlet container, HTTP traffic, logback level counts, and live Spring AI in-flight operations. Different from [Host](host.md) because these metrics are operational *traffic* signals (rate, in-flight counts, status distribution), not resource consumption.

## When to look here

- *"Is something blocking HTTP threads?"* - HTTP in-flight (server) gauge climbing without proportional throughput.
- *"How many concurrent provider calls are in flight right now?"* - HTTP in-flight (client) - outbound HTTP to model providers.
- *"How many LLM operations are running this second?"* - Active LLM ops gauge (model and vector store calls in flight).
- *"Are sessions piling up?"* - Active sessions + Longest session alive.
- *"Did we hit a wave of 4xx / 5xx responses?"* - HTTP requests by status chart.
- *"Is the WARN/ERROR rate climbing?"* - Warn / Error event KPIs + Logback events chart.

## Data source

Direct `MeterRegistry` read (no parallel pipeline - values are live-instant, not historized through `SystemMetricsCollector`).

## Controls

Web Application reads the [Observability global refresh interval](../index.md#global-settings) and **ignores the time window** - gauges are live, counters are lifetime-cumulative. No tab-specific controls.

## KPI cards (thirteen)

| Card | Shows | Source |
|---|---|---|
| HTTP in-flight (server) | Servlet requests currently being handled | `http.server.request.duration.active` LongTaskTimer |
| HTTP in-flight (client) | Outbound HTTP requests in flight (to model providers, MCP servers) | `http.client.request.duration.active` LongTaskTimer |
| Active LLM ops | Model and vector store calls in flight | The `gen_ai.client.operation` and `db.vector.client.operation` observations running now, counted in the app and not exported |
| Active sessions | Currently active Tomcat sessions | `tomcat.sessions.active.current` |
| Longest session alive | Longest-lived active session age | `tomcat.sessions.alive.max` |
| Sessions created (lifetime) | Cumulative session create count | `tomcat.sessions.created` |
| Sessions expired | Cumulative session expiry count | `tomcat.sessions.expired` |
| Sessions rejected | Cumulative session rejection count | `tomcat.sessions.rejected` |
| HTTP requests (lifetime) | Cumulative HTTP request count | `http.server.request.duration` count |
| Logback events (lifetime) | Cumulative logback events across all levels | `logback.events` count |
| Error events | Cumulative ERROR-level logback events | `logback.events{level=error}` |
| Warn events | Cumulative WARN-level logback events | `logback.events{level=warn}` |
| Error/Warn rate | Share of log events that are ERROR, in percent (the WARN share is in the tooltip) | Derived from above counters |

## Charts (four)

| Chart | Type | Reading |
|---|---|---|
| HTTP requests by status | Horizontal bar, one per status code with its class (e.g. `200 (SUCCESS)`), lifetime | Sudden 4xx spike → bad request pattern; 5xx → server-side regression |
| Outbound HTTP latency by host | Horizontal bar, mean latency per host since start, in milliseconds (the 8 slowest) | One bar far longer than the rest = the provider or server that slows your calls down |
| Logback events | Horizontal bar by level (lifetime) | Disproportionate ERROR/WARN → check Logs tab for context |
| Active LLM operations | Horizontal bar by operation type (ChatClient / ChatModel / Advisor / VectorStore) | Long-running operation types indicate where the agent is currently blocked |

## Cross-references

- [Host](host.md) - sibling tab for resource consumption (heap / GC / threads / disk)
- [Logs](logs.md) - drill into individual log lines when Warn / Error KPI climbs
- [Observability Architecture → External export → Metrics](../../../observability-architecture.md#external-export) - same `MeterRegistry` is scraped by Prometheus at `/actuator/prometheus`

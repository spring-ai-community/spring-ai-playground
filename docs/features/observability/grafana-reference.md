---
title: Grafana Reference
description: The Grafana setup that ships in the repository as a reference for monitoring GenAI applications with OpenTelemetry - the grafana/otel-lgtm stack, eighteen dashboards in two sets, starting points for alerts, and how to use the standard set with any other application.
---

# Grafana Reference

[External Export](external-export.md) gets the signals out of the app and every shipped server. This page is the receiving side of the [GenAI Monitoring Reference Architecture](../../genai-monitoring-architecture.md) as it ships in the repository: the `grafana/otel-lgtm` image, which runs the OpenTelemetry Collector, Tempo, Prometheus, Loki and Grafana in one container, and eighteen dashboards. With it you see the whole fleet, follow a call across processes and alert on what matters. Another backend receives the same data, and only this page is specific to Grafana.

## Which dashboards you need { #which }

The eighteen dashboards come in two sets, and the application you watch decides which you need:

| You run | Import | Start from | Read |
|---|---|---|---|
| Spring AI Playground, the desktop app and the servers Shipyard deployed | Both sets, all eighteen | Spring AI Playground - Fleet | [External Export](external-export.md#export), then this page |
| Any other application that sends OpenTelemetry metrics, traces and logs | **GenAI Monitoring** (13) | GenAI Monitoring - Fleet | [Use the dashboards with another application](#other-apps) |

**GenAI Monitoring** (`genai-*`) reads only OpenTelemetry semantic-convention names. **Spring AI Playground** (`saip-*`) reads the `saip.*` metrics only this app sends: approvals, risk signals, the Shipyard fleet and the Ollama server its chat model uses. [Standard names first](../../genai-monitoring-architecture.md#names) explains where the line falls.

## Stand up the stack { #stack }

The dashboards need Grafana 10.2 or later and were tested from Grafana 10.2 to 13.3, with Prometheus 3.15, Loki and Tempo from `grafana/otel-lgtm:0.39.0`; what another store must do the same way is under [What the dashboards assume](#assumptions).

`grafana/otel-lgtm` runs Grafana on 3000 and the OpenTelemetry Collector on 4317 (gRPC) and 4318 (HTTP), with Tempo, Prometheus and Loki behind it and the three Grafana data sources already set up. Grafana in this image is an anonymous admin, so publish it on this machine only. Start it one of two ways.

From a checkout of the repository, `grafana/docker-compose.yml` starts it with the eighteen dashboards already in the **Spring AI Playground** folder, so there is nothing to import:

```bash
docker compose -f grafana/docker-compose.yml up -d
```

Without a checkout, start the image on its own and [import the dashboards](#import) from grafana.com:

```bash
docker run -d --name otel-lgtm -p 127.0.0.1:3000:3000 -p 4317:4317 -p 4318:4318 grafana/otel-lgtm:0.39.0
```

Then start the app with the collector and, for a quick first look, a ten-second metrics push:

```bash
OTEL_EXPORTER_OTLP_ENDPOINT=http://127.0.0.1:4318 OTEL_METRIC_EXPORT_INTERVAL=10000 java -jar spring-ai-playground-*.jar
```

Open Grafana at `http://localhost:3000`, Explore, data source Prometheus, and run `count by (saip_source_kind) (process_uptime_seconds)`: it returns one row, `local`. Loki `{service_name="spring-ai-playground"}` shows the startup log lines; Tempo `{resource.service.name="spring-ai-playground"}` shows the first traces.

The OTLP ports stay reachable from other containers because a Shipyard server on Linux reaches the collector through the Docker bridge. On a shared network, put the collector behind your own access control.

## Import the dashboards { #import }

The eighteen dashboards are published on grafana.com in [two sets](#dashboards). Spring AI Playground fills both, so import all eighteen and start from Spring AI Playground **Fleet** (`saip-fleet`). Another application needs only the thirteen of GenAI Monitoring; start from GenAI Monitoring **Fleet** (`genai-fleet`). Both Fleets link to Overview, Traces and Logs.

On [grafana.com/grafana/dashboards](https://grafana.com/grafana/dashboards/) they come up when you search for "GenAI Monitoring" or "Spring AI Playground"; the table below lists every ID. Import each dashboard by its ID:

1. Optional: create a folder for the set with **Dashboards → New → New folder**, for example **Spring AI Playground**. The import screen picks a folder but cannot create one.
2. **Dashboards → New → Import dashboard** (**Import** in older releases).
3. Enter the grafana.com ID from the table below and press **Load**. Without access to grafana.com, upload `grafana/dashboards/<uid>.json` from the repository instead; it is the same dashboard.
4. Keep the UID as it is (the dashboards link to each other by UID) and pick the folder.
5. **Import**. The dashboard opens on the default Prometheus, Tempo and Loki data sources of your Grafana; the pickers at the top switch them.

A dashboard that `docker-compose.yml` provisioned cannot be replaced by an import with the same UID, so use either the compose stack or imported dashboards in one Grafana. Grafana's own file provisioning, Terraform or a Helm chart can load the files in `grafana/dashboards/` as well. [Tutorial 26](../../tutorials/26-watch-the-fleet-in-grafana.md) walks the import with the desktop app and one shipped server.

<!-- grafana-com-dashboards:start -->
| Set | Dashboard | UID | grafana.com |
|---|---|---|---|
| GenAI Monitoring | Fleet | `genai-fleet` | [26240](https://grafana.com/grafana/dashboards/26240) |
| GenAI Monitoring | Overview | `genai-overview` | [26241](https://grafana.com/grafana/dashboards/26241) |
| GenAI Monitoring | Models | `genai-models` | [26242](https://grafana.com/grafana/dashboards/26242) |
| GenAI Monitoring | Tokens & Cost | `genai-tokens` | [26243](https://grafana.com/grafana/dashboards/26243) |
| GenAI Monitoring | Tools | `genai-tools` | [26244](https://grafana.com/grafana/dashboards/26244) |
| GenAI Monitoring | Agents | `genai-agents` | [26245](https://grafana.com/grafana/dashboards/26245) |
| GenAI Monitoring | Vector Store | `genai-vector` | [26246](https://grafana.com/grafana/dashboards/26246) |
| GenAI Monitoring | MCP Client | `genai-mcp-client` | [26247](https://grafana.com/grafana/dashboards/26247) |
| GenAI Monitoring | MCP Server | `genai-mcp-server` | [26248](https://grafana.com/grafana/dashboards/26248) |
| GenAI Monitoring | Traces | `genai-traces` | [26249](https://grafana.com/grafana/dashboards/26249) |
| GenAI Monitoring | Logs | `genai-logs` | [26250](https://grafana.com/grafana/dashboards/26250) |
| GenAI Monitoring | JVM Runtime | `genai-jvm` | [26251](https://grafana.com/grafana/dashboards/26251) |
| GenAI Monitoring | HTTP | `genai-http` | [26252](https://grafana.com/grafana/dashboards/26252) |
| Spring AI Playground | Fleet | `saip-fleet` | [26253](https://grafana.com/grafana/dashboards/26253) |
| Spring AI Playground | Safety | `saip-safety` | [26254](https://grafana.com/grafana/dashboards/26254) |
| Spring AI Playground | Agent Loop | `saip-agent-loop` | [26255](https://grafana.com/grafana/dashboards/26255) |
| Spring AI Playground | MCP Servers | `saip-mcp` | [26256](https://grafana.com/grafana/dashboards/26256) |
| Spring AI Playground | Ollama | `saip-ollama` | [26257](https://grafana.com/grafana/dashboards/26257) |
<!-- grafana-com-dashboards:end -->

## The dashboard set { #dashboards }

The eighteen dashboards come in two sets, one per family of names (see [Telemetry Conventions](telemetry-conventions.md)):

| Set | UIDs | Reads | Works for |
|---|---|---|---|
| **GenAI Monitoring** | `genai-*` | OpenTelemetry GenAI, MCP, database, HTTP and JVM metrics, Tempo and Loki | Any application that sends those names over OTLP |
| **Spring AI Playground** | `saip-*` | `saip.*` | The desktop app and its shipped servers |

Every dashboard filters every panel by the same variables:

| Variable | Values | PromQL | TraceQL | LogQL |
|---|---|---|---|---|
| `$job` (Service) | every `job` in `target_info`, multi-select, All | `job=~"$job"` | `resource.service.name`, from the name part of `$job` | stream selector on `service_name` |
| `$instance` | every `instance` of those jobs, multi-select, All | `instance=~"$instance"` | `resource.service.instance.id=~"${instance:regex}"` | stream selector on `service_instance_id` |
| `$source_kind` (Spring AI Playground set only) | `local`, `shipyard`, All | `saip_source_kind=~"$source_kind"` | | |

Next to them are the data source pickers (Prometheus, and Tempo and Loki on the dashboards that read them), and a menu that opens the other dashboards of the set with the same variables and time range.

Counts over the selected time range ("Agent invocations", "Tokens", "Tool calls", the Fleet tables) and the "/ 5m" graphs are exact for a process that kept running: the last value of each counter minus its last value in the day before the window. Three things a desktop app does are accounted for:

- A counter that first appears inside the window already holds its first events (Micrometer creates it at its first increment).
- A laptop that slept leaves a gap that must not lose the events after it.
- A process that restarted counts from zero again. The restart is read from its `process_start_time_seconds`, which follows the wall clock while process uptime stops during sleep.

Only a counter whose process restarted inside the window, between two of its samples, is estimated with `increase()`, which extrapolates to the edges of the window. A source that slept for more than a day before the window is counted from zero, so its first total after the gap includes what it had counted before. A source without `process_start_time_seconds` is counted the same way, except that a restart is noticed only when its counters go down.

**GenAI Monitoring.** **Fleet** is the entry point: totals across every source, then one row per source (service, instance, up, agent invocations, invocation p95, tokens, inference error rate, tool calls) with links that open Overview, Traces or Logs for that source, and per-source time series below.

| Dashboard | What it shows, and what it cannot |
|---|---|
| Overview | Agent invocations, inference calls, tokens, tool calls, database operations, inference error rate, latency p95. |
| Models | Inference calls, p95 and errors by `gen_ai.request.model`, provider and operation; time to first chunk and time per output chunk of streamed calls; embedding calls by `gen_ai.response.model`. |
| Tokens & Cost | Input and output tokens by model and source. Cost is a flat `$price_in` / `$price_out` (USD per million tokens) applied to every model; per-model rates and currency stay in the app's Model Pricing Manager, since the conventions define counts, not prices. |
| Tools | Calls, errors and latency by `gen_ai.tool.name`, the calls that went to an MCP server, and a Tempo table of tool spans. |
| Agents | Outermost agent invocations, their latency, the inference and tool calls each one made, nested invocations, and a Tempo table of `invoke_agent` spans. |
| Vector Store | `db.client.operation.duration` by operation, system and collection, with a Tempo table of queries. The query text stays local unless `spring.ai.vectorstore.observations.log-query-response` is on. |
| MCP Client | Requests to MCP servers by `mcp.method.name`, `tools/call` by tool, errors, transports and session lengths. |
| MCP Server | Requests this source handled as an MCP server, by method and tool, and the HTTP requests to `/mcp`. |
| Traces | TraceQL over Tempo: all, errors, slow agent invocations. Framework spans (HTTP server, security filters) are in the stream too; the app's own tab filters them out. |
| Logs | Loki by level, with a search box. The jump from a log line's `trace_id` to Tempo is a derived field of the Loki data source, which `grafana/otel-lgtm` sets up; add it to your own Loki data source otherwise. |
| JVM Runtime | CPU, heap by pool, heap left after GC, threads by state, GC time, loaded classes, free disk. |
| HTTP | Inbound requests by status and route with p95, and outbound requests by server (the model providers and other services the source calls). |

**Spring AI Playground.**

| Dashboard | App tab | What it shows |
|---|---|---|
| Fleet | | The desktop app and every Shipyard server, by kind and Shipyard target, with agent runs, approvals, risk signals and sandbox blocks per source. |
| Safety | Safety | Risk signals by type, tool calls by Risk Level (in-process and MCP tools alike), approvals by side and outcome, management tool calls, sandbox blocks by category and reason, and the `saip.risk.signal` log lines from Loki. |
| Agent Loop | Agentic Chat | Loop guard outcomes, choice questions by how they ended, chat-side approvals, and tool calls a person did not approve. |
| MCP Servers | MCP Servers | Connection events and OAuth sign-ins per registered server by its display name, requests and p95 per server, external tools called through the built-in server, session length. |
| Ollama | Ollama | Whether the Ollama server each source's chat model uses is up, its loaded and installed model counts and its VRAM, by `server.address` and `server.port`. A model-free Shipyard server reports none, and the per-model list of the app's tab is not exported. Ollama's calls and tokens are standard metrics, on GenAI Monitoring Models. |

## Alerts { #alerts }

The repository ships dashboards, not alert rules: what counts as too slow or too many errors, and who should hear about it, differs for every team. Grafana Alerting runs the same queries the panels use, so an alert is a panel query with a threshold:

1. Add where alerts go under **Alerting → Notification configuration → Contact points**: Slack, e-mail, a webhook or any other integration Grafana offers.
2. Create a rule under **Alerting → Alert rules → New alert rule**, or from a panel menu with **More... → New alert rule**, and pick the contact point under **Configure notifications**.
3. Alert rules cannot read dashboard variables, so replace `$job` and `$instance` in a copied query with a value, or drop them to watch every source.

Starting points, each firing per source when the query returns a value:

| Alert | Query |
|---|---|
| A source stopped reporting | `group by (job, instance) (last_over_time(target_info[1h])) unless group by (job, instance) (last_over_time(target_info[2m]))` |
| Model calls failing | `sum by (job, instance) (rate(gen_ai_client_inference_duration_seconds_count{error_type!=""}[10m])) / sum by (job, instance) (rate(gen_ai_client_inference_duration_seconds_count[10m])) > 0.05` |
| Model calls slow | `histogram_quantile(0.95, sum by (job, instance, le) (rate(gen_ai_client_inference_duration_seconds_bucket[10m]))) > 30` |
| Tool calls failing | `sum by (job, instance) (rate(gen_ai_execute_tool_duration_seconds_count{error_type!=""}[10m])) > 0` |
| Risk signal (Spring AI Playground) | Loki: `sum by (service_name, service_instance_id) (count_over_time({service_name=~".+"} |= "saip.risk.signal" [5m])) > 0` |
| Ollama down (Spring AI Playground) | `max by (job, instance) (saip_ollama_up) == 0` |

The first four read only standard names and fit any application; the thresholds (5%, 30 seconds) are a start for a local model and need tuning. The risk signal alert reads the log line rather than the `saip.risk.signal` counter because `increase()` misses the first event of a new counter (see [Troubleshooting](#troubleshooting)). The PromQL is plain, so a Prometheus rule file with Alertmanager can use the same queries.

## What the dashboards assume { #assumptions }

The queries are plain PromQL, LogQL and TraceQL with no experimental functions. They do depend on how the stores name what they receive:

- **Metric names.** The Prometheus default for OTLP: underscores for dots, a unit suffix and `_total` on counters (`gen_ai.client.inference.duration` becomes `gen_ai_client_inference_duration_seconds_count`), classic histogram buckets (`_bucket` with `le`) and cumulative temporality. Prometheus 3 does this out of the box. A store that keeps the dotted names, drops the suffixes or converts histograms to native ones shows empty panels:
    - Prometheus: leave `otlp.translation_strategy` at `UnderscoreEscapingWithSuffixes` and do not set `otlp.convert_histograms_to_nhcb`.
    - Grafana Mimir with OTLP sent to it directly: enable `-distributor.otel-metric-suffixes-enabled`.
    - An OpenTelemetry Collector `prometheusremotewrite` exporter in between: keep `add_metric_suffixes: true`.
- **Identity labels.** `job` and `instance` on every series and a `target_info` series per source, which is what a Prometheus-compatible store writes for OTLP data (`job` is `service.namespace/service.name`, `instance` is `service.instance.id`). The Spring AI Playground set also reads `saip_source_kind`, which the app adds to every series.
- **Loki.** The OTLP endpoint of Loki 3, with `service_name` and `service_instance_id` as stream labels, as Loki indexes them by default.
- **Tempo.** TraceQL with regular-expression matching on resource attributes and query hints (Tempo 2.4 or later). The trace tables ask for the newest traces with `with (most_recent=true)`, so a busy store does not fill them with old ones.
- **Scale.** Every panel filters three labels over all matching series, and the window totals look one day back for series they have seen before. That suits a workstation and a handful of servers; on a large shared store, narrow the Service and Instance pickers.

The GenAI Monitoring set reads only OpenTelemetry semantic-convention metrics (GenAI, MCP, database, HTTP, JVM), so any application that sends them over OTLP fills it. The app's own extensions are under `saip.`, with a set of their own. [Telemetry Conventions](telemetry-conventions.md) lists every name and attribute.

## Use the dashboards with another application { #other-apps }

The GenAI Monitoring set does not need Spring AI Playground. Any application, in any language, fills it when it sends the OpenTelemetry names over OTLP to the stores [above](#assumptions).

1. **Start the stack.** The `docker run` of [Stand up the stack](#stack) is enough. The compose file works too; its Spring AI Playground dashboards simply stay empty.
2. **Point the application at the collector** with the standard SDK variable, `OTEL_EXPORTER_OTLP_ENDPOINT=http://127.0.0.1:4318`, with OTLP metrics on (`OTEL_METRICS_EXPORTER=otlp`, the default of the OpenTelemetry SDKs and agents).
3. **Give every process an identity.** The Service and Instance pickers list what `target_info` holds: set `service.name`, and `service.instance.id` when one service runs more than once, for example `OTEL_SERVICE_NAME=order-agent OTEL_RESOURCE_ATTRIBUTES=service.instance.id=order-agent-1`.
4. **Import GenAI Monitoring**, the first thirteen rows of the [table](#import), and open **Fleet**.
5. **Check what arrived** when a panel stays empty: in Explore, `count by (__name__) ({__name__=~"gen_ai_.*|mcp_.*|db_client_.*|http_.*|jvm_.*"})` lists the names the store has.

Each dashboard needs these names; [Telemetry Conventions](telemetry-conventions.md) gives their attributes:

| Dashboard | Metrics it reads |
|---|---|
| Fleet, Overview | the GenAI, agent and tool metrics below, and `db.client.operation.duration` |
| Models, Tokens & Cost | `gen_ai.client.inference.duration` and the token counters, or the older `gen_ai.client.operation.duration` and `gen_ai.client.token.usage` histograms |
| Tools | `gen_ai.execute_tool.duration` |
| Agents | `gen_ai.invoke_agent.duration` and its call counts |
| Vector Store | `db.client.operation.duration` |
| MCP Client, MCP Server | `mcp.client.operation.duration`, `mcp.client.session.duration`, `mcp.server.operation.duration` |
| HTTP, JVM Runtime | `http.server.request.duration`, `http.client.request.duration`, `jvm.*` |
| Traces, Logs | any spans and log records with `service.name` |

What fills them depends on how the application is instrumented:

- **OpenTelemetry's own GenAI instrumentations**, for example the OpenAI client instrumentation of the Java agent and of Python, record `gen_ai.client.operation.duration` and `gen_ai.client.token.usage`, which Fleet, Overview, Models and Tokens & Cost read. The OpenTelemetry Java agent also records the HTTP and JVM names.
- **A Spring Boot application** sends the HTTP server and JVM metrics under the OpenTelemetry names once `management.observations.conventions=opentelemetry` is set. Two more settings match the names the panels read: `management.otlp.metrics.export.base-time-unit=seconds`, because Micrometer pushes durations in milliseconds otherwise, and `management.metrics.distribution.percentiles-histogram.http.server.request.duration=true` for the p95 buckets.
- **A Spring AI application** fills Traces, Logs, HTTP and JVM, but not the model, token, tool, agent and vector store panels. Spring AI 2.1 records its own meters, `gen_ai.client.operation` (a timer), `gen_ai.client.token.usage` (a counter), `spring.ai.tool` and `db.vector.client.operation`, which differ from the conventions in name or type. Spring AI Playground turns them into the standard metrics in its [`observability.semconv`](https://github.com/spring-ai-community/spring-ai-playground/tree/main/src/main/java/org/springaicommunity/playground/observability/semconv) package (Apache 2.0), which an application can copy.
- **MCP metrics** come from few SDKs today. Without them MCP Client and MCP Server stay empty; MCP tool calls still show up in Tools when the application records `gen_ai.execute_tool.duration`.

## Troubleshooting { #troubleshooting }

- **A source is missing from the Service picker.** The pickers list the sources in `target_info`, which only the OTLP push writes. A scraped process does not appear; see [Prometheus pull and OTLP push](external-export.md#pull-vs-push).
- **Everything doubled.** The process is both scraped and pushing into the same Prometheus. Use one path per source.
- **Every panel is empty although Explore shows data.** The store names the metrics differently from the Prometheus default; see [What the dashboards assume](#assumptions). `count by (__name__) ({__name__=~"gen_ai.*"})` in Explore shows the names it has.
- **Your own `increase()` panels differ from the dashboards.** `increase()` is off in two ways:
    - Micrometer creates a counter at its first increment, so the first sample of a new series already carries that event and `increase()` misses it.
    - `increase()` extrapolates, so one event can read as 1.2.

    The dashboards subtract the counter's last value in the day before the window from its last value in the window. They count from zero when the counter is new, its process started inside the window or its value went down at the window edge, and fall back to `increase()` only for a counter that reset inside the window.

    Event graphs count the same way per 5 minutes (`... / 5m`), so a single tool call or approval shows up; only the web request, GC and log rates stay per second. On Prometheus 3.16 or later, `increase(x[$__range] anchored)` gives the same exact count without extrapolation.
- **Import says a dashboard with the same UID exists and cannot be overwritten.** That dashboard is provisioned from files (the repository's `docker-compose.yml`). Use either the provisioned set or the imported one in a Grafana.
- **A dashboard opens on the wrong store.** It starts on the default data source of each type. Pick the right one in the Prometheus, Tempo or Loki picker at the top; the Fleet links carry the Prometheus choice along.
- **Fleet links open an empty page.** The target dashboard was imported with a changed UID, or not imported. Import it with its UID unchanged.

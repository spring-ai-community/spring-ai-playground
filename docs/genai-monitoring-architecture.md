---
title: GenAI Monitoring Reference Architecture
description: A reference architecture for monitoring GenAI applications with OpenTelemetry, shown on Spring AI Playground. The app and every MCP server Shipyard deployed send traces, metrics and logs under the standard names, one collector gathers them, three stores keep them, and the Grafana setup in the repository shows them and links them, ready for the alerts you add. The standard part works for any GenAI application.
---

# GenAI Monitoring Reference Architecture

How to monitor a GenAI application with OpenTelemetry, shown on a working example. Spring AI Playground is the reference: it sends its traces, metrics and logs under the OpenTelemetry standard names, and the Grafana setup in the repository shows what a monitoring tool does with them. The design rests on the standard rather than on this app or on Grafana, so another GenAI application can send the same way and another OTLP tool can take Grafana's place.

Spring AI Playground itself can be watched in two ways:

- **In the app.** Fourteen dashboards read the process they run in, with no setup. [AI Agent Observability](observability-architecture.md) describes that pipeline.
- **In an external tool.** The app sends its signals out over OTLP, and a monitoring tool of your choice takes it from there. This page describes that path.

The external path exists for what one process cannot do on its own: show the desktop app and every MCP server [Shipyard](shipyard-architecture.md) deployed side by side, keep their history as long as you want, share it with a team and alert when something goes wrong. The app does not build any of that. It sends standard data, and the tool that receives it does the rest.

![GenAI monitoring in four steps - 1 Send: Spring AI Playground, the MCP servers Shipyard deployed and any other OpenTelemetry application send traces, metrics and logs over OTLP, each under its own identity; 2 Collect: one OpenTelemetry Collector gathers them; 3 Store: Tempo keeps the traces, Prometheus the metrics and Loki the logs; 4 Monitor: the external tool, not the app, does the monitoring; Grafana shows them in two dashboard sets, follows a log line to its trace, keeps the history and sends alerts to Slack, e-mail or a webhook. Steps 2 to 4 are the external monitoring tool, with grafana/otel-lgtm in one container as the reference; any OTLP tool can take its place. The GenAI Monitoring set of 13 dashboards reads the OpenTelemetry standard names (gen_ai, mcp, db.client, http, jvm) that every source sends; the Spring AI Playground set of 5 reads the saip.* extensions that only this app and its servers send](assets/images/observability-fleet-export.svg){ loading=lazy }

Pages this one is most closely tied to:

- [External Export](features/observability/external-export.md) - how to send from the app and every shipped server, step by step
- [Grafana Reference](features/observability/grafana-reference.md) - the reference stack, the eighteen dashboards and starting points for alerts
- [Telemetry Conventions](features/observability/telemetry-conventions.md) - every exported name and attribute, standard and `saip.*`
- [AI Agent Observability](observability-architecture.md) - the in-app pipeline the export starts from
- [Tutorial 26](tutorials/26-watch-the-fleet-in-grafana.md) - the whole path with a shipped server, hands on

## In the app and outside it { #two-ways }

| | In-app dashboards | External tool |
|---|---|---|
| What it sees | The process it runs in | Every process that sends: the app, its shipped servers, other applications |
| Setup | None | A collector and a tool; `OTEL_EXPORTER_OTLP_ENDPOINT` on the app |
| History | The ring buffer, and 30 days on disk by default | As long as the store keeps it |
| Alerts | None | The tool's own alerting |
| Names | The app's own view of its spans and meters | The OpenTelemetry standard names, plus `saip.*` |

Both read the same signals. Nothing leaves the process until a collector is configured, so a desktop install that never sets one sends nothing.

## Four steps { #steps }

| Step | What happens | In the repository |
|---|---|---|
| **1 Send** | Every process exports traces, metrics and logs over OTLP under its own resource: `service.name`, `service.instance.id`, and `saip.source.kind` (`local` or `shipyard`). The desktop app exports once `OTEL_EXPORTER_OTLP_ENDPOINT` is set; Shipyard Run hands the same collector and an identity to every server it starts, and to a server on a remote target only a collector that target can reach. | `SourceIdentity`, `OtlpCollector` |
| **2 Collect** | One OpenTelemetry Collector receives all of them, OTLP on 4317 (gRPC) and 4318 (HTTP). | `grafana/docker-compose.yml` |
| **3 Store** | Traces go to Tempo, metrics to Prometheus, logs to Loki. The identity stays with every record: the `job` and `instance` labels in Prometheus, the stream labels in Loki, the resource attributes in Tempo. | `grafana/provisioning/` |
| **4 Monitor** | The tool does the monitoring, not the app. Grafana reads the three stores through eighteen dashboards in two sets, every panel filtered by Service and Instance; a log line opens its trace, the stores keep the history, and Grafana Alerting sends alerts to Slack, e-mail or a webhook. | `grafana/dashboards/` |

Steps 2 to 4 are the Grafana side of the reference, and any of them can be replaced. They run in one `grafana/otel-lgtm` container; any OTLP collector with a Prometheus-compatible store, Tempo, Loki and a Grafana that reads them takes its place, and [What the dashboards assume](features/observability/grafana-reference.md#assumptions) lists what they must do the same way. Step 1 does not change with the tool: Datadog, Honeycomb, New Relic, Jaeger, Grafana Mimir or any other OTLP backend receives the same data.

When the app calls a tool on an MCP server, it sends the W3C trace context with the call. A server that exports too reports its spans under the caller's trace, so one trace runs from the chat turn into the server's tool; see [One trace across an MCP call](features/observability/external-export.md#mcp-trace).

## Standard names first { #names }

Every metric belongs to one of two families, and a name goes into the second only when the first has nothing for it.

| Family | Names | What they cover | Who sends them |
|---|---|---|---|
| **OpenTelemetry standard** | `gen_ai.*`, `mcp.*`, `db.client.*`, `http.*`, `jvm.*`, resource `service.*` | Model calls and tokens, agent invocations, tool calls, MCP client and server requests, vector store operations, HTTP, JVM | Any instrumented application, this app and its servers included |
| **Spring AI Playground extensions** | `saip.*`, resource `saip.source.kind` and `saip.shipyard.*` | Approvals, risk signals, the agent loop guard, the tool sandbox, MCP connections and sign-ins, the Ollama server, management tool calls | This app and its servers only |

OpenTelemetry defines the first family: the GenAI and MCP names in the [GenAI semantic conventions](https://github.com/open-telemetry/semantic-conventions-genai), which are still in development, and the database, HTTP, JVM and resource names in the [semantic conventions](https://opentelemetry.io/docs/specs/semconv/). [Telemetry Conventions](features/observability/telemetry-conventions.md#standard) lists every name the app sends, each group linked to where it is defined.

The extensions are what no convention describes today. OpenTelemetry has no metric for a person approving a tool call or a sandbox refusing a file read, and no attribute that says whether a process is a desktop app or a shipped server. The app keeps them under its own `saip.` prefix, where they cannot collide with a future standard name, and the standard dashboards ignore them. Another application can follow the same rule with a prefix of its own.

Reaching the standard names takes work in a Spring AI application. Spring AI 2.1 records its own meters, `gen_ai.client.operation` as a timer, `gen_ai.client.token.usage` as a counter, `spring.ai.tool` and `db.vector.client.operation`, which differ from the conventions in name or type. The app's [`observability.semconv`](https://github.com/spring-ai-community/spring-ai-playground/tree/main/src/main/java/org/springaicommunity/playground/observability/semconv) package records the standard GenAI, agent, tool, MCP and database metrics itself, and the Spring AI meters are not exported. Spans carry the standard operation names as well (`invoke_agent`, `chat`, `embeddings`, `execute_tool`, and `mcp.method.name` on MCP calls); [Spans](features/observability/telemetry-conventions.md#spans) lists them.

## The reference in Grafana { #reference }

This side of the reference is what a team would otherwise assemble by hand: the stack, the dashboards and the queries behind them, all reading the standard names. [Grafana Reference](features/observability/grafana-reference.md) sets it up.

| Set | Dashboards | Reads | Fills for |
|---|---|---|---|
| **GenAI Monitoring** (`genai-*`, 13) | Fleet, Overview, Models, Tokens & Cost, Tools, Agents, Vector Store, MCP Client, MCP Server, Traces, Logs, JVM Runtime, HTTP | OpenTelemetry standard names only, plus Tempo and Loki | Any application that sends them |
| **Spring AI Playground** (`saip-*`, 5) | Fleet, Safety, Agent Loop, MCP Servers, Ollama | `saip.*` | This app and its servers |

The two sets follow the same split as the names. GenAI Monitoring is the part any GenAI application reuses as is: it filters by the standard `job` and `instance` labels only and needs nothing from this app. Spring AI Playground shows how an application adds dashboards for its own signals next to the standard ones, with a Source kind picker (`local` or `shipyard`) on top. The two sets link to each other by UID: with both imported, a Fleet row opens that source's Overview, Traces or Logs.

With the reference running, GenAI monitoring comes down to four things, each done by Grafana rather than by the app:

- **See.** Fleet shows every source in one table; the other dashboards break model calls, tokens, tools, agents, vector store and MCP traffic down by source.
- **Follow.** A log line opens its trace in Tempo, and a tool call that crossed into an MCP server is one trace across both processes.
- **Alert.** Grafana Alerting evaluates the same PromQL and LogQL the panels use and sends to the contact points you set up, Slack, e-mail or a webhook. The repository ships no alert rules, since thresholds and destinations differ for every team; [Alerts](features/observability/grafana-reference.md#alerts) gives starting points.
- **Keep and share.** The stores keep the history for as long as you configure them to, and everyone with access to Grafana sees the same view.

Each piece also works on its own, for an application other than this one:

- **The dashboards.** The thirteen `genai-*` dashboards in `grafana/dashboards/` are plain Grafana JSON that reads only standard names. Import them for any application; [Use the dashboards with another application](features/observability/grafana-reference.md#other-apps) says what each one needs.
- **The mapping.** The `observability.semconv` package (Apache 2.0) shows how a Spring AI application turns its observations into the standard metrics.
- **The name list.** [Telemetry Conventions](features/observability/telemetry-conventions.md) gives every name and attribute the dashboards read, a checklist for your own instrumentation.
- **The queries.** The alert starting points are PromQL, so a Prometheus rule file with Alertmanager can use them unchanged.

Two limits come from the conventions themselves. They count tokens but define no prices, so Tokens & Cost applies a flat price you enter, and the per-model rates stay in the app's Model Pricing Manager. Few SDKs record the MCP metrics yet, so MCP Client and MCP Server stay empty for an application without them; its MCP tool calls still show up in Tools when it records `gen_ai.execute_tool.duration`.

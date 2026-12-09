---
videos: ep13
description: "Tutorial 26 - send the traces, metrics and logs of the desktop app and a Shipyard server to one OpenTelemetry collector, import the dashboards that ship in the repository, read the whole fleet on one screen, follow one tool call from the app into the server, and alert when a source stops reporting."
---

# Tutorial 26 - Watch the Fleet in Grafana

**Time** 25 min · **Difficulty** ★★☆ · **Surfaces** Observability + Shipyard + Grafana

!!! abstract "Goal"
    The app's own **Observability** tab sees one process. Once you ship servers with Shipyard you run a small fleet: the desktop app and every container it started. In this tutorial you send all of them to one OpenTelemetry collector, import the dashboards, read every source on one screen, follow a single tool call from the app into a shipped server, and set up an alert for a source that stops.

This is the [GenAI Monitoring Reference Architecture](../genai-monitoring-architecture.md) hands on: the app and the server **send** under the OpenTelemetry standard, one collector **collects**, Tempo, Prometheus and Loki **store**, and Grafana does the **monitoring**. [External Export](../features/observability/external-export.md) and [Grafana Reference](../features/observability/grafana-reference.md) are the reference for every step; this tutorial takes the shortest path through them, with the `unit-desk` server of [Tutorial 25](25-manage-a-shipped-server.md).

## What you need { #prerequisites }

- Spring AI Playground 0.2.0-M15 or later, with Ollama and the default chat model for the chat question in section 5.
- Docker installed and running.
- Ports 3000, 4317 and 4318 free on this machine.
- Optional: a checkout of the [repository](https://github.com/spring-ai-community/spring-ai-playground), which starts the stack with every dashboard in place.

## 1. Start a collector and Grafana { #stack }

`grafana/otel-lgtm` is one container with an OpenTelemetry Collector, Tempo for traces, Prometheus for metrics, Loki for logs, and a Grafana that already reads all three. Start it one of two ways.

With a checkout of the repository, its compose file starts the container with all eighteen dashboards already in a **Spring AI Playground** folder, and you skip the import in section 3:

```bash
docker compose -f grafana/docker-compose.yml up -d
```

Without a checkout, start the image on its own and import the dashboards from grafana.com in section 3:

```bash
docker run -d --name otel-lgtm -p 127.0.0.1:3000:3000 -p 4317:4317 -p 4318:4318 grafana/otel-lgtm:0.39.0
```

When the container is up, open `http://localhost:3000`. Grafana in this image needs no sign-in.

!!! note "Made for one machine"
    Grafana in this image runs as an anonymous administrator, which is why port 3000 is published on `127.0.0.1` only. The collector ports 4317 and 4318 stay reachable from containers, because a shipped server reaches the collector through Docker.

## 2. Point the app at the collector { #export }

Nothing leaves the app until a collector is configured. Quit the app and start it again with the standard OpenTelemetry variables:

```bash
OTEL_EXPORTER_OTLP_ENDPOINT=http://127.0.0.1:4318 OTEL_METRIC_EXPORT_INTERVAL=10000 java -jar spring-ai-playground-*.jar
```

In the desktop app, add the same two variables with **Add Environment Variable** in the launcher's [Environment Variables](../getting-started/desktop.md#9-use-environment-variables-for-keys-and-secrets) card, then launch. The values go to the app's process environment.

`OTEL_EXPORTER_OTLP_ENDPOINT` sends traces, metrics and logs to the collector. `OTEL_METRIC_EXPORT_INTERVAL=10000` pushes metrics every 10 seconds instead of every minute, which helps while you watch; leave it out later.

Check that data arrives. In Grafana, open **Explore**, pick the **Prometheus** data source, switch the query editor from **Builder** to **Code**, enter the query below and click **Run query**:

```promql
count by (saip_source_kind) (process_uptime_seconds)
```

![Grafana Explore on the Prometheus data source with the query count by (saip_source_kind) (process_uptime_seconds) in the Code editor, a graph whose only series is local at 1, and the raw result {saip_source_kind="local"} 1](../assets/images/tutorials/tutorial-26-explore.png)
*One series, `local`: so far the desktop app is the only source.*

The same check works for the other two signals: Loki `{service_name="spring-ai-playground"}` lists the app's log lines and Tempo `{resource.service.name="spring-ai-playground"}` its traces.

## 3. Import the dashboards { #import }

Eighteen dashboards are published on grafana.com in two sets: **GenAI Monitoring** (`genai-*`, 13) reads only the OpenTelemetry standard metrics, so it works for any application that sends them; **Spring AI Playground** (`saip-*`, 5) reads what only this app sends, such as approvals, risk signals, the Shipyard fleet and its Ollama server. This app fills both, so in the end you want all eighteen. The walkthrough below starts with the Spring AI Playground **Fleet**, which tells the desktop app and the shipped servers apart, and the GenAI Monitoring **Overview**, **Tools**, **Traces** and **Logs** it links to.

!!! tip "Started with the compose file?"
    Then the eighteen dashboards are already in the **Spring AI Playground** folder. Go on to [section 4](#shipyard).

Import a dashboard by its grafana.com ID, Fleet first:

1. **Dashboards → New → New folder**, name it `Spring AI Playground` and click **Create**. The import screen picks a folder but cannot create one.
2. **Dashboards → New → Import dashboard**.
3. Enter `26253`, the ID of Spring AI Playground - Fleet, and click **Load**.
4. Under **Folder**, pick **Spring AI Playground**. Leave the UID `saip-fleet` as it is: the dashboards link to each other by UID.
5. Click **Import**.

The table lists every ID. Without access to grafana.com, upload the file of the same UID from [`grafana/dashboards/`](https://github.com/spring-ai-community/spring-ai-playground/tree/main/grafana/dashboards) in step 3 above instead.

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

![The Import dashboard options of Fleet - Name Spring AI Playground - Fleet, Folder Spring AI Playground, Unique identifier (UID) saip-fleet next to Change uid, and the Import and Cancel buttons](../assets/images/tutorials/tutorial-26-import.png)
*Keep the UID. Fleet's links to Overview, Traces and Logs go by UID.*

Repeat steps 2 to 5 for Overview, Tools, Traces and Logs, and for the other thirteen when you want them. Each dashboard opens on the default Prometheus, Tempo and Loki data sources of your Grafana, and the pickers at its top switch them if you have more than one.

## 4. Bring a shipped server into the fleet { #shipyard }

A server that Shipyard runs reports to the same collector as the app that ran it. There is nothing to set: the app hands its own collector to the container when it starts it.

Open **Shipyard**. If `unit-desk` from Tutorial 25 is still running, it was started before the app knew the collector: stop it with **⋯ → Stop**. If you do not have it yet, ship it: **Ship New Server**, **+ Built-in**, tick `convertUnits` and `getCurrentTime`, **Done**, name it `unit-desk`, **Ship**.

Click **Run**. The run dialog has a **Telemetry** line under the Docker check:

![The Run: unit-desk dialog - target local - Docker on this machine, Docker 29.9.3 reachable, the line Telemetry: reports to http://host.docker.internal:4318 as unit-desk@local.ab052526, the image, port and state lines, the masked SAIP_MCP_AUTH_TOKEN field and the docker compose command](../assets/images/tutorials/tutorial-26-run.png)
*Inside the container, `localhost` would be the container itself, so the app passes the collector as `host.docker.internal`. The server reports as `unit-desk@local.<mark>`, its own instance id.*

Fill **SAIP_MCP_AUTH_TOKEN** with a long random value as in Tutorial 25 and click **Run**. Once the server page reads **Running on :18282**, it is a second source. Its metrics arrive about a minute later: a shipped server pushes them every minute, because the app does not pass its own `OTEL_METRIC_EXPORT_INTERVAL` on.

## 5. Make some traffic { #traffic }

Give both sources something to report:

- In **Agentic Chat**, ask a question, for example `In one sentence, what is OpenTelemetry?`.
- In **Shipyard**, open `unit-desk`, then **Tools (2)**, click **Try** on `convertUnits`, replace the arguments with `{"value": 30, "from": "pyeong", "to": "m2"}` and click **Run**. The answer, `99.173553719`, comes from the container.

## 6. Read the fleet { #fleet }

Open **Spring AI Playground - Fleet**. It starts on **Last 30 minutes**. The first row counts the desktop apps and Shipyard servers reporting now, and adds up the human approvals and risk signals of every source; the **Sources** table has one row per source.

![The Fleet dashboard - Source kind, Service and Instance pickers set to All, the totals Desktop apps 1, Shipyard servers 1, and HITL decisions and Risk signals none, and the Sources table with the columns Kind, Service, Instance, Target, Up, Agent runs, Tokens, Tool calls, HITL, Not approved, Risk signals and Sandbox blocks: a local row for spring-ai-playground/spring-ai-playground with 1 agent run and 832 tokens, and a shipyard row for spring-ai-playground/unit-desk with target local and 1 tool call, both up](../assets/images/tutorials/tutorial-26-fleet.png)
*`local` is the desktop app, `shipyard` the server. Each row has its own instance id, and `Target` says where a shipped server runs.*

The columns count what happened in the selected time range: agent runs (chat turns), tokens, tool calls, human approvals, the ones not approved, risk signals and sandbox blocks. The `unit-desk` row counts the call from **Try** as a tool call of the server, because that is where the tool ran. A source's **Service** is `service.namespace/service.name`, so the server reads `spring-ai-playground/unit-desk`.

Click `spring-ai-playground/unit-desk` in the **Service** column. A small menu offers **Open Overview for this source**, **Open Traces for this source**, **Open Logs for this source** and **Open Safety for this source**; each opens that dashboard with **Service** and **Instance** already set to this row. The **Service** and **Instance** pickers at the top of every dashboard do the same by hand, for any mix of sources, and the Spring AI Playground set adds **Source kind**.

## 7. Follow a tool call into the server { #trace }

The **Try** call started in the app and ran in the container, and both report the same trace.

1. Open **Tools** from the **GenAI Monitoring** links menu at the top of any dashboard.
2. Open the **Service** picker, pick `spring-ai-playground/unit-desk`, and click anywhere outside the picker to apply it.
3. In **Recent tool calls** at the bottom, click the trace ID of the newest row. Its root span is `POST /**` of `spring-ai-playground`: the trace started with your click on **Run**.

![Explore with Tempo showing the trace - Services 2, Spans 35, and a waterfall where the spring-ai-playground request POST /** holds secured request, under which spring-ai-playground/unit-desk POST /mcp and GET /mcp and the server's own spans follow](../assets/images/tutorials/tutorial-26-trace.png)
*One trace, two services. The app put the trace context on its MCP requests, so the server's spans hang under the app's request instead of starting a trace of their own.*

Further down, the server records the call as a `tools/call convertUnits` span with the MCP and GenAI attributes (`mcp.method.name`, `gen_ai.operation.name`, `gen_ai.tool.name`) and the tool run under it as `execute_tool convertUnits`. Any MCP client that sends a trace context gets the same join, as [One trace across an MCP call](../features/observability/external-export.md#mcp-trace) explains.

## 8. From a log line to its trace { #logs }

Open **Logs**, set **Service** to `spring-ai-playground/unit-desk`, type `tool.exec.done` into **Search** and press **Enter**, then click the line of `convertUnits` to expand it. Under **Links**, `trace_id` has a **Trace:** link with the same trace ID as section 7; it opens that trace in Tempo.

![The GenAI Monitoring Logs dashboard with Service spring-ai-playground/unit-desk and Search tool.exec.done, with the convertUnits line expanded - Links with trace_id Trace: and the trace ID, and Fields with saip_shipyard_server unit-desk, saip_source_kind shipyard and the span and trace IDs](../assets/images/tutorials/tutorial-26-logs.png)
*The jump from `trace_id` to Tempo is a derived field of the Loki data source, which `grafana/otel-lgtm` sets up for you.*

## 9. Stop the server { #down }

In Shipyard, stop `unit-desk` with **⋯ → Stop**. About two minutes later its row in **Fleet** reads **down**, and it stays in the table for the rest of the time range, so its counts are not lost.

![Fleet after the stop - Desktop apps 1 and Shipyard servers 0, and the Sources table with spring-ai-playground/spring-ai-playground up and spring-ai-playground/unit-desk down, still showing its 1 tool call](../assets/images/tutorials/tutorial-26-down.png)
*`Up`, **Desktop apps** and **Shipyard servers** look at the last two minutes; the other columns at the whole range.*

Started again from the same page, it comes back under the same instance id. Leave it stopped for now: the next section needs a source that went quiet.

## 10. Alert when a source stops { #alert }

The app sends the signals, and the tool decides when to tell someone. A stopped server is the first thing worth an alert, and it needs nothing from this app: the query reads `target_info`, which every OpenTelemetry source sends.

1. Open **Alerting → Alert rules** and click **New alert rule**.
2. Name it `A source stopped reporting`.
3. Under **Define query and alert condition**, keep the **Prometheus** data source, switch the editor from **Builder** to **Code** and enter the query from [Alerts](../features/observability/grafana-reference.md#alerts):

    ```promql
    group by (job, instance) (last_over_time(target_info[1h])) unless group by (job, instance) (last_over_time(target_info[2m]))
    ```

4. Click **Preview alert rule condition**.

![The New alert rule form - name A source stopped reporting, the Prometheus query in the Code editor, the Table with one series instance unit-desk@local.7ffab10c job spring-ai-playground/unit-desk at 1, and the Alert condition WHEN QUERY IS ABOVE 0 with the same series marked Firing](../assets/images/tutorials/tutorial-26-alert.png)
*Every source seen in the last hour that has not reported in the last two minutes: only the stopped `unit-desk`. The desktop app keeps reporting, so it is not in the list.*

The preview is enough to see the rule work. To keep it, pick a folder and an evaluation group in sections 3 and 4 of the form, pick where the alert goes under **Configure notifications**, and click **Save**. That destination is a **contact point**: **Alerting → Notification configuration → New contact point** offers Email, Slack, Webhook and many more integrations. The image starts with a single contact point, `empty`, which sends nowhere. [Alerts](../features/observability/grafana-reference.md#alerts) has more starting points, for failing and slow model calls, failing tool calls, risk signals and a stopped Ollama.

## What you learned { #recap }

- **One variable turns export on.** `OTEL_EXPORTER_OTLP_ENDPOINT` sends traces, metrics and logs, and every server the app runs inherits it.
- **Every process is its own source.** The desktop app is `local`, each shipped server is `shipyard` with an instance id of its own, and every panel filters by service and instance.
- **The dashboards come in two sets.** The GenAI Monitoring set reads only standard OpenTelemetry metrics; the Spring AI Playground set adds what only this app sends. They link to each other by UID. Every name they read is in [Telemetry Conventions](../features/observability/telemetry-conventions.md), and [GenAI Monitoring Reference Architecture](../genai-monitoring-architecture.md) explains the split.
- **A call keeps one trace across processes.** A tool call that crosses from the app into a shipped server shows up as one trace with both services.
- **Alerting is the tool's job.** The app ships no alert rules; Grafana Alerting runs a query over the same data and sends to the contact points you choose.

## Next steps

- Every variable, attribute and troubleshooting step: [External Export](../features/observability/external-export.md) for sending, [Grafana Reference](../features/observability/grafana-reference.md) for the stack and the dashboards.
- Watch another application, Spring AI or not, with the GenAI Monitoring set: [Use the dashboards with another application](../features/observability/grafana-reference.md#other-apps).
- Run the server on another machine and point it at a collector it can reach: [Connect a Shipyard server](../features/observability/external-export.md#shipyard).
- How a signal gets from the code to the collector: [Observability Architecture - External export](../observability-architecture.md#external-export).
- The same signals inside the app, for one process: [Observability](../features/observability/index.md).

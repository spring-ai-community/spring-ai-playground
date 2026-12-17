---
title: External Export
description: Send traces, metrics and logs from the desktop app and every server Shipyard deployed to any OpenTelemetry backend with the standard OTEL_EXPORTER_OTLP_ENDPOINT variable, tell the sources apart by resource attributes, and keep one trace across an MCP call into a shipped server.
---

# External Export

The fourteen in-app dashboards read this JVM only. When more than one Spring AI Playground process is running, the desktop app plus the MCP servers that [Shipyard](../mcp-server/index.md#shipyard) deployed, the question becomes "which process did this?" and the answer has to live in an external store. This page sends the signals there: traces, metrics and logs from the app and every shipped server, each under its own identity, to any OpenTelemetry backend. [Grafana Reference](grafana-reference.md) is the backend that ships in the repository, with the stack, the dashboards and starting points for alerts; [GenAI Monitoring Reference Architecture](../../genai-monitoring-architecture.md) explains the design.

![GenAI monitoring in four steps - 1 Send: Spring AI Playground, the MCP servers Shipyard deployed and any other OpenTelemetry application send traces, metrics and logs over OTLP, each under its own identity; 2 Collect: one OpenTelemetry Collector gathers them; 3 Store: Tempo keeps the traces, Prometheus the metrics and Loki the logs; 4 Monitor: the external tool, not the app, does the monitoring; Grafana shows them in two dashboard sets, follows a log line to its trace, keeps the history and sends alerts to Slack, e-mail or a webhook. Steps 2 to 4 are the external monitoring tool, with grafana/otel-lgtm in one container as the reference; any OTLP tool can take its place. The GenAI Monitoring set of 13 dashboards reads the OpenTelemetry standard names that every source sends; the Spring AI Playground set of 5 reads the saip.* extensions that only this app and its servers send](../../assets/images/observability-fleet-export.svg){ loading=lazy }

For the pipeline inside the app and the per-signal export switches, see [AI Agent Observability Architecture → External export](../../observability-architecture.md#external-export). For the `saip_monitor_*` and `saip_shipyard_*` tools that carry the same identity to an external AI, see [Management Tools](../mcp-server/management-tools.md).

## Prerequisites { #prerequisites }

- Spring AI Playground 0.2.0-M15 or later, which bundles the Spring Boot OpenTelemetry starter. A server shipped from an older app runs an older image and exports nothing, whatever its environment says; raise `spring.ai.playground.shipyard.image-tag` and **Rebuild** it.
- An OTLP collector to send to, over HTTP by default or gRPC on request. The [Grafana Reference](grafana-reference.md) is one in a single container that needs only Docker.
- Nothing leaves the JVM until a collector is configured. The switch is the standard OpenTelemetry variable `OTEL_EXPORTER_OTLP_ENDPOINT`, so a shell that already exports it for other tools turns export on for this app too; `OTEL_SDK_DISABLED=true` or `management.opentelemetry.map-environment-variables=false` keeps it off.

## Turn export on { #export }

The app follows the OpenTelemetry SDK environment variables, which Spring Boot maps onto its own properties:

| Variable | What it does |
|---|---|
| `OTEL_EXPORTER_OTLP_ENDPOINT` | Base URL of an OTLP/HTTP collector, for example `http://127.0.0.1:4318`. Traces go to `<base>/v1/traces`, metrics to `<base>/v1/metrics` and logs to `<base>/v1/logs`. |
| `OTEL_EXPORTER_OTLP_TRACES_ENDPOINT`, `..._METRICS_ENDPOINT`, `..._LOGS_ENDPOINT` | The full URL for one signal, used as given; wins over the base URL for that signal. |
| `OTEL_EXPORTER_OTLP_HEADERS` | `key=value` pairs sent with every export, for a collector that needs credentials. |
| `OTEL_METRIC_EXPORT_INTERVAL` | Push interval of the metrics in milliseconds (`60000` by default). |
| `OTEL_SERVICE_NAME`, `OTEL_RESOURCE_ATTRIBUTES` | Defaults for the identity below, where the app's own source properties do not set a key. |
| `OTEL_SDK_DISABLED` | `true` turns the export off. |

Spring Boot documents the full list. The same settings exist as properties for a YAML file: `management.opentelemetry.tracing.export.otlp.endpoint`, `management.otlp.metrics.export.url` and `management.opentelemetry.logging.export.otlp.endpoint`, each with the full `/v1/...` URL. An environment variable wins over a property in a file.

The one thing the app adds is the metrics switch. Micrometer's OTLP registry would otherwise push to `localhost:4318` on every install, so `management.otlp.metrics.export.enabled` defaults to `true` only when a metrics collector is configured (the variables above, or `management.otlp.metrics.export.url`) and to `false` otherwise. Setting it yourself, anywhere, overrides that default.

## How a source identifies itself { #identity }

One process is one source. Every signal it exports carries the same OpenTelemetry resource attributes, and the Prometheus scrape endpoint carries them as common tags under the same names, so a query written for one path works for the other.

| Attribute | Desktop app | Shipyard server | Prometheus label |
|---|---|---|---|
| `service.namespace` | `spring-ai-playground` | `spring-ai-playground` | `service_namespace` |
| `service.name` | `spring-ai-playground` (`spring.application.name`) | the server name, for example `cafe-desk` | `service_name` |
| `service.instance.id` | the installation's device id (the same value as the `userId` log key) | `<server>@<target>.<mark of the app that ran it>`, for example `cafe-desk@local.5e1d07c3` | `service_instance_id` |
| `service.version` | the app version | the version of the image it runs | `target_info`, and `service_version` where the store promotes it (`grafana/otel-lgtm` does) |
| `saip.source.kind` | `local` | `shipyard` | `saip_source_kind` |
| `saip.shipyard.server` | not set | the server name | `saip_shipyard_server` |
| `saip.shipyard.target` | not set | the Shipyard target it runs on (`local`, or a remote target's name) | `saip_shipyard_target` |
| `deployment.environment.name` | not set unless you name the environment (for example `development` or `production`) | inherited from the app that ran it | `deployment_environment_name` |

`service.*` and `deployment.environment.name` are the OpenTelemetry semantic-convention keys. `saip.source.kind` and `saip.shipyard.*` are this app's own attributes, under its own `saip.` prefix, because no standard attribute says "desktop app or shipped server" or names a Shipyard target.

The mark at the end of a shipped server's instance id is eight hex characters derived from the instance id of the app that ran it. Two people who ship a server with the same name to the same collector therefore stay apart, as the convention requires. A bundle started by hand has no such app and reports as `<server>@local` unless `SAIP_SOURCE_INSTANCE_ID` says otherwise.

The values come from one place, `SourceIdentity`, resolved from `spring.ai.playground.observability.source.*` at startup. An environment post-processor copies them into `management.opentelemetry.resource-attributes.*` (traces, logs and pushed metrics) and `management.metrics.tags.*` (every Micrometer registry, including the scrape endpoint) at the lowest precedence, so a value you set under `management.*` yourself still wins. Where a source property is not set, `OTEL_SERVICE_NAME` and `OTEL_RESOURCE_ATTRIBUTES` supply `service.name`, `service.namespace`, `service.instance.id` and `deployment.environment.name`.

Copying the resource attributes onto every metric as tags is a deliberate convenience: the dashboards then work on any Prometheus without `promote_resource_attributes` or a `target_info` join, and a scrape and a push share label names. A backend that already promotes resource attributes sees the same value twice, once from the resource and once from the data point.

| Property | Env | Default | Notes |
|---|---|---|---|
| `spring.ai.playground.observability.source.kind` | `SPRING_AI_PLAYGROUND_OBSERVABILITY_SOURCE_KIND` | `local` | `local` or `shipyard`. Shipyard sets `shipyard` in the image. |
| `spring.ai.playground.observability.source.name` | `..._SOURCE_NAME` | `OTEL_SERVICE_NAME`, else `spring.application.name` | Becomes `service.name`. Shipyard sets the server name in the image. |
| `spring.ai.playground.observability.source.instance-id` | `..._SOURCE_INSTANCEID` | device id, else the host name | Becomes `service.instance.id`. Set it yourself when two apps run on one machine. |
| `spring.ai.playground.observability.source.environment` | `..._SOURCE_ENVIRONMENT` | `deployment.environment.name` of `OTEL_RESOURCE_ATTRIBUTES`, else not set | Becomes `deployment.environment.name`; forwarded to shipped servers. Without a value the attribute is left out, as OpenTelemetry expects for an unknown environment. |
| `spring.ai.playground.observability.source.shipyard-server` / `shipyard-target` | `..._SOURCE_SHIPYARDSERVER` / `..._SOURCE_SHIPYARDTARGET` | unset | Only a shipped server sets them. |

The management tools answer with the same identity: every `saip_*` result carries a `source` block for the process that answered, and the Shipyard tools add the `source` each deployed server reports with.

## Connect a Shipyard server { #shipyard }

A shipped bundle's `Dockerfile` fixes the identity that never changes (`saip.source.kind=shipyard`, `service.name` and `saip.shipyard.server` set to the server name). Its `compose.yaml` takes what is decided at run time from the shell environment, with defaults for a bundle you run by hand:

```yaml
SPRING_AI_PLAYGROUND_OBSERVABILITY_SOURCE_SHIPYARDTARGET: "${SAIP_SHIPYARD_TARGET:-local}"
SPRING_AI_PLAYGROUND_OBSERVABILITY_SOURCE_INSTANCEID: "${SAIP_SOURCE_INSTANCE_ID:-cafe-desk@local}"
SPRING_AI_PLAYGROUND_OBSERVABILITY_SOURCE_ENVIRONMENT: "${SAIP_SOURCE_ENVIRONMENT:-}"
OTEL_EXPORTER_OTLP_ENDPOINT: "${OTEL_EXPORTER_OTLP_ENDPOINT:-}"
OTEL_EXPORTER_OTLP_TRACES_ENDPOINT: "${OTEL_EXPORTER_OTLP_TRACES_ENDPOINT:-}"
OTEL_EXPORTER_OTLP_METRICS_ENDPOINT: "${OTEL_EXPORTER_OTLP_METRICS_ENDPOINT:-}"
OTEL_EXPORTER_OTLP_LOGS_ENDPOINT: "${OTEL_EXPORTER_OTLP_LOGS_ENDPOINT:-}"
OTEL_EXPORTER_OTLP_HEADERS: "${OTEL_EXPORTER_OTLP_HEADERS:-}"
OTEL_EXPORTER_OTLP_PROTOCOL: "${OTEL_EXPORTER_OTLP_PROTOCOL:-}"
OTEL_EXPORTER_OTLP_TRACES_PROTOCOL: "${OTEL_EXPORTER_OTLP_TRACES_PROTOCOL:-}"
OTEL_EXPORTER_OTLP_LOGS_PROTOCOL: "${OTEL_EXPORTER_OTLP_LOGS_PROTOCOL:-}"
```

The collector lines are the standard OpenTelemetry variables, so a bundle run by hand is configured like any other OpenTelemetry service: `OTEL_EXPORTER_OTLP_ENDPOINT=http://host.docker.internal:4318 docker compose up -d`. An empty value is ignored. `OTEL_EXPORTER_OTLP_PROTOCOL=grpc` (or the per-signal `_TRACES_` / `_LOGS_` form) sends traces and logs over gRPC, to port 4317 of a standard collector; metrics are always pushed over HTTP.

When the app runs a server from the Shipyard tab (or through `saip_shipyard_run`, or `auto-run` from configuration), it fills those in: the target name, the instance id `<server>@<target>.<mark>`, its own environment name when it has one, and the collector it exports to itself. For the collector it passes:

- the three endpoints the app resolved, one per signal, whichever way the app was configured (the base variable, per-signal variables, or the `management.*` properties in a YAML file);
- the transport of each, `grpc` or `http/protobuf`, as `OTEL_EXPORTER_OTLP_TRACES_PROTOCOL` and `OTEL_EXPORTER_OTLP_LOGS_PROTOCOL`, so a server of an app that exports over gRPC speaks gRPC too;
- `OTEL_EXPORTER_OTLP_HEADERS` when the app sends headers, whether they come from that variable or from the `management.*` properties.

Where the server runs decides what reaches it. The target is checked once per endpoint, so a remote target can receive the routable endpoints of a collector and not its loopback ones:

```mermaid
flowchart TB
    RUN["Run a shipped server<br/>Shipyard tab, saip_shipyard_run<br/>or auto-run"]
    HAS{"Collector on<br/>this app?"}
    OFF["Nothing forwarded<br/>the server exports nothing<br/>dialog: Telemetry: off"]
    TARGET{"Deploy<br/>target"}
    LOCAL["Forwarded<br/>loopback host rewritten<br/>to host.docker.internal"]
    LOOP{"Endpoint<br/>loopback?"}
    DROP["Not forwarded<br/>the remote engine cannot reach it<br/>dialog says why"]
    KEEP["Forwarded unchanged<br/>routable address"]
    ENV["Container environment<br/>endpoints, protocols, headers<br/>dialog: Telemetry: reports to ..."]
    RUN --> HAS
    HAS -->|no| OFF
    HAS -->|yes| TARGET
    TARGET -->|local Docker| LOCAL --> ENV
    TARGET -->|remote| LOOP
    LOOP -->|yes| DROP
    LOOP -->|no| KEEP --> ENV
```

- **Local Docker target.** Each endpoint is forwarded with `localhost` / `127.0.0.1` rewritten to `host.docker.internal`, so the container reaches the collector on the Docker host. The run dialog says so: `Telemetry: reports to http://host.docker.internal:4318 as cafe-desk@local.5e1d07c3`.
- **Remote target.** A loopback collector of this machine is not forwarded, because the remote engine cannot reach it; the dialog says why, and a collector with a routable address (`http://otel.example.com:4318`) is forwarded unchanged.
- **No collector on the app.** Nothing is forwarded and the server exports nothing. The dialog says `Telemetry: off - set OTEL_EXPORTER_OTLP_ENDPOINT on this app ...`.

There is no separate switch: forwarding follows the app's own setting. Collector headers are forwarded too, from the `OTEL_EXPORTER_OTLP_HEADERS` variable or, when it is not set, from the `management.*` properties. The value ends up in the container's environment, where `docker inspect` shows it.

A bundle exported before this release has none of these lines in its `compose.yaml`; **Rebuild** it once to bring it into the fleet. Until then its signals, if any, show up as the app's own (`service.name=spring-ai-playground`, `saip.source.kind=local`).

## One trace across an MCP call { #mcp-trace }

When the app calls a tool on an MCP server, the call carries the W3C trace context of the span it is made from, so the server's spans join the app's trace instead of starting their own:

- in the request's `_meta` (`traceparent`, `tracestate`), the carrier the MCP specification and the OpenTelemetry MCP conventions name, which works on every transport including stdio;
- as HTTP headers on HTTP transports, which is what an HTTP server instrumentation such as Spring Boot's reads.

A Spring AI Playground server (the built-in one and every shipped server) records each `tools/call` from a client other than the app itself as a `SERVER` span named `tools/call <tool>`, with `mcp.method.name`, `gen_ai.operation.name=execute_tool`, `gen_ai.tool.name` and, when the call fails, `error.type` (`tool_error` for an error result, the exception class otherwise).

As the OpenTelemetry MCP conventions say, its parent is the context in `_meta` when the request has one, and the HTTP server span of the same request is attached as a span link; without `_meta` it is a child of the HTTP server span. So an Agentic Chat turn, an Inspector call or a **Try** on a server page shows up as one Tempo trace with spans from both `spring-ai-playground` and the shipped server:

```mermaid
sequenceDiagram
    autonumber
    participant TURN as App: chat turn span
    participant TOOL as App: execute_tool #lt;tool#gt; span
    participant SRV as Shipped server
    participant COL as OTLP collector
    participant TEMPO as Tempo

    TURN->>TOOL: the model calls a tool of the server
    TOOL->>SRV: tools/call<br/>_meta: traceparent, tracestate<br/>HTTP headers: traceparent, tracestate
    SRV->>SRV: SERVER span tools/call #lt;tool#gt;<br/>parent = context in _meta,<br/>link = HTTP server span
    SRV-->>TOOL: CallToolResult
    TOOL-->>TURN: tool result
    par each process exports its own spans
        TURN-)COL: chat turn and execute_tool spans<br/>service.name=spring-ai-playground
    and
        SRV-)COL: tools/call span<br/>service.name=the server name
    end
    COL->>TEMPO: spans with one trace id
    Note over COL,TEMPO: one trace: chat turn, execute_tool, tools/call #lt;tool#gt;
```

Every MCP server the app connects to receives this, third-party servers included; the context holds only two random identifiers. `baggage` is sent only to the app's own built-in server. To send nothing, set `OTEL_PROPAGATORS=none` (or leave `management.tracing.propagation.type` empty).

The OpenTelemetry MCP conventions are still in development; the app does not yet create the separate MCP client span they describe, so the server's span hangs off the app's tool span, and `_meta` carries the context on `tools/call` requests only (the HTTP headers go with every request).

## Prometheus pull and OTLP push { #pull-vs-push }

The scrape endpoint at `/actuator/prometheus` carries the identity as labels, because the same keys are Micrometer common tags, so a Prometheus that scrapes the app and every shipped server (publish their ports and add scrape targets) feeds the same dashboards. A shipped server answers `/actuator/prometheus` and `/actuator/metrics` without its bearer token, like the other actuator endpoints except `/actuator/bundle`, so anyone who can reach its port can read its metrics. Two things differ:

- The dashboards list their sources from `target_info` and filter by `job` and `instance`, which the push path sets from the resource. A scrape gives `job` and `instance` from the scrape config and writes no `target_info`, so the dashboards do not list a scraped process; query it in Explore by `service_name`, which the common tags put on every series either way.
- Do not scrape and push the same process into the same Prometheus. Every series arrives twice under different `job` labels and every `sum by (service_name)` doubles.

Pushed timers are exported in seconds (`management.otlp.metrics.export.base-time-unit=seconds`, set in the shipped configuration) so a pushed `gen_ai_invoke_agent_duration_seconds_bucket` and a scraped one share a name.

## Use the dashboards with another application { #other-apps }

Another application sends to the same collector the same way, with the standard `OTEL_EXPORTER_OTLP_ENDPOINT` and its own `service.name` and `service.instance.id`. The GenAI Monitoring dashboards read what it sends; [Grafana Reference → Use the dashboards with another application](grafana-reference.md#other-apps) lists the names each dashboard needs and the instrumentations that provide them.

## Troubleshooting { #troubleshooting }

- **A shipped server shows no data.** Check the container's environment: `docker inspect saip-mcp-<name> --format '{{range .Config.Env}}{{println .}}{{end}}' | grep OTEL_EXPORTER`. Empty endpoints mean the app had no collector configured when it ran the server, or the target is remote and the collector address was loopback. The container's log says where it publishes: `Publishing metrics for OtlpMeterRegistry every 1m to ... with resource attributes {...}`.
- **Traces and logs arrive but no metrics.** `management.otlp.metrics.export.enabled` is set to `false` somewhere, or `OTEL_METRICS_EXPORTER=none`. Without either, a configured collector turns the push on.
- **The container cannot reach `localhost`.** Inside a container `localhost` is the container. The app rewrites a loopback collector to `host.docker.internal` for the local target; for a hand-run `docker compose up`, set `OTEL_EXPORTER_OTLP_ENDPOINT=http://host.docker.internal:4318` yourself.
- **Metrics arrive a minute late.** The push interval defaults to one minute (`OTEL_METRIC_EXPORT_INTERVAL`, or `management.otlp.metrics.export.step`); the app's value is not forwarded to shipped servers.
- **Traces are missing their children in the app.** With `management.tracing.sampling.probability` below `1.0`, an unsampled trace is not exported, and the in-app dashboards lose the parent-child link for it as well. The shipped default is `1.0`.
- **Two apps on one machine look like one.** Both derive the same device id. Set `SPRING_AI_PLAYGROUND_OBSERVABILITY_SOURCE_INSTANCEID` on one of them.
- **The same server on two targets.** Same `service.name`, different `service.instance.id` and `saip.shipyard.target`; pick `$instance` to split them.
- **A call into a shipped server shows up as two traces.** It should be one; see [One trace across an MCP call](#mcp-trace). Two separate traces mean the container runs an image built before this release (rebuild it), `OTEL_PROPAGATORS=none` is set, or something between the app and the container drops both the header and `_meta`.
- **Prompt or response text in Grafana.** It is not exported unless the `spring.ai.*.observations.log-*` toggles are on, and the secret mask of the sandbox does not apply to those spans; see [External export](../../observability-architecture.md#external-export) before turning them on.

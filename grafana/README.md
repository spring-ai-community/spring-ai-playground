# Grafana dashboards for Spring AI Playground

Eighteen dashboards in two sets for the traces, metrics and logs the app and every Shipyard server export over
OTLP. **GenAI Monitoring** (`genai-*`, 13) reads only OpenTelemetry semantic-convention metrics, so any application
that sends them fills it; **Spring AI Playground** (`saip-*`, 5) reads the app's own `saip.*` extensions, its
Ollama server among them. Spring AI Playground fills both. For another application, import GenAI Monitoring and
follow [Use the dashboards with another application](../docs/features/observability/grafana-reference.md#other-apps).
Together with the app they make a reference for monitoring GenAI applications with OpenTelemetry, described in
[GenAI Monitoring Reference Architecture](../docs/genai-monitoring-architecture.md).

The same dashboards are published on grafana.com: search for "GenAI Monitoring" or "Spring AI Playground" at
https://grafana.com/grafana/dashboards/, or take the IDs from the
[user guide](../docs/features/observability/grafana-reference.md#import). Every name the queries read is in
[Telemetry Conventions](../docs/features/observability/telemetry-conventions.md).

| Path | What it is |
|---|---|
| `dashboards/*.json` | The eighteen dashboards, one file per UID. Data sources are dashboard variables (`prometheus`, `tempo`, `loki`), so nothing is mapped at import. |
| `docker-compose.yml` | `grafana/otel-lgtm` with `dashboards/` provisioned into the **Spring AI Playground** folder. |
| `provisioning/dashboards/` | The provisioning file `docker-compose.yml` mounts. |

## Start with everything in place

```bash
docker compose -f grafana/docker-compose.yml up -d
OTEL_EXPORTER_OTLP_ENDPOINT=http://127.0.0.1:4318 java -jar spring-ai-playground-*.jar
```

Grafana opens at http://localhost:3000 as an anonymous admin, published on this machine only. The OTLP receivers on
4317 and 4318 listen on every interface, so containers can reach them (Shipyard servers need this on Linux),
and so can other machines on your network.

## Import into your own Grafana

**Dashboards → New → Import dashboard**, enter the grafana.com ID or upload `dashboards/<uid>.json`, keep the UID and
pick a folder. Start with Spring AI Playground - Fleet (`saip-fleet`), or GenAI Monitoring - Fleet (`genai-fleet`) for
another application: both link to Overview, Traces and Logs. Keep the UIDs, because the dashboards link to each other
by UID. A dashboard provisioned by `docker-compose.yml` cannot be replaced by an import with the same UID.

## What the dashboards assume

- Metric and label names as Prometheus writes OTLP metrics by default: underscores, unit and `_total` suffixes,
  classic histogram buckets, cumulative temporality.
- `job` and `instance` on every series and one `target_info` per source, as a Prometheus-compatible store writes
  them for OTLP data. The `genai-*` set filters by nothing else and reads no `saip_` name.
- Where the conventions changed, both forms are read and added up, for example `gen_ai.client.inference.duration`
  and the older `gen_ai.client.operation.duration`.
- Counts over the selected time range are exact for a process that kept running; a counter whose process restarted
  inside the window is estimated with `increase()`.
- Only functions every Prometheus-compatible store has.
- Grafana 10.2 or later. The set was imported and rendered without a panel or query error on 10.2, 10.3, 10.4,
  11.0, 11.6, 12.0, 12.4, 13.0 and 13.3; before 11.0 an empty trace table shows "No data" instead of "-".
- Tempo 2.4 or later for the trace tables. Every TraceQL query ends in `with (most_recent=true)`; Tempo 2.3 and
  earlier reject the hint with a parse error.

# Grafana dashboards for Spring AI Playground

Fifteen dashboards (Fleet plus one per in-app observability tab) for the traces, metrics and logs the app and every
Shipyard server export over OTLP. The user guide is
[External Export](../docs/features/observability/external-export.md).

| Path | What it is |
|---|---|
| `build-dashboards.py` | The only source. Every panel, query and variable is defined here. |
| `dashboards/*.json` | Generated. One form for everything: provisioned by `docker-compose.yml` and uploaded to grafana.com. Data sources are dashboard variables (`prometheus`, `tempo`, `loki`). |
| `grafana-com/*.md` | Generated. The grafana.com listing overview text of each dashboard. |
| `grafana-com/ids.json` | Hand-edited. The grafana.com ID of each dashboard UID, `null` until it is published. |
| `import-dashboards.py` | Imports the set into a Grafana, from grafana.com (`ids.json`) or from `dashboards/` (`--from-dir`). |
| `docker-compose.yml` | `grafana/otel-lgtm` with `dashboards/` provisioned, for editing the dashboards. |

## What the queries assume

- Metric and label names as Prometheus writes OTLP metrics by default: underscores, unit and `_total` suffixes,
  classic histogram buckets, cumulative temporality. The names are the Micrometer names of Spring AI
  (`gen_ai.client.operation`, `spring.ai.tool`, ...) and of the app (`saip.*`).
- The three identity labels `service_name`, `service_instance_id` and `saip_source_kind` on every series. The app
  sets them as Micrometer common tags, so they exist for a scrape and for an OTLP push alike.
- Window totals (`window_total` in the script) are the last value of a counter in the window minus its last value
  in the day before the window. The baseline is zero when the series is new, when its process started inside the
  window (`process_start_time_seconds`, wall clock) or when it is above the lowest value in the window (a restart at
  the window edge). Only a counter that reset inside the window falls back to `increase()`, which extrapolates to
  the window edges. `python3 grafana/test-window-totals.py` evaluates them with promtool against counter histories
  (steady, restart at the window start, sleep across it, born, closed, restarted after an earlier run); run it after
  changing `window_total`.
- Only functions every Prometheus-compatible store has. Do not add experimental PromQL functions.
- Grafana 10.2 or later (`MINIMUM_GRAFANA`, written into `__requires`). 10.2 is the first release that resolves
  `$__auto` in Loki metric queries, which the Logs dashboard uses. The set was imported and rendered without a panel
  or query error on 10.2, 10.3, 10.4, 11.0, 11.6, 12.0, 12.4, 13.0 and 13.3; before 11.0 an empty trace table shows
  "No data" instead of "-". Raise `MINIMUM_GRAFANA` when a dashboard starts using a newer panel option, transformation
  or variable, after checking it on that release.
- Tempo 2.4 or later for the trace tables. Every TraceQL query ends in `with (most_recent=true)`, so a busy store
  returns its newest traces; Tempo 2.3 and earlier reject the hint with a parse error.

`src/test/java/.../observability/GrafanaDashboardMetricsTest` fails when a dashboard queries a metric or groups by
a label the app does not emit. Add new meters to its catalogue when a dashboard starts using them.

## Change a dashboard

1. Edit `build-dashboards.py`.
2. `python3 grafana/build-dashboards.py` rewrites the dashboards, the listing texts and the ID table in the user
   guide.
3. With the compose stack up, Grafana reloads `dashboards/` on its next provisioning pass; check the change there.
4. `python3 grafana/test-window-totals.py` when `window_total` changed (needs Docker or `PROMTOOL`).
5. `python3 grafana/build-dashboards.py --check` writes nothing and exits 1 when a generated file is out of date.
6. Test in a Grafana without the provisioned set, for example a plain `grafana/grafana` pointed at the same stores:
   `python3 grafana/import-dashboards.py --grafana http://localhost:3001 --from-dir grafana/dashboards`.

Keep the UIDs: Fleet links to Overview, Traces and Logs by UID, and a changed UID is a new dashboard on grafana.com.

## Publish to grafana.com

First publication, once for the set:

1. Sign in at grafana.com, open **My dashboards** and **Upload dashboard** for each `dashboards/<uid>.json`.
   Upload Fleet first.
2. Fill in the metadata, add a screenshot of the dashboard with data, and **Save and Publish**. The public page can
   take several hours to appear.
3. Write each dashboard's ID into `grafana-com/ids.json` and run `python3 grafana/build-dashboards.py`. That fills the
   ID table of the user guide and the "Other dashboards in the set" links of every `grafana-com/<uid>.md`.
4. Paste each regenerated `grafana-com/<uid>.md` into its listing's overview and **Submit**.
5. `python3 grafana/build-dashboards.py --release-check` exits 0 only when nothing is stale and every dashboard has
   an ID; run it before a release.

After a change: upload the regenerated `dashboards/<uid>.json` as a new revision of the same listing (**Upload
revision** shows only when signed in with the owning account). The ID stays the same, so nothing else changes.
Metric names are part of what is published: renaming a meter the dashboards read needs a new revision of every
dashboard that uses it.

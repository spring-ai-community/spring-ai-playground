---
title: Telemetry Conventions
description: The OpenTelemetry metric names and attributes Spring AI Playground exports, which ones are the standard GenAI, MCP, database, HTTP and JVM conventions, and which are the saip.* extensions, so any application that sends the same form fills the same Grafana dashboards.
---

# Telemetry Conventions

The app exports its metrics under the OpenTelemetry semantic-convention names wherever a convention exists, and keeps its own names for what no convention covers. Why the line falls where it does is in [GenAI Monitoring Reference Architecture](../../genai-monitoring-architecture.md#names). The [Grafana dashboards](grafana-reference.md#dashboards) follow the same split, in two sets:

| Set | Reads | Who can fill it |
|---|---|---|
| **GenAI Monitoring** (`genai-*`) | Standard names only: GenAI, MCP, database, HTTP, JVM | Any application that sends these names over OTLP |
| **Spring AI Playground** (`saip-*`) | `saip.*` | Spring AI Playground and the servers Shipyard deployed |

Every source is told apart by its OTLP resource, the [service attributes](https://opentelemetry.io/docs/specs/semconv/resource/service/): `service.namespace` and `service.name` become the Prometheus `job` label (`<namespace>/<name>`), `service.instance.id` becomes `instance`, and the whole resource is written to `target_info`. The standard set filters by `job` and `instance` only; [How a source identifies itself](external-export.md#identity) lists what the app puts there.

The names below are the OpenTelemetry names. In Prometheus, dots become underscores, a duration gets `_seconds`, a byte size `_bytes`, a counter `_total`, and a histogram is read through `_bucket`, `_count` and `_sum`. A label that has no value is not sent.

## Standard metrics { #standard }

Each group links to where OpenTelemetry defines it. The GenAI and MCP names are kept in their own repository, the [OpenTelemetry GenAI semantic conventions](https://github.com/open-telemetry/semantic-conventions-genai), which are still in development, so a name can change there before it settles. The database, HTTP, JVM and system names are part of the [OpenTelemetry semantic conventions](https://opentelemetry.io/docs/specs/semconv/).

The groups: [GenAI client](#genai-client), [Agents and tools](#agents-and-tools), [MCP](#mcp) and [Database, HTTP and JVM](#database-http-and-jvm).

### GenAI client

Defined in [client inference](https://github.com/open-telemetry/semantic-conventions-genai/blob/main/docs/gen-ai/client-inference.md) and [client embeddings](https://github.com/open-telemetry/semantic-conventions-genai/blob/main/docs/gen-ai/client-embeddings.md); `gen_ai.client.operation.duration` is in the [metric registry](https://github.com/open-telemetry/semantic-conventions-genai/blob/main/docs/gen-ai/registry/metrics/gen_ai.client.operation.duration.md).

| Metric | Type | Attributes |
|---|---|---|
| `gen_ai.client.inference.duration` | histogram, s | `gen_ai.operation.name`, `gen_ai.provider.name`, `gen_ai.request.model`, `gen_ai.response.model`, `error.type` |
| `gen_ai.client.inference.time_to_first_chunk` | histogram, s | same as above, without `error.type`; once per streamed call, when its first chunk arrives |
| `gen_ai.client.inference.time_per_output_chunk` | histogram, s | same; once for every chunk after the first, the gap since the chunk before it |
| `gen_ai.client.inference.usage.input_tokens`, `.output_tokens` | counter | the model attributes and `gen_ai.token.modality` |
| `gen_ai.client.inference.operation.input_tokens`, `.output_tokens` | histogram | the model attributes; the tokens of one call |
| `gen_ai.client.embeddings.duration` | histogram, s | the model attributes and `error.type`. Embedding clients often leave the request model empty, so group by `gen_ai.response.model` |
| `gen_ai.client.embeddings.operation.input_tokens` | histogram | the model attributes; the input tokens of one embeddings call |
| `gen_ai.client.operation.duration` | histogram, s | the model attributes and `error.type`; model calls that are neither inference nor embeddings, such as images, audio and moderation |

A chunk is new output of any kind: text, reasoning, or a tool call's name or arguments. A call that is not streamed records no chunk timing.

The conventions keep `gen_ai.client.operation.duration` for operations with no metric of their own and list agent creation, response fetching and the memory operations for it. The app also records its image, audio and moderation calls there, since no GenAI metric covers them yet; group by `gen_ai.operation.name` to tell them apart.

The dashboards also read `gen_ai.client.operation.duration` with `gen_ai.operation.name` `chat`, `text_completion`, `generate_content` or `embeddings`, and `gen_ai.client.token.usage` with `gen_ai.token.type`, so an application on the [previous form of the conventions](https://github.com/open-telemetry/semantic-conventions/blob/v1.41.0/docs/gen-ai/gen-ai-metrics.md) fills the same panels. A source that sends both forms for the same call is counted twice.

### Agents and tools

Defined in [agent invocations](https://github.com/open-telemetry/semantic-conventions-genai/blob/main/docs/gen-ai/invoke-agent.md) and [tool execution](https://github.com/open-telemetry/semantic-conventions-genai/blob/main/docs/gen-ai/execute-tool.md).

| Metric | Type | Attributes |
|---|---|---|
| `gen_ai.invoke_agent.duration` | histogram, s | `gen_ai.operation.name`, `gen_ai.agent.invocation.root`, `error.type` |
| `gen_ai.invoke_agent.inference_calls` | histogram | inference calls one invocation made |
| `gen_ai.invoke_agent.tool_calls` | histogram | tool calls one invocation made |
| `gen_ai.execute_tool.duration` | histogram, s | `gen_ai.tool.name`, `gen_ai.tool.type`, `error.type` |

[`gen_ai.agent.invocation.root`](https://github.com/open-telemetry/semantic-conventions-genai/blob/main/docs/gen-ai/registry/README.md#gen-ai-agent-invocation-root) is `true` for an invocation that no other invocation started. The dashboards count those, so an agent that calls another agent is counted once.

### MCP

Defined in the [Model Context Protocol conventions](https://github.com/open-telemetry/semantic-conventions-genai/blob/main/docs/mcp/README.md).

| Metric | Type | Attributes |
|---|---|---|
| `mcp.client.operation.duration` | histogram, s | `mcp.method.name`, `gen_ai.operation.name`, `gen_ai.tool.name`, `network.transport`, `network.protocol.name`, `error.type` |
| `mcp.server.operation.duration` | histogram, s | `mcp.method.name`, `gen_ai.operation.name`, `gen_ai.tool.name`, `error.type` |
| `mcp.client.session.duration` | histogram, s | `network.transport`, `network.protocol.name`, `error.type` |

### Database, HTTP and JVM

Defined in [database client metrics](https://opentelemetry.io/docs/specs/semconv/db/database-metrics/), [HTTP metrics](https://opentelemetry.io/docs/specs/semconv/http/http-metrics/), [JVM metrics](https://opentelemetry.io/docs/specs/semconv/runtime/jvm-metrics/) and [system metrics](https://opentelemetry.io/docs/specs/semconv/system/system-metrics/).

| Metric | Attributes |
|---|---|
| `db.client.operation.duration` | `db.system.name`, `db.operation.name` (`query`, `add`, `delete`), `db.collection.name`, `error.type`. The vector store operations. |
| `http.server.request.duration` | `http.request.method`, `http.response.status_code`, `http.route`, `url.scheme`, `error.type` |
| `http.client.request.duration` | `http.request.method`, `http.response.status_code`, `server.address`, `url.template`, `error.type` |
| `jvm.memory.used`, `.committed`, `.limit`, `.used_after_last_gc` | `jvm.memory.type`, `jvm.memory.pool.name` |
| `jvm.gc.duration` | `jvm.gc.name`, `jvm.gc.action` |
| `jvm.thread.count` | `jvm.thread.state`, `jvm.thread.daemon` |
| `jvm.class.count`, `jvm.cpu.recent_utilization`, `jvm.system.cpu.utilization` | none |
| `system.filesystem.usage` | `system.filesystem.state`, `system.filesystem.mountpoint` |

Micrometer adds the unit to a few JVM gauges (`jvm_thread_count_threads`, `jvm_class_count_classes`) where the OpenTelemetry Java agent does not; the JVM dashboard reads both spellings. The dashboards also read Micrometer's `process.start.time` (`process_start_time_seconds` in Prometheus) to tell a restart from a counter that kept counting.

Spring AI times every chat client, model, tool and vector store call under its own names, and Micrometer adds an in-flight timer (`.active`) to each. The app replaces those timers with the metrics above and does not export them, nor the advisor timer `spring.ai.advisor`. The Active LLM ops cards in the app count running calls themselves.

## Spring AI Playground extensions { #saip }

What no convention covers is under `saip.`. The attributes in the second table below also appear on the standard metrics where they apply; the GenAI Monitoring dashboards ignore them.

| Metric | Attributes | What it counts |
|---|---|---|
| `saip.hitl.decision` | `saip.hitl.outcome`, `saip.hitl.side` | Approvals a person answered, in chat or for an MCP client |
| `saip.risk.signal` | `saip.risk.signal.type` | Risk events, the ones the Safety tab lists |
| `saip.agent.tool_loop` | `saip.agent.tool_loop.outcome` | Turns the agent loop guard ended or limited |
| `saip.agent.user_choice` | `saip.agent.user_choice.outcome` | Choice questions the model asked, by how they ended |
| `saip.management.call` | `saip.management.tool`, `saip.management.outcome` | Calls of the `saip_*` management tools |
| `saip.tool_studio.sandbox.blocked` | `saip.sandbox.category`, `saip.sandbox.reason` | File and network requests the tool sandbox refused |
| `saip.mcp.connection` | `saip.mcp.connection.outcome`, `saip.mcp.server`, `network.transport` | Connects, disconnects, errors and sign-in waits per MCP server |
| `saip.mcp.oauth.authorization` | `saip.mcp.server` | OAuth sign-ins to an MCP server |
| `saip.ollama.up` | `server.address`, `server.port` | Gauge, 1 when the Ollama server of the chat model answers |
| `saip.ollama.models.loaded`, `saip.ollama.models.installed` | same | Gauges, the models loaded in memory and installed |
| `saip.ollama.vram.usage` | same | Gauge in bytes, the VRAM the loaded models hold |

The Ollama gauges come from the app asking the Ollama server for its state; Ollama itself exports no metrics. The app reports the server its chat model uses, and a Shipyard server without a model reports none. Ollama's model calls and tokens are the standard GenAI metrics above.

| Attribute | On | Value |
|---|---|---|
| `saip.tool.risk.level` | `gen_ai.execute_tool.duration` | The Risk Level (`L0` to `L5`) of the tool, for in-process tools and MCP tools alike |
| `saip.hitl.outcome` | `gen_ai.execute_tool.duration` | Set when a person did not approve the call, with the same value as on `saip.hitl.decision` |
| `saip.mcp.server` | the MCP metrics | The display name of the server in the app |
| `saip.tool.exposed_alias` | `mcp.client.operation.duration` | The name an external tool is published under on the built-in server |
| `saip.source.kind`, `saip.shipyard.server`, `saip.shipyard.target` | resource, and every metric as a label | Desktop app (`local`) or shipped server (`shipyard`), and where it runs |

## Spans { #spans }

Spans carry `gen_ai.operation.name` as well: `invoke_agent` on the Spring AI chat client span, `chat` or `embeddings` on a model call, and `execute_tool` on a tool call, which also has `gen_ai.tool.name` and `gen_ai.tool.type`. A model call carries `gen_ai.provider.name` next to the older `gen_ai.system` that Spring AI sets. A `tools/call` that an MCP server handled is a span named `tools/call <tool>` with `mcp.method.name`, and the vector store operations carry `db.operation.name`. The advisor spans inside a chat client call keep the value Spring AI gives them, `framework`, since the conventions have no operation for them. Prompt and response text is not exported unless the `spring.ai.*.observations.log-*` switches are on.

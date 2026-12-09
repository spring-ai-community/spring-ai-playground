description: Runtime configuration reference - server, AI providers and keys, MCP exposure, observability, sandbox, and data dirs, set from the desktop app, Docker, or source.

# Runtime Configuration

Spring AI Playground is a Spring Boot application, so it reads **standard Spring configuration** - `application.yaml`, OS environment variables, JVM system properties, and command-line arguments. Every knob below can be set the same way in all three launch modes; only the *mechanism* for supplying it differs.

This page is the single reference for those knobs. The task pages - [Desktop App](desktop.md), [Alternative Runtimes](alternative-runtimes.md) - show the everyday paths; come here for the full list.

## How configuration is supplied { #how }

**Precedence**, lowest to highest (a later source overrides an earlier one):

1. The bundled `application.yaml` (including the active profile section, `ollama` by default - the `ollama` / `openai` / `mlx` profiles are defined inline) - the defaults.
2. An external `application.yaml` next to the runtime or under the app config directory.
3. OS **environment variables**.
4. JVM **system properties** (`-Dkey=value`).
5. Command-line arguments (`--key=value`).

**Property ↔ environment-variable mapping.** Any property binds from an env var via Spring's relaxed binding - uppercase, dots and dashes to underscores. So `spring.ai.playground.tool-studio.timeout-seconds` is set by `SPRING_AI_PLAYGROUND_TOOL_STUDIO_TIMEOUT_SECONDS`.

**Per launch mode:**

| Mode | How you set configuration |
|---|---|
| **Desktop app** | The launcher has a **YAML editor** and an **environment-variable editor**, plus seven provider **templates** (Ollama · OpenAI · OpenAI-Compatible for Ollama / llama.cpp / TabbyAPI / LM Studio / vLLM). Pick a template, edit, and it writes your `application.yaml` into the app config directory before starting the bundled runtime. See [Desktop App](desktop.md). |
| **Docker** | Pass `-e KEY=value` for each env var, `-p 8282:8282` to publish the port, and `-e SPRING_PROFILES_INCLUDE=mcp-stdio` to switch transport. Mount a volume to persist data. See [Alternative Runtimes → Docker](alternative-runtimes.md). |
| **Source build** | `./mvnw spring-boot:run` or `java -jar target/*.jar`; supply env vars, `-Dkey=value`, `--key=value`, or an external `application.yaml`. |

## Profiles { #profiles }

The default active profile is **`ollama`** (`spring.profiles.default: ollama`). Profiles ship in the jar:

| Profile | Effect |
|---|---|
| `ollama` *(default)* | Local Ollama chat + embedding models. |
| `openai` | OpenAI chat + embedding (needs `OPENAI_API_KEY`). |
| `mcp-stdio` | Switches the built-in MCP server transport from Streamable HTTP to **STDIO** (see [below](#mcp-stdio-profile)). |
| `mlx` *(auto)* | MLX-optimized Ollama model defaults for Apple Silicon. **Auto-activated**, not set by hand - see the note below. |

Activate with `SPRING_PROFILES_ACTIVE=openai`, layer with `SPRING_PROFILES_INCLUDE=mcp-stdio`, or use `--spring.profiles.active=` / `-Dspring.profiles.active=`.

On an **Apple Silicon Mac** the `mlx` profile is layered onto `ollama` automatically (default chat model `qwen3.5:4b-mlx` plus a model menu of `-mlx` builds alongside the standard GGUF builds, which stay in the menu for image chat - MLX builds ship without vision tensors). An `EnvironmentPostProcessor` gates it on `spring.ai.playground.ollama.mlx-auto-select` (default `true`) and the OS/arch check, so it never activates on Intel, Windows, Linux, or Docker. Pass `--spring.ai.playground.ollama.mlx-auto-select=false` to opt out. The desktop launcher disables this and resolves MLX builds itself - see [Alternative Runtimes → Apple Silicon and MLX models](alternative-runtimes.md#apple-silicon-mlx).

## Server & web { #server }

| Property | Env / `-D` | Default | Notes |
|---|---|---|---|
| `server.port` | `SERVER_PORT` | `8282` | HTTP port for the web UI **and** the built-in MCP endpoint at `/mcp`. |
| `server.shutdown` | relaxed-binding env | `graceful` | Graceful shutdown. |
| `spring.lifecycle.timeout-per-shutdown-phase` | relaxed-binding env | `30s` | Drain time per phase. |
| `spring.ai.playground.desktop.shutdown-token` | `SPRING_AI_PLAYGROUND_DESKTOP_SHUTDOWN_TOKEN` | *(unset)* | Set by the desktop launcher. When set, `/actuator/shutdown` answers only a request that sends it in the `X-Playground-Shutdown-Token` header and has no `Origin` header. |
| `vaadin.pushmode` | relaxed-binding env | `automatic` | Vaadin server push. |
| `spring.ai.playground.ui.enabled` | `SPRING_AI_PLAYGROUND_UI_ENABLED` | `true` | Serves the web UI. When `false`, every path other than `/mcp`, `/sse`, `/actuator/**` and the OAuth callbacks answers `404`, which turns the app into a headless MCP server. A [shipped server](../features/mcp-server/index.md#shipyard) keeps it on, so each server's screens can be opened in a browser; pass `-e SPRING_AI_PLAYGROUND_UI_ENABLED=false` on `docker run` or in `compose.yaml` for a headless one. |
| `spring.ai.playground.ui.access` | `SPRING_AI_PLAYGROUND_UI_ACCESS` | *(unset)* | `open` or `token`: who may open the screens. Unset, a [shipped server](../features/mcp-server/index.md#shipyard) that was started with a token locks its screens and every other app keeps them open. See [Screen lock](#ui-access). |
| `spring.servlet.multipart.max-file-size` / `max-request-size` | relaxed-binding env | `20MB` / `20MB` | Upload limits (Vector Database ingest and chat attachments). |
| `spring.http.clients.read-timeout` | relaxed-binding env | `10m` | Per-request ceiling for **each individual model call**. Local models legitimately take minutes per call, and without this the JDK client default is unlimited, so a dead provider hangs forever. See [Model call timeout](#read-timeout). |
| `management.endpoints.web.exposure.include` | relaxed-binding env | `health,info,metrics,prometheus` | Actuator endpoints exposed at `/actuator/*`. |

### Screen lock (`ui.access`) { #ui-access }

| Value | What happens |
|---|---|
| `open` | Serves the screens to anyone who can reach the port. |
| `token` | Locks every screen behind the built-in MCP server's bearer token. Without a configured bearer token nothing can unlock them, and the page says how to set one. |
| *(unset)* | A shipped server that was started with a token locks its screens; every other app keeps them open. |

- **Sign-in.** A locked screen redirects to a small page at `/ui/login` that asks for the token and sets an `HttpOnly`, `SameSite=Lax` session cookie (`Secure` over HTTPS, also behind a proxy that sends `X-Forwarded-Proto: https`).
- **When it locks again.** The cookie lasts for the browser session. The screens lock again after 30 minutes idle or 8 hours in all, on `POST /ui/logout` (the **Lock screens** button in a shipped server's console; an app locked with `token` has no button of its own), and when the token changes. Unlocked sessions live in memory, so a restart locks the screens for everyone.
- **Wrong tokens.** After five wrong tokens from one address, further attempts from it answer `429` for a minute, the right token included.
- **Paths it leaves alone.** `/mcp`, `/sse` and `/actuator/**` are unaffected. The sign-in and callback paths of an MCP connection's OAuth (`/oauth2/authorization/**`, `/login/oauth2/code/**`) are not among them: they are locked like the screens and need an unlocked session.
- **Console hand-off.** The app that shipped a server unlocks its console for you without showing the token: its link `/ui/console/<name>` asks the server for a one-time code (`POST /ui/handoff` with the bearer token) and redirects to `/ui/enter?code=`, which opens once within 60 seconds. What that protects and what it does not when a server is reachable from other machines is in [Open the console](../features/mcp-server/index.md#console).
- **Cookie names.** A shipped server names its cookies after itself (`JSESSIONID-<name>`, `saip-ui-<name>`), because browsers share cookies across the ports of one host; set `server.servlet.session.cookie.name` to choose the servlet cookie yourself.

### Model call timeout (`read-timeout`) { #read-timeout }

- It applies to every HTTP client Spring builds, which means each individual model call: an Ollama chat or embedding request, and each [RAG pre-retrieval stage](../features/rag/pipeline-studio.md).
- The chat stream's first-signal watchdog is derived from it: this value multiplied by the number of LLM pre-retrieval stages plus one, at least five minutes and at most one hour.
- MCP transports use their own client and are unaffected; see `spring.ai.mcp.server.request-timeout` under [MCP built-in server & exposure](#mcp).

## AI providers & models { #ai }

Provider selection (which Spring AI model backs each capability):

??? note "Model provider and chat settings"

    | Property | Default | Notes |
    |---|---|---|
    | `spring.ai.model.chat` | `ollama` | Set to `openai` by the `openai` Spring profile. Set to `none` to boot model-free: the app starts with no chat provider, a chat send fails fast with "No chat model is configured", and Tool Studio and the built-in MCP server keep working. |
    | `spring.ai.model.embedding` | `ollama` | Used by the Vector Database, chat attachments, and the dynamic tool index. Set to `none` together with `spring.ai.model.chat=none` for an MCP-server-only deployment; embedding-backed features are disabled. |
    | `spring.ai.model.image` / `moderation` / `audio.speech` / `audio.transcription` | `none` | Opt-in capabilities. |

    **Ollama profile** (`ollama`, default):

    | Property | Default | Notes |
    |---|---|---|
    | `spring.ai.ollama.base-url` | `http://localhost:11434` | Point at a remote/host Ollama via `SPRING_AI_OLLAMA_BASE_URL` (common in Docker). |
    | `spring.ai.ollama.init.pull-model-strategy` | `when_missing` | Auto-pull models on startup. |
    | `spring.ai.ollama.chat.options.model` | `qwen3.5:4b` | Default chat model. |
    | `spring.ai.ollama.embedding.options.model` | `qwen3-embedding:0.6b` | Default embedding model. |
    | `spring.ai.ollama.chat.keep-alive` / `spring.ai.ollama.embedding.keep-alive` | `30m` | How long Ollama keeps each model loaded after a call, as a [Go duration](https://pkg.go.dev/time#ParseDuration) (`0` unloads it at once, `-1` keeps it forever); the default trades VRAM for no reload stall. Sent per request, so it wins over the Ollama server's `OLLAMA_KEEP_ALIVE`. For one conversation, put `{"keep_alive": "5m"}` in the chat settings drawer's provider-options JSON. |
    | `spring.ai.playground.chat.models` | `qwen3.5:2b/4b/9b, qwen3.6:27b/35b, qwen3.8:27b, qwen4:35b-a3b, gemma4:e2b/e4b/12b/26b/31b, gpt-oss:20b, deepseek-r1:8b` | The model menu shown in the chat UI. |
    | `spring.ai.playground.ollama.mlx-auto-select` | `true` | On Apple Silicon, auto-activate the [`mlx` profile](#profiles) (MLX model defaults). Set `false` to keep the generic model names. |

    **OpenAI profile** (`openai`):

    | Property | Env | Default | Notes |
    |---|---|---|---|
    | `spring.ai.openai.api-key` | `OPENAI_API_KEY` | *(required)* | Set as an env var; never commit it. |
    | `spring.ai.openai.chat.options.model` | - | `gpt-5.4-mini` | Default chat model. |
    | `spring.ai.openai.embedding.options.model` | - | `text-embedding-3-small` | Default embedding model. |
    | `spring.ai.playground.chat.models` | - | `gpt-5.4, gpt-5.4-mini, gpt-5.4-nano, gpt-5.2` | Chat model menu. |

    Tool / MCP-server API keys (GitHub PAT, `BRAVE_API_KEY`, `MS_TENANT_ID`, Google keys, ...) are documented per surface on the [Default Tools](../features/default-tools/index.md) and [Default MCP Servers](../features/default-mcp-catalog/index.md) pages - they are supplied the same way (env var or the launcher's env editor).

## Telemetry & analytics { #telemetry }

| Knob | How to set | Default | Notes |
|---|---|---|---|
| Google Tag Manager in the UI | `SPRING_AI_PLAYGROUND_TELEMETRY_ENABLED=false` (env) or `-Dspring.ai.playground.telemetry.enabled=false` | enabled (production builds only) | When `false`, the app omits the GTM tag and disables its own GA. Development mode (`mvnw spring-boot:run`, IDE runs) never sends telemetry regardless of this switch. Set this for QA / offline / privacy. |

### What is collected { #telemetry-events }

Telemetry is anonymous and content-free: no prompts, no responses, no file names, no
URLs, no API keys, no server addresses. Names of things you create yourself (tools,
presets, custom MCP servers) are masked to `authored` / `custom` / `external` - only
names that ship in the built-in catalogs are ever sent as-is. Every sender goes through
one of two classes, so the complete list is auditable in code: `UsageEventTracker` for
the events below, and `GoogleAnalyticsNavigationListener` for `page_view`, which
overrides the browser's default page location and title with the bare route path so that
neither the conversation id in the URL nor the conversation title can reach the wire.

| Event | Parameters | Fired when |
|---|---|---|
| `page_view` | route path | Navigating between views |
| `chat_message_sent` | provider, model, reasoning, dynamic_tools, tool_count, image_count, rag_enabled | Sending a chat message |
| `model_selected` | provider, model | Applying chat settings |
| `model_downloaded` | model, via | An Ollama model download completes |
| `tool_called` | tool_name (catalog names only), source, risk_level, hitl, catalog_id (catalog ids only) | A tool call finishes in chat |
| `preset_applied` / `preset_blocked` | preset_id (catalog ids only), dynamic_tools, tool_count | Applying a preset / the key gate blocks Apply |
| `mcp_server_added` | transport, catalog_id (catalog ids only), oauth | Saving and connecting an MCP server |
| `mcp_tools_exposed` | mode, builtin_count, composed_count, max_risk | Applying the Composed Tools drawer |
| `rag_document_indexed` | doc_type, chunk_count | Embedding a document into the vector store |
| `tool_authored` | action, sandbox_overrides, hitl | Saving a tool in Tool Studio |
| `action_card_rendered` | card_type | A visualization action card renders in chat |
| `voice_input_used` | mode | Starting voice input |
| `usage_snapshot` (at most once per day, per app run) | aggregate counters only: recent call/token/error/latency totals, conversation count, installed model count, VRAM, RAM, top quantization, HITL and risk-signal totals | First page load of the day |
| `mcp_server_active` (at most once per day and app run, per configured server) | transport, catalog_id (catalog ids only), oauth, connected | First page load of the day |
| `model_usage` (at most once per day and app run, per model used in the last 24h) | model, provider, calls, tokens, errors, p95_ms | First page load of the day |
| `js_error` (via Google Tag Manager) | error_message, error_url, error_line | An uncaught JavaScript error occurs in the UI |

Session-level user properties: `app_version`, `app_surface` (web/desktop), `platform`,
`chat_provider`, `embedding_provider`, `embedding_model`, `tool_search_index`.

## MCP built-in server & exposure { #mcp }

The playground publishes its own MCP server at `/mcp` (Streamable HTTP). These control its identity and what it exposes - see [MCP Server Proxy](../features/mcp-server/proxy.md) for the UI equivalent.

??? note "Server, exposure and authentication properties"

    | Property | Env | Default | Notes |
    |---|---|---|---|
    | `spring.ai.playground.built-in-mcp-server.name` | relaxed-binding env | `spring-ai-playground-built-in-mcp` | Advertised server name. |
    | `spring.ai.playground.built-in-mcp-server.description` | relaxed-binding env | *(see yaml)* | Advertised description. |
    | `spring.ai.playground.built-in-mcp-server.exposure-mode` | relaxed-binding env | `both` | `builtin-only` · `composed-only` · `both` - whether `/mcp` serves your Tool Studio tools, the composed external tools, or both. |
    | `spring.ai.playground.mcp-server.composed-tools-max-risk` | relaxed-binding env | `L5` | Caps which composed tools are published (`L1`-`L5`). |
    | `spring.ai.playground.mcp-server.composed-tools` | relaxed-binding env | `[]` | Declarative list of composed (proxied) external tools - see [Configure exposure via YAML](../features/mcp-server/proxy.md#yaml-exposure). A non-empty list wins over the drawer's saved selection on every start and makes the drawer's composed section read-only; leave it empty to manage composed tools from the UI. |
    | `spring.ai.playground.mcp-server.auth-token` | relaxed-binding env | *(unset)* | Bearer token required on `/mcp` and `/sse`; a request without `Authorization: Bearer <token>` gets `401`. Also settable from **MCP Server -> gear -> Authentication**; a value here wins and makes that section read-only. Unset, the server serves anyone who can reach the port and logs a warning. The app's own loopback client picks it up. See [Require a bearer token](external-connections.md#bearer-token). |
    | `spring.ai.playground.mcp-server.cors.allowed-origins` | relaxed-binding env (comma separated) | *(empty)* | Origins a browser page may call `/mcp` and `/sse` from. Empty means every origin while a bearer token is required, and only the app's own pages while none is; a cross-origin call that is not allowed gets `403`. A list replaces that default, and `*` allows every origin. See [Browser clients and CORS](external-connections.md#cors). |
    | `spring.ai.playground.mcp-server.cors.enabled` | relaxed-binding env | `true` | `false` sends no CORS headers and skips the `Origin` check on `/mcp` and `/sse`. |
    | `spring.ai.mcp.server.protocol` | relaxed-binding env | `STREAMABLE` | `SSE` · `STREAMABLE` · `STATELESS`. |
    | `spring.ai.playground.mcp-registry.enabled` | relaxed-binding env | `true` | [MCP Registry search](../features/mcp-server/registry.md) on the MCP Server screen and in the management tools. `false` removes it, so no search text leaves the computer. |
    | `spring.ai.playground.mcp-registry.url` | relaxed-binding env | `https://registry.modelcontextprotocol.io/v0.1/servers` | The registry to search. Point it at another registry that speaks the same API. |
    | `spring.ai.playground.add-to-ai.app-icons` | relaxed-binding env | `true` | Whether the [Add to AI](external-connections.md#add-to-ai) popup loads the AI apps' icons from the jsDelivr CDN. `false` leaves the icons out and loads nothing. |
    | `spring.ai.playground.chat.tool-result-max-chars` | relaxed-binding env | `12000` | Caps the characters of any single tool result before it returns to the model in the [Agentic Chat](../features/agentic-chat/index.md) loop - built-in, authored, or external. Oversized results are truncated (with a marker) so one verbose tool call cannot blow up the context window. `0` disables the cap. |
    | `spring.ai.playground.chat.memory-max-messages` | relaxed-binding env | `10` | How many recent messages are sent to the model each turn - the conversation **memory window**. The window opens on a user message, so a cut that lands inside a turn includes that whole turn. Overridable per chat from the settings drawer's **Recent messages** field. See [Context Engineering → Conversation memory](../context-engineering-architecture.md#conversation-memory). |
    | `spring.ai.playground.chat.history-max-messages` | relaxed-binding env | `2000` | Safety cap on the **full local conversation store** that the screen and on-disk history read from; past this the oldest whole turns are dropped. The memory window above is what the model actually sees. |
    | `spring.ai.playground.chat.default-preset` | relaxed-binding env | `self-equipping-agent` | The [prompt preset](../features/agentic-chat/prompt-presets.md) a **brand-new chat** opens with - its system prompt plus, for a dynamic preset, [dynamic tool discovery](../features/agentic-chat/dynamic-tool-discovery.md). It does not touch the built-in MCP exposure. Empty or an unknown id falls back to a plain chat. |
    | `spring.ai.playground.chat.tool-search.enabled` | relaxed-binding env | `true` | Master switch for **[dynamic tool discovery](../features/agentic-chat/dynamic-tool-discovery.md)** - the `toolSearchTool` advisor, the boot-time tool index, and the chat checkbox. `false` removes the feature entirely. |
    | `spring.ai.playground.chat.tool-search.min-tools` | relaxed-binding env | `10` | Minimum searchable tools before the chat's **Dynamic tool discovery** checkbox enables - discovery only pays off with a real catalog to search. |
    | `spring.ai.playground.chat.tool-search.max-results` | relaxed-binding env | `3` | Tool names returned per `toolSearchTool` search. |
    | `spring.ai.playground.chat.tool-search.index-type` | relaxed-binding env | `HYBRID` | `HYBRID` (tool names whose tokens appear in the query rank first, then vector search) or `VECTOR` (vector only). |
    | `spring.ai.playground.chat.tool-search.vector-store` | relaxed-binding env | `DEDICATED` | `DEDICATED` (a private, persisted tool index) or `SHARED` (reuse the RAG vector store). See [Context Engineering → Tools](../context-engineering-architecture.md#tools). |
    | `spring.ai.mcp.server.request-timeout` | relaxed-binding env | derived: approval wait + 30 s (`210s`) | The built-in server's request timeout, which bounds how long a server-to-client elicitation (the HITL approval card) may stay open. It is raised at startup to the [approval wait](#hitl) plus a 30-second transport margin; an explicit value is kept only when it is larger. Keep the unit suffix: a bare number is read as milliseconds. |

## Management tools { #management }

Settings for the [management MCP tools](../features/mcp-server/management-tools.md) that let an external AI operate this app over the built-in MCP server. They are offered only while the built-in server requires a bearer token.

??? note "Management tool properties"

    | Property | Env | Default | Notes |
    |---|---|---|---|
    | `spring.ai.playground.management.enabled` | relaxed-binding env | `true` | Master switch. |
    | `spring.ai.playground.management.tools` | relaxed-binding env | *(all except `mcp-register` and `mcp-call`)* | Categories to offer: `tools` (write, test and publish Tool Studio tools), `mcp`, `mcp-register`, `mcp-call`, `expose`, `monitor`, `shipyard`, `knowledge`, `chat` (run a turn of Agentic Chat). `mcp-register` (register, test and remove MCP servers) and `mcp-call` (call a tool of a registered server once) are off unless listed. |
    | `spring.ai.playground.management.exclude` | relaxed-binding env | `[]` | Tool names to leave out, for example `saip_expose_apply`. |
    | `spring.ai.playground.management.approval` | relaxed-binding env | `destructive` | Which tools ask the client's user first: `destructive` (publishing and deleting tools, exposure changes, registering and removing servers, running and deleting shipped servers, deleting knowledge), `all` (also drafts, tests, ingests, pipelines, ships, stops, reconnects and chat turns), `none` (no prompts; actions rated L4 or higher are refused). |
    | `spring.ai.playground.management.audit-capacity` | relaxed-binding env | `500` | Entries kept for **Observability -> Safety** and `saip_monitor_management_log`, and read back from `audit/` on start. |

## Shipyard { #shipyard }

[Shipyard](../features/mcp-server/index.md#shipyard) ships Local Pass tools, proxied tools and RAG knowledge as standalone MCP server bundles. Everything its UI sets can also be set here.

??? note "Shipyard properties and examples"

    | Property | Env | Default | Notes |
    |---|---|---|---|
    | `spring.ai.playground.shipyard.servers` | relaxed-binding env | `[]` | Servers declared in configuration. On every start the app writes each one's bundle when it is missing or differs from the entry. Declared servers show **Managed by configuration** in Shipyard. See [Fields of a `servers` entry](#shipyard-servers). |
    | `spring.ai.playground.shipyard.targets` | relaxed-binding env | `[]` | Remote Docker engines Shipyard servers can run on, next to the built-in `local` target. Configured targets are read-only in the **Targets** dialog. See [Fields of a `targets` entry](#shipyard-targets). |
    | `SAIP_MCP_AUTH_TOKEN` | same name (env, or a top-level YAML key) | *(unset)* | Bearer token every Shipyard server started from this app requires. It becomes `spring.ai.playground.mcp-server.auth-token` inside the container. When set, the run dialog shows it read-only, and status, Test connection, Add to this app and the connect snippets use it. When unset, the run dialog asks for an optional token (required on a remote target). |
    | `SAIP_OLLAMA_BASE_URL` | same name (env, or a top-level YAML key) | *(unset)* | Ollama endpoint the container uses for a bundle with an Ollama model, instead of `http://host.docker.internal:11434`. When set, the run dialog shows it read-only. |
    | `spring.ai.playground.shipyard.docker-executable` | relaxed-binding env | *(unset)* | Absolute path of the `docker` binary (or a docker-compatible CLI). When unset the app tries `docker` on `PATH`, then the standard Docker Desktop install paths. |
    | `spring.ai.playground.shipyard.image-repository` | relaxed-binding env | `ghcr.io/spring-ai-community/spring-ai-playground` | Base image the generated `Dockerfile` and `compose.yaml` use. |
    | `spring.ai.playground.shipyard.image-tag` | relaxed-binding env | *(`v<app version>` for a release or milestone build, for example `v0.2.0-M15`; `latest` for a development build)* | Tag of that base image. The release workflow publishes every tag as `v<version>`, so a shipped bundle pins the image of the app that exported it. |
    | `spring.ai.playground.shipyard.dependency-check-interval-ms` | `SPRING_AI_PLAYGROUND_SHIPYARD_DEPENDENCYCHECKINTERVALMS` | `30000` | Inside a running bundle: how often an unreachable upstream server or model endpoint is retried. Its tools stay unavailable until the retry succeeds. |
    | `SPRING_AI_PLAYGROUND_UI_ENABLED` | same name | *(unset, screens on)* | Set `false` in the container's environment for a headless shipped server; by default its screens stay reachable on the published port next to `/mcp`, locked by the server's bearer token when it has one (`SPRING_AI_PLAYGROUND_UI_ACCESS` overrides that). **Open console** in Shipyard opens them. See [Server & web](#server). |
    | `spring.ai.playground.bundle-source` | `SPRING_AI_PLAYGROUND_BUNDLE_SOURCE` | *(unset)* | Serves the bundle in this directory. Every start copies it into a fresh working home, so a run never writes into the bundle. The generated `Dockerfile` sets it to `/opt/saip-bundle`; you only set it yourself to serve a bundle directory without Docker. |

    ### Fields of a `servers` entry { #shipyard-servers }

    | Field | Default | Meaning |
    |---|---|---|
    | `name` | *(required)* | Server name, the key the app matches on. |
    | `description` | *(unset)* | Server description. |
    | `version` | `0.1.0` | Bundle version. |
    | `tools` | `[]` | Tool Studio tool **names** to ship. |
    | `transport` | `both` | `http`, `stdio` or `both`. |
    | `host-port` | `18282` | Host port the HTTP transport is published on. |
    | `chat-model` / `embedding-model` | *(unset)* | Each takes `provider` and `model`. The embedding model is derived from this app and written into the bundle; a pipeline with LLM stages before retrieval also needs `chat-model`. |
    | `composed-tools` | `[]` | Proxied tools, the same shape as `spring.ai.playground.mcp-server.composed-tools`, naming upstream servers configured in this app. |
    | `composed-tools-max-risk` | `L5` | Risk cap for `composed-tools`. |
    | `target` | `local` | A target name from `targets`. A server with a `target` always runs there, and the run dialog's target picker is read-only for it. |
    | `knowledge` | `[]` | Search tools over RAG knowledge; see [Fields of a `knowledge` entry](#shipyard-knowledge). |
    | `auto-run` | `false` | Starts the server on its target right after the app has exported or confirmed the bundle, using the run settings in the table above; a remote target then needs `SAIP_MCP_AUTH_TOKEN`. |

    On every start the app writes a declared server's bundle when it is missing or differs from the entry, and leaves it alone otherwise; a server whose container is running is skipped with a warning. Declared servers show **Managed by configuration** in Shipyard, and Rebuild and Delete are disabled for them. A declared server that could not be exported (for example because a named tool does not exist yet) is listed in the Shipyard sidebar with the reason until the next start fixes it.

    ### Fields of a `knowledge` entry { #shipyard-knowledge }

    | Field | Default | Meaning |
    |---|---|---|
    | `source` | *(required)* | A RAG pipeline name or id, or a document title or id: the same sources Agentic Chat can pick. |
    | `name` | `search_<source slug>` | The tool name. Names starting with `saip_` are reserved. |
    | `description` | a template naming the documents | The tool description. |
    | `top-k` | the source's own | Excerpts per search, from 1 to 20. |

    ### Fields of a `targets` entry { #shipyard-targets }

    | Field | Default | Meaning |
    |---|---|---|
    | `name` | *(required)* | Lowercase letters, digits, `.`, `_` and `-`, starting with a letter or digit, up to 40 characters. `local` is taken. |
    | `docker-context` | *(unset)* | An existing `docker context` name. Set exactly one of `docker-context` and `docker-host`. |
    | `docker-host` | *(unset)* | The same value as `DOCKER_HOST`: `ssh://user@host`, `tcp://host:2376`, `unix://...`. |
    | `public-host` | the host of the context or `docker-host`, or `localhost` for a socket | The address clients use to reach published ports. |

    - Every Docker command for that target carries `--context` or `--host`; the global context is never switched.
    - The app stores no keys: `ssh://` uses your ssh-agent and `~/.ssh/config`, and TLS material stays in the docker context.
    - Targets added in the **Targets** dialog are saved to `<home>/mcp/shipyard-targets.json`. Docker contexts with a `tcp://` or `ssh://` endpoint are listed automatically.

    ```yaml
    spring:
      ai:
        playground:
          shipyard:
            servers:
              - name: accident-hotspots
                tools: [accidentHotspotBriefing]
                transport: http
                host-port: 18400
                auto-run: true
    ```

    The same entry as environment variables:

    ```bash
    SPRING_AI_PLAYGROUND_SHIPYARD_SERVERS_0_NAME=accident-hotspots
    SPRING_AI_PLAYGROUND_SHIPYARD_SERVERS_0_TOOLS_0=accidentHotspotBriefing
    SPRING_AI_PLAYGROUND_SHIPYARD_SERVERS_0_TRANSPORT=http
    SPRING_AI_PLAYGROUND_SHIPYARD_SERVERS_0_HOSTPORT=18400
    SPRING_AI_PLAYGROUND_SHIPYARD_SERVERS_0_AUTORUN=true
    ```

    A knowledge server:

    ```yaml
    spring:
      ai:
        playground:
          shipyard:
            servers:
              - name: product-faq
                knowledge:
                  - source: Product FAQ
                    name: search_product_faq
                    top-k: 6
    ```

    A remote target, and a server pinned to it:

    ```yaml
    spring:
      ai:
        playground:
          shipyard:
            targets:
              - name: build-box
                docker-host: ssh://ops@build.example.com
                public-host: mcp.example.com
            servers:
              - name: accident-hotspots
                tools: [accidentHotspotBriefing]
                target: build-box
    ```

    ```bash
    SPRING_AI_PLAYGROUND_SHIPYARD_TARGETS_0_NAME=build-box
    SPRING_AI_PLAYGROUND_SHIPYARD_TARGETS_0_DOCKERHOST=ssh://ops@build.example.com
    SPRING_AI_PLAYGROUND_SHIPYARD_TARGETS_0_PUBLICHOST=mcp.example.com
    SPRING_AI_PLAYGROUND_SHIPYARD_SERVERS_0_TARGET=build-box
    ```

    A bundle's own container is configured the same way. Its `Dockerfile` pins what the bundle was built with (`SPRING_AI_MODEL_CHAT`, `SPRING_AI_MODEL_EMBEDDING`, the model names and, for Ollama, `SPRING_AI_OLLAMA_BASE_URL=http://host.docker.internal:11434`) and the server's telemetry identity (`SPRING_AI_PLAYGROUND_OBSERVABILITY_SOURCE_KIND=shipyard`, `..._NAME` and `..._SHIPYARDSERVER` set to the server name). Its `compose.yaml` passes the bundle's required variables, `SAIP_MCP_AUTH_TOKEN` as `SPRING_AI_PLAYGROUND_MCPSERVER_AUTHTOKEN`, `SAIP_OLLAMA_BASE_URL` to point the container at another Ollama, and the run-time telemetry values `SAIP_SHIPYARD_TARGET`, `SAIP_SOURCE_INSTANCE_ID`, `SAIP_SOURCE_ENVIRONMENT` and the standard `OTEL_EXPORTER_OTLP_*` endpoint, header and protocol variables, which the app fills in when it runs the server (see [External Export](../features/observability/external-export.md#shipyard)). The bundle files under `home/` are plain JSON.

## RAG & vector store { #rag }

Defaults for the [Vector Database](../features/vector-database.md) search bar, and the values a new [RAG pipeline](../features/rag/pipeline-studio.md) starts from. A pipeline keeps its own copy once created, so changing these later does not move existing pipelines.

??? note "RAG and vector store properties"

    | Property | Env | Default | Notes |
    |---|---|---|---|
    | `spring.ai.playground.vectorstore.similarity-threshold` | relaxed-binding env | `0.35` | Minimum cosine score for a chunk to be returned. **Scores are embedding-model specific.** With the default `qwen3-embedding:0.6b` an answering chunk scores roughly 0.48 to 0.65 and an unanswerable question tops out near 0.25; set the cut above your corpus and every search comes back empty. Re-check after switching models, starting from [the measured ranges](../features/rag/pipeline-studio.md#retrieval). |
    | `spring.ai.playground.vectorstore.top-k` | relaxed-binding env | `4` | Documents returned per query. This is the effective limit on what reaches the prompt, since ranking already puts the best chunk first. |
    | `spring.ai.playground.rag.ingest-roots` | relaxed-binding env (indexed: `SPRING_AI_PLAYGROUND_RAG_INGESTROOTS_0`, `_1`, ...) | `<home>/vectorstore/inbox` | Folders a document may be ingested from **by path** (declared documents and the knowledge management tools). A path outside every root is refused, after symbolic links are resolved; `~` expands to the user home. The Vector Database upload dialog stages files itself and is not affected. |
    | `spring.ai.playground.rag.documents` | relaxed-binding env | `[]` | Documents the app ingests at startup, the same inputs as the Vector Database upload dialog. Declared documents show **Managed by configuration** in the Vector Database sidebar and cannot be edited or deleted there. See [Fields of a `documents` entry](#rag-documents). |
    | `spring.ai.playground.rag.pipelines` | relaxed-binding env | `[]` | RAG pipelines applied at startup, the same inputs as the Pipeline Studio dialog. Declared pipelines show **Managed by configuration** in Pipeline Studio and cannot be edited or deleted there. See [Fields of a `pipelines` entry](#rag-pipelines). |
    | `spring.ai.playground.vectorstore.simple-dump-debounce-ms` | relaxed-binding env | `5000` | Debounce before the default `SimpleVectorStore` flushes to disk. |

    ### Fields of a `documents` entry { #rag-documents }

    | Field | Default | Meaning |
    |---|---|---|
    | `source` | *(required)* | Exactly one of `path` (inside `ingest-roots`), `url` (http or https, up to `spring.servlet.multipart.max-file-size`) or `text` (inline body). |
    | `title` | the file name | The key the app matches on. Required for `text`. |
    | `description` | *(unset)* | What the document is about; shown to models that search it. |
    | `extract.reader` | by file extension | `TIKA`, `TEXT`, `JSON`, `MARKDOWN`, `HTML`, `PDF_PAGE` or `PDF_PARAGRAPH`. |
    | `extract.charset` | `UTF-8` | Charset for `TEXT` and `HTML`. |
    | `extract.json-keys` | every key | Comma separated keys to read for `JSON`. |
    | `extract.html-selector` | `body` | CSS selector for `HTML`. |
    | `extract.markdown-include-code-block` / `markdown-include-blockquote` | `true` / `true` | Keep code blocks and blockquotes for `MARKDOWN`. |
    | `extract.markdown-horizontal-rule-create-document` | `false` | Start a new document at every horizontal rule. |
    | `extract.pdf-pages-per-document` | `1` | Pages per document for `PDF_PAGE`. |
    | `split.chunk-size` | `800` | Target chunk size in tokens. |
    | `split.min-chunk-size-chars` | `350` | Minimum chunk size in characters. |
    | `split.min-chunk-length-to-embed` | `5` | Chunks shorter than this are dropped. |
    | `split.max-num-chunks` | `10000` | Upper bound on chunks per document. |
    | `split.keep-separator` | `true` | Keep separators inside chunks. |
    | `split.encoding-type` | `CL100K_BASE` | Tokenizer encoding. |
    | `enrich.keyword` / `keyword-count` | `false` / `5` | Extract keywords per chunk with the chat model. |
    | `enrich.summary` | `false` | Summarize each chunk with the chat model. |
    | `enrich.summary-previous` / `summary-next` | `true` / `true` | Also keep the previous and the next chunk's summary. |

    Each enabled enricher is one chat-model call per chunk, so a chat model must be configured. On every start a declared title that is missing is ingested, one whose source bytes or options changed (the stored `sourceFingerprint`) is deleted and ingested again, and an unchanged one is left alone. Loading runs in the background; declared Shipyard servers are exported after it finishes. A document that could not be loaded is listed in the Vector Database sidebar with the reason until the next start fixes it.

    ### Fields of a `pipelines` entry { #rag-pipelines }

    | Field | Default | Meaning |
    |---|---|---|
    | `name` | *(required)* | The key the app matches on; an existing pipeline with that name is updated in place. |
    | `description` | *(unset)* | What the pipeline is for. |
    | `documents` | `[]` | Document titles or ids; empty means every knowledge-base document. |
    | `pre-retrieval.rewrite` / `rewrite-prompt-template` / `rewrite-target-search-system` | `false` / Spring AI default / `vector store` | Rewrite the query for the search system. |
    | `pre-retrieval.compression` / `compression-prompt-template` | `false` / Spring AI default | Compress the conversation history into a standalone query. |
    | `pre-retrieval.translation` / `translation-target-language` / `translation-prompt-template` | `false` / `english` / Spring AI default | Translate the query. |
    | `pre-retrieval.multi-query` / `multi-query-count` / `multi-query-include-original` / `multi-query-prompt-template` | `false` / `3` / `true` / Spring AI default | Expand the query into several variants. |
    | `retrieval.extra-filter-expression` | *(unset)* | Additional metadata filter expression. |
    | `retrieval.top-k` / `similarity-threshold` | the global `vectorstore.top-k` / `vectorstore.similarity-threshold` | Chunks returned per query and the minimum cosine score. |
    | `post-retrieval.re-rank-by-score` | `true` | Order chunks by score. |
    | `post-retrieval.top-n-truncate` | every chunk | Keep only the first N chunks. |
    | `generation.allow-empty-context` | `false` | Answer even when nothing was retrieved. |
    | `generation.prompt-template` / `empty-context-prompt-template` | Spring AI default | The augmentation prompt, and what the model is told when nothing was retrieved. |
    | `generation.run-augment-llm` | `false` | Run the chat model on the augmented prompt in Pipeline Studio tests. |
    | `generation.document-format` | `TEXT` | `TEXT` or `TEXT_WITH_SOURCE`. |

    Each enabled pre-retrieval step is one chat-model call per query. A template left unset means the Spring AI default.

## Human-in-the-loop approval wait { #hitl }

`spring.ai.playground.hitl.*` sets the one wait that every human decision shares: the chat approval dialog, the chat file-upload, image and choice dialogs, an Inspector call of a HITL tool, the pending Sampling and Elicitation cards, and the built-in server's approval gate. See [Human-in-the-Loop](../features/human-in-the-loop.md#wait) for what you see while it counts down and what happens when it expires.

| Property | Env | Default | Notes |
|---|---|---|---|
| `spring.ai.playground.hitl.approval-wait-seconds` | `SPRING_AI_PLAYGROUND_HITL_APPROVAL_WAIT_SECONDS` | `180` | Seconds a pending human decision stays open before it expires; the tool is not run and the model is told `Tool 'x' was not run: no approval within N s`. Capped at `240`. See [How the wait is bounded](#hitl-wait). |

### How the wait is bounded { #hitl-wait }

- **Cap.** A value above `240` is cut to `240`, so a wait can never outlive the chat stream's 300-second inter-signal timeout. `0` or less means the default, `180`.
- **Derived timeouts.** The transport timeouts that carry an approval (the built-in server's `request-timeout` and the loopback client used for Inspector HITL calls) are this value plus a 30-second margin, so you only ever change this one number.
- **Replaced properties.** It replaces the former `chat.agent-loop.approval-timeout-seconds` (120) and `chat.agent-loop.dialog-timeout-seconds` (180), which are no longer read.
- **No UI field.** Set it in the settings file or the environment.

## Agent loop { #agent-loop }

`spring.ai.playground.chat.agent-loop.*` bounds the [Agentic Chat](../features/agentic-chat/index.md) tool-calling loop. See [Agent Loop](../agent-loop-architecture.md) for how these are enforced; the wait of its interactive dialogs is the shared [approval wait](#hitl). Defaults suit a broad agent; raise the round caps only if a legitimate multi-step task needs more tool rounds.

| Property | Env | Default | Notes |
|---|---|---|---|
| `spring.ai.playground.chat.agent-loop.soft-max-rounds` | relaxed-binding env | `16` | Once a turn exceeds this many tool rounds, further tool calls are answered with a "wrap up now" message instead of running, nudging the model to reply with what it has. |
| `spring.ai.playground.chat.agent-loop.hard-max-rounds` | relaxed-binding env | `18` | Hard stop: the loop is ended with a final message if the model keeps calling tools past this. Raised to `soft-max-rounds` if set lower. |
| `spring.ai.playground.chat.agent-loop.max-identical-calls` | relaxed-binding env | `3` | How many times a tool may be called with identical arguments in one turn before repeats are short-circuited (a legitimate re-read is fine; a stuck loop is not). |
| `spring.ai.playground.chat.agent-loop.interactions-per-round` | relaxed-binding env | `1` | How many interactive dialogs (approval, file upload, choice question, image pick) may open per round. Keep at `1` so a round's blocking waits cannot stack past the stream timeout. |

## Observability { #observability }

`spring.ai.playground.observability.*` ([architecture](../observability-architecture.md)):

| Property | Env | Default | Notes |
|---|---|---|---|
| `...observability.ring-buffer-capacity` | relaxed-binding env | `2000` | Trace events held in memory. |
| `...observability.persist` | relaxed-binding env | `true` | Write traces to disk (one JSON file per trace), and the audit trail and risk events to `audit/<date>/`. |
| `...observability.retain-days` | relaxed-binding env | `30` | Days of persisted traces and audit files to keep. |
| `...observability.max-spans-per-trace` | relaxed-binding env | `200` | Span cap per trace. |
| `...observability.capture-prompt-content` | relaxed-binding env | `true` | Capture prompt/response text in spans. |
| `...observability.max-prompt-content-bytes` | relaxed-binding env | `4096` | Truncation limit per captured message. |
| `...observability.max-captured-messages-per-span` | relaxed-binding env | `16` | Message cap per span. |
| `...observability.active-trace-ttl-seconds` | relaxed-binding env | `300` | Idle-trace finalize timeout. |
| `management.tracing.sampling.probability` | relaxed-binding env | `1.0` | Trace sampling (0.0-1.0). |
| `management.opentelemetry.tracing.export.otlp.endpoint` | `MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT` | *(unset)* | Opt-in: set to a collector URL (for example `http://localhost:4318/v1/traces`) to export spans over OTLP. |
| `management.otlp.metrics.export.enabled` | `MANAGEMENT_OTLP_METRICS_EXPORT_ENABLED` | `true` when a metrics collector is configured, else `false` | Pushes metrics over OTLP every `management.otlp.metrics.export.step` (default `1m`) to `management.otlp.metrics.export.url`. The default follows the collector: on when `OTEL_EXPORTER_OTLP_ENDPOINT`, `OTEL_EXPORTER_OTLP_METRICS_ENDPOINT` or `management.otlp.metrics.export.url` is set, off otherwise, so a desktop install never talks to a collector that is not there. Set it yourself to override either way. |
| `management.opentelemetry.logging.export.otlp.endpoint` | `MANAGEMENT_OPENTELEMETRY_LOGGING_EXPORT_OTLP_ENDPOINT` | *(unset)* | Opt-in: set to a collector URL (for example `http://localhost:4318/v1/logs`) to export log records, with their MDC keys, over OTLP. |
| `OTEL_EXPORTER_OTLP_ENDPOINT` | environment variable only | *(unset)* | The standard OpenTelemetry switch for all three OTLP exports: the collector's base URL, for example `http://127.0.0.1:4318`. Spring Boot maps it onto the three endpoints above (`/v1/traces`, `/v1/metrics`, `/v1/logs`) ahead of any property in a file, and the per-signal `OTEL_EXPORTER_OTLP_*_ENDPOINT` and `OTEL_EXPORTER_OTLP_HEADERS` variables work the same way. Shipyard forwards the app's collector to the servers it runs; see [External Export](../features/observability/external-export.md#export). |
| `spring.ai.playground.observability.source.kind` / `name` / `instance-id` / `environment` | `SPRING_AI_PLAYGROUND_OBSERVABILITY_SOURCE_KIND` (and `_NAME`, `_INSTANCEID`, `_ENVIRONMENT`) | `local` / `OTEL_SERVICE_NAME`, else `${spring.application.name}` / device id / `deployment.environment.name` of `OTEL_RESOURCE_ATTRIBUTES`, else not set | Who this process is in an external store: `service.name`, `service.instance.id`, `saip.source.kind` and, when set, `deployment.environment.name` as OTel resource attributes and as Prometheus common tags. Shipyard sets `kind`, `name` and the `shipyard-server` / `shipyard-target` keys for the servers it ships; see [External Export](../features/observability/external-export.md#identity). |
| `management.metrics.enable.<prefix>` | `MANAGEMENT_METRICS_ENABLE_<PREFIX>` | `true` | Turn a metric family off by name prefix for every exporter, for example `management.metrics.enable.saip.ollama=false` for the Ollama runtime gauges. |

Spring AI's own prompt/completion logging is **off** by default and toggled with `spring.ai.chat.observations.log-prompt` / `log-completion`, `spring.ai.chat.client.observations.log-prompt` / `log-completion`, `spring.ai.tools.observations.include-content`, `spring.ai.vectorstore.observations.log-query-response` (all `false`).

## Tool Studio & JS sandbox { #tool-studio }

`spring.ai.playground.tool-studio.*` ([sandbox architecture](../safety-architecture.md)):

| Property | Env | Default | Notes |
|---|---|---|---|
| `...tool-studio.timeout-seconds` | relaxed-binding env | `30` | Per-tool JS execution timeout. |
| `...tool-studio.fs.base-path` | relaxed-binding env | *(empty: `<app-home>/workspace`)* | Root the filesystem tools write to. |
| `...tool-studio.js-sandbox.allow-network-io` | relaxed-binding env | `false` | Raw Java network access in tool JS (the built-in `fetch` is preferred). |
| `...tool-studio.js-sandbox.allow-file-io` | relaxed-binding env | `false` | Raw Java file access (use `safety.fs`). |
| `...tool-studio.js-sandbox.allow-native-access` / `allow-create-thread` | relaxed-binding env | `false` | Native / thread capabilities. |
| `...tool-studio.js-sandbox.max-statements` | relaxed-binding env | `500000` | Statement budget before the tool is killed. |
| `...tool-studio.js-sandbox.deny-classes` / `allow-classes` | relaxed-binding env | *(see yaml)* | Class allow/deny lists. **Deny always wins**; lowering these weakens the sandbox. |

!!! warning "The sandbox defaults are security-critical"
    `allow-*` flags are `false` and the `deny-classes` list blocks `System`, `Runtime`, `ProcessBuilder`, reflection, `ClassLoader`, and more. Don't widen these globally - grant capability per tool instead (which raises that tool's [Risk Level](../safety-architecture.md)).

## Data directories & logs { #data }

| Path | Controlled by | Default |
|---|---|---|
| App home | `spring.ai.playground.user-home` (the parent directory; the app adds `spring-ai-playground` under it) | `${user.home}/spring-ai-playground` |
| Logs | (derived) | `<app-home>/logs` (rolling file; the `mcp-stdio` profile detaches the console appender) |
| Tool specs | (derived) | `<app-home>/tool/save` |
| MCP connections | (derived) | `<app-home>/mcp/save`; entries added from the MCP Registry but not connected yet are in `<app-home>/mcp/registry-picks.json` |
| Vector store | (derived) | `<app-home>/vectorstore/save` |
| Audit trail | `spring.ai.playground.observability.persist` | `<app-home>/audit/<date>/management.jsonl` and `risk.jsonl` |
| Filesystem-tool workspace | `SPRING_AI_PLAYGROUND_TOOL_STUDIO_FS_BASE_PATH` | `<app-home>/workspace` |

The desktop app points `user-home` at its OS app-data folder, so the tree lives one level below it: macOS `~/Library/Application Support/Spring AI Playground/spring-ai-playground`, Windows `%APPDATA%/Spring AI Playground/spring-ai-playground`, Linux `~/.config/Spring AI Playground/spring-ai-playground`.

## The `mcp-stdio` profile { #mcp-stdio-profile }

For embedding the playground as a **stdio MCP server** inside another MCP client (Claude Desktop, an IDE), activate `mcp-stdio`:

- The MCP JSON-RPC channel becomes process **stdout/stdin**, so the boot banner and startup-info line are silenced and the console log appender is detached (rolling file logging continues under `<app-home>/logs`).
- The Spring web stack and Vaadin UI **stay up on `8282`** - publish it (`-p 8282:8282`) to reach the Inspector in a browser alongside the stdio channel.
- Actuator HTTP endpoints are disabled in this profile.

```bash
# Docker, stdio transport (web UI still available on 8282)
docker run -i --rm -p 8282:8282 -e SPRING_PROFILES_INCLUDE=mcp-stdio ghcr.io/spring-ai-community/spring-ai-playground
```

See [Alternative Runtimes](alternative-runtimes.md) for the full Docker / `java -jar` walkthrough.

## Related

- [Desktop App](desktop.md) · [Alternative Runtimes](alternative-runtimes.md) - the launch flows that consume these knobs
- [MCP Server Proxy](../features/mcp-server/proxy.md) - the UI for exposure; `#yaml-exposure` for the declarative form
- [AI Agent Tool Safety](../safety-architecture.md) - what the sandbox flags mean
- [AI Agent Observability](../observability-architecture.md) - what the observability knobs feed

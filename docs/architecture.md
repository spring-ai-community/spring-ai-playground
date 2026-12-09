videos: start
title: Application
description: Spring AI Playground architecture - runtime layers, feature modules, data flows, and extension points across Tool Studio, MCP, RAG, and Agentic Chat.

# Application

Spring AI Playground is a **tool-first Spring Boot application** with several UI surfaces layered on top of a shared runtime. The primary packaged experience is a cross-platform desktop app; Docker and source execution are supported as alternative runtimes.

This page explains how the system is organized, how requests flow through it, and where to extend it. It is intended for contributors, integrators, and anyone evaluating how the product is built under the hood.

This page is the map; each of the other architecture documents drills into one layer of it:

- [AI Agent Tool Safety](safety-architecture.md) - the sandbox that contains locally-authored JS tools
- [Safe Tool Specification](safe-tool-specification.md) - the normative JSON document a tool is written as
- [MCP Server Safety](mcp-server-safety.md) - the risk model for external servers and the tools re-exposed from them
- [Human-in-the-Loop Approval](hitl-architecture.md) - the per-call approval gate in front of tool execution
- [Governance Controls](governance-controls.md) - every gate, who decides it and where its evidence lands, in one table
- [OWASP MCP Top 10](mcp-owasp-top-10.md) - how those controls map to the OWASP catalog
- [Agent Loop](agent-loop-architecture.md) - the round governance wrapped around Spring AI's tool-calling loop
- [Context Engineering](context-engineering-architecture.md) - what enters the model's context on each chat turn
- [AI Agent Observability](observability-architecture.md) - the trace pipeline behind the in-app dashboards
- [GenAI Monitoring Reference Architecture](genai-monitoring-architecture.md) - the same signals sent out under the OpenTelemetry standard names, with this app and the Grafana setup in the repository as a reference for monitoring any GenAI application
- [Shipyard Architecture](shipyard-architecture.md) - how what passed its gates leaves the app as a standalone MCP server bundle
- [AI Operations Architecture](ai-operations-architecture.md) - how an external AI operates the app over MCP, behind one approval gate

## Overview { #overview }

The whole product is one local desktop app built on the idea of **"no pass, no run"**: a tool is authored, tested in a sandbox against its own values, and only then published to the built-in MCP server where an agent can call it. **External MCP servers are reached two ways** - Agentic Chat and the MCP Inspector connect to them *directly*, and selected upstream tools are also *composed/proxied* onto the built-in server so they reach every consumer (Chat, Inspector, external `/mcp` clients) wrapped and governed. Agentic Chat composes tools with RAG grounding, served by a local model by default.

```mermaid
flowchart TB
    AUTH["Authored tools<br/>Tool Studio → Local Pass"] -->|"publish"| BUILTIN["Built-in MCP server<br/>/mcp · governed hub"]
    EXT["External MCP servers"] -->|"compose / proxy"| BUILTIN

    BUILTIN --> CHAT["Agentic Chat"]
    BUILTIN --> INSP["MCP Server - Inspector"]
    BUILTIN --> EXTC["External /mcp clients"]

    EXT -.->|"direct"| CHAT
    EXT -.->|"direct"| INSP
```

Solid arrows are the built-in server path (authored tools + proxied external tools); dotted arrows are direct external connections. The rest of this page expands that flow into runtime layers, feature modules, and data flows.

## Design Goals

**Spring AI Playground is a Safe Local Execution Layer for AI Agent Tools.** A tool a model can invoke is just code running on someone's machine - so the whole system is shaped to make that code declare what it touches *before* it touches anything. A tool is a structured spec; the spec runs in a Java-level sandbox on the author's own host; the sandbox earns the tool a Local Pass against the author's own test values; only then does the tool reach the built-in MCP server where any client (including the model) can call it. **No pass, no run** is the product, not a slogan. A tool from an external MCP server meets the same rule through its own gates (risk cap, poisoning scan, re-review on change); [Governance Controls](governance-controls.md) lists them all.

That framing drives every other choice on this page:

- **Tools are executable, not descriptive.** Tool definitions run in a sandbox and can be tested before they are published.
- **MCP is a first-class runtime boundary.** Built-in and external tools are consumed through the same Model Context Protocol surface.
- **RAG is inspectable.** Retrieved chunks are visible in Chat before the model uses them.
- **Chat composes capabilities.** Agentic Chat is where tools and grounded context are combined - not where they are invented.
- **Local-first defaults.** No external database or cloud services required to try the product end-to-end.

## Runtime Layers

The application is easiest to think about as five layers. Each layer has a well-defined responsibility and a narrow interface with the one above it.

![Runtime layer diagram - five stacked layers from Electron launcher down to external runtimes: the seven UI surfaces including Shipyard, the backend services including ShipyardService and the saip_* management tools, the Spring AI integration layer with the ChatClient chain, the built-in MCP server carrying your tools plus the management tools, the MCP client and the human-in-the-loop gate, and the external runtimes including the Docker engines Shipyard ships to](assets/images/architecture-layers.svg){ loading=lazy }

### Layer 1 - Desktop Launcher (Electron)

Located in `electron/`. Responsible for packaging, configuration, and process lifecycle - not for any AI behavior.

- `main.js` spawns the bundled Spring Boot JAR, polls for readiness, opens the main `BrowserWindow`, and terminates the JVM on quit.
- `launcher-config.js` holds YAML templates per provider (Ollama, OpenAI, OpenAI-compatible).
- `ollama-manager.js` drives the Ollama model manager window.
- `console-window.js` opens a shipped server's [console](shipyard-architecture.md#console) in a window of its own, one per server, each in its own session partition, and holds the rules both windows follow for navigation, external links and IPC.
- **Shell hardening** - the main window and every console window run with `sandbox: true`, `contextIsolation: true` and no Node integration. The main window's page may invoke three IPC channels only (`calendar:open-ics`, `config:open-section`, `stt:transcribe`), and a console window none. A navigation away from the app's own origin is stopped: `http`, `https`, `mailto` and AI app links (Add to AI) go to the operating system, anything else is dropped, and a link that asks for a new window gets a console window (for a `/ui/console/` link), the system browser, or nothing. The launcher creates a random shutdown token per start and passes it to the JVM, so only the launcher can stop it (see [MCP transport](safety-architecture.md#mcp-transport-filters)).
- **OS secure storage** - provider API keys and `${ENV}` secrets entered in the launcher are sealed with Electron `safeStorage` (Keychain on macOS, DPAPI on Windows, libsecret/kwallet on Linux) and written to an encrypted `secrets` store, never as plaintext when OS encryption is available.

The launcher is optional. Running the JAR directly or the Docker image skips this layer entirely.

### Layer 2 - UI Surfaces

Hand-written **Vaadin Flow** views under `src/main/java/org/springaicommunity/playground/webui/`. Not Hilla-generated. Each feature area has a root view (`@Route`, `@SpringComponent`, `@UIScope`) and smaller component views composed inside it.

| Package | Root view | Purpose |
|---|---|---|
| `webui/home` | `HomeView` | Landing page with product surfaces |
| `webui/tool` | `ToolStudioView` | JavaScript tool authoring and test runner |
| `webui/mcp` | `McpServerView`, `McpServerConnectionView`, `McpServerConfigView` | Sidebar (Built-in / Active / Inactive catalog), connection form, Inspector for built-in and external MCP servers |
| `webui/vectorstore` | `VectorStoreView` | Document upload, chunk inspection, search |
| `webui/chat` | `ChatView` | Agentic Chat with tools and RAG |
| `webui/shipyard` | `ShipyardView`, `ServerPageView`, `ShipFlowView` | Shipyard: the servers you shipped, the single-screen ship flow (tools, proxied tools, knowledge, Advanced), the run and targets dialogs, and the Connect section with per-client snippets |
| `webui/observability` | `ObservabilityView` | Fourteen dashboards (Overview · Tokens & Cost · AI Models · Tool Studio · MCP Servers · MCP Inspector · Vector Database · Agentic Chat · Safety · Host · Ollama · Web Application · Logs · Traces) + Trace Detail / Conversation Thread / Model Pricing Manager dialogs |
| `webui/common/sidebar` | `SidebarFilterBar`, `CategoryGroupDetails`, `SidebarItemLayout` | Shared widgets used by both the MCP Server sidebar and the Tool Studio tool list - search + Categories MultiSelect + Tags MultiSelect, collapsible per-category groups, status dot · name · pills row |

Streaming responses (chat, tool execution traces) are pushed to the browser over Vaadin's WebSocket push.

### Layer 3 - Backend Services

Per-feature services under `src/main/java/org/springaicommunity/playground/service/`, each owning its persistence and runtime concerns. (The observability backend is a separate top-level `observability/` package - its UI sits in Layer 2 and its pipeline is documented in [AI Agent Observability](observability-architecture.md).)

| Package | Key services | Owns |
|---|---|---|
| `service/chat` | `ChatService`, `ChatHistoryService`, `ChatTurnService`, `ChatToolResolver`, `ChatSessionService`, `ChatTurnRecorder`, `ProviderReadinessService`, `HeadlessChatService` (one turn without the screen, for `saip_chat_ask`) | Chat execution, history, tool/RAG composition; one turn end to end (`ChatTurnService` resolves the turn's tools through `ChatToolResolver`, then streams through `ChatService`), the per-tab chat session, and model-provider readiness |
| `service/tool` | `ToolSpecService`, `ToolCategoryCatalog`, `ChipListBinding`, `DefaultToolPresetCatalog`, `DefaultToolsPreference{Resolver,Service}`, `ToolActivationCalculator`, `McpToolDefinition` + `ToolManifest` envelope | Tool definitions, preset/preference resolution, draft/exposure state |
| `service/tool/runtime` | `JsToolExecutor`, `JsRuntimeGlobals`, `SafeHttpFetch`, `SafeFs`, `JsHelperException`, `JsDocumentHelpers` (`DocumentTextExtractor`, `PdfDocuments`, `Spreadsheets`, `DocxWriter`, `ImageFiles`, `ArchiveFiles`), `JsUtilityHelpers` (`JsTextHelpers`, `JsJsonHelpers`, `JsJwtHelpers`, `JsMathHelpers`, `JsFeedHelpers`), `HostHelperLimits`, `BoundedHostCall`, `BoundedRegexInput` | GraalVM sandbox, `fetch` SSRF guard, `safety.fs`, `safety.parser.*` (with `feed`), the file-backed helpers `safety.doc` / `safety.image` / `safety.archive` (same read and write gates as `safety.fs`), the pure-compute helpers `safety.text` / `safety.json` / `safety.jwt` / `safety.math` / `safety.crypto`, and the input, output and time bounds on host helper calls |
| `service/tool/policy` | `EffectivePolicyResolver`, `SandboxPostureCalculator` | Per-tool capability overrides + **sandbox** risk-level (L0-L5) calculation (distinct from the MCP connection/exposure risk in `service/mcp/risk`) |
| `service/agent` | `AgentLoopManager`, `AgentTurn`, `AgentLoopHarness`, `AgentRoundInterceptor` (`LoopGuard` / `HitlApproval` / `FileUpload` / `UserChoice` / `ImageReference`), `AgentTurnMessages` | The **agent loop** layer that wraps Spring AI's tool-calling loop: per-turn state, round bounds, and the chat-side interceptor chain (HITL approval, interactive upload/choice/image, loop guards), and image cards kept out of the model's context - see [Agent Loop](agent-loop-architecture.md) |
| `service/mcp` | `McpServerInfoService`, `McpServerHitlToolGate`, `McpServerInspectionService`, `McpConnectionSecrets` | Built-in MCP server metadata and the server-side human-in-the-loop elicitation gate - see [Human-in-the-Loop Approval](hitl-architecture.md); the Inspector's resource, prompt and tool-call operations as a service (shared with the `saip_mcp_*` inspection and call tools); which fields of a saved connection are secrets |
| `service/secret` | `SecretEncryptor`, `SecretValues` | One encryptor for every credential the app keeps on disk (OAuth tokens and clients, the built-in server's bearer token, literal secrets in saved MCP connections), and the rules that decide which header, environment variable or tool variable holds a secret. See [Encrypted secret storage](safety-architecture.md#encrypted-secret-storage) |
| `service/oauth` | `EncryptedFileOAuth2AuthorizedClientRepository`, `McpClientRegistrationRepository`, `McpOAuth2AuthorizationCodeRequestCustomizer`, `McpOAuthServerDiscovery`, `McpOAuthAutomaticRegistrationService`, `McpOAuthAutomaticClientStore` | OAuth 2.1 for external MCP connections - encrypted-at-rest token store, authorization server discovery, automatic client registration with its encrypted client store, authorization-code customizer |
| `service/mcp/catalog` | `McpCatalogService`, `McpCategoryService`, `McpTagSuggestionService` | 61-entry preset catalog (57 remote + 4 stdio per OS) - loaded from `default-mcp-specs.json` and `default-mcp-specs-stdio-{mac,linux,windows}.json`, plus the 15-row `default-mcp-categories.json` taxonomy (14 catalog-facing categories + `CUSTOM` reserved for user-added entries), plus dynamic tag suggestions for the Config form; each entry carries `trustSignals` + `docsAdequate` metadata consumed by the risk model |
| `service/mcp/client` | `McpClientService`, `Mcp*PropertiesService`, `QuestionAwareClientOps`, `QuestionAwareDeadline`, `UrlElicitationRequired`, `McpTracePropagation` | External MCP clients across STDIO / HTTP / SSE; a request timeout that pauses while the server's question is open and the retry after a required link ([Questions from a connected server](hitl-architecture.md#server-questions)); leaving an unreachable server's tools out of a turn ([Upstream outage](mcp-server-safety.md#upstream-outage)); the W3C trace context on outgoing calls |
| `service/mcp/registry` | `McpRegistryClient`, `McpRegistryConnectionPlanner`, `McpRegistryService`, `McpRegistryPickService` | Search of the official MCP Registry, the conversion of a registry entry (remote address, or npm / PyPI / OCI package) into a connection draft, and the added entries that wait under **Inactive MCP** (`mcp/registry-picks.json`) - see [MCP Registry Search](features/mcp-server/registry.md) |
| `service/mcp/connect` | `AddToAiService` | What the Add to AI popup needs to add the built-in server to an AI app: its address and, for a browser on the same computer that did not come through a proxy, its bearer token |
| `service/mcp/risk` | `McpServerRiskCalculator`, `McpToolPublishRiskCalculator`, `McpToolRiskComposer`, `McpToolPoisoningScanner`, `McpToolHashLedger`, `McpCompositionService`, `McpCompositionShadowingRules`, `McpExposedToolService`, `WrappedExternalToolCallback` | L0-L5 risk scoring for external servers/tools (transport · auth · trust · doc axes + floor rules), tool-description poisoning scan, fingerprint ledger for change detection, and tool **composition** that re-exposes upstream tools on the built-in server with alias / description / HITL overrides - see [MCP Server Safety](mcp-server-safety.md) |
| `service/util` | `SecretMasking`, `EnvVarResolver` | Resolve `${ENV_VAR}` placeholders against the OS env; sweep connection-error notifications + per-call logs to replace any resolved secret value with `***` |
| `service/vectorstore` | `VectorStoreService`, `OfflineEtlPipelineService`, `RagPipelineService`, `RagPipelineExecutor`, `KnowledgeIngestService`, `ConfiguredKnowledgeLoader` | Tika ingestion, chunking, embedding, search, staged retrieval; ingest by path (inside the ingest roots), URL or text for the management tools, and the documents and pipelines declared in configuration |
| `service/mcp/bundle` | `ShipyardService`, `BundleRegistryService`, `BundleContribution` (`ToolsContribution` / `ProxiedToolsContribution` / `KnowledgeContribution`), `BundleFreshnessService`, `DeployTargetService`, `DockerCliService` | Shipyard: validates a ship request, writes the bundle from the contributions (tools, proxied tools, a frozen knowledge snapshot), keeps the registry of shipped servers, builds and runs them on the `local` or a remote Docker target, probes health and reports **Out of date** when a source changed after shipping |
| `service/console`, `config/Console*` | `ConsoleAccessService`, `ConsoleIdentity`, `ConsoleAccessFilter`, `ConsoleAccessController`, `ConsoleLaunchController` | The [console](shipyard-architecture.md#console) of a shipped server: the one-time handoff code, the in-memory screen sessions, the token page and the lock in front of the screens, and the `/ui/console/<name>` link the app opens it with |
| `management`, `management/tools`, `service/audit` | `ManagementToolRegistrar` and `ManagementApprovalGate` in `management`; `ManagementAuditLog` in `service/audit`; in `management/tools`, one `*ManagementContribution` per area (`tools`, `mcp`, `mcp-register`, `mcp-call`, `expose`, `knowledge`, `shipyard`, `monitor`, `chat`), the guide contributions | The `saip_*` [management tools](features/mcp-server/management-tools.md) an external AI uses to operate the app over `/mcp`: registered only while a bearer token is required, each call passing the approval gate (read / write / destructive, asked through MCP elicitation) and the audit log the Safety dashboard shows |
| `service/home` | `ReleaseCheckService` | Latest-release check against GitHub Releases for the Home page |
| `service/identity` | `DeviceIdProvider`, `UserIdentityService`, `MdcIdentityFilter` (in `config`) | Stable per-device id - salted SHA-256 of the OS machine id, persisted to `identity/installation.json`; injected into MDC as `userId` / `sessionId` for log + trace correlation (see [Observability → Device-based identity](observability-architecture.md#device-identity)) |
| `observability` *(top-level)* | `ObservabilityCollector`, `ObservabilityRingBuffer`, `ObservabilityTimeSeries`, `ModelPricingService`, `AuditJournal`, `observability/source` (`SourceIdentity`, `OtlpCollector`) | Micrometer `ObservationHandler` pipeline + ring buffer / time series / JSON persistence that backs the Observability dashboards, the on-disk audit journal, and the per-source identity and OTLP settings for [external export](observability-architecture.md#external-export) - a sibling of `service/`, shown here because it is runtime backend. Full design: [AI Agent Observability](observability-architecture.md) |


Persistence is pluggable via `PersistenceServiceInterface` and coordinated by `SpringAiPlaygroundPersistenceManager` on startup / shutdown. The default writes JSON files under the user home directory.

### Layer 4 - Spring AI Integration

Thin adapter layer configured in `SpringAiPlaygroundApplication` and related Spring `@Configuration` classes.

- `ChatClient` is built once from the **`Advisor` beans injected as an array** (`chatClientBuilder.defaultAdvisors(Advisor[])`), minus the tool-calling advisors, ordered by each advisor's `getOrder()`. They are **`SessionMemoryAdvisor`** (placed at `DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER`, outside the tool-calling loop, so a turn is stored as the question and the final answer), **`SpringAiPlaygroundRagAdvisor`** (`ToolCallingAdvisor.DEFAULT_ORDER - 2`), **`AttachedDocumentRagAdvisor`** (`- 1`, so a selected RAG source augments before attachment context is layered on), **`SimpleLoggerAdvisor`** and **`StreamingChunkAdvisor`** (times the streamed chunks for the metrics). `ChatService` adds the tool-calling advisor per request: Spring AI's **`ToolCallingAdvisor`** (static tools) or **`ToolSearchToolCallingAdvisor`** (dynamic discovery), which own the tool-calling loop. Both RAG advisors sit between chat memory and the tool-calling advisor on purpose: after memory has merged history and stored the raw question, and ahead of the loop that re-invokes the rest of the chain once per tool round, so retrieval runs once per turn rather than once per round. Both tool-calling advisors are given `AgentLoopManager` as their `ToolCallingManager`, so every round runs through the [agent loop](agent-loop-architecture.md) - round bounds, the [human-in-the-loop approval gate](hitl-architecture.md), and the interactive interceptors - before any tool executes.
- Conversation memory is Spring AI session memory: a `SessionService` over an `InMemorySessionRepository`, reached through `ConversationMemory`. It keeps up to `history-max-messages` (2000 by default) per conversation and, once the limit is passed, drops the oldest whole turns (window compaction). On each request it hands the memory advisor an `EventFilter.lastN` window, so the model sees only the last `memory-max-messages` (10 by default) - see [Context Engineering](context-engineering-architecture.md).
- `VectorStore` defaults to `SimpleVectorStore` (in-memory). Swap via Spring profile or user configuration.
- `EmbeddingModel` is resolved from the active model profile (Ollama by default, OpenAI optional).
- **Built-in MCP Server** - wired through `spring-ai-starter-mcp-server` and exposes published Tool Studio tools over **Streamable HTTP at `/mcp`**. Runs in-process inside the JVM. While the server requires a bearer token, `ManagementToolRegistrar` adds the `saip_*` management tools, the `saip://guide/*` resources and the `saip://status/*` resources to the same server, so an external AI operates the app through the protocol it already speaks.
- **MCP Client** - wired through `spring-ai-starter-mcp-client` to connect out to external MCP servers.
- **AgentLoopManager** - the project's `ToolCallingManager` implementation that governs each round of the chat tool-calling loop. It wraps the Spring AI default manager and adds per-turn round bounds, repeat/decline guards, and an interceptor chain (HITL approval, interactive upload/image) - see [Agent Loop](agent-loop-architecture.md).

### Layer 5 - External Runtimes

Everything outside the JVM:

- **Model providers** - Ollama (local, default), OpenAI, OpenAI-compatible servers (llama.cpp, LM Studio, TabbyAPI, vLLM).
- **Vector databases** (optional) - pgvector, Weaviate, Qdrant, Milvus, and any other Spring AI `VectorStore`. These are opt-in: add the corresponding starter dependency, rebuild, and configure the bean. The default `SimpleVectorStore` is in-process and lives in Layer 4.
- **External MCP servers** - connect through STDIO (spawned process), Streamable HTTP, or legacy SSE.
- **Document readers** - Apache Tika handles PDF, DOCX, HTML, and others. The readers never hand a file to `ffmpeg`, `exiftool` or `sox`. The only external program Tika may run is Tesseract, for OCR during RAG ingestion and chat attachments (`TikaTextDocumentReader`) when it is installed; the tool helpers exclude OCR.
- **Docker engines** - the `local` engine this machine's CLI uses and any remote Shipyard target (a Docker context or `DOCKER_HOST`). Shipyard builds one `saip-mcp/<name>:<version>` image per shipped server there and runs the container, which serves its tools and knowledge without the playground.

## Feature Modules

```mermaid
flowchart LR
    TS[Tool Studio]
    MCPV[MCP Server]
    BUILTIN[Built-in MCP Server]
    EXT[External MCP Servers]
    VDB[Vector Database]
    CHAT[Agentic Chat]
    HITL["Human-in-the-Loop<br/>approval gate"]
    OBS[Observability]
    SHIP[Shipyard]
    DOCK["Shipped MCP servers<br/>Docker, no playground"]
    MGMT["Management tools<br/>external AI over /mcp"]

    TS -- "publishes tools" --> BUILTIN
    MCPV -. "inspects · tests" .-> BUILTIN
    MCPV -. "registers · tests" .-> EXT
    BUILTIN -- "exposes tools" --> CHAT
    EXT -- "exposes tools" --> CHAT
    VDB -- "retrieves grounded context" --> CHAT
    CHAT -- "gates each call" --> HITL
    BUILTIN -- "gates external callers" --> HITL
    CHAT -. "spans" .-> OBS
    BUILTIN -. "spans" .-> OBS
    EXT -. "spans" .-> OBS
    VDB -. "spans" .-> OBS
    HITL -. "spans" .-> OBS
    TS -- "Local Pass tools" --> SHIP
    MCPV -- "proxied tools" --> SHIP
    VDB -- "RAG knowledge" --> SHIP
    SHIP -- "builds · runs" --> DOCK
    BUILTIN -- "offers saip_* tools" --> MGMT
    MGMT -- "same services" --> TS
    MGMT -- "same services" --> MCPV
    MGMT -- "same services" --> VDB
    MGMT -- "same services" --> SHIP
    MGMT -- "asks before destructive steps" --> HITL
    MGMT -. "audit trail" .-> OBS
```

The main surfaces are **connected parts of one workflow**, not isolated demos:

- **Tool Studio** creates and publishes tools into the **Built-in MCP Server**.
- **MCP Server** is the validation boundary - register, inspect, and test external MCP connections before trusting them; the Built-in MCP Server is included there by default.
- **Vector Database** prepares indexed knowledge for retrieval.
- **Agentic Chat** composes tools (from the Built-in MCP Server or External MCP Servers) and retrieved documents into one conversational runtime.
- **Human-in-the-Loop** is a cross-cutting runtime gate - a tool flagged for approval pauses before it runs, asking the user in Chat (dialog) or the calling client (MCP elicitation). See [Human-in-the-Loop Approval](hitl-architecture.md).
- **Shipyard** is the exit: what passed its gates in Tool Studio, the Composed Tools drawer and the Vector Database leaves the app as a standalone MCP server bundle that runs in Docker, carrying its approval gates with it. See [Shipyard Architecture](shipyard-architecture.md).
- **Management tools** put an external AI at the controls: the built-in MCP server offers `saip_*` tools that call the same services the screens call, so an AI authors, registers, indexes and ships with your approval at each destructive step and every call on the audit trail. See [AI Operations Architecture](ai-operations-architecture.md).
- **Observability** is the read-only visibility layer - every other surface emits `gen_ai.*` / `spring.ai.tool` / `db.vector.client.operation` spans into the `ObservabilityCollector`, which assembles per-turn `TraceRecord`s and exposes them through fourteen dashboards. See [AI Agent Observability](observability-architecture.md) for the pipeline.

## Key Data Flows

### Flow 1 - Tool authoring and publication

A tool defined in Tool Studio is a `FunctionToolCallback` whose executor delegates to the GraalVM JavaScript sandbox. Publishing registers the callback with the built-in `McpSyncServer` so external MCP clients (Claude Desktop, Claude Code, etc.) can call it.

```mermaid
flowchart TB
    UI["Tool Studio view<br/>code · params · vars"]
    SVC["ToolSpecService<br/>update"]
    CB["FunctionToolCallback"]
    EXE["JsToolExecutor<br/>sandbox run"]
    POLY["GraalVM context<br/>allowlist · limits"]
    MCPSRV["addTool<br/>(McpSyncServer)"]
    MCPEP["Built-in /mcp<br/>Streamable HTTP"]

    UI --> SVC
    SVC --> CB
    CB -. "test run" .-> EXE
    EXE --> POLY
    SVC -- "publish" --> MCPSRV
    MCPSRV --> MCPEP
```

Sandbox policy is configurable under `spring.ai.playground.tool-studio.js-sandbox`. The defaults are deny-first: raw network I/O, file I/O, native access, and thread creation are all blocked at the Java level. A `deny-classes` list (System, Runtime, Process, Class, reflect, invoke, Thread, ClassLoader, ServiceLoader, spi, and the classes inside the allowed packages that do more than compute) is evaluated before any allow-class match, so deny always wins, and a test fails when a JDK class inside the allowed packages has not been reviewed. The allow-classes are limited to pure-compute packages (`java.lang/math/time/util/text.*`). Tools talk to the outside world through built-in helpers - `fetch` (four-layer SSRF guard, `strict` egress), `safety.fs` (rooted at `tool-studio.fs.base-path`), `safety.parser.{html,yaml,csv,xml,feed}`, and the document, image and archive helpers `safety.doc` / `safety.image` / `safety.archive`, which read and write through the same `safety.fs` roots and only when the tool has `fileRead` / `fileWrite`; `safety.text`, `safety.json`, `safety.jwt`, `safety.math` and `safety.crypto` compute in memory - and a tool that genuinely needs more opens specific capabilities through per-tool overrides on its `SandboxOverrides` block (`addAllowClasses`, `hostsAllow`, `networkMode`, `fileRead`/`fileWrite`, `fsBasePath`), which raise its visible risk level (L0-L5) computed by `SandboxPostureCalculator`. See [Tool Studio → Sandbox & Capabilities](features/tool-studio/index.md#sandbox-capabilities) for the full override shape, egress mode behavior, and risk-level rules.

Publishing has two states. A new or unverified tool is a **Draft** - it lives in Tool Studio and is **not** registered with the built-in MCP server. A Local Pass (a successful test run with the declared test values) flips the `McpToolDefinition` exposure flag and `ToolActivationCalculator` registers the callback with `McpSyncServer`. A built-in tool counts as Local-Passed when the environment variables it declares are set. Which built-in tools the server exposes on boot is decided by `DefaultToolPresetCatalog` + `DefaultToolsPreferenceResolver`, configured at setup (the launcher's Default MCP Tools card or a CLI override). Tool Studio's Built-in MCP Server Native Tools drawer then changes the exposure tool by tool, among the Local-Passed tools.

### Flow 2 - External MCP server connection

`McpClientService` is transport-agnostic. A dedicated `Mcp*PropertiesService` knows how to build a transport from the connection JSON for each `McpTransportType`.

```mermaid
flowchart TB
    CATALOG["Preset catalog<br/>61 entries"]
    REGISTRY["MCP Registry search<br/>entry → connection draft"]
    FORM["Connection view<br/>transport + JSON"]
    OAUTH["OAuth 2.1<br/>discovery · automatic client registration · Authorize"]
    START["McpClientService<br/>start client"]
    MAP{{"Transport type"}}
    STDIO["STDIO<br/>spawn process"]
    HTTP["Streamable HTTP<br/>transport"]
    SSE["SSE<br/>transport"]
    INIT["McpClient<br/>initialize handshake"]
    REG["Connected clients<br/>serverInfo → ops"]
    INSP["Inspector view<br/>list · test tools"]
    RISK["Risk calculator<br/>live risk chip"]

    CATALOG --> FORM
    REGISTRY --> FORM
    FORM -.->|live preview| RISK
    FORM --> START
    FORM -.->|OAuth server| OAUTH
    OAUTH -.->|encrypted client + tokens| START
    START --> MAP
    MAP --> STDIO & HTTP & SSE
    STDIO & HTTP & SSE --> INIT
    INIT --> REG
    REG --> INSP
```

The form is filled by hand, from a catalog entry, or from an entry found in the official MCP Registry (`McpRegistryService`, `McpRegistryConnectionPlanner`); a registry entry waits under **Inactive MCP** (`McpRegistryPickService`), and nothing connects until the person clicks **Save & Connect**. For an OAuth server with a blank Client ID, `McpOAuthServerDiscovery` finds the authorization server and `McpOAuthAutomaticRegistrationService` registers the playground there (RFC 7591); the client it receives (`McpOAuthAutomaticClientStore`) and the tokens from **Authorize** are kept encrypted (see [Encrypted secret storage](safety-architecture.md#encrypted-secret-storage)).

Once registered, the same connection becomes available as a tool source in Agentic Chat. While the form is open, `McpServerRiskCalculator` scores the in-progress connection and renders a live **risk chip** beside the transport selector (see [MCP Server Safety](mcp-server-safety.md)).

### Flow 2b - Exposing external tools (composition)

Beyond inspecting a connection, the operator can **re-expose** selected upstream tools on the built-in MCP server through the Composed Tools drawer. `McpCompositionService` persists the selection (exposed alias, description override, per-tool HITL, max-risk cap); on enable, `McpCompositionShadowingRules` validates the set (alias collisions, cross-server references), `McpToolRiskComposer` combines server + tool risk (lowered one band when HITL is set), and `McpExposedToolService` wraps each chosen tool in a `WrappedExternalToolCallback` registered with `McpSyncServer` - so it joins the Tool Studio tools published at `/mcp`. When an upstream stops answering, its tools are left out of the next chat turn and the tools already published stay published; see [Upstream outage](mcp-server-safety.md#upstream-outage).

```mermaid
flowchart LR
    DRAWER["Composed Tools drawer<br/>select · alias · HITL · cap"]
    SVC["Composition service<br/>persist selection"]
    RULES{"Shadowing rules<br/>R1 · R2 · R3"}
    WRAP["Wrapped tool<br/>alias + risk MDC"]
    BUILTIN["Built-in /mcp<br/>(McpSyncServer)"]

    DRAWER --> SVC --> RULES
    RULES -->|ok| WRAP --> BUILTIN
    RULES -->|violation| SVC
```

### Flow 3 - Document ingestion (offline ETL)

Ingestion follows Spring AI's ETL pipeline: `DocumentReader` extract, `DocumentTransformer` transform, `DocumentWriter` load.

```mermaid
flowchart LR
    UP["Upload<br/>PDF · DOCX · MD · HTML · JSON · TXT"]
    READ["DocumentReader<br/>7 readers · picked by extension"]
    SPLIT["TokenTextSplitter<br/>chunk 800 · min 350"]
    ENRICH["Metadata enrichers<br/>Keyword · Summary · optional LLM"]
    TAG["Tag with docInfoId"]
    EMBED["Embedding model"]
    STORE["Vector store<br/>add"]
    DI["Document info<br/>metadata · lazy"]

    UP --> READ --> SPLIT --> ENRICH --> TAG --> EMBED --> STORE
    STORE --> DI
```

Chunking is a separate user step from embedding, so chunks are reviewable before anything is written. Manual searches from the Vector Database bar go through `VectorStoreService.search(query, filterExpression)` with similarity threshold `0.35` and top-K `4` by default; retrieval inside a RAG pipeline uses that pipeline's own values instead. The `docInfoId` metadata is what scopes retrieval to specific documents. See [Offline: Indexing](features/rag/offline-etl.md).

### Flow 4 - Chat advisor chain (memory + RAG)

Every chat request passes through the `ChatClient` advisor chain before it reaches the model. The chain is assembled from the `Advisor` beans injected as an array (`defaultAdvisors(Advisor[])`) and ordered by each advisor's `getOrder()` - **SessionMemoryAdvisor**, **SpringAiPlaygroundRagAdvisor**, **AttachedDocumentRagAdvisor** - and `ChatService` adds Spring AI's **ToolCallingAdvisor** or **ToolSearchToolCallingAdvisor** per request (they own the tool-calling loop and delegate each round to `AgentLoopManager` - the [agent loop](agent-loop-architecture.md) and [human-in-the-loop gate](hitl-architecture.md); see Flow 5).

```mermaid
sequenceDiagram
    autonumber
    participant CS as ChatService
    participant CCL as ChatClient
    participant MEM as Memory advisor
    participant CMEM as SessionService<br/>(LLM window, last 10)
    participant RAG as RAG advisor (ours)
    participant EX as RagPipelineExecutor
    participant VS as VectorStore
    participant LOG as SimpleLoggerAdvisor
    participant MODEL as ChatModel

    CS->>CCL: prompt().user(..).advisors(conversationId, ragSourceId)
    CCL->>MEM: before(request)
    MEM->>CMEM: read prior messages
    CMEM-->>MEM: last-N window
    MEM-->>CCL: request + attached history
    alt RAG source selected
        CCL->>RAG: before(request)
        RAG->>EX: executeForChat(pipeline, query, history)
        EX->>EX: pre-retrieval transformers (LLM, if enabled)
        EX->>VS: similarity search (pipeline top-K / threshold)
        VS-->>EX: candidate documents
        EX->>EX: join · post-process · augment
        EX-->>RAG: final prompt + DOCUMENT_CONTEXT
        RAG-->>CCL: request with augmented user message
    end
    CCL->>LOG: before(request)
    LOG-->>CCL: (logged)
    CCL->>MODEL: send prompt
```

RAG only runs when a RAG source is selected for the conversation - otherwise `SpringAiPlaygroundRagAdvisor` short-circuits and the chain moves on. A source is either a saved pipeline or a single document, and a document is handled by synthesizing a retrieval-only pipeline, so both take the same executor path that [Pipeline Studio](features/rag/pipeline-studio.md) tests against. The executor stops after the augmenter rather than calling a model itself, so the answer still streams from the chat model. Retrieved documents are carried in the request's `DOCUMENT_CONTEXT` so the UI can render them alongside the final answer, and stage events surface in the chat RAG panel.

### Flow 4b - Attached documents (size-tiered ingest)

Files dropped on the chat prompt take a separate path from the RAG source selector. `ChatDocumentIntakeService` parses the file with `TikaTextDocumentReader`, counts tokens, and grades it: small files (up to 4,000 tokens) keep their raw text and skip indexing entirely; larger files run the same splitter and embedding as Flow 3, with chunks stamped `level: 1`, plus a map-reduce document overview built by `HierarchicalSummaryTransformer`. At ask time `AttachedDocumentRagAdvisor` (ordered after the Flow 4 advisors, so memory and any selected RAG source see the original user words) always injects small-file text and document overviews, and, when a medium or large attachment is present, runs one `docInfoId`-scoped excerpt search with similarity threshold 0. What was searched and retrieved prints in the chat RAG panel.

```mermaid
flowchart LR
    subgraph Attach [On attach]
        FILE["File on prompt"] --> TIKA["TikaTextDocumentReader<br/>+ token count"]
        TIKA -->|"up to 4k tokens"| RAW["Raw text on record<br/>no vectors"]
        TIKA -->|"larger"| ETL["Flow 3 splitter + embed<br/>level 1 chunks, hidden registry entry"]
        ETL --> OV["HierarchicalSummaryTransformer<br/>map-reduce overview"]
    end
    subgraph Ask [Per turn]
        Q["Question"] --> LOOKUP["Overviews + small text<br/>record lookup"]
        Q --> SEARCH["One similarity search<br/>docInfoId filter, threshold 0"]
        LOOKUP --> CTX["Assembled context<br/>+ original question"]
        SEARCH --> CTX
    end
    RAW -.-> LOOKUP
    OV -.-> LOOKUP
    ETL -.-> SEARCH
```

Attachments carry a `chatOrigin` flag on their registry entry, so they stay conversation-scoped: hidden from the Documents listing and the RAG source selector, excluded from the retrieval of any pipeline whose search scope is left blank, and deleted together with the conversation. The chip's register action clears the flag, moving the document to an independent knowledge-base lifecycle that survives conversation deletion. Per-conversation attachment records (`chat/attachments/<conversationId>.json`) persist chip state, tier, overview, and promotion, so a restart restores both lifecycles. See [Chat Attachments](features/rag/chat-attachments.md).

### Flow 5 - Chat with MCP tools

Tool callbacks come from MCP clients, not from code you compile in. When a user picks one or more MCP servers in Chat, `McpClientService` hands back a `ToolCallbackProvider` for each live connection (built-in or external). The model sees their tools as ordinary function tools; `AgentLoopManager` intercepts every call so the UI can show it.

```mermaid
sequenceDiagram
    autonumber
    participant CCV as Chat view
    participant CTS as ChatTurnService
    participant CTR as ChatToolResolver
    participant MCS as MCP client
    participant PROV as Sync · Async<br/>ToolCallbackProvider
    participant CCL as ChatClient
    participant MODEL as ChatModel
    participant TCM as AgentLoopManager
    participant CB as Sync · Async<br/>McpToolCallback
    participant MCP as MCP Server<br/>(built-in · STDIO · HTTP · SSE)
    participant UI as UI stream

    CCV->>CTS: send(turn request)
    CTS->>CTR: resolve(tool preferences)
    CTR->>MCS: buildToolCallbackProviders(selected servers)
    MCS-->>CTR: ToolCallbackProvider per server
    CTR->>PROV: getToolCallbacks()
    PROV-->>CTR: ToolCallback list
    CTR-->>CTS: ToolCallback list
    CTS->>CCL: .toolCallbacks(callbacks) + toolContext(MCP_PROCESS_MESSAGE_CONSUMER) via ChatService
    CCL->>MODEL: prompt with tool definitions
    MODEL-->>CCL: assistant message with tool_calls
    CCL->>TCM: executeToolCalls(prompt, response)
    TCM-->>UI: push user / tool-call events
    TCM->>CB: invoke callback
    CB->>MCP: callTool(name, args) over transport
    opt server asks a question or needs a link
        MCP-->>CCV: elicitation (form or URL) shown as a dialog
        CCV-->>MCP: the person's answer
    end
    MCP-->>CB: CallToolResult
    CB-->>TCM: tool response message
    TCM-->>UI: push tool-result event
    TCM-->>CCL: conversation with tool output appended
    CCL->>MODEL: follow-up request
    MODEL-->>CCL: final assistant text
```

The same path handles the Built-in MCP Server (loopback Streamable HTTP at `/mcp`) and external servers (STDIO, Streamable HTTP, SSE) - only the transport differs. While the call is out, a connected server may ask the person a question; the call's timeout does not run while that question is open. See [Questions from a connected server](hitl-architecture.md#server-questions).

### Flow 6 - Agentic Chat

Agentic Chat is the compose step: it drives Flow 4 and Flow 5 in one streaming request, letting the model decide how many tool-call rounds to run before it produces the final answer.

```mermaid
sequenceDiagram
    autonumber
    participant U as User
    participant CCV as Chat view
    participant CTS as ChatTurnService
    participant CS as ChatService
    participant CCL as ChatClient
    participant ADV as Advisor chain<br/>(Flow 4)
    participant VSS as VectorStoreService
    participant MODEL as ChatModel
    participant TCM as AgentLoopManager<br/>(Flow 5)
    participant MCP as MCP Server(s)
    participant UI as UI stream

    U->>CCV: prompt + RAG source + selected MCP servers
    CCV->>CTS: send(prompt, RAG source, tool preferences)
    CTS->>CS: stream(prompt, ragSourceId, toolCallbacks, consumers)
    CS->>CCL: prompt().user(..).toolCallbacks(..).advisors(..)
    CCL->>ADV: before(request)
    ADV->>VSS: RAG pipeline / attachment search (if a source or attachment is present)
    VSS-->>ADV: grounded documents
    ADV-->>CCL: request with memory + documents
    loop until model stops calling tools
        CCL->>MODEL: streaming request (tools attached)
        MODEL-->>UI: thinking · partial text
        MODEL-->>CCL: tool_calls (if any)
        CCL->>TCM: executeToolCalls()
        TCM->>MCP: callTool over transport
        MCP-->>TCM: CallToolResult
        TCM-->>UI: tool call · result events
        TCM-->>CCL: conversation with tool output
    end
    MODEL-->>UI: final answer stream
    UI-->>CCV: render (retrieved docs · tool calls · results · thinking · answer)
```

Retrieved documents, every tool call, every tool result, and any reasoning trace are all surfaced in the UI - the agent's path from question to answer is explicit rather than hidden.

### Flow 7 - Shipping a standalone server

1. **Shipyard** (or **Ship MCP Server** from Tool Studio, MCP Server or Pipeline Studio) opens the ship flow with the tested Tool Studio tools, the proxied tools of the Composed Tools drawer and the RAG pipelines and documents as choices; `KnowledgeSuggestService` proposes one `search_` tool per source.
2. `ShipyardService` validates the request (name, tools, knowledge, port, the models the bundle needs) and asks each `BundleContribution` for its part: `ToolsContribution` freezes the tool specs, `ProxiedToolsContribution` the upstream connections and aliases, `KnowledgeContribution` the pipeline as configured with the chunks and vectors of its documents.
3. `BundleExportService` writes `saip-bundle.json`, the `Dockerfile`, `compose.yaml`, a README and `server.json` under `<home>/mcp/bundles/<name>/`; `BundleRegistryService` records the server.
4. **Run** builds `saip-mcp/<name>:<version>` on the chosen Docker target and starts the container; `BundleHealthProbe` reports `STARTING` until the server answers, then `RUNNING`. The container boots fail-closed from the manifest and keeps each tool's approval flag, so a HITL tool asks the client that calls it there too.
5. `BundleFreshnessService` compares the bundle with the live sources afterwards and marks the server **Out of date** when a tool, an upstream or a document changed, until it is shipped again.
6. **Open console** goes through `/ui/console/<name>`: the app asks the running server for a one-time code with its bearer token and sends the browser to the server's own screens, signed in, without handing over the token. See [The console](shipyard-architecture.md#console).

The same flow runs from configuration (`spring.ai.playground.shipyard.servers`, written by `ConfiguredBundleExporter` at startup) and from an AI over `saip_shipyard_validate`, `saip_shipyard_ship` and `saip_shipyard_run`; the run step asks for approval with the exact `docker compose` command. The [Shipyard Architecture](shipyard-architecture.md) page covers the bundle contract, the contributions and the container in full.

### Flow 8 - An external AI operates the app

1. The built-in server requires a bearer token, so `ManagementToolRegistrar` registers the `saip_*` tools of the enabled categories, the `saip://guide/*` resources and the prompts next to the published tools.
2. An external client (ChatGPT, Claude Code, Cursor, any client with elicitation) reads a guide, then calls the tools; each call passes `ManagementApprovalGate`, which names the caller, checks the tool's approval level against `spring.ai.playground.management.approval`, and for a destructive step issues an MCP elicitation to the client with what will change. No answer within the approval wait, a decline, or a client that cannot ask ends the call refused.
3. The handler calls the same service a screen would (`ToolSpecService`, `McpExposureService`, `KnowledgeIngestService`, `ShipyardService`, `HeadlessChatService`), so the result appears on the screens exactly as if a person had done it.
4. `ManagementAuditLog` records the call with its level, outcome and client; **Observability -> Safety** lists it under **Management tool calls**, destructive ones also under **Recent risk events**, and `saip_monitor_*` returns the same rows to the AI.

The [AI Operations Architecture](ai-operations-architecture.md) page covers the registration conditions, the gate's full decision sequence, every contribution and the guides the app serves to the AI.

## Safe Tool Spec

The **Safe Tool Specification** is the on-disk contract that makes the "Safe Local Execution Layer" claim concrete. Every tool - bundled in the playground's catalog (`src/main/resources/tool/default-tool-specs*.json`) or authored in Tool Studio (saved under `~/spring-ai-playground/tool/save/`) - serializes into one JSON document with three coupled concerns: identity the model sees, code the runtime executes, and safety posture the sandbox will enforce. The name distinguishes it from generic tool specs (MCP's `tools/list` schema, OpenAI function calling) that describe an interface but say nothing about *what is safe to let an agent run.*

The spec maps directly onto the four parts of the product positioning:

- **Safe** - the spec carries a `sandboxOverrides` block (author intent) that `EffectivePolicyResolver` enforces on every call and `SandboxPostureCalculator` scores as the Risk Level. No tool reaches the MCP server until the spec earns its Local Pass.
- **Local** - specs persist to the author's own host (`~/spring-ai-playground/tool/save/`); the bundled catalog ships the same JSON shape pre-filled. Nothing about a spec leaves the machine unless an MCP client over the loopback asks for it.
- **Execution Layer** - the spec carries the JS action body and the input shape the runtime invokes. `draft: true` means the spec has not yet earned a Local Pass and is not exposed; flipping that flag is what publishes the tool.
- **for AI Agent Tools** - `name`, `description`, and `params` are *model-visible* (they drive tool selection and argument typing through MCP); `staticVariables` is server-side config the model never sees, sourced from `${ENV_VAR}` placeholders.

### Author intent → enforced posture

A safe tool spec carries two safety-related blocks that look similar but serve opposite directions:

- **`sandboxOverrides`** - what the *author* declared they need (broader network mode, FS access, additional class-allowlist entries). This is the editable surface in Tool Studio's Sandbox & Capabilities pane. Missing or null fields mean "baseline" - no override.
- **`toolSafety`** - a descriptive snapshot of the resolved posture, shipped with every bundled catalog spec and kept equal to its `sandboxOverrides` by a build test. The runtime does not read it: `EffectivePolicyResolver` builds the enforced `EffectivePolicy` from `sandboxOverrides` plus the baseline on every call, and `SandboxPostureCalculator` computes the Risk Level badge (L0-L5) the UI shows from the same `sandboxOverrides`.

The split keeps the editable intent apart from the posture it resolves to. Because the runtime always resolves from `sandboxOverrides`, the intent and the enforced posture cannot drift, and verifying a foreign spec means re-running the resolver rather than trusting its `toolSafety` block.

For the full document grammar - every field, JSON Schema, resolution algorithm, network mode behavioral table, Risk Level computation, versioning policy, validation error model, and canonical examples - see [**Safe Tool Specification 1.0**](safe-tool-specification.md). For the resolver internals and threat-to-layer mapping, see [AI Agent Tool Safety](safety-architecture.md). For the Tool Studio UI form that writes this JSON, see [Tool Studio → Sandbox & Capabilities](features/tool-studio/index.md#sandbox-capabilities).

## Sandbox Safety

Tool Studio is the only part of the system that runs user-authored code. The implementation models safety as three independent layers - an always-on Java-level sandbox, a per-tool override surface with a visible risk badge, and a transport-level security layer in front of the MCP endpoint.

For the system-level reference (three-layer diagram, policy resolution, per-execution enforcement, threat-to-layer mapping, known limitations, and where the human-in-the-loop gate fits), see → [**AI Agent Tool Safety Architecture**](safety-architecture.md).

For the user-facing surface (override fields, Risk Level rules, SSRF four-layer steps), see → [Tool Studio → Safety](features/tool-studio/index.md#safety) and [Tool Studio → Sandbox & Capabilities](features/tool-studio/index.md#sandbox-capabilities).

## Configuration and Profiles

| Location | Purpose |
|---|---|
| `src/main/resources/application.yaml` | Base defaults, profile declarations |
| `src/main/resources/tool/default-tool-specs*.json` | Built-in tools shipped with the app (split by bundle: `default-tool-specs.json`, `-builtin.json`, `-builtin-helpers.json`, `-builtin-fs.json`, `-network.json`, `-kr.json`) |
| `electron/resources/default-application.yaml` | Desktop launcher's default config template |
| `electron/launcher-config.js` | Provider starter templates (Ollama, OpenAI, OpenAI-compatible) |

Runtime selection happens through Spring profiles (`ollama`, `openai`) combined with user configuration written by the launcher. The same JAR can target any supported provider - no rebuild required.

## Persistence

`SpringAiPlaygroundPersistenceManager` hooks into Spring's lifecycle and delegates to per-feature persistence services:

- `ChatHistoryPersistenceService` - conversation metadata and messages
- `ToolSpecPersistenceService` - authored tools
- `VectorStoreDocumentPersistenceService` - uploaded documents and metadata
- `McpServerInfoPersistenceService` - saved external MCP connections

State is serialized as JSON under the user home directory. The default `SimpleVectorStore` is in-memory at runtime, but it is dumped to `vectorstore/simpleVectorStore/` after each change (debounced) and reloaded at startup, so vectors survive a restart without re-embedding. Swapping in a durable vector store (pgvector, Weaviate) replaces that dump.

## Extensibility Points

| Extension | Where |
|---|---|
| New model provider | Spring profile + `application.yaml` + launcher template |
| New vector store | Standard Spring AI `VectorStore` bean override |
| New MCP transport | Add an `McpClientPropertiesService<T>` implementation and register it against `McpTransportType` |
| New tool | Tool Studio (runtime, no rebuild) or a Spring bean exposing a `ToolCallback` |
| Custom advisor | Register an additional `Advisor` bean; picked up by `ChatClient` builder |
| Custom persistence | Implement `PersistenceServiceInterface` |
| New Shipyard target | **Targets** in the Shipyard header, or `spring.ai.playground.shipyard.targets` with a Docker context or `DOCKER_HOST` |
| New management tool | A `ManagementToolContribution` bean in `management/tools`; `ManagementToolRegistrar` registers its tools under one of the categories, behind the approval gate and the audit log |

## Why This Shape

The five-layer model is deliberate. Each capability has a dedicated runtime area, but the user-facing flows **compose** those capabilities rather than hiding them behind a single opaque screen. That is what makes the app useful as a validation environment: every boundary - sandbox, MCP transport, retrieval, tool execution - is visible and testable in isolation before it is combined in Chat.

## Further Reading

- [Overview](index.md) - product positioning, quick start path, and documentation map
- [Getting Started](getting-started/index.md) - install, configure, and run the app
- [Features](features/index.md) - what each product area does and how to use it
- [Shipyard Architecture](shipyard-architecture.md) - the bundle contract, the contributions and the fail-closed container behind Flow 7
- [AI Operations Architecture](ai-operations-architecture.md) - the registration, the gate and the audit trail behind Flow 8
- [Tutorials](tutorials/index.md) - end-to-end walkthroughs that exercise these flows, Tutorials 18 to 22 with an AI at the controls

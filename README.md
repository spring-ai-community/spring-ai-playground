# Spring AI Playground

**Safe Local Execution Layer for AI Agent Tools**

A desktop app that runs on your machine. Connect your AI once over MCP: it builds tools here and reaches other MCP servers through the app's proxy. Every tool is checked before it runs, every call is recorded, and anything that goes live, deletes or changes what is exposed waits for your approval by default.

> **No pass, no run.**

- **Build** - your AI or you write a tool; it is test-run, and only a passing tool goes live.
- **Use** - external MCP servers are proxied through the app: scored, scanned and fingerprinted; a changed tool is withheld until you accept it.
- **Ship** - what passed becomes a standalone MCP server you can run on local or remote Docker.
- **Watch** - every call shows up in the dashboards, what your AI changes lands in one audit trail, and the signals can go on to Grafana.
- **Control** - set a bearer token and your AI can do nearly all of this over MCP, while you approve each publish, delete and exposure change by default.

**AI operates, people govern.** See [Governance Controls](https://spring-ai-community.github.io/spring-ai-playground/governance-controls/) for every gate in one table.

<p align="center">
  <img src="docs/assets/images/integration-architecture.svg" width="860" alt="Spring AI Playground architecture - tools you build, default tools and tools proxied from external MCP servers pass one safety gate, where you approve; then they reach your AI clients over /mcp, Agentic Chat, or your own MCP servers that Shipyard runs in Docker; calls and changes are recorded and can go to your monitoring over OTLP; local-first models and your documents sit below"/>
  <br/>
  <sub>Read it top to bottom: tools come in, pass the safety gate, and only then reach your AI, your chat or a server you ship.</sub>
</p>

You do not need to know Java or Spring. If you can install a desktop app and write a small JavaScript function, you can build tools here and use them from Claude Desktop, Claude Code, Cursor and other MCP clients.

> **Security scope.** The in-process sandbox is defense-in-depth for the local build-and-vet loop. It is not adversarial-grade isolation and not a gateway. To run tool code you do not trust, nest it in container or microVM isolation. See [Isolation tiers](https://spring-ai-community.github.io/spring-ai-playground/safety-architecture/#isolation-tiers).

<p align="center">
  <b>Spring AI Playground - Demo</b><br/>
  ChatGPT ships and runs an MCP server for you · every risky step waits for your approval
</p>

<p align="center">
  <a href="https://youtu.be/uz2kNthufyQ">
    <img src="docs/assets/images/spring-ai-playground-ep9-poster.png" width="800" alt="Spring AI Playground demo - ChatGPT writes and publishes a tool, ships a new version of a knowledge MCP server, and every destructive step pauses at an approval card for a person"/>
  </a>
  <br/>
  <sub>▶ <a href="https://youtu.be/uz2kNthufyQ">Watch: An AI Ships and Runs an MCP Server (2.5 minutes)</a> · <a href="https://youtu.be/9t9DELt2bRM">It Asks Before It Deletes (1 minute)</a> · <a href="https://youtu.be/dR6XRs2-nEY">30-second trailer</a> · <a href="https://www.youtube.com/playlist?list=PLfizCrbCZK9k">full demo series (YouTube playlist)</a> · more on the <a href="https://spring-ai-community.github.io/spring-ai-playground/">docs site</a></sub>
</p>

## Quick Start

The fastest path is the desktop app distributed through GitHub Releases.

Spring AI Playground is a standalone desktop app, so you can install it and start building MCP tools without setting up a Java project, Docker environment, or source build first.

### 1. Download the Desktop App

[![Download Spring AI Playground](https://img.shields.io/badge/Download-for%20your%20platform-4051B5?style=for-the-badge&logo=download&logoColor=white)](https://spring-ai-community.github.io/spring-ai-playground/#dl-picker)

> "a very interesting project indeed" - [Josh Long, This Week in Spring](https://spring.io/blog/2026/06/02/this-week-in-spring-june-2-2026/)

The download page detects your platform and offers the matching installer, then confirms the filename, size, and default save path before the download starts. Direct links: [Windows](https://spring-ai-community.github.io/spring-ai-playground/#win-x64) - [macOS Apple Silicon](https://spring-ai-community.github.io/spring-ai-playground/#mac-arm64) - [macOS Intel](https://spring-ai-community.github.io/spring-ai-playground/#mac-x64) - [Linux DEB](https://spring-ai-community.github.io/spring-ai-playground/#linux-deb) - [Linux RPM](https://spring-ai-community.github.io/spring-ai-playground/#linux-rpm). Or browse every asset on the [Releases page](https://github.com/spring-ai-community/spring-ai-playground/releases).

### 2. Install and Launch

Install the app like a normal desktop application, then launch **Spring AI Playground** from your applications menu.

The desktop app bundles the backend runtime together with a launcher that provides provider starter templates, YAML override editing, environment-variable based secret handling, and one-click launch.

If you install the app, you can run Spring AI Playground immediately without setting up Docker or running the source manually.

<details>
<summary><b>macOS, Windows or Linux blocks the installer?</b></summary>

**macOS**

Gatekeeper may block the install flow in two places:

- When you open the downloaded DMG, macOS may show a warning such as "cannot be opened because the developer cannot be verified." If you trust the release source, go to **System Settings > Privacy & Security** and click **Open Anyway**.
- After copying the app into **Applications**, macOS may block the first app launch again. If that happens, open the app once, then return to **System Settings > Privacy & Security** and click **Open Anyway**.

If the app still doesn't open because it remains quarantined, and you trust the app, one practical workaround is:

```
xattr -dr com.apple.quarantine "/Applications/Spring AI Playground.app"
```

**Windows**

The most common warning appears when you run the downloaded installer (`.exe`).

If Microsoft Defender SmartScreen shows a warning such as "Windows protected your PC" or says the app is unrecognized:

- Click **More info**
- Then click **Run anyway**

**Linux**

Separate Gatekeeper- or SmartScreen-style reputation warnings are uncommon. When installing the `.deb` or `.rpm` package, you usually only need to complete the normal package-install confirmation steps.

For more detailed platform guidance, see the [Getting Started guide](https://spring-ai-community.github.io/spring-ai-playground/getting-started/).

</details>

### Verify Your Download

Every release ships with a matching `.sha256` checksum file and a Sigstore SLSA build provenance attestation. See [Verify Your Download](https://spring-ai-community.github.io/spring-ai-playground/getting-started/#verify-your-download) in the docs for the exact `shasum`, `Get-FileHash`, and `gh attestation verify` commands.

Free code signing provided by [SignPath.io](https://signpath.io), certificate by [SignPath Foundation](https://signpath.org). See our [Code Signing Policy](CODE_SIGNING_POLICY.md) for how releases are built, signed, and verified.

Windows installers are signed once the SignPath Foundation release certificate is issued (targeted for 1.0.0); until then they ship unsigned, so verify them with the published checksums and provenance attestations.

The desktop launcher handles first-run setup on one screen - provider config, Default MCP Tools curation, and JVM/environment cards - and includes an Ollama model manager to review, search, and download models. See [Getting Started](https://spring-ai-community.github.io/spring-ai-playground/getting-started/) and [Model Configuration](https://spring-ai-community.github.io/spring-ai-playground/getting-started/#model-configuration).

## Key Features

**Safety gate**

- **No pass, no run** - a new tool stays a draft until its test run passes; only then can an agent call it. [Governance Controls](https://spring-ai-community.github.io/spring-ai-playground/governance-controls/)
- **Sandbox and Risk Level** - tools you build run in a locked-down JavaScript sandbox, and every tool shows how far it can reach, from L0 to L5. [Tool safety](https://spring-ai-community.github.io/spring-ai-playground/safety-architecture/)
- **Human approval** - a tool you mark stops and asks you before each call, in the app's chat and in your AI client. [Human-in-the-Loop](https://spring-ai-community.github.io/spring-ai-playground/features/human-in-the-loop/)
- **Secrets and access** - API keys stay in the desktop app's secret storage or environment variables and are masked in logs, and a bearer token can lock `/mcp`. [Keys and secrets](https://spring-ai-community.github.io/spring-ai-playground/getting-started/desktop/#9-use-environment-variables-for-keys-and-secrets) · [Bearer token](https://spring-ai-community.github.io/spring-ai-playground/getting-started/external-connections/#bearer-token)

**Tools and MCP**

- **MCP Server Proxy** - put tools from many external MCP servers behind one `/mcp`. Each is risk-scored, scanned for hidden instructions and logged, and one that changes is withheld until you accept it. [MCP Proxy](https://spring-ai-community.github.io/spring-ai-playground/features/mcp-server/proxy/)
- **Built-in MCP server** - connect Claude, ChatGPT, Cursor or any MCP client once and it gets every tool you expose. [Add to AI](https://spring-ai-community.github.io/spring-ai-playground/getting-started/external-connections/#add-to-ai)
- **External MCP servers** - start from 61 preset servers or search the official MCP Registry; many need only a sign-in. [Catalog](https://spring-ai-community.github.io/spring-ai-playground/features/default-mcp-catalog/) · [Registry search](https://spring-ai-community.github.io/spring-ai-playground/features/mcp-server/registry/)
- **MCP Inspector** - call the tools, read the resources and try the prompts of any connected server. When a server asks a question or sends a sign-in link, you answer it in a dialog, here or in chat. [MCP Inspector](https://spring-ai-community.github.io/spring-ai-playground/features/mcp-server/inspector/)
- **Tool Studio** - write a tool in JavaScript, test it and publish it without a restart. [Tool Studio](https://spring-ai-community.github.io/spring-ai-playground/features/tool-studio/)
- **247 default tools** - files, web, GitHub, data, Korean services and more. [Default tools](https://spring-ai-community.github.io/spring-ai-playground/features/default-tools/)

**Chat and knowledge**

- **Agentic Chat** - use tools, documents, images and voice in one chat, with ready-made prompts and cards you review before acting. [Agentic Chat](https://spring-ai-community.github.io/spring-ai-playground/features/agentic-chat/)
- **RAG you can inspect** - index your documents, build a retrieval pipeline and see every stage, query and score. [Vector Database and RAG](https://spring-ai-community.github.io/spring-ai-playground/features/vector-database/)
- **Your choice of model** - Ollama by default, OpenAI or any OpenAI-compatible server if you prefer. [Model providers](https://spring-ai-community.github.io/spring-ai-playground/getting-started/external-connections/#connect-model-providers)

**Ship, operate and monitor**

- **Shipyard** - turn tools, proxied tools and knowledge into a standalone MCP server, run it on local or remote Docker and open its console from the app. [Shipyard](https://spring-ai-community.github.io/spring-ai-playground/features/mcp-server/#shipyard)
- **Headless or model-free** - run the app as a plain MCP server, with no screens or no model at all. [Configuration](https://spring-ai-community.github.io/spring-ai-playground/getting-started/configuration/)
- **Your AI runs the app** - it writes tools, adds MCP servers, builds knowledge and ships servers over MCP; by default you approve each publish, delete and exposure change. [Management tools](https://spring-ai-community.github.io/spring-ai-playground/features/mcp-server/management-tools/)
- **Observability** - fourteen built-in dashboards show every chat, tool call and MCP call down to its trace, and an audit trail keeps what your AI changed. [Observability](https://spring-ai-community.github.io/spring-ai-playground/features/observability/)
- **Fleet monitoring** - the app and every server it ships can send OpenTelemetry signals to one place; start the Grafana setup in the repository and the dashboards are already there. [GenAI Monitoring Reference Architecture](https://spring-ai-community.github.io/spring-ai-playground/genai-monitoring-architecture/) · [Tutorial 26](https://spring-ai-community.github.io/spring-ai-playground/tutorials/26-watch-the-fleet-in-grafana/)

Every feature in detail: [Features](https://spring-ai-community.github.io/spring-ai-playground/features/) · [Tutorials](https://spring-ai-community.github.io/spring-ai-playground/tutorials/)

## Featured In

- **[Introducing the Spring AI Community GitHub Organization](https://spring.io/blog/2025/10/07/spring-ai-community-announcement/)** (spring.io) listed Spring AI Playground as an Incubating Project of the Spring AI Community.
- **[This Week in Spring, June 2nd 2026](https://spring.io/blog/2026/06/02/this-week-in-spring-june-2-2026/)** (spring.io) called it "a *very* interesting project indeed".
- **[Client-Side Tool Risk Gating for MCP Hosts](https://owasp.org/www-project-mcp-top-10/2025/recommended-controls/Client-Side-Tool-Risk-Gating)** (OWASP MCP Top 10) publishes a control pattern contributed from this project, citing Spring AI Playground as its open-source reference implementation.
- **[The Complete Guide to AI Agent Development with Spring AI 2.0](https://jm-lab.github.io/spring-ai-agent-book/)** (Wikibooks, 2026, in Korean), written by this project's lead maintainer, introduces Spring AI Playground in its [appendix](https://jm-lab.github.io/spring-ai-agent-book/appendix/23-spring-ai-playground/) and connects the book's MCP servers to it.

More coverage and ecosystem listings: [Mentions](https://spring-ai-community.github.io/spring-ai-playground/mentions/).

## Why Spring AI Playground

An AI agent can write a tool in minutes, but that does not make the tool safe to run: it is often unclear what it will reach, when it will fail, or what it did afterward. Agent builders focus on creating tools and workflows. Spring AI Playground adds what comes next: a test run before a tool goes live, and a record of every call after it does.

It does not replace the tools where your agents run. It works next to them, as the step between a local tool prototype and an MCP server you can reuse.

## Who is this for?

- Users of Claude, ChatGPT, Cursor and other MCP clients who want one place to check and approve what their AI runs
- Developers who build MCP tools and want them tested before they are reused
- Teams that hand a vetted set of tools or knowledge to others as an MCP server, or need a local record of cost, latency and every call
- Spring developers who want a working, end-to-end Spring AI reference

## Built on Spring AI

Spring AI Playground started as a way to explore Spring AI; as Spring AI and the ecosystem moved toward agents and MCP, it grew into a safe local execution layer for the tools agents call.

It also doubles as a working reference implementation of the Spring AI framework - every surface in the app maps to a real Spring AI API, so you can use this repo as an end-to-end example of how those pieces fit together.

- **ChatClient + advisor pipeline** drives Agentic Chat - session memory through `SessionMemoryAdvisor`, a custom `SpringAiPlaygroundRagAdvisor` that runs the selected Modular RAG pipeline, an `AttachedDocumentRagAdvisor` for conversation attachments, and the Tool Calling pipeline are composed through `ChatClient.builder()`.
- **MCP client and server starters together** - `spring-ai-starter-mcp-client` connects to the external MCP servers in the preset catalog and to the built-in MCP server in the same JVM, while `spring-ai-starter-mcp-server-webmvc` publishes every Local-Pass tool you author through the `spring-ai-playground-built-in-mcp` connection on `/mcp`.
- **Tool Calling Manager + custom `ToolCallback`** - Tool Studio tools and external MCP tools both run through a single `AgentLoopManager` (the app's `ToolCallingManager`, adding per-turn round bounds and the human-in-the-loop gate), with `LoggingMcpToolCallback` adding correlation ids and secret masking around every call.
- **Vector store + ETL pipeline + Modular RAG** - `SimpleVectorStore` plus the Spring AI document readers (Tika, PDF, Markdown, HTML, JSON, text), `TokenTextSplitter`, and the keyword / summary metadata enrichers power the Vector Database indexing flow, and the Pipeline Studio composes the framework's own pre-retrieval / retrieval / post-retrieval / generation modules into saved pipelines that Agentic Chat runs through the same executor.
- **Micrometer Observation API** - `ObservationRegistry` is wired into `ToolCallingManager` and `SimpleVectorStore`, so the spans Spring AI emits (`spring.ai.chat.client`, `gen_ai.client.operation`, `spring.ai.tool`) flow straight into the in-app Observability dashboards. The `observability.semconv` package turns the same observations into the OpenTelemetry GenAI, MCP and database metrics, which the app exports over OTLP in place of Spring AI's own meters.

The version tracks the latest Spring AI release; use it as a reference when integrating these same features into your own Spring Boot app.

## Documentation

Detailed installation, configuration, features, and tutorials live in the documentation site:

- Documentation site: https://spring-ai-community.github.io/spring-ai-playground/
- Getting Started: https://spring-ai-community.github.io/spring-ai-playground/getting-started/
- Application Architecture: https://spring-ai-community.github.io/spring-ai-playground/architecture/
- **AI Agent Tool Safety Architecture**: https://spring-ai-community.github.io/spring-ai-playground/safety-architecture/ - defense-in-depth sandbox model, policy resolution, threat model, and per-tool Risk Level reference
- Shipyard: https://spring-ai-community.github.io/spring-ai-playground/features/mcp-server/#shipyard - ship what passed as a standalone MCP server in Docker
- Management MCP Tools: https://spring-ai-community.github.io/spring-ai-playground/features/mcp-server/management-tools/ - let an external AI read the app's guides as MCP resources and operate the app with your approval
- AI Guides, Templates and Samples: https://spring-ai-community.github.io/spring-ai-playground/features/mcp-server/ai-guides/ - the guides, start prompts and example tools the built-in server hands an AI, word for word, and how to read them from your own app
- **GenAI Monitoring Reference Architecture**: https://spring-ai-community.github.io/spring-ai-playground/genai-monitoring-architecture/ - monitor a GenAI application with OpenTelemetry: the app and its shipped servers send under the standard names, and the Grafana setup in the repository shows, follows and alerts
- Shipyard Architecture: https://spring-ai-community.github.io/spring-ai-playground/shipyard-architecture/ and AI Operations Architecture: https://spring-ai-community.github.io/spring-ai-playground/ai-operations-architecture/ - the bundle, the container and the approval gate behind both
- Features: https://spring-ai-community.github.io/spring-ai-playground/features/
- Tutorials: https://spring-ai-community.github.io/spring-ai-playground/tutorials/
- Demo videos ("Local Model, Real Agent" series): https://www.youtube.com/playlist?list=PLfizCrbCZK9k

Alternative runtimes are still supported. The same Spring Boot fat JAR drives every channel; switching to a stdio MCP transport is opt-in via the `mcp-stdio` Spring profile.

For the **app/web experience** (default - `streamable-http` MCP server on port 8282, Vaadin UI front and center):

- Docker - `docker run -p 8282:8282 -v spring-ai-playground:/root ghcr.io/spring-ai-community/spring-ai-playground`
- Local source run - `./mvnw -Pproduction spring-boot:run`

For the **stdio MCP server** (drop-in for Claude Desktop, Claude Code, IDEs, and any other MCP-compatible client) - set `SPRING_PROFILES_INCLUDE=mcp-stdio` to layer the stdio transport on top of the default profile (so model config like Ollama / OpenAI is preserved):

- Docker - `docker run -i --rm -e SPRING_PROFILES_INCLUDE=mcp-stdio -v spring-ai-playground:/root ghcr.io/spring-ai-community/spring-ai-playground`. Add `-p 8282:8282` if you also want browser access to the Vaadin Inspector alongside the stdio channel.
- Raw fat JAR - download `spring-ai-playground-*.jar` from [Releases](https://github.com/spring-ai-community/spring-ai-playground/releases) (or `./mvnw -Pproduction package`) and run `SPRING_PROFILES_INCLUDE=mcp-stdio java -jar spring-ai-playground-*.jar`. No Docker required, ideal for Java/Spring developers and CI integrations.

Full setup details for both modes live in [Getting Started: Alternative Runtimes](https://spring-ai-community.github.io/spring-ai-playground/getting-started/alternative-runtimes/).

## Contributing & Scope

Please read this section before opening issues or submitting contributions. This section sets the scope: what we accept and what we do not. [CONTRIBUTING.md](CONTRIBUTING.md) explains how to contribute within it, step by step.

### Current Scope

- bug reports with reproducible steps
- targeted documentation fixes
- usage examples

### Out of Scope For Now

- feature requests and code contributions - the project is currently in a maintainer-driven phase with limited bandwidth. We are not accepting code PRs or feature proposals from outside contributors at this time. Bug reports and documentation fixes are very welcome.
- tool PRs - the bundled tools are written and checked by the maintainer, so tools and presets are not accepted as PRs. Build your own in Tool Studio and share it in Discussions under Show and tell; [CONTRIBUTING.md](CONTRIBUTING.md#tools) explains why.
- MCP catalog PRs - the app searches the official MCP Registry, so publish your server there instead and people can find and add it from the app; see [CONTRIBUTING.md](CONTRIBUTING.md#mcp-servers).
- badge, directory-listing, and promotional-link PRs. The README carries build, release, and download badges only, matching the convention in `spring-projects` repositories. PRs that add third-party ranking, leaderboard, or referral badges are closed without further discussion. Being indexed by a directory does not require a badge, and we are glad to stay listed either way.
- experimental model integrations outside the current supported provider list (currently: Ollama, OpenAI, and OpenAI-compatible APIs)
- high-level multi-agent orchestration layers
- platform-level marketplace or governance features

### Reporting Issues

Pick the right channel:

- **Bug Report** issue template - for reproducible app failures
- **Security vulnerabilities** - report privately, not in an issue; see [SECURITY.md](SECURITY.md)
- **Documentation Issue** template - for docs errors you can't fix via PR
- documentation PR - for targeted fixes in `docs/` (typos, errors, broken links); open a Discussion first for README changes or new sections
- **GitHub Discussions** - Q&A for questions, Show and tell for examples; not Issues

We triage issues regularly, and issues outside the current scope may be closed with guidance.

If you have a contribution that fits the current scope (bug report, doc fix, usage example), submit a PR or a targeted issue; [CONTRIBUTING.md](CONTRIBUTING.md#how-to-contribute-today) lists what each one needs. For anything else, please open a Discussion first - but be aware we may not act on it given current capacity.

## Anonymous Usage Telemetry

The official build sends anonymous usage data (page views, feature-usage events such as
which model, preset, or tool kind is used, device/browser info) to the maintainer's
Google Tag Manager / Google Analytics account so the most-used features can be
prioritized. It is content-free: no prompts, documents, file names, URLs, or API keys,
and names of things you create yourself (tools, presets, custom MCP servers) are masked.
The complete event table is in the
[Configuration reference](https://spring-ai-community.github.io/spring-ai-playground/getting-started/configuration/#telemetry-events),
and every sender is auditable in code (search for `UsageEventTracker`). IPs are
anonymized by Google. Development-mode runs never send telemetry. The same opt-out
switch applies to both the web app and every desktop launcher window (splash,
server-splash, config editor, Ollama manager, voice model manager):

- **Server / Docker / `mvn`**: `SPRING_AI_PLAYGROUND_TELEMETRY_ENABLED=false`
- **Desktop launcher**: set `SPRING_AI_PLAYGROUND_TELEMETRY_ENABLED=false` before launching
  the app (the launcher forwards this env var to every window and to the bundled Spring
  process)
- **From source / IDE**: pass `-Dspring.ai.playground.telemetry.enabled=false` as a JVM arg

If you self-host this project for EU users, adding cookie consent on top is the
operator's responsibility under GDPR.

## Upcoming Improvements

These are the next pieces we plan to add while keeping the project focused on practical, reusable tool execution. Track day-to-day progress in the [CHANGELOG `[Unreleased]` section](CHANGELOG.md#unreleased).

### Next Up

- **1.0.0**, the first stable release - a Windows installer signed with the SignPath Foundation certificate once it is issued, and a Microsoft Store listing. Another milestone may ship before 1.0.0.

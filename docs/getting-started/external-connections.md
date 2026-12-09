title: External Connections
description: Connect Spring AI Playground to your AI client (Claude, Cursor, Codex, VS Code), set up model providers (Ollama, OpenAI), and add external MCP servers.

# External Connections

Spring AI Playground sits between three kinds of connection - see [How it all connects](../index.md#how-it-all-connects) for the picture. This is the practical guide to wiring each one:

1. the **AI clients** that consume the built-in MCP server,
2. the **model providers** it runs on, and
3. the **external MCP servers** it proxies.

## Connect your AI clients

The app publishes a built-in MCP server in the same process as the UI:

- **Streamable HTTP** - `http://localhost:8282/mcp` (change the port with `SERVER_PORT`)
- **stdio** - start with the `mcp-stdio` profile (`SPRING_PROFILES_INCLUDE=mcp-stdio`) for hosts that spawn a local process; see [Alternative Runtimes](alternative-runtimes.md#docker)

### Add to AI, from inside the app { #add-to-ai }

The quickest way is the **Add to AI** button. It is on the home screen next to *Built-in MCP server live*, and in **MCP Server** → the gear icon → **Connect an AI app**. It opens a list of 44 AI apps:

- **One click** for VS Code, VS Code Insiders, Cursor, LM Studio, Trae and Goose: pressing the tile opens the app, which asks you to confirm. Kiro, Visual Studio and Replit go through a web page first.
- **A command, a config file or the steps to follow** for the rest, such as Claude Code, Codex CLI, Gemini CLI, Windsurf and Zed, each with a copy button and, where the app has one, where to check that the server is connected.

When the built-in server [requires a bearer token](#bearer-token) and you opened the playground directly on the same computer, at `localhost` or a loopback address such as `127.0.0.1`, the token is already in what you copy, with a checkbox to take it out before you pass the setup on. From another computer, or through a proxy, the token is left out: the setup shows `<token>`, or the AI app asks for it. The same happens when the playground runs in Docker, even on your own computer, because the app sees the request come from Docker's network; put in the token you started it with.

The setup uses the address your browser opened the playground at, followed by `/mcp`, so a different Docker port or a proxy in front of the app is carried over. When that address is on your own computer or a private network, chat apps that connect from their own servers (Claude, ChatGPT and the others in the last group) cannot reach it; the popup says so in that group's title.

Every [Shipyard](../features/mcp-server/index.md#shipyard) server page has the same button for the server you shipped. The shipped server's own console does not show it: add the server from its page in the app that shipped it.

The popup is the Add to AI component of [MCP Inspector Web](https://github.com/JM-Lab/mcp-inspector-web) (MIT). It loads the AI apps' icons from the jsDelivr CDN; set `spring.ai.playground.add-to-ai.app-icons=false` to leave the icons out and load nothing.

### By hand

Most clients connect over Streamable HTTP. Drop the matching config below in - it points at the default endpoint and uses `spring-ai-playground` as the server name (rename it to anything you like).

**![Claude Code](../assets/images/icons/claude.svg){ .provider-icon } Claude Code** - run ([docs](https://code.claude.com/docs/en/mcp)):

```bash
claude mcp add --transport http spring-ai-playground http://localhost:8282/mcp
```

**![Cursor](../assets/images/icons/cursor.svg){ .provider-icon } Cursor** - `~/.cursor/mcp.json` ([docs](https://cursor.com/docs/mcp)):

```json
{
  "mcpServers": {
    "spring-ai-playground": { "url": "http://localhost:8282/mcp" }
  }
}
```

**![VS Code](../assets/images/icons/generic.svg){ .provider-icon } VS Code** (Copilot) - `.vscode/mcp.json` ([docs](https://code.visualstudio.com/docs/agent-customization/mcp-servers)):

```json
{
  "servers": {
    "spring-ai-playground": { "type": "http", "url": "http://localhost:8282/mcp" }
  }
}
```

**![Codex](../assets/images/icons/openai.svg){ .provider-icon } Codex** (CLI) - `~/.codex/config.toml` ([docs](https://developers.openai.com/codex/mcp)):

```toml
[mcp_servers.spring_ai_playground]
url = "http://localhost:8282/mcp"
```

**![opencode](../assets/images/icons/opencode.svg){ .provider-icon } opencode** - `~/.config/opencode/opencode.json` ([docs](https://opencode.ai/docs/mcp-servers/)):

```json
{
  "mcp": {
    "spring-ai-playground": { "type": "remote", "url": "http://localhost:8282/mcp", "enabled": true }
  }
}
```

**![OpenClaw](../assets/images/icons/openclaw.svg){ .provider-icon } OpenClaw** - `openclaw.json` ([docs](https://docs.openclaw.ai/cli/mcp)):

```json
{
  "mcpServers": {
    "spring-ai-playground": { "url": "http://localhost:8282/mcp" }
  }
}
```

Cline, Windsurf, Zed, and other MCP hosts follow the same pattern - add a Streamable HTTP server pointing at `http://localhost:8282/mcp`. Check your client's MCP docs for the exact field names.

> ![Claude](../assets/images/icons/claude.svg){ .provider-icon } **Claude Desktop.** Its custom connectors (**Settings -> Connectors**) connect from Anthropic's cloud, so they cannot reach a `localhost` server. To use the playground from Claude Desktop, either run it as a stdio server with the `mcp-stdio` profile and add it to `claude_desktop_config.json`, or expose the HTTP endpoint through a tunnel. See [Build custom connectors via remote MCP](https://support.claude.com/en/articles/11503834-build-custom-connectors-via-remote-mcp-servers).

Once connected, the client sees your Local-Pass tools - and any proxied or composed external tools - in its `tools/list`.

### Require a bearer token { #bearer-token }

By default the built-in server answers anyone who can reach the port, which is fine on loopback and wrong anywhere else. A shared-secret bearer token closes it, and there are two ways to set one.

**In the app.** Open **MCP Server**, click the gear icon, and under **Authentication** switch from **None** to **Bearer token**. A 256-bit token is generated for you (the eye reveals it, **Generate** rotates it, **Copy** puts it on the clipboard); **Apply** turns the gate on immediately, with no restart. Switching back to **None** reopens the endpoint. The token is stored encrypted under `.security/` in the app home, bound to this machine and user, and the section can only be viewed and changed from a browser on the machine that runs the app.

![The Built-in MCP Server drawer with Authentication set to Bearer token - a masked generated token with the reveal eye, Generate and Copy buttons, and the hint naming the Authorization header clients send](../assets/images/mcp-server/builtin-auth-drawer.png){ loading=lazy }

**By configuration.** Set `spring.ai.playground.mcp-server.auth-token` - the declarative route for Docker and shared deployments. Configuration wins: while the property is set, the Authentication section is read-only and says so. Generate a token once:

```bash
openssl rand -hex 32
```

Then supply it through whichever launch mode you use. The environment-variable name is the relaxed-binding form of the property:

| Mode | How |
|---|---|
| **Desktop app** | Launcher -> environment-variable editor: `SPRING_AI_PLAYGROUND_MCP_SERVER_AUTH_TOKEN=<token>`. Or in the YAML editor: `spring.ai.playground.mcp-server.auth-token: <token>`. |
| **Docker** | `docker run -e SPRING_AI_PLAYGROUND_MCP_SERVER_AUTH_TOKEN=<token> ...` |
| **Source / JAR** | `export SPRING_AI_PLAYGROUND_MCP_SERVER_AUTH_TOKEN=<token>`, or `java -Dspring.ai.playground.mcp-server.auth-token=<token> -jar ...` |

Prefer the environment variable over YAML so the token stays out of files you might share.

What changes once it is set:

- `/mcp` requires `Authorization: Bearer <token>`. A missing or wrong token gets `401` with `WWW-Authenticate: Bearer`.
- The web UI is not gated by default; `spring.ai.playground.ui.access=token` locks it with the same token, and a [shipped server](../features/mcp-server/index.md#console) started with a token does that on its own. The app's own loopback client picks the token up automatically, so Tool Studio, the Inspector, and Agentic Chat keep working with no extra setup.
- While no token is set the app logs a startup warning that the built-in server is unauthenticated, and on a non-loopback bind the Home status pill reads `no auth`; with a token it reads `token required`.

Every external client then has to send the header:

```bash
claude mcp add --transport http spring-ai-playground http://localhost:8282/mcp --header "Authorization: Bearer <token>"
```

```json
{
  "mcpServers": {
    "spring-ai-playground": {
      "url": "http://localhost:8282/mcp",
      "headers": { "Authorization": "Bearer <token>" }
    }
  }
}
```

The `headers` map sits next to `url` in Cursor, VS Code, and most JSON-configured hosts; check your client's MCP docs for the exact field. Verify from a shell:

```bash
curl -i -X POST http://localhost:8282/mcp -H "Content-Type: application/json" -H "Accept: application/json, text/event-stream" -d '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"curl","version":"0"}}}'
```

Without the `Authorization` header this returns `401`; with it, `200` and an `Mcp-Session-Id`.

This is a static shared secret, not OAuth: one token, no expiry, rotated with **Generate** and **Apply** (or by changing the configured value and restarting). It is meant for a server you run for yourself or a small team behind TLS. The stdio transport needs no token because the client spawns the process itself. For per-user identity on the built-in server, the [OWASP MCP07 notes](../mcp-owasp-top-10.md) describe adding an OAuth2 resource server yourself; the app does not bundle one.

### Browser clients and CORS { #cors }

A web page that talks to `/mcp` straight from the browser, such as a web MCP inspector, needs CORS. Desktop clients, CLIs and server-side proxies do not send an `Origin` header, so the origin rules below do not affect them.

| Server | Default |
|---|---|
| Requires a bearer token | Every origin may call `/mcp`; the page still has to send the token. |
| No token | Only the app's own pages may call `/mcp`. A request from another origin gets `403`, so a site you happen to visit cannot run the server's tools on your machine. The app's own pages count only when opened through `localhost`, an IP address or the configured `server.address`. If you set `server.address` to a loopback address, a request under any other host name gets `403` too, even without an `Origin` header; add that origin to the list below to let it in. |

To change this, list the origins that may call the server. The list replaces the default in both cases: with a token it narrows the open default, without one it lets those pages in. `*` allows every origin, which on a server without a token lets any website you visit use its tools.

| Setting | Environment variable | Default |
|---|---|---|
| `spring.ai.playground.mcp-server.cors.allowed-origins` | `SPRING_AI_PLAYGROUND_MCP_SERVER_CORS_ALLOWED_ORIGINS` (comma separated) | empty |
| `spring.ai.playground.mcp-server.cors.enabled` | `SPRING_AI_PLAYGROUND_MCP_SERVER_CORS_ENABLED` | `true` |

With `enabled: false` the server sends no CORS headers and checks neither `Origin` nor `Host`, as in releases before 0.2.0-M15.

Allowed pages may send `Authorization`, `Content-Type`, `Accept`, `Mcp-Session-Id`, `Mcp-Protocol-Version`, `Last-Event-ID`, `Mcp-Method` and `Mcp-Name`, and can read `Mcp-Session-Id`, `Mcp-Protocol-Version` and `WWW-Authenticate` from the answer, including a `401`. A [shipped server](../features/mcp-server/index.md#console) started with a token is reached the same way: the browser inspector sends the token and needs no extra setting. A shipped server started without a token follows the no-token row above.

A web inspector served from the internet, such as [MCP Inspector Web](https://aljal.kr/miw), reaches the app on `127.0.0.1` only after the browser lets it: Chrome asks once, by the address bar, for access to your local network. If that was blocked, allow it in the site settings and connect again, or run the inspector on your own computer with `npx mcp-inspector-web`.

## Connect model providers

Spring AI Playground is provider-agnostic, but the runtime defaults are tuned for a **local-first Ollama** experience. The app is currently centered on three runtime paths: **Ollama**, **OpenAI**, and **OpenAI-compatible** servers. (Spring AI itself supports many more providers - Anthropic, Google, Amazon, and others - but those are not part of the default desktop flow; you would fork and rebuild for them. See the [Spring AI Chat Models reference](https://docs.spring.io/spring-ai/reference/api/chatmodel.html#_available_implementations).)

### ![Ollama](../assets/images/icons/ollama.svg){ .provider-icon } Ollama (default)

The default profile is `ollama` - it serves both chat and embeddings locally, with **no API key**. Defaults:

- chat model: `qwen3.5:4b`
- embedding model: `qwen3-embedding:0.6b`
- selectable chat models: `qwen3.5:2b/4b/9b`, `qwen3.6:27b/35b`, `qwen3.8:27b`, `qwen4:35b-a3b`, `gemma4:e2b/e4b/12b/26b/31b`, `gpt-oss:20b`, `deepseek-r1:8b`

The configured chat and embedding models are pulled at startup when they are missing; the selectable list controls the in-app model picker. In Docker, point at a host Ollama with `SPRING_AI_OLLAMA_BASE_URL`.

### ![OpenAI](../assets/images/icons/openai.svg){ .provider-icon } OpenAI

1. provide `OPENAI_API_KEY`,
2. activate the `openai` profile (or pick the OpenAI setting in the desktop launcher),
3. launch.

Where you set the key depends on your install path: in the desktop app use the launcher's [Environment Variables section](desktop.md#9-use-environment-variables-for-keys-and-secrets) and pick the `OpenAI` config type; for Docker or source see [Alternative Runtimes -> Switching to OpenAI](alternative-runtimes.md#switching-to-openai).

### OpenAI-compatible servers { #switching-to-openai-compatible-servers }

Point the `openai` provider at any server that exposes an OpenAI-style `/v1` API - `LM Studio`, `vLLM`, `llama.cpp`, `TabbyAPI`, `Ollama`, and others:

```yaml
spring:
  ai:
    model:
      chat: openai
      embedding: ollama
    openai:
      api-key: "not-used"              # a real key if the server requires auth
      base-url: "http://localhost:1234/v1"
      chat:
        options:
          model: "your-loaded-model"
          # extra-body: { top_p: 0.95, repetition_penalty: 1.1 }   # provider-specific, optional
```

| Server | `base-url` | notes |
|---|---|---|
| ![Ollama](../assets/images/icons/ollama.svg){ .provider-icon } Ollama (compatible mode) | `http://localhost:11434/v1` | local, no key |
| ![LM Studio](../assets/images/icons/lmstudio.svg){ .provider-icon } LM Studio | `http://localhost:1234/v1` | `model` = the loaded model |
| ![vLLM](../assets/images/icons/vllm.svg){ .provider-icon } vLLM | `http://localhost:8000/v1` | `model` = the HF repo id |
| ![llama.cpp](../assets/images/icons/generic.svg){ .provider-icon } llama.cpp | `http://localhost:8080/v1` | accepts `extra-body` (e.g. `top_k`) |
| ![TabbyAPI](../assets/images/icons/generic.svg){ .provider-icon } TabbyAPI | `http://localhost:5000/v1` | set a real `api-key` |

Other useful keys: `completions-path` (only if the server deviates from the standard chat-completions path), `http-headers` (custom auth/transport), and `maxTokens` / `maxCompletionTokens` (use one, not both). Test the target with a `/v1/models` request first to confirm the exact model names and endpoint shape. Full field reference: [Spring AI OpenAI Chat](https://docs.spring.io/spring-ai/reference/api/chat/openai-chat.html).

> **Embeddings and RAG.** If you change the embedding model after documents are already indexed, existing vector data can become inconsistent - re-import or rebuild the vector database before trusting retrieval again.

## Connect external MCP servers

The app ships a curated catalog of preset MCP servers (Gmail, Slack, GitHub, Notion, Stripe, BigQuery, and more). On the **MCP Server** screen, find the entry in the **Inactive MCP** section, click it to prefill the form, fill any `${ENV_VAR}` placeholders, and **Save & Connect**. See [Default MCP Servers](../features/default-mcp-catalog/index.md) for the full per-category browse.

For a server that is **not** in the catalog, search the official MCP Registry from the same screen ([MCP Registry Search](../features/mcp-server/registry.md)), or use **Add Custom Server**: pick the transport (Streamable HTTP / SSE / stdio), enter the URL or command, and set custom headers, OAuth 2.1, or `${ENV_VAR}` substitution as needed. See [MCP Server -> Add Custom Server](../features/mcp-server/index.md#add-custom-server).

Whatever you connect, you can re-publish it - **proxy and compose** its tools onto your own built-in server. Re-published tools are governed exactly like the ones you author: each gets a **Risk Level** score plus a description-poisoning scan ([AI Agent Tool Safety](../safety-architecture.md), [MCP Server Safety](../mcp-server-safety.md)), a per-tool **human-in-the-loop** approval gate ([Human-in-the-Loop](../features/human-in-the-loop.md)), and full **Observability** ([dashboards](../features/observability/index.md)) - even for a server you did not build. You set the risk cap and approval per tool on the [MCP Server Proxy](../features/mcp-server/proxy.md), so your AI clients reach everything on one governed endpoint.

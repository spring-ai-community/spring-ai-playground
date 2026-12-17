videos: start ep9
description: MCP Server - connect external MCP servers from a 61-entry catalog or by hand, sign in with OAuth 2.1 (automatic client registration for 24 catalog servers), see a live risk level, test every primitive in the Inspector, and re-publish or ship tools.

# MCP Server

**Where:** top navigation → **MCP Server**.

This screen manages every MCP connection the playground has. The **left sidebar** lists them, and the **right pane** (`MCP Server Info`) shows the form of the row you select, with the [MCP Inspector](inspector.md) below it.

You use it for three things:

- **Connect external MCP servers** - pick one of the 61 catalog entries, find one in the [MCP Registry](registry.md) or add your own, sign in if it needs OAuth, and check its tools before chat uses them.
- **Check the built-in server** - the playground's own MCP server, which publishes your Tool Studio tools on `/mcp`, is pinned to the top of the sidebar. The gear icon opens its settings, where **Add to AI** [adds it to your AI app](../../getting-started/external-connections.md#add-to-ai).
- **Pass tools on** - re-publish tools of external servers through the built-in server ([MCP Server Proxy](proxy.md)), or package tools as a standalone server ([Shipyard](#shipyard)).

With a bearer token on, an external AI can do the same work through the `saip_*` [management tools](management-tools.md), asking for your approval before high-impact steps such as publishing, exposing or deleting. [AI Guides, Templates and Samples](ai-guides.md) shows what the built-in server teaches that AI.

## The sidebar { #catalog-sidebar-filtering }

The sidebar has three sections under the `MCP Server Connections (N)` header:

| Section | What it holds |
|---|---|
| **Built-in MCP** | The playground's own server. Its form is read-only; use the gear icon in the header for its access settings. |
| **Active MCP (N)** | Servers you saved, grouped by category. A server joins this section once **Save & Connect** connects it, leaves it waiting for sign-in, or holds it for a missing environment variable. A failed connection attempt saves nothing. |
| **Inactive MCP (N)** | Servers that are not connected yet, shown in italics: first the ones you added from the MCP Registry under **From MCP Registry**, then the catalog, 57 remote entries and the 4 stdio entries for your operating system. |

Each saved server has a status dot. Hover a row to see the reason.

| Dot | Meaning |
|---|---|
| Green | Connected; the last ping answered. |
| Yellow | Waiting for OAuth sign-in. Open the server and click **Authorize**. |
| Red | The connection or a ping failed. The tooltip shows the error. |
| Gray | Not connected, or a required environment variable is missing. |

### Filter bar { #filter-bar }

Above the list sit a **search** box and two multi-selects, **Categories** and **Tags**. The search box matches the server name, vendor and description, and for connected servers also the names and descriptions of their tools. Filters combine with AND across the three controls and with OR inside one multi-select. While a filter is on, the header shows `(N of M)`, and **Clear filters** appears when nothing matches. Below the filters is the **Find in the MCP Registry** field, which searches the registry rather than this list (see [below](#add-from-registry)).

![Top of the MCP Server sidebar - the title with the connection count, the search input, the Categories and Tags multi-selects, the Find in the MCP Registry field and the Built-in MCP row](../../assets/images/default-mcp-catalog/sidebar-filter-bar.png){ width="300" loading=lazy }

The full category and tag lists are on [Default MCP Servers → Sidebar filtering and form prefill](../default-mcp-catalog/index.md#sidebar-filtering-and-form-prefill).

## Add a server

### From the catalog

Click any entry under **Inactive MCP**. The form fills in from the catalog: transport, URL (or command and arguments for stdio), headers with `${ENV_VAR}` placeholders, OAuth settings, category, tags, and a description with the vendor's `Docs:` link. You add only what is yours, such as an API key in an environment variable, then click **Save & Connect**.

For stdio entries the playground picks the variant for your operating system (`npx` on macOS and Linux, `npx.cmd` on Windows), so the command works without editing. For example, **MCP-Everything** under `Example` opens with Command `npx` and Arguments `-y` and `@modelcontextprotocol/server-everything`.

When a placeholder such as `${TAVILY_API_KEY}` is not set, the server is saved but not connected, and the notification names the variable: *"Saved, but not connected. Set TAVILY_API_KEY as an environment variable, restart the app, then Save & Connect again."* The same holds for an unset OAuth Client ID variable such as `${GMAIL_OAUTH_CLIENT_ID}`.

All entries, with their auth and required variables, are listed in the [Default MCP Servers directory](../default-mcp-catalog/index.md):

| Page | Entries | Examples |
|---|---|---|
| [Productivity & Communication](../default-mcp-catalog/productivity.md) | 8 | Gmail, Outlook, Notion, Slack, Microsoft Teams, Kakao PlayMCP |
| [Dev & Project Management](../default-mcp-catalog/dev.md) | 14 | GitHub, GitLab, Linear, Atlassian Rovo, Sentry, Asana, Hugging Face, stdio Git and Playwright |
| [Data & Cloud](../default-mcp-catalog/data-cloud.md) | 20 | BigQuery, Supabase, Neon, Airtable, Google Drive, Dropbox, Box, Cloudflare, Vercel |
| [Business](../default-mcp-catalog/business.md) | 11 | Stripe, PayPal, HubSpot, Figma, Canva, Zapier |
| [Search](../default-mcp-catalog/search.md) | 6 | Tavily, Exa, Firecrawl, Jina AI, SerpAPI, stdio Brave Search |
| [Examples](../default-mcp-catalog/examples.md) | 2 | MCP Everything, DeepWiki |

### From the MCP Registry { #add-from-registry }

For a server that is not in the catalog, type its name in the sidebar's **Find in the MCP Registry** field and press **Enter**, then click **Add to this app** on a card. The server waits under **Inactive MCP → From MCP Registry**, and its form opens filled in from the registry entry: a remote address, or a local `npx`, `uvx` or `docker` command for a package. **Save & Connect** moves it to **Active MCP**. The catalog is the list the playground vouches for; the registry is everything anyone has published, so a registry server on a host the catalog does not know starts at a high risk level and asks you to confirm. See [MCP Registry Search](registry.md).

### By hand { #add-custom-server }

Click **Add Custom Server** in the header for a server that is in neither the catalog nor the registry. The form opens with Streamable HTTP, URL `http://127.0.0.1:<server-port>`, endpoint `/mcp`, category `CUSTOM` and the name `New MCP Server`.

- **Server name** - letters, digits, `.`, `_` and `-` only. A space shows *"Server name cannot contain spaces"* and blocks saving.
- **Category** - pick one or type a new label.
- **Tags** - free text; the picker suggests tags already in use.
- **URL and Endpoint** - a URL with a path, such as `https://mcp.example.com/v1/mcp`, is used as is; leave **Endpoint** blank for it. A URL without a path uses `/mcp`, and an endpoint you enter replaces the path. An endpoint is a path on the same host and starts with one `/`, such as `/mcp`; anything else, such as `//other.example/mcp` or `mcp`, is refused when you save, so the address you approve is the address the connection opens.

Changing the name of a saved server and saving creates a second server under the new name; the old one stays until you delete it.

### Transports

| Transport | Use it for |
|---|---|
| **Streamable HTTP** | Remote servers and the built-in server. Every remote catalog entry uses it. |
| **STDIO** | A local process speaking JSON-RPC on stdin and stdout. The form has **Command**, **Arguments** (one row per argument) and **Environment variables**. |
| **SSE** | Older HTTP and SSE servers. The form adds an **SSE Endpoint** field. No catalog entry needs it. |

## Authentication

### API keys and headers { #custom-http-headers-and-env_var-substitution }

HTTP and SSE servers have a **Headers** section of key and value rows. **Insert auth header preset...** adds a templated row, **Authorization (Bearer Token)**, **Authorization (Basic Auth)** or **API Key Header**; it fills an empty row or appends one. The **+** button adds a blank row. STDIO servers have the same rows under **Environment variables**.

![Headers section with the auth-preset dropdown open showing Bearer / Basic / API Key, and the add-row button next to it](../../assets/images/tutorials/tutorial-2-auth-preset.png){ loading=lazy }

Put secrets in environment variables and write `${MY_API_KEY}` in the field. Header values, STDIO env values and URLs resolve `${VAR}` from the OS environment (or a JVM system property) when the server connects. The saved JSON keeps the placeholder, never the value, and a missing variable stops the connection instead of sending an empty header. Resolved values are masked as `***` in error messages and call logs; see [Safety Architecture → Secret masking](../../safety-architecture.md#secret-masking).

If you type a secret into a field instead, such as `Bearer <token>` for **Authorization** or a key in `GITHUB_TOKEN`, the field shows it masked, with an eye icon to reveal it, and the saved file holds it encrypted (`enc:...`), not as plain text. A value is treated as a secret when its header names authorization, a key, token, secret, password, credential or cookie, when its variable names a key, token, secret, password or credential, or when it looks like a long key. The key that encrypts it is bound to this machine and user, so a copied file does not open elsewhere; see [Encrypted secret storage](../../safety-architecture.md#encrypted-secret-storage).

### OAuth 2.1 sign-in { #oauth-21-authorization-code }

Servers that sign you in with OAuth (Notion, Linear, Atlassian, Google, Microsoft, Slack, ...) use the OAuth sub-form. Catalog entries tick **Use OAuth 2.1 authorization** for you; for a custom server tick it yourself. Unticking it removes the OAuth settings from the saved server.

![OAuth 2.1 sub-form for the Notion catalog entry - Client ID left blank for automatic registration, the Issuer URI, Scopes, the Advanced group, the not-registered-yet status and the disabled Authorize button](../../assets/images/tutorials/tutorial-2-oauth-subform.png){ loading=lazy }

The playground needs an OAuth client at the vendor. There are two ways to get one:

| | Automatic registration | Your own OAuth app |
|---|---|---|
| **Client ID** | Leave blank | Enter the ID of the app you registered |
| **Works with** | Servers whose authorization server accepts [Dynamic Client Registration](https://datatracker.ietf.org/doc/html/rfc7591): 24 of the 45 OAuth catalog entries, such as Notion, Linear, Atlassian, GitLab, Cloudflare, Stripe and Figma | Every OAuth server; required for GitHub, Google, Microsoft, Slack, Asana, Render, Box and HubSpot |
| **Redirect URI** | Registered for you | Register the value the form shows with the vendor |

The [catalog list](../default-mcp-catalog/index.md#automatic-oauth-client) says which entries register automatically.

**Connect a server**

1. Open the server and click **Save & Connect**. With a blank Client ID, the playground first registers itself with the server's authorization server. The form then shows *"Registered automatically with https://mcp.notion.com as client ... on ..."*, the sidebar dot turns yellow, and **Authorize** is enabled.
2. Click **Authorize**. The vendor's sign-in page opens in a new browser tab.
3. Sign in and approve. The tab returns to the playground, shows *Authorization complete* and closes (or goes back to the MCP Server page). The playground exchanges the code for a token and connects.
4. Reload the MCP Server page if the dot is still yellow; the page you started from does not update by itself. The dot turns green and the Inspector lists the server's tools.

Finish the vendor page in one go. Consent pages expire after a few minutes, and a page left open, or submitted twice, ends in an error at the vendor ("CSRF token mismatch", "This authorization expired or was already used"). Click **Authorize** again for a fresh page. While any server waits for sign-in, the Home dashboard shows an awaiting-auth count.

After that, tokens refresh on their own and survive restarts, as long as the vendor keeps accepting the refresh.

**Fields**

- **Client ID** - blank for automatic registration. For your own app, enter its ID, or a `${ENV_VAR}` placeholder such as the `*_OAUTH_CLIENT_ID` variable a catalog card lists.
- **Issuer URI** - the authorization server; its `.well-known` metadata supplies the authorization and token endpoints. With a blank Client ID you can leave it empty, and the playground uses the authorization server the MCP server names.
- **Scopes** - comma separated. Leave blank for the vendor's default; with automatic registration a blank field asks for the scope the server names when it refuses the first unauthenticated request, or for none.
- **Advanced** - authorization and token endpoints for servers without discovery (both or neither), a **Client secret** (accepts `${ENV_VAR}`), and the client authentication method.
- **Registration status** *(blank Client ID)* - the authorization server and client ID, with **Register again**, which drops that client and its token and registers a new one; then click **Authorize** again.
- **Redirect URI** *(with a Client ID)* - the callback to register with the vendor: `http://localhost:<port>/login/oauth2/code/<registration-id>`.

![The OAuth section of a Notion connection after automatic registration: blank Client ID, the Issuer URI https://mcp.notion.com, the line Registered automatically with https://mcp.notion.com as client ... with Register again, then Authorize and the connect buttons](../../assets/images/mcp-server/oauth-registered.png){ loading=lazy }

Saving checks the fields first. A Client ID needs an Issuer URI or both endpoints; otherwise saving stops with *"Please correct the OAuth fields before saving."* and the **Authorization endpoint** field under **Advanced** reads *"With a Client ID, provide either Issuer URI, or both Authorization and Token URIs. Leave Client ID blank to register automatically."* A blank Client ID against a server without registration fails with *"Failed to connect : ... does not support automatic client registration. Register an OAuth app with the vendor and enter its Client ID."* and saves nothing.

??? note "How automatic registration works"

    On **Save & Connect** the playground sends an unauthenticated request to the MCP server. From the `401` response and the server's protected resource metadata ([RFC 9728](https://datatracker.ietf.org/doc/html/rfc9728)) it learns the authorization server, checks that the metadata belongs to this server's URL, reads the authorization server's metadata, and registers a client there. It asks for a public client with PKCE; when the server only offers clients with a secret, it takes `client_secret_basic` or `client_secret_post` and still uses PKCE. An OAuth endpoint on this machine is refused when a remote server names it; enter the Issuer URI yourself to allow that.

    The registered redirect URIs are `http://localhost:<port>/login/oauth2/code/<registration-id>` and the same path on `127.0.0.1`, so the app works on either host. A different port registers a new client on the next connect. These URIs assume your browser reaches the app on that host and port: behind a reverse proxy, a remapped Docker port or another host name the vendor rejects the redirect, so use your own OAuth app there. Every authorization, token and refresh request carries the MCP server URL as the `resource` parameter ([RFC 8707](https://datatracker.ietf.org/doc/html/rfc8707)), as the MCP authorization spec requires.

    The client is stored encrypted under `<home>/mcp/oauth-clients/` and tokens under `<home>/mcp/oauth-tokens/`. The key comes from a per-install salt, the host name and `user.home`, so copied files do not open on another machine. Deleting the server deletes this client and its token; the registration at the vendor stays, and you can revoke the app there.

## Manage a connection

The buttons under the form:

- **Save & Connect** - connects with the form's settings and saves them. If the connection fails, the error is shown and nothing is saved. A server at risk level L4 or L5, which includes every host the catalog does not know, first asks for confirmation in a **High risk server** dialog.
- **Test Connection** - connects a temporary client, runs `initialize` and `tools/list`, reports *"Connection OK - discovered N tool(s)."* and closes it. The saved connection is not touched, so chat keeps its tools while you try a change. An OAuth server that is not signed in yet answers that sign-in comes first: Save & Connect, then Authorize.
- **Reconnect** *(saved servers)* - starts the saved connection again without editing it, for example after the upstream was down or after you set a missing variable and restarted. The notification gives the tool count, the error, the missing variables, or that sign-in is still pending.
- **Delete Selected MCP Server** *(header)* - asks for confirmation, then removes the server, its stored OAuth token and, with automatic registration, its client.

## Connection risk preview { #connection-risk-preview }

The form shows a live **risk chip** beside the transport selector. It updates as you edit, before you save, and follows the [MCP server risk rubric](../../mcp-server-safety.md): four axes (transport, auth, trust, documentation) scored into `L0`-`L5`, with floor rules that go straight to **L5 - Critical**.

![The DeepWiki connection form - the green Server: L1 - Safe chip sits beside the Transport type radios, above the URL and Headers fields](../../assets/images/mcp-server/connection-form.png){ loading=lazy }

A vendor-official catalog entry over HTTPS scores low:

![Risk preview chip reading Server: L1 - Safe next to the transport radios](../../assets/images/mcp-server/risk-preview-safe.png){ loading=lazy }

An unknown public URL without auth hits the `no-auth-unknown` floor and turns red; add auth or check the host before connecting:

![Risk preview chip reading Server: L5 - Critical with floor no-auth-unknown](../../assets/images/mcp-server/risk-preview-critical.png){ loading=lazy }

The built-in server always shows **L0 - Verified**. Axis scoring, floors, the description poisoning scan and the fingerprint ledger are on [MCP Server Safety](../../mcp-server-safety.md).

## MCP Inspector { #mcp-inspector }

Once a server is connected, the **MCP Inspector** below the form calls each primitive directly, outside chat. Its eight tabs cover what the server offers (Tools, Resources, Prompts, Ping, Notifications) and what it can ask of the playground (Roots, Sampling, Elicitation). Until the server connects, the Inspector shows a hint instead. See [MCP Inspector](inspector.md) for each tab.

## Re-publish external tools - the MCP Server Proxy { #expose-external-tools }

The **gear icon** in the `MCP Server Info` header opens the **Built-in MCP Server** drawer. **Authentication** switches the built-in server between **None** and **Bearer token**, applied without a restart ([Require a bearer token](../../getting-started/external-connections.md#bearer-token)). **Composed Tools** re-publishes the tools you pick from your external servers on the built-in server, so Agentic Chat and external `/mcp` clients reach them on one endpoint, each with a risk level, optional HITL approval, logging and secret masking.

The [MCP Server Proxy](proxy.md) page covers the risk cap, per-tool HITL, aliases and description overrides, and the poisoning and shadowing checks.

## Ship tools as a standalone server - Shipyard { #shipyard }

!!! info "The architecture behind this section"
    [Shipyard Architecture](../../shipyard-architecture.md) describes the bundle contract, the three contributions that write it, what the container checks before it serves, and how **Out of date** is computed. This section is the operator's view of the same thing.

The **Shipyard** tab composes Local Pass tools from Tool Studio into a **self-contained MCP server bundle** that is yours to build, run and publish anywhere. You pick what the server exposes, **Ship** writes the bundle, **Run** starts it on a Docker engine, and from then on you connect to it, hand it to an AI client, or open its own screens.

```mermaid
flowchart LR
    subgraph PICK["Pick what the server exposes"]
        TOOLS["Your tools<br/>Tool Studio Local Pass"]
        BUILTIN["Built-in tools"]
        PROXIED["Proxied tools<br/>MCP Server Proxy"]
        KNOW["Knowledge<br/>RAG pipelines and documents"]
    end
    SHIP["Ship<br/>writes the bundle to<br/>&lt;home&gt;/mcp/bundles/&lt;name&gt;/"]
    PUB["Publish to the MCP Registry<br/>commands you run yourself"]
    subgraph TARGET["Run on a target"]
        LOCAL["local<br/>this machine's Docker"]
        REMOTE["Remote Docker engine<br/>ssh:// or tcp://"]
    end
    TEST["Test connection"]
    ADD["Add to this app"]
    AI["Add to AI"]
    CONSOLE["Open console<br/>the server's own screens"]
    TOOLS & BUILTIN & PROXIED & KNOW --> SHIP
    SHIP -- "Run" --> LOCAL & REMOTE
    SHIP -. "no Docker needed" .-> PUB
    TARGET --> TEST
    TARGET --> ADD
    TARGET --> AI
    TARGET --> CONSOLE
```

You can open the ship flow from four places:

- the **Shipyard** tab;
- **Ship MCP Server** in the header of **Tool Studio**, which preselects the tool that is open;
- **Ship MCP Server** in the header of **MCP Server**, which preselects the tools the built-in server exposes right now;
- the **Ship** button in the Pipeline Studio summary bar, which preselects that pipeline as a knowledge source and carries your last test question into the Try panel.

### What a bundle is made of

The bundle is written under `<home>/mcp/bundles/<name>/` and holds:

- a `saip-bundle.json` manifest;
- the tool subset it needs;
- a `Dockerfile` with its `.dockerignore`;
- `compose.yaml` and `README.md`;
- a starter `server.json` for the official MCP Registry.

### Docker and when you need it

**Docker is required only to run a bundle from inside the app.** Everything else works without it:

| Step | Needs Docker |
|------|--------------|
| Compose tools, name the server, **Ship** the bundle | no |
| Inspect the Tools / Publish / Files tabs, copy the registry commands | no |
| Publish the image and the `server.json` to the MCP Registry | no, you run those commands yourself |
| **Run**, and the Test connection / Add to this app / Logs / Stop actions that follow it | yes |

When the Docker CLI is missing, the server page says so in its status chip and disables the primary action, pointing at the bundle's `README.md` for the equivalent manual commands.

When the Docker engine of the server's target is down, the chip says so and the run dialog lets you pick another target.

The app looks for the `docker` binary on `PATH` first and falls back to the standard Docker Desktop install locations, so a packaged desktop app still finds it when it is launched without a login shell.

### What goes in

The ship flow shows one table of every tool the server will expose, exactly as MCP clients will see it: its kind, name, description and risk. The kinds are **Tool**, **Built-in**, **Proxied** and **Knowledge**.

- Add to the table with **+ Your tools** (Local Pass tools from Tool Studio), **+ Built-in**, **+ Proxied** and **+ Knowledge**.
- Remove a row with its close button.
- Two tools with the same name block shipping, whatever their kinds.
- So does a server name that differs from an existing server only in letter case or a `.`, because both would use the same folder, image and container. Shipping under exactly the same name replaces that server's bundle.

The preview on the right lists what the server **needs at run time**: models, upstream servers and environment variables.

### Proxied tools

A server can also carry external tools composed in the [MCP Server Proxy](proxy.md) drawer. **+ Proxied** lists the current composition, and each added tool keeps its alias, description override and HITL flag.

The bundle copies the connection file of every upstream those tools need into `home/mcp/save/`. The container connects to those upstreams on start and re-publishes their tools under the same risk cap.

A shipped server speaks Streamable HTTP and stdio, but its upstreams must be Streamable HTTP. Shipping is blocked for:

- stdio and SSE upstreams;
- OAuth upstreams, because their tokens stay on this machine;
- literal secrets in an upstream's headers or URL.

`${ENV_VAR}` references become required environment variables, like a tool's.

### Knowledge { #shipyard-knowledge }

A server can also search a snapshot of your RAG sources. **+ Knowledge** lists the same sources Agentic Chat can pick, pipelines and documents alike.

**Suggest** picks a set for you: one tool per pipeline that scopes documents, plus the all-documents pipeline (or the documents themselves) for what no pipeline covers, with unique names you can still edit.

Each source ships as a retrieval-only tool:

- It is named `search_<source>`; the name, its description and the default `top_k` are editable.
- It takes `query` and an optional `top_k` (1-20).
- It returns the most relevant excerpts with their source document and similarity score, as text and as structured content.

The bundle carries the pipeline frozen as configured, the documents' chunks and their vectors, so the server needs no re-indexing. Knowledge tools search the documents and vectors a pipeline or document had when the server was shipped.

The server does need the embedding model that indexed them. Shipyard derives it from this app and shows it under **Needs at run time**; an Ollama model is reached through `host.docker.internal` like a chat model. A pipeline with LLM stages before retrieval (rewrite, translate, multi-query) also needs the chat model chosen under Advanced.

In the ship flow, expand a knowledge row to rename it, set its default `top_k` and **Try** a search; the excerpts are exactly what the shipped `search_` tool returns. On a running server the **Tools** tab has a **Try** button per tool that calls it through the container.

The snapshot does not hide what changed. Editing a pipeline or re-indexing a document marks the server **Out of date**, and the server page's **Knowledge** tab lists what each tool searches. When documents are re-embedded, deleted or added after shipping, the **Out of date** banner sums it up per tool ("1 re-embedded, 1 deleted, 1 added"), and **Review changes** opens the Knowledge tab, where each document carries its status and the vector dump size is shown.

### Servers declared in configuration

Every server can also be declared in configuration or environment variables instead of the UI. The app writes those bundles at startup and marks them **Managed by configuration**.

- A declared server that could not be exported, for example because a named tool does not exist yet, stays in the sidebar with the reason.
- `auto-run` starts a declared server right after its bundle is written.
- The Docker binary and the base image are configurable too.

See [Configuration → Shipyard](../../getting-started/configuration.md#shipyard).

### Where it runs - targets

A server runs on a **target**: a Docker engine. `local` is built in and is the Docker this machine's CLI uses.

**Targets** in the Shipyard header lists the others and adds remote ones. Give a name and a Docker host (`ssh://user@host` or `tcp://host:2376`, the same value as `DOCKER_HOST`), and optionally the public host clients should connect to. Docker contexts with a remote endpoint appear on their own, and targets can be declared in configuration.

The app stores no keys: `ssh://` goes through your ssh-agent and `~/.ssh/config`, and TLS stays in the docker context. Kubernetes is planned as another kind of target.

The run dialog picks the target, checks that its Docker answers, and shows what changes there:

- The bundle folder is sent as build context and the image is built on that engine, which must be able to pull the base image.
- `host.docker.internal` means that machine, so an Ollama model is looked up there.
- A proxied upstream at `localhost` or `127.0.0.1` is written into the bundle as `host.docker.internal`, because inside the container `localhost` would be the container itself. The dialog names each such upstream.
- A server on a remote target must require a bearer token, because its port is published on that host. The dialog generates one.
- The token and the container's Ollama endpoint can also come from this app's configuration (`SAIP_MCP_AUTH_TOKEN`, `SAIP_OLLAMA_BASE_URL`); the dialog then shows them read-only.

Each server remembers the target it last ran on. Its status, Stop, Logs, connection snippets, deep links, Test connection and Add to this app all use that target's address.

### After Run: the token and the connection

The app keeps the token a server was started with in memory, and after a restart it reads it back from the running container, so you never type it twice. **Test connection**, **Try**, **Open console**, the snippets and **Add to AI** all fill it in.

The **Bearer token** row of the Connect section shows it as `••••••••`:

- **Show token** reveals it there and in the snippets.
- **Copy token** puts the token alone on the clipboard without showing it.
- **Copy** above a snippet copies the full snippet either way.

**Add to this app** saves a connection with the token in its `Authorization` header, encrypted on disk like any secret you type. Running the server again with a new token updates that connection. A connection whose header reads the token from `${ENV_VAR}`, or that points at another address, is left alone.

### How a shipped server runs

There is one image per server, `saip-mcp/<name>:<version>`, built from the bundle on top of the base image. **Run** and the stdio snippet use that image. The publish command builds the same bundle again under your registry name with the ownership label the MCP Registry checks, so what you tested is what you ship.

The image carries the app's screens too, and a shipped server keeps them on: open `http://<host>:<port>/` to look at a running server's Inspector, tools and logs in a browser. Set `SPRING_AI_PLAYGROUND_UI_ENABLED=false` in the container's environment for a headless server that answers only MCP and the actuator endpoints.

A client never sees a tool that is not in the bundle:

- Over stdio the server answers the client's first request only after every tool is registered, and it exits when the client closes its stdin.
- Over HTTP, `/mcp` answers `503` with a `Retry-After` header until then.

The bundle is copied into the image under `/opt/saip-bundle` and every start serves a fresh copy of it. A run never writes into the bundle, and the manifest's file hashes are checked on every start.

### Open the console { #console }

A running server's screens are its *console*: the same Home, Tool Studio, MCP Server (with the Inspector), Vector Database, Agentic Chat and Observability pages, served by that server for itself. [Tutorial 25](../../tutorials/25-manage-a-shipped-server.md) walks through it.

You open it from four places:

- **Open console** next to **Connect** on the server page;
- the **Console** row of the Connect section, which shows the address and whether the screens are locked;
- the icon on each card in the server list, whose dot turns green once the console can be opened;
- the **Instances** menu beside the app title, which appears once a server has been shipped and lists this app and every shipped server with its address and state.

Each of them is a plain link to `/ui/console/<name>` on this app, which checks the container, unlocks the screens for you and redirects. So it opens in a new tab like any link; the desktop app opens a window of its own for each server, titled after it.

For a server started with a bearer token, the unlock is a handoff between this app and the server. The token stays in the app, and the browser only ever carries a one-time code:

```mermaid
sequenceDiagram
    autonumber
    participant B as Browser
    participant A as This app
    participant S as Shipped server
    B->>A: GET /ui/console/unit-desk
    A->>S: GET /actuator/bundle (running? screens locked?)
    A->>S: POST /ui/handoff, Authorization: Bearer token, {backUrl}
    Note over S: issue a code, valid once for 60 s
    S-->>A: {code, url, expiresInSeconds: 60}
    A-->>B: 302 to http://host:port/ui/enter?code=...
    B->>S: GET /ui/enter?code=...
    alt code unused and younger than 60 s
        Note over S: redeem the code, open a session in memory
        S-->>B: 302 to /, Set-Cookie saip-ui-unit-desk
        B->>S: GET / with the cookie: the screens open
    else code used already or expired
        S-->>B: 401, the token page
    end
```

If the server does not answer the handoff, for example because its token differs from the one the app remembers, `/ui/console/<name>` answers with an error page instead of redirecting; see [When there is no link, or the token page appears](#console-no-link).

The console tells you where you are:

- the window title reads *server · page*;
- the top-left title is the server's name with *Shipyard server* and, when the server knows it, its target under it;
- the navigation bar is tinted;
- Home says it was shipped from this app;
- the Shipyard tab and every **Ship** button are gone, because a shipped server cannot ship servers of its own.

**Back to Spring AI Playground** in that title block returns to this app when the console was opened from it. A server without a token offers the way back only to an app on the same machine, and a link handed out by an AI client has no way back.

![The unit-desk console on its Home page: the title block reads unit-desk, Shipyard server and local, Back to Spring AI Playground and Lock screens beside it, a tinted navigation bar without a Shipyard tab, and the page saying it was shipped from Spring AI Playground as the MCP server unit-desk on target local](../../assets/images/tutorials/tutorial-25-console.png){ loading=lazy }

### Locked screens

A server started with a bearer token locks its screens with the same token. **Open console** unlocks them for you through a one-time code that works once within 60 seconds and never carries the token itself. Opened any other way, they show a *token page* that asks for the token.

They lock again:

- after 30 minutes without activity, or after 8 hours;
- when you click **Lock screens**;
- when the token changes;
- when the container restarts, because unlocked sessions live in memory.

A server without a token keeps its screens open to anyone who can reach the port, as `/mcp` is. See [`spring.ai.playground.ui.access`](../../getting-started/configuration.md#server) to lock or open the screens explicitly.

![The token page of unit-desk: it says this is a Shipyard server shipped from Spring AI Playground, that its screens are locked with the bearer token the server was started with, a Bearer token field and an Unlock screens button](../../assets/images/tutorials/tutorial-25-token-page.png){ loading=lazy }

### When there is no link, or the token page appears { #console-no-link }

| What you see | Why, and what to do |
|---|---|
| *No link* | The reason is the tooltip of the greyed link: the server is not running (**Run the server first**), the container is still starting, the server is `stdio` only (no HTTP port), or it runs headless (`SPRING_AI_PLAYGROUND_UI_ENABLED=false`). |
| *The token page* | You opened the console address directly instead of through this app, the link was used already or is older than 60 seconds, the screens locked again, the container restarted, or this app could not read the server's token from its container. Paste the token the server was started with; the page returns you to the address you asked for, deep links included. Five wrong tokens from one address lock that address out for a minute, and the next attempts answer `429` even with the right token. |
| *"status unread"* | The app could not read the server's status just now (a slow start, or a token that differs from the one the app remembers), so the link opens the plain address and the server asks for its token if it is locked. |
| *"older image"* | The server's image predates the console. It still opens, without the lock, the banner or the way back; ship it again on a current image to get them. Such a server still uses the plain `JSESSIONID` cookie, so on this machine the app opens it under the other loopback name (`127.0.0.1` when you browse the app on `localhost`, and the reverse) to keep the two sessions apart. |
| *A page from this app with status `409` or `404`* | `/ui/console/<name>` could not open the console. The page gives the reason (not running, or the server did not answer the unlock request) and a link back to Shipyard. |

### Before you expose a server beyond this machine

- **Cookies are per server, not per port.** Every server uses cookie names of its own (`saip-ui-<name>`, `JSESSIONID-<name>`), so the consoles of several servers and this app can be open side by side on one host without overwriting each other. Browsers still send one host's cookies to every port on it, so run only servers you trust on one hostname.
- **The console link is plain HTTP.** It uses the address Shipyard knows, plain `http://<host>:<port>`. On a remote target the token typed on the token page, the one-time code and the session cookie cross the network unencrypted unless you put TLS in front of the server. The cookie is marked `Secure` behind a proxy that sends `X-Forwarded-Proto: https`.
- **The port is published everywhere.** Docker publishes the port on every interface of its host, and a server without a token is open there.
- **This app's screens open the consoles.** By default this app's own screens are not locked, so anyone who can reach it can open the consoles of its servers through `/ui/console/<name>`. Keep the app on this machine or a network you trust, or lock the app's own screens with `spring.ai.playground.ui.access=token`, which locks that link too.
- **The attempt limit counts per client address**, so everyone behind one proxy shares a count.

[`saip_shipyard_console`](management-tools.md) hands the same link to an AI client.

### When a server does not start

A problem inside the bundle or its configuration stops the server from starting:

- a changed file;
- a missing required environment variable;
- a model provider or model name other than the one the bundle was built with.

A problem outside it does not. When an upstream server or a model endpoint is unreachable, the server starts, the tools that need it stay unavailable, and the connection is retried every 30 seconds.

- Proxied tools of an unreachable upstream are withdrawn from `tools/list` until it answers again, so clients never see a tool they cannot call.
- The server page shows it in the status chip (**Running on :18282 · 1 unavailable**) and lists which tools are affected.

An Ollama model is reached through `host.docker.internal`. The run dialog checks that Ollama answers and that the model is pulled before you start; on a remote target it tries the target's address and otherwise leaves the check to the running server. The container never pulls a model itself: a missing model is reported as unavailable until you pull it.

### Out of date

A bundle is a snapshot. When a tool it ships is edited or deleted in Tool Studio, or an upstream connection it copied changes, the server page shows **Out of date** with the sources that changed and a **Rebuild** button. Knowledge changes show up the same way; see [Knowledge](#shipyard-knowledge). A server declared in configuration is rebuilt on the next start instead.

Stop the container first: while it runs, the banner says so, **Rebuild** stays disabled and **Delete** refuses. Once it is stopped, **Delete** asks for confirmation.

## Getting started

1. **Pick a server** - click a catalog entry under **Inactive MCP**, or **Add Custom Server**.
2. **Fill in what is yours** - API keys as `${VAR}` placeholders, a tenant ID, or nothing for automatic OAuth. Watch the [risk chip](#connection-risk-preview).
3. **Test Connection** - optional; checks `initialize` and `tools/list` without touching the saved connection.
4. **Save & Connect** - the server moves to **Active MCP**. A green dot means connected.
5. **Sign in** - for OAuth servers, click **Authorize** and approve once (yellow dot until then).
6. **Inspect** - run its tools and read its resources in the [MCP Inspector](inspector.md).
7. **Re-publish (optional)** - pick tools in the [Composed Tools](#expose-external-tools) drawer to put them on the built-in server.
8. **Use it in chat** - select the server in Agentic Chat.

## Relationship to Tool Studio

Tool Studio and this screen form one loop: Tool Studio creates or edits a tool, the built-in MCP server publishes it (the **Built-in MCP** row), the Inspector checks its schema and behavior, and Agentic Chat calls it. Both screens use the same sidebar, with the same search, Categories and Tags filters; see [Tool Studio](../tool-studio/index.md).

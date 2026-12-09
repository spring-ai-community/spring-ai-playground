videos: ep7
description: Tutorial 2 - connect an external MCP server by hand or from the catalog, sign in to an OAuth server without registering your own app, and check its tools in the Inspector before chat relies on them.

# Tutorial 2 - Connect an External MCP Server

**Time** 10 min · **Difficulty** ★★☆ · **Surfaces** MCP Server

!!! abstract "Goal"
    Connect an external MCP server, add the authentication it needs (an API key header or an OAuth sign-in), check its tools in the Inspector, and run one directly, *before* a model calls it from chat.

!!! tip "Shortcut - use the catalog"
    The playground ships 61 preset connections (Gmail, Notion, Slack, GitHub, Linear, Atlassian, Stripe, BigQuery, MCP Everything, ...) under the sidebar's **Inactive MCP** section. Click one and the form fills in the transport, URL or stdio command, OAuth settings and `${ENV_VAR}` placeholders; you add only your own key and click **Save & Connect**. See the [Default MCP Servers directory](../features/default-mcp-catalog/index.md) for the list. For a server that is not in the catalog, [MCP Registry Search](../features/mcp-server/registry.md) can fill in the form from the official registry, and Part 1 below adds one by hand; Part 2 uses a catalog entry.

## Part 1 - Add a server by hand

1. Open **MCP Server** and click **Add Custom Server** in the header. (**Find in the MCP Registry**, the field in the sidebar, adds a server from the registry instead: it waits under **Inactive MCP** with this form filled in.)
2. Pick the transport. **Streamable HTTP** is the usual choice for remote servers; **STDIO** starts a local process; **SSE** is for older servers.
3. Enter a name, category, optional tags and the connection details. A name with a space is rejected with `Server name cannot contain spaces`, and **Save & Connect** stays disabled until you fix it. If the server URL already has a path, such as `https://mcp.example.com/v1/mcp`, leave **Endpoint** blank.

![New MCP connection form - the 3-layer sidebar, transport radios with the server risk chip, URL and Endpoint fields, the Headers section, and the connect buttons](../assets/images/tutorials/tutorial-2-connection-form.png)
*① the sidebar: **BUILT-IN MCP**, **ACTIVE MCP** and **INACTIVE MCP** under the `MCP Server Connections (N)` header, with search and Categories / Tags filters and the **Find in the MCP Registry** field. ② the transport radios, with the **server risk chip** beside them; an unsaved server you typed yourself starts at `Server: L5 - Critical`. ③ **URL** and **Endpoint**, both accepting `${ENV_VAR}` (STDIO shows a command and arguments instead). ④ **Headers**, where values like `${MY_API_KEY}` resolve from the environment at connect time. ⑤ **Save & Connect** saves and connects; **Test Connection** tries the settings with a temporary client. Until the server connects, the **MCP Inspector** below shows only a hint.*

### Add an API key header

Many remote servers want an API key or a bearer token. Pick a template from **Insert auth header preset...** instead of typing the header name, or click **+** for a blank row. A preset fills an empty row, or adds one.

![Auth header preset dropdown with the three built-in templates and the add-row button](../assets/images/tutorials/tutorial-2-auth-preset.png)
*① **Insert auth header preset...** adds a templated row. ② **+** adds a blank row. ③ **Authorization (Bearer Token)** - `Authorization: Bearer <value>`. ④ **Authorization (Basic Auth)** - a base64 `user:pass` value. ⑤ **API Key Header** - a custom header such as `X-API-Key`.*

!!! tip "Keep secrets out of the form"
    Set the key in your shell or in the desktop launcher's **Environment Variables**, then write `${MY_API_KEY}` in the header value. The saved connection keeps only the placeholder; the key is read when the server connects. STDIO **Environment variables** rows work the same way. If the variable is not set, the server is saved but not connected, and the notification names the variable to set.

4. Click **Test Connection** to try the settings. *"Connection OK - discovered N tool(s)."* means the server answered `initialize` and `tools/list`.
5. Click **Save & Connect**. A server on a host the catalog does not know scores L5, so a **High risk server (L5)** dialog asks first; click **I understand, proceed**. The server moves to **Active MCP**, and its dot turns green once it answers. If the connection fails, the error is shown and nothing is saved.

## Part 2 - Sign in to an OAuth server

Servers such as Notion, Linear, Atlassian, Google or Slack sign you in with OAuth instead of a key. The playground needs an OAuth client at the vendor; for 24 of the catalog's OAuth servers it registers that client itself, so you only sign in. This part uses **Notion**.

6. Type `notion` in the sidebar search and click **Notion** under **Inactive MCP**. The form opens with **Use OAuth 2.1 authorization** ticked, **Client ID** blank, and the issuer `https://mcp.notion.com`.

![OAuth 2.1 sub-form for the Notion catalog entry - Client ID left blank for automatic registration, the Issuer URI, Scopes, the Advanced group, the not-registered-yet status and the disabled Authorize button](../assets/images/tutorials/tutorial-2-oauth-subform.png)
*From top to bottom: **Use OAuth 2.1 authorization** switches the sub-form on; **Client ID** blank means automatic registration; **Issuer URI** is Notion's authorization server; **Scopes** blank asks for the vendor's default; **Advanced** holds manual endpoints and a client secret for servers without discovery; the status line says the client is not registered yet, so **Authorize** is still disabled.*

7. Click **Save & Connect**. The playground registers itself with Notion. The status line changes to *"Registered automatically with https://mcp.notion.com as client ... on ..."*, the sidebar dot turns yellow (waiting for sign-in), and **Authorize** is enabled.
8. Click **Authorize**. Notion's sign-in page opens in a new browser tab. Sign in and approve access.
9. The tab shows *Authorization complete* and closes. Reload the MCP Server page: the Notion dot is green and the Inspector lists its tools.

!!! warning "Finish the sign-in page in one go"
    Vendor consent pages expire after a few minutes. A page left open too long, or approved twice, fails at the vendor with an error such as "CSRF token mismatch" or "This authorization expired or was already used". Close it and click **Authorize** again for a fresh page.

From now on the token refreshes by itself and survives restarts. If you ever need a new client, for example after revoking the app at the vendor, click **Register again** beside the status line and then **Authorize**.

!!! info "Servers that need your own OAuth app"
    Google, Microsoft, Slack, Asana, Render, Box and HubSpot do not let apps register themselves. For those, register an OAuth app in the vendor's developer console, add the **Redirect URI** the form shows once a Client ID is filled in (`http://localhost:<port>/login/oauth2/code/<registration-id>`), and put its client ID in the environment variable the catalog card lists, such as `${GOOGLE_DRIVE_OAUTH_CLIENT_ID}`. Saving one of these servers with a blank Client ID tells you so. The [catalog](../features/default-mcp-catalog/index.md#automatic-oauth-client) lists which entries register automatically.

## Part 3 - Check it in the Inspector

10. With the server connected, scroll to **MCP Inspector**. Its tabs show what the server offers and what it can ask of the playground.

![Inspector tab strip - Tools, Resources, Prompts, Ping, Notifications, Roots, Sampling, Elicitation](../assets/images/tutorials/tutorial-2-inspector-tabs.png)

The eight tabs split into **server primitives** (Tools, Resources, Prompts, Ping, Notifications) and **client primitives** the server can call back into (Roots, Sampling, Elicitation). For using a server's tools in chat, Tools and Resources are what you need; the rest helps when you build or debug a server.

11. Open **Tools**. Each tool is a card with its description, a **risk chip** (L0-L5), inputs typed from its JSON Schema, and a play button that calls it through the live connection.

![Tools tab with the new card layout - search, run, schema-typed inputs](../assets/images/tutorials/tutorial-2-inspector-tools.png)
*Here with the catalog's **DeepWiki** entry. ① Tools, the default tab. ② all eight tabs. ③ search by name or description; the count beside it (`3 tools`) is the server's total. ④ the play button calls the tool through the real connection. ⑤ the tool name and its risk chip; DeepWiki's tools score `L2 - Low`. ⑥ inputs rendered from the schema, required ones marked with `•`.*

12. Fill in the required inputs and click play. The result appears in the card: a status line (OK or ERROR, time, timestamp), **REQUEST**, **RESPONSE**, and a **Raw** toggle for the JSON-RPC envelope. **Copy** takes the response; the dismiss button clears it.

!!! tip "Test here, not in chat"
    A tool that fails in the Inspector also fails in Agentic Chat, where the error is buried in the agent's reasoning. Run each new tool here once before a model calls it.

## Part 4 - Re-publish its tools (optional)

You can put selected tools of a connected server on the playground's *built-in* MCP server, next to your Tool Studio tools, so chat and external `/mcp` clients reach them on one endpoint.

13. Click the **gear icon** in the `MCP Server Info` header. The **Built-in MCP Server** drawer lists **Connect an AI app** with its **Add to AI** button first, then **Authentication** and **AI management**; scroll to **Composed Tools**, the last section. Choose what the built-in server exposes (`Both built-in and composed` by default), set **Max risk to expose**, optionally tick **Mark all selected tools for human review (HITL, -1 risk band)**, then expand a server and tick its tools.

![Built-in MCP Server drawer - Connect an AI app with the Add to AI button on top, then Authentication, AI management and Composed Tools with the max-risk cap, HITL toggle, the composed-tools summary, and each connected server row with its risk chip and exposed count](../assets/images/mcp-server/expose-tools-drawer.png)

14. Each tool shows its risk chip; rename the alias or edit the description inline if you like. Ticking **HITL** on a tool lowers its effective risk by one band (`HITL -1`).

![DeepWiki expanded - read_wiki_structure shows L1 - Safe with a HITL -1 badge and a ticked HITL box; read_wiki_contents and ask_wiki_question stay L2 - Low](../assets/images/mcp-server/expose-tools-hitl.png)

15. Click **Apply**. The tools join the built-in server. See [MCP Server → Re-publish external tools](../features/mcp-server/index.md#expose-external-tools) for the rules and risk math.

## Next steps

- [MCP Server](../features/mcp-server/index.md) - every field, button and status on this screen
- [Default MCP Servers](../features/default-mcp-catalog/index.md) - the 61 catalog entries and their auth
- [Tutorial 9 - MCP Everything](9-mcp-everything.md) - try every MCP primitive against a reference server

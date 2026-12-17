---
description: MCP Registry search - find servers in the official MCP Registry from the MCP Server screen, add a remote address or a local npm, PyPI or Docker package to the playground, and see its risk level before it connects.
---

# MCP Registry Search

**Where:** top navigation → **MCP Server** → the sidebar's **Find in the MCP Registry** field, under the filters.

The playground ships its own [catalog](../default-mcp-catalog/index.md) of servers it vouches for. For everything else, this search reads the [official MCP Registry](https://registry.modelcontextprotocol.io), and the entry you pick waits under **Inactive MCP → From MCP Registry** with a filled-in connection form.

The two lists have different jobs:

| | Playground catalog | MCP Registry |
|---|---|---|
| Who chose the entries | The playground, one by one | Anyone who publishes a `server.json` |
| What it means | Trusted: a low risk level by default | Available: you decide whether to trust it |
| Works offline | Yes | No, it is searched live |

## Search and add

1. Type at least three characters of a server name in the sidebar field and press **Enter** or click the search button. The dialog opens with the results; you can search again inside it. The registry searches names only, not descriptions. A search reads up to 40 entries, so type more of the name when yours is missing.
2. Read the card: its title, its registry name and version, and its description. A server whose address is one of the catalog's is marked **Playground catalog** and listed first. One that is served from the domain its registry namespace was verified for (`com.acme/...` on `*.acme.com`) is marked **Served from the publisher's domain**.
3. When an entry offers several ways to connect, pick one in the list on the card.
4. Click **Add to this app**. The dialog closes, the server joins **Inactive MCP → From MCP Registry**, and its connection form opens, filled in. Nothing is connected yet.
5. Check the [risk level](index.md#connection-risk-preview) next to **Transport type**, fill in what is yours, and click **Save & Connect**. The server moves to **Active MCP**.

An entry under **From MCP Registry** is kept in `<app-home>/mcp/registry-picks.json`, so it is still there after a restart. To drop one without connecting it, select it and click the **x** next to **MCP Server Connections**, then **Remove**. Adding the same address again selects the entry already there; a catalog address selects the catalog server where it is, in **Active MCP** or **Inactive MCP**. A server you have already connected is not added twice: its entry in **Active MCP** is selected instead. The match goes by transport and address, or by the command for a local package, so a server you renamed is found too.

![The Find in the MCP Registry dialog after searching notion: com.notion/mcp marked Playground catalog first, ai.smithery/smithery-notion marked Served from the publisher's domain, and an npm package entry naming the environment variable it needs; each card has a connection picker and Add to this app](../../assets/images/tutorials/tutorial-28-registry-results.png){ loading=lazy }

When the address you pick is one of the catalog's, the catalog entry under **Inactive MCP** opens, with the catalog's own settings (OAuth defaults, category, tags), not the registry's. The whole address has to match, not only the host: a read-only address, or another server on the same host, keeps the address you picked.

!!! warning "A registry entry is not a recommendation"
    The registry verifies who owns a namespace, not what a server does. The same product often appears several times: once from its vendor and again from third-party proxies. Read the registry name and the address before you connect. A server at an address the catalog does not know starts at a high risk level, and **Save & Connect** asks you to confirm. The risk level goes by the whole address, so another server on a catalog host does not get the catalog's low level.

## What an entry becomes

An MCP client that runs as a web page in a browser can only open remote servers. The playground runs on your computer, so it also starts local packages.

| Registry entry | Connection in the playground |
|---|---|
| Remote, `streamable-http` | Streamable HTTP with the registry's address |
| Remote, `sse` | SSE, with the path of the address as the SSE endpoint |
| Package, `npm` | stdio: `npx -y <package>@<version>` (`npx.cmd` on Windows) |
| Package, `pypi` | stdio: `uvx <package>@<version>` |
| Package, `oci` | stdio: `docker run -i --rm <image>:<version>`. Only `-e`, `--env`, `-i`, `--interactive`, `-t`, `--tty`, `--rm` and `--init` are passed on, and they must come before the entry's own image; an image that asks for anything else, such as a mounted folder, host networking or any other switch that takes a value, is not offered. `-e` and `--env` must set a value (`-e MODE=read`) or name a variable the connection itself sets; `-e NAME` alone would hand the container a variable of your computer that the entry did not ask for, so such an image is not offered either |
| Package, `npm` or `pypi`, that asks `npx` or `uvx` for an option that could fetch or run other code, such as another package index | Not offered; the card says to add it yourself if you trust it |
| Package, `mcpb`, `nuget`, `cargo`, one that starts its own HTTP server, one whose name or version starts with `-` or holds a space, or one with an environment variable whose name is not a plain name | Not supported; when the entry offers nothing else, the card says why |

What the entry asks you for becomes an `${ENV_VAR}` reference. Variables for headers and addresses are named after the server's whole registry name, so two servers do not share one and an entry cannot pick a name you already use, such as `GITHUB_TOKEN`:

- A secret header such as `Authorization: Bearer {api_key}` of `com.acme/weather` becomes `Bearer ${COM_ACME_WEATHER_API_KEY}`.
- A variable in the address such as `https://{region}.mcp.acme.com/mcp` becomes `${COM_ACME_WEATHER_REGION}`, unless the entry gives a default. A default that is itself an `${ENV_VAR}` reference is not used. An address or header that, once filled in, would read an environment variable the entry did not ask for is not offered.
- A required or secret environment variable of a package keeps its own name: `FILES_API_KEY` becomes `${FILES_API_KEY}`.
- Package arguments with a value or a default are filled in. A required one that still needs a value shows a placeholder for you to replace, such as `--out <out>`; a name that is not plain text, for example one holding `${...}`, shows as `<value>`. An option is treated as a switch, and gets no placeholder, when the entry does not say that it takes a value.

Publishers describe how a package is started in different ways, so the command is the playground's best reading of the entry. The package you picked is put before a leading word such as `mcp` or `serve`, so that word is never downloaded and run as a package of its own, and a package or image the entry already names is not repeated. A `{variable}` inside a package argument is left as written. Read the command and every argument in the form before you connect: they run on your computer.

The card lists the environment variables it needs under the connection. Set them as environment variables and restart, or type the values into the form: a literal secret in a saved connection is encrypted on disk. See [API keys and headers](index.md#custom-http-headers-and-env_var-substitution).

The server is saved under the last part of its registry name. When that name belongs to a catalog entry, or to another entry already waiting under **From MCP Registry**, the publisher's name is put in front (`someone-notion`, `precip-weather`), so a look-alike cannot take a catalog server's place. For a remote server, catalog trust follows the whole address it is reached at, not its name or host. A local (stdio) server has no address: once saved, it counts as a catalog server only when its name, command and package all match the catalog entry. The form applies the same check before you save.

## From an AI client

With the [management tools](management-tools.md) on, an AI can search the registry with `saip_mcp_registry_search`. With the `mcp-register` category on, `saip_mcp_add_from_registry` registers an entry by the first HTTP or SSE address it lists, after your approval; the question shows that address, its header names and the environment variables they send, and exactly that entry is registered even if the registry changes while you decide. A server that is already registered is refused, and the answer gives the name it has in the app. To use another of its addresses, add it on this screen. A package that runs a local command is not registered this way: a person adds it on this screen.

## Settings

| Property | Env | Default | Notes |
|---|---|---|---|
| `spring.ai.playground.mcp-registry.enabled` | `SPRING_AI_PLAYGROUND_MCP_REGISTRY_ENABLED` | `true` | `false` removes the sidebar's registry field and refuses registry lookups from the management tools. |
| `spring.ai.playground.mcp-registry.url` | `SPRING_AI_PLAYGROUND_MCP_REGISTRY_URL` | `https://registry.modelcontextprotocol.io/v0.1/servers` | Another registry that speaks the same API, such as one inside your network. |

## What leaves your computer

A search sends the text you typed to the registry, from the playground's backend. When an AI adds an entry, its registry name is sent to look it up. Each request also carries the app's name (`User-Agent: spring-ai-playground`), and the registry sees your IP address as any website does. Your server list, tokens and any user or device identifier are not sent. Server icons from the registry are not loaded. With the property above set to `false`, nothing is sent at all.

## Related

- [MCP Server](index.md#add-from-registry) - the screen this search sits on, and the connection form it fills in
- [Default MCP Servers](../default-mcp-catalog/index.md) - the catalog the playground vouches for
- [MCP Server Safety](../../mcp-server-safety.md#server-risk) - how a registry entry is scored: the trust axis, the floor rules and why a catalog name alone earns nothing
- [Application Architecture](../../architecture.md) - `service/mcp/registry`, the client and planner behind the search
- [Management Tools](management-tools.md) - `saip_mcp_registry_search` and `saip_mcp_add_from_registry`

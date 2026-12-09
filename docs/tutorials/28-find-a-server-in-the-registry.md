---
description: Tutorial 28 - search the official MCP Registry from the MCP Server screen, read what each card tells you, add a remote server with no key, check its risk level, connect it and run one of its tools.
---

# Tutorial 28 - Find a Server in the MCP Registry

**Time** 8 min · **Difficulty** ★☆☆ · **Surfaces** MCP Server

!!! abstract "Goal"
    The app's own [catalog](../features/default-mcp-catalog/index.md) lists servers it vouches for. Everything else is in the [official MCP Registry](https://registry.modelcontextprotocol.io). You search it from the app, read what a card says about where a server comes from, add one with no key, decide whether to trust it, and run one of its tools. [MCP Registry Search](../features/mcp-server/registry.md) has the full reference.

## What you need { #prerequisites }

- Spring AI Playground running (see [Getting Started](../getting-started/index.md)).
- Internet access. The search goes to `registry.modelcontextprotocol.io`, and the server used here, `ai.sidetrip.connect/countries`, is a public demo that needs no key.

## 1. Open the search { #open }

Open **MCP Server**. In the sidebar, under the search box and the **Categories** and **Tags** filters, is **Find in the MCP Registry**: a field and a search button.

Type a server name there and press **Enter** or click the search button. The search dialog opens and runs that search. Nothing is fetched until you search. A query needs at least three characters; with fewer the dialog says `Type at least 3 characters to search.`

## 2. Read the cards { #read }

Search `notion`. The registry searches server names, not descriptions, and a search reads up to 40 entries.

![The Find in the MCP Registry dialog after searching notion: the first card is marked Playground catalog, another is marked Served from the publisher's domain, and a package entry lists the environment variable it needs; each card has a connection picker and Add to this app](../assets/images/tutorials/tutorial-28-registry-results.png)
*The same product appears more than once. The pills tell you which entry is which.*

Each card shows a title, the registry name and version, the description and how to connect. Two pills help you tell entries apart:

| Pill | Meaning |
|---|---|
| **Playground catalog** | The address is one the app's catalog vouches for. Listed first. |
| **Served from the publisher's domain** | The address is on the domain the registry verified for that namespace, such as `com.acme/...` on `*.acme.com`. |

A card with neither pill is a third-party entry. It may be fine, but the registry only proves who owns a namespace, not what the server does. A package entry, such as one started with `npx`, lists the environment variables it needs under the connection.

## 3. Add a server with no key { #add }

Search `countries`. Find the card **ai.sidetrip.connect/countries** ("Country facts, World Bank data and live ECB exchange rates. Demo by Sidetrip Connect. No key.") and click **Add to this app**.

The dialog closes. `countries` is now under **Inactive MCP → From MCP Registry** in the sidebar, selected, and its connection form is open, filled in: transport **Streamable HTTP**, the URL `https://demo-countries.sidetrip.ai/mcp`, the tag `registry`, and the registry name in the description. **Nothing is connected yet.** The entry stays in **Inactive MCP** after a restart until you connect it or remove it.

![The sidebar with the Find in the MCP Registry field and countries under Inactive MCP, From MCP Registry, next to its connection form: the server name, the Streamable HTTP transport with a red Server: L5 - Critical chip, the URL, and the description naming the registry entry](../assets/images/tutorials/tutorial-28-prefilled-form.png)
*A registry entry waits in Inactive MCP and starts at a high risk level. Its address is not one the app knows.*

Adding the same address again selects the entry that is already there, also after you have connected it. A different server whose name is already taken in **Inactive MCP** gets its publisher's name in front, such as `precip-weather` next to `weather`; next to a connected server of the same name it gets a number, such as `weather-2`.

The chip next to **Transport type** reads **Server: L5 - Critical**. The address is unknown to the catalog and the server asks for no sign-in, so the app scores it as high as it goes. That is not a verdict on this server; it means the decision is yours. [MCP Server Safety](../mcp-server-safety.md#server-risk) explains the scoring.

## 4. Test, then connect { #connect }

1. Click **Test Connection**. The app connects without saving and reports `Connection OK - discovered 6 tool(s)`.
2. Click **Save & Connect**. Because the level is high, a dialog titled **High risk server (L5)** asks you to confirm. Click **I understand, proceed**.

The server moves from **Inactive MCP** to **Active MCP** under **Custom**, with the `registry` tag.

## 5. Run one of its tools { #run }

Scroll down to **MCP Inspector**, open the **Tools** tab and find `find_country`. Type `Korea` in its input field and click **Run tool**. The result comes back in under a second with the country's capital, population and currency.

Every call is logged with the server and the tool, so you can see later which registry server did what:

```text
mcp.tool.done cid=9227ea5a server=countries tool=find_country durationMs=441 ok=true via=inspector
```

To use the server in a chat, pick `countries` in Agentic Chat's MCP server list, as in [Tutorial 4](4-chat-tools.md).

## 6. Turn the search off { #off }

Some teams do not want anyone to add servers from a public list. Set one property and restart:

=== "application.yaml"
    ```yaml
    spring:
      ai:
        playground:
          mcp-registry:
            enabled: false
    ```

=== "Environment variable"
    ```bash
    export SPRING_AI_PLAYGROUND_MCP_REGISTRY_ENABLED=false
    ```

The **Find in the MCP Registry** field is gone from the sidebar, and the management tools refuse registry lookups. Nothing is sent to the registry at all. To search a registry inside your own network instead, set `spring.ai.playground.mcp-registry.url`.

## 7. Clean up { #cleanup }

Select `countries` in the sidebar, click the **x** next to **MCP Server Connections** (**Delete Selected MCP Server**) and confirm **Delete**. Or keep it for the next tutorials.

The same **x** on an entry still waiting under **From MCP Registry** asks **Remove** instead: it takes the entry off the list, and you can add it again from the registry.

## What you learned { #recap }

- **The catalog and the registry have different jobs.** The catalog is what the app vouches for; the registry is what is available.
- **The pills tell entries apart.** Playground catalog, the publisher's own domain, or neither.
- **Adding parks the server in Inactive MCP.** You see the address, the command and the risk level before anything connects or starts.
- **A high level asks you once.** You confirm it on Save & Connect, and every call is logged.

## Next steps

- [MCP Registry Search](../features/mcp-server/registry.md) - every entry type, how variables are named, what leaves your computer.
- [Tutorial 2](2-external-mcp.md) - connect a server from the app's own catalog.
- [Tutorial 10](10-proxy-external-tool.md) - re-publish one of the server's tools through the built-in server.
- [Tutorial 29](29-connect-an-ai-app-with-add-to-ai.md) - connect an AI app to this app in one click.

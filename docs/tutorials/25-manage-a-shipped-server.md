---
videos: ep12
description: "Tutorial 25 - ship a small MCP server with Shipyard, run it behind a bearer token, and manage it from its own console: open it from the app without typing the token, call its tools, read its dashboards, switch between instances, and lock it again."
---

# Tutorial 25 - Manage a Shipped Server from Its Console

**Time** 10 min · **Difficulty** ★★☆ · **Surfaces** Shipyard + MCP Server + Observability

!!! abstract "Goal"
    A server you ship with Shipyard is a full Spring AI Playground of its own. It runs in its own container and has its own screens, which this tutorial calls its **console**. You ship a two-tool server, run it behind a bearer token, and open its console from the app, which fills in the token for you. Then you call its tools from inside the console, watch a call from outside show up on the server's own dashboard, switch between the app and the server with the **Instances** menu, and lock the screens again.

[Tutorial 16](16-public-api-to-mcp-server.md) ends with a running server and a **Connect** section. This tutorial starts there and looks inside the server. To keep it short and free of credentials, the server here carries two bundled tools that need no key and no model.

## What you need { #prerequisites }

- Spring AI Playground running (see [Getting Started](../getting-started/index.md)).
- Docker installed and running.
- Nothing else. The server is model-free, so no Ollama model or API key is involved.

## 1. Ship a two-tool server { #ship }

1. Open **Shipyard** and click **Ship New Server**.
2. Click **+ Built-in**, search for `convertUnits` and tick it, then search for `getCurrentTime` and tick it. Click **Done**.
3. Name the server `unit-desk`. Leave the version at `0.1.0` and **Advanced** at its defaults.
4. Click **Ship**.

![The Ship a new server form - getCurrentTime and convertUnits listed as Built-in L0 tools under What goes in, the server name unit-desk above its mcp/bundles/unit-desk/ path, version 0.1.0, and the Server preview card reading 2 tools, model-free and HTTP+stdio :18282 with No model under Needs at run time and Ready to ship](../assets/images/tutorials/tutorial-25-ship.png)
*Two `L0` tools and no model, so the preview shows nothing the server will need at run time.*

The success panel says `unit-desk is ready` and shows where the bundle was written. Shipping only writes files: nothing runs yet.

## 2. Run it behind a bearer token { #run }

Click **Run** on the success panel. The run dialog shows the target (`local`, the Docker on this machine), the image it is about to build (`saip-mcp/unit-desk:0.1.0`) and the port (`18282`). Fill **SAIP_MCP_AUTH_TOKEN** with a long random value, for example the output of `openssl rand -hex 16`, and click **Run**.

The token does two jobs. MCP clients must send it as `Authorization: Bearer <token>` on `/mcp`, and it also locks the server's screens. A server without a token keeps both `/mcp` and its screens open to anyone who can reach the port. See [Require a bearer token](../getting-started/external-connections.md#bearer-token).

Once the container reports healthy, the status chip reads **Running on :18282**.

![The unit-desk server page - a Running on :18282 chip beside 2 tools, model-free and v0.1.0, Connect and Open console buttons in the header, and the Connect section with the Endpoint http://localhost:18282/mcp, the Console row http://localhost:18282 with Open console and the note The screens are locked by the bearer token; Open console unlocks them for you, a Bearer token row showing eight dots with Show token and Copy token, the Add to this app and Add to AI buttons, and the Claude Code snippet with the token shown as eight dots beside Copy](../assets/images/tutorials/tutorial-25-running.png)
*The note under **Console** says the screens are locked and that **Open console** unlocks them for you. The **Bearer token** row keeps the token masked, with **Show token** and **Copy token** beside it, and the snippet under it carries the token masked too.*

!!! tip "Where the token lives now"
    You typed the token once. The app keeps it in memory and reads it back from the container after a restart, so **Test connection**, **Try**, **Open console** and the snippets fill it in for you. When you need the token itself, **Copy token** puts it on the clipboard without showing it. **Add to this app** saves the server as an MCP connection of this app with the token in its `Authorization` header, encrypted on disk, and running the server again with a new token updates that connection. See [Encrypted secret storage](../safety-architecture.md#encrypted-secret-storage).

## 3. Open the console { #console }

Click **Open console** in the page header. It opens in a new tab (the desktop app opens a window of its own, titled after the server) and you arrive signed in without typing the token again: the app started the server with that token, so it already has it. Behind the button, the app checks the container and trades the token with the server for a one-time code that expires after 60 seconds, then redirects you with that code. The token itself never reaches the browser, so it does not end up in a link, the browser history or a server log.

![The unit-desk console on its Home page - the title block reads unit-desk, Shipyard server and local, next to Back to Spring AI Playground and Lock screens, the navigation bar is tinted and has no Shipyard tab, and the page says Shipped from Spring AI Playground as the MCP server unit-desk, running on target local, with Exposed on MCP 2 of 230 built-in](../assets/images/tutorials/tutorial-25-console.png)
*The same Home page as the app, served by the server for itself. The tinted bar, the server's name in the title block and the missing Shipyard tab tell you which instance you are in.*

Four things tell you that this is the server and not the app:

- the tab title reads `unit-desk · Home`;
- the title block shows the server's name, `Shipyard server` and its target `local`;
- Home says it was shipped from Spring AI Playground and counts **Exposed on MCP 2 of 230 built-in**, which are exactly the two tools you shipped;
- the **Shipyard** tab and every **Ship** button are gone, because a shipped server cannot ship servers of its own.

## 4. Call a tool inside the server { #inspector }

Open the console's **MCP Server** tab. Its built-in server is `unit-desk`, and the **MCP Inspector** below it lists the two tools the container serves. On the `convertUnits` card, fill `value` = `100`, `from` = `km/h`, `to` = `mph`, and press its play button.

![The convertUnits card in the console's MCP Inspector - an L0 - Verified chip, the value 100, from km/h and to mph fields, and the result row OK convertUnits 47 ms with the request JSON and the response JSON ending in category speed and result 62.1371192237](../assets/images/tutorials/tutorial-25-inspector.png)
*The call ran inside the container, against the tool code that was shipped.*

This is the quickest way to check a running server by hand. You call its tools through its own MCP endpoint, with no client to configure.

## 5. Watch a call from outside { #dashboard }

The console also has the server's own **Observability**. To see it count a real client, call the server from the app.

1. Go back to the app tab. On the server page, open **Tools (2)** and click **Try** on `convertUnits`.
2. Replace the arguments with `{"value": 30, "from": "pyeong", "to": "m2"}` and click **Run**. The answer comes back as `"result": 99.173553719`.
3. Switch to the console tab and open **Observability**, then **Tool Studio** in the dashboard list.

![The console's Observability - Tool Studio dashboard - Traces with tools 1, Total tool calls 1, Distinct tools 1, p95 latency 69 ms, error rate 0.0%, a single bar in Tool calls per minute, and the footer 1 tool calls, 0 proxied, 0 denied, 1 from external clients](../assets/images/tutorials/tutorial-25-dashboard.png)
*The footer says `1 from external clients`. The app's **Try** reached the server over MCP like any other client, and the server counted it on its own dashboard.*

Every dashboard in the console reads this container only, so each server you ship keeps its own numbers. The calls you made from the console's own Inspector in section 4 are not counted here, because the Inspector is the server calling itself, not an outside client; a call from an outside client such as **Try** is what this dashboard shows.

## 6. Switch between instances { #instances }

Back in the app, an **Instances** menu now sits beside the app title. It appears once a server has been shipped.

![The Instances menu open beside the app title - a check mark on This app, Spring AI Playground, then unit-desk with an open-in-new-tab icon and running, localhost:18282, token, and a Manage in Shipyard link](../assets/images/tutorials/tutorial-25-instances.png)
*The app and every shipped server, each with its state, its address and whether a token locks it.*

Click `unit-desk` to open its console the same way **Open console** does. **Manage in Shipyard** takes you to the server list. In the console, **Back to Spring AI Playground** returns to the app that opened it.

Every server uses cookie names of its own (`saip-ui-unit-desk`, `JSESSIONID-unit-desk`), so the app and several consoles can stay signed in side by side in one browser.

## 7. Lock the screens { #lock }

In the console, click **Lock screens**. The session ends, and the console shows the token page.

![The token page of unit-desk - This is a Shipyard server shipped from Spring AI Playground. Its screens are locked with the bearer token the server was started with, a Bearer token field and an Unlock screens button](../assets/images/tutorials/tutorial-25-token-page.png)
*The page anyone sees when they open `http://localhost:18282/` without going through the app.*

Two ways back in:

- From the app, click **Open console** again (or pick the server in **Instances**). The app fills the token in again and a fresh one-time code unlocks the screens.
- Click **Copy token** on the server page in the app, paste the token on this page and click **Unlock screens**. If you opened a deep link such as `http://localhost:18282/observability?tab=tools`, the page sends you to the address you asked for.

The screens also lock on their own: after 30 minutes without activity, after 8 hours, when the token changes, and when the container restarts. Five wrong tokens from one address lock that address out for a minute.

## 8. Stop, rebuild or delete it { #lifecycle }

The console manages what runs inside the container. The container itself is managed from the app. The **⋯** menu beside **Open console** on the server page holds **Stop**, **Logs** (the container's output), **Rebuild** and **Delete**.

- A server reads its bundle fresh on every start, so changes you make inside the console, such as a new tool in its Tool Studio, are gone after a restart. To change what the server carries, change the tool in the app, then **Stop** and **Rebuild**. When a shipped tool is edited in the app, the server page marks the bundle **Out of date**.
- **Rebuild** and **Delete** are refused while the container runs. **Stop** it first.

## What you learned { #recap }

- **A shipped server is a full app with its own screens.** Its console has the same Home, Tool Studio, MCP Server, Vector Database, Agentic Chat and Observability pages, scoped to that one container.
- **The token that guards `/mcp` also guards the screens**, and **Open console** gets you in with a one-time code instead of the token.
- **Each server observes itself.** A call from any MCP client, the app's **Try** included, shows up on that server's own dashboards.
- **The app is the control plane.** **Instances** switches between consoles, and the server page runs, stops, rebuilds and deletes the container.

## Next steps

- Hand the same console link to an AI client with the [`saip_shipyard_console`](../features/mcp-server/management-tools.md) management tool.
- Run the server on another machine: add a remote Docker host under **Targets**. See [Shipyard](../features/mcp-server/index.md#shipyard), and read [Before you expose a server beyond this machine](../features/mcp-server/index.md#console) first.
- How the console is opened and locked, step by step: [Shipyard Architecture - Console](../shipyard-architecture.md#console).
- Ship a server that carries your own gated tool: [Tutorial 16 - From a Public API to Your Own MCP Server](16-public-api-to-mcp-server.md).
- Watch the app and every shipped server together in Grafana: [Tutorial 26 - Watch the Fleet in Grafana](26-watch-the-fleet-in-grafana.md).

---
description: Tutorial 27 - let an AI register an MCP server, call its tools and expose one, make a change of your own, then audit both in the Safety dashboard, from the AI with the saip_monitor tools, after a restart and in the files on disk.
---

# Tutorial 27 - Audit What the AI Did, and What You Did

**Time** 15 min · **Difficulty** ★★☆ · **Surfaces** MCP Server + Observability

!!! abstract "Goal"
    AI operates, people govern. An AI client registers an external MCP server, calls its tools and exposes one of them, asking you before each of those steps. You then change something yourself in the app. At the end you read **one trail** that holds both: on the Safety dashboard, from the AI through the `saip_monitor_*` tools, after a restart and in the files under the app home. [Governance Controls](../governance-controls.md) lists every gate this page walks through.

## What you need { #prerequisites }

- Spring AI Playground running (see [Getting Started](../getting-started/index.md)).
- An MCP client that supports **elicitation**, such as the ChatGPT desktop app connected as in [Tutorial 19, section 3](19-knowledge-server-to-chatgpt.md#connect). The outputs on this page come from a small scripted client named `tutorial-client` that answered each question, so your client label and wording will differ.
- Internet access: the server used here is [DeepWiki](https://docs.devin.ai/work-with-devin/deepwiki-mcp), a public remote MCP server with no authentication, from the app's catalog.

## 1. Turn on the two opt-in areas and the token { #setup }

Registering servers (`mcp-register`) and calling their tools directly (`mcp-call`) are **off by default**. Add both to the management categories in the configuration and restart:

=== "application.yaml"
    ```yaml
    spring:
      ai:
        playground:
          management:
            tools: tools, mcp, mcp-register, mcp-call, expose, monitor, shipyard, knowledge
    ```

=== "Environment variable"
    ```bash
    export SPRING_AI_PLAYGROUND_MANAGEMENT_TOOLS=tools,mcp,mcp-register,mcp-call,expose,monitor,shipyard,knowledge
    ```

`chat` is left out of this list because this page does not use `saip_chat_ask`; keep it if you want it.

Then open **MCP Server**, click the gear of the built-in server, set **Authentication** to **Bearer token**, click **Generate** and **Apply**, and give the token to your client. This is the first line of your trail: the app records that you turned the token on. The exposure in the drawer did not change, so Apply records nothing for it.

## 2. Let the AI work { #ai }

Give your client the whole job in one message:

*"Using the playground MCP server: add DeepWiki from the MCP catalog and list its tools. Call read_wiki_structure for spring-projects/spring-ai, then call ask_wiki_question for the same repository with the question 'What is a ChatClient?'. Expose read_wiki_structure through this playground under the alias wiki_outline with human approval. If a call is declined, say so and do not retry."*

Four of these steps ask you first. Answer **Accept** to the first two, **Deny** the second tool call, and **Accept** the exposure:

| Question | Your answer |
|---|---|
| `[DESTRUCTIVE] ... saip_mcp_add_from_catalog: Register MCP server 'DeepWiki' from the catalog: STREAMABLE_HTTP https://mcp.deepwiki.com/mcp (risk L1).` | Accept |
| `[DESTRUCTIVE] ... saip_mcp_call_tool: Call tool 'read_wiki_structure' on MCP server 'DeepWiki' (risk L2) with {repoName=spring-projects/spring-ai}.` | Accept |
| `[DESTRUCTIVE] ... saip_mcp_call_tool: Call tool 'ask_wiki_question' on MCP server 'DeepWiki' (risk L2) with {repoName=spring-projects/spring-ai, question=What is a ChatClient?}.` | Deny |
| `[DESTRUCTIVE] ... saip_expose_add_tools: Change what this app exposes to MCP clients (ADD): +1 added, 0 updated, -0 removed, 1 exposed afterwards. Added: wiki_outline (L2) HITL. Risk cap L5.` | Accept |

Each question names the client, the tool, what it will do, the risk level and the arguments. After the denial the AI gets `Tool 'saip_mcp_call_tool' was not run: the user declined. Do not retry it for this request.` and DeepWiki is never called.

The gear drawer now shows the opt-in categories and the one tool the AI exposed:

![The built-in MCP server drawer: AI management tools on, 62 tools, categories expose, knowledge, mcp, mcp-call, mcp-register, monitor, shipyard, tools, human approval destructive, and Composed Tools 1 exposed, wiki_outline with HITL](../assets/images/tutorials/tutorial-27-drawer.png)
*What the AI can do is set by configuration; what it did is in the drawer.*

## 3. Change something yourself { #you }

Open **MCP Server**, pick **DeepWiki** in the left rail, edit its description and click **Save & Connect**. Nothing asks you, because you are the person. The change is still recorded, next to the AI's.

## 4. Watch it in the app { #dashboard }

Open **Observability** and the **Safety** tab. **HITL approval rate** reads 75% for the four questions (three accepted, one denied), and **Risk signals** counts the scoring the registration and exposure ran:

![The Safety tab: Risk signals 5, HITL approval rate 75 percent, the Risk signals by type chart with tool-publish-risk-computed 3, server-risk-computed 1 and composition-lifecycle 1, and the footer 4 HITL decisions](../assets/images/tutorials/tutorial-27-safety.png)

Scroll down to **Recent risk events** and **Management tool calls**. This is the trail. The AI's calls carry its client name and a duration; yours carry `person (app UI)`, a tool name starting with `app:` and a sentence saying what changed:

![Recent risk events and Management tool calls: app:mcp.access by person (app UI), then saip_mcp_catalog_search, saip_mcp_add_from_catalog, saip_mcp_server_tools, saip_mcp_call_tool OK, saip_mcp_call_tool DECLINED and saip_expose_add_tools by tutorial-client, then app:mcp.save by person (app UI) saying Saved MCP server DeepWiki](../assets/images/tutorials/tutorial-27-trail.png)
*One list: the person's changes and the AI's, with the declined call in red.*

| Row | Who | Level |
|---|---|---|
| `app:mcp.access` | you, turning the token on in section 1 | write |
| `saip_mcp_catalog_search`, `saip_mcp_server_tools` | the AI | read |
| `saip_mcp_add_from_catalog`, `saip_mcp_call_tool`, `saip_expose_add_tools` | the AI, after you accepted | destructive |
| `saip_mcp_call_tool` `DECLINED` | the AI, refused by you | destructive |
| `app:mcp.save` | you, in section 3 | write |

## 5. Ask the AI to audit itself { #self }

*"Using the playground MCP server's monitor tools only: call saip_monitor_management_log with limit 30 and saip_monitor_hitl. List who did what, with level and outcome. Do not change anything."*

`saip_monitor_management_log` returns the same rows as the dashboard, your `app:` entries included:

```json
{"client":"person (app UI)","tool":"app:mcp.save","level":"WRITE","outcome":"OK","summary":"Saved MCP server 'DeepWiki' (STREAMABLE_HTTP)."}
{"client":"tutorial-client 1.0","tool":"saip_mcp_call_tool","level":"DESTRUCTIVE","outcome":"DECLINED","summary":"args={server=DeepWiki, tool=ask_wiki_question, ...} result=Tool 'saip_mcp_call_tool' was not run: the user declined. ..."}
```

and `saip_monitor_hitl` answers `"byOutcome":{"approved":3,"declined":1}`. The AI's report and your dashboard read the same records, so a report that leaves something out can be checked in one place. Secrets in arguments are masked before they are written.

## 6. Restart and look again { #restart }

Quit the app and start it again. Open the Safety tab: the rows are still there, with the scoring the app ran when it reconnected DeepWiki above them.

![The Safety tab after a restart: new tool-publish-risk-computed and server-risk-computed rows from the reconnect, then the earlier person and AI entries, and the footer 4 risk signals, 0 HITL decisions](../assets/images/tutorials/tutorial-27-after-restart.png)
*The trail survives a restart. The counters above it start again at zero.*

The **trail** is read back from disk; the **counters and charts** (approval rate, risk signals) count since the app started. The files are plain JSON lines under the [app home](../getting-started/configuration.md#data), in `<app-home>/audit/<date>/`. For the desktop app on macOS:

```bash
ls ~/Library/Application\ Support/Spring\ AI\ Playground/spring-ai-playground/audit/$(date +%F)/
```

It lists two files:

```text
management.jsonl  risk.jsonl
```

Started from the jar, the app home is `~/spring-ai-playground`.

The application log tells the AI's direct calls to an external server apart from yours: a call through `saip_mcp_call_tool` reads `via=management`, one from the MCP Inspector `via=inspector`, one from Agentic Chat `via=chat`.

```text
mcp.tool.start cid=5f4c0a07 server=DeepWiki tool=read_wiki_structure via=management
mcp.tool.done cid=5f4c0a07 server=DeepWiki tool=read_wiki_structure durationMs=282 ok=true via=management
```

Day folders older than `spring.ai.playground.observability.retain-days` (30) are removed, and `spring.ai.playground.observability.persist=false` writes nothing. The files are a local record, not a tamper-proof one: anyone who can write to the app home can edit them. Changes you make in Tool Studio, Shipyard or the settings files are not in this trail yet.

## 7. Clean up { #cleanup }

Ask the AI to remove DeepWiki (`saip_mcp_remove_server` asks once and removes its exposed tool too), or delete it in **MCP Server**, which records `app:mcp.delete`. Take `mcp-register` and `mcp-call` out of the configuration if you do not want an AI to have them.

## What you learned { #recap }

- **The risky areas are opt-in.** The categories that add servers and call their tools are off until configuration turns them on, and each of those steps asks you.
- **One trail holds both.** The AI's changes and yours land in the same list, with the client, the level, the outcome and what changed.
- **Both sides read the same records.** You read them on the Safety dashboard and the AI reads them with `saip_monitor_*`.
- **The trail survives a restart.** It is on disk and comes back; the counters do not.

## Next steps

- [Governance Controls](../governance-controls.md) - every gate, who decides it and where its evidence lands.
- [AI Operations Architecture](../ai-operations-architecture.md#audit) - how the audit trail is written.
- [Tutorial 20](20-ai-registers-an-mcp-server.md) - the same registration and exposure with ChatGPT, step by step.
- [Tutorial 26](26-watch-the-fleet-in-grafana.md) - export the app's metrics and logs to Grafana.

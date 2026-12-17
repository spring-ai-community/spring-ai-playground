---
description: Tutorial 29 - connect an AI app to the playground's built-in MCP server with the Add to AI button, one click for editors and one copied command for Claude Code, with and without a bearer token.
---

# Tutorial 29 - Connect an AI App with Add to AI

**Time** 6 min · **Difficulty** ★☆☆ · **Surfaces** Home + MCP Server

!!! abstract "Goal"
    The playground publishes your tools on its built-in MCP server at `/mcp`. The **Add to AI** button gives you the setup for 44 AI apps, filled in with this app's address. You add the server to an editor in one click and to Claude Code with one copied command, check that it connects, then turn on a bearer token and see how the setup carries it. [External Connections](../getting-started/external-connections.md#add-to-ai) has the full reference.

## What you need { #prerequisites }

- Spring AI Playground running (see [Getting Started](../getting-started/index.md)). The examples use port `8282`.
- One AI app on the same computer. This page uses **Claude Code** for the command path; VS Code or Cursor work for the one-click path.

## 1. Find the button { #find }

The button is in two places:

- **Home**, next to **Built-in MCP server live** in the **System & Observability** panel.
- **MCP Server** → the gear on the **Built-in MCP Server** row → **Connect an AI app**, the first section of the drawer.

![Home: the System and Observability panel with Built-in MCP server live and its port, the Add to AI button beside it and localhost only](../assets/images/tutorials/tutorial-29-home-add-to-ai.png)

Both open the same popup. Open it from the drawer this time, because the token in section 4 lives there too:

![The Built-in MCP Server drawer: Connect an AI app with Add to AI on top, then Authentication, AI management and Composed Tools](../assets/images/mcp-server/expose-tools-drawer.png)
*The drawer reads top to bottom: connect an app, protect the server, decide what an AI may manage, decide what is exposed.*

## 2. Pick an app { #pick }

Click **Add to AI**. The list starts with the apps that take the server in one click, such as VS Code, Cursor and LM Studio, and continues with terminal agents, editors and chat apps.

![The Add to AI popup: the one-click group on top with VS Code, VS Code Insiders, Cursor and the others, and the terminal agents below](../assets/images/tutorials/tutorial-29-add-to-ai-list.png)

**One click.** Press the VS Code tile. VS Code opens and asks you to confirm adding `spring-ai-playground` at `http://localhost:8282/mcp`. Nothing is installed until you confirm there.

**A command.** Press **Claude Code**. The popup shows the command and a copy button:

![The Claude Code entry: the claude mcp add command with the playground's address and a copy button](../assets/images/tutorials/tutorial-29-add-to-ai-command.png)

```bash
claude mcp add --transport http spring-ai-playground http://localhost:8282/mcp
```

The address is the one your browser opened the playground at, followed by `/mcp`. If you reach the app on another port or through a proxy, the command changes to match.

## 3. Check that it connects { #check }

Paste the command into a terminal, then list the servers:

```bash
claude mcp list
```

`spring-ai-playground` is listed as connected. Inside `claude`, the `/mcp` command, which the popup suggests as its check, shows the same. Ask it to list the playground's tools: it sees the tools you published in Tool Studio.

## 4. Add a bearer token { #token }

A server anyone on your computer can call is fine for a start. To limit who can call it, require a token:

1. In the drawer, set **Authentication** to **Bearer token**, click **Generate**, then **Apply**.
2. Open **Add to AI** → **Claude Code** again.

![The Built-in MCP Server drawer with Authentication set to Bearer token, the masked token, Generate and Copy](../assets/images/mcp-server/builtin-auth-drawer.png)

Because you opened the playground on the same computer, the command now carries the token in an `Authorization` header, and a checkbox lets you take it out. Untick it and the command shows `<token>` with the note `Put yours where <token> is.`, which is what you pass on to someone else. From another computer, through a proxy, or when the app runs in Docker, the token is never filled in.

Remove the old entry with `claude mcp remove spring-ai-playground`, run the new command, and `claude mcp list` shows the server connected again. Without the header the server answers `401`.

!!! warning "Keep the token out of screenshots"
    The token is a password for your tools. Untick the checkbox before you share a screenshot or a command.

## 5. Clean up { #cleanup }

```bash
claude mcp remove spring-ai-playground
```

Set **Authentication** back to **None** if you turned it on only for this page.

## What you learned { #recap }

- **One button, two places.** Home and the built-in server's drawer open the same list of 44 apps.
- **The setup is filled in.** The address is the one you use, so ports and proxies carry over.
- **Editors take one click; terminals take one command.** Either way you confirm in the AI app.
- **The token travels only where it is safe.** On the same computer it is filled in, with a checkbox to take it out; elsewhere you put it in yourself.

## Next steps

- [External Connections](../getting-started/external-connections.md#add-to-ai) - every app group, the bearer token and CORS.
- [Tutorial 18](18-ai-authors-a-tool.md) - let the connected AI author a tool through the management tools.
- [Tutorial 30](30-answer-a-servers-questions.md) - answer the questions a server asks while a tool runs.

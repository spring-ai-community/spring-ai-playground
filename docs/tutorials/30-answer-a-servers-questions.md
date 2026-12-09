---
description: Tutorial 30 - answer the questions an MCP server asks while its tool runs, a form and a link to open in your browser, in the MCP Inspector and in Agentic Chat, with the warnings the app shows for risky links and secret fields.
---

# Tutorial 30 - Answer a Server's Questions, Including a Sign-in Link

**Time** 10 min · **Difficulty** ★★☆ · **Surfaces** MCP Server + Agentic Chat

!!! abstract "Goal"
    An MCP server can stop in the middle of a tool call and ask you something. It can ask with a **form**, or with a **link** you open in your browser, such as a sign-in or payment page, so what you type there never passes through the app. You answer both kinds in the MCP Inspector, see what the app warns you about, and then answer the same link from inside a chat. [MCP Inspector - Elicitation](../features/mcp-server/inspector.md#elicitation) has the full reference.

## What you need { #prerequisites }

- Spring AI Playground running (see [Getting Started](../getting-started/index.md)).
- Node.js 18 or newer, for **MCP Everything**, the reference test server in the catalog. Connect it as in [Tutorial 9](9-mcp-everything.md); it is saved as `MCP-Everything`.
- For section 6, a chat model that calls tools, such as `qwen3.5:4b` or larger.

## 1. Answer a form { #form }

Open **MCP Server**, select **MCP-Everything** and scroll to the Inspector's **Tools** tab. Find `trigger-elicitation-request` and click **Run tool**.

The server asks back at once. The question lands on the running tool card (**Approval needed** with a **Review** link) and as a full card on the **Elicitation** tab. Open the tab: the card shows the server's message, a form built from the fields the server asked for, a countdown, and **Accept**, **Decline** and **Cancel**.

Type a name, such as `Ada Lovelace`, and click **Accept**. Back on the Tools tab the result reads `action: accept` with what you typed.

!!! info "Forms that ask for a secret"
    The MCP spec says a server must not ask for a password, an API key or payment details in a form. When a field looks like one, the card names it, for example `This form asks for apiKey.`, and says that a trustworthy server sends a link instead. The form still works; you decide knowingly.

## 2. Get a link { #link }

Still on the Tools tab, find `trigger-url-elicitation`. Fill in:

| Field | Value |
|---|---|
| `url` | `https://example.com/sign-in` |
| `message` | leave it empty; the server then says `Please open the link to complete this action.` |

Click **Run tool**. A link card appears on the Elicitation tab:

![A link card from MCP-Everything: the site's host example.com in large type, the full address as plain text, the server's message, and Open in browser, Decline and Cancel](../assets/images/tutorials/tutorial-30-link-card.png)
*Nothing is fetched or opened until you click.*

The card shows which server sent the link, the **host in large type**, and the **full address** as plain text, so you can read where it goes before you go.

## 3. Open it and finish { #finish }

Click **Open in browser**. The page opens in a new tab (in the desktop app, in your system browser). The card now offers **I've finished** and **Reopen in browser**. Opening alone tells the server nothing; only **I've finished** answers `accept`.

Look at the running tool card while the link is open. It reads `Running... the call clock is paused while the server waits for your answer.` The ordinary 20-second call timeout does not count while you are on the other site; it starts over after you answer.

![The running trigger-url-elicitation card: Running... the call clock is paused while the server waits for your answer, above a Link to open box with 2:57 left to answer and a Review link](../assets/images/tutorials/tutorial-30-running-paused.png)

Click **I've finished**. The result reads `User completed the URL elicitation flow.` with the address.

## 4. Decline and Cancel { #decline }

Run the tool again and click **Decline**: the result reads `User declined to open the URL`. Run it once more and click **Cancel**: `User cancelled the URL elicitation`. Both are normal answers, not errors, and the server decides what to do with them.

## 5. Spot a risky link { #risky }

Run the tool with this address:

```text
http://admin@example.com.evil.test/login
```

The large host now reads `example.com.evil.test`, not `example.com`, and the card warns twice: the address has a user name in front of the host, and it uses plain `http`. A host written in punycode or with letters that imitate another alphabet gets the same kind of warning. Click **Decline**.

![The same link card for a risky address: the host example.com.evil.test in large type, warnings about the user name before the host and about plain http](../assets/images/tutorials/tutorial-30-risky-link.png)

## 6. The same question in a chat { #chat }

Open **Agentic Chat**, pick **MCP-Everything** in the MCP server list, close the list with **Escape** and send:

*"Call trigger-url-elicitation with url https://example.com/sign-in and tell me what the user answered."*

When the model calls the tool, a dialog titled **MCP-Everything asks** opens over the chat with the same link card. You answer without leaving the chat.

![The MCP-Everything asks dialog over Agentic Chat with the link card for example.com](../assets/images/tutorials/tutorial-30-chat-asks.png)

Click **Decline**. The model reports that you declined to open the link. The question is also listed on the Inspector's Elicitation tab; whichever place answers first settles it.

## What you learned { #recap }

- **Servers can ask.** A form for plain answers, a link for anything you should type only on the other site.
- **Read before you click.** The host is large, the full address is shown, and odd addresses are flagged.
- **Opening is not answering.** The server hears `accept` only when you say you finished.
- **Waiting for you does not time the call out.** The call clock pauses while a question is open.
- **The chat asks the same way.** A dialog over the chat carries the same card.

## Next steps

- [MCP Inspector - Elicitation](../features/mcp-server/inspector.md#elicitation) - forms, links, the `-32042` error path and the warnings.
- [Human-in-the-Loop](../features/human-in-the-loop.md#wait) - the approval wait that bounds every question.
- [Tutorial 31](31-let-the-model-ask-you.md) - when the model, not a server, asks you.

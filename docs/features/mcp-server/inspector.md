description: MCP Inspector - what each MCP primitive is (Model Context Protocol spec + Spring AI MCP SDK) and how this playground's Inspector surfaces them.

# MCP Inspector

**Where:** top navigation → **MCP Server** → select an active connection → the **MCP Inspector** pane.

The MCP **Inspector** is the pane below the connection form on the MCP Server screen, shown for an *active* connection. It exposes every primitive the connected server speaks - and every client primitive the server can call back into - as a per-card surface you can drive in isolation from chat.

There are **eight primitives** in the [Model Context Protocol specification](https://spec.modelcontextprotocol.io/) that this Inspector covers, split by *direction*:

| Direction | Primitives |
| --- | --- |
| **Client → server** (Inspector calls the server) | [Tools](#tools) · [Resources](#resources) · [Prompts](#prompts) · [Ping](#ping) · [Notifications](#notifications) |
| **Server → client (inverted)** - the server asks the playground's MCP *client* to do something | [Roots](#roots) · [Sampling](#sampling) · [Elicitation](#elicitation) |

Spring AI's MCP support exposes both sides through `spring-ai-starter-mcp-client` (which the playground uses to talk to every active connection) and `spring-ai-starter-mcp-server` (which the playground itself implements as the built-in MCP server). The Inspector is a thin Vaadin Flow surface around the **client** half - it consumes server primitives, and it answers the inverted ones.

!!! tip "Want to see every primitive light up at once?"
    Activate the **MCP Everything** catalog row - it's the official MCP working group's reference test server, and it intentionally implements every primitive listed below. See [Default MCP Servers → Examples → MCP-Everything](../default-mcp-catalog/examples.md#MCP-Everything) for the activation spec, per-OS command, Docker alternative, and a one-tool-per-tab walkthrough.

## Server primitives

### Tools { #tools }

**What it is** - In the MCP spec, a tool is a callable function the server publishes. Each tool has a stable `name`, an optional human-readable `title`, a model-facing `description`, an input schema (JSON Schema), an optional output schema, and a set of declarative `annotations` (`readOnlyHint`, `destructiveHint`, `idempotentHint`, `openWorldHint`). The client discovers the set with `tools/list` and invokes one with `tools/call`. Spring AI's `McpSyncClient` (or `McpAsyncClient`) is the Java entry point; the playground holds one per active connection inside `McpClientService`.

**How the playground surfaces it** - every tool the server lists gets its own full-width card. From the top, a card shows:

- the **Run** button and the tool's display title, with the raw tool name underneath when the two differ
- a **risk chip** scoring the tool on the [MCP risk rubric](../../mcp-server-safety.md) (`L0`-`L5`, e.g. `L2 - Low`); a built-in tool gated by [human-in-the-loop approval](../../mcp-server-safety.md#composed-risk) shows a dual chip like `L5 → L4`, the inherent level and then the effective level once the mandatory approval is credited
- a badge for every annotation the server declared; hover the title for the model-facing description
- an **inputs panel** with one field per parameter, picked by its JSON-Schema type: a checkbox for a boolean, a number field for a number, a dropdown for an enum, a JSON text area for an array or object, and a text field for a string

**Run** calls the tool on the live server, not a sandbox. The result appears right under the card with an OK or ERROR badge, the elapsed time and a timestamp, the request and response, a **Raw** toggle that shows the JSON-RPC envelope, **Copy**, and a button to dismiss it. The card is built in `webui/mcp/inspector/primitives/server/ToolPrimitive.java`.

**Running a tool that needs approval** - when the built-in server gates the tool with [human-in-the-loop](../human-in-the-loop.md) approval (an authored tool set to *Required*, or a [proxied tool](proxy.md) with HITL ticked), the call does not return until you decide:

1. The card shows `Running...` with the time left to approve.
2. As soon as the server's approval request arrives, it lands on the same card with **Accept** / **Decline** / **Review** and a countdown. The same request is also listed on the [Elicitation](#elicitation) tab.
3. The call waits for the shared [approval wait](../human-in-the-loop.md#wait) (180 s by default), well past the ordinary 20-second MCP client timeout.
4. If nobody answers in time, the result is an explicit error, `Tool 'x' was not run: no approval within 180 s`, counted as **server / timeout** on the Safety dashboard.

Every Inspector call also carries an MCP `progressToken`. The progress notifications a server sends during the call, including the built-in server's `Waiting for approval: 170 s left` every 10 seconds, appear on the [Notifications](#notifications) tab exactly as an external client would receive them. The countdown on the card itself does not depend on them.

![A running extractPageContent card on the built-in server's Tools tab - the L3 → L2 - Low chip, the pageUrl input, the line Running... answer any Sampling or Elicitation request from its tab while this call waits with 2:57 left to approve, and an Approval needed box quoting the risk-prefixed prompt with Accept, Decline, 2:57 left to answer and Review](../../assets/images/mcp-inspector/inspector-09-approval-card.png){ loading=lazy }

*The approval request lands on the running card itself; **Review** opens the same request on the Elicitation tab.*

**Running any other tool** - a call that does not wait on an approval (any tool on an external server, or a built-in tool without HITL) uses the ordinary MCP client request timeout (`spring.ai.mcp.client.request-timeout`, 20 s by default). The card reads `Running... answer any Sampling or Elicitation request from its tab before the call times out.` with a countdown, and a call that runs past it ends with `No response from the server within 20 s (MCP client request timeout).`

The timeout only counts time the server spends working. While a Sampling or Elicitation request from that server waits for you, the clock stops and the card reads `Running... the call clock is paused while the server waits for your answer.` After you answer, the clock starts over, so a sign-in or payment link can take as long as its own [approval wait](../human-in-the-loop.md#wait). The same holds for a call Agentic Chat makes to an external server.

A card can still outlive its call when the server itself gives up first; answering it then no longer reaches the result.

![A running trigger-url-elicitation card: Running... the call clock is paused while the server waits for your answer, above the Link to open box with its countdown and Review link](../../assets/images/tutorials/tutorial-30-running-paused.png){ loading=lazy }

![Excerpt of the Tools tab on MCP Everything - first card "Echo Tool" with its message input row, second card "Get Annotated Message Tool" with messageType Select and includeImage checkbox showing how JSON-Schema-typed inputs render](../../assets/images/mcp-inspector/inspector-01-tools.png)

*Tools tab - Echo card on top (`message` input) and Get Annotated Message just below (Select for `messageType`, checkbox for `includeImage`). Each card is one entry from `tools/list`. The full per-tool walkthrough lives on the [MCP Everything page](../default-mcp-catalog/examples.md#MCP-Everything).*

Every card also carries its own **risk chip** next to the tool name. On the DeepWiki connection, both read tools score `L2 - Low`:

![Tools tab on the DeepWiki connection - Ask Wiki Question (ask_wiki_question), Read Wiki Contents and Read Wiki Structure each carry a green L2 - Low risk chip beside the tool name, above their parameter rows](../../assets/images/mcp-server/inspector-tools-risk.png){ loading=lazy }

*The per-tool chip is the [MCP tool risk](../../mcp-server-safety.md#tool-risk) level, scored independently of the server. The same upstream tool re-exposed on the built-in server carries its composed level there too (server + tool, with the HITL credit applied when you ticked it, e.g. `L2 → L1 - Safe`); only the built-in server's own `Server:` chip reads `L0 - Verified`.*

### Resources { #resources }

**What it is** - A resource is content the server lets the client *read* by URI. The spec has two flavors: **static resources** are concrete URIs the server has (`server.example/file.txt`), discovered via `resources/list`; **resource templates** are URI patterns with parameters (`server.example/file/{id}`), discovered via `resources/templates/list`. Both are read with `resources/read` (`uri` + optional parameter substitution). Resources can carry a `mimeType` and a server-supplied description. Spring AI exposes resources on both sides - `McpServerFeatures.SyncResourceSpecification` for publishing, `McpSyncClient.listResources` / `readResource` for consuming.

**How the playground surfaces it** - the Resources tab shows one card per static resource and one card per template; a template card adds one text field per template variable. A **Read** play-button on each card calls `resources/read` for the resolved URI and lands the body inline. Text content types render verbatim; binary content shows its MIME type and base64 length. The section header carries the count (`RESOURCES N`, `RESOURCE TEMPLATES N`).

![Excerpt of the Resources tab - RESOURCES (7) header, the architecture.md card with its URI demo://resource/static/document/architecture.md and text/markdown content-type chip, and the extension.md card below it](../../assets/images/mcp-inspector/inspector-02-resources.png)

*Resources tab - each row is one resource card: name + URI + content-type chip + server-supplied description + a play-button to read. Resource templates (when the server publishes any) appear in a second section below the static list with a `VARIABLES` block of text fields per card.*

### Prompts { #prompts }

**What it is** - A prompt is a named, parameterized message template the server can render for the client. The spec defines `prompts/list` (discovery, returns `name` + optional `description` + optional argument schema) and `prompts/get` (render with supplied arguments → returns a list of `messages` ready to feed a model). A server can also support completion, so a client may call `completion/complete` to suggest argument values as the user types. Spring AI's `McpSyncClient.listPrompts` / `getPrompt` covers the consumer side.

**How the playground surfaces it** - the Prompts tab shows one card per prompt. Argument-less prompts collapse to name + description + **Get prompt**. Prompts with arguments show one text field per argument; the Inspector does not call `completion/complete`, so completable arguments are plain text too. Clicking **Get prompt** calls `prompts/get` and lands the rendered messages inline so you can see exactly what the server would hand a downstream model.

![Excerpt of the Prompts tab - Simple Prompt (description: "A prompt with no arguments"), Arguments Prompt below it ("A prompt with two arguments, one required and one optional") with city / state inputs and helper hints](../../assets/images/mcp-inspector/inspector-03-prompts.png)

*Prompts tab - `Simple Prompt` is an args-less prompt; `Arguments Prompt` requires `city` and accepts an optional `state`. A third card (`completable-prompt` / Team Management) lives further down; the server offers completion for its `department` argument.*

### Ping { #ping }

**What it is** - `ping` is a one-shot liveness check defined by the spec. The client sends an empty `ping` request; the server is expected to respond with an empty result. The round-trip is what proves the transport is alive end-to-end, independent of any tool or resource call. Spring AI's `McpSyncClient.ping()` issues it.

**How the playground surfaces it** - the Ping tab has one button and one result panel. Clicking the button sends `ping` and the result panel below shows the OK badge + elapsed milliseconds, or an ERROR badge if the transport fails or times out.

![Excerpt of the Ping tab - one ping card with the play-button trigger; result panel materializes below it once fired](../../assets/images/mcp-inspector/inspector-04-ping.png)

*Use this as a **liveness check** independent of any tool: a tool-call timeout doesn't say whether the server itself is reachable; ping does. It is also the quick way to recheck a server whose sidebar status dot turned red.*

### Notifications { #notifications }

**What it is** - Notifications are *unsolicited messages from the server* to the client. The spec covers `notifications/tools/list_changed`, `notifications/resources/list_changed`, `notifications/resources/updated`, `notifications/prompts/list_changed`, structured log records (`notifications/message`) and progress updates (`notifications/progress`). Clients subscribe by being connected - the transport keeps the channel alive for inbound traffic. The MCP client dispatches them to the consumers set on its builder: `loggingConsumer`, `progressConsumer`, `toolsChangeConsumer`, `resourcesChangeConsumer` and `promptsChangeConsumer`.

**How the playground surfaces it** - the Notifications tab is a live feed. Each event appears as a row with its kind (such as `TOOLS_CHANGED` or `LOGGING`), a one-line summary and the time. The playground keeps the latest 500 events per server, also while the tab is closed, until you click **Clear**, delete the server or restart the app. `notifications/resources/updated` is not shown. Chat does not show server push notifications, so this feed is the canonical way to verify that an external server actually emits the change events it claims to.

![Excerpt of the Notifications tab - a logging-level selector and Clear button above a live feed showing three TOOLS_CHANGED "Tools list changed (15)" rows, each timestamped, that MCP Everything emitted on connect](../../assets/images/mcp-inspector/inspector-05-notifications.png)

*On MCP Everything specifically, invoking the `Toggle Simulated Logging` tool on the Tools tab makes the server push log records periodically, which land in this feed as `LOGGING` rows.*

## Client primitives

These three are **inverted**: the server initiates the call and the playground (acting as the MCP client) is expected to respond. The wiring goes through the MCP Java SDK's client builder - `roots`, `sampling` and `elicitation`. The playground binds a Vaadin tab to each one so the human in the loop can answer.

### Roots { #roots }

**What it is** - A *root* is a file or URI the client advertises to the server as something the server may operate on. The server requests the list via `roots/list`; the client responds with its current roots. The client can also push `notifications/roots/list_changed` when the set mutates. The spec is intentionally non-prescriptive about how roots are scoped - it's a *contract surface* the server can rely on for filesystem-style operations without the client having to grant blanket access.

**How the playground surfaces it** - the Roots tab lists the roots the playground returns whenever the connected server asks for them. Each row shows the URI, its name and a remove button.

To add a root, fill in **URI** and **Name** at the top and click **Add Root**. The playground then tells the server that its roots changed (`notifications/roots/list_changed`), so a server that reads its roots, such as MCP Everything's `get-roots-list`, sees the new root on its next call.

- Both fields are required; an empty one shows `URI and Name are required`.
- A successful add shows `Root added`.
- A URI that is already listed fails with `Failed: A root with this URI is already configured: <uri>`.

The tab is `webui/mcp/inspector/RootsTab.java`.

![Excerpt of the Roots tab - the inline ADD ROOT form above the empty "No roots advertised" state (URI field 'file:///path/to/dir', Name field 'project-source', + Add Root button)](../../assets/images/mcp-inspector/inspector-06-roots.png)

*The default root list is empty - add roots only when a server has explicitly asked which directories or URIs you've opted to expose. Roots advertised here are visible to any subsequent `roots/list` from the connected server until you remove them.*

### Sampling { #sampling }

**What it is** - *Sampling* is the server asking the client to run a model turn on its behalf. The spec endpoint is `sampling/createMessage` - the server sends a conversation (`messages`), optional `modelPreferences` (cost / speed / intelligence hints), a system prompt, max tokens, temperature, and stop sequences; the client returns the assistant message. This is how a server-side agent loop can recurse into the user's model **without bringing its own credentials**. On the client builder this is the `sampling` handler.

**How the playground surfaces it** - the Sampling tab is a feed of pending requests. Each one lands as a card with the request itself (messages, system prompt, temperature, max tokens), a countdown (`m:ss left to answer before this request expires`, the shared [approval wait](../human-in-the-loop.md#wait), 180 s by default), a **Your response (text)** box, and **Send** / **Decline** buttons.

The playground does not call a model for you: you type the assistant reply, and **Send** returns it to the server as the sampling result (model `manual-inspector-response`).

- **Decline** returns an assistant message `User declined.` with stop reason `stopSequence`.
- A request left unanswered expires with `No user response within 180 s.`

The tab is `webui/mcp/inspector/SamplingTab.java`.

![Excerpt of the Sampling tab - empty pending-request list; cards appear here the moment a server calls sampling/createMessage back into the playground](../../assets/images/mcp-inspector/inspector-07-sampling.png)

*The playground never runs a model on its own here, so you see exactly what a server-side agent loop would ask the user's model. On MCP Everything, invoking the `Trigger Sampling Request Tool` on the Tools tab makes the server fire sampling/createMessage back here - that's when a card appears in this feed.*

### Elicitation { #elicitation }

**What it is** - *Elicitation* is the server asking the *user* a question mid-conversation. The spec endpoint is `elicitation/create` - the server sends a `message` text plus a `requestedSchema` (a JSON Schema describing what answer it expects); the client renders the form, the human fills it in, the client returns the answer. This is how a server can pull "which calendar should I write this event to?" out of the user without the host model having to know to ask. On the client builder this is the `elicitation` handler.

**How the playground surfaces it** - the Elicitation tab is a feed of pending requests. Each one lands as a card with the server's prompt text, a countdown (the shared [approval wait](../human-in-the-loop.md#wait), 180 s by default), a form built from the server's `requestedSchema` with the same typed fields the Tools tab uses, and **Accept** / **Decline** / **Cancel** buttons.

- **Accept** sends your answer back.
- **Decline** and **Cancel** return that elicitation action (`decline` / `cancel`) with empty content: a normal result, not an error.
- When the countdown reaches zero the card disappears and the server receives an expired answer, which the built-in server's approval gate reports as `no approval within 180 s`.

An approval request from the built-in server asks for one `approve` choice, already ticked, which **Accept** sends as it is. So that card shows a confirmation note instead of a form, and only the three buttons matter.

The tab is `webui/mcp/inspector/ElicitationTab.java`.

![Excerpt of the Elicitation tab - empty pending-request list; cards appear here the moment a server calls elicitation/create back into the playground](../../assets/images/mcp-inspector/inspector-08-elicitation.png)

![The Elicitation tab with the built-in server's approval request for extractPageContent - the [risk L3 Moderate] prompt, 2:53 left to answer before this request expires, a CONFIRMATION line saying no additional input is required, and Accept, Decline and Cancel](../../assets/images/mcp-inspector/inspector-10-approval-elicitation.png){ loading=lazy }

*On MCP Everything, invoking the `Trigger Elicitation Request Tool` on the Tools tab makes the server fire elicitation/create back here. While that tool call runs, its card on the Tools tab also shows `Approval needed: ...` with a **Review** link that jumps to this tab. Pending Sampling and Elicitation requests are listed in every open browser window of the app; whichever window answers first settles the request.*

**Forms that ask for secrets** - the MCP spec says a server must not ask for passwords, API keys or payment details in a form. When a field's name, title or description looks like one (password, secret, token, API key, credential, private key, card number, CVV, SSN), the card names those fields and warns that a trustworthy server would send a link instead. The form still works; the warning is there so you decide knowingly.

#### Links (URL mode) { #url-elicitation }

A server can also ask you to finish something in your browser, such as signing in to a third party or paying, so that what you type there never passes through the playground. The playground tells every server it accepts both forms and links (`elicitation: { form, url }`, MCP 2025-11-25).

![A link card from MCP-Everything: the server's message, the countdown, LINK FROM MCP-EVERYTHING, the host example.com in large type, the full address with a copy button, and Open in browser, Decline and Cancel](../../assets/images/tutorials/tutorial-30-link-card.png){ loading=lazy }

A link request lands on the same tab, as a card that shows which server sent it, the site's host in large type, and the full address as plain text. Nothing is fetched or opened until you act:

- **Open in browser** opens the address in a new tab (in the desktop app, in your system browser). Only `http` and `https` addresses can be opened; any other scheme leaves only **Decline** and **Cancel**.
- After you open it, **I've finished** answers `accept`, and **Reopen in browser** opens it again. Opening alone sends nothing, so the server is not told you are done before you are.
- **Decline** and **Cancel** answer `decline` and `cancel`.
- When the server reports the flow finished (`notifications/elicitation/complete`), the card closes on its own and counts as accepted.

The card warns when the address uses plain `http`, when its host uses punycode or non-ASCII characters that can imitate another site, and when a user name sits before the host (`bank.example@evil.example`).

![A link card for http://admin@example.com.evil.test/login: the host example.com.evil.test in large type and two red warnings, one about the user name before the host and one about plain http](../../assets/images/tutorials/tutorial-30-risky-link.png){ loading=lazy }

A tool call can also fail because the server needs such a link first (error `-32042`). The playground then shows the link card for each address the error carries, waits for your answer within the same [approval wait](../human-in-the-loop.md#wait), and runs the tool again once you finish them. If you decline or cancel, or the wait runs out, the call fails with a message naming the address. This works for a call from the Tools tab and for one Agentic Chat makes.

**In Agentic Chat** - while a chat turn runs, a form or link request from any connected external server opens the same card in a dialog titled `<server> asks`, so you can answer without leaving the chat. The request also stays on this tab; whichever answers first settles it, and the dialog closes when the request is answered, expires, or the turn ends.

![The MCP-Everything asks dialog over an Agentic Chat turn, carrying the same link card for example.com](../../assets/images/tutorials/tutorial-30-chat-asks.png){ loading=lazy }

## From an AI client { #from-an-ai-client }

An AI client connected with the [management tools](management-tools.md#inspect) can do the Tools, Resources and Prompts tabs' work on a connected server: `saip_mcp_server_resources` and `saip_mcp_read_resource`, `saip_mcp_server_prompts` and `saip_mcp_get_prompt`, and, once you turn on the `mcp-call` category, `saip_mcp_call_tool`, which asks you before every call under the default approval mode. A question the server asks during such a call appears on the Elicitation tab here.

## Why every Inspector card uses the same layout

Every per-primitive card - `ToolPrimitive`, `ResourcePrimitive`, `PromptPrimitive`, `PingCard`, `SamplingRequestPrimitive`, `ElicitationRequestPrimitive`, `RootPrimitive` - applies `PrimitiveCardLayout.applyCardStyle` and uses `PrimitiveCardLayout.titleRow` for the icon + title + action-button header. Result panels are all `InlineResultPanel`. That consistency is intentional - once you understand how one card behaves, every other tab works the same way: title row → optional badges → description → typed inputs → action → inline result. The eight tabs differ only in which primitive they exercise.

Hands-on walkthrough against a server that implements all eight primitives: [Default MCP Servers → Examples → MCP-Everything](../default-mcp-catalog/examples.md#MCP-Everything).

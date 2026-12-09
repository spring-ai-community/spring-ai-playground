description: End-to-end Spring AI Playground tutorials - Tool Studio authoring, MCP servers, vector RAG, default-tool recipes, and Agentic Chat.

# Tutorials

These thirty-two tutorials take you from a single tool to an AI that operates the app for you. They follow the natural product workflow: build → validate → ground → compose.

- **Main path (1-8):** author a tool, connect an MCP server and index a document, then compose them in chat and in chains over the bundled default catalog.
- **Deep dives:** optional side trips off the main path, from the MCP protocol surface and the MCP Server Proxy to approvals, presets, files, images and documents in chat.
- **Shipping (16, 25, 26):** ship one API as its own MCP server, manage it from its own console and watch it in Grafana.
- **AI operates the app (18-22, 27):** an external AI reads the guides the app serves and does the work through the management MCP tools while you approve; tutorial 27 audits what it did next to what you did.
- **Closing pages (28-32):** five short pages on the MCP Registry, Add to AI, server questions, model questions and the document helpers.

The shipped chat default is **`qwen3.5:4b`** - fast, vision-capable, fine for the early tutorials. Switch to **`qwen3.5:9b`** or **`gemma4:e4b`** when you reach tutorials 4-7, where tool-calling reliability matters. Embeddings use **`qwen3-embedding:0.6b`** throughout. See [Picking a model](#picking-a-model) for the tradeoffs.

## How these tutorials connect

Each tutorial runs on its own in 4-25 minutes. The table says what each one builds and which tutorials to finish first; the diagrams below show the same links.

| Stage | Tutorials | What you build | Start after | Time |
|---|---|---|---|---|
| Main path | 1-3 | Reusable assets: a tool (1), an MCP connection (2) and an indexed document (3). | [Getting Started](../getting-started/index.md); 2 after 1 | 25 min |
| Main path | 4-6 | Those assets composed in chat: tools (4), RAG (5), then both in one turn (6). | 2 (for 4), 3 (for 5), 4 and 5 (for 6) | 18 min |
| Main path | 7-8 | Code-level chains over the bundled default catalog: two tools in the agent loop (7), then helpers chained inside one JS action (8). | 6 | 24 min |
| Deep dive | 9 | MCP Everything activated from the Default MCP Servers, with every Inspector primitive (Tools, Resources, Prompts, Ping, Notifications, Roots, Sampling, Elicitation) exercised end to end. | 2 | 12 min |
| Deep dive | 10 | A connected server's tool re-published through the built-in [MCP Server Proxy](../features/mcp-server/proxy.md), so chat and external clients can call it. | 2 | 8 min |
| Deep dive | 11-14 | A tool call approved in chat (11), a Prompt Library template turned into a preset (12), a file uploaded for the agent to analyze (13) and an image read by a vision model (14). | 4 | 27 min |
| Deep dive | 15 | Facts pulled from a document with a filesystem pipeline. | 13 | 6 min |
| Deep dive | 17 | A document attached to chat, with no indexing step. | 5 | 12 min |
| Deep dive | 23-24 | The [file and document tools](../features/default-tools/files.md): a local model edits files the way a coding agent does (23) and turns a folder of documents into a spreadsheet (24), with every write approved first. | 11 (for 23), 15 (for 24) | 14 min |
| Shipping | 16 | The capstone: a public REST API taken through Tool Studio, an approval gate and the built-in MCP server, then shipped with Shipyard as its own MCP server in Docker that any MCP client can connect to. | 8 and 11 | 25 min |
| Shipping | 25 | A shipped server's own console opened from the app: call its tools, read its dashboards and lock its screens with the server's bearer token. | 16 | 10 min |
| Shipping | 26 | The app and its shipped servers watched together in Grafana, with the dashboards that ship in the repository, one trace across both and an alert for a source that stops. | 25 | 25 min |
| AI operates the app | 18 | The authoring of tutorial 1 done by an external AI client over the [management MCP tools](../features/mcp-server/management-tools.md); you only approve or decline at the gates. | 1 and 16 | 20 min |
| AI operates the app | 19-22 | ChatGPT as the AI: it uses a knowledge server you shipped, adds a tool and ships a new version (19), registers an external server and exposes one of its tools behind approval, as you did in 10 (20), builds RAG knowledge from two documents, as you did in 3, and ships it as its own MCP server (21), then uses this app's chat as a sub-agent (22). Each page works for a person and for an AI client. | 16 and 18 (for 19), 19 (for 20 and 21), 20 and 21 (for 22) | 67 min |
| AI operates the app | 27 | What the AI did and what you did, read in one audit trail. | 20 | 15 min |
| Closing pages | 28-32 | A server found in the MCP Registry (28), an AI app connected with Add to AI (29), a server's questions answered (30), the model asking you (31) and a tool built on the document, archive and image helpers (32). | 2 (for 28), 1 (for 29 and 32), 9 (for 30), 4 (for 31) | 42 min |

In the diagrams, solid arrows are the main path, dotted arrows lead to an optional branch, and thick arrows are the shipping and AI-operated line. A tutorial that starts a branch appears again, in its own color, in the diagram of that branch.

### Main path

```mermaid
flowchart TB
  T1["1. Author a Tool<br/>Tool Studio"]
  T2["2. Connect MCP<br/>MCP Server"]
  T3["3. Index a Doc<br/>Vector Database"]
  T4["4. Chat + Tools<br/>Agentic Chat"]
  T5["5. Chat + RAG<br/>Agentic Chat"]
  T6["6. Tools + RAG<br/>Agentic Chat"]
  T7["7. Tool Chain<br/>Weather → Slack"]
  T8["8. Default Tool Recipes<br/>JS-action chains"]
  T1 --> T2
  T2 --> T4
  T3 --> T5
  T4 --> T6
  T5 --> T6
  T6 --> T7
  T7 --> T8
  classDef build fill:#eef2ff,stroke:#3F51B5,color:#1e1b4b
  classDef validate fill:#ecfdf5,stroke:#10b981,color:#064e3b
  classDef ground fill:#fff7ed,stroke:#f59e0b,color:#7c2d12
  classDef compose fill:#fdf2f8,stroke:#e11d48,color:#831843
  classDef bonus fill:#f5f3ff,stroke:#7c3aed,color:#4c1d95
  classDef ship fill:#fef2f2,stroke:#b91c1c,color:#7f1d1d
  class T1 build
  class T2 validate
  class T3 ground
  class T4,T5,T6,T7,T8 compose
```

### Shipping and the AI-operated line

```mermaid
flowchart TB
  T1["1. Author a Tool<br/>Tool Studio"]
  T3["3. Index a Doc<br/>Vector Database"]
  T8["8. Default Tool Recipes<br/>JS-action chains"]
  T10["10. Server Proxy<br/>Re-publish a tool"]
  T11["11. Approve in Chat<br/>Human-in-the-Loop"]
  T16["16. API to MCP Server<br/>publish + gate + ship"]
  T25["25. Manage a Shipped Server<br/>console, token, instances"]
  T26["26. Fleet in Grafana<br/>OTLP, dashboards, one trace"]
  T18["18. AI Authors a Tool<br/>management MCP tools"]
  T19["19. Knowledge Server to ChatGPT<br/>ship, extend, re-ship"]
  T20["20. AI Registers a Server<br/>catalog, proxy, HITL"]
  T21["21. AI Builds Knowledge<br/>ingest, pipeline, ship"]
  T22["22. AI Uses the Chat<br/>sub-agent over MCP"]
  T27["27. Audit the AI<br/>one trail, person and AI"]
  T8 ==> T16
  T11 -. gate .-> T16
  T16 ==> T25
  T25 ==> T26
  T1 -. by an AI .-> T18
  T16 ==> T18
  T16 ==> T19
  T18 ==> T19
  T10 -. by an AI .-> T20
  T19 ==> T20
  T3 -. by an AI .-> T21
  T19 ==> T21
  T20 ==> T22
  T21 ==> T22
  T20 ==> T27
  classDef build fill:#eef2ff,stroke:#3F51B5,color:#1e1b4b
  classDef validate fill:#ecfdf5,stroke:#10b981,color:#064e3b
  classDef ground fill:#fff7ed,stroke:#f59e0b,color:#7c2d12
  classDef compose fill:#fdf2f8,stroke:#e11d48,color:#831843
  classDef bonus fill:#f5f3ff,stroke:#7c3aed,color:#4c1d95
  classDef ship fill:#fef2f2,stroke:#b91c1c,color:#7f1d1d
  class T1 build
  class T3 ground
  class T8 compose
  class T10,T11 bonus
  class T16,T18,T19,T20,T21,T22,T25,T26,T27 ship
```

### Branches off tutorials 1 and 2

```mermaid
flowchart LR
  T1["1. Author a Tool<br/>Tool Studio"]
  T2["2. Connect MCP<br/>MCP Server"]
  T9["9. MCP Everything<br/>All 8 Primitives"]
  T10["10. Server Proxy<br/>Re-publish a tool"]
  T28["28. MCP Registry<br/>search, add, connect"]
  T29["29. Add to AI<br/>one click, one command"]
  T30["30. Server Questions<br/>forms and links"]
  T32["32. Document Tool<br/>doc, image, archive helpers"]
  T1 -. add to AI .-> T29
  T1 -. helpers .-> T32
  T2 -. deep dive .-> T9
  T2 -. proxy .-> T10
  T2 -. registry .-> T28
  T9 -. questions .-> T30
  classDef build fill:#eef2ff,stroke:#3F51B5,color:#1e1b4b
  classDef validate fill:#ecfdf5,stroke:#10b981,color:#064e3b
  classDef ground fill:#fff7ed,stroke:#f59e0b,color:#7c2d12
  classDef compose fill:#fdf2f8,stroke:#e11d48,color:#831843
  classDef bonus fill:#f5f3ff,stroke:#7c3aed,color:#4c1d95
  classDef ship fill:#fef2f2,stroke:#b91c1c,color:#7f1d1d
  class T1 build
  class T2 validate
  class T9,T10,T28,T29,T30,T32 bonus
```

### Branches off tutorials 4 and 5

```mermaid
flowchart LR
  T4["4. Chat + Tools<br/>Agentic Chat"]
  T5["5. Chat + RAG<br/>Agentic Chat"]
  T11["11. Approve in Chat<br/>Human-in-the-Loop"]
  T12["12. Template to Preset<br/>Prompt Library"]
  T13["13. Upload & Analyze<br/>requestFileUpload"]
  T14["14. Attach an Image<br/>native vision input"]
  T15["15. Investigate Documents<br/>Unix-pipeline tools"]
  T17["17. Attach a Document<br/>instant RAG in chat"]
  T23["23. Edit Files<br/>write, patch, approve"]
  T24["24. Documents to a Spreadsheet<br/>extract, tabulate, write"]
  T31["31. Model Asks You<br/>choices and image cards"]
  T4 -. approve .-> T11
  T4 -. preset .-> T12
  T4 -. upload .-> T13
  T4 -. vision .-> T14
  T4 -. choices .-> T31
  T11 -. files .-> T23
  T13 -. pipeline .-> T15
  T15 -. documents .-> T24
  T5 -. attach .-> T17
  classDef build fill:#eef2ff,stroke:#3F51B5,color:#1e1b4b
  classDef validate fill:#ecfdf5,stroke:#10b981,color:#064e3b
  classDef ground fill:#fff7ed,stroke:#f59e0b,color:#7c2d12
  classDef compose fill:#fdf2f8,stroke:#e11d48,color:#831843
  classDef bonus fill:#f5f3ff,stroke:#7c3aed,color:#4c1d95
  classDef ship fill:#fef2f2,stroke:#b91c1c,color:#7f1d1d
  class T4,T5 compose
  class T11,T12,T13,T14,T15,T17,T23,T24,T31 bonus
```

!!! abstract "What you'll need"
    - Spring AI Playground running on `http://localhost:8282`. Follow [Getting Started](../getting-started/index.md) first if you haven't.
    - Ollama running, with these models pulled:
        ```bash
        ollama pull qwen3.5:9b
        ollama pull gemma4:e4b
        ollama pull qwen3-embedding:0.6b
        ```
    - For Tutorial 7 only: `SLACK_WEBHOOK_URL` set in the launcher's Environment Variables.
    - For Tutorials 23 and 24: `gemma4:12b` (`ollama pull gemma4:12b`), which chains several tool calls in one turn more reliably than the smaller models.

## Tutorial list

<div class="grid cards" markdown>

-   :material-wrench:{ .lg .middle } **[1. Author and Validate a Tool](1-author-tool.md)**

    ---

    `getWeather` from Starter 5 → Local Pass → MCP exposure.  
    **8 min** · ★☆☆ · Tool Studio + MCP Server

-   :material-connection:{ .lg .middle } **[2. Connect an External MCP Server](2-external-mcp.md)**

    ---

    Streamable HTTP / STDIO / SSE / OAuth 2.1, validated in the Inspector.  
    **10 min** · ★★☆ · MCP Server

-   :material-file-document-plus:{ .lg .middle } **[3. Index a Document for RAG](3-index-document.md)**

    ---

    Upload → pick a reader → chunk → embed → similarity-search validate.  
    **7 min** · ★☆☆ · Vector Database

-   :material-chat-question:{ .lg .middle } **[4. Chat With Tools](4-chat-tools.md)**

    ---

    Real tool call from a chat turn - see plan → call → answer.  
    **5 min** · ★★☆ · Agentic Chat

-   :material-book-search:{ .lg .middle } **[5. Chat With RAG](5-chat-rag.md)**

    ---

    Grounded chat on the indexed document, then the same question through a staged pipeline.  
    **7 min** · ★★☆ · Agentic Chat + Vector Database

-   :material-merge:{ .lg .middle } **[6. Tools and RAG Together](6-tools-and-rag.md)**

    ---

    One turn that retrieves chunks AND calls a tool - full composition.  
    **6 min** · ★★★ · Agentic Chat (full)

-   :material-link-variant:{ .lg .middle } **[7. Weather to Slack - A Two-Tool Chain](7-weather-to-slack.md)**

    ---

    `getWeather` → `sendSlackMessage` in one prompt - the agent loop.  
    **4 min** · ★★★ · Agentic Chat

-   :material-source-branch:{ .lg .middle } **[8. Default Tool Recipes](8-default-tool-recipes.md)**

    ---

    Five new custom tools, each chaining default-tool helpers inside one JS action.  
    **20 min** · ★★★ · Tool Studio + Agentic Chat

-   :material-flask-outline:{ .lg .middle } **[9. MCP Everything: All 8 Primitives in One Walkthrough](9-mcp-everything.md)**

    ---

    Activate the reference test server from the Default MCP Servers catalog and exercise every Inspector primitive - Tools, Resources, Prompts, Ping, Notifications, Roots, Sampling, Elicitation - in one sitting. OS-specific Node install or Docker alternative.  
    **12 min** · ★★☆ · MCP Server (catalog + Inspector) · *deep dive*

-   :material-transit-connection-variant:{ .lg .middle } **[10. Proxy an MCP Server](10-proxy-external-tool.md)**

    ---

    Re-publish a whole MCP server - or a curated mix of several - through the built-in server, each tool risk-capped, HITL-gated, and logged; then call it from chat and external `/mcp` clients.  
    **8 min** · ★★☆ · MCP Server · *deep dive*

-   :material-account-check:{ .lg .middle } **[11. Approve a Tool in Chat](11-human-approval.md)**

    ---

    Turn on human-in-the-loop approval, then approve or decline a tool call live in chat.  
    **6 min** · ★★☆ · Tool Studio + Agentic Chat · *deep dive*

-   :material-clipboard-text:{ .lg .middle } **[12. Build a Preset from a Template](12-template-to-preset.md)**

    ---

    Fill a template's variables and save the assembled prompt as a named, reusable preset with the Save as preset dialog.  
    **6 min** · ★★☆ · Agentic Chat · *deep dive*

-   :material-file-upload:{ .lg .middle } **[13. Upload and Analyze a File](13-upload-a-file.md)**

    ---

    Upload a CSV or Excel file with the interactive requestFileUpload tool, then have the agent read and analyze it.  
    **7 min** · ★★☆ · Agentic Chat · *deep dive*

-   :material-image-search-outline:{ .lg .middle } **[14. Attach and Analyze Images](14-analyze-an-image.md)**

    ---

    Attach images to the chat, have a local vision model read them, turn their EXIF into a table and a map, then re-reference one later with describeImage.  
    **8 min** · ★☆☆ · Agentic Chat · *deep dive*

-   :material-text-box-search-outline:{ .lg .middle } **[15. Investigate Documents with a Pipeline](15-investigate-documents.md)**

    ---

    Upload a contract with the Document detective preset and pull facts out of it the Unix-pipeline way - find, grep, slice, quote with line numbers.  
    **6 min** · ★★☆ · Agentic Chat · *deep dive*

-   :material-server-network:{ .lg .middle } **[16. From a Public API to Your Own MCP Server](16-public-api-to-mcp-server.md)**

    ---

    Wrap an API you already have credentials for, gate it behind human approval, then ship it with Shipyard as its own MCP server that any MCP client can call.  
    **25 min** · ★★★ · Tool Studio + Agentic Chat + MCP Server + Shipyard · *capstone*

-   :material-file-document-plus-outline:{ .lg .middle } **[17. Attach a Document and Ask](17-attach-a-document.md)**

    ---

    Drop a document on the chat prompt, get a summary and pinpoint answers with no indexing step, then register it in the Vector Database with one click.  
    **12 min** · ★☆☆ · Agentic Chat + Vector Database · *deep dive*

-   :material-robot-outline:{ .lg .middle } **[18. Let an AI Author a Tool](18-ai-authors-a-tool.md)**

    ---

    Switch the management tools on with a bearer token, let an external AI client read the guide the app serves, then write, test and publish a tool over MCP, approve the publish, decline a call, and read what it did on the Safety dashboard.  
    **20 min** · ★★☆ · MCP Server + Tool Studio + Observability · *AI operates the app*

-   :material-ferry:{ .lg .middle } **[19. Ship a Knowledge Server and Hand It to ChatGPT](19-knowledge-server-to-chatgpt.md)**

    ---

    Index two documents, ship them with Shipyard as a knowledge MCP server in Docker, connect ChatGPT, let it add a tool and re-ship the server through the management tools, then compare its own monitoring report with the Safety dashboard.  
    **25 min** · ★★★ · Vector Database + Shipyard + MCP Server + Observability · *AI operates the app*

-   :material-lan-connect:{ .lg .middle } **[20. Let an AI Proxy External MCP Servers Through a Safety Net](20-ai-registers-an-mcp-server.md)**

    ---

    Connect your AI to the playground once and use external MCP servers through it: ChatGPT registers DeepWiki from the catalog, exposes one tool behind approval and calls it, and its own monitoring report matches the Safety dashboard. Tool composition, HITL and monitoring for every external server.  
    **12 min** · ★★☆ · MCP Server + Observability · *AI operates the app*

-   :material-database-arrow-right:{ .lg .middle } **[21. Let an AI Build and Ship a Knowledge Server](21-ai-builds-a-knowledge-server.md)**

    ---

    Two documents in, a dedicated MCP server out: ChatGPT ingests, builds the pipeline, checks it with a search, validates, ships and runs the container, and you approve only the docker command. Then any client asks the new server.  
    **15 min** · ★★★ · Vector Database + Shipyard + MCP Server + Observability · *AI operates the app*

-   :material-robot-outline:{ .lg .middle } **[22. Let an AI Use the Chat as a Sub-agent](22-ai-chat-as-a-subagent.md)**

    ---

    An external AI asks this app's Agentic Chat over MCP with tools and knowledge; the approval for a gated tool reaches you in your own client, and the turn lands in the chat history.  
    **15 min** · ★★☆ · MCP Server + Agentic Chat + Observability · *AI operates the app*

-   :material-file-edit-outline:{ .lg .middle } **[23. Edit Files with Approval](23-edit-files-with-approval.md)**

    ---

    A local model creates a file, edits it and applies a patch with `writeTextFile`, `editTextFile` and `applyPatch`, the way a coding agent does; every write waits at an approval dialog.  
    **6 min** · ★★☆ · Agentic Chat · *deep dive*

-   :material-table-arrow-down:{ .lg .middle } **[24. Documents to a Spreadsheet](24-documents-to-spreadsheet.md)**

    ---

    Point the model at a folder of PDF and Word invoices; it extracts each one with `extractDocumentText` and writes one Excel summary with `writeSpreadsheet`, after you approve the rows.  
    **8 min** · ★★☆ · Agentic Chat · *deep dive*

-   :material-console-network-outline:{ .lg .middle } **[25. Manage a Shipped Server from Its Console](25-manage-a-shipped-server.md)**

    ---

    Ship a two-tool server, run it behind a bearer token, and open its own console from the app without typing the token: call its tools, watch an outside call on its dashboard, switch with the Instances menu, and lock the screens again.  
    **10 min** · ★★☆ · Shipyard + MCP Server + Observability · *after the capstone*

-   :material-chart-timeline-variant:{ .lg .middle } **[26. Watch the Fleet in Grafana](26-watch-the-fleet-in-grafana.md)**

    ---

    Send the traces, metrics and logs of the app and a shipped server to one OpenTelemetry collector, import the dashboards, read every source on one screen, follow one tool call into the server and alert when a source stops.  
    **25 min** · ★★☆ · Observability + Shipyard + Grafana · *after the capstone*

-   :material-clipboard-text-search-outline:{ .lg .middle } **[27. Audit What the AI Did, and What You Did](27-audit-what-the-ai-did.md)**

    ---

    An AI registers a server, calls its tools and exposes one while you approve or deny; then you change something yourself and read both in one trail, on the dashboard, from the AI, after a restart and on disk.  
    **15 min** · ★★☆ · MCP Server + Observability · *AI operates, people govern*

-   :material-magnify:{ .lg .middle } **[28. Find a Server in the MCP Registry](28-find-a-server-in-the-registry.md)**

    ---

    Search the official MCP Registry from the MCP Server screen, tell entries apart by their pills, add a remote server with no key, confirm its high risk level and run one of its tools.  
    **8 min** · ★☆☆ · MCP Server · *deep dive*

-   :material-robot-outline:{ .lg .middle } **[29. Connect an AI App with Add to AI](29-connect-an-ai-app-with-add-to-ai.md)**

    ---

    Add the built-in MCP server to an editor in one click and to Claude Code with one copied command, check that it connects, then turn on a bearer token and see how the setup carries it.  
    **6 min** · ★☆☆ · Home + MCP Server · *deep dive*

-   :material-link-lock:{ .lg .middle } **[30. Answer a Server's Questions, Including a Sign-in Link](30-answer-a-servers-questions.md)**

    ---

    Answer a form and a link a server sends while its tool runs, read the warnings for a risky address, watch the call clock pause, and answer the same link from a chat.  
    **10 min** · ★★☆ · MCP Server + Agentic Chat · *deep dive*

-   :material-chat-question-outline:{ .lg .middle } **[31. Let the Model Ask You](31-let-the-model-ask-you.md)**

    ---

    The model asks a multiple-choice question with `askUserChoice`; answer with an option, your own words or Skip, then get a QR code back as an image card you can download.  
    **6 min** · ★☆☆ · Agentic Chat · *deep dive*

-   :material-file-cog-outline:{ .lg .middle } **[32. Build a Tool with the Document, Archive and Image Helpers](32-build-a-document-tool.md)**

    ---

    Write a tool that reads a PDF page, resizes a picture and zips both with `safety.doc`, `safety.image` and `safety.archive`, give it file access, read its reason codes and run it from chat behind an approval.  
    **12 min** · ★★☆ · Tool Studio + Agentic Chat · *deep dive*

</div>

## Picking a model

Tool calling and tool chaining quality depend heavily on the model. The selectable **Model** list in **Agentic Chat Setting** is driven by `application.yaml`'s `playground.chat.models`. The shipped default is the small one - start there, and only upgrade if a tool turn comes back empty.

=== "qwen3.5:4b (default)"
    The shipped default. **3.4 GB**. Fast on Apple Silicon, and the smallest build that ships vision tensors, so image attachments work out of the box. Use this for the chat sanity check **before** wiring up tools or RAG. Tool calling is best-effort - if a tool turn comes back empty, that is the signal to upgrade, not to rewrite the prompt.

=== "qwen3.5:9b"
    **6.6 GB**. Stronger tool calling and multi-turn reasoning. The first upgrade target when `qwen3.5:4b` skips a tool call.

=== "gemma4:e4b"
    **9.6 GB**. Strongest natural-language quality. Pick this for tutorial 7 (multi-step tool chains) where the model has to *reason about* a tool result rather than just call it.

=== "gpt-oss:20b"
    **13 GB**. OpenAI's open-weights reasoning model. A good cross-check when you suspect a result depends heavily on which model family you picked.

!!! tip "Where the model selector lives"
    Open Agentic Chat, click the **gear** icon at the top right, change `Model`, then click **Apply & New Chat**. The chat header reflects the change.

## Further Reading

- [Overview](../index.md): return to the main product overview and documentation map
- [Getting Started](../getting-started/index.md): install the app, configure providers, and choose a runtime
- [Architecture](../architecture.md): runtime layers, data flows, and extension points
- [Features](../features/index.md): the main product areas and what they do

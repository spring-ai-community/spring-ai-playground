videos: ep1 ep2
description: Default Tools - 247 ready-to-call JavaScript tools on eight pages - files and documents, web and research, developer, data and math, security, visualization cards, agent support and Korea - exposed through the built-in MCP server, OS-agnostic by design.

# Default Tools

**Where:** top navigation → **Tool Studio** - the default tools ship pre-loaded; tune the exposed subset in the **Built-in MCP Server Native Tools** drawer.

Spring AI Playground ships with **247 default tools**. They give a local model the working tools a cloud coding agent has (read and edit files, read the web, keep notes, ask you a question, draw a chart) and run them in the sandbox, where every tool shows a **Risk Level** and every tool that changes your files asks you first, except the two memory tools that write only the agent's own notes. They are ready the moment a model provider is connected, and every one is plain JavaScript you can open, copy and change in Tool Studio.

## What is in the box { #what-is-in-the-box }

| Page | Use it to | Tools | Risk Level | Keys |
|---|---|---|---|---|
| [Files & Documents](files.md) | Find, read, search, edit and patch local files; read and write PDF, Office, HWP, e-mail, spreadsheet, image and archive files | 44 | L3 to read, L4-L5 to change (always asks) | none |
| [Web & Research](web-research.md) | Read web pages and feeds; search encyclopedias, books and papers; look up places, routes, weather and money | 46 | L3 (the 4 URL readers ask) | 1 tool |
| [Developer](developer.md) | Check packages, CVEs and end-of-life dates; follow GitHub repositories; search Q&A; inspect domains and sites | 28 | L3 (3 site tools ask) | none |
| [Data, Math & Time](data-math-time.md) | Measure and transform text, reshape JSON and CSV, compute statistics and conversions, do date and time-zone math | 53 | L0 | none |
| [Security & Crypto](security.md) | Hash, sign and verify, issue JWTs and one-time codes, handle passwords, find personal data and secrets | 17 | L0 (one L3) | none |
| [Visualization & Cards](visualization.md) | Show charts, maps, tables, diagrams, images and QR codes, and draft emails and calendar events | 22 | L0 | none |
| [Agent](agent.md) | Keep notes during a long task, think step by step, ask you or request a file, hand work to another service | 11 | L0-L5 | 2 tools |
| [Korea](korea.md) | Korean crypto exchanges, search, prices, weather and public data, and Hangul helpers | 26 | L0 / L3 | 14 tools |

Each page groups its tools by task and maps to the categories you can filter by in Tool Studio. The directory [below](#browse-all-tools) searches all 247 at once.

## Coming from Claude Code or Codex { #coming-from-claude-code-or-codex }

If you know the built-in tools of a cloud coding agent, this is the closest default tool for each job. The **Coding Agent** preset exposes this file workflow in one step ([Tool Studio → presets](../tool-studio/index.md#pre-built-example-tools)).

| Job | Claude Code | Codex | Default tool |
|---|---|---|---|
| Read a text file | `Read` | - | [`readTextFile`](files.md#readTextFile), [`readMultipleFiles`](files.md#readMultipleFiles), [`sliceFile`](files.md#sliceFile) |
| Read a PDF or Office file | `Read` (PDF only) | - | [`extractDocumentText`](files.md#extractDocumentText), [`readPdfPages`](files.md#readPdfPages), [`readSpreadsheet`](files.md#readSpreadsheet) |
| Create a file | `Write` | `apply_patch` | [`writeTextFile`](files.md#writeTextFile) |
| Replace exact text | `Edit` | - | [`editTextFile`](files.md#editTextFile), [`multiEditTextFile`](files.md#multiEditTextFile), [`insertTextAtLine`](files.md#insertTextAtLine) |
| Apply a multi-file patch | - | `apply_patch` | [`applyPatch`](files.md#applyPatch) (same V4A format; no delete or move operations) |
| Read or edit a notebook | `Read`, `NotebookEdit` | - | [`readNotebook`](files.md#readNotebook), [`editNotebookCell`](files.md#editNotebookCell) |
| Find files by pattern | `Glob` | - | [`findFiles`](files.md#findFiles), [`directoryTree`](files.md#directoryTree) |
| Search file contents | `Grep` | - | [`searchInFiles`](files.md#searchInFiles), [`grepFile`](files.md#grepFile) |
| Fetch a web page | `WebFetch` | - | [`fetchAsMarkdown`](web-research.md#fetchAsMarkdown) |
| Search the web | `WebSearch` | `web_search` | [`googlePseSearch`](web-research.md#googlePseSearch) (key), [`searchNaver`](korea.md#searchNaver) (key); keyless reference search: [`searchWikipedia`](web-research.md#searchWikipedia), [`searchScholarlyWorks`](web-research.md#searchScholarlyWorks) |
| Keep notes in a memory directory | Anthropic API memory tool | - | [`memoryView`](agent.md#memoryView), [`memoryWrite`](agent.md#memoryWrite), [`memoryDelete`](agent.md#memoryDelete), [`memoryRename`](agent.md#memoryRename) (same commands) |
| Ask the user a question | `AskUserQuestion` | - | [`askUserChoice`](agent.md#askUserChoice) |
| Find the right tool | `ToolSearch` | - | built into Agentic Chat: [Self-equipping Agents](../agentic-chat/dynamic-tool-discovery.md) |

What is deliberately **not** a default tool: running shell commands or git, executing code, starting sub-agents, scheduling jobs, and controlling the screen or a browser. Each of those would step outside the sandbox that makes the rest safe to hand to a model. For calculations, use the [Data, Math & Time](data-math-time.md) tools instead of code execution.

## Risk Level { #risk-level }

Every tool carries a **Risk Level** (`L0`-`L5`) - the sandbox posture the [Safe Tool Specification](../../safe-tool-specification.md) computes from the tool's declared capabilities (`sandboxOverrides`). Lower = more sandboxed. Each tool's card shows its level; the same chip appears in Tool Studio's **Sandbox & Capabilities** pane.

!!! note "Two L0-L5 scales"
    This is the **sandbox** rubric (how far a JavaScript tool widens the local sandbox). External MCP servers reuse the same enum for a different question - see [MCP Server Safety](../../mcp-server-safety.md#risk-chip). The two never mix.

| Level | What it means for a tool | Default tools |
|---|---|---|
| <span class="rl rl-l0">L0 - Safest</span> | Pure compute - no network, no filesystem | 99: all of Data, Math & Time and Visualization & Cards, most of Security & Crypto, the Hangul helpers, and the agent's thinking and dialog tools |
| <span class="rl rl-l3">L3 - Scoped widening</span> | Allowlisted-host or `strict` `fetch`, or file *read* | 127: the web, research, developer and Korea tools, the file and document readers, `memoryView`, the two agent tools that send content to an outside service, and `checkPasswordBreached` |
| <span class="rl rl-l4">L4 - Broad access</span> | File *write* | 16: the file and document writers, and the two memory writers |
| <span class="rl rl-l5">L5 - Unsandboxed</span> | A `destructive` filesystem tool | 5: `moveFile`, `deleteFile`, `deleteDir`, `memoryDelete`, `memoryRename` |

The full rule set is in [AI Agent Tool Safety → Risk Level decision matrix](../../safety-architecture.md#risk-level-decision-matrix).

!!! question "Why no L1 or L2 here?"
    The sandbox rubric jumps from the `L0` baseline straight to `L3` the moment a tool declares *any* widening (network, file, or class change), so a default tool is never L1 or L2 by itself. You see `L2` only as the *effective* level of an L3 tool that asks for approval (below). `L1` and `L2` as inherent levels exist only in the [MCP server rubric](../../mcp-server-safety.md#risk-chip).

## Approval { #approval }

**28 tools ask before they run**, through [human-in-the-loop approval](../human-in-the-loop.md):

- the 17 file and document tools that create, change, move or delete files;
- the 7 tools that fetch a URL the model chooses (`fetchAsMarkdown`, `extractPageContent`, `fetchDocumentText`, `readFeed`, `scanSecurityHeaders`, `readSitemap`, `checkRobotsTxt`);
- `memoryDelete` and `memoryRename`;
- `openaiResponseGenerator` and `sendSlackMessage`, which send conversation content to an outside service.

The chip of a tool that asks for approval shows two levels with an arrow (`L4 → L3`): the first still drives sandbox permissions and the audit log; the second is one level lower, crediting the mandatory approval. A poisoned tool description forfeits the credit, and the call is denied outright if approval is unavailable. A test in the build keeps these rules: every file-writing or destructive tool and every tool that fetches a caller-chosen host must ask, with only `memoryWrite`, `knowledgeGraphMemory` and `whoisLookup` as reviewed exceptions.

## How these tools are made and checked { #how-tools-are-checked }

The maintainer writes the default tools with AI agents and checks every one before it ships. The build fails unless all of these hold:

- **Every tool passes a Test Run.** The test suite opens each of the 247 tools in Tool Studio and clicks the same **Test Run** button you do. Network tools run against a recorded HTTP response, so the check does not depend on the remote service being up.
- **Every tool has its own unit test** that asserts its output.
- **The approval rules hold.** Every tool that writes files, is destructive, or fetches a host the caller chooses asks for approval, with three reviewed exceptions: `memoryWrite` and `knowledgeGraphMemory` write only under `memories/`, and `whoisLookup` follows hosts the registry names. No default tool widens the class sandbox, uses a wildcard host or runs with an open network.
- **The declared safety block is the computed one.** Each tool's `toolSafety` block equals the posture the sandbox resolves from its `sandboxOverrides` (see the [Safe Tool Specification](../../safe-tool-specification.md)).
- **The shipped files are pinned.** An integrity manifest holds a hash of every default tool. A default tool whose definition no longer matches is marked tampered and blocked from exposure (see [MCP04](../../mcp-owasp-top-10.md#mcp04)).

A recorded response proves the tool handles the answer it was written for. A live service can still change its API after a release; report that as a bug.

!!! note "Tool pull requests are not accepted"
    An AI agent writes a working tool in minutes, so writing a tool is no longer the hard part; checking it is, and a tool that ships inside the app has to be checked by the people who ship it. Build your own in Tool Studio ([Fork a tool](#fork-a-tool)) under the same sandbox and Local Pass, and share it in [Discussions](https://github.com/spring-ai-community/spring-ai-playground/discussions) under Show and tell.

## Which tools are exposed { #exposure }

Every default tool is **Local-Passed** (published to the built-in MCP server) out of the box, except the 17 that still lack a required `${ENV_VAR}`; those stay **drafts** until you supply it. A **preset** decides something separate: which Local-Passed tools the server actually **exposes** to agents at boot (the default is **Starter 5**), with per-tool include / exclude rules on top. That preference lives in `<home>/spring-ai-playground/tool/save/default-tools-preference.json` and is chosen at setup - the desktop launcher's Default MCP Tools card, or CLI / yaml (full breakdown in [Tool Studio → Where preset choices live](../tool-studio/index.md#where-preset-choices-live)). Tool Studio's **Built-in MCP Server Native Tools** drawer then adjusts the exposed set tool by tool.

In Agentic Chat you rarely need to pick tools by hand: with dynamic tool discovery the model searches the published tools and equips only the ones the task needs. See [Self-equipping Agents](../agentic-chat/dynamic-tool-discovery.md).

<a id="one-exposed-set"></a>

!!! info "Two presets, one exposed set"
    The built-in MCP server publishes a **single** exposed-tool set. Four places change it, and the **last change wins**. At every start the app rebuilds the default-tool part of the set from `default-tools-preference.json`:

    1. **Startup tool preset** (`Starter 5`, `Everything`, ...) - establishes the initial exposed set, chosen once at setup and stored in that file. It is the baseline the server shows external MCP clients until a chat role or a drawer edit changes it.
    2. **Applying a chat prompt preset** (`Data wrangler`, `Log detective`, ...) - re-exposes exactly that role's tools, because the chat agent calls them through this same built-in server. It rewrites the preference file, so the new set also survives a restart, and a confirmation dialog lists it first.
    3. **Tool Studio's Native Tools drawer** - manual per-tool edits, applied live without changing the preference file. Tools you untick stay hidden after a restart and your own tools keep their setting, but a default tool you add beyond the current preset is exposed only until the next restart.
    4. **An AI client**, through the `saip_tools_set_exposure` [management tool](../mcp-server/management-tools.md#writing-a-tool) - the same edit as in the drawer, after you approve it.

    So the *tool* preset and the *prompt* preset are not two competing systems: they are entry points to the **same** setting at different moments. Because they share one set, applying a chat role also changes what external MCP clients see - which is why the confirmation dialog spells out the new exposure before you commit.

## Browse all 247 tools { #browse-all-tools }

Click a card to open its full reference on its page. The eight pages: [Files & Documents](files.md) · [Web & Research](web-research.md) · [Developer](developer.md) · [Data, Math & Time](data-math-time.md) · [Security & Crypto](security.md) · [Visualization & Cards](visualization.md) · [Agent](agent.md) · [Korea](korea.md).

**Filter modes**: pick a **Preset** for an exclusive view (just the tools in that preset, all other filters cleared); or combine a **search** keyword with one or more **Tag** / **Category** chips - search is AND, tag and category are OR (a card is shown when it matches *any* selected tag OR category and also matches the search keyword).

<div class="tool-directory" markdown>
<div class="tool-directory__preset">
<span class="tool-directory__chip-label">Preset</span> <button class="tool-directory__chip" data-group="preset" data-value="starter5" aria-pressed="false">Starter 5</button> <button class="tool-directory__chip" data-group="preset" data-value="coding-agent" aria-pressed="false">Coding Agent</button> <button class="tool-directory__chip" data-group="preset" data-value="research" aria-pressed="false">Research</button> <button class="tool-directory__chip" data-group="preset" data-value="dev-essentials" aria-pressed="false">Dev Essentials</button> <button class="tool-directory__chip" data-group="preset" data-value="korea-toolkit" aria-pressed="false">Korea Toolkit</button> <button class="tool-directory__chip" data-group="preset" data-value="file-toolkit" aria-pressed="false">File Toolkit</button> <button class="tool-directory__chip" data-group="preset" data-value="everything" aria-pressed="false">Everything</button>
</div>
<div class="tool-directory__controls">
<input type="search" class="tool-directory__search" placeholder="Search by name or description..." aria-label="Search tools">
<div class="tool-directory__chips">
<span class="tool-directory__chip-label">Tag</span> <button class="tool-directory__chip" data-group="tag" data-value="dev" aria-pressed="false">dev</button> <button class="tool-directory__chip" data-group="tag" data-value="document" aria-pressed="false">document</button> <button class="tool-directory__chip" data-group="tag" data-value="example" aria-pressed="false">example</button> <button class="tool-directory__chip" data-group="tag" data-value="finance" aria-pressed="false">finance</button> <button class="tool-directory__chip" data-group="tag" data-value="geo" aria-pressed="false">geo</button> <button class="tool-directory__chip" data-group="tag" data-value="github" aria-pressed="false">github</button> <button class="tool-directory__chip" data-group="tag" data-value="korea" aria-pressed="false">korea</button> <button class="tool-directory__chip" data-group="tag" data-value="network" aria-pressed="false">network</button> <button class="tool-directory__chip" data-group="tag" data-value="pipeline" aria-pressed="false">pipeline</button> <button class="tool-directory__chip" data-group="tag" data-value="research" aria-pressed="false">research</button> <button class="tool-directory__chip" data-group="tag" data-value="search" aria-pressed="false">search</button> <button class="tool-directory__chip" data-group="tag" data-value="util" aria-pressed="false">util</button> <button class="tool-directory__chip" data-group="tag" data-value="visualization" aria-pressed="false">visualization</button> <button class="tool-directory__chip" data-group="tag" data-value="weather" aria-pressed="false">weather</button>
</div>
<div class="tool-directory__chips">
<span class="tool-directory__chip-label">Category</span> <button class="tool-directory__chip" data-group="category" data-value="ai" aria-pressed="false">AI</button> <button class="tool-directory__chip" data-group="category" data-value="agent" aria-pressed="false">AGENT</button> <button class="tool-directory__chip" data-group="category" data-value="crypto" aria-pressed="false">CRYPTO</button> <button class="tool-directory__chip" data-group="category" data-value="data" aria-pressed="false">DATA</button> <button class="tool-directory__chip" data-group="category" data-value="datetime" aria-pressed="false">DATETIME</button> <button class="tool-directory__chip" data-group="category" data-value="encoding" aria-pressed="false">ENCODING</button> <button class="tool-directory__chip" data-group="category" data-value="file" aria-pressed="false">FILE</button> <button class="tool-directory__chip" data-group="category" data-value="math" aria-pressed="false">MATH</button> <button class="tool-directory__chip" data-group="category" data-value="messaging" aria-pressed="false">MESSAGING</button> <button class="tool-directory__chip" data-group="category" data-value="productivity" aria-pressed="false">PRODUCTIVITY</button> <button class="tool-directory__chip" data-group="category" data-value="security" aria-pressed="false">SECURITY</button> <button class="tool-directory__chip" data-group="category" data-value="text" aria-pressed="false">TEXT</button> <button class="tool-directory__chip" data-group="category" data-value="visualization" aria-pressed="false">VISUALIZATION</button> <button class="tool-directory__chip" data-group="category" data-value="web" aria-pressed="false">WEB</button>
</div>
</div>
<div class="tool-directory__count">Showing 247 of 247 tools</div>
<div class="tool-directory__list" markdown>

<div class="tcg-grid tcg-grid--directory" markdown>

<div class="tcg-card tcg-card--directory" data-name="listalloweddirectories" data-desc="reports the readable roots (anything under them can be read) and the working directory (the only writable location; a per-conversation subdirectory when run from a chat). call this first. uses safety.fs.readroots() / workspace()." data-category="file" data-tags="pipeline" data-preset="coding-agent,file-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#listAllowedDirectories" aria-label="Open listAllowedDirectories in Files & Documents">listAllowedDirectories</a>
<div class="tcg-name"><span class="tcg-name__text">listAllowedDirectories</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-folder-key-outline:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Reports the readable roots (anything under them can be read) and the working directory (the only writable location; a per-conversation subdirectory when run from a chat). Call this first. Uses safety.fs.readRoots() / workspace().
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; -</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="listdir" data-desc="lists the immediate entries (files and subdirectories) of a directory. entries in the working directory come back as relative names; entries elsewhere under a readable root come back as absolute paths. uses safety.fs.list()." data-category="file" data-tags="pipeline" data-preset="file-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#listDir" aria-label="Open listDir in Files & Documents">listDir</a>
<div class="tcg-name"><span class="tcg-name__text">listDir</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-folder-outline:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists the immediate entries (files and subdirectories) of a directory. Entries in the working directory come back as relative names; entries elsewhere under a readable root come back as absolute paths. Uses safety.fs.list().
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `dir`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="directorytree" data-desc="returns a recursive json tree of a directory, limited by depth and by a total entry count. directories come first, then files, each sorted by name; files carry their size in bytes and directories cut" data-category="file" data-tags="pipeline" data-preset="coding-agent,file-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#directoryTree" aria-label="Open directoryTree in Files & Documents">directoryTree</a>
<div class="tcg-name"><span class="tcg-name__text">directoryTree</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-tree:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Returns a recursive JSON tree of a directory, limited by depth and by a total entry count. Directories come first, then files, each sorted by name; files carry their size in bytes and directories cut off by the depth limit are marked truncated.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `dir` · `maxDepth` · `includeHidden` · `maxEntries`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="listdirwithsizes" data-desc="lists the immediate entries of a directory with type, size in bytes and last-modified time, plus totals. sort by &#x27;name&#x27; (a to z), &#x27;size&#x27; (largest first) or &#x27;mtime&#x27; (newest first); reverse flips the or" data-category="file" data-tags="pipeline" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#listDirWithSizes" aria-label="Open listDirWithSizes in Files & Documents">listDirWithSizes</a>
<div class="tcg-name"><span class="tcg-name__text">listDirWithSizes</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-harddisk:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists the immediate entries of a directory with type, size in bytes and last-modified time, plus totals. Sort by 'name' (A to Z), 'size' (largest first) or 'mtime' (newest first); reverse flips the order.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `dir` · `sortBy` · `reverse`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="statfile" data-desc="returns size, last-modified timestamp, and a directory flag for a path (relative under the working directory, or absolute under a readable root). uses safety.fs.stat()." data-category="file" data-tags="pipeline" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#statFile" aria-label="Open statFile in Files & Documents">statFile</a>
<div class="tcg-name"><span class="tcg-name__text">statFile</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-information-outline:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Returns size, last-modified timestamp, and a directory flag for a path (relative under the working directory, or absolute under a readable root). Uses safety.fs.stat().
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="findfiles" data-desc="recursively finds files matching a glob inside a directory. supports `*`, `?`, ``, `[abc]` and `{a,b}`, with optional max depth, type filter (&#x27;file&#x27; or &#x27;dir&#x27;), sorting and a result cap. uses safety.fs" data-category="file" data-tags="pipeline" data-preset="coding-agent,file-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#findFiles" aria-label="Open findFiles in Files & Documents">findFiles</a>
<div class="tcg-name"><span class="tcg-name__text">findFiles</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-folder-search-outline:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Recursively finds files matching a glob inside a directory. Supports `*`, `?`, `**`, `[abc]` and `{a,b}`, with optional max depth, type filter ('file' or 'dir'), sorting and a result cap. Uses safety.fs.find().
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `dir` · `glob` · `maxDepth` · `type` · `sortBy` · `maxResults`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="readtextfile" data-desc="reads a text file from disk and returns its contents as a single string. utf-8 by default; set `encoding` for legacy files (for example `auto` or `cp949`)." data-category="file" data-tags="pipeline" data-preset="coding-agent,file-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#readTextFile" aria-label="Open readTextFile in Files & Documents">readTextFile</a>
<div class="tcg-name"><span class="tcg-name__text">readTextFile</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-document-outline:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Reads a text file from disk and returns its contents as a single string. UTF-8 by default; set `encoding` for legacy files (for example `auto` or `CP949`).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `encoding`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="readmultiplefiles" data-desc="reads several utf-8 text files in one call. each file is read independently, so a missing or unreadable file is reported in its own entry while the others still succeed." data-category="file" data-tags="pipeline" data-preset="coding-agent,file-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#readMultipleFiles" aria-label="Open readMultipleFiles in Files & Documents">readMultipleFiles</a>
<div class="tcg-name"><span class="tcg-name__text">readMultipleFiles</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-multiple-outline:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Reads several UTF-8 text files in one call. Each file is read independently, so a missing or unreadable file is reported in its own entry while the others still succeed.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `paths` · `maxCharsPerFile`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="slicefile" data-desc="returns a slice of lines from a utf-8 text file (head / tail / range). `start` is 0-based inclusive, `end` is 0-based exclusive (python-style slice). negative values count from the end of the file. us" data-category="file" data-tags="pipeline" data-preset="coding-agent,file-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#sliceFile" aria-label="Open sliceFile in Files & Documents">sliceFile</a>
<div class="tcg-name"><span class="tcg-name__text">sliceFile</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-content-cut:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Returns a slice of lines from a UTF-8 text file (head / tail / range). `start` is 0-based inclusive, `end` is 0-based exclusive (Python-style slice). Negative values count from the end of the file. Uses safety.fs.slice().
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `start` · `end`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="linecount" data-desc="counts the lines in a utf-8 text file. uses safety.fs.linecount()." data-category="file" data-tags="pipeline" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#lineCount" aria-label="Open lineCount in Files & Documents">lineCount</a>
<div class="tcg-name"><span class="tcg-name__text">lineCount</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-counter:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Counts the lines in a UTF-8 text file. Uses safety.fs.lineCount().
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="grepfile" data-desc="searches a utf-8 text file for lines matching a regex (java syntax). returns an array of matching lines (optionally numbered). uses safety.fs.grep()." data-category="file" data-tags="pipeline" data-preset="file-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#grepFile" aria-label="Open grepFile in Files & Documents">grepFile</a>
<div class="tcg-name"><span class="tcg-name__text">grepFile</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-find-outline:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Searches a UTF-8 text file for lines matching a regex (Java syntax). Returns an array of matching lines (optionally numbered). Uses safety.fs.grep().
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `pattern` · `path` · `caseInsensitive` · `numbered` · `limit`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="searchinfiles" data-desc="recursively searches file contents across a directory tree for lines matching a regex, returning hits as `{ file, line, text }` (optionally with context lines), matching file paths, or per-file counts" data-category="file" data-tags="pipeline" data-preset="coding-agent,file-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#searchInFiles" aria-label="Open searchInFiles in Files & Documents">searchInFiles</a>
<div class="tcg-name"><span class="tcg-name__text">searchInFiles</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-text-search:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Recursively searches file **contents** across a directory tree for lines matching a regex, returning hits as `{ file, line, text }` (optionally with context lines), matching file paths, or per-file counts. Where `grepFile` scans one file, this opens every file under `dir` whose name matches `glob`. Uses safety.fs.searchInFiles().
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `pattern` · `dir` · `glob` · `caseInsensitive` · `maxDepth` · `limit` · `outputMode` · `contextBefore` · `contextAfter`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="outlinemarkdownfile" data-desc="returns the heading outline of a markdown file as a nested tree with 1-based line numbers. each heading carries the line where it starts and endline, the last line of its section (up to the next headi" data-category="file" data-tags="pipeline" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#outlineMarkdownFile" aria-label="Open outlineMarkdownFile in Files & Documents">outlineMarkdownFile</a>
<div class="tcg-name"><span class="tcg-name__text">outlineMarkdownFile</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-language-markdown-outline:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Returns the heading outline of a Markdown file as a nested tree with 1-based line numbers. Each heading carries the line where it starts and endLine, the last line of its section (up to the next heading of the same or higher level), ready for sliceFile.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `maxLevel`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="difffiles" data-desc="compares two text files line by line. in &#x27;lines&#x27; mode it returns the edit script with left and right line numbers (&#x27;=&#x27; unchanged, &#x27;-&#x27; only in left, &#x27;+&#x27; only in right); changesonly drops the unchanged" data-category="file" data-tags="pipeline" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#diffFiles" aria-label="Open diffFiles in Files & Documents">diffFiles</a>
<div class="tcg-name"><span class="tcg-name__text">diffFiles</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-compare:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Compares two text files line by line. In 'lines' mode it returns the edit script with left and right line numbers ('=' unchanged, '-' only in left, '+' only in right); changesOnly drops the unchanged lines.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `left` · `right` · `mode` · `changesOnly` · `title`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="sortfile" data-desc="sorts the lines of a utf-8 text file and returns the sorted lines as an array. options: reverse / numeric / caseinsensitive / unique. uses safety.fs.sort()." data-category="file" data-tags="pipeline" data-preset="file-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#sortFile" aria-label="Open sortFile in Files & Documents">sortFile</a>
<div class="tcg-name"><span class="tcg-name__text">sortFile</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-sort:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Sorts the lines of a UTF-8 text file and returns the sorted lines as an array. Options: reverse / numeric / caseInsensitive / unique. Uses safety.fs.sort().
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `reverse` · `numeric` · `caseInsensitive` · `unique`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="cutfilefields" data-desc="extracts selected fields from each line of a delimited file (csv/tsv/etc.). fields are 1-based; pass the field numbers to keep as an array. uses safety.fs.cut()." data-category="file" data-tags="pipeline" data-preset="file-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#cutFileFields" aria-label="Open cutFileFields in Files & Documents">cutFileFields</a>
<div class="tcg-name"><span class="tcg-name__text">cutFileFields</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-table-column:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Extracts selected fields from each line of a delimited file (CSV, TSV and similar). Pass the 1-based field numbers to keep as an array, e.g. [1, 3]. Uses safety.fs.cut().
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `fields` · `delimiter` · `regex`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="profilecsvfile" data-desc="profiles a csv file: for each column the inferred type (integer, number, boolean, date, string or empty), counts of empty and null-like values (null, na, n/a, nan, none), the number of distinct values" data-category="file" data-tags="pipeline" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#profileCsvFile" aria-label="Open profileCsvFile in Files & Documents">profileCsvFile</a>
<div class="tcg-name"><span class="tcg-name__text">profileCsvFile</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-table-search:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Profiles a CSV file: for each column the inferred type (integer, number, boolean, date, string or empty), counts of empty and null-like values (null, NA, N/A, NaN, None), the number of distinct values, and min/max for numeric and ISO date columns, plus sample rows.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `delimiter` · `hasHeader` · `sampleRows` · `maxRows`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="queryjsonfile" data-desc="extracts one value from a json file by path so that only the needed part of a large document is returned." data-category="file" data-tags="pipeline" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#queryJsonFile" aria-label="Open queryJsonFile in Files & Documents">queryJsonFile</a>
<div class="tcg-name"><span class="tcg-name__text">queryJsonFile</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-code-json:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Extracts one value from a JSON file by path so that only the needed part of a large document is returned.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `query` · `maxChars`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="readnotebook" data-desc="reads a jupyter notebook (.ipynb) and returns its cells in order: cell type, full source, and for code cells the execution count and a short summary of each output (stream text, text/plain result, mim" data-category="file" data-tags="pipeline" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#readNotebook" aria-label="Open readNotebook in Files & Documents">readNotebook</a>
<div class="tcg-name"><span class="tcg-name__text">readNotebook</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-notebook-outline:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Reads a Jupyter notebook (.ipynb) and returns its cells in order: cell type, full source, and for code cells the execution count and a short summary of each output (stream text, text/plain result, MIME types of rich outputs, error name and value).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `includeOutputs` · `maxOutputChars`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="writetextfile" data-desc="writes a utf-8 text file inside the working directory (creating parent directories as needed). overwrites any existing file. requires `filewrite` permission on the sandbox." data-category="file" data-tags="pipeline" data-preset="coding-agent" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#writeTextFile" aria-label="Open writeTextFile in Files & Documents">writeTextFile</a>
<div class="tcg-name"><span class="tcg-name__text">writeTextFile</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-edit-outline:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l4">L4</span></div>
<div class="tcg-body" markdown>
Writes a UTF-8 text file inside the working directory (creating parent directories as needed). Overwrites any existing file. Requires `fileWrite` permission on the sandbox.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `content`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="appendtextfile" data-desc="appends utf-8 text to the end of a file, creating it if absent. ideal for logs and incremental output. requires filewrite; gated by human-in-the-loop." data-category="file" data-tags="pipeline" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#appendTextFile" aria-label="Open appendTextFile in Files & Documents">appendTextFile</a>
<div class="tcg-name"><span class="tcg-name__text">appendTextFile</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-plus-outline:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l4">L4</span></div>
<div class="tcg-body" markdown>
Appends UTF-8 text to the **end** of a file, creating it if absent. Unlike `writeTextFile` (which overwrites), this adds after the existing bytes - ideal for logs and incremental output. Uses safety.fs.appendText().
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `content`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="edittextfile" data-desc="makes a targeted edit by replacing an exact substring without rewriting the whole file. oldstring must be unique unless replaceall is set. requires filewrite; gated by human-in-the-loop." data-category="file" data-tags="pipeline" data-preset="coding-agent" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#editTextFile" aria-label="Open editTextFile in Files & Documents">editTextFile</a>
<div class="tcg-name"><span class="tcg-name__text">editTextFile</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-replace-outline:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l4">L4</span></div>
<div class="tcg-body" markdown>
Makes a **targeted** edit by replacing an exact substring, without rewriting the whole file. By default `oldString` must occur exactly once (else rejected as ambiguous); `replaceAll` swaps every occurrence. Uses safety.fs.editText().
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `oldString` · `newString` · `replaceAll`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="inserttextatline" data-desc="inserts text into an existing text file after a given line, without rewriting the rest of the file. line 0 inserts at the very beginning and line n (the line count) appends at the end; anything larger" data-category="file" data-tags="pipeline" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#insertTextAtLine" aria-label="Open insertTextAtLine in Files & Documents">insertTextAtLine</a>
<div class="tcg-name"><span class="tcg-name__text">insertTextAtLine</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-text-box-plus-outline:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l4">L4</span></div>
<div class="tcg-body" markdown>
Inserts text into an existing text file after a given line, without rewriting the rest of the file. A `line` of 0 inserts at the very beginning and a `line` of N (the line count) appends at the end; anything larger is rejected.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `line` · `text`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="multiedittextfile" data-desc="applies several exact-string replacements to one text file in order, all or nothing. each edit sees the result of the edits before it." data-category="file" data-tags="pipeline" data-preset="coding-agent" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#multiEditTextFile" aria-label="Open multiEditTextFile in Files & Documents">multiEditTextFile</a>
<div class="tcg-name"><span class="tcg-name__text">multiEditTextFile</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-pencil-box-multiple-outline:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l4">L4</span></div>
<div class="tcg-body" markdown>
Applies several exact-string replacements to one text file in order, all or nothing. Each edit sees the result of the edits before it.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `edits`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="applypatch" data-desc="applies a multi-file patch inside the working directory." data-category="file" data-tags="pipeline" data-preset="coding-agent" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#applyPatch" aria-label="Open applyPatch in Files & Documents">applyPatch</a>
<div class="tcg-name"><span class="tcg-name__text">applyPatch</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-merge:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l4">L4</span></div>
<div class="tcg-body" markdown>
Applies a multi-file patch inside the working directory.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `patch` · `dryRun`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="editnotebookcell" data-desc="edits one cell of a jupyter notebook (.ipynb) and writes the notebook back as valid nbformat json." data-category="file" data-tags="pipeline" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#editNotebookCell" aria-label="Open editNotebookCell in Files & Documents">editNotebookCell</a>
<div class="tcg-name"><span class="tcg-name__text">editNotebookCell</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-notebook-edit-outline:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l4">L4</span></div>
<div class="tcg-body" markdown>
Edits one cell of a Jupyter notebook (.ipynb) and writes the notebook back as valid nbformat JSON.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `editMode` · `cellIndex` · `cellId` · `source` · `cellType`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="copyfile" data-desc="copies a file to a new location. source may be any readable file; destination must be inside the working directory. source is left intact. requires filewrite; gated by human-in-the-loop." data-category="file" data-tags="pipeline" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#copyFile" aria-label="Open copyFile in Files & Documents">copyFile</a>
<div class="tcg-name"><span class="tcg-name__text">copyFile</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-content-copy:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l4">L4</span></div>
<div class="tcg-body" markdown>
Copies a file to a new location. The source may be any **readable** file (anything under a readable root, including uploads); the destination must be inside the working directory. The source is left intact. Uses safety.fs.copy().
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `from` · `to`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="createdirectory" data-desc="creates a directory, including any missing parent directories, inside the working directory. succeeds without changes when the directory already exists and fails when a file has that name." data-category="file" data-tags="pipeline" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#createDirectory" aria-label="Open createDirectory in Files & Documents">createDirectory</a>
<div class="tcg-name"><span class="tcg-name__text">createDirectory</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-folder-plus-outline:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l4">L4</span></div>
<div class="tcg-body" markdown>
Creates a directory, including any missing parent directories, inside the working directory. Succeeds without changes when the directory already exists and fails when a file has that name.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="movefile" data-desc="moves or renames a file within the working directory. destructive: the source is removed and an existing destination is overwritten. requires filewrite plus the destructive flag; gated by human-in-the-loop." data-category="file" data-tags="pipeline" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#moveFile" aria-label="Open moveFile in Files & Documents">moveFile</a>
<div class="tcg-name"><span class="tcg-name__text">moveFile</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-move-outline:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l5">L5</span></div>
<div class="tcg-body" markdown>
Moves or renames a file within the working directory. **Destructive**: the source no longer exists at its old path afterwards, and an existing destination is overwritten. Uses safety.fs.move().
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `from` · `to`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="deletefile" data-desc="permanently deletes a single file from the working directory. destructive and irreversible. directories are rejected. requires filewrite plus the destructive flag; gated by human-in-the-loop." data-category="file" data-tags="pipeline" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#deleteFile" aria-label="Open deleteFile in Files & Documents">deleteFile</a>
<div class="tcg-name"><span class="tcg-name__text">deleteFile</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-remove-outline:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l5">L5</span></div>
<div class="tcg-body" markdown>
Permanently deletes a single file from the working directory. **Destructive** and irreversible. Directories are rejected - use `deleteDir`. Uses safety.fs.delete().
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="deletedir" data-desc="permanently deletes a directory and all of its contents recursively from the working directory. destructive and irreversible. the workspace root and plain files are rejected. requires filewrite plus the destructive flag; gated by human-in-the-loop." data-category="file" data-tags="pipeline" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#deleteDir" aria-label="Open deleteDir in Files & Documents">deleteDir</a>
<div class="tcg-name"><span class="tcg-name__text">deleteDir</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-folder-remove-outline:</div>
<div class="tcg-type">file · pipeline <span class="risk risk-l5">L5</span></div>
<div class="tcg-body" markdown>
Permanently deletes a directory **and all of its contents** (recursive) from the working directory. **Destructive** and irreversible. The workspace root itself and plain files are rejected. Uses safety.fs.deleteDir().
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="extractdocumenttext" data-desc="extracts the plain text of a document file: pdf, word (.docx/.doc), excel, powerpoint, hwp (v5), opendocument, epub, rtf, html and e-mail files." data-category="file" data-tags="document" data-preset="file-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#extractDocumentText" aria-label="Open extractDocumentText in Files & Documents">extractDocumentText</a>
<div class="tcg-name"><span class="tcg-name__text">extractDocumentText</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-document-outline:</div>
<div class="tcg-type">file · document <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Extracts the plain text of a document file: PDF, Word (.docx/.doc), Excel, PowerPoint, HWP (v5), OpenDocument, EPUB, RTF, HTML and e-mail files.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `startChar` · `maxChars`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="readpdfpages" data-desc="reads the text of a page range from a pdf file, 20 pages by default and at most 50 pages per call, together with the page count and document info." data-category="file" data-tags="document" data-preset="file-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#readPdfPages" aria-label="Open readPdfPages in Files & Documents">readPdfPages</a>
<div class="tcg-name"><span class="tcg-name__text">readPdfPages</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-pdf-box:</div>
<div class="tcg-type">file · document <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Reads the text of a page range from a PDF file, 20 pages by default and at most 50 pages per call, together with the page count and document info.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `startPage` · `endPage`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="readspreadsheet" data-desc="reads rows from an excel workbook (.xlsx or .xls) and lists its sheet names. cells come back typed: numbers, booleans, text, and dates as iso strings; formulas return their cached result." data-category="file" data-tags="document" data-preset="file-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#readSpreadsheet" aria-label="Open readSpreadsheet in Files & Documents">readSpreadsheet</a>
<div class="tcg-name"><span class="tcg-name__text">readSpreadsheet</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-table-outline:</div>
<div class="tcg-type">file · document <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Reads rows from an Excel workbook (.xlsx or .xls) and lists its sheet names. Cells come back typed: numbers, booleans, text, and dates as ISO strings; formulas return their cached result.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `sheet` · `sheetIndex` · `maxRows` · `header`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getdocumentmetadata" data-desc="reads the metadata of a document file without returning its text: content type, title, author, subject, creation and modification dates, page and word counts where the format records them, embedded at" data-category="file" data-tags="document" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#getDocumentMetadata" aria-label="Open getDocumentMetadata in Files & Documents">getDocumentMetadata</a>
<div class="tcg-name"><span class="tcg-name__text">getDocumentMetadata</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-information-outline:</div>
<div class="tcg-type">file · document <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Reads the metadata of a document file without returning its text: content type, title, author, subject, creation and modification dates, page and word counts where the format records them, embedded attachments, and the raw property list.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="reademailfile" data-desc="reads a saved e-mail message (.eml or outlook .msg) and returns its headers, plain-text body and the names of its attachments (attachment contents are not extracted)." data-category="file" data-tags="document" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#readEmailFile" aria-label="Open readEmailFile in Files & Documents">readEmailFile</a>
<div class="tcg-name"><span class="tcg-name__text">readEmailFile</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-email-outline:</div>
<div class="tcg-type">file · document <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Reads a saved e-mail message (.eml or Outlook .msg) and returns its headers, plain-text body and the names of its attachments (attachment contents are not extracted).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `startChar` · `maxChars`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="writespreadsheet" data-desc="writes an excel workbook (.xlsx) with one or more sheets." data-category="file" data-tags="document" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#writeSpreadsheet" aria-label="Open writeSpreadsheet in Files & Documents">writeSpreadsheet</a>
<div class="tcg-name"><span class="tcg-name__text">writeSpreadsheet</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-table-edit:</div>
<div class="tcg-type">file · document <span class="risk risk-l4">L4</span></div>
<div class="tcg-body" markdown>
Writes an Excel workbook (.xlsx) with one or more sheets.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `sheets`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="writeworddocument" data-desc="writes a word document (.docx) from a list of blocks: `{ type: &#x27;heading&#x27;, text, level }` (levels 1-6), `{ type: &#x27;paragraph&#x27;, text }` (newlines become line breaks), `{ type: &#x27;bullet&#x27; | &#x27;numbered&#x27;, item" data-category="file" data-tags="document" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#writeWordDocument" aria-label="Open writeWordDocument in Files & Documents">writeWordDocument</a>
<div class="tcg-name"><span class="tcg-name__text">writeWordDocument</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-word-outline:</div>
<div class="tcg-type">file · document <span class="risk risk-l4">L4</span></div>
<div class="tcg-body" markdown>
Writes a Word document (.docx) from a list of blocks: `{ type: 'heading', text, level }` (levels 1-6), `{ type: 'paragraph', text }` (newlines become line breaks), `{ type: 'bullet' | 'numbered', items }` and `{ type: 'table', rows, header }` (the first row is bold unless header is false; each cell is a string, number, boolean or null).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `blocks`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="hashfile" data-desc="computes a checksum of a file&#x27;s bytes: sha-256 (default), sha-384 or sha-512, plus sha-1 and md5 for comparing against published legacy checksums (not for security)." data-category="file" data-tags="document" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#hashFile" aria-label="Open hashFile in Files & Documents">hashFile</a>
<div class="tcg-name"><span class="tcg-name__text">hashFile</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-fingerprint:</div>
<div class="tcg-type">file · document <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Computes a checksum of a file's bytes: SHA-256 (default), SHA-384 or SHA-512, plus SHA-1 and MD5 for comparing against published legacy checksums (not for security).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `algorithm`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getimagemetadata" data-desc="reads an image file&#x27;s format, pixel size and exif details (camera make and model, capture time, exposure, orientation) without decoding the whole picture." data-category="file" data-tags="document" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#getImageMetadata" aria-label="Open getImageMetadata in Files & Documents">getImageMetadata</a>
<div class="tcg-name"><span class="tcg-name__text">getImageMetadata</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-image-search-outline:</div>
<div class="tcg-type">file · document <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Reads an image file's format, pixel size and EXIF details (camera make and model, capture time, exposure, orientation) without decoding the whole picture.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="resizeimage" data-desc="writes a smaller copy of an image so that its longer side is at most `maxside` pixels, keeping the aspect ratio (images already small enough keep their size)." data-category="file" data-tags="document" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#resizeImage" aria-label="Open resizeImage in Files & Documents">resizeImage</a>
<div class="tcg-name"><span class="tcg-name__text">resizeImage</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-resize:</div>
<div class="tcg-type">file · document <span class="risk risk-l4">L4</span></div>
<div class="tcg-body" markdown>
Writes a smaller copy of an image so that its longer side is at most `maxSide` pixels, keeping the aspect ratio (images already small enough keep their size).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `dest` · `maxSide` · `format`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="listarchiveentries" data-desc="lists the entries of an archive file without extracting it: zip, tar, tar.gz, tar.bz2, tar.xz, 7z and rar (rar4; rar5 is not supported)." data-category="file" data-tags="document" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#listArchiveEntries" aria-label="Open listArchiveEntries in Files & Documents">listArchiveEntries</a>
<div class="tcg-name"><span class="tcg-name__text">listArchiveEntries</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-archive-outline:</div>
<div class="tcg-type">file · document <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists the entries of an archive file without extracting it: zip, tar, tar.gz, tar.bz2, tar.xz, 7z and RAR (RAR4; RAR5 is not supported).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `maxEntries`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="extractarchive" data-desc="extracts an archive (zip, tar, tar.gz, tar.bz2, tar.xz, 7z or rar4) into a directory inside the working directory." data-category="file" data-tags="document" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#extractArchive" aria-label="Open extractArchive in Files & Documents">extractArchive</a>
<div class="tcg-name"><span class="tcg-name__text">extractArchive</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-package-variant:</div>
<div class="tcg-type">file · document <span class="risk risk-l4">L4</span></div>
<div class="tcg-body" markdown>
Extracts an archive (zip, tar, tar.gz, tar.bz2, tar.xz, 7z or RAR4) into a directory inside the working directory.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `destDir` · `overwrite`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="createziparchive" data-desc="creates a zip file from files and directories (directories are added recursively under their own name; symbolic links are skipped)." data-category="file" data-tags="document" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="files/#createZipArchive" aria-label="Open createZipArchive in Files & Documents">createZipArchive</a>
<div class="tcg-name"><span class="tcg-name__text">createZipArchive</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-zip-box-outline:</div>
<div class="tcg-type">file · document <span class="risk risk-l4">L4</span></div>
<div class="tcg-body" markdown>
Creates a zip file from files and directories (directories are added recursively under their own name; symbolic links are skipped).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `paths` · `dest`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Files & Documents</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="fetchasmarkdown" data-desc="fetches a web page (strict network mode, any public host) and converts its main content to markdown: headings, paragraphs, lists, tables, code blocks, links and images, with navigation, headers, foote" data-category="web" data-tags="" data-preset="coding-agent,research" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#fetchAsMarkdown" aria-label="Open fetchAsMarkdown in Web & Research">fetchAsMarkdown</a>
<div class="tcg-name"><span class="tcg-name__text">fetchAsMarkdown</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-language-markdown:</div>
<div class="tcg-type">web <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches a web page (strict network mode, any public host) and converts its main content to Markdown: headings, paragraphs, lists, tables, code blocks, links and images, with navigation, headers, footers and scripts removed.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `url` · `startIndex` · `maxLength` · `raw`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="extractpagecontent" data-desc="fetches a web page and extracts its main readable content + outbound links. uses the host-injected fetch (ssrf-defended in `strict` mode) and safety.parser.html for parsing." data-category="web" data-tags="example" data-preset="starter5" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#extractPageContent" aria-label="Open extractPageContent in Web & Research">extractPageContent</a>
<div class="tcg-name"><span class="tcg-name__text">extractPageContent</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-language-html5:</div>
<div class="tcg-type">web · example <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches a web page and extracts its main readable content and outbound links. Uses the host-injected fetch (SSRF-guarded in `strict` mode) and `safety.parser.html` for parsing.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `pageUrl`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="fetchdocumenttext" data-desc="downloads a document from a public url (pdf, word, excel, powerpoint, hwp, opendocument, epub, rtf or html) and extracts its plain text, paged with `startchar` and `maxchars` (default 20,000 character" data-category="web" data-tags="" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#fetchDocumentText" aria-label="Open fetchDocumentText in Web & Research">fetchDocumentText</a>
<div class="tcg-name"><span class="tcg-name__text">fetchDocumentText</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-download-outline:</div>
<div class="tcg-type">web <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Downloads a document from a public URL (PDF, Word, Excel, PowerPoint, HWP, OpenDocument, EPUB, RTF or HTML) and extracts its plain text, paged with `startChar` and `maxChars` (default 20,000 characters).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `url` · `startChar` · `maxChars`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="readfeed" data-desc="fetches an rss (0.9x, 1.0, 2.0) or atom feed from any public url and returns its entries with iso-8601 dates. doctype declarations in the feed are refused; feeds up to 5 mb." data-category="web" data-tags="" data-preset="research" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#readFeed" aria-label="Open readFeed in Web & Research">readFeed</a>
<div class="tcg-name"><span class="tcg-name__text">readFeed</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-rss:</div>
<div class="tcg-type">web <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches an RSS (0.9x, 1.0, 2.0) or Atom feed from any public URL and returns its entries with ISO-8601 dates. Feeds that contain a DOCTYPE declaration are refused, and feeds are limited to 5 MB.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `url` · `limit`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory t-google" data-name="googlepsesearch" data-desc="google programmable search engine query (custom search api). requires `google_api_key` and `google_pse_id` env vars." data-category="web" data-tags="example,search" data-preset="" data-env="GOOGLE_API_KEY,GOOGLE_PSE_ID" markdown>
<a class="tcg-stretched-link" href="web-research/#googlePseSearch" aria-label="Open googlePseSearch in Web & Research">googlePseSearch</a>
<div class="tcg-name"><span class="tcg-name__text">googlePseSearch</span> <span class="cost">🔑 × 2</span></div>
<div class="tcg-art" markdown>:simple-google:</div>
<div class="tcg-type">web · example · search <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Google Programmable Search Engine query (Custom Search API). Requires `GOOGLE_API_KEY` and `GOOGLE_PSE_ID` env vars.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `query` · `resultNum` · `startPage`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; `GOOGLE_API_KEY` · `GOOGLE_PSE_ID`</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory t-wiki" data-name="searchwikipedia" data-desc="looks up a wikipedia page summary by title. no authentication required. uses the public rest api at en.wikipedia.org/api/rest_v1/page/summary." data-category="web" data-tags="search" data-preset="starter5,research" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#searchWikipedia" aria-label="Open searchWikipedia in Web & Research">searchWikipedia</a>
<div class="tcg-name"><span class="tcg-name__text">searchWikipedia</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-wikipedia:</div>
<div class="tcg-type">web · search <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Looks up a Wikipedia page summary by title. No authentication required. Uses the public REST API at {lang}.wikipedia.org/api/rest_v1/page/summary.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `title` · `lang`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory t-wiki" data-name="querywikidata" data-desc="queries wikidata, either by running a read-only sparql query on the wikidata query service or by looking up one entity by q-id." data-category="web" data-tags="search" data-preset="research" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#queryWikidata" aria-label="Open queryWikidata in Web & Research">queryWikidata</a>
<div class="tcg-name"><span class="tcg-name__text">queryWikidata</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-wikidata:</div>
<div class="tcg-type">web · search <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Queries Wikidata, either by running a read-only SPARQL query on the Wikidata Query Service or by looking up one entity by Q-id.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `entityId` · `sparql` · `language` · `maxRows`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory t-wiki" data-name="getwikipediapageviews" data-desc="gets the daily or monthly page view series of one wikipedia article from the wikimedia analytics api (human traffic only, all platforms)." data-category="web" data-tags="search" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getWikipediaPageviews" aria-label="Open getWikipediaPageviews in Web & Research">getWikipediaPageviews</a>
<div class="tcg-name"><span class="tcg-name__text">getWikipediaPageviews</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-wikipedia:</div>
<div class="tcg-type">web · search <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Gets the daily or monthly page view series of one Wikipedia article from the Wikimedia Analytics API (human traffic only, all platforms).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `article` · `lang` · `days` · `startDate` · `endDate` · `granularity`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory t-wiki" data-name="defineword" data-desc="looks up dictionary definitions of a word from english wiktionary, grouped by the word&#x27;s language and part of speech, with up to two usage examples per sense." data-category="web" data-tags="search" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#defineWord" aria-label="Open defineWord in Web & Research">defineWord</a>
<div class="tcg-name"><span class="tcg-name__text">defineWord</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-book-alphabet:</div>
<div class="tcg-type">web · search <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Looks up dictionary definitions of a word from English Wiktionary, grouped by the word's language and part of speech, with up to two usage examples per sense.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `word` · `language`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="findwords" data-desc="finds english words by meaning, sound, spelling pattern (wildcards * and ?) or rhyme with the datamuse api, ranked by relevance." data-category="web" data-tags="search" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#findWords" aria-label="Open findWords in Web & Research">findWords</a>
<div class="tcg-name"><span class="tcg-name__text">findWords</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-alphabetical-variant:</div>
<div class="tcg-type">web · search <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Finds English words by meaning, sound, spelling pattern (wildcards \* and ?) or rhyme with the Datamuse API, ranked by relevance.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `meansLike` · `soundsLike` · `spelledLike` · `rhymesWith` · `topics` · `maxResults` · `includeDefinitions`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory t-wiki" data-name="searchcommonsimages" data-desc="searches freely licensed images on wikimedia commons and returns direct image and thumbnail urls with license and author credit for attribution." data-category="web" data-tags="search" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#searchCommonsImages" aria-label="Open searchCommonsImages in Web & Research">searchCommonsImages</a>
<div class="tcg-name"><span class="tcg-name__text">searchCommonsImages</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-image-multiple-outline:</div>
<div class="tcg-type">web · search <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Searches freely licensed images on Wikimedia Commons and returns direct image and thumbnail URLs with license and author credit for attribution.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `query` · `maxResults` · `thumbWidth`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="searchbooks" data-desc="searches books on open library by keywords and/or author, grouped as works with edition counts. no key required; open library asks clients to stay near 1 request per second and to use its data dumps i" data-category="web" data-tags="search" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#searchBooks" aria-label="Open searchBooks in Web & Research">searchBooks</a>
<div class="tcg-name"><span class="tcg-name__text">searchBooks</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-bookshelf:</div>
<div class="tcg-type">web · search <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Searches books on Open Library by keywords and/or author, grouped as works with edition counts. No key required; Open Library asks clients to stay near 1 request per second and to use its data dumps instead of bulk harvesting.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `query` · `author` · `language` · `maxResults`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getbookbyisbn" data-desc="looks up one book edition on open library by isbn-10 or isbn-13; the check digit is validated before the request." data-category="web" data-tags="search" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getBookByIsbn" aria-label="Open getBookByIsbn in Web & Research">getBookByIsbn</a>
<div class="tcg-name"><span class="tcg-name__text">getBookByIsbn</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-barcode:</div>
<div class="tcg-type">web · search <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Looks up one book edition on Open Library by ISBN-10 or ISBN-13; the check digit is validated before the request.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `isbn`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory t-arxiv" data-name="searcharxiv" data-desc="searches arxiv preprints via the public atom-feed api (no auth). results are parsed from xml." data-category="web" data-tags="search" data-preset="research" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#searchArxiv" aria-label="Open searchArxiv in Web & Research">searchArxiv</a>
<div class="tcg-name"><span class="tcg-name__text">searchArxiv</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-arxiv:</div>
<div class="tcg-type">web · search <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Searches arXiv preprints via the public Atom-feed API (no auth). Results are parsed from XML.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `query` · `max` · `sortBy`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="searchscholarlyworks" data-desc="searches scholarly works (articles, preprints, books, datasets) in the openalex index by keywords. no key required; casual use is free (about 10 requests per second), and keyless requests share a smal" data-category="web" data-tags="research" data-preset="research" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#searchScholarlyWorks" aria-label="Open searchScholarlyWorks in Web & Research">searchScholarlyWorks</a>
<div class="tcg-name"><span class="tcg-name__text">searchScholarlyWorks</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-school-outline:</div>
<div class="tcg-type">web · research <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Searches scholarly works (articles, preprints, books, datasets) in the OpenAlex index by keywords. No key required; casual use is free (about 10 requests per second), and keyless requests share a small daily budget per IP.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `query` · `maxResults` · `fromYear` · `openAccessOnly` · `sort`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getauthorprofile" data-desc="looks up a researcher profile in openalex by openalex author id (a5086198262), orcid (0000-0002-9322-3515), or name." data-category="web" data-tags="research" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getAuthorProfile" aria-label="Open getAuthorProfile in Web & Research">getAuthorProfile</a>
<div class="tcg-name"><span class="tcg-name__text">getAuthorProfile</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-account-school-outline:</div>
<div class="tcg-type">web · research <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Looks up a researcher profile in OpenAlex by OpenAlex author ID (A5086198262), ORCID (0000-0002-9322-3515), or name.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `author`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="resolvedoi" data-desc="resolves a doi to its crossref metadata record (title, authors, venue, publication date, citation count, license, abstract when deposited)." data-category="web" data-tags="research" data-preset="research" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#resolveDoi" aria-label="Open resolveDoi in Web & Research">resolveDoi</a>
<div class="tcg-name"><span class="tcg-name__text">resolveDoi</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-identifier:</div>
<div class="tcg-type">web · research <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Resolves a DOI to its Crossref metadata record (title, authors, venue, publication date, citation count, license, abstract when deposited).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `doi`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="searchcrossref" data-desc="searches crossref&#x27;s registry of doi metadata with a free-text bibliographic query (title words, author names, journal)." data-category="web" data-tags="research" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#searchCrossref" aria-label="Open searchCrossref in Web & Research">searchCrossref</a>
<div class="tcg-name"><span class="tcg-name__text">searchCrossref</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-book-search-outline:</div>
<div class="tcg-type">web · research <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Searches Crossref's registry of DOI metadata with a free-text bibliographic query (title words, author names, journal).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `query` · `maxResults` · `fromYear` · `workType`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getpapercitations" data-desc="lists papers that cite a given paper, from the semantic scholar academic graph. the paper can be a semantic scholar id, a bare doi, or a prefixed id such as doi:10.1038/nature14539, arxiv:2005.11401," data-category="web" data-tags="research" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getPaperCitations" aria-label="Open getPaperCitations in Web & Research">getPaperCitations</a>
<div class="tcg-name"><span class="tcg-name__text">getPaperCitations</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-format-quote-close:</div>
<div class="tcg-type">web · research <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists papers that cite a given paper, from the Semantic Scholar Academic Graph. The paper can be a Semantic Scholar ID, a bare DOI, or a prefixed ID such as DOI:10.1038/nature14539, ARXIV:2005.11401, CorpusId:215416146 or PMID:33283989.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `paperId` · `maxResults` · `offset`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="searchpubmed" data-desc="searches pubmed biomedical literature through ncbi e-utilities (esearch, then esummary for the matching records)." data-category="web" data-tags="research" data-preset="research" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#searchPubMed" aria-label="Open searchPubMed in Web & Research">searchPubMed</a>
<div class="tcg-name"><span class="tcg-name__text">searchPubMed</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-medical-bag:</div>
<div class="tcg-type">web · research <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Searches PubMed biomedical literature through NCBI E-utilities (esearch, then esummary for the matching records).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `query` · `maxResults` · `sort`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getpubmedabstract" data-desc="fetches one pubmed record with its full abstract through ncbi e-utilities efetch. structured abstracts keep their section labels (background:, methods:, ...)." data-category="web" data-tags="research" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getPubMedAbstract" aria-label="Open getPubMedAbstract in Web & Research">getPubMedAbstract</a>
<div class="tcg-name"><span class="tcg-name__text">getPubMedAbstract</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-text-box-outline:</div>
<div class="tcg-type">web · research <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches one PubMed record with its full abstract through NCBI E-utilities efetch. Structured abstracts keep their section labels (BACKGROUND:, METHODS:, ...).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `pmid`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="searchclinicaltrials" data-desc="searches registered clinical studies on clinicaltrials.gov (api v2) by condition, intervention and free text, optionally filtered by recruitment status." data-category="web" data-tags="research" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#searchClinicalTrials" aria-label="Open searchClinicalTrials in Web & Research">searchClinicalTrials</a>
<div class="tcg-name"><span class="tcg-name__text">searchClinicalTrials</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-flask-outline:</div>
<div class="tcg-type">web · research <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Searches registered clinical studies on ClinicalTrials.gov (API v2) by condition, intervention and free text, optionally filtered by recruitment status.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `condition` · `intervention` · `term` · `status` · `maxResults`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getdruglabel" data-desc="looks up the us fda drug label (structured product labeling) for a brand or generic drug name through openfda and returns its key sections clipped to 1,500 characters each." data-category="web" data-tags="research" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getDrugLabel" aria-label="Open getDrugLabel in Web & Research">getDrugLabel</a>
<div class="tcg-name"><span class="tcg-name__text">getDrugLabel</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-pill:</div>
<div class="tcg-type">web · research <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Looks up the US FDA drug label (structured product labeling) for a brand or generic drug name through openFDA and returns its key sections clipped to 1,500 characters each.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `drug`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="searchdrugadverseevents" data-desc="counts the most frequently reported adverse reactions for a drug in the fda adverse event reporting system (faers) through openfda." data-category="web" data-tags="research" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#searchDrugAdverseEvents" aria-label="Open searchDrugAdverseEvents in Web & Research">searchDrugAdverseEvents</a>
<div class="tcg-name"><span class="tcg-name__text">searchDrugAdverseEvents</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-alert-octagon-outline:</div>
<div class="tcg-type">web · research <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Counts the most frequently reported adverse reactions for a drug in the FDA Adverse Event Reporting System (FAERS) through openFDA.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `drug` · `seriousOnly` · `maxResults`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory t-osm" data-name="geocodeaddress" data-desc="forward-geocodes a free-form address to coordinates via openstreetmap nominatim (no key). nominatim's usage policy requires a descriptive user-agent and at most 1 req/s - the tool sends the user-agent." data-category="web" data-tags="geo" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#geocodeAddress" aria-label="Open geocodeAddress in Web & Research">geocodeAddress</a>
<div class="tcg-name"><span class="tcg-name__text">geocodeAddress</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-openstreetmap:</div>
<div class="tcg-type">web · geo <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Forward-geocodes a free-form address to coordinates via OpenStreetMap Nominatim (no key). Nominatim's usage policy requires a descriptive User-Agent (sent by the tool) and at most 1 request per second, so do not call it in a tight loop.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `address` · `limit`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory t-osm" data-name="reversegeocode" data-desc="reverse-geocodes a latitude/longitude to the nearest address via openstreetmap nominatim (no key). nominatim usage policy: at most 1 request per second and an identifying user-agent (sent by the tool)" data-category="web" data-tags="geo" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#reverseGeocode" aria-label="Open reverseGeocode in Web & Research">reverseGeocode</a>
<div class="tcg-name"><span class="tcg-name__text">reverseGeocode</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-map-marker-question-outline:</div>
<div class="tcg-type">web · geo <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Reverse-geocodes a latitude/longitude to the nearest address via OpenStreetMap Nominatim (no key). Nominatim usage policy: at most 1 request per second and an identifying User-Agent (sent by the tool); data © OpenStreetMap contributors, ODbL.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `latitude` · `longitude` · `zoom` · `language`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory t-osm" data-name="getroute" data-desc="computes a car, foot or bike route between two points with osrm (no key) and returns distance, duration and turn-by-turn steps." data-category="web" data-tags="geo" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getRoute" aria-label="Open getRoute in Web & Research">getRoute</a>
<div class="tcg-name"><span class="tcg-name__text">getRoute</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-directions:</div>
<div class="tcg-type">web · geo <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Computes a car, foot or bike route between two points with OSRM (no key) and returns distance, duration and turn-by-turn steps.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `fromLatitude` · `fromLongitude` · `toLatitude` · `toLongitude` · `profile` · `maxSteps`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getipinfo" data-desc="returns geolocation and asn info for an ip address (or the caller's ip if `ip` is omitted) via ipapi.co (no auth, 1000 req/day)." data-category="web" data-tags="geo" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getIpInfo" aria-label="Open getIpInfo in Web & Research">getIpInfo</a>
<div class="tcg-name"><span class="tcg-name__text">getIpInfo</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-ip-network-outline:</div>
<div class="tcg-type">web · geo <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Returns geolocation and ASN info for an IP address (or the public IP of the machine running Playground if `ip` is omitted) via ipapi.co (no auth, 1,000 req/day).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `ip`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getcountryinfo" data-desc="fetches country information from the open mledoze/countries dataset (via the jsDelivr CDN, no key) by partial or full name." data-category="web" data-tags="geo" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getCountryInfo" aria-label="Open getCountryInfo in Web & Research">getCountryInfo</a>
<div class="tcg-name"><span class="tcg-name__text">getCountryInfo</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-earth:</div>
<div class="tcg-type">web · geo <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches country information from the open mledoze/countries dataset (via the jsDelivr CDN, no key) by partial or full name.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `name`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getsunrisesunset" data-desc="returns sunrise / sunset / twilight times for a given lat-lon and date via sunrise-sunset.org (no auth)." data-category="web" data-tags="geo" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getSunriseSunset" aria-label="Open getSunriseSunset in Web & Research">getSunriseSunset</a>
<div class="tcg-name"><span class="tcg-name__text">getSunriseSunset</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-weather-sunset:</div>
<div class="tcg-type">web · geo <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Returns sunrise / sunset / twilight times for a given lat-lon and date via sunrise-sunset.org (no auth).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `latitude` · `longitude` · `date` · `timezone`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getpublicholidays" data-desc="returns public holidays for a given country and year via nager.date (no auth)." data-category="web" data-tags="" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getPublicHolidays" aria-label="Open getPublicHolidays in Web & Research">getPublicHolidays</a>
<div class="tcg-name"><span class="tcg-name__text">getPublicHolidays</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-calendar-star-outline:</div>
<div class="tcg-type">web <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Returns public holidays for a given country and year via Nager.Date (no auth).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `year` · `countryCode`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getweather" data-desc="free public weather lookup via wttr.in (no api key). returns a small json summary: { location, tempc, humidity, windspeed, winddirection }." data-category="web" data-tags="example,weather" data-preset="starter5" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getWeather" aria-label="Open getWeather in Web & Research">getWeather</a>
<div class="tcg-name"><span class="tcg-name__text">getWeather</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-weather-partly-cloudy:</div>
<div class="tcg-type">web · example · weather <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Free public weather lookup via wttr.in (no API key). Returns a small JSON summary: { location, tempC, humidity, windSpeed, windDirection }.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `location`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory t-meteo" data-name="getopenmeteoforecast" data-desc="fetches a multi-day weather forecast from open-meteo (no auth, 10k req/day for non-commercial). open-meteo serves official ecmwf/gfs/icon model output - far richer than wttr.in but requires lat/lon (u" data-category="web" data-tags="weather" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getOpenMeteoForecast" aria-label="Open getOpenMeteoForecast in Web & Research">getOpenMeteoForecast</a>
<div class="tcg-name"><span class="tcg-name__text">getOpenMeteoForecast</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-weather-cloudy-clock:</div>
<div class="tcg-type">web · weather <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches a multi-day weather forecast from Open-Meteo (no auth, 10k requests/day for non-commercial use). Open-Meteo serves official ECMWF/GFS/ICON model output - far richer than wttr.in but requires lat/lon (use `geocodeAddress` first if you only have a city name).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `latitude` · `longitude` · `days` · `timezone`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory t-meteo" data-name="gethistoricalweather" data-desc="fetches daily historical weather (era5 reanalysis, from 1940) for a location and date range from the open-meteo archive api (no key)." data-category="web" data-tags="weather" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getHistoricalWeather" aria-label="Open getHistoricalWeather in Web & Research">getHistoricalWeather</a>
<div class="tcg-name"><span class="tcg-name__text">getHistoricalWeather</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-weather-cloudy-clock:</div>
<div class="tcg-type">web · weather <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches daily historical weather (ERA5 reanalysis, from 1940) for a location and date range from the Open-Meteo archive API (no key).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `latitude` · `longitude` · `startDate` · `endDate` · `timezone`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory t-meteo" data-name="getairquality" data-desc="fetches current air quality and an hourly forecast for a location from the open-meteo air quality api (cams data, no key)." data-category="web" data-tags="weather" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getAirQuality" aria-label="Open getAirQuality in Web & Research">getAirQuality</a>
<div class="tcg-name"><span class="tcg-name__text">getAirQuality</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-air-filter:</div>
<div class="tcg-type">web · weather <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches current air quality and an hourly forecast for a location from the Open-Meteo air quality API (CAMS data, no key).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `latitude` · `longitude` · `days` · `timezone`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory t-meteo" data-name="getmarineforecast" data-desc="fetches a marine forecast (wave height, direction and period, swell, sea surface temperature) for a sea location from the open-meteo marine api (no key)." data-category="web" data-tags="weather" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getMarineForecast" aria-label="Open getMarineForecast in Web & Research">getMarineForecast</a>
<div class="tcg-name"><span class="tcg-name__text">getMarineForecast</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-waves:</div>
<div class="tcg-type">web · weather <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches a marine forecast (wave height, direction and period, swell, sea surface temperature) for a sea location from the Open-Meteo marine API (no key).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `latitude` · `longitude` · `days` · `timezone`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getweatheralerts" data-desc="lists active weather watches, warnings and advisories from the us national weather service api (api.weather.gov, no key; us states, territories and marine areas only)." data-category="web" data-tags="weather" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getWeatherAlerts" aria-label="Open getWeatherAlerts in Web & Research">getWeatherAlerts</a>
<div class="tcg-name"><span class="tcg-name__text">getWeatherAlerts</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-weather-lightning:</div>
<div class="tcg-type">web · weather <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists active weather watches, warnings and advisories from the US National Weather Service API (api.weather.gov, no key; US states, territories and marine areas only).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `area` · `latitude` · `longitude` · `severity` · `limit`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="gettides" data-desc="fetches tide predictions for a noaa co-ops station (us coasts and territories, no key), as high/low tides or hourly heights in station local time." data-category="web" data-tags="weather" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getTides" aria-label="Open getTides in Web & Research">getTides</a>
<div class="tcg-name"><span class="tcg-name__text">getTides</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-ferry:</div>
<div class="tcg-type">web · weather <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches tide predictions for a NOAA CO-OPS station (US coasts and territories, no key), as high/low tides or hourly heights in station local time.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `station` · `beginDate` · `days` · `datum` · `units` · `interval`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getspaceweather" data-desc="summarizes current space weather from noaa swpc public json products (no key): noaa r/s/g scale levels (radio blackout, solar radiation, geomagnetic storm) with the 3-day outlook, recent planetary k-i" data-category="web" data-tags="weather" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getSpaceWeather" aria-label="Open getSpaceWeather in Web & Research">getSpaceWeather</a>
<div class="tcg-name"><span class="tcg-name__text">getSpaceWeather</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-weather-sunny-alert:</div>
<div class="tcg-type">web · weather <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Summarizes current space weather from NOAA SWPC public JSON products (no key): NOAA R/S/G scale levels (radio blackout, solar radiation, geomagnetic storm) with the 3-day outlook, recent planetary K-index readings, and the latest alerts.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `kpReadings` · `alertLimit`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory t-usgs" data-name="getrecentearthquakes" data-desc="fetches recent earthquakes from the usgs public catalog (no auth)." data-category="web" data-tags="geo" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getRecentEarthquakes" aria-label="Open getRecentEarthquakes in Web & Research">getRecentEarthquakes</a>
<div class="tcg-name"><span class="tcg-name__text">getRecentEarthquakes</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-vibrate:</div>
<div class="tcg-type">web · geo <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches recent earthquakes from the USGS public catalog (no auth).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `minMagnitude` · `lookbackHours` · `limit`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getnaturalevents" data-desc="lists natural events (wildfires, severe storms, volcanoes, floods, sea and lake ice, and more) tracked by nasa eonet v3 (no key)." data-category="web" data-tags="geo" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getNaturalEvents" aria-label="Open getNaturalEvents in Web & Research">getNaturalEvents</a>
<div class="tcg-name"><span class="tcg-name__text">getNaturalEvents</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-volcano-outline:</div>
<div class="tcg-type">web · geo <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists natural events (wildfires, severe storms, volcanoes, floods, sea and lake ice, and more) tracked by NASA EONET v3 (no key).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `category` · `status` · `days` · `limit`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getissposition" data-desc="gets the current position of the international space station from the wheretheiss.at api (third-party community service, no key, roughly 1 request per second)." data-category="web" data-tags="geo" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getIssPosition" aria-label="Open getIssPosition in Web & Research">getIssPosition</a>
<div class="tcg-name"><span class="tcg-name__text">getIssPosition</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-satellite-variant:</div>
<div class="tcg-type">web · geo <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Gets the current position of the International Space Station from the wheretheiss.at API (third-party community service, no key, roughly 1 request per second).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `units`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory t-crypto" data-name="getcryptoprice" data-desc="fetches current crypto prices from coingecko&#x27;s public simple price api (no auth, about 10-30 requests per minute per ip). pass coin ids like &#x27;bitcoin,ethereum&#x27; and currency ids like &#x27;usd,krw&#x27;." data-category="web" data-tags="finance" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getCryptoPrice" aria-label="Open getCryptoPrice in Web & Research">getCryptoPrice</a>
<div class="tcg-name"><span class="tcg-name__text">getCryptoPrice</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-currency-btc:</div>
<div class="tcg-type">web · finance <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches current crypto prices from CoinGecko's public Simple Price API (no auth, about 10-30 requests per minute per IP). Pass coin ids like 'bitcoin,ethereum' and currency ids like 'usd,krw'.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `ids` · `currencies`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory t-currency" data-name="convertcurrency" data-desc="converts between fiat currencies using open.er-api.com daily reference rates (no key)." data-category="web" data-tags="finance" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#convertCurrency" aria-label="Open convertCurrency in Web & Research">convertCurrency</a>
<div class="tcg-name"><span class="tcg-name__text">convertCurrency</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-currency-usd:</div>
<div class="tcg-type">web · finance <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Converts between fiat currencies using open.er-api.com daily reference rates (no key).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `from` · `to` · `amount`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory t-currency" data-name="getfxhistory" data-desc="fetches a time series of currency exchange rates between two dates from the frankfurter api v2 (blended central bank reference rates, no key, no quota)." data-category="web" data-tags="finance" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getFxHistory" aria-label="Open getFxHistory in Web & Research">getFxHistory</a>
<div class="tcg-name"><span class="tcg-name__text">getFxHistory</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-currency-usd:</div>
<div class="tcg-type">web · finance <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches a time series of currency exchange rates between two dates from the Frankfurter API v2 (blended central bank reference rates, no key, no quota).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `base` · `quotes` · `startDate` · `endDate` · `group`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getworldbankindicator" data-desc="fetches yearly values of a world bank development indicator for one country or aggregate from the world bank api v2 (no key), e.g. gdp (ny.gdp.mktp.cd), population (sp.pop.totl), inflation (fp.cpi.tot" data-category="web" data-tags="finance" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="web-research/#getWorldBankIndicator" aria-label="Open getWorldBankIndicator in Web & Research">getWorldBankIndicator</a>
<div class="tcg-name"><span class="tcg-name__text">getWorldBankIndicator</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-bank-outline:</div>
<div class="tcg-type">web · finance <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches yearly values of a World Bank development indicator for one country or aggregate from the World Bank API v2 (no key), e.g. GDP (NY.GDP.MKTP.CD), population (SP.POP.TOTL), inflation (FP.CPI.TOTL.ZG).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `country` · `indicator` · `startYear` · `endYear`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Web & Research</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="checkpackagevulns" data-desc="checks open source packages for known vulnerabilities in the osv database (api.osv.dev, no key, no published rate limit)." data-category="web" data-tags="dev" data-preset="dev-essentials" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#checkPackageVulns" aria-label="Open checkPackageVulns in Developer">checkPackageVulns</a>
<div class="tcg-name"><span class="tcg-name__text">checkPackageVulns</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-shield-bug-outline:</div>
<div class="tcg-type">web · dev <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Checks open source packages for known vulnerabilities in the OSV database (api.osv.dev, no key, no published rate limit).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `ecosystem` · `name` · `version` · `packages`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getpackageinfo" data-desc="looks up an open source package version on deps.dev (api.deps.dev, google api terms of service, no key): licenses, security advisories, deprecation, links and recent versions." data-category="web" data-tags="dev" data-preset="dev-essentials" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#getPackageInfo" aria-label="Open getPackageInfo in Developer">getPackageInfo</a>
<div class="tcg-name"><span class="tcg-name__text">getPackageInfo</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-package-variant:</div>
<div class="tcg-type">web · dev <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Looks up an open source package version on deps.dev (api.deps.dev, no key, subject to the Google APIs Terms of Service): licenses, security advisories, deprecation, links and recent versions.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `ecosystem` · `name` · `version`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getpackageversions" data-desc="lists the published versions of a package straight from its registry: npm (registry.npmjs.org), pypi (pypi.org), maven central (repo1.maven.org), crates.io, go module proxy (proxy.golang.org), nuget (" data-category="web" data-tags="dev" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#getPackageVersions" aria-label="Open getPackageVersions in Developer">getPackageVersions</a>
<div class="tcg-name"><span class="tcg-name__text">getPackageVersions</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-tag-multiple-outline:</div>
<div class="tcg-type">web · dev <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists the published versions of a package straight from its registry: npm (registry.npmjs.org), PyPI (pypi.org), Maven Central (repo1.maven.org), crates.io, Go module proxy (proxy.golang.org), NuGet (api.nuget.org) or RubyGems (rubygems.org).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `ecosystem` · `name` · `limit` · `stableOnly`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getcve" data-desc="fetches cve records from the nist national vulnerability database (cve api 2.0, services.nvd.nist.gov). look up one cve by id or search descriptions by keyword." data-category="web" data-tags="dev" data-preset="dev-essentials" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#getCve" aria-label="Open getCve in Developer">getCve</a>
<div class="tcg-name"><span class="tcg-name__text">getCve</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-bug-outline:</div>
<div class="tcg-type">web · dev <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches CVE records from the NIST National Vulnerability Database (CVE API 2.0, services.nvd.nist.gov). Look up one CVE by id or search descriptions by keyword.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `cveId` · `keyword` · `exactMatch` · `resultsPerPage` · `startIndex`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getproducteol" data-desc="gets release cycles and end-of-life dates for a product (language, runtime, framework, os, database) from endoflife.date (api v1, no key)." data-category="web" data-tags="dev" data-preset="dev-essentials" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#getProductEol" aria-label="Open getProductEol in Developer">getProductEol</a>
<div class="tcg-name"><span class="tcg-name__text">getProductEol</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-calendar-remove-outline:</div>
<div class="tcg-type">web · dev <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Gets release cycles and end-of-life dates for a product (language, runtime, framework, OS, database) from endoflife.date (API v1, no key).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `product` · `release` · `limit`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="listimagetags" data-desc="lists tags of a public docker hub image repository (hub.docker.com api v2), newest first. official images such as &#x27;nginx&#x27; map to the &#x27;library&#x27; namespace." data-category="web" data-tags="dev" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#listImageTags" aria-label="Open listImageTags in Developer">listImageTags</a>
<div class="tcg-name"><span class="tcg-name__text">listImageTags</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-docker:</div>
<div class="tcg-type">web · dev <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists tags of a public Docker Hub image repository (hub.docker.com API v2), newest first. Official images such as 'nginx' map to the 'library' namespace.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `image` · `pageSize` · `page`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory t-github" data-name="getgithubrepo" data-desc="fetches public metadata for a github repository (no authentication needed; subject to github's 60 requests/hour anonymous rate limit)." data-category="web" data-tags="github" data-preset="dev-essentials" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#getGithubRepo" aria-label="Open getGithubRepo in Developer">getGithubRepo</a>
<div class="tcg-name"><span class="tcg-name__text">getGithubRepo</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches public metadata for a GitHub repository (no authentication needed; subject to GitHub's anonymous quota of 60 requests per hour).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `owner` · `repo`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory t-github" data-name="searchgithubrepos" data-desc="searches public github repositories by query (no auth - anonymous limit 10 requests/minute)." data-category="web" data-tags="github,search" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#searchGithubRepos" aria-label="Open searchGithubRepos in Developer">searchGithubRepos</a>
<div class="tcg-name"><span class="tcg-name__text">searchGithubRepos</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github · search <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Searches public GitHub repositories by query (no auth, anonymous quota 10 requests per minute).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `query` · `sort` · `perPage`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory t-github" data-name="getgithubuser" data-desc="fetches public profile information for a github user or organization (no auth - 60 req/h anonymous)." data-category="web" data-tags="github" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#getGithubUser" aria-label="Open getGithubUser in Developer">getGithubUser</a>
<div class="tcg-name"><span class="tcg-name__text">getGithubUser</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches public profile information for a GitHub user or organization (no auth, anonymous quota 60 requests per hour).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `login`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory t-github" data-name="listgithubrepocontributors" data-desc="lists top contributors to a public github repository (no auth)." data-category="web" data-tags="github" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#listGithubRepoContributors" aria-label="Open listGithubRepoContributors in Developer">listGithubRepoContributors</a>
<div class="tcg-name"><span class="tcg-name__text">listGithubRepoContributors</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists top contributors to a public GitHub repository (no auth).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `owner` · `repo` · `perPage`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory t-github" data-name="listgithubrepoissues" data-desc="lists issues on a public github repository (no auth). pull requests are left out. anonymous quota 60 requests per hour." data-category="web" data-tags="github" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#listGithubRepoIssues" aria-label="Open listGithubRepoIssues in Developer">listGithubRepoIssues</a>
<div class="tcg-name"><span class="tcg-name__text">listGithubRepoIssues</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists issues on a public GitHub repository (no auth). Pull requests are left out. Anonymous quota 60 requests per hour.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `owner` · `repo` · `state` · `perPage` · `page`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory t-github" data-name="searchgithubissues" data-desc="searches issues and pull requests across public github repositories (get /search/issues, no auth). supports github search qualifiers in the query such as repo:, label:, state:, author:." data-category="web" data-tags="github" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#searchGithubIssues" aria-label="Open searchGithubIssues in Developer">searchGithubIssues</a>
<div class="tcg-name"><span class="tcg-name__text">searchGithubIssues</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Searches issues and pull requests across public GitHub repositories (GET /search/issues, no auth). Supports GitHub search qualifiers in the query such as repo:, label:, state:, author:.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `query` · `type` · `sort` · `order` · `perPage` · `page`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory t-github" data-name="listgithubreporeleases" data-desc="lists releases on a public github repository (no auth)." data-category="web" data-tags="github" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#listGithubRepoReleases" aria-label="Open listGithubRepoReleases in Developer">listGithubRepoReleases</a>
<div class="tcg-name"><span class="tcg-name__text">listGithubRepoReleases</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists releases on a public GitHub repository (no auth).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `owner` · `repo` · `perPage`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory t-github" data-name="getgithublatestrelease" data-desc="fetches the latest non-draft, non-prerelease release of a public github repository (no auth)." data-category="web" data-tags="github" data-preset="dev-essentials" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#getGithubLatestRelease" aria-label="Open getGithubLatestRelease in Developer">getGithubLatestRelease</a>
<div class="tcg-name"><span class="tcg-name__text">getGithubLatestRelease</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches the latest non-draft, non-prerelease release of a public GitHub repository (no auth).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `owner` · `repo`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory t-github" data-name="getgithubfilecontent" data-desc="fetches the raw text content of a file from a public github repository (no auth)." data-category="web" data-tags="github" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#getGithubFileContent" aria-label="Open getGithubFileContent in Developer">getGithubFileContent</a>
<div class="tcg-name"><span class="tcg-name__text">getGithubFileContent</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches the raw text content of a file from a public GitHub repository (no auth).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `owner` · `repo` · `path` · `ref`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory t-github" data-name="listgithubcommits" data-desc="lists commits of a public github repository, newest first (get /repos/{owner}/{repo}/commits, no auth, anonymous quota 60 requests per hour)." data-category="web" data-tags="github" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#listGithubCommits" aria-label="Open listGithubCommits in Developer">listGithubCommits</a>
<div class="tcg-name"><span class="tcg-name__text">listGithubCommits</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists commits of a public GitHub repository, newest first (GET /repos/{owner}/{repo}/commits, no auth, anonymous quota 60 requests per hour).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `owner` · `repo` · `sha` · `path` · `author` · `since` · `until` · `perPage` · `page`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory t-github" data-name="listgithubpulls" data-desc="lists pull requests of a public github repository (get /repos/{owner}/{repo}/pulls, no auth, anonymous quota 60 requests per hour)." data-category="web" data-tags="github" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#listGithubPulls" aria-label="Open listGithubPulls in Developer">listGithubPulls</a>
<div class="tcg-name"><span class="tcg-name__text">listGithubPulls</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists pull requests of a public GitHub repository (GET /repos/{owner}/{repo}/pulls, no auth, anonymous quota 60 requests per hour).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `owner` · `repo` · `state` · `base` · `sort` · `direction` · `perPage` · `page`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory t-github" data-name="getgithubpullfiles" data-desc="lists the files changed by a github pull request with per-file line counts and the diff patch (get /repos/{owner}/{repo}/pulls/{number}/files, no auth, anonymous quota 60 requests per hour)." data-category="web" data-tags="github" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#getGithubPullFiles" aria-label="Open getGithubPullFiles in Developer">getGithubPullFiles</a>
<div class="tcg-name"><span class="tcg-name__text">getGithubPullFiles</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists the files changed by a GitHub pull request with per-file line counts and the diff patch (GET /repos/{owner}/{repo}/pulls/{number}/files, no auth, anonymous quota 60 requests per hour).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `owner` · `repo` · `number` · `includePatch` · `perPage` · `page`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory t-github" data-name="listgithubadvisories" data-desc="lists github&#x27;s global security advisories (get /advisories, no auth, anonymous quota 60 requests per hour), newest first." data-category="web" data-tags="github,dev" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#listGithubAdvisories" aria-label="Open listGithubAdvisories in Developer">listGithubAdvisories</a>
<div class="tcg-name"><span class="tcg-name__text">listGithubAdvisories</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github · dev <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists GitHub's global security advisories (GET /advisories, no auth, anonymous quota 60 requests per hour), newest first.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `ghsaId` · `cveId` · `ecosystem` · `packageName` · `severity` · `type` · `perPage`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory t-stack" data-name="searchstackoverflow" data-desc="searches stack overflow questions via the public stack exchange api (anonymous, capped at 300 requests / ip / day)." data-category="web" data-tags="search" data-preset="dev-essentials" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#searchStackOverflow" aria-label="Open searchStackOverflow in Developer">searchStackOverflow</a>
<div class="tcg-name"><span class="tcg-name__text">searchStackOverflow</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-stackoverflow:</div>
<div class="tcg-type">web · search <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Searches Stack Overflow questions via the public Stack Exchange API (anonymous, capped at 300 requests / IP / day).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `query` · `pageSize` · `sort` · `tags`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory t-hn" data-name="searchhackernews" data-desc="searches hacker news stories and comments via the public algolia hn search api (no auth needed)." data-category="web" data-tags="search" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#searchHackerNews" aria-label="Open searchHackerNews in Developer">searchHackerNews</a>
<div class="tcg-name"><span class="tcg-name__text">searchHackerNews</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-ycombinator:</div>
<div class="tcg-type">web · search <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Searches Hacker News stories and comments via the public Algolia HN Search API (no auth needed).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `query` · `hits` · `tag`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="dnslookup" data-desc="resolves dns records over https using the public json apis of cloudflare (cloudflare-dns.com) or google public dns (dns.google)." data-category="web" data-tags="network" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#dnsLookup" aria-label="Open dnsLookup in Developer">dnsLookup</a>
<div class="tcg-name"><span class="tcg-name__text">dnsLookup</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-dns-outline:</div>
<div class="tcg-type">web · network <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Resolves DNS records over HTTPS using the public JSON APIs of Cloudflare (cloudflare-dns.com) or Google Public DNS (dns.google).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `name` · `type` · `resolver`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="whoislookup" data-desc="looks up registration data for a domain, ip address or autonomous system over rdap, the successor to whois. finds the authoritative registry through the iana bootstrap files (data.iana.org), then quer" data-category="web" data-tags="network" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#whoisLookup" aria-label="Open whoisLookup in Developer">whoisLookup</a>
<div class="tcg-name"><span class="tcg-name__text">whoisLookup</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-card-search-outline:</div>
<div class="tcg-type">web · network <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Looks up registration data for a domain, IP address or autonomous system over RDAP, the successor to WHOIS. Finds the authoritative registry through the IANA bootstrap files (data.iana.org), then queries that registry's RDAP server, so the host varies (strict network mode).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `query`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="scansecurityheaders" data-desc="fetches a url (strict network mode, any public host) and grades its http security headers locally: content-security-policy, strict-transport-security, x-content-type-options, frame-ancestors or x-fram" data-category="web" data-tags="network" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#scanSecurityHeaders" aria-label="Open scanSecurityHeaders in Developer">scanSecurityHeaders</a>
<div class="tcg-name"><span class="tcg-name__text">scanSecurityHeaders</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-shield-search:</div>
<div class="tcg-type">web · network <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches a URL (strict network mode, any public host) and grades its HTTP security headers locally: Content-Security-Policy, Strict-Transport-Security, X-Content-Type-Options, frame-ancestors or X-Frame-Options, Referrer-Policy and Permissions-Policy.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `url`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="checkrobotstxt" data-desc="reads a site&#x27;s robots.txt (strict network mode, any public host) and decides whether a user agent may crawl a url, following rfc 9309: the most specific matching group, longest matching rule, allow wi" data-category="web" data-tags="" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#checkRobotsTxt" aria-label="Open checkRobotsTxt in Developer">checkRobotsTxt</a>
<div class="tcg-name"><span class="tcg-name__text">checkRobotsTxt</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-robot-outline:</div>
<div class="tcg-type">web <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Reads a site's robots.txt (strict network mode, any public host) and decides whether a user agent may crawl a URL, following RFC 9309: the most specific matching group, longest matching rule, Allow winning ties, '\*' and '$' wildcards.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `url` · `userAgent`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="readsitemap" data-desc="reads a website&#x27;s xml sitemap or sitemap index (strict network mode, any public host). a bare site url reads /sitemap.xml." data-category="web" data-tags="" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#readSitemap" aria-label="Open readSitemap in Developer">readSitemap</a>
<div class="tcg-name"><span class="tcg-name__text">readSitemap</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-sitemap-outline:</div>
<div class="tcg-type">web <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Reads a website's XML sitemap or sitemap index (strict network mode, any public host). A bare site URL reads /sitemap.xml.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `url` · `limit`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getarchivedsnapshot" data-desc="finds the internet archive wayback machine snapshot closest to a date for a url (wayback availability api, archive.org, no key)." data-category="web" data-tags="network" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#getArchivedSnapshot" aria-label="Open getArchivedSnapshot in Developer">getArchivedSnapshot</a>
<div class="tcg-name"><span class="tcg-name__text">getArchivedSnapshot</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-history:</div>
<div class="tcg-type">web · network <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Finds the Internet Archive Wayback Machine snapshot closest to a date for a URL (Wayback availability API, archive.org, no key).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `url` · `timestamp`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="listsnapshots" data-desc="lists wayback machine captures of a url from the internet archive cdx server (web.archive.org, no key), oldest first." data-category="web" data-tags="network" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="developer/#listSnapshots" aria-label="Open listSnapshots in Developer">listSnapshots</a>
<div class="tcg-name"><span class="tcg-name__text">listSnapshots</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-timeline:</div>
<div class="tcg-type">web · network <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists Wayback Machine captures of a URL from the Internet Archive CDX server (web.archive.org, no key), oldest first.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `url` · `from` · `to` · `matchType` · `collapse` · `statusCode` · `limit`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Developer</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="textstats" data-desc="counts characters, words, sentences, paragraphs, lines and hangul syllables in a text and estimates reading time." data-category="text" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#textStats" aria-label="Open textStats in Data, Math & Time">textStats</a>
<div class="tcg-name"><span class="tcg-name__text">textStats</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-chart-box-outline:</div>
<div class="tcg-type">text · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Counts characters, words, sentences, paragraphs, lines and Hangul syllables in a text and estimates reading time.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `wordsPerMinute`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="counttokens" data-desc="counts the tokens in a text with the openai tiktoken encodings cl100k_base (gpt-4, gpt-3.5) or o200k_base (gpt-4o and newer)." data-category="text" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#countTokens" aria-label="Open countTokens in Data, Math & Time">countTokens</a>
<div class="tcg-name"><span class="tcg-name__text">countTokens</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-counter:</div>
<div class="tcg-type">text · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Counts the tokens in a text with the OpenAI tiktoken encodings cl100k\_base (GPT-4, GPT-3.5) or o200k\_base (GPT-4o and newer).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `encoding`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="chunktext" data-desc="splits text into chunks of at most size characters, repeating overlap characters between neighboring chunks (for rag experiments)." data-category="text" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#chunkText" aria-label="Open chunkText in Data, Math & Time">chunkText</a>
<div class="tcg-name"><span class="tcg-name__text">chunkText</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-content-cut:</div>
<div class="tcg-type">text · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Splits text into chunks of at most `size` characters, repeating `overlap` characters between neighboring chunks (for RAG experiments).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `size` · `overlap` · `mode`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="textsimilarity" data-desc="measures how similar two texts are: levenshtein edit distance and ratio over code points, jaccard index of the word sets, and cosine similarity of character n-gram counts." data-category="text" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#textSimilarity" aria-label="Open textSimilarity in Data, Math & Time">textSimilarity</a>
<div class="tcg-name"><span class="tcg-name__text">textSimilarity</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-compare:</div>
<div class="tcg-type">text · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Measures how similar two texts are: Levenshtein edit distance and ratio over code points, Jaccard index of the word sets, and cosine similarity of character n-gram counts.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `textA` · `textB` · `ngramSize` · `caseSensitive`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="changecase" data-desc="converts text to camelcase, pascalcase, snake_case, kebab-case, constant_case, title case, sentence case or a url slug." data-category="text" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#changeCase" aria-label="Open changeCase in Data, Math & Time">changeCase</a>
<div class="tcg-name"><span class="tcg-name__text">changeCase</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-format-letter-case:</div>
<div class="tcg-type">text · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Converts text to camelCase, PascalCase, snake\_case, kebab-case, CONSTANT\_CASE, Title Case, Sentence case or a URL slug.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `to`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="sortlines" data-desc="sorts lines of text alphabetically. supports reverse and case-insensitive options." data-category="text" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#sortLines" aria-label="Open sortLines in Data, Math & Time">sortLines</a>
<div class="tcg-name"><span class="tcg-name__text">sortLines</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-sort-alphabetical-ascending:</div>
<div class="tcg-type">text · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Sorts lines of text alphabetically. Supports reverse and case-insensitive options.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `reverse` · `caseInsensitive`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="difftext" data-desc="returns a line-by-line diff between two texts. each entry is {op, line} where op is one of '=' (unchanged), '-' (only in a), '+' (only in b)." data-category="text" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#diffText" aria-label="Open diffText in Data, Math & Time">diffText</a>
<div class="tcg-name"><span class="tcg-name__text">diffText</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-compare:</div>
<div class="tcg-type">text · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Returns a line-by-line diff between two texts. Each entry is {op, line} where op is one of '=' (unchanged), '-' (only in a), '+' (only in b).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `a` · `b`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="regexextract" data-desc="returns all regex matches in the input. with the 'g' flag every match is returned; without it the first match (with capture groups) is returned." data-category="text" data-tags="util" data-preset="dev-essentials" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#regexExtract" aria-label="Open regexExtract in Data, Math & Time">regexExtract</a>
<div class="tcg-name"><span class="tcg-name__text">regexExtract</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-regex:</div>
<div class="tcg-type">text · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Returns regex matches in the input: every match with the 'g' flag, otherwise only the first match with its capture groups.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `pattern` · `flags`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="regexreplace" data-desc="replaces regex matches in the input with the given replacement string. supports $1, $2 group back-references." data-category="text" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#regexReplace" aria-label="Open regexReplace in Data, Math & Time">regexReplace</a>
<div class="tcg-name"><span class="tcg-name__text">regexReplace</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-find-replace:</div>
<div class="tcg-type">text · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Replaces regex matches in the input with the given replacement string. Supports $1, $2 group back-references.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `pattern` · `replacement` · `flags`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="escapetext" data-desc="escapes or unescapes text for html, json string literals, regular expressions or url components." data-category="text" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#escapeText" aria-label="Open escapeText in Data, Math & Time">escapeText</a>
<div class="tcg-name"><span class="tcg-name__text">escapeText</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-code-tags:</div>
<div class="tcg-type">text · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Escapes or unescapes text for HTML, JSON string literals, regular expressions or URL components.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `format` · `mode`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="urlencode" data-desc="percent-encodes a string for use in a url component (encodeuricomponent), or decodes a percent-encoded string with `mode` decode." data-category="text" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#urlEncode" aria-label="Open urlEncode in Data, Math & Time">urlEncode</a>
<div class="tcg-name"><span class="tcg-name__text">urlEncode</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-link-variant:</div>
<div class="tcg-type">text · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Percent-encodes a string for use in a URL component (encodeURIComponent), or decodes a percent-encoded string with `mode` decode.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `mode`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="htmltomarkdown" data-desc="converts an html string to markdown (github style) with the bundled jsoup parser: headings, paragraphs, line breaks, bold, italic, strikethrough, inline code, fenced code blocks (language-* class), ne" data-category="text" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#htmlToMarkdown" aria-label="Open htmlToMarkdown in Data, Math & Time">htmlToMarkdown</a>
<div class="tcg-name"><span class="tcg-name__text">htmlToMarkdown</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-language-markdown-outline:</div>
<div class="tcg-type">text · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Converts an HTML string to Markdown (GitHub style) with the bundled jsoup parser: headings, paragraphs, line breaks, bold, italic, strikethrough, inline code, fenced code blocks (language-\* class), nested lists, links, images, blockquotes, tables and horizontal rules.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `html` · `baseUrl`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="markdowntohtml" data-desc="converts commonmark markdown to an html fragment. raw html in the input is escaped unless allowhtml is true. unsafe urls such as javascript: are always removed from markdown links, but raw html let through by allowhtml is not sanitized." data-category="text" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#markdownToHtml" aria-label="Open markdownToHtml in Data, Math & Time">markdownToHtml</a>
<div class="tcg-name"><span class="tcg-name__text">markdownToHtml</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-language-markdown:</div>
<div class="tcg-type">text · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Converts CommonMark Markdown to an HTML fragment. Raw HTML in the input is escaped unless allowHtml is true. Unsafe URLs such as javascript: are always removed from Markdown links, but raw HTML let through by allowHtml is not sanitized.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `markdown` · `allowHtml`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="parseurl" data-desc="parses a url into scheme, user info, host, port, path segments, query parameters and fragment with percent-decoding, or builds a correctly encoded url from unencoded parts (mode build)." data-category="text" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#parseUrl" aria-label="Open parseUrl in Data, Math & Time">parseUrl</a>
<div class="tcg-name"><span class="tcg-name__text">parseUrl</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-link-variant:</div>
<div class="tcg-type">text · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Parses a URL into scheme, user info, host, port, path segments, query parameters and fragment with percent-decoding, or builds a correctly encoded URL from unencoded parts (mode build).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `url` · `mode` · `parts`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="semvercompare" data-desc="compares, sorts, range-checks and bumps semantic versioning 2.0.0 versions with npm-style ranges." data-category="text" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#semverCompare" aria-label="Open semverCompare in Data, Math & Time">semverCompare</a>
<div class="tcg-name"><span class="tcg-name__text">semverCompare</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-tag-outline:</div>
<div class="tcg-type">text · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Compares, sorts, range-checks and bumps Semantic Versioning 2.0.0 versions with npm-style ranges.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `action` · `version` · `other` · `versions` · `range` · `release` · `preid` · `includePrerelease` · `descending`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="queryjson" data-desc="selects values from a json document with a json pointer (&#x27;/items/0/name&#x27;) or a jsonpath subset: $.a.b, $[&#x27;key&#x27;], [n], [-n], [n,m], [*], .*, ..key, ..* and filters [?(@.field op value)] with == != &lt; &lt;=" data-category="data" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#queryJson" aria-label="Open queryJson in Data, Math & Time">queryJson</a>
<div class="tcg-name"><span class="tcg-name__text">queryJson</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-code-json:</div>
<div class="tcg-type">data · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Selects values from a JSON document with a JSON Pointer ('/items/0/name') or a JSONPath subset: $.a.b, $['key'], [n], [-n], [n,m], [\*], .\*, ..key, ..\* and filters [?(@.field op value)] with == != < <= > >=, existence [?(@.field)] or [?(!@.field)], combined with && or || (no parentheses).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `json` · `path`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="formatjson" data-desc="validates json text and pretty-prints or minifies it, optionally sorting object keys. numbers and string escapes are copied verbatim, so big integers keep every digit, and duplicate keys are kept." data-category="data" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#formatJson" aria-label="Open formatJson in Data, Math & Time">formatJson</a>
<div class="tcg-name"><span class="tcg-name__text">formatJson</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-format-align-left:</div>
<div class="tcg-type">data · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Validates JSON text and pretty-prints or minifies it, optionally sorting object keys. Numbers and string escapes are copied verbatim, so big integers keep every digit, and duplicate keys are kept.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `json` · `mode` · `indent` · `sortKeys`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="diffjson" data-desc="compares two json documents structurally and lists every added, removed and changed value with its json pointer path." data-category="data" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#diffJson" aria-label="Open diffJson in Data, Math & Time">diffJson</a>
<div class="tcg-name"><span class="tcg-name__text">diffJson</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-compare:</div>
<div class="tcg-type">data · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Compares two JSON documents structurally and lists every added, removed and changed value with its JSON Pointer path.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `left` · `right` · `maxChanges`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="validatejsonschema" data-desc="validates a json document against a json schema with full keyword support (drafts 2020-12, 2019-09, 7, 6, 4). schema and data are json text." data-category="data" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#validateJsonSchema" aria-label="Open validateJsonSchema in Data, Math & Time">validateJsonSchema</a>
<div class="tcg-name"><span class="tcg-name__text">validateJsonSchema</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-code-braces:</div>
<div class="tcg-type">data · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Validates a JSON document against a JSON Schema with full keyword support (drafts 2020-12, 2019-09, 7, 6, 4). `schema` and `data` are JSON text.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `schema` · `data` · `draft`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="aggregaterows" data-desc="groups an array of objects by one or more fields and computes sum, avg, count, min, max or distinctcount per group, with an optional pivot (one column per distinct value of a field), sort and limit." data-category="data" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#aggregateRows" aria-label="Open aggregateRows in Data, Math & Time">aggregateRows</a>
<div class="tcg-name"><span class="tcg-name__text">aggregateRows</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-sigma:</div>
<div class="tcg-type">data · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Groups an array of objects by one or more fields and computes sum, avg, count, min, max or distinctCount per group, with an optional pivot (one column per distinct value of a field), sort and limit.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `rows` · `groupBy` · `aggregations` · `pivot` · `sortBy` · `sortOrder` · `limit`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="convertdataformat" data-desc="converts structured text between json, yaml, csv and xml in any direction. xml attributes map to &quot;@name&quot; keys, text beside child elements to &quot;#text&quot;, repeated elements to arrays and leaf elements to t" data-category="data" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#convertDataFormat" aria-label="Open convertDataFormat in Data, Math & Time">convertDataFormat</a>
<div class="tcg-name"><span class="tcg-name__text">convertDataFormat</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-swap-horizontal:</div>
<div class="tcg-type">data · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Converts structured text between JSON, YAML, CSV and XML in any direction. XML attributes map to "@name" keys, text beside child elements to "#text", repeated elements to arrays and leaf elements to their text.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `input` · `from` · `to` · `csvDelimiter` · `csvHeader` · `inferTypes` · `indent` · `rootName`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="parsecsv" data-desc="parses csv text into an array of rows. if header=true, each row is an object keyed by the first row." data-category="data" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#parseCsv" aria-label="Open parseCsv in Data, Math & Time">parseCsv</a>
<div class="tcg-name"><span class="tcg-name__text">parseCsv</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-import-outline:</div>
<div class="tcg-type">data · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Parses CSV text into an array of rows. If header=true, each row is an object keyed by the first row.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `header` · `delimiter`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="formatcsv" data-desc="serializes an array of rows into csv text. rows may be arrays (use header param) or objects (keys become the header). rfc 4180 quoting." data-category="data" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#formatCsv" aria-label="Open formatCsv in Data, Math & Time">formatCsv</a>
<div class="tcg-name"><span class="tcg-name__text">formatCsv</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-table-outline:</div>
<div class="tcg-type">data · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Serializes an array of rows into CSV text. Rows may be arrays (pass the column names in `header`) or objects (keys become the header). Values are quoted per RFC 4180.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `rows` · `header` · `delimiter`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="base64" data-desc="encodes utf-8 text to base64, or decodes base64 back to utf-8 text. use mode='encode' (default) or 'decode'. url-safe variant via urlsafe=true." data-category="encoding" data-tags="util" data-preset="dev-essentials" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#base64" aria-label="Open base64 in Data, Math & Time">base64</a>
<div class="tcg-name"><span class="tcg-name__text">base64</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-code-tags:</div>
<div class="tcg-type">encoding · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Encodes UTF-8 text to base64, or decodes base64 back to UTF-8 text. Use mode='encode' (default) or 'decode'. URL-safe variant via urlSafe=true.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `mode` · `urlSafe`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="hex" data-desc="encodes utf-8 text to hex string, or decodes hex back to utf-8 text. use mode='encode' (default) or 'decode'." data-category="encoding" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#hex" aria-label="Open hex in Data, Math & Time">hex</a>
<div class="tcg-name"><span class="tcg-name__text">hex</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-numeric:</div>
<div class="tcg-type">encoding · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Encodes UTF-8 text as a hex string, or decodes hex back to UTF-8 text. Use mode='encode' (default) or 'decode'.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `mode` · `upperCase`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="evalexpression" data-desc="evaluates a safe arithmetic/logical expression (no eval, no host access). supports + - * / % ** parens, &&, ||, !, ==, !=, <, <=, >, >=, and numeric/string/boolean literals plus variables from the var" data-category="math" data-tags="util" data-preset="starter5,research,dev-essentials,korea-toolkit,file-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#evalExpression" aria-label="Open evalExpression in Data, Math & Time">evalExpression</a>
<div class="tcg-name"><span class="tcg-name__text">evalExpression</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-calculator-variant-outline:</div>
<div class="tcg-type">math · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Evaluates a safe arithmetic/logical expression (no eval, no host access). Supports + - * / % ** parens, &&, ||, !, ==, !=, <, <=, >, >=, and numeric/string/boolean literals plus variables from the variables object.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `expression` · `variables`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="stats" data-desc="returns summary statistics (count, sum, min, max, mean, median, stddev) for an array of numbers." data-category="math" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#stats" aria-label="Open stats in Data, Math & Time">stats</a>
<div class="tcg-name"><span class="tcg-name__text">stats</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-sigma:</div>
<div class="tcg-type">math · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Returns summary statistics (count, sum, min, max, mean, median, stddev) for an array of numbers.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `numbers`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="percentiles" data-desc="computes percentiles of a numeric sample (up to 100,000 values) with linear interpolation between closest ranks (r-7, the default of numpy and excel percentile.inc)." data-category="math" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#percentiles" aria-label="Open percentiles in Data, Math & Time">percentiles</a>
<div class="tcg-name"><span class="tcg-name__text">percentiles</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-percent-outline:</div>
<div class="tcg-type">math · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Computes percentiles of a numeric sample (up to 100,000 values) with linear interpolation between closest ranks (R-7, the default of NumPy and Excel PERCENTILE.INC).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `values` · `percentiles`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="correlation" data-desc="computes the pearson (linear) or spearman (rank) correlation coefficient of two paired samples (3 to 100,000 points) with a two-sided p-value from the t distribution (approximate for spearman)." data-category="math" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#correlation" aria-label="Open correlation in Data, Math & Time">correlation</a>
<div class="tcg-name"><span class="tcg-name__text">correlation</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-vector-link:</div>
<div class="tcg-type">math · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Computes the Pearson (linear) or Spearman (rank) correlation coefficient of two paired samples (3 to 100,000 points) with a two-sided p-value from the t distribution (approximate for Spearman).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `xs` · `ys` · `method`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="linearregression" data-desc="fits an ordinary least squares line y = slope * x + intercept to paired samples (2 to 100,000 points). slopepvalue tests slope = 0 and needs at least 3 points; values that cannot be computed are null." data-category="math" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#linearRegression" aria-label="Open linearRegression in Data, Math & Time">linearRegression</a>
<div class="tcg-name"><span class="tcg-name__text">linearRegression</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-chart-scatter-plot:</div>
<div class="tcg-type">math · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Fits an ordinary least squares line y = slope \* x + intercept to paired samples (2 to 100,000 points). slopePValue tests slope = 0 and needs at least 3 points; values that cannot be computed are null.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `xs` · `ys`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="ttest" data-desc="runs a student t-test with two-sided p-values: one-sample against mu when only samplea and mu are given, welch&#x27;s two-sample test (unequal variances) when sampleb is given, or a paired test when paired" data-category="math" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#tTest" aria-label="Open tTest in Data, Math & Time">tTest</a>
<div class="tcg-name"><span class="tcg-name__text">tTest</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-chart-bell-curve:</div>
<div class="tcg-type">math · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Runs a t-test with two-sided p-values: one-sample against `mu` when only `sampleA` and `mu` are given, Welch's two-sample test (unequal variances) when `sampleB` is given, or a paired test when `paired` is true.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `sampleA` · `sampleB` · `mu` · `paired`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="histogrambins" data-desc="groups numbers into histogram bins by bin count or bin width and returns the edges and counts. bins are half-open [start, end) except the last, which includes max." data-category="math" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#histogramBins" aria-label="Open histogramBins in Data, Math & Time">histogramBins</a>
<div class="tcg-name"><span class="tcg-name__text">histogramBins</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-chart-histogram:</div>
<div class="tcg-type">math · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Groups numbers into histogram bins by bin count or bin width and returns the edges and counts. Bins are half-open [start, end) except the last, which includes max.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `numbers` · `bins` · `binWidth` · `min` · `max`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="movingaverage" data-desc="smooths a numeric series with a simple, exponential or linearly weighted moving average over a window. the first windowsize - 1 outputs are null." data-category="math" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#movingAverage" aria-label="Open movingAverage in Data, Math & Time">movingAverage</a>
<div class="tcg-name"><span class="tcg-name__text">movingAverage</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-chart-timeline-variant:</div>
<div class="tcg-type">math · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Smooths a numeric series with a simple, exponential or linearly weighted moving average over a window. The first windowSize - 1 outputs are null.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `numbers` · `windowSize` · `type` · `alpha`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="convertunits" data-desc="converts a value between units of length, mass, temperature, volume, area, speed, data size, time, pressure and energy." data-category="math" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#convertUnits" aria-label="Open convertUnits in Data, Math & Time">convertUnits</a>
<div class="tcg-name"><span class="tcg-name__text">convertUnits</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-ruler:</div>
<div class="tcg-type">math · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Converts a value between units of length, mass, temperature, volume, area, speed, data size, time, pressure and energy.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `value` · `from` · `to`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="convertnumberbase" data-desc="converts an integer between bases 2 and 36 with arbitrary precision (bigint). accepts a sign, underscores and the prefixes 0x, 0b and 0o (which set frombase when it is omitted)." data-category="math" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#convertNumberBase" aria-label="Open convertNumberBase in Data, Math & Time">convertNumberBase</a>
<div class="tcg-name"><span class="tcg-name__text">convertNumberBase</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-numeric:</div>
<div class="tcg-type">math · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Converts an integer between bases 2 and 36 with arbitrary precision (BigInt). Accepts a sign, underscores and the prefixes 0x, 0b and 0o (which set fromBase when it is omitted).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `value` · `fromBase` · `toBase`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="colorconvert" data-desc="converts a color between hex, rgb and hsl and, given a background color, computes the wcag 2.x contrast ratio with aa and aaa verdicts." data-category="math" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#colorConvert" aria-label="Open colorConvert in Data, Math & Time">colorConvert</a>
<div class="tcg-name"><span class="tcg-name__text">colorConvert</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-palette-outline:</div>
<div class="tcg-type">math · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Converts a color between hex, RGB and HSL and, given a background color, computes the WCAG 2.x contrast ratio with AA and AAA verdicts.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `color` · `background`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="cidrcalc" data-desc="calculates ipv4 or ipv6 network details from cidr notation and optionally checks whether an address is inside the range." data-category="math" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#cidrCalc" aria-label="Open cidrCalc in Data, Math & Time">cidrCalc</a>
<div class="tcg-name"><span class="tcg-name__text">cidrCalc</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-ip-network-outline:</div>
<div class="tcg-type">math · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Calculates IPv4 or IPv6 network details from CIDR notation and optionally checks whether an address is inside the range.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `cidr` · `contains`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="geodistance" data-desc="computes the great-circle distance between two coordinates with the haversine formula, plus the initial and final bearing and the geographic midpoint." data-category="math" data-tags="util,geo" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#geoDistance" aria-label="Open geoDistance in Data, Math & Time">geoDistance</a>
<div class="tcg-name"><span class="tcg-name__text">geoDistance</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-map-marker-distance:</div>
<div class="tcg-type">math · util · geo <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Computes the great-circle distance between two coordinates with the haversine formula, plus the initial and final bearing and the geographic midpoint.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `lat1` · `lon1` · `lat2` · `lon2` · `unit`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="validatechecksum" data-desc="validates the check digits of a luhn number (payment cards, imei), iban, isbn-10, isbn-13 or ean-13. validation only: it never generates numbers and does not prove that an account or card exists." data-category="math" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#validateChecksum" aria-label="Open validateChecksum in Data, Math & Time">validateChecksum</a>
<div class="tcg-name"><span class="tcg-name__text">validateChecksum</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-barcode-scan:</div>
<div class="tcg-type">math · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Validates the check digits of a Luhn number (payment cards, IMEI), IBAN, ISBN-10, ISBN-13 or EAN-13. Validation only: it never generates numbers and does not prove that an account or card exists.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `value` · `type`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="calculateloan" data-desc="builds a monthly amortization schedule for a loan with equal installments (fixed payment, annuity) or equal principal (fixed principal, declining payment)." data-category="math" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#calculateLoan" aria-label="Open calculateLoan in Data, Math & Time">calculateLoan</a>
<div class="tcg-name"><span class="tcg-name__text">calculateLoan</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-bank-outline:</div>
<div class="tcg-type">math · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Builds a monthly amortization schedule for a loan with equal installments (fixed payment, annuity) or equal principal (fixed principal, declining payment).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `principal` · `annualRatePercent` · `months` · `method` · `decimals` · `includeSchedule`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="compoundinterest" data-desc="computes the future value of a lump sum and/or regular contributions with compound interest." data-category="math" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#compoundInterest" aria-label="Open compoundInterest in Data, Math & Time">compoundInterest</a>
<div class="tcg-name"><span class="tcg-name__text">compoundInterest</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-trending-up:</div>
<div class="tcg-type">math · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Computes the future value of a lump sum and/or regular contributions with compound interest.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `principal` · `annualRatePercent` · `years` · `compoundsPerYear` · `contribution` · `contributionsPerYear` · `contributionTiming`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="getcurrenttime" data-desc="returns the current time in iso 8601 format. if the user specifies a city, country, or location, the agent should first map it to an iana time zone and supply it via the timezone parameter. if no time zone is provided, the time zone of the machine running the app is used." data-category="datetime" data-tags="example,util" data-preset="starter5,coding-agent,research,dev-essentials,korea-toolkit,file-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#getCurrentTime" aria-label="Open getCurrentTime in Data, Math & Time">getCurrentTime</a>
<div class="tcg-name"><span class="tcg-name__text">getCurrentTime</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-clock-outline:</div>
<div class="tcg-type">datetime · example · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Returns the current time in ISO 8601 format. If the user specifies a city, country, or location, the agent should first map it to an IANA time zone and supply it via the timeZone parameter. If no time zone is provided, the time zone of the machine running the app is used.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `timeZone`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="timezoneconvert" data-desc="converts a moment in time between iana time zones. returns the same instant rendered in the target zone (iso with offset)." data-category="datetime" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#timezoneConvert" aria-label="Open timezoneConvert in Data, Math & Time">timezoneConvert</a>
<div class="tcg-name"><span class="tcg-name__text">timezoneConvert</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-clock-alert-outline:</div>
<div class="tcg-type">datetime · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Converts a moment in time between IANA time zones. Returns the same instant rendered in the target zone (ISO with offset).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `toTimeZone`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="parsedate" data-desc="parses a date/time string (iso 8601 or rfc 2822) and returns its components plus epochmillis." data-category="datetime" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#parseDate" aria-label="Open parseDate in Data, Math & Time">parseDate</a>
<div class="tcg-name"><span class="tcg-name__text">parseDate</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-calendar-import:</div>
<div class="tcg-type">datetime · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Parses a date/time string (ISO 8601 or RFC 2822) and returns its components plus epochMillis.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `timeZone`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="formatdate" data-desc="formats an iso date/time string using a pattern with the tokens yyyy, mm, dd, hh, mm, ss and sss. time-zone aware." data-category="datetime" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#formatDate" aria-label="Open formatDate in Data, Math & Time">formatDate</a>
<div class="tcg-name"><span class="tcg-name__text">formatDate</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-calendar-text-outline:</div>
<div class="tcg-type">datetime · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Formats an ISO date/time string using a pattern with the tokens yyyy, MM, dd, HH, mm, ss and SSS. Time-zone aware.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `pattern` · `timeZone`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="datemath" data-desc="adds (or subtracts) a duration to a date and returns the resulting iso timestamp. unit: years|months|weeks|days|hours|minutes|seconds|milliseconds." data-category="datetime" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#dateMath" aria-label="Open dateMath in Data, Math & Time">dateMath</a>
<div class="tcg-name"><span class="tcg-name__text">dateMath</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-calendar-clock:</div>
<div class="tcg-type">datetime · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Adds a duration to a date (or subtracts it) and returns the resulting ISO timestamp. Unit: years|months|weeks|days|hours|minutes|seconds|milliseconds.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `amount` · `unit`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="datediff" data-desc="computes b - a in the requested unit (days|hours|minutes|seconds|milliseconds). returns a number which may be fractional." data-category="datetime" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#dateDiff" aria-label="Open dateDiff in Data, Math & Time">dateDiff</a>
<div class="tcg-name"><span class="tcg-name__text">dateDiff</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-calendar-arrow-right:</div>
<div class="tcg-type">datetime · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Computes b - a in the requested unit (days|hours|minutes|seconds|milliseconds). Returns a number which may be fractional.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `a` · `b` · `unit`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="businessdays" data-desc="counts business days between two dates and/or finds the date n business days after a start date, skipping weekend days and a holiday list." data-category="datetime" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#businessDays" aria-label="Open businessDays in Data, Math & Time">businessDays</a>
<div class="tcg-name"><span class="tcg-name__text">businessDays</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-calendar-range:</div>
<div class="tcg-type">datetime · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Counts business days between two dates and/or finds the date N business days after a start date, skipping weekend days and a holiday list.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `startDate` · `endDate` · `addDays` · `weekendDays` · `holidays`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="findmeetingtime" data-desc="finds time windows on a given date when the working hours of participants in different iana time zones overlap." data-category="datetime" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#findMeetingTime" aria-label="Open findMeetingTime in Data, Math & Time">findMeetingTime</a>
<div class="tcg-name"><span class="tcg-name__text">findMeetingTime</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-calendar-account:</div>
<div class="tcg-type">datetime · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Finds time windows on a given date when the working hours of participants in different IANA time zones overlap.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `date` · `zones` · `workStart` · `workEnd` · `durationMinutes`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="parseduration" data-desc="converts an iso 8601 duration such as p1dt2h30m, pt1.5s or p2w into its components and total seconds, or converts a number of seconds back into an iso 8601 duration." data-category="datetime" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#parseDuration" aria-label="Open parseDuration in Data, Math & Time">parseDuration</a>
<div class="tcg-name"><span class="tcg-name__text">parseDuration</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-timer-outline:</div>
<div class="tcg-type">datetime · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Converts an ISO 8601 duration such as P1DT2H30M, PT1.5S or P2W into its components and total seconds, or converts a number of seconds back into an ISO 8601 duration.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `value` · `referenceDate`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="relativetime" data-desc="describes a point in time relative to now, such as &#x27;3 hours ago&#x27; or &#x27;in 2 days&#x27;, using intl.relativetimeformat." data-category="datetime" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#relativeTime" aria-label="Open relativeTime in Data, Math & Time">relativeTime</a>
<div class="tcg-name"><span class="tcg-name__text">relativeTime</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-history:</div>
<div class="tcg-type">datetime · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Describes a point in time relative to now, such as '3 hours ago' or 'in 2 days', using Intl.RelativeTimeFormat.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `time` · `now` · `locale` · `numeric`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="cronnext" data-desc="computes the next datetime matching a standard 5-field cron expression (minute hour day month weekday). supports * , - / and ? (treated as *). returns an iso timestamp in utc." data-category="datetime" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#cronNext" aria-label="Open cronNext in Data, Math & Time">cronNext</a>
<div class="tcg-name"><span class="tcg-name__text">cronNext</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-timer-cog-outline:</div>
<div class="tcg-type">datetime · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Computes the next occurrences (`count`, default 1) of a standard 5-field cron expression (minute hour day month weekday). Supports * , - / and ? (treated as *). Returns an array of ISO timestamps in UTC.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `expression` · `from` · `count`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="describecron" data-desc="explains a standard 5-field cron expression (minute hour day-of-month month day-of-week) as an english sentence." data-category="datetime" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="data-math-time/#describeCron" aria-label="Open describeCron in Data, Math & Time">describeCron</a>
<div class="tcg-name"><span class="tcg-name__text">describeCron</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-calendar-clock:</div>
<div class="tcg-type">datetime · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Explains a standard 5-field cron expression (minute hour day-of-month month day-of-week) as an English sentence.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `expression`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Data, Math & Time</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="hash" data-desc="computes the hash of utf-8 text. algorithms: sha-256 (default), sha-384, sha-512, sha3-256, sha3-512, plus sha-1 and md5 for legacy checksums only. returns lowercase hex." data-category="crypto" data-tags="util" data-preset="dev-essentials" data-env="" markdown>
<a class="tcg-stretched-link" href="security/#hash" aria-label="Open hash in Security & Crypto">hash</a>
<div class="tcg-name"><span class="tcg-name__text">hash</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-pound:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Computes the hash of UTF-8 text. Algorithms: SHA-256 (default), SHA-384, SHA-512, SHA3-256, SHA3-512, plus SHA-1 and MD5 for legacy checksums only. Returns lowercase hex.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `algorithm`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Security & Crypto</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="hmac" data-desc="computes an hmac signature over utf-8 text using a secret. algorithms: sha-256 (default), sha-384, sha-512. returns lowercase hex." data-category="crypto" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="security/#hmac" aria-label="Open hmac in Security & Crypto">hmac</a>
<div class="tcg-name"><span class="tcg-name__text">hmac</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-key-variant:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Computes an HMAC signature over UTF-8 text using a secret. Algorithms: SHA-256 (default), SHA-384, SHA-512. Returns lowercase hex.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `secret` · `text` · `algorithm`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Security & Crypto</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="jwtsign" data-desc="creates a signed jwt. algorithms: hs256/hs384/hs512 with a shared secret (at least 32/48/64 bytes), rs256/rs384/rs512 with an rsa private key (2048 bits or more), es256/es384/es512 with a p-256/p-384/" data-category="crypto" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="security/#jwtSign" aria-label="Open jwtSign in Security & Crypto">jwtSign</a>
<div class="tcg-name"><span class="tcg-name__text">jwtSign</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-key-variant:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Creates a signed JWT. Algorithms: HS256/HS384/HS512 with a shared secret (at least 32/48/64 bytes), RS256/RS384/RS512 with an RSA private key (2048 bits or more), ES256/ES384/ES512 with a P-256/P-384/P-521 private key, and EdDSA with an Ed25519 private key.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `claims` · `key` · `algorithm` · `header` · `expiresInSeconds`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Security & Crypto</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="jwtverify" data-desc="verifies a jwt signature and returns the decoded payload on success: hs256/384/512 with a shared secret, rs256/384/512, es256/384/512 and eddsa with a public key (jwk, jwks or pem). also checks exp an" data-category="crypto" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="security/#jwtVerify" aria-label="Open jwtVerify in Security & Crypto">jwtVerify</a>
<div class="tcg-name"><span class="tcg-name__text">jwtVerify</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-shield-check-outline:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Verifies a JWT signature and returns the decoded payload on success: HS256/384/512 with a shared secret, RS256/384/512, ES256/384/512 and EdDSA with a public key (JWK, JWKS or PEM). Also checks exp and nbf claims when present.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `token` · `secret`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Security & Crypto</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="jwtdecode" data-desc="decodes a jwt without verifying its signature. returns the header and payload as json, plus signaturepresent." data-category="crypto" data-tags="util" data-preset="dev-essentials" data-env="" markdown>
<a class="tcg-stretched-link" href="security/#jwtDecode" aria-label="Open jwtDecode in Security & Crypto">jwtDecode</a>
<div class="tcg-name"><span class="tcg-name__text">jwtDecode</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-shield-key-outline:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Decodes a JWT without verifying its signature. Returns the header and payload as JSON, plus signaturePresent.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `token`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Security & Crypto</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="totpcode" data-desc="generates an rfc 6238 time-based one-time password from a base32 secret, the same code an authenticator app shows." data-category="crypto" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="security/#totpCode" aria-label="Open totpCode in Security & Crypto">totpCode</a>
<div class="tcg-name"><span class="tcg-name__text">totpCode</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-two-factor-authentication:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Generates an RFC 6238 time-based one-time password from a Base32 secret, the same code an authenticator app shows.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `secret` · `digits` · `period` · `algorithm` · `time`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Security & Crypto</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="passwordgenerate" data-desc="generates a strong random password from selected character classes. uses crypto.getrandomvalues for unbiased selection." data-category="crypto" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="security/#passwordGenerate" aria-label="Open passwordGenerate in Security & Crypto">passwordGenerate</a>
<div class="tcg-name"><span class="tcg-name__text">passwordGenerate</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-form-textbox-password:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Generates a strong random password from selected character classes. Uses crypto.getRandomValues for unbiased selection.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `length` · `includeLowercase` · `includeUppercase` · `includeDigits` · `includeSymbols`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Security & Crypto</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="passwordhash" data-desc="hashes a password for storage with bcrypt or argon2id, or verifies a password against a stored hash." data-category="crypto" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="security/#passwordHash" aria-label="Open passwordHash in Security & Crypto">passwordHash</a>
<div class="tcg-name"><span class="tcg-name__text">passwordHash</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-form-textbox-password:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Hashes a password for storage with bcrypt or Argon2id, or verifies a password against a stored hash.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `mode` · `password` · `algorithm` · `cost` · `hash`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Security & Crypto</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="passwordstrength" data-desc="estimates password strength from character-class entropy with penalties for common passwords (including leetspeak), repeated characters, sequences, keyboard runs, years and short length." data-category="security" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="security/#passwordStrength" aria-label="Open passwordStrength in Security & Crypto">passwordStrength</a>
<div class="tcg-name"><span class="tcg-name__text">passwordStrength</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-lock-check-outline:</div>
<div class="tcg-type">security · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Estimates password strength from character-class entropy with penalties for common passwords (including leetspeak), repeated characters, sequences, keyboard runs, years and short length.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `password`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Security & Crypto</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="checkpasswordbreached" data-desc="checks whether a password appears in the have i been pwned pwned passwords breach corpus." data-category="web" data-tags="network" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="security/#checkPasswordBreached" aria-label="Open checkPasswordBreached in Security & Crypto">checkPasswordBreached</a>
<div class="tcg-name"><span class="tcg-name__text">checkPasswordBreached</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-shield-alert-outline:</div>
<div class="tcg-type">web · network <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Checks whether a password appears in Have I Been Pwned's Pwned Passwords breach corpus.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `password`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Security & Crypto</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="securerandom" data-desc="generates cryptographically secure random bytes. encoding: 'hex' (default), 'base64', or 'base64url'." data-category="crypto" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="security/#secureRandom" aria-label="Open secureRandom in Security & Crypto">secureRandom</a>
<div class="tcg-name"><span class="tcg-name__text">secureRandom</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-dice-6-outline:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Generates cryptographically secure random bytes. `encoding` is 'hex' (default), 'base64', or 'base64url'.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `bytes` · `encoding`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Security & Crypto</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="uuid" data-desc="generates a cryptographically random uuid v4 string." data-category="crypto" data-tags="util" data-preset="dev-essentials" data-env="" markdown>
<a class="tcg-stretched-link" href="security/#uuid" aria-label="Open uuid in Security & Crypto">uuid</a>
<div class="tcg-name"><span class="tcg-name__text">uuid</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-identifier:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Generates a cryptographically random UUID v4 string.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; -</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Security & Crypto</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="generateid" data-desc="generates identifiers: uuid v7 (time-ordered), ulid, nanoid, uuid v4, or a name-based uuid v5. random parts come from crypto.getrandomvalues; nanoid uses unbiased mask sampling over the alphabet." data-category="crypto" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="security/#generateId" aria-label="Open generateId in Security & Crypto">generateId</a>
<div class="tcg-name"><span class="tcg-name__text">generateId</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-identifier:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Generates identifiers: UUID v7 (time-ordered), ULID, nanoid, UUID v4, or a name-based UUID v5. Random parts come from crypto.getRandomValues; nanoid uses unbiased mask sampling over the alphabet.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `type` · `count` · `size` · `alphabet` · `namespace` · `name` · `timestamp`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Security & Crypto</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="randompick" data-desc="picks random items from a list (with or without replacement), shuffles a list, or rolls dice in ndm+k notation such as 2d6+1 or d%." data-category="crypto" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="security/#randomPick" aria-label="Open randomPick in Security & Crypto">randomPick</a>
<div class="tcg-name"><span class="tcg-name__text">randomPick</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-dice-6-outline:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Picks random items from a list (with or without replacement), shuffles a list, or rolls dice in NdM+K notation such as 2d6+1 or d%.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `items` · `count` · `replacement` · `mode` · `dice`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Security & Crypto</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="piidetect" data-desc="scans text for personally identifiable information patterns (email, us ssn, us phone, credit card, ipv4). returns an array of {type, masked, index}." data-category="security" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="security/#piiDetect" aria-label="Open piiDetect in Security & Crypto">piiDetect</a>
<div class="tcg-name"><span class="tcg-name__text">piiDetect</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-shield-account-outline:</div>
<div class="tcg-type">security · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Scans text for personally identifiable information patterns (email, US SSN, US phone, credit card, IPv4). Returns an array of {type, masked, index}.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Security & Crypto</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="redactpii" data-desc="masks personal data in text and returns the redacted text with counts by type: email addresses, phone numbers (international, korean and north american formats), payment card numbers (13-19 digits pas" data-category="security" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="security/#redactPii" aria-label="Open redactPii in Security & Crypto">redactPii</a>
<div class="tcg-name"><span class="tcg-name__text">redactPii</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-incognito:</div>
<div class="tcg-type">security · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Masks personal data in text and returns the redacted text with counts by type: email addresses, phone numbers (international, Korean and North American formats), payment card numbers (13-19 digits passing Luhn), IPv4 addresses and Korean resident registration numbers.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `types` · `mask`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Security & Crypto</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="secretpatterndetect" data-desc="scans text for well-known secret patterns (aws keys, github tokens, slack tokens, openai keys, stripe keys, private keys). returns an array of {type, masked, index}." data-category="security" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="security/#secretPatternDetect" aria-label="Open secretPatternDetect in Security & Crypto">secretPatternDetect</a>
<div class="tcg-name"><span class="tcg-name__text">secretPatternDetect</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-key-alert-outline:</div>
<div class="tcg-type">security · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Scans text for well-known secret patterns (AWS keys, GitHub tokens, Slack tokens, OpenAI keys, Stripe keys, private keys). Returns an array of {type, masked, index}.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Security & Crypto</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="renderchart" data-desc="renders a chart directly in the chat from data you provide: bar, line, area, pie, radar, scatter, or gauge." data-category="visualization" data-tags="visualization" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="visualization/#renderChart" aria-label="Open renderChart in Visualization & Cards">renderChart</a>
<div class="tcg-name"><span class="tcg-name__text">renderChart</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-chart-bar:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Renders a chart directly in the chat from data you provide: bar, line, area, pie, radar, scatter, or gauge. Use this to visualize numbers you have gathered.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `chartType` · `labels` · `series` · `title` · `max` · `seriesName` · `sort`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Visualization & Cards</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="rendercandlestick" data-desc="renders an ohlc candlestick chart in the chat. pairs with crypto or stock candle tools." data-category="visualization" data-tags="visualization" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="visualization/#renderCandlestick" aria-label="Open renderCandlestick in Visualization & Cards">renderCandlestick</a>
<div class="tcg-name"><span class="tcg-name__text">renderCandlestick</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-finance:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Renders an OHLC candlestick chart in the chat from open/high/low/close data, optionally overlaying trading volume. Pairs with crypto or stock candle tools.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `data` · `title` · `volume`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Visualization & Cards</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="renderheatmap" data-desc="renders a 2d heatmap in the chat from x/y category labels and [xindex, yindex, value] triples. good for activity-by-day-and-hour, correlation, or any matrix of numbers." data-category="visualization" data-tags="visualization" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="visualization/#renderHeatmap" aria-label="Open renderHeatmap in Visualization & Cards">renderHeatmap</a>
<div class="tcg-name"><span class="tcg-name__text">renderHeatmap</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-grid:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Renders a 2D heatmap in the chat from x/y category labels and `[xIndex, yIndex, value]` triples. Good for activity-by-day-and-hour, correlation, or any matrix of numbers.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `xLabels` · `yLabels` · `data` · `title`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Visualization & Cards</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="rendersankey" data-desc="renders a sankey flow diagram in the chat from a list of nodes and weighted {source, target, value} links between them." data-category="visualization" data-tags="visualization" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="visualization/#renderSankey" aria-label="Open renderSankey in Visualization & Cards">renderSankey</a>
<div class="tcg-name"><span class="tcg-name__text">renderSankey</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-transit-connection-variant:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Renders a Sankey flow diagram in the chat from a list of nodes and weighted `{source, target, value}` links between them.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `nodes` · `links` · `title`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Visualization & Cards</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="renderfunnel" data-desc="renders a funnel chart for staged, descending values in the chat from a list of {name, value} stages, usually ordered largest to smallest." data-category="visualization" data-tags="visualization" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="visualization/#renderFunnel" aria-label="Open renderFunnel in Visualization & Cards">renderFunnel</a>
<div class="tcg-name"><span class="tcg-name__text">renderFunnel</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-filter:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Renders a funnel chart for staged, descending values in the chat from a list of `{name, value}` stages, usually ordered largest to smallest.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `data` · `title`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Visualization & Cards</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="rendertreemap" data-desc="renders a treemap of hierarchical part-of-whole data in the chat from {name, value, children?} nodes; nested children are allowed for hierarchy." data-category="visualization" data-tags="visualization" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="visualization/#renderTreemap" aria-label="Open renderTreemap in Visualization & Cards">renderTreemap</a>
<div class="tcg-name"><span class="tcg-name__text">renderTreemap</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-view-grid:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Renders a treemap of hierarchical part-of-whole data in the chat from `{name, value, children?}` nodes; nested children are allowed for hierarchy.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `data` · `title`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Visualization & Cards</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="rendergraph" data-desc="renders a force-directed relationship graph in the chat from nodes and links. good for dependencies, knowledge maps, or social graphs." data-category="visualization" data-tags="visualization" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="visualization/#renderGraph" aria-label="Open renderGraph in Visualization & Cards">renderGraph</a>
<div class="tcg-name"><span class="tcg-name__text">renderGraph</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-graph-outline:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Renders a force-directed relationship graph in the chat from nodes and links. Good for dependencies, knowledge maps, or social graphs.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `nodes` · `links` · `directed` · `title`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Visualization & Cards</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="renderwindrose" data-desc="renders a rose (polar bar) chart in the chat, showing magnitude by category around a circle. good for wind direction, time-of-day distributions, or ranked category comparisons." data-category="visualization" data-tags="visualization" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="visualization/#renderWindRose" aria-label="Open renderWindRose in Visualization & Cards">renderWindRose</a>
<div class="tcg-name"><span class="tcg-name__text">renderWindRose</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-compass-rose:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Renders a rose (polar bar) chart in the chat, showing magnitude by category around a circle. Good for wind direction, time-of-day distributions, or ranked category comparisons.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `directions` · `series` · `title` · `seriesName` · `sort`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Visualization & Cards</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="showlocation" data-desc="renders an interactive google map of a place directly in the chat - no api key. display-only, loads client-side from a place name, address, or 'lat,lng'." data-category="visualization" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="visualization/#showLocation" aria-label="Open showLocation in Visualization & Cards">showLocation</a>
<div class="tcg-name"><span class="tcg-name__text">showLocation</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-map-marker:</div>
<div class="tcg-type">visualization · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Renders an interactive Google Map of a place directly in the chat - no API key needed.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `query` · `label`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Visualization & Cards</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="plotpointsonmap" data-desc="renders an interactive world map with multiple markers directly in the chat. plot several geographic points at once (earthquakes, cities, store locations)." data-category="visualization" data-tags="visualization" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="visualization/#plotPointsOnMap" aria-label="Open plotPointsOnMap in Visualization & Cards">plotPointsOnMap</a>
<div class="tcg-name"><span class="tcg-name__text">plotPointsOnMap</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-map-marker-multiple:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Renders an interactive world map with MULTIPLE markers directly in the chat. Use this to plot several geographic points at once (e.g. earthquakes, cities, store locations). An optional numeric weight sizes and colors each marker.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `points` · `title` · `style`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Visualization & Cards</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="renderchoropleth" data-desc="renders a region-shaded choropleth map from a geojson you supply and per-region values. good for any statistic broken out by region." data-category="visualization" data-tags="visualization" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="visualization/#renderChoropleth" aria-label="Open renderChoropleth in Visualization & Cards">renderChoropleth</a>
<div class="tcg-name"><span class="tcg-name__text">renderChoropleth</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-map-legend:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Renders a region-shaded choropleth map from a GeoJSON you supply and per-region values. Good for any statistic broken out by region.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `geoJson` · `values` · `nameProperty` · `title`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Visualization & Cards</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="rendergeoheat" data-desc="renders a geographic density heatmap over a real basemap. good for incident density, sightings, or any lat/lng hotspot map." data-category="visualization" data-tags="visualization" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="visualization/#renderGeoHeat" aria-label="Open renderGeoHeat in Visualization & Cards">renderGeoHeat</a>
<div class="tcg-name"><span class="tcg-name__text">renderGeoHeat</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-heat-wave:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Renders a geographic density heatmap over a real basemap (Light/Dark toggle). Good for incident density, sightings, or any lat/lng hotspot map.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `points` · `radius` · `title` · `style`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Visualization & Cards</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="rendertable" data-desc="renders a sortable, searchable data table in the chat. good for any list of records (prices, issues, search results)." data-category="visualization" data-tags="visualization" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="visualization/#renderTable" aria-label="Open renderTable in Visualization & Cards">renderTable</a>
<div class="tcg-name"><span class="tcg-name__text">renderTable</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-table:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Renders a sortable, searchable data table in the chat. Good for any list of records (prices, issues, search results); columns support right-align, number format, and per-cell heat shading.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `columns` · `rows` · `title` · `sortable` · `searchable`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Visualization & Cards</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="renderstatcards" data-desc="renders a row of kpi / metric tiles in the chat. use for headline numbers like prices, counts, or weather readings." data-category="visualization" data-tags="visualization" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="visualization/#renderStatCards" aria-label="Open renderStatCards in Visualization & Cards">renderStatCards</a>
<div class="tcg-name"><span class="tcg-name__text">renderStatCards</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-card-text:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Renders a row of KPI / metric tiles in the chat. Use for headline numbers like prices, counts, or weather readings, each with an optional delta and up/down/flat trend.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `cards` · `title`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Visualization & Cards</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="rendercomparison" data-desc="renders a side-by-side comparison table for two or more entities, optionally highlighting the winning value per row." data-category="visualization" data-tags="visualization" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="visualization/#renderComparison" aria-label="Open renderComparison in Visualization & Cards">renderComparison</a>
<div class="tcg-name"><span class="tcg-name__text">renderComparison</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-compare:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Renders a side-by-side comparison table for two or more entities. Entities become the columns; each row carries one value per entity and can mark the winning value.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `entities` · `rows` · `title`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Visualization & Cards</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="rendertimeline" data-desc="renders a vertical event timeline in the chat. use for histories, schedules, or sequences of dated events." data-category="visualization" data-tags="visualization" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="visualization/#renderTimeline" aria-label="Open renderTimeline in Visualization & Cards">renderTimeline</a>
<div class="tcg-name"><span class="tcg-name__text">renderTimeline</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-timeline:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Renders a vertical event timeline in the chat. Use for histories, schedules, or sequences of dated events, each with a date, title, and optional detail.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `events` · `title`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Visualization & Cards</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="renderdiff" data-desc="compares two texts (or two files you have read) line by line and shows a side-by-side diff card." data-category="visualization" data-tags="visualization" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="visualization/#renderDiff" aria-label="Open renderDiff in Visualization & Cards">renderDiff</a>
<div class="tcg-name"><span class="tcg-name__text">renderDiff</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-compare:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Compares two texts (or two files you have read) line by line and shows a side-by-side diff card: lines only on the left are red, lines only on the right are green.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `left` · `right` · `leftLabel` · `rightLabel` · `title`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Visualization & Cards</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="renderdiagram" data-desc="renders a mermaid diagram directly in the chat (flowchart, sequence, gantt, mindmap, pie, er, state, timeline, and more)." data-category="visualization" data-tags="visualization" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="visualization/#renderDiagram" aria-label="Open renderDiagram in Visualization & Cards">renderDiagram</a>
<div class="tcg-name"><span class="tcg-name__text">renderDiagram</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-sitemap:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Renders a Mermaid diagram directly in the chat (flowchart, sequence, gantt, mindmap, pie, ER, state, timeline, and more). Show a process, architecture, relationship, or org chart as a real diagram instead of plain text.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `code` · `title`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Visualization & Cards</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="showimage" data-desc="displays an image from a public url directly in the chat (a photo, a chart image, a diagram, or a qr code you have a link to)." data-category="visualization" data-tags="visualization" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="visualization/#showImage" aria-label="Open showImage in Visualization & Cards">showImage</a>
<div class="tcg-name"><span class="tcg-name__text">showImage</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-image:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Displays an image from a public URL directly in the chat (a photo, a chart image, a diagram, or a QR code you have a link to). Provide a direct https image URL and an optional caption.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `url` · `caption` · `alt`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Visualization & Cards</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="generateqrcode" data-desc="encodes text or a url as a qr code and shows it in the chat as an image card (svg). pure computation, no network." data-category="visualization" data-tags="visualization" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="visualization/#generateQrCode" aria-label="Open generateQrCode in Visualization & Cards">generateQrCode</a>
<div class="tcg-name"><span class="tcg-name__text">generateQrCode</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-qrcode:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Encodes text or a URL as a QR code and shows it in the chat as an image card (SVG). Pure computation, no network.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `errorCorrection` · `size` · `caption`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Visualization & Cards</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="sendemail" data-desc="drafts an email and renders a send email action card in chat - the user clicks to send it from their own mail app (review-then-send)." data-category="productivity" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="visualization/#sendEmail" aria-label="Open sendEmail in Visualization & Cards">sendEmail</a>
<div class="tcg-name"><span class="tcg-name__text">sendEmail</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-email-outline:</div>
<div class="tcg-type">productivity · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Drafts an email and renders a **Send email** action card in chat - the user clicks to send it from their own mail app (review-then-send).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `to` · `cc` · `subject` · `body`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Visualization & Cards</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="addtocalendar" data-desc="builds a calendar event and renders an add to calendar action card in chat - a dropdown to add the event to google, outlook, or yahoo calendar, or get a standard .ics file." data-category="productivity" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="visualization/#addToCalendar" aria-label="Open addToCalendar in Visualization & Cards">addToCalendar</a>
<div class="tcg-name"><span class="tcg-name__text">addToCalendar</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-calendar-plus:</div>
<div class="tcg-type">productivity · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Builds a calendar event and renders an **Add to calendar** action card in chat - a dropdown to add the event to Google Calendar, Outlook, or Yahoo Calendar, or to get a standard `.ics` file (the `.ics` opens directly in your calendar app on the desktop, or downloads in a browser).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `title` · `start` · `end` · `location` · `description`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Visualization & Cards</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="memoryview" data-desc="shows the contents of the persistent memory directory, following the anthropic memory tool &#x27;view&#x27; command." data-category="agent" data-tags="" data-preset="coding-agent" data-env="" markdown>
<a class="tcg-stretched-link" href="agent/#memoryView" aria-label="Open memoryView in Agent">memoryView</a>
<div class="tcg-name"><span class="tcg-name__text">memoryView</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-brain:</div>
<div class="tcg-type">agent <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Shows the contents of the persistent memory directory, following the Anthropic memory tool 'view' command.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path` · `viewRange`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Agent</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="memorywrite" data-desc="creates or edits a file in the persistent memory directory, following the anthropic memory tool commands." data-category="agent" data-tags="" data-preset="coding-agent" data-env="" markdown>
<a class="tcg-stretched-link" href="agent/#memoryWrite" aria-label="Open memoryWrite in Agent">memoryWrite</a>
<div class="tcg-name"><span class="tcg-name__text">memoryWrite</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-edit-outline:</div>
<div class="tcg-type">agent <span class="risk risk-l4">L4</span></div>
<div class="tcg-body" markdown>
Creates or edits a file in the persistent memory directory, following the Anthropic memory tool commands.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `command` · `path` · `fileText` · `oldStr` · `newStr` · `insertLine` · `insertText`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Agent</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="memorydelete" data-desc="deletes a file or folder (recursively) in the persistent memory directory, following the anthropic memory tool &#x27;delete&#x27; command." data-category="agent" data-tags="" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="agent/#memoryDelete" aria-label="Open memoryDelete in Agent">memoryDelete</a>
<div class="tcg-name"><span class="tcg-name__text">memoryDelete</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-remove-outline:</div>
<div class="tcg-type">agent <span class="risk risk-l5">L5</span></div>
<div class="tcg-body" markdown>
Deletes a file or folder (recursively) in the persistent memory directory, following the Anthropic memory tool 'delete' command.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `path`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Agent</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="memoryrename" data-desc="renames or moves a file or folder inside the persistent memory directory, following the anthropic memory tool &#x27;rename&#x27; command." data-category="agent" data-tags="" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="agent/#memoryRename" aria-label="Open memoryRename in Agent">memoryRename</a>
<div class="tcg-name"><span class="tcg-name__text">memoryRename</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-move-outline:</div>
<div class="tcg-type">agent <span class="risk risk-l5">L5</span></div>
<div class="tcg-body" markdown>
Renames or moves a file or folder inside the persistent memory directory, following the Anthropic memory tool 'rename' command.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `oldPath` · `newPath`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Agent</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="knowledgegraphmemory" data-desc="reads and updates a persistent knowledge graph of entities, relations and observations stored in memories/knowledge-graph.json inside the working directory, with the same operations as the mcp memory" data-category="agent" data-tags="" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="agent/#knowledgeGraphMemory" aria-label="Open knowledgeGraphMemory in Agent">knowledgeGraphMemory</a>
<div class="tcg-name"><span class="tcg-name__text">knowledgeGraphMemory</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-graph-outline:</div>
<div class="tcg-type">agent <span class="risk risk-l4">L4</span></div>
<div class="tcg-body" markdown>
Reads and updates a persistent knowledge graph of entities, relations and observations stored in memories/knowledge-graph.json inside the working directory, with the same operations as the MCP memory server.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `operation` · `entities` · `relations` · `observations` · `entityNames` · `deletions` · `query` · `names`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Agent</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="sequentialthinking" data-desc="records one step of a structured, revisable chain of thought with the same inputs as the mcp sequentialthinking server." data-category="agent" data-tags="" data-preset="coding-agent" data-env="" markdown>
<a class="tcg-stretched-link" href="agent/#sequentialThinking" aria-label="Open sequentialThinking in Agent">sequentialThinking</a>
<div class="tcg-name"><span class="tcg-name__text">sequentialThinking</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-thought-bubble-outline:</div>
<div class="tcg-type">agent <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Records one step of a structured, revisable chain of thought with the same inputs as the MCP sequentialthinking server.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `thought` · `thoughtNumber` · `totalThoughts` · `nextThoughtNeeded` · `isRevision` · `revisesThought` · `branchFromThought` · `branchId` · `needsMoreThoughts`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Agent</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="askuserchoice" data-desc="asks the user a multiple-choice question in the chat and returns the answer. the chat shows a dialog with 2-6 options (single or multiple selection, optionally a free-text &#x27;other&#x27; answer) and waits fo" data-category="agent" data-tags="" data-preset="coding-agent" data-env="" markdown>
<a class="tcg-stretched-link" href="agent/#askUserChoice" aria-label="Open askUserChoice in Agent">askUserChoice</a>
<div class="tcg-name"><span class="tcg-name__text">askUserChoice</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-chat-question:</div>
<div class="tcg-type">agent <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Asks the user a multiple-choice question in the chat and returns the answer. The chat shows a dialog with 2-6 options (single or multiple selection, optionally a free-text 'Other' answer) and waits for the user within the shared approval wait (180 s by default).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `question` · `options` · `header` · `multiSelect` · `allowOther`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Agent</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="requestfileupload" data-desc="asks the user to upload a file (csv, excel, image, or any document) and returns its workspace path - the chat opens an upload dialog. excel is converted to csv in the browser via sheetjs." data-category="agent" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="agent/#requestFileUpload" aria-label="Open requestFileUpload in Agent">requestFileUpload</a>
<div class="tcg-name"><span class="tcg-name__text">requestFileUpload</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-upload-outline:</div>
<div class="tcg-type">agent · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Opens an upload dialog in chat; the user uploads a file (Excel auto-converts to CSV) and the tool returns its workspace path.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `prompt` · `accept`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Agent</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="describeimage" data-desc="analyze or describe an image the user shared in this conversation. the chat resolves the reference and attaches the image with its metadata so a vision-capable model can see it." data-category="agent" data-tags="util" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="agent/#describeImage" aria-label="Open describeImage in Agent">describeImage</a>
<div class="tcg-name"><span class="tcg-name__text">describeImage</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-image-search-outline:</div>
<div class="tcg-type">agent · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Re-attaches an image the user shared earlier (or asks for one) so a vision model can analyze it - even images from turns outside the context window.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `ref` · `question`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Agent</div>
</div>

<div class="tcg-card tcg-card--directory t-openai" data-name="openairesponsegenerator" data-desc="calls openai's responses api. requires `openai_api_key` env var." data-category="ai" data-tags="example" data-preset="" data-env="OPENAI_API_KEY" markdown>
<a class="tcg-stretched-link" href="agent/#openaiResponseGenerator" aria-label="Open openaiResponseGenerator in Agent">openaiResponseGenerator</a>
<div class="tcg-name"><span class="tcg-name__text">openaiResponseGenerator</span> <span class="cost">🔑 × 1</span></div>
<div class="tcg-art" markdown>:material-creation:</div>
<div class="tcg-type">ai · example <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Calls OpenAI's Responses API. Requires the `OPENAI_API_KEY` environment variable.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `prompt` · `model`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; `OPENAI_API_KEY`</div>
</div>
<div class="tcg-page">→ Agent</div>
</div>

<div class="tcg-card tcg-card--directory t-slack" data-name="sendslackmessage" data-desc="posts a text message to a slack channel via incoming webhook. requires `slack_webhook_url` env var (the full https://hooks.slack.com/services/... url)." data-category="messaging" data-tags="example" data-preset="" data-env="SLACK_WEBHOOK_URL" markdown>
<a class="tcg-stretched-link" href="agent/#sendSlackMessage" aria-label="Open sendSlackMessage in Agent">sendSlackMessage</a>
<div class="tcg-name"><span class="tcg-name__text">sendSlackMessage</span> <span class="cost">🔑 × 1</span></div>
<div class="tcg-art" markdown>:material-pound-box-outline:</div>
<div class="tcg-type">messaging · example <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Posts a text message to a Slack channel via Incoming Webhook. Requires the `SLACK_WEBHOOK_URL` environment variable (the full https://hooks.slack.com/services/... URL).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; `SLACK_WEBHOOK_URL`</div>
</div>
<div class="tcg-page">→ Agent</div>
</div>

<div class="tcg-card tcg-card--directory t-crypto" data-name="getupbitticker" data-desc="fetches the current krw ticker(s) from upbit, a major korean crypto exchange (no auth). `markets` is comma-separated, e.g. 'krw-btc,krw-eth'. returns an array of { market, tradeprice, openingprice, hi" data-category="web" data-tags="korea,finance" data-preset="korea-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="korea/#getUpbitTicker" aria-label="Open getUpbitTicker in Korea">getUpbitTicker</a>
<div class="tcg-name"><span class="tcg-name__text">getUpbitTicker</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-currency-btc:</div>
<div class="tcg-type">web · korea · finance <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches the current KRW ticker(s) from Upbit, a major Korean crypto exchange (no auth). `markets` is comma-separated, e.g. 'KRW-BTC,KRW-ETH'. Returns an array of { market, tradePrice, openingPrice, highPrice, lowPrice, change, changeRate, accTradeVolume24h, timestamp }.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `markets`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory t-crypto" data-name="getupbitorderbook" data-desc="fetches the live upbit orderbook (bids/asks) for one or more krw markets (no auth). `markets` is comma-separated like 'krw-btc,krw-eth'. optional `level` controls price aggregation upstream. returns an ar" data-category="web" data-tags="korea,finance" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="korea/#getUpbitOrderbook" aria-label="Open getUpbitOrderbook in Korea">getUpbitOrderbook</a>
<div class="tcg-name"><span class="tcg-name__text">getUpbitOrderbook</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-chart-box-outline:</div>
<div class="tcg-type">web · korea · finance <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches the live Upbit orderbook (bids/asks) for one or more KRW markets (no auth). `markets` is comma-separated like 'KRW-BTC,KRW-ETH'. Optional `level` controls price aggregation upstream. Returns an array of { market, timestamp, totalAskSize, totalBidSize, units:[{askPrice,bidPrice,askSize,bidSize}] }.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `markets` · `level`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory t-crypto" data-name="getupbitcandles" data-desc="fetches upbit ohlcv candles for a market (no auth). `interval` accepts 'days' (default), 'weeks', 'months', or 'minutes/n' where n is one of 1, 3, 5, 10, 15, 30, 60, 240. `count` is capped at 200 upst" data-category="web" data-tags="korea,finance" data-preset="korea-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="korea/#getUpbitCandles" aria-label="Open getUpbitCandles in Korea">getUpbitCandles</a>
<div class="tcg-name"><span class="tcg-name__text">getUpbitCandles</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-chart-line:</div>
<div class="tcg-type">web · korea · finance <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches Upbit OHLCV candles for a market (no auth). `interval` accepts 'days' (default), 'weeks', 'months', or 'minutes/N' where N is one of 1, 3, 5, 10, 15, 30, 60, 240. `count` is capped at 200 upstream. Returns an array (most recent first) of { market, candleDateTimeKst, candleDateTimeUtc, openingPrice, highPrice, lowPrice, tradePrice, candleAccTradeVolume, candleAccTradePrice }.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `market` · `interval` · `count`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory t-crypto" data-name="listupbitmarkets" data-desc="lists all tradable markets on upbit (no auth). pass `quote` (e.g. 'krw', 'btc', 'usdt') to filter by quote currency. returns { count, markets: [{ market, koreanname, englishname }] }." data-category="web" data-tags="korea,finance" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="korea/#listUpbitMarkets" aria-label="Open listUpbitMarkets in Korea">listUpbitMarkets</a>
<div class="tcg-name"><span class="tcg-name__text">listUpbitMarkets</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-format-list-bulleted:</div>
<div class="tcg-type">web · korea · finance <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists all tradable markets on Upbit (no auth). Pass `quote` (e.g. 'KRW', 'BTC', 'USDT') to filter by quote currency. Returns { count, markets: [{ market, koreanName, englishName }] }.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `quote`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory t-crypto" data-name="getbithumbticker" data-desc="fetches the current krw ticker for a symbol from bithumb (no auth). used as an upbit alternative or for cross-exchange checks. returns: { symbol, openingprice, closingprice, minprice, maxprice, unitst" data-category="web" data-tags="korea,finance" data-preset="korea-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="korea/#getBithumbTicker" aria-label="Open getBithumbTicker in Korea">getBithumbTicker</a>
<div class="tcg-name"><span class="tcg-name__text">getBithumbTicker</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-currency-btc:</div>
<div class="tcg-type">web · korea · finance <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches the current KRW ticker for a symbol from Bithumb (no auth). Used as an Upbit alternative or for cross-exchange checks. Returns: { symbol, openingPrice, closingPrice, minPrice, maxPrice, unitsTraded24h, accTradeValue24h, fluctate24h, fluctateRate24h }.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `symbol`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory t-crypto" data-name="getbithumborderbook" data-desc="fetches the public bithumb orderbook depth for a krw pair (no auth). `count` defaults to 5, max 30. returns { symbol, paymentcurrency, ordercurrency, timestamp, bids:[{price,quantity}], asks:[{price,quant" data-category="web" data-tags="korea,finance" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="korea/#getBithumbOrderbook" aria-label="Open getBithumbOrderbook in Korea">getBithumbOrderbook</a>
<div class="tcg-name"><span class="tcg-name__text">getBithumbOrderbook</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-chart-box-outline:</div>
<div class="tcg-type">web · korea · finance <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches the public Bithumb orderbook depth for a KRW pair (no auth). `count` defaults to 5, max 30. Returns { symbol, paymentCurrency, orderCurrency, timestamp, bids:[{price,quantity}], asks:[{price,quantity}] }.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `symbol` · `count`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory t-naver" data-name="searchnaver" data-desc="naver search api (kr; key required). searches across blog, news, webkr, encyc, book, image, shop, kin, or cafearticle. issue client-id + client-secret at https://developers.naver.com/apps/ and set nav" data-category="web" data-tags="korea,search" data-preset="" data-env="NAVER_CLIENT_ID,NAVER_CLIENT_SECRET" markdown>
<a class="tcg-stretched-link" href="korea/#searchNaver" aria-label="Open searchNaver in Korea">searchNaver</a>
<div class="tcg-name"><span class="tcg-name__text">searchNaver</span> <span class="cost">🔑 × 2</span></div>
<div class="tcg-art" markdown>:simple-naver:</div>
<div class="tcg-type">web · korea · search <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Naver Search API (KR; key required). Searches across blog, news, webkr, encyc, book, image, shop, kin, or cafearticle. Get a Client-Id + Client-Secret at https://developers.naver.com/apps/ and set NAVER_CLIENT_ID + NAVER_CLIENT_SECRET on the tool's staticVariables, or inject as env vars. Returns: { type, total, start, display, items:[{title, description, link, pubDate, bloggerName, author}] }.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `query` · `type` · `display` · `start`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; `NAVER_CLIENT_ID` · `NAVER_CLIENT_SECRET`</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory t-kakao" data-name="searchkakaolocal" data-desc="kakao local keyword search - finds places/pois and returns wgs84 coordinates (kr; key required). issue a rest api key at https://developers.kakao.com/ and set kakao_rest_api_key on the tool's staticva" data-category="web" data-tags="korea,geo" data-preset="" data-env="KAKAO_REST_API_KEY" markdown>
<a class="tcg-stretched-link" href="korea/#searchKakaoLocal" aria-label="Open searchKakaoLocal in Korea">searchKakaoLocal</a>
<div class="tcg-name"><span class="tcg-name__text">searchKakaoLocal</span> <span class="cost">🔑 × 1</span></div>
<div class="tcg-art" markdown>:simple-kakaotalk:</div>
<div class="tcg-type">web · korea · geo <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Kakao Local keyword search - finds places/POIs and returns WGS84 coordinates (KR; key required). Get a REST API key at https://developers.kakao.com/ and set KAKAO_REST_API_KEY on the tool's staticVariables, or inject as env var. Optionally pass (longitude, latitude, radius) to search around a point. Returns: { totalCount, pageableCount, isEnd, places:[{ name, category, categoryGroup, phone, address, roadAddress, latitude, longitude, placeUrl, distance }] }.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `query` · `size` · `page` · `longitude` · `latitude` · `radius`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; `KAKAO_REST_API_KEY`</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory t-tour" data-name="searchkoreatour" data-desc="korea tourism organization tourapi 4.0 keyword search - tourist spots, cultural facilities, festivals, lodging, restaurants by korean keyword (kr; data.go.kr key required, separate from the air-qualit" data-category="web" data-tags="korea,search" data-preset="" data-env="DATA_GO_KR_TOUR_KEY" markdown>
<a class="tcg-stretched-link" href="korea/#searchKoreaTour" aria-label="Open searchKoreaTour in Korea">searchKoreaTour</a>
<div class="tcg-name"><span class="tcg-name__text">searchKoreaTour</span> <span class="cost">🔑 × 1</span></div>
<div class="tcg-art" markdown>:material-bag-suitcase-outline:</div>
<div class="tcg-type">web · korea · search <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Korea Tourism Organization TourAPI 4.0 keyword search - tourist spots, cultural facilities, festivals, lodging, restaurants by Korean keyword (KR; data.go.kr key required, registered for this service separately). Get the Korean tourism serviceKey at https://www.data.go.kr/data/15101578/openapi.do and set DATA_GO_KR_TOUR_KEY on the tool's staticVariables, or inject as env var. Filters: `areaCode` (province) + `sigunguCode` (city/county) + `contentTypeId` (content type). Examples: Jeonju = areaCode 37 + sigunguCode 12, Gyeongju = 35+2, Jeju City = 39+4, Seogwipo = 39+5. Metropolitan cities (Busan=6, Daegu=4, ...) do not require sigunguCode. Returns: { keyword, totalCount, pageNo, numOfRows, items:[{ contentId, contentTypeId, title, addr1, addr2, areaCode, sigunguCode, firstImage, mapX, mapY, tel, ... }] }.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `keyword` · `areaCode` · `sigunguCode` · `contentTypeId` · `pageNo` · `numOfRows`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; `DATA_GO_KR_TOUR_KEY`</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory t-seoul" data-name="searchseoulculturalevents" data-desc="seoul open data plaza (data.seoul.go.kr) cultural events search (kr; separate key required). this api is operated directly by the seoul city government and is separate from the data.go.kr keychain. is" data-category="web" data-tags="korea,search" data-preset="" data-env="SEOUL_OPEN_API_KEY" markdown>
<a class="tcg-stretched-link" href="korea/#searchSeoulCulturalEvents" aria-label="Open searchSeoulCulturalEvents in Korea">searchSeoulCulturalEvents</a>
<div class="tcg-name"><span class="tcg-name__text">searchSeoulCulturalEvents</span> <span class="cost">🔑 × 1</span></div>
<div class="tcg-art" markdown>:material-theater:</div>
<div class="tcg-type">web · korea · search <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Seoul Open Data Plaza (data.seoul.go.kr) cultural events search (KR; separate key required). This API is operated directly by the Seoul city government and is separate from the data.go.kr keychain. Get a free key at https://data.seoul.go.kr/together/apikey.do (1,000 req/day) and set SEOUL_OPEN_API_KEY on the tool's staticVariables, or inject as env var. Optional filters: `codename` (category: musical / exhibition / Korean classical music / concert / ...), `titleSearch` (partial title match), `eventDate` ('YYYY-MM-DD'; events active on that date only). Returns: { totalCount, events:[{ category, gu, title, period, startDate, endDate, place, organizer, audience, fee, isFree, program, imageUrl, latitude, longitude, ... }] }.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `startIndex` · `endIndex` · `codename` · `titleSearch` · `eventDate`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; `SEOUL_OPEN_API_KEY`</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory t-apple" data-name="searchkpoponitunes" data-desc="itunes search api - korean music catalog including k-pop (no auth). default country=kr biases results to the korean itunes storefront. suitable for song / musicartist / album / musicvideo lookups. eac" data-category="web" data-tags="korea" data-preset="korea-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="korea/#searchKpopOnItunes" aria-label="Open searchKpopOnItunes in Korea">searchKpopOnItunes</a>
<div class="tcg-name"><span class="tcg-name__text">searchKpopOnItunes</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-applemusic:</div>
<div class="tcg-type">web · korea <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
iTunes Search API - Korean music catalog including K-pop (no auth). Default country=kr biases results to the Korean iTunes storefront. Suitable for song / musicArtist / album / musicVideo lookups. Each result includes a 30s preview URL and album artwork URL. Catalog metadata is in the storefront language (Korean for kr). `entity`: musicArtist | song | album | musicVideo | mix. `country`: ISO-2 storefront code (kr/us/jp/...). Default kr. Returns: { country, entity, resultCount, results:[{ kind, artistName, trackName, collection, releaseDate, primaryGenre, previewUrl, trackViewUrl, artworkUrl, ... }] }.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `term` · `entity` · `country` · `limit`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory t-beauty" data-name="searchkbeautyproducts" data-desc="k-beauty cosmetics product search via open beauty facts (no auth). default country=south-korea biases the lookup to korean brand catalogs (innisfree / laneige / cosrx / ...). returns ingredients, alle" data-category="web" data-tags="korea,search" data-preset="korea-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="korea/#searchKBeautyProducts" aria-label="Open searchKBeautyProducts in Korea">searchKBeautyProducts</a>
<div class="tcg-name"><span class="tcg-name__text">searchKBeautyProducts</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-flower-tulip-outline:</div>
<div class="tcg-type">web · korea · search <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
K-beauty cosmetics product search via Open Beauty Facts (no auth). Default country=south-korea biases the lookup to Korean brand catalogs (Innisfree / Laneige / COSRX / ...). Returns ingredients, allergens, packaging, and product image URLs. For a global search pass country='', or other slugs like country='japan'. Note: localized product names may appear in Korean. Pass a barcode (e.g. '8809610706106') as `query` for single-product lookup - useful for ingredient checks. Returns: { country, count, page, pageSize, products:[{ code, productName, brands, countries, categories, allergens, ingredients, packaging, imageUrl, openBeautyFactsUrl }] }.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `query` · `country` · `pageSize`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory t-krx" data-name="getkrxstockprice" data-desc="krx korea exchange daily stock quotes (data.go.kr) - kospi/kosdaq/konex daily open/close/change/volume/market cap. kr; data.go.kr servicekey required, separate service application from your other data.go.kr keys." data-category="web" data-tags="korea,finance" data-preset="" data-env="DATA_GO_KR_STOCK_KEY" markdown>
<a class="tcg-stretched-link" href="korea/#getKrxStockPrice" aria-label="Open getKrxStockPrice in Korea">getKrxStockPrice</a>
<div class="tcg-name"><span class="tcg-name__text">getKrxStockPrice</span> <span class="cost">🔑 × 1</span></div>
<div class="tcg-art" markdown>:material-chart-line:</div>
<div class="tcg-type">web · korea · finance <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
KRX Korea Exchange daily stock quotes (data.go.kr) - KOSPI/KOSDAQ/KONEX daily open/close/change/volume/market cap. KR; data.go.kr serviceKey required, separate service application from your other data.go.kr keys. Register for the `Financial Services Commission stock quote info` service at data.go.kr (https://www.data.go.kr/data/15094808/openapi.do), receive a serviceKey, and set DATA_GO_KR_STOCK_KEY on the tool's staticVariables, or inject as env var. Note: the KIS API (Korea Investment & Securities) is a two-step token → Bearer flow that is inefficient for stateless tools (token consumed per call). This tool uses the Financial Services Commission's data.go.kr service, which exposes the same KRX quotes behind a single key. Filters: `basDt` (business day YYYYMMDD), `itmsNm` (exact stock name), `likeItmsNm` (partial name match), `srtnCd` (short code e.g. 005930), `mrktCls` (KOSPI/KOSDAQ/KONEX). Returns: { totalCount, pageNo, numOfRows, items:[{ baseDate, shortCode, isinCode, name, market, close, diff, changePct, open, high, low, volume, tradeValue, listedShares, marketCap }] }.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `basDt` · `itmsNm` · `likeItmsNm` · `srtnCd` · `mrktCls` · `numOfRows` · `pageNo`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; `DATA_GO_KR_STOCK_KEY`</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory t-kamis" data-name="getkamisagriprice" data-desc="kamis agricultural product wholesale/retail prices - daily price data operated by at (korea agro-fisheries & food trade corp). kr; cert_id + cert_key required, free. issue credentials at https://www.k" data-category="web" data-tags="korea,finance" data-preset="" data-env="KAMIS_CERT_ID,KAMIS_CERT_KEY" markdown>
<a class="tcg-stretched-link" href="korea/#getKamisAgriPrice" aria-label="Open getKamisAgriPrice in Korea">getKamisAgriPrice</a>
<div class="tcg-name"><span class="tcg-name__text">getKamisAgriPrice</span> <span class="cost">🔑 × 2</span></div>
<div class="tcg-art" markdown>:material-leaf:</div>
<div class="tcg-type">web · korea · finance <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
KAMIS agricultural product wholesale/retail prices - daily price data operated by aT (Korea Agro-Fisheries & Food Trade Corp). KR; cert_id + cert_key required, free. Get credentials at https://www.kamis.or.kr/customer/reference/openapi_list.do and set KAMIS_CERT_ID + KAMIS_CERT_KEY on the tool's staticVariables, or inject as env vars. `productClsCode`: 01=retail, 02=wholesale (default). `itemCode` is the KAMIS product code (rice=111, apple=411, napa cabbage=211, pork belly=515, ...). Returns: { productClass, itemCode, startDay, endDay, count, rows:[{ itemName, kindName, county, market, year, date, price, unit }] }.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `itemCode` · `startDay` · `endDay` · `productClsCode` · `itemCategoryCode` · `kindCode`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; `KAMIS_CERT_ID` · `KAMIS_CERT_KEY`</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory t-molit" data-name="getapartmenttradeprice" data-desc="molit (ministry of land, infrastructure & transport) apartment sale transactions (kr; data.go.kr servicekey required). register the molit apartment-trade data service at data.go.kr, receive a servicek" data-category="web" data-tags="korea,finance" data-preset="" data-env="DATA_GO_KR_APT_KEY" markdown>
<a class="tcg-stretched-link" href="korea/#getApartmentTradePrice" aria-label="Open getApartmentTradePrice in Korea">getApartmentTradePrice</a>
<div class="tcg-name"><span class="tcg-name__text">getApartmentTradePrice</span> <span class="cost">🔑 × 1</span></div>
<div class="tcg-art" markdown>:material-home-city-outline:</div>
<div class="tcg-type">web · korea · finance <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
MOLIT (Ministry of Land, Infrastructure & Transport) apartment sale transactions (KR; data.go.kr serviceKey required). Register for the MOLIT apartment-trade data service at data.go.kr, receive a serviceKey, and set DATA_GO_KR_APT_KEY on the tool's staticVariables, or inject as env var. `lawdCode` is the 5-digit legal-dong city/county code (not the road-name address). Examples: Gangnam=11680, Seocho=11650, Songpa=11710, Haeundae=26350, Bundang(Seongnam)=41135, Jeju City=50110. `dealYmd` is the transaction month as YYYYMM. Returns: { lawdCode, dealYmd, totalCount, pageNo, numOfRows, items:[{ aptName, dealYear, dealMonth, dealDay, dealAmount(10K KRW), excluUseAr(sqm), floor, buildYear, umdNm(legal dong), jibun(lot), roadName, dealingType }] }.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `lawdCode` · `dealYmd` · `numOfRows` · `pageNo`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; `DATA_GO_KR_APT_KEY`</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory t-kofic" data-name="getkoficboxoffice" data-desc="kofic (korean film council) daily box-office ranking (kr; single api key required, free instant issuance). issue the key at https://www.kobis.or.kr/kobisopenapi/ and set kofic_api_key on the tool's st" data-category="web" data-tags="korea" data-preset="" data-env="KOFIC_API_KEY" markdown>
<a class="tcg-stretched-link" href="korea/#getKoficBoxOffice" aria-label="Open getKoficBoxOffice in Korea">getKoficBoxOffice</a>
<div class="tcg-name"><span class="tcg-name__text">getKoficBoxOffice</span> <span class="cost">🔑 × 1</span></div>
<div class="tcg-art" markdown>:material-movie-outline:</div>
<div class="tcg-type">web · korea <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
KOFIC (Korean Film Council) daily box-office ranking (KR; single API key required, free and issued instantly). Get the key at https://www.kobis.or.kr/kobisopenapi/ and set KOFIC_API_KEY on the tool's staticVariables, or inject as env var. `targetDate` is typically yesterday (a day's totals are published after the day ends). Both YYYYMMDD and YYYY-MM-DD are accepted. Optional filters: `multiMovieYn` (Y=diversity films only / N=commercial films only), `repNationCd` (K=Korean / F=foreign), `wideAreaCd` (screening region). Returns: { type, showRange, count, movies:[{ rank, rankChange, isNew, movieCode, title, openDate, salesAmount, salesShare, salesAccumulated, audience, audienceAccumulated, screens, shows }] }.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `targetDate` · `multiMovieYn` · `repNationCd` · `wideAreaCd`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; `KOFIC_API_KEY`</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory t-kma" data-name="getkmashorttermforecast" data-desc="kma short-term weather forecast - hourly forecast for the next ~72 hours by lat/lon or kma grid coordinates (nx,ny). kr; data.go.kr servicekey required, separate kma service registration. register the" data-category="web" data-tags="korea,weather" data-preset="" data-env="DATA_GO_KR_KMA_KEY" markdown>
<a class="tcg-stretched-link" href="korea/#getKmaShortTermForecast" aria-label="Open getKmaShortTermForecast in Korea">getKmaShortTermForecast</a>
<div class="tcg-name"><span class="tcg-name__text">getKmaShortTermForecast</span> <span class="cost">🔑 × 1</span></div>
<div class="tcg-art" markdown>:material-weather-cloudy:</div>
<div class="tcg-type">web · korea · weather <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
KMA short-term weather forecast - hourly forecast for the next ~72 hours by lat/lon or KMA grid coordinates (nx,ny). KR; data.go.kr serviceKey required, separate KMA service registration. Register for the `KMA short-term forecast service` at data.go.kr, receive a serviceKey, and set DATA_GO_KR_KMA_KEY on the tool's staticVariables, or inject as env var. Coordinates: pass either (latitude, longitude) or (nx, ny). Lat/lon are converted internally to KMA Lambert grid. baseDate/baseTime default to the 0500 release of the current UTC date (KMA releases at 02/05/08/11/14/17/20/23). Response is pivoted to 1-hour slots: { fcstDate, fcstTime, temp(℃), humidity(%), precipProbability(%), precipType, precipAmount, skyCondition, windSpeed(m/s), windDirection(deg) }.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `latitude` · `longitude` · `nx` · `ny` · `baseDate` · `baseTime`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; `DATA_GO_KR_KMA_KEY`</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory t-datagokr" data-name="getairkoreapm" data-desc="airkorea (data.go.kr) real-time air quality readings by korean province (kr; data.go.kr key required). issue the air-quality servicekey at https://www.data.go.kr/data/15073861/openapi.do and set data_" data-category="web" data-tags="korea,weather" data-preset="" data-env="DATA_GO_KR_AIR_KEY" markdown>
<a class="tcg-stretched-link" href="korea/#getAirKoreaPm" aria-label="Open getAirKoreaPm in Korea">getAirKoreaPm</a>
<div class="tcg-name"><span class="tcg-name__text">getAirKoreaPm</span> <span class="cost">🔑 × 1</span></div>
<div class="tcg-art" markdown>:material-air-filter:</div>
<div class="tcg-type">web · korea · weather <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
AirKorea (data.go.kr) real-time air quality readings by Korean province (KR; data.go.kr key required). Get the air-quality serviceKey at https://www.data.go.kr/data/15073861/openapi.do and set DATA_GO_KR_AIR_KEY on the tool's staticVariables, or inject as env var. Returns: { sidoName, totalCount, stations:[{ stationName, sidoName, dataTime, pm10, pm25, o3, no2, co, so2, khaiValue, khaiGrade }] }. On auth error: { success:false, status, message }.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `sidoName` · `numOfRows`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; `DATA_GO_KR_AIR_KEY`</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory t-mois" data-name="getkoreaemergencyalerts" data-desc="mois (ministry of the interior & safety) emergency disaster-alert sms history (kr; data.go.kr servicekey required). register the `mois emergency disaster alerts` service at data.go.kr, receive a servi" data-category="web" data-tags="korea" data-preset="" data-env="DATA_GO_KR_DISASTER_KEY" markdown>
<a class="tcg-stretched-link" href="korea/#getKoreaEmergencyAlerts" aria-label="Open getKoreaEmergencyAlerts in Korea">getKoreaEmergencyAlerts</a>
<div class="tcg-name"><span class="tcg-name__text">getKoreaEmergencyAlerts</span> <span class="cost">🔑 × 1</span></div>
<div class="tcg-art" markdown>:material-alert-octagon-outline:</div>
<div class="tcg-type">web · korea <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
MOIS (Ministry of the Interior & Safety) emergency disaster-alert SMS history (KR; data.go.kr serviceKey required). Register for the `MOIS emergency disaster alerts` service at data.go.kr, receive a serviceKey, and set DATA_GO_KR_DISASTER_KEY on the tool's staticVariables, or inject as env var. `area` matches the dispatch region name partially (Korean string). `fromDate`/`toDate` accept YYYYMMDD or YYYY-MM-DD. Returns: { totalCount, pageNo, numOfRows, items:[{ serialNo, createDate, message, emergencyStep, disasterType, location }] }.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `area` · `fromDate` · `toDate` · `numOfRows` · `pageNo`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; `DATA_GO_KR_DISASTER_KEY`</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory t-koroad" data-name="gettrafficaccidenthotspots" data-desc="koroad (korea road traffic authority) traffic-accident hotspot zones for one municipality (kr; data.go.kr servicekey required). register the `한국도로교통공단_지자체별 교통사고 다발지역` service at data.go.kr, receive a " data-category="web" data-tags="korea,geo" data-preset="" data-env="DATA_GO_KR_TRAFFIC_KEY" markdown>
<a class="tcg-stretched-link" href="korea/#getTrafficAccidentHotspots" aria-label="Open getTrafficAccidentHotspots in Korea">getTrafficAccidentHotspots</a>
<div class="tcg-name"><span class="tcg-name__text">getTrafficAccidentHotspots</span> <span class="cost">🔑 × 1</span></div>
<div class="tcg-art" markdown>:material-map-marker-alert:</div>
<div class="tcg-type">web · korea · geo <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
KoROAD (Korea Road Traffic Authority) traffic-accident hotspot zones for one municipality (KR; data.go.kr serviceKey required). Register for the `한국도로교통공단_지자체별 교통사고 다발지역` service at data.go.kr, receive a serviceKey, and set DATA_GO_KR_TRAFFIC_KEY on the tool's staticVariables, or inject as env var. `lawdCode` is the 5-digit legal-dong city/county code, the same code getApartmentTradePrice takes. Examples: Gangnam=11680, Seocho=11650, Songpa=11710, Seongdong=11200, Haeundae=26350, Jeju City=50110. The service publishes only the top 3 hotspots per municipality and the newest year lags about 18 months, so an omitted `year` walks backwards until rows appear. Each spot carries WGS84 coordinates, so results feed plotPointsOnMap directly. Returns: { lawdCode, year, totalCount, spots:[{ spotName, accidents, casualties, deaths, seriousInjuries, minorInjuries, reportedInjuries, lat, lng }] }.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `lawdCode` · `year` · `numOfRows`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; `DATA_GO_KR_TRAFFIC_KEY`</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory t-mfds" data-name="searchkoreadruginfo" data-desc="mfds (ministry of food & drug safety) drug product approval search (kr; data.go.kr servicekey required). register the `mfds drug product approval info` service at data.go.kr, receive a servicekey, and" data-category="web" data-tags="korea,search" data-preset="" data-env="DATA_GO_KR_DRUG_KEY" markdown>
<a class="tcg-stretched-link" href="korea/#searchKoreaDrugInfo" aria-label="Open searchKoreaDrugInfo in Korea">searchKoreaDrugInfo</a>
<div class="tcg-name"><span class="tcg-name__text">searchKoreaDrugInfo</span> <span class="cost">🔑 × 1</span></div>
<div class="tcg-art" markdown>:material-pill:</div>
<div class="tcg-type">web · korea · search <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
MFDS (Ministry of Food & Drug Safety) drug product approval search (KR; data.go.kr serviceKey required). Register for the `MFDS drug product approval info` service at data.go.kr, receive a serviceKey, and set DATA_GO_KR_DRUG_KEY on the tool's staticVariables, or inject as env var. At least one of `itemName` (partial product name), `entpName` (company name), or `itemSeq` (product sequence) is required. Returns: { totalCount, pageNo, numOfRows, items:[{ itemSeq, itemName, entpName, itemPermitDate, className, storageMethod, packUnit, validTerm, cancelDate, cancelName, chart }] }.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `itemName` · `entpName` · `itemSeq` · `numOfRows` · `pageNo`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; `DATA_GO_KR_DRUG_KEY`</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory t-datagokr" data-name="calldatagokropenapi" data-desc="data.go.kr generic dispatcher - calls arbitrary data.go.kr services not covered by dedicated tools in this catalog. high-frequency services (air quality / tourism / stocks / ...) have their own tools;" data-category="web" data-tags="korea" data-preset="" data-env="DATA_GO_KR_KEY" markdown>
<a class="tcg-stretched-link" href="korea/#callDataGoKrOpenApi" aria-label="Open callDataGoKrOpenApi in Korea">callDataGoKrOpenApi</a>
<div class="tcg-name"><span class="tcg-name__text">callDataGoKrOpenApi</span> <span class="cost">🔑 × 1</span></div>
<div class="tcg-art" markdown>:material-database:</div>
<div class="tcg-type">web · korea <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
data.go.kr generic dispatcher - calls arbitrary data.go.kr services not covered by dedicated tools in this catalog. High-frequency services (air quality / tourism / stocks / ...) have their own tools; use this dispatcher for the 7,000+ other services (postal codes / road-name addresses / national statistics / ...). Most responses are in Korean. Set the data.go.kr serviceKey on the tool's staticVariables as DATA_GO_KR_KEY, or inject as env var. NOTE: each data.go.kr dataset requires its own service registration (the key value can be the same, but each OpenAPI service is approved separately). Inputs: { servicePath: 'B551011/KorService2/...' (the path after apis.data.go.kr/), query: { pageNo:1, numOfRows:10, ... } (extra query parameters) }. On success: { ok:true, totalCount, pageNo, numOfRows, items, raw }. On failure: { ok:false, status, message } (HTTP error or OpenAPI_ServiceResponse.cmmMsgHeader error).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `servicePath` · `query`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; `DATA_GO_KR_KEY`</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="numbertokoreanwords" data-desc="writes an integer as a korean amount in words: formal check style (e.g. &#x27;일금 일백이십삼만 원정&#x27;), plain reading spaced every four digits (e.g. &#x27;백이십삼만 원&#x27;), and mixed digits (e.g. &#x27;123만 원&#x27;)." data-category="text" data-tags="korea" data-preset="korea-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="korea/#numberToKoreanWords" aria-label="Open numberToKoreanWords in Korea">numberToKoreanWords</a>
<div class="tcg-name"><span class="tcg-name__text">numberToKoreanWords</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-numeric:</div>
<div class="tcg-type">text · korea <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Writes an integer as a Korean amount in words: formal check style (e.g. '일금 일백이십삼만 원정'), plain reading spaced every four digits (e.g. '백이십삼만 원'), and mixed digits (e.g. '123만 원').
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `number` · `style` · `unit`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="romanizekorean" data-desc="romanizes hangul with the revised romanization of korean, applying the main sound changes: liaison, nasalization, l assimilation, palatalization and h aspiration." data-category="text" data-tags="korea" data-preset="korea-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="korea/#romanizeKorean" aria-label="Open romanizeKorean in Korea">romanizeKorean</a>
<div class="tcg-name"><span class="tcg-name__text">romanizeKorean</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-alphabet-latin:</div>
<div class="tcg-type">text · korea <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Romanizes Hangul with the Revised Romanization of Korean, applying the main sound changes: liaison, nasalization, l assimilation, palatalization and h aspiration.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `capitalize` · `nouns`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="decomposehangul" data-desc="splits hangul syllables into jamo, extracts initial consonants (choseong), or composes compatibility jamo back into syllables." data-category="text" data-tags="korea" data-preset="" data-env="" markdown>
<a class="tcg-stretched-link" href="korea/#decomposeHangul" aria-label="Open decomposeHangul in Korea">decomposeHangul</a>
<div class="tcg-name"><span class="tcg-name__text">decomposeHangul</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-puzzle-outline:</div>
<div class="tcg-type">text · korea <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Splits Hangul syllables into jamo, extracts initial consonants (choseong), or composes compatibility jamo back into syllables.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `mode` · `splitCompound`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

<div class="tcg-card tcg-card--directory" data-name="validatekrbusinessnumber" data-desc="validates the check digit of a korean business registration number (10 digits, written 123-45-67890) and describes its type code (individual, corporation, non-profit, government)." data-category="math" data-tags="korea" data-preset="korea-toolkit" data-env="" markdown>
<a class="tcg-stretched-link" href="korea/#validateKrBusinessNumber" aria-label="Open validateKrBusinessNumber in Korea">validateKrBusinessNumber</a>
<div class="tcg-name"><span class="tcg-name__text">validateKrBusinessNumber</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-card-account-details-outline:</div>
<div class="tcg-type">math · korea <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Validates the check digit of a Korean business registration number (10 digits, written 123-45-67890) and describes its type code (individual, corporation, non-profit, government).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `number`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-page">→ Korea</div>
</div>

</div>

</div>

</div>
</div>

## Expose and call { #expose-and-call }

No JavaScript is needed to use the tools: pick a preset (or let chat discover tools), and the built-in MCP server publishes them.

- **Streamable HTTP** at `http://localhost:8282/mcp` is **always on**. The in-app **MCP Inspector** and **Agentic Chat** use it, and so do external clients such as **Claude Code**, **Cursor** and **Claude Desktop** (via `mcp-remote`).
- **STDIO** is **opt-in** (the `mcp-stdio` Spring profile) for an external client that wants to start the playground as its own child process; the server then lives and dies with that client.

Before exposing a tool to an external client, run it in the **MCP Inspector** to check its schema and output in isolation.

- → [Tool Studio: Connect to the Built-in MCP Server](../tool-studio/index.md#connect-to-the-built-in-mcp-server) - wiring external clients over Streamable HTTP
- → [Alternative Runtimes: distribution channels and MCP transports](../../getting-started/alternative-runtimes.md#how-distribution-channels-map-to-mcp-transports) - Docker and fat-JAR launchers for STDIO
- → [MCP Server: MCP Inspector](../mcp-server/index.md#mcp-inspector) - exercise tools, resources and prompts before exposing them
- → [Agentic Chat](../agentic-chat/index.md) - call them from a model conversation

## Fork a tool { #fork-a-tool }

Each default tool's JavaScript source (in Tool Studio, and on most reference cards) is a working example of the sandbox helpers: `fetch`, `safety.fs.*`, `safety.doc.*`, `safety.parser.*`, `crypto.subtle` and the rest. Open one in Tool Studio, use **Copy And New Tool**, change it, and **Test & Publish**. The moment Local Pass succeeds, your tool joins the same built-in MCP server, and Agentic Chat and external clients see it without a restart.

The tools run identically on macOS, Windows and Linux: one JVM artifact executes every tool through GraalVM, and the helpers ride on the JVM for paths, TLS, parsers and crypto, so there is no per-OS build, native dependency or toolchain to install. Details in [Tool Studio → Cross-platform by design](../tool-studio/index.md#cross-platform-by-design).

- → [Tool Studio: Built-in JavaScript Helpers](../tool-studio/index.md#built-in-javascript-helpers) - the full helper surface
- → [Tool Studio: Local Pass - Test Before Publish](../tool-studio/index.md#local-pass-test-before-publish) - the publish gate
- → [Tutorial 1: Author a Tool](../../tutorials/1-author-tool.md) - first walkthrough

## Recipes and tutorials { #recipes }

Each page has a **Composition patterns** section near the end. For complete walk-throughs:

- [Tutorial 8: Default Tool Recipes](../../tutorials/8-default-tool-recipes.md) - five chains built as new tools in Tool Studio: a Hacker News digest, release notes to Slack, a forecast to a calendar event, the price gap between two Korean exchanges, and a log summary.
- [Tutorial 13: Upload and Analyze a File](../../tutorials/13-upload-a-file.md) and [Tutorial 15: Investigate Documents](../../tutorials/15-investigate-documents.md) - the file tools from chat.
- [Tutorial 23: Edit Files with Approval](../../tutorials/23-edit-files-with-approval.md) - a local model finds, edits and patches files the way a coding agent does, with every change approved first.
- [Tutorial 24: Documents to a Spreadsheet](../../tutorials/24-documents-to-spreadsheet.md) - read a folder of PDFs and Word files and write one Excel summary.

## Environment variables - short list

17 tools need a key or webhook URL and stay drafts until it is set:

| Env var | Used by | Page |
|---|---|---|
| `GOOGLE_API_KEY` + `GOOGLE_PSE_ID` | `googlePseSearch` | [Web & Research](web-research.md#keys-secrets) |
| `OPENAI_API_KEY` | `openaiResponseGenerator` | [Agent](agent.md#keys-secrets) |
| `SLACK_WEBHOOK_URL` | `sendSlackMessage` | [Agent](agent.md#keys-secrets) |
| Naver, Kakao, Seoul, KAMIS, KOFIC and data.go.kr keys | 14 Korea tools | [Korea](korea.md#keys-secrets) |

One more variable is configuration, not a secret: `SPRING_AI_PLAYGROUND_TOOL_STUDIO_FS_BASE_PATH` sets the working directory of the [Files & Documents](files.md#keys-secrets) and memory tools (default `${user.home}/spring-ai-playground/workspace`).

How to set them (desktop launcher, Docker `-e`, or a source run) is covered once in the [Configuration reference](../../getting-started/configuration.md#how). Values are resolved at runtime from the environment, never stored in the tool spec, and masked from `console.log` output when the full value appears.

→ [Tool Studio: Key Tool Studio Capabilities](../tool-studio/index.md#key-tool-studio-capabilities) - Static Variables, secret masking, and how env-backed values reach the JavaScript.

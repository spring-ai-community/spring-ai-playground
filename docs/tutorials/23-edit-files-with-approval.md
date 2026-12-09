---
description: Tutorial 23 - let a local model create, edit and patch a file the way a coding agent does, with writeTextFile, editTextFile and applyPatch, approving every change before it lands.
---

# Tutorial 23 - Edit Files with Approval

**Time** 6 min · **Difficulty** ★★☆ · **Surfaces** Agentic Chat

!!! abstract "Goal"
    Give a local model the file workflow of a cloud coding agent - create a file, change it, apply a patch, read it back - and stay in control of every write. You ask in plain language; the model finds the file tools on its own through [dynamic tool discovery](../features/agentic-chat/dynamic-tool-discovery.md), and each change stops at a **Tool approval required** dialog until you approve it.

## Before you start

- Open **Agentic Chat**. A new chat starts with the **Self-equipping agent** preset, so the tool selector reads **Dynamic - searching all tools**; leave it that way. (The **Coding Agent** tool preset exposes the same file tools to external MCP clients.)
- Set the thinking selector in the bottom bar to **Off**.
- Pick a tool-capable model: click the **gear** icon, change **Model**, then **Apply & New Chat**. The run below uses `gemma4:12b`; `qwen3.5:9b` completed steps 1, 2 and 4 in an earlier run.

## Steps

1. **Create a file.** Send:

    ```text
    Create a file named app.properties in the working directory with exactly these three lines:
    server.port=8080
    app.name=demo
    app.timeout=30
    ```

    The model searches for a write tool, finds [`writeTextFile`](../features/default-tools/files.md#writeTextFile), and the chat pauses with a **Tool approval required** dialog. It shows the risk chip **L4 - High**, the tool name and the exact arguments (the path and the three lines), a **Decline** link with a three-minute countdown, and **Approve**. Click **Approve**. The file is written and the model confirms it.

2. **Change two values in one call.** Send:

    ```text
    In app.properties, change server.port to 9090 and app.timeout to 60. Make both changes in a single tool call.
    ```

    The model picks [`editTextFile`](../features/default-tools/files.md#editTextFile) and replaces the whole three-line block with the new one in a single exact-match edit. The approval dialog shows both the `oldString` and the `newString`, so you see the change before it happens. Approve it.

3. **Apply a patch.** Send:

    ```text
    Use applyPatch to add the line app.retries=3 after app.timeout=60 in app.properties.
    ```

    [`applyPatch`](../features/default-tools/files.md#applyPatch) takes a unified diff or the V4A patch format that Codex's `apply_patch` uses. The dialog shows the patch itself:

    ![The Tool approval required dialog for applyPatch - an L4 - High chip, the unified diff that adds app.retries=3 after app.timeout=60, a Decline link with a 3:00 countdown, and the Approve button](../assets/images/tutorials/tutorial-23-patch-approval.png){ width="470" }
    *Every hunk is matched against the file before anything is written; if one hunk does not match, no file changes at all.*

    Approve it.

4. **Read it back.** Send `Read app.properties and show me its current content.` The model calls [`readTextFile`](../features/default-tools/files.md#readTextFile), which only reads, so no dialog appears.

    ![The answer showing app.properties with server.port=9090, app.name=demo, app.timeout=60 and app.retries=3, under a folded MCP TOOLS row listing toolSearchTool and readTextFile](../assets/images/tutorials/tutorial-23-result.png)
    *Each of the three writes was approved separately; the read ran straight away.*

## What to observe

- **Every write waits for you.** The three file-changing tools rank **L4**, and all 17 tools that create, change, move or delete files ask first. Click **Decline** instead of **Approve** and the tool does not run.
- **The model found the tools itself.** The folded **MCP TOOLS** row lists `toolSearchTool` before each file tool: the model described what it needed and equipped only that tool.
- **Writes stay in the conversation's folder.** In a chat, the working directory is `workspace/<conversationId>/` under the app's home, so `app.properties` lives with this conversation and is removed when you delete the conversation, unless you untick **Also delete N workspace file(s) created by this chat** in the delete dialog. Reads may reach your whole home directory; writes may not leave that folder. Ask `What directories can you use?` and the model calls `listAllowedDirectories` to show both.
- **Delete and move are a step further.** `deleteFile`, `deleteDir` and `moveFile` rank **L5** and ask with a stronger confirmation. [Tutorial 11](11-human-approval.md) walks through that escalation.

!!! tip "Why this matters"
    A coding agent's value is that it edits files for you; its risk is the same thing. Here the model gets the same read, edit and patch tools, but the sandbox only lets it write in one folder and every change shows you the exact arguments first. The one-to-one mapping to the Claude Code and Codex tools is in [Default Tools → Coming from Claude Code or Codex](../features/default-tools/index.md#coming-from-claude-code-or-codex), and the full set is on [Files & Documents](../features/default-tools/files.md).

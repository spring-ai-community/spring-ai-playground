videos: ep8
title: Agent
description: Default Tools - Agent reference. 11 tools that support the agent itself - a file-based memory compatible with the Anthropic memory tool, a knowledge-graph memory, a sequential-thinking scratchpad, multiple-choice questions, file upload and image description in chat, and hand-offs to OpenAI and Slack.

# Default Tools - Agent

The 11 tools on this page help the agent work rather than look something up: remember what it learned during a long task, think a hard problem through step by step, ask you a question or for a file, look at an image you shared, and hand work to another service. In Tool Studio they carry the `AGENT` category, except `openaiResponseGenerator` (`AI`) and `sendSlackMessage` (`MESSAGING`).

## Memory { #memory }

Four tools implement the commands of the **Anthropic memory tool** over a `/memories` directory: `memoryView` (view), `memoryWrite` (create, str_replace, insert), `memoryDelete` and `memoryRename`. `knowledgeGraphMemory` offers the operations of the MCP memory server (entities, relations, observations) over one JSON file.

The `/memories` path maps to a `memories/` folder inside the working directory. Inside a chat that is the conversation's own subdirectory, so **memory belongs to one conversation** and is removed with it unless you choose to keep its workspace files; an external MCP client without a conversation uses the working directory root and keeps one memory across calls. Paths outside `/memories`, `.` and `..` segments, backslashes and percent-encoding are rejected.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="memoryView" data-tool-id="memoryView" data-tool-title="memoryView" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

For a directory it lists files and folders up to 2 levels deep with human-readable sizes, skipping hidden items and node\_modules; viewing an empty or missing /memories is not an error. For a file it returns the text with 6-character right-aligned line numbers, optionally limited by viewRange, and cuts views longer than 16000 characters (truncated: true). Paths must start with /memories and map to the memories/ folder inside the working directory; '..', '.', backslashes and percent-encoding are rejected. Returns: directory { path, type, entries: [{ path, type, size }], listing } or file { path, type, totalLines, startLine, endLine, content, truncated? }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | Memory path to view, e.g. /memories or /memories/notes.md |
| `viewRange` | `ARRAY` |  | Optional [startLine, endLine] (1-based, inclusive) for files; [startLine, -1] reads to the end |

**Sandbox** - Sandbox needs **`fileRead`** (L3). Reads are confined to the `memories/` folder inside the working directory.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const memoryPath = (raw, label) => {
  const value = raw == null ? '' : String(raw);
  if (value !== '/memories' && !value.startsWith('/memories/')) {
    throw new Error(
      `${label} must be /memories or start with /memories/ (got "${value}")`
    );
  }
  if (/[\\%\u0000]/.test(value))
    throw new Error(
      `${label} must not contain backslashes, percent signs or NUL characters: ${value}`
    );
  const segments = value
    .split('/')
    .slice(2)
    .filter((segment) => segment !== '');
  if (segments.some((segment) => segment === '.' || segment === '..'))
    throw new Error(`${label} must not contain "." or ".." segments: ${value}`);
  return {
    display: ['/memories', ...segments].join('/'),
    relative: ['memories', ...segments].join('/'),
    root: segments.length === 0,
  };
};

const target = memoryPath(path, 'path');
const MAX_VIEW_CHARS = 16000;
const LISTING_HEADER = `Here're the files and directories up to 2 levels deep in ${target.display}, excluding hidden items and node_modules:`;

const humanSize = (bytes) => {
  if (bytes < 1024) return `${bytes}B`;
  const units = ['K', 'M', 'G', 'T'];
  let size = bytes / 1024;
  let unit = 0;
  while (size >= 1024 && unit < units.length - 1) {
    size /= 1024;
    unit++;
  }
  return `${size.toFixed(1)}${units[unit]}`;
};

if (!safety.fs.exists(target.relative)) {
  if (target.root)
    return {
      path: target.display,
      type: 'directory',
      entries: [],
      listing: `${LISTING_HEADER}\n0B\t${target.display}`,
    };
  throw new Error(
    `The path ${target.display} does not exist. Please provide a valid path.`
  );
}

if (safety.fs.stat(target.relative).directory) {
  const entries = [];
  const walk = (relative, display, depth) => {
    let total = 0;
    const names = safety.fs
      .list(relative)
      .map((child) => String(child).split(/[\\/]/).pop())
      .sort();
    for (const name of names) {
      if (name.startsWith('.') || name === 'node_modules') continue;
      const stat = safety.fs.stat(`${relative}/${name}`);
      const entry = {
        path: `${display}/${name}`,
        type: stat.directory ? 'directory' : 'file',
        size: stat.size,
      };
      if (depth <= 2) entries.push(entry);
      if (stat.directory)
        entry.size = walk(`${relative}/${name}`, entry.path, depth + 1);
      total += entry.size;
    }
    return total;
  };
  const total = walk(target.relative, target.display, 1);
  const lines = [
    `${humanSize(total)}\t${target.display}`,
    ...entries.map((entry) => `${humanSize(entry.size)}\t${entry.path}`),
  ];
  return {
    path: target.display,
    type: 'directory',
    entries,
    listing: `${LISTING_HEADER}\n${lines.join('\n')}`,
  };
}

const content = safety.fs.readText(target.relative);
const lines = content.split('\n');
if (content.endsWith('\n')) lines.pop();
if (lines.length > 999999)
  throw new Error(
    `File ${target.display} exceeds maximum line limit of 999,999 lines.`
  );

let start = 1;
let end = lines.length;
if (Array.isArray(viewRange) && viewRange.length > 0) {
  const [first, last] = viewRange;
  const valid =
    viewRange.length === 2 &&
    Number.isInteger(first) &&
    Number.isInteger(last) &&
    first >= 1 &&
    first <= lines.length &&
    (last === -1 || (last >= first && last <= lines.length));
  if (!valid)
    throw new Error(
      `Invalid viewRange [${viewRange.join(', ')}]: use [startLine, endLine] within 1..${lines.length}, or [startLine, -1] to read to the end`
    );
  start = first;
  end = last === -1 ? lines.length : last;
}

let numbered = lines
  .slice(start - 1, end)
  .map((line, index) => `${String(start + index).padStart(6)}\t${line}`)
  .join('\n');
let truncated = false;
if (numbered.length > MAX_VIEW_CHARS) {
  const lineBreak = numbered.lastIndexOf('\n', MAX_VIEW_CHARS);
  numbered = numbered.slice(0, lineBreak > 0 ? lineBreak : MAX_VIEW_CHARS);
  truncated = true;
  end = start + numbered.split('\n').length - 1;
}
const result = {
  path: target.display,
  type: 'file',
  totalLines: lines.length,
  startLine: start,
  endLine: end,
  content: `Here's the content of ${target.display} with line numbers:\n${numbered}`,
};
if (truncated) result.truncated = true;
return result;
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="memoryWrite" data-tool-id="memoryWrite" data-tool-title="memoryWrite" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

'create' writes a new file (an existing file is an error); 'str\_replace' replaces `oldStr`, which must occur exactly once, with `newStr` and returns a numbered snippet around the edit; 'insert' adds `insertText` after line `insertLine` (0 = beginning). Parent folders are created as needed. Paths must start with /memories and map to the memories/ folder inside the working directory; '..', '.', backslashes and percent-encoding are rejected. Returns: { ok, command, path, message, snippet? }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `command` | `STRING` | ✓ | 'create', 'str\_replace' or 'insert' |
| `path` | `STRING` | ✓ | Memory file path, e.g. /memories/notes.md |
| `fileText` | `STRING` |  | Full file content (create) |
| `oldStr` | `STRING` |  | Exact text to replace; must be unique in the file (str\_replace) |
| `newStr` | `STRING` |  | Replacement text; omit or leave empty to delete oldStr (str\_replace) |
| `insertLine` | `INTEGER` |  | Insert after this 1-based line; 0 inserts at the beginning (insert) |
| `insertText` | `STRING` |  | Text to insert (insert) |

**Sandbox** - Sandbox needs **`fileWrite`** (inherent L4). Not gated by human-in-the-loop approval, so the chip stays at `L4`. Writes are confined to the working directory.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const memoryPath = (raw, label) => {
  const value = raw == null ? '' : String(raw);
  if (value !== '/memories' && !value.startsWith('/memories/')) {
    throw new Error(
      `${label} must be /memories or start with /memories/ (got "${value}")`
    );
  }
  if (/[\\%\u0000]/.test(value))
    throw new Error(
      `${label} must not contain backslashes, percent signs or NUL characters: ${value}`
    );
  const segments = value
    .split('/')
    .slice(2)
    .filter((segment) => segment !== '');
  if (segments.some((segment) => segment === '.' || segment === '..'))
    throw new Error(`${label} must not contain "." or ".." segments: ${value}`);
  return {
    display: ['/memories', ...segments].join('/'),
    relative: ['memories', ...segments].join('/'),
    root: segments.length === 0,
  };
};

const action = command == null ? '' : String(command);
if (!['create', 'str_replace', 'insert'].includes(action))
  throw new Error(
    `command must be 'create', 'str_replace' or 'insert' (got '${action}')`
  );
const target = memoryPath(path, 'path');
if (target.root)
  throw new Error(
    'path must name a file under /memories, not the /memories directory itself'
  );
const exists = safety.fs.exists(target.relative);
const isFile = exists && !safety.fs.stat(target.relative).directory;
const numberLines = (lines, first) =>
  lines
    .map((line, index) => `${String(first + index).padStart(6)}\t${line}`)
    .join('\n');

if (action === 'create') {
  if (fileText == null) throw new Error('fileText is required for create');
  if (exists) throw new Error(`File ${target.display} already exists`);
  safety.fs.writeText(target.relative, String(fileText));
  return {
    ok: true,
    command: action,
    path: target.display,
    message: `File created successfully at: ${target.display}`,
  };
}

if (action === 'str_replace') {
  if (!isFile)
    throw new Error(
      `The path ${target.display} does not exist. Please provide a valid path.`
    );
  if (oldStr == null || oldStr === '')
    throw new Error('oldStr is required for str_replace');
  const needle = String(oldStr);
  const replacement = newStr == null ? '' : String(newStr);
  const content = safety.fs.readText(target.relative);
  const pieces = content.split(needle);
  if (pieces.length === 1)
    throw new Error(
      `No replacement was performed, old_str \`${needle}\` did not appear verbatim in ${target.display}.`
    );
  if (pieces.length > 2) {
    const lineNumbers = [];
    let offset = 0;
    for (const piece of pieces.slice(0, -1)) {
      offset += piece.length;
      lineNumbers.push(content.slice(0, offset).split('\n').length);
      offset += needle.length;
    }
    throw new Error(
      `No replacement was performed. Multiple occurrences of old_str \`${needle}\` in lines: ${lineNumbers.join(', ')}. Please ensure it is unique`
    );
  }
  const updated = pieces[0] + replacement + pieces[1];
  safety.fs.writeText(target.relative, updated);
  const editedLine = pieces[0].split('\n').length;
  const updatedLines = updated.split('\n');
  const first = Math.max(1, editedLine - 4);
  const last = Math.min(
    updatedLines.length,
    editedLine + replacement.split('\n').length - 1 + 4
  );
  return {
    ok: true,
    command: action,
    path: target.display,
    message: 'The memory file has been edited.',
    snippet: numberLines(updatedLines.slice(first - 1, last), first),
  };
}

if (!isFile) throw new Error(`The path ${target.display} does not exist`);
if (!Number.isInteger(insertLine))
  throw new Error(
    'insertLine is required for insert (0 inserts at the beginning)'
  );
if (insertText == null) throw new Error('insertText is required for insert');
const content = safety.fs.readText(target.relative);
const endsWithNewline = content === '' || content.endsWith('\n');
const lines =
  content === ''
    ? []
    : (content.endsWith('\n') ? content.slice(0, -1) : content).split('\n');
if (insertLine < 0 || insertLine > lines.length) {
  throw new Error(
    `Invalid \`insertLine\` parameter: ${insertLine}. It should be within the range of lines of the file: [0, ${lines.length}]`
  );
}
lines.splice(
  insertLine,
  0,
  ...String(insertText).replace(/\n$/, '').split('\n')
);
safety.fs.writeText(
  target.relative,
  lines.join('\n') + (endsWithNewline ? '\n' : '')
);
return {
  ok: true,
  command: action,
  path: target.display,
  message: `The file ${target.display} has been edited.`,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="memoryDelete" data-tool-id="memoryDelete" data-tool-title="memoryDelete" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

The /memories directory itself cannot be deleted and deletion cannot be undone. Paths must start with /memories and map to the memories/ folder inside the working directory; '..', '.', backslashes and percent-encoding are rejected. Returns: { ok, path, type: 'file'|'directory', removed, message }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | Memory file or folder to delete, e.g. /memories/old\_notes.md |

**Sandbox** - Sandbox needs **`fileWrite`** and is flagged **`destructive`** (inherent L5). Gated by human-in-the-loop approval, so the effective chip reads `L5 → L4`. Confined to the working directory.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const memoryPath = (raw, label) => {
  const value = raw == null ? '' : String(raw);
  if (value !== '/memories' && !value.startsWith('/memories/')) {
    throw new Error(
      `${label} must be /memories or start with /memories/ (got "${value}")`
    );
  }
  if (/[\\%\u0000]/.test(value))
    throw new Error(
      `${label} must not contain backslashes, percent signs or NUL characters: ${value}`
    );
  const segments = value
    .split('/')
    .slice(2)
    .filter((segment) => segment !== '');
  if (segments.some((segment) => segment === '.' || segment === '..'))
    throw new Error(`${label} must not contain "." or ".." segments: ${value}`);
  return {
    display: ['/memories', ...segments].join('/'),
    relative: ['memories', ...segments].join('/'),
    root: segments.length === 0,
  };
};

const target = memoryPath(path, 'path');
if (target.root)
  throw new Error('The /memories directory itself cannot be deleted');
if (!safety.fs.exists(target.relative))
  throw new Error(`The path ${target.display} does not exist`);
const directory = safety.fs.stat(target.relative).directory;
const removed = directory
  ? Number(safety.fs.deleteDir(target.relative))
  : safety.fs.delete(target.relative)
    ? 1
    : 0;
return {
  ok: true,
  path: target.display,
  type: directory ? 'directory' : 'file',
  removed,
  message: `Successfully deleted ${target.display}`,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="memoryRename" data-tool-id="memoryRename" data-tool-title="memoryRename" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

The destination must not exist (nothing is overwritten), the /memories directory itself cannot be renamed, and a folder cannot be moved into itself. Missing destination folders are created. Paths must start with /memories and map to the memories/ folder inside the working directory; '..', '.', backslashes and percent-encoding are rejected. Returns: { ok, oldPath, newPath, message }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `oldPath` | `STRING` | ✓ | Existing memory path, e.g. /memories/draft.md |
| `newPath` | `STRING` | ✓ | New memory path, e.g. /memories/archive/draft.md |

**Sandbox** - Sandbox needs **`fileWrite`** and is flagged **`destructive`** (inherent L5). Gated by human-in-the-loop approval, so the effective chip reads `L5 → L4`. Confined to the working directory.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const memoryPath = (raw, label) => {
  const value = raw == null ? '' : String(raw);
  if (value !== '/memories' && !value.startsWith('/memories/')) {
    throw new Error(
      `${label} must be /memories or start with /memories/ (got "${value}")`
    );
  }
  if (/[\\%\u0000]/.test(value))
    throw new Error(
      `${label} must not contain backslashes, percent signs or NUL characters: ${value}`
    );
  const segments = value
    .split('/')
    .slice(2)
    .filter((segment) => segment !== '');
  if (segments.some((segment) => segment === '.' || segment === '..'))
    throw new Error(`${label} must not contain "." or ".." segments: ${value}`);
  return {
    display: ['/memories', ...segments].join('/'),
    relative: ['memories', ...segments].join('/'),
    root: segments.length === 0,
  };
};

const source = memoryPath(oldPath, 'oldPath');
const destination = memoryPath(newPath, 'newPath');
if (source.root)
  throw new Error('The /memories directory itself cannot be renamed');
if (destination.root)
  throw new Error(
    'newPath must name an entry under /memories, not /memories itself'
  );
if (!safety.fs.exists(source.relative))
  throw new Error(`The path ${source.display} does not exist`);
if (safety.fs.exists(destination.relative))
  throw new Error(`The destination ${destination.display} already exists`);
if (destination.display.startsWith(`${source.display}/`))
  throw new Error(`Cannot move ${source.display} into itself`);
safety.fs.move(source.relative, destination.relative);
return {
  ok: true,
  oldPath: source.display,
  newPath: destination.display,
  message: `Successfully renamed ${source.display} to ${destination.display}`,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="knowledgeGraphMemory" data-tool-id="knowledgeGraphMemory" data-tool-title="knowledgeGraphMemory" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Operations: create\_entities, create\_relations, add\_observations, delete\_entities (also removes their relations), delete\_observations, delete\_relations, read\_graph, search\_nodes (case-insensitive match on name, type and observations) and open\_nodes. Existing entities and duplicate relations or observations are skipped; add\_observations fails, writing nothing, if an entity is missing. Returns: read\_graph, search\_nodes and open\_nodes { entities: [{ name, entityType, observations }], relations: [{ from, to, relationType }] }; write operations { operation, created?, skipped?, results?, deletedEntities?, deletedRelations?, deletedObservations? }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `operation` | `STRING` | ✓ | One of create\_entities, create\_relations, add\_observations, delete\_entities, delete\_observations, delete\_relations, read\_graph, search\_nodes, open\_nodes |
| `entities` | `ARRAY` |  | create\_entities: [{ name, entityType, observations: [string] }] |
| `relations` | `ARRAY` |  | create\_relations and delete\_relations: [{ from, to, relationType }] (relationType in active voice, e.g. 'depends\_on') |
| `observations` | `ARRAY` |  | add\_observations: [{ entityName, contents: [string] }] |
| `entityNames` | `ARRAY` |  | delete\_entities: entity names to delete |
| `deletions` | `ARRAY` |  | delete\_observations: [{ entityName, observations: [string] }] |
| `query` | `STRING` |  | search\_nodes: text to look for |
| `names` | `ARRAY` |  | open\_nodes: entity names to return |

**Sandbox** - Sandbox needs **`fileWrite`** (inherent L4). Not gated by human-in-the-loop approval, so the chip stays at `L4`. Writes are confined to the working directory.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const STORE = 'memories/knowledge-graph.json';
const OPERATIONS = [
  'create_entities',
  'create_relations',
  'add_observations',
  'delete_entities',
  'delete_observations',
  'delete_relations',
  'read_graph',
  'search_nodes',
  'open_nodes',
];
const op = operation == null ? '' : String(operation);
if (!OPERATIONS.includes(op))
  throw new Error(
    `operation must be one of: ${OPERATIONS.join(', ')} (got '${op}')`
  );

const requireList = (value, name, shape) => {
  if (!Array.isArray(value) || value.length === 0)
    throw new Error(`${op} requires ${name}: ${shape}`);
  return value;
};
const requireText = (value, field, where) => {
  if (typeof value !== 'string' || value.trim() === '')
    throw new Error(`${where}: ${field} must be a non-empty string`);
  return value;
};
const requireStrings = (value, field, where) => {
  if (!Array.isArray(value) || value.some((item) => typeof item !== 'string'))
    throw new Error(`${where}: ${field} must be an array of strings`);
  return value.map(String);
};
const toEntity = (item, index) => {
  const where = `entities[${index}]`;
  return {
    name: requireText(item && item.name, 'name', where),
    entityType: requireText(item && item.entityType, 'entityType', where),
    observations:
      item.observations == null
        ? []
        : requireStrings(item.observations, 'observations', where),
  };
};
const toRelation = (item, index) => {
  const where = `relations[${index}]`;
  return {
    from: requireText(item && item.from, 'from', where),
    to: requireText(item && item.to, 'to', where),
    relationType: requireText(item && item.relationType, 'relationType', where),
  };
};
const sameRelation = (left, right) =>
  left.from === right.from &&
  left.to === right.to &&
  left.relationType === right.relationType;

const load = () => {
  if (!safety.fs.exists(STORE)) return { entities: [], relations: [] };
  let graph;
  try {
    graph = JSON.parse(safety.fs.readText(STORE));
  } catch (e) {
    throw new Error(`${STORE} is not valid JSON: ${e.message}`);
  }
  if (
    graph == null ||
    !Array.isArray(graph.entities) ||
    !Array.isArray(graph.relations)
  ) {
    throw new Error(
      `${STORE} must be an object with "entities" and "relations" arrays`
    );
  }
  return graph;
};
const save = (graph) =>
  safety.fs.writeText(STORE, JSON.stringify(graph, null, 2) + '\n');
const subgraph = (graph, keep) => {
  const entities = graph.entities.filter(keep);
  const names = new Set(entities.map((entity) => entity.name));
  return {
    entities,
    relations: graph.relations.filter(
      (relation) => names.has(relation.from) && names.has(relation.to)
    ),
  };
};

const graph = load();
switch (op) {
  case 'read_graph':
    return graph;
  case 'search_nodes': {
    const needle = requireText(query, 'query', op).toLowerCase();
    return subgraph(
      graph,
      (entity) =>
        entity.name.toLowerCase().includes(needle) ||
        entity.entityType.toLowerCase().includes(needle) ||
        entity.observations.some((observation) =>
          observation.toLowerCase().includes(needle)
        )
    );
  }
  case 'open_nodes': {
    const wanted = new Set(
      requireStrings(
        requireList(names, 'names', '["entity name", ...]'),
        'names',
        op
      )
    );
    return subgraph(graph, (entity) => wanted.has(entity.name));
  }
  case 'create_entities': {
    const incoming = requireList(
      entities,
      'entities',
      '[{name, entityType, observations}]'
    ).map(toEntity);
    const known = new Set(graph.entities.map((entity) => entity.name));
    const created = [];
    for (const entity of incoming) {
      if (known.has(entity.name)) continue;
      known.add(entity.name);
      created.push(entity);
    }
    graph.entities.push(...created);
    save(graph);
    return {
      operation: op,
      created,
      skipped: incoming.length - created.length,
    };
  }
  case 'create_relations': {
    const incoming = requireList(
      relations,
      'relations',
      '[{from, to, relationType}]'
    ).map(toRelation);
    const created = [];
    for (const relation of incoming) {
      if (
        !graph.relations.some((existing) => sameRelation(existing, relation))
      ) {
        graph.relations.push(relation);
        created.push(relation);
      }
    }
    save(graph);
    return {
      operation: op,
      created,
      skipped: incoming.length - created.length,
    };
  }
  case 'add_observations': {
    const requests = requireList(
      observations,
      'observations',
      '[{entityName, contents}]'
    ).map((item, index) => ({
      entityName: requireText(
        item && item.entityName,
        'entityName',
        `observations[${index}]`
      ),
      contents: requireStrings(
        item && item.contents,
        'contents',
        `observations[${index}]`
      ),
    }));
    const results = requests.map((request) => {
      const entity = graph.entities.find(
        (candidate) => candidate.name === request.entityName
      );
      if (entity == null)
        throw new Error(`Entity with name ${request.entityName} not found`);
      const addedObservations = [];
      for (const content of request.contents) {
        if (
          entity.observations.includes(content) ||
          addedObservations.includes(content)
        )
          continue;
        addedObservations.push(content);
      }
      entity.observations.push(...addedObservations);
      return { entityName: request.entityName, addedObservations };
    });
    save(graph);
    return { operation: op, results };
  }
  case 'delete_entities': {
    const doomed = new Set(
      requireStrings(
        requireList(entityNames, 'entityNames', '["entity name", ...]'),
        'entityNames',
        op
      )
    );
    const entityCount = graph.entities.length;
    const relationCount = graph.relations.length;
    graph.entities = graph.entities.filter(
      (entity) => !doomed.has(entity.name)
    );
    graph.relations = graph.relations.filter(
      (relation) => !doomed.has(relation.from) && !doomed.has(relation.to)
    );
    save(graph);
    return {
      operation: op,
      deletedEntities: entityCount - graph.entities.length,
      deletedRelations: relationCount - graph.relations.length,
    };
  }
  case 'delete_observations': {
    const requests = requireList(
      deletions,
      'deletions',
      '[{entityName, observations}]'
    ).map((item, index) => ({
      entityName: requireText(
        item && item.entityName,
        'entityName',
        `deletions[${index}]`
      ),
      observations: requireStrings(
        item && item.observations,
        'observations',
        `deletions[${index}]`
      ),
    }));
    let deleted = 0;
    for (const request of requests) {
      const entity = graph.entities.find(
        (candidate) => candidate.name === request.entityName
      );
      if (entity == null) continue;
      const before = entity.observations.length;
      entity.observations = entity.observations.filter(
        (observation) => !request.observations.includes(observation)
      );
      deleted += before - entity.observations.length;
    }
    save(graph);
    return { operation: op, deletedObservations: deleted };
  }
  default: {
    const doomed = requireList(
      relations,
      'relations',
      '[{from, to, relationType}]'
    ).map(toRelation);
    const before = graph.relations.length;
    graph.relations = graph.relations.filter(
      (relation) =>
        !doomed.some((candidate) => sameRelation(candidate, relation))
    );
    save(graph);
    return { operation: op, deletedRelations: before - graph.relations.length };
  }
}
```

</details>

</div>
</div>

</div>

## Thinking { #thinking }

`sequentialThinking` mirrors the MCP sequential-thinking server: a stateless scratchpad for numbered, revisable reasoning steps, useful before the agent calls a tool that changes something.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="sequentialThinking" data-tool-id="sequentialThinking" data-tool-title="sequentialThinking" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Inputs: the thought text, its number, the estimated total, whether another thought follows, and optional revision (`isRevision`, `revisesThought`) and branching (`branchFromThought`, `branchId`) markers. It is stateless and keeps no history; it validates the step and returns it normalized, raising `totalThoughts` to `thoughtNumber` when the estimate was exceeded. Returns: { thought, thoughtNumber, totalThoughts, nextThoughtNeeded, isRevision, revisesThought, branchFromThought, branchId, needsMoreThoughts }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `thought` | `STRING` | ✓ | The current thinking step |
| `thoughtNumber` | `INTEGER` | ✓ | Number of this thought, starting at 1 |
| `totalThoughts` | `INTEGER` | ✓ | Current estimate of how many thoughts are needed (can change) |
| `nextThoughtNeeded` | `BOOLEAN` | ✓ | Whether another thought step follows |
| `isRevision` | `BOOLEAN` |  | Whether this thought revises an earlier one |
| `revisesThought` | `INTEGER` |  | Number of the thought being revised (required when isRevision is true) |
| `branchFromThought` | `INTEGER` |  | Thought number this branch starts from |
| `branchId` | `STRING` |  | Identifier of the branch (required with branchFromThought) |
| `needsMoreThoughts` | `BOOLEAN` |  | Set when the end was reached but more thoughts are needed |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (typeof thought !== 'string' || thought.trim() === '')
  throw new Error('thought must be a non-empty string');
const requirePositive = (value, name) => {
  if (!Number.isInteger(value) || value < 1)
    throw new Error(`${name} must be an integer >= 1`);
  return value;
};
requirePositive(thoughtNumber, 'thoughtNumber');
requirePositive(totalThoughts, 'totalThoughts');
if (typeof nextThoughtNeeded !== 'boolean')
  throw new Error('nextThoughtNeeded must be true or false');

const revision = isRevision === true;
if (revision) {
  requirePositive(
    revisesThought,
    'revisesThought (required when isRevision is true)'
  );
  if (revisesThought >= thoughtNumber)
    throw new Error(
      'revisesThought must point to an earlier thought (less than thoughtNumber)'
    );
} else if (revisesThought != null) {
  throw new Error('revisesThought is only valid when isRevision is true');
}

const branchName = branchId == null ? '' : String(branchId).trim();
if (branchFromThought != null) {
  requirePositive(branchFromThought, 'branchFromThought');
  if (branchFromThought >= thoughtNumber)
    throw new Error(
      'branchFromThought must point to an earlier thought (less than thoughtNumber)'
    );
  if (branchName === '')
    throw new Error('branchId is required when branchFromThought is set');
} else if (branchName !== '') {
  throw new Error('branchId requires branchFromThought');
}

return {
  thought,
  thoughtNumber,
  totalThoughts: Math.max(totalThoughts, thoughtNumber),
  nextThoughtNeeded,
  isRevision: revision,
  revisesThought: revision ? revisesThought : null,
  branchFromThought: branchFromThought == null ? null : branchFromThought,
  branchId: branchName === '' ? null : branchName,
  needsMoreThoughts: needsMoreThoughts === true,
};
```

</details>

</div>
</div>

</div>

## Talking with you { #talking-with-you }

These tools work with you inside the chat. `askUserChoice` shows a dialog with 2-6 options; `requestFileUpload` opens an upload dialog and saves the file into the conversation's workspace; `describeImage` lets the chat model look again at an image you attached earlier. The first two pause the turn and wait for you; `describeImage` does so only when it has to ask which image you mean or needs you to upload one.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="askUserChoice" data-tool-id="askUserChoice" data-tool-title="askUserChoice" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

A timeout, a dismissal or a stopped response returns answered: false with the reason; an answer that arrives after the wait counts as a timeout. Outside the Spring AI Playground chat no dialog is available and the tool returns reason 'unavailable'. Returns: { answered: true, selected: [label], otherText? } or { answered: false, reason: 'timeout' | 'dismissed' | 'cancelled' | 'unavailable' | 'invalid-arguments' | 'interaction-budget', message }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `question` | `STRING` | ✓ | The question shown to the user (max 500 characters). |
| `options` | `ARRAY` | ✓ | JSON array of 2-6 options. Each option is a label string or an object {"label": "...", "description": "..."}. Labels must be unique (max 80 characters); descriptions are optional (max 200 characters). |
| `header` | `STRING` |  | Optional short dialog title (max 60 characters). |
| `multiSelect` | `BOOLEAN` |  | Allow selecting more than one option (default false). |
| `allowOther` | `BOOLEAN` |  | Offer an 'Other' choice with a free-text answer (default false). |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem. The dialog is shown and answered by the host's chat interceptor, not by the tool's JS.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const ALLOWED_OPTION_KEYS = ['label', 'description'];

function textArg(value, field, maxChars, required) {
  if (value == null) {
    if (required) throw new Error(field + ' is required');
    return null;
  }
  if (typeof value !== 'string') throw new Error(field + ' must be a string');
  const trimmed = value.trim();
  if (trimmed === '') {
    if (required) throw new Error(field + ' is required');
    return null;
  }
  if (trimmed.length > maxChars)
    throw new Error(field + ' must be at most ' + maxChars + ' characters');
  return trimmed;
}

function flagArg(value, field) {
  if (value == null) return false;
  if (typeof value !== 'boolean')
    throw new Error(field + ' must be true or false');
  return value;
}

function optionArg(item, position) {
  const field = 'options[' + position + ']';
  if (typeof item === 'string')
    return { label: textArg(item, field, 80, true) };
  if (item == null || typeof item !== 'object') {
    throw new Error(
      field + ' must be a label string or a {label, description} object'
    );
  }
  for (const key of Object.keys(item)) {
    if (!ALLOWED_OPTION_KEYS.includes(key)) {
      throw new Error(
        field + " has unknown key '" + key + "'; allowed: label, description"
      );
    }
  }
  const option = { label: textArg(item.label, field + '.label', 80, true) };
  const description = textArg(
    item.description,
    field + '.description',
    200,
    false
  );
  if (description !== null) option.description = description;
  return option;
}

function optionsArg(value) {
  if (value == null) throw new Error('options is required');
  if (typeof value === 'string') {
    throw new Error(
      'options must be a JSON array of labels or {label, description} objects, not a string'
    );
  }
  const list = [];
  for (const item of value) list.push(item);
  if (list.length < 2 || list.length > 6) {
    throw new Error('options must have 2 to 6 entries, got ' + list.length);
  }
  const seen = new Set();
  return list.map((item, index) => {
    const option = optionArg(item, index + 1);
    const key = option.label.toLowerCase();
    if (seen.has(key))
      throw new Error(
        "option labels must be unique; '" +
          option.label +
          "' appears more than once"
      );
    seen.add(key);
    return option;
  });
}

const request = {
  question: textArg(question, 'question', 500, true),
  header: textArg(header, 'header', 60, false),
  options: optionsArg(options),
  multiSelect: flagArg(multiSelect, 'multiSelect'),
  allowOther: flagArg(allowOther, 'allowOther'),
};

return {
  answered: false,
  reason: 'unavailable',
  message:
    'askUserChoice needs the Spring AI Playground chat to show its dialog. No dialog is available here, ' +
    'so the question "' +
    request.question +
    '" with ' +
    request.options.length +
    ' options was not asked.',
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="requestFileUpload" data-tool-id="requestFileUpload" data-tool-title="requestFileUpload" markdown>
<div class="tcg-name"><span class="tcg-name__text">requestFileUpload</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-file-upload-outline:</div>
<div class="tcg-type">agent · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Asks the user to upload a file (CSV, Excel, image, or any document) and returns its workspace path - the chat opens an upload dialog.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `prompt` · `accept`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

In Agentic Chat this tool is interactive: when the model calls it, the chat opens an **upload dialog** (the same human-in-the-loop seam the tool-approval prompt uses) and pauses. The user picks a file; the browser converts spreadsheets (`.xlsx` / `.xls`) to CSV with SheetJS, the file is saved under the workspace `uploads/` directory, and the tool returns its path (for example `uploads/sales.csv`). The model then reads it with `readTextFile` and, for tabular data, parses it with `parseCsv`. The model should call it whenever it needs data or a document the user has not pasted into the chat. Outside the chat (Tool Studio, an external MCP client) there is no upload UI, so it returns a notice instead of a file.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `prompt` | `STRING` |  | Short message shown to the user explaining which file to upload. |
| `accept` | `STRING` |  | Optional accepted file types as a comma-separated list of extensions or MIME types (for example ".csv,.xlsx" or "image/*"). Leave empty to accept any file. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem. The file is persisted by the host's upload handler, not by the tool's JS.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

````javascript
// Interactive upload. In the chat UI the host intercepts this call, opens an
// upload dialog, saves the chosen file into the conversation workspace, and
// returns its path. Outside the chat there is no upload UI, so nothing is received.
return 'File upload is interactive and only runs inside the Spring AI Playground chat. When called there it asks the user to upload a file, saves it to the conversation workspace (uploads/<name>), and returns that path. No upload interface is available in this context, so no file was received.';
````

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="describeImage" data-tool-id="describeImage" data-tool-title="describeImage" markdown>
<div class="tcg-name"><span class="tcg-name__text">describeImage</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-image-search-outline:</div>
<div class="tcg-type">agent · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Lets the model look at an image the user shared in this conversation: the chat resolves the reference and attaches the image with its metadata so a vision-capable model can see it.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `ref` · `question`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

In Agentic Chat this tool is interactive: when the model calls it, the chat looks up the conversation's stored images (every attached image is saved content-addressed under the conversation's workspace `images/` directory). If `ref` names a stored image it is loaded directly; with no `ref` and exactly one stored image that image is used; with several the chat opens a chooser dialog; with none it opens an upload dialog. The resolved image and its metadata are then attached to the next model call as native multimodal content, so a vision-capable model actually sees the pixels - including images from turns that have already fallen out of the context window ("what was in that photo I sent earlier?"). Outside the chat (Tool Studio, an external MCP client) there is no image UI, so it returns a notice instead.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `ref` | `STRING` |  | Optional identifier of the image to analyze (its hash or file name shown earlier). Leave empty to use the only image or to let the user choose. |
| `question` | `STRING` |  | Optional specific question about the image. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem. The image is loaded and attached by the host's chat interceptor, not by the tool's JS.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

````javascript
// Interactive image analysis. In the chat UI the host intercepts this call,
// resolves the referenced image (asking the user when needed), and attaches it
// with its metadata so a vision model can see it. Outside the chat there is no image UI.
return 'Image analysis is interactive and only runs inside the Spring AI Playground chat. When called there it attaches the referenced image and its metadata for a vision-capable model. No image interface is available in this context.';
````

</details>

</div>
</div>

</div>

## Handing off { #handing-off }

Send work to another service: a second model through the OpenAI Responses API, or a message to a Slack channel.

<div class="tcg-grid" markdown>

<div class="tcg-card t-openai tcg-card--clickable" id="openaiResponseGenerator" data-tool-id="openaiResponseGenerator" data-tool-title="openaiResponseGenerator" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Setup:

 1. Sign in at platform.openai.com and create an API key.
 2. Export it: OPENAI_API_KEY=sk-...

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `prompt` | `STRING` | ✓ | User prompt / question |
| `model` | `STRING` |  | Model id (default 'gpt-5.4-mini') |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.openai.com`; no filesystem. Gated by human-in-the-loop approval, so the effective chip reads `L3 → L2`.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const resp = await fetch('https://api.openai.com/v1/responses', {
  method: 'POST',
  headers: {
    'Content-Type': 'application/json',
    Authorization: 'Bearer ' + openaiApiKey,
  },
  body: JSON.stringify({
    model: model || 'gpt-5.4-mini',
    input: prompt,
  }),
  maxLength: 5_000_000,
});
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };

const data = resp.json();
let content = '';
let reasoning = '';
for (const item of data.output || []) {
  if (item.type === 'message' && item.content) {
    for (const c of item.content) {
      if (c && c.type === 'output_text' && c.text != null) content += c.text;
    }
  }
  if (item.type === 'reasoning' && item.summary) {
    for (const s of item.summary) if (s && s.text != null) reasoning += s.text;
  }
}
return { content, reasoning };
```

</details>

</div>
</div>

<div class="tcg-card t-slack tcg-card--clickable" id="sendSlackMessage" data-tool-id="sendSlackMessage" data-tool-title="sendSlackMessage" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Setup:

 1. Create a Slack app at api.slack.com/apps, enable 'Incoming Webhooks'.
 2. Add a webhook to the target channel and copy the URL.
 3. Export it: SLACK_WEBHOOK_URL=https://hooks.slack.com/services/...

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `text` | `STRING` | ✓ | Message text to post |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `hooks.slack.com`; no filesystem. Gated by human-in-the-loop approval, so the effective chip reads `L3 → L2`.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const resp = await fetch(slackWebhookUrl, {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ text }),
});
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };
return { status: 'ok' };
```

</details>

</div>
</div>

</div>

## Risk and approval { #risk-and-approval }

| Tool | Risk Level | Approval |
|---|---|---|
| `sequentialThinking`, `askUserChoice`, `requestFileUpload`, `describeImage` | **L0** | none (`sequentialThinking` is pure compute; `askUserChoice` and `requestFileUpload` pause the turn and wait for you, `describeImage` only when it needs an image from you) |
| `memoryView` | **L3** (`fileRead`) | none |
| `memoryWrite`, `knowledgeGraphMemory` | **L4** (`fileWrite`) | none: recording notes is their whole job, and the writes stay inside `memories/` |
| `memoryDelete`, `memoryRename` | **L5** (`destructive`) | required, chip reads `L5 → L4` |
| `openaiResponseGenerator`, `sendSlackMessage` | **L3** (allowlisted host) | required, chip reads `L3 → L2`, because they send conversation content outside your machine |

The two memory writers are the only L4 or L5 default tools that run without approval; a test in the build keeps that list from growing.

## Composition patterns { #composition-patterns }

- **Keep a long task on track** - `memoryView('/memories')` at the start, then `memoryWrite(command='create' | 'str_replace' | 'insert', ...)` as facts are learned, so the task survives the chat memory window.
- **Facts as a graph** - `knowledgeGraphMemory(operation='create_entities', ...)` and `add_observations` while reading documents, then `search_nodes` or `open_nodes` to answer questions about people, projects or systems.
- **Ask before guessing** - `askUserChoice(question, options)` when a request is ambiguous, instead of picking one reading silently.
- **Upload, then analyze** - `requestFileUpload(prompt)` for a file the agent does not have, then the [Files & Documents](files.md) tools to read it. Walked through in [Tutorial 13](../../tutorials/13-upload-a-file.md).

## Keys & secrets

| Tool | Env var | Where to get it |
|---|---|---|
| `openaiResponseGenerator` | `OPENAI_API_KEY` | [platform.openai.com/api-keys](https://platform.openai.com/api-keys) |
| `sendSlackMessage` | `SLACK_WEBHOOK_URL` | [api.slack.com/apps](https://api.slack.com/apps) → Incoming Webhooks → Add to Workspace |

Until the variable is set, the tool stays a draft and is not published. The resolved value is masked from `console.log` and the chat's tool-call trace. The memory tools use the working directory (`SPRING_AI_PLAYGROUND_TOOL_STUDIO_FS_BASE_PATH`, see [Files & Documents](files.md#keys-secrets)).

→ [Agent loop architecture](../../agent-loop-architecture.md) - how tool calls, approvals and interactive dialogs run inside a chat turn.

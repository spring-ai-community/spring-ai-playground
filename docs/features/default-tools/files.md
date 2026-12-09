videos: ep3 ep6
title: Files & Documents
description: Default Tools - Files & Documents reference. 44 tools - find, read, search, edit and patch local files, read PDF, Office, HWP and e-mail files, write Excel and Word files, resize images and pack or unpack archives, over readable roots and a writable working directory.

# Default Tools - Files & Documents

The 44 tools on this page let an agent work with the files on your computer the way a coding agent does: look around a folder, read and search files, make exact edits or apply a multi-file patch, and read or write the document formats people actually keep (PDF, Word, Excel, PowerPoint, HWP, OpenDocument, EPUB, RTF, e-mail, images, zip and tar). Every tool here carries the `FILE` category in Tool Studio.

The read, edit and patch tools cover what Claude Code's `Read`, `Write`, `Edit`, `Glob`, `Grep` and `NotebookEdit` tools and Codex's `apply_patch` do, so a local model gets the same file workflow without a shell. See the [mapping table](index.md#coming-from-claude-code-or-codex) for the one-to-one view.

## Where the tools may read and write { #boundaries }

- **Readable roots** - directories the tools may **read** from, recursively. Your home directory is a readable root by default.
- **Working directory** (`spring.ai.playground.tool-studio.fs.base-path`, default `${user.home}/spring-ai-playground/workspace`) - the only **writable** location, and where relative paths resolve. Inside a chat, writes go to a **per-conversation subdirectory** (`<workspace>/<conversationId>/`), created the first time a tool runs and removed when you delete the conversation, unless you choose to keep its workspace files. An external MCP client, which has no conversation, writes to the working directory root.

Call **`listAllowedDirectories`** first: it reports the exact readable roots and the writable directory for the current caller.

Paths go through `java.nio.file`, so the same path syntax works on macOS, Windows and Linux; case sensitivity still follows the underlying file system. Document parsing runs inside the JVM through the host's `safety.doc`, `safety.image` and `safety.archive` helpers; the parsers that would hand a file to an external program (Tesseract, ffmpeg, exiftool, sox) are excluded, so a crafted file can never start a process.

## Risk and approval { #risk-and-approval }

| What the tool does | Capability | Risk Level | Approval |
|---|---|---|---|
| Reads, lists, searches, hashes | `fileRead` | **L3** | none |
| Creates or changes a file: write, append, edit, insert, multi-edit, patch, notebook edit, copy, create directory, write spreadsheet or Word, resize image, extract or create archive | `fileWrite` | **L4** | required, chip reads `L4 → L3` |
| Moves or deletes: `moveFile`, `deleteFile`, `deleteDir` | `fileWrite` + `destructive` | **L5** | required, chip reads `L5 → L4` |

Of these, 27 tools are L3, 14 are L4 and 3 are L5, and all 17 that change something wait for [human-in-the-loop approval](../human-in-the-loop.md). The level before the arrow still drives sandbox permissions and the audit log; the level after it is one step lower to credit the mandatory approval. `applyPatch` refuses delete and move operations, so a patch can never remove a file without a separate, approved `deleteFile` call.

Size limits keep one call bounded: documents and images up to 32 MB (images also 40 megapixels), archives up to 512 MB, and extraction stops above 10,000 entries, 512 MB of output or a 100:1 compression ratio. Scanned pages without a text layer return no text (there is no OCR).

## Look around { #look-around }

Where am I allowed to work, what is in this folder, and where is the file I need.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="listAllowedDirectories" data-tool-id="listAllowedDirectories" data-tool-title="listAllowedDirectories" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Reports which directories the filesystem tools may touch: the readable roots (your home directory, plus the working directory if you moved it elsewhere - anything under them can be read) and the single working directory for this chat (the only writable location, where relative paths resolve). Files the user uploads are saved under the working directory's `uploads/` subfolder, so after calling this you can `listDir` the working directory or its `uploads/` folder to see the files already there, then `readTextFile` one to re-process it. Call this first to learn the absolute paths. Takes no arguments. Uses safety.fs.readRoots() / workspace().

**Parameters**

*(none - takes no arguments)*

**Sandbox** - Sandbox needs **`fileRead`** (L3). Reports the boundaries only; it reads no file contents.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Reports the filesystem boundaries these tools operate within.
 *
 * - readRoots         - absolute roots that may be READ (recursively).
 * - workingDirectory  - the single writable dir; relative paths resolve here.
 *
 * Uses host helpers: safety.fs.readRoots, safety.fs.workspace.
 */

return {
  readRoots: Array.from(safety.fs.readRoots()),
  workingDirectory: safety.fs.workspace(),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="listDir" data-tool-id="listDir" data-tool-title="listDir" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `dir` | `STRING` |  | Directory to list - relative (default '.', under the working directory) or absolute (under a readable root) |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Lists immediate entries (files + directories) of a directory.
 *
 * Returns working-directory entries as relative paths and entries elsewhere under a readable root
 * as absolute paths. No recursion.
 * Use `findFiles` for recursive globbing.
 *
 * Uses host helper: safety.fs.list.
 */

const target = dir == null || dir === '' ? '.' : dir;
return safety.fs.list(target);
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="directoryTree" data-tool-id="directoryTree" data-tool-title="directoryTree" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Hidden entries (names starting with '.') are skipped unless includeHidden is true. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). Returns: { path, maxDepth, entries, truncated, tree: { name, type, children: [{ name, type: 'file'|'directory', size?, truncated?, children? }] } }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `dir` | `STRING` |  | Directory to read. Relative (default '.') resolves under the working directory; an absolute path under a readable root is also allowed. |
| `maxDepth` | `INTEGER` |  | How many directory levels to descend, 1 to 10 (default 3) |
| `includeHidden` | `BOOLEAN` |  | Include entries whose name starts with '.' (default false) |
| `maxEntries` | `INTEGER` |  | Stop after this many entries in total, 1 to 5000 (default 500); the result is then flagged truncated |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const root = dir == null || dir === '' ? '.' : String(dir);
const depthLimit = maxDepth == null ? 3 : maxDepth;
if (!Number.isInteger(depthLimit) || depthLimit < 1 || depthLimit > 10)
  throw new Error('maxDepth must be an integer from 1 to 10');
const entryLimit = maxEntries == null ? 500 : maxEntries;
if (!Number.isInteger(entryLimit) || entryLimit < 1 || entryLimit > 5000)
  throw new Error('maxEntries must be an integer from 1 to 5000');
const showHidden = includeHidden === true;

if (safety.fs.list(root).length === 0 && !safety.fs.exists(root))
  throw new Error(`directory not found: ${root}`);

const leafName = (path) =>
  path
    .replace(/[\\/]+$/, '')
    .split(/[\\/]/)
    .pop();
let entryCount = 0;
let truncated = false;

const statOrNull = (path) => {
  try {
    return safety.fs.stat(path);
  } catch {
    return null;
  }
};
const isDirectory = (child) => child.stat != null && child.stat.directory;

const buildChildren = (path, depth) => {
  const listed = safety.fs
    .list(path)
    .filter((child) => showHidden || !leafName(child).startsWith('.'))
    .map((child) => ({
      path: child,
      name: leafName(child),
      stat: statOrNull(child),
    }))
    .sort((left, right) =>
      isDirectory(left) === isDirectory(right)
        ? left.name < right.name
          ? -1
          : left.name > right.name
            ? 1
            : 0
        : isDirectory(left)
          ? -1
          : 1
    );
  const children = [];
  for (const child of listed) {
    if (entryCount >= entryLimit) {
      truncated = true;
      break;
    }
    entryCount++;
    if (child.stat == null) {
      children.push({ name: child.name, type: 'unreadable' });
    } else if (!child.stat.directory) {
      children.push({ name: child.name, type: 'file', size: child.stat.size });
    } else if (depth >= depthLimit) {
      children.push({ name: child.name, type: 'directory', truncated: true });
    } else {
      children.push({
        name: child.name,
        type: 'directory',
        children: buildChildren(child.path, depth + 1),
      });
    }
  }
  return children;
};

const tree = {
  name: root,
  type: 'directory',
  children: buildChildren(root, 1),
};
return {
  path: root,
  maxDepth: depthLimit,
  entries: entryCount,
  truncated,
  tree,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="listDirWithSizes" data-tool-id="listDirWithSizes" data-tool-title="listDirWithSizes" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Directory sizes are reported as 0. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). Returns: { path, sortBy, entries: [{ name, type: 'file'|'directory', size, modified }], totalFiles, totalDirectories, totalSize }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `dir` | `STRING` |  | Directory to read. Relative (default '.') resolves under the working directory; an absolute path under a readable root is also allowed. |
| `sortBy` | `STRING` |  | 'name' (default), 'size' or 'mtime' |
| `reverse` | `BOOLEAN` |  | Reverse the sort order (default false) |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const target = dir == null || dir === '' ? '.' : String(dir);
const order = sortBy == null || sortBy === '' ? 'name' : String(sortBy);
if (!['name', 'size', 'mtime'].includes(order))
  throw new Error(`sortBy must be 'name', 'size' or 'mtime' (got '${order}')`);
const listed = safety.fs.list(target);
if (listed.length === 0 && !safety.fs.exists(target))
  throw new Error(`directory not found: ${target}`);

const leafName = (path) =>
  path
    .replace(/[\\/]+$/, '')
    .split(/[\\/]/)
    .pop();
const statOrNull = (path) => {
  try {
    return safety.fs.stat(path);
  } catch {
    return null;
  }
};
const entries = listed.map((path) => {
  const stat = statOrNull(path);
  if (stat == null)
    return {
      name: leafName(path),
      type: 'unreadable',
      size: 0,
      modified: null,
      mtime: 0,
    };
  return {
    name: leafName(path),
    type: stat.directory ? 'directory' : 'file',
    size: stat.directory ? 0 : stat.size,
    modified: new Date(stat.mtime).toISOString(),
    mtime: stat.mtime,
  };
});

const byName = (left, right) =>
  left.name < right.name ? -1 : left.name > right.name ? 1 : 0;
const comparators = {
  name: byName,
  size: (left, right) => right.size - left.size || byName(left, right),
  mtime: (left, right) => right.mtime - left.mtime || byName(left, right),
};
entries.sort(comparators[order]);
if (reverse === true) entries.reverse();

const files = entries.filter((entry) => entry.type === 'file');
return {
  path: target,
  sortBy: order,
  entries: entries.map(({ mtime, ...entry }) => entry),
  totalFiles: files.length,
  totalDirectories: entries.filter((entry) => entry.type === 'directory')
    .length,
  totalSize: files.reduce((sum, entry) => sum + entry.size, 0),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="statFile" data-tool-id="statFile" data-tool-title="statFile" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | Path to read - relative (under the working directory) or absolute (under a readable root) |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Returns { size, mtime, directory } for a path inside the FS base.
 *
 * - size       - file size in bytes (0 for directories).
 * - mtime      - last modification time in epoch milliseconds.
 * - directory  - true if the path is a directory.
 *
 * Uses host helper: safety.fs.stat.
 */

if (path == null || path === '') throw new Error('path required');
return safety.fs.stat(path);
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="findFiles" data-tool-id="findFiles" data-tool-title="findFiles" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `dir` | `STRING` |  | Directory to search from. Relative (default '.') resolves under the working directory; an absolute path under a readable root is also allowed. |
| `glob` | `STRING` |  | Glob pattern (default '\*'). Without '/' it matches file names; with '/' it matches the path relative to dir and \*\* spans directories, e.g. src/\*\*/\*.java |
| `maxDepth` | `INTEGER` |  | Max recursion depth (0 = unlimited) |
| `type` | `STRING` |  | 'file' \| 'dir' \| omit for both |
| `sortBy` | `STRING` |  | 'none' (default, walk order), 'name' or 'mtime' (newest first) |
| `maxResults` | `INTEGER` |  | Maximum number of paths returned (0 = no cap) |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const target = dir == null || dir === '' ? '.' : String(dir);
const pattern = glob == null || glob === '' ? '*' : String(glob);
const order =
  typeof sortBy === 'undefined' || sortBy == null || sortBy === ''
    ? 'none'
    : String(sortBy);
if (!['none', 'name', 'mtime'].includes(order))
  throw new Error(`sortBy must be 'none', 'name' or 'mtime' (got '${order}')`);
const cap =
  typeof maxResults === 'undefined' || maxResults == null ? 0 : maxResults;
if (!Number.isInteger(cap) || cap < 0)
  throw new Error('maxResults must be a non-negative integer (0 = no cap)');
const options = {
  maxDepth: Number.isInteger(maxDepth) ? maxDepth : 0,
  type: type === 'file' || type === 'dir' ? type : null,
};

const globToRegExp = (source) => {
  let regex = '';
  let braceDepth = 0;
  for (let index = 0; index < source.length; index++) {
    const char = source[index];
    if (char === '*' && source[index + 1] === '*') {
      const slashFollows = source[index + 2] === '/';
      regex += slashFollows ? '(?:.*/)?' : '.*';
      index += slashFollows ? 2 : 1;
    } else if (char === '*') regex += '[^/]*';
    else if (char === '?') regex += '[^/]';
    else if (char === '{') {
      braceDepth++;
      regex += '(?:';
    } else if (char === '}' && braceDepth > 0) {
      braceDepth--;
      regex += ')';
    } else if (char === ',' && braceDepth > 0) regex += '|';
    else if (char === '[') {
      const close = source.indexOf(']', index + 1);
      if (close < 0) throw new Error(`unclosed [ in glob: ${source}`);
      regex += `[${source
        .slice(index + 1, close)
        .replace(/^!/, '^')
        .replace(/\\/g, '\\\\')}]`;
      index = close;
    } else regex += char.replace(/[.+^$(){}|\\\]]/g, '\\$&');
  }
  if (braceDepth !== 0) throw new Error(`unclosed { in glob: ${source}`);
  return new RegExp(`^${regex}$`);
};

let found;
if (!pattern.includes('/')) {
  found = safety.fs.find(target, pattern, options);
} else {
  const workspace = safety.fs.workspace().replace(/\\/g, '/');
  const absolute = (path) => {
    const value = String(path).replace(/\\/g, '/');
    return /^([A-Za-z]:)?\//.test(value) ? value : `${workspace}/${value}`;
  };
  const normalize = (path) =>
    path
      .split('/')
      .reduce((segments, segment) => {
        if (segment === '..') segments.pop();
        else if (segment !== '.' && segment !== '') segments.push(segment);
        return segments;
      }, [])
      .join('/');
  const base = normalize(absolute(target));
  const matcher = globToRegExp(pattern.replace(/^\.\//, ''));
  found = safety.fs
    .find(target, '*', options)
    .filter((path) =>
      matcher.test(normalize(absolute(path)).slice(base.length + 1))
    );
}

if (order === 'name') {
  found = [...found].sort();
} else if (order === 'mtime') {
  found = found
    .map((path) => ({ path, mtime: safety.fs.stat(path).mtime }))
    .sort(
      (left, right) =>
        right.mtime - left.mtime || (left.path < right.path ? -1 : 1)
    )
    .map((entry) => entry.path);
}
return cap > 0 ? found.slice(0, cap) : found;
```

</details>

</div>
</div>

</div>

## Read and search { #read-and-search }

Read one file or several, a line range of a large file, every match of a pattern across a tree, or the outline of a Markdown file.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="readTextFile" data-tool-id="readTextFile" data-tool-title="readTextFile" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

A relative path resolves under the working directory; an absolute path is allowed anywhere under a readable root (the user's home directory by default). Call `listAllowedDirectories` first to learn the working directory and readable roots. Uses safety.fs.readText().

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | The file to read, INCLUDING its extension, e.g. `README.md`, `package.json`, or an absolute path like `/Users/you/Documents/report.md`. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). |
| `encoding` | `STRING` |  | Character encoding of the file: utf-8 (default), auto (detect), CP949, MS949, EUC-KR, ISO-8859-1, Shift\_JIS or any Java charset name. Undecodable bytes become U+FFFD except in the default strict UTF-8 mode. |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Reads a text file (UTF-8 unless `encoding` is given).
 *
 * A relative path resolves under the working directory; an absolute path must sit under a
 * readable root (call listAllowedDirectories). Anything else is rejected by safety.fs.
 *
 * Uses host helper: safety.fs.readText.
 */

if (path == null || path === '') throw new Error('path required');
const charset = typeof encoding === 'undefined' ? null : encoding;
if (charset == null || charset === '') return safety.fs.readText(path);
if (typeof charset !== 'string')
  throw new Error('encoding must be a string such as utf-8, auto or CP949');
return safety.fs.readText(path, charset);
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="readMultipleFiles" data-tool-id="readMultipleFiles" data-tool-title="readMultipleFiles" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). At most 50 paths per call; content longer than maxCharsPerFile is cut and flagged. Returns: { files: [{ path, ok, content, truncated?, totalChars?, error? }], succeeded, failed }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `paths` | `ARRAY` | ✓ | Array of file paths to read, e.g. ["README.md", "docs/guide.md"]. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). |
| `maxCharsPerFile` | `INTEGER` |  | Maximum characters returned per file (default 100000) |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const MAX_FILES = 50;
const requested = Array.isArray(paths) ? paths.map(String) : [];
if (requested.length === 0)
  throw new Error('paths must be a non-empty array of file paths');
if (requested.length > MAX_FILES)
  throw new Error(
    `at most ${MAX_FILES} paths per call (got ${requested.length})`
  );
const charLimit =
  Number.isInteger(maxCharsPerFile) && maxCharsPerFile > 0
    ? maxCharsPerFile
    : 100000;

const readOne = (path) => {
  try {
    if (path.trim() === '') throw new Error('empty path');
    const content = safety.fs.readText(path);
    if (content.length > charLimit) {
      return {
        path,
        ok: true,
        content: content.slice(0, charLimit),
        truncated: true,
        totalChars: content.length,
      };
    }
    return { path, ok: true, content };
  } catch (e) {
    return { path, ok: false, error: String(e && e.message ? e.message : e) };
  }
};

const files = requested.map(readOne);
const succeeded = files.filter((file) => file.ok).length;
return { files, succeeded, failed: files.length - succeeded };
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="sliceFile" data-tool-id="sliceFile" data-tool-title="sliceFile" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | Path to the file - relative (under the working directory) or absolute (under a readable root) |
| `start` | `INTEGER` |  | First line index (0-based inclusive; negatives from end) |
| `end` | `INTEGER` |  | End line index (0-based exclusive; negatives from end) |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Returns lines [start, end) from a UTF-8 text file (Python-slice semantics).
 *
 * - `start` is 0-based and inclusive.
 * - `end`   is 0-based and exclusive.
 * - Negative values count from the end: -1 == size - 1.
 * - Missing `start` / `end` defaults to the file's full range.
 *
 * Uses host helper: safety.fs.slice.
 */

if (path == null || path === '') throw new Error('path required');
return safety.fs.slice(path, start, end);

```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="lineCount" data-tool-id="lineCount" data-tool-title="lineCount" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | Path to the file - relative (under the working directory) or absolute (under a readable root) |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Counts lines in a UTF-8 text file inside the FS base.
 *
 * Uses host helper: safety.fs.lineCount.
 */

if (path == null || path === '') throw new Error('path required');
return safety.fs.lineCount(path);

```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="grepFile" data-tool-id="grepFile" data-tool-title="grepFile" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `pattern` | `STRING` | ✓ | Regex pattern (Java syntax) |
| `path` | `STRING` | ✓ | Path to the file - relative (under the working directory) or absolute (under a readable root) |
| `caseInsensitive` | `BOOLEAN` |  | Match case-insensitively |
| `numbered` | `BOOLEAN` |  | Prefix each result with 'N:' (1-based line number) |
| `limit` | `INTEGER` |  | Max matches to return (0 = default cap of 10000) |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Greps a file's lines against a regex and returns the hits.
 *
 * Result is an array of matching lines. With `numbered=true` each entry
 * is prefixed by its 1-based line number, e.g. "42: TODO fix this".
 *
 * Uses host helper: safety.fs.grep.
 */

if (pattern == null || pattern === '') throw new Error('pattern required');
if (path == null || path === '') throw new Error('path required');
return safety.fs.grep(pattern, path, {
  caseInsensitive: !!caseInsensitive,
  numbered: !!numbered,
  limit: Number.isInteger(limit) ? limit : 0,
});
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="searchInFiles" data-tool-id="searchInFiles" data-tool-title="searchInFiles" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Answers "which files mention X" or "where is Y used" in one call. Binary / non-UTF-8 files are skipped, and `limit` caps the total number of hits. A relative `dir` resolves under the working directory; an absolute `dir` must sit under a readable root. Uses safety.fs.searchInFiles().

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `pattern` | `STRING` | ✓ | Regex pattern (Java syntax) matched against each line's content |
| `dir` | `STRING` |  | Directory to search from. Relative (default '.') resolves under the working directory; an absolute path under a readable root is also allowed. |
| `glob` | `STRING` |  | Filename glob to limit which files are scanned (default '\*'). Supports `*` and `?`. |
| `caseInsensitive` | `BOOLEAN` |  | Match case-insensitively |
| `maxDepth` | `INTEGER` |  | Max recursion depth (0 = unlimited) |
| `limit` | `INTEGER` |  | Maximum entries returned: hits in 'lines' mode, files in 'files' and 'count' mode (0 = default cap of 1000) |
| `outputMode` | `STRING` |  | 'lines' (default), 'files' or 'count' |
| `contextBefore` | `INTEGER` |  | Lines of context before each hit in 'lines' mode, 0 to 20 (default 0) |
| `contextAfter` | `INTEGER` |  | Lines of context after each hit in 'lines' mode, 0 to 20 (default 0) |

**Sandbox** - Sandbox needs **`fileRead`** (L3). Read-only, no approval required. A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (pattern == null || pattern === '') throw new Error('pattern required');
const target = dir == null || dir === '' ? '.' : dir;
const fileGlob = glob == null || glob === '' ? '*' : glob;
const mode =
  typeof outputMode === 'undefined' || outputMode == null || outputMode === ''
    ? 'lines'
    : String(outputMode);
if (!['lines', 'files', 'count'].includes(mode))
  throw new Error(
    `outputMode must be 'lines', 'files' or 'count' (got '${mode}')`
  );
const contextSize = (value, name) => {
  if (value == null) return 0;
  if (!Number.isInteger(value) || value < 0 || value > 20)
    throw new Error(`${name} must be an integer from 0 to 20`);
  return value;
};
const linesBefore = contextSize(
  typeof contextBefore === 'undefined' ? null : contextBefore,
  'contextBefore'
);
const linesAfter = contextSize(
  typeof contextAfter === 'undefined' ? null : contextAfter,
  'contextAfter'
);
const cap = Number.isInteger(limit) && limit > 0 ? limit : 0;
const options = {
  caseInsensitive: !!caseInsensitive,
  maxDepth: Number.isInteger(maxDepth) ? maxDepth : 0,
};

if (mode === 'lines') {
  const hits = safety.fs.searchInFiles(target, fileGlob, pattern, {
    ...options,
    limit: cap,
  });
  if (linesBefore === 0 && linesAfter === 0) return hits;
  const cache = new Map();
  const linesOf = (file) => {
    if (!cache.has(file)) {
      const lines = safety.fs.readText(file).split(/\r\n|\r|\n/);
      if (lines.length > 0 && lines[lines.length - 1] === '') lines.pop();
      cache.set(file, lines);
    }
    return cache.get(file);
  };
  return hits.map((hit) => {
    const lines = linesOf(hit.file);
    return {
      file: hit.file,
      line: hit.line,
      text: hit.text,
      before: lines.slice(
        Math.max(0, hit.line - 1 - linesBefore),
        hit.line - 1
      ),
      after: lines.slice(hit.line, hit.line + linesAfter),
    };
  });
}

const SCAN_CAP = 20000;
const counts = new Map();
for (const hit of safety.fs.searchInFiles(target, fileGlob, pattern, {
  ...options,
  limit: SCAN_CAP,
})) {
  counts.set(hit.file, (counts.get(hit.file) || 0) + 1);
}
const files = [...counts.keys()].slice(0, cap > 0 ? cap : 1000);
return mode === 'files'
  ? files
  : files.map((file) => ({ file, count: counts.get(file) }));
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="outlineMarkdownFile" data-tool-id="outlineMarkdownFile" data-tool-title="outlineMarkdownFile" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

ATX (#) and setext (=== / ---) headings are recognized; fenced code blocks and YAML front matter are skipped. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). Returns: { path, totalLines, headingCount, tree: [{ level, text, line, endLine, children: [...] }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | Markdown file to outline. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). |
| `maxLevel` | `INTEGER` |  | Deepest heading level to include, 1 to 6 (default 6) |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (path == null || path === '') throw new Error('path required');
const levelLimit = maxLevel == null ? 6 : maxLevel;
if (!Number.isInteger(levelLimit) || levelLimit < 1 || levelLimit > 6)
  throw new Error('maxLevel must be an integer from 1 to 6');

const lines = safety.fs.readText(path).split(/\r\n|\r|\n/);
if (lines.length > 0 && lines[lines.length - 1] === '') lines.pop();

const headings = [];
let fence = null;
let start = 0;
if (lines[0] === '---') {
  const close = lines.indexOf('---', 1);
  if (close > 0) start = close + 1;
}
for (let index = start; index < lines.length; index++) {
  const line = lines[index];
  const fenceMatch = line.match(/^ {0,3}(`{3,}|~{3,})/);
  if (fenceMatch) {
    if (fence == null) fence = fenceMatch[1][0];
    else if (fenceMatch[1][0] === fence) fence = null;
    continue;
  }
  if (fence != null) continue;
  const atx = line.match(/^ {0,3}(#{1,6})(?:[ \t]+(.*?))?(?:[ \t]+#+)?[ \t]*$/);
  if (atx) {
    headings.push({
      level: atx[1].length,
      text: (atx[2] || '').trim(),
      line: index + 1,
    });
    continue;
  }
  const previous = index > start ? lines[index - 1] : '';
  const setext = line.match(/^ {0,3}(=+|-+)[ \t]*$/);
  const previousIsHeading =
    headings.length > 0 && headings[headings.length - 1].line === index;
  if (
    setext &&
    previous.trim() !== '' &&
    !previousIsHeading &&
    !/^ {0,3}([-*+]|\d+[.)])[ \t]/.test(previous)
  ) {
    headings.push({
      level: setext[1][0] === '=' ? 1 : 2,
      text: previous.trim(),
      line: index,
    });
  }
}

const totalLines = lines.length;
headings.forEach((heading, index) => {
  const next = headings
    .slice(index + 1)
    .find((candidate) => candidate.level <= heading.level);
  heading.endLine = next ? next.line - 1 : totalLines;
});

const tree = [];
const stack = [];
for (const heading of headings.filter(
  (candidate) => candidate.level <= levelLimit
)) {
  const node = { ...heading, children: [] };
  while (stack.length > 0 && stack[stack.length - 1].level >= node.level)
    stack.pop();
  (stack.length > 0 ? stack[stack.length - 1].children : tree).push(node);
  stack.push(node);
}
return {
  path,
  totalLines,
  headingCount: headings.filter((candidate) => candidate.level <= levelLimit)
    .length,
  tree,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="diffFiles" data-tool-id="diffFiles" data-tool-title="diffFiles" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

In 'card' mode it returns the same side-by-side diff card block as renderDiff, labeled with the two paths. Files that differ in more than 300 lines are rejected in 'lines' mode. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). Returns: lines mode { left, right, identical, added, removed, diff: [{ op, line, leftLine?, rightLine? }] }; card mode a text block containing the diff card.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `left` | `STRING` | ✓ | First (original) file. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). |
| `right` | `STRING` | ✓ | Second (changed) file. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). |
| `mode` | `STRING` |  | 'lines' (default) for the structured diff or 'card' for a diff card in the chat |
| `changesOnly` | `BOOLEAN` |  | In 'lines' mode, return only added and removed lines (default false) |
| `title` | `STRING` |  | Optional title shown on the diff card ('card' mode only) |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

````javascript
if (left == null || left === '') throw new Error('left path required');
if (right == null || right === '') throw new Error('right path required');
const outputMode = mode == null || mode === '' ? 'lines' : String(mode);
if (outputMode !== 'lines' && outputMode !== 'card')
  throw new Error(`mode must be 'lines' or 'card' (got '${outputMode}')`);

const leftText = safety.fs.readText(left);
const rightText = safety.fs.readText(right);

if (outputMode === 'card') {
  const action = {
    type: 'diff',
    left: leftText,
    right: rightText,
    leftLabel: String(left),
    rightLabel: String(right),
  };
  const heading = title == null ? '' : String(title).trim();
  if (heading !== '') action.title = heading;
  return (
    'Diff shown below.\n\n```saip-action\n' + JSON.stringify(action) + '\n```'
  );
}

const toLines = (text) => {
  const lines = text.split(/\r?\n/);
  if (lines.length > 0 && lines[lines.length - 1] === '') lines.pop();
  return lines;
};
const before = toLines(leftText);
const after = toLines(rightText);
const MAX_EDITS = 300;

const myers = (source, target) => {
  const sourceLength = source.length;
  const targetLength = target.length;
  const offset = sourceLength + targetLength + 1;
  const frontier = new Int32Array(2 * offset + 1);
  const trace = [];
  for (
    let editDistance = 0;
    editDistance <= sourceLength + targetLength;
    editDistance++
  ) {
    if (editDistance > MAX_EDITS)
      throw new Error(
        `the files differ in more than ${MAX_EDITS} lines; compare smaller files or ranges`
      );
    trace.push(
      frontier.slice(offset - editDistance, offset + editDistance + 1)
    );
    for (
      let diagonal = -editDistance;
      diagonal <= editDistance;
      diagonal += 2
    ) {
      const fromBelow =
        diagonal === -editDistance ||
        (diagonal !== editDistance &&
          frontier[offset + diagonal - 1] < frontier[offset + diagonal + 1]);
      let sourceIndex = fromBelow
        ? frontier[offset + diagonal + 1]
        : frontier[offset + diagonal - 1] + 1;
      let targetIndex = sourceIndex - diagonal;
      while (
        sourceIndex < sourceLength &&
        targetIndex < targetLength &&
        source[sourceIndex] === target[targetIndex]
      ) {
        sourceIndex++;
        targetIndex++;
      }
      frontier[offset + diagonal] = sourceIndex;
      if (sourceIndex >= sourceLength && targetIndex >= targetLength)
        return backtrack(trace, sourceLength, targetLength);
    }
  }
  return backtrack(trace, sourceLength, targetLength);
};

const backtrack = (trace, sourceLength, targetLength) => {
  const edits = [];
  let sourceIndex = sourceLength;
  let targetIndex = targetLength;
  for (let editDistance = trace.length - 1; editDistance > 0; editDistance--) {
    const snapshot = trace[editDistance];
    const frontierAt = (candidateDiagonal) =>
      snapshot[candidateDiagonal + editDistance];
    const diagonal = sourceIndex - targetIndex;
    const fromBelow =
      diagonal === -editDistance ||
      (diagonal !== editDistance &&
        frontierAt(diagonal - 1) < frontierAt(diagonal + 1));
    const previousDiagonal = fromBelow ? diagonal + 1 : diagonal - 1;
    const previousSourceIndex = frontierAt(previousDiagonal);
    const previousTargetIndex = previousSourceIndex - previousDiagonal;
    while (
      sourceIndex > previousSourceIndex &&
      targetIndex > previousTargetIndex
    ) {
      edits.push(['=', sourceIndex - 1, targetIndex - 1]);
      sourceIndex--;
      targetIndex--;
    }
    edits.push(
      sourceIndex === previousSourceIndex
        ? ['+', sourceIndex, targetIndex - 1]
        : ['-', sourceIndex - 1, targetIndex]
    );
    sourceIndex = previousSourceIndex;
    targetIndex = previousTargetIndex;
  }
  while (sourceIndex > 0 && targetIndex > 0) {
    edits.push(['=', sourceIndex - 1, targetIndex - 1]);
    sourceIndex--;
    targetIndex--;
  }
  return edits.reverse();
};

let prefix = 0;
while (
  prefix < before.length &&
  prefix < after.length &&
  before[prefix] === after[prefix]
)
  prefix++;
let suffix = 0;
while (
  suffix < before.length - prefix &&
  suffix < after.length - prefix &&
  before[before.length - 1 - suffix] === after[after.length - 1 - suffix]
)
  suffix++;

const middle = myers(
  before.slice(prefix, before.length - suffix),
  after.slice(prefix, after.length - suffix)
);
const entries = [];
for (let index = 0; index < prefix; index++)
  entries.push({
    op: '=',
    line: before[index],
    leftLine: index + 1,
    rightLine: index + 1,
  });
for (const [op, leftIndex, rightIndex] of middle) {
  if (op === '=')
    entries.push({
      op,
      line: before[prefix + leftIndex],
      leftLine: prefix + leftIndex + 1,
      rightLine: prefix + rightIndex + 1,
    });
  else if (op === '-')
    entries.push({
      op,
      line: before[prefix + leftIndex],
      leftLine: prefix + leftIndex + 1,
    });
  else
    entries.push({
      op,
      line: after[prefix + rightIndex],
      rightLine: prefix + rightIndex + 1,
    });
}
for (let index = suffix; index > 0; index--) {
  entries.push({
    op: '=',
    line: before[before.length - index],
    leftLine: before.length - index + 1,
    rightLine: after.length - index + 1,
  });
}

const added = entries.filter((entry) => entry.op === '+').length;
const removed = entries.filter((entry) => entry.op === '-').length;
return {
  left: String(left),
  right: String(right),
  identical: added === 0 && removed === 0,
  added,
  removed,
  diff:
    changesOnly === true
      ? entries.filter((entry) => entry.op !== '=')
      : entries,
};
````

</details>

</div>
</div>

</div>

## Structured files { #structured-files }

Sort, cut and profile CSV-style files, query JSON files, and read Jupyter notebooks cell by cell.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="sortFile" data-tool-id="sortFile" data-tool-title="sortFile" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | Path to the file - relative (under the working directory) or absolute (under a readable root) |
| `reverse` | `BOOLEAN` |  | Sort descending |
| `numeric` | `BOOLEAN` |  | Sort lines numerically |
| `caseInsensitive` | `BOOLEAN` |  | Ignore case when comparing |
| `unique` | `BOOLEAN` |  | Drop duplicate lines |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Sorts a file's lines and returns them as an array.
 *
 * Options:
 *   reverse           - descending order
 *   numeric           - numeric comparison (otherwise lexical)
 *   caseInsensitive   - compare lowercased
 *   unique            - drop duplicates
 *
 * Uses host helper: safety.fs.sort.
 */

if (path == null || path === '') throw new Error('path required');
return safety.fs.sort(path, {
  reverse: !!reverse,
  numeric: !!numeric,
  caseInsensitive: !!caseInsensitive,
  unique: !!unique,
});

```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="cutFileFields" data-tool-id="cutFileFields" data-tool-title="cutFileFields" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | Path to the file - relative (under the working directory) or absolute (under a readable root) |
| `fields` | `ARRAY` | ✓ | Array of 1-based field indices to keep, e.g. [1, 3] |
| `delimiter` | `STRING` |  | Field delimiter character or regex (default '\t' tab) |
| `regex` | `BOOLEAN` |  | Treat `delimiter` as a regex pattern instead of literal |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Extracts selected fields from each line of a delimited file.
 *
 * - `fields`     - 1-based field indices to keep (array). [1, 3] picks columns 1 and 3.
 * - `delimiter`  - single character (literal) OR a regex pattern when `regex=true`.
 *                  Defaults to tab (\t).
 *
 * Uses host helper: safety.fs.cut. Each returned row is a delimiter-joined string.
 */

if (path == null || path === '') throw new Error('path required');
if (fields == null) throw new Error('fields required');
const fieldArr = [];
for (const f of fields) fieldArr.push(Number(f));

return safety.fs.cut(path, {
  fields: fieldArr,
  delimiter:
    typeof delimiter === 'string' && delimiter.length > 0 ? delimiter : null,
  regex: !!regex,
});
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="profileCsvFile" data-tool-id="profileCsvFile" data-tool-title="profileCsvFile" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

At most maxRows data rows are profiled (default 2000, up to 20000); rowCount still reports every row. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). Returns: { path, rowCount, rowsProfiled, columnCount, raggedRows, columns: [{ name, type, emptyCount, nullCount, distinctCount, min?, max? }], sampleRows: [{ column: value }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | CSV file to profile. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). |
| `delimiter` | `STRING` |  | Single-character field delimiter, or `tab` for a tab (default ','; a file whose first line has tabs and no commas is read as tab-separated) |
| `hasHeader` | `BOOLEAN` |  | Treat the first row as column names (default true); otherwise columns are named column1, column2, ... |
| `sampleRows` | `INTEGER` |  | Number of sample rows to return, 0 to 50 (default 5) |
| `maxRows` | `INTEGER` |  | Maximum data rows to profile, 1 to 20000 (default 2000) |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (path == null || path === '') throw new Error('path required');
const text = safety.fs.readText(path);
const firstLine = text.split(/\r?\n/, 1)[0];
const named = delimiter === 'tab' || delimiter === '\\t' ? '\t' : delimiter;
const separator =
  named == null || named === ''
    ? firstLine.includes('\t') && !firstLine.includes(',')
      ? '\t'
      : ','
    : String(named);
if (separator.length !== 1)
  throw new Error('delimiter must be a single character');
const sampleCount = sampleRows == null ? 5 : sampleRows;
if (!Number.isInteger(sampleCount) || sampleCount < 0 || sampleCount > 50)
  throw new Error('sampleRows must be an integer from 0 to 50');
const rowLimit = maxRows == null ? 2000 : maxRows;
if (!Number.isInteger(rowLimit) || rowLimit < 1 || rowLimit > 20000)
  throw new Error('maxRows must be an integer from 1 to 20000');

const rows = safety.parser.csv(text, { header: false, delimiter: separator });
if (rows.length === 0) throw new Error(`no rows in ${path}`);
const header =
  hasHeader === false
    ? rows[0].map((value, index) => `column${index + 1}`)
    : rows[0].map((value, index) =>
        String(value).trim() === ''
          ? `column${index + 1}`
          : String(value).trim()
      );
const dataRows = hasHeader === false ? rows : rows.slice(1);
const profiled = dataRows.slice(0, rowLimit);

const NULL_TOKENS = new Set(['null', 'na', 'n/a', 'nan', 'none']);
const INTEGER = /^[-+]?\d+$/;
const NUMBER = /^[-+]?(\d+\.?\d*|\.\d+)([eE][-+]?\d+)?$/;
const BOOLEAN = /^(true|false)$/i;
const DATE =
  /^\d{4}-\d{2}-\d{2}([T ]\d{2}:\d{2}(:\d{2}(\.\d+)?)?(Z|[+-]\d{2}:?\d{2})?)?$/;

const profileColumn = (name, index) => {
  let emptyCount = 0;
  let nullCount = 0;
  const values = [];
  for (const row of profiled) {
    const value = index < row.length ? String(row[index]).trim() : '';
    if (value === '') emptyCount++;
    else if (NULL_TOKENS.has(value.toLowerCase())) nullCount++;
    else values.push(value);
  }
  const column = {
    name,
    type: 'empty',
    emptyCount,
    nullCount,
    distinctCount: new Set(values).size,
  };
  if (values.length === 0) return column;
  if (values.every((value) => INTEGER.test(value))) column.type = 'integer';
  else if (values.every((value) => NUMBER.test(value))) column.type = 'number';
  else if (values.every((value) => BOOLEAN.test(value)))
    column.type = 'boolean';
  else if (values.every((value) => DATE.test(value))) column.type = 'date';
  else column.type = 'string';
  if (column.type === 'integer' || column.type === 'number') {
    const numbers = values.map(Number);
    column.min = Math.min(...numbers);
    column.max = Math.max(...numbers);
  } else if (column.type === 'date') {
    const sorted = [...values].sort();
    column.min = sorted[0];
    column.max = sorted[sorted.length - 1];
  }
  return column;
};

const toRecord = (row) =>
  Object.fromEntries(
    header.map((name, index) => [name, index < row.length ? row[index] : null])
  );
return {
  path,
  rowCount: dataRows.length,
  rowsProfiled: profiled.length,
  columnCount: header.length,
  raggedRows: profiled.filter((row) => row.length !== header.length).length,
  columns: header.map(profileColumn),
  sampleRows: profiled.slice(0, sampleCount).map(toRecord),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="queryJsonFile" data-tool-id="queryJsonFile" data-tool-title="queryJsonFile" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

The query is either a JSON Pointer (RFC 6901, e.g. /items/0/name) or a dotted path (e.g. items[0].name, project.owners[1], $.a['key.with.dots']); an empty query returns the whole document. A path that does not exist returns found: false with the first missing segment. Values whose JSON exceeds maxChars come back as a preview with keys or length instead. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). Returns: { path, query, style, found, type?, value?, truncated?, totalChars?, keys?, length?, preview?, missingSegment?, resolvedSegments?, parentType? }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | JSON file to read. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). |
| `query` | `STRING` |  | JSON Pointer (starts with '/') or dotted path such as items[0].name; empty for the whole document |
| `maxChars` | `INTEGER` |  | Maximum serialized characters returned as value (default 20000, minimum 100) |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (path == null || path === '') throw new Error('path required');
const expression = query == null ? '' : String(query).trim();
const charLimit = maxChars == null ? 20000 : maxChars;
if (!Number.isInteger(charLimit) || charLimit < 100)
  throw new Error('maxChars must be an integer of at least 100');

let document;
try {
  document = JSON.parse(safety.fs.readText(path));
} catch (e) {
  throw new Error(`not readable as JSON: ${path} (${e.message})`);
}

const pointerSegments = (pointer) =>
  pointer
    .slice(1)
    .split('/')
    .map((segment) => segment.replace(/~1/g, '/').replace(/~0/g, '~'));

const dottedSegments = (dotted) => {
  const body = dotted.replace(/^\$\.?/, '');
  const segments = [];
  const token = /([^.[\]]+)|\[(\d+)\]|\["([^"]*)"\]|\['([^']*)'\]|(\.)/g;
  let consumed = 0;
  for (const match of body.matchAll(token)) {
    if (match.index !== consumed) break;
    consumed += match[0].length;
    if (match[5] == null)
      segments.push(match[1] ?? match[2] ?? match[3] ?? match[4]);
  }
  if (consumed !== body.length)
    throw new Error(
      `invalid path expression at "${body.slice(consumed)}": use a.b[0].c or a JSON Pointer such as /a/b/0/c`
    );
  return segments;
};

const segments =
  expression === '' || expression === '$'
    ? []
    : expression.startsWith('/')
      ? pointerSegments(expression)
      : dottedSegments(expression);
const style = expression.startsWith('/') ? 'pointer' : 'path';

const typeOf = (value) =>
  value === null ? 'null' : Array.isArray(value) ? 'array' : typeof value;
let current = document;
for (let index = 0; index < segments.length; index++) {
  const segment = segments[index];
  const container = typeOf(current);
  const present =
    container === 'array'
      ? /^\d+$/.test(segment) && Number(segment) < current.length
      : container === 'object' &&
        Object.prototype.hasOwnProperty.call(current, segment);
  if (!present) {
    return {
      path,
      query: expression,
      style,
      found: false,
      missingSegment: segment,
      resolvedSegments: segments.slice(0, index),
      parentType: container,
    };
  }
  current = current[container === 'array' ? Number(segment) : segment];
}

const result = {
  path,
  query: expression,
  style,
  found: true,
  type: typeOf(current),
};
const serialized = JSON.stringify(current);
if (serialized.length <= charLimit) {
  result.value = current;
} else {
  result.truncated = true;
  result.totalChars = serialized.length;
  if (result.type === 'array') result.length = current.length;
  if (result.type === 'object')
    result.keys = Object.keys(current).slice(0, 200);
  result.preview = serialized.slice(0, charLimit);
}
return result;
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="readNotebook" data-tool-id="readNotebook" data-tool-title="readNotebook" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Output text longer than maxOutputChars is cut and flagged. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). Returns: { path, nbformat, language, cellCount, cells: [{ index, id?, type, source, executionCount?, outputs?: [{ outputType, name?, text?, truncated?, mimeTypes?, executionCount?, ename?, evalue? }] }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | Notebook file to read. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). |
| `includeOutputs` | `BOOLEAN` |  | Include output summaries for code cells (default true) |
| `maxOutputChars` | `INTEGER` |  | Maximum characters of text kept per output (default 500) |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (path == null || path === '') throw new Error('path required');
const outputLimit = maxOutputChars == null ? 500 : maxOutputChars;
if (!Number.isInteger(outputLimit) || outputLimit < 0)
  throw new Error('maxOutputChars must be a non-negative integer');
const withOutputs = includeOutputs !== false;

let notebook;
try {
  notebook = JSON.parse(safety.fs.readText(path));
} catch (e) {
  throw new Error(`not a readable .ipynb notebook: ${path} (${e.message})`);
}
if (notebook == null || !Array.isArray(notebook.cells))
  throw new Error(`not a notebook (no cells array): ${path}`);

const joinText = (value) =>
  Array.isArray(value) ? value.join('') : value == null ? '' : String(value);
const clip = (text) =>
  text.length > outputLimit
    ? { text: text.slice(0, outputLimit), truncated: true }
    : { text };

const summarizeOutput = (output) => {
  const kind = output.output_type;
  if (kind === 'stream')
    return {
      outputType: kind,
      name: output.name,
      ...clip(joinText(output.text)),
    };
  if (kind === 'error')
    return { outputType: kind, ename: output.ename, evalue: output.evalue };
  const data = output.data || {};
  const summary = { outputType: kind, mimeTypes: Object.keys(data) };
  if (kind === 'execute_result')
    summary.executionCount = output.execution_count ?? null;
  if (data['text/plain'] != null)
    Object.assign(summary, clip(joinText(data['text/plain'])));
  return summary;
};

const cells = notebook.cells.map((cell, index) => {
  const entry = { index, type: cell.cell_type, source: joinText(cell.source) };
  if (cell.id != null) entry.id = cell.id;
  if (cell.cell_type === 'code') {
    entry.executionCount = cell.execution_count ?? null;
    if (withOutputs) entry.outputs = (cell.outputs || []).map(summarizeOutput);
  }
  return entry;
});

const metadata = notebook.metadata || {};
return {
  path,
  nbformat: `${notebook.nbformat}.${notebook.nbformat_minor}`,
  language:
    (metadata.language_info && metadata.language_info.name) ||
    (metadata.kernelspec && metadata.kernelspec.language) ||
    null,
  cellCount: cells.length,
  cells,
};
```

</details>

</div>
</div>

</div>

## Write and edit { #write-and-edit }

Create files and directories, copy files in, make exact string replacements, insert at a line, edit notebook cells, and apply several edits or a multi-file patch at once. Every tool in this group asks for approval.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="writeTextFile" data-tool-id="writeTextFile" data-tool-title="writeTextFile" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | Path to write, inside the working directory |
| `content` | `STRING` | ✓ | Full text content to write (UTF-8) |

**Sandbox** - Sandbox needs **`fileWrite`** (inherent L4). Gated by human-in-the-loop approval, so the effective chip reads `L4 → L3`. `spring.ai.playground.tool-studio.fs.base-path` (default `${user.home}/spring-ai-playground/workspace`) is the workspace root; writes from a chat are confined to a per-conversation subdirectory under it, and the returned `path` is the absolute location actually written. The helper auto-creates parent directories.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Writes a UTF-8 text file inside the workspace directory.
 *
 * - Overwrites any existing file at `path`.
 * - Path is resolved RELATIVE to the workspace; escape attempts are rejected.
 * - This tool needs the `fileWrite` sandbox permission (set on the spec).
 *
 * Uses host helper: safety.fs.writeText.
 */

if (path == null || path === '') throw new Error('path required');
if (content == null) throw new Error('content required');
const writtenPath = safety.fs.writeText(path, String(content));
return {
  ok: true,
  path: writtenPath,
  bytes: new TextEncoder().encode(String(content)).length,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="appendTextFile" data-tool-id="appendTextFile" data-tool-title="appendTextFile" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | File to append to, inside the working directory |
| `content` | `STRING` | ✓ | UTF-8 text appended verbatim after the existing content |

**Sandbox** - Sandbox needs **`fileWrite`** (inherent L4). Gated by human-in-the-loop approval, so the effective chip reads `L4 → L3`. Writes are confined to the working directory; escape attempts are rejected.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Appends UTF-8 text to the end of a file (creating it if absent).
 *
 * - Confined to the workspace; escape attempts are rejected.
 * - Needs the `fileWrite` sandbox permission.
 *
 * Uses host helper: safety.fs.appendText.
 */

if (path == null || path === '') throw new Error('path required');
if (content == null) throw new Error('content required');
const writtenPath = safety.fs.appendText(path, String(content));
return {
  ok: true,
  path: writtenPath,
  bytesAppended: new TextEncoder().encode(String(content)).length,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="editTextFile" data-tool-id="editTextFile" data-tool-title="editTextFile" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Use this instead of `writeTextFile` whenever you only need to change part of a file. Include enough surrounding context to make `oldString` unique, or set `replaceAll=true`. Returns `{ ok, path, replacements }`. Uses safety.fs.editText().

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | File to edit, inside the working directory |
| `oldString` | `STRING` | ✓ | Exact text to find (verbatim). Must be unique unless `replaceAll` is true |
| `newString` | `STRING` | ✓ | Replacement text (empty string deletes the match) |
| `replaceAll` | `BOOLEAN` |  | Replace every occurrence instead of requiring a single unique match |

**Sandbox** - Sandbox needs **`fileWrite`** (inherent L4). Gated by human-in-the-loop approval, so the effective chip reads `L4 → L3`. Reads then rewrites the target in place; confined to the working directory.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Replaces an exact substring in an existing workspace file.
 *
 * - Default: `oldString` must occur exactly once (else rejected as ambiguous).
 * - replaceAll=true replaces every occurrence.
 * - Confined to the workspace; needs the `fileWrite` sandbox permission.
 *
 * Uses host helper: safety.fs.editText.
 */

if (path == null || path === '') throw new Error('path required');
if (oldString == null || oldString === '')
  throw new Error('oldString required');
const result = safety.fs.editText(
  path,
  String(oldString),
  newString == null ? '' : String(newString),
  !!replaceAll
);
return { ok: true, path: result.path, replacements: result.replacements };
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="insertTextAtLine" data-tool-id="insertTextAtLine" data-tool-title="insertTextAtLine" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Multi-line text is inserted as several lines, and the file keeps its line endings (LF or CRLF) and trailing newline. Writes are confined to the working directory. Returns: { ok, path, insertedAfterLine, linesInserted, totalLines }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | File to edit. A relative path resolves inside the working directory (the only writable location); absolute paths outside it and `../` escapes are rejected. |
| `line` | `INTEGER` | ✓ | Insert after this 1-based line number; 0 inserts at the beginning |
| `text` | `STRING` | ✓ | Text to insert; a trailing newline is ignored |

**Sandbox** - Sandbox needs **`fileWrite`** (inherent L4). Gated by human-in-the-loop approval, so the effective chip reads `L4 → L3`. Writes are confined to the working directory.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (path == null || path === '') throw new Error('path required');
if (!Number.isInteger(line) || line < 0)
  throw new Error('line must be an integer >= 0 (0 inserts at the beginning)');
if (text == null) throw new Error('text required');
if (!safety.fs.exists(path) || safety.fs.stat(path).directory)
  throw new Error(`file not found: ${path}`);

const original = safety.fs.readText(path);
const eol = original.includes('\r\n') ? '\r\n' : '\n';
const endsWithNewline = original === '' || original.endsWith(eol);
const body = original.endsWith(eol) ? original.slice(0, -eol.length) : original;
const lines = original === '' ? [] : body.split(eol);
if (line > lines.length) {
  throw new Error(
    `line ${line} is out of range: the file has ${lines.length} lines (valid range 0 to ${lines.length})`
  );
}

const inserted = String(text)
  .replace(/\r?\n$/, '')
  .split(/\r?\n/);
lines.splice(line, 0, ...inserted);
const updated = lines.join(eol) + (endsWithNewline ? eol : '');
const written = safety.fs.writeText(path, updated);
return {
  ok: true,
  path: written,
  insertedAfterLine: line,
  linesInserted: inserted.length,
  totalLines: lines.length,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="multiEditTextFile" data-tool-id="multiEditTextFile" data-tool-title="multiEditTextFile" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

An edit fails if its oldString is missing, identical to newString, or matches more than once without replaceAll; any failure leaves the file untouched. Writes are confined to the working directory. Returns: { ok, path, edits, replacements }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | File to edit. A relative path resolves inside the working directory (the only writable location); absolute paths outside it and `../` escapes are rejected. |
| `edits` | `ARRAY` | ✓ | Ordered array of edits, each { oldString, newString, replaceAll? }. oldString must match verbatim (including whitespace) and be unique unless replaceAll is true; newString may be empty to delete. |

**Sandbox** - Sandbox needs **`fileWrite`** (inherent L4). Gated by human-in-the-loop approval, so the effective chip reads `L4 → L3`. Writes are confined to the working directory.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (path == null || path === '') throw new Error('path required');
if (!Array.isArray(edits) || edits.length === 0)
  throw new Error(
    'edits must be a non-empty array of {oldString, newString, replaceAll}'
  );
if (!safety.fs.exists(path) || safety.fs.stat(path).directory)
  throw new Error(`file not found: ${path}`);

const countOccurrences = (haystack, needle) =>
  haystack.split(needle).length - 1;
let content = safety.fs.readText(path);
let replacements = 0;

edits.forEach((edit, index) => {
  const label = `edit ${index + 1} of ${edits.length}`;
  if (edit == null || typeof edit !== 'object')
    throw new Error(
      `${label}: must be an object {oldString, newString, replaceAll}`
    );
  const oldString = edit.oldString == null ? '' : String(edit.oldString);
  const newString = edit.newString == null ? '' : String(edit.newString);
  if (oldString === '') throw new Error(`${label}: oldString is required`);
  if (oldString === newString)
    throw new Error(`${label}: oldString and newString are identical`);
  const occurrences = countOccurrences(content, oldString);
  if (occurrences === 0)
    throw new Error(
      `${label}: oldString not found (after applying the earlier edits); nothing was written`
    );
  if (edit.replaceAll === true) {
    content = content.split(oldString).join(newString);
    replacements += occurrences;
  } else {
    if (occurrences > 1)
      throw new Error(
        `${label}: oldString matches ${occurrences} times; add surrounding context or set replaceAll; nothing was written`
      );
    const start = content.indexOf(oldString);
    content =
      content.slice(0, start) +
      newString +
      content.slice(start + oldString.length);
    replacements += 1;
  }
});

const written = safety.fs.writeText(path, content);
return { ok: true, path: written, edits: edits.length, replacements };
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="applyPatch" data-tool-id="applyPatch" data-tool-title="applyPatch" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Accepts the V4A format used by OpenAI apply\_patch ('\*\*\* Begin Patch', '\*\*\* Add File:', '\*\*\* Update File:', '@@' context lines, ' '/'-'/'+' lines, '\*\*\* End of File', '\*\*\* End Patch') and unified diffs ('---'/'+++' headers with '@@ -a,b +c,d @@' hunks). Every hunk of every file is matched before anything is written; if one fails, no file changes. Delete and move/rename operations are rejected (use deleteFile or moveFile). Add File refuses existing files. dryRun validates without writing. Returns: { ok, format: 'v4a'|'unified', dryRun, files: [{ path, action: 'add'|'update', hunks, added, removed }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `patch` | `STRING` | ✓ | The full patch text, either V4A ('\*\*\* Begin Patch' ... '\*\*\* End Patch') or a unified diff. Paths are relative to the working directory. |
| `dryRun` | `BOOLEAN` |  | Validate and report the changes without writing (default false) |

**Sandbox** - Sandbox needs **`fileWrite`** (inherent L4). Gated by human-in-the-loop approval, so the effective chip reads `L4 → L3`. Writes are confined to the working directory.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (patch == null || String(patch).trim() === '')
  throw new Error('patch required');
const workspace = safety.fs.workspace().replace(/\\/g, '/').replace(/\/+$/, '');

const toWorkspacePath = (raw) => {
  const cleaned = String(raw).trim().replace(/\\/g, '/');
  const absolute = /^([A-Za-z]:)?\//.test(cleaned);
  const segments = [];
  for (const segment of (absolute ? cleaned : `${workspace}/${cleaned}`).split(
    '/'
  )) {
    if (segment === '..') segments.pop();
    else if (segment !== '.' && segment !== '') segments.push(segment);
  }
  const joined =
    (cleaned.startsWith('/') || !absolute ? '/' : '') + segments.join('/');
  const resolved = /^\/[A-Za-z]:/.test(joined) ? joined.slice(1) : joined;
  if (cleaned === '' || !resolved.startsWith(`${workspace}/`))
    throw new Error(`path is outside the workspace: ${raw}`);
  return resolved.slice(workspace.length + 1);
};

const newHunk = () => ({
  anchors: [],
  oldLines: [],
  newLines: [],
  markers: [],
  added: 0,
  removed: 0,
  endOfFile: false,
});
const addHunkLine = (hunk, text, where) => {
  const marker = text === '' ? ' ' : text[0];
  const value = text.slice(1);
  if (marker === ' ') {
    hunk.oldLines.push(value);
    hunk.newLines.push(value);
  } else if (marker === '-') {
    hunk.oldLines.push(value);
    hunk.removed++;
  } else if (marker === '+') {
    hunk.newLines.push(value);
    hunk.added++;
  } else
    throw new Error(
      `${where}: invalid hunk line "${text}" (expected a " ", "-" or "+" prefix)`
    );
  hunk.markers.push(marker);
};

const parseV4A = (lines) => {
  const last = lines.length - 1;
  if (lines[last].trim() !== '*** End Patch')
    throw new Error('patch must end with "*** End Patch"');
  const operations = [];
  let index = 1;
  while (index < last) {
    const header = lines[index];
    const add = header.match(/^\*\*\* Add File: (.+)$/);
    const update = header.match(/^\*\*\* Update File: (.+)$/);
    const removal = header.match(/^\*\*\* Delete File: (.+)$/);
    if (removal)
      throw new Error(
        `applyPatch does not delete files; use deleteFile for ${removal[1].trim()}`
      );
    if (!add && !update)
      throw new Error(`unexpected patch line ${index + 1}: "${header}"`);
    index++;
    if (add) {
      const content = [];
      for (; index < last && !lines[index].startsWith('*** '); index++) {
        if (!lines[index].startsWith('+'))
          throw new Error(
            `Add File ${add[1]}: line ${index + 1} must start with "+"`
          );
        content.push(lines[index].slice(1));
      }
      operations.push({ action: 'add', path: add[1], lines: content });
      continue;
    }
    if (index < last && lines[index].startsWith('*** Move to: '))
      throw new Error(
        `applyPatch does not move files; use moveFile for ${update[1].trim()}`
      );
    const hunks = [];
    let hunk = null;
    for (
      ;
      index < last && !/^\*\*\* (Add|Delete|Update) File: /.test(lines[index]);
      index++
    ) {
      const text = lines[index];
      if (text.trim() === '*** End of File') {
        if (hunk == null)
          throw new Error(
            `Update File ${update[1]}: "*** End of File" before any hunk`
          );
        hunk.endOfFile = true;
      } else if (text.startsWith('@@')) {
        if (hunk == null || hunk.oldLines.length + hunk.newLines.length > 0)
          hunks.push((hunk = newHunk()));
        if (text.slice(2).trim() !== '')
          hunk.anchors.push(text.slice(2).trim());
      } else {
        if (hunk == null) hunks.push((hunk = newHunk()));
        addHunkLine(hunk, text, `Update File ${update[1]}, line ${index + 1}`);
      }
    }
    if (
      hunks.length === 0 ||
      hunks.some((item) => item.oldLines.length + item.newLines.length === 0)
    )
      throw new Error(`Update File ${update[1]}: empty hunk`);
    operations.push({ action: 'update', path: update[1], hunks });
  }
  return operations;
};

const parseUnified = (lines) => {
  const isFileHeader = (index) =>
    lines[index].startsWith('--- ') &&
    index + 1 < lines.length &&
    lines[index + 1].startsWith('+++ ');
  const cleanPath = (raw) => {
    const value = raw.split('\t')[0].trim();
    return value === '/dev/null' ? null : value.replace(/^[ab]\//, '');
  };
  const operations = [];
  let index = 0;
  while (index < lines.length) {
    if (!isFileHeader(index)) {
      index++;
      continue;
    }
    const oldPath = cleanPath(lines[index].slice(4));
    const newPath = cleanPath(lines[index + 1].slice(4));
    index += 2;
    if (newPath == null)
      throw new Error(
        `applyPatch does not delete files; use deleteFile for ${oldPath}`
      );
    if (oldPath != null && oldPath !== newPath)
      throw new Error(
        `applyPatch does not rename files; use moveFile for ${oldPath}`
      );
    const hunks = [];
    while (index < lines.length && lines[index].startsWith('@@')) {
      const header = lines[index].match(
        /^@@ -(\d+)(?:,(\d+))? \+\d+(?:,\d+)? @@/
      );
      if (!header)
        throw new Error(
          `invalid hunk header at line ${index + 1}: "${lines[index]}"`
        );
      const hunk = newHunk();
      hunk.hint = Math.max(Number(header[1]) - 1, 0);
      if (header[2] === '0') hunk.insertAt = Number(header[1]);
      for (
        index++;
        index < lines.length &&
        !lines[index].startsWith('@@') &&
        !lines[index].startsWith('diff ') &&
        !isFileHeader(index);
        index++
      ) {
        if (!lines[index].startsWith('\\'))
          addHunkLine(hunk, lines[index], `${newPath}, line ${index + 1}`);
      }
      hunks.push(hunk);
    }
    if (hunks.length === 0) throw new Error(`${newPath}: no @@ hunks`);
    if (oldPath == null) {
      if (hunks.some((hunk) => hunk.oldLines.length > 0))
        throw new Error(`${newPath}: a new file may only contain "+" lines`);
      operations.push({
        action: 'add',
        path: newPath,
        lines: hunks.flatMap((hunk) => hunk.newLines),
      });
    } else operations.push({ action: 'update', path: newPath, hunks });
  }
  if (operations.length === 0)
    throw new Error('no ---/+++ file sections found in the unified diff');
  return operations;
};

const findSequence = (lines, pattern, from, hint, endOfFile) => {
  const lastStart = lines.length - pattern.length;
  for (const normalize of [
    (value) => value,
    (value) => value.trimEnd(),
    (value) => value.trim(),
  ]) {
    const target = pattern.map(normalize);
    const matchesAt = (start) =>
      target.every(
        (value, offset) => normalize(lines[start + offset]) === value
      );
    if (endOfFile && lastStart >= from && matchesAt(lastStart))
      return lastStart;
    let best = -1;
    for (let start = from; start <= lastStart; start++) {
      if (!matchesAt(start)) continue;
      if (hint == null || start >= hint) {
        best = best >= 0 && hint - best < start - hint ? best : start;
        break;
      }
      best = start;
    }
    if (best >= 0) return best;
  }
  return -1;
};

const applyHunks = (content, hunks, path) => {
  const eol = content.includes('\r\n') ? '\r\n' : '\n';
  const lines = content === '' ? [] : content.split(eol);
  if (lines.length > 0 && lines[lines.length - 1] === '') lines.pop();
  const replacements = [];
  let cursor = 0;
  hunks.forEach((hunk, number) => {
    for (const anchor of hunk.anchors) {
      let found = lines.findIndex(
        (line, index) => index >= cursor && line === anchor
      );
      if (found < 0)
        found = lines.findIndex(
          (line, index) => index >= cursor && line.trim() === anchor
        );
      if (found < 0)
        throw new Error(
          `${path}: hunk ${number + 1}: context "@@ ${anchor}" not found`
        );
      cursor = found + 1;
    }
    if (hunk.oldLines.length === 0) {
      replacements.push([hunk.insertAt ?? lines.length, 0, hunk.newLines]);
      return;
    }
    const start = findSequence(
      lines,
      hunk.oldLines,
      cursor,
      hunk.hint,
      hunk.endOfFile
    );
    if (start < 0)
      throw new Error(
        `${path}: hunk ${number + 1} does not match the file; expected:\n${hunk.oldLines.slice(0, 8).join('\n')}`
      );
    const replacement = [];
    let oldOffset = 0;
    let newOffset = 0;
    for (const marker of hunk.markers) {
      if (marker === ' ') replacement.push(lines[start + oldOffset]);
      if (marker === '+') replacement.push(hunk.newLines[newOffset]);
      if (marker !== '+') oldOffset++;
      if (marker !== '-') newOffset++;
    }
    replacements.push([start, hunk.oldLines.length, replacement]);
    cursor = start + hunk.oldLines.length;
  });
  replacements.sort((left, right) => right[0] - left[0]);
  for (const [start, length, added] of replacements)
    lines.splice(start, length, ...added);
  return lines.length > 0 ? lines.join(eol) + eol : '';
};

const lines = String(patch).replace(/\r\n/g, '\n').trim().split('\n');
const format =
  lines[0].trim() === '*** Begin Patch'
    ? 'v4a'
    : lines.some((line) => line.startsWith('--- ')) &&
        lines.some((line) => line.startsWith('+++ '))
      ? 'unified'
      : null;
if (format == null)
  throw new Error(
    'unrecognized patch: expected "*** Begin Patch" ... "*** End Patch" (V4A) or a unified diff with ---/+++ headers'
  );
const operations = format === 'v4a' ? parseV4A(lines) : parseUnified(lines);
if (operations.length === 0)
  throw new Error('patch contains no file operations');

const planned = new Map();
const files = [];
for (const operation of operations) {
  const relative = toWorkspacePath(operation.path);
  const known = planned.get(relative);
  const exists = known != null || safety.fs.exists(relative);
  if (operation.action === 'add') {
    if (exists)
      throw new Error(
        `Add File ${operation.path}: file already exists; use an update section instead`
      );
    planned.set(relative, {
      original: null,
      content:
        operation.lines.length > 0 ? operation.lines.join('\n') + '\n' : '',
    });
    files.push({
      path: relative,
      action: 'add',
      hunks: 0,
      added: operation.lines.length,
      removed: 0,
    });
    continue;
  }
  if (!exists || (known == null && safety.fs.stat(relative).directory))
    throw new Error(`Update File ${operation.path}: file not found`);
  const current = known != null ? known.content : safety.fs.readText(relative);
  planned.set(relative, {
    original: known != null ? known.original : current,
    content: applyHunks(current, operation.hunks, operation.path),
  });
  files.push({
    path: relative,
    action: 'update',
    hunks: operation.hunks.length,
    added: operation.hunks.reduce((sum, hunk) => sum + hunk.added, 0),
    removed: operation.hunks.reduce((sum, hunk) => sum + hunk.removed, 0),
  });
}

if (dryRun !== true) {
  const written = [];
  try {
    for (const [relative, plan] of planned) {
      safety.fs.writeText(relative, plan.content);
      written.push([relative, plan]);
    }
  } catch (e) {
    for (const [relative, plan] of written.reverse()) {
      try {
        if (plan.original == null) safety.fs.delete(relative);
        else safety.fs.writeText(relative, plan.original);
      } catch (restoreError) {
        console.log(`restore failed for ${relative}: ${restoreError.message}`);
      }
    }
    throw new Error(
      `write failed, files already written were restored: ${e.message}`
    );
  }
}
return { ok: true, format, dryRun: dryRun === true, files };
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="editNotebookCell" data-tool-id="editNotebookCell" data-tool-title="editNotebookCell" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

editMode 'replace' swaps a cell's source (optionally changing its type), 'insert' adds a new cell after the target cell (or at the top when no target is given), and 'delete' removes the target cell from the notebook. Edited and new code cells get empty outputs and a null execution count; new cells get an id when the notebook format supports ids. Target a cell by cellId or by 0-based cellIndex. Writes are confined to the working directory. Returns: { ok, path, editMode, cellIndex, cellCount, cellId? }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | Notebook file to edit. A relative path resolves inside the working directory (the only writable location); absolute paths outside it and `../` escapes are rejected. |
| `editMode` | `STRING` |  | 'replace' (default), 'insert' or 'delete' |
| `cellIndex` | `INTEGER` |  | 0-based index of the target cell |
| `cellId` | `STRING` |  | Id of the target cell; takes precedence over cellIndex |
| `source` | `STRING` |  | New cell source (required for replace and insert) |
| `cellType` | `STRING` |  | 'code', 'markdown' or 'raw'; required for insert, optional for replace |

**Sandbox** - Sandbox needs **`fileWrite`** (inherent L4). Gated by human-in-the-loop approval, so the effective chip reads `L4 → L3`. Writes are confined to the working directory.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (path == null || path === '') throw new Error('path required');
const mode = editMode == null || editMode === '' ? 'replace' : String(editMode);
if (!['replace', 'insert', 'delete'].includes(mode))
  throw new Error(
    `editMode must be 'replace', 'insert' or 'delete' (got '${mode}')`
  );
const type = cellType == null || cellType === '' ? null : String(cellType);
if (type != null && !['code', 'markdown', 'raw'].includes(type))
  throw new Error(
    `cellType must be 'code', 'markdown' or 'raw' (got '${type}')`
  );
if (mode !== 'delete' && source == null)
  throw new Error(`source is required for editMode '${mode}'`);
if (mode === 'insert' && type == null)
  throw new Error("cellType is required for editMode 'insert'");
if (!String(path).toLowerCase().endsWith('.ipynb'))
  throw new Error(`not an .ipynb file: ${path}`);

let notebook;
try {
  notebook = JSON.parse(safety.fs.readText(path));
} catch (e) {
  throw new Error(`not a readable .ipynb notebook: ${path} (${e.message})`);
}
if (notebook == null || !Array.isArray(notebook.cells))
  throw new Error(`not a notebook (no cells array): ${path}`);
const cells = notebook.cells;

const locate = () => {
  if (cellId != null && cellId !== '') {
    const found = cells.findIndex((cell) => cell.id === String(cellId));
    if (found < 0) throw new Error(`no cell with id '${cellId}'`);
    return found;
  }
  if (cellIndex != null) {
    if (
      !Number.isInteger(cellIndex) ||
      cellIndex < 0 ||
      cellIndex >= cells.length
    ) {
      throw new Error(
        `cellIndex ${cellIndex} is out of range (the notebook has ${cells.length} cells)`
      );
    }
    return cellIndex;
  }
  return null;
};

const toSourceLines = (text) =>
  text === '' ? [] : String(text).split(/(?<=\n)/);
const supportsIds =
  notebook.nbformat > 4 ||
  (notebook.nbformat === 4 && notebook.nbformat_minor >= 5);
const shapeCell = (cell, cellTypeName) => {
  const shaped = {};
  if (cellTypeName !== 'code' && cell.attachments != null)
    shaped.attachments = cell.attachments;
  shaped.cell_type = cellTypeName;
  if (cellTypeName === 'code') shaped.execution_count = null;
  if (supportsIds)
    shaped.id = cell.id || crypto.randomUUID().replace(/-/g, '').slice(0, 8);
  shaped.metadata = cell.metadata || {};
  if (cellTypeName === 'code') shaped.outputs = [];
  shaped.source = cell.source;
  return shaped;
};

const target = locate();
let resultIndex;
if (mode === 'insert') {
  resultIndex = target == null ? 0 : target + 1;
  cells.splice(
    resultIndex,
    0,
    shapeCell({ source: toSourceLines(source) }, type)
  );
} else {
  if (target == null)
    throw new Error(`cellIndex or cellId is required for editMode '${mode}'`);
  resultIndex = target;
  if (mode === 'delete') {
    cells.splice(target, 1);
  } else {
    const existing = cells[target];
    cells[target] = shapeCell(
      { ...existing, source: toSourceLines(source) },
      type || existing.cell_type
    );
  }
}

const written = safety.fs.writeText(
  path,
  JSON.stringify(notebook, null, 1) + '\n'
);
const result = {
  ok: true,
  path: written,
  editMode: mode,
  cellIndex: resultIndex,
  cellCount: cells.length,
};
if (mode !== 'delete' && cells[resultIndex].id != null)
  result.cellId = cells[resultIndex].id;
return result;
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="copyFile" data-tool-id="copyFile" data-tool-title="copyFile" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Parent directories are created automatically and an existing destination is overwritten. Useful for pulling a home-directory or uploaded file into the writable workspace before processing it. Uses safety.fs.copy().

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `from` | `STRING` | ✓ | Source file - relative (working directory) or absolute (under a readable root) |
| `to` | `STRING` | ✓ | Destination path, inside the working directory |

**Sandbox** - Sandbox needs **`fileWrite`** (inherent L4). Gated by human-in-the-loop approval, so the effective chip reads `L4 → L3`. The source is read from any readable root; only the destination write is confined to the working directory.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Copies a file. Source = any readable root; destination = workspace only.
 * Overwrites an existing destination and leaves the source intact.
 *
 * Uses host helper: safety.fs.copy.
 */

if (from == null || from === '') throw new Error('from required');
if (to == null || to === '') throw new Error('to required');
const path = safety.fs.copy(String(from), String(to));
return { ok: true, path };
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="createDirectory" data-tool-id="createDirectory" data-tool-title="createDirectory" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

The path is relative to the working directory, the only writable location; absolute paths outside it and `../` escapes are rejected.

Returns: { ok, path }

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | The directory to create, e.g. `reports/2025/q4`. Relative to the working directory, the only writable location; absolute paths outside it and `../` escapes are rejected. |

**Sandbox** - Sandbox needs **`fileWrite`** (inherent L4). Gated by human-in-the-loop approval, so the effective chip reads `L4 → L3`. Writes are confined to the working directory.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (typeof path !== 'string' || path.trim() === '')
  throw new Error('path required');

return { ok: true, path: safety.fs.mkdirs(path) };
```

</details>

</div>
</div>

</div>

## Move and delete { #move-and-delete }

The three destructive tools. They carry the `destructive` flag, rank L5 and always ask first.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="moveFile" data-tool-id="moveFile" data-tool-title="moveFile" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `from` | `STRING` | ✓ | Source file, inside the working directory |
| `to` | `STRING` | ✓ | Destination path (new name), inside the working directory |

**Sandbox** - Sandbox needs **`fileWrite`** and is flagged **`destructive`** (inherent L5). Gated by human-in-the-loop approval, so the effective chip reads `L5 → L4`. Both source and destination are confined to the working directory.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Moves or renames a file. Both source and destination are workspace-only.
 * Overwrites an existing destination. Destructive: the source is removed.
 *
 * Uses host helper: safety.fs.move.
 */

if (from == null || from === '') throw new Error('from required');
if (to == null || to === '') throw new Error('to required');
const path = safety.fs.move(String(from), String(to));
return { ok: true, path };
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="deleteFile" data-tool-id="deleteFile" data-tool-title="deleteFile" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | File to delete, inside the working directory |

**Sandbox** - Sandbox needs **`fileWrite`** and is flagged **`destructive`** (inherent L5). Gated by human-in-the-loop approval, so the effective chip reads `L5 → L4`. Returns `{ ok, deleted, path }` - `deleted` is false when the file did not exist.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Permanently deletes a single file inside the workspace.
 * Directories are rejected (use deleteDir). Irreversible.
 *
 * Uses host helper: safety.fs.delete.
 */

if (path == null || path === '') throw new Error('path required');
const deleted = safety.fs.delete(String(path));
return { ok: true, deleted, path: String(path) };
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="deleteDir" data-tool-id="deleteDir" data-tool-title="deleteDir" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | Directory to delete recursively, inside the working directory (cannot be the workspace root) |

**Sandbox** - Sandbox needs **`fileWrite`** and is flagged **`destructive`** (inherent L5). Gated by human-in-the-loop approval, so the effective chip reads `L5 → L4`. Returns `{ ok, removed, path }` - `removed` is the number of entries deleted.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Permanently deletes a directory and ALL its contents (recursive).
 * Workspace-only; the workspace root and plain files are rejected. Irreversible.
 *
 * Uses host helper: safety.fs.deleteDir.
 */

if (path == null || path === '') throw new Error('path required');
const removed = safety.fs.deleteDir(String(path));
return { ok: true, removed, path: String(path) };
```

</details>

</div>
</div>

</div>

## Documents { #documents }

Extract text from PDF, Office, HWP, OpenDocument, EPUB, RTF and e-mail files, read a PDF page range or a spreadsheet sheet, write Excel and Word files, and checksum any file.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="extractDocumentText" data-tool-id="extractDocumentText" data-tool-title="extractDocumentText" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Long documents are paged with `startChar` and `maxChars` (default 20,000 characters, at most 200,000 per call); call again with `nextStartChar` to continue. Scanned pages without a text layer return no text (no OCR). Input files are limited to 32 MB. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories).

Returns: { path, contentType, text, startChar, endChar, truncated, nextStartChar }

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | The document to read, including its extension, e.g. `report.pdf` or `minutes.docx`. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). |
| `startChar` | `INTEGER` |  | Character offset to start from (default 0). Use `nextStartChar` from the previous call to read the next page. |
| `maxChars` | `INTEGER` |  | Maximum characters to return (default 20000, at most 200000). |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (typeof path !== 'string' || path.trim() === '')
  throw new Error('path required');

const paging = {};
if (startChar != null) {
  if (!Number.isInteger(startChar) || startChar < 0)
    throw new Error('startChar must be a non-negative integer');
  paging.startChar = startChar;
}
if (maxChars != null) {
  if (!Number.isInteger(maxChars) || maxChars < 1)
    throw new Error('maxChars must be a positive integer');
  paging.maxChars = Math.min(maxChars, 200000);
}

const result = safety.doc.extractText(path, paging);
return {
  path,
  contentType: result.contentType,
  text: result.text,
  startChar: result.startChar,
  endChar: result.endChar,
  truncated: result.truncated,
  nextStartChar: result.nextStartChar,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="readPdfPages" data-tool-id="readPdfPages" data-tool-title="readPdfPages" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Pages are numbered from 1; call again with `nextPage` to continue. Password-protected PDFs are rejected, and scanned pages without a text layer return no text (no OCR). Input files are limited to 32 MB. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories).

Returns: { path, title, author, totalPages, startPage, endPage, text, truncated, nextPage }

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | The PDF file to read, e.g. `papers/attention.pdf`. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). |
| `startPage` | `INTEGER` |  | First page to read, 1-based (default 1). |
| `endPage` | `INTEGER` |  | Last page to read, inclusive (default startPage + 19, at most startPage + 49). |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (typeof path !== 'string' || path.trim() === '')
  throw new Error('path required');

if (startPage != null && (!Number.isInteger(startPage) || startPage < 1))
  throw new Error('startPage must be a positive integer');
if (endPage != null && (!Number.isInteger(endPage) || endPage < 1))
  throw new Error('endPage must be a positive integer');
const info = safety.doc.pdfInfo(path);
const pages = safety.doc.pdfText(path, startPage ?? 1, endPage ?? null);
return {
  path,
  title: info.title,
  author: info.author,
  totalPages: pages.totalPages,
  startPage: pages.startPage,
  endPage: pages.endPage,
  text: pages.text,
  truncated: pages.truncated,
  nextPage: pages.nextPage,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="readSpreadsheet" data-tool-id="readSpreadsheet" data-tool-title="readSpreadsheet" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Picks the first sheet unless `sheet` or `sheetIndex` is given, returns up to `maxRows` rows (default 100, at most 5,000), and with `header: true` turns rows into objects keyed by the first row. Input files are limited to 32 MB. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories).

Returns: { path, sheetNames, sheet, totalRows, columns, rows | records, truncated }

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | The workbook to read, e.g. `budget.xlsx`. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). |
| `sheet` | `STRING` |  | Sheet name to read (default: the first sheet). |
| `sheetIndex` | `INTEGER` |  | 0-based sheet index, used when `sheet` is not given. |
| `maxRows` | `INTEGER` |  | Maximum rows to return (default 100, at most 5000). |
| `header` | `BOOLEAN` |  | When true, use the first row as column names and return `records` instead of `rows`. |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (typeof path !== 'string' || path.trim() === '')
  throw new Error('path required');

if (sheetIndex != null && (!Number.isInteger(sheetIndex) || sheetIndex < 0))
  throw new Error('sheetIndex must be a non-negative integer');
if (maxRows != null && (!Number.isInteger(maxRows) || maxRows < 1))
  throw new Error('maxRows must be a positive integer');
const selector = sheet != null && sheet !== '' ? sheet : (sheetIndex ?? null);
const limit = maxRows == null ? 100 : maxRows + (header === true ? 1 : 0);
const result = safety.doc.spreadsheet(path, selector, Math.min(limit, 5000));
const rows = Array.from(result.rows, (row) => Array.from(row));
const output = {
  path,
  sheetNames: Array.from(result.sheetNames),
  sheet: result.sheet,
  totalRows: result.totalRows,
  columns: result.columns,
  truncated: result.truncated,
};
if (header === true && rows.length > 0) {
  const names = rows[0].map((name, index) =>
    name == null || name === '' ? 'column' + (index + 1) : String(name)
  );
  output.records = rows
    .slice(1)
    .map((row) =>
      Object.fromEntries(names.map((name, index) => [name, row[index] ?? null]))
    );
} else {
  output.rows = rows;
}
return output;
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="getDocumentMetadata" data-tool-id="getDocumentMetadata" data-tool-title="getDocumentMetadata" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Works on PDF, Office, HWP (v5), OpenDocument, EPUB, e-mail and most other formats Apache Tika recognizes. Input files are limited to 32 MB. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories).

Returns: { path, size, contentType, title, author, subject, created, modified, language, pageCount, wordCount, attachments: [{ name, contentType }], properties }

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | The document to inspect, e.g. `contract.pdf`. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (typeof path !== 'string' || path.trim() === '')
  throw new Error('path required');

const stat = safety.fs.stat(path);
const meta = safety.doc.metadata(path);
return {
  path,
  size: stat.size,
  contentType: meta.contentType,
  title: meta.title,
  author: meta.author,
  subject: meta.subject,
  created: meta.created,
  modified: meta.modified,
  language: meta.language,
  pageCount: meta.pageCount,
  wordCount: meta.wordCount,
  attachments: Array.from(meta.attachments, (item) => ({
    name: item.name,
    contentType: item.contentType,
  })),
  properties: meta.properties,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="readEmailFile" data-tool-id="readEmailFile" data-tool-title="readEmailFile" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Long bodies are paged with `startChar` and `maxChars` (default 20,000 characters). Input files are limited to 32 MB. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories).

Returns: { path, subject, from, to, cc, bcc, date, body, truncated, nextStartChar, attachments: [{ name, contentType }] }

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | The message file, e.g. `inbox/invoice.eml`. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). |
| `startChar` | `INTEGER` |  | Body character offset to start from (default 0). |
| `maxChars` | `INTEGER` |  | Maximum body characters to return (default 20000, at most 200000). |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (typeof path !== 'string' || path.trim() === '')
  throw new Error('path required');

const paging = {};
if (startChar != null) {
  if (!Number.isInteger(startChar) || startChar < 0)
    throw new Error('startChar must be a non-negative integer');
  paging.startChar = startChar;
}
if (maxChars != null) {
  if (!Number.isInteger(maxChars) || maxChars < 1)
    throw new Error('maxChars must be a positive integer');
  paging.maxChars = Math.min(maxChars, 200000);
}

const mail = safety.doc.email(path, paging);
return {
  path,
  subject: mail.subject,
  from: mail.from,
  to: Array.from(mail.to),
  cc: Array.from(mail.cc),
  bcc: Array.from(mail.bcc),
  date: mail.date,
  body: mail.body,
  truncated: mail.truncated,
  nextStartChar: mail.nextStartChar,
  attachments: Array.from(mail.attachments, (item) => ({
    name: item.name,
    contentType: item.contentType,
  })),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="writeSpreadsheet" data-tool-id="writeSpreadsheet" data-tool-title="writeSpreadsheet" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Each sheet is `{ name, rows, header }` where `rows` is an array of row arrays; each cell is a string, number, boolean or null: numbers and booleans become typed cells, null leaves a cell empty, and strings are written as text (values starting with `=` stay text, never formulas). An array or object in a cell is refused, so do not wrap the rows in another array. `header: true` bolds and freezes the first row. Up to 50 sheets and 200,000 cells. Replaces an existing file at `path`.

Returns: { path, sheets, rows }

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | The workbook to write, ending in .xlsx, e.g. `reports/summary.xlsx`. Relative to the working directory, the only writable location; absolute paths outside it and `../` escapes are rejected. |
| `sheets` | `ARRAY` | ✓ | Array of sheets: `[{ "name": "Scores", "header": true, "rows": [["name", "score"], ["kim", 91]] }]`. Sheet names are 1-31 characters without \\ / ? \* [ ] :. |

**Sandbox** - Sandbox needs **`fileWrite`** (inherent L4). Gated by human-in-the-loop approval, so the effective chip reads `L4 → L3`. Writes are confined to the working directory.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (typeof path !== 'string' || path.trim() === '')
  throw new Error('path required');
if (!Array.isArray(sheets) || sheets.length === 0)
  throw new Error('sheets must be a non-empty array of { name, rows }');
for (const sheet of sheets) {
  if (
    sheet == null ||
    typeof sheet.name !== 'string' ||
    !Array.isArray(sheet.rows)
  ) {
    throw new Error('each sheet needs a string name and a rows array');
  }
  if (sheet.rows.some((row) => !Array.isArray(row)))
    throw new Error('rows of sheet ' + sheet.name + ' must be arrays');
}
const result = safety.doc.writeSpreadsheet(
  path,
  sheets.map((sheet) => ({
    name: sheet.name,
    rows: sheet.rows,
    header: sheet.header === true,
  }))
);
return {
  path: result.path,
  sheets: Array.from(result.sheets),
  rows: result.rows,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="writeWordDocument" data-tool-id="writeWordDocument" data-tool-title="writeWordDocument" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Up to 5,000 blocks. Replaces an existing file at `path`.

Returns: { path, blocks }

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | The document to write, ending in .docx, e.g. `reports/weekly.docx`. Relative to the working directory, the only writable location; absolute paths outside it and `../` escapes are rejected. |
| `blocks` | `ARRAY` | ✓ | Array of blocks, e.g. `[{ "type": "heading", "text": "Weekly report" }, { "type": "paragraph", "text": "All tasks on track." }]`. |

**Sandbox** - Sandbox needs **`fileWrite`** (inherent L4). Gated by human-in-the-loop approval, so the effective chip reads `L4 → L3`. Writes are confined to the working directory.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (typeof path !== 'string' || path.trim() === '')
  throw new Error('path required');
if (!Array.isArray(blocks) || blocks.length === 0)
  throw new Error('blocks must be a non-empty array');
const allowed = new Set([
  'heading',
  'paragraph',
  'bullet',
  'numbered',
  'table',
]);
for (const block of blocks) {
  if (block == null || !allowed.has(block.type)) {
    throw new Error(
      'each block needs a type of heading, paragraph, bullet, numbered or table'
    );
  }
}
const result = safety.doc.writeDocx(path, blocks);
return { path: result.path, blocks: result.blocks };
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="hashFile" data-tool-id="hashFile" data-tool-title="hashFile" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Files up to 2 GB. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories).

Returns: { path, algorithm, hex, size }

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | The file to hash, e.g. `downloads/installer.dmg`. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). |
| `algorithm` | `STRING` |  | SHA-256 (default), SHA-384, SHA-512, SHA-1 or MD5. |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (typeof path !== 'string' || path.trim() === '')
  throw new Error('path required');

const names = {
  'SHA-256': 'SHA-256',
  'SHA-384': 'SHA-384',
  'SHA-512': 'SHA-512',
  'SHA-1': 'SHA-1',
  MD5: 'MD5',
};
const requested =
  algorithm == null || algorithm === ''
    ? 'SHA-256'
    : String(algorithm)
        .toUpperCase()
        .replace(/^SHA(\d)/, 'SHA-$1');
const name = names[requested];
if (!name)
  throw new Error(
    'algorithm must be one of SHA-256, SHA-384, SHA-512, SHA-1, MD5'
  );
const stat = safety.fs.stat(path);
if (stat.directory) throw new Error('path is a directory: ' + path);
return {
  path,
  algorithm: name,
  hex: safety.fs.hash(path, name),
  size: stat.size,
};
```

</details>

</div>
</div>

</div>

## Images and archives { #images-and-archives }

Read image metadata (EXIF, GPS), resize images, and list, extract or create zip and tar archives.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="getImageMetadata" data-tool-id="getImageMetadata" data-tool-title="getImageMetadata" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

If the photo carries GPS coordinates they are returned as `gps`; GPS position is personal data, so treat it with care. Supports JPEG, PNG, GIF, BMP, WebP, HEIF and TIFF metadata; files are limited to 32 MB. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories).

Returns: { path, format, mimeType, width, height, exif: { make, model, software, orientation, dateTimeOriginal, exposureTime, fNumber, iso, focalLength, lensModel } | null, gps: { latitude, longitude, altitude, timestamp } | null }

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | The image file, e.g. `photos/IMG_0012.jpg`. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (typeof path !== 'string' || path.trim() === '')
  throw new Error('path required');

const meta = safety.image.metadata(path);
return {
  path,
  format: meta.format,
  mimeType: meta.mimeType,
  width: meta.width,
  height: meta.height,
  exif: meta.exif,
  gps: meta.gps,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="resizeImage" data-tool-id="resizeImage" data-tool-title="resizeImage" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Output format follows `format` or the destination extension: png, jpeg, gif or bmp; transparency becomes white in jpeg and bmp. EXIF metadata is not copied. Source images are limited to 32 MB and 40 megapixels. Writes stay inside the working directory.

Returns: { path, format, width, height, originalWidth, originalHeight, bytes }

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | The source image, e.g. `photos/large.jpg`. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). |
| `dest` | `STRING` | ✓ | Where to write the resized copy, including the extension, e.g. `thumbs/large.jpg`. Relative to the working directory, the only writable location; absolute paths outside it and `../` escapes are rejected. |
| `maxSide` | `INTEGER` | ✓ | Maximum width or height in pixels (1 to 8192). |
| `format` | `STRING` |  | Output format: png, jpeg, gif or bmp (default: from the dest extension). |

**Sandbox** - Sandbox needs **`fileWrite`** (inherent L4). Gated by human-in-the-loop approval, so the effective chip reads `L4 → L3`. Writes are confined to the working directory.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (typeof path !== 'string' || path.trim() === '')
  throw new Error('path required');

if (typeof dest !== 'string' || dest.trim() === '')
  throw new Error('dest required');
if (!Number.isInteger(maxSide) || maxSide < 1 || maxSide > 8192)
  throw new Error('maxSide must be an integer between 1 and 8192');
const result = safety.image.resize(
  path,
  dest,
  maxSide,
  format == null || format === '' ? null : format
);
return {
  path: result.path,
  format: result.format,
  width: result.width,
  height: result.height,
  originalWidth: result.originalWidth,
  originalHeight: result.originalHeight,
  bytes: result.bytes,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="listArchiveEntries" data-tool-id="listArchiveEntries" data-tool-title="listArchiveEntries" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns up to `maxEntries` entries (default 200) with sizes and dates, plus totals for the whole archive. Archives are limited to 512 MB. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories).

Returns: { path, format, totalEntries, totalSize, entries: [{ name, size, compressedSize, directory, link, modified }], truncated }

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | The archive file, e.g. `downloads/source.zip`. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). |
| `maxEntries` | `INTEGER` |  | Maximum entries to return (default 200, at most 10000). |

**Sandbox** - Sandbox needs **`fileRead`** (L3). A relative path resolves under the working directory; an absolute path may sit anywhere under a readable root (`${user.home}` by default). Call `listAllowedDirectories` to see both.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (typeof path !== 'string' || path.trim() === '')
  throw new Error('path required');

if (maxEntries != null && (!Number.isInteger(maxEntries) || maxEntries < 1))
  throw new Error('maxEntries must be a positive integer');
const limit = Math.min(maxEntries ?? 200, 10000);
const listing = safety.archive.list(path);
const entries = Array.from(listing.entries)
  .slice(0, limit)
  .map((entry) => ({
    name: entry.name,
    size: entry.size,
    compressedSize: entry.compressedSize,
    directory: entry.directory,
    link: entry.link,
    modified: entry.modified,
  }));
return {
  path,
  format: listing.format,
  totalEntries: listing.totalEntries,
  totalSize: listing.totalSize,
  entries,
  truncated: entries.length < listing.totalEntries,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="extractArchive" data-tool-id="extractArchive" data-tool-title="extractArchive" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Symbolic links are skipped. Extraction fails, and removes the files it created, when an entry has an absolute path or a `..` path that lands outside the destination, when a file already exists and `overwrite` is not true, or above 10,000 entries, 512 MB of output or a 100:1 compression ratio.

Returns: { destination, format, files, bytes, skippedLinks }

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `path` | `STRING` | ✓ | The archive file, e.g. `downloads/data.zip`. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). |
| `destDir` | `STRING` | ✓ | Directory to extract into, e.g. `data`. Created if missing. Relative to the working directory, the only writable location; absolute paths outside it and `../` escapes are rejected. |
| `overwrite` | `BOOLEAN` |  | Replace files that already exist (default false). |

**Sandbox** - Sandbox needs **`fileWrite`** (inherent L4). Gated by human-in-the-loop approval, so the effective chip reads `L4 → L3`. Writes are confined to the working directory.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (typeof path !== 'string' || path.trim() === '')
  throw new Error('path required');

if (typeof destDir !== 'string' || destDir.trim() === '')
  throw new Error('destDir required');
const result = safety.archive.extract(path, destDir, {
  overwrite: overwrite === true,
});
return {
  destination: result.destination,
  format: result.format,
  files: result.files,
  bytes: result.bytes,
  skippedLinks: Array.from(result.skippedLinks),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="createZipArchive" data-tool-id="createZipArchive" data-tool-title="createZipArchive" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Inputs are limited to 10,000 entries and 512 MB in total. The zip is written inside the working directory and replaces an existing file at `dest`.

Returns: { path, entries, bytes, size }

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `paths` | `ARRAY` | ✓ | Files or directories to include, e.g. `["report.md", "data"]`. A relative path resolves under the working directory; an absolute path must sit under a readable root (call listAllowedDirectories). |
| `dest` | `STRING` | ✓ | The zip file to write, ending in .zip, e.g. `exports/report.zip`. Relative to the working directory, the only writable location; absolute paths outside it and `../` escapes are rejected. |

**Sandbox** - Sandbox needs **`fileWrite`** (inherent L4). Gated by human-in-the-loop approval, so the effective chip reads `L4 → L3`. Writes are confined to the working directory.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (!Array.isArray(paths) || paths.length === 0)
  throw new Error('paths must be a non-empty array of file paths');
if (paths.some((item) => typeof item !== 'string' || item.trim() === ''))
  throw new Error('paths must contain only non-empty strings');
if (typeof dest !== 'string' || dest.trim() === '')
  throw new Error('dest required');
const result = safety.archive.zip(paths, dest);
return {
  path: result.path,
  entries: result.entries,
  bytes: result.bytes,
  size: result.size,
};
```

</details>

</div>
</div>

</div>

## Composition patterns { #composition-patterns }

Every step returns JSON, so the agent can reason between calls:

- **Find, read, fix** - `searchInFiles(dir, glob, pattern)` finds every hit, `readMultipleFiles(paths)` loads the files that contain them, then `multiEditTextFile(path, edits)` or `applyPatch(patch)` makes the change once you approve it; `applyPatch(patch, dryRun=true)` first checks that a patch applies without writing anything. This is the coding-agent loop.
- **Read, filter, trim, save** - `listDir(dir)` → `grepFile(pattern, path)` → `sliceFile(path, start, end)` → `writeTextFile(path, content)`. This is the flow behind "summarize recent errors from a log directory".
- **Folder of documents to a spreadsheet** - `findFiles(dir, glob='*.pdf')` → `extractDocumentText(path)` for each → `writeSpreadsheet(path, sheets)` with one row per document. Walked end to end in [Tutorial 24](../../tutorials/24-documents-to-spreadsheet.md).
- **Spreadsheet round trip** - `readSpreadsheet(path, sheet)` → `aggregateRows` from [Data, Math & Time](data-math-time.md#aggregateRows) → `writeSpreadsheet(path, sheets)` with a summary sheet.
- **Archive audit** - `listArchiveEntries(path)` checks what a zip contains before `extractArchive(path, destDir)` unpacks it; `hashFile` then fingerprints each extracted file.
- **Photos on a map** - `findFiles(dir, glob='*.jpg')` → `getImageMetadata(path)` for the GPS position → `plotPointsOnMap` on [Visualization & Cards](visualization.md#plotPointsOnMap).
- **Copy, transform, clean up** - `copyFile(from, to='work.csv')` pulls an upload into the workspace; process it, then `deleteFile('work.csv')` removes the scratch copy. Every write and delete pauses for approval.

## Keys & secrets

One configuration value, no secrets.

| Variable | What it does | Default | Where to set |
|---|---|---|---|
| `SPRING_AI_PLAYGROUND_TOOL_STUDIO_FS_BASE_PATH` | The working directory: the only writable location, and where relative paths resolve. Reads also reach the readable roots (the home directory by default). | `${user.home}/spring-ai-playground/workspace` | Launcher **Environment Variables** card, or `export SPRING_AI_PLAYGROUND_TOOL_STUDIO_FS_BASE_PATH=/path` before launch |

The `File Toolkit` preset exposes the read pipeline (`listAllowedDirectories`, `listDir`, `directoryTree`, `findFiles`, `readTextFile`, `readMultipleFiles`, `grepFile`, `searchInFiles`, `sliceFile`, `sortFile`, `cutFileFields`, `extractDocumentText`, `readPdfPages`, `readSpreadsheet`) plus `getCurrentTime` and `evalExpression`. In Agentic Chat, the **[Workspace organizer](../agentic-chat/prompt-presets.md#workspace-organizer)** preset wires eleven file tools, including the move, edit and delete ones, with every change gated by approval.

→ [Tool Studio: Filesystem mode](../tool-studio/index.md#filesystem-mode) - `fileRead` / `fileWrite` semantics and base-path enforcement.

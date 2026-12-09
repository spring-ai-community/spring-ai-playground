videos: ep1 ep2
title: Web & Research
description: Default Tools - Web & Research reference. 46 tools - read web pages and feeds, search encyclopedias, books and scholarly literature, and look up places, routes, weather, earthquakes, exchange rates and economic indicators from public APIs.

# Default Tools - Web & Research

The 46 tools on this page bring outside facts into a conversation: read a web page, a PDF on the web or a feed; look something up in Wikipedia, Wikidata, a dictionary, a library catalog or the scholarly literature; and answer everyday questions about places, routes, weather, earthquakes and money from public APIs. All of them carry the `WEB` category in Tool Studio; the developer-facing and Korea-specific web tools have their own pages, [Developer](developer.md) and [Korea](korea.md), and `checkPasswordBreached` lives on [Security & Crypto](security.md).

Only one tool on this page needs a key (`googlePseSearch`). The rest run off the providers' anonymous tiers, so they work on a fresh install.

## Risk and approval { #risk-and-approval }

All 46 rank **L3**: they reach the network and nothing else. The 42 allowlist tools may call only the hosts they declare, and the four `strict` tools go through [the SSRF four-layer guard](../tool-studio/index.md#ssrf-four-layer-guard).

| How the tool reaches the network | Tools | Approval |
|---|---|---|
| Host `allowlist`: the tool may only call the provider hosts it declares | 42 | none |
| `strict` egress: the model chooses the URL (`extractPageContent`, `fetchAsMarkdown`, `fetchDocumentText`, `readFeed`) | 4 | required, chip reads `L3 → L2` |

The four URL readers ask first because the address comes from the model, and a prompt-injected page could otherwise steer the agent to any public host. The approval dialog shows the exact URL before anything is fetched.

## Read a web page { #read-a-web-page }

`fetchAsMarkdown` is the one to reach for, the counterpart of Claude Code's `WebFetch`: it keeps headings, lists, tables and links, and pages long documents with `startIndex` and `maxLength`, like the MCP fetch server. `extractPageContent` returns plain text with numbered links, `fetchDocumentText` reads a PDF or Office file at a URL, and `readFeed` reads RSS and Atom.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="fetchAsMarkdown" data-tool-id="fetchAsMarkdown" data-tool-title="fetchAsMarkdown" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Non-HTML text responses (plain text, JSON, XML, YAML) are returned as-is. Long pages are paged with `startIndex` and `maxLength`.

Returns: { url, title, contentType, content, startIndex, totalLength, nextStartIndex (null on the last page), truncated }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `url` | `STRING` | ✓ | Absolute http(s) URL, e.g. 'https://spring.io/projects/spring-ai' |
| `startIndex` | `INTEGER` |  | Character offset to start from; pass the previous nextStartIndex to continue (default 0) |
| `maxLength` | `INTEGER` |  | Maximum characters to return (1-100000, default 5000) |
| `raw` | `BOOLEAN` |  | true to return the HTML source instead of Markdown (default false) |

**Sandbox** - **L3** (Scoped widening) - `strict` egress - `fetch` to any public host (SSRF-guarded); no filesystem. Gated by human-in-the-loop approval, so the effective chip reads `L3 → L2`.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

````javascript
let target;
try {
  target = new URL(String(url ?? '').trim());
} catch {
  throw new Error(
    "url must be an absolute http(s) URL such as 'https://example.com/docs'"
  );
}
if (target.protocol !== 'https:' && target.protocol !== 'http:')
  throw new Error('url must use http or https');
const start = startIndex == null ? 0 : Number(startIndex);
if (!Number.isInteger(start) || start < 0)
  throw new Error('startIndex must be a non-negative integer');
const length = maxLength == null ? 5000 : Number(maxLength);
if (!Number.isInteger(length) || length < 1 || length > 100000)
  throw new Error('maxLength must be between 1 and 100000');

const resp = await fetch(target.href, {
  headers: {
    'User-Agent':
      'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)',
  },
  maxLength: 5_000_000,
});
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: 'fetch failed with HTTP ' + resp.status,
  };
const finalUrl = String(resp.url || target.href);
const contentType = String(
  resp.headers.get('content-type') || ''
).toLowerCase();
const body = String(resp.text());
const looksHtml =
  contentType.includes('html') || (contentType === '' && /^\s*</.test(body));
if (!looksHtml && !/^text\/|json|xml|yaml/.test(contentType)) {
  return {
    success: false,
    status: resp.status,
    message: 'unsupported content type: ' + contentType,
  };
}

const SKIP = new Set([
  'script',
  'style',
  'noscript',
  'template',
  'iframe',
  'svg',
  'canvas',
  'form',
  'button',
  'select',
  'textarea',
]);
const CONTAINERS = new Set([
  'div',
  'section',
  'article',
  'main',
  'figure',
  'figcaption',
  'details',
  'summary',
  'dl',
  'dt',
  'dd',
  'address',
  'body',
]);
const LEAF_BLOCKS = new Set([
  'h1',
  'h2',
  'h3',
  'h4',
  'h5',
  'h6',
  'p',
  'pre',
  'blockquote',
  'ul',
  'ol',
  'table',
  'hr',
]);

const absolute = (href) => {
  if (!href) return '';
  try {
    return new URL(href, finalUrl).href;
  } catch {
    return href;
  }
};
const childrenOf = (node) =>
  Array.from({ length: node.childNodeSize() }, (_, index) =>
    node.childNode(index)
  );
const listOf = (elements) =>
  Array.from({ length: elements.size() }, (_, index) => elements.get(index));
const tagOf = (node) =>
  String(node.nodeName()).startsWith('#')
    ? String(node.nodeName())
    : String(node.normalName());
const wrap = (mark, text) =>
  text.trim() === ''
    ? text
    : (/^\s/.test(text) ? ' ' : '') +
      mark +
      text.trim() +
      mark +
      (/\s$/.test(text) ? ' ' : '');

const inline = (node) => {
  const tag = tagOf(node);
  if (tag === '#text') return String(node.text());
  if (tag.startsWith('#') || SKIP.has(tag)) return '';
  if (tag === 'br') return '\n';
  if (tag === 'img') {
    const src = absolute(node.attr('src'));
    return src ? '![' + String(node.attr('alt')).trim() + '](' + src + ')' : '';
  }
  if (tag === 'code') return '`' + String(node.text()) + '`';
  const inner = childrenOf(node).map(inline).join('');
  if (tag === 'a') {
    const href = absolute(node.attr('href'));
    const text = inner.trim();
    if (text === '') return '';
    return href === '' || href.startsWith('javascript:')
      ? text
      : '[' + text + '](' + href + ')';
  }
  if (tag === 'strong' || tag === 'b') return wrap('**', inner);
  if (tag === 'em' || tag === 'i') return wrap('*', inner);
  if (LEAF_BLOCKS.has(tag) || CONTAINERS.has(tag) || tag === 'li')
    return ' ' + inner + ' ';
  return inner;
};
const oneLine = (text) => text.replace(/\s+/g, ' ').trim();

const list = (element, depth) => {
  const ordered = tagOf(element) === 'ol';
  const isList = (child) => tagOf(child) === 'ul' || tagOf(child) === 'ol';
  const lines = [];
  let position = 1;
  for (const item of childrenOf(element).filter(
    (child) => tagOf(child) === 'li'
  )) {
    const children = childrenOf(item);
    const text = oneLine(
      children
        .filter((child) => !isList(child))
        .map(inline)
        .join('')
    );
    lines.push(
      '  '.repeat(depth) + (ordered ? position++ + '.' : '-') + ' ' + text
    );
    for (const sub of children.filter(isList)) lines.push(list(sub, depth + 1));
  }
  return lines.join('\n');
};
const table = (element) => {
  const rows = listOf(element.select('tr'))
    .map((row) =>
      listOf(row.select('th, td')).map((cell) =>
        oneLine(String(cell.text())).replace(/\|/g, '\\|')
      )
    )
    .filter((cells) => cells.length > 0);
  if (rows.length === 0) return '';
  const width = Math.max(...rows.map((cells) => cells.length));
  const line = (cells) =>
    '| ' +
    [...cells, ...Array(width - cells.length).fill('')].join(' | ') +
    ' |';
  return [
    line(rows[0]),
    line(Array(width).fill('---')),
    ...rows.slice(1).map(line),
  ].join('\n');
};

const blocks = (element, out) => {
  let buffer = '';
  const flush = () => {
    const text = buffer
      .replace(/[ \t]*\n[ \t]*/g, '\n')
      .replace(/[ \t]+/g, ' ')
      .replace(/\n{3,}/g, '\n\n')
      .trim();
    if (text !== '') out.push(text);
    buffer = '';
  };
  for (const child of childrenOf(element)) {
    const tag = tagOf(child);
    if (!LEAF_BLOCKS.has(tag) && !CONTAINERS.has(tag)) {
      buffer += inline(child);
      continue;
    }
    flush();
    const heading = /^h([1-6])$/.exec(tag);
    if (heading)
      out.push('#'.repeat(Number(heading[1])) + ' ' + oneLine(inline(child)));
    else if (tag === 'p') {
      buffer = inline(child);
      flush();
    } else if (tag === 'pre')
      out.push(
        '```\n' + String(child.wholeText()).replace(/\n+$/, '') + '\n```'
      );
    else if (tag === 'blockquote') {
      const quoted = [];
      blocks(child, quoted);
      out.push(quoted.join('\n\n').replace(/^/gm, '> '));
    } else if (tag === 'ul' || tag === 'ol') out.push(list(child, 0));
    else if (tag === 'table') out.push(table(child));
    else if (tag === 'hr') out.push('---');
    else blocks(child, out);
  }
  flush();
};

let title = null;
let markdown;
if (looksHtml && raw !== true) {
  const doc = safety.parser.html(body);
  doc
    .select(
      'nav, header, footer, aside, [role=navigation], [role=banner], [role=contentinfo], [aria-hidden=true]'
    )
    .remove();
  const textLength = (element) => String(element.text()).length;
  const best = listOf(
    doc.select('main, article, [role=main], #content, .content')
  ).sort((left, right) => textLength(right) - textLength(left))[0];
  const main =
    best && textLength(best) >= textLength(doc.body()) * 0.3
      ? best
      : doc.body();
  const firstHeading = main.selectFirst('h1');
  const heading =
    doc.select('meta[property=og:title]').attr('content') ||
    (firstHeading ? String(firstHeading.text()) : '');
  title = String(doc.title() || '').trim() || oneLine(heading) || null;
  const out = [];
  blocks(main, out);
  markdown = out.filter((text) => text !== '').join('\n\n');
} else {
  markdown = body;
}

if (start > 0 && start >= markdown.length)
  throw new Error(
    'startIndex is past the end of the content (' +
      markdown.length +
      ' characters)'
  );
const content = markdown.slice(start, start + length);
const next = start + content.length;
return {
  url: finalUrl,
  title,
  contentType: contentType || null,
  content,
  startIndex: start,
  totalLength: markdown.length,
  nextStartIndex: next < markdown.length ? next : null,
  truncated: next < markdown.length,
};
````

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="extractPageContent" data-tool-id="extractPageContent" data-tool-title="extractPageContent" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns JSON: { title, content (with [n] link markers), links: [{index, text, url, linkTitle}] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `pageUrl` | `STRING` | ✓ | Page URL to fetch and clean |

**Sandbox** - **L3** (Scoped widening) - `strict` egress - `fetch` to any public host (SSRF-guarded); no filesystem. Gated by human-in-the-loop approval, so the effective chip reads `L3 → L2`.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const resp = await fetch(pageUrl, {
  headers: { 'User-Agent': 'Mozilla/5.0 (compatible; spring-ai-playground)' },
  maxLength: 5_000_000,
});
if (!resp.ok)
  throw new Error('fetch failed: ' + resp.status + ' ' + resp.statusText);
const doc = safety.parser.html(resp.text());

const junkSelectors = [
  'script',
  'style',
  'noscript',
  'iframe',
  'svg',
  'link',
  'meta',
  'header',
  'footer',
  'nav',
  'aside',
  '.ad',
  '.ads',
  '.advertisement',
  '.banner',
  "[id*='ad-']",
  "[class*='ad-']",
  "[class*='banner']",
  '.popup',
  '.modal',
  '.sidebar',
  '#sidebar',
  '.widget',
  '.cookie-consent',
  '.newsletter-signup',
  '.social-share',
  '.share-buttons',
  '.comments',
  '#comments',
  '.meta',
  '.author-info',
  '.related-posts',
];
junkSelectors.forEach((s) => doc.select(s).remove());

let title = doc.title();
if (!title || title.trim() === '') {
  const h1 = doc.select('h1').first();
  if (h1) title = h1.text();
}

let main = doc.select('article').first() || doc.select('main').first();
if (!main) {
  const tryThese = [
    '#content',
    '.content',
    '#main-content',
    '.main-content',
    '.post-body',
    '.entry-content',
    '#article-body',
    '.article-body',
  ];
  for (const sel of tryThese) {
    const el = doc.select(sel).first();
    if (el) {
      main = el;
      break;
    }
  }
}
if (!main) main = doc.body();

const links = [];
const linkEls = main.select('a[href]');
let idx = 1;
for (let i = 0; i < linkEls.size(); i++) {
  const el = linkEls.get(i);
  const url = el.attr('abs:href');
  const text = el.text().trim();
  const linkTitle = el.attr('title').trim();
  if (
    url &&
    (text.length > 0 || el.select('img').size() > 0 || linkTitle.length > 0)
  ) {
    links.push({ index: idx, text: text || '[Image Link]', url, linkTitle });
    el.after(' [' + idx + ']');
    idx++;
  }
}

['p', 'div', 'br', 'h1', 'h2', 'h3', 'h4', 'h5', 'h6', 'li'].forEach((tag) => {
  const els = main.select(tag);
  for (let i = 0; i < els.size(); i++) els.get(i).append('\n');
});

return JSON.stringify({ title, content: main.text().trim(), links });
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="fetchDocumentText" data-tool-id="fetchDocumentText" data-tool-title="fetchDocumentText" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Downloads are limited to 10 MB and go through the strict network guard; scanned pages without a text layer return no text (no OCR).

Returns: { success, url, status, contentType, text, startChar, endChar, truncated, nextStartChar }, or { success: false, status, message } when the server answers with an error or the document is larger than 10 MB.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `url` | `STRING` | ✓ | The http(s) URL of the document, e.g. a PDF report link. |
| `startChar` | `INTEGER` |  | Character offset to start from (default 0). |
| `maxChars` | `INTEGER` |  | Maximum characters to return (default 20000, at most 200000). |

**Sandbox** - **L3** (Scoped widening) - `strict` egress - `fetch` to any public host (SSRF-guarded); no filesystem. Gated by human-in-the-loop approval, so the effective chip reads `L3 → L2`.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (typeof url !== 'string' || !/^https?:\/\//i.test(url.trim()))
  throw new Error('url must start with http:// or https://');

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

const maxBytes = 10 * 1024 * 1024;
const resp = await fetch(url.trim(), {
  headers: {
    'User-Agent':
      'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)',
  },
  maxLength: maxBytes,
});
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: 'download failed: HTTP ' + resp.status,
  };
if (resp.truncated)
  return {
    success: false,
    status: resp.status,
    message: 'document is larger than 10 MB',
  };
const contentType = resp.headers.get('content-type');
const mediaType = contentType
  ? contentType.split(';')[0].trim().toLowerCase()
  : '';
const fileName = new URL(url.trim()).pathname.split('/').pop();
const hint =
  mediaType && mediaType !== 'application/octet-stream' ? mediaType : fileName;
const result = safety.doc.extractTextFromBytes(
  resp.arrayBuffer(),
  hint,
  paging
);
return {
  success: true,
  url: url.trim(),
  status: resp.status,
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

<div class="tcg-card tcg-card--clickable" id="readFeed" data-tool-id="readFeed" data-tool-title="readFeed" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns: { success, url, type, title, link, description, updated, itemCount, items: [{ title, link, published, summary, author }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `url` | `STRING` | ✓ | Feed URL (http or https) |
| `limit` | `INTEGER` |  | Maximum entries to return, 1-100 (default 20) |

**Sandbox** - **L3** (Scoped widening) - `strict` egress - `fetch` to any public host (SSRF-guarded); no filesystem. Gated by human-in-the-loop approval, so the effective chip reads `L3 → L2`.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Fetches an RSS (0.9x, 1.0, 2.0) or Atom feed and returns its entries as plain objects.
 *
 * Parsing uses the host Rome library through safety.parser.feed, with DOCTYPE declarations refused.
 * Runs in strict network mode, so private and loopback addresses are blocked.
 */

if (typeof url !== 'string' || !/^https?:\/\//i.test(url))
  throw new Error('url must be an http(s) URL');
const maxItems = limit == null ? 20 : limit;
if (!Number.isInteger(maxItems) || maxItems < 1 || maxItems > 100)
  throw new Error('limit must be between 1 and 100');

const resp = await fetch(url, {
  headers: {
    Accept:
      'application/rss+xml, application/atom+xml, application/xml;q=0.9, text/xml;q=0.8',
    'User-Agent':
      'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)',
  },
  maxLength: 5_000_000,
});
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: 'feed request failed',
  };

const feed = safety.parser.feed(resp.text());
const items = Array.from(feed.items);
return {
  success: true,
  url,
  type: feed.type,
  title: feed.title,
  link: feed.link,
  description: feed.description,
  updated: feed.updated,
  itemCount: items.length,
  items: items.slice(0, maxItems).map((item) => ({
    title: item.title,
    link: item.link,
    published: item.published,
    summary: item.summary,
    author: item.author,
  })),
};
```

</details>

</div>
</div>

</div>

## Search and reference { #search-and-reference }

Web search, encyclopedias and page views, dictionaries, structured facts, freely licensed images and books.

<div class="tcg-grid" markdown>

<div class="tcg-card t-google tcg-card--clickable" id="googlePseSearch" data-tool-id="googlePseSearch" data-tool-title="googlePseSearch" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Setup:

 1. Create or open a project at console.cloud.google.com, enable 'Custom Search API', and create an API key.
 2. Create a Programmable Search Engine at programmablesearchengine.google.com and copy its ID.
 3. Export the values: GOOGLE_API_KEY=AIza...   GOOGLE_PSE_ID=01234...

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `query` | `STRING` | ✓ | Search query string |
| `resultNum` | `INTEGER` |  | Number of results to return (1-10, default 3) |
| `startPage` | `INTEGER` |  | 1-based offset into the result list |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `www.googleapis.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const url =
  'https://www.googleapis.com/customsearch/v1' +
  '?key=' +
  encodeURIComponent(googleApiKey) +
  '&cx=' +
  encodeURIComponent(pseId) +
  '&q=' +
  encodeURIComponent(query) +
  '&start=' +
  (startPage || 1) +
  '&num=' +
  (resultNum || 3);
const resp = await fetch(url, { maxLength: 5_000_000 });
if (!resp.ok) {
  return { success: false, status: resp.status, message: resp.text() };
}
return resp.json();
```

</details>

</div>
</div>

<div class="tcg-card t-wiki tcg-card--clickable" id="searchWikipedia" data-tool-id="searchWikipedia" data-tool-title="searchWikipedia" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns: { title, description, extract (plain-text summary), thumbnail, pageUrl }. If the title is not found, returns { found: false, title }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `title` | `STRING` | ✓ | Article title with Wikipedia's capitalization (spaces ok) |
| `lang` | `STRING` |  | Language code: en (default), ko, ja, es, de, fr or zh |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `en.wikipedia.org`, `ko.wikipedia.org`, `ja.wikipedia.org`, `es.wikipedia.org`, `de.wikipedia.org`, `fr.wikipedia.org`, `zh.wikipedia.org`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Looks up a Wikipedia article summary by title.
 *
 * Uses the public REST API:  https://{lang}.wikipedia.org/api/rest_v1/page/summary/{title}
 * No auth, generous rate limits, JSON response.
 *
 * `lang` is the wiki subdomain - 'en', 'ko', 'ja', etc. Defaults to 'en'.
 */

if (title == null || title === '') throw new Error('title required');
const language = lang && lang !== '' ? lang : 'en';

const url =
  'https://' +
  language +
  '.wikipedia.org/api/rest_v1/page/summary/' +
  encodeURIComponent(String(title).replace(/ /g, '_'));

const resp = await fetch(url, {
  headers: { Accept: 'application/json', 'User-Agent': 'spring-ai-playground' },
  maxLength: 1_000_000,
});

if (resp.status === 404) return { found: false, title };
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };

const data = resp.json();
return {
  title: data.title,
  description: data.description,
  extract: data.extract,
  thumbnail: data.thumbnail && data.thumbnail.source,
  pageUrl:
    data.content_urls &&
    data.content_urls.desktop &&
    data.content_urls.desktop.page,
};
```

</details>

</div>
</div>

<div class="tcg-card t-wiki tcg-card--clickable" id="queryWikidata" data-tool-id="queryWikidata" data-tool-title="queryWikidata" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Entity mode returns the entity's label, description and direct claims with human-readable labels (up to 10 values per property). No key required; the query service enforces a 60-second timeout and per-client limits. Wikidata data is CC0.

Returns (entity): { id, label, description, url, claimCount, claims: [{ property, label, values }] }, or { found: false, entityId }. Returns (sparql): { columns, rowCount, truncated, rows: [{ column: value }] } or { boolean } for ASK queries.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `entityId` | `STRING` |  | Wikidata item id such as 'Q42' (use this or sparql) |
| `sparql` | `STRING` |  | SPARQL SELECT or ASK query using the wd:/wdt: prefixes (use this or entityId) |
| `language` | `STRING` |  | Label language code, e.g. 'en' or 'ko' (default 'en') |
| `maxRows` | `INTEGER` |  | Maximum rows (sparql) or properties (entity) to return (1-500, default 50) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `query.wikidata.org`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Queries Wikidata through the Wikidata Query Service (SPARQL), or looks up one entity by Q-id.
 *
 * GET https://query.wikidata.org/sparql?query=...   (Accept: application/sparql-results+json)
 * Entity mode builds a fixed SPARQL query for the entity's direct claims with labels.
 */

const USER_AGENT =
  'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)';
const ENTITY_PATTERN = /^Q\d{1,12}$/;
const LANGUAGE_PATTERN = /^[a-z]{2,3}(-[a-z]+)?$/;
const ENTITY_URI = 'http://www.wikidata.org/entity/';

function boundedInteger(value, name, fallback, min, max) {
  if (value == null || value === '') return fallback;
  const number = Number(value);
  if (!Number.isInteger(number) || number < min || number > max) {
    throw new Error(
      name + ' must be an integer between ' + min + ' and ' + max
    );
  }
  return number;
}

function present(value) {
  return value != null && String(value).trim() !== '';
}

async function runSparql(sparqlText) {
  const resp = await fetch(
    'https://query.wikidata.org/sparql?query=' + encodeURIComponent(sparqlText),
    {
      headers: {
        Accept: 'application/sparql-results+json',
        'User-Agent': USER_AGENT,
      },
      maxLength: 8_000_000,
    }
  );
  if (!resp.ok)
    return {
      error: {
        success: false,
        status: resp.status,
        message: String(resp.text()).slice(0, 600),
      },
    };
  return { data: resp.json() };
}

function shortId(uri) {
  return String(uri).startsWith(ENTITY_URI)
    ? String(uri).slice(ENTITY_URI.length)
    : String(uri);
}

if (present(entityId) === present(sparql))
  throw new Error('provide exactly one of entityId (e.g. Q42) or sparql');
const languageCode = present(language)
  ? String(language).trim().toLowerCase()
  : 'en';
if (!LANGUAGE_PATTERN.test(languageCode))
  throw new Error("language must be a code such as 'en' or 'ko'");
const rowLimit = boundedInteger(maxRows, 'maxRows', 50, 1, 500);

if (present(entityId)) {
  const id = String(entityId).trim().toUpperCase();
  if (!ENTITY_PATTERN.test(id)) throw new Error('entityId must look like Q42');
  const labelLanguages = [...new Set([languageCode, 'mul', 'en'])].join(',');
  const query =
    'SELECT ?itemLabel ?itemDescription ?prop ?propLabel ?value ?valueLabel WHERE { ' +
    'BIND(wd:' +
    id +
    ' AS ?item) OPTIONAL { ?item ?claim ?value . ?prop wikibase:directClaim ?claim . } ' +
    'SERVICE wikibase:label { bd:serviceParam wikibase:language "' +
    labelLanguages +
    '". } } LIMIT 1500';
  const outcome = await runSparql(query);
  if (outcome.error) return outcome.error;
  const bindings =
    (outcome.data.results && outcome.data.results.bindings) || [];
  const first = bindings[0] || {};
  const label = first.itemLabel ? first.itemLabel.value : id;
  if (bindings.length === 0 || (label === id && !first.prop))
    return { found: false, entityId: id };

  const claimsByProperty = new Map();
  for (const row of bindings) {
    if (!row.prop || !row.value) continue;
    const property = shortId(row.prop.value);
    if (!claimsByProperty.has(property)) {
      claimsByProperty.set(property, {
        property,
        label: row.propLabel ? row.propLabel.value : property,
        values: [],
      });
    }
    const claim = claimsByProperty.get(property);
    if (claim.values.length >= 10) continue;
    const raw = row.value.value;
    const shown =
      row.value.type === 'uri' && String(raw).startsWith(ENTITY_URI)
        ? (row.valueLabel ? row.valueLabel.value : shortId(raw)) +
          ' (' +
          shortId(raw) +
          ')'
        : raw;
    claim.values.push(shown);
  }
  const claims = [...claimsByProperty.values()].sort(
    (left, right) =>
      Number(left.property.slice(1)) - Number(right.property.slice(1))
  );
  return {
    id,
    label,
    description: first.itemDescription ? first.itemDescription.value : null,
    url: 'https://www.wikidata.org/wiki/' + id,
    claimCount: claims.length,
    claims: claims.slice(0, rowLimit),
  };
}

const outcome = await runSparql(String(sparql));
if (outcome.error) return outcome.error;
const data = outcome.data;
if (data.boolean != null) return { boolean: data.boolean };
const columns = ((data.head && data.head.vars) || []).map(String);
const bindings = (data.results && data.results.bindings) || [];
return {
  columns,
  rowCount: bindings.length,
  truncated: bindings.length > rowLimit,
  rows: bindings.slice(0, rowLimit).map((row) => {
    const flat = {};
    for (const column of columns)
      flat[column] = row[column] ? row[column].value : null;
    return flat;
  }),
};
```

</details>

</div>
</div>

<div class="tcg-card t-wiki tcg-card--clickable" id="getWikipediaPageviews" data-tool-id="getWikipediaPageviews" data-tool-title="getWikipediaPageviews" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Data starts 2015-07-01 and lags about a day. `labels` and `views` are parallel arrays that can be charted directly. No key required.

Returns: { article, project, granularity, startDate, endDate, total, average, peak: { label, views }, labels, views }. If the article has no data in the range, returns { found: false, article, project, startDate, endDate }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `article` | `STRING` | ✓ | Article title, e.g. 'Albert Einstein' |
| `lang` | `STRING` |  | Wikipedia language code, e.g. 'en' or 'ko' (default 'en') |
| `days` | `INTEGER` |  | Window ending at endDate when startDate is not given (default 30 daily, 365 monthly) |
| `startDate` | `STRING` |  | First day YYYY-MM-DD (optional) |
| `endDate` | `STRING` |  | Last day YYYY-MM-DD (optional, default yesterday UTC) |
| `granularity` | `STRING` |  | daily (default) \| monthly |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `wikimedia.org`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Daily or monthly page views of one Wikipedia article from the Wikimedia Analytics API.
 *
 * GET https://wikimedia.org/api/rest_v1/metrics/pageviews/per-article/{lang}.wikipedia/all-access/user/{article}/{granularity}/{start}/{end}
 * Data starts 2015-07-01 and is published with about a one day delay.
 */

const USER_AGENT =
  'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)';
const DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/;
const LANGUAGE_PATTERN = /^[a-z]{2,3}(-[a-z]+)?$/;
const DAY_MS = 86_400_000;

function boundedInteger(value, name, fallback, min, max) {
  if (value == null || value === '') return fallback;
  const number = Number(value);
  if (!Number.isInteger(number) || number < min || number > max) {
    throw new Error(
      name + ' must be an integer between ' + min + ' and ' + max
    );
  }
  return number;
}

function parseDay(value, name) {
  const text = String(value).trim();
  const time = Date.parse(text + 'T00:00:00Z');
  if (!DATE_PATTERN.test(text) || Number.isNaN(time))
    throw new Error(name + ' must be YYYY-MM-DD');
  return time;
}

function isoDay(time) {
  return new Date(time).toISOString().slice(0, 10);
}

function present(value) {
  return value != null && String(value).trim() !== '';
}

if (!present(article))
  throw new Error('article is required (Wikipedia page title)');
const languageCode = present(lang) ? String(lang).trim().toLowerCase() : 'en';
if (!LANGUAGE_PATTERN.test(languageCode))
  throw new Error("lang must be a wiki code such as 'en' or 'ko'");
const granularityKey = present(granularity)
  ? String(granularity).trim()
  : 'daily';
if (granularityKey !== 'daily' && granularityKey !== 'monthly')
  throw new Error('granularity must be daily or monthly');

const yesterday = Math.floor(Date.now() / DAY_MS) * DAY_MS - DAY_MS;
const endTime = present(endDate) ? parseDay(endDate, 'endDate') : yesterday;
const startTime = present(startDate)
  ? parseDay(startDate, 'startDate')
  : endTime -
    (boundedInteger(
      days,
      'days',
      granularityKey === 'monthly' ? 365 : 30,
      1,
      3660
    ) -
      1) *
      DAY_MS;
if (startTime > endTime) throw new Error('startDate must not be after endDate');

const title = String(article).trim().replace(/ /g, '_');
const url =
  'https://wikimedia.org/api/rest_v1/metrics/pageviews/per-article/' +
  languageCode +
  '.wikipedia/all-access/user/' +
  encodeURIComponent(title) +
  '/' +
  granularityKey +
  '/' +
  isoDay(startTime).replace(/-/g, '') +
  '/' +
  isoDay(endTime).replace(/-/g, '');

const resp = await fetch(url, {
  headers: { Accept: 'application/json', 'User-Agent': USER_AGENT },
  maxLength: 2_000_000,
});
if (resp.status === 404)
  return {
    found: false,
    article: title,
    project: languageCode + '.wikipedia',
    startDate: isoDay(startTime),
    endDate: isoDay(endTime),
  };
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 500),
  };

const items = resp.json().items || [];
const labels = items.map((item) => {
  const stamp = String(item.timestamp);
  return granularityKey === 'monthly'
    ? stamp.slice(0, 4) + '-' + stamp.slice(4, 6)
    : stamp.slice(0, 4) + '-' + stamp.slice(4, 6) + '-' + stamp.slice(6, 8);
});
const views = items.map((item) => Number(item.views));
const total = views.reduce((sum, count) => sum + count, 0);
const peakIndex = views.reduce(
  (best, count, index) => (count > views[best] ? index : best),
  0
);
return {
  article: title,
  project: languageCode + '.wikipedia',
  granularity: granularityKey,
  startDate: isoDay(startTime),
  endDate: isoDay(endTime),
  total,
  average: views.length > 0 ? Math.round(total / views.length) : 0,
  peak:
    views.length > 0
      ? { label: labels[peakIndex], views: views[peakIndex] }
      : null,
  labels,
  views,
};
```

</details>

</div>
</div>

<div class="tcg-card t-wiki tcg-card--clickable" id="defineWord" data-tool-id="defineWord" data-tool-title="defineWord" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Works for words in many languages (definitions are written in English). No key required; Wikimedia API etiquette applies. Content is CC BY-SA 4.0.

Returns: { word, entries: [{ languageCode, language, partOfSpeech, definitions: [{ definition, examples }] }], source, license }. If the word has no entry, returns { found: false, word }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `word` | `STRING` | ✓ | Word or phrase to define, e.g. 'serendipity' or '사랑' |
| `language` | `STRING` |  | Only entries for this language code, e.g. 'en', 'ko', 'fr' (optional, default all) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `en.wiktionary.org`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Looks up dictionary definitions from English Wiktionary.
 *
 * GET https://en.wiktionary.org/api/rest_v1/page/definition/{word}
 * Entries are grouped by the language of the word (en, ko, fr, ...); definitions are written in English.
 */

const USER_AGENT =
  'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)';
const LANGUAGE_PATTERN = /^[a-z]{2,3}(-[a-z]+)?$/i;

function plainText(markup) {
  return String(markup == null ? '' : markup)
    .replace(/<[^>]+>/g, '')
    .replace(/&nbsp;/g, ' ')
    .replace(/&amp;/g, '&')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/&#39;/g, "'")
    .replace(/\s+/g, ' ')
    .trim();
}

if (word == null || String(word).trim() === '')
  throw new Error('word is required');
const term = String(word).trim();
const languageFilter =
  language == null || language === ''
    ? null
    : String(language).trim().toLowerCase();
if (languageFilter && !LANGUAGE_PATTERN.test(languageFilter))
  throw new Error("language must be a code such as 'en', 'ko' or 'fr'");

const resp = await fetch(
  'https://en.wiktionary.org/api/rest_v1/page/definition/' +
    encodeURIComponent(term.replace(/ /g, '_')),
  {
    headers: { Accept: 'application/json', 'User-Agent': USER_AGENT },
    maxLength: 2_000_000,
  }
);
if (resp.status === 404) return { found: false, word: term };
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 500),
  };

const data = resp.json();
const codes = Object.keys(data).filter(
  (code) => !languageFilter || code === languageFilter
);
const entries = [];
for (const code of codes) {
  for (const usage of data[code] || []) {
    const definitions = (usage.definitions || [])
      .map((sense) => ({
        definition: plainText(sense.definition),
        examples: (sense.examples || [])
          .slice(0, 2)
          .map(plainText)
          .filter(Boolean),
      }))
      .filter((sense) => sense.definition !== '')
      .slice(0, 8);
    if (definitions.length > 0) {
      entries.push({
        languageCode: code,
        language: usage.language || code,
        partOfSpeech: usage.partOfSpeech || null,
        definitions,
      });
    }
  }
}
if (entries.length === 0)
  return { found: false, word: term, language: languageFilter };
return {
  word: term,
  entries: entries.slice(0, 12),
  source:
    'https://en.wiktionary.org/wiki/' +
    encodeURIComponent(term.replace(/ /g, '_')),
  license: 'CC BY-SA 4.0 (Wiktionary contributors)',
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="findWords" data-tool-id="findWords" data-tool-title="findWords" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Keyless today (up to 100,000 requests per day); Datamuse requires an API key for all requests from 2027-02-01.

Returns: [{ word, score, partsOfSpeech, syllables, definitions? }]. `definitions` appear only when `includeDefinitions` is true.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `meansLike` | `STRING` |  | Words with a similar meaning to this word or phrase, e.g. 'ringing in the ears' |
| `soundsLike` | `STRING` |  | Words that sound like this, e.g. 'jirraf' (optional) |
| `spelledLike` | `STRING` |  | Spelling pattern with \* and ? wildcards, e.g. 't??k' (optional) |
| `rhymesWith` | `STRING` |  | Words that rhyme with this word (optional) |
| `topics` | `STRING` |  | Up to five topic words that skew results (optional) |
| `maxResults` | `INTEGER` |  | Number of words to return (1-50, default 10) |
| `includeDefinitions` | `BOOLEAN` |  | true to include short definitions (optional) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.datamuse.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Finds English words by meaning, sound, spelling pattern, or rhyme with the Datamuse API.
 *
 * GET https://api.datamuse.com/words?ml=...&sl=...&sp=...&rel_rhy=...&topics=...&max=...&md=...
 * Keyless today (up to 100,000 requests per day); Datamuse requires an API key from 2027-02-01.
 */

const PARTS_OF_SPEECH = {
  n: 'noun',
  v: 'verb',
  adj: 'adjective',
  adv: 'adverb',
};

function boundedInteger(value, name, fallback, min, max) {
  if (value == null || value === '') return fallback;
  const number = Number(value);
  if (!Number.isInteger(number) || number < min || number > max) {
    throw new Error(
      name + ' must be an integer between ' + min + ' and ' + max
    );
  }
  return number;
}

function present(value) {
  return value != null && String(value).trim() !== '';
}

const constraints = {
  ml: meansLike,
  sl: soundsLike,
  sp: spelledLike,
  rel_rhy: rhymesWith,
};
const params = new URLSearchParams();
const givenConstraints = Object.entries(constraints).filter(([, value]) =>
  present(value)
);
for (const [key, value] of givenConstraints)
  params.set(key, String(value).trim());
if (givenConstraints.length === 0)
  throw new Error(
    'provide at least one of meansLike, soundsLike, spelledLike or rhymesWith'
  );
if (present(topics)) params.set('topics', String(topics).trim());
params.set('max', String(boundedInteger(maxResults, 'maxResults', 10, 1, 50)));
params.set('md', includeDefinitions === true ? 'dps' : 'ps');

const resp = await fetch(
  'https://api.datamuse.com/words?' + params.toString(),
  {
    headers: { Accept: 'application/json' },
    maxLength: 1_000_000,
  }
);
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 300),
  };

return (resp.json() || []).map((entry) => {
  const tags = (entry.tags || []).map(String);
  const result = {
    word: entry.word,
    score: entry.score == null ? null : entry.score,
    partsOfSpeech: tags
      .filter((tag) => Object.hasOwn(PARTS_OF_SPEECH, tag))
      .map((tag) => PARTS_OF_SPEECH[tag]),
    syllables: entry.numSyllables == null ? null : entry.numSyllables,
  };
  if (includeDefinitions === true) {
    result.definitions = (entry.defs || []).slice(0, 3).map((definition) =>
      String(definition)
        .replace(/^[a-z]+\t/, '')
        .trim()
    );
  }
  return result;
});
```

</details>

</div>
</div>

<div class="tcg-card t-wiki tcg-card--clickable" id="searchCommonsImages" data-tool-id="searchCommonsImages" data-tool-title="searchCommonsImages" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

No key required; Wikimedia API etiquette applies. Each file keeps its own license (often CC BY or CC BY-SA, which require credit).

Returns: { results: [{ title, pageUrl, imageUrl, thumbnailUrl, width, height, mime, license, licenseUrl, author, credit, attributionRequired, description }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `query` | `STRING` | ✓ | Search text, e.g. 'golden gate bridge' |
| `maxResults` | `INTEGER` |  | Number of images to return (1-20, default 5) |
| `thumbWidth` | `INTEGER` |  | Thumbnail width in pixels (120-1920, default 640) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `commons.wikimedia.org`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Searches freely licensed images on Wikimedia Commons with license and author credit.
 *
 * GET https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6&prop=imageinfo&iiprop=url|size|mime|extmetadata
 */

const USER_AGENT =
  'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)';
const METADATA_KEYS =
  'LicenseShortName|LicenseUrl|Artist|Credit|ImageDescription|AttributionRequired';

function boundedInteger(value, name, fallback, min, max) {
  if (value == null || value === '') return fallback;
  const number = Number(value);
  if (!Number.isInteger(number) || number < min || number > max) {
    throw new Error(
      name + ' must be an integer between ' + min + ' and ' + max
    );
  }
  return number;
}

function plainText(markup, maxChars) {
  if (markup == null) return null;
  const text = String(markup)
    .replace(/<[^>]+>/g, ' ')
    .replace(/&amp;/g, '&')
    .replace(/&quot;/g, '"')
    .replace(/\s+/g, ' ')
    .trim();
  if (text === '') return null;
  return text.length <= maxChars ? text : text.slice(0, maxChars) + '...';
}

function metadataValue(metadata, key, maxChars) {
  return metadata && metadata[key]
    ? plainText(metadata[key].value, maxChars)
    : null;
}

function withoutTracking(url) {
  return url ? String(url).replace(/\?utm_source=[^#]*$/, '') : null;
}

if (query == null || String(query).trim() === '')
  throw new Error('query is required');
const limit = boundedInteger(maxResults, 'maxResults', 5, 1, 20);
const width = boundedInteger(thumbWidth, 'thumbWidth', 640, 120, 1920);

const params = new URLSearchParams();
params.set('action', 'query');
params.set('format', 'json');
params.set('formatversion', '2');
params.set('generator', 'search');
params.set('gsrsearch', String(query).trim());
params.set('gsrnamespace', '6');
params.set('gsrlimit', String(limit));
params.set('prop', 'imageinfo');
params.set('iiprop', 'url|size|mime|extmetadata');
params.set('iiurlwidth', String(width));
params.set('iiextmetadatafilter', METADATA_KEYS);

const resp = await fetch(
  'https://commons.wikimedia.org/w/api.php?' + params.toString(),
  {
    headers: { Accept: 'application/json', 'User-Agent': USER_AGENT },
    maxLength: 3_000_000,
  }
);
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 500),
  };

const data = resp.json();
if (data.error)
  return {
    success: false,
    status: resp.status,
    message: String(data.error.info || data.error.code),
  };
const pages = ((data.query && data.query.pages) || [])
  .slice()
  .sort((left, right) => left.index - right.index);
return {
  results: pages
    .map((page) => ({ page, info: (page.imageinfo || [])[0] }))
    .filter(
      (entry) =>
        entry.info && String(entry.info.mime || '').startsWith('image/')
    )
    .map(({ page, info }) => {
      const metadata = info.extmetadata || {};
      return {
        title: page.title,
        pageUrl: info.descriptionurl,
        imageUrl: withoutTracking(info.url),
        thumbnailUrl: withoutTracking(info.thumburl),
        width: info.width,
        height: info.height,
        mime: info.mime,
        license: metadataValue(metadata, 'LicenseShortName', 100),
        licenseUrl: metadataValue(metadata, 'LicenseUrl', 300),
        author: metadataValue(metadata, 'Artist', 200),
        credit: metadataValue(metadata, 'Credit', 200),
        attributionRequired:
          metadataValue(metadata, 'AttributionRequired', 10) === 'true',
        description: metadataValue(metadata, 'ImageDescription', 300),
      };
    }),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="searchBooks" data-tool-id="searchBooks" data-tool-title="searchBooks" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns: { total, results: [{ key, title, authors, firstPublishYear, editionCount, isbns, languages, subjects, pages, coverUrl, url }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `query` | `STRING` |  | Keywords such as a title, e.g. 'the lord of the rings' (query or author required) |
| `author` | `STRING` |  | Author name filter, e.g. 'Tolkien' (optional) |
| `language` | `STRING` |  | 3-letter MARC language code filter, e.g. 'eng', 'kor' (optional) |
| `maxResults` | `INTEGER` |  | Number of works to return (1-20, default 5) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `openlibrary.org`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Searches books on Open Library.
 *
 * GET https://openlibrary.org/search.json?q=...&author=...&limit=...&fields=...
 * Open Library asks clients to stay near 1 request per second and to use data dumps for bulk harvesting.
 */

const USER_AGENT =
  'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)';
const FIELDS =
  'key,title,author_name,first_publish_year,edition_count,isbn,cover_i,language,subject,number_of_pages_median';
const LANGUAGE_PATTERN = /^[a-z]{3}$/;

function boundedInteger(value, name, fallback, min, max) {
  if (value == null || value === '') return fallback;
  const number = Number(value);
  if (!Number.isInteger(number) || number < min || number > max) {
    throw new Error(
      name + ' must be an integer between ' + min + ' and ' + max
    );
  }
  return number;
}

function present(value) {
  return value != null && String(value).trim() !== '';
}

if (!present(query) && !present(author))
  throw new Error('query or author is required');
const limit = boundedInteger(maxResults, 'maxResults', 5, 1, 20);

const params = new URLSearchParams();
if (present(query)) params.set('q', String(query).trim());
if (present(author)) params.set('author', String(author).trim());
if (present(language)) {
  const code = String(language).trim().toLowerCase();
  if (!LANGUAGE_PATTERN.test(code))
    throw new Error(
      "language must be a 3-letter MARC code such as 'eng', 'kor' or 'fre'"
    );
  params.set('language', code);
}
params.set('limit', String(limit));
params.set('fields', FIELDS);

const resp = await fetch(
  'https://openlibrary.org/search.json?' + params.toString(),
  {
    headers: { Accept: 'application/json', 'User-Agent': USER_AGENT },
    maxLength: 5_000_000,
  }
);
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 500),
  };

const data = resp.json();
return {
  total: data.numFound == null ? null : data.numFound,
  results: (data.docs || []).map((doc) => ({
    key: doc.key,
    title: doc.title,
    authors: (doc.author_name || []).slice(0, 5).map(String),
    firstPublishYear:
      doc.first_publish_year == null ? null : doc.first_publish_year,
    editionCount: doc.edition_count == null ? null : doc.edition_count,
    isbns: (doc.isbn || []).slice(0, 3).map(String),
    languages: (doc.language || []).slice(0, 5).map(String),
    subjects: (doc.subject || []).slice(0, 5).map(String),
    pages:
      doc.number_of_pages_median == null ? null : doc.number_of_pages_median,
    coverUrl: doc.cover_i
      ? 'https://covers.openlibrary.org/b/id/' + doc.cover_i + '-M.jpg'
      : null,
    url: 'https://openlibrary.org' + doc.key,
  })),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="getBookByIsbn" data-tool-id="getBookByIsbn" data-tool-title="getBookByIsbn" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

No key required; Open Library asks clients to stay near 1 request per second and not to harvest in bulk.

Returns: { isbn, title, subtitle, authors, publishers, publishDate, pages, subjects, isbn10, isbn13, coverUrl, url }. If Open Library has no record, returns { found: false, isbn }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `isbn` | `STRING` | ✓ | ISBN-10 or ISBN-13, hyphens allowed, e.g. '978-0-14-032872-1' |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `openlibrary.org`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Looks up one book edition on Open Library by ISBN-10 or ISBN-13.
 *
 * GET https://openlibrary.org/api/books?bibkeys=ISBN:{isbn}&format=json&jscmd=data
 * The ISBN check digit is validated before any request is sent.
 */

const USER_AGENT =
  'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)';

function isValidIsbn10(digits) {
  if (!/^\d{9}[\dX]$/.test(digits)) return false;
  let sum = 0;
  for (let i = 0; i < 10; i++) {
    const value = digits[i] === 'X' ? 10 : Number(digits[i]);
    sum += value * (10 - i);
  }
  return sum % 11 === 0;
}

function isValidIsbn13(digits) {
  if (!/^\d{13}$/.test(digits)) return false;
  let sum = 0;
  for (let i = 0; i < 12; i++) sum += Number(digits[i]) * (i % 2 === 0 ? 1 : 3);
  return (10 - (sum % 10)) % 10 === Number(digits[12]);
}

function names(list) {
  return (list || []).map((entry) => entry.name).filter(Boolean);
}

function https(url) {
  return url ? String(url).replace(/^http:\/\//, 'https://') : null;
}

if (isbn == null || String(isbn).trim() === '')
  throw new Error('isbn is required');
const digits = String(isbn)
  .toUpperCase()
  .replace(/^ISBN[:\s]*/, '')
  .replace(/[\s-]/g, '');
if (!isValidIsbn10(digits) && !isValidIsbn13(digits))
  throw new Error(
    'isbn is not a valid ISBN-10 or ISBN-13 (check digit mismatch): ' + isbn
  );

const bibKey = 'ISBN:' + digits;
const resp = await fetch(
  'https://openlibrary.org/api/books?format=json&jscmd=data&bibkeys=' +
    encodeURIComponent(bibKey),
  {
    headers: { Accept: 'application/json', 'User-Agent': USER_AGENT },
    maxLength: 2_000_000,
  }
);
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 500),
  };

const book = resp.json()[bibKey];
if (!book) return { found: false, isbn: digits };
const identifiers = book.identifiers || {};
return {
  isbn: digits,
  title: book.title,
  subtitle: book.subtitle || null,
  authors: names(book.authors),
  publishers: names(book.publishers),
  publishDate: book.publish_date || null,
  pages: book.number_of_pages == null ? null : book.number_of_pages,
  subjects: names(book.subjects).slice(0, 10),
  isbn10: (identifiers.isbn_10 || []).map(String),
  isbn13: (identifiers.isbn_13 || []).map(String),
  coverUrl: book.cover
    ? https(book.cover.medium || book.cover.large || book.cover.small)
    : null,
  url: https(book.url),
};
```

</details>

</div>
</div>

</div>

## Scholarly and medical literature { #scholarly-and-medical }

Papers, preprints and authors (OpenAlex, Crossref, Semantic Scholar, arXiv), biomedicine (PubMed, ClinicalTrials.gov) and drug information (openFDA). Present medical results as information, not advice.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="searchScholarlyWorks" data-tool-id="searchScholarlyWorks" data-tool-title="searchScholarlyWorks" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Abstracts are rebuilt from OpenAlex's inverted index and clipped to 800 characters. OpenAlex data is CC0.

Returns: { total, results: [{ id, doi, title, year, type, citedBy, authors, venue, isOpenAccess, openAccessUrl, abstract }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `query` | `STRING` | ✓ | Search keywords matched against title, abstract and full text, e.g. 'retrieval augmented generation' |
| `maxResults` | `INTEGER` |  | Number of works to return (1-25, default 5) |
| `fromYear` | `INTEGER` |  | Only works published in or after this year, e.g. 2020 (optional) |
| `openAccessOnly` | `BOOLEAN` |  | true to return only open access works (optional) |
| `sort` | `STRING` |  | relevance (default) \| cited (most cited first) \| newest |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.openalex.org`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Searches scholarly works in OpenAlex.
 *
 * GET https://api.openalex.org/works?search=...&per_page=...&select=...
 * No key: casual use is free (about 10 requests per second, shared daily budget per IP).
 */

const USER_AGENT =
  'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)';
const SORT_KEYS = {
  relevance: null,
  cited: 'cited_by_count:desc',
  newest: 'publication_date:desc',
};

function boundedInteger(value, name, fallback, min, max) {
  if (value == null || value === '') return fallback;
  const number = Number(value);
  if (!Number.isInteger(number) || number < min || number > max) {
    throw new Error(
      name + ' must be an integer between ' + min + ' and ' + max
    );
  }
  return number;
}

function rebuildAbstract(invertedIndex, maxChars) {
  if (!invertedIndex) return null;
  const words = [];
  for (const word of Object.keys(invertedIndex)) {
    for (const position of invertedIndex[word]) words[position] = word;
  }
  const text = words.filter((word) => word != null).join(' ');
  return text.length <= maxChars ? text : text.slice(0, maxChars) + '...';
}

if (query == null || String(query).trim() === '')
  throw new Error('query is required');
const limit = boundedInteger(maxResults, 'maxResults', 5, 1, 25);
const sortKey = sort == null || sort === '' ? 'relevance' : String(sort);
if (!Object.hasOwn(SORT_KEYS, sortKey))
  throw new Error('sort must be one of: relevance, cited, newest');

const filters = [];
if (fromYear != null && fromYear !== '') {
  const year = boundedInteger(fromYear, 'fromYear', null, 1000, 2100);
  filters.push('from_publication_date:' + year + '-01-01');
}
if (openAccessOnly === true) filters.push('is_oa:true');

const params = new URLSearchParams();
params.set('search', String(query).trim());
params.set('per_page', String(limit));
params.set(
  'select',
  'id,doi,display_name,publication_year,type,cited_by_count,authorships,primary_location,open_access,abstract_inverted_index'
);
if (filters.length > 0) params.set('filter', filters.join(','));
if (SORT_KEYS[sortKey]) params.set('sort', SORT_KEYS[sortKey]);

const resp = await fetch(
  'https://api.openalex.org/works?' + params.toString(),
  {
    headers: { Accept: 'application/json', 'User-Agent': USER_AGENT },
    maxLength: 5_000_000,
  }
);
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 500),
  };

const data = resp.json();
return {
  total: data.meta ? data.meta.count : null,
  results: (data.results || []).map((work) => ({
    id: work.id,
    doi: work.doi || null,
    title: work.display_name,
    year: work.publication_year,
    type: work.type,
    citedBy: work.cited_by_count,
    authors: (work.authorships || [])
      .slice(0, 10)
      .map((authorship) => authorship.author && authorship.author.display_name),
    venue:
      (work.primary_location &&
        work.primary_location.source &&
        work.primary_location.source.display_name) ||
      null,
    isOpenAccess: Boolean(work.open_access && work.open_access.is_oa),
    openAccessUrl: (work.open_access && work.open_access.oa_url) || null,
    abstract: rebuildAbstract(work.abstract_inverted_index, 800),
  })),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="getAuthorProfile" data-tool-id="getAuthorProfile" data-tool-title="getAuthorProfile" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

A name returns the best match plus up to 4 other candidates for disambiguation. No key required; keyless requests share a small daily budget per IP.

Returns: { id, orcid, name, worksCount, citedByCount, hIndex, i10Index, institutions: [{ name, country }], topTopics, recentYears: [{ year, works, citations }], otherMatches?: [{ id, name, worksCount, institution }] }. If nothing matches, returns { found: false, author }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `author` | `STRING` | ✓ | OpenAlex author ID, ORCID, or a person's name, e.g. 'Yoshua Bengio' |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.openalex.org`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Looks up an author profile in OpenAlex by OpenAlex ID, ORCID, or name.
 *
 * GET https://api.openalex.org/authors/{id}            (A123..., or orcid:0000-...)
 * GET https://api.openalex.org/authors?search={name}   (best match plus other candidates)
 */

const USER_AGENT =
  'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)';
const OPENALEX_ID = /^(?:https:\/\/openalex\.org\/)?(A\d+)$/i;
const ORCID = /^(?:https:\/\/orcid\.org\/)?(\d{4}-\d{4}-\d{4}-\d{3}[\dX])$/i;

function institutionsOf(record) {
  return (record.last_known_institutions || [])
    .slice(0, 5)
    .map((institution) => ({
      name: institution.display_name,
      country: institution.country_code || null,
    }));
}

function profileOf(record) {
  const stats = record.summary_stats || {};
  const counts = record.counts_by_year || [];
  return {
    id: record.id,
    orcid: record.orcid || null,
    name: record.display_name,
    worksCount: record.works_count,
    citedByCount: record.cited_by_count,
    hIndex: stats.h_index == null ? null : stats.h_index,
    i10Index: stats.i10_index == null ? null : stats.i10_index,
    institutions: institutionsOf(record),
    topTopics: (record.topics || [])
      .slice(0, 5)
      .map((topic) => topic.display_name),
    recentYears: counts
      .slice()
      .sort((left, right) => right.year - left.year)
      .slice(0, 5)
      .map((entry) => ({
        year: entry.year,
        works: entry.works_count,
        citations: entry.cited_by_count,
      })),
  };
}

async function getJson(url) {
  const resp = await fetch(url, {
    headers: { Accept: 'application/json', 'User-Agent': USER_AGENT },
    maxLength: 3_000_000,
  });
  return resp;
}

if (author == null || String(author).trim() === '')
  throw new Error('author is required (OpenAlex ID, ORCID, or name)');
const input = String(author).trim();
const idMatch = input.match(OPENALEX_ID);
const orcidMatch = input.match(ORCID);

if (idMatch || orcidMatch) {
  const key = idMatch
    ? idMatch[1].toUpperCase()
    : 'orcid:' + orcidMatch[1].toUpperCase();
  const resp = await getJson('https://api.openalex.org/authors/' + key);
  if (resp.status === 404) return { found: false, author: input };
  if (!resp.ok)
    return {
      success: false,
      status: resp.status,
      message: String(resp.text()).slice(0, 500),
    };
  return profileOf(resp.json());
}

const params = new URLSearchParams();
params.set('search', input);
params.set('per_page', '5');
const resp = await getJson(
  'https://api.openalex.org/authors?' + params.toString()
);
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 500),
  };

const candidates = resp.json().results || [];
if (candidates.length === 0) return { found: false, author: input };
const profile = profileOf(candidates[0]);
profile.otherMatches = candidates.slice(1).map((candidate) => ({
  id: candidate.id,
  name: candidate.display_name,
  worksCount: candidate.works_count,
  institution: (institutionsOf(candidate)[0] || {}).name || null,
}));
return profile;
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="resolveDoi" data-tool-id="resolveDoi" data-tool-title="resolveDoi" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Accepts '10.xxxx/...', 'doi:10.xxxx/...' or a doi.org URL. No key required; the Crossref public pool allows a few requests per second, and no email or other personal data is sent.

Returns: { doi, title, subtitle, authors, containerTitle, publisher, type, published, volume, issue, page, citedByCount, referenceCount, issn, subjects, license, url, abstract }. If the DOI is unknown to Crossref, returns { found: false, doi }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `doi` | `STRING` | ✓ | DOI to resolve, e.g. '10.1038/nature14539' or 'https://doi.org/10.1038/nature14539' |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.crossref.org`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Resolves a DOI to its Crossref metadata record.
 *
 * GET https://api.crossref.org/works/{doi}
 * Public pool, no key. No mailto or other personal data is sent.
 */

const USER_AGENT =
  'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)';
const DOI_PATTERN = /^10\.\d{4,9}\/\S+$/;

function normalizeDoi(raw) {
  return String(raw)
    .trim()
    .replace(/^https?:\/\/(dx\.)?doi\.org\//i, '')
    .replace(/^doi:\s*/i, '');
}

function dateOf(dateField) {
  const parts =
    dateField && dateField['date-parts'] && dateField['date-parts'][0];
  if (!parts || parts[0] == null) return null;
  return [parts[0], parts[1], parts[2]]
    .filter((part) => part != null)
    .map((part, index) =>
      index === 0 ? String(part) : String(part).padStart(2, '0')
    )
    .join('-');
}

function plainText(markup, maxChars) {
  if (!markup) return null;
  const text = String(markup)
    .replace(/<[^>]+>/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
  return text.length <= maxChars ? text : text.slice(0, maxChars) + '...';
}

function first(list) {
  return list && list.length > 0 ? list[0] : null;
}

if (doi == null || String(doi).trim() === '')
  throw new Error('doi is required');
const normalized = normalizeDoi(doi);
if (!DOI_PATTERN.test(normalized))
  throw new Error('doi must look like 10.1234/abc (got: ' + normalized + ')');

const resp = await fetch(
  'https://api.crossref.org/works/' + encodeURIComponent(normalized),
  {
    headers: { Accept: 'application/json', 'User-Agent': USER_AGENT },
    maxLength: 5_000_000,
  }
);
if (resp.status === 404) return { found: false, doi: normalized };
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 500),
  };

const work = resp.json().message || {};
const license = first(work.license);
return {
  doi: work.DOI,
  title: first(work.title),
  subtitle: first(work.subtitle),
  authors: (work.author || [])
    .slice(0, 25)
    .map(
      (person) =>
        person.name || [person.given, person.family].filter(Boolean).join(' ')
    ),
  containerTitle: first(work['container-title']),
  publisher: work.publisher || null,
  type: work.type || null,
  published: dateOf(work.published || work.issued),
  volume: work.volume || null,
  issue: work.issue || null,
  page: work.page || null,
  citedByCount:
    work['is-referenced-by-count'] == null
      ? null
      : work['is-referenced-by-count'],
  referenceCount:
    work['references-count'] == null ? null : work['references-count'],
  issn: (work.ISSN || []).map(String),
  subjects: (work.subject || []).map(String),
  license: license ? license.URL : null,
  url: work.URL || 'https://doi.org/' + normalized,
  abstract: plainText(work.abstract, 1500),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="searchCrossref" data-tool-id="searchCrossref" data-tool-title="searchCrossref" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

No key required; the Crossref public pool allows a few requests per second, and no email or other personal data is sent.

Returns: { total, results: [{ doi, title, authors, published, containerTitle, type, publisher, citedByCount, url }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `query` | `STRING` | ✓ | Bibliographic search text, e.g. 'deep learning LeCun' |
| `maxResults` | `INTEGER` |  | Number of records to return (1-20, default 5) |
| `fromYear` | `INTEGER` |  | Only records published in or after this year (optional) |
| `workType` | `STRING` |  | Crossref type filter such as journal-article, book-chapter, proceedings-article (optional) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.crossref.org`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Searches Crossref works by bibliographic query.
 *
 * GET https://api.crossref.org/works?query=...&rows=...&select=...&filter=...
 * Public pool, no key. No mailto or other personal data is sent.
 */

const USER_AGENT =
  'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)';
const TYPE_PATTERN = /^[a-z][a-z-]{1,40}$/;

function boundedInteger(value, name, fallback, min, max) {
  if (value == null || value === '') return fallback;
  const number = Number(value);
  if (!Number.isInteger(number) || number < min || number > max) {
    throw new Error(
      name + ' must be an integer between ' + min + ' and ' + max
    );
  }
  return number;
}

function dateOf(dateField) {
  const parts =
    dateField && dateField['date-parts'] && dateField['date-parts'][0];
  if (!parts || parts[0] == null) return null;
  return [parts[0], parts[1], parts[2]]
    .filter((part) => part != null)
    .map((part, index) =>
      index === 0 ? String(part) : String(part).padStart(2, '0')
    )
    .join('-');
}

function first(list) {
  return list && list.length > 0 ? list[0] : null;
}

if (query == null || String(query).trim() === '')
  throw new Error('query is required');
const rows = boundedInteger(maxResults, 'maxResults', 5, 1, 20);

const filters = [];
if (fromYear != null && fromYear !== '') {
  filters.push(
    'from-pub-date:' + boundedInteger(fromYear, 'fromYear', null, 1000, 2100)
  );
}
if (workType != null && workType !== '') {
  if (!TYPE_PATTERN.test(String(workType)))
    throw new Error(
      'workType must be a Crossref type id such as journal-article or book-chapter'
    );
  filters.push('type:' + workType);
}

const params = new URLSearchParams();
params.set('query', String(query).trim());
params.set('rows', String(rows));
params.set(
  'select',
  'DOI,title,author,issued,container-title,type,is-referenced-by-count,publisher,URL'
);
if (filters.length > 0) params.set('filter', filters.join(','));

const resp = await fetch(
  'https://api.crossref.org/works?' + params.toString(),
  {
    headers: { Accept: 'application/json', 'User-Agent': USER_AGENT },
    maxLength: 5_000_000,
  }
);
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 500),
  };

const message = resp.json().message || {};
return {
  total: message['total-results'] == null ? null : message['total-results'],
  results: (message.items || []).map((item) => ({
    doi: item.DOI,
    title: first(item.title),
    authors: (item.author || [])
      .slice(0, 10)
      .map(
        (person) =>
          person.name || [person.given, person.family].filter(Boolean).join(' ')
      ),
    published: dateOf(item.issued),
    containerTitle: first(item['container-title']),
    type: item.type || null,
    publisher: item.publisher || null,
    citedByCount:
      item['is-referenced-by-count'] == null
        ? null
        : item['is-referenced-by-count'],
    url: item.URL || 'https://doi.org/' + item.DOI,
  })),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="getPaperCitations" data-tool-id="getPaperCitations" data-tool-title="getPaperCitations" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Keyless: all anonymous clients share one rate limit, so a 429 response (returned as success: false) is common under load.

Returns: { paperId, offset, next, citations: [{ paperId, title, year, venue, authors, citationCount, isInfluential, doi, url }] }. `next` is the offset of the following page (null at the end). If the paper is unknown, returns { found: false, paperId }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `paperId` | `STRING` | ✓ | Paper identifier, e.g. 'ARXIV:2005.11401' or '10.1038/nature14539' |
| `maxResults` | `INTEGER` |  | Number of citing papers to return (1-100, default 10) |
| `offset` | `INTEGER` |  | Start offset for paging (default 0) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.semanticscholar.org`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Lists papers that cite a given paper, from the Semantic Scholar Academic Graph.
 *
 * GET https://api.semanticscholar.org/graph/v1/paper/{paperId}/citations?fields=...&limit=...&offset=...
 * Keyless requests share one rate limit with all anonymous users, so 429 responses are common.
 */

const USER_AGENT =
  'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)';
const PREFIXED_ID = /^(DOI|ARXIV|CorpusId|PMID|PMCID|MAG|ACL|URL):\S+$/i;
const SHA_ID = /^[0-9a-f]{40}$/i;

function boundedInteger(value, name, fallback, min, max) {
  if (value == null || value === '') return fallback;
  const number = Number(value);
  if (!Number.isInteger(number) || number < min || number > max) {
    throw new Error(
      name + ' must be an integer between ' + min + ' and ' + max
    );
  }
  return number;
}

function normalizePaperId(raw) {
  const value = String(raw)
    .trim()
    .replace(/^https?:\/\/(dx\.)?doi\.org\//i, '');
  if (/^10\.\d{4,9}\/\S+$/.test(value)) return 'DOI:' + value;
  if (SHA_ID.test(value) || PREFIXED_ID.test(value)) return value;
  throw new Error(
    'paperId must be a Semantic Scholar id, a bare DOI, or prefixed like DOI:, ARXIV:, CorpusId:, PMID:'
  );
}

if (paperId == null || String(paperId).trim() === '')
  throw new Error('paperId is required');
const id = normalizePaperId(paperId);
const limit = boundedInteger(maxResults, 'maxResults', 10, 1, 100);
const start = boundedInteger(offset, 'offset', 0, 0, 9999);

const params = new URLSearchParams();
params.set(
  'fields',
  'title,year,venue,authors,citationCount,externalIds,url,isInfluential'
);
params.set('limit', String(limit));
params.set('offset', String(start));

const path = encodeURIComponent(id).replace(/%3A/gi, ':').replace(/%2F/gi, '/');
const resp = await fetch(
  'https://api.semanticscholar.org/graph/v1/paper/' +
    path +
    '/citations?' +
    params.toString(),
  {
    headers: { Accept: 'application/json', 'User-Agent': USER_AGENT },
    maxLength: 5_000_000,
  }
);
if (resp.status === 404) return { found: false, paperId: id };
if (resp.status === 429) {
  return {
    success: false,
    status: 429,
    message:
      'Semantic Scholar shared anonymous rate limit reached; retry after a short wait.',
  };
}
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 500),
  };

const data = resp.json();
return {
  paperId: id,
  offset: data.offset == null ? start : data.offset,
  next: data.next == null ? null : data.next,
  citations: (data.data || []).map((entry) => {
    const paper = entry.citingPaper || {};
    const ids = paper.externalIds || {};
    return {
      paperId: paper.paperId || null,
      title: paper.title || null,
      year: paper.year == null ? null : paper.year,
      venue: paper.venue || null,
      authors: (paper.authors || []).slice(0, 10).map((person) => person.name),
      citationCount: paper.citationCount == null ? null : paper.citationCount,
      isInfluential: Boolean(entry.isInfluential),
      doi: ids.DOI || null,
      url: paper.url || null,
    };
  }),
};
```

</details>

</div>
</div>

<div class="tcg-card t-arxiv tcg-card--clickable" id="searchArxiv" data-tool-id="searchArxiv" data-tool-title="searchArxiv" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns up to `max` entries, each: { id, title, summary, authors, published, updated, primaryCategory, pdfUrl, abstractUrl }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `query` | `STRING` | ✓ | Search query (arXiv search_query syntax, e.g. 'all:transformer') |
| `max` | `INTEGER` |  | Max results (1-50, default 5) |
| `sortBy` | `STRING` |  | relevance \| lastUpdatedDate \| submittedDate |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `export.arxiv.org`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * arXiv search via the public Atom-feed API.
 *
 * GET http://export.arxiv.org/api/query?search_query={query}&max_results={n}
 *
 * The response is XML (Atom). We parse it via safety.parser.xml and project
 * each <entry> to a compact object.
 */

if (query == null || query === '') throw new Error('query required');
const n = Number.isInteger(max) && max > 0 && max <= 50 ? max : 5;
const so =
  sortBy === 'lastUpdatedDate' || sortBy === 'submittedDate'
    ? sortBy
    : 'relevance';

const url =
  'http://export.arxiv.org/api/query' +
  '?search_query=' +
  encodeURIComponent(query) +
  '&max_results=' +
  n +
  '&sortBy=' +
  so +
  '&sortOrder=descending';

const resp = await fetch(url, {
  headers: { Accept: 'application/atom+xml' },
  maxLength: 5_000_000,
});
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };

const root = safety.parser.xml(resp.text());

// `root.children` is a list of {tag, attrs, text, children}. We pick <entry> nodes.
function pickChild(node, tag) {
  for (const c of node.children || []) if (c.tag === tag) return c;
  return null;
}
function pickAllChildren(node, tag) {
  const out = [];
  for (const c of node.children || []) if (c.tag === tag) out.push(c);
  return out;
}

// Abstracts run 1-2k chars each; clip so a page of papers stays compact in the chat context.
const clip = (text, max) => {
  const s = String(text == null ? '' : text);
  return s.length <= max
    ? s
    : s.slice(0, max) +
        '\n...[truncated ' +
        (s.length - max) +
        ' of ' +
        s.length +
        ' chars]';
};

const entries = pickAllChildren(root, 'entry');
return entries.map((e) => {
  const idNode = pickChild(e, 'id');
  const titleNode = pickChild(e, 'title');
  const summaryNode = pickChild(e, 'summary');
  const pubNode = pickChild(e, 'published');
  const updNode = pickChild(e, 'updated');
  const catNode = pickChild(e, 'primary_category') || pickChild(e, 'category');
  const links = pickAllChildren(e, 'link');
  const authors = pickAllChildren(e, 'author')
    .map((a) => {
      const n = pickChild(a, 'name');
      return n ? n.text : null;
    })
    .filter(Boolean);
  let pdfUrl = null,
    abs = null;
  for (const l of links) {
    const attrs = l.attrs || {};
    if (attrs.title === 'pdf') pdfUrl = attrs.href;
    if (attrs.rel === 'alternate') abs = attrs.href;
  }
  return {
    id: idNode && idNode.text,
    title: titleNode && titleNode.text.replace(/\s+/g, ' ').trim(),
    summary:
      summaryNode && clip(summaryNode.text.replace(/\s+/g, ' ').trim(), 1500),
    authors,
    published: pubNode && pubNode.text,
    updated: updNode && updNode.text,
    primaryCategory: catNode && catNode.attrs && catNode.attrs.term,
    pdfUrl,
    abstractUrl: abs,
  };
});
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="searchPubMed" data-tool-id="searchPubMed" data-tool-title="searchPubMed" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Accepts PubMed query syntax such as field tags ([ti], [au], [mh]) and boolean operators. No key required; NCBI limits keyless use to 3 requests per second per IP. The tool identifies itself by tool name only, with no email.

Returns: { total, results: [{ pmid, title, journal, pubDate, authors, doi, publicationTypes, url }] }. Author lists longer than six keep the first six names and end with an 'et al.' entry.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `query` | `STRING` | ✓ | PubMed search query, e.g. 'crispr sickle cell' or 'Frangoul H[au]' |
| `maxResults` | `INTEGER` |  | Number of records to return (1-20, default 5) |
| `sort` | `STRING` |  | relevance (default) \| date (newest first) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `eutils.ncbi.nlm.nih.gov`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Searches PubMed citations through NCBI E-utilities.
 *
 * 1) GET https://eutils.ncbi.nlm.nih.gov/entrez/eutils/esearch.fcgi?db=pubmed&term=...&retmode=json
 * 2) GET https://eutils.ncbi.nlm.nih.gov/entrez/eutils/esummary.fcgi?db=pubmed&id=...&retmode=json
 * Keyless use is limited to 3 requests per second per IP; only the tool name is sent, never an email.
 */

const EUTILS = 'https://eutils.ncbi.nlm.nih.gov/entrez/eutils/';
const SORT_KEYS = { relevance: 'relevance', date: 'pub_date' };

function boundedInteger(value, name, fallback, min, max) {
  if (value == null || value === '') return fallback;
  const number = Number(value);
  if (!Number.isInteger(number) || number < min || number > max) {
    throw new Error(
      name + ' must be an integer between ' + min + ' and ' + max
    );
  }
  return number;
}

async function getJson(endpoint, params) {
  params.set('db', 'pubmed');
  params.set('retmode', 'json');
  params.set('tool', 'spring-ai-playground');
  return fetch(EUTILS + endpoint + '?' + params.toString(), {
    headers: { Accept: 'application/json' },
    maxLength: 5_000_000,
  });
}

function doiOf(summary) {
  const doiEntry = (summary.articleids || []).find(
    (entry) => entry.idtype === 'doi'
  );
  return doiEntry ? doiEntry.value : null;
}

if (query == null || String(query).trim() === '')
  throw new Error('query is required');
const limit = boundedInteger(maxResults, 'maxResults', 5, 1, 20);
const sortKey = sort == null || sort === '' ? 'relevance' : String(sort);
if (!Object.hasOwn(SORT_KEYS, sortKey))
  throw new Error('sort must be one of: relevance, date');

const searchParams = new URLSearchParams();
searchParams.set('term', String(query).trim());
searchParams.set('retmax', String(limit));
searchParams.set('sort', SORT_KEYS[sortKey]);
const searchResp = await getJson('esearch.fcgi', searchParams);
if (!searchResp.ok)
  return {
    success: false,
    status: searchResp.status,
    message: String(searchResp.text()).slice(0, 500),
  };

const searchResult = searchResp.json().esearchresult || {};
const ids = (searchResult.idlist || []).map(String);
const total = searchResult.count == null ? 0 : Number(searchResult.count);
if (ids.length === 0) return { total, results: [] };

const summaryParams = new URLSearchParams();
summaryParams.set('id', ids.join(','));
const summaryResp = await getJson('esummary.fcgi', summaryParams);
if (!summaryResp.ok)
  return {
    success: false,
    status: summaryResp.status,
    message: String(summaryResp.text()).slice(0, 500),
  };

const summaries = summaryResp.json().result || {};
return {
  total,
  results: ids
    .map((id) => summaries[id])
    .filter((summary) => summary && !summary.error)
    .map((summary) => {
      const authors = (summary.authors || []).map((person) => person.name);
      return {
        pmid: String(summary.uid),
        title: summary.title,
        journal: summary.fulljournalname || summary.source || null,
        pubDate: summary.pubdate || null,
        authors:
          authors.length > 6 ? authors.slice(0, 6).concat(['et al.']) : authors,
        doi: doiOf(summary),
        publicationTypes: (summary.pubtype || []).map(String),
        url: 'https://pubmed.ncbi.nlm.nih.gov/' + summary.uid + '/',
      };
    }),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="getPubMedAbstract" data-tool-id="getPubMedAbstract" data-tool-title="getPubMedAbstract" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

No key required; NCBI limits keyless use to 3 requests per second per IP.

Returns: { pmid, title, journal, pubDate, authors, abstract, doi, keywords, meshTerms, url }. If the PMID does not exist, returns { found: false, pmid }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `pmid` | `STRING` | ✓ | PubMed ID, e.g. '33283989' |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `eutils.ncbi.nlm.nih.gov`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Fetches one PubMed record with its abstract through NCBI E-utilities efetch.
 *
 * GET https://eutils.ncbi.nlm.nih.gov/entrez/eutils/efetch.fcgi?db=pubmed&id={pmid}&retmode=xml
 * The DOCTYPE line and inline formatting tags are removed before safety.parser.xml parses the record.
 */

const INLINE_TAGS = /<\/?(i|b|u|sup|sub|em|strong|mml:[a-z]+)(\s[^>]*)?>/gi;

function child(node, tag) {
  return node
    ? (node.children || []).find((candidate) => candidate.tag === tag) || null
    : null;
}

function children(node, tag) {
  return node
    ? (node.children || []).filter((candidate) => candidate.tag === tag)
    : [];
}

function path(node, tags) {
  return tags.reduce((current, tag) => child(current, tag), node);
}

function textOf(node) {
  return node ? String(node.text).replace(/\s+/g, ' ').trim() : null;
}

function dateOf(pubDate) {
  if (!pubDate) return null;
  const medline = textOf(child(pubDate, 'MedlineDate'));
  if (medline) return medline;
  return (
    ['Year', 'Month', 'Day']
      .map((tag) => textOf(child(pubDate, tag)))
      .filter(Boolean)
      .join(' ') || null
  );
}

if (pmid == null || !/^\d{1,9}$/.test(String(pmid).trim()))
  throw new Error('pmid must be a numeric PubMed id such as 33283989');
const id = String(pmid).trim();

const resp = await fetch(
  'https://eutils.ncbi.nlm.nih.gov/entrez/eutils/efetch.fcgi?db=pubmed&retmode=xml&tool=spring-ai-playground&id=' +
    id,
  {
    headers: { Accept: 'application/xml' },
    maxLength: 5_000_000,
  }
);
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 500),
  };

const xml = String(resp.text())
  .replace(/<!DOCTYPE[^>]*>/i, '')
  .replace(INLINE_TAGS, '');
const root = safety.parser.xml(xml);
const articleNode = child(root, 'PubmedArticle');
if (!articleNode) return { found: false, pmid: id };

const citation = child(articleNode, 'MedlineCitation');
const article = child(citation, 'Article');
const abstractParts = children(child(article, 'Abstract'), 'AbstractText').map(
  (part) => {
    const label = part.attrs && part.attrs.Label;
    const text = textOf(part);
    return label ? label + ': ' + text : text;
  }
);
const doiNode = children(
  path(articleNode, ['PubmedData', 'ArticleIdList']),
  'ArticleId'
).find((node) => node.attrs && node.attrs.IdType === 'doi');

return {
  pmid: id,
  title: textOf(child(article, 'ArticleTitle')),
  journal: textOf(path(article, ['Journal', 'Title'])),
  pubDate: dateOf(path(article, ['Journal', 'JournalIssue', 'PubDate'])),
  authors: children(child(article, 'AuthorList'), 'Author').map((author) => {
    const collective = textOf(child(author, 'CollectiveName'));
    return (
      collective ||
      [textOf(child(author, 'ForeName')), textOf(child(author, 'LastName'))]
        .filter(Boolean)
        .join(' ')
    );
  }),
  abstract: abstractParts.length > 0 ? abstractParts.join('\n') : null,
  doi: doiNode ? textOf(doiNode) : null,
  keywords: children(child(citation, 'KeywordList'), 'Keyword').map(textOf),
  meshTerms: children(child(citation, 'MeshHeadingList'), 'MeshHeading')
    .slice(0, 15)
    .map((heading) => textOf(child(heading, 'DescriptorName'))),
  url: 'https://pubmed.ncbi.nlm.nih.gov/' + id + '/',
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="searchClinicalTrials" data-tool-id="searchClinicalTrials" data-tool-title="searchClinicalTrials" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

No key required. Registry data describes studies, not their results, and is not medical advice.

Returns: { total, nextPageToken, studies: [{ nctId, title, status, phases, studyType, conditions, interventions, sponsor, enrollment, startDate, primaryCompletionDate, countries, url }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `condition` | `STRING` |  | Condition or disease, e.g. 'sickle cell disease' (at least one of condition, intervention, term) |
| `intervention` | `STRING` |  | Drug, device or procedure name, e.g. 'hydroxyurea' (optional) |
| `term` | `STRING` |  | Other free-text terms such as a sponsor or location (optional) |
| `status` | `STRING` |  | Comma-separated overall status filter, e.g. 'RECRUITING,NOT\_YET\_RECRUITING' (optional) |
| `maxResults` | `INTEGER` |  | Number of studies to return (1-20, default 5) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `clinicaltrials.gov`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Searches registered clinical studies on ClinicalTrials.gov (API v2).
 *
 * GET https://clinicaltrials.gov/api/v2/studies?query.cond=...&query.intr=...&query.term=...&filter.overallStatus=...
 */

const STATUSES = [
  'ACTIVE_NOT_RECRUITING',
  'COMPLETED',
  'ENROLLING_BY_INVITATION',
  'NOT_YET_RECRUITING',
  'RECRUITING',
  'SUSPENDED',
  'TERMINATED',
  'WITHDRAWN',
  'AVAILABLE',
  'NO_LONGER_AVAILABLE',
  'TEMPORARILY_NOT_AVAILABLE',
  'APPROVED_FOR_MARKETING',
  'WITHHELD',
  'UNKNOWN',
];
const FIELDS =
  'NCTId,BriefTitle,OverallStatus,Phase,StudyType,Condition,InterventionName,LeadSponsorName,' +
  'EnrollmentCount,StartDate,PrimaryCompletionDate,LocationCountry';

function boundedInteger(value, name, fallback, min, max) {
  if (value == null || value === '') return fallback;
  const number = Number(value);
  if (!Number.isInteger(number) || number < min || number > max) {
    throw new Error(
      name + ' must be an integer between ' + min + ' and ' + max
    );
  }
  return number;
}

function present(value) {
  return value != null && String(value).trim() !== '';
}

if (!present(condition) && !present(intervention) && !present(term)) {
  throw new Error(
    'at least one of condition, intervention or term is required'
  );
}
const pageSize = boundedInteger(maxResults, 'maxResults', 5, 1, 20);

const params = new URLSearchParams();
if (present(condition)) params.set('query.cond', String(condition).trim());
if (present(intervention))
  params.set('query.intr', String(intervention).trim());
if (present(term)) params.set('query.term', String(term).trim());
if (present(status)) {
  const requested = String(status)
    .split(',')
    .map((entry) => entry.trim().toUpperCase())
    .filter(Boolean);
  const unknown = requested.filter((entry) => !STATUSES.includes(entry));
  if (unknown.length > 0)
    throw new Error(
      'unknown status ' + unknown.join(', ') + '; use: ' + STATUSES.join(', ')
    );
  params.set('filter.overallStatus', requested.join(','));
}
params.set('pageSize', String(pageSize));
params.set('countTotal', 'true');
params.set('format', 'json');
params.set('fields', FIELDS);

const resp = await fetch(
  'https://clinicaltrials.gov/api/v2/studies?' + params.toString(),
  {
    headers: { Accept: 'application/json' },
    maxLength: 5_000_000,
  }
);
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 500),
  };

const data = resp.json();
return {
  total: data.totalCount == null ? null : data.totalCount,
  nextPageToken: data.nextPageToken || null,
  studies: (data.studies || []).map((study) => {
    const protocol = study.protocolSection || {};
    const identification = protocol.identificationModule || {};
    const statusModule = protocol.statusModule || {};
    const design = protocol.designModule || {};
    const countries = ((protocol.contactsLocationsModule || {}).locations || [])
      .map((location) => location.country)
      .filter(Boolean);
    return {
      nctId: identification.nctId,
      title: identification.briefTitle || null,
      status: statusModule.overallStatus || null,
      phases: (design.phases || []).map(String),
      studyType: design.studyType || null,
      conditions: ((protocol.conditionsModule || {}).conditions || []).map(
        String
      ),
      interventions: (
        (protocol.armsInterventionsModule || {}).interventions || []
      ).map((entry) => entry.name),
      sponsor:
        ((protocol.sponsorCollaboratorsModule || {}).leadSponsor || {}).name ||
        null,
      enrollment:
        (design.enrollmentInfo || {}).count == null
          ? null
          : design.enrollmentInfo.count,
      startDate: (statusModule.startDateStruct || {}).date || null,
      primaryCompletionDate:
        (statusModule.primaryCompletionDateStruct || {}).date || null,
      countries: [...new Set(countries)].slice(0, 10),
      url: 'https://clinicaltrials.gov/study/' + identification.nctId,
    };
  }),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="getDrugLabel" data-tool-id="getDrugLabel" data-tool-title="getDrugLabel" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

No key required; keyless openFDA use is limited to 240 requests per minute and 1,000 per day per IP. openFDA data is unvalidated and is not medical advice.

Returns: { brandName, genericName, manufacturer, route, productType, effectiveTime, setId, matchingLabels, sections: { boxedWarning?, purpose?, activeIngredient?, indications?, dosage?, contraindications?, doNotUse?, warnings?, warningsAndCautions?, adverseReactions?, drugInteractions?, pregnancy? }, disclaimer }. If no label matches, returns { found: false, drug }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `drug` | `STRING` | ✓ | Brand or generic drug name, e.g. 'ibuprofen' or 'Advil' |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.fda.gov`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Looks up the FDA drug label (structured product labeling) for a drug name via openFDA.
 *
 * GET https://api.fda.gov/drug/label.json?search=openfda.generic_name:"x"+openfda.brand_name:"x"&limit=1
 * Keyless use: 240 requests per minute and 1,000 per day per IP.
 */

const SECTIONS = {
  boxedWarning: 'boxed_warning',
  purpose: 'purpose',
  activeIngredient: 'active_ingredient',
  indications: 'indications_and_usage',
  dosage: 'dosage_and_administration',
  contraindications: 'contraindications',
  doNotUse: 'do_not_use',
  warnings: 'warnings',
  warningsAndCautions: 'warnings_and_cautions',
  adverseReactions: 'adverse_reactions',
  drugInteractions: 'drug_interactions',
  pregnancy: 'pregnancy',
};
const DISCLAIMER =
  'openFDA data is unvalidated and is not medical advice; consult the official label and a clinician.';

function clip(list, maxChars) {
  if (!list || list.length === 0) return null;
  const text = String(list[0]).replace(/\s+/g, ' ').trim();
  return text.length <= maxChars ? text : text.slice(0, maxChars) + '...';
}

if (drug == null || String(drug).trim() === '')
  throw new Error('drug is required (brand or generic name)');
const name = String(drug).trim().replace(/["\\]/g, '');
if (name.length > 100) throw new Error('drug name is too long');

const search =
  'openfda.generic_name:"' + name + '" openfda.brand_name:"' + name + '"';
const resp = await fetch(
  'https://api.fda.gov/drug/label.json?limit=1&search=' +
    encodeURIComponent(search).replace(/%20/g, '+'),
  {
    headers: { Accept: 'application/json' },
    maxLength: 5_000_000,
  }
);
if (resp.status === 404) return { found: false, drug: name };
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 500),
  };

const data = resp.json();
const label = (data.results || [])[0];
if (!label) return { found: false, drug: name };
const openfda = label.openfda || {};
const sections = {};
for (const [key, field] of Object.entries(SECTIONS)) {
  const text = clip(label[field], 1500);
  if (text) sections[key] = text;
}
return {
  brandName: clip(openfda.brand_name, 200),
  genericName: clip(openfda.generic_name, 200),
  manufacturer: clip(openfda.manufacturer_name, 200),
  route: (openfda.route || []).map(String),
  productType: clip(openfda.product_type, 100),
  effectiveTime: label.effective_time || null,
  setId: label.set_id || null,
  matchingLabels:
    data.meta && data.meta.results ? data.meta.results.total : null,
  sections,
  disclaimer: DISCLAIMER,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="searchDrugAdverseEvents" data-tool-id="searchDrugAdverseEvents" data-tool-title="searchDrugAdverseEvents" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

No key required; keyless openFDA use is limited to 240 requests per minute and 1,000 per day per IP. FAERS reports are voluntary and unverified; a report does not show that the drug caused the reaction, and the data is not medical advice.

Returns: { drug, seriousOnly, lastUpdated, reactions: [{ reaction, reports }], disclaimer }. If no reports match, returns { found: false, drug, reactions: [] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `drug` | `STRING` | ✓ | Brand or generic drug name, e.g. 'ibuprofen' |
| `seriousOnly` | `BOOLEAN` |  | true to count only reports flagged serious (optional) |
| `maxResults` | `INTEGER` |  | Number of reactions to return (1-50, default 10) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.fda.gov`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Counts the most frequently reported adverse reactions for a drug in the FDA FAERS data via openFDA.
 *
 * GET https://api.fda.gov/drug/event.json?search=...&count=patient.reaction.reactionmeddrapt.exact&limit=...
 * Keyless use: 240 requests per minute and 1,000 per day per IP.
 */

const DISCLAIMER =
  'FAERS reports are voluntary and unverified; a report does not show that the drug caused the reaction. Not medical advice.';

function boundedInteger(value, name, fallback, min, max) {
  if (value == null || value === '') return fallback;
  const number = Number(value);
  if (!Number.isInteger(number) || number < min || number > max) {
    throw new Error(
      name + ' must be an integer between ' + min + ' and ' + max
    );
  }
  return number;
}

if (drug == null || String(drug).trim() === '')
  throw new Error('drug is required (brand or generic name)');
const name = String(drug).trim().replace(/["\\]/g, '');
if (name.length > 100) throw new Error('drug name is too long');
const limit = boundedInteger(maxResults, 'maxResults', 10, 1, 50);

const drugClause =
  '(patient.drug.openfda.generic_name:"' +
  name +
  '" patient.drug.openfda.brand_name:"' +
  name +
  '")';
const search =
  seriousOnly === true ? drugClause + ' AND serious:1' : drugClause;
const url =
  'https://api.fda.gov/drug/event.json?search=' +
  encodeURIComponent(search).replace(/%20/g, '+') +
  '&count=patient.reaction.reactionmeddrapt.exact&limit=' +
  limit;

const resp = await fetch(url, {
  headers: { Accept: 'application/json' },
  maxLength: 2_000_000,
});
if (resp.status === 404)
  return { found: false, drug: name, reactions: [], disclaimer: DISCLAIMER };
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 500),
  };

const data = resp.json();
return {
  drug: name,
  seriousOnly: seriousOnly === true,
  lastUpdated: (data.meta && data.meta.last_updated) || null,
  reactions: (data.results || []).map((entry) => ({
    reaction: entry.term,
    reports: entry.count,
  })),
  disclaimer: DISCLAIMER,
};
```

</details>

</div>
</div>

</div>

## Places and maps { #places-and-maps }

Turn an address into coordinates and back, plan a route, and look up countries, IP addresses, sunrise times and public holidays.

<div class="tcg-grid" markdown>

<div class="tcg-card t-osm tcg-card--clickable" id="geocodeAddress" data-tool-id="geocodeAddress" data-tool-title="geocodeAddress" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns up to `limit` matches: [{ displayName, latitude, longitude, country, city, type, importance }].

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `address` | `STRING` | ✓ | Address / place text (e.g. 'Seoul, South Korea' or 'Eiffel Tower, Paris') |
| `limit` | `INTEGER` |  | Max matches (1-10, default 3) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `nominatim.openstreetmap.org`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Forward geocoding via OpenStreetMap Nominatim.
 *
 * GET https://nominatim.openstreetmap.org/search?q={address}&format=json&limit={n}&addressdetails=1
 *
 * Honour OSM's policy: descriptive User-Agent, polite cadence (1 req/s).
 */

if (address == null || address === '') throw new Error('address required');
const n = Number.isInteger(limit) && limit > 0 && limit <= 10 ? limit : 3;

const url =
  'https://nominatim.openstreetmap.org/search' +
  '?q=' +
  encodeURIComponent(address) +
  '&format=json&limit=' +
  n +
  '&addressdetails=1';

const resp = await fetch(url, {
  headers: {
    Accept: 'application/json',
    'User-Agent':
      'spring-ai-playground/0.2 (contact: github.com/spring-ai-community/spring-ai-playground)',
  },
  maxLength: 5_000_000,
});
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };
return (resp.json() || []).map((r) => ({
  displayName: r.display_name,
  latitude: r.lat ? Number(r.lat) : null,
  longitude: r.lon ? Number(r.lon) : null,
  country: r.address && r.address.country,
  city: r.address && (r.address.city || r.address.town || r.address.village),
  type: r.type,
  importance: r.importance,
}));
```

</details>

</div>
</div>

<div class="tcg-card t-osm tcg-card--clickable" id="reverseGeocode" data-tool-id="reverseGeocode" data-tool-title="reverseGeocode" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns: { displayName, name, latitude, longitude, category, type, address: { houseNumber, road, suburb, city, county, state, postcode, country, countryCode }, osmType, osmId, attribution }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `latitude` | `NUMBER` | ✓ | Latitude in decimal degrees (-90 to 90), e.g. 37.5665 for Seoul |
| `longitude` | `NUMBER` | ✓ | Longitude in decimal degrees (-180 to 180), e.g. 126.978 for Seoul |
| `zoom` | `INTEGER` |  | Address detail level 3-18 (3 country, 10 city, 14 neighborhood, 18 building; default 18) |
| `language` | `STRING` |  | Preferred result language code, e.g. 'en' or 'ko' (default: local names) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `nominatim.openstreetmap.org`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const USER_AGENT =
  'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)';

function coordinate(value, name, limit) {
  if (value == null || value === '') throw new Error(name + ' is required');
  const number = Number(value);
  if (!Number.isFinite(number) || number < -limit || number > limit) {
    throw new Error(
      name + ' must be a number between -' + limit + ' and ' + limit
    );
  }
  return number;
}

const lat = coordinate(latitude, 'latitude', 90);
const lon = coordinate(longitude, 'longitude', 180);
const detail = zoom == null || zoom === '' ? 18 : Number(zoom);
if (!Number.isInteger(detail) || detail < 3 || detail > 18)
  throw new Error('zoom must be an integer between 3 and 18');
const lang = language == null ? '' : String(language).trim();
if (lang !== '' && !/^[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8})?$/.test(lang))
  throw new Error('language must be a language code such as en or ko');

let url =
  'https://nominatim.openstreetmap.org/reverse' +
  '?lat=' +
  lat +
  '&lon=' +
  lon +
  '&format=jsonv2&addressdetails=1&zoom=' +
  detail;
if (lang !== '') url += '&accept-language=' + encodeURIComponent(lang);

const resp = await fetch(url, {
  headers: { Accept: 'application/json', 'User-Agent': USER_AGENT },
  maxLength: 500_000,
});
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: resp.text().slice(0, 300),
  };
const place = JSON.parse(resp.text());
if (place.error) return { success: false, message: String(place.error) };

const address = place.address || {};
return {
  displayName: place.display_name,
  name: place.name || null,
  latitude: Number(place.lat),
  longitude: Number(place.lon),
  category: place.category || null,
  type: place.type || null,
  address: {
    houseNumber: address.house_number || null,
    road: address.road || null,
    suburb: address.suburb || address.quarter || address.neighbourhood || null,
    city:
      address.city ||
      address.town ||
      address.village ||
      address.municipality ||
      null,
    county: address.county || address.borough || null,
    state: address.state || address.province || null,
    postcode: address.postcode || null,
    country: address.country || null,
    countryCode: address.country_code
      ? String(address.country_code).toUpperCase()
      : null,
  },
  osmType: place.osm_type || null,
  osmId: place.osm_id || null,
  attribution: place.licence || 'Data © OpenStreetMap contributors, ODbL 1.0',
};
```

</details>

</div>
</div>

<div class="tcg-card t-osm tcg-card--clickable" id="getRoute" data-tool-id="getRoute" data-tool-title="getRoute" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Car routes use the OSRM demo server (router.project-osrm.org), foot and bike routes the FOSSGIS OSRM server (routing.openstreetmap.de). Both are demo servers: non-commercial use, at most 1 request per second, no uptime guarantee. Data © OpenStreetMap contributors, ODbL.

Returns: { profile, distanceMeters, durationSeconds, distanceKm, durationMinutes, summary, start: { lat, lng }, end: { lat, lng }, stepCount, steps: [{ instruction, distanceMeters, durationSeconds }], attribution }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `fromLatitude` | `NUMBER` | ✓ | Start latitude (-90 to 90) |
| `fromLongitude` | `NUMBER` | ✓ | Start longitude (-180 to 180) |
| `toLatitude` | `NUMBER` | ✓ | Destination latitude (-90 to 90) |
| `toLongitude` | `NUMBER` | ✓ | Destination longitude (-180 to 180) |
| `profile` | `STRING` |  | Travel mode: 'car' (default), 'foot' or 'bike' |
| `maxSteps` | `INTEGER` |  | Max turn-by-turn steps to include (0-100, default 20; 0 = summary only) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `router.project-osrm.org`, `routing.openstreetmap.de`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const USER_AGENT =
  'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)';
const ENDPOINTS = {
  car: 'https://router.project-osrm.org/route/v1/driving/',
  foot: 'https://routing.openstreetmap.de/routed-foot/route/v1/driving/',
  bike: 'https://routing.openstreetmap.de/routed-bike/route/v1/driving/',
};

function coordinate(value, name, limit) {
  if (value == null || value === '') throw new Error(name + ' is required');
  const number = Number(value);
  if (!Number.isFinite(number) || number < -limit || number > limit) {
    throw new Error(
      name + ' must be a number between -' + limit + ' and ' + limit
    );
  }
  return number;
}

const VERBS = {
  'new name': 'continue',
  notification: 'continue',
  'use lane': 'continue',
  'end of road': 'turn',
  fork: 'keep',
  'on ramp': 'take the ramp',
  'off ramp': 'take the exit',
  roundabout: 'enter the roundabout',
  rotary: 'enter the roundabout',
  'roundabout turn': 'turn',
  'exit roundabout': 'exit the roundabout',
  'exit rotary': 'exit the roundabout',
};

function instructionOf(step) {
  const maneuver = step.maneuver || {};
  const verb = VERBS[maneuver.type] || maneuver.type || 'continue';
  const direction =
    maneuver.type === 'arrive' || maneuver.type === 'depart'
      ? ''
      : maneuver.modifier || '';
  let text = direction ? verb + ' ' + direction : verb;
  if (
    Number.isInteger(maneuver.exit) &&
    ['roundabout', 'rotary', 'roundabout turn'].includes(maneuver.type)
  )
    text += ' and take exit ' + maneuver.exit;
  return step.name ? text + ' onto ' + step.name : text;
}

const startLat = coordinate(fromLatitude, 'fromLatitude', 90);
const startLon = coordinate(fromLongitude, 'fromLongitude', 180);
const endLat = coordinate(toLatitude, 'toLatitude', 90);
const endLon = coordinate(toLongitude, 'toLongitude', 180);
const mode =
  profile == null || profile === ''
    ? 'car'
    : String(profile).trim().toLowerCase();
if (!ENDPOINTS[mode])
  throw new Error('profile must be one of: car, foot, bike');
const stepLimit = maxSteps == null || maxSteps === '' ? 20 : Number(maxSteps);
if (!Number.isInteger(stepLimit) || stepLimit < 0 || stepLimit > 100)
  throw new Error('maxSteps must be an integer between 0 and 100');

const url =
  ENDPOINTS[mode] +
  startLon +
  ',' +
  startLat +
  ';' +
  endLon +
  ',' +
  endLat +
  '?overview=false&steps=' +
  (stepLimit > 0);

const resp = await fetch(url, {
  headers: { Accept: 'application/json', 'User-Agent': USER_AGENT },
  maxLength: 5_000_000,
});
const body = resp.text();
let data = null;
try {
  data = JSON.parse(body);
} catch (e) {
  data = null;
}
if (!resp.ok || !data || data.code !== 'Ok') {
  return {
    success: false,
    status: resp.status,
    message: (data && (data.message || data.code)) || body.slice(0, 300),
  };
}

const route = (data.routes || [])[0];
if (!route) return { success: false, message: 'no route found' };
const leg = (route.legs || [])[0] || {};
const allSteps = Array.isArray(leg.steps) ? leg.steps : [];

return {
  profile: mode,
  distanceMeters: Math.round(route.distance),
  durationSeconds: Math.round(route.duration),
  distanceKm: Math.round(route.distance / 100) / 10,
  durationMinutes: Math.round(route.duration / 6) / 10,
  summary: leg.summary || null,
  start: { lat: startLat, lng: startLon },
  end: { lat: endLat, lng: endLon },
  stepCount: allSteps.length,
  steps: allSteps.slice(0, stepLimit).map((step) => ({
    instruction: instructionOf(step),
    distanceMeters: Math.round(step.distance),
    durationSeconds: Math.round(step.duration),
  })),
  attribution: 'Routing © OSRM, data © OpenStreetMap contributors, ODbL 1.0',
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="getIpInfo" data-tool-id="getIpInfo" data-tool-title="getIpInfo" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns: { ip, city, region, country, countryName, latitude, longitude, timezone, asn, org, isp }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `ip` | `STRING` |  | IPv4 / IPv6 address (omit for the public IP of the machine running Playground) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `ipapi.co`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * IP geolocation lookup via ipapi.co (1000 free req/day, no key).
 *
 * GET https://ipapi.co/{ip}/json/
 *
 * If `ip` is omitted, ipapi resolves the caller's IP - useful for sanity-checking
 * what the playground's outbound IP looks like to the rest of the internet.
 */

const path = ip && ip !== '' ? encodeURIComponent(ip) + '/json/' : 'json/';
const resp = await fetch('https://ipapi.co/' + path, {
  headers: { Accept: 'application/json', 'User-Agent': 'spring-ai-playground' },
  maxLength: 500_000,
});
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };
const d = resp.json();
return {
  ip: d.ip,
  city: d.city,
  region: d.region,
  country: d.country_code,
  countryName: d.country_name,
  latitude: d.latitude,
  longitude: d.longitude,
  timezone: d.timezone,
  asn: d.asn,
  org: d.org,
  isp: d.org,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="getCountryInfo" data-tool-id="getCountryInfo" data-tool-title="getCountryInfo" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns an array of matches (capped at 10), each: { name, officialName, capital, region, subregion, area, languages, currencies, callingCode, flagEmoji, latlng }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `name` | `STRING` | ✓ | Country name (partial match - e.g. 'korea', 'germany') |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `cdn.jsdelivr.net`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Country metadata from the open mledoze/countries dataset, served by the jsDelivr CDN (no key).
 * (restcountries.com moved behind API keys in 2026, so the tool ships its own open data source.)
 *
 * GET https://cdn.jsdelivr.net/gh/mledoze/countries@master/countries.json
 *
 * Partial matches are supported (e.g. "korea" returns both Koreas); results are capped at 10.
 */

if (name == null || name === '') throw new Error('name required');
const resp = await fetch(
  'https://cdn.jsdelivr.net/gh/mledoze/countries@master/countries.json',
  {
    headers: { Accept: 'application/json' },
    maxLength: 5_000_000,
  }
);
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };

const needle = String(name).trim().toLowerCase();
const matches = (resp.json() || []).filter((c) => {
  const common = (c.name && c.name.common) || '';
  const official = (c.name && c.name.official) || '';
  return (
    common.toLowerCase().includes(needle) ||
    official.toLowerCase().includes(needle)
  );
});

return matches.slice(0, 10).map((c) => ({
  name: c.name && c.name.common,
  officialName: c.name && c.name.official,
  capital: c.capital,
  region: c.region,
  subregion: c.subregion,
  area: c.area,
  languages: c.languages ? Object.values(c.languages) : [],
  currencies: c.currencies ? Object.keys(c.currencies) : [],
  callingCode:
    c.idd && c.idd.root
      ? c.idd.root + ((c.idd.suffixes && c.idd.suffixes[0]) || '')
      : null,
  flagEmoji: c.flag,
  latlng: c.latlng,
}));
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="getSunriseSunset" data-tool-id="getSunriseSunset" data-tool-title="getSunriseSunset" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns: { sunrise, sunset, solarNoon, dayLength, civilTwilightBegin, civilTwilightEnd, timezone }. Times are ISO strings in the requested timezone; `dayLength` is in seconds.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `latitude` | `NUMBER` | ✓ | Latitude in decimal degrees |
| `longitude` | `NUMBER` | ✓ | Longitude in decimal degrees |
| `date` | `STRING` |  | ISO date (YYYY-MM-DD), defaults to today |
| `timezone` | `STRING` |  | IANA tz for the response (default 'UTC') |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.sunrise-sunset.org`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Sunrise / sunset times for a given location and date.
 *
 * GET https://api.sunrise-sunset.org/json?lat=..&lng=..&date=..&formatted=0
 *
 * Returns ISO timestamps (formatted=0 prevents the API from returning local
 * strings). We convert them into the requested IANA timezone.
 */

if (latitude == null || longitude == null)
  throw new Error('latitude/longitude required');
const lat = Number(latitude),
  lon = Number(longitude);
if (!Number.isFinite(lat) || !Number.isFinite(lon))
  throw new Error('latitude/longitude must be numeric');
const d = date && date !== '' ? date : 'today';
const tz = timezone && timezone !== '' ? timezone : 'UTC';

const url =
  'https://api.sunrise-sunset.org/json' +
  '?lat=' +
  lat +
  '&lng=' +
  lon +
  '&date=' +
  encodeURIComponent(d) +
  '&formatted=0';
const resp = await fetch(url, {
  headers: { Accept: 'application/json' },
  maxLength: 200_000,
});
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };
const j = resp.json();
if (j.status !== 'OK') return { success: false, status: j.status };

function inTz(iso) {
  if (!iso) return null;
  const dt = new Date(iso);
  const fmt = new Intl.DateTimeFormat('en-CA', {
    timeZone: tz,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false,
  });
  const parts = {};
  for (const p of fmt.formatToParts(dt)) parts[p.type] = p.value;
  return (
    parts.year +
    '-' +
    parts.month +
    '-' +
    parts.day +
    'T' +
    (parts.hour === '24' ? '00' : parts.hour) +
    ':' +
    parts.minute +
    ':' +
    parts.second
  );
}

const r = j.results || {};
return {
  sunrise: inTz(r.sunrise),
  sunset: inTz(r.sunset),
  solarNoon: inTz(r.solar_noon),
  dayLength: r.day_length,
  civilTwilightBegin: inTz(r.civil_twilight_begin),
  civilTwilightEnd: inTz(r.civil_twilight_end),
  timezone: tz,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="getPublicHolidays" data-tool-id="getPublicHolidays" data-tool-title="getPublicHolidays" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns: [{ date, localName, name, fixed, global, types }]. Country codes are 2-letter ISO 3166-1 alpha-2 (KR / US / JP / GB / DE / FR / IT / ES / CN / ...).

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `year` | `INTEGER` | ✓ | Calendar year (e.g. 2026) |
| `countryCode` | `STRING` |  | 2-letter ISO country code (default 'KR') |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `date.nager.at`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Public holidays via Nager.Date (no auth, free).
 *
 * GET https://date.nager.at/api/v3/PublicHolidays/{year}/{countryCode}
 *
 * Supports 100+ countries. ISO 3166-1 alpha-2 country codes.
 */

if (year == null) throw new Error('year required');
const y = Number(year);
if (!Number.isInteger(y) || y < 1900 || y > 2100)
  throw new Error('year out of range');
const cc =
  countryCode && countryCode !== '' ? String(countryCode).toUpperCase() : 'KR';

const url =
  'https://date.nager.at/api/v3/PublicHolidays/' +
  y +
  '/' +
  encodeURIComponent(cc);
const resp = await fetch(url, {
  headers: { Accept: 'application/json' },
  maxLength: 1_000_000,
});
if (resp.status === 404) return [];
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };
return (resp.json() || []).map((h) => ({
  date: h.date,
  localName: h.localName,
  name: h.name,
  fixed: h.fixed,
  global: h.global,
  types: h.types || [],
}));
```

</details>

</div>
</div>

</div>

## Weather and the earth { #weather-and-earth }

Forecasts, history, air quality, marine conditions, alerts, tides and space weather, plus earthquakes, natural events and the ISS position.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="getWeather" data-tool-id="getWeather" data-tool-title="getWeather" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `location` | `STRING` |  | City / region name (e.g. 'Seoul', 'New York'). Empty = location detected from the Playground host's IP. |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `wttr.in`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const path = encodeURIComponent((location || '').trim().replace(/ +/g, '+'));
const resp = await fetch('https://wttr.in/' + path + '?format=j1', {
  maxLength: 1_000_000,
});
if (!resp.ok) throw new Error('wttr.in returned ' + resp.status);
const data = resp.json();

const area = data.nearest_area && data.nearest_area[0];
const areaName =
  area && area.areaName && area.areaName[0] && area.areaName[0].value;
const current = data.current_condition && data.current_condition[0];

return {
  location: areaName || location || null,
  tempC: current && current.temp_C ? Number(current.temp_C) : null,
  humidity: current && current.humidity ? Number(current.humidity) : null,
  windSpeed:
    current && current.windspeedKmph ? current.windspeedKmph + ' km/h' : null,
  windDirection:
    current && current.winddir16Point ? current.winddir16Point : null,
};
```

</details>

</div>
</div>

<div class="tcg-card t-meteo tcg-card--clickable" id="getOpenMeteoForecast" data-tool-id="getOpenMeteoForecast" data-tool-title="getOpenMeteoForecast" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns: { latitude, longitude, timezone, daily: { time, temperatureMax, temperatureMin, precipitationSum, windSpeedMax }, hourly: { time[24], temperature[24], precipitationProbability[24] } } (hourly arrays are trimmed to the first 24 h).

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `latitude` | `NUMBER` | ✓ | Latitude (e.g. 37.5665 for Seoul) |
| `longitude` | `NUMBER` | ✓ | Longitude (e.g. 126.9780 for Seoul) |
| `days` | `INTEGER` |  | Forecast days (1-16, default 3) |
| `timezone` | `STRING` |  | IANA tz (default 'auto') |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.open-meteo.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Open-Meteo multi-day forecast.
 *
 * GET https://api.open-meteo.com/v1/forecast?latitude=..&longitude=..&forecast_days=..
 *     &daily=temperature_2m_max,temperature_2m_min,precipitation_sum,wind_speed_10m_max
 *     &hourly=temperature_2m,precipitation_probability
 *     &timezone=...
 *
 * Lat/lon ranges: latitude ∈ [-90, 90], longitude ∈ [-180, 180].
 * The hourly arrays are trimmed to the first 24 h to keep payloads small.
 */

if (latitude == null) throw new Error('latitude required');
if (longitude == null) throw new Error('longitude required');
const lat = Number(latitude),
  lon = Number(longitude);
if (!Number.isFinite(lat) || lat < -90 || lat > 90)
  throw new Error('latitude out of range');
if (!Number.isFinite(lon) || lon < -180 || lon > 180)
  throw new Error('longitude out of range');
const d = Number.isInteger(days) && days > 0 && days <= 16 ? days : 3;
const tz = timezone && timezone !== '' ? timezone : 'auto';

const url =
  'https://api.open-meteo.com/v1/forecast' +
  '?latitude=' +
  lat +
  '&longitude=' +
  lon +
  '&forecast_days=' +
  d +
  '&timezone=' +
  encodeURIComponent(tz) +
  '&daily=temperature_2m_max,temperature_2m_min,precipitation_sum,wind_speed_10m_max' +
  '&hourly=temperature_2m,precipitation_probability';

const resp = await fetch(url, {
  headers: { Accept: 'application/json' },
  maxLength: 5_000_000,
});
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };
const j = resp.json();

const daily = j.daily || {};
const hourly = j.hourly || {};
function trim(arr) {
  return Array.isArray(arr) ? arr.slice(0, 24) : [];
}

return {
  latitude: j.latitude,
  longitude: j.longitude,
  timezone: j.timezone,
  daily: {
    time: daily.time,
    temperatureMax: daily.temperature_2m_max,
    temperatureMin: daily.temperature_2m_min,
    precipitationSum: daily.precipitation_sum,
    windSpeedMax: daily.wind_speed_10m_max,
  },
  hourly: {
    time: trim(hourly.time),
    temperature: trim(hourly.temperature_2m),
    precipitationProbability: trim(hourly.precipitation_probability),
  },
};
```

</details>

</div>
</div>

<div class="tcg-card t-meteo tcg-card--clickable" id="getHistoricalWeather" data-tool-id="getHistoricalWeather" data-tool-title="getHistoricalWeather" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Data lags real time by about 5 days; at most 731 days per call. Open-Meteo terms: non-commercial use only; CC BY 4.0 attribution.

Returns: { latitude, longitude, timezone, units, daily: { time, temperatureMax, temperatureMin, temperatureMean, precipitationSum, windSpeedMax }, attribution }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `latitude` | `NUMBER` | ✓ | Latitude in decimal degrees (-90 to 90), e.g. 37.5665 for Seoul |
| `longitude` | `NUMBER` | ✓ | Longitude in decimal degrees (-180 to 180), e.g. 126.978 for Seoul |
| `startDate` | `STRING` | ✓ | First day, YYYY-MM-DD |
| `endDate` | `STRING` | ✓ | Last day, YYYY-MM-DD (inclusive) |
| `timezone` | `STRING` |  | IANA time zone for timestamps (default 'auto' = local time of the location) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `archive-api.open-meteo.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
function coordinate(value, name, limit) {
  if (value == null || value === '') throw new Error(name + ' is required');
  const number = Number(value);
  if (!Number.isFinite(number) || number < -limit || number > limit) {
    throw new Error(
      name + ' must be a number between -' + limit + ' and ' + limit
    );
  }
  return number;
}

function isoDate(value, name) {
  const text = value == null ? '' : String(value).trim();
  if (
    !/^\d{4}-\d{2}-\d{2}$/.test(text) ||
    Number.isNaN(Date.parse(text + 'T00:00:00Z'))
  ) {
    throw new Error(name + ' must be a date in YYYY-MM-DD format');
  }
  return text;
}

function errorReason(text) {
  try {
    return JSON.parse(text).reason || text.slice(0, 300);
  } catch (e) {
    return text.slice(0, 300);
  }
}

const lat = coordinate(latitude, 'latitude', 90);
const lon = coordinate(longitude, 'longitude', 180);
const start = isoDate(startDate, 'startDate');
const end = isoDate(endDate, 'endDate');
const spanDays =
  (Date.parse(end + 'T00:00:00Z') - Date.parse(start + 'T00:00:00Z')) /
  86_400_000;
if (spanDays < 0) throw new Error('endDate must not be before startDate');
if (spanDays > 731) throw new Error('the date range must be at most 731 days');
const zone =
  timezone == null || String(timezone).trim() === ''
    ? 'auto'
    : String(timezone).trim();

const url =
  'https://archive-api.open-meteo.com/v1/archive' +
  '?latitude=' +
  lat +
  '&longitude=' +
  lon +
  '&start_date=' +
  start +
  '&end_date=' +
  end +
  '&daily=temperature_2m_max,temperature_2m_min,temperature_2m_mean,precipitation_sum,wind_speed_10m_max' +
  '&timezone=' +
  encodeURIComponent(zone);

const resp = await fetch(url, {
  headers: { Accept: 'application/json' },
  maxLength: 2_000_000,
});
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: errorReason(resp.text()),
  };
const data = JSON.parse(resp.text());
const daily = data.daily || {};

return {
  latitude: data.latitude,
  longitude: data.longitude,
  timezone: data.timezone,
  units: data.daily_units || {},
  daily: {
    time: daily.time || [],
    temperatureMax: daily.temperature_2m_max || [],
    temperatureMin: daily.temperature_2m_min || [],
    temperatureMean: daily.temperature_2m_mean || [],
    precipitationSum: daily.precipitation_sum || [],
    windSpeedMax: daily.wind_speed_10m_max || [],
  },
  attribution: 'Open-Meteo historical weather API (CC BY 4.0), ERA5 reanalysis',
};
```

</details>

</div>
</div>

<div class="tcg-card t-meteo tcg-card--clickable" id="getAirQuality" data-tool-id="getAirQuality" data-tool-title="getAirQuality" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Open-Meteo terms: non-commercial use only; CC BY 4.0 attribution.

Returns: { latitude, longitude, timezone, current: { time, usAqi, europeanAqi, pm10, pm2\_5, carbonMonoxide, nitrogenDioxide, sulphurDioxide, ozone }, units, hourly: { time, usAqi, pm10, pm2\_5 }, attribution }. Concentrations are in μg/m³.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `latitude` | `NUMBER` | ✓ | Latitude in decimal degrees (-90 to 90), e.g. 37.5665 for Seoul |
| `longitude` | `NUMBER` | ✓ | Longitude in decimal degrees (-180 to 180), e.g. 126.978 for Seoul |
| `days` | `INTEGER` |  | Forecast days for the hourly series (1-7, default 1) |
| `timezone` | `STRING` |  | IANA time zone for timestamps (default 'auto' = local time of the location) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `air-quality-api.open-meteo.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
function coordinate(value, name, limit) {
  if (value == null || value === '') throw new Error(name + ' is required');
  const number = Number(value);
  if (!Number.isFinite(number) || number < -limit || number > limit) {
    throw new Error(
      name + ' must be a number between -' + limit + ' and ' + limit
    );
  }
  return number;
}

function errorReason(text) {
  try {
    return JSON.parse(text).reason || text.slice(0, 300);
  } catch (e) {
    return text.slice(0, 300);
  }
}

const lat = coordinate(latitude, 'latitude', 90);
const lon = coordinate(longitude, 'longitude', 180);
const forecastDays = days == null || days === '' ? 1 : Number(days);
if (!Number.isInteger(forecastDays) || forecastDays < 1 || forecastDays > 7)
  throw new Error('days must be an integer between 1 and 7');
const zone =
  timezone == null || String(timezone).trim() === ''
    ? 'auto'
    : String(timezone).trim();

const url =
  'https://air-quality-api.open-meteo.com/v1/air-quality' +
  '?latitude=' +
  lat +
  '&longitude=' +
  lon +
  '&current=us_aqi,european_aqi,pm10,pm2_5,carbon_monoxide,nitrogen_dioxide,sulphur_dioxide,ozone' +
  '&hourly=us_aqi,pm10,pm2_5' +
  '&forecast_days=' +
  forecastDays +
  '&timezone=' +
  encodeURIComponent(zone);

const resp = await fetch(url, {
  headers: { Accept: 'application/json' },
  maxLength: 2_000_000,
});
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: errorReason(resp.text()),
  };
const data = JSON.parse(resp.text());
const current = data.current || {};
const hourly = data.hourly || {};

return {
  latitude: data.latitude,
  longitude: data.longitude,
  timezone: data.timezone,
  current: {
    time: current.time,
    usAqi: current.us_aqi,
    europeanAqi: current.european_aqi,
    pm10: current.pm10,
    pm2_5: current.pm2_5,
    carbonMonoxide: current.carbon_monoxide,
    nitrogenDioxide: current.nitrogen_dioxide,
    sulphurDioxide: current.sulphur_dioxide,
    ozone: current.ozone,
  },
  units: data.current_units || {},
  hourly: {
    time: hourly.time || [],
    usAqi: hourly.us_aqi || [],
    pm10: hourly.pm10 || [],
    pm2_5: hourly.pm2_5 || [],
  },
  attribution: 'Open-Meteo (CC BY 4.0), CAMS air quality data',
};
```

</details>

</div>
</div>

<div class="tcg-card t-meteo tcg-card--clickable" id="getMarineForecast" data-tool-id="getMarineForecast" data-tool-title="getMarineForecast" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Inland points return null values (hasMarineData false). Open-Meteo terms: non-commercial use only; CC BY 4.0 attribution.

Returns: { latitude, longitude, timezone, hasMarineData, units, daily: { time, waveHeightMax, waveDirectionDominant, wavePeriodMax, swellWaveHeightMax }, hourly: { time, waveHeight, seaSurfaceTemperature } (first 24 h), attribution }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `latitude` | `NUMBER` | ✓ | Latitude in decimal degrees (-90 to 90), e.g. 37.5665 for Seoul |
| `longitude` | `NUMBER` | ✓ | Longitude in decimal degrees (-180 to 180), e.g. 126.978 for Seoul |
| `days` | `INTEGER` |  | Forecast days (1-16, default 3) |
| `timezone` | `STRING` |  | IANA time zone for timestamps (default 'auto' = local time of the location) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `marine-api.open-meteo.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
function coordinate(value, name, limit) {
  if (value == null || value === '') throw new Error(name + ' is required');
  const number = Number(value);
  if (!Number.isFinite(number) || number < -limit || number > limit) {
    throw new Error(
      name + ' must be a number between -' + limit + ' and ' + limit
    );
  }
  return number;
}

function errorReason(text) {
  try {
    return JSON.parse(text).reason || text.slice(0, 300);
  } catch (e) {
    return text.slice(0, 300);
  }
}

const lat = coordinate(latitude, 'latitude', 90);
const lon = coordinate(longitude, 'longitude', 180);
const forecastDays = days == null || days === '' ? 3 : Number(days);
if (!Number.isInteger(forecastDays) || forecastDays < 1 || forecastDays > 16)
  throw new Error('days must be an integer between 1 and 16');
const zone =
  timezone == null || String(timezone).trim() === ''
    ? 'auto'
    : String(timezone).trim();

const url =
  'https://marine-api.open-meteo.com/v1/marine' +
  '?latitude=' +
  lat +
  '&longitude=' +
  lon +
  '&daily=wave_height_max,wave_direction_dominant,wave_period_max,swell_wave_height_max' +
  '&hourly=wave_height,sea_surface_temperature' +
  '&forecast_days=' +
  forecastDays +
  '&timezone=' +
  encodeURIComponent(zone);

const resp = await fetch(url, {
  headers: { Accept: 'application/json' },
  maxLength: 3_000_000,
});
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: errorReason(resp.text()),
  };
const data = JSON.parse(resp.text());
const daily = data.daily || {};
const hourly = data.hourly || {};
const waveHeights = daily.wave_height_max || [];
const firstDay = (values) => (Array.isArray(values) ? values.slice(0, 24) : []);

return {
  latitude: data.latitude,
  longitude: data.longitude,
  timezone: data.timezone,
  hasMarineData: waveHeights.some((value) => value != null),
  units: Object.assign({}, data.daily_units || {}, data.hourly_units || {}),
  daily: {
    time: daily.time || [],
    waveHeightMax: waveHeights,
    waveDirectionDominant: daily.wave_direction_dominant || [],
    wavePeriodMax: daily.wave_period_max || [],
    swellWaveHeightMax: daily.swell_wave_height_max || [],
  },
  hourly: {
    time: firstDay(hourly.time),
    waveHeight: firstDay(hourly.wave_height),
    seaSurfaceTemperature: firstDay(hourly.sea_surface_temperature),
  },
  attribution: 'Open-Meteo marine weather API (CC BY 4.0)',
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="getWeatherAlerts" data-tool-id="getWeatherAlerts" data-tool-title="getWeatherAlerts" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Query by a two-letter area code or by a point. The NWS requires an identifying User-Agent (sent by the tool).

Returns: { title, updated, count, alerts: [{ event, headline, severity, certainty, urgency, areaDesc, effective, expires, ends, senderName, description, instruction }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `area` | `STRING` |  | Two-letter US state or marine area code, e.g. 'CA', 'TX', 'PZ' (omit when using latitude/longitude) |
| `latitude` | `NUMBER` |  | Point latitude inside the US (use together with longitude instead of area) |
| `longitude` | `NUMBER` |  | Point longitude inside the US (use together with latitude instead of area) |
| `severity` | `STRING` |  | Optional comma-separated filter: Extreme, Severe, Moderate, Minor, Unknown |
| `limit` | `INTEGER` |  | Max alerts to return (1-100, default 20) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.weather.gov`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const USER_AGENT =
  'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)';
const SEVERITIES = ['Extreme', 'Severe', 'Moderate', 'Minor', 'Unknown'];

function optionalCoordinate(value, name, limit) {
  if (value == null || value === '') return null;
  const number = Number(value);
  if (!Number.isFinite(number) || number < -limit || number > limit) {
    throw new Error(
      name + ' must be a number between -' + limit + ' and ' + limit
    );
  }
  return number;
}

function clip(text, length) {
  if (text == null) return null;
  const value = String(text);
  return value.length > length ? value.slice(0, length) + '...' : value;
}

function problemDetail(text) {
  try {
    const problem = JSON.parse(text);
    const parameterError = (problem.parameterErrors || [])[0];
    return parameterError
      ? parameterError.parameter + ': ' + clip(parameterError.message, 200)
      : problem.detail || problem.title;
  } catch (e) {
    return text.slice(0, 300);
  }
}

const state = area == null ? '' : String(area).trim().toUpperCase();
const lat = optionalCoordinate(latitude, 'latitude', 90);
const lon = optionalCoordinate(longitude, 'longitude', 180);
const hasPoint = lat != null || lon != null;
if (hasPoint && (lat == null || lon == null))
  throw new Error('latitude and longitude must be given together');
if (state === '' && !hasPoint)
  throw new Error(
    'give either area (a US state code such as CA) or latitude and longitude'
  );
if (state !== '' && hasPoint)
  throw new Error('give either area or latitude and longitude, not both');
if (state !== '' && !/^[A-Z]{2}$/.test(state))
  throw new Error(
    'area must be a two-letter US state or marine area code such as CA or TX'
  );
const severityText = severity == null ? '' : String(severity).trim();
const severities =
  severityText === ''
    ? []
    : severityText.split(',').map((item) => {
        const word = item.trim();
        const match = SEVERITIES.find(
          (candidate) => candidate.toLowerCase() === word.toLowerCase()
        );
        if (!match)
          throw new Error(
            'severity must be a comma-separated list of: ' +
              SEVERITIES.join(', ')
          );
        return match;
      });
const maxAlerts = limit == null || limit === '' ? 20 : Number(limit);
if (!Number.isInteger(maxAlerts) || maxAlerts < 1 || maxAlerts > 100)
  throw new Error('limit must be an integer between 1 and 100');

let url =
  'https://api.weather.gov/alerts/active?' +
  (state !== ''
    ? 'area=' + state
    : 'point=' + lat.toFixed(4) + ',' + lon.toFixed(4));
if (severities.length > 0) url += '&severity=' + severities.join(',');

const resp = await fetch(url, {
  headers: { Accept: 'application/geo+json', 'User-Agent': USER_AGENT },
  maxLength: 8_000_000,
});
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: problemDetail(resp.text()),
  };
const data = JSON.parse(resp.text());
const features = Array.isArray(data.features) ? data.features : [];

return {
  title: data.title || null,
  updated: data.updated || null,
  count: features.length,
  alerts: features.slice(0, maxAlerts).map((feature) => {
    const props = feature.properties || {};
    return {
      event: props.event,
      headline: props.headline || null,
      severity: props.severity,
      certainty: props.certainty,
      urgency: props.urgency,
      areaDesc: props.areaDesc,
      effective: props.effective || null,
      expires: props.expires || null,
      ends: props.ends || null,
      senderName: props.senderName || null,
      description: clip(props.description, 1200),
      instruction: clip(props.instruction, 600),
    };
  }),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="getTides" data-tool-id="getTides" data-tool-title="getTides" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Station ids are listed at tidesandcurrents.noaa.gov.

Returns: { station, datum, unit, timeZone, interval, count, predictions: [{ time, height, type? ('high' | 'low') }], source }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `station` | `STRING` | ✓ | 7-digit CO-OPS station id, e.g. 9414290 (San Francisco) or 8518750 (The Battery, New York) |
| `beginDate` | `STRING` |  | First day, YYYY-MM-DD (default today, UTC) |
| `days` | `INTEGER` |  | Number of days (1-31, default 2) |
| `datum` | `STRING` |  | Vertical datum: MLLW (default), MLW, MSL, MTL, MHW, MHHW, NAVD, STND |
| `units` | `STRING` |  | 'metric' (meters, default) or 'english' (feet) |
| `interval` | `STRING` |  | 'hilo' (high and low tides, default) or 'hourly' |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.tidesandcurrents.noaa.gov`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const DATUMS = ['MLLW', 'MLW', 'MSL', 'MTL', 'MHW', 'MHHW', 'NAVD', 'STND'];

const stationId = station == null ? '' : String(station).trim();
if (!/^\d{7}$/.test(stationId))
  throw new Error(
    'station must be a 7-digit NOAA CO-OPS station id such as 9414290'
  );
const dateText =
  beginDate == null || String(beginDate).trim() === ''
    ? new Date().toISOString().slice(0, 10)
    : String(beginDate).trim();
if (
  !/^\d{4}-\d{2}-\d{2}$/.test(dateText) ||
  Number.isNaN(Date.parse(dateText + 'T00:00:00Z'))
) {
  throw new Error('beginDate must be a date in YYYY-MM-DD format');
}
const span = days == null || days === '' ? 2 : Number(days);
if (!Number.isInteger(span) || span < 1 || span > 31)
  throw new Error('days must be an integer between 1 and 31');
const datumCode =
  datum == null || datum === '' ? 'MLLW' : String(datum).trim().toUpperCase();
if (!DATUMS.includes(datumCode))
  throw new Error('datum must be one of: ' + DATUMS.join(', '));
const unitSystem =
  units == null || units === '' ? 'metric' : String(units).trim().toLowerCase();
if (unitSystem !== 'metric' && unitSystem !== 'english')
  throw new Error('units must be metric or english');
const intervalText =
  interval == null ? '' : String(interval).trim().toLowerCase();
if (!['', 'hilo', 'hourly'].includes(intervalText))
  throw new Error('interval must be hilo or hourly');
const highLowOnly = intervalText !== 'hourly';

const begin = new Date(dateText + 'T00:00:00Z');
const end = new Date(begin.getTime() + (span - 1) * 86_400_000);
const compact = (date) => date.toISOString().slice(0, 10).replace(/-/g, '');

const url =
  'https://api.tidesandcurrents.noaa.gov/api/prod/datagetter' +
  '?product=predictions&application=spring_ai_playground' +
  '&station=' +
  stationId +
  '&begin_date=' +
  compact(begin) +
  '&end_date=' +
  compact(end) +
  '&datum=' +
  datumCode +
  '&units=' +
  unitSystem +
  '&time_zone=lst_ldt&interval=' +
  (highLowOnly ? 'hilo' : 'h') +
  '&format=json';

const resp = await fetch(url, {
  headers: { Accept: 'application/json' },
  maxLength: 2_000_000,
});
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: resp.text().slice(0, 300),
  };
const data = JSON.parse(resp.text());
if (data.error)
  return {
    success: false,
    message: String(data.error.message || 'request rejected'),
  };

const predictions = (data.predictions || []).map((row) => {
  const entry = { time: row.t, height: Number(row.v) };
  if (row.type) entry.type = row.type === 'H' ? 'high' : 'low';
  return entry;
});

return {
  station: stationId,
  datum: datumCode,
  unit: unitSystem === 'metric' ? 'm' : 'ft',
  timeZone: 'station local time (LST/LDT)',
  interval: highLowOnly ? 'hilo' : 'hourly',
  count: predictions.length,
  predictions,
  source: 'NOAA CO-OPS tide predictions',
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="getSpaceWeather" data-tool-id="getSpaceWeather" data-tool-title="getSpaceWeather" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns: { scales: { current, previousDay, forecast: [{ date, radioBlackout, solarRadiation, geomagneticStorm, radioBlackoutMinorProbability, radioBlackoutMajorProbability, solarRadiationProbability }] }, kp: { latest, labels, values }, alerts: [{ productId, issued, headline, message }], source }. Scale levels are 0-5; kp labels/values are 3-hourly UTC readings ready for renderChart.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `kpReadings` | `INTEGER` |  | Number of most recent 3-hourly Kp readings (1-56, default 8 = one day) |
| `alertLimit` | `INTEGER` |  | Number of latest SWPC alerts to include (0-50, default 5) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `services.swpc.noaa.gov`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const BASE = 'https://services.swpc.noaa.gov/products/';

function boundedInteger(value, name, min, max, fallback) {
  if (value == null || value === '') return fallback;
  const number = Number(value);
  if (!Number.isInteger(number) || number < min || number > max) {
    throw new Error(
      name + ' must be an integer between ' + min + ' and ' + max
    );
  }
  return number;
}

function scaleLevel(entry) {
  if (!entry) return null;
  const level = (scale) =>
    scale && scale.Scale != null ? Number(scale.Scale) : null;
  return {
    date: entry.DateStamp,
    radioBlackout: level(entry.R),
    solarRadiation: level(entry.S),
    geomagneticStorm: level(entry.G),
    radioBlackoutMinorProbability:
      entry.R && entry.R.MinorProb != null ? Number(entry.R.MinorProb) : null,
    radioBlackoutMajorProbability:
      entry.R && entry.R.MajorProb != null ? Number(entry.R.MajorProb) : null,
    solarRadiationProbability:
      entry.S && entry.S.Prob != null ? Number(entry.S.Prob) : null,
  };
}

function headlineOf(message) {
  const line = String(message || '')
    .split(/\r?\n/)
    .find((text) =>
      /^(ALERT|WARNING|WATCH|SUMMARY|CONTINUED|EXTENDED|CANCEL)/.test(
        text.trim()
      )
    );
  return line ? line.trim() : null;
}

async function product(name) {
  const resp = await fetch(BASE + name, {
    headers: { Accept: 'application/json' },
    maxLength: 3_000_000,
  });
  if (!resp.ok)
    throw Object.assign(new Error(name + ' returned HTTP ' + resp.status), {
      status: resp.status,
    });
  return JSON.parse(resp.text());
}

const kpCount = boundedInteger(kpReadings, 'kpReadings', 1, 56, 8);
const alertCount = boundedInteger(alertLimit, 'alertLimit', 0, 50, 5);

let scales, kpIndex, alerts;
try {
  scales = await product('noaa-scales.json');
  kpIndex = await product('noaa-planetary-k-index.json');
  alerts = alertCount > 0 ? await product('alerts.json') : [];
} catch (e) {
  return {
    success: false,
    status: e.status ?? null,
    message: String(e.message || e),
  };
}

const readings = (Array.isArray(kpIndex) ? kpIndex : [])
  .filter((row) => row && row.time_tag && row.Kp != null)
  .slice(-kpCount);

return {
  scales: {
    current: scaleLevel(scales['0']),
    previousDay: scaleLevel(scales['-1']),
    forecast: ['1', '2', '3']
      .map((key) => scaleLevel(scales[key]))
      .filter(Boolean),
  },
  kp: {
    latest:
      readings.length > 0 ? Number(readings[readings.length - 1].Kp) : null,
    labels: readings.map((row) => row.time_tag),
    values: readings.map((row) => Number(row.Kp)),
  },
  alerts: (Array.isArray(alerts) ? alerts : [])
    .slice(0, alertCount)
    .map((alert) => ({
      productId: alert.product_id,
      issued: alert.issue_datetime,
      headline: headlineOf(alert.message),
      message: String(alert.message || '').slice(0, 800),
    })),
  source: 'NOAA Space Weather Prediction Center',
};
```

</details>

</div>
</div>

<div class="tcg-card t-usgs tcg-card--clickable" id="getRecentEarthquakes" data-tool-id="getRecentEarthquakes" data-tool-title="getRecentEarthquakes" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns up to `limit` events: [{ time, place, magnitude, type, latitude, longitude, depthKm, url, tsunami }] filtered by minimum magnitude and the past `lookbackHours` hours.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `minMagnitude` | `NUMBER` |  | Minimum magnitude (default 4.5) |
| `lookbackHours` | `INTEGER` |  | Hours to look back (1-720, default 24) |
| `limit` | `INTEGER` |  | Max events (1-100, default 20) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `earthquake.usgs.gov`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * USGS Earthquake API (FDSN web service).
 *
 * GET https://earthquake.usgs.gov/fdsnws/event/1/query?
 *     format=geojson&starttime=...&minmagnitude=...&limit=...
 *
 * `time` field is epoch millis - we convert to ISO. Depth is in km already.
 */

const mm =
  minMagnitude == null || minMagnitude === '' ? 4.5 : Number(minMagnitude);
const lh =
  Number.isInteger(lookbackHours) && lookbackHours > 0 && lookbackHours <= 720
    ? lookbackHours
    : 24;
const lim = Number.isInteger(limit) && limit > 0 && limit <= 100 ? limit : 20;
if (!Number.isFinite(mm)) throw new Error('minMagnitude must be numeric');

const start = new Date(Date.now() - lh * 3_600_000).toISOString();
const url =
  'https://earthquake.usgs.gov/fdsnws/event/1/query' +
  '?format=geojson&starttime=' +
  encodeURIComponent(start) +
  '&minmagnitude=' +
  mm +
  '&limit=' +
  lim +
  '&orderby=time';

const resp = await fetch(url, {
  headers: { Accept: 'application/json' },
  maxLength: 5_000_000,
});
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };
const data = resp.json();

return (data.features || []).map((f) => {
  const p = f.properties || {};
  const g = f.geometry && f.geometry.coordinates;
  return {
    time: p.time ? new Date(p.time).toISOString() : null,
    place: p.place,
    magnitude: p.mag,
    type: p.magType,
    latitude: g && g[1],
    longitude: g && g[0],
    depthKm: g && g[2],
    url: p.url,
    tsunami: p.tsunami === 1,
  };
});
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="getNaturalEvents" data-tool-id="getNaturalEvents" data-tool-title="getNaturalEvents" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns: { status, days, count, events: [{ id, title, label, categories, lat, lng, date, magnitude: { value, unit } | null, closed, sources, link }] }. `lat`/`lng` is the latest reported position (polygon center for area events), so events can be passed to plotPointsOnMap.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `category` | `STRING` |  | Optional comma-separated EONET category ids: drought, dustHaze, earthquakes, floods, landslides, manmade, seaLakeIce, severeStorms, snow, tempExtremes, volcanoes, waterColor, wildfires |
| `status` | `STRING` |  | 'open' (default), 'closed' or 'all' |
| `days` | `INTEGER` |  | Only events active within the past N days (1-365, default 30) |
| `limit` | `INTEGER` |  | Max events (1-100, default 20) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `eonet.gsfc.nasa.gov`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const CATEGORIES = [
  'drought',
  'dustHaze',
  'earthquakes',
  'floods',
  'landslides',
  'manmade',
  'seaLakeIce',
  'severeStorms',
  'snow',
  'tempExtremes',
  'volcanoes',
  'waterColor',
  'wildfires',
];

function boundedInteger(value, name, min, max, fallback) {
  if (value == null || value === '') return fallback;
  const number = Number(value);
  if (!Number.isInteger(number) || number < min || number > max) {
    throw new Error(
      name + ' must be an integer between ' + min + ' and ' + max
    );
  }
  return number;
}

function centerOf(geometry) {
  if (geometry.type === 'Point')
    return { lng: geometry.coordinates[0], lat: geometry.coordinates[1] };
  const ring =
    geometry.type === 'Polygon' && Array.isArray(geometry.coordinates)
      ? geometry.coordinates[0]
      : null;
  if (!Array.isArray(ring) || ring.length === 0) return null;
  const sum = ring.reduce(
    (total, pair) => ({ lng: total.lng + pair[0], lat: total.lat + pair[1] }),
    { lng: 0, lat: 0 }
  );
  return { lng: sum.lng / ring.length, lat: sum.lat / ring.length };
}

const categoryText = category == null ? '' : String(category).trim();
const categories =
  categoryText === '' ? [] : categoryText.split(',').map((item) => item.trim());
const unknown = categories.filter((item) => !CATEGORIES.includes(item));
if (unknown.length > 0)
  throw new Error(
    'unknown category: ' +
      unknown.join(', ') +
      '. Use one of: ' +
      CATEGORIES.join(', ')
  );
const state =
  status == null || status === ''
    ? 'open'
    : String(status).trim().toLowerCase();
if (!['open', 'closed', 'all'].includes(state))
  throw new Error('status must be open, closed or all');
const lookback = boundedInteger(days, 'days', 1, 365, 30);
const maxEvents = boundedInteger(limit, 'limit', 1, 100, 20);

let url =
  'https://eonet.gsfc.nasa.gov/api/v3/events' +
  '?status=' +
  state +
  '&days=' +
  lookback +
  '&limit=' +
  maxEvents;
if (categories.length > 0) url += '&category=' + categories.join(',');

const resp = await fetch(url, {
  headers: { Accept: 'application/json' },
  maxLength: 5_000_000,
});
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: resp.text().slice(0, 300),
  };
const data = JSON.parse(resp.text());

const events = (data.events || []).map((event) => {
  const geometries = Array.isArray(event.geometry) ? event.geometry : [];
  const latest = geometries[geometries.length - 1] || null;
  const center = latest ? centerOf(latest) : null;
  return {
    id: event.id,
    title: event.title,
    label: event.title,
    categories: (event.categories || []).map((item) => item.title),
    lat: center ? center.lat : null,
    lng: center ? center.lng : null,
    date: latest ? latest.date : null,
    magnitude:
      latest && latest.magnitudeValue != null
        ? { value: latest.magnitudeValue, unit: latest.magnitudeUnit }
        : null,
    closed: event.closed || null,
    sources: (event.sources || []).map((source) => source.url),
    link: event.link,
  };
});

return { status: state, days: lookback, count: events.length, events };
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="getIssPosition" data-tool-id="getIssPosition" data-tool-title="getIssPosition" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns: { lat, lng, label, altitude, velocity, units, visibility, footprint, timestamp }. `altitude` and `footprint` are in km or miles and velocity in km/h or mph per `units`; lat/lng/label is the shape plotPointsOnMap and showLocation accept.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `units` | `STRING` |  | 'kilometers' (default) or 'miles' |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.wheretheiss.at`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const unit =
  units == null || units === ''
    ? 'kilometers'
    : String(units).trim().toLowerCase();
if (unit !== 'kilometers' && unit !== 'miles')
  throw new Error('units must be kilometers or miles');

const resp = await fetch(
  'https://api.wheretheiss.at/v1/satellites/25544?units=' + unit,
  {
    headers: { Accept: 'application/json' },
    maxLength: 50_000,
  }
);
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: resp.text().slice(0, 300),
  };
const data = JSON.parse(resp.text());
if (!Number.isFinite(data.latitude) || !Number.isFinite(data.longitude)) {
  return { success: false, message: 'unexpected response without a position' };
}

const round = (value, digits) =>
  Number.isFinite(value) ? Number(value.toFixed(digits)) : null;
return {
  lat: round(data.latitude, 4),
  lng: round(data.longitude, 4),
  label: 'ISS',
  altitude: round(data.altitude, 1),
  velocity: round(data.velocity, 0),
  units: data.units || unit,
  visibility: data.visibility || null,
  footprint: round(data.footprint, 0),
  timestamp: Number.isFinite(data.timestamp)
    ? new Date(data.timestamp * 1000).toISOString()
    : null,
};
```

</details>

</div>
</div>

</div>

## Money and the economy { #money-and-economy }

Crypto prices, currency conversion, exchange rate history and World Bank indicators.

<div class="tcg-grid" markdown>

<div class="tcg-card t-crypto tcg-card--clickable" id="getCryptoPrice" data-tool-id="getCryptoPrice" data-tool-title="getCryptoPrice" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns: `{ <coinId>: { <currency>: price, ... }, ... }`.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `ids` | `STRING` | ✓ | Comma-separated CoinGecko coin ids |
| `currencies` | `STRING` |  | Comma-separated target currencies (e.g. usd, krw) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.coingecko.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * CoinGecko public Simple Price endpoint.
 *
 * GET https://api.coingecko.com/api/v3/simple/price?ids={ids}&vs_currencies={currencies}
 *
 * No authentication required for the public tier (~10-30 req/min/IP).
 * Returns a flat map: {bitcoin:{usd:62000, krw:84000000}, ethereum:{usd:...}}.
 */

if (ids == null || ids === '') throw new Error('ids required');
const vs = currencies && currencies !== '' ? currencies : 'usd';

const url =
  'https://api.coingecko.com/api/v3/simple/price' +
  '?ids=' +
  encodeURIComponent(ids) +
  '&vs_currencies=' +
  encodeURIComponent(vs);

const resp = await fetch(url, {
  headers: { Accept: 'application/json', 'User-Agent': 'spring-ai-playground' },
  maxLength: 500_000,
});
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };
return resp.json();
```

</details>

</div>
</div>

<div class="tcg-card t-currency tcg-card--clickable" id="convertCurrency" data-tool-id="convertCurrency" data-tool-title="convertCurrency" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns: { from, to, amount, rate, result, date }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `from` | `STRING` | ✓ | Source currency code (ISO 4217, e.g. USD) |
| `to` | `STRING` | ✓ | Target currency code (ISO 4217, e.g. KRW) |
| `amount` | `NUMBER` |  | Amount in the source currency (default 1) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `open.er-api.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Currency conversion via the open.er-api.com daily rates API (no key).
 * (api.exchangerate.host started requiring an access key in 2026, so the tool moved off it.)
 *
 * GET https://open.er-api.com/v6/latest/{from}
 *
 * One request fetches every rate for the source currency; the conversion is computed locally.
 */

if (from == null || from === '') throw new Error('from required');
if (to == null || to === '') throw new Error('to required');
const amt = amount == null || amount === '' ? 1 : Number(amount);
if (!Number.isFinite(amt)) throw new Error('amount must be a finite number');

const base = String(from).trim().toUpperCase();
const quote = String(to).trim().toUpperCase();

const resp = await fetch(
  'https://open.er-api.com/v6/latest/' + encodeURIComponent(base),
  {
    headers: { Accept: 'application/json' },
    maxLength: 200_000,
  }
);
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };
const d = resp.json();
if (d.result !== 'success')
  return { success: false, message: d['error-type'] || 'unexpected response' };
const rate = d.rates && d.rates[quote];
if (rate == null) throw new Error('unknown currency code: ' + quote);
return {
  from: base,
  to: quote,
  amount: amt,
  rate: rate,
  result: amt * rate,
  date: d.time_last_update_utc,
};
```

</details>

</div>
</div>

<div class="tcg-card t-currency tcg-card--clickable" id="getFxHistory" data-tool-id="getFxHistory" data-tool-title="getFxHistory" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Optional weekly or monthly downsampling.

Returns: { base, quotes, startDate, endDate, labels: [date], series: [{ name: 'BASE/QUOTE', data: [rate | null] }], source }. `labels` and `series` are aligned and ready for renderChart (line).

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `base` | `STRING` | ✓ | Base currency, ISO 4217 code (e.g. USD) |
| `quotes` | `STRING` | ✓ | Quote currency or comma-separated list, up to 10 (e.g. 'KRW' or 'KRW,EUR,JPY') |
| `startDate` | `STRING` | ✓ | First day, YYYY-MM-DD |
| `endDate` | `STRING` |  | Last day, YYYY-MM-DD (default latest available) |
| `group` | `STRING` |  | Optional downsampling: 'week' or 'month' |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.frankfurter.dev`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
function currencyCode(value, name) {
  const code = value == null ? '' : String(value).trim().toUpperCase();
  if (!/^[A-Z]{3}$/.test(code))
    throw new Error(name + ' must be a three-letter ISO 4217 code such as USD');
  return code;
}

function isoDate(value, name) {
  const text = value == null ? '' : String(value).trim();
  if (
    !/^\d{4}-\d{2}-\d{2}$/.test(text) ||
    Number.isNaN(Date.parse(text + 'T00:00:00Z'))
  ) {
    throw new Error(name + ' must be a date in YYYY-MM-DD format');
  }
  return text;
}

function errorMessage(text) {
  try {
    return JSON.parse(text).message || text.slice(0, 300);
  } catch (e) {
    return text.slice(0, 300);
  }
}

const baseCode = currencyCode(base, 'base');
const quoteText = quotes == null ? '' : String(quotes).trim();
if (quoteText === '')
  throw new Error('quotes is required, for example KRW or EUR,JPY');
const quoteCodes = [
  ...new Set(
    quoteText.split(',').map((item) => currencyCode(item, 'each quote'))
  ),
];
if (quoteCodes.length > 10)
  throw new Error('at most 10 quote currencies per call');
const start = isoDate(startDate, 'startDate');
const end =
  endDate == null || String(endDate).trim() === ''
    ? null
    : isoDate(endDate, 'endDate');
if (end !== null && end < start)
  throw new Error('endDate must not be before startDate');
const grouping =
  group == null || group === '' ? '' : String(group).trim().toLowerCase();
if (!['', 'week', 'month'].includes(grouping))
  throw new Error('group must be week or month');

let url =
  'https://api.frankfurter.dev/v2/rates' +
  '?base=' +
  baseCode +
  '&quotes=' +
  quoteCodes.join(',') +
  '&from=' +
  start;
if (end !== null) url += '&to=' + end;
if (grouping !== '') url += '&group=' + grouping;

const resp = await fetch(url, {
  headers: { Accept: 'application/json' },
  maxLength: 5_000_000,
});
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: errorMessage(resp.text()),
  };
const rows = JSON.parse(resp.text());
if (!Array.isArray(rows))
  return { success: false, message: 'unexpected response shape' };

const labels = [...new Set(rows.map((row) => row.date))].sort();
const positions = new Map(labels.map((date, index) => [date, index]));
const series = quoteCodes.map((code) => {
  const data = labels.map(() => null);
  rows
    .filter((row) => row.quote === code)
    .forEach((row) => {
      data[positions.get(row.date)] = row.rate;
    });
  return { name: baseCode + '/' + code, data };
});

return {
  base: baseCode,
  quotes: quoteCodes,
  startDate: labels[0] || start,
  endDate: labels[labels.length - 1] || end,
  labels,
  series,
  source: 'Frankfurter blended reference rates',
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="getWorldBankIndicator" data-tool-id="getWorldBankIndicator" data-tool-title="getWorldBankIndicator" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Data is licensed under CC BY 4.0.

Returns: { indicator: { id, name }, country: { id, name, iso3 }, lastUpdated, labels: [year], values: [number | null], latest: { year, value } | null, source }. `labels`/`values` are oldest first and ready for renderChart.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `country` | `STRING` | ✓ | ISO 3166 alpha-2 or alpha-3 country code (KR, KOR, US) or an aggregate such as WLD or EUU |
| `indicator` | `STRING` | ✓ | World Bank indicator id, e.g. NY.GDP.MKTP.CD, SP.POP.TOTL, FP.CPI.TOTL.ZG |
| `startYear` | `INTEGER` |  | First year (default 10 years ago) |
| `endYear` | `INTEGER` |  | Last year (default current year) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.worldbank.org`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
function year(value, name, fallback) {
  if (value == null || value === '') return fallback;
  const number = Number(value);
  if (!Number.isInteger(number) || number < 1960 || number > 2100)
    throw new Error(name + ' must be a year between 1960 and 2100');
  return number;
}

function apiMessage(payload) {
  const entry =
    Array.isArray(payload) && payload[0] && Array.isArray(payload[0].message)
      ? payload[0].message[0]
      : null;
  return entry ? [entry.key, entry.value].filter(Boolean).join(': ') : null;
}

const countryCode = country == null ? '' : String(country).trim().toUpperCase();
if (!/^[A-Z0-9]{2,3}$/.test(countryCode))
  throw new Error(
    'country must be an ISO 3166 alpha-2 or alpha-3 code (e.g. KR, KOR) or a World Bank aggregate code such as WLD'
  );
const indicatorId = indicator == null ? '' : String(indicator).trim();
if (!/^[A-Za-z0-9][A-Za-z0-9._]*$/.test(indicatorId))
  throw new Error(
    'indicator must be a World Bank indicator id such as NY.GDP.MKTP.CD'
  );
const thisYear = new Date().getUTCFullYear();
const fromYear = year(startYear, 'startYear', thisYear - 10);
const toYear = year(endYear, 'endYear', thisYear);
if (toYear < fromYear) throw new Error('endYear must not be before startYear');

const url =
  'https://api.worldbank.org/v2/country/' +
  countryCode +
  '/indicator/' +
  encodeURIComponent(indicatorId) +
  '?format=json&per_page=200&date=' +
  fromYear +
  ':' +
  toYear;

const resp = await fetch(url, {
  headers: { Accept: 'application/json' },
  maxLength: 2_000_000,
});
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: resp.text().slice(0, 300),
  };
const payload = JSON.parse(resp.text());
const errorText = apiMessage(payload);
if (errorText) return { success: false, message: errorText };
const rows =
  Array.isArray(payload) && Array.isArray(payload[1]) ? payload[1] : [];
if (rows.length === 0)
  return {
    success: false,
    message: 'no data for this country, indicator and year range',
  };

const ordered = rows
  .map((row) => ({ year: Number(row.date), value: row.value }))
  .filter((row) => Number.isInteger(row.year))
  .sort((left, right) => left.year - right.year);
const first = rows[0];

return {
  indicator: {
    id: first.indicator && first.indicator.id,
    name: first.indicator && first.indicator.value,
  },
  country: {
    id: first.country && first.country.id,
    name: first.country && first.country.value,
    iso3: first.countryiso3code || null,
  },
  lastUpdated:
    payload[0] && payload[0].lastupdated ? payload[0].lastupdated : null,
  labels: ordered.map((row) => String(row.year)),
  values: ordered.map((row) => row.value),
  latest: ordered.filter((row) => row.value != null).slice(-1)[0] || null,
  source: 'World Bank Open Data (CC BY 4.0)',
};
```

</details>

</div>
</div>

</div>

## Composition patterns { #composition-patterns }

- **Read, then measure** - `fetchAsMarkdown(url)` → `countTokens(text)` from [Data, Math & Time](data-math-time.md#countTokens) to decide whether the page fits the model's context, then page through it with `startIndex`.
- **City to forecast** - `geocodeAddress(address)` → `getOpenMeteoForecast(latitude, longitude, days)`, so the agent answers "is it raining tomorrow in *city*?" without hard-coded coordinates.
- **Earthquakes on a map** - `getRecentEarthquakes(minMagnitude, lookbackHours)` → `plotPointsOnMap` and `renderChart` on [Visualization & Cards](visualization.md#plotPointsOnMap).
- **Literature snapshot** - `searchScholarlyWorks(query)` or `searchCrossref(query)` for candidates → `resolveDoi(doi)` for clean metadata → `getPaperCitations(paperId)` to see who built on it.
- **Drug check** - `getDrugLabel(drug)` → `searchDrugAdverseEvents(drug)` → `searchClinicalTrials(condition, status='RECRUITING')` for active studies.
- **Topic pulse** - `getWikipediaPageviews(article)` for attention over time, then `renderChart`.

[Tutorial 8: Default Tool Recipes](../../tutorials/8-default-tool-recipes.md) walks the city-to-forecast chain end to end.

## Keys & secrets

One tool needs a key:

| Tool | Env var | Where to get it |
|---|---|---|
| `googlePseSearch` | `GOOGLE_API_KEY` + `GOOGLE_PSE_ID` | [Google Cloud Console](https://console.cloud.google.com/) for the API key, [Programmable Search Engine](https://programmablesearchengine.google.com/) for the PSE ID |

The others are anonymous, so rate limits and terms are the real constraint:

| Provider | Anonymous quota and terms |
|---|---|
| Open-Meteo (forecast, history, air quality, marine) | 10,000 requests per day, **non-commercial use only**, CC BY 4.0 attribution |
| OSRM demo servers (`getRoute`) | **non-commercial use**, at most 1 request per second, no uptime guarantee |
| Nominatim (OpenStreetMap) | at most 1 request per second and a descriptive User-Agent (the tool sends the User-Agent); data under ODbL |
| US National Weather Service | descriptive User-Agent required (sent by the tool) |
| ipapi.co | 1,000 requests per day |
| NCBI E-utilities (PubMed) | 3 requests per second per IP |
| openFDA | 240 requests per minute and 1,000 per day per IP |
| Semantic Scholar | one rate limit shared by all anonymous clients; a `429` comes back as `success: false` |
| Open Library | about 1 request per second |
| Datamuse | keyless today; an API key is required from 2027-02-01 |
| wheretheiss.at | roughly 1 request per second |
| OpenAlex | about 10 requests per second; keyless requests share a small daily budget per IP |
| arXiv | about one request every 3 seconds |
| CoinGecko | about 10-30 requests per minute per IP |
| wttr.in (`getWeather`) | free community service, no published quota |
| Wikipedia, Wikidata, Wikimedia Commons, Wiktionary, Crossref, ClinicalTrials.gov, mledoze/countries, Nager.Date, USGS, NASA EONET, NOAA, open.er-api.com, Frankfurter, World Bank, sunrise-sunset | generous, no published daily cap |

Wiktionary and Commons content carries CC BY-SA or per-file licenses that require credit. If you need a higher quota, fork a tool in Tool Studio and add a vendor key through a `${ENV_VAR}` static variable.

→ [Tool Studio: SSRF four-layer guard](../tool-studio/index.md#ssrf-four-layer-guard) - the checks behind `strict` egress, used by the four URL readers.

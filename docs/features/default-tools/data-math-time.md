title: Data, Math & Time
description: Default Tools - Data, Math & Time reference. 53 pure-compute tools - text statistics, token counts, chunking, regex, diffs and escaping, JSON, CSV, YAML and XML wrangling, statistics, unit and number conversions, loans, date arithmetic, time zones and cron. No network, no filesystem, no keys.

# Default Tools - Data, Math & Time

The 53 tools on this page are calculators for the things a model gets subtly wrong in its head: counting, measuring and transforming text, reshaping JSON and CSV, statistics and conversions, and date and time-zone arithmetic. They work only on the values the model passes in. In Tool Studio they carry the `TEXT`, `DATA`, `ENCODING`, `MATH` and `DATETIME` categories; the Korean text and number helpers are on [Korea](korea.md).

## Risk and approval { #risk-and-approval }

All 53 rank **L0**, the sandbox baseline: no network, no filesystem, no keys and no approval. They are the safe slice of the catalog to expose to any model with zero setup, which is why `getCurrentTime` is in every shipped preset and `evalExpression` in all but `Coding Agent`.

The host helpers in play are all in-memory: `safety.parser.csv` / `yaml` / `xml` / `html`, and the `safety.text`, `safety.json` and `safety.math` helpers. Time-zone math rides on `Intl.DateTimeFormat`, so a time with `Z` or an offset gives the same result on macOS, Windows and Linux; a date-time without one is read in the time zone of the machine running the app. `textStats` and `textSimilarity` NFC-normalize their input, so Korean and other composed scripts count the same on every OS.

## Text { #text }

Measure, split, compare, search and transform text: statistics and reading time, token counts, RAG-style chunking, similarity, case, sorting, diffs, regular expressions, escaping, HTML and Markdown conversion, and URL and Semantic Versioning parsing.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="textStats" data-tool-id="textStats" data-tool-title="textStats" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Text is NFC-normalized first; characters are Unicode code points, words are whitespace-separated tokens containing a letter or digit, and sentences end with . ! ? (or their CJK forms) followed by whitespace, or at a blank line. Reading time = words / wordsPerMinute. Returns: { characters, charactersNoSpaces, words, sentences, paragraphs, lines, hangulSyllables, readingTimeMinutes, readingTimeSeconds }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `text` | `STRING` | ✓ | Text to analyze |
| `wordsPerMinute` | `INTEGER` |  | Reading speed for the estimate (default 200) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Counts characters, words, sentences, paragraphs, lines and Hangul syllables,
 * and estimates reading time. Text is NFC-normalized and line endings unified first.
 *
 * Pure ES2024.
 */

if (text == null) throw new Error('text required');
const pace = wordsPerMinute == null ? 200 : Number(wordsPerMinute);
if (!Number.isFinite(pace) || pace <= 0)
  throw new Error('wordsPerMinute must be a positive number');

const source = String(text).normalize('NFC').replace(/\r\n?/g, '\n');
const hasContent = (segment) => /[\p{L}\p{N}]/u.test(segment);

const words = source.split(/\s+/).filter(hasContent).length;
const sentences = source
  .split(/(?<=[.!?\u3002\uFF01\uFF1F\u2026])\s+|\n[ \t]*\n/)
  .filter(hasContent).length;
const paragraphs = source.split(/\n[ \t]*\n/).filter(hasContent).length;
const minutes = words / pace;

return {
  characters: [...source].length,
  charactersNoSpaces: [...source.replace(/\s/g, '')].length,
  words,
  sentences,
  paragraphs,
  lines: source === '' ? 0 : source.split('\n').length,
  hangulSyllables: (source.match(/[\uAC00-\uD7A3]/g) || []).length,
  readingTimeMinutes: Math.round(minutes * 10) / 10,
  readingTimeSeconds: Math.ceil(minutes * 60),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="countTokens" data-tool-id="countTokens" data-tool-title="countTokens" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Claude's tokenizer is not public, so the counts use OpenAI encodings and are only an estimate for Claude and other models. Special tokens such as <|endoftext|> are counted as plain text. Accepts text up to 2,000,000 characters.

Returns: { encoding, tokens, characters }

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `text` | `STRING` | ✓ | Text to tokenize |
| `encoding` | `STRING` |  | cl100k\_base (default) \| o200k\_base |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Counts tokens with the OpenAI tokenizers bundled in the host (jtokkit).
 *
 * Encodings: cl100k_base (GPT-4, GPT-3.5) and o200k_base (GPT-4o and newer).
 * Claude's tokenizer is not public, so these counts are only an estimate for Claude models.
 */

if (typeof text !== 'string' || text === '')
  throw new Error('text is required');
const encodingName = encoding || 'cl100k_base';
if (!['cl100k_base', 'o200k_base'].includes(encodingName)) {
  throw new Error('encoding must be cl100k_base or o200k_base');
}

const counted = safety.text.countTokens(text, encodingName);
return {
  encoding: counted.encoding,
  tokens: counted.tokens,
  characters: counted.characters,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="chunkText" data-tool-id="chunkText" data-tool-title="chunkText" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

In `characters` mode it cuts fixed windows; `sentences` and `paragraphs` pack whole units greedily, repeat trailing whole units as overlap, and split a unit by characters only when it is longer than `size`. `start` and `end` are string offsets (UTF-16 code units) into the input. Returns: { mode, size, overlap, count, chunks: [{ index, start, end, length, text }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `text` | `STRING` | ✓ | Text to split |
| `size` | `INTEGER` |  | Maximum chunk length in characters (default 1000) |
| `overlap` | `INTEGER` |  | Characters shared by neighboring chunks, from 0 to size - 1 (default 0) |
| `mode` | `STRING` |  | characters (default) \| sentences \| paragraphs |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Splits text into chunks of at most `size` characters with `overlap` characters shared
 * between neighbouring chunks.
 *
 * - mode 'characters' : fixed windows (never splits a surrogate pair).
 * - mode 'sentences' / 'paragraphs' : packs whole units greedily; a unit longer than
 *   `size` is split by characters. Overlap repeats trailing whole units that fit.
 *
 * Offsets are string indices (UTF-16 code units) into the original text.
 * Pure ES2024.
 */

if (text == null || text === '') throw new Error('text required');
const chunkSize = size == null ? 1000 : Number(size);
const overlapSize = overlap == null ? 0 : Number(overlap);
const splitMode = String(mode || 'characters').toLowerCase();
if (!Number.isInteger(chunkSize) || chunkSize < 1)
  throw new Error('size must be a positive integer');
if (
  !Number.isInteger(overlapSize) ||
  overlapSize < 0 ||
  overlapSize >= chunkSize
) {
  throw new Error('overlap must be an integer from 0 to size - 1');
}
const SEPARATORS = {
  sentences: /(?<=[.!?\u3002\uFF01\uFF1F\u2026])\s+|\r?\n[ \t]*\r?\n\s*/g,
  paragraphs: /\r?\n[ \t]*\r?\n\s*/g,
};
if (splitMode !== 'characters' && !SEPARATORS[splitMode]) {
  throw new Error('mode must be characters, sentences or paragraphs');
}

const source = String(text);
const isLowSurrogate = (index) =>
  index > 0 && index < source.length && /[\uDC00-\uDFFF]/.test(source[index]);

function characterSpans(start, end) {
  const spans = [];
  let position = start;
  while (position < end) {
    let stop = Math.min(position + chunkSize, end);
    if (isLowSurrogate(stop)) stop -= 1;
    if (stop <= position) stop = Math.min(position + 2, end);
    spans.push([position, stop]);
    if (stop >= end) break;
    let next = stop - overlapSize;
    if (isLowSurrogate(next)) next -= 1;
    position = next > position ? next : stop;
  }
  return spans;
}

function unitSpans(separator) {
  const units = [];
  const pushTrimmed = (from, to) => {
    const piece = source.slice(from, to);
    const trimmed = piece.trim();
    if (!trimmed) return;
    const start = from + piece.length - piece.trimStart().length;
    units.push([start, start + trimmed.length]);
  };
  let cursor = 0;
  for (const match of source.matchAll(separator)) {
    pushTrimmed(cursor, match.index);
    cursor = match.index + match[0].length;
  }
  pushTrimmed(cursor, source.length);
  return units;
}

function packUnits(units) {
  const spans = [];
  let first = 0;
  while (first < units.length) {
    const [unitStart, unitEnd] = units[first];
    if (unitEnd - unitStart > chunkSize) {
      spans.push(...characterSpans(unitStart, unitEnd));
      first += 1;
      continue;
    }
    let last = first;
    while (
      last + 1 < units.length &&
      units[last + 1][1] - unitStart <= chunkSize
    )
      last += 1;
    spans.push([unitStart, units[last][1]]);
    if (last + 1 >= units.length) break;
    let next = last + 1;
    while (
      next - 1 > first &&
      units[last][1] - units[next - 1][0] <= overlapSize
    )
      next -= 1;
    if (units[last + 1][1] - units[next][0] > chunkSize) next = last + 1;
    first = next;
  }
  return spans;
}

const spans =
  splitMode === 'characters'
    ? characterSpans(0, source.length)
    : packUnits(unitSpans(SEPARATORS[splitMode]));

const chunks = spans.map(([start, end], index) => ({
  index,
  start,
  end,
  length: end - start,
  text: source.slice(start, end),
}));

return {
  mode: splitMode,
  size: chunkSize,
  overlap: overlapSize,
  count: chunks.length,
  chunks,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="textSimilarity" data-tool-id="textSimilarity" data-tool-title="textSimilarity" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Texts are NFC-normalized and compared case-insensitively unless `caseSensitive` is true. Levenshtein values are null when lengthA \* lengthB exceeds 100,000 (sandbox budget); the other measures are always computed. Scores are rounded to 4 decimal places, and 1 means identical. Returns: { levenshteinDistance, levenshteinRatio, jaccardWords, ngramCosine, ngramSize, lengthA, lengthB }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `textA` | `STRING` | ✓ | First text |
| `textB` | `STRING` | ✓ | Second text |
| `ngramSize` | `INTEGER` |  | Character n-gram length for the cosine score, 1 to 10 (default 3) |
| `caseSensitive` | `BOOLEAN` |  | Compare case-sensitively (default false) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Compares two texts with three measures:
 * - Levenshtein edit distance over code points, and ratio = 1 - distance / longer length
 * - Jaccard index of the word sets (letters and digits)
 * - cosine similarity of character n-gram counts (whitespace collapsed)
 *
 * Texts are NFC-normalized and lower-cased unless caseSensitive=true.
 * Levenshtein is skipped (null) when lengthA * lengthB exceeds 100000 to stay within
 * the sandbox statement budget; the other measures are always computed.
 *
 * Pure ES2024.
 */

if (textA == null || textB == null) throw new Error('textA and textB required');
const gramSize = ngramSize == null ? 3 : Number(ngramSize);
if (!Number.isInteger(gramSize) || gramSize < 1 || gramSize > 10) {
  throw new Error('ngramSize must be an integer from 1 to 10');
}
const MAX_LEVENSHTEIN_CELLS = 100000;

const normalize = (value) => {
  const composed = String(value).normalize('NFC');
  return caseSensitive ? composed : composed.toLowerCase();
};
const left = normalize(textA);
const right = normalize(textB);
const leftChars = [...left];
const rightChars = [...right];
const round = (value) => Math.round(value * 10000) / 10000;

function levenshtein(source, target) {
  let previous = [];
  for (let column = 0; column <= target.length; column++) previous.push(column);
  for (let row = 1; row <= source.length; row++) {
    const current = [row];
    const char = source[row - 1];
    for (let column = 1; column <= target.length; column++) {
      current.push(
        Math.min(
          previous[column] + 1,
          current[column - 1] + 1,
          previous[column - 1] + (char === target[column - 1] ? 0 : 1)
        )
      );
    }
    previous = current;
  }
  return previous[target.length];
}

function jaccard() {
  const wordSet = (value) => new Set(value.match(/[\p{L}\p{N}]+/gu) || []);
  const leftWords = wordSet(left);
  const rightWords = wordSet(right);
  const shared = [...leftWords].filter((word) => rightWords.has(word)).length;
  const union = leftWords.size + rightWords.size - shared;
  return union === 0 ? 1 : shared / union;
}

function gramCounts(value) {
  const units = [...value.replace(/\s+/g, ' ').trim()];
  const counts = new Map();
  if (units.length === 0) return counts;
  if (units.length < gramSize) return counts.set(units.join(''), 1);
  for (let index = 0; index + gramSize <= units.length; index++) {
    const gram = units.slice(index, index + gramSize).join('');
    counts.set(gram, (counts.get(gram) || 0) + 1);
  }
  return counts;
}

function cosine() {
  const leftCounts = gramCounts(left);
  const rightCounts = gramCounts(right);
  if (leftCounts.size === 0 && rightCounts.size === 0) return 1;
  if (leftCounts.size === 0 || rightCounts.size === 0) return 0;
  let dot = 0;
  for (const [gram, count] of leftCounts)
    dot += count * (rightCounts.get(gram) || 0);
  const norm = (counts) =>
    Math.sqrt(
      [...counts.values()].reduce((total, count) => total + count * count, 0)
    );
  return dot / (norm(leftCounts) * norm(rightCounts));
}

const longer = Math.max(leftChars.length, rightChars.length);
const levenshteinFits =
  leftChars.length * rightChars.length <= MAX_LEVENSHTEIN_CELLS;
const distance = levenshteinFits ? levenshtein(leftChars, rightChars) : null;

return {
  levenshteinDistance: distance,
  levenshteinRatio:
    distance === null ? null : longer === 0 ? 1 : round(1 - distance / longer),
  jaccardWords: round(jaccard()),
  ngramCosine: round(cosine()),
  ngramSize: gramSize,
  lengthA: leftChars.length,
  lengthB: rightChars.length,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="changeCase" data-tool-id="changeCase" data-tool-title="changeCase" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Words are split on spaces, punctuation and case boundaries (XMLHttpRequest becomes XML, Http, Request); digits stay with the preceding word. `slug` strips diacritics and keeps non-Latin letters such as Hangul. Returns: { input, words, results: { &lt;case>: string } }, with every case when `to` is `all`.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `text` | `STRING` | ✓ | Text or identifier to convert |
| `to` | `STRING` |  | all (default) \| camel \| pascal \| snake \| kebab \| constant \| title \| sentence \| slug |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Converts text between naming cases.
 *
 * Words are split on any non letter/digit character and on case boundaries
 * (fooBar -> foo Bar, XMLHttp -> XML Http); apostrophes are dropped and digits stay
 * attached to the preceding word. slug also strips diacritics and keeps non-Latin
 * letters such as Hangul.
 *
 * Pure ES2024.
 */

if (text == null) throw new Error('text required');
const CASES = [
  'camel',
  'pascal',
  'snake',
  'kebab',
  'constant',
  'title',
  'sentence',
  'slug',
];
const target = (to == null || to === '' ? 'all' : String(to)).toLowerCase();
if (target !== 'all' && !CASES.includes(target)) {
  throw new Error('to must be one of: all, ' + CASES.join(', '));
}

const words = String(text)
  .normalize('NFC')
  .replace(/['\u2019]/g, '')
  .replace(/([\p{Ll}\p{N}])(\p{Lu})/gu, '$1 $2')
  .replace(/(\p{Lu})(\p{Lu}\p{Ll})/gu, '$1 $2')
  .split(/[^\p{L}\p{N}]+/u)
  .filter(Boolean);

const lower = (word) => word.toLowerCase();
const capitalize = (word) => {
  const [head, ...rest] = [...word];
  return head.toUpperCase() + rest.join('').toLowerCase();
};
const stripMarks = (word) =>
  word
    .normalize('NFD')
    .replace(/\p{Mn}/gu, '')
    .normalize('NFC');

const builders = {
  camel: () =>
    words
      .map((word, index) => (index === 0 ? lower(word) : capitalize(word)))
      .join(''),
  pascal: () => words.map(capitalize).join(''),
  snake: () => words.map(lower).join('_'),
  kebab: () => words.map(lower).join('-'),
  constant: () => words.map((word) => word.toUpperCase()).join('_'),
  title: () => words.map(capitalize).join(' '),
  sentence: () =>
    words
      .map((word, index) => (index === 0 ? capitalize(word) : lower(word)))
      .join(' '),
  slug: () =>
    words
      .map((word) => lower(stripMarks(word)))
      .filter(Boolean)
      .join('-'),
};

const results = {};
for (const name of target === 'all' ? CASES : [target])
  results[name] = builders[name]();

return { input: String(text), words, results };
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="sortLines" data-tool-id="sortLines" data-tool-title="sortLines" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `text` | `STRING` | ✓ | Multi-line text to sort |
| `reverse` | `BOOLEAN` |  | Sort descending |
| `caseInsensitive` | `BOOLEAN` |  | Compare case-insensitively |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Sorts text by line.
 *
 * - `reverse=true`        - descending order.
 * - `caseInsensitive=true` - compare with String.localeCompare ignoring case.
 *
 * Pure ES2024.
 */

if (text == null) return '';
const lines = String(text).split(/\r?\n/);

const cmp = caseInsensitive
  ? (x, y) => x.toLowerCase().localeCompare(y.toLowerCase())
  : (x, y) => (x < y ? -1 : x > y ? 1 : 0);
lines.sort(cmp);
if (reverse) lines.reverse();

return lines.join('\n');

```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="diffText" data-tool-id="diffText" data-tool-title="diffText" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `a` | `STRING` | ✓ | First text (the 'before' side) |
| `b` | `STRING` | ✓ | Second text (the 'after' side) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Line-by-line diff between two texts via longest-common-subsequence.
 *
 * Returns an ordered list of { op, line } entries where `op` is:
 *   '='  unchanged line (present in both)
 *   '-'  line only present in `a` (deletion)
 *   '+'  line only present in `b` (insertion)
 *
 * Cost is O(n*m) which is fine for typical configs / smallish files.
 * Pure ES2024.
 */

const A = (a == null ? '' : String(a)).split('\n');
const B = (b == null ? '' : String(b)).split('\n');
const n = A.length,
  m = B.length;

// 1) Build LCS length table.
const lcs = Array.from({ length: n + 1 }, () => new Int32Array(m + 1));
for (let i = 0; i < n; i++) {
  for (let j = 0; j < m; j++) {
    lcs[i + 1][j + 1] =
      A[i] === B[j] ? lcs[i][j] + 1 : Math.max(lcs[i + 1][j], lcs[i][j + 1]);
  }
}

// 2) Walk the table backwards to recover the edit script.
const out = [];
let i = n,
  j = m;
while (i > 0 && j > 0) {
  if (A[i - 1] === B[j - 1]) {
    out.push({ op: '=', line: A[i - 1] });
    i--;
    j--;
  } else if (lcs[i - 1][j] >= lcs[i][j - 1]) {
    out.push({ op: '-', line: A[i - 1] });
    i--;
  } else {
    out.push({ op: '+', line: B[j - 1] });
    j--;
  }
}
while (i > 0) {
  out.push({ op: '-', line: A[i - 1] });
  i--;
}
while (j > 0) {
  out.push({ op: '+', line: B[j - 1] });
  j--;
}
return out.reverse();
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="regexExtract" data-tool-id="regexExtract" data-tool-title="regexExtract" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `text` | `STRING` | ✓ | Text to search |
| `pattern` | `STRING` | ✓ | JavaScript-flavored regex pattern |
| `flags` | `STRING` |  | Regex flags (e.g. 'g', 'i', 'gi') |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Returns every match of a JavaScript regex against the input text.
 *
 * - With the `g` flag, every match is returned (matchAll semantics).
 * - Without `g`, the first match (and its capture groups) is returned.
 *
 * Each result item is:  { match, groups: [...], index }
 *
 * Pure ES2024 - uses RegExp, matchAll, match.
 */

if (text == null) return [];
if (pattern == null || pattern === '') throw new Error('pattern required');

const flagsStr = typeof flags === 'string' ? flags : '';
const re = new RegExp(pattern, flagsStr);

if (re.global) {
  // Global flag: collect every match.
  const out = [];
  for (const m of String(text).matchAll(re)) {
    out.push({ match: m[0], groups: Array.from(m).slice(1), index: m.index });
  }
  return out;
}

// Non-global: return at most one match (with its groups).
const m = String(text).match(re);
if (!m) return [];
return [{ match: m[0], groups: Array.from(m).slice(1), index: m.index }];
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="regexReplace" data-tool-id="regexReplace" data-tool-title="regexReplace" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `text` | `STRING` | ✓ | Text to transform |
| `pattern` | `STRING` | ✓ | JavaScript-flavored regex pattern |
| `replacement` | `STRING` | ✓ | Replacement string (supports $1, $2, ...) |
| `flags` | `STRING` |  | Regex flags (e.g. 'g', 'i', 'gi'); without 'g' only the first match is replaced |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Regex-replaces text using a JavaScript-flavoured pattern.
 *
 * Replacement string supports the usual back-references: $1, $2, $&, $`, $'.
 * Add the `g` flag to replace every match; otherwise only the first match
 * is replaced.
 *
 * Pure ES2024 - uses RegExp + String.replace.
 */

if (text == null) return '';
if (pattern == null || pattern === '') throw new Error('pattern required');

const flagsStr = typeof flags === 'string' ? flags : '';
const re = new RegExp(pattern, flagsStr);
return String(text).replace(re, replacement == null ? '' : String(replacement));
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="escapeText" data-tool-id="escapeText" data-tool-title="escapeText" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

html encodes & < > " ' and decodes numeric plus common named entities; json works on the string body without the surrounding quotes (decode also accepts a quoted literal); regex backslash-escapes metacharacters; url uses encodeURIComponent and decodeURIComponent ('+' is not treated as a space). Returns: the converted string.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `text` | `STRING` | ✓ | Text to escape or unescape |
| `format` | `STRING` | ✓ | html \| json \| regex \| url |
| `mode` | `STRING` |  | encode (default) \| decode |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Escapes or unescapes text for one target syntax.
 *
 * - html  : & < > " ' to entities; decode handles numeric entities and common named ones
 *           (unknown named entities are left as they are).
 * - json  : the content of a JSON string literal without the surrounding quotes;
 *           decode also accepts a fully quoted literal.
 * - regex : backslash before . * + ? ^ $ { } ( ) | [ ] \ / -
 * - url   : encodeURIComponent / decodeURIComponent ('+' stays a plus sign).
 *
 * Pure ES2024.
 */

if (text == null) throw new Error('text required');
const syntax = String(format || '').toLowerCase();
const direction = String(mode || 'encode').toLowerCase();
if (!['html', 'json', 'regex', 'url'].includes(syntax))
  throw new Error('format must be html, json, regex or url');
if (direction !== 'encode' && direction !== 'decode')
  throw new Error('mode must be encode or decode');
const source = String(text);

const NAMED_ENTITIES = {
  amp: '&',
  lt: '<',
  gt: '>',
  quot: '"',
  apos: "'",
  nbsp: '\u00A0',
  copy: '\u00A9',
  reg: '\u00AE',
  trade: '\u2122',
  hellip: '\u2026',
  mdash: '\u2014',
  ndash: '\u2013',
  lsquo: '\u2018',
  rsquo: '\u2019',
  ldquo: '\u201C',
  rdquo: '\u201D',
  laquo: '\u00AB',
  raquo: '\u00BB',
  middot: '\u00B7',
  bull: '\u2022',
  euro: '\u20AC',
  pound: '\u00A3',
  yen: '\u00A5',
  cent: '\u00A2',
  deg: '\u00B0',
  times: '\u00D7',
  divide: '\u00F7',
};
const HTML_ESCAPES = {
  '&': '&amp;',
  '<': '&lt;',
  '>': '&gt;',
  '"': '&quot;',
  "'": '&#39;',
};
const REGEX_SPECIALS = /[.*+?^${}()|[\]\\\/-]/g;

function decodeHtml(value) {
  return value.replace(
    /&(#[xX][0-9a-fA-F]+|#[0-9]+|[a-zA-Z][a-zA-Z0-9]*);/g,
    (entity, body) => {
      if (body[0] !== '#')
        return Object.hasOwn(NAMED_ENTITIES, body)
          ? NAMED_ENTITIES[body]
          : entity;
      const codePoint = /^#[xX]/.test(body)
        ? parseInt(body.slice(2), 16)
        : parseInt(body.slice(1), 10);
      return codePoint <= 0x10ffff ? String.fromCodePoint(codePoint) : entity;
    }
  );
}

function decodeJson(value) {
  const quoted =
    value.length >= 2 && value.startsWith('"') && value.endsWith('"')
      ? value
      : '"' + value + '"';
  try {
    return JSON.parse(quoted);
  } catch (e) {
    throw new Error(
      'text is not a valid JSON string body (check escapes and unescaped quotes)'
    );
  }
}

function decodeUrl(value) {
  try {
    return decodeURIComponent(value);
  } catch (e) {
    throw new Error('malformed percent-encoding in text');
  }
}

const handlers = {
  html: {
    encode: (value) => value.replace(/[&<>"']/g, (char) => HTML_ESCAPES[char]),
    decode: decodeHtml,
  },
  json: {
    encode: (value) => JSON.stringify(value).slice(1, -1),
    decode: decodeJson,
  },
  regex: {
    encode: (value) => value.replace(REGEX_SPECIALS, '\\$&'),
    decode: (value) => value.replace(/\\([.*+?^${}()|[\]\\\/-])/g, '$1'),
  },
  url: { encode: encodeURIComponent, decode: decodeUrl },
};

return handlers[syntax][direction](source);
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="urlEncode" data-tool-id="urlEncode" data-tool-title="urlEncode" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `text` | `STRING` | ✓ | Text to URL-encode |
| `mode` | `STRING` |  | encode (default) \| decode |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Percent-encodes a string for safe use inside a URL component, or decodes one.
 *
 * - mode 'encode' (default): encodeURIComponent. Encodes every character outside
 *   A-Z a-z 0-9 - _ . ! ~ * ' ( ); spaces become %20 (NOT '+'); '&', '=', '?', '#'
 *   and other reserved characters are all encoded.
 * - mode 'decode': decodeURIComponent. '+' stays a plus sign; malformed %XX fails.
 *
 * Pure ES2024.
 */

if (text == null) throw new Error('text required');
const action = String(mode || 'encode').toLowerCase();
if (action === 'encode') return encodeURIComponent(String(text));
if (action !== 'decode') throw new Error('mode must be encode or decode');
try {
  return decodeURIComponent(String(text));
} catch (e) {
  throw new Error('malformed percent-encoding in text');
}

```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="htmlToMarkdown" data-tool-id="htmlToMarkdown" data-tool-title="htmlToMarkdown" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Scripts, styles, the head and form controls are dropped, and text is not Markdown-escaped. Relative link and image URLs are resolved against baseUrl when it is given. Returns: { title, markdown }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `html` | `STRING` | ✓ | HTML document or fragment |
| `baseUrl` | `STRING` |  | Absolute http(s) URL used to resolve relative links and images (optional) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * HTML to GitHub-flavoured Markdown over the jsoup tree from safety.parser.html.
 *
 * Pure ES2024.
 */

if (html == null || String(html).trim() === '')
  throw new Error('html required');
if (baseUrl && !/^https?:\/\/[^\s/]+/i.test(String(baseUrl))) {
  throw new Error('baseUrl must be an absolute http(s) URL');
}

const SKIPPED = new Set([
  'script',
  'style',
  'noscript',
  'template',
  'head',
  'iframe',
  'svg',
  'canvas',
  'object',
  'embed',
  'select',
  'textarea',
  'input',
  'button',
]);
const BLOCKS = new Set([
  'address',
  'article',
  'aside',
  'blockquote',
  'body',
  'center',
  'details',
  'dialog',
  'dd',
  'div',
  'dl',
  'dt',
  'fieldset',
  'figcaption',
  'figure',
  'footer',
  'form',
  'h1',
  'h2',
  'h3',
  'h4',
  'h5',
  'h6',
  'header',
  'hr',
  'html',
  'li',
  'main',
  'nav',
  'ol',
  'p',
  'pre',
  'section',
  'summary',
  'table',
  'ul',
]);
const HARD_BREAK = '\\\n';

const nodesOf = (element) => {
  const list = element.childNodes();
  const nodes = [];
  for (let i = 0; i < list.size(); i++) nodes.push(list.get(i));
  return nodes;
};
const tagOf = (node) => String(node.nodeName()).toLowerCase();
const resolve = (raw) => {
  if (!raw || !baseUrl) return raw || '';
  try {
    return String(new URL(raw, String(baseUrl)).href);
  } catch (e) {
    return raw;
  }
};
const target = (url) => (/[\s()]/.test(url) ? '<' + url + '>' : url);
const titlePart = (node) =>
  node.attr('title')
    ? ' "' + node.attr('title').replace(/"/g, '\\"') + '"'
    : '';
const longestBacktickRun = (content) =>
  Math.max(0, ...(content.match(/`+/g) || []).map((run) => run.length));

function wrap(inner, marker) {
  const trimmed = inner.trim();
  if (!trimmed) return inner;
  return (
    inner.match(/^\s*/)[0] + marker + trimmed + marker + inner.match(/\s*$/)[0]
  );
}

function codeSpan(content) {
  const ticks = '`'.repeat(longestBacktickRun(content) + 1);
  const pad = content.startsWith('`') || content.endsWith('`') ? ' ' : '';
  return ticks + pad + content + pad + ticks;
}

function link(node, inner) {
  const href = node.attr('href');
  if (!href || /^javascript:/i.test(href)) return inner;
  const url = resolve(href);
  return (
    '[' + (inner.trim() || url) + '](' + target(url) + titlePart(node) + ')'
  );
}

function image(node) {
  const src = node.attr('src');
  return src
    ? '![' +
        node.attr('alt') +
        '](' +
        target(resolve(src)) +
        titlePart(node) +
        ')'
    : '';
}

function inline(node) {
  const tag = tagOf(node);
  if (tag === '#text') return node.getWholeText().replace(/\s+/g, ' ');
  if (tag.startsWith('#') || SKIPPED.has(tag)) return '';
  if (tag === 'br') return HARD_BREAK;
  if (tag === 'img') return image(node);
  if (['code', 'kbd', 'samp', 'tt'].includes(tag)) return codeSpan(node.text());
  const inner = nodesOf(node).map(inline).join('');
  if (tag === 'strong' || tag === 'b') return wrap(inner, '**');
  if (tag === 'em' || tag === 'i') return wrap(inner, '*');
  if (tag === 'del' || tag === 's' || tag === 'strike')
    return wrap(inner, '~~');
  if (tag === 'a') return link(node, inner);
  return BLOCKS.has(tag) ? ' ' + inner + ' ' : inner;
}

const inlineText = (node) =>
  nodesOf(node)
    .map(inline)
    .join('')
    .replace(/\s*\\\n\s*/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();

function blocks(element) {
  const output = [];
  let buffer = '';
  const flush = () => {
    const paragraph = buffer
      .replace(/ *\\\n */g, HARD_BREAK)
      .replace(/ {2,}/g, ' ')
      .trim()
      .replace(/^(\\\n)+|(\\\n)+$/g, '');
    if (paragraph) output.push(paragraph);
    buffer = '';
  };
  for (const node of nodesOf(element)) {
    const tag = tagOf(node);
    if (BLOCKS.has(tag)) {
      flush();
      output.push(...block(node, tag));
    } else {
      buffer += inline(node);
    }
  }
  flush();
  return output;
}

function fence(node) {
  const code = node.selectFirst('code');
  const language = /(?:^|\s)(?:language|lang)-([\w+#.-]+)/.exec(
    code ? code.className() : node.className()
  );
  const content = node.wholeText().replace(/^\n/, '').replace(/\n$/, '');
  const ticks = '`'.repeat(Math.max(3, longestBacktickRun(content) + 1));
  return ticks + (language ? language[1] : '') + '\n' + content + '\n' + ticks;
}

function list(node, ordered) {
  const start = parseInt(node.attr('start'), 10);
  let number = Number.isNaN(start) ? 1 : start;
  const items = [];
  for (const child of nodesOf(node)) {
    const tag = tagOf(child);
    if (tag === 'li') {
      const marker = ordered ? `${number++}. ` : '- ';
      const lines = blocks(child).join('\n').split('\n');
      const rest = lines
        .slice(1)
        .map((line) => '\n' + (line ? ' '.repeat(marker.length) + line : ''));
      items.push(marker + lines[0] + rest.join(''));
    } else if (tag === 'ul' || tag === 'ol') {
      const nested = list(child, tag === 'ol');
      if (nested)
        items.push(
          nested
            .split('\n')
            .map((line) => '  ' + line)
            .join('\n')
        );
    }
  }
  return items.join('\n');
}

function table(node) {
  const rows = [];
  const rowElements = node.select('tr');
  for (let i = 0; i < rowElements.size(); i++) {
    const cells = nodesOf(rowElements.get(i))
      .filter((cell) => ['th', 'td'].includes(tagOf(cell)))
      .map((cell) => inlineText(cell).replace(/\|/g, '\\|'));
    if (cells.length) rows.push(cells);
  }
  if (!rows.length) return '';
  const width = Math.max(...rows.map((cells) => cells.length));
  const line = (cells) =>
    '| ' +
    Array.from({ length: width }, (unused, index) => cells[index] ?? '').join(
      ' | '
    ) +
    ' |';
  return [
    line(rows[0]),
    '|' + ' --- |'.repeat(width),
    ...rows.slice(1).map(line),
  ].join('\n');
}

function block(node, tag) {
  const heading = /^h([1-6])$/.exec(tag);
  if (heading) {
    const content = inlineText(node);
    return content ? ['#'.repeat(Number(heading[1])) + ' ' + content] : [];
  }
  const nonEmpty = (value) => (value ? [value] : []);
  switch (tag) {
    case 'hr':
      return ['---'];
    case 'pre':
      return [fence(node)];
    case 'ul':
    case 'ol':
      return nonEmpty(list(node, tag === 'ol'));
    case 'table':
      return nonEmpty(table(node));
    case 'dt':
      return nonEmpty(inlineText(node) && '**' + inlineText(node) + '**');
    case 'blockquote': {
      const inner = blocks(node).join('\n\n');
      return nonEmpty(
        inner &&
          inner
            .split('\n')
            .map((line) => (line ? '> ' + line : '>'))
            .join('\n')
      );
    }
    default:
      return blocks(node);
  }
}

const doc = safety.parser.html(String(html));
return {
  title: String(doc.title() || ''),
  markdown: blocks(doc.body()).join('\n\n'),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="markdownToHtml" data-tool-id="markdownToHtml" data-tool-title="markdownToHtml" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

GitHub extensions (tables, task lists) are not rendered. Input up to 1,000,000 characters.

Returns: { html, length }

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `markdown` | `STRING` | ✓ | Markdown text |
| `allowHtml` | `BOOLEAN` |  | Pass raw HTML through instead of escaping it (default false) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Renders CommonMark Markdown to an HTML fragment with the host CommonMark renderer.
 *
 * Raw HTML in the input is escaped unless allowHtml is true.
 * Unsafe URLs such as javascript: are always removed from Markdown links. Raw HTML let through by
 * allowHtml is not sanitized.
 */

if (typeof markdown !== 'string') throw new Error('markdown is required');

const html = safety.text.markdownToHtml(markdown, {
  allowHtml: allowHtml === true,
});
return { html, length: html.length };
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="parseUrl" data-tool-id="parseUrl" data-tool-title="parseUrl" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Repeated query keys become arrays in query, queryParams keeps every pair in order, and '+' in the query decodes to a space. Scheme and host are lower-cased; relative references are parsed too. Returns: { href, scheme, username, password, hostname, port, effectivePort, origin, pathname, pathSegments, query, queryParams: [{ key, value }], fragment, isAbsolute }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `url` | `STRING` |  | URL to parse (mode parse) |
| `mode` | `STRING` |  | parse (default) \| build |
| `parts` | `OBJECT` |  | For mode build: { scheme, hostname, port, username, password, pathname or pathSegments, query: { key: value or [values] }, fragment } with unencoded values |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * RFC 3986 URL parsing with percent-decoding, or building an encoded URL from parts.
 *
 * Pure ES2024.
 */

const DEFAULT_PORTS = { http: 80, https: 443, ws: 80, wss: 443, ftp: 21 };
const action = String(mode || 'parse').toLowerCase();
if (action !== 'parse' && action !== 'build')
  throw new Error('mode must be parse or build');

function decodePart(value, label) {
  try {
    return decodeURIComponent(value);
  } catch (e) {
    throw new Error(`malformed percent-encoding in ${label}: ${value}`);
  }
}

function checkPort(raw) {
  const port = Number(raw);
  if (!/^\d+$/.test(String(raw)) || port > 65535)
    throw new Error('port must be an integer from 0 to 65535: ' + raw);
  return port;
}

function parse(input) {
  if (/\s/.test(input))
    throw new Error(
      'url must not contain whitespace; percent-encode spaces as %20'
    );
  const match =
    /^(?:([a-zA-Z][a-zA-Z0-9+.-]*):)?(?:\/\/([^/?#]*))?([^?#]*)(?:\?([^#]*))?(?:#(.*))?$/s.exec(
      input
    );
  const [, rawScheme, authority, pathname, rawQuery, rawFragment] = match;
  const scheme = (rawScheme || '').toLowerCase();
  let username = '';
  let password = '';
  let hostname = '';
  let port = null;
  let userinfo = '';
  if (authority != null) {
    const at = authority.lastIndexOf('@');
    if (at >= 0) {
      userinfo = authority.slice(0, at);
      const colon = userinfo.indexOf(':');
      username = decodePart(
        colon < 0 ? userinfo : userinfo.slice(0, colon),
        'username'
      );
      password =
        colon < 0 ? '' : decodePart(userinfo.slice(colon + 1), 'password');
    }
    const hostMatch = /^(\[[0-9a-fA-F:.]+\]|[^:[\]]*)(?::(\d*))?$/.exec(
      authority.slice(at + 1)
    );
    if (!hostMatch)
      throw new Error('invalid host or port: ' + authority.slice(at + 1));
    hostname = hostMatch[1].toLowerCase();
    if (hostMatch[2]) port = checkPort(hostMatch[2]);
  }
  const pairs = [];
  for (const pair of (rawQuery || '').split('&')) {
    if (!pair) continue;
    const eq = pair.indexOf('=');
    const decodeQuery = (value) =>
      decodePart(value.replace(/\+/g, ' '), 'query');
    pairs.push({
      key: decodeQuery(eq < 0 ? pair : pair.slice(0, eq)),
      value: eq < 0 ? '' : decodeQuery(pair.slice(eq + 1)),
    });
  }
  const grouped = new Map();
  for (const { key, value } of pairs) {
    grouped.set(
      key,
      grouped.has(key) ? [].concat(grouped.get(key), value) : value
    );
  }
  const shownPort =
    port != null && port !== DEFAULT_PORTS[scheme] ? ':' + port : '';
  return {
    href:
      (scheme ? scheme + ':' : '') +
      (authority != null
        ? '//' +
          (userinfo ? userinfo + '@' : '') +
          hostname +
          (port != null ? ':' + port : '')
        : '') +
      pathname +
      (rawQuery != null ? '?' + rawQuery : '') +
      (rawFragment != null ? '#' + rawFragment : ''),
    scheme,
    username,
    password,
    hostname,
    port,
    effectivePort: port ?? DEFAULT_PORTS[scheme] ?? null,
    origin: scheme && hostname ? `${scheme}://${hostname}${shownPort}` : null,
    pathname,
    pathSegments: pathname
      .split('/')
      .filter(Boolean)
      .map((segment) => decodePart(segment, 'path')),
    query: Object.fromEntries(grouped),
    queryParams: pairs,
    fragment: rawFragment == null ? '' : decodePart(rawFragment, 'fragment'),
    isAbsolute: Boolean(scheme),
  };
}

function build(rawParts) {
  const parts = rawParts == null ? {} : JSON.parse(JSON.stringify(rawParts));
  if (typeof parts !== 'object' || Array.isArray(parts))
    throw new Error('parts must be an object');
  const scheme = String(parts.scheme || '')
    .replace(/:$/, '')
    .toLowerCase();
  if (!/^[a-z][a-z0-9+.-]*$/.test(scheme))
    throw new Error('parts.scheme required, for example https');
  const hostname = String(parts.hostname || '');
  if (!/^(?:[\p{L}\p{N}.-]+|\[[0-9a-fA-F:.]+\])$/u.test(hostname))
    throw new Error('parts.hostname required, for example example.com');
  const encode = (value) => encodeURIComponent(String(value));
  const userinfo = parts.username
    ? encode(parts.username) +
      (parts.password ? ':' + encode(parts.password) : '') +
      '@'
    : '';
  const port =
    parts.port == null || parts.port === '' ? '' : ':' + checkPort(parts.port);
  const pathname = typeof parts.pathname === 'string' ? parts.pathname : '';
  const segments = Array.isArray(parts.pathSegments)
    ? parts.pathSegments
    : pathname.split('/').filter(Boolean);
  const trailingSlash =
    segments.length && pathname.length > 1 && pathname.endsWith('/') ? '/' : '';
  const path = '/' + segments.map(encode).join('/') + trailingSlash;
  const query = [];
  for (const [key, value] of Object.entries(parts.query || {})) {
    for (const item of [].concat(value))
      if (item != null) query.push(encode(key) + '=' + encode(item));
  }
  const fragment = parts.fragment ? '#' + encode(parts.fragment) : '';
  return parse(
    `${scheme}://${userinfo}${hostname}${port}${path}${query.length ? '?' + query.join('&') : ''}${fragment}`
  );
}

if (action === 'build') return build(parts);
if (url == null || String(url).trim() === '')
  throw new Error('url required for mode=parse');
return parse(String(url).trim());
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="semverCompare" data-tool-id="semverCompare" data-tool-title="semverCompare" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Actions: compare (version vs other), sort (versions), satisfies (version and/or versions against range), and bump (version by release: major, minor, patch or prerelease, optional preid). Ranges support < <= > >= =, ^, ~, x-ranges (1.x, 1.2.\*, \*), space for AND and || for OR; a prerelease matches only a comparator with a prerelease on the same major.minor.patch unless `includePrerelease` is true. Returns per action: compare { version, other, result: -1|0|1, relation, difference }, sort { sorted }, satisfies { range, satisfies?, matching?, minSatisfying?, maxSatisfying? }, bump { version, release, next }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `action` | `STRING` | ✓ | compare \| sort \| satisfies \| bump |
| `version` | `STRING` |  | Version for compare, satisfies and bump |
| `other` | `STRING` |  | Second version for compare |
| `versions` | `ARRAY` |  | Version list for sort and satisfies |
| `range` | `STRING` |  | Range for satisfies, for example '^1.2.0 \|\| >=2.0.0-rc.0' |
| `release` | `STRING` |  | major \| minor \| patch \| prerelease, for bump |
| `preid` | `STRING` |  | Prerelease identifier for bump, for example beta |
| `includePrerelease` | `BOOLEAN` |  | Let prereleases satisfy ranges without a matching prerelease comparator (default false) |
| `descending` | `BOOLEAN` |  | Sort newest first (default false) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Semantic Versioning 2.0.0 compare, sort, satisfies and bump with npm-style ranges.
 *
 * Pure ES2024.
 */

const SEMVER =
  /^(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)(?:-((?:0|[1-9]\d*|\d*[a-zA-Z-][0-9a-zA-Z-]*)(?:\.(?:0|[1-9]\d*|\d*[a-zA-Z-][0-9a-zA-Z-]*))*))?(?:\+([0-9a-zA-Z-]+(?:\.[0-9a-zA-Z-]+)*))?$/;
const PARTIAL =
  /^v?(\*|x|X|\d+)?(?:\.(\*|x|X|\d+))?(?:\.(\*|x|X|\d+))?(?:-([0-9A-Za-z.-]+))?(?:\+[0-9A-Za-z.-]+)?$/;
const RELEASES = ['major', 'minor', 'patch', 'prerelease'];
const LOWEST = ['0'];
const verb = String(action || '').toLowerCase();
const make = (major, minor, patch, prerelease = []) => ({
  major,
  minor,
  patch,
  prerelease,
});
const format = (version) =>
  `${version.major}.${version.minor}.${version.patch}` +
  (version.prerelease.length ? '-' + version.prerelease.join('.') : '');

function parse(raw, label) {
  const match = SEMVER.exec(
    String(raw ?? '')
      .trim()
      .replace(/^[=v]+/i, '')
  );
  if (!match)
    throw new Error(`${label} is not a valid semantic version: ${raw}`);
  const numbers = match.slice(1, 4).map(Number);
  if (!numbers.every(Number.isSafeInteger))
    throw new Error(`${label} has a component above 2^53: ${raw}`);
  return {
    ...make(...numbers, match[4] ? match[4].split('.') : []),
    build: match[5] ? match[5].split('.') : [],
  };
}

function compareIdentifiers(left, right) {
  const leftNumeric = /^\d+$/.test(left);
  const rightNumeric = /^\d+$/.test(right);
  if (leftNumeric && rightNumeric)
    return Math.sign(Number(left) - Number(right));
  if (leftNumeric !== rightNumeric) return leftNumeric ? -1 : 1;
  return left < right ? -1 : left > right ? 1 : 0;
}

function compare(left, right) {
  for (const key of ['major', 'minor', 'patch']) {
    if (left[key] !== right[key]) return left[key] < right[key] ? -1 : 1;
  }
  const [leftPre, rightPre] = [left.prerelease, right.prerelease];
  if (!leftPre.length || !rightPre.length)
    return Math.sign(rightPre.length - leftPre.length) || 0;
  for (let i = 0; i < Math.min(leftPre.length, rightPre.length); i++) {
    const result = compareIdentifiers(leftPre[i], rightPre[i]);
    if (result) return result;
  }
  return Math.sign(leftPre.length - rightPre.length);
}

function partial(text) {
  const match = PARTIAL.exec(text);
  if (!match) throw new Error('invalid version in range: ' + text);
  const parts = match.slice(1, 4);
  const wildcard = parts.findIndex(
    (part) => part === undefined || /^[*xX]$/.test(part)
  );
  const specified = wildcard < 0 ? 3 : wildcard;
  const numbers = parts.map((part, index) =>
    index < specified ? Number(part) : 0
  );
  return {
    ...make(...numbers, specified === 3 && match[4] ? match[4].split('.') : []),
    specified,
  };
}

const nextUp = (target) =>
  target.specified === 1
    ? make(target.major + 1, 0, 0, LOWEST)
    : make(target.major, target.minor + 1, 0, LOWEST);

function caret(target) {
  if (target.specified === 0) return [];
  let upper = make(0, 0, target.patch + 1, LOWEST);
  if (target.major > 0 || target.specified === 1)
    upper = make(target.major + 1, 0, 0, LOWEST);
  else if (target.minor > 0 || target.specified === 2)
    upper = make(0, target.minor + 1, 0, LOWEST);
  return [
    { op: '>=', version: target },
    { op: '<', version: upper },
  ];
}

function tilde(target) {
  if (target.specified === 0) return [];
  const upper =
    target.specified === 1
      ? nextUp(target)
      : make(target.major, target.minor + 1, 0, LOWEST);
  return [
    { op: '>=', version: target },
    { op: '<', version: upper },
  ];
}

function primitive(op, target) {
  if (target.specified === 0)
    return op === '<' || op === '>'
      ? [{ op: '<', version: make(0, 0, 0, LOWEST) }]
      : [];
  if (target.specified === 3) return [{ op: op || '=', version: target }];
  const floor = make(target.major, target.minor, 0);
  switch (op) {
    case '>':
      return [{ op: '>=', version: { ...nextUp(target), prerelease: [] } }];
    case '>=':
      return [{ op: '>=', version: floor }];
    case '<':
      return [{ op: '<', version: { ...floor, prerelease: LOWEST } }];
    case '<=':
      return [{ op: '<', version: nextUp(target) }];
    default:
      return [
        { op: '>=', version: floor },
        { op: '<', version: nextUp(target) },
      ];
  }
}

function parseRange(text) {
  return String(text)
    .split('||')
    .map((setText) => {
      const normalized = setText
        .trim()
        .replace(/(<=|>=|<|>|=|\^|~>?)\s+/g, '$1');
      return normalized
        .split(/\s+/)
        .filter(Boolean)
        .flatMap((token) => {
          const [, op = '', rest] = /^(<=|>=|<|>|=|\^|~>?)?(.*)$/.exec(token);
          if (op === '^') return caret(partial(rest));
          if (op.startsWith('~')) return tilde(partial(rest));
          return primitive(op, partial(rest));
        });
    });
}

function satisfies(candidate, sets) {
  const passes = ({ op, version }) => {
    const result = compare(candidate, version);
    return {
      '<': result < 0,
      '<=': result <= 0,
      '>': result > 0,
      '>=': result >= 0,
      '=': result === 0,
    }[op];
  };
  const sameTuplePrerelease = ({ version }) =>
    version.prerelease.length > 0 &&
    version.major === candidate.major &&
    version.minor === candidate.minor &&
    version.patch === candidate.patch;
  return sets.some(
    (comparators) =>
      comparators.every(passes) &&
      (!candidate.prerelease.length ||
        includePrerelease === true ||
        comparators.some(sameTuplePrerelease))
  );
}

function bump(current, release, identifier) {
  if (!RELEASES.includes(release))
    throw new Error('release must be one of: ' + RELEASES.join(', '));
  if (identifier && !/^[0-9A-Za-z-]+$/.test(identifier))
    throw new Error('preid must contain only [0-9A-Za-z-]');
  const next = make(current.major, current.minor, current.patch, []);
  const pre = current.prerelease;
  if (release === 'major') {
    if (!(pre.length && current.minor === 0 && current.patch === 0))
      next.major += 1;
    [next.minor, next.patch] = [0, 0];
  } else if (release === 'minor') {
    if (!(pre.length && current.patch === 0)) next.minor += 1;
    next.patch = 0;
  } else if (release === 'patch') {
    if (!pre.length) next.patch += 1;
  } else if (!pre.length || (identifier && pre[0] !== identifier)) {
    if (!pre.length) next.patch += 1;
    next.prerelease = identifier ? [identifier, '0'] : ['0'];
  } else {
    const lastNumeric = pre.findLastIndex((part) => /^\d+$/.test(part));
    next.prerelease =
      lastNumeric < 0
        ? [...pre, '0']
        : pre.map((part, index) =>
            index === lastNumeric ? String(Number(part) + 1) : part
          );
  }
  return format(next);
}

const required = (value, name) => {
  if (value == null || String(value).trim() === '')
    throw new Error(`${name} required for action=${verb}`);
  return value;
};
const versionList = () => {
  if (!Array.isArray(versions))
    throw new Error(
      `versions must be an array of version strings for action=${verb}`
    );
  return versions.map((raw) => ({
    raw: String(raw).trim(),
    version: parse(raw, 'versions entry'),
  }));
};
const ascending = (left, right) => compare(left.version, right.version);

switch (verb) {
  case 'compare': {
    const left = parse(required(version, 'version'), 'version');
    const right = parse(required(other, 'other'), 'other');
    const result = compare(left, right);
    const difference =
      result === 0
        ? null
        : (['major', 'minor', 'patch'].find(
            (key) => left[key] !== right[key]
          ) ?? 'prerelease');
    return {
      version: format(left),
      other: format(right),
      result,
      relation: ['less', 'equal', 'greater'][result + 1],
      difference,
    };
  }
  case 'sort': {
    const sorted = versionList().sort(
      descending === true ? (left, right) => ascending(right, left) : ascending
    );
    return { sorted: sorted.map((entry) => entry.raw) };
  }
  case 'satisfies': {
    const sets = parseRange(required(range, 'range'));
    const result = { range: String(range).trim() };
    if (version != null && String(version).trim() !== '')
      result.satisfies = satisfies(parse(version, 'version'), sets);
    if (Array.isArray(versions) && versions.length) {
      const matching = versionList()
        .filter((entry) => satisfies(entry.version, sets))
        .sort(ascending);
      result.matching = matching.map((entry) => entry.raw);
      result.minSatisfying = matching.length ? matching[0].raw : null;
      result.maxSatisfying = matching.length
        ? matching[matching.length - 1].raw
        : null;
    }
    if (!('satisfies' in result) && !('matching' in result))
      throw new Error('version or versions required for action=satisfies');
    return result;
  }
  case 'bump': {
    const current = parse(required(version, 'version'), 'version');
    const kind = String(required(release, 'release')).toLowerCase();
    return {
      version: format(current),
      release: kind,
      next: bump(current, kind, preid ? String(preid) : null),
    };
  }
  default:
    throw new Error('action must be compare, sort, satisfies or bump');
}
```

</details>

</div>
</div>

</div>

## Data formats { #data-formats }

Query, format, diff and validate JSON, aggregate rows, convert between JSON, CSV, YAML and XML, and encode text as Base64 or hex.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="queryJson" data-tool-id="queryJson" data-tool-title="queryJson" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Filter literals are numbers, quoted strings, true, false and null. Returns: { syntax: pointer|jsonpath, count, paths, values }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `json` | `STRING` | ✓ | JSON document as text |
| `path` | `STRING` | ✓ | JSON Pointer ('/store/books/0') or JSONPath ('$.store.books[\*].title') |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * JSON Pointer (RFC 6901) or JSONPath-subset query over a JSON document.
 *
 * Pure ES2024.
 */

if (path == null) throw new Error('path required');
let document;
if (typeof json === 'string') {
  try {
    document = JSON.parse(json);
  } catch (e) {
    throw new Error('json is not valid JSON: ' + e.message);
  }
} else {
  document = JSON.parse(JSON.stringify(json ?? null));
}
const expression = String(path).trim();

const isObject = (value) =>
  value !== null && typeof value === 'object' && !Array.isArray(value);
const memberPath = (base, key) =>
  /^[A-Za-z_$][\w$]*$/.test(key)
    ? `${base}.${key}`
    : `${base}['${key.replace(/\\/g, '\\\\').replace(/'/g, "\\'")}']`;

function byPointer(pointer) {
  if (pointer === '') return [{ path: '', value: document }];
  if (!pointer.startsWith('/'))
    throw new Error("JSON Pointer must be empty or start with '/'");
  if (/~[^01]|~$/.test(pointer))
    throw new Error(
      "invalid JSON Pointer escape; use ~0 for '~' and ~1 for '/'"
    );
  let value = document;
  for (const token of pointer
    .slice(1)
    .split('/')
    .map((part) => part.replace(/~1/g, '/').replace(/~0/g, '~'))) {
    if (
      Array.isArray(value) &&
      /^(0|[1-9]\d*)$/.test(token) &&
      Number(token) < value.length
    )
      value = value[Number(token)];
    else if (isObject(value) && Object.hasOwn(value, token))
      value = value[token];
    else return [];
  }
  return [{ path: pointer, value }];
}

function splitOutside(text, separator) {
  const parts = [];
  let quote = null;
  let start = 0;
  for (let i = 0; i < text.length; i++) {
    if (quote) {
      if (text[i] === '\\') i += 1;
      else if (text[i] === quote) quote = null;
    } else if (text[i] === "'" || text[i] === '"') {
      quote = text[i];
    } else if (text.startsWith(separator, i)) {
      parts.push(text.slice(start, i));
      start = i + separator.length;
      i += separator.length - 1;
    }
  }
  return [...parts, text.slice(start)];
}

const unquote = (text) => text.slice(1, -1).replace(/\\(.)/g, '$1');

function literal(text) {
  if (/^-?\d+(\.\d+)?([eE][+-]?\d+)?$/.test(text)) return Number(text);
  if (/^'(?:[^'\\]|\\.)*'$|^"(?:[^"\\]|\\.)*"$/.test(text))
    return unquote(text);
  if (text in { true: 1, false: 1, null: 1 }) return JSON.parse(text);
  throw new Error('unsupported filter literal: ' + text);
}

function condition(text) {
  const match =
    /^(!?)\s*@((?:\.[A-Za-z_$][\w$-]*|\[(?:'[^']*'|"[^"]*"|\d+)\])*)\s*(?:(==|!=|<=|>=|<|>)\s*(.+))?$/s.exec(
      text.trim()
    );
  if (!match || (match[1] && match[3]))
    throw new Error('unsupported filter condition: ' + text.trim());
  const fields = [
    ...match[2].matchAll(/\.([A-Za-z_$][\w$-]*)|\[('[^']*'|"[^"]*"|\d+)\]/g),
  ].map(
    (part) => part[1] ?? (/^\d+$/.test(part[2]) ? part[2] : unquote(part[2]))
  );
  return {
    negate: Boolean(match[1]),
    fields,
    op: match[3] ?? null,
    expected: match[3] ? literal(match[4].trim()) : undefined,
  };
}

function bracket(content) {
  if (content === '*') return { type: 'wildcard' };
  const filter = /^\?\s*\((.*)\)$/s.exec(content);
  if (filter)
    return {
      type: 'filter',
      any: splitOutside(filter[1], '||').map((part) =>
        splitOutside(part, '&&').map(condition)
      ),
    };
  if (/^-?\d+(\s*,\s*-?\d+)*$/.test(content))
    return { type: 'index', indices: content.split(',').map(Number) };
  const names = splitOutside(content, ',').map((part) => part.trim());
  if (
    names.every((name) => /^'(?:[^'\\]|\\.)*'$|^"(?:[^"\\]|\\.)*"$/.test(name))
  )
    return { type: 'name', names: names.map(unquote) };
  throw new Error(`unsupported JSONPath selector [${content}]`);
}

function closingBracket(text, open) {
  let depth = 0;
  let quote = null;
  for (let i = open; i < text.length; i++) {
    const char = text[i];
    if (quote) {
      if (char === '\\') i += 1;
      else if (char === quote) quote = null;
    } else if (char === "'" || char === '"') {
      quote = char;
    } else if (char === '[') {
      depth += 1;
    } else if (char === ']' && --depth === 0) {
      return i;
    }
  }
  throw new Error(`invalid JSONPath at position ${open}: missing ']'`);
}

function parsePath(text) {
  const segments = [];
  let position = 1;
  while (position < text.length) {
    const recursive = text.startsWith('..', position);
    if (recursive) position += 2;
    else if (text[position] === '.') position += 1;
    else if (text[position] !== '[')
      throw new Error(
        `invalid JSONPath at position ${position}: expected '.' or '['`
      );
    if (text[position] === '[') {
      const close = closingBracket(text, position);
      segments.push({
        recursive,
        selector: bracket(text.slice(position + 1, close).trim()),
      });
      position = close + 1;
    } else {
      const name = /^(\*|[^.[\]\s]+)/.exec(text.slice(position));
      if (!name)
        throw new Error(
          `invalid JSONPath at position ${position}: expected a member name`
        );
      segments.push({
        recursive,
        selector:
          name[1] === '*'
            ? { type: 'wildcard' }
            : { type: 'name', names: [name[1]] },
      });
      position += name[1].length;
    }
  }
  return segments;
}

function children(node) {
  if (Array.isArray(node.value))
    return node.value.map((value, index) => ({
      path: `${node.path}[${index}]`,
      value,
    }));
  if (isObject(node.value))
    return Object.entries(node.value).map(([key, value]) => ({
      path: memberPath(node.path, key),
      value,
    }));
  return [];
}

const descendantsOrSelf = (node) => [
  node,
  ...children(node).flatMap(descendantsOrSelf),
];

function field(value, fields) {
  for (const key of fields) {
    if (Array.isArray(value) && /^\d+$/.test(key)) value = value[Number(key)];
    else if (isObject(value) && Object.hasOwn(value, key)) value = value[key];
    else return undefined;
  }
  return value;
}

function holds(test, value) {
  const actual = field(value, test.fields);
  if (!test.op)
    return test.negate ? actual === undefined : actual !== undefined;
  if (test.op === '==') return actual === test.expected;
  if (test.op === '!=') return actual !== undefined && actual !== test.expected;
  if (
    typeof actual !== typeof test.expected ||
    !['number', 'string'].includes(typeof actual)
  )
    return false;
  return {
    '<': actual < test.expected,
    '<=': actual <= test.expected,
    '>': actual > test.expected,
    '>=': actual >= test.expected,
  }[test.op];
}

function select(node, selector) {
  const { value } = node;
  switch (selector.type) {
    case 'wildcard':
      return children(node);
    case 'name':
      return isObject(value)
        ? selector.names
            .filter((name) => Object.hasOwn(value, name))
            .map((name) => ({
              path: memberPath(node.path, name),
              value: value[name],
            }))
        : [];
    case 'index':
      return Array.isArray(value)
        ? selector.indices
            .map((index) => (index < 0 ? value.length + index : index))
            .filter((index) => index >= 0 && index < value.length)
            .map((index) => ({
              path: `${node.path}[${index}]`,
              value: value[index],
            }))
        : [];
    default:
      return children(node).filter((child) =>
        selector.any.some((all) =>
          all.every((test) => holds(test, child.value))
        )
      );
  }
}

let matches;
if (expression === '' || expression.startsWith('/')) {
  matches = byPointer(expression);
} else if (expression.startsWith('$')) {
  matches = [{ path: '$', value: document }];
  for (const segment of parsePath(expression)) {
    matches = matches.flatMap((node) =>
      (segment.recursive ? descendantsOrSelf(node) : [node]).flatMap(
        (candidate) => select(candidate, segment.selector)
      )
    );
  }
} else {
  throw new Error(
    "path must be a JSON Pointer ('/a/0') or a JSONPath starting with '$'"
  );
}

return {
  syntax: expression.startsWith('$') ? 'jsonpath' : 'pointer',
  count: matches.length,
  paths: matches.map((match) => match.path),
  values: matches.map((match) => match.value),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="formatJson" data-tool-id="formatJson" data-tool-title="formatJson" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

On a syntax error it reports the message with 1-based line and column instead of output. Returns: { valid: true, output } or { valid: false, error, line, column, position }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `json` | `STRING` | ✓ | JSON text |
| `mode` | `STRING` |  | pretty (default) \| minify |
| `indent` | `INTEGER` |  | Spaces per level for pretty, 1 to 8 (default 2) |
| `sortKeys` | `BOOLEAN` |  | Sort object keys (default false) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Validates and re-formats JSON text. Numbers and string escapes are copied verbatim,
 * so big integers and unicode escapes survive unchanged; duplicate keys are kept.
 * On a syntax error returns { valid: false, error, line, column, position } instead of output.
 *
 * Pure ES2024.
 */

if (json == null) throw new Error('json required');
const style = String(mode || 'pretty').toLowerCase();
if (style !== 'pretty' && style !== 'minify')
  throw new Error('mode must be pretty or minify');
const width = indent == null ? 2 : Number(indent);
if (!Number.isInteger(width) || width < 1 || width > 8)
  throw new Error('indent must be an integer from 1 to 8');

const source = String(json).replace(/^\uFEFF/, '');
const SPACE = /[ \t\n\r]*/y;
const STRING = /"(?:[^"\\\u0000-\u001F]|\\(?:["\\/bfnrt]|u[0-9a-fA-F]{4}))*"/y;
const NUMBER = /-?(?:0|[1-9]\d*)(?:\.\d+)?(?:[eE][+-]?\d+)?/y;
const MAX_DEPTH = 512;
let position = 0;

class JsonSyntaxError extends Error {
  constructor(message, at) {
    super(message);
    this.at = at;
  }
}
const fail = (message, at = position) => {
  throw new JsonSyntaxError(
    position >= source.length && at === position
      ? 'unexpected end of input'
      : message,
    at
  );
};

function token(pattern) {
  pattern.lastIndex = position;
  const match = pattern.exec(source);
  if (!match) return null;
  position = pattern.lastIndex;
  return match[0];
}

function string() {
  const raw = token(STRING);
  if (raw !== null) return raw;
  for (let cursor = position + 1; cursor < source.length; cursor++) {
    const char = source[cursor];
    if (char === '\\') {
      if (
        !/^(?:["\\/bfnrt]|u[0-9a-fA-F]{4})/.test(
          source.slice(cursor + 1, cursor + 6)
        )
      )
        fail('invalid escape sequence in string', cursor);
      cursor += 1;
    } else if (char < ' ') {
      fail(
        'control character in string; escape it as \\n, \\t or \\u00XX',
        cursor
      );
    }
  }
  return fail('unterminated string');
}

function value(depth) {
  if (depth > MAX_DEPTH) fail(`nesting deeper than ${MAX_DEPTH} levels`);
  token(SPACE);
  const char = source[position];
  if (char === '{') return members(depth, '}');
  if (char === '[') return members(depth, ']');
  if (char === '"') return { raw: string() };
  if (char === '-' || (char >= '0' && char <= '9')) {
    const number = token(NUMBER);
    if (number === null || /[0-9.eE+-]/.test(source[position] ?? ''))
      fail('invalid number');
    return { raw: number };
  }
  for (const word of ['true', 'false', 'null']) {
    if (source.startsWith(word, position)) {
      position += word.length;
      return { raw: word };
    }
  }
  return fail(`unexpected character '${char}'`);
}

function members(depth, close) {
  const isObject = close === '}';
  const entries = [];
  position += 1;
  token(SPACE);
  if (source[position] === close) {
    position += 1;
    return isObject ? { entries } : { items: entries };
  }
  for (;;) {
    token(SPACE);
    let key = null;
    if (isObject) {
      if (source[position] !== '"')
        fail(
          source[position] === '}'
            ? 'trailing comma in object'
            : 'expected a double-quoted property name'
        );
      key = string();
      token(SPACE);
      if (source[position] !== ':') fail("expected ':' after property name");
      position += 1;
    } else if (source[position] === ']') {
      fail('trailing comma in array');
    }
    entries.push(isObject ? [key, value(depth + 1)] : value(depth + 1));
    token(SPACE);
    if (source[position] === ',') {
      position += 1;
    } else if (source[position] === close) {
      position += 1;
      return isObject ? { entries } : { items: entries };
    } else {
      fail(`expected ',' or '${close}'`);
    }
  }
}

function emit(node, level) {
  if (node.raw !== undefined) return node.raw;
  const pretty = style === 'pretty';
  const inner = pretty ? '\n' + ' '.repeat(width * (level + 1)) : '';
  const outer = pretty ? '\n' + ' '.repeat(width * level) : '';
  if (node.items) {
    return node.items.length
      ? '[' +
          node.items.map((item) => inner + emit(item, level + 1)).join(',') +
          outer +
          ']'
      : '[]';
  }
  const entries =
    sortKeys === true
      ? [...node.entries].sort(([left], [right]) =>
          JSON.parse(left) < JSON.parse(right)
            ? -1
            : JSON.parse(left) > JSON.parse(right)
              ? 1
              : 0
        )
      : node.entries;
  if (!entries.length) return '{}';
  return (
    '{' +
    entries
      .map(
        ([key, child]) =>
          inner + key + (pretty ? ': ' : ':') + emit(child, level + 1)
      )
      .join(',') +
    outer +
    '}'
  );
}

try {
  const root = value(0);
  token(SPACE);
  if (position < source.length) fail('unexpected data after the JSON value');
  return { valid: true, output: emit(root, 0) };
} catch (e) {
  if (!(e instanceof JsonSyntaxError)) throw e;
  const before = source.slice(0, e.at);
  return {
    valid: false,
    error: e.message,
    line: before.split('\n').length,
    column: e.at - before.lastIndexOf('\n'),
    position: e.at,
  };
}
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="diffJson" data-tool-id="diffJson" data-tool-title="diffJson" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Objects are compared by key, arrays by index, and a type change counts as one change. Returns: { equal, summary: { added, removed, changed }, truncated, changes: [{ op, path, oldValue?, newValue? }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `left` | `STRING` | ✓ | Original JSON text |
| `right` | `STRING` | ✓ | Changed JSON text |
| `maxChanges` | `INTEGER` |  | Maximum changes listed, 1 to 10000 (default 1000); summary counts all |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Structural diff of two JSON documents. Objects are compared by key, arrays by index
 * (extra trailing elements are added/removed), and a type change is one 'changed' entry.
 * Paths are JSON Pointers ('' is the whole document).
 *
 * Pure ES2024.
 */

const limit = maxChanges == null ? 1000 : Number(maxChanges);
if (!Number.isInteger(limit) || limit < 1 || limit > 10000)
  throw new Error('maxChanges must be an integer from 1 to 10000');

function parseSide(raw, label) {
  if (raw == null) throw new Error(`${label} required`);
  if (typeof raw !== 'string') return JSON.parse(JSON.stringify(raw));
  try {
    return JSON.parse(raw);
  } catch (e) {
    throw new Error(`${label} is not valid JSON: ${e.message}`);
  }
}

const before = parseSide(left, 'left');
const after = parseSide(right, 'right');
const changes = [];
const summary = { added: 0, removed: 0, changed: 0 };
const kind = (value) =>
  value === null ? 'null' : Array.isArray(value) ? 'array' : typeof value;
const child = (path, key) =>
  `${path}/${String(key).replace(/~/g, '~0').replace(/\//g, '~1')}`;

function record(op, path, oldValue, newValue) {
  summary[op] += 1;
  if (changes.length >= limit) return;
  const change = { op, path };
  if (op !== 'added') change.oldValue = oldValue;
  if (op !== 'removed') change.newValue = newValue;
  changes.push(change);
}

function walk(oldValue, newValue, path) {
  const type = kind(oldValue);
  if (type !== kind(newValue)) {
    record('changed', path, oldValue, newValue);
  } else if (type === 'array') {
    const shared = Math.min(oldValue.length, newValue.length);
    for (let i = 0; i < shared; i++)
      walk(oldValue[i], newValue[i], child(path, i));
    for (let i = shared; i < oldValue.length; i++)
      record('removed', child(path, i), oldValue[i]);
    for (let i = shared; i < newValue.length; i++)
      record('added', child(path, i), undefined, newValue[i]);
  } else if (type === 'object') {
    for (const key of Object.keys(oldValue)) {
      if (Object.hasOwn(newValue, key))
        walk(oldValue[key], newValue[key], child(path, key));
      else record('removed', child(path, key), oldValue[key]);
    }
    for (const key of Object.keys(newValue)) {
      if (!Object.hasOwn(oldValue, key))
        record('added', child(path, key), undefined, newValue[key]);
    }
  } else if (oldValue !== newValue) {
    record('changed', path, oldValue, newValue);
  }
}

walk(before, after, '');
const total = summary.added + summary.removed + summary.changed;
return {
  equal: total === 0,
  summary,
  truncated: total > changes.length,
  changes,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="validateJsonSchema" data-tool-id="validateJsonSchema" data-tool-title="validateJsonSchema" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

References resolve only inside the schema; remote $ref URLs are refused. At most 100 errors are listed, each with a JSON Pointer path ('' is the document root).

Returns: { valid, errorCount, errors: [{ path, keyword, message }] }

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `schema` | `STRING` | ✓ | JSON Schema as JSON text |
| `data` | `STRING` | ✓ | JSON document to validate, as JSON text |
| `draft` | `STRING` |  | 2020-12 (default) \| 2019-09 \| 7 \| 6 \| 4; a $schema keyword in the schema takes precedence |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Validates a JSON document against a JSON Schema with the host validator
 * (networknt json-schema-validator, full keyword support).
 *
 * schema and data may be JSON text or already-parsed values.
 * Only references inside the schema (and the standard meta-schemas) resolve;
 * remote $ref URLs are refused.
 */

function parseJson(value, label) {
  if (typeof value !== 'string') return value;
  try {
    return JSON.parse(value);
  } catch (e) {
    throw new Error(label + ' is not valid JSON: ' + e.message);
  }
}

if (schema == null || schema === '') throw new Error('schema is required');
if (data === undefined) throw new Error('data is required');

const parsedSchema = parseJson(schema, 'schema');
const parsedData = parseJson(data, 'data');
const result = safety.json.validate(parsedSchema, parsedData, {
  draft: draft || '2020-12',
});

return {
  valid: result.valid,
  errorCount: result.errorCount,
  errors: Array.from(result.errors).map((error) => ({
    path: error.path,
    keyword: error.keyword,
    message: error.message,
  })),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="aggregateRows" data-tool-id="aggregateRows" data-tool-title="aggregateRows" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Aggregations are "op:field[:alias]" strings or { op, field, as } objects; the default is a row count, and the default alias is op\_field. Blank values are skipped, numeric strings count as numbers, and sum or avg fail on other values. Returns: { columns, rowCount, groupCount, rows: [{ &lt;groupBy fields>, &lt;aggregates or pivot columns> }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `rows` | `ARRAY` | ✓ | Array of objects (or a JSON array string) |
| `groupBy` | `ARRAY` |  | Field names to group by (dot paths allowed); empty means one group |
| `aggregations` | `ARRAY` |  | Aggregations such as ["sum:amount", "count", "avg:price:avgPrice"] |
| `pivot` | `STRING` |  | Field whose distinct values become columns (optional) |
| `sortBy` | `STRING` |  | Result column to sort by (optional) |
| `sortOrder` | `STRING` |  | asc (default) \| desc |
| `limit` | `INTEGER` |  | Maximum number of result rows (optional) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * GROUP BY with sum, avg, count, min, max and distinctCount, optional pivot, sort and limit.
 *
 * Pure ES2024.
 */

const OPS = {
  sum: 'sum',
  avg: 'avg',
  count: 'count',
  min: 'min',
  max: 'max',
  distinctcount: 'distinctCount',
};

function plain(value, label) {
  if (typeof value !== 'string')
    return JSON.parse(JSON.stringify(value ?? null));
  try {
    return JSON.parse(value);
  } catch (e) {
    throw new Error(`${label} is not valid JSON: ${e.message}`);
  }
}

const data = plain(rows, 'rows');
if (!Array.isArray(data)) throw new Error('rows must be an array of objects');
data.forEach((row, index) => {
  if (row === null || typeof row !== 'object' || Array.isArray(row))
    throw new Error(`rows[${index}] is not an object`);
});

const keys =
  groupBy == null || groupBy === ''
    ? []
    : Array.isArray(groupBy)
      ? groupBy.map(String)
      : String(groupBy)
          .split(',')
          .map((key) => key.trim())
          .filter(Boolean);
const pivotField = pivot == null || pivot === '' ? null : String(pivot);
if (pivotField && keys.includes(pivotField))
  throw new Error('pivot field must not also be a groupBy field');

function parseAggregation(spec) {
  const parts =
    typeof spec === 'string'
      ? spec.split(':').map((part) => part.trim())
      : [spec?.op, spec?.field, spec?.as];
  const op = OPS[String(parts[0] ?? '').toLowerCase()];
  if (!op)
    throw new Error(
      `unknown aggregation op '${parts[0]}'; use sum, avg, count, min, max, distinctCount`
    );
  const field = parts[1] ? String(parts[1]) : null;
  if (op !== 'count' && !field)
    throw new Error(`${op} needs a field, for example "${op}:amount"`);
  return {
    op,
    field,
    as: parts[2] ? String(parts[2]) : field ? `${op}_${field}` : 'count',
  };
}

const requested =
  typeof aggregations === 'string' && !/^\s*[[{]/.test(aggregations)
    ? aggregations
        .split(',')
        .map((spec) => spec.trim())
        .filter(Boolean)
    : plain(aggregations, 'aggregations');
const aggregationList =
  requested == null || (Array.isArray(requested) && requested.length === 0)
    ? [parseAggregation('count')]
    : [].concat(requested).map(parseAggregation);
const aliases = aggregationList.map((aggregation) => aggregation.as);
if (new Set(aliases).size !== aliases.length)
  throw new Error('aggregation aliases must be unique: ' + aliases.join(', '));

const read = (row, field) =>
  Object.hasOwn(row, field)
    ? row[field]
    : field
        .split('.')
        .reduce(
          (value, part) =>
            value !== null && typeof value === 'object'
              ? value[part]
              : undefined,
          row
        );
const isBlank = (value) =>
  value === null || value === undefined || value === '';
const tidy = (value) => Number(value.toPrecision(15));

function toNumber(value, aggregation) {
  const number =
    typeof value === 'number'
      ? value
      : typeof value === 'string'
        ? Number(value.trim())
        : NaN;
  if (!Number.isFinite(number)) {
    throw new Error(
      `${aggregation.op} on '${aggregation.field}' found a non-numeric value: ${JSON.stringify(value)}`
    );
  }
  return number;
}

function compute(aggregation, groupRows) {
  if (aggregation.op === 'count' && !aggregation.field) return groupRows.length;
  const values = groupRows
    .map((row) => read(row, aggregation.field))
    .filter((value) => !isBlank(value));
  switch (aggregation.op) {
    case 'count':
      return values.length;
    case 'distinctCount':
      return new Set(
        values.map((value) =>
          typeof value === 'object' ? JSON.stringify(value) : value
        )
      ).size;
    case 'sum':
      return tidy(
        values.reduce((total, value) => total + toNumber(value, aggregation), 0)
      );
    case 'avg':
      return values.length
        ? tidy(
            values.reduce(
              (total, value) => total + toNumber(value, aggregation),
              0
            ) / values.length
          )
        : null;
    default: {
      if (!values.length) return null;
      const numeric = values.every(
        (value) =>
          typeof value === 'number' ||
          (typeof value === 'string' &&
            value.trim() !== '' &&
            Number.isFinite(Number(value)))
      );
      const comparable = values.map((value) =>
        numeric ? Number(value) : String(value)
      );
      return comparable.reduce((best, value) =>
        (aggregation.op === 'min' ? value < best : value > best) ? value : best
      );
    }
  }
}

const groups = new Map();
const pivotValues = [];
for (const row of data) {
  const keyValues = keys.map((key) => read(row, key) ?? null);
  const groupKey = JSON.stringify(keyValues);
  if (!groups.has(groupKey)) groups.set(groupKey, { keyValues, rows: [] });
  groups.get(groupKey).rows.push(row);
  if (pivotField) {
    const pivotValue = String(read(row, pivotField) ?? 'null');
    if (!pivotValues.includes(pivotValue)) pivotValues.push(pivotValue);
  }
}

const pivotColumn = (pivotValue, aggregation) =>
  aggregationList.length === 1 ? pivotValue : `${aggregation.as}_${pivotValue}`;
const columns = [
  ...keys,
  ...(pivotField
    ? pivotValues.flatMap((pivotValue) =>
        aggregationList.map((aggregation) =>
          pivotColumn(pivotValue, aggregation)
        )
      )
    : aliases),
];

let output = [...groups.values()].map(({ keyValues, rows: groupRows }) => {
  const entries = keys.map((key, index) => [key, keyValues[index]]);
  if (!pivotField) {
    aggregationList.forEach((aggregation) =>
      entries.push([aggregation.as, compute(aggregation, groupRows)])
    );
  } else {
    for (const pivotValue of pivotValues) {
      const slice = groupRows.filter(
        (row) => String(read(row, pivotField) ?? 'null') === pivotValue
      );
      aggregationList.forEach((aggregation) =>
        entries.push([
          pivotColumn(pivotValue, aggregation),
          compute(aggregation, slice),
        ])
      );
    }
  }
  return Object.fromEntries(entries);
});

if (sortBy != null && sortBy !== '') {
  const column = String(sortBy);
  const order = String(sortOrder || 'asc').toLowerCase();
  if (!columns.includes(column))
    throw new Error(
      `sortBy '${column}' is not a result column: ${columns.join(', ')}`
    );
  if (order !== 'asc' && order !== 'desc')
    throw new Error('sortOrder must be asc or desc');
  const direction = order === 'desc' ? -1 : 1;
  output.sort((left, right) => {
    const [first, second] = [left[column], right[column]];
    if (first === null || second === null)
      return (first === null) - (second === null);
    return direction * (first < second ? -1 : first > second ? 1 : 0);
  });
}

const groupCount = output.length;
if (limit != null) {
  if (!Number.isInteger(Number(limit)) || Number(limit) < 1)
    throw new Error('limit must be a positive integer');
  output = output.slice(0, Number(limit));
}

return { columns, rowCount: data.length, groupCount, rows: output };
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="convertDataFormat" data-tool-id="convertDataFormat" data-tool-title="convertDataFormat" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

CSV input reads the first row as the header (`csvHeader`); with `inferTypes`, numeric, true, false and null values from CSV and XML become typed. CSV output needs an array of objects or arrays (a wrapper object holding one array is unwrapped). Returns: { from, to, output }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `input` | `STRING` | ✓ | Source text |
| `from` | `STRING` | ✓ | json \| yaml \| csv \| xml |
| `to` | `STRING` | ✓ | json \| yaml \| csv \| xml |
| `csvDelimiter` | `STRING` |  | CSV delimiter character (default ,); write tab for a tab. Tab-separated input with no commas in its first line is detected when this is omitted |
| `csvHeader` | `BOOLEAN` |  | CSV has (or gets) a header row (default true) |
| `inferTypes` | `BOOLEAN` |  | Turn numeric, true, false and null CSV/XML values into typed values (default true) |
| `indent` | `INTEGER` |  | Indent width for JSON and XML output, 1 to 8 (default 2) |
| `rootName` | `STRING` |  | XML root element name when the data has no single top-level key (default root) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * JSON / YAML / CSV / XML conversion: safety.parser readers, plain JS writers.
 *
 * Pure ES2024.
 */

const FORMATS = ['json', 'yaml', 'csv', 'xml'];
const source = String(from || '').toLowerCase();
const target = String(to || '').toLowerCase();
if (!FORMATS.includes(source) || !FORMATS.includes(target))
  throw new Error('from and to must each be json, yaml, csv or xml');
if (input == null || String(input).trim() === '')
  throw new Error('input required');
const namedDelimiter =
  csvDelimiter === 'tab' || csvDelimiter === '\\t' ? '\t' : csvDelimiter;
const firstLine = String(input).split(/\r?\n/, 1)[0];
const tabSeparated =
  source === 'csv' && firstLine.includes('\t') && !firstLine.includes(',');
const delimiter =
  namedDelimiter == null || namedDelimiter === ''
    ? tabSeparated
      ? '\t'
      : ','
    : String(namedDelimiter);
if (delimiter.length !== 1 || /["\r\n]/.test(delimiter))
  throw new Error(
    'csvDelimiter must be one character other than a quote or newline'
  );
const width = indent == null ? 2 : Number(indent);
if (!Number.isInteger(width) || width < 1 || width > 8)
  throw new Error('indent must be an integer from 1 to 8');
const rootTag = rootName == null || rootName === '' ? 'root' : String(rootName);
if (!/^[\p{L}_][\p{L}\p{N}_.-]*$/u.test(rootTag))
  throw new Error('rootName must be a valid XML element name');
const withHeader = csvHeader !== false;

const isContainer = (value) => value !== null && typeof value === 'object';
const isEmpty = (value) =>
  Array.isArray(value) ? value.length === 0 : Object.keys(value).length === 0;
const put = (object, key, value) =>
  Object.defineProperty(object, key, {
    value,
    enumerable: true,
    writable: true,
    configurable: true,
  });

const LITERALS = new Map([
  ['true', true],
  ['false', false],
  ['null', null],
]);

function scalar(text) {
  if (inferTypes === false) return text;
  if (
    /^-?(?:0|[1-9]\d*)(?:\.\d+)?(?:[eE][+-]?\d+)?$/.test(text) &&
    (/[.eE]/.test(text) || Number.isSafeInteger(Number(text)))
  )
    return Number(text);
  return LITERALS.has(text) ? LITERALS.get(text) : text;
}

function fromXml(element) {
  const attributes = Object.entries(element.attrs);
  if (!attributes.length && !element.children.length)
    return scalar(element.text);
  const result = {};
  const repeated = new Set();
  for (const [name, value] of attributes)
    put(result, '@' + name, scalar(value));
  for (const child of element.children) {
    const value = fromXml(child);
    if (!Object.hasOwn(result, child.tag)) put(result, child.tag, value);
    else if (repeated.has(child.tag)) result[child.tag].push(value);
    else {
      result[child.tag] = [result[child.tag], value];
      repeated.add(child.tag);
    }
  }
  if (element.text) put(result, '#text', scalar(element.text));
  return result;
}

function read(text) {
  const plain = (value) => JSON.parse(JSON.stringify(value));
  if (source === 'json') {
    try {
      return JSON.parse(text);
    } catch (e) {
      throw new Error('input is not valid JSON: ' + e.message);
    }
  }
  if (source === 'yaml') return plain(safety.parser.yaml(text));
  if (source === 'xml') {
    const element = plain(safety.parser.xml(text));
    return put({}, element.tag, fromXml(element));
  }
  const rows = plain(
    safety.parser.csv(text, { header: withHeader, delimiter })
  );
  return rows.map((row) =>
    Array.isArray(row)
      ? row.map(scalar)
      : Object.entries(row).reduce(
          (record, [key, value]) => put(record, key, scalar(value)),
          {}
        )
  );
}

function yamlString(text) {
  const ambiguous =
    text === '' ||
    /^\s|\s$/.test(text) ||
    /^[-+.]?\d/.test(text) ||
    /^(?:true|false|yes|no|on|off|y|n|null|~|=)$/i.test(text) ||
    /^[-+]?\.(?:inf|nan)$/i.test(text) ||
    /:\s|\s#|:$/.test(text) ||
    /^(?:<<|[-?:,[\]{}#&*!|>'"%@`])/.test(text) ||
    /[\u0000-\u001F\u007F]/.test(text);
  return ambiguous ? JSON.stringify(text) : text;
}

function yamlInline(value) {
  if (isContainer(value)) return Array.isArray(value) ? '[]' : '{}';
  return value === null
    ? 'null'
    : typeof value === 'string'
      ? yamlString(value)
      : String(value);
}

function yamlLines(value, level) {
  const pad = '  '.repeat(level);
  const lines = [];
  const entries = Array.isArray(value)
    ? value.map((item) => [null, item])
    : Object.entries(value);
  for (const [key, item] of entries) {
    const lead = key === null ? `${pad}- ` : `${pad}${yamlString(key)}:`;
    if (!isContainer(item) || isEmpty(item)) {
      lines.push(
        key === null ? lead + yamlInline(item) : `${lead} ${yamlInline(item)}`
      );
    } else if (key === null) {
      const nested = yamlLines(item, level + 1);
      lines.push(lead + nested[0].slice(pad.length + 2), ...nested.slice(1));
    } else {
      lines.push(lead, ...yamlLines(item, level + 1));
    }
  }
  return lines;
}

function writeCsv(data) {
  let rows = data;
  while (isContainer(rows) && !Array.isArray(rows)) {
    const values = Object.values(rows);
    const arrays = values.filter(Array.isArray);
    if (values.length === 1 && isContainer(values[0])) rows = values[0];
    else if (arrays.length === 1) rows = arrays[0];
    else rows = [rows];
  }
  if (!Array.isArray(rows))
    throw new Error(
      'CSV output needs an array of objects or an array of arrays'
    );
  const cell = (value) => {
    const text =
      value == null
        ? ''
        : isContainer(value)
          ? JSON.stringify(value)
          : String(value);
    return /["\r\n]|^\s|\s$/.test(text) || text.includes(delimiter)
      ? '"' + text.replace(/"/g, '""') + '"'
      : text;
  };
  if (rows.every(Array.isArray))
    return rows.map((row) => row.map(cell).join(delimiter)).join('\n');
  if (!rows.every((row) => isContainer(row) && !Array.isArray(row)))
    throw new Error(
      'CSV output needs an array of objects or an array of arrays'
    );
  const columns = [...new Set(rows.flatMap(Object.keys))];
  const lines = rows.map((row) =>
    columns.map((column) => cell(row[column])).join(delimiter)
  );
  return (
    withHeader ? [columns.map(cell).join(delimiter), ...lines] : lines
  ).join('\n');
}

const xmlEscape = (text) =>
  String(text)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
const xmlName = (name) => {
  const cleaned = String(name).replace(/[^\p{L}\p{N}_.-]/gu, '_');
  return /^[\p{L}_]/u.test(cleaned) ? cleaned : '_' + cleaned;
};

function xmlLines(name, value, level) {
  const pad = ' '.repeat(width * level);
  const tag = xmlName(name);
  if (Array.isArray(value))
    return value.flatMap((item) => xmlLines(name, item, level));
  if (!isContainer(value))
    return [
      value === null
        ? `${pad}<${tag}/>`
        : `${pad}<${tag}>${xmlEscape(value)}</${tag}>`,
    ];
  const entries = Object.entries(value);
  const attributes = entries
    .filter(([key]) => key.startsWith('@'))
    .map(
      ([key, item]) =>
        ` ${xmlName(key.slice(1))}="${xmlEscape(isContainer(item) ? JSON.stringify(item) : (item ?? ''))}"`
    )
    .join('');
  const text = Object.hasOwn(value, '#text') ? value['#text'] : null;
  const children = entries.filter(
    ([key]) => !key.startsWith('@') && key !== '#text'
  );
  if (!children.length)
    return [
      text === null
        ? `${pad}<${tag}${attributes}/>`
        : `${pad}<${tag}${attributes}>${xmlEscape(text)}</${tag}>`,
    ];
  const inner = children.flatMap(([key, item]) =>
    xmlLines(key, item, level + 1)
  );
  if (text !== null)
    inner.unshift(' '.repeat(width * (level + 1)) + xmlEscape(text));
  return [`${pad}<${tag}${attributes}>`, ...inner, `${pad}</${tag}>`];
}

function writeXml(data) {
  let [name, value] = [rootTag, data];
  const keys =
    isContainer(data) && !Array.isArray(data) ? Object.keys(data) : [];
  if (
    keys.length === 1 &&
    !/^[@#]/.test(keys[0]) &&
    !Array.isArray(data[keys[0]])
  )
    [name, value] = [keys[0], data[keys[0]]];
  if (Array.isArray(value)) value = { item: value };
  return (
    '<?xml version="1.0" encoding="UTF-8"?>\n' +
    xmlLines(name, value, 0).join('\n')
  );
}

const data = read(String(input));
const writers = {
  json: (value) => JSON.stringify(value, null, width),
  yaml: (value) =>
    isContainer(value) && !isEmpty(value)
      ? yamlLines(value, 0).join('\n')
      : yamlInline(value),
  csv: writeCsv,
  xml: writeXml,
};
return { from: source, to: target, output: writers[target](data) };
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="parseCsv" data-tool-id="parseCsv" data-tool-title="parseCsv" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `text` | `STRING` | ✓ | CSV text |
| `header` | `BOOLEAN` |  | Treat the first row as the header |
| `delimiter` | `STRING` |  | Field delimiter (default ',') |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Parses RFC 4180 CSV via the host-bridged Apache Commons CSV parser
 * (`safety.parser.csv`).
 *
 * - `header=true`        - first row is the header; each subsequent row is
 *                          returned as an object keyed by header.
 * - `delimiter`          - single-character field separator (default ',').
 *
 * Always available - no Java interop or network needed.
 */

if (text == null || text === '') return [];
const opts = { header: !!header };
if (delimiter) opts.delimiter = String(delimiter);
return safety.parser.csv(String(text), opts);

```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="formatCsv" data-tool-id="formatCsv" data-tool-title="formatCsv" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `rows` | `ARRAY` | ✓ | Array of row objects/arrays |
| `header` | `ARRAY` |  | Optional explicit column order |
| `delimiter` | `STRING` |  | Field delimiter (default ',') |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Serialises an array of rows into RFC 4180 CSV.
 *
 * Rows can be either:
 *   - objects  →  the first row's keys (or the explicit `header` array)
 *                  define the column order.
 *   - arrays   →  rows are written as-is; pass `header` to add a header row.
 *
 * Cells that contain the delimiter, a double-quote, CR or LF are wrapped in
 * `"..."` and embedded quotes are doubled per RFC 4180.
 *
 * Pure ES2024.
 */

if (rows == null) throw new Error('rows required');

// Polyglot foreign collections aren't iterable through `[...rows]` directly,
// so collect via for-of (which works for both JS arrays and Java Lists).
const rowArr = [];
for (const r of rows) rowArr.push(r);

const headerArr = [];
if (header != null) for (const h of header) headerArr.push(String(h));

const delim =
  typeof delimiter === 'string' && delimiter.length > 0 ? delimiter[0] : ',';

function quote(v) {
  if (v == null) return '';
  const s = String(v);
  if (
    s.includes(delim) ||
    s.includes('"') ||
    s.includes('\n') ||
    s.includes('\r')
  ) {
    return '"' + s.replace(/"/g, '""') + '"';
  }
  return s;
}

function isArrayLike(v) {
  return (
    v != null &&
    typeof v !== 'string' &&
    typeof v[Symbol.iterator] === 'function'
  );
}

// Decide on column order: explicit header > union of object keys > none.
let cols = headerArr.length > 0 ? headerArr : null;
if (!cols && rowArr.length > 0 && !isArrayLike(rowArr[0])) {
  const seen = new Set();
  cols = [];
  for (const r of rowArr) {
    for (const k of Object.keys(r)) {
      if (!seen.has(k)) {
        seen.add(k);
        cols.push(k);
      }
    }
  }
}

const out = [];
if (cols) out.push(cols.map(quote).join(delim));
for (const r of rowArr) {
  if (isArrayLike(r)) {
    const cells = [];
    for (const c of r) cells.push(quote(c));
    out.push(cells.join(delim));
  } else if (cols) {
    out.push(cols.map((k) => quote(r[k])).join(delim));
  } else {
    out.push(quote(r));
  }
}
return out.join('\n');
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="base64" data-tool-id="base64" data-tool-title="base64" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `text` | `STRING` | ✓ | Text to encode/decode |
| `mode` | `STRING` |  | encode (default) \| decode |
| `urlSafe` | `BOOLEAN` |  | Use URL-safe alphabet (- _ instead of + /) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Base64 encode / decode of UTF-8 text.
 *
 * - `mode='encode'` (default) - UTF-8 text → base64 string.
 * - `mode='decode'`           - base64 string → UTF-8 text.
 * - `urlSafe=true`            - emit/accept the URL-safe alphabet
 *                                (`-` `_` instead of `+` `/`, padding stripped).
 *
 * Uses host-injected btoa / atob and the standard TextEncoder / TextDecoder.
 */

if (text == null) throw new Error('text required');
const m = (mode || 'encode').toLowerCase();

if (m === 'encode') {
  const bytes = new TextEncoder().encode(String(text));
  // btoa expects a Latin-1 binary string - assemble it byte-by-byte.
  let bin = '';
  for (const b of bytes) bin += String.fromCharCode(b);
  let b64 = btoa(bin);
  if (urlSafe)
    b64 = b64.replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, '');
  return b64;
}

if (m === 'decode') {
  let s = String(text);
  if (urlSafe) {
    s = s.replace(/-/g, '+').replace(/_/g, '/');
    const pad = s.length % 4;
    if (pad) s += '='.repeat(4 - pad);
  }
  const bin = atob(s);
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
  return new TextDecoder('utf-8', { fatal: false }).decode(bytes);
}

throw new Error('mode must be encode or decode');
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="hex" data-tool-id="hex" data-tool-title="hex" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `text` | `STRING` | ✓ | Text to encode/decode |
| `mode` | `STRING` |  | encode (default) \| decode |
| `upperCase` | `BOOLEAN` |  | Use uppercase hex when encoding |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Hex encode / decode of UTF-8 text.
 *
 * - `mode='encode'` (default) - UTF-8 text → lowercase hex string.
 * - `mode='decode'`           - hex string → UTF-8 text.
 * - `upperCase=true`          - emit uppercase hex when encoding.
 *
 * Whitespace inside the hex input is ignored on decode.
 * Uses host TextEncoder / TextDecoder.
 */

if (text == null) throw new Error('text required');
const m = (mode || 'encode').toLowerCase();

if (m === 'encode') {
  const bytes = new TextEncoder().encode(String(text));
  let out = '';
  for (const b of bytes) out += b.toString(16).padStart(2, '0');
  return upperCase ? out.toUpperCase() : out;
}

if (m === 'decode') {
  const s = String(text).replace(/\s+/g, '');
  if (s.length % 2 !== 0) throw new Error('hex length must be even');
  if (!/^[0-9a-fA-F]*$/.test(s)) throw new Error('invalid hex character');
  const bytes = new Uint8Array(s.length / 2);
  for (let i = 0; i < bytes.length; i++)
    bytes[i] = parseInt(s.substr(i * 2, 2), 16);
  return new TextDecoder('utf-8', { fatal: false }).decode(bytes);
}

throw new Error('mode must be encode or decode');
```

</details>

</div>
</div>

</div>

## Math and statistics { #math-and-statistics }

Safe arithmetic, descriptive statistics, regression and t-tests, histograms and moving averages, unit, number base and color conversions, CIDR ranges, great-circle distance, check digits, loans and compound interest.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="evalExpression" data-tool-id="evalExpression" data-tool-title="evalExpression" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `expression` | `STRING` | ✓ | Expression to evaluate |
| `variables` | `OBJECT` |  | Map of variable bindings |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Safe arithmetic / logical expression evaluator.
 *
 * Supports:  + - * / % **   ( )   !
 *            && || ! ==  != < <= > >=
 *            number / string literals, true / false / null
 *            variables resolved from the `variables` parameter.
 *
 * Does NOT call `eval`, `new Function`, or any host class - the parser is
 * hand-written so untrusted expressions cannot break out of the sandbox.
 *
 * Pure ES2024.
 */

if (expression == null || expression === '')
  throw new Error('expression required');

// Copy polyglot foreign map into a plain JS object once.
const rawVars = variables || {};
const vars = {};
for (const k of Object.keys(rawVars)) vars[k] = rawVars[k];

const src = String(expression);
let i = 0;

function peek() {
  return src[i];
}
function next() {
  return src[i++];
}
function skipWs() {
  while (i < src.length && /\s/.test(src[i])) i++;
}

function readNumber() {
  let s = '';
  while (i < src.length && /[0-9.]/.test(src[i])) s += next();
  if (i < src.length && (src[i] === 'e' || src[i] === 'E')) {
    s += next();
    if (src[i] === '+' || src[i] === '-') s += next();
    while (i < src.length && /[0-9]/.test(src[i])) s += next();
  }
  const n = parseFloat(s);
  if (!Number.isFinite(n)) throw new Error('bad number: ' + s);
  return n;
}

function readString(q) {
  next();
  let s = '';
  while (i < src.length && src[i] !== q) {
    if (src[i] === '\\' && i + 1 < src.length) {
      i++;
      s += src[i++];
      continue;
    }
    s += next();
  }
  if (src[i] !== q) throw new Error('unterminated string');
  next();
  return s;
}

function readIdent() {
  let s = '';
  while (i < src.length && /[A-Za-z0-9_$]/.test(src[i])) s += next();
  return s;
}

function parseValue() {
  skipWs();
  const c = peek();
  if (c === '(') {
    next();
    const v = parseExpr();
    skipWs();
    if (next() !== ')') throw new Error('missing )');
    return v;
  }
  if (c === '!') {
    next();
    return !parseValue();
  }
  if (c === '-') {
    next();
    return -parseValue();
  }
  if (c === '+') {
    next();
    return +parseValue();
  }
  if (c === '"' || c === "'") return readString(c);
  if (/[0-9.]/.test(c)) return readNumber();
  if (/[A-Za-z_$]/.test(c)) {
    const id = readIdent();
    if (id === 'true') return true;
    if (id === 'false') return false;
    if (id === 'null') return null;
    if (!(id in vars)) throw new Error('undefined variable: ' + id);
    return vars[id];
  }
  throw new Error('unexpected: ' + c);
}

// Operator precedence climbing - Pow > Mul/Div > Add/Sub > Cmp > Eq > And > Or.
function parsePow() {
  let a = parseValue();
  skipWs();
  if (src[i] === '*' && src[i + 1] === '*') {
    i += 2;
    return a ** parsePow();
  }
  return a;
}
function parseMul() {
  let a = parsePow();
  while (true) {
    skipWs();
    const c = peek();
    if (c === '*' && src[i + 1] !== '*') {
      next();
      a = a * parsePow();
    } else if (c === '/') {
      next();
      a = a / parsePow();
    } else if (c === '%') {
      next();
      a = a % parsePow();
    } else break;
  }
  return a;
}
function parseAdd() {
  let a = parseMul();
  while (true) {
    skipWs();
    const c = peek();
    if (c === '+') {
      next();
      a = a + parseMul();
    } else if (c === '-') {
      next();
      a = a - parseMul();
    } else break;
  }
  return a;
}
function parseCmp() {
  let a = parseAdd();
  skipWs();
  if (src[i] === '<' && src[i + 1] === '=') {
    i += 2;
    return a <= parseAdd();
  }
  if (src[i] === '>' && src[i + 1] === '=') {
    i += 2;
    return a >= parseAdd();
  }
  if (src[i] === '<') {
    next();
    return a < parseAdd();
  }
  if (src[i] === '>') {
    next();
    return a > parseAdd();
  }
  return a;
}
function parseEq() {
  let a = parseCmp();
  skipWs();
  while (src[i] === '=' && src[i + 1] === '=') {
    i += 2;
    if (src[i] === '=') i++;
    a = a == parseCmp();
    skipWs();
  }
  while (src[i] === '!' && src[i + 1] === '=') {
    i += 2;
    if (src[i] === '=') i++;
    a = a != parseCmp();
    skipWs();
  }
  return a;
}
function parseAnd() {
  let a = parseEq();
  skipWs();
  while (src[i] === '&' && src[i + 1] === '&') {
    i += 2;
    a = a && parseEq();
    skipWs();
  }
  return a;
}
function parseOr() {
  let a = parseAnd();
  skipWs();
  while (src[i] === '|' && src[i + 1] === '|') {
    i += 2;
    a = a || parseAnd();
    skipWs();
  }
  return a;
}
function parseExpr() {
  return parseOr();
}

const result = parseExpr();
skipWs();
if (i < src.length) throw new Error('unexpected trailing input at ' + i);
return result;
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="stats" data-tool-id="stats" data-tool-title="stats" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `numbers` | `ARRAY` | ✓ | Array of numbers |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Summary statistics for a numeric array.
 *
 * Returns: { count, sum, min, max, mean, median, stddev }.
 * Empty array → null for every aggregate except count/sum (both 0).
 *
 * Pure ES2024.
 */

if (numbers == null) throw new Error('numbers required');

// Coerce + validate each element.
const xs = [];
for (const v of numbers) {
  const n = Number(v);
  if (!Number.isFinite(n)) throw new Error('non-numeric value: ' + v);
  xs.push(n);
}
if (xs.length === 0) {
  return {
    count: 0,
    sum: 0,
    min: null,
    max: null,
    mean: null,
    median: null,
    stddev: null,
  };
}

const sum = xs.reduce((a, b) => a + b, 0);
const mean = sum / xs.length;
const sorted = xs.slice().sort((a, b) => a - b);
const mid = Math.floor(sorted.length / 2);
const median =
  sorted.length % 2 ? sorted[mid] : (sorted[mid - 1] + sorted[mid]) / 2;
// Population variance (divide by N, not N-1).
const variance = xs.reduce((a, b) => a + (b - mean) ** 2, 0) / xs.length;

return {
  count: xs.length,
  sum,
  min: sorted[0],
  max: sorted[sorted.length - 1],
  mean,
  median,
  stddev: Math.sqrt(variance),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="percentiles" data-tool-id="percentiles" data-tool-title="percentiles" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Percentile ranks are 0-100; the default is the quartiles 25, 50, 75.

Returns: { n, method, min, max, percentiles: [{ p, value }] }

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `values` | `ARRAY` | ✓ | Numeric sample |
| `percentiles` | `ARRAY` |  | Percentile ranks 0-100 (default [25, 50, 75]) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Computes percentiles of a numeric sample with linear interpolation between closest ranks
 * (R-7, the default of NumPy, Excel PERCENTILE.INC and R), using the host commons-math3 library.
 */

if (!Array.isArray(values) || values.length === 0)
  throw new Error('values must be a non-empty array of numbers');
const ranks =
  Array.isArray(percentiles) && percentiles.length > 0
    ? percentiles
    : [25, 50, 75];

const result = safety.math.percentiles(values, ranks);
return {
  n: result.n,
  method: result.method,
  min: result.min,
  max: result.max,
  percentiles: Array.from(result.percentiles).map((row) => ({
    p: row.p,
    value: row.value,
  })),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="correlation" data-tool-id="correlation" data-tool-title="correlation" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns: { method, n, coefficient, pValue }

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `xs` | `ARRAY` | ✓ | First sample |
| `ys` | `ARRAY` | ✓ | Second sample, same length as xs |
| `method` | `STRING` |  | pearson (default) \| spearman |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Computes the Pearson or Spearman correlation coefficient of two paired samples
 * with the host commons-math3 library, plus a two-sided p-value from the t distribution.
 */

if (!Array.isArray(xs) || !Array.isArray(ys))
  throw new Error('xs and ys must be arrays of numbers');
if (xs.length !== ys.length)
  throw new Error('xs and ys must have the same length');
const chosen = method || 'pearson';
if (!['pearson', 'spearman'].includes(chosen))
  throw new Error('method must be pearson or spearman');

const result = safety.math.correlation(xs, ys, chosen);
return {
  method: result.method,
  n: result.n,
  coefficient: result.coefficient,
  pValue: result.pValue,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="linearRegression" data-tool-id="linearRegression" data-tool-title="linearRegression" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns: { n, slope, intercept, r, rSquared, slopeStdErr, interceptStdErr, slopePValue, equation }

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `xs` | `ARRAY` | ✓ | Independent values |
| `ys` | `ARRAY` | ✓ | Dependent values, same length as xs |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Fits an ordinary least squares line y = slope * x + intercept with the host commons-math3 library.
 */

if (!Array.isArray(xs) || !Array.isArray(ys))
  throw new Error('xs and ys must be arrays of numbers');
if (xs.length !== ys.length)
  throw new Error('xs and ys must have the same length');

const fit = safety.math.linearRegression(xs, ys);
return {
  n: fit.n,
  slope: fit.slope,
  intercept: fit.intercept,
  r: fit.r,
  rSquared: fit.rSquared,
  slopeStdErr: fit.slopeStdErr,
  interceptStdErr: fit.interceptStdErr,
  slopePValue: fit.slopePValue,
  equation: 'y = ' + fit.slope + ' * x + ' + fit.intercept,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="tTest" data-tool-id="tTest" data-tool-title="tTest" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Each sample needs 2 to 100,000 values and non-zero variance.

Returns: { test, t, df, pValue, meanA, nA, meanB, nB } (mu instead of meanB, nB for the one-sample test)

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `sampleA` | `ARRAY` | ✓ | First sample |
| `sampleB` | `ARRAY` |  | Second sample (two-sample or paired test) |
| `mu` | `NUMBER` |  | Hypothesized mean for the one-sample test |
| `paired` | `BOOLEAN` |  | Treat sampleA and sampleB as paired observations (default false) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Runs a Student t-test with the host commons-math3 library.
 *
 * sampleA and mu: one-sample test against the mean mu.
 * sampleA and sampleB: Welch two-sample test (unequal variances), or a paired test when paired is true.
 * p-values are two-sided.
 */

if (!Array.isArray(sampleA))
  throw new Error('sampleA must be an array of numbers');
const hasSampleB = Array.isArray(sampleB) && sampleB.length > 0;
if (!hasSampleB && typeof mu !== 'number')
  throw new Error('provide sampleB or mu');

const result = hasSampleB
  ? safety.math.tTest(sampleA, sampleB, { paired: paired === true })
  : safety.math.tTest(sampleA, mu);
const output = {
  test: result.test,
  t: result.t,
  df: result.df,
  pValue: result.pValue,
  meanA: result.meanA,
  nA: result.nA,
};
if (hasSampleB) {
  output.meanB = result.meanB;
  output.nB = result.nB;
} else {
  output.mu = result.mu;
}
return output;
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="histogramBins" data-tool-id="histogramBins" data-tool-title="histogramBins" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Without `bins` or `binWidth` the Sturges rule picks the count; `binWidth` overrides `bins` when both are given, and the last bin then ends at max, so it can be narrower. Values outside an explicit `min`/`max` are counted in `outsideRange`. Up to 10,000 bins; about 40,000 values fit within the default sandbox statement limit. Returns: { min, max, binWidth, binCount, total, outsideRange, edges, counts, bins: [{ start, end, count, frequency }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `numbers` | `ARRAY` | ✓ | Array of numbers |
| `bins` | `INTEGER` |  | Number of bins |
| `binWidth` | `NUMBER` |  | Width of each bin (overrides bins) |
| `min` | `NUMBER` |  | Lower bound of the first bin (default: smallest value) |
| `max` | `NUMBER` |  | Upper bound of the last bin (default: largest value) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
function asNumbers(value) {
  let list = value;
  if (typeof list === 'string') {
    try {
      list = JSON.parse(list);
    } catch {
      throw new Error('numbers must be an array of numbers');
    }
  }
  if (list == null || typeof list !== 'object' || list.length === undefined)
    throw new Error('numbers must be an array of numbers');
  return Array.from(list, (item) => {
    const number = Number(item);
    if (item === null || item === '' || !Number.isFinite(number))
      throw new Error(`non-numeric value: ${item}`);
    return number;
  });
}

const clean = (number) => Number(number.toPrecision(12));
const values = asNumbers(numbers);
if (values.length === 0) throw new Error('numbers must not be empty');
if (values.length > 1_000_000)
  throw new Error('numbers is limited to 1,000,000 values');

let low =
  min == null
    ? values.reduce((least, value) => Math.min(least, value), Infinity)
    : Number(min);
let high =
  max == null
    ? values.reduce((most, value) => Math.max(most, value), -Infinity)
    : Number(max);
if (!Number.isFinite(low) || !Number.isFinite(high))
  throw new Error('min and max must be finite numbers');
if (high < low) throw new Error('max must not be below min');
if (high === low) {
  low -= 0.5;
  high += 0.5;
}

let count;
let width;
if (binWidth != null) {
  width = Number(binWidth);
  if (!Number.isFinite(width) || width <= 0)
    throw new Error('binWidth must be a positive number');
  count = Math.max(1, Math.ceil(clean((high - low) / width)));
} else {
  count = bins == null ? Math.ceil(Math.log2(values.length) + 1) : Number(bins);
  if (!Number.isInteger(count) || count < 1)
    throw new Error('bins must be a positive integer');
  width = (high - low) / count;
}
if (count > 10_000) throw new Error('at most 10,000 bins');

const edges = Array.from({ length: count + 1 }, (unused, index) =>
  clean(index === count ? high : low + index * width)
);
const counts = new Array(count).fill(0);
let outside = 0;
for (const value of values) {
  if (value < low || value > edges[count]) {
    outside++;
    continue;
  }
  let index = Math.min(count - 1, Math.floor((value - low) / width));
  while (index > 0 && value < edges[index]) index--;
  while (index < count - 1 && value >= edges[index + 1]) index++;
  counts[index]++;
}

return {
  min: clean(low),
  max: edges[count],
  binWidth: clean(width),
  binCount: count,
  total: values.length,
  outsideRange: outside,
  edges,
  counts,
  bins: counts.map((binCount, index) => ({
    start: edges[index],
    end: edges[index + 1],
    count: binCount,
    frequency: clean(binCount / values.length),
  })),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="movingAverage" data-tool-id="movingAverage" data-tool-title="movingAverage" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

The exponential average starts from the simple average of the first window and uses alpha = 2 / (windowSize + 1) unless alpha is given. The weighted average gives weights 1..windowSize with the newest value weighted most. Returns: { type, windowSize, alpha, count, values: [number|null], last }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `numbers` | `ARRAY` | ✓ | Series of numbers in time order |
| `windowSize` | `INTEGER` | ✓ | Window length (1 to the number of values) |
| `type` | `STRING` |  | 'simple' (default), 'exponential' or 'weighted' |
| `alpha` | `NUMBER` |  | Smoothing factor for the exponential type, 0 < alpha <= 1 |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const TYPES = ['simple', 'exponential', 'weighted'];

function asNumbers(value) {
  let list = value;
  if (typeof list === 'string') {
    try {
      list = JSON.parse(list);
    } catch {
      throw new Error('numbers must be an array of numbers');
    }
  }
  if (list == null || typeof list !== 'object' || list.length === undefined)
    throw new Error('numbers must be an array of numbers');
  return Array.from(list, (item) => {
    const number = Number(item);
    if (item === null || item === '' || !Number.isFinite(number))
      throw new Error(`non-numeric value: ${item}`);
    return number;
  });
}

const clean = (number) => Number(number.toPrecision(12));
const values = asNumbers(numbers);
const size = Number(windowSize);
if (!Number.isInteger(size) || size < 1)
  throw new Error('windowSize must be a positive integer');
if (size > values.length)
  throw new Error(
    `windowSize (${size}) is larger than the number of values (${values.length})`
  );
const kind = type == null || type === '' ? 'simple' : String(type);
if (!TYPES.includes(kind))
  throw new Error(`type must be one of: ${TYPES.join(', ')}`);

const output = new Array(values.length).fill(null);
let smoothing = null;
if (kind === 'simple') {
  let sum = 0;
  values.forEach((value, index) => {
    sum += value;
    if (index >= size) sum -= values[index - size];
    if (index >= size - 1) output[index] = clean(sum / size);
  });
} else if (kind === 'weighted') {
  const weightTotal = (size * (size + 1)) / 2;
  for (let index = size - 1; index < values.length; index++) {
    let sum = 0;
    for (let offset = 0; offset < size; offset++)
      sum += values[index - size + 1 + offset] * (offset + 1);
    output[index] = clean(sum / weightTotal);
  }
} else {
  smoothing = alpha == null ? 2 / (size + 1) : Number(alpha);
  if (!Number.isFinite(smoothing) || smoothing <= 0 || smoothing > 1)
    throw new Error('alpha must be greater than 0 and at most 1');
  let current =
    values.slice(0, size).reduce((total, value) => total + value, 0) / size;
  output[size - 1] = clean(current);
  for (let index = size; index < values.length; index++) {
    current = smoothing * values[index] + (1 - smoothing) * current;
    output[index] = clean(current);
  }
}

return {
  type: kind,
  windowSize: size,
  alpha: smoothing == null ? null : clean(smoothing),
  count: values.length,
  values: output,
  last: output[output.length - 1],
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="convertUnits" data-tool-id="convertUnits" data-tool-title="convertUnits" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Data sizes support SI (kB, MB, GB) and IEC (KiB, MiB, GiB) bytes and bits; unit symbols are case-sensitive where case changes meaning (MB vs Mb), and long names such as kilometer or fahrenheit also work. gal, qt, pt and cup are US customary; galimp is the imperial gallon; t is the metric tonne; mo and yr are average Gregorian months and years; pyeong and geun are Korean area and mass units. Results are rounded to 12 significant digits. Returns: { value, from, to, category, result }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `value` | `NUMBER` | ✓ | Number to convert |
| `from` | `STRING` | ✓ | Source unit, e.g. 'km/h', 'GiB', 'F', 'psi' |
| `to` | `STRING` | ✓ | Target unit in the same category, e.g. 'mph' |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const CATEGORIES = {
  length: {
    m: 1,
    km: 1e3,
    cm: 1e-2,
    mm: 1e-3,
    um: 1e-6,
    nm: 1e-9,
    mi: 1609.344,
    yd: 0.9144,
    ft: 0.3048,
    in: 0.0254,
    nmi: 1852,
  },
  mass: {
    kg: 1,
    g: 1e-3,
    mg: 1e-6,
    ug: 1e-9,
    t: 1e3,
    lb: 0.45359237,
    oz: 0.028349523125,
    st: 6.35029318,
    geun: 0.6,
  },
  volume: {
    m3: 1,
    l: 1e-3,
    ml: 1e-6,
    cl: 1e-5,
    dl: 1e-4,
    cm3: 1e-6,
    ft3: 0.028316846592,
    in3: 0.000016387064,
    gal: 0.003785411784,
    qt: 0.000946352946,
    pt: 0.000473176473,
    cup: 0.0002365882365,
    floz: 0.0000295735295625,
    tbsp: 0.00001478676478125,
    tsp: 0.00000492892159375,
    galimp: 0.00454609,
  },
  area: {
    m2: 1,
    km2: 1e6,
    cm2: 1e-4,
    mm2: 1e-6,
    ha: 1e4,
    a: 100,
    acre: 4046.8564224,
    ft2: 0.09290304,
    in2: 0.00064516,
    yd2: 0.83612736,
    mi2: 2589988.110336,
    pyeong: 400 / 121,
  },
  speed: {
    'm/s': 1,
    'km/h': 1 / 3.6,
    mph: 0.44704,
    knot: 1852 / 3600,
    'ft/s': 0.3048,
  },
  data: {
    bit: 1,
    B: 8,
    kbit: 1e3,
    Mbit: 1e6,
    Gbit: 1e9,
    Tbit: 1e12,
    kB: 8e3,
    MB: 8e6,
    GB: 8e9,
    TB: 8e12,
    PB: 8e15,
    Kibit: 1024,
    Mibit: 1024 ** 2,
    Gibit: 1024 ** 3,
    KiB: 8 * 1024,
    MiB: 8 * 1024 ** 2,
    GiB: 8 * 1024 ** 3,
    TiB: 8 * 1024 ** 4,
    PiB: 8 * 1024 ** 5,
  },
  time: {
    s: 1,
    ns: 1e-9,
    us: 1e-6,
    ms: 1e-3,
    min: 60,
    h: 3600,
    d: 86400,
    wk: 604800,
    mo: 2629746,
    yr: 31556952,
  },
  pressure: {
    Pa: 1,
    hPa: 100,
    kPa: 1e3,
    MPa: 1e6,
    bar: 1e5,
    mbar: 100,
    atm: 101325,
    psi: 6894.757293168,
    mmHg: 133.322387415,
    torr: 101325 / 760,
    inHg: 3386.389,
  },
  energy: {
    J: 1,
    kJ: 1e3,
    MJ: 1e6,
    cal: 4.184,
    kcal: 4184,
    Wh: 3600,
    kWh: 3.6e6,
    eV: 1.602176634e-19,
    BTU: 1055.05585262,
  },
  temperature: { C: null, F: null, K: null, R: null },
};

const ALIASES = {
  meter: 'm',
  meters: 'm',
  metre: 'm',
  kilometer: 'km',
  kilometers: 'km',
  centimeter: 'cm',
  millimeter: 'mm',
  µm: 'um',
  micrometer: 'um',
  nanometer: 'nm',
  mile: 'mi',
  miles: 'mi',
  yard: 'yd',
  foot: 'ft',
  feet: 'ft',
  inch: 'in',
  inches: 'in',
  'nautical mile': 'nmi',
  kilogram: 'kg',
  kilograms: 'kg',
  gram: 'g',
  grams: 'g',
  milligram: 'mg',
  µg: 'ug',
  tonne: 't',
  ton: 't',
  pound: 'lb',
  pounds: 'lb',
  lbs: 'lb',
  ounce: 'oz',
  ounces: 'oz',
  stone: 'st',
  liter: 'l',
  litre: 'l',
  liters: 'l',
  L: 'l',
  milliliter: 'ml',
  mL: 'ml',
  cc: 'cm3',
  'm³': 'm3',
  'cm³': 'cm3',
  gallon: 'gal',
  'us gal': 'gal',
  'imperial gallon': 'galimp',
  quart: 'qt',
  pint: 'pt',
  'fl oz': 'floz',
  tablespoon: 'tbsp',
  teaspoon: 'tsp',
  'm²': 'm2',
  'km²': 'km2',
  'cm²': 'cm2',
  sqm: 'm2',
  hectare: 'ha',
  acres: 'acre',
  sqft: 'ft2',
  'ft²': 'ft2',
  평: 'pyeong',
  근: 'geun',
  kph: 'km/h',
  kmh: 'km/h',
  'mi/h': 'mph',
  kn: 'knot',
  knots: 'knot',
  kt: 'knot',
  fps: 'ft/s',
  bits: 'bit',
  b: 'bit',
  byte: 'B',
  bytes: 'B',
  kilobyte: 'kB',
  KB: 'kB',
  megabyte: 'MB',
  gigabyte: 'GB',
  terabyte: 'TB',
  petabyte: 'PB',
  kibibyte: 'KiB',
  mebibyte: 'MiB',
  gibibyte: 'GiB',
  tebibyte: 'TiB',
  pebibyte: 'PiB',
  kilobit: 'kbit',
  megabit: 'Mbit',
  gigabit: 'Gbit',
  Kb: 'kbit',
  Mb: 'Mbit',
  Gb: 'Gbit',
  Tb: 'Tbit',
  second: 's',
  seconds: 's',
  sec: 's',
  nanosecond: 'ns',
  microsecond: 'us',
  µs: 'us',
  millisecond: 'ms',
  minute: 'min',
  minutes: 'min',
  hour: 'h',
  hours: 'h',
  hr: 'h',
  day: 'd',
  days: 'd',
  week: 'wk',
  weeks: 'wk',
  month: 'mo',
  months: 'mo',
  year: 'yr',
  years: 'yr',
  y: 'yr',
  pascal: 'Pa',
  millibar: 'mbar',
  atmosphere: 'atm',
  joule: 'J',
  joules: 'J',
  calorie: 'cal',
  kilocalorie: 'kcal',
  Cal: 'kcal',
  btu: 'BTU',
  kwh: 'kWh',
  wh: 'Wh',
  celsius: 'C',
  '°C': 'C',
  fahrenheit: 'F',
  '°F': 'F',
  kelvin: 'K',
  rankine: 'R',
  '°R': 'R',
};

const exactIndex = new Map();
for (const [category, units] of Object.entries(CATEGORIES)) {
  for (const unit of Object.keys(units))
    exactIndex.set(unit, { category, unit });
}
for (const [alias, unit] of Object.entries(ALIASES)) {
  if (!exactIndex.has(alias)) exactIndex.set(alias, exactIndex.get(unit));
}
const foldedIndex = new Map();
for (const [key, target] of exactIndex) {
  const folded = key.toLowerCase();
  const existing = foldedIndex.get(folded);
  foldedIndex.set(
    folded,
    existing && existing.unit !== target.unit ? 'ambiguous' : target
  );
}

function resolve(text, label) {
  const key = String(text ?? '').trim();
  if (!key) throw new Error(`${label} unit is required`);
  const exact = exactIndex.get(key);
  if (exact) return exact;
  const folded = foldedIndex.get(key.toLowerCase());
  if (folded === 'ambiguous')
    throw new Error(
      `unit '${key}' is ambiguous; check upper/lower case (for example 'MB' megabyte vs 'Mb' megabit)`
    );
  if (folded) return folded;
  throw new Error(
    `unknown ${label} unit '${key}'. Categories: ${Object.keys(CATEGORIES).join(', ')}`
  );
}

const toKelvin = {
  C: (degrees) => degrees + 273.15,
  F: (degrees) => ((degrees - 32) * 5) / 9 + 273.15,
  K: (degrees) => degrees,
  R: (degrees) => (degrees * 5) / 9,
};
const fromKelvin = {
  C: (kelvin) => kelvin - 273.15,
  F: (kelvin) => ((kelvin - 273.15) * 9) / 5 + 32,
  K: (kelvin) => kelvin,
  R: (kelvin) => (kelvin * 9) / 5,
};

const amount = Number(value);
if (value == null || value === '' || !Number.isFinite(amount))
  throw new Error('value must be a finite number');
const source = resolve(from, 'from');
const target = resolve(to, 'to');
if (source.category !== target.category) {
  throw new Error(
    `cannot convert ${source.category} (${source.unit}) to ${target.category} (${target.unit})`
  );
}

let converted;
if (source.category === 'temperature') {
  const kelvin = toKelvin[source.unit](amount);
  if (kelvin < 0) throw new Error('temperature is below absolute zero');
  converted = fromKelvin[target.unit](kelvin);
} else {
  if (
    amount < 0 &&
    ['length', 'mass', 'volume', 'area', 'data'].includes(source.category)
  ) {
    throw new Error(`${source.category} cannot be negative`);
  }
  const units = CATEGORIES[source.category];
  converted = (amount * units[source.unit]) / units[target.unit];
}

return {
  value: amount,
  from: source.unit,
  to: target.unit,
  category: source.category,
  result: Number(converted.toPrecision(12)),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="convertNumberBase" data-tool-id="convertNumberBase" data-tool-title="convertNumberBase" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Digits above 9 use a-z, case-insensitive. Up to 4096 digits. Returns: { input, fromBase, toBase, result, decimal, binary, octal, hex, bitLength, isSafeInteger }. All converted values are strings.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `value` | `STRING` | ✓ | Integer to convert, e.g. 'ff', '0b1010', '-12345678901234567890' |
| `fromBase` | `INTEGER` |  | Base of value, 2-36 (default 10, or taken from a prefix) |
| `toBase` | `INTEGER` |  | Base for result, 2-36 (default 16) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const DIGITS = '0123456789abcdefghijklmnopqrstuvwxyz';
const PREFIXES = { '0x': 16, '0b': 2, '0o': 8 };

function checkBase(base, label) {
  if (!Number.isInteger(base) || base < 2 || base > 36)
    throw new Error(`${label} must be an integer from 2 to 36`);
  return base;
}

function parseBig(text, base) {
  let result = 0n;
  const bigBase = BigInt(base);
  for (const char of text) {
    const digit = DIGITS.indexOf(char);
    if (digit < 0 || digit >= base)
      throw new Error(`digit '${char}' is not valid in base ${base}`);
    result = result * bigBase + BigInt(digit);
  }
  return result;
}

function formatBig(number, base) {
  if (number === 0n) return '0';
  const negative = number < 0n;
  let remaining = negative ? -number : number;
  const bigBase = BigInt(base);
  let out = '';
  while (remaining > 0n) {
    out = DIGITS[Number(remaining % bigBase)] + out;
    remaining /= bigBase;
  }
  return (negative ? '-' : '') + out;
}

if (value == null || String(value).trim() === '')
  throw new Error('value is required');
let text = String(value).trim().toLowerCase().replace(/[_\s]/g, '');
let negative = false;
if (text.startsWith('-') || text.startsWith('+')) {
  negative = text.startsWith('-');
  text = text.slice(1);
}
let base = fromBase == null ? null : checkBase(Number(fromBase), 'fromBase');
const prefix = PREFIXES[text.slice(0, 2)];
if (prefix && (base == null || base === prefix)) {
  base = prefix;
  text = text.slice(2);
}
base ??= 10;
if (text === '') throw new Error('value has no digits');
if (text.length > 4096) throw new Error('value is limited to 4096 digits');
const target = toBase == null ? 16 : checkBase(Number(toBase), 'toBase');

const parsed = parseBig(text, base);
const number = negative ? -parsed : parsed;
const magnitudeBits = parsed === 0n ? 0 : parsed.toString(2).length;

return {
  input: String(value),
  fromBase: base,
  toBase: target,
  result: formatBig(number, target),
  decimal: number.toString(10),
  binary: formatBig(number, 2),
  octal: formatBig(number, 8),
  hex: formatBig(number, 16),
  bitLength: magnitudeBits,
  isSafeInteger: parsed <= BigInt(Number.MAX_SAFE_INTEGER),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="colorConvert" data-tool-id="colorConvert" data-tool-title="colorConvert" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Accepts #rgb, #rgba, #rrggbb, #rrggbbaa, rgb()/rgba(), hsl()/hsla() and a few basic names (black, white, red, gray, ...). Thresholds: AA normal text 4.5, AA large text and UI components 3, AAA normal text 7, AAA large text 4.5. Alpha is ignored for contrast. Returns: { hex, rgb: { r, g, b }, rgbString, hsl: { h, s, l }, hslString, alpha, relativeLuminance, contrast?: { background, ratio, AA: { normalText, largeText, uiComponents }, AAA: { normalText, largeText }, note } }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `color` | `STRING` | ✓ | Color to convert, e.g. '#336699', 'rgb(51, 102, 153)', 'hsl(210, 50%, 40%)' |
| `background` | `STRING` |  | Background color for the contrast check (optional) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const NAMED = {
  black: '#000000',
  white: '#ffffff',
  red: '#ff0000',
  green: '#008000',
  blue: '#0000ff',
  yellow: '#ffff00',
  cyan: '#00ffff',
  magenta: '#ff00ff',
  gray: '#808080',
  grey: '#808080',
  orange: '#ffa500',
  purple: '#800080',
};

function clamp(number, low, high) {
  return Math.min(high, Math.max(low, number));
}

function channel(text, label) {
  const trimmed = text.trim();
  const number = trimmed.endsWith('%')
    ? parseFloat(trimmed) * 2.55
    : parseFloat(trimmed);
  if (!Number.isFinite(number) || number < 0 || number > 255)
    throw new Error(`${label} channel out of range: ${text}`);
  return number;
}

function hslToRgb(hue, saturation, lightness) {
  const sat = saturation / 100;
  const light = lightness / 100;
  const chroma = (1 - Math.abs(2 * light - 1)) * sat;
  const sector = (((hue % 360) + 360) % 360) / 60;
  const second = chroma * (1 - Math.abs((sector % 2) - 1));
  const [red, green, blue] = [
    [chroma, second, 0],
    [second, chroma, 0],
    [0, chroma, second],
    [0, second, chroma],
    [second, 0, chroma],
    [chroma, 0, second],
  ][Math.floor(sector) % 6];
  const match = light - chroma / 2;
  return {
    r: (red + match) * 255,
    g: (green + match) * 255,
    b: (blue + match) * 255,
  };
}

function parseColor(input, label) {
  if (input == null || String(input).trim() === '')
    throw new Error(`${label} is required`);
  const text = String(input).trim().toLowerCase();
  const named = NAMED[text];
  const hex =
    named ?? (/^#?[0-9a-f]{3,8}$/.test(text) ? text.replace('#', '') : null);
  if (hex != null) {
    const digits = hex.replace('#', '');
    if (![3, 4, 6, 8].includes(digits.length))
      throw new Error(`${label}: hex colors need 3, 4, 6 or 8 digits`);
    const full =
      digits.length <= 4
        ? [...digits].map((char) => char + char).join('')
        : digits;
    return {
      r: parseInt(full.slice(0, 2), 16),
      g: parseInt(full.slice(2, 4), 16),
      b: parseInt(full.slice(4, 6), 16),
      alpha: full.length === 8 ? parseInt(full.slice(6, 8), 16) / 255 : 1,
    };
  }
  const functional = /^(rgba?|hsla?)\(([^)]*)\)$/.exec(text);
  if (!functional)
    throw new Error(
      `${label}: unsupported color '${input}' (use #hex, rgb(), hsl() or a basic name)`
    );
  const parts = functional[2].split(/[\s,/]+/).filter(Boolean);
  if (parts.length < 3 || parts.length > 4)
    throw new Error(`${label}: expected 3 or 4 components`);
  const alphaText = parts[3];
  const alpha =
    alphaText == null
      ? 1
      : clamp(
          alphaText.endsWith('%')
            ? parseFloat(alphaText) / 100
            : parseFloat(alphaText),
          0,
          1
        );
  if (functional[1].startsWith('rgb')) {
    return {
      r: channel(parts[0], 'red'),
      g: channel(parts[1], 'green'),
      b: channel(parts[2], 'blue'),
      alpha,
    };
  }
  const hue = parseFloat(parts[0]);
  const saturation = parseFloat(parts[1]);
  const lightness = parseFloat(parts[2]);
  if (
    ![hue, saturation, lightness].every(Number.isFinite) ||
    saturation < 0 ||
    saturation > 100 ||
    lightness < 0 ||
    lightness > 100
  ) {
    throw new Error(`${label}: invalid hsl() values`);
  }
  return { ...hslToRgb(hue, saturation, lightness), alpha };
}

function toHsl({ r, g, b }) {
  const red = r / 255;
  const green = g / 255;
  const blue = b / 255;
  const high = Math.max(red, green, blue);
  const low = Math.min(red, green, blue);
  const lightness = (high + low) / 2;
  const delta = high - low;
  let hue = 0;
  let saturation = 0;
  if (delta !== 0) {
    saturation = delta / (1 - Math.abs(2 * lightness - 1));
    if (high === red) hue = 60 * (((green - blue) / delta) % 6);
    else if (high === green) hue = 60 * ((blue - red) / delta + 2);
    else hue = 60 * ((red - green) / delta + 4);
  }
  return {
    h: Math.round((hue + 360) % 360),
    s: Math.round(saturation * 1000) / 10,
    l: Math.round(lightness * 1000) / 10,
  };
}

const linear = (value) => {
  const scaled = value / 255;
  return scaled <= 0.04045 ? scaled / 12.92 : ((scaled + 0.055) / 1.055) ** 2.4;
};
const luminance = ({ r, g, b }) =>
  0.2126 * linear(r) + 0.7152 * linear(g) + 0.0722 * linear(b);

function describe(color) {
  const rounded = {
    r: Math.round(color.r),
    g: Math.round(color.g),
    b: Math.round(color.b),
  };
  const hex =
    '#' +
    [rounded.r, rounded.g, rounded.b]
      .map((part) => part.toString(16).padStart(2, '0'))
      .join('');
  const hsl = toHsl(rounded);
  return {
    hex,
    rgb: rounded,
    rgbString: `rgb(${rounded.r}, ${rounded.g}, ${rounded.b})`,
    hsl,
    hslString: `hsl(${hsl.h}, ${hsl.s}%, ${hsl.l}%)`,
    alpha: Math.round(color.alpha * 1000) / 1000,
    relativeLuminance: Number(luminance(rounded).toFixed(4)),
  };
}

const foreground = parseColor(color, 'color');
const result = describe(foreground);
if (background != null && String(background).trim() !== '') {
  const backdrop = parseColor(background, 'background');
  const first = luminance(describe(foreground).rgb);
  const second = luminance(describe(backdrop).rgb);
  const ratio =
    (Math.max(first, second) + 0.05) / (Math.min(first, second) + 0.05);
  result.contrast = {
    background: describe(backdrop).hex,
    ratio: Math.floor(ratio * 100) / 100,
    AA: {
      normalText: ratio >= 4.5,
      largeText: ratio >= 3,
      uiComponents: ratio >= 3,
    },
    AAA: { normalText: ratio >= 7, largeText: ratio >= 4.5 },
    note:
      foreground.alpha < 1 || backdrop.alpha < 1
        ? 'alpha is ignored in the contrast calculation'
        : null,
  };
}
return result;
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="cidrCalc" data-tool-id="cidrCalc" data-tool-title="cidrCalc" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

IPv4: netmask, wildcard, broadcast, first and last host and usable host count (/31 follows RFC 3021 and /32 is a single host; neither has a broadcast address). IPv6: first and last address in RFC 5952 compressed form plus the expanded network. Address counts are strings because IPv6 ranges exceed safe integers. Returns: { version, cidr, prefixLength, network, totalAddresses, inputIsNetworkAddress, netmask?, wildcardMask?, broadcast?, firstHost?, lastHost?, usableHosts?, firstAddress?, lastAddress?, expandedNetwork?, contains?: { address, inRange } }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `cidr` | `STRING` | ✓ | Network in CIDR notation, e.g. '10.0.0.0/8' or '2001:db8::/32' (no prefix means a single host) |
| `contains` | `STRING` |  | Address to test for membership (optional) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
function parseIpv4(text) {
  const parts = text.split('.');
  if (parts.length !== 4) return null;
  let value = 0n;
  for (const part of parts) {
    if (
      !/^\d{1,3}$/.test(part) ||
      Number(part) > 255 ||
      (part.length > 1 && part.startsWith('0'))
    )
      return null;
    value = (value << 8n) | BigInt(part);
  }
  return value;
}

function parseIpv6(input) {
  let text = input.toLowerCase();
  const zone = text.indexOf('%');
  if (zone >= 0) text = text.slice(0, zone);
  let tail = [];
  const lastColon = text.lastIndexOf(':');
  if (text.slice(lastColon + 1).includes('.')) {
    const embedded = parseIpv4(text.slice(lastColon + 1));
    if (embedded == null) return null;
    tail = [(embedded >> 16n).toString(16), (embedded & 0xffffn).toString(16)];
    text = text.slice(0, lastColon + 1) + 'x';
  }
  const halves = text.split('::');
  if (halves.length > 2) return null;
  const split = (half) => (half === '' ? [] : half.split(':'));
  const head = split(halves[0]).flatMap((group) =>
    group === 'x' ? tail : [group]
  );
  const rest =
    halves.length === 2
      ? split(halves[1]).flatMap((group) => (group === 'x' ? tail : [group]))
      : [];
  const missing = 8 - head.length - rest.length;
  if (halves.length === 1 ? missing !== 0 : missing < 1) return null;
  const groups = [
    ...head,
    ...new Array(halves.length === 2 ? missing : 0).fill('0'),
    ...rest,
  ];
  let value = 0n;
  for (const group of groups) {
    if (!/^[0-9a-f]{1,4}$/.test(group)) return null;
    value = (value << 16n) | BigInt('0x' + group);
  }
  return value;
}

function formatIpv4(value) {
  return [24n, 16n, 8n, 0n]
    .map((shift) => String((value >> shift) & 255n))
    .join('.');
}

function formatIpv6(value) {
  const groups = [];
  for (let shift = 112n; shift >= 0n; shift -= 16n)
    groups.push(((value >> shift) & 0xffffn).toString(16));
  let bestStart = -1;
  let bestLength = 0;
  for (let index = 0; index < 8;) {
    if (groups[index] !== '0') {
      index++;
      continue;
    }
    let end = index;
    while (end < 8 && groups[end] === '0') end++;
    if (end - index > bestLength && end - index >= 2) {
      bestStart = index;
      bestLength = end - index;
    }
    index = end;
  }
  if (bestStart < 0) return groups.join(':');
  return (
    groups.slice(0, bestStart).join(':') +
    '::' +
    groups.slice(bestStart + bestLength).join(':')
  );
}

function expandIpv6(value) {
  const groups = [];
  for (let shift = 112n; shift >= 0n; shift -= 16n)
    groups.push(((value >> shift) & 0xffffn).toString(16).padStart(4, '0'));
  return groups.join(':');
}

function parseAddress(text, label) {
  const trimmed = String(text).trim();
  const v4 = parseIpv4(trimmed);
  if (v4 != null) return { version: 4, value: v4, bits: 32n };
  const v6 = trimmed.includes(':') ? parseIpv6(trimmed) : null;
  if (v6 != null) return { version: 6, value: v6, bits: 128n };
  throw new Error(`${label} is not a valid IPv4 or IPv6 address: ${text}`);
}

if (cidr == null || String(cidr).trim() === '')
  throw new Error('cidr is required (e.g. 192.168.1.0/24 or 2001:db8::/32)');
const [addressText, prefixText, extra] = String(cidr).trim().split('/');
if (extra != null) throw new Error('cidr has more than one /');
const address = parseAddress(addressText, 'cidr');
const prefix = prefixText == null ? Number(address.bits) : Number(prefixText);
if (prefixText != null && !/^\d{1,3}$/.test(prefixText))
  throw new Error(`invalid prefix length '${prefixText}'`);
if (!Number.isInteger(prefix) || prefix < 0 || BigInt(prefix) > address.bits) {
  throw new Error(
    `prefix length must be 0..${address.bits} for IPv${address.version}`
  );
}

const hostBits = address.bits - BigInt(prefix);
const allOnes = (1n << address.bits) - 1n;
const hostMask = (1n << hostBits) - 1n;
const networkMask = allOnes ^ hostMask;
const network = address.value & networkMask;
const last = network | hostMask;
const total = 1n << hostBits;
const format = address.version === 4 ? formatIpv4 : formatIpv6;

const result = {
  version: address.version,
  cidr: `${format(network)}/${prefix}`,
  prefixLength: prefix,
  network: format(network),
  totalAddresses: total.toString(),
  inputIsNetworkAddress: address.value === network,
};

if (address.version === 4) {
  const usable = prefix >= 31 ? total : total - 2n;
  Object.assign(result, {
    netmask: formatIpv4(networkMask),
    wildcardMask: formatIpv4(hostMask),
    broadcast: prefix >= 31 ? null : formatIpv4(last),
    firstHost: formatIpv4(prefix >= 31 ? network : network + 1n),
    lastHost: formatIpv4(prefix >= 31 ? last : last - 1n),
    usableHosts: usable.toString(),
  });
} else {
  Object.assign(result, {
    firstAddress: formatIpv6(network),
    lastAddress: formatIpv6(last),
    expandedNetwork: expandIpv6(network),
  });
}

if (contains != null && String(contains).trim() !== '') {
  const candidate = parseAddress(contains, 'contains');
  result.contains = {
    address: String(contains).trim(),
    inRange:
      candidate.version === address.version &&
      (candidate.value & networkMask) === network,
  };
}
return result;
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="geoDistance" data-tool-id="geoDistance" data-tool-title="geoDistance" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Uses a spherical Earth with mean radius 6371.0088 km, so results can differ from ellipsoidal (WGS84) distances by up to about 0.5%. Returns: { distance, unit, distanceKm, initialBearing, finalBearing, compassDirection, midpoint: { lat, lon } }. Bearings are degrees clockwise from true north.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `lat1` | `NUMBER` | ✓ | Start latitude in decimal degrees |
| `lon1` | `NUMBER` | ✓ | Start longitude in decimal degrees |
| `lat2` | `NUMBER` | ✓ | End latitude in decimal degrees |
| `lon2` | `NUMBER` | ✓ | End longitude in decimal degrees |
| `unit` | `STRING` |  | 'km' (default), 'm', 'mi' or 'nmi' |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const EARTH_RADIUS_KM = 6371.0088;
const UNIT_KM = { km: 1, m: 0.001, mi: 1.609344, nmi: 1.852 };
const COMPASS = [
  'N',
  'NNE',
  'NE',
  'ENE',
  'E',
  'ESE',
  'SE',
  'SSE',
  'S',
  'SSW',
  'SW',
  'WSW',
  'W',
  'WNW',
  'NW',
  'NNW',
];

function coordinate(value, label, limit) {
  const number = Number(value);
  if (
    value == null ||
    value === '' ||
    !Number.isFinite(number) ||
    Math.abs(number) > limit
  ) {
    throw new Error(`${label} must be a number between -${limit} and ${limit}`);
  }
  return number;
}

const radians = (angleDegrees) => (angleDegrees * Math.PI) / 180;
const degrees = (angle) => (angle * 180) / Math.PI;
const normalizeBearing = (angle) => (angle + 360) % 360;
const round = (number, places) => Number(number.toFixed(places));

function bearing(fromLat, fromLon, toLat, toLon) {
  const deltaLon = radians(toLon - fromLon);
  const east = Math.sin(deltaLon) * Math.cos(radians(toLat));
  const north =
    Math.cos(radians(fromLat)) * Math.sin(radians(toLat)) -
    Math.sin(radians(fromLat)) * Math.cos(radians(toLat)) * Math.cos(deltaLon);
  return normalizeBearing(degrees(Math.atan2(east, north)));
}

const startLat = coordinate(lat1, 'lat1', 90);
const startLon = coordinate(lon1, 'lon1', 180);
const endLat = coordinate(lat2, 'lat2', 90);
const endLon = coordinate(lon2, 'lon2', 180);
const chosenUnit =
  unit == null || unit === '' ? 'km' : String(unit).toLowerCase();
if (!(chosenUnit in UNIT_KM))
  throw new Error(`unit must be one of: ${Object.keys(UNIT_KM).join(', ')}`);

const phi1 = radians(startLat);
const phi2 = radians(endLat);
const deltaPhi = radians(endLat - startLat);
const deltaLambda = radians(endLon - startLon);
const haversine = Math.min(
  1,
  Math.sin(deltaPhi / 2) ** 2 +
    Math.cos(phi1) * Math.cos(phi2) * Math.sin(deltaLambda / 2) ** 2
);
const centralAngle =
  2 * Math.atan2(Math.sqrt(haversine), Math.sqrt(1 - haversine));
const distanceKm = EARTH_RADIUS_KM * centralAngle;

const bx = Math.cos(phi2) * Math.cos(deltaLambda);
const by = Math.cos(phi2) * Math.sin(deltaLambda);
const midLat = Math.atan2(
  Math.sin(phi1) + Math.sin(phi2),
  Math.sqrt((Math.cos(phi1) + bx) ** 2 + by ** 2)
);
const midLon = radians(startLon) + Math.atan2(by, Math.cos(phi1) + bx);

const samePoint = distanceKm === 0;
const initial = samePoint ? null : bearing(startLat, startLon, endLat, endLon);
const final = samePoint
  ? null
  : normalizeBearing(bearing(endLat, endLon, startLat, startLon) + 180);

return {
  distance: round(distanceKm / UNIT_KM[chosenUnit], 3),
  unit: chosenUnit,
  distanceKm: round(distanceKm, 3),
  initialBearing: initial == null ? null : round(initial, 2),
  finalBearing: final == null ? null : round(final, 2),
  compassDirection:
    initial == null ? null : COMPASS[Math.round(initial / 22.5) % 16],
  midpoint: {
    lat: round(degrees(midLat), 6),
    lon: round(((degrees(midLon) + 540) % 360) - 180, 6),
  },
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="validateChecksum" data-tool-id="validateChecksum" data-tool-title="validateChecksum" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Spaces and hyphens are ignored. With `type` auto, it detects IBAN (two leading letters), ISBN-10 (10 characters), ISBN-13 (978/979 + 10 digits), EAN-13 (13 digits) and otherwise Luhn. IBAN checks the country length and mod-97. Returns: { type, detected, normalized, valid, reason, details }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `value` | `STRING` | ✓ | Number to check, e.g. 'GB82 WEST 1234 5698 7654 32' or '978-0-306-40615-7' |
| `type` | `STRING` |  | 'auto' (default), 'luhn', 'iban', 'isbn10', 'isbn13' or 'ean13' |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const TYPES = ['auto', 'luhn', 'iban', 'isbn10', 'isbn13', 'ean13'];
const IBAN_LENGTHS = Object.fromEntries(
  (
    'AD24 AE23 AL28 AT20 AZ28 BA20 BE16 BG22 BH22 BI27 BR29 BY28 CH21 CR22 CY28 CZ24 DE22 DJ27 DK18 ' +
    'DO28 EE20 EG29 ES24 FI18 FK18 FO18 FR27 GB22 GE22 GI23 GL18 GR27 GT28 HR21 HU28 IE22 IL23 IQ23 IS26 IT27 JO30 ' +
    'KW30 KZ20 LB28 LC32 LI21 LT20 LU20 LV21 LY25 MC27 MD24 ME22 MK19 MN20 MR27 MT31 MU30 NI28 NL18 NO15 OM23 PK24 ' +
    'PL28 PS29 PT25 QA29 RO24 RS22 RU33 SA24 SC31 SD18 SE24 SI19 SK24 SM27 SO23 ST25 SV28 TL23 TN24 TR26 UA29 VA22 ' +
    'VG24 XK20 YE30'
  )
    .split(' ')
    .map((entry) => [entry.slice(0, 2), Number(entry.slice(2))])
);

function luhn(digits) {
  if (!/^\d{2,32}$/.test(digits))
    return { valid: false, reason: 'Luhn input must be 2 to 32 digits' };
  let sum = 0;
  [...digits].reverse().forEach((char, index) => {
    let digit = Number(char);
    if (index % 2 === 1) {
      digit *= 2;
      if (digit > 9) digit -= 9;
    }
    sum += digit;
  });
  return sum % 10 === 0
    ? { valid: true }
    : { valid: false, reason: 'Luhn checksum does not match' };
}

function iban(text) {
  if (!/^[A-Z]{2}\d{2}[A-Z0-9]{8,30}$/.test(text))
    return {
      valid: false,
      reason:
        'IBAN must be a country code, 2 check digits and 8 to 30 letters or digits',
    };
  const country = text.slice(0, 2);
  const expected = IBAN_LENGTHS[country];
  if (expected == null)
    return {
      valid: false,
      reason: `unknown IBAN country code ${country}`,
      details: { country },
    };
  if (text.length !== expected)
    return {
      valid: false,
      reason: `${country} IBANs have ${expected} characters, got ${text.length}`,
      details: { country },
    };
  const rearranged = text.slice(4) + text.slice(0, 4);
  let remainder = 0;
  for (const char of rearranged) {
    const chunk = /\d/.test(char) ? char : String(char.charCodeAt(0) - 55);
    for (const digit of chunk)
      remainder = (remainder * 10 + Number(digit)) % 97;
  }
  const details = {
    country,
    checkDigits: text.slice(2, 4),
    bban: text.slice(4),
  };
  return remainder === 1
    ? { valid: true, details }
    : { valid: false, reason: 'IBAN mod-97 check failed', details };
}

function isbn10(text) {
  if (!/^\d{9}[\dX]$/.test(text))
    return {
      valid: false,
      reason: 'ISBN-10 must be 9 digits followed by a digit or X',
    };
  const sum = [...text].reduce(
    (total, char, index) =>
      total + (char === 'X' ? 10 : Number(char)) * (10 - index),
    0
  );
  return sum % 11 === 0
    ? { valid: true }
    : { valid: false, reason: 'ISBN-10 checksum does not match' };
}

function ean13(text, label) {
  if (!/^\d{13}$/.test(text))
    return { valid: false, reason: `${label} must be 13 digits` };
  const sum = [...text.slice(0, 12)].reduce(
    (total, char, index) => total + Number(char) * (index % 2 === 0 ? 1 : 3),
    0
  );
  const check = (10 - (sum % 10)) % 10;
  return check === Number(text[12])
    ? { valid: true }
    : { valid: false, reason: `${label} check digit should be ${check}` };
}

function isbn13(text) {
  if (!/^97[89]/.test(text))
    return { valid: false, reason: 'ISBN-13 must start with 978 or 979' };
  return ean13(text, 'ISBN-13');
}

function detect(text) {
  if (/^[A-Z]{2}\d{2}/.test(text)) return 'iban';
  if (/^\d{9}[\dX]$/.test(text)) return 'isbn10';
  if (/^97[89]\d{10}$/.test(text)) return 'isbn13';
  if (/^\d{13}$/.test(text)) return 'ean13';
  if (/^\d+$/.test(text)) return 'luhn';
  throw new Error('could not detect the checksum type; set type explicitly');
}

if (value == null || String(value).trim() === '')
  throw new Error('value is required');
const chosen =
  type == null || type === ''
    ? 'auto'
    : String(type).toLowerCase().replace(/[-_ ]/g, '');
if (!TYPES.includes(chosen))
  throw new Error(`type must be one of: ${TYPES.join(', ')}`);
const normalized = String(value).toUpperCase().replace(/[\s-]/g, '');
if (normalized.length > 64)
  throw new Error('value is limited to 64 characters');
const resolved = chosen === 'auto' ? detect(normalized) : chosen;

const checks = {
  luhn,
  iban,
  isbn10,
  isbn13,
  ean13: (text) => ean13(text, 'EAN-13'),
};
const outcome = checks[resolved](normalized);
return {
  type: resolved,
  detected: chosen === 'auto',
  normalized,
  valid: outcome.valid,
  reason: outcome.valid ? null : outcome.reason,
  details: outcome.details ?? null,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="calculateLoan" data-tool-id="calculateLoan" data-tool-title="calculateLoan" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Interest is the annual rate divided by 12 and charged on the remaining balance each month; the last payment absorbs rounding so the balance ends at zero. Currency-agnostic: use decimals 0 for KRW or JPY. Up to 1200 months. Returns: { method, principal, annualRatePercent, months, monthlyPayment (equal-installment only), firstPayment, lastPayment, totalPayment, totalInterest, schedule?: [{ period, payment, principal, interest, balance }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `principal` | `NUMBER` | ✓ | Loan amount |
| `annualRatePercent` | `NUMBER` | ✓ | Annual interest rate in percent, e.g. 4.5 |
| `months` | `INTEGER` | ✓ | Number of monthly payments (1-1200) |
| `method` | `STRING` |  | 'equal-installment' (default) or 'equal-principal' |
| `decimals` | `INTEGER` |  | Decimal places for rounding amounts (0-6, default 2) |
| `includeSchedule` | `BOOLEAN` |  | Include the per-month schedule (default true) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const METHODS = ['equal-installment', 'equal-principal'];

const amount = Number(principal);
if (principal == null || !Number.isFinite(amount) || amount <= 0)
  throw new Error('principal must be a positive number');
const ratePercent = Number(annualRatePercent);
if (
  annualRatePercent == null ||
  !Number.isFinite(ratePercent) ||
  ratePercent < 0 ||
  ratePercent > 100
) {
  throw new Error('annualRatePercent must be between 0 and 100');
}
const periods = Number(months);
if (!Number.isInteger(periods) || periods < 1 || periods > 1200)
  throw new Error('months must be an integer from 1 to 1200');
const chosen =
  method == null || method === '' ? 'equal-installment' : String(method);
if (!METHODS.includes(chosen))
  throw new Error(`method must be one of: ${METHODS.join(', ')}`);
const places = decimals == null ? 2 : Number(decimals);
if (!Number.isInteger(places) || places < 0 || places > 6)
  throw new Error('decimals must be 0..6');
const withSchedule = includeSchedule == null ? true : Boolean(includeSchedule);

const round = (number) => {
  const factor = 10 ** places;
  return (
    Math.round((number + Number.EPSILON * Math.sign(number)) * factor) / factor
  );
};
const monthlyRate = ratePercent / 100 / 12;
const level =
  monthlyRate === 0
    ? amount / periods
    : (amount * monthlyRate) / (1 - (1 + monthlyRate) ** -periods);

const schedule = [];
let balance = amount;
let totalInterest = 0;
let totalPaid = 0;
let principalShown = 0;
let firstRow = null;
let lastRow = null;
for (let period = 1; period <= periods; period++) {
  const interest = balance * monthlyRate;
  const principalPart =
    chosen === 'equal-installment'
      ? period === periods
        ? balance
        : level - interest
      : amount / periods;
  const payment = principalPart + interest;
  balance = period === periods ? 0 : balance - principalPart;
  totalInterest += interest;
  totalPaid += payment;
  const closing = period === periods;
  const principalRounded = closing
    ? round(amount - principalShown)
    : round(principalPart);
  principalShown += principalRounded;
  lastRow = {
    period,
    payment: closing
      ? round(principalRounded + round(interest))
      : round(payment),
    principal: principalRounded,
    interest: round(interest),
    balance: round(Math.max(balance, 0)),
  };
  if (firstRow == null) firstRow = lastRow;
  if (withSchedule) schedule.push(lastRow);
}

const result = {
  method: chosen,
  principal: amount,
  annualRatePercent: ratePercent,
  months: periods,
  monthlyPayment: chosen === 'equal-installment' ? round(level) : null,
  firstPayment: firstRow.payment,
  lastPayment: lastRow.payment,
  totalPayment: round(totalPaid),
  totalInterest: round(totalInterest),
};
if (withSchedule) result.schedule = schedule;
return result;
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="compoundInterest" data-tool-id="compoundInterest" data-tool-title="compoundInterest" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

`compoundsPerYear` sets the compounding frequency (1 annual, 12 monthly, 365 daily, 0 continuous); contributions are made `contributionsPerYear` times a year at the end or beginning of each period. Nominal rates only, no taxes, fees or inflation. Returns: { futureValue, principalGrowth, contributionsGrowth, totalContributed, totalInterest, effectiveAnnualRatePercent, compounding, yearly: [{ year, balance, contributed, interest }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `principal` | `NUMBER` |  | Starting amount (default 0) |
| `annualRatePercent` | `NUMBER` | ✓ | Nominal annual interest rate in percent |
| `years` | `NUMBER` | ✓ | Investment period in years (may be fractional, max 200) |
| `compoundsPerYear` | `INTEGER` |  | Compounding periods per year, 0 for continuous (default 12) |
| `contribution` | `NUMBER` |  | Amount added each contribution period (default 0) |
| `contributionsPerYear` | `INTEGER` |  | Contributions per year (default: same as compoundsPerYear, or 12 for continuous) |
| `contributionTiming` | `STRING` |  | 'end' (default) or 'begin' of each period |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const startAmount = principal == null ? 0 : Number(principal);
if (!Number.isFinite(startAmount) || startAmount < 0)
  throw new Error('principal must be zero or a positive number');
const ratePercent = Number(annualRatePercent);
if (
  annualRatePercent == null ||
  !Number.isFinite(ratePercent) ||
  ratePercent <= -100 ||
  ratePercent > 1000
) {
  throw new Error('annualRatePercent must be a number above -100');
}
const duration = Number(years);
if (
  years == null ||
  !Number.isFinite(duration) ||
  duration <= 0 ||
  duration > 200
)
  throw new Error('years must be greater than 0 and at most 200');
const frequency = compoundsPerYear == null ? 12 : Number(compoundsPerYear);
if (!Number.isInteger(frequency) || frequency < 0 || frequency > 365)
  throw new Error('compoundsPerYear must be 0 (continuous) or 1..365');
const deposit = contribution == null ? 0 : Number(contribution);
if (!Number.isFinite(deposit) || deposit < 0)
  throw new Error('contribution must be zero or a positive number');
const depositsPerYear =
  contributionsPerYear == null
    ? frequency === 0
      ? 12
      : frequency
    : Number(contributionsPerYear);
if (
  !Number.isInteger(depositsPerYear) ||
  depositsPerYear < 1 ||
  depositsPerYear > 365
)
  throw new Error('contributionsPerYear must be 1..365');
const timing =
  contributionTiming == null || contributionTiming === ''
    ? 'end'
    : String(contributionTiming);
if (timing !== 'end' && timing !== 'begin')
  throw new Error("contributionTiming must be 'end' or 'begin'");
if (startAmount === 0 && deposit === 0)
  throw new Error('provide a principal, a contribution, or both');

const rate = ratePercent / 100;
const growth = (time) =>
  frequency === 0
    ? Math.exp(rate * time)
    : (1 + rate / frequency) ** (frequency * time);
const periodRate = growth(1 / depositsPerYear) - 1;

function balanceAt(time) {
  const lump = startAmount * growth(time);
  const count =
    timing === 'begin'
      ? Math.ceil(time * depositsPerYear - 1e-9)
      : Math.floor(time * depositsPerYear + 1e-9);
  let annuity;
  if (periodRate === 0) annuity = deposit * count;
  else
    annuity =
      deposit *
      (((1 + periodRate) ** count - 1) / periodRate) *
      (timing === 'begin' ? 1 + periodRate : 1);
  const remainder = time - count / depositsPerYear;
  return {
    lump,
    annuity: annuity * growth(remainder),
    deposited: deposit * count,
  };
}

const round = (number) =>
  Math.round((number + Number.EPSILON * Math.sign(number)) * 100) / 100;
const final = balanceAt(duration);
const futureValue = final.lump + final.annuity;
const totalContributed = startAmount + final.deposited;

const yearly = [];
for (let year = 1; year <= Math.min(Math.floor(duration), 200); year++) {
  const point = balanceAt(year);
  const balance = point.lump + point.annuity;
  yearly.push({
    year,
    balance: round(balance),
    contributed: round(startAmount + point.deposited),
    interest: round(balance - startAmount - point.deposited),
  });
}

return {
  futureValue: round(futureValue),
  principalGrowth: round(final.lump),
  contributionsGrowth: round(final.annuity),
  totalContributed: round(totalContributed),
  totalInterest: round(futureValue - totalContributed),
  effectiveAnnualRatePercent: Number(((growth(1) - 1) * 100).toFixed(6)),
  compounding: frequency === 0 ? 'continuous' : `${frequency} per year`,
  yearly,
};
```

</details>

</div>
</div>

</div>

## Date and time { #date-and-time }

The current time, time-zone conversion, parsing and formatting, date arithmetic, business days, meeting slots across zones, durations, relative time, and cron schedules.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="getCurrentTime" data-tool-id="getCurrentTime" data-tool-title="getCurrentTime" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `timeZone` | `STRING` |  | IANA time zone identifier (e.g., Asia/Seoul) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Returns the current time formatted as ISO-8601 with a timezone offset (+HH:MM / -HH:MM).
 *
 * - If no timezone is provided, the time zone of the machine running the app is used.
 *
 * JavaScript standard APIs only.
 */

const now = new Date();

// Format date/time parts in target timezone
const parts = new Intl.DateTimeFormat('en-CA', {
  timeZone,
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
  hour: '2-digit',
  minute: '2-digit',
  second: '2-digit',
  hour12: false,
}).formatToParts(now);

const m = {};
for (const p of parts) {
  m[p.type] = p.value;
}

// Milliseconds
const ms = String(now.getMilliseconds()).padStart(3, '0');

// Local time interpreted as UTC millis
const localAsUtc = Date.UTC(
  m.year,
  Number(m.month) - 1,
  m.day,
  m.hour,
  m.minute,
  m.second
);

// Actual UTC millis
const actualUtc = now.getTime();

const offsetMinutes = Math.round((localAsUtc - actualUtc) / 60000);

const sign = offsetMinutes >= 0 ? '+' : '-';
const abs = Math.abs(offsetMinutes);
const hh = String(Math.floor(abs / 60)).padStart(2, '0');
const mm = String(abs % 60).padStart(2, '0');

return (
  `${m.year}-${m.month}-${m.day}` +
  `T${m.hour}:${m.minute}:${m.second}.${ms}` +
  `${sign}${hh}:${mm}`
);
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="timezoneConvert" data-tool-id="timezoneConvert" data-tool-title="timezoneConvert" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `text` | `STRING` | ✓ | ISO date/time text |
| `toTimeZone` | `STRING` | ✓ | Target IANA time zone |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Renders the same instant in a different IANA time zone, with offset.
 *
 * Output is ISO-8601 with explicit ±HH:MM offset (NOT 'Z'), so the
 * time zone is unambiguous in the rendered string.
 *
 * Pure ES2024 - Intl.DateTimeFormat for components + manual offset calc.
 */

if (text == null || text === '') throw new Error('text required');
if (toTimeZone == null || toTimeZone === '')
  throw new Error('toTimeZone required');
const d = new Date(String(text));
if (isNaN(d.getTime())) throw new Error('invalid date: ' + text);

const fmt = new Intl.DateTimeFormat('en-CA', {
  timeZone: toTimeZone,
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
  hour: '2-digit',
  minute: '2-digit',
  second: '2-digit',
  hour12: false,
  fractionalSecondDigits: 3,
});

const parts = {};
for (const p of fmt.formatToParts(d)) parts[p.type] = p.value;

const hh = parts.hour === '24' ? '00' : parts.hour;
// Reconstruct the wall-clock instant in target zone, treat it as UTC,
// then derive the offset from the real UTC moment.
const wallUtc = Date.UTC(
  Number(parts.year),
  Number(parts.month) - 1,
  Number(parts.day),
  Number(hh),
  Number(parts.minute),
  Number(parts.second)
);
const offsetMin = Math.round((wallUtc - d.getTime()) / 60_000);

const sign = offsetMin >= 0 ? '+' : '-';
const aoh = Math.abs(offsetMin);
const oh = String(Math.floor(aoh / 60)).padStart(2, '0');
const om = String(aoh % 60).padStart(2, '0');
const frac = parts.fractionalSecond || '000';

return (
  parts.year +
  '-' +
  parts.month +
  '-' +
  parts.day +
  'T' +
  hh +
  ':' +
  parts.minute +
  ':' +
  parts.second +
  '.' +
  frac +
  sign +
  oh +
  ':' +
  om
);
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="parseDate" data-tool-id="parseDate" data-tool-title="parseDate" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `text` | `STRING` | ✓ | Date/time text |
| `timeZone` | `STRING` |  | IANA time zone of the returned components (default UTC) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Parses a date/time string and returns its individual components in the
 * requested IANA time zone (default UTC), plus the canonical ISO timestamp
 * and epoch millis.
 *
 * Return shape:
 *   { iso, epochMillis, year, month, day, hour, minute, second,
 *     weekday, timeZone }
 *
 * Pure ES2024 - uses Date + Intl.DateTimeFormat.formatToParts.
 */

if (text == null || text === '') throw new Error('text required');
const d = new Date(String(text));
if (isNaN(d.getTime())) throw new Error('invalid date: ' + text);

const tz = timeZone || 'UTC';
const fmt = new Intl.DateTimeFormat('en-CA', {
  timeZone: tz,
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
  hour: '2-digit',
  minute: '2-digit',
  second: '2-digit',
  hour12: false,
  weekday: 'short',
});

const parts = {};
for (const part of fmt.formatToParts(d)) parts[part.type] = part.value;

return {
  iso: d.toISOString(),
  epochMillis: d.getTime(),
  year: Number(parts.year),
  month: Number(parts.month),
  day: Number(parts.day),
  // Some engines emit '24' for midnight; normalise to '0' for sanity.
  hour: Number(parts.hour === '24' ? '0' : parts.hour),
  minute: Number(parts.minute),
  second: Number(parts.second),
  weekday: parts.weekday,
  timeZone: tz,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="formatDate" data-tool-id="formatDate" data-tool-title="formatDate" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `text` | `STRING` | ✓ | ISO date/time text |
| `pattern` | `STRING` |  | Format pattern (e.g. 'yyyy-MM-dd HH:mm:ss') |
| `timeZone` | `STRING` |  | IANA time zone (default UTC) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Formats an ISO date/time string with a token pattern in the given zone.
 *
 * Supported tokens:  yyyy MM dd HH mm ss SSS
 * Anything else in the pattern is passed through literally.
 *
 * Pure ES2024 - uses Intl.DateTimeFormat.formatToParts.
 */

if (text == null || text === '') throw new Error('text required');
const d = new Date(String(text));
if (isNaN(d.getTime())) throw new Error('invalid date: ' + text);

const tz = timeZone || 'UTC';
const pat = pattern || 'yyyy-MM-dd HH:mm:ss';

const fmt = new Intl.DateTimeFormat('en-CA', {
  timeZone: tz,
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
  hour: '2-digit',
  minute: '2-digit',
  second: '2-digit',
  hour12: false,
  fractionalSecondDigits: 3,
});

const parts = {};
for (const part of fmt.formatToParts(d)) parts[part.type] = part.value;

const map = {
  yyyy: parts.year,
  MM: parts.month,
  dd: parts.day,
  HH: parts.hour === '24' ? '00' : parts.hour,
  mm: parts.minute,
  ss: parts.second,
  SSS: parts.fractionalSecond || '000',
};
return pat.replace(/yyyy|SSS|MM|dd|HH|mm|ss/g, (t) => map[t] || t);
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="dateMath" data-tool-id="dateMath" data-tool-title="dateMath" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `text` | `STRING` | ✓ | ISO date/time text |
| `amount` | `INTEGER` | ✓ | Amount to add (negative to subtract) |
| `unit` | `STRING` | ✓ | Duration unit |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Adds (or subtracts) a duration to an ISO date.
 *
 * `unit` accepts: years / months / weeks / days / hours / minutes /
 *                  seconds / milliseconds (both singular and plural).
 * Negative `amount` performs subtraction.
 *
 * Pure ES2024 - uses Date UTC setters so DST never bites.
 */

if (text == null || text === '') throw new Error('text required');
const d = new Date(String(text));
if (isNaN(d.getTime())) throw new Error('invalid date: ' + text);

const n = Number(amount);
if (!Number.isFinite(n)) throw new Error('amount must be a finite number');

switch (String(unit || '').toLowerCase()) {
  case 'year':
  case 'years':
    d.setUTCFullYear(d.getUTCFullYear() + n);
    break;
  case 'month':
  case 'months':
    d.setUTCMonth(d.getUTCMonth() + n);
    break;
  case 'week':
  case 'weeks':
    d.setUTCDate(d.getUTCDate() + n * 7);
    break;
  case 'day':
  case 'days':
    d.setUTCDate(d.getUTCDate() + n);
    break;
  case 'hour':
  case 'hours':
    d.setUTCHours(d.getUTCHours() + n);
    break;
  case 'minute':
  case 'minutes':
    d.setUTCMinutes(d.getUTCMinutes() + n);
    break;
  case 'second':
  case 'seconds':
    d.setUTCSeconds(d.getUTCSeconds() + n);
    break;
  case 'millisecond':
  case 'milliseconds':
  case 'ms':
    d.setUTCMilliseconds(d.getUTCMilliseconds() + n);
    break;
  default:
    throw new Error('unsupported unit: ' + unit);
}
return d.toISOString();
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="dateDiff" data-tool-id="dateDiff" data-tool-title="dateDiff" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `a` | `STRING` | ✓ | Start ISO date/time |
| `b` | `STRING` | ✓ | End ISO date/time |
| `unit` | `STRING` |  | Unit of the result (default 'milliseconds') |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Computes `b - a` in the requested unit. Result is a (possibly fractional)
 * number - e.g. 5.5 days, 36.0 hours, 0.25 seconds.
 *
 * `unit` accepts: days / hours / minutes / seconds / milliseconds.
 *
 * Pure ES2024 - Date.getTime() based; not calendar-aware (use dateMath for
 * month/year-level arithmetic).
 */

if (a == null || b == null) throw new Error('a and b required');
const ta = new Date(String(a)).getTime();
const tb = new Date(String(b)).getTime();
if (isNaN(ta) || isNaN(tb)) throw new Error('invalid date');

const diff = tb - ta;
switch (String(unit || 'milliseconds').toLowerCase()) {
  case 'day':
  case 'days':
    return diff / 86_400_000;
  case 'hour':
  case 'hours':
    return diff / 3_600_000;
  case 'minute':
  case 'minutes':
    return diff / 60_000;
  case 'second':
  case 'seconds':
    return diff / 1_000;
  case 'millisecond':
  case 'milliseconds':
  case 'ms':
    return diff;
  default:
    throw new Error('unsupported unit: ' + unit);
}
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="businessDays" data-tool-id="businessDays" data-tool-title="businessDays" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

The count includes both endpoints (like NETWORKDAYS); adding days excludes the start date (like WORKDAY) and accepts negative N. Weekend days default to Saturday and Sunday. Holidays accept YYYY-MM-DD strings or objects with a date field, such as getPublicHolidays results. Range limit: 100 years. Returns: { startDate, weekendDays, holidayCount, endDate?, businessDays?, calendarDays?, weekendDaysSkipped?, holidaysSkipped?, addDays?, resultDate?, holidaysPassed? }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `startDate` | `STRING` | ✓ | Start date, YYYY-MM-DD |
| `endDate` | `STRING` |  | End date, YYYY-MM-DD, to count business days in the range |
| `addDays` | `INTEGER` |  | Number of business days to add to startDate (negative goes back) |
| `weekendDays` | `ARRAY` |  | Weekday numbers treated as weekend, 0 = Sunday to 6 = Saturday (default [0, 6]) |
| `holidays` | `ARRAY` |  | Holiday dates, e.g. ['2026-12-25'] or [{'date': '2026-12-25'}] |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const DAY_MS = 86_400_000;
const MAX_SPAN_DAYS = 36_600;

function parseDay(text, label) {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(String(text).trim());
  if (!match) throw new Error(`${label} must be YYYY-MM-DD, got '${text}'`);
  const time = Date.UTC(
    Number(match[1]),
    Number(match[2]) - 1,
    Number(match[3])
  );
  if (new Date(time).toISOString().slice(0, 10) !== match[0])
    throw new Error(`${label} is not a real date: ${text}`);
  return time;
}

function asArray(value, label) {
  if (value == null || value === '') return [];
  let list = value;
  if (typeof list === 'string') {
    try {
      list = JSON.parse(list);
    } catch {
      throw new Error(`${label} must be an array`);
    }
  }
  if (typeof list !== 'object' || list.length === undefined)
    throw new Error(`${label} must be an array`);
  return Array.from(list);
}

const isoDay = (time) => new Date(time).toISOString().slice(0, 10);

if (startDate == null || startDate === '')
  throw new Error('startDate is required');
if ((endDate == null || endDate === '') && addDays == null)
  throw new Error('provide endDate, addDays, or both');

const start = parseDay(startDate, 'startDate');
const weekend = new Set(
  asArray(weekendDays, 'weekendDays').map((day) => {
    const number = Number(day);
    if (!Number.isInteger(number) || number < 0 || number > 6)
      throw new Error('weekendDays entries must be 0 (Sunday) to 6 (Saturday)');
    return number;
  })
);
if (weekendDays == null || weekendDays === '') {
  weekend.add(0);
  weekend.add(6);
}
if (weekend.size === 7)
  throw new Error('weekendDays cannot cover the whole week');

const holidaySet = new Set(
  asArray(holidays, 'holidays').map((entry) => {
    const text =
      entry != null && typeof entry === 'object' ? entry.date : entry;
    return isoDay(parseDay(text, 'holiday'));
  })
);

const isWeekend = (time) => weekend.has(new Date(time).getUTCDay());
const isHoliday = (time) => holidaySet.has(isoDay(time));

const result = {
  startDate: isoDay(start),
  weekendDays: [...weekend].sort(),
  holidayCount: holidaySet.size,
};

if (endDate != null && endDate !== '') {
  const end = parseDay(endDate, 'endDate');
  const direction = end >= start ? 1 : -1;
  const span = Math.abs(end - start) / DAY_MS;
  if (span > MAX_SPAN_DAYS)
    throw new Error('date range is limited to 100 years');
  let business = 0;
  let weekendCount = 0;
  let holidayCount = 0;
  for (let offset = 0; offset <= span; offset++) {
    const day = start + direction * offset * DAY_MS;
    if (isWeekend(day)) weekendCount++;
    else if (isHoliday(day)) holidayCount++;
    else business++;
  }
  Object.assign(result, {
    endDate: isoDay(end),
    businessDays: direction * business,
    calendarDays: span + 1,
    weekendDaysSkipped: weekendCount,
    holidaysSkipped: holidayCount,
  });
}

if (addDays != null) {
  const steps = Number(addDays);
  if (!Number.isInteger(steps) || Math.abs(steps) > 25_000)
    throw new Error('addDays must be an integer between -25000 and 25000');
  const direction = steps >= 0 ? 1 : -1;
  let day = start;
  let remaining = Math.abs(steps);
  const skipped = [];
  while (remaining > 0) {
    day += direction * DAY_MS;
    if (isWeekend(day)) continue;
    if (isHoliday(day)) {
      skipped.push(isoDay(day));
      continue;
    }
    remaining--;
  }
  Object.assign(result, {
    addDays: steps,
    resultDate: isoDay(day),
    holidaysPassed: skipped,
  });
}

return result;
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="findMeetingTime" data-tool-id="findMeetingTime" data-tool-title="findMeetingTime" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

The date is read in the first zone; other participants may be on the previous or next local day. Each zone entry is a zone name or an object { timeZone, start, end } that overrides the default working hours. Weekends and holidays are not considered. Returns: { date, referenceTimeZone, durationMinutes, participants: [{ timeZone, workingHours }], slots: [{ startUtc, endUtc, minutes, local: { &lt;zone>: "YYYY-MM-DD HH:MM - HH:MM" } }], found }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `date` | `STRING` | ✓ | Meeting date in the first zone, YYYY-MM-DD |
| `zones` | `ARRAY` | ✓ | IANA time zones, e.g. ['Asia/Seoul', 'America/Los\_Angeles'] or objects `{ timeZone, start, end }` |
| `workStart` | `STRING` |  | Default working day start, HH:MM (default 09:00) |
| `workEnd` | `STRING` |  | Default working day end, HH:MM (default 17:00) |
| `durationMinutes` | `INTEGER` |  | Minimum slot length in minutes (default 30) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const DAY_MS = 86_400_000;
const MINUTE_MS = 60_000;

function asArray(value, label) {
  let list = value;
  if (typeof list === 'string') {
    try {
      list = JSON.parse(list);
    } catch {
      list = list
        .split(',')
        .map((item) => item.trim())
        .filter(Boolean);
    }
  }
  if (list == null || typeof list !== 'object' || list.length === undefined)
    throw new Error(`${label} must be an array`);
  return Array.from(list);
}

function parseClock(text, label) {
  const match = /^(\d{1,2}):(\d{2})$/.exec(String(text).trim());
  if (
    !match ||
    Number(match[1]) > 24 ||
    Number(match[2]) > 59 ||
    (Number(match[1]) === 24 && match[2] !== '00')
  ) {
    throw new Error(`${label} must be HH:MM, got '${text}'`);
  }
  return Number(match[1]) * 60 + Number(match[2]);
}

function formatterFor(timeZone) {
  try {
    return new Intl.DateTimeFormat('en-US', {
      timeZone,
      hourCycle: 'h23',
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
    });
  } catch {
    throw new Error(`unknown IANA time zone '${timeZone}'`);
  }
}

function wallClock(time, formatter) {
  const parts = Object.fromEntries(
    formatter
      .formatToParts(new Date(time))
      .map((part) => [part.type, part.value])
  );
  return {
    utc: Date.UTC(
      Number(parts.year),
      Number(parts.month) - 1,
      Number(parts.day),
      Number(parts.hour) % 24,
      Number(parts.minute),
      Number(parts.second)
    ),
    date: `${parts.year}-${parts.month}-${parts.day}`,
    clock: `${parts.hour === '24' ? '00' : parts.hour}:${parts.minute}`,
  };
}

function zonedToUtc(dayUtc, minutes, formatter) {
  const naive = dayUtc + minutes * MINUTE_MS;
  let guess = naive - (wallClock(naive, formatter).utc - naive);
  guess = naive - (wallClock(guess, formatter).utc - guess);
  return guess;
}

if (date == null || !/^\d{4}-\d{2}-\d{2}$/.test(String(date)))
  throw new Error('date must be YYYY-MM-DD');
const dayUtc = Date.parse(String(date) + 'T00:00:00Z');
if (
  Number.isNaN(dayUtc) ||
  new Date(dayUtc).toISOString().slice(0, 10) !== String(date)
)
  throw new Error('date is not a real date');
const defaultStart = parseClock(workStart ?? '09:00', 'workStart');
const defaultEnd = parseClock(workEnd ?? '17:00', 'workEnd');
const duration = durationMinutes == null ? 30 : Number(durationMinutes);
if (!Number.isInteger(duration) || duration < 1 || duration > 1440)
  throw new Error('durationMinutes must be 1..1440');

const participants = asArray(zones, 'zones').map((entry, index) => {
  const isObject = entry != null && typeof entry === 'object';
  const timeZone = String(isObject ? entry.timeZone : entry).trim();
  if (!timeZone) throw new Error(`zones[${index}] needs a time zone`);
  const start =
    isObject && entry.start != null
      ? parseClock(entry.start, `zones[${index}].start`)
      : defaultStart;
  const end =
    isObject && entry.end != null
      ? parseClock(entry.end, `zones[${index}].end`)
      : defaultEnd;
  if (end <= start)
    throw new Error(`working hours for ${timeZone} must end after they start`);
  return { timeZone, start, end, formatter: formatterFor(timeZone) };
});
if (participants.length < 1 || participants.length > 20)
  throw new Error('zones must list 1 to 20 time zones');

const windowsFor = (participant) =>
  [-1, 0, 1].map((shift) => ({
    from: zonedToUtc(
      dayUtc + shift * DAY_MS,
      participant.start,
      participant.formatter
    ),
    to: zonedToUtc(
      dayUtc + shift * DAY_MS,
      participant.end,
      participant.formatter
    ),
  }));

function intersect(left, right) {
  const out = [];
  for (const first of left) {
    for (const second of right) {
      const from = Math.max(first.from, second.from);
      const to = Math.min(first.to, second.to);
      if (to > from) out.push({ from, to });
    }
  }
  return out;
}

const reference = participants[0];
const referenceDay = {
  from: zonedToUtc(dayUtc, 0, reference.formatter),
  to: zonedToUtc(dayUtc + DAY_MS, 0, reference.formatter),
};
let overlap = [referenceDay];
for (const participant of participants)
  overlap = intersect(overlap, windowsFor(participant));

const slots = overlap
  .sort((left, right) => left.from - right.from)
  .filter((slot) => (slot.to - slot.from) / MINUTE_MS >= duration)
  .map((slot) => ({
    startUtc: new Date(slot.from).toISOString(),
    endUtc: new Date(slot.to).toISOString(),
    minutes: (slot.to - slot.from) / MINUTE_MS,
    local: Object.fromEntries(
      participants.map((participant) => {
        const begin = wallClock(slot.from, participant.formatter);
        const finish = wallClock(slot.to, participant.formatter);
        return [
          participant.timeZone,
          `${begin.date} ${begin.clock} - ${finish.clock}`,
        ];
      })
    ),
  }));

const clockText = (minutes) =>
  `${String(Math.floor(minutes / 60)).padStart(2, '0')}:${String(minutes % 60).padStart(2, '0')}`;
return {
  date: String(date),
  referenceTimeZone: reference.timeZone,
  durationMinutes: duration,
  participants: participants.map((participant) => ({
    timeZone: participant.timeZone,
    workingHours: `${clockText(participant.start)}-${clockText(participant.end)}`,
  })),
  slots,
  found: slots.length > 0,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="parseDuration" data-tool-id="parseDuration" data-tool-title="parseDuration" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Years and months have no fixed length: totals use 365-day years and 30-day months and are flagged approximate, unless referenceDate is given for an exact calendar calculation. Returns for a duration: { duration, negative, components: { years, months, weeks, days, hours, minutes, seconds }, totalSeconds, totalMinutes, totalHours, approximate, human }. Returns for seconds: { seconds, duration, components, human }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `value` | `STRING` | ✓ | ISO 8601 duration (e.g. 'P1DT2H30M') or a number of seconds (e.g. '3661') |
| `referenceDate` | `STRING` |  | Start date for exact year/month lengths, ISO 8601 (optional) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const UNIT_SECONDS = {
  weeks: 604_800,
  days: 86_400,
  hours: 3_600,
  minutes: 60,
  seconds: 1,
};
const APPROX_SECONDS = { years: 31_536_000, months: 2_592_000 };
const ORDER = [
  'years',
  'months',
  'weeks',
  'days',
  'hours',
  'minutes',
  'seconds',
];
const SINGULAR = {
  years: 'year',
  months: 'month',
  weeks: 'week',
  days: 'day',
  hours: 'hour',
  minutes: 'minute',
  seconds: 'second',
};

const round = (number) => Number(number.toFixed(6));

function humanize(components) {
  const words = ORDER.filter((unit) => components[unit]).map(
    (unit) =>
      `${round(components[unit])} ${components[unit] === 1 ? SINGULAR[unit] : unit}`
  );
  return words.length ? words.join(' ') : '0 seconds';
}

function parseIso(text) {
  const match =
    /^([+-])?P(?:(\d+(?:[.,]\d+)?)Y)?(?:(\d+(?:[.,]\d+)?)M)?(?:(\d+(?:[.,]\d+)?)W)?(?:(\d+(?:[.,]\d+)?)D)?(?:T(?:(\d+(?:[.,]\d+)?)H)?(?:(\d+(?:[.,]\d+)?)M)?(?:(\d+(?:[.,]\d+)?)S)?)?$/i.exec(
      text
    );
  if (!match || text.toUpperCase().endsWith('T') || /^[+-]?P$/i.test(text)) {
    throw new Error(
      `'${text}' is not an ISO 8601 duration (e.g. P1DT2H30M, PT45S, P2W)`
    );
  }
  const components = {};
  ORDER.forEach((unit, index) => {
    components[unit] =
      match[index + 2] == null ? 0 : Number(match[index + 2].replace(',', '.'));
  });
  return { negative: match[1] === '-', components };
}

function exactSeconds(components, sign, referenceText) {
  const reference = new Date(referenceText);
  if (Number.isNaN(reference.getTime()))
    throw new Error(`referenceDate is not a valid date: ${referenceText}`);
  if (
    !Number.isInteger(components.years) ||
    !Number.isInteger(components.months)
  ) {
    throw new Error(
      'years and months must be whole numbers when referenceDate is given'
    );
  }
  const monthIndex =
    reference.getUTCFullYear() * 12 +
    reference.getUTCMonth() +
    sign * (components.years * 12 + components.months);
  const year = Math.floor(monthIndex / 12);
  const month = monthIndex - year * 12;
  const lastDay = new Date(Date.UTC(year, month + 1, 0)).getUTCDate();
  const target = new Date(reference.getTime());
  target.setUTCFullYear(year, month, Math.min(reference.getUTCDate(), lastDay));
  return (target.getTime() - reference.getTime()) / 1000;
}

function toIso(totalSeconds) {
  const negative = totalSeconds < 0;
  let remaining = Math.abs(totalSeconds);
  const days = Math.floor(remaining / 86_400);
  remaining -= days * 86_400;
  const hours = Math.floor(remaining / 3_600);
  remaining -= hours * 3_600;
  const minutes = Math.floor(remaining / 60);
  remaining = round(remaining - minutes * 60);
  let time = '';
  if (hours) time += hours + 'H';
  if (minutes) time += minutes + 'M';
  if (remaining) time += remaining + 'S';
  let text =
    (negative ? '-' : '') +
    'P' +
    (days ? days + 'D' : '') +
    (time ? 'T' + time : '');
  if (text.endsWith('P')) text += 'T0S';
  return {
    iso: text,
    components: {
      years: 0,
      months: 0,
      weeks: 0,
      days,
      hours,
      minutes,
      seconds: remaining,
    },
  };
}

if (value == null || String(value).trim() === '')
  throw new Error(
    'value is required (an ISO 8601 duration or a number of seconds)'
  );
const text = String(value).trim();

if (/^[+-]?\d+(\.\d+)?$/.test(text)) {
  const total = Number(text);
  if (Math.abs(total) > 1e12) throw new Error('seconds must be at most 1e12');
  const formatted = toIso(total);
  return {
    seconds: total,
    duration: formatted.iso,
    components: formatted.components,
    human: (total < 0 ? 'minus ' : '') + humanize(formatted.components),
  };
}

const { negative, components } = parseIso(text);
const sign = negative ? -1 : 1;
let fixed = 0;
for (const unit of Object.keys(UNIT_SECONDS))
  fixed += components[unit] * UNIT_SECONDS[unit];
const hasCalendar = components.years !== 0 || components.months !== 0;
let calendar =
  components.years * APPROX_SECONDS.years +
  components.months * APPROX_SECONDS.months;
let approximate = hasCalendar;
const hasReference =
  referenceDate != null && String(referenceDate).trim() !== '';
if (hasCalendar && hasReference) {
  calendar = Math.abs(exactSeconds(components, sign, String(referenceDate)));
  approximate = false;
}
const totalSeconds = sign * round(fixed + calendar);
return {
  duration: text.toUpperCase(),
  negative,
  components,
  totalSeconds,
  totalMinutes: round(totalSeconds / 60),
  totalHours: round(totalSeconds / 3_600),
  approximate,
  human: (negative ? 'minus ' : '') + humanize(components),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="relativeTime" data-tool-id="relativeTime" data-tool-title="relativeTime" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

now defaults to the current time. Units switch at 45 seconds, 45 minutes, 22 hours, 26 days and about 11 months. Returns: { time, now, diffSeconds, direction: 'past'|'future'|'now', value, unit, text }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `time` | `STRING` | ✓ | Target time, ISO 8601 or epoch milliseconds |
| `now` | `STRING` |  | Reference time, ISO 8601 or epoch milliseconds (default: current time) |
| `locale` | `STRING` |  | BCP 47 locale for the text, e.g. 'en' or 'ko' (default 'en') |
| `numeric` | `STRING` |  | 'always' ("1 day ago") or 'auto' ("yesterday"); default 'always' |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const STEPS = [
  { unit: 'second', seconds: 1, below: 45 },
  { unit: 'minute', seconds: 60, below: 45 * 60 },
  { unit: 'hour', seconds: 3_600, below: 22 * 3_600 },
  { unit: 'day', seconds: 86_400, below: 26 * 86_400 },
  { unit: 'month', seconds: 2_629_746, below: 320 * 86_400 },
  { unit: 'year', seconds: 31_556_952, below: Infinity },
];

function parseTime(input, label) {
  const text = String(input).trim();
  const date = /^-?\d{9,}$/.test(text)
    ? new Date(Number(text))
    : new Date(text);
  if (Number.isNaN(date.getTime()))
    throw new Error(
      `${label} is not a valid ISO 8601 date-time or epoch milliseconds: ${input}`
    );
  return date;
}

if (time == null || String(time).trim() === '')
  throw new Error('time is required');
const target = parseTime(time, 'time');
const reference =
  now == null || String(now).trim() === '' ? new Date() : parseTime(now, 'now');
const numericMode =
  numeric == null || numeric === '' ? 'always' : String(numeric);
if (numericMode !== 'always' && numericMode !== 'auto')
  throw new Error("numeric must be 'always' or 'auto'");

let formatter;
try {
  formatter = new Intl.RelativeTimeFormat(
    locale == null || locale === '' ? 'en' : String(locale),
    { numeric: numericMode }
  );
} catch {
  throw new Error(`unsupported locale: ${locale}`);
}

const diffSeconds = Math.round((target.getTime() - reference.getTime()) / 1000);
const magnitude = Math.abs(diffSeconds);
const step = STEPS.find((candidate) => magnitude < candidate.below);
const amount =
  Math.round(magnitude / step.seconds) * Math.sign(diffSeconds || 1);

return {
  time: target.toISOString(),
  now: reference.toISOString(),
  diffSeconds,
  direction: diffSeconds < 0 ? 'past' : diffSeconds > 0 ? 'future' : 'now',
  value: amount,
  unit: step.unit,
  text: formatter.format(amount, step.unit),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="cronNext" data-tool-id="cronNext" data-tool-title="cronNext" markdown>
<div class="tcg-name"><span class="tcg-name__text">cronNext</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-timer-cog-outline:</div>
<div class="tcg-type">datetime · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Computes the next occurrences (`count`, default 1) of a standard 5-field cron expression (minute hour day month weekday). Supports * , - / and ? (treated as *). Looks up to one year ahead and returns an array of ISO timestamps in UTC.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `expression` · `from` · `count`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `expression` | `STRING` | ✓ | Cron expression (5 fields, numbers only; weekday 0 = Sunday to 6 = Saturday). When both day fields are restricted, a date has to match both, unlike classic cron, where either is enough |
| `from` | `STRING` |  | Starting ISO datetime (default: now) |
| `count` | `INTEGER` |  | Number of next occurrences to return (default 1, max 100). Fewer come back when fewer fall within the year, and none at all is an error |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Computes the next N occurrences matching a 5-field cron expression.
 *
 * Field layout:  minute  hour  day-of-month  month  day-of-week
 * Supports `*`, `?`, comma lists (`1,3,5`), ranges (`1-5`) and step
 * suffixes (`* / 15`, `1-23/2`).
 *
 * All times are computed in UTC and returned as ISO timestamps.
 *
 * Pure ES2024 - Date + Set, no external scheduler library.
 */

if (expression == null || expression === '')
  throw new Error('expression required');
const fields = String(expression).trim().split(/\s+/);
if (fields.length !== 5)
  throw new Error('expected 5 cron fields, got ' + fields.length);

const ranges = [
  [0, 59],
  [0, 23],
  [1, 31],
  [1, 12],
  [0, 6],
];

function parseField(spec, [min, max]) {
  // '*' / '?' → full range
  if (spec === '*' || spec === '?') {
    const out = new Set();
    for (let i = min; i <= max; i++) out.add(i);
    return out;
  }
  const out = new Set();
  for (const part of spec.split(',')) {
    const stepIdx = part.indexOf('/');
    const step = stepIdx >= 0 ? parseInt(part.slice(stepIdx + 1), 10) : 1;
    const range = stepIdx >= 0 ? part.slice(0, stepIdx) : part;
    let from, to;
    if (range === '*') {
      from = min;
      to = max;
    } else if (range.includes('-')) {
      const [aa, bb] = range.split('-').map((s) => parseInt(s, 10));
      from = aa;
      to = bb;
    } else {
      const v = parseInt(range, 10);
      from = v;
      to = v;
    }
    for (let i = from; i <= to; i += step) out.add(i);
  }
  return out;
}

const sets = fields.map((f, i) => parseField(f, ranges[i]));

const start = from && from !== '' ? new Date(String(from)) : new Date();
if (isNaN(start.getTime())) throw new Error('invalid from: ' + from);
const want = count == null ? 1 : Number(count);
if (!Number.isInteger(want) || want < 1 || want > 100)
  throw new Error('count must be 1..100');

const MINUTE = 60_000;
const HOUR = 60 * MINUTE;
const DAY = 24 * HOUR;
const inRange = (values, [min, max]) =>
  [...values].filter((v) => v >= min && v <= max).sort((x, y) => x - y);
const minutes = inRange(sets[0], ranges[0]);
const hours = inRange(sets[1], ranges[1]);

const first = Math.floor(start.getTime() / MINUTE) * MINUTE + MINUTE;
const end = first + 366 * DAY; // look up to one year forward
const results = [];
// Walk day by day and expand hours and minutes only on matching days.
for (
  let day = Math.floor(first / DAY) * DAY;
  day < end && results.length < want;
  day += DAY
) {
  const date = new Date(day);
  if (!sets[3].has(date.getUTCMonth() + 1)) continue;
  if (!sets[2].has(date.getUTCDate())) continue;
  if (!sets[4].has(date.getUTCDay())) continue;
  for (const hour of hours) {
    if (results.length >= want) break;
    if (day + hour * HOUR + 59 * MINUTE < first) continue;
    for (const minute of minutes) {
      if (results.length >= want) break;
      const at = day + hour * HOUR + minute * MINUTE;
      if (at >= first && at < end) results.push(new Date(at).toISOString());
    }
  }
}
if (results.length === 0)
  throw new Error('no occurrence found within one year');
return results;
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="describeCron" data-tool-id="describeCron" data-tool-title="describeCron" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Supports \*, ?, lists, ranges, steps, month and weekday names (JAN, MON), 7 as Sunday, and the macros @yearly, @monthly, @weekly, @daily, @hourly. Seconds fields, L, W and # are not supported. Returns: { expression, normalized, description, fields: { minute, hour, dayOfMonth, month, dayOfWeek } }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `expression` | `STRING` | ✓ | Cron expression, e.g. '\*/15 9-17 \* \* MON-FRI' or '@daily' |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const MACROS = {
  '@yearly': '0 0 1 1 *',
  '@annually': '0 0 1 1 *',
  '@monthly': '0 0 1 * *',
  '@weekly': '0 0 * * 0',
  '@daily': '0 0 * * *',
  '@midnight': '0 0 * * *',
  '@hourly': '0 * * * *',
};
const MONTH_NAMES = [
  'January',
  'February',
  'March',
  'April',
  'May',
  'June',
  'July',
  'August',
  'September',
  'October',
  'November',
  'December',
];
const DAY_NAMES = [
  'Sunday',
  'Monday',
  'Tuesday',
  'Wednesday',
  'Thursday',
  'Friday',
  'Saturday',
];
const FIELDS = [
  { key: 'minute', min: 0, max: 59 },
  { key: 'hour', min: 0, max: 23 },
  { key: 'dayOfMonth', min: 1, max: 31 },
  {
    key: 'month',
    min: 1,
    max: 12,
    aliases: MONTH_NAMES.map((name) => name.slice(0, 3).toUpperCase()),
    aliasBase: 1,
  },
  {
    key: 'dayOfWeek',
    min: 0,
    max: 7,
    aliases: DAY_NAMES.map((name) => name.slice(0, 3).toUpperCase()),
    aliasBase: 0,
  },
];

if (expression == null || String(expression).trim() === '')
  throw new Error('expression is required');
const source = String(expression).trim();
const expanded = MACROS[source.toLowerCase()] ?? source;
const parts = expanded.split(/\s+/);
if (parts.length !== 5)
  throw new Error(
    'expected 5 cron fields (minute hour day-of-month month day-of-week), got ' +
      parts.length
  );

function toNumber(token, field) {
  const upper = token.toUpperCase();
  if (field.aliases && field.aliases.includes(upper))
    return field.aliases.indexOf(upper) + field.aliasBase;
  if (!/^\d+$/.test(token))
    throw new Error(`invalid ${field.key} value '${token}'`);
  const number = parseInt(token, 10);
  if (number < field.min || number > field.max) {
    throw new Error(
      `${field.key} value ${number} is outside ${field.min}-${field.max}`
    );
  }
  return field.key === 'dayOfWeek' && number === 7 ? 0 : number;
}

function parseField(text, field) {
  if (text === '*' || text === '?') return { any: true };
  const items = text.split(',').map((item) => {
    const [rangeText, stepText] = item.split('/');
    if (item.split('/').length > 2)
      throw new Error(`invalid ${field.key} field '${text}'`);
    const step = stepText == null ? 1 : parseInt(stepText, 10);
    if (stepText != null && (!/^\d+$/.test(stepText) || step < 1))
      throw new Error(`invalid step in '${item}'`);
    if (rangeText === '*' || rangeText === '?') {
      return {
        kind: 'step',
        from: field.min,
        to: field.key === 'dayOfWeek' ? 6 : field.max,
        step,
        wildcard: true,
      };
    }
    const bounds = rangeText.split('-');
    if (bounds.length > 2) throw new Error(`invalid range '${rangeText}'`);
    const from = toNumber(bounds[0], field);
    if (bounds.length === 1) {
      return stepText == null
        ? { kind: 'value', value: from }
        : {
            kind: 'step',
            from,
            to: field.key === 'dayOfWeek' ? 6 : field.max,
            step,
            wildcard: false,
          };
    }
    let to = toNumber(bounds[1], field);
    if (field.key === 'dayOfWeek' && to === 0 && bounds[1] !== '0')
      to = from > 0 ? 7 : bounds[0] === '0' ? 6 : 0;
    if (to < from) throw new Error(`range '${rangeText}' runs backwards`);
    return step === 1
      ? { kind: 'range', from, to }
      : { kind: 'step', from, to, step, wildcard: false };
  });
  return { any: false, items };
}

const parsed = {};
FIELDS.forEach((field, index) => {
  parsed[field.key] = parseField(parts[index], field);
});

const pad = (number) => String(number).padStart(2, '0');
const ordinal = (number) => {
  const tens = number % 100;
  if (tens >= 11 && tens <= 13) return number + 'th';
  return number + (['th', 'st', 'nd', 'rd'][number % 10] ?? 'th');
};
const joinWords = (words) =>
  words.length <= 1
    ? words.join('')
    : words.slice(0, -1).join(', ') + ' and ' + words[words.length - 1];

function describeItems(field, unit, format) {
  return joinWords(
    field.items.map((item) => {
      if (item.kind === 'value') return format(item.value);
      if (item.kind === 'range')
        return `${format(item.from)} through ${format(item.to)}`;
      const every = `every ${item.step === 1 ? '' : ordinal(item.step) + ' '}${unit}`;
      return item.wildcard
        ? every
        : `${every} from ${format(item.from)} through ${format(item.to)}`;
    })
  );
}

const plural = (step, unit) =>
  step === 1 ? `every ${unit}` : `every ${step} ${unit}s`;
const isSingleRange = (field) =>
  field.items.length === 1 && field.items[0].kind === 'range';
const singleValues = (field) =>
  !field.any && field.items.every((item) => item.kind === 'value');
const isEveryStep = (field) =>
  !field.any &&
  field.items.length === 1 &&
  field.items[0].kind === 'step' &&
  field.items[0].wildcard;

function describeTime() {
  const { minute, hour } = parsed;
  if (singleValues(minute) && singleValues(hour)) {
    const times = [];
    hour.items.forEach((hourItem) =>
      minute.items.forEach((minuteItem) => {
        times.push(`${pad(hourItem.value)}:${pad(minuteItem.value)}`);
      })
    );
    if (times.length <= 6) return 'At ' + joinWords(times);
  }
  let minutePart;
  if (minute.any) minutePart = 'Every minute';
  else if (isEveryStep(minute))
    minutePart = 'E' + plural(minute.items[0].step, 'minute').slice(1);
  else minutePart = 'At minute ' + describeItems(minute, 'minute', String);
  if (hour.any)
    return minute.any || isEveryStep(minute)
      ? minutePart
      : minutePart + ' past every hour';
  if (isEveryStep(hour))
    return `${minutePart}, ${plural(hour.items[0].step, 'hour')}`;
  if (hour.items.length === 1 && hour.items[0].kind === 'range') {
    return `${minutePart}, between ${pad(hour.items[0].from)}:00 and ${pad(hour.items[0].to)}:59`;
  }
  return `${minutePart}, during hour ${describeItems(hour, 'hour', (number) => pad(number) + ':00')}`;
}

const segments = [describeTime()];
if (!parsed.dayOfMonth.any) {
  segments.push(
    isEveryStep(parsed.dayOfMonth)
      ? plural(parsed.dayOfMonth.items[0].step, 'day')
      : 'on day ' +
          describeItems(parsed.dayOfMonth, 'day', String) +
          ' of the month'
  );
}
if (!parsed.dayOfWeek.any) {
  const days = describeItems(
    parsed.dayOfWeek,
    'day of the week',
    (number) => DAY_NAMES[number % 7]
  );
  segments.push(isSingleRange(parsed.dayOfWeek) ? days : 'only on ' + days);
}
if (!parsed.month.any) {
  segments.push(
    isEveryStep(parsed.month)
      ? plural(parsed.month.items[0].step, 'month')
      : (isSingleRange(parsed.month) ? '' : 'only in ') +
          describeItems(
            parsed.month,
            'month',
            (number) => MONTH_NAMES[number - 1]
          )
  );
}

return {
  expression: source,
  normalized: expanded,
  description: segments.join(', '),
  fields: Object.fromEntries(
    FIELDS.map((field, index) => [field.key, parts[index]])
  ),
};
```

</details>

</div>
</div>

</div>

## Composition patterns { #composition-patterns }

These tools work entirely in memory, so the agent can chain them freely:

- **Measure, chunk, preview** - `textStats(text)` to size a document, then `chunkText(text, size, overlap, mode='sentences')` to see how a chunk size and overlap would cut it. Sizes here are characters, while the **Chunk Size** setting in Vector Database counts tokens, so run `countTokens` on a chunk before you carry a number over.
- **API payload triage** - `queryJson(json, path)` pulls the slice you need, `aggregateRows(rows, groupBy, aggregations)` summarizes it, then `convertDataFormat(input, from='json', to='csv')` for a spreadsheet or `renderTable` on [Visualization & Cards](visualization.md#renderTable) to show it.
- **Text to CSV** - `regexExtract(text, pattern, flags='g')` → `sortLines(text)` → `formatCsv(rows)` turns raw log lines into CSV.
- **Release gate** - `semverCompare(action='satisfies', version, range)` against a dependency range, then `diffJson(left, right)` on two config files.
- **Scheduling** - `findMeetingTime(date, zones, durationMinutes)` proposes slots, `businessDays(startDate, endDate, holidays)` checks the deadline, and `addToCalendar` on [Visualization & Cards](visualization.md#addToCalendar) turns the pick into a calendar button.
- **Loan comparison** - `calculateLoan(principal, annualRatePercent, months, includeSchedule=true)` for two offers, then `renderChart` to plot both balance schedules.

## Keys & secrets

**None.** All 53 run at the sandbox baseline.

→ [Tool Studio: Built-in JavaScript Helpers](../tool-studio/index.md#built-in-javascript-helpers) - the parser and text helpers these tools wrap.

videos: ep2
description: Tutorial 8 - five default-tool recipes composed inside a single JS action, published as new MCP-exposed custom tools.

# Tutorial 8 - Default Tool Recipes

**Time** 20 min (5 recipes ~ 4 min each) · **Difficulty** ★★★ · **Surfaces** Tool Studio + Agentic Chat

!!! abstract "Goal"
    Compose default-tool helpers inside one JS action - five new custom tools you author and publish in Tool Studio, each one going live on the built-in MCP server the moment Local Pass succeeds. Same flow each time: copy a default tool, swap the action, run Local Pass, hit **Test & Publish**.

This tutorial differs from [Tutorial 7](7-weather-to-slack.md) in *where* the chaining happens. Tutorial 7 chains two pre-existing tools at the **agent loop** layer - the model decides "call A, then call B". Tutorial 8 chains the same kind of helpers *inside one JS action*, producing a single new tool the agent then calls once. Both shapes are useful: pick the agent-loop pattern when each step's output should be a separate user-visible turn, and pick the in-action pattern when the steps are an implementation detail.

The pattern (every recipe follows it):

1. Open the closest default tool in Tool Studio.
2. **Copy And New Tool** - gives you the same parameter shape in a new, unsaved tool named `<tool>_COPY`. **Save Draft** keeps it under **DRAFTS** until it passes its test.
3. Rename it, adjust the parameters, and rewrite the JS action to chain the helpers you need.
4. Open **Sandbox & Capabilities** and grant what the action needs (see the box below) - a copy starts fully locked down.
5. Adjust the test value so Local Pass exercises the new logic. **Test Run** shows the result in the Debug Console without publishing.
6. **Test & Publish**. The new tool joins the built-in MCP server the same moment Local Pass succeeds - Agentic Chat sees it on the next turn.

!!! warning "Two things that will bite you on the first run"
    **Parameters are globals, not a `params` object.** Each declared parameter is bound into the action as a top-level variable named after it - `symbol`, not `params.symbol`. Writing `params.x` fails with `ReferenceError: params is not defined`. Static variables work the same way. Where a recipe needs a default, alias the global into a new name (`const sym = symbol || 'BTC';`) - you cannot redeclare a name that is already bound.

    **A copied tool starts with everything switched off.** **Network mode (fetch)** defaults to `blocked` and **Filesystem mode (safety.fs)** to `off`, so `fetch` and `safety.fs` are not even defined in the action - the first run dies with `ReferenceError: fetch is not defined`. Open **Sandbox & Capabilities** and pick the mode each recipe lists before you test.

The cross-platform property carries through - all five recipes use only JVM-backed helpers (`fetch`, `safety.fs.*`), so the same JS runs identically on macOS, Windows, and Linux. See [Tool Studio: Cross-platform by design](../features/tool-studio/index.md#cross-platform-by-design).

---

## Recipe 1 - Hacker News digest (`hnDailyDigest`)

**Default tools used:** [`searchHackerNews`](../features/default-tools/developer.md#searchHackerNews) ・ [`openaiResponseGenerator`](../features/default-tools/agent.md#openaiResponseGenerator)

**What we're building** - a tool that takes a `query` ("AI", "TypeScript", "Rust", ...), pulls the newest matching Hacker News stories, and asks the OpenAI Responses API to summarize the chatter in five bullet points. The most universally useful "morning brief" recipe.

**Sandbox** - set **Network mode (fetch)** to `strict`.

**Static variable required** - `openaiApiKey = ${OPENAI_API_KEY}`.

**Parameters** - `query` (string, required), `hits` (integer, optional, default 10), `model` (string, optional, default `gpt-4o-mini`).

**JS action:**

```javascript
// `query`, `hits` and `model` arrive as globals named after the parameters
const hitCount = hits || 10;
const modelName = model || 'gpt-4o-mini';

// 1. fetch the newest matching stories from Algolia HN Search (anonymous)
const url = `https://hn.algolia.com/api/v1/search_by_date?` +
            `query=${encodeURIComponent(query)}&tags=story&hitsPerPage=${hitCount}`;
const hn = await (await fetch(url)).json();
const stories = (hn.hits || []).map(h => ({
  title: h.title,
  url: h.url || `https://news.ycombinator.com/item?id=${h.objectID}`,
  points: h.points,
  comments: h.num_comments,
}));

// 2. ask the model for a 5-bullet digest
const prompt = `Summarize these Hacker News stories in 5 short bullets ` +
               `for a developer audience. Lead with what changed; mention ` +
               `concrete numbers and breaking news.\n\n` +
               stories.map((s, i) => `${i+1}. ${s.title} (${s.points} pts, ${s.comments} comments) - ${s.url}`).join('\n');
const aiResp = await fetch('https://api.openai.com/v1/responses', {
  method: 'POST',
  headers: {
    'Authorization': `Bearer ${openaiApiKey}`,
    'Content-Type': 'application/json',
  },
  body: JSON.stringify({ model: modelName, input: prompt }),
});
const ai = await aiResp.json();
const summary = ai.output_text || ai.output?.[0]?.content?.[0]?.text || '';

return { query, count: stories.length, summary, stories };
```

**Test value** - `query`: `Anthropic`.

**Chat prompt** - *"Give me today's HN digest on AI agents."*

---

## Recipe 2 - GitHub release radar → Slack (`releaseRadar`)

**Default tools used:** [`getGithubLatestRelease`](../features/default-tools/developer.md#getGithubLatestRelease) ・ [`openaiResponseGenerator`](../features/default-tools/agent.md#openaiResponseGenerator) ・ [`sendSlackMessage`](../features/default-tools/agent.md#sendSlackMessage)

**What we're building** - takes `owner` and `repo`, fetches the latest non-draft release, asks the LLM for a three-sentence "what users will feel" digest, and posts it to a Slack channel. The single most common "ship-it" agent pattern in dev teams.

**Sandbox** - set **Network mode (fetch)** to `strict`.

**Static variables required** - `openaiApiKey = ${OPENAI_API_KEY}` ・ `slackWebhookUrl = ${SLACK_WEBHOOK_URL}`.

**Parameters** - `owner` (string, required), `repo` (string, required), `model` (string, optional, default `gpt-4o-mini`).

**JS action:**

```javascript
// `owner`, `repo` and `model` arrive as globals named after the parameters
const modelName = model || 'gpt-4o-mini';

// 1. latest release
const ghResp = await fetch(
  `https://api.github.com/repos/${owner}/${repo}/releases/latest`,
  { headers: { 'Accept': 'application/vnd.github+json' } }
);
if (!ghResp.ok) return { ok: false, status: ghResp.status, message: ghResp.statusText };
const release = await ghResp.json();

// 2. AI digest
const prompt = `Summarize these release notes in three sentences for a ` +
               `Slack channel. Lead with what users will feel; mention ` +
               `breaking changes if any.\n\n${release.body || '(empty body)'}`;
const aiResp = await fetch('https://api.openai.com/v1/responses', {
  method: 'POST',
  headers: { 'Authorization': `Bearer ${openaiApiKey}`, 'Content-Type': 'application/json' },
  body: JSON.stringify({ model: modelName, input: prompt }),
});
const ai = await aiResp.json();
const summary = ai.output_text || ai.output?.[0]?.content?.[0]?.text || '';

// 3. Slack post
const slackBody = `*${owner}/${repo} ${release.tag_name}* released\n` +
                  `${summary}\n<${release.html_url}|Full notes ↗>`;
await fetch(slackWebhookUrl, {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ text: slackBody }),
});

return { tag: release.tag_name, publishedAt: release.published_at, url: release.html_url, summary };
```

**Test value** - `owner`: `spring-projects`, `repo`: `spring-ai`.

**Chat prompt** - *"Post the latest spring-projects/spring-ai release to #releases."*

---

## Recipe 3 - City weather → Calendar event (`cityForecastEvent`)

**Default tools used:** [`geocodeAddress`](../features/default-tools/web-research.md#geocodeAddress) ・ [`getOpenMeteoForecast`](../features/default-tools/web-research.md#getOpenMeteoForecast) ・ [`addToCalendar`](../features/default-tools/visualization.md#addToCalendar)

**What we're building** - given a city name, forward-geocode it through Nominatim, fetch the hourly forecast for the next three days from Open-Meteo, and if one of the afternoons looks dry (at most a 20% chance of rain), emit an **Add to calendar** action card (the same `saip-action-return-direct` block the `addToCalendar` tool produces) pre-filled with a "Beach trip" event. The user reviews the card and picks a destination (Google/Outlook/Yahoo Calendar or an `.ics` file). No keys needed - the geo, weather, and calendar pieces are all free.

**Sandbox** - set **Network mode (fetch)** to `strict`.

**Parameters** - `city` (string, required), `eventTitle` (string, optional, default `Outdoor plan`), `timeZone` (string, optional, default `UTC`).

**JS action:**

````javascript
// `city`, `eventTitle` and `timeZone` arrive as globals named after the parameters
const title = eventTitle || 'Outdoor plan';
const tz = timeZone || 'UTC';

// 1. geocode
const geoResp = await fetch(
  `https://nominatim.openstreetmap.org/search?q=${encodeURIComponent(city)}&format=json&limit=1`,
  { headers: { 'User-Agent': 'spring-ai-playground/cityForecastEvent' } }
);
const geo = await geoResp.json();
if (!geo.length) return { ok: false, reason: 'no geocode for ' + city };
const { lat, lon, display_name } = geo[0];

// 2. forecast (3 days, hourly precipitation probability)
const fcResp = await fetch(
  `https://api.open-meteo.com/v1/forecast?latitude=${lat}&longitude=${lon}` +
  `&hourly=precipitation_probability,temperature_2m&forecast_days=3&timezone=${encodeURIComponent(tz)}`
);
const fc = await fcResp.json();

// 3. find first 'sunny afternoon': pp < 20 and 13:00 <= hour < 18:00 within the next 3 days
const times = fc.hourly?.time || [];
const pp = fc.hourly?.precipitation_probability || [];
let pick = null;
for (let i = 0; i < times.length; i++) {
  const hr = new Date(times[i]).getHours();
  if (hr >= 13 && hr < 18 && pp[i] <= 20) { pick = { iso: times[i], pp: pp[i] }; break; }
}
if (!pick) return { city: display_name, ok: false, reason: 'no sunny afternoon in next 3 days' };

// 4. emit an "Add to calendar" action card for that slot (same shape as the addToCalendar tool)
const start = new Date(pick.iso).toISOString();
const end = new Date(new Date(pick.iso).getTime() + 2 * 60 * 60 * 1000).toISOString();
const action = {
  type: 'calendar',
  title: title + ' - ' + display_name.split(',')[0],
  start: start,
  end: end,
  location: display_name,
  description: 'Forecast says ' + pick.pp + '% chance of rain at ' + pick.iso
};

return 'Found a sunny afternoon - review it and click Add to calendar.\n\n```saip-action-return-direct\n' + JSON.stringify(action) + '\n```';
````

**Test value** - `city`: `Seoul`, `timeZone`: `Asia/Seoul`.

**Chat prompt** - *"Find me a sunny afternoon in Jeju this week and add a beach trip to my calendar."*

---

## Recipe 4 - Korea crypto kimchi-premium (`kimchiPremium`)

**Default tools used:** [`getUpbitTicker` · `getBithumbTicker`](../features/default-tools/korea.md) ・ [`evalExpression`](../features/default-tools/data-math-time.md#evalExpression)

**What we're building** - fetches the live BTC price from Upbit and Bithumb (both anonymous), computes the spread between the two Korean exchanges (the true "kimchi premium" compares Korean with global prices, which this recipe does not do), and returns a JSON snapshot. Pure-Korea recipe - no English-speaking equivalent. No keys needed.

**Sandbox** - set **Network mode (fetch)** to `strict`.

**Parameters** - `symbol` (string, optional, default `BTC`).

**JS action:**

```javascript
// `symbol` arrives as a global named after the parameter
const sym = symbol || 'BTC';

// 1. Upbit ticker (KRW-XXX)
const upResp = await fetch(`https://api.upbit.com/v1/ticker?markets=KRW-${sym}`);
const upArr = await upResp.json();
if (!upArr.length) return { ok: false, reason: 'upbit market not found' };
const upPrice = upArr[0].trade_price;

// 2. Bithumb ticker (symbol_KRW)
const bhResp = await fetch(`https://api.bithumb.com/public/ticker/${sym}_KRW`);
const bh = await bhResp.json();
if (bh.status !== '0000') return { ok: false, reason: 'bithumb error ' + bh.status };
const bhPrice = Number(bh.data.closing_price);

// 3. spread (%)
const spreadPct = ((upPrice - bhPrice) / bhPrice) * 100;

return {
  symbol: sym,
  upbitKrw: upPrice,
  bithumbKrw: bhPrice,
  spreadKrw: upPrice - bhPrice,
  spreadPct: Math.round(spreadPct * 100) / 100,
  timestamp: new Date().toISOString(),
};
```

**Test value** - `symbol`: `BTC`.

**Chat prompt** - *"업비트와 빗썸의 비트코인 가격 차이 지금 얼마야?"*

---

## Recipe 5 - Filesystem pipeline (`summariseRecentLogs`)

**Default tools used:** [`listDir`, `grepFile`, `sliceFile`, `writeTextFile`](../features/default-tools/files.md)

**What we're building** - finds the most recent `*.log` file under a directory, greps a regex (default `ERROR`), takes the last 50 of the first 200 matching lines, and writes them to a summary file. Useful for chunked log directories where the agent should produce a "recent errors" digest without inhaling the whole tree.

**Sandbox** - open **Sandbox & Capabilities**, switch **Filesystem mode (safety.fs)** to `read+write` (L4), and set the **Base path** the tool may reach.

**Parameters** - `dir` (string, required), `pattern` (string, optional, default `ERROR`), `outPath` (string, optional, default `${dir}/errors-summary.txt`).

**JS action:**

```javascript
// `dir`, `pattern` and `outPath` arrive as globals named after the parameters
const regex = pattern || 'ERROR';
const out = outPath || dir + '/errors-summary.txt';

// 1. find the latest *.log under dir
const entries = safety.fs.list(dir);
const logs = entries.filter(n => n.endsWith('.log'));
if (logs.length === 0) return { ok: false, reason: 'no .log files under ' + dir };
const withMtime = logs.map(n => ({ n, mtime: safety.fs.stat(dir + '/' + n).mtime }));
withMtime.sort((a, b) => b.mtime - a.mtime);
const latest = dir + '/' + withMtime[0].n;

// 2. grep the pattern, last 50 hits
const hits = safety.fs.grep(regex, latest, { caseInsensitive: true, numbered: true, limit: 200 });
const tail = hits.slice(-50);

// 3. write the summary
safety.fs.writeText(out, tail.join('\n'));
return { ok: true, source: latest, matches: hits.length, written: out };
```

**Test value** - `dir`: `/tmp/logs` (with the tool's **Base path** also set to `/tmp/logs`), `pattern`: `ERROR`.

**Chat prompt** - *"Summarize the recent errors in /tmp/logs."*

---

## What to validate

For each recipe:

- The gray **Local Pass** chip turns green as soon as the test succeeds - the tool appears under `LOCAL PASS` in the sidebar and the MCP server's Tools tab updates without restart.
- The Agentic Chat tool picker lists the new tool on the next turn - no reconnect needed.
- The action invocation appears as a single MCP tool call in the chat trace, not several - that's the whole point of in-action composition.
- Risk badge matches your sandbox edits. Every recipe that calls `fetch` needs a network mode, so Recipes 1-4 land at **L3** (`strict` = any host behind the SSRF guard; `allowlist` is also L3, `open` is L4). Recipe 5 writes files, so `read+write` puts it at **L4**.
- Above `L0` the **Human-in-the-loop** mode flips itself to `Required - ask every run`, so the chat prompt for these recipes will pop an approval dialog before the tool runs. Switch it to `Disabled - no prompt` if you want the chain to run unattended.

## Where to go from here

- **Two-layer composition** - reuse the action of a tool you just made inside a new one (one tool's JS cannot call another tool). Example: a `multiRepoDigest` that loops over `[{ owner, repo }, ...]`, runs the `releaseRadar` steps per row, and rolls the summaries into a single Slack post.
- **Move from JS chain to model chain** - re-implement Recipe 3 as a Tutorial-7-style agent loop. Use `geocodeAddress` and `getOpenMeteoForecast` directly from the preset and let the model decide. Compare the trace: one MCP tool call vs two.
- **Stress the cross-platform property** - all five recipes use only JVM-backed helpers (`fetch`, `safety.fs.*`). The same JS works on macOS, Windows, and Linux. See [Tool Studio: Cross-platform by design](../features/tool-studio/index.md#cross-platform-by-design).


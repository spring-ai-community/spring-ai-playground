videos: ep1 ep2
title: Visualization & Cards
description: Default Tools - Visualization & Cards reference. 22 free L0 tools that return a saip-action block the chat renders as an interactive card - charts, maps, diagrams, tables, diffs, images, QR codes, and Send email and Add to calendar buttons.

# Default Tools - Visualization & Cards

The 22 tools on this page turn data into an **interactive card** in the chat instead of plain text: charts, maps, tables, diagrams, images and QR codes, plus **Send email** and **Add to calendar** buttons. Each one returns a fenced ` ```saip-action ` block (` ```saip-action-return-direct ` for the email and calendar buttons); the chat detects it and renders the card inline in the assistant's message. In Tool Studio they carry the `VISUALIZATION` category, except `sendEmail` and `addToCalendar`, which carry `PRODUCTIVITY`.

Outside the chat (an external MCP client, the MCP Inspector) the same tools return the block as text, so a client that does not render cards still gets the data.

## Risk and approval { #risk-and-approval }

All 22 rank **L0**, the sandbox baseline. The model only describes *what to draw*; rendering happens in the browser. The email and calendar tools send nothing on their own: `sendEmail` opens your own mail client with a drafted message and `addToCalendar` offers Google, Outlook, Yahoo or an `.ics` file, and in both cases you are the one who sends or saves.

Image cards accept image URLs and `data:` URLs up to 2 MB. SVG content is checked for scripts and event handlers on the server and again in the browser, and every image is shown through `<img>` only.

!!! tip "How the model uses these"
    The pattern is **gather with a data tool → render with a card tool**: the model fetches crypto candles with [`getUpbitCandles`](korea.md#getUpbitCandles), then calls `renderCandlestick` to draw them. The card appears automatically; the model should say it is shown below rather than paste a code block. When a tool such as `generateQrCode` has already shown an image card, the model is told the image is on screen, so it does not try to show it again.

![A row of rendered visualization cards in chat - stat tiles, a bar chart, and a data table](../../assets/images/chat/visualization-gallery.png){ width="680" }

Chart cards and every map except `showLocation` carry **PNG** (download the card as an image) and **Copy** (copy the image to the clipboard) buttons. The `showLocation` card embeds a Google Map and has neither.

## Charts { #charts }

ECharts-backed cards rendered from the JSON data the model passes.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="renderChart" data-tool-id="renderChart" data-tool-title="renderChart" markdown>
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
<div class="tcg-cta">Click for full reference · params · card behavior</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Renders a chart directly in the chat from data you provide: bar, line, area, pie, radar, scatter, or gauge. `labels` is a JSON array of category names (x-axis categories, pie slice names, or radar axes). `series` is EITHER a JSON array of numbers (single series) OR a JSON array of `{"name":..., "data":[...]}` objects (multiple series). Per type: bar/line/area use labels + numeric series; pie uses labels + one numeric series; radar uses labels as axes + one or more `{name,data}` series; scatter uses series of `[x,y]` number pairs (labels optional); gauge shows ONE number (pass series as `[value]`, optional `max`). `sort` reorders a single-series bar or pie chart by value - use `asc` for categories with no inherent order (countries, products) and omit it for time or ordinal categories (years, months, stages). The card has PNG + Copy export buttons.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `chartType` | `STRING` | ✓ | One of bar, line, area, pie, radar, scatter, gauge. |
| `labels` | `STRING` |  | JSON array of category names (x-axis, pie slices, or radar axes). |
| `series` | `STRING` | ✓ | JSON array of numbers, or of `{name, data}` objects. |
| `title` | `STRING` |  | Optional chart title. |
| `max` | `STRING` |  | Gauge maximum (gauge type only). |
| `seriesName` | `STRING` |  | Optional name for a single series (legend/tooltip label). |
| `sort` | `STRING` |  | Category order for a single-series bar or pie chart: `asc` or `desc`. Omit for time or ordinal categories. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

![A renderChart bar card comparing crypto prices, with Copy and PNG export buttons in the header](../../assets/images/chat/visualization-chart-bar.png){ width="620" }

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="renderCandlestick" data-tool-id="renderCandlestick" data-tool-title="renderCandlestick" markdown>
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
<div class="tcg-cta">Click for full reference · params · card behavior</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Renders an OHLC candlestick chart in the chat. `data` is a JSON array of `{t (label or date), o, h, l, c, v?}` objects (open/high/low/close, optional volume). Set `volume` to `true` to overlay trading volume. Pairs with crypto or stock candle tools. The card has PNG + Copy export buttons.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `data` | `STRING` | ✓ | JSON array of `{t, o, h, l, c, v?}` candles (`t` may also be `date` or `time`). |
| `title` | `STRING` |  | Optional chart title. |
| `volume` | `STRING` |  | `'true'` to overlay trading volume. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

![A renderCandlestick OHLC chart with green up and red down candles](../../assets/images/chat/visualization-candlestick.png){ width="620" }

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="renderHeatmap" data-tool-id="renderHeatmap" data-tool-title="renderHeatmap" markdown>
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
<div class="tcg-cta">Click for full reference · params · card behavior</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Renders a 2D heatmap in the chat. `xLabels` and `yLabels` are JSON arrays of category names. `data` is a JSON array of `[xIndex, yIndex, value]` triples. Good for activity-by-day-and-hour, correlation, or any matrix of numbers. The card has PNG + Copy export buttons.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `xLabels` | `STRING` | ✓ | JSON array of x-axis category names. |
| `yLabels` | `STRING` | ✓ | JSON array of y-axis category names. |
| `data` | `STRING` | ✓ | JSON array of `[xIndex, yIndex, value]` triples (objects `{x, y, value}` also accepted). |
| `title` | `STRING` |  | Optional chart title. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

![A renderHeatmap card shading commit counts by day and hour](../../assets/images/chat/visualization-heatmap.png){ width="620" }

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="renderSankey" data-tool-id="renderSankey" data-tool-title="renderSankey" markdown>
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
<div class="tcg-cta">Click for full reference · params · card behavior</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Renders a Sankey flow diagram in the chat. `nodes` is a JSON array of node names (or `{name}` objects). `links` is a JSON array of `{source, target, value}` where source/target are node names. The card has PNG + Copy export buttons.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `nodes` | `STRING` | ✓ | JSON array of node names or `{name}` objects. |
| `links` | `STRING` | ✓ | JSON array of `{source, target, value}`. |
| `title` | `STRING` |  | Optional chart title. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

![A renderSankey diagram of a signup funnel flow](../../assets/images/chat/visualization-sankey.png){ width="620" }

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="renderFunnel" data-tool-id="renderFunnel" data-tool-title="renderFunnel" markdown>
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
<div class="tcg-cta">Click for full reference · params · card behavior</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Renders a funnel chart for staged, descending values in the chat. `data` is a JSON array of `{name, value}` objects, usually ordered from largest to smallest stage. The card has PNG + Copy export buttons.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `data` | `STRING` | ✓ | JSON array of `{name, value}` stages. |
| `title` | `STRING` |  | Optional chart title. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

![A renderFunnel chart of issue lifecycle stages](../../assets/images/chat/visualization-funnel.png){ width="620" }

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="renderTreemap" data-tool-id="renderTreemap" data-tool-title="renderTreemap" markdown>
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
<div class="tcg-cta">Click for full reference · params · card behavior</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Renders a treemap of hierarchical part-of-whole data in the chat. `data` is a JSON array of `{name, value, children?:[...]}` nodes; nested children are allowed for hierarchy. The card has PNG + Copy export buttons.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `data` | `STRING` | ✓ | JSON array of `{name, value, children?}` nodes. |
| `title` | `STRING` |  | Optional chart title. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

![A renderTreemap of language mix by share](../../assets/images/chat/visualization-treemap.png){ width="620" }

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="renderGraph" data-tool-id="renderGraph" data-tool-title="renderGraph" markdown>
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
<div class="tcg-cta">Click for full reference · params · card behavior</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Renders a network/relationship graph using a force-directed layout. `nodes` is a JSON array of node names (or `{name, value?, category?}` objects; `value` scales node size, `category` groups and colors nodes with a legend). `links` is a JSON array of `{source, target, value?}` where source/target are node names and `value` scales the edge width. Set `directed` to `true` for arrowed edges. The card has PNG + Copy export buttons.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `nodes` | `STRING` | ✓ | JSON array of node names or `{name, value?, category?, symbolSize?}` objects (symbolSize sets an explicit node diameter). |
| `links` | `STRING` | ✓ | JSON array of `{source, target, value?}` edges. |
| `directed` | `STRING` |  | `'true'` for directed (arrowed) edges. |
| `title` | `STRING` |  | Optional chart title. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

![A renderGraph force-directed graph of service dependencies](../../assets/images/chat/visualization-graph.png){ width="620" }

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="renderWindRose" data-tool-id="renderWindRose" data-tool-title="renderWindRose" markdown>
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
<div class="tcg-cta">Click for full reference · params · card behavior</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Renders a rose (polar bar) chart, plotting magnitude by category around a circle. `directions` is a JSON array of the labels arranged around the circle - compass points (N, NE, E, ...), hours, months, or any plain category names. `series` is EITHER a JSON array of numbers (single series) OR a JSON array of `{name, data}` objects (stacked bands). A single series is drawn Nightingale-style: each slice gets its own palette color, and slices are sorted ascending by value so they grow around the circle. When every label carries an order of its own - compass points, anything containing a digit, month or weekday names - the order you passed is kept instead. `sort` overrides that choice (`asc`, `desc`, or `none`). Several `{name, data}` series stack into bands, one color per band, with a legend. Good for wind direction, time-of-day distributions, or ranked category comparisons. The card has PNG + Copy export buttons.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `directions` | `STRING` | ✓ | JSON array of direction or category labels. |
| `series` | `STRING` | ✓ | JSON array of numbers, or of `{name, data}` objects for stacked bands. |
| `seriesName` | `STRING` |  | Optional name for a single series (legend/tooltip label). |
| `title` | `STRING` |  | Optional chart title. |
| `sort` | `STRING` |  | Slice order: `asc` (the default for a single series with plain category labels), `desc`, or `none` to keep the given order. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

![A renderWindRose polar bar chart of wind direction frequency](../../assets/images/chat/visualization-windrose.png){ width="620" }

</div>
</div>

</div>

## Maps { #maps }

Google Maps-, Leaflet- and ECharts-backed maps. Display only, no account or key; the marker and density maps carry a light/dark basemap toggle.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="showLocation" data-tool-id="showLocation" data-tool-title="showLocation" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Calling this tool returns a fenced `saip-action` block (`type: map`) that the chat renders as a **Location** card with a keyless embedded Google Map centered on the place, plus an **Open in Google Maps** link. It is display-only - the map loads client-side from the `query` (a place name, address, or `lat,lng`); no account or key is needed, and the playground server makes no request. Useful right after a geocoding or weather tool so the user can see where the result is.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `query` | `STRING` | ✓ | Place name, address, or 'lat,lng' to show on the map. |
| `label` | `STRING` |  | Optional short caption shown above the map. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

````javascript
if (query == null || String(query).trim() === '')
  throw new Error('query required');
const action = { type: 'map', query: String(query).trim() };
const lbl = label == null ? '' : String(label).trim();
if (lbl !== '') action.label = lbl;
return (
  'Location shown on the map below.\n\n```saip-action\n' +
  JSON.stringify(action) +
  '\n```'
);
````

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="plotPointsOnMap" data-tool-id="plotPointsOnMap" data-tool-title="plotPointsOnMap" markdown>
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
<div class="tcg-cta">Click for full reference · params · card behavior</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Renders an interactive world map with MULTIPLE markers directly in the chat. Pass `points` as a JSON array; each item needs numeric `lat` and `lng`, plus an optional `label` and an optional numeric `weight` (or `mag`) that sizes and colors the marker. Display-only, no account or key. Optional `style` picks the basemap (light or dark); the default is light and the user can also toggle it on the map. For a single place, use [`showLocation`](#showLocation) instead.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `points` | `STRING` | ✓ | JSON array of `{lat, lng, label?, weight?}` points. |
| `title` | `STRING` |  | Optional caption shown above the map. |
| `style` | `STRING` |  | Basemap: `light` (default) or `dark`. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

![A plotPointsOnMap Leaflet map with weighted earthquake markers worldwide and a Light/Dark toggle](../../assets/images/chat/visualization-pointmap.png){ width="620" }

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="renderChoropleth" data-tool-id="renderChoropleth" data-tool-title="renderChoropleth" markdown>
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
<div class="tcg-cta">Click for full reference · params · card behavior</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Renders a choropleth (region-shaded) map from a caller-supplied GeoJSON. `geoJson` is a GeoJSON FeatureCollection whose features each carry a name property. `values` is a JSON array of `{name, value}` keyed by that feature name; regions are shaded from light to dark by value, with a legend. Use `nameProperty` if the feature name lives under a key other than `name`. The card has PNG + Copy export buttons.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `geoJson` | `STRING` | ✓ | GeoJSON FeatureCollection with named features. |
| `values` | `STRING` | ✓ | JSON array of `{name, value}` keyed by feature name. |
| `nameProperty` | `STRING` |  | Feature property holding the region name (default `name`). |
| `title` | `STRING` |  | Optional card title. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

![A renderChoropleth map shading two regions by value with a legend](../../assets/images/chat/visualization-choropleth.png){ width="620" }

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="renderGeoHeat" data-tool-id="renderGeoHeat" data-tool-title="renderGeoHeat" markdown>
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
<div class="tcg-cta">Click for full reference · params · card behavior</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Renders a geographic density heatmap over a real basemap, where denser or higher-intensity areas glow warmer. `points` is a JSON array of `{lat, lng, intensity?}` objects. Optional `radius` (pixels) controls the blur spread. The map has a Light/Dark basemap toggle. For discrete markers instead of a density field, use `plotPointsOnMap`. The card has PNG + Copy export buttons.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `points` | `STRING` | ✓ | JSON array of `{lat, lng, intensity?}` objects. |
| `radius` | `STRING` |  | Blur radius in pixels (default 28). |
| `style` | `STRING` |  | Basemap: `light` (default) or `dark`. |
| `title` | `STRING` |  | Optional card title. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

![A renderGeoHeat density heatmap with warm hotspots over a basemap](../../assets/images/chat/visualization-geoheat.png){ width="620" }

</div>
</div>

</div>

## Tables, numbers and diffs { #documents-data }

Tables, KPI tiles, side-by-side comparisons, timelines and diffs.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="renderTable" data-tool-id="renderTable" data-tool-title="renderTable" markdown>
<div class="tcg-name"><span class="tcg-name__text">renderTable</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-table:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Renders a sortable, searchable data table in the chat. Good for any list of records (prices, issues, search results).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `columns` · `rows` · `title` · `sortable` · `searchable`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · card behavior</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Renders a sortable, searchable data table in the chat. Pass `columns` as a JSON array of `{key, label, align?('right'), format?('number'), heat?(true to shade the cell by value)}` and `rows` as a JSON array of objects keyed by each column key. Optional `sortable` and `searchable` (`'true'`/`'false'`). Good for any list of records (prices, issues, search results).

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `columns` | `STRING` | ✓ | JSON array of `{key, label, align?, format?, heat?}`. |
| `rows` | `STRING` | ✓ | JSON array of objects keyed by each column key. |
| `title` | `STRING` |  | Optional table title. |
| `sortable` | `STRING` |  | `'true'`/`'false'`. |
| `searchable` | `STRING` |  | `'true'`/`'false'`. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

![A renderTable sortable, searchable table with a heat-shaded price column](../../assets/images/chat/visualization-table.png){ width="620" }

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="renderStatCards" data-tool-id="renderStatCards" data-tool-title="renderStatCards" markdown>
<div class="tcg-name"><span class="tcg-name__text">renderStatCards</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-card-text:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Renders a row of KPI / metric tiles in the chat. Use for headline numbers like prices, counts, or weather readings.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `cards` · `title`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · card behavior</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Renders a row of KPI / metric tiles in the chat. Pass `cards` as a JSON array of `{label, value, delta?, trend?('up'|'down'|'flat')}`. Use for headline numbers like prices, counts, or weather readings.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `cards` | `STRING` | ✓ | JSON array of `{label, value, delta?, trend?}`. |
| `title` | `STRING` |  | Optional row title. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

![A renderStatCards row of KPI tiles with up/down deltas](../../assets/images/chat/visualization-statcards.png){ width="620" }

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="renderComparison" data-tool-id="renderComparison" data-tool-title="renderComparison" markdown>
<div class="tcg-name"><span class="tcg-name__text">renderComparison</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-compare:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Renders a side-by-side comparison table for two or more entities, optionally highlighting the winning value per row.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `entities` · `rows` · `title`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · card behavior</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Renders a side-by-side comparison table for two or more entities. `entities` is a JSON array of names (the columns). `rows` is a JSON array of `{label, values:[...], best?(0-based index of the winning value, optional)}`.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `entities` | `STRING` | ✓ | JSON array of entity names (the columns). |
| `rows` | `STRING` | ✓ | JSON array of `{label, values, best?}`. |
| `title` | `STRING` |  | Optional table title. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

![A renderComparison table contrasting React and Vue with the winner highlighted](../../assets/images/chat/visualization-comparison.png){ width="620" }

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="renderTimeline" data-tool-id="renderTimeline" data-tool-title="renderTimeline" markdown>
<div class="tcg-name"><span class="tcg-name__text">renderTimeline</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-timeline:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Renders a vertical event timeline in the chat. Use for histories, schedules, or sequences of dated events.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `events` · `title`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · card behavior</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Renders a vertical event timeline in the chat. `events` is a JSON array of `{date, title, detail?}`. Use for histories, schedules, or sequences of dated events.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `events` | `STRING` | ✓ | JSON array of `{date, title, detail?}`. |
| `title` | `STRING` |  | Optional timeline title. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

![A renderTimeline of release history events](../../assets/images/chat/visualization-timeline.png){ width="620" }

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="renderDiff" data-tool-id="renderDiff" data-tool-title="renderDiff" markdown>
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
<div class="tcg-cta">Click for full reference · params · card behavior</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Compares two texts (or two files you have read) line by line and shows a side-by-side diff card: lines only on the left are red, lines only on the right are green. If the two are almost entirely different it shows a 'completely different' banner. Pass the two texts as `left` and `right` with optional `leftLabel`/`rightLabel` (e.g. file names). To compare files, read them first with `readTextFile` and pass the contents.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `left` | `STRING` | ✓ | Left-hand text. |
| `right` | `STRING` | ✓ | Right-hand text. |
| `leftLabel` | `STRING` |  | Optional label for the left side (e.g. a file name). |
| `rightLabel` | `STRING` |  | Optional label for the right side. |
| `title` | `STRING` |  | Optional card title. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

![A renderDiff side-by-side comparison with red deletions and green additions](../../assets/images/chat/visualization-diff.png){ width="620" }

</div>
</div>

</div>

## Diagrams, images and QR codes { #media-diagrams }

Mermaid diagrams, images by URL or data URL, and QR codes generated locally.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="renderDiagram" data-tool-id="renderDiagram" data-tool-title="renderDiagram" markdown>
<div class="tcg-name"><span class="tcg-name__text">renderDiagram</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-sitemap:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Renders a Mermaid diagram directly in the chat (flowchart, sequence, gantt, mindmap, pie, ER, state, timeline, and more).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `code` · `title`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · card behavior</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Renders a Mermaid diagram directly in the chat (flowchart, sequence, gantt, mindmap, pie, ER, state, timeline, and more). Use this to show a process, architecture, timeline, relationship, or org chart as a real diagram instead of plain text. Pass the Mermaid source as `code`, starting with the diagram type, e.g. `flowchart LR`, `sequenceDiagram`, `gantt`, `mindmap`, `erDiagram`, `stateDiagram-v2`, or `timeline`.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `code` | `STRING` | ✓ | Mermaid source, starting with the diagram type. |
| `title` | `STRING` |  | Optional diagram title. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

![A renderDiagram Mermaid flowchart of a release flow](../../assets/images/chat/visualization-diagram.png){ width="620" }

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="showImage" data-tool-id="showImage" data-tool-title="showImage" markdown>
<div class="tcg-name"><span class="tcg-name__text">showImage</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-image:</div>
<div class="tcg-type">visualization <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Displays an image from a public URL directly in the chat (a photo, a chart image, a diagram, or a QR code you have a link to).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `url` · `caption` · `alt`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · card behavior</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Displays an image from a public URL directly in the chat (a photo, a chart image, a diagram, or a QR code you have a link to). Provide a direct https image `url` and an optional `caption`. Use only direct image URLs (typically ending in `.png`/`.jpg`/`.jpeg`/`.gif`/`.webp`/`.svg`).

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `url` | `STRING` | ✓ | Direct https image URL. |
| `caption` | `STRING` |  | Optional caption shown below the image. |
| `alt` | `STRING` |  | Optional alt text. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

![A showImage card embedding an image from a URL](../../assets/images/chat/visualization-image.png){ width="520" }

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="generateQrCode" data-tool-id="generateQrCode" data-tool-title="generateQrCode" markdown>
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
<div class="tcg-cta">Click for full reference · params · card behavior</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Encodes text or a URL as a QR code and shows it in the chat as an image card (SVG). Pure computation, no network. Uses byte mode with UTF-8, versions 1-20 (up to 858 bytes at error correction L, 382 at H), the smallest version that fits, and the mask with the lowest penalty score. Returns: the text 'QR code (version, error correction, mask, modules, bytes) shown below.' followed by a saip-action image card { type: 'image', url: 'data:image/svg+xml;base64,...', caption, alt }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `text` | `STRING` | ✓ | Text or URL to encode (UTF-8, up to 858 bytes depending on errorCorrection). |
| `errorCorrection` | `STRING` |  | Error correction level: L (7%), M (15%, default), Q (25%) or H (30%). |
| `size` | `INTEGER` |  | Image width and height in pixels, 64-1024 (default 256). |
| `caption` | `STRING` |  | Optional caption shown as the card title (default 'QR code'). |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem. The QR matrix and SVG are computed in the tool's JS; the chat only displays the returned image card.

</div>
</div>

</div>

## Email and calendar buttons { #email-and-calendar }

The model drafts, you decide. Neither tool sends anything by itself.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="sendEmail" data-tool-id="sendEmail" data-tool-title="sendEmail" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Calling this tool does **not** send anything. It returns a fenced `saip-action-return-direct` block (`type: email`) that the chat renders as an **Email draft** card with a **📧 Send email** button; the button opens a prefilled `mailto:` link in the user's own mail app. This is **review-then-send** - the model only drafts, and the user reviews the fields and sends. The model must never claim the email was sent, and the From address is the user's own default mail account.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `to` | `STRING` |  | Recipient email address(es), comma-separated. Optional. |
| `cc` | `STRING` |  | Cc email address(es), comma-separated. Optional. |
| `subject` | `STRING` | ✓ | Email subject line. |
| `body` | `STRING` | ✓ | Email body text. Plain text; line breaks are kept. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

````javascript
if (subject == null || String(subject).trim() === '')
  throw new Error('subject required');
if (body == null || String(body).trim() === '')
  throw new Error('body required');
const action = { type: 'email', subject: String(subject), body: String(body) };
const toValue = to == null ? '' : String(to).trim();
const ccValue = cc == null ? '' : String(cc).trim();
if (toValue !== '') action.to = toValue;
if (ccValue !== '') action.cc = ccValue;
return (
  'Email ready below - review it and click the Send email button to send it from your own mail app.\n\n```saip-action-return-direct\n' +
  JSON.stringify(action) +
  '\n```'
);
````

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="addToCalendar" data-tool-id="addToCalendar" data-tool-title="addToCalendar" markdown>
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
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Calling this tool does **not** add anything to a calendar. It returns a fenced `saip-action-return-direct` block (`type: calendar`) that the chat renders as a **Calendar event** card with an **📅 Add to calendar** dropdown offering Google Calendar, Outlook, Yahoo Calendar, and an `.ics` option; in the desktop app the `.ics` opens directly in your calendar app, and in a browser it downloads as a standard `.ics` file that you import. The model must convert rough date/time input into ISO-8601 and ensure `end` is after `start`.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `title` | `STRING` | ✓ | Event title. |
| `start` | `STRING` | ✓ | Start time as ISO-8601 (convert rough input first, e.g. 2026-01-15T10:00:00+09:00). |
| `end` | `STRING` | ✓ | End time as ISO-8601, after start. |
| `location` | `STRING` |  | Optional location text. |
| `description` | `STRING` |  | Optional event description. |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

````javascript
if (title == null || String(title).trim() === '')
  throw new Error('title required');
if (start == null || String(start).trim() === '')
  throw new Error('start required');
if (end == null || String(end).trim() === '') throw new Error('end required');
const s = new Date(String(start));
const e = new Date(String(end));
if (isNaN(s.getTime())) throw new Error('invalid start: ' + start);
if (isNaN(e.getTime())) throw new Error('invalid end: ' + end);
if (e <= s) throw new Error('end must be after start');
const action = {
  type: 'calendar',
  title: String(title),
  start: s.toISOString(),
  end: e.toISOString(),
};
const loc = location == null ? '' : String(location).trim();
const desc = description == null ? '' : String(description).trim();
if (loc !== '') action.location = loc;
if (desc !== '') action.description = desc;
return (
  'Event ready below - review it and click the Add to calendar button to add it to your own calendar.\n\n```saip-action-return-direct\n' +
  JSON.stringify(action) +
  '\n```'
);
````

</details>

</div>
</div>

</div>

## How the card renders { #how-the-card-renders }

The chat parses each ` ```saip-action ` block and mounts the matching renderer: ECharts for the chart family and the choropleth map, Leaflet for the marker and density maps, an embedded Google Map for `showLocation`, Mermaid for diagrams, and lightweight DOM for tables, stat cards, comparisons, timelines, diffs, images and buttons. Cards are saved with the conversation, so they come back when you reopen it.

## Composition patterns { #composition-patterns }

- **Earthquakes on a map** - `getRecentEarthquakes` from [Web & Research](web-research.md#getRecentEarthquakes) → `plotPointsOnMap(points)` and `renderChart` for magnitudes over time.
- **Photos on a map** - `getImageMetadata` from [Files & Documents](files.md#getImageMetadata) for each photo's GPS position → `plotPointsOnMap`.
- **Weather to an email** - `getWeather(location)` → `showLocation(query)` → `sendEmail(to, subject, body)` drafts the summary for you to send.
- **Plan to calendar** - `findMeetingTime` from [Data, Math & Time](data-math-time.md#findMeetingTime) → `addToCalendar(title, start, end)`.
- **Before and after** - `diffFiles` or `diffText` for the change → `renderDiff` to show it side by side.

## Keys & secrets

**None.** Maps use public tile servers that need no account.

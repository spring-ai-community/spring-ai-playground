description: Default MCP Servers - Business reference: 11 preset MCP connections with transport, auth defaults, required env, and full description per card.

# Default MCP Servers - Business

Payments, CRM, customer analytics, design, mapping, and app automation through Zapier. Every entry is a vendor-official remote server with OAuth 2.1. For agent memory and step-by-step reasoning, use the built-in [`knowledgeGraphMemory`](../default-tools/agent.md#knowledgeGraphMemory) and [`sequentialThinking`](../default-tools/agent.md#sequentialThinking) default tools; they replace the Memory and Sequential Thinking stdio servers the catalog used to carry.

## Entries (11)

Click any card to expand the full spec inline - transport (Streamable HTTP / STDIO), authentication shape (OAuth 2.1 / API key / Bearer / none), required environment variables, vendor URL or stdio command, and the upstream docs link.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="Stripe" data-tool-id="Stripe" data-tool-title="Stripe" markdown>
<div class="tcg-name"><span class="tcg-name__text">Stripe</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Stripe](https://cdn.simpleicons.org/stripe){ width="40" .tcg-favicon }</div>
<div class="tcg-type">finance · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Manage Stripe payments, customers, subscriptions, invoices, refunds, product catalog, and Connect. OAuth.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Stripe · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Stripe (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.stripe.com`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - global

**Tools** - 25 tools published by the vendor (per its [MCP docs](https://docs.stripe.com/mcp)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (10 of 25) - create_customer · list_customers · create_payment_link · list_payment_intents · create_invoice · finalize_invoice · create_refund · create_product · list_subscriptions · search_stripe_documentation"
    - `create_customer`
    - `list_customers`
    - `create_payment_link`
    - `list_payment_intents`
    - `create_invoice`
    - `finalize_invoice`
    - `create_refund`
    - `create_product`
    - `list_subscriptions`
    - `search_stripe_documentation`

**Description**

Manage Stripe payments, customers, subscriptions, invoices, refunds, product catalog, and Connect. OAuth.


**Docs** - [https://docs.stripe.com/mcp](https://docs.stripe.com/mcp)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="PayPal" data-tool-id="PayPal" data-tool-title="PayPal" markdown>
<div class="tcg-name"><span class="tcg-name__text">PayPal</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![PayPal](https://cdn.simpleicons.org/paypal){ width="40" .tcg-favicon }</div>
<div class="tcg-type">finance · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Manage PayPal orders, refunds, payouts, subscriptions, and invoicing through PayPal's official OAuth MCP.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; PayPal · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - PayPal (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.paypal.com/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - global

**Tools** - 26 tools published by the vendor (per its [MCP docs](https://github.com/paypal/paypal-mcp-server)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (9 of 26) - create_invoice · send_invoice · create_order · pay_order · create_refund · list_disputes · create_shipment_tracking · create_subscription · list_transactions"
    - `create_invoice`
    - `send_invoice`
    - `create_order`
    - `pay_order`
    - `create_refund`
    - `list_disputes`
    - `create_shipment_tracking`
    - `create_subscription`
    - `list_transactions`

**Description**

Manage PayPal orders, refunds, payouts, subscriptions, and invoicing through PayPal's official OAuth MCP.


**Docs** - [https://developer.paypal.com/tools/mcp-server/](https://developer.paypal.com/tools/mcp-server/)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Square" data-tool-id="Square" data-tool-title="Square" markdown>
<div class="tcg-name"><span class="tcg-name__text">Square</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Block](https://cdn.simpleicons.org/cashapp){ width="40" .tcg-favicon }</div>
<div class="tcg-type">finance · global · beta <span class="risk risk-l4">beta</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Square payments, catalog, inventory, customers, and orders across locations. Beta program from Block.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Block · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Block (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.squareup.com/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - BETA · **Tier** - Tier 2

**Required env** - -

**Tags** - global · beta

**Tools** - 3 tools published by the vendor (per its [MCP docs](https://github.com/square/square-mcp-server)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools). Consolidated meta-tools; the full Square API surface is reached through these.

??? note "Tools (3) - get_service_info · get_type_info · make_api_request"
    - `get_service_info`
    - `get_type_info`
    - `make_api_request`

**Description**

Square payments, catalog, inventory, customers, and orders across locations. Beta program from Block.


**Docs** - [https://developer.squareup.com/docs/mcp](https://developer.squareup.com/docs/mcp)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="HubSpot" data-tool-id="HubSpot" data-tool-title="HubSpot" markdown>
<div class="tcg-name"><span class="tcg-name__text">HubSpot</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![HubSpot](https://cdn.simpleicons.org/hubspot){ width="40" .tcg-favicon }</div>
<div class="tcg-type">crm · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
HubSpot CRM contacts, companies, deals, pipelines, lists, and engagements. OAuth 2.1 + PKCE.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; HubSpot · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - HubSpot (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.hubspot.com`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. Needs a client ID from an OAuth app you register with the vendor (`HUBSPOT_OAUTH_CLIENT_ID`).

**Stability** - GA · **Tier** - Tier 2

**Required env** - `HUBSPOT_OAUTH_CLIENT_ID`

**Tags** - global

**Tools** - 12 tools published by the vendor (per its [MCP docs](https://developers.hubspot.com/docs/apps/developer-platform/build-apps/integrate-with-the-remote-hubspot-mcp-server)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (8 of 12) - get_user_details · search_crm_objects · get_crm_objects · manage_crm_objects · search_properties · search_owners · get_campaign_analytics · submit_feedback"
    - `get_user_details`
    - `search_crm_objects`
    - `get_crm_objects`
    - `manage_crm_objects`
    - `search_properties`
    - `search_owners`
    - `get_campaign_analytics`
    - `submit_feedback`

**Description**

HubSpot CRM contacts, companies, deals, pipelines, lists, and engagements. OAuth 2.1 + PKCE.


**Docs** - [https://developers.hubspot.com/docs/mcp](https://developers.hubspot.com/docs/mcp)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Intercom" data-tool-id="Intercom" data-tool-title="Intercom" markdown>
<div class="tcg-name"><span class="tcg-name__text">Intercom</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Intercom](https://cdn.simpleicons.org/intercom){ width="40" .tcg-favicon }</div>
<div class="tcg-type">crm · us <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Intercom conversations, contacts, tags, segments, and help-center articles. US workspace region only.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Intercom · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Intercom (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.intercom.com/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - us

**Tools** - 6 tools published by the vendor (per its [MCP docs](https://github.com/intercom/intercom-mcp-server)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (6) - search · fetch · search_conversations · get_conversation · search_contacts · get_contact"
    - `search`
    - `fetch`
    - `search_conversations`
    - `get_conversation`
    - `search_contacts`
    - `get_contact`

**Description**

Intercom conversations, contacts, tags, segments, and help-center articles. US workspace region only.


**Docs** - [https://developers.intercom.com/docs/mcp](https://developers.intercom.com/docs/mcp)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Mixpanel" data-tool-id="Mixpanel" data-tool-title="Mixpanel" markdown>
<div class="tcg-name"><span class="tcg-name__text">Mixpanel</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Mixpanel](https://cdn.simpleicons.org/mixpanel){ width="40" .tcg-favicon }</div>
<div class="tcg-type">crm · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Run Mixpanel product analytics queries - events, funnels, retention, cohorts, and user properties. OAuth.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Mixpanel · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Mixpanel (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.mixpanel.com/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - global

**Tools** - 35 tools published by the vendor (per its [MCP docs](https://docs.mixpanel.com/docs/mcp)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (9 of 35) - Run-Query · Get-Query-Schema · Get-Report · Create-Dashboard · List-Dashboards · Get-Events · List-Properties · Get-Property-Values · Search-Entities"
    - `Run-Query`
    - `Get-Query-Schema`
    - `Get-Report`
    - `Create-Dashboard`
    - `List-Dashboards`
    - `Get-Events`
    - `List-Properties`
    - `Get-Property-Values`
    - `Search-Entities`

**Description**

Run Mixpanel product analytics queries - events, funnels, retention, cohorts, and user properties. OAuth.


**Docs** - [https://docs.mixpanel.com/docs/mcp](https://docs.mixpanel.com/docs/mcp)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Figma" data-tool-id="Figma" data-tool-title="Figma" markdown>
<div class="tcg-name"><span class="tcg-name__text">Figma</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Figma](https://cdn.simpleicons.org/figma){ width="40" .tcg-favicon }</div>
<div class="tcg-type">design · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Browse Figma files, frames, components, styles, comments, and design system tokens. OAuth.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Figma · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Figma (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.figma.com/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - global

**Tools** - 18 tools published by the vendor (per its [MCP docs](https://developers.figma.com/docs/figma-mcp-server/tools-and-prompts/)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (9 of 18) - get_design_context · get_metadata · get_screenshot · get_variable_defs · search_design_system · generate_figma_design · create_new_file · get_code_connect_map · upload_assets"
    - `get_design_context`
    - `get_metadata`
    - `get_screenshot`
    - `get_variable_defs`
    - `search_design_system`
    - `generate_figma_design`
    - `create_new_file`
    - `get_code_connect_map`
    - `upload_assets`

**Description**

Browse Figma files, frames, components, styles, comments, and design system tokens. OAuth.


**Docs** - [https://help.figma.com/hc/en-us/articles/mcp](https://help.figma.com/hc/en-us/articles/mcp)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Canva" data-tool-id="Canva" data-tool-title="Canva" markdown>
<div class="tcg-name"><span class="tcg-name__text">Canva</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>:material-palette-outline:</div>
<div class="tcg-type">design · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Manage Canva designs, brand kits, folders, templates, and assets through the official Canva Connect MCP.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Canva · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Canva (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.canva.com/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - global

**Tools** - published by the vendor and discovered live on connect; its [MCP docs](https://www.canva.dev/docs/connect/mcp-server/) don't enumerate tool names, so open the [Inspector](../mcp-server/inspector.md#tools) after Save & Connect for the live tools and their recomputed levels.

**Description**

Manage Canva designs, brand kits, folders, templates, and assets through the official Canva Connect MCP.


**Docs** - [https://www.canva.dev/docs/connect/mcp/](https://www.canva.dev/docs/connect/mcp/)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Webflow" data-tool-id="Webflow" data-tool-title="Webflow" markdown>
<div class="tcg-name"><span class="tcg-name__text">Webflow</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Webflow](https://cdn.simpleicons.org/webflow){ width="40" .tcg-favicon }</div>
<div class="tcg-type">design · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Manage Webflow sites, CMS collections, items, and form submissions via Webflow's official OAuth MCP.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Webflow · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Webflow (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.webflow.com/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - global

**Tools** - 22 tools published by the vendor (per its [MCP docs](https://github.com/webflow/mcp-server)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools). Consolidated dispatcher tools; sub-operations are input-schema fields.

??? note "Tools (8 of 22) - data_sites_tool · data_pages_tool · data_cms_tool · data_components_tool · data_scripts_tool · data_comments_tool · data_webhook_tool · ask_webflow_ai"
    - `data_sites_tool`
    - `data_pages_tool`
    - `data_cms_tool`
    - `data_components_tool`
    - `data_scripts_tool`
    - `data_comments_tool`
    - `data_webhook_tool`
    - `ask_webflow_ai`

**Description**

Manage Webflow sites, CMS collections, items, and form submissions via Webflow's official OAuth MCP.


**Docs** - [https://developers.webflow.com/data/docs/mcp](https://developers.webflow.com/data/docs/mcp)

</div>
</div>

<div class="tcg-card tcg-card--clickable t-google" id="Maps-Grounding" data-tool-id="Maps-Grounding" data-tool-title="Google Maps Grounding" markdown>
<div class="tcg-name"><span class="tcg-name__text">Google Maps Grounding</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Google Maps Grounding](https://cdn.simpleicons.org/googlemaps){ width="40" .tcg-favicon }</div>
<div class="tcg-type">util · global · geo <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Google Maps Places, Directions, Distance Matrix, Geocoding, and Street View for grounding LLM responses with real-world geo data.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Google · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Google (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mapstools.googleapis.com/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. Needs a client ID from an OAuth app you register with the vendor (`MAPS_GROUNDING_OAUTH_CLIENT_ID`).

**Stability** - GA · **Tier** - Tier 2

**Required env** - `MAPS_GROUNDING_OAUTH_CLIENT_ID`

**Tags** - global · geo

**Tools** - 3 tools published by the vendor (per its [MCP docs](https://developers.google.com/maps/ai/grounding-lite/reference/mcp)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (3) - search_places · compute_routes · lookup_weather"
    - `search_places`
    - `compute_routes`
    - `lookup_weather`

**Description**

Google Maps Places, Directions, Distance Matrix, Geocoding, and Street View for grounding LLM responses with real-world geo data.


**Docs** - [https://docs.cloud.google.com/mcp/supported-products](https://docs.cloud.google.com/mcp/supported-products)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Zapier" data-tool-id="Zapier" data-tool-title="Zapier" markdown>
<div class="tcg-name"><span class="tcg-name__text">Zapier</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Zapier](https://cdn.simpleicons.org/zapier){ width="40" .tcg-favicon }</div>
<div class="tcg-type">util · global · aggregator <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Run the actions you enable in Zapier MCP across thousands of connected apps (send a Gmail, add a sheet row, post to a channel). Zapier's official remote MCP; you choose which actions it exposes in your Zapier MCP settings.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Zapier · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Zapier (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.zapier.com/api/mcp/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - global · aggregator

**Tools** - published by the vendor and discovered live on connect; its [MCP docs](https://docs.zapier.com/mcp/home) don't enumerate tool names, so open the [Inspector](../mcp-server/inspector.md#tools) after Save & Connect for the live tools and their recomputed levels.

**Description**

Run the actions you enable in Zapier MCP across thousands of connected apps (send a Gmail, add a sheet row, post to a channel). Zapier's official remote MCP; you choose which actions it exposes in your Zapier MCP settings.


**Docs** - [https://docs.zapier.com/mcp/home](https://docs.zapier.com/mcp/home)

</div>
</div>

</div>

## Workflow combinations { #combinations }

11 entries spanning payments, CRM, customer analytics, design, mapping and app automation. The combinations are domain-specific rather than cross-cutting:

- **Customer journey** - `Stripe` (payments) + `HubSpot` (CRM) + `Intercom` (support chat) + `Mixpanel` (product analytics). The agent can trace a single customer from payment to support thread in one turn.
- **Payment provider mix** - `Stripe` + `PayPal` + `Square (Block)`. Useful when you accept all three rails and need a unified view of a single order's payment status.
- **Design → publish** - `Figma` (source) + `Webflow` (target) + `Canva` (post-graphics). The agent can lift a Figma component, render a publish-ready variant in Canva, and push it through Webflow.
- **Apps without their own MCP server** - `Zapier`. Enable only the actions you need in your Zapier MCP settings (for example "add a Google Sheets row" or "send a Gmail"); each one shows up as a tool after connect.
- **Location-aware answers** - `Google Maps Grounding`. Pairs well with anything from the Productivity page (e.g. "schedule a coffee meeting near the customer's office").

## Auth & secrets { #auth-secrets }

| Connection | Auth | Extra env |
|---|---|---|
| Stripe | Stripe OAuth | - |
| PayPal | PayPal OAuth | - |
| Square (Block) | Block OAuth (beta) | - |
| HubSpot | HubSpot OAuth | `HUBSPOT_OAUTH_CLIENT_ID` |
| Intercom | Intercom OAuth (US tag - separate EU instance if needed) | - |
| Mixpanel | Mixpanel OAuth | - |
| Figma | Figma OAuth | - |
| Canva | Canva OAuth | - |
| Webflow | Webflow OAuth | - |
| Google Maps Grounding | `https://accounts.google.com` | `MAPS_GROUNDING_OAUTH_CLIENT_ID` |
| Zapier | Zapier OAuth | - (choose the exposed actions in Zapier) |

**OAuth client.** Stripe, PayPal, Square, Intercom, Mixpanel, Figma, Canva, Webflow and Zapier register the playground as their own client on **Save & Connect** ([automatic client registration](index.md#automatic-oauth-client)), so you only click **Authorize**. HubSpot and Google Maps Grounding don't offer automatic registration: register an OAuth app with the vendor and set `HUBSPOT_OAUTH_CLIENT_ID` or `MAPS_GROUNDING_OAUTH_CLIENT_ID`.

## Picking guide { #picking-guide }

| If you need... | Reach for |
|---|---|
| Payments status / refunds | `Stripe` (primary) · `PayPal` · `Square` |
| CRM record lookup | `HubSpot` |
| Support-thread / NPS context | `Intercom` |
| Product-event analytics | `Mixpanel` |
| Design source of truth | `Figma` |
| Marketing-graphics generation | `Canva` |
| Static / CMS publishing | `Webflow` |
| Maps + addresses | `Google Maps Grounding` |
| Actions in thousands of other apps | `Zapier` |


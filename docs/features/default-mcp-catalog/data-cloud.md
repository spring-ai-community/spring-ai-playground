videos: ep7
description: Default MCP Servers - Data & Cloud reference: 20 preset MCP connections with transport, auth defaults, required env, and full description per card.

# Default MCP Servers - Data & Cloud

Cloud file storage (Google Drive, OneDrive, Dropbox, Box), managed databases (relational / analytical / document, plus Airtable bases), and hosting platforms. Google Cloud entries route through Google OAuth; Microsoft entries through Azure AD tenants; the rest carry the authorization server the vendor's MCP server advertises in its OAuth metadata. BigQuery carries the `pipeline` tag - it's the only entry on this page used as both a query target and a long-running ETL endpoint.

## Entries (20)

Click any card to expand the full spec inline - transport (Streamable HTTP / STDIO), authentication shape (OAuth 2.1 / API key / Bearer / none), required environment variables, vendor URL or stdio command, and the upstream docs link.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable t-google" id="Google-Drive" data-tool-id="Google-Drive" data-tool-title="Google Drive" markdown>
<div class="tcg-name"><span class="tcg-name__text">Google Drive</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Google Drive](https://cdn.simpleicons.org/googledrive){ width="40" .tcg-favicon }</div>
<div class="tcg-type">storage · global · preview <span class="risk risk-l3">preview</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
List, read, and upload files in Google Drive, manage permissions, shared drives, and folder structure. Google Workspace MCP (Preview).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Google · T1 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Google (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://drivemcp.googleapis.com/mcp/v1`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. Needs a client ID from an OAuth app you register with the vendor (`GOOGLE_DRIVE_OAUTH_CLIENT_ID`).

**Stability** - PREVIEW · **Tier** - Tier 1

**Required env** - `GOOGLE_DRIVE_OAUTH_CLIENT_ID`

**Tags** - global · preview

**Tools** - 8 tools published by the vendor (per its [MCP docs](https://developers.google.com/workspace/guides/configure-mcp-servers)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (8) - search_files · read_file_content · download_file_content · get_file_metadata · get_file_permissions · create_file · copy_file · list_recent_files"
    - `search_files`
    - `read_file_content`
    - `download_file_content`
    - `get_file_metadata`
    - `get_file_permissions`
    - `create_file`
    - `copy_file`
    - `list_recent_files`

**Description**

List, read, and upload files in Google Drive, manage permissions, shared drives, and folder structure. Google Workspace MCP (Preview).


**Docs** - [https://developers.google.com/workspace/guides/configure-mcp-servers](https://developers.google.com/workspace/guides/configure-mcp-servers)

</div>
</div>

<div class="tcg-card tcg-card--clickable t-microsoft" id="OneDrive-SharePoint" data-tool-id="OneDrive-SharePoint" data-tool-title="OneDrive & SharePoint" markdown>
<div class="tcg-name"><span class="tcg-name__text">OneDrive & SharePoint</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>:material-microsoft-onedrive:</div>
<div class="tcg-type">storage · global <span class="risk risk-l0">ga</span> <span class="rl rl-l5">L5</span></div>
<div class="tcg-body" markdown>
Browse and edit OneDrive personal files and SharePoint sites, lists, document libraries via Microsoft 365 Agent365. Requires MS_TENANT_ID.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Microsoft · T1 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Microsoft (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://agent365.svc.cloud.microsoft/agents/tenants/${MS_TENANT_ID}/servers/mcp_ODSPRemoteServer`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. Needs a client ID from an OAuth app you register with the vendor (`ONEDRIVE_SHAREPOINT_OAUTH_CLIENT_ID`).

**Stability** - GA · **Tier** - Tier 1

**Required env** - `MS_TENANT_ID` · `ONEDRIVE_SHAREPOINT_OAUTH_CLIENT_ID`

**Tags** - global

**Tools** - published by the vendor and discovered live on connect; its [MCP docs](https://learn.microsoft.com/en-us/microsoft-agent-365/mcp-server-reference/) don't enumerate tool names, so open the [Inspector](../mcp-server/inspector.md#tools) after Save & Connect for the live tools and their recomputed levels.

**Description**

Browse and edit OneDrive personal files and SharePoint sites, lists, document libraries via Microsoft 365 Agent365. Requires MS_TENANT_ID.


**Docs** - [https://github.com/microsoft/mcp](https://github.com/microsoft/mcp)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Dropbox" data-tool-id="Dropbox" data-tool-title="Dropbox" markdown>
<div class="tcg-name"><span class="tcg-name__text">Dropbox</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Dropbox](https://cdn.simpleicons.org/dropbox){ width="40" .tcg-favicon }</div>
<div class="tcg-type">storage · global · beta <span class="risk risk-l4">beta</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Browse, search, read, and organize Dropbox files and folders, manage shared links and file requests, restore earlier versions, and send Dropbox Sign signature requests. Dropbox's official remote MCP (beta), the same Dropbox connection ChatGPT ships built in.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Dropbox · T1 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Dropbox (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.dropbox.com/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - BETA · **Tier** - Tier 1

**Required env** - -

**Tags** - global · beta

**Tools** - published by the vendor and discovered live on connect; its [MCP docs](https://help.dropbox.com/integrations/connect-dropbox-mcp-server) don't enumerate tool names, so open the [Inspector](../mcp-server/inspector.md#tools) after Save & Connect for the live tools and their recomputed levels.

**Description**

Browse, search, read, and organize Dropbox files and folders, manage shared links and file requests, restore earlier versions, and send Dropbox Sign signature requests. Dropbox's official remote MCP (beta), the same Dropbox connection ChatGPT ships built in.


**Docs** - [https://help.dropbox.com/integrations/connect-dropbox-mcp-server](https://help.dropbox.com/integrations/connect-dropbox-mcp-server)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Box" data-tool-id="Box" data-tool-title="Box" markdown>
<div class="tcg-name"><span class="tcg-name__text">Box</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Box](https://cdn.simpleicons.org/box){ width="40" .tcg-favicon }</div>
<div class="tcg-type">storage · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Search, read, and organize Box files and folders, and ask Box AI questions over your content. Box's official remote MCP.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Box · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Box (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.box.com`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. Needs a client ID from an OAuth app you register with the vendor (`BOX_OAUTH_CLIENT_ID`).

**Stability** - GA · **Tier** - Tier 2

**Required env** - `BOX_OAUTH_CLIENT_ID`

**Tags** - global

**Tools** - published by the vendor and discovered live on connect; its [MCP docs](https://developer.box.com/guides/box-mcp/remote) don't enumerate tool names, so open the [Inspector](../mcp-server/inspector.md#tools) after Save & Connect for the live tools and their recomputed levels.

**Description**

Search, read, and organize Box files and folders, and ask Box AI questions over your content. Box's official remote MCP.


**Docs** - [https://developer.box.com/guides/box-mcp/remote](https://developer.box.com/guides/box-mcp/remote)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Cloudflare" data-tool-id="Cloudflare" data-tool-title="Cloudflare" markdown>
<div class="tcg-name"><span class="tcg-name__text">Cloudflare</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Cloudflare](https://cdn.simpleicons.org/cloudflare){ width="40" .tcg-favicon }</div>
<div class="tcg-type">cloud · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Cloudflare umbrella covering Workers, R2, KV, D1, Workers AI, Browser Rendering, Hyperdrive, Queues, Logs, and observability.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Cloudflare · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Cloudflare (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.cloudflare.com/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - global

**Tools** - published by the vendor and discovered live on connect; its [MCP docs](https://developers.cloudflare.com/agents/model-context-protocol/mcp-servers-for-cloudflare/) don't enumerate tool names, so open the [Inspector](../mcp-server/inspector.md#tools) after Save & Connect for the live tools and their recomputed levels. (15 separate MCP servers; only the Documentation server's search_cloudflare_documentation is documented by name.)

**Description**

Cloudflare umbrella covering Workers, R2, KV, D1, Workers AI, Browser Rendering, Hyperdrive, Queues, Logs, and observability.


**Docs** - [https://developers.cloudflare.com/agents/model-context-protocol/mcp-servers-for-cloudflare/](https://developers.cloudflare.com/agents/model-context-protocol/mcp-servers-for-cloudflare/)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Vercel" data-tool-id="Vercel" data-tool-title="Vercel" markdown>
<div class="tcg-name"><span class="tcg-name__text">Vercel</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Vercel](https://cdn.simpleicons.org/vercel){ width="40" .tcg-favicon }</div>
<div class="tcg-type">cloud · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Inspect and manage Vercel projects, deployments, domains, environment variables, and observability via OAuth.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Vercel · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Vercel (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.vercel.com`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - global

**Tools** - published by the vendor and discovered live on connect; its [MCP docs](https://vercel.com/docs/mcp) don't enumerate tool names, so open the [Inspector](../mcp-server/inspector.md#tools) after Save & Connect for the live tools and their recomputed levels.

**Description**

Inspect and manage Vercel projects, deployments, domains, environment variables, and observability via OAuth.


**Docs** - [https://vercel.com/docs/mcp](https://vercel.com/docs/mcp)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Netlify" data-tool-id="Netlify" data-tool-title="Netlify" markdown>
<div class="tcg-name"><span class="tcg-name__text">Netlify</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Netlify](https://cdn.simpleicons.org/netlify){ width="40" .tcg-favicon }</div>
<div class="tcg-type">cloud · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Manage Netlify sites, deploys, build hooks, edge functions, and form submissions via OAuth.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Netlify · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Netlify (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://netlify-mcp.netlify.app/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - global

**Tools** - published by the vendor and discovered live on connect; its [MCP docs](https://docs.netlify.com/welcome/build-with-ai/netlify-mcp-server/) don't enumerate tool names, so open the [Inspector](../mcp-server/inspector.md#tools) after Save & Connect for the live tools and their recomputed levels.

**Description**

Manage Netlify sites, deploys, build hooks, edge functions, and form submissions via OAuth.


**Docs** - [https://docs.netlify.com/build/build-with-ai/mcp/](https://docs.netlify.com/build/build-with-ai/mcp/)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Heroku" data-tool-id="Heroku" data-tool-title="Heroku" markdown>
<div class="tcg-name"><span class="tcg-name__text">Heroku</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>:material-cloud-cog-outline:</div>
<div class="tcg-type">cloud · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Inspect Heroku apps, dynos, releases, config vars, addons, and logs via OAuth.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Heroku · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Heroku (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.heroku.com/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - global

**Tools** - 31 tools published by the vendor (per its [MCP docs](https://github.com/heroku/heroku-mcp-server)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (10 of 31) - list_apps · get_app_info · create_app · deploy_to_heroku · deploy_one_off_dyno · ps_scale · ps_restart · pg_psql · pipelines_promote · get_app_logs"
    - `list_apps`
    - `get_app_info`
    - `create_app`
    - `deploy_to_heroku`
    - `deploy_one_off_dyno`
    - `ps_scale`
    - `ps_restart`
    - `pg_psql`
    - `pipelines_promote`
    - `get_app_logs`

**Description**

Inspect Heroku apps, dynos, releases, config vars, addons, and logs via OAuth.


**Docs** - [https://devcenter.heroku.com/articles/heroku-mcp-server](https://devcenter.heroku.com/articles/heroku-mcp-server)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Render" data-tool-id="Render" data-tool-title="Render" markdown>
<div class="tcg-name"><span class="tcg-name__text">Render</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Render](https://cdn.simpleicons.org/render){ width="40" .tcg-favicon }</div>
<div class="tcg-type">cloud · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Manage Render web services, background workers, cron jobs, and deploys via OAuth.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Render · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Render (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.render.com/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. Needs a client ID from an OAuth app you register with the vendor (`RENDER_OAUTH_CLIENT_ID`).

**Stability** - GA · **Tier** - Tier 2

**Required env** - `RENDER_OAUTH_CLIENT_ID`

**Tags** - global

**Tools** - 24 tools published by the vendor (per its [MCP docs](https://github.com/render-oss/render-mcp-server)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (10 of 24) - list_services · get_service · create_web_service · create_static_site · create_cron_job · update_environment_variables · list_deploys · list_logs · get_metrics · query_render_postgres"
    - `list_services`
    - `get_service`
    - `create_web_service`
    - `create_static_site`
    - `create_cron_job`
    - `update_environment_variables`
    - `list_deploys`
    - `list_logs`
    - `get_metrics`
    - `query_render_postgres`

**Description**

Manage Render web services, background workers, cron jobs, and deploys via OAuth.


**Docs** - [https://render.com/docs/mcp-server](https://render.com/docs/mcp-server)

</div>
</div>

<div class="tcg-card tcg-card--clickable t-google" id="Google-Cloud-Run" data-tool-id="Google-Cloud-Run" data-tool-title="Google Cloud Run" markdown>
<div class="tcg-name"><span class="tcg-name__text">Google Cloud Run</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Google Cloud Run](https://cdn.simpleicons.org/googlecloud){ width="40" .tcg-favicon }</div>
<div class="tcg-type">cloud · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Deploy and manage Cloud Run services, revisions, traffic splits, and jobs. Uses Google OAuth with the cloud-platform scope.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Google · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Google (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://run.googleapis.com/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. Needs a client ID from an OAuth app you register with the vendor (`GOOGLE_CLOUD_RUN_OAUTH_CLIENT_ID`).

**Stability** - GA · **Tier** - Tier 2

**Required env** - `GOOGLE_CLOUD_RUN_OAUTH_CLIENT_ID`

**Tags** - global

**Tools** - 5 tools published by the vendor (per its [MCP docs](https://docs.cloud.google.com/run/docs/reference/mcp)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (5) - list_services · get_service · deploy_service_from_image · deploy_service_from_archive · deploy_service_from_file_contents"
    - `list_services`
    - `get_service`
    - `deploy_service_from_image`
    - `deploy_service_from_archive`
    - `deploy_service_from_file_contents`

**Description**

Deploy and manage Cloud Run services, revisions, traffic splits, and jobs. Uses Google OAuth with the cloud-platform scope.


**Docs** - [https://docs.cloud.google.com/mcp/supported-products](https://docs.cloud.google.com/mcp/supported-products)

</div>
</div>

<div class="tcg-card tcg-card--clickable t-google" id="Google-Cloud-Storage" data-tool-id="Google-Cloud-Storage" data-tool-title="Google Cloud Storage" markdown>
<div class="tcg-name"><span class="tcg-name__text">Google Cloud Storage</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Google Cloud Storage](https://cdn.simpleicons.org/googlecloud){ width="40" .tcg-favicon }</div>
<div class="tcg-type">storage · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Manage GCS buckets and objects - list, upload, download, IAM, lifecycle rules. Uses Google OAuth.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Google · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Google (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://storage.googleapis.com/storage/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. Needs a client ID from an OAuth app you register with the vendor (`GOOGLE_CLOUD_STORAGE_OAUTH_CLIENT_ID`).

**Stability** - GA · **Tier** - Tier 2

**Required env** - `GOOGLE_CLOUD_STORAGE_OAUTH_CLIENT_ID`

**Tags** - global

**Tools** - 7 tools published by the vendor (per its [MCP docs](https://docs.cloud.google.com/storage/docs/reference/mcp)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (7) - create_bucket · list_buckets · list_objects · get_object_metadata · read_object · read_text · write_text"
    - `create_bucket`
    - `list_buckets`
    - `list_objects`
    - `get_object_metadata`
    - `read_object`
    - `read_text`
    - `write_text`

**Description**

Manage GCS buckets and objects - list, upload, download, IAM, lifecycle rules. Uses Google OAuth.


**Docs** - [https://docs.cloud.google.com/mcp/supported-products](https://docs.cloud.google.com/mcp/supported-products)

</div>
</div>

<div class="tcg-card tcg-card--clickable t-google" id="BigQuery" data-tool-id="BigQuery" data-tool-title="BigQuery" markdown>
<div class="tcg-name"><span class="tcg-name__text">BigQuery</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![BigQuery](https://cdn.simpleicons.org/googlebigquery){ width="40" .tcg-favicon }</div>
<div class="tcg-type">database · global · pipeline <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Query datasets, manage tables and views, and run jobs in Google BigQuery. Google OAuth with the bigquery scope.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Google · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Google (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://bigquery.googleapis.com/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. Needs a client ID from an OAuth app you register with the vendor (`BIGQUERY_OAUTH_CLIENT_ID`).

**Stability** - GA · **Tier** - Tier 2

**Required env** - `BIGQUERY_OAUTH_CLIENT_ID`

**Tags** - global · pipeline

**Tools** - 6 tools published by the vendor (per its [MCP docs](https://docs.cloud.google.com/bigquery/docs/use-bigquery-mcp)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (6) - list_dataset_ids · list_table_ids · get_dataset_info · get_table_info · execute_sql · execute_sql_readonly"
    - `list_dataset_ids`
    - `list_table_ids`
    - `get_dataset_info`
    - `get_table_info`
    - `execute_sql`
    - `execute_sql_readonly`

**Description**

Query datasets, manage tables and views, and run jobs in Google BigQuery. Google OAuth with the bigquery scope.


**Docs** - [https://docs.cloud.google.com/mcp/supported-products](https://docs.cloud.google.com/mcp/supported-products)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Neon" data-tool-id="Neon" data-tool-title="Neon" markdown>
<div class="tcg-name"><span class="tcg-name__text">Neon</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Neon](https://cdn.simpleicons.org/neon){ width="40" .tcg-favicon }</div>
<div class="tcg-type">database · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Provision and query Neon serverless Postgres - branches, roles, schema migrations, query analysis. OAuth.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Neon · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Neon (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.neon.tech/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - global

**Tools** - 22 tools published by the vendor (per its [MCP docs](https://neon.com/docs/ai/neon-mcp-server)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (10 of 22) - list_projects · create_project · create_branch · get_connection_string · run_sql · run_sql_transaction · get_database_tables · prepare_database_migration · complete_database_migration · list_slow_queries"
    - `list_projects`
    - `create_project`
    - `create_branch`
    - `get_connection_string`
    - `run_sql`
    - `run_sql_transaction`
    - `get_database_tables`
    - `prepare_database_migration`
    - `complete_database_migration`
    - `list_slow_queries`

**Description**

Provision and query Neon serverless Postgres - branches, roles, schema migrations, query analysis. OAuth.


**Docs** - [https://neon.tech/docs/ai/neon-mcp-server](https://neon.tech/docs/ai/neon-mcp-server)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Supabase" data-tool-id="Supabase" data-tool-title="Supabase" markdown>
<div class="tcg-name"><span class="tcg-name__text">Supabase</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Supabase](https://cdn.simpleicons.org/supabase){ width="40" .tcg-favicon }</div>
<div class="tcg-type">database · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Manage Supabase projects end-to-end - Postgres queries, Auth users, Storage buckets, Edge Functions. OAuth.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Supabase · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Supabase (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.supabase.com/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - global

**Tools** - 33 tools published by the vendor (per its [MCP docs](https://supabase.com/docs/guides/getting-started/mcp)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (10 of 33) - list_projects · create_project · list_tables · apply_migration · execute_sql · get_logs · get_advisors · deploy_edge_function · create_branch · search_docs"
    - `list_projects`
    - `create_project`
    - `list_tables`
    - `apply_migration`
    - `execute_sql`
    - `get_logs`
    - `get_advisors`
    - `deploy_edge_function`
    - `create_branch`
    - `search_docs`

**Description**

Manage Supabase projects end-to-end - Postgres queries, Auth users, Storage buckets, Edge Functions. OAuth.


**Docs** - [https://supabase.com/docs/guides/getting-started/mcp](https://supabase.com/docs/guides/getting-started/mcp)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="PlanetScale" data-tool-id="PlanetScale" data-tool-title="PlanetScale" markdown>
<div class="tcg-name"><span class="tcg-name__text">PlanetScale</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![PlanetScale](https://cdn.simpleicons.org/planetscale){ width="40" .tcg-favicon }</div>
<div class="tcg-type">database · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Query PlanetScale MySQL databases, manage branches, deploy schema changes via OAuth.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; PlanetScale · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - PlanetScale (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.pscale.dev/mcp/planetscale`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - global

**Tools** - 16 tools published by the vendor (per its [MCP docs](https://planetscale.com/docs/connect/mcp)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (8 of 16) - planetscale_list_databases · planetscale_get_database · planetscale_list_branches · planetscale_get_branch_schema · planetscale_execute_read_query · planetscale_execute_write_query · planetscale_get_insights · planetscale_search_documentation"
    - `planetscale_list_databases`
    - `planetscale_get_database`
    - `planetscale_list_branches`
    - `planetscale_get_branch_schema`
    - `planetscale_execute_read_query`
    - `planetscale_execute_write_query`
    - `planetscale_get_insights`
    - `planetscale_search_documentation`

**Description**

Query PlanetScale MySQL databases, manage branches, deploy schema changes via OAuth.


**Docs** - [https://planetscale.com/docs/concepts/planetscale-mcp](https://planetscale.com/docs/concepts/planetscale-mcp)

</div>
</div>

<div class="tcg-card tcg-card--clickable t-google" id="Cloud-SQL" data-tool-id="Cloud-SQL" data-tool-title="Google Cloud SQL" markdown>
<div class="tcg-name"><span class="tcg-name__text">Google Cloud SQL</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Google Cloud SQL](https://cdn.simpleicons.org/googlecloud){ width="40" .tcg-favicon }</div>
<div class="tcg-type">database · global <span class="risk risk-l0">ga</span> <span class="rl rl-l5">L5</span></div>
<div class="tcg-body" markdown>
Administer Google Cloud SQL instances (MySQL, Postgres, SQL Server) - databases, users, backups, and queries.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Google · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Google (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://sqladmin.googleapis.com/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. Needs a client ID from an OAuth app you register with the vendor (`CLOUD_SQL_OAUTH_CLIENT_ID`).

**Stability** - GA · **Tier** - Tier 2

**Required env** - `CLOUD_SQL_OAUTH_CLIENT_ID`

**Tags** - global

**Tools** - 19 tools published by the vendor (per its [MCP docs](https://googleapis.github.io/genai-toolbox/reference/prebuilt-tools/)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools). MCP Toolbox for Databases (MySQL/Postgres/SQL Server); names below are the MySQL set.

??? note "Tools (10 of 19) - execute_sql · list_tables · list_databases · list_instances · create_instance · create_database · create_user · get_query_plan · get_system_metrics · create_backup"
    - `execute_sql`
    - `list_tables`
    - `list_databases`
    - `list_instances`
    - `create_instance`
    - `create_database`
    - `create_user`
    - `get_query_plan`
    - `get_system_metrics`
    - `create_backup`

**Description**

Administer Google Cloud SQL instances (MySQL, Postgres, SQL Server) - databases, users, backups, and queries.


**Docs** - [https://docs.cloud.google.com/mcp/supported-products](https://docs.cloud.google.com/mcp/supported-products)

</div>
</div>

<div class="tcg-card tcg-card--clickable t-google" id="Spanner" data-tool-id="Spanner" data-tool-title="Google Cloud Spanner" markdown>
<div class="tcg-name"><span class="tcg-name__text">Google Cloud Spanner</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Google Cloud Spanner](https://cdn.simpleicons.org/googlecloud){ width="40" .tcg-favicon }</div>
<div class="tcg-type">database · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Query Google Cloud Spanner instances and databases - globally distributed, strong consistency, SQL.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Google · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Google (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://spanner.googleapis.com/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. Needs a client ID from an OAuth app you register with the vendor (`SPANNER_OAUTH_CLIENT_ID`).

**Stability** - GA · **Tier** - Tier 2

**Required env** - `SPANNER_OAUTH_CLIENT_ID`

**Tags** - global

**Tools** - 11 tools published by the vendor (per its [MCP docs](https://docs.cloud.google.com/spanner/docs/reference/mcp)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (9 of 11) - list_instances · create_instance · list_databases · create_database · get_database_ddl · execute_sql · execute_sql_readonly · commit · get_operation"
    - `list_instances`
    - `create_instance`
    - `list_databases`
    - `create_database`
    - `get_database_ddl`
    - `execute_sql`
    - `execute_sql_readonly`
    - `commit`
    - `get_operation`

**Description**

Query Google Cloud Spanner instances and databases - globally distributed, strong consistency, SQL.


**Docs** - [https://docs.cloud.google.com/mcp/supported-products](https://docs.cloud.google.com/mcp/supported-products)

</div>
</div>

<div class="tcg-card tcg-card--clickable t-google" id="Firestore" data-tool-id="Firestore" data-tool-title="Google Cloud Firestore" markdown>
<div class="tcg-name"><span class="tcg-name__text">Google Cloud Firestore</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Google Cloud Firestore](https://cdn.simpleicons.org/firebase){ width="40" .tcg-favicon }</div>
<div class="tcg-type">database · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Query and manage Firestore documents, collections, composite indexes, and security rules via Google OAuth.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Google · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Google (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://firestore.googleapis.com/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. Needs a client ID from an OAuth app you register with the vendor (`FIRESTORE_OAUTH_CLIENT_ID`).

**Stability** - GA · **Tier** - Tier 2

**Required env** - `FIRESTORE_OAUTH_CLIENT_ID`

**Tags** - global

**Tools** - 8 tools published by the vendor (per its [MCP docs](https://googleapis.github.io/genai-toolbox/reference/prebuilt-tools/)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools). MCP Toolbox for Databases.

??? note "Tools (8) - get_documents · add_documents · update_document · delete_documents · list_collections · query_collection · get_rules · validate_rules"
    - `get_documents`
    - `add_documents`
    - `update_document`
    - `delete_documents`
    - `list_collections`
    - `query_collection`
    - `get_rules`
    - `validate_rules`

**Description**

Query and manage Firestore documents, collections, composite indexes, and security rules via Google OAuth.


**Docs** - [https://docs.cloud.google.com/mcp/supported-products](https://docs.cloud.google.com/mcp/supported-products)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Airtable" data-tool-id="Airtable" data-tool-title="Airtable" markdown>
<div class="tcg-name"><span class="tcg-name__text">Airtable</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Airtable](https://cdn.simpleicons.org/airtable){ width="40" .tcg-favicon }</div>
<div class="tcg-type">database · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
List bases and tables, read the schema, and search, create, and update records. Airtable's official remote MCP.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Airtable · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Airtable (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.airtable.com/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - global

**Tools** - published by the vendor and discovered live on connect; its [MCP docs](https://support.airtable.com/docs/using-the-airtable-mcp-server) don't enumerate tool names, so open the [Inspector](../mcp-server/inspector.md#tools) after Save & Connect for the live tools and their recomputed levels.

**Description**

List bases and tables, read the schema, and search, create, and update records. Airtable's official remote MCP.


**Docs** - [https://support.airtable.com/docs/using-the-airtable-mcp-server](https://support.airtable.com/docs/using-the-airtable-mcp-server)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="KOSIS" data-tool-id="KOSIS" data-tool-title="KOSIS National Statistics" markdown>
<div class="tcg-name"><span class="tcg-name__text">KOSIS National Statistics</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-chart-box-outline:</div>
<div class="tcg-type">korea · statistics <span class="risk risk-l3">preview</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Query Korea's official national statistics in natural language, straight from KOSIS. Official pilot MCP server operated by the National Data Office - 1,360+ approved statistics and 260,000+ tables (population, prices, housing, employment, OECD comparisons). No API key, read-only.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; National Data Office · T2 gov</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;None</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - National Data Office, formerly Statistics Korea (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://kosismcp2026.vercel.app`

**Endpoint** - `/api/mcp` - the entry keeps the path in the separate Endpoint field; a URL that carries the full path with Endpoint left blank works too

**Auth** - None (public pilot, read-only)

**Stability** - PREVIEW · **Tier** - Tier 2

**Required env** - -

**Tags** - korea · statistics

**Tools** - 10 read-only tools published by the pilot; keyword search, table metadata, and region-code lookups compose to <span class="rl rl-l1">L1</span>, the bulk data fetch to <span class="rl rl-l2">L2</span> - confirm the live set and recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (10) - kosis_search · kosis_local_search · kosis_item_search · kosis_validate · kosis_region_code · kosis_table_info · kosis_get_data · kosis_meta · kosis_list · kosis_indicator"
    - **`kosis_search`** - keyword search across statistical tables. <span class="rl rl-l1">L1</span>
    - **`kosis_local_search`** - keyword search tuned for regional statistics. <span class="rl rl-l1">L1</span>
    - **`kosis_item_search`** - vector search over municipal statistics items. <span class="rl rl-l1">L1</span>
    - **`kosis_validate`** - check a candidate table fits the question. <span class="rl rl-l1">L1</span>
    - **`kosis_region_code`** - map region names to per-table region codes. <span class="rl rl-l1">L1</span>
    - **`kosis_table_info`** - table structure, classification items, units, cycles. <span class="rl rl-l1">L1</span>
    - **`kosis_get_data`** - fetch actual statistics values from a table. <span class="rl rl-l2">L2</span>
    - **`kosis_meta`** - official methodology notes (purpose, legal basis, cycle). <span class="rl rl-l1">L1</span>
    - **`kosis_list`** - browse the statistics tree by topic or agency. <span class="rl rl-l1">L1</span>
    - **`kosis_indicator`** - key economic and social indicator definitions. <span class="rl rl-l1">L1</span>

**Description**

Query Korea's official national statistics in natural language, straight from KOSIS (Korean Statistical Information Service). Official pilot MCP server operated by the National Data Office: 1,360+ approved national statistics and 260,000+ statistical tables covering population, prices, housing, employment, births, regional indicators, and international (OECD) comparisons.

PILOT SERVICE (opened 2026-07-08): the endpoint URL may change and availability is not guaranteed; full service is planned for 2027.


**Docs** - [https://kosis.kr/serviceInfo/noticeDetail.do?boardIdx=2553](https://kosis.kr/serviceInfo/noticeDetail.do?boardIdx=2553)

</div>
</div>

</div>

## Workflow combinations { #combinations }

The 20 entries on this page span cloud file storage, managed databases, hosting platforms, and public statistics. They compose naturally as **data-pipeline assemblies**:

- **Analytics report → dashboard upload** - `BigQuery` (run the query) + `Google Cloud Storage` (drop the CSV) + `Cloudflare` (purge the cache so the next dashboard hit is fresh).
- **Cross-cloud DB read** - `Supabase` (Postgres-flavored) + `Neon` (serverless Postgres) + `PlanetScale` (Vitess-on-MySQL). SQL on three providers - useful for cost / latency comparisons.
- **Deploy + verify** - `Vercel` (deploy) + `Netlify` (alternative target for the same build) + `Render` (worker tier). Pick whichever matches the project, but keep all three active if you maintain mixed-host fleets.
- **Google-stack data flow** - `Google Cloud Run` (job) + `Google Cloud SQL` (transactional store) + `BigQuery` (warehouse) + `Google Cloud Storage` (artifacts). One OAuth issuer (`accounts.google.com`) covers all four.
- **OneDrive / SharePoint document ingest** - `OneDrive & SharePoint` + downstream `Notion` (Productivity page) for staging into a doc store.
- **Shared folders to a table** - `Dropbox` or `Box` (find and read the files) + `Airtable` (write one record per file). The same shape as [Tutorial 24](../../tutorials/24-documents-to-spreadsheet.md), with cloud folders instead of local ones.

## Auth & secrets { #auth-secrets }

Every entry uses OAuth 2.1 except the public KOSIS pilot, which needs no auth. The issuer is the authorization server each MCP server names in its `/.well-known/oauth-protected-resource` metadata, so the token you get is one that server accepts.

| Connection family | OAuth issuer | Extra env |
|---|---|---|
| Google Drive / Cloud Run / Cloud Storage / Cloud SQL / Cloud Spanner / Cloud Firestore / BigQuery | `https://accounts.google.com` (per-product scopes) | the product's `*_OAUTH_CLIENT_ID` (for example `BIGQUERY_OAUTH_CLIENT_ID`) |
| OneDrive & SharePoint | `https://login.microsoftonline.com/${MS_TENANT_ID}/v2.0` | `MS_TENANT_ID`, `ONEDRIVE_SHAREPOINT_OAUTH_CLIENT_ID` |
| Dropbox | `https://www.dropbox.com` | - (beta) |
| Box | `https://api.box.com` | `BOX_OAUTH_CLIENT_ID` |
| Airtable | `https://airtable.com/oauth2/v1` (records read/write and schema read scopes) | - |
| Cloudflare | `https://mcp.cloudflare.com` | - |
| Vercel | `https://vercel.com` | - |
| Netlify | Explicit endpoints on `netlify-mcp.netlify.app` (`/oauth-server/auth`, `/oauth-server/token`); its issuer ends in `/`, which issuer discovery cannot match | - |
| Heroku | `https://mcp.heroku.com` | - |
| Render | `https://api.render.com` | `RENDER_OAUTH_CLIENT_ID` |
| Neon | `https://mcp.neon.tech` | - |
| Supabase | `https://api.supabase.com` | - |
| PlanetScale | `https://api.planetscale.com` | - |
| KOSIS (public pilot) | None | Read-only; endpoint may change while in PREVIEW |

Google Cloud entries each request a specific scope - `bigquery` for BigQuery, `cloud-platform` for Cloud Run, `spanner.data` for Spanner. Spring AI Playground stores the granted refresh token under `~/spring-ai-playground/mcp/oauth-tokens/` so you don't reauthorize on every restart.

**OAuth client.** Dropbox, Airtable, Cloudflare, Vercel, Netlify, Heroku, Neon, Supabase and PlanetScale register the playground as their own client on **Save & Connect** ([automatic client registration](index.md#automatic-oauth-client)), so you only click **Authorize**. The seven Google entries, OneDrive & SharePoint, Box and Render don't offer automatic registration: register an OAuth app with the vendor and set the `*_OAUTH_CLIENT_ID` variable its card lists.

## Picking guide { #picking-guide }

| If you need... | Reach for |
|---|---|
| Hot OLAP / dataset queries | `BigQuery` |
| Transactional Postgres, serverless | `Neon` · `Supabase` |
| Transactional MySQL, sharded | `PlanetScale` |
| Document database | `Google Cloud Firestore` |
| Cheap blob store | `Google Cloud Storage` |
| Personal or team file folders | `Dropbox` · `Box` · `Google Drive` |
| A spreadsheet-like database people already edit | `Airtable` |
| File storage with versioning + ACLs | `OneDrive & SharePoint` (`MS_TENANT_ID` required) |
| Edge / CDN | `Cloudflare` |
| Static-first hosting | `Vercel` · `Netlify` |
| Container-on-managed-runtime | `Google Cloud Run` · `Render` · `Heroku` |
| Korea public statistics | `KOSIS` |


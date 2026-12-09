description: Default MCP Servers - Dev & Project Management reference: 14 preset MCP connections with transport, auth, required env, and full description per card.

# Default MCP Servers - Dev & Project Management

Code hosting, issue trackers, code-quality monitors, learning content, and local repo helpers. Mixes vendor-official remote entries (GitHub, GitLab, Linear, Atlassian Rovo, Sentry, Asana, monday.com, Azure DevOps, Microsoft Learn, Context7, Hugging Face), the community-run Korean Law MCP, and stdio entries (Git from `modelcontextprotocol/servers`, Playwright from Microsoft).

## Entries (14)

Click any card to expand the full spec inline - transport (Streamable HTTP / STDIO), authentication shape (OAuth 2.1 / API key / Bearer / none), required environment variables, vendor URL or stdio command, and the upstream docs link.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="Linear" data-tool-id="Linear" data-tool-title="Linear" markdown>
<div class="tcg-name"><span class="tcg-name__text">Linear</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Linear](https://cdn.simpleicons.org/linear){ width="40" .tcg-favicon }</div>
<div class="tcg-type">project_mgmt · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Create, query, and update Linear issues, projects, cycles, and teams. Linear's official remote MCP with OAuth 2.1.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Linear · T1 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Linear (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.linear.app/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - GA · **Tier** - Tier 1

**Required env** - -

**Tags** - global

**Tools** - published by the vendor and discovered live on connect; its [MCP docs](https://linear.app/docs/mcp) don't enumerate tool names, so open the [Inspector](../mcp-server/inspector.md#tools) after Save & Connect for the live tools and their recomputed levels.

**Description**

Create, query, and update Linear issues, projects, cycles, and teams. Linear's official remote MCP with OAuth 2.1.


**Docs** - [https://linear.app/docs/mcp](https://linear.app/docs/mcp)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Atlassian" data-tool-id="Atlassian" data-tool-title="Atlassian Rovo (Jira + Confluence)" markdown>
<div class="tcg-name"><span class="tcg-name__text">Atlassian Rovo (Jira + Confluence)</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Atlassian Rovo (Jira + Confluence)](https://cdn.simpleicons.org/atlassian){ width="40" .tcg-favicon }</div>
<div class="tcg-type">project_mgmt · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Read and update Jira issues and Confluence pages via Atlassian's official Rovo MCP. Replaces legacy /v1/sse on 2026-06-30.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Atlassian · T1 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Atlassian (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.atlassian.com/v1/mcp/authv2`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - GA · **Tier** - Tier 1

**Required env** - -

**Tags** - global

**Tools** - 68 tools published by the vendor (per its [MCP docs](https://support.atlassian.com/atlassian-rovo-mcp-server/docs/supported-tools/)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (10 of 68) - getJiraIssue · createJiraIssue · editJiraIssue · searchJiraIssuesUsingJql · transitionJiraIssue · getConfluencePage · createConfluencePage · searchConfluenceUsingCql · searchAtlassian · atlassianUserInfo"
    - `getJiraIssue`
    - `createJiraIssue`
    - `editJiraIssue`
    - `searchJiraIssuesUsingJql`
    - `transitionJiraIssue`
    - `getConfluencePage`
    - `createConfluencePage`
    - `searchConfluenceUsingCql`
    - `searchAtlassian`
    - `atlassianUserInfo`

**Description**

Read and update Jira issues and Confluence pages via Atlassian's official Rovo MCP. Replaces legacy /v1/sse on 2026-06-30.


**Docs** - [https://support.atlassian.com/atlassian-rovo-mcp-server/docs/getting-started-with-the-atlassian-remote-mcp-server/](https://support.atlassian.com/atlassian-rovo-mcp-server/docs/getting-started-with-the-atlassian-remote-mcp-server/)

</div>
</div>

<div class="tcg-card tcg-card--clickable t-github" id="GitHub" data-tool-id="GitHub" data-tool-title="GitHub" markdown>
<div class="tcg-name"><span class="tcg-name__text">GitHub</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![GitHub](https://cdn.simpleicons.org/github){ width="40" .tcg-favicon }</div>
<div class="tcg-type">dev · global <span class="risk risk-l0">ga</span> <span class="rl rl-l2">L2</span></div>
<div class="tcg-body" markdown>
Search and manage GitHub repositories, issues, pull requests, code reviews, and Actions. Sign in with OAuth or pass a personal access token (GITHUB_PERSONAL_ACCESS_TOKEN).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; GitHub · T1 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1 / PAT</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - GitHub (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://api.githubcopilot.com/mcp/`

**Auth** - OAuth 2.1 / PAT

**Auth setup** - the form opens with the PAT header `Authorization: Bearer ${GITHUB_PERSONAL_ACCESS_TOKEN}`. For [OAuth](../mcp-server/index.md#oauth-21-authorization-code) instead, remove that header, tick **Use OAuth 2.1 authorization** and enter the Client ID of your GitHub OAuth app (`GITHUB_OAUTH_CLIENT_ID`). GitHub doesn't offer automatic client registration.

**Stability** - GA · **Tier** - Tier 1

**Required env** - `GITHUB_PERSONAL_ACCESS_TOKEN` · `GITHUB_OAUTH_CLIENT_ID`

**Tags** - global

**Tools** - 108 tools published by the vendor (per its [MCP docs](https://github.com/github/github-mcp-server)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools). They span 19 toolsets.

??? note "Tools (10 of 108) - get_file_contents · create_or_update_file · push_files · search_code · list_commits · issue_read · issue_write · create_pull_request · merge_pull_request · actions_run_trigger"
    - `get_file_contents`
    - `create_or_update_file`
    - `push_files`
    - `search_code`
    - `list_commits`
    - `issue_read`
    - `issue_write`
    - `create_pull_request`
    - `merge_pull_request`
    - `actions_run_trigger`

**Description**

Search and manage GitHub repositories, issues, pull requests, code reviews, and Actions. Sign in with OAuth or pass a personal access token (GITHUB_PERSONAL_ACCESS_TOKEN).


**Docs** - [https://github.com/github/github-mcp-server](https://github.com/github/github-mcp-server)

</div>
</div>

<div class="tcg-card tcg-card--clickable t-microsoft" id="Microsoft-Learn" data-tool-id="Microsoft-Learn" data-tool-title="Microsoft Learn" markdown>
<div class="tcg-name"><span class="tcg-name__text">Microsoft Learn</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-school-outline:</div>
<div class="tcg-type">dev · global · free-tier <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Search the full Microsoft Learn documentation catalog - Azure, .NET, Windows, Power Platform, Microsoft 365 and more. No authentication required, free to use.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Microsoft · T1 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;None</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Microsoft (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://learn.microsoft.com/api/mcp`

**Auth** - None

**Stability** - GA · **Tier** - Tier 1

**Required env** - -

**Tags** - global · free-tier

**Tools** - 3 tools published by the vendor (per its [MCP docs](https://learn.microsoft.com/en-us/training/support/mcp-developer-reference)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (3) - microsoft_docs_search · microsoft_docs_fetch · microsoft_code_sample_search"
    - `microsoft_docs_search`
    - `microsoft_docs_fetch`
    - `microsoft_code_sample_search`

**Description**

Search the full Microsoft Learn documentation catalog - Azure, .NET, Windows, Power Platform, Microsoft 365 and more. No authentication required, free to use.


**Docs** - [https://learn.microsoft.com/en-us/training/support/mcp](https://learn.microsoft.com/en-us/training/support/mcp)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Sentry" data-tool-id="Sentry" data-tool-title="Sentry" markdown>
<div class="tcg-name"><span class="tcg-name__text">Sentry</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Sentry](https://cdn.simpleicons.org/sentry){ width="40" .tcg-favicon }</div>
<div class="tcg-type">dev · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Investigate Sentry issues and events across projects, query alert rules, releases, and performance data. OAuth with automatic client registration.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Sentry · T1 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Sentry (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.sentry.dev/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - GA · **Tier** - Tier 1

**Required env** - -

**Tags** - global

**Tools** - 26 tools published by the vendor (per its [MCP docs](https://github.com/getsentry/sentry-mcp)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (10 of 26) - whoami · find_projects · find_releases · search_events · search_issues · get_issue_details · update_issue · analyze_issue_with_seer · get_trace_details · search_docs"
    - `whoami`
    - `find_projects`
    - `find_releases`
    - `search_events`
    - `search_issues`
    - `get_issue_details`
    - `update_issue`
    - `analyze_issue_with_seer`
    - `get_trace_details`
    - `search_docs`

**Description**

Investigate Sentry issues and events across projects, query alert rules, releases, and performance data. OAuth with automatic client registration.


**Docs** - [https://docs.sentry.io/product/sentry-mcp/](https://docs.sentry.io/product/sentry-mcp/)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Asana" data-tool-id="Asana" data-tool-title="Asana" markdown>
<div class="tcg-name"><span class="tcg-name__text">Asana</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![Asana](https://cdn.simpleicons.org/asana){ width="40" .tcg-favicon }</div>
<div class="tcg-type">project_mgmt · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Manage Asana tasks, projects, sections, and custom fields across workspaces. Asana's official OAuth MCP (V2).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Asana · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Asana (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.asana.com/v2/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. Needs a client ID from an OAuth app you register with the vendor (`ASANA_OAUTH_CLIENT_ID`).

**Stability** - GA · **Tier** - Tier 2

**Required env** - `ASANA_OAUTH_CLIENT_ID`

**Tags** - global

**Tools** - 25 tools published by the vendor (per its [MCP docs](https://developers.asana.com/docs/mcp-tools-reference)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (10 of 25) - search_objects · get_task · get_my_tasks · search_tasks · get_project · create_tasks · update_tasks · add_comment · create_project_status_update · get_me"
    - `search_objects`
    - `get_task`
    - `get_my_tasks`
    - `search_tasks`
    - `get_project`
    - `create_tasks`
    - `update_tasks`
    - `add_comment`
    - `create_project_status_update`
    - `get_me`

**Description**

Manage Asana tasks, projects, sections, and custom fields across workspaces. Asana's official OAuth MCP (V2).


**Docs** - [https://developers.asana.com/docs/mcp](https://developers.asana.com/docs/mcp)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Monday" data-tool-id="Monday" data-tool-title="monday.com" markdown>
<div class="tcg-name"><span class="tcg-name__text">monday.com</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>:material-view-dashboard-outline:</div>
<div class="tcg-type">project_mgmt · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Read and update monday.com boards, items, columns, and updates across your workspaces. monday.com's official remote MCP.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; monday.com · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - monday.com (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.monday.com/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - global

**Tools** - published by the vendor and discovered live on connect; its [MCP docs](https://developer.monday.com/apps/docs/mondaycom-mcp-integration) don't enumerate tool names, so open the [Inspector](../mcp-server/inspector.md#tools) after Save & Connect for the live tools and their recomputed levels.

**Description**

Read and update monday.com boards, items, columns, and updates across your workspaces. monday.com's official remote MCP.


**Docs** - [https://developer.monday.com/apps/docs/mondaycom-mcp-integration](https://developer.monday.com/apps/docs/mondaycom-mcp-integration)

</div>
</div>

<div class="tcg-card tcg-card--clickable t-microsoft" id="Azure-DevOps" data-tool-id="Azure-DevOps" data-tool-title="Azure DevOps" markdown>
<div class="tcg-name"><span class="tcg-name__text">Azure DevOps</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>:material-microsoft-azure-devops:</div>
<div class="tcg-type">dev · global · preview <span class="risk risk-l3">preview</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Query and update Azure DevOps repos, work items (Boards), pipelines, and pull requests within your organization. Preview, requires AZURE_DEVOPS_ORG and the Microsoft Entra tenant ID (MS_TENANT_ID) that owns it.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Microsoft · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Microsoft (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.dev.azure.com/${AZURE_DEVOPS_ORG}`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. Needs a client ID from an OAuth app you register with the vendor (`AZURE_DEVOPS_OAUTH_CLIENT_ID`).

**Stability** - PREVIEW · **Tier** - Tier 2

**Required env** - `AZURE_DEVOPS_ORG` · `MS_TENANT_ID` · `AZURE_DEVOPS_OAUTH_CLIENT_ID`

**Tags** - global · preview

**Tools** - 10 tools published by the vendor (per its [MCP docs](https://learn.microsoft.com/en-us/azure/devops/mcp-server/remote-mcp-server)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools). Grouped dispatcher tools across repos/wit/pipelines/wiki/work/testplan toolsets.

??? note "Tools (10) - core_list_projects · wit_work_item · wit_query · repo_pull_request · repo_file · pipelines_build · pipelines_run · wiki · work · search_code"
    - `core_list_projects`
    - `wit_work_item`
    - `wit_query`
    - `repo_pull_request`
    - `repo_file`
    - `pipelines_build`
    - `pipelines_run`
    - `wiki`
    - `work`
    - `search_code`

**Description**

Query and update Azure DevOps repos, work items (Boards), pipelines, and pull requests within your organization. Preview, requires AZURE_DEVOPS_ORG and the Microsoft Entra tenant ID (MS_TENANT_ID) that owns it.


**Docs** - [https://learn.microsoft.com/en-us/azure/devops/mcp-server/remote-mcp-server](https://learn.microsoft.com/en-us/azure/devops/mcp-server/remote-mcp-server)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="GitLab" data-tool-id="GitLab" data-tool-title="GitLab" markdown>
<div class="tcg-name"><span class="tcg-name__text">GitLab</span> <span class="cost">🔐</span></div>
<div class="tcg-art" markdown>![GitLab](https://cdn.simpleicons.org/gitlab){ width="40" .tcg-favicon }</div>
<div class="tcg-type">dev · global <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Read and create GitLab issues and merge requests, search projects, and inspect pipelines on GitLab.com. GitLab's official MCP server; for a self-managed instance replace gitlab.com in the URL and issuer with your own host.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; GitLab · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;OAuth 2.1</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - GitLab (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://gitlab.com/api/v4/mcp`

**Auth** - OAuth 2.1

**OAuth 2.1** - runs the [Authorization Code flow](../mcp-server/index.md#oauth-21-authorization-code) on Save & Connect → **Authorize**. No client ID needed: Save & Connect registers the playground with the server automatically.

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - global

**Tools** - published by the vendor and discovered live on connect; its [MCP docs](https://docs.gitlab.com/user/gitlab_duo/model_context_protocol/mcp_server/) don't enumerate tool names, so open the [Inspector](../mcp-server/inspector.md#tools) after Save & Connect for the live tools and their recomputed levels.

**Description**

Read and create GitLab issues and merge requests, search projects, and inspect pipelines on GitLab.com. GitLab's official MCP server; for a self-managed instance replace gitlab.com in the URL and issuer with your own host.


**Docs** - [https://docs.gitlab.com/user/gitlab_duo/model_context_protocol/mcp_server/](https://docs.gitlab.com/user/gitlab_duo/model_context_protocol/mcp_server/)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Hugging-Face" data-tool-id="Hugging-Face" data-tool-title="Hugging Face" markdown>
<div class="tcg-name"><span class="tcg-name__text">Hugging Face</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>![Hugging Face](https://cdn.simpleicons.org/huggingface){ width="40" .tcg-favicon }</div>
<div class="tcg-type">dev · global · free-tier <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Search and inspect models, datasets, and Spaces on the Hugging Face Hub and browse their files. Hugging Face's official MCP server; these tools work without an account, and a Hugging Face token adds more (paper and documentation search, Spaces tools).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Hugging Face · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;None</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Hugging Face (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://huggingface.co/mcp`

**Auth** - None

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - global · free-tier

**Tools** - 4 tools answered `tools/list` without an account (per its [MCP docs](https://huggingface.co/docs/hub/hf-mcp-server)); signing in adds more, so confirm the live set and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (4) - hf_whoami · hub_repo_search · hub_repo_details · hf_fs"
    - `hf_whoami`
    - `hub_repo_search`
    - `hub_repo_details`
    - `hf_fs`

**Description**

Search and inspect models, datasets, and Spaces on the Hugging Face Hub and browse their files. Hugging Face's official MCP server; these tools work without an account, and a Hugging Face token adds more (paper and documentation search, Spaces tools).


**Docs** - [https://huggingface.co/docs/hub/hf-mcp-server](https://huggingface.co/docs/hub/hf-mcp-server)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Context7" data-tool-id="Context7" data-tool-title="Context7" markdown>
<div class="tcg-name"><span class="tcg-name__text">Context7</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>![Context7](https://cdn.simpleicons.org/upstash){ width="40" .tcg-favicon }</div>
<div class="tcg-type">dev · global · free-tier <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
Pull up-to-date library documentation and code examples by library name and version, designed to ground AI code generation. Free, no authentication.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Upstash · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;None</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Upstash (vendor-official)

**Transport** - Streamable HTTP

**URL** - `https://mcp.context7.com/mcp`

**Auth** - None

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - global · free-tier

**Tools** - 2 tools published by the vendor (per its [MCP docs](https://github.com/upstash/context7)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (2) - resolve-library-id · query-docs"
    - `resolve-library-id`
    - `query-docs`

**Description**

Pull up-to-date library documentation and code examples by library name and version, designed to ground AI code generation. Free, no authentication.


**Docs** - [https://github.com/upstash/context7](https://github.com/upstash/context7)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Korean-Law-MCP" data-tool-id="Korean-Law-MCP" data-tool-title="Korean Law MCP" markdown>
<div class="tcg-name"><span class="tcg-name__text">Korean Law MCP</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-scale-balance:</div>
<div class="tcg-type">dev · korea · legal <span class="risk risk-l0">ga</span> <span class="rl rl-l2">L2</span></div>
<div class="tcg-body" markdown>
Search Korean law, court precedents, Constitutional Court decisions, ordinances, and administrative rules. Wraps the Ministry of Government Legislation Open API into 93 MCP tools - citation...
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; chrisryugj · T2 community</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;None</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - chrisryugj (community-maintained)

**Transport** - Streamable HTTP

**URL** - `https://korean-law-mcp.fly.dev/mcp`

**Auth** - None

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - korea · legal

**Tools** - 93 tools published by the vendor (per its [MCP docs](https://github.com/chrisryugj/korean-law-mcp)); no static per-tool levels - the live set varies by plan / scopes / release, so confirm it and the recomputed levels on the [Inspector](../mcp-server/inspector.md#tools):

??? note "Tools (10 of 93) - search_law · get_law_text · get_article_detail · search_precedents · get_precedent_text · verify_citations · impact_map · chain_full_research · search_constitutional_decisions · discover_tools"
    - `search_law`
    - `get_law_text`
    - `get_article_detail`
    - `search_precedents`
    - `get_precedent_text`
    - `verify_citations`
    - `impact_map`
    - `chain_full_research`
    - `search_constitutional_decisions`
    - `discover_tools`

**Description**

Search Korean law, court precedents, Constitutional Court decisions, ordinances, and administrative rules. Wraps the Ministry of Government Legislation Open API into 93 MCP tools - citation verification, time-travel diff, and impact graph.

• Quick start - free remote endpoint (pre-filled below):
  https://korean-law-mcp.fly.dev/mcp

• Local STDIO install (npm):
  npm install -g korean-law-mcp
  korean-law-mcp --api-key <LAW_API_KEY>
  Get the API key at https://open.law.go.kr

Repo: https://github.com/chrisryugj/korean-law-mcp

**Docs** - [https://github.com/chrisryugj/korean-law-mcp](https://github.com/chrisryugj/korean-law-mcp)

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="Git" data-tool-id="Git" data-tool-title="Git" markdown>
<div class="tcg-name"><span class="tcg-name__text">Git</span> <span class="cost">🛠</span></div>
<div class="tcg-art" markdown>![Git](https://cdn.simpleicons.org/git){ width="40" .tcg-favicon }</div>
<div class="tcg-type">dev · global · community <span class="risk risk-l0">ga</span> <span class="rl rl-l2">L2</span></div>
<div class="tcg-body" markdown>
[macOS] Local Git repository operations - log, diff, status, blame, show. The activated form is pre-filled to run: uvx mcp-server-git --repository .
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; modelcontextprotocol/servers · T2 community</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;STDIO</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - modelcontextprotocol/servers (community-maintained)

**Transport** - STDIO

**Command** - `uvx`

**Args** - `mcp-server-git --repository .`

**OS variants** - mac · linux · win (catalog picks the entry matching the host OS automatically; every OS runs it with `uvx`).

**Auth** - STDIO

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - global · community

**Tools** - discovered on connect; this community-trust STDIO entry ships without per-tool descriptors, so each tool composes its *community* trust with a baseline action score and lands at <span class="rl rl-l3">L3 - Moderate</span> on its own connection's [Inspector](../mcp-server/inspector.md#tools) (write tools like `git_commit` only touch the local checkout):

??? abstract "Tools (12) - git_status · git_diff_unstaged · git_diff_staged · git_diff · git_commit · git_add · git_reset · git_log · git_create_branch · git_checkout · git_show · git_branch"
    - **`git_status`** - show the working-tree status. <span class="rl rl-l3">L3 - Moderate</span>
    - **`git_diff_unstaged`** - show unstaged working-directory changes. <span class="rl rl-l3">L3 - Moderate</span>
    - **`git_diff_staged`** - show changes staged for commit. <span class="rl rl-l3">L3 - Moderate</span>
    - **`git_diff`** - diff between branches or commits. <span class="rl rl-l3">L3 - Moderate</span>
    - **`git_commit`** - record staged changes to the repository. <span class="rl rl-l3">L3 - Moderate</span>
    - **`git_add`** - stage file contents. <span class="rl rl-l3">L3 - Moderate</span>
    - **`git_reset`** - unstage all staged changes. <span class="rl rl-l3">L3 - Moderate</span>
    - **`git_log`** - show commit history (optional date filtering). <span class="rl rl-l3">L3 - Moderate</span>
    - **`git_create_branch`** - create a new branch. <span class="rl rl-l3">L3 - Moderate</span>
    - **`git_checkout`** - switch branches. <span class="rl rl-l3">L3 - Moderate</span>
    - **`git_show`** - show the contents of a commit. <span class="rl rl-l3">L3 - Moderate</span>
    - **`git_branch`** - list branches (local / remote / all). <span class="rl rl-l3">L3 - Moderate</span>

**Description**

[macOS] Local Git repository operations - log, diff, status, blame, show.

Prereq: install uv on macOS.
  brew install uv

The activated form is pre-filled to run:
  uvx mcp-server-git --repository .

Note: change '.' to the absolute path of the repo you want to inspect.


**Docs** - [https://github.com/modelcontextprotocol/servers/tree/main/src/git](https://github.com/modelcontextprotocol/servers/tree/main/src/git)

</div>
</div>

<div class="tcg-card tcg-card--clickable t-microsoft" id="Playwright" data-tool-id="Playwright" data-tool-title="Playwright" markdown>
<div class="tcg-name"><span class="tcg-name__text">Playwright</span> <span class="cost">🛠</span></div>
<div class="tcg-art" markdown>:material-script-text-play-outline:</div>
<div class="tcg-type">dev · global · community <span class="risk risk-l0">ga</span> <span class="rl rl-l1">L1</span></div>
<div class="tcg-body" markdown>
[macOS] Microsoft's accessibility-snapshot browser automation - successor to the Puppeteer reference. Drives Chromium/Firefox/WebKit without screenshot vision models. The activated form is pre-filled...
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Vendor** &nbsp; Microsoft · T2 vendor</div>
<div class="tcg-stats__line" markdown>**Auth** &nbsp; &nbsp; &nbsp; &nbsp;STDIO</div>
</div>
<div class="tcg-cta">Click for transport · auth · required env · description · docs</div>
<div class="tcg-detail-template" hidden markdown>

**Vendor** - Microsoft (vendor-official)

**Transport** - STDIO

**Command** - `npx`

**Args** - `-y @playwright/mcp@latest`

**OS variants** - mac · linux · win (catalog picks the entry matching the host OS automatically; macOS / Linux use `npx`; Windows uses `npx.cmd`).

**Auth** - STDIO

**Stability** - GA · **Tier** - Tier 2

**Required env** - -

**Tags** - global · community

**Tools** - discovered on connect. The pre-filled command runs `@playwright/mcp@latest` with no `--caps` flags, so only the **core snapshot-interaction set** loads; optional groups (`vision`, `pdf`, `storage`, `network`, `devtools`, `testing`) appear only when you append the matching `--caps=` flag. As a vendor-official STDIO server it composes to <span class="rl rl-l2">L2 - Low</span> for every tool - the exact set tracks the upstream release, so confirm it live in the [Inspector](../mcp-server/inspector.md#tools):

??? abstract "Tools (core ~23) - browser_navigate · browser_click · browser_type · browser_fill_form · browser_snapshot · browser_take_screenshot · browser_evaluate · browser_tabs · ..."
    - **`browser_navigate`** / **`browser_navigate_back`** - open a URL / go back one page. <span class="rl rl-l2">L2 - Low</span>
    - **`browser_click`** · **`browser_hover`** · **`browser_drag`** · **`browser_drop`** - pointer interactions. <span class="rl rl-l2">L2 - Low</span>
    - **`browser_type`** · **`browser_press_key`** · **`browser_fill_form`** · **`browser_select_option`** - text and form entry. <span class="rl rl-l2">L2 - Low</span>
    - **`browser_file_upload`** - upload one or more files. <span class="rl rl-l2">L2 - Low</span>
    - **`browser_snapshot`** - capture the page's accessibility tree. <span class="rl rl-l2">L2 - Low</span>
    - **`browser_take_screenshot`** - screenshot the page or an element. <span class="rl rl-l2">L2 - Low</span>
    - **`browser_evaluate`** - evaluate JavaScript on the page or an element. <span class="rl rl-l2">L2 - Low</span>
    - **`browser_run_code_unsafe`** - run arbitrary Playwright code; the name carries no irreversible-verb token, so it still composes to <span class="rl rl-l2">L2 - Low</span> - treat it with the caution its name implies.
    - **`browser_console_messages`** · **`browser_network_request`** · **`browser_network_requests`** - read console output and network activity. <span class="rl rl-l2">L2 - Low</span>
    - **`browser_handle_dialog`** · **`browser_wait_for`** · **`browser_resize`** · **`browser_close`** - dialogs, waiting, viewport, page lifecycle. <span class="rl rl-l2">L2 - Low</span>
    - **`browser_tabs`** - list / open / close / select tabs. <span class="rl rl-l2">L2 - Low</span>

**Description**

[macOS] Microsoft's accessibility-snapshot browser automation - successor to the Puppeteer reference. Drives Chromium/Firefox/WebKit without screenshot vision models.

Prereq: Node.js 18+ on macOS (Homebrew, nvm, or installer). First run downloads ~300 MB browser binaries under ~/Library/Caches/ms-playwright.

The activated form is pre-filled to run:
  npx -y @playwright/mcp@latest

Optional flags:
  --browser firefox|webkit          # default chromium
  --port 8931                       # serve over HTTP instead of stdio

Security: visits arbitrary URLs as instructed by the agent - review prompts before granting net access.


**Docs** - [https://github.com/microsoft/playwright-mcp](https://github.com/microsoft/playwright-mcp)

</div>
</div>

</div>

## Workflow combinations { #combinations }

This page mixes remote DevOps surfaces with two local stdio helpers. Common combinations:

- **PR review pipeline** - `GitHub` + `Sentry` + `Linear`. The agent reads a PR, checks the latest issues in Sentry, and adds a Linear ticket if it spots a regression - all in one turn.
- **Ticket-driven coding** - `Linear` (issue body) + `Context7` (look up the right SDK fragment) + `Git` stdio (stage and commit in a local checkout). The commits stay local until you push.
- **Docs grounding for unfamiliar APIs** - `Microsoft Learn` + `Context7`. Both are free, no-auth, and explicitly designed to ground AI code generation; chain them as a fallback when GitHub README content isn't enough.
- **Headless browser automation** - `Playwright` stdio. It replaced the archived Puppeteer reference server and drives Chromium, Firefox and WebKit from accessibility snapshots.
- **Model and dataset scouting** - `Hugging Face` (search and inspect models, datasets and Spaces, no account needed) + `GitHub` (read the linked repository).
- **Legal-grounded answers (KR)** - `Korean Law MCP` as a single-source grounding service for Korean-statute lookups.

## Auth & secrets { #auth-secrets }

Mixed-auth page - OAuth for most remote vendor surfaces, no auth for Microsoft Learn, Context7, Hugging Face and Korean Law MCP, and none for the two stdio entries:

| Connection | Auth | Extra env / prereq |
|---|---|---|
| GitHub | OAuth 2.1 *or* Personal Access Token | `GITHUB_OAUTH_CLIENT_ID` for OAuth; the PAT goes in headers as `${GITHUB_PERSONAL_ACCESS_TOKEN}` |
| Linear | Linear OAuth | - |
| Atlassian Rovo (Jira + Confluence) | Atlassian OAuth | - |
| Sentry | Sentry OAuth | - |
| Asana | Asana OAuth | `ASANA_OAUTH_CLIENT_ID` |
| monday.com | monday.com OAuth | - |
| Azure DevOps | `https://login.microsoftonline.com/${MS_TENANT_ID}/v2.0` (preview) | `AZURE_DEVOPS_ORG` and `MS_TENANT_ID` for your `dev.azure.com` org and its Entra tenant, plus `AZURE_DEVOPS_OAUTH_CLIENT_ID` |
| GitLab | GitLab OAuth (`mcp` scope) | - (for a self-managed instance, change the host in the URL and issuer) |
| Microsoft Learn | None (free) | - |
| Context7 | None (free) | - |
| Hugging Face | None (free); a Hugging Face token adds tools | - |
| Korean Law MCP | None (free) | - |
| Git (stdio) | None | `uv` installed (the entry runs `uvx mcp-server-git`) |
| Playwright (stdio) | None | Node.js 18+ - first run downloads browser binaries |

**OAuth client.** Linear, Atlassian, Sentry, monday.com and GitLab register the playground as their own client on **Save & Connect** ([automatic client registration](index.md#automatic-oauth-client)), so you only click **Authorize**. GitHub, Asana and Azure DevOps don't offer automatic registration: register an OAuth app with the vendor and set `GITHUB_OAUTH_CLIENT_ID`, `ASANA_OAUTH_CLIENT_ID` or `AZURE_DEVOPS_OAUTH_CLIENT_ID` (GitHub can use a personal access token instead).

## Picking guide { #picking-guide }

| If you need... | Reach for |
|---|---|
| Code hosting + PR / Actions context | `GitHub` · `GitLab` |
| Fast, lightweight issue tracking | `Linear` |
| Boards and work management | `Asana` · `monday.com` |
| Jira / Confluence in one connection | `Atlassian Rovo` |
| Runtime error context | `Sentry` |
| Microsoft / Azure project tracking | `Azure DevOps` |
| Free, unauthenticated doc grounding | `Microsoft Learn` (MS stack) · `Context7` (everything else) |
| Local repo inspection without granting GitHub write scope | `Git` stdio |
| Browser automation | `Playwright` |
| Open models, datasets and Spaces | `Hugging Face` |
| Korean statutes / case law lookup | `Korean Law MCP` |


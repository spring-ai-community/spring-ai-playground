title: Safe Local Execution Layer for AI Agent Tools
description: Desktop app to build, test, publish and ship MCP tools, and one safety net for everything your AI uses through it - HITL approval, monitoring and audit for your tools, proxied MCP servers and AI-made changes. Tool Studio, a defense-in-depth sandbox, Risk Levels (L0-L5), Agentic Chat, RAG, Shipyard, management tools for an AI operator, and observability dashboards.

# Spring AI Playground

## Safe Local Execution Layer for AI Agent Tools

A desktop app that runs on your machine. Connect your AI once over MCP: it builds tools here and reaches other MCP servers through the app's proxy. Every tool is checked before it runs, every call is recorded, and anything that goes live, deletes or changes what is exposed waits for your approval by default.

> **No pass, no run.**

- **Build** - your AI or you write a tool; it is test-run, and only a passing tool goes live.
- **Use** - external MCP servers are proxied through the app: scored, scanned and fingerprinted; a changed tool is withheld until you accept it.
- **Ship** - what passed becomes a standalone MCP server you can run on local or remote Docker.
- **Watch** - every call shows up in the dashboards, what your AI changes lands in one audit trail, and the signals can go on to Grafana.
- **Control** - set a bearer token and your AI can do nearly all of this over MCP, while you approve each publish, delete and exposure change by default.

**AI operates, people govern.** See [Governance Controls](governance-controls.md) for every gate in one table.

> **Security scope.** The in-process sandbox is defense-in-depth for the local build-and-vet loop. It is not adversarial-grade isolation and not a gateway. To run tool code you do not trust, nest it in container or microVM isolation. See [Isolation tiers](safety-architecture.md#isolation-tiers).

<div style="text-align: center;">
  <b>An AI Ships and Runs an MCP Server - Every Risky Step Asks a Person</b><br/>
  ChatGPT works through the management tools and you approve each step; the rest of the series plays next
</div>

<div style="text-align: center;">
  <iframe width="820" height="461" style="width: 100%; max-width: 820px; height: auto; aspect-ratio: 16 / 9; border: 0;"
          src="https://www.youtube-nocookie.com/embed/uz2kNthufyQ?list=PLfizCrbCZK9k"
          title="An AI Ships and Runs an MCP Server - Every Risky Step Asks a Person"
          allow="accelerometer; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share"
          referrerpolicy="strict-origin-when-cross-origin" allowfullscreen></iframe>
  <p><a href="https://youtu.be/dR6XRs2-nEY" target="_blank" rel="noopener">30-second trailer</a> · <a href="https://www.youtube.com/playlist?list=PLfizCrbCZK9k" target="_blank" rel="noopener">Watch the full demo series on YouTube</a></p>
</div>

## :material-rocket-launch: Quick Start

The recommended default is the desktop app distributed from GitHub Releases.

Spring AI Playground is a standalone desktop app, so you can install it and start building MCP tools without setting up a Java project, Docker environment, or source build first.

### 1. Download the Desktop App

Pick the installer for your platform. Each link resolves to the latest published release automatically.

<div class="dl-social">
  <details id="dl-stats" class="dl-stats" hidden>
    <summary class="dl-stats__summary"><span id="dl-stats-total"></span></summary>
    <ul id="dl-stats-list" class="dl-stats__list"></ul>
  </details>
  <span class="dl-social__note">"a very interesting project indeed" - <a href="https://spring.io/blog/2026/06/02/this-week-in-spring-june-2-2026/">Josh Long, This Week in Spring</a></span>
</div>

<div class="dl-picker" id="dl-picker">
  <span class="dl-picker__sep" id="dl-picker-sep">Choose your platform</span>
  <a id="win-x64" class="dl-opt" href="https://github.com/spring-ai-community/spring-ai-playground/releases/latest" data-pattern="win-x64.exe" data-label="Windows (NSIS, x64)" data-os="Windows" rel="noopener"><svg class="dl-opt__icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 3v12"/><path d="m6 11 6 6 6-6"/><path d="M5 21h14"/></svg><span class="dl-opt__label">Windows x64 (.exe)</span></a>
  <a id="mac-arm64" class="dl-opt" href="https://github.com/spring-ai-community/spring-ai-playground/releases/latest" data-pattern="mac-arm64.dmg" data-label="macOS (Apple Silicon)" data-os="macOS (Apple Silicon)" rel="noopener"><svg class="dl-opt__icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 3v12"/><path d="m6 11 6 6 6-6"/><path d="M5 21h14"/></svg><span class="dl-opt__label">macOS Apple Silicon (.dmg)</span></a>
  <a id="mac-x64" class="dl-opt" href="https://github.com/spring-ai-community/spring-ai-playground/releases/latest" data-pattern="mac-x64.dmg" data-label="macOS (Intel)" data-os="macOS (Intel)" rel="noopener"><svg class="dl-opt__icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 3v12"/><path d="m6 11 6 6 6-6"/><path d="M5 21h14"/></svg><span class="dl-opt__label">macOS Intel (.dmg)</span></a>
  <a id="linux-deb" class="dl-opt" href="https://github.com/spring-ai-community/spring-ai-playground/releases/latest" data-pattern="linux-amd64.deb" data-label="Linux (DEB, amd64)" data-os="Linux (.deb)" rel="noopener"><svg class="dl-opt__icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 3v12"/><path d="m6 11 6 6 6-6"/><path d="M5 21h14"/></svg><span class="dl-opt__label">Linux .deb (amd64)</span></a>
  <a id="linux-rpm" class="dl-opt" href="https://github.com/spring-ai-community/spring-ai-playground/releases/latest" data-pattern="linux-x86_64.rpm" data-label="Linux (RPM, x86_64)" data-os="Linux (.rpm)" rel="noopener"><svg class="dl-opt__icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 3v12"/><path d="m6 11 6 6 6-6"/><path d="M5 21h14"/></svg><span class="dl-opt__label">Linux .rpm (x86_64)</span></a>
</div>

<p id="dl-resolved" class="dl-resolved-version" hidden></p>

<div id="dl-confirm" class="dl-confirm-overlay" hidden role="dialog" aria-modal="true" aria-labelledby="dl-confirm-title">
  <div class="dl-confirm-modal" role="document">
    <button id="dl-confirm-close" class="dl-confirm__close" type="button" aria-label="Close">&times;</button>
    <div class="dl-confirm__header">
      <span class="dl-confirm__icon" aria-hidden="true">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3v12"/><path d="m6 11 6 6 6-6"/><path d="M5 21h14"/></svg>
      </span>
      <div class="dl-confirm__heading">
        <h4 id="dl-confirm-title" class="dl-confirm__title">Confirm download</h4>
        <p class="dl-confirm__platform"><span id="dl-confirm-label"></span></p>
      </div>
    </div>
    <dl class="dl-confirm__body">
      <div class="dl-confirm__row">
        <dt class="dl-confirm__row-label">File</dt>
        <dd class="dl-confirm__row-value">
          <code id="dl-confirm-filename"></code>
          <span id="dl-confirm-message" class="dl-confirm__message" hidden></span>
        </dd>
      </div>
      <div class="dl-confirm__row">
        <dt class="dl-confirm__row-label">Size</dt>
        <dd class="dl-confirm__row-value" id="dl-confirm-size">&mdash;</dd>
      </div>
      <div class="dl-confirm__row">
        <dt class="dl-confirm__row-label">Save to</dt>
        <dd class="dl-confirm__row-value dl-confirm__saveto">
          <span id="dl-confirm-saveto-path" class="dl-confirm__saveto-path">Downloads folder</span>
          <span class="dl-confirm__saveto-hint">(set by your browser)</span>
        </dd>
      </div>
    </dl>
    <div class="dl-confirm__actions">
      <a id="dl-confirm-go" class="download-button download-button--primary" href="#" rel="noopener">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 5v14"/><path d="m19 12-7 7-7-7"/></svg>
        <span id="dl-confirm-go-label">Download</span>
      </a>
      <button id="dl-confirm-cancel" class="download-button download-button--ghost" type="button">Cancel</button>
    </div>
  </div>
</div>

<noscript>

JavaScript is disabled in your browser, so the buttons above link to the
[latest release page](https://github.com/spring-ai-community/spring-ai-playground/releases/latest).
Pick the asset that matches your platform.

</noscript>

<script>
(function () {
  const REPO = 'spring-ai-community/spring-ai-playground';
  const FALLBACK = `https://github.com/${REPO}/releases/latest`;
  const buttons = Array.from(document.querySelectorAll('a[data-pattern]'));
  if (buttons.length === 0) return;

  // Promote the visitor's platform to a single filled button and leave the rest
  // as quiet alternates. macOS cannot report its architecture, so Apple Silicon
  // is promoted and the Intel build is ordered first among the alternates.
  (function promotePlatform() {
    const picker = document.getElementById('dl-picker');
    const separator = document.getElementById('dl-picker-sep');
    if (!picker) return;
    const ua = navigator.userAgent || '';
    let primaryId = null;
    if (/Windows/i.test(ua)) primaryId = 'win-x64';
    else if (/Mac/i.test(ua)) primaryId = 'mac-arm64';
    else if (/Linux/i.test(ua) && !/Android/i.test(ua)) primaryId = 'linux-deb';
    const primary = primaryId ? document.getElementById(primaryId) : null;
    if (!primary) return;
    primary.classList.add('dl-opt--primary');
    const label = primary.querySelector('.dl-opt__label');
    if (label) label.textContent = 'Download for ' + primary.dataset.os;
    if (primaryId === 'mac-arm64') picker.classList.add('dl-picker--mac');
    if (separator) {
      separator.textContent = primaryId === 'mac-arm64'
        ? 'Using an Intel Mac, or another platform?'
        : 'Other platforms';
    }
  })();

  const confirmEl = document.getElementById('dl-confirm');
  const confirmLabel = document.getElementById('dl-confirm-label');
  const confirmFilename = document.getElementById('dl-confirm-filename');
  const confirmMessage = document.getElementById('dl-confirm-message');
  const confirmSize = document.getElementById('dl-confirm-size');
  const confirmSavetoPath = document.getElementById('dl-confirm-saveto-path');
  const confirmGo = document.getElementById('dl-confirm-go');
  const confirmGoLabel = document.getElementById('dl-confirm-go-label');
  const confirmGoSvg = confirmGo ? confirmGo.querySelector('svg') : null;
  const confirmCancel = document.getElementById('dl-confirm-cancel');
  const confirmClose = document.getElementById('dl-confirm-close');
  let lastTrigger = null;

  // Show the typical default download path for this OS (informational only).
  if (confirmSavetoPath) {
    const ua = navigator.userAgent || '';
    if (/Mac/i.test(ua)) confirmSavetoPath.textContent = '~/Downloads';
    else if (/Win/i.test(ua)) confirmSavetoPath.textContent = '%USERPROFILE%\\Downloads';
    else if (/Linux/i.test(ua)) confirmSavetoPath.textContent = '~/Downloads';
  }

  function formatBytes(bytes) {
    if (!bytes || bytes <= 0) return null;
    const units = ['B', 'KB', 'MB', 'GB'];
    let i = 0;
    let n = bytes;
    while (n >= 1024 && i < units.length - 1) {
      n /= 1024;
      i++;
    }
    return `${n.toFixed(n >= 10 || i === 0 ? 0 : 1)} ${units[i]}`;
  }

  function showConfirm(button) {
    if (!confirmEl) return;
    const isUnresolved = button.classList.contains('download-badge--unresolved');
    confirmLabel.textContent = button.dataset.label || button.textContent.trim();
    if (isUnresolved) {
      confirmFilename.hidden = true;
      confirmFilename.textContent = '';
      confirmMessage.hidden = false;
      confirmMessage.textContent = 'No matching asset in the latest release.';
    } else {
      confirmMessage.hidden = true;
      confirmFilename.hidden = false;
      confirmFilename.textContent = button.dataset.resolved || '';
    }
    confirmSize.textContent = (!isUnresolved && button.dataset.size) ? button.dataset.size : '-';
    confirmGo.href = button.href;
    if (confirmGoLabel) {
      confirmGoLabel.textContent = isUnresolved ? 'Open Releases page' : 'Download';
    }
    if (confirmGoSvg) {
      confirmGoSvg.style.display = isUnresolved ? 'none' : '';
    }
    if (!isUnresolved && button.dataset.resolved) {
      confirmGo.setAttribute('download', button.dataset.resolved);
    } else {
      confirmGo.removeAttribute('download');
    }
    lastTrigger = button;
    confirmEl.hidden = false;
    document.body.classList.add('dl-confirm-open');
    requestAnimationFrame(() => {
      if (confirmClose && typeof confirmClose.focus === 'function') confirmClose.focus();
    });
  }

  function hideConfirm() {
    if (!confirmEl || confirmEl.hidden) return;
    confirmEl.hidden = true;
    document.body.classList.remove('dl-confirm-open');
    if (lastTrigger && typeof lastTrigger.focus === 'function') {
      try { lastTrigger.focus(); } catch (_) {}
    }
    lastTrigger = null;
  }

  function attachClickHandlers() {
    buttons.forEach((button) => {
      button.addEventListener('click', (event) => {
        // Always intercept: resolved → confirm filename + size,
        // unresolved → friendly message with "Open Releases page".
        event.preventDefault();
        showConfirm(button);
      });
    });
  }

  if (confirmCancel) {
    confirmCancel.addEventListener('click', hideConfirm);
  }
  if (confirmClose) {
    confirmClose.addEventListener('click', hideConfirm);
  }
  if (confirmGo) {
    // Let the browser proceed with the link, then dismiss the modal
    confirmGo.addEventListener('click', () => setTimeout(hideConfirm, 0));
  }
  // Click on the overlay (outside the modal box) closes the modal
  if (confirmEl) {
    confirmEl.addEventListener('click', (event) => {
      if (event.target === confirmEl) hideConfirm();
    });
  }
  // Escape key closes the modal
  document.addEventListener('keydown', (event) => {
    if (event.key === 'Escape' && confirmEl && !confirmEl.hidden) {
      hideConfirm();
    }
  });

  fetch(`https://api.github.com/repos/${REPO}/releases/latest`, {
    headers: { Accept: 'application/vnd.github+json' }
  })
    .then((response) => response.ok ? response.json() : Promise.reject(new Error(`HTTP ${response.status}`)))
    .then((release) => {
      const assets = release.assets || [];
      // Defensive filter: only consider assets whose filename also contains
      // the release tag's version. Without this, a release whose draft was
      // polluted with older-version assets (the way `0.2.0-M4-*.dmg` lived
      // inside the `v0.2.0-M5` draft) would let `find()` return the older
      // file just because it appeared first in upload order.
      const releaseVersion = (release.tag_name || '').replace(/^v/, '');
      buttons.forEach((button) => {
        const pattern = button.dataset.pattern;
        const asset = assets.find((a) =>
          a.name &&
          a.name.endsWith(pattern) &&
          (!releaseVersion || a.name.includes(releaseVersion))
        );
        if (asset) {
          button.href = asset.browser_download_url;
          button.dataset.resolved = asset.name;
          const formatted = formatBytes(asset.size);
          if (formatted) button.dataset.size = formatted;
        } else {
          button.href = FALLBACK;
          button.classList.add('download-badge--unresolved');
        }
      });
      const tag = release.tag_name || release.name;
      if (tag) {
        const note = document.getElementById('dl-resolved');
        if (note) {
          note.textContent = `Latest release: ${tag}`;
          note.hidden = false;
        }
      }
      attachClickHandlers();
      autoOpenFromHash();
    })
    .catch(() => {
      buttons.forEach((button) => {
        button.href = FALLBACK;
        button.classList.add('download-badge--unresolved');
      });
      attachClickHandlers();
      autoOpenFromHash();
    });

  function autoOpenFromHash() {
    const hash = (window.location.hash || '').replace(/^#/, '');
    if (!hash) return;
    const picker = document.getElementById('dl-picker');
    const wantsPicker = hash === 'dl-picker' || hash === 'download';
    const target = wantsPicker
      ? document.querySelector('.dl-opt--primary')
      : buttons.find((b) => b.id === hash);
    if (!target) {
      if (wantsPicker && picker) picker.scrollIntoView({ behavior: 'smooth', block: 'center' });
      return;
    }
    target.scrollIntoView({ behavior: 'smooth', block: 'center' });
    showConfirm(target);
  }
})();
</script>

Or browse all available assets on the [Releases page](https://github.com/spring-ai-community/spring-ai-playground/releases). Need [verification info](getting-started/index.md#verify-your-download)?

### 2. Install and Launch

Install the package the same way you would for a normal desktop application, then launch **Spring AI Playground** from your applications menu. The desktop app bundles the backend runtime with a launcher for provider templates, YAML overrides, secrets and one-click launch, so there is no Docker or server to set up.

??? warning "macOS, Windows or Linux blocks the installer?"

    **macOS**

    Gatekeeper may block the install flow in two places:

    - When you open the downloaded DMG, macOS may show a warning such as "cannot be opened because the developer cannot be verified." If you trust the release source, go to **System Settings > Privacy & Security** and click **Open Anyway**.
    - After copying the app into **Applications**, macOS may block the first app launch again. If that happens, open the app once, then return to **System Settings > Privacy & Security** and click **Open Anyway**.

    If the app still doesn't open because it remains quarantined, and you trust the app, one practical workaround is:

    ```bash
    xattr -dr com.apple.quarantine "/Applications/Spring AI Playground.app"
    ```

    **Windows**

    The most common warning appears when you run the downloaded installer (`.exe`).

    If Microsoft Defender SmartScreen shows a warning such as "Windows protected your PC" or says the app is unrecognized:

    - Click **More info**
    - Then click **Run anyway**

    **Linux**

    Separate Gatekeeper- or SmartScreen-style reputation warnings are uncommon. When installing the `.deb` or `.rpm` package, you usually only need to complete the normal package-install confirmation steps.

    For more detailed platform guidance and first-launch configuration screens, see [Getting Started](getting-started/index.md).

??? info "The first-launch configuration screen"

    <div style="text-align: center;">
      <b>First-Launch Configuration Screen</b><br/>
      The configuration editor stacks every card on one scrollable screen - numbered top to bottom below
    </div>

    <div style="text-align: center;">
      <a href="assets/images/launcher-first-launch.png">
        <img src="assets/images/launcher-first-launch.png" width="600" alt="Spring AI Playground first-launch configuration screen with numbered markers 1 to 8 from top to bottom - 1 Current Config and Setup Notes, 2 Spring AI Playground Config, 3 Ollama Startup, 4 Local Speech-to-Text, 5 Default MCP Tools, 6 Environment Variables, 7 JVM Settings, 8 the Save and Launch action bar"/>
      </a>
    </div>

    The markers run top to bottom, and each card has a detailed step in the [Desktop App configuration walkthrough](getting-started/desktop.md#desktop-configuration-walkthrough):

    1. **Current Config and Setup Notes** - explains the selected setting before you edit it ([details](getting-started/desktop.md#1-read-the-setup-notes-first))
    2. **Spring AI Playground Config** - pick the provider type, choose a saved setting, and edit the override YAML ([details](getting-started/desktop.md#2-choose-a-config-type))
    3. **Ollama Startup** - Ollama endpoint, install / connection status, and the configured models ([details](getting-started/desktop.md#6-understand-the-ollama-startup-card))
    4. **Local Speech-to-Text** - opt in to on-device voice input and download a Whisper model ([details](getting-started/desktop.md#local-speech-to-text-whisper))
    5. **Default MCP Tools** - choose which preset of built-in tools the MCP server exposes at boot ([details](getting-started/desktop.md#8-pick-your-default-mcp-tools))
    6. **Environment Variables** - API keys and tool secrets, encrypted by your OS keychain ([details](getting-started/desktop.md#9-use-environment-variables-for-keys-and-secrets))
    7. **JVM Settings** - optional launch-time JVM options and application args ([details](getting-started/desktop.md#10-set-jvm-and-app-args-only-when-needed))
    8. **Save and Launch action bar** - Export, Import, Factory Reset, Save, and Save and Launch ([details](getting-started/desktop.md#4-save-clone-delete-or-reset-settings))

??? info "The Ollama model manager"

    <div style="text-align: center;">
      <b>Ollama Model Manager</b><br/>
      Review recommended models, search exact Ollama names on ollama.com, and manage downloaded models
    </div>

    <div style="text-align: center;">
      <a href="assets/images/launcher-ollama-config.png">
        <img src="assets/images/launcher-ollama-config.png" width="600" alt="Spring AI Playground Ollama model manager - status bar, download queue, and recommended and downloaded MLX models"/>
      </a>
    </div>

    The model manager opens from the Ollama Startup card; see [Download and Manage Ollama Models](getting-started/desktop.md#7-download-and-manage-ollama-models) for the full walkthrough, including how to copy an exact model name from ollama.com.

??? note "Prefer Docker? Run the same app in a container"

    By default the container behaves like the desktop / source app - Vaadin web UI on `http://localhost:8282` and a `streamable-http` MCP server in the same process. To use it as a stdio MCP server for Claude Desktop and other MCP clients instead, add `-e SPRING_PROFILES_INCLUDE=mcp-stdio` (see the [Docker section in Alternative Runtimes](getting-started/alternative-runtimes.md#docker)).

    ```bash
    docker run -d -p 8282:8282 --name spring-ai-playground \
      -e SPRING_AI_OLLAMA_BASE_URL=http://host.docker.internal:11434 \
      -v spring-ai-playground:/root \
      --restart unless-stopped \
      ghcr.io/spring-ai-community/spring-ai-playground:latest
    ```

    Then open `http://localhost:8282`.

## :material-sitemap-outline: How it all connects { #how-it-all-connects }

Read the picture top to bottom: tools come in, pass the safety gate, and only then reach your AI, your chat or a server you ship.

![Spring AI Playground architecture - tools you build, default tools and tools proxied from external MCP servers pass one safety gate, where you approve; then they reach your AI clients over /mcp, Agentic Chat, or your own MCP servers that Shipyard runs in Docker; calls and changes are recorded and can go to your monitoring over OTLP; local-first models and your documents sit below](assets/images/integration-architecture.svg){ loading=lazy }

- **Tools come in** from [Tool Studio](features/tool-studio/index.md), the built-in library, and external MCP servers [proxied](features/mcp-server/proxy.md) through the app.
- **The gate decides.** A tool is checked before an agent can call it, and by default a publish, a delete or an exposure change waits for your approval ([AI Agent Tool Safety](safety-architecture.md)).
- **What passed goes out** to your AI clients at `/mcp` (Claude Desktop through the `mcp-stdio` profile), to [Agentic Chat](features/agentic-chat/index.md), or through [Shipyard](features/mcp-server/index.md#shipyard) as an MCP server of its own.
- **Your AI can operate the app too**, through the `saip_*` [management tools](features/mcp-server/management-tools.md) on the same `/mcp`, behind the same gate.
- **Calls and changes stay on record** in [Observability](features/observability/index.md), and the signals can go on to Grafana or any OTLP tool.

Models run local-first: Ollama by default, OpenAI and OpenAI-compatible runtimes optional.

## :material-star-outline: Key Features { #key-features }

**Safety gate**

- **No pass, no run** - a new tool stays a draft until its test run passes; only then can an agent call it. [Governance Controls](governance-controls.md)
- **Sandbox and Risk Level** - tools you build run in a locked-down JavaScript sandbox, and every tool shows how far it can reach, from L0 to L5. [Tool safety](safety-architecture.md)
- **Human approval** - a tool you mark stops and asks you before each call, in the app's chat and in your AI client. [Human-in-the-Loop](features/human-in-the-loop.md)
- **Secrets and access** - API keys stay in the desktop app's secret storage or environment variables and are masked in logs, and a bearer token can lock `/mcp`. [Keys and secrets](getting-started/desktop.md#9-use-environment-variables-for-keys-and-secrets) · [Bearer token](getting-started/external-connections.md#bearer-token)

**Tools and MCP**

- **MCP Server Proxy** - put tools from many external MCP servers behind one `/mcp`. Each is risk-scored, scanned for hidden instructions and logged, and one that changes is withheld until you accept it. [MCP Proxy](features/mcp-server/proxy.md)
- **Built-in MCP server** - connect Claude, ChatGPT, Cursor or any MCP client once and it gets every tool you expose. [Add to AI](getting-started/external-connections.md#add-to-ai)
- **External MCP servers** - start from 61 preset MCP server connections or search the official MCP Registry; many need only a sign-in. [Catalog](features/default-mcp-catalog/index.md) · [Registry search](features/mcp-server/registry.md)
- **MCP Inspector** - call the tools, read the resources and try the prompts of any connected server. When a server asks a question or sends a sign-in link, you answer it in a dialog, here or in chat. [MCP Inspector](features/mcp-server/inspector.md)
- **Tool Studio** - write a tool in JavaScript, test it and publish it without a restart. [Tool Studio](features/tool-studio/index.md)
- **247 pre-loaded default tools** - files, web, GitHub, data, Korean services and more. [Default tools](features/default-tools/index.md)

**Chat and knowledge**

- **Agentic Chat** - use tools, documents, images and voice in one chat, with ready-made prompts and cards you review before acting. [Agentic Chat](features/agentic-chat/index.md)
- **RAG you can inspect** - index your documents, build a retrieval pipeline and see every stage, query and score. [Vector Database and RAG](features/vector-database.md)
- **Your choice of model** - Ollama by default, OpenAI or any OpenAI-compatible server if you prefer. [Model providers](getting-started/external-connections.md#connect-model-providers)

**Ship, operate and monitor**

- **Shipyard** - turn tools, proxied tools and knowledge into a standalone MCP server, run it on local or remote Docker and open its console from the app. [Shipyard](features/mcp-server/index.md#shipyard)
- **Headless or model-free** - run the app as a plain MCP server, with no screens or no model at all. [Configuration](getting-started/configuration.md)
- **Your AI runs the app** - it writes tools, adds MCP servers, builds knowledge and ships servers over MCP; by default you approve each publish, delete and exposure change. [Management tools](features/mcp-server/management-tools.md)
- **Observability** - fourteen built-in dashboards show every chat, tool call and MCP call down to its trace, and an audit trail keeps what your AI changed. [Observability](features/observability/index.md)
- **Fleet monitoring** - the app and every server it ships can send OpenTelemetry signals to one place; start the Grafana setup in the repository and the dashboards are already there. [GenAI Monitoring Reference Architecture](genai-monitoring-architecture.md) · [Tutorial 26](tutorials/26-watch-the-fleet-in-grafana.md)

Every feature in detail: [Features](features/index.md) · [Tutorials](tutorials/index.md)

## :material-format-quote-close: Mentions and Coverage

**[Introducing the Spring AI Community GitHub Organization](https://spring.io/blog/2025/10/07/spring-ai-community-announcement/)** - spring.io, October 7, 2025. Listed under Incubating Projects:

> Spring AI Playground - Self-hosted web UI for AI experimentation and testing, enabling developers to explore Spring AI capabilities interactively. Led by Jemin Huh.

**[This Week in Spring - June 2nd, 2026](https://spring.io/blog/2026/06/02/this-week-in-spring-june-2-2026/)** - spring.io, June 2, 2026. Josh Long in the weekly Spring ecosystem roundup:

> the Spring AI Playground seems like a *very* interesting project indeed

**[Client-Side Tool Risk Gating for MCP Hosts](https://owasp.org/www-project-mcp-top-10/2025/recommended-controls/Client-Side-Tool-Risk-Gating)** - OWASP MCP Top 10, merged July 29, 2026. Contributed from this project and accepted as a recommended control, written vendor-neutrally as a host-side pattern, with Spring AI Playground cited as its open-source reference implementation.

**[The Complete Guide to AI Agent Development with Spring AI 2.0](https://jm-lab.github.io/spring-ai-agent-book/)** - Wikibooks, September 17, 2026, in Korean, written by this project's lead maintainer. Its [Spring AI Playground appendix](https://jm-lab.github.io/spring-ai-agent-book/appendix/23-spring-ai-playground/) introduces the app and connects the book's MCP servers to it; the companion site is free in English and Korean, and the [book](https://wikibook.co.kr/springai-agents/) itself is in Korean.

Also carried on the [Spring AI Community project page](https://springaicommunity.mintlify.app/projects/incubating/spring-ai-playground) with the Incubating badge, and listed under UI Clients in [awesome-spring-ai](https://github.com/spring-ai-community/awesome-spring-ai). The full record of coverage and ecosystem listings lives on the [Mentions](mentions.md) page.

## :material-flash: What used to take an afternoon - already wired in

Installing an external MCP server normally means cloning a repo, installing the right runtime, registering an OAuth app, exporting tokens, and restarting your host. The 61 preset servers come with the address, the sign-in settings and the risk level already filled in: many need only a sign-in, and the rest name the key or the OAuth app they need. The 247 default tools ship in the same box. Every tool carries a visible **Risk Level (L0-L5)** - the sandbox, Local Pass, `${ENV_VAR}` substitution, and SecretMasking handle the rest.

### Built-in tools - call from chat the moment you launch

<div class="tcg-grid--home" markdown>

<div class="tcg-card--home" markdown>
<a class="tcg-stretched-link" href="features/default-tools/web-research/#getWeather" aria-label="Open getWeather"></a>
<span class="tcg-home-icon">:material-weather-partly-cloudy:</span>
<span class="tcg-home-name">getWeather</span>
<span class="tcg-home-pill risk-l3">L3</span>
</div>

<div class="tcg-card--home" markdown>
<a class="tcg-stretched-link" href="features/default-tools/web-research/#searchWikipedia" aria-label="Open searchWikipedia"></a>
<span class="tcg-home-icon">:material-book-search-outline:</span>
<span class="tcg-home-name">searchWikipedia</span>
<span class="tcg-home-pill risk-l3">L3</span>
</div>

<div class="tcg-card--home" markdown>
<a class="tcg-stretched-link" href="features/default-tools/web-research/#extractPageContent" aria-label="Open extractPageContent"></a>
<span class="tcg-home-icon">:material-text-box-search-outline:</span>
<span class="tcg-home-name">extractPageContent</span>
<span class="tcg-home-pill risk-l3">L3</span>
</div>

<div class="tcg-card--home" markdown>
<a class="tcg-stretched-link" href="features/default-tools/data-math-time/#getCurrentTime" aria-label="Open getCurrentTime"></a>
<span class="tcg-home-icon">:material-clock-outline:</span>
<span class="tcg-home-name">getCurrentTime</span>
<span class="tcg-home-pill risk-l0">L0</span>
</div>

<div class="tcg-card--home" markdown>
<a class="tcg-stretched-link" href="features/default-tools/security/#hash" aria-label="Open hash"></a>
<span class="tcg-home-icon">:material-shield-key-outline:</span>
<span class="tcg-home-name">hash (SHA-256)</span>
<span class="tcg-home-pill risk-l0">L0</span>
</div>

<div class="tcg-card--home" markdown>
<a class="tcg-stretched-link" href="features/default-tools/files/#writeTextFile" aria-label="Open writeTextFile"></a>
<span class="tcg-home-icon">:material-file-edit-outline:</span>
<span class="tcg-home-name">writeTextFile</span>
<span class="tcg-home-pill risk-l4">L4</span>
</div>

</div>

<p class="home-spotlight-cta">→ <a href="features/default-tools/">Browse all 247 default tools</a> across Files & Documents (44) · Web & Research (46) · Developer (28) · Data, Math & Time (53) · Security & Crypto (17) · Visualization & Cards (22) · Agent (11) · Korea (26).</p>

### External MCP - pick one in the sidebar, sign in or fill `${ENV_VAR}`

<div class="tcg-grid--home" markdown>

<div class="tcg-card--home t-google" markdown>
<a class="tcg-stretched-link" href="features/default-mcp-catalog/productivity/#Gmail" aria-label="Open Gmail"></a>
<span class="tcg-home-icon">![Gmail](https://cdn.simpleicons.org/gmail){ width="20" }</span>
<span class="tcg-home-name">Gmail</span>
<span class="tcg-home-oauth" title="OAuth 2.1">🔐</span>
</div>

<div class="tcg-card--home t-slack" markdown>
<a class="tcg-stretched-link" href="features/default-mcp-catalog/productivity/#Slack" aria-label="Open Slack"></a>
<span class="tcg-home-icon">:material-slack:</span>
<span class="tcg-home-name">Slack</span>
<span class="tcg-home-oauth" title="OAuth 2.1">🔐</span>
</div>

<div class="tcg-card--home t-github" markdown>
<a class="tcg-stretched-link" href="features/default-mcp-catalog/dev/#GitHub" aria-label="Open GitHub"></a>
<span class="tcg-home-icon">![GitHub](https://cdn.simpleicons.org/github){ width="20" }</span>
<span class="tcg-home-name">GitHub</span>
<span class="tcg-home-oauth" title="OAuth 2.1 / PAT">🔐</span>
</div>

<div class="tcg-card--home" markdown>
<a class="tcg-stretched-link" href="features/default-mcp-catalog/productivity/#Notion" aria-label="Open Notion"></a>
<span class="tcg-home-icon">![Notion](https://cdn.simpleicons.org/notion){ width="20" }</span>
<span class="tcg-home-name">Notion</span>
<span class="tcg-home-oauth" title="OAuth 2.1">🔐</span>
</div>

<div class="tcg-card--home t-google" markdown>
<a class="tcg-stretched-link" href="features/default-mcp-catalog/data-cloud/#BigQuery" aria-label="Open BigQuery"></a>
<span class="tcg-home-icon">![BigQuery](https://cdn.simpleicons.org/googlebigquery){ width="20" }</span>
<span class="tcg-home-name">BigQuery</span>
<span class="tcg-home-oauth" title="OAuth 2.1">🔐</span>
</div>

<div class="tcg-card--home" markdown>
<a class="tcg-stretched-link" href="features/default-mcp-catalog/business/#Stripe" aria-label="Open Stripe"></a>
<span class="tcg-home-icon">![Stripe](https://cdn.simpleicons.org/stripe){ width="20" }</span>
<span class="tcg-home-name">Stripe</span>
<span class="tcg-home-pill risk-l1">L1</span>
<span class="tcg-home-oauth" title="OAuth 2.1">🔐</span>
</div>

</div>

<p class="home-spotlight-cta">→ <a href="features/default-mcp-catalog/">Browse all 61 preset MCP connections</a> across Productivity & Communication (8) · Dev & Project Management (14) · Data & Cloud (20) · Business (11) · Search (6) · Examples (2). New to this surface? Walk through <a href="tutorials/9-mcp-everything/">Tutorial 9 - MCP Everything: All 8 Primitives in One Walkthrough</a>.</p>

## :material-lightbulb-on-outline: Why This Project Exists

As AI agents start calling real tools, what matters is no longer just the model's answer - it is which tool runs, what it can reach, whether it was tested, and whether you can see what it did afterward. Spring AI Playground started as a place to explore Spring AI's features; as agents and MCP became central to how AI apps are built, it grew into a tool-first environment for building, testing, validating, and operationalizing MCP tools - a safe local execution layer for the tools agents call.

??? quote "What the project focuses on now"

    Its current focus is:

    - providing a UI-driven environment for building, testing, and validating MCP tools in a practical workflow
    - making test-before-publish the default path for built-in local tool exposure
    - testing tool execution flows, environment-backed tool configuration, and RAG integration in one place
    - making tools easier to inspect, easier to test, and easier to operationalize before they are reused elsewhere
    - supporting practical single-agent workflows through Agentic Chat with tools and grounded context. See [Agentic Chat Architecture Overview](features/agentic-chat/index.md#agentic-chat-architecture-overview).
    - promoting validated built-in tools into reusable MCP-hosted runtimes that can be shared across multiple MCP-compatible hosts and clients, and shipping them with proxied tools and RAG knowledge as standalone MCP servers through Shipyard
    - letting an external AI operate the app over MCP through the management tools, with human approval on every change that matters

    It is intentionally opinionated and scope-limited in its current stage. The goal is a stable, reproducible platform for practical MCP tool work rather than a feature-complete agent orchestration product.

## Further Reading

- [Getting Started](getting-started/index.md): install the desktop app, configure models, and understand alternative runtimes
- [Features](features/index.md): the main product areas and what they do
- [Tutorials](tutorials/index.md): follow end-to-end workflows for tools, MCP, vector search, and agentic chat

??? info "Architecture pages"

    - [Application Architecture](architecture.md): runtime layers, data flows, and extension points
    - [AI Agent Tool Safety Architecture](safety-architecture.md): defense-in-depth sandbox model, policy resolution, threat model, and Risk Level reference
    - [Governance Controls](governance-controls.md): every gate for people and AI in one table, who decides it and where its evidence lands
    - [OWASP MCP Top 10 Coverage](mcp-owasp-top-10.md): how the shipped controls map to MCP01-MCP10 and where coverage is partial, alongside [Client-Side Tool Risk Gating for MCP Hosts](https://owasp.org/www-project-mcp-top-10/2025/recommended-controls/Client-Side-Tool-Risk-Gating), the upstream OWASP recommended control contributed from this project
    - [Agent Loop](agent-loop-architecture.md): per-turn state, round bounds, and the interceptor chain that governs the Agentic Chat tool-calling loop
    - [Context Engineering Architecture](context-engineering-architecture.md): how each chat turn's context window is assembled from system prompt, retrieved documents, tools, memory, and per-request options
    - [AI Agent Observability Architecture](observability-architecture.md): trace pipeline, storage tiers, configuration, and external export paths behind the fourteen dashboards
    - [GenAI Monitoring Reference Architecture](genai-monitoring-architecture.md): the same signals sent out under the OpenTelemetry standard names, with this app and the Grafana setup in the repository as a reference for monitoring any GenAI application
    - [Shipyard Architecture](shipyard-architecture.md): one ship request from three entry points, the three bundle contributions, the fail-closed container and the freshness check
    - [AI Operations Architecture](ai-operations-architecture.md): how an external AI operates the app over MCP, the one approval gate, the guides the app serves and the audit trail

## Analytics

This site uses Google Analytics to collect anonymous usage data - page views,
interaction events, and device/browser metadata - for product analysis.

To opt out, use a browser extension that blocks trackers.

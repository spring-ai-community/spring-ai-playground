videos: start
title: AI Agent Tool Safety
description: Defense-in-depth sandbox for AI agent tools - three-layer model, deployment isolation tiers, policy resolution, and a Risk Level (L0-L5) reference.

# AI Agent Tool Safety

Spring AI Playground is a Spring Boot application that executes user-authored JavaScript inside its own JVM. Tool Studio's value proposition - author, test, and publish a tool without restart on the same machine that runs the model - puts tool code on the critical path: any tool you author becomes reachable to MCP clients (and ultimately to an agent) as soon as it earns a **Local Pass**.

This page is the system-level reference for how the sandbox is shaped. For the user-facing surface (the override fields, the Sandbox & Capabilities pane, the Risk Level badge), see [Tool Studio → Safety](features/tool-studio/index.md#safety) and [Tool Studio → Sandbox & Capabilities](features/tool-studio/index.md#sandbox-capabilities).

Pages this one is most closely tied to:

- [Safe Tool Specification](safe-tool-specification.md) - the document format whose `sandboxOverrides` and `toolSafety` blocks this layer enforces
- [MCP Server Safety](mcp-server-safety.md) - the outward counterpart: risk for servers you did not write
- [Human-in-the-Loop Approval](hitl-architecture.md) - the per-call gate that runs after the sandbox has settled what a tool may touch
- [OWASP MCP Top 10](mcp-owasp-top-10.md) - reads the isolation tiers below as its threat-model baseline
- [AI Agent Observability](observability-architecture.md) - the visibility arm that makes this prevention auditable
- [Application](architecture.md) - where the execution layer sits in the runtime

## Overview { #overview }

A tool a model can call is just code on someone's machine. The sandbox makes that code declare and prove what it touches *before* it can run: you author a JavaScript tool, it must earn a **Local Pass** by running against its own test values, and it executes only inside an always-on Java sandbox (deny-first class allowlist, statement + time limits, SSRF-guarded `fetch`, secret masking). Widening any capability raises a visible **Risk Level** badge before publish.

```mermaid
flowchart LR
    W["Author JS tool"] --> G{"Local Pass<br/>test gate"}
    G -->|fail| W
    G -->|pass| S["Always-on sandbox<br/>deny-first · limits<br/>SSRF · masking"]
    S --> AG["Safe to call<br/>from an agent"]
    W -. widen capability .-> BADGE["Risk badge<br/>L0-L5"]
```

The sections below detail each layer, the policy resolution, and the threat-to-layer mapping.

## Scope and naming

The Playground codebase uses **safety** for the sandbox surface (`safety.fs`, `safety.parser.*`) and reserves **security** for the adversarial-threat layer (Spring Security on the MCP transport). This document follows the same convention:

- **Safety** - keeping a small JavaScript action from doing things its author did not intend: runaway resource use, accidental egress to private networks, reading the wrong file, leaking secrets to logs. Sandbox boundaries are deterministic and bypass-resistant from inside JS, but they are not adversarial-grade for code that escapes into the host JVM through unforeseen paths.
- **Security** - who can talk to the MCP endpoint at all, which authentication and transport guarantees apply. Handled by Spring Security on top of the sandbox, independent of how individual tools are authored.

The two are layered but separate, and they guard against different threats. The diagrams below split them accordingly. For where the in-process sandbox sits inside operating-system and container isolation, see [Isolation tiers](#isolation-tiers).

## Threat surface

A tool author writes a small JavaScript action with structured input parameters and optional static variables. Tool Studio compiles that into an `McpToolDefinition`, runs it once locally against the declared test values to earn a Local Pass, then registers the callback with the built-in `McpSyncServer`. From that moment the tool is reachable through Streamable HTTP at `/mcp` and callable from Agentic Chat.

The threats this design has to defend against fall into three categories, listed in roughly increasing trust granted to the actor:

1. **Runaway code** - accidental infinite loop, recursive blow-up, unbounded buffer growth, deadlock. The author did not intend harm; the code does the wrong thing anyway.
2. **Misuse by author** - the author writes a tool that calls a private network endpoint, reads a path outside the readable roots, leaks an env-backed secret into a log line, or pulls in a Java class the default policy denies. The author may not realize these are escalations.
3. **External callers** - anything calling `/mcp` from outside the local machine. This is the adversarial-security layer, distinct from sandbox safety.

The three layers below catch categories (1) and (2) at the JS-execution boundary, and category (3) at the MCP transport. The split matters because most engineering choices - `safety.fs`, deny-first allowlist, virtual-thread timeout, env-var masking - exist to protect *the local author's environment from accidents*, not to protect a deployed cluster from external attackers. The latter is a Spring Security configuration choice, not a sandbox capability.

## The three layers

The high-level model is three independent layers. Layer 1 cannot be disabled from JS. Layer 2 widens specific dimensions per tool, with the resulting elevation visible as a badge before publish. Layer 3 sits in front of the MCP transport.

```mermaid
flowchart TB
    subgraph L1["Layer 1 - Java sandbox (always on)"]
        A1["Class allow / deny<br/>(deny-first)"]
        A2["Resource limits<br/>(statements · timeout)"]
        A3["Helpers gateway<br/>(fetch · safety.fs · safety.doc / image / archive · safety.parser)"]
        A4["Output masking<br/>(env-backed secrets)"]
    end
    subgraph L2["Layer 2 - Per-tool overrides"]
        B1["SandboxOverrides"] --> B2["Posture calculator"] --> B3["Risk badge<br/>L0 · L3 · L4 · L5"]
    end
    subgraph L3["Layer 3 - MCP transport (opt-in auth)"]
        C1["/mcp, /sse<br/>permitAll by default"] --> C2["set a bearer token to gate<br/>(MCP Security for OAuth2)"]
        C3["CORS filter<br/>another origin only with a token"] --> C1
        C4["/actuator/shutdown<br/>launcher token · no Origin"]
    end
    L1 == widens (cannot weaken) ==> L2
    L2 == publishes through ==> L3
```

What each layer controls, in detail:

| Layer | Component | What it enforces |
|---|---|---|
| **1** | Class allow / deny | Deny-first lookup gate (`JsToolExecutor.isClassAllowed`). Default deny-list covers `System` / `Runtime` / `Process` / `ProcessBuilder` / `ProcessHandle` / `Class` / reflect / invoke / `Thread` / `ThreadGroup` / `ClassLoader` / `Module` / `ServiceLoader` / `java.util.spi.*`, plus the classes inside the allowed packages that do more than compute (`java.util.Formatter`, `java.util.logging.*`, `java.util.prefs.*`, `java.util.jar.*`, `java.util.zip.ZipFile`, `java.util.ResourceBundle`, thread pools and `Timer`, `java.lang.management/foreign/instrument/module/ref.*`, the common-pool task classes, `Scanner`, `Locale`, `TimeZone`, and `Integer` / `Long` / `Boolean` for their system-property readers). A class nested in a denied class is denied with it. Default allow-list covers only `java.lang/math/time/util/text.*`, and a test lists every public JDK class those patterns still reach and fails on one that nobody reviewed. The reflection, process, thread, executor, `File`, `Path`, `URL`, `URLConnection`, `org.jsoup.Connection` and `Throwable` classes are also denied at the member level (`HostAccess.denyAccess`), so a tool cannot use one by reaching an instance through another object. |
| **1** | Resource limits | `max-statements: 500000` via GraalVM `ResourceLimits` + wall-clock timeout via `Future.cancel(true)` on a virtual-thread executor. |
| **1** | Helpers gateway | `fetch` (SSRF four-layer guard in `strict` by default), `safety.fs` (reads bounded to the readable roots, writes to the working directory, both symlink-resolved via `toRealPath` before the boundary check), `safety.parser.{html,xml,csv,yaml,feed}`, and the file-backed helpers `safety.doc` (document text, PDF pages, spreadsheets, `.xlsx` / `.docx` writing), `safety.image` and `safety.archive`, which resolve every path through the same `SafeFs.resolveRead` / `resolveWrite` and exist for reading or writing only when the tool has `fileRead` / `fileWrite` (`JsDocumentHelpers.install`). `fetch` is the only network path and these helpers are the only filesystem paths from JS. `safety.text`, `safety.json`, `safety.jwt`, `safety.math` and `safety.crypto` (`JsUtilityHelpers`) compute in memory and touch neither; input and output sizes of the host helpers are bounded by `HostHelperLimits`. |
| **1** | Output masking | `console.log` substring-masks env-backed static-variable values before they reach the debug pane or chat tool-call trace. The mask applies to **all** env-vars surfaced by the secret store below - values exported from the OS-encrypted secret store are still treated as secrets at the log boundary. |
| **1** | Secret store at rest | The desktop launcher persists tool-side secrets through Electron `safeStorage` - encrypted by **macOS Keychain** / **Windows DPAPI** / **libsecret** on Linux; the encryption key never leaves the OS keychain. Secrets are exported as environment variables only to the launched JVM process, never written to YAML or chat history, and the JS-side `console.log` mask above redacts their resolved values from any tool output. See [Desktop App → Use Environment Variables for Keys and Secrets](getting-started/desktop.md#9-use-environment-variables-for-keys-and-secrets). |
| **2** | `SandboxOverrides` | Per-tool widening: `networkMode`, `hostsAllow`, `fileRead`/`fileWrite`, `destructive`, `addAllow/DenyClasses`, `fsBasePath`. |
| **2** | Posture calculator | `SandboxPostureCalculator.compute()` - pure function from overrides to `RiskLevel`. |
| **2** | Risk badge | L0 baseline · L3 narrow widening · L4 broad widening · L5 critical class re-enabled or destructive fs op. |
| **3** | MCP transport auth | The app `SecurityFilterChain` is present (for Vaadin and outbound MCP-client OAuth) but `/mcp` and `/sse` are `permitAll`, so the built-in server is **unauthenticated by default**. Pick **Bearer token** under MCP Server -> gear -> Authentication, or set `spring.ai.playground.mcp-server.auth-token`, to require a bearer token on both paths (a startup warning fires while neither is set), or add Spring AI MCP Security (OAuth2 resource server / API key) for richer deployed scenarios. |
| **3** | Cross-origin requests | `McpServerCorsFilter` checks the `Origin` header of a request to `/mcp` or `/sse`, and also its `Host` header when no token is required and `server.address` is a loopback address. With no origin list configured, another origin is allowed only while the bearer token is required; without a token a preflight or a cross-origin request gets `403`, and a same-origin request passes only through `localhost`, an IP address or the configured `server.address`. `spring.ai.playground.mcp-server.cors.allowed-origins` names the allowed origins (`*` for any) and `cors.enabled=false` removes the filter. See [Layer 3 request filters](#mcp-transport-filters). |
| **3** | Shutdown endpoint | `ShutdownRequestFilter` guards `/actuator/shutdown`: a request with an `Origin` header is refused, and when `spring.ai.playground.desktop.shutdown-token` is set the request must present it in `X-Playground-Shutdown-Token`. The desktop launcher sets a random token per start. |
| **3** | MCP transport | Streamable HTTP at `/mcp`. Binds to **all interfaces (0.0.0.0) by default** because `server.address` is unset; set it to `127.0.0.1` to restrict to localhost. |

Layer 1 is fixed code in [`JsToolExecutor`](https://github.com/spring-ai-community/spring-ai-playground/blob/main/src/main/java/org/springaicommunity/playground/service/tool/runtime/JsToolExecutor.java), [`JsRuntimeGlobals`](https://github.com/spring-ai-community/spring-ai-playground/blob/main/src/main/java/org/springaicommunity/playground/service/tool/runtime/JsRuntimeGlobals.java), [`SafeHttpFetch`](https://github.com/spring-ai-community/spring-ai-playground/blob/main/src/main/java/org/springaicommunity/playground/service/tool/runtime/SafeHttpFetch.java), and [`SafeFs`](https://github.com/spring-ai-community/spring-ai-playground/blob/main/src/main/java/org/springaicommunity/playground/service/tool/runtime/SafeFs.java). Layer 2 lives in `SandboxOverrides` per `ToolSpec` and `SandboxPostureCalculator` for the badge. Layer 3 is the MCP transport perimeter: the app Spring Security permits `/mcp` by default (it is wired for Vaadin and outbound MCP-client OAuth), so gating the built-in server is an opt-in you add - independent of the sandbox.

### Layer 3 request filters { #mcp-transport-filters }

Six servlet filters sit in front of the MCP transport and the screens, registered in [`SecurityConfig`](https://github.com/spring-ai-community/spring-ai-playground/blob/main/src/main/java/org/springaicommunity/playground/config/SecurityConfig.java):

- **`McpServerCorsFilter`** - a browser page on another origin can call `/mcp` and `/sse` only while a bearer token is required, so a site you visit cannot use the tools of a server that has no token. While no token is required, a page on the same origin as the server passes only when it was opened through `localhost`, an IP address or the configured `server.address`, which stops a website that points its own name at your machine (DNS rebinding). Requests without an `Origin` header (MCP clients, `curl`) pass, with one exception: when `server.address` is a loopback address and no token is required, a `Host` header with any other name gets `403`, unless it belongs to an allowed origin.
- **`McpServerAuthTokenFilter`** - the bearer token on `/mcp`, `/sse`, `/actuator/bundle` and `/ui/handoff`.
- **`UiAccessFilter`** - with `spring.ai.playground.ui.enabled=false`, every path other than `/mcp`, `/sse`, `/actuator/**` and the OAuth callbacks answers `404`, which leaves a headless MCP server.
- **`BundleReadinessFilter`** - on a shipped server, `/mcp` and `/sse` answer `503` with `Retry-After` to other computers until the bundle has finished loading.
- **`ConsoleAccessFilter`** - the lock in front of the screens of a shipped server, or of the app when `spring.ai.playground.ui.access=token`. See [The console](shipyard-architecture.md#console).
- **`ShutdownRequestFilter`** - `/actuator/shutdown` answers only a request that has no `Origin` header and, when a shutdown token is configured, presents it. A web page cannot send it, and on the desktop only the launcher knows the token.

Two rules outside the filters belong to the same boundary:

- **Add to AI hands out the token only locally.** `AddToAiService` puts the built-in server's bearer token into the setup it shows only when the browser is on the same computer and the request did not come through a proxy: a loopback remote address, a loopback host name, and none of the `Forwarded`, `X-Forwarded-*`, `X-Real-IP` or `Via` headers. Any other browser gets the address and has to type the token.
- **The desktop shell is locked down.** The Electron main window and the console windows run sandboxed, context-isolated and without Node integration; the main window's page may call three IPC channels and a console window none; navigation away from the app's origin is stopped, and only `http`, `https`, `mailto` and AI app links are passed to the operating system. Each console window has a session partition of its own that grants no permission except writing to the clipboard (`electron/main.js`, `electron/console-window.js`).

## Isolation tiers (deployment trust boundaries) { #isolation-tiers }

The three-layer model above lives entirely inside one JVM process. That is the right boundary for the threats it targets - author accidents and misuse on a single-user machine - but the in-process sandbox is not an adversarial boundary on its own. Where you need a harder one, the whole process nests inside the operating-system and container isolation you already run it under. The sandbox is the innermost tier, not the only one.

![Isolation tiers - nested deployment boundaries from the host machine inward through an optional microVM, gVisor, or Kata tier, an optional Docker container, the always-on OS process and JVM, down to the in-process JS sandbox that holds the three-layer model](assets/images/isolation-tiers.svg){ loading=lazy }

| Tier | How you run it | Outer boundary it adds | What that tier defends against | Use it when |
|---|---|---|---|---|
| **Tier 0** - in-process only | Desktop app, or from source | OS process and JVM | Author accidents, runaway code, accidental private-network egress, secret leakage to logs | Single-user local authoring (the default) |
| **Tier 1** - plus container | The shipped Docker image | Linux namespaces and cgroups | Host filesystem and process isolation, resource caps, a reproducible runtime | Shared or server-style deployment, CI |
| **Tier 2** - plus hardened isolation | The container under gVisor, Kata, or a Firecracker microVM | User-space kernel or VM boundary | Untrusted or multi-tenant tool code, kernel-level escape attempts | You run tools you do not trust |

The split is deliberate: the in-process sandbox is **defense-in-depth at Tier 0**. Spring AI Playground does not reimplement Tiers 1 and 2 - container and microVM isolation are a deployment choice, and the project **composes** with them rather than replacing them. If you need to run tool code you genuinely do not trust, raise the tier; the sandbox keeps enforcing its policy inside whichever boundary you pick.

## Human-in-the-loop checkpoints

On top of the three layers sits **human judgment**: a tool can require explicit approval before it runs. When configured (`ToolManifest.HumanInTheLoop` = `REQUIRED`), the runtime pauses and waits for a person to approve or decline - and every non-approval outcome fails safe to *not run*. This is enforced at two points (an on-device chat dialog and an MCP elicitation gate for external clients).

This page does not repeat that design. See **[Human-in-the-Loop Approval](hitl-architecture.md)** for the two enforcement points, the proxied-tool path, loopback de-duplication, and fail-safe details.

## Policy resolution

Every tool execution runs against an `EffectivePolicy` computed at call time. Three inputs feed it: the baseline from `application.yaml`, an optional named profile chain, and the per-tool `SandboxOverrides`. The resolver enforces three invariants - the same class in both allow and deny throws, removing a baseline deny-entry only succeeds when the override explicitly removes it, and profile-chain depth is capped at 8.

```mermaid
flowchart LR
    YAML[/"application.yaml<br/>(baseline)"/]
    PROFILE[/"named profile<br/>(optional · depth ≤ 8)"/]
    OVERRIDES[/"per-tool<br/>SandboxOverrides"/]
    RESOLVER{{"EffectivePolicy<br/>Resolver"}}
    POLICY[/"EffectivePolicy"/]
    EXEC["JsToolExecutor"]

    YAML --> RESOLVER
    PROFILE -. extends .-> RESOLVER
    OVERRIDES --> RESOLVER
    RESOLVER --> POLICY --> EXEC
```

`EffectivePolicy` fields: `allowClasses`, `denyClasses`, `network` (mode + hosts), `fs` (read/write/basePath), `maxStatements`, `timeoutSeconds`.

The `EffectivePolicy` is what the executor uses for the lifetime of one call. It does not get cached across calls - every Test Run, every MCP invocation, every Agentic Chat tool call resolves a fresh policy from the current override state. That property is what lets the Sandbox & Capabilities pane behave as a *live* widening rather than a deploy-time configuration.

## Per-execution enforcement

Inside `JsToolExecutor.execute()`, the policy is applied at seven distinct points. None of these are reachable from inside the JS context - they sit between the policy object and the GraalVM `Context` that runs user code.

```mermaid
flowchart TB
    CALL["Tool invocation<br/>(Test · MCP · Chat)"]
    EXEC["Virtual-thread<br/>executor"]
    CTX["Polyglot Context<br/>HostAccess · IOAccess.NONE"]
    GATE1["Class lookup gate<br/>(deny-first)"]
    BINDINGS["Global bindings"]
    G2["fetch install<br/>+ SSRF guard"]
    G3["safety.fs<br/>path resolve"]
    G4["console mask"]
    G5["safety.parser"]
    G6["safety.doc · image · archive<br/>same path resolve"]
    KILL{{"Future.cancel(true)<br/>on timeout"}}
    RESULT["JsExecutionResult"]

    CALL --> EXEC --> CTX
    CTX --> GATE1
    CTX --> BINDINGS
    BINDINGS --> G2 & G3 & G4 & G5 & G6
    EXEC -. wall-clock .-> KILL
    KILL --> RESULT
    G2 & G3 & G4 & G5 & G6 --> RESULT
```

Each gate is configured by `EffectivePolicy` and lives outside the JS context. Detail:

- **Class lookup gate** - `JsToolExecutor.isClassAllowed`. Deny list is evaluated first.
- **fetch install + SSRF guard** - `JsRuntimeGlobals.installFetch`. Skips installation entirely when egress is `blocked`; otherwise the SSRF four-layer guard runs in `strict`.
- **safety.fs path resolve** - `SafeFs.resolveRead` / `resolveWrite`. Every helper call resolves symbolic links (`toRealPath`) and checks the real path against the readable roots (for reads) or the working directory (for writes).
- **console mask** - `installConsoleLog` + `maskKnownSecrets`. Env-backed static variables substring-masked.
- **safety.parser** - XML is XXE-hardened; XML/CSV return plain proxy trees; YAML and HTML have caveats documented at [Tool Studio → Built-in Helpers](features/tool-studio/index.md#built-in-javascript-helpers).
- **safety.doc / safety.image / safety.archive** - `JsDocumentHelpers.install`. Reading helpers are bound only with `fileRead`, writing helpers only with `fileWrite`, and each path goes through `SafeFs.resolveRead` / `resolveWrite` like `safety.fs`. Extracted text, entry counts and sizes are capped by `HostHelperLimits`.
- **Future.cancel(true) on timeout** - host-side kill on the virtual-thread executor. Interrupts propagate into the Polyglot Context.

Three enforcement points are worth calling out:

- **`Future.cancel(true)` on a virtual-thread executor** - the wall-clock timeout is a host-side kill, not a JS-side promise rejection. A tool that infinite-loops without yielding statements still terminates within the timeout because the thread interrupt propagates through GraalVM's context. Virtual threads matter because hung tools cannot pin platform threads.
- **`installFetch()` short-circuit at `blocked`** - when a tool's `SandboxOverrides.networkMode` is `blocked`, `JsRuntimeGlobals.installFetch` does not bind `fetch` at all. Calling `fetch(...)` from JS throws `ReferenceError`. This is stricter than `strict` mode (which installs `fetch` and enforces the SSRF guard).
- **`isClassAllowed` runs deny-first** - even when an override adds a class via `addAllowClasses`, the deny list is checked first. A tool author cannot re-enable `java.lang.Runtime` by adding it to allow; the resolver rejects conflicting allow/deny entries at policy build time.

## Secret masking { #secret-masking }

This section is the reference-runtime wiring for the masking contract declared in [safe-tool-specification → Section 7.4 Secret masking pipeline](safe-tool-specification.md#74-secret-masking-pipeline). Two surfaces mask resolved secrets: the MCP-transport-side connection/error/per-call mask uses the `SecretMasking` filter below, and the JS-side `console.log` mask inside Layer 1 uses `JsToolExecutor.maskKnownSecrets`, which replaces the middle of each value with `*` and keeps its first and last characters.

```mermaid
flowchart TB
    SV["Static variables<br/>template values"]
    OSV["OS env / JVM props"]
    R["Resolve placeholders<br/>EnvVarResolver"]
    M["Collect resolved secrets<br/>SecretMasking → Set of values"]

    subgraph EGRESS["Masked text egress points"]
        direction TB
        E1["MCP tool-call log"]
        E2["MCP client error log"]
        E3["Connection JSON in UI"]
        E4["Audit log entries"]
        E5["console.log in tool code"]
    end

    SV --> R
    OSV --> R
    R --> M
    M -.mask.-> E1
    M -.mask.-> E2
    M -.mask.-> E3
    M -.mask.-> E4
    M -.mask.-> E5
```

The reference implementation lives in `org.springaicommunity.playground.service.util.SecretMasking`:

| Method | Behavior |
|---|---|
| `collectFromTemplate(String template) → Set<String>` | Walks every `${NAME}` reference, resolves each via `EnvVarResolver.lookup`, collects values whose length is ≥ `MIN_MASK_LENGTH` (= 4) into an immutable `Set<String>`. |
| `mask(String text, Set<String> secrets) → String` | Iterates `secrets` and `String.replace`s each match with `***` in `text`. Plain substring substitution - prefixes / suffixes around the secret survive; only the secret itself is redacted. |

The `MIN_MASK_LENGTH = 4` floor prevents the mask from accidentally redacting `""`, `"a"`, or other near-empty resolutions that would otherwise blanket-replace innocuous substrings.

Reference-runtime call sites (each is a MUST for conformant implementations per Section 7.4):

| Surface | Reference call site |
|---|---|
| Every published MCP tool-call log line | `LoggingMcpToolCallback` |
| MCP client startup exception | `McpClientService.startMcpClient` |
| MCP **Test Connection** transient failure | `McpClientService.testConnection` |
| MCP connection save / connect failure message | `McpServerInfoService.saveAndConnect` |
| `console.log` from inside the tool's JavaScript `code` | `JsToolExecutor.installConsoleLog` (via `maskKnownSecrets`) |

What this layer does *not* cover:

- The MCP server payload itself. If a server's tool *response* contains a credential, that text reaches chat unchanged - at that point it's tool output, not a connection-level message. Use `console.log` masking inside the tool wrapper if you need to redact tool-response content.
- Encrypted secrets at rest (OAuth tokens, bearer tokens, literal secrets in saved MCP connections). They live on a separate surface keyed on a host-bound passphrase - see [Encrypted secret storage](#encrypted-secret-storage) below.

Cross-references: [MCP Server → `${ENV_VAR}` substitution](features/mcp-server/index.md#custom-http-headers-and-env_var-substitution) for the placeholder syntax; [Default MCP Servers → Environment variables](features/default-mcp-catalog/index.md#environment-variables-short-list) for the catalog-context summary.

## Encrypted secret storage { #encrypted-secret-storage }

A separate surface from the env-backed static-variable secrets above: every credential the app itself keeps on disk is encrypted by one shared encryptor, `SecretEncryptor` (`service/secret`), keyed on a host- and user-bound passphrase.

| What | Where | Written by |
|---|---|---|
| OAuth 2.1 tokens of MCP connections | `<home>/mcp/oauth-tokens/` (one file per authorized client) | `EncryptedFileOAuth2AuthorizedClientRepository` |
| OAuth clients the app registered itself (RFC 7591) | `<home>/mcp/oauth-clients/` | `McpOAuthAutomaticClientStore` |
| The built-in MCP server's bearer token set in the app | `<home>/.security/` | `McpServerAuthTokenService` |
| Literal secrets in saved MCP connections: an `Authorization` header or a header whose name holds key, token, secret, password, credential or cookie, a stdio environment variable whose name holds key, token, secret, password or credential, and any value that looks like a long key | inside `<home>/mcp/save/*.json`, as `enc:<ciphertext>` in place of the value | `McpServerInfoPersistenceService` |

| Concern | Reference runtime |
|---|---|
| **Encryption** | AES via Spring Security's `Encryptors.text(passphrase, salt)`. |
| **Passphrase** | `hostname + ":" + user.home`, derived at process start. Never persisted to disk. |
| **Salt** | `<home>/.security/oauth.salt` (the name earlier releases used, kept so their files still open), generated by `KeyGenerators.string()` on first use and `chmod 0600` on POSIX platforms. Saved MCP connection files and the bearer token file are `0600` too. |

The host-bound passphrase is what binds the secrets to this host and user: copying the home to a different host or a different user account makes the same playground build unable to decrypt them, and a backup restore needs `.security/oauth.salt` next to the encrypted files. This is intentional. Disk-copy alone is not sufficient to recover plaintext. A saved connection whose secret cannot be decrypted loads with that value blank and a warning in the log, so it fails to authenticate instead of sending ciphertext; enter the value again.

Only literal values are encrypted. A `${ENV_VAR}` reference stays readable in the file, because the secret is in the environment, not in the file; that remains the recommended form for anything you share or ship. Connection files written by an earlier release with a plain value still load, and are encrypted the next time they are saved. In memory the connection holds the plain value, so the MCP client, Shipyard and the bundle writer see what you typed; on screen a secret value is masked until you reveal it with its eye icon.

OAuth tokens are independent of the `SecretMasking` pipeline above: they never appear in connection JSON, so there is nothing to mask at egress for them - the encrypted on-disk file is the only artifact, and the in-memory plaintext is short-lived inside Spring Security's `OAuth2AuthorizedClient`.

## Component view

The components in Layer 1 form a small, single-direction graph: the resolver builds an `EffectivePolicy` once per call, the executor reads it to configure GraalVM, the global bindings consult it for per-helper limits, and the posture calculator reads the same overrides to produce the badge. The two subgraphs on the right are the at-rest side described under [Encrypted secret storage](#encrypted-secret-storage): the OAuth classes of external MCP connections and the one encryptor they share.

```mermaid
flowchart LR
    subgraph svc["service/tool"]
        SPEC["ToolSpec"]
        ACT["ToolActivation<br/>Calculator"]
        MCD["McpToolDefinition"]
    end
    subgraph policy["service/tool/policy"]
        RES["EffectivePolicy<br/>Resolver"]
        POSE["SandboxPosture<br/>Calculator"]
    end
    subgraph runtime["service/tool/runtime"]
        EXEC["JsToolExecutor"]
        GLOB["JsRuntimeGlobals"]
        HTTP["SafeHttpFetch"]
        FS["SafeFs"]
        DOCS["JsDocumentHelpers"]
        UTIL["JsUtilityHelpers"]
    end
    subgraph spring["Spring AI MCP"]
        SRV["McpSyncServer"]
        CB["FunctionToolCallback"]
    end
    subgraph oauth["service/oauth"]
        DISC["McpOAuthServer<br/>Discovery"]
        AUTOREG["McpOAuthAutomatic<br/>RegistrationService"]
        CLIENTS["McpOAuthAutomatic<br/>ClientStore"]
        TOKENS["EncryptedFileOAuth2<br/>AuthorizedClientRepository"]
    end
    subgraph secret["service/secret"]
        ENC["SecretEncryptor"]
    end
    BASE[/"application.yaml"/]

    BASE --> RES
    SPEC --> RES
    SPEC --> POSE
    RES --> EXEC
    POSE --> MCD
    EXEC --> GLOB
    GLOB --> HTTP & FS
    GLOB --> DOCS & UTIL
    DOCS --> FS
    DISC --> AUTOREG --> CLIENTS
    CLIENTS --> ENC
    TOKENS --> ENC
    EXEC --> CB
    ACT --> CB
    MCD --> SRV
    CB --> SRV
```

Two design choices are worth noting:

- **`SandboxPostureCalculator` is pure** - it has no I/O and no shared state. Same inputs always yield the same `RiskLevel`. That property makes the badge testable and predictable; the resolver can call it during draft editing to show the badge live before any execution happens.
- **`JsRuntimeGlobals.installFetch` is the only place `SafeHttpFetch` is wired** - there is no other path that reaches `HttpClient` from JS. If the install short-circuits (`blocked`), no HTTP at all.

## Spring AI / Spring Security integration

Tool Studio sits on top of two distinct Spring projects:

- **Spring AI** - `spring-ai-starter-mcp-server` exposes the built-in MCP server over Streamable HTTP at `/mcp`. Every Local-Passed tool registers itself with the server's `McpSyncServer` via `addTool(FunctionToolCallback)`. The sandbox runs *inside* the callback, so MCP never sees a tool that hasn't been through `JsToolExecutor`.
- **Spring Security** - present for Vaadin and outbound MCP-client OAuth; it permits `/mcp` and `/sse`, so the built-in MCP server is unauthenticated by default. Set `spring.ai.playground.mcp-server.auth-token` for a bearer-token gate on both paths, or add Spring AI's official [MCP Security](https://docs.spring.io/spring-ai/reference/api/mcp/mcp-security.html) configuration for richer deployed scenarios.

```mermaid
flowchart LR
    EXT["External MCP clients<br/>(Claude · Cursor · ...)"]
    SEC["Spring Security<br/>(Layer 3)"]
    TRANS["Streamable HTTP<br/>/mcp"]
    SYNC["McpSyncServer"]
    SAND["Sandbox<br/>(Layer 1 + 2)"]

    EXT --> SEC --> TRANS --> SYNC --> SAND
```

The arrows go one way: callers cannot reach the sandbox without traversing the transport and (when enabled) the security filter chain. `SecurityFilterChain` permits `/mcp` and `/sse` by default, so the built-in server is unauthenticated until you set `spring.ai.playground.mcp-server.auth-token`; OAuth2 / API key are the typical choices for richer gating. The sandbox in the bottom box is everything from the previous two diagrams - the sandbox is what gives Spring AI's MCP server a safe runtime for user-authored tools; Spring Security is what gives it an adversarial perimeter once the transport is gated. They guard against different threats.

## Risk Level decision matrix

Each tool's safety posture is summarized by a single badge - the **Risk Level**. The code calls it `RiskLevel` (an enum in `ToolManifest.Sandbox.RiskLevel`); it is the inverse of "how safe the tool is":

!!! note "Two rubrics, one enum"
    The same `ToolManifest.Sandbox.RiskLevel` enum (`L0`-`L5`) is scored by **two independent calculators**. This section is the **sandbox** rubric - how far a JavaScript tool authored in Tool Studio widens the local sandbox. The MCP client side reuses the enum for a different question - how risky an **external MCP server, or an upstream tool re-exposed on the built-in server, is to connect and publish** - with its own axes, floor rules, and chip labels (`Verified` · `Safe` · `Low` · `Moderate` · `High` · `Critical`). The two never mix: a Tool Studio tool carries the sandbox level; an external server/tool carries the MCP level. See [MCP server and tool risk](#mcp-risk).


- **Lower Risk Level = safer / more sandboxed.** `L0` means the tool runs entirely on the default sandbox surface with no widening - the strongest safety guarantees.
- **Higher Risk Level = less safe / less sandboxed.** Each step up is the result of a declared `SandboxOverrides` widening, computed by `SandboxPostureCalculator.compute()`.

There is no separate "Safety Level" knob - the Risk Level *is* the safety indicator, expressed from the risk side so that "higher number = needs more attention before publish" maps directly to review effort. The user-facing meaning of the L0-L5 badge, summarized:

| Level | Posture | Typical capabilities | Publish recommendation |
|---|---|---|---|
| **L0** | Safest. Baseline defaults. | No I/O. Pure-compute helpers only. | Auto-publish on Local Pass. |
| **L3** | Safe with scoped widening. | `networkMode: allowlist` to specific hosts, OR `networkMode: strict`, OR `fileRead: true`, OR 1-2 non-critical deny removals, OR a non-critical class added. | Default-publish - review the host list / paths. |
| **L4** | Broader access. Review before publish. | `networkMode: allowlist` with `*`, `networkMode: open`, `fileWrite: true`, file-read class added, reflection class added, ≥3 deny removals. | **Review before publish.** Justify the breadth. |
| **L5** | Effectively unsandboxed, or an irreversible data operation. | `System` / `Runtime` / `Process` / `ProcessBuilder` re-enabled, OR file-write classes added directly, OR a `destructive: true` filesystem tool (move / delete / deleteDir). | **Trusted authors only.** Process spawn or raw write means the tool has the same authority as the JVM itself; a destructive tool can erase data unrecoverably. Pair with human-in-the-loop approval (`L5 → L4`). |

The full bullet-by-bullet rule set (which signal pushes the badge to which level) is in [Tool Studio → Risk Level Reference](features/tool-studio/index.md#risk-level-reference).

The Local Pass gate runs against the tool's *effective* policy, so a tool that exceeds its own declared capabilities fails its test before publish. This matters because the badge is not enforcement - the policy is. The badge advertises what the policy implies.

## MCP server and tool risk { #mcp-risk }

The sandbox model above contains *locally-authored* tools. The parallel model for *external* MCP servers and the upstream tools the playground re-exposes - L0-L5 connection scoring, floor overrides, the tool-description poisoning scan, the fingerprint ledger, composition shadowing rules, and HITL mitigation - now has its own page: **[MCP Server Safety](mcp-server-safety.md)**.

The two share the `RiskLevel` enum but are scored by independent calculators and never mix: a Tool Studio tool carries the *sandbox* level (this page), an external server or re-exposed tool carries the *MCP* level (the linked page).

## Threat-to-layer mapping

Concrete threats, the layer that catches each, and the mechanism. This is the reference an operator uses to reason about deployment risk.

| Threat | Layer | Mechanism |
|---|---|---|
| Tool calls `Java.type("java.lang.Runtime").getRuntime().exec(...)` | Layer 1 | `deny-classes` evaluated before allow-classes (`JsToolExecutor.isClassAllowed`) |
| Tool calls `fetch("http://169.254.169.254/...")` to reach cloud metadata | Layer 1 (strict egress) | SSRF four-layer guard - literal-IP private/reserved check rejects |
| Tool calls `fetch("attacker.example")` where DNS resolves to RFC 1918 | Layer 1 (strict egress) | DNS resolve - every returned address checked against private/reserved |
| Tool calls `fetch` with a host in CGNAT (`100.64.0.0/10`) | Layer 1 (strict egress) | Explicit CGNAT range rejection (not covered by `isSiteLocalAddress`) |
| Tool reaches reflection through an object it was handed, `doc.getClass().getClassLoader().loadClass(...)` | Layer 1 | Member access to `Class`, `ClassLoader`, reflect, invoke, `Runtime`, `Process`, `Thread` is denied on the host boundary unless the tool's policy explicitly allows that class |
| Tool uses `safety.parser.html(...).connection()` to make an HTTP call outside `fetch` | Layer 1 | Member access to `org.jsoup.Connection` is denied on the host boundary |
| Tool writes a file with `new (Java.type("java.util.Formatter"))(path)` or `java.util.logging.FileHandler` | Layer 1 | `deny-classes` names the non-compute classes inside the allowed packages |
| Tool gets a `java.io.File` from `Java.type("java.lang.ProcessBuilder$Redirect").DISCARD.file()` and reads any file through `java.util.Scanner` | Layer 1 | A class nested in a denied class is denied; `Scanner` is denied; member access to `File`, `Path`, `URL` and `URLConnection` is denied on the host boundary |
| Tool reads a system property with `Integer.getInteger(name)`, `Long.getLong(name)` or `Boolean.getBoolean(name)` | Layer 1 | `java.lang.Integer`, `java.lang.Long` and `java.lang.Boolean` are in `deny-classes`; JavaScript numbers and booleans are unaffected |
| Tool changes the locale or time zone of the whole JVM with `Locale.setDefault` / `TimeZone.setDefault` | Layer 1 | `java.util.Locale`, `java.util.TimeZone` and `java.util.SimpleTimeZone` are in `deny-classes`; `Intl` covers locale-aware formatting |
| Tool runs work outside its own thread through `CompletableFuture`, `ForkJoinTask` or `StructuredTaskScope` | Layer 1 | Those classes are in `deny-classes`; member access to any `java.util.concurrent.Executor` is denied on the host boundary |
| Model passes `"${OPENAI_API_KEY}"` as a tool argument to read a secret | Layer 1 | `${ENV_VAR}` placeholders resolve in `staticVariables` only; call arguments are passed verbatim |
| Tool or model supplies a catastrophic regular expression to `safety.fs.grep` or a JSON Schema `pattern` | Layer 1 | Host regex matching is bounded per input and stops on the tool timeout |
| Tool reads `safety.fs.readText("../../etc/passwd")` | Layer 1 | `SafeFs.resolveRead` - `toRealPath` resolve + `startsWith(root)` |
| Tool runs `while (true) {}` or unbounded recursion | Layer 1 | `max-statements` GraalVM budget + virtual-thread `Future.cancel(true)` |
| Tool calls `console.log` with an env-backed Bearer token | Layer 1 | `maskKnownSecrets` substring-masks resolved env values |
| Tool author wants to call a private API server | Layer 2 (declared widening) | `networkMode: allowlist` + `hostsAllow` - badge becomes L3, visible before publish |
| Tool author wants raw `java.io.File` read | Layer 2 (declared widening) | `addAllowClasses: [java.io.File*]` - badge becomes L4 |
| Tool author wants raw `java.io.FileWriter` write | Layer 2 (declared widening) | `addAllowClasses: [java.io.FileWriter*]` - badge becomes **L5** |
| A web page you visit calls `/mcp` on your machine from the browser | Layer 3 | `McpServerCorsFilter` - another origin is refused unless a bearer token is required (or the origin is listed) |
| A web page posts to `/actuator/shutdown` to stop the desktop app | Layer 3 | `ShutdownRequestFilter` - a request with an `Origin` header is refused, and the launcher's token is required |
| External attacker calls `/mcp` from another machine | Layer 3 (opt-in) | Set `spring.ai.playground.mcp-server.auth-token` (bearer token), or add Spring Security (OAuth2 / network ACL) on the MCP transport - not enforced by default |
| Built-in server reachable off-host (default bind-all) | Layer 3 (opt-in) | **Not mitigated by default** - `server.address` is unset, so the server binds all interfaces; set `server.address=127.0.0.1` (and/or `spring.ai.playground.mcp-server.auth-token`) before running outside a trusted host |

The first sixteen threats are blocked at the **always-on Java sandbox** - no per-tool configuration can disable them. The next three are *opt-in widenings* that surface as risk-level badges before publish, so the gate is review rather than runtime. The last four live entirely on the **MCP transport** layer and are independent of how individual tools were authored; the two browser-origin rows are on by default, the last two are opt-in.

## Known limitations

The sandbox is intentionally defense-in-depth rather than adversarial-grade. Each limitation below is a current-state caveat with a documented mitigation; concrete follow-up work is tracked in [GitHub Issues](https://github.com/spring-ai-community/spring-ai-playground/issues) under the `sandbox` label rather than here, so the architecture page does not drift out of sync with what's actually being worked on.

### Reflection-after-load gap (closed)

`JsToolExecutor.allowHostClassLookup` gates `Java.type(...)` calls by class name. On its own that left a way around: every host object exposes `getClass()`, and `getClass().getClassLoader().loadClass(name)` returned any class, including the denied ones, to a tool with no declared capability. The HTML helper hands tools such an object.

The host boundary now closes this. Member access to `java.lang.Class`, `java.lang.ClassLoader`, the reflection and method-handle classes, `Runtime`, `Process`, `ProcessBuilder`, `Thread`, `ThreadGroup`, `ServiceLoader`, `java.util.concurrent.Executor`, `java.io.File`, `java.nio.file.Path`, `java.net.URL`, `java.net.URLConnection`, `org.jsoup.Connection` and `java.lang.Throwable` is denied through `HostAccess.denyAccess` for every tool whose resolved policy does not allow that class. A tool still receives the object, but calling anything on it fails with `Unknown identifier`. `Throwable` is on the list because a Java exception a tool catches carries its cause, and a library exception can hold the parser or context that raised it, which in turn can look up any class by name. A tool still reads `error.message` and can rethrow the error; `getCause()` and the exception's other Java methods are gone. A tool that deliberately removes a class from the deny-list (already scored L4 or L5) keeps access to it.

### Allow-classes pattern granularity

`java.lang.*` in `allow-classes` matches every subpackage (`java.lang.reflect.Method`, `java.lang.management.ManagementFactory`) because the pattern matcher uses `startsWith(prefix + ".")`, and the allowed packages contain classes that do more than compute: `java.util.Formatter` and `java.util.logging.FileHandler` write files, `java.util.zip.ZipFile` opens archives, `java.lang.ProcessHandle` reaches other processes, `java.lang.ProcessBuilder.Redirect` hands out a `java.io.File`, `Integer.getInteger` reads a system property, `Locale.setDefault` changes the whole JVM.

**Mitigation today**: `deny-classes` names those classes and subpackages explicitly, deny wins, and a class nested in a denied class is denied with it. The list is still a deny-list over broad allow patterns, so its completeness is enforced by a test rather than by the shape of the configuration. `SandboxClassSurfaceTest` enumerates every public class of the running JDK inside the allowed packages and fails when one is neither denied nor in the reviewed list (`src/test/resources/tool/sandbox-reviewed-jdk-classes.txt`), so a class added by a newer JDK has to be classified before the build passes. The same test follows the public methods and fields of the reachable classes and fails when one of them returns a file, path, socket, URL, process, module, class loader or reflection object.

A class is denied when it can open a file or a socket, start a thread or a process, load a class or reflect, read the host configuration, or change state shared by the whole JVM. The rule is about capabilities, not resource use: one long host call, such as a very large `BigInteger` power, is not counted by `max-statements` and ends only when the JDK method returns.

### `safety.parser.yaml` global tags

The YAML helper calls SnakeYAML `Yaml().load()`. With SnakeYAML 2.x the default loader refuses global tags, so `!!class.name` fails with `Global tag is not allowed` and no class is instantiated. The output is coerced through `jsonToProxy` before reaching JS.

### `safety.parser.html` returns host `Document`

The HTML helper uses jsoup and returns the raw `org.jsoup.nodes.Document` host object rather than a plain proxy tree (unlike the XML helper, which returns a plain `{tag, attrs, text, children}` proxy). The class itself is not in the default allow-classes, so JS code cannot construct new jsoup instances via `Java.type(...)`, but it can call methods on the returned object.

**Mitigation today**: the two methods that led out of the sandbox are closed on the host boundary. `Document.connection()` returns jsoup's HTTP client, which would make requests outside the `fetch` guard even for a tool with no network capability; member access to `org.jsoup.Connection` is denied. `getClass()` is covered by the reflection rule above. A future pass could still move to a plain proxy tree like the XML helper.

### Env-var masking substring-only

`maskKnownSecrets` does substring replacement on console output. If an env-backed static variable is *not* referenced as an anchored full-string `${VAR}`, the secret value is not auto-collected, and a `console.log` that constructs the same value through string concatenation will not be masked. The Test Run path collects the actual resolved value, so any later log that contains it is masked; the gap is for values constructed after collection.

**Mitigation today**: anchored env references are the documented contract; the substring mask is best-effort secondary.

## Configuration reference

Authoritative configuration lives in two places:

- **Baseline policy**: `src/main/resources/application.yaml` under `spring.ai.playground.tool-studio.js-sandbox`. See [Tool Studio → JavaScript Runtime](features/tool-studio/index.md#javascript-runtime) for the keys and defaults.
- **Per-tool overrides**: the `sandboxOverrides` block of each `ToolSpec` (in `default-tool-specs*.json` for bundled tools, or in user-authored tools saved through Tool Studio). See [Tool Studio → SandboxOverrides JSON shape](features/tool-studio/index.md#sandboxoverrides-json-shape).

Operational reference for the wider system runtime - UI surfaces, service layer, MCP transport, advisor chain - is on the [Application](architecture.md) page.

## Further reading

- [Application](architecture.md) - runtime layers, feature modules, data flows
- [Governance Controls](governance-controls.md) - every gate, who decides it and where its evidence lands, in one table
- [Tool Studio → Safety](features/tool-studio/index.md#safety) - the user-facing three-layer summary, in context
- [Tool Studio → Sandbox & Capabilities](features/tool-studio/index.md#sandbox-capabilities) - `SandboxOverrides` JSON shape, egress modes, SSRF four-layer steps, Risk Level rules
- [GraalVM Security Guide](https://www.graalvm.org/latest/security-guide/sandboxing/) - Polyglot sandbox policies, `HostAccess`, `IOAccess`, `ResourceLimits`
- [Spring AI MCP Security](https://docs.spring.io/spring-ai/reference/api/mcp/mcp-security.html) - Layer 3 configuration

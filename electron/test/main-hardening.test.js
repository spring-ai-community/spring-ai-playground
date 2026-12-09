'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { isModelFilename } = require('../whisper-manager');
const { MAIN_WINDOW_PRELOAD_PATH } = require('../launcher-config');

const electronDir = path.join(__dirname, '..');
const source = fs.readFileSync(path.join(electronDir, 'main.js'), 'utf8');

function sourceBetween(startMarker, endMarker) {
  const start = source.indexOf(startMarker);
  assert.ok(start >= 0, `main.js has ${startMarker}`);
  const end = source.indexOf(endMarker, start + startMarker.length);
  assert.ok(end > start, `main.js has ${endMarker} after ${startMarker}`);
  return source.slice(start, end);
}

function joined(...parts) {
  return new RegExp(parts.map((part) => part.source).join(''));
}

function handlerSource(channel) {
  const opening = `ipcMain.handle('${channel}', `;
  const body = sourceBetween(opening, '\n});\n');
  return body.slice(opening.length) + '\n}';
}

function buildHandler(channel, whisperManager, logged) {
  const build = new Function('whisperManager', 'appendLog', 'path', `return ${handlerSource(channel)};`);
  return build(whisperManager, (message) => logged.push(message), path);
}

function whisperManagerStub() {
  const calls = [];
  return {
    calls,
    isModelFilename,
    isDownloading: () => false,
    whisperHomeDir: () => '/home/someone/.spring-ai-playground/whisper',
    DEFAULT_MODEL_FILENAME: 'ggml-base.bin',
    setPreferredModelFilename: (filename) => calls.push(`prefer ${filename}`),
    downloadModel: async ({ dest }) => {
      calls.push(`download ${dest}`);
      return { path: dest, size: 1 };
    },
  };
}

function senderStub() {
  return { sender: { isDestroyed: () => false, send: () => {} } };
}

const mainWindowSource = sourceBetween('function createMainWindow()', '\nconst BLANK_POPUP_OPTIONS');
const blankPopupSource = sourceBetween('const BLANK_POPUP_OPTIONS', '\nfunction createNamedConfig(');
const consoleWindowSource = sourceBetween('function openConsoleWindow(launch)', '\nfunction focusRootWindow()');

test('the main window runs sandboxed and isolated with web security left on', () => {
  const preferences = mainWindowSource.slice(mainWindowSource.indexOf('webPreferences:'),
    mainWindowSource.indexOf('});', mainWindowSource.indexOf('webPreferences:')));
  assert.ok(/sandbox:\s*true/.test(preferences));
  assert.ok(/contextIsolation:\s*true/.test(preferences));
  assert.ok(/nodeIntegration:\s*false/.test(preferences));
  assert.ok(!/webSecurity/.test(mainWindowSource), 'web security is not switched off');
  assert.ok(!/allowRunningInsecureContent/.test(mainWindowSource), 'insecure content is not allowed');
  assert.ok(!/sandbox:\s*false/.test(mainWindowSource));
});

test('the main window loads only its own narrow preload', () => {
  assert.ok(/preload:\s*MAIN_WINDOW_PRELOAD_PATH\b/.test(mainWindowSource));
  assert.equal(MAIN_WINDOW_PRELOAD_PATH, path.join(electronDir, 'main-window-preload.js'));
  assert.ok(fs.existsSync(MAIN_WINDOW_PRELOAD_PATH));
  const preload = fs.readFileSync(MAIN_WINDOW_PRELOAD_PATH, 'utf8');
  assert.ok(/if \(!ALLOWED_INVOKE\.has\(channel\)\) \{\s*throw new Error/.test(preload));
  assert.ok(!/ipcRenderer\.(send|on|sendSync)\(/.test(preload), 'only invoke is exposed');
});

test('no window in the app switches web security off or allows insecure content', () => {
  assert.ok(!/webSecurity:\s*false/.test(source));
  assert.ok(!/allowRunningInsecureContent:\s*true/.test(source));
  assert.ok(!/nodeIntegration:\s*true/.test(source));
  assert.ok(!/contextIsolation:\s*false/.test(source));
});

test('the console window keeps web security on', () => {
  assert.ok(/webSecurity:\s*true/.test(consoleWindowSource));
});

test('the ipc guard refuses the main window every channel it is not allowed', () => {
  const guard = sourceBetween('ipcMain.handle = ', '\n});\n');
  const consoleCheck = guard.indexOf('ipcAllowedFor(event.sender.id, consoleWebContentsIds)');
  const mainWindowCheck = guard.indexOf('event.sender.id === mainWindow.webContents.id');
  const listenerCall = guard.indexOf('return listener(event, ...args)');
  assert.ok(consoleCheck > 0 && mainWindowCheck > consoleCheck && listenerCall > mainWindowCheck);
  assert.ok(joined(/&& !mainWindowMayInvoke\(channel\)\) \{\s*/,
    /throw new Error\(`Blocked IPC channel for the main window: \$\{channel\}`\)/).test(guard));
  const popupCheck = guard.indexOf('ipcAllowedFor(event.sender.id, popupWebContentsIds)');
  assert.ok(popupCheck > consoleCheck && popupCheck < listenerCall);
  assert.ok(source.indexOf('ipcMain.handle = ') < source.indexOf("ipcMain.handle('"),
    'the guard is installed before the first handler');
});

test('the main window sends new windows and navigation through the allow lists', () => {
  const openHandler = mainWindowSource.slice(mainWindowSource.indexOf('setWindowOpenHandler'));
  assert.ok(/mainWindowOpenTarget\(url, dynamicServerUrl\)/.test(openHandler));
  assert.ok(/if \(target\.action === 'console'\) openConsoleWindow\(target\.launch\);/.test(openHandler));
  assert.ok(/else if \(externalOpenAllowed\(url\)\) shell\.openExternal\(url\);/.test(openHandler));
  assert.ok(/return \{ action: 'deny' \};/.test(openHandler));
  const navigation = mainWindowSource.slice(mainWindowSource.indexOf('const guardNavigation = '));
  assert.ok(/mainWindowNavigationAction\(url, dynamicServerUrl\)/.test(navigation));
  assert.ok(joined(/if \(action === 'allow'\) return;\s*event\.preventDefault\(\);\s*/,
    /if \(action === 'external'\) shell\.openExternal\(url\);/).test(navigation));
  assert.ok(/if \(isMainFrame === false\) return;/.test(navigation));
  assert.ok(/on\('will-navigate', guardNavigation\)/.test(mainWindowSource));
  assert.ok(/on\('will-redirect', guardNavigation\)/.test(mainWindowSource));
  assert.equal(mainWindowSource.match(/shell\.openExternal\(/g).length, 2, 'no unguarded way out of the main window');
});

test('a blank popup of the main window has no preload, no app ipc and never navigates', () => {
  assert.ok(joined(/if \(target\.action === 'blank'\) return \{ action: 'allow', /,
    /overrideBrowserWindowOptions: BLANK_POPUP_OPTIONS \};/).test(mainWindowSource));
  assert.ok(/on\('did-create-window', \(popup\) => guardBlankPopup\(popup\)\)/.test(mainWindowSource));
  const preferences = blankPopupSource.slice(0, blankPopupSource.indexOf('};'));
  assert.ok(/preload: undefined/.test(preferences));
  assert.ok(/sandbox: true/.test(preferences));
  assert.ok(/contextIsolation: true/.test(preferences));
  assert.ok(/nodeIntegration: false/.test(preferences));
  assert.ok(/popupWebContentsIds\.add\(contentsId\)/.test(blankPopupSource));
  assert.ok(/popupWebContentsIds\.delete\(contentsId\)/.test(blankPopupSource));
  assert.ok(/contents\.setWindowOpenHandler\(\(\) => \(\{ action: 'deny' \}\)\)/.test(blankPopupSource));
  assert.ok(joined(/const leavePopup = \(event, url\) => \{\s*event\.preventDefault\(\);\s*/,
    /if \(blankPopupLinkAllowed\(url\)\) shell\.openExternal\(url\);/).test(blankPopupSource));
  assert.ok(/contents\.on\('will-navigate', leavePopup\)/.test(blankPopupSource));
  assert.ok(/contents\.on\('will-redirect', leavePopup\)/.test(blankPopupSource));
  assert.equal(blankPopupSource.match(/shell\.openExternal\(/g).length, 1);
});

test('the console window guards navigation, redirects, new windows and permissions', () => {
  assert.ok(joined(/consoleSession\.setPermissionRequestHandler\(\(webContents, permission, callback\) => \{\s*/,
    /callback\(consolePermissionAllowed\(permission\)\);/).test(consoleWindowSource));
  assert.ok(joined(/consoleSession\.setPermissionCheckHandler\(\(webContents, permission\) => /,
    /consolePermissionAllowed\(permission\)\)/).test(consoleWindowSource));
  assert.ok(/consoleNavigationAction\(url, \{ rootUrl: dynamicServerUrl, pinnedOrigin \}\)/.test(consoleWindowSource));
  assert.ok(/if \(action === 'allow'\) return;\s*event\.preventDefault\(\);/.test(consoleWindowSource));
  assert.ok(/contents\.on\('will-navigate', guardNavigation\)/.test(consoleWindowSource));
  assert.ok(/contents\.on\('will-redirect', guardNavigation\)/.test(consoleWindowSource));
  assert.ok(joined(/contents\.on\('did-navigate',[\s\S]*pinnedOriginAfter\(url,[\s\S]*/,
    /consolePinnedOrigins\.set\(launch\.serverName, pinnedOrigin\)/).test(consoleWindowSource));
  assert.ok(joined(/contents\.setWindowOpenHandler\(\(\{ url \}\) => \{\s*/,
    /if \(consoleChildOpenGoesToBrowser\(url\)\) shell\.openExternal\(url\);\s*return \{ action: 'deny' \};/)
    .test(consoleWindowSource));
  assert.ok(/consoleWebContentsIds\.add\(contentsId\)/.test(consoleWindowSource));
  assert.ok(/consoleWebContentsIds\.delete\(contentsId\)/.test(consoleWindowSource));
});

test('the server is given a random shutdown token and the shutdown request carries it', () => {
  assert.ok(/const SHUTDOWN_TOKEN = crypto\.randomBytes\(32\)\.toString\('hex'\);/.test(source));
  const start = sourceBetween('function startSpringServer()', '\nfunction startSpringServerWhenSecretsReady');
  assert.ok(/spawnConfig\.env\.SPRING_AI_PLAYGROUND_DESKTOP_SHUTDOWN_TOKEN = SHUTDOWN_TOKEN;/.test(start));
  const shutdown = sourceBetween('async function tryActuatorShutdown()', '\n}\n');
  assert.ok(joined(/\/actuator\/shutdown`, \{\s*method: 'POST',\s*/,
    /headers: \{ 'X-Playground-Shutdown-Token': SHUTDOWN_TOKEN \},/).test(shutdown));
  assert.equal(source.match(/\bSHUTDOWN_TOKEN\b/g).length, 3, 'the token is not logged or sent anywhere else');
});

test('the preferred model handler refuses a name that is not a model file and keeps the old choice', async () => {
  const whisperManager = whisperManagerStub();
  const logged = [];
  const handler = buildHandler('stt:set-preferred-model', whisperManager, logged);

  assert.deepEqual(await handler({}, { filename: '../../.zshrc' }),
    { ok: false, error: 'Not a whisper model file name: ../../.zshrc' });
  assert.deepEqual(await handler({}, { filename: '  ' }), { ok: false, error: 'filename required' });
  assert.deepEqual(whisperManager.calls, []);
  assert.deepEqual(logged, []);

  assert.deepEqual(await handler({}, { filename: ' ggml-tiny.bin ' }), { ok: true, filename: 'ggml-tiny.bin' });
  assert.deepEqual(whisperManager.calls, ['prefer ggml-tiny.bin']);
});

test('the download handler refuses a name that is not a model file before anything is downloaded', async () => {
  const whisperManager = whisperManagerStub();
  const handler = buildHandler('stt:download-model', whisperManager, []);

  assert.deepEqual(await handler(senderStub(), { filename: '../../Library/LaunchAgents/x.plist' }),
    { ok: false, error: 'Not a whisper model file name: ../../Library/LaunchAgents/x.plist' });
  assert.deepEqual(whisperManager.calls, []);

  const accepted = await handler(senderStub(), { filename: 'ggml-tiny.bin' });
  assert.equal(accepted.ok, true);
  assert.deepEqual(whisperManager.calls,
    [`download ${path.join('/home/someone/.spring-ai-playground/whisper', 'ggml-tiny.bin')}`]);
});

test('the status handler refuses a model name that is not a model file', async () => {
  const whisperManager = {
    isModelFilename,
    getInstallationStatus: (options) => ({ asked: options }),
  };
  const handler = buildHandler('stt:status', whisperManager, []);
  await assert.rejects(handler({}, { modelFilename: '../../.ssh/id_rsa' }), /Not a whisper model file name/);
  assert.deepEqual(await handler({}, { modelFilename: 'ggml-tiny.bin' }),
    { asked: { modelFilename: 'ggml-tiny.bin' } });
  assert.deepEqual(await handler({}, undefined), { asked: {} });
});

test('the ollama manager opens only ollama.com links outside the app', () => {
  const ollamaLinkTarget = new Function(`${sourceBetween('function ollamaLinkTarget(', '\n}\n')}\n}\n`
    + 'return ollamaLinkTarget;')();
  assert.equal(ollamaLinkTarget('https://ollama.com/search?q=llama'), 'https://ollama.com/search?q=llama');
  assert.equal(ollamaLinkTarget(undefined), 'https://ollama.com/search');
  for (const url of ['file:///Applications/Calculator.app', 'http://ollama.com/search',
    'https://ollama.com.evil.example/', 'https://evil.example/', 'smb://host/share', 'not a url']) {
    assert.equal(ollamaLinkTarget(url), null, url);
  }
  const handler = handlerSource('ollama-manager:open-external');
  assert.ok(/const target = ollamaLinkTarget\(url\);\s*if \(!target\) return/.test(handler));
});

test('a readiness retry replaces the running check loop and never opens a second main window', () => {
  const retry = handlerSource('app:retry-launch-readiness');
  assert.ok(/if \(mainWindow && !mainWindow\.isDestroyed\(\)\) return \{ ok: true \};/.test(retry));
  assert.ok(/startReadinessLoop\(currentLaunchToken\);/.test(retry));
  assert.ok(!/checkServerReady\(/.test(retry));
  const start = sourceBetween('function startReadinessLoop(', '\n}\n');
  assert.ok(/checkServerReady\(launchToken, \+\+readinessLoopId\);/.test(start));
  assert.ok(/loopId !== readinessLoopId/.test(sourceBetween('function readinessLoopStale(', '\n}\n')));
  const open = sourceBetween('function openMainWindowWhenReady(', '\n}\n');
  assert.ok(joined(/if \(readinessLoopStale\(launchToken, loopId\)\) return;\s*/,
    /if \(mainWindow && !mainWindow\.isDestroyed\(\)\) return;\s*createMainWindow\(\);/).test(open));
  const loop = sourceBetween('function checkServerReady(launchToken, loopId) {',
    '\nfunction launchApplicationWithConfig(');
  assert.ok(!/createMainWindow\(/.test(loop), 'the loop opens the window only through openMainWindowWhenReady');
  assert.ok(!/launchToken !== currentLaunchToken/.test(loop), 'every stale check also compares the loop id');
});

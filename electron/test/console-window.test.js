'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const {
  consoleLaunchTarget, consoleNavigationAction, pinnedOriginAfter, consolePermissionAllowed, loggableUrl,
  ipcAllowedFor, mainWindowOpenTarget, isAiAppLink, consoleChildOpenGoesToBrowser, reuseConsoleWindow,
  blankPopupLinkAllowed,
  mainWindowMayInvoke, mainWindowNavigationAction, externalOpenAllowed,
} = require('../console-window');

const ROOT = 'http://localhost:51234';

test('only a launch link on the root origin opens a console window', () => {
  assert.deepEqual(consoleLaunchTarget(`${ROOT}/ui/console/cafe-desk`, ROOT), {
    serverName: 'cafe-desk', url: `${ROOT}/ui/console/cafe-desk`, partition: 'saip-console:cafe-desk',
  });
  assert.equal(consoleLaunchTarget('http://evil.example/ui/console/cafe-desk', ROOT), null);
  assert.equal(consoleLaunchTarget(`${ROOT}/ui/login`, ROOT), null);
  assert.equal(consoleLaunchTarget(`${ROOT}/ui/console/`, ROOT), null);
  assert.equal(consoleLaunchTarget(`${ROOT}/ui/console/a/b`, ROOT), null);
  assert.equal(consoleLaunchTarget(`${ROOT}/ui/console/%2e%2e`, ROOT), null);
  assert.equal(consoleLaunchTarget('javascript:alert(1)', ROOT), null);
  assert.equal(consoleLaunchTarget(`${ROOT}/ui/console/cafe-desk`, null), null);
});

test('the first hops are allowed, then the window is pinned to the console origin', () => {
  const child = 'http://localhost:18282';
  let pinnedOrigin = null;
  assert.equal(consoleNavigationAction(`${child}/ui/enter?code=x`, { rootUrl: ROOT, pinnedOrigin }), 'allow');
  pinnedOrigin = pinnedOriginAfter(`${ROOT}/ui/console/cafe-desk`, { rootUrl: ROOT, pinnedOrigin });
  assert.equal(pinnedOrigin, null, 'the launch page on the root does not pin the window');
  pinnedOrigin = pinnedOriginAfter(`${child}/`, { rootUrl: ROOT, pinnedOrigin });
  assert.equal(pinnedOrigin, child);
  assert.equal(pinnedOriginAfter('http://other.example/', { rootUrl: ROOT, pinnedOrigin }), child);

  assert.equal(consoleNavigationAction(`${child}/observability`, { rootUrl: ROOT, pinnedOrigin }), 'allow');
  assert.equal(consoleNavigationAction(`${ROOT}/`, { rootUrl: ROOT, pinnedOrigin }), 'focus-root');
  assert.equal(consoleNavigationAction('https://evil.example/', { rootUrl: ROOT, pinnedOrigin }), 'external');
  assert.equal(consoleNavigationAction('http://localhost:18283/', { rootUrl: ROOT, pinnedOrigin }), 'external');
  assert.equal(consoleNavigationAction('file:///etc/passwd', { rootUrl: ROOT, pinnedOrigin }), 'deny');
  assert.equal(consoleNavigationAction('javascript:alert(1)', { rootUrl: ROOT, pinnedOrigin: null }), 'deny');
});

test('before the console answers, the window only follows the launch link and never shows the root app', () => {
  const unpinned = { rootUrl: ROOT, pinnedOrigin: null };
  assert.equal(consoleNavigationAction(`${ROOT}/ui/console/cafe-desk`, unpinned), 'allow');
  assert.equal(consoleNavigationAction(`${ROOT}/shipyard`, unpinned), 'focus-root', 'the link on a failure page');
  assert.equal(consoleNavigationAction(`${ROOT}/`, unpinned), 'focus-root');
  const pinned = { rootUrl: ROOT, pinnedOrigin: 'http://localhost:18282' };
  assert.equal(consoleNavigationAction(`${ROOT}/ui/console/cafe-desk`, pinned), 'focus-root',
    'a pinned window does not go back through the root');
});

test('a failed load is logged without its query string', () => {
  assert.equal(loggableUrl('http://localhost:18282/ui/enter?code=secret'), 'http://localhost:18282/ui/enter');
  assert.equal(loggableUrl('not a url'), 'unparsable address');
});

test('a console window is granted clipboard writes and nothing else', () => {
  assert.equal(consolePermissionAllowed('clipboard-sanitized-write'), true);
  for (const permission of ['media', 'geolocation', 'notifications', 'clipboard-read', 'openExternal']) {
    assert.equal(consolePermissionAllowed(permission), false, permission);
  }
});

test('the console window is created without a preload and inside the sandbox', () => {
  const source = fs.readFileSync(path.join(__dirname, '..', 'main.js'), 'utf8');
  const start = source.indexOf('function openConsoleWindow(launch)');
  const body = source.slice(start, source.indexOf('function focusRootWindow()', start));
  assert.ok(start > 0 && body.length > 0);
  assert.ok(!/preload\s*:/.test(body), 'no preload script');
  assert.ok(/sandbox:\s*true/.test(body));
  assert.ok(/contextIsolation:\s*true/.test(body));
  assert.ok(/nodeIntegration:\s*false/.test(body));
  assert.ok(/session:\s*consoleSession/.test(body));
  const preload = fs.readFileSync(path.join(__dirname, '..', 'preload.js'), 'utf8');
  assert.ok(!preload.includes('console:'), 'the main preload exposes no console channel');
});

test('a console window is refused every app ipc channel while other windows keep them', () => {
  const consoleWebContentsIds = new Set([7, 9]);
  assert.equal(ipcAllowedFor(7, consoleWebContentsIds), false);
  assert.equal(ipcAllowedFor(9, consoleWebContentsIds), false);
  assert.equal(ipcAllowedFor(1, consoleWebContentsIds), true);
  assert.equal(ipcAllowedFor(7, new Set()), true);
});

test('the app ipc guard is installed before the first handler and asks ipcAllowedFor', () => {
  const source = fs.readFileSync(path.join(__dirname, '..', 'main.js'), 'utf8');
  const guard = source.indexOf('ipcMain.handle = ');
  const firstHandler = source.indexOf('ipcMain.handle(');
  assert.ok(guard > 0 && firstHandler > guard);
  const guardSource = source.slice(guard, firstHandler);
  assert.ok(/if \(!ipcAllowedFor\(event\.sender\.id, consoleWebContentsIds\)\)/.test(guardSource));
  assert.ok(/if \(!ipcAllowedFor\(event\.sender\.id, popupWebContentsIds\)\)/.test(guardSource));
});

test('the main window sends a launch link to a console window and everything else to the browser', () => {
  assert.deepEqual(mainWindowOpenTarget(`${ROOT}/ui/console/cafe-desk`, ROOT), {
    action: 'console',
    launch: { serverName: 'cafe-desk', url: `${ROOT}/ui/console/cafe-desk`, partition: 'saip-console:cafe-desk' },
  });
  assert.deepEqual(mainWindowOpenTarget('https://docs.example/guide', ROOT), { action: 'external' });
  assert.deepEqual(mainWindowOpenTarget('http://evil.example/ui/console/cafe-desk', ROOT), { action: 'external' });
});

test('a blank window from the main window is opened for printing and chart links', () => {
  assert.deepEqual(mainWindowOpenTarget('about:blank', ROOT), { action: 'blank' });
  assert.deepEqual(mainWindowOpenTarget('', ROOT), { action: 'blank' });
  assert.deepEqual(mainWindowOpenTarget('about:blank#x', ROOT), { action: 'external' });
  assert.equal(blankPopupLinkAllowed('https://echarts.example/'), true);
  assert.equal(blankPopupLinkAllowed('file:///etc/passwd'), false);
  assert.equal(blankPopupLinkAllowed('javascript:alert(1)'), false);
  assert.equal(blankPopupLinkAllowed('vscode:mcp/install'), false);
});

test('a console name follows the server name rule without a length limit', () => {
  const longName = 'a'.repeat(100);
  assert.equal(consoleLaunchTarget(`${ROOT}/ui/console/${longName}`, ROOT).serverName, longName);
  assert.equal(consoleLaunchTarget(`${ROOT}/ui/console/.hidden`, ROOT), null);
  assert.equal(consoleLaunchTarget(`${ROOT}/ui/console/a%20b`, ROOT), null);
});

test('only the install links of AI apps leave the main window for the operating system', () => {
  for (const url of ['vscode:mcp/install?%7B%7D', 'vscode-insiders:mcp/install?%7B%7D', 'lmstudio://add_mcp?name=a',
    'cursor://anysphere.cursor-deeplink/mcp/install?name=a', 'goose://extension?url=a',
    'trae://trae.ai-ide/mcp-import']) {
    assert.equal(isAiAppLink(url), true, url);
  }
  for (const url of [`${ROOT}/mcp-server`, 'https://docs.example/', 'file:///etc/passwd', 'javascript:alert(1)',
    'ms-settings:privacy', 'not a url', null]) {
    assert.equal(isAiAppLink(url), false, String(url));
  }
});

test('a console window opens only http and https links in the browser', () => {
  assert.equal(consoleChildOpenGoesToBrowser('https://docs.example/'), true);
  assert.equal(consoleChildOpenGoesToBrowser('http://localhost:18282/'), true);
  for (const url of ['file:///etc/passwd', 'javascript:alert(1)', 'mailto:someone@example.com', 'not a url', null]) {
    assert.equal(consoleChildOpenGoesToBrowser(url), false, String(url));
  }
});

function fakeWindow({ destroyed = false, minimized = false } = {}) {
  const calls = [];
  return {
    calls,
    isDestroyed: () => destroyed,
    isMinimized: () => minimized,
    loadURL: (url) => calls.push(`load ${url}`),
    restore: () => calls.push('restore'),
    show: () => calls.push('show'),
    focus: () => calls.push('focus'),
  };
}

test('opening a console again reuses its window, reloads the launch link and drops the pinned origin', () => {
  const launch = consoleLaunchTarget(`${ROOT}/ui/console/cafe-desk`, ROOT);
  const pinnedOrigins = new Map([['cafe-desk', 'http://localhost:18282'], ['other', 'http://localhost:18283']]);
  const existing = fakeWindow({ minimized: true });
  assert.equal(reuseConsoleWindow(existing, launch, pinnedOrigins), true);
  assert.deepEqual(existing.calls, [`load ${launch.url}`, 'restore', 'show', 'focus']);
  assert.equal(pinnedOrigins.has('cafe-desk'), false);
  assert.equal(pinnedOrigins.get('other'), 'http://localhost:18283');

  const shown = fakeWindow();
  reuseConsoleWindow(shown, launch, new Map());
  assert.deepEqual(shown.calls, [`load ${launch.url}`, 'show', 'focus']);
});

test('a missing or closed console window is not reused', () => {
  const launch = consoleLaunchTarget(`${ROOT}/ui/console/cafe-desk`, ROOT);
  const pinnedOrigins = new Map([['cafe-desk', 'http://localhost:18282']]);
  assert.equal(reuseConsoleWindow(undefined, launch, pinnedOrigins), false);
  const destroyed = fakeWindow({ destroyed: true });
  assert.equal(reuseConsoleWindow(destroyed, launch, pinnedOrigins), false);
  assert.deepEqual(destroyed.calls, []);
  assert.equal(pinnedOrigins.get('cafe-desk'), 'http://localhost:18282');
});

test('the main window may only call the channels its pages use', () => {
  for (const channel of ['calendar:open-ics', 'config:open-section', 'stt:transcribe']) {
    assert.equal(mainWindowMayInvoke(channel), true, channel);
  }
  for (const channel of ['config:launch', 'config:save', 'config:load', 'stt:download-model',
    'app:restart-to-config']) {
    assert.equal(mainWindowMayInvoke(channel), false, channel);
  }
});

test('the main window preload exposes exactly the channels the main process allows', () => {
  const preload = fs.readFileSync(path.join(__dirname, '..', 'main-window-preload.js'), 'utf8');
  const listed = preload.match(/ALLOWED_INVOKE = new Set\(\[([^\]]*)\]\)/)[1].match(/'[^']+'/g)
    .map((quoted) => quoted.slice(1, -1));
  assert.deepEqual(listed.filter((channel) => !mainWindowMayInvoke(channel)), []);
  assert.equal(listed.length, 3);
});

test('the main window stays on the app and sends other addresses out', () => {
  assert.equal(mainWindowNavigationAction(`${ROOT}/chat`, ROOT), 'allow');
  assert.equal(mainWindowNavigationAction('https://attacker.example/', ROOT), 'external');
  assert.equal(mainWindowNavigationAction('http://localhost:9999/', ROOT), 'external');
  assert.equal(mainWindowNavigationAction('vscode:mcp/install?x', ROOT), 'external');
  assert.equal(mainWindowNavigationAction('file:///etc/passwd', ROOT), 'deny');
  assert.equal(mainWindowNavigationAction('javascript:alert(1)', ROOT), 'deny');
});

test('only web, mail and AI app links are opened outside the app', () => {
  assert.equal(externalOpenAllowed('https://example.com'), true);
  assert.equal(externalOpenAllowed('mailto:someone@example.com'), true);
  assert.equal(externalOpenAllowed('cursor:anysphere.cursor-deeplink/mcp/install'), true);
  assert.equal(externalOpenAllowed('file:///Applications/Calculator.app'), false);
  assert.equal(externalOpenAllowed('smb://host/share'), false);
  assert.equal(externalOpenAllowed('not a url'), false);
});

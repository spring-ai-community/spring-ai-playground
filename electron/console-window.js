'use strict';

const CONSOLE_LAUNCH_PREFIX = '/ui/console/';
const CONSOLE_PARTITION_PREFIX = 'saip-console:';
const ALLOWED_CONSOLE_PERMISSIONS = new Set(['clipboard-sanitized-write']);
const MAIN_WINDOW_CHANNELS = new Set(['calendar:open-ics', 'config:open-section', 'stt:transcribe']);
const EXTERNAL_PROTOCOLS = new Set(['http:', 'https:', 'mailto:']);
const AI_APP_LINK_PROTOCOLS = new Set(['vscode:', 'vscode-insiders:', 'cursor:', 'goose:', 'lmstudio:', 'trae:']);

function parseHttpUrl(value) {
  if (typeof value !== 'string') return null;
  try {
    const parsed = new URL(value.trim());
    return parsed.protocol === 'http:' || parsed.protocol === 'https:' ? parsed : null;
  } catch {
    return null;
  }
}

function consoleLaunchTarget(url, rootUrl) {
  const target = parseHttpUrl(url);
  const root = parseHttpUrl(rootUrl);
  if (!target || !root || target.origin !== root.origin) return null;
  if (!target.pathname.startsWith(CONSOLE_LAUNCH_PREFIX)) return null;
  let serverName;
  try {
    serverName = decodeURIComponent(target.pathname.slice(CONSOLE_LAUNCH_PREFIX.length));
  } catch {
    return null;
  }
  if (!/^[A-Za-z0-9][A-Za-z0-9._-]*$/.test(serverName)) return null;
  return { serverName, url: target.toString(), partition: CONSOLE_PARTITION_PREFIX + serverName };
}

function consoleNavigationAction(url, { rootUrl, pinnedOrigin }) {
  const target = parseHttpUrl(url);
  if (!target) return 'deny';
  const root = parseHttpUrl(rootUrl);
  if (root && target.origin === root.origin) {
    return !pinnedOrigin && target.pathname.startsWith(CONSOLE_LAUNCH_PREFIX) ? 'allow' : 'focus-root';
  }
  return !pinnedOrigin || target.origin === pinnedOrigin ? 'allow' : 'external';
}

function loggableUrl(url) {
  const target = parseHttpUrl(url);
  return target ? target.origin + target.pathname : 'unparsable address';
}

function pinnedOriginAfter(url, { rootUrl, pinnedOrigin }) {
  if (pinnedOrigin) return pinnedOrigin;
  const target = parseHttpUrl(url);
  const root = parseHttpUrl(rootUrl);
  if (!target || (root && target.origin === root.origin)) return null;
  return target.origin;
}

function consolePermissionAllowed(permission) {
  return ALLOWED_CONSOLE_PERMISSIONS.has(permission);
}

function ipcAllowedFor(senderId, consoleWebContentsIds) {
  return !consoleWebContentsIds.has(senderId);
}

function mainWindowOpenTarget(url, rootUrl) {
  if (url === '' || url === 'about:blank') return { action: 'blank' };
  const launch = consoleLaunchTarget(url, rootUrl);
  return launch ? { action: 'console', launch } : { action: 'external' };
}

function mainWindowMayInvoke(channel) {
  return MAIN_WINDOW_CHANNELS.has(channel);
}

function mainWindowNavigationAction(url, rootUrl) {
  const target = parseHttpUrl(url);
  const root = parseHttpUrl(rootUrl);
  if (target && root && target.origin === root.origin) return 'allow';
  if (isAiAppLink(url) || externalOpenAllowed(url)) return 'external';
  return 'deny';
}

function externalOpenAllowed(url) {
  try {
    const protocol = new URL(String(url)).protocol;
    return EXTERNAL_PROTOCOLS.has(protocol) || AI_APP_LINK_PROTOCOLS.has(protocol);
  } catch {
    return false;
  }
}

function isAiAppLink(url) {
  try {
    return AI_APP_LINK_PROTOCOLS.has(new URL(String(url)).protocol);
  } catch {
    return false;
  }
}

function consoleChildOpenGoesToBrowser(url) {
  return parseHttpUrl(url) !== null;
}

function blankPopupLinkAllowed(url) {
  return parseHttpUrl(url) !== null;
}

function reuseConsoleWindow(existing, launch, pinnedOrigins) {
  if (!existing || existing.isDestroyed()) return false;
  pinnedOrigins.delete(launch.serverName);
  existing.loadURL(launch.url);
  if (existing.isMinimized()) existing.restore();
  existing.show();
  existing.focus();
  return true;
}

module.exports = {
  CONSOLE_LAUNCH_PREFIX,
  consoleLaunchTarget,
  consoleNavigationAction,
  pinnedOriginAfter,
  consolePermissionAllowed,
  loggableUrl,
  ipcAllowedFor,
  mainWindowMayInvoke,
  mainWindowNavigationAction,
  externalOpenAllowed,
  mainWindowOpenTarget,
  isAiAppLink,
  consoleChildOpenGoesToBrowser,
  blankPopupLinkAllowed,
  reuseConsoleWindow,
};

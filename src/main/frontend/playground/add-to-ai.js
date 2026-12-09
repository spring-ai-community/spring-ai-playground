import { openAddToAi } from 'mcp-inspector-web/add-to-ai';

const THEME_STYLE_ID = 'playground-add-to-ai-theme';

const THEME_CSS = `:root{
  --mcpi-ink:var(--lumo-body-text-color);
  --mcpi-mute:var(--lumo-secondary-text-color);
  --mcpi-rule:var(--lumo-contrast-20pct);
  --mcpi-card:var(--lumo-base-color);
  --mcpi-tint:var(--lumo-contrast-5pct);
  --mcpi-inv:var(--lumo-base-color);
  --mcpi-accent:var(--lumo-primary-text-color);
  --mcpi-accent2:var(--lumo-error-text-color);
  --mcpi-accent3:var(--lumo-success-text-color);
  --mcpi-sans:var(--lumo-font-family);
}`;

const LOCAL_ADDRESS_STRINGS = {
  g_app: 'Chat apps (on their websites; they need a public address and cannot reach this computer)',
};

function applyTheme() {
  if (document.getElementById(THEME_STYLE_ID)) return;
  const style = document.createElement('style');
  style.id = THEME_STYLE_ID;
  style.textContent = THEME_CSS;
  document.head.append(style);
}

function isLocalAddress(url) {
  let host;
  try {
    host = new URL(url).hostname.toLowerCase().replace(/^\[|\]$/g, '');
  } catch {
    return false;
  }
  if (host === 'localhost' || host.endsWith('.localhost') || host.endsWith('.local')
      || host === '0.0.0.0' || host === '::1') return true;
  if (/^(127|10)\.\d+\.\d+\.\d+$/.test(host) || /^192\.168\.\d+\.\d+$/.test(host)
      || /^169\.254\.\d+\.\d+$/.test(host)) return true;
  const privateRange = /^172\.(\d+)\.\d+\.\d+$/.exec(host);
  return privateRange !== null && Number(privateRange[1]) >= 16 && Number(privateRange[1]) <= 31;
}

function isWindows() {
  const platform = (navigator.userAgentData && navigator.userAgentData.platform) || navigator.platform || '';
  return /^win/i.test(platform);
}

function serverOf(name, url, bearerToken, tokenRequired) {
  const server = { name, url };
  if (bearerToken) server.headers = { Authorization: 'Bearer ' + bearerToken };
  else if (tokenRequired) server.header = 'Authorization';
  return server;
}

window.playgroundAddToAi = {
  isLocalAddress,
  serverOf,
  open(name, url, bearerToken, tokenRequired, verified, appIcons) {
    applyTheme();
    const options = { lang: 'en', verified: Boolean(verified), ui: isLocalAddress(url) ? LOCAL_ADDRESS_STRINGS : {} };
    if (isWindows()) options.shell = 'powershell';
    if (!appIcons) options.icons = false;
    return openAddToAi(serverOf(name, url, bearerToken, tokenRequired), options);
  },
};

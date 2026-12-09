'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const path = require('node:path');
const { launcherAssetPath } = require('../launcher-config');

const electronDir = path.resolve(__dirname, '..');

test('the launcher asset server serves files only from the app folder', () => {
  assert.equal(launcherAssetPath('/'), path.join(electronDir, 'index.html'));
  assert.equal(launcherAssetPath('/splash.html?telemetry=0'), path.join(electronDir, 'splash.html'));
  for (const requestUrl of ['/../../../etc/passwd', '/%2e%2e/%2e%2e/etc/passwd', '/static/../../x']) {
    const resolved = launcherAssetPath(requestUrl);
    assert.ok(resolved === null || resolved.startsWith(electronDir + path.sep), requestUrl);
  }
  assert.equal(launcherAssetPath('/a%00b'), null);
  assert.equal(launcherAssetPath('/%E0%A4%A'), null);
});

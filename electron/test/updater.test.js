'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const updaterPath = path.join(__dirname, '..', 'updater.js');
const updaterSource = fs.readFileSync(updaterPath, 'utf8');

function loadUpdater() {
  const loaded = { exports: {} };
  const stubRequire = (name) => (name === 'electron' ? { app: {}, net: {} } : require(name));
  new Function('require', 'module', 'exports', updaterSource)(stubRequire, loaded, loaded.exports);
  return loaded.exports;
}

const { isOfferedVersionNewer } = loadUpdater();

test('an offered update is installed only when it is newer than the running version', () => {
  assert.equal(isOfferedVersionNewer('0.2.0-M16', '0.2.0-M15'), true);
  assert.equal(isOfferedVersionNewer('0.2.0-M10', '0.2.0-M9'), true);
  assert.equal(isOfferedVersionNewer('0.2.0-RC1', '0.2.0-M15'), true);
  assert.equal(isOfferedVersionNewer('0.2.0', '0.2.0-RC1'), true);
  assert.equal(isOfferedVersionNewer('v1.0.0', '0.2.0'), true);
  assert.equal(isOfferedVersionNewer('0.2.0-M15', '0.2.0-M15'), false);
  assert.equal(isOfferedVersionNewer('0.2.0-M14', '0.2.0-M15'), false);
  assert.equal(isOfferedVersionNewer('0.1.9', '0.2.0-M15'), false);
  assert.equal(isOfferedVersionNewer('0.3.0-beta', '0.2.0'), false);
  assert.equal(isOfferedVersionNewer(undefined, '0.2.0'), false);
});

test('the downloaded package is checked against the running version before it is fetched', () => {
  const download = updaterSource.slice(updaterSource.indexOf('async function downloadUpdatePackage('));
  const versionCheck = download.indexOf('isOfferedVersionNewer(check.updateInfo.version, app.getVersion())');
  assert.ok(versionCheck > 0 && versionCheck < download.indexOf('autoUpdater.downloadUpdate()'));
});

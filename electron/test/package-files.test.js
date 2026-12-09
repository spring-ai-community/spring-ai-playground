'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const electronDir = path.join(__dirname, '..');
const build = JSON.parse(fs.readFileSync(path.join(electronDir, 'package.json'), 'utf8')).build;
const WHISPER_DIST = 'node_modules/@kutalia/whisper-node-addon/dist/';
const PLATFORM_PREFIXES = ['darwin', 'win32', 'linux'];

function excludedPlatformPrefixes(patterns) {
  const excluded = new Set();
  for (const pattern of patterns) {
    if (!pattern.startsWith(`!${WHISPER_DIST}`)) continue;
    const rest = pattern.slice(`!${WHISPER_DIST}`.length);
    const whole = rest.match(/^(?:\{([^}]+)\}|(\w+))-\*\{,\/\*\*\}$/);
    if (!whole) continue;
    for (const name of whole[1] ? whole[1].split(',') : [whole[2]]) excluded.add(name);
  }
  return excluded;
}

for (const [builderKey, ownPrefix] of [['mac', 'darwin'], ['win', 'win32'], ['linux', 'linux']]) {
  test(`the ${builderKey} package keeps only its own whisper binary directory`, () => {
    const excluded = excludedPlatformPrefixes(build[builderKey].files);
    for (const prefix of PLATFORM_PREFIXES) {
      assert.equal(excluded.has(prefix), prefix !== ownPrefix, `${builderKey} ${prefix}`);
    }
  });
}

test('the mac package keeps only the darwin directory of the build arch', () => {
  assert.ok(build.mac.files.includes(`!${WHISPER_DIST}darwin-!(\${arch}){,/**}`));
});

test('every package drops the mac-<arch> source dirs that prepare-resources copies to darwin-<arch>', () => {
  assert.ok(build.files.includes(`!${WHISPER_DIST}mac-*{,/**}`));
  const script = fs.readFileSync(path.join(electronDir, 'scripts', 'prepare-resources.mjs'), 'utf8');
  assert.ok(script.includes('`mac-${addonArch}`'));
  assert.ok(script.includes('`darwin-${addonArch}`'));
  assert.ok(/fs\.cpSync\(macArchDir, darwinArchDir/.test(script));
});

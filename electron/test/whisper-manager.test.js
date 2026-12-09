'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const { isModelFilename, isModelDownloadUrl, isModelRedirectUrl, downloadModel } = require('../whisper-manager');

test('only ggml model file names are accepted', () => {
  for (const filename of ['ggml-tiny.bin', 'ggml-large-v3-turbo-q5_0.bin', 'ggml-medium-q5_0.bin']) {
    assert.equal(isModelFilename(filename), true, filename);
  }
  for (const filename of ['../../Library/LaunchAgents/x.plist', 'ggml-../x.bin', '/etc/ggml-x.bin', 'ggml-x.bin/..',
    '.zshrc', 'ggml-.bin', 'ggml-x..bin', null]) {
    assert.equal(isModelFilename(filename), false, String(filename));
  }
});

test('models are downloaded only from the whisper.cpp page on huggingface', () => {
  assert.equal(isModelDownloadUrl('https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin'), true);
  assert.equal(isModelDownloadUrl('http://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin'), false);
  assert.equal(isModelDownloadUrl('https://huggingface.co.evil.example/ggerganov/whisper.cpp/resolve/main/x'), false);
  assert.equal(isModelDownloadUrl('https://evil.example/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin'), false);
  assert.equal(isModelDownloadUrl('https://huggingface.co/someone/else/resolve/main/ggml-tiny.bin'), false);
  assert.equal(isModelDownloadUrl('not a url'), false);
});

test('a download outside the whisper folder is refused before anything is written', async () => {
  await assert.rejects(downloadModel({ url: 'https://evil.example/x', dest: '/tmp/ggml-x.bin' }), /huggingface/);
  await assert.rejects(downloadModel({
    url: 'https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin',
    dest: '/tmp/ggml-tiny.bin',
  }), /Not a whisper model file name/);
});

test('a model download follows redirects only to https hosts of huggingface', () => {
  for (const url of ['https://huggingface.co/api/resolve-cache/x', 'https://cdn-lfs.huggingface.co/repos/x',
    'https://cdn-lfs-us-1.hf.co/repos/x', 'https://cas-bridge.xethub.hf.co/xet-bridge-us/x']) {
    assert.equal(isModelRedirectUrl(url), true, url);
  }
  for (const url of ['http://cdn-lfs.huggingface.co/repos/x', 'https://evil.example/x',
    'https://huggingface.co.evil.example/x', 'https://evilhf.co/x', 'https://cdn-lfs.huggingface.co:8443/x',
    'file:///etc/passwd', 'not a url', undefined]) {
    assert.equal(isModelRedirectUrl(url), false, String(url));
  }
});

test('a redirect away from huggingface ends the download with an error instead of crashing', async (context) => {
  const https = require('node:https');
  const os = require('node:os');
  const fs = require('node:fs');
  const path = require('node:path');
  const home = fs.mkdtempSync(path.join(os.tmpdir(), 'whisper-home-'));
  const originalHome = process.env.HOME;
  const originalGet = https.get;
  const requested = [];
  context.after(() => {
    https.get = originalGet;
    process.env.HOME = originalHome;
    fs.rmSync(home, { recursive: true, force: true });
  });
  process.env.HOME = home;
  https.get = (options, onResponse) => {
    requested.push(options.hostname);
    setImmediate(() => onResponse({ statusCode: 302, headers: { location: 'http://evil.example/x' }, resume() {} }));
    return { on() {}, destroy() {} };
  };
  await assert.rejects(downloadModel({
    url: 'https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin',
  }), /redirected away from huggingface\.co/);
  assert.deepEqual(requested, ['huggingface.co']);
});

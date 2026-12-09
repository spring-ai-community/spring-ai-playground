'use strict';
const { contextBridge, ipcRenderer } = require('electron');

const ALLOWED_INVOKE = new Set(['calendar:open-ics', 'config:open-section', 'stt:transcribe']);

contextBridge.exposeInMainWorld('electronAPI', {
  invoke: (channel, ...args) => {
    if (!ALLOWED_INVOKE.has(channel)) {
      throw new Error(`Blocked IPC channel: ${channel}`);
    }

    return ipcRenderer.invoke(channel, ...args);
  },
  platform: process.platform,
  arch: process.arch,
});

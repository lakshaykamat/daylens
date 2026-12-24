// Requires MONGODB_TEST_URI. Uses and drops a uniquely named test database.
const { test, after } = require('node:test');
const assert = require('node:assert/strict');
const { spawn } = require('node:child_process');
const { randomBytes, randomUUID } = require('node:crypto');
const { createServer } = require('node:net');
const { MongoClient } = require('mongodb');

const uri = process.env.MONGODB_TEST_URI;
if (!uri) throw new Error('Set MONGODB_TEST_URI to run the integration test');
const database = 'daylens_test_' + randomUUID().replaceAll('-', '');
const token = randomBytes(32).toString('hex');
const client = new MongoClient(uri);
let server;

after(async () => {
  if (server) server.kill();
  try { await client.db(database).dropDatabase(); } finally { await client.close(); }
});

test('stores full records, retries safely and rejects stale writes', async () => {
  await client.connect();
  const listener = createServer();
  await new Promise(resolve => listener.listen(0, '127.0.0.1', resolve));
  const port = listener.address().port;
  await new Promise(resolve => listener.close(resolve));
  server = spawn(process.execPath, ['dist/main.js'], {
    env: { ...process.env, MONGODB_URI: uri, MONGODB_DB: database, API_TOKEN: token,
      HOST: '127.0.0.1', PORT: String(port) },
    stdio: 'ignore'
  });
  const url = `http://127.0.0.1:${port}/v1/devices/install_test`;
  const put = (path, body, auth = token) => fetch(url + path, {
    method: 'PUT', headers: { 'content-type': 'application/json', authorization: 'Bearer ' + auth },
    body: JSON.stringify(body)
  });
  let ready = false;
  for (let i = 0; i < 100; i++) {
    try { await put('', {}, 'invalid'); ready = true; break; } catch {}
    await new Promise(resolve => setTimeout(resolve, 100));
  }
  assert.ok(ready, 'API did not start');
  const settings = {
    settingsRevision: 1,
    settings: { theme: 'SYSTEM', reminders: true, historyStart: 0, lastSync: 0 },
    appRules: [{ packageName: 'com.example.app', category: null, limitMinutes: 30, notifiedDay: null }]
  };
  const device = {
    deviceName: 'My phone', manufacturer: 'Google', brand: 'google', model: 'Pixel',
    timeZone: 'UTC', appVersion: '1.0', androidVersion: '16', androidSdk: 36, revision: 1
  };
  const day = { revision: 1, apps: [{ packageName: 'com.example.app', start: 100, end: 200,
    beginsSession: true }], screen: [{ start: 100, end: 300 }], unlocks: [{ time: 100 }], deleted: false };
  assert.equal((await put('', settings, 'invalid')).status, 401);
  assert.equal((await fetch(url.replace('install_test', 'other_device') + '/settings', {
    method: 'PUT', headers: { 'content-type': 'application/json', authorization: 'Bearer ' + token },
    body: JSON.stringify(settings)
  })).status, 200);
  assert.equal((await put('/settings', settings)).status, 200);
  await client.db(database).collection('devices').insertOne({
    deviceId: 'install_test', settingsRevision: 1, settings: settings.settings, appRules: settings.appRules
  });
  assert.equal((await put('', device)).status, 200);
  assert.equal((await put('/usage/2024-01-01', { ...day, revision: 0 })).status, 400);
  assert.equal((await put('/usage/2024-01-01', day)).status, 200);
  assert.equal((await put('/usage/2024-01-01', { ...day, apps: [] })).status, 409);
  const original = await client.db(database).collection('usage_days').findOne({ deviceId: 'install_test' });
  assert.equal(original.apps[0].end, 200);
  assert.equal(original.unlocks[0].time, 100);
  assert.equal((await put('/usage/2024-01-01', day)).status, 200);
  const deleted = { revision: 2, apps: [], screen: [], unlocks: [], deleted: true };
  assert.equal((await put('/usage/2024-01-01', deleted)).status, 200);
  assert.equal((await put('/usage/2024-01-01', day)).status, 409);
  const saved = await client.db(database).collection('usage_days').findOne({ deviceId: 'install_test' });
  assert.equal(saved.revision, 2);
  assert.equal(saved.deleted, true);
  assert.equal(await client.db(database).collection('usage_days').countDocuments(), 1);
  const large = { ...day, apps: Array.from({ length: 3000 }, (_, i) => ({
    packageName: 'com.example.app' + i, start: i * 10, end: i * 10 + 5, beginsSession: true
  })) };
  assert.equal((await put('/usage/2024-01-02', large)).status, 200);
  const savedDevice = await client.db(database).collection('devices').findOne({ deviceId: 'install_test' });
  assert.equal(savedDevice.model, 'Pixel');
  assert.equal(savedDevice.appRules, undefined);
  assert.equal(savedDevice.settings, undefined);
  assert.equal((await client.db(database).collection('app_settings').findOne({ deviceId: 'install_test' }))
    .appRules[0].limitMinutes, 30);
});

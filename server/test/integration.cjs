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

test('uploads and deletes days and serves authenticated leaderboard rankings', async () => {
  await client.connect();
  const listener = createServer();
  await new Promise(resolve => listener.listen(0, '127.0.0.1', resolve));
  const port = listener.address().port;
  await new Promise(resolve => listener.close(resolve));
  server = spawn(process.execPath, ['dist/main.js'], {
    env: { ...process.env, MONGODB_URI: uri, MONGODB_DB: database, API_TOKEN: token,
      HOST: '127.0.0.1', PORT: String(port) }, stdio: 'ignore'
  });
  const url = `http://127.0.0.1:${port}/v1/devices/install_test/sync`;
  const upload = {
    device: { deviceName: 'Phone', manufacturer: 'Google', brand: 'google', model: 'Pixel',
      androidVersion: '16', androidSdk: 36, timeZone: 'UTC', appVersion: '1.0', leaderboardVisible: true },
    settings: { theme: 'SYSTEM', historyStart: 0, lastSync: 123, appRules: [] },
    days: [{ day: '2024-01-01', apps: [], screen: [{ start: 100, end: 300 }], unlocks: [], deleted: false }]
  };
  const post = (body, auth = token) => fetch(url, { method: 'POST',
    headers: { 'content-type': 'application/json', authorization: 'Bearer ' + auth }, body: JSON.stringify(body) });
  let ready = false;
  for (let i = 0; i < 100; i++) {
    try { await post(upload, 'invalid'); ready = true; break; } catch {}
    await new Promise(resolve => setTimeout(resolve, 100));
  }
  assert.ok(ready, 'API did not start');
  assert.equal((await post(upload, 'invalid')).status, 401);
  const response = await post(upload);
  assert.equal(response.status, 201);
  assert.deepEqual(await response.json(), { ok: true });
  assert.equal((await post(upload)).status, 201);
  const days = client.db(database).collection('usage_days');
  assert.equal(await days.countDocuments(), 1);
  assert.equal((await days.findOne({ deviceId: 'install_test' })).screen[0].end, 300);
  const today = new Date().toISOString().slice(0, 10);
  assert.equal((await post({ ...upload, days: [{ day: today, deleted: false, unlocks: [],
    screen: [{ start: 100, end: 500 }], apps: [{ packageName: 'com.example.app', start: 100, end: 300, beginsSession: true }] }] })).status, 201);
  const board = `http://127.0.0.1:${port}/v1/leaderboard`;
  assert.equal((await fetch(board)).status, 401);
  const auth = { authorization: 'Bearer ' + token };
  const getBoard = (deviceId, period = 'today') =>
    fetch(`${board}?period=${period}&deviceId=${deviceId}`, { headers: auth });
  assert.equal((await fetch(board, { headers: auth })).status, 400);
  assert.equal((await getBoard('unknown')).status, 403);
  assert.equal((await getBoard('install_test', 'month')).status, 400);
  const observer = await fetch(`http://127.0.0.1:${port}/v1/devices/observer/sync`, {
    method: 'POST',
    headers: { ...auth, 'content-type': 'application/json' },
    body: JSON.stringify({ ...upload, days: [] })
  });
  assert.equal(observer.status, 201);
  const ranking = await (await getBoard('install_test')).json();
  assert.equal(ranking.entries[0].screenTime, 400);
  assert.deepEqual(Object.keys(ranking.entries[0]).sort(), ['deviceId', 'deviceName', 'rank', 'screenTime']);
  const hide = `http://127.0.0.1:${port}/v1/devices/install_test/leaderboard/hide`;
  assert.equal((await fetch(hide, { method: 'POST' })).status, 401);
  assert.equal((await fetch(hide, { method: 'POST', headers: auth })).status, 201);
  assert.equal((await getBoard('install_test')).status, 403);
  const hiddenRanking = await (await getBoard('observer')).json();
  assert.deepEqual(hiddenRanking.entries, []);
  assert.equal(await days.countDocuments(), 2);
  assert.equal((await post({ ...upload, days: [] })).status, 201);
  const restoredRanking = await (await getBoard('install_test')).json();
  assert.equal(restoredRanking.entries[0].screenTime, 400);
  assert.equal((await post({ ...upload, days: [{ day: '2024-01-01', apps: [], screen: [],
    unlocks: [], deleted: true }] })).status, 201);
  assert.equal(await days.countDocuments(), 1);
  assert.equal((await post({ ...upload, days: [{ day: today, apps: [], screen: [],
    unlocks: [], deleted: true }] })).status, 201);
  assert.equal(await days.countDocuments(), 0);
  assert.equal((await post({ ...upload, days: [{ ...upload.days[0], day: 'invalid' }] })).status, 400);
});

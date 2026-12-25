import { test } from 'node:test';
import assert from 'node:assert/strict';
import { BadRequestException, UnauthorizedException, ExecutionContext } from '@nestjs/common';
import { AuthGuard } from './auth.guard';
import { MongoService } from './mongo.service';
import { uploadDocument } from './validation';

const upload = {
  device: { deviceName: 'Phone', manufacturer: 'Google', brand: 'google', model: 'Pixel',
    androidVersion: '16', androidSdk: 36, timeZone: 'UTC', appVersion: '1.0' },
  settings: { theme: 'SYSTEM', historyStart: 0, lastSync: 123,
    appRules: [{ packageName: 'com.example.app', category: null }] },
  days: [{ day: '2024-01-01', apps: [{ packageName: 'com.example.app', start: 100, end: 200, beginsSession: true }],
    screen: [{ start: 100, end: 300 }], unlocks: [{ time: 100 }], deleted: false }]
};

test('validates a complete upload', () => {
  const result = uploadDocument('install_abc', upload);
  assert.equal(result.device.deviceId, 'install_abc');
  assert.equal(result.settings.settings.theme, 'SYSTEM');
  assert.equal(result.days[0].apps[0].start, 100);
  assert.equal(result.days[0].unlocks[0].time, 100);
  assert.equal(result.device.leaderboardVisible, false);
});

test('requires an explicit visibility flag for leaderboard participation', () => {
  const device = { ...upload.device, leaderboardVisible: true };
  assert.equal(uploadDocument('install_abc', { ...upload, device }).device.leaderboardVisible, true);
  assert.throws(() => uploadDocument('install_abc', {
    ...upload,
    device: { ...device, leaderboardVisible: 'true' }
  }), BadRequestException);
});

test('rejects invalid dates, intervals, duplicate days and nonempty deletions', () => {
  const day = upload.days[0];
  for (const days of [
    [{ ...day, day: '2024-02-31' }],
    [{ ...day, screen: [{ start: 300, end: 100 }] }],
    [{ ...day, deleted: true }],
    [day, day]
  ]) assert.throws(() => uploadDocument('install_abc', { ...upload, days }), BadRequestException);
  assert.throws(() => uploadDocument('../other', upload), BadRequestException);
  assert.throws(() => uploadDocument('install_abc', { ...upload, settings: { ...upload.settings, theme: 'OTHER' } }),
    BadRequestException);
});

test('accepts empty day deletions and settings-only uploads', () => {
  const deletion = { day: '2024-01-01', apps: [], screen: [], unlocks: [], deleted: true };
  assert.equal(uploadDocument('install_abc', { ...upload, days: [deletion] }).days[0].deleted, true);
  assert.equal(uploadDocument('install_abc', { ...upload, days: [] }).days.length, 0);
});

test('writes the submitted documents and deletes cleared days', async () => {
  const calls: { operation: string; data: unknown }[] = [];
  const service = new MongoService();
  Object.assign(service, {
    devices: { replaceOne: async (...data: unknown[]) => { calls.push({ operation: 'device', data }); } },
    settings: { replaceOne: async (...data: unknown[]) => { calls.push({ operation: 'settings', data }); } },
    days: { bulkWrite: async (data: unknown) => { calls.push({ operation: 'days', data }); } }
  });
  const deletion = { day: '2024-01-02', apps: [], screen: [], unlocks: [], deleted: true };
  await service.upload(uploadDocument('install_abc', { ...upload, days: [...upload.days, deletion] }));
  assert.deepEqual(calls.map(call => call.operation), ['device', 'settings', 'days']);
  const operations = calls[2].data as { replaceOne?: unknown; deleteOne?: unknown }[];
  assert.ok(operations[0].replaceOne);
  assert.deepEqual(operations[1].deleteOne, { filter: { deviceId: 'install_abc', day: '2024-01-02' } });
});

test('requires the configured bearer token', () => {
  const previous = process.env.API_TOKEN;
  process.env.API_TOKEN = 'a'.repeat(32);
  try {
    const guard = new AuthGuard();
    const context = (authorization?: string) => ({
      switchToHttp: () => ({ getRequest: () => ({ headers: { authorization } }) })
    }) as unknown as ExecutionContext;
    assert.equal(guard.canActivate(context('Bearer ' + 'a'.repeat(32))), true);
    assert.throws(() => guard.canActivate(context()), UnauthorizedException);
    assert.throws(() => guard.canActivate(context('Bearer wrong')), UnauthorizedException);
  } finally {
    if (previous === undefined) delete process.env.API_TOKEN;
    else process.env.API_TOKEN = previous;
  }
});

import { test } from 'node:test';
import assert from 'node:assert/strict';
import { BadRequestException, UnauthorizedException, ExecutionContext } from '@nestjs/common';
import { AuthGuard } from './auth.guard';
import { deviceDocument, settingsDocument, usageDocument } from './validation';

const day = {
  revision: 1,
  apps: [{ packageName: 'com.example.app', start: 100, end: 200, beginsSession: true }],
  screen: [{ start: 100, end: 300 }],
  unlocks: [{ time: 100 }],
  deleted: false
};

test('preserves individual usage records and rejects invalid intervals', () => {
  const document = usageDocument('install_abc', '2024-01-01', day);
  assert.equal(document.apps[0].start, 100);
  assert.equal(document.unlocks[0].time, 100);
  assert.throws(() => usageDocument('install_abc', '2024-02-31', day), BadRequestException);
  assert.throws(() => usageDocument('install_abc', '2024-01-01',
    { ...day, screen: [{ start: 200, end: 100 }] }), BadRequestException);
  assert.throws(() => usageDocument('install_abc', '2024-01-01',
    { ...day, deleted: true }), BadRequestException);
  assert.throws(() => usageDocument('../other', '2024-01-01', day), BadRequestException);
});

test('validates settings and nullable rules', () => {
  const input = {
    settingsRevision: 2,
    settings: { theme: 'SYSTEM', reminders: true, historyStart: 0, lastSync: 0 },
    appRules: [{ packageName: 'com.example.app', category: null, limitMinutes: 60, notifiedDay: null }]
  };
  assert.equal(settingsDocument('install_abc', input).appRules[0].limitMinutes, 60);
  assert.throws(() => settingsDocument('install_abc', {
    ...input, appRules: [{ ...input.appRules[0], limitMinutes: -1 }]
  }), BadRequestException);
});

test('stores only hardware and system metadata in devices', () => {
  const device = deviceDocument('install_abc', {
    deviceName: 'My phone', manufacturer: 'Google', brand: 'google', model: 'Pixel',
    androidVersion: '16', androidSdk: 36, timeZone: 'UTC', appVersion: '1.0',
    revision: 1, settings: {}, appRules: []
  });
  assert.equal(device.model, 'Pixel');
  assert.equal('settings' in device, false);
  assert.equal('appRules' in device, false);
});

test('requires the configured bearer token', () => {
  const previous = process.env.API_TOKEN;
  process.env.API_TOKEN = 'a'.repeat(32);
  try {
    const guard = new AuthGuard();
    const context = (authorization?: string) => ({
      switchToHttp: () => ({ getRequest: () => ({ headers: { authorization }, params: { deviceId: 'install_abc' } }) })
    }) as unknown as ExecutionContext;
    assert.equal(guard.canActivate(context('Bearer ' + 'a'.repeat(32))), true);
    assert.throws(() => guard.canActivate(context()), UnauthorizedException);
    assert.throws(() => guard.canActivate(context('Bearer wrong')), UnauthorizedException);
  } finally {
    if (previous === undefined) delete process.env.API_TOKEN;
    else process.env.API_TOKEN = previous;
  }
});

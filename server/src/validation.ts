import { BadRequestException } from '@nestjs/common';

const MAX_LIST_ITEMS = 100_000;
const MAX_DAYS_PER_UPLOAD = 31;

function requireValid(condition: unknown, message: string): asserts condition {
  if (!condition) throw new BadRequestException(message);
}

function readObject(value: unknown): Record<string, unknown> {
  requireValid(value !== null && typeof value === 'object' && !Array.isArray(value), 'Expected an object');
  return value as Record<string, unknown>;
}

function readText(value: unknown): string {
  requireValid(typeof value === 'string' && value.length > 0 && value.length <= 255, 'Invalid string');
  return value;
}

function readNumber(value: unknown): number {
  requireValid(typeof value === 'number' && Number.isSafeInteger(value) && value >= 0, 'Invalid number');
  return value;
}

function readBoolean(value: unknown): boolean {
  requireValid(typeof value === 'boolean', 'Invalid boolean');
  return value;
}

function readList(value: unknown, limit = MAX_LIST_ITEMS): unknown[] {
  requireValid(Array.isArray(value) && value.length <= limit, 'Invalid list');
  return value;
}

function readPackageName(value: unknown): string {
  const name = readText(value);
  requireValid(/^[a-zA-Z0-9_.]+$/.test(name), 'Invalid package name');
  return name;
}

function readDay(value: unknown): string {
  const date = readText(value);
  requireValid(
    /^\d{4}-\d{2}-\d{2}$/.test(date) &&
      !Number.isNaN(Date.parse(date)) &&
      new Date(date).toISOString().slice(0, 10) === date,
    'Invalid day'
  );
  return date;
}

function readInterval(value: unknown) {
  const row = readObject(value);
  const start = readNumber(row.start);
  const end = readNumber(row.end);
  requireValid(end > start, 'Invalid interval');
  return { start, end };
}

function readDevice(id: string, value: unknown) {
  const device = readObject(value);
  return {
    deviceId: id,
    deviceName: readText(device.deviceName),
    manufacturer: readText(device.manufacturer),
    brand: readText(device.brand),
    model: readText(device.model),
    androidVersion: readText(device.androidVersion),
    androidSdk: readNumber(device.androidSdk),
    timeZone: readText(device.timeZone),
    appVersion: readText(device.appVersion),
    leaderboardVisible: device.leaderboardVisible === undefined ? false : readBoolean(device.leaderboardVisible)
  };
}

function readSettings(id: string, value: unknown) {
  const settings = readObject(value);
  const theme = readText(settings.theme);
  requireValid(['SYSTEM', 'LIGHT', 'DARK'].includes(theme), 'Invalid theme');

  const appRules = readList(settings.appRules).map(value => {
    const rule = readObject(value);
    return {
      packageName: readPackageName(rule.packageName),
      category: rule.category === null ? null : readText(rule.category)
    };
  });

  return {
    deviceId: id,
    settings: {
      theme,
      historyStart: readNumber(settings.historyStart),
      lastSync: readNumber(settings.lastSync)
    },
    appRules
  };
}

function readUsageDay(id: string, value: unknown) {
  const row = readObject(value);
  const apps = readList(row.apps).map(value => {
    const app = readObject(value);
    return {
      packageName: readPackageName(app.packageName),
      ...readInterval(app),
      beginsSession: readBoolean(app.beginsSession)
    };
  });
  const screen = readList(row.screen).map(readInterval);
  const unlocks = readList(row.unlocks).map(value => ({ time: readNumber(readObject(value).time) }));
  const deleted = readBoolean(row.deleted);
  requireValid(!deleted || (!apps.length && !screen.length && !unlocks.length), 'Deleted days must be empty');

  return { deviceId: id, day: readDay(row.day), apps, screen, unlocks, deleted };
}

export function validateDeviceId(id: string) {
  requireValid(/^[a-zA-Z0-9_-]{1,64}$/.test(id), 'Invalid device ID');
  return id;
}

export function uploadDocument(id: string, input: unknown) {
  validateDeviceId(id);
  const body = readObject(input);
  const device = readDevice(id, body.device);
  const settings = readSettings(id, body.settings);
  const days = readList(body.days, MAX_DAYS_PER_UPLOAD).map(value => readUsageDay(id, value));
  requireValid(new Set(days.map(row => row.day)).size === days.length, 'Duplicate day');

  return { device, settings, days };
}

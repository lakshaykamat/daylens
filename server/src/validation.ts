import { BadRequestException } from '@nestjs/common';

function check(condition: unknown, message: string): asserts condition {
  if (!condition) throw new BadRequestException(message);
}

function object(value: unknown): Record<string, unknown> {
  check(value !== null && typeof value === 'object' && !Array.isArray(value), 'Expected an object');
  return value as Record<string, unknown>;
}

function text(value: unknown): string {
  check(typeof value === 'string' && value.length > 0 && value.length <= 255, 'Invalid string');
  return value;
}

function number(value: unknown): number {
  check(typeof value === 'number' && Number.isSafeInteger(value) && value >= 0, 'Invalid number');
  return value;
}

function boolean(value: unknown): boolean {
  check(typeof value === 'boolean', 'Invalid boolean');
  return value;
}

function list(value: unknown, limit = 100000): unknown[] {
  check(Array.isArray(value) && value.length <= limit, 'Invalid list');
  return value;
}

function packageName(value: unknown): string {
  const name = text(value);
  check(/^[a-zA-Z0-9_.]+$/.test(name), 'Invalid package name');
  return name;
}

function day(value: unknown): string {
  const date = text(value);
  check(/^\d{4}-\d{2}-\d{2}$/.test(date) && !Number.isNaN(Date.parse(date)) &&
    new Date(date).toISOString().slice(0, 10) === date, 'Invalid day');
  return date;
}

function interval(value: unknown) {
  const row = object(value);
  const start = number(row.start);
  const end = number(row.end);
  check(end > start, 'Invalid interval');
  return { start, end };
}

export function uploadDocument(id: string, input: unknown) {
  check(/^[a-zA-Z0-9_-]{1,64}$/.test(id), 'Invalid device ID');
  const body = object(input);
  const device = object(body.device);
  const settings = object(body.settings);
  const theme = text(settings.theme);
  check(['SYSTEM', 'LIGHT', 'DARK'].includes(theme), 'Invalid theme');
  const appRules = list(settings.appRules).map(value => {
    const rule = object(value);
    return { packageName: packageName(rule.packageName), category: rule.category === null ? null : text(rule.category) };
  });
  const days = list(body.days, 31).map(value => {
    const row = object(value);
    const apps = list(row.apps).map(value => {
      const app = object(value);
      return { packageName: packageName(app.packageName), ...interval(app), beginsSession: boolean(app.beginsSession) };
    });
    const screen = list(row.screen).map(interval);
    const unlocks = list(row.unlocks).map(value => ({ time: number(object(value).time) }));
    const deleted = boolean(row.deleted);
    check(!deleted || (!apps.length && !screen.length && !unlocks.length), 'Deleted days must be empty');
    return { deviceId: id, day: day(row.day), apps, screen, unlocks, deleted };
  });
  check(new Set(days.map(row => row.day)).size === days.length, 'Duplicate day');
  return {
    device: {
      deviceId: id, deviceName: text(device.deviceName), manufacturer: text(device.manufacturer),
      brand: text(device.brand), model: text(device.model), androidVersion: text(device.androidVersion),
      androidSdk: number(device.androidSdk), timeZone: text(device.timeZone), appVersion: text(device.appVersion)
    },
    settings: { deviceId: id, settings: {
      theme, historyStart: number(settings.historyStart), lastSync: number(settings.lastSync)
    }, appRules },
    days
  };
}

import { BadRequestException } from '@nestjs/common';

function check(value: unknown, message: string): asserts value {
  if (!value) throw new BadRequestException(message);
}
function object(value: unknown): Record<string, unknown> {
  check(value !== null && typeof value === 'object' && !Array.isArray(value), 'Expected an object');
  return value as Record<string, unknown>;
}
function number(value: unknown, max = Number.MAX_SAFE_INTEGER): number {
  check(typeof value === 'number' && Number.isSafeInteger(value) && value >= 0 && value <= max, 'Invalid number');
  return value;
}
function revision(value: unknown): number {
  const result = number(value);
  check(result > 0, 'Revision must be positive');
  return result;
}
function string(value: unknown, max = 255): string {
  check(typeof value === 'string' && value.length > 0 && value.length <= max, 'Invalid string');
  return value;
}
function day(value: unknown): string {
  const result = string(value, 10);
  check(/^\d{4}-\d{2}-\d{2}$/.test(result) &&
    !Number.isNaN(Date.parse(result)) && new Date(result).toISOString().slice(0, 10) === result, 'Invalid day');
  return result;
}
function bool(value: unknown): boolean {
  check(typeof value === 'boolean', 'Invalid boolean');
  return value;
}
function list(value: unknown): unknown[] {
  check(Array.isArray(value) && value.length <= 100000, 'Invalid list');
  return value;
}
function nullableString(value: unknown): string | null {
  return value === null ? null : string(value);
}
function pkg(value: unknown): string {
  const result = string(value);
  check(/^[a-zA-Z0-9_.]+$/.test(result), 'Invalid package name');
  return result;
}
export function deviceId(value: unknown): string {
  const result = string(value, 64);
  check(/^[a-zA-Z0-9_-]+$/.test(result), 'Invalid device ID');
  return result;
}
function interval(value: unknown) {
  const row = object(value);
  const start = number(row.start);
  const end = number(row.end);
  check(end > start, 'Invalid interval');
  return { start, end };
}
export function usageDocument(id: string, date: string, input: unknown) {
  const body = object(input);
  const apps = list(body.apps).map(value => {
    const row = object(value);
    return { packageName: pkg(row.packageName), ...interval(row), beginsSession: bool(row.beginsSession) };
  });
  const screen = list(body.screen).map(interval);
  const unlocks = list(body.unlocks).map(value => ({ time: number(object(value).time) }));
  const deleted = bool(body.deleted);
  check(!deleted || (!apps.length && !screen.length && !unlocks.length), 'Deleted days must be empty');
  return { deviceId: deviceId(id), day: day(date), revision: revision(body.revision), apps, screen, unlocks, deleted };
}
export function deviceDocument(id: string, input: unknown) {
  const body = object(input);
  return {
    deviceId: deviceId(id), deviceName: string(body.deviceName), manufacturer: string(body.manufacturer),
    brand: string(body.brand), model: string(body.model), androidVersion: string(body.androidVersion),
    androidSdk: number(body.androidSdk, 1000), timeZone: string(body.timeZone),
    appVersion: string(body.appVersion), revision: revision(body.revision)
  };
}

export function settingsDocument(id: string, input: unknown) {
  const body = object(input);
  const settings = object(body.settings);
  const theme = string(settings.theme);
  check(['SYSTEM', 'LIGHT', 'DARK'].includes(theme), 'Invalid theme');
  const appRules = list(body.appRules).map(value => {
    const row = object(value);
    const limit = row.limitMinutes === null ? null : number(row.limitMinutes, 1440);
    check(limit === null || limit > 0, 'Invalid limit');
    return {
      packageName: pkg(row.packageName), category: nullableString(row.category),
      limitMinutes: limit, notifiedDay: row.notifiedDay === null ? null : day(row.notifiedDay)
    };
  });
  return {
    deviceId: deviceId(id), settingsRevision: revision(body.settingsRevision),
    settings: {
      theme, reminders: bool(settings.reminders), historyStart: number(settings.historyStart),
      lastSync: number(settings.lastSync)
    }, appRules
  };
}

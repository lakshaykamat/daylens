export type LeaderboardPeriod = 'today' | 'week';

type Interval = {
  start: number;
  end: number;
};

export type LeaderboardDevice = {
  deviceId: string;
  deviceName: string;
  timeZone: string;
};

export type LeaderboardDay = {
  deviceId: string;
  day: string;
  screen: Interval[];
  apps: (Interval & { packageName: string })[];
};

type DeviceSummary = {
  deviceId: string;
  deviceName: string;
  screenTime: number;
  topApps: { packageName: string; duration: number }[];
};

export type LeaderboardEntry = DeviceSummary & { rank: number };

export function parsePeriod(value: unknown): LeaderboardPeriod | null {
  if (value === undefined || value === 'today') return 'today';
  if (value === 'week') return 'week';
  return null;
}

function localDate(now: Date, timeZone: string): string {
  const format = (zone: string) => {
    const parts = new Intl.DateTimeFormat('en-US', {
      timeZone: zone,
      year: 'numeric',
      month: '2-digit',
      day: '2-digit'
    }).formatToParts(now);
    const part = (name: Intl.DateTimeFormatPartTypes) => parts.find(p => p.type === name)!.value;
    return `${part('year')}-${part('month')}-${part('day')}`;
  };

  try {
    return format(timeZone);
  } catch {
    return format('UTC');
  }
}

function periodStart(day: string, period: LeaderboardPeriod): string {
  if (period === 'today') return day;

  const date = new Date(`${day}T00:00:00Z`);
  const daysSinceMonday = (date.getUTCDay() + 6) % 7;
  date.setUTCDate(date.getUTCDate() - daysSinceMonday);
  return date.toISOString().slice(0, 10);
}

export function queryDateRange(now: Date, period: LeaderboardPeriod) {
  // Include dates on either side of UTC, then filter by each device's local date.
  const first = new Date(now);
  const last = new Date(now);
  first.setUTCDate(first.getUTCDate() - (period === 'week' ? 8 : 1));
  last.setUTCDate(last.getUTCDate() + 1);
  return { first: first.toISOString().slice(0, 10), last: last.toISOString().slice(0, 10) };
}

function duration(intervals: Interval[]): number {
  return intervals.reduce((total, interval) => total + interval.end - interval.start, 0);
}

function topApps(days: LeaderboardDay[]): DeviceSummary['topApps'] {
  const durations = new Map<string, number>();
  for (const day of days) {
    for (const app of day.apps) {
      const total = durations.get(app.packageName) ?? 0;
      durations.set(app.packageName, total + app.end - app.start);
    }
  }

  return [...durations]
    .sort(([nameA, timeA], [nameB, timeB]) => timeB - timeA || nameA.localeCompare(nameB))
    .slice(0, 3)
    .map(([packageName, appDuration]) => ({ packageName, duration: appDuration }));
}

function summarizeDevice(
  device: LeaderboardDevice,
  days: LeaderboardDay[],
  period: LeaderboardPeriod,
  now: Date
): DeviceSummary | null {
  const last = localDate(now, device.timeZone);
  const first = periodStart(last, period);
  const matchingDays = days.filter(day => day.day >= first && day.day <= last);
  const screenTime = matchingDays.reduce((total, day) => total + duration(day.screen), 0);
  if (screenTime <= 0) return null;

  return {
    deviceId: device.deviceId,
    deviceName: device.deviceName,
    screenTime,
    topApps: topApps(matchingDays)
  };
}

export function rankDevices(
  devices: LeaderboardDevice[],
  days: LeaderboardDay[],
  period: LeaderboardPeriod,
  now: Date
): LeaderboardEntry[] {
  const daysByDevice = new Map<string, LeaderboardDay[]>();
  for (const day of days) {
    const deviceDays = daysByDevice.get(day.deviceId) ?? [];
    deviceDays.push(day);
    daysByDevice.set(day.deviceId, deviceDays);
  }

  const summaries: DeviceSummary[] = [];
  for (const device of devices) {
    const summary = summarizeDevice(device, daysByDevice.get(device.deviceId) ?? [], period, now);
    if (summary) summaries.push(summary);
  }

  summaries.sort((a, b) =>
    b.screenTime - a.screenTime ||
    a.deviceName.localeCompare(b.deviceName) ||
    a.deviceId.localeCompare(b.deviceId)
  );

  let rank = 0;
  return summaries.map((summary, index) => {
    if (index === 0 || summary.screenTime !== summaries[index - 1].screenTime) rank = index + 1;
    return { rank, ...summary };
  });
}

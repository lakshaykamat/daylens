import { test } from 'node:test';
import assert from 'node:assert/strict';
import { parsePeriod, rankDevices, LeaderboardDay, queryDateRange } from './leaderboard';

test('validates leaderboard periods', () => {
  assert.equal(parsePeriod(undefined), 'today');
  assert.equal(parsePeriod('today'), 'today');
  assert.equal(parsePeriod('week'), 'week');
  assert.equal(parsePeriod('month'), null);
  assert.equal(parsePeriod(['week']), null);
});

test('includes dates around UTC when querying device-local periods', () => {
  const now = new Date('2026-12-26T01:00:00Z');
  assert.deepEqual(queryDateRange(now, 'today'), { first: '2026-12-25', last: '2026-12-27' });
  assert.deepEqual(queryDateRange(now, 'week'), { first: '2026-12-18', last: '2026-12-27' });
});

test('ranks by device-local screen time and selects the top three apps', () => {
  const devices = [
    { deviceId: 'a', deviceName: 'Alpha', timeZone: 'America/Los_Angeles' },
    { deviceId: 'b', deviceName: 'Beta', timeZone: 'Asia/Tokyo' },
    { deviceId: 'c', deviceName: 'Gamma', timeZone: 'America/New_York' },
    { deviceId: 'd', deviceName: 'Delta', timeZone: 'UTC' }
  ];
  const row = (deviceId: string, day: string, time: number, apps: LeaderboardDay['apps'] = []): LeaderboardDay =>
    ({ deviceId, day, screen: [{ start: 10, end: 10 + time }], apps });
  const days = [
    row('a', '2026-12-25', 100, [
      { packageName: 'a', start: 0, end: 8 }, { packageName: 'b', start: 0, end: 7 },
      { packageName: 'c', start: 0, end: 6 }, { packageName: 'd', start: 0, end: 5 },
      { packageName: 'a', start: 10, end: 12 }
    ]),
    row('a', '2026-12-24', 50), row('b', '2026-12-26', 120),
    row('b', '2026-12-25', 40), row('c', '2026-12-25', 100),
    row('d', '2026-12-20', 900)
  ];
  const now = new Date('2026-12-26T01:00:00Z');
  const today = rankDevices(devices, days, 'today', now);
  assert.deepEqual(today.map(e => [e.deviceId, e.rank, e.screenTime]), [['b', 1, 120], ['a', 2, 100], ['c', 2, 100]]);
  assert.deepEqual(today[1].topApps.map(a => [a.packageName, a.duration]), [['a', 10], ['b', 7], ['c', 6]]);
  const week = rankDevices(devices, days, 'week', now);
  assert.deepEqual(week.map(e => [e.deviceId, e.screenTime]), [['b', 160], ['a', 150], ['c', 100]]);
});

test('combines app durations across the week and falls back to UTC for invalid time zones', () => {
  const device = { deviceId: 'a', deviceName: 'Phone', timeZone: 'Invalid/Zone' };
  const days: LeaderboardDay[] = [
    {
      deviceId: 'a',
      day: '2026-12-21',
      screen: [{ start: 0, end: 100 }],
      apps: [{ packageName: 'com.example.a', start: 0, end: 40 }]
    },
    {
      deviceId: 'a',
      day: '2026-12-26',
      screen: [{ start: 0, end: 100 }],
      apps: [
        { packageName: 'com.example.a', start: 0, end: 30 },
        { packageName: 'com.example.b', start: 30, end: 80 }
      ]
    }
  ];

  const entries = rankDevices([device], days, 'week', new Date('2026-12-26T12:00:00Z'));
  assert.equal(entries[0].screenTime, 200);
  assert.deepEqual(entries[0].topApps, [
    { packageName: 'com.example.a', duration: 70 },
    { packageName: 'com.example.b', duration: 50 }
  ]);
});

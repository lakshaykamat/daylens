import { Injectable } from '@nestjs/common';
import { LeaderboardPeriod, queryDateRange, rankDevices } from './leaderboard';
import { MongoService } from './mongo.service';

@Injectable()
export class LeaderboardService {
  constructor(private readonly mongo: MongoService) {}

  async getEntries(period: LeaderboardPeriod) {
    const now = new Date();
    const range = queryDateRange(now, period);
    const { devices, days } = await this.mongo.findLeaderboardData(range);
    return rankDevices(devices, days, period, now);
  }
}

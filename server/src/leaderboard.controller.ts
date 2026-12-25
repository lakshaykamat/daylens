import { BadRequestException, Controller, Get, Query, UseGuards } from '@nestjs/common';
import { AuthGuard } from './auth.guard';
import { parsePeriod } from './leaderboard';
import { LeaderboardService } from './leaderboard.service';
import { validateDeviceId } from './validation';

@Controller('v1/leaderboard')
@UseGuards(AuthGuard)
export class LeaderboardController {
  constructor(private readonly leaderboard: LeaderboardService) {}

  @Get()
  async getLeaderboard(@Query('period') value: unknown, @Query('deviceId') deviceId: unknown) {
    const period = parsePeriod(value);
    if (!period) throw new BadRequestException('Period must be today or week');
    if (typeof deviceId !== 'string') throw new BadRequestException('Device ID is required');
    return { period, entries: await this.leaderboard.getEntries(period, validateDeviceId(deviceId)) };
  }
}

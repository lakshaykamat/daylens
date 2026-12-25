import { BadRequestException, Controller, Get, Query, UseGuards } from '@nestjs/common';
import { AuthGuard } from './auth.guard';
import { parsePeriod } from './leaderboard';
import { LeaderboardService } from './leaderboard.service';

@Controller('v1/leaderboard')
@UseGuards(AuthGuard)
export class LeaderboardController {
  constructor(private readonly leaderboard: LeaderboardService) {}

  @Get()
  async getLeaderboard(@Query('period') value: unknown) {
    const period = parsePeriod(value);
    if (!period) throw new BadRequestException('Period must be today or week');
    return { period, entries: await this.leaderboard.getEntries(period) };
  }
}

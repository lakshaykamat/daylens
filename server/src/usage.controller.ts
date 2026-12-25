import { Body, Controller, Param, Post, UseGuards } from '@nestjs/common';
import { AuthGuard } from './auth.guard';
import { MongoService } from './mongo.service';
import { uploadDocument, validateDeviceId } from './validation';

@Controller('v1/devices')
@UseGuards(AuthGuard)
export class UsageController {
  constructor(private readonly mongo: MongoService) {}

  @Post(':deviceId/sync')
  async upload(@Param('deviceId') id: string, @Body() body: unknown) {
    await this.mongo.upload(uploadDocument(id, body));
    return { ok: true };
  }

  @Post(':deviceId/leaderboard/hide')
  async hideFromLeaderboard(@Param('deviceId') id: string) {
    await this.mongo.hideFromLeaderboard(validateDeviceId(id));
    return { ok: true };
  }
}

import { Body, Controller, Param, Put, UseGuards } from '@nestjs/common';
import { AuthGuard } from './auth.guard';
import { MongoService } from './mongo.service';
import { deviceDocument, settingsDocument, usageDocument } from './validation';

@Controller('v1/devices')
@UseGuards(AuthGuard)
export class UsageController {
  constructor(private readonly mongo: MongoService) {}

  @Put(':deviceId')
  saveDevice(@Param('deviceId') id: string, @Body() body: unknown) {
    return this.mongo.saveDevice(deviceDocument(id, body));
  }

  @Put(':deviceId/settings')
  saveSettings(@Param('deviceId') id: string, @Body() body: unknown) {
    return this.mongo.saveSettings(settingsDocument(id, body));
  }

  @Put(':deviceId/usage/:day')
  saveDay(@Param('deviceId') id: string, @Param('day') day: string, @Body() body: unknown) {
    return this.mongo.saveDay(usageDocument(id, day, body));
  }
}

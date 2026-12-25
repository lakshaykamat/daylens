import { Injectable, OnModuleDestroy, OnModuleInit } from '@nestjs/common';
import { Collection, MongoClient } from 'mongodb';
import type { LeaderboardDay, LeaderboardDevice } from './leaderboard';
import type { uploadDocument } from './validation';

type Upload = ReturnType<typeof uploadDocument>;
type Stored<T> = T & { updatedAt: Date };
type StoredDevice = Stored<Upload['device']>;
type StoredSettings = Stored<Upload['settings']>;
type StoredDay = Stored<Upload['days'][number]>;
type DateRange = { first: string; last: string };

@Injectable()
export class MongoService implements OnModuleInit, OnModuleDestroy {
  private client!: MongoClient;
  private devices!: Collection<StoredDevice>;
  private settings!: Collection<StoredSettings>;
  private days!: Collection<StoredDay>;

  async onModuleInit() {
    if (!process.env.MONGODB_URI) throw new Error('MONGODB_URI is required');
    this.client = new MongoClient(process.env.MONGODB_URI);
    await this.client.connect();
    const db = this.client.db(process.env.MONGODB_DB || 'daylens');
    this.devices = db.collection<StoredDevice>('devices');
    this.settings = db.collection<StoredSettings>('app_settings');
    this.days = db.collection<StoredDay>('usage_days');
    await Promise.all([
      this.devices.createIndex({ deviceId: 1 }, { unique: true }),
      this.settings.createIndex({ deviceId: 1 }, { unique: true }),
      this.days.createIndex({ deviceId: 1, day: 1 }, { unique: true }),
      this.days.createIndex({ day: 1 })
    ]);
  }

  async onModuleDestroy() {
    await this.client?.close();
  }

  async findLeaderboardData({ first, last }: DateRange) {
    const [devices, days] = await Promise.all([
      this.devices.find<LeaderboardDevice>({ leaderboardVisible: true }, {
        projection: { _id: 0, deviceId: 1, deviceName: 1, timeZone: 1 }
      }).toArray(),
      this.days.find<LeaderboardDay>({ day: { $gte: first, $lte: last } }, {
        projection: { _id: 0, deviceId: 1, day: 1, screen: 1 }
      }).toArray()
    ]);
    return { devices, days };
  }

  async canViewLeaderboard(deviceId: string): Promise<boolean> {
    const device = await this.devices.findOne(
      { deviceId, leaderboardVisible: true },
      { projection: { _id: 1 } }
    );
    return device !== null;
  }

  async hideFromLeaderboard(deviceId: string) {
    await this.devices.updateOne({ deviceId }, { $set: { leaderboardVisible: false } });
  }

  async upload(data: Upload) {
    const updatedAt = new Date();
    const upsert = { upsert: true };
    await this.devices.replaceOne(
      { deviceId: data.device.deviceId },
      { ...data.device, updatedAt },
      upsert
    );
    await this.settings.replaceOne(
      { deviceId: data.settings.deviceId },
      { ...data.settings, updatedAt },
      upsert
    );
    if (!data.days.length) return;

    await this.days.bulkWrite(data.days.map(row => {
      const filter = { deviceId: row.deviceId, day: row.day };
      return row.deleted
        ? { deleteOne: { filter } }
        : { replaceOne: { filter, replacement: { ...row, updatedAt }, upsert: true } };
    }));
  }
}

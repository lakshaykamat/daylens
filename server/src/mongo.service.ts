import { Injectable, OnModuleDestroy, OnModuleInit } from '@nestjs/common';
import { Collection, MongoClient } from 'mongodb';
import { uploadDocument } from './validation';

type Upload = ReturnType<typeof uploadDocument>;
type Stored = { deviceId: string; day?: string; updatedAt: Date };

@Injectable()
export class MongoService implements OnModuleInit, OnModuleDestroy {
  private client!: MongoClient;
  private devices!: Collection<Stored>;
  private settings!: Collection<Stored>;
  private days!: Collection<Stored>;

  async onModuleInit() {
    if (!process.env.MONGODB_URI) throw new Error('MONGODB_URI is required');
    this.client = new MongoClient(process.env.MONGODB_URI);
    await this.client.connect();
    const db = this.client.db(process.env.MONGODB_DB || 'daylens');
    this.devices = db.collection<Stored>('devices');
    this.settings = db.collection<Stored>('app_settings');
    this.days = db.collection<Stored>('usage_days');
    await Promise.all([
      this.devices.createIndex({ deviceId: 1 }, { unique: true }),
      this.settings.createIndex({ deviceId: 1 }, { unique: true }),
      this.days.createIndex({ deviceId: 1, day: 1 }, { unique: true })
    ]);
  }

  async onModuleDestroy() {
    await this.client?.close();
  }

  async upload(data: Upload) {
    const updatedAt = new Date();
    await this.devices.replaceOne({ deviceId: data.device.deviceId }, { ...data.device, updatedAt }, { upsert: true });
    await this.settings.replaceOne({ deviceId: data.settings.deviceId }, { ...data.settings, updatedAt }, { upsert: true });
    if (data.days.length) {
      await this.days.bulkWrite(data.days.map(row => {
        const filter = { deviceId: row.deviceId, day: row.day };
        return row.deleted
          ? { deleteOne: { filter } }
          : { replaceOne: { filter, replacement: { ...row, updatedAt }, upsert: true } };
      }));
    }
  }
}

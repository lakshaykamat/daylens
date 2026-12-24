import { ConflictException, Injectable, OnModuleDestroy, OnModuleInit, PayloadTooLargeException } from '@nestjs/common';
import { createHash } from 'node:crypto';
import { BSON, Collection, MongoClient, MongoServerError } from 'mongodb';

type Document = { deviceId: string; day?: string; revision?: number; settingsRevision?: number };

@Injectable()
export class MongoService implements OnModuleInit, OnModuleDestroy {
  private client!: MongoClient;
  private days!: Collection<Document>;
  private devices!: Collection<Document>;
  private settings!: Collection<Document>;

  async onModuleInit() {
    if (!process.env.MONGODB_URI) throw new Error('MONGODB_URI is required');
    this.client = new MongoClient(process.env.MONGODB_URI);
    await this.client.connect();
    const db = this.client.db(process.env.MONGODB_DB || 'daylens');
    this.days = db.collection<Document>('usage_days');
    this.devices = db.collection<Document>('devices');
    this.settings = db.collection<Document>('app_settings');
    await this.days.createIndex({ deviceId: 1, day: 1 }, { unique: true });
    await this.devices.createIndex({ deviceId: 1 }, { unique: true });
    await this.settings.createIndex({ deviceId: 1 }, { unique: true });
  }

  async onModuleDestroy() {
    await this.client?.close();
  }

  async saveDay(document: Document & { day: string; revision: number }) {
    return this.save(this.days, { deviceId: document.deviceId, day: document.day }, 'revision', document);
  }

  async saveDevice(document: Document & { revision: number }) {
    return this.save(this.devices, { deviceId: document.deviceId }, 'revision', document);
  }

  async saveSettings(document: Document & { settingsRevision: number }) {
    return this.save(this.settings, { deviceId: document.deviceId }, 'settingsRevision', document);
  }

  private async save(collection: Collection<Document>, key: Document, field: 'revision' | 'settingsRevision',
    document: Document) {
    if (BSON.calculateObjectSize(document) > 12 * 1024 * 1024) {
      throw new PayloadTooLargeException('Document exceeds the upload limit');
    }
    const version = document[field]!;
    const hash = createHash('sha256').update(JSON.stringify(document)).digest('hex');
    const replacement = { ...document, contentHash: hash, updatedAt: new Date() };
    try {
      // Older device documents used settingsRevision and have no revision field.
      await collection.replaceOne({
        ...key, $or: [{ [field]: { $lt: version } }, { [field]: { $exists: false } }]
      }, replacement, { upsert: true });
    } catch (error) {
      if (!(error instanceof MongoServerError) || error.code !== 11000) throw error;
      const current = await collection.findOne(key);
      if (current?.[field] === version && (current as Document & { contentHash?: string }).contentHash === hash) {
        return { revision: version };
      }
      throw new ConflictException('A different or newer revision already exists');
    }
    return { revision: version };
  }
}

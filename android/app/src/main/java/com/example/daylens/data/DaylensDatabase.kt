package com.example.daylens.data

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "app_usage", primaryKeys = ["day", "packageName", "start"])
data class AppUsage(
    val day: String, val packageName: String, val start: Long, val end: Long, val beginsSession: Boolean
)

@Entity(tableName = "screen_usage", primaryKeys = ["day", "start"])
data class ScreenUsage(val day: String, val start: Long, val end: Long)

@Entity(tableName = "unlocks", indices = [Index(value = ["day"])])
data class Unlock(@PrimaryKey val time: Long, val day: String)

@Entity(tableName = "app_rules")
data class AppRule(
    @PrimaryKey val packageName: String,
    val category: String? = null
)

@Entity(tableName = "cloud_day_guards")
data class CloudDayGuard(@PrimaryKey val day: String, val preserveUntil: Long)

@Entity(tableName = "cloud_pending_days")
data class CloudPendingDay(@PrimaryKey val day: String, val token: String)

@Dao
interface UsageDao {
    // Preserve locally stored history that was restored before uploads became one-way.
    @Query("SELECT * FROM cloud_day_guards WHERE day BETWEEN :first AND :last") suspend fun guards(first: String, last: String): List<CloudDayGuard>
    @Query("SELECT * FROM app_rules ORDER BY packageName") suspend fun allRules(): List<AppRule>
    @Query("SELECT * FROM app_usage WHERE day = :day ORDER BY packageName, start") suspend fun dayApps(day: String): List<AppUsage>
    @Query("SELECT * FROM screen_usage WHERE day = :day ORDER BY start") suspend fun dayScreen(day: String): List<ScreenUsage>
    @Query("SELECT * FROM unlocks WHERE day = :day ORDER BY time") suspend fun dayUnlocks(day: String): List<Unlock>
    @Query("SELECT * FROM app_usage WHERE day BETWEEN :first AND :last") suspend fun appsInRange(first: String, last: String): List<AppUsage>
    @Query("SELECT * FROM screen_usage WHERE day BETWEEN :first AND :last") suspend fun screenInRange(first: String, last: String): List<ScreenUsage>
    @Query("SELECT * FROM unlocks WHERE day BETWEEN :first AND :last") suspend fun unlocksInRange(first: String, last: String): List<Unlock>
    @Query("SELECT * FROM app_usage WHERE day IN (:days)") suspend fun appsForDays(days: List<String>): List<AppUsage>
    @Query("SELECT * FROM screen_usage WHERE day IN (:days)") suspend fun screenForDays(days: List<String>): List<ScreenUsage>
    @Query("SELECT * FROM unlocks WHERE day IN (:days)") suspend fun unlocksForDays(days: List<String>): List<Unlock>
    @Query("SELECT * FROM cloud_pending_days ORDER BY day") suspend fun pendingDays(): List<CloudPendingDay>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun markPending(rows: List<CloudPendingDay>)
    @Query("INSERT OR IGNORE INTO cloud_pending_days (day, token) SELECT day, :token FROM app_usage UNION SELECT day, :token FROM screen_usage UNION SELECT day, :token FROM unlocks")
    suspend fun seedAllDays(token: String)
    @Query("DELETE FROM cloud_pending_days WHERE day = :day AND token = :token") suspend fun acknowledgeDay(day: String, token: String)
    @Query("SELECT day FROM app_usage WHERE start < :cutoff UNION SELECT day FROM screen_usage WHERE start < :cutoff UNION SELECT day FROM unlocks WHERE time < :cutoff")
    suspend fun daysBefore(cutoff: Long): List<String>
    @Query("DELETE FROM app_usage WHERE start < :cutoff") suspend fun removeAppsBefore(cutoff: Long)
    @Query("DELETE FROM screen_usage WHERE start < :cutoff") suspend fun removeScreenBefore(cutoff: Long)
    @Query("DELETE FROM unlocks WHERE time < :cutoff") suspend fun removeUnlocksBefore(cutoff: Long)
    @Query("SELECT * FROM app_usage ORDER BY day, packageName, start") fun observeApps(): Flow<List<AppUsage>>
    @Query("SELECT * FROM screen_usage ORDER BY day, start") fun observeScreen(): Flow<List<ScreenUsage>>
    @Query("SELECT * FROM unlocks ORDER BY time") fun observeUnlocks(): Flow<List<Unlock>>
    @Query("SELECT * FROM app_rules") fun observeRules(): Flow<List<AppRule>>
    @Query("SELECT * FROM app_rules WHERE packageName = :pkg") suspend fun rule(pkg: String): AppRule?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putRule(rule: AppRule)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putApps(rows: List<AppUsage>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putScreen(rows: List<ScreenUsage>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putUnlocks(rows: List<Unlock>)
    @Query("DELETE FROM app_usage WHERE day BETWEEN :first AND :last") suspend fun deleteApps(first: String, last: String)
    @Query("DELETE FROM screen_usage WHERE day BETWEEN :first AND :last") suspend fun deleteScreen(first: String, last: String)
    @Query("DELETE FROM unlocks WHERE day BETWEEN :first AND :last") suspend fun deleteUnlocks(first: String, last: String)
}

@Database(entities = [AppUsage::class, ScreenUsage::class, Unlock::class, AppRule::class, CloudDayGuard::class, CloudPendingDay::class], version = 6, exportSchema = false)
abstract class DaylensDatabase : RoomDatabase() {
    abstract fun usage(): UsageDao
    companion object {
        private val migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS sync_days (day TEXT NOT NULL PRIMARY KEY, revision INTEGER NOT NULL, uploadedRevision INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS cloud_state (id INTEGER NOT NULL PRIMARY KEY, settingsHash TEXT NOT NULL, settingsRevision INTEGER NOT NULL)")
                db.execSQL("INSERT INTO sync_days (day, revision, uploadedRevision) SELECT day, 1, 0 FROM app_usage UNION SELECT day, 1, 0 FROM screen_usage UNION SELECT day, 1, 0 FROM unlocks")
            }
        }
        private val removeLimits = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE app_rules_new (packageName TEXT NOT NULL PRIMARY KEY, category TEXT)")
                db.execSQL("INSERT INTO app_rules_new (packageName, category) SELECT packageName, category FROM app_rules WHERE category IS NOT NULL")
                db.execSQL("DROP TABLE app_rules")
                db.execSQL("ALTER TABLE app_rules_new RENAME TO app_rules")
            }
        }
        private val removeCloud = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS sync_days")
                db.execSQL("DROP TABLE IF EXISTS cloud_state")
            }
        }
        private val cloudGuards = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS cloud_day_guards (day TEXT NOT NULL PRIMARY KEY, preserveUntil INTEGER NOT NULL)")
            }
        }
        private val pendingDays = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS cloud_pending_days (day TEXT NOT NULL PRIMARY KEY, token TEXT NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_unlocks_day ON unlocks (day)")
                db.execSQL("INSERT OR IGNORE INTO cloud_pending_days (day, token) SELECT day, 'initial' FROM app_usage UNION SELECT day, 'initial' FROM screen_usage UNION SELECT day, 'initial' FROM unlocks")
            }
        }
        @Volatile private var instance: DaylensDatabase? = null
        fun get(context: Context): DaylensDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, DaylensDatabase::class.java, "daylens.db")
                .addMigrations(migration, removeLimits, removeCloud, cloudGuards, pendingDays).build().also { instance = it }
        }
    }
}

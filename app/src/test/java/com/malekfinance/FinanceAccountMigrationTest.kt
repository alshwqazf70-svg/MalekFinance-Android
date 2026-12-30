package com.malekfinance

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FinanceAccountMigrationTest {
    private val context = RuntimeEnvironment.getApplication()

    private fun createV1(name: String) {
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE transactions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, amountMinor INTEGER NOT NULL, kind TEXT NOT NULL, note TEXT NOT NULL, createdAt INTEGER NOT NULL)")
            db.execSQL("INSERT INTO transactions(id,amountMinor,kind,note,createdAt) VALUES(1,100,'EXPENSE','old',1)")
            db.version = 1
        }
    }

    private fun v12(name: String): SupportSQLiteOpenHelper {
        val config = SupportSQLiteOpenHelper.Configuration.builder(context).name(name)
            .callback(object : SupportSQLiteOpenHelper.Callback(12) {
                override fun onCreate(db: SupportSQLiteDatabase) = error("Expected existing v1 database")
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                    for (migration in FinanceDb.ALL_MIGRATIONS.filter { it.startVersion >= oldVersion && it.endVersion <= newVersion }) {
                        migration.migrate(db)
                    }
                }
            }).build()
        return FrameworkSQLiteOpenHelperFactory().create(config)
    }

    @Test fun v12AccountNormalizationMergesAndPreservesAllLinks() {
        val name = "account-migration-v12.db"
        createV1(name)
        val helper = v12(name)
        try {
            val sql = helper.writableDatabase
            val names = listOf("احمد     علي", "احمد\tعلي", "Émile  Test", "émile test")
            names.forEachIndexed { i, person ->
                val id = i + 1
                sql.execSQL("INSERT INTO debts(id,personName,description,debtType,principalMinor,currencyCode,walletId,cashMovementRecorded,createdAt) VALUES(?,?,'قديم','OWED_BY_ME',100,'YER',1,0,?)", arrayOf(id, person, id))
                sql.execSQL("INSERT INTO transactions(id,amountMinor,kind,note,createdAt,walletId,currencyCode,debtId) VALUES(?,100,'EXPENSE','old',?,1,'YER',?)", arrayOf(id + 1, id, id))
            }
        } finally { helper.close() }
        val room = Room.databaseBuilder(context, FinanceDb::class.java, name).addMigrations(*FinanceDb.ALL_MIGRATIONS).allowMainThreadQueries().build()
        try {
            val sql = room.openHelper.writableDatabase
            sql.query("SELECT normalizedName,COUNT(*) FROM accounts GROUP BY normalizedName ORDER BY normalizedName").use { cursor ->
                val counts = mutableMapOf<String, Int>()
                while (cursor.moveToNext()) counts[cursor.getString(0)] = cursor.getInt(1)
                assertEquals(mapOf("احمد علي" to 1, "émile test" to 1), counts)
            }
            sql.query("SELECT COUNT(*) FROM debts d LEFT JOIN accounts a ON a.id=d.accountId LEFT JOIN transactions t ON t.debtId=d.id WHERE a.id IS NULL OR t.accountId IS NULL OR t.accountId != d.accountId OR t.id IS NULL").use { cursor ->
                assertTrue(cursor.moveToFirst()); assertEquals(0, cursor.getInt(0))
            }
            sql.query("SELECT COUNT(DISTINCT accountId) FROM debts WHERE id IN (1,2)").use { cursor ->
                assertTrue(cursor.moveToFirst()); assertEquals(1, cursor.getInt(0))
            }
            sql.query("SELECT a.createdAt FROM debts d JOIN accounts a ON a.id=d.accountId WHERE d.id=2").use { cursor ->
                assertTrue(cursor.moveToFirst()); assertEquals(1L, cursor.getLong(0))
            }
        } finally { room.close(); context.deleteDatabase(name) }
    }

    @Test fun v1MigratesThroughRoomToV14() {
        val name = "account-migration-v1.db"
        createV1(name)
        val room = Room.databaseBuilder(context, FinanceDb::class.java, name).addMigrations(*FinanceDb.ALL_MIGRATIONS).allowMainThreadQueries().build()
        try {
            val sql = room.openHelper.writableDatabase
            sql.query("PRAGMA user_version").use { cursor -> assertTrue(cursor.moveToFirst()); assertEquals(14, cursor.getInt(0)) }
            sql.query("SELECT note FROM transactions WHERE id=1").use { cursor -> assertTrue(cursor.moveToFirst()); assertEquals("old", cursor.getString(0)) }
        } finally { room.close(); context.deleteDatabase(name) }
    }
    @Test fun normalizationKeepsLowestIdOnTiesAndHandlesStaleIndexKeys() {
        val room = Room.inMemoryDatabaseBuilder(context, FinanceDb::class.java).allowMainThreadQueries().build()
        try {
            val sql = room.openHelper.writableDatabase
            sql.execSQL("INSERT INTO accounts(id,name,normalizedName,currencyCode,accountType,createdAt) VALUES(1,'Zed','other','YER','PERSON',5)")
            sql.execSQL("INSERT INTO accounts(id,name,normalizedName,currencyCode,accountType,createdAt) VALUES(2,'zed','stale','YER','PERSON',5)")
            sql.execSQL("INSERT INTO accounts(id,name,normalizedName,currencyCode,accountType,createdAt) VALUES(3,'Other','zed','YER','PERSON',1)")
            sql.execSQL("INSERT INTO accounts(id,name,normalizedName,currencyCode,accountType,createdAt) VALUES(4,'zed','zed','USD','PERSON',1)")
            sql.execSQL("INSERT INTO accounts(id,name,normalizedName,currencyCode,accountType,createdAt) VALUES(5,'zed','zed','YER','ENTITY',1)")
            sql.execSQL("INSERT INTO transactions(id,amountMinor,kind,note,createdAt,accountId) VALUES(10,100,'EXPENSE','linked',1,2)")
            sql.beginTransaction()
            try {
                FinanceDb.normalizeAccountKeys(sql)
                sql.setTransactionSuccessful()
            } finally { sql.endTransaction() }
            sql.query("SELECT id,normalizedName FROM accounts ORDER BY id").use { cursor ->
                val accounts = mutableMapOf<Long, String>()
                while (cursor.moveToNext()) accounts[cursor.getLong(0)] = cursor.getString(1)
                assertEquals(mapOf(1L to "zed", 3L to "other", 4L to "zed", 5L to "zed"), accounts)
            }
            sql.query("SELECT accountId FROM transactions WHERE id=10").use { cursor ->
                assertTrue(cursor.moveToFirst()); assertEquals(1L, cursor.getLong(0))
            }
        } finally { room.close() }
    }

    @Test fun restoredSnapshotAlsoNormalizesLegacyAccountKeys() = kotlinx.coroutines.runBlocking {
        val source = Room.inMemoryDatabaseBuilder(context, FinanceDb::class.java).allowMainThreadQueries().build()
        val target = Room.inMemoryDatabaseBuilder(context, FinanceDb::class.java).allowMainThreadQueries().build()
        try {
            val sql = source.openHelper.writableDatabase
            sql.execSQL("INSERT INTO accounts(id,name,normalizedName,currencyCode,accountType,createdAt) VALUES(1,'Émile  Test','Émile test','YER','PERSON',1)")
            sql.execSQL("INSERT INTO accounts(id,name,normalizedName,currencyCode,accountType,createdAt) VALUES(2,'émile test','émile test','YER','PERSON',2)")
            val bytes = java.io.ByteArrayOutputStream()
            FinanceBackupManager.export(source, bytes, "test-password".toCharArray())
            FinanceBackupManager.restore(target, bytes.toByteArray().inputStream(), "test-password".toCharArray())
            target.openHelper.readableDatabase.query("SELECT id,normalizedName FROM accounts").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1L, cursor.getLong(0))
                assertEquals("émile test", cursor.getString(1))
                assertTrue(!cursor.moveToNext())
            }
        } finally { source.close(); target.close() }
    }

}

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
class FinanceCategoryMigrationTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test fun historicalV4LabelsAreReboundWhenMigratingThroughV15() {
        val name = "category-migration-v4.db"
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE transactions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, amountMinor INTEGER NOT NULL, kind TEXT NOT NULL, note TEXT NOT NULL, createdAt INTEGER NOT NULL)")
            db.execSQL("INSERT INTO transactions(id,amountMinor,kind,note,createdAt) VALUES(1,100,'EXPENSE','old',1)")
            db.version = 1
        }
        val config = SupportSQLiteOpenHelper.Configuration.builder(context).name(name)
            .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                override fun onCreate(db: SupportSQLiteDatabase) = error("Expected existing database")
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                    FinanceDb.ALL_MIGRATIONS.filter { it.startVersion >= oldVersion && it.endVersion <= newVersion }.forEach { it.migrate(db) }
                }
            }).build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        try {
            val sql = helper.writableDatabase
            sql.execSQL("INSERT INTO categories(name,kind,colorHex,isActive,createdAt) VALUES('Food','EXPENSE','#000',1,1)")
            sql.execSQL("INSERT INTO categories(name,kind,colorHex,isActive,createdAt) VALUES('FOOD','INCOME','#000',1,2)")
            sql.execSQL("UPDATE transactions SET category = 'FOOD' WHERE id = 1")
        } finally { helper.close() }
        val room = Room.databaseBuilder(context, FinanceDb::class.java, name).addMigrations(*FinanceDb.ALL_MIGRATIONS).allowMainThreadQueries().build()
        try {
            val sql = room.openHelper.writableDatabase
            sql.query("SELECT category FROM transactions WHERE id=1").use { assertTrue(it.moveToFirst()); assertEquals("Food", it.getString(0)) }
            sql.query("SELECT COUNT(*) FROM transactions t LEFT JOIN categories c ON c.name=t.category WHERE c.id IS NULL").use { assertTrue(it.moveToFirst()); assertEquals(0, it.getInt(0)) }
            sql.query("PRAGMA user_version").use { assertTrue(it.moveToFirst()); assertEquals(15, it.getInt(0)) }
        } finally { room.close(); context.deleteDatabase(name) }
    }

    @Test fun duplicateCategoriesRebindReferencesButConflictingBudgetsArePreserved() {
        val room = Room.inMemoryDatabaseBuilder(context, FinanceDb::class.java).allowMainThreadQueries().build()
        try {
            val sql = room.openHelper.writableDatabase
            sql.execSQL("INSERT INTO categories(id,name,kind,colorHex,isActive,createdAt) VALUES(1,'Food','EXPENSE','#000',1,1),(2,'FOOD','EXPENSE','#000',1,2),(3,'Shop','EXPENSE','#000',1,3),(4,'shop','EXPENSE','#000',1,4)")
            sql.execSQL("INSERT INTO transactions(id,amountMinor,kind,note,createdAt,category) VALUES(1,100,'EXPENSE','old',1,'FOOD')")
            sql.execSQL("INSERT INTO budgets(id,categoryName,currencyCode,periodKey,limitMinor,createdAt) VALUES(1,'FOOD','YER','2026-01',1000,1),(2,'SHOP','YER','2026-01',2000,1),(3,'shop','YER','2026-01',3000,1)")
            sql.execSQL("INSERT INTO recurring_expense_rules(id,title,categoryName,amountMinor,currencyCode,walletId,frequency,anchorDay,nextDueAt,isActive,createdAt) VALUES(1,'rule','FOOD',100,'YER',1,'MONTHLY',1,1,1,1)")
            sql.execSQL("INSERT INTO bills(id,title,categoryName,amountMinor,currencyCode,walletId,frequency,anchorDay,anchorMonth,nextDueAt,isActive,createdAt) VALUES(1,'bill','FOOD',100,'YER',1,'MONTHLY',1,0,1,1,1)")
            sql.beginTransaction()
            try { FinanceDb.reconcileCategoryNames(sql); sql.setTransactionSuccessful() } finally { sql.endTransaction() }
            listOf("SELECT category FROM transactions WHERE id=1", "SELECT categoryName FROM budgets WHERE id=1", "SELECT categoryName FROM recurring_expense_rules WHERE id=1", "SELECT categoryName FROM bills WHERE id=1").forEach { query ->
                sql.query(query).use { assertTrue(it.moveToFirst()); assertEquals("Food", it.getString(0)) }
            }
            sql.query("SELECT COUNT(*) FROM categories WHERE name = 'Food' COLLATE NOCASE").use { assertTrue(it.moveToFirst()); assertEquals(1, it.getInt(0)) }
            sql.query("SELECT COUNT(*), SUM(limitMinor) FROM budgets WHERE id IN (2,3)").use { assertTrue(it.moveToFirst()); assertEquals(2, it.getInt(0)); assertEquals(5000L, it.getLong(1)) }
            sql.query("SELECT COUNT(*) FROM budgets b LEFT JOIN categories c ON c.name=b.categoryName WHERE c.id IS NULL").use { assertTrue(it.moveToFirst()); assertEquals(0, it.getInt(0)) }
        } finally { room.close() }
    }
}

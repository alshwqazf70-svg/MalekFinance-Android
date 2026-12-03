package com.malekfinance

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "accounts",
    indices = [Index(value = ["normalizedName", "currencyCode", "accountType"], unique = true)]
)
data class FinanceAccount(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val normalizedName: String,
    val currencyCode: String,
    val accountType: String = "PERSON",
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface FinanceAccountDao {
    @Query("SELECT * FROM accounts ORDER BY name COLLATE NOCASE ASC, currencyCode ASC")
    fun observeAll(): Flow<List<FinanceAccount>>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): FinanceAccount?

    @Query("SELECT * FROM accounts WHERE normalizedName = :normalizedName AND currencyCode = :currencyCode AND accountType = :accountType LIMIT 1")
    suspend fun findByNameAndCurrency(normalizedName: String, currencyCode: String, accountType: String): FinanceAccount?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(account: FinanceAccount): Long
}

object FinanceAccountOperations {
    fun normalizeName(value: String): String =
        value.trim().replace(Regex("\\s+"), " ").lowercase(java.util.Locale.ROOT)

    suspend fun getOrCreate(
        db: FinanceDb, name: String, currencyCode: String, accountType: String = "PERSON"
    ): Long {
        val cleanName = name.trim().replace(Regex("\\s+"), " ")
        require(cleanName.isNotBlank() && cleanName.length <= 120)
        require(currencyCode in setOf("YER", "USD", "SAR", "AED"))
        require(accountType in setOf("PERSON", "BUSINESS", "ENTITY"))
        val key = normalizeName(cleanName)
        db.accountDao().findByNameAndCurrency(key, currencyCode, accountType)?.let { return it.id }
        val inserted = db.accountDao().insert(
            FinanceAccount(name = cleanName, normalizedName = key, currencyCode = currencyCode, accountType = accountType)
        )
        if (inserted > 0L) return inserted
        return db.accountDao().findByNameAndCurrency(key, currencyCode, accountType)?.id
            ?: error("Could not create or find account")
    }
}

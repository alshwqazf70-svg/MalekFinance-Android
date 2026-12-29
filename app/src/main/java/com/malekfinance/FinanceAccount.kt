package com.malekfinance

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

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

    @Delete
    suspend fun delete(account: FinanceAccount): Int
}

object FinanceAccountOperations {

    /**
     * Deletes an account without silently discarding its financial history.
     * Linked records must be reassigned to another account with the same currency.
     * Reassignment and deletion are performed atomically.
     */
    suspend fun delete(db: FinanceDb, accountId: Long, moveToAccountId: Long? = null) =
        db.withTransaction {
            val source = db.accountDao().findById(accountId) ?: error("Account not found")
            val linkedTransactions = db.dao().observe().first().filter { it.accountId == accountId }
            val linkedDebts = db.debtDao().observeAll().first().filter { it.accountId == accountId }
            if (linkedTransactions.isNotEmpty() || linkedDebts.isNotEmpty()) {
                val targetId = moveToAccountId ?: error("Account has financial history; choose a destination account")
                require(targetId != accountId) { "Cannot move account history to itself" }
                val target = db.accountDao().findById(targetId) ?: error("Destination account not found")
                require(target.currencyCode == source.currencyCode) { "Account currencies do not match" }
                linkedDebts.forEach { debt ->
                    db.debtDao().update(debt.copy(accountId = target.id, personName = target.name))
                    db.dao().updateDebtAccountLinks(debt.id, target.id, target.name)
                }
                db.dao().moveAccountTransactions(source.id, target.id)
            } else {
                require(moveToAccountId == null || moveToAccountId != accountId)
            }
            check(db.accountDao().delete(source) == 1) { "Account could not be deleted" }
        }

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

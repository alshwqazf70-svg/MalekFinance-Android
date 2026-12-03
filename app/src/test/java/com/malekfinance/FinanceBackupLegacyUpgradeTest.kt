package com.malekfinance

import android.database.Cursor
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FinanceBackupLegacyUpgradeTest {
    private fun encodedRow(columns: List<String>, values: List<Pair<Int, Any?>>): JSONObject {
        val cells = JSONArray()
        values.forEach { (type, value) ->
            val cell = JSONObject().put("type", type)
            cell.put("value", value ?: JSONObject.NULL)
            cells.put(cell)
        }
        return JSONObject().put("columns", JSONArray(columns)).put("values", cells)
    }

    private fun read(row: JSONObject, column: String): Any? {
        val columns = row.getJSONArray("columns")
        val values = row.getJSONArray("values")
        for (i in 0 until columns.length()) if (columns.getString(i) == column) {
            val cell = values.getJSONObject(i)
            return when (cell.getInt("type")) {
                Cursor.FIELD_TYPE_NULL -> null
                Cursor.FIELD_TYPE_INTEGER -> cell.getLong("value")
                Cursor.FIELD_TYPE_STRING -> cell.getString("value")
                else -> error("Unexpected encoded type")
            }
        }
        error("Missing column $column")
    }

    @Test
    fun v12BackupUpgradePreservesBusinessPersonAndUnlinkedTransactionIdentity() {
        val legacyNames = FinanceBackupIntegrity.tableNames.filter { it != "accounts" }
        val oldTables = JSONObject().apply { legacyNames.forEach { put(it, JSONArray()) } }
        val debtColumns = listOf("id", "personName", "description", "currencyCode", "createdAt")
        val debts = JSONArray().apply {
            put(encodedRow(debtColumns, listOf(
                Cursor.FIELD_TYPE_INTEGER to 1L, Cursor.FIELD_TYPE_STRING to "البقالة",
                Cursor.FIELD_TYPE_STRING to "شراء آجل: قات", Cursor.FIELD_TYPE_STRING to "YER",
                Cursor.FIELD_TYPE_INTEGER to 1000L
            )))
            put(encodedRow(debtColumns, listOf(
                Cursor.FIELD_TYPE_INTEGER to 2L, Cursor.FIELD_TYPE_STRING to "البقالة",
                Cursor.FIELD_TYPE_STRING to "سلفة قديمة", Cursor.FIELD_TYPE_STRING to "YER",
                Cursor.FIELD_TYPE_INTEGER to 2000L
            )))
            put(encodedRow(debtColumns, listOf(
                Cursor.FIELD_TYPE_INTEGER to 3L, Cursor.FIELD_TYPE_STRING to "عبده مهدي",
                Cursor.FIELD_TYPE_STRING to "سلفة", Cursor.FIELD_TYPE_STRING to "YER",
                Cursor.FIELD_TYPE_INTEGER to 3000L
            )))
        }
        oldTables.put("debts", debts)
        val transactions = JSONArray().apply {
            put(encodedRow(listOf("id", "debtId"), listOf(Cursor.FIELD_TYPE_INTEGER to 10L, Cursor.FIELD_TYPE_INTEGER to 1L)))
            put(encodedRow(listOf("id", "debtId"), listOf(Cursor.FIELD_TYPE_INTEGER to 11L, Cursor.FIELD_TYPE_INTEGER to 2L)))
            put(encodedRow(listOf("id", "debtId"), listOf(Cursor.FIELD_TYPE_INTEGER to 12L, Cursor.FIELD_TYPE_NULL to null)))
        }
        oldTables.put("transactions", transactions)

        val method = FinanceBackupManager::class.java.getDeclaredMethod("upgradeV12Snapshot", JSONObject::class.java)
        method.isAccessible = true
        val upgraded = method.invoke(FinanceBackupManager, oldTables) as JSONObject
        val accounts = upgraded.getJSONArray("accounts")
        assertEquals(3, accounts.length())

        fun accountId(type: String, name: String): Long {
            for (i in 0 until accounts.length()) {
                val account = accounts.getJSONObject(i)
                if (read(account, "accountType") == type && read(account, "name") == name) {
                    return read(account, "id") as Long
                }
            }
            error("Missing upgraded account $type / $name")
        }

        val groceryBusiness = accountId("BUSINESS", "البقالة")
        val groceryPerson = accountId("PERSON", "البقالة")
        assertEquals(groceryBusiness, read(debts.getJSONObject(0), "accountId"))
        assertEquals(groceryPerson, read(debts.getJSONObject(1), "accountId"))
        assertEquals(groceryBusiness, read(transactions.getJSONObject(0), "accountId"))
        assertEquals(groceryPerson, read(transactions.getJSONObject(1), "accountId"))
        assertNull(read(transactions.getJSONObject(2), "accountId"))
    }
}

package com.zxn.wallet.data

import com.zxn.wallet.data.backup.BackupCodec
import com.zxn.wallet.data.backup.BackupData
import com.zxn.wallet.data.backup.BackupException
import com.zxn.wallet.data.backup.CsvCodec
import com.zxn.wallet.data.local.entity.AccountEntity
import com.zxn.wallet.data.local.entity.BudgetEntity
import com.zxn.wallet.data.local.entity.CategoryEntity
import com.zxn.wallet.data.local.entity.NoteEntity
import com.zxn.wallet.data.local.entity.NoteItemEntity
import com.zxn.wallet.data.local.entity.TransactionEntity
import com.zxn.wallet.domain.model.AccountType
import com.zxn.wallet.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BackupCodecTest {
    private val acc = AccountEntity(1, "Cash", AccountType.CASH, "USD", 1000, 5, "cash")
    private val cat = CategoryEntity(1, "Food", TransactionType.EXPENSE, "restaurant", 7, defaultKey = "food")
    private val tx = TransactionEntity(1, 1, null, 1, TransactionType.EXPENSE, 250, 1_700_000_000_000, "lunch, \"quoted\"")
    private val data = BackupData(listOf(acc), listOf(cat), listOf(tx), emptyList(), listOf(BudgetEntity(1, null, 50_000)))

    @Test fun round_trip() = assertEquals(data, BackupCodec.decode(BackupCodec.encode(data)))

    @Test fun notes_round_trip() {
        val withNotes = data.copy(
            notes = listOf(NoteEntity(1, "Groceries", "", isChecklist = true, pinned = true, colorArgb = 3, createdAt = 1, updatedAt = 2)),
            noteItems = listOf(NoteItemEntity(1, 1, "Milk", checked = true, position = 0), NoteItemEntity(2, 1, "Eggs", position = 1)),
        )
        assertEquals(withNotes, BackupCodec.decode(BackupCodec.encode(withNotes)))
        rejects(BackupCodec.encode(withNotes).replace("\"noteId\":1", "\"noteId\":42")) // orphan checklist item
    }

    @Test fun v1_files_still_restore_and_keep_notes() {
        val v1 = BackupCodec.encode(data).replace("\"version\":2", "\"version\":1")
        val decoded = BackupCodec.decode(v1)
        assertFalse(decoded.hasNotes)
        assertEquals(data.transactions, decoded.transactions)
    }

    private fun rejects(json: String) = try { BackupCodec.decode(json); fail("should reject") } catch (e: BackupException) { }

    @Test fun rejects_garbage_foreign_and_broken_references() {
        rejects("not json")
        rejects("""{"app":"other","version":1}""")
        rejects(BackupCodec.encode(data).replace("\"accountId\":1", "\"accountId\":99"))      // missing account
        rejects(BackupCodec.encode(data).replace("\"EXPENSE\"", "\"HACK\""))                  // unknown enum
        rejects(BackupCodec.encode(data).replace("\"amountMinor\":250", "\"amountMinor\":-5")) // invalid amount
    }

    @Test fun csv_round_trip_and_formula_protection() {
        assertEquals("'=SUM(A1)", CsvCodec.safeText("=SUM(A1)"))
        assertEquals("=SUM(A1)", CsvCodec.unsafeText("'=SUM(A1)"))
        assertEquals("plain", CsvCodec.safeText("plain"))
        val row = listOf("2026-10-01", "expense", "Cash", "", "Food", "2.50", "USD", "lunch, \"quoted\"\nnext")
        val parsed = CsvCodec.parse(CsvCodec.encodeRow(CsvCodec.HEADER) + "\r\n" + CsvCodec.encodeRow(row) + "\r\n")
        assertEquals(2, parsed.size)
        assertEquals(row, parsed[1])
    }

    @Test fun csv_semicolon_and_bom() {
        val parsed = CsvCodec.parse("\uFEFFdate;type;account;amount\n2026-01-02;income;Bank;10,5\n")
        assertEquals(listOf("date", "type", "account", "amount"), parsed[0])
        assertTrue(parsed[1][3] == "10,5")
    }
}

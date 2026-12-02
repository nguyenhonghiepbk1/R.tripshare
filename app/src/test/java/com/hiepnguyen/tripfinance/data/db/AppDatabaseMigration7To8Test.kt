package com.hiepnguyen.tripfinance.data.db

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hiepnguyen.tripfinance.data.backup.BackupRestoreManager
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppDatabaseMigration7To8Test {

    @Test
    fun migration7To8_scalesSettledUsdTripAndSnapshotJson_recreatesTriggers_passesForeignKeyCheck_andPreservesVndTrip(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_7_to_8_full.db"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) dbFile.delete()

        val usdSnapshotJsonV7 = JSONObject().apply {
            put("version", 1)
            put("tripId", "trip_usd_settled")
            put("tripTitle", "US Settled Trip")
            put("joinCode", "USDSET7")
            put("settledAt", 1700000000000L)
            put("settledByMemberId", "m_usd_alice")
            put("settledByMemberName", "Alice")
            put("summary", JSONObject().apply {
                put("totalExpenses", 200L)
                put("personalPaidExpenses", 120L)
                put("fundPaidExpenses", 80L)
                put("totalFundCollected", 100L)
                put("remainingFund", 20L)
                put("balanceDiscrepancy", 0L)
                put("isBalanced", true)
                put("memberCount", 2)
                put("expenseCount", 2)
            })
            put("members", JSONArray().apply {
                put(JSONObject().apply {
                    put("memberId", "m_usd_alice")
                    put("name", "Alice")
                    put("role", "ADMIN")
                    put("totalPaid", 170L)
                    put("outOfPocketPaid", 120L)
                    put("fundContributed", 50L)
                    put("totalOwed", 100L)
                    put("balance", 70L)
                    put("status", "RECEIVE")
                })
                put(JSONObject().apply {
                    put("memberId", "m_usd_bob")
                    put("name", "Bob")
                    put("role", "MEMBER")
                    put("totalPaid", 50L)
                    put("outOfPocketPaid", 0L)
                    put("fundContributed", 50L)
                    put("totalOwed", 100L)
                    put("balance", -50L)
                    put("status", "PAY")
                })
            })
            put("transfers", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", "tr_usd_done")
                    put("fromMemberId", "m_usd_bob")
                    put("fromMemberName", "Bob")
                    put("toMemberId", "m_usd_alice")
                    put("toMemberName", "Alice")
                    put("amount", 50L)
                    put("transferNote", "USDSET7")
                    put("isCompleted", true)
                    put("completedAmount", 50L)
                })
                put(JSONObject().apply {
                    put("id", "tr_usd_pending")
                    put("fromMemberId", "m_usd_alice")
                    put("fromMemberName", "Alice")
                    put("toMemberId", "m_usd_bob")
                    put("toMemberName", "Bob")
                    put("amount", 20L)
                    put("transferNote", "USDSET7-FUND")
                    put("isCompleted", false)
                    put("completedAmount", JSONObject.NULL)
                })
            })
        }.toString(2)

        val vndSnapshotJsonV7 = JSONObject().apply {
            put("version", 1)
            put("tripId", "trip_vnd_settled")
            put("tripTitle", "Đoàn Hà Nội VND")
            put("joinCode", "VNDSET7")
            put("settledAt", 1700000005000L)
            put("settledByMemberId", "m_vnd_an")
            put("settledByMemberName", "An")
            put("summary", JSONObject().apply {
                put("totalExpenses", 500000L)
                put("personalPaidExpenses", 500000L)
                put("fundPaidExpenses", 0L)
                put("totalFundCollected", 300000L)
                put("remainingFund", 300000L)
                put("balanceDiscrepancy", 0L)
                put("isBalanced", true)
                put("memberCount", 2)
                put("expenseCount", 1)
            })
            put("members", JSONArray().apply {
                put(JSONObject().apply {
                    put("memberId", "m_vnd_an")
                    put("name", "An")
                    put("role", "ADMIN")
                    put("totalPaid", 800000L)
                    put("outOfPocketPaid", 500000L)
                    put("fundContributed", 300000L)
                    put("totalOwed", 250000L)
                    put("balance", 550000L)
                    put("status", "RECEIVE")
                })
                put(JSONObject().apply {
                    put("memberId", "m_vnd_binh")
                    put("name", "Bình")
                    put("role", "MEMBER")
                    put("totalPaid", 0L)
                    put("outOfPocketPaid", 0L)
                    put("fundContributed", 0L)
                    put("totalOwed", 250000L)
                    put("balance", -250000L)
                    put("status", "PAY")
                })
            })
            put("transfers", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", "tr_vnd_done")
                    put("fromMemberId", "m_vnd_binh")
                    put("fromMemberName", "Bình")
                    put("toMemberId", "m_vnd_an")
                    put("toMemberName", "An")
                    put("amount", 250000L)
                    put("transferNote", "VNDSET7")
                    put("isCompleted", true)
                    put("completedAmount", 250000L)
                })
            })
        }.toString(2)

        // 1. Tạo DB v7 chuẩn theo schema 7.json
        val sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            sqlite.version = 7
            createV7Schema(sqlite)

            // Đoàn 1: USD đã khóa sổ (isSettled = 1)
            sqlite.execSQL("INSERT INTO `trips` VALUES('trip_usd_settled', 'US Settled Trip', 'Locked USD trip', 'USDSET7', 1000, 2000, 'USD', 1, 1700000000000, 1000, 2)")
            sqlite.execSQL("INSERT INTO `trip_members` VALUES('m_usd_alice', 'trip_usd_settled', 'u_alice', 'Alice', 'ADMIN', 1, 1000)")
            sqlite.execSQL("INSERT INTO `trip_members` VALUES('m_usd_bob', 'trip_usd_settled', 'u_bob', 'Bob', 'MEMBER', 1, 1000)")
            sqlite.execSQL("INSERT INTO `expenses` VALUES('exp_usd_1', 'trip_usd_settled', 'Hotel', 'HOTEL', 'MEMBER', 'm_usd_alice', 120.0, 'USD', 1.0, 120, 'EQUAL', NULL, 'Room', 1200, 'm_usd_alice', 1200, 1)")
            sqlite.execSQL("INSERT INTO `expenses` VALUES('exp_usd_2', 'trip_usd_settled', 'Dinner', 'FOOD', 'FUND', NULL, 80.0, 'USD', 1.0, 80, 'EQUAL', NULL, 'Group meal', 1300, 'm_usd_alice', 1300, 1)")
            sqlite.execSQL("INSERT INTO `expense_splits` VALUES('sp_usd_1a', 'exp_usd_1', 'trip_usd_settled', 'm_usd_alice', 60, NULL)")
            sqlite.execSQL("INSERT INTO `expense_splits` VALUES('sp_usd_1b', 'exp_usd_1', 'trip_usd_settled', 'm_usd_bob', 60, NULL)")
            sqlite.execSQL("INSERT INTO `expense_splits` VALUES('sp_usd_2a', 'exp_usd_2', 'trip_usd_settled', 'm_usd_alice', 40, NULL)")
            sqlite.execSQL("INSERT INTO `expense_splits` VALUES('sp_usd_2b', 'exp_usd_2', 'trip_usd_settled', 'm_usd_bob', 40, NULL)")
            sqlite.execSQL("INSERT INTO `fund_contributions` VALUES('fund_usd_1', 'trip_usd_settled', 'm_usd_alice', 50, 'USD', 1.0, 50, 'Fund A', 1100, 'm_usd_alice')")
            sqlite.execSQL("INSERT INTO `fund_contributions` VALUES('fund_usd_2', 'trip_usd_settled', 'm_usd_bob', 50, 'USD', 1.0, 50, 'Fund B', 1150, 'm_usd_alice')")
            sqlite.execSQL("INSERT INTO `settlement_transfers` (`id`, `tripId`, `fromMemberId`, `toMemberId`, `amount`, `transferNote`, `isCompleted`, `completedAmount`, `updatedAt`) VALUES('tr_usd_done', 'trip_usd_settled', 'm_usd_bob', 'm_usd_alice', 50, 'USDSET7', 1, 50, 1700000000000)")
            sqlite.execSQL("INSERT INTO `settlement_transfers` (`id`, `tripId`, `fromMemberId`, `toMemberId`, `amount`, `transferNote`, `isCompleted`, `completedAmount`, `updatedAt`) VALUES('tr_usd_pending', 'trip_usd_settled', 'm_usd_alice', 'm_usd_bob', 20, 'USDSET7-FUND', 0, NULL, 1700000000000)")
            sqlite.execSQL(
                "INSERT INTO `settlement_snapshots` VALUES('snap_usd_1', 'trip_usd_settled', 'Final USD Settlement', 1700000000000, 200, 100, 80, 20, ?)",
                arrayOf<Any>(usdSnapshotJsonV7)
            )

            // Đoàn 2: VND đã khóa sổ (isSettled = 1) — không được thay đổi bất kỳ số liệu nào
            sqlite.execSQL("INSERT INTO `trips` VALUES('trip_vnd_settled', 'Đoàn Hà Nội VND', 'Locked VND trip', 'VNDSET7', 1000, 2000, 'VND', 1, 1700000005000, 1000, 1)")
            sqlite.execSQL("INSERT INTO `trip_members` VALUES('m_vnd_an', 'trip_vnd_settled', 'u_an', 'An', 'ADMIN', 1, 1000)")
            sqlite.execSQL("INSERT INTO `trip_members` VALUES('m_vnd_binh', 'trip_vnd_settled', 'u_binh', 'Bình', 'MEMBER', 1, 1000)")
            sqlite.execSQL("INSERT INTO `expenses` VALUES('exp_vnd_1', 'trip_vnd_settled', 'Bữa tối', 'FOOD', 'MEMBER', 'm_vnd_an', 500000.0, 'VND', 1.0, 500000, 'EQUAL', NULL, '', 1200, 'm_vnd_an', 1200, 1)")
            sqlite.execSQL("INSERT INTO `expense_splits` VALUES('sp_vnd_1a', 'exp_vnd_1', 'trip_vnd_settled', 'm_vnd_an', 250000, NULL)")
            sqlite.execSQL("INSERT INTO `expense_splits` VALUES('sp_vnd_1b', 'exp_vnd_1', 'trip_vnd_settled', 'm_vnd_binh', 250000, NULL)")
            sqlite.execSQL("INSERT INTO `fund_contributions` VALUES('fund_vnd_1', 'trip_vnd_settled', 'm_vnd_an', 300000, 'VND', 1.0, 300000, 'Quỹ', 1100, 'm_vnd_an')")
            sqlite.execSQL("INSERT INTO `settlement_transfers` (`id`, `tripId`, `fromMemberId`, `toMemberId`, `amount`, `transferNote`, `isCompleted`, `completedAmount`, `updatedAt`) VALUES('tr_vnd_done', 'trip_vnd_settled', 'm_vnd_binh', 'm_vnd_an', 250000, 'VNDSET7', 1, 250000, 1700000005000)")
            sqlite.execSQL(
                "INSERT INTO `settlement_snapshots` VALUES('snap_vnd_1', 'trip_vnd_settled', 'Quyết toán VND', 1700000005000, 500000, 300000, 0, 300000, ?)",
                arrayOf<Any>(vndSnapshotJsonV7)
            )

            // Cài đặt đầy đủ các trigger khóa sổ của DB v7 trước khi nâng cấp
            installV7Triggers(sqlite)
        } finally {
            sqlite.close()
        }

        // 2. Nâng cấp DB v7 -> v8 qua Room + MIGRATION_7_8
        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_7_8)
            .allowMainThreadQueries()
            .build()

        try {
            // 3. Xác nhận mọi số tiền của đoàn USD đã khóa sổ được nhân đúng 100
            val usdExp1 = migratedDb.expenseDao().getExpenseById("exp_usd_1")!!
            val usdExp2 = migratedDb.expenseDao().getExpenseById("exp_usd_2")!!
            assertEquals(120.0, usdExp1.totalAmount, 0.0001)
            assertEquals(12000L, usdExp1.convertedTotalAmount)
            assertEquals(80.0, usdExp2.totalAmount, 0.0001)
            assertEquals(8000L, usdExp2.convertedTotalAmount)

            val usdSplits1 = migratedDb.expenseDao().getSplitsByExpenseOnce("exp_usd_1")
            assertEquals(2, usdSplits1.size)
            assertTrue(usdSplits1.all { it.amount == 6000L })

            val usdSplits2 = migratedDb.expenseDao().getSplitsByExpenseOnce("exp_usd_2")
            assertEquals(2, usdSplits2.size)
            assertTrue(usdSplits2.all { it.amount == 4000L })

            val usdFunds = migratedDb.fundDao().getFundContributionsOnce("trip_usd_settled")
            assertEquals(2, usdFunds.size)
            assertTrue(usdFunds.all { it.amount == 5000L && it.convertedAmount == 5000L })

            val usdDoneTransfer = migratedDb.settlementDao().getTransferById("tr_usd_done")!!
            assertEquals(5000L, usdDoneTransfer.amount)
            assertTrue(usdDoneTransfer.isCompleted)
            assertEquals(5000L, usdDoneTransfer.completedAmount)

            val usdPendingTransfer = migratedDb.settlementDao().getTransferById("tr_usd_pending")!!
            assertEquals(2000L, usdPendingTransfer.amount)
            assertFalse(usdPendingTransfer.isCompleted)
            assertNull(usdPendingTransfer.completedAmount)

            // 4. Xác nhận snapshot columns VÀ settlementJson của đoàn USD được nhân đúng 100, trường phi tiền tệ giữ nguyên
            val usdSnapshot = migratedDb.settlementDao().getSnapshotById("snap_usd_1")
            assertNotNull(usdSnapshot)
            assertEquals(20000L, usdSnapshot!!.totalExpenses)
            assertEquals(10000L, usdSnapshot.totalFundCollected)
            assertEquals(8000L, usdSnapshot.totalFundSpent)
            assertEquals(2000L, usdSnapshot.remainingFund)

            val usdJson = JSONObject(usdSnapshot.settlementJson)
            // Trường phi tiền tệ cấp gốc giữ nguyên
            assertEquals(1, usdJson.getInt("version"))
            assertEquals("trip_usd_settled", usdJson.getString("tripId"))
            assertEquals("US Settled Trip", usdJson.getString("tripTitle"))
            assertEquals("USDSET7", usdJson.getString("joinCode"))
            assertEquals(1700000000000L, usdJson.getLong("settledAt"))
            assertEquals("m_usd_alice", usdJson.getString("settledByMemberId"))
            assertEquals("Alice", usdJson.getString("settledByMemberName"))

            // summary: số tiền x100, các trường count/boolean giữ nguyên
            val usdSummary = usdJson.getJSONObject("summary")
            assertEquals(20000L, usdSummary.getLong("totalExpenses"))
            assertEquals(12000L, usdSummary.getLong("personalPaidExpenses"))
            assertEquals(8000L, usdSummary.getLong("fundPaidExpenses"))
            assertEquals(10000L, usdSummary.getLong("totalFundCollected"))
            assertEquals(2000L, usdSummary.getLong("remainingFund"))
            assertEquals(0L, usdSummary.getLong("balanceDiscrepancy"))
            assertTrue(usdSummary.getBoolean("isBalanced"))
            assertEquals(2, usdSummary.getInt("memberCount"))
            assertEquals(2, usdSummary.getInt("expenseCount"))

            // members: số tiền (kể cả số âm balance) x100, tên/vai trò/trạng thái giữ nguyên
            val usdMembers = usdJson.getJSONArray("members")
            assertEquals(2, usdMembers.length())
            val aliceJson = usdMembers.getJSONObject(0)
            assertEquals("m_usd_alice", aliceJson.getString("memberId"))
            assertEquals("Alice", aliceJson.getString("name"))
            assertEquals("ADMIN", aliceJson.getString("role"))
            assertEquals(17000L, aliceJson.getLong("totalPaid"))
            assertEquals(12000L, aliceJson.getLong("outOfPocketPaid"))
            assertEquals(5000L, aliceJson.getLong("fundContributed"))
            assertEquals(10000L, aliceJson.getLong("totalOwed"))
            assertEquals(7000L, aliceJson.getLong("balance"))
            assertEquals("RECEIVE", aliceJson.getString("status"))

            val bobJson = usdMembers.getJSONObject(1)
            assertEquals("m_usd_bob", bobJson.getString("memberId"))
            assertEquals("Bob", bobJson.getString("name"))
            assertEquals("MEMBER", bobJson.getString("role"))
            assertEquals(5000L, bobJson.getLong("totalPaid"))
            assertEquals(0L, bobJson.getLong("outOfPocketPaid"))
            assertEquals(5000L, bobJson.getLong("fundContributed"))
            assertEquals(10000L, bobJson.getLong("totalOwed"))
            assertEquals(-5000L, bobJson.getLong("balance"))
            assertEquals("PAY", bobJson.getString("status"))

            // transfers: amount & completedAmount (non-null) x100, completedAmount = null và isCompleted giữ nguyên
            val usdTransfers = usdJson.getJSONArray("transfers")
            assertEquals(2, usdTransfers.length())
            val trDoneJson = usdTransfers.getJSONObject(0)
            assertEquals("tr_usd_done", trDoneJson.getString("id"))
            assertEquals(5000L, trDoneJson.getLong("amount"))
            assertTrue(trDoneJson.getBoolean("isCompleted"))
            assertEquals(5000L, trDoneJson.getLong("completedAmount"))
            assertEquals("USDSET7", trDoneJson.getString("transferNote"))

            val trPendingJson = usdTransfers.getJSONObject(1)
            assertEquals("tr_usd_pending", trPendingJson.getString("id"))
            assertEquals(2000L, trPendingJson.getLong("amount"))
            assertFalse(trPendingJson.getBoolean("isCompleted"))
            assertTrue(trPendingJson.isNull("completedAmount"))
            assertEquals("USDSET7-FUND", trPendingJson.getString("transferNote"))

            // 5. Xác nhận đoàn VND không đổi (cả bảng lẫn settlementJson)
            val vndExp = migratedDb.expenseDao().getExpenseById("exp_vnd_1")!!
            assertEquals(500000.0, vndExp.totalAmount, 0.0001)
            assertEquals(500000L, vndExp.convertedTotalAmount)

            val vndSplits = migratedDb.expenseDao().getSplitsByExpenseOnce("exp_vnd_1")
            assertEquals(2, vndSplits.size)
            assertTrue(vndSplits.all { it.amount == 250000L })

            val vndFund = migratedDb.fundDao().getFundContributionsOnce("trip_vnd_settled").single()
            assertEquals(300000L, vndFund.amount)
            assertEquals(300000L, vndFund.convertedAmount)

            val vndTransfer = migratedDb.settlementDao().getTransferById("tr_vnd_done")!!
            assertEquals(250000L, vndTransfer.amount)
            assertEquals(250000L, vndTransfer.completedAmount)
            assertTrue(vndTransfer.isCompleted)

            val vndSnapshot = migratedDb.settlementDao().getSnapshotById("snap_vnd_1")!!
            assertEquals(500000L, vndSnapshot.totalExpenses)
            assertEquals(300000L, vndSnapshot.totalFundCollected)
            assertEquals(0L, vndSnapshot.totalFundSpent)
            assertEquals(300000L, vndSnapshot.remainingFund)

            val vndJson = JSONObject(vndSnapshot.settlementJson)
            assertEquals(500000L, vndJson.getJSONObject("summary").getLong("totalExpenses"))
            assertEquals(300000L, vndJson.getJSONObject("summary").getLong("totalFundCollected"))
            assertEquals(2, vndJson.getJSONObject("summary").getInt("memberCount"))
            assertEquals(1, vndJson.getJSONObject("summary").getInt("expenseCount"))
            assertEquals(-250000L, vndJson.getJSONArray("members").getJSONObject(1).getLong("balance"))
            assertEquals(250000L, vndJson.getJSONArray("transfers").getJSONObject(0).getLong("amount"))
            assertEquals(250000L, vndJson.getJSONArray("transfers").getJSONObject(0).getLong("completedAmount"))

            // 6. Xác nhận PRAGMA foreign_key_check rỗng
            migratedDb.openHelper.readableDatabase.query("PRAGMA foreign_key_check").use { fkCursor ->
                assertEquals("PRAGMA foreign_key_check phải rỗng sau migration 7->8", 0, fkCursor.count)
            }

            // 7. Xác nhận toàn bộ trigger đã được tạo lại và hoạt động chặn sửa đoàn đã khóa sổ
            val triggerNames = mutableSetOf<String>()
            migratedDb.openHelper.readableDatabase.query("SELECT name FROM sqlite_master WHERE type = 'trigger'").use { c ->
                while (c.moveToNext()) {
                    triggerNames.add(c.getString(0))
                }
            }
            val expectedTriggers = listOf(
                "trg_prevent_expense_update_when_settled",
                "trg_prevent_split_update_when_settled",
                "trg_prevent_fund_update_when_settled",
                "trg_prevent_settlement_transfer_update_when_settled",
                "trg_check_expense_update",
                "trg_check_split_update",
                "trg_check_fund_update",
                "trg_check_settlement_transfer_update",
                "trg_prevent_delete_member_with_financials",
                "trg_prevent_settlement_transfer_delete_when_settled"
            )
            for (trigger in expectedTriggers) {
                assertTrue("Trigger '$trigger' phải được tạo lại sau MIGRATION_7_8", triggerNames.contains(trigger))
            }

            val writableDb = migratedDb.openHelper.writableDatabase
            assertThrows(SQLiteConstraintException::class.java) {
                writableDb.execSQL("UPDATE `expenses` SET `convertedTotalAmount` = 99999 WHERE `id` = 'exp_usd_1'")
            }
            assertThrows(SQLiteConstraintException::class.java) {
                writableDb.execSQL("UPDATE `expense_splits` SET `amount` = 99999 WHERE `id` = 'sp_usd_1a'")
            }
            assertThrows(SQLiteConstraintException::class.java) {
                writableDb.execSQL("UPDATE `fund_contributions` SET `amount` = 99999 WHERE `id` = 'fund_usd_1'")
            }
            assertThrows(SQLiteConstraintException::class.java) {
                writableDb.execSQL("UPDATE `settlement_transfers` SET `amount` = 99999 WHERE `id` = 'tr_usd_done'")
            }
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun backupSchemaV7Upgrade_scalesUsdSettlementJsonAndPreservesNonMoneyFieldsAndVndTrip() {
        val usdSnapshotJsonV7 = JSONObject().apply {
            put("version", 1)
            put("tripId", "bk_trip_usd")
            put("tripTitle", "London Backup v7")
            put("joinCode", "BKUSD7")
            put("settledAt", 1700000100000L)
            put("settledByMemberId", "bk_m1")
            put("settledByMemberName", "Alice")
            put("summary", JSONObject().apply {
                put("totalExpenses", 100L)
                put("personalPaidExpenses", 100L)
                put("fundPaidExpenses", 0L)
                put("totalFundCollected", 200L)
                put("remainingFund", 200L)
                put("balanceDiscrepancy", 0L)
                put("isBalanced", true)
                put("memberCount", 2)
                put("expenseCount", 1)
            })
            put("members", JSONArray().apply {
                put(JSONObject().apply {
                    put("memberId", "bk_m1")
                    put("name", "Alice")
                    put("role", "ADMIN")
                    put("totalPaid", 100L)
                    put("outOfPocketPaid", 100L)
                    put("fundContributed", 0L)
                    put("totalOwed", 50L)
                    put("balance", 50L)
                    put("status", "RECEIVE")
                })
                put(JSONObject().apply {
                    put("memberId", "bk_m2")
                    put("name", "Bob")
                    put("role", "MEMBER")
                    put("totalPaid", 200L)
                    put("outOfPocketPaid", 0L)
                    put("fundContributed", 200L)
                    put("totalOwed", 50L)
                    put("balance", 150L)
                    put("status", "RECEIVE")
                })
            })
            put("transfers", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", "bk_tr_usd")
                    put("fromMemberId", "bk_m2")
                    put("fromMemberName", "Bob")
                    put("toMemberId", "bk_m1")
                    put("toMemberName", "Alice")
                    put("amount", 50L)
                    put("transferNote", "BKUSD7")
                    put("isCompleted", true)
                    put("completedAmount", 50L)
                })
                put(JSONObject().apply {
                    put("id", "bk_tr_usd_open")
                    put("fromMemberId", "bk_m1")
                    put("fromMemberName", "Alice")
                    put("toMemberId", "bk_m2")
                    put("toMemberName", "Bob")
                    put("amount", 10L)
                    put("transferNote", "BKUSD7-2")
                    put("isCompleted", false)
                    put("completedAmount", JSONObject.NULL)
                })
            })
        }.toString()

        val vndSnapshotJsonV7 = JSONObject().apply {
            put("version", 1)
            put("tripId", "bk_trip_vnd")
            put("tripTitle", "Đà Nẵng v7")
            put("joinCode", "BKVND7")
            put("settledAt", 1700000200000L)
            put("summary", JSONObject().apply {
                put("totalExpenses", 400000L)
                put("personalPaidExpenses", 400000L)
                put("fundPaidExpenses", 0L)
                put("totalFundCollected", 0L)
                put("remainingFund", 0L)
                put("balanceDiscrepancy", 0L)
                put("isBalanced", true)
                put("memberCount", 2)
                put("expenseCount", 1)
            })
            put("members", JSONArray().apply {
                put(JSONObject().apply {
                    put("memberId", "bk_v1")
                    put("name", "An")
                    put("role", "ADMIN")
                    put("totalPaid", 400000L)
                    put("outOfPocketPaid", 400000L)
                    put("fundContributed", 0L)
                    put("totalOwed", 200000L)
                    put("balance", 200000L)
                    put("status", "RECEIVE")
                })
            })
            put("transfers", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", "bk_tr_vnd")
                    put("fromMemberId", "bk_v2")
                    put("fromMemberName", "Bình")
                    put("toMemberId", "bk_v1")
                    put("toMemberName", "An")
                    put("amount", 200000L)
                    put("transferNote", "BKVND7")
                    put("isCompleted", true)
                    put("completedAmount", 200000L)
                })
            })
        }.toString()

        val backupJson = JSONObject().apply {
            put("metadata", JSONObject().apply {
                put("appName", "TripFinance")
                put("backupVersion", 1)
                put("schemaVersion", 7)
                put("createdAt", 1700000100000L)
                put("totalTrips", 2)
                put("totalMembers", 4)
                put("totalExpenses", 2)
                put("totalSplits", 4)
                put("totalFunds", 1)
                put("totalSnapshots", 2)
                put("totalTransfers", 2)
            })
            put("trips", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", "bk_trip_usd")
                    put("title", "London Backup v7")
                    put("description", "USD v7")
                    put("joinCode", "BKUSD7")
                    put("startDate", 1000L)
                    put("endDate", 2000L)
                    put("baseCurrency", "USD")
                    put("isSettled", true)
                    put("settledAt", 1700000100000L)
                    put("createdAt", 1000L)
                    put("version", 1L)
                })
                put(JSONObject().apply {
                    put("id", "bk_trip_vnd")
                    put("title", "Đà Nẵng v7")
                    put("description", "VND v7")
                    put("joinCode", "BKVND7")
                    put("startDate", 1000L)
                    put("endDate", 2000L)
                    put("baseCurrency", "VND")
                    put("isSettled", true)
                    put("settledAt", 1700000200000L)
                    put("createdAt", 1000L)
                    put("version", 1L)
                })
            })
            put("members", JSONArray().apply {
                put(JSONObject().apply { put("id", "bk_m1"); put("tripId", "bk_trip_usd"); put("userId", "u1"); put("name", "Alice"); put("role", "ADMIN"); put("isActive", true); put("joinedAt", 1000L) })
                put(JSONObject().apply { put("id", "bk_m2"); put("tripId", "bk_trip_usd"); put("userId", "u2"); put("name", "Bob"); put("role", "MEMBER"); put("isActive", true); put("joinedAt", 1000L) })
                put(JSONObject().apply { put("id", "bk_v1"); put("tripId", "bk_trip_vnd"); put("userId", "u3"); put("name", "An"); put("role", "ADMIN"); put("isActive", true); put("joinedAt", 1000L) })
                put(JSONObject().apply { put("id", "bk_v2"); put("tripId", "bk_trip_vnd"); put("userId", "u4"); put("name", "Bình"); put("role", "MEMBER"); put("isActive", true); put("joinedAt", 1000L) })
            })
            put("expenses", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", "bk_exp_usd"); put("tripId", "bk_trip_usd"); put("title", "Cab"); put("category", "TRANSPORT")
                    put("payerType", "MEMBER"); put("payerMemberId", "bk_m1"); put("totalAmount", 100.0); put("currency", "USD")
                    put("exchangeRate", 1.0); put("convertedTotalAmount", 100L); put("splitType", "EQUAL"); put("note", "")
                    put("timestamp", 1200L); put("createdMemberId", "bk_m1"); put("updatedAt", 1200L); put("isSynced", true)
                })
                put(JSONObject().apply {
                    put("id", "bk_exp_vnd"); put("tripId", "bk_trip_vnd"); put("title", "Ăn tối"); put("category", "FOOD")
                    put("payerType", "MEMBER"); put("payerMemberId", "bk_v1"); put("totalAmount", 400000.0); put("currency", "VND")
                    put("exchangeRate", 1.0); put("convertedTotalAmount", 400000L); put("splitType", "EQUAL"); put("note", "")
                    put("timestamp", 1200L); put("createdMemberId", "bk_v1"); put("updatedAt", 1200L); put("isSynced", true)
                })
            })
            put("splits", JSONArray().apply {
                put(JSONObject().apply { put("id", "bk_sp_u1"); put("expenseId", "bk_exp_usd"); put("tripId", "bk_trip_usd"); put("memberId", "bk_m1"); put("amount", 50L) })
                put(JSONObject().apply { put("id", "bk_sp_u2"); put("expenseId", "bk_exp_usd"); put("tripId", "bk_trip_usd"); put("memberId", "bk_m2"); put("amount", 50L) })
                put(JSONObject().apply { put("id", "bk_sp_v1"); put("expenseId", "bk_exp_vnd"); put("tripId", "bk_trip_vnd"); put("memberId", "bk_v1"); put("amount", 200000L) })
                put(JSONObject().apply { put("id", "bk_sp_v2"); put("expenseId", "bk_exp_vnd"); put("tripId", "bk_trip_vnd"); put("memberId", "bk_v2"); put("amount", 200000L) })
            })
            put("fundContributions", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", "bk_fn_usd"); put("tripId", "bk_trip_usd"); put("memberId", "bk_m2")
                    put("amount", 200L); put("currency", "USD"); put("exchangeRate", 1.0); put("convertedAmount", 200L)
                    put("note", ""); put("timestamp", 1100L); put("recordedByMemberId", "bk_m1")
                })
            })
            put("settlementSnapshots", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", "bk_snap_usd"); put("tripId", "bk_trip_usd"); put("snapshotTitle", "Final USD")
                    put("createdAt", 1700000100000L); put("totalExpenses", 100L); put("totalFundCollected", 200L)
                    put("totalFundSpent", 0L); put("remainingFund", 200L); put("settlementJson", usdSnapshotJsonV7)
                })
                put(JSONObject().apply {
                    put("id", "bk_snap_vnd"); put("tripId", "bk_trip_vnd"); put("snapshotTitle", "Final VND")
                    put("createdAt", 1700000200000L); put("totalExpenses", 400000L); put("totalFundCollected", 0L)
                    put("totalFundSpent", 0L); put("remainingFund", 0L); put("settlementJson", vndSnapshotJsonV7)
                })
            })
            put("settlementTransfers", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", "bk_tr_usd"); put("tripId", "bk_trip_usd"); put("fromMemberId", "bk_m2"); put("toMemberId", "bk_m1")
                    put("amount", 50L); put("transferNote", "BKUSD7"); put("isCompleted", true); put("completedAmount", 50L); put("updatedAt", 1700000100000L)
                })
                put(JSONObject().apply {
                    put("id", "bk_tr_vnd"); put("tripId", "bk_trip_vnd"); put("fromMemberId", "bk_v2"); put("toMemberId", "bk_v1")
                    put("amount", 200000L); put("transferNote", "BKVND7"); put("isCompleted", true); put("completedAmount", 200000L); put("updatedAt", 1700000200000L)
                })
            })
        }.toString()

        val result = BackupRestoreManager.parseAndValidateBackup(backupJson)
        assertTrue("Parse & upgrade backup v7 phải thành công: ${result.exceptionOrNull()?.message}", result.isSuccess)
        val upgraded = result.getOrThrow()
        assertEquals(8, upgraded.metadata.schemaVersion)

        // Kiểm tra snapshot USD sau nâng cấp backup v7 -> v8
        val usdSnap = upgraded.settlementSnapshots.first { it.id == "bk_snap_usd" }
        assertEquals(10000L, usdSnap.totalExpenses)
        assertEquals(20000L, usdSnap.totalFundCollected)
        assertEquals(0L, usdSnap.totalFundSpent)
        assertEquals(20000L, usdSnap.remainingFund)

        val usdJson = JSONObject(usdSnap.settlementJson)
        assertEquals(1, usdJson.getInt("version"))
        assertEquals(1700000100000L, usdJson.getLong("settledAt"))
        assertEquals(10000L, usdJson.getJSONObject("summary").getLong("totalExpenses"))
        assertEquals(10000L, usdJson.getJSONObject("summary").getLong("personalPaidExpenses"))
        assertEquals(20000L, usdJson.getJSONObject("summary").getLong("totalFundCollected"))
        assertEquals(20000L, usdJson.getJSONObject("summary").getLong("remainingFund"))
        assertTrue(usdJson.getJSONObject("summary").getBoolean("isBalanced"))
        assertEquals(2, usdJson.getJSONObject("summary").getInt("memberCount"))
        assertEquals(1, usdJson.getJSONObject("summary").getInt("expenseCount"))

        val usdMembers = usdJson.getJSONArray("members")
        assertEquals(10000L, usdMembers.getJSONObject(0).getLong("totalPaid"))
        assertEquals(5000L, usdMembers.getJSONObject(0).getLong("balance"))
        assertEquals(20000L, usdMembers.getJSONObject(1).getLong("fundContributed"))
        assertEquals(15000L, usdMembers.getJSONObject(1).getLong("balance"))

        val usdTransfers = usdJson.getJSONArray("transfers")
        assertEquals(5000L, usdTransfers.getJSONObject(0).getLong("amount"))
        assertEquals(5000L, usdTransfers.getJSONObject(0).getLong("completedAmount"))
        assertTrue(usdTransfers.getJSONObject(0).getBoolean("isCompleted"))
        assertEquals(1000L, usdTransfers.getJSONObject(1).getLong("amount"))
        assertTrue(usdTransfers.getJSONObject(1).isNull("completedAmount"))
        assertFalse(usdTransfers.getJSONObject(1).getBoolean("isCompleted"))

        // Kiểm tra snapshot VND không đổi
        val vndSnap = upgraded.settlementSnapshots.first { it.id == "bk_snap_vnd" }
        assertEquals(400000L, vndSnap.totalExpenses)
        val vndJson = JSONObject(vndSnap.settlementJson)
        assertEquals(400000L, vndJson.getJSONObject("summary").getLong("totalExpenses"))
        assertEquals(200000L, vndJson.getJSONArray("members").getJSONObject(0).getLong("balance"))
        assertEquals(200000L, vndJson.getJSONArray("transfers").getJSONObject(0).getLong("amount"))
        assertEquals(200000L, vndJson.getJSONArray("transfers").getJSONObject(0).getLong("completedAmount"))
    }

    private fun createV7Schema(sqlite: SQLiteDatabase) {
        sqlite.execSQL("CREATE TABLE IF NOT EXISTS `trips` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `joinCode` TEXT NOT NULL, `startDate` INTEGER NOT NULL, `endDate` INTEGER NOT NULL, `baseCurrency` TEXT NOT NULL, `isSettled` INTEGER NOT NULL, `settledAt` INTEGER, `createdAt` INTEGER NOT NULL, `version` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        sqlite.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_trips_joinCode` ON `trips` (`joinCode`)")
        sqlite.execSQL("CREATE TABLE IF NOT EXISTS `trip_members` (`id` TEXT NOT NULL, `tripId` TEXT NOT NULL, `userId` TEXT NOT NULL, `name` TEXT NOT NULL, `role` TEXT NOT NULL, `isActive` INTEGER NOT NULL, `joinedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`tripId`) REFERENCES `trips`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_members_tripId` ON `trip_members` (`tripId`)")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_members_tripId_name` ON `trip_members` (`tripId`, `name`)")
        sqlite.execSQL("CREATE TABLE IF NOT EXISTS `expenses` (`id` TEXT NOT NULL, `tripId` TEXT NOT NULL, `title` TEXT NOT NULL, `category` TEXT NOT NULL, `payerType` TEXT NOT NULL, `payerMemberId` TEXT, `totalAmount` REAL NOT NULL, `currency` TEXT NOT NULL, `exchangeRate` REAL NOT NULL, `convertedTotalAmount` INTEGER NOT NULL, `splitType` TEXT NOT NULL, `receiptImageUri` TEXT, `note` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `createdMemberId` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`tripId`) REFERENCES `trips`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`payerMemberId`) REFERENCES `trip_members`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`createdMemberId`) REFERENCES `trip_members`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_tripId` ON `expenses` (`tripId`)")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_payerMemberId` ON `expenses` (`payerMemberId`)")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_createdMemberId` ON `expenses` (`createdMemberId`)")
        sqlite.execSQL("CREATE TABLE IF NOT EXISTS `expense_splits` (`id` TEXT NOT NULL, `expenseId` TEXT NOT NULL, `tripId` TEXT NOT NULL, `memberId` TEXT NOT NULL, `amount` INTEGER NOT NULL, `percentage` REAL, PRIMARY KEY(`id`), FOREIGN KEY(`expenseId`) REFERENCES `expenses`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`tripId`) REFERENCES `trips`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`memberId`) REFERENCES `trip_members`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_splits_expenseId` ON `expense_splits` (`expenseId`)")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_splits_tripId` ON `expense_splits` (`tripId`)")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_splits_memberId` ON `expense_splits` (`memberId`)")
        sqlite.execSQL("CREATE TABLE IF NOT EXISTS `fund_contributions` (`id` TEXT NOT NULL, `tripId` TEXT NOT NULL, `memberId` TEXT NOT NULL, `amount` INTEGER NOT NULL, `currency` TEXT NOT NULL, `exchangeRate` REAL NOT NULL, `convertedAmount` INTEGER NOT NULL, `note` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `recordedByMemberId` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`tripId`) REFERENCES `trips`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`memberId`) REFERENCES `trip_members`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`recordedByMemberId`) REFERENCES `trip_members`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_fund_contributions_tripId` ON `fund_contributions` (`tripId`)")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_fund_contributions_memberId` ON `fund_contributions` (`memberId`)")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_fund_contributions_recordedByMemberId` ON `fund_contributions` (`recordedByMemberId`)")
        sqlite.execSQL("CREATE TABLE IF NOT EXISTS `exchange_rates` (`id` TEXT NOT NULL, `tripId` TEXT NOT NULL, `currencyCode` TEXT NOT NULL, `rateToBase` REAL NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`tripId`) REFERENCES `trips`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_exchange_rates_tripId` ON `exchange_rates` (`tripId`)")
        sqlite.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_exchange_rates_tripId_currencyCode` ON `exchange_rates` (`tripId`, `currencyCode`)")
        sqlite.execSQL("CREATE TABLE IF NOT EXISTS `settlement_snapshots` (`id` TEXT NOT NULL, `tripId` TEXT NOT NULL, `snapshotTitle` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `totalExpenses` INTEGER NOT NULL, `totalFundCollected` INTEGER NOT NULL, `totalFundSpent` INTEGER NOT NULL, `remainingFund` INTEGER NOT NULL, `settlementJson` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`tripId`) REFERENCES `trips`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_settlement_snapshots_tripId` ON `settlement_snapshots` (`tripId`)")
        sqlite.execSQL("CREATE TABLE IF NOT EXISTS `audit_logs` (`id` TEXT NOT NULL, `tripId` TEXT NOT NULL, `actorMemberId` TEXT NOT NULL, `actorName` TEXT NOT NULL, `action` TEXT NOT NULL, `description` TEXT NOT NULL, `detailBefore` TEXT, `detailAfter` TEXT, `timestamp` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`tripId`) REFERENCES `trips`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_audit_logs_tripId` ON `audit_logs` (`tripId`)")
        sqlite.execSQL("CREATE TABLE IF NOT EXISTS `settlement_transfers` (`id` TEXT NOT NULL, `tripId` TEXT NOT NULL, `fromMemberId` TEXT NOT NULL, `toMemberId` TEXT NOT NULL, `amount` INTEGER NOT NULL, `transferNote` TEXT NOT NULL, `isCompleted` INTEGER NOT NULL DEFAULT 0, `completedAmount` INTEGER DEFAULT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`tripId`) REFERENCES `trips`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_settlement_transfers_tripId` ON `settlement_transfers` (`tripId`)")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_settlement_transfers_fromMemberId` ON `settlement_transfers` (`fromMemberId`)")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_settlement_transfers_toMemberId` ON `settlement_transfers` (`toMemberId`)")
    }

    private fun installV7Triggers(sqlite: SQLiteDatabase) {
        sqlite.execSQL("CREATE TRIGGER IF NOT EXISTS trg_prevent_expense_update_when_settled BEFORE UPDATE ON expenses BEGIN SELECT CASE WHEN (SELECT isSettled FROM trips WHERE id = OLD.tripId) = 1 THEN RAISE(ABORT, 'SETTLEMENT LOCKED') END; END;")
        sqlite.execSQL("CREATE TRIGGER IF NOT EXISTS trg_prevent_split_update_when_settled BEFORE UPDATE ON expense_splits BEGIN SELECT CASE WHEN (SELECT isSettled FROM trips WHERE id = OLD.tripId) = 1 THEN RAISE(ABORT, 'SETTLEMENT LOCKED') END; END;")
        sqlite.execSQL("CREATE TRIGGER IF NOT EXISTS trg_prevent_fund_update_when_settled BEFORE UPDATE ON fund_contributions BEGIN SELECT CASE WHEN (SELECT isSettled FROM trips WHERE id = OLD.tripId) = 1 THEN RAISE(ABORT, 'SETTLEMENT LOCKED') END; END;")
        sqlite.execSQL("CREATE TRIGGER IF NOT EXISTS trg_prevent_settlement_transfer_update_when_settled BEFORE UPDATE ON settlement_transfers BEGIN SELECT CASE WHEN (SELECT isSettled FROM trips WHERE id = OLD.tripId) = 1 AND (OLD.tripId != NEW.tripId OR OLD.fromMemberId != NEW.fromMemberId OR OLD.toMemberId != NEW.toMemberId OR OLD.amount != NEW.amount OR OLD.transferNote != NEW.transferNote) THEN RAISE(ABORT, 'SETTLEMENT LOCKED') END; END;")
        sqlite.execSQL("CREATE TRIGGER IF NOT EXISTS trg_check_expense_update BEFORE UPDATE ON expenses BEGIN SELECT CASE WHEN NEW.totalAmount < 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED') END; END;")
        sqlite.execSQL("CREATE TRIGGER IF NOT EXISTS trg_check_split_update BEFORE UPDATE ON expense_splits BEGIN SELECT CASE WHEN NEW.amount < 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED') END; END;")
        sqlite.execSQL("CREATE TRIGGER IF NOT EXISTS trg_check_fund_update BEFORE UPDATE ON fund_contributions BEGIN SELECT CASE WHEN NEW.amount < 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED') END; END;")
        sqlite.execSQL("CREATE TRIGGER IF NOT EXISTS trg_check_settlement_transfer_update BEFORE UPDATE ON settlement_transfers BEGIN SELECT CASE WHEN NEW.amount < 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED') END; END;")
    }
}

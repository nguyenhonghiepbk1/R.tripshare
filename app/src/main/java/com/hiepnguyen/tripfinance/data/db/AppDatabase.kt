package com.hiepnguyen.tripfinance.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.hiepnguyen.tripfinance.data.dao.*
import com.hiepnguyen.tripfinance.data.entity.*
import com.hiepnguyen.tripfinance.data.security.DatabaseKeyManager
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID

@Database(
    entities = [
        TripEntity::class,
        TripMemberEntity::class,
        ExpenseEntity::class,
        ExpenseSplitEntity::class,
        FundContributionEntity::class,
        ExchangeRateEntity::class,
        SettlementSnapshotEntity::class,
        AuditLogEntity::class,
        SettlementTransferEntity::class
    ],
    version = 8,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun tripDao(): TripDao
    abstract fun tripMemberDao(): TripMemberDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun fundDao(): FundDao
    abstract fun exchangeRateDao(): ExchangeRateDao
    abstract fun settlementDao(): SettlementDao
    abstract fun auditLogDao(): AuditLogDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Tạo bảng settlement_snapshots khớp 100% với Room schema
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `settlement_snapshots` (
                        `id` TEXT NOT NULL,
                        `tripId` TEXT NOT NULL,
                        `snapshotTitle` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `totalExpenses` INTEGER NOT NULL,
                        `totalFundCollected` INTEGER NOT NULL,
                        `totalFundSpent` INTEGER NOT NULL,
                        `remainingFund` INTEGER NOT NULL,
                        `settlementJson` TEXT NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`tripId`) REFERENCES `trips`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_settlement_snapshots_tripId` ON `settlement_snapshots` (`tripId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_tripId` ON `expenses` (`tripId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_payerMemberId` ON `expenses` (`payerMemberId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_createdMemberId` ON `expenses` (`createdMemberId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_splits_tripId` ON `expense_splits` (`tripId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_splits_expenseId` ON `expense_splits` (`expenseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_splits_memberId` ON `expense_splits` (`memberId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fund_contributions_tripId` ON `fund_contributions` (`tripId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fund_contributions_memberId` ON `fund_contributions` (`memberId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fund_contributions_recordedByMemberId` ON `fund_contributions` (`recordedByMemberId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_members_tripId` ON `trip_members` (`tripId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_members_tripId_name` ON `trip_members` (`tripId`, `name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_audit_logs_tripId` ON `audit_logs` (`tripId`)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Tái tạo bảng expenses với cột totalAmount dạng REAL hỗ trợ số thập phân (VD: 12.50 USD)
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `expenses_new` (
                        `id` TEXT NOT NULL,
                        `tripId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `payerType` TEXT NOT NULL,
                        `payerMemberId` TEXT,
                        `totalAmount` REAL NOT NULL,
                        `currency` TEXT NOT NULL,
                        `exchangeRate` REAL NOT NULL,
                        `convertedTotalAmount` INTEGER NOT NULL,
                        `splitType` TEXT NOT NULL,
                        `receiptImageUri` TEXT,
                        `note` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `createdMemberId` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `isSynced` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`tripId`) REFERENCES `trips`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`payerMemberId`) REFERENCES `trip_members`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                        FOREIGN KEY(`createdMemberId`) REFERENCES `trip_members`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                    )
                """.trimIndent())

                db.execSQL("""
                    INSERT INTO `expenses_new` (
                        `id`, `tripId`, `title`, `category`, `payerType`, `payerMemberId`,
                        `totalAmount`, `currency`, `exchangeRate`, `convertedTotalAmount`,
                        `splitType`, `receiptImageUri`, `note`, `timestamp`, `createdMemberId`,
                        `updatedAt`, `isSynced`
                    )
                    SELECT
                        `id`, `tripId`, `title`, `category`, `payerType`, `payerMemberId`,
                        CAST(`totalAmount` AS REAL), `currency`, `exchangeRate`, `convertedTotalAmount`,
                        `splitType`, `receiptImageUri`, `note`, `timestamp`, `createdMemberId`,
                        `updatedAt`, `isSynced`
                    FROM `expenses`
                """.trimIndent())

                db.execSQL("DROP TABLE `expenses`")
                db.execSQL("ALTER TABLE `expenses_new` RENAME TO `expenses`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_tripId` ON `expenses` (`tripId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_payerMemberId` ON `expenses` (`payerMemberId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_createdMemberId` ON `expenses` (`createdMemberId`)")

                // Đảm bảo đầy đủ tất cả index của schema v4
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_members_tripId` ON `trip_members` (`tripId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_members_tripId_name` ON `trip_members` (`tripId`, `name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_splits_expenseId` ON `expense_splits` (`expenseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_splits_tripId` ON `expense_splits` (`tripId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_splits_memberId` ON `expense_splits` (`memberId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fund_contributions_tripId` ON `fund_contributions` (`tripId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fund_contributions_memberId` ON `fund_contributions` (`memberId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fund_contributions_recordedByMemberId` ON `fund_contributions` (`recordedByMemberId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_exchange_rates_tripId` ON `exchange_rates` (`tripId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_exchange_rates_tripId_currencyCode` ON `exchange_rates` (`tripId`, `currencyCode`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_settlement_snapshots_tripId` ON `settlement_snapshots` (`tripId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_audit_logs_tripId` ON `audit_logs` (`tripId`)")

                // Bổ sung cột percentage cho bảng expense_splits nếu chưa có
                try {
                    db.execSQL("ALTER TABLE `expense_splits` ADD COLUMN `percentage` REAL")
                } catch (e: Exception) {
                    // Đã có cột percentage
                }

                // Tự động kiểm tra và chuyển đổi nếu bảng settlement_snapshots chứa cột cũ từ bản beta
                try {
                    val cursor = db.query("PRAGMA table_info(`settlement_snapshots`)")
                    var hasSnapshotDataJson = false
                    while (cursor.moveToNext()) {
                        val colName = cursor.getString(1)
                        if (colName == "snapshotDataJson") {
                            hasSnapshotDataJson = true
                            break
                        }
                    }
                    cursor.close()
                    if (hasSnapshotDataJson) {
                        db.execSQL("""
                            CREATE TABLE IF NOT EXISTS `settlement_snapshots_v4` (
                                `id` TEXT NOT NULL,
                                `tripId` TEXT NOT NULL,
                                `snapshotTitle` TEXT NOT NULL,
                                `createdAt` INTEGER NOT NULL,
                                `totalExpenses` INTEGER NOT NULL,
                                `totalFundCollected` INTEGER NOT NULL,
                                `totalFundSpent` INTEGER NOT NULL,
                                `remainingFund` INTEGER NOT NULL,
                                `settlementJson` TEXT NOT NULL,
                                PRIMARY KEY(`id`),
                                FOREIGN KEY(`tripId`) REFERENCES `trips`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                            )
                        """.trimIndent())
                        db.execSQL("""
                            INSERT INTO `settlement_snapshots_v4` (
                                `id`, `tripId`, `snapshotTitle`, `createdAt`, `totalExpenses`,
                                `totalFundCollected`, `totalFundSpent`, `remainingFund`, `settlementJson`
                            )
                            SELECT `id`, `tripId`, 'Bản quyết toán đã lưu', `createdAt`, `totalExpenses`,
                                   `totalFund`, `totalFund` - `remainingFund`, `remainingFund`, `snapshotDataJson`
                            FROM `settlement_snapshots`
                        """.trimIndent())
                        db.execSQL("DROP TABLE `settlement_snapshots`")
                        db.execSQL("ALTER TABLE `settlement_snapshots_v4` RENAME TO `settlement_snapshots`")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_settlement_snapshots_tripId` ON `settlement_snapshots` (`tripId`)")
                    }
                } catch (e: Exception) {
                    android.util.Log.w("AppDatabase", "Legacy migration check on settlement_snapshots: ${e.message}")
                }
            }
        }

        val MIGRATION_1_4 = object : Migration(1, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_1_2.migrate(db)
                MIGRATION_2_3.migrate(db)
                MIGRATION_3_4.migrate(db)
            }
        }

        val MIGRATION_2_4 = object : Migration(2, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_2_3.migrate(db)
                MIGRATION_3_4.migrate(db)
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Xóa bỏ các cột ngân hàng bankName, bankAccount, bankAccountHolder khỏi bảng trip_members một cách an toàn:
                // 1. Tạo bảng trip_members_new không có 3 cột ngân hàng
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `trip_members_new` (
                        `id` TEXT NOT NULL,
                        `tripId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `joinedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`tripId`) REFERENCES `trips`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())

                // 2. Chép toàn bộ dữ liệu thành viên từ trip_members cũ sang bảng mới
                db.execSQL("""
                    INSERT INTO `trip_members_new` (`id`, `tripId`, `userId`, `name`, `role`, `isActive`, `joinedAt`)
                    SELECT `id`, `tripId`, `userId`, `name`, `role`, `isActive`, `joinedAt`
                    FROM `trip_members`
                """.trimIndent())

                // 3. Xóa bảng cũ và đổi tên bảng mới thành trip_members
                db.execSQL("DROP TABLE `trip_members`")
                db.execSQL("ALTER TABLE `trip_members_new` RENAME TO `trip_members`")

                // 4. Tạo lại index đầy đủ khớp với Room schema v5
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_members_tripId` ON `trip_members` (`tripId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_members_tripId_name` ON `trip_members` (`tripId`, `name`)")

                // 5. Tạo lại ràng buộc và trigger trên bảng trip_members
                createDatabaseCheckConstraints(db)
            }
        }

        val MIGRATION_1_5 = object : Migration(1, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_1_2.migrate(db)
                MIGRATION_2_3.migrate(db)
                MIGRATION_3_4.migrate(db)
                MIGRATION_4_5.migrate(db)
            }
        }

        val MIGRATION_2_5 = object : Migration(2, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_2_3.migrate(db)
                MIGRATION_3_4.migrate(db)
                MIGRATION_4_5.migrate(db)
            }
        }

        val MIGRATION_3_5 = object : Migration(3, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_3_4.migrate(db)
                MIGRATION_4_5.migrate(db)
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `settlement_transfers` (
                        `id` TEXT NOT NULL,
                        `tripId` TEXT NOT NULL,
                        `fromMemberId` TEXT NOT NULL,
                        `toMemberId` TEXT NOT NULL,
                        `amount` INTEGER NOT NULL,
                        `transferNote` TEXT NOT NULL,
                        `isCompleted` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`tripId`) REFERENCES `trips`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_settlement_transfers_tripId` ON `settlement_transfers` (`tripId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_settlement_transfers_fromMemberId` ON `settlement_transfers` (`fromMemberId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_settlement_transfers_toMemberId` ON `settlement_transfers` (`toMemberId`)")
                createDatabaseCheckConstraints(db)
            }
        }

        val MIGRATION_1_6 = object : Migration(1, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_1_2.migrate(db)
                MIGRATION_2_3.migrate(db)
                MIGRATION_3_4.migrate(db)
                MIGRATION_4_5.migrate(db)
                MIGRATION_5_6.migrate(db)
            }
        }

        val MIGRATION_2_6 = object : Migration(2, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_2_3.migrate(db)
                MIGRATION_3_4.migrate(db)
                MIGRATION_4_5.migrate(db)
                MIGRATION_5_6.migrate(db)
            }
        }

        val MIGRATION_3_6 = object : Migration(3, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_3_4.migrate(db)
                MIGRATION_4_5.migrate(db)
                MIGRATION_5_6.migrate(db)
            }
        }

        val MIGRATION_4_6 = object : Migration(4, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_4_5.migrate(db)
                MIGRATION_5_6.migrate(db)
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `settlement_transfers` ADD COLUMN `completedAmount` INTEGER DEFAULT NULL")
                createDatabaseCheckConstraints(db)
            }
        }

        val MIGRATION_5_7 = object : Migration(5, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_5_6.migrate(db)
                MIGRATION_6_7.migrate(db)
            }
        }

        val MIGRATION_4_7 = object : Migration(4, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_4_5.migrate(db)
                MIGRATION_5_6.migrate(db)
                MIGRATION_6_7.migrate(db)
            }
        }

        val MIGRATION_3_7 = object : Migration(3, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_3_4.migrate(db)
                MIGRATION_4_5.migrate(db)
                MIGRATION_5_6.migrate(db)
                MIGRATION_6_7.migrate(db)
            }
        }

        val MIGRATION_2_7 = object : Migration(2, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_2_3.migrate(db)
                MIGRATION_3_4.migrate(db)
                MIGRATION_4_5.migrate(db)
                MIGRATION_5_6.migrate(db)
                MIGRATION_6_7.migrate(db)
            }
        }

        val MIGRATION_1_7 = object : Migration(1, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_1_2.migrate(db)
                MIGRATION_2_3.migrate(db)
                MIGRATION_3_4.migrate(db)
                MIGRATION_4_5.migrate(db)
                MIGRATION_5_6.migrate(db)
                MIGRATION_6_7.migrate(db)
            }
        }

        private fun safeScaleMinorUnits(value: Long, scale: Long): Long {
            if (scale == 1L || value == 0L) return value
            return try {
                Math.multiplyExact(value, scale)
            } catch (_: ArithmeticException) {
                if (value < 0L) Long.MIN_VALUE else com.hiepnguyen.tripfinance.domain.model.FinancialLimits.MAX_MINOR_TRANSACTION_AMOUNT
            }
        }

        private fun scaleJsonNumericField(obj: org.json.JSONObject, key: String, scale: Long): Boolean {
            if (!obj.has(key) || obj.isNull(key)) return false
            val rawVal = obj.opt(key)
            val scaled = when (rawVal) {
                is Long -> safeScaleMinorUnits(rawVal, scale)
                is Int -> safeScaleMinorUnits(rawVal.toLong(), scale)
                is Short -> safeScaleMinorUnits(rawVal.toLong(), scale)
                is Byte -> safeScaleMinorUnits(rawVal.toLong(), scale)
                is Double, is Float -> kotlin.math.round(rawVal.toDouble() * scale.toDouble()).toLong()
                else -> return false
            }
            obj.put(key, scaled)
            return true
        }

        /**
         * Nhân hệ số (mặc định x100) cho toàn bộ trường số tiền bên trong settlementJson
         * của các đoàn tiền gốc 2 chữ số thập phân khi nâng cấp từ schema < 8 lên v8,
         * giữ nguyên tuyệt đối các trường phi tiền tệ (version, settledAt, memberCount,
         * expenseCount, isBalanced, isCompleted, chuỗi tên/ID, completedAmount = null...).
         */
        fun scaleSettlementSnapshotJson(settlementJson: String, scale: Long = 100L): String {
            if (scale == 1L || settlementJson.isBlank()) return settlementJson
            return try {
                val root = org.json.JSONObject(settlementJson)
                var modified = false

                val summaryObj = root.optJSONObject("summary")
                if (summaryObj != null) {
                    val summaryMoneyKeys = listOf(
                        "totalExpenses",
                        "personalPaidExpenses",
                        "fundPaidExpenses",
                        "totalFundCollected",
                        "totalFundSpent",
                        "remainingFund",
                        "balanceDiscrepancy"
                    )
                    for (key in summaryMoneyKeys) {
                        if (scaleJsonNumericField(summaryObj, key, scale)) {
                            modified = true
                        }
                    }
                }

                val membersArr = root.optJSONArray("members")
                if (membersArr != null) {
                    val memberMoneyKeys = listOf(
                        "totalPaid",
                        "outOfPocketPaid",
                        "fundContributed",
                        "totalOwed",
                        "balance"
                    )
                    for (i in 0 until membersArr.length()) {
                        val memberObj = membersArr.optJSONObject(i) ?: continue
                        for (key in memberMoneyKeys) {
                            if (scaleJsonNumericField(memberObj, key, scale)) {
                                modified = true
                            }
                        }
                    }
                }

                val transfersArr = root.optJSONArray("transfers")
                if (transfersArr != null) {
                    val transferMoneyKeys = listOf(
                        "amount",
                        "completedAmount"
                    )
                    for (i in 0 until transfersArr.length()) {
                        val transferObj = transfersArr.optJSONObject(i) ?: continue
                        for (key in transferMoneyKeys) {
                            if (scaleJsonNumericField(transferObj, key, scale)) {
                                modified = true
                            }
                        }
                    }
                }

                if (modified) root.toString(2) else settlementJson
            } catch (_: Exception) {
                settlementJson
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Tạm gỡ trigger chặn sửa khi đoàn đã khóa sổ để nâng cấp đơn vị tiền tệ (x100 minor units cho tiền tệ 2 chữ số thập phân)
                db.execSQL("DROP TRIGGER IF EXISTS `trg_prevent_expense_update_when_settled`")
                db.execSQL("DROP TRIGGER IF EXISTS `trg_prevent_split_update_when_settled`")
                db.execSQL("DROP TRIGGER IF EXISTS `trg_prevent_fund_update_when_settled`")
                db.execSQL("DROP TRIGGER IF EXISTS `trg_prevent_settlement_transfer_update_when_settled`")
                db.execSQL("DROP TRIGGER IF EXISTS `trg_check_expense_update`")
                db.execSQL("DROP TRIGGER IF EXISTS `trg_check_split_update`")
                db.execSQL("DROP TRIGGER IF EXISTS `trg_check_fund_update`")
                db.execSQL("DROP TRIGGER IF EXISTS `trg_check_settlement_transfer_update`")

                val twoDecimalTripCondition = "`tripId` IN (SELECT `id` FROM `trips` WHERE UPPER(TRIM(`baseCurrency`)) NOT IN ('VND', 'THB', 'JPY', 'CNY', 'KRW', 'IDR'))"
                db.execSQL("UPDATE `expenses` SET `convertedTotalAmount` = `convertedTotalAmount` * 100 WHERE $twoDecimalTripCondition")
                db.execSQL("UPDATE `expense_splits` SET `amount` = `amount` * 100 WHERE $twoDecimalTripCondition")
                db.execSQL("UPDATE `fund_contributions` SET `convertedAmount` = `convertedAmount` * 100 WHERE $twoDecimalTripCondition")
                db.execSQL("UPDATE `fund_contributions` SET `amount` = `amount` * 100 WHERE UPPER(TRIM(`currency`)) NOT IN ('VND', 'THB', 'JPY', 'CNY', 'KRW', 'IDR')")
                db.execSQL("UPDATE `settlement_transfers` SET `amount` = `amount` * 100 WHERE $twoDecimalTripCondition")
                db.execSQL("UPDATE `settlement_transfers` SET `completedAmount` = `completedAmount` * 100 WHERE `completedAmount` IS NOT NULL AND $twoDecimalTripCondition")
                db.execSQL("UPDATE `settlement_snapshots` SET `totalExpenses` = `totalExpenses` * 100, `totalFundCollected` = `totalFundCollected` * 100, `totalFundSpent` = `totalFundSpent` * 100, `remainingFund` = `remainingFund` * 100 WHERE $twoDecimalTripCondition")

                // Cập nhật các trường tiền tệ bên trong settlementJson cho các đoàn tiền gốc 2 chữ số thập phân
                val snapshotJsonUpdates = mutableListOf<Pair<String, String>>()
                db.query("SELECT `id`, `settlementJson` FROM `settlement_snapshots` WHERE $twoDecimalTripCondition").use { cursor ->
                    while (cursor.moveToNext()) {
                        val snapshotId = cursor.getString(0)
                        val rawJson = cursor.getString(1) ?: ""
                        val scaledJson = scaleSettlementSnapshotJson(rawJson, 100L)
                        if (scaledJson != rawJson) {
                            snapshotJsonUpdates.add(snapshotId to scaledJson)
                        }
                    }
                }
                for ((snapshotId, scaledJson) in snapshotJsonUpdates) {
                    db.execSQL(
                        "UPDATE `settlement_snapshots` SET `settlementJson` = ? WHERE `id` = ?",
                        arrayOf<Any>(scaledJson, snapshotId)
                    )
                }

                // Khôi phục đầy đủ toàn bộ ràng buộc & trigger khóa sổ
                createDatabaseCheckConstraints(db)
            }
        }

        val MIGRATION_6_8 = object : Migration(6, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_6_7.migrate(db)
                MIGRATION_7_8.migrate(db)
            }
        }

        val MIGRATION_5_8 = object : Migration(5, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_5_6.migrate(db)
                MIGRATION_6_7.migrate(db)
                MIGRATION_7_8.migrate(db)
            }
        }

        val MIGRATION_4_8 = object : Migration(4, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_4_5.migrate(db)
                MIGRATION_5_6.migrate(db)
                MIGRATION_6_7.migrate(db)
                MIGRATION_7_8.migrate(db)
            }
        }

        val MIGRATION_3_8 = object : Migration(3, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_3_4.migrate(db)
                MIGRATION_4_5.migrate(db)
                MIGRATION_5_6.migrate(db)
                MIGRATION_6_7.migrate(db)
                MIGRATION_7_8.migrate(db)
            }
        }

        val MIGRATION_2_8 = object : Migration(2, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_2_3.migrate(db)
                MIGRATION_3_4.migrate(db)
                MIGRATION_4_5.migrate(db)
                MIGRATION_5_6.migrate(db)
                MIGRATION_6_7.migrate(db)
                MIGRATION_7_8.migrate(db)
            }
        }

        val MIGRATION_1_8 = object : Migration(1, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_1_2.migrate(db)
                MIGRATION_2_3.migrate(db)
                MIGRATION_3_4.migrate(db)
                MIGRATION_4_5.migrate(db)
                MIGRATION_5_6.migrate(db)
                MIGRATION_6_7.migrate(db)
                MIGRATION_7_8.migrate(db)
            }
        }

        @Synchronized
        fun resetDatabase(context: Context) {
            try {
                INSTANCE?.close()
            } catch (e: Throwable) {
                android.util.Log.w("AppDatabase", "Error closing database during reset: ${e.message}")
            }
            INSTANCE = null
            try {
                context.deleteDatabase("trip_finance_database")
                val dbFile = context.getDatabasePath("trip_finance_database")
                java.io.File(dbFile.path + "-wal").delete()
                java.io.File(dbFile.path + "-shm").delete()
                java.io.File(dbFile.path + "-journal").delete()
                dbFile.delete()
            } catch (e: Throwable) {
                android.util.Log.w("AppDatabase", "Error deleting database files: ${e.message}")
            }
            com.hiepnguyen.tripfinance.data.security.DatabaseKeyManager.clearDatabaseCredentials(context)
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): AppDatabase {
            val passphrase = com.hiepnguyen.tripfinance.data.security.DatabaseKeyManager.getOrCreateDatabasePassphrase(context)
            val isTest = com.hiepnguyen.tripfinance.data.security.DatabaseKeyManager.isTestEnvironment()
            val sqlCipherFactory = try {
                try {
                    System.loadLibrary("sqlcipher")
                } catch (loadErr: Throwable) {
                    if (isTest) {
                        throw loadErr
                    }
                    android.util.Log.w("AppDatabase", "Explicit System.loadLibrary(sqlcipher) note: ${loadErr.message}")
                }
                SupportOpenHelperFactory(passphrase)
            } catch (e: Throwable) {
                if (isTest) {
                    android.util.Log.w("AppDatabase", "SQLCipher native libraries not available in test runtime (JVM): ${e.message}")
                    null
                } else {
                    // FAIL-CLOSED ARCHITECTURE: Tuyệt đối không mở CSDL không mã hóa trên thiết bị
                    throw com.hiepnguyen.tripfinance.data.security.DatabaseSecurityException(
                        "Không thể nạp thư viện mã hóa SQLCipher trên thiết bị. Để bảo vệ dữ liệu tài chính, ứng dụng dừng khởi tạo CSDL: ${e.message}",
                        e,
                        com.hiepnguyen.tripfinance.data.security.DatabaseSecurityErrorType.SQLCIPHER_LOAD_FAILED
                    )
                }
            }

            // Kiểm tra kép: Trên thiết bị Android thật, bắt buộc phải có SupportOpenHelperFactory của SQLCipher
            if (sqlCipherFactory == null && !isTest) {
                throw com.hiepnguyen.tripfinance.data.security.DatabaseSecurityException(
                    "Lỗi bảo mật: SQLCipher SupportOpenHelperFactory bị rỗng. Dừng khởi tạo để tránh tạo DB không mã hóa (Fail-Closed).",
                    null,
                    com.hiepnguyen.tripfinance.data.security.DatabaseSecurityErrorType.SQLCIPHER_LOAD_FAILED
                )
            }

            val builder = Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "trip_finance_database"
            )
            .addMigrations(
                MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6,
                MIGRATION_1_4, MIGRATION_2_4, MIGRATION_1_5, MIGRATION_2_5, MIGRATION_3_5,
                MIGRATION_1_6, MIGRATION_2_6, MIGRATION_3_6, MIGRATION_4_6,
                MIGRATION_6_7, MIGRATION_5_7, MIGRATION_4_7, MIGRATION_3_7, MIGRATION_2_7, MIGRATION_1_7,
                MIGRATION_7_8, MIGRATION_6_8, MIGRATION_5_8, MIGRATION_4_8, MIGRATION_3_8, MIGRATION_2_8, MIGRATION_1_8
            )

            if (sqlCipherFactory != null) {
                builder.openHelperFactory(sqlCipherFactory)
            }

            return builder
                .addCallback(object : Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        try {
                            db.execSQL("PRAGMA foreign_keys = ON;")
                            createDatabaseCheckConstraints(db)
                        } catch (e: Exception) {
                            android.util.Log.w("AppDatabase", "Warning on database open constraints", e)
                        }
                    }

                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        try {
                            db.execSQL("PRAGMA foreign_keys = ON;")
                            createDatabaseCheckConstraints(db)
                        } catch (e: Exception) {
                            android.util.Log.w("AppDatabase", "Warning on database create constraints", e)
                        }
                    }
                })
                .build()
        }

        fun createDatabaseCheckConstraints(db: SupportSQLiteDatabase) {
            // 1. RÀNG BUỘC CƠ SỞ DỮ LIỆU: CHẶN ĐỨNG THAO TÁC XÓA THÀNH VIÊN ĐÃ CÓ PHÁT SINH TÀI CHÍNH / CHI TIÊU
            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_prevent_delete_member_with_financials
                BEFORE DELETE ON trip_members
                BEGIN
                    SELECT CASE
                        WHEN (SELECT COUNT(*) FROM expenses WHERE payerMemberId = OLD.id OR createdMemberId = OLD.id) > 0
                            THEN RAISE(ABORT, 'CHECK CONSTRAINT VIOLATION: Không thể xóa thành viên đã có phát sinh chi tiêu (người chi hoặc người tạo khoản chi). Hãy chuyển sang trạng thái Vô hiệu hoá (Deactivate) để bảo toàn chứng từ kế toán.')
                        WHEN (SELECT COUNT(*) FROM expense_splits WHERE memberId = OLD.id) > 0
                            THEN RAISE(ABORT, 'CHECK CONSTRAINT VIOLATION: Không thể xóa thành viên đang có dữ liệu phân bổ chia tiền. Hãy chuyển sang trạng thái Vô hiệu hoá (Deactivate) để bảo toàn chứng từ kế toán.')
                        WHEN (SELECT COUNT(*) FROM fund_contributions WHERE memberId = OLD.id OR recordedByMemberId = OLD.id) > 0
                            THEN RAISE(ABORT, 'CHECK CONSTRAINT VIOLATION: Không thể xóa thành viên đã có phát sinh nộp hoặc thu quỹ chung. Hãy chuyển sang trạng thái Vô hiệu hoá (Deactivate).')
                    END;
                END;
            """.trimIndent())

            // 2. RÀNG BUỘC KIỂM TRA SỐ TIỀN CHI TIÊU KHÔNG ĐƯỢC ÂM VÀ TỶ GIÁ DƯƠNG
            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_check_expense_insert
                BEFORE INSERT ON expenses
                BEGIN
                    SELECT CASE
                        WHEN NEW.totalAmount < 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED: totalAmount cannot be negative')
                        WHEN NEW.convertedTotalAmount < 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED: convertedTotalAmount cannot be negative')
                        WHEN NEW.exchangeRate <= 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED: exchangeRate must be positive')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_check_expense_update
                BEFORE UPDATE ON expenses
                BEGIN
                    SELECT CASE
                        WHEN NEW.totalAmount < 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED: totalAmount cannot be negative')
                        WHEN NEW.convertedTotalAmount < 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED: convertedTotalAmount cannot be negative')
                        WHEN NEW.exchangeRate <= 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED: exchangeRate must be positive')
                    END;
                END;
            """.trimIndent())

            // 3. RÀNG BUỘC PHÂN BỔ CHI TIÊU KHÔNG ĐƯỢC ÂM
            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_check_split_insert
                BEFORE INSERT ON expense_splits
                BEGIN
                    SELECT CASE
                        WHEN NEW.amount < 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED: split amount cannot be negative')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_check_split_update
                BEFORE UPDATE ON expense_splits
                BEGIN
                    SELECT CASE
                        WHEN NEW.amount < 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED: split amount cannot be negative')
                    END;
                END;
            """.trimIndent())

            // 4. RÀNG BUỘC TIỀN ĐÓNG QUÝ KHÔNG ĐƯỢC ÂM
            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_check_fund_insert
                BEFORE INSERT ON fund_contributions
                BEGIN
                    SELECT CASE
                        WHEN NEW.amount < 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED: fund amount cannot be negative')
                        WHEN NEW.convertedAmount < 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED: fund convertedAmount cannot be negative')
                        WHEN NEW.exchangeRate <= 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED: fund exchangeRate must be positive')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_check_fund_update
                BEFORE UPDATE ON fund_contributions
                BEGIN
                    SELECT CASE
                        WHEN NEW.amount < 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED: fund amount cannot be negative')
                        WHEN NEW.convertedAmount < 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED: fund convertedAmount cannot be negative')
                        WHEN NEW.exchangeRate <= 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED: fund exchangeRate must be positive')
                    END;
                END;
            """.trimIndent())

            // 5. RÀNG BUỘC TỶ GIÁ NGOẠI TỆ PHẢI DƯƠNG
            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_check_rate_insert
                BEFORE INSERT ON exchange_rates
                BEGIN
                    SELECT CASE
                        WHEN NEW.rateToBase <= 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED: exchange rate must be positive')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_check_rate_update
                BEFORE UPDATE ON exchange_rates
                BEGIN
                    SELECT CASE
                        WHEN NEW.rateToBase <= 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED: exchange rate must be positive')
                    END;
                END;
            """.trimIndent())

            // 6. RÀNG BUỘC BẢO VỆ NIÊM PHONG KHÓA SỔ TẠI CƠ SỞ DỮ LIỆU (DATABASE LEVEL LOCKING):
            // Ngăn chặn tuyệt đối mọi hành vi chèn, sửa, xóa chi tiêu, phân bổ, quỹ, thành viên, tỷ giá
            // trên các chuyến đi đã khóa sổ (isSettled = 1), phòng ngừa triệt để lỗi TOCTOU / Race Condition.
            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_prevent_expense_insert_when_settled
                BEFORE INSERT ON expenses
                BEGIN
                    SELECT CASE
                        WHEN (SELECT isSettled FROM trips WHERE id = NEW.tripId) = 1
                            THEN RAISE(ABORT, 'SETTLEMENT LOCKED: Chuyến đi đã khóa sổ quyết toán. Không thể thêm khoản chi mới!')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_prevent_expense_update_when_settled
                BEFORE UPDATE ON expenses
                BEGIN
                    SELECT CASE
                        WHEN (SELECT isSettled FROM trips WHERE id = OLD.tripId) = 1
                            THEN RAISE(ABORT, 'SETTLEMENT LOCKED: Chuyến đi đã khóa sổ quyết toán. Không thể sửa khoản chi!')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_prevent_expense_delete_when_settled
                BEFORE DELETE ON expenses
                BEGIN
                    SELECT CASE
                        WHEN (SELECT isSettled FROM trips WHERE id = OLD.tripId) = 1
                            THEN RAISE(ABORT, 'SETTLEMENT LOCKED: Chuyến đi đã khóa sổ quyết toán. Không thể xóa khoản chi!')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_prevent_split_insert_when_settled
                BEFORE INSERT ON expense_splits
                BEGIN
                    SELECT CASE
                        WHEN (SELECT isSettled FROM trips WHERE id = NEW.tripId) = 1
                            THEN RAISE(ABORT, 'SETTLEMENT LOCKED: Chuyến đi đã khóa sổ quyết toán. Không thể thêm phân bổ chi phí!')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_prevent_split_update_when_settled
                BEFORE UPDATE ON expense_splits
                BEGIN
                    SELECT CASE
                        WHEN (SELECT isSettled FROM trips WHERE id = OLD.tripId) = 1
                            THEN RAISE(ABORT, 'SETTLEMENT LOCKED: Chuyến đi đã khóa sổ quyết toán. Không thể sửa phân bổ chi phí!')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_prevent_split_delete_when_settled
                BEFORE DELETE ON expense_splits
                BEGIN
                    SELECT CASE
                        WHEN (SELECT isSettled FROM trips WHERE id = OLD.tripId) = 1
                            THEN RAISE(ABORT, 'SETTLEMENT LOCKED: Chuyến đi đã khóa sổ quyết toán. Không thể xóa phân bổ chi phí!')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_prevent_fund_insert_when_settled
                BEFORE INSERT ON fund_contributions
                BEGIN
                    SELECT CASE
                        WHEN (SELECT isSettled FROM trips WHERE id = NEW.tripId) = 1
                            THEN RAISE(ABORT, 'SETTLEMENT LOCKED: Chuyến đi đã khóa sổ quyết toán. Không thể nộp quỹ mới!')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_prevent_fund_delete_when_settled
                BEFORE DELETE ON fund_contributions
                BEGIN
                    SELECT CASE
                        WHEN (SELECT isSettled FROM trips WHERE id = OLD.tripId) = 1
                            THEN RAISE(ABORT, 'SETTLEMENT LOCKED: Chuyến đi đã khóa sổ quyết toán. Không thể xóa khoản nộp quỹ!')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_prevent_fund_update_when_settled
                BEFORE UPDATE ON fund_contributions
                BEGIN
                    SELECT CASE
                        WHEN (SELECT isSettled FROM trips WHERE id = OLD.tripId) = 1
                            THEN RAISE(ABORT, 'SETTLEMENT LOCKED: Chuyến đi đã khóa sổ quyết toán. Không thể sửa khoản nộp quỹ!')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_prevent_member_insert_when_settled
                BEFORE INSERT ON trip_members
                BEGIN
                    SELECT CASE
                        WHEN (SELECT isSettled FROM trips WHERE id = NEW.tripId) = 1
                            THEN RAISE(ABORT, 'SETTLEMENT LOCKED: Chuyến đi đã khóa sổ quyết toán. Không thể thêm thành viên mới!')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_prevent_member_update_when_settled
                BEFORE UPDATE ON trip_members
                BEGIN
                    SELECT CASE
                        WHEN (SELECT isSettled FROM trips WHERE id = OLD.tripId) = 1 AND (OLD.isActive != NEW.isActive OR OLD.role != NEW.role)
                            THEN RAISE(ABORT, 'SETTLEMENT LOCKED: Chuyến đi đã khóa sổ quyết toán. Không thể thay đổi trạng thái hoặc vai trò thành viên!')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_prevent_member_delete_when_settled
                BEFORE DELETE ON trip_members
                BEGIN
                    SELECT CASE
                        WHEN (SELECT isSettled FROM trips WHERE id = OLD.tripId) = 1
                            THEN RAISE(ABORT, 'SETTLEMENT LOCKED: Chuyến đi đã khóa sổ quyết toán. Không thể xóa thành viên!')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_prevent_rate_insert_when_settled
                BEFORE INSERT ON exchange_rates
                BEGIN
                    SELECT CASE
                        WHEN (SELECT isSettled FROM trips WHERE id = NEW.tripId) = 1
                            THEN RAISE(ABORT, 'SETTLEMENT LOCKED: Chuyến đi đã khóa sổ quyết toán. Không thể thêm tỷ giá mới!')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_prevent_rate_update_when_settled
                BEFORE UPDATE ON exchange_rates
                BEGIN
                    SELECT CASE
                        WHEN (SELECT isSettled FROM trips WHERE id = OLD.tripId) = 1
                            THEN RAISE(ABORT, 'SETTLEMENT LOCKED: Chuyến đi đã khóa sổ quyết toán. Không thể thay đổi tỷ giá ngoại tệ!')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_prevent_rate_delete_when_settled
                BEFORE DELETE ON exchange_rates
                BEGIN
                    SELECT CASE
                        WHEN (SELECT isSettled FROM trips WHERE id = OLD.tripId) = 1
                            THEN RAISE(ABORT, 'SETTLEMENT LOCKED: Chuyến đi đã khóa sổ quyết toán. Không thể xóa tỷ giá ngoại tệ!')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_prevent_trip_delete_when_settled
                BEFORE DELETE ON trips
                BEGIN
                    SELECT CASE
                        WHEN OLD.isSettled = 1
                            THEN RAISE(ABORT, 'SETTLEMENT LOCKED: Chuyến đi đã khóa sổ quyết toán. Không thể xóa chuyến đi!')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_prevent_trip_tamper_when_settled
                BEFORE UPDATE ON trips
                BEGIN
                    SELECT CASE
                        WHEN OLD.isSettled = 1 AND NEW.isSettled = 1 AND (
                            OLD.title != NEW.title OR
                            OLD.baseCurrency != NEW.baseCurrency OR
                            OLD.startDate != NEW.startDate OR
                            OLD.endDate != NEW.endDate OR
                            OLD.joinCode != NEW.joinCode
                        )
                            THEN RAISE(ABORT, 'SETTLEMENT LOCKED: Chuyến đi đã khóa sổ quyết toán. Không thể sửa đổi thông tin chuyến đi!')
                    END;
                END;
            """.trimIndent())

            // 7. RÀNG BUỘC TOÀN VẸN THÀNH VIÊN THEO ĐOÀN (CROSS-TRIP MEMBER INTEGRITY):
            // Ngăn chặn người chi, người tạo khoản chi, người nộp quỹ hoặc người chịu chi trong splits
            // thuộc chuyến đi khác được gán vào chi tiêu/quỹ của chuyến đi này.
            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_check_expense_members_belong_to_same_trip_insert
                BEFORE INSERT ON expenses
                BEGIN
                    SELECT CASE
                        WHEN NEW.payerType = 'MEMBER' AND NEW.payerMemberId IS NOT NULL AND (
                            SELECT COUNT(*) FROM trip_members WHERE id = NEW.payerMemberId AND tripId = NEW.tripId
                        ) = 0
                            THEN RAISE(ABORT, 'VALIDATION FAILED: Người chi trả không thuộc danh sách thành viên của đoàn này!')
                        WHEN (
                            SELECT COUNT(*) FROM trip_members WHERE id = NEW.createdMemberId AND tripId = NEW.tripId
                        ) = 0
                            THEN RAISE(ABORT, 'VALIDATION FAILED: Người tạo khoản chi không thuộc danh sách thành viên của đoàn này!')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_check_expense_members_belong_to_same_trip_update
                BEFORE UPDATE ON expenses
                BEGIN
                    SELECT CASE
                        WHEN NEW.payerType = 'MEMBER' AND NEW.payerMemberId IS NOT NULL AND (
                            SELECT COUNT(*) FROM trip_members WHERE id = NEW.payerMemberId AND tripId = NEW.tripId
                        ) = 0
                            THEN RAISE(ABORT, 'VALIDATION FAILED: Người chi trả không thuộc danh sách thành viên của đoàn này!')
                        WHEN (
                            SELECT COUNT(*) FROM trip_members WHERE id = NEW.createdMemberId AND tripId = NEW.tripId
                        ) = 0
                            THEN RAISE(ABORT, 'VALIDATION FAILED: Người tạo khoản chi không thuộc danh sách thành viên của đoàn này!')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_check_split_member_belongs_to_same_trip_insert
                BEFORE INSERT ON expense_splits
                BEGIN
                    SELECT CASE
                        WHEN (
                            SELECT COUNT(*) FROM trip_members WHERE id = NEW.memberId AND tripId = NEW.tripId
                        ) = 0
                            THEN RAISE(ABORT, 'VALIDATION FAILED: Người chịu chi trong phân bổ không thuộc danh sách thành viên của đoàn này!')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_check_split_member_belongs_to_same_trip_update
                BEFORE UPDATE ON expense_splits
                BEGIN
                    SELECT CASE
                        WHEN (
                            SELECT COUNT(*) FROM trip_members WHERE id = NEW.memberId AND tripId = NEW.tripId
                        ) = 0
                            THEN RAISE(ABORT, 'VALIDATION FAILED: Người chịu chi trong phân bổ không thuộc danh sách thành viên của đoàn này!')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_check_fund_member_belongs_to_same_trip_insert
                BEFORE INSERT ON fund_contributions
                BEGIN
                    SELECT CASE
                        WHEN (
                            SELECT COUNT(*) FROM trip_members WHERE id = NEW.memberId AND tripId = NEW.tripId
                        ) = 0
                            THEN RAISE(ABORT, 'VALIDATION FAILED: Người nộp quỹ không thuộc danh sách thành viên của đoàn này!')
                        WHEN (
                            SELECT COUNT(*) FROM trip_members WHERE id = NEW.recordedByMemberId AND tripId = NEW.tripId
                        ) = 0
                            THEN RAISE(ABORT, 'VALIDATION FAILED: Người ghi nhận nộp quỹ không thuộc danh sách thành viên của đoàn này!')
                    END;
                END;
            """.trimIndent())

            // 8. RÀNG BUỘC CHO BẢNG GỢI Ý CHUYỂN KHOẢN (SETTLEMENT TRANSFERS):
            // - Kiểm tra số tiền chuyển không âm
            // - Khi đoàn đã khóa sổ: CHO PHÉP đánh dấu cột trạng thái isCompleted,
            //   nhưng KHÓA CHẶT mọi cột tài chính khác (amount, fromMemberId, toMemberId, tripId, transferNote),
            //   và CHẶN xóa bản ghi gợi ý chuyển khoản.
            val hasSettlementTransfers = try {
                db.query("SELECT 1 FROM sqlite_master WHERE type='table' AND name='settlement_transfers'").use { it.moveToFirst() }
            } catch (e: Exception) {
                false
            }
            if (hasSettlementTransfers) {
                db.execSQL("""
                    CREATE TRIGGER IF NOT EXISTS trg_check_settlement_transfer_insert
                    BEFORE INSERT ON settlement_transfers
                    BEGIN
                        SELECT CASE
                            WHEN NEW.amount < 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED: transfer amount cannot be negative')
                            WHEN NEW.completedAmount IS NOT NULL AND NEW.completedAmount < 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED: completedAmount cannot be negative')
                        END;
                    END;
                """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_check_settlement_transfer_update
                BEFORE UPDATE ON settlement_transfers
                BEGIN
                    SELECT CASE
                        WHEN NEW.amount < 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED: transfer amount cannot be negative')
                        WHEN NEW.completedAmount IS NOT NULL AND NEW.completedAmount < 0 THEN RAISE(ABORT, 'CHECK CONSTRAINT FAILED: completedAmount cannot be negative')
                    END;
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_prevent_settlement_transfer_update_when_settled
                BEFORE UPDATE ON settlement_transfers
                BEGIN
                    SELECT CASE
                        WHEN (SELECT isSettled FROM trips WHERE id = OLD.tripId) = 1 AND (
                            OLD.tripId != NEW.tripId OR
                            OLD.fromMemberId != NEW.fromMemberId OR
                            OLD.toMemberId != NEW.toMemberId OR
                            OLD.amount != NEW.amount OR
                            OLD.transferNote != NEW.transferNote
                        )
                            THEN RAISE(ABORT, 'SETTLEMENT LOCKED: Chuyến đi đã khóa sổ quyết toán. Không thể sửa đổi thông tin tài chính chuyển khoản, chỉ được cập nhật trạng thái đã chuyển!')
                    END;
                END;
            """.trimIndent())

                db.execSQL("""
                    CREATE TRIGGER IF NOT EXISTS trg_prevent_settlement_transfer_delete_when_settled
                    BEFORE DELETE ON settlement_transfers
                    BEGIN
                        SELECT CASE
                            WHEN (SELECT isSettled FROM trips WHERE id = OLD.tripId) = 1
                                THEN RAISE(ABORT, 'SETTLEMENT LOCKED: Chuyến đi đã khóa sổ quyết toán. Không thể xóa gợi ý chuyển khoản!')
                        END;
                    END;
                """.trimIndent())
            }
        }
    }
}

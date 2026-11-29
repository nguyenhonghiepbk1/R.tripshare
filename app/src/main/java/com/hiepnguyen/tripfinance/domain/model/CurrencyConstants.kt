package com.hiepnguyen.tripfinance.domain.model

import java.math.BigDecimal
import java.math.RoundingMode
import java.security.SecureRandom
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Tỷ giá quy đổi ngoại tệ mặc định sang VND.
 * Thống nhất toàn bộ ứng dụng tại một nguồn duy nhất (Single Source of Truth).
 */
object SupportedCurrencies {
    data class CurrencyInfo(
        val code: String,
        val nameVi: String,
        val nameEn: String,
        val symbol: String
    )

    val LIST = listOf(
        CurrencyInfo("VND", "Việt Nam Đồng", "Vietnamese Dong", "₫"),
        CurrencyInfo("USD", "Đô la Mỹ", "US Dollar", "$"),
        CurrencyInfo("EUR", "Euro", "Euro", "€"),
        CurrencyInfo("JPY", "Yên Nhật", "Japanese Yen", "¥"),
        CurrencyInfo("KRW", "Won Hàn Quốc", "South Korean Won", "₩"),
        CurrencyInfo("SGD", "Đô la Singapore", "Singapore Dollar", "S$"),
        CurrencyInfo("THB", "Baht Thái", "Thai Baht", "฿"),
        CurrencyInfo("CNY", "Nhân dân tệ", "Chinese Yuan", "¥"),
        CurrencyInfo("GBP", "Bảng Anh", "British Pound", "£"),
        CurrencyInfo("AUD", "Đô la Úc", "Australian Dollar", "A$"),
        CurrencyInfo("IDR", "Rupiah Indonesia", "Indonesian Rupiah", "Rp")
    )

    val ZERO_DECIMAL_CURRENCIES: Set<String> = setOf("VND", "THB", "JPY", "CNY", "KRW", "IDR")

    fun isZeroDecimalCurrency(code: String): Boolean {
        return ZERO_DECIMAL_CURRENCIES.contains(code.trim().uppercase(Locale.ROOT))
    }

    fun getDecimalPlaces(code: String): Int {
        return if (isZeroDecimalCurrency(code)) 0 else 2
    }

    fun getMinorUnitScale(code: String): Long {
        return if (isZeroDecimalCurrency(code)) 1L else 100L
    }

    fun roundAmountForCurrency(amount: Double, currency: String): Double {
        if (!amount.isFinite() || amount.isNaN()) return 0.0
        val scale = getDecimalPlaces(currency)
        val rounded = BigDecimal.valueOf(amount)
            .setScale(scale, RoundingMode.HALF_UP)
            .toDouble()
        return if (rounded == 0.0) 0.0 else rounded
    }

    fun toMinorUnits(amount: Double, currency: String): Long {
        if (!amount.isFinite() || amount.isNaN()) return 0L
        val decimalPlaces = getDecimalPlaces(currency)
        return try {
            BigDecimal.valueOf(amount)
                .setScale(decimalPlaces, RoundingMode.HALF_UP)
                .movePointRight(decimalPlaces)
                .longValueExact()
        } catch (_: ArithmeticException) {
            if (amount < 0.0) Long.MIN_VALUE else Long.MAX_VALUE
        }
    }

    fun fromMinorUnits(minorUnits: Long, currency: String): Double {
        val decimalPlaces = getDecimalPlaces(currency)
        return BigDecimal.valueOf(minorUnits, decimalPlaces).toDouble()
    }

    fun getSymbol(code: String): String {
        return LIST.find { it.code.equals(code, ignoreCase = true) }?.symbol ?: code
    }
}

/**
 * Tỷ giá quy đổi ngoại tệ mặc định sang tiền tệ gốc của đoàn.
 * Thống nhất toàn bộ ứng dụng tại một nguồn duy nhất (Single Source of Truth).
 */
object DefaultExchangeRates {
    const val RATE_USD = 25450.0
    const val RATE_EUR = 27600.0
    const val RATE_JPY = 168.0
    const val RATE_KRW = 18.5
    const val RATE_THB = 720.0
    const val RATE_SGD = 19200.0
    const val RATE_CNY = 3550.0
    const val RATE_GBP = 32500.0
    const val RATE_AUD = 16600.0
    const val RATE_IDR = 1.6

    val DEFAULT_RATES_MAP: Map<String, Double> = mapOf(
        "USD" to RATE_USD,
        "EUR" to RATE_EUR,
        "JPY" to RATE_JPY,
        "KRW" to RATE_KRW,
        "THB" to RATE_THB,
        "SGD" to RATE_SGD,
        "CNY" to RATE_CNY,
        "GBP" to RATE_GBP,
        "AUD" to RATE_AUD,
        "IDR" to RATE_IDR
    )

    private val usdEquivalents = mapOf(
        "USD" to 1.0,
        "EUR" to 1.08,
        "GBP" to 1.28,
        "AUD" to 0.65,
        "SGD" to 0.75,
        "CNY" to 0.14,
        "JPY" to 0.0066,
        "THB" to 0.028,
        "KRW" to 0.00073,
        "IDR" to 0.000063,
        "VND" to 0.0000392
    )

    private val vndEquivalents = mapOf(
        "VND" to 1.0,
        "USD" to RATE_USD,
        "EUR" to RATE_EUR,
        "GBP" to RATE_GBP,
        "AUD" to RATE_AUD,
        "SGD" to RATE_SGD,
        "CNY" to RATE_CNY,
        "JPY" to RATE_JPY,
        "THB" to RATE_THB,
        "KRW" to RATE_KRW,
        "IDR" to RATE_IDR
    )

    fun getRate(currency: String): Double {
        return DEFAULT_RATES_MAP[currency.trim().uppercase(Locale.ROOT)] ?: 1.0
    }

    fun getDefaultRateForBase(currency: String, baseCurrency: String): Double {
        val upperCode = currency.trim().uppercase(Locale.ROOT)
        val upperBase = baseCurrency.trim().uppercase(Locale.ROOT)
        if (upperCode == upperBase) return 1.0
        val rate = when (upperBase) {
            "VND" -> vndEquivalents[upperCode] ?: 1.0
            "USD" -> usdEquivalents[upperCode] ?: 1.0
            else -> {
                val codeInUsd = usdEquivalents[upperCode] ?: 1.0
                val baseInUsd = usdEquivalents[upperBase] ?: 1.0
                if (baseInUsd > 0.0) codeInUsd / baseInUsd else 1.0
            }
        }
        return if (rate > 0.0) rate else 1.0
    }

    /**
     * Tỷ giá khởi tạo tương đối giữa các cặp tiền tệ phổ biến so với tiền tệ gốc.
     */
    fun getDefaultRatesForBase(baseCurrency: String, tripId: String): List<com.hiepnguyen.tripfinance.data.entity.ExchangeRateEntity> {
        val allCodes = SupportedCurrencies.LIST.map { it.code }
        val upperBase = baseCurrency.trim().uppercase(Locale.ROOT)
        val list = mutableListOf<com.hiepnguyen.tripfinance.data.entity.ExchangeRateEntity>()

        for (code in allCodes) {
            if (code.equals(upperBase, ignoreCase = true)) continue
            val rate = getDefaultRateForBase(code, upperBase)
            list.add(
                com.hiepnguyen.tripfinance.data.entity.ExchangeRateEntity(
                    id = java.util.UUID.randomUUID().toString(),
                    tripId = tripId,
                    currencyCode = code,
                    rateToBase = rate
                )
            )
        }
        return list
    }
}

/**
 * Hạn mức và giới hạn số học cho các giao dịch tài chính
 */
object FinancialLimits {
    // Giới hạn số tiền giao dịch tối đa: 100 tỷ VND (hoặc 100 tỷ đơn vị tiền tệ)
    const val MAX_TRANSACTION_AMOUNT = 100_000_000_000L

    // Giới hạn quy đổi theo đơn vị nhỏ nhất (cents = *100 đối với tiền tệ 2 chữ số thập phân)
    const val MAX_MINOR_TRANSACTION_AMOUNT = MAX_TRANSACTION_AMOUNT * 100L

    // Giới hạn tỷ giá tối đa
    const val MAX_EXCHANGE_RATE = 1_000_000_000.0
}

sealed class AmountValidationResult {
    data class Success(val amount: Double, val isWholeNumber: Boolean) : AmountValidationResult()
    data class Error(val message: String) : AmountValidationResult()
}

sealed class RateValidationResult {
    data class Success(val rate: Double) : RateValidationResult()
    data class Error(val message: String) : RateValidationResult()
}

/**
 * Bộ xử lý và kiểm định số tiền chặt chẽ cho toàn bộ ứng dụng.
 * - Với VND: Loại bỏ số thập phân hoàn toàn.
 *   Xử lý chính xác dấu phân cách hàng nghìn (1.500 -> 1500, 25.450 -> 25450, 1.500.000 -> 1500000).
 *   Từ chối số thập phân trong VND (1.5, 1,5, 25.4, 1500.5 -> Báo lỗi rõ ràng).
 * - Với Ngoại tệ: Cho phép số thập phân (cents), kiểm tra định dạng chính xác.
 * - Tỷ giá: Bắt buộc phải là số dương hợp lệ, cấm ký tự lạ (như abc), cấm âm thầm gán mặc định 1.0.
 * - Chống tràn số, chống NaN, chống Infinity, kiểm soát hạn mức trần 100 tỷ.
 */
object FinancialInputValidator {

    fun parseAmount(input: String, currency: String): AmountValidationResult {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return AmountValidationResult.Error("Vui lòng nhập số tiền")
        }

        val upperCurr = currency.trim().uppercase(Locale.ROOT).ifEmpty { "VND" }
        if (SupportedCurrencies.isZeroDecimalCurrency(upperCurr)) {
            val normalized = trimmed.replace(" ", "")

            // 1. Chặn nếu có cả . và , (Ví dụ: 1.500.000,50) -> Số thập phân
            if (normalized.contains('.') && normalized.contains(',')) {
                return AmountValidationResult.Error("Tiền $upperCurr không hỗ trợ số thập phân")
            }

            // 2. Chặn ký tự lạ
            if (!normalized.all { it.isDigit() || it == '.' || it == ',' }) {
                return AmountValidationResult.Error("Số tiền $upperCurr chỉ bao gồm các chữ số")
            }

            // 3. Số nguyên thuần túy (VD: 1500, 25450, 1500000)
            if (normalized.all { it.isDigit() }) {
                val longVal = normalized.toLongOrNull()
                    ?: return AmountValidationResult.Error("Số tiền vượt quá giới hạn xử lý")
                if (longVal <= 0L) return AmountValidationResult.Error("Số tiền phải lớn hơn 0")
                if (longVal > FinancialLimits.MAX_TRANSACTION_AMOUNT) {
                    return AmountValidationResult.Error("Số tiền tối đa là 100 tỷ $upperCurr")
                }
                return AmountValidationResult.Success(longVal.toDouble(), isWholeNumber = true)
            }

            // 4. Có dấu chấm '.'
            if (normalized.contains('.')) {
                val parts = normalized.split('.')
                // Kiểm tra xem có phải định dạng phân cách hàng nghìn không:
                // Phần đầu 1..3 chữ số, tất cả các phần sau ĐÚNG 3 chữ số (VD: 1.500, 25.450, 1.500.000)
                val isThousandGrouping = parts.size > 1 &&
                        parts.all { it.isNotEmpty() && it.all { c -> c.isDigit() } } &&
                        parts.first().length in 1..3 &&
                        parts.drop(1).all { it.length == 3 }

                if (isThousandGrouping) {
                    val rawDigits = parts.joinToString("")
                    val longVal = rawDigits.toLongOrNull()
                        ?: return AmountValidationResult.Error("Số tiền vượt quá giới hạn xử lý")
                    if (longVal <= 0L) return AmountValidationResult.Error("Số tiền phải lớn hơn 0")
                    if (longVal > FinancialLimits.MAX_TRANSACTION_AMOUNT) {
                        return AmountValidationResult.Error("Số tiền tối đa là 100 tỷ $upperCurr")
                    }
                    return AmountValidationResult.Success(longVal.toDouble(), isWholeNumber = true)
                } else {
                    // Chứa dấu chấm nhưng không phải phân cách hàng nghìn (VD: 1.5, 25.45, 1.50)
                    return AmountValidationResult.Error("Tiền $upperCurr không hỗ trợ số thập phân (Ví dụ gõ 1.500 cho 1 nghìn 5 trăm)")
                }
            }

            // 5. Có dấu phẩy ','
            if (normalized.contains(',')) {
                val parts = normalized.split(',')
                val isThousandGrouping = parts.size > 1 &&
                        parts.all { it.isNotEmpty() && it.all { c -> c.isDigit() } } &&
                        parts.first().length in 1..3 &&
                        parts.drop(1).all { it.length == 3 }

                if (isThousandGrouping) {
                    val rawDigits = parts.joinToString("")
                    val longVal = rawDigits.toLongOrNull()
                        ?: return AmountValidationResult.Error("Số tiền vượt quá giới hạn xử lý")
                    if (longVal <= 0L) return AmountValidationResult.Error("Số tiền phải lớn hơn 0")
                    if (longVal > FinancialLimits.MAX_TRANSACTION_AMOUNT) {
                        return AmountValidationResult.Error("Số tiền tối đa là 100 tỷ $upperCurr")
                    }
                    return AmountValidationResult.Success(longVal.toDouble(), isWholeNumber = true)
                } else {
                    return AmountValidationResult.Error("Tiền $upperCurr không hỗ trợ số thập phân (Ví dụ gõ 1,500 cho 1 nghìn 5 trăm)")
                }
            }

            return AmountValidationResult.Error("Định dạng số tiền $upperCurr không hợp lệ")
        } else {
            // Các đồng tiền khác (USD, EUR, SGD, GBP, AUD,...): Cho phép thập phân và làm tròn đến 2 chữ số sau dấu phẩy
            var normalized = trimmed.replace(" ", "")
            if (!normalized.all { it.isDigit() || it == '.' || it == ',' }) {
                return AmountValidationResult.Error("Định dạng số tiền không hợp lệ")
            }

            val dotCount = normalized.count { it == '.' }
            val commaCount = normalized.count { it == ',' }

            var doubleVal: Double? = null
            if (dotCount == 0 && commaCount == 0) {
                doubleVal = normalized.toDoubleOrNull()
            } else if (dotCount > 1 && commaCount == 0) {
                // Dạng 1.500.000
                val parts = normalized.split('.')
                if (parts.size > 1 && parts.drop(1).all { it.length == 3 }) {
                    doubleVal = parts.joinToString("").toDoubleOrNull()
                }
            } else if (commaCount > 1 && dotCount == 0) {
                // Dạng 1,500,000
                val parts = normalized.split(',')
                if (parts.size > 1 && parts.drop(1).all { it.length == 3 }) {
                    doubleVal = parts.joinToString("").toDoubleOrNull()
                }
            } else if (dotCount >= 1 && commaCount == 1) {
                if (normalized.indexOf('.') < normalized.indexOf(',')) {
                    // 1.500,50
                    doubleVal = normalized.replace(".", "").replace(',', '.').toDoubleOrNull()
                } else {
                    // 1,500.50
                    doubleVal = normalized.replace(",", "").toDoubleOrNull()
                }
            } else if (commaCount >= 1 && dotCount == 1) {
                if (normalized.indexOf(',') < normalized.indexOf('.')) {
                    // 1,500.50
                    doubleVal = normalized.replace(",", "").toDoubleOrNull()
                } else {
                    // 1.500,50
                    doubleVal = normalized.replace(".", "").replace(',', '.').toDoubleOrNull()
                }
            } else if (commaCount == 1 && dotCount == 0) {
                // 12,50 hoặc 12,344 (nhất quán với dấu chấm đơn ở nhánh dưới)
                doubleVal = normalized.replace(',', '.').toDoubleOrNull()
            } else if (dotCount == 1 && commaCount == 0) {
                // 12.50
                doubleVal = normalized.toDoubleOrNull()
            }

            if (doubleVal == null || !doubleVal.isFinite() || doubleVal.isNaN()) {
                return AmountValidationResult.Error("Định dạng số tiền không hợp lệ")
            }
            if (doubleVal <= 0.0) {
                return AmountValidationResult.Error("Số tiền phải lớn hơn 0")
            }

            val roundedVal = SupportedCurrencies.roundAmountForCurrency(doubleVal, upperCurr)
            if (roundedVal <= 0.0) {
                return AmountValidationResult.Error("Số tiền phải lớn hơn 0")
            }
            if (roundedVal > FinancialLimits.MAX_TRANSACTION_AMOUNT) {
                return AmountValidationResult.Error("Số tiền tối đa là 100 tỷ")
            }

            val isWhole = (roundedVal % 1.0 == 0.0)
            return AmountValidationResult.Success(roundedVal, isWholeNumber = isWhole)
        }
    }

    fun parseRate(input: String, currency: String, baseCurrency: String = "VND"): RateValidationResult {
        if (currency.equals(baseCurrency, ignoreCase = true)) {
            return RateValidationResult.Success(1.0)
        }

        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return RateValidationResult.Error("Vui lòng nhập tỷ giá quy đổi")
        }

        val normalized = trimmed.replace(" ", "")
        // Bắt buộc chỉ chứa chữ số hoặc dấu phân cách, cấm chữ cái như "abc"
        if (!normalized.all { it.isDigit() || it == '.' || it == ',' }) {
            return RateValidationResult.Error("Tỷ giá không hợp lệ. Vui lòng nhập số dương (Ví dụ: 25450 hoặc 1.08)")
        }

        var rateVal: Double? = null
        if (normalized.contains('.') && normalized.split('.').size == 2 &&
            normalized.split('.')[1].length == 3 && normalized.split('.')[0].length in 1..3) {
            // Dạng 25.450 (nghìn)
            rateVal = normalized.replace(".", "").toDoubleOrNull()
        } else {
            rateVal = normalized.replace(',', '.').toDoubleOrNull()
        }

        if (rateVal == null || !rateVal.isFinite() || rateVal.isNaN() || rateVal <= 0.0) {
            return RateValidationResult.Error("Tỷ giá phải là số dương lớn hơn 0")
        }
        if (rateVal > FinancialLimits.MAX_EXCHANGE_RATE) {
            return RateValidationResult.Error("Tỷ giá vượt quá giới hạn tối đa cho phép")
        }

        return RateValidationResult.Success(rateVal)
    }

    /**
     * Quy đổi số tiền ngoại tệ sang tiền tệ gốc của đoàn an toàn, chống tràn số và làm tròn chuẩn.
     */
    fun convertToVnd(amount: Double, rate: Double): Long {
        if (!amount.isFinite() || !rate.isFinite() || amount.isNaN() || rate.isNaN() || amount <= 0.0 || rate <= 0.0) return 0L
        val product = amount * rate
        if (product > FinancialLimits.MAX_TRANSACTION_AMOUNT) {
            return FinancialLimits.MAX_TRANSACTION_AMOUNT
        }
        return kotlin.math.round(product).toLong()
    }

    fun convertToBase(amount: Double, rate: Double): Long = convertToVnd(amount, rate)

    /**
     * Quy đổi số tiền ngoại tệ sang đơn vị nhỏ nhất (minor units) của tiền tệ gốc của đoàn:
     * - Với VND, THB, JPY, CNY, KRW: scale = 1 (đơn vị đồng, làm tròn đến 1).
     * - Với USD, EUR, SGD, GBP, AUD...: scale = 100 (cents, làm tròn đến 0.01).
     */
    fun convertToBaseUnits(amount: Double, rate: Double, baseCurrency: String): Long {
        if (!amount.isFinite() || !rate.isFinite() || amount.isNaN() || rate.isNaN() || amount <= 0.0 || rate <= 0.0) {
            return 0L
        }
        val decimalPlaces = SupportedCurrencies.getDecimalPlaces(baseCurrency)
        val scale = SupportedCurrencies.getMinorUnitScale(baseCurrency)
        val maxMinorAmount = FinancialLimits.MAX_TRANSACTION_AMOUNT * scale
        return try {
            val product = BigDecimal.valueOf(amount).multiply(BigDecimal.valueOf(rate))
            val minorUnits = product
                .setScale(decimalPlaces, RoundingMode.HALF_UP)
                .movePointRight(decimalPlaces)
                .longValueExact()
            minorUnits.coerceIn(0L, maxMinorAmount)
        } catch (_: ArithmeticException) {
            maxMinorAmount
        }
    }
}

/**
 * Các phép toán cộng trừ tài chính an toàn, bảo vệ chống tràn số (Overflow Protection).
 */
object FinancialMath {
    fun safeAdd(a: Long, b: Long): Long {
        return try {
            Math.addExact(a, b)
        } catch (e: ArithmeticException) {
            if (a > 0 && b > 0) Long.MAX_VALUE else Long.MIN_VALUE
        }
    }

    fun safeSubtract(a: Long, b: Long): Long {
        return try {
            Math.subtractExact(a, b)
        } catch (e: ArithmeticException) {
            if (a > 0) Long.MAX_VALUE else Long.MIN_VALUE
        }
    }
}

inline fun <T> Iterable<T>.sumOfSafe(selector: (T) -> Long): Long {
    var sum = 0L
    for (element in this) {
        val value = selector(element)
        sum = FinancialMath.safeAdd(sum, value)
    }
    return sum
}

/**
 * Trình sinh mã đoàn ngẫu nhiên chuẩn mật mã (High Entropy Trip Code Generator).
 * 32^6 = 1.073.741.824 tổ hợp, triệt tiêu nguy cơ trùng lặp mã đoàn.
 */
object TripCodeGenerator {
    private val CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray() // 32 ký tự, không nhầm lẫn 0/O, 1/I
    private val random = SecureRandom()

    fun generateCode(prefix: String = "TRIP-"): String {
        val sb = StringBuilder(prefix)
        for (i in 0 until 6) {
            sb.append(CHARS[random.nextInt(CHARS.size)])
        }
        return sb.toString()
    }
}

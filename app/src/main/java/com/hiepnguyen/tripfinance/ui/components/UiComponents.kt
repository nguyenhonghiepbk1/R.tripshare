package com.hiepnguyen.tripfinance.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.hiepnguyen.tripfinance.data.entity.TripMemberEntity
import com.hiepnguyen.tripfinance.domain.model.BalanceStatus
import com.hiepnguyen.tripfinance.domain.model.SettlementTransfer
import com.hiepnguyen.tripfinance.domain.model.SupportedCurrencies
import com.hiepnguyen.tripfinance.ui.theme.*
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

import com.hiepnguyen.tripfinance.ui.locale.AppLanguage
import com.hiepnguyen.tripfinance.ui.locale.AppStrings
import com.hiepnguyen.tripfinance.ui.locale.LocalAppLanguage

object NumberFormatUtils {
    private val frenchSymbols = DecimalFormatSymbols(Locale.FRANCE).apply {
        groupingSeparator = ' '
        decimalSeparator = ','
    }
    private val integerFormatter = ThreadLocal.withInitial {
        DecimalFormat("#,##0", frenchSymbols).apply {
            roundingMode = RoundingMode.HALF_UP
        }
    }
    private val decimalFormatter = ThreadLocal.withInitial {
        DecimalFormat("#,##0.##", frenchSymbols).apply {
            roundingMode = RoundingMode.HALF_UP
        }
    }

    private fun formatInt(value: Long): String = integerFormatter.get()!!.format(value)

    private fun formatDec(value: Double): String = decimalFormatter.get()!!.format(value)

    fun formatVnd(amount: Long): String {
        return "${formatInt(amount)} đ"
    }

    fun formatVnd(amount: Double): String {
        val rounded = SupportedCurrencies.roundAmountForCurrency(amount, "VND").toLong()
        return "${formatInt(rounded)} đ"
    }

    fun formatCurrency(amount: Long, currency: String): String {
        val curr = currency.trim().uppercase(Locale.ROOT)
        if (!SupportedCurrencies.isZeroDecimalCurrency(curr)) {
            return formatCurrency(SupportedCurrencies.fromMinorUnits(amount, curr), currency)
        }
        return when (curr) {
            "VND" -> "${formatInt(amount)} đ"
            "JPY" -> "¥${formatInt(amount)}"
            "KRW" -> "₩${formatInt(amount)}"
            "THB" -> "${formatInt(amount)} ฿"
            "CNY" -> "${formatInt(amount)} ¥"
            "IDR" -> "Rp ${formatInt(amount)}"
            else -> "${formatInt(amount)} $currency"
        }
    }

    fun formatCurrency(amount: Double, currency: String): String {
        val curr = currency.trim().uppercase(Locale.ROOT)
        val rounded = SupportedCurrencies.roundAmountForCurrency(amount, curr)
        if (SupportedCurrencies.isZeroDecimalCurrency(curr)) {
            val intVal = rounded.toLong()
            return when (curr) {
                "VND" -> "${formatInt(intVal)} đ"
                "JPY" -> "¥${formatInt(intVal)}"
                "KRW" -> "₩${formatInt(intVal)}"
                "THB" -> "${formatInt(intVal)} ฿"
                "CNY" -> "${formatInt(intVal)} ¥"
                "IDR" -> "Rp ${formatInt(intVal)}"
                else -> "${formatInt(intVal)} $currency"
            }
        }
        return when (curr) {
            "USD" -> "$${formatDec(rounded)}"
            "EUR" -> "€${formatDec(rounded)}"
            "GBP" -> "£${formatDec(rounded)}"
            "SGD" -> "S$${formatDec(rounded)}"
            "AUD" -> "A$${formatDec(rounded)}"
            else -> "${formatDec(rounded)} $currency"
        }
    }

    /**
     * Định dạng tỷ giá hiển thị theo chuẩn Pháp: khoảng trắng phân cách hàng nghìn,
     * chỉ dùng dấu phẩy (,) phân cách phần nguyên và phần thập phân, không ký hiệu khoa học.
     */
    fun formatRate(rate: Double): String {
        if (!rate.isFinite() || rate.isNaN()) return "0"
        val plain = java.math.BigDecimal.valueOf(rate).stripTrailingZeros().toPlainString()
        val parts = plain.split('.')
        val intPart = parts[0]
        val groupedInt = groupFrenchInteger(intPart)
        return if (parts.size == 2 && parts[1].isNotEmpty()) {
            "$groupedInt,${parts[1]}"
        } else {
            groupedInt
        }
    }

    /**
     * Định dạng số thập phân gọn để điền sẵn vào ô nhập liệu theo quy tắc Pháp
     * (chỉ dùng dấu phẩy cho phần thập phân, không dùng dấu chấm hay ký hiệu khoa học).
     */
    fun formatEditableDecimal(value: Double): String {
        if (!value.isFinite() || value.isNaN()) return "0"
        val bd = java.math.BigDecimal.valueOf(value).stripTrailingZeros()
        val plain = if (bd.compareTo(java.math.BigDecimal.ZERO) == 0) "0" else bd.toPlainString()
        return plain.replace('.', ',')
    }

    /**
     * Định dạng số tiền lưu dạng minor units thành chuỗi điền sẵn vào ô nhập liệu kiểu Pháp.
     */
    fun formatEditableMinorAmount(minorUnits: Long, currency: String): String {
        if (minorUnits == 0L) return "0"
        return if (SupportedCurrencies.isZeroDecimalCurrency(currency)) {
            minorUnits.toString()
        } else {
            java.math.BigDecimal.valueOf(minorUnits, 2)
                .stripTrailingZeros()
                .toPlainString()
                .replace('.', ',')
        }
    }

    /**
     * Định dạng số thập phân cố định chữ số sau dấu phẩy theo chuẩn Pháp (VD: 100,0; 33,3; 12,5).
     */
    fun formatFixedDecimal(value: Double, fractionDigits: Int = 1): String {
        val safe = if (!value.isFinite() || value.isNaN()) 0.0 else value
        return String.format(Locale.FRANCE, "%.${fractionDigits}f", safe)
    }

    private fun groupFrenchInteger(rawInt: String): String {
        val negative = rawInt.startsWith("-")
        val digits = if (negative) rawInt.substring(1) else rawInt
        if (digits.length <= 3) return rawInt
        val sb = StringBuilder()
        val firstLen = digits.length % 3
        if (firstLen > 0) {
            sb.append(digits.substring(0, firstLen))
            if (digits.length > firstLen) sb.append(' ')
        }
        var i = firstLen
        while (i < digits.length) {
            sb.append(digits.substring(i, i + 3))
            if (i + 3 < digits.length) sb.append(' ')
            i += 3
        }
        return if (negative) "-$sb" else sb.toString()
    }
}

@Composable
fun CategoryIcon(category: String, modifier: Modifier = Modifier, size: Int = 20) {
    val (icon, bgColor, tintColor) = when (category) {
        "FOOD" -> Triple(Icons.Filled.Restaurant, Color(0xFFFEF3C7), Color(0xFFD97706))
        "TRANSPORT" -> Triple(Icons.Filled.DirectionsCar, Color(0xFFDBEAFE), Color(0xFF2563EB))
        "HOTEL" -> Triple(Icons.Filled.Hotel, Color(0xFFF3E8FF), Color(0xFF7E22CE))
        "SIGHTSEEING" -> Triple(Icons.Filled.ConfirmationNumber, Color(0xFFDCFCE7), Color(0xFF16A34A))
        "ENTERTAINMENT" -> Triple(Icons.Filled.Celebration, Color(0xFFFFE4E6), Color(0xFFE11D48))
        "SHOPPING" -> Triple(Icons.Filled.ShoppingBag, Color(0xFFEDE9FE), Color(0xFF6D28D9))
        else -> Triple(Icons.Filled.ReceiptLong, Color(0xFFF1F5F9), Color(0xFF475569))
    }

    Box(
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = category,
            tint = tintColor,
            modifier = Modifier.size(size.dp)
        )
    }
}

@Composable
fun RoleBadge(role: String, modifier: Modifier = Modifier) {
    val lang = LocalAppLanguage.current
    val (text, bg, textColor) = when (role) {
        "ADMIN" -> Triple(AppStrings.badgeRoleAdmin(lang), Color(0xFFFEE2E2), Color(0xFF991B1B))
        "TREASURER" -> Triple(AppStrings.badgeRoleTreasurer(lang), Color(0xFFCCFBF1), Color(0xFF115E59))
        "MEMBER" -> Triple(AppStrings.badgeRoleMember(lang), Color(0xFFE0E7FF), Color(0xFF3730A3))
        else -> Triple(AppStrings.badgeRoleViewer(lang), Color(0xFFF1F5F9), Color(0xFF475569))
    }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg,
        modifier = modifier
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun BalanceChip(balance: Long, status: BalanceStatus, modifier: Modifier = Modifier, currency: String = "VND") {
    val lang = LocalAppLanguage.current
    val (text, bg, fg) = when (status) {
        BalanceStatus.RECEIVE -> Triple(
            "+${NumberFormatUtils.formatCurrency(balance, currency)} " + AppStrings.balanceStatusReceive(lang),
            Color(0xFFDCFCE7),
            Color(0xFF15803D)
        )
        BalanceStatus.PAY -> Triple(
            "${NumberFormatUtils.formatCurrency(balance, currency)} " + AppStrings.balanceStatusPay(lang),
            Color(0xFFFEE2E2),
            Color(0xFFB91C1C)
        )
        BalanceStatus.BALANCED -> Triple(
            "${NumberFormatUtils.formatCurrency(0L, currency)} " + AppStrings.balanceStatusBalanced(lang),
            Color(0xFFF1F5F9),
            Color(0xFF475569)
        )
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        modifier = modifier
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun AutoFitSingleLineText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    maxFontSize: TextUnit = 14.sp,
    minFontSize: TextUnit = 8.sp,
    fontWeight: FontWeight? = null,
    style: TextStyle = LocalTextStyle.current,
    textAlign: TextAlign? = null,
    stepSp: Float = 0.5f,
    onTextLayout: (TextLayoutResult) -> Unit = {}
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val resolvedStyle = LocalTextStyle.current.merge(style).let { merged ->
        merged.copy(
            color = if (color != Color.Unspecified) color else merged.color,
            fontWeight = fontWeight ?: merged.fontWeight
        )
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = when (textAlign) {
            TextAlign.Center -> Alignment.Center
            TextAlign.End -> Alignment.CenterEnd
            else -> Alignment.CenterStart
        }
    ) {
        val availableWidthPx = constraints.maxWidth
        val fittedFontSize = remember(
            text,
            availableWidthPx,
            resolvedStyle,
            maxFontSize,
            minFontSize,
            density,
            textMeasurer
        ) {
            if (availableWidthPx == Constraints.Infinity || availableWidthPx <= 0) {
                maxFontSize
            } else {
                var candidate = maxFontSize.value
                val minVal = minFontSize.value
                var chosen = minVal
                while (candidate >= minVal) {
                    val measured = textMeasurer.measure(
                        text = AnnotatedString(text),
                        style = resolvedStyle.copy(fontSize = candidate.sp),
                        softWrap = false,
                        maxLines = 1,
                        constraints = Constraints(maxWidth = Int.MAX_VALUE)
                    )
                    if (measured.size.width <= availableWidthPx) {
                        chosen = candidate
                        break
                    }
                    candidate -= stepSp
                }
                chosen.sp
            }
        }

        Text(
            text = text,
            color = color,
            fontSize = fittedFontSize,
            fontWeight = fontWeight,
            style = style,
            textAlign = textAlign,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = onTextLayout
        )
    }
}

// --- AppStrings Localized Extensions for UiComponents ---

fun AppStrings.badgeRoleAdmin(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Trưởng đoàn" else "Admin"

fun AppStrings.badgeRoleTreasurer(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Thủ quỹ" else "Treasurer"

fun AppStrings.badgeRoleMember(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Thành viên" else "Member"

fun AppStrings.badgeRoleViewer(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Người xem" else "Viewer"

fun AppStrings.balanceStatusReceive(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "(Nhận lại)" else "(To receive)"

fun AppStrings.balanceStatusPay(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "(Cần nộp)" else "(To pay)"

fun AppStrings.balanceStatusBalanced(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "(Cân bằng)" else "(Balanced)"


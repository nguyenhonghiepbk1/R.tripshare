package com.hiepnguyen.tripfinance.domain.export

import android.content.Context
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import com.hiepnguyen.tripfinance.data.entity.ExpenseEntity
import com.hiepnguyen.tripfinance.data.entity.ExpenseSplitEntity
import com.hiepnguyen.tripfinance.data.entity.FundContributionEntity
import com.hiepnguyen.tripfinance.data.entity.TripEntity
import com.hiepnguyen.tripfinance.data.entity.TripMemberEntity
import com.hiepnguyen.tripfinance.domain.model.BalanceStatus
import com.hiepnguyen.tripfinance.domain.model.FinancialSummary
import com.hiepnguyen.tripfinance.domain.model.MemberFinancialStatus
import com.hiepnguyen.tripfinance.domain.model.SettlementTransfer
import com.hiepnguyen.tripfinance.ui.locale.AppLanguage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PdfReportExporterTest {

    @Test
    fun `buildExpenseAmountSegments includes original currency and rate when expense currency differs from base`() {
        val usdExpense = ExpenseEntity(
            id = "e_usd",
            tripId = "trip_1",
            title = "Khách sạn Singapore",
            category = "HOTEL",
            payerType = "MEMBER",
            payerMemberId = "m1",
            totalAmount = 125.50,
            currency = "USD",
            exchangeRate = 25450.0,
            convertedTotalAmount = 3193975L,
            splitType = "EQUAL",
            createdMemberId = "m1"
        )

        val segmentsVi = PdfTableRenderer.buildExpenseAmountSegments(usdExpense, "VND", AppLanguage.VI)
        assertEquals(3, segmentsVi.size)
        assertEquals("3 193 975 đ", segmentsVi[0].text)
        assertEquals("Gốc: $125,5 (USD)", segmentsVi[1].text)
        assertEquals("TG: 25 450", segmentsVi[2].text)

        val segmentsEn = PdfTableRenderer.buildExpenseAmountSegments(usdExpense, "VND", AppLanguage.EN)
        assertEquals(3, segmentsEn.size)
        assertEquals("3 193 975 đ", segmentsEn[0].text)
        assertEquals("Orig: $125,5 (USD)", segmentsEn[1].text)
        assertEquals("Rate: 25 450", segmentsEn[2].text)

        val idrExpense = usdExpense.copy(
            id = "e_idr",
            totalAmount = 150000.0,
            currency = "IDR",
            exchangeRate = 1.6,
            convertedTotalAmount = 240000L
        )
        val idrSegments = PdfTableRenderer.buildExpenseAmountSegments(idrExpense, "VND", AppLanguage.VI)
        assertEquals(3, idrSegments.size)
        assertEquals("240 000 đ", idrSegments[0].text)
        assertEquals("Gốc: Rp 150 000 (IDR)", idrSegments[1].text)
        assertEquals("TG: 1,6", idrSegments[2].text)
    }

    @Test
    fun `buildExpenseAmountSegments omits redundant original line when currency matches trip base`() {
        val vndExpense = ExpenseEntity(
            id = "e_vnd",
            tripId = "trip_1",
            title = "Ăn trưa",
            category = "FOOD",
            payerType = "MEMBER",
            payerMemberId = "m1",
            totalAmount = 500000.0,
            currency = "VND",
            exchangeRate = 1.0,
            convertedTotalAmount = 500000L,
            splitType = "EQUAL",
            createdMemberId = "m1"
        )

        val segments = PdfTableRenderer.buildExpenseAmountSegments(vndExpense, "VND", AppLanguage.VI)
        assertEquals(1, segments.size)
        assertEquals("500 000 đ", segments[0].text)
    }

    @Test
    fun `wrapText wraps multi-word lines, preserves newlines, and breaks long unspaced tokens`() {
        val paint = Paint().apply { textSize = 8f }
        val maxWidth = 60f

        val wrappedSentence = PdfTextWrapper.wrapText(
            "Nguyễn Hoàng Minh Quân nộp quỹ đợt một cho chuyến đi công tác dài ngày",
            paint,
            maxWidth
        )
        assertTrue("Long sentence must wrap into multiple lines", wrappedSentence.size > 1)
        wrappedSentence.forEach { line ->
            assertTrue("Line '$line' exceeded maxWidth=$maxWidth", paint.measureText(line) <= maxWidth + 0.5f)
        }

        val withNewlines = PdfTextWrapper.wrapText("Dòng một\nDòng hai", paint, 200f)
        assertEquals(listOf("Dòng một", "Dòng hai"), withNewlines)

        val longUnspacedToken = "ABCDEFGHIJKLMNOPQRSTUVXYZ0123456789"
        val brokenToken = PdfTextWrapper.wrapText(longUnspacedToken, paint, maxWidth)
        assertTrue("Long unspaced token must break across multiple lines", brokenToken.size > 1)
        assertEquals(longUnspacedToken, brokenToken.joinToString(""))
        brokenToken.forEach { chunk ->
            assertTrue("Chunk '$chunk' exceeded maxWidth=$maxWidth", paint.measureText(chunk) <= maxWidth + 0.5f)
        }
    }

    @Test
    fun `prepareRow expands row height dynamically when long text wraps inside narrow columns`() {
        val paint = Paint().apply { textSize = 8f }
        val fundColumns = listOf(
            PdfTableColumn("STT", 32f, Paint.Align.CENTER),
            PdfTableColumn("Thời gian", 72f, Paint.Align.CENTER),
            PdfTableColumn("Thành viên nộp quỹ", 145f, Paint.Align.LEFT),
            PdfTableColumn("Số tiền nộp (VND)", 114f, Paint.Align.RIGHT),
            PdfTableColumn("Ghi chú / Đợt nộp", 160f, Paint.Align.LEFT)
        )
        assertEquals(523f, fundColumns.sumOf { it.width.toDouble() }.toFloat(), 0.01f)

        val (shortH, _) = PdfTableRenderer.prepareRow(
            fundColumns,
            listOf(
                listOf(PdfCellSegment("1")),
                listOf(PdfCellSegment("02/12/2026")),
                listOf(PdfCellSegment("An")),
                listOf(PdfCellSegment("500 000 đ")),
                listOf(PdfCellSegment("Đợt 1"))
            ),
            paint
        )
        val (longH, longWrapped) = PdfTableRenderer.prepareRow(
            fundColumns,
            listOf(
                listOf(PdfCellSegment("12")),
                listOf(PdfCellSegment("02/12/2026")),
                listOf(PdfCellSegment("Nguyễn Trần Hoàng Gia Bảo Minh Quân Đại Diện Phòng Kỹ Thuật")),
                listOf(PdfCellSegment("12 500 000 đ")),
                listOf(PdfCellSegment("Nộp quỹ đợt bổ sung lần hai cho toàn bộ chi phí di chuyển và ăn uống tại Bali Indonesia"))
            ),
            paint
        )
        assertTrue("Row with long wrapped text ($longH) must be taller than single-line row ($shortH)", longH > shortH)
        assertTrue("Long member name must wrap to multiple lines", longWrapped[2].size > 1)
        assertTrue("Long fund note must wrap to multiple lines", longWrapped[4].size > 1)
    }

    private data class DrawnText(
        val page: Int,
        val text: String,
        val left: Float,
        val right: Float,
        val y: Float,
        val align: Paint.Align
    )

    private class RecordingCanvas(
        private val page: Int,
        bitmap: android.graphics.Bitmap,
        private val out: MutableList<DrawnText>
    ) : android.graphics.Canvas(bitmap) {
        override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
            super.drawText(text, x, y, paint)
            val width = paint.measureText(text)
            val (left, right) = when (paint.textAlign) {
                Paint.Align.CENTER -> (x - width / 2f) to (x + width / 2f)
                Paint.Align.RIGHT -> (x - width) to x
                else -> x to (x + width)
            }
            out.add(DrawnText(page, text, left, right, y, paint.textAlign))
        }
    }

    @Test
    fun `renderReportPages renders multi-page report with original currencies, zero overflow, and non-overlapping fund STT and Date`() {
        val trip = TripEntity(
            id = "trip_pdf",
            title = "Chuyến công tác & khảo sát thị trường Đông Nam Á (Indonesia - Singapore - Thái Lan)",
            description = "Kiểm tra bố cục bảng PDF nhiều trang",
            joinCode = "SEA2026",
            startDate = 1700000000000L,
            endDate = 1700500000000L,
            baseCurrency = "VND"
        )
        val members = (1..8).map { i ->
            TripMemberEntity(
                id = "m$i",
                tripId = trip.id,
                userId = "u$i",
                name = "Nguyễn Thành Viên Thứ $i Tên Khá Dài",
                role = if (i == 1) "ADMIN" else "MEMBER"
            )
        }
        val expenses = (1..15).map { i ->
            val isUsd = i % 3 == 0
            val isIdr = i % 3 == 1
            ExpenseEntity(
                id = "exp_$i",
                tripId = trip.id,
                title = "Khoản chi số $i có tiêu đề rất dài để kiểm tra tự động xuống dòng trong khung bảng PDF",
                category = "FOOD",
                payerType = if (i % 4 == 0) "FUND" else "MEMBER",
                payerMemberId = if (i % 4 == 0) null else members[i % members.size].id,
                totalAmount = when {
                    isUsd -> 45.50
                    isIdr -> 150000.0
                    else -> 650000.0
                },
                currency = when {
                    isUsd -> "USD"
                    isIdr -> "IDR"
                    else -> "VND"
                },
                exchangeRate = when {
                    isUsd -> 25450.0
                    isIdr -> 1.6
                    else -> 1.0
                },
                convertedTotalAmount = when {
                    isUsd -> 1157975L
                    isIdr -> 240000L
                    else -> 650000L
                },
                splitType = "EQUAL",
                note = "Ghi chú chi tiết rất dài cho khoản chi số $i bao gồm hóa đơn ngoại tệ và phân bổ cho toàn đoàn",
                timestamp = 1700000000000L + i * 3_600_000L,
                createdMemberId = members.first().id
            )
        }
        val splits = expenses.flatMap { exp ->
            val share = exp.convertedTotalAmount / members.size
            members.map { m ->
                ExpenseSplitEntity(
                    id = "sp_${exp.id}_${m.id}",
                    expenseId = exp.id,
                    tripId = trip.id,
                    memberId = m.id,
                    amount = share
                )
            }
        }
        val funds = (1..18).map { i ->
            FundContributionEntity(
                id = "fund_$i",
                tripId = trip.id,
                memberId = members[i % members.size].id,
                amount = 1_000_000L,
                currency = "VND",
                exchangeRate = 1.0,
                convertedAmount = 1_000_000L,
                note = "Nộp quỹ đợt $i — ghi chú dài để kiểm tra tự động xuống dòng cột ghi chú bảng đóng quỹ",
                timestamp = 1700000000000L + i * 1_800_000L,
                recordedByMemberId = members.first().id
            )
        }
        val statuses = members.mapIndexed { idx, m ->
            MemberFinancialStatus(
                member = m,
                totalPaid = 2_000_000L,
                outOfPocketPaid = 1_000_000L,
                fundContributed = 1_000_000L,
                totalOwed = 1_500_000L,
                balance = if (idx % 2 == 0) 500_000L else -500_000L,
                status = if (idx % 2 == 0) BalanceStatus.RECEIVE else BalanceStatus.PAY
            )
        }
        val transfers = listOf(
            SettlementTransfer(
                id = "tr_1",
                fromMember = members[1],
                toMember = members[0],
                amount = 500_000L,
                transferNote = "Chuyển khoản bù trừ công nợ quyết toán chuyến công tác dài ngày giữa các thành viên"
            )
        )
        val summary = FinancialSummary(
            totalExpenses = expenses.sumOf { it.convertedTotalAmount },
            personalPaidExpenses = expenses.filter { it.payerType != "FUND" }.sumOf { it.convertedTotalAmount },
            fundPaidExpenses = expenses.filter { it.payerType == "FUND" }.sumOf { it.convertedTotalAmount },
            totalFundCollected = funds.sumOf { it.convertedAmount },
            remainingFund = funds.sumOf { it.convertedAmount } - expenses.filter { it.payerType == "FUND" }.sumOf { it.convertedTotalAmount },
            isBalanced = true,
            balanceDiscrepancy = 0L
        )

        val drawnTexts = mutableListOf<DrawnText>()
        val bitmaps = mutableListOf<android.graphics.Bitmap>()
        val pageCount = PdfReportExporter.renderReportPages(
            trip = trip,
            members = members,
            summary = summary,
            statuses = statuses,
            settlementTransfers = transfers,
            expenses = expenses,
            funds = funds,
            splits = splits,
            creatorName = members.first().name,
            language = AppLanguage.VI,
            onStartPage = { width, height, pageNum ->
                val bmp = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
                bitmaps.add(bmp)
                RecordingCanvas(pageNum, bmp, drawnTexts)
            },
            onFinishPage = {}
        )
        bitmaps.forEach { it.recycle() }

        // 1. Report spans multiple pages (forcing footer & page-break header repeats)
        assertTrue("Expected multi-page PDF report, got $pageCount page(s)", pageCount >= 2)

        // 2. Every single drawn text item must remain strictly inside page margins [36 .. 559]
        val margin = 36f
        val maxRight = 595f - margin
        drawnTexts.forEach { item ->
            assertTrue(
                "Text '${item.text}' on page ${item.page} overflowed left margin (left=${item.left})",
                item.left >= margin - 1.5f
            )
            assertTrue(
                "Text '${item.text}' on page ${item.page} overflowed right margin (right=${item.right} > $maxRight)",
                item.right <= maxRight + 1.5f
            )
        }

        // 3. Expenses table must draw original currency amounts alongside converted amounts
        assertTrue("Expected converted USD amount 1 157 975 đ", drawnTexts.any { it.text == "1 157 975 đ" })
        assertTrue("Expected original USD amount Gốc: \$45,5 (USD)", drawnTexts.any { it.text == "Gốc: \$45,5 (USD)" })
        assertTrue("Expected USD rate TG: 25 450", drawnTexts.any { it.text == "TG: 25 450" })
        assertTrue("Expected original IDR amount Gốc: Rp 150 000 (IDR)", drawnTexts.any { it.text == "Gốc: Rp 150 000 (IDR)" })
        assertTrue("Expected IDR rate TG: 1,6", drawnTexts.any { it.text == "TG: 1,6" })

        // 4. Fund contributions table: STT and Thời gian headers and row cells must NEVER overlap (even after page breaks)
        val fundSectionMarker = drawnTexts.first { it.text.startsWith("V. BẢN KÊ ĐÓNG GÓP QUỸ ĐOÀN") }
        val fundTexts = drawnTexts.filter {
            it.page > fundSectionMarker.page || (it.page == fundSectionMarker.page && it.y > fundSectionMarker.y)
        }
        val fundSttHeaders = fundTexts.filter { it.text == "STT" }
        val fundDateHeaders = fundTexts.filter { it.text == "Thời gian" }
        assertTrue("Fund table must draw STT header", fundSttHeaders.isNotEmpty())
        assertTrue("Fund table must draw Thời gian header", fundDateHeaders.isNotEmpty())
        fundSttHeaders.forEach { sttHeader ->
            val matchingDate = fundDateHeaders.firstOrNull { it.page == sttHeader.page && kotlin.math.abs(it.y - sttHeader.y) < 12f }
            assertNotNull("Matching Thời gian header missing on page ${sttHeader.page}", matchingDate)
            assertTrue(
                "Fund header STT right (${sttHeader.right}) overlapped Thời gian left (${matchingDate!!.left})",
                sttHeader.right + 4f < matchingDate.left
            )
        }

        // Verify fund row index '18' and its date on the same row do not overlap
        val row18Stt = fundTexts.firstOrNull { it.text == "18" }
        assertNotNull("Fund row 18 STT must be drawn", row18Stt)
        val row18Date = fundTexts.firstOrNull {
            it.page == row18Stt!!.page &&
                kotlin.math.abs(it.y - row18Stt.y) < 2f &&
                it.text.matches(Regex("\\d{2}/\\d{2}/\\d{4}"))
        }
        assertNotNull("Fund row 18 date must be drawn on same line", row18Date)
        assertTrue(
            "Fund row 18 STT right (${row18Stt!!.right}) overlapped Date left (${row18Date!!.left})",
            row18Stt.right + 4f < row18Date.left
        )
    }
}

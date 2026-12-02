package com.hiepnguyen.tripfinance.domain.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.hiepnguyen.tripfinance.data.entity.ExpenseEntity
import com.hiepnguyen.tripfinance.data.entity.ExpenseSplitEntity
import com.hiepnguyen.tripfinance.data.entity.FundContributionEntity
import com.hiepnguyen.tripfinance.data.entity.TripEntity
import com.hiepnguyen.tripfinance.data.entity.TripMemberEntity
import com.hiepnguyen.tripfinance.domain.model.FinancialSummary
import com.hiepnguyen.tripfinance.domain.model.MemberFinancialStatus
import com.hiepnguyen.tripfinance.domain.model.SettlementTransfer
import com.hiepnguyen.tripfinance.domain.model.sumOfSafe
import com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils
import com.hiepnguyen.tripfinance.ui.locale.AppLanguage
import com.hiepnguyen.tripfinance.ui.locale.AppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReportExporter {

    private val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("vi", "VN"))
    private val dateOnlyFormat = SimpleDateFormat("dd/MM/yyyy", Locale("vi", "VN"))

    /**
     * Chuẩn hóa tên chuyến đi để đặt tên file xuất (PDF/XLSX):
     * - Giữ chữ cái tiếng Việt bằng cách chuẩn hóa NFD, bỏ dấu (kể cả đ/Đ)
     * - Thay ký tự không hợp lệ bằng "_"
     * - Giới hạn tối đa 40 ký tự
     */
    fun sanitizeTitleForFileName(rawTitle: String?): String {
        val base = rawTitle?.trim()?.ifEmpty { "Trip" } ?: "Trip"
        val nfd = Normalizer.normalize(base, Normalizer.Form.NFD)
        val withoutMarks = nfd.replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
            .replace('đ', 'd')
            .replace('Đ', 'D')
        val sanitized = withoutMarks.replace("[^a-zA-Z0-9]".toRegex(), "_").ifEmpty { "Trip" }
        return if (sanitized.length > 40) sanitized.take(40) else sanitized
    }

    /**
     * Dọn dẹp các tệp báo cáo (PDF, XLSX) cũ hơn 24 giờ trong thư mục cache/reports khi ứng dụng khởi động
     */
    fun cleanOldReports(context: Context) {
        try {
            val reportsDir = File(context.cacheDir, "reports")
            if (reportsDir.exists() && reportsDir.isDirectory) {
                val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
                reportsDir.listFiles()?.forEach { file ->
                    if (file.isFile && (file.name.endsWith(".pdf", ignoreCase = true) || file.name.endsWith(".xlsx", ignoreCase = true)) && file.lastModified() < cutoff) {
                        file.delete()
                    }
                }
            }
        } catch (e: Throwable) {
            android.util.Log.w("PdfReportExporter", "Không thể dọn dẹp file báo cáo cũ: ${e.message}")
        }
    }

    // Text wrapping & table rendering delegated to PdfTableLayout.kt

    suspend fun exportAndSharePdf(
        context: Context,
        trip: TripEntity?,
        members: List<TripMemberEntity>,
        summary: FinancialSummary,
        statuses: List<MemberFinancialStatus>,
        settlementTransfers: List<SettlementTransfer>,
        expenses: List<ExpenseEntity>,
        funds: List<FundContributionEntity>,
        splits: List<ExpenseSplitEntity> = emptyList(),
        creatorName: String,
        language: AppLanguage = AppLanguage.VI
    ): File? = withContext(Dispatchers.IO) {
        var pdfDocument: PdfDocument? = null
        try {
            pdfDocument = PdfDocument()
            var activePage: PdfDocument.Page? = null
            renderReportPages(
                trip = trip,
                members = members,
                summary = summary,
                statuses = statuses,
                settlementTransfers = settlementTransfers,
                expenses = expenses,
                funds = funds,
                splits = splits,
                creatorName = creatorName,
                language = language,
                onStartPage = { width, height, pageNum ->
                    val info = PdfDocument.PageInfo.Builder(width, height, pageNum).create()
                    val started = pdfDocument.startPage(info)
                    activePage = started
                    started.canvas
                },
                onFinishPage = {
                    activePage?.let { pdfDocument.finishPage(it) }
                    activePage = null
                }
            )

            // Write PDF to cache directory
            val tripTitle = trip?.title ?: AppStrings.pdfDefaultTripName(language)
            val reportsDir = File(context.cacheDir, "reports").apply { if (!exists()) mkdirs() }
            val sanitizeTripTitle = sanitizeTitleForFileName(trip?.title)
            val prefix = if (language == AppLanguage.VI) "BaoCaoQuyetToan" else "SettlementReport"
            val pdfFile = File(reportsDir, "${prefix}_${sanitizeTripTitle}_${System.currentTimeMillis()}.pdf")

            FileOutputStream(pdfFile).use { fos ->
                pdfDocument.writeTo(fos)
                fos.flush()
            }

            sharePdfFile(context, pdfFile, tripTitle, language)
            pdfFile
        } catch (e: Exception) {
            android.util.Log.e("PdfReportExporter", "Lỗi xuất file PDF: ${e.javaClass.simpleName}", e)
            try {
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    Toast.makeText(context, AppStrings.pdfExportErrorToast(language), Toast.LENGTH_LONG).show()
                }
            } catch (_: Throwable) {}
            null
        } finally {
            try {
                pdfDocument?.close()
            } catch (_: Throwable) {}
        }
    }

    internal fun renderReportPages(
        trip: TripEntity?,
        members: List<TripMemberEntity>,
        summary: FinancialSummary,
        statuses: List<MemberFinancialStatus>,
        settlementTransfers: List<SettlementTransfer>,
        expenses: List<ExpenseEntity>,
        funds: List<FundContributionEntity>,
        splits: List<ExpenseSplitEntity> = emptyList(),
        creatorName: String,
        language: AppLanguage = AppLanguage.VI,
        onStartPage: (pageWidth: Int, pageHeight: Int, pageNumber: Int) -> android.graphics.Canvas,
        onFinishPage: () -> Unit
    ): Int {
            val pageWidth = 595 // Standard A4 width in PostScript points (72 dpi)
            val pageHeight = 842 // Standard A4 height in PostScript points

            val localDateFormat = if (language == AppLanguage.VI) SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("vi", "VN")) else SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            val localDateOnlyFormat = if (language == AppLanguage.VI) SimpleDateFormat("dd/MM/yyyy", Locale("vi", "VN")) else SimpleDateFormat("yyyy-MM-dd", Locale.US)

            var pageNumber = 1
            var canvas = onStartPage(pageWidth, pageHeight, pageNumber)

            val paint = Paint().apply {
                isAntiAlias = true
            }
            val measurePaint = Paint().apply {
                isAntiAlias = true
            }
            val footerPaint = Paint().apply {
                isAntiAlias = true
                color = Color.parseColor("#94A3B8")
                textSize = 8f
                typeface = Typeface.DEFAULT
            }

            var currentY = 40f
            val margin = 36f
            val contentWidth = pageWidth - (margin * 2) // 523f

            fun drawFooter() {
                footerPaint.style = Paint.Style.FILL
                footerPaint.textAlign = Paint.Align.LEFT
                canvas.drawText(AppStrings.pdfFooterSuggestion(language), margin, pageHeight - 20f, footerPaint)
                footerPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(AppStrings.pdfPageNumber(pageNumber, language), pageWidth - margin, pageHeight - 20f, footerPaint)
            }

            fun checkPageBreak(requiredHeight: Float, onNewPage: (() -> Unit)? = null) {
                if (currentY + requiredHeight > pageHeight - 40f) {
                    drawFooter()
                    onFinishPage()
                    pageNumber++
                    canvas = onStartPage(pageWidth, pageHeight, pageNumber)
                    currentY = 40f
                    onNewPage?.invoke()
                }
            }

            fun drawSectionTitle(title: String, minFollowingHeight: Float) {
                checkPageBreak(18f + minFollowingHeight)
                paint.style = Paint.Style.FILL
                paint.textAlign = Paint.Align.LEFT
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                paint.color = Color.parseColor("#0F172A")
                paint.textSize = 10.5f
                val titleLines = PdfTextWrapper.wrapText(title, paint, contentWidth)
                for (line in titleLines) {
                    canvas.drawText(line, margin, currentY + 10f, paint)
                    currentY += 13f
                }
                currentY += 4f
            }

            // =========================================================================
            // Header Banner (Primary Dark Indigo background, auto-wrapped)
            // =========================================================================
            val tripTitle = trip?.title ?: AppStrings.pdfDefaultTripName(language)
            val tripCurrency = trip?.baseCurrency ?: "VND"
            val dateStr = localDateFormat.format(Date())
            val bannerInnerWidth = contentWidth - 28f

            val bannerTitleLines = PdfTextWrapper.wrapSegments(
                listOf(PdfCellSegment(AppStrings.pdfBannerTitle(language), textSize = 14f, color = Color.WHITE, bold = true, lineHeight = 18f)),
                bannerInnerWidth,
                measurePaint
            )
            val bannerTripLines = PdfTextWrapper.wrapSegments(
                listOf(PdfCellSegment(tripTitle.uppercase(), textSize = 10.5f, color = Color.parseColor("#E0E7FF"), bold = true, lineHeight = 14f)),
                bannerInnerWidth,
                measurePaint
            )
            val bannerMetaLines = PdfTextWrapper.wrapSegments(
                listOf(PdfCellSegment(AppStrings.pdfMetaInfo(dateStr, creatorName, members.size, language), textSize = 8.5f, color = Color.parseColor("#C7D2FE"), bold = false, lineHeight = 11.5f)),
                bannerInnerWidth,
                measurePaint
            )
            val headerHeight = 14f +
                PdfTextWrapper.measureWrappedHeight(bannerTitleLines) + 4f +
                PdfTextWrapper.measureWrappedHeight(bannerTripLines) + 4f +
                PdfTextWrapper.measureWrappedHeight(bannerMetaLines) + 10f

            paint.color = Color.parseColor("#1E1B4B")
            paint.style = Paint.Style.FILL
            canvas.drawRoundRect(margin, currentY, margin + contentWidth, currentY + headerHeight, 8f, 8f, paint)

            var bannerY = currentY + 12f
            PdfTextWrapper.drawWrappedCell(canvas, bannerTitleLines, margin, contentWidth, bannerY, Paint.Align.CENTER, 14f, paint)
            bannerY += PdfTextWrapper.measureWrappedHeight(bannerTitleLines) + 4f
            PdfTextWrapper.drawWrappedCell(canvas, bannerTripLines, margin, contentWidth, bannerY, Paint.Align.CENTER, 14f, paint)
            bannerY += PdfTextWrapper.measureWrappedHeight(bannerTripLines) + 4f
            PdfTextWrapper.drawWrappedCell(canvas, bannerMetaLines, margin, contentWidth, bannerY, Paint.Align.CENTER, 14f, paint)

            currentY += headerHeight + 14f

            // =========================================================================
            // Section 1: Financial Overview Summary Box (auto-wrapped 2 columns)
            // =========================================================================
            val overviewColWidth = (contentWidth - 36f) / 2f
            val balanceText = if (summary.isBalanced) {
                AppStrings.pdfAuditBalanced(language, tripCurrency)
            } else {
                AppStrings.pdfAuditDiscrepancy(language) + NumberFormatUtils.formatCurrency(summary.balanceDiscrepancy, tripCurrency)
            }
            val leftOverviewLines = PdfTextWrapper.wrapSegments(
                listOf(
                    PdfCellSegment(AppStrings.pdfMetricTotalExpenses(language) + NumberFormatUtils.formatCurrency(summary.totalExpenses, tripCurrency), textSize = 8.8f, color = Color.parseColor("#334155"), lineHeight = 13f),
                    PdfCellSegment(AppStrings.pdfMetricPersonalPaid(language) + NumberFormatUtils.formatCurrency(summary.personalPaidExpenses, tripCurrency), textSize = 8.8f, color = Color.parseColor("#334155"), lineHeight = 13f),
                    PdfCellSegment(AppStrings.pdfMetricFundPaid(language) + NumberFormatUtils.formatCurrency(summary.fundPaidExpenses, tripCurrency), textSize = 8.8f, color = Color.parseColor("#334155"), lineHeight = 13f)
                ),
                overviewColWidth,
                measurePaint
            )
            val rightOverviewLines = PdfTextWrapper.wrapSegments(
                listOf(
                    PdfCellSegment(AppStrings.pdfMetricTotalFund(language) + NumberFormatUtils.formatCurrency(summary.totalFundCollected, tripCurrency), textSize = 8.8f, color = Color.parseColor("#334155"), lineHeight = 13f),
                    PdfCellSegment(AppStrings.pdfMetricRemainingFund(language) + NumberFormatUtils.formatCurrency(summary.remainingFund, tripCurrency), textSize = 8.8f, color = Color.parseColor("#334155"), lineHeight = 13f),
                    PdfCellSegment(AppStrings.pdfMetricAudit(language) + balanceText, textSize = 8.8f, color = Color.parseColor("#334155"), lineHeight = 13f)
                ),
                overviewColWidth,
                measurePaint
            )
            val overviewBodyH = maxOf(
                PdfTextWrapper.measureWrappedHeight(leftOverviewLines),
                PdfTextWrapper.measureWrappedHeight(rightOverviewLines)
            )
            val overviewBoxH = 26f + overviewBodyH + 10f

            checkPageBreak(overviewBoxH + 8f)
            paint.color = Color.parseColor("#F8FAFC")
            paint.style = Paint.Style.FILL
            canvas.drawRoundRect(margin, currentY, margin + contentWidth, currentY + overviewBoxH, 6f, 6f, paint)
            paint.color = Color.parseColor("#E2E8F0")
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1f
            canvas.drawRoundRect(margin, currentY, margin + contentWidth, currentY + overviewBoxH, 6f, 6f, paint)

            paint.style = Paint.Style.FILL
            paint.textAlign = Paint.Align.LEFT
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.color = Color.parseColor("#0F172A")
            paint.textSize = 10f
            canvas.drawText(AppStrings.pdfSecOverview(language), margin + 12f, currentY + 18f, paint)

            PdfTextWrapper.drawWrappedCell(canvas, leftOverviewLines, margin + 12f, overviewColWidth, currentY + 24f, Paint.Align.LEFT, 0f, paint)
            PdfTextWrapper.drawWrappedCell(canvas, rightOverviewLines, margin + 24f + overviewColWidth, overviewColWidth, currentY + 24f, Paint.Align.LEFT, 0f, paint)

            currentY += overviewBoxH + 14f

            // =========================================================================
            // Section 2: Member Balance & Settlement Table (Total width = 523f)
            // =========================================================================
            val memberColumns = listOf(
                PdfTableColumn(AppStrings.pdfColNo(language), 28f, Paint.Align.CENTER),
                PdfTableColumn(AppStrings.pdfColFullName(language), 125f, Paint.Align.LEFT),
                PdfTableColumn(AppStrings.pdfColPaid(language), 84f, Paint.Align.RIGHT),
                PdfTableColumn(AppStrings.pdfColFund(language), 84f, Paint.Align.RIGHT),
                PdfTableColumn(AppStrings.pdfColOwed(language), 84f, Paint.Align.RIGHT),
                PdfTableColumn(AppStrings.pdfColBalance(language), 118f, Paint.Align.RIGHT)
            )
            val (memberHeaderH, memberHeaderCells) = PdfTableRenderer.prepareHeader(memberColumns, measurePaint)
            fun drawMemberHeader() {
                PdfTableRenderer.drawHeader(
                    canvas, memberColumns, memberHeaderCells, memberHeaderH,
                    margin, currentY, Color.parseColor("#047857"), paint
                )
                currentY += memberHeaderH
            }

            drawSectionTitle(AppStrings.pdfSecMemberBalances(language), memberHeaderH + 24f)
            drawMemberHeader()

            statuses.forEachIndexed { idx, st ->
                val balanceSegments = when {
                    st.balance > 0 -> listOf(
                        PdfCellSegment("+${NumberFormatUtils.formatCurrency(st.balance, tripCurrency)}", textSize = 8f, color = Color.parseColor("#15803D"), bold = true, lineHeight = 10.6f),
                        PdfCellSegment(AppStrings.pdfBadgeToReceive(language), textSize = 7.2f, color = Color.parseColor("#15803D"), bold = false, lineHeight = 9.4f)
                    )
                    st.balance < 0 -> listOf(
                        PdfCellSegment(NumberFormatUtils.formatCurrency(st.balance, tripCurrency), textSize = 8f, color = Color.parseColor("#B91C1C"), bold = true, lineHeight = 10.6f),
                        PdfCellSegment(AppStrings.pdfBadgeToPay(language), textSize = 7.2f, color = Color.parseColor("#B91C1C"), bold = false, lineHeight = 9.4f)
                    )
                    else -> listOf(
                        PdfCellSegment(AppStrings.pdfBadgeBalanced(language, tripCurrency), textSize = 8f, color = Color.parseColor("#64748B"), bold = false, lineHeight = 10.6f)
                    )
                }

                val rowSegments = listOf(
                    listOf(PdfCellSegment("${idx + 1}", textSize = 8f)),
                    listOf(PdfCellSegment(st.member.name, textSize = 8f)),
                    listOf(PdfCellSegment(NumberFormatUtils.formatCurrency(st.outOfPocketPaid, tripCurrency), textSize = 8f)),
                    listOf(PdfCellSegment(NumberFormatUtils.formatCurrency(st.fundContributed, tripCurrency), textSize = 8f)),
                    listOf(PdfCellSegment(NumberFormatUtils.formatCurrency(st.totalOwed, tripCurrency), textSize = 8f)),
                    balanceSegments
                )
                val (rowH, wrappedCells) = PdfTableRenderer.prepareRow(memberColumns, rowSegments, measurePaint)
                checkPageBreak(rowH + 2f, onNewPage = { drawMemberHeader() })
                PdfTableRenderer.drawRow(
                    canvas = canvas,
                    columns = memberColumns,
                    wrappedCells = wrappedCells,
                    rowHeight = rowH,
                    margin = margin,
                    topY = currentY,
                    stripeBgColor = if (idx % 2 == 1) Color.parseColor("#F1F5F9") else null,
                    borderColor = Color.parseColor("#CBD5E1"),
                    drawPaint = paint
                )
                currentY += rowH
            }

            currentY += 14f

            // =========================================================================
            // Section 3: KẾ HOẠCH BÙ TRỪ CÔNG NỢ TỐI ƯU GIỮA CÁC THÀNH VIÊN
            // =========================================================================
            val totalTransferAmount = settlementTransfers.sumOfSafe { it.amount }
            val settleDesc = if (settlementTransfers.isNotEmpty()) {
                AppStrings.pdfSettleDesc(settlementTransfers.size, NumberFormatUtils.formatCurrency(totalTransferAmount, tripCurrency), language)
            } else {
                AppStrings.pdfSettleDescEmpty(language, tripCurrency)
            }
            val settleDescLines = PdfTextWrapper.wrapSegments(
                listOf(PdfCellSegment(settleDesc, textSize = 8f, color = Color.parseColor("#475569"), lineHeight = 11f)),
                contentWidth,
                measurePaint
            )
            val settleDescH = PdfTextWrapper.measureWrappedHeight(settleDescLines)

            val settleColumns = listOf(
                PdfTableColumn(AppStrings.pdfColSender(language), 102f, Paint.Align.LEFT),
                PdfTableColumn(AppStrings.pdfColReceiver(language), 102f, Paint.Align.LEFT),
                PdfTableColumn(AppStrings.pdfColAmount(language, tripCurrency), 92f, Paint.Align.RIGHT),
                PdfTableColumn(AppStrings.pdfColAuditNote(language), 155f, Paint.Align.LEFT),
                PdfTableColumn(AppStrings.pdfColTransferred(language), 72f, Paint.Align.CENTER)
            )
            val (settleHeaderH, settleHeaderCells) = PdfTableRenderer.prepareHeader(settleColumns, measurePaint)
            fun drawSettleHeader() {
                PdfTableRenderer.drawHeader(
                    canvas, settleColumns, settleHeaderCells, settleHeaderH,
                    margin, currentY, Color.parseColor("#4338CA"), paint
                )
                currentY += settleHeaderH
            }

            val minSettleFollowH = settleDescH + 8f + if (settlementTransfers.isEmpty()) 34f else (settleHeaderH + 24f)
            drawSectionTitle(AppStrings.pdfSecSettlementPlan(language), minSettleFollowH)
            PdfTextWrapper.drawWrappedCell(canvas, settleDescLines, margin, contentWidth, currentY, Paint.Align.LEFT, 0f, paint)
            currentY += settleDescH + 6f

            if (settlementTransfers.isEmpty()) {
                val balancedLines = PdfTextWrapper.wrapSegments(
                    listOf(PdfCellSegment(AppStrings.pdfSettleAllBalanced(language, tripCurrency), textSize = 8.5f, color = Color.parseColor("#15803D"), bold = true, lineHeight = 12f)),
                    contentWidth - 24f,
                    measurePaint
                )
                val boxH = (PdfTextWrapper.measureWrappedHeight(balancedLines) + 16f).coerceAtLeast(28f)
                checkPageBreak(boxH + 6f)
                paint.color = Color.parseColor("#F0FDF4")
                paint.style = Paint.Style.FILL
                canvas.drawRoundRect(margin, currentY, margin + contentWidth, currentY + boxH, 6f, 6f, paint)
                paint.color = Color.parseColor("#BBF7D0")
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1f
                canvas.drawRoundRect(margin, currentY, margin + contentWidth, currentY + boxH, 6f, 6f, paint)

                PdfTextWrapper.drawWrappedCell(canvas, balancedLines, margin + 12f, contentWidth - 24f, currentY + 8f, Paint.Align.LEFT, 0f, paint)
                currentY += boxH + 12f
            } else {
                drawSettleHeader()
                val fundName = AppStrings.pdfFundName(language)
                settlementTransfers.forEachIndexed { i, tr ->
                    val fromName = if (tr.fromMember.id == "FUND_ORGANIZATION") fundName else tr.fromMember.name
                    val toName = if (tr.toMember.id == "FUND_ORGANIZATION") fundName else tr.toMember.name
                    val isTransferred = tr.isCompleted && tr.completedAmount != null && tr.completedAmount == tr.amount
                    val statusSeg = if (isTransferred) {
                        PdfCellSegment("✓ ${AppStrings.pdfStatusTransferred(language)}", textSize = 8f, color = Color.parseColor("#15803D"), bold = true)
                    } else {
                        PdfCellSegment("○ ${AppStrings.pdfStatusPending(language)}", textSize = 8f, color = Color.parseColor("#64748B"), bold = false)
                    }

                    val rowSegments = listOf(
                        listOf(PdfCellSegment(fromName, textSize = 8f)),
                        listOf(PdfCellSegment(toName, textSize = 8f)),
                        listOf(PdfCellSegment(NumberFormatUtils.formatCurrency(tr.amount, tripCurrency), textSize = 8f, color = Color.parseColor("#4338CA"), bold = true)),
                        listOf(PdfCellSegment(tr.transferNote, textSize = 7.8f, color = Color.parseColor("#334155"))),
                        listOf(statusSeg)
                    )
                    val (rowH, wrappedCells) = PdfTableRenderer.prepareRow(settleColumns, rowSegments, measurePaint)
                    checkPageBreak(rowH + 2f, onNewPage = { drawSettleHeader() })
                    PdfTableRenderer.drawRow(
                        canvas = canvas,
                        columns = settleColumns,
                        wrappedCells = wrappedCells,
                        rowHeight = rowH,
                        margin = margin,
                        topY = currentY,
                        stripeBgColor = if (i % 2 == 1) Color.parseColor("#EEF2FF") else null,
                        borderColor = Color.parseColor("#C7D2FE"),
                        drawPaint = paint
                    )
                    currentY += rowH
                }
                currentY += 14f
            }

            // =========================================================================
            // Section 4: BẢN KÊ CHI TIẾT CÁC KHOẢN CHI TIÊU (Total width = 523f)
            // =========================================================================
            val expenseColumns = listOf(
                PdfTableColumn(AppStrings.pdfColNo(language), 28f, Paint.Align.CENTER),
                PdfTableColumn(AppStrings.pdfColDate(language), 60f, Paint.Align.CENTER),
                PdfTableColumn(AppStrings.pdfColExpenseTitleNote(language), 167f, Paint.Align.LEFT),
                PdfTableColumn(AppStrings.pdfColPayer(language), 82f, Paint.Align.LEFT),
                PdfTableColumn(AppStrings.pdfColExpenseAmount(language, tripCurrency), 124f, Paint.Align.RIGHT),
                PdfTableColumn(AppStrings.pdfColSplit(language), 62f, Paint.Align.CENTER)
            )
            val (expHeaderH, expHeaderCells) = PdfTableRenderer.prepareHeader(expenseColumns, measurePaint)
            fun drawExpenseHeader() {
                PdfTableRenderer.drawHeader(
                    canvas, expenseColumns, expHeaderCells, expHeaderH,
                    margin, currentY, Color.parseColor("#0284C7"), paint
                )
                currentY += expHeaderH
            }

            drawSectionTitle(AppStrings.pdfSecExpensesLedger(expenses.size, language), expHeaderH + 28f)
            drawExpenseHeader()

            val sublineStartOffset = expenseColumns[0].width + expenseColumns[1].width // 88f
            val sublineMaxWidth = contentWidth - sublineStartOffset - (PdfTableRenderer.CELL_PAD_H * 2f)

            expenses.sortedBy { it.timestamp }.forEachIndexed { idx, exp ->
                val expSplits = splits.filter { it.expenseId == exp.id }
                val defaultMem = AppStrings.pdfDefaultMember(language)
                val participantsFullText: String = if (expSplits.isNotEmpty()) {
                    val formattedMembers = expSplits.joinToString(", ") { sp ->
                        val mName = members.find { it.id == sp.memberId }?.name ?: defaultMem
                        "$mName (${NumberFormatUtils.formatCurrency(sp.amount, tripCurrency)})"
                    }
                    AppStrings.pdfSplitParticipantsText(expSplits.size, formattedMembers, language)
                } else {
                    val allNames = members.joinToString(", ") { it.name }
                    AppStrings.pdfSplitAllText(members.size, allNames, language)
                }

                val payerName = if (exp.payerType == "FUND") {
                    AppStrings.pdfPayerFund(language)
                } else {
                    members.find { it.id == exp.payerMemberId }?.name ?: AppStrings.pdfPayerPersonal(language)
                }
                val splitModeStr = when (exp.splitType) {
                    "EQUAL" -> AppStrings.pdfSplitEqual(language)
                    "CUSTOM_PARTICIPANT" -> AppStrings.pdfSplitSelect(language)
                    "RATIO" -> AppStrings.pdfSplitRatio(language)
                    "CUSTOM_AMOUNT" -> AppStrings.pdfSplitCustom(language)
                    else -> AppStrings.getSplitTypeName(exp.splitType, language)
                }

                val mainRowSegments = listOf(
                    listOf(PdfCellSegment("${idx + 1}", textSize = 8f)),
                    listOf(PdfCellSegment(localDateOnlyFormat.format(Date(exp.timestamp)), textSize = 7.8f)),
                    listOf(PdfCellSegment(exp.title, textSize = 8f, color = Color.parseColor("#0F172A"), bold = true)),
                    listOf(PdfCellSegment(payerName, textSize = 7.8f)),
                    PdfTableRenderer.buildExpenseAmountSegments(exp, tripCurrency, language),
                    listOf(PdfCellSegment(splitModeStr, textSize = 7.8f, color = Color.parseColor("#475569")))
                )

                val (mainBandH, wrappedMainCells) = PdfTableRenderer.prepareRow(
                    expenseColumns, mainRowSegments, measurePaint, minRowHeight = 18f
                )

                val participantLines = PdfTextWrapper.wrapSegments(
                    listOf(PdfCellSegment(participantsFullText, textSize = 7.3f, color = Color.parseColor("#0369A1"), lineHeight = 9.8f)),
                    sublineMaxWidth,
                    measurePaint
                )
                val noteLines = if (exp.note.isNotBlank()) {
                    PdfTextWrapper.wrapSegments(
                        listOf(PdfCellSegment(AppStrings.pdfNotePrefix(language) + exp.note, textSize = 7.3f, color = Color.parseColor("#64748B"), lineHeight = 9.8f)),
                        sublineMaxWidth,
                        measurePaint
                    )
                } else emptyList()

                val sublinesH = PdfTextWrapper.measureWrappedHeight(participantLines) + PdfTextWrapper.measureWrappedHeight(noteLines)
                val rowHeight = mainBandH + if (sublinesH > 0f) (sublinesH + 4f) else 0f

                checkPageBreak(rowHeight + 2f, onNewPage = { drawExpenseHeader() })

                if (idx % 2 == 1) {
                    paint.color = Color.parseColor("#F0F9FF")
                    paint.style = Paint.Style.FILL
                    canvas.drawRect(margin, currentY, margin + contentWidth, currentY + rowHeight, paint)
                }

                // Vẽ các cột chính của dòng khoản chi
                var colX = margin
                expenseColumns.forEachIndexed { colIdx, col ->
                    PdfTextWrapper.drawWrappedCell(
                        canvas = canvas,
                        lines = wrappedMainCells[colIdx],
                        colLeft = colX,
                        colWidth = col.width,
                        topY = currentY + PdfTableRenderer.CELL_PAD_V,
                        align = col.align,
                        cellPadH = PdfTableRenderer.CELL_PAD_H,
                        drawPaint = paint
                    )
                    if (colIdx > 0) {
                        paint.style = Paint.Style.STROKE
                        paint.strokeWidth = 0.35f
                        paint.color = Color.parseColor("#BAE6FD")
                        val dividerBottom = if (colIdx <= 2) currentY + rowHeight else currentY + mainBandH
                        canvas.drawLine(colX, currentY, colX, dividerBottom, paint)
                    }
                    colX += col.width
                }

                // Vẽ danh sách thành viên chia tiền & ghi chú bên dưới dải cột chính (không đè lên cột tiền / người chi)
                if (sublinesH > 0f) {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 0.25f
                    paint.color = Color.parseColor("#E0F2FE")
                    canvas.drawLine(margin + sublineStartOffset, currentY + mainBandH, margin + contentWidth, currentY + mainBandH, paint)
                }
                var subY = currentY + mainBandH + 1.5f
                if (participantLines.isNotEmpty()) {
                    PdfTextWrapper.drawWrappedCell(
                        canvas, participantLines,
                        margin + sublineStartOffset, contentWidth - sublineStartOffset,
                        subY, Paint.Align.LEFT, PdfTableRenderer.CELL_PAD_H, paint
                    )
                    subY += PdfTextWrapper.measureWrappedHeight(participantLines)
                }
                if (noteLines.isNotEmpty()) {
                    PdfTextWrapper.drawWrappedCell(
                        canvas, noteLines,
                        margin + sublineStartOffset, contentWidth - sublineStartOffset,
                        subY, Paint.Align.LEFT, PdfTableRenderer.CELL_PAD_H, paint
                    )
                }

                paint.color = Color.parseColor("#BAE6FD")
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 0.5f
                canvas.drawLine(margin, currentY + rowHeight, margin + contentWidth, currentY + rowHeight, paint)
                canvas.drawLine(margin, currentY, margin, currentY + rowHeight, paint)
                canvas.drawLine(margin + contentWidth, currentY, margin + contentWidth, currentY + rowHeight, paint)
                currentY += rowHeight
            }

            // Summary row of expenses (căn thẳng cột Số tiền)
            val expLabelWidth = expenseColumns[0].width + expenseColumns[1].width + expenseColumns[2].width + expenseColumns[3].width
            val expAmountColLeft = margin + expLabelWidth
            val expSummaryLabelLines = PdfTextWrapper.wrapSegments(
                listOf(PdfCellSegment(AppStrings.pdfTotalExpensesLabel(language), textSize = 8.3f, color = Color.parseColor("#0369A1"), bold = true, lineHeight = 11f)),
                expLabelWidth - (PdfTableRenderer.CELL_PAD_H * 2f),
                measurePaint
            )
            val expSummaryValLines = PdfTextWrapper.wrapSegments(
                listOf(PdfCellSegment(NumberFormatUtils.formatCurrency(summary.totalExpenses, tripCurrency), textSize = 8.5f, color = Color.parseColor("#0369A1"), bold = true, lineHeight = 11f)),
                expenseColumns[4].width - (PdfTableRenderer.CELL_PAD_H * 2f),
                measurePaint
            )
            val expSummaryH = (maxOf(
                PdfTextWrapper.measureWrappedHeight(expSummaryLabelLines),
                PdfTextWrapper.measureWrappedHeight(expSummaryValLines)
            ) + 9f).coerceAtLeast(20f)
            checkPageBreak(expSummaryH + 4f)
            paint.color = Color.parseColor("#E0F2FE")
            paint.style = Paint.Style.FILL
            canvas.drawRect(margin, currentY, margin + contentWidth, currentY + expSummaryH, paint)
            PdfTextWrapper.drawWrappedCell(canvas, expSummaryLabelLines, margin, expLabelWidth, currentY + 4.5f, Paint.Align.RIGHT, PdfTableRenderer.CELL_PAD_H, paint)
            PdfTextWrapper.drawWrappedCell(canvas, expSummaryValLines, expAmountColLeft, expenseColumns[4].width, currentY + 4.5f, Paint.Align.RIGHT, PdfTableRenderer.CELL_PAD_H, paint)
            paint.color = Color.parseColor("#7DD3FC")
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.6f
            canvas.drawRect(margin, currentY, margin + contentWidth, currentY + expSummaryH, paint)
            currentY += expSummaryH + 14f

            // =========================================================================
            // Section 5: BẢN KÊ THU QUỸ ĐOÀN (Nếu có nộp quỹ, Total width = 523f)
            // =========================================================================
            if (funds.isNotEmpty()) {
                val fundColumns = listOf(
                    PdfTableColumn(AppStrings.pdfColNo(language), 32f, Paint.Align.CENTER),
                    PdfTableColumn(AppStrings.pdfColDate(language), 72f, Paint.Align.CENTER),
                    PdfTableColumn(AppStrings.pdfColContributor(language), 145f, Paint.Align.LEFT),
                    PdfTableColumn(AppStrings.pdfColContributedAmount(language, tripCurrency), 114f, Paint.Align.RIGHT),
                    PdfTableColumn(AppStrings.pdfColFundNote(language), 160f, Paint.Align.LEFT)
                )
                val (fundHeaderH, fundHeaderCells) = PdfTableRenderer.prepareHeader(fundColumns, measurePaint)
                fun drawFundHeader() {
                    PdfTableRenderer.drawHeader(
                        canvas, fundColumns, fundHeaderCells, fundHeaderH,
                        margin, currentY, Color.parseColor("#D97706"), paint
                    )
                    currentY += fundHeaderH
                }

                drawSectionTitle(AppStrings.pdfSecFundLedger(funds.size, language), fundHeaderH + 24f)
                drawFundHeader()

                funds.sortedBy { it.timestamp }.forEachIndexed { idx, fund ->
                    val memName = members.find { it.id == fund.memberId }?.name ?: AppStrings.pdfDefaultMember(language)
                    val noteDisplay = if (fund.note.isNotBlank()) fund.note else AppStrings.pdfDefaultFundNote(language)

                    val rowSegments = listOf(
                        listOf(PdfCellSegment("${idx + 1}", textSize = 8f)),
                        listOf(PdfCellSegment(localDateOnlyFormat.format(Date(fund.timestamp)), textSize = 8f)),
                        listOf(PdfCellSegment(memName, textSize = 8f)),
                        PdfTableRenderer.buildFundAmountSegments(fund, tripCurrency, language),
                        listOf(PdfCellSegment(noteDisplay, textSize = 7.8f, color = Color.parseColor("#475569")))
                    )
                    val (rowH, wrappedCells) = PdfTableRenderer.prepareRow(fundColumns, rowSegments, measurePaint)
                    checkPageBreak(rowH + 2f, onNewPage = { drawFundHeader() })
                    PdfTableRenderer.drawRow(
                        canvas = canvas,
                        columns = fundColumns,
                        wrappedCells = wrappedCells,
                        rowHeight = rowH,
                        margin = margin,
                        topY = currentY,
                        stripeBgColor = if (idx % 2 == 1) Color.parseColor("#FFFBEB") else null,
                        borderColor = Color.parseColor("#FDE68A"),
                        drawPaint = paint
                    )
                    currentY += rowH
                }

                // Summary row of funds (căn thẳng cột Số tiền nộp)
                val fundLabelWidth = fundColumns[0].width + fundColumns[1].width + fundColumns[2].width
                val fundAmountColLeft = margin + fundLabelWidth
                val fundSummaryLabelLines = PdfTextWrapper.wrapSegments(
                    listOf(PdfCellSegment(AppStrings.pdfTotalFundLabel(language), textSize = 8.3f, color = Color.parseColor("#B45309"), bold = true, lineHeight = 11f)),
                    fundLabelWidth - (PdfTableRenderer.CELL_PAD_H * 2f),
                    measurePaint
                )
                val fundSummaryValLines = PdfTextWrapper.wrapSegments(
                    listOf(PdfCellSegment(NumberFormatUtils.formatCurrency(summary.totalFundCollected, tripCurrency), textSize = 8.5f, color = Color.parseColor("#B45309"), bold = true, lineHeight = 11f)),
                    fundColumns[3].width - (PdfTableRenderer.CELL_PAD_H * 2f),
                    measurePaint
                )
                val fundSummaryH = (maxOf(
                    PdfTextWrapper.measureWrappedHeight(fundSummaryLabelLines),
                    PdfTextWrapper.measureWrappedHeight(fundSummaryValLines)
                ) + 9f).coerceAtLeast(20f)
                checkPageBreak(fundSummaryH + 4f)
                paint.color = Color.parseColor("#FEF3C7")
                paint.style = Paint.Style.FILL
                canvas.drawRect(margin, currentY, margin + contentWidth, currentY + fundSummaryH, paint)
                PdfTextWrapper.drawWrappedCell(canvas, fundSummaryLabelLines, margin, fundLabelWidth, currentY + 4.5f, Paint.Align.RIGHT, PdfTableRenderer.CELL_PAD_H, paint)
                PdfTextWrapper.drawWrappedCell(canvas, fundSummaryValLines, fundAmountColLeft, fundColumns[3].width, currentY + 4.5f, Paint.Align.RIGHT, PdfTableRenderer.CELL_PAD_H, paint)
                paint.color = Color.parseColor("#FCD34D")
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 0.6f
                canvas.drawRect(margin, currentY, margin + contentWidth, currentY + fundSummaryH, paint)
                currentY += fundSummaryH + 14f
            }

            // Signatures area
            checkPageBreak(65f)
            paint.style = Paint.Style.FILL
            paint.color = Color.parseColor("#0F172A")
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = 9.5f
            paint.textAlign = Paint.Align.CENTER

            val leftSignX = margin + (contentWidth * 0.25f)
            val rightSignX = margin + (contentWidth * 0.75f)

            canvas.drawText(AppStrings.pdfSignLeader(language), leftSignX, currentY + 12f, paint)
            canvas.drawText(AppStrings.pdfSignTreasurer(language), rightSignX, currentY + 12f, paint)

            paint.typeface = Typeface.DEFAULT
            paint.textSize = 8f
            paint.color = Color.parseColor("#64748B")
            canvas.drawText(AppStrings.pdfSignHint(language), leftSignX, currentY + 24f, paint)
            canvas.drawText(AppStrings.pdfSignHint(language), rightSignX, currentY + 24f, paint)

            // Page Number and disclaimer for last page
            drawFooter()

            onFinishPage()
            return pageNumber
    }

    private fun sharePdfFile(context: Context, file: File, tripTitle: String, lang: AppLanguage) {
        try {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_SUBJECT, AppStrings.pdfShareSubject(tripTitle, lang))
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(intent, AppStrings.pdfShareChooser(lang))
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        } catch (e: Throwable) {
            android.util.Log.w("PdfReportExporter", "Không thể chia sẻ file PDF qua FileProvider: ${e.message}")
        }
    }

    suspend fun exportAndShareXlsx(
        context: Context,
        trip: TripEntity?,
        members: List<TripMemberEntity>,
        summary: FinancialSummary,
        statuses: List<MemberFinancialStatus>,
        settlementTransfers: List<SettlementTransfer>,
        expenses: List<ExpenseEntity>,
        funds: List<FundContributionEntity>,
        splits: List<ExpenseSplitEntity> = emptyList(),
        language: AppLanguage = AppLanguage.VI
    ): File? = withContext(Dispatchers.IO) {
        try {
            val reportsDir = File(context.cacheDir, "reports").apply { if (!exists()) mkdirs() }
            val sanitizeTripTitle = sanitizeTitleForFileName(trip?.title)
            val dateStr = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
            val prefix = if (language == AppLanguage.VI) "BaoCaoExcel" else "SettlementExcel"
            val xlsxFile = File(reportsDir, "${prefix}_${sanitizeTripTitle}_${dateStr}.xlsx")

            FileOutputStream(xlsxFile).use { fos ->
                ReportGenerator.generateXlsxReport(
                    outputStream = fos,
                    trip = trip,
                    members = members,
                    summary = summary,
                    statuses = statuses,
                    settlementTransfers = settlementTransfers,
                    expenses = expenses,
                    funds = funds,
                    splits = splits,
                    language = language
                )
                fos.flush()
            }

            shareXlsxFile(context, xlsxFile, trip?.title ?: AppStrings.pdfDefaultTripName(language), language)
            xlsxFile
        } catch (e: Exception) {
            android.util.Log.e("PdfReportExporter", "Lỗi xuất file Excel: ${e.javaClass.simpleName}", e)
            try {
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    Toast.makeText(context, AppStrings.xlsxExportErrorToast(language), Toast.LENGTH_LONG).show()
                }
            } catch (_: Throwable) {}
            null
        }
    }

    private fun shareXlsxFile(context: Context, file: File, tripTitle: String, lang: AppLanguage) {
        try {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                putExtra(Intent.EXTRA_SUBJECT, AppStrings.xlsxShareSubject(tripTitle, lang))
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(intent, AppStrings.xlsxShareChooser(lang))
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        } catch (e: Throwable) {
            android.util.Log.w("PdfReportExporter", "Không thể chia sẻ file XLSX qua FileProvider: ${e.message}")
        }
    }
}

// --- AppStrings Localized Extensions for PdfReportExporter (PDF Table Headers, Columns & Labels) ---

fun AppStrings.pdfBannerTitle(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "BÁO CÁO QUYẾT TOÁN TÀI CHÍNH & BẢNG KÊ CHI TIẾT"
    else "FINANCIAL SETTLEMENT REPORT & DETAILED LEDGER"

fun AppStrings.pdfDefaultTripName(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "ĐOÀN CÔNG TÁC" else "BUSINESS TRIP"

fun AppStrings.pdfMetaInfo(dateStr: String, creatorName: String, count: Int, lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Ngày lập: $dateStr • Người lập: $creatorName • Thành viên: $count người"
    else "Date: $dateStr • Creator: $creatorName • Members: $count people"

fun AppStrings.pdfSecOverview(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "I. TỔNG QUAN TÀI CHÍNH TOÀN ĐOÀN"
    else "I. GROUP FINANCIAL OVERVIEW"

fun AppStrings.pdfMetricTotalExpenses(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "• Tổng chi tiêu toàn đoàn: " else "• Total group expenses: "

fun AppStrings.pdfMetricPersonalPaid(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "• Thành viên tự chi hộ: " else "• Member out-of-pocket: "

fun AppStrings.pdfMetricFundPaid(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "• Chi từ quỹ chung đoàn: " else "• Paid from group fund: "

fun AppStrings.pdfMetricTotalFund(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "• Tổng quỹ đoàn đã thu: " else "• Total fund collected: "

fun AppStrings.pdfMetricRemainingFund(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "• Số dư quỹ còn lại: " else "• Remaining fund balance: "

fun AppStrings.pdfMetricAudit(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "• Tình trạng đối soát: " else "• Reconciliation status: "

fun AppStrings.pdfAuditBalanced(lang: AppLanguage, currency: String = "VND"): String {
    val zero = NumberFormatUtils.formatCurrency(0L, currency)
    return if (lang == AppLanguage.VI) "HỢP LỆ (Cân bằng = $zero)" else "VALID (Balanced = $zero)"
}

fun AppStrings.pdfAuditDiscrepancy(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "CẢNH BÁO: Lệch " else "WARNING: Discrepancy "

fun AppStrings.pdfSecMemberBalances(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "II. BẢNG TỔNG HỢP SỐ DƯ & QUYẾT TOÁN TỪNG THÀNH VIÊN"
    else "II. MEMBER BALANCE & SETTLEMENT SUMMARY"

fun AppStrings.pdfColNo(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "STT" else "No."

fun AppStrings.pdfColFullName(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Họ và tên" else "Full Name"

fun AppStrings.pdfColPaid(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Chi hộ (A)" else "Out-of-pocket (A)"

fun AppStrings.pdfColFund(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Nộp quỹ (B)" else "Fund (B)"

fun AppStrings.pdfColOwed(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Phải chịu (C)" else "Share (C)"

fun AppStrings.pdfColBalance(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Số dư quyết toán (A+B-C)" else "Net Balance (A+B-C)"

fun AppStrings.pdfBadgeToReceive(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "(Nhận lại)" else "(To Receive)"

fun AppStrings.pdfBadgeToPay(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "(Cần nộp)" else "(To Pay)"

fun AppStrings.pdfBadgeBalanced(lang: AppLanguage, currency: String = "VND"): String {
    val zero = NumberFormatUtils.formatCurrency(0L, currency)
    return if (lang == AppLanguage.VI) "$zero (Cân bằng)" else "$zero (Balanced)"
}

fun AppStrings.pdfSecSettlementPlan(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "III. KẾ HOẠCH BÙ TRỪ CÔNG NỢ TỐI ƯU GIỮA CÁC THÀNH VIÊN"
    else "III. OPTIMAL DEBT NETTING PLAN BETWEEN MEMBERS"

fun AppStrings.pdfSettleDesc(count: Int, total: String, lang: AppLanguage) =
    if (lang == AppLanguage.VI)
        "Thuật toán tham lam đã tối ưu hóa, rút gọn còn $count giao dịch bù trừ trực tiếp (Tổng số tiền luân chuyển: $total):"
    else
        "Greedy algorithm optimized down to $count direct netting transfers (Total cashflow: $total):"

fun AppStrings.pdfSettleDescEmpty(lang: AppLanguage, currency: String = "VND"): String {
    val zero = NumberFormatUtils.formatCurrency(0L, currency)
    return if (lang == AppLanguage.VI)
        "Tất cả các thành viên đã cân bằng tài chính hoặc số dư = $zero. Không phát sinh giao dịch bù trừ nào."
    else
        "All members are financially balanced with $zero balance. No netting transfers needed."
}

fun AppStrings.pdfSettleAllBalanced(lang: AppLanguage, currency: String = "VND"): String {
    val zero = NumberFormatUtils.formatCurrency(0L, currency)
    return if (lang == AppLanguage.VI)
        "✓ Toàn bộ các thành viên trong đoàn đã cân bằng số dư ($zero). Quyết toán hoàn tất thành công!"
    else
        "✓ All members have reconciled with $zero balance. Settlement completed successfully!"
}

fun AppStrings.pdfColSender(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Người nộp bù" else "Sender / Payer"

fun AppStrings.pdfColReceiver(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Người nhận" else "Receiver"

fun AppStrings.pdfColAmount(lang: AppLanguage, currency: String = "VND") =
    if (lang == AppLanguage.VI) "Số tiền ($currency)" else "Amount ($currency)"

fun AppStrings.pdfColExpenseAmount(lang: AppLanguage, currency: String = "VND") =
    if (lang == AppLanguage.VI) "Số tiền ($currency / Gốc)" else "Amount ($currency / Orig.)"

fun AppStrings.pdfExpenseOriginalAmount(formattedAmount: String, currency: String, lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Gốc: $formattedAmount ($currency)" else "Orig: $formattedAmount ($currency)"

fun AppStrings.pdfExpenseRateHint(formattedRate: String, lang: AppLanguage) =
    if (lang == AppLanguage.VI) "TG: $formattedRate" else "Rate: $formattedRate"

fun AppStrings.pdfColAuditNote(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Nội dung đối soát" else "Audit Note"

fun AppStrings.pdfFundName(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Quỹ chung đoàn" else "Group Fund"

fun AppStrings.pdfSecExpensesLedger(count: Int, lang: AppLanguage) =
    if (lang == AppLanguage.VI) "IV. BẢN KÊ CHI TIẾT CÁC KHOẢN CHI TIÊU ($count khoản chi)"
    else "IV. DETAILED EXPENSE LEDGER ($count items)"

fun AppStrings.pdfColDate(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Thời gian" else "Date"

fun AppStrings.pdfColExpenseTitleNote(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Tên khoản chi & Ghi chú" else "Expense Title & Note"

fun AppStrings.pdfColPayer(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Nguồn chi" else "Source / Payer"

fun AppStrings.pdfColSplit(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Phân bổ" else "Allocation"

fun AppStrings.pdfSplitParticipantsText(count: Int, members: String, lang: AppLanguage) =
    if (lang == AppLanguage.VI) "• Thành viên cùng chịu ($count người): $members"
    else "• Co-sharing members ($count people): $members"

fun AppStrings.pdfSplitAllText(count: Int, allMembers: String, lang: AppLanguage) =
    if (lang == AppLanguage.VI) "• Chia đều tất cả $count thành viên trong đoàn: $allMembers"
    else "• Split equally among all $count members: $allMembers"

fun AppStrings.pdfNotePrefix(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "• Ghi chú: " else "• Note: "

fun AppStrings.pdfPayerFund(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Quỹ đoàn" else "Group Fund"

fun AppStrings.pdfPayerPersonal(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Cá nhân" else "Personal"

fun AppStrings.pdfDefaultMember(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Thành viên" else "Member"

fun AppStrings.pdfSplitEqual(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Chia đều" else "Equal"

fun AppStrings.pdfSplitSelect(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Chọn người" else "Selected"

fun AppStrings.pdfSplitRatio(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Tỷ lệ %" else "Ratio %"

fun AppStrings.pdfSplitCustom(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Tùy nhập" else "Custom"

fun AppStrings.pdfTotalExpensesLabel(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "TỔNG CỘNG CHI TIÊU TOÀN ĐOÀN:" else "TOTAL GROUP EXPENSES:"

fun AppStrings.pdfSecFundLedger(count: Int, lang: AppLanguage) =
    if (lang == AppLanguage.VI) "V. BẢN KÊ ĐÓNG GÓP QUỸ ĐOÀN ($count đợt nộp)"
    else "V. GROUP FUND CONTRIBUTIONS ($count entries)"

fun AppStrings.pdfColContributor(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Thành viên nộp quỹ" else "Contributor"

fun AppStrings.pdfColContributedAmount(lang: AppLanguage, currency: String = "VND") =
    if (lang == AppLanguage.VI) "Số tiền nộp ($currency)" else "Contributed Amount ($currency)"

fun AppStrings.pdfColFundNote(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Ghi chú / Đợt nộp" else "Note / Installment"

fun AppStrings.pdfDefaultFundNote(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Nộp quỹ" else "Fund deposit"

fun AppStrings.pdfTotalFundLabel(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "TỔNG CỘNG TIỀN QUỸ ĐÃ THU:" else "TOTAL GROUP FUND COLLECTED:"

fun AppStrings.pdfSignLeader(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "TRƯỞNG ĐOÀN" else "GROUP LEADER"

fun AppStrings.pdfSignTreasurer(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "THỦ QUỸ ĐOÀN" else "GROUP TREASURER"

fun AppStrings.pdfSignHint(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "(Ký và ghi rõ họ tên)" else "(Sign and write full name)"

fun AppStrings.pdfFooterSuggestion(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Đây là gợi ý, ứng dụng không thực hiện giao dịch"
    else "Suggested only, the app does not execute financial transactions"

fun AppStrings.pdfPageNumber(page: Int, lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Trang $page" else "Page $page"

fun AppStrings.pdfShareSubject(tripTitle: String, lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Báo cáo quyết toán tài chính PDF - $tripTitle"
    else "Financial Settlement Report PDF - $tripTitle"

fun AppStrings.pdfShareChooser(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Chia sẻ file Báo cáo PDF qua..."
    else "Share PDF Report via..."

fun AppStrings.xlsxShareSubject(tripTitle: String, lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Báo cáo quyết toán tài chính Excel - $tripTitle"
    else "Financial Settlement Report Excel - $tripTitle"

fun AppStrings.xlsxShareChooser(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Chia sẻ file Báo cáo Excel qua..."
    else "Share Excel Report via..."

fun AppStrings.pdfExportErrorToast(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Không thể xuất file PDF báo cáo. Vui lòng thử lại sau."
    else "Cannot export PDF report. Please try again later."

fun AppStrings.xlsxExportErrorToast(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Không thể xuất file Excel báo cáo. Vui lòng thử lại sau."
    else "Cannot export Excel report. Please try again later."

fun AppStrings.pdfColTransferred(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Đã chuyển" else "Status"

fun AppStrings.pdfStatusTransferred(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Đã chuyển" else "Done"

fun AppStrings.pdfStatusPending(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Chưa" else "Pending"


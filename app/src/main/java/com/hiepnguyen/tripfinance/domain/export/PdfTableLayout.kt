package com.hiepnguyen.tripfinance.domain.export

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.hiepnguyen.tripfinance.data.entity.ExpenseEntity
import com.hiepnguyen.tripfinance.data.entity.FundContributionEntity
import com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils
import com.hiepnguyen.tripfinance.ui.locale.AppLanguage
import com.hiepnguyen.tripfinance.ui.locale.AppStrings

internal data class PdfTableColumn(
    val title: String,
    val width: Float,
    val align: Paint.Align = Paint.Align.LEFT
)

internal data class PdfCellSegment(
    val text: String,
    val textSize: Float = 8f,
    val color: Int = Color.parseColor("#1E293B"),
    val bold: Boolean = false,
    val lineHeight: Float = textSize + 2.8f
)

internal data class PdfWrappedLine(
    val text: String,
    val textSize: Float,
    val color: Int,
    val bold: Boolean,
    val lineHeight: Float
)

internal object PdfTextWrapper {
    private val regularTypeface: Typeface = Typeface.DEFAULT
    private val boldTypeface: Typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

    /**
     * Chia văn bản thành các dòng vừa khít [maxAvailableWidth].
     * Hỗ trợ ký tự xuống dòng '\n' và tự động tách từ quá dài theo ký tự để tuyệt đối không tràn cột.
     */
    fun wrapText(text: String, paint: Paint, maxAvailableWidth: Float): List<String> {
        if (text.isBlank()) return emptyList()
        val safeWidth = maxAvailableWidth.coerceAtLeast(8f)
        val result = mutableListOf<String>()

        val paragraphs = text.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        for (paragraph in paragraphs) {
            val trimmed = paragraph.trim()
            if (trimmed.isEmpty()) continue
            val words = trimmed.split(Regex("\\s+"))
            var currentLine = StringBuilder()

            for (word in words) {
                val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
                if (paint.measureText(candidate) <= safeWidth) {
                    if (currentLine.isEmpty()) currentLine.append(word) else currentLine.append(' ').append(word)
                } else {
                    if (currentLine.isNotEmpty()) {
                        result.add(currentLine.toString())
                        currentLine = StringBuilder()
                    }
                    if (paint.measureText(word) <= safeWidth) {
                        currentLine.append(word)
                    } else {
                        // Từ đơn quá dài so với chiều rộng cột -> cắt an toàn theo từng đoạn ký tự
                        val chunks = breakLongWord(word, paint, safeWidth)
                        for (i in 0 until chunks.size - 1) {
                            result.add(chunks[i])
                        }
                        if (chunks.isNotEmpty()) {
                            currentLine.append(chunks.last())
                        }
                    }
                }
            }
            if (currentLine.isNotEmpty()) {
                result.add(currentLine.toString())
            }
        }
        return result
    }

    private fun breakLongWord(word: String, paint: Paint, maxWidth: Float): List<String> {
        val chunks = mutableListOf<String>()
        var remaining = word
        while (remaining.isNotEmpty()) {
            var count = paint.breakText(remaining, true, maxWidth, null)
            if (count <= 0) {
                count = 1
                while (count < remaining.length && paint.measureText(remaining.substring(0, count + 1)) <= maxWidth) {
                    count++
                }
            }
            chunks.add(remaining.substring(0, count))
            remaining = remaining.substring(count)
        }
        return chunks
    }

    fun wrapSegments(
        segments: List<PdfCellSegment>,
        maxAvailableWidth: Float,
        measurePaint: Paint
    ): List<PdfWrappedLine> {
        val lines = mutableListOf<PdfWrappedLine>()
        for (segment in segments) {
            measurePaint.textSize = segment.textSize
            measurePaint.typeface = if (segment.bold) boldTypeface else regularTypeface
            val wrapped = wrapText(segment.text, measurePaint, maxAvailableWidth)
            for (line in wrapped) {
                lines.add(
                    PdfWrappedLine(
                        text = line,
                        textSize = segment.textSize,
                        color = segment.color,
                        bold = segment.bold,
                        lineHeight = segment.lineHeight
                    )
                )
            }
        }
        return lines
    }

    fun measureWrappedHeight(lines: List<PdfWrappedLine>): Float {
        var total = 0f
        for (line in lines) {
            total += line.lineHeight
        }
        return total
    }

    /**
     * Vẽ danh sách dòng đã gói vào trong vùng cột [colLeft .. colLeft + colWidth], căn lề rõ ràng.
     */
    fun drawWrappedCell(
        canvas: Canvas,
        lines: List<PdfWrappedLine>,
        colLeft: Float,
        colWidth: Float,
        topY: Float,
        align: Paint.Align,
        cellPadH: Float,
        drawPaint: Paint
    ) {
        if (lines.isEmpty()) return
        drawPaint.style = Paint.Style.FILL
        drawPaint.textAlign = align
        val anchorX = when (align) {
            Paint.Align.LEFT -> colLeft + cellPadH
            Paint.Align.CENTER -> colLeft + (colWidth / 2f)
            Paint.Align.RIGHT -> colLeft + colWidth - cellPadH
        }
        var baselineY = topY
        for (line in lines) {
            drawPaint.textSize = line.textSize
            drawPaint.color = line.color
            drawPaint.typeface = if (line.bold) boldTypeface else regularTypeface
            baselineY += line.textSize
            canvas.drawText(line.text, anchorX, baselineY, drawPaint)
            baselineY += (line.lineHeight - line.textSize)
        }
    }
}

internal object PdfTableRenderer {
    const val CELL_PAD_H = 5f
    const val CELL_PAD_V = 4.5f
    const val HEADER_PAD_V = 5f
    private const val HEADER_TEXT_SIZE = 8f
    private const val HEADER_LINE_HEIGHT = 10.5f

    /**
     * Tính chiều cao và các dòng đã gói cho thanh tiêu đề bảng.
     */
    fun prepareHeader(
        columns: List<PdfTableColumn>,
        measurePaint: Paint
    ): Pair<Float, List<List<PdfWrappedLine>>> {
        val headerCells = columns.map { col ->
            PdfTextWrapper.wrapSegments(
                segments = listOf(
                    PdfCellSegment(
                        text = col.title,
                        textSize = HEADER_TEXT_SIZE,
                        color = Color.WHITE,
                        bold = true,
                        lineHeight = HEADER_LINE_HEIGHT
                    )
                ),
                maxAvailableWidth = col.width - (CELL_PAD_H * 2f),
                measurePaint = measurePaint
            )
        }
        val maxContentHeight = headerCells.maxOfOrNull { PdfTextWrapper.measureWrappedHeight(it) } ?: HEADER_LINE_HEIGHT
        val headerHeight = (maxContentHeight + HEADER_PAD_V * 2f).coerceAtLeast(22f)
        return headerHeight to headerCells
    }

    /**
     * Vẽ thanh tiêu đề bảng kèm đường kẻ dọc phân cách cột rõ ràng.
     */
    fun drawHeader(
        canvas: Canvas,
        columns: List<PdfTableColumn>,
        headerCells: List<List<PdfWrappedLine>>,
        headerHeight: Float,
        margin: Float,
        topY: Float,
        bgColor: Int,
        drawPaint: Paint
    ) {
        val totalWidth = columns.sumOf { it.width.toDouble() }.toFloat()

        // Nền thanh tiêu đề
        drawPaint.style = Paint.Style.FILL
        drawPaint.color = bgColor
        canvas.drawRect(margin, topY, margin + totalWidth, topY + headerHeight, drawPaint)

        // Vẽ từng ô tiêu đề (căn giữa theo chiều dọc)
        var colX = margin
        columns.forEachIndexed { idx, col ->
            val lines = headerCells[idx]
            val contentH = PdfTextWrapper.measureWrappedHeight(lines)
            val startY = topY + ((headerHeight - contentH) / 2f).coerceAtLeast(HEADER_PAD_V - 1f)
            PdfTextWrapper.drawWrappedCell(
                canvas = canvas,
                lines = lines,
                colLeft = colX,
                colWidth = col.width,
                topY = startY,
                align = col.align,
                cellPadH = CELL_PAD_H,
                drawPaint = drawPaint
            )
            // Đường kẻ dọc mảnh phân cách cột trong header
            if (idx > 0) {
                drawPaint.style = Paint.Style.STROKE
                drawPaint.strokeWidth = 0.4f
                drawPaint.color = Color.argb(70, 255, 255, 255)
                canvas.drawLine(colX, topY + 2f, colX, topY + headerHeight - 2f, drawPaint)
            }
            colX += col.width
        }
    }

    /**
     * Đo và gói nội dung của một dòng bảng.
     */
    fun prepareRow(
        columns: List<PdfTableColumn>,
        cellSegments: List<List<PdfCellSegment>>,
        measurePaint: Paint,
        minRowHeight: Float = 20f
    ): Pair<Float, List<List<PdfWrappedLine>>> {
        val wrappedCells = columns.mapIndexed { idx, col ->
            PdfTextWrapper.wrapSegments(
                segments = cellSegments.getOrElse(idx) { emptyList() },
                maxAvailableWidth = col.width - (CELL_PAD_H * 2f),
                measurePaint = measurePaint
            )
        }
        val maxContentHeight = wrappedCells.maxOfOrNull { PdfTextWrapper.measureWrappedHeight(it) } ?: 11f
        val rowHeight = (maxContentHeight + CELL_PAD_V * 2f).coerceAtLeast(minRowHeight)
        return rowHeight to wrappedCells
    }

    /**
     * Vẽ một dòng dữ liệu chuẩn với nền xen kẽ, vạch ngăn cột mảnh và đường kẻ dưới.
     */
    fun drawRow(
        canvas: Canvas,
        columns: List<PdfTableColumn>,
        wrappedCells: List<List<PdfWrappedLine>>,
        rowHeight: Float,
        margin: Float,
        topY: Float,
        stripeBgColor: Int?,
        borderColor: Int,
        drawPaint: Paint
    ) {
        val totalWidth = columns.sumOf { it.width.toDouble() }.toFloat()

        if (stripeBgColor != null) {
            drawPaint.style = Paint.Style.FILL
            drawPaint.color = stripeBgColor
            canvas.drawRect(margin, topY, margin + totalWidth, topY + rowHeight, drawPaint)
        }

        var colX = margin
        columns.forEachIndexed { idx, col ->
            PdfTextWrapper.drawWrappedCell(
                canvas = canvas,
                lines = wrappedCells[idx],
                colLeft = colX,
                colWidth = col.width,
                topY = topY + CELL_PAD_V,
                align = col.align,
                cellPadH = CELL_PAD_H,
                drawPaint = drawPaint
            )
            if (idx > 0) {
                drawPaint.style = Paint.Style.STROKE
                drawPaint.strokeWidth = 0.35f
                drawPaint.color = borderColor
                canvas.drawLine(colX, topY, colX, topY + rowHeight, drawPaint)
            }
            colX += col.width
        }

        // Đường kẻ ngang cuối dòng và viền trái/phải
        drawPaint.style = Paint.Style.STROKE
        drawPaint.strokeWidth = 0.5f
        drawPaint.color = borderColor
        canvas.drawLine(margin, topY + rowHeight, margin + totalWidth, topY + rowHeight, drawPaint)
        canvas.drawLine(margin, topY, margin, topY + rowHeight, drawPaint)
        canvas.drawLine(margin + totalWidth, topY, margin + totalWidth, topY + rowHeight, drawPaint)
    }

    /**
     * Xây dựng các dòng hiển thị cho ô Số tiền trong bảng Chi tiêu:
     * - Dòng 1: Số tiền đã quy đổi về đồng tiền chung của đoàn.
     * - Nếu chi bằng ngoại tệ khác đồng tiền chung: bổ sung số tiền gốc bằng loại tiền đã chi (chưa quy đổi) và tỷ giá.
     */
    fun buildExpenseAmountSegments(
        exp: ExpenseEntity,
        tripCurrency: String,
        language: AppLanguage
    ): List<PdfCellSegment> {
        val convertedText = NumberFormatUtils.formatCurrency(exp.convertedTotalAmount, tripCurrency)
        val segments = mutableListOf(
            PdfCellSegment(
                text = convertedText,
                textSize = 8f,
                color = Color.parseColor("#0369A1"),
                bold = true,
                lineHeight = 10.8f
            )
        )
        if (!exp.currency.equals(tripCurrency, ignoreCase = true)) {
            val originalFormatted = NumberFormatUtils.formatCurrency(exp.totalAmount, exp.currency)
            segments.add(
                PdfCellSegment(
                    text = AppStrings.pdfExpenseOriginalAmount(originalFormatted, exp.currency, language),
                    textSize = 7.2f,
                    color = Color.parseColor("#475569"),
                    bold = false,
                    lineHeight = 9.6f
                )
            )
            segments.add(
                PdfCellSegment(
                    text = AppStrings.pdfExpenseRateHint(NumberFormatUtils.formatRate(exp.exchangeRate), language),
                    textSize = 6.8f,
                    color = Color.parseColor("#64748B"),
                    bold = false,
                    lineHeight = 9.0f
                )
            )
        }
        return segments
    }

    /**
     * Xây dựng các dòng hiển thị cho ô Số tiền nộp trong bảng Đóng quỹ:
     * - Dòng 1: Số tiền đã quy đổi về đồng tiền chung.
     * - Nếu nộp quỹ bằng ngoại tệ khác đồng tiền chung: bổ sung số tiền gốc chưa quy đổi.
     */
    fun buildFundAmountSegments(
        fund: FundContributionEntity,
        tripCurrency: String,
        language: AppLanguage
    ): List<PdfCellSegment> {
        val convertedText = NumberFormatUtils.formatCurrency(fund.convertedAmount, tripCurrency)
        val segments = mutableListOf(
            PdfCellSegment(
                text = convertedText,
                textSize = 8f,
                color = Color.parseColor("#B45309"),
                bold = true,
                lineHeight = 10.8f
            )
        )
        if (!fund.currency.equals(tripCurrency, ignoreCase = true)) {
            val originalFormatted = NumberFormatUtils.formatCurrency(fund.amount, fund.currency)
            segments.add(
                PdfCellSegment(
                    text = AppStrings.pdfExpenseOriginalAmount(originalFormatted, fund.currency, language),
                    textSize = 7.2f,
                    color = Color.parseColor("#475569"),
                    bold = false,
                    lineHeight = 9.6f
                )
            )
        }
        return segments
    }
}

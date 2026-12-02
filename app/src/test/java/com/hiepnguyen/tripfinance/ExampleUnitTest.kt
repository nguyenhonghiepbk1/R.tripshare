package com.hiepnguyen.tripfinance

import com.hiepnguyen.tripfinance.data.entity.TripMemberEntity
import com.hiepnguyen.tripfinance.domain.engine.SettlementEngine
import com.hiepnguyen.tripfinance.domain.model.BalanceStatus
import com.hiepnguyen.tripfinance.domain.model.MemberFinancialStatus
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {

    private fun createMember(id: String, name: String, role: String = "MEMBER"): TripMemberEntity {
        return TripMemberEntity(
            id = id,
            tripId = "trip_test",
            userId = "user_$id",
            name = name,
            role = role,
            isActive = true
        )
    }

    @Test
    fun `test settlement with remaining fund positive - user exact scenario`() {
        // User example:
        // Quỹ thu 2.000.000đ, chi 650.000đ, còn 1.350.000đ
        // Hiệp được nhận lại 1.883.000đ
        // Quang được nhận lại 501.000đ
        // Mai phải nộp 517.000đ
        // Lan phải nộp 517.000đ
        val hiep = createMember("member_hiep", "Nguyễn Hồng Hiệp", "ADMIN")
        val mai = createMember("member_mai", "Trần Tuyết Mai", "TREASURER")
        val quang = createMember("member_quang", "Lê Nhật Quang", "MEMBER")
        val lan = createMember("member_lan", "Phạm Hương Lan", "MEMBER")

        val statuses = listOf(
            MemberFinancialStatus(hiep, totalPaid = 2900000L, outOfPocketPaid = 2400000L, fundContributed = 500000L, totalOwed = 1017000L, balance = 1883000L, status = BalanceStatus.RECEIVE),
            MemberFinancialStatus(quang, totalPaid = 1518000L, outOfPocketPaid = 1018000L, fundContributed = 500000L, totalOwed = 1017000L, balance = 501000L, status = BalanceStatus.RECEIVE),
            MemberFinancialStatus(mai, totalPaid = 500000L, outOfPocketPaid = 0L, fundContributed = 500000L, totalOwed = 1017000L, balance = -517000L, status = BalanceStatus.PAY),
            MemberFinancialStatus(lan, totalPaid = 500000L, outOfPocketPaid = 0L, fundContributed = 500000L, totalOwed = 1017000L, balance = -517000L, status = BalanceStatus.PAY)
        )

        val remainingFund = 1350000L
        val transfers = SettlementEngine.computeSimplifiedTransfers(
            memberStatuses = statuses,
            tripJoinCode = "DN2026",
            remainingFund = remainingFund,
            fundHolder = mai
        )

        assertFalse("Transfers should not be empty when there is remaining fund and non-zero balances", transfers.isEmpty())

        // Verify total money received by Hiệp = 1,883,000 VND
        val hiepReceived = transfers.filter { it.toMember.id == "member_hiep" }.sumOf { it.amount }
        assertEquals(1883000L, hiepReceived)

        // Verify total money received by Quang = 501,000 VND
        val quangReceived = transfers.filter { it.toMember.id == "member_quang" }.sumOf { it.amount }
        assertEquals(501000L, quangReceived)

        // Verify total money paid by Mai = 517,000 VND
        val maiPaid = transfers.filter { it.fromMember.id == "member_mai" }.sumOf { it.amount }
        assertEquals(517000L, maiPaid)

        // Verify total money paid by Lan = 517,000 VND
        val lanPaid = transfers.filter { it.fromMember.id == "member_lan" }.sumOf { it.amount }
        assertEquals(517000L, lanPaid)

        // Verify total money disbursed from Fund = 1,350,000 VND
        val fundPaid = transfers.filter { it.fromMember.id == "FUND_ORGANIZATION" }.sumOf { it.amount }
        assertEquals(1350000L, fundPaid)

        // Total transfers amount
        val totalTransfers = transfers.sumOf { it.amount }
        assertEquals(2384000L, totalTransfers)
    }

    @Test
    fun `test settlement with overspent fund negative`() {
        // Quỹ bị chi vượt: remainingFund = -500,000 VND
        // Quỹ chi 1.500.000đ nhưng chỉ thu 1.000.000đ
        // Thành viên A chi 0, chịu 500k -> balance = -500k
        val memA = createMember("mem_a", "Thành viên A")
        val treasurer = createMember("treasurer", "Thủ quỹ", "TREASURER")

        val statuses = listOf(
            MemberFinancialStatus(memA, totalPaid = 0L, outOfPocketPaid = 0L, fundContributed = 0L, totalOwed = 500000L, balance = -500000L, status = BalanceStatus.PAY)
        )

        val remainingFund = -500000L
        val transfers = SettlementEngine.computeSimplifiedTransfers(
            memberStatuses = statuses,
            tripJoinCode = "TRIP1",
            remainingFund = remainingFund,
            fundHolder = treasurer
        )

        assertEquals(1, transfers.size)
        val transfer = transfers[0]
        assertEquals("mem_a", transfer.fromMember.id)
        assertEquals("FUND_ORGANIZATION", transfer.toMember.id)
        assertEquals(500000L, transfer.amount)
        assertEquals("Thành viên A chuyển cho Quỹ đoàn (Thủ quỹ: Thủ quỹ)", transfer.transferNote)
        assertFalse(transfer.transferNote.contains("TRIP1"))
    }

    @Test
    fun `test settlement when all balanced and remaining fund zero`() {
        val hiep = createMember("member_hiep", "Hiệp")
        val statuses = listOf(
            MemberFinancialStatus(hiep, totalPaid = 100000L, outOfPocketPaid = 100000L, fundContributed = 0L, totalOwed = 100000L, balance = 0L, status = BalanceStatus.BALANCED)
        )

        val transfers = SettlementEngine.computeSimplifiedTransfers(
            memberStatuses = statuses,
            tripJoinCode = "TRIP0",
            remainingFund = 0L
        )

        assertTrue(transfers.isEmpty())
    }

    @Test
    fun `test SplitCalculator equal split remainder distribution`() {
        val members = listOf("user_1", "user_2", "user_3")
        // 100,000 VND / 3 = 33,333 per person with remainder 1 VND
        val splits = com.hiepnguyen.tripfinance.domain.engine.SplitCalculator.calculateEqualSplit(
            totalAmount = 100000L,
            memberIds = members,
            primaryMemberId = "user_2"
        )
        assertEquals(3, splits.size)
        val user1 = splits.find { it.first == "user_1" }?.second
        val user2 = splits.find { it.first == "user_2" }?.second
        val user3 = splits.find { it.first == "user_3" }?.second

        assertEquals(33333L, user1)
        assertEquals(33334L, user2) // primaryMemberId gets remainder 1 VND
        assertEquals(33333L, user3)
        assertEquals(100000L, splits.sumOf { it.second })
    }

    @Test
    fun `test SplitCalculator ratio split validation and exact rounding`() {
        // Test 1: Exactly 100%
        val ratiosValid = listOf("user_1" to 33.33, "user_2" to 33.33, "user_3" to 33.34)
        val (splitsValid, isValid) = com.hiepnguyen.tripfinance.domain.engine.SplitCalculator.calculateRatioSplit(
            totalAmount = 100000L,
            memberRatios = ratiosValid
        )
        assertTrue("Total 100% ratio should be valid", isValid)
        assertEquals(100000L, splitsValid.sumOf { it.second })

        // Test 2: Incomplete ratio (< 100%)
        val ratiosIncomplete = listOf("user_1" to 50.0, "user_2" to 30.0)
        val (_, isInvalid) = com.hiepnguyen.tripfinance.domain.engine.SplitCalculator.calculateRatioSplit(
            totalAmount = 100000L,
            memberRatios = ratiosIncomplete
        )
        assertFalse("80% total ratio should NOT be valid", isInvalid)
    }

    @Test
    fun `test TripCodeGenerator format charset and high entropy uniqueness`() {
        val allowedChars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toSet()

        // 1. Kiểm tra tiền tố mặc định và độ dài mã (prefix + 6 ký tự)
        val defaultCode = com.hiepnguyen.tripfinance.domain.model.TripCodeGenerator.generateCode()
        assertTrue("Mã mặc định phải bắt đầu bằng 'TRIP-'", defaultCode.startsWith("TRIP-"))
        assertEquals("Độ dài mã mặc định phải là 11 (5 ký tự prefix + 6 ký tự ngẫu nhiên)", 11, defaultCode.length)

        // 2. Kiểm tra tiền tố tùy chỉnh
        val customCode = com.hiepnguyen.tripfinance.domain.model.TripCodeGenerator.generateCode("DN2026-")
        assertTrue("Mã tùy chỉnh phải bắt đầu bằng 'DN2026-'", customCode.startsWith("DN2026-"))
        assertEquals("Độ dài mã tùy chỉnh phải đúng prefix + 6", 13, customCode.length)

        // 3. Kiểm tra tập ký tự cho phép (Base32 không gây nhầm lẫn 0/O, 1/I)
        val randomPart = defaultCode.removePrefix("TRIP-")
        assertEquals(6, randomPart.length)
        for (char in randomPart) {
            assertTrue("Ký tự '$char' phải nằm trong tập ký tự an toàn", char in allowedChars)
            assertFalse("Không được chứa số 0 dễ nhầm lẫn", char == '0')
            assertFalse("Không được chứa chữ O dễ nhầm lẫn", char == 'O')
            assertFalse("Không được chứa số 1 dễ nhầm lẫn", char == '1')
            assertFalse("Không được chứa chữ I dễ nhầm lẫn", char == 'I')
        }

        // 4. Kiểm tra tính ngẫu nhiên và không trùng lặp (High Entropy Uniqueness: 1.000 mã khác nhau đôi một)
        val generatedCodes = HashSet<String>()
        val count = 1000
        for (i in 0 until count) {
            val code = com.hiepnguyen.tripfinance.domain.model.TripCodeGenerator.generateCode("T-")
            assertTrue("Mã sinh ra phải duy nhất, không trùng lặp", generatedCodes.add(code))
        }
        assertEquals(count, generatedCodes.size)
    }

    @Test
    fun `test FinancialInputValidator comprehensive parsing rules and limits`() {
        // --- 1. Tiền tệ VND ---
        // Chuỗi rỗng -> Báo lỗi
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("", "VND") is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("   ", "VND") is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)

        // Số nguyên hợp lệ
        val v1 = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("50000", "VND")
        assertTrue(v1 is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Success)
        assertEquals(50000.0, (v1 as com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Success).amount, 0.001)
        assertTrue(v1.isWholeNumber)

        // Phân cách hàng nghìn bằng khoảng trắng chuẩn kiểu Pháp: 1 500 -> 1500; 25 450 -> 25450; 1 500 000 -> 1500000
        val v2 = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("1 500", "VND")
        assertEquals(1500.0, (v2 as com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Success).amount, 0.001)

        val v3 = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("25 450", "VND")
        assertEquals(25450.0, (v3 as com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Success).amount, 0.001)

        val v4 = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("1 500 000", "VND")
        assertEquals(1500000.0, (v4 as com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Success).amount, 0.001)

        // Hỗ trợ cả khoảng trắng không ngắt dòng (NBSP \u00A0 và NNBSP \u202F) khi dán số kiểu Pháp
        val vNbsp = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("1\u00A0500\u202F000", "VND")
        assertEquals(1500000.0, (vNbsp as com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Success).amount, 0.001)

        // Chặn hoàn toàn dấu chấm và dấu phẩy trong VND
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("1.500", "VND") is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("1.500.000", "VND") is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("1,500", "VND") is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("1,500,000", "VND") is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("1.5", "VND") is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("1,5", "VND") is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("1 500 000,50", "VND") is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)

        // Chặn ký tự chữ hoặc ký hiệu lạ trong VND: 50k, 100k, 100$, 50a
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("50k", "VND") is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("abc", "VND") is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)

        // Chặn số tiền <= 0
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("0", "VND") is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("-50000", "VND") is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)

        // Chặn vượt hạn mức trần 100 tỷ VND
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("100000000001", "VND") is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)

        // --- 2. Ngoại tệ (USD, EUR,...) theo chuẩn kiểu Pháp ---
        // Chỉ chấp nhận dấu phẩy cho phần thập phân và khoảng trắng cho hàng nghìn
        val usd1 = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("12,50", "USD")
        assertTrue(usd1 is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Success)
        assertEquals(12.50, (usd1 as com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Success).amount, 0.001)
        assertFalse(usd1.isWholeNumber)

        val usdGrouped = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("1 500,50", "USD")
        assertTrue(usdGrouped is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Success)
        assertEquals(1500.50, (usdGrouped as com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Success).amount, 0.001)

        val usd2 = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("100", "USD")
        assertTrue(usd2 is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Success)
        assertTrue((usd2 as com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Success).isWholeNumber)

        // Ngoại tệ với dấu chấm bị từ chối theo quy tắc chỉ dùng dấu phẩy
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("12.50", "USD") is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("1.500,50", "EUR") is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)

        val eur1 = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("12,50", "EUR")
        assertEquals(12.50, (eur1 as com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Success).amount, 0.001)

        // --- 3. Tỷ giá quy đổi (parseRate) ---
        // Cùng đồng tiền với đồng tiền gốc (VND) -> luôn trả về 1.0
        val rBase = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseRate("bất kỳ", "VND", "VND")
        assertTrue(rBase is com.hiepnguyen.tripfinance.domain.model.RateValidationResult.Success)
        assertEquals(1.0, (rBase as com.hiepnguyen.tripfinance.domain.model.RateValidationResult.Success).rate, 0.001)

        // Tỷ giá chuẩn (số nguyên, phân cách hàng nghìn bằng khoảng trắng, thập phân bằng dấu phẩy)
        val rUsd = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseRate("25450", "USD", "VND")
        assertTrue(rUsd is com.hiepnguyen.tripfinance.domain.model.RateValidationResult.Success)
        assertEquals(25450.0, (rUsd as com.hiepnguyen.tripfinance.domain.model.RateValidationResult.Success).rate, 0.001)

        val rUsdGrouping = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseRate("25 450", "USD", "VND")
        assertEquals(25450.0, (rUsdGrouping as com.hiepnguyen.tripfinance.domain.model.RateValidationResult.Success).rate, 0.001)

        val rCommaDecimal = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseRate("1,085", "EUR", "USD")
        assertEquals(1.085, (rCommaDecimal as com.hiepnguyen.tripfinance.domain.model.RateValidationResult.Success).rate, 0.00001)

        val rSmallDecimal = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseRate("0,0000392", "VND", "USD")
        assertEquals(0.0000392, (rSmallDecimal as com.hiepnguyen.tripfinance.domain.model.RateValidationResult.Success).rate, 0.00000001)

        // Chặn dấu chấm trong tỷ giá (tránh nhầm 1.085 thành 1085)
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseRate("25.450", "USD", "VND") is com.hiepnguyen.tripfinance.domain.model.RateValidationResult.Error)
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseRate("1.08", "EUR", "USD") is com.hiepnguyen.tripfinance.domain.model.RateValidationResult.Error)

        // Chặn chữ cái "abc" trong tỷ giá
        val rBad = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseRate("abc", "USD", "VND")
        assertTrue(rBad is com.hiepnguyen.tripfinance.domain.model.RateValidationResult.Error)

        // Chặn tỷ giá <= 0 hoặc rỗng
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseRate("", "USD", "VND") is com.hiepnguyen.tripfinance.domain.model.RateValidationResult.Error)
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseRate("0", "USD", "VND") is com.hiepnguyen.tripfinance.domain.model.RateValidationResult.Error)
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseRate("-25000", "USD", "VND") is com.hiepnguyen.tripfinance.domain.model.RateValidationResult.Error)

        // parseNonNegativeDecimal cho tỷ lệ % (chỉ chấp nhận dấu phẩy)
        assertEquals(33.33, com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseNonNegativeDecimal("33,33")!!, 0.0001)
        assertEquals(0.0, com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseNonNegativeDecimal("0")!!, 0.0001)
        assertNull(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseNonNegativeDecimal("33.33"))
        assertNull(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseNonNegativeDecimal("-5"))

        // --- 4. Quy đổi an toàn (convertToVnd / convertToBase) ---
        assertEquals(254500L, com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.convertToVnd(10.0, 25450.0))
        assertEquals(318125L, com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.convertToVnd(12.50, 25450.0))
        assertEquals(0L, com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.convertToVnd(0.0, 25450.0))
        assertEquals(0L, com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.convertToVnd(-10.0, 25450.0))
        assertEquals(0L, com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.convertToVnd(Double.NaN, 25450.0))
        assertEquals(0L, com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.convertToVnd(10.0, Double.POSITIVE_INFINITY))
    }

    @Test
    fun `test generateXlsxReport produces valid workbook with 5 sheets and zero bank details`() {
        val hiep = createMember("member_hiep", "Nguyễn Hồng Hiệp", "ADMIN")
        val mai = createMember("member_mai", "Trần Tuyết Mai", "TREASURER")
        val trip = com.hiepnguyen.tripfinance.data.entity.TripEntity(
            id = "trip_test",
            title = "=HYPERLINK(\"http://evil.com\", \"Đoàn Đà Nẵng\")",
            description = "Công tác",
            joinCode = "DN2026",
            startDate = 1000L,
            endDate = 2000L
        )
        val expense = com.hiepnguyen.tripfinance.data.entity.ExpenseEntity(
            id = "exp_1",
            tripId = "trip_test",
            title = "Ăn tối",
            category = "FOOD",
            payerType = "MEMBER",
            payerMemberId = "member_hiep",
            totalAmount = 500000.0,
            currency = "VND",
            exchangeRate = 1.0,
            convertedTotalAmount = 500000L,
            splitType = "EQUAL",
            note = "Ăn hải sản",
            timestamp = 1500L,
            createdMemberId = "member_hiep"
        )
        val fund = com.hiepnguyen.tripfinance.data.entity.FundContributionEntity(
            id = "fund_1",
            tripId = "trip_test",
            memberId = "member_mai",
            amount = 1000000L,
            currency = "VND",
            exchangeRate = 1.0,
            convertedAmount = 1000000L,
            note = "Đợt 1",
            timestamp = 1200L,
            recordedByMemberId = "member_hiep"
        )
        val summary = com.hiepnguyen.tripfinance.domain.model.FinancialSummary(
            totalExpenses = 500000L,
            personalPaidExpenses = 500000L,
            fundPaidExpenses = 0L,
            totalFundCollected = 1000000L,
            remainingFund = 1000000L,
            isBalanced = true,
            balanceDiscrepancy = 0L
        )
        val statusHiep = MemberFinancialStatus(hiep, 500000L, 500000L, 0L, 250000L, 250000L, BalanceStatus.RECEIVE)
        val statusMai = MemberFinancialStatus(mai, 1000000L, 0L, 1000000L, 250000L, -250000L, BalanceStatus.PAY)
        val transfer = com.hiepnguyen.tripfinance.domain.model.SettlementTransfer(
            id = "tf-hiep-mai",
            fromMember = mai,
            toMember = hiep,
            amount = 250000L,
            transferNote = "Trần Tuyết Mai chuyển cho Nguyễn Hồng Hiệp"
        )

        val baos = java.io.ByteArrayOutputStream()
        com.hiepnguyen.tripfinance.domain.export.ReportGenerator.generateXlsxReport(
            outputStream = baos,
            trip = trip,
            members = listOf(hiep, mai),
            summary = summary,
            statuses = listOf(statusHiep, statusMai),
            settlementTransfers = listOf(transfer),
            expenses = listOf(expense),
            funds = listOf(fund)
        )

        val bytes = baos.toByteArray()
        assertTrue("File XLSX phải có dung lượng lớn hơn 0", bytes.isNotEmpty())

        val entries = mutableMapOf<String, String>()
        var firstEntryName: String? = null
        java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (firstEntryName == null) firstEntryName = entry.name
                val content = zis.bufferedReader(Charsets.UTF_8).readText()
                entries[entry.name] = content
                entry = zis.nextEntry
            }
        }

        // 1. [Content_Types].xml phải là phần tử đầu tiên
        assertEquals("[Content_Types].xml", firstEntryName)

        // 2. Phải có đủ 5 sheet
        assertTrue(entries.containsKey("xl/worksheets/sheet1.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet2.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet3.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet4.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet5.xml"))

        // 3. Tên 5 sheet trong workbook.xml
        val wbXml = entries["xl/workbook.xml"] ?: ""
        assertTrue(wbXml.contains("name=\"Tổng quan\""))
        assertTrue(wbXml.contains("name=\"Chi tiêu\""))
        assertTrue(wbXml.contains("name=\"Theo thành viên\""))
        assertTrue(wbXml.contains("name=\"Quỹ chung\""))
        assertTrue(wbXml.contains("name=\"Gợi ý chuyển khoản\""))

        // 4. Tuyệt đối không chứa số tài khoản, tên ngân hàng trong toàn bộ file
        val allContent = entries.values.joinToString("\n")
        assertFalse("Không được chứa tên ngân hàng", allContent.contains("Bank Nguyễn Hồng Hiệp"))
        assertFalse("Không được chứa số tài khoản", allContent.contains("123456789"))

        // 5. Chống formula injection: chuỗi bắt đầu bằng '=' được vô hiệu hóa bằng dấu nháy đơn
        assertTrue(
            "Tiêu đề chứa công thức phải có tiền tố dấu nháy đơn (hoặc &apos; trong XML thô)",
            allContent.contains("'=HYPERLINK") || allContent.contains("&apos;=HYPERLINK")
        )

        // 6. Số liệu khớp
        val sheet1Xml = entries["xl/worksheets/sheet1.xml"] ?: ""
        assertTrue("Sheet 1 phải chứa tổng chi tiêu 500000", sheet1Xml.contains("<v>500000</v>"))
        assertTrue("Sheet 1 phải chứa tổng quỹ 1000000", sheet1Xml.contains("<v>1000000</v>"))
    }

    @Test
    fun `test BackupCryptoUtils PBKDF2 iterations configuration meets 600_000 OWASP standard`() {
        // Xác nhận hằng số số vòng lặp PBKDF2 chuẩn OWASP là 600.000 vòng
        assertEquals(
            "Số vòng lặp PBKDF2 tiêu chuẩn OWASP phải là 600.000 vòng",
            600_000,
            com.hiepnguyen.tripfinance.data.backup.BackupCryptoUtils.OWASP_RECOMMENDED_ITERATIONS
        )

        // Xác nhận ngưỡng kiểm soát an toàn chống DoS CPU
        assertEquals(1_000, com.hiepnguyen.tripfinance.data.backup.BackupCryptoUtils.MIN_ITERATIONS)
        assertEquals(1_000_000, com.hiepnguyen.tripfinance.data.backup.BackupCryptoUtils.MAX_ITERATIONS)
    }

    @Test
    fun `test domain models and entities have zero bank or QR fields`() {
        val memberFields = TripMemberEntity::class.java.declaredFields.map { it.name }
        assertFalse("TripMemberEntity không được chứa bankName", memberFields.contains("bankName"))
        assertFalse("TripMemberEntity không được chứa bankAccount", memberFields.contains("bankAccount"))
        assertFalse("TripMemberEntity không được chứa bankAccountHolder", memberFields.contains("bankAccountHolder"))

        val transferFields = com.hiepnguyen.tripfinance.domain.model.SettlementTransfer::class.java.declaredFields.map { it.name }
        assertFalse("SettlementTransfer không được chứa bankName", transferFields.contains("bankName"))
        assertFalse("SettlementTransfer không được chứa bankAccount", transferFields.contains("bankAccount"))
        assertFalse("SettlementTransfer không được chứa qrUrl", transferFields.contains("qrUrl"))
    }

    @Test
    fun `test sanitizeTitleForFileName strips Vietnamese diacritics and enforces 40 char limit`() {
        // 1. Tiếng Việt có dấu: chuẩn hóa NFD, bỏ dấu giữ chữ cái
        val title1 = "Chuyến đi Hà Nội - Hạ Long"
        val sanitized1 = com.hiepnguyen.tripfinance.domain.export.PdfReportExporter.sanitizeTitleForFileName(title1)
        assertEquals("Chuyen_di_Ha_Noi___Ha_Long", sanitized1)
        assertFalse("Không được chứa ký tự có dấu", sanitized1.contains("ế") || sanitized1.contains("à") || sanitized1.contains("ạ"))

        // 2. Chữ đ và Đ
        val title2 = "Đà Nẵng Đồng Nai"
        val sanitized2 = com.hiepnguyen.tripfinance.domain.export.PdfReportExporter.sanitizeTitleForFileName(title2)
        assertEquals("Da_Nang_Dong_Nai", sanitized2)

        // 3. Giới hạn 40 ký tự
        val longTitle = "Một chuyến đi du lịch công tác rất dài và chi tiết vượt quá bốn mươi ký tự quy định"
        val sanitizedLong = com.hiepnguyen.tripfinance.domain.export.PdfReportExporter.sanitizeTitleForFileName(longTitle)
        assertTrue("Độ dài phải <= 40 ký tự", sanitizedLong.length <= 40)
        assertEquals(40, sanitizedLong.length)

        // 4. Null hoặc rỗng -> "Trip"
        assertEquals("Trip", com.hiepnguyen.tripfinance.domain.export.PdfReportExporter.sanitizeTitleForFileName(null))
        assertEquals("Trip", com.hiepnguyen.tripfinance.domain.export.PdfReportExporter.sanitizeTitleForFileName(""))
        assertEquals("Trip", com.hiepnguyen.tripfinance.domain.export.PdfReportExporter.sanitizeTitleForFileName("   "))
    }

    @Test
    fun `test currency rounding rules - zero decimals for VND THB JPY CNY KRW and two decimals for others`() {
        // 1. SupportedCurrencies metadata & roundAmountForCurrency
        val zeroDecimalCodes = listOf("VND", "THB", "JPY", "CNY", "KRW", "thb", "cny")
        for (code in zeroDecimalCodes) {
            assertTrue("$code must be zero-decimal", com.hiepnguyen.tripfinance.domain.model.SupportedCurrencies.isZeroDecimalCurrency(code))
            assertEquals(0, com.hiepnguyen.tripfinance.domain.model.SupportedCurrencies.getDecimalPlaces(code))
            assertEquals(1235.0, com.hiepnguyen.tripfinance.domain.model.SupportedCurrencies.roundAmountForCurrency(1234.5, code), 0.0001)
            assertEquals(1234.0, com.hiepnguyen.tripfinance.domain.model.SupportedCurrencies.roundAmountForCurrency(1234.4, code), 0.0001)
        }

        val twoDecimalCodes = listOf("USD", "EUR", "GBP", "SGD", "AUD", "CHF", "usd")
        for (code in twoDecimalCodes) {
            assertFalse("$code must use 2 decimals", com.hiepnguyen.tripfinance.domain.model.SupportedCurrencies.isZeroDecimalCurrency(code))
            assertEquals(2, com.hiepnguyen.tripfinance.domain.model.SupportedCurrencies.getDecimalPlaces(code))
            assertEquals(12.35, com.hiepnguyen.tripfinance.domain.model.SupportedCurrencies.roundAmountForCurrency(12.345, code), 0.0001)
            assertEquals(12.34, com.hiepnguyen.tripfinance.domain.model.SupportedCurrencies.roundAmountForCurrency(12.344, code), 0.0001)
            assertEquals(100.0, com.hiepnguyen.tripfinance.domain.model.SupportedCurrencies.roundAmountForCurrency(99.995, code), 0.0001)
        }

        // 2. FinancialInputValidator.parseAmount (quy tắc kiểu Pháp: khoảng trắng hàng nghìn, dấu phẩy thập phân)
        for (code in listOf("VND", "THB", "JPY", "CNY", "KRW")) {
            val intRes = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("1 500", code)
            assertTrue("$code should accept 1 500 as 1500", intRes is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Success)
            assertEquals(1500.0, (intRes as com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Success).amount, 0.001)

            val dotErr = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("1.500", code)
            assertTrue("$code should reject dot grouping 1.500", dotErr is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)

            val decErr = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("100,5", code)
            assertTrue("$code should reject fractional input 100,5", decErr is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)
        }

        val usdDotErr = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("12.345", "USD")
        assertTrue("USD should reject dot decimal 12.345", usdDotErr is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)

        val usdRounded = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("12,345", "USD")
        assertEquals(12.35, (usdRounded as com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Success).amount, 0.0001)

        val eurRounded = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("12,344", "EUR")
        assertEquals(12.34, (eurRounded as com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Success).amount, 0.0001)

        val tinyUsd = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("0,004", "USD")
        assertTrue("USD rounding to 0,00 must fail > 0 check", tinyUsd is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)

        // 3. NumberFormatUtils.formatCurrency(Double, String) & French helpers
        assertEquals("50 001 đ", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatCurrency(50000.5, "VND"))
        assertEquals("1 501 ฿", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatCurrency(1500.5, "THB"))
        assertEquals("¥1 235", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatCurrency(1234.5, "JPY"))
        assertEquals("2 500 ¥", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatCurrency(2500.4, "CNY"))
        assertEquals("₩1 000", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatCurrency(999.5, "KRW"))

        assertEquals("$12,35", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatCurrency(12.345, "USD"))
        assertEquals("$1 234,5", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatCurrency(1234.5, "USD"))
        assertEquals("€12,34", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatCurrency(12.344, "EUR"))
        assertEquals("£99,99", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatCurrency(99.994, "GBP"))
        assertEquals("S$100", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatCurrency(99.995, "SGD"))
        assertEquals("A$10,56", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatCurrency(10.555, "AUD"))
        assertEquals("45,68 CHF", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatCurrency(45.675, "CHF"))

        // NumberFormatUtils French rate, editable, and fixed decimal helpers
        assertEquals("25 450", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatRate(25450.0))
        assertEquals("1,6", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatRate(1.6))
        assertEquals("1 085,25", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatRate(1085.25))
        assertEquals("25450", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatEditableDecimal(25450.0))
        assertEquals("12,5", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatEditableDecimal(12.50))
        assertEquals("33,3", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatFixedDecimal(33.33, 1))
        assertEquals("100,0", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatFixedDecimal(100.0, 1))
    }

    @Test
    fun `test generateXlsxReport applies integer vs 2-decimal rounding per currency on Expenses sheet`() {
        val hiep = createMember("member_hiep", "Nguyễn Hồng Hiệp", "ADMIN")
        val trip = com.hiepnguyen.tripfinance.data.entity.TripEntity(
            id = "trip_curr",
            title = "Currency Rounding Trip",
            description = "Test",
            joinCode = "CR2026",
            startDate = 1000L,
            endDate = 2000L
        )

        fun makeExp(id: String, curr: String, amount: Double, ts: Long) = com.hiepnguyen.tripfinance.data.entity.ExpenseEntity(
            id = id,
            tripId = "trip_curr",
            title = "Chi $curr",
            category = "FOOD",
            payerType = "MEMBER",
            payerMemberId = "member_hiep",
            totalAmount = amount,
            currency = curr,
            exchangeRate = 1.0,
            convertedTotalAmount = 1000L,
            splitType = "EQUAL",
            note = "",
            timestamp = ts,
            createdMemberId = "member_hiep"
        )

        val expenses = listOf(
            makeExp("e_thb", "THB", 1500.6, 100L),
            makeExp("e_cny", "CNY", 2500.4, 200L),
            makeExp("e_jpy", "JPY", 1234.5, 300L),
            makeExp("e_krw", "KRW", 999.5, 400L),
            makeExp("e_usd", "USD", 12.345, 500L),
            makeExp("e_eur", "EUR", 99.994, 600L)
        )

        val baos = java.io.ByteArrayOutputStream()
        com.hiepnguyen.tripfinance.domain.export.ReportGenerator.generateXlsxReport(
            outputStream = baos,
            trip = trip,
            members = listOf(hiep),
            summary = com.hiepnguyen.tripfinance.domain.model.FinancialSummary(totalExpenses = 6000L, personalPaidExpenses = 6000L, isBalanced = true),
            statuses = listOf(MemberFinancialStatus(hiep, 6000L, 6000L, 0L, 6000L, 0L, BalanceStatus.BALANCED)),
            settlementTransfers = emptyList(),
            expenses = expenses,
            funds = emptyList()
        )

        var sheet2Xml = ""
        java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(baos.toByteArray())).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "xl/worksheets/sheet2.xml") {
                    sheet2Xml = zis.bufferedReader(Charsets.UTF_8).readText()
                    break
                }
                entry = zis.nextEntry
            }
        }

        // Zero-decimal currencies exported as integer style s="2"
        assertTrue(sheet2Xml.contains("""s="2"><v>1501</v>"""))
        assertTrue(sheet2Xml.contains("""s="2"><v>2500</v>"""))
        assertTrue(sheet2Xml.contains("""s="2"><v>1235</v>"""))
        assertTrue(sheet2Xml.contains("""s="2"><v>1000</v>"""))

        // Other currencies exported rounded to 2 decimal places with style s="3"
        assertTrue(sheet2Xml.contains("""s="3"><v>12.35</v>"""))
        assertTrue(sheet2Xml.contains("""s="3"><v>99.99</v>"""))
    }

    @Test
    fun `test equal split guarantees max diff 1 minor unit across zero-decimal and 2-decimal currencies`() {
        val amounts = listOf(1000L, 100L, 10L, 1L, 1001L, 9999L, 7L)
        val counts = listOf(2, 3, 4, 6, 7, 11)
        for (total in amounts) {
            for (n in counts) {
                val ids = (1..n).map { "m_$it" }
                for (primaryId in ids) {
                    val splitList = com.hiepnguyen.tripfinance.domain.engine.SplitCalculator.calculateEqualSplit(total, ids, primaryMemberId = primaryId)
                    assertEquals(n, splitList.size)
                    val vals = splitList.map { it.second }
                    assertEquals("Exact sum required for $total / $n", total, vals.sum())
                    val maxVal = vals.maxOrNull() ?: 0L
                    val minVal = vals.minOrNull() ?: 0L
                    assertTrue("Diff ($maxVal - $minVal) must be <= 1 for $total / $n", maxVal - minVal <= 1L)
                }
            }
        }
    }

    @Test
    fun `test equal split Double overload respects zero-decimal vs 2-decimal rounding and max diff`() {
        val ids3 = listOf("a", "b", "c")
        val ids7 = (1..7).map { "m_$it" }

        // 2-decimal currencies: 10.00 / 3 -> 3.34, 3.33, 3.33 (diff <= 0.01)
        for (curr in listOf("USD", "EUR", "SGD", "GBP", "AUD", "CHF")) {
            val res3 = com.hiepnguyen.tripfinance.domain.engine.SplitCalculator.calculateEqualSplit(10.00, ids3, curr).toMap()
            assertEquals(10.00, res3.values.sum(), 0.0001)
            val max3 = res3.values.maxOrNull()!!
            val min3 = res3.values.minOrNull()!!
            assertTrue("$curr 10.00/3 diff must be <= 0.01 (was ${max3 - min3})", kotlin.math.abs((max3 - min3) - 0.01) <= 0.0001 || max3 == min3)
            assertEquals(3.34, res3["a"]!!, 0.0001)
            assertEquals(3.33, res3["b"]!!, 0.0001)
            assertEquals(3.33, res3["c"]!!, 0.0001)

            val res7 = com.hiepnguyen.tripfinance.domain.engine.SplitCalculator.calculateEqualSplit(100.00, ids7, curr).toMap()
            assertEquals(100.00, res7.values.sum(), 0.0001)
            assertTrue((res7.values.maxOrNull()!! - res7.values.minOrNull()!!) <= 0.010001)
            // Every share must have at most 2 decimals
            res7.values.forEach { share: Double ->
                val cents = java.math.BigDecimal.valueOf(share).movePointRight(2)
                assertEquals(0, cents.remainder(java.math.BigDecimal.ONE).compareTo(java.math.BigDecimal.ZERO))
            }
        }

        // Zero-decimal currencies: 1000 / 7 -> 143 x 6 + 142 x 1 (diff <= 1)
        for (curr in listOf("VND", "THB", "JPY", "CNY", "KRW")) {
            val res7 = com.hiepnguyen.tripfinance.domain.engine.SplitCalculator.calculateEqualSplit(1000.0, ids7, curr).toMap()
            assertEquals(1000.0, res7.values.sum(), 0.0001)
            assertTrue((res7.values.maxOrNull()!! - res7.values.minOrNull()!!) <= 1.000001)
            res7.values.forEach { share: Double ->
                assertEquals("$curr share must be integer", 0.0, share % 1.0, 0.0001)
            }
        }
    }

    @Test
    fun `test ratio split uses Hamilton largest remainder method so max diff never exceeds 1 unit on equal ratios`() {
        // 3 equal parts (33.33, 33.33, 33.33 -> sum = 99.99) over 100_000L must yield [33334, 33333, 33333]
        val equalRatio3 = listOf("m1" to 33.33, "m2" to 33.33, "m3" to 33.33)
        val (pairs1, valid1) = com.hiepnguyen.tripfinance.domain.engine.SplitCalculator.calculateRatioSplit(100_000L, equalRatio3, primaryMemberId = "m1")
        assertTrue(valid1)
        val res1 = pairs1.toMap()
        assertEquals(100_000L, res1.values.sum())
        assertEquals(1L, res1.values.maxOrNull()!! - res1.values.minOrNull()!!)
        assertEquals(33334L, res1["m1"])
        assertEquals(33333L, res1["m2"])
        assertEquals(33333L, res1["m3"])

        // 10.00 USD (1000 minor units) with [33.33, 33.33, 33.34]
        val ratio3 = listOf("m1" to 33.33, "m2" to 33.33, "m3" to 33.34)
        val (pairs2, valid2) = com.hiepnguyen.tripfinance.domain.engine.SplitCalculator.calculateRatioSplit(1000L, ratio3, primaryMemberId = "m1")
        assertTrue(valid2)
        val res2 = pairs2.toMap()
        assertEquals(1000L, res2.values.sum())
        assertTrue(res2.values.maxOrNull()!! - res2.values.minOrNull()!! <= 1L)

        // Double overload for EUR: 100.00 EUR at 33.33 / 33.33 / 33.33
        val (pairsDouble, validDouble) = com.hiepnguyen.tripfinance.domain.engine.SplitCalculator.calculateRatioSplit(100.00, equalRatio3, "EUR")
        assertTrue(validDouble)
        val resDouble = pairsDouble.toMap()
        assertEquals(100.00, resDouble.values.sum(), 0.0001)
        assertTrue((resDouble.values.maxOrNull()!! - resDouble.values.minOrNull()!!) <= 0.010001)
    }

    @Test
    fun `test currency conversion minor units formatCurrency and USD XLSX export`() {
        assertEquals(1050L, com.hiepnguyen.tripfinance.domain.model.SupportedCurrencies.toMinorUnits(10.50, "USD"))
        assertEquals(10.50, com.hiepnguyen.tripfinance.domain.model.SupportedCurrencies.fromMinorUnits(1050L, "USD"), 0.0001)
        assertEquals(1500L, com.hiepnguyen.tripfinance.domain.model.SupportedCurrencies.toMinorUnits(1500.4, "THB"))
        assertEquals(1235L, com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.convertToBaseUnits(12.345, 1.0, "USD"))
        assertEquals(1235L, com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.convertToBaseUnits(1234.5, 1.0, "JPY"))

        // NumberFormatUtils.formatCurrency(Long, String) converts 2-decimal minor units properly
        assertEquals("$3,34", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatCurrency(334L, "USD"))
        assertEquals("€10,5", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatCurrency(1050L, "EUR"))
        assertEquals("€10,55", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatCurrency(1055L, "EUR"))
        assertEquals("1 500 ฿", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatCurrency(1500L, "THB"))

        // XLSX report on USD trip exports minor units cleanly as decimal dollars (s="3")
        val a = createMember("m_a", "Alice", "ADMIN")
        val b = createMember("m_b", "Bob", "MEMBER")
        val usdTrip = com.hiepnguyen.tripfinance.data.entity.TripEntity(
            id = "trip_usd",
            title = "US Trip",
            description = "Test USD",
            joinCode = "USD2026",
            startDate = 1000L,
            endDate = 2000L,
            baseCurrency = "USD"
        )
        val exp = com.hiepnguyen.tripfinance.data.entity.ExpenseEntity(
            id = "e_usd_1",
            tripId = "trip_usd",
            title = "Dinner",
            category = "FOOD",
            payerType = "MEMBER",
            payerMemberId = "m_a",
            totalAmount = 10.00,
            currency = "USD",
            exchangeRate = 1.0,
            convertedTotalAmount = 1000L,
            splitType = "EQUAL",
            createdMemberId = "m_a"
        )
        val baos = java.io.ByteArrayOutputStream()
        com.hiepnguyen.tripfinance.domain.export.ReportGenerator.generateXlsxReport(
            outputStream = baos,
            trip = usdTrip,
            members = listOf(a, b),
            summary = com.hiepnguyen.tripfinance.domain.model.FinancialSummary(totalExpenses = 1000L, personalPaidExpenses = 1000L, isBalanced = true),
            statuses = listOf(
                MemberFinancialStatus(a, 1000L, 1000L, 0L, 500L, 500L, BalanceStatus.RECEIVE),
                MemberFinancialStatus(b, 0L, 0L, 0L, 500L, -500L, BalanceStatus.PAY)
            ),
            settlementTransfers = listOf(
                com.hiepnguyen.tripfinance.domain.model.SettlementTransfer(
                    id = "tr_usd_1",
                    fromMember = b,
                    toMember = a,
                    amount = 500L,
                    transferNote = "USD2026"
                )
            ),
            expenses = listOf(exp),
            funds = emptyList()
        )

        var sheet1Xml = ""
        var sheet5Xml = ""
        java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(baos.toByteArray())).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "xl/worksheets/sheet1.xml") sheet1Xml = zis.bufferedReader(Charsets.UTF_8).readText()
                if (entry.name == "xl/worksheets/sheet5.xml") sheet5Xml = zis.bufferedReader(Charsets.UTF_8).readText()
                entry = zis.nextEntry
            }
        }
        assertTrue("Sheet1 should contain decimal value 10 for 1000 minor units USD", sheet1Xml.contains("""s="3"><v>10</v>"""))
        assertTrue("Sheet5 should contain decimal transfer value 5 for 500 minor units USD", sheet5Xml.contains("""s="3"><v>5</v>"""))
    }

    @Test
    fun `test Indonesian Rupiah IDR currency metadata rates validation formatting and equal split`() {
        val idrInfo = com.hiepnguyen.tripfinance.domain.model.SupportedCurrencies.LIST.find { it.code == "IDR" }
        assertNotNull("IDR must be present in SupportedCurrencies.LIST", idrInfo)
        assertEquals("Rupiah Indonesia", idrInfo?.nameVi)
        assertEquals("Indonesian Rupiah", idrInfo?.nameEn)
        assertEquals("Rp", idrInfo?.symbol)

        assertTrue(com.hiepnguyen.tripfinance.domain.model.SupportedCurrencies.isZeroDecimalCurrency("IDR"))
        assertEquals(0, com.hiepnguyen.tripfinance.domain.model.SupportedCurrencies.getDecimalPlaces("IDR"))
        assertEquals(1L, com.hiepnguyen.tripfinance.domain.model.SupportedCurrencies.getMinorUnitScale("IDR"))
        assertEquals("Rp", com.hiepnguyen.tripfinance.domain.model.SupportedCurrencies.getSymbol("IDR"))

        assertEquals(1.6, com.hiepnguyen.tripfinance.domain.model.DefaultExchangeRates.getRate("IDR"), 0.0001)
        assertEquals(1.6, com.hiepnguyen.tripfinance.domain.model.DefaultExchangeRates.getDefaultRateForBase("IDR", "VND"), 0.0001)

        val vndTripRates = com.hiepnguyen.tripfinance.domain.model.DefaultExchangeRates.getDefaultRatesForBase("VND", "trip_vnd")
        val idrToVnd = vndTripRates.find { it.currencyCode == "IDR" }
        assertNotNull("VND trip default rates must include IDR", idrToVnd)
        assertEquals(1.6, idrToVnd!!.rateToBase, 0.0001)

        val idrTripRates = com.hiepnguyen.tripfinance.domain.model.DefaultExchangeRates.getDefaultRatesForBase("IDR", "trip_idr")
        assertTrue("IDR trip default rates must exclude IDR itself", idrTripRates.none { it.currencyCode == "IDR" })
        val usdToIdr = idrTripRates.find { it.currencyCode == "USD" }
        assertNotNull("IDR trip default rates must include USD", usdToIdr)
        assertTrue("1 USD in IDR should be > 10,000", usdToIdr!!.rateToBase > 10_000.0)

        val validParsed = com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("150 000", "IDR")
        assertTrue(validParsed is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Success)
        assertEquals(150_000.0, (validParsed as com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Success).amount, 0.0001)

        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("150.000", "IDR") is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("150,5", "IDR") is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)
        assertTrue(com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator.parseAmount("150.5", "IDR") is com.hiepnguyen.tripfinance.domain.model.AmountValidationResult.Error)

        assertEquals("Rp 150 000", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatCurrency(150_000L, "IDR"))
        assertEquals("Rp 150 001", com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils.formatCurrency(150_000.6, "IDR"))

        val splitRes = com.hiepnguyen.tripfinance.domain.engine.SplitCalculator.calculateEqualSplit(
            100_000.0,
            listOf("a", "b", "c"),
            "IDR"
        ).toMap()
        assertEquals(100_000.0, splitRes.values.sum(), 0.0001)
        assertTrue((splitRes.values.maxOrNull()!! - splitRes.values.minOrNull()!!) <= 1.000001)
        splitRes.values.forEach { share ->
            assertEquals("IDR share must be whole unit", 0.0, share % 1.0, 0.0001)
        }
    }
}




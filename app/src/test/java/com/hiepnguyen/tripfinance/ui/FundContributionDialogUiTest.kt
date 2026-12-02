package com.hiepnguyen.tripfinance.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.hiepnguyen.tripfinance.data.entity.TripMemberEntity
import com.hiepnguyen.tripfinance.ui.locale.AppLanguage
import com.hiepnguyen.tripfinance.ui.screens.AddFundContributionDialog
import com.hiepnguyen.tripfinance.ui.theme.TripFinanceTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FundContributionDialogUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun buildMembers(count: Int): List<TripMemberEntity> {
        val sampleNames = listOf(
            "Nguyễn Văn An",
            "Trần Thị Bình",
            "Lê Hoàng Cường",
            "Phạm Minh Dũng",
            "Hoàng Thu Hà",
            "Vũ Quốc Khánh",
            "Đỗ Thanh Lan",
            "Bùi Đức Minh",
            "Ngô Hải Nam",
            "Đặng Văn Kiên",
            "Dương Ngọc Mai",
            "Lý Gia Huy"
        )
        return (1..count).map { index ->
            val fullName = sampleNames.getOrElse(index - 1) { "Thành Viên Số $index" }
            TripMemberEntity(
                id = "m$index",
                tripId = "trip_1",
                userId = "u$index",
                name = fullName,
                role = if (index == 1) "ADMIN" else "MEMBER"
            )
        }
    }

    @Test
    fun addFundContributionDialog_wrapsAndDisplaysAllMembersFullNames_andAllowsSelectingBeyondSixth() {
        val members = buildMembers(10)
        var savedMemberId: String? = null
        var savedAmount: Long? = null

        composeTestRule.setContent {
            TripFinanceTheme(darkTheme = false) {
                Box(
                    modifier = Modifier
                        .width(320.dp)
                        .fillMaxHeight()
                ) {
                    AddFundContributionDialog(
                        members = members,
                        baseCurrency = "VND",
                        lang = AppLanguage.VI,
                        onDismiss = {},
                        onSave = { memberId, amount, _, _, _ ->
                            savedMemberId = memberId
                            savedAmount = amount
                        }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()

        val selectorBounds = composeTestRule
            .onNodeWithTag("fund_member_selector")
            .fetchSemanticsNode()
            .boundsInRoot

        val rowTopPositions = mutableSetOf<Int>()
        members.forEach { member ->
            val chipNode = composeTestRule.onNodeWithTag("fund_member_chip_${member.id}")
            chipNode.performScrollTo()
            chipNode.assertExists()
            // Full name must be displayed, not truncated to only last word
            composeTestRule.onNodeWithText(member.name, useUnmergedTree = true).assertExists()

            val chipBounds = chipNode.fetchSemanticsNode().boundsInRoot
            assertTrue(
                "Chip for ${member.name} exceeded selector right bound: chipRight=${chipBounds.right}, selectorRight=${selectorBounds.right}",
                chipBounds.right <= selectorBounds.right + 1f
            )
            rowTopPositions.add(chipBounds.top.toInt())
        }

        // Must wrap onto multiple lines when there are 10 members
        assertTrue(
            "Expected member chips to wrap across multiple rows, got ${rowTopPositions.size} row(s)",
            rowTopPositions.size > 1
        )

        // Select the 10th member (well past the old 5-member cutoff) and save contribution
        composeTestRule.onNodeWithTag("fund_member_chip_m10")
            .performScrollTo()
            .performClick()

        composeTestRule.onNodeWithTag("fund_amount_input")
            .performScrollTo()
            .performTextInput("500000")

        composeTestRule.onNodeWithTag("save_fund_button")
            .performClick()

        assertEquals("m10", savedMemberId)
        assertEquals(500000L, savedAmount)
    }

    @Test
    fun addFundContributionDialog_supportsLargeGroupOfEighteenMembersViaScrolling() {
        val members = buildMembers(18)
        var savedMemberId: String? = null
        var savedAmount: Long? = null

        composeTestRule.setContent {
            TripFinanceTheme(darkTheme = false) {
                Box(
                    modifier = Modifier
                        .width(320.dp)
                        .fillMaxHeight()
                ) {
                    AddFundContributionDialog(
                        members = members,
                        baseCurrency = "USD",
                        lang = AppLanguage.EN,
                        onDismiss = {},
                        onSave = { memberId, amount, _, _, _ ->
                            savedMemberId = memberId
                            savedAmount = amount
                        }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()

        // Scroll to and select member #18
        composeTestRule.onNodeWithTag("fund_member_chip_m18")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        composeTestRule.onNodeWithText("Thành Viên Số 18", useUnmergedTree = true).assertExists()

        // Scroll to amount input: dot decimal must be rejected under French convention
        composeTestRule.onNodeWithTag("fund_amount_input")
            .performScrollTo()
            .performTextInput("25.50")

        composeTestRule.onNodeWithTag("save_fund_button")
            .assertIsNotEnabled()

        // Replace with French comma decimal 25,50 -> 2550 minor units
        composeTestRule.onNodeWithTag("fund_amount_input")
            .performTextReplacement("25,50")

        composeTestRule.onNodeWithTag("save_fund_button")
            .assertIsEnabled()
            .performClick()

        assertEquals("m18", savedMemberId)
        assertEquals(2550L, savedAmount)
    }
}

package com.hiepnguyen.tripfinance.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.hiepnguyen.tripfinance.data.entity.TripMemberEntity
import com.hiepnguyen.tripfinance.ui.locale.AppLanguage
import com.hiepnguyen.tripfinance.ui.locale.AppStrings
import com.hiepnguyen.tripfinance.ui.locale.LocalAppLanguage
import com.hiepnguyen.tripfinance.domain.model.FinancialInputValidator
import com.hiepnguyen.tripfinance.domain.model.AmountValidationResult
import com.hiepnguyen.tripfinance.domain.model.SupportedCurrencies
import com.hiepnguyen.tripfinance.ui.components.NumberFormatUtils
import com.hiepnguyen.tripfinance.ui.theme.*
import com.hiepnguyen.tripfinance.ui.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FundScreen(
    uiState: UiState,
    onOpenAddFund: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val isSettled = uiState.currentTrip?.isSettled == true
    val canAddFund = !isSettled && (uiState.currentMember?.role == "ADMIN" || uiState.currentMember?.role == "TREASURER")
    val tripCurrency = uiState.currentTrip?.baseCurrency ?: "VND"

    Scaffold(
        floatingActionButton = {
            if (canAddFund) {
                FloatingActionButton(
                    onClick = onOpenAddFund,
                    containerColor = AmberTertiary,
                    contentColor = Color.White,
                    shape = CircleShape,
                    modifier = Modifier
                        .padding(bottom = 72.dp)
                        .testTag("fab_add_fund")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = AppStrings.recordFundContributionFabCd(lang))
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 90.dp)
        ) {
            if (isSettled) {
                item {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF1F5F9),
                        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = Color(0xFF64748B), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = AppStrings.tripSettledBannerFund(lang),
                                fontSize = 11.sp,
                                color = Color(0xFF475569),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Fund Overview Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = AppStrings.currentFundBalanceTitle(lang),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF64748B)
                                )
                                Text(
                                    text = NumberFormatUtils.formatCurrency(uiState.financialSummary.remainingFund, tripCurrency),
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberTertiary
                                )
                            }

                            if (isSettled) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFF1F5F9),
                                    border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Filled.Lock, contentDescription = null, tint = Color(0xFF64748B), modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(AppStrings.settledLockedBadge(lang), fontSize = 11.sp, color = Color(0xFF475569), fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else if (canAddFund) {
                                Button(
                                    onClick = onOpenAddFund,
                                    colors = ButtonDefaults.buttonColors(containerColor = AmberTertiary),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = AppStrings.contributeFundBtn(lang), modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(AppStrings.contributeFundBtn(lang), fontSize = 12.sp)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = Color(0xFFE2E8F0))
                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(AppStrings.totalCollectedLabel(lang), fontSize = 12.sp, color = Color(0xFF64748B))
                                Text(
                                    NumberFormatUtils.formatCurrency(uiState.financialSummary.totalFundCollected, tripCurrency),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldPrimary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(AppStrings.totalSpentFromFundLabel(lang), fontSize = 12.sp, color = Color(0xFF64748B))
                                Text(
                                    NumberFormatUtils.formatCurrency(uiState.financialSummary.fundPaidExpenses, tripCurrency),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DangerRed
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        val progress = if (uiState.financialSummary.totalFundCollected > 0) {
                            (uiState.financialSummary.fundPaidExpenses.toFloat() / uiState.financialSummary.totalFundCollected.toFloat()).coerceIn(0f, 1f)
                        } else 0f

                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = DangerRed,
                            trackColor = EmeraldPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = AppStrings.disbursedBudgetProgress((progress * 100).toInt(), lang),
                            fontSize = 10.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                }
            }

            // Member Contributions Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = AppStrings.fundContributionHistoryTitle(lang),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = AppStrings.contributionRoundsCount(uiState.fundContributions.size, lang),
                        fontSize = 12.sp,
                        color = Color(0xFF64748B)
                    )
                }
            }

            // Contribution List
            if (uiState.fundContributions.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Filled.Savings, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(40.dp))
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(AppStrings.noContributionsYet(lang), fontWeight = FontWeight.Bold, color = Color(0xFF64748B))
                            Text(AppStrings.tapContributeHint(lang), fontSize = 11.sp, color = Color(0xFF94A3B8))
                        }
                    }
                }
            } else {
                items(uiState.fundContributions, key = { it.id }) { item ->
                    val contributor = uiState.members.find { it.id == item.memberId }
                    val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(AmberTertiaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.Savings,
                                        contentDescription = null,
                                        tint = AmberOnTertiaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = contributor?.name ?: AppStrings.memberDefaultContributor(lang),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (item.note.isNotBlank()) item.note else AppStrings.defaultContributionNote(lang),
                                        fontSize = 12.sp,
                                        color = Color(0xFF64748B)
                                    )
                                    Text(
                                        text = dateFormat.format(Date(item.timestamp)),
                                        fontSize = 10.sp,
                                        color = Color(0xFF94A3B8)
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "+${NumberFormatUtils.formatCurrency(item.convertedAmount, tripCurrency)}",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldPrimary
                                )
                                if (item.currency != tripCurrency) {
                                    Text(
                                        text = NumberFormatUtils.formatCurrency(item.amount, item.currency),
                                        fontSize = 11.sp,
                                        color = Color(0xFF64748B)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddFundContributionDialog(
    members: List<TripMemberEntity>,
    baseCurrency: String = "VND",
    lang: AppLanguage = LocalAppLanguage.current,
    onDismiss: () -> Unit,
    onSave: (memberId: String, amount: Long, currency: String, exchangeRate: Double, note: String) -> Unit
) {
    var selectedMemberId by remember { mutableStateOf(members.firstOrNull()?.id ?: "") }
    LaunchedEffect(members) {
        if (members.none { it.id == selectedMemberId }) {
            selectedMemberId = members.firstOrNull()?.id ?: ""
        }
    }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf(AppStrings.defaultRoundOneNote(lang)) }

    val amountValidation = FinancialInputValidator.parseAmount(amountText, baseCurrency)
    val parsedMajorAmount = (amountValidation as? AmountValidationResult.Success)?.amount ?: 0.0
    val parsedAmount = SupportedCurrencies.toMinorUnits(parsedMajorAmount, baseCurrency)
    val isAmountValid = amountValidation is AmountValidationResult.Success && parsedAmount > 0L
    val isValid = selectedMemberId.isNotBlank() && isAmountValid

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val safeDismiss = {
        focusManager.clearFocus()
        keyboardController?.hide()
        onDismiss()
    }

    BackHandler { safeDismiss() }

    AlertDialog(
        onDismissRequest = safeDismiss,
        properties = DialogProperties(decorFitsSystemWindows = true),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Savings, contentDescription = null, tint = AmberTertiary, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(AppStrings.recordFundContributionHeader(lang), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .testTag("fund_dialog_scroll_column"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(AppStrings.contributingMemberLabel(lang), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fund_member_selector"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    members.forEach { m ->
                        val isSelected = selectedMemberId == m.id
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedMemberId = m.id },
                            leadingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            label = {
                                Text(
                                    text = m.name,
                                    fontSize = 12.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberTertiaryContainer,
                                selectedLabelColor = AmberOnTertiaryContainer,
                                selectedLeadingIconColor = AmberOnTertiaryContainer
                            ),
                            modifier = Modifier.testTag("fund_member_chip_${m.id}")
                        )
                    }
                }

                val isZeroDecimalBase = SupportedCurrencies.isZeroDecimalCurrency(baseCurrency)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { if (it.all { c -> c.isDigit() || c == '.' || c == ',' || c == ' ' || c == '\u00A0' || c == '\u202F' }) amountText = it },
                    isError = amountText.isNotEmpty() && !isAmountValid,
                    supportingText = {
                        if (amountText.isNotEmpty() && amountValidation is AmountValidationResult.Error) {
                            Text(amountValidation.message, color = DangerRed, fontSize = 11.sp)
                        }
                    },
                    label = { Text(AppStrings.amountContributedLabel(baseCurrency, lang)) },
                    placeholder = { Text(if (isZeroDecimalBase) "0" else "0,00") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fund_amount_input")
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(AppStrings.contributionNoteHint(lang)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                    onSave(selectedMemberId, parsedAmount, baseCurrency, 1.0, note)
                    onDismiss()
                },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(containerColor = AmberTertiary),
                modifier = Modifier.testTag("save_fund_button")
            ) {
                Text(AppStrings.recordBtn(lang))
            }
        },
        dismissButton = {
            TextButton(onClick = safeDismiss) {
                Text(AppStrings.cancelFundBtn(lang))
            }
        }
    )
}


// =========================================================================
// AppStrings Localization Extensions for FundScreen
// =========================================================================

fun AppStrings.recordFundContributionFabCd(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Ghi nhận nộp quỹ" else "Record fund contribution"

fun AppStrings.tripSettledBannerFund(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Chuyến đi đã khóa sổ quyết toán. Dữ liệu quỹ đoàn được bảo vệ và không thể nộp thêm quỹ."
    else "Trip ledger is settled. Group fund data is protected and no new contributions can be recorded."

fun AppStrings.currentFundBalanceTitle(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "SỐ DƯ QUỸ ĐOÀN HIỆN TẠI" else "CURRENT GROUP FUND BALANCE"

fun AppStrings.settledLockedBadge(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Đã khóa" else "Locked"

fun AppStrings.contributeFundBtn(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Nộp Quỹ" else "Add Fund"

fun AppStrings.totalCollectedLabel(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Tổng tiền đã thu:" else "Total collected:"

fun AppStrings.totalSpentFromFundLabel(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Tổng tiền đã chi từ quỹ:" else "Total spent from fund:"

fun AppStrings.disbursedBudgetProgress(percent: Int, lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Đã giải ngân $percent% ngân sách quỹ"
    else "Disbursed $percent% of group fund"

fun AppStrings.fundContributionHistoryTitle(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Lịch Sử Đóng Góp Quỹ" else "Fund Contribution History"

fun AppStrings.contributionRoundsCount(count: Int, lang: AppLanguage) =
    if (lang == AppLanguage.VI) "$count đợt nộp" else "$count contributions"

fun AppStrings.noContributionsYet(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Chưa có thành viên nào nộp quỹ" else "No fund contributions yet"

fun AppStrings.tapContributeHint(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Nhấn 'Nộp Quỹ' để ghi nhận khoản đóng góp"
    else "Tap 'Add Fund' to record a contribution"

fun AppStrings.memberDefaultContributor(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Thành viên" else "Member"

fun AppStrings.defaultContributionNote(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Đóng quỹ đoàn" else "Group fund contribution"

fun AppStrings.defaultRoundOneNote(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Đóng quỹ đợt 1" else "Fund Round 1"

fun AppStrings.recordFundContributionHeader(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Ghi Nhận Nộp Quỹ" else "Record Fund Contribution"

fun AppStrings.contributingMemberLabel(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Thành viên đóng góp:" else "Contributing Member:"

fun AppStrings.amountContributedLabel(currency: String, lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Số tiền nộp ($currency)" else "Contribution Amount ($currency)"

fun AppStrings.contributionNoteHint(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Ghi chú nộp quỹ (VD: Đóng quỹ đợt 2)"
    else "Contribution memo (e.g., Fund Round 2)"

fun AppStrings.recordBtn(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Ghi nhận" else "Record"

fun AppStrings.cancelFundBtn(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Hủy" else "Cancel"

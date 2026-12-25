package com.hamsood.fundmanager.ui

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.hamsood.fundmanager.data.*
import com.hamsood.fundmanager.domain.PhysicalDrawProcessor
import com.hamsood.fundmanager.sms.SmsTransactionReader
import com.hamsood.fundmanager.util.PersianFormatHelper
import kotlinx.coroutines.launch
import kotlin.math.roundToLong

fun copyTextToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText(label, text)
    clipboard.setPrimaryClip(clip)
    Toast.makeText(context, "$label در حافظه کپی شد", Toast.LENGTH_SHORT).show()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen(
    dao: FundDao,
    drawProcessor: PhysicalDrawProcessor,
    smsReader: SmsTransactionReader
) {
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }
    var allFunds by remember { mutableStateOf<List<Fund>>(emptyList()) }
    var activeFund by remember { mutableStateOf<Fund?>(null) }
    var fundBankAccounts by remember { mutableStateOf<List<FundBankAccount>>(emptyList()) }
    var activeCycle by remember { mutableStateOf<Cycle?>(null) }
    var allCycles by remember { mutableStateOf<List<Cycle>>(emptyList()) }
    var members by remember { mutableStateOf<List<Member>>(emptyList()) }
    var memberAccounts by remember { mutableStateOf<List<MemberAccount>>(emptyList()) }
    var allShares by remember { mutableStateOf<List<Share>>(emptyList()) }
    var allOwnerships by remember { mutableStateOf<List<ShareOwnership>>(emptyList()) }
    var payoutRecords by remember { mutableStateOf<List<WinnerPayoutRecord>>(emptyList()) }
    var fundTransactions by remember { mutableStateOf<List<FundTransaction>>(emptyList()) }
    var showFundSwitcherDialog by remember { mutableStateOf(false) }

    suspend fun refreshAllData() {
        var funds = dao.getAllFunds()
        if (funds.isEmpty()) {
            val defaultFundId = dao.insertFund(Fund(fundName = "صندوق خانوادگی هم‌سود"))
            dao.saveSecurityConfig(AppSecurityConfig(activeFundId = defaultFundId))
            funds = dao.getAllFunds()
        }
        allFunds = funds
        val sec = dao.getSecurityConfig()
        val currentFund = funds.firstOrNull { it.fundId == sec?.activeFundId } ?: funds.first()
        activeFund = currentFund

        fundBankAccounts = dao.getBankAccountsForFund(currentFund.fundId)
        members = dao.getMembersForFund(currentFund.fundId)
        memberAccounts = dao.getAllMemberAccounts()
        allCycles = dao.getCyclesForFund(currentFund.fundId)
        allOwnerships = dao.getAllShareOwnerships()
        fundTransactions = dao.getTransactionsForFund(currentFund.fundId)
        payoutRecords = dao.getPayoutRecordsForFund(currentFund.fundId)

        val cycle = dao.getActiveCycleForFund(currentFund.fundId)
        activeCycle = cycle
        allShares = if (cycle != null) dao.getSharesByCycle(cycle.cycleId) else emptyList()
    }

    LaunchedEffect(Unit) {
        refreshAllData()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { showFundSwitcherDialog = true }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalance,
                            contentDescription = null,
                            tint = GoldAccent,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = activeFund?.fundName ?: "هم‌سود پرو",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = Color.White)
                            }
                            Text(
                                text = PersianFormatHelper.getTodayFullPersianDate(),
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showFundSwitcherDialog = true }) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = "تغییر یا ایجاد صندوق", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = EmeraldPrimary,
                    titleContentColor = Color.White
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.SpaceDashboard, contentDescription = null) },
                    label = { Text("داشبورد", fontSize = 10.sp) }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.Groups, contentDescription = null) },
                    label = { Text("اعضا و بدهی", fontSize = 10.sp) }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Rounded.Sms, contentDescription = null) },
                    label = { Text("پیامک‌ها", fontSize = 10.sp) }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Rounded.ReceiptLong, contentDescription = null) },
                    label = { Text("گردش مالی", fontSize = 10.sp) }
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    icon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                    label = { Text("تنظیمات", fontSize = 10.sp) }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(BackgroundLight)
        ) {
            val currentFund = activeFund
            if (currentFund != null) {
                when (selectedTab) {
                    0 -> ExecutiveDashboardTab(
                        fund = currentFund,
                        fundBankAccounts = fundBankAccounts,
                        activeCycle = activeCycle,
                        allShares = allShares,
                        allOwnerships = allOwnerships,
                        payoutRecords = payoutRecords,
                        fundTransactions = fundTransactions,
                        members = members,
                        dao = dao,
                        drawProcessor = drawProcessor,
                        onDataChanged = { refreshAllData() },
                        onNavigateToSettings = { selectedTab = 4 }
                    )
                    1 -> MembersAndDebtsTab(
                        fund = currentFund,
                        activeCycle = activeCycle,
                        members = members,
                        memberAccounts = memberAccounts,
                        allShares = allShares,
                        allOwnerships = allOwnerships,
                        fundTransactions = fundTransactions,
                        dao = dao,
                        onDataChanged = { refreshAllData() }
                    )
                    2 -> SmsManagerTab(
                        fund = currentFund,
                        activeCycle = activeCycle,
                        fundTransactions = fundTransactions,
                        members = members,
                        dao = dao,
                        smsReader = smsReader,
                        onDataChanged = { refreshAllData() }
                    )
                    3 -> LedgerTab(
                        fund = currentFund,
                        fundTransactions = fundTransactions,
                        members = members
                    )
                    4 -> SettingsTab(
                        dao = dao,
                        fund = currentFund,
                        fundBankAccounts = fundBankAccounts,
                        activeCycle = activeCycle,
                        allCycles = allCycles,
                        members = members,
                        memberAccounts = memberAccounts,
                        allShares = allShares,
                        allOwnerships = allOwnerships,
                        onDataChanged = { refreshAllData() }
                    )
                }
            }
        }

        if (showFundSwitcherDialog) {
            FundSwitcherDialog(
                allFunds = allFunds,
                activeFundId = activeFund?.fundId ?: 0L,
                onDismiss = { showFundSwitcherDialog = false },
                onSelectFund = { selectedId ->
                    scope.launch {
                        val sec = dao.getSecurityConfig() ?: AppSecurityConfig()
                        dao.saveSecurityConfig(sec.copy(activeFundId = selectedId))
                        showFundSwitcherDialog = false
                        refreshAllData()
                    }
                },
                onCreateNewFund = { newFundName ->
                    scope.launch {
                        val newId = dao.insertFund(Fund(fundName = newFundName))
                        val sec = dao.getSecurityConfig() ?: AppSecurityConfig()
                        dao.saveSecurityConfig(sec.copy(activeFundId = newId))
                        showFundSwitcherDialog = false
                        selectedTab = 4
                        refreshAllData()
                    }
                }
            )
        }
    }
}

@Composable
fun FundSwitcherDialog(
    allFunds: List<Fund>,
    activeFundId: Long,
    onDismiss: () -> Unit,
    onSelectFund: (Long) -> Unit,
    onCreateNewFund: (String) -> Unit
) {
    var newFundName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("مدیریت صندوق‌های متعدد") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("صندوق فعال را انتخاب کنید یا صندوق جدید بسازید:", fontSize = 12.sp, color = Color.DarkGray)
                allFunds.forEach { f ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectFund(f.fundId) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = f.fundId == activeFundId, onClick = { onSelectFund(f.fundId) })
                        Text(f.fundName, fontWeight = if (f.fundId == activeFundId) FontWeight.Bold else FontWeight.Normal)
                    }
                }
                HorizontalDivider()
                VoiceOutlinedTextField(
                    value = newFundName,
                    onValueChange = { newFundName = it },
                    label = "نام صندوق جدید (مثلاً صندوق همکاران)",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = newFundName.isNotBlank(),
                onClick = { onCreateNewFund(newFundName.trim()) }
            ) { Text("ایجاد صندوق جدید") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("بستن") }
        }
    )
}

@Composable
fun ExecutiveDashboardTab(
    fund: Fund,
    fundBankAccounts: List<FundBankAccount>,
    activeCycle: Cycle?,
    allShares: List<Share>,
    allOwnerships: List<ShareOwnership>,
    payoutRecords: List<WinnerPayoutRecord>,
    fundTransactions: List<FundTransaction>,
    members: List<Member>,
    dao: FundDao,
    drawProcessor: PhysicalDrawProcessor,
    onDataChanged: suspend () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var statusMessage by remember { mutableStateOf("") }
    var showManualSettlementDialog by remember { mutableStateOf(false) }
    var showPhysicalWinnerSelectDialog by remember { mutableStateOf(false) }

    if (activeCycle == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(64.dp))
            Spacer(modifier = Modifier.height(12.dp))
            Text("دوره فعالی برای «${fund.fundName}» تعریف نشده است", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(modifier = Modifier.height(6.dp))
            Text("از بخش تنظیمات، حساب‌های بانکی صندوق و اعضای این صندوق را ثبت کنید.", color = Color.Gray, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onNavigateToSettings,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("ورود به تنظیمات صندوق")
            }
        }
        return
    }

    val membersMap = members.associateBy { it.memberId }
    val totalSharesCount = allShares.size
    val drawnSharesCount = allShares.count { it.wonInMonth != null }
    val remainingSharesCount = totalSharesCount - drawnSharesCount
    val drawProgressRatio = if (totalSharesCount > 0) drawnSharesCount.toFloat() / totalSharesCount.toFloat() else 0f

    val totalMonthlyExpectedRial = totalSharesCount * activeCycle.shareAmountRial
    val collectedThisMonthRial = fundTransactions
        .filter { it.cycleId == activeCycle.cycleId && it.monthNumber == activeCycle.currentMonth && it.type == TransactionType.DEPOSIT }
        .sumOf { it.amountRial }
    val totalRemainingDebtThisMonthRial = (totalMonthlyExpectedRial - collectedThisMonthRial).coerceAtLeast(0L)
    val collectionRatio = if (totalMonthlyExpectedRial > 0L) (collectedThisMonthRial.toFloat() / totalMonthlyExpectedRial.toFloat()).coerceIn(0f, 1f) else 0f

    val totalFundInRial = fundTransactions.filter { it.type == TransactionType.DEPOSIT }.sumOf { it.amountRial }
    val totalFundOutRial = fundTransactions.filter { it.type == TransactionType.PAYOUT }.sumOf { it.amountRial }
    val availableCashBalanceRial = totalFundInRial - totalFundOutRial

    val cycleShareIds = allShares.map { it.shareId }.toSet()
    val cycleOwns = allOwnerships.filter { it.shareId in cycleShareIds }
    val debtorsCount = members.count { m ->
        val units = cycleOwns.filter { it.memberId == m.memberId }.sumOf { it.percentage / 100.0 }
        val exp = (units * activeCycle.shareAmountRial).roundToLong()
        val paid = fundTransactions.filter {
            it.cycleId == activeCycle.cycleId && it.monthNumber == activeCycle.currentMonth && it.memberId == m.memberId && it.type == TransactionType.DEPOSIT
        }.sumOf { it.amountRial }
        exp > 0L && paid < exp
    }

    val pendingPayouts = payoutRecords.filter { it.transferStatus == PayoutTransferStatus.PENDING_TRANSFER }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(EmeraldDark, EmeraldPrimary)))
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "دوره ${PersianFormatHelper.toPersianDigits(activeCycle.cycleNumber.toString())} | ماه ${PersianFormatHelper.toPersianDigits(activeCycle.currentMonth.toString())} از ${PersianFormatHelper.toPersianDigits(activeCycle.totalMonths.toString())}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Surface(color = GoldAccent, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = "${PersianFormatHelper.toPersianDigits(fundBankAccounts.size.toString())} حساب متصل",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Text(
                            text = "موجودی نقد فعلی در حساب‌های صندوق:",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 12.sp
                        )
                        Text(
                            text = PersianFormatHelper.formatRialAsToman(availableCashBalanceRial),
                            color = Color(0xFFA7F3D0),
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp
                        )
                        Text(
                            text = "ارزش هر سهم: ${PersianFormatHelper.formatRialAsToman(activeCycle.shareAmountRial)} | کل تعهد ماهانه: ${PersianFormatHelper.formatRialAsToman(totalMonthlyExpectedRial)}",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DashboardKpiCard(
                    title = "وصولی این ماه",
                    value = PersianFormatHelper.formatRialAsToman(collectedThisMonthRial),
                    subtitle = "${PersianFormatHelper.toPersianDigits((collectionRatio * 100).toInt().toString())}٪ تکمیل شده",
                    icon = Icons.Rounded.TrendingUp,
                    accentColor = EmeraldPrimary,
                    modifier = Modifier.weight(1f)
                )
                DashboardKpiCard(
                    title = "مطالبات معوق ماه",
                    value = PersianFormatHelper.formatRialAsToman(totalRemainingDebtThisMonthRial),
                    subtitle = "${PersianFormatHelper.toPersianDigits(debtorsCount.toString())} عضو بدهکار",
                    icon = Icons.Rounded.AccountBalanceWallet,
                    accentColor = Color(0xFFB91C1C),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DashboardKpiCard(
                    title = "قرعه‌های انجام‌شده",
                    value = "${PersianFormatHelper.toPersianDigits(drawnSharesCount.toString())} از ${PersianFormatHelper.toPersianDigits(totalSharesCount.toString())}",
                    subtitle = "${PersianFormatHelper.toPersianDigits(remainingSharesCount.toString())} سهم باقی‌مانده",
                    icon = Icons.Rounded.EmojiEvents,
                    accentColor = GoldAccent,
                    modifier = Modifier.weight(1f)
                )
                DashboardKpiCard(
                    title = "در انتظار واریز جایزه",
                    value = "${PersianFormatHelper.toPersianDigits(pendingPayouts.size.toString())} نفر",
                    subtitle = if (pendingPayouts.isEmpty()) "همه تسویه شدند" else "نیازمند انتقال وجه",
                    icon = Icons.Rounded.PendingActions,
                    accentColor = NavyAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("پیشرفت کل دوره صندوق", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = EmeraldDark)
                        TextButton(onClick = {
                            val report = buildString {
                                appendLine("📊 گزارش وضعیت ${fund.fundName}")
                                appendLine("📅 تاریخ: ${PersianFormatHelper.getTodayFullPersianDate()}")
                                appendLine("🔄 دوره ${activeCycle.cycleNumber} - ماه ${activeCycle.currentMonth} از ${activeCycle.totalMonths}")
                                appendLine("💰 مبلغ هر سهم: ${PersianFormatHelper.formatRialAsToman(activeCycle.shareAmountRial)}")
                                appendLine("✅ وصولی این ماه: ${PersianFormatHelper.formatRialAsToman(collectedThisMonthRial)}")
                                appendLine("⏳ مطالبات باقیمانده این ماه: ${PersianFormatHelper.formatRialAsToman(totalRemainingDebtThisMonthRial)}")
                                appendLine("🏆 قرعه‌های انجام شده: $drawnSharesCount از $totalSharesCount سهم")
                            }
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                putExtra(Intent.EXTRA_TEXT, report)
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "ارسال گزارش در گروه"))
                        }) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("ارسال گزارش در گروه", fontSize = 12.sp)
                        }
                    }

                    LinearProgressIndicator(
                        progress = { drawProgressRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp)),
                        color = EmeraldPrimary,
                        trackColor = EmeraldContainer
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { showManualSettlementDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تسویه دستی عضو", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = { showPhysicalWinnerSelectDialog = true },
                    modifier = Modifier
                        .weight(1.35f)
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldAccent)
                ) {
                    Icon(Icons.Rounded.HowToReg, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ثبت برندگان قرعه‌کشی فیزیکی", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        if (statusMessage.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = EmeraldContainer),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(statusMessage, modifier = Modifier.padding(12.dp), color = EmeraldDark, fontSize = 13.sp)
                }
            }
        }

        if (payoutRecords.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Celebration, contentDescription = null, tint = GoldAccent)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "تسویه برندگان و پیامک تبریک (${PersianFormatHelper.toPersianDigits(payoutRecords.size.toString())} مورد):",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = EmeraldDark
                    )
                }
            }
            items(payoutRecords) { rec ->
                val winnerMember = membersMap[rec.memberId]
                val isTransferred = rec.transferStatus == PayoutTransferStatus.TRANSFERRED

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isTransferred) Color.White else Color(0xFFFFFBEB)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "برنده ماه ${PersianFormatHelper.toPersianDigits(rec.monthNumber.toString())}: ${winnerMember?.fullName ?: "عضو"}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Surface(
                                color = if (isTransferred) EmeraldContainer else Color(0xFFFEF3C7),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (isTransferred) "واریز شده ✓" else "در انتظار واریز از صندوق",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    color = if (isTransferred) EmeraldDark else Color(0xFFB45309),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Text(
                            text = "سهم برنده: ${PersianFormatHelper.formatShareUnits(rec.wonShareUnits)} سهم (${rec.dependencyNote})",
                            fontSize = 12.sp,
                            color = Color.DarkGray
                        )
                        Text(
                            text = "مبلغ قابل پرداخت: ${PersianFormatHelper.formatRialAsToman(rec.payableAmountRial)}",
                            color = EmeraldPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )

                        if (!winnerMember?.shebaNumber.isNullOrBlank()) {
                            Surface(
                                color = BackgroundLight,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "شبا: ${winnerMember!!.shebaNumber}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { copyTextToClipboard(context, "شماره شبا", winnerMember.shebaNumber) }) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("کپی شبا", fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        Surface(
                            color = Color(0xFFF0FDF4),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "پیامک تبریک (${PersianFormatHelper.toPersianDigits(winnerMember?.phoneNumber ?: "بدون شماره")})",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldDark
                                    )
                                    TextButton(onClick = { copyTextToClipboard(context, "متن پیامک تبریک", rec.congratulationSmsText) }) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("کپی پیامک", fontSize = 12.sp)
                                    }
                                }
                                Text(text = rec.congratulationSmsText, fontSize = 11.sp, color = Color.DarkGray)
                            }
                        }

                        if (!isTransferred) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        drawProcessor.confirmPayoutTransferToWinner(rec)
                                        statusMessage = "واریز وجه به حساب ${winnerMember?.fullName} تأیید و در گردش مالی ثبت شد."
                                        onDataChanged()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تأیید انجام واریز وجه از صندوق به برنده", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        } else if (rec.transferDate != null) {
                            Text(
                                text = "تاریخ انتقال وجه: ${PersianFormatHelper.formatTimestampPersian(rec.transferDate)}",
                                fontSize = 11.sp,
                                color = EmeraldPrimary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPhysicalWinnerSelectDialog) {
        SelectPhysicalWinnersDialog(
            cycle = activeCycle,
            members = members,
            allShares = allShares,
            allOwnerships = allOwnerships,
            onDismiss = { showPhysicalWinnerSelectDialog = false },
            onConfirmWinners = { chosenShares ->
                scope.launch {
                    val res = drawProcessor.recordPhysicalDrawWinners(fund, activeCycle, chosenShares)
                    res.onSuccess {
                        statusMessage = "برندگان قرعه‌کشی فیزیکی ثبت شدند. کارت «در انتظار واریز از صندوق» و «متن پیامک تبریک» در پایین اضافه شد."
                        showPhysicalWinnerSelectDialog = false
                        onDataChanged()
                    }.onFailure { err ->
                        statusMessage = "خطا: ${err.message}"
                    }
                }
            }
        )
    }

    if (showManualSettlementDialog) {
        ManualSettlementDialog(
            members = members,
            defaultAmountRial = activeCycle.shareAmountRial,
            onDismiss = { showManualSettlementDialog = false },
            onConfirm = { memberId, amountRial ->
                scope.launch {
                    dao.insertTransaction(
                        FundTransaction(
                            fundId = fund.fundId,
                            cycleId = activeCycle.cycleId,
                            monthNumber = activeCycle.currentMonth,
                            memberId = memberId,
                            senderIdentifier = "MANUAL",
                            rawSmsBody = "واریز نقدی / دستی ثبت‌شده توسط مدیر",
                            amountRial = amountRial,
                            type = TransactionType.DEPOSIT,
                            source = PaymentSource.MANUAL_CASH,
                            smsHash = null,
                            timestamp = System.currentTimeMillis()
                        )
                    )
                    statusMessage = "تسویه دستی به مبلغ ${PersianFormatHelper.formatRialAsToman(amountRial)} ثبت شد."
                    showManualSettlementDialog = false
                    onDataChanged()
                }
            }
        )
    }
}

@Composable
fun DashboardKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(title, fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
            }
            Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = accentColor)
            Text(subtitle, fontSize = 10.sp, color = Color.DarkGray)
        }
    }
}

/**
 * دیالوگ بازطراحی‌شده ثبت برندگان قرعه‌کشی فیزیکی:
 * 1. جستجو بر اساس نام و نام خانوادگی یا شماره همراه
 * 2. نمایش ابتدا نام اعضا و با کلیک روی نام عضو، باز شدن سهم‌های آن فرد
 * 3. غیرفعال بودن سهم‌های برنده شده قبلی (غیرقابل انتخاب)
 */
@Composable
fun SelectPhysicalWinnersDialog(
    cycle: Cycle,
    members: List<Member>,
    allShares: List<Share>,
    allOwnerships: List<ShareOwnership>,
    onDismiss: () -> Unit,
    onConfirmWinners: (List<Share>) -> Unit
) {
    val membersMap = members.associateBy { it.memberId }
    val sharesMap = allShares.associateBy { it.shareId }
    val ownershipsByShare = allOwnerships.groupBy { it.shareId }

    var searchQuery by remember { mutableStateOf("") }
    var expandedMemberId by remember { mutableStateOf<Long?>(null) }

    // در ماه اول، سیستم به صورت پیش‌فرض سهم مدیر و نفرات آخر دوره قبل را انتخاب می‌کند
    val initialSelected = remember(cycle.cycleId, cycle.currentMonth) {
        if (cycle.currentMonth == 1) {
            val eligible = allShares.filter { it.wonInMonth == null }
            val prio = mutableListOf<Long>()
            eligible.firstOrNull { it.isManagerPriority }?.let { prio.add(it.shareId) }
            val rem = cycle.winnersPerMonth - prio.size
            if (rem > 0) {
                prio.addAll(eligible.filter { it.isPrevCycleLastWinner && it.shareId !in prio }.take(rem).map { it.shareId })
            }
            prio
        } else {
            emptyList()
        }
    }

    val selectedShareIds = remember { mutableStateListOf<Long>().apply { addAll(initialSelected) } }

    // فیلتر اعضا بر اساس نام و نام خانوادگی یا شماره همراه
    val filteredMembers = remember(members, searchQuery) {
        val q = PersianFormatHelper.normalizeDigits(searchQuery.trim())
        if (q.isEmpty()) {
            members
        } else {
            members.filter { m ->
                m.fullName.contains(q, ignoreCase = true) ||
                    PersianFormatHelper.normalizeDigits(m.phoneNumber).contains(q)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "ثبت برندگان ماه ${PersianFormatHelper.toPersianDigits(cycle.currentMonth.toString())}",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "تعداد ${PersianFormatHelper.toPersianDigits(cycle.winnersPerMonth.toString())} سهم برنده را انتخاب کنید (${PersianFormatHelper.toPersianDigits(selectedShareIds.size.toString())} انتخاب شده):",
                    fontSize = 12.sp,
                    color = EmeraldDark,
                    fontWeight = FontWeight.Bold
                )

                // کادر جستجوی زنده بر اساس نام و نام خانوادگی یا شماره همراه
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("جستجو (نام، نام خانوادگی یا شماره همراه)", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = EmeraldPrimary) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "پاک کردن")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()

                if (filteredMembers.isEmpty()) {
                    Text("عضوی با این مشخصات یافت نشد.", fontSize = 12.sp, color = Color.Gray)
                }

                filteredMembers.forEach { member ->
                    val memberShareIds = allOwnerships
                        .filter { it.memberId == member.memberId && it.shareId in sharesMap }
                        .map { it.shareId }
                        .distinct()
                    val memberShares = memberShareIds.mapNotNull { sharesMap[it] }

                    val totalUnits = allOwnerships
                        .filter { it.memberId == member.memberId && it.shareId in sharesMap }
                        .sumOf { it.percentage / 100.0 }
                    val wonUnits = allOwnerships
                        .filter { it.memberId == member.memberId && sharesMap[it.shareId]?.wonInMonth != null }
                        .sumOf { it.percentage / 100.0 }
                    val remainingUnits = (totalUnits - wonUnits).coerceAtLeast(0.0)

                    val isExpanded = expandedMemberId == member.memberId
                    val selectedCountForThisMember = memberShares.count { it.shareId in selectedShareIds }

                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (selectedCountForThisMember > 0) EmeraldContainer.copy(alpha = 0.45f) else BackgroundLight
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                expandedMemberId = if (isExpanded) null else member.memberId
                            }
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = member.fullName + if (member.isManager) " (مدیر)" else "",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = EmeraldDark
                                    )
                                    if (member.phoneNumber.isNotBlank()) {
                                        Text(
                                            text = "همراه: ${PersianFormatHelper.toPersianDigits(member.phoneNumber)}",
                                            fontSize = 11.sp,
                                            color = Color.Gray
                                        )
                                    }
                                    Text(
                                        text = "کل: ${PersianFormatHelper.formatShareUnits(totalUnits)} | برنده: ${PersianFormatHelper.formatShareUnits(wonUnits)} | مانده: ${PersianFormatHelper.formatShareUnits(remainingUnits)}",
                                        fontSize = 11.sp,
                                        color = Color.DarkGray
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (selectedCountForThisMember > 0) {
                                        Surface(color = EmeraldPrimary, shape = RoundedCornerShape(6.dp)) {
                                            Text(
                                                text = "${PersianFormatHelper.toPersianDigits(selectedCountForThisMember.toString())} انتخاب",
                                                color = Color.White,
                                                fontSize = 10.sp,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(4.dp))
                                    }
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = EmeraldPrimary
                                    )
                                }
                            }

                            // نمایش سهم‌های فرد پس از کلیک روی نام او
                            if (isExpanded) {
                                HorizontalDivider()
                                if (memberShares.isEmpty()) {
                                    Text("این عضو در دوره جاری سهمی ندارد.", fontSize = 11.sp, color = Color.Gray)
                                } else {
                                    memberShares.forEachIndexed { index, share ->
                                        val alreadyWon = share.wonInMonth != null
                                        val isChecked = share.shareId in selectedShareIds
                                        val owners = ownershipsByShare[share.shareId] ?: emptyList()

                                        val shareDesc = if (share.isSharedGroup) {
                                            val partners = owners.joinToString(" + ") { o ->
                                                "${membersMap[o.memberId]?.fullName ?: "عضو"} (${o.percentage.toInt()}٪)"
                                            }
                                            "سهم مشترک [${share.shareLabel}]: $partners"
                                        } else {
                                            "سهم مستقل شماره ${PersianFormatHelper.toPersianDigits((index + 1).toString())}"
                                        }

                                        val statusLabel = when {
                                            alreadyWon -> " (غیرفعال - برنده ماه ${PersianFormatHelper.toPersianDigits(share.wonInMonth.toString())})"
                                            share.isManagerPriority && cycle.currentMonth == 1 -> " [اولویت مدیر]"
                                            share.isPrevCycleLastWinner && cycle.currentMonth == 1 -> " [اولویت دوره قبل]"
                                            else -> ""
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(enabled = !alreadyWon) {
                                                    if (isChecked) {
                                                        selectedShareIds.remove(share.shareId)
                                                    } else if (selectedShareIds.size < cycle.winnersPerMonth) {
                                                        selectedShareIds.add(share.shareId)
                                                    }
                                                },
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = isChecked,
                                                enabled = !alreadyWon, // غیرقابل انتخاب شدن سهم‌های برنده شده قبلی
                                                onCheckedChange = { checked ->
                                                    if (!alreadyWon) {
                                                        if (checked && selectedShareIds.size < cycle.winnersPerMonth) {
                                                            selectedShareIds.add(share.shareId)
                                                        } else if (!checked) {
                                                            selectedShareIds.remove(share.shareId)
                                                        }
                                                    }
                                                }
                                            )
                                            Text(
                                                text = shareDesc + statusLabel,
                                                fontSize = 12.sp,
                                                color = if (alreadyWon) Color.Gray else Color.Black,
                                                fontWeight = if (!alreadyWon && statusLabel.isNotEmpty()) FontWeight.Bold else FontWeight.Normal
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = (selectedShareIds.size == cycle.winnersPerMonth),
                onClick = {
                    val chosen = allShares.filter { it.shareId in selectedShareIds && it.wonInMonth == null }
                    onConfirmWinners(chosen)
                }
            ) { Text("ثبت برندگان و محاسبه") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

@Composable
fun MembersAndDebtsTab(
    fund: Fund,
    activeCycle: Cycle?,
    members: List<Member>,
    memberAccounts: List<MemberAccount>,
    allShares: List<Share>,
    allOwnerships: List<ShareOwnership>,
    fundTransactions: List<FundTransaction>,
    dao: FundDao,
    onDataChanged: suspend () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedMemberForHistory by remember { mutableStateOf<Member?>(null) }
    var memberToEdit by remember { mutableStateOf<Member?>(null) }

    val membersMap = members.associateBy { it.memberId }
    val cycleShareIds = allShares.map { it.shareId }.toSet()
    val cycleOwnerships = allOwnerships.filter { it.shareId in cycleShareIds }
    val sharesMap = allShares.associateBy { it.shareId }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Groups, contentDescription = null, tint = EmeraldPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("وضعیت سهام، بدهی و حساب‌های اعضا", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = EmeraldDark)
                    }
                    Text("با کلیک روی هر عضو، سوابق واریز، دریافت وام و مانده بدهی او نمایش داده می‌شود.", fontSize = 12.sp, color = Color.Gray)
                }
            }
        }

        items(members) { member ->
            val memberOwns = cycleOwnerships.filter { it.memberId == member.memberId }
            val totalUnits = memberOwns.sumOf { it.percentage / 100.0 }
            val wonUnits = memberOwns.filter { sharesMap[it.shareId]?.wonInMonth != null }.sumOf { it.percentage / 100.0 }
            val remainingUnits = (totalUnits - wonUnits).coerceAtLeast(0.0)

            val expectedMonthlyRial = if (activeCycle != null) (totalUnits * activeCycle.shareAmountRial).roundToLong() else 0L
            val paidThisMonthRial = if (activeCycle != null) {
                fundTransactions.filter {
                    it.cycleId == activeCycle.cycleId &&
                        it.monthNumber == activeCycle.currentMonth &&
                        it.memberId == member.memberId &&
                        it.type == TransactionType.DEPOSIT
                }.sumOf { it.amountRial }
            } else 0L

            val remainingDebtThisMonthRial = (expectedMonthlyRial - paidThisMonthRial).coerceAtLeast(0L)
            val isSettled = expectedMonthlyRial > 0L && remainingDebtThisMonthRial == 0L

            val mAccounts = memberAccounts.filter { it.memberId == member.memberId }
            val sharedDependencies = memberOwns.mapNotNull { own ->
                val sh = sharesMap[own.shareId]
                if (sh != null && sh.isSharedGroup) {
                    val coOwners = cycleOwnerships.filter { it.shareId == sh.shareId }
                        .joinToString(" + ") { o -> "${membersMap[o.memberId]?.fullName ?: "عضو"} (${o.percentage.toInt()}٪)" }
                    "سهم مشترک [${sh.shareLabel}]: $coOwners"
                } else null
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selectedMemberForHistory = member },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = EmeraldPrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = member.fullName + if (member.isManager) " (مدیر)" else "",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }

                        IconButton(onClick = { memberToEdit = member }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "ویرایش عضو", tint = NavyAccent, modifier = Modifier.size(20.dp))
                        }

                        Surface(
                            color = if (isSettled) EmeraldContainer else Color(0xFFFEE2E2),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (isSettled) "تسویه کامل ✓" else "بدهکار",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                color = if (isSettled) EmeraldDark else Color(0xFFB91C1C),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }

                    // نمایش دقیق تعداد سهم کل، سهم برنده شده و سهم باقی‌مانده
                    Surface(
                        color = BackgroundLight,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("کل سهام: ${PersianFormatHelper.formatShareUnits(totalUnits)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E293B))
                            Text("برنده شده: ${PersianFormatHelper.formatShareUnits(wonUnits)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                            Text("مانده: ${PersianFormatHelper.formatShareUnits(remainingUnits)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = GoldAccent)
                        }
                    }

                    Text(
                        text = "تعهد ماه جاری: ${PersianFormatHelper.formatRialAsToman(expectedMonthlyRial)}",
                        fontSize = 12.sp,
                        color = Color.DarkGray
                    )
                    Text(
                        text = "واریزشده این ماه: ${PersianFormatHelper.formatRialAsToman(paidThisMonthRial)} | مانده بدهی این ماه: ${PersianFormatHelper.formatRialAsToman(remainingDebtThisMonthRial)}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSettled) EmeraldPrimary else Color(0xFFB91C1C)
                    )

                    if (mAccounts.isNotEmpty()) {
                        Text(
                            text = "حساب‌ها/کارت‌های ثبت‌شده: " + mAccounts.joinToString(" | ") { PersianFormatHelper.toPersianDigits(it.accountOrCardIdentifier) },
                            fontSize = 11.sp,
                            color = Color.Gray
                        )
                    }

                    if (member.shebaNumber.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("شبا: ${member.shebaNumber}", fontSize = 11.sp, color = Color(0xFF334155))
                            TextButton(onClick = { copyTextToClipboard(context, "شماره شبا", member.shebaNumber) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("کپی شبا", fontSize = 11.sp)
                            }
                        }
                    }

                    if (!isSettled && remainingDebtThisMonthRial > 0L) {
                        OutlinedButton(
                            onClick = {
                                val reminderText = "سلام ${member.fullName} عزیز، یادآوری پرداخت قسط ماه ${activeCycle?.currentMonth} (${fund.fundName}) به مبلغ ${PersianFormatHelper.formatRialAsToman(remainingDebtThisMonthRial)}. با تشکر."
                                copyTextToClipboard(context, "پیامک یادآوری قسط", reminderText)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp), tint = GoldAccent)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("کپی پیامک یادآوری بدهی (${PersianFormatHelper.toPersianDigits(member.phoneNumber)})", fontSize = 11.sp)
                        }
                    }

                    sharedDependencies.forEach { dep ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Link, contentDescription = null, tint = Color(0xFF0369A1), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(dep, fontSize = 12.sp, color = Color(0xFF0369A1), fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }

    if (memberToEdit != null) {
        EditMemberDialog(
            member = memberToEdit!!,
            existingAccounts = memberAccounts.filter { it.memberId == memberToEdit!!.memberId },
            dao = dao,
            onDismiss = { memberToEdit = null },
            onSaved = {
                scope.launch {
                    memberToEdit = null
                    onDataChanged()
                }
            }
        )
    }

    if (selectedMemberForHistory != null) {
        val m = selectedMemberForHistory!!
        val memberTxs = fundTransactions.filter { it.memberId == m.memberId }
        val totalDepositsRial = memberTxs.filter { it.type == TransactionType.DEPOSIT }.sumOf { it.amountRial }
        val totalPayoutsRial = memberTxs.filter { it.type == TransactionType.PAYOUT }.sumOf { it.amountRial }

        val memberOwns = cycleOwnerships.filter { it.memberId == m.memberId }
        val totalUnits = memberOwns.sumOf { it.percentage / 100.0 }
        val totalCycleExpectedRial = if (activeCycle != null) {
            (totalUnits * activeCycle.shareAmountRial * activeCycle.currentMonth).roundToLong()
        } else 0L
        val cyclePaidRial = if (activeCycle != null) {
            memberTxs.filter { it.cycleId == activeCycle.cycleId && it.type == TransactionType.DEPOSIT }.sumOf { it.amountRial }
        } else 0L
        val totalRemainingDebtRial = (totalCycleExpectedRial - cyclePaidRial).coerceAtLeast(0L)

        AlertDialog(
            onDismissRequest = { selectedMemberForHistory = null },
            title = { Text("گردش حساب: ${m.fullName}") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("مجموع واریزی‌های عضو تا امروز: ${PersianFormatHelper.formatRialAsToman(totalDepositsRial)}", color = EmeraldPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("مانده بدهی عضو تا این ماه: ${PersianFormatHelper.formatRialAsToman(totalRemainingDebtRial)}", color = Color(0xFFB91C1C), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("مجموع وام دریافتی از صندوق: ${PersianFormatHelper.formatRialAsToman(totalPayoutsRial)}", color = NavyAccent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    HorizontalDivider()

                    if (memberTxs.isEmpty()) {
                        Text("هنوز تراکنشی برای این عضو ثبت نشده است.", fontSize = 12.sp, color = Color.Gray)
                    } else {
                        memberTxs.forEach { tx ->
                            val isDep = tx.type == TransactionType.DEPOSIT
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                Text(
                                    text = (if (isDep) "واریز (+): " else "دریافت وام (-): ") + PersianFormatHelper.formatRialAsToman(tx.amountRial),
                                    color = if (isDep) EmeraldPrimary else Color(0xFFB91C1C),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "ماه ${PersianFormatHelper.toPersianDigits(tx.monthNumber.toString())} | ${PersianFormatHelper.formatTimestampPersian(tx.timestamp)}",
                                    fontSize = 11.sp,
                                    color = Color.Gray
                                )
                            }
                            HorizontalDivider(color = Color.LightGray.copy(alpha = 0.4f))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedMemberForHistory = null }) { Text("بستن") }
            }
        )
    }
}

@Composable
fun EditMemberDialog(
    member: Member,
    existingAccounts: List<MemberAccount>,
    dao: FundDao,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var fullName by remember { mutableStateOf(member.fullName) }
    var phone by remember { mutableStateOf(member.phoneNumber) }
    var sheba by remember { mutableStateOf(member.shebaNumber) }
    var isManager by remember { mutableStateOf(member.isManager) }
    var newAccountStr by remember { mutableStateOf("") }
    var accountsList by remember { mutableStateOf(existingAccounts) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ویرایش اطلاعات عضو و حساب‌ها") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VoiceOutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = "نام و نام خانوادگی", modifier = Modifier.fillMaxWidth())
                VoiceOutlinedTextField(value = phone, onValueChange = { phone = it }, label = "شماره همراه", isNumeric = true, modifier = Modifier.fillMaxWidth())
                VoiceOutlinedTextField(value = sheba, onValueChange = { sheba = it.uppercase() }, label = "شماره شبا (IR...)", modifier = Modifier.fillMaxWidth())

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isManager, onCheckedChange = { isManager = it })
                    Text("مدیر صندوق است", fontSize = 13.sp)
                }

                HorizontalDivider()
                Text("شماره حساب‌ها / کارت‌های واریزکننده این عضو:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = EmeraldDark)

                accountsList.forEach { acc ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(PersianFormatHelper.toPersianDigits(acc.accountOrCardIdentifier), fontSize = 13.sp)
                        IconButton(onClick = {
                            scope.launch {
                                dao.deleteMemberAccount(acc)
                                accountsList = accountsList.filter { it.id != acc.id }
                            }
                        }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "حذف حساب", tint = Color(0xFFB91C1C), modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VoiceOutlinedTextField(
                        value = newAccountStr,
                        onValueChange = { newAccountStr = it.filter { c -> c.isDigit() } },
                        label = "حساب/کارت جدید",
                        isNumeric = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (newAccountStr.isNotBlank()) {
                                scope.launch {
                                    val newAcc = MemberAccount(memberId = member.memberId, accountOrCardIdentifier = newAccountStr.trim())
                                    val insertedId = dao.insertMemberAccount(newAcc)
                                    accountsList = accountsList + newAcc.copy(id = insertedId)
                                    newAccountStr = ""
                                }
                            }
                        }
                    ) { Text("افزودن") }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                scope.launch {
                    val cleanSheba = if (sheba.isNotBlank() && !sheba.startsWith("IR")) "IR${sheba.trim()}" else sheba.trim()
                    dao.updateMember(
                        member.copy(
                            fullName = fullName.trim().ifBlank { member.fullName },
                            phoneNumber = phone.trim(),
                            shebaNumber = cleanSheba,
                            isManager = isManager
                        )
                    )
                    onSaved()
                }
            }) { Text("ذخیره تغییرات") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("بستن") }
        }
    )
}

@Composable
fun SmsManagerTab(
    fund: Fund,
    activeCycle: Cycle?,
    fundTransactions: List<FundTransaction>,
    members: List<Member>,
    dao: FundDao,
    smsReader: SmsTransactionReader,
    onDataChanged: suspend () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    var transactionToAssign by remember { mutableStateOf<FundTransaction?>(null) }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted && activeCycle != null) {
            scope.launch {
                val res = smsReader.syncCurrentMonthSmsForFund(
                    fundId = fund.fundId,
                    cycleId = activeCycle.cycleId,
                    monthNumber = activeCycle.currentMonth
                )
                res.onSuccess { count ->
                    message = if (count > 0) {
                        "${PersianFormatHelper.toPersianDigits(count.toString())} پیامک واریزی جدید در ماه جاری خوانده شد."
                    } else {
                        "پیامک جدیدی در ماه جاری یافت نشد؛ پیامک‌های ثبت‌شده ماه جاری در پایین نمایش داده شده‌اند."
                    }
                    onDataChanged()
                }.onFailure { err ->
                    message = err.message ?: "خطا در خواندن پیامک‌ها"
                }
            }
        } else {
            message = "برای خواندن خودکار واریزی‌ها، مجوز دسترسی به پیامک را تایید کنید."
        }
    }

    val membersMap = members.associateBy { it.memberId }
    val currentMonthSmsDeposits = if (activeCycle != null) {
        fundTransactions.filter { it.source == PaymentSource.SMS_AUTO && it.cycleId == activeCycle.cycleId && it.monthNumber == activeCycle.currentMonth }
    } else {
        emptyList()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(
                onClick = {
                    if (activeCycle == null) {
                        message = "ابتدا در تب تنظیمات یک دوره فعال ایجاد کنید."
                        return@Button
                    }
                    val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
                    if (hasPerm) {
                        scope.launch {
                            val res = smsReader.syncCurrentMonthSmsForFund(
                                fundId = fund.fundId,
                                cycleId = activeCycle.cycleId,
                                monthNumber = activeCycle.currentMonth
                            )
                            res.onSuccess { count ->
                                message = if (count > 0) {
                                    "${PersianFormatHelper.toPersianDigits(count.toString())} پیامک واریزی جدید در ماه جاری خوانده شد."
                                } else {
                                    "پیامک جدیدی در ماه جاری وجود ندارد؛ پیامک‌های ثبت‌شده این ماه در پایین نمایش داده شده‌اند."
                                }
                                onDataChanged()
                            }.onFailure { err ->
                                message = err.message ?: "خطا در خواندن پیامک‌ها"
                            }
                        }
                    } else {
                        smsPermissionLauncher.launch(Manifest.permission.READ_SMS)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
            ) {
                Icon(Icons.Rounded.Sync, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("اسکن پیامک‌های واریزی ماه جاری (همه حساب‌های صندوق)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        if (message.isNotEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = EmeraldContainer), modifier = Modifier.fillMaxWidth()) {
                    Text(message, modifier = Modifier.padding(12.dp), color = EmeraldDark, fontSize = 13.sp)
                }
            }
        }

        item {
            Text(
                text = "پیامک‌های واریزی ماه جاری (${PersianFormatHelper.toPersianDigits(currentMonthSmsDeposits.size.toString())} پیامک):",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = EmeraldDark
            )
        }

        items(currentMonthSmsDeposits) { tx ->
            val assignedMember = tx.memberId?.let { membersMap[it] }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (assignedMember != null) Color.White else Color(0xFFFFFBEB)
                )
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = PersianFormatHelper.formatRialAsToman(tx.amountRial),
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = EmeraldPrimary
                        )
                        Text(
                            text = PersianFormatHelper.formatTimestampPersian(tx.timestamp),
                            fontSize = 11.sp,
                            color = Color.Gray
                        )
                    }

                    Text(
                        text = "مبدا: ${PersianFormatHelper.toPersianDigits(tx.senderIdentifier ?: "نامشخص")} | مقصد: ${tx.destinationAccount ?: "حساب صندوق"}",
                        fontSize = 11.sp,
                        color = Color.DarkGray
                    )

                    if (!tx.rawSmsBody.isNullOrBlank()) {
                        Surface(
                            color = BackgroundLight,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = tx.rawSmsBody,
                                modifier = Modifier.padding(8.dp),
                                fontSize = 11.sp,
                                color = Color.DarkGray
                            )
                        }
                    }

                    if (assignedMember != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "نسبت داده شده به: ${assignedMember.fullName}",
                                    color = EmeraldDark,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            TextButton(onClick = { transactionToAssign = tx }) {
                                Text("تغییر فرد", fontSize = 11.sp)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Warning, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("عضو ناشناس", color = Color(0xFFB45309), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            Button(
                                onClick = { transactionToAssign = tx },
                                colors = ButtonDefaults.buttonColors(containerColor = GoldAccent),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text("نسبت دادن به عضو", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (transactionToAssign != null) {
        AssignMemberDialog(
            tx = transactionToAssign!!,
            members = members,
            onDismiss = { transactionToAssign = null },
            onAssign = { selectedMember, saveAccountForFuture ->
                scope.launch {
                    dao.assignTransactionToMember(transactionToAssign!!.txId, selectedMember.memberId)
                    val iden = transactionToAssign!!.senderIdentifier
                    if (saveAccountForFuture && !iden.isNullOrBlank() && iden != "نامشخص" && iden != "MANUAL") {
                        dao.insertMemberAccount(MemberAccount(memberId = selectedMember.memberId, accountOrCardIdentifier = iden))
                    }
                    message = "پیامک به نام «${selectedMember.fullName}» ثبت و از بدهی او کسر شد."
                    transactionToAssign = null
                    onDataChanged()
                }
            }
        )
    }
}

@Composable
fun AssignMemberDialog(
    tx: FundTransaction,
    members: List<Member>,
    onDismiss: () -> Unit,
    onAssign: (Member, Boolean) -> Unit
) {
    var selectedMember by remember { mutableStateOf(members.firstOrNull()) }
    var saveAccount by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("نسبت دادن واریزی به عضو") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("مبلغ: ${PersianFormatHelper.formatRialAsToman(tx.amountRial)}", fontWeight = FontWeight.Bold)
                Text("شماره مبدا: ${tx.senderIdentifier ?: "نامشخص"}", fontSize = 12.sp)
                HorizontalDivider()
                members.forEach { m ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = selectedMember?.memberId == m.memberId,
                            onClick = { selectedMember = m }
                        )
                        Text(m.fullName)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = saveAccount, onCheckedChange = { saveAccount = it })
                    Text("ذخیره این شماره حساب برای شناسایی خودکار در آینده", fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(onClick = { selectedMember?.let { onAssign(it, saveAccount) } }) {
                Text("تأیید و ثبت")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

@Composable
fun LedgerTab(
    fund: Fund,
    fundTransactions: List<FundTransaction>,
    members: List<Member>
) {
    val context = LocalContext.current
    val membersMap = members.associateBy { it.memberId }

    val totalInRial = fundTransactions.filter { it.type == TransactionType.DEPOSIT }.sumOf { it.amountRial }
    val totalOutRial = fundTransactions.filter { it.type == TransactionType.PAYOUT }.sumOf { it.amountRial }
    val netBalanceRial = totalInRial - totalOutRial

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("گردش مالی ${fund.fundName}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = EmeraldDark)
                        Button(
                            onClick = { exportTransactionsCsv(context, fund.fundName, fundTransactions, membersMap) },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("خروجی اکسل", fontSize = 12.sp)
                        }
                    }

                    Text("کل ورودی‌ها (واریز اعضا): ${PersianFormatHelper.formatRialAsToman(totalInRial)}", color = EmeraldPrimary, fontSize = 14.sp)
                    Text("کل خروجی‌ها (واریز به برندگان): ${PersianFormatHelper.formatRialAsToman(totalOutRial)}", color = Color(0xFFB91C1C), fontSize = 14.sp)
                    HorizontalDivider()
                    Text(
                        "مانده فعلی در حساب صندوق: ${PersianFormatHelper.formatRialAsToman(netBalanceRial)}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = EmeraldDark
                    )
                }
            }
        }

        items(fundTransactions) { tx ->
            val memberName = tx.memberId?.let { membersMap[it]?.fullName } ?: "نامشخص"
            val isDeposit = tx.type == TransactionType.DEPOSIT
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Row(
                    modifier = Modifier
                        .padding(14.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isDeposit) "واریز: $memberName" else "واریز جایزه به: $memberName",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "ماه ${PersianFormatHelper.toPersianDigits(tx.monthNumber.toString())} | ${PersianFormatHelper.formatTimestampPersian(tx.timestamp)}",
                            fontSize = 11.sp,
                            color = Color.Gray
                        )
                    }
                    Text(
                        text = (if (isDeposit) "+ " else "- ") + PersianFormatHelper.formatRialAsToman(tx.amountRial),
                        color = if (isDeposit) EmeraldPrimary else Color(0xFFB91C1C),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

private fun exportTransactionsCsv(
    context: Context,
    fundName: String,
    transactions: List<FundTransaction>,
    membersMap: Map<Long, Member>
) {
    val sb = StringBuilder()
    sb.append("\uFEFF")
    sb.append("نوع تراکنش,نام عضو,شماره ماه,مبلغ (تومان),مبلغ (ریال),تاریخ و ساعت\n")
    transactions.forEach { tx ->
        val typeStr = if (tx.type == TransactionType.DEPOSIT) "واریز" else "واریز به برنده"
        val name = tx.memberId?.let { membersMap[it]?.fullName } ?: "نامشخص"
        val toman = tx.amountRial / 10L
        val dateStr = PersianFormatHelper.formatTimestampPersian(tx.timestamp)
        sb.append("$typeStr,$name,${tx.monthNumber},$toman,${tx.amountRial},$dateStr\n")
    }

    val sendIntent = Intent().apply {
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_SUBJECT, "گزارش گردش مالی $fundName")
        putExtra(Intent.EXTRA_TEXT, sb.toString())
        type = "text/plain"
    }
    context.startActivity(Intent.createChooser(sendIntent, "ارسال گزارش گردش مالی"))
}

/**
 * تب تنظیمات بازطراحی‌شده:
 * 1. بخش مستقل امنیت و گذرواژه (جدا از تنظیمات صندوق‌ها)
 * 2. بخش مشخصات صندوق جاری
 * 3. بخش حساب‌های بانکی صندوق
 * 4. بخش مشاهده و ویرایش کامل اعضای این صندوق + افزودن عضو جدید
 * 5. بخش شروع دوره جدید و پشتیبان‌گیری
 */
@Composable
fun SettingsTab(
    dao: FundDao,
    fund: Fund,
    fundBankAccounts: List<FundBankAccount>,
    activeCycle: Cycle?,
    allCycles: List<Cycle>,
    members: List<Member>,
    memberAccounts: List<MemberAccount>,
    allShares: List<Share>,
    allOwnerships: List<ShareOwnership>,
    onDataChanged: suspend () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // ۱. State مستقل بخش امنیت و گذرواژه
    var fingerprintEnabled by remember { mutableStateOf(true) }
    var pinCodeStr by remember { mutableStateOf("1234") }
    var securityMsg by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        dao.getSecurityConfig()?.let {
            fingerprintEnabled = it.fingerprintEnabled
            pinCodeStr = it.pinCode
        }
    }

    // ۲. State مشخصات صندوق جاری
    var fundName by remember(fund) { mutableStateOf(fund.fundName) }
    var expectedMembersStr by remember(fund) {
        mutableStateOf(if (fund.expectedMembersCount > 0) fund.expectedMembersCount.toString() else "")
    }

    // ۳. State حساب‌های بانکی صندوق
    var bankTitle by remember { mutableStateOf("بانک مهر ایران") }
    var bankSmsSender by remember { mutableStateOf("BankMehr") }
    var bankAccountNum by remember { mutableStateOf("") }

    // ۴. State دوره و اعضا
    var shareAmountRialStr by remember(activeCycle) {
        mutableStateOf(activeCycle?.shareAmountRial?.toString() ?: "10000000")
    }
    var winnersPerMonthStr by remember(activeCycle) {
        mutableStateOf(activeCycle?.winnersPerMonth?.toString() ?: "2")
    }

    var newMemberName by remember { mutableStateOf("") }
    var newMemberPhone by remember { mutableStateOf("") }
    var newMemberSheba by remember { mutableStateOf("") }
    var newMemberAccountsComma by remember { mutableStateOf("") }
    var newMemberSharesCount by remember { mutableStateOf("1") }
    var newMemberIsManager by remember { mutableStateOf(false) }

    var showSharedGroupDialog by remember { mutableStateOf(false) }
    var memberToEditInSettings by remember { mutableStateOf<Member?>(null) }
    var feedbackMsg by remember { mutableStateOf("") }

    val contactPhonePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val contactUri = result.data?.data ?: return@rememberLauncherForActivityResult
            try {
                val projection = arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                )
                context.contentResolver.query(contactUri, projection, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                        val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                        if (nameIdx != -1) newMemberName = cursor.getString(nameIdx) ?: ""
                        if (numIdx != -1) {
                            newMemberPhone = cursor.getString(numIdx)
                                ?.replace(" ", "")
                                ?.replace("-", "")
                                ?.replace("+98", "0") ?: ""
                        }
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(context, "خطا در خواندن مخاطب: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val cycleShareIds = allShares.map { it.shareId }.toSet()
    val cycleOwns = allOwnerships.filter { it.shareId in cycleShareIds }
    val sharesMap = allShares.associateBy { it.shareId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // بخش اول (کاملاً مجزا): تنظیمات امنیت و گذرواژه برنامه
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = NavyAccent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("تنظیمات امنیت و گذرواژه ورود", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = NavyAccent)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("قفل ورود با اثر انگشت", fontSize = 14.sp)
                    Switch(checked = fingerprintEnabled, onCheckedChange = { fingerprintEnabled = it })
                }

                VoiceOutlinedTextField(
                    value = pinCodeStr,
                    onValueChange = { if (it.length <= 6) pinCodeStr = it.filter { c -> c.isDigit() } },
                    label = "رمز عبور ورود مدیر (پین ۴ تا ۶ رقمی)",
                    isNumeric = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        scope.launch {
                            dao.saveSecurityConfig(
                                AppSecurityConfig(
                                    fingerprintEnabled = fingerprintEnabled,
                                    pinCode = pinCodeStr.ifBlank { "1234" },
                                    activeFundId = fund.fundId
                                )
                            )
                            securityMsg = "تنظیمات گذرواژه و اثر انگشت با موفقیت ذخیره شد."
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = NavyAccent)
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ذخیره تنظیمات گذرواژه")
                }

                if (securityMsg.isNotEmpty()) {
                    Text(securityMsg, color = NavyAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // بخش دوم: مشخصات صندوق جاری
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = EmeraldPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("مشخصات صندوق: ${fund.fundName}", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = EmeraldDark)
                }

                VoiceOutlinedTextField(value = fundName, onValueChange = { fundName = it }, label = "نام صندوق", modifier = Modifier.fillMaxWidth())

                VoiceOutlinedTextField(
                    value = expectedMembersStr,
                    onValueChange = { expectedMembersStr = it.filter { c -> c.isDigit() } },
                    label = "تعداد کل اعضای هدف صندوق",
                    isNumeric = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "وضعیت ثبت اعضا: ${PersianFormatHelper.toPersianDigits(members.size.toString())} نفر ثبت شده" +
                        if ((expectedMembersStr.toIntOrNull() ?: 0) > 0) " از ${PersianFormatHelper.toPersianDigits(expectedMembersStr)} نفر" else "",
                    color = EmeraldPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )

                Button(
                    onClick = {
                        scope.launch {
                            dao.updateFund(
                                fund.copy(
                                    fundName = fundName.trim().ifBlank { fund.fundName },
                                    expectedMembersCount = expectedMembersStr.toIntOrNull() ?: 0
                                )
                            )
                            feedbackMsg = "مشخصات صندوق به‌روزرسانی شد."
                            onDataChanged()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ذخیره مشخصات صندوق")
                }
            }
        }

        // بخش سوم: حساب‌های بانکی صندوق
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CreditCard, contentDescription = null, tint = EmeraldPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("حساب‌های بانکی دریافت وجه صندوق", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = EmeraldDark)
                }

                fundBankAccounts.forEach { acc ->
                    Surface(color = BackgroundLight, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${acc.bankTitle} | سرشماره: ${acc.smsSender}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text("شماره حساب/کارت: ${PersianFormatHelper.toPersianDigits(acc.accountNumber)}", fontSize = 12.sp, color = Color.DarkGray)
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    dao.deleteFundBankAccount(acc)
                                    onDataChanged()
                                }
                            }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "حذف", tint = Color(0xFFB91C1C))
                            }
                        }
                    }
                }

                VoiceOutlinedTextField(value = bankTitle, onValueChange = { bankTitle = it }, label = "نام بانک (مثلاً بانک مهر ایران)", modifier = Modifier.fillMaxWidth())
                VoiceOutlinedTextField(value = bankSmsSender, onValueChange = { bankSmsSender = it }, label = "سرشماره پیامک بانک (مثلاً BankMehr)", modifier = Modifier.fillMaxWidth())
                VoiceOutlinedTextField(value = bankAccountNum, onValueChange = { bankAccountNum = it }, label = "شماره حساب یا کارت صندوق", isNumeric = true, modifier = Modifier.fillMaxWidth())

                OutlinedButton(
                    onClick = {
                        if (bankAccountNum.isNotBlank() || bankSmsSender.isNotBlank()) {
                            scope.launch {
                                dao.insertFundBankAccount(
                                    FundBankAccount(
                                        fundId = fund.fundId,
                                        bankTitle = bankTitle.trim().ifBlank { "بانک" },
                                        smsSender = bankSmsSender.trim(),
                                        accountNumber = bankAccountNum.trim()
                                    )
                                )
                                bankAccountNum = ""
                                feedbackMsg = "حساب بانکی جدید به صندوق اضافه شد."
                                onDataChanged()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.AddCard, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("افزودن حساب بانکی به صندوق")
                }
            }
        }

        // بخش چهارم: مشاهده و ویرایش کلیه اعضای ثبت‌شده این صندوق در بخش تنظیمات
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PeopleAlt, contentDescription = null, tint = EmeraldPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "لیست و ویرایش اعضای صندوق (${PersianFormatHelper.toPersianDigits(members.size.toString())} عضو)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = EmeraldDark
                    )
                }

                if (members.isEmpty()) {
                    Text("هنوز عضوی برای این صندوق ثبت نشده است.", fontSize = 12.sp, color = Color.Gray)
                } else {
                    members.forEach { member ->
                        val mAccounts = memberAccounts.filter { it.memberId == member.memberId }
                        val memberOwns = cycleOwns.filter { it.memberId == member.memberId }
                        val totalUnits = memberOwns.sumOf { it.percentage / 100.0 }
                        val wonUnits = memberOwns.filter { sharesMap[it.shareId]?.wonInMonth != null }.sumOf { it.percentage / 100.0 }
                        val remainingUnits = (totalUnits - wonUnits).coerceAtLeast(0.0)

                        Surface(
                            color = BackgroundLight,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = member.fullName + if (member.isManager) " (مدیر)" else "",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = EmeraldDark,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = { memberToEditInSettings = member },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("ویرایش اطلاعات", fontSize = 11.sp)
                                    }
                                }

                                Text(
                                    text = "سهام کل: ${PersianFormatHelper.formatShareUnits(totalUnits)} | برنده شده: ${PersianFormatHelper.formatShareUnits(wonUnits)} | باقی‌مانده: ${PersianFormatHelper.formatShareUnits(remainingUnits)}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = EmeraldPrimary
                                )
                                if (member.phoneNumber.isNotBlank()) {
                                    Text("همراه: ${PersianFormatHelper.toPersianDigits(member.phoneNumber)}", fontSize = 11.sp, color = Color.DarkGray)
                                }
                                if (member.shebaNumber.isNotBlank()) {
                                    Text("شبا: ${member.shebaNumber}", fontSize = 11.sp, color = Color.DarkGray)
                                }
                                if (mAccounts.isNotEmpty()) {
                                    Text(
                                        text = "حساب‌ها/کارت‌ها: " + mAccounts.joinToString(" | ") { PersianFormatHelper.toPersianDigits(it.accountOrCardIdentifier) },
                                        fontSize = 11.sp,
                                        color = Color.Gray
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // بخش پنجم: ثبت عضو جدید در این صندوق
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = EmeraldPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("افزودن عضو جدید به صندوق", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = EmeraldDark)
                    }
                    OutlinedButton(onClick = {
                        val pickIntent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                        contactPhonePickerLauncher.launch(pickIntent)
                    }) {
                        Icon(Icons.Rounded.Contacts, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("دفترچه تلفن", fontSize = 12.sp)
                    }
                }

                VoiceOutlinedTextField(value = newMemberName, onValueChange = { newMemberName = it }, label = "نام و نام خانوادگی", modifier = Modifier.fillMaxWidth())
                VoiceOutlinedTextField(
                    value = newMemberPhone,
                    onValueChange = { newMemberPhone = it },
                    label = "شماره همراه",
                    isNumeric = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                VoiceOutlinedTextField(
                    value = newMemberSheba,
                    onValueChange = { newMemberSheba = it.uppercase() },
                    label = "شماره شبا (IR...)",
                    modifier = Modifier.fillMaxWidth()
                )
                VoiceOutlinedTextField(
                    value = newMemberAccountsComma,
                    onValueChange = { newMemberAccountsComma = it },
                    label = "شماره حساب/کارت‌ها (چند حساب را با - جدا کنید)",
                    modifier = Modifier.fillMaxWidth()
                )
                VoiceOutlinedTextField(
                    value = newMemberSharesCount,
                    onValueChange = { newMemberSharesCount = it.filter { c -> c.isDigit() } },
                    label = "تعداد سهم مستقل (۰ اگر فقط شریک سهم مشترک است)",
                    isNumeric = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = newMemberIsManager, onCheckedChange = { newMemberIsManager = it })
                    Text("مدیر صندوق است (اولویت ماه اول)")
                }

                Button(
                    onClick = {
                        if (newMemberName.isNotBlank()) {
                            scope.launch {
                                val formattedSheba = if (newMemberSheba.isNotBlank() && !newMemberSheba.startsWith("IR")) {
                                    "IR${newMemberSheba.trim()}"
                                } else {
                                    newMemberSheba.trim()
                                }
                                val mId = dao.insertMember(
                                    Member(
                                        fundId = fund.fundId,
                                        fullName = newMemberName.trim(),
                                        phoneNumber = newMemberPhone.trim(),
                                        shebaNumber = formattedSheba,
                                        isManager = newMemberIsManager
                                    )
                                )
                                newMemberAccountsComma.split("-", ",", "،")
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                                    .forEach { accNum ->
                                        dao.insertMemberAccount(
                                            MemberAccount(memberId = mId, accountOrCardIdentifier = accNum)
                                        )
                                    }

                                val count = (newMemberSharesCount.toIntOrNull() ?: 0).coerceAtLeast(0)
                                activeCycle?.let { cyc ->
                                    if (count > 0) {
                                        repeat(count) { idx ->
                                            val sId = dao.insertShare(
                                                Share(
                                                    cycleId = cyc.cycleId,
                                                    shareLabel = "سهم مستقل ${newMemberName.trim()}",
                                                    isSharedGroup = false,
                                                    isManagerPriority = (idx == 0 && newMemberIsManager)
                                                )
                                            )
                                            dao.insertShareOwnerships(
                                                listOf(ShareOwnership(shareId = sId, memberId = mId, percentage = 100.0))
                                            )
                                        }
                                        val updatedTotalShares = allShares.size + count
                                        val newTotalMonths = (updatedTotalShares / cyc.winnersPerMonth).coerceAtLeast(1)
                                        dao.updateCycle(cyc.copy(totalMonths = newTotalMonths))
                                    }
                                }

                                feedbackMsg = "عضو «$newMemberName» ثبت شد."
                                newMemberName = ""
                                newMemberPhone = ""
                                newMemberSheba = ""
                                newMemberAccountsComma = ""
                                newMemberSharesCount = "1"
                                newMemberIsManager = false
                                onDataChanged()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Icon(Icons.Rounded.AddCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ثبت عضو در صندوق")
                }

                if (activeCycle != null && members.size >= 2) {
                    OutlinedButton(
                        onClick = { showSharedGroupDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.GroupWork, contentDescription = null, tint = NavyAccent)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تعریف سهم مشترک (تقسیم ۱ سهم بین چند عضو)", color = NavyAccent, fontSize = 12.sp)
                    }
                }
            }
        }

        // بخش ششم: شروع دوره جدید
        if (activeCycle == null) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("شروع دوره جدید برای «${fund.fundName}»", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = EmeraldDark)

                    VoiceOutlinedTextField(
                        value = shareAmountRialStr,
                        onValueChange = { shareAmountRialStr = it.filter { c -> c.isDigit() } },
                        label = "مبلغ هر سهم کامل (به ریال وارد کنید)",
                        isNumeric = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = PersianFormatHelper.rialInputToTomanWords(shareAmountRialStr),
                        color = EmeraldPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )

                    VoiceOutlinedTextField(
                        value = winnersPerMonthStr,
                        onValueChange = { winnersPerMonthStr = it.filter { c -> c.isDigit() } },
                        label = "تعداد سهم قابل قرعه‌کشی در هر ماه",
                        isNumeric = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            if (members.isEmpty()) {
                                feedbackMsg = "ابتدا اعضای این صندوق را در بخش بالا ثبت کنید."
                                return@Button
                            }
                            scope.launch {
                                val nextCycleNum = (allCycles.maxOfOrNull { it.cycleNumber } ?: 0) + 1
                                val wPerMonth = (winnersPerMonthStr.toIntOrNull() ?: 1).coerceAtLeast(1)
                                val totalMonths = (members.size / wPerMonth).coerceAtLeast(1)
                                val cId = dao.insertCycle(
                                    Cycle(
                                        fundId = fund.fundId,
                                        cycleNumber = nextCycleNum,
                                        shareAmountRial = shareAmountRialStr.toLongOrNull() ?: 10000000L,
                                        winnersPerMonth = wPerMonth,
                                        totalMonths = totalMonths
                                    )
                                )
                                var managerSet = false
                                members.forEach { m ->
                                    val setPrio = !managerSet && m.isManager
                                    if (setPrio) managerSet = true
                                    val sId = dao.insertShare(
                                        Share(
                                            cycleId = cId,
                                            shareLabel = "سهم مستقل ${m.fullName}",
                                            isSharedGroup = false,
                                            isManagerPriority = setPrio
                                        )
                                    )
                                    dao.insertShareOwnerships(
                                        listOf(ShareOwnership(shareId = sId, memberId = m.memberId, percentage = 100.0))
                                    )
                                }
                                feedbackMsg = "دوره شماره $nextCycleNum با موفقیت آغاز شد."
                                onDataChanged()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = GoldAccent)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("شروع رسمی دوره", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // بخش هفتم: پشتیبان‌گیری
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = NavyAccent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("پشتیبان‌گیری از اطلاعات صندوق", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = EmeraldDark)
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val backupSummary = buildString {
                                appendLine("=== پشتیبان سامانه هم‌سود ===")
                                appendLine("صندوق: ${fund.fundName}")
                                appendLine("اعضا:")
                                members.forEach { m ->
                                    appendLine("- ${m.fullName} | تلفن: ${m.phoneNumber} | شبا: ${m.shebaNumber}")
                                }
                            }
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                putExtra(Intent.EXTRA_SUBJECT, "پشتیبان اطلاعات ${fund.fundName}")
                                putExtra(Intent.EXTRA_TEXT, backupSummary)
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "ذخیره یا ارسال نسخه پشتیبان"))
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Backup, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تهیه و ارسال فایل پشتیبان")
                }
            }
        }

        if (feedbackMsg.isNotEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = EmeraldContainer), modifier = Modifier.fillMaxWidth()) {
                Text(feedbackMsg, modifier = Modifier.padding(12.dp), color = EmeraldDark, fontSize = 13.sp)
            }
        }
    }

    if (memberToEditInSettings != null) {
        EditMemberDialog(
            member = memberToEditInSettings!!,
            existingAccounts = memberAccounts.filter { it.memberId == memberToEditInSettings!!.memberId },
            dao = dao,
            onDismiss = { memberToEditInSettings = null },
            onSaved = {
                scope.launch {
                    feedbackMsg = "اطلاعات عضو «${memberToEditInSettings!!.fullName}» به‌روزرسانی شد."
                    memberToEditInSettings = null
                    onDataChanged()
                }
            }
        )
    }

    if (showSharedGroupDialog && activeCycle != null) {
        CreateSharedShareDialog(
            members = members,
            onDismiss = { showSharedGroupDialog = false },
            onConfirm = { label, selectedPartners ->
                scope.launch {
                    val newShareId = dao.insertShare(
                        Share(
                            cycleId = activeCycle.cycleId,
                            shareLabel = label.ifBlank { "گروه مشترک" },
                            isSharedGroup = true,
                            isManagerPriority = false
                        )
                    )
                    val ownerships = selectedPartners.map { (mId, pct) ->
                        ShareOwnership(shareId = newShareId, memberId = mId, percentage = pct)
                    }
                    dao.insertShareOwnerships(ownerships)

                    val updatedTotalShares = allShares.size + 1
                    val newTotalMonths = (updatedTotalShares / activeCycle.winnersPerMonth).coerceAtLeast(1)
                    dao.updateCycle(activeCycle.copy(totalMonths = newTotalMonths))

                    feedbackMsg = "سهم مشترک «$label» بین ${selectedPartners.size} عضو ایجاد شد."
                    showSharedGroupDialog = false
                    onDataChanged()
                }
            }
        )
    }
}

@Composable
fun CreateSharedShareDialog(
    members: List<Member>,
    onDismiss: () -> Unit,
    onConfirm: (String, List<Pair<Long, Double>>) -> Unit
) {
    var groupLabel by remember { mutableStateOf("گروه مشترک ۱") }
    val percentagesMap = remember { mutableStateMapOf<Long, String>() }
    val totalPercent = percentagesMap.values.sumOf { it.toDoubleOrNull() ?: 0.0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعریف سهم مشترک (تقسیم ۱ سهم)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("جمع درصد شرکا باید دقیقاً ۱۰۰٪ باشد:", fontSize = 12.sp, color = Color.DarkGray)
                VoiceOutlinedTextField(value = groupLabel, onValueChange = { groupLabel = it }, label = "عنوان سهم مشترک", modifier = Modifier.fillMaxWidth())
                HorizontalDivider()

                members.forEach { m ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(m.fullName, modifier = Modifier.weight(1f), fontSize = 13.sp)
                        OutlinedTextField(
                            value = percentagesMap[m.memberId] ?: "",
                            onValueChange = { percentagesMap[m.memberId] = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("درصد٪", fontSize = 11.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(100.dp)
                        )
                    }
                }

                Text(
                    text = "مجموع درصد وارد شده: ${PersianFormatHelper.toPersianDigits(totalPercent.toInt().toString())}٪",
                    color = if (totalPercent == 100.0) EmeraldPrimary else Color(0xFFB91C1C),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        },
        confirmButton = {
            Button(
                enabled = (totalPercent == 100.0),
                onClick = {
                    val partners = percentagesMap.mapNotNull { (mId, pctStr) ->
                        val p = pctStr.toDoubleOrNull() ?: 0.0
                        if (p > 0.0) (mId to p) else null
                    }
                    if (partners.size >= 2) {
                        onConfirm(groupLabel, partners)
                    }
                }
            ) { Text("ثبت سهم مشترک") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

@Composable
fun ManualSettlementDialog(
    members: List<Member>,
    defaultAmountRial: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long) -> Unit
) {
    var selectedMemberId by remember { mutableStateOf(members.firstOrNull()?.memberId ?: 0L) }
    var amountRialText by remember { mutableStateOf(defaultAmountRial.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت تسویه دستی / نقدی عضو") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("عضو مورد نظر را انتخاب کنید:")
                members.forEach { member ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = selectedMemberId == member.memberId,
                            onClick = { selectedMemberId = member.memberId }
                        )
                        Text(member.fullName)
                    }
                }
                VoiceOutlinedTextField(
                    value = amountRialText,
                    onValueChange = { amountRialText = it.filter { c -> c.isDigit() } },
                    label = "مبلغ واریزی (به ریال وارد کنید)",
                    isNumeric = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Text(
                    text = PersianFormatHelper.rialInputToTomanWords(amountRialText),
                    color = EmeraldPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = amountRialText.toLongOrNull() ?: defaultAmountRial
                if (selectedMemberId != 0L) onConfirm(selectedMemberId, amt)
            }) { Text("ثبت پرداخت") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

package com.hamsood.fundmanager.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
    var selectedTab by remember { mutableIntStateOf(0) }
    var activeCycle by remember { mutableStateOf<Cycle?>(null) }
    var allCycles by remember { mutableStateOf<List<Cycle>>(emptyList()) }
    var settings by remember { mutableStateOf<FundSettings?>(null) }
    var allShares by remember { mutableStateOf<List<Share>>(emptyList()) }
    var allOwnerships by remember { mutableStateOf<List<ShareOwnership>>(emptyList()) }
    var payoutRecords by remember { mutableStateOf<List<WinnerPayoutRecord>>(emptyList()) }
    var cycleTransactions by remember { mutableStateOf<List<FundTransaction>>(emptyList()) }
    var allTransactions by remember { mutableStateOf<List<FundTransaction>>(emptyList()) }
    var memberAccounts by remember { mutableStateOf<List<MemberAccount>>(emptyList()) }
    val members by dao.getAllMembersFlow().collectAsState(initial = emptyList())

    suspend fun refreshAllData() {
        settings = dao.getSettings()
        allCycles = dao.getAllCycles()
        memberAccounts = dao.getAllMemberAccounts()
        allTransactions = dao.getAllTransactions()
        allOwnerships = dao.getAllShareOwnerships()
        val cycle = dao.getActiveCycle()
        activeCycle = cycle
        if (cycle != null) {
            allShares = dao.getSharesByCycle(cycle.cycleId)
            cycleTransactions = dao.getTransactionsForCycle(cycle.cycleId)
            payoutRecords = dao.getPayoutRecordsForCycle(cycle.cycleId)
        }
    }

    LaunchedEffect(Unit) {
        refreshAllData()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AccountBalance,
                            contentDescription = null,
                            tint = GoldAccent,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = settings?.fundName?.ifBlank { "هم‌سود" } ?: "هم‌سود",
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp
                            )
                            Text(
                                text = PersianFormatHelper.getTodayFullPersianDate(),
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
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
                    icon = { Icon(Icons.Default.Dashboard, contentDescription = null) },
                    label = { Text("داشبورد", fontSize = 10.sp) }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Groups, contentDescription = null) },
                    label = { Text("اعضا و تسویه", fontSize = 10.sp) }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Sms, contentDescription = null) },
                    label = { Text("پیامک‌ها", fontSize = 10.sp) }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.ReceiptLong, contentDescription = null) },
                    label = { Text("گردش مالی", fontSize = 10.sp) }
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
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
            when (selectedTab) {
                0 -> DashboardTab(
                    activeCycle = activeCycle,
                    allShares = allShares,
                    allOwnerships = allOwnerships,
                    payoutRecords = payoutRecords,
                    cycleTransactions = cycleTransactions,
                    members = members,
                    dao = dao,
                    drawProcessor = drawProcessor,
                    onDataChanged = { refreshAllData() },
                    onNavigateToSettings = { selectedTab = 4 }
                )
                1 -> MembersStatusTab(
                    activeCycle = activeCycle,
                    members = members,
                    allShares = allShares,
                    allOwnerships = allOwnerships,
                    allTransactions = allTransactions
                )
                2 -> SmsManagerTab(
                    activeCycle = activeCycle,
                    cycleTransactions = cycleTransactions,
                    members = members,
                    dao = dao,
                    smsReader = smsReader,
                    onDataChanged = { refreshAllData() }
                )
                3 -> LedgerTab(
                    allTransactions = allTransactions,
                    members = members
                )
                4 -> SettingsTab(
                    dao = dao,
                    currentSettings = settings,
                    activeCycle = activeCycle,
                    members = members,
                    memberAccounts = memberAccounts,
                    allShares = allShares,
                    allOwnerships = allOwnerships,
                    onDataChanged = { refreshAllData() }
                )
            }
        }
    }
}

@Composable
fun DashboardTab(
    activeCycle: Cycle?,
    allShares: List<Share>,
    allOwnerships: List<ShareOwnership>,
    payoutRecords: List<WinnerPayoutRecord>,
    cycleTransactions: List<FundTransaction>,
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
            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(64.dp))
            Spacer(modifier = Modifier.height(12.dp))
            Text("هنوز دوره‌ای برای صندوق تعریف نشده است", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(modifier = Modifier.height(6.dp))
            Text("برای شروع، از بخش تنظیمات اطلاعات بانک و اعضای صندوق را وارد کنید.", color = Color.Gray, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onNavigateToSettings,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
            ) {
                Icon(Icons.Default.Settings, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("ورود به بخش تنظیمات")
            }
        }
        return
    }

    val membersMap = members.associateBy { it.memberId }
    val totalSharesCount = allShares.size
    val drawnSharesCount = allShares.count { it.wonInMonth != null }
    val remainingSharesCount = totalSharesCount - drawnSharesCount
    val progressRatio = if (totalSharesCount > 0) drawnSharesCount.toFloat() / totalSharesCount.toFloat() else 0f

    val totalMonthlyExpectedRial = totalSharesCount * activeCycle.shareAmountRial
    val collectedThisMonthRial = cycleTransactions
        .filter { it.monthNumber == activeCycle.currentMonth && it.type == TransactionType.DEPOSIT }
        .sumOf { it.amountRial }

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
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "دوره شماره ${PersianFormatHelper.toPersianDigits(activeCycle.cycleNumber.toString())}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                            Surface(color = GoldAccent, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = "ماه ${PersianFormatHelper.toPersianDigits(activeCycle.currentMonth.toString())} از ${PersianFormatHelper.toPersianDigits(activeCycle.totalMonths.toString())}",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Text(
                            text = "مبلغ هر سهم کامل: ${PersianFormatHelper.formatRialAsToman(activeCycle.shareAmountRial)}",
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 14.sp
                        )
                        Text(
                            text = "کل مبلغ ماهانه صندوق: ${PersianFormatHelper.formatRialAsToman(totalMonthlyExpectedRial)}",
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 14.sp
                        )
                        Text(
                            text = "موجودی جمع‌آوری‌شده این ماه: ${PersianFormatHelper.formatRialAsToman(collectedThisMonthRial)}",
                            color = Color(0xFFA7F3D0),
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PieChart, contentDescription = null, tint = EmeraldPrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("وضعیت قرعه‌کشی فیزیکی دوره", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = EmeraldDark)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatBadge("کل سهم‌های دوره", PersianFormatHelper.toPersianDigits(totalSharesCount.toString()), Color(0xFF334155))
                        StatBadge("قرعه‌های کشیده‌شده", PersianFormatHelper.toPersianDigits(drawnSharesCount.toString()), EmeraldPrimary)
                        StatBadge("قرعه‌های باقی‌مانده", PersianFormatHelper.toPersianDigits(remainingSharesCount.toString()), GoldAccent)
                    }

                    LinearProgressIndicator(
                        progress = { progressRatio },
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
                    Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تسویه دستی عضو", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = { showPhysicalWinnerSelectDialog = true },
                    modifier = Modifier
                        .weight(1.3f)
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldAccent)
                ) {
                    Icon(Icons.Default.HowToReg, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ثبت برندگان قرعه‌کشی فیزیکی",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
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
                Text(
                    text = "مراحل واریز وجه به برندگان و پیامک تبریک:",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = EmeraldDark
                )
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
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "شبا: ${winnerMember!!.shebaNumber}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1E293B),
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = { copyTextToClipboard(context, "شماره شبا", winnerMember.shebaNumber) }
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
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
                                        text = "متن پیامک تبریک (شماره: ${PersianFormatHelper.toPersianDigits(winnerMember?.phoneNumber ?: "ثبت نشده")})",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldDark
                                    )
                                    TextButton(
                                        onClick = { copyTextToClipboard(context, "متن پیامک تبریک", rec.congratulationSmsText) }
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("کپی متن پیامک", fontSize = 12.sp)
                                    }
                                }
                                Text(
                                    text = rec.congratulationSmsText,
                                    fontSize = 11.sp,
                                    color = Color.DarkGray
                                )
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
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تأیید انجام واریز وجه از صندوق به برنده", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        } else if (rec.transferDate != null) {
                            Text(
                                text = "تاریخ تسویه و انتقال وجه: ${PersianFormatHelper.formatTimestampPersian(rec.transferDate)}",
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
            allShares = allShares,
            allOwnerships = allOwnerships,
            membersMap = membersMap,
            onDismiss = { showPhysicalWinnerSelectDialog = false },
            onConfirmWinners = { chosenShares ->
                scope.launch {
                    val res = drawProcessor.recordPhysicalDrawWinners(activeCycle, chosenShares)
                    res.onSuccess {
                        statusMessage = "برندگان قرعه‌کشی فیزیکی ثبت شدند. متن پیامک تبریک و وضعیت واریز وجه در پایین نمایش داده شد."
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
fun SelectPhysicalWinnersDialog(
    cycle: Cycle,
    allShares: List<Share>,
    allOwnerships: List<ShareOwnership>,
    membersMap: Map<Long, Member>,
    onDismiss: () -> Unit,
    onConfirmWinners: (List<Share>) -> Unit
) {
    val eligibleShares = allShares.filter { it.wonInMonth == null }
    val ownershipsByShare = allOwnerships.groupBy { it.shareId }

    val initialSelected = remember(cycle.cycleId, cycle.currentMonth) {
        if (cycle.currentMonth == 1) {
            val prio = mutableListOf<Long>()
            eligibleShares.firstOrNull { it.isManagerPriority }?.let { prio.add(it.shareId) }
            val rem = cycle.winnersPerMonth - prio.size
            if (rem > 0) {
                prio.addAll(eligibleShares.filter { it.isPrevCycleLastWinner && it.shareId !in prio }.take(rem).map { it.shareId })
            }
            prio
        } else {
            emptyList()
        }
    }

    val selectedIds = remember { mutableStateListOf<Long>().apply { addAll(initialSelected) } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("ثبت برندگان قرعه‌کشی فیزیکی (ماه ${PersianFormatHelper.toPersianDigits(cycle.currentMonth.toString())})")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "تعداد ${PersianFormatHelper.toPersianDigits(cycle.winnersPerMonth.toString())} سهم برنده شده در قرعه‌کشی حضوری را انتخاب کنید (${PersianFormatHelper.toPersianDigits(selectedIds.size.toString())} انتخاب شده):",
                    fontSize = 12.sp,
                    color = EmeraldDark,
                    fontWeight = FontWeight.Bold
                )
                HorizontalDivider()

                eligibleShares.forEach { share ->
                    val owners = ownershipsByShare[share.shareId] ?: emptyList()
                    val title = if (share.isSharedGroup) {
                        val partners = owners.joinToString(" + ") { o ->
                            "${membersMap[o.memberId]?.fullName ?: "عضو"} (${o.percentage.toInt()}٪)"
                        }
                        "سهم مشترک [${share.shareLabel}]: $partners"
                    } else {
                        val ownerName = owners.firstOrNull()?.let { membersMap[it.memberId]?.fullName } ?: share.shareLabel
                        "سهم مستقل: $ownerName"
                    }

                    val priorityBadge = when {
                        share.isManagerPriority && cycle.currentMonth == 1 -> " [اولویت مدیر]"
                        share.isPrevCycleLastWinner && cycle.currentMonth == 1 -> " [اولویت دوره قبل]"
                        else -> ""
                    }

                    val isChecked = share.shareId in selectedIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (isChecked) {
                                    selectedIds.remove(share.shareId)
                                } else if (selectedIds.size < cycle.winnersPerMonth) {
                                    selectedIds.add(share.shareId)
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                if (checked && selectedIds.size < cycle.winnersPerMonth) {
                                    selectedIds.add(share.shareId)
                                } else if (!checked) {
                                    selectedIds.remove(share.shareId)
                                }
                            }
                        )
                        Text(
                            text = title + priorityBadge,
                            fontSize = 13.sp,
                            fontWeight = if (priorityBadge.isNotEmpty()) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = (selectedIds.size == cycle.winnersPerMonth),
                onClick = {
                    val chosen = eligibleShares.filter { it.shareId in selectedIds }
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
fun MembersStatusTab(
    activeCycle: Cycle?,
    members: List<Member>,
    allShares: List<Share>,
    allOwnerships: List<ShareOwnership>,
    allTransactions: List<FundTransaction>
) {
    val context = LocalContext.current
    var selectedMemberForHistory by remember { mutableStateOf<Member?>(null) }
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
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Groups, contentDescription = null, tint = EmeraldPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("وضعیت سهام، شبا و تسویه ماهانه اعضا", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = EmeraldDark)
                    }
                    Text(
                        text = "برای مشاهده ریز سوابق واریز و دریافت وام هر فرد، روی کارت او کلیک کنید.",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }
            }
        }

        items(members) { member ->
            val memberOwns = cycleOwnerships.filter { it.memberId == member.memberId }
            val totalUnits = memberOwns.sumOf { it.percentage / 100.0 }
            val expectedMonthlyRial = if (activeCycle != null) (totalUnits * activeCycle.shareAmountRial).roundToLong() else 0L
            val paidThisMonthRial = if (activeCycle != null) {
                allTransactions.filter {
                    it.cycleId == activeCycle.cycleId &&
                        it.monthNumber == activeCycle.currentMonth &&
                        it.memberId == member.memberId &&
                        it.type == TransactionType.DEPOSIT
                }.sumOf { it.amountRial }
            } else 0L

            val isSettled = expectedMonthlyRial > 0L && paidThisMonthRial >= expectedMonthlyRial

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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = EmeraldPrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = member.fullName + if (member.isManager) " (مدیر)" else "",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }

                        Surface(
                            color = if (isSettled) EmeraldContainer else Color(0xFFFEF3C7),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isSettled) Icons.Default.CheckCircle else Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = if (isSettled) EmeraldDark else Color(0xFFB45309),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isSettled) "تسویه ماه جاری" else "در انتظار تسویه",
                                    color = if (isSettled) EmeraldDark else Color(0xFFB45309),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    Text(
                        text = "مجموع سهام: ${PersianFormatHelper.formatShareUnits(totalUnits)} سهم | تعهد ماه جاری: ${PersianFormatHelper.formatRialAsToman(expectedMonthlyRial)}",
                        fontSize = 13.sp,
                        color = Color.DarkGray
                    )
                    Text(
                        text = "پرداخت‌شده در ماه جاری: ${PersianFormatHelper.formatRialAsToman(paidThisMonthRial)}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSettled) EmeraldPrimary else Color(0xFFB45309)
                    )

                    if (member.shebaNumber.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("شبا: ${member.shebaNumber}", fontSize = 12.sp, color = Color(0xFF334155))
                            TextButton(onClick = { copyTextToClipboard(context, "شماره شبا", member.shebaNumber) }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("کپی شبا", fontSize = 11.sp)
                            }
                        }
                    }

                    sharedDependencies.forEach { dep ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Link, contentDescription = null, tint = Color(0xFF0369A1), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(dep, fontSize = 12.sp, color = Color(0xFF0369A1), fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }

    if (selectedMemberForHistory != null) {
        val m = selectedMemberForHistory!!
        val memberTxs = allTransactions.filter { it.memberId == m.memberId }
        val totalDeposits = memberTxs.filter { it.type == TransactionType.DEPOSIT }.sumOf { it.amountRial }
        val totalPayouts = memberTxs.filter { it.type == TransactionType.PAYOUT }.sumOf { it.amountRial }

        AlertDialog(
            onDismissRequest = { selectedMemberForHistory = null },
            title = { Text("سوابق مالی: ${m.fullName}") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("مجموع واریزی‌های عضو: ${PersianFormatHelper.formatRialAsToman(totalDeposits)}", color = EmeraldPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("مجموع وام واریزشده به عضو: ${PersianFormatHelper.formatRialAsToman(totalPayouts)}", color = Color(0xFFB91C1C), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    HorizontalDivider()

                    if (memberTxs.isEmpty()) {
                        Text("هنوز تراکنشی برای این عضو ثبت نشده است.", fontSize = 12.sp, color = Color.Gray)
                    } else {
                        memberTxs.forEach { tx ->
                            val isDep = tx.type == TransactionType.DEPOSIT
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                Text(
                                    text = (if (isDep) "واریز (+): " else "واریز وام به عضو (-): ") + PersianFormatHelper.formatRialAsToman(tx.amountRial),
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
fun SmsManagerTab(
    activeCycle: Cycle?,
    cycleTransactions: List<FundTransaction>,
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
                val res = smsReader.syncCurrentMonthSmsTransactions(
                    cycleId = activeCycle.cycleId,
                    monthNumber = activeCycle.currentMonth
                )
                res.onSuccess { count ->
                    message = if (count > 0) {
                        "${PersianFormatHelper.toPersianDigits(count.toString())} پیامک واریزی مربوط به ماه جاری خوانده شد."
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
        cycleTransactions.filter { it.source == PaymentSource.SMS_AUTO && it.monthNumber == activeCycle.currentMonth }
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
                            val res = smsReader.syncCurrentMonthSmsTransactions(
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
                Icon(Icons.Default.Sync, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("بررسی پیامک‌های واریزی ماه جاری", fontWeight = FontWeight.Bold)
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
                        text = "شماره حساب/کارت مبدا: ${PersianFormatHelper.toPersianDigits(tx.senderIdentifier ?: "نامشخص")}",
                        fontSize = 12.sp,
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
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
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
                                Icon(Icons.Default.Warning, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(18.dp))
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
                    message = "پیامک به نام «${selectedMember.fullName}» ثبت و در موجودی او لحاظ شد."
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
                    Text("ذخیره این شماره حساب برای شناسایی خودکار در ماه‌های بعد", fontSize = 12.sp)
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
    allTransactions: List<FundTransaction>,
    members: List<Member>
) {
    val context = LocalContext.current
    val membersMap = members.associateBy { it.memberId }

    val totalInRial = allTransactions.filter { it.type == TransactionType.DEPOSIT }.sumOf { it.amountRial }
    val totalOutRial = allTransactions.filter { it.type == TransactionType.PAYOUT }.sumOf { it.amountRial }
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
                        Text("گردش مالی کل صندوق", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = EmeraldDark)
                        Button(
                            onClick = { exportTransactionsCsv(context, allTransactions, membersMap) },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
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

        items(allTransactions) { tx ->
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
        putExtra(Intent.EXTRA_SUBJECT, "گزارش گردش مالی صندوق هم‌سود")
        putExtra(Intent.EXTRA_TEXT, sb.toString())
        type = "text/plain"
    }
    context.startActivity(Intent.createChooser(sendIntent, "ارسال گزارش گردش مالی"))
}

@Composable
fun SettingsTab(
    dao: FundDao,
    currentSettings: FundSettings?,
    activeCycle: Cycle?,
    members: List<Member>,
    memberAccounts: List<MemberAccount>,
    allShares: List<Share>,
    allOwnerships: List<ShareOwnership>,
    onDataChanged: suspend () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fundName by remember(currentSettings) { mutableStateOf(currentSettings?.fundName ?: "صندوق خانوادگی هم‌سود") }
    var smsSender by remember(currentSettings) { mutableStateOf(currentSettings?.targetSmsSender ?: "BankMehr") }
    var fundAccount by remember(currentSettings) { mutableStateOf(currentSettings?.targetAccountNumber ?: "") }
    var expectedMembersStr by remember(currentSettings) {
        mutableStateOf(if ((currentSettings?.expectedMembersCount ?: 0) > 0) currentSettings!!.expectedMembersCount.toString() else "")
    }
    var fingerprintEnabled by remember(currentSettings) { mutableStateOf(currentSettings?.fingerprintEnabled ?: true) }

    var shareAmountRialStr by remember(activeCycle) {
        mutableStateOf(activeCycle?.shareAmountRial?.toString() ?: "10000000")
    }
    var winnersPerMonthStr by remember(activeCycle) {
        mutableStateOf(activeCycle?.winnersPerMonth?.toString() ?: "2")
    }

    var newMemberName by remember { mutableStateOf("") }
    var newMemberPhone by remember { mutableStateOf("") }
    var newMemberSheba by remember { mutableStateOf("") }
    var newMemberAccount by remember { mutableStateOf("") }
    var newMemberSharesCount by remember { mutableStateOf("1") }
    var newMemberIsManager by remember { mutableStateOf(false) }

    var showSharedGroupDialog by remember { mutableStateOf(false) }
    var memberToEditSheba by remember { mutableStateOf<Member?>(null) }
    var feedbackMsg by remember { mutableStateOf("") }

    val contactPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickContact()
    ) { contactUri: Uri? ->
        contactUri?.let { uri ->
            val cursor = context.contentResolver.query(uri, null, null, null, null)
            cursor?.use {
                if (it.moveToFirst()) {
                    val nameIdx = it.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
                    val idIdx = it.getColumnIndex(ContactsContract.Contacts._ID)
                    val hasPhoneIdx = it.getColumnIndex(ContactsContract.Contacts.HAS_PHONE_NUMBER)

                    if (nameIdx != -1) newMemberName = it.getString(nameIdx) ?: ""
                    val contactId = if (idIdx != -1) it.getString(idIdx) else null
                    val hasPhone = if (hasPhoneIdx != -1) it.getInt(hasPhoneIdx) > 0 else false

                    if (hasPhone && contactId != null) {
                        val phoneCursor = context.contentResolver.query(
                            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                            null,
                            "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                            arrayOf(contactId),
                            null
                        )
                        phoneCursor?.use { pc ->
                            if (pc.moveToFirst()) {
                                val numIdx = pc.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                                if (numIdx != -1) {
                                    newMemberPhone = pc.getString(numIdx)?.replace(" ", "")?.replace("-", "") ?: ""
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AccountBalance, contentDescription = null, tint = EmeraldPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("اطلاعات و تنظیمات صندوق", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = EmeraldDark)
                }

                VoiceOutlinedTextField(value = fundName, onValueChange = { fundName = it }, label = "نام صندوق", modifier = Modifier.fillMaxWidth())
                VoiceOutlinedTextField(value = smsSender, onValueChange = { smsSender = it }, label = "سرشماره پیامک بانک", modifier = Modifier.fillMaxWidth())
                VoiceOutlinedTextField(value = fundAccount, onValueChange = { fundAccount = it }, label = "شماره حساب اختصاصی صندوق", isNumeric = true, modifier = Modifier.fillMaxWidth())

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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("قفل ورود با اثر انگشت", fontSize = 14.sp)
                    Switch(checked = fingerprintEnabled, onCheckedChange = { fingerprintEnabled = it })
                }

                Button(
                    onClick = {
                        scope.launch {
                            val managerId = members.firstOrNull { it.isManager }?.memberId ?: 1L
                            dao.saveSettings(
                                FundSettings(
                                    fundName = fundName,
                                    targetSmsSender = smsSender,
                                    targetAccountNumber = fundAccount,
                                    expectedMembersCount = expectedMembersStr.toIntOrNull() ?: 0,
                                    managerMemberId = managerId,
                                    fingerprintEnabled = fingerprintEnabled
                                )
                            )
                            feedbackMsg = "تنظیمات صندوق ذخیره شد."
                            onDataChanged()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ذخیره تغییرات تنظیمات")
                }
            }
        }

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
                        Icon(Icons.Default.PersonAdd, contentDescription = null, tint = EmeraldPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ثبت عضو، شبا و سهام", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = EmeraldDark)
                    }
                    OutlinedButton(onClick = { contactPickerLauncher.launch(null) }) {
                        Icon(Icons.Default.Contacts, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("دفترچه تلفن", fontSize = 12.sp)
                    }
                }

                VoiceOutlinedTextField(value = newMemberName, onValueChange = { newMemberName = it }, label = "نام و نام خانوادگی", modifier = Modifier.fillMaxWidth())
                VoiceOutlinedTextField(
                    value = newMemberPhone,
                    onValueChange = { newMemberPhone = it },
                    label = "شماره همراه (جهت ارسال پیامک تبریک)",
                    isNumeric = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                VoiceOutlinedTextField(
                    value = newMemberSheba,
                    onValueChange = { newMemberSheba = it.uppercase() },
                    label = "شماره شبا اعلامی (مثلاً IR1201700000...)",
                    modifier = Modifier.fillMaxWidth()
                )
                VoiceOutlinedTextField(
                    value = newMemberAccount,
                    onValueChange = { newMemberAccount = it },
                    label = "شماره حساب یا ۴ رقم آخر کارت واریزکننده",
                    isNumeric = true,
                    modifier = Modifier.fillMaxWidth()
                )
                VoiceOutlinedTextField(
                    value = newMemberSharesCount,
                    onValueChange = { newMemberSharesCount = it.filter { c -> c.isDigit() } },
                    label = "تعداد سهم مستقل (عدد ۰ اگر فقط در سهم مشترک است)",
                    isNumeric = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = newMemberIsManager, onCheckedChange = { newMemberIsManager = it })
                    Text("مدیر صندوق است (دارای اولویت ماه اول)")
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
                                        fullName = newMemberName.trim(),
                                        phoneNumber = newMemberPhone.trim(),
                                        shebaNumber = formattedSheba,
                                        isManager = newMemberIsManager
                                    )
                                )
                                if (newMemberAccount.isNotBlank()) {
                                    dao.insertMemberAccount(
                                        MemberAccount(
                                            memberId = mId,
                                            accountOrCardIdentifier = newMemberAccount.trim()
                                        )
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
                                newMemberAccount = ""
                                newMemberSharesCount = "1"
                                newMemberIsManager = false
                                onDataChanged()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Icon(Icons.Default.AddCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ثبت عضو در صندوق")
                }

                if (activeCycle != null && members.size >= 2) {
                    OutlinedButton(
                        onClick = { showSharedGroupDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.GroupWork, contentDescription = null, tint = Color(0xFF0369A1))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تعریف سهم مشترک (تقسیم ۱ سهم بین چند عضو)", color = Color(0xFF0369A1), fontSize = 12.sp)
                    }
                }
            }
        }

        if (activeCycle == null) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("راه‌اندازی دوره اول صندوق", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = EmeraldDark)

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
                                feedbackMsg = "ابتدا اعضای صندوق را در بخش بالا ثبت کنید."
                                return@Button
                            }
                            scope.launch {
                                val wPerMonth = (winnersPerMonthStr.toIntOrNull() ?: 1).coerceAtLeast(1)
                                val totalMonths = (members.size / wPerMonth).coerceAtLeast(1)
                                val cId = dao.insertCycle(
                                    Cycle(
                                        cycleNumber = 1,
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
                                feedbackMsg = "دوره اول آغاز شد."
                                onDataChanged()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = GoldAccent)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("شروع رسمی دوره اول", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (feedbackMsg.isNotEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = EmeraldContainer), modifier = Modifier.fillMaxWidth()) {
                Text(feedbackMsg, modifier = Modifier.padding(12.dp), color = EmeraldDark, fontSize = 13.sp)
            }
        }

        if (members.isNotEmpty()) {
            val cycleShareIds = allShares.map { it.shareId }.toSet()
            val cycleOwns = allOwnerships.filter { it.shareId in cycleShareIds }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "اعضای ثبت‌شده (${PersianFormatHelper.toPersianDigits(members.size.toString())} عضو | ${PersianFormatHelper.toPersianDigits(allShares.size.toString())} سهم کل)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = EmeraldDark
                    )
                    HorizontalDivider()
                    members.forEach { member ->
                        val mAccounts = memberAccounts.filter { it.memberId == member.memberId }.joinToString("، ") { it.accountOrCardIdentifier }
                        val mUnits = cycleOwns.filter { it.memberId == member.memberId }.sumOf { it.percentage / 100.0 }
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = member.fullName + if (member.isManager) " (مدیر)" else "",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "${PersianFormatHelper.formatShareUnits(mUnits)} سهم",
                                    color = EmeraldPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            if (member.phoneNumber.isNotBlank()) {
                                Text("تلفن: ${PersianFormatHelper.toPersianDigits(member.phoneNumber)}", fontSize = 12.sp, color = Color.Gray)
                            }
                            if (mAccounts.isNotBlank()) {
                                Text("حساب/کارت واریز: ${PersianFormatHelper.toPersianDigits(mAccounts)}", fontSize = 12.sp, color = Color.Gray)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (member.shebaNumber.isNotBlank()) "شبا: ${member.shebaNumber}" else "شماره شبا ثبت نشده",
                                    fontSize = 12.sp,
                                    color = if (member.shebaNumber.isNotBlank()) Color(0xFF0F172A) else Color.Gray,
                                    modifier = Modifier.weight(1f)
                                )
                                Row {
                                    if (member.shebaNumber.isNotBlank()) {
                                        TextButton(onClick = { copyTextToClipboard(context, "شماره شبا", member.shebaNumber) }) {
                                            Text("کپی شبا", fontSize = 11.sp)
                                        }
                                    }
                                    TextButton(onClick = { memberToEditSheba = member }) {
                                        Text("ثبت/ویرایش شبا", fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = Color.LightGray.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }

    if (memberToEditSheba != null) {
        var shebaInput by remember { mutableStateOf(memberToEditSheba!!.shebaNumber) }
        AlertDialog(
            onDismissRequest = { memberToEditSheba = null },
            title = { Text("شماره شبا: ${memberToEditSheba!!.fullName}") },
            text = {
                VoiceOutlinedTextField(
                    value = shebaInput,
                    onValueChange = { shebaInput = it.uppercase() },
                    label = "شماره شبا (IR...)",
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        val clean = if (shebaInput.isNotBlank() && !shebaInput.startsWith("IR")) "IR${shebaInput.trim()}" else shebaInput.trim()
                        dao.updateMember(memberToEditSheba!!.copy(shebaNumber = clean))
                        feedbackMsg = "شماره شبا برای «${memberToEditSheba!!.fullName}» ذخیره شد."
                        memberToEditSheba = null
                        onDataChanged()
                    }
                }) { Text("ذخیره شبا") }
            },
            dismissButton = {
                TextButton(onClick = { memberToEditSheba = null }) { Text("انصراف") }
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
fun StatBadge(title: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = color)
        Text(text = title, fontSize = 11.sp, color = Color.Gray)
    }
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

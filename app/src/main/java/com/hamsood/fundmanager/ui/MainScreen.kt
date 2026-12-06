package com.hamsood.fundmanager.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import com.hamsood.fundmanager.domain.LotteryEngine
import com.hamsood.fundmanager.domain.MemberMonthlyPayout
import com.hamsood.fundmanager.sms.SmsTransactionReader
import com.hamsood.fundmanager.util.PersianFormatHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen(
    dao: FundDao,
    lotteryEngine: LotteryEngine,
    smsReader: SmsTransactionReader
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var activeCycle by remember { mutableStateOf<Cycle?>(null) }
    var allCycles by remember { mutableStateOf<List<Cycle>>(emptyList()) }
    var settings by remember { mutableStateOf<FundSettings?>(null) }
    var allShares by remember { mutableStateOf<List<Share>>(emptyList()) }
    var monthTransactions by remember { mutableStateOf<List<FundTransaction>>(emptyList()) }
    var allTransactions by remember { mutableStateOf<List<FundTransaction>>(emptyList()) }
    var memberAccounts by remember { mutableStateOf<List<MemberAccount>>(emptyList()) }
    val members by dao.getAllMembersFlow().collectAsState(initial = emptyList())

    suspend fun refreshAllData() {
        settings = dao.getSettings()
        allCycles = dao.getAllCycles()
        memberAccounts = dao.getAllMemberAccounts()
        allTransactions = dao.getAllTransactions()
        val cycle = dao.getActiveCycle()
        activeCycle = cycle
        if (cycle != null) {
            allShares = dao.getSharesByCycle(cycle.cycleId)
            monthTransactions = dao.getTransactionsForMonth(cycle.cycleId, cycle.currentMonth)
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
                    label = { Text("داشبورد", fontSize = 11.sp) }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Sms, contentDescription = null) },
                    label = { Text("پیامک‌ها", fontSize = 11.sp) }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.ReceiptLong, contentDescription = null) },
                    label = { Text("گردش مالی", fontSize = 11.sp) }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("تنظیمات", fontSize = 11.sp) }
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
                    monthTransactions = monthTransactions,
                    members = members,
                    dao = dao,
                    lotteryEngine = lotteryEngine,
                    onDataChanged = { refreshAllData() },
                    onNavigateToSettings = { selectedTab = 3 }
                )
                1 -> SmsManagerTab(
                    activeCycle = activeCycle,
                    monthTransactions = monthTransactions,
                    members = members,
                    dao = dao,
                    smsReader = smsReader,
                    onDataChanged = { refreshAllData() }
                )
                2 -> LedgerTab(
                    allTransactions = allTransactions,
                    members = members
                )
                3 -> SettingsTab(
                    dao = dao,
                    currentSettings = settings,
                    activeCycle = activeCycle,
                    allCycles = allCycles,
                    members = members,
                    memberAccounts = memberAccounts,
                    allShares = allShares,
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
    monthTransactions: List<FundTransaction>,
    members: List<Member>,
    dao: FundDao,
    lotteryEngine: LotteryEngine,
    onDataChanged: suspend () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var payouts by remember { mutableStateOf<List<MemberMonthlyPayout>>(emptyList()) }
    var statusMessage by remember { mutableStateOf("") }
    var showManualSettlementDialog by remember { mutableStateOf(false) }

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

    val totalSharesCount = allShares.size
    val drawnSharesCount = allShares.count { it.wonInMonth != null }
    val remainingSharesCount = totalSharesCount - drawnSharesCount
    val progressRatio = if (totalSharesCount > 0) drawnSharesCount.toFloat() / totalSharesCount.toFloat() else 0f

    val totalMonthlyExpectedRial = totalSharesCount * activeCycle.shareAmountRial
    val collectedThisMonthRial = monthTransactions
        .filter { it.type == TransactionType.DEPOSIT }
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
                            text = "مبلغ هر سهم: ${PersianFormatHelper.formatRialAsToman(activeCycle.shareAmountRial)}",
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
                        Text("وضعیت قرعه‌کشی دوره جاری", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = EmeraldDark)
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
                    Text("ثبت تسویه دستی", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        scope.launch {
                            val result = lotteryEngine.runMonthlyDrawAndProcessCycle(activeCycle)
                            result.onSuccess { list ->
                                payouts = list
                                statusMessage = "قرعه‌کشی انجام شد و مبالغ تسویه برندگان از موجودی ماه کسر و در گردش مالی ثبت گردید."
                                onDataChanged()
                            }.onFailure { err ->
                                statusMessage = "خطا: ${err.message}"
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1.3f)
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldAccent)
                ) {
                    Icon(Icons.Default.EmojiEvents, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (activeCycle.currentMonth == 1) "ثبت برندگان ماه اول" else "اجرای قرعه‌کشی",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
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

        if (payouts.isNotEmpty()) {
            item {
                Text("فیش پرداختی برندگان این ماه (به تومان):", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = EmeraldDark)
            }
            items(payouts) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("برنده: ${item.memberName}", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            "سهم برنده شده: ${PersianFormatHelper.toPersianDigits(item.wonSharesCountInThisMonth.toString())} سهم (از کل ${PersianFormatHelper.toPersianDigits(item.totalSharesInCycle.toString())} سهم)",
                            fontSize = 13.sp,
                            color = Color.DarkGray
                        )
                        Text(
                            "مبلغ قابل پرداخت: ${PersianFormatHelper.formatRialAsToman(item.payableAmountRial)}",
                            color = EmeraldPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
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
fun SmsManagerTab(
    activeCycle: Cycle?,
    monthTransactions: List<FundTransaction>,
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
                val res = smsReader.syncSmsTransactions(
                    cycleId = activeCycle.cycleId,
                    monthNumber = activeCycle.currentMonth,
                    fromTimestamp = System.currentTimeMillis() - (45L * 24 * 60 * 60 * 1000)
                )
                res.onSuccess { count ->
                    message = "${PersianFormatHelper.toPersianDigits(count.toString())} پیامک واریزی جدید خوانده شد."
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
    val smsDeposits = monthTransactions.filter { it.type == TransactionType.DEPOSIT }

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
                            val res = smsReader.syncSmsTransactions(
                                cycleId = activeCycle.cycleId,
                                monthNumber = activeCycle.currentMonth,
                                fromTimestamp = System.currentTimeMillis() - (45L * 24 * 60 * 60 * 1000)
                            )
                            res.onSuccess { count ->
                                message = "${PersianFormatHelper.toPersianDigits(count.toString())} پیامک واریزی جدید خوانده شد."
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
                Text("بارگذاری و اسکن پیامک‌های بانکی", fontWeight = FontWeight.Bold)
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
                text = "لیست واریزی‌های ماه جاری (${PersianFormatHelper.toPersianDigits(smsDeposits.size.toString())} مورد):",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = EmeraldDark
            )
        }

        items(smsDeposits) { tx ->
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
                        Text(text = tx.rawSmsBody, fontSize = 11.sp, color = Color.Gray, maxLines = 2)
                    }

                    if (assignedMember != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "واریزکننده: ${assignedMember.fullName}",
                                color = EmeraldDark,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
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
                    message = "تراکنش به نام «${selectedMember.fullName}» ثبت شد."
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
                Text("تأیید و ثبت در موجودی")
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
                        Text("خلاصه گردش مالی کل صندوق", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = EmeraldDark)
                        Button(
                            onClick = { exportTransactionsCsv(context, allTransactions, membersMap) },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("خروجی اکسل / اشتراک", fontSize = 12.sp)
                        }
                    }

                    Text("کل ورودی‌ها (واریز اعضا): ${PersianFormatHelper.formatRialAsToman(totalInRial)}", color = EmeraldPrimary, fontSize = 14.sp)
                    Text("کل خروجی‌ها (تسویه برندگان): ${PersianFormatHelper.formatRialAsToman(totalOutRial)}", color = Color(0xFFB91C1C), fontSize = 14.sp)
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
                            text = if (isDeposit) "واریز: $memberName" else "پرداخت وام: $memberName",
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
        val typeStr = if (tx.type == TransactionType.DEPOSIT) "واریز" else "پرداخت به برنده"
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
    allCycles: List<Cycle>,
    members: List<Member>,
    memberAccounts: List<MemberAccount>,
    allShares: List<Share>,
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
    var newMemberAccount by remember { mutableStateOf("") }
    var newMemberSharesCount by remember { mutableStateOf("1") }
    var newMemberIsManager by remember { mutableStateOf(false) }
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

                OutlinedTextField(value = fundName, onValueChange = { fundName = it }, label = { Text("نام صندوق") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = smsSender, onValueChange = { smsSender = it }, label = { Text("سرشماره پیامک بانک (مثلاً BankMehr)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = fundAccount, onValueChange = { fundAccount = it }, label = { Text("شماره حساب اختصاصی صندوق") }, modifier = Modifier.fillMaxWidth())

                OutlinedTextField(
                    value = expectedMembersStr,
                    onValueChange = { expectedMembersStr = it.filter { c -> c.isDigit() } },
                    label = { Text("تعداد کل اعضای هدف صندوق") },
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
                            feedbackMsg = "تنظیمات صندوق با موفقیت ذخیره شد."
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
                        Text("افزودن عضو جدید", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = EmeraldDark)
                    }
                    OutlinedButton(onClick = { contactPickerLauncher.launch(null) }) {
                        Icon(Icons.Default.Contacts, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("دفترچه تلفن", fontSize = 12.sp)
                    }
                }

                OutlinedTextField(value = newMemberName, onValueChange = { newMemberName = it }, label = { Text("نام و نام خانوادگی") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = newMemberPhone,
                    onValueChange = { newMemberPhone = it },
                    label = { Text("شماره همراه (جهت اطلاع‌رسانی)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newMemberAccount,
                    onValueChange = { newMemberAccount = it },
                    label = { Text("شماره حساب یا ۴ رقم آخر کارت") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newMemberSharesCount,
                    onValueChange = { newMemberSharesCount = it.filter { c -> c.isDigit() } },
                    label = { Text("تعداد سهم این عضو") },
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
                                val mId = dao.insertMember(
                                    Member(
                                        fullName = newMemberName.trim(),
                                        phoneNumber = newMemberPhone.trim(),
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
                                val count = (newMemberSharesCount.toIntOrNull() ?: 1).coerceAtLeast(1)
                                activeCycle?.let { cyc ->
                                    val newShares = List(count) { idx ->
                                        Share(
                                            cycleId = cyc.cycleId,
                                            memberId = mId,
                                            isManagerPriority = (idx == 0 && newMemberIsManager)
                                        )
                                    }
                                    dao.insertShares(newShares)
                                    val updatedTotalShares = allShares.size + count
                                    val newTotalMonths = (updatedTotalShares / cyc.winnersPerMonth).coerceAtLeast(1)
                                    dao.updateCycle(cyc.copy(totalMonths = newTotalMonths))
                                }

                                feedbackMsg = "عضو «$newMemberName» با $count سهم ثبت شد."
                                newMemberName = ""
                                newMemberPhone = ""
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

                    OutlinedTextField(
                        value = shareAmountRialStr,
                        onValueChange = { shareAmountRialStr = it.filter { c -> c.isDigit() } },
                        label = { Text("مبلغ هر سهم (به ریال وارد کنید)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = PersianFormatHelper.rialInputToTomanWords(shareAmountRialStr),
                        color = EmeraldPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )

                    OutlinedTextField(
                        value = winnersPerMonthStr,
                        onValueChange = { winnersPerMonthStr = it.filter { c -> c.isDigit() } },
                        label = { Text("تعداد سهم قابل قرعه‌کشی در هر ماه") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            if (members.isEmpty()) {
                                feedbackMsg = "ابتدا حداقل یک عضو را در بخش بالا ثبت کنید."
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
                                val shares = members.map { m ->
                                    val setPrio = !managerSet && m.isManager
                                    if (setPrio) managerSet = true
                                    Share(cycleId = cId, memberId = m.memberId, isManagerPriority = setPrio)
                                }
                                dao.insertShares(shares)
                                feedbackMsg = "دوره اول صندوق با موفقیت آغاز شد."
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
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "لیست اعضای ثبت‌شده (${PersianFormatHelper.toPersianDigits(members.size.toString())} عضو | ${PersianFormatHelper.toPersianDigits(allShares.size.toString())} سهم)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = EmeraldDark
                    )
                    HorizontalDivider()
                    members.forEach { member ->
                        val mAccounts = memberAccounts.filter { it.memberId == member.memberId }.joinToString("، ") { it.accountOrCardIdentifier }
                        val mSharesCount = allShares.count { it.memberId == member.memberId }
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
                                    text = "${PersianFormatHelper.toPersianDigits(mSharesCount.toString())} سهم",
                                    color = EmeraldPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            if (member.phoneNumber.isNotBlank()) {
                                Text("تلفن: ${PersianFormatHelper.toPersianDigits(member.phoneNumber)}", fontSize = 12.sp, color = Color.Gray)
                            }
                            if (mAccounts.isNotBlank()) {
                                Text("حساب/کارت: ${PersianFormatHelper.toPersianDigits(mAccounts)}", fontSize = 12.sp, color = Color.Gray)
                            }
                        }
                        HorizontalDivider(color = Color.LightGray.copy(alpha = 0.4f))
                    }
                }
            }
        }

        if (allCycles.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("تاریخچه دوره‌های صندوق", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = EmeraldDark)
                    allCycles.forEach { cyc ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("دوره ${PersianFormatHelper.toPersianDigits(cyc.cycleNumber.toString())} (${PersianFormatHelper.formatRialAsToman(cyc.shareAmountRial)})", fontSize = 13.sp)
                            Text(
                                text = if (cyc.status == CycleStatus.ACTIVE) "در حال اجرا" else "تکمیل‌شده",
                                color = if (cyc.status == CycleStatus.ACTIVE) EmeraldPrimary else Color.Gray,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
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
        title = { Text("ثبت تسویه دستی / نقدی") },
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
                OutlinedTextField(
                    value = amountRialText,
                    onValueChange = { amountRialText = it.filter { c -> c.isDigit() } },
                    label = { Text("مبلغ واریزی (به ریال وارد کنید)") },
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

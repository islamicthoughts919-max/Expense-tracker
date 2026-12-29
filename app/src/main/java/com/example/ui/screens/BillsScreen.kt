package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.db.BillReminderEntity
import com.example.data.model.BillFrequency
import com.example.data.model.BillKind
import com.example.domain.CurrencyFormatter
import com.example.domain.RecurringCandidate
import com.example.notifications.BillNotificationHelper
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.VaultCard
import com.example.ui.components.frostedBackdrop
import com.example.ui.theme.ExpenseTheme
import com.example.ui.viewmodel.MainUiState
import java.util.Calendar
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BillsScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onSaveBill: (BillReminderEntity) -> Unit,
    onDeleteBill: (String) -> Unit,
    onMarkPaid: (String) -> Unit,
    onTrackRecurring: (RecurringCandidate) -> Unit,
    onToggleRemindersEnabled: (Boolean) -> Unit,
    onSendTestNotification: () -> Unit
) {
    val ext = ExpenseTheme.extended
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    var editingBill by remember { mutableStateOf<BillReminderEntity?>(null) }
    var hasNotifPermission by remember { mutableStateOf(BillNotificationHelper.hasPermission(context)) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted) onToggleRemindersEnabled(true)
    }

    val now = System.currentTimeMillis()
    val todayStart = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    val trackedTitles = remember(state.billReminders) { state.billReminders.map { it.title.lowercase() }.toSet() }
    val untrackedRecurring = remember(state.analytics.recurringCandidates, trackedTitles) {
        state.analytics.recurringCandidates.filter { it.merchantName.lowercase() !in trackedTitles }
    }

    val activeEmis = state.billReminders.filter { it.kind == BillKind.EMI.name }
    val otherBills = state.billReminders.filter { it.kind != BillKind.EMI.name }
    val dueWithin30DaysTotal = state.billReminders.filter {
        it.enabled && !it.isPaidThisCycle && (it.nextDueAt - todayStart) <= 30L * 86_400_000L
    }.sumOf { it.amountMinorUnits }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .frostedBackdrop(
                baseColor = MaterialTheme.colorScheme.background,
                mintGlow = ext.backdropGlowMint,
                iceGlow = ext.backdropGlowIce,
                violetGlow = ext.backdropGlowViolet
            ),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("bills_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Bills & EMIs", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Reminders for cards, EMIs, subscriptions & utilities",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { editingBill = null; showAddDialog = true },
                    modifier = Modifier.testTag("bills_add_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add bill or EMI")
                }
            }
        }

        // Notification controls & monthly commitment hero
        item {
            VaultCard(cornerRadius = 24.dp, contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Due in next 30 days", style = MaterialTheme.typography.labelSmall, color = ext.textTertiary)
                        Text(
                            CurrencyFormatter.format(dueWithin30DaysTotal, showDecimals = false),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (hasNotifPermission && state.preferences.billRemindersEnabled) ext.income.copy(alpha = 0.14f) else ext.warningContainer
                    ) {
                        Text(
                            if (hasNotifPermission && state.preferences.billRemindersEnabled) "Alerts ON" else "Alerts OFF",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasNotifPermission && state.preferences.billRemindersEnabled) ext.income else ext.warning,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.NotificationsActive, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Bill reminder notifications", style = MaterialTheme.typography.bodyMedium)
                    }
                    Switch(
                        checked = state.preferences.billRemindersEnabled && hasNotifPermission,
                        onCheckedChange = { checked ->
                            if (checked && !hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onToggleRemindersEnabled(checked)
                            }
                        }
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onSendTestNotification()
                            }
                        },
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("Send test alert")
                    }
                    Button(
                        onClick = { editingBill = null; showAddDialog = true },
                        shape = RoundedCornerShape(50)
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add bill / EMI")
                    }
                }
            }
        }

        // Active EMIs section
        if (activeEmis.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Active EMIs & Loans",
                    subtitle = "Installment countdowns update automatically when marked paid"
                )
            }
            items(activeEmis, key = { it.id }) { bill ->
                BillReminderCard(
                    bill = bill,
                    todayStart = todayStart,
                    onEdit = { editingBill = bill; showAddDialog = true },
                    onMarkPaid = { onMarkPaid(bill.id) },
                    onDelete = { onDeleteBill(bill.id) }
                )
            }
        }

        // Upcoming Bills, Cards & Subscriptions
        if (otherBills.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Bills, Cards & Subscriptions",
                    subtitle = "Auto-detected from bank SMS reminders or added by you"
                )
            }
            items(otherBills, key = { it.id }) { bill ->
                BillReminderCard(
                    bill = bill,
                    todayStart = todayStart,
                    onEdit = { editingBill = bill; showAddDialog = true },
                    onMarkPaid = { onMarkPaid(bill.id) },
                    onDelete = { onDeleteBill(bill.id) }
                )
            }
        }

        // Empty state if nothing tracked yet
        if (state.billReminders.isEmpty() && untrackedRecurring.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.Schedule,
                    title = "No bills or EMIs tracked yet",
                    message = "Bank SMS due-date alerts and recurring EMIs are detected automatically during sync — or tap + to add one manually.",
                    actionLabel = "Add bill / EMI",
                    onAction = { editingBill = null; showAddDialog = true }
                )
            }
        }

        // Auto-detected recurring from ledger history
        if (untrackedRecurring.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Detected from your history",
                    subtitle = "Tap Track to turn into a bill reminder with notifications"
                )
            }
            items(untrackedRecurring, key = { "rec_${it.merchantName}_${it.lastDateMillis}" }) { rec ->
                VaultCard(cornerRadius = 22.dp, contentPadding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Autorenew, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.merchantName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "${rec.kind.label} · ${CurrencyFormatter.format(rec.averageAmountMinorUnits, showDecimals = false)} · every ~${rec.intervalDays}d",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { onTrackRecurring(rec) },
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text("Track")
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddEditBillDialog(
            initial = editingBill,
            onDismiss = { showAddDialog = false },
            onSave = { entity ->
                onSaveBill(entity)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun BillReminderCard(
    bill: BillReminderEntity,
    todayStart: Long,
    onEdit: () -> Unit,
    onMarkPaid: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = ExpenseTheme.extended
    val kind = runCatching { BillKind.valueOf(bill.kind) }.getOrDefault(BillKind.BILL)
    val daysUntilDue = ((bill.nextDueAt - todayStart) / 86_400_000L).toInt()
    val statusColor = when {
        daysUntilDue < 0 -> ext.expense
        daysUntilDue <= bill.remindDaysBefore -> ext.warning
        else -> ext.income
    }
    val dueText = when {
        daysUntilDue < 0 -> "Overdue ${-daysUntilDue}d"
        daysUntilDue == 0 -> "Due today"
        daysUntilDue == 1 -> "Due tomorrow"
        else -> "Due ${CurrencyFormatter.formatShortDate(bill.nextDueAt)} (${daysUntilDue}d)"
    }

    VaultCard(onClick = onEdit, cornerRadius = 22.dp, contentPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    when (kind) {
                        BillKind.CREDIT_CARD -> Icons.Rounded.CreditCard
                        BillKind.EMI -> Icons.Rounded.Schedule
                        else -> Icons.Rounded.ReceiptLong
                    },
                    contentDescription = kind.label,
                    tint = statusColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(bill.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                val meta = buildList {
                    add(kind.label)
                    add(dueText)
                    if (bill.autoPay) add("Auto-pay")
                    if (bill.source == "AUTO_SMS") add("From SMS")
                }
                Text(meta.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = statusColor)
            }
            Text(
                CurrencyFormatter.format(bill.amountMinorUnits, showDecimals = false),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
        }

        if (bill.totalInstallments != null && bill.totalInstallments > 0 && bill.remainingInstallments != null) {
            val paid = (bill.totalInstallments - bill.remainingInstallments).coerceIn(0, bill.totalInstallments)
            val progress = paid.toFloat() / bill.totalInstallments.toFloat()
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("$paid of ${bill.totalInstallments} EMIs paid", style = MaterialTheme.typography.labelSmall, color = ext.textTertiary)
                Text("${bill.remainingInstallments} left", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50))
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onMarkPaid,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Mark paid")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete reminder", tint = ext.textTertiary)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddEditBillDialog(
    initial: BillReminderEntity?,
    onDismiss: () -> Unit,
    onSave: (BillReminderEntity) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var amountText by remember { mutableStateOf(initial?.let { (it.amountMinorUnits / 100L).toString() }.orEmpty()) }
    var selectedKind by remember {
        mutableStateOf(initial?.kind?.let { runCatching { BillKind.valueOf(it) }.getOrNull() } ?: BillKind.BILL)
    }
    var selectedFreq by remember {
        mutableStateOf(initial?.frequency?.let { runCatching { BillFrequency.valueOf(it) }.getOrNull() } ?: BillFrequency.MONTHLY)
    }
    var dueDayText by remember { mutableStateOf((initial?.dueDayOfMonth ?: Calendar.getInstance().get(Calendar.DAY_OF_MONTH)).toString()) }
    var remindDays by remember { mutableIntStateOf(initial?.remindDaysBefore ?: 2) }
    var autoPay by remember { mutableStateOf(initial?.autoPay ?: false) }
    var totalEmisText by remember { mutableStateOf(initial?.totalInstallments?.toString().orEmpty()) }
    var remainingEmisText by remember { mutableStateOf(initial?.remainingInstallments?.toString().orEmpty()) }
    var accountLabel by remember { mutableStateOf(initial?.accountLabel.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add bill or EMI" else "Edit reminder") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title (e.g. HDFC Card, Home Loan EMI)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Type", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BillKind.entries.forEach { k ->
                        FilterChip(
                            selected = selectedKind == k,
                            onClick = { selectedKind = k },
                            label = { Text(k.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dueDayText,
                        onValueChange = { dueDayText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Due day (1-31)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = remindDays.toString(),
                        onValueChange = { remindDays = it.toIntOrNull()?.coerceIn(0, 14) ?: 2 },
                        label = { Text("Remind days before") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = accountLabel,
                    onValueChange = { accountLabel = it },
                    label = { Text("Card / Account (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BillFrequency.entries.forEach { f ->
                        FilterChip(
                            selected = selectedFreq == f,
                            onClick = { selectedFreq = f },
                            label = { Text(f.label) }
                        )
                    }
                }
                if (selectedKind == BillKind.EMI) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = totalEmisText,
                            onValueChange = { totalEmisText = it.filter(Char::isDigit).take(3) },
                            label = { Text("Total EMIs") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = remainingEmisText,
                            onValueChange = { remainingEmisText = it.filter(Char::isDigit).take(3) },
                            label = { Text("Left") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Auto-pay / Mandate", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = autoPay, onCheckedChange = { autoPay = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val minor = CurrencyFormatter.parseRupeesToMinorUnits(amountText) ?: return@Button
                if (title.isBlank() || minor <= 0L) return@Button
                val day = (dueDayText.toIntOrNull() ?: 1).coerceIn(1, 31)
                val nowCal = Calendar.getInstance()
                val dueCal = Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_MONTH, minOf(day, getActualMaximum(Calendar.DAY_OF_MONTH)))
                    set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                    if (timeInMillis < nowCal.timeInMillis - 86_400_000L) {
                        add(Calendar.MONTH, 1)
                        set(Calendar.DAY_OF_MONTH, minOf(day, getActualMaximum(Calendar.DAY_OF_MONTH)))
                    }
                }
                onSave(
                    BillReminderEntity(
                        id = initial?.id ?: "bill_${UUID.randomUUID().toString().take(10)}",
                        title = title.trim(),
                        kind = selectedKind.name,
                        amountMinorUnits = minor,
                        frequency = selectedFreq.name,
                        dueDayOfMonth = day,
                        nextDueAt = initial?.nextDueAt?.takeIf { initial.dueDayOfMonth == day } ?: dueCal.timeInMillis,
                        accountLabel = accountLabel.trim(),
                        categoryId = initial?.categoryId,
                        remindDaysBefore = remindDays,
                        autoPay = autoPay,
                        totalInstallments = if (selectedKind == BillKind.EMI) totalEmisText.toIntOrNull() else null,
                        remainingInstallments = if (selectedKind == BillKind.EMI) remainingEmisText.toIntOrNull() else null,
                        source = initial?.source ?: "MANUAL",
                        enabled = initial?.enabled ?: true
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

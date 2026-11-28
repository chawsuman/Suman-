package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.DateUtils
import com.example.domain.WageReportCalculator
import com.example.model.AttendanceRecord
import com.example.model.DayStatus
import com.example.model.PaymentMethod
import com.example.model.PaymentRecord
import com.example.model.PaymentType
import com.example.model.UserPreferences
import com.example.model.Worker
import com.example.model.WorkerStatus
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkerEditorDialog(
    existingWorker: Worker?,
    preferences: UserPreferences,
    onDismiss: () -> Unit,
    onSave: (name: String, role: String, phone: String?, dailyRate: Double, otRate: Double, status: WorkerStatus) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var name by remember(existingWorker) { mutableStateOf(existingWorker?.name ?: "") }
    var role by remember(existingWorker) { mutableStateOf(existingWorker?.role ?: "Mason") }
    var phone by remember(existingWorker) { mutableStateOf(existingWorker?.phone ?: "") }
    var dailyRateText by remember(existingWorker) {
        mutableStateOf(
            if (existingWorker != null && existingWorker.dailyRate > 0) {
                stripTrailingZero(existingWorker.dailyRate)
            } else ""
        )
    }
    var otRateText by remember(existingWorker) {
        mutableStateOf(
            if (existingWorker != null) {
                stripTrailingZero(existingWorker.overtimeHourlyRate)
            } else ""
        )
    }
    var isActive by remember(existingWorker) {
        mutableStateOf(existingWorker?.workerStatus != WorkerStatus.INACTIVE)
    }
    var validationError by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val commonRoles = listOf("Mason", "Helper", "Carpenter", "Electrician", "Plumber", "Painter", "Driver")

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete Worker?") },
            text = {
                Text("Remove ${existingWorker?.name} from your crew roster? Historical attendance and payment records remain intact.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existingWorker == null) "Add Worker" else "Edit Worker",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60); validationError = null },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("worker_name_input")
                )

                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it.take(40); validationError = null },
                    label = { Text("Trade / Role *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("worker_role_input")
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    commonRoles.forEach { preset ->
                        FilterChip(
                            selected = role.equals(preset, ignoreCase = true),
                            onClick = { role = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = dailyRateText,
                        onValueChange = { input ->
                            dailyRateText = input.filter { it.isDigit() || it == '.' }
                            validationError = null
                            val parsedDaily = dailyRateText.toDoubleOrNull()
                            if (existingWorker == null && parsedDaily != null && parsedDaily > 0) {
                                val suggested = WageReportCalculator.roundTwoDecimals(
                                    (parsedDaily / preferences.standardShiftHours.coerceAtLeast(1L)) * preferences.defaultOtMultiplier
                                )
                                otRateText = stripTrailingZero(suggested)
                            }
                        },
                        label = { Text("Daily (${preferences.currencySymbol}) *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("worker_daily_rate_input")
                    )

                    OutlinedTextField(
                        value = otRateText,
                        onValueChange = { input ->
                            otRateText = input.filter { it.isDigit() || it == '.' }
                            validationError = null
                        },
                        label = { Text("OT / hr (${preferences.currencySymbol})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("worker_ot_rate_input")
                    )
                }

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(20) },
                    label = { Text("Phone (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("worker_phone_input")
                )

                if (existingWorker != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Active on Roster", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (isActive) "Appears in daily attendance" else "Hidden from daily roll call",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isActive,
                            onCheckedChange = { isActive = it }
                        )
                    }

                    if (onDelete != null) {
                        TextButton(
                            onClick = { confirmDelete = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Delete Worker")
                        }
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    val cleanRole = role.trim()
                    val daily = dailyRateText.toDoubleOrNull()
                    val ot = otRateText.toDoubleOrNull() ?: 0.0
                    when {
                        cleanName.isEmpty() -> validationError = "Please enter the worker's name."
                        cleanRole.isEmpty() -> validationError = "Please enter a trade or role."
                        daily == null || daily <= 0.0 -> validationError = "Daily wage rate must be greater than 0."
                        ot < 0.0 -> validationError = "Overtime hourly rate cannot be negative."
                        else -> onSave(
                            cleanName,
                            cleanRole,
                            phone.trim().ifEmpty { null },
                            daily,
                            ot,
                            if (isActive) WorkerStatus.ACTIVE else WorkerStatus.INACTIVE
                        )
                    }
                },
                modifier = Modifier.testTag("worker_save_button")
            ) {
                Text(if (existingWorker == null) "Save Worker" else "Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttendanceEditorDialog(
    worker: Worker,
    dateKey: String,
    existingRecord: AttendanceRecord?,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (dayStatus: DayStatus, overtimeHours: Double, note: String?) -> Unit,
    onClear: (() -> Unit)? = null
) {
    var selectedStatus by remember(existingRecord) {
        mutableStateOf(existingRecord?.statusEnum ?: DayStatus.PRESENT)
    }
    var otHours by remember(existingRecord) {
        mutableStateOf(existingRecord?.overtimeHours ?: 0.0)
    }
    var note by remember(existingRecord) {
        mutableStateOf(existingRecord?.note ?: "")
    }

    val previewEarned = WageReportCalculator.calculateEarnedAmount(
        dayStatus = selectedStatus,
        overtimeHours = otHours,
        dailyRate = worker.dailyRate,
        overtimeHourlyRate = worker.overtimeHourlyRate
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(worker.name, style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "${worker.role} • ${DateUtils.formatDisplayDate(dateKey)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Day Status", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DayStatus.entries.forEach { status ->
                        FilterChip(
                            selected = selectedStatus == status,
                            onClick = { selectedStatus = status },
                            label = { Text(status.label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Overtime Hours", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "OT rate: ${DateUtils.formatCurrency(worker.overtimeHourlyRate, currencySymbol)}/hr",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { otHours = (otHours - 0.5).coerceAtLeast(0.0) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "Decrease overtime")
                            }
                            Text(
                                text = DateUtils.formatHours(otHours),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            IconButton(
                                onClick = { otHours = (otHours + 0.5).coerceAtMost(16.0) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Increase overtime")
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0.0, 1.0, 2.0, 3.0, 4.0, 6.0).forEach { preset ->
                            FilterChip(
                                selected = kotlin.math.abs(otHours - preset) < 0.01,
                                onClick = { otHours = preset },
                                label = { Text("+${DateUtils.formatHours(preset)}") }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = { Text("Work / Site Note (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Day Wage Total",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Base ${DateUtils.formatCurrency(selectedStatus.fraction * worker.dailyRate, currencySymbol)} + OT ${DateUtils.formatCurrency(otHours * worker.overtimeHourlyRate, currencySymbol)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        Text(
                            text = DateUtils.formatCurrency(previewEarned, currencySymbol),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                if (existingRecord != null && onClear != null) {
                    TextButton(
                        onClick = onClear,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear Entry")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(selectedStatus, otHours, note.trim().ifEmpty { null })
                },
                modifier = Modifier.testTag("attendance_save_button")
            ) {
                Text("Save Entry")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaymentEditorDialog(
    workers: List<Worker>,
    preselectedWorker: Worker?,
    existingPayment: PaymentRecord?,
    defaultDateKey: String,
    balanceByWorker: Map<String, Double>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (worker: Worker, dateKey: String, amount: Double, type: PaymentType, method: PaymentMethod, note: String?) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var selectedWorker by remember(existingPayment, preselectedWorker) {
        mutableStateOf(
            preselectedWorker
                ?: workers.firstOrNull { it.id == existingPayment?.workerId }
                ?: workers.firstOrNull { it.workerStatus == WorkerStatus.ACTIVE }
                ?: workers.firstOrNull()
        )
    }
    var dateKey by remember(existingPayment) {
        mutableStateOf(existingPayment?.dateKey ?: defaultDateKey)
    }
    var amountText by remember(existingPayment) {
        mutableStateOf(
            if (existingPayment != null) stripTrailingZero(existingPayment.amount) else ""
        )
    }
    var paymentType by remember(existingPayment) {
        mutableStateOf(existingPayment?.typeEnum ?: PaymentType.WAGE)
    }
    var paymentMethod by remember(existingPayment) {
        mutableStateOf(existingPayment?.methodEnum ?: PaymentMethod.CASH)
    }
    var note by remember(existingPayment) {
        mutableStateOf(existingPayment?.note ?: "")
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    val currentDue = selectedWorker?.let { balanceByWorker[it.id] ?: 0.0 } ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existingPayment == null) "Record Payment" else "Edit Payment",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (existingPayment == null) {
                    Text("Select Worker", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        workers.forEach { worker ->
                            FilterChip(
                                selected = selectedWorker?.id == worker.id,
                                onClick = { selectedWorker = worker },
                                label = { Text(worker.name) }
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Worker: ${existingPayment.workerName}",
                        style = MaterialTheme.typography.titleSmall
                    )
                }

                if (selectedWorker != null && currentDue > 0.0) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Balance due: ${DateUtils.formatCurrency(currentDue, currencySymbol)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            TextButton(
                                onClick = {
                                    amountText = stripTrailingZero(currentDue)
                                    paymentType = PaymentType.WAGE
                                    errorText = null
                                }
                            ) {
                                Text("Pay Full")
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input ->
                        amountText = input.filter { it.isDigit() || it == '.' }
                        errorText = null
                    },
                    label = { Text("Amount (${currencySymbol}) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_amount_input")
                )

                Text("Payment Type", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    PaymentType.entries.forEach { type ->
                        FilterChip(
                            selected = paymentType == type,
                            onClick = { paymentType = type },
                            label = { Text(type.label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text("Method", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PaymentMethod.entries.forEach { method ->
                        FilterChip(
                            selected = paymentMethod == method,
                            onClick = { paymentMethod = method },
                            label = { Text(method.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = dateKey,
                    onValueChange = { dateKey = it.take(10); errorText = null },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = { Text("Note (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (existingPayment != null && onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete Payment")
                    }
                }

                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val w = selectedWorker
                    val amt = amountText.toDoubleOrNull()
                    val dateValid = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dateKey.trim())
                    when {
                        w == null -> errorText = "Please add a worker first."
                        amt == null || amt <= 0.0 -> errorText = "Enter an amount greater than 0."
                        !dateValid -> errorText = "Enter date as YYYY-MM-DD."
                        else -> onSave(
                            w,
                            dateKey.trim(),
                            amt,
                            paymentType,
                            paymentMethod,
                            note.trim().ifEmpty { null }
                        )
                    }
                },
                modifier = Modifier.testTag("payment_save_button")
            ) {
                Text(if (existingPayment == null) "Save Payment" else "Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsDialog(
    preferences: UserPreferences,
    userEmail: String?,
    onDismiss: () -> Unit,
    onSave: (currencySymbol: String, shiftHours: Long, otMultiplier: Double, businessName: String?) -> Unit,
    onSignOut: () -> Unit
) {
    var businessName by remember(preferences) { mutableStateOf(preferences.businessName ?: "") }
    var currency by remember(preferences) { mutableStateOf(preferences.currencySymbol) }
    var shiftHours by remember(preferences) { mutableStateOf(preferences.standardShiftHours.toString()) }
    var otMultiplier by remember(preferences) { mutableStateOf(stripTrailingZero(preferences.defaultOtMultiplier)) }

    val currencies = listOf("₹", "$", "€", "£", "AED")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ledger Settings", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = businessName,
                    onValueChange = { businessName = it.take(60) },
                    label = { Text("Business / Site Name (on Reports)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Currency Symbol", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    currencies.forEach { sym ->
                        FilterChip(
                            selected = currency == sym,
                            onClick = { currency = sym },
                            label = { Text(sym) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = shiftHours,
                        onValueChange = { shiftHours = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("Shift Hours") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = otMultiplier,
                        onValueChange = { otMultiplier = it.filter { c -> c.isDigit() || c == '.' }.take(4) },
                        label = { Text("OT Multiplier") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider()

                if (!userEmail.isNullOrBlank()) {
                    Text(
                        text = "Signed in as $userEmail",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onSignOut,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val hrs = (shiftHours.toLongOrNull() ?: 8L).coerceIn(1L, 24L)
                    val mult = (otMultiplier.toDoubleOrNull() ?: 1.5).coerceIn(0.5, 5.0)
                    onSave(currency.ifBlank { "₹" }, hrs, mult, businessName.trim().ifEmpty { null })
                },
                modifier = Modifier.testTag("settings_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

private fun stripTrailingZero(value: Double): String {
    return if (value % 1.0 == 0.0) {
        value.toLong().toString()
    } else {
        value.toString()
    }
}

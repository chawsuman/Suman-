package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.auth.AuthScreen
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.data.WageLedgerRepository
import com.example.domain.DateUtils
import com.example.domain.ReportExporter
import com.example.domain.WageReportCalculator
import com.example.model.AttendanceRecord
import com.example.model.PaymentRecord
import com.example.model.UiState
import com.example.model.Worker
import com.example.ui.components.AttendanceEditorDialog
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.PaymentEditorDialog
import com.example.ui.components.SettingsDialog
import com.example.ui.components.WorkerEditorDialog
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.PaymentsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.WorkerReportDetailScreen
import com.example.ui.screens.WorkersScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

const val ROUTE_ATTENDANCE = "attendance"
const val ROUTE_WORKERS = "workers"
const val ROUTE_PAYMENTS = "payments"
const val ROUTE_REPORTS = "reports"
const val ROUTE_WORKER_REPORT = "worker_report/{workerId}"

private data class NavTabItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val PrimaryTabs = listOf(
    NavTabItem(
        route = ROUTE_ATTENDANCE,
        labelRes = R.string.nav_attendance,
        selectedIcon = Icons.Filled.EventAvailable,
        unselectedIcon = Icons.Outlined.EventAvailable,
        testTag = "nav_attendance"
    ),
    NavTabItem(
        route = ROUTE_WORKERS,
        labelRes = R.string.nav_workers,
        selectedIcon = Icons.Filled.Groups,
        unselectedIcon = Icons.Outlined.Groups,
        testTag = "nav_workers"
    ),
    NavTabItem(
        route = ROUTE_PAYMENTS,
        labelRes = R.string.nav_payments,
        selectedIcon = Icons.Filled.Payments,
        unselectedIcon = Icons.Outlined.Payments,
        testTag = "nav_payments"
    ),
    NavTabItem(
        route = ROUTE_REPORTS,
        labelRes = R.string.nav_reports,
        selectedIcon = Icons.Filled.Assessment,
        unselectedIcon = Icons.Outlined.Assessment,
        testTag = "nav_reports"
    )
)

@Composable
fun AppContent() {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var autoSignInAttempted by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!autoSignInAttempted && auth.currentUser == null) {
            autoSignInAttempted = true
            attemptAutoSignIn(
                context = context,
                credentialManager = CredentialManager.create(context),
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedLedgerApp(
                currentUserId = user.uid,
                userEmail = user.email
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedLedgerApp(
    currentUserId: String,
    userEmail: String?
) {
    val viewModel: WageLedgerViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                WageLedgerViewModel(WageLedgerRepository(db), currentUserId)
            }
        }
    )

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_ATTENDANCE
    val isDetailRoute = currentRoute.startsWith("worker_report")

    val ledgerState by viewModel.ledgerState.collectAsStateWithLifecycle()
    val selectedDateKey by viewModel.selectedDateKey.collectAsStateWithLifecycle()
    val selectedMonthKey by viewModel.selectedMonthKey.collectAsStateWithLifecycle()
    val monthlyReport by viewModel.monthlyReportState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Dialog states
    var showWorkerDialog by remember { mutableStateOf(false) }
    var editingWorker by remember { mutableStateOf<Worker?>(null) }

    var attendanceEditorTarget by remember { mutableStateOf<Pair<Worker, AttendanceRecord?>?>(null) }

    var showPaymentDialog by remember { mutableStateOf(false) }
    var editingPayment by remember { mutableStateOf<PaymentRecord?>(null) }
    var preselectedPayWorker by remember { mutableStateOf<Worker?>(null) }

    var showSettingsDialog by remember { mutableStateOf(false) }

    val bundle = (ledgerState as? UiState.Success)?.data

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (!isDetailRoute) {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge
                                )
                                val biz = bundle?.preferences?.businessName
                                if (!biz.isNullOrBlank()) {
                                    Text(
                                        text = biz,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { showSettingsDialog = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = stringResource(R.string.settings_title)
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                }
            },
            bottomBar = {
                if (!useRail && !isDetailRoute) {
                    NavigationBar {
                        PrimaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (!isDetailRoute && bundle != null) {
                    when (currentRoute) {
                        ROUTE_WORKERS -> {
                            ExtendedFloatingActionButton(
                                onClick = {
                                    editingWorker = null
                                    showWorkerDialog = true
                                },
                                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                                text = { Text(stringResource(R.string.add_worker)) },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("fab_add_worker")
                            )
                        }
                        ROUTE_PAYMENTS -> {
                            if (bundle.workers.isNotEmpty()) {
                                ExtendedFloatingActionButton(
                                    onClick = {
                                        editingPayment = null
                                        preselectedPayWorker = null
                                        showPaymentDialog = true
                                    },
                                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                                    text = { Text(stringResource(R.string.record_payment)) },
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.testTag("fab_record_payment")
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && !isDetailRoute) {
                    NavigationRail {
                        PrimaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                    ) {
                        when (val state = ledgerState) {
                            is UiState.Loading -> {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    CircularProgressIndicator()
                                }
                            }
                            is UiState.Error -> {
                                Box(modifier = Modifier.padding(16.dp)) {
                                    ErrorStateCard(message = state.message)
                                }
                            }
                            is UiState.Success -> {
                                val data = state.data
                                NavHost(
                                    navController = navController,
                                    startDestination = ROUTE_ATTENDANCE
                                ) {
                                    composable(ROUTE_ATTENDANCE) {
                                        AttendanceScreen(
                                            bundle = data,
                                            selectedDateKey = selectedDateKey,
                                            onShiftDate = viewModel::shiftSelectedDate,
                                            onJumpToday = { viewModel.setSelectedDate(DateUtils.todayDateKey()) },
                                            onQuickMarkStatus = { worker, status, existing ->
                                                viewModel.markAttendance(
                                                    worker = worker,
                                                    dateKey = selectedDateKey,
                                                    dayStatus = status,
                                                    overtimeHours = existing?.overtimeHours ?: 0.0,
                                                    note = existing?.note
                                                )
                                            },
                                            onOpenDetailEditor = { worker, existing ->
                                                attendanceEditorTarget = worker to existing
                                            },
                                            onMarkAllPresent = {
                                                viewModel.markAllActivePresent(
                                                    dateKey = selectedDateKey,
                                                    workers = data.workers,
                                                    existingRecords = data.allAttendance
                                                )
                                            },
                                            onAddWorker = {
                                                editingWorker = null
                                                showWorkerDialog = true
                                            }
                                        )
                                    }

                                    composable(ROUTE_WORKERS) {
                                        WorkersScreen(
                                            bundle = data,
                                            onAddWorker = {
                                                editingWorker = null
                                                showWorkerDialog = true
                                            },
                                            onEditWorker = { worker ->
                                                editingWorker = worker
                                                showWorkerDialog = true
                                            },
                                            onPayWorker = { worker ->
                                                editingPayment = null
                                                preselectedPayWorker = worker
                                                showPaymentDialog = true
                                            }
                                        )
                                    }

                                    composable(ROUTE_PAYMENTS) {
                                        PaymentsScreen(
                                            bundle = data,
                                            selectedMonthKey = selectedMonthKey,
                                            onShiftMonth = viewModel::shiftSelectedMonth,
                                            onJumpCurrentMonth = { viewModel.setSelectedMonth(DateUtils.currentMonthKey()) },
                                            onEditPayment = { payment ->
                                                editingPayment = payment
                                                preselectedPayWorker = null
                                                showPaymentDialog = true
                                            },
                                            onAddWorker = {
                                                editingWorker = null
                                                showWorkerDialog = true
                                            }
                                        )
                                    }

                                    composable(ROUTE_REPORTS) {
                                        ReportsScreen(
                                            bundle = data,
                                            report = monthlyReport,
                                            selectedMonthKey = selectedMonthKey,
                                            onShiftMonth = viewModel::shiftSelectedMonth,
                                            onJumpCurrentMonth = { viewModel.setSelectedMonth(DateUtils.currentMonthKey()) },
                                            onExportPdf = { report ->
                                                ReportExporter.exportReportPdf(
                                                    context = context,
                                                    report = report,
                                                    businessName = data.preferences.businessName,
                                                    currencySymbol = data.preferences.currencySymbol
                                                ).onSuccess { uri ->
                                                    ReportExporter.shareFileUri(
                                                        context = context,
                                                        uri = uri,
                                                        mimeType = "application/pdf",
                                                        title = "Wage Report ${DateUtils.formatDisplayMonth(report.monthKey)}"
                                                    )
                                                }.onFailure { err ->
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar(
                                                            err.localizedMessage ?: "Failed to export PDF"
                                                        )
                                                    }
                                                }
                                            },
                                            onExportCsv = { report ->
                                                ReportExporter.exportReportCsv(
                                                    context = context,
                                                    report = report,
                                                    businessName = data.preferences.businessName,
                                                    currencySymbol = data.preferences.currencySymbol
                                                ).onSuccess { uri ->
                                                    ReportExporter.shareFileUri(
                                                        context = context,
                                                        uri = uri,
                                                        mimeType = "text/csv",
                                                        title = "Wage Report CSV ${DateUtils.formatDisplayMonth(report.monthKey)}"
                                                    )
                                                }.onFailure { err ->
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar(
                                                            err.localizedMessage ?: "Failed to export CSV"
                                                        )
                                                    }
                                                }
                                            },
                                            onOpenWorkerReport = { workerId ->
                                                navController.navigate("worker_report/$workerId")
                                            },
                                            onAddWorker = {
                                                editingWorker = null
                                                showWorkerDialog = true
                                            }
                                        )
                                    }

                                    composable(
                                        route = ROUTE_WORKER_REPORT,
                                        arguments = listOf(navArgument("workerId") { type = NavType.StringType })
                                    ) { entry ->
                                        val workerId = entry.arguments?.getString("workerId").orEmpty()
                                        val summary = monthlyReport?.workerSummaries?.firstOrNull { it.workerId == workerId }
                                        WorkerReportDetailScreen(
                                            summary = summary,
                                            monthKey = selectedMonthKey,
                                            currencySymbol = data.preferences.currencySymbol,
                                            onBack = { navController.popBackStack() },
                                            onPayWorker = { id ->
                                                val targetWorker = data.workers.firstOrNull { it.id == id }
                                                if (targetWorker != null) {
                                                    editingPayment = null
                                                    preselectedPayWorker = targetWorker
                                                    showPaymentDialog = true
                                                }
                                            }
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

    if (showWorkerDialog && bundle != null) {
        WorkerEditorDialog(
            existingWorker = editingWorker,
            preferences = bundle.preferences,
            onDismiss = { showWorkerDialog = false },
            onSave = { name, role, phone, dailyRate, otRate, status ->
                viewModel.saveWorker(
                    workerId = editingWorker?.id,
                    name = name,
                    role = role,
                    phone = phone,
                    dailyRate = dailyRate,
                    overtimeHourlyRate = otRate,
                    status = status
                )
                showWorkerDialog = false
            },
            onDelete = editingWorker?.let { target ->
                {
                    viewModel.deleteWorker(target)
                    showWorkerDialog = false
                }
            }
        )
    }

    val editorPair = attendanceEditorTarget
    if (editorPair != null && bundle != null) {
        val (worker, existingRec) = editorPair
        AttendanceEditorDialog(
            worker = worker,
            dateKey = selectedDateKey,
            existingRecord = existingRec,
            currencySymbol = bundle.preferences.currencySymbol,
            onDismiss = { attendanceEditorTarget = null },
            onSave = { status, otHours, note ->
                viewModel.markAttendance(
                    worker = worker,
                    dateKey = selectedDateKey,
                    dayStatus = status,
                    overtimeHours = otHours,
                    note = note
                )
                attendanceEditorTarget = null
            },
            onClear = existingRec?.let { rec ->
                {
                    viewModel.deleteAttendance(rec.id)
                    attendanceEditorTarget = null
                }
            }
        )
    }

    if (showPaymentDialog && bundle != null) {
        val balances = remember(bundle.allAttendance, bundle.allPayments) {
            WageReportCalculator.computeCumulativeBalanceByWorker(
                bundle.allAttendance,
                bundle.allPayments
            )
        }
        PaymentEditorDialog(
            workers = bundle.workers,
            preselectedWorker = preselectedPayWorker,
            existingPayment = editingPayment,
            defaultDateKey = DateUtils.todayDateKey(),
            balanceByWorker = balances,
            currencySymbol = bundle.preferences.currencySymbol,
            onDismiss = { showPaymentDialog = false },
            onSave = { worker, dateKey, amount, type, method, note ->
                viewModel.savePayment(
                    paymentId = editingPayment?.id,
                    worker = worker,
                    dateKey = dateKey,
                    amount = amount,
                    paymentType = type,
                    paymentMethod = method,
                    note = note
                )
                showPaymentDialog = false
            },
            onDelete = editingPayment?.let { pay ->
                {
                    viewModel.deletePayment(pay.id)
                    showPaymentDialog = false
                }
            }
        )
    }

    if (showSettingsDialog && bundle != null) {
        SettingsDialog(
            preferences = bundle.preferences,
            userEmail = userEmail,
            onDismiss = { showSettingsDialog = false },
            onSave = { currency, shiftHours, otMult, bizName ->
                viewModel.savePreferences(currency, shiftHours, otMult, bizName)
                showSettingsDialog = false
            },
            onSignOut = {
                showSettingsDialog = false
                signOutUser(credentialManager = credentialManager, scope = scope)
            }
        )
    }
}

package com.example.ui

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BingwaApplication
import com.example.data.AutomationLogEntity
import com.example.data.AutomationSettings
import com.example.data.BundleRuleEntity
import com.example.data.OrderStatus
import com.example.data.PurchaseOrderEntity
import com.example.engine.EngineHealthSnapshot
import com.example.engine.InboxSmsRecord
import com.example.engine.SmsInboxScanner
import com.example.engine.UssdSessionCoordinator
import com.example.service.BingwaForegroundService
import com.example.service.BingwaUssdAccessibilityService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

data class PermissionHealthStatus(
    val smsGranted: Boolean = false,
    val phoneGranted: Boolean = false,
    val notificationsGranted: Boolean = true,
    val notificationListenerEnabled: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false
) {
    val readinessCount: Int
        get() = listOf(
            smsGranted,
            phoneGranted,
            notificationsGranted,
            notificationListenerEnabled,
            accessibilityEnabled,
            batteryOptimizationIgnored
        ).count { it }

    val coreReady: Boolean
        get() = smsGranted && phoneGranted
}

data class DashboardMetrics(
    val fulfilledToday: Int = 0,
    val revenueTodayKes: Int = 0,
    val successRatePercent: Int = 100,
    val activeQueueCount: Int = 0,
    val failedOrActionCount: Int = 0
)

data class BingwaUiState(
    val settings: AutomationSettings = AutomationSettings(),
    val health: EngineHealthSnapshot = EngineHealthSnapshot(),
    val permissions: PermissionHealthStatus = PermissionHealthStatus(),
    val rules: List<BundleRuleEntity> = emptyList(),
    val orders: List<PurchaseOrderEntity> = emptyList(),
    val activeQueue: List<PurchaseOrderEntity> = emptyList(),
    val logs: List<AutomationLogEntity> = emptyList(),
    val mpesaInboxMessages: List<InboxSmsRecord> = emptyList(),
    val isLoadingMpesaMessages: Boolean = false,
    val isInitialLoading: Boolean = false,
    val metrics: DashboardMetrics = DashboardMetrics(),
    val toastMessage: String? = null
)

class BingwaViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as BingwaApplication
    private val repository = app.repository
    private val settingsRepo = app.settingsRepository
    private val engine = app.engine

    private val permissionStatusFlow = MutableStateFlow(readPermissionStatus(application))
    private val toastMessageFlow = MutableStateFlow<String?>(null)
    private val mpesaInboxFlow = MutableStateFlow<List<InboxSmsRecord>>(emptyList())
    private val loadingMessagesFlow = MutableStateFlow(false)

    init {
        refreshMpesaInboxMessages()
    }

    private val coreFlows = combine(
        settingsRepo.settingsFlow,
        engine.health,
        permissionStatusFlow,
        UssdSessionCoordinator.accessibilityConnected
    ) { settings, health, perms, accConnected ->
        Triple(
            settings,
            health,
            perms.copy(accessibilityEnabled = perms.accessibilityEnabled || accConnected)
        )
    }

    private val dataFlows = combine(
        repository.allRules,
        repository.allOrders,
        repository.activeQueue,
        repository.recentLogs
    ) { rules, orders, queue, logs ->
        Quad(rules, orders, queue, logs)
    }

    private val inboxFlows = combine(
        mpesaInboxFlow,
        loadingMessagesFlow,
        toastMessageFlow
    ) { messages, loading, toast ->
        Triple(messages, loading, toast)
    }

    val uiState: StateFlow<BingwaUiState> = combine(
        coreFlows,
        dataFlows,
        inboxFlows
    ) { core, data, inbox ->
        val (settings, health, perms) = core
        val (rules, orders, queue, logs) = data
        val (messages, loading, toast) = inbox
        BingwaUiState(
            settings = settings,
            health = health,
            permissions = perms,
            rules = rules,
            orders = orders,
            activeQueue = queue,
            logs = logs,
            mpesaInboxMessages = messages,
            isLoadingMpesaMessages = loading,
            isInitialLoading = false,
            metrics = computeMetrics(orders, queue),
            toastMessage = toast
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BingwaUiState(
            permissions = readPermissionStatus(application),
            isInitialLoading = true
        )
    )

    fun refreshPermissions() {
        val perms = readPermissionStatus(app)
        permissionStatusFlow.value = perms
        if (perms.smsGranted) {
            refreshMpesaInboxMessages()
        }
    }

    fun refreshMpesaInboxMessages() {
        viewModelScope.launch {
            val perms = readPermissionStatus(app)
            permissionStatusFlow.value = perms
            if (!perms.smsGranted) {
                mpesaInboxFlow.value = emptyList()
                return@launch
            }
            loadingMessagesFlow.value = true
            try {
                val allowedSenders = settingsRepo.getCurrentSettings().allowedSenders
                val messages = withContext(Dispatchers.IO) {
                    SmsInboxScanner.readMpesaInboxMessages(
                        context = app,
                        allowedSendersCsv = allowedSenders
                    )
                }
                mpesaInboxFlow.value = messages
            } finally {
                loadingMessagesFlow.value = false
            }
        }
    }

    fun fulfillFromMpesaSms(rawMessage: String, overridePhone: String? = null) {
        viewModelScope.launch {
            val perms = readPermissionStatus(app)
            permissionStatusFlow.value = perms
            if (!perms.phoneGranted) {
                toastMessageFlow.value = "Grant Phone permission in Setup to dial USSD."
                return@launch
            }
            val result = engine.fulfillFromMpesaSms(rawMessage, overridePhone)
            toastMessageFlow.value = result.fold(
                onSuccess = { "Order queued for fulfillment." },
                onFailure = { it.message ?: "Unable to queue M-Pesa message." }
            )
        }
    }

    fun consumeToast() {
        toastMessageFlow.value = null
    }

    fun toggleService(enable: Boolean) {
        viewModelScope.launch {
            if (enable) {
                val perms = readPermissionStatus(app)
                permissionStatusFlow.value = perms
                if (!perms.coreReady) {
                    toastMessageFlow.value = "Grant SMS & Phone permissions in Setup before starting."
                    return@launch
                }
                settingsRepo.setServiceEnabled(true)
                BingwaForegroundService.start(app)
            } else {
                settingsRepo.setServiceEnabled(false)
                BingwaForegroundService.stop(app)
            }
        }
    }

    fun syncRecentMpesaSms() {
        viewModelScope.launch {
            val perms = readPermissionStatus(app)
            permissionStatusFlow.value = perms
            if (!perms.smsGranted) {
                toastMessageFlow.value = "Grant SMS permission in Setup to sync inbox messages."
                return@launch
            }
            val recovered = engine.syncRecentInboxMessages(withinLastMillis = 60 * 60_000L)
            toastMessageFlow.value = if (recovered > 0) {
                "Queued $recovered missed M-Pesa payment(s) from SMS inbox."
            } else {
                "No unfulfilled M-Pesa SMS found in the last hour."
            }
        }
    }

    fun buyBundleForNumber(rawPhone: String, ruleId: Long, customerName: String = "") {
        viewModelScope.launch {
            val perms = readPermissionStatus(app)
            permissionStatusFlow.value = perms
            if (!perms.phoneGranted) {
                toastMessageFlow.value = "Grant Phone permission in Setup to dial *180*5#."
                return@launch
            }
            val result = engine.enqueueManualPurchase(
                rawPhone = rawPhone,
                ruleId = ruleId,
                customerName = customerName
            )
            toastMessageFlow.value = result.fold(
                onSuccess = { "Bundle purchase queued for $rawPhone." },
                onFailure = { it.message ?: "Unable to queue purchase." }
            )
        }
    }

    fun checkAirtimeBalance() {
        viewModelScope.launch {
            val perms = readPermissionStatus(app)
            permissionStatusFlow.value = perms
            if (!perms.phoneGranted) {
                toastMessageFlow.value = "Grant Phone permission in Setup to dial *144#."
                return@launch
            }
            val result = engine.checkAirtimeBalance()
            toastMessageFlow.value = result.fold(
                onSuccess = { bal -> "Airtime Balance: Ksh ${"%.2f".format(bal)}" },
                onFailure = { it.message ?: "Unable to check airtime balance." }
            )
        }
    }

    fun retryOrder(orderId: Long, updatedPhone: String? = null) {
        viewModelScope.launch {
            engine.retryOrder(orderId, updatedPhone)
            toastMessageFlow.value = "Order queued for immediate retry."
        }
    }

    fun cancelOrder(orderId: Long) {
        viewModelScope.launch {
            engine.cancelOrder(orderId)
        }
    }

    fun saveBundleRule(rule: BundleRuleEntity) {
        viewModelScope.launch {
            repository.saveRule(rule)
            toastMessageFlow.value = "Saved Ksh ${rule.priceKes} • ${rule.bundleName}"
        }
    }

    fun toggleBundleRule(rule: BundleRuleEntity, active: Boolean) {
        viewModelScope.launch {
            repository.toggleRuleActive(rule, active)
        }
    }

    fun deleteBundleRule(ruleId: Long) {
        viewModelScope.launch {
            repository.deleteRule(ruleId)
            toastMessageFlow.value = "Bundle rule deleted."
        }
    }

    fun setBundleRulesActive(rules: List<BundleRuleEntity>, active: Boolean) {
        if (rules.isEmpty()) return
        viewModelScope.launch {
            rules.forEach { repository.toggleRuleActive(it, active) }
            toastMessageFlow.value = if (active) {
                "Enabled ${rules.size} bundle rule(s)."
            } else {
                "Paused ${rules.size} bundle rule(s)."
            }
        }
    }

    fun deleteBundleRules(ruleIds: Set<Long>) {
        if (ruleIds.isEmpty()) return
        viewModelScope.launch {
            ruleIds.forEach { repository.deleteRule(it) }
            toastMessageFlow.value = "Deleted ${ruleIds.size} bundle rule(s)."
        }
    }

    fun resetDefaultCatalog() {
        viewModelScope.launch {
            repository.resetDefaultCatalog()
            toastMessageFlow.value = "Default *180*5# catalog restored."
        }
    }

    fun setTargetSimSlot(slot: Int) {
        viewModelScope.launch { settingsRepo.setTargetSimSlot(slot) }
    }

    fun setInterUssdCooldownSec(sec: Int) {
        viewModelScope.launch { settingsRepo.setInterUssdCooldownSec(sec) }
    }

    fun setMaxAutoRetries(max: Int) {
        viewModelScope.launch { settingsRepo.setMaxAutoRetries(max) }
    }

    fun setRetryBaseDelaySec(sec: Int) {
        viewModelScope.launch { settingsRepo.setRetryBaseDelaySec(sec) }
    }

    fun setUssdTimeoutSec(sec: Int) {
        viewModelScope.launch { settingsRepo.setUssdTimeoutSec(sec) }
    }

    fun setAutoStartOnBoot(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAutoStartOnBoot(enabled) }
    }

    fun setAutoDismissUssdDialog(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAutoDismissUssdDialog(enabled) }
    }

    fun setAllowedSenders(senders: String) {
        viewModelScope.launch {
            settingsRepo.setAllowedSenders(senders)
            toastMessageFlow.value = "Allowed sender filter saved."
        }
    }

    fun clearLogs() {
        viewModelScope.launch { repository.clearLogs() }
    }

    private fun computeMetrics(
        orders: List<PurchaseOrderEntity>,
        queue: List<PurchaseOrderEntity>
    ): DashboardMetrics {
        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val todayOrders = orders.filter { it.createdAt >= startOfDay }
        val fulfilledToday = todayOrders.filter { it.status == OrderStatus.FULFILLED }
        val fulfilledAll = orders.filter { it.status == OrderStatus.FULFILLED }
        val completedCount = orders.count {
            it.status == OrderStatus.FULFILLED || it.status == OrderStatus.FAILED
        }
        val rate = if (completedCount == 0) 100 else ((fulfilledAll.size * 100f) / completedCount).toInt()
        val actionNeeded = orders.count {
            it.status == OrderStatus.FAILED ||
                it.status == OrderStatus.NEEDS_PHONE ||
                it.status == OrderStatus.UNMATCHED_AMOUNT
        }
        val revenueToday = fulfilledToday.sumOf { it.amountKes }

        return DashboardMetrics(
            fulfilledToday = fulfilledToday.size,
            revenueTodayKes = revenueToday,
            successRatePercent = rate,
            activeQueueCount = queue.size,
            failedOrActionCount = actionNeeded
        )
    }

    private fun readPermissionStatus(context: Context): PermissionHealthStatus {
        val smsGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECEIVE_SMS
        ) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_SMS
            ) == PackageManager.PERMISSION_GRANTED

        val phoneGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_PHONE_STATE
            ) == PackageManager.PERMISSION_GRANTED

        val notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val notifListenerEnabled = NotificationManagerCompat
            .getEnabledListenerPackages(context)
            .contains(context.packageName)

        val accessibilityEnabled = isAccessibilityServiceEnabled(context)

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryIgnored = powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false

        return PermissionHealthStatus(
            smsGranted = smsGranted,
            phoneGranted = phoneGranted,
            notificationsGranted = notificationsGranted,
            notificationListenerEnabled = notifListenerEnabled,
            accessibilityEnabled = accessibilityEnabled,
            batteryOptimizationIgnored = batteryIgnored
        )
    }

    private fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val expected = ComponentName(context, BingwaUssdAccessibilityService::class.java)
            .flattenToString()
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        return enabledServices.split(':').any { it.equals(expected, ignoreCase = true) } ||
            UssdSessionCoordinator.accessibilityConnected.value
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}

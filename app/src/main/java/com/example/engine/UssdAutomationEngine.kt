package com.example.engine

import android.content.Context
import android.provider.Settings
import android.telephony.TelephonyManager
import com.example.data.AutomationSettings
import com.example.data.BingwaRepository
import com.example.data.LogLevel
import com.example.data.OrderStatus
import com.example.data.PurchaseOrderEntity
import com.example.data.SettingsRepository
import com.example.data.UssdExecutionMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.pow

data class EngineHealthSnapshot(
    val isServiceRunning: Boolean = false,
    val isProcessingOrder: Boolean = false,
    val isCheckingBalance: Boolean = false,
    val activeOrderId: Long? = null,
    val lastHeartbeatAt: Long = 0L,
    val consecutiveFailures: Int = 0,
    val simReady: Boolean = true,
    val airplaneModeOn: Boolean = false,
    val statusHeadline: String = "Standby"
)

class UssdAutomationEngine(
    private val context: Context,
    private val repository: BingwaRepository,
    private val settingsRepository: SettingsRepository,
    private val notifier: AutomationNotifier
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queueMutex = Mutex()

    private val _health = MutableStateFlow(EngineHealthSnapshot())
    val health: StateFlow<EngineHealthSnapshot> = _health.asStateFlow()

    fun updateServiceRunning(running: Boolean, headline: String? = null) {
        _health.value = _health.value.copy(
            isServiceRunning = running,
            lastHeartbeatAt = System.currentTimeMillis(),
            statusHeadline = headline ?: if (running) "Monitoring M-Pesa" else "Paused"
        )
    }

    fun recordHeartbeat() {
        val simOk = checkSimReady()
        val airplane = isAirplaneModeOn()
        _health.value = _health.value.copy(
            lastHeartbeatAt = System.currentTimeMillis(),
            simReady = simOk,
            airplaneModeOn = airplane
        )
    }

    suspend fun initializeOnBootOrStart() {
        repository.ensureDefaultCatalog()
        repository.ensurePatamorePresets(settingsRepository)
        repository.ensureSms188Catalog(settingsRepository)
        val recovered = repository.recoverStuckProcessingOrders()
        if (recovered > 0) {
            repository.log(
                LogLevel.WARNING,
                "RECOVERY",
                "Recovered $recovered interrupted order(s) back into retry queue."
            )
        }
        // Catch up any M-Pesa SMS that arrived in the last 10 minutes before service start
        syncRecentInboxMessages(withinLastMillis = 10 * 60_000L)
        triggerQueueProcessing()
    }

    suspend fun syncRecentInboxMessages(withinLastMillis: Long = 30 * 60_000L): Int {
        val settings = settingsRepository.getCurrentSettings()
        val recentSms = SmsInboxScanner.readRecentInboxMessages(context, withinLastMillis)
        var newlyQueued = 0
        for (sms in recentSms.reversed()) {
            if (!MpesaMessageParser.isAllowedSender(sms.sender, settings.allowedSenders)) continue
            val parsed = MpesaMessageParser.parseIncomingPayment(sms.body) ?: continue
            if (repository.findOrderByMpesaCode(parsed.mpesaCode) != null) continue
            val id = handleIncomingRawMessage(
                rawMessage = sms.body,
                sourceChannel = "INBOX_SYNC",
                sender = sms.sender
            )
            if (id != null) newlyQueued++
        }
        if (newlyQueued > 0) {
            repository.log(
                LogLevel.INFO,
                "INBOX",
                "Recovered $newlyQueued missed M-Pesa payment(s) from SMS inbox."
            )
        }
        return newlyQueued
    }

    suspend fun handleIncomingRawMessage(
        rawMessage: String,
        sourceChannel: String,
        sender: String? = null,
        bypassSenderCheck: Boolean = false
    ): Long? {
        val settings = settingsRepository.getCurrentSettings()
        if (!bypassSenderCheck && !MpesaMessageParser.isAllowedSender(sender, settings.allowedSenders)) {
            return null
        }

        val parsed = MpesaMessageParser.parseIncomingPayment(rawMessage) ?: return null
        val existing = repository.findOrderByMpesaCode(parsed.mpesaCode)
        if (existing != null) {
            return existing.id
        }

        val resolvedFromHistory = if (parsed.customerPhone.isBlank() && parsed.maskedPhonePattern.isNotBlank()) {
            val knownContacts = repository.allOrders.first()
                .filter { it.customerPhone.isNotBlank() }
                .map { it.customerPhone to it.customerName }
            MpesaMessageParser.matchMaskedPhoneFromHistory(
                maskedPattern = parsed.maskedPhonePattern,
                customerName = parsed.customerName,
                knownContacts = knownContacts
            )
        } else {
            null
        }
        val effectivePhone = parsed.customerPhone.ifBlank { resolvedFromHistory.orEmpty() }

        val rule = repository.findActiveRuleByPrice(parsed.amountKes)
        val initialStatus = when {
            rule == null -> OrderStatus.UNMATCHED_AMOUNT
            effectivePhone.isBlank() -> OrderStatus.NEEDS_PHONE
            else -> OrderStatus.QUEUED
        }

        val order = PurchaseOrderEntity(
            mpesaCode = parsed.mpesaCode,
            customerPhone = effectivePhone,
            customerName = parsed.customerName,
            amountKes = parsed.amountKes,
            rawMessage = rawMessage,
            sourceChannel = sourceChannel,
            matchedRuleId = rule?.id,
            matchedBundleName = rule?.bundleName ?: "No rule for Ksh ${parsed.amountKes}",
            ussdStepsSnapshot = rule?.ussdStepSequence ?: "",
            status = initialStatus,
            maxAttempts = settings.maxAutoRetries + 1,
            isDryRun = false,
            errorReason = when (initialStatus) {
                OrderStatus.UNMATCHED_AMOUNT -> "No active bundle rule matches Ksh ${parsed.amountKes}"
                OrderStatus.NEEDS_PHONE -> "Customer phone masked/missing in M-Pesa SMS"
                else -> ""
            }
        )

        val insertedId = repository.enqueueOrderIfUnique(order)
        if (insertedId <= 0L) return null

        when (initialStatus) {
            OrderStatus.QUEUED -> {
                if (!resolvedFromHistory.isNullOrBlank()) {
                    repository.log(
                        LogLevel.INFO,
                        "MASK_MATCH",
                        "Auto-resolved masked ${parsed.maskedPhonePattern} (${parsed.customerName}) -> $resolvedFromHistory from order history.",
                        insertedId
                    )
                }
                repository.log(
                    LogLevel.INFO,
                    sourceChannel,
                    "Queued ${parsed.mpesaCode}: Ksh ${parsed.amountKes} (${rule?.bundleName}) -> $effectivePhone",
                    insertedId
                )
                if (settings.serviceEnabled) {
                    triggerQueueProcessing()
                }
            }
            OrderStatus.NEEDS_PHONE -> {
                repository.log(
                    LogLevel.WARNING,
                    sourceChannel,
                    "${parsed.mpesaCode} needs customer phone number (masked in SMS).",
                    insertedId
                )
                notifier.notifyActionRequired(
                    orderId = insertedId,
                    title = "Phone Number Needed (${parsed.mpesaCode})",
                    body = "Ksh ${parsed.amountKes} from ${parsed.customerName} has a masked number. Tap to enter phone & fulfill."
                )
            }
            OrderStatus.UNMATCHED_AMOUNT -> {
                repository.log(
                    LogLevel.WARNING,
                    sourceChannel,
                    "${parsed.mpesaCode}: Ksh ${parsed.amountKes} has no matching active bundle rule.",
                    insertedId
                )
                notifier.notifyActionRequired(
                    orderId = insertedId,
                    title = "Unmatched Payment (${parsed.mpesaCode})",
                    body = "Received Ksh ${parsed.amountKes} from ${parsed.customerName} with no bundle rule."
                )
            }
            else -> Unit
        }

        return insertedId
    }

    suspend fun enqueueManualPurchase(
        rawPhone: String,
        ruleId: Long,
        customerName: String = "Direct Sale"
    ): Result<Long> {
        val normalizedPhone = MpesaMessageParser.normalizeKenyanPhone(rawPhone)
            ?: return Result.failure(IllegalArgumentException("Enter a valid Kenyan phone number (07... or 01...)."))
        val rule = repository.findRuleById(ruleId)
            ?: return Result.failure(IllegalArgumentException("Selected bundle rule no longer exists."))

        val settings = settingsRepository.getCurrentSettings()
        val refCode = "MAN" + System.currentTimeMillis().toString(36).uppercase().takeLast(7)
        val cleanName = customerName.trim().ifBlank { "Direct Sale" }

        val order = PurchaseOrderEntity(
            mpesaCode = refCode,
            customerPhone = normalizedPhone,
            customerName = cleanName,
            amountKes = rule.priceKes,
            rawMessage = "Manual purchase: ${rule.bundleName} for $normalizedPhone",
            sourceChannel = "DIRECT_BUY",
            matchedRuleId = rule.id,
            matchedBundleName = rule.bundleName,
            ussdStepsSnapshot = rule.ussdStepSequence,
            status = OrderStatus.QUEUED,
            maxAttempts = settings.maxAutoRetries + 1,
            isDryRun = false
        )

        val insertedId = repository.enqueueOrderIfUnique(order)
        if (insertedId <= 0L) {
            return Result.failure(IllegalStateException("Could not queue purchase. Try again."))
        }

        repository.log(
            LogLevel.INFO,
            "DIRECT_BUY",
            "Queued manual purchase $refCode: Ksh ${rule.priceKes} (${rule.bundleName}) -> $normalizedPhone",
            insertedId
        )
        triggerQueueProcessing()
        return Result.success(insertedId)
    }

    suspend fun fulfillFromMpesaSms(rawMessage: String, overridePhone: String? = null): Result<Long> {
        val parsed = MpesaMessageParser.parseIncomingPayment(rawMessage)
            ?: return Result.failure(IllegalArgumentException("This SMS is not an incoming M-Pesa payment."))
        val existing = repository.findOrderByMpesaCode(parsed.mpesaCode)
        val normalizedOverride = overridePhone?.takeIf { it.isNotBlank() }?.let {
            MpesaMessageParser.normalizeKenyanPhone(it)
                ?: return Result.failure(IllegalArgumentException("Enter a valid Kenyan phone number (07... or 01...)."))
        }

        if (existing != null) {
            if (existing.status == OrderStatus.FULFILLED) {
                return Result.failure(IllegalStateException("${parsed.mpesaCode} is already fulfilled."))
            }
            val targetPhone = normalizedOverride ?: existing.customerPhone
            if (targetPhone.isBlank()) {
                return Result.failure(IllegalArgumentException("Enter recipient phone number for masked SMS."))
            }
            retryOrder(existing.id, targetPhone)
            return Result.success(existing.id)
        }

        val effectivePhone = normalizedOverride ?: parsed.customerPhone
        if (effectivePhone.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter recipient phone number for masked SMS."))
        }
        val rule = repository.findActiveRuleByPrice(parsed.amountKes)
            ?: return Result.failure(IllegalStateException("No active bundle rule matches Ksh ${parsed.amountKes}."))

        val settings = settingsRepository.getCurrentSettings()
        val order = PurchaseOrderEntity(
            mpesaCode = parsed.mpesaCode,
            customerPhone = effectivePhone,
            customerName = parsed.customerName,
            amountKes = parsed.amountKes,
            rawMessage = rawMessage,
            sourceChannel = "MPESA_INBOX",
            matchedRuleId = rule.id,
            matchedBundleName = rule.bundleName,
            ussdStepsSnapshot = rule.ussdStepSequence,
            status = OrderStatus.QUEUED,
            maxAttempts = settings.maxAutoRetries + 1,
            isDryRun = false
        )
        val insertedId = repository.enqueueOrderIfUnique(order)
        if (insertedId <= 0L) {
            return Result.failure(IllegalStateException("Unable to queue ${parsed.mpesaCode}."))
        }
        repository.log(
            LogLevel.INFO,
            "MPESA_INBOX",
            "Queued ${parsed.mpesaCode}: Ksh ${parsed.amountKes} (${rule.bundleName}) -> $effectivePhone",
            insertedId
        )
        triggerQueueProcessing()
        return Result.success(insertedId)
    }

    suspend fun retryOrder(orderId: Long, updatedPhone: String? = null) {
        val existing = repository.findOrderById(orderId) ?: return
        val normalizedPhone = if (!updatedPhone.isNullOrBlank()) {
            MpesaMessageParser.normalizeKenyanPhone(updatedPhone) ?: updatedPhone.trim()
        } else {
            existing.customerPhone
        }

        val rule = repository.findActiveRuleByPrice(existing.amountKes)
        val newStatus = when {
            normalizedPhone.isBlank() -> OrderStatus.NEEDS_PHONE
            rule == null && existing.ussdStepsSnapshot.isBlank() -> OrderStatus.UNMATCHED_AMOUNT
            else -> OrderStatus.QUEUED
        }

        repository.updateOrder(
            existing.copy(
                customerPhone = normalizedPhone,
                matchedRuleId = rule?.id ?: existing.matchedRuleId,
                matchedBundleName = rule?.bundleName ?: existing.matchedBundleName,
                ussdStepsSnapshot = rule?.ussdStepSequence ?: existing.ussdStepsSnapshot,
                status = newStatus,
                nextRetryAt = null,
                errorReason = if (newStatus == OrderStatus.QUEUED) "" else existing.errorReason
            )
        )
        repository.log(LogLevel.INFO, "RETRY", "Retry queued for ${existing.mpesaCode}", orderId)
        triggerQueueProcessing()
    }

    suspend fun cancelOrder(orderId: Long) {
        val existing = repository.findOrderById(orderId) ?: return
        repository.updateOrder(
            existing.copy(
                status = OrderStatus.CANCELLED,
                errorReason = "Cancelled by operator"
            )
        )
        repository.log(LogLevel.INFO, "QUEUE", "Cancelled order ${existing.mpesaCode}", orderId)
    }

    suspend fun checkAirtimeBalance(): Result<Double> {
        if (isAirplaneModeOn()) {
            return Result.failure(IllegalStateException("Turn off Airplane Mode to check airtime balance."))
        }
        if (!checkSimReady()) {
            return Result.failure(IllegalStateException("Safaricom SIM is not ready."))
        }
        val settings = settingsRepository.getCurrentSettings()
        _health.value = _health.value.copy(isCheckingBalance = true)
        return try {
            queueMutex.withLock {
                val result = UssdSessionCoordinator.executeDirectUssd(
                    context = context,
                    ussdCode = "*144#",
                    targetSimSlot = settings.targetSimSlot,
                    timeoutMs = 25_000L,
                    classifyResponse = false
                )
                when (result) {
                    is UssdExecutionResult.Success -> {
                        val parsed = MpesaMessageParser.parseAirtimeBalanceKes(result.carrierMessage)
                        if (parsed != null) {
                            settingsRepository.saveAirtimeBalance(parsed, result.carrierMessage)
                            repository.log(
                                LogLevel.INFO,
                                "BALANCE",
                                "Airtime balance updated: Ksh ${"%.2f".format(parsed)} (${result.carrierMessage})"
                            )
                            Result.success(parsed)
                        } else {
                            repository.log(
                                LogLevel.WARNING,
                                "BALANCE",
                                "Dialed *144# response: ${result.carrierMessage}"
                            )
                            Result.failure(
                                IllegalStateException("Could not parse balance from: ${result.carrierMessage}")
                            )
                        }
                    }
                    is UssdExecutionResult.Failure -> {
                        repository.log(LogLevel.ERROR, "BALANCE", "Airtime check (*144#) failed: ${result.reason}")
                        Result.failure(IllegalStateException(result.reason))
                    }
                }
            }
        } finally {
            _health.value = _health.value.copy(isCheckingBalance = false)
        }
    }

    fun triggerQueueProcessing() {
        scope.launch {
            processQueueSafely()
        }
    }

    private suspend fun processQueueSafely() {
        if (queueMutex.isLocked) return
        queueMutex.withLock {
            while (true) {
                val now = System.currentTimeMillis()
                val nextOrder = repository.findNextExecutableOrder(now) ?: break
                val settings = settingsRepository.getCurrentSettings()

                if (!settings.serviceEnabled && nextOrder.sourceChannel != "DIRECT_BUY") {
                    break
                }

                if (isAirplaneModeOn() || !checkSimReady()) {
                    val reason = if (isAirplaneModeOn()) "Airplane mode is ON" else "Safaricom SIM not ready"
                    repository.updateOrder(
                        nextOrder.copy(
                            status = OrderStatus.RETRY_WAITING,
                            nextRetryAt = System.currentTimeMillis() + 15_000L,
                            errorReason = "$reason — waiting for signal"
                        )
                    )
                    _health.value = _health.value.copy(
                        simReady = checkSimReady(),
                        airplaneModeOn = isAirplaneModeOn(),
                        statusHeadline = reason
                    )
                    repository.log(LogLevel.WARNING, "WATCHDOG", "$reason; delaying ${nextOrder.mpesaCode}.", nextOrder.id)
                    break
                }

                executeSingleOrder(nextOrder, settings)
                delay(settings.interUssdCooldownSec * 1000L)
            }
            _health.value = _health.value.copy(
                isProcessingOrder = false,
                activeOrderId = null,
                statusHeadline = if (settingsRepository.getCurrentSettings().serviceEnabled) {
                    "Monitoring M-Pesa"
                } else {
                    "Standby"
                }
            )
        }
    }

    private suspend fun executeSingleOrder(order: PurchaseOrderEntity, settings: AutomationSettings) {
        val attempt = order.attemptCount + 1
        _health.value = _health.value.copy(
            isProcessingOrder = true,
            activeOrderId = order.id,
            statusHeadline = "Purchasing ${order.matchedBundleName} for ${order.customerPhone}"
        )

        repository.updateOrder(
            order.copy(
                status = OrderStatus.PROCESSING,
                attemptCount = attempt,
                errorReason = ""
            )
        )

        val rule = order.matchedRuleId?.let { repository.findRuleById(it) }
            ?: repository.findActiveRuleByPrice(order.amountKes)
        val baseCode = rule?.ussdBaseCode ?: settings.defaultUssdRoot
        val rawSequence = (rule?.ussdStepSequence ?: order.ussdStepsSnapshot).ifBlank { "1,{PHONE},1" }
        val resolvedSteps = rawSequence.split(",")
            .map { it.trim().replace("{PHONE}", order.customerPhone) }
            .filter { it.isNotEmpty() }

        val timeoutMs = settings.ussdTimeoutSec * 1000L
        val result: UssdExecutionResult = if (rule?.executionMode == UssdExecutionMode.DIRECT_SHORTCODE) {
            val directCode = rawSequence.replace("{PHONE}", order.customerPhone)
            UssdSessionCoordinator.executeDirectUssd(
                context = context,
                ussdCode = directCode,
                targetSimSlot = settings.targetSimSlot,
                timeoutMs = timeoutMs
            )
        } else {
            UssdSessionCoordinator.executeInteractiveUssd(
                context = context,
                orderId = order.id,
                baseCode = baseCode,
                steps = resolvedSteps,
                targetSimSlot = settings.targetSimSlot,
                autoDismissDialog = settings.autoDismissUssdDialog,
                timeoutMs = timeoutMs
            )
        }

        when (result) {
            is UssdExecutionResult.Success -> {
                val now = System.currentTimeMillis()
                val capturedMessage = result.carrierMessage.trim()
                repository.updateOrder(
                    order.copy(
                        status = OrderStatus.FULFILLED,
                        attemptCount = attempt,
                        lastUssdResponse = capturedMessage,
                        errorReason = "",
                        isDryRun = false,
                        completedAt = now
                    )
                )
                _health.value = _health.value.copy(consecutiveFailures = 0)
                repository.log(
                    LogLevel.SUCCESS,
                    "USSD",
                    "Fulfilled ${order.mpesaCode} (${order.matchedBundleName}) -> ${order.customerPhone}: ${capturedMessage.ifBlank { "Confirmed" }}",
                    order.id
                )
            }
            is UssdExecutionResult.Failure -> {
                val capturedMessage = result.carrierMessage.trim()
                val safaricomSuffix = if (capturedMessage.isNotBlank()) " | Safaricom: $capturedMessage" else ""
                val canRetry = result.isTransient && attempt < order.maxAttempts
                if (canRetry) {
                    val backoffSec = (settings.retryBaseDelaySec * 2.0.pow((attempt - 1).toDouble())).toLong()
                    val retryAt = System.currentTimeMillis() + backoffSec * 1000L
                    repository.updateOrder(
                        order.copy(
                            status = OrderStatus.RETRY_WAITING,
                            attemptCount = attempt,
                            nextRetryAt = retryAt,
                            lastUssdResponse = capturedMessage,
                            errorReason = "${result.reason} (Retry #$attempt in ${backoffSec}s)"
                        )
                    )
                    repository.log(
                        LogLevel.WARNING,
                        "RETRY",
                        "${order.mpesaCode} attempt $attempt failed (${result.reason})$safaricomSuffix",
                        order.id
                    )
                    scope.launch {
                        delay(backoffSec * 1000L + 500L)
                        triggerQueueProcessing()
                    }
                } else {
                    val failures = _health.value.consecutiveFailures + 1
                    _health.value = _health.value.copy(consecutiveFailures = failures)
                    repository.updateOrder(
                        order.copy(
                            status = OrderStatus.FAILED,
                            attemptCount = attempt,
                            nextRetryAt = null,
                            lastUssdResponse = capturedMessage,
                            errorReason = result.reason
                        )
                    )
                    repository.log(
                        LogLevel.ERROR,
                        "USSD",
                        "Order ${order.mpesaCode} FAILED after $attempt attempt(s): ${result.reason}$safaricomSuffix",
                        order.id
                    )
                    notifier.notifyActionRequired(
                        orderId = order.id,
                        title = "Bundle Purchase Failed (${order.mpesaCode})",
                        body = "Ksh ${order.amountKes} for ${order.customerPhone}: ${capturedMessage.ifBlank { result.reason }}"
                    )
                }
            }
        }
    }

    private fun checkSimReady(): Boolean {
        return runCatching {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            val state = tm?.simState ?: TelephonyManager.SIM_STATE_UNKNOWN
            state == TelephonyManager.SIM_STATE_READY || state == TelephonyManager.SIM_STATE_UNKNOWN
        }.getOrDefault(true)
    }

    private fun isAirplaneModeOn(): Boolean {
        return runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
        }.getOrDefault(false)
    }
}

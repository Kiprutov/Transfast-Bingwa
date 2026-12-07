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
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.pow

data class EngineHealthSnapshot(
    val isServiceRunning: Boolean = false,
    val isProcessingOrder: Boolean = false,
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
        val recovered = repository.recoverStuckProcessingOrders()
        if (recovered > 0) {
            repository.log(
                LogLevel.WARNING,
                "RECOVERY",
                "Recovered $recovered interrupted order(s) back into retry queue."
            )
        }
        triggerQueueProcessing()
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
            repository.log(
                LogLevel.INFO,
                "DEDUP",
                "Ignored duplicate M-Pesa ${parsed.mpesaCode} from $sourceChannel."
            )
            return existing.id
        }

        val rule = repository.findActiveRuleByPrice(parsed.amountKes)
        val initialStatus = when {
            rule == null -> OrderStatus.UNMATCHED_AMOUNT
            parsed.customerPhone.isBlank() -> OrderStatus.NEEDS_PHONE
            else -> OrderStatus.QUEUED
        }

        val order = PurchaseOrderEntity(
            mpesaCode = parsed.mpesaCode,
            customerPhone = parsed.customerPhone,
            customerName = parsed.customerName,
            amountKes = parsed.amountKes,
            rawMessage = rawMessage,
            sourceChannel = sourceChannel,
            matchedRuleId = rule?.id,
            matchedBundleName = rule?.bundleName ?: "No rule for Ksh ${parsed.amountKes}",
            ussdStepsSnapshot = rule?.ussdStepSequence ?: "",
            status = initialStatus,
            maxAttempts = settings.maxAutoRetries + 1,
            isDryRun = settings.dryRunMode,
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
                repository.log(
                    LogLevel.INFO,
                    sourceChannel,
                    "Queued ${parsed.mpesaCode}: Ksh ${parsed.amountKes} (${rule?.bundleName}) -> ${parsed.customerPhone}",
                    insertedId
                )
                if (settings.serviceEnabled || sourceChannel == "MANUAL_TEST") {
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
        repository.log(LogLevel.INFO, "RETRY", "Manual retry queued for ${existing.mpesaCode}", orderId)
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

                if (!settings.serviceEnabled && nextOrder.sourceChannel != "MANUAL_TEST") {
                    break
                }

                // Check radio / airplane / SIM readiness before consuming an attempt
                if (!nextOrder.isDryRun && !settings.dryRunMode) {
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
                }

                executeSingleOrder(nextOrder, settings)

                // Inter-USSD cooldown prevents carrier MMI collision
                val cooldownMs = settings.interUssdCooldownSec * 1000L
                delay(cooldownMs)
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

        val rule = repository.findActiveRuleByPrice(order.amountKes)
        val baseCode = rule?.ussdBaseCode ?: settings.defaultUssdRoot
        val rawSequence = (rule?.ussdStepSequence ?: order.ussdStepsSnapshot).ifBlank { "1,{PHONE},1" }
        val resolvedSteps = rawSequence.split(",")
            .map { it.trim().replace("{PHONE}", order.customerPhone) }
            .filter { it.isNotEmpty() }

        val effectiveDryRun = order.isDryRun || settings.dryRunMode
        val result: UssdExecutionResult = if (effectiveDryRun) {
            delay(1_600L)
            val stepTrace = if (rule?.executionMode == UssdExecutionMode.DIRECT_SHORTCODE) {
                resolvedSteps.joinToString("")
            } else {
                "$baseCode → ${resolvedSteps.joinToString(" → ")}"
            }
            UssdExecutionResult.Success(
                "[DRY-RUN] Simulated $stepTrace for ${order.customerPhone}. Confirmed ${order.matchedBundleName}."
            )
        } else {
            val timeoutMs = settings.ussdTimeoutSec * 1000L
            if (rule?.executionMode == UssdExecutionMode.DIRECT_SHORTCODE) {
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
        }

        when (result) {
            is UssdExecutionResult.Success -> {
                val now = System.currentTimeMillis()
                repository.updateOrder(
                    order.copy(
                        status = OrderStatus.FULFILLED,
                        attemptCount = attempt,
                        lastUssdResponse = result.carrierMessage,
                        errorReason = "",
                        isDryRun = effectiveDryRun,
                        completedAt = now
                    )
                )
                _health.value = _health.value.copy(consecutiveFailures = 0)
                repository.log(
                    LogLevel.SUCCESS,
                    "USSD",
                    "Fulfilled ${order.mpesaCode} (${order.matchedBundleName}) -> ${order.customerPhone}: ${result.carrierMessage}",
                    order.id
                )
            }
            is UssdExecutionResult.Failure -> {
                val canRetry = result.isTransient && attempt < order.maxAttempts
                if (canRetry) {
                    val backoffSec = (settings.retryBaseDelaySec * 2.0.pow((attempt - 1).toDouble())).toLong()
                    val retryAt = System.currentTimeMillis() + backoffSec * 1000L
                    repository.updateOrder(
                        order.copy(
                            status = OrderStatus.RETRY_WAITING,
                            attemptCount = attempt,
                            nextRetryAt = retryAt,
                            lastUssdResponse = result.carrierMessage,
                            errorReason = "${result.reason} (Retry #$attempt scheduled in ${backoffSec}s)"
                        )
                    )
                    repository.log(
                        LogLevel.WARNING,
                        "RETRY",
                        "${order.mpesaCode} attempt $attempt failed (${result.reason}). Retrying in ${backoffSec}s.",
                        order.id
                    )
                    // Schedule wake-up after backoff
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
                            lastUssdResponse = result.carrierMessage,
                            errorReason = result.reason
                        )
                    )
                    repository.log(
                        LogLevel.ERROR,
                        "USSD",
                        "Order ${order.mpesaCode} FAILED after $attempt attempt(s): ${result.reason}",
                        order.id
                    )
                    notifier.notifyActionRequired(
                        orderId = order.id,
                        title = "Bundle Purchase Failed (${order.mpesaCode})",
                        body = "Ksh ${order.amountKes} for ${order.customerPhone}: ${result.reason}"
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

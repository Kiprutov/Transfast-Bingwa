package com.example.engine

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull

sealed class UssdExecutionResult {
    data class Success(val carrierMessage: String) : UssdExecutionResult()
    data class Failure(
        val reason: String,
        val isTransient: Boolean,
        val carrierMessage: String = ""
    ) : UssdExecutionResult()
}

data class ActiveUssdSession(
    val orderId: Long,
    val baseCode: String,
    val steps: List<String>,
    val currentStepIndex: Int = 0,
    val autoDismissDialog: Boolean = true,
    val lastHandledDialogHash: Int = 0,
    val lastDialogText: String = "",
    val stepTranscript: List<String> = emptyList(),
    val deferred: CompletableDeferred<UssdExecutionResult> = CompletableDeferred()
)

object UssdSessionCoordinator {
    private val _accessibilityConnected = MutableStateFlow(false)
    val accessibilityConnected: StateFlow<Boolean> = _accessibilityConnected.asStateFlow()

    private val _activeSession = MutableStateFlow<ActiveUssdSession?>(null)
    val activeSession: StateFlow<ActiveUssdSession?> = _activeSession.asStateFlow()

    private val callTimerRegex = Regex("^\\d{1,2}:\\d{2}(:\\d{2})?$")
    private val pureShortcodeRegex = Regex("^[*#][0-9*#]+#$")

    fun setAccessibilityConnected(connected: Boolean) {
        _accessibilityConnected.value = connected
    }

    fun startInteractiveSession(
        orderId: Long,
        baseCode: String,
        steps: List<String>,
        autoDismissDialog: Boolean
    ): ActiveUssdSession {
        val session = ActiveUssdSession(
            orderId = orderId,
            baseCode = baseCode,
            steps = steps,
            currentStepIndex = 0,
            autoDismissDialog = autoDismissDialog
        )
        _activeSession.value = session
        return session
    }

    fun formatStageLabel(baseCode: String, steps: List<String>, completedSteps: Int): String {
        val total = steps.size
        if (total == 0) return "while dialing $baseCode"
        return when {
            completedSteps <= 0 ->
                "at dial $baseCode (before Step 1/$total '${steps.first()}')"
            completedSteps < total ->
                "after Step $completedSteps/$total (sent '${steps[completedSteps - 1]}'), waiting for Step ${completedSteps + 1}/$total ('${steps[completedSteps]}')"
            else ->
                "after final Step $total/$total (sent '${steps.last()}')"
        }
    }

    fun recordDialogObservation(dialogText: String) {
        val current = _activeSession.value ?: return
        val clean = dialogText.trim()
        if (clean.isBlank() || isNonMeaningfulDialogText(clean)) return
        val stageTag = if (current.currentStepIndex <= 0) {
            "[Dial ${current.baseCode}]"
        } else {
            val idx = current.currentStepIndex.coerceAtMost(current.steps.size)
            "[After Step $idx/${current.steps.size} '${current.steps[idx - 1]}']"
        }
        val entry = "$stageTag $clean"
        val updatedTranscript = if (current.stepTranscript.lastOrNull() == entry) {
            current.stepTranscript
        } else {
            (current.stepTranscript + entry).takeLast(10)
        }
        _activeSession.value = current.copy(
            lastDialogText = clean,
            stepTranscript = updatedTranscript
        )
    }

    fun updateStepIndex(newIndex: Int, dialogHash: Int) {
        val current = _activeSession.value ?: return
        _activeSession.value = current.copy(
            currentStepIndex = newIndex,
            lastHandledDialogHash = dialogHash
        )
    }

    fun completeActiveSession(result: UssdExecutionResult) {
        val current = _activeSession.value ?: return
        _activeSession.value = null
        if (!current.deferred.isCompleted) {
            current.deferred.complete(result)
        }
    }

    fun clearSession(): ActiveUssdSession? {
        val current = _activeSession.value
        _activeSession.value = null
        if (current != null && !current.deferred.isCompleted) {
            val stage = formatStageLabel(current.baseCode, current.steps, current.currentStepIndex)
            val meaningful = current.lastDialogText.takeIf { !isNonMeaningfulDialogText(it) }.orEmpty()
            current.deferred.complete(
                UssdExecutionResult.Failure(
                    reason = "USSD session cancelled or timed out $stage",
                    isTransient = true,
                    carrierMessage = meaningful
                )
            )
        }
        return current
    }

    fun isTransientLoadingDialog(responseText: String): Boolean {
        val lower = responseText.trim().lowercase()
        if (lower.isBlank()) return true
        val loadingPhrases = listOf(
            "ussd code running",
            "running ussd",
            "ussd running",
            "please wait",
            "loading",
            "sending",
            "processing request",
            "requesting"
        )
        return lower.length <= 70 && loadingPhrases.any { lower.contains(it) }
    }

    fun isNonMeaningfulDialogText(responseText: String): Boolean {
        val clean = responseText.trim()
        if (clean.isBlank()) return true
        if (isTransientLoadingDialog(clean)) return true

        val lower = clean.lowercase()
        if (callTimerRegex.matches(lower) || pureShortcodeRegex.matches(lower)) return true

        val stripped = lower.trimEnd('.', ':', '!', '…').trim()
        val chromeTitles = setOf(
            "ussd",
            "ussd code",
            "phone",
            "dialer",
            "dialing",
            "calling",
            "call",
            "call ended",
            "hanging up",
            "connecting",
            "safaricom",
            "safaricom+",
            "sim 1",
            "sim 2",
            "sim1",
            "sim2",
            "ok",
            "cancel",
            "send",
            "reply",
            "dismiss",
            "close",
            "done",
            "alert",
            "info",
            "information",
            "network message",
            "carrier info",
            "mobile network",
            "end call",
            "keypad",
            "speaker",
            "mute",
            "hold"
        )
        if (stripped in chromeTitles) return true

        if ((lower.startsWith("calling ") || lower.startsWith("dialing ")) && clean.length <= 45) {
            return true
        }
        if (clean.length <= 2 && !clean.all { it.isDigit() }) {
            return true
        }
        return false
    }

    fun classifyCarrierResponse(responseText: String): UssdExecutionResult? {
        val lower = responseText.trim().lowercase()
        if (lower.isBlank() || isNonMeaningfulDialogText(responseText)) return null

        val mmiAndNetworkTransientKeywords = listOf(
            "connection problem",
            "invalid mmi",
            "network error",
            "service unavailable",
            "timeout",
            "timed out"
        )
        if (mmiAndNetworkTransientKeywords.any { lower.contains(it) }) {
            return UssdExecutionResult.Failure(
                reason = "Transient carrier error: $responseText",
                isTransient = true,
                carrierMessage = responseText
            )
        }

        val fatalKeywords = listOf(
            "insufficient",
            "not enough",
            "low balance",
            "invalid",
            "wrong",
            "incorrect",
            "not eligible",
            "ineligible",
            "not permitted",
            "not allowed",
            "blocked",
            "not registered",
            "not active",
            "already active",
            "cannot",
            "can't",
            "could not",
            "sorry",
            "declined",
            "rejected",
            "cancelled",
            "canceled",
            "expired",
            "exceeded",
            "unsuccessful",
            "okoa jahazi"
        )
        if (fatalKeywords.any { lower.contains(it) }) {
            return UssdExecutionResult.Failure(
                reason = "Carrier rejected request: $responseText",
                isTransient = false,
                carrierMessage = responseText
            )
        }

        val transientKeywords = listOf(
            "unable to process",
            "unable to complete",
            "try again",
            "system error",
            "error occurred",
            "busy",
            "failed"
        )
        if (transientKeywords.any { lower.contains(it) }) {
            return UssdExecutionResult.Failure(
                reason = "Transient carrier error: $responseText",
                isTransient = true,
                carrierMessage = responseText
            )
        }

        val successKeywords = listOf(
            "successfully",
            "you have purchased",
            "you have bought",
            "you have gifted",
            "has been gifted",
            "request is being processed",
            "request has been received",
            "dear customer, you have bought",
            "will receive confirmation",
            "allocated",
            "credited",
            "activated",
            "enjoy your"
        )
        if (successKeywords.any { lower.contains(it) }) {
            return UssdExecutionResult.Success(responseText)
        }

        return null
    }

    suspend fun executeDirectUssd(
        context: Context,
        ussdCode: String,
        targetSimSlot: Int,
        timeoutMs: Long,
        classifyResponse: Boolean = true
    ): UssdExecutionResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return UssdExecutionResult.Failure(
                reason = "Direct background USSD requires Android 8.0+. Switch rule to Interactive Menu.",
                isTransient = false
            )
        }

        val hasCallPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasCallPermission) {
            return UssdExecutionResult.Failure(
                reason = "CALL_PHONE permission not granted",
                isTransient = false
            )
        }

        val baseTelephony = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            ?: return UssdExecutionResult.Failure("Telephony service unavailable", isTransient = false)

        val telephony = resolveSubscriptionTelephony(context, baseTelephony, targetSimSlot)
        val deferred = CompletableDeferred<UssdExecutionResult>()
        val mainHandler = Handler(Looper.getMainLooper())

        try {
            telephony.sendUssdRequest(
                ussdCode,
                object : TelephonyManager.UssdResponseCallback() {
                    override fun onReceiveUssdResponse(
                        telephonyManager: TelephonyManager,
                        request: String,
                        response: CharSequence
                    ) {
                        val text = response.toString().trim()
                        val outcome = if (classifyResponse) {
                            classifyCarrierResponse(text) ?: UssdExecutionResult.Success(text)
                        } else {
                            UssdExecutionResult.Success(text)
                        }
                        if (!deferred.isCompleted) deferred.complete(outcome)
                    }

                    override fun onReceiveUssdResponseFailed(
                        telephonyManager: TelephonyManager,
                        request: String,
                        failureCode: Int
                    ) {
                        val codeMsg = when (failureCode) {
                            TelephonyManager.USSD_RETURN_FAILURE -> "Carrier returned USSD failure (-1)"
                            TelephonyManager.USSD_ERROR_SERVICE_UNAVAIL -> "USSD service unavailable (-2)"
                            else -> "USSD failure code $failureCode"
                        }
                        if (!deferred.isCompleted) {
                            deferred.complete(
                                UssdExecutionResult.Failure(
                                    reason = codeMsg,
                                    isTransient = true,
                                    carrierMessage = codeMsg
                                )
                            )
                        }
                    }
                },
                mainHandler
            )
        } catch (se: SecurityException) {
            return UssdExecutionResult.Failure(
                reason = "Missing phone permission: ${se.message}",
                isTransient = false
            )
        } catch (t: Throwable) {
            return UssdExecutionResult.Failure(
                reason = "USSD dispatch failed: ${t.message}",
                isTransient = true
            )
        }

        return withTimeoutOrNull(timeoutMs) { deferred.await() }
            ?: UssdExecutionResult.Failure(
                reason = "Direct USSD ($ussdCode) timed out after ${timeoutMs / 1000}s",
                isTransient = true
            )
    }

    suspend fun executeInteractiveUssd(
        context: Context,
        orderId: Long,
        baseCode: String,
        steps: List<String>,
        targetSimSlot: Int,
        autoDismissDialog: Boolean,
        timeoutMs: Long
    ): UssdExecutionResult {
        if (!_accessibilityConnected.value) {
            return UssdExecutionResult.Failure(
                reason = "USSD Accessibility Responder is not enabled. Enable it in Setup for interactive USSD menus.",
                isTransient = false
            )
        }

        val hasCallPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasCallPermission) {
            return UssdExecutionResult.Failure(
                reason = "CALL_PHONE permission not granted",
                isTransient = false
            )
        }

        val session = startInteractiveSession(
            orderId = orderId,
            baseCode = baseCode,
            steps = steps,
            autoDismissDialog = autoDismissDialog
        )

        try {
            val dialIntent = Intent(Intent.ACTION_CALL).apply {
                data = Uri.parse("tel:${Uri.encode(baseCode)}")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                if (targetSimSlot >= 0) {
                    putExtra("com.android.phone.extra.slot", targetSimSlot)
                    putExtra("slot", targetSimSlot)
                    putExtra("simSlot", targetSimSlot)
                }
            }
            context.startActivity(dialIntent)
        } catch (t: Throwable) {
            clearSession()
            return UssdExecutionResult.Failure(
                reason = "Unable to dial $baseCode (before Step 1/${steps.size}): ${t.message}",
                isTransient = true
            )
        }

        val result = withTimeoutOrNull(timeoutMs) { session.deferred.await() }
        if (result == null) {
            val expiredSession = clearSession()
            val stage = formatStageLabel(baseCode, steps, expiredSession?.currentStepIndex ?: 0)
            val lastScreen = expiredSession?.lastDialogText
                ?.takeIf { it.isNotBlank() && !isNonMeaningfulDialogText(it) }
                .orEmpty()
            return UssdExecutionResult.Failure(
                reason = "Timed out after ${timeoutMs / 1000}s $stage",
                isTransient = true,
                carrierMessage = lastScreen
            )
        }
        return result
    }

    private fun resolveSubscriptionTelephony(
        context: Context,
        fallback: TelephonyManager,
        targetSimSlot: Int
    ): TelephonyManager {
        if (targetSimSlot < 0) return fallback
        val hasPhoneState = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPhoneState) return fallback

        return runCatching {
            val subManager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
            val activeSubs = subManager?.activeSubscriptionInfoList.orEmpty()
            val match = activeSubs.firstOrNull { it.simSlotIndex == targetSimSlot }
            if (match != null) {
                fallback.createForSubscriptionId(match.subscriptionId)
            } else {
                fallback
            }
        }.getOrDefault(fallback)
    }
}

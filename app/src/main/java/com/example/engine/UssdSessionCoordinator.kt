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

    fun setAccessibilityConnected(connected: Boolean) {
        _accessibilityConnected.value = connected
    }

    fun startInteractiveSession(
        orderId: Long,
        steps: List<String>,
        autoDismissDialog: Boolean
    ): ActiveUssdSession {
        val session = ActiveUssdSession(
            orderId = orderId,
            steps = steps,
            currentStepIndex = 0,
            autoDismissDialog = autoDismissDialog
        )
        _activeSession.value = session
        return session
    }

    fun recordDialogObservation(dialogText: String) {
        val current = _activeSession.value ?: return
        val clean = dialogText.trim()
        if (clean.isBlank() || isTransientLoadingDialog(clean)) return
        val updatedTranscript = if (current.stepTranscript.lastOrNull() == clean) {
            current.stepTranscript
        } else {
            (current.stepTranscript + clean).takeLast(8)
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
            val captured = current.lastDialogText.ifBlank { "No Safaricom dialog captured" }
            current.deferred.complete(
                UssdExecutionResult.Failure(
                    reason = "USSD session cancelled or timed out",
                    isTransient = true,
                    carrierMessage = captured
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
            "please wait",
            "loading",
            "sending"
        )
        return lower.length <= 60 && loadingPhrases.any { lower.contains(it) }
    }

    fun classifyCarrierResponse(responseText: String): UssdExecutionResult? {
        val lower = responseText.trim().lowercase()
        if (lower.isBlank() || isTransientLoadingDialog(lower)) return null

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
                reason = "USSD response timed out after ${timeoutMs / 1000}s",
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
                reason = "Unable to dial $baseCode: ${t.message}",
                isTransient = true
            )
        }

        val result = withTimeoutOrNull(timeoutMs) { session.deferred.await() }
        if (result == null) {
            val expiredSession = clearSession()
            val lastScreen = expiredSession?.lastDialogText?.takeIf { it.isNotBlank() }
            val stepProgress = expiredSession?.let { "${it.currentStepIndex}/${it.steps.size}" } ?: "?/?"
            val captured = if (lastScreen != null) {
                "Timed out at step $stepProgress. Last Safaricom screen: $lastScreen"
            } else {
                "No USSD dialog text captured before ${timeoutMs / 1000}s timeout"
            }
            return UssdExecutionResult.Failure(
                reason = "Interactive $baseCode USSD session timed out after ${timeoutMs / 1000}s",
                isTransient = true,
                carrierMessage = captured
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

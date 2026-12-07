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

    fun clearSession() {
        val current = _activeSession.value
        _activeSession.value = null
        if (current != null && !current.deferred.isCompleted) {
            current.deferred.complete(
                UssdExecutionResult.Failure(
                    reason = "USSD session cancelled or timed out",
                    isTransient = true
                )
            )
        }
    }

    fun classifyCarrierResponse(responseText: String): UssdExecutionResult? {
        val lower = responseText.lowercase()
        val fatalKeywords = listOf(
            "insufficient",
            "not enough",
            "low balance",
            "invalid number",
            "wrong number",
            "not eligible",
            "blocked",
            "invalid pin",
            "wrong pin",
            "not registered"
        )
        if (fatalKeywords.any { lower.contains(it) }) {
            return UssdExecutionResult.Failure(
                reason = "Carrier rejected request: $responseText",
                isTransient = false,
                carrierMessage = responseText
            )
        }

        val transientKeywords = listOf(
            "connection problem",
            "invalid mmi",
            "unable to process",
            "try again",
            "network error",
            "service unavailable",
            "busy",
            "timeout",
            "timed out",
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
            "confirmed",
            "you have purchased",
            "request is being processed",
            "thank you",
            "dear customer, you have bought",
            "allocated"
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
            clearSession()
            return UssdExecutionResult.Failure(
                reason = "Interactive $baseCode USSD session timed out after ${timeoutMs / 1000}s",
                isTransient = true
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

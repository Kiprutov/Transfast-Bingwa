package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.engine.UssdExecutionResult
import com.example.engine.UssdSessionCoordinator

class BingwaUssdAccessibilityService : AccessibilityService() {

    private val dialerPackages = setOf(
        "com.android.phone",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.android.server.telecom",
        "com.miui.securitycenter",
        "com.mediatek.telephony",
        "com.sh.smart.caller",
        "com.transsion.dialer",
        "com.itel.dialer",
        "com.tecno.dialer",
        "com.oplus.dialer",
        "com.coloros.phonemanager",
        "com.huawei.contacts",
        "com.android.incallui"
    )

    override fun onServiceConnected() {
        super.onServiceConnected()
        UssdSessionCoordinator.setAccessibilityConnected(true)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        UssdSessionCoordinator.setAccessibilityConnected(false)
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val accEvent = event ?: return
        val pkg = accEvent.packageName?.toString() ?: return
        if (pkg !in dialerPackages) return

        val session = UssdSessionCoordinator.activeSession.value ?: return
        val root = rootInActiveWindow ?: return

        val dialogText = collectText(root).trim()
        if (dialogText.isBlank()) return

        val editTextNode = findFirstEditableNode(root)

        // Ignore transient dialer progress dialogs like "USSD code running..."
        if (editTextNode == null && UssdSessionCoordinator.isTransientLoadingDialog(dialogText)) {
            return
        }

        val dialogHash = dialogText.hashCode()
        if (dialogHash == session.lastHandledDialogHash) return

        UssdSessionCoordinator.recordDialogObservation(dialogText)

        val classified = UssdSessionCoordinator.classifyCarrierResponse(dialogText)
        if (classified is UssdExecutionResult.Failure) {
            if (session.autoDismissDialog) {
                clickPositiveOrDismissButton(root)
            }
            UssdSessionCoordinator.completeActiveSession(classified)
            return
        }

        if (classified is UssdExecutionResult.Success && editTextNode == null) {
            if (session.autoDismissDialog) {
                clickPositiveOrDismissButton(root)
            }
            UssdSessionCoordinator.completeActiveSession(classified)
            return
        }

        if (editTextNode != null && session.currentStepIndex < session.steps.size) {
            val stepValue = session.steps[session.currentStepIndex]
            editTextNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            val args = Bundle().apply {
                putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    stepValue
                )
            }
            editTextNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)

            val clicked = clickSendButton(root)
            if (clicked) {
                UssdSessionCoordinator.updateStepIndex(
                    newIndex = session.currentStepIndex + 1,
                    dialogHash = dialogHash
                )
            }
            return
        }

        // All steps ran, dialog closed input, but response did not match positive confirmation keywords
        if (editTextNode == null && session.currentStepIndex >= session.steps.size) {
            if (session.autoDismissDialog) {
                clickPositiveOrDismissButton(root)
            }
            UssdSessionCoordinator.completeActiveSession(
                UssdExecutionResult.Failure(
                    reason = "Unconfirmed Safaricom reply — review captured message",
                    isTransient = false,
                    carrierMessage = dialogText
                )
            )
            return
        }

        // Unexpected early non-input dialog before all steps completed (e.g., unrecognized menu termination)
        if (editTextNode == null && session.currentStepIndex < session.steps.size) {
            if (session.autoDismissDialog) {
                clickPositiveOrDismissButton(root)
            }
            UssdSessionCoordinator.completeActiveSession(
                UssdExecutionResult.Failure(
                    reason = "USSD ended early at step ${session.currentStepIndex}/${session.steps.size}",
                    isTransient = false,
                    carrierMessage = dialogText
                )
            )
        }
    }

    override fun onInterrupt() {
        UssdSessionCoordinator.setAccessibilityConnected(false)
    }

    private fun collectText(node: AccessibilityNodeInfo): String {
        val builder = StringBuilder()
        fun traverse(current: AccessibilityNodeInfo) {
            val className = current.className?.toString().orEmpty()
            if (!className.contains("Button") && !className.contains("EditText")) {
                current.text?.toString()?.takeIf { it.isNotBlank() }?.let {
                    if (builder.isNotEmpty()) builder.append(' ')
                    builder.append(it)
                }
            }
            for (i in 0 until current.childCount) {
                current.getChild(i)?.let { traverse(it) }
            }
        }
        traverse(node)
        return builder.toString()
    }

    private fun findFirstEditableNode(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isEditable || node.className?.toString()?.contains("EditText") == true) {
            return node
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findFirstEditableNode(child)
            if (found != null) return found
        }
        return null
    }

    private fun clickSendButton(root: AccessibilityNodeInfo): Boolean {
        val labels = listOf("send", "reply", "ok", "submit", "confirm")
        return clickButtonMatching(root, labels)
    }

    private fun clickPositiveOrDismissButton(root: AccessibilityNodeInfo): Boolean {
        val labels = listOf("ok", "dismiss", "cancel", "close", "done")
        return clickButtonMatching(root, labels)
    }

    private fun clickButtonMatching(
        root: AccessibilityNodeInfo,
        keywords: List<String>
    ): Boolean {
        val buttons = mutableListOf<AccessibilityNodeInfo>()
        fun collectButtons(node: AccessibilityNodeInfo) {
            if (node.className?.toString()?.contains("Button") == true && node.isClickable) {
                buttons.add(node)
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { collectButtons(it) }
            }
        }
        collectButtons(root)

        for (keyword in keywords) {
            val match = buttons.firstOrNull { btn ->
                btn.text?.toString()?.trim()?.lowercase()?.contains(keyword) == true
            }
            if (match != null) {
                return match.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
        }
        return buttons.lastOrNull()?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
    }
}

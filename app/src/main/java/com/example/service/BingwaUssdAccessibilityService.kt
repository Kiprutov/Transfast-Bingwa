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
        val dialogRoot = resolveUssdDialogRoot(accEvent) ?: return

        val dialogText = collectMeaningfulDialogText(dialogRoot).trim()
        val editTextNode = findFirstEditableNode(dialogRoot)

        // Ignore transient dialer progress overlays and chrome-only text when no input field is present
        if (editTextNode == null && UssdSessionCoordinator.isNonMeaningfulDialogText(dialogText)) {
            return
        }

        val stateHash = (dialogText + "|edit=" + (editTextNode != null) + "|step=" + session.currentStepIndex).hashCode()
        if (stateHash == session.lastHandledDialogHash) return

        if (dialogText.isNotBlank() && !UssdSessionCoordinator.isNonMeaningfulDialogText(dialogText)) {
            UssdSessionCoordinator.recordDialogObservation(dialogText)
        }

        val stage = UssdSessionCoordinator.formatStageLabel(
            baseCode = session.baseCode,
            steps = session.steps,
            completedSteps = session.currentStepIndex
        )
        val meaningfulFallback = if (UssdSessionCoordinator.isNonMeaningfulDialogText(dialogText)) {
            session.lastDialogText
        } else {
            dialogText
        }

        val classified = UssdSessionCoordinator.classifyCarrierResponse(dialogText)
        if (classified is UssdExecutionResult.Failure) {
            if (session.autoDismissDialog) {
                clickPositiveOrDismissButton(dialogRoot)
            }
            val cleanedCarrierDetail = classified.reason
                .removePrefix("Carrier rejected request: ")
                .removePrefix("Transient carrier error: ")
                .trim()
            UssdSessionCoordinator.completeActiveSession(
                classified.copy(
                    reason = "Failed $stage: $cleanedCarrierDetail",
                    carrierMessage = meaningfulFallback
                )
            )
            return
        }

        if (classified is UssdExecutionResult.Success && editTextNode == null) {
            if (session.autoDismissDialog) {
                clickPositiveOrDismissButton(dialogRoot)
            }
            UssdSessionCoordinator.completeActiveSession(classified)
            return
        }

        if (editTextNode != null && session.currentStepIndex < session.steps.size) {
            val stepNum = session.currentStepIndex + 1
            val stepValue = session.steps[session.currentStepIndex]
            editTextNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            val args = Bundle().apply {
                putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    stepValue
                )
            }
            val setTextOk = editTextNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            if (!setTextOk) {
                UssdSessionCoordinator.completeActiveSession(
                    UssdExecutionResult.Failure(
                        reason = "Could not enter '$stepValue' at Step $stepNum/${session.steps.size} (${session.baseCode})",
                        isTransient = false,
                        carrierMessage = meaningfulFallback
                    )
                )
                return
            }

            val clicked = clickSendButton(dialogRoot)
            if (clicked) {
                UssdSessionCoordinator.updateStepIndex(
                    newIndex = stepNum,
                    dialogHash = stateHash
                )
            } else {
                UssdSessionCoordinator.completeActiveSession(
                    UssdExecutionResult.Failure(
                        reason = "Send/Reply button not found after entering '$stepValue' at Step $stepNum/${session.steps.size} (${session.baseCode})",
                        isTransient = false,
                        carrierMessage = meaningfulFallback
                    )
                )
            }
            return
        }

        // All configured steps were already sent, yet Safaricom is still asking for another input
        if (editTextNode != null && session.currentStepIndex >= session.steps.size) {
            if (!UssdSessionCoordinator.isNonMeaningfulDialogText(dialogText)) {
                if (session.autoDismissDialog) {
                    clickCancelOrDismissButton(dialogRoot)
                }
                UssdSessionCoordinator.completeActiveSession(
                    UssdExecutionResult.Failure(
                        reason = "Safaricom requested an extra input $stage — update bundle USSD steps",
                        isTransient = false,
                        carrierMessage = meaningfulFallback
                    )
                )
            }
            return
        }

        val hasActionButton = hasDialogButton(dialogRoot)

        // All steps ran and dialog closed input with a readable non-standard Safaricom reply
        if (editTextNode == null && session.currentStepIndex >= session.steps.size && hasActionButton) {
            if (session.autoDismissDialog) {
                clickPositiveOrDismissButton(dialogRoot)
            }
            UssdSessionCoordinator.completeActiveSession(
                UssdExecutionResult.Failure(
                    reason = "Unconfirmed Safaricom reply $stage — check captured message",
                    isTransient = false,
                    carrierMessage = meaningfulFallback
                )
            )
            return
        }

        // Unexpected early non-input dialog AFTER at least 1 step was sent and WITH a dismiss button
        if (editTextNode == null &&
            session.currentStepIndex in 1 until session.steps.size &&
            hasActionButton &&
            dialogText.length >= 12
        ) {
            if (session.autoDismissDialog) {
                clickPositiveOrDismissButton(dialogRoot)
            }
            UssdSessionCoordinator.completeActiveSession(
                UssdExecutionResult.Failure(
                    reason = "USSD ended early $stage",
                    isTransient = false,
                    carrierMessage = meaningfulFallback
                )
            )
        }
    }

    override fun onInterrupt() {
        UssdSessionCoordinator.setAccessibilityConnected(false)
    }

    private fun resolveUssdDialogRoot(accEvent: AccessibilityEvent): AccessibilityNodeInfo? {
        val active = rootInActiveWindow
        if (active != null &&
            active.packageName?.toString() in dialerPackages &&
            !isInCallOrDialpadScreen(active, accEvent.className?.toString())
        ) {
            return active
        }

        // Inspect interactive windows in case an AlertDialog sits over InCallUI
        val candidateWindows = runCatching { windows }.getOrNull().orEmpty()
        for (window in candidateWindows) {
            val root = runCatching { window.root }.getOrNull() ?: continue
            val pkg = root.packageName?.toString() ?: continue
            if (pkg !in dialerPackages) continue
            if (isInCallOrDialpadScreen(root, null)) continue
            if (findFirstEditableNode(root) != null || hasDialogMessageId(root) || hasDialogButton(root)) {
                return root
            }
        }
        return null
    }

    private fun isInCallOrDialpadScreen(root: AccessibilityNodeInfo, eventClassName: String?): Boolean {
        val hasEdit = findFirstEditableNode(root) != null
        val hasMessageId = hasDialogMessageId(root)
        if (hasEdit || hasMessageId) return false

        val cls = eventClassName.orEmpty().lowercase()
        if (cls.contains("incall") || cls.contains("dialtacts") || cls.contains("dialeractivity")) {
            return true
        }

        val callControls = setOf("mute", "keypad", "speaker", "end call", "hang up", "add call", "hold", "bluetooth")
        var matchedControls = 0
        fun scan(node: AccessibilityNodeInfo) {
            val label = (node.text?.toString() ?: node.contentDescription?.toString()).orEmpty().trim().lowercase()
            if (label.isNotEmpty() && callControls.any { label == it || label.contains("end call") }) {
                matchedControls++
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { scan(it) }
            }
        }
        scan(root)
        return matchedControls >= 2
    }

    private fun hasDialogMessageId(root: AccessibilityNodeInfo): Boolean {
        var found = false
        fun scan(node: AccessibilityNodeInfo) {
            if (found) return
            val id = node.viewIdResourceName?.lowercase().orEmpty()
            if (id.endsWith(":id/message") ||
                id.endsWith(":id/dialog_message") ||
                id.endsWith(":id/ussd_message") ||
                id.endsWith(":id/alert_message")
            ) {
                if (!node.text.isNullOrBlank()) {
                    found = true
                    return
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { scan(it) }
            }
        }
        scan(root)
        return found
    }

    private fun collectMeaningfulDialogText(node: AccessibilityNodeInfo): String {
        // 1. Prefer dedicated dialog body TextViews (avoids generic "Phone"/"USSD"/"SIM 1" titles)
        val priorityLines = linkedSetOf<String>()
        fun collectPriority(current: AccessibilityNodeInfo) {
            val className = current.className?.toString().orEmpty()
            val id = current.viewIdResourceName?.lowercase().orEmpty()
            if (!className.contains("Button") && !className.contains("EditText")) {
                if (id.endsWith(":id/message") ||
                    id.endsWith(":id/dialog_message") ||
                    id.endsWith(":id/ussd_message") ||
                    id.endsWith(":id/alert_message") ||
                    id.endsWith(":id/body")
                ) {
                    current.text?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let {
                        priorityLines.add(it)
                    }
                }
            }
            for (i in 0 until current.childCount) {
                current.getChild(i)?.let { collectPriority(it) }
            }
        }
        collectPriority(node)
        if (priorityLines.isNotEmpty()) {
            return priorityLines.joinToString("\n")
        }

        // 2. Fallback: collect non-title, non-button TextViews cleanly
        val fallbackLines = linkedSetOf<String>()
        val ignoredIds = listOf(":id/alerttitle", ":id/title", ":id/title_template", ":id/sim_name", ":id/sim_indicator")
        fun traverse(current: AccessibilityNodeInfo) {
            val className = current.className?.toString().orEmpty()
            val id = current.viewIdResourceName?.lowercase().orEmpty()
            val isIgnoredId = ignoredIds.any { id.endsWith(it) }
            if (!isIgnoredId &&
                !className.contains("Button") &&
                !className.contains("EditText") &&
                !className.contains("ImageView") &&
                !className.contains("ProgressBar")
            ) {
                current.text?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let { txt ->
                    if (!UssdSessionCoordinator.isNonMeaningfulDialogText(txt)) {
                        fallbackLines.add(txt)
                    }
                }
            }
            for (i in 0 until current.childCount) {
                current.getChild(i)?.let { traverse(it) }
            }
        }
        traverse(node)
        if (fallbackLines.isNotEmpty()) {
            return fallbackLines.joinToString("\n")
        }

        // 3. Last resort if carrier returned a short keyword like "OK" alongside no body
        val raw = linkedSetOf<String>()
        fun collectRaw(current: AccessibilityNodeInfo) {
            val className = current.className?.toString().orEmpty()
            if (!className.contains("Button") && !className.contains("EditText")) {
                current.text?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let { raw.add(it) }
            }
            for (i in 0 until current.childCount) {
                current.getChild(i)?.let { collectRaw(it) }
            }
        }
        collectRaw(node)
        return raw.joinToString("\n")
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

    private fun hasDialogButton(root: AccessibilityNodeInfo): Boolean {
        val dialogLabels = listOf("ok", "cancel", "dismiss", "close", "done", "send", "reply")
        val buttons = collectClickableButtons(root)
        return buttons.any { btn ->
            val t = btn.text?.toString()?.trim()?.lowercase().orEmpty()
            dialogLabels.any { t == it || t.contains(it) }
        }
    }

    private fun clickSendButton(root: AccessibilityNodeInfo): Boolean {
        val labels = listOf("send", "reply", "ok", "submit", "confirm")
        return clickButtonMatching(root, labels)
    }

    private fun clickPositiveOrDismissButton(root: AccessibilityNodeInfo): Boolean {
        val labels = listOf("ok", "dismiss", "close", "done", "cancel")
        return clickButtonMatching(root, labels)
    }

    private fun clickCancelOrDismissButton(root: AccessibilityNodeInfo): Boolean {
        val labels = listOf("cancel", "dismiss", "close", "ok")
        return clickButtonMatching(root, labels)
    }

    private fun collectClickableButtons(root: AccessibilityNodeInfo): List<AccessibilityNodeInfo> {
        val buttons = mutableListOf<AccessibilityNodeInfo>()
        fun collect(node: AccessibilityNodeInfo) {
            if (node.className?.toString()?.contains("Button") == true && node.isClickable) {
                buttons.add(node)
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { collect(it) }
            }
        }
        collect(root)
        return buttons
    }

    private fun clickButtonMatching(
        root: AccessibilityNodeInfo,
        keywords: List<String>
    ): Boolean {
        val buttons = collectClickableButtons(root)
        for (keyword in keywords) {
            val match = buttons.firstOrNull { btn ->
                btn.text?.toString()?.trim()?.lowercase()?.contains(keyword) == true
            }
            if (match != null) {
                return match.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
        }
        return if (buttons.size in 1..2) {
            buttons.lastOrNull()?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
        } else {
            false
        }
    }
}

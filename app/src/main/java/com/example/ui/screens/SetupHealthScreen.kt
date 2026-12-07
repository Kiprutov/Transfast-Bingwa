package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AutomationSettings
import com.example.ui.PermissionHealthStatus
import com.example.ui.components.CrispCard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalBingwaColors
import kotlin.math.roundToInt

@Composable
fun SetupHealthScreen(
    permissions: PermissionHealthStatus,
    settings: AutomationSettings,
    onRefreshPermissions: () -> Unit,
    onSetTargetSimSlot: (Int) -> Unit,
    onSetCooldownSec: (Int) -> Unit,
    onSetMaxRetries: (Int) -> Unit,
    onSetRetryDelaySec: (Int) -> Unit,
    onSetUssdTimeoutSec: (Int) -> Unit,
    onSetAutoStartOnBoot: (Boolean) -> Unit,
    onSetAutoDismiss: (Boolean) -> Unit,
    onSetAllowedSenders: (String) -> Unit,
    onSetCommissionRatePercent: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bingwaColors = LocalBingwaColors.current

    val smsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { onRefreshPermissions() }

    val phoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { onRefreshPermissions() }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { onRefreshPermissions() }

    var sendersDraft by remember(settings.allowedSenders) {
        mutableStateOf(settings.allowedSenders)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ReadinessBanner(permissions)
        }

        item {
            Text(
                text = "Permissions & Uptime Guards",
                style = MaterialTheme.typography.titleMedium
            )
        }

        item {
            CrispCard(modifier = Modifier.fillMaxWidth()) {
                PermissionGuardRow(
                    icon = Icons.Rounded.Sms,
                    title = "M-Pesa SMS Access",
                    description = "Reads incoming M-Pesa confirmations in the background.",
                    granted = permissions.smsGranted,
                    actionLabel = "Grant",
                    testTag = "grant_sms_button",
                    onAction = {
                        smsLauncher.launch(
                            arrayOf(
                                Manifest.permission.RECEIVE_SMS,
                                Manifest.permission.READ_SMS
                            )
                        )
                    }
                )
                HorizontalDivider(color = bingwaColors.cardBorder)
                PermissionGuardRow(
                    icon = Icons.Rounded.PhoneInTalk,
                    title = "Phone & Dual-SIM USSD",
                    description = "Dials *180*5# on your selected Safaricom SIM slot.",
                    granted = permissions.phoneGranted,
                    actionLabel = "Grant",
                    testTag = "grant_phone_button",
                    onAction = {
                        phoneLauncher.launch(
                            arrayOf(
                                Manifest.permission.CALL_PHONE,
                                Manifest.permission.READ_PHONE_STATE
                            )
                        )
                    }
                )
                HorizontalDivider(color = bingwaColors.cardBorder)
                PermissionGuardRow(
                    icon = Icons.Rounded.TouchApp,
                    title = "USSD Menu Auto-Responder",
                    description = "Navigates multi-step *180*5# dialogs & captures responses.",
                    granted = permissions.accessibilityEnabled,
                    actionLabel = "Enable",
                    testTag = "open_accessibility_button",
                    onAction = {
                        safeStartActivity(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }
                )
                HorizontalDivider(color = bingwaColors.cardBorder)
                PermissionGuardRow(
                    icon = Icons.Rounded.NotificationsActive,
                    title = "Backup Notification Reader",
                    description = "Fallback reader if OEM battery savers delay SMS broadcasts.",
                    granted = permissions.notificationListenerEnabled,
                    actionLabel = "Enable",
                    testTag = "open_notif_listener_button",
                    onAction = {
                        safeStartActivity(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }
                )
                HorizontalDivider(color = bingwaColors.cardBorder)
                PermissionGuardRow(
                    icon = Icons.Rounded.BatteryChargingFull,
                    title = "Unrestricted Battery Uptime",
                    description = "Prevents Android Doze from pausing background execution.",
                    granted = permissions.batteryOptimizationIgnored,
                    actionLabel = "Allow",
                    testTag = "battery_exempt_button",
                    onAction = {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        if (!safeStartActivity(context, intent)) {
                            safeStartActivity(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        }
                    }
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    HorizontalDivider(color = bingwaColors.cardBorder)
                    PermissionGuardRow(
                        icon = Icons.Rounded.Security,
                        title = "Service & Alert Notifications",
                        description = "Keeps uptime status sticky and alerts on errors.",
                        granted = permissions.notificationsGranted,
                        actionLabel = "Allow",
                        testTag = "grant_notif_button",
                        onAction = {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "SIM & Carrier Resilience",
                style = MaterialTheme.typography.titleMedium
            )
        }

        item {
            CrispCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Safaricom SIM Slot", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(-1 to "Auto", 0 to "SIM 1", 1 to "SIM 2").forEach { (slot, label) ->
                            FilterChip(
                                selected = settings.targetSimSlot == slot,
                                onClick = { onSetTargetSimSlot(slot) },
                                label = { Text(label) }
                            )
                        }
                    }

                    TuningSliderRow(
                        label = "Agent Commission Rate",
                        valueText = "${"%.1f".format(settings.commissionRatePercent)}%",
                        value = settings.commissionRatePercent.toFloat(),
                        range = 0f..20f,
                        onValueChange = { raw ->
                            val snapped = (raw * 2f).roundToInt() / 2.0
                            onSetCommissionRatePercent(snapped)
                        }
                    )

                    TuningSliderRow(
                        label = "Inter-USSD Cooldown",
                        valueText = "${settings.interUssdCooldownSec}s",
                        value = settings.interUssdCooldownSec.toFloat(),
                        range = 2f..15f,
                        onValueChange = { onSetCooldownSec(it.roundToInt()) }
                    )

                    TuningSliderRow(
                        label = "Max Auto-Retries on Transient Error",
                        valueText = "${settings.maxAutoRetries}x",
                        value = settings.maxAutoRetries.toFloat(),
                        range = 0f..6f,
                        onValueChange = { onSetMaxRetries(it.roundToInt()) }
                    )

                    TuningSliderRow(
                        label = "Base Retry Backoff Delay",
                        valueText = "${settings.retryBaseDelaySec}s",
                        value = settings.retryBaseDelaySec.toFloat(),
                        range = 5f..60f,
                        onValueChange = { onSetRetryDelaySec(it.roundToInt()) }
                    )

                    TuningSliderRow(
                        label = "USSD Session Timeout",
                        valueText = "${settings.ussdTimeoutSec}s",
                        value = settings.ussdTimeoutSec.toFloat(),
                        range = 15f..60f,
                        onValueChange = { onSetUssdTimeoutSec(it.roundToInt()) }
                    )

                    HorizontalDivider(color = bingwaColors.cardBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Start on Phone Reboot", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Resumes monitoring automatically after power loss.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.autoStartOnBoot,
                            onCheckedChange = onSetAutoStartOnBoot
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Dismiss USSD Dialog", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Closes completed carrier popups before the next order.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.autoDismissUssdDialog,
                            onCheckedChange = onSetAutoDismiss
                        )
                    }

                    HorizontalDivider(color = bingwaColors.cardBorder)

                    OutlinedTextField(
                        value = sendersDraft,
                        onValueChange = { sendersDraft = it },
                        label = { Text("Allowed M-Pesa Sender IDs") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = { onSetAllowedSenders(sendersDraft) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Save Filter")
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadinessBanner(permissions: PermissionHealthStatus) {
    val bingwaColors = LocalBingwaColors.current
    val progress = permissions.readinessCount / 6f
    CrispCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Uptime Readiness",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "${permissions.readinessCount}/6 Active",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (permissions.readinessCount >= 5) bingwaColors.success else bingwaColors.warning
                )
            }
            LinearProgressIndicator(
                progress = { progress },
                color = if (permissions.readinessCount >= 5) bingwaColors.success else bingwaColors.warning,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
            )
            Text(
                text = if (permissions.readinessCount == 6) {
                    "All uptime guards, dual M-Pesa channels, and USSD services are armed."
                } else {
                    "Enable the remaining guards below to eliminate missed SMS and USSD drops."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PermissionGuardRow(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    testTag: String,
    onAction: () -> Unit
) {
    val bingwaColors = LocalBingwaColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (granted) bingwaColors.success else bingwaColors.warning,
            modifier = Modifier.size(24.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Icon(
                    imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                    contentDescription = if (granted) "Granted" else "Needs action",
                    tint = if (granted) bingwaColors.success else bingwaColors.warning,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FilledTonalButton(
            onClick = onAction,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag(testTag)
        ) {
            Text(if (granted) "Review" else actionLabel)
        }
    }
}

@Composable
private fun TuningSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}

private fun safeStartActivity(context: Context, intent: Intent): Boolean {
    return runCatching {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

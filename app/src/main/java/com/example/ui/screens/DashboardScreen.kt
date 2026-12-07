package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.BingwaUiState
import com.example.ui.components.PurchaseOrderCard
import com.example.ui.components.formatUptime
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalBingwaColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    state: BingwaUiState,
    onToggleService: (Boolean) -> Unit,
    onSetDryRunMode: (Boolean) -> Unit,
    onSubmitTestSms: (String) -> Unit,
    onRetryOrder: (Long, String?) -> Unit,
    onCancelOrder: (Long) -> Unit,
    onNavigateToSetup: () -> Unit,
    onNavigateToOrders: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showTestSmsSheet by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(state.settings.serviceEnabled) {
        while (state.settings.serviceEnabled) {
            nowMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val isRunning = state.settings.serviceEnabled || state.health.isServiceRunning
    val bingwaColors = LocalBingwaColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Hero Uptime Control Card
        item {
            UptimeHeroCard(
                isRunning = isRunning,
                isDryRun = state.settings.dryRunMode,
                headline = state.health.statusHeadline,
                simLabel = when (state.settings.targetSimSlot) {
                    0 -> "SIM 1"
                    1 -> "SIM 2"
                    else -> "AUTO SIM"
                },
                uptimeText = formatUptime(state.settings.serviceStartedAtMillis, nowMillis),
                airplaneMode = state.health.airplaneModeOn,
                onToggleService = { onToggleService(!isRunning) },
                onToggleDryRun = onSetDryRunMode
            )
        }

        // 2. Reliability Guard Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Uptime Guards (${state.permissions.readinessCount}/6)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    TextButton(onClick = onNavigateToSetup) {
                        Text("Configure")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GuardStatusPill(
                        label = "SMS",
                        granted = state.permissions.smsGranted,
                        icon = Icons.Rounded.Sms,
                        onClick = onNavigateToSetup,
                        modifier = Modifier.weight(1f)
                    )
                    GuardStatusPill(
                        label = "Notif",
                        granted = state.permissions.notificationListenerEnabled,
                        icon = Icons.Rounded.NotificationsActive,
                        onClick = onNavigateToSetup,
                        modifier = Modifier.weight(1f)
                    )
                    GuardStatusPill(
                        label = "USSD",
                        granted = state.permissions.accessibilityEnabled,
                        icon = Icons.Rounded.TouchApp,
                        onClick = onNavigateToSetup,
                        modifier = Modifier.weight(1f)
                    )
                    GuardStatusPill(
                        label = "Battery",
                        granted = state.permissions.batteryOptimizationIgnored,
                        icon = Icons.Rounded.BatteryChargingFull,
                        onClick = onNavigateToSetup,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3. Telemetry Metrics Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryTile(
                        title = "Fulfilled Today",
                        value = "${state.metrics.fulfilledToday}",
                        subtitle = "bundles sent",
                        accent = bingwaColors.success,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryTile(
                        title = "Today Revenue",
                        value = "Ksh ${state.metrics.revenueTodayKes}",
                        subtitle = "M-Pesa matched",
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryTile(
                        title = "Success Rate",
                        value = "${state.metrics.successRatePercent}%",
                        subtitle = "USSD completion",
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryTile(
                        title = "Active Queue",
                        value = "${state.metrics.activeQueueCount}",
                        subtitle = if (state.metrics.failedOrActionCount > 0) {
                            "${state.metrics.failedOrActionCount} need attention"
                        } else {
                            "0 failures"
                        },
                        accent = if (state.metrics.failedOrActionCount > 0) {
                            bingwaColors.warning
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Quick Action Bar (Test M-Pesa SMS)
        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Test M-Pesa & *180*5# Pipeline",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Simulate an incoming M-Pesa SMS to verify bundle matching and queue handling.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    OutlinedButton(
                        onClick = { showTestSmsSheet = true },
                        modifier = Modifier.testTag("open_test_sms_button")
                    ) {
                        Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Test SMS")
                    }
                }
            }
        }

        // 5. Active Queue & Recent Orders
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (state.activeQueue.isNotEmpty()) {
                        "Live Queue (${state.activeQueue.size})"
                    } else {
                        "Recent Activity"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
                if (state.orders.isNotEmpty()) {
                    TextButton(onClick = onNavigateToOrders) {
                        Text("View All (${state.orders.size})")
                    }
                }
            }
        }

        val previewOrders = if (state.activeQueue.isNotEmpty()) {
            state.activeQueue.take(5)
        } else {
            state.orders.take(5)
        }

        if (previewOrders.isEmpty()) {
            item {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Ready for M-Pesa Payments",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Start the uptime service above or tap Test SMS to verify your *180*5# bundle automation.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(previewOrders, key = { it.id }) { order ->
                PurchaseOrderCard(
                    order = order,
                    onRetry = onRetryOrder,
                    onCancel = onCancelOrder
                )
            }
        }
    }

    if (showTestSmsSheet) {
        TestSmsBottomSheet(
            isDryRun = state.settings.dryRunMode,
            onToggleDryRun = onSetDryRunMode,
            onDismiss = { showTestSmsSheet = false },
            onSubmit = { sms ->
                onSubmitTestSms(sms)
                showTestSmsSheet = false
            }
        )
    }
}

@Composable
private fun UptimeHeroCard(
    isRunning: Boolean,
    isDryRun: Boolean,
    headline: String,
    simLabel: String,
    uptimeText: String,
    airplaneMode: Boolean,
    onToggleService: () -> Unit,
    onToggleDryRun: (Boolean) -> Unit
) {
    val bingwaColors = LocalBingwaColors.current
    val pulseTransition = rememberInfiniteTransition(label = "uptime_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val gradientColors = if (isRunning) {
        listOf(bingwaColors.heroStart, bingwaColors.heroEnd)
    } else {
        listOf(Color(0xFF1F2A26), Color(0xFF2D3C36))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(gradientColors))
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .alpha(if (isRunning) pulseAlpha else 1f)
                            .clip(CircleShape)
                            .background(if (isRunning) Color(0xFF4ADE80) else Color(0xFF9CA3AF))
                    )
                    Text(
                        text = if (isRunning) "SERVICE ONLINE" else "SERVICE STANDBY",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }

                Surface(
                    color = Color.White.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SimCard,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "$simLabel • *180*5#",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (airplaneMode) "Airplane Mode Active" else headline,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isRunning) "Uptime $uptimeText" else "Tap Start to monitor M-Pesa 24/7",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Button(
                    onClick = onToggleService,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRunning) Color.White.copy(alpha = 0.2f) else Color(0xFF4ADE80),
                        contentColor = if (isRunning) Color.White else Color(0xFF022C17)
                    ),
                    modifier = Modifier.testTag("toggle_service_button")
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isRunning) "Pause" else "Start")
                }
            }

            // Dry-Run Mode Strip inside Hero
            Surface(
                color = if (isDryRun) Color(0xFFF59E0B).copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.2f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (isDryRun) Icons.Rounded.Science else Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = if (isDryRun) Color(0xFFFCD34D) else Color(0xFF6EE7B7),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isDryRun) {
                                "Dry-Run Safe Mode (no real USSD spent)"
                            } else {
                                "Live Fulfillment (*180*5# auto-dial active)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White
                        )
                    }
                    Switch(
                        checked = isDryRun,
                        onCheckedChange = onToggleDryRun,
                        modifier = Modifier.testTag("dry_run_switch")
                    )
                }
            }
        }
    }
}

@Composable
private fun GuardStatusPill(
    label: String,
    granted: Boolean,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bingwaColors = LocalBingwaColors.current
    val bg by animateColorAsState(
        targetValue = if (granted) bingwaColors.successContainer else bingwaColors.warningContainer,
        label = "guard_bg"
    )
    val fg = if (granted) bingwaColors.success else bingwaColors.warning

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = bg,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = "$label status",
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun TelemetryTile(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TestSmsBottomSheet(
    isDryRun: Boolean,
    onToggleDryRun: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    val randomCode = remember {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        "U" + (1..9).map { chars.random() }.joinToString("")
    }
    var smsText by remember {
        mutableStateOf(
            "$randomCode Confirmed. You have received Ksh50.00 from JOHN KAMAU 254712345678 on 7/12/26 at 10:42 AM. New M-PESA balance is Ksh2,450.00."
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Simulate Incoming M-Pesa SMS",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Choose a sample M-Pesa confirmation or paste a real message to test parsing and queue execution.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = false,
                    onClick = {
                        smsText = "${randomCode}1 Confirmed. You have received Ksh50.00 from JOHN KAMAU 254712345678 on 7/12/26 at 10:42 AM."
                    },
                    label = { Text("Ksh 50 Standard") }
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        smsText = "${randomCode}2 Confirmed. on 7/12/26 at 11:05 AM. Ksh99.00 received from 254722987654 MARY WANJIKU."
                    },
                    label = { Text("Ksh 99 Till") }
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        smsText = "${randomCode}3 Confirmed. You have received Ksh250.00 from PETER OTIENO 254712***678 on 7/12/26 at 11:10 AM."
                    },
                    label = { Text("Masked #") }
                )
            }

            OutlinedTextField(
                value = smsText,
                onValueChange = { smsText = it },
                label = { Text("Raw M-Pesa SMS") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("test_sms_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Dry-Run Safe Mode",
                    style = MaterialTheme.typography.bodyMedium
                )
                Switch(checked = isDryRun, onCheckedChange = onToggleDryRun)
            }

            Button(
                onClick = { onSubmit(smsText) },
                enabled = smsText.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("submit_test_sms_button")
            ) {
                Text(if (isDryRun) "Queue Dry-Run Test" else "Queue Live USSD Purchase")
            }
        }
    }
}

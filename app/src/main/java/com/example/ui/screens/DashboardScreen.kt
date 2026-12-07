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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.BingwaUiState
import com.example.ui.components.BuyForNumberBottomSheet
import com.example.ui.components.PurchaseOrderCard
import com.example.ui.components.formatUptime
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalBingwaColors
import kotlinx.coroutines.delay

@Composable
fun DashboardScreen(
    state: BingwaUiState,
    onToggleService: (Boolean) -> Unit,
    onSyncSms: () -> Unit,
    onBuyBundle: (phone: String, ruleId: Long, customerName: String) -> Unit,
    onRetryOrder: (Long, String?) -> Unit,
    onCancelOrder: (Long) -> Unit,
    onNavigateToSetup: () -> Unit,
    onNavigateToOrders: () -> Unit,
    modifier: Modifier = Modifier
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showBuySheet by remember { mutableStateOf(false) }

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
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Minimal Live Uptime Control Card
        item {
            UptimeHeroCard(
                isRunning = isRunning,
                headline = state.health.statusHeadline,
                simLabel = when (state.settings.targetSimSlot) {
                    0 -> "SIM 1"
                    1 -> "SIM 2"
                    else -> "AUTO SIM"
                },
                uptimeText = formatUptime(state.settings.serviceStartedAtMillis, nowMillis),
                airplaneMode = state.health.airplaneModeOn,
                onToggleService = { onToggleService(!isRunning) }
            )
        }

        // 2. Compact Readiness Guards Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GuardStatusPill(
                    label = "SMS",
                    granted = state.permissions.smsGranted,
                    onClick = onNavigateToSetup,
                    modifier = Modifier.weight(1f)
                )
                GuardStatusPill(
                    label = "Notif",
                    granted = state.permissions.notificationListenerEnabled,
                    onClick = onNavigateToSetup,
                    modifier = Modifier.weight(1f)
                )
                GuardStatusPill(
                    label = "USSD",
                    granted = state.permissions.accessibilityEnabled,
                    onClick = onNavigateToSetup,
                    modifier = Modifier.weight(1f)
                )
                GuardStatusPill(
                    label = "Battery",
                    granted = state.permissions.batteryOptimizationIgnored,
                    onClick = onNavigateToSetup,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. Minimal Today's Telemetry
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TelemetryTile(
                    title = "Fulfilled Today",
                    value = "${state.metrics.fulfilledToday}",
                    subtitle = "${state.metrics.successRatePercent}% success",
                    accent = bingwaColors.success,
                    modifier = Modifier.weight(1f)
                )
                TelemetryTile(
                    title = "Revenue Today",
                    value = "Ksh ${state.metrics.revenueTodayKes}",
                    subtitle = if (state.metrics.activeQueueCount > 0) {
                        "${state.metrics.activeQueueCount} in queue"
                    } else if (state.metrics.failedOrActionCount > 0) {
                        "${state.metrics.failedOrActionCount} need attention"
                    } else {
                        "Queue clear"
                    },
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Direct Buy for Number button
        item {
            FilledTonalButton(
                onClick = { showBuySheet = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_buy_for_number_button")
            ) {
                Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Buy Bundle for a Number")
            }
        }

        // 4. Live Queue & Recent Orders Header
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
                        "Recent Orders"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = onSyncSms,
                        modifier = Modifier.testTag("sync_sms_button")
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sync SMS")
                    }
                    if (state.orders.isNotEmpty()) {
                        TextButton(onClick = onNavigateToOrders) {
                            Text("All (${state.orders.size})")
                        }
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
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "Listening for M-Pesa Payments",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Incoming M-Pesa confirmations will automatically queue and dial *180*5#.",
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

    if (showBuySheet) {
        BuyForNumberBottomSheet(
            rules = state.rules,
            onDismiss = { showBuySheet = false },
            onConfirmPurchase = { phone, ruleId, name ->
                showBuySheet = false
                onBuyBundle(phone, ruleId, name)
            }
        )
    }
}

@Composable
private fun UptimeHeroCard(
    isRunning: Boolean,
    headline: String,
    simLabel: String,
    uptimeText: String,
    airplaneMode: Boolean,
    onToggleService: () -> Unit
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
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                        text = if (isRunning) "LIVE • *180*5#" else "STANDBY",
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
                            text = simLabel,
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
                        text = if (isRunning) "Uptime $uptimeText" else "Tap Start for 24/7 automation",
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
        }
    }
}

@Composable
private fun GuardStatusPill(
    label: String,
    granted: Boolean,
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
        Row(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = "$label status",
                tint = fg,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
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
            verticalArrangement = Arrangement.spacedBy(3.dp)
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

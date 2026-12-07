package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.BingwaUiState
import com.example.ui.components.BuyForNumberDialog
import com.example.ui.components.CrispCard
import com.example.ui.components.PurchaseOrderCard
import com.example.ui.components.formatTimestamp
import com.example.ui.components.formatUptime
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalBingwaColors
import kotlinx.coroutines.delay

@Composable
fun DashboardScreen(
    state: BingwaUiState,
    onToggleService: (Boolean) -> Unit,
    onSyncSms: () -> Unit,
    onCheckBalance: () -> Unit,
    onBuyBundle: (phone: String, ruleId: Long, customerName: String) -> Unit,
    onRetryOrder: (Long, String?) -> Unit,
    onCancelOrder: (Long) -> Unit,
    onNavigateToSetup: () -> Unit,
    onNavigateToOrders: () -> Unit,
    modifier: Modifier = Modifier
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showBuySheet by remember { mutableStateOf(false) }
    var buyInitialCategory by remember { mutableStateOf("All") }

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
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Flagship Live Telemetry Hero Card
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

        // 2. Quick-Dispatch Section: Buy for Number + Patamore (Okoa-OK) + SMS
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable {
                            buyInitialCategory = "All"
                            showBuySheet = true
                        }
                        .testTag("open_buy_for_number_button"),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, bingwaColors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Send,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Buy Bundle for a Number",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Direct *180*5# purchase for walk-in or cash orders",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable {
                                buyInitialCategory = "Patamore"
                                showBuySheet = true
                            }
                            .testTag("open_patamore_buy_button"),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Patamore Data",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Okoa Jahazi OK",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable {
                                buyInitialCategory = "SMS"
                                showBuySheet = true
                            }
                            .testTag("open_sms_buy_button"),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, bingwaColors.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sms,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Buy SMS",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "SMS for number",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Compact Uptime Guards Strip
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

        // 4. Precision KPI Telemetry Cards + Airtime Balance (*144#)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TelemetryKpiCard(
                        title = "Fulfilled Today",
                        value = "${state.metrics.fulfilledToday}",
                        subtitle = "${state.metrics.successRatePercent}% success rate",
                        icon = Icons.Rounded.TrendingUp,
                        accent = bingwaColors.success,
                        progress = state.metrics.successRatePercent / 100f,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryKpiCard(
                        title = "Revenue Today",
                        value = "Ksh ${state.metrics.revenueTodayKes}",
                        subtitle = when {
                            state.metrics.activeQueueCount > 0 -> "${state.metrics.activeQueueCount} in queue"
                            state.metrics.failedOrActionCount > 0 -> "${state.metrics.failedOrActionCount} need action"
                            else -> "All clear"
                        },
                        icon = Icons.Rounded.AccountBalanceWallet,
                        accent = MaterialTheme.colorScheme.primary,
                        progress = null,
                        modifier = Modifier.weight(1f)
                    )
                }

                AirtimeBalanceStatCard(
                    balanceKes = state.settings.airtimeBalanceKes,
                    updatedAtMillis = state.settings.balanceUpdatedAtMillis,
                    isChecking = state.health.isCheckingBalance,
                    onCheckBalance = onCheckBalance,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 5. Live Queue & Recent Orders Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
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
                            Text("View All")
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
                CrispCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Text(
                            text = "Ready for M-Pesa Payments",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Incoming M-Pesa confirmations automatically queue and dial *180*5#.",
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
        BuyForNumberDialog(
            rules = state.rules,
            initialCategory = buyInitialCategory,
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
            animation = tween(1050),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val gradientColors = if (isRunning) {
        listOf(bingwaColors.heroStart, bingwaColors.heroEnd)
    } else {
        listOf(Color(0xFF15201C), Color(0xFF21312B))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(gradientColors))
            .drawBehind {
                val center = Offset(size.width * 0.92f, size.height * 0.18f)
                val ringColor = Color.White.copy(alpha = if (isRunning) 0.08f else 0.04f)
                drawCircle(color = ringColor, radius = 90.dp.toPx(), center = center, style = Stroke(width = 1.dp.toPx()))
                drawCircle(color = ringColor, radius = 140.dp.toPx(), center = center, style = Stroke(width = 1.dp.toPx()))
                drawCircle(color = ringColor, radius = 190.dp.toPx(), center = center, style = Stroke(width = 1.dp.toPx()))
            }
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .alpha(if (isRunning) pulseAlpha else 1f)
                                .clip(CircleShape)
                                .background(if (isRunning) Color(0xFF4ADE80) else Color(0xFF9CA3AF))
                        )
                        Text(
                            text = if (isRunning) "LIVE • *180*5#" else "STANDBY",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }

                Surface(
                    color = Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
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
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isRunning) "UPTIME $uptimeText" else "Start background automation",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Button(
                    onClick = onToggleService,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRunning) Color.White.copy(alpha = 0.22f) else Color(0xFF4ADE80),
                        contentColor = if (isRunning) Color.White else Color(0xFF022C17)
                    ),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("toggle_service_button")
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isRunning) "Pause" else "Start",
                        style = MaterialTheme.typography.labelLarge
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bingwaColors = LocalBingwaColors.current
    val bg by animateColorAsState(
        targetValue = if (granted) MaterialTheme.colorScheme.surface else bingwaColors.warningContainer,
        label = "guard_bg"
    )
    val fg = if (granted) bingwaColors.success else bingwaColors.warning
    val borderColor = if (granted) bingwaColors.cardBorder else bingwaColors.warning.copy(alpha = 0.35f)

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = bg,
        border = BorderStroke(1.dp, borderColor),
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
private fun TelemetryKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    progress: Float?,
    modifier: Modifier = Modifier
) {
    CrispCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    color = accent,
                    trackColor = accent.copy(alpha = 0.15f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AirtimeBalanceStatCard(
    balanceKes: Double?,
    updatedAtMillis: Long,
    isChecking: Boolean,
    onCheckBalance: () -> Unit,
    modifier: Modifier = Modifier
) {
    CrispCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Airtime Balance (*144#)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (balanceKes != null) "Ksh ${"%.2f".format(balanceKes)}" else "Not checked yet",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (balanceKes != null) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (updatedAtMillis > 0L) {
                        "Last checked at ${formatTimestamp(updatedAtMillis)}"
                    } else {
                        "Tap Check Balance to query SIM airtime"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(12.dp))

            FilledTonalButton(
                onClick = onCheckBalance,
                enabled = !isChecking,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier
                    .height(40.dp)
                    .testTag("check_balance_button")
            ) {
                if (isChecking) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(15.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Check airtime balance",
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isChecking) "Checking..." else "Check Balance",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

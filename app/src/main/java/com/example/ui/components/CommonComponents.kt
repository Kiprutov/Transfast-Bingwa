package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BundleRuleEntity
import com.example.data.OrderStatus
import com.example.data.PurchaseOrderEntity
import com.example.data.UssdExecutionMode
import com.example.engine.MpesaMessageParser
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalBingwaColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CrispCard(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit
) {
    val bingwaColors = LocalBingwaColors.current
    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, bingwaColors.cardBorder),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(content = content)
    }
}

@Composable
fun SegmentedPillTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val bingwaColors = LocalBingwaColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, bingwaColors.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabs.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                val bg by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    label = "seg_bg"
                )
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(index) },
                    shape = RoundedCornerShape(12.dp),
                    color = bg,
                    shadowElevation = if (selected) 1.dp else 0.dp
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OrderStatusBadge(status: OrderStatus, isDryRun: Boolean = false) {
    val bingwaColors = LocalBingwaColors.current
    val (label, containerColor, contentColor) = when (status) {
        OrderStatus.FULFILLED -> Triple(
            "FULFILLED",
            bingwaColors.successContainer,
            bingwaColors.success
        )
        OrderStatus.PROCESSING -> Triple(
            "DIALING *180*5#",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.primary
        )
        OrderStatus.QUEUED -> Triple(
            "QUEUED",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.secondary
        )
        OrderStatus.RETRY_WAITING -> Triple(
            "RETRYING",
            bingwaColors.warningContainer,
            bingwaColors.warning
        )
        OrderStatus.NEEDS_PHONE -> Triple(
            "NEEDS PHONE",
            bingwaColors.warningContainer,
            bingwaColors.warning
        )
        OrderStatus.UNMATCHED_AMOUNT -> Triple(
            "NO RULE",
            bingwaColors.warningContainer,
            bingwaColors.warning
        )
        OrderStatus.FAILED -> Triple(
            "FAILED",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.error
        )
        OrderStatus.CANCELLED -> Triple(
            "CANCELLED",
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = contentColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun PurchaseOrderCard(
    order: PurchaseOrderEntity,
    onRetry: (Long, String?) -> Unit,
    onCancel: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showPhoneFixDialog by remember { mutableStateOf(false) }
    val bingwaColors = LocalBingwaColors.current

    CrispCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatusCircleIcon(order.status)
                    Column {
                        Text(
                            text = order.mpesaCode,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            )
                        )
                        Text(
                            text = "${formatTimestamp(order.createdAt)} • ${order.sourceChannel.replace("_", " ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OrderStatusBadge(order.status, order.isDryRun)
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = bingwaColors.subtleSurface,
                border = BorderStroke(1.dp, bingwaColors.cardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = order.matchedBundleName.ifBlank { "Unmatched Bundle" },
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.PhoneAndroid,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (order.customerPhone.isNotBlank()) {
                                    "${order.customerPhone} • ${order.customerName}"
                                } else {
                                    "Number masked (${order.customerName})"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Ksh ${order.amountKes}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            val detailNote = when {
                order.errorReason.isNotBlank() -> order.errorReason
                order.lastUssdResponse.isNotBlank() -> order.lastUssdResponse
                else -> ""
            }
            if (detailNote.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = detailNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (order.status == OrderStatus.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (order.status in listOf(
                    OrderStatus.FAILED,
                    OrderStatus.NEEDS_PHONE,
                    OrderStatus.UNMATCHED_AMOUNT,
                    OrderStatus.RETRY_WAITING,
                    OrderStatus.QUEUED
                )
            ) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (order.status == OrderStatus.NEEDS_PHONE) {
                        Button(
                            onClick = { showPhoneFixDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("fix_phone_button_${order.id}")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Enter Phone & Fulfill")
                        }
                    } else if (order.status != OrderStatus.QUEUED) {
                        FilledTonalButton(
                            onClick = { onRetry(order.id, null) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("retry_order_button_${order.id}")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry Now")
                        }
                    }

                    if (order.status in listOf(OrderStatus.QUEUED, OrderStatus.RETRY_WAITING, OrderStatus.NEEDS_PHONE)) {
                        OutlinedButton(
                            onClick = { onCancel(order.id) },
                            modifier = Modifier.testTag("cancel_order_button_${order.id}")
                        ) {
                            Text("Cancel")
                        }
                    }
                }
            }
        }
    }

    if (showPhoneFixDialog) {
        FixPhoneDialog(
            mpesaCode = order.mpesaCode,
            customerName = order.customerName,
            initialPhone = order.customerPhone,
            onDismiss = { showPhoneFixDialog = false },
            onConfirm = { phone ->
                showPhoneFixDialog = false
                onRetry(order.id, phone)
            }
        )
    }
}

@Composable
private fun StatusCircleIcon(status: OrderStatus) {
    val bingwaColors = LocalBingwaColors.current
    val (icon, tint, bg) = when (status) {
        OrderStatus.FULFILLED -> Triple(
            Icons.Rounded.CheckCircle,
            bingwaColors.success,
            bingwaColors.successContainer
        )
        OrderStatus.FAILED -> Triple(
            Icons.Rounded.Error,
            MaterialTheme.colorScheme.error,
            MaterialTheme.colorScheme.errorContainer
        )
        OrderStatus.PROCESSING -> Triple(
            Icons.Rounded.Sync,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primaryContainer
        )
        else -> Triple(
            Icons.Rounded.HourglassTop,
            bingwaColors.warning,
            bingwaColors.warningContainer
        )
    }
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = status.name,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun FixPhoneDialog(
    mpesaCode: String,
    customerName: String,
    initialPhone: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var phoneInput by remember { mutableStateOf(initialPhone) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Enter Recipient Phone") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "M-Pesa $mpesaCode from $customerName had a masked number. Enter Safaricom number (e.g. 0712345678).",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = { phoneInput = it },
                    label = { Text("Safaricom Phone") },
                    placeholder = { Text("0712345678") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(phoneInput) },
                enabled = phoneInput.filter { it.isDigit() }.length >= 9
            ) {
                Text("Queue Bundle")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuyForNumberBottomSheet(
    rules: List<BundleRuleEntity>,
    preselectedRuleId: Long? = null,
    onDismiss: () -> Unit,
    onConfirmPurchase: (phone: String, ruleId: Long, customerName: String) -> Unit
) {
    val activeRules = remember(rules) {
        val active = rules.filter { it.isActive }
        active.ifEmpty { rules }
    }
    var selectedRuleId by remember(activeRules, preselectedRuleId) {
        mutableLongStateOf(
            preselectedRuleId?.takeIf { id -> activeRules.any { it.id == id } }
                ?: activeRules.firstOrNull()?.id
                ?: 0L
        )
    }
    var phoneInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }

    val normalizedPhone = MpesaMessageParser.normalizeKenyanPhone(phoneInput)
    val selectedRule = activeRules.firstOrNull { it.id == selectedRuleId }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Buy Bundle for Number",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Dispatch a Safaricom *180*5# bundle directly to any recipient.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = phoneInput,
                onValueChange = { phoneInput = it },
                label = { Text("Recipient Phone") },
                placeholder = { Text("0712345678 or 0112345678") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                isError = phoneInput.isNotBlank() && normalizedPhone == null,
                supportingText = if (phoneInput.isNotBlank() && normalizedPhone == null) {
                    { Text("Enter a valid 10-digit Safaricom number") }
                } else if (normalizedPhone != null) {
                    { Text("Ready: $normalizedPhone") }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("buy_for_number_phone_input")
            )

            OutlinedTextField(
                value = noteInput,
                onValueChange = { noteInput = it },
                label = { Text("Customer Name / Note (Optional)") },
                placeholder = { Text("Direct Sale") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Select Bundle",
                style = MaterialTheme.typography.titleSmall
            )

            if (activeRules.isEmpty()) {
                Text(
                    text = "Add at least one bundle rule in the Bundles tab first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    activeRules.forEach { rule ->
                        FilterChip(
                            selected = rule.id == selectedRuleId,
                            onClick = { selectedRuleId = rule.id },
                            label = {
                                Text("Ksh ${rule.priceKes} • ${rule.bundleName}")
                            }
                        )
                    }
                }
            }

            if (selectedRule != null) {
                val previewPhone = normalizedPhone ?: "{PHONE}"
                val trace = if (selectedRule.executionMode == UssdExecutionMode.DIRECT_SHORTCODE) {
                    selectedRule.ussdStepSequence.replace("{PHONE}", previewPhone)
                } else {
                    "${selectedRule.ussdBaseCode} → ${selectedRule.ussdStepSequence.replace("{PHONE}", previewPhone).replace(",", " → ")}"
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = trace,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            Button(
                onClick = {
                    if (normalizedPhone != null && selectedRule != null) {
                        onConfirmPurchase(normalizedPhone, selectedRule.id, noteInput)
                    }
                },
                enabled = normalizedPhone != null && selectedRule != null,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("confirm_buy_for_number_button")
            ) {
                Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (selectedRule != null) {
                        "Buy Ksh ${selectedRule.priceKes} Bundle"
                    } else {
                        "Buy Bundle"
                    }
                )
            }
        }
    }
}

fun formatTimestamp(millis: Long): String {
    val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    return sdf.format(Date(millis))
}

fun formatUptime(startedAtMillis: Long, nowMillis: Long): String {
    if (startedAtMillis <= 0L || nowMillis < startedAtMillis) return "00:00:00"
    val totalSec = (nowMillis - startedAtMillis) / 1000L
    val hours = totalSec / 3600
    val minutes = (totalSec % 3600) / 60
    val seconds = totalSec % 60
    return String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds)
}

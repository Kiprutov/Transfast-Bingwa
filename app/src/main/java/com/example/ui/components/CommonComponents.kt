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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
            "DIALING USSD",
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
    var showOrderDetailDialog by remember { mutableStateOf(false) }
    val bingwaColors = LocalBingwaColors.current

    CrispCard(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable { showOrderDetailDialog = true }
            .testTag("order_card_${order.id}")
    ) {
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

            if (order.errorReason.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = order.errorReason,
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

            if (order.lastUssdResponse.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = bingwaColors.subtleSurface,
                    border = BorderStroke(1.dp, bingwaColors.cardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Safaricom Reply:",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Tap for full message",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = order.lastUssdResponse,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Tap for transaction details",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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

    if (showOrderDetailDialog) {
        OrderDetailDialog(
            order = order,
            onDismiss = { showOrderDetailDialog = false },
            onEnterPhone = {
                showOrderDetailDialog = false
                showPhoneFixDialog = true
            },
            onRetry = {
                showOrderDetailDialog = false
                onRetry(order.id, null)
            },
            onCancel = {
                showOrderDetailDialog = false
                onCancel(order.id)
            }
        )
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
fun OrderDetailDialog(
    order: PurchaseOrderEntity,
    onDismiss: () -> Unit,
    onEnterPhone: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit
) {
    val bingwaColors = LocalBingwaColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 520.dp)
                .heightIn(max = 720.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, bingwaColors.cardBorder),
            tonalElevation = 0.dp,
            shadowElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatusCircleIcon(order.status)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = order.mpesaCode,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            )
                        )
                        Text(
                            text = "${order.matchedBundleName.ifBlank { "Unmatched Bundle" }} • Ksh ${order.amountKes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OrderStatusBadge(order.status, order.isDryRun)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                HorizontalDivider(color = bingwaColors.cardBorder)

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = bingwaColors.subtleSurface,
                        border = BorderStroke(1.dp, bingwaColors.cardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OrderMetaRow("Recipient", order.customerPhone.ifBlank { "Masked / Pending" })
                            OrderMetaRow("Customer", order.customerName.ifBlank { "Unknown" })
                            OrderMetaRow("Source", order.sourceChannel.replace("_", " "))
                            OrderMetaRow("Attempts", "${order.attemptCount}/${order.maxAttempts}")
                            OrderMetaRow("Created", formatTimestamp(order.createdAt))
                            OrderMetaRow("Updated", formatTimestamp(order.updatedAt))
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Safaricom Last Message",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = bingwaColors.subtleSurface,
                            border = BorderStroke(1.dp, bingwaColors.cardBorder)
                        ) {
                            SelectionContainer {
                                Text(
                                    text = order.lastUssdResponse.ifBlank {
                                        "No meaningful Safaricom carrier reply was received yet (see Status / Failure Reason below)."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (order.lastUssdResponse.isNotBlank()) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }

                    if (order.errorReason.isNotBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Status / Failure Reason",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (order.status == OrderStatus.FAILED) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = if (order.status == OrderStatus.FAILED) {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                                } else {
                                    bingwaColors.subtleSurface
                                },
                                border = BorderStroke(1.dp, bingwaColors.cardBorder)
                            ) {
                                SelectionContainer {
                                    Text(
                                        text = order.errorReason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (order.status == OrderStatus.FAILED) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (order.rawMessage.isNotBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Original M-Pesa / Source Message",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = bingwaColors.subtleSurface,
                                border = BorderStroke(1.dp, bingwaColors.cardBorder)
                            ) {
                                SelectionContainer {
                                    Text(
                                        text = order.rawMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = bingwaColors.cardBorder)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (order.status == OrderStatus.NEEDS_PHONE) {
                        Button(
                            onClick = onEnterPhone,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Enter Phone & Fulfill")
                        }
                    } else if (order.status in listOf(
                            OrderStatus.FAILED,
                            OrderStatus.UNMATCHED_AMOUNT,
                            OrderStatus.RETRY_WAITING
                        )
                    ) {
                        FilledTonalButton(
                            onClick = onRetry,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry Now")
                        }
                    }

                    if (order.status in listOf(OrderStatus.QUEUED, OrderStatus.RETRY_WAITING, OrderStatus.NEEDS_PHONE)) {
                        OutlinedButton(
                            onClick = onCancel,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Cancel Order")
                        }
                    }

                    TextButton(onClick = onDismiss) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderMetaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurface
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
        shape = RoundedCornerShape(12.dp),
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
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(phoneInput) },
                enabled = phoneInput.filter { it.isDigit() }.length >= 9,
                shape = RoundedCornerShape(10.dp)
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

fun bundleCategoryIcon(category: String): ImageVector = when {
    category.equals("Patamore", ignoreCase = true) -> Icons.Rounded.VerifiedUser
    category.equals("Minutes", ignoreCase = true) -> Icons.Rounded.PhoneInTalk
    category.equals("SMS", ignoreCase = true) -> Icons.Rounded.Sms
    category.equals("Combo", ignoreCase = true) -> Icons.Rounded.AutoAwesomeMosaic
    else -> Icons.Rounded.Wifi
}

@Composable
fun UssdFlowStepStrip(
    baseCode: String,
    stepSequence: String,
    executionMode: UssdExecutionMode,
    modifier: Modifier = Modifier
) {
    val bingwaColors = LocalBingwaColors.current
    val tokens = remember(baseCode, stepSequence, executionMode) {
        if (executionMode == UssdExecutionMode.DIRECT_SHORTCODE) {
            listOf(stepSequence.trim().ifBlank { "*180*5#" })
        } else {
            val base = baseCode.trim().ifBlank { "*180*5#" }
            val parts = stepSequence.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            listOf(base) + parts
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = bingwaColors.subtleSurface,
        border = BorderStroke(1.dp, bingwaColors.cardBorder),
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tokens.forEachIndexed { index, token ->
                val isPhonePlaceholder = token.contains("{PHONE}")
                Surface(
                    color = when {
                        index == 0 -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        isPhonePlaceholder -> MaterialTheme.colorScheme.secondaryContainer
                        else -> MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            index == 0 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                            isPhonePlaceholder -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)
                            else -> bingwaColors.cardBorder
                        }
                    ),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = token,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = when {
                            index == 0 -> MaterialTheme.colorScheme.primary
                            isPhonePlaceholder -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                if (index < tokens.lastIndex) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun BuyForNumberDialog(
    rules: List<BundleRuleEntity>,
    preselectedRuleId: Long? = null,
    initialCategory: String = "All",
    onDismiss: () -> Unit,
    onConfirmPurchase: (phone: String, ruleId: Long, customerName: String) -> Unit
) {
    val activeRules = remember(rules) {
        val active = rules.filter { it.isActive }
        active.ifEmpty { rules }
    }
    var bundleSearch by remember { mutableStateOf("") }
    var selectedCat by remember(initialCategory) { mutableStateOf(initialCategory) }
    var selectedRuleId by remember(activeRules, preselectedRuleId, initialCategory) {
        val preferredPool = if (initialCategory == "All") {
            activeRules
        } else {
            activeRules.filter { it.category.equals(initialCategory, ignoreCase = true) }.ifEmpty { activeRules }
        }
        mutableLongStateOf(
            preselectedRuleId?.takeIf { id -> activeRules.any { it.id == id } }
                ?: preferredPool.firstOrNull()?.id
                ?: 0L
        )
    }
    var phoneInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }

    val normalizedPhone = MpesaMessageParser.normalizeKenyanPhone(phoneInput)
    val selectedRule = activeRules.firstOrNull { it.id == selectedRuleId }
    val bingwaColors = LocalBingwaColors.current

    val filteredBundles = remember(activeRules, bundleSearch, selectedCat) {
        activeRules.filter { rule ->
            val catMatch = selectedCat == "All" || rule.category.equals(selectedCat, ignoreCase = true)
            val queryMatch = bundleSearch.isBlank() ||
                rule.bundleName.contains(bundleSearch, ignoreCase = true) ||
                rule.priceKes.toString().contains(bundleSearch)
            catMatch && queryMatch
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 520.dp)
                .heightIn(max = 720.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, bingwaColors.cardBorder),
            tonalElevation = 0.dp,
            shadowElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when {
                                selectedCat.equals("Patamore", ignoreCase = true) -> Icons.Rounded.VerifiedUser
                                selectedCat.equals("SMS", ignoreCase = true) -> Icons.Rounded.Sms
                                else -> Icons.Rounded.PhoneAndroid
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                selectedCat.equals("Patamore", ignoreCase = true) -> "Buy Patamore (Okoa-OK)"
                                selectedCat.equals("SMS", ignoreCase = true) -> "Buy SMS for Number"
                                else -> "Buy Bundle for Number"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when {
                                selectedCat.equals("SMS", ignoreCase = true) ->
                                    "Safaricom *188# Gift SMS (deducted from airtime)"
                                else -> "Direct *180*5# purchase to any Safaricom line"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                HorizontalDivider(color = bingwaColors.cardBorder)

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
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
                            { Text("Ready: $normalizedPhone", color = bingwaColors.success) }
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
                        placeholder = { Text("Walk-in / Cash Sale") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Select Bundle",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "${filteredBundles.size} available",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (activeRules.size > 4) {
                        OutlinedTextField(
                            value = bundleSearch,
                            onValueChange = { bundleSearch = it },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = if (bundleSearch.isNotEmpty()) {
                                {
                                    IconButton(onClick = { bundleSearch = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                                    }
                                }
                            } else null,
                            placeholder = { Text("Filter by Ksh or bundle...") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("All", "Patamore", "Data", "Minutes", "SMS", "Combo").forEach { cat ->
                            FilterChip(
                                selected = selectedCat == cat,
                                onClick = {
                                    selectedCat = cat
                                    val pool = if (cat == "All") {
                                        activeRules
                                    } else {
                                        activeRules.filter { it.category.equals(cat, ignoreCase = true) }
                                    }
                                    if (pool.isNotEmpty() && pool.none { it.id == selectedRuleId }) {
                                        selectedRuleId = pool.first().id
                                    }
                                },
                                leadingIcon = when (cat) {
                                    "Patamore" -> {
                                        { Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(15.dp)) }
                                    }
                                    "SMS" -> {
                                        { Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(15.dp)) }
                                    }
                                    else -> null
                                },
                                label = { Text(if (cat == "Patamore") "Patamore (Okoa-OK)" else cat) }
                            )
                        }
                    }

                    if (selectedCat.equals("Patamore", ignoreCase = true) ||
                        selectedRule?.category.equals("Patamore", ignoreCase = true)
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Patamore delivers data to numbers even with an active Okoa Jahazi debt.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    } else if (selectedCat.equals("SMS", ignoreCase = true) ||
                        selectedRule?.category.equals("SMS", ignoreCase = true)
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sms,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Dials *188# → 8 (Gift) → Daily/Weekly/Monthly → Phone → 2 (Airtime).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    if (filteredBundles.isEmpty()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = bingwaColors.subtleSurface,
                            border = BorderStroke(1.dp, bingwaColors.cardBorder)
                        ) {
                            Text(
                                text = if (activeRules.isEmpty()) {
                                    "Add at least one bundle rule in the Bundles tab first."
                                } else {
                                    "No bundles match your filter."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            filteredBundles.forEach { rule ->
                                val isSelected = rule.id == selectedRuleId
                                val isPatamore = rule.category.equals("Patamore", ignoreCase = true)
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { selectedRuleId = rule.id },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                    } else {
                                        bingwaColors.subtleSurface
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            bingwaColors.cardBorder
                                        }
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isSelected) {
                                                Icons.Rounded.CheckCircle
                                            } else {
                                                Icons.Rounded.RadioButtonUnchecked
                                            },
                                            contentDescription = null,
                                            tint = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Icon(
                                            imageVector = bundleCategoryIcon(rule.category),
                                            contentDescription = null,
                                            tint = if (isPatamore) {
                                                MaterialTheme.colorScheme.secondary
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = rule.bundleName,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "${rule.category} • ${if (rule.executionMode == UssdExecutionMode.DIRECT_SHORTCODE) "Direct USSD" else rule.ussdBaseCode}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (isPatamore) {
                                                    Surface(
                                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                                        shape = RoundedCornerShape(4.dp)
                                                    ) {
                                                        Text(
                                                            text = "OKOA-OK",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = MaterialTheme.colorScheme.secondary,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Surface(
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            border = if (isSelected) null else BorderStroke(1.dp, bingwaColors.cardBorder)
                                        ) {
                                            Text(
                                                text = "Ksh ${rule.priceKes}",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.primary
                                                },
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (selectedRule != null) {
                        val previewPhone = normalizedPhone ?: "{PHONE}"
                        UssdFlowStepStrip(
                            baseCode = selectedRule.ussdBaseCode,
                            stepSequence = selectedRule.ussdStepSequence.replace("{PHONE}", previewPhone),
                            executionMode = selectedRule.executionMode
                        )
                    }
                }

                HorizontalDivider(color = bingwaColors.cardBorder)

                // Footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            if (normalizedPhone != null && selectedRule != null) {
                                onConfirmPurchase(normalizedPhone, selectedRule.id, noteInput)
                            }
                        },
                        enabled = normalizedPhone != null && selectedRule != null,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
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

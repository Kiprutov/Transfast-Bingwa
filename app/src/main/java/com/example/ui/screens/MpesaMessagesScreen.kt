package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.OrderStatus
import com.example.data.PurchaseOrderEntity
import com.example.engine.InboxSmsRecord
import com.example.engine.MpesaMessageKind
import com.example.engine.MpesaMessageMeta
import com.example.engine.MpesaMessageParser
import com.example.ui.components.CrispCard
import com.example.ui.components.OrderStatusBadge
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalBingwaColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class AnnotatedMpesaSms(
    val sms: InboxSmsRecord,
    val meta: MpesaMessageMeta,
    val linkedOrder: PurchaseOrderEntity?
)

@Composable
fun MpesaMessagesScreen(
    messages: List<InboxSmsRecord>,
    orders: List<PurchaseOrderEntity>,
    smsPermissionGranted: Boolean,
    isLoading: Boolean,
    onRefreshMessages: () -> Unit,
    onPermissionsChanged: () -> Unit,
    onFulfillSms: (rawMessage: String, overridePhone: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("All") }
    var selectedSmsItem by remember { mutableStateOf<AnnotatedMpesaSms?>(null) }
    var showMaskedSolutionsDialog by remember { mutableStateOf(false) }

    val bingwaColors = LocalBingwaColors.current
    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onPermissionsChanged()
        onRefreshMessages()
    }

    val ordersByCode = remember(orders) {
        orders.associateBy { it.mpesaCode }
    }

    val knownContacts = remember(orders) {
        orders.filter { it.customerPhone.isNotBlank() }
            .map { it.customerPhone to it.customerName }
    }

    val annotatedMessages = remember(messages, ordersByCode) {
        messages.map { sms ->
            val meta = MpesaMessageParser.parseMessageMeta(sms.body)
            val linkedOrder = if (meta.mpesaCode.isNotBlank()) ordersByCode[meta.mpesaCode] else null
            AnnotatedMpesaSms(sms = sms, meta = meta, linkedOrder = linkedOrder)
        }
    }

    val filteredMessages = remember(annotatedMessages, searchQuery, filterMode) {
        annotatedMessages.filter { item ->
            val matchesFilter = when (filterMode) {
                "Received" -> item.meta.kind == MpesaMessageKind.RECEIVED
                "Masked" -> item.meta.isMasked
                "Sent / Other" -> item.meta.kind != MpesaMessageKind.RECEIVED
                else -> true
            }
            val matchesQuery = searchQuery.isBlank() ||
                item.sms.body.contains(searchQuery, ignoreCase = true) ||
                item.sms.sender.contains(searchQuery, ignoreCase = true) ||
                item.meta.mpesaCode.contains(searchQuery, ignoreCase = true) ||
                item.meta.customerName.contains(searchQuery, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header + Actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "M-Pesa Inbox",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "${messages.size}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = "Tap any SMS to read full message or fulfill",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = { showMaskedSolutionsDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("masked_solutions_button")
                ) {
                    Icon(Icons.Rounded.HelpOutline, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Masked?", style = MaterialTheme.typography.labelMedium)
                }

                IconButton(
                    onClick = onRefreshMessages,
                    enabled = !isLoading,
                    modifier = Modifier.testTag("refresh_mpesa_sms_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh M-Pesa messages")
                    }
                }
            }
        }

        // Search & Filter Row
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                } else null,
                placeholder = { Text("Search code, customer, Ksh, or SMS text...") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("All", "Received", "Masked", "Sent / Other").forEach { option ->
                    FilterChip(
                        selected = filterMode == option,
                        onClick = { filterMode = option },
                        label = { Text(option) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(color = bingwaColors.cardBorder)

        if (!smsPermissionGranted) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                CrispCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sms,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "SMS Permission Needed",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Allow Read SMS so Bingwa Sokoni can display your M-Pesa inbox messages and detect incoming bundle payments.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                smsPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.RECEIVE_SMS,
                                        Manifest.permission.READ_SMS
                                    )
                                )
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Grant SMS Access")
                        }
                    }
                }
            }
        } else if (isLoading && messages.isEmpty()) {
            val shimmerTransition = rememberInfiniteTransition(label = "sms_skeleton")
            val shimmerAlpha by shimmerTransition.animateFloat(
                initialValue = 0.35f,
                targetValue = 0.8f,
                animationSpec = infiniteRepeatable(
                    animation = tween(700),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "sms_skeleton_alpha"
            )
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(6) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(bingwaColors.subtleSurface.copy(alpha = shimmerAlpha))
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(140.dp)
                                        .height(14.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(bingwaColors.subtleSurface.copy(alpha = shimmerAlpha))
                                )
                                Box(
                                    modifier = Modifier
                                        .width(48.dp)
                                        .height(12.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(bingwaColors.subtleSurface.copy(alpha = shimmerAlpha))
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(bingwaColors.subtleSurface.copy(alpha = shimmerAlpha))
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.7f)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(bingwaColors.subtleSurface.copy(alpha = shimmerAlpha))
                            )
                        }
                    }
                    HorizontalDivider(
                        color = bingwaColors.cardBorder,
                        modifier = Modifier.padding(start = 68.dp)
                    )
                }
            }
        } else if (filteredMessages.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                CrispCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sms,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = if (messages.isEmpty()) "No M-Pesa Messages Found" else "No Matching Messages",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (messages.isEmpty()) {
                                "M-Pesa confirmation SMS messages in your inbox will appear here."
                            } else {
                                "Try clearing your search or switching the filter chip."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    items = filteredMessages,
                    key = { "${it.sms.id}_${it.sms.timestampMillis}" }
                ) { item ->
                    SmsInboxListRow(
                        item = item,
                        onClick = { selectedSmsItem = item }
                    )
                    HorizontalDivider(
                        color = bingwaColors.cardBorder,
                        modifier = Modifier.padding(start = 68.dp)
                    )
                }
                item { Spacer(modifier = Modifier.height(20.dp)) }
            }
        }
    }

    selectedSmsItem?.let { current ->
        val freshOrder = if (current.meta.mpesaCode.isNotBlank()) {
            ordersByCode[current.meta.mpesaCode]
        } else {
            current.linkedOrder
        }
        MpesaMessageDetailDialog(
            item = current.copy(linkedOrder = freshOrder),
            knownContacts = knownContacts,
            onDismiss = { selectedSmsItem = null },
            onFulfill = { overridePhone ->
                onFulfillSms(current.sms.body, overridePhone)
                selectedSmsItem = null
            }
        )
    }

    if (showMaskedSolutionsDialog) {
        MaskedNumberSolutionsDialog(
            onDismiss = { showMaskedSolutionsDialog = false }
        )
    }
}

@Composable
private fun SmsInboxListRow(
    item: AnnotatedMpesaSms,
    onClick: () -> Unit
) {
    val bingwaColors = LocalBingwaColors.current
    val meta = item.meta
    val isReceived = meta.kind == MpesaMessageKind.RECEIVED

    val titleText = remember(item.sms.sender, meta.customerName, isReceived) {
        val sender = item.sms.sender.ifBlank { "MPESA" }
        if (isReceived && meta.customerName.isNotBlank() && meta.customerName != "Customer") {
            "${meta.customerName} • $sender"
        } else {
            sender
        }
    }

    val avatarText = remember(meta.customerName, item.sms.sender) {
        val words = meta.customerName.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
        when {
            words.size >= 2 && meta.customerName != "Customer" ->
                "${words[0].first()}${words[1].first()}".uppercase()
            words.isNotEmpty() && meta.customerName != "Customer" ->
                words[0].take(2).uppercase()
            else -> item.sms.sender.take(2).ifBlank { "MP" }.uppercase()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("mpesa_sms_row_${item.sms.id}"),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // SMS-style Circular Avatar
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(
                    if (isReceived) MaterialTheme.colorScheme.primaryContainer
                    else bingwaColors.subtleSurface
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = avatarText,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = if (isReceived) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            // Top Row: Sender + Timestamp
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (meta.kind != MpesaMessageKind.OTHER) {
                        Icon(
                            imageVector = if (isReceived) {
                                Icons.AutoMirrored.Rounded.CallReceived
                            } else {
                                Icons.AutoMirrored.Rounded.CallMade
                            },
                            contentDescription = null,
                            tint = if (isReceived) bingwaColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatSmsInboxTime(item.sms.timestampMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 2-line SMS Preview
            Text(
                text = item.sms.body.trim().replace(Regex("""\s+"""), " "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Compact Metadata Chips
            if (meta.mpesaCode.isNotBlank() || meta.amountKes != null || item.linkedOrder != null || meta.isMasked) {
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (meta.amountKes != null) {
                        Surface(
                            color = if (isReceived) bingwaColors.successContainer else bingwaColors.subtleSurface,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (isReceived) "+Ksh ${meta.amountKes}" else "Ksh ${meta.amountKes}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (isReceived) bingwaColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (meta.mpesaCode.isNotBlank()) {
                        Surface(
                            color = bingwaColors.subtleSurface,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, bingwaColors.cardBorder)
                        ) {
                            Text(
                                text = meta.mpesaCode,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (item.linkedOrder != null) {
                        OrderStatusBadge(status = item.linkedOrder.status)
                    } else if (meta.isMasked) {
                        Surface(
                            color = bingwaColors.warningContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = bingwaColors.warning,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = "MASKED",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = bingwaColors.warning
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MpesaMessageDetailDialog(
    item: AnnotatedMpesaSms,
    knownContacts: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onFulfill: (overridePhone: String?) -> Unit
) {
    val bingwaColors = LocalBingwaColors.current
    val meta = item.meta
    val order = item.linkedOrder
    val isReceived = meta.kind == MpesaMessageKind.RECEIVED

    val candidates = remember(meta.maskedPhonePattern, meta.customerName, knownContacts) {
        if (meta.isMasked && meta.maskedPhonePattern.isNotBlank()) {
            MpesaMessageParser.findMaskedPhoneCandidates(
                maskedPattern = meta.maskedPhonePattern,
                customerName = meta.customerName,
                knownContacts = knownContacts
            )
        } else {
            emptyList()
        }
    }

    var phoneInput by remember(item.sms.id, order?.customerPhone, candidates) {
        mutableStateOf(
            order?.customerPhone?.takeIf { it.isNotBlank() }
                ?: meta.customerPhone.takeIf { it.isNotBlank() }
                ?: candidates.firstOrNull().orEmpty()
        )
    }

    val normalizedPhone = MpesaMessageParser.normalizeKenyanPhone(phoneInput)
    val canFulfill = isReceived && order?.status != OrderStatus.FULFILLED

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
                        .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sms,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.sms.sender.ifBlank { "MPESA" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = formatTimestamp(item.sms.timestampMillis),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                HorizontalDivider(color = bingwaColors.cardBorder)

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Full SMS Bubble
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = bingwaColors.subtleSurface,
                        border = BorderStroke(1.dp, bingwaColors.cardBorder)
                    ) {
                        SelectionContainer {
                            Text(
                                text = item.sms.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }

                    // Parsed Details Card
                    if (meta.mpesaCode.isNotBlank() || meta.amountKes != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, bingwaColors.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = meta.mpesaCode.ifBlank { "M-PESA" },
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    if (order != null) {
                                        OrderStatusBadge(status = order.status)
                                    }
                                }

                                if (meta.amountKes != null) {
                                    Text(
                                        text = "Amount: Ksh ${meta.amountKes}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (meta.customerName.isNotBlank()) {
                                    Text(
                                        text = "Customer: ${meta.customerName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                val phoneDisplay = when {
                                    order != null && order.customerPhone.isNotBlank() -> order.customerPhone
                                    meta.customerPhone.isNotBlank() -> meta.customerPhone
                                    meta.isMasked -> "Masked (${meta.maskedPhonePattern})"
                                    else -> "Not specified"
                                }
                                Text(
                                    text = "Phone: $phoneDisplay",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = if (meta.isMasked && (order?.customerPhone.isNullOrBlank())) {
                                            bingwaColors.warning
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                )
                            }
                        }
                    }

                    if (canFulfill && (meta.isMasked || order?.status == OrderStatus.NEEDS_PHONE)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (candidates.isNotEmpty()) {
                                Text(
                                    text = "Matched from previous orders:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    candidates.forEach { candidate ->
                                        FilterChip(
                                            selected = phoneInput == candidate,
                                            onClick = { phoneInput = candidate },
                                            label = {
                                                Text(
                                                    text = candidate,
                                                    fontFamily = JetBrainsMonoFamily
                                                )
                                            }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = phoneInput,
                                onValueChange = { phoneInput = it },
                                label = { Text("Recipient Safaricom Number") },
                                placeholder = { Text("0712345678") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                isError = phoneInput.isNotBlank() && normalizedPhone == null,
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                HorizontalDivider(color = bingwaColors.cardBorder)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) {
                        Text(if (canFulfill) "Close" else "Done")
                    }
                    if (canFulfill) {
                        Button(
                            onClick = { onFulfill(normalizedPhone) },
                            enabled = normalizedPhone != null,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(44.dp)
                        ) {
                            Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (order == null) "Queue Bundle" else "Retry Order")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MaskedNumberSolutionsDialog(
    onDismiss: () -> Unit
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
                .heightIn(max = 700.dp),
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
                        .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(bingwaColors.warningContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = bingwaColors.warning,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Handling Masked Numbers",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "How to resolve 254712***678 Till & PayBill SMS",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                HorizontalDivider(color = bingwaColors.cardBorder)

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Safaricom masks middle digits (e.g. 254712***678) on Buy Goods Till & PayBill SMS for privacy, so those 3 digits cannot be decoded from a first-time SMS alone. Here are the 3 reliable ways agents handle it:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    SolutionStepCard(
                        number = "1",
                        title = "Repeat-Customer Auto-Match (Built-In)",
                        description = "Once you enter a customer's full number for a masked order (or receive an unmasked SMS from them), Bingwa Sokoni remembers their prefix + suffix + name. Future payments matching 0712***678 auto-resolve & queue automatically."
                    )

                    SolutionStepCard(
                        number = "2",
                        title = "PayBill Account Number Trick",
                        description = "On PayBill, tell customers to enter the recipient phone number as the Account Number (e.g. Account: 0712345678). M-Pesa prints Account Numbers unmasked, and Bingwa Sokoni extracts it automatically."
                    )

                    SolutionStepCard(
                        number = "3",
                        title = "Send Money / Pochi La Biashara",
                        description = "Receiving payments via a standard Safaricom line (Send Money) or Pochi La Biashara delivers unmasked phone numbers in M-Pesa confirmation SMS."
                    )
                }

                HorizontalDivider(color = bingwaColors.cardBorder)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Got It")
                    }
                }
            }
        }
    }
}

@Composable
private fun SolutionStepCard(
    number: String,
    title: String,
    description: String
) {
    val bingwaColors = LocalBingwaColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = bingwaColors.subtleSurface,
        border = BorderStroke(1.dp, bingwaColors.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = number,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatSmsInboxTime(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return ""
    val nowCal = Calendar.getInstance()
    val msgCal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
    return when {
        nowCal.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR) &&
            nowCal.get(Calendar.DAY_OF_YEAR) == msgCal.get(Calendar.DAY_OF_YEAR) -> {
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestampMillis))
        }
        nowCal.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR) -> {
            SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestampMillis))
        }
        else -> {
            SimpleDateFormat("d/M/yy", Locale.getDefault()).format(Date(timestampMillis))
        }
    }
}

package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.BundleRuleEntity
import com.example.data.UssdExecutionMode
import com.example.ui.components.BuyForNumberDialog
import com.example.ui.components.CrispCard
import com.example.ui.components.SegmentedPillTabs
import com.example.ui.components.UssdFlowStepStrip
import com.example.ui.components.bundleCategoryIcon
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalBingwaColors

@Composable
fun BundlesScreen(
    rules: List<BundleRuleEntity>,
    onSaveRule: (BundleRuleEntity) -> Unit,
    onToggleRule: (BundleRuleEntity, Boolean) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onSetRulesActive: (List<BundleRuleEntity>, Boolean) -> Unit,
    onDeleteRules: (Set<Long>) -> Unit,
    onResetDefaults: () -> Unit,
    onBuyBundle: (phone: String, ruleId: Long, customerName: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var activeOnly by remember { mutableStateOf(false) }

    var detailRuleId by remember { mutableStateOf<Long?>(null) }
    var editingRule by remember { mutableStateOf<BundleRuleEntity?>(null) }
    var buyingRule by remember { mutableStateOf<BundleRuleEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var pendingDeleteRule by remember { mutableStateOf<BundleRuleEntity?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }

    val detailRule = remember(rules, detailRuleId) {
        detailRuleId?.let { id -> rules.firstOrNull { it.id == id } }
    }

    val bingwaColors = LocalBingwaColors.current
    val categories = listOf("All", "Patamore", "Data", "Minutes", "SMS", "Combo")

    val filteredRules = remember(rules, searchQuery, selectedCategory, activeOnly) {
        rules.filter { rule ->
            val matchesCat = selectedCategory == "All" || rule.category.equals(selectedCategory, ignoreCase = true)
            val matchesActive = !activeOnly || rule.isActive
            val matchesQuery = searchQuery.isBlank() ||
                rule.bundleName.contains(searchQuery, ignoreCase = true) ||
                rule.priceKes.toString().contains(searchQuery) ||
                rule.ussdStepSequence.contains(searchQuery, ignoreCase = true)
            matchesCat && matchesActive && matchesQuery
        }
    }

    val activeCount = remember(rules) { rules.count { it.isActive } }
    val selectedRulesList = remember(rules, selectedIds) { rules.filter { it.id in selectedIds } }

    fun toggleSelection(id: Long) {
        selectedIds = if (id in selectedIds) {
            selectedIds - id
        } else {
            selectedIds + id
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (!selectionMode) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("add_bundle_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Create bundle rule")
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Catalog Header + Quick Actions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "*180*5# Catalog",
                                style = MaterialTheme.typography.headlineMedium
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "$activeCount/${rules.size} active",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = "Tap a bundle for details & actions • long-press to select",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Toolbar Row: Create, Select Mode, Reset Defaults
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = { showCreateDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("create_bundle_header_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New Bundle", style = MaterialTheme.typography.labelMedium)
                    }

                    OutlinedButton(
                        onClick = {
                            selectionMode = !selectionMode
                            if (!selectionMode) selectedIds = emptySet()
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("toggle_select_bundles_button")
                    ) {
                        Icon(
                            imageVector = if (selectionMode) Icons.Rounded.Close else Icons.Rounded.Checklist,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (selectionMode) "Done" else "Select",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    TextButton(
                        onClick = { showResetConfirm = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Defaults", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Contextual Multi-Select Bar
            item {
                AnimatedVisibility(visible = selectionMode) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${selectedIds.size} bundle(s) selected",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(
                                        onClick = {
                                            selectedIds = if (selectedIds.size == filteredRules.size && filteredRules.isNotEmpty()) {
                                                emptySet()
                                            } else {
                                                filteredRules.map { it.id }.toSet()
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.height(32.dp)
                                    ) {
                                        Text(
                                            if (selectedIds.size == filteredRules.size && filteredRules.isNotEmpty()) {
                                                "Clear"
                                            } else {
                                                "Select All"
                                            }
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        onSetRulesActive(selectedRulesList, true)
                                        selectionMode = false
                                        selectedIds = emptySet()
                                    },
                                    enabled = selectedIds.isNotEmpty(),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Enable", style = MaterialTheme.typography.labelMedium)
                                }

                                OutlinedButton(
                                    onClick = {
                                        onSetRulesActive(selectedRulesList, false)
                                        selectionMode = false
                                        selectedIds = emptySet()
                                    },
                                    enabled = selectedIds.isNotEmpty(),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(Icons.Rounded.PauseCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Pause", style = MaterialTheme.typography.labelMedium)
                                }

                                if (selectedRulesList.size == 1) {
                                    OutlinedButton(
                                        onClick = {
                                            editingRule = selectedRulesList.first()
                                            selectionMode = false
                                            selectedIds = emptySet()
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                        modifier = Modifier.height(36.dp)
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit", style = MaterialTheme.typography.labelMedium)
                                    }
                                }

                                OutlinedButton(
                                    onClick = { showBulkDeleteConfirm = true },
                                    enabled = selectedIds.isNotEmpty(),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Delete", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            // Search Input
            item {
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
                    placeholder = { Text("Search Ksh price, bundle name, or USSD steps...") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Category Filter Chips + Active Toggle
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        val count = if (cat == "All") {
                            rules.size
                        } else {
                            rules.count { it.category.equals(cat, ignoreCase = true) }
                        }
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text("$cat ($count)") }
                        )
                    }
                    FilterChip(
                        selected = activeOnly,
                        onClick = { activeOnly = !activeOnly },
                        label = { Text("Active Only") }
                    )
                }
            }

            if (filteredRules.isEmpty()) {
                item {
                    CrispCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (rules.isEmpty()) "No Bundle Rules Configured" else "No Matching Bundles",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (rules.isEmpty()) {
                                    "Create your first Safaricom *180*5# bundle rule or restore the default catalog."
                                } else {
                                    "Try clearing your search or category filter."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            FilledTonalButton(onClick = { showCreateDialog = true }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Create Bundle")
                            }
                        }
                    }
                }
            } else {
                items(filteredRules, key = { it.id }) { rule ->
                    CompactBundleRowCard(
                        rule = rule,
                        selectionMode = selectionMode,
                        isSelected = rule.id in selectedIds,
                        onCardClick = {
                            if (selectionMode) {
                                toggleSelection(rule.id)
                            } else {
                                detailRuleId = rule.id
                            }
                        },
                        onCardLongClick = {
                            if (!selectionMode) {
                                selectionMode = true
                                selectedIds = setOf(rule.id)
                            } else {
                                toggleSelection(rule.id)
                            }
                        }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(76.dp)) }
        }
    }

    detailRule?.let { selected ->
        BundleDetailsDialog(
            rule = selected,
            onDismiss = { detailRuleId = null },
            onToggleActive = { active -> onToggleRule(selected, active) },
            onEdit = {
                detailRuleId = null
                editingRule = selected
            },
            onBuy = {
                detailRuleId = null
                buyingRule = selected
            },
            onDelete = {
                detailRuleId = null
                pendingDeleteRule = selected
            }
        )
    }

    if (showCreateDialog || editingRule != null) {
        BundleRuleEditorDialog(
            initial = editingRule,
            onDismiss = {
                showCreateDialog = false
                editingRule = null
            },
            onSave = { rule ->
                onSaveRule(rule)
                showCreateDialog = false
                editingRule = null
            },
            onDelete = editingRule?.let { existing ->
                {
                    editingRule = null
                    pendingDeleteRule = existing
                }
            }
        )
    }

    buyingRule?.let { selected ->
        BuyForNumberDialog(
            rules = rules,
            preselectedRuleId = selected.id,
            onDismiss = { buyingRule = null },
            onConfirmPurchase = { phone, ruleId, name ->
                buyingRule = null
                onBuyBundle(phone, ruleId, name)
            }
        )
    }

    pendingDeleteRule?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteRule = null },
            shape = RoundedCornerShape(12.dp),
            title = { Text("Delete Bundle Rule?") },
            text = {
                Text("Remove Ksh ${target.priceKes} (${target.bundleName}) from your catalog?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteRule(target.id)
                        pendingDeleteRule = null
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteRule = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showBulkDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            shape = RoundedCornerShape(12.dp),
            title = { Text("Delete ${selectedIds.size} Bundle(s)?") },
            text = {
                Text("Selected rules will be permanently removed from your *180*5# catalog.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteRules(selectedIds)
                        showBulkDeleteConfirm = false
                        selectionMode = false
                        selectedIds = emptySet()
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            shape = RoundedCornerShape(12.dp),
            title = { Text("Restore Default Catalog?") },
            text = {
                Text("This replaces current bundle rules with the built-in Safaricom *180*5# defaults.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetDefaults()
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactBundleRowCard(
    rule: BundleRuleEntity,
    selectionMode: Boolean,
    isSelected: Boolean,
    onCardClick: () -> Unit,
    onCardLongClick: () -> Unit
) {
    val bingwaColors = LocalBingwaColors.current
    val borderStroke = when {
        isSelected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        else -> BorderStroke(1.dp, bingwaColors.cardBorder)
    }
    val containerBg = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        else -> MaterialTheme.colorScheme.surface
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onCardClick,
                onLongClick = onCardLongClick
            )
            .alpha(if (rule.isActive || isSelected) 1f else 0.68f)
            .testTag("bundle_row_${rule.id}"),
        shape = RoundedCornerShape(12.dp),
        color = containerBg,
        border = borderStroke,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (selectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onCardClick() }
                )
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = bundleCategoryIcon(rule.category),
                    contentDescription = rule.category,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rule.bundleName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "${rule.category} • ${if (rule.executionMode == UssdExecutionMode.DIRECT_SHORTCODE) "Direct" else rule.ussdBaseCode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (rule.category.equals("Patamore", ignoreCase = true)) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "OKOA-OK",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (!rule.isActive) {
                        Surface(
                            color = bingwaColors.warningContainer,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "PAUSED",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = bingwaColors.warning,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
            ) {
                Text(
                    text = "Ksh ${rule.priceKes}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            if (!selectionMode) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Open bundle details",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun BundleDetailsDialog(
    rule: BundleRuleEntity,
    onDismiss: () -> Unit,
    onToggleActive: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onBuy: () -> Unit,
    onDelete: () -> Unit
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
                .widthIn(max = 500.dp),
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
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = bundleCategoryIcon(rule.category),
                            contentDescription = rule.category,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = rule.bundleName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = rule.category,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (rule.category.equals("Patamore", ignoreCase = true)) {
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
                            Surface(
                                color = if (rule.isActive) bingwaColors.successContainer else bingwaColors.warningContainer,
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = if (rule.isActive) "ACTIVE" else "PAUSED",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (rule.isActive) bingwaColors.success else bingwaColors.warning,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                HorizontalDivider(color = bingwaColors.cardBorder)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = bingwaColors.subtleSurface,
                        border = BorderStroke(1.dp, bingwaColors.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "M-PESA MATCH AMOUNT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Ksh ${rule.priceKes}",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (rule.isActive) "Enabled" else "Paused",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Switch(
                                    checked = rule.isActive,
                                    onCheckedChange = onToggleActive
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (rule.executionMode == UssdExecutionMode.DIRECT_SHORTCODE) {
                                "Direct USSD Shortcode"
                            } else {
                                "Interactive USSD Path (${rule.ussdBaseCode})"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        UssdFlowStepStrip(
                            baseCode = rule.ussdBaseCode,
                            stepSequence = rule.ussdStepSequence,
                            executionMode = rule.executionMode
                        )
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
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_bundle_button_${rule.id}")
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete bundle rule",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    OutlinedButton(
                        onClick = onEdit,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("edit_bundle_button_${rule.id}")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit")
                    }
                    Button(
                        onClick = onBuy,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("buy_bundle_button_${rule.id}")
                    ) {
                        Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buy")
                    }
                }
            }
        }
    }
}

private data class BundleQuickTemplate(
    val label: String,
    val price: String,
    val name: String,
    val category: String,
    val mode: UssdExecutionMode,
    val baseCode: String,
    val steps: String
)

private val quickBundleTemplates = listOf(
    BundleQuickTemplate("Patamore 250MB (Okoa-OK)", "22", "Patamore 250MB • 24Hr (Okoa-OK)", "Patamore", UssdExecutionMode.INTERACTIVE_MENU, "*180*5#", "6,1,{PHONE},1"),
    BundleQuickTemplate("Patamore 1GB (Okoa-OK)", "52", "Patamore 1GB • 24Hr (Okoa-OK)", "Patamore", UssdExecutionMode.INTERACTIVE_MENU, "*180*5#", "6,2,{PHONE},1"),
    BundleQuickTemplate("Data (Hourly)", "19", "1GB • 1 Hour", "Data", UssdExecutionMode.INTERACTIVE_MENU, "*180*5#", "1,1,{PHONE},1"),
    BundleQuickTemplate("Data (Daily)", "99", "1GB • 24 Hours", "Data", UssdExecutionMode.INTERACTIVE_MENU, "*180*5#", "1,5,{PHONE},1"),
    BundleQuickTemplate("Minutes", "30", "45 Mins • 3 Hours", "Minutes", UssdExecutionMode.INTERACTIVE_MENU, "*180*5#", "4,1,{PHONE},1"),
    BundleQuickTemplate("SMS 200 (*188#)", "10", "200 SMS • Daily", "SMS", UssdExecutionMode.INTERACTIVE_MENU, "*188#", "8,1,2,{PHONE},2"),
    BundleQuickTemplate("SMS Unlim (*188#)", "20", "Unlimited SMS • Daily", "SMS", UssdExecutionMode.INTERACTIVE_MENU, "*188#", "8,1,3,{PHONE},2"),
    BundleQuickTemplate("Direct USSD", "50", "1.5GB • 3 Hours", "Data", UssdExecutionMode.DIRECT_SHORTCODE, "*180*5#", "*180*5*1*3*{PHONE}*1#")
)

@Composable
private fun BundleRuleEditorDialog(
    initial: BundleRuleEntity?,
    onDismiss: () -> Unit,
    onSave: (BundleRuleEntity) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var priceText by remember { mutableStateOf(initial?.priceKes?.toString() ?: "") }
    var bundleName by remember { mutableStateOf(initial?.bundleName ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "Data") }
    var mode by remember { mutableStateOf(initial?.executionMode ?: UssdExecutionMode.INTERACTIVE_MENU) }
    var baseCode by remember { mutableStateOf(initial?.ussdBaseCode ?: "*180*5#") }
    var steps by remember { mutableStateOf(initial?.ussdStepSequence ?: "1,1,{PHONE},1") }
    var isActive by remember { mutableStateOf(initial?.isActive ?: true) }

    val parsedPrice = priceText.toIntOrNull() ?: 0
    val isValid = parsedPrice > 0 && bundleName.isNotBlank() && steps.isNotBlank()
    val bingwaColors = LocalBingwaColors.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 540.dp)
                .heightIn(max = 760.dp),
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
                            imageVector = bundleCategoryIcon(category),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (initial == null) "Create Bundle Rule" else "Edit Bundle Rule",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Map an exact Ksh amount to *180*5# or *188# USSD steps",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                HorizontalDivider(color = bingwaColors.cardBorder)

                // Scrollable Editor Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Live Card Preview
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "LIVE PREVIEW",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        CrispCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = bingwaColors.subtleSurface
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = bundleCategoryIcon(category),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bundleName.ifBlank { "Bundle Name" },
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "$category • ${if (isActive) "Active" else "Paused"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "Ksh ${if (parsedPrice > 0) parsedPrice else 0}",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                                UssdFlowStepStrip(
                                    baseCode = baseCode,
                                    stepSequence = steps,
                                    executionMode = mode
                                )
                            }
                        }
                    }

                    // Starter Presets when creating new rule
                    if (initial == null) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Quick Templates",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                quickBundleTemplates.forEach { tpl ->
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            priceText = tpl.price
                                            bundleName = tpl.name
                                            category = tpl.category
                                            mode = tpl.mode
                                            baseCode = tpl.baseCode
                                            steps = tpl.steps
                                        },
                                        label = { Text(tpl.label) }
                                    )
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = priceText,
                            onValueChange = { priceText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Price (Ksh)") },
                            placeholder = { Text("50") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(0.38f)
                                .testTag("bundle_price_input")
                        )
                        OutlinedTextField(
                            value = bundleName,
                            onValueChange = { bundleName = it },
                            label = { Text("Bundle Label") },
                            placeholder = { Text("1.5GB • 3 Hours") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(0.62f)
                                .testTag("bundle_name_input")
                        )
                    }

                    // Category Selection
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Category",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Patamore", "Data", "Minutes", "SMS", "Combo").forEach { cat ->
                                FilterChip(
                                    selected = category == cat,
                                    onClick = {
                                        category = cat
                                        if (cat == "SMS" && baseCode.trim() == "*180*5#") {
                                            baseCode = "*188#"
                                            if (steps == "1,1,{PHONE},1" || steps == "4,1,2,{PHONE},1") {
                                                steps = "8,1,2,{PHONE},2"
                                            }
                                        } else if (cat != "SMS" && baseCode.trim() == "*188#") {
                                            baseCode = "*180*5#"
                                            if (steps == "8,1,2,{PHONE},2") {
                                                steps = "1,1,{PHONE},1"
                                            }
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = bundleCategoryIcon(cat),
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text(if (cat == "Patamore") "Patamore (Okoa-OK)" else cat) }
                                )
                            }
                        }
                    }

                    // Active Switch Card
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = bingwaColors.subtleSurface,
                        border = BorderStroke(1.dp, bingwaColors.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Active for Auto-Match", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Automatically fulfill incoming Ksh ${if (parsedPrice > 0) parsedPrice else "..."} payments",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = isActive, onCheckedChange = { isActive = it })
                        }
                    }

                    // Execution Mode Segmented Control
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "USSD Execution Mode",
                            style = MaterialTheme.typography.titleSmall
                        )
                        SegmentedPillTabs(
                            tabs = listOf("Interactive Menu", "Direct Shortcode"),
                            selectedIndex = if (mode == UssdExecutionMode.INTERACTIVE_MENU) 0 else 1,
                            onSelect = { idx ->
                                mode = if (idx == 0) {
                                    UssdExecutionMode.INTERACTIVE_MENU
                                } else {
                                    UssdExecutionMode.DIRECT_SHORTCODE
                                }
                            }
                        )
                    }

                    if (mode == UssdExecutionMode.INTERACTIVE_MENU) {
                        OutlinedTextField(
                            value = baseCode,
                            onValueChange = { baseCode = it },
                            label = { Text("USSD Base Dial Code (*180*5# or *188#)") },
                            placeholder = { Text(if (category == "SMS") "*188#" else "*180*5#") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = steps,
                        onValueChange = { steps = it },
                        label = {
                            Text(
                                if (mode == UssdExecutionMode.INTERACTIVE_MENU) {
                                    "Menu Steps (comma-separated)"
                                } else {
                                    "Direct USSD Template"
                                }
                            )
                        },
                        placeholder = {
                            Text(
                                if (mode == UssdExecutionMode.INTERACTIVE_MENU) "1,3,{PHONE},1"
                                else "*180*5*1*3*{PHONE}*1#"
                            )
                        },
                        supportingText = {
                            Text(
                                if (!steps.contains("{PHONE}")) {
                                    "Tip: Include {PHONE} where the customer's number is entered"
                                } else {
                                    "Ready: {PHONE} will be replaced with customer Safaricom number"
                                }
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bundle_steps_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (!steps.contains("{PHONE}")) {
                                    steps = if (steps.isBlank()) "{PHONE}" else "$steps,{PHONE}"
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text("+ {PHONE}", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                steps = if (steps.isBlank()) "1" else "$steps,1"
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text("+ Confirm (1)", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                HorizontalDivider(color = bingwaColors.cardBorder)

                // Footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete bundle rule",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            onSave(
                                BundleRuleEntity(
                                    id = initial?.id ?: 0L,
                                    priceKes = parsedPrice,
                                    bundleName = bundleName.trim(),
                                    category = category,
                                    ussdBaseCode = baseCode.trim().ifBlank {
                                        if (category.equals("SMS", ignoreCase = true)) "*188#" else "*180*5#"
                                    },
                                    ussdStepSequence = steps.trim(),
                                    executionMode = mode,
                                    isActive = isActive,
                                    sortOrder = initial?.sortOrder ?: 99
                                )
                            )
                        },
                        enabled = isValid,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(46.dp)
                            .testTag("save_bundle_rule_button")
                    ) {
                        Text(if (initial == null) "Create Bundle" else "Save Changes")
                    }
                }
            }
        }
    }
}

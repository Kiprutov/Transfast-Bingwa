package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BundleRuleEntity
import com.example.data.UssdExecutionMode
import com.example.ui.components.BuyForNumberBottomSheet
import com.example.ui.components.CrispCard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalBingwaColors

@Composable
fun BundlesScreen(
    rules: List<BundleRuleEntity>,
    onSaveRule: (BundleRuleEntity) -> Unit,
    onToggleRule: (BundleRuleEntity, Boolean) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onResetDefaults: () -> Unit,
    onBuyBundle: (phone: String, ruleId: Long, customerName: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var editingRule by remember { mutableStateOf<BundleRuleEntity?>(null) }
    var buyingRule by remember { mutableStateOf<BundleRuleEntity?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }

    val categories = listOf("All", "Data", "Minutes", "SMS")
    val filteredRules = remember(rules, searchQuery, selectedCategory) {
        rules.filter { rule ->
            val matchesCat = selectedCategory == "All" || rule.category.equals(selectedCategory, ignoreCase = true)
            val matchesQuery = searchQuery.isBlank() ||
                rule.bundleName.contains(searchQuery, ignoreCase = true) ||
                rule.priceKes.toString().contains(searchQuery)
            matchesCat && matchesQuery
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("add_bundle_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add bundle rule")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "*180*5# Catalog",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = "Match M-Pesa amounts to USSD steps or send directly",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = onResetDefaults) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Defaults")
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    placeholder = { Text("Search Ksh price or bundle name...") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            items(filteredRules, key = { it.id }) { rule ->
                BundleRuleCard(
                    rule = rule,
                    onBuy = { buyingRule = rule },
                    onToggle = { active -> onToggleRule(rule, active) },
                    onEdit = { editingRule = rule },
                    onDelete = { onDeleteRule(rule.id) }
                )
            }

            item { Spacer(modifier = Modifier.height(76.dp)) }
        }
    }

    if (showCreateSheet || editingRule != null) {
        BundleRuleEditorSheet(
            initial = editingRule,
            onDismiss = {
                showCreateSheet = false
                editingRule = null
            },
            onSave = { rule ->
                onSaveRule(rule)
                showCreateSheet = false
                editingRule = null
            }
        )
    }

    buyingRule?.let { selected ->
        BuyForNumberBottomSheet(
            rules = rules,
            preselectedRuleId = selected.id,
            onDismiss = { buyingRule = null },
            onConfirmPurchase = { phone, ruleId, name ->
                buyingRule = null
                onBuyBundle(phone, ruleId, name)
            }
        )
    }
}

@Composable
private fun BundleRuleCard(
    rule: BundleRuleEntity,
    onBuy: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val bingwaColors = LocalBingwaColors.current

    CrispCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                    ) {
                        Text(
                            text = "Ksh ${rule.priceKes}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = rule.bundleName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${rule.category} • ${if (rule.executionMode == UssdExecutionMode.DIRECT_SHORTCODE) "Direct USSD" else "Interactive Menu"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = rule.isActive,
                    onCheckedChange = onToggle
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = bingwaColors.cardBorder)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = bingwaColors.subtleSurface,
                    border = BorderStroke(1.dp, bingwaColors.cardBorder),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val sequencePreview = if (rule.executionMode == UssdExecutionMode.DIRECT_SHORTCODE) {
                        rule.ussdStepSequence
                    } else {
                        "${rule.ussdBaseCode} → ${rule.ussdStepSequence.replace(",", " → ")}"
                    }
                    Text(
                        text = sequencePreview,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                FilledTonalButton(
                    onClick = onBuy,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Buy", style = MaterialTheme.typography.labelMedium)
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "More options")
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit rule") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete rule", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BundleRuleEditorSheet(
    initial: BundleRuleEntity?,
    onDismiss: () -> Unit,
    onSave: (BundleRuleEntity) -> Unit
) {
    var priceText by remember { mutableStateOf(initial?.priceKes?.toString() ?: "") }
    var bundleName by remember { mutableStateOf(initial?.bundleName ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "Data") }
    var mode by remember { mutableStateOf(initial?.executionMode ?: UssdExecutionMode.INTERACTIVE_MENU) }
    var baseCode by remember { mutableStateOf(initial?.ussdBaseCode ?: "*180*5#") }
    var steps by remember { mutableStateOf(initial?.ussdStepSequence ?: "1,1,{PHONE},1") }

    val parsedPrice = priceText.toIntOrNull() ?: 0
    val isValid = parsedPrice > 0 && bundleName.isNotBlank() && steps.isNotBlank()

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
                text = if (initial == null) "Add Bundle Rule" else "Edit Bundle Rule",
                style = MaterialTheme.typography.titleLarge
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Price (Ksh)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(0.4f)
                )
                OutlinedTextField(
                    value = bundleName,
                    onValueChange = { bundleName = it },
                    label = { Text("Bundle Label") },
                    placeholder = { Text("1.5GB • 3 Hours") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(0.6f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Data", "Minutes", "SMS", "Combo").forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = mode == UssdExecutionMode.INTERACTIVE_MENU,
                    onClick = { mode = UssdExecutionMode.INTERACTIVE_MENU },
                    label = { Text("Interactive *180*5#") }
                )
                FilterChip(
                    selected = mode == UssdExecutionMode.DIRECT_SHORTCODE,
                    onClick = { mode = UssdExecutionMode.DIRECT_SHORTCODE },
                    label = { Text("Direct Shortcode") }
                )
            }

            if (mode == UssdExecutionMode.INTERACTIVE_MENU) {
                OutlinedTextField(
                    value = baseCode,
                    onValueChange = { baseCode = it },
                    label = { Text("USSD Dial Code") },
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
                            "Comma-separated USSD menu steps"
                        } else {
                            "Full Direct USSD Template"
                        }
                    )
                },
                placeholder = {
                    Text(
                        if (mode == UssdExecutionMode.INTERACTIVE_MENU) "1,3,{PHONE},1"
                        else "*180*5*1*3*{PHONE}*1#"
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Use {PHONE} where customer number is entered",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = {
                        if (!steps.contains("{PHONE}")) {
                            steps = if (steps.isBlank()) "{PHONE}" else "$steps,{PHONE}"
                        }
                    }
                ) {
                    Text("+ {PHONE}")
                }
            }

            Button(
                onClick = {
                    onSave(
                        BundleRuleEntity(
                            id = initial?.id ?: 0L,
                            priceKes = parsedPrice,
                            bundleName = bundleName.trim(),
                            category = category,
                            ussdBaseCode = baseCode.trim().ifBlank { "*180*5#" },
                            ussdStepSequence = steps.trim(),
                            executionMode = mode,
                            isActive = initial?.isActive ?: true,
                            sortOrder = initial?.sortOrder ?: 99
                        )
                    )
                },
                enabled = isValid,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Save Rule")
            }
        }
    }
}

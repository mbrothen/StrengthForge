package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.analytics.BarEquipment
import com.example.data.analytics.BarEquipmentCatalog
import com.example.data.analytics.EquipmentCategory
import com.example.data.analytics.PlateCalculationResult
import com.example.data.analytics.WeightUnit
import com.example.ui.billing.ProFeatureBadge
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricTeal
import com.example.ui.theme.LossRed
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceCardBorder
import com.example.ui.theme.TextSecondary
import kotlin.math.abs

@Composable
fun EquipmentDatabaseDialog(
    equipmentCatalog: List<BarEquipment>,
    weightUnit: WeightUnit,
    selectedEquipmentId: String? = null,
    isPro: Boolean = true,
    onSelectEquipment: ((BarEquipment) -> Unit)? = null,
    onSaveEquipment: (BarEquipment) -> Unit,
    onDeleteOrResetEquipment: (String) -> Unit,
    onOpenEquipmentPaywall: () -> Unit = {},
    onDismiss: () -> Unit
) {
    var editingItem by remember { mutableStateOf<BarEquipment?>(null) }
    var showAddEditor by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCard,
        modifier = Modifier.testTag("equipment_database_dialog"),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = AmberGold)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Equipment & Bars",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Customize bar & handle weights for accurate plate math",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        if (isPro) {
                            editingItem = null
                            showAddEditor = true
                        } else {
                            onOpenEquipmentPaywall()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("add_custom_equipment_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberGold)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Custom Bar / Handle", fontWeight = FontWeight.Bold)
                    if (!isPro) {
                        Spacer(modifier = Modifier.width(8.dp))
                        ProFeatureBadge()
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(equipmentCatalog, key = { it.id }) { item ->
                        val isSelected = selectedEquipmentId != null && item.id == selectedEquipmentId
                        val defaultFactory = BarEquipmentCatalog.DEFAULT_EQUIPMENT.firstOrNull { it.id == item.id }
                        val isModifiedDefault = defaultFactory != null && (
                            abs(defaultFactory.weightLbs - item.weightLbs) > 0.05 ||
                                abs(defaultFactory.weightKg - item.weightKg) > 0.05 ||
                                defaultFactory.name != item.name
                            )

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (onSelectEquipment != null) {
                                        Modifier.clickable { onSelectEquipment(item) }
                                    } else {
                                        Modifier
                                    }
                                )
                                .testTag("equipment_row_${item.id}"),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) Color(0xFF1E293B) else Color(0xFF0F172A)
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) ElectricTeal else SurfaceCardBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = item.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(ElectricTeal.copy(alpha = 0.16f))
                                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = item.category.shortLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ElectricTeal,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${item.formattedWeight(weightUnit)} · (${PlateCalculationResult.formatPlate(item.weightLbs)} lbs / ${PlateCalculationResult.formatPlate(item.weightKg)} kg)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AmberGold,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (item.notes.isNotBlank()) {
                                        Text(
                                            text = item.notes,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            editingItem = item
                                            showAddEditor = true
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("edit_equipment_${item.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Edit ${item.name}",
                                            tint = AmberGold,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    if (!item.isDefault) {
                                        IconButton(
                                            onClick = { onDeleteOrResetEquipment(item.id) },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("delete_equipment_${item.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete ${item.name}",
                                                tint = LossRed,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else if (isModifiedDefault) {
                                        IconButton(
                                            onClick = { onDeleteOrResetEquipment(item.id) },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("reset_equipment_${item.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Refresh,
                                                contentDescription = "Reset ${item.name} to default",
                                                tint = TextSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black)
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    )

    if (showAddEditor) {
        AddEditEquipmentDialog(
            initialItem = editingItem,
            weightUnit = weightUnit,
            onDismiss = { showAddEditor = false },
            onSave = { saved ->
                onSaveEquipment(saved)
                showAddEditor = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditEquipmentDialog(
    initialItem: BarEquipment?,
    weightUnit: WeightUnit,
    onDismiss: () -> Unit,
    onSave: (BarEquipment) -> Unit
) {
    var name by remember(initialItem) { mutableStateOf(initialItem?.name ?: "") }
    var shortLabel by remember(initialItem) { mutableStateOf(initialItem?.shortLabel ?: "") }
    var weightText by remember(initialItem, weightUnit) {
        val w = initialItem?.weightForUnit(weightUnit)
            ?: if (weightUnit == WeightUnit.KG) 10.0 else 25.0
        mutableStateOf(PlateCalculationResult.formatPlate(w))
    }
    var category by remember(initialItem) {
        mutableStateOf(initialItem?.category ?: EquipmentCategory.CURL_BAR)
    }
    var notes by remember(initialItem) { mutableStateOf(initialItem?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCard,
        modifier = Modifier.testTag("add_edit_equipment_dialog"),
        title = {
            Text(
                text = if (initialItem != null) "Edit Equipment" else "New Bar / Handle",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Equipment Name") },
                    placeholder = { Text("e.g. Heavy EZ Curl Bar, Spinlock DB") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("equipment_name_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = AmberGold,
                        unfocusedBorderColor = SurfaceCardBorder
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { raw -> weightText = raw.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Bar Weight (${weightUnit.shortLabel})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("equipment_weight_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ElectricTeal,
                            unfocusedBorderColor = SurfaceCardBorder
                        )
                    )
                    OutlinedTextField(
                        value = shortLabel,
                        onValueChange = { shortLabel = it },
                        label = { Text("Short Badge") },
                        placeholder = { Text("Optional") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = AmberGold,
                            unfocusedBorderColor = SurfaceCardBorder
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text("Equipment Type", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EquipmentCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.shortLabel, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricTeal,
                                selectedLabelColor = Color.Black,
                                containerColor = Color(0xFF1E293B),
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    placeholder = { Text("e.g. Home gym curl bar with collars") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = AmberGold,
                        unfocusedBorderColor = SurfaceCardBorder
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = name.trim()
                    val parsedWeight = weightText.toDoubleOrNull()?.coerceAtLeast(0.0)
                    if (trimmedName.isNotBlank() && parsedWeight != null) {
                        val created = BarEquipment.createFromDisplayWeight(
                            id = initialItem?.id.orEmpty(),
                            name = trimmedName,
                            shortLabel = shortLabel.trim().ifBlank { trimmedName },
                            displayWeight = parsedWeight,
                            unit = weightUnit,
                            category = category,
                            isDefault = initialItem?.isDefault ?: false,
                            notes = notes
                        )
                        onSave(created)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                modifier = Modifier.testTag("save_equipment_confirm_button")
            ) {
                Text("Save Equipment", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseEquipmentPicker(
    equipmentCatalog: List<BarEquipment>,
    selectedEquipmentId: String,
    customBarWeightLbs: Double?,
    weightUnit: WeightUnit,
    isPro: Boolean = true,
    onSelectEquipment: (BarEquipment) -> Unit,
    onCustomBarWeightLbsChange: (Double) -> Unit,
    onManageEquipmentClick: () -> Unit,
    onOpenEquipmentPaywall: () -> Unit = {}
) {
    var showCustomInput by remember {
        mutableStateOf(selectedEquipmentId.isBlank() && customBarWeightLbs != null)
    }
    androidx.compose.runtime.LaunchedEffect(selectedEquipmentId) {
        if (selectedEquipmentId.isNotBlank()) {
            showCustomInput = false
        }
    }
    var customText by remember(weightUnit) {
        mutableStateOf(
            if (selectedEquipmentId.isBlank() && customBarWeightLbs != null) {
                PlateCalculationResult.formatPlate(
                    com.example.data.analytics.WeightUnitHelper.fromLbs(customBarWeightLbs, weightUnit)
                )
            } else {
                ""
            }
        )
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Bar / Equipment Type",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricTeal,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Manage Bars",
                style = MaterialTheme.typography.labelSmall,
                color = AmberGold,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onManageEquipmentClick() }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("manage_equipment_link")
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            equipmentCatalog.forEach { eq ->
                val isSelected = !showCustomSelectedState(showCustomInput, selectedEquipmentId, eq.id)
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        showCustomInput = false
                        onSelectEquipment(eq)
                    },
                    label = {
                        Text(
                            text = eq.compactBadgeLabel(weightUnit),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    modifier = Modifier.testTag("exercise_eq_chip_${eq.id}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricTeal,
                        selectedLabelColor = Color.Black,
                        containerColor = Color(0xFF1E293B),
                        labelColor = TextSecondary
                    )
                )
            }

            FilterChip(
                selected = showCustomInput,
                onClick = {
                    if (isPro) {
                        showCustomInput = true
                    } else {
                        onOpenEquipmentPaywall()
                    }
                },
                label = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Custom",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (showCustomInput) FontWeight.Bold else FontWeight.Normal
                        )
                        if (!isPro) {
                            Spacer(modifier = Modifier.width(4.dp))
                            ProFeatureBadge()
                        }
                    }
                },
                modifier = Modifier.testTag("exercise_eq_chip_custom"),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = AmberGold,
                    selectedLabelColor = Color.Black,
                    containerColor = Color(0xFF1E293B),
                    labelColor = TextSecondary
                )
            )
        }

        if (showCustomInput) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = customText,
                onValueChange = { raw ->
                    val filtered = raw.filter { ch -> ch.isDigit() || ch == '.' }
                    customText = filtered
                    filtered.toDoubleOrNull()?.let { displayVal ->
                        onCustomBarWeightLbsChange(
                            com.example.data.analytics.WeightUnitHelper.toLbs(displayVal.coerceAtLeast(0.0), weightUnit)
                        )
                    }
                },
                label = { Text("Custom Bar Weight (${weightUnit.shortLabel})") },
                placeholder = { Text(if (weightUnit == WeightUnit.KG) "e.g. 12.5" else "e.g. 27.5") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("exercise_custom_bar_weight_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = AmberGold,
                    unfocusedBorderColor = SurfaceCardBorder
                )
            )
        }
    }
}

private fun showCustomSelectedState(
    showCustomInput: Boolean,
    selectedEquipmentId: String,
    candidateId: String
): Boolean {
    return showCustomInput || selectedEquipmentId != candidateId
}

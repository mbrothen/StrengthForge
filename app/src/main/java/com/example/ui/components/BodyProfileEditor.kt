package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.analytics.WeightUnit
import com.example.data.analytics.WeightUnitHelper
import com.example.data.model.BodyGender
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricTeal
import com.example.ui.theme.LossRed
import com.example.ui.theme.MetricOrange
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceCardBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

object BodyProfileFormatHelper {
    fun cmToFeetAndInches(heightCm: Double): Pair<Int, Int> {
        val totalInches = (heightCm / 2.54).roundToInt().coerceAtLeast(0)
        return (totalInches / 12) to (totalInches % 12)
    }

    fun feetAndInchesToCm(feet: Int, inches: Int): Double {
        val totalInches = (feet.coerceAtLeast(0) * 12) + inches.coerceIn(0, 11)
        return totalInches * 2.54
    }

    fun formatHeightSummary(heightCm: Double?, weightUnit: WeightUnit): String? {
        val cm = heightCm?.takeIf { it > 0.0 } ?: return null
        return if (weightUnit == WeightUnit.KG) {
            "${cm.roundToInt()} cm"
        } else {
            val (ft, inc) = cmToFeetAndInches(cm)
            "${ft}'${inc}\""
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BodyProfileFormFields(
    weightText: String,
    onWeightTextChange: (String) -> Unit,
    heightFeetText: String,
    onHeightFeetTextChange: (String) -> Unit,
    heightInchesText: String,
    onHeightInchesTextChange: (String) -> Unit,
    heightCmText: String,
    onHeightCmTextChange: (String) -> Unit,
    ageText: String,
    onAgeTextChange: (String) -> Unit,
    selectedGender: BodyGender?,
    onGenderSelected: (BodyGender) -> Unit,
    weightUnit: WeightUnit,
    validationError: String? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedBorderColor = AmberGold,
            unfocusedBorderColor = SurfaceCardBorder,
            focusedLabelColor = AmberGold,
            unfocusedLabelColor = TextSecondary
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = weightText,
                onValueChange = { raw ->
                    onWeightTextChange(raw.filter { it.isDigit() || it == '.' })
                },
                label = { Text("Weight (${weightUnit.shortLabel})") },
                placeholder = { Text(if (weightUnit == WeightUnit.KG) "78" else "175") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .weight(1f)
                    .testTag("body_profile_weight_input"),
                colors = fieldColors
            )

            OutlinedTextField(
                value = ageText,
                onValueChange = { raw ->
                    onAgeTextChange(raw.filter { it.isDigit() }.take(3))
                },
                label = { Text("Age (yrs)") },
                placeholder = { Text("30") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(0.8f)
                    .testTag("body_profile_age_input"),
                colors = fieldColors
            )
        }

        if (weightUnit == WeightUnit.KG) {
            OutlinedTextField(
                value = heightCmText,
                onValueChange = { raw ->
                    onHeightCmTextChange(raw.filter { it.isDigit() || it == '.' })
                },
                label = { Text("Height (cm)") },
                placeholder = { Text("175") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("body_profile_height_cm_input"),
                colors = fieldColors
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = heightFeetText,
                    onValueChange = { raw ->
                        onHeightFeetTextChange(raw.filter { it.isDigit() }.take(1))
                    },
                    label = { Text("Height (ft)") },
                    placeholder = { Text("5") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("body_profile_height_ft_input"),
                    colors = fieldColors
                )
                OutlinedTextField(
                    value = heightInchesText,
                    onValueChange = { raw ->
                        onHeightInchesTextChange(raw.filter { it.isDigit() }.take(2))
                    },
                    label = { Text("Inches (in)") },
                    placeholder = { Text("10") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("body_profile_height_in_input"),
                    colors = fieldColors
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Gender (used for BMR calorie formula)",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BodyGender.entries.forEach { gender ->
                    val selected = selectedGender == gender
                    FilterChip(
                        selected = selected,
                        onClick = { onGenderSelected(gender) },
                        label = {
                            Text(
                                text = when (gender) {
                                    BodyGender.OTHER -> "Other"
                                    else -> gender.label
                                },
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("body_profile_gender_${gender.id.lowercase()}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberGold,
                            selectedLabelColor = Color.Black,
                            containerColor = Color(0xFF1E293B),
                            labelColor = TextSecondary
                        )
                    )
                }
            }
        }

        if (!validationError.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF3B151E),
                border = BorderStroke(1.dp, LossRed.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = validationError,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFF9CA3),
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}

@Composable
fun BodyProfileCalorieDialog(
    initialWeightLbs: Double?,
    initialHeightCm: Double?,
    initialAgeYears: Int?,
    initialGender: BodyGender?,
    weightUnit: WeightUnit,
    onDismiss: () -> Unit,
    onSave: (bodyWeightLbs: Double, heightCm: Double, ageYears: Int, gender: BodyGender) -> Unit
) {
    val initialFeetInches = remember(initialHeightCm) {
        initialHeightCm?.takeIf { it > 0.0 }?.let { BodyProfileFormatHelper.cmToFeetAndInches(it) }
    }

    var weightText by remember(initialWeightLbs, weightUnit) {
        mutableStateOf(
            initialWeightLbs?.takeIf { it > 0.0 }?.let {
                WeightUnitHelper.formatWeightNumber(it, weightUnit)
            }.orEmpty()
        )
    }
    var heightFeetText by remember(initialFeetInches) {
        mutableStateOf(initialFeetInches?.first?.toString().orEmpty())
    }
    var heightInchesText by remember(initialFeetInches) {
        mutableStateOf(initialFeetInches?.second?.toString().orEmpty())
    }
    var heightCmText by remember(initialHeightCm) {
        mutableStateOf(
            initialHeightCm?.takeIf { it > 0.0 }?.roundToInt()?.toString().orEmpty()
        )
    }
    var ageText by remember(initialAgeYears) {
        mutableStateOf(initialAgeYears?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var selectedGender by remember(initialGender) {
        mutableStateOf(initialGender)
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCard,
        modifier = Modifier.testTag("body_profile_calorie_dialog"),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.LocalFireDepartment,
                    contentDescription = null,
                    tint = MetricOrange,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Calculate Workout Calories",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Enter your height, weight, age, and gender to calculate calories burned using your metabolic rate (saved to your Profile).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                BodyProfileFormFields(
                    weightText = weightText,
                    onWeightTextChange = {
                        weightText = it
                        validationError = null
                    },
                    heightFeetText = heightFeetText,
                    onHeightFeetTextChange = {
                        heightFeetText = it
                        validationError = null
                    },
                    heightInchesText = heightInchesText,
                    onHeightInchesTextChange = {
                        heightInchesText = it
                        validationError = null
                    },
                    heightCmText = heightCmText,
                    onHeightCmTextChange = {
                        heightCmText = it
                        validationError = null
                    },
                    ageText = ageText,
                    onAgeTextChange = {
                        ageText = it
                        validationError = null
                    },
                    selectedGender = selectedGender,
                    onGenderSelected = {
                        selectedGender = it
                        validationError = null
                    },
                    weightUnit = weightUnit,
                    validationError = validationError
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedWeightDisplay = weightText.toDoubleOrNull()
                    val weightLbs = parsedWeightDisplay?.let { WeightUnitHelper.toLbs(it, weightUnit) }
                    val heightCm = if (weightUnit == WeightUnit.KG) {
                        heightCmText.toDoubleOrNull()
                    } else {
                        val ft = heightFeetText.toIntOrNull()
                        val inc = heightInchesText.toIntOrNull() ?: 0
                        if (ft != null && ft in 3..8 && inc in 0..11) {
                            BodyProfileFormatHelper.feetAndInchesToCm(ft, inc)
                        } else {
                            null
                        }
                    }
                    val age = ageText.toIntOrNull()
                    val gender = selectedGender

                    when {
                        weightLbs == null || weightLbs < 70.0 || weightLbs > 500.0 -> {
                            validationError = if (weightUnit == WeightUnit.KG) {
                                "Please enter a valid weight (32–227 kg)."
                            } else {
                                "Please enter a valid weight (70–500 lbs)."
                            }
                        }
                        heightCm == null || heightCm < 120.0 || heightCm > 230.0 -> {
                            validationError = if (weightUnit == WeightUnit.KG) {
                                "Please enter a valid height (120–230 cm)."
                            } else {
                                "Please enter a valid height (e.g. 5 ft 10 in)."
                            }
                        }
                        age == null || age < 13 || age > 100 -> {
                            validationError = "Please enter an age between 13 and 100."
                        }
                        gender == null -> {
                            validationError = "Please select a gender option."
                        }
                        else -> {
                            onSave(weightLbs, heightCm, age, gender)
                        }
                    }
                },
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("body_profile_dialog_save_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberGold,
                    contentColor = Color.Black
                )
            ) {
                Text("Save & Calculate", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

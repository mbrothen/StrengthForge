package com.example.data.analytics

import com.example.data.model.ExerciseRecord
import com.example.data.model.ExerciseTrackingType
import kotlin.math.abs
import kotlin.math.round

enum class EquipmentCategory(
    val id: String,
    val label: String,
    val shortLabel: String
) {
    BARBELL("BARBELL", "Barbell", "Barbell"),
    CURL_BAR("CURL_BAR", "Curl / EZ Bar", "Curl Bar"),
    DUMBBELL("DUMBBELL", "Dumbbell Handle", "Dumbbell"),
    SPECIALTY_BAR("SPECIALTY_BAR", "Specialty Bar", "Specialty"),
    MACHINE("MACHINE", "Machine / No Bar", "No Bar");

    companion object {
        fun fromString(value: String?): EquipmentCategory {
            return entries.firstOrNull { it.id.equals(value?.trim(), ignoreCase = true) } ?: BARBELL
        }
    }
}

data class BarEquipment(
    val id: String = "",
    val name: String = "",
    val shortLabel: String = "",
    val weightLbs: Double = 45.0,
    val weightKg: Double = 20.0,
    val category: EquipmentCategory = EquipmentCategory.BARBELL,
    val isDefault: Boolean = false,
    val notes: String = ""
) {
    fun weightForUnit(unit: WeightUnit): Double {
        return when (unit) {
            WeightUnit.LBS -> weightLbs.coerceAtLeast(0.0)
            WeightUnit.KG -> weightKg.coerceAtLeast(0.0)
        }
    }

    fun formattedWeight(unit: WeightUnit): String {
        val w = weightForUnit(unit)
        return if (w <= 0.0) "0 ${unit.shortLabel}" else "${PlateCalculationResult.formatPlate(w)} ${unit.shortLabel}"
    }

    fun compactBadgeLabel(unit: WeightUnit): String {
        val label = shortLabel.ifBlank { name }
        val w = weightForUnit(unit)
        return if (w <= 0.0) label else "$label (${PlateCalculationResult.formatPlate(w)} ${unit.shortLabel})"
    }

    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "name" to name,
        "shortLabel" to shortLabel,
        "weightLbs" to weightLbs,
        "weightKg" to weightKg,
        "category" to category.id,
        "isDefault" to isDefault,
        "notes" to notes
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): BarEquipment? {
            val name = (map["name"] as? String).orEmpty().trim()
            if (name.isBlank()) return null
            val id = (map["id"] as? String).orEmpty().trim()
                .ifBlank { "eq_${name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')}" }
            val shortLabel = (map["shortLabel"] as? String).orEmpty().trim().ifBlank { name }
            val weightLbs = ((map["weightLbs"] as? Number)?.toDouble() ?: 45.0).coerceAtLeast(0.0)
            val weightKg = ((map["weightKg"] as? Number)?.toDouble()
                ?: WeightUnitHelper.fromLbs(weightLbs, WeightUnit.KG)).coerceAtLeast(0.0)
            return BarEquipment(
                id = id,
                name = name,
                shortLabel = shortLabel,
                weightLbs = round(weightLbs * 100.0) / 100.0,
                weightKg = round(weightKg * 100.0) / 100.0,
                category = EquipmentCategory.fromString(map["category"] as? String),
                isDefault = (map["isDefault"] as? Boolean) ?: false,
                notes = (map["notes"] as? String).orEmpty().trim()
            )
        }

        fun createFromDisplayWeight(
            id: String,
            name: String,
            shortLabel: String = name,
            displayWeight: Double,
            unit: WeightUnit,
            category: EquipmentCategory,
            isDefault: Boolean = false,
            notes: String = ""
        ): BarEquipment {
            val safeWeight = displayWeight.coerceAtLeast(0.0)
            val lbs = if (unit == WeightUnit.LBS) {
                round(safeWeight * 100.0) / 100.0
            } else {
                WeightUnitHelper.toLbs(safeWeight, WeightUnit.KG)
            }
            val kg = if (unit == WeightUnit.KG) {
                round(safeWeight * 100.0) / 100.0
            } else {
                WeightUnitHelper.fromLbs(safeWeight, WeightUnit.KG)
            }
            return BarEquipment(
                id = id,
                name = name.trim(),
                shortLabel = shortLabel.trim().ifBlank { name.trim() },
                weightLbs = lbs,
                weightKg = kg,
                category = category,
                isDefault = isDefault,
                notes = notes.trim()
            )
        }
    }
}

object BarEquipmentCatalog {
    const val ID_STANDARD_BAR = "std_olympic_bar"
    const val ID_WOMENS_BAR = "womens_olympic_bar"
    const val ID_EZ_CURL_BAR = "ez_curl_bar"
    const val ID_DUMBBELL_HANDLE = "dumbbell_handle"
    const val ID_OLYMPIC_DUMBBELL = "olympic_dumbbell_handle"
    const val ID_TRAP_BAR = "trap_hex_bar"
    const val ID_SAFETY_SQUAT_BAR = "safety_squat_bar"
    const val ID_SMITH_BAR = "smith_machine"
    const val ID_NO_BAR = "no_bar"

    val DEFAULT_EQUIPMENT: List<BarEquipment> = listOf(
        BarEquipment(
            id = ID_STANDARD_BAR,
            name = "Standard Barbell",
            shortLabel = "Standard Bar",
            weightLbs = 45.0,
            weightKg = 20.0,
            category = EquipmentCategory.BARBELL,
            isDefault = true,
            notes = "Standard 7ft Olympic barbell"
        ),
        BarEquipment(
            id = ID_WOMENS_BAR,
            name = "Women's / 35 lb Barbell",
            shortLabel = "35 lb Bar",
            weightLbs = 35.0,
            weightKg = 15.0,
            category = EquipmentCategory.BARBELL,
            isDefault = true,
            notes = "15 kg / 35 lb Olympic bar"
        ),
        BarEquipment(
            id = ID_EZ_CURL_BAR,
            name = "EZ Curl Bar",
            shortLabel = "EZ Curl Bar",
            weightLbs = 25.0,
            weightKg = 10.0,
            category = EquipmentCategory.CURL_BAR,
            isDefault = true,
            notes = "Cambered curl bar (adjust if yours is 15-30 lb)"
        ),
        BarEquipment(
            id = ID_DUMBBELL_HANDLE,
            name = "Dumbbell Handle",
            shortLabel = "DB Handle",
            weightLbs = 5.0,
            weightKg = 2.5,
            category = EquipmentCategory.DUMBBELL,
            isDefault = true,
            notes = "Single adjustable spinlock/loadable dumbbell handle"
        ),
        BarEquipment(
            id = ID_OLYMPIC_DUMBBELL,
            name = "Olympic Dumbbell Handle",
            shortLabel = "Olympic DB",
            weightLbs = 10.0,
            weightKg = 5.0,
            category = EquipmentCategory.DUMBBELL,
            isDefault = true,
            notes = "Heavy 2-inch sleeve loadable dumbbell handle"
        ),
        BarEquipment(
            id = ID_TRAP_BAR,
            name = "Trap / Hex Bar",
            shortLabel = "Trap Bar",
            weightLbs = 55.0,
            weightKg = 25.0,
            category = EquipmentCategory.SPECIALTY_BAR,
            isDefault = true,
            notes = "Standard deadlift hex bar"
        ),
        BarEquipment(
            id = ID_SAFETY_SQUAT_BAR,
            name = "Safety Squat Bar",
            shortLabel = "Safety Squat",
            weightLbs = 65.0,
            weightKg = 30.0,
            category = EquipmentCategory.SPECIALTY_BAR,
            isDefault = true,
            notes = "Padded cambered squat bar"
        ),
        BarEquipment(
            id = ID_SMITH_BAR,
            name = "Smith Machine Bar",
            shortLabel = "Smith Bar",
            weightLbs = 15.0,
            weightKg = 7.0,
            category = EquipmentCategory.MACHINE,
            isDefault = true,
            notes = "Counterbalanced Smith carriage"
        ),
        BarEquipment(
            id = ID_NO_BAR,
            name = "No Bar / Plate-Loaded",
            shortLabel = "No Bar",
            weightLbs = 0.0,
            weightKg = 0.0,
            category = EquipmentCategory.MACHINE,
            isDefault = true,
            notes = "Machines, sleds, cables, or plate-only calculations"
        )
    )

    val DEFAULT_IDS: Set<String> = DEFAULT_EQUIPMENT.map { it.id }.toSet()

    fun mergeWithDefaults(savedPresets: List<BarEquipment>): List<BarEquipment> {
        if (savedPresets.isEmpty()) return DEFAULT_EQUIPMENT
        val savedById = savedPresets.associateBy { it.id }
        val mergedDefaults = DEFAULT_EQUIPMENT.map { def ->
            savedById[def.id]?.copy(isDefault = true) ?: def
        }
        val customItems = savedPresets
            .filter { it.id !in DEFAULT_IDS }
            .map { it.copy(isDefault = false) }
            .sortedBy { it.name.lowercase() }
        return mergedDefaults + customItems
    }

    fun inferDefaultEquipment(
        exerciseName: String,
        exerciseId: String = "",
        trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHTED,
        catalog: List<BarEquipment> = DEFAULT_EQUIPMENT
    ): BarEquipment {
        val byId = catalog.associateBy { it.id }
        fun findOrFallback(targetId: String): BarEquipment {
            return byId[targetId]
                ?: DEFAULT_EQUIPMENT.firstOrNull { it.id == targetId }
                ?: catalog.firstOrNull()
                ?: DEFAULT_EQUIPMENT.first()
        }

        if (trackingType != ExerciseTrackingType.WEIGHTED) {
            return findOrFallback(ID_NO_BAR)
        }

        val combined = "$exerciseId $exerciseName".lowercase()
        return when {
            combined.contains("ez") || combined.contains("curl bar") || combined.contains("preacher") ->
                findOrFallback(ID_EZ_CURL_BAR)
            combined.contains("olympic dumbbell") ->
                findOrFallback(ID_OLYMPIC_DUMBBELL)
            combined.contains("dumbbell") || combined.contains("db ") || combined.startsWith("db") ->
                findOrFallback(ID_DUMBBELL_HANDLE)
            combined.contains("smith") ->
                findOrFallback(ID_SMITH_BAR)
            combined.contains("trap") || combined.contains("hex") ->
                findOrFallback(ID_TRAP_BAR)
            combined.contains("safety squat") || combined.contains("ssb") ->
                findOrFallback(ID_SAFETY_SQUAT_BAR)
            combined.contains("cable") ||
                combined.contains("rope") ||
                combined.contains("pushdown") ||
                combined.contains("pulldown") ||
                combined.contains("leg press") ||
                combined.contains("hack squat") ||
                combined.contains("machine") ||
                combined.contains("crunch") ->
                findOrFallback(ID_NO_BAR)
            else -> findOrFallback(ID_STANDARD_BAR)
        }
    }

    fun resolveForExercise(
        exercise: ExerciseRecord?,
        catalog: List<BarEquipment> = DEFAULT_EQUIPMENT
    ): BarEquipment {
        if (exercise == null) return catalog.firstOrNull() ?: DEFAULT_EQUIPMENT.first()
        return resolveForFields(
            equipmentId = exercise.equipmentId,
            barWeightLbs = exercise.barWeightLbs,
            exerciseName = exercise.name,
            exerciseId = exercise.id,
            trackingType = exercise.resolvedTrackingType(),
            catalog = catalog
        )
    }

    fun resolveForFields(
        equipmentId: String,
        barWeightLbs: Double?,
        exerciseName: String,
        exerciseId: String = "",
        trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHTED,
        catalog: List<BarEquipment> = DEFAULT_EQUIPMENT
    ): BarEquipment {
        if (equipmentId.isNotBlank()) {
            catalog.firstOrNull { it.id == equipmentId }?.let { return it }
        }
        if (barWeightLbs != null && barWeightLbs >= 0.0) {
            catalog.firstOrNull { abs(it.weightLbs - barWeightLbs) < 0.05 }?.let { return it }
            return BarEquipment(
                id = "custom_weight_${PlateCalculationResult.formatPlate(barWeightLbs)}",
                name = "Custom Bar (${PlateCalculationResult.formatPlate(barWeightLbs)} lbs)",
                shortLabel = "Custom",
                weightLbs = barWeightLbs,
                weightKg = WeightUnitHelper.fromLbs(barWeightLbs, WeightUnit.KG),
                category = if (barWeightLbs == 0.0) EquipmentCategory.MACHINE else EquipmentCategory.SPECIALTY_BAR,
                isDefault = false
            )
        }
        return inferDefaultEquipment(
            exerciseName = exerciseName,
            exerciseId = exerciseId,
            trackingType = trackingType,
            catalog = catalog
        )
    }

    fun resolveBarWeightForUnit(
        equipmentId: String,
        barWeightLbs: Double?,
        exerciseName: String,
        exerciseId: String = "",
        trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHTED,
        catalog: List<BarEquipment> = DEFAULT_EQUIPMENT,
        unit: WeightUnit
    ): Double {
        if (equipmentId.isNotBlank()) {
            catalog.firstOrNull { it.id == equipmentId }?.let { return it.weightForUnit(unit) }
        }
        if (barWeightLbs != null && barWeightLbs >= 0.0) {
            catalog.firstOrNull { abs(it.weightLbs - barWeightLbs) < 0.05 }?.let { return it.weightForUnit(unit) }
            return WeightUnitHelper.fromLbs(barWeightLbs, unit)
        }
        return inferDefaultEquipment(
            exerciseName = exerciseName,
            exerciseId = exerciseId,
            trackingType = trackingType,
            catalog = catalog
        ).weightForUnit(unit)
    }
}

package com.example.ui.tracker

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.analytics.ExerciseLiftDelta
import com.example.data.analytics.WeightUnit
import com.example.data.analytics.WeightUnitHelper
import com.example.data.analytics.WorkoutCompletionSummary
import com.example.data.model.BodyGender
import com.example.data.model.ExerciseTrackingType
import com.example.data.model.WorkoutSession
import com.example.ui.billing.ProFeatureBadge
import com.example.ui.components.BodyProfileCalorieDialog
import com.example.ui.components.HumanMuscleMapCard
import com.example.ui.components.WorkoutBreakdownSection
import com.example.ui.theme.AmberGold
import com.example.ui.theme.BackgroundDark
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.ElectricTeal
import com.example.ui.theme.GainGreen
import com.example.ui.theme.LossRed
import com.example.ui.theme.MetricOrange
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceCardBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs

@Composable
fun WorkoutCompletionSummaryScreen(
    summary: WorkoutCompletionSummary,
    weightUnit: WeightUnit,
    weeklyStreak: Int,
    isPro: Boolean = false,
    onSaveBodyProfile: (bodyWeightLbs: Double, heightCm: Double, ageYears: Int, gender: BodyGender) -> Unit = { _, _, _, _ -> },
    onShareWorkout: (WorkoutSession) -> Unit,
    onDoneToHistory: () -> Unit,
    onDoneToDashboard: () -> Unit
) {
    var showBodyProfileDialog by remember { mutableStateOf(false) }

    BackHandler {
        if (showBodyProfileDialog) {
            showBodyProfileDialog = false
        } else {
            onDoneToHistory()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("workout_completion_summary_screen")
    ) {
        // Scrollable Body
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Celebration Hero Header
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SurfaceCard,
                border = BorderStroke(
                    1.dp,
                    if (summary.prCount > 0) AmberGold.copy(alpha = 0.7f) else ElectricTeal.copy(alpha = 0.5f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    if (summary.prCount > 0) Color(0xFF2B1C06) else Color(0xFF0A2A27),
                                    SurfaceCard
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (summary.prCount > 0) AmberGold.copy(alpha = 0.2f)
                                            else GainGreen.copy(alpha = 0.2f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (summary.prCount > 0) Icons.Default.EmojiEvents else Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = if (summary.prCount > 0) AmberGold else GainGreen,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (summary.isEditMode) "WORKOUT UPDATED" else "WORKOUT COMPLETE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (summary.prCount > 0) AmberGold else GainGreen,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.9.sp
                                    )
                                    Text(
                                        text = summary.workoutSession.dateString,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }

                            IconButton(
                                onClick = onDoneToHistory,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("close_workout_summary_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close Summary",
                                    tint = TextSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = summary.workoutSession.name,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            modifier = Modifier.testTag("workout_summary_title")
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (summary.prCount > 0) {
                                SummaryBadgePill(
                                    text = "${summary.prCount} NEW PR${if (summary.prCount > 1) "s" else ""}",
                                    color = Color.Black,
                                    bgColor = AmberGold
                                )
                            }
                            SummaryBadgePill(
                                text = "${summary.durationMinutes} mins",
                                color = ElectricTeal,
                                bgColor = Color(0xFF0A2823)
                            )
                            SummaryBadgePill(
                                text = "${summary.totalCompletedSets} sets",
                                color = CyanAccent,
                                bgColor = Color(0xFF0C2335)
                            )
                        }
                    }
                }
            }

            // Core Session Metrics (2x2 Grid - uniform height across rows & columns)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val volDeltaLabel = buildVolumeDeltaLabel(summary, weightUnit)
                SummaryMetricTile(
                    icon = Icons.Default.FitnessCenter,
                    iconTint = AmberGold,
                    title = "TOTAL WEIGHT LIFTED",
                    value = WeightUnitHelper.formatVolumeWithUnit(summary.totalVolumeLbs, weightUnit),
                    subtitle = volDeltaLabel.first,
                    subtitleColor = volDeltaLabel.second,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("summary_total_volume_tile")
                )

                val hasCompleteBodyProfile = summary.hasCompleteBodyProfile
                val caloriesHeadline = if (hasCompleteBodyProfile) {
                    "${summary.estimatedCaloriesBurned} kcal"
                } else {
                    "-- kcal"
                }
                val bwNote = if (hasCompleteBodyProfile) {
                    summary.bodyweightUsedLbs?.let {
                        "${summary.durationMinutes}m · ${WeightUnitHelper.formatWeightWithUnit(it, weightUnit)} · Tap to edit"
                    } ?: "Based on ${summary.durationMinutes}m · Tap to edit"
                } else {
                    "Enter height, weight & gender →"
                }
                SummaryMetricTile(
                    icon = Icons.Default.LocalFireDepartment,
                    iconTint = MetricOrange,
                    title = "EST. CALORIES BURNED",
                    value = caloriesHeadline,
                    subtitle = bwNote,
                    subtitleColor = if (hasCompleteBodyProfile) TextSecondary else AmberGold,
                    borderColor = if (hasCompleteBodyProfile) SurfaceCardBorder else AmberGold.copy(alpha = 0.55f),
                    actionBadgeText = if (hasCompleteBodyProfile) null else "Calculate →",
                    onClick = { showBodyProfileDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("summary_calories_burned_tile")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryMetricTile(
                    icon = Icons.Default.Timer,
                    iconTint = CyanAccent,
                    title = "WORKLOAD VOLUME",
                    value = "${summary.totalCompletedSets} sets",
                    subtitle = if (summary.totalReps > 0) "${summary.totalReps} total reps · ${summary.liftDeltas.size} lifts"
                    else "${summary.liftDeltas.size} exercises logged",
                    subtitleColor = TextSecondary,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )

                SummaryMetricTile(
                    icon = Icons.Default.EmojiEvents,
                    iconTint = GainGreen,
                    title = if (summary.prCount > 0) "PERSONAL RECORDS" else "WEEKLY CONSISTENCY",
                    value = if (summary.prCount > 0) "${summary.prCount} PR${if (summary.prCount > 1) "s" else ""} Set"
                    else "${maxOf(1, weeklyStreak)} Wk Streak",
                    subtitle = if (summary.prCount > 0) "${maxOf(1, weeklyStreak)} Wk Streak active" else "Momentum locked in",
                    subtitleColor = GainGreen,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }

            // Human Muscle Map Graphic (Primary + Secondary Highlights)
            if (!summary.muscleProfile.isEmpty) {
                HumanMuscleMapCard(
                    workoutId = summary.workoutSession.id,
                    muscleProfile = summary.muscleProfile
                )
            }

            // Per-Lift Progression & Weight/% Gains
            if (summary.liftDeltas.isNotEmpty()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("summary_lift_progression_card"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                    border = BorderStroke(1.dp, SurfaceCardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                contentDescription = null,
                                tint = ElectricTeal,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "LIFT PROGRESSION & GAINS",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricTeal,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            )
                        }

                        summary.liftDeltas.forEach { delta ->
                            LiftProgressionRow(
                                delta = delta,
                                weightUnit = weightUnit
                            )
                        }
                    }
                }
            }

            // Full Exercise & Set Breakdown (without repeating the muscle map)
            if (summary.logs.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                    border = BorderStroke(1.dp, SurfaceCardBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        WorkoutBreakdownSection(
                            workoutId = summary.workoutSession.id,
                            logs = summary.logs,
                            exercisesCatalog = summary.exercisesCatalog,
                            weightUnit = weightUnit,
                            workoutName = summary.workoutSession.name,
                            showMuscleMap = false
                        )
                    }
                }
            }

            if (summary.workoutSession.notes.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceCard,
                    border = BorderStroke(1.dp, SurfaceCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "SESSION NOTES",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = summary.workoutSession.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        // Fixed Bottom Action Bar
        Surface(
            color = Color(0xFF0F172A),
            border = BorderStroke(1.dp, SurfaceCardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onShareWorkout(summary.workoutSession) },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("summary_share_workout_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberGold)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share", fontWeight = FontWeight.Bold)
                        if (!isPro) {
                            Spacer(modifier = Modifier.width(6.dp))
                            ProFeatureBadge()
                        }
                    }

                    Button(
                        onClick = onDoneToHistory,
                        modifier = Modifier
                            .weight(1.4f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("summary_done_history_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberGold,
                            contentColor = Color.Black
                        )
                    ) {
                        Text("Done · View History", fontWeight = FontWeight.Bold)
                    }
                }

                TextButton(
                    onClick = onDoneToDashboard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("summary_back_dashboard_button")
                ) {
                    Text(
                        text = "Back to Workout Summary Dashboard",
                        color = ElectricTeal,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    if (showBodyProfileDialog) {
        BodyProfileCalorieDialog(
            initialWeightLbs = summary.bodyweightUsedLbs,
            initialHeightCm = summary.heightCmUsed,
            initialAgeYears = summary.ageYearsUsed,
            initialGender = summary.bodyGenderUsed,
            weightUnit = weightUnit,
            onDismiss = { showBodyProfileDialog = false },
            onSave = { weightLbs, heightCm, ageYears, gender ->
                onSaveBodyProfile(weightLbs, heightCm, ageYears, gender)
                showBodyProfileDialog = false
            }
        )
    }
}

@Composable
private fun SummaryBadgePill(
    text: String,
    color: Color,
    bgColor: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SummaryMetricTile(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    value: String,
    subtitle: String,
    subtitleColor: Color,
    modifier: Modifier = Modifier,
    borderColor: Color = SurfaceCardBorder,
    actionBadgeText: String? = null,
    onClick: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 124.dp)
            .let { base ->
                if (onClick != null) base.clickable(onClick = onClick) else base
            },
        shape = RoundedCornerShape(16.dp),
        color = SurfaceCard,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = subtitleColor,
                    fontSize = 11.sp,
                    fontWeight = if (actionBadgeText != null) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (actionBadgeText != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(AmberGold.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("summary_enter_body_profile_button")
                    ) {
                        Text(
                            text = actionBadgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiftProgressionRow(
    delta: ExerciseLiftDelta,
    weightUnit: WeightUnit
) {
    val deltaPresentation = formatLiftDeltaText(delta, weightUnit)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0B0F17))
            .border(
                1.dp,
                if (delta.isNewPr) AmberGold.copy(alpha = 0.65f) else SurfaceCardBorder,
                RoundedCornerShape(12.dp)
            )
            .padding(12.dp)
            .testTag("lift_delta_row_${delta.exerciseId}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = delta.exerciseName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (delta.isNewPr) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(AmberGold)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "NEW PR",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Black,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                val metricLine = when (delta.trackingType) {
                    ExerciseTrackingType.TIMED_HOLD -> {
                        val wtPart = if (delta.bestWeightLbs > 0.0) {
                            " (+${WeightUnitHelper.formatWeightWithUnit(delta.bestWeightLbs, weightUnit)})"
                        } else ""
                        "Best hold: ${delta.bestDurationSeconds}s$wtPart · ${delta.completedSetsCount} sets"
                    }
                    ExerciseTrackingType.BODYWEIGHT_REPS -> {
                        val wtPart = if (delta.bestWeightLbs > 0.0) {
                            "BW + ${WeightUnitHelper.formatWeightWithUnit(delta.bestWeightLbs, weightUnit)}"
                        } else {
                            "Bodyweight"
                        }
                        "Top set: $wtPart × ${delta.bestReps} reps · ${delta.completedSetsCount} sets"
                    }
                    ExerciseTrackingType.WEIGHTED -> {
                        "Top weight: ${WeightUnitHelper.formatWeightWithUnit(delta.bestWeightLbs, weightUnit)} · ${delta.bestReps} reps"
                    }
                }
                Text(
                    text = metricLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(deltaPresentation.bgColor)
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Text(
                    text = deltaPresentation.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = deltaPresentation.textColor,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (delta.primaryMuscles.isNotEmpty() || delta.secondaryMuscles.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            val musclesLine = buildString {
                if (delta.primaryMuscles.isNotEmpty()) {
                    append("Primary: ")
                    append(delta.primaryMuscles.joinToString(", ") { it.label })
                }
                if (delta.secondaryMuscles.isNotEmpty()) {
                    if (isNotEmpty()) append(" · ")
                    append("Secondary: ")
                    append(delta.secondaryMuscles.joinToString(", ") { it.label })
                }
            }
            Text(
                text = musclesLine,
                style = MaterialTheme.typography.labelSmall,
                color = CyanAccent.copy(alpha = 0.9f),
                fontSize = 10.sp
            )
        }
    }
}

private data class DeltaBadgeStyle(
    val label: String,
    val textColor: Color,
    val bgColor: Color
)

private fun formatLiftDeltaText(
    delta: ExerciseLiftDelta,
    unit: WeightUnit
): DeltaBadgeStyle {
    val pct = delta.percentDelta
    val pctSuffix = pct?.let {
        val sign = if (it > 0.0) "+" else ""
        " ($sign${String.format("%.1f", it)}%)"
    }.orEmpty()

    when (delta.trackingType) {
        ExerciseTrackingType.TIMED_HOLD -> {
            val secDelta = delta.durationDeltaSeconds
            if (secDelta != null && secDelta != 0) {
                val sign = if (secDelta > 0) "+" else ""
                val positive = secDelta > 0
                return DeltaBadgeStyle(
                    label = "$sign${secDelta}s$pctSuffix",
                    textColor = if (positive) GainGreen else LossRed,
                    bgColor = if (positive) Color(0xFF064E3B) else Color(0xFF3F151A)
                )
            }
        }
        ExerciseTrackingType.BODYWEIGHT_REPS -> {
            val wDelta = delta.weightDeltaLbs
            val rDelta = delta.repsDelta
            if (wDelta != null && abs(wDelta) >= 0.1) {
                val sign = if (wDelta > 0) "+" else "-"
                val displayMag = WeightUnitHelper.formatWeightNumber(abs(wDelta), unit)
                val positive = wDelta > 0
                return DeltaBadgeStyle(
                    label = "$sign$displayMag ${unit.shortLabel}$pctSuffix",
                    textColor = if (positive) GainGreen else LossRed,
                    bgColor = if (positive) Color(0xFF064E3B) else Color(0xFF3F151A)
                )
            }
            if (rDelta != null && rDelta != 0) {
                val sign = if (rDelta > 0) "+" else ""
                val positive = rDelta > 0
                return DeltaBadgeStyle(
                    label = "$sign$rDelta reps$pctSuffix",
                    textColor = if (positive) GainGreen else LossRed,
                    bgColor = if (positive) Color(0xFF064E3B) else Color(0xFF3F151A)
                )
            }
        }
        ExerciseTrackingType.WEIGHTED -> {
            val wDelta = delta.weightDeltaLbs
            if (wDelta != null && abs(wDelta) >= 0.1) {
                val sign = if (wDelta > 0) "+" else "-"
                val displayMag = WeightUnitHelper.formatWeightNumber(abs(wDelta), unit)
                val positive = wDelta > 0
                return DeltaBadgeStyle(
                    label = "$sign$displayMag ${unit.shortLabel}$pctSuffix",
                    textColor = if (positive) GainGreen else LossRed,
                    bgColor = if (positive) Color(0xFF064E3B) else Color(0xFF3F151A)
                )
            }
        }
    }

    return if (delta.isFirstBaseline) {
        DeltaBadgeStyle(
            label = "Baseline Set",
            textColor = ElectricTeal,
            bgColor = Color(0xFF0A2823)
        )
    } else {
        DeltaBadgeStyle(
            label = "Matched Best",
            textColor = TextSecondary,
            bgColor = Color(0xFF1E293B)
        )
    }
}

private fun buildVolumeDeltaLabel(
    summary: WorkoutCompletionSummary,
    unit: WeightUnit
): Pair<String, Color> {
    val deltaLbs = summary.volumeDeltaLbs
    val pct = summary.volumePercentDelta
    if (deltaLbs == null || summary.previousWorkoutVolumeLbs == null) {
        return "First session recorded" to ElectricTeal
    }
    if (abs(deltaLbs) < 0.5) {
        return "Matched previous session" to TextSecondary
    }
    val sign = if (deltaLbs > 0) "+" else "-"
    val displayDelta = WeightUnitHelper.formatVolumeWithUnit(abs(deltaLbs), unit)
    val pctText = pct?.let {
        val pSign = if (it > 0) "+" else ""
        " ($pSign${String.format("%.1f", it)}%)"
    }.orEmpty()
    val label = "$sign$displayDelta$pctText vs prior"
    val color = if (deltaLbs > 0) GainGreen else LossRed
    return label to color
}

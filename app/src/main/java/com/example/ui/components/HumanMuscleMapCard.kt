package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.analytics.AnatomyMuscle
import com.example.data.analytics.WorkoutMuscleProfile
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.SurfaceCardBorder
import com.example.ui.theme.TextSecondary

private val SilhouetteFill = Color(0xFF111829)
private val SilhouetteStroke = Color(0xFF334463)
private val InactiveMuscleFill = Color(0xFF1C273D)
private val InactiveMuscleStroke = Color(0xFF2B3B59)
private val PrimaryMuscleFill = AmberGold.copy(alpha = 0.90f)
private val PrimaryMuscleStroke = Color(0xFFFDE68A)
private val SecondaryMuscleFill = CyanAccent.copy(alpha = 0.65f)
private val SecondaryMuscleStroke = Color(0xFF7DD3FC)

private enum class MuscleHighlightTier {
    NONE,
    PRIMARY,
    SECONDARY
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun HumanMuscleMapCard(
    workoutId: String,
    muscleProfile: WorkoutMuscleProfile,
    modifier: Modifier = Modifier
) {
    if (muscleProfile.isEmpty) return

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("workout_muscle_map_$workoutId"),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF0B0F17),
        border = BorderStroke(1.dp, SurfaceCardBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AccessibilityNew,
                        contentDescription = null,
                        tint = AmberGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "MUSCLES TARGETED",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberGold,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(color = AmberGold, label = "Primary")
                    LegendDot(color = CyanAccent, label = "Secondary")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Text(
                    text = "FRONT",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
                Text(
                    text = "BACK",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .testTag("workout_muscle_canvas_$workoutId")
            ) {
                val halfWidth = size.width / 2f
                val figHeight = size.height * 0.96f
                val figWidth = minOf(halfWidth * 0.88f, figHeight * 0.62f)
                val topOffset = (size.height - figHeight) / 2f

                drawFrontHumanFigure(
                    centerX = halfWidth * 0.5f,
                    top = topOffset,
                    figW = figWidth,
                    figH = figHeight,
                    profile = muscleProfile
                )

                drawBackHumanFigure(
                    centerX = halfWidth * 1.5f,
                    top = topOffset,
                    figW = figWidth,
                    figH = figHeight,
                    profile = muscleProfile
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (muscleProfile.primaryMuscles.isNotEmpty()) {
                Text(
                    text = "Primary Focus",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberGold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    muscleProfile.primaryMuscles.forEach { muscle ->
                        MuscleTagChip(
                            label = muscle.label,
                            accentColor = AmberGold,
                            bgColor = Color(0xFF2B1D06)
                        )
                    }
                }
            }

            if (muscleProfile.secondaryMuscles.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Secondary / Assisting",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanAccent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    muscleProfile.secondaryMuscles.forEach { muscle ->
                        MuscleTagChip(
                            label = muscle.label,
                            accentColor = CyanAccent,
                            bgColor = Color(0xFF0A2233)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun MuscleTagChip(
    label: String,
    accentColor: Color,
    bgColor: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp
        )
    }
}

private fun tierFor(muscle: AnatomyMuscle, profile: WorkoutMuscleProfile): MuscleHighlightTier {
    return when {
        muscle in profile.primaryMuscles -> MuscleHighlightTier.PRIMARY
        muscle in profile.secondaryMuscles -> MuscleHighlightTier.SECONDARY
        else -> MuscleHighlightTier.NONE
    }
}

private fun DrawScope.pt(cx: Float, top: Float, figW: Float, figH: Float, nx: Float, ny: Float): Offset {
    return Offset(cx + (nx - 0.5f) * figW, top + ny * figH)
}

private fun DrawScope.drawSymmetricPolygon(
    cx: Float,
    top: Float,
    figW: Float,
    figH: Float,
    tier: MuscleHighlightTier,
    points: List<Pair<Float, Float>>
) {
    drawSinglePolygon(cx, top, figW, figH, tier, points)
    drawSinglePolygon(cx, top, figW, figH, tier, points.map { (1f - it.first) to it.second })
}

private fun DrawScope.drawSinglePolygon(
    cx: Float,
    top: Float,
    figW: Float,
    figH: Float,
    tier: MuscleHighlightTier,
    points: List<Pair<Float, Float>>
) {
    if (points.size < 3) return
    val path = Path().apply {
        val first = pt(cx, top, figW, figH, points.first().first, points.first().second)
        moveTo(first.x, first.y)
        for (i in 1 until points.size) {
            val next = pt(cx, top, figW, figH, points[i].first, points[i].second)
            lineTo(next.x, next.y)
        }
        close()
    }
    val fillColor = when (tier) {
        MuscleHighlightTier.PRIMARY -> PrimaryMuscleFill
        MuscleHighlightTier.SECONDARY -> SecondaryMuscleFill
        MuscleHighlightTier.NONE -> InactiveMuscleFill
    }
    val strokeColor = when (tier) {
        MuscleHighlightTier.PRIMARY -> PrimaryMuscleStroke
        MuscleHighlightTier.SECONDARY -> SecondaryMuscleStroke
        MuscleHighlightTier.NONE -> InactiveMuscleStroke
    }
    val strokeWidth = if (tier == MuscleHighlightTier.NONE) 1.dp.toPx() else 1.5.dp.toPx()

    drawPath(path = path, color = fillColor)
    drawPath(
        path = path,
        color = strokeColor,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawBodySilhouette(
    cx: Float,
    top: Float,
    figW: Float,
    figH: Float
) {
    // Head
    val headTopLeft = pt(cx, top, figW, figH, 0.425f, 0.025f)
    val headBottomRight = pt(cx, top, figW, figH, 0.575f, 0.140f)
    drawOval(
        color = SilhouetteFill,
        topLeft = headTopLeft,
        size = Size(headBottomRight.x - headTopLeft.x, headBottomRight.y - headTopLeft.y)
    )
    drawOval(
        color = SilhouetteStroke,
        topLeft = headTopLeft,
        size = Size(headBottomRight.x - headTopLeft.x, headBottomRight.y - headTopLeft.y),
        style = Stroke(width = 1.4.dp.toPx())
    )

    // Continuous athletic body silhouette
    val bodyPath = Path().apply {
        val start = pt(cx, top, figW, figH, 0.455f, 0.135f)
        moveTo(start.x, start.y)

        // Left neck -> shoulder -> outer arm -> hand -> inner arm -> waist -> hip -> outer leg -> foot -> inner leg -> crotch
        val leftContour = listOf(
            0.445f to 0.165f,
            0.31f to 0.185f,
            0.23f to 0.21f,
            0.18f to 0.35f,
            0.125f to 0.48f,
            0.10f to 0.535f,
            0.135f to 0.545f,
            0.175f to 0.495f,
            0.24f to 0.37f,
            0.31f to 0.285f,
            0.34f to 0.335f,
            0.365f to 0.42f,
            0.335f to 0.485f,
            0.34f to 0.60f,
            0.365f to 0.71f,
            0.36f to 0.81f,
            0.382f to 0.925f,
            0.355f to 0.968f,
            0.435f to 0.968f,
            0.44f to 0.925f,
            0.45f to 0.72f,
            0.485f to 0.535f,
            0.50f to 0.525f
        )
        leftContour.forEach { (nx, ny) ->
            val o = pt(cx, top, figW, figH, nx, ny)
            lineTo(o.x, o.y)
        }
        // Mirror right side in reverse
        leftContour.asReversed().drop(1).forEach { (nx, ny) ->
            val o = pt(cx, top, figW, figH, 1f - nx, ny)
            lineTo(o.x, o.y)
        }
        val end = pt(cx, top, figW, figH, 0.545f, 0.135f)
        lineTo(end.x, end.y)
        close()
    }

    drawPath(path = bodyPath, color = SilhouetteFill)
    drawPath(
        path = bodyPath,
        color = SilhouetteStroke,
        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawFrontHumanFigure(
    centerX: Float,
    top: Float,
    figW: Float,
    figH: Float,
    profile: WorkoutMuscleProfile
) {
    drawBodySilhouette(centerX, top, figW, figH)

    // Traps (front collar slopes)
    drawSymmetricPolygon(
        centerX, top, figW, figH,
        tierFor(AnatomyMuscle.TRAPS, profile),
        listOf(0.45f to 0.16f, 0.34f to 0.19f, 0.43f to 0.205f)
    )

    // Side Delts (outer deltoid cap)
    drawSymmetricPolygon(
        centerX, top, figW, figH,
        tierFor(AnatomyMuscle.SIDE_SHOULDERS, profile),
        listOf(0.24f to 0.20f, 0.285f to 0.195f, 0.265f to 0.268f, 0.215f to 0.255f)
    )

    // Front Delts
    drawSymmetricPolygon(
        centerX, top, figW, figH,
        tierFor(AnatomyMuscle.FRONT_SHOULDERS, profile),
        listOf(0.288f to 0.196f, 0.348f to 0.206f, 0.33f to 0.268f, 0.27f to 0.262f)
    )

    // Chest (pectorals)
    drawSymmetricPolygon(
        centerX, top, figW, figH,
        tierFor(AnatomyMuscle.CHEST, profile),
        listOf(0.355f to 0.212f, 0.488f to 0.22f, 0.488f to 0.295f, 0.355f to 0.298f, 0.335f to 0.255f)
    )

    // Biceps
    drawSymmetricPolygon(
        centerX, top, figW, figH,
        tierFor(AnatomyMuscle.BICEPS, profile),
        listOf(0.255f to 0.275f, 0.305f to 0.285f, 0.255f to 0.365f, 0.21f to 0.352f)
    )

    // Forearms
    drawSymmetricPolygon(
        centerX, top, figW, figH,
        tierFor(AnatomyMuscle.FOREARMS, profile),
        listOf(0.202f to 0.375f, 0.245f to 0.385f, 0.178f to 0.482f, 0.145f to 0.47f)
    )

    // Obliques
    drawSymmetricPolygon(
        centerX, top, figW, figH,
        tierFor(AnatomyMuscle.OBLIQUES, profile),
        listOf(0.358f to 0.31f, 0.422f to 0.325f, 0.425f to 0.445f, 0.372f to 0.415f)
    )

    // Abs (6-pack segmented column)
    val absTier = tierFor(AnatomyMuscle.ABS, profile)
    listOf(0.312f to 0.355f, 0.364f to 0.408f, 0.417f to 0.465f).forEach { (yTop, yBottom) ->
        drawSymmetricPolygon(
            centerX, top, figW, figH,
            absTier,
            listOf(0.438f to yTop, 0.492f to yTop, 0.492f to yBottom, 0.438f to yBottom)
        )
    }

    // Quads
    drawSymmetricPolygon(
        centerX, top, figW, figH,
        tierFor(AnatomyMuscle.QUADS, profile),
        listOf(0.348f to 0.495f, 0.468f to 0.515f, 0.452f to 0.69f, 0.368f to 0.682f)
    )

    // Calves (subtle front/outer flare)
    drawSymmetricPolygon(
        centerX, top, figW, figH,
        tierFor(AnatomyMuscle.CALVES, profile),
        listOf(0.364f to 0.745f, 0.392f to 0.75f, 0.392f to 0.855f, 0.372f to 0.845f)
    )
}

private fun DrawScope.drawBackHumanFigure(
    centerX: Float,
    top: Float,
    figW: Float,
    figH: Float,
    profile: WorkoutMuscleProfile
) {
    drawBodySilhouette(centerX, top, figW, figH)

    // Traps (upper/mid diamond)
    drawSinglePolygon(
        centerX, top, figW, figH,
        tierFor(AnatomyMuscle.TRAPS, profile),
        listOf(0.50f to 0.155f, 0.645f to 0.205f, 0.50f to 0.315f, 0.355f to 0.205f)
    )

    // Side Delts
    drawSymmetricPolygon(
        centerX, top, figW, figH,
        tierFor(AnatomyMuscle.SIDE_SHOULDERS, profile),
        listOf(0.24f to 0.20f, 0.282f to 0.198f, 0.262f to 0.268f, 0.215f to 0.255f)
    )

    // Rear Delts
    drawSymmetricPolygon(
        centerX, top, figW, figH,
        tierFor(AnatomyMuscle.REAR_SHOULDERS, profile),
        listOf(0.285f to 0.198f, 0.345f to 0.208f, 0.328f to 0.268f, 0.268f to 0.262f)
    )

    // Upper Back (rhomboids / teres)
    drawSymmetricPolygon(
        centerX, top, figW, figH,
        tierFor(AnatomyMuscle.UPPER_BACK, profile),
        listOf(0.35f to 0.228f, 0.445f to 0.262f, 0.478f to 0.335f, 0.348f to 0.305f)
    )

    // Lats (V-taper)
    drawSymmetricPolygon(
        centerX, top, figW, figH,
        tierFor(AnatomyMuscle.LATS, profile),
        listOf(0.345f to 0.312f, 0.468f to 0.345f, 0.445f to 0.425f, 0.372f to 0.395f)
    )

    // Lower Back
    drawSymmetricPolygon(
        centerX, top, figW, figH,
        tierFor(AnatomyMuscle.LOWER_BACK, profile),
        listOf(0.452f to 0.365f, 0.492f to 0.365f, 0.492f to 0.452f, 0.425f to 0.442f)
    )

    // Triceps
    drawSymmetricPolygon(
        centerX, top, figW, figH,
        tierFor(AnatomyMuscle.TRICEPS, profile),
        listOf(0.255f to 0.275f, 0.305f to 0.285f, 0.255f to 0.365f, 0.21f to 0.352f)
    )

    // Forearms
    drawSymmetricPolygon(
        centerX, top, figW, figH,
        tierFor(AnatomyMuscle.FOREARMS, profile),
        listOf(0.202f to 0.375f, 0.245f to 0.385f, 0.178f to 0.482f, 0.145f to 0.47f)
    )

    // Glutes
    drawSymmetricPolygon(
        centerX, top, figW, figH,
        tierFor(AnatomyMuscle.GLUTES, profile),
        listOf(0.352f to 0.458f, 0.49f to 0.468f, 0.486f to 0.545f, 0.348f to 0.525f)
    )

    // Hamstrings
    drawSymmetricPolygon(
        centerX, top, figW, figH,
        tierFor(AnatomyMuscle.HAMSTRINGS, profile),
        listOf(0.358f to 0.548f, 0.472f to 0.555f, 0.455f to 0.692f, 0.372f to 0.686f)
    )

    // Calves
    drawSymmetricPolygon(
        centerX, top, figW, figH,
        tierFor(AnatomyMuscle.CALVES, profile),
        listOf(0.37f to 0.738f, 0.442f to 0.738f, 0.432f to 0.855f, 0.378f to 0.85f)
    )
}

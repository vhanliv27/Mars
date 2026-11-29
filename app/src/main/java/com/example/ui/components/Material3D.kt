package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalBentoColors
import kotlin.math.cos
import kotlin.math.sin

/**
 * Tactile Material Design 3D Bento Card with layered elevation shadow,
 * specular top highlight, subtle 3D rim border, and spring press physics.
 */
@Composable
fun Bento3DCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    cornerRadius: Dp = 22.dp,
    elevation: Dp = 10.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val bento = LocalBentoColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.965f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bento_scale"
    )

    val translationY by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 4f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "bento_ty"
    )

    val shape = RoundedCornerShape(cornerRadius)
    val baseModifier = modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.translationY = translationY
        }
        .shadow(
            elevation = if (isPressed) elevation / 2 else elevation,
            shape = shape,
            ambientColor = bento.shadowColor,
            spotColor = bento.shadowColor
        )
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    containerColor,
                    containerColor.copy(alpha = 0.96f)
                )
            )
        )
        .border(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    bento.specularTop,
                    bento.cardBorder
                )
            ),
            shape = shape
        )

    val interactiveModifier = if (onClick != null) {
        baseModifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(bounded = true),
            onClick = onClick
        )
    } else {
        baseModifier
    }

    Box(
        modifier = interactiveModifier,
        content = content
    )
}

data class HorizontalBarItem(
    val id: String,
    val label: String,
    val value: Double,
    val maxValue: Double,
    val formattedValue: String,
    val accentColor: Color
)

@Composable
fun Horizontal3DBarChart(
    items: List<HorizontalBarItem>,
    onBarClick: (HorizontalBarItem) -> Unit,
    modifier: Modifier = Modifier
) {
    var animStarted by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(items) {
        animStarted = 1f
    }
    val progress by animateFloatAsState(
        targetValue = animStarted,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "hbar_anim"
    )

    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { item ->
            val ratio = if (item.maxValue > 0.0) {
                (item.value / item.maxValue).toFloat().coerceIn(0.03f, 1f)
            } else {
                0f
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onBarClick(item) }
                    .padding(vertical = 2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = item.formattedValue,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(trackColor)
                ) {
                    val fillFraction = (ratio * progress).coerceIn(0f, 1f)
                    if (fillFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fillFraction)
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(
                                            item.accentColor.copy(alpha = 0.85f),
                                            item.accentColor
                                        )
                                    )
                                )
                        )
                    }
                }
            }
        }
    }
}

data class DonutSegment(
    val id: String,
    val label: String,
    val value: Double,
    val percentage: Float,
    val color: Color
)

@Composable
fun Donut3DChart(
    segments: List<DonutSegment>,
    centerValue: String,
    centerLabel: String,
    modifier: Modifier = Modifier
) {
    var targetSweep by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(segments) {
        targetSweep = 1f
    }
    val sweepAnim by animateFloatAsState(
        targetValue = targetSweep,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "donut_sweep"
    )

    val emptyTrack = MaterialTheme.colorScheme.surfaceVariant
    val total = segments.sumOf { it.value }.coerceAtLeast(0.0)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(116.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                val strokeWidth = 17.dp.toPx()
                val diameter = size.minDimension - strokeWidth
                val topLeft = Offset(
                    (size.width - diameter) / 2f,
                    (size.height - diameter) / 2f
                )
                val arcSize = Size(diameter, diameter)

                // Soft 3D base shadow ring
                drawArc(
                    color = emptyTrack,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft + Offset(0f, 2.dp.toPx()),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                )

                if (total > 0.0) {
                    var startAngle = -90f
                    segments.forEach { seg ->
                        val rawSweep = ((seg.value / total) * 360.0).toFloat()
                        val sweep = (rawSweep * sweepAnim).coerceAtLeast(0f)
                        if (sweep > 0.5f) {
                            drawArc(
                                color = seg.color,
                                startAngle = startAngle,
                                sweepAngle = (sweep - 1.5f).coerceAtLeast(0.5f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                            )
                            // Highlight bevel arc
                            drawArc(
                                color = Color.White.copy(alpha = 0.22f),
                                startAngle = startAngle,
                                sweepAngle = (sweep - 2f).coerceAtLeast(0f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth * 0.28f, cap = StrokeCap.Round)
                            )
                        }
                        startAngle += rawSweep
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = centerValue,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = centerLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            segments.take(5).forEach { seg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(seg.color)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = seg.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${seg.percentage.toInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

/**
 * Envelope geometric fold decoration inspired by the bottom spotlight card
 * of the reference layout.
 */
@Composable
fun EnvelopeSpotlightCanvas(
    lineColor: Color,
    sealColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.5.dp.toPx()

        val topFold = Path().apply {
            moveTo(0f, 0f)
            lineTo(w * 0.5f, h * 0.52f)
            lineTo(w, 0f)
        }
        drawPath(
            path = topFold,
            color = lineColor,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )

        val bottomLeft = Path().apply {
            moveTo(0f, h)
            lineTo(w * 0.36f, h * 0.42f)
        }
        val bottomRight = Path().apply {
            moveTo(w, h)
            lineTo(w * 0.64f, h * 0.42f)
        }
        drawPath(bottomLeft, color = lineColor, style = Stroke(width = stroke))
        drawPath(bottomRight, color = lineColor, style = Stroke(width = stroke))

        // Subtle center seal badge
        drawCircle(
            color = sealColor,
            radius = 12.dp.toPx(),
            center = Offset(w * 0.5f, h * 0.52f)
        )
    }
}

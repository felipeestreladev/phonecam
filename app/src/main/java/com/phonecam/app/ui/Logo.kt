package com.phonecam.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * O olho-lente, na geometria do ícone (viewport 108). O bloco mostra a mesma área central (72)
 * que o launcher recorta. Anima pouco: o arco se desenha, emite um eco e o reflexo passeia.
 */
@Composable
fun LensLogo(modifier: Modifier = Modifier, animate: Boolean = true) {
    val reduce = rememberReduceMotion()
    val drawn = remember { Animatable(if (animate && !reduce) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (drawn.value < 1f) drawn.animateTo(1f, tween(800, delayMillis = 150, easing = FastOutSlowInEasing))
    }
    val echo by rememberLoop(millis = 2800, active = animate, rest = 1f)
    val look by rememberLoop(millis = 7000, active = animate)

    Canvas(modifier.semantics { contentDescription = "PhoneCam" }) {
        drawRoundRect(Brand.Gradient, cornerRadius = CornerRadius(size.minDimension * 0.28f))
        val unit = size.minDimension / 72f
        scale(unit, pivot = Offset.Zero) {
            translate(-18f, -18f) {
                // Eco da transmissão: sai do arco e some.
                if (echo < 0.7f) {
                    val p = echo / 0.7f
                    arc(radius = 30f + 7f * p, width = 6f - 3f * p, alpha = 0.45f * (1f - p), sweep = 90f)
                }
                arc(radius = 30f, width = 6f, alpha = 1f, sweep = 90f * drawn.value)
                drawLens(look)
            }
        }
    }
}

private val Center = Offset(54f, 59f)

private fun DrawScope.arc(radius: Float, width: Float, alpha: Float, sweep: Float) {
    if (sweep <= 0f) return
    drawArc(
        color = Brand.White,
        startAngle = 270f - sweep / 2f,
        sweepAngle = sweep,
        useCenter = false,
        topLeft = Offset(Center.x - radius, Center.y - radius),
        size = Size(radius * 2, radius * 2),
        alpha = alpha,
        style = Stroke(width, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawLens(look: Float) {
    // Anel: raio externo 22, interno 14.
    drawCircle(Brand.White, radius = 18f, center = Center, style = Stroke(8f))
    drawCircle(Brand.White, radius = 8f, center = Center)
    val angle = (look * 2 * PI).toFloat()
    val glint = Offset(57f + (cos(angle) - 1f) * 0.9f, 56f + sin(angle) * 0.9f)
    drawCircle(Brand.Blue600, radius = 2.6f, center = glint)
}

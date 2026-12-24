package com.phonecam.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Anéis de radar saindo do [content]. Com [active] eles se expandem ("no ar", procurando,
 * conectando); parado, ficam como um halo discreto.
 */
@Composable
fun Radar(
    size: Dp,
    coreSize: Dp,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    color: Color = Brand.Blue500,
    content: @Composable BoxScope.() -> Unit,
) {
    val reduce = rememberReduceMotion()
    val progress by rememberLoop(millis = 2600, active = active)
    val moving = active && !reduce
    Box(
        modifier
            .size(size)
            .drawBehind {
                val inner = coreSize.toPx() / 2f
                val outer = this.size.minDimension / 2f
                if (moving) {
                    repeat(RINGS) { i ->
                        val p = (progress + i.toFloat() / RINGS) % 1f
                        val radius = inner + (outer - inner) * p
                        val fade = (1f - p) * (p * 6f).coerceAtMost(1f)
                        drawCircle(color, radius, alpha = 0.14f * fade)
                        drawCircle(color, radius, alpha = 0.45f * fade, style = Stroke(1.5.dp.toPx()))
                    }
                } else {
                    repeat(RINGS) { i ->
                        val p = (i + 1f) / RINGS
                        val radius = inner + (outer - inner) * p * 0.92f
                        drawCircle(color, radius, alpha = 0.22f * (1f - p * 0.7f), style = Stroke(1.5.dp.toPx()))
                    }
                }
            },
        contentAlignment = Alignment.Center,
        content = content,
    )
}

private const val RINGS = 3

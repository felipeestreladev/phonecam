package com.phonecam.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset

/** Número que rola para cima quando sobe e para baixo quando desce. */
@Composable
fun AnimatedCount(
    count: Int,
    modifier: Modifier = Modifier,
    color: Color = Brand.Ink,
    style: TextStyle = MaterialTheme.typography.displaySmall,
) {
    AnimatedContent(
        targetState = count,
        modifier = modifier,
        transitionSpec = {
            val direction = if (targetState > initialState) 1 else -1
            val move = spring<IntOffset>(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow)
            (slideInVertically(move) { it * direction } + fadeIn(tween(Motion.MEDIUM))) togetherWith
                (slideOutVertically(move) { -it * direction } + fadeOut(tween(Motion.FAST))) using
                SizeTransform(clip = false)
        },
        label = "count",
    ) {
        Text("$it", style = style.copy(fontFeatureSettings = "tnum"), color = color)
    }
}

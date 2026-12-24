package com.phonecam.app.ui

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Durações do DESIGN.md. */
object Motion {
    const val FAST = 150
    const val MEDIUM = 250
    const val SLOW = 400
    const val STAGGER = 60L
}

/** "Remover animações" do sistema (ou economia de bateria). */
@Composable
fun rememberReduceMotion(): Boolean = remember { !ValueAnimator.areAnimatorsEnabled() }

/** Entrada em cascata: o bloco sobe 16 dp e aparece, atrasado conforme [index]. */
@Composable
fun Modifier.entrance(index: Int): Modifier {
    val reduce = rememberReduceMotion()
    val progress = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (progress.value < 1f) {
            delay(index * Motion.STAGGER)
            progress.animateTo(1f, tween(Motion.SLOW, easing = LinearOutSlowInEasing))
        }
    }
    return graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 16.dp.toPx()
        // Sem camada intermediária, que cortaria a sombra durante o fade.
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}

/** Toque: escala 0,96 com mola. */
@Composable
fun Modifier.pressScale(source: InteractionSource, enabled: Boolean = true): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Valor de 0 a 1 que se repete enquanto [active]. Com movimento reduzido fica parado em [rest].
 * Leia o valor só na fase de desenho para não recompor a cada quadro.
 */
@Composable
fun rememberLoop(
    millis: Int,
    active: Boolean = true,
    reverse: Boolean = false,
    rest: Float = 0f,
): State<Float> {
    if (!active || rememberReduceMotion()) return rememberUpdatedState(rest)
    return rememberInfiniteTransition(label = "loop").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(millis, easing = LinearEasing),
            repeatMode = if (reverse) RepeatMode.Reverse else RepeatMode.Restart,
        ),
        label = "loopValue",
    )
}

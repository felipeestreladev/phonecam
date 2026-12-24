package com.phonecam.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

val CardShape = RoundedCornerShape(24.dp)
val ButtonShape = RoundedCornerShape(16.dp)

/** Sombra suave e azulada, rgba(37,99,235,.12). */
fun Modifier.softShadow(shape: Shape, radius: Dp = 24.dp, y: Dp = 8.dp, alpha: Float = 0.12f): Modifier =
    dropShadow(shape, Shadow(radius = radius, color = Brand.Blue600.copy(alpha = alpha), offset = DpOffset(0.dp, y)))

/** Fundo das telas: mist com um brilho azul discreto no alto. */
fun Modifier.screenBackground(): Modifier = background(Brand.Mist).drawBehind {
    fun glow(x: Float, y: Float, radius: Float, color: Color) {
        val center = Offset(x, y)
        drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center, radius), radius, center)
    }
    glow(size.width * 0.95f, 0f, size.width * 0.85f, Brand.Blue100.copy(alpha = 0.85f))
    glow(0f, size.height * 0.22f, size.width * 0.6f, Brand.Sky400.copy(alpha = 0.10f))
}

/** Coluna rolável das telas. Ocupa ao menos a altura da janela, então `weight` funciona. */
@Composable
fun Screen(
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    scroll: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            Modifier
                .fillMaxWidth()
                .fadingEdges(scroll)
                .verticalScroll(scroll)
                .heightIn(min = maxHeight)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = horizontalAlignment,
            content = content,
        )
    }
}

/** O conteúdo se dissolve nas bordas em vez de ser cortado seco junto às barras do sistema. */
private fun Modifier.fadingEdges(scroll: ScrollState): Modifier = this
    .graphicsLayer {
        // Camada separada só quando há o que esmaecer.
        val needed = scroll.value > 0 || scroll.canScrollForward
        compositingStrategy = if (needed) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    }
    .drawWithContent {
        drawContent()
        val edge = 28.dp.toPx()
        val above = (scroll.value / edge).coerceAtMost(1f)
        val below = ((scroll.maxValue - scroll.value) / edge).coerceIn(0f, 1f)
        if (above > 0f) {
            drawRect(
                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 1f - above), Color.Black), 0f, edge),
                size = Size(size.width, edge),
                blendMode = BlendMode.DstIn,
            )
        }
        if (below > 0f) {
            drawRect(
                Brush.verticalGradient(
                    listOf(Color.Black, Color.Black.copy(alpha = 1f - below)),
                    size.height - edge,
                    size.height,
                ),
                topLeft = Offset(0f, size.height - edge),
                size = Size(size.width, edge),
                blendMode = BlendMode.DstIn,
            )
        }
    }

@Composable
fun TopBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val source = remember { MutableInteractionSource() }
        Box(
            Modifier
                .pressScale(source)
                .size(48.dp)
                .softShadow(CircleShape, radius = 16.dp, y = 4.dp)
                .clip(CircleShape)
                .background(Brand.White)
                .clickable(source, LocalIndication.current, role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(AppIcons.Back, contentDescription = "Voltar", tint = Brand.Ink)
        }
        Spacer(Modifier.width(14.dp))
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            color = Brand.Ink,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        trailing()
    }
}

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    padding: Dp = 20.dp,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    spacing: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .softShadow(CardShape)
            .clip(CardShape)
            .background(Brand.White)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(spacing),
        horizontalAlignment = horizontalAlignment,
        content = content,
    )
}

enum class ButtonKind { PRIMARY, TONAL, DANGER, SUCCESS }

/** Botão com mola no toque. */
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.PRIMARY,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    fill: Boolean = true,
) {
    val source = remember { MutableInteractionSource() }
    val content by animateColorAsState(
        when {
            !enabled -> Brand.SlateStrong
            kind == ButtonKind.PRIMARY -> Brand.White
            kind == ButtonKind.TONAL -> Brand.Blue700
            kind == ButtonKind.SUCCESS -> Brand.LiveText
            else -> Brand.DangerText
        },
        tween(Motion.MEDIUM),
        label = "buttonContent",
    )
    val background: Brush = when {
        !enabled -> SolidColor(Brand.Blue100)
        kind == ButtonKind.PRIMARY -> Brand.TextGradient
        kind == ButtonKind.TONAL -> SolidColor(Brand.Blue100.copy(alpha = 0.7f))
        kind == ButtonKind.SUCCESS -> SolidColor(Brand.LiveSoft)
        else -> SolidColor(Brand.DangerSoft)
    }
    val shadow = if (kind == ButtonKind.PRIMARY && enabled) {
        Modifier.softShadow(ButtonShape, radius = 20.dp, y = 8.dp, alpha = 0.32f)
    } else {
        Modifier
    }
    Row(
        modifier
            .then(if (fill) Modifier.fillMaxWidth() else Modifier)
            .pressScale(source, enabled)
            .then(shadow)
            .clip(ButtonShape)
            .background(background)
            .then(
                if (kind == ButtonKind.DANGER) {
                    Modifier.border(1.5.dp, Brand.Danger.copy(alpha = 0.35f), ButtonShape)
                } else {
                    Modifier
                },
            )
            .clickable(source, LocalIndication.current, enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = if (fill) 56.dp else 48.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Quando o rótulo muda ("Copiar link" -> "Link copiado"), o novo sobe no lugar do antigo.
        AnimatedContent(
            targetState = text to icon,
            transitionSpec = {
                (slideInVertically(spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)) { it } +
                    fadeIn(tween(Motion.MEDIUM))) togetherWith
                    (slideOutVertically(tween(Motion.FAST)) { -it } + fadeOut(tween(Motion.FAST))) using
                    SizeTransform(clip = false)
            },
            contentAlignment = Alignment.Center,
            label = "buttonLabel",
        ) { (label, image) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (image != null) {
                    Icon(image, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                }
                Text(label, style = MaterialTheme.typography.labelLarge, color = content, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Ícone sobre um fundo arredondado azul-claro. */
@Composable
fun IconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    tint: Color = Brand.Blue600,
    background: Color = Brand.Blue100,
) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(size / 3)).background(background),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size / 2))
    }
}

/** Aviso com título, explicação e, se houver, uma ação: erro, permissão negada, sem Wi-Fi. */
@Composable
fun Notice(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    action: (@Composable () -> Unit)? = null,
) {
    AppCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon,
                tint = if (danger) Brand.DangerText else Brand.Blue600,
                background = if (danger) Brand.DangerSoft else Brand.Blue100,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Brand.Ink)
                Text(message, style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
            }
        }
        action?.invoke()
    }
}

/** Ponto de status; verde pulsa só quando está no ar. */
@Composable
fun LiveDot(live: Boolean, modifier: Modifier = Modifier) {
    val pulse = rememberLoop(millis = 1800, active = live, rest = 1f)
    val color by animateColorAsState(if (live) Brand.Live else Brand.Slate, tween(Motion.MEDIUM), label = "dot")
    Box(
        modifier.size(10.dp).drawBehind {
            val p = pulse.value
            if (live && p < 1f) drawCircle(color, radius = size.minDimension / 2 * (1f + p * 1.4f), alpha = 0.35f * (1f - p))
            drawCircle(color)
        },
    )
}

/**
 * O que só existe às vezes abre espaço e esmaece, em vez de surgir de uma vez. O respiro [gap] vai
 * junto na animação, então quem usa não deve pôr espaçamento próprio entre os blocos.
 */
@Composable
fun Appear(visible: Boolean, gap: Dp = 12.dp, clip: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    AnimatedVisibility(
        visible,
        enter = expandVertically(tween(Motion.SLOW), expandFrom = Alignment.Top, clip = clip) +
            fadeIn(tween(Motion.SLOW, delayMillis = Motion.FAST)),
        exit = shrinkVertically(
            tween(Motion.MEDIUM, delayMillis = Motion.FAST),
            shrinkTowards = Alignment.Top,
            clip = clip,
        ) + fadeOut(tween(Motion.FAST)),
    ) {
        Column(Modifier.fillMaxWidth().padding(top = gap), verticalArrangement = Arrangement.spacedBy(gap), content = content)
    }
}

/** Troca de conteúdo de uma linha: o novo sobe no lugar do antigo. */
fun <S> AnimatedContentTransitionScope<S>.swapUp() = (slideInVertically(tween(Motion.MEDIUM)) { it } + fadeIn(tween(Motion.MEDIUM))) togetherWith
    (slideOutVertically(tween(Motion.MEDIUM)) { -it } + fadeOut(tween(Motion.FAST))) using
    // A largura chega antes do texto, senão a última letra aparece cortada.
    SizeTransform { _, _ -> tween(Motion.FAST) }

/** Texto de status que troca com [swapUp]. */
@Composable
fun SwapText(text: String, color: Color, style: TextStyle, modifier: Modifier = Modifier) {
    val tint by animateColorAsState(color, tween(Motion.MEDIUM), label = "swapColor")
    AnimatedContent(
        targetState = text,
        modifier = modifier,
        transitionSpec = { swapUp() },
        label = "swap",
    ) { shown ->
        Text(shown, style = style, color = tint)
    }
}

@Composable
fun StatusChip(live: Boolean, text: String, modifier: Modifier = Modifier) {
    val background by animateColorAsState(
        if (live) Brand.LiveSoft else Brand.White,
        tween(Motion.MEDIUM),
        label = "chip",
    )
    Row(
        modifier.clip(CircleShape).background(background).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LiveDot(live)
        Spacer(Modifier.width(8.dp))
        SwapText(text, if (live) Brand.LiveText else Brand.Slate, MaterialTheme.typography.labelMedium)
    }
}

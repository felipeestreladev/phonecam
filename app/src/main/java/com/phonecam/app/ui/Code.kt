package com.phonecam.app.ui

import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp

private const val LENGTH = 6
private val Cell = RoundedCornerShape(14.dp)

/** O código em destaque: seis casas que rolam quando ele é renovado. */
@Composable
fun CodeDisplay(code: String, modifier: Modifier = Modifier) {
    CodeRow(
        modifier.clearAndSetSemantics {
            contentDescription = "Código de acesso: " + code.toList().joinToString(" ")
        },
    ) { index ->
        Box(
            Modifier.weight(1f).height(64.dp).background(Brand.Blue100.copy(alpha = 0.75f), Cell),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = code.getOrNull(index),
                transitionSpec = {
                    val delay = index * 40
                    (slideInVertically(tween(Motion.SLOW, delay)) { it } + fadeIn(tween(Motion.MEDIUM, delay))) togetherWith
                        (slideOutVertically(tween(Motion.MEDIUM, delay)) { -it } + fadeOut(tween(Motion.FAST, delay))) using
                        SizeTransform(clip = false)
                },
                label = "digit",
            ) { digit ->
                Text(digit?.toString().orEmpty(), style = digitStyle(), color = Brand.Blue700)
            }
        }
    }
}

/** Campo do código: um campo de texto de verdade desenhado como seis caixinhas. */
@Composable
fun CodeInput(value: String, onValueChange: (String) -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()

    BasicTextField(
        // O cursor fica sempre no fim: as caixinhas não têm posição intermediária.
        value = TextFieldValue(value, TextRange(value.length)),
        onValueChange = { onValueChange(it.text.filter(Char::isDigit).take(LENGTH)) },
        singleLine = true,
        interactionSource = source,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier.fillMaxWidth().semantics { contentDescription = "Código de 6 dígitos" },
        decorationBox = {
            CodeRow(Modifier) { index ->
                val digit = value.getOrNull(index)
                val active = focused && index == value.length.coerceAtMost(LENGTH - 1)
                val idle by animateColorAsState(
                    if (digit != null) Brand.Blue500.copy(alpha = 0.45f) else Brand.Blue100,
                    tween(Motion.FAST),
                    label = "cellBorder",
                )
                // A casa da vez ganha o azul esmaecendo. É uma borda só: duas empilhadas mostram um filete.
                val glow by animateFloatAsState(if (active) 1f else 0f, tween(300), label = "cellActive")
                Box(
                    Modifier
                        .weight(1f)
                        .height(60.dp)
                        .background(if (digit != null) Brand.Blue50 else Brand.White, Cell)
                        .border(1.5.dp + 0.5.dp * glow, lerp(idle, Brand.Blue600, glow), Cell),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = digit,
                        transitionSpec = {
                            fadeIn(tween(Motion.MEDIUM)) togetherWith fadeOut(tween(Motion.FAST))
                        },
                        label = "typed",
                    ) { typed ->
                        if (typed != null) Text(typed.toString(), style = digitStyle(), color = Brand.Ink)
                    }
                    if (digit == null && !active) {
                        Box(Modifier.size(7.dp).background(Brand.Blue100, CircleShape))
                    }
                }
            }
        },
    )
}

/** Seis casas em dois grupos de três. */
@Composable
private fun CodeRow(modifier: Modifier, cell: @Composable RowScope.(Int) -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(LENGTH) { index ->
            if (index == LENGTH / 2) Spacer(Modifier.width(4.dp))
            cell(index)
        }
    }
}

/** Tamanho preso ao dp: a fonte grande do sistema não pode estourar a casa. */
@Composable
private fun digitStyle(): TextStyle = TextStyle(
    fontSize = with(LocalDensity.current) { 30.dp.toSp() },
    fontWeight = FontWeight.ExtraBold,
    fontFeatureSettings = "tnum",
)

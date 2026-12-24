package com.phonecam.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max

/** Seletor segmentado: o indicador branco desliza entre as opções. Rola se não couberem. */
@Composable
fun SlidingSelector(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return
    BoxWithConstraints(
        modifier.fillMaxWidth().clip(CircleShape).background(Brand.Blue100).padding(5.dp),
    ) {
        val item = max(maxWidth / options.size, 108.dp)
        val position by animateDpAsState(
            item * selected.coerceAtLeast(0),
            // Sem quique: passando do ponto, o indicador era cortado na borda.
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            label = "indicator",
        )
        // Só rola quando precisa: o recorte da rolagem cortaria a sombra do indicador.
        val scroll = rememberScrollState()
        val scrolls = item * options.size > maxWidth
        Box(if (scrolls) Modifier.horizontalScroll(scroll) else Modifier) {
            if (selected >= 0) {
                Box(
                    Modifier
                        .offset { androidx.compose.ui.unit.IntOffset(position.roundToPx(), 0) }
                        .width(item)
                        .height(48.dp)
                        .softShadow(CircleShape, radius = 8.dp, y = 2.dp, alpha = 0.2f)
                        .background(Brand.White, CircleShape),
                )
            }
            Row(Modifier.selectableGroup()) {
                options.forEachIndexed { index, label ->
                    val color by animateColorAsState(
                        if (index == selected) Brand.Blue700 else Brand.SlateStrong,
                        tween(Motion.MEDIUM),
                        label = "option",
                    )
                    Box(
                        Modifier
                            .width(item)
                            .height(48.dp)
                            .clip(CircleShape)
                            // Sem a mancha do toque: ela ficava por cima enquanto o indicador deslizava.
                            .selectable(
                                selected = index == selected,
                                interactionSource = null,
                                indication = null,
                                role = Role.RadioButton,
                            ) { onSelect(index) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelLarge,
                            color = color,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

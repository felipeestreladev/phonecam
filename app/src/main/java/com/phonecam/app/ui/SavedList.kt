package com.phonecam.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.phonecam.app.SavedCamera
import com.phonecam.app.SavedCameras

/** Uma câmera salva: toque abre; o lápis deixa renomear ou remover. */
@Composable
fun SavedRow(
    camera: SavedCamera,
    /** Null enquanto ainda não se sabe. */
    online: Boolean?,
    opening: Boolean,
    editing: Boolean,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onRename: (String) -> Unit,
    onRemove: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(Brand.White).border(1.5.dp, Brand.Blue100, shape)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(source, LocalIndication.current, role = Role.Button, onClickLabel = "Assistir", onClick = onOpen)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBadge(AppIcons.Video, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    camera.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = Brand.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LiveDot(live = online == true)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            opening -> "Abrindo…"
                            online == null -> "Verificando…"
                            online -> "No ar"
                            else -> "Fora do ar"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (online == true) Brand.LiveText else Brand.Slate,
                    )
                }
            }
            val edit = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .pressScale(edit)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (editing) Brand.Blue100 else Brand.Blue50)
                    .clickable(edit, LocalIndication.current, role = Role.Button, onClick = onEdit),
                contentAlignment = Alignment.Center,
            ) {
                Icon(AppIcons.Edit, contentDescription = "Editar ${camera.name}", tint = Brand.Blue700, modifier = Modifier.size(20.dp))
            }
        }
        AnimatedVisibility(editing, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            var name by remember { mutableStateOf(camera.name) }
            var sure by remember { mutableStateOf(false) }
            Column(
                Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextBox(
                    name,
                    { name = it.take(SavedCameras.NAME_MAX) },
                    AppIcons.Edit,
                    "Nome da câmera",
                    capitalization = KeyboardCapitalization.Sentences,
                    onDone = { onRename(name) },
                )
                Text(camera.address, style = MaterialTheme.typography.bodySmall, color = Brand.Slate)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppButton(
                        "Salvar",
                        onClick = { onRename(name) },
                        modifier = Modifier.weight(1f),
                        kind = ButtonKind.TONAL,
                    )
                    // Remover pede um segundo toque.
                    AppButton(
                        if (sure) "Confirmar" else "Remover",
                        onClick = { if (sure) onRemove() else sure = true },
                        modifier = Modifier.weight(1f),
                        kind = ButtonKind.DANGER,
                    )
                }
            }
        }
    }
}

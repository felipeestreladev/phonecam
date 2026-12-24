package com.phonecam.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.phonecam.app.Reconnect

private fun Context.batteryUnrestricted() =
    getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)

/** Liga o "religar sozinho" e mostra o que o Android ainda precisa liberar. */
@SuppressLint("BatteryLife")
@Composable
fun ReconnectCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(Reconnect.isEnabled(context)) }
    var canOpen by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var battery by remember { mutableStateOf(context.batteryUnrestricted()) }

    // Voltando dos ajustes, o cartão mostra o que foi liberado.
    val focused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(focused) {
        canOpen = Settings.canDrawOverlays(context)
        battery = context.batteryUnrestricted()
    }

    fun ask(action: String) {
        context.startActivity(Intent(action, Uri.fromParts("package", context.packageName, null)))
    }

    // Sem espaçamento no cartão: cada bloco que aparece leva o próprio respiro.
    AppCard(modifier, spacing = 0.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Religar sozinho", style = MaterialTheme.typography.titleMedium, color = Brand.Ink)
                Text(
                    "Se a vigia cair, ela volta sem você tocar.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Brand.Slate,
                )
            }
            Spacer(Modifier.width(12.dp))
            BrandSwitch(checked = enabled, label = "Religar sozinho") {
                enabled = it
                Reconnect.setEnabled(context, it)
            }
        }
        Appear(enabled && !canOpen) {
            Text(
                "Sem essa permissão o celular só avisa por notificação, e você precisa tocar.",
                style = MaterialTheme.typography.bodySmall,
                color = Brand.Slate,
            )
            AppButton(
                "Permitir abrir sozinho",
                onClick = { ask(Settings.ACTION_MANAGE_OVERLAY_PERMISSION) },
                kind = ButtonKind.TONAL,
                icon = AppIcons.OpenApp,
            )
        }
        Appear(enabled && !battery) {
            AppButton(
                "Liberar bateria",
                onClick = { ask(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS) },
                kind = ButtonKind.TONAL,
                icon = AppIcons.Battery,
            )
        }
    }
}

/** Interruptor da marca: trilho azul-claro desligado, gradiente ligado, bolinha branca que estica no toque. */
@Composable
private fun BrandSwitch(checked: Boolean, label: String, onChange: (Boolean) -> Unit) {
    val progress by animateFloatAsState(
        if (checked) 1f else 0f,
        spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "switch",
    )
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val thumb by animateDpAsState(if (pressed) 30.dp else 24.dp, label = "thumb")

    Box(
        Modifier
            .minimumInteractiveComponentSize()
            .size(width = 56.dp, height = 32.dp)
            .clip(CircleShape)
            .background(Brand.Blue100)
            .toggleable(
                value = checked,
                interactionSource = source,
                indication = null,
                role = Role.Switch,
                onValueChange = onChange,
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.matchParentSize().graphicsLayer { alpha = progress.coerceIn(0f, 1f) }.background(Brand.TextGradient))
        Box(
            Modifier
                .offset { IntOffset((4.dp + (48.dp - thumb) * progress).roundToPx(), 0) }
                .size(width = thumb, height = 24.dp)
                .softShadow(CircleShape, radius = 8.dp, y = 2.dp, alpha = 0.35f)
                .clip(CircleShape)
                .background(Brand.White),
        )
    }
}

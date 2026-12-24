package com.phonecam.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun HomeScreen(onAir: Boolean, onServer: () -> Unit, onClient: () -> Unit) {
    Screen(horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))

        Radar(size = 260.dp, coreSize = 128.dp, modifier = Modifier.entrance(0)) {
            LensLogo(
                Modifier
                    .size(128.dp)
                    .softShadow(androidx.compose.foundation.shape.RoundedCornerShape(36.dp), radius = 36.dp, y = 16.dp, alpha = 0.42f),
            )
        }

        Column(Modifier.entrance(1), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "PhoneCam",
                style = MaterialTheme.typography.displaySmall,
                color = Brand.Ink,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Sua câmera de vigia,\ndentro da sua rede.",
                style = MaterialTheme.typography.bodyLarge,
                color = Brand.Slate,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(Modifier.weight(1f))

        ModeCard(
            icon = AppIcons.Video,
            title = "Usar como câmera",
            description = if (onAir) "No ar agora. Toque para ver." else "Este celular filma e transmite.",
            onClick = onServer,
            highlighted = true,
            live = onAir,
            modifier = Modifier.entrance(2),
        )
        ModeCard(
            icon = AppIcons.Eye,
            title = "Assistir uma câmera",
            description = "Veja e ouça outro celular.",
            onClick = onClient,
            modifier = Modifier.entrance(3),
        )

        Row(Modifier.entrance(4).padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(AppIcons.Globe, contentDescription = null, tint = Brand.Blue600, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                "PC, iPhone e qualquer navegador também assistem: basta abrir o endereço mostrado no celular-câmera.",
                style = MaterialTheme.typography.bodySmall,
                color = Brand.Slate,
            )
        }
    }
}

/** Cartão grande de escolha de modo. */
@Composable
private fun ModeCard(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    live: Boolean = false,
) {
    val source = remember { MutableInteractionSource() }
    val background: Brush = if (highlighted) Brand.TextGradient else SolidColor(Brand.White)
    val main = if (highlighted) Brand.White else Brand.Ink
    val secondary = if (highlighted) Color(0xFFE3EEFF) else Brand.Slate
    Row(
        modifier
            .fillMaxWidth()
            .pressScale(source)
            .softShadow(CardShape, radius = 24.dp, y = 10.dp, alpha = if (highlighted) 0.34f else 0.12f)
            .clip(CardShape)
            .background(background)
            .clickable(source, LocalIndication.current, role = Role.Button, onClick = onClick)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(
            icon,
            size = 52.dp,
            tint = if (highlighted) Brand.White else Brand.Blue600,
            background = if (highlighted) Brand.White.copy(alpha = 0.18f) else Brand.Blue100,
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = main)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (live) {
                    LiveDot(live = true)
                    Spacer(Modifier.width(8.dp))
                }
                Text(description, style = MaterialTheme.typography.bodyMedium, color = secondary)
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(AppIcons.Chevron, contentDescription = null, tint = if (highlighted) Brand.White else Brand.Blue600)
    }
}

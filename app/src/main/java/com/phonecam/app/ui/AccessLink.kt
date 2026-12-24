package com.phonecam.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * O jeito fácil de entrar: um link da rede local que já leva o código, para copiar, compartilhar
 * ou ler pelo QR. [urls] não pode ser vazia (sem Wi-Fi a tela mostra o aviso no lugar).
 */
@Composable
fun AccessLinkCard(urls: List<String>, code: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    // Se o Wi-Fi mudou e o endereço escolhido sumiu, volta para o primeiro.
    val base = chosen?.takeIf { it in urls } ?: urls.first()
    val link = "$base/#$code"

    var copied by remember(link) { mutableStateOf(false) }
    var copies by remember { mutableIntStateOf(0) }
    LaunchedEffect(copies) {
        delay(2500)
        copied = false
    }
    // Lambda, e não referência a função local: assim o botão nunca fica com um link antigo.
    val copy: () -> Unit = {
        context.getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText("Link do PhoneCam", link))
        copied = true
        copies++
    }

    AppCard(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.fillMaxWidth()) {
            Text("Link de acesso", style = MaterialTheme.typography.titleMedium, color = Brand.Ink)
            Text(
                "Quem abrir entra direto, já com o código.",
                style = MaterialTheme.typography.bodyMedium,
                color = Brand.Slate,
            )
        }

        if (urls.size > 1) {
            SlidingSelector(
                options = urls.map { it.removePrefix("http://").substringBefore(':') },
                selected = urls.indexOf(base),
                onSelect = { chosen = urls[it] },
            )
        }

        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Brand.Mist)
                .clickable(onClickLabel = "Copiar link", onClick = copy)
                .padding(horizontal = 14.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(AppIcons.Globe, contentDescription = null, tint = Brand.Blue600, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            AnimatedContent(link, Modifier.weight(1f), transitionSpec = { swapUp() }, label = "link") { shown ->
                Text(
                    shown,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    color = Brand.Blue700,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 17.sp, stepSize = 0.5.sp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        AppButton(
            if (copied) "Link copiado" else "Copiar link",
            onClick = copy,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            kind = if (copied) ButtonKind.SUCCESS else ButtonKind.PRIMARY,
            icon = if (copied) AppIcons.Check else AppIcons.Copy,
        )
        AppButton(
            "Compartilhar",
            onClick = { share(context, link) },
            kind = ButtonKind.TONAL,
            icon = AppIcons.Share,
        )

        QrCode(link)
        Text(
            "Ou aponte a câmera de outro celular no mesmo Wi-Fi.",
            style = MaterialTheme.typography.bodySmall,
            color = Brand.Slate,
            textAlign = TextAlign.Center,
        )
    }
}

private fun share(context: Context, link: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link)
    context.startActivity(Intent.createChooser(send, "Compartilhar link"))
}

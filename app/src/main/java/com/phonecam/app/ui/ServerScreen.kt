package com.phonecam.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.phonecam.app.ServerService
import com.phonecam.app.ServerState
import kotlinx.coroutines.delay

private val Essential = listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)

private fun Context.hasEssentialPermissions() =
    Essential.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

@Composable
fun ServerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val state by ServerService.state.collectAsState()
    var denied by rememberSaveable { mutableStateOf(false) }

    val permissions = buildList {
        addAll(Essential)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val granted = context.hasEssentialPermissions()
        denied = !granted
        if (granted) ServerService.start(context)
    }

    // Quem liberou nos ajustes volta para uma tela sem o aviso.
    val focused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(focused) {
        if (focused && denied && context.hasEssentialPermissions()) denied = false
    }

    // O Wi-Fi pode mudar com o servidor ligado; o endereço na tela acompanha.
    LaunchedEffect(state.running) {
        while (state.running) {
            ServerService.instance?.refreshAddresses()
            delay(5000)
        }
    }

    // A tag só troca depois que a tela volta ao topo: os botões ficam embaixo, e ela mudaria fora de
    // vista. A folga deixa passar o quadro pesado de ligar a câmera, que engoliria a animação.
    val scroll = rememberScrollState()
    var live by remember { mutableStateOf(state.running) }
    LaunchedEffect(state.running) {
        if (live == state.running) return@LaunchedEffect
        scroll.animateScrollTo(0)
        delay(250)
        live = state.running
    }

    Screen(scroll = scroll) {
        TopBar("Modo câmera", onBack, Modifier.entrance(0)) {
            StatusChip(live = live, text = if (live) "No ar" else "Desligado")
        }
        AnimatedContent(
            // O conteúdo que está saindo guarda o último estado dele: ao desligar, a tela "no ar"
            // não se redesenha sem endereço nem código durante o fade.
            targetState = state,
            contentKey = { it.running },
            transitionSpec = {
                fadeIn(tween(Motion.SLOW, delayMillis = Motion.FAST)) togetherWith
                    fadeOut(tween(Motion.FAST)) using SizeTransform(clip = false)
            },
            label = "server",
        ) { shown ->
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (shown.running) {
                    OnAir(shown)
                } else {
                    Off(
                        error = shown.error,
                        denied = denied,
                        onStart = { request.launch(permissions.toTypedArray()) },
                        onSettings = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null),
                                ),
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Off(error: String?, denied: Boolean, onStart: () -> Unit, onSettings: () -> Unit) {
    if (error != null) {
        Notice(AppIcons.Alert, "Algo deu errado", error, Modifier.entrance(1), danger = true)
    }
    // Sem respiro próprio nem recorte: a coluna já espaça, e o recorte cortaria a sombra do cartão.
    Appear(denied, gap = 0.dp, clip = false) {
        Notice(
            AppIcons.Lock,
            "Permissão negada",
            "Libere câmera e microfone nos ajustes do app.",
            danger = true,
        ) {
            AppButton("Abrir ajustes", onSettings, kind = ButtonKind.TONAL, icon = AppIcons.Sliders)
        }
    }

    AppCard(Modifier.entrance(2), horizontalAlignment = Alignment.CenterHorizontally, spacing = 8.dp) {
        Radar(size = 180.dp, coreSize = 92.dp, active = false) {
            LensLogo(Modifier.size(92.dp))
        }
        Text("Pronto para vigiar", style = MaterialTheme.typography.titleLarge, color = Brand.Ink)
        Text(
            "Apoie o celular onde quiser vigiar e ligue. Depois pode até apagar a tela.",
            style = MaterialTheme.typography.bodyMedium,
            color = Brand.Slate,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Feature(AppIcons.Video, "Vídeo", Modifier.weight(1f))
            Feature(AppIcons.Mic, "Áudio", Modifier.weight(1f))
            Feature(AppIcons.Shield, "Rede local", Modifier.weight(1f))
        }
    }
    AppButton("Ligar vigia", onStart, Modifier.entrance(3), icon = AppIcons.Power)
    ReconnectCard(Modifier.entrance(4))
}

@Composable
private fun Feature(icon: ImageVector, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(Brand.Mist).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Brand.Blue600, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = Brand.Ink)
    }
}

@Composable
private fun ColumnScope.OnAir(state: ServerState) {
    val context = LocalContext.current
    val streamer = remember { ServerService.instance?.preview() }

    state.error?.let {
        Notice(AppIcons.Alert, "Atenção", it, Modifier.entrance(0), danger = true)
    }
    if (streamer != null) VideoPreview(streamer, Modifier.entrance(1))

    Viewers(state.viewers, Modifier.entrance(2))

    // O indicador desliza já no toque; o estado real confirma (ou desfaz, se a troca falhar).
    var pending by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(state.camera, state.error) { pending = null }
    SlidingSelector(
        options = state.cameras.map { it.label },
        selected = state.cameras.indexOfFirst { it.id == (pending ?: state.camera?.id) },
        onSelect = { index ->
            val camera = state.cameras[index]
            pending = camera.id
            ServerService.instance?.selectCamera(camera)
        },
        modifier = Modifier.entrance(3),
    )

    AppButton(
        "Girar imagem",
        onClick = { ServerService.instance?.rotate() },
        modifier = Modifier.entrance(3),
        kind = ButtonKind.TONAL,
        icon = AppIcons.Rotate,
    )

    AppCard(Modifier.entrance(4)) {
        Text("Código de acesso", style = MaterialTheme.typography.titleMedium, color = Brand.Ink)
        CodeDisplay(state.code)
        Text(
            "Gerar um novo desconecta quem está assistindo.",
            style = MaterialTheme.typography.bodySmall,
            color = Brand.Slate,
        )
        AppButton(
            "Gerar novo código",
            onClick = { ServerService.instance?.renewCode() },
            kind = ButtonKind.TONAL,
            icon = AppIcons.Refresh,
        )
    }

    if (state.urls.isEmpty()) {
        Notice(
            AppIcons.WifiOff,
            "Sem Wi-Fi",
            "Conecte o celular ao Wi-Fi para outros aparelhos assistirem.",
            Modifier.entrance(5),
        ) {
            AppButton(
                "Abrir Wi-Fi",
                onClick = { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) },
                kind = ButtonKind.TONAL,
                icon = AppIcons.Wifi,
            )
        }
    } else {
        AccessLinkCard(state.urls, state.code, Modifier.entrance(5))
    }

    ReconnectCard(Modifier.entrance(6))

    AppButton(
        "Desligar vigia",
        onClick = { ServerService.stop(context) },
        modifier = Modifier.entrance(6),
        kind = ButtonKind.DANGER,
        icon = AppIcons.Power,
    )
}

@Composable
private fun Viewers(count: Int, modifier: Modifier = Modifier) {
    AppCard(modifier, padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Radar(size = 72.dp, coreSize = 44.dp) {
                LensLogo(Modifier.size(44.dp), animate = false)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (count == 0) "Esperando alguém" else "Assistindo agora",
                    style = MaterialTheme.typography.titleMedium,
                    color = Brand.Ink,
                )
                Text("Pode apagar a tela.", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
            }
            AnimatedCount(count, Modifier.padding(end = 12.dp), color = if (count > 0) Brand.Blue700 else Brand.Slate)
        }
    }
}

package com.phonecam.app.ui

import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/** A página web por baixo; por cima, o "abrindo" e o erro de conexão. */
@Composable
fun ViewerScreen(
    web: WebView,
    loading: Boolean,
    failed: Boolean,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Brand.Mist)) {
        AndroidView(
            factory = {
                web.apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        )
        AnimatedVisibility(loading && !failed, enter = fadeIn(), exit = fadeOut(tween(Motion.SLOW))) {
            Column(
                Modifier.fillMaxSize().screenBackground(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Radar(size = 220.dp, coreSize = 88.dp) {
                    LensLogo(Modifier.size(88.dp), animate = false)
                }
                Text("Abrindo a câmera…", style = MaterialTheme.typography.titleMedium, color = Brand.Ink)
            }
        }
        AnimatedVisibility(failed, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().screenBackground().safeDrawingPadding().padding(20.dp), contentAlignment = Alignment.Center) {
                Notice(
                    AppIcons.WifiOff,
                    "Câmera fora de alcance",
                    "Confira o endereço e se os dois aparelhos estão no mesmo Wi-Fi.",
                    danger = true,
                ) {
                    AppButton("Tentar de novo", onRetry, icon = AppIcons.Refresh)
                    AppButton("Voltar", onClose, kind = ButtonKind.TONAL)
                }
            }
        }
    }
}

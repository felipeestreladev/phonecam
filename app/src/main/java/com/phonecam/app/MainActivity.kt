package com.phonecam.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.phonecam.app.ui.ClientScreen
import com.phonecam.app.ui.HomeScreen
import com.phonecam.app.ui.Motion
import com.phonecam.app.ui.PhoneCamTheme
import com.phonecam.app.ui.ServerScreen
import com.phonecam.app.ui.screenBackground
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private enum class Destination { HOME, SERVER, CLIENT }

class MainActivity : ComponentActivity() {
    private var resumeRequested = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) readResume(intent)
        // Tema claro fixo: ícones escuros nas barras, mesmo com o sistema no modo escuro.
        val bars = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent { PhoneCamTheme { App() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readResume(intent)
    }

    override fun onResume() {
        super.onResume()
        if (resumeRequested) resumeServer()
    }

    private fun readResume(intent: Intent) {
        if (!intent.getBooleanExtra(Reconnect.EXTRA_RESUME, false) || ServerService.serving) return
        resumeRequested = true
        // A câmera só abre com a tela visível, mesmo com o celular bloqueado.
        overLockScreen(true)
    }

    /** Religa a vigia e sai da frente. */
    private fun resumeServer() {
        resumeRequested = false
        val granted = listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            .all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
        if (!granted) return overLockScreen(false)
        ServerService.state.value = ServerState()
        ServerService.start(this)
        lifecycleScope.launch {
            val result = ServerService.state.first { it.running || it.error != null }
            overLockScreen(false)
            if (result.running) moveTaskToBack(true)
        }
    }

    private fun overLockScreen(show: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(show)
            setTurnScreenOn(show)
        }
    }
}

@Composable
private fun App() {
    var destination by rememberSaveable {
        mutableStateOf(if (ServerService.state.value.running) Destination.SERVER else Destination.HOME)
    }
    val server by ServerService.state.collectAsState()
    val home = { destination = Destination.HOME }
    BackHandler(enabled = destination != Destination.HOME, onBack = home)

    Box(Modifier.fillMaxSize().screenBackground()) {
        AnimatedContent(
            targetState = destination,
            transitionSpec = {
                // Avançar entra pela direita; voltar, pela esquerda.
                val direction = if (targetState == Destination.HOME) -1 else 1
                val move = tween<androidx.compose.ui.unit.IntOffset>(Motion.SLOW, easing = FastOutSlowInEasing)
                (slideInHorizontally(move) { it / 5 * direction } + fadeIn(tween(Motion.MEDIUM, delayMillis = 90))) togetherWith
                    (slideOutHorizontally(move) { -it / 5 * direction } + fadeOut(tween(Motion.FAST)))
            },
            label = "screens",
        ) { current ->
            Box(Modifier.fillMaxSize()) {
                when (current) {
                    Destination.HOME -> HomeScreen(
                        onAir = server.running,
                        onServer = { destination = Destination.SERVER },
                        onClient = { destination = Destination.CLIENT },
                    )
                    Destination.SERVER -> ServerScreen(onBack = home)
                    Destination.CLIENT -> ClientScreen(onBack = home)
                }
            }
        }
    }
}
